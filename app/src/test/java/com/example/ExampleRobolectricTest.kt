package com.example

import com.example.domain.engine.TimelineEvaluator
import com.example.domain.model.AudioSpec
import com.example.domain.model.Clip
import com.example.domain.model.EasingType
import com.example.i18n.AppLanguage
import com.example.i18n.stringsForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleRobolectricTest {

  @Test
  fun `audio envelope fades in and out smoothly`() {
    val clip =
      Clip(
        id = "aud1",
        assetId = "a_aud",
        label = "Audio",
        sourceInUs = 0L,
        sourceOutUs = 4_000_000L,
        timelineStartUs = 0L,
        audioSpec = AudioSpec(volume = 1f, fadeInUs = 1_000_000L, fadeOutUs = 1_000_000L),
      )

    assertEquals(0.5f, TimelineEvaluator.computeAudioEnvelope(clip, 500_000L), 0.01f)
    assertEquals(1.0f, TimelineEvaluator.computeAudioEnvelope(clip, 2_000_000L), 0.01f)
    assertEquals(0.5f, TimelineEvaluator.computeAudioEnvelope(clip, 3_500_000L), 0.01f)
  }

  @Test
  fun `all easing functions stay monotonic at endpoints`() {
    EasingType.entries.forEach { easing ->
      assertEquals(0f, TimelineEvaluator.applyEasing(0f, easing), 0.001f)
      assertTrue(TimelineEvaluator.applyEasing(1f, easing) >= 0.99f)
    }
    assertEquals("Bahasa Indonesia", AppLanguage.INDONESIAN.fullName)
    assertEquals("English", AppLanguage.ENGLISH.fullName)
    assertTrue(stringsForLanguage(AppLanguage.INDONESIAN).exportTitle.isNotBlank())
    assertTrue(stringsForLanguage(AppLanguage.ENGLISH).exportTitle.isNotBlank())
  }
}
