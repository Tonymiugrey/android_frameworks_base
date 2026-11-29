package com.android.systemui.qs.external;

/** Exact routing and finality predicate for the A15 protected PMS notification. */
final class R1TileFullyRemovedEvidence {
    static boolean scoped(int originalUser,int originalUid,String originalPackage,int receivedUser,
            int extraUser,int extraUid,String receivedPackage, int observedSender,
            boolean fullyRemoved,boolean dataRemoved,boolean replacing,boolean archived,
            boolean systemUpdateUninstall){
        return originalUser>=0&&originalUid>=0&&originalUid/100_000==originalUser
                &&receivedUser==originalUser&&extraUser==originalUser&&extraUid==originalUid
                &&originalPackage!=null&&originalPackage.equals(receivedPackage)
                &&(observedSender==-1||observedSender==1000)
                &&fullyRemoved&&dataRemoved&&!replacing&&!archived&&!systemUpdateUninstall;
    }
}
