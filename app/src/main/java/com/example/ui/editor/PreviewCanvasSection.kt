package com.example.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.model.Clip
import com.example.domain.model.Project
import com.example.domain.model.formatTimecode
import com.example.i18n.LocalStudioStrings
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioObsidianBg
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun PreviewCanvasSection(
  project: Project,
  playheadUs: Long,
  isPlaying: Boolean,
  showSafeArea: Boolean,
  isEditingAnchor: Boolean,
  selectedClip: Clip?,
  previewBitmap: Bitmap?,
  onToggleSafeArea: () -> Unit,
  onOpenFullscreen: () -> Unit,
  onTogglePlay: () -> Unit,
  onStepFrame: (Int) -> Unit,
  onDragSelectedLayer: (Float, Float) -> Unit,
  onDragAnchorPoint: (Float, Float) -> Unit,
  onDragLayerStart: () -> Unit,
  onDragLayerEnd: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalStudioStrings.current
  val aspectRatio = (project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)

  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {

    // Preview Surface Box
    BoxWithConstraints(
      modifier =
        Modifier
          .fillMaxWidth()
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(
            Brush.radialGradient(
              colors = listOf(Color(0xFF232E42), Color(0xFF111722), StudioObsidianBg)
            )
          )
          .border(1.dp, StudioBorderLine, RoundedCornerShape(14.dp))
          .padding(6.dp),
      contentAlignment = Alignment.Center,
    ) {
      val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
      val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

      var dragPosX by remember(selectedClip?.id) { mutableFloatStateOf(0f) }
      var dragPosY by remember(selectedClip?.id) { mutableFloatStateOf(0f) }
      var dragAnchorX by remember(selectedClip?.id) { mutableFloatStateOf(0.5f) }
      var dragAnchorY by remember(selectedClip?.id) { mutableFloatStateOf(0.5f) }
      val latestPlayheadUs by rememberUpdatedState(playheadUs)

      Box(
        modifier =
          Modifier
            .fillMaxHeight()
            .aspectRatio(aspectRatio, matchHeightConstraintsFirst = containerW / containerH > aspectRatio)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black)
            .border(1.dp, Color(0xFF5D6C86), RoundedCornerShape(6.dp))
            .pointerInput(selectedClip?.id, isEditingAnchor) {
              if (selectedClip == null) return@pointerInput
              detectDragGestures(
                onDragStart = {
                  val eval =
                    TimelineEvaluator.interpolateTransform(
                      selectedClip,
                      (latestPlayheadUs - selectedClip.timelineStartUs).coerceAtLeast(0L),
                    )
                  dragPosX = eval.posX
                  dragPosY = eval.posY
                  dragAnchorX = eval.anchorX
                  dragAnchorY = eval.anchorY
                  onDragLayerStart()
                },
                onDragEnd = { onDragLayerEnd() },
                onDragCancel = { onDragLayerEnd() },
                onDrag = { change, dragAmount ->
                  change.consume()
                  if (isEditingAnchor) {
                    dragAnchorX = (dragAnchorX + dragAmount.x / size.width).coerceIn(0f, 1f)
                    dragAnchorY = (dragAnchorY + dragAmount.y / size.height).coerceIn(0f, 1f)
                    onDragAnchorPoint(dragAnchorX, dragAnchorY)
                  } else {
                    dragPosX = (dragPosX + (dragAmount.x / (size.width * 0.5f))).coerceIn(-1.2f, 1.2f)
                    dragPosY = (dragPosY + (dragAmount.y / (size.height * 0.5f))).coerceIn(-1.2f, 1.2f)
                    onDragSelectedLayer(dragPosX, dragPosY)
                  }
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        if (previewBitmap != null && !previewBitmap.isRecycled) {
          Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = strings.previewCanvas,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
          )
        }

        if (showSafeArea) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val insetX = size.width * 0.08f
            val insetY = size.height * 0.08f
            drawRect(
              color = Color.White.copy(alpha = 0.25f),
              topLeft = Offset(insetX, insetY),
              size = androidx.compose.ui.geometry.Size(size.width - insetX * 2, size.height - insetY * 2),
              style =
                Stroke(
                  width = 1.dp.toPx(),
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                ),
            )
          }
        }

        // Anchor Point Crosshair Overlay when editing pivot or clip selected
        if (selectedClip != null && isEditingAnchor) {
          val eval =
            TimelineEvaluator.interpolateTransform(
              selectedClip,
              (playheadUs - selectedClip.timelineStartUs).coerceAtLeast(0L),
            )
          Canvas(modifier = Modifier.fillMaxSize()) {
            val px = size.width * eval.anchorX
            val py = size.height * eval.anchorY
            val r = 9.dp.toPx()
            drawCircle(color = StudioAmber, radius = r, center = Offset(px, py), style = Stroke(2.dp.toPx()))
            drawLine(StudioAmber, Offset(px - r * 1.6f, py), Offset(px + r * 1.6f, py), strokeWidth = 1.5.dp.toPx())
            drawLine(StudioAmber, Offset(px, py - r * 1.6f), Offset(px, py + r * 1.6f), strokeWidth = 1.5.dp.toPx())
          }
        }
      }

      // Clean floating icon-only controls inside preview frame corner
      Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(7.dp))
              .background(if (showSafeArea) StudioCyan.copy(alpha = 0.22f) else StudioPanelElevated.copy(alpha = 0.8f))
              .clickable(onClick = onToggleSafeArea)
              .padding(6.dp)
              .testTag("safe_area_toggle"),
        ) {
          Icon(
            imageVector = Icons.Default.CropFree,
            contentDescription = strings.safeArea,
            tint = if (showSafeArea) StudioCyan else StudioTextMuted,
            modifier = Modifier.size(15.dp),
          )
        }

        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(7.dp))
              .background(StudioPanelElevated.copy(alpha = 0.8f))
              .clickable(onClick = onOpenFullscreen)
              .padding(6.dp)
              .testTag("fullscreen_preview_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Fullscreen,
            contentDescription = strings.fullscreenPreview,
            tint = StudioTextPrimary,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }

    // Compact Transport Controls
    Row(
      modifier = Modifier.fillMaxWidth().height(34.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Text(
        text = formatTimecode(playheadUs, project.frameRate),
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextSecondary,
      )
      Spacer(modifier = Modifier.width(12.dp))
      IconButton(
        onClick = { onStepFrame(-1) },
        modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).testTag("prev_frame_button"),
      ) {
        Icon(
          imageVector = Icons.Default.SkipPrevious,
          contentDescription = strings.prevFrame,
          tint = StudioTextPrimary,
          modifier = Modifier.size(19.dp),
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Box(
        modifier =
          Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(StudioCyan)
            .clickable(onClick = onTogglePlay)
            .testTag("play_pause_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          contentDescription = if (isPlaying) strings.pause else strings.play,
          tint = StudioObsidianBg,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      IconButton(
        onClick = { onStepFrame(1) },
        modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).testTag("next_frame_button"),
      ) {
        Icon(
          imageVector = Icons.Default.SkipNext,
          contentDescription = strings.nextFrame,
          tint = StudioTextPrimary,
          modifier = Modifier.size(19.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = formatTimecode(project.totalDurationUs, project.frameRate),
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextMuted,
        fontWeight = FontWeight.Normal,
      )
    }
  }
}

@Composable
fun FullscreenPreviewOverlay(
  visible: Boolean,
  project: Project,
  playheadUs: Long,
  isPlaying: Boolean,
  previewBitmap: Bitmap?,
  onSeekTo: (Long) -> Unit,
  onTogglePlay: () -> Unit,
  onExit: () -> Unit,
) {
  val strings = LocalStudioStrings.current
  if (visible) {
    BackHandler { onExit() }
  }
  AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
    val aspectRatio = (project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(14.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${project.name} • ${project.aspectRatioLabel}",
          style = MaterialTheme.typography.labelMedium,
          color = StudioTextSecondary,
        )
        IconButton(onClick = onExit, modifier = Modifier.testTag("exit_fullscreen_button")) {
          Icon(
            imageVector = Icons.Default.FullscreenExit,
            contentDescription = strings.exitFullscreen,
            tint = StudioTextPrimary,
          )
        }
      }

      BoxWithConstraints(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        Box(
          modifier =
            Modifier
              .fillMaxHeight()
              .aspectRatio(aspectRatio, matchHeightConstraintsFirst = cw / ch > aspectRatio)
              .clip(RoundedCornerShape(8.dp))
              .background(StudioObsidianBg),
        ) {
          if (previewBitmap != null && !previewBitmap.isRecycled) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = strings.previewCanvas,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.FillBounds,
            )
          }
        }
      }

      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Slider(
          value = playheadUs.toFloat().coerceIn(0f, project.totalDurationUs.toFloat().coerceAtLeast(1f)),
          onValueChange = { onSeekTo(it.toLong()) },
          valueRange = 0f..project.totalDurationUs.toFloat().coerceAtLeast(1f),
          colors = SliderDefaults.colors(thumbColor = StudioCyan, activeTrackColor = StudioCyan),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = formatTimecode(playheadUs, project.frameRate),
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextSecondary,
          )
          Box(
            modifier =
              Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(StudioCyan)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = if (isPlaying) strings.pause else strings.play,
              tint = StudioObsidianBg,
            )
          }
          Text(
            text = formatTimecode(project.totalDurationUs, project.frameRate),
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextMuted,
          )
        }
      }
    }
  }
}
