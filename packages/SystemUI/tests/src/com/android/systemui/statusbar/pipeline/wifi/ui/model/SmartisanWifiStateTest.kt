/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.wifi.ui.model

import android.net.wifi.ScanResult
import com.android.systemui.res.R
import com.android.systemui.common.shared.model.ContentDescription
import com.android.systemui.statusbar.pipeline.wifi.ui.WifiUiAdapter
import com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.WifiViewModelCommon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import com.android.systemui.statusbar.pipeline.wifi.shared.model.WifiNetworkModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SmartisanWifiStateTest {
    private fun state(
        network: WifiNetworkModel = WifiNetworkModel.Active.of(level = 2, rssi = -71),
        enabled: Boolean = true,
        hidden: Boolean = false,
        hasData: Boolean = true,
    ) = SmartisanWifiState.fromInputs(
        enabled, hidden, hasData, network, false, true, false,
        DataActivityModel(true, true), { level -> "level $level" }, "disconnected",
    )

    private fun model(
        native: MutableStateFlow<SmartisanWifiState>,
        legacy: MutableStateFlow<WifiIcon>,
    ) = object : WifiViewModelCommon {
        override val smartisanWifiState = native
        override val wifiIcon = legacy
        override val isActivityInViewVisible = flowOf(false)
        override val isActivityOutViewVisible = flowOf(false)
        override val isActivityContainerVisible = flowOf(false)
        override val isAirplaneSpacerVisible = flowOf(false)
        override val isSignalSpacerVisible = flowOf(false)
    }

    @Test
    fun coldStartCreatesNativeIconWhenLegacyPolicyHidesWifi() = runTest {
        val native = MutableStateFlow(SmartisanWifiState(visible = true, connected = true))
        val legacy = MutableStateFlow<WifiIcon>(WifiIcon.Hidden)
        val model = model(native, legacy)
        assertTrue(WifiUiAdapter.iconVisibility(model, true).first())
        assertFalse(WifiUiAdapter.iconVisibility(model, false).first())
        native.value = SmartisanWifiState()
        legacy.value = WifiIcon.Visible(R.drawable.smartisan_original_stat_sys_wifi_signal_2,
            ContentDescription.Loaded("wifi"))
        assertFalse(WifiUiAdapter.iconVisibility(model, true).first())
        assertTrue(WifiUiAdapter.iconVisibility(model, false).first())
    }

    @Test
    fun signalUpdatesDoNotRepeatedlyRequestNativeSlotCreation() = runTest {
        val native = MutableStateFlow(SmartisanWifiState())
        val model = model(native, MutableStateFlow<WifiIcon>(WifiIcon.Hidden))
        val observed = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            WifiUiAdapter.iconVisibility(model, true).collect { observed.add(it) }
        }
        native.value = SmartisanWifiState(visible = true, connected = true, level = 1)
        runCurrent()
        native.value = native.value.copy(level = 4)
        runCurrent()
        assertEquals(listOf(false, true), observed)
        native.value = SmartisanWifiState()
        runCurrent()
        assertEquals(listOf(false, true, false), observed)
    }

    @Test
    fun originalRssiThresholdsAndLegacyFallback() {
        val points = mapOf(-130 to 1, -100 to 1, -86 to 1, -85 to 2,
            -71 to 2, -70 to 3, -56 to 3, -55 to 4, -20 to 4)
        points.forEach { (rssi, expected) ->
            assertEquals(expected, SmartisanWifiState.originalLevel(rssi, 0))
        }
        assertEquals(4, SmartisanWifiState.originalLevel(-127, 4))
        assertEquals(1, SmartisanWifiState.originalLevel(-127, -1))
    }

    @Test
    fun visibilityUsesConnectionAndDeviceCapabilities() {
        assertTrue(state().visible)
        assertFalse(state(enabled = false).visible)
        assertFalse(state(hidden = true).visible)
        assertFalse(state(network = WifiNetworkModel.Inactive()).visible)
        assertTrue(state(network = WifiNetworkModel.Inactive(), hasData = false).visible)
        assertFalse(state(network = WifiNetworkModel.CarrierMerged.of(1, 2)).visible)
    }

    @Test
    fun connectionStandardAndGlobalValidationDrivePresentation() {
        val network = WifiNetworkModel.Active.of(
            isValidated = true, level = 2, rssi = -70,
            wifiStandard = ScanResult.WIFI_STANDARD_11AX,
        )
        val actual = state(network)
        assertTrue(actual.wifi6)
        assertFalse(actual.validated)
        assertEquals(3, actual.level)
        assertEquals("level 3", actual.description)
        assertEquals(SmartisanWifiState.Activity.INOUT, actual.activity)
        assertFalse(state(network = WifiNetworkModel.Active.of(level = 4)).wifi6)
    }

    @Test
    fun coloredMobileFallbackMatchesOriginalIndependentPath() {
        val state = SmartisanWifiState(visible = true, connected = true, level = 2,
            usingMobileData = true)
        assertEquals(R.drawable.smartisan_original_colored_stat_sys_wifi_signal_warning,
            SmartisanWifiIcons.resolveSignal(state, true))
        assertEquals(R.drawable.smartisan_original_stat_sys_wifi_signal_2,
            SmartisanWifiIcons.resolveSignal(state, false))
        assertEquals(R.drawable.smartisan_original_stat_sys_wifi_signal_warning,
            SmartisanWifiIcons.resolveSignal(state.copy(warning = true), false))
        assertEquals(R.drawable.smartisan_original_stat_sys_wifi_signal_null,
            SmartisanWifiIcons.resolveSignal(SmartisanWifiState(), true))
        assertEquals(R.drawable.smartisan_original_colored_stat_sys_wifi_signal_wifi6,
            SmartisanWifiIcons.resolveWifi6(true))
        assertEquals(R.drawable.smartisan_original_stat_sys_wifi_inout,
            SmartisanWifiIcons.resolveActivity(SmartisanWifiState.Activity.INOUT))
    }

    @Test
    fun warningEntersAfterFiveHundredMilliseconds() = runTest {
        val input = MutableStateFlow(false)
        val observed = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.delaySmartisanWifiWarning().collect { observed.add(it) }
        }
        runCurrent()
        input.value = true
        runCurrent()
        advanceTimeBy(499)
        runCurrent()
        assertEquals(false, observed.last())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(true, observed.last())
    }

    @Test
    fun warningExitCancelsPendingEntryAndClearsAnActiveWarning() = runTest {
        val input = MutableStateFlow(false)
        val observed = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.delaySmartisanWifiWarning().collect { observed.add(it) }
        }
        runCurrent()
        input.value = true
        runCurrent()
        advanceTimeBy(250)
        input.value = false
        runCurrent()
        advanceTimeBy(1000)
        runCurrent()
        assertFalse(observed.contains(true))
        input.value = true
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        assertTrue(observed.last())
        input.value = false
        runCurrent()
        assertFalse(observed.last())
    }

    @Test
    fun repeatedTrueDoesNotRestartTheHandoverDelay() = runTest {
        val input = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
        val observed = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            input.delaySmartisanWifiWarning().collect { observed.add(it) }
        }
        input.emit(false)
        runCurrent()
        input.emit(true)
        runCurrent()
        advanceTimeBy(250)
        input.emit(true)
        runCurrent()
        advanceTimeBy(250)
        runCurrent()
        assertTrue(observed.last())
    }
}
