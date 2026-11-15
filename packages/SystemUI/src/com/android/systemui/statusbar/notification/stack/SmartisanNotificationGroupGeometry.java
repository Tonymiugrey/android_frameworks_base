/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.statusbar.notification.stack;

import java.util.ArrayList;
import java.util.List;

/** SOS group states, including live child heights during a drag. */
final class SmartisanNotificationGroupGeometry {
    static final class Child {
        final boolean custom;
        final int contractedHeight;
        final int expandedHeight;
        final int intrinsicHeight;
        final int clipTop;

        Child(boolean custom, int contractedHeight, int expandedHeight) {
            this(custom, contractedHeight, expandedHeight, expandedHeight, 0);
        }

        Child(boolean custom, int contractedHeight, int expandedHeight, int intrinsicHeight,
                int clipTop) {
            this.custom = custom;
            this.contractedHeight = Math.max(0, contractedHeight);
            this.expandedHeight = Math.max(0, expandedHeight);
            this.intrinsicHeight = Math.max(0, intrinsicHeight);
            this.clipTop = Math.max(0, clipTop);
        }
    }

    static final class State {
        final int y;
        final int height;
        final float scaleX;
        final boolean hidden;

        State(int y, int height, float scaleX, boolean hidden) {
            this.y = y;
            this.height = height;
            this.scaleX = scaleX;
            this.hidden = hidden;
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
        List<Child> endpoints = new ArrayList<>(inputs.size());
        for (Child child : inputs) {
            endpoints.add(new Child(child.custom, child.contractedHeight, child.expandedHeight,
                    expanded ? child.expandedHeight : 0, 0));
        }
        return resolveState(endpoints, expanded, false, 0f, Integer.MAX_VALUE,
                headerHeight, padding, interval, tailHeight);
    }

    static SmartisanNotificationGroupGeometry resolveState(List<Child> inputs, boolean expanded,
            boolean userLocked, float expandFraction, int parentHeight, int headerHeight,
            int padding, int interval, int tailHeight) {
        boolean customGroup = !inputs.isEmpty() && inputs.get(0).custom;
        float fraction = Math.max(0f, Math.min(1f, expandFraction));
        if (userLocked && !inputs.isEmpty() && !customGroup) {
            return resolveStandardDrag(inputs, fraction, headerHeight, padding, interval, tailHeight);
        }
        List<State> states = new ArrayList<>(inputs.size());
        int y = customGroup ? headerHeight : 0;
        int firstHeight = 0;
        int previousHeight = 0;
        float scale = 1f;
        for (int i = 0; i < inputs.size(); i++) {
            Child child = inputs.get(i);
            if (i > 0) {
                if (userLocked) {
                    y = (int) (y + padding * (1f - fraction));
                } else if (child.custom) {
                    y += expanded ? 0 : padding;
                } else if (!expanded && i < 3) {
                    y += previousHeight - Math.min(firstHeight, child.contractedHeight) - 1;
                }
            }
            int childY = y;
            int height = child.intrinsicHeight;
            boolean hidden = false;
            if (!expanded && !child.custom) {
                previousHeight = height == 0 ? child.contractedHeight : height;
                if (i == 0) firstHeight = previousHeight;
                if (i < 3) {
                    previousHeight = Math.min(firstHeight, previousHeight);
                    // The original overlap compensates one physical pixel, not one dp.
                    height = previousHeight + (i > 0 ? 1 : 0);
                }
            } else if (expanded) {
                int top = y + child.clipTop;
                int available = parentHeight - (child.custom ? tailHeight : 0);
                int overflow = top + height - available;
                if (child.custom) {
                    height = Math.min(height, Math.max(available - top, 0));
                    hidden = height == 0;
                } else if (overflow >= 0) {
                    childY -= overflow;
                    hidden = overflow >= tailHeight + height;
                }
            }
            states.add(new State(childY, height, scale, hidden));
            y += child.intrinsicHeight;
            if (!customGroup) {
                if (expanded) {
                    y += interval;
                } else if (i < 2) {
                    y += padding;
                    scale -= .01f;
                }
            }
        }
        int height = intrinsicHeight(inputs, expanded, userLocked, fraction,
                headerHeight, padding, interval, tailHeight);
        return new SmartisanNotificationGroupGeometry(customGroup, height, states);
    }

    private static SmartisanNotificationGroupGeometry resolveStandardDrag(List<Child> inputs,
            float fraction, int headerHeight, int padding, int interval, int tailHeight) {
        var collapsed = resolve(inputs, false, headerHeight, padding, interval, tailHeight);
        var expanded = resolve(inputs, true, headerHeight, padding, interval, tailHeight);
        List<State> states = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            State start = collapsed.children.get(i);
            State end = expanded.children.get(i);
            int height = (int) (start.height + (end.height - start.height) * fraction);
            states.add(new State(
                    (int) (start.y + (end.y - start.y) * fraction), height,
                    start.scaleX + (end.scaleX - start.scaleX) * fraction, height == 0));
        }
        int height = (int) (collapsed.height + (expanded.height - collapsed.height) * fraction);
        return new SmartisanNotificationGroupGeometry(false, height, states);
    }

    private static int intrinsicHeight(List<Child> inputs, boolean expanded, boolean userLocked,
            float fraction, int headerHeight, int padding, int interval, int tailHeight) {
        if (inputs.isEmpty()) return 0;
        boolean custom = inputs.get(0).custom;
        int height = custom ? headerHeight : expanded ? 0 : inputs.get(0).contractedHeight;
        for (int i = 0; i < inputs.size(); i++) {
            Child child = inputs.get(i);
            if (i == 0) {
                if (!userLocked && !custom && expanded) height -= interval;
            } else if (userLocked) {
                height = (int) (height + padding * (1f - fraction));
            } else if (!expanded && (custom ? child.intrinsicHeight != 0 : i < 3)) {
                height += padding;
            }
            if (custom) {
                height += child.intrinsicHeight;
            } else if (expanded) {
                height += child.intrinsicHeight + interval;
            }
        }
        return height + (custom && expanded ? tailHeight : 0);
    }
}
