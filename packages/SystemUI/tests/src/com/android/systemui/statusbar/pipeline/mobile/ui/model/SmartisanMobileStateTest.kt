/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.model

import android.telephony.TelephonyManager
import com.android.systemui.res.R
import com.android.systemui.statusbar.pipeline.mobile.data.model.ResolvedNetworkType
import com.android.systemui.statusbar.pipeline.mobile.data.model.SubscriptionModel
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState.Activity
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState.Rat
import com.android.systemui.statusbar.pipeline.shared.data.model.DataActivityModel
import org.junit.Assert.*
import org.junit.Test

class SmartisanMobileStateTest {
    private fun state(
        radio: SmartisanMobileRadio = SmartisanMobileRadio(true, true, 4),
        type: Rat = Rat.FOUR_G,
        dataCard: Boolean = true,
        connected: Boolean = true,
        gsm: Boolean = true,
        sim: Int = TelephonyManager.SIM_STATE_READY,
        direction: DataActivityModel = DataActivityModel(false, false),
        roaming: Boolean = false,
        wifi: Boolean = false,
        mobile: Boolean = true,
        policy: SmartisanMobilePolicy = SmartisanMobilePolicy(),
    ) = SmartisanMobileState.fromInputs(radio, 1, false, true, type, dataCard,
        connected, gsm, sim, direction, roaming, wifi, mobile, policy)

    @Test fun retailKeepsRatButHidesNonRoamingActivity() {
        val state = state(direction = DataActivityModel(true, true))
        assertEquals(Rat.FOUR_G, state.rat)
        assertEquals(Activity.HIDDEN, state.activity)
        assertFalse(state.standaloneRoaming)
    }

    @Test fun roamingOverridesRatEvenOnNonDataSim() {
        val state = state(dataCard = false, roaming = true)
        assertEquals(Rat.ROAM, state.rat)
        assertEquals(Activity.HIDDEN, state.activity)
        assertEquals(R.drawable.smartisan_original_stat_sys_data_fully_connected_roam,
            SmartisanMobileIcons.resolveRat(state.rat))
    }

    @Test fun retailRoamingUsesOverlaidRAndActivity() {
        val state = state(roaming = true, direction = DataActivityModel(true, false))
        assertEquals(Activity.IN, state.activity)
        assertFalse(state.standaloneRoaming)
        assertEquals(R.drawable.smartisan_original_stat_sys_roaming_signal_in,
            SmartisanMobileIcons.resolveActivity(state))
    }

    @Test fun gsmIdleAndCdmaIdleUseDifferentLayers() {
        assertEquals(Activity.NONE, state(roaming = true).activity)
        assertEquals(Activity.HIDDEN, state(roaming = true, gsm = false).activity)
        assertEquals(Activity.NONE, state(roaming = true, gsm = false,
            policy = SmartisanMobilePolicy(ct = true)).activity)
    }

    @Test fun activityRequiresDataCardConnectionAndKnownRat() {
        assertEquals(Activity.HIDDEN, state(roaming = true, connected = false).activity)
        assertEquals(Activity.HIDDEN, state(roaming = true, dataCard = false).activity)
        assertEquals(Activity.HIDDEN, state(roaming = true, type = Rat.NONE).activity)
        assertEquals(Activity.HIDDEN, state(roaming = true,
            sim = TelephonyManager.SIM_STATE_PIN_REQUIRED).activity)
        assertEquals(Activity.NONE, state(roaming = true,
            sim = TelephonyManager.SIM_STATE_UNKNOWN).activity)
    }

    @Test fun carrierBuildShowsActivityWithWifiDisconnected() {
        for (policy in listOf(SmartisanMobilePolicy(ct = true), SmartisanMobilePolicy(cu = true),
            SmartisanMobilePolicy(cmcc = true), SmartisanMobilePolicy(cta = true))) {
            assertEquals(Activity.INOUT, state(direction = DataActivityModel(true, true),
                policy = policy).activity)
            assertEquals(Activity.HIDDEN, state(direction = DataActivityModel(true, true),
                wifi = true, policy = policy).activity)
        }
    }

    @Test fun ctRetainsRatAndSeparateRoamingAndPromotesLte() {
        val state = state(roaming = true, policy = SmartisanMobilePolicy(ct = true))
        assertEquals(Rat.FOUR_G_PLUS, state.rat)
        assertTrue(state.standaloneRoaming)
    }

    @Test fun wifiAndMobileRouteControlRatVisibility() {
        assertEquals(Rat.NONE, state(wifi = true, mobile = false).rat)
        assertEquals(Rat.FOUR_G, state(wifi = true, mobile = true).rat)
        assertEquals(Rat.ROAM, state(wifi = true, mobile = false, roaming = true).rat)
        assertEquals(Rat.NONE, state(wifi = true, mobile = true,
            policy = SmartisanMobilePolicy(ct = true)).rat)
        assertEquals(Rat.FOUR_G, state(wifi = true, mobile = false,
            policy = SmartisanMobilePolicy(cu = true)).rat)
    }

    @Test fun unavailableAndPlatformSignalsSuppressOriginalOverlays() {
        assertEquals(Rat.NONE, state(radio = SmartisanMobileRadio()).rat)
        val signal = SignalIconModel.Cellular(3, 6, false, true)
        val state = state(radio = SmartisanMobileRadio(true, true, 3, signal), roaming = true)
        assertSame(signal, state.radio.platformSignal)
        assertEquals(Rat.NONE, state.rat)
        assertEquals(Activity.HIDDEN, state.activity)
    }

    @Test fun singleCardUsesGenericEvenInSecondPhysicalSlot() {
        val state = state().copy(singleCard = true)
        assertEquals(R.drawable.smartisan_original_stat_sys_signal_4_fully,
            SmartisanMobileIcons.resolveSignal(state, false))
        assertEquals(R.drawable.smartisan_original_colored_stat_sys_signal_4_fully,
            SmartisanMobileIcons.resolveSignal(state, true))
    }

    @Test fun dualCardUsesPhysicalSlotAndClampsLevel() {
        val state = state()
        assertEquals(R.drawable.smartisan_original_stat_sys_signal_sim2_4_fully,
            SmartisanMobileIcons.resolveSignal(state, false))
        assertEquals(R.drawable.smartisan_original_stat_sys_signal_sim1_5_fully,
            SmartisanMobileIcons.resolveSignal(state.copy(slotIndex = 0,
                radio = state.radio.copy(level = 8)), false))
        assertEquals(R.drawable.smartisan_original_stat_sys_signal_4_fully,
            SmartisanMobileIcons.resolveSignal(state.copy(slotIndex = -1), false))
    }

    @Test fun noServiceUsesNullTableWhileColoredUsesCachedZeroAndValidation() {
        val state = state().copy(radio = SmartisanMobileRadio(true, false, 4))
        assertEquals(R.drawable.smartisan_original_stat_sys_signal_sim2_0,
            SmartisanMobileIcons.resolveSignal(state, false))
        assertEquals(R.drawable.smartisan_original_colored_stat_sys_signal_sim2_0_fully,
            SmartisanMobileIcons.resolveSignal(state, true))
        assertEquals(R.drawable.smartisan_original_colored_stat_sys_signal_sim2_0,
            SmartisanMobileIcons.resolveSignal(state.copy(validated = false), true))
    }

    @Test fun ratUsesOriginalFullyGlyphIndependentOfGlobalValidation() {
        assertEquals(R.drawable.smartisan_original_stat_sys_data_fully_connected_4g,
            SmartisanMobileIcons.resolveRat(state().copy(validated = false).rat))
    }

    @Test fun networkKeysPreserveOriginalRatAndModernOverrides() {
        val expected = mapOf("0" to Rat.NONE, "1" to Rat.G, "2" to Rat.E,
            "3" to Rat.THREE_G, "4" to Rat.ONE_X, "5" to Rat.THREE_G,
            "6" to Rat.THREE_G, "7" to Rat.ONE_X, "8" to Rat.H, "9" to Rat.H,
            "10" to Rat.H, "12" to Rat.THREE_G, "13" to Rat.FOUR_G,
            "14" to Rat.THREE_G, "15" to Rat.H_PLUS, "17" to Rat.THREE_G,
            "19" to Rat.FOUR_G_PLUS, "139" to Rat.FOUR_G_PLUS, "20" to Rat.FIVE_G,
            "13_CA" to Rat.FOUR_G_PLUS, "13_CA_Plus" to Rat.FOUR_G_PLUS,
            "20_Plus" to Rat.FIVE_G, "cwf" to Rat.NONE)
        expected.forEach { (key, rat) ->
            assertEquals(key, rat, SmartisanMobileIcons.networkType(
                ResolvedNetworkType.DefaultNetworkType(key)))
        }
    }

    @Test fun slotMetadataPreservesOldConstructorAndParticipatesInEquality() {
        val legacy = SubscriptionModel(1, false, false, null, "carrier", 0)
        assertEquals(-1, legacy.simSlotIndex)
        assertNotEquals(legacy, legacy.copy(simSlotIndex = 1))
    }
}
