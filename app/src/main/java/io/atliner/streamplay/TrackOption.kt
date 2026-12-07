package io.atliner.streamplay

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup

/** A UI-selectable audio or text track detected by the player. */
data class TrackOption(
    val label: String,
    val trackType: Int,
    val trackGroup: TrackGroup?,
    val trackIndex: Int
) {
    companion object {
        fun none(label: String, trackType: Int) = TrackOption(label, trackType, null, C.INDEX_UNSET)
    }
}

/** Builds a readable track name from the format metadata the stream exposes. */
fun Format.toHumanName(index: Int): String {
    val parts = ArrayList<String>()
    label?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
    language?.takeIf { it.isNotBlank() && it != "und" }?.let { parts.add(it.uppercase()) }
    if (channelCount > 0) parts.add("${channelCount}ch")
    if (sampleRate > 0) parts.add("${sampleRate / 1000}kHz")
    if (width > 0 && height > 0) parts.add("${width}x${height}")
    sampleMimeType?.takeIf { it.isNotBlank() }?.let { parts.add(it.substringAfterLast('/')) }
    return if (parts.isEmpty()) "Track ${index + 1}" else parts.distinct().joinToString(" • ")
}
