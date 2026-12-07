package com.example.domain.engine

import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.BlendModeType
import com.example.domain.model.Clip
import com.example.domain.model.EasingType
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.Track
import com.example.domain.model.TrackType
import com.example.domain.model.TransformKeyframe
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

class CommandHistory(private val maxEntries: Int = 50) {
  private val undoStack = ArrayDeque<Project>()
  private val redoStack = ArrayDeque<Project>()

  val canUndo: Boolean
    get() = undoStack.isNotEmpty()

  val canRedo: Boolean
    get() = redoStack.isNotEmpty()

  fun record(previousState: Project) {
    undoStack.addLast(previousState)
    if (undoStack.size > maxEntries) {
      undoStack.removeFirst()
    }
    redoStack.clear()
  }

  fun undo(currentState: Project): Project? {
    if (undoStack.isEmpty()) return null
    val prev = undoStack.removeLast()
    redoStack.addLast(currentState)
    return prev
  }

  fun redo(currentState: Project): Project? {
    if (redoStack.isEmpty()) return null
    val next = redoStack.removeLast()
    undoStack.addLast(currentState)
    return next
  }

  fun clear() {
    undoStack.clear()
    redoStack.clear()
  }
}

object TimelineMutator {

  fun addAssetClip(
    project: Project,
    asset: MediaAsset,
    trackType: TrackType,
    playheadUs: Long,
    clipLabel: String = asset.displayName,
    customText: com.example.domain.model.TextSpec? = null,
  ): Pair<Project, Clip> {
    val targetTrack =
      project.tracks.firstOrNull { it.type == trackType && !it.locked }
        ?: Track(
          type = trackType,
          name = "${trackType.name.lowercase().replaceFirstChar { it.uppercase() }} ${project.tracks.size + 1}",
          order = project.tracks.size,
        )

    val hasTrack = project.tracks.any { it.id == targetTrack.id }
    val placementUs = findNonOverlappingStart(targetTrack.clips, playheadUs.coerceAtLeast(0L), asset.durationUs)

    val newClip =
      Clip(
        assetId = asset.id,
        label = clipLabel,
        sourceInUs = 0L,
        sourceOutUs = asset.durationUs.coerceAtLeast(500_000L),
        timelineStartUs = placementUs,
        textSpec = customText,
      )

    val updatedTrack = targetTrack.copy(clips = (targetTrack.clips + newClip).sortedBy { it.timelineStartUs })
    val updatedTracks =
      if (hasTrack) {
        project.tracks.map { if (it.id == updatedTrack.id) updatedTrack else it }
      } else {
        project.tracks + updatedTrack
      }

    // If this is the first imported real video clip and project still only had template sizes,
    // adopt native video canvas aspect ratio automatically while preserving original resolution.
    val hasPriorRealVideo =
      project.assets.values.any { it.kind == com.example.domain.model.AssetKind.VIDEO }
    val updatedProject =
      if (!hasPriorRealVideo && asset.kind == com.example.domain.model.AssetKind.VIDEO && asset.width > 0 && asset.height > 0) {
        project.copy(
          canvasWidth = asset.width,
          canvasHeight = asset.height,
          assets = project.assets + (asset.id to asset),
          tracks = updatedTracks,
          updatedAtMs = System.currentTimeMillis(),
        )
      } else {
        project.copy(
          assets = project.assets + (asset.id to asset),
          tracks = updatedTracks,
          updatedAtMs = System.currentTimeMillis(),
        )
      }
    return updatedProject to newClip
  }

  fun updateCanvasPreset(project: Project, preset: AspectRatioPreset): Project =
    project.copy(
      canvasWidth = preset.width,
      canvasHeight = preset.height,
      updatedAtMs = System.currentTimeMillis(),
    )

  fun moveClipWithSnap(
    project: Project,
    clipId: String,
    rawStartUs: Long,
    playheadUs: Long,
    snapEnabled: Boolean,
    snapThresholdUs: Long = 220_000L,
  ): Project {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.locked) return project
    val clip = track.clips.first { it.id == clipId }

    var candidateStart = rawStartUs.coerceAtLeast(0L)
    if (snapEnabled) {
      val snapTargets = mutableListOf(0L, playheadUs)
      project.tracks.flatMap { it.clips }.forEach { other ->
        if (other.id != clipId) {
          snapTargets += other.timelineStartUs
          snapTargets += other.timelineEndUs
        }
      }
      val nearestStart = snapTargets.minByOrNull { abs(it - candidateStart) }
      val nearestEnd = snapTargets.minByOrNull { abs(it - (candidateStart + clip.timelineDurationUs)) }
      val distStart = nearestStart?.let { abs(it - candidateStart) } ?: Long.MAX_VALUE
      val distEnd = nearestEnd?.let { abs(it - (candidateStart + clip.timelineDurationUs)) } ?: Long.MAX_VALUE

      if (distStart <= snapThresholdUs && distStart <= distEnd && nearestStart != null) {
        candidateStart = nearestStart.coerceAtLeast(0L)
      } else if (distEnd <= snapThresholdUs && nearestEnd != null) {
        candidateStart = (nearestEnd - clip.timelineDurationUs).coerceAtLeast(0L)
      }
    }

    return updateClip(project, clipId) { it.copy(timelineStartUs = candidateStart) }
  }

  fun trimClipStart(project: Project, clipId: String, deltaUs: Long): Project {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.locked) return project
    val minDurationUs = 250_000L

    return updateClip(project, clipId) { clip ->
      val maxDelta = clip.timelineDurationUs - minDurationUs
      val minDelta = maxOf(-clip.timelineStartUs, -(clip.sourceInUs / clip.speed).roundToLong())
      val clampedDelta = deltaUs.coerceIn(minDelta, maxDelta)
      val sourceDelta = (clampedDelta * clip.speed).roundToLong()
      val shiftedKeyframes =
        clip.keyframes.mapNotNull { kf ->
          val newOffset = kf.timeOffsetUs - clampedDelta
          if (newOffset in 0L..(clip.timelineDurationUs - clampedDelta)) {
            kf.copy(timeOffsetUs = newOffset)
          } else {
            null
          }
        }
      clip.copy(
        timelineStartUs = (clip.timelineStartUs + clampedDelta).coerceAtLeast(0L),
        sourceInUs = (clip.sourceInUs + sourceDelta).coerceAtLeast(0L),
        keyframes = shiftedKeyframes,
      )
    }
  }

  fun trimClipEnd(project: Project, clipId: String, deltaUs: Long): Project {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.locked) return project
    val minDurationUs = 250_000L

    return updateClip(project, clipId) { clip ->
      val asset = project.assets[clip.assetId]
      val maxAssetSourceOut =
        if (asset != null && (asset.kind == com.example.domain.model.AssetKind.VIDEO || asset.kind == com.example.domain.model.AssetKind.AUDIO)) {
          asset.durationUs
        } else {
          300_000_000L
        }
      val newDurationUs = (clip.timelineDurationUs + deltaUs).coerceAtLeast(minDurationUs)
      val newSourceOut =
        (clip.sourceInUs + (newDurationUs * clip.speed).roundToLong())
          .coerceIn(clip.sourceInUs + (minDurationUs * clip.speed).roundToLong(), maxAssetSourceOut.coerceAtLeast(clip.sourceInUs + minDurationUs))
      val finalDuration = ((newSourceOut - clip.sourceInUs) / clip.speed).roundToLong()
      clip.copy(
        sourceOutUs = newSourceOut,
        keyframes = clip.keyframes.filter { it.timeOffsetUs <= finalDuration },
      )
    }
  }

  fun splitClipAtPlayhead(project: Project, clipId: String, playheadUs: Long): Pair<Project, Clip?> {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project to null
    if (track.locked) return project to null
    val clip = track.clips.first { it.id == clipId }

    val minSegmentUs = 200_000L
    if (playheadUs <= clip.timelineStartUs + minSegmentUs || playheadUs >= clip.timelineEndUs - minSegmentUs) {
      return project to null
    }

    val splitOffsetUs = playheadUs - clip.timelineStartUs
    val splitSourceUs = (clip.sourceInUs + (splitOffsetUs * clip.speed).roundToLong()).coerceIn(clip.sourceInUs, clip.sourceOutUs)

    val leftClip =
      clip.copy(
        sourceOutUs = splitSourceUs,
        keyframes = clip.keyframes.filter { it.timeOffsetUs <= splitOffsetUs },
      )

    val rightClip =
      clip.copy(
        id = UUID.randomUUID().toString(),
        label = "${clip.label} (2)",
        sourceInUs = splitSourceUs,
        timelineStartUs = playheadUs,
        keyframes =
          clip.keyframes
            .filter { it.timeOffsetUs >= splitOffsetUs }
            .map { it.copy(timeOffsetUs = it.timeOffsetUs - splitOffsetUs) },
      )

    val updatedTracks =
      project.tracks.map { t ->
        if (t.id == track.id) {
          t.copy(
            clips =
              t.clips
                .flatMap { if (it.id == clipId) listOf(leftClip, rightClip) else listOf(it) }
                .sortedBy { it.timelineStartUs }
          )
        } else {
          t
        }
      }

    return project.copy(tracks = updatedTracks, updatedAtMs = System.currentTimeMillis()) to rightClip
  }

  fun duplicateClip(project: Project, clipId: String): Pair<Project, Clip?> {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project to null
    if (track.locked) return project to null
    val clip = track.clips.first { it.id == clipId }

    val nextStart = findNonOverlappingStart(track.clips, clip.timelineEndUs, clip.timelineDurationUs)
    val copyClip =
      clip.copy(
        id = UUID.randomUUID().toString(),
        label = "${clip.label} Copy",
        timelineStartUs = nextStart,
      )

    val updatedTracks =
      project.tracks.map { t ->
        if (t.id == track.id) {
          t.copy(clips = (t.clips + copyClip).sortedBy { it.timelineStartUs })
        } else {
          t
        }
      }
    return project.copy(tracks = updatedTracks, updatedAtMs = System.currentTimeMillis()) to copyClip
  }

  fun deleteClip(project: Project, clipId: String): Project {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.locked) return project

    val updatedTracks =
      project.tracks.map { t ->
        val filtered = t.clips.filterNot { it.id == clipId }.map { c ->
          if (c.parentClipId == clipId) c.copy(parentClipId = null) else c
        }
        if (t.id == track.id) t.copy(clips = filtered) else t.copy(clips = filtered)
      }
    return project.copy(tracks = updatedTracks, updatedAtMs = System.currentTimeMillis())
  }

  fun updateClip(project: Project, clipId: String, transform: (Clip) -> Clip): Project {
    val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.locked) return project
    val updatedTracks =
      project.tracks.map { t ->
        if (t.id == track.id) {
          t.copy(
            clips =
              t.clips
                .map { if (it.id == clipId) transform(it) else it }
                .sortedBy { it.timelineStartUs }
          )
        } else {
          t
        }
      }
    return project.copy(tracks = updatedTracks, updatedAtMs = System.currentTimeMillis())
  }

  fun updateBlendMode(project: Project, clipId: String, mode: BlendModeType): Project =
    updateClip(project, clipId) { it.copy(blendMode = mode) }

  fun updateParentClip(project: Project, clipId: String, parentClipId: String?): Project =
    if (parentClipId == clipId) project
    else updateClip(project, clipId) { it.copy(parentClipId = parentClipId) }

  fun updateAnchorPoint(project: Project, clipId: String, anchorX: Float, anchorY: Float): Project =
    updateClip(project, clipId) {
      it.copy(
        transform =
          it.transform.copy(
            anchorX = anchorX.coerceIn(0f, 1f),
            anchorY = anchorY.coerceIn(0f, 1f),
          )
      )
    }

  fun addOrUpdateKeyframe(
    project: Project,
    clipId: String,
    playheadUs: Long,
    easing: EasingType = EasingType.EASE_IN_OUT,
    bezier: BezierCurveSpec = BezierCurveSpec(),
  ): Project {
    return updateClip(project, clipId) { clip ->
      val localOffset = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
      val evaluated = TimelineEvaluator.interpolateTransform(clip, localOffset)
      val toleranceUs = 60_000L
      val filtered = clip.keyframes.filterNot { abs(it.timeOffsetUs - localOffset) <= toleranceUs }
      val newKf =
        TransformKeyframe(
          timeOffsetUs = localOffset,
          posX = evaluated.posX,
          posY = evaluated.posY,
          scale = evaluated.scale,
          rotationDeg = evaluated.rotationDeg,
          opacity = evaluated.opacity,
          easing = easing,
          bezier = bezier,
        )
      clip.copy(keyframes = (filtered + newKf).sortedBy { it.timeOffsetUs })
    }
  }

  fun updateOrInsertKeyframeValue(
    project: Project,
    clipId: String,
    playheadUs: Long,
    easing: EasingType,
    bezier: BezierCurveSpec = BezierCurveSpec(),
    posX: Float,
    posY: Float,
    scale: Float,
    rotationDeg: Float,
    opacity: Float,
  ): Project {
    return updateClip(project, clipId) { clip ->
      if (clip.keyframes.isEmpty()) {
        clip.copy(
          transform =
            clip.transform.copy(
              posX = posX,
              posY = posY,
              scale = scale,
              rotationDeg = rotationDeg,
              opacity = opacity,
            )
        )
      } else {
        val localOffset = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
        val toleranceUs = 60_000L
        val filtered = clip.keyframes.filterNot { abs(it.timeOffsetUs - localOffset) <= toleranceUs }
        val newKf =
          TransformKeyframe(
            timeOffsetUs = localOffset,
            posX = posX,
            posY = posY,
            scale = scale,
            rotationDeg = rotationDeg,
            opacity = opacity,
            easing = easing,
            bezier = bezier,
          )
        clip.copy(
          transform =
            clip.transform.copy(
              posX = posX,
              posY = posY,
              scale = scale,
              rotationDeg = rotationDeg,
              opacity = opacity,
            ),
          keyframes = (filtered + newKf).sortedBy { it.timeOffsetUs },
        )
      }
    }
  }

  fun removeKeyframeNearPlayhead(project: Project, clipId: String, playheadUs: Long): Project {
    return updateClip(project, clipId) { clip ->
      val localOffset = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
      val toleranceUs = 120_000L
      clip.copy(keyframes = clip.keyframes.filterNot { abs(it.timeOffsetUs - localOffset) <= toleranceUs })
    }
  }

  fun addTrack(project: Project, type: TrackType, name: String): Project {
    val newTrack = Track(type = type, name = name, order = project.tracks.size)
    return project.copy(tracks = project.tracks + newTrack, updatedAtMs = System.currentTimeMillis())
  }

  fun toggleTrackMute(project: Project, trackId: String): Project =
    project.copy(
      tracks = project.tracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it },
      updatedAtMs = System.currentTimeMillis(),
    )

  fun toggleTrackHidden(project: Project, trackId: String): Project =
    project.copy(
      tracks = project.tracks.map { if (it.id == trackId) it.copy(hidden = !it.hidden) else it },
      updatedAtMs = System.currentTimeMillis(),
    )

  fun toggleTrackLock(project: Project, trackId: String): Project =
    project.copy(
      tracks = project.tracks.map { if (it.id == trackId) it.copy(locked = !it.locked) else it },
      updatedAtMs = System.currentTimeMillis(),
    )

  private fun findNonOverlappingStart(existing: List<Clip>, desiredStartUs: Long, durationUs: Long): Long {
    var candidate = desiredStartUs.coerceAtLeast(0L)
    val sorted = existing.sortedBy { it.timelineStartUs }
    for (clip in sorted) {
      if (candidate < clip.timelineEndUs && candidate + durationUs > clip.timelineStartUs) {
        candidate = clip.timelineEndUs
      }
    }
    return candidate
  }
}
