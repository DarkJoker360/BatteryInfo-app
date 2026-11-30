/*
 * SPDX-FileCopyrightText: 2025 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package com.esposito.batteryinfo.ui.models

enum class BatteryDetailValueTone {
    DEFAULT,
    GOOD,
    CAUTION,
    ERROR
}

data class BatteryDetailItem(
    val title: String,
    val value: String,
    val iconRes: Int,
    val unit: String = "",
    val valueTone: BatteryDetailValueTone = BatteryDetailValueTone.DEFAULT
) {
    fun getFormattedValue(): String {
        return if (unit.isNotEmpty()) {
            "$value $unit"
        } else {
            value
        }
    }
}
