/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import java.util.ArrayList;
import java.util.List;

/** SOS card endpoints. The one-pixel overlap is deliberately independent of display density. */
final class SmartisanNotificationGroupGeometry {
    static final class Child {
        final boolean custom;
        final int contractedHeight;
        final int expandedHeight;

        Child(boolean custom, int contractedHeight, int expandedHeight) {
            this.custom = custom;
            this.contractedHeight = Math.max(0, contractedHeight);
            this.expandedHeight = Math.max(0, expandedHeight);
        }
    }

    static final class State {
        final int y;
        final int height;
        final float scaleX;

        State(int y, int height, float scaleX) {
            this.y = y;
            this.height = height;
            this.scaleX = scaleX;
        }
    }

    final boolean headerVisible;
    final int height;
    final List<State> children;

    private SmartisanNotificationGroupGeometry(boolean headerVisible, int height,
            List<State> children) {
        this.headerVisible = headerVisible;
        this.height = height;
        this.children = children;
    }

    static SmartisanNotificationGroupGeometry resolve(List<Child> inputs, boolean expanded,
            int headerHeight, int padding, int interval, int tailHeight) {
        boolean customGroup = !inputs.isEmpty() && inputs.get(0).custom;
        List<State> states = new ArrayList<>(inputs.size());
        int y = customGroup ? headerHeight : 0;
        int firstHeight = 0;
        int previousHeight = 0;
        float scale = 1f;
        for (int i = 0; i < inputs.size(); i++) {
            Child child = inputs.get(i);
            if (expanded) {
                states.add(new State(y, child.expandedHeight, 1f));
                y += child.expandedHeight;
                if (!customGroup && i < inputs.size() - 1) y += interval;
                continue;
            }
            if (i > 0) {
                if (child.custom) {
                    y += padding;
                } else if (i < 3) {
                    y += previousHeight - Math.min(firstHeight, child.contractedHeight) - 1;
                }
            }
            int height = 0;
            if (!child.custom) {
                previousHeight = child.contractedHeight;
                if (i == 0) firstHeight = previousHeight;
                if (i < 3) {
                    previousHeight = Math.min(firstHeight, previousHeight);
                    height = previousHeight + (i > 0 ? 1 : 0);
                }
            }
            states.add(new State(y, height, scale));
            if (!customGroup && i < 2) {
                y += padding;
                scale -= .01f;
            }
        }
        int height;
        if (inputs.isEmpty()) {
            height = 0;
        } else if (expanded) {
            height = y + (customGroup ? tailHeight : 0);
        } else {
            height = customGroup ? headerHeight
                    : inputs.get(0).contractedHeight + Math.min(2, inputs.size() - 1) * padding;
        }
        return new SmartisanNotificationGroupGeometry(customGroup, height, states);
    }
}
