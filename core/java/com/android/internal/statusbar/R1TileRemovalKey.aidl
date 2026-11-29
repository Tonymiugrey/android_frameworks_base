package com.android.internal.statusbar;
import android.content.ComponentName;

/** Immutable by convention; server stores a separate value record and checks all echoed fields. @hide */
parcelable R1TileRemovalKey {
    int user;
    long serial;
    long ownerEpoch;
    long watchId;
    long managerGeneration;
    int appUid;
    ComponentName component;
    IBinder managerToken;
}
