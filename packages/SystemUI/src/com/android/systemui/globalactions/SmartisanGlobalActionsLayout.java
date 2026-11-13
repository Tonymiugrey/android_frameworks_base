/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.globalactions;

import android.content.Context;
import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ScrollView;

import com.android.systemui.MultiListLayout;
import com.android.systemui.res.R;

import org.opensmartisanos.ui.runtime.SmartisanUiRuntime;
import org.opensmartisanos.ui.widget.SmartisanDialogTitleBar;
import org.opensmartisanos.ui.widget.SmartisanShadowButton;
import org.opensmartisanos.ui.widget.SmartisanShadowButton.LongButtonStyle;

/** Original SOS power panel using system-owned controls and the platform action adapters. */
class SmartisanGlobalActionsLayout extends MultiListLayout {
    static final int ANIMATION_DURATION_MS = 450;
    private final SmartisanDialogTitleBar mTitle;
    private final LinearLayout mRows;
    private final ScrollView mScroll;
    private final SmartisanShadowButton mCancel;
    private final DataSetObserver mObserver = new DataSetObserver() {
        @Override
        public void onChanged() {
            updateList();
        }

        @Override
        public void onInvalidated() {
            updateList();
        }
    };
    private ListAdapter mSubmenu;
    private boolean mObserving;

    SmartisanGlobalActionsLayout(Context context, Runnable cancel, Runnable cancelPendingAction) {
        super(context, null);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setOnClickListener(view -> { });
        final Context controls = SmartisanUiRuntime.wrapContext(context);
        mTitle = new SmartisanDialogTitleBar(controls);
        mTitle.setTitle(context.getText(R.string.smartisan_power_menu_title));
        mTitle.setLeftButtonVisibility(INVISIBLE);
        mTitle.setRightButtonVisibility(INVISIBLE);
        mTitle.setShadowVisible(false);
        mTitle.findViewById(org.opensmartisanos.ui.R.id.smartisan_rom_shadow_divider)
                .setVisibility(VISIBLE);
        mTitle.getTitleBarContainer().setBackground(
                context.getDrawable(R.drawable.smartisan_power_menu_header_bg));
        addView(mTitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        mScroll = new ScrollView(context);
        mScroll.setBackgroundColor(0xf5f5f5f5);
        mScroll.setFillViewport(false);
        mScroll.setClipToPadding(false);
        mRows = new LinearLayout(context);
        mRows.setOrientation(VERTICAL);
        mRows.setPadding(0, dp(24), 0, dp(24));
        mScroll.addView(mRows, new ViewGroup.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        // Shrink the scrolling body when extra actions or large text exceed the available height.
        addView(mScroll, new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT, 1f));
        mCancel = button(context, context.getText(android.R.string.cancel), false);
        mCancel.setOnClickListener(view -> {
            cancelPendingAction.run();
            if (!showMainMenu()) {
                cancel.run();
            }
        });
    }

    static boolean isEnabled(Context context) {
        return context.getResources().getBoolean(R.bool.config_smartisanGlobalActions);
    }

    static SmartisanShadowButton button(Context context, CharSequence label, boolean destructive) {
        SmartisanShadowButton button = new SmartisanShadowButton(
                SmartisanUiRuntime.wrapContext(context), null, 0,
                org.opensmartisanos.ui.R.style.Widget_SmartisanUi_ShadowButton_Shrink);
        button.updateBackgroundStyle(destructive ? LongButtonStyle.RED : LongButtonStyle.GRAY);
        button.setSingleLine(false);
        button.setMaxLines(3);
        button.setText(label);
        button.setMinimumHeight(Math.round(48 * context.getResources().getDisplayMetrics().density));
        return button;
    }

    void showSubmenu(ListAdapter adapter, CharSequence title) {
        mSubmenu = adapter;
        mTitle.setTitle(title);
        onUpdateList();
        mScroll.scrollTo(0, 0);
        focusFirstAction();
    }

    void focusFirstAction() {
        mRows.getChildAt(0).requestFocus();
    }

    boolean showMainMenu() {
        if (mSubmenu == null) {
            return false;
        }
        mSubmenu = null;
        mTitle.setTitle(getContext().getText(R.string.smartisan_power_menu_title));
        updateList();
        mScroll.scrollTo(0, 0);
        focusFirstAction();
        return true;
    }

    @Override
    public void setAdapter(MultiListAdapter adapter) {
        if (mObserving) {
            mAdapter.unregisterDataSetObserver(mObserver);
        }
        super.setAdapter(adapter);
        if (mObserving) {
            mAdapter.registerDataSetObserver(mObserver);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mAdapter.registerDataSetObserver(mObserver);
        mObserving = true;
    }

    @Override
    protected void onDetachedFromWindow() {
        mAdapter.unregisterDataSetObserver(mObserver);
        mObserving = false;
        super.onDetachedFromWindow();
    }

    @Override
    public void onUpdateList() {
        mRows.removeAllViews();
        ListAdapter adapter = mSubmenu == null ? mAdapter : mSubmenu;
        for (int i = 0; i < adapter.getCount(); i++) {
            addRow(adapter.getView(i, null, mRows));
        }
        addRow(mCancel);
        ((LayoutParams) mCancel.getLayoutParams()).bottomMargin = 0;
    }

    private void addRow(View view) {
        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(12);
        params.rightMargin = dp(12);
        params.bottomMargin = dp(18);
        mRows.addView(view, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected ViewGroup getListView() { return mRows; }
    @Override protected ViewGroup getSeparatedView() { return null; }
    @Override public void setDivisionView(View view) { }
    @Override public float getAnimationOffsetX() { return 0; }
    @Override public float getAnimationOffsetY() { return getHeight(); }
}
