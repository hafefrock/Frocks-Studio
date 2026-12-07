package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.LocalStudioStrings
import com.example.i18n.stringsForLanguage
import com.example.ui.editor.EditorViewModel
import com.example.ui.editor.FrocksWorkspaceScreen
import com.example.ui.home.HomeHubScreen
import com.example.ui.theme.FrocksStudioTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      val editorViewModel: EditorViewModel = viewModel()
      val uiState by editorViewModel.uiState.collectAsStateWithLifecycle()
      val studioStrings = stringsForLanguage(uiState.language)

      CompositionLocalProvider(LocalStudioStrings provides studioStrings) {
        FrocksStudioTheme {
          AnimatedContent(
            targetState = uiState.isInStudio,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "studio_navigation",
          ) { inStudio ->
            if (inStudio) {
              FrocksWorkspaceScreen(viewModel = editorViewModel)
            } else {
              HomeHubScreen(viewModel = editorViewModel)
            }
          }
        }
      }
    }
  }
}
