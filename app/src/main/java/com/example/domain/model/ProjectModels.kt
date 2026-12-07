package com.example.domain.model

import com.squareup.moshi.JsonClass
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

const val CURRENT_SCHEMA_VERSION = 2

@JsonClass(generateAdapter = true)
data class Project(
  val id: String = UUID.randomUUID().toString(),
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val name: String = "Frocks 01",
  val frameRate: Int = 30,
  val canvasWidth: Int = 1080,
  val canvasHeight: Int = 1920,
  val tracks: List<Track> = emptyList(),
  val assets: Map<String, MediaAsset> = emptyMap(),
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
) {
  val totalDurationUs: Long
    get() =
      tracks
        .flatMap { it.clips }
        .maxOfOrNull { it.timelineEndUs }
        ?.coerceAtLeast(5_000_000L)
        ?: 15_000_000L

  val aspectRatioLabel: String
    get() =
      when {
        canvasWidth * 16 == canvasHeight * 9 -> "9:16"
        canvasWidth * 9 == canvasHeight * 16 -> "16:9"
        canvasWidth == canvasHeight -> "1:1"
        canvasWidth * 3 == canvasHeight * 4 -> "4:3"
        canvasWidth == 1920 && canvasHeight == 822 -> "21:9"
        canvasWidth * 9 == canvasHeight * 21 -> "21:9"
        else -> "${canvasWidth}×${canvasHeight}"
      }
}

enum class AspectRatioPreset(val width: Int, val height: Int, val label: String) {
  PORTRAIT_9_16(1080, 1920, "9:16"),
  LANDSCAPE_16_9(1920, 1080, "16:9"),
  SQUARE_1_1(1080, 1080, "1:1"),
  CLASSIC_4_3(1440, 1080, "4:3"),
  CINEMA_21_9(1920, 822, "21:9"),
}

enum class AssetKind {
  VIDEO,
  IMAGE,
  AUDIO,
  SOLID,
  SHAPE,
  TEXT,
}

@JsonClass(generateAdapter = true)
data class MediaAsset(
  val id: String = UUID.randomUUID().toString(),
  val kind: AssetKind,
  val displayName: String,
  val localPath: String? = null,
  val durationUs: Long = 5_000_000L,
  val width: Int = 1080,
  val height: Int = 1920,
  val rotationDegrees: Int = 0,
  val hasAudio: Boolean = false,
  val primaryColorLong: Long = 0xFF1B2B42L,
  val secondaryColorLong: Long = 0xFF6B3B5BL,
  val waveformSamples: List<Float> = emptyList(),
)

enum class TrackType {
  VIDEO,
  TEXT,
  AUDIO,
  FX,
}

@JsonClass(generateAdapter = true)
data class Track(
  val id: String = UUID.randomUUID().toString(),
  val type: TrackType,
  val name: String,
  val order: Int,
  val muted: Boolean = false,
  val hidden: Boolean = false,
  val locked: Boolean = false,
  val clips: List<Clip> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class TransformSpec(
  val posX: Float = 0f,
  val posY: Float = 0f,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val opacity: Float = 1f,
  val anchorX: Float = 0.5f, // 0f..1f pivot inside canvas
  val anchorY: Float = 0.5f,
)

enum class BlendModeType {
  NORMAL,
  SCREEN,
  MULTIPLY,
  ADD,
  OVERLAY,
}

enum class LutPreset {
  NONE,
  TEAL_ORANGE,
  FILM_WARM,
  MOODY_NOIR,
  VIBRANT,
  CUSTOM_CUBE,
}

@JsonClass(generateAdapter = true)
data class ColorWheelTint(
  val redShift: Float = 0f, // -1f..1f
  val greenShift: Float = 0f,
  val blueShift: Float = 0f,
  val lumaOffset: Float = 0f, // -0.5f..0.5f
)

@JsonClass(generateAdapter = true)
data class CustomLutSpec(
  val name: String = "",
  val avgRedShift: Float = 0f,
  val avgGreenShift: Float = 0f,
  val avgBlueShift: Float = 0f,
  val contrastBoost: Float = 1f,
  val saturationBoost: Float = 1f,
)

@JsonClass(generateAdapter = true)
data class ColorAdjustSpec(
  val exposure: Float = 0f,
  val contrast: Float = 1f,
  val saturation: Float = 1f,
  val temperature: Float = 0f,
  val tint: Float = 0f,
  val shadowsWheel: ColorWheelTint = ColorWheelTint(),
  val midtonesWheel: ColorWheelTint = ColorWheelTint(),
  val highlightsWheel: ColorWheelTint = ColorWheelTint(),
  val lutPreset: LutPreset = LutPreset.NONE,
  val customLut: CustomLutSpec? = null,
)

@JsonClass(generateAdapter = true)
data class EffectSpec(
  val blurAmount: Float = 0f,
  val glowAmount: Float = 0f,
  val vignetteAmount: Float = 0f,
  val distortionAmount: Float = 0f,
  val particlesAmount: Float = 0f,
  val lightStreakAmount: Float = 0f,
  val chromaKeyAmount: Float = 0f,
  val rgbGlitchAmount: Float = 0f,
  val neonEdgeAmount: Float = 0f,
  val filmGrainAmount: Float = 0f,
  val vhsRetroAmount: Float = 0f,
  val prismBokehAmount: Float = 0f,
  val cameraShakeAmount: Float = 0f,
  val sparkleFlashAmount: Float = 0f,
  val bypassed: Boolean = false,
) {
  fun resetFx(): EffectSpec =
    copy(
      blurAmount = 0f,
      glowAmount = 0f,
      vignetteAmount = 0f,
      distortionAmount = 0f,
    )

  fun resetVfx(): EffectSpec =
    copy(
      particlesAmount = 0f,
      lightStreakAmount = 0f,
      chromaKeyAmount = 0f,
      rgbGlitchAmount = 0f,
      neonEdgeAmount = 0f,
      filmGrainAmount = 0f,
      vhsRetroAmount = 0f,
      prismBokehAmount = 0f,
      cameraShakeAmount = 0f,
      sparkleFlashAmount = 0f,
    )
}

enum class MaskShape {
  NONE,
  CIRCLE,
  RECTANGLE,
  LINEAR,
}

@JsonClass(generateAdapter = true)
data class MaskSpec(
  val shape: MaskShape = MaskShape.NONE,
  val feather: Float = 0.15f,
  val scale: Float = 0.78f,
)

enum class TransitionType {
  NONE,
  DISSOLVE,
  SLIDE,
  ZOOM,
  LIGHT_LEAK,
  FLASH,
  WIPE,
  BLUR,
}

@JsonClass(generateAdapter = true)
data class TransitionSpec(
  val type: TransitionType = TransitionType.NONE,
  val durationUs: Long = 600_000L,
  val easing: EasingType = EasingType.EASE_OUT,
)

@JsonClass(generateAdapter = true)
data class AudioSpec(
  val volume: Float = 1f,
  val fadeInUs: Long = 0L,
  val fadeOutUs: Long = 0L,
  val muted: Boolean = false,
  val autoDucking: Boolean = false,
  val duckLevel: Float = 0.42f,
)

@JsonClass(generateAdapter = true)
data class TextSpec(
  val text: String = "FROCKS STUDIO",
  val fontSizeSp: Float = 28f,
  val colorLong: Long = 0xFFFFFFFFL,
  val shadowEnabled: Boolean = true,
  val isBold: Boolean = true,
  val letterSpacing: Float = 2f,
)

enum class EasingType {
  LINEAR,
  EASE_IN,
  EASE_OUT,
  EASE_IN_OUT,
  SPRING,
  CUSTOM_BEZIER,
}

@JsonClass(generateAdapter = true)
data class BezierCurveSpec(
  val x1: Float = 0.25f,
  val y1: Float = 0.1f,
  val x2: Float = 0.25f,
  val y2: Float = 1.0f,
)

@JsonClass(generateAdapter = true)
data class TransformKeyframe(
  val timeOffsetUs: Long,
  val posX: Float,
  val posY: Float,
  val scale: Float,
  val rotationDeg: Float,
  val opacity: Float,
  val easing: EasingType = EasingType.EASE_IN_OUT,
  val bezier: BezierCurveSpec = BezierCurveSpec(),
)

@JsonClass(generateAdapter = true)
data class Clip(
  val id: String = UUID.randomUUID().toString(),
  val assetId: String,
  val label: String,
  val sourceInUs: Long = 0L,
  val sourceOutUs: Long = 5_000_000L,
  val timelineStartUs: Long = 0L,
  val speed: Float = 1f,
  val parentClipId: String? = null,
  val blendMode: BlendModeType = BlendModeType.NORMAL,
  val transform: TransformSpec = TransformSpec(),
  val colorAdjust: ColorAdjustSpec = ColorAdjustSpec(),
  val effectSpec: EffectSpec = EffectSpec(),
  val maskSpec: MaskSpec = MaskSpec(),
  val transitionIn: TransitionSpec = TransitionSpec(),
  val audioSpec: AudioSpec = AudioSpec(),
  val textSpec: TextSpec? = null,
  val keyframes: List<TransformKeyframe> = emptyList(),
) {
  val sourceSpanUs: Long
    get() = (sourceOutUs - sourceInUs).coerceAtLeast(100_000L)

  val timelineDurationUs: Long
    get() = (sourceSpanUs / speed.coerceIn(0.25f, 4f)).roundToLong().coerceAtLeast(100_000L)

  val timelineEndUs: Long
    get() = timelineStartUs + timelineDurationUs
}

enum class ExportResolution(val shortSidePx: Int) {
  ORIGINAL(0),
  RES_720P(720),
  RES_1080P(1080);

  fun scaledDimensions(project: Project): Pair<Int, Int> {
    if (this == ORIGINAL) {
      // Use the highest native resolution among project video/image assets or project canvas
      val maxVideoOrImage =
        project.tracks
          .flatMap { it.clips }
          .mapNotNull { project.assets[it.assetId] }
          .filter { (it.kind == AssetKind.VIDEO || it.kind == AssetKind.IMAGE) && it.width > 0 && it.height > 0 }
          .maxByOrNull { it.width * it.height }

      val baseW = maxVideoOrImage?.width ?: project.canvasWidth
      val baseH = maxVideoOrImage?.height ?: project.canvasHeight
      val aspect = project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)
      val targetShort = minOf(baseW, baseH).coerceIn(480, 2160)
      return computePairForShortSide(targetShort, aspect, project.canvasWidth <= project.canvasHeight)
    }

    val aspect = project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)
    return computePairForShortSide(shortSidePx, aspect, project.canvasWidth <= project.canvasHeight)
  }

  private fun computePairForShortSide(shortSide: Int, aspect: Float, isPortraitOrSquare: Boolean): Pair<Int, Int> {
    return if (isPortraitOrSquare) {
      val w = ((shortSide / 2f).roundToLong().toInt().coerceAtLeast(8)) * 2
      val h = (((w / aspect) / 2f).roundToLong().toInt().coerceAtLeast(8)) * 2
      w to h
    } else {
      val h = ((shortSide / 2f).roundToLong().toInt().coerceAtLeast(8)) * 2
      val w = (((h * aspect) / 2f).roundToLong().toInt().coerceAtLeast(8)) * 2
      w to h
    }
  }
}

data class ExportSettings(
  val resolution: ExportResolution = ExportResolution.ORIGINAL,
  val fps: Int = 30,
  val bitrateMbps: Int = 10,
) {
  fun estimatedSizeMb(durationUs: Long): Float {
    val seconds = (durationUs / 1_000_000f).coerceAtLeast(1f)
    return (seconds * (bitrateMbps + 0.128f)) / 8f
  }
}

fun formatTimecode(timeUs: Long, fps: Int = 30): String {
  val clampedUs = timeUs.coerceAtLeast(0L)
  val totalSeconds = clampedUs / 1_000_000L
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  val safeFps = fps.coerceIn(1, 120)
  val frame = ((clampedUs % 1_000_000L) * safeFps / 1_000_000L).coerceIn(0L, (safeFps - 1).toLong())
  return String.format(Locale.US, "%02d:%02d:%02d:%02d", hours, minutes, seconds, frame)
}

fun formatSecondsShort(timeUs: Long): String {
  val secs = timeUs.coerceAtLeast(0L) / 1_000_000f
  return String.format(Locale.US, "%.1fs", secs)
}
