/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import static org.junit.Assert.*;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import com.android.systemui.SysuiTestCase;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanNotificationGroupGeometryTest extends SysuiTestCase {
    private SmartisanNotificationGroupGeometry resolve(
            List<SmartisanNotificationGroupGeometry.Child> children, boolean expanded, int density) {
        return SmartisanNotificationGroupGeometry.resolve(children, expanded,
                60 * density, 4 * density, 9 * density, 9 * density);
    }

    @Test
    public void standardStackOverlapsFullCardsWithPhysicalPixelBorder() {
        var child = new SmartisanNotificationGroupGeometry.Child(false, 180, 300);
        var result = resolve(Collections.nCopies(4, child), false, 3);
        assertFalse(result.headerVisible);
        assertEquals(204, result.height);
        assertEquals(0, result.children.get(0).y);
        assertEquals(11, result.children.get(1).y);
        assertEquals(22, result.children.get(2).y);
        assertEquals(180, result.children.get(0).height);
        assertEquals(181, result.children.get(1).height);
        assertEquals(181, result.children.get(2).height);
        assertEquals(0, result.children.get(3).height);
        assertEquals(.99f, result.children.get(1).scaleX, .00001f);
        assertEquals(.98f, result.children.get(2).scaleX, .00001f);
    }

    @Test
    public void unequalCardsAlignTheirBottomEdgesBeforePadding() {
        var result = resolve(List.of(
                new SmartisanNotificationGroupGeometry.Child(false, 60, 100),
                new SmartisanNotificationGroupGeometry.Child(false, 40, 80),
                new SmartisanNotificationGroupGeometry.Child(false, 80, 120)), false, 1);
        assertEquals(68, result.height);
        assertEquals(23, result.children.get(1).y);
        assertEquals(41, result.children.get(1).height);
        assertEquals(6, result.children.get(2).y);
        assertEquals(61, result.children.get(2).height);
    }

    @Test
    public void expandedStandardGroupKeepsAllAttachedCardsAndNineDpIntervals() {
        var child = new SmartisanNotificationGroupGeometry.Child(false, 60, 100);
        var result = resolve(Collections.nCopies(10, child), true, 1);
        assertEquals(1081, result.height);
        assertEquals(981, result.children.get(9).y);
        assertEquals(100, result.children.get(9).height);
        assertEquals(1f, result.children.get(9).scaleX, 0f);
    }

    @Test
    public void customGroupCollapsesToHeaderAndExpandsContiguouslyWithTail() {
        var children = List.of(
                new SmartisanNotificationGroupGeometry.Child(true, 60, 100),
                new SmartisanNotificationGroupGeometry.Child(true, 80, 120));
        var collapsed = resolve(children, false, 1);
        assertTrue(collapsed.headerVisible);
        assertEquals(60, collapsed.height);
        assertEquals(0, collapsed.children.get(0).height);
        assertEquals(0, collapsed.children.get(1).height);
        var expanded = resolve(children, true, 1);
        assertEquals(289, expanded.height);
        assertEquals(60, expanded.children.get(0).y);
        assertEquals(160, expanded.children.get(1).y);
    }

    @Test
    public void dragUsesLiveHeightsAndRetainsCollapsedScaleUntilExpansionCommits() {
        var children = List.of(
                new SmartisanNotificationGroupGeometry.Child(false, 60, 100, 30, 0),
                new SmartisanNotificationGroupGeometry.Child(false, 60, 100, 50, 0));
        var dragging = SmartisanNotificationGroupGeometry.resolveState(children,
                false, true, .5f, 300, 60, 4, 9, 9);
        assertEquals(0, dragging.children.get(0).y);
        assertEquals(30, dragging.children.get(0).height);
        assertEquals(36, dragging.children.get(1).y);
        assertEquals(31, dragging.children.get(1).height);
        assertEquals(.99f, dragging.children.get(1).scaleX, .00001f);
        assertEquals(62, dragging.height);
        var expanded = SmartisanNotificationGroupGeometry.resolveState(children,
                true, true, .5f, 300, 60, 4, 9, 9);
        assertEquals(41, expanded.children.get(1).y);
        assertEquals(50, expanded.children.get(1).height);
        assertEquals(1f, expanded.children.get(1).scaleX, 0f);
        assertEquals(100, expanded.height);
    }

    @Test
    public void expandedStandardCardsMoveAboveBottomAndHideOnlyAfterFullOverflow() {
        var child = new SmartisanNotificationGroupGeometry.Child(false, 60, 100, 100, 0);
        var result = SmartisanNotificationGroupGeometry.resolveState(
                Collections.nCopies(3, child), true, false, 0f, 150, 60, 4, 9, 9);
        assertEquals(0, result.children.get(0).y);
        assertEquals(50, result.children.get(1).y);
        assertEquals(50, result.children.get(2).y);
        assertEquals(100, result.children.get(2).height);
        assertFalse(result.children.get(1).hidden);
        assertTrue(result.children.get(2).hidden);
    }

    @Test
    public void expandedCustomCardsReserveTailAndAccountForTopClipping() {
        var result = SmartisanNotificationGroupGeometry.resolveState(List.of(
                new SmartisanNotificationGroupGeometry.Child(true, 60, 100, 100, 5),
                new SmartisanNotificationGroupGeometry.Child(true, 60, 100, 100, 0)),
                true, false, 0f, 150, 60, 4, 9, 9);
        assertEquals(60, result.children.get(0).y);
        assertEquals(76, result.children.get(0).height);
        assertFalse(result.children.get(0).hidden);
        assertEquals(0, result.children.get(1).height);
        assertTrue(result.children.get(1).hidden);
        assertEquals(269, result.height);
    }

    @Test
    public void emptyGroupAndChangingFirstChildRecomputePresentation() {
        assertEquals(0, resolve(List.of(), false, 1).height);
        List<SmartisanNotificationGroupGeometry.Child> children = new ArrayList<>();
        children.add(new SmartisanNotificationGroupGeometry.Child(true, 60, 100));
        children.add(new SmartisanNotificationGroupGeometry.Child(false, 80, 120));
        assertTrue(resolve(children, false, 1).headerVisible);
        children.remove(0);
        var result = resolve(children, false, 1);
        assertFalse(result.headerVisible);
        assertEquals(80, result.height);
        assertEquals(80, result.children.get(0).height);
    }
}
