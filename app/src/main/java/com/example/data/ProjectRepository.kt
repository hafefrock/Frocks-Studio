package com.example.data

import android.content.Context
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.AssetKind
import com.example.domain.model.CURRENT_SCHEMA_VERSION
import com.example.domain.model.Clip
import com.example.domain.model.EasingType
import com.example.domain.model.EffectSpec
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.TextSpec
import com.example.domain.model.Track
import com.example.domain.model.TrackType
import com.example.domain.model.TransformKeyframe
import com.example.domain.model.TransformSpec
import com.example.domain.model.TransitionSpec
import com.example.domain.model.TransitionType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProjectRepository(private val context: Context) {

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val projectAdapter = moshi.adapter(Project::class.java).indent("  ")

  private val projectsRoot: File
    get() = File(context.filesDir, "projects").apply { mkdirs() }

  fun projectDir(projectId: String): File = File(projectsRoot, projectId).apply { mkdirs() }

  fun projectMediaDir(projectId: String): File =
    File(projectDir(projectId), "media").apply { mkdirs() }

  fun thumbnailFile(projectId: String): File = File(projectDir(projectId), "thumb.jpg")

  fun exportsDir(): File = File(context.filesDir, "exports").apply { mkdirs() }

  suspend fun listProjects(): List<Project> =
    withContext(Dispatchers.IO) {
      val dirs = projectsRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
      dirs
        .mapNotNull { dir ->
          val file = File(dir, "project.json")
          if (!file.exists()) return@mapNotNull null
          runCatching { parseAndMigrate(file.readText()) }.getOrNull()
        }
        .sortedByDescending { it.updatedAtMs }
    }

  suspend fun loadOrCreateDefault(): Project =
    withContext(Dispatchers.IO) {
      val existing = listProjects()
      if (existing.isNotEmpty()) {
        existing.first()
      } else {
        createStarterProject().also { saveProject(it) }
      }
    }

  suspend fun saveProject(project: Project) =
    withContext(Dispatchers.IO) {
      val dir = projectDir(project.id)
      val tmpFile = File(dir, "project.json.tmp")
      val targetFile = File(dir, "project.json")
      val toSave = project.copy(schemaVersion = CURRENT_SCHEMA_VERSION)
      tmpFile.writeText(projectAdapter.toJson(toSave))
      if (targetFile.exists()) targetFile.delete()
      tmpFile.renameTo(targetFile)
    }

  suspend fun createNewProject(
    name: String,
    preset: AspectRatioPreset,
    fps: Int,
  ): Project =
    withContext(Dispatchers.IO) {
      val id = UUID.randomUUID().toString()
      val bgAsset =
        MediaAsset(
          id = UUID.randomUUID().toString(),
          kind = AssetKind.SOLID,
          displayName = "Studio Canvas",
          durationUs = 10_000_000L,
          width = preset.width,
          height = preset.height,
          primaryColorLong = 0xFF1D2D44L,
          secondaryColorLong = 0xFF4A2C4EL,
        )
      val titleAsset =
        MediaAsset(
          id = UUID.randomUUID().toString(),
          kind = AssetKind.TEXT,
          displayName = "Title",
          durationUs = 5_000_000L,
          width = preset.width,
          height = preset.height,
        )
      val project =
        Project(
          id = id,
          name = name.ifBlank { "Frocks 01" },
          frameRate = fps,
          canvasWidth = preset.width,
          canvasHeight = preset.height,
          assets = mapOf(bgAsset.id to bgAsset, titleAsset.id to titleAsset),
          tracks =
            listOf(
              Track(
                type = TrackType.VIDEO,
                name = "Video 1",
                order = 0,
                clips =
                  listOf(
                    Clip(
                      assetId = bgAsset.id,
                      label = "Scene_01",
                      sourceInUs = 0L,
                      sourceOutUs = 8_000_000L,
                      timelineStartUs = 0L,
                    )
                  ),
              ),
              Track(
                type = TrackType.TEXT,
                name = "Text",
                order = 1,
                clips =
                  listOf(
                    Clip(
                      assetId = titleAsset.id,
                      label = name.ifBlank { "FROCKS" },
                      sourceInUs = 0L,
                      sourceOutUs = 5_000_000L,
                      timelineStartUs = 500_000L,
                      textSpec = TextSpec(text = name.ifBlank { "FROCKS STUDIO" }),
                    )
                  ),
              ),
              Track(type = TrackType.AUDIO, name = "Audio", order = 2),
              Track(type = TrackType.FX, name = "FX", order = 3),
            ),
        )
      saveProject(project)
      project
    }

  suspend fun duplicateProject(source: Project): Project =
    withContext(Dispatchers.IO) {
      val copyId = UUID.randomUUID().toString()
      val sourceMedia = projectMediaDir(source.id)
      val destMedia = projectMediaDir(copyId)
      if (sourceMedia.exists()) {
        sourceMedia.copyRecursively(destMedia, overwrite = true)
      }
      val remappedAssets =
        source.assets.mapValues { (_, asset) ->
          val oldPath = asset.localPath
          if (oldPath != null && oldPath.startsWith(sourceMedia.absolutePath)) {
            val rel = File(oldPath).name
            asset.copy(localPath = File(destMedia, rel).absolutePath)
          } else {
            asset
          }
        }
      val copy =
        source.copy(
          id = copyId,
          name = "${source.name} Copy",
          assets = remappedAssets,
          createdAtMs = System.currentTimeMillis(),
          updatedAtMs = System.currentTimeMillis(),
        )
      saveProject(copy)
      copy
    }

  suspend fun deleteProject(projectId: String) =
    withContext(Dispatchers.IO) {
      val dir = File(projectsRoot, projectId)
      if (dir.exists()) {
        dir.deleteRecursively()
      }
    }

  suspend fun renameProject(projectId: String, newName: String): Project? =
    withContext(Dispatchers.IO) {
      val clean = newName.trim()
      if (clean.isEmpty()) return@withContext null
      val file = File(File(projectsRoot, projectId), "project.json")
      if (!file.exists()) return@withContext null
      val parsed = runCatching { parseAndMigrate(file.readText()) }.getOrNull() ?: return@withContext null
      val updated = parsed.copy(name = clean, updatedAtMs = System.currentTimeMillis())
      saveProject(updated)
      updated
    }

  fun parseAndMigrate(json: String): Project {
    val parsed = projectAdapter.fromJson(json) ?: error("Invalid project JSON")
    return if (parsed.schemaVersion < CURRENT_SCHEMA_VERSION) {
      parsed.copy(schemaVersion = CURRENT_SCHEMA_VERSION)
    } else {
      parsed
    }
  }

  private fun createStarterProject(): Project {
    val scene1 =
      MediaAsset(
        id = "asset_scene_1",
        kind = AssetKind.SOLID,
        displayName = "Intro_Frocks",
        durationUs = 6_000_000L,
        primaryColorLong = 0xFF273D58L,
        secondaryColorLong = 0xFF6B3B5BL,
      )
    val scene2 =
      MediaAsset(
        id = "asset_scene_2",
        kind = AssetKind.SOLID,
        displayName = "Scene_02",
        durationUs = 5_500_000L,
        primaryColorLong = 0xFF183642L,
        secondaryColorLong = 0xFF3E2C62L,
      )
    val scene3 =
      MediaAsset(
        id = "asset_scene_3",
        kind = AssetKind.SOLID,
        displayName = "Outro",
        durationUs = 4_000_000L,
        primaryColorLong = 0xFF1D2436L,
        secondaryColorLong = 0xFF246C7AL,
      )
    val titleAsset =
      MediaAsset(
        id = "asset_title_1",
        kind = AssetKind.TEXT,
        displayName = "Judul Utama",
        durationUs = 5_000_000L,
      )
    val shapeAsset =
      MediaAsset(
        id = "asset_shape_1",
        kind = AssetKind.SHAPE,
        displayName = "Orb Prism",
        durationUs = 6_000_000L,
        primaryColorLong = 0xFFF6C66EL,
        secondaryColorLong = 0xFFD97763L,
      )
    val fxAsset =
      MediaAsset(
        id = "asset_fx_1",
        kind = AssetKind.SHAPE,
        displayName = "Glow + Sparkle",
        durationUs = 4_500_000L,
        primaryColorLong = 0xFF43D9E8L,
        secondaryColorLong = 0xFF9B83FFL,
      )

    return Project(
      id = UUID.randomUUID().toString(),
      name = "Frocks 01",
      frameRate = 30,
      canvasWidth = 1080,
      canvasHeight = 1920,
      assets =
        listOf(scene1, scene2, scene3, titleAsset, shapeAsset, fxAsset).associateBy { it.id },
      tracks =
        listOf(
          Track(
            type = TrackType.VIDEO,
            name = "Video 1",
            order = 0,
            clips =
              listOf(
                Clip(
                  id = "clip_v1",
                  assetId = scene1.id,
                  label = "Intro_Frocks",
                  sourceInUs = 0L,
                  sourceOutUs = 6_000_000L,
                  timelineStartUs = 0L,
                  transitionIn = TransitionSpec(TransitionType.DISSOLVE, 500_000L),
                ),
                Clip(
                  id = "clip_v2",
                  assetId = scene2.id,
                  label = "Scene_02",
                  sourceInUs = 0L,
                  sourceOutUs = 5_500_000L,
                  timelineStartUs = 6_000_000L,
                  transitionIn = TransitionSpec(TransitionType.SLIDE, 500_000L),
                ),
                Clip(
                  id = "clip_v3",
                  assetId = scene3.id,
                  label = "Outro",
                  sourceInUs = 0L,
                  sourceOutUs = 4_000_000L,
                  timelineStartUs = 11_500_000L,
                  transitionIn = TransitionSpec(TransitionType.ZOOM, 500_000L),
                ),
              ),
          ),
          Track(
            type = TrackType.VIDEO,
            name = "Overlay",
            order = 1,
            clips =
              listOf(
                Clip(
                  id = "clip_shape1",
                  assetId = shapeAsset.id,
                  label = "Orb Prism",
                  sourceInUs = 0L,
                  sourceOutUs = 5_500_000L,
                  timelineStartUs = 400_000L,
                  transform = TransformSpec(posX = 0f, posY = -0.18f, scale = 0.72f, opacity = 0.95f),
                  keyframes =
                    listOf(
                      TransformKeyframe(0L, 0f, -0.26f, 0.55f, -12f, 0.2f, EasingType.EASE_OUT),
                      TransformKeyframe(2_200_000L, 0f, -0.16f, 0.78f, 0f, 1f, EasingType.EASE_IN_OUT),
                      TransformKeyframe(5_500_000L, 0f, -0.22f, 0.70f, 8f, 0.85f, EasingType.EASE_IN),
                    ),
                )
              ),
          ),
          Track(
            type = TrackType.TEXT,
            name = "Text",
            order = 2,
            clips =
              listOf(
                Clip(
                  id = "clip_t1",
                  assetId = titleAsset.id,
                  label = "FROCKS",
                  sourceInUs = 0L,
                  sourceOutUs = 5_000_000L,
                  timelineStartUs = 800_000L,
                  transform = TransformSpec(posX = 0f, posY = 0.48f, scale = 1f, opacity = 1f),
                  textSpec =
                    TextSpec(
                      text = "FROCKS",
                      fontSizeSp = 32f,
                      colorLong = 0xFFFFFFFFL,
                      shadowEnabled = true,
                      isBold = true,
                      letterSpacing = 4f,
                    ),
                  keyframes =
                    listOf(
                      TransformKeyframe(0L, 0f, 0.58f, 0.85f, 0f, 0f, EasingType.EASE_OUT),
                      TransformKeyframe(1_200_000L, 0f, 0.48f, 1f, 0f, 1f, EasingType.SPRING),
                    ),
                ),
                Clip(
                  id = "clip_t2",
                  assetId = titleAsset.id,
                  label = "Create Beyond Limits",
                  sourceInUs = 0L,
                  sourceOutUs = 4_500_000L,
                  timelineStartUs = 6_300_000L,
                  transform = TransformSpec(posX = 0f, posY = 0.05f, scale = 1f, opacity = 1f),
                  textSpec =
                    TextSpec(
                      text = "CREATE BEYOND LIMITS.",
                      fontSizeSp = 22f,
                      colorLong = 0xFF43D9E8L,
                      shadowEnabled = true,
                      isBold = true,
                      letterSpacing = 2f,
                    ),
                ),
              ),
          ),
          Track(
            type = TrackType.AUDIO,
            name = "Audio",
            order = 3,
          ),
          Track(
            type = TrackType.FX,
            name = "FX",
            order = 4,
            clips =
              listOf(
                Clip(
                  id = "clip_fx1",
                  assetId = fxAsset.id,
                  label = "Glow + Sparkle",
                  sourceInUs = 0L,
                  sourceOutUs = 4_200_000L,
                  timelineStartUs = 1_600_000L,
                  transform = TransformSpec(opacity = 0.65f),
                  effectSpec = EffectSpec(glowAmount = 0.45f, particlesAmount = 0.65f),
                )
              ),
          ),
        ),
    )
  }
}
