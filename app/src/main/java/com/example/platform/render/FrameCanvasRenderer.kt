package com.example.platform.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.domain.engine.EvaluatedFrame
import com.example.domain.engine.EvaluatedVisualLayer
import com.example.domain.model.AssetKind
import com.example.domain.model.BlendModeType
import com.example.domain.model.ColorAdjustSpec
import com.example.domain.model.LutPreset
import com.example.domain.model.MaskShape
import com.example.domain.model.TransitionType
import com.example.platform.media.MediaFrameCache
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class FrameCanvasRenderer(private val frameCache: MediaFrameCache) {

  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val layerPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val fxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val blendLayerPaint = Paint()

  fun render(
    canvas: Canvas,
    width: Int,
    height: Int,
    evaluated: EvaluatedFrame,
    isExport: Boolean = false,
    isPlayback: Boolean = false,
  ) {
    bgPaint.color = Color.rgb(11, 13, 19)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    if (evaluated.visualLayers.isEmpty()) {
      drawEmptyStudioCanvas(canvas, width, height)
      return
    }

    for (layer in evaluated.visualLayers) {
      drawLayer(canvas, width, height, layer, evaluated.timestampUs, isExport, isPlayback)
    }
  }

  private fun drawEmptyStudioCanvas(canvas: Canvas, width: Int, height: Int) {
    bgPaint.shader =
      LinearGradient(
        0f,
        0f,
        width.toFloat(),
        height.toFloat(),
        intArrayOf(Color.rgb(22, 31, 48), Color.rgb(15, 20, 32), Color.rgb(34, 24, 48)),
        null,
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    bgPaint.shader = null
  }

  private fun drawLayer(
    canvas: Canvas,
    width: Int,
    height: Int,
    layer: EvaluatedVisualLayer,
    timestampUs: Long,
    isExport: Boolean,
    isPlayback: Boolean,
  ) {
    val transAlpha =
      when (layer.transitionType) {
        TransitionType.DISSOLVE -> layer.transitionProgress
        TransitionType.BLUR -> (0.25f + 0.75f * layer.transitionProgress).coerceIn(0f, 1f)
        else -> 1f
      }
    val totalAlpha = (layer.transform.opacity * transAlpha).coerceIn(0f, 1f)
    if (totalAlpha <= 0.005f) return

    val slideOffsetX =
      if (layer.transitionType == TransitionType.SLIDE) {
        (1f - layer.transitionProgress) * width * 0.45f
      } else {
        0f
      }
    val zoomMul =
      when (layer.transitionType) {
        TransitionType.ZOOM -> 0.65f + 0.35f * layer.transitionProgress
        TransitionType.BLUR -> 1.14f - 0.14f * layer.transitionProgress
        else -> 1f
      }

    val fx = layer.effectSpec
    val shakeAmt = if (!fx.bypassed && fx.cameraShakeAmount > 0.02f) fx.cameraShakeAmount else 0f
    val tSecShake = timestampUs / 1_000_000f
    val shakeX = if (shakeAmt > 0f) (sin(tSecShake * 29f) + cos(tSecShake * 17f) * 0.5f) * width * 0.025f * shakeAmt else 0f
    val shakeY = if (shakeAmt > 0f) (cos(tSecShake * 31f) + sin(tSecShake * 19f) * 0.5f) * height * 0.025f * shakeAmt else 0f
    val shakeRot = if (shakeAmt > 0f) sin(tSecShake * 23f) * 4.5f * shakeAmt else 0f
    val shakeZoom = if (shakeAmt > 0f) 1f + 0.08f * shakeAmt else 1f

    val pivotX = width * layer.transform.anchorX.coerceIn(0f, 1f)
    val pivotY = height * layer.transform.anchorY.coerceIn(0f, 1f)
    val centerX = width * 0.5f + layer.transform.posX * (width * 0.5f) + slideOffsetX + shakeX
    val centerY = height * 0.5f + layer.transform.posY * (height * 0.5f) + shakeY
    val scale = (layer.transform.scale * zoomMul * shakeZoom).coerceIn(0.05f, 4f)

    val useBlendLayer = layer.blendMode != BlendModeType.NORMAL
    if (useBlendLayer) {
      blendLayerPaint.reset()
      blendLayerPaint.xfermode =
        when (layer.blendMode) {
          BlendModeType.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
          BlendModeType.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
          BlendModeType.ADD -> PorterDuffXfermode(PorterDuff.Mode.ADD)
          BlendModeType.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
          BlendModeType.NORMAL -> null
        }
      canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), blendLayerPaint)
    } else {
      canvas.save()
    }

    canvas.translate(centerX - (width * 0.5f - pivotX), centerY - (height * 0.5f - pivotY))
    canvas.rotate(layer.transform.rotationDeg + shakeRot)
    canvas.scale(scale, scale)
    canvas.translate(-pivotX, -pivotY)

    applyMaskIfNeeded(canvas, width, height, layer)
    if (layer.transitionType == TransitionType.WIPE && layer.transitionProgress < 0.99f) {
      val wipeW = (width * layer.transitionProgress.coerceIn(0.01f, 1f))
      canvas.clipRect(0f, 0f, wipeW, height.toFloat())
    }

    layerPaint.reset()
    layerPaint.isAntiAlias = true
    layerPaint.isFilterBitmap = true
    layerPaint.alpha = (totalAlpha * 255).toInt().coerceIn(0, 255)
    layerPaint.colorFilter = buildColorFilter(layer.colorAdjust)

    val asset = layer.asset
    when {
      layer.textSpec != null || asset?.kind == AssetKind.TEXT -> {
        drawTextLayer(canvas, width, height, layer, totalAlpha)
      }
      asset?.kind == AssetKind.VIDEO && !asset.localPath.isNullOrBlank() -> {
        val maxDim =
          when {
            isExport -> max(width, height).coerceIn(720, 2160)
            isPlayback -> max(width, height).coerceIn(480, 840)
            else -> max(width, height).coerceIn(720, 1280)
          }
        val bmp =
          frameCache.getVideoFrame(
            path = asset.localPath,
            timeUs = layer.sourceTimeUs,
            maxDimension = maxDim,
            exact = isExport,
            cacheResult = !isExport && !isPlayback,
            sequentialPlayback = isPlayback && !isExport,
          )
        if (bmp != null) {
          drawBitmapFitted(canvas, width, height, bmp, layerPaint)
          if (isExport) bmp.recycle()
        } else {
          drawGradientSolid(canvas, width, height, 0xFF1F3247L, 0xFF16202FL, totalAlpha)
        }
      }
      asset?.kind == AssetKind.IMAGE && !asset.localPath.isNullOrBlank() -> {
        val maxDim =
          if (isExport) max(width, height).coerceIn(720, 2160)
          else max(width, height).coerceIn(720, 1440)
        val bmp = frameCache.getImageBitmap(asset.localPath, maxDim)
        if (bmp != null) {
          drawBitmapFitted(canvas, width, height, bmp, layerPaint)
          if (isExport) bmp.recycle()
        } else {
          drawGradientSolid(canvas, width, height, 0xFF273D58L, 0xFF6B3B5BL, totalAlpha)
        }
      }
      asset?.kind == AssetKind.SHAPE -> {
        drawShapeOrb(canvas, width, height, asset.primaryColorLong, asset.secondaryColorLong, layer, totalAlpha)
      }
      else -> {
        val c1 = asset?.primaryColorLong ?: 0xFF273D58L
        val c2 = asset?.secondaryColorLong ?: 0xFF6B3B5BL
        drawGradientSolid(canvas, width, height, c1, c2, totalAlpha)
      }
    }

    if (!layer.effectSpec.bypassed) {
      drawEffects(canvas, width, height, layer, timestampUs)
    }

    if (layer.transitionType == TransitionType.LIGHT_LEAK && layer.transitionProgress < 0.99f) {
      val leakStrength = sin(layer.transitionProgress * PI.toFloat()).coerceIn(0f, 1f)
      fxPaint.reset()
      fxPaint.shader =
        RadialGradient(
          width * layer.transitionProgress,
          height * 0.35f,
          width * 0.75f,
          intArrayOf(
            Color.argb((leakStrength * 180).toInt(), 255, 204, 128),
            Color.argb((leakStrength * 90).toInt(), 67, 217, 232),
            Color.TRANSPARENT,
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.shader = null
      fxPaint.xfermode = null
    }

    if (layer.transitionType == TransitionType.FLASH && layer.transitionProgress < 0.99f) {
      val flashStrength = ((1f - layer.transitionProgress) * (1f - layer.transitionProgress)).coerceIn(0f, 1f)
      fxPaint.reset()
      fxPaint.color = Color.argb((flashStrength * 225).toInt(), 245, 250, 255)
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.xfermode = null
    }

    if (layer.transitionType == TransitionType.BLUR && layer.transitionProgress < 0.99f) {
      val blurStrength = (1f - layer.transitionProgress).coerceIn(0f, 1f)
      fxPaint.reset()
      fxPaint.shader =
        RadialGradient(
          width * 0.5f,
          height * 0.5f,
          max(width, height) * 0.7f,
          intArrayOf(
            Color.argb((blurStrength * 95).toInt(), 210, 235, 255),
            Color.argb((blurStrength * 135).toInt(), 120, 175, 220),
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.shader = null
    }

    canvas.restore()
  }

  private fun applyMaskIfNeeded(
    canvas: Canvas,
    width: Int,
    height: Int,
    layer: EvaluatedVisualLayer,
  ) {
    val mask = layer.maskSpec
    if (mask.shape == MaskShape.NONE) return
    val scale = mask.scale.coerceIn(0.2f, 1.2f)
    val path = Path()
    val cx = width * 0.5f
    val cy = height * 0.5f
    when (mask.shape) {
      MaskShape.CIRCLE -> {
        val radius = min(width, height) * 0.45f * scale
        path.addCircle(cx, cy, radius, Path.Direction.CW)
      }
      MaskShape.RECTANGLE -> {
        val halfW = width * 0.42f * scale
        val halfH = height * 0.42f * scale
        val rect = RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        val corner = min(width, height) * 0.06f
        path.addRoundRect(rect, corner, corner, Path.Direction.CW)
      }
      MaskShape.LINEAR -> {
        val splitH = height * (0.25f + 0.65f * scale)
        path.addRect(0f, 0f, width.toFloat(), splitH, Path.Direction.CW)
      }
      MaskShape.NONE -> Unit
    }
    canvas.clipPath(path)
  }

  private fun drawBitmapFitted(
    canvas: Canvas,
    canvasW: Int,
    canvasH: Int,
    bitmap: Bitmap,
    paint: Paint,
  ) {
    val scale = min(canvasW.toFloat() / bitmap.width, canvasH.toFloat() / bitmap.height)
    val drawW = bitmap.width * scale
    val drawH = bitmap.height * scale
    val left = (canvasW - drawW) * 0.5f
    val top = (canvasH - drawH) * 0.5f
    val dst = RectF(left, top, left + drawW, top + drawH)
    canvas.drawBitmap(bitmap, null, dst, paint)
  }

  private fun drawGradientSolid(
    canvas: Canvas,
    width: Int,
    height: Int,
    c1Long: Long,
    c2Long: Long,
    alpha: Float,
  ) {
    bgPaint.reset()
    bgPaint.isAntiAlias = true
    bgPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
    bgPaint.colorFilter = layerPaint.colorFilter
    bgPaint.shader =
      LinearGradient(
        0f,
        0f,
        width.toFloat(),
        height.toFloat(),
        c1Long.toInt(),
        c2Long.toInt(),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    bgPaint.shader = null
    bgPaint.colorFilter = null
  }

  private fun drawShapeOrb(
    canvas: Canvas,
    width: Int,
    height: Int,
    c1Long: Long,
    c2Long: Long,
    layer: EvaluatedVisualLayer,
    alpha: Float,
  ) {
    val cx = width * 0.5f
    val cy = height * 0.5f
    val radius = min(width, height) * 0.28f

    fxPaint.reset()
    fxPaint.isAntiAlias = true
    fxPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
    fxPaint.colorFilter = layerPaint.colorFilter
    fxPaint.shader =
      LinearGradient(
        cx - radius,
        cy - radius,
        cx + radius,
        cy + radius,
        c1Long.toInt(),
        c2Long.toInt(),
        Shader.TileMode.CLAMP,
      )
    if (layer.effectSpec.glowAmount > 0.05f) {
      fxPaint.maskFilter = BlurMaskFilter(radius * 0.25f * layer.effectSpec.glowAmount, BlurMaskFilter.Blur.SOLID)
    }

    val oval = RectF(cx - radius, cy - radius * 0.72f, cx + radius, cy + radius * 0.72f)
    canvas.drawOval(oval, fxPaint)
    fxPaint.shader = null
    fxPaint.maskFilter = null
    fxPaint.colorFilter = null
  }

  private fun drawTextLayer(
    canvas: Canvas,
    width: Int,
    height: Int,
    layer: EvaluatedVisualLayer,
    alpha: Float,
  ) {
    val spec = layer.textSpec ?: return
    textPaint.reset()
    textPaint.isAntiAlias = true
    textPaint.color = spec.colorLong.toInt()
    textPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
    textPaint.textAlign = Paint.Align.CENTER
    textPaint.typeface = if (spec.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    textPaint.letterSpacing = (spec.letterSpacing / 20f).coerceIn(0f, 0.5f)
    val scaledTextPx = (spec.fontSizeSp * (min(width, height) / 360f)).coerceIn(18f, 240f)
    textPaint.textSize = scaledTextPx
    if (spec.shadowEnabled) {
      textPaint.setShadowLayer(scaledTextPx * 0.25f, 0f, scaledTextPx * 0.08f, Color.argb(180, 0, 0, 0))
    }

    val yPos = height * 0.5f + scaledTextPx * 0.35f
    canvas.drawText(spec.text, width * 0.5f, yPos, textPaint)
  }

  private fun drawEffects(
    canvas: Canvas,
    width: Int,
    height: Int,
    layer: EvaluatedVisualLayer,
    timestampUs: Long,
  ) {
    val fx = layer.effectSpec

    if (fx.blurAmount > 0.02f) {
      fxPaint.reset()
      fxPaint.color = Color.argb((fx.blurAmount * 75).toInt().coerceIn(0, 120), 210, 230, 250)
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
    }

    if (fx.glowAmount > 0.02f) {
      fxPaint.reset()
      fxPaint.shader =
        RadialGradient(
          width * 0.5f,
          height * 0.45f,
          min(width, height) * 0.58f,
          intArrayOf(
            Color.argb((fx.glowAmount * 145).toInt().coerceIn(0, 180), 67, 217, 232),
            Color.argb((fx.glowAmount * 85).toInt().coerceIn(0, 120), 155, 131, 255),
            Color.TRANSPARENT,
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.shader = null
      fxPaint.xfermode = null
    }

    if (fx.vignetteAmount > 0.02f) {
      fxPaint.reset()
      fxPaint.shader =
        RadialGradient(
          width * 0.5f,
          height * 0.5f,
          min(width, height) * 0.78f,
          intArrayOf(
            Color.TRANSPARENT,
            Color.argb((fx.vignetteAmount * 210).toInt().coerceIn(0, 230), 6, 8, 12),
          ),
          floatArrayOf(0.45f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.shader = null
    }

    if (fx.distortionAmount > 0.02f) {
      fxPaint.reset()
      fxPaint.color = Color.argb((fx.distortionAmount * 65).toInt().coerceIn(0, 90), 67, 217, 232)
      val step = (height / 24).coerceAtLeast(10)
      var y = 0f
      while (y < height) {
        canvas.drawRect(0f, y, width.toFloat(), y + 2f, fxPaint)
        y += step
      }
    }

    if (fx.particlesAmount > 0.02f) {
      val count = (12 + fx.particlesAmount * 24).toInt()
      val tSec = timestampUs / 1_000_000f
      fxPaint.reset()
      fxPaint.isAntiAlias = true
      for (i in 0 until count) {
        val px = ((sin(i * 12.9898f + tSec * 0.6f) * 0.5f + 0.5f) * width)
        val py = (((i * 0.17f + tSec * (0.14f + (i % 5) * 0.04f)) % 1f) * height)
        val r = (min(width, height) * 0.005f) * (0.8f + (i % 3) * 0.6f)
        fxPaint.color =
          if (i % 2 == 0) Color.argb((fx.particlesAmount * 210).toInt().coerceIn(30, 230), 67, 217, 232)
          else Color.argb((fx.particlesAmount * 210).toInt().coerceIn(30, 230), 246, 198, 110)
        canvas.drawCircle(px, py, r, fxPaint)
      }
    }

    if (fx.lightStreakAmount > 0.02f) {
      val tPhase = (timestampUs / 1_500_000f) % 1f
      val streakX = width * (0.15f + 0.7f * cos(tPhase * PI.toFloat() * 2f) * 0.5f + 0.35f)
      fxPaint.reset()
      fxPaint.shader =
        LinearGradient(
          0f,
          height * 0.3f,
          width.toFloat(),
          height * 0.7f,
          intArrayOf(
            Color.TRANSPARENT,
            Color.argb((fx.lightStreakAmount * 150).toInt(), 67, 217, 232),
            Color.argb((fx.lightStreakAmount * 180).toInt(), 255, 255, 255),
            Color.TRANSPARENT,
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      canvas.drawRect(0f, height * 0.44f, streakX.coerceIn(width * 0.3f, width.toFloat()), height * 0.56f, fxPaint)
      fxPaint.shader = null
      fxPaint.xfermode = null
    }

    if (fx.chromaKeyAmount > 0.02f) {
      fxPaint.reset()
      fxPaint.shader =
        RadialGradient(
          width * 0.5f,
          height * 0.5f,
          min(width, height) * 0.72f,
          intArrayOf(
            Color.argb((fx.chromaKeyAmount * 36).toInt().coerceIn(0, 60), 46, 204, 113),
            Color.argb((fx.chromaKeyAmount * 125).toInt().coerceIn(0, 150), 22, 160, 100),
          ),
          floatArrayOf(0.4f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fxPaint)
      fxPaint.shader = null
    }

    val tSec = timestampUs / 1_000_000f

    if (fx.rgbGlitchAmount > 0.02f) {
      val sliceCount = (4 + fx.rgbGlitchAmount * 8).toInt()
      fxPaint.reset()
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      for (i in 0 until sliceCount) {
        val phase = sin(tSec * 24f + i * 3.7f)
        val y = ((i + 0.35f + phase * 0.2f) / sliceCount).coerceIn(0f, 0.94f) * height
        val h = height * (0.015f + 0.025f * fx.rgbGlitchAmount)
        val shift = phase * width * 0.055f * fx.rgbGlitchAmount
        fxPaint.color = Color.argb((fx.rgbGlitchAmount * 150).toInt().coerceIn(20, 180), 255, 45, 115)
        canvas.drawRect((shift).coerceAtLeast(0f), y, width + shift, y + h, fxPaint)
        fxPaint.color = Color.argb((fx.rgbGlitchAmount * 150).toInt().coerceIn(20, 180), 45, 235, 255)
        canvas.drawRect((-shift).coerceAtLeast(0f), y + h * 0.35f, width - shift, y + h * 1.25f, fxPaint)
      }
      fxPaint.xfermode = null
    }

    if (fx.neonEdgeAmount > 0.02f) {
      val pulse = 0.8f + 0.2f * sin(tSec * 5f)
      val strokeW = min(width, height) * (0.018f + 0.025f * fx.neonEdgeAmount)
      fxPaint.reset()
      fxPaint.isAntiAlias = true
      fxPaint.style = Paint.Style.STROKE
      fxPaint.strokeWidth = strokeW
      fxPaint.shader =
        LinearGradient(
          0f,
          0f,
          width.toFloat(),
          height.toFloat(),
          intArrayOf(
            Color.argb((fx.neonEdgeAmount * 220 * pulse).toInt().coerceIn(30, 240), 67, 217, 232),
            Color.argb((fx.neonEdgeAmount * 210 * pulse).toInt().coerceIn(30, 240), 196, 82, 255),
          ),
          null,
          Shader.TileMode.CLAMP,
        )
      fxPaint.maskFilter = BlurMaskFilter(strokeW * 0.85f, BlurMaskFilter.Blur.NORMAL)
      canvas.drawRect(strokeW * 0.6f, strokeW * 0.6f, width - strokeW * 0.6f, height - strokeW * 0.6f, fxPaint)
      fxPaint.shader = null
      fxPaint.maskFilter = null
      fxPaint.style = Paint.Style.FILL
    }

    if (fx.filmGrainAmount > 0.02f) {
      val frameSeed = (timestampUs / 41_666L).toInt()
      val grainCount = (45 + fx.filmGrainAmount * 95).toInt()
      fxPaint.reset()
      for (i in 0 until grainCount) {
        val gx = ((sin(i * 19.31f + frameSeed * 7.13f) * 0.5f + 0.5f) * width)
        val gy = ((cos(i * 27.73f + frameSeed * 11.47f) * 0.5f + 0.5f) * height)
        val bright = i % 2 == 0
        val alpha = (fx.filmGrainAmount * (if (bright) 95 else 110)).toInt().coerceIn(15, 130)
        fxPaint.color = if (bright) Color.argb(alpha, 245, 242, 232) else Color.argb(alpha, 12, 12, 16)
        canvas.drawRect(gx, gy, gx + 2.2f, gy + 2.2f, fxPaint)
      }
    }

    if (fx.vhsRetroAmount > 0.02f) {
      fxPaint.reset()
      val scanStep = (height / 36).coerceAtLeast(6)
      fxPaint.color = Color.argb((fx.vhsRetroAmount * 75).toInt().coerceIn(10, 95), 8, 12, 20)
      var sy = 0f
      while (sy < height) {
        canvas.drawRect(0f, sy, width.toFloat(), sy + 1.8f, fxPaint)
        sy += scanStep
      }
      val bandY = ((tSec * 0.38f) % 1f) * height
      fxPaint.color = Color.argb((fx.vhsRetroAmount * 110).toInt().coerceIn(20, 140), 255, 92, 196)
      canvas.drawRect(0f, bandY, width.toFloat(), bandY + height * 0.035f, fxPaint)
      fxPaint.color = Color.argb((fx.vhsRetroAmount * 85).toInt().coerceIn(15, 110), 67, 217, 232)
      canvas.drawRect(0f, bandY + height * 0.015f, width.toFloat(), bandY + height * 0.025f, fxPaint)
    }

    if (fx.prismBokehAmount > 0.02f) {
      val orbCount = 7
      fxPaint.reset()
      fxPaint.isAntiAlias = true
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      val bokehColors = intArrayOf(
        Color.rgb(67, 217, 232),
        Color.rgb(168, 118, 255),
        Color.rgb(255, 196, 102),
        Color.rgb(255, 107, 178),
      )
      for (i in 0 until orbCount) {
        val bx = ((0.12f + i * 0.13f + sin(tSec * 0.7f + i * 1.4f) * 0.08f) * width)
        val by = ((0.2f + ((i * 0.29f) % 0.65f) + cos(tSec * 0.5f + i) * 0.07f) * height)
        val br = min(width, height) * (0.06f + (i % 3) * 0.035f) * (0.65f + 0.55f * fx.prismBokehAmount)
        val col = bokehColors[i % bokehColors.size]
        val alpha = (fx.prismBokehAmount * 115).toInt().coerceIn(15, 145)
        fxPaint.shader =
          RadialGradient(
            bx,
            by,
            br,
            intArrayOf(
              Color.argb((alpha * 0.6f).toInt(), Color.red(col), Color.green(col), Color.blue(col)),
              Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col)),
              Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.75f, 1f),
            Shader.TileMode.CLAMP,
          )
        canvas.drawCircle(bx, by, br, fxPaint)
      }
      fxPaint.shader = null
      fxPaint.xfermode = null
    }

    if (fx.sparkleFlashAmount > 0.02f) {
      val starCount = (5 + fx.sparkleFlashAmount * 7).toInt()
      fxPaint.reset()
      fxPaint.isAntiAlias = true
      fxPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      for (i in 0 until starCount) {
        val twinkle = ((sin(tSec * 4.5f + i * 2.1f) * 0.5f + 0.5f)).coerceIn(0.25f, 1f)
        val sx = ((sin(i * 17.4f + 0.8f) * 0.5f + 0.5f) * width * 0.86f + width * 0.07f)
        val sy = ((cos(i * 23.1f + 0.4f) * 0.5f + 0.5f) * height * 0.82f + height * 0.09f)
        val arm = min(width, height) * (0.025f + 0.035f * fx.sparkleFlashAmount) * twinkle
        val starAlpha = (fx.sparkleFlashAmount * twinkle * 240).toInt().coerceIn(25, 255)
        fxPaint.color =
          if (i % 2 == 0) Color.argb(starAlpha, 255, 250, 225)
          else Color.argb(starAlpha, 140, 244, 255)
        val starPath = Path().apply {
          moveTo(sx, sy - arm)
          lineTo(sx + arm * 0.22f, sy - arm * 0.22f)
          lineTo(sx + arm, sy)
          lineTo(sx + arm * 0.22f, sy + arm * 0.22f)
          lineTo(sx, sy + arm)
          lineTo(sx - arm * 0.22f, sy + arm * 0.22f)
          lineTo(sx - arm, sy)
          lineTo(sx - arm * 0.22f, sy - arm * 0.22f)
          close()
        }
        canvas.drawPath(starPath, fxPaint)
      }
      fxPaint.xfermode = null
    }
  }

  private fun buildColorFilter(color: ColorAdjustSpec): ColorMatrixColorFilter? {
    val lut = color.lutPreset
    val hasWheels =
      color.shadowsWheel.redShift != 0f || color.shadowsWheel.blueShift != 0f || color.shadowsWheel.lumaOffset != 0f ||
        color.midtonesWheel.redShift != 0f || color.midtonesWheel.blueShift != 0f || color.midtonesWheel.lumaOffset != 0f ||
        color.highlightsWheel.redShift != 0f || color.highlightsWheel.blueShift != 0f || color.highlightsWheel.lumaOffset != 0f

    val isDefault =
      color.exposure == 0f &&
        color.contrast == 1f &&
        color.saturation == 1f &&
        color.temperature == 0f &&
        color.tint == 0f &&
        !hasWheels &&
        lut == LutPreset.NONE

    if (isDefault) return null

    var lutContrast = 1f
    var lutSat = 1f
    var lutR = 0f
    var lutG = 0f
    var lutB = 0f

    when (lut) {
      LutPreset.TEAL_ORANGE -> {
        lutContrast = 1.12f
        lutSat = 1.18f
        lutR = 14f
        lutG = 4f
        lutB = -10f
      }
      LutPreset.FILM_WARM -> {
        lutContrast = 1.06f
        lutSat = 0.94f
        lutR = 20f
        lutG = 8f
        lutB = -16f
      }
      LutPreset.MOODY_NOIR -> {
        lutContrast = 1.24f
        lutSat = 0.35f
        lutR = -8f
        lutG = -4f
        lutB = 8f
      }
      LutPreset.VIBRANT -> {
        lutContrast = 1.10f
        lutSat = 1.38f
      }
      LutPreset.CUSTOM_CUBE -> {
        color.customLut?.let { c ->
          lutContrast = c.contrastBoost
          lutSat = c.saturationBoost
          lutR = c.avgRedShift * 95f
          lutG = c.avgGreenShift * 95f
          lutB = c.avgBlueShift * 95f
        }
      }
      LutPreset.NONE -> Unit
    }

    val matrix = ColorMatrix()
    val sat = ColorMatrix().apply { setSaturation((color.saturation * lutSat).coerceIn(0f, 2.2f)) }
    matrix.postConcat(sat)

    val wheelLuma =
      (color.shadowsWheel.lumaOffset * 40f) +
        (color.midtonesWheel.lumaOffset * 55f) +
        (color.highlightsWheel.lumaOffset * 50f)

    val wheelR =
      (color.shadowsWheel.redShift * 28f) +
        (color.midtonesWheel.redShift * 38f) +
        (color.highlightsWheel.redShift * 34f)
    val wheelG =
      (color.shadowsWheel.greenShift * 28f) +
        (color.midtonesWheel.greenShift * 38f) +
        (color.highlightsWheel.greenShift * 34f)
    val wheelB =
      (color.shadowsWheel.blueShift * 28f) +
        (color.midtonesWheel.blueShift * 38f) +
        (color.highlightsWheel.blueShift * 34f)

    val c = (color.contrast * lutContrast).coerceIn(0.4f, 2.2f)
    val t = 128f * (1f - c) + color.exposure * 85f + wheelLuma
    val rWarm = color.temperature * 35f + wheelR + lutR
    val gTint = color.tint * 30f + wheelG + lutG
    val bCool = -color.temperature * 35f + wheelB + lutB

    val contrastMatrix =
      ColorMatrix(
        floatArrayOf(
          c, 0f, 0f, 0f, t + rWarm,
          0f, c, 0f, 0f, t + gTint,
          0f, 0f, c, 0f, t + bCool,
          0f, 0f, 0f, 1f, 0f,
        )
      )
    matrix.postConcat(contrastMatrix)
    return ColorMatrixColorFilter(matrix)
  }
}
