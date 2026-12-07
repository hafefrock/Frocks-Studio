package com.example.platform.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.domain.model.AssetKind
import com.example.domain.model.MediaAsset
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaFrameCache {
  private val maxKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 6L).toInt().coerceIn(16_384, 49_152)

  private val cache =
    object : LruCache<String, Bitmap>(maxKb) {
      override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

  private val retrievers = ConcurrentHashMap<String, MediaMetadataRetriever>()
  private val filmstripRetrievers = ConcurrentHashMap<String, MediaMetadataRetriever>()
  private val playbackDecoders = ConcurrentHashMap<String, SequentialVideoDecoder>()
  private val previewLocks = ConcurrentHashMap<String, Any>()
  private val filmstripLocks = ConcurrentHashMap<String, Any>()

  fun getImageBitmap(path: String, maxDimension: Int = 1080): Bitmap? {
    val key = "img:$path:$maxDimension"
    cache.get(key)?.let { if (!it.isRecycled) return it }

    val lock = previewLocks.getOrPut("img:$path") { Any() }
    return synchronized(lock) {
      cache.get(key)?.let { if (!it.isRecycled) return@synchronized it }
      val file = File(path)
      if (!file.exists()) return@synchronized null

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(path, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@synchronized null

      // Keep decoded dimensions >= maxDimension so photos never over-blur before scaling
      var sampleSize = 1
      while (
        (bounds.outWidth / (sampleSize * 2)) >= maxDimension &&
          (bounds.outHeight / (sampleSize * 2)) >= maxDimension
      ) {
        sampleSize *= 2
      }
      val opts =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize.coerceAtLeast(1)
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val raw = BitmapFactory.decodeFile(path, opts) ?: return@synchronized null
      val oriented = applyExifOrientation(path, raw)
      val finalBmp = downscaleIfNeeded(oriented, maxDimension)
      if (maxDimension <= 1440) {
        cache.put(key, finalBmp)
      }
      finalBmp
    }
  }

  fun getVideoFrame(
    path: String,
    timeUs: Long,
    maxDimension: Int = 960,
    exact: Boolean = false,
    cacheResult: Boolean = true,
    sequentialPlayback: Boolean = false,
    isFilmstrip: Boolean = false,
  ): Bitmap? {
    if (sequentialPlayback && !exact && !isFilmstrip) {
      val decoder = playbackDecoders.getOrPut(path) { SequentialVideoDecoder(path) }
      decoder.decodeFrameAt(timeUs, maxDimension)?.let { return it }
    }

    val bucketUs =
      when {
        exact -> timeUs.coerceAtLeast(0L)
        isFilmstrip -> (timeUs / 150_000L) * 150_000L
        else -> (timeUs / 33_333L) * 33_333L
      }
    val key = "vid:$path:$bucketUs:$maxDimension:${if (isFilmstrip) "fs" else "pv"}"
    if (cacheResult) {
      cache.get(key)?.let { if (!it.isRecycled) return it }
    }

    val lockMap = if (isFilmstrip) filmstripLocks else previewLocks
    val retrieverMap = if (isFilmstrip) filmstripRetrievers else retrievers
    val lock = lockMap.getOrPut(path) { Any() }

    return synchronized(lock) {
      if (cacheResult) {
        cache.get(key)?.let { if (!it.isRecycled) return@synchronized it }
      }
      val file = File(path)
      if (!file.exists()) return@synchronized null

      runCatching {
        val retriever =
          retrieverMap.getOrPut(path) {
            MediaMetadataRetriever().apply { setDataSource(path) }
          }
        val option =
          if (exact) MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        val raw =
          if (!exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(bucketUs.coerceAtLeast(0L), option, maxDimension, maxDimension)
          } else {
            retriever.getFrameAtTime(bucketUs.coerceAtLeast(0L), option)
          }
        if (raw != null) {
          val finalBmp = if (exact && maxDimension >= 1920) raw else downscaleIfNeeded(raw, maxDimension)
          if (cacheResult && maxDimension <= 1440) {
            cache.put(key, finalBmp)
          }
          finalBmp
        } else {
          null
        }
      }.getOrNull()
    }
  }

  private fun applyExifOrientation(path: String, src: Bitmap): Bitmap {
    val orientation =
      runCatching { ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.postRotate(90f)
        matrix.preScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.postRotate(270f)
        matrix.preScale(-1f, 1f)
      }
      else -> return src
    }
    return runCatching {
      val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
      if (rotated != src) src.recycle()
      rotated
    }.getOrDefault(src)
  }

  private fun downscaleIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
    val maxSide = max(src.width, src.height)
    if (maxSide <= maxDim) return src
    val ratio = maxDim.toFloat() / maxSide
    val w = (src.width * ratio).toInt().coerceAtLeast(1)
    val h = (src.height * ratio).toInt().coerceAtLeast(1)
    val out = Bitmap.createScaledBitmap(src, w, h, true)
    if (out != src) src.recycle()
    return out
  }

  fun releaseAll() {
    cache.evictAll()
    playbackDecoders.values.forEach { runCatching { it.release() } }
    playbackDecoders.clear()
    retrievers.values.forEach { runCatching { it.release() } }
    retrievers.clear()
    filmstripRetrievers.values.forEach { runCatching { it.release() } }
    filmstripRetrievers.clear()
  }
}

class MediaAssetImporter(private val context: Context) {

  suspend fun importMedia(
    uri: Uri,
    mediaDir: File,
    forcedKind: AssetKind? = null,
  ): Result<MediaAsset> =
    withContext(Dispatchers.IO) {
      runCatching {
        val displayName = resolveDisplayName(uri)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val kind =
          forcedKind
            ?: when {
              mime.startsWith("video/") -> AssetKind.VIDEO
              mime.startsWith("audio/") -> AssetKind.AUDIO
              else -> AssetKind.IMAGE
            }

        val ext =
          displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
            ?: when (kind) {
              AssetKind.VIDEO -> "mp4"
              AssetKind.AUDIO -> "m4a"
              else -> "jpg"
            }

        val assetId = UUID.randomUUID().toString()
        val destFile = File(mediaDir, "${assetId}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output ->
            val buf = ByteArray(131_072)
            while (true) {
              val read = input.read(buf)
              if (read <= 0) break
              output.write(buf, 0, read)
            }
          }
        } ?: error("Cannot open selected media stream")

        when (kind) {
          AssetKind.VIDEO -> probeVideoAsset(assetId, displayName, destFile)
          AssetKind.AUDIO -> probeAudioAsset(assetId, displayName, destFile)
          AssetKind.IMAGE -> probeImageAsset(assetId, displayName, destFile)
          else -> error("Unsupported import kind")
        }
      }
    }

  private fun probeVideoAsset(id: String, name: String, file: File): MediaAsset {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
      val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
      val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
      val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
      val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
      val (finalW, finalH) = if (rot == 90 || rot == 270) height to width else width to height

      MediaAsset(
        id = id,
        kind = AssetKind.VIDEO,
        displayName = name,
        localPath = file.absolutePath,
        durationUs = (durationMs * 1000L).coerceAtLeast(500_000L),
        width = finalW,
        height = finalH,
        rotationDegrees = rot,
        hasAudio = hasAudio,
      )
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun probeImageAsset(id: String, name: String, file: File): MediaAsset {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    return MediaAsset(
      id = id,
      kind = AssetKind.IMAGE,
      displayName = name,
      localPath = file.absolutePath,
      durationUs = 4_000_000L,
      width = opts.outWidth.coerceAtLeast(100),
      height = opts.outHeight.coerceAtLeast(100),
      hasAudio = false,
    )
  }

  private fun probeAudioAsset(id: String, name: String, file: File): MediaAsset {
    val retriever = MediaMetadataRetriever()
    val durationMs =
      try {
        retriever.setDataSource(file.absolutePath)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 8000L
      } finally {
        runCatching { retriever.release() }
      }

    val waveform = extractWaveformEnvelope(file.absolutePath, sampleCount = 36)
    return MediaAsset(
      id = id,
      kind = AssetKind.AUDIO,
      displayName = name,
      localPath = file.absolutePath,
      durationUs = (durationMs * 1000L).coerceAtLeast(500_000L),
      width = 0,
      height = 0,
      hasAudio = true,
      waveformSamples = waveform,
    )
  }

  private fun extractWaveformEnvelope(path: String, sampleCount: Int): List<Float> {
    val extractor = MediaExtractor()
    return runCatching {
      extractor.setDataSource(path)
      val trackIdx =
        (0 until extractor.trackCount).firstOrNull { idx ->
          extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return List(sampleCount) { 0.45f }
      extractor.selectTrack(trackIdx)
      val buffer = ByteBuffer.allocate(8192)
      val buckets = mutableListOf<Float>()
      var steps = 0
      while (steps < sampleCount * 3) {
        val read = extractor.readSampleData(buffer, 0)
        if (read <= 0) break
        var energy = 0f
        val count = minOf(read, 256)
        for (i in 0 until count) {
          energy += abs(buffer.get(i).toInt()) / 128f
        }
        buckets += (energy / count.coerceAtLeast(1)).coerceIn(0.12f, 1f)
        buffer.clear()
        extractor.advance()
        steps++
      }
      if (buckets.isEmpty()) List(sampleCount) { 0.45f }
      else List(sampleCount) { i -> buckets[(i * buckets.size / sampleCount).coerceIn(0, buckets.lastIndex)] }
    }.getOrElse { List(sampleCount) { 0.45f } }
      .also { runCatching { extractor.release() } }
  }

  private fun resolveDisplayName(uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) {
          cursor.getString(idx)?.let { if (it.isNotBlank()) return it }
        }
      }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Media_${System.currentTimeMillis()}"
  }
}
