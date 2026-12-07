package com.example.ui.editor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.AssetKind
import com.example.domain.model.TrackType
import com.example.i18n.LocalStudioStrings
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanBorder
import com.example.ui.theme.StudioCyanDeep
import com.example.ui.theme.StudioErrorRed
import com.example.ui.theme.StudioInspectorSurface
import com.example.ui.theme.StudioObsidianBg
import com.example.ui.theme.StudioPanelDark
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import java.util.Locale

@Composable
fun FrocksWorkspaceScreen(viewModel: EditorViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val previewBitmap by viewModel.previewBitmap.collectAsStateWithLifecycle()
  val clipFilmstrips by viewModel.clipFilmstrips.collectAsStateWithLifecycle()
  val strings = LocalStudioStrings.current
  val context = LocalContext.current
  var showHeaderRenameDialog by remember { mutableStateOf(false) }
  var showRatioMenu by remember { mutableStateOf(false) }

  if (!state.isFullscreenPreview) {
    BackHandler {
      when {
        showRatioMenu -> showRatioMenu = false
        state.activeAudioBar != null -> viewModel.closeAudioBar()
        state.isDrawerOpen -> viewModel.closeDrawer()
        else -> viewModel.exitStudioToHome()
      }
    }
  }

  val videoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let {
        viewModel.importMediaUri(it, AssetKind.VIDEO, strings.mediaImportedToast, strings.mediaImportErrorToast)
      }
    }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let {
        viewModel.importMediaUri(it, AssetKind.IMAGE, strings.mediaImportedToast, strings.mediaImportErrorToast)
      }
    }

  val audioPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let {
        viewModel.importMediaUri(it, AssetKind.AUDIO, strings.mediaImportedToast, strings.mediaImportErrorToast)
      }
    }

  val cubeLutPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let {
        viewModel.importCubeLutUri(it, strings.lutImportedToast, strings.lutImportErrorToast)
      }
    }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(StudioObsidianBg)
        .statusBarsPadding()
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Clean Top Studio Bar
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(StudioPanelDark)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          onClick = { viewModel.exitStudioToHome() },
          modifier = Modifier.minimumInteractiveComponentSize().size(36.dp).testTag("back_to_home_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = strings.backToProjects,
            tint = StudioTextPrimary,
            modifier = Modifier.size(19.dp),
          )
        }

        Row(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .clickable { showHeaderRenameDialog = true }
              .padding(horizontal = 4.dp, vertical = 6.dp)
              .testTag("studio_header_project_name"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = state.project.name,
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = strings.renameProject,
            tint = StudioTextMuted,
            modifier = Modifier.size(13.dp),
          )
        }

        // Interactive Aspect Ratio Selector Trigger in Top Header
        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (showRatioMenu) StudioCyanDeep else StudioPanelElevated)
              .border(
                width = 1.dp,
                color = if (showRatioMenu) StudioCyan else StudioBorderLine,
                shape = RoundedCornerShape(8.dp),
              )
              .clickable { showRatioMenu = !showRatioMenu }
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag("header_ratio_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Default.AspectRatio,
            contentDescription = strings.aspectRatioLabel,
            tint = StudioCyan,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = state.project.aspectRatioLabel,
            style = MaterialTheme.typography.labelSmall,
            color = StudioTextPrimary,
            fontWeight = FontWeight.Bold,
          )
          Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = strings.aspectRatioLabel,
            tint = if (showRatioMenu) StudioCyan else StudioTextMuted,
            modifier = Modifier.size(14.dp),
          )
        }

        IconButton(
          onClick = { viewModel.undo() },
          enabled = state.canUndo,
          modifier = Modifier.size(32.dp).testTag("undo_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Undo,
            contentDescription = strings.undo,
            tint = if (state.canUndo) StudioTextPrimary else StudioTextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
          )
        }

        IconButton(
          onClick = { viewModel.redo() },
          enabled = state.canRedo,
          modifier = Modifier.size(32.dp).testTag("redo_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Redo,
            contentDescription = strings.redo,
            tint = if (state.canRedo) StudioTextPrimary else StudioTextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
          )
        }

        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(9.dp))
              .background(Brush.horizontalGradient(listOf(StudioCyan, StudioViolet)))
              .clickable { viewModel.openTool(ToolCategory.EXPORT) }
              .padding(horizontal = 10.dp, vertical = 7.dp)
              .testTag("export_toolbar_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = strings.exportButton,
            style = MaterialTheme.typography.labelSmall,
            color = StudioObsidianBg,
            fontWeight = FontWeight.ExtraBold,
          )
          Icon(
            imageVector = Icons.Default.IosShare,
            contentDescription = strings.exportButton,
            tint = StudioObsidianBg,
            modifier = Modifier.size(13.dp),
          )
        }
      }

      Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(StudioBorderLine))

      // 2. Fixed 480p Proxy Preview Canvas Area
      PreviewCanvasSection(
        project = state.project,
        playheadUs = state.playheadUs,
        isPlaying = state.isPlaying,
        showSafeArea = state.showSafeArea,
        isEditingAnchor = state.isEditingAnchor,
        selectedClip = state.selectedClip,
        previewBitmap = previewBitmap,
        onToggleSafeArea = { viewModel.toggleSafeArea() },
        onOpenFullscreen = { viewModel.toggleFullscreenPreview(true) },
        onTogglePlay = { viewModel.togglePlayback() },
        onStepFrame = { dir -> viewModel.stepFrame(dir) },
        onDragSelectedLayer = { px, py -> viewModel.updateSelectedTransform(posX = px, posY = py) },
        onDragAnchorPoint = { ax, ay -> viewModel.updateSelectedAnchor(ax, ay, previewOnly = true) },
        onDragLayerStart = { viewModel.snapshotBeforeGesture() },
        onDragLayerEnd = { viewModel.commitGestureProject() },
        modifier = Modifier.weight(1f),
      )

      // 3. Multi-track Timeline Area
      TimelineSection(
        project = state.project,
        playheadUs = state.playheadUs,
        selectedClipId = state.selectedClipId,
        snapEnabled = state.snapEnabled,
        pxPerSec = state.timelinePxPerSec,
        clipFilmstrips = clipFilmstrips,
        onSeekTo = { viewModel.seekTo(it) },
        onScrubStart = {
          if (state.isPlaying) viewModel.pausePlayback()
          viewModel.closeDrawer()
          viewModel.closeAudioBar()
        },
        onSelectClip = { viewModel.selectClip(it) },
        onAddTrack = {
          val trackName = "${strings.trackCustom} ${state.project.tracks.size + 1}"
          viewModel.addTrack(TrackType.VIDEO, trackName, strings.trackAddedToast)
        },
        onToggleSnap = { viewModel.toggleSnap() },
        onZoom = { factor -> viewModel.adjustTimelineZoom(factor) },
        onToggleTrackMute = { viewModel.toggleTrackMute(it) },
        onToggleTrackHidden = { viewModel.toggleTrackHidden(it) },
        onToggleTrackLock = { viewModel.toggleTrackLock(it) },
        onGestureStart = {
          viewModel.closeDrawer()
          viewModel.closeAudioBar()
          viewModel.snapshotBeforeGesture()
        },
        onMoveClip = { id, start, preview -> viewModel.moveSelectedClip(id, start, preview) },
        onTrimClipStart = { id, delta, preview -> viewModel.trimClipStart(id, delta, preview) },
        onTrimClipEnd = { id, delta, preview -> viewModel.trimClipEnd(id, delta, preview) },
        onGestureEnd = { viewModel.commitGestureProject() },
        onClickTransitionJunction = { clipId, cutTimeUs ->
          viewModel.openTransitionAtJunction(clipId, cutTimeUs)
        },
        modifier = Modifier.height(192.dp),
      )

      Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(StudioBorderLine))

      // 4. CapCut-Style Contextual Bottom Toolbar (Primary vs Audio/Text/Visual Clip Mode)
      val selectedClip = state.selectedClip
      val selectedTrack =
        selectedClip?.let { sc ->
          state.project.tracks.firstOrNull { t -> t.clips.any { it.id == sc.id } }
        }
      val selectedAsset = selectedClip?.let { state.project.assets[it.assetId] }
      val clipCategory =
        when {
          selectedClip == null -> null
          selectedTrack?.type == TrackType.AUDIO || selectedAsset?.kind == AssetKind.AUDIO -> SelectedClipCategory.AUDIO
          selectedClip.textSpec != null || selectedAsset?.kind == AssetKind.TEXT || selectedTrack?.type == TrackType.TEXT ->
            SelectedClipCategory.TEXT
          else -> SelectedClipCategory.VISUAL
        }
      val hasVideoAudio = selectedAsset?.kind == AssetKind.VIDEO && selectedAsset.hasAudio

      CapCutContextualToolbar(
        clipCategory = clipCategory,
        hasVideoAudio = hasVideoAudio,
        selectedClip = selectedClip,
        activeTool = state.activeTool,
        isDrawerOpen = state.isDrawerOpen,
        activeAudioBar = state.activeAudioBar,
        onBackToPrimary = {
          viewModel.selectClip(null)
          viewModel.closeDrawer()
        },
        onImportAudioDirect = {
          viewModel.closeDrawer()
          viewModel.closeAudioBar()
          audioPicker.launch(arrayOf("audio/*"))
        },
        onOpenEffectsSmart = { viewModel.openEffectsSmart(strings.noClipSelectedHint) },
        onOpenTool = { viewModel.openTool(it) },
        onToggleAudioBar = { viewModel.toggleAudioBar(it) },
        onToggleAudioMute = {
          selectedClip?.let { viewModel.updateSelectedAudio(muted = !it.audioSpec.muted) }
        },
        onToggleAudioDuck = {
          selectedClip?.let { viewModel.updateSelectedAudio(autoDucking = !it.audioSpec.autoDucking) }
        },
        onSplit = { viewModel.splitSelectedClip(strings.clipSplitToast) },
        onDuplicate = { viewModel.duplicateSelectedClip(strings.clipDuplicatedToast) },
        onDelete = { viewModel.deleteSelectedClip(strings.clipDeletedToast) },
      )
    }

    // 5a. Slim 1-Row Inline Audio Slider Bar (replaces bulky Audio Inspector)
    SlimAudioControlBar(
      visible = state.selectedClip != null && state.activeAudioBar != null && !state.isFullscreenPreview,
      mode = state.activeAudioBar,
      clip = state.selectedClip,
      onClose = { viewModel.closeAudioBar() },
      onUpdateAudio = { vol, fadeIn, fadeOut ->
        viewModel.updateSelectedAudio(volume = vol, fadeInUs = fadeIn, fadeOutUs = fadeOut)
      },
      modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 64.dp),
    )

    // 5b. Floating Mini Inspector Dialog positioned cleanly above bottom toolbar
    InspectorDrawer(
      visible = state.isDrawerOpen && !state.isFullscreenPreview,
      activeTool = state.activeTool,
      project = state.project,
      playheadUs = state.playheadUs,
      selectedClip = state.selectedClip,
      isEditingAnchor = state.isEditingAnchor,
      exportSettings = state.exportSettings,
      exportState = state.exportState,
      onClose = { viewModel.closeDrawer() },
      onPickVideo = {
        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
      },
      onPickImage = {
        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onPickCubeLut = {
        cubeLutPicker.launch(arrayOf("*/*"))
      },
      onAddSolid = {
        viewModel.addColorSolidLayer(strings.addSolidLayer, 0xFF1F3851L, 0xFF562E57L, isShape = false)
        viewModel.closeDrawer()
      },
      onAddShape = {
        viewModel.addColorSolidLayer(strings.addShapeLayer, 0xFF43D9E8L, 0xFF9B83FFL, isShape = true)
        viewModel.closeDrawer()
      },
      onAddText = { txt ->
        viewModel.addTextLayer(txt)
        viewModel.closeDrawer()
      },
      viewModel = viewModel,
      onShareExportedUri = { uri ->
        val shareIntent =
          Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
        context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_video_title)))
      },
      modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 64.dp),
    )

    // 5c. In-tree Aspect Ratio Popover (avoids native PopupWindow / BLASTBufferQueue lifecycle)
    if (showRatioMenu && !state.isFullscreenPreview) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) { showRatioMenu = false }
      )
    }
    AnimatedVisibility(
      visible = showRatioMenu && !state.isFullscreenPreview,
      enter = fadeIn() + slideInVertically { -it / 3 },
      exit = fadeOut() + slideOutVertically { -it / 3 },
      modifier = Modifier.align(Alignment.TopEnd).padding(top = 50.dp, end = 10.dp),
    ) {
      Row(
        modifier =
          Modifier
            .shadow(12.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(StudioPanelElevated)
            .border(1.dp, StudioBorderLine, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AspectRatioPreset.entries.forEach { preset ->
          val isSelected =
            state.project.canvasWidth == preset.width && state.project.canvasHeight == preset.height
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSelected) StudioCyanDeep else StudioPanelDark)
                .border(
                  width = 1.dp,
                  color = if (isSelected) StudioCyan else StudioBorderLine,
                  shape = RoundedCornerShape(8.dp),
                )
                .clickable {
                  viewModel.updateCanvasRatio(preset)
                  showRatioMenu = false
                }
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("header_ratio_option_${preset.name}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = preset.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (isSelected) StudioCyan else StudioTextPrimary,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
            )
          }
        }
      }
    }

    // 6. Fullscreen 480p Preview Overlay
    FullscreenPreviewOverlay(
      visible = state.isFullscreenPreview,
      project = state.project,
      playheadUs = state.playheadUs,
      isPlaying = state.isPlaying,
      previewBitmap = previewBitmap,
      onSeekTo = { viewModel.seekTo(it) },
      onTogglePlay = { viewModel.togglePlayback() },
      onExit = { viewModel.toggleFullscreenPreview(false) },
    )

    // 7. Toast Pill
    AnimatedVisibility(
      visible = state.toastMessage != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
    ) {
      state.toastMessage?.let { msg ->
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFFEAFBFF))
              .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.labelMedium,
            color = StudioObsidianBg,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    if (showHeaderRenameDialog) {
      var renameInput by remember(state.project.name) { mutableStateOf(state.project.name) }
      AlertDialog(
        onDismissRequest = { showHeaderRenameDialog = false },
        containerColor = StudioPanelElevated,
        title = { Text(strings.renameProject, color = StudioTextPrimary) },
        text = {
          OutlinedTextField(
            value = renameInput,
            onValueChange = { renameInput = it },
            label = { Text(strings.projectNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("header_rename_project_input"),
          )
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.renameExistingProject(state.project.id, renameInput)
              showHeaderRenameDialog = false
            },
            enabled = renameInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
            modifier = Modifier.testTag("confirm_header_rename_button"),
          ) {
            Text(strings.confirm, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { showHeaderRenameDialog = false }) {
            Text(strings.cancel, color = StudioTextSecondary)
          }
        },
      )
    }
  }
}

private enum class SelectedClipCategory {
  AUDIO,
  TEXT,
  VISUAL,
}

private data class ContextualBarItem(
  val icon: ImageVector,
  val label: String,
  val tag: String,
  val selected: Boolean = false,
  val tint: Color? = null,
  val onClick: () -> Unit,
)

@Composable
private fun CapCutContextualToolbar(
  clipCategory: SelectedClipCategory?,
  hasVideoAudio: Boolean,
  selectedClip: com.example.domain.model.Clip?,
  activeTool: ToolCategory,
  isDrawerOpen: Boolean,
  activeAudioBar: AudioBarMode?,
  onBackToPrimary: () -> Unit,
  onImportAudioDirect: () -> Unit,
  onOpenEffectsSmart: () -> Unit,
  onOpenTool: (ToolCategory) -> Unit,
  onToggleAudioBar: (AudioBarMode) -> Unit,
  onToggleAudioMute: () -> Unit,
  onToggleAudioDuck: () -> Unit,
  onSplit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalStudioStrings.current

  AnimatedContent(
    targetState = clipCategory,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    label = "contextual_toolbar",
    modifier =
      Modifier
        .fillMaxWidth()
        .background(StudioPanelDark)
        .navigationBarsPadding(),
  ) { category ->
    if (category == null) {
      // Primary Mode: Clean 4-item CapCut Bar (Audio launches picker directly without inspector)
      val primaryItems =
        listOf(
          ContextualBarItem(Icons.Default.PermMedia, strings.toolMedia, "tool_media", isDrawerOpen && activeTool == ToolCategory.MEDIA) {
            onOpenTool(ToolCategory.MEDIA)
          },
          ContextualBarItem(Icons.Default.LibraryMusic, strings.toolAudio, "tool_audio", false, onClick = onImportAudioDirect),
          ContextualBarItem(Icons.Default.TextFields, strings.toolText, "tool_text", isDrawerOpen && activeTool == ToolCategory.TEXT) {
            onOpenTool(ToolCategory.TEXT)
          },
          ContextualBarItem(Icons.Default.AutoFixHigh, strings.toolEffects, "tool_effects", isDrawerOpen && activeTool == ToolCategory.EFFECTS) {
            onOpenEffectsSmart()
          },
        )
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        primaryItems.forEach { item -> ToolbarIconButton(item) }
      }
    } else {
      val isMuted = selectedClip?.audioSpec?.muted == true
      val isDucking = selectedClip?.audioSpec?.autoDucking == true
      val clipItems =
        when (category) {
          SelectedClipCategory.AUDIO ->
            listOf(
              ContextualBarItem(Icons.Default.ContentCut, strings.splitClip, "split_clip_button", tint = StudioCyan, onClick = onSplit),
              ContextualBarItem(
                Icons.AutoMirrored.Filled.VolumeUp,
                strings.audioVolume,
                "audio_volume_button",
                selected = activeAudioBar == AudioBarMode.VOLUME,
              ) { onToggleAudioBar(AudioBarMode.VOLUME) },
              ContextualBarItem(
                Icons.Default.GraphicEq,
                "Fade",
                "audio_fade_button",
                selected = activeAudioBar == AudioBarMode.FADE,
              ) { onToggleAudioBar(AudioBarMode.FADE) },
              ContextualBarItem(
                Icons.Default.Tune,
                strings.audioDuckShort,
                "audio_duck_button",
                selected = isDucking,
                onClick = onToggleAudioDuck,
              ),
              ContextualBarItem(
                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                strings.audioMuteClip,
                "audio_mute_button",
                selected = isMuted,
                tint = if (isMuted) StudioErrorRed else null,
                onClick = onToggleAudioMute,
              ),
              ContextualBarItem(Icons.Default.ContentCopy, strings.duplicateClip, "duplicate_clip_button", onClick = onDuplicate),
              ContextualBarItem(Icons.Default.DeleteOutline, strings.deleteClip, "delete_clip_button", tint = StudioErrorRed, onClick = onDelete),
            )

          SelectedClipCategory.TEXT ->
            listOf(
              ContextualBarItem(Icons.Default.ContentCut, strings.splitClip, "split_clip_button", tint = StudioCyan, onClick = onSplit),
              ContextualBarItem(Icons.Default.TextFields, strings.toolText, "tool_text_clip", isDrawerOpen && activeTool == ToolCategory.TEXT) {
                onOpenTool(ToolCategory.TEXT)
              },
              ContextualBarItem(Icons.Default.Diamond, strings.toolKeyframes, "tool_keyframes", isDrawerOpen && activeTool == ToolCategory.KEYFRAMES) {
                onOpenTool(ToolCategory.KEYFRAMES)
              },
              ContextualBarItem(Icons.Default.AutoFixHigh, strings.toolEffects, "tool_effects_clip", isDrawerOpen && activeTool == ToolCategory.EFFECTS) {
                onOpenTool(ToolCategory.EFFECTS)
              },
              ContextualBarItem(Icons.Default.Layers, strings.toolBlend, "tool_blend", isDrawerOpen && activeTool == ToolCategory.BLEND) {
                onOpenTool(ToolCategory.BLEND)
              },
              ContextualBarItem(Icons.Default.MyLocation, strings.toolAnchor, "tool_anchor", isDrawerOpen && activeTool == ToolCategory.ANCHOR) {
                onOpenTool(ToolCategory.ANCHOR)
              },
              ContextualBarItem(Icons.Default.ContentCopy, strings.duplicateClip, "duplicate_clip_button", onClick = onDuplicate),
              ContextualBarItem(Icons.Default.DeleteOutline, strings.deleteClip, "delete_clip_button", tint = StudioErrorRed, onClick = onDelete),
            )

          SelectedClipCategory.VISUAL ->
            buildList {
              add(ContextualBarItem(Icons.Default.ContentCut, strings.splitClip, "split_clip_button", tint = StudioCyan, onClick = onSplit))
              add(
                ContextualBarItem(Icons.Default.Speed, strings.toolSpeed, "tool_speed", isDrawerOpen && activeTool == ToolCategory.SPEED) {
                  onOpenTool(ToolCategory.SPEED)
                }
              )
              add(
                ContextualBarItem(Icons.Default.Diamond, strings.toolKeyframes, "tool_keyframes", isDrawerOpen && activeTool == ToolCategory.KEYFRAMES) {
                  onOpenTool(ToolCategory.KEYFRAMES)
                }
              )
              add(
                ContextualBarItem(Icons.Default.ColorLens, strings.toolColor, "tool_color", isDrawerOpen && activeTool == ToolCategory.COLOR) {
                  onOpenTool(ToolCategory.COLOR)
                }
              )
              add(
                ContextualBarItem(Icons.Default.AutoFixHigh, strings.toolEffects, "tool_effects_clip", isDrawerOpen && activeTool == ToolCategory.EFFECTS) {
                  onOpenTool(ToolCategory.EFFECTS)
                }
              )
              add(
                ContextualBarItem(Icons.Default.Crop, strings.toolMask, "tool_mask", isDrawerOpen && activeTool == ToolCategory.MASK) {
                  onOpenTool(ToolCategory.MASK)
                }
              )
              add(
                ContextualBarItem(Icons.Default.Layers, strings.toolBlend, "tool_blend", isDrawerOpen && activeTool == ToolCategory.BLEND) {
                  onOpenTool(ToolCategory.BLEND)
                }
              )
              add(
                ContextualBarItem(Icons.Default.MyLocation, strings.toolAnchor, "tool_anchor", isDrawerOpen && activeTool == ToolCategory.ANCHOR) {
                  onOpenTool(ToolCategory.ANCHOR)
                }
              )
              add(
                ContextualBarItem(Icons.Default.AutoAwesome, strings.toolVfx, "tool_vfx", isDrawerOpen && activeTool == ToolCategory.VFX) {
                  onOpenTool(ToolCategory.VFX)
                }
              )
              if (hasVideoAudio) {
                add(
                  ContextualBarItem(
                    Icons.AutoMirrored.Filled.VolumeUp,
                    strings.audioVolume,
                    "video_audio_volume_button",
                    selected = activeAudioBar == AudioBarMode.VOLUME,
                  ) { onToggleAudioBar(AudioBarMode.VOLUME) }
                )
                add(
                  ContextualBarItem(
                    if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    strings.audioMuteClip,
                    "video_audio_mute_button",
                    selected = isMuted,
                    tint = if (isMuted) StudioErrorRed else null,
                    onClick = onToggleAudioMute,
                  )
                )
              }
              add(ContextualBarItem(Icons.Default.ContentCopy, strings.duplicateClip, "duplicate_clip_button", onClick = onDuplicate))
              add(ContextualBarItem(Icons.Default.DeleteOutline, strings.deleteClip, "delete_clip_button", tint = StudioErrorRed, onClick = onDelete))
            }
        }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(StudioPanelElevated)
              .border(1.dp, StudioBorderLine, RoundedCornerShape(10.dp))
              .clickable(onClick = onBackToPrimary)
              .padding(horizontal = 8.dp, vertical = 10.dp)
              .testTag("deselect_clip_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = strings.closeDrawer,
            tint = StudioTextPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
        clipItems.forEach { item -> ToolbarIconButton(item) }
      }
    }
  }
}

@Composable
private fun SlimAudioControlBar(
  visible: Boolean,
  mode: AudioBarMode?,
  clip: com.example.domain.model.Clip?,
  onClose: () -> Unit,
  onUpdateAudio: (volume: Float?, fadeInUs: Long?, fadeOutUs: Long?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalStudioStrings.current
  AnimatedVisibility(
    visible = visible && mode != null && clip != null,
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut(),
    modifier = modifier,
  ) {
    if (mode != null && clip != null) {
      Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.BottomCenter,
      ) {
        Row(
          modifier =
            Modifier
              .widthIn(max = 580.dp)
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(StudioInspectorSurface.copy(alpha = 0.97f))
              .border(1.dp, StudioBorderLine, RoundedCornerShape(14.dp))
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("slim_audio_control_bar"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            when (mode) {
              AudioBarMode.VOLUME -> {
                CompactSlider(
                  label = strings.audioVolume,
                  value = clip.audioSpec.volume,
                  range = 0f..1.5f,
                  valueText = "${(clip.audioSpec.volume * 100).toInt()}%",
                  onValueChange = { onUpdateAudio(it, null, null) },
                )
              }
              AudioBarMode.FADE -> {
                CompactSlider(
                  label = strings.audioFadeIn,
                  value = clip.audioSpec.fadeInUs / 1_000_000f,
                  range = 0f..3f,
                  valueText = String.format(Locale.US, "%.1fs", clip.audioSpec.fadeInUs / 1_000_000f),
                  onValueChange = { onUpdateAudio(null, (it * 1_000_000f).toLong(), null) },
                )
                CompactSlider(
                  label = strings.audioFadeOut,
                  value = clip.audioSpec.fadeOutUs / 1_000_000f,
                  range = 0f..3f,
                  valueText = String.format(Locale.US, "%.1fs", clip.audioSpec.fadeOutUs / 1_000_000f),
                  onValueChange = { onUpdateAudio(null, null, (it * 1_000_000f).toLong()) },
                )
              }
            }
          }
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(StudioPanelElevated)
                .clickable(onClick = onClose)
                .padding(6.dp)
                .testTag("close_slim_audio_bar"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = strings.closeDrawer,
              tint = StudioTextSecondary,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ToolbarIconButton(item: ContextualBarItem) {
  val iconTint =
    when {
      item.selected -> StudioCyan
      item.tint != null -> item.tint
      else -> StudioTextSecondary
    }
  Column(
    modifier =
      Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(if (item.selected) StudioCyanDeep else Color.Transparent)
        .then(
          if (item.selected) Modifier.border(1.dp, StudioCyanBorder, RoundedCornerShape(10.dp))
          else Modifier
        )
        .clickable(onClick = item.onClick)
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag(item.tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = item.icon,
      contentDescription = item.label,
      tint = iconTint,
      modifier = Modifier.size(18.dp),
    )
    Text(
      text = item.label,
      style = MaterialTheme.typography.labelSmall,
      color = if (item.selected) StudioCyan else (item.tint ?: StudioTextMuted),
      fontSize = 10.sp,
      maxLines = 1,
    )
  }
}
