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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.statusbar.notification.data.model.activeNotificationModel
import com.android.systemui.statusbar.notification.icon.domain.interactor.SmartisanNotificationIconPolicy.Category
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@SmallTest
@RunWith(AndroidJUnit4::class)
class SmartisanNotificationIconPolicyTest : SysuiTestCase() {
    private val policy = SmartisanNotificationIconPolicy(context.resources)

    @Test
    fun originalPackageCategories() {
        assertThat(policy.category("com.tencent.mm")).isEqualTo(Category.Social)
        assertThat(policy.category("com.android.server.telecom")).isEqualTo(Category.Call)
        assertThat(policy.category("com.android.mms")).isEqualTo(Category.Messages)
        assertThat(policy.category("com.android.email")).isEqualTo(Category.Email)
        assertThat(policy.category("android")).isEqualTo(Category.Android)
        assertThat(policy.category("com.android.systemui")).isEqualTo(Category.SystemUi)
        assertThat(policy.category("com.android.incallui")).isEqualTo(Category.Hidden)
        assertThat(policy.category("example.other")).isEqualTo(Category.Other)
    }

    @Test
    fun selectionCollapsesCategoriesAndCountsHiddenNonSummaries() {
        val entries = listOf(
            activeNotificationModel("wechat", packageName = "com.tencent.mm"),
            activeNotificationModel("qq", packageName = "com.tencent.mobileqq"),
            activeNotificationModel("call1", packageName = "com.android.server.telecom"),
            activeNotificationModel("call2", packageName = "com.android.phone"),
            activeNotificationModel("other", packageName = "example.other"),
            activeNotificationModel("hidden", packageName = "com.android.incallui"),
            activeNotificationModel("summary", packageName = "com.tencent.mm", isGroupSummary = true),
        )
        val selected = policy.select(entries)
        assertThat(selected.visibleNotifications.map { it.key })
            .containsExactly("call2", "call1", "qq").inOrder()
        assertThat(selected.hiddenCount).isEqualTo(3)
    }

    @Test
    fun isolatedSummaryKeepsItsOriginalEntry() {
        val summary = activeNotificationModel(
            "summary", packageName = "example.other", isGroupSummary = true
        )
        val selected = policy.select(listOf(summary), isolatedKey = "summary")
        assertThat(selected.visibleNotifications).containsExactly(summary)
        assertThat(selected.hiddenCount).isEqualTo(0)
    }

    @Test
    fun currentDefaultApplicationsFollowCallAndMessagePriority() {
        assertThat(policy.category("com.tencent.mm", dialerPackage = "com.tencent.mm"))
            .isEqualTo(Category.Call)
        assertThat(policy.category("example.sms", smsPackage = "example.sms"))
            .isEqualTo(Category.Messages)
        val selected = policy.select(
            listOf(
                activeNotificationModel("first", packageName = "example.sms"),
                activeNotificationModel("second", packageName = "example.sms"),
            ),
            smsPackage = "example.sms",
        )
        assertThat(selected.visibleNotifications.map { it.key }).containsExactly("second")
        assertThat(selected.hiddenCount).isEqualTo(1)
    }
}
