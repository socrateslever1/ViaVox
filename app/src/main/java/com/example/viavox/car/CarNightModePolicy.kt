package com.example.viavox.car

/**
 * When the car map renders dark: whenever the host reports night mode, or
 * during local night hours (18:30-05:30) for hosts that never signal it.
 * Manaus sunset is around 18:00 year-round, so the window is fixed.
 */
internal object CarNightModePolicy {
    fun isDark(hostNightMode: Boolean, hour: Int, minute: Int): Boolean {
        if (hostNightMode) return true
        val minutes = hour * 60 + minute
        return minutes >= 18 * 60 + 30 || minutes < 5 * 60 + 30
    }
}
