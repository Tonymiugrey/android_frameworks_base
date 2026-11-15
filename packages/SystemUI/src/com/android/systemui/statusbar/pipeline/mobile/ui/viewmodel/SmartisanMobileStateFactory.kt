/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.SystemProperties
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.android.keyguard.KeyguardUpdateMonitor
import com.android.keyguard.KeyguardUpdateMonitorCallback
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.data.model.ResolvedNetworkType
import com.android.systemui.statusbar.pipeline.mobile.data.repository.MobileConnectionsRepository
import com.android.systemui.statusbar.pipeline.mobile.domain.interactor.MobileIconInteractor
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileIcons
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobilePolicy
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileRadio
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState
import com.android.systemui.statusbar.pipeline.mobile.ui.model.smoothSmartisanSignal
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import com.android.systemui.statusbar.pipeline.shared.data.repository.ConnectivityRepository
import com.android.systemui.statusbar.pipeline.shared.data.repository.SmartisanStatusBarDemoRepository
import com.android.systemui.util.kotlin.combine
import com.android.systemui.statusbar.pipeline.wifi.domain.interactor.WifiInteractor
import com.android.systemui.statusbar.pipeline.wifi.shared.model.WifiNetworkModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Original global network policy projected onto the existing per-subscription pipeline. */
@SysUISingleton
class SmartisanMobileStateFactory @Inject constructor(
    private val context: Context,
    private val connections: MobileConnectionsRepository,
    private val connectivity: ConnectivityRepository,
    private val wifi: WifiInteractor,
    private val keyguard: KeyguardUpdateMonitor,
    @Main private val handler: Handler,
    @Main private val mainDispatcher: CoroutineDispatcher,
    @Application private val applicationScope: CoroutineScope,
    private val demo: SmartisanStatusBarDemoRepository,
) {
    private val enabled = context.resources.getBoolean(R.bool.config_smartisanStatusBar)
    private val policy = SmartisanMobilePolicy(
        ct = context.resources.getBoolean(R.bool.config_smartisanMobileCt),
        cmcc = context.resources.getBoolean(R.bool.config_smartisanMobileCmcc),
        cu = context.resources.getBoolean(R.bool.config_smartisanMobileCu),
        cta = SystemProperties.getInt("persist.radio.cta.test.mode", 0) == 1,
    )
    private val simStatus = if (enabled) observeSimStatus() else MutableStateFlow(SimStatus())
    private val temporaryDds = if (enabled) observeTemporaryDds() else MutableStateFlow(false)

    private data class SimStatus(
        val bySlot: Map<Int, Int> = emptyMap(),
        val bySubscription: Map<Int, Int> = emptyMap(),
        val inCall: Boolean = false,
    )

    private data class Subscription(
        val present: Boolean,
        val slot: Int,
        val singleCard: Boolean,
        val simState: Int,
        val dataCard: Boolean,
    )

    private data class Connection(
        val type: ResolvedNetworkType,
        val roaming: Boolean,
        val dataConnected: Boolean,
        val isGsm: Boolean,
        val activity: DataActivityModel,
    )

    private data class Network(
        val validated: Boolean,
        val wifiConnected: Boolean,
        val usingMobileData: Boolean,
    )

    fun create(
        subId: Int,
        interactor: MobileIconInteractor,
        scope: CoroutineScope,
    ): StateFlow<SmartisanMobileState>? {
        if (!enabled) return null
        val repository = connections.getRepoForSubId(subId)
        val subscription = combine(connections.subscriptions, simStatus,
            connections.defaultDataSubId, connections.activeMobileDataSubscriptionId,
            temporaryDds, demo.state) { subscriptions, sims, defaultData, activeData, temporary, mode ->
            val model = subscriptions.firstOrNull { it.subscriptionId == subId }
            val slot = if (mode.active) subscriptions.indexOfFirst { it.subscriptionId == subId }
                else model?.simSlotIndex ?: SubscriptionManager.INVALID_SIM_SLOT_INDEX
            Subscription(
                present = model != null,
                slot = slot,
                singleCard = subscriptions.count { !it.isExclusivelyNonTerrestrial } <= 1,
                simState = if (mode.active) TelephonyManager.SIM_STATE_READY
                    else sims.bySlot[slot] ?: sims.bySubscription[subId]
                        ?: TelephonyManager.SIM_STATE_UNKNOWN,
                // Active data also covers modern automatic/opportunistic handovers.
                dataCard = subId == defaultData || subId == activeData ||
                    (temporary && sims.inCall) || policy.cmcc,
            )
        }
        val connection = combine(repository.resolvedNetworkType, interactor.isRoaming,
            interactor.isDataConnected, repository.isGsm, interactor.activity) {
                type, roaming, connected, gsm, activity ->
            Connection(type, roaming, connected, gsm, activity)
        }
        val network = combine(connectivity.defaultConnections, wifi.wifiNetwork,
            connectivity.isUsingMobileData) { defaults, wifiNetwork, usingMobile ->
            Network(defaults.isValidated, wifiNetwork is WifiNetworkModel.Active, usingMobile)
        }
        val radio = combine(interactor.signalLevelIcon, interactor.isInService,
            subscription, connection) { icon, inService, sim, data ->
            val platform = when {
                icon is SignalIconModel.Satellite -> icon
                icon is SignalIconModel.Cellular && icon.carrierNetworkChange -> icon
                data.type is ResolvedNetworkType.CarrierMergedNetworkType -> icon
                else -> null
            }
            val simAllowsSignal = sim.simState == TelephonyManager.SIM_STATE_READY ||
                sim.simState == TelephonyManager.SIM_STATE_PIN_REQUIRED ||
                sim.simState == TelephonyManager.SIM_STATE_PUK_REQUIRED
            SmartisanMobileRadio(
                available = sim.present && (simAllowsSignal || platform != null),
                inService = inService,
                level = if (inService || platform != null) icon.level.coerceIn(0, 5) else 0,
                platformSignal = platform,
            )
        }.smoothSmartisanSignal {
            SystemProperties.getInt("persist.vendor.sigopt.enable", 1) == 1
        }
        return combine(radio, subscription, connection, network, demo.state) {
                signal, sim, data, net, mode ->
            SmartisanMobileState.fromInputs(
                radio = signal,
                slotIndex = sim.slot,
                singleCard = sim.singleCard,
                validated = if (mode.active) mode.validated else net.validated,
                networkType = SmartisanMobileIcons.networkType(data.type),
                dataCard = sim.dataCard,
                dataConnected = data.dataConnected,
                isGsm = data.isGsm,
                simState = sim.simState,
                activity = data.activity,
                roaming = data.roaming,
                wifiConnected = net.wifiConnected,
                usingMobileData = if (mode.active) !mode.wifiVisible else net.usingMobileData,
                policy = policy,
            )
        }.stateIn(scope, SharingStarted.Eagerly, SmartisanMobileState())
    }

    private fun observeSimStatus(): StateFlow<SimStatus> = callbackFlow {
        val slots = mutableMapOf<Int, Int>()
        val subscriptions = mutableMapOf<Int, Int>()
        var inCall = false
        fun publish() { trySend(SimStatus(slots.toMap(), subscriptions.toMap(), inCall)) }
        val callback = object : KeyguardUpdateMonitorCallback() {
            override fun onSimStateChanged(subId: Int, slotId: Int, simState: Int) {
                if (slotId >= 0) slots[slotId] = simState
                if (SubscriptionManager.isValidSubscriptionId(subId)) {
                    if (simState == TelephonyManager.SIM_STATE_ABSENT) subscriptions.remove(subId)
                    else subscriptions[subId] = simState
                }
                publish()
            }
            override fun onRefreshCarrierInfo() {
                // Subscription refresh can replay an invalidated record after READY for its slot.
                // Reconcile with the monitor's final snapshot after that refresh completes.
                slots.clear()
                subscriptions.clear()
                for (info in keyguard.getSubscriptionInfo(false)) {
                    val state = keyguard.getSimState(info.subscriptionId)
                    slots[info.simSlotIndex] = state
                    subscriptions[info.subscriptionId] = state
                }
                publish()
            }
            override fun onPhoneStateChanged(phoneState: Int) {
                inCall = phoneState != TelephonyManager.CALL_STATE_IDLE
                publish()
            }
        }
        keyguard.registerCallback(callback)
        publish()
        awaitClose { keyguard.removeCallback(callback) }
    }.flowOn(mainDispatcher).stateIn(applicationScope, SharingStarted.Eagerly, SimStatus())

    private fun observeTemporaryDds(): StateFlow<Boolean> = callbackFlow {
        fun publish() { trySend(Settings.Global.getInt(context.contentResolver, "temp_switch_dds", 0) == 1) }
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) { publish() }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor("temp_switch_dds"), true, observer)
        publish()
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.stateIn(applicationScope, SharingStarted.Eagerly, false)
}
