// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.core

import java.util.Locale

/** Unit and platform-independent calculations for installer progress. */
enum class ProgressUnit(val id: String) {
    ITEMS("items"),
    BYTES("bytes");

    companion object {
        fun from(id: String?): ProgressUnit = entries.firstOrNull { it.id == id } ?: ITEMS
    }
}

object ProgressMetrics {
    /** A locale-independent, human-readable byte count. */
    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0)
        val kb = 1024.0
        val mb = kb * 1024
        val gb = mb * 1024
        return when {
            value < kb -> "$value B"
            value < mb -> String.format(Locale.US, "%.0f KB", value / kb)
            value < gb -> String.format(Locale.US, "%.1f MB", value / mb)
            else -> String.format(Locale.US, "%.2f GB", value / gb)
        }
    }

    /** Progress percentage, or null when there is no useful total. */
    fun percentOf(done: Int, total: Int): Int? {
        if (total <= 0 || done < 0) return null
        return ((done.toLong().coerceAtMost(total.toLong()) * 100) / total).toInt()
    }
}
