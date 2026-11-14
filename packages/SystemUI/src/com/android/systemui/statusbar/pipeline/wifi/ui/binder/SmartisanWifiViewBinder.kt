/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.wifi.ui.binder

import android.content.res.ColorStateList
import android.os.SystemProperties
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.res.R
import com.android.systemui.statusbar.StatusBarIconView
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewBinding
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewVisibilityHelper
import com.android.systemui.statusbar.pipeline.wifi.ui.model.SmartisanWifiIcons
import com.android.systemui.statusbar.pipeline.wifi.ui.model.SmartisanWifiState
import com.android.systemui.statusbar.pipeline.wifi.ui.view.ModernStatusBarWifiView
import com.android.systemui.statusbar.pipeline.wifi.ui.viewmodel.LocationBasedWifiViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/** Binds the original fixed layers while retaining Android 15 icon overflow and lifecycle. */
@OptIn(InternalCoroutinesApi::class)
internal object SmartisanWifiViewBinder {
    fun bind(view: ViewGroup, model: LocationBasedWifiViewModel): ModernStatusBarViewBinding {
        val wifiView = view as ModernStatusBarWifiView
        val group = view.requireViewById<ViewGroup>(R.id.wifi_group)
        val signal = view.requireViewById<ImageView>(R.id.wifi_signal)
        val activity = view.requireViewById<ImageView>(R.id.smartisan_wifi_activity)
        val six = view.requireViewById<ImageView>(R.id.smartisan_wifi_six)
        val dot = view.requireViewById<StatusBarIconView>(R.id.status_bar_dot)
        val visibility = MutableStateFlow(StatusBarIconView.STATE_HIDDEN)
        val tint = MutableStateFlow(model.defaultColor)
        val decor = MutableStateFlow(model.defaultColor)
        val showActivity = view.resources.getBoolean(R.bool.config_smartisanWifiActivity) ||
            SystemProperties.getInt("persist.radio.cta.test.mode", 0) == 1
        var collecting = false

        fun render(state: SmartisanWifiState, hostTint: Int, colored: Boolean) {
            view.isVisible = state.visible
            group.contentDescription = state.description
            signal.setImageResource(SmartisanWifiIcons.resolveSignal(state, colored))
            val tintList = ColorStateList.valueOf(hostTint)
            signal.imageTintList = if (colored && state.connected) null else tintList
            six.isVisible = state.connected && state.wifi6
            six.setImageResource(SmartisanWifiIcons.resolveWifi6(colored))
            six.imageTintList = if (colored) null else tintList
            activity.isVisible = state.connected && showActivity
            activity.setImageResource(SmartisanWifiIcons.resolveActivity(state.activity))
            activity.imageTintList = tintList
        }

        view.repeatWhenAttached {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                collecting = true
                launch {
                    visibility.collect {
                        ModernStatusBarViewVisibilityHelper.setVisibilityState(it, group, dot)
                    }
                }
                launch {
                    combine(model.smartisanWifiState, tint, wifiView.smartisanColorIcon,
                        wifiView.smartisanConfiguration) { state, color, colored, _ ->
                        render(state, color, colored)
                    }.collect {}
                }
                launch { decor.collect { dot.setDecorColor(it) } }
                try {
                    awaitCancellation()
                } finally {
                    collecting = false
                }
            }
        }
        return object : ModernStatusBarViewBinding {
            override fun getShouldIconBeVisible() = model.smartisanWifiState.value.visible
            override fun onVisibilityStateChanged(state: Int) { visibility.value = state }
            override fun onIconTintChanged(newTint: Int, contrastTint: Int) {
                tint.value = newTint
                decor.value = newTint
            }
            override fun onDecorTintChanged(newTint: Int) { decor.value = newTint }
            override fun isCollecting() = collecting
        }
    }
}
