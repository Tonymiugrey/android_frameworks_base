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

package android.telephony;

import static org.junit.Assert.assertEquals;

import android.os.Parcel;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SignalStrengthSmartisanTest {
    private static final int UNKNOWN = CellInfo.UNAVAILABLE;

    @Test
    public void lteUsesOriginalFiveBarThresholdsAndServiceBoost() {
        int[] rsrp = {-140, -131, -130, -116, -115, -111, -110, -106, -105, -101, -100, -44};
        int[] levels = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
        for (int i = 0; i < rsrp.length; i++) {
            assertEquals(levels[i], with(lte(rsrp[i])).getSmartisanLevel(null));
        }
        ServiceState service = new ServiceState();
        service.setArfcnRsrpBoost(10);
        assertEquals(3, with(lte(-116)).getSmartisanLevel(service));
        assertEquals(0, new SignalStrength().getSmartisanLevel(null));
    }

    @Test
    public void gsmAndWcdmaKeepDifferentLowAsuRules() {
        int[] asu = {0, 2, 3, 4, 5, 6, 7, 8, 9, 12, 13, 31};
        int[] gsm = {1, 1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
        int[] wcdma = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
        for (int i = 0; i < asu.length; i++) {
            int rssi = -113 + 2 * asu[i];
            assertEquals(gsm[i], with(new CellSignalStrengthGsm(rssi, UNKNOWN, UNKNOWN))
                    .getSmartisanLevel(null));
            assertEquals(wcdma[i], with(new CellSignalStrengthWcdma(
                    rssi, UNKNOWN, UNKNOWN, UNKNOWN)).getSmartisanLevel(null));
        }
    }

    @Test
    public void tdscdmaUsesRscpThresholds() {
        int[] rscp = {-120, -109, -108, -104, -103, -100, -99, -96, -95, -88, -87, -24};
        int[] levels = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5};
        for (int i = 0; i < rscp.length; i++) {
            assertEquals(levels[i], with(new CellSignalStrengthTdscdma(
                    UNKNOWN, UNKNOWN, rscp[i])).getSmartisanLevel(null));
        }
    }

    @Test
    public void cdmaEvdoUsesWeakerNonzeroReading() {
        assertEquals(2, with(cdma(-87, -103)).getSmartisanCdmaEvdoLevel());
        assertEquals(4, with(cdma(-95, UNKNOWN)).getSmartisanCdmaEvdoLevel());
        assertEquals(3, with(cdma(UNKNOWN, -99)).getSmartisanCdmaEvdoLevel());
        assertEquals(3, with(cdma(-120, -99)).getSmartisanCdmaEvdoLevel());
        assertEquals(0, new SignalStrength().getSmartisanCdmaEvdoLevel());
        assertEquals(2, with(cdma(-87, -103)).getSmartisanLevel(null));
    }

    @Test
    public void nrUsesSsRsrpThresholds() {
        int[] rsrp = {-140, -130, -115, -110, -105, -100, -44};
        int[] levels = {0, 1, 2, 3, 4, 5, 5};
        for (int i = 0; i < rsrp.length; i++) {
            assertEquals(levels[i], with(nr(rsrp[i])).getSmartisanLevel(null));
        }
    }

    @Test
    public void primaryRatSelectionRetainsLtePreferenceInNsa() {
        SignalStrength strength = new SignalStrength(new CellSignalStrengthCdma(),
                new CellSignalStrengthGsm(), new CellSignalStrengthWcdma(),
                new CellSignalStrengthTdscdma(), lte(-115), nr(-100));
        assertEquals(2, strength.getSmartisanLevel(null));
    }

    @Test
    public void parcelRoundTripNeedsNoNewStoredFields() {
        SignalStrength strength = with(lte(-105));
        Parcel parcel = Parcel.obtain();
        try {
            strength.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            assertEquals(4, SignalStrength.CREATOR.createFromParcel(parcel)
                    .getSmartisanLevel(null));
        } finally {
            parcel.recycle();
        }
    }

    @Test
    public void legacyLevelKeepsItsPlatformContract() {
        CellSignalStrengthLte lte = lte(-105);
        SignalStrength strength = with(lte);
        assertEquals(lte.getLevel(), strength.getLevel());
        assertEquals(4, strength.getSmartisanLevel(null));
    }

    private static CellSignalStrengthLte lte(int rsrp) {
        return new CellSignalStrengthLte(UNKNOWN, rsrp, UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN);
    }

    private static CellSignalStrengthNr nr(int rsrp) {
        return new CellSignalStrengthNr(UNKNOWN, UNKNOWN, UNKNOWN, rsrp, UNKNOWN, UNKNOWN);
    }

    private static CellSignalStrengthCdma cdma(int cdmaDbm, int evdoDbm) {
        return new CellSignalStrengthCdma(cdmaDbm, UNKNOWN, evdoDbm, UNKNOWN, UNKNOWN);
    }

    private static SignalStrength with(CellSignalStrength cell) {
        return new SignalStrength(
                cell instanceof CellSignalStrengthCdma ? (CellSignalStrengthCdma) cell
                        : new CellSignalStrengthCdma(),
                cell instanceof CellSignalStrengthGsm ? (CellSignalStrengthGsm) cell
                        : new CellSignalStrengthGsm(),
                cell instanceof CellSignalStrengthWcdma ? (CellSignalStrengthWcdma) cell
                        : new CellSignalStrengthWcdma(),
                cell instanceof CellSignalStrengthTdscdma ? (CellSignalStrengthTdscdma) cell
                        : new CellSignalStrengthTdscdma(),
                cell instanceof CellSignalStrengthLte ? (CellSignalStrengthLte) cell
                        : new CellSignalStrengthLte(),
                cell instanceof CellSignalStrengthNr ? (CellSignalStrengthNr) cell
                        : new CellSignalStrengthNr());
    }
}
