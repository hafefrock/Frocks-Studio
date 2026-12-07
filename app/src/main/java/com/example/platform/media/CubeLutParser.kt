package com.example.platform.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.CustomLutSpec
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CubeLutParser {

  suspend fun importCubeLut(context: Context, uri: Uri): Result<CustomLutSpec> =
    withContext(Dispatchers.IO) {
      runCatching {
        val name = resolveName(context, uri)
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open LUT file")
        input.use { stream ->
          parseCubeText(name, BufferedReader(InputStreamReader(stream)))
        }
      }
    }

  fun parseCubeText(name: String, reader: BufferedReader): CustomLutSpec {
    var title = name.substringBeforeLast('.')
    var samples = 0
    var sumRShift = 0.0
    var sumGShift = 0.0
    var sumBShift = 0.0
    var minLuma = 1.0
    var maxLuma = 0.0
    var sumSat = 0.0
    var size3D = 0

    val triplets = mutableListOf<Triple<Float, Float, Float>>()
    reader.forEachLine { raw ->
      val line = raw.trim()
      if (line.isEmpty() || line.startsWith("#")) return@forEachLine
      if (line.startsWith("TITLE")) {
        title = line.removePrefix("TITLE").trim().trim('"').ifBlank { title }
        return@forEachLine
      }
      if (line.startsWith("LUT_3D_SIZE")) {
        size3D = line.removePrefix("LUT_3D_SIZE").trim().toIntOrNull() ?: 0
        return@forEachLine
      }
      if (line.startsWith("DOMAIN_MIN") || line.startsWith("DOMAIN_MAX") || line.startsWith("LUT_1D_SIZE")) {
        return@forEachLine
      }
      val parts = line.split(Regex("\\s+"))
      if (parts.size >= 3) {
        val r = parts[0].toFloatOrNull()
        val g = parts[1].toFloatOrNull()
        val b = parts[2].toFloatOrNull()
        if (r != null && g != null && b != null) {
          triplets += Triple(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
        }
      }
    }

    require(triplets.isNotEmpty()) { "No LUT color entries found" }

    val n = if (size3D > 1) size3D else kotlin.math.cbrt(triplets.size.toDouble()).toInt().coerceAtLeast(2)
    triplets.forEachIndexed { idx, (rOut, gOut, bOut) ->
      val rIn = (idx % n).toFloat() / (n - 1).coerceAtLeast(1)
      val gIn = ((idx / n) % n).toFloat() / (n - 1).coerceAtLeast(1)
      val bIn = ((idx / (n * n)) % n).toFloat() / (n - 1).coerceAtLeast(1)

      sumRShift += (rOut - rIn)
      sumGShift += (gOut - gIn)
      sumBShift += (bOut - bIn)

      val lumaOut = 0.299 * rOut + 0.587 * gOut + 0.114 * bOut
      if (lumaOut < minLuma) minLuma = lumaOut
      if (lumaOut > maxLuma) maxLuma = lumaOut

      val maxC = maxOf(rOut, gOut, bOut)
      val minC = minOf(rOut, gOut, bOut)
      sumSat += (maxC - minC)
      samples++
    }

    val denom = samples.coerceAtLeast(1).toFloat()
    val avgR = (sumRShift.toFloat() / denom).coerceIn(-0.45f, 0.45f)
    val avgG = (sumGShift.toFloat() / denom).coerceIn(-0.45f, 0.45f)
    val avgB = (sumBShift.toFloat() / denom).coerceIn(-0.45f, 0.45f)
    val contrastBoost = (maxLuma - minLuma).toFloat().coerceIn(0.75f, 1.45f)
    val satBoost = (0.75f + (sumSat.toFloat() / denom) * 1.1f).coerceIn(0.6f, 1.6f)

    return CustomLutSpec(
      name = title.take(24),
      avgRedShift = avgR,
      avgGreenShift = avgG,
      avgBlueShift = avgB,
      contrastBoost = contrastBoost,
      saturationBoost = satBoost,
    )
  }

  private fun resolveName(context: Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
      if (c.moveToFirst()) {
        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) c.getString(idx)?.let { if (it.isNotBlank()) return it }
      }
    }
    return "Custom.cube"
  }
}
