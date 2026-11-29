package com.android.internal.statusbar;
import com.android.internal.statusbar.R1TileRemovalKey;

/** Capability from the registered, authorized bar role for one originally installed tile. @hide */
interface IR1TileRemovalProof {
    R1TileRemovalKey key();
    boolean noteProtectedFinal(in R1TileRemovalKey key, String packageName, int targetUser,
            int extraUser, int fullUid, int senderUid, boolean fullyRemoved, boolean dataRemoved,
            boolean replacing, boolean archived, boolean systemUpdate);
    boolean mayCommit(in R1TileRemovalKey key);
    boolean finishReadBack(in R1TileRemovalKey key, long revision);
    void retire(in R1TileRemovalKey key);
}
