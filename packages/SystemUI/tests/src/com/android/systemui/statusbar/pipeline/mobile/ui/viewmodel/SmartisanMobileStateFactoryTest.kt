/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel

import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.testing.AndroidTestingRunner
import android.testing.TestableLooper.RunWithLooper
import androidx.test.filters.SmallTest
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.keyguard.KeyguardUpdateMonitorCallback
import com.android.systemui.SysuiTestCase
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.statusbar.pipeline.mobile.data.repository.demo.DemoMobileConnectionRepository
import com.android.systemui.statusbar.pipeline.shared.data.repository.SmartisanStatusBarDemoRepository
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.data.model.ResolvedNetworkType
import com.android.systemui.statusbar.pipeline.mobile.data.model.SubscriptionModel
import com.android.systemui.statusbar.pipeline.mobile.data.repository.MobileConnectionRepository
import com.android.systemui.statusbar.pipeline.mobile.data.repository.MobileConnectionsRepository
import com.android.systemui.statusbar.pipeline.mobile.domain.interactor.MobileIconInteractor
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState.Rat
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import com.android.systemui.statusbar.pipeline.shared.data.model.DefaultConnectionModel
import com.android.systemui.statusbar.pipeline.shared.data.repository.ConnectivityRepository
import com.android.systemui.statusbar.pipeline.wifi.domain.interactor.WifiInteractor
import com.android.systemui.statusbar.pipeline.wifi.shared.model.WifiNetworkModel
import com.android.systemui.util.mockito.mock
import com.android.systemui.util.mockito.whenever
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.verify
import org.mockito.Mockito.never

@SmallTest
@RunWith(AndroidTestingRunner::class)
@RunWithLooper(setAsMainLooper = true)
@OptIn(ExperimentalCoroutinesApi::class)
class SmartisanMobileStateFactoryTest : SysuiTestCase() {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val connections = mock<MobileConnectionsRepository>()
    private val repository = mock<MobileConnectionRepository>()
    private val interactor = mock<MobileIconInteractor>()
    private val connectivity = mock<ConnectivityRepository>()
    private val wifi = mock<WifiInteractor>()
    private val keyguard = mock<KeyguardUpdateMonitor>()
    private val demo = mock<SmartisanStatusBarDemoRepository>()
    private val demoState = MutableStateFlow(SmartisanStatusBarDemoRepository.State())
    private val wifiNetwork = MutableStateFlow<WifiNetworkModel>(WifiNetworkModel.Inactive())
    private val subscriptions = MutableStateFlow(listOf(subscription(1, 1)))
    private val defaultData = MutableStateFlow(1)
    private val activeData = MutableStateFlow<Int?>(1)
    private val roaming = MutableStateFlow(false)
    private lateinit var callback: KeyguardUpdateMonitorCallback

    private fun subscription(id: Int, slot: Int) = SubscriptionModel(
        id, carrierName = "carrier", profileClass = 0, simSlotIndex = slot)

    @Before fun setUp() {
        context.orCreateTestableResources.addOverride(R.bool.config_smartisanStatusBar, true)
        for (id in intArrayOf(R.bool.config_smartisanMobileCt, R.bool.config_smartisanMobileCu,
            R.bool.config_smartisanMobileCmcc)) {
            context.orCreateTestableResources.addOverride(id, false)
        }
        whenever(demo.state).thenReturn(demoState)
        whenever(connections.subscriptions).thenReturn(subscriptions)
        whenever(connections.defaultDataSubId).thenReturn(defaultData)
        whenever(connections.activeMobileDataSubscriptionId).thenReturn(activeData)
        whenever(connections.getRepoForSubId(1)).thenReturn(repository)
        whenever(repository.resolvedNetworkType).thenReturn(MutableStateFlow(
            ResolvedNetworkType.DefaultNetworkType("13")))
        whenever(repository.isGsm).thenReturn(MutableStateFlow(true))
        whenever(interactor.isRoaming).thenReturn(roaming)
        whenever(interactor.isDataConnected).thenReturn(MutableStateFlow(true))
        whenever(interactor.isInService).thenReturn(MutableStateFlow(true))
        whenever(interactor.activity).thenReturn(MutableStateFlow(DataActivityModel(false, false)))
        whenever(interactor.signalLevelIcon).thenReturn(MutableStateFlow(
            SignalIconModel.Cellular(4, 6, false, false)))
        whenever(connectivity.defaultConnections).thenReturn(MutableStateFlow(
            DefaultConnectionModel(isValidated = true)))
        whenever(connectivity.isUsingMobileData).thenReturn(MutableStateFlow(true))
        whenever(wifi.wifiNetwork).thenReturn(wifiNetwork)
        doAnswer {
            callback = it.getArgument(0)
            callback.onSimStateChanged(1, 1, TelephonyManager.SIM_STATE_READY)
            null
        }.`when`(keyguard).registerCallback(any(KeyguardUpdateMonitorCallback::class.java))
    }

    private fun factory() = SmartisanMobileStateFactory(context, connections, connectivity,
        wifi, keyguard, Handler(Looper.getMainLooper()), dispatcher, scope.backgroundScope, demo)

    @Test fun slotCallbacksSingleCardAndRemovalReachState() = scope.runTest {
        val states = requireNotNull(factory().create(1, interactor, backgroundScope))
        runCurrent()
        assertTrue(states.value.radio.available)
        assertTrue(states.value.singleCard)
        assertEquals(1, states.value.slotIndex)
        subscriptions.value = listOf(subscription(1, 1), subscription(2, 0))
        runCurrent()
        assertFalse(states.value.singleCard)
        callback.onSimStateChanged(1, 1, TelephonyManager.SIM_STATE_PIN_REQUIRED)
        runCurrent()
        assertTrue(states.value.radio.available)
        callback.onSimStateChanged(1, 1, TelephonyManager.SIM_STATE_ABSENT)
        runCurrent()
        assertFalse(states.value.radio.available)
        subscriptions.value = emptyList()
        runCurrent()
        assertFalse(states.value.radio.available)
    }

    @Test fun subscriptionRefreshRepairsInvalidatedBootRecordForSameSlot() = scope.runTest {
        val info = mock<SubscriptionInfo>()
        whenever(info.subscriptionId).thenReturn(1)
        whenever(info.simSlotIndex).thenReturn(1)
        whenever(keyguard.getSubscriptionInfo(false)).thenReturn(listOf(info))
        whenever(keyguard.getSimState(1)).thenReturn(TelephonyManager.SIM_STATE_READY)
        val states = requireNotNull(factory().create(1, interactor, backgroundScope))
        runCurrent()
        assertTrue(states.value.radio.available)
        // Keyguard removes the old invalid-subscription record after refreshing the valid one.
        callback.onSimStateChanged(SubscriptionManager.INVALID_SUBSCRIPTION_ID, 1,
            TelephonyManager.SIM_STATE_NOT_READY)
        runCurrent()
        assertFalse(states.value.radio.available)
        callback.onRefreshCarrierInfo()
        runCurrent()
        assertTrue(states.value.radio.available)
        whenever(keyguard.getSubscriptionInfo(false)).thenReturn(emptyList())
        callback.onRefreshCarrierInfo()
        runCurrent()
        assertFalse(states.value.radio.available)
    }

    @Test fun activeDataHandoverAndNonDataRoamingReachState() = scope.runTest {
        val states = requireNotNull(factory().create(1, interactor, backgroundScope))
        runCurrent()
        assertEquals(Rat.FOUR_G, states.value.rat)
        defaultData.value = 2
        runCurrent()
        assertEquals(Rat.FOUR_G, states.value.rat)
        activeData.value = 2
        runCurrent()
        assertEquals(Rat.NONE, states.value.rat)
        roaming.value = true
        runCurrent()
        assertEquals(Rat.ROAM, states.value.rat)
    }

    @Test fun demoSimAndValidationAreIndependentOfPhysicalSim() = scope.runTest {
        subscriptions.value = listOf(subscription(1001, -1))
        defaultData.value = 1001
        activeData.value = 1001
        whenever(connections.getRepoForSubId(1001)).thenReturn(repository)
        val states = requireNotNull(factory().create(1001, interactor, backgroundScope))
        runCurrent()
        assertFalse(states.value.radio.available)
        demoState.value = SmartisanStatusBarDemoRepository.State(active = true)
        runCurrent()
        assertTrue(states.value.radio.available)
        assertEquals(0, states.value.slotIndex)
        assertEquals(Rat.FOUR_G, states.value.rat)
        callback.onSimStateChanged(1, 1, TelephonyManager.SIM_STATE_ABSENT)
        runCurrent()
        assertTrue(states.value.radio.available)
        wifiNetwork.value = WifiNetworkModel.Active.of(level = 3, ssid = "Demo")
        demoState.value = SmartisanStatusBarDemoRepository.State(
            active = true, validated = false, wifiVisible = true)
        runCurrent()
        assertFalse(states.value.validated)
        assertEquals(Rat.NONE, states.value.rat)
        demoState.value = SmartisanStatusBarDemoRepository.State()
        runCurrent()
        assertFalse(states.value.radio.available)
    }

    @Test fun nativeDemoRepositoryKeepsSixLevelsAndPlatformDefaultKeepsFive() = scope.runTest {
        val native = DemoMobileConnectionRepository(1001, mock<TableLogBuffer>(),
            backgroundScope, useSmartisanLevels = true)
        val platform = DemoMobileConnectionRepository(1002, mock<TableLogBuffer>(), backgroundScope)
        assertEquals(6, native.numberOfLevels.first())
        assertEquals(5, platform.numberOfLevels.first())
    }

    @Test fun disabledNativePathDoesNotRegisterGlobalObservers() = scope.runTest {
        context.orCreateTestableResources.addOverride(R.bool.config_smartisanStatusBar, false)
        assertNull(factory().create(1, interactor, backgroundScope))
        runCurrent()
        verify(keyguard, never()).registerCallback(any(KeyguardUpdateMonitorCallback::class.java))
    }
}
