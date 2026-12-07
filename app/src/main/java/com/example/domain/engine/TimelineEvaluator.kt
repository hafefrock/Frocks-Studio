package com.example.domain.engine

import com.example.domain.model.AssetKind
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.BlendModeType
import com.example.domain.model.Clip
import com.example.domain.model.ColorAdjustSpec
import com.example.domain.model.EasingType
import com.example.domain.model.EffectSpec
import com.example.domain.model.MaskSpec
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.TextSpec
import com.example.domain.model.TrackType
import com.example.domain.model.TransformKeyframe
import com.example.domain.model.TransformSpec
import com.example.domain.model.TransitionType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin

data class EvaluatedVisualLayer(
  val clipId: String,
  val trackId: String,
  val trackType: TrackType,
  val asset: MediaAsset?,
  val sourceTimeUs: Long,
  val clipProgress: Float,
  val blendMode: BlendModeType,
  val transform: TransformSpec,
  val colorAdjust: ColorAdjustSpec,
  val effectSpec: EffectSpec,
  val maskSpec: MaskSpec,
  val textSpec: TextSpec?,
  val transitionType: TransitionType,
  val transitionProgress: Float,
)

data class EvaluatedAudioLayer(
  val clipId: String,
  val trackId: String,
  val asset: MediaAsset,
  val sourceTimeUs: Long,
  val effectiveVolume: Float,
)

data class EvaluatedFrame(
  val timestampUs: Long,
  val visualLayers: List<EvaluatedVisualLayer>,
  val audioLayers: List<EvaluatedAudioLayer>,
)

object TimelineEvaluator {

  fun evaluate(project: Project, playheadUs: Long): EvaluatedFrame {
    val tUs = playheadUs.coerceAtLeast(0L)
    val sortedTracks = project.tracks.sortedBy { it.order }
    val allClipsById = sortedTracks.flatMap { it.clips }.associateBy { it.id }

    val visualLayers = mutableListOf<EvaluatedVisualLayer>()
    val rawAudioCandidates = mutableListOf<Pair<Clip, EvaluatedAudioLayer>>()

    for (track in sortedTracks) {
      val activeClips =
        track.clips.filter { clip ->
          tUs >= clip.timelineStartUs && tUs < clip.timelineEndUs
        }

      for (clip in activeClips) {
        val asset = project.assets[clip.assetId]
        val localOffsetUs = (tUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
        val sourceTimeUs =
          (clip.sourceInUs + (localOffsetUs * clip.speed).roundToLong())
            .coerceIn(clip.sourceInUs, clip.sourceOutUs)
        val clipProgress =
          (localOffsetUs.toFloat() / clip.timelineDurationUs.coerceAtLeast(1L)).coerceIn(0f, 1f)

        if (!track.hidden && track.type != TrackType.AUDIO && asset?.kind != AssetKind.AUDIO) {
          val evaluatedTransform = resolveParentedTransform(clip, allClipsById, tUs, mutableSetOf())
          val transDurUs = clip.transitionIn.durationUs.coerceIn(100_000L, clip.timelineDurationUs)
          val transProgress =
            if (clip.transitionIn.type == TransitionType.NONE || localOffsetUs >= transDurUs) {
              1f
            } else {
              applyEasing(
                (localOffsetUs.toFloat() / transDurUs).coerceIn(0f, 1f),
                clip.transitionIn.easing,
              ).coerceIn(0f, 1f)
            }

          visualLayers +=
            EvaluatedVisualLayer(
              clipId = clip.id,
              trackId = track.id,
              trackType = track.type,
              asset = asset,
              sourceTimeUs = sourceTimeUs,
              clipProgress = clipProgress,
              blendMode = clip.blendMode,
              transform = evaluatedTransform,
              colorAdjust = clip.colorAdjust,
              effectSpec = clip.effectSpec,
              maskSpec = clip.maskSpec,
              textSpec = clip.textSpec,
              transitionType = clip.transitionIn.type,
              transitionProgress = transProgress,
            )
        }

        if (!track.muted && !clip.audioSpec.muted && asset != null && (track.type == TrackType.AUDIO || asset.hasAudio)) {
          val volume = computeAudioEnvelope(clip, localOffsetUs)
          if (volume > 0.001f) {
            rawAudioCandidates +=
              clip to
                EvaluatedAudioLayer(
                  clipId = clip.id,
                  trackId = track.id,
                  asset = asset,
                  sourceTimeUs = sourceTimeUs,
                  effectiveVolume = volume,
                )
          }
        }
      }
    }

    // Auto Ducking: if any non-ducking audio layer is active, duck clips marked autoDucking = true
    val hasPrimaryVoiceOrVideo = rawAudioCandidates.any { (c, _) -> !c.audioSpec.autoDucking }
    val audioLayers =
      rawAudioCandidates.map { (clip, layer) ->
        if (hasPrimaryVoiceOrVideo && clip.audioSpec.autoDucking) {
          layer.copy(
            effectiveVolume = (layer.effectiveVolume * clip.audioSpec.duckLevel.coerceIn(0.1f, 1f))
          )
        } else {
          layer
        }
      }

    return EvaluatedFrame(
      timestampUs = tUs,
      visualLayers = visualLayers,
      audioLayers = audioLayers,
    )
  }

  private fun resolveParentedTransform(
    clip: Clip,
    allClipsById: Map<String, Clip>,
    playheadUs: Long,
    visited: MutableSet<String>,
  ): TransformSpec {
    val localOffset = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
    val own = interpolateTransform(clip, localOffset)
    val parentId = clip.parentClipId ?: return own
    if (!visited.add(clip.id)) return own
    val parent = allClipsById[parentId] ?: return own

    val parentTransform = resolveParentedTransform(parent, allClipsById, playheadUs, visited)
    val rad = Math.toRadians(parentTransform.rotationDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val scaledX = own.posX * parentTransform.scale
    val scaledY = own.posY * parentTransform.scale
    val rotatedX = scaledX * cosA - scaledY * sinA
    val rotatedY = scaledX * sinA + scaledY * cosA

    return own.copy(
      posX = parentTransform.posX + rotatedX,
      posY = parentTransform.posY + rotatedY,
      scale = (own.scale * parentTransform.scale).coerceIn(0.05f, 4f),
      rotationDeg = own.rotationDeg + parentTransform.rotationDeg,
      opacity = (own.opacity * parentTransform.opacity).coerceIn(0f, 1f),
    )
  }

  fun interpolateTransform(clip: Clip, localOffsetUs: Long): TransformSpec {
    val kfs = clip.keyframes.sortedBy { it.timeOffsetUs }
    if (kfs.isEmpty()) return clip.transform
    if (kfs.size == 1) {
      val k = kfs.first()
      return clip.transform.copy(
        posX = k.posX,
        posY = k.posY,
        scale = k.scale,
        rotationDeg = k.rotationDeg,
        opacity = k.opacity,
      )
    }

    if (localOffsetUs <= kfs.first().timeOffsetUs) {
      val k = kfs.first()
      return clip.transform.copy(posX = k.posX, posY = k.posY, scale = k.scale, rotationDeg = k.rotationDeg, opacity = k.opacity)
    }
    if (localOffsetUs >= kfs.last().timeOffsetUs) {
      val k = kfs.last()
      return clip.transform.copy(posX = k.posX, posY = k.posY, scale = k.scale, rotationDeg = k.rotationDeg, opacity = k.opacity)
    }

    var left: TransformKeyframe = kfs.first()
    var right: TransformKeyframe = kfs.last()
    for (i in 0 until kfs.lastIndex) {
      val a = kfs[i]
      val b = kfs[i + 1]
      if (localOffsetUs in a.timeOffsetUs..b.timeOffsetUs) {
        left = a
        right = b
        break
      }
    }

    val span = (right.timeOffsetUs - left.timeOffsetUs).coerceAtLeast(1L)
    val rawT = ((localOffsetUs - left.timeOffsetUs).toFloat() / span).coerceIn(0f, 1f)
    val eased = applyEasing(rawT, right.easing, right.bezier)

    return clip.transform.copy(
      posX = lerp(left.posX, right.posX, eased),
      posY = lerp(left.posY, right.posY, eased),
      scale = lerp(left.scale, right.scale, eased),
      rotationDeg = lerp(left.rotationDeg, right.rotationDeg, eased),
      opacity = lerp(left.opacity, right.opacity, eased).coerceIn(0f, 1f),
    )
  }

  fun applyEasing(
    t: Float,
    easing: EasingType,
    bezier: BezierCurveSpec = BezierCurveSpec(),
  ): Float {
    val x = t.coerceIn(0f, 1f)
    return when (easing) {
      EasingType.LINEAR -> x
      EasingType.EASE_IN -> x * x * x
      EasingType.EASE_OUT -> 1f - (1f - x).pow(3f)
      EasingType.EASE_IN_OUT ->
        if (x < 0.5f) 4f * x * x * x else 1f - ((-2f * x + 2f).pow(3f) / 2f)
      EasingType.SPRING -> {
        val damping = 6f
        val freq = 10f
        (1f - exp(-damping * x) * cos(freq * x * PI.toFloat() * 0.5f)).coerceIn(0f, 1.12f)
      }
      EasingType.CUSTOM_BEZIER -> evaluateCubicBezier(x, bezier)
    }
  }

  private fun evaluateCubicBezier(targetX: Float, curve: BezierCurveSpec): Float {
    if (targetX <= 0f) return 0f
    if (targetX >= 1f) return 1f
    val x1 = curve.x1.coerceIn(0.01f, 0.99f)
    val x2 = curve.x2.coerceIn(0.01f, 0.99f)
    var low = 0f
    var high = 1f
    var u = targetX
    repeat(12) {
      val xVal = cubicAt(u, x1, x2)
      if (xVal < targetX) low = u else high = u
      u = (low + high) * 0.5f
    }
    return cubicAt(u, curve.y1.coerceIn(-0.4f, 1.4f), curve.y2.coerceIn(-0.4f, 1.4f))
  }

  private fun cubicAt(u: Float, p1: Float, p2: Float): Float {
    val inv = 1f - u
    return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
  }

  fun computeAudioEnvelope(clip: Clip, localOffsetUs: Long): Float {
    val base = clip.audioSpec.volume.coerceIn(0f, 1.5f)
    val fadeIn = clip.audioSpec.fadeInUs.coerceIn(0L, clip.timelineDurationUs)
    val fadeOut = clip.audioSpec.fadeOutUs.coerceIn(0L, clip.timelineDurationUs)
    val inGain = if (fadeIn > 0L && localOffsetUs < fadeIn) localOffsetUs.toFloat() / fadeIn else 1f
    val remaining = (clip.timelineDurationUs - localOffsetUs).coerceAtLeast(0L)
    val outGain = if (fadeOut > 0L && remaining < fadeOut) remaining.toFloat() / fadeOut else 1f
    return (base * inGain * outGain).coerceIn(0f, 1.5f)
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
