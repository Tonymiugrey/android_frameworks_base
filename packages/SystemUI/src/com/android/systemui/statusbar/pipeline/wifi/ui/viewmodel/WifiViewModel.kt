/*
 * Copyright (C) 2022 The Android Open Source Project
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

package com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel

import android.content.Context
import android.database.ContentObserver
import android.provider.Settings
import com.android.settingslib.AccessibilityContentDescriptions.WIFI_CONNECTION_STRENGTH
import com.android.settingslib.AccessibilityContentDescriptions.WIFI_NO_CONNECTION
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.shared.data.repository.SmartisanStatusBarDemoRepository
import com.android.systemui.statusbar.pipeline.wifi.ui.model.SmartisanWifiState
import com.android.systemui.statusbar.pipeline.wifi.ui.model.delaySmartisanWifiWarning
import com.android.systemui.utils.coroutines.flow.conflatedCallbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import com.android.systemui.Flags.statusBarStaticInoutIndicators
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.dagger.qualifiers.Application
import com.android.systemui.log.table.TableLogBuffer
import com.android.systemui.log.table.logDiffsForTable
import com.android.systemui.statusbar.pipeline.airplane.ui.viewmodel.AirplaneModeViewModel
import com.android.systemui.statusbar.pipeline.dagger.StatusBarPipelineModule.Companion.FIRST_MOBILE_SUB_SHOWING_NETWORK_TYPE_ICON
import com.android.systemui.statusbar.pipeline.dagger.WifiTableLog
import com.android.systemui.statusbar.pipeline.shared.ConnectivityConstants
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import com.android.systemui.statusbar.pipeline.wifi.domain.interactor.WifiInteractor
import com.android.systemui.statusbar.pipeline.wifi.shared.WifiConstants
import com.android.systemui.statusbar.pipeline.wifi.shared.model.WifiNetworkModel
import com.android.systemui.statusbar.pipeline.wifi.ui.model.WifiIcon
import java.util.function.Supplier
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Models the UI state for the status bar wifi icon.
 *
 * This is a singleton so that we don't have duplicate logs and should *not* be used directly to
 * control views. Instead, use an instance of [LocationBasedWifiViewModel]. See
 * [LocationBasedWifiViewModel.viewModelForLocation].
 */
@SysUISingleton
class WifiViewModel
@Inject
constructor(
    airplaneModeViewModel: AirplaneModeViewModel,
    // TODO(b/238425913): The wifi icon shouldn't need to consume mobile information. A
    //  container-level view model should do the work instead.
    @Named(FIRST_MOBILE_SUB_SHOWING_NETWORK_TYPE_ICON)
    shouldShowSignalSpacerProvider: Supplier<Flow<Boolean>>,
    connectivityConstants: ConnectivityConstants,
    private val context: Context,
    @WifiTableLog wifiTableLogBuffer: TableLogBuffer,
    interactor: WifiInteractor,
    @Application private val scope: CoroutineScope,
    wifiConstants: WifiConstants,
    private val demo: SmartisanStatusBarDemoRepository,
) : WifiViewModelCommon {
    override val smartisanWifiState: StateFlow<SmartisanWifiState> =
        if (context.resources.getBoolean(R.bool.config_smartisanStatusBar)) {
            createSmartisanState(interactor, connectivityConstants.hasDataCapabilities)
        } else {
            MutableStateFlow(SmartisanWifiState())
        }

    private fun readAvoidBadWifi(): Boolean =
        Settings.Global.getString(context.contentResolver, Settings.Global.NETWORK_AVOID_BAD_WIFI) == "1"

    private fun createSmartisanState(
        interactor: WifiInteractor,
        hasDataCapabilities: Boolean,
    ): StateFlow<SmartisanWifiState> {
        val avoidBadWifi = conflatedCallbackFlow {
            val resolver = context.contentResolver
            val observer = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(readAvoidBadWifi())
                }
            }
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.NETWORK_AVOID_BAD_WIFI), false, observer,
            )
            trySend(readAvoidBadWifi())
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.stateIn(scope, SharingStarted.Eagerly, readAvoidBadWifi())

        val delayedWarning = combine(
            interactor.isEnabled, interactor.isForceHidden, interactor.wifiNetwork,
            interactor.isUsingMobileData, avoidBadWifi,
        ) { enabled, hidden, network, mobile, avoid ->
            enabled && !hidden && network is WifiNetworkModel.Active && mobile && avoid
        }.delaySmartisanWifiWarning().stateIn(scope, SharingStarted.Eagerly, false)

        val policy = combine(
            interactor.defaultConnections, interactor.isUsingMobileData,
            avoidBadWifi, delayedWarning, demo.state,
        ) { connections, mobile, avoid, delayed, mode ->
            val usingMobile = if (mode.active) !mode.wifiVisible else mobile
            Triple(if (mode.active) mode.validated else connections.isValidated,
                usingMobile, delayed && usingMobile && avoid)
        }
        return combine(
            interactor.isEnabled, interactor.isForceHidden, interactor.wifiNetwork,
            interactor.activity, policy,
        ) { enabled, hidden, network, activity, currentPolicy ->
            val (validated, usingMobileData, warning) = currentPolicy
            SmartisanWifiState.fromInputs(
                enabled, hidden, hasDataCapabilities, network,
                validated, usingMobileData, warning, activity,
                { level -> context.getString(WIFI_CONNECTION_STRENGTH[level]) },
                context.getString(WIFI_NO_CONNECTION),
            )
        }.stateIn(scope, SharingStarted.Eagerly, SmartisanWifiState())
    }

    override val wifiIcon: StateFlow<WifiIcon> =
        combine(
                interactor.isEnabled,
                interactor.isDefault,
                interactor.isForceHidden,
                interactor.wifiNetwork,
            ) { isEnabled, isDefault, isForceHidden, wifiNetwork ->
                if (!isEnabled || isForceHidden || wifiNetwork is WifiNetworkModel.CarrierMerged) {
                    return@combine WifiIcon.Hidden
                }

                // Don't show any hotspot info in the status bar.
                val icon = WifiIcon.fromModel(wifiNetwork, context, showHotspotInfo = false)

                return@combine when {
                    isDefault -> icon
                    wifiConstants.alwaysShowIconIfEnabled -> icon
                    !connectivityConstants.hasDataCapabilities -> icon
                    // See b/272509965: Even if we have an active and validated wifi network, we
                    // don't want to show the icon if wifi isn't the default network.
                    else -> WifiIcon.Hidden
                }
            }
            .logDiffsForTable(
                wifiTableLogBuffer,
                columnPrefix = "",
                initialValue = WifiIcon.Hidden,
            )
            .stateIn(
                scope,
                started = SharingStarted.WhileSubscribed(),
                initialValue = WifiIcon.Hidden
            )

    /** The wifi activity status. Null if we shouldn't display the activity status. */
    private val activity: Flow<DataActivityModel?> =
        if (!connectivityConstants.shouldShowActivityConfig) {
                flowOf(null)
            } else {
                combine(interactor.activity, interactor.ssid) { activity, ssid ->
                    when (ssid) {
                        null -> null
                        else -> activity
                    }
                }
            }
            .stateIn(scope, started = SharingStarted.WhileSubscribed(), initialValue = null)

    override val isActivityInViewVisible: Flow<Boolean> =
        activity
            .map { it?.hasActivityIn ?: false }
            .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    override val isActivityOutViewVisible: Flow<Boolean> =
        activity
            .map { it?.hasActivityOut ?: false }
            .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    override val isActivityContainerVisible: Flow<Boolean> =
        if (statusBarStaticInoutIndicators()) {
                flowOf(connectivityConstants.shouldShowActivityConfig)
            } else {
                activity.map { it != null && (it.hasActivityIn || it.hasActivityOut) }
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(), false)

    // TODO(b/238425913): It isn't ideal for the wifi icon to need to know about whether the
    //  airplane icon is visible. Instead, we should have a parent StatusBarSystemIconsViewModel
    //  that appropriately knows about both icons and sets the padding appropriately.
    override val isAirplaneSpacerVisible: Flow<Boolean> =
        airplaneModeViewModel.isAirplaneModeIconVisible

    override val isSignalSpacerVisible: Flow<Boolean> = shouldShowSignalSpacerProvider.get()
}
