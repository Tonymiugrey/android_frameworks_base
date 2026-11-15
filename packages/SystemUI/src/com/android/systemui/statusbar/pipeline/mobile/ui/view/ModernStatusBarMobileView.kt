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

package com.android.systemui.statusbar.pipeline.mobile.ui.view

import android.content.res.Configuration
import android.view.ViewGroup
import kotlinx.coroutines.flow.MutableStateFlow
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ImageView
import com.android.settingslib.flags.Flags.newStatusBarIcons
import com.android.systemui.res.R
import com.android.systemui.statusbar.StatusBarIconView.getVisibleStateString
import com.android.systemui.statusbar.pipeline.mobile.ui.MobileViewLogger
import com.android.systemui.statusbar.pipeline.mobile.ui.binder.MobileIconBinder
import com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.LocationBasedMobileViewModel
import com.android.systemui.statusbar.pipeline.shared.ui.view.ModernStatusBarView

class ModernStatusBarMobileView(
    context: Context,
    attrs: AttributeSet?,
) : ModernStatusBarView(context, attrs) {

    internal val smartisanColorIcon = MutableStateFlow(false)
    internal val smartisanConfiguration = MutableStateFlow(0)

    fun setColorIcon(enabled: Boolean) {
        smartisanColorIcon.value = enabled
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val canvas = findViewById<ViewGroup>(R.id.smartisan_mobile_canvas) ?: return
        val params = canvas.layoutParams as ViewGroup.MarginLayoutParams
        params.height = resources.getDimensionPixelSize(R.dimen.smartisan_original_status_bar_icon_size)
        params.leftMargin = resources.getDimensionPixelSize(R.dimen.smartisan_original_mobile_margin_left)
        params.rightMargin = resources.getDimensionPixelSize(R.dimen.smartisan_original_mobile_margin_right)
        canvas.layoutParams = params
        val roam = requireViewById<ImageView>(R.id.smartisan_mobile_roam)
        val roamParams = roam.layoutParams as ViewGroup.MarginLayoutParams
        roamParams.leftMargin = resources.getDimensionPixelSize(R.dimen.smartisan_original_mobile_roam_margin_left)
        roam.layoutParams = roamParams
        for (id in intArrayOf(R.id.mobile_signal, R.id.mobile_type,
            R.id.smartisan_mobile_activity, R.id.smartisan_mobile_roam)) {
            requireViewById<ImageView>(id).setImageDrawable(null)
        }
        smartisanConfiguration.value++
    }

    internal var smartisanStateDescription: (() -> String)? = null

    var subId: Int = -1

    override fun toString(): String {
        return "ModernStatusBarMobileView(" +
            "slot='$slot', " +
            "subId=$subId, " +
            "isCollecting=${binding.isCollecting()}, " +
            "smartisan=${smartisanStateDescription?.invoke()}, " +
            "visibleState=${getVisibleStateString(visibleState)}); " +
            "viewString=${super.toString()}"
    }

    companion object {

        /**
         * Inflates a new instance of [ModernStatusBarMobileView], binds it to [viewModel], and
         * returns it.
         */
        @JvmStatic
        fun constructAndBind(
            context: Context,
            logger: MobileViewLogger,
            slot: String,
            viewModel: LocationBasedMobileViewModel,
        ): ModernStatusBarMobileView {
            val smartisan = context.resources.getBoolean(R.bool.config_smartisanStatusBar) &&
                viewModel.smartisanMobileState != null
            val layout = if (smartisan) R.layout.smartisan_status_bar_mobile
                else R.layout.status_bar_mobile_signal_group_new
            return (LayoutInflater.from(context)
                    .inflate(layout, null)
                    as ModernStatusBarMobileView)
                .also {
                    // Flag-specific configuration
                    if (!smartisan && newStatusBarIcons()) {
                        // New icon (with no embedded whitespace) is slightly shorter
                        // (but actually taller)
                        val iconView = it.requireViewById<ImageView>(R.id.mobile_signal)
                        val lp = iconView.layoutParams
                        lp.height =
                            context.resources.getDimensionPixelSize(
                                R.dimen.status_bar_mobile_signal_size_updated
                            )
                    }

                    it.subId = viewModel.subscriptionId
                    it.initView(slot) {
                        MobileIconBinder.bind(view = it, viewModel = viewModel, logger = logger)
                    }
                    logger.logNewViewBinding(it, viewModel)
                }
        }
    }
}
