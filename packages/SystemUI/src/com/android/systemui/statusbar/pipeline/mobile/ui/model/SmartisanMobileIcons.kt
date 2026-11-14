/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.model

import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.data.model.ResolvedNetworkType
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState.Activity
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState.Rat

/** Original TelephonyIcons tables. RAT overlays are assigned directly by the original controller. */
internal object SmartisanMobileIcons {
    private val signal = arrayOf(
        arrayOf(
            arrayOf(
                R.drawable.smartisan_original_stat_sys_signal_sim1_0,
                R.drawable.smartisan_original_stat_sys_signal_sim1_1,
                R.drawable.smartisan_original_stat_sys_signal_sim1_2,
                R.drawable.smartisan_original_stat_sys_signal_sim1_3,
                R.drawable.smartisan_original_stat_sys_signal_sim1_4,
                R.drawable.smartisan_original_stat_sys_signal_sim1_5,
            ),
            arrayOf(
                R.drawable.smartisan_original_stat_sys_signal_sim1_0_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim1_1_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim1_2_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim1_3_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim1_4_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim1_5_fully,
            ),
        ),
        arrayOf(
            arrayOf(
                R.drawable.smartisan_original_stat_sys_signal_sim2_0,
                R.drawable.smartisan_original_stat_sys_signal_sim2_1,
                R.drawable.smartisan_original_stat_sys_signal_sim2_2,
                R.drawable.smartisan_original_stat_sys_signal_sim2_3,
                R.drawable.smartisan_original_stat_sys_signal_sim2_4,
                R.drawable.smartisan_original_stat_sys_signal_sim2_5,
            ),
            arrayOf(
                R.drawable.smartisan_original_stat_sys_signal_sim2_0_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim2_1_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim2_2_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim2_3_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim2_4_fully,
                R.drawable.smartisan_original_stat_sys_signal_sim2_5_fully,
            ),
        ),
    )

    private val singleSignal = arrayOf(
        arrayOf(
            R.drawable.smartisan_original_stat_sys_signal_0,
            R.drawable.smartisan_original_stat_sys_signal_1,
            R.drawable.smartisan_original_stat_sys_signal_2,
            R.drawable.smartisan_original_stat_sys_signal_3,
            R.drawable.smartisan_original_stat_sys_signal_4,
            R.drawable.smartisan_original_stat_sys_signal_5,
        ),
        arrayOf(
            R.drawable.smartisan_original_stat_sys_signal_0_fully,
            R.drawable.smartisan_original_stat_sys_signal_1_fully,
            R.drawable.smartisan_original_stat_sys_signal_2_fully,
            R.drawable.smartisan_original_stat_sys_signal_3_fully,
            R.drawable.smartisan_original_stat_sys_signal_4_fully,
            R.drawable.smartisan_original_stat_sys_signal_5_fully,
        ),
    )

    private val coloredSignal = arrayOf(
        arrayOf(
            arrayOf(
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_0,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_1,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_2,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_3,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_4,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_5,
            ),
            arrayOf(
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_0_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_1_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_2_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_3_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_4_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim1_5_fully,
            ),
        ),
        arrayOf(
            arrayOf(
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_0,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_1,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_2,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_3,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_4,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_5,
            ),
            arrayOf(
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_0_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_1_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_2_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_3_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_4_fully,
                R.drawable.smartisan_original_colored_stat_sys_signal_sim2_5_fully,
            ),
        ),
    )

    private val singleColoredSignal = arrayOf(
        arrayOf(
            R.drawable.smartisan_original_colored_stat_sys_signal_0,
            R.drawable.smartisan_original_colored_stat_sys_signal_1,
            R.drawable.smartisan_original_colored_stat_sys_signal_2,
            R.drawable.smartisan_original_colored_stat_sys_signal_3,
            R.drawable.smartisan_original_colored_stat_sys_signal_4,
            R.drawable.smartisan_original_colored_stat_sys_signal_5,
        ),
        arrayOf(
            R.drawable.smartisan_original_colored_stat_sys_signal_0_fully,
            R.drawable.smartisan_original_colored_stat_sys_signal_1_fully,
            R.drawable.smartisan_original_colored_stat_sys_signal_2_fully,
            R.drawable.smartisan_original_colored_stat_sys_signal_3_fully,
            R.drawable.smartisan_original_colored_stat_sys_signal_4_fully,
            R.drawable.smartisan_original_colored_stat_sys_signal_5_fully,
        ),
    )

    private val activity = arrayOf(
        arrayOf(
            R.drawable.smartisan_original_stat_sys_signal_in,
            R.drawable.smartisan_original_stat_sys_signal_out,
            R.drawable.smartisan_original_stat_sys_signal_inout,
            R.drawable.smartisan_original_stat_sys_signal_inout_null,
        ),
        arrayOf(
            R.drawable.smartisan_original_stat_sys_roaming_signal_in,
            R.drawable.smartisan_original_stat_sys_roaming_signal_out,
            R.drawable.smartisan_original_stat_sys_roaming_signal_inout,
            R.drawable.smartisan_original_stat_sys_roaming_signal_inout_null,
        ),
    )

    fun resolveSignal(state: SmartisanMobileState, colored: Boolean): Int {
        val fully = if (state.validated && (colored || state.radio.inService)) 1 else 0
        val level = if (state.radio.inService) state.radio.level.coerceIn(0, 5) else 0
        val single = state.singleCard || state.slotIndex !in 0..1
        return if (single) {
            (if (colored) singleColoredSignal else singleSignal)[fully][level]
        } else {
            (if (colored) coloredSignal else signal)[state.slotIndex][fully][level]
        }
    }

    fun resolveActivity(state: SmartisanMobileState): Int {
        val index = when (state.activity) {
            Activity.IN -> 0
            Activity.OUT -> 1
            Activity.INOUT -> 2
            Activity.NONE -> 3
            Activity.HIDDEN -> return 0
        }
        return activity[if (state.roaming) 1 else 0][index]
    }

    fun resolveRat(rat: Rat): Int = when (rat) {
        Rat.NONE -> 0
        Rat.G -> R.drawable.smartisan_original_stat_sys_data_fully_connected_g
        Rat.E -> R.drawable.smartisan_original_stat_sys_data_fully_connected_e
        Rat.ONE_X -> R.drawable.smartisan_original_stat_sys_data_fully_connected_1x
        Rat.THREE_G -> R.drawable.smartisan_original_stat_sys_data_fully_connected_3g
        Rat.H -> R.drawable.smartisan_original_stat_sys_data_fully_connected_h
        Rat.H_PLUS -> R.drawable.smartisan_original_stat_sys_data_fully_connected_hp
        Rat.FOUR_G -> R.drawable.smartisan_original_stat_sys_data_fully_connected_4g
        Rat.FOUR_G_PLUS -> R.drawable.smartisan_original_stat_sys_data_fully_connected_4gp
        Rat.FIVE_G -> R.drawable.smartisan_original_stat_sys_data_fully_connected_5g
        Rat.ROAM -> R.drawable.smartisan_original_stat_sys_data_fully_connected_roam
    }

    // lookupKey comes from MobileMappings, before carrier branding and A15 visibility filtering.
    // NR NSA/advanced and LTE advanced-pro reuse the closest original 5G/4G+ glyph.
    fun networkType(type: ResolvedNetworkType): Rat = when (type.lookupKey) {
        "1" -> Rat.G
        "2" -> Rat.E
        "4", "7" -> Rat.ONE_X
        "3", "5", "6", "12", "14", "17" -> Rat.THREE_G
        "8", "9", "10" -> Rat.H
        "15" -> Rat.H_PLUS
        "13" -> Rat.FOUR_G
        "19", "139", "13_CA", "13_CA_Plus" -> Rat.FOUR_G_PLUS
        "20", "20_Plus" -> Rat.FIVE_G
        else -> Rat.NONE
    }
}
