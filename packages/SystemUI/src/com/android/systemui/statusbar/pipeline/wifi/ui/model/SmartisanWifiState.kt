/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.wifi.ui.model

import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import com.android.systemui.statusbar.pipeline.wifi.shared.model.WifiNetworkModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

/** Original R2 Wi-Fi presentation, independent of the modern signal-level field. */
data class SmartisanWifiState(
    val visible: Boolean = false,
    val connected: Boolean = false,
    val level: Int = 1,
    val validated: Boolean = false,
    val warning: Boolean = false,
    val usingMobileData: Boolean = false,
    val wifi6: Boolean = false,
    val activity: Activity = Activity.NONE,
    val description: String = "",
) {
    enum class Activity { NONE, IN, OUT, INOUT }

    companion object {
        @Suppress("DEPRECATION")
        fun originalLevel(rssi: Int, fallbackLevel: Int): Int =
            if (rssi == WifiInfo.INVALID_RSSI) {
                // Older simulation inputs supply only the modern level.
                (fallbackLevel + 1).coerceIn(1, 4)
            } else {
                (WifiManager.calculateSignalLevel(rssi, 4) + 1).coerceIn(1, 4)
            }

        fun fromInputs(
            enabled: Boolean,
            forceHidden: Boolean,
            hasDataCapabilities: Boolean,
            network: WifiNetworkModel,
            validated: Boolean,
            usingMobileData: Boolean,
            warning: Boolean,
            activity: DataActivityModel,
            connectedDescription: (Int) -> String,
            disconnectedDescription: String,
        ): SmartisanWifiState {
            if (!enabled || forceHidden || network is WifiNetworkModel.CarrierMerged) {
                return SmartisanWifiState()
            }
            if (network !is WifiNetworkModel.Active) {
                return SmartisanWifiState(
                    visible = !hasDataCapabilities,
                    description = disconnectedDescription,
                )
            }
            val level = originalLevel(network.rssi, network.level)
            val indicator = when {
                activity.hasActivityIn && activity.hasActivityOut -> Activity.INOUT
                activity.hasActivityIn -> Activity.IN
                activity.hasActivityOut -> Activity.OUT
                else -> Activity.NONE
            }
            return SmartisanWifiState(
                visible = true,
                connected = true,
                level = level,
                validated = validated,
                warning = warning,
                usingMobileData = usingMobileData,
                wifi6 = network.wifiStandard == ScanResult.WIFI_STANDARD_11AX,
                activity = indicator,
                description = connectedDescription(level),
            )
        }
    }
}

/** Re-entering or leaving the warning condition cancels the pending handover delay. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun Flow<Boolean>.delaySmartisanWifiWarning(): Flow<Boolean> =
    distinctUntilChanged().transformLatest { warning ->
        if (warning) delay(500)
        emit(warning)
    }
