/* Copyright (C) 2026 The Android Open Source Project. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.mobile.ui.binder

import android.content.res.ColorStateList
import android.graphics.drawable.Animatable
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.app.tracing.coroutines.launchTraced as launch
import com.android.settingslib.graph.SignalDrawable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.common.ui.binder.ContentDescriptionViewBinder
import com.android.systemui.common.ui.binder.IconViewBinder
import com.android.systemui.lifecycle.repeatWhenAttached
import com.android.systemui.res.R
import com.android.systemui.statusbar.StatusBarIconView
import com.android.systemui.statusbar.pipeline.mobile.domain.model.SignalIconModel
import com.android.systemui.statusbar.pipeline.mobile.ui.MobileViewLogger
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileIcons
import com.android.systemui.statusbar.pipeline.mobile.ui.model.SmartisanMobileState
import com.android.systemui.statusbar.pipeline.mobile.ui.view.ModernStatusBarMobileView
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.LocationBasedMobileViewModel
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewBinding
import com.android.systemui.statusbar.pipeline.shared.ui.binder.ModernStatusBarViewVisibilityHelper
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/** Original fixed layers with the platform subscription, overflow and attachment lifetimes. */
@OptIn(InternalCoroutinesApi::class)
internal object SmartisanMobileViewBinder {
    fun bind(
        view: ModernStatusBarMobileView,
        model: LocationBasedMobileViewModel,
        initialVisibilityState: Int,
        logger: MobileViewLogger,
    ): ModernStatusBarViewBinding {
        val states = requireNotNull(model.smartisanMobileState)
        view.smartisanStateDescription = { "visible=${model.isVisible.value}, state=${states.value}" }
        val group = view.requireViewById<ViewGroup>(R.id.mobile_group)
        val signal = view.requireViewById<ImageView>(R.id.mobile_signal)
        val type = view.requireViewById<ImageView>(R.id.mobile_type)
        val activity = view.requireViewById<ImageView>(R.id.smartisan_mobile_activity)
        val roam = view.requireViewById<ImageView>(R.id.smartisan_mobile_roam)
        val dot = view.requireViewById<StatusBarIconView>(R.id.status_bar_dot)
        val platformDrawable = SignalDrawable(view.context)
        val visibility = MutableStateFlow(initialVisibilityState)
        val tint = MutableStateFlow(model.defaultColor)
        val decor = MutableStateFlow(model.defaultColor)
        var collecting = false

        fun render(state: SmartisanMobileState, color: Int, colored: Boolean, platformType: Icon.Resource?) {
            val tintList = ColorStateList.valueOf(color)
            val platform = state.radio.platformSignal
            if (platform is SignalIconModel.Cellular) {
                signal.setImageDrawable(platformDrawable)
                platformDrawable.level = platform.toSignalDrawableState()
                platformDrawable.setVisible(true, false)
            } else {
                platformDrawable.setVisible(false, false)
                if (platform is SignalIconModel.Satellite) {
                    IconViewBinder.bind(platform.icon, signal)
                } else {
                    signal.setImageResource(SmartisanMobileIcons.resolveSignal(state, colored))
                }
            }
            signal.imageTintList = if (colored && platform == null) null else tintList
            val typeId = SmartisanMobileIcons.resolveRat(state.rat)
            val usePlatformType = platform is SignalIconModel.Cellular && platformType != null
            type.isVisible = typeId != 0 || usePlatformType
            if (usePlatformType) IconViewBinder.bind(requireNotNull(platformType), type)
            else if (typeId != 0) type.setImageResource(typeId)
            type.imageTintList = tintList
            val activityId = SmartisanMobileIcons.resolveActivity(state)
            activity.isVisible = activityId != 0
            if (activityId != 0) activity.setImageResource(activityId)
            activity.imageTintList = tintList
            roam.isVisible = state.standaloneRoaming
            roam.setImageResource(R.drawable.smartisan_original_stat_sys_roaming)
            roam.imageTintList = tintList
        }

        view.isVisible = model.isVisible.value && states.value.radio.available
        view.repeatWhenAttached {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.CREATED) {
                    combine(model.isVisible, states) { visible, state ->
                        visible && state.radio.available
                    }.collect {
                        view.isVisible = it
                        view.requestLayout()
                    }
                }
            }
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    collecting = true
                    logger.logCollectionStarted(view, model)
                    launch {
                        visibility.collect {
                            ModernStatusBarViewVisibilityHelper.setVisibilityState(it, group, dot)
                            view.requestLayout()
                        }
                    }
                    launch {
                        combine(states, tint, view.smartisanColorIcon,
                            view.smartisanConfiguration, model.networkTypeIcon) { state, color, colored, _, platformType ->
                            render(state, color, colored, platformType)
                        }.collect {}
                    }
                    launch { model.contentDescription.collect { ContentDescriptionViewBinder.bind(it, view) } }
                    launch { decor.collect { dot.setDecorColor(it) } }
                    try {
                        awaitCancellation()
                    } finally {
                        collecting = false
                        (signal.drawable as? Animatable)?.stop()
                        platformDrawable.setVisible(false, false)
                        logger.logCollectionStopped(view, model)
                    }
                }
            }
        }
        return object : ModernStatusBarViewBinding {
            override fun getShouldIconBeVisible() = model.isVisible.value && states.value.radio.available
            override fun onVisibilityStateChanged(state: Int) { visibility.value = state }
            override fun onIconTintChanged(newTint: Int, contrastTint: Int) { tint.value = newTint }
            override fun onDecorTintChanged(newTint: Int) { decor.value = newTint }
            override fun isCollecting() = collecting
        }
    }
}
