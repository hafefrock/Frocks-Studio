package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.Track
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.domain.model.formatSecondsShort
import com.example.i18n.LocalStudioStrings
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioErrorRed
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioMintClip
import com.example.ui.theme.StudioMintClipBorder
import com.example.ui.theme.StudioPanelDark
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioPlayheadRose
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioVideoClip
import com.example.ui.theme.StudioVideoClipBorder
import com.example.ui.theme.StudioVideoClipEnd
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.StudioVioletClip
import com.example.ui.theme.StudioVioletClipBorder
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun TimelineSection(
  project: Project,
  playheadUs: Long,
  selectedClipId: String?,
  snapEnabled: Boolean,
  pxPerSec: Float,
  clipFilmstrips: Map<String, List<Bitmap>> = emptyMap(),
  onSeekTo: (Long) -> Unit,
  onScrubStart: () -> Unit = {},
  onSelectClip: (String?) -> Unit,
  onAddTrack: () -> Unit,
  onToggleSnap: () -> Unit,
  onZoom: (Float) -> Unit,
  onToggleTrackMute: (String) -> Unit,
  onToggleTrackHidden: (String) -> Unit,
  onToggleTrackLock: (String) -> Unit,
  onGestureStart: () -> Unit,
  onMoveClip: (String, Long, Boolean) -> Unit,
  onTrimClipStart: (String, Long, Boolean) -> Unit,
  onTrimClipEnd: (String, Long, Boolean) -> Unit,
  onGestureEnd: () -> Unit,
  onClickTransitionJunction: (String, Long) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val strings = LocalStudioStrings.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val pxPerSecPx = with(density) { pxPerSec.dp.toPx() }
  val headerWidthDp = 82.dp
  val anchorOffsetDp = 18.dp
  val anchorOffsetPx = with(density) { anchorOffsetDp.toPx() }
  val totalSecs = ((project.totalDurationUs / 1_000_000f) + 4f).coerceAtLeast(18f)
  val timelineWidthDp = (totalSecs * pxPerSec).dp

  val hScroll = rememberScrollState()
  val vScroll = rememberScrollState()
  var viewportWidthPx by remember { mutableIntStateOf(0) }
  var isProgrammaticScroll by remember { mutableStateOf(false) }

  val latestPlayheadUs by rememberUpdatedState(playheadUs)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)
  val latestOnScrubStart by rememberUpdatedState(onScrubStart)
  val latestOnZoom by rememberUpdatedState(onZoom)
  val latestDurationUs by rememberUpdatedState(project.totalDurationUs)
  val latestPxPerSecPx by rememberUpdatedState(pxPerSecPx)

  val scrubPoints =
    remember(project.tracks) {
      buildSet {
        add(0L)
        project.tracks.flatMap { it.clips }.forEach { c ->
          add(c.timelineStartUs)
          add(c.timelineEndUs)
          c.keyframes.forEach { kf -> add(c.timelineStartUs + kf.timeOffsetUs) }
        }
      }.sorted()
    }
  val latestScrubPoints by rememberUpdatedState(scrubPoints)

  // User horizontally scrubs timeline -> update playhead to match left-anchored playhead + haptic tick on boundaries
  LaunchedEffect(hScroll) {
    var wasScrolling = false
    var lastTickTargetUs = Long.MIN_VALUE
    snapshotFlow { Triple(hScroll.value, hScroll.isScrollInProgress, isProgrammaticScroll) }
      .collect { (scrollPx, userScrolling, programmatic) ->
        if (programmatic || !userScrolling) {
          wasScrolling = false
          lastTickTargetUs = Long.MIN_VALUE
          return@collect
        }
        if (!wasScrolling) {
          wasScrolling = true
          latestOnScrubStart()
        }
        val targetUs =
          ((scrollPx / latestPxPerSecPx.coerceAtLeast(1f)) * 1_000_000f)
            .roundToLong()
            .coerceIn(0L, latestDurationUs)
        val hitBoundary = latestScrubPoints.firstOrNull { abs(it - targetUs) <= 45_000L }
        if (hitBoundary != null && hitBoundary != lastTickTargetUs) {
          lastTickTargetUs = hitBoundary
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (hitBoundary == null) {
          lastTickTargetUs = Long.MIN_VALUE
        }
        if (abs(targetUs - latestPlayheadUs) >= 4_000L) {
          latestOnSeekTo(targetUs)
        }
      }
  }

  // Playhead moves (playback, frame-step, ruler tap, zoom) -> scroll timeline so playhead tracks smoothly
  LaunchedEffect(playheadUs, pxPerSecPx, viewportWidthPx) {
    if (viewportWidthPx <= 0 || hScroll.isScrollInProgress) return@LaunchedEffect
    val targetScrollPx =
      ((playheadUs / 1_000_000f) * pxPerSecPx)
        .roundToInt()
        .coerceIn(0, hScroll.maxValue)
    if (abs(hScroll.value - targetScrollPx) > 1) {
      isProgrammaticScroll = true
      try {
        hScroll.scrollTo(targetScrollPx)
      } finally {
        isProgrammaticScroll = false
      }
    }
  }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(StudioPanelDark)
        .border(width = 1.dp, color = StudioBorderLine)
  ) {
    // Clean Timeline Header
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(38.dp)
          .background(StudioPanelDark)
          .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = strings.timelineTitle,
        style = MaterialTheme.typography.labelMedium,
        color = StudioTextPrimary,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = formatSecondsShort(project.totalDurationUs),
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextMuted,
      )

      Spacer(modifier = Modifier.weight(1f))

      TimelineMiniButton(
        text = strings.addTrack,
        tag = "add_track_button",
        onClick = onAddTrack,
      )

      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (snapEnabled) StudioCyan.copy(alpha = 0.16f) else StudioPanelElevated)
            .clickable(onClick = onToggleSnap)
            .padding(5.dp)
            .testTag("snap_toggle_button"),
      ) {
        Icon(
          imageVector = Icons.Default.VerticalAlignCenter,
          contentDescription = strings.snapToggle,
          tint = if (snapEnabled) StudioCyan else StudioTextMuted,
          modifier = Modifier.size(15.dp),
        )
      }

      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(StudioPanelElevated)
            .clickable { onZoom(0.8f) }
            .padding(5.dp)
            .testTag("timeline_zoom_out"),
      ) {
        Icon(
          imageVector = Icons.Default.ZoomOut,
          contentDescription = strings.zoomOut,
          tint = StudioTextSecondary,
          modifier = Modifier.size(15.dp),
        )
      }

      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(StudioPanelElevated)
            .clickable { onZoom(1.25f) }
            .padding(5.dp)
            .testTag("timeline_zoom_in"),
      ) {
        Icon(
          imageVector = Icons.Default.ZoomIn,
          contentDescription = strings.zoomIn,
          tint = StudioTextSecondary,
          modifier = Modifier.size(15.dp),
        )
      }
    }

    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(StudioBorderLine))

    // Timeline Body: Track Headers + Ruler & Lanes
    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
      Column(
        modifier =
          Modifier
            .width(headerWidthDp)
            .fillMaxHeight()
            .background(Color(0xFF0E121A))
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(24.dp)
              .border(width = 0.5.dp, color = StudioBorderSubtle),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${project.frameRate} FPS",
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextMuted,
            fontSize = 9.sp,
          )
        }

        Column(modifier = Modifier.fillMaxSize().verticalScroll(vScroll)) {
          project.tracks.forEach { track ->
            TrackHeaderCell(
              track = track,
              onToggleMute = { onToggleTrackMute(track.id) },
              onToggleHidden = { onToggleTrackHidden(track.id) },
              onToggleLock = { onToggleTrackLock(track.id) },
            )
          }
        }
      }

      val rightSpacerDp =
        with(density) { (viewportWidthPx - anchorOffsetPx).coerceAtLeast(160f).toDp() }
      val halfPlayheadWidthPx = with(density) { 10.dp.toPx() }
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxHeight()
            .onSizeChanged { viewportWidthPx = it.width }
            .pointerInput(Unit) {
              // Two-finger pinch-to-zoom without blocking 1-finger scroll or clip drag
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var prevSpan = 0f
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.filter { it.pressed }
                  if (pressed.isEmpty()) break
                  if (pressed.size >= 2) {
                    val span = (pressed[0].position - pressed[1].position).getDistance()
                    if (prevSpan > 0f && span > 0f) {
                      val zoomFactor = (span / prevSpan).coerceIn(0.86f, 1.16f)
                      if (abs(zoomFactor - 1f) > 0.005f) {
                        latestOnZoom(zoomFactor)
                      }
                    }
                    prevSpan = span
                    pressed.forEach { it.consume() }
                  } else {
                    prevSpan = 0f
                  }
                }
              }
            }
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .horizontalScroll(hScroll)
        ) {
          Row(modifier = Modifier.fillMaxHeight()) {
            Spacer(modifier = Modifier.width(anchorOffsetDp))
            Column(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
              // Time Ruler (tap jumps playhead; horizontal drag scrolls timeline smoothly under playhead)
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(Color(0xFF10151F))
                    .pointerInput(pxPerSecPx, project.totalDurationUs) {
                      detectTapGestures { offset ->
                        val targetUs =
                          ((offset.x / pxPerSecPx) * 1_000_000f)
                            .roundToLong()
                            .coerceIn(0L, project.totalDurationUs)
                        onSeekTo(targetUs)
                      }
                    }
              ) {
                val stepSec = if (pxPerSec >= 60f) 1 else if (pxPerSec >= 32f) 2 else 5
                val numTicks = ceil(totalSecs / stepSec).toInt()
                Canvas(modifier = Modifier.fillMaxSize()) {
                  for (i in 0..numTicks) {
                    val x = i * stepSec * pxPerSecPx
                    drawLine(
                      color = Color(0xFF334054),
                      start = Offset(x, size.height * 0.45f),
                      end = Offset(x, size.height),
                      strokeWidth = 1.dp.toPx(),
                    )
                  }
                  drawLine(
                    color = StudioBorderSubtle,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                  )
                }
                for (i in 0..numTicks) {
                  val sec = i * stepSec
                  val min = sec / 60
                  val rem = sec % 60
                  Text(
                    text = String.format("%02d:%02d", min, rem),
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextMuted,
                    fontSize = 9.sp,
                    modifier = Modifier.offset { IntOffset((i * stepSec * pxPerSecPx).roundToInt() + 6, 3) },
                  )
                }
              }

              // Vertical Track Lanes (tap empty lane to deselect clip -> CapCut main bar)
              Column(
                modifier =
                  Modifier
                    .fillMaxSize()
                    .verticalScroll(vScroll)
                    .pointerInput(Unit) {
                      detectTapGestures { onSelectClip(null) }
                    }
              ) {
                project.tracks.forEach { track ->
                  TrackLaneRow(
                    track = track,
                    allTracks = project.tracks,
                    playheadUs = playheadUs,
                    snapEnabled = snapEnabled,
                    assets = project.assets,
                    clipFilmstrips = clipFilmstrips,
                    pxPerSec = pxPerSec,
                    pxPerSecPx = pxPerSecPx,
                    selectedClipId = selectedClipId,
                    onSelectClip = { onSelectClip(it) },
                    onGestureStart = onGestureStart,
                    onMoveClip = onMoveClip,
                    onTrimClipStart = onTrimClipStart,
                    onTrimClipEnd = onTrimClipEnd,
                    onGestureEnd = onGestureEnd,
                    onClickTransitionJunction = onClickTransitionJunction,
                  )
                }
              }
            }
            Spacer(modifier = Modifier.width(rightSpacerDp))
          }
        }

        // Left-Anchored Playhead Indicator (sits on left at 00:00, timeline follows smoothly)
        Box(
          modifier =
            Modifier
              .align(Alignment.TopStart)
              .offset { IntOffset((anchorOffsetPx - halfPlayheadWidthPx).roundToInt(), 0) }
              .width(20.dp)
              .fillMaxHeight()
              .testTag("playhead_line")
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val tri =
              Path().apply {
                moveTo(cx - 6.dp.toPx(), 0f)
                lineTo(cx + 6.dp.toPx(), 0f)
                lineTo(cx, 8.dp.toPx())
                close()
              }
            drawPath(tri, color = StudioPlayheadRose)
            drawLine(
              color = StudioPlayheadRose,
              start = Offset(cx, 7.dp.toPx()),
              end = Offset(cx, size.height),
              strokeWidth = 1.6.dp.toPx(),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TrackHeaderCell(
  track: Track,
  onToggleMute: () -> Unit,
  onToggleHidden: () -> Unit,
  onToggleLock: () -> Unit,
) {
  val strings = LocalStudioStrings.current
  val accentColor =
    when (track.type) {
      TrackType.VIDEO -> StudioCyan
      TrackType.TEXT -> StudioViolet
      TrackType.AUDIO -> StudioMint
      TrackType.FX -> StudioAmber
    }

  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(44.dp)
        .border(0.5.dp, StudioBorderSubtle)
        .padding(horizontal = 6.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(modifier = Modifier.size(6.dp).clip(RoundedCornerShape(2.dp)).background(accentColor))
      Text(
        text = track.name,
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontSize = 10.sp,
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = if (track.hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
        contentDescription = strings.trackHide,
        tint = if (track.hidden) StudioErrorRed else StudioTextMuted,
        modifier = Modifier.size(13.dp).clickable(onClick = onToggleHidden),
      )
      Icon(
        imageVector = if (track.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
        contentDescription = strings.trackMute,
        tint = if (track.muted) StudioErrorRed else StudioTextMuted,
        modifier = Modifier.size(13.dp).clickable(onClick = onToggleMute),
      )
      Icon(
        imageVector = if (track.locked) Icons.Default.Lock else Icons.Default.LockOpen,
        contentDescription = strings.trackLock,
        tint = if (track.locked) StudioAmber else StudioTextMuted,
        modifier = Modifier.size(13.dp).clickable(onClick = onToggleLock),
      )
    }
  }
}

@Composable
private fun TrackLaneRow(
  track: Track,
  allTracks: List<Track>,
  playheadUs: Long,
  snapEnabled: Boolean,
  assets: Map<String, MediaAsset>,
  clipFilmstrips: Map<String, List<Bitmap>>,
  pxPerSec: Float,
  pxPerSecPx: Float,
  selectedClipId: String?,
  onSelectClip: (String) -> Unit,
  onGestureStart: () -> Unit,
  onMoveClip: (String, Long, Boolean) -> Unit,
  onTrimClipStart: (String, Long, Boolean) -> Unit,
  onTrimClipEnd: (String, Long, Boolean) -> Unit,
  onGestureEnd: () -> Unit,
  onClickTransitionJunction: (String, Long) -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val latestPlayheadUs by rememberUpdatedState(playheadUs)
  val latestSnapEnabled by rememberUpdatedState(snapEnabled)
  val strings = LocalStudioStrings.current

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(44.dp)
        .background(if (track.locked) Color(0xFF13161E) else Color(0xFF0F141D))
        .border(0.5.dp, StudioBorderSubtle)
  ) {
    track.clips.forEach { clip ->
      val startDp = ((clip.timelineStartUs / 1_000_000f) * pxPerSec).dp
      val widthDp = ((clip.timelineDurationUs / 1_000_000f) * pxPerSec).coerceAtLeast(38f).dp
      val isSelected = clip.id == selectedClipId
      val asset = assets[clip.assetId]
      val filmstrip = clipFilmstrips[clip.id].orEmpty()

      val (cStart, cEnd, cBorder) =
        when (track.type) {
          TrackType.VIDEO -> Triple(StudioVideoClip, StudioVideoClipEnd, StudioVideoClipBorder)
          TrackType.TEXT, TrackType.FX -> Triple(StudioVioletClip, Color(0xFF3B396A), StudioVioletClipBorder)
          TrackType.AUDIO -> Triple(StudioMintClip, Color(0xFF235447), StudioMintClipBorder)
        }

      var dragStartUs by remember(clip.id) { mutableLongStateOf(clip.timelineStartUs) }

      Box(
        modifier =
          Modifier
            .offset(x = startDp, y = 5.dp)
            .width(widthDp)
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.horizontalGradient(listOf(cStart, cEnd)))
            .border(
              width = if (isSelected) 2.dp else 1.dp,
              color = if (isSelected) Color.White else cBorder,
              shape = RoundedCornerShape(7.dp),
            )
            .clickable { onSelectClip(clip.id) }
            .pointerInput(clip.id, track.locked, pxPerSecPx) {
              if (track.locked) return@pointerInput
              var lastSnappedTargetUs = Long.MIN_VALUE
              detectDragGestures(
                onDragStart = {
                  onSelectClip(clip.id)
                  dragStartUs = clip.timelineStartUs
                  lastSnappedTargetUs = Long.MIN_VALUE
                  onGestureStart()
                },
                onDragEnd = { onGestureEnd() },
                onDragCancel = { onGestureEnd() },
                onDrag = { change, dragAmount ->
                  change.consume()
                  val deltaUs = ((dragAmount.x / pxPerSecPx) * 1_000_000f).roundToLong()
                  dragStartUs = (dragStartUs + deltaUs).coerceAtLeast(0L)
                  if (latestSnapEnabled) {
                    val snapTargets = buildList {
                      add(0L)
                      add(latestPlayheadUs)
                      allTracks.flatMap { it.clips }.forEach { other ->
                        if (other.id != clip.id) {
                          add(other.timelineStartUs)
                          add(other.timelineEndUs)
                        }
                      }
                    }
                    val nearestStart = snapTargets.firstOrNull { abs(it - dragStartUs) <= 120_000L }
                    val nearestEnd =
                      snapTargets.firstOrNull {
                        abs(it - (dragStartUs + clip.timelineDurationUs)) <= 120_000L
                      }
                    val matched = nearestStart ?: nearestEnd
                    if (matched != null && matched != lastSnappedTargetUs) {
                      lastSnappedTargetUs = matched
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (matched == null) {
                      lastSnappedTargetUs = Long.MIN_VALUE
                    }
                  }
                  onMoveClip(clip.id, dragStartUs, true)
                },
              )
            }
            .testTag("timeline_clip_${clip.id}"),
      ) {
        // Filmstrip thumbnails on Video/Image clips
        if (track.type == TrackType.VIDEO && filmstrip.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxSize()) {
            filmstrip.forEach { bmp ->
              if (!bmp.isRecycled) {
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.weight(1f).fillMaxHeight(),
                )
              }
            }
          }
          Box(modifier = Modifier.fillMaxSize().background(Color(0x520B0D13)))
        } else if (track.type == TrackType.VIDEO && asset != null) {
          // Gradient accent strip for solid / shape video layers
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    listOf(
                      Color(asset.primaryColorLong).copy(alpha = 0.62f),
                      Color(asset.secondaryColorLong).copy(alpha = 0.62f),
                    )
                  )
                )
          )
        }

        // Real Audio Waveform bars on Audio clips
        if (track.type == TrackType.AUDIO) {
          val samples = asset?.waveformSamples?.ifEmpty { List(24) { i -> 0.3f + ((i * 7) % 10) / 15f } }
            ?: List(24) { 0.45f }
          Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
            val barCount = (size.width / 4.dp.toPx()).toInt().coerceIn(8, 60)
            val stepW = size.width / barCount
            for (i in 0 until barCount) {
              val amp = samples[(i * samples.size / barCount).coerceIn(0, samples.lastIndex)].coerceIn(0.12f, 1f)
              val barH = size.height * amp
              val x = i * stepW + stepW * 0.25f
              drawLine(
                color = StudioMint.copy(alpha = 0.48f),
                start = Offset(x, size.height - barH * 0.1f),
                end = Offset(x, size.height - barH),
                strokeWidth = 1.6.dp.toPx(),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          if (clip.parentClipId != null) {
            Icon(
              imageVector = Icons.Default.Link,
              contentDescription = null,
              tint = StudioAmber,
              modifier = Modifier.size(11.dp),
            )
          }
          Text(
            text = clip.label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextPrimary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }

        // Keyframe diamonds along bottom edge of clip
        if (clip.keyframes.isNotEmpty()) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val dur = clip.timelineDurationUs.coerceAtLeast(1L).toFloat()
            clip.keyframes.forEach { kf ->
              val frac = (kf.timeOffsetUs / dur).coerceIn(0f, 1f)
              val x = (frac * size.width).coerceIn(6f, size.width - 6f)
              val y = size.height - 6.dp.toPx()
              val r = 3.2.dp.toPx()
              val diamond =
                Path().apply {
                  moveTo(x, y - r)
                  lineTo(x + r, y)
                  lineTo(x, y + r)
                  lineTo(x - r, y)
                  close()
                }
              drawPath(diamond, color = StudioAmber)
            }
          }
        }

        // Transition duration ribbon indicator inside the incoming edge of the clip
        if (track.type != TrackType.AUDIO && clip.transitionIn.type != TransitionType.NONE) {
          val transRibbonDp =
            ((clip.transitionIn.durationUs.coerceAtMost(clip.timelineDurationUs) / 1_000_000f) * pxPerSec)
              .coerceIn(10f, 120f)
              .dp
          Box(
            modifier =
              Modifier
                .align(Alignment.CenterStart)
                .width(transRibbonDp)
                .fillMaxHeight()
                .background(
                  Brush.horizontalGradient(
                    listOf(
                      StudioCyan.copy(alpha = 0.42f),
                      Color.Transparent,
                    )
                  )
                )
          )
        }

        // Left & Right Trim Handles when selected
        if (isSelected && !track.locked) {
          Box(
            modifier =
              Modifier
                .align(Alignment.CenterStart)
                .width(11.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.85f))
                .pointerInput(clip.id, pxPerSecPx) {
                  detectDragGestures(
                    onDragStart = { onGestureStart() },
                    onDragEnd = { onGestureEnd() },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      val deltaUs = ((dragAmount.x / pxPerSecPx) * 1_000_000f).roundToLong()
                      onTrimClipStart(clip.id, deltaUs, true)
                    },
                  )
                }
          )
          Box(
            modifier =
              Modifier
                .align(Alignment.CenterEnd)
                .width(11.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.85f))
                .pointerInput(clip.id, pxPerSecPx) {
                  detectDragGestures(
                    onDragStart = { onGestureStart() },
                    onDragEnd = { onGestureEnd() },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      val deltaUs = ((dragAmount.x / pxPerSecPx) * 1_000_000f).roundToLong()
                      onTrimClipEnd(clip.id, deltaUs, true)
                    },
                  )
                }
          )
        }
      }
    }

    // Small CapCut-style transition junction icons centered between adjacent clips on visual tracks
    if (track.type != TrackType.AUDIO && track.clips.size >= 2) {
      val sortedClips = track.clips.sortedBy { it.timelineStartUs }
      for (i in 0 until sortedClips.lastIndex) {
        val prevClip = sortedClips[i]
        val nextClip = sortedClips[i + 1]
        val gapUs = nextClip.timelineStartUs - prevClip.timelineEndUs
        if (gapUs in -300_000L..280_000L) {
          val seamUs = ((prevClip.timelineEndUs + nextClip.timelineStartUs) / 2L).coerceAtLeast(0L)
          val seamCenterDp = ((seamUs / 1_000_000f) * pxPerSec).dp
          val hasActiveTransition = nextClip.transitionIn.type != TransitionType.NONE
          Box(
            modifier =
              Modifier
                .offset(x = seamCenterDp - 11.dp, y = 11.dp)
                .size(22.dp)
                .zIndex(3f)
                .clip(RoundedCornerShape(6.dp))
                .background(if (hasActiveTransition) StudioCyan else Color(0xFF202836))
                .border(
                  width = 1.2.dp,
                  color = if (hasActiveTransition) Color.White else Color(0xFF6B7B93),
                  shape = RoundedCornerShape(6.dp),
                )
                .clickable(enabled = !track.locked) {
                  onClickTransitionJunction(nextClip.id, nextClip.timelineStartUs)
                }
                .testTag("transition_junction_${nextClip.id}"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (hasActiveTransition) Icons.Default.AutoAwesome else Icons.Default.SwapHoriz,
              contentDescription = strings.toolTransitions,
              tint = if (hasActiveTransition) Color(0xFF0B0D13) else Color.White,
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TimelineMiniButton(text: String, tag: String, onClick: () -> Unit) {
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(7.dp))
        .background(StudioPanelElevated)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 5.dp)
        .testTag(tag),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = StudioTextSecondary,
      fontSize = 10.sp,
    )
  }
}
