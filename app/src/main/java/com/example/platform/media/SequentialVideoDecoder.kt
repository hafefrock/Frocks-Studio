package com.example.platform.media

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import kotlin.math.abs
import kotlin.math.max

/**
 * Lightweight sequential video decoder using MediaExtractor + MediaCodec (YUV_420_888)
 * with reusable row/pixel scratch buffers and single-pass rotation for smooth, low-GC playback.
 */
internal class SequentialVideoDecoder(private val path: String) {
  private var extractor: MediaExtractor? = null
  private var codec: MediaCodec? = null
  private var rotationDeg: Int = 0
  private var initialized = false
  private var failed = false
  private var inputEos = false
  private var lastPtsUs: Long = -1L
  private var lastBitmap: Bitmap? = null

  private var pixelScratch = IntArray(0)
  private var yRowScratch = ByteArray(0)
  private var uRowScratch = ByteArray(0)
  private var vRowScratch = ByteArray(0)

  @Synchronized
  fun decodeFrameAt(targetUs: Long, maxDimension: Int): Bitmap? {
    if (failed) return null
    val clampedTargetUs = targetUs.coerceAtLeast(0L)

    val existing = lastBitmap
    if (existing != null && !existing.isRecycled && lastPtsUs >= 0L && abs(clampedTargetUs - lastPtsUs) < 14_000L) {
      return existing
    }

    if (!ensureInitialized()) return null
    val ext = extractor ?: return null
    val dec = codec ?: return null

    return runCatching {
      val needsSeek =
        lastPtsUs < 0L ||
          clampedTargetUs < lastPtsUs - 50_000L ||
          clampedTargetUs - lastPtsUs > 1_500_000L

      if (needsSeek) {
        ext.seekTo(clampedTargetUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        dec.flush()
        inputEos = false
        lastPtsUs = -1L
      }

      val bufferInfo = MediaCodec.BufferInfo()
      var safetyIterations = 0
      var resultBmp: Bitmap? = null

      while (safetyIterations < 84) {
        safetyIterations++
        if (!inputEos) {
          val inIdx = dec.dequeueInputBuffer(3_000L)
          if (inIdx >= 0) {
            val inputBuf = dec.getInputBuffer(inIdx)
            if (inputBuf != null) {
              val sampleSize = ext.readSampleData(inputBuf, 0)
              if (sampleSize < 0) {
                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputEos = true
              } else {
                val sampleTime = ext.sampleTime
                dec.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                ext.advance()
              }
            }
          }
        }

        val outIdx = dec.dequeueOutputBuffer(bufferInfo, 5_000L)
        if (outIdx >= 0) {
          val ptsUs = bufferInfo.presentationTimeUs
          val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
          val isWantedFrame = ptsUs >= clampedTargetUs - 18_000L || isEos
          if (isWantedFrame) {
            val img = dec.getOutputImage(outIdx)
            if (img != null && img.format == ImageFormat.YUV_420_888) {
              val converted = yuvImageToBitmap(img, maxDimension, rotationDeg)
              img.close()
              dec.releaseOutputBuffer(outIdx, false)
              if (converted != null) {
                lastPtsUs = ptsUs
                lastBitmap = converted
                resultBmp = converted
              }
              break
            } else {
              img?.close()
              dec.releaseOutputBuffer(outIdx, false)
              if (isEos) break
            }
          } else {
            dec.releaseOutputBuffer(outIdx, false)
          }
        } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputEos) {
          if (safetyIterations > 16) break
        }
      }

      resultBmp ?: lastBitmap
    }.getOrElse {
      releaseInternal()
      failed = true
      null
    }
  }

  private fun ensureInitialized(): Boolean {
    if (initialized) return !failed
    initialized = true
    return runCatching {
      val ext = MediaExtractor()
      ext.setDataSource(path)
      var trackIdx = -1
      var trackFormat: MediaFormat? = null
      for (i in 0 until ext.trackCount) {
        val fmt = ext.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("video/")) {
          trackIdx = i
          trackFormat = fmt
          break
        }
      }
      val format = trackFormat ?: error("No video track")
      val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Missing mime")
      ext.selectTrack(trackIdx)

      rotationDeg =
        if (format.containsKey(MediaFormat.KEY_ROTATION)) {
          format.getInteger(MediaFormat.KEY_ROTATION)
        } else {
          val mmr = MediaMetadataRetriever()
          try {
            mmr.setDataSource(path)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
          } finally {
            runCatching { mmr.release() }
          }
        }

      format.setInteger(
        MediaFormat.KEY_COLOR_FORMAT,
        MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
      )
      val dec = MediaCodec.createDecoderByType(mime)
      dec.configure(format, null, null, 0)
      dec.start()
      extractor = ext
      codec = dec
      true
    }.getOrElse {
      releaseInternal()
      failed = true
      false
    }
  }

  private fun yuvImageToBitmap(image: Image, maxDimension: Int, rotation: Int): Bitmap? {
    val crop = image.cropRect
    val srcW = crop.width()
    val srcH = crop.height()
    if (srcW <= 0 || srcH <= 0 || image.planes.size < 3) return null

    val step = max(1, max(srcW, srcH) / maxDimension.coerceAtLeast(120))
    val outW = (srcW / step).coerceAtLeast(1)
    val outH = (srcH / step).coerceAtLeast(1)
    val totalPixels = outW * outH
    if (pixelScratch.size < totalPixels) {
      pixelScratch = IntArray(totalPixels)
    }

    val rot = ((rotation % 360) + 360) % 360
    val dstW = if (rot == 90 || rot == 270) outH else outW
    val dstH = if (rot == 90 || rot == 270) outW else outH

    val yPlane = image.planes[0]
    val uPlane = image.planes[1]
    val vPlane = image.planes[2]
    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer
    val yRowStride = yPlane.rowStride
    val yPixelStride = yPlane.pixelStride
    val uRowStride = uPlane.rowStride
    val uPixelStride = uPlane.pixelStride
    val vRowStride = vPlane.rowStride
    val vPixelStride = vPlane.pixelStride

    val yNeedLen = (crop.left + (outW - 1) * step) * yPixelStride + 1
    val uNeedLen = ((crop.left + (outW - 1) * step) shr 1) * uPixelStride + 1
    val vNeedLen = ((crop.left + (outW - 1) * step) shr 1) * vPixelStride + 1
    if (yRowScratch.size < yNeedLen) yRowScratch = ByteArray(yNeedLen)
    if (uRowScratch.size < uNeedLen) uRowScratch = ByteArray(uNeedLen)
    if (vRowScratch.size < vNeedLen) vRowScratch = ByteArray(vNeedLen)

    val yLimit = yBuf.limit()
    val uLimit = uBuf.limit()
    val vLimit = vBuf.limit()
    val pixels = pixelScratch

    for (oy in 0 until outH) {
      val sy = crop.top + oy * step
      val yRowBase = sy * yRowStride
      val uvRow = sy shr 1
      val uRowBase = uvRow * uRowStride
      val vRowBase = uvRow * vRowStride

      val yRead = minOf(yNeedLen, (yLimit - yRowBase).coerceAtLeast(0))
      val uRead = minOf(uNeedLen, (uLimit - uRowBase).coerceAtLeast(0))
      val vRead = minOf(vNeedLen, (vLimit - vRowBase).coerceAtLeast(0))
      if (yRead <= 0 || uRead <= 0 || vRead <= 0) continue

      yBuf.position(yRowBase)
      yBuf.get(yRowScratch, 0, yRead)
      uBuf.position(uRowBase)
      uBuf.get(uRowScratch, 0, uRead)
      vBuf.position(vRowBase)
      vBuf.get(vRowScratch, 0, vRead)

      for (ox in 0 until outW) {
        val sx = crop.left + ox * step
        val yOff = (sx * yPixelStride).coerceAtMost(yRead - 1)
        val uvCol = sx shr 1
        val uOff = (uvCol * uPixelStride).coerceAtMost(uRead - 1)
        val vOff = (uvCol * vPixelStride).coerceAtMost(vRead - 1)

        val yVal = yRowScratch[yOff].toInt() and 0xFF
        val uVal = (uRowScratch[uOff].toInt() and 0xFF) - 128
        val vVal = (vRowScratch[vOff].toInt() and 0xFF) - 128
        val c = (yVal - 16).coerceAtLeast(0)
        val r = ((298 * c + 409 * vVal + 128) shr 8).coerceIn(0, 255)
        val g = ((298 * c - 100 * uVal - 208 * vVal + 128) shr 8).coerceIn(0, 255)
        val b = ((298 * c + 516 * uVal + 128) shr 8).coerceIn(0, 255)
        val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

        val dstIdx =
          when (rot) {
            90 -> ox * dstW + (outH - 1 - oy)
            180 -> (outH - 1 - oy) * dstW + (outW - 1 - ox)
            270 -> (outW - 1 - ox) * dstW + oy
            else -> oy * dstW + ox
          }
        pixels[dstIdx] = argb
      }
    }

    return Bitmap.createBitmap(pixels, 0, dstW, dstW, dstH, Bitmap.Config.ARGB_8888)
  }

  @Synchronized
  fun release() {
    releaseInternal()
  }

  private fun releaseInternal() {
    runCatching { codec?.stop() }
    runCatching { codec?.release() }
    codec = null
    runCatching { extractor?.release() }
    extractor = null
    lastBitmap = null
    lastPtsUs = -1L
    pixelScratch = IntArray(0)
    yRowScratch = ByteArray(0)
    uRowScratch = ByteArray(0)
    vRowScratch = ByteArray(0)
  }
}
