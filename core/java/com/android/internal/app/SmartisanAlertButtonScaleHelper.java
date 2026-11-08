/*
 * Copyright (C) 2026 Smartisan OS Modern
 * Licensed under the Apache License, Version 2.0.
 */
package com.android.internal.app;

import android.animation.ValueAnimator;
import android.util.FloatProperty;
import android.view.MotionEvent;
import android.view.View;

import com.android.internal.dynamicanimation.animation.DynamicAnimation;
import com.android.internal.dynamicanimation.animation.SpringAnimation;
import com.android.internal.dynamicanimation.animation.SpringForce;

/** SOS SMTUIScaleHelper parameters, targeting the dialog root as in the original. */
final class SmartisanAlertButtonScaleHelper implements View.OnTouchListener,
        View.OnAttachStateChangeListener {
    private static final FloatProperty<View> SCALE = new FloatProperty<View>("scale") {
        @Override
        public Float get(View view) {
            return view.getScaleX();
        }

        @Override
        public void setValue(View view, float value) {
            view.setScaleX(value);
            view.setScaleY(value);
        }
    };

    private View activeButton;
    private final View target;
    private final SpringAnimation scale;
    private final SpringAnimation alpha;

    SmartisanAlertButtonScaleHelper(View target) {
        this.target = target;
        scale = new SpringAnimation(target, SCALE)
                .setMinimumVisibleChange(0.00390625f)
                .setSpring(new SpringForce(1.0f).setDampingRatio(0.7f).setStiffness(500.0f));
        alpha = new SpringAnimation(target, DynamicAnimation.ALPHA)
                .setMinimumVisibleChange(0.00390625f)
                .setSpring(new SpringForce(1.0f).setDampingRatio(0.6f).setStiffness(400.0f));
        target.addOnAttachStateChangeListener(this);
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        if (!view.isEnabled() || !view.isClickable() || !view.isAttachedToWindow()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                activeButton = view;
                animate(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (activeButton == view) {
                    animate(view.isPressed());
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (activeButton == view) {
                    activeButton = null;
                    animate(false);
                }
                break;
            default:
                break;
        }
        return false;
    }

    private void animate(boolean pressed) {
        float targetScale = pressed ? 0.99f : 1.0f;
        float targetAlpha = pressed ? 0.9f : 1.0f;
        if (!ValueAnimator.areAnimatorsEnabled()) {
            scale.cancel();
            alpha.cancel();
            SCALE.setValue(target, targetScale);
            target.setAlpha(targetAlpha);
            return;
        }
        scale.animateToFinalPosition(targetScale);
        alpha.animateToFinalPosition(targetAlpha);
    }

    @Override
    public void onViewAttachedToWindow(View view) {}

    @Override
    public void onViewDetachedFromWindow(View view) {
        activeButton = null;
        scale.cancel();
        alpha.cancel();
        SCALE.setValue(target, 1.0f);
        target.setAlpha(1.0f);
    }
}
