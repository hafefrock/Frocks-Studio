package com.example.platform.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.model.ExportSettings
import com.example.domain.model.Project
import com.example.platform.media.MediaFrameCache
import com.example.platform.render.FrameCanvasRenderer
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class ExportResult {
  data class Success(
    val internalFile: File,
    val shareUri: Uri,
    val galleryUri: Uri?,
    val fileSizeBytes: Long,
    val verifiedDurationMs: Long,
  ) : ExportResult()

  data object Cancelled : ExportResult()

  data class Failure(val message: String) : ExportResult()
}

class Mp4ExportEngine(
  private val context: Context,
  private val frameCache: MediaFrameCache,
) {
  private val renderer = FrameCanvasRenderer(frameCache)

  suspend fun exportProject(
    project: Project,
    settings: ExportSettings,
    exportsDir: File,
    cancelled: AtomicBoolean,
    onProgress: (Float) -> Unit,
  ): ExportResult =
    withContext(Dispatchers.Default) {
      exportsDir.mkdirs()
      val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "FrocksStudio" }
      val tempFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4.tmp")
      val finalFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")

      val (rawW, rawH) = settings.resolution.scaledDimensions(project)
      val width = (rawW / 2).coerceAtLeast(8) * 2
      val height = (rawH / 2).coerceAtLeast(8) * 2
      val fps = settings.fps.coerceIn(15, 60)
      val totalDurationUs = project.totalDurationUs.coerceAtLeast(1_000_000L)
      val totalFrames = ((totalDurationUs * fps) / 1_000_000L).toInt().coerceAtLeast(1)

      var encoder: MediaCodec? = null
      var inputSurface: Surface? = null
      var muxer: MediaMuxer? = null
      var muxerStarted = false

      try {
        val format =
          MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(
              MediaFormat.KEY_COLOR_FORMAT,
              MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
            )
            setInteger(MediaFormat.KEY_BIT_RATE, settings.bitrateMbps * 1_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
          }

        encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        inputSurface = encoder.createInputSurface()
        encoder.start()

        muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
          val codec = encoder ?: return
          if (endOfStream) {
            codec.signalEndOfInputStream()
          }
          while (true) {
            val status = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
              status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                if (!endOfStream) break
              }
              status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                if (!muxerStarted) {
                  videoTrackIndex = muxer!!.addTrack(codec.outputFormat)
                  muxer!!.start()
                  muxerStarted = true
                }
              }
              status >= 0 -> {
                val encodedData = codec.getOutputBuffer(status)
                if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                  encodedData.position(bufferInfo.offset)
                  encodedData.limit(bufferInfo.offset + bufferInfo.size)
                  muxer!!.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                }
                codec.releaseOutputBuffer(status, false)
                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
              }
            }
          }
        }

        for (frameIdx in 0 until totalFrames) {
          if (cancelled.get()) {
            return@withContext ExportResult.Cancelled
          }
          val timestampUs = (frameIdx.toLong() * 1_000_000L) / fps
          val evaluated = TimelineEvaluator.evaluate(project, timestampUs)

          val canvas =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
              runCatching { inputSurface.lockHardwareCanvas() }.getOrElse { inputSurface.lockCanvas(null) }
            } else {
              inputSurface.lockCanvas(null)
            }
          try {
            renderer.render(canvas, width, height, evaluated, isExport = true)
          } finally {
            inputSurface.unlockCanvasAndPost(canvas)
          }

          drainEncoder(endOfStream = false)
          onProgress(((frameIdx + 1).toFloat() / totalFrames).coerceIn(0f, 0.96f))
        }

        if (cancelled.get()) {
          return@withContext ExportResult.Cancelled
        }

        drainEncoder(endOfStream = true)
        onProgress(0.98f)

        runCatching { encoder.stop() }
        runCatching { encoder.release() }
        encoder = null
        runCatching { inputSurface.release() }
        inputSurface = null
        if (muxerStarted) {
          runCatching { muxer.stop() }
        }
        runCatching { muxer.release() }
        muxer = null

        if (!tempFile.exists() || tempFile.length() == 0L) {
          return@withContext ExportResult.Failure("Encoded MP4 output is empty.")
        }

        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
          tempFile.copyTo(finalFile, overwrite = true)
          tempFile.delete()
        }

        val verifiedDurationMs = verifyMp4DurationMs(finalFile)
        val galleryUri = saveToMediaStoreIfSupported(finalFile)
        val shareUri =
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", finalFile)

        onProgress(1f)
        ExportResult.Success(
          internalFile = finalFile,
          shareUri = shareUri,
          galleryUri = galleryUri,
          fileSizeBytes = finalFile.length(),
          verifiedDurationMs = verifiedDurationMs,
        )
      } catch (t: Throwable) {
        if (cancelled.get()) {
          ExportResult.Cancelled
        } else {
          ExportResult.Failure(t.localizedMessage ?: "MP4 export error")
        }
      } finally {
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        runCatching { inputSurface?.release() }
        if (muxerStarted) runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        if (tempFile.exists()) tempFile.delete()
        if (cancelled.get() && finalFile.exists()) finalFile.delete()
      }
    }

  private fun verifyMp4DurationMs(file: File): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Throwable) {
      0L
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun saveToMediaStoreIfSupported(file: File): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
      val values =
        ContentValues().apply {
          put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
          put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
          put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FrocksStudio")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      val uri =
        context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
          ?: return null
      context.contentResolver.openOutputStream(uri)?.use { out ->
        FileInputStream(file).use { input -> input.copyTo(out) }
      }
      values.clear()
      values.put(MediaStore.Video.Media.IS_PENDING, 0)
      context.contentResolver.update(uri, values, null, null)
      uri
    }.getOrNull()
  }
}
