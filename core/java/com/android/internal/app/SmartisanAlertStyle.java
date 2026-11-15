/*
 * Copyright (C) 2026 Smartisan OS Modern
 * Licensed under the Apache License, Version 2.0.
 */
package com.android.internal.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;

import com.android.internal.R;

import java.util.ArrayList;

/** Original SOS panel and button presentation on the current platform controller. */
final class SmartisanAlertStyle {
    static boolean isEnabled(Context context, int layout) {
        return context.getResources().getBoolean(R.bool.config_smartisanAlertDialogsEnabled)
                && isFrameworkResource(context, layout);
    }

    static int resolveLayout(Context context, int original, int smartisan) {
        return isFrameworkResource(context, original) ? smartisan : original;
    }

    private static boolean isFrameworkResource(Context context, int id) {
        return id != 0 && "android".equals(
                context.getResources().getResourcePackageName(id));
    }

    static void apply(Context context, Window window, View list) {
        ArrayList<View> panels = applyPanelBackgrounds(window);
        View decor = window.getDecorView();
        // System error dialogs append their custom actions after AlertDialog.onCreate().
        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                decor.getViewTreeObserver().removeOnPreDrawListener(this);
                // New background insets require one layout before the first visible frame.
                return panels.equals(applyPanelBackgrounds(window));
            }
        });
        View content = window.findViewById(R.id.contentPanel);
        if (list != null && !panels.isEmpty()) {
            boolean roundBottom = panels.get(panels.size() - 1) == content;
            if (roundBottom) {
                // Cover the final resampled surface pixel beyond the NinePatch content inset.
                content.setPadding(content.getPaddingLeft(), content.getPaddingTop(),
                        content.getPaddingRight(), Math.max(0, content.getPaddingBottom() - 1));
            }
            applyListOutline(list, panels.get(0) == content, roundBottom);
        }
        applyButtons(context, window);
        configureWindow(context, window);
    }

    private static ArrayList<View> applyPanelBackgrounds(Window window) {
        ArrayList<View> panels = new ArrayList<>(4);
        int[] panelIds = {R.id.topPanel, R.id.contentPanel, R.id.customPanel, R.id.buttonPanel};
        for (int id : panelIds) {
            View panel = window.findViewById(id);
            if (panel != null && panel.getVisibility() != View.GONE) {
                panels.add(panel);
            }
        }
        if (panels.size() == 1) {
            panels.get(0).setBackgroundResource(R.drawable.smartisan_rom_dialog_full);
        } else if (panels.size() > 1) {
            panels.get(0).setBackgroundResource(panels.size() == 2
                    ? R.drawable.smartisan_rom_dialog_top_no_divider
                    : R.drawable.smartisan_rom_dialog_top);
            for (int i = 1; i < panels.size() - 1; i++) {
                panels.get(i).setBackgroundResource(R.drawable.smartisan_rom_dialog_middle);
            }
            panels.get(panels.size() - 1).setBackgroundResource(
                    R.drawable.smartisan_rom_dialog_bottom);
        }
        return panels;
    }

    private static void applyListOutline(View list, boolean roundTop, boolean roundBottom) {
        list.setClipToOutline(roundTop || roundBottom);
        if (!roundTop && !roundBottom) return;
        // Original framework alert_dialog_background_round_radius is 12dp.
        float radius = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12f,
                list.getResources().getDisplayMetrics());
        list.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int extension = (int) Math.ceil(radius);
                outline.setRoundRect(0, roundTop ? 0 : -extension, view.getWidth(),
                        view.getHeight() + (roundBottom ? 0 : extension), radius);
            }
        });
    }

    private static void applyButtons(Context context, Window window) {
        ArrayList<Button> buttons = new ArrayList<>(3);
        int[] ids = {R.id.button2, R.id.button3, R.id.button1};
        for (int id : ids) {
            Button button = window.findViewById(id);
            if (button != null && button.getVisibility() == View.VISIBLE) {
                buttons.add(button);
            }
        }
        SmartisanAlertButtonScaleHelper feedback =
                new SmartisanAlertButtonScaleHelper(window.getDecorView());
        for (int i = 0; i < buttons.size(); i++) {
            Button button = buttons.get(i);
            int physicalIndex = button.isLayoutRtl() ? buttons.size() - 1 - i : i;
            int background = R.drawable.smartisan_rom_dialog_button_middle;
            if (buttons.size() == 1) {
                background = R.drawable.smartisan_rom_dialog_button_single;
            } else if (physicalIndex == 0) {
                background = R.drawable.smartisan_rom_dialog_button_left;
            } else if (physicalIndex == buttons.size() - 1) {
                background = R.drawable.smartisan_rom_dialog_button_right;
            }
            button.setBackgroundResource(background);
            button.setTextColor(context.getColorStateList(i == buttons.size() - 1
                    ? R.color.smartisan_rom_dialog_highlight_btn_text
                    : R.color.smartisan_rom_dialog_normal_btn_text));
            button.setOnTouchListener(feedback);
        }
    }

    private static void configureWindow(Context context, Window window) {
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.6f);
        window.setWindowAnimations(R.style.Animation_SmartisanUi_Dialog);
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int widthResource = metrics.widthPixels < metrics.heightPixels
                ? R.dimen.smartisan_rom_alert_dialog_min_width_minor
                : R.dimen.smartisan_rom_alert_dialog_min_width_major;
        TypedValue width = new TypedValue();
        context.getResources().getValue(widthResource, width, true);
        int pixels = width.type == TypedValue.TYPE_FRACTION
                ? (int) width.getFraction(metrics.widthPixels, metrics.widthPixels)
                : TypedValue.complexToDimensionPixelSize(width.data, metrics);
        window.setLayout(Math.min(metrics.widthPixels, Math.max(1, pixels)),
                WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private SmartisanAlertStyle() {}
}
