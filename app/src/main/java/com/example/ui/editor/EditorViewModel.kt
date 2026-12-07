package com.example.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectRepository
import com.example.domain.engine.CommandHistory
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.engine.TimelineMutator
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.AssetKind
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.BlendModeType
import com.example.domain.model.Clip
import com.example.domain.model.ColorAdjustSpec
import com.example.domain.model.EasingType
import com.example.domain.model.EffectSpec
import com.example.domain.model.ExportSettings
import com.example.domain.model.LutPreset
import com.example.domain.model.MaskShape
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.TextSpec
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.i18n.AppLanguage
import com.example.i18n.LanguagePreferences
import com.example.platform.export.ExportResult
import com.example.platform.export.Mp4ExportEngine
import com.example.platform.media.AudioPreviewPlayer
import com.example.platform.media.CubeLutParser
import com.example.platform.media.MediaAssetImporter
import com.example.platform.media.MediaFrameCache
import com.example.platform.render.FrameCanvasRenderer
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ToolCategory {
  MEDIA,
  TEXT,
  EFFECTS,
  RATIO,
  TRANSITIONS,
  KEYFRAMES,
  COLOR,
  MASK,
  VFX,
  BLEND,
  SPEED,
  ANCHOR,
  EXPORT,
}

enum class AudioBarMode {
  VOLUME,
  FADE,
}

enum class HomeTab {
  STUDIO,
  HISTORY,
  SETTINGS,
}

sealed class ExportUiState {
  data object Idle : ExportUiState()
  data class Exporting(val progress: Float) : ExportUiState()
  data class Completed(val result: ExportResult.Success) : ExportUiState()
  data class Failed(val message: String) : ExportUiState()
  data object Cancelled : ExportUiState()
}

data class EditorUiState(
  val isInStudio: Boolean = false,
  val homeTab: HomeTab = HomeTab.STUDIO,
  val project: Project = Project(),
  val allProjects: List<Project> = emptyList(),
  val language: AppLanguage = AppLanguage.defaultFromLocale(),
  val defaultAspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
  val defaultFps: Int = 30,
  val playheadUs: Long = 1_200_000L,
  val isPlaying: Boolean = false,
  val isFullscreenPreview: Boolean = false,
  val isEditingAnchor: Boolean = false,
  val selectedClipId: String? = null,
  val activeTool: ToolCategory = ToolCategory.MEDIA,
  val isDrawerOpen: Boolean = false,
  val activeAudioBar: AudioBarMode? = null,
  val isProjectBrowserOpen: Boolean = false,
  val showSafeArea: Boolean = true,
  val snapEnabled: Boolean = true,
  val timelinePxPerSec: Float = 44f,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val isSaving: Boolean = false,
  val isImportingMedia: Boolean = false,
  val exportSettings: ExportSettings = ExportSettings(),
  val exportState: ExportUiState = ExportUiState.Idle,
  val toastMessage: String? = null,
) {
  val selectedClip: Clip?
    get() = selectedClipId?.let { id -> project.tracks.flatMap { it.clips }.firstOrNull { it.id == id } }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = ProjectRepository(application)
  private val languagePrefs = LanguagePreferences(application)
  private val mediaImporter = MediaAssetImporter(application)
  private val frameCache = MediaFrameCache()
  private val frameRenderer = FrameCanvasRenderer(frameCache)
  private val exportEngine = Mp4ExportEngine(application, frameCache)
  private val audioPlayer = AudioPreviewPlayer()
  private val commandHistory = CommandHistory()

  private val _uiState = MutableStateFlow(EditorUiState())
  val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

  private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
  val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

  private val _projectThumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
  val projectThumbnails: StateFlow<Map<String, Bitmap>> = _projectThumbnails.asStateFlow()

  private val _clipFilmstrips = MutableStateFlow<Map<String, List<Bitmap>>>(emptyMap())
  val clipFilmstrips: StateFlow<Map<String, List<Bitmap>>> = _clipFilmstrips.asStateFlow()
  private val filmstripCacheKeys = mutableMapOf<String, String>()
  private var filmstripJob: Job? = null

  private var playbackJob: Job? = null
  private var autosaveJob: Job? = null
  private var renderJob: Job? = null
  private var exportJob: Job? = null
  private var exportCancelFlag = AtomicBoolean(false)
  private var toastJob: Job? = null

  init {
    viewModelScope.launch {
      languagePrefs.settingsFlow.collect { prefs ->
        _uiState.update {
          it.copy(
            language = prefs.language,
            defaultAspectRatio = prefs.defaultAspectRatio,
            defaultFps = prefs.defaultFps,
            showSafeArea = prefs.showSafeArea,
          )
        }
      }
    }
    viewModelScope.launch {
      val initial = repository.loadOrCreateDefault()
      val list = repository.listProjects()
      _uiState.update {
        it.copy(
          project = initial,
          allProjects = list,
          selectedClipId = null, // Start in clean CapCut primary toolbar mode; tap clip for context tools
          playheadUs = 1_200_000L.coerceAtMost(initial.totalDurationUs),
        )
      }
      renderCurrentFrame()
      refreshThumbnails(list, forceIds = emptySet())
      refreshClipFilmstrips(initial)
    }
  }

  fun selectHomeTab(tab: HomeTab) {
    _uiState.update { it.copy(homeTab = tab) }
    if (tab == HomeTab.HISTORY) {
      viewModelScope.launch {
        val list = repository.listProjects()
        _uiState.update { it.copy(allProjects = list) }
        refreshThumbnails(list, forceIds = emptySet())
      }
    }
  }

  fun enterStudio() {
    _uiState.update {
      it.copy(
        isInStudio = true,
        isDrawerOpen = false,
        isProjectBrowserOpen = false,
      )
    }
    renderCurrentFrame()
  }

  fun exitStudioToHome() {
    pausePlayback()
    val current = _uiState.value.project
    _uiState.update {
      it.copy(
        isInStudio = false,
        isDrawerOpen = false,
        isFullscreenPreview = false,
        isEditingAnchor = false,
        isProjectBrowserOpen = false,
      )
    }
    viewModelScope.launch {
      repository.saveProject(current)
      val list = repository.listProjects()
      _uiState.update { it.copy(allProjects = list) }
      refreshThumbnails(list, forceIds = setOf(current.id))
    }
  }

  fun setLanguage(language: AppLanguage, toastText: String? = null) {
    viewModelScope.launch {
      languagePrefs.setLanguage(language)
      toastText?.let { showToast(it) }
    }
  }

  fun setDefaultAspectRatio(preset: AspectRatioPreset) {
    viewModelScope.launch { languagePrefs.setDefaultAspectRatio(preset) }
  }

  fun setDefaultFps(fps: Int) {
    viewModelScope.launch { languagePrefs.setDefaultFps(fps) }
  }

  fun setDefaultShowSafeArea(show: Boolean) {
    viewModelScope.launch { languagePrefs.setShowSafeArea(show) }
  }

  fun showToast(message: String) {
    toastJob?.cancel()
    _uiState.update { it.copy(toastMessage = message) }
    toastJob =
      viewModelScope.launch {
        delay(2000)
        _uiState.update { it.copy(toastMessage = null) }
      }
  }

  fun openTool(tool: ToolCategory) {
    _uiState.update {
      val shouldOpen = !(it.activeTool == tool && it.isDrawerOpen)
      it.copy(
        activeTool = tool,
        isDrawerOpen = shouldOpen,
        activeAudioBar = if (shouldOpen) null else it.activeAudioBar,
        isEditingAnchor = tool == ToolCategory.ANCHOR && shouldOpen,
      )
    }
  }

  fun openEffectsSmart(noClipToast: String) {
    val state = _uiState.value
    if (state.selectedClipId != null) {
      openTool(ToolCategory.EFFECTS)
      return
    }
    val playhead = state.playheadUs
    val candidate =
      state.project.tracks
        .filter { it.type != TrackType.AUDIO && !it.hidden }
        .sortedByDescending { it.order }
        .flatMap { it.clips }
        .firstOrNull { clip ->
          val kind = state.project.assets[clip.assetId]?.kind
          kind != AssetKind.AUDIO && playhead in clip.timelineStartUs until clip.timelineEndUs
        }
    if (candidate != null) {
      _uiState.update {
        it.copy(
          selectedClipId = candidate.id,
          activeTool = ToolCategory.EFFECTS,
          isDrawerOpen = true,
          activeAudioBar = null,
          isEditingAnchor = false,
        )
      }
    } else {
      showToast(noClipToast)
    }
  }

  fun toggleAudioBar(mode: AudioBarMode) {
    _uiState.update {
      val next = if (it.activeAudioBar == mode) null else mode
      it.copy(
        activeAudioBar = next,
        isDrawerOpen = false,
        isEditingAnchor = false,
      )
    }
  }

  fun closeAudioBar() {
    _uiState.update { it.copy(activeAudioBar = null) }
  }

  fun closeDrawer() {
    _uiState.update { it.copy(isDrawerOpen = false, isEditingAnchor = false) }
  }

  fun toggleFullscreenPreview(enabled: Boolean) {
    _uiState.update { it.copy(isFullscreenPreview = enabled) }
  }

  fun setEditingAnchor(enabled: Boolean) {
    _uiState.update { it.copy(isEditingAnchor = enabled) }
  }

  fun toggleSafeArea() {
    _uiState.update { it.copy(showSafeArea = !it.showSafeArea) }
  }

  fun toggleSnap() {
    _uiState.update { it.copy(snapEnabled = !it.snapEnabled) }
  }

  fun adjustTimelineZoom(factor: Float) {
    _uiState.update {
      it.copy(timelinePxPerSec = (it.timelinePxPerSec * factor).coerceIn(18f, 140f))
    }
  }

  fun selectClip(clipId: String?) {
    _uiState.update {
      it.copy(
        selectedClipId = clipId,
        isDrawerOpen = if (clipId == null) false else it.isDrawerOpen,
        activeAudioBar = if (clipId != it.selectedClipId) null else it.activeAudioBar,
        isEditingAnchor = if (clipId == null) false else it.isEditingAnchor,
      )
    }
  }

  fun seekTo(timeUs: Long) {
    val total = _uiState.value.project.totalDurationUs
    val clamped = timeUs.coerceIn(0L, total)
    _uiState.update { it.copy(playheadUs = clamped) }
    renderCurrentFrame()
  }

  fun stepFrame(direction: Int) {
    pausePlayback()
    val fps = _uiState.value.project.frameRate.coerceIn(1, 120)
    val stepUs = 1_000_000L / fps
    seekTo(_uiState.value.playheadUs + direction * stepUs)
  }

  fun togglePlayback() {
    if (_uiState.value.isPlaying) {
      pausePlayback()
    } else {
      startPlayback()
    }
  }

  private fun startPlayback() {
    playbackJob?.cancel()
    renderJob?.cancel()
    val state = _uiState.value
    if (state.playheadUs >= state.project.totalDurationUs - 50_000L) {
      _uiState.update { it.copy(playheadUs = 0L) }
    }
    _uiState.update {
      it.copy(
        isPlaying = true,
        isDrawerOpen = false,
        activeAudioBar = null,
        isEditingAnchor = false,
      )
    }

    playbackJob =
      viewModelScope.launch {
        val fps = _uiState.value.project.frameRate.coerceIn(15, 60)
        val frameMs = (1000L / fps).coerceAtLeast(16L)
        var lastWallMs = System.currentTimeMillis()
        while (isActive && _uiState.value.isPlaying) {
          val tickStartMs = System.currentTimeMillis()
          val cur = _uiState.value
          val evaluated = TimelineEvaluator.evaluate(cur.project, cur.playheadUs)
          audioPlayer.syncAndPlay(evaluated.audioLayers)

          // Render sequentially at 420p playback proxy without self-cancelling mid-decode
          val bmp =
            withContext(Dispatchers.Default) {
              renderBitmap(evaluated, cur.project, shortSide = 420, isPlayback = true)
            }
          _previewBitmap.value = bmp

          val renderCostMs = System.currentTimeMillis() - tickStartMs
          val remainingDelay = (frameMs - renderCostMs).coerceAtLeast(1L)
          delay(remainingDelay)

          val nowMs = System.currentTimeMillis()
          val elapsedUs = (nowMs - lastWallMs).coerceIn(1L, 100L) * 1000L
          lastWallMs = nowMs

          val latest = _uiState.value
          if (!latest.isPlaying) break
          val nextUs = latest.playheadUs + elapsedUs
          if (nextUs >= latest.project.totalDurationUs) {
            _uiState.update { it.copy(playheadUs = 0L, isPlaying = false) }
            audioPlayer.pauseAll()
            renderCurrentFrame()
            break
          } else {
            _uiState.update { it.copy(playheadUs = nextUs) }
          }
        }
      }
  }

  fun pausePlayback() {
    playbackJob?.cancel()
    audioPlayer.pauseAll()
    _uiState.update { it.copy(isPlaying = false) }
    renderCurrentFrame()
  }

  fun undo() {
    pausePlayback()
    val prev = commandHistory.undo(_uiState.value.project) ?: return
    applyProjectState(prev, recordHistory = false)
  }

  fun redo() {
    pausePlayback()
    val next = commandHistory.redo(_uiState.value.project) ?: return
    applyProjectState(next, recordHistory = false)
  }

  private fun applyProjectState(
    newProject: Project,
    recordHistory: Boolean = true,
    newSelectedClipId: String? = _uiState.value.selectedClipId,
  ) {
    if (recordHistory) {
      commandHistory.record(_uiState.value.project)
    }
    val validClipId =
      if (newSelectedClipId != null && newProject.tracks.flatMap { it.clips }.any { it.id == newSelectedClipId }) {
        newSelectedClipId
      } else {
        null
      }
    _uiState.update {
      it.copy(
        project = newProject,
        selectedClipId = validClipId,
        canUndo = commandHistory.canUndo,
        canRedo = commandHistory.canRedo,
        isSaving = true,
      )
    }
    renderCurrentFrame()
    scheduleAutosave(newProject)
    refreshClipFilmstrips(newProject)
  }

  private fun scheduleAutosave(project: Project) {
    autosaveJob?.cancel()
    autosaveJob =
      viewModelScope.launch {
        delay(350)
        repository.saveProject(project)
        val updatedList = repository.listProjects()
        _uiState.update { it.copy(isSaving = false, allProjects = updatedList) }
      }
  }

  fun importMediaUri(uri: Uri, forcedKind: AssetKind?, successToast: String, errorToast: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isImportingMedia = true) }
      val project = _uiState.value.project
      val result = mediaImporter.importMedia(uri, repository.projectMediaDir(project.id), forcedKind)
      result.fold(
        onSuccess = { asset ->
          val trackType =
            when (asset.kind) {
              AssetKind.AUDIO -> TrackType.AUDIO
              AssetKind.TEXT -> TrackType.TEXT
              else -> TrackType.VIDEO
            }
          val (updated, clip) =
            TimelineMutator.addAssetClip(project, asset, trackType, _uiState.value.playheadUs)
          applyProjectState(updated, recordHistory = true, newSelectedClipId = clip.id)
          _uiState.update { it.copy(isImportingMedia = false, isDrawerOpen = false) }
          showToast(successToast)
        },
        onFailure = {
          _uiState.update { it.copy(isImportingMedia = false) }
          showToast(errorToast)
        },
      )
    }
  }

  fun importCubeLutUri(uri: Uri, successToast: String, errorToast: String) {
    val clipId = _uiState.value.selectedClipId ?: return
    viewModelScope.launch {
      val result = CubeLutParser.importCubeLut(getApplication(), uri)
      result.fold(
        onSuccess = { lutSpec ->
          val updated =
            TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
              clip.copy(
                colorAdjust =
                  clip.colorAdjust.copy(
                    lutPreset = LutPreset.CUSTOM_CUBE,
                    customLut = lutSpec,
                  )
              )
            }
          applyProjectState(updated)
          showToast("$successToast (${lutSpec.name})")
        },
        onFailure = {
          showToast(errorToast)
        },
      )
    }
  }

  fun updateCanvasRatio(preset: AspectRatioPreset) {
    val updated = TimelineMutator.updateCanvasPreset(_uiState.value.project, preset)
    applyProjectState(updated)
  }

  fun addColorSolidLayer(label: String, color1: Long, color2: Long, isShape: Boolean) {
    val asset =
      MediaAsset(
        id = UUID.randomUUID().toString(),
        kind = if (isShape) AssetKind.SHAPE else AssetKind.SOLID,
        displayName = label,
        durationUs = 4_000_000L,
        primaryColorLong = color1,
        secondaryColorLong = color2,
      )
    val (updated, clip) =
      TimelineMutator.addAssetClip(_uiState.value.project, asset, TrackType.VIDEO, _uiState.value.playheadUs, label)
    applyProjectState(updated, recordHistory = true, newSelectedClipId = clip.id)
  }

  fun addTextLayer(text: String) {
    val asset =
      MediaAsset(
        id = UUID.randomUUID().toString(),
        kind = AssetKind.TEXT,
        displayName = text,
        durationUs = 4_000_000L,
      )
    val (updated, clip) =
      TimelineMutator.addAssetClip(
        project = _uiState.value.project,
        asset = asset,
        trackType = TrackType.TEXT,
        playheadUs = _uiState.value.playheadUs,
        clipLabel = text,
        customText = TextSpec(text = text),
      )
    applyProjectState(updated, recordHistory = true, newSelectedClipId = clip.id)
  }

  fun addTrack(type: TrackType, name: String, toastText: String) {
    val updated = TimelineMutator.addTrack(_uiState.value.project, type, name)
    applyProjectState(updated)
    showToast(toastText)
  }

  fun toggleTrackMute(trackId: String) {
    applyProjectState(TimelineMutator.toggleTrackMute(_uiState.value.project, trackId))
  }

  fun toggleTrackHidden(trackId: String) {
    applyProjectState(TimelineMutator.toggleTrackHidden(_uiState.value.project, trackId))
  }

  fun toggleTrackLock(trackId: String) {
    applyProjectState(TimelineMutator.toggleTrackLock(_uiState.value.project, trackId))
  }

  fun moveSelectedClip(clipId: String, newStartUs: Long, previewOnly: Boolean) {
    val state = _uiState.value
    val updated =
      TimelineMutator.moveClipWithSnap(
        project = state.project,
        clipId = clipId,
        rawStartUs = newStartUs,
        playheadUs = state.playheadUs,
        snapEnabled = state.snapEnabled,
      )
    if (previewOnly) {
      _uiState.update { it.copy(project = updated) }
      renderCurrentFrame()
    } else {
      applyProjectState(updated, recordHistory = true)
    }
  }

  fun snapshotBeforeGesture() {
    commandHistory.record(_uiState.value.project)
    _uiState.update { it.copy(canUndo = commandHistory.canUndo, canRedo = commandHistory.canRedo) }
  }

  fun commitGestureProject() {
    val proj = _uiState.value.project
    _uiState.update { it.copy(isSaving = true) }
    renderCurrentFrame()
    scheduleAutosave(proj)
  }

  fun trimClipStart(clipId: String, deltaUs: Long, previewOnly: Boolean) {
    val updated = TimelineMutator.trimClipStart(_uiState.value.project, clipId, deltaUs)
    if (previewOnly) {
      _uiState.update { it.copy(project = updated) }
    } else {
      applyProjectState(updated, recordHistory = true)
    }
  }

  fun trimClipEnd(clipId: String, deltaUs: Long, previewOnly: Boolean) {
    val updated = TimelineMutator.trimClipEnd(_uiState.value.project, clipId, deltaUs)
    if (previewOnly) {
      _uiState.update { it.copy(project = updated) }
    } else {
      applyProjectState(updated, recordHistory = true)
    }
  }

  fun splitSelectedClip(toastText: String) {
    val clipId = _uiState.value.selectedClipId ?: return
    val (updated, rightClip) =
      TimelineMutator.splitClipAtPlayhead(_uiState.value.project, clipId, _uiState.value.playheadUs)
    if (rightClip != null) {
      applyProjectState(updated, recordHistory = true, newSelectedClipId = rightClip.id)
      showToast(toastText)
    }
  }

  fun duplicateSelectedClip(toastText: String) {
    val clipId = _uiState.value.selectedClipId ?: return
    val (updated, copyClip) = TimelineMutator.duplicateClip(_uiState.value.project, clipId)
    if (copyClip != null) {
      applyProjectState(updated, recordHistory = true, newSelectedClipId = copyClip.id)
      showToast(toastText)
    }
  }

  fun deleteSelectedClip(toastText: String) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated = TimelineMutator.deleteClip(_uiState.value.project, clipId)
    applyProjectState(updated, recordHistory = true, newSelectedClipId = null)
    _uiState.update { it.copy(isDrawerOpen = false, isEditingAnchor = false) }
    showToast(toastText)
  }

  fun updateSelectedTransform(
    posX: Float? = null,
    posY: Float? = null,
    scale: Float? = null,
    rotationDeg: Float? = null,
    opacity: Float? = null,
    easing: EasingType = EasingType.EASE_IN_OUT,
    bezier: BezierCurveSpec = BezierCurveSpec(),
  ) {
    val state = _uiState.value
    val clip = state.selectedClip ?: return
    val current = TimelineEvaluator.interpolateTransform(clip, (state.playheadUs - clip.timelineStartUs).coerceAtLeast(0L))
    val updated =
      TimelineMutator.updateOrInsertKeyframeValue(
        project = state.project,
        clipId = clip.id,
        playheadUs = state.playheadUs,
        easing = easing,
        bezier = bezier,
        posX = posX ?: current.posX,
        posY = posY ?: current.posY,
        scale = scale ?: current.scale,
        rotationDeg = rotationDeg ?: current.rotationDeg,
        opacity = opacity ?: current.opacity,
      )
    applyProjectState(updated)
  }

  fun updateSelectedAnchor(anchorX: Float, anchorY: Float, previewOnly: Boolean = false) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated = TimelineMutator.updateAnchorPoint(_uiState.value.project, clipId, anchorX, anchorY)
    if (previewOnly) {
      _uiState.update { it.copy(project = updated) }
      renderCurrentFrame()
    } else {
      applyProjectState(updated)
    }
  }

  fun updateSelectedParent(parentClipId: String?) {
    val clipId = _uiState.value.selectedClipId ?: return
    applyProjectState(TimelineMutator.updateParentClip(_uiState.value.project, clipId, parentClipId))
  }

  fun updateSelectedBlendMode(mode: BlendModeType) {
    val clipId = _uiState.value.selectedClipId ?: return
    applyProjectState(TimelineMutator.updateBlendMode(_uiState.value.project, clipId, mode))
  }

  fun addKeyframeAtPlayhead(easing: EasingType, bezier: BezierCurveSpec, toastText: String) {
    val state = _uiState.value
    val clipId = state.selectedClipId ?: return
    val updated = TimelineMutator.addOrUpdateKeyframe(state.project, clipId, state.playheadUs, easing, bezier)
    applyProjectState(updated)
    showToast(toastText)
  }

  fun removeKeyframeAtPlayhead(toastText: String) {
    val state = _uiState.value
    val clipId = state.selectedClipId ?: return
    val updated = TimelineMutator.removeKeyframeNearPlayhead(state.project, clipId, state.playheadUs)
    applyProjectState(updated)
    showToast(toastText)
  }

  fun updateSelectedColor(transform: (ColorAdjustSpec) -> ColorAdjustSpec) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(colorAdjust = transform(clip.colorAdjust))
      }
    applyProjectState(updated)
  }

  fun updateSelectedEffect(transform: (EffectSpec) -> EffectSpec) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(effectSpec = transform(clip.effectSpec))
      }
    applyProjectState(updated)
  }

  fun updateSelectedMask(shape: MaskShape? = null, feather: Float? = null, scale: Float? = null) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(
          maskSpec =
            clip.maskSpec.copy(
              shape = shape ?: clip.maskSpec.shape,
              feather = feather ?: clip.maskSpec.feather,
              scale = scale ?: clip.maskSpec.scale,
            )
        )
      }
    applyProjectState(updated)
  }

  fun updateSelectedTransition(
    type: TransitionType? = null,
    durationUs: Long? = null,
    easing: EasingType? = null,
  ) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(
          transitionIn =
            clip.transitionIn.copy(
              type = type ?: clip.transitionIn.type,
              durationUs = durationUs ?: clip.transitionIn.durationUs,
              easing = easing ?: clip.transitionIn.easing,
            )
        )
      }
    applyProjectState(updated)
  }

  fun applyTransitionToAllCuts(toastText: String) {
    val state = _uiState.value
    val selected = state.selectedClip ?: return
    val targetTrack = state.project.tracks.firstOrNull { t -> t.clips.any { it.id == selected.id } } ?: return
    val transSpec = selected.transitionIn
    val updatedTracks =
      state.project.tracks.map { track ->
        if (track.id != targetTrack.id) {
          track
        } else {
          val sorted = track.clips.sortedBy { it.timelineStartUs }
          val updatedClips =
            sorted.mapIndexed { index, clip ->
              if (index > 0 || clip.id == selected.id) {
                clip.copy(transitionIn = transSpec)
              } else {
                clip
              }
            }
          track.copy(clips = updatedClips)
        }
      }
    applyProjectState(state.project.copy(tracks = updatedTracks))
    showToast(toastText)
  }

  fun openTransitionAtJunction(clipId: String, junctionTimeUs: Long) {
    pausePlayback()
    val state = _uiState.value
    val targetClip = state.project.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
    val previewTimeUs =
      if (targetClip != null) {
        val transDur = targetClip.transitionIn.durationUs.coerceIn(100_000L, targetClip.timelineDurationUs)
        (targetClip.timelineStartUs + (transDur * 0.45f).toLong()).coerceIn(
          targetClip.timelineStartUs,
          (targetClip.timelineEndUs - 20_000L).coerceAtLeast(targetClip.timelineStartUs),
        )
      } else {
        junctionTimeUs
      }
    _uiState.update {
      it.copy(
        selectedClipId = clipId,
        activeTool = ToolCategory.TRANSITIONS,
        isDrawerOpen = true,
        isEditingAnchor = false,
      )
    }
    seekTo(previewTimeUs)
  }

  fun updateSelectedSpeed(speed: Float) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(speed = speed.coerceIn(0.25f, 3f))
      }
    applyProjectState(updated)
  }

  fun updateSelectedAudio(
    volume: Float? = null,
    fadeInUs: Long? = null,
    fadeOutUs: Long? = null,
    muted: Boolean? = null,
    autoDucking: Boolean? = null,
  ) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        clip.copy(
          audioSpec =
            clip.audioSpec.copy(
              volume = volume ?: clip.audioSpec.volume,
              fadeInUs = fadeInUs ?: clip.audioSpec.fadeInUs,
              fadeOutUs = fadeOutUs ?: clip.audioSpec.fadeOutUs,
              muted = muted ?: clip.audioSpec.muted,
              autoDucking = autoDucking ?: clip.audioSpec.autoDucking,
            )
        )
      }
    applyProjectState(updated)
  }

  fun updateSelectedText(transform: (TextSpec) -> TextSpec) {
    val clipId = _uiState.value.selectedClipId ?: return
    val updated =
      TimelineMutator.updateClip(_uiState.value.project, clipId) { clip ->
        val current = clip.textSpec ?: return@updateClip clip
        val next = transform(current)
        clip.copy(textSpec = next, label = next.text.take(24).ifBlank { clip.label })
      }
    applyProjectState(updated)
  }

  // Project Manager Actions
  fun openProjectBrowser() {
    pausePlayback()
    viewModelScope.launch {
      val list = repository.listProjects()
      _uiState.update { it.copy(isProjectBrowserOpen = true, allProjects = list) }
    }
  }

  fun closeProjectBrowser() {
    _uiState.update { it.copy(isProjectBrowserOpen = false) }
  }

  fun createProject(name: String, preset: AspectRatioPreset, fps: Int, openInStudio: Boolean = true) {
    viewModelScope.launch {
      val created = repository.createNewProject(name, preset, fps)
      val list = repository.listProjects()
      commandHistory.clear()
      _uiState.update {
        it.copy(
          project = created,
          allProjects = list,
          isInStudio = openInStudio,
          isProjectBrowserOpen = false,
          isDrawerOpen = false,
          selectedClipId = null,
          playheadUs = 0L,
          canUndo = false,
          canRedo = false,
        )
      }
      renderCurrentFrame()
      refreshThumbnails(list, forceIds = setOf(created.id))
      refreshClipFilmstrips(created)
    }
  }

  fun importVideoIntoNewStudioProject(
    uri: Uri,
    projectTitlePrefix: String,
    successToast: String,
    errorToast: String,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isImportingMedia = true) }
      val projectId = UUID.randomUUID().toString()
      val result = mediaImporter.importMedia(uri, repository.projectMediaDir(projectId), AssetKind.VIDEO)
      result.fold(
        onSuccess = { asset ->
          val preset = _uiState.value.defaultAspectRatio
          val fps = _uiState.value.defaultFps
          val clipName = asset.displayName.substringBeforeLast('.').ifBlank { projectTitlePrefix }
          val clip =
            Clip(
              assetId = asset.id,
              label = clipName,
              sourceInUs = 0L,
              sourceOutUs = asset.durationUs.coerceAtLeast(1_000_000L),
              timelineStartUs = 0L,
            )
          val newProject =
            Project(
              id = projectId,
              name = clipName.take(28),
              frameRate = fps,
              canvasWidth = preset.width,
              canvasHeight = preset.height,
              assets = mapOf(asset.id to asset),
              tracks =
                listOf(
                  com.example.domain.model.Track(
                    type = TrackType.VIDEO,
                    name = "Video 1",
                    order = 0,
                    clips = listOf(clip),
                  ),
                  com.example.domain.model.Track(type = TrackType.TEXT, name = "Text", order = 1),
                  com.example.domain.model.Track(type = TrackType.AUDIO, name = "Audio", order = 2),
                  com.example.domain.model.Track(type = TrackType.FX, name = "FX", order = 3),
                ),
            )
          repository.saveProject(newProject)
          val list = repository.listProjects()
          commandHistory.clear()
          _uiState.update {
            it.copy(
              project = newProject,
              allProjects = list,
              isInStudio = true,
              isImportingMedia = false,
              isDrawerOpen = false,
              isProjectBrowserOpen = false,
              selectedClipId = clip.id,
              playheadUs = 0L,
              canUndo = false,
              canRedo = false,
            )
          }
          renderCurrentFrame()
          refreshThumbnails(list, forceIds = setOf(newProject.id))
          refreshClipFilmstrips(newProject)
          showToast(successToast)
        },
        onFailure = {
          repository.deleteProject(projectId)
          _uiState.update { it.copy(isImportingMedia = false) }
          showToast(errorToast)
        },
      )
    }
  }

  fun openExistingProject(project: Project, openInStudio: Boolean = true) {
    commandHistory.clear()
    _uiState.update {
      it.copy(
        project = project,
        isInStudio = openInStudio,
        isProjectBrowserOpen = false,
        isDrawerOpen = false,
        selectedClipId = null,
        playheadUs = 0L,
        canUndo = false,
        canRedo = false,
      )
    }
    renderCurrentFrame()
    refreshClipFilmstrips(project)
  }

  fun renameExistingProject(projectId: String, newName: String) {
    viewModelScope.launch {
      val renamed = repository.renameProject(projectId, newName) ?: return@launch
      val list = repository.listProjects()
      _uiState.update { state ->
        state.copy(
          allProjects = list,
          project = if (state.project.id == projectId) renamed else state.project,
        )
      }
    }
  }

  fun duplicateExistingProject(project: Project) {
    viewModelScope.launch {
      val copy = repository.duplicateProject(project)
      val list = repository.listProjects()
      _uiState.update { it.copy(allProjects = list) }
      refreshThumbnails(list, forceIds = setOf(copy.id))
    }
  }

  fun deleteExistingProject(projectId: String) {
    viewModelScope.launch {
      repository.deleteProject(projectId)
      _projectThumbnails.update { it - projectId }
      val list = repository.listProjects()
      if (_uiState.value.project.id == projectId) {
        val fallback = list.firstOrNull() ?: repository.loadOrCreateDefault()
        val refreshedList = repository.listProjects()
        commandHistory.clear()
        _uiState.update {
          it.copy(
            project = fallback,
            allProjects = refreshedList,
            selectedClipId = null,
            playheadUs = 0L,
            canUndo = false,
            canRedo = false,
          )
        }
        renderCurrentFrame()
        refreshThumbnails(refreshedList, forceIds = emptySet())
      } else {
        _uiState.update { it.copy(allProjects = list) }
      }
    }
  }

  // Export Actions
  fun updateExportSettings(transform: (ExportSettings) -> ExportSettings) {
    _uiState.update { it.copy(exportSettings = transform(it.exportSettings)) }
  }

  fun startExport() {
    val state = _uiState.value
    if (state.exportState is ExportUiState.Exporting) return
    pausePlayback()
    exportCancelFlag.set(false)
    _uiState.update { it.copy(exportState = ExportUiState.Exporting(0f)) }

    exportJob =
      viewModelScope.launch {
        val result =
          exportEngine.exportProject(
            project = state.project,
            settings = state.exportSettings,
            exportsDir = repository.exportsDir(),
            cancelled = exportCancelFlag,
            onProgress = { progress ->
              _uiState.update { it.copy(exportState = ExportUiState.Exporting(progress)) }
            },
          )
        _uiState.update {
          it.copy(
            exportState =
              when (result) {
                is ExportResult.Success -> ExportUiState.Completed(result)
                is ExportResult.Cancelled -> ExportUiState.Cancelled
                is ExportResult.Failure -> ExportUiState.Failed(result.message)
              }
          )
        }
      }
  }

  fun cancelExport() {
    exportCancelFlag.set(true)
    exportJob?.cancel()
    _uiState.update { it.copy(exportState = ExportUiState.Cancelled) }
  }

  fun resetExportState() {
    _uiState.update { it.copy(exportState = ExportUiState.Idle) }
  }

  private fun renderCurrentFrame() {
    val cur = _uiState.value
    val evaluated = TimelineEvaluator.evaluate(cur.project, cur.playheadUs)
    renderEvaluatedFrame480p(evaluated, cur.project)
  }

  // Renders crisp 600p HD proxy when paused/editing and fast 420p during playback
  private fun renderEvaluatedFrame480p(
    evaluated: com.example.domain.engine.EvaluatedFrame,
    project: Project,
  ) {
    renderJob?.cancel()
    renderJob =
      viewModelScope.launch(Dispatchers.Default) {
        val bmp = renderBitmap(evaluated, project, shortSide = 600, isPlayback = false)
        withContext(Dispatchers.Main) {
          _previewBitmap.value = bmp
        }
      }
  }

  private fun renderBitmap(
    evaluated: com.example.domain.engine.EvaluatedFrame,
    project: Project,
    shortSide: Int,
    isPlayback: Boolean,
  ): Bitmap {
    val ratio = project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)
    val (w, h) =
      if (ratio <= 1f) {
        shortSide to (shortSide / ratio).toInt().coerceAtLeast(180)
      } else {
        (shortSide * ratio).toInt().coerceAtLeast(180) to shortSide
      }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    frameRenderer.render(canvas, w, h, evaluated, isExport = false, isPlayback = isPlayback)
    return bmp
  }

  private fun refreshThumbnails(projects: List<Project>, forceIds: Set<String>) {
    viewModelScope.launch(Dispatchers.Default) {
      projects.forEach { proj ->
        val force = proj.id in forceIds
        val existing = _projectThumbnails.value[proj.id]
        if (!force && existing != null && !existing.isRecycled) return@forEach

        val thumbFile = repository.thumbnailFile(proj.id)
        if (!force && thumbFile.exists() && thumbFile.lastModified() >= proj.updatedAtMs) {
          val decoded = runCatching { BitmapFactory.decodeFile(thumbFile.absolutePath) }.getOrNull()
          if (decoded != null) {
            _projectThumbnails.update { it + (proj.id to decoded) }
            return@forEach
          }
        }

        val rendered = renderProjectThumbnailBitmap(proj)
        if (rendered != null) {
          runCatching {
            thumbFile.outputStream().use { out ->
              rendered.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
          }
          _projectThumbnails.update { it + (proj.id to rendered) }
        }
      }
    }
  }

  private fun renderProjectThumbnailBitmap(project: Project): Bitmap? =
    runCatching {
      val visualClip =
        project.tracks
          .filter { it.type == TrackType.VIDEO && !it.hidden }
          .flatMap { it.clips }
          .firstOrNull { clip ->
            val kind = project.assets[clip.assetId]?.kind
            kind == AssetKind.VIDEO || kind == AssetKind.IMAGE
          }
      val thumbTimeUs =
        if (visualClip != null) {
          visualClip.timelineStartUs + minOf(400_000L, visualClip.timelineDurationUs / 2)
        } else {
          minOf(1_200_000L, project.totalDurationUs / 2)
        }

      val aspect = (project.canvasWidth.toFloat() / project.canvasHeight.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
      val maxSide = 200
      val (w, h) =
        if (aspect >= 1f) {
          maxSide to (maxSide / aspect).toInt().coerceAtLeast(64)
        } else {
          (maxSide * aspect).toInt().coerceAtLeast(64) to maxSide
        }

      val evaluated = TimelineEvaluator.evaluate(project, thumbTimeUs)
      val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      frameRenderer.render(canvas, w, h, evaluated, isExport = false)
      bmp
    }.getOrNull()

  private fun refreshClipFilmstrips(project: Project) {
    filmstripJob?.cancel()
    filmstripJob =
      viewModelScope.launch(Dispatchers.IO) {
        delay(120)
        val visualClips =
          project.tracks
            .filter { it.type == TrackType.VIDEO }
            .flatMap { it.clips }

        val activeClipIds = visualClips.map { it.id }.toSet()
        filmstripCacheKeys.keys.retainAll(activeClipIds)
        _clipFilmstrips.update { current -> current.filterKeys { it in activeClipIds } }

        for (clip in visualClips) {
          while (_uiState.value.isPlaying) {
            delay(120)
          }
          val asset = project.assets[clip.assetId] ?: continue
          val path = asset.localPath ?: continue
          if (asset.kind != AssetKind.VIDEO && asset.kind != AssetKind.IMAGE) continue

          val key = "${asset.id}:${clip.sourceInUs}:${clip.sourceOutUs}:${path}"
          if (filmstripCacheKeys[clip.id] == key && _clipFilmstrips.value.containsKey(clip.id)) {
            continue
          }

          val frames: List<Bitmap> =
            when (asset.kind) {
              AssetKind.IMAGE -> {
                val bmp = frameCache.getImageBitmap(path, maxDimension = 120)
                if (bmp != null) listOf(bmp) else emptyList()
              }
              AssetKind.VIDEO -> {
                val sampleCount = ((clip.timelineDurationUs / 1_000_000f).coerceIn(1f, 6f).toInt() + 2).coerceIn(3, 8)
                val span = (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(100_000L)
                (0 until sampleCount).mapNotNull { idx ->
                  val tUs = clip.sourceInUs + (span * idx) / sampleCount.coerceAtLeast(1)
                  frameCache.getVideoFrame(
                    path = path,
                    timeUs = tUs,
                    maxDimension = 96,
                    exact = false,
                    cacheResult = true,
                    isFilmstrip = true,
                  )
                }
              }
              else -> emptyList()
            }

          if (frames.isNotEmpty()) {
            filmstripCacheKeys[clip.id] = key
            _clipFilmstrips.update { it + (clip.id to frames) }
          }
        }
      }
  }

  override fun onCleared() {
    super.onCleared()
    playbackJob?.cancel()
    filmstripJob?.cancel()
    audioPlayer.releaseAll()
    frameCache.releaseAll()
  }
}
