package com.example

import com.example.domain.engine.CommandHistory
import com.example.domain.engine.TimelineEvaluator
import com.example.domain.engine.TimelineMutator
import com.example.domain.model.AspectRatioPreset
import com.example.domain.model.AssetKind
import com.example.domain.model.AudioSpec
import com.example.domain.model.BezierCurveSpec
import com.example.domain.model.BlendModeType
import com.example.domain.model.Clip
import com.example.domain.model.EasingType
import com.example.domain.model.ExportResolution
import com.example.domain.model.ExportSettings
import com.example.domain.model.MediaAsset
import com.example.domain.model.Project
import com.example.domain.model.Track
import com.example.domain.model.TrackType
import com.example.domain.model.TransformKeyframe
import com.example.domain.model.TransformSpec
import com.example.domain.model.formatTimecode
import com.example.i18n.AppLanguage
import com.example.i18n.stringsForLanguage
import com.example.platform.media.CubeLutParser
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.BufferedReader
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun bilingualStringsSwitchCleanlyBetweenIndonesianAndEnglish() {
    val idStrings = stringsForLanguage(AppLanguage.INDONESIAN)
    val enStrings = stringsForLanguage(AppLanguage.ENGLISH)
    assertEquals("EKSPOR", idStrings.exportButton)
    assertEquals("EXPORT", enStrings.exportButton)
    assertEquals("480p Proxy", idStrings.preview480Badge)
    assertEquals("480p Proxy", enStrings.preview480Badge)
    assertEquals("Asli", idStrings.exportOriginalLabel)
    assertEquals("Original", enStrings.exportOriginalLabel)
    assertEquals("Buka Studio", idStrings.openStudioCta)
    assertEquals("Open Studio", enStrings.openStudioCta)
    assertEquals("Riwayat", idStrings.tabHistory)
    assertEquals("History", enStrings.tabHistory)
    assertEquals("Pengaturan", idStrings.tabSettings)
    assertEquals("Settings", enStrings.tabSettings)
    assertEquals("Bahasa", idStrings.languageLabel)
    assertEquals("Language", enStrings.languageLabel)
  }

  @Test
  fun timelineSplitUndoRedoAndKeyframeInterpolationAreDeterministic() {
    val asset = MediaAsset(id = "a1", kind = AssetKind.SOLID, displayName = "Clip", durationUs = 4_000_000L)
    val clip =
      Clip(
        id = "c1",
        assetId = "a1",
        label = "Clip 1",
        sourceInUs = 0L,
        sourceOutUs = 4_000_000L,
        timelineStartUs = 0L,
        keyframes =
          listOf(
            TransformKeyframe(0L, 0f, 0f, 1f, 0f, 0f, EasingType.LINEAR),
            TransformKeyframe(4_000_000L, 1f, 0f, 2f, 90f, 1f, EasingType.LINEAR),
          ),
      )
    val project =
      Project(
        id = "p1",
        assets = mapOf("a1" to asset),
        tracks = listOf(Track(id = "t1", type = TrackType.VIDEO, name = "V1", order = 0, clips = listOf(clip))),
      )

    val midpoint = TimelineEvaluator.evaluate(project, 2_000_000L).visualLayers.single().transform
    assertEquals(0.5f, midpoint.posX, 0.01f)
    assertEquals(1.5f, midpoint.scale, 0.01f)
    assertEquals(0.5f, midpoint.opacity, 0.01f)

    val history = CommandHistory()
    history.record(project)
    val (splitProj, rightClip) = TimelineMutator.splitClipAtPlayhead(project, "c1", 2_000_000L)
    assertNotNull(rightClip)
    assertEquals(2, splitProj.tracks.first().clips.size)
    assertEquals(2_000_000L, splitProj.tracks.first().clips[0].timelineDurationUs)
    assertEquals(2_000_000L, splitProj.tracks.first().clips[1].timelineStartUs)

    val undone = history.undo(splitProj)!!
    assertEquals(1, undone.tracks.first().clips.size)
    val redone = history.redo(undone)!!
    assertEquals(2, redone.tracks.first().clips.size)
    assertEquals("00:00:02:00", formatTimecode(2_000_000L, 30))
  }

  @Test
  fun parentingBezierEasingAutoDuckingAndOriginalExportWork() {
    val videoAsset = MediaAsset(id = "v1", kind = AssetKind.VIDEO, displayName = "Raw4K", durationUs = 5_000_000L, width = 1080, height = 1920, hasAudio = true)
    val musicAsset = MediaAsset(id = "m1", kind = AssetKind.AUDIO, displayName = "BGM", durationUs = 5_000_000L, hasAudio = true)

    val parent =
      Clip(
        id = "p_clip",
        assetId = "v1",
        label = "Parent",
        sourceOutUs = 5_000_000L,
        transform = TransformSpec(posX = 0.25f, posY = 0f, scale = 1.5f),
      )
    val child =
      Clip(
        id = "ch_clip",
        assetId = "v1",
        label = "Child",
        sourceOutUs = 5_000_000L,
        parentClipId = "p_clip",
        blendMode = BlendModeType.SCREEN,
        transform = TransformSpec(posX = 0.1f, posY = 0f, scale = 0.5f),
      )
    val bgm =
      Clip(
        id = "bgm_clip",
        assetId = "m1",
        label = "BGM",
        sourceOutUs = 5_000_000L,
        audioSpec = AudioSpec(volume = 1f, autoDucking = true, duckLevel = 0.4f),
      )

    val project =
      Project(
        id = "p_orig",
        canvasWidth = 1080,
        canvasHeight = 1920,
        assets = mapOf("v1" to videoAsset, "m1" to musicAsset),
        tracks =
          listOf(
            Track(type = TrackType.VIDEO, name = "V1", order = 0, clips = listOf(parent, child)),
            Track(type = TrackType.AUDIO, name = "A1", order = 1, clips = listOf(bgm)),
          ),
      )

    val evaluated = TimelineEvaluator.evaluate(project, 1_000_000L)
    val evalChild = evaluated.visualLayers.first { it.clipId == "ch_clip" }
    assertEquals(BlendModeType.SCREEN, evalChild.blendMode)
    // Child posX = parent(0.25) + child(0.1)*parentScale(1.5) = 0.40
    assertEquals(0.40f, evalChild.transform.posX, 0.01f)
    assertEquals(0.75f, evalChild.transform.scale, 0.01f)

    // Auto Ducking lowers bgm when parent video audio is playing
    val bgmAudio = evaluated.audioLayers.first { it.clipId == "bgm_clip" }
    assertEquals(0.4f, bgmAudio.effectiveVolume, 0.02f)

    // Custom cubic bezier endpoint sanity
    val bez = BezierCurveSpec(0.2f, 0.8f, 0.2f, 1.0f)
    assertEquals(0f, TimelineEvaluator.applyEasing(0f, EasingType.CUSTOM_BEZIER, bez), 0.001f)
    assertEquals(1f, TimelineEvaluator.applyEasing(1f, EasingType.CUSTOM_BEZIER, bez), 0.001f)
    assertTrue(TimelineEvaluator.applyEasing(0.3f, EasingType.CUSTOM_BEZIER, bez) > 0.3f)

    // Original export resolution preserves native 1080x1920 instead of 480p preview
    val (expW, expH) = ExportResolution.ORIGINAL.scaledDimensions(project)
    assertEquals(1080, expW)
    assertEquals(1920, expH)
    assertEquals(ExportResolution.ORIGINAL, ExportSettings().resolution)
  }

  @Test
  fun cubeLutParserAndMoshiRoundTripWork() {
    val cubeSample =
      """
      TITLE "TealPop"
      LUT_3D_SIZE 2
      0.0 0.0 0.0
      1.0 0.1 0.1
      0.0 1.0 0.0
      1.0 1.0 0.2
      0.0 0.1 1.0
      1.0 0.2 1.0
      0.0 1.0 1.0
      1.0 1.0 1.0
      """.trimIndent()
    val lut = CubeLutParser.parseCubeText("test.cube", BufferedReader(StringReader(cubeSample)))
    assertEquals("TealPop", lut.name)
    assertTrue(lut.contrastBoost > 0.5f)

    val project =
      Project(
        id = "p2",
        name = "Reel",
        canvasWidth = AspectRatioPreset.PORTRAIT_9_16.width,
        canvasHeight = AspectRatioPreset.PORTRAIT_9_16.height,
      )
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    val adapter = moshi.adapter(Project::class.java)
    val decoded = adapter.fromJson(adapter.toJson(project))
    assertNotNull(decoded)
    assertEquals("Reel", decoded!!.name)

    val defaultProj = Project()
    assertEquals("Frocks 01", defaultProj.name)
    assertEquals("4:3", Project(canvasWidth = AspectRatioPreset.CLASSIC_4_3.width, canvasHeight = AspectRatioPreset.CLASSIC_4_3.height).aspectRatioLabel)
    assertEquals("21:9", Project(canvasWidth = AspectRatioPreset.CINEMA_21_9.width, canvasHeight = AspectRatioPreset.CINEMA_21_9.height).aspectRatioLabel)
  }
}
