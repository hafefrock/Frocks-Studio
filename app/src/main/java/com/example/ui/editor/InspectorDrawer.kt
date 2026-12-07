package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropDin
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.BlendModeType
import com.example.domain.model.Clip
import com.example.domain.model.EasingType
import com.example.domain.model.EffectSpec
import com.example.domain.model.ExportResolution
import com.example.domain.model.ExportSettings
import com.example.domain.model.MaskShape
import com.example.domain.model.Project
import com.example.domain.model.TransitionType
import com.example.i18n.LocalStudioStrings
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanDeep
import com.example.ui.theme.StudioErrorRed
import com.example.ui.theme.StudioInspectorSurface
import com.example.ui.theme.StudioMint
import com.example.ui.theme.StudioObsidianBg
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import java.util.Locale

@Composable
fun InspectorDrawer(
  visible: Boolean,
  activeTool: ToolCategory,
  project: Project,
  playheadUs: Long,
  selectedClip: Clip?,
  isEditingAnchor: Boolean,
  exportSettings: ExportSettings,
  exportState: ExportUiState,
  onClose: () -> Unit,
  onPickVideo: () -> Unit,
  onPickImage: () -> Unit,
  onPickCubeLut: () -> Unit,
  onAddSolid: () -> Unit,
  onAddShape: () -> Unit,
  onAddText: (String) -> Unit,
  viewModel: EditorViewModel,
  onShareExportedUri: (android.net.Uri) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalStudioStrings.current

  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut(),
    modifier = modifier,
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
      contentAlignment = Alignment.BottomCenter,
    ) {
      val maxDialogHeight = if (activeTool == ToolCategory.EXPORT) 220.dp else 188.dp
      Column(
        modifier =
          Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .heightIn(max = maxDialogHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(StudioInspectorSurface.copy(alpha = 0.97f))
            .border(1.dp, StudioBorderLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (activeTool == ToolCategory.MEDIA) {
          // Ultra-slim single-row Media action strip
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(modifier = Modifier.weight(1f)) {
              ActionGrid(
                items =
                  listOf(
                    GridOption(Icons.Default.Movie, strings.importVideo, "import_video_btn", onPickVideo),
                    GridOption(Icons.Default.Image, strings.importImage, "import_image_btn", onPickImage),
                    GridOption(Icons.Default.Gradient, strings.addSolidLayer, "add_solid_btn", onAddSolid),
                    GridOption(Icons.Default.Layers, strings.addShapeLayer, "add_shape_btn", onAddShape),
                  ),
                compact = true,
              )
            }
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(StudioPanelElevated)
                  .clickable(onClick = onClose)
                  .padding(8.dp)
                  .testTag("close_drawer_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = strings.closeDrawer,
                tint = StudioTextSecondary,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        } else {
          // Compact Floating Mini-Dialog Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            val (icon, title) = toolHeaderInfo(activeTool, strings)
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(imageVector = icon, contentDescription = title, tint = StudioCyan, modifier = Modifier.size(15.dp))
              Text(text = title, style = MaterialTheme.typography.titleSmall, color = StudioTextPrimary, fontSize = 13.sp)
              if (selectedClip != null && activeTool != ToolCategory.EXPORT && activeTool != ToolCategory.RATIO) {
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .background(StudioCyanDeep)
                      .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = selectedClip.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioCyan,
                    fontSize = 9.sp,
                    maxLines = 1,
                  )
                }
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (activeTool == ToolCategory.TRANSITIONS && selectedClip != null) {
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(7.dp))
                      .background(StudioCyanDeep)
                      .border(1.dp, StudioCyan.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                      .clickable { viewModel.applyTransitionToAllCuts(strings.transitionAppliedAllToast) }
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                      .testTag("transition_apply_all_button"),
                ) {
                  Text(
                    text = strings.transitionApplyAll,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioCyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
              if ((activeTool == ToolCategory.EFFECTS || activeTool == ToolCategory.VFX) && selectedClip != null) {
                val fx = selectedClip.effectSpec
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(7.dp))
                      .background(if (fx.bypassed) StudioErrorRed.copy(alpha = 0.2f) else StudioPanelElevated)
                      .clickable { viewModel.updateSelectedEffect { it.copy(bypassed = !it.bypassed) } }
                      .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                  Text(
                    text = strings.effectBypass,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fx.bypassed) StudioErrorRed else StudioTextSecondary,
                    fontSize = 9.sp,
                  )
                }
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(7.dp))
                      .background(StudioPanelElevated)
                      .clickable {
                        viewModel.updateSelectedEffect {
                          if (activeTool == ToolCategory.VFX) it.resetVfx() else it.resetFx()
                        }
                      }
                      .padding(5.dp)
                ) {
                  Icon(Icons.Default.Refresh, contentDescription = strings.resetValues, tint = StudioTextSecondary, modifier = Modifier.size(13.dp))
                }
              }
              Box(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioPanelElevated)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 7.dp, vertical = 4.dp)
                    .testTag("close_drawer_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = strings.closeDrawer,
                  tint = StudioTextSecondary,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          }

          when (activeTool) {
            ToolCategory.MEDIA -> Unit

            ToolCategory.RATIO -> {
              val presets = AspectRatioPreset.entries
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { preset ->
                  val active = project.canvasWidth == preset.width && project.canvasHeight == preset.height
                  Box(
                    modifier =
                      Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) StudioCyanDeep else StudioPanelElevated)
                        .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
                        .clickable { viewModel.updateCanvasRatio(preset) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = preset.label,
                      style = MaterialTheme.typography.labelSmall,
                      color = if (active) StudioCyan else StudioTextPrimary,
                    )
                  }
                }
              }
            }

            ToolCategory.TEXT -> {
              var newText by remember { mutableStateOf(strings.defaultTextValue) }
              var textSubTab by remember { mutableIntStateOf(0) } // 0=Size, 1=Color, 2=Shadow
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedTextField(
                  value = selectedClip?.textSpec?.text ?: newText,
                  onValueChange = { txt ->
                    if (selectedClip?.textSpec != null) {
                      viewModel.updateSelectedText { it.copy(text = txt) }
                    } else {
                      newText = txt
                    }
                  },
                  placeholder = { Text(strings.textContentLabel, fontSize = 12.sp) },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("text_content_input"),
                )
                Button(
                  onClick = { onAddText(newText.ifBlank { strings.defaultTextValue }) },
                  colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
                  modifier = Modifier.testTag("add_text_layer_btn"),
                ) {
                  Icon(Icons.Default.Add, contentDescription = strings.addTextLayer, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text(strings.addTextLayer, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
              if (selectedClip?.textSpec != null) {
                val spec = selectedClip.textSpec
                ChipSelectorRow(
                  options =
                    listOf(
                      0 to strings.textSizeLabel,
                      1 to strings.textColorLabel,
                      2 to strings.textShadowLabel,
                    ),
                  selected = textSubTab,
                  onSelect = { textSubTab = it },
                )
                when (textSubTab) {
                  0 ->
                    CompactSlider(strings.textSizeLabel, spec.fontSizeSp, 14f..64f, "${spec.fontSizeSp.toInt()}sp") { sz ->
                      viewModel.updateSelectedText { it.copy(fontSizeSp = sz) }
                    }
                  1 ->
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      listOf(0xFFFFFFFFL, 0xFF43D9E8L, 0xFF9B83FFL, 0xFFF6C66EL, 0xFFF06F88L).forEach { col ->
                        Box(
                          modifier =
                            Modifier
                              .size(24.dp)
                              .clip(CircleShape)
                              .background(Color(col))
                              .border(if (spec.colorLong == col) 2.dp else 1.dp, Color.White, CircleShape)
                              .clickable { viewModel.updateSelectedText { it.copy(colorLong = col) } }
                        )
                      }
                    }
                  else ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(strings.textShadowLabel, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                      Switch(
                        checked = spec.shadowEnabled,
                        onCheckedChange = { checked -> viewModel.updateSelectedText { it.copy(shadowEnabled = checked) } },
                      )
                    }
                }
              }
            }

            ToolCategory.EFFECTS -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                val fx = selectedClip.effectSpec
                var activeFxParam by remember { mutableIntStateOf(0) }
                ChipSelectorRow(
                  options =
                    listOf(
                      0 to strings.effectBlur,
                      1 to strings.effectGlow,
                      2 to strings.effectVignette,
                      3 to strings.effectDistortion,
                    ),
                  selected = activeFxParam,
                  onSelect = { activeFxParam = it },
                )
                when (activeFxParam) {
                  0 -> CompactSlider(strings.effectBlur, fx.blurAmount, 0f..1f, "${(fx.blurAmount * 100).toInt()}%") { v ->
                    viewModel.updateSelectedEffect { it.copy(blurAmount = v) }
                  }
                  1 -> CompactSlider(strings.effectGlow, fx.glowAmount, 0f..1f, "${(fx.glowAmount * 100).toInt()}%") { v ->
                    viewModel.updateSelectedEffect { it.copy(glowAmount = v) }
                  }
                  2 -> CompactSlider(strings.effectVignette, fx.vignetteAmount, 0f..1f, "${(fx.vignetteAmount * 100).toInt()}%") { v ->
                    viewModel.updateSelectedEffect { it.copy(vignetteAmount = v) }
                  }
                  else -> CompactSlider(strings.effectDistortion, fx.distortionAmount, 0f..1f, "${(fx.distortionAmount * 100).toInt()}%") { v ->
                    viewModel.updateSelectedEffect { it.copy(distortionAmount = v) }
                  }
                }
              }
            }

            ToolCategory.TRANSITIONS -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                val trans = selectedClip.transitionIn
                val transitionOptions =
                  listOf(
                    TransitionType.NONE to strings.transitionNone,
                    TransitionType.DISSOLVE to strings.transitionDissolve,
                    TransitionType.SLIDE to strings.transitionSlide,
                    TransitionType.ZOOM to strings.transitionZoom,
                    TransitionType.LIGHT_LEAK to strings.transitionLightLeak,
                    TransitionType.FLASH to strings.transitionFlash,
                    TransitionType.WIPE to strings.transitionWipe,
                    TransitionType.BLUR to strings.transitionBlur,
                  )
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  transitionOptions.forEach { (type, label) ->
                    val isSelected = type == trans.type
                    Box(
                      modifier =
                        Modifier
                          .clip(RoundedCornerShape(8.dp))
                          .background(if (isSelected) StudioCyanDeep else StudioPanelElevated)
                          .border(1.dp, if (isSelected) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
                          .clickable { viewModel.updateSelectedTransition(type = type) }
                          .padding(horizontal = 10.dp, vertical = 6.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) StudioCyan else StudioTextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                      )
                    }
                  }
                }
                CompactSlider(
                  label = strings.transitionDuration,
                  value = trans.durationUs / 1_000_000f,
                  range = 0.2f..2.0f,
                  valueText = String.format(Locale.US, "%.1fs", trans.durationUs / 1_000_000f),
                  onValueChange = { viewModel.updateSelectedTransition(durationUs = (it * 1_000_000f).toLong()) },
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = strings.transitionCurve,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextMuted,
                  )
                  Box(modifier = Modifier.weight(1f)) {
                    ChipSelectorRow(
                      options =
                        listOf(
                          EasingType.EASE_OUT to strings.transitionCurveSmooth,
                          EasingType.SPRING to strings.transitionCurvePunchy,
                          EasingType.LINEAR to strings.easingLinear,
                        ),
                      selected = trans.easing,
                      onSelect = { viewModel.updateSelectedTransition(easing = it) },
                    )
                  }
                }
              }
            }

            ToolCategory.KEYFRAMES -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                var selectedEasing by remember(selectedClip.id) { mutableStateOf(EasingType.EASE_IN_OUT) }
                var customBezier by remember(selectedClip.id) { mutableStateOf(BezierCurveSpec()) }
                var activeKfParam by remember(selectedClip.id) { mutableIntStateOf(0) }
                val localOffset = (playheadUs - selectedClip.timelineStartUs).coerceIn(0L, selectedClip.timelineDurationUs)
                val currentT = TimelineEvaluator.interpolateTransform(selectedClip, localOffset)

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioAmber)
                        .clickable {
                          viewModel.addKeyframeAtPlayhead(selectedEasing, customBezier, strings.keyframeAddedToast)
                        }
                        .padding(vertical = 6.dp)
                        .testTag("add_keyframe_btn"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Icon(Icons.Default.Diamond, contentDescription = strings.addKeyframe, tint = StudioObsidianBg, modifier = Modifier.size(13.dp))
                      Text("${strings.addKeyframe} (${selectedClip.keyframes.size})", color = StudioObsidianBg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                  Box(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioPanelElevated)
                        .border(1.dp, StudioBorderLine, RoundedCornerShape(8.dp))
                        .clickable { viewModel.removeKeyframeAtPlayhead(strings.keyframeRemovedToast) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("remove_keyframe_btn"),
                  ) {
                    Text(strings.removeKeyframe, color = StudioTextSecondary, fontSize = 10.sp)
                  }
                }

                CurveGraphPanel(
                  selectedEasing = selectedEasing,
                  bezier = customBezier,
                  onSelectEasing = { selectedEasing = it },
                  onUpdateBezier = { customBezier = it },
                )

                ChipSelectorRow(
                  options =
                    listOf(
                      0 to strings.scaleLabel,
                      1 to strings.rotationLabel,
                      2 to strings.opacityLabel,
                    ),
                  selected = activeKfParam,
                  onSelect = { activeKfParam = it },
                )
                when (activeKfParam) {
                  0 -> CompactSlider(strings.scaleLabel, currentT.scale, 0.2f..2.5f, "${(currentT.scale * 100).toInt()}%") {
                    viewModel.updateSelectedTransform(scale = it, easing = selectedEasing, bezier = customBezier)
                  }
                  1 -> CompactSlider(strings.rotationLabel, currentT.rotationDeg, -180f..180f, "${currentT.rotationDeg.toInt()}°") {
                    viewModel.updateSelectedTransform(rotationDeg = it, easing = selectedEasing, bezier = customBezier)
                  }
                  else -> CompactSlider(strings.opacityLabel, currentT.opacity, 0f..1f, "${(currentT.opacity * 100).toInt()}%") {
                    viewModel.updateSelectedTransform(opacity = it, easing = selectedEasing, bezier = customBezier)
                  }
                }
              }
            }

            ToolCategory.COLOR -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                DaVinciColorPanel(
                  colorAdjust = selectedClip.colorAdjust,
                  onUpdateColor = { viewModel.updateSelectedColor(it) },
                  onImportCubeLut = onPickCubeLut,
                )
              }
            }

            ToolCategory.MASK -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                val mask = selectedClip.maskSpec
                var activeMaskParam by remember { mutableIntStateOf(0) }
                ActionGrid(
                  items =
                    listOf(
                      GridOption(Icons.Default.Close, strings.maskNone, "mask_none_btn") { viewModel.updateSelectedMask(shape = MaskShape.NONE) },
                      GridOption(Icons.Default.RadioButtonUnchecked, strings.maskCircle, "mask_circle_btn") { viewModel.updateSelectedMask(shape = MaskShape.CIRCLE) },
                      GridOption(Icons.Default.CropDin, strings.maskRect, "mask_rect_btn") { viewModel.updateSelectedMask(shape = MaskShape.RECTANGLE) },
                      GridOption(Icons.Default.Tune, strings.maskLinear, "mask_linear_btn") { viewModel.updateSelectedMask(shape = MaskShape.LINEAR) },
                    ),
                  selectedIdx =
                    when (mask.shape) {
                      MaskShape.NONE -> 0
                      MaskShape.CIRCLE -> 1
                      MaskShape.RECTANGLE -> 2
                      MaskShape.LINEAR -> 3
                    },
                  compact = true,
                )
                ChipSelectorRow(
                  options = listOf(0 to strings.scaleLabel, 1 to strings.maskFeather),
                  selected = activeMaskParam,
                  onSelect = { activeMaskParam = it },
                )
                if (activeMaskParam == 0) {
                  CompactSlider(strings.scaleLabel, mask.scale, 0.25f..1.1f, "${(mask.scale * 100).toInt()}%") {
                    viewModel.updateSelectedMask(scale = it)
                  }
                } else {
                  CompactSlider(strings.maskFeather, mask.feather, 0f..1f, "${(mask.feather * 100).toInt()}%") {
                    viewModel.updateSelectedMask(feather = it)
                  }
                }
              }
            }

            ToolCategory.VFX -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                val fx = selectedClip.effectSpec
                val vfxOptions =
                  listOf(
                    VfxCardOption(VfxKind.PARTICLES, strings.vfxParticles, fx.particlesAmount) { spec, v -> spec.copy(particlesAmount = v) },
                    VfxCardOption(VfxKind.RGB_GLITCH, strings.vfxRgbGlitch, fx.rgbGlitchAmount) { spec, v -> spec.copy(rgbGlitchAmount = v) },
                    VfxCardOption(VfxKind.NEON_EDGE, strings.vfxNeonEdge, fx.neonEdgeAmount) { spec, v -> spec.copy(neonEdgeAmount = v) },
                    VfxCardOption(VfxKind.SPARKLE, strings.vfxSparkleFlash, fx.sparkleFlashAmount) { spec, v -> spec.copy(sparkleFlashAmount = v) },
                    VfxCardOption(VfxKind.LIGHT_STREAK, strings.vfxLightStreak, fx.lightStreakAmount) { spec, v -> spec.copy(lightStreakAmount = v) },
                    VfxCardOption(VfxKind.BOKEH, strings.vfxPrismBokeh, fx.prismBokehAmount) { spec, v -> spec.copy(prismBokehAmount = v) },
                    VfxCardOption(VfxKind.VHS_RETRO, strings.vfxVhsRetro, fx.vhsRetroAmount) { spec, v -> spec.copy(vhsRetroAmount = v) },
                    VfxCardOption(VfxKind.FILM_GRAIN, strings.vfxFilmGrain, fx.filmGrainAmount) { spec, v -> spec.copy(filmGrainAmount = v) },
                    VfxCardOption(VfxKind.CAMERA_SHAKE, strings.vfxCameraShake, fx.cameraShakeAmount) { spec, v -> spec.copy(cameraShakeAmount = v) },
                    VfxCardOption(VfxKind.CHROMA_KEY, strings.vfxChromaKey, fx.chromaKeyAmount) { spec, v -> spec.copy(chromaKeyAmount = v) },
                  )
                var selectedVfx by remember { mutableStateOf(VfxKind.PARTICLES) }
                val currentOption = vfxOptions.firstOrNull { it.kind == selectedVfx } ?: vfxOptions.first()

                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  vfxOptions.forEach { opt ->
                    val isSelected = opt.kind == selectedVfx
                    val isApplied = opt.amount > 0.02f
                    Column(
                      modifier =
                        Modifier
                          .width(62.dp)
                          .clip(RoundedCornerShape(9.dp))
                          .background(if (isSelected) StudioCyanDeep else StudioPanelElevated)
                          .border(
                            width = 1.dp,
                            color = when {
                              isSelected -> StudioCyan
                              isApplied -> StudioCyan.copy(alpha = 0.45f)
                              else -> StudioBorderLine
                            },
                            shape = RoundedCornerShape(9.dp),
                          )
                          .clickable {
                            selectedVfx = opt.kind
                            if (opt.amount <= 0.02f) {
                              viewModel.updateSelectedEffect { opt.updater(it, 0.55f) }
                            }
                          }
                          .padding(4.dp)
                          .testTag("vfx_card_${opt.kind.name.lowercase()}"),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                              Brush.linearGradient(listOf(Color(0xFF152236), Color(0xFF281D38)))
                            ),
                      ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                          drawVfxPreviewThumbnail(opt.kind)
                        }
                        if (isApplied) {
                          Box(
                            modifier =
                              Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(StudioCyan)
                          )
                        }
                      }
                      Text(
                        text = opt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) StudioCyan else StudioTextSecondary,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                      )
                    }
                  }
                }

                CompactSlider(
                  label = currentOption.label,
                  value = currentOption.amount,
                  range = 0f..1f,
                  valueText = "${(currentOption.amount * 100).toInt()}%",
                  onValueChange = { v -> viewModel.updateSelectedEffect { currentOption.updater(it, v) } },
                )
              }
            }

            ToolCategory.BLEND -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                ChipSelectorRow(
                  options =
                    listOf(
                      BlendModeType.NORMAL to strings.blendNormal,
                      BlendModeType.SCREEN to strings.blendScreen,
                      BlendModeType.MULTIPLY to strings.blendMultiply,
                      BlendModeType.ADD to strings.blendAdd,
                      BlendModeType.OVERLAY to strings.blendOverlay,
                    ),
                  selected = selectedClip.blendMode,
                  onSelect = { viewModel.updateSelectedBlendMode(it) },
                )
              }
            }

            ToolCategory.SPEED -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                CompactSlider(
                  label = strings.speedLabel,
                  value = selectedClip.speed,
                  range = 0.25f..3.0f,
                  valueText = String.format(Locale.US, "%.2fx", selectedClip.speed),
                  onValueChange = { viewModel.updateSelectedSpeed(it) },
                )
                ChipSelectorRow(
                  options = listOf(0.5f to "0.5x", 1.0f to "1.0x", 1.5f to "1.5x", 2.0f to "2.0x"),
                  selected = selectedClip.speed,
                  onSelect = { viewModel.updateSelectedSpeed(it) },
                )
              }
            }

            ToolCategory.ANCHOR -> {
              if (selectedClip == null) {
                HintText(strings.noClipSelectedHint)
              } else {
                var activeAnchorAxis by remember { mutableIntStateOf(0) }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isEditingAnchor) StudioAmber.copy(alpha = 0.2f) else StudioPanelElevated)
                        .border(1.dp, if (isEditingAnchor) StudioAmber else StudioBorderLine, RoundedCornerShape(7.dp))
                        .clickable { viewModel.setEditingAnchor(!isEditingAnchor) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = if (isEditingAnchor) StudioAmber else StudioTextSecondary, modifier = Modifier.size(13.dp))
                    Text(
                      text = strings.anchorPointTitle,
                      style = MaterialTheme.typography.labelSmall,
                      color = if (isEditingAnchor) StudioAmber else StudioTextSecondary,
                      fontSize = 9.sp,
                    )
                  }
                  val candidates =
                    project.tracks.flatMap { it.clips }.filter { it.id != selectedClip.id }.take(2)
                  val parentOptions: List<Pair<String?, String>> =
                    listOf(null to strings.parentNone) + candidates.map { it.id to it.label }
                  Box(modifier = Modifier.weight(1f)) {
                    ChipSelectorRow(
                      options = parentOptions,
                      selected = selectedClip.parentClipId,
                      onSelect = { viewModel.updateSelectedParent(it) },
                    )
                  }
                }
                ChipSelectorRow(
                  options = listOf(0 to strings.anchorXLabel, 1 to strings.anchorYLabel),
                  selected = activeAnchorAxis,
                  onSelect = { activeAnchorAxis = it },
                )
                if (activeAnchorAxis == 0) {
                  CompactSlider(strings.anchorXLabel, selectedClip.transform.anchorX, 0f..1f, "${(selectedClip.transform.anchorX * 100).toInt()}%") {
                    viewModel.updateSelectedAnchor(it, selectedClip.transform.anchorY)
                  }
                } else {
                  CompactSlider(strings.anchorYLabel, selectedClip.transform.anchorY, 0f..1f, "${(selectedClip.transform.anchorY * 100).toInt()}%") {
                    viewModel.updateSelectedAnchor(selectedClip.transform.anchorX, it)
                  }
                }
              }
            }

            ToolCategory.EXPORT -> {
              ExportDrawerContent(
                project = project,
                settings = exportSettings,
                exportState = exportState,
                onUpdateSettings = { viewModel.updateExportSettings(it) },
                onStartExport = { viewModel.startExport() },
                onCancelExport = { viewModel.cancelExport() },
                onResetExport = { viewModel.resetExportState() },
                onShareUri = onShareExportedUri,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExportDrawerContent(
  project: Project,
  settings: ExportSettings,
  exportState: ExportUiState,
  onUpdateSettings: ((ExportSettings) -> ExportSettings) -> Unit,
  onStartExport: () -> Unit,
  onCancelExport: () -> Unit,
  onResetExport: () -> Unit,
  onShareUri: (android.net.Uri) -> Unit,
) {
  val strings = LocalStudioStrings.current

  when (exportState) {
    is ExportUiState.Exporting -> {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(strings.exportingProgress, style = MaterialTheme.typography.titleSmall, color = StudioCyan)
        LinearProgressIndicator(
          progress = { exportState.progress },
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
          color = StudioCyan,
          trackColor = StudioPanelElevated,
        )
        Text(
          text = "${(exportState.progress * 100).toInt()}%",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextSecondary,
        )
        OutlinedButton(
          onClick = onCancelExport,
          modifier = Modifier.fillMaxWidth().testTag("cancel_export_button"),
        ) {
          Text(strings.cancelExport, color = StudioErrorRed)
        }
      }
    }

    is ExportUiState.Completed -> {
      val res = exportState.result
      val sizeMb = res.fileSizeBytes / (1024f * 1024f)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.CheckCircle, contentDescription = strings.exportSuccessTitle, tint = StudioMint)
          Column {
            Text(strings.exportSuccessTitle, style = MaterialTheme.typography.titleSmall, color = StudioMint)
            Text(
              text = "${strings.exportSuccessSubtitle} (${String.format(Locale.US, "%.2f MB", sizeMb)})",
              style = MaterialTheme.typography.bodySmall,
              color = StudioTextSecondary,
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = { onShareUri(res.shareUri) },
            colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
            modifier = Modifier.weight(1f).testTag("share_export_button"),
          ) {
            Icon(Icons.Default.Share, contentDescription = strings.exportShareButton, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.exportShareButton, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(onClick = onResetExport, modifier = Modifier.weight(1f)) {
            Text(strings.exportOpenDone)
          }
        }
      }
    }

    is ExportUiState.Failed -> {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.ErrorOutline, contentDescription = strings.exportFailedTitle, tint = StudioErrorRed)
          Text("${strings.exportFailedTitle}: ${exportState.message}", color = StudioErrorRed, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = onResetExport) { Text(strings.resetValues) }
      }
    }

    is ExportUiState.Cancelled -> {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.exportCancelledMessage, color = StudioTextSecondary, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onResetExport) { Text(strings.exportOpenDone) }
      }
    }

    ExportUiState.Idle -> {
      val (origW, origH) = ExportResolution.ORIGINAL.scaledDimensions(project)
      Text(strings.exportQualityHint, style = MaterialTheme.typography.bodySmall, color = StudioCyan, fontSize = 10.sp)
      ChipSelectorRow(
        options =
          listOf(
            ExportResolution.ORIGINAL to "${strings.exportOriginalLabel} (${origW}×${origH})",
            ExportResolution.RES_720P to "720p",
            ExportResolution.RES_1080P to "1080p",
          ),
        selected = settings.resolution,
        onSelect = { res -> onUpdateSettings { it.copy(resolution = res) } },
      )
      ChipSelectorRow(
        options = listOf(24 to "24 FPS", 30 to "30 FPS", 60 to "60 FPS"),
        selected = settings.fps,
        onSelect = { fps -> onUpdateSettings { it.copy(fps = fps) } },
      )
      CompactSlider(
        label = strings.exportBitrateLabel,
        value = settings.bitrateMbps.toFloat(),
        range = 4f..24f,
        valueText = "${settings.bitrateMbps} Mbps",
        onValueChange = { br -> onUpdateSettings { it.copy(bitrateMbps = br.toInt()) } },
      )
      val estMb = settings.estimatedSizeMb(project.totalDurationUs)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "${strings.exportEstimateLabel}: ~${String.format(Locale.US, "%.1f MB", estMb)}",
          style = MaterialTheme.typography.labelSmall,
          color = StudioTextSecondary,
        )
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(Brush.horizontalGradient(listOf(StudioCyan, StudioViolet)))
              .clickable(onClick = onStartExport)
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .testTag("start_export_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = strings.startExport,
            style = MaterialTheme.typography.labelMedium,
            color = StudioObsidianBg,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

private fun toolHeaderInfo(tool: ToolCategory, strings: com.example.i18n.StudioStrings): Pair<ImageVector, String> =
  when (tool) {
    ToolCategory.MEDIA -> Icons.Default.Movie to strings.toolMedia
    ToolCategory.TEXT -> Icons.Default.Add to strings.toolText
    ToolCategory.EFFECTS -> Icons.Default.AutoAwesome to strings.toolEffects
    ToolCategory.RATIO -> Icons.Default.AspectRatio to strings.toolRatio
    ToolCategory.TRANSITIONS -> Icons.Default.SwapHoriz to strings.toolTransitions
    ToolCategory.KEYFRAMES -> Icons.Default.Diamond to strings.curveGraphTitle
    ToolCategory.COLOR -> Icons.Default.Tune to strings.toolColor
    ToolCategory.MASK -> Icons.Default.CropDin to strings.toolMask
    ToolCategory.VFX -> Icons.Default.AutoAwesome to strings.toolVfx
    ToolCategory.BLEND -> Icons.Default.Layers to strings.blendModeLabel
    ToolCategory.SPEED -> Icons.Default.Speed to strings.speedLabel
    ToolCategory.ANCHOR -> Icons.Default.MyLocation to strings.anchorPointTitle
    ToolCategory.EXPORT -> Icons.Default.Share to strings.exportTitle
  }

private data class GridOption(
  val icon: ImageVector,
  val label: String,
  val tag: String,
  val onClick: () -> Unit,
)

@Composable
private fun ActionGrid(items: List<GridOption>, selectedIdx: Int = -1, compact: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    items.forEachIndexed { idx, item ->
      val active = idx == selectedIdx
      Column(
        modifier =
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) StudioCyanDeep else Color(0xFF222C3B))
            .border(1.dp, if (active) StudioCyan else Color(0xFF344154), RoundedCornerShape(9.dp))
            .clickable(onClick = item.onClick)
            .padding(vertical = if (compact) 6.dp else 10.dp, horizontal = 4.dp)
            .testTag(item.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Icon(
          imageVector = item.icon,
          contentDescription = item.label,
          tint = if (active) StudioCyan else StudioTextPrimary,
          modifier = Modifier.size(if (compact) 16.dp else 18.dp),
        )
        Text(
          text = item.label,
          style = MaterialTheme.typography.labelSmall,
          color = if (active) StudioCyan else StudioTextSecondary,
          textAlign = TextAlign.Center,
          maxLines = 1,
          fontSize = if (compact) 9.sp else 10.sp,
        )
      }
    }
  }
}

@Composable
private fun <T> ChipSelectorRow(
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    options.forEach { (value, label) ->
      val isSelected = value == selected
      Box(
        modifier =
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) StudioCyanDeep else StudioPanelElevated)
            .border(1.dp, if (isSelected) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
            .clickable { onSelect(value) }
            .padding(vertical = 7.dp, horizontal = 3.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = if (isSelected) StudioCyan else StudioTextSecondary,
          maxLines = 1,
          fontSize = 10.sp,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun HintText(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = StudioTextMuted,
    modifier = Modifier.padding(vertical = 4.dp),
  )
}

private enum class VfxKind {
  PARTICLES,
  RGB_GLITCH,
  NEON_EDGE,
  SPARKLE,
  LIGHT_STREAK,
  BOKEH,
  VHS_RETRO,
  FILM_GRAIN,
  CAMERA_SHAKE,
  CHROMA_KEY,
}

private data class VfxCardOption(
  val kind: VfxKind,
  val label: String,
  val amount: Float,
  val updater: (EffectSpec, Float) -> EffectSpec,
)

private fun DrawScope.drawVfxPreviewThumbnail(kind: VfxKind) {
  val w = size.width
  val h = size.height
  when (kind) {
    VfxKind.PARTICLES -> {
      val pts = listOf(
        Offset(w * 0.22f, h * 0.35f) to Color(0xFF43D9E8),
        Offset(w * 0.48f, h * 0.68f) to Color(0xFFF6C66E),
        Offset(w * 0.65f, h * 0.28f) to Color(0xFF43D9E8),
        Offset(w * 0.80f, h * 0.62f) to Color(0xFFF6C66E),
        Offset(w * 0.35f, h * 0.25f) to Color.White,
      )
      pts.forEachIndexed { idx, (pos, col) ->
        drawCircle(col.copy(alpha = 0.35f), radius = if (idx % 2 == 0) 4.2f else 3.2f, center = pos)
        drawCircle(col, radius = if (idx % 2 == 0) 2.1f else 1.6f, center = pos)
      }
    }
    VfxKind.RGB_GLITCH -> {
      drawRect(Color(0xFFFF2D73).copy(alpha = 0.78f), Offset(w * 0.10f, h * 0.22f), Size(w * 0.68f, h * 0.16f))
      drawRect(Color(0xFF2DEBFF).copy(alpha = 0.80f), Offset(w * 0.24f, h * 0.32f), Size(w * 0.68f, h * 0.14f))
      drawRect(Color(0xFFFF2D73).copy(alpha = 0.75f), Offset(w * 0.06f, h * 0.64f), Size(w * 0.56f, h * 0.14f))
      drawRect(Color(0xFF2DEBFF).copy(alpha = 0.80f), Offset(w * 0.32f, h * 0.72f), Size(w * 0.58f, h * 0.12f))
    }
    VfxKind.NEON_EDGE -> {
      drawRect(
        brush = Brush.linearGradient(listOf(Color(0xFF43D9E8), Color(0xFFC452FF))),
        topLeft = Offset(3.5f, 3.5f),
        size = Size(w - 7f, h - 7f),
        style = Stroke(width = 3.5f),
      )
      drawRect(
        color = Color.White.copy(alpha = 0.65f),
        topLeft = Offset(4.5f, 4.5f),
        size = Size(w - 9f, h - 9f),
        style = Stroke(width = 1.1f),
      )
    }
    VfxKind.SPARKLE -> {
      listOf(
        Triple(w * 0.28f, h * 0.42f, h * 0.24f),
        Triple(w * 0.66f, h * 0.34f, h * 0.28f),
        Triple(w * 0.50f, h * 0.72f, h * 0.18f),
      ).forEachIndexed { idx, (sx, sy, arm) ->
        val p = Path().apply {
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
        drawPath(p, if (idx == 1) Color(0xFF8CF4FF) else Color(0xFFFFF8DC))
      }
    }
    VfxKind.LIGHT_STREAK -> {
      drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF43D9E8), Color.White, Color.Transparent)),
        start = Offset(0f, h * 0.5f),
        end = Offset(w, h * 0.5f),
        strokeWidth = 6f,
      )
      drawCircle(Color.White.copy(alpha = 0.85f), radius = 4f, center = Offset(w * 0.52f, h * 0.5f))
    }
    VfxKind.BOKEH -> {
      drawCircle(Color(0xFF43D9E8).copy(alpha = 0.45f), radius = h * 0.28f, center = Offset(w * 0.32f, h * 0.48f))
      drawCircle(Color(0xFFA876FF).copy(alpha = 0.48f), radius = h * 0.26f, center = Offset(w * 0.54f, h * 0.38f))
      drawCircle(Color(0xFFFFC466).copy(alpha = 0.48f), radius = h * 0.24f, center = Offset(w * 0.68f, h * 0.62f))
    }
    VfxKind.VHS_RETRO -> {
      for (i in 1..5) {
        val y = h * (i / 6f)
        drawLine(Color.Black.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
      }
      drawRect(Color(0xFFFF5CC4).copy(alpha = 0.72f), Offset(0f, h * 0.44f), Size(w, h * 0.16f))
      drawRect(Color(0xFF43D9E8).copy(alpha = 0.65f), Offset(0f, h * 0.50f), Size(w, h * 0.06f))
    }
    VfxKind.FILM_GRAIN -> {
      for (i in 0 until 24) {
        val gx = ((i * 37) % 100) / 100f * w
        val gy = ((i * 53) % 100) / 100f * h
        drawRect(
          color = if (i % 2 == 0) Color(0xFFF5F2E8).copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.65f),
          topLeft = Offset(gx, gy),
          size = Size(2f, 2f),
        )
      }
    }
    VfxKind.CAMERA_SHAKE -> {
      drawRect(
        color = Color(0xFF43D9E8).copy(alpha = 0.45f),
        topLeft = Offset(w * 0.14f, h * 0.20f),
        size = Size(w * 0.62f, h * 0.58f),
        style = Stroke(width = 1.5f),
      )
      drawRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.24f, h * 0.26f),
        size = Size(w * 0.62f, h * 0.58f),
        style = Stroke(width = 1.8f),
      )
    }
    VfxKind.CHROMA_KEY -> {
      val cell = 6f
      val cols = (w / cell).toInt() + 1
      val rows = (h / cell).toInt() + 1
      for (r in 0 until rows) {
        for (c in 0 until cols) {
          val dark = (r + c) % 2 == 0
          drawRect(
            color = if (dark) Color(0xFF283242) else Color(0xFF3E4B5E),
            topLeft = Offset(c * cell, r * cell),
            size = Size(cell, cell),
          )
        }
      }
      drawRect(
        color = Color(0xFF2ECC71).copy(alpha = 0.72f),
        topLeft = Offset(w * 0.48f, 0f),
        size = Size(w * 0.52f, h),
      )
    }
  }
}
