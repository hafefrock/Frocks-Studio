package com.example.platform.media

import android.media.MediaPlayer
import com.example.domain.engine.EvaluatedAudioLayer
import kotlin.math.abs

class AudioPreviewPlayer {
  private val activePlayers = mutableMapOf<String, MediaPlayer>()

  fun syncAndPlay(layers: List<EvaluatedAudioLayer>) {
    val activeClipIds = layers.map { it.clipId }.toSet()
    val toRemove = activePlayers.keys.filterNot { it in activeClipIds }
    for (clipId in toRemove) {
      activePlayers.remove(clipId)?.let { mp ->
        runCatching {
          if (mp.isPlaying) mp.stop()
          mp.release()
        }
      }
    }

    for (layer in layers) {
      val path = layer.asset.localPath ?: continue
      val targetMs = (layer.sourceTimeUs / 1000L).toInt().coerceAtLeast(0)
      val existing = activePlayers[layer.clipId]
      if (existing == null) {
        val player =
          runCatching {
            MediaPlayer().apply {
              setDataSource(path)
              prepare()
              seekTo(targetMs)
              val vol = layer.effectiveVolume.coerceIn(0f, 1f)
              setVolume(vol, vol)
              start()
            }
          }.getOrNull()
        if (player != null) {
          activePlayers[layer.clipId] = player
        }
      } else {
        runCatching {
          val vol = layer.effectiveVolume.coerceIn(0f, 1f)
          existing.setVolume(vol, vol)
          if (abs(existing.currentPosition - targetMs) > 250) {
            existing.seekTo(targetMs)
          }
          if (!existing.isPlaying) {
            existing.start()
          }
        }
      }
    }
  }

  fun pauseAll() {
    activePlayers.values.forEach { mp ->
      runCatching {
        if (mp.isPlaying) mp.pause()
      }
    }
  }

  fun releaseAll() {
    activePlayers.values.forEach { mp ->
      runCatching {
        if (mp.isPlaying) mp.stop()
        mp.release()
      }
    }
    activePlayers.clear()
  }
}
