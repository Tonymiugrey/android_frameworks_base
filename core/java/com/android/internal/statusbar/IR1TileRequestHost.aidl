package com.android.internal.statusbar;

import android.content.ComponentName;
import com.android.internal.statusbar.IR1TileRequestHandle;
import com.android.internal.statusbar.IR1TileRemovalControl;

/** Private paired route. Does not append to or reorder IStatusBar transactions. @hide */
oneway interface IR1TileRequestHost {
    void request(int callingUid, int userId, long userSerial, long foregroundEpoch, long requestId,
            in ComponentName component, in CharSequence label, in IR1TileRequestHandle handle);
    void cancel(int userId, long userSerial, long foregroundEpoch, long requestId);
    /** Optional protected native final-removal witness, after exact sidecar pairing. */
    void onRemovalControl(in IR1TileRemovalControl control);
}
