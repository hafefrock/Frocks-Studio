package com.example.ui.home

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.Project
import com.example.domain.model.formatSecondsShort
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStudioStrings
import com.example.i18n.stringsForLanguage
import com.example.ui.editor.EditorUiState
import com.example.ui.editor.EditorViewModel
import com.example.ui.editor.HomeTab
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StudioBorderLine
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanBorder
import com.example.ui.theme.StudioCyanDeep
import com.example.ui.theme.StudioErrorRed
import com.example.ui.theme.StudioObsidianBg
import com.example.ui.theme.StudioPanelDark
import com.example.ui.theme.StudioPanelElevated
import com.example.ui.theme.StudioPanelSurface
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet

@Composable
fun HomeHubScreen(viewModel: EditorViewModel) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val thumbnails by viewModel.projectThumbnails.collectAsStateWithLifecycle()
  val strings = LocalStudioStrings.current

  var showNewProjectDialog by remember { mutableStateOf(false) }
  var projectToRename by remember { mutableStateOf<Project?>(null) }

  val videoImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let {
        viewModel.importVideoIntoNewStudioProject(
          uri = it,
          projectTitlePrefix = strings.quickNewProject,
          successToast = strings.mediaImportedToast,
          errorToast = strings.mediaImportErrorToast,
        )
      }
    }

  Scaffold(
    containerColor = StudioObsidianBg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      Column(modifier = Modifier.fillMaxWidth().background(StudioPanelDark)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(StudioBorderLine))
        NavigationBar(
          containerColor = StudioPanelDark,
          tonalElevation = 0.dp,
        ) {
          NavigationBarItem(
            selected = state.homeTab == HomeTab.STUDIO,
            onClick = { viewModel.selectHomeTab(HomeTab.STUDIO) },
            icon = {
              Icon(
                imageVector = Icons.Default.MovieCreation,
                contentDescription = strings.tabStudio,
              )
            },
            label = {
              Text(
                text = strings.tabStudio,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
              )
            },
            colors = homeNavColors(),
            modifier = Modifier.testTag("tab_studio"),
          )
          NavigationBarItem(
            selected = state.homeTab == HomeTab.HISTORY,
            onClick = { viewModel.selectHomeTab(HomeTab.HISTORY) },
            icon = {
              Icon(
                imageVector = Icons.Default.History,
                contentDescription = strings.tabHistory,
              )
            },
            label = {
              Text(
                text = strings.tabHistory,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
              )
            },
            colors = homeNavColors(),
            modifier = Modifier.testTag("tab_history"),
          )
          NavigationBarItem(
            selected = state.homeTab == HomeTab.SETTINGS,
            onClick = { viewModel.selectHomeTab(HomeTab.SETTINGS) },
            icon = {
              Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = strings.tabSettings,
              )
            },
            label = {
              Text(
                text = strings.tabSettings,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
              )
            },
            colors = homeNavColors(),
            modifier = Modifier.testTag("tab_settings"),
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(StudioObsidianBg)
          .statusBarsPadding()
          .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when (state.homeTab) {
        HomeTab.STUDIO ->
          StudioLaunchTab(
            state = state,
            thumbnail = thumbnails[state.project.id],
            onOpenStudio = { viewModel.enterStudio() },
            onOpenNewProject = { showNewProjectDialog = true },
            onImportVideo = {
              videoImportLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
              )
            },
          )
        HomeTab.HISTORY ->
          HistoryTab(
            projects = state.allProjects,
            thumbnails = thumbnails,
            activeProjectId = state.project.id,
            onNewProject = { showNewProjectDialog = true },
            onOpenProject = { viewModel.openExistingProject(it, openInStudio = true) },
            onRenameProject = { projectToRename = it },
            onDuplicateProject = { viewModel.duplicateExistingProject(it) },
            onDeleteProject = { viewModel.deleteExistingProject(it.id) },
          )
        HomeTab.SETTINGS ->
          SettingsTab(
            state = state,
            onSelectLanguage = { lang ->
              viewModel.setLanguage(lang, stringsForLanguage(lang).switchLanguageToast)
            },
            onSelectDefaultRatio = { viewModel.setDefaultAspectRatio(it) },
            onSelectDefaultFps = { viewModel.setDefaultFps(it) },
            onToggleSafeArea = { viewModel.setDefaultShowSafeArea(it) },
          )
      }

      AnimatedVisibility(
        visible = state.toastMessage != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp, start = 24.dp, end = 24.dp),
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
    }
  }

  if (showNewProjectDialog) {
    CreateProjectDialog(
      defaultPreset = state.defaultAspectRatio,
      defaultFps = state.defaultFps,
      onDismiss = { showNewProjectDialog = false },
      onConfirm = { name, preset, fps ->
        viewModel.createProject(name, preset, fps, openInStudio = true)
        showNewProjectDialog = false
      },
    )
  }

  projectToRename?.let { target ->
    RenameProjectDialog(
      initialName = target.name,
      onDismiss = { projectToRename = null },
      onConfirm = { newName ->
        viewModel.renameExistingProject(target.id, newName)
        projectToRename = null
      },
    )
  }
}

@Composable
private fun homeNavColors() =
  NavigationBarItemDefaults.colors(
    selectedIconColor = StudioCyan,
    selectedTextColor = StudioCyan,
    indicatorColor = StudioCyanDeep,
    unselectedIconColor = StudioTextMuted,
    unselectedTextColor = StudioTextMuted,
  )

@Composable
private fun StudioLaunchTab(
  state: EditorUiState,
  thumbnail: Bitmap?,
  onOpenStudio: () -> Unit,
  onOpenNewProject: () -> Unit,
  onImportVideo: () -> Unit,
) {
  val strings = LocalStudioStrings.current
  val currentProject = state.project
  val clipCount = currentProject.tracks.sumOf { it.clips.size }

  Column(
    modifier =
      Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Hero Professional Studio Card with FROCKS STUDIO display branding + "Buka Studio" CTA
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(18.dp))
          .background(
            Brush.linearGradient(
              listOf(
                StudioPanelElevated,
                Color(0xFF132231),
                Color(0xFF1D1833),
              )
            )
          )
          .border(
            width = 1.dp,
            brush = Brush.linearGradient(listOf(StudioCyanBorder, StudioViolet.copy(alpha = 0.55f))),
            shape = RoundedCornerShape(18.dp),
          )
          .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(68.dp)
              .clip(RoundedCornerShape(18.dp))
              .background(Color(0xFF0B0C10))
              .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(StudioCyan, StudioViolet)),
                shape = RoundedCornerShape(18.dp),
              )
              .testTag("home_fs_logo"),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_frocks_fs_logo_1796637683593),
            contentDescription = strings.appBrand,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Text(
          text = strings.appBrand,
          style =
            TextStyle(
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 24.sp,
              lineHeight = 28.sp,
              letterSpacing = 1.6.sp,
              brush =
                Brush.linearGradient(
                  listOf(StudioCyan, Color(0xFFD5F4FF), StudioViolet)
                ),
            ),
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("frocks_hero_title"),
        )

        Text(
          text = strings.tagline,
          style = MaterialTheme.typography.bodySmall,
          color = StudioTextSecondary,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Prominent "Buka Studio" / "Open Studio" button
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(46.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Brush.horizontalGradient(listOf(StudioCyan, StudioViolet)))
              .clickable(onClick = onOpenStudio)
              .padding(horizontal = 16.dp)
              .testTag("open_studio_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = strings.openStudioCta,
              tint = StudioObsidianBg,
              modifier = Modifier.size(19.dp),
            )
            Text(
              text = strings.openStudioCta,
              style = MaterialTheme.typography.titleMedium,
              color = StudioObsidianBg,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 14.sp,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = strings.openStudioCta,
            tint = StudioObsidianBg,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    // Quick Action Tiles: Proyek Baru & Impor Video
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      QuickActionCard(
        icon = Icons.Default.AddCircleOutline,
        title = strings.quickNewProject,
        subtitle = "${state.defaultAspectRatio.label} • ${state.defaultFps} FPS",
        accentColor = StudioCyan,
        onClick = onOpenNewProject,
        modifier = Modifier.weight(1f).testTag("home_new_project_button"),
      )
      QuickActionCard(
        icon = Icons.Default.VideoLibrary,
        title = strings.quickImportVideo,
        subtitle = "MP4 • MOV",
        accentColor = StudioViolet,
        isLoading = state.isImportingMedia,
        onClick = onImportVideo,
        modifier = Modifier.weight(1f).testTag("home_import_video_button"),
      )
    }

    // Continue Recent Project Card
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = strings.continueLastProject,
        style = MaterialTheme.typography.labelMedium,
        color = StudioTextMuted,
      )
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioPanelSurface)
            .border(1.dp, StudioBorderLine, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenStudio)
            .padding(14.dp)
            .testTag("continue_recent_project_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ProjectThumbnailBox(
          project = currentProject,
          thumbnail = thumbnail,
          sizeDp = 52,
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = currentProject.name,
            style = MaterialTheme.typography.titleSmall,
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${currentProject.aspectRatioLabel} • ${currentProject.frameRate} FPS • ${formatSecondsShort(currentProject.totalDurationUs)} • $clipCount ${strings.clipsCountSuffix}",
            style = MaterialTheme.typography.bodySmall,
            color = StudioTextMuted,
          )
        }

        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(StudioCyanDeep)
              .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
          Text(
            text = strings.openProject,
            style = MaterialTheme.typography.labelSmall,
            color = StudioCyan,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickActionCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  accentColor: Color,
  isLoading: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(StudioPanelSurface)
        .border(1.dp, StudioBorderLine, RoundedCornerShape(16.dp))
        .clickable(enabled = !isLoading, onClick = onClick)
        .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center,
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          color = accentColor,
          strokeWidth = 2.dp,
          modifier = Modifier.size(18.dp),
        )
      } else {
        Icon(imageVector = icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(20.dp))
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = StudioTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = StudioTextMuted,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ProjectThumbnailBox(
  project: Project,
  thumbnail: Bitmap?,
  sizeDp: Int = 54,
) {
  Box(
    modifier =
      Modifier
        .size(sizeDp.dp)
        .clip(RoundedCornerShape(11.dp))
        .background(
          Brush.linearGradient(
            listOf(StudioCyan.copy(alpha = 0.22f), StudioViolet.copy(alpha = 0.24f))
          )
        )
        .border(1.dp, StudioBorderLine, RoundedCornerShape(11.dp)),
    contentAlignment = Alignment.Center,
  ) {
    if (thumbnail != null && !thumbnail.isRecycled) {
      Image(
        bitmap = thumbnail.asImageBitmap(),
        contentDescription = project.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Default.MovieCreation,
        contentDescription = project.name,
        tint = StudioCyan,
        modifier = Modifier.size(22.dp),
      )
    }

    Box(
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(3.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xB80B0D13))
          .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
      Text(
        text = project.aspectRatioLabel,
        style = MaterialTheme.typography.labelSmall,
        color = StudioCyan,
        fontSize = 8.sp,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun HistoryTab(
  projects: List<Project>,
  thumbnails: Map<String, Bitmap>,
  activeProjectId: String,
  onNewProject: () -> Unit,
  onOpenProject: (Project) -> Unit,
  onRenameProject: (Project) -> Unit,
  onDuplicateProject: (Project) -> Unit,
  onDeleteProject: (Project) -> Unit,
) {
  val strings = LocalStudioStrings.current
  var query by remember { mutableStateOf("") }
  val filtered =
    remember(projects, query) {
      val q = query.trim()
      if (q.isEmpty()) projects else projects.filter { it.name.contains(q, ignoreCase = true) }
    }

  Column(
    modifier =
      Modifier
        .widthIn(max = 640.dp)
        .fillMaxSize()
        .padding(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = strings.historyTitle,
        style = MaterialTheme.typography.headlineSmall,
        color = StudioTextPrimary,
      )
      Button(
        onClick = onNewProject,
        colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.testTag("history_new_project_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = strings.newProject, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = strings.newProject, fontWeight = FontWeight.Bold, fontSize = 12.sp)
      }
    }

    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      placeholder = { Text(strings.historySearchHint, color = StudioTextMuted) },
      leadingIcon = {
        Icon(Icons.Default.Search, contentDescription = strings.historySearchHint, tint = StudioTextMuted)
      },
      singleLine = true,
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
    )

    if (filtered.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = strings.emptyProjectsHint,
          style = MaterialTheme.typography.bodyMedium,
          color = StudioTextMuted,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        items(filtered, key = { it.id }) { proj ->
          val isActive = proj.id == activeProjectId
          val clipCount = proj.tracks.sumOf { it.clips.size }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(if (isActive) StudioPanelElevated else StudioPanelSurface)
                .border(
                  width = 1.dp,
                  color = if (isActive) StudioCyan else StudioBorderLine,
                  shape = RoundedCornerShape(15.dp),
                )
                .clickable { onOpenProject(proj) }
                .padding(12.dp)
                .testTag("history_project_card_${proj.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ProjectThumbnailBox(
              project = proj,
              thumbnail = thumbnails[proj.id],
              sizeDp = 54,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = proj.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = StudioTextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (isActive) {
                  Box(
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(StudioCyanDeep)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                  ) {
                    Text(
                      text = strings.activeBadge,
                      style = MaterialTheme.typography.labelSmall,
                      color = StudioCyan,
                      fontSize = 9.sp,
                    )
                  }
                }
              }
              Text(
                text = "${proj.frameRate} FPS • ${formatSecondsShort(proj.totalDurationUs)} • $clipCount ${strings.clipsCountSuffix}",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTextMuted,
              )
            }

            IconButton(
              onClick = { onRenameProject(proj) },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = strings.renameProject,
                tint = StudioTextSecondary,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onDuplicateProject(proj) },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = strings.duplicateProject,
                tint = StudioTextSecondary,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onDeleteProject(proj) },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = strings.deleteProject,
                tint = StudioErrorRed,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsTab(
  state: EditorUiState,
  onSelectLanguage: (AppLanguage) -> Unit,
  onSelectDefaultRatio: (AspectRatioPreset) -> Unit,
  onSelectDefaultFps: (Int) -> Unit,
  onToggleSafeArea: (Boolean) -> Unit,
) {
  val strings = LocalStudioStrings.current

  Column(
    modifier =
      Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = strings.settingsTitle,
      style = MaterialTheme.typography.headlineSmall,
      color = StudioTextPrimary,
    )

    // 1. Language Selection First (per user design)
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(StudioPanelSurface)
          .border(1.dp, StudioBorderLine, RoundedCornerShape(16.dp))
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Language,
          contentDescription = strings.languageLabel,
          tint = StudioCyan,
          modifier = Modifier.size(22.dp),
        )
        Column {
          Text(
            text = strings.languageLabel,
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary,
          )
          Text(
            text = strings.settingsLanguageSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = StudioTextMuted,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AppLanguage.entries.forEach { lang ->
          val selected = lang == state.language
          Row(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) StudioCyanDeep else StudioPanelElevated)
                .border(
                  width = 1.dp,
                  color = if (selected) StudioCyan else StudioBorderLine,
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable { onSelectLanguage(lang) }
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .testTag("settings_lang_${lang.code}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (selected) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = lang.fullName,
                tint = StudioCyan,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
              text = lang.fullName,
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) StudioCyan else StudioTextSecondary,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
          }
        }
      }
    }

    // 2. Studio Defaults Card
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(StudioPanelSurface)
          .border(1.dp, StudioBorderLine, RoundedCornerShape(16.dp))
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = strings.settingsDefaultsTitle,
        style = MaterialTheme.typography.titleMedium,
        color = StudioTextPrimary,
      )

      Text(
        text = strings.settingsDefaultRatio,
        style = MaterialTheme.typography.labelMedium,
        color = StudioTextMuted,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AspectRatioPreset.entries.forEach { preset ->
          val active = preset == state.defaultAspectRatio
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) StudioCyanDeep else StudioPanelElevated)
                .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(10.dp))
                .clickable { onSelectDefaultRatio(preset) }
                .padding(vertical = 10.dp)
                .testTag("default_ratio_${preset.name}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = preset.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (active) StudioCyan else StudioTextSecondary,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
              maxLines = 1,
            )
          }
        }
      }

      Text(
        text = strings.settingsDefaultFps,
        style = MaterialTheme.typography.labelMedium,
        color = StudioTextMuted,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(24, 30, 60).forEach { fps ->
          val active = fps == state.defaultFps
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) StudioCyanDeep else StudioPanelElevated)
                .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(10.dp))
                .clickable { onSelectDefaultFps(fps) }
                .padding(vertical = 10.dp)
                .testTag("default_fps_$fps"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "$fps FPS",
              style = MaterialTheme.typography.labelSmall,
              color = if (active) StudioCyan else StudioTextSecondary,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = strings.settingsSafeAreaDefault,
          style = MaterialTheme.typography.bodyMedium,
          color = StudioTextSecondary,
          modifier = Modifier.weight(1f),
        )
        Switch(
          checked = state.showSafeArea,
          onCheckedChange = onToggleSafeArea,
          colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidianBg, checkedTrackColor = StudioCyan),
          modifier = Modifier.testTag("settings_safe_area_switch"),
        )
      }
    }

    // 3. Preview & Export Pipeline Info Card
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(StudioPanelSurface)
          .border(1.dp, StudioBorderLine, RoundedCornerShape(16.dp))
          .padding(16.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Default.Speed, contentDescription = strings.preview480Badge, tint = StudioCyan, modifier = Modifier.size(20.dp))
        Icon(Icons.Default.HighQuality, contentDescription = strings.exportOriginalLabel, tint = StudioViolet, modifier = Modifier.size(20.dp))
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = strings.settingsEngineInfoTitle,
          style = MaterialTheme.typography.titleSmall,
          color = StudioTextPrimary,
        )
        Text(
          text = strings.settingsEngineInfoDesc,
          style = MaterialTheme.typography.bodySmall,
          color = StudioTextMuted,
        )
      }
    }
  }
}

@Composable
private fun CreateProjectDialog(
  defaultPreset: AspectRatioPreset,
  defaultFps: Int,
  onDismiss: () -> Unit,
  onConfirm: (String, AspectRatioPreset, Int) -> Unit,
) {
  val strings = LocalStudioStrings.current
  var nameInput by remember { mutableStateOf("") }
  var selectedPreset by remember(defaultPreset) { mutableStateOf(defaultPreset) }
  var selectedFps by remember(defaultFps) { mutableIntStateOf(defaultFps) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = StudioPanelSurface,
    title = { Text(strings.newProject, color = StudioTextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it },
          label = { Text(strings.projectNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_project_name_input"),
        )
        Text(strings.aspectRatioLabel, style = MaterialTheme.typography.labelSmall, color = StudioTextMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          AspectRatioPreset.entries.forEach { preset ->
            val active = preset == selectedPreset
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) StudioCyanDeep else StudioPanelElevated)
                  .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
                  .clickable { selectedPreset = preset }
                  .padding(vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                preset.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) StudioCyan else StudioTextSecondary,
                maxLines = 1,
              )
            }
          }
        }
        Text(strings.frameRateLabel, style = MaterialTheme.typography.labelSmall, color = StudioTextMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(24, 30, 60).forEach { fps ->
            val active = fps == selectedFps
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (active) StudioCyanDeep else StudioPanelElevated)
                  .border(1.dp, if (active) StudioCyan else StudioBorderLine, RoundedCornerShape(8.dp))
                  .clickable { selectedFps = fps }
                  .padding(vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                "$fps FPS",
                style = MaterialTheme.typography.labelSmall,
                color = if (active) StudioCyan else StudioTextSecondary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(nameInput, selectedPreset, selectedFps) },
        colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
        modifier = Modifier.testTag("confirm_create_project_button"),
      ) {
        Text(strings.createProject, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.cancel, color = StudioTextSecondary)
      }
    },
  )
}

@Composable
private fun RenameProjectDialog(
  initialName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val strings = LocalStudioStrings.current
  var input by remember(initialName) { mutableStateOf(initialName) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = StudioPanelSurface,
    title = { Text(strings.renameProject, color = StudioTextPrimary) },
    text = {
      OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        label = { Text(strings.projectNameLabel) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rename_project_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(input) },
        enabled = input.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = StudioObsidianBg),
        modifier = Modifier.testTag("confirm_rename_project_button"),
      ) {
        Text(strings.confirm, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.cancel, color = StudioTextSecondary)
      }
    },
  )
}
