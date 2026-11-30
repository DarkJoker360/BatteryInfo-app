/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package com.esposito.batteryinfo.utils

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.esposito.batteryinfo.R
import java.io.Closeable

enum class ThermalColorCategory {
    GOOD,
    CAUTION,
    HIGH
}

object ThermalUtils {

    fun observeThermalStatus(context: Context, onStatusChanged: (Int, String) -> Unit): Closeable {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Closeable {}
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            onStatusChanged(status, context.getString(statusLabelResource(status)))
        }

        powerManager.addThermalStatusListener(listener)
        onStatusChanged(
            powerManager.currentThermalStatus,
            context.getString(statusLabelResource(powerManager.currentThermalStatus))
        )

        return Closeable {
            powerManager.removeThermalStatusListener(listener)
        }
    }

    fun colorCategory(status: Int): ThermalColorCategory {
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE,
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalColorCategory.GOOD
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalColorCategory.CAUTION
            else -> ThermalColorCategory.HIGH
        }
    }

    private fun statusLabelResource(status: Int): Int {
        return when (status) {
            PowerManager.THERMAL_STATUS_NONE -> R.string.thermal_status_normal
            PowerManager.THERMAL_STATUS_LIGHT -> R.string.thermal_status_light
            PowerManager.THERMAL_STATUS_MODERATE -> R.string.thermal_status_moderate
            PowerManager.THERMAL_STATUS_SEVERE -> R.string.thermal_status_severe
            PowerManager.THERMAL_STATUS_CRITICAL -> R.string.thermal_status_critical
            PowerManager.THERMAL_STATUS_EMERGENCY -> R.string.thermal_status_emergency
            PowerManager.THERMAL_STATUS_SHUTDOWN -> R.string.thermal_status_shutdown
            else -> R.string.thermal_status_unavailable
        }
    }
}
