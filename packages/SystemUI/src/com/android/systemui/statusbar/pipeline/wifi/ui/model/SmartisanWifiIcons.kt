/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.pipeline.wifi.ui.model

import android.annotation.DrawableRes
import com.android.systemui.res.R

/** Resolves the immutable R2 Wi-Fi state to the original monochrome or full-color artwork. */
internal object SmartisanWifiIcons {
    private val normalValidated =
        intArrayOf(
            0,
            R.drawable.smartisan_original_stat_sys_wifi_signal_1_fully,
            R.drawable.smartisan_original_stat_sys_wifi_signal_2_fully,
            R.drawable.smartisan_original_stat_sys_wifi_signal_3_fully,
            R.drawable.smartisan_original_stat_sys_wifi_signal_4_fully,
        )
    private val normalUnvalidated =
        intArrayOf(
            0,
            R.drawable.smartisan_original_stat_sys_wifi_signal_1,
            R.drawable.smartisan_original_stat_sys_wifi_signal_2,
            R.drawable.smartisan_original_stat_sys_wifi_signal_3,
            R.drawable.smartisan_original_stat_sys_wifi_signal_4,
        )
    private val coloredValidated =
        intArrayOf(
            0,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_1_fully,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_2_fully,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_3_fully,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_4_fully,
        )
    private val coloredUnvalidated =
        intArrayOf(
            0,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_1,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_2,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_3,
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_4,
        )

    @DrawableRes
    fun resolveSignal(state: SmartisanWifiState, colorIcon: Boolean): Int {
        if (!state.connected) return R.drawable.smartisan_original_stat_sys_wifi_signal_null
        if (state.warning || (colorIcon && state.usingMobileData)) {
            return if (colorIcon) {
                R.drawable.smartisan_original_colored_stat_sys_wifi_signal_warning
            } else {
                R.drawable.smartisan_original_stat_sys_wifi_signal_warning
            }
        }

        val level =
            state.level.coerceIn(1, 4)
        return when {
            colorIcon && state.validated ->
                coloredValidated[level]
            colorIcon -> coloredUnvalidated[level]
            state.validated -> normalValidated[level]
            else -> normalUnvalidated[level]
        }
    }

    @DrawableRes
    fun resolveWifi6(colorIcon: Boolean): Int =
        if (colorIcon) {
            R.drawable.smartisan_original_colored_stat_sys_wifi_signal_wifi6
        } else {
            R.drawable.smartisan_original_stat_sys_wifi_signal_wifi6
        }

    @DrawableRes
    fun resolveActivity(activity: SmartisanWifiState.Activity): Int =
        when (activity) {
            SmartisanWifiState.Activity.NONE -> R.drawable.smartisan_original_stat_sys_wifi_inout_null
            SmartisanWifiState.Activity.IN -> R.drawable.smartisan_original_stat_sys_wifi_in
            SmartisanWifiState.Activity.OUT -> R.drawable.smartisan_original_stat_sys_wifi_out
            SmartisanWifiState.Activity.INOUT -> R.drawable.smartisan_original_stat_sys_wifi_inout
        }
}
