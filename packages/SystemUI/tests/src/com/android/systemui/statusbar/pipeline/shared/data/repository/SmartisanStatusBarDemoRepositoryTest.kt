/* Copyright (C) 2026 Smartisan OS Modern. Licensed under Apache-2.0. */
package com.android.systemui.statusbar.pipeline.shared.data.repository

import android.os.Bundle
import android.testing.AndroidTestingRunner
import android.testing.TestableLooper.RunWithLooper
import androidx.test.filters.SmallTest
import com.android.systemui.SysuiTestCase
import com.android.systemui.demomode.DemoMode
import com.android.systemui.demomode.DemoModeController
import com.android.systemui.res.R
import com.android.systemui.util.mockito.mock
import com.android.systemui.util.mockito.whenever
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.android.systemui.util.mockito.any
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.never
import org.mockito.Mockito.verify

@SmallTest
@RunWith(AndroidTestingRunner::class)
@RunWithLooper(setAsMainLooper = true)
@OptIn(ExperimentalCoroutinesApi::class)
class SmartisanStatusBarDemoRepositoryTest : SysuiTestCase() {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val controller = mock<DemoModeController>()
    private lateinit var callback: DemoMode

    @Before fun setUp() {
        context.orCreateTestableResources.addOverride(R.bool.config_smartisanStatusBar, true)
        doAnswer { invocation ->
            callback = invocation.getArgument(0)
            null
        }.`when`(controller).addCallback(any<DemoMode>())
    }

    private fun repository() = SmartisanStatusBarDemoRepository(
        context, controller, dispatcher, scope.backgroundScope)

    @Test fun demoUpdatesArePartialAndExitRestoresActualPolicy() = scope.runTest {
        val repository = repository()
        runCurrent()
        assertFalse(repository.state.value.active)
        callback.onDemoModeStarted()
        assertTrue(repository.state.value.active)
        callback.dispatchDemoCommand(DemoMode.COMMAND_NETWORK, Bundle().apply {
            putString("fully", "false")
            putString("wifi", "show")
        })
        assertEquals(SmartisanStatusBarDemoRepository.State(true, false, true),
            repository.state.value)
        callback.dispatchDemoCommand(DemoMode.COMMAND_NETWORK, Bundle().apply {
            putString("mobile", "show")
        })
        assertFalse(repository.state.value.validated)
        assertTrue(repository.state.value.wifiVisible)
        callback.onDemoModeFinished()
        assertEquals(SmartisanStatusBarDemoRepository.State(), repository.state.value)
    }

    @Test fun existingDemoSessionSeedsActiveState() = scope.runTest {
        whenever(controller.isInDemoMode).thenReturn(true)
        val repository = repository()
        runCurrent()
        assertTrue(repository.state.value.active)
    }

    @Test fun disabledNativeStyleDoesNotSubscribe() = scope.runTest {
        context.orCreateTestableResources.addOverride(R.bool.config_smartisanStatusBar, false)
        val repository = repository()
        runCurrent()
        assertEquals(SmartisanStatusBarDemoRepository.State(), repository.state.value)
        verify(controller, never()).addCallback(any<DemoMode>())
    }
}
