package com.android.internal.statusbar;
import android.content.ComponentName;
import com.android.internal.statusbar.IR1TileRemovalProof;

/** Private subordinate endpoint of the exact status-bar registration, never a package-only channel. @hide */
interface IR1TileRemovalControl {
    IR1TileRemovalProof watch(int user, long serial, long managerGeneration, int fullUid,
            in ComponentName component, in IBinder managerToken);
}
