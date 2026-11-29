package com.android.internal.statusbar;

/** Synchronous capability scoped to one existing status-bar registration and request. @hide */
interface IR1TileRequestHandle {
    boolean isCurrent(int userId, long userSerial, long foregroundEpoch, long requestId);
    boolean finish(int userId, long userSerial, long foregroundEpoch, long requestId, int result);
}
