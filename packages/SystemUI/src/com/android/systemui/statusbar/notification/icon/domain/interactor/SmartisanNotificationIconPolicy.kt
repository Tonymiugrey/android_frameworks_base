/*
 * Copyright (C) 2026 The Android Open Source Project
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
package com.android.systemui.statusbar.notification.icon.domain.interactor

import android.content.res.Resources
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.res.R
import com.android.systemui.statusbar.notification.shared.ActiveNotificationModel
import javax.inject.Inject

/** Original SOS notification categories, applied after the platform's notification filtering. */
class SmartisanNotificationIconPolicy @Inject constructor(@Main resources: Resources) {
    enum class Category(val visible: Boolean = true, val multiple: Boolean = false) {
        Social,
        Call(multiple = true),
        Messages,
        Email,
        Android(multiple = true),
        SystemUi(multiple = true),
        Other(visible = false),
        Hidden(visible = false),
    }

    private val calls = resources.getStringArray(R.array.smartisan_app_call_notification).toSet()
    private val messages = resources.getStringArray(R.array.smartisan_app_mms_notification).toSet()
    private val email = resources.getStringArray(R.array.smartisan_app_email_notification).toSet()
    private val social = resources.getStringArray(R.array.smartisan_app_social_notification).toSet()
    private val android = resources.getStringArray(R.array.smartisan_app_android_notification).toSet()
    private val systemUi = resources.getStringArray(R.array.smartisan_app_systemui_notification).toSet()
    private val hidden = resources.getStringArray(R.array.status_bar_not_show_notification).toSet()

    fun category(
        packageName: String,
        dialerPackage: String? = null,
        smsPackage: String? = null,
    ): Category =
        when (packageName) {
            in calls, dialerPackage -> Category.Call
            in messages, smsPackage -> Category.Messages
            in email -> Category.Email
            in social -> Category.Social
            in android -> Category.Android
            in systemUi -> Category.SystemUi
            in hidden -> Category.Hidden
            else -> Category.Other
        }

    data class Selection(
        val visibleNotifications: List<ActiveNotificationModel>,
        val hiddenCount: Int,
    )

    fun select(
        entries: Collection<ActiveNotificationModel>,
        isolatedKey: String? = null,
        dialerPackage: String? = null,
        smsPackage: String? = null,
    ): Selection {
        val visible = mutableListOf<ActiveNotificationModel>()
        val seen = mutableSetOf<Category>()
        var hiddenCount = 0
        for (entry in entries.toList().asReversed()) {
            // Android 15's heads-up banner needs its original notification icon, including summaries.
            if (entry.key == isolatedKey) {
                visible.add(entry)
                continue
            }
            if (entry.isGroupSummary) continue
            val category = category(entry.packageName, dialerPackage, smsPackage)
            if (category.visible && (category.multiple || seen.add(category))) {
                visible.add(entry)
            } else {
                hiddenCount++
            }
        }
        return Selection(visible, hiddenCount)
    }
}
