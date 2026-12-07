package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.ColorAdjustSpec
import com.example.domain.model.ColorWheelTint
import com.example.domain.model.EasingType
import com.example.domain.model.LutPreset
import com.example.i18n.LocalStudioStrings
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanDeep
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun DaVinciColorPanel(
  colorAdjust: ColorAdjustSpec,
  onUpdateColor: ((ColorAdjustSpec) -> ColorAdjustSpec) -> Unit,
  onImportCubeLut: () -> Unit,
) {
  val strings = LocalStudioStrings.current
  var selectedTab by remember { mutableIntStateOf(0) } // 0=Basic, 1=Wheels, 2=LUT

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // 3 Compact Icon Tabs + Reset
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val tabs =
        listOf(
          Triple(0, Icons.Default.Tune, strings.colorTabBasic),
          Triple(1, Icons.Default.ColorLens, strings.colorTabWheels),
          Triple(2, Icons.Default.FilterVintage, strings.colorTabLut),
        )
      tabs.forEach { (idx, icon, label) ->
        val active = selectedTab == idx
        Row(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .background(if (active) StudioCyanDeep else StudioPanelElevated)
              .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
              .clickable { selectedTab = idx }
              .padding(vertical = 6.dp, horizontal = 4.dp)
              .testTag("color_tab_$idx"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) StudioCyan else StudioTextSecondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) StudioCyan else StudioTextSecondary,
            fontSize = 10.sp,
          )
        }
      }
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioPanelElevated)
            .clickable { onUpdateColor { ColorAdjustSpec() } }
            .padding(6.dp)
            .testTag("reset_color_btn"),
      ) {
        Icon(
          imageVector = Icons.Default.Refresh,
          contentDescription = strings.resetValues,
          tint = StudioTextSecondary,
          modifier = Modifier.size(15.dp),
        )
      }
    }

    when (selectedTab) {
      0 -> {
        var activeParam by remember { mutableIntStateOf(0) }
        val paramLabels =
          listOf(
            strings.colorExposure,
            strings.colorContrast,
            strings.colorSaturation,
            strings.colorTemperature,
            strings.colorTint,
          )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          paramLabels.forEachIndexed { idx, label ->
            val selected = activeParam == idx
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(7.dp))
                  .background(if (selected) StudioCyanDeep else StudioPanelElevated)
                  .border(1.dp, if (selected) StudioCyan else StudioBorderLine, RoundedCornerShape(7.dp))
                  .clickable { activeParam = idx }
                  .padding(vertical = 5.dp, horizontal = 2.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) StudioCyan else StudioTextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
              )
            }
          }
        }
        when (activeParam) {
          0 -> CompactSlider(strings.colorExposure, colorAdjust.exposure, -1f..1f, String.format(Locale.US, "%+.2f", colorAdjust.exposure)) { v ->
            onUpdateColor { it.copy(exposure = v) }
          }
          1 -> CompactSlider(strings.colorContrast, colorAdjust.contrast, 0.5f..1.8f, "${(colorAdjust.contrast * 100).toInt()}%") { v ->
            onUpdateColor { it.copy(contrast = v) }
          }
          2 -> CompactSlider(strings.colorSaturation, colorAdjust.saturation, 0f..2f, "${(colorAdjust.saturation * 100).toInt()}%") { v ->
            onUpdateColor { it.copy(saturation = v) }
          }
          3 -> CompactSlider(strings.colorTemperature, colorAdjust.temperature, -1f..1f, String.format(Locale.US, "%+.2f", colorAdjust.temperature)) { v ->
            onUpdateColor { it.copy(temperature = v) }
          }
          else -> CompactSlider(strings.colorTint, colorAdjust.tint, -1f..1f, String.format(Locale.US, "%+.2f", colorAdjust.tint)) { v ->
            onUpdateColor { it.copy(tint = v) }
          }
        }
      }

      1 -> {
        var activeWheel by remember { mutableIntStateOf(0) } // 0=Shadows, 1=Midtones, 2=Highlights
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
          MiniWheelPad(
            title = strings.wheelShadows,
            wheel = colorAdjust.shadowsWheel,
            selected = activeWheel == 0,
            onSelect = { activeWheel = 0 },
            onUpdate = { w -> onUpdateColor { it.copy(shadowsWheel = w) } },
          )
          MiniWheelPad(
            title = strings.wheelMidtones,
            wheel = colorAdjust.midtonesWheel,
            selected = activeWheel == 1,
            onSelect = { activeWheel = 1 },
            onUpdate = { w -> onUpdateColor { it.copy(midtonesWheel = w) } },
          )
          MiniWheelPad(
            title = strings.wheelHighlights,
            wheel = colorAdjust.highlightsWheel,
            selected = activeWheel == 2,
            onSelect = { activeWheel = 2 },
            onUpdate = { w -> onUpdateColor { it.copy(highlightsWheel = w) } },
          )
        }
        val currentWheel =
          when (activeWheel) {
            0 -> colorAdjust.shadowsWheel
            1 -> colorAdjust.midtonesWheel
            else -> colorAdjust.highlightsWheel
          }
        CompactSlider(
          label = "Luma",
          value = currentWheel.lumaOffset,
          range = -0.5f..0.5f,
          valueText = String.format(Locale.US, "%+.2f", currentWheel.lumaOffset),
        ) { luma ->
          onUpdateColor {
            when (activeWheel) {
              0 -> it.copy(shadowsWheel = it.shadowsWheel.copy(lumaOffset = luma))
              1 -> it.copy(midtonesWheel = it.midtonesWheel.copy(lumaOffset = luma))
              else -> it.copy(highlightsWheel = it.highlightsWheel.copy(lumaOffset = luma))
            }
          }
        }
      }

      2 -> {
        val presets =
          listOf(
            LutPreset.NONE to strings.lutNone,
            LutPreset.TEAL_ORANGE to strings.lutTealOrange,
            LutPreset.FILM_WARM to strings.lutFilmWarm,
            LutPreset.MOODY_NOIR to strings.lutMoodyNoir,
            LutPreset.VIBRANT to strings.lutVibrant,
          )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          presets.forEach { (preset, label) ->
            val active = colorAdjust.lutPreset == preset
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) StudioCyanDeep else StudioPanelElevated)
                  .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
                  .clickable { onUpdateColor { it.copy(lutPreset = preset) } }
                  .padding(vertical = 8.dp, horizontal = 3.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) StudioCyan else StudioTextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
              )
            }
          }
        }

        OutlinedButton(
          onClick = onImportCubeLut,
          modifier = Modifier.fillMaxWidth().testTag("import_cube_lut_btn"),
        ) {
          Icon(Icons.Default.FileOpen, contentDescription = strings.lutImportCube, modifier = Modifier.size(15.dp))
          Spacer(modifier = Modifier.width(6.dp))
          val customName = colorAdjust.customLut?.name?.takeIf { it.isNotBlank() }
          Text(
            text = if (customName != null && colorAdjust.lutPreset == LutPreset.CUSTOM_CUBE) "${strings.lutImportCube} ($customName)" else strings.lutImportCube,
            fontSize = 11.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun MiniWheelPad(
  title: String,
  wheel: ColorWheelTint,
  selected: Boolean,
  onSelect: () -> Unit,
  onUpdate: (ColorWheelTint) -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.clickable(onClick = onSelect),
  ) {
    Box(
      modifier =
        Modifier
          .size(52.dp)
          .clip(CircleShape)
          .border(1.5.dp, if (selected) StudioCyan else StudioBorderLine, CircleShape)
          .pointerInput(wheel) {
            detectDragGestures(
              onDragStart = { onSelect() },
              onDrag = { change, _ ->
                change.consume()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val dx = (change.position.x - cx) / cx
                val dy = (change.position.y - cy) / cy
                val mag = hypot(dx, dy).coerceAtMost(1f)
                val angle = atan2(dy.toDouble(), dx.toDouble())
                val r = (cos(angle).toFloat() * mag).coerceIn(-1f, 1f)
                val g = (cos(angle - 2.094).toFloat() * mag).coerceIn(-1f, 1f)
                val b = (cos(angle + 2.094).toFloat() * mag).coerceIn(-1f, 1f)
                onUpdate(wheel.copy(redShift = r, greenShift = g, blueShift = b))
              },
            )
          },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          brush =
            Brush.sweepGradient(
              listOf(
                Color(0xFFFF5E62),
                Color(0xFFF6C66E),
                Color(0xFF65D6A2),
                Color(0xFF43D9E8),
                Color(0xFF9B83FF),
                Color(0xFFFF5E62),
              )
            ),
          alpha = 0.45f,
        )
        drawCircle(
          brush = Brush.radialGradient(listOf(Color(0xFF1A2130), Color.Transparent)),
          radius = size.minDimension * 0.42f,
        )
        val px = size.width * 0.5f + wheel.redShift * (size.width * 0.32f)
        val py = size.height * 0.5f + (wheel.blueShift - wheel.greenShift) * (size.height * 0.25f)
        drawCircle(color = Color.White, radius = 4.dp.toPx(), center = Offset(px, py))
      }
    }
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall,
      color = if (selected) StudioCyan else StudioTextMuted,
      fontSize = 9.sp,
    )
  }
}

@Composable
fun CurveGraphPanel(
  selectedEasing: EasingType,
  bezier: BezierCurveSpec,
  onSelectEasing: (EasingType) -> Unit,
  onUpdateBezier: (BezierCurveSpec) -> Unit,
) {
  val strings = LocalStudioStrings.current
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val options =
      listOf(
        EasingType.LINEAR to strings.easingLinear,
        EasingType.EASE_IN to strings.easingEaseIn,
        EasingType.EASE_OUT to strings.easingEaseOut,
        EasingType.EASE_IN_OUT to strings.easingEaseInOut,
        EasingType.SPRING to strings.easingSpring,
        EasingType.CUSTOM_BEZIER to strings.easingCustom,
      )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      options.forEach { (easing, label) ->
        val active = selectedEasing == easing
        Column(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .background(if (active) StudioCyanDeep else StudioPanelElevated)
              .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
              .clickable { onSelectEasing(easing) }
              .padding(vertical = 5.dp, horizontal = 2.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Canvas(modifier = Modifier.size(18.dp)) {
            val path = Path()
            val steps = 12
            for (i in 0..steps) {
              val t = i.toFloat() / steps
              val yVal = TimelineEvaluator.applyEasing(t, easing, bezier).coerceIn(0f, 1.1f)
              val x = t * size.width
              val y = size.height - (yVal * size.height * 0.9f)
              if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = if (active) StudioCyan else StudioTextSecondary, style = Stroke(1.6.dp.toPx()))
          }
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) StudioCyan else StudioTextSecondary,
            fontSize = 8.sp,
            maxLines = 1,
          )
        }
      }
    }

    // Interactive Bezier Curve Canvas
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(66.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF0E131D))
          .border(1.dp, StudioBorderLine, RoundedCornerShape(10.dp))
          .padding(10.dp)
          .pointerInput(bezier, selectedEasing) {
            detectDragGestures { change, _ ->
              change.consume()
              val nx = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
              val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
              if (selectedEasing != EasingType.CUSTOM_BEZIER) {
                onSelectEasing(EasingType.CUSTOM_BEZIER)
              }
              val distP1 = hypot(nx - bezier.x1, ny - bezier.y1)
              val distP2 = hypot(nx - bezier.x2, ny - bezier.y2)
              if (distP1 <= distP2) {
                onUpdateBezier(bezier.copy(x1 = nx, y1 = ny))
              } else {
                onUpdateBezier(bezier.copy(x2 = nx, y2 = ny))
              }
            }
          }
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawLine(Color(0xFF222B3B), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())
        drawLine(Color(0xFF222B3B), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.dp.toPx())

        val path = Path()
        val steps = 28
        for (i in 0..steps) {
          val t = i.toFloat() / steps
          val yVal = TimelineEvaluator.applyEasing(t, selectedEasing, bezier).coerceIn(-0.1f, 1.15f)
          val x = t * size.width
          val y = size.height - yVal * size.height
          if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = StudioCyan, style = Stroke(2.2.dp.toPx()))

        // Control handle lines & pucks
        val p1 = Offset(bezier.x1 * size.width, size.height - bezier.y1 * size.height)
        val p2 = Offset(bezier.x2 * size.width, size.height - bezier.y2 * size.height)
        drawLine(StudioCyan.copy(alpha = 0.5f), Offset(0f, size.height), p1, 1.dp.toPx())
        drawLine(StudioViolet.copy(alpha = 0.5f), Offset(size.width, 0f), p2, 1.dp.toPx())
        drawCircle(StudioCyan, radius = 5.dp.toPx(), center = p1)
        drawCircle(StudioViolet, radius = 5.dp.toPx(), center = p2)
      }
      Text(
        text = strings.curveDragHint,
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextMuted,
        fontSize = 8.sp,
        modifier = Modifier.align(Alignment.TopStart),
      )
    }
  }
}

@Composable
fun CompactSlider(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  valueText: String,
  onValueChange: (Float) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().height(34.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = StudioTextSecondary,
      modifier = Modifier.width(74.dp),
      maxLines = 1,
    )
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.weight(1f),
      colors =
        SliderDefaults.colors(
          thumbColor = StudioCyan,
          activeTrackColor = StudioCyan,
          inactiveTrackColor = StudioPanelElevated,
        ),
    )
    Text(
      text = valueText,
      style = MaterialTheme.typography.labelSmall,
      color = StudioCyan,
      modifier = Modifier.width(46.dp),
    )
  }
}
