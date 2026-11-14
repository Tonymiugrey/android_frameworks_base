/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.model

import android.telephony.TelephonyManager
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel

/** Original fixed layers for one subscription. Platform-only signal states retain their icon. */
data class SmartisanMobileRadio(
    val available: Boolean = false,
    val inService: Boolean = false,
    val level: Int = 0,
    val platformSignal: SignalIconModel? = null,
)

data class SmartisanMobilePolicy(
    val ct: Boolean = false,
    val cmcc: Boolean = false,
    val cu: Boolean = false,
    val cta: Boolean = false,
) {
    val carrierBuild: Boolean get() = ct || cmcc || cu || cta
}

data class SmartisanMobileState(
    val radio: SmartisanMobileRadio = SmartisanMobileRadio(),
    val slotIndex: Int = -1,
    val singleCard: Boolean = true,
    val validated: Boolean = false,
    val rat: Rat = Rat.NONE,
    val activity: Activity = Activity.HIDDEN,
    val roaming: Boolean = false,
    val standaloneRoaming: Boolean = false,
) {
    enum class Rat { NONE, G, E, ONE_X, THREE_G, H, H_PLUS, FOUR_G, FOUR_G_PLUS, FIVE_G, ROAM }
    enum class Activity { HIDDEN, NONE, IN, OUT, INOUT }

    companion object {
        fun fromInputs(
            radio: SmartisanMobileRadio,
            slotIndex: Int,
            singleCard: Boolean,
            validated: Boolean,
            networkType: Rat,
            dataCard: Boolean,
            dataConnected: Boolean,
            isGsm: Boolean,
            simState: Int,
            activity: DataActivityModel,
            roaming: Boolean,
            wifiConnected: Boolean,
            usingMobileData: Boolean,
            policy: SmartisanMobilePolicy,
        ): SmartisanMobileState {
            if (!radio.available || radio.platformSignal != null) {
                return SmartisanMobileState(radio, slotIndex, singleCard, validated)
            }
            val isRoaming = roaming
            val selectedRat = when {
                isRoaming && !policy.ct -> Rat.ROAM
                !dataCard -> Rat.NONE
                policy.ct && networkType == Rat.FOUR_G -> Rat.FOUR_G_PLUS
                else -> networkType
            }
            val showRat = if (policy.ct) {
                isRoaming || !wifiConnected
            } else if (!policy.carrierBuild) {
                isRoaming || !wifiConnected || usingMobileData
            } else {
                true
            }
            val simAllowsData = !isGsm || simState == TelephonyManager.SIM_STATE_READY ||
                simState == TelephonyManager.SIM_STATE_UNKNOWN
            val direction = when {
                !dataCard || !dataConnected || !simAllowsData || networkType == Rat.NONE -> Activity.HIDDEN
                activity.hasActivityIn && activity.hasActivityOut -> Activity.INOUT
                activity.hasActivityIn -> Activity.IN
                activity.hasActivityOut -> Activity.OUT
                !isGsm && !policy.ct -> Activity.HIDDEN
                else -> Activity.NONE
            }
            val showActivity = if (policy.carrierBuild) {
                !wifiConnected && (isRoaming || direction != Activity.HIDDEN)
            } else {
                isRoaming
            }
            return SmartisanMobileState(
                radio = radio,
                slotIndex = slotIndex,
                singleCard = singleCard,
                validated = validated,
                rat = if (showRat) selectedRat else Rat.NONE,
                activity = if (showActivity) direction else Activity.HIDDEN,
                roaming = isRoaming,
                standaloneRoaming = policy.ct && isRoaming,
            )
        }
    }
}
