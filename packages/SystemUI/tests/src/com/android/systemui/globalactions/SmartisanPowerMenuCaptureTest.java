/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.graphics.Bitmap;
import android.os.Handler;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanPowerMenuCaptureTest {
    private final Handler mMain = mock(Handler.class);
    private final ArrayDeque<Runnable> mWorker = new ArrayDeque<>();
    private final ArrayDeque<Runnable> mPosted = new ArrayDeque<>();
    private final List<Bitmap> mResults = new ArrayList<>();
    private Runnable mTimeout;
    private final Probe mCapture = new Probe();

    @Before
    public void setUp() {
        when(mMain.post(any(Runnable.class))).thenAnswer(call -> {
            mPosted.add((Runnable) call.getArguments()[0]);
            return true;
        });
        when(mMain.postDelayed(any(Runnable.class), anyLong())).thenAnswer(call -> {
            mTimeout = (Runnable) call.getArguments()[0];
            return true;
        });
    }

    @Test
    public void deliveredBitmapBelongsToReceiverExactlyOnce() {
        mCapture.capture(0, mResults::add);
        Runnable timeout = mTimeout;
        mWorker.remove().run();
        mPosted.remove().run();
        timeout.run();
        assertEquals(1, mResults.size());
        assertSame(mCapture.image, mResults.get(0));
        assertFalse(mCapture.image.isRecycled());
        assertFalse(mCapture.isPending());
        mCapture.image.recycle();
    }

    @Test
    public void timeoutFallsBackAndDisposesLateCapture() {
        mCapture.capture(0, mResults::add);
        mWorker.remove().run();
        mTimeout.run();
        mPosted.remove().run();
        assertEquals(1, mResults.size());
        assertNull(mResults.get(0));
        assertTrue(mCapture.image.isRecycled());
    }

    @Test
    public void cancellationSkipsQueuedNativeCapture() {
        mCapture.capture(0, mResults::add);
        mCapture.cancel();
        mWorker.remove().run();
        assertEquals(0, mCapture.captures);
        assertTrue(mResults.isEmpty());
        mCapture.image.recycle();
    }

    @Test
    public void replacedRequestCannotCompleteNewOwner() {
        mCapture.capture(0, mResults::add);
        Runnable oldTimeout = mTimeout;
        mWorker.remove().run();
        Bitmap old = mCapture.image;
        mCapture.image = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        mCapture.capture(0, mResults::add);
        oldTimeout.run();
        mPosted.remove().run();
        assertTrue(mCapture.isPending());
        mWorker.remove().run();
        mPosted.remove().run();
        assertTrue(old.isRecycled());
        assertEquals(1, mResults.size());
        assertSame(mCapture.image, mResults.get(0));
        mCapture.image.recycle();
    }

    private final class Probe extends SmartisanPowerMenuCapture {
        Bitmap image = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
        int captures;
        Probe() { super(null, mWorker::add, mMain); }
        @Override protected Bitmap captureBitmap(int display) {
            captures++;
            return image;
        }
    }
}
