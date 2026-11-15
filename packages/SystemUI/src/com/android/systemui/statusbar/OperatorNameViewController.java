/*
 * Copyright (C) 2021 The Android Open Source Project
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

package com.android.systemui.statusbar;

import android.os.Bundle;
import android.telephony.ServiceState;
import android.telephony.SubscriptionInfo;
import android.telephony.TelephonyManager;
import android.view.View;
import android.text.TextUtils;

import com.android.systemui.res.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.android.keyguard.KeyguardUpdateMonitor;
import com.android.keyguard.KeyguardUpdateMonitorCallback;
import com.android.systemui.demomode.DemoMode;
import com.android.systemui.demomode.DemoModeController;
import com.android.systemui.plugins.DarkIconDispatcher;
import com.android.systemui.statusbar.phone.fragment.CollapsedStatusBarFragment;
import com.android.systemui.statusbar.pipeline.airplane.domain.interactor.AirplaneModeInteractor;
import com.android.systemui.statusbar.pipeline.mobile.util.SubscriptionManagerProxy;
import com.android.systemui.tuner.TunerService;
import com.android.systemui.util.CarrierConfigTracker;
import com.android.systemui.util.ViewController;
import com.android.systemui.util.kotlin.JavaAdapter;

import kotlinx.coroutines.Job;

import javax.inject.Inject;

/** Controller for {@link OperatorNameView}. */
public class OperatorNameViewController extends ViewController<OperatorNameView> {
    private static final String KEY_SHOW_OPERATOR_NAME = "show_operator_name";

    private final DarkIconDispatcher mDarkIconDispatcher;
    private final TunerService mTunerService;
    private final TelephonyManager mTelephonyManager;
    private final KeyguardUpdateMonitor mKeyguardUpdateMonitor;
    private final CarrierConfigTracker mCarrierConfigTracker;
    private final AirplaneModeInteractor mAirplaneModeInteractor;
    private final SubscriptionManagerProxy mSubscriptionManagerProxy;
    private final JavaAdapter mJavaAdapter;
    private final DemoModeController mDemoModeController;
    private final boolean mUseSmartisanStyle;
    private boolean mInDemoMode;

    private Job mAirplaneModeJob;

    private OperatorNameViewController(OperatorNameView view,
            DarkIconDispatcher darkIconDispatcher,
            TunerService tunerService,
            TelephonyManager telephonyManager,
            KeyguardUpdateMonitor keyguardUpdateMonitor,
            CarrierConfigTracker carrierConfigTracker,
            AirplaneModeInteractor airplaneModeInteractor,
            SubscriptionManagerProxy subscriptionManagerProxy,
            JavaAdapter javaAdapter,
            DemoModeController demoModeController) {
        super(view);
        mDarkIconDispatcher = darkIconDispatcher;
        mTunerService = tunerService;
        mTelephonyManager = telephonyManager;
        mKeyguardUpdateMonitor = keyguardUpdateMonitor;
        mCarrierConfigTracker = carrierConfigTracker;
        mAirplaneModeInteractor = airplaneModeInteractor;
        mSubscriptionManagerProxy = subscriptionManagerProxy;
        mJavaAdapter = javaAdapter;
        mDemoModeController = demoModeController;
        mUseSmartisanStyle = view.getResources().getBoolean(R.bool.config_smartisanStatusBar);
    }

    @Override
    protected void onViewAttached() {
        mDarkIconDispatcher.addDarkReceiver(mDarkReceiver);
        mAirplaneModeJob =
                mJavaAdapter.alwaysCollectFlow(
                        mAirplaneModeInteractor.isAirplaneMode(),
                        (isAirplaneMode) -> update());
        mTunerService.addTunable(mTunable, KEY_SHOW_OPERATOR_NAME);
        mKeyguardUpdateMonitor.registerCallback(mKeyguardUpdateMonitorCallback);
        if (mUseSmartisanStyle) mDemoModeController.addCallback(mDemoModeCommandReceiver);
    }

    @Override
    protected void onViewDetached() {
        mDarkIconDispatcher.removeDarkReceiver(mDarkReceiver);
        mAirplaneModeJob.cancel(null);
        mTunerService.removeTunable(mTunable);
        mKeyguardUpdateMonitor.removeCallback(mKeyguardUpdateMonitorCallback);
        if (mUseSmartisanStyle) mDemoModeController.removeCallback(mDemoModeCommandReceiver);
    }

    private void update() {
        if (mInDemoMode) return;
        if (mUseSmartisanStyle) {
            updateSmartisanCarriers();
            return;
        }
        SubInfo defaultSubInfo = getDefaultSubInfo();
        boolean showOperatorName =
                mCarrierConfigTracker
                        .getShowOperatorNameInStatusBarConfig(defaultSubInfo.getSubId())
                        && (mTunerService.getValue(KEY_SHOW_OPERATOR_NAME, 1) != 0);
        mView.update(
                showOperatorName,
                mTelephonyManager.isDataCapable(),
                mAirplaneModeInteractor.isAirplaneMode().getValue(),
                getDefaultSubInfo()
        );
    }

    private void updateSmartisanCarriers() {
        List<Integer> icons = new ArrayList<>();
        StringBuilder names = new StringBuilder();
        if (mTelephonyManager.isDataCapable()
                && !mAirplaneModeInteractor.isAirplaneMode().getValue()) {
            List<SubscriptionInfo> subscriptions = new ArrayList<>(
                    mKeyguardUpdateMonitor.getFilteredSubscriptionInfo());
            subscriptions.sort(Comparator.comparingInt(SubscriptionInfo::getSimSlotIndex));
            if (subscriptions.isEmpty()) {
                icons.add(R.drawable.smartisan_original_network_no_sim);
                names.append(mView.getContext().getString(
                        R.string.keyguard_missing_sim_message_short));
            }
            for (SubscriptionInfo info : subscriptions) {
                int state = mKeyguardUpdateMonitor.getSimState(info.getSubscriptionId());
                int icon = 0;
                if (state == TelephonyManager.SIM_STATE_PIN_REQUIRED
                        || state == TelephonyManager.SIM_STATE_PUK_REQUIRED) {
                    icon = R.drawable.smartisan_original_network_sim_pin_lock;
                } else if (state == TelephonyManager.SIM_STATE_READY) {
                    ServiceState service = mKeyguardUpdateMonitor.getServiceState(
                            info.getSubscriptionId());
                    if (service == null || (service.getState() != ServiceState.STATE_IN_SERVICE
                            && service.getDataRegistrationState() != ServiceState.STATE_IN_SERVICE)) {
                        icon = R.drawable.smartisan_original_network_sim_no_active;
                    } else {
                        String numeric = service.getOperatorNumeric();
                        if (TextUtils.isEmpty(numeric)
                                && info.getMccString() != null && info.getMncString() != null) {
                            numeric = info.getMccString() + info.getMncString();
                        }
                        icon = OperatorNameView.smartisanCarrierIcon(numeric);
                    }
                }
                if (icon != 0) icons.add(icon);
                if (!TextUtils.isEmpty(info.getCarrierName())) {
                    if (names.length() > 0) names.append(" / ");
                    names.append(info.getCarrierName());
                }
            }
        }
        mView.setSmartisanCarriers(icons, names);
    }

    private SubInfo getDefaultSubInfo() {
        int defaultSubId = mSubscriptionManagerProxy.getDefaultDataSubscriptionId();

        SubscriptionInfo sI = mKeyguardUpdateMonitor.getSubscriptionInfoForSubId(defaultSubId);
        return new SubInfo(
                sI.getSubscriptionId(),
                sI.getCarrierName(),
                mKeyguardUpdateMonitor.getSimState(defaultSubId),
                mKeyguardUpdateMonitor.getServiceState(defaultSubId));
    }

    /** Factory for constructing an {@link OperatorNameViewController}. */
    public static class Factory {
        private final TunerService mTunerService;
        private final TelephonyManager mTelephonyManager;
        private final KeyguardUpdateMonitor mKeyguardUpdateMonitor;
        private final CarrierConfigTracker mCarrierConfigTracker;
        private final AirplaneModeInteractor mAirplaneModeInteractor;
        private final SubscriptionManagerProxy mSubscriptionManagerProxy;
        private final JavaAdapter mJavaAdapter;
        private final DemoModeController mDemoModeController;

        @Inject
        public Factory(
                TunerService tunerService,
                TelephonyManager telephonyManager,
                KeyguardUpdateMonitor keyguardUpdateMonitor,
                CarrierConfigTracker carrierConfigTracker,
                AirplaneModeInteractor airplaneModeInteractor,
                SubscriptionManagerProxy subscriptionManagerProxy,
                JavaAdapter javaAdapter,
                DemoModeController demoModeController) {
            mTunerService = tunerService;
            mTelephonyManager = telephonyManager;
            mKeyguardUpdateMonitor = keyguardUpdateMonitor;
            mCarrierConfigTracker = carrierConfigTracker;
            mAirplaneModeInteractor = airplaneModeInteractor;
            mSubscriptionManagerProxy = subscriptionManagerProxy;
            mJavaAdapter = javaAdapter;
            mDemoModeController = demoModeController;
        }

        /** Create an {@link OperatorNameViewController}. */
        public OperatorNameViewController create(
                OperatorNameView view, DarkIconDispatcher darkIconDispatcher) {
            return new OperatorNameViewController(
                    view,
                    darkIconDispatcher,
                    mTunerService,
                    mTelephonyManager,
                    mKeyguardUpdateMonitor,
                    mCarrierConfigTracker,
                    mAirplaneModeInteractor,
                    mSubscriptionManagerProxy,
                    mJavaAdapter,
                    mDemoModeController);
        }
    }

    /**
     * Needed because of how {@link CollapsedStatusBarFragment} works.
     *
     * Ideally this can be done internally.
     **/
    public View getView() {
        return mView;
    }

    private final DarkIconDispatcher.DarkReceiver mDarkReceiver =
            (area, darkIntensity, tint) ->
                    mView.setCarrierTint(DarkIconDispatcher.getTint(area, mView, tint));

    private final TunerService.Tunable mTunable = (key, newValue) -> update();


    private final KeyguardUpdateMonitorCallback mKeyguardUpdateMonitorCallback =
            new KeyguardUpdateMonitorCallback() {
        @Override
        public void onRefreshCarrierInfo() {
            if (mInDemoMode) return;
            if (mUseSmartisanStyle) {
                updateSmartisanCarriers();
            } else {
                mView.updateText(getDefaultSubInfo());
            }
        }
    };

    private final DemoMode mDemoModeCommandReceiver = new DemoMode() {
        @Override
        public List<String> demoCommands() {
            return Arrays.asList(DemoMode.COMMAND_NETWORK, DemoMode.COMMAND_OPERATOR);
        }

        @Override
        public void onDemoModeStarted() {
            mInDemoMode = true;
            mView.setDemoMode(true);
        }

        @Override
        public void onDemoModeFinished() {
            mInDemoMode = false;
            mView.setDemoMode(false);
            update();
        }

        @Override
        public void dispatchDemoCommand(String command, Bundle args) {
            if (DemoMode.COMMAND_OPERATOR.equals(command)) {
                if (args.containsKey("name")) mView.setText(args.getString("name"));
                return;
            }
            if (!args.containsKey("carriers") && !args.containsKey("nosim")) return;
            List<Integer> icons = new ArrayList<>();
            CharSequence names = args.getString("carriernames", "");
            if ("true".equals(args.getString("nosim"))) {
                icons.add(R.drawable.smartisan_original_network_no_sim);
                names = mView.getContext().getString(R.string.keyguard_missing_sim_message_short);
            } else {
                String[] numerics = args.getString("carriers", "").split(",");
                for (int index = 0; index < Math.min(2, numerics.length); index++) {
                    int icon = OperatorNameView.smartisanCarrierIcon(numerics[index].trim());
                    if (icon != 0) icons.add(icon);
                }
            }
            mView.setSmartisanCarriers(icons, names);
        }
    };

    static class SubInfo {
        private final int mSubId;
        private final CharSequence mCarrierName;
        private final int mSimState;
        private final ServiceState mServiceState;

        private SubInfo(
                int subId,
                CharSequence carrierName,
                int simState,
                ServiceState serviceState) {
            mSubId = subId;
            mCarrierName = carrierName;
            mSimState = simState;
            mServiceState = serviceState;
        }

        int getSubId() {
            return mSubId;
        }

        boolean simReady() {
            return mSimState == TelephonyManager.SIM_STATE_READY;
        }

        CharSequence getCarrierName() {
            return mCarrierName;
        }

        boolean stateInService() {
            return mServiceState != null
                    && mServiceState.getState() == ServiceState.STATE_IN_SERVICE;
        }
    }
}
