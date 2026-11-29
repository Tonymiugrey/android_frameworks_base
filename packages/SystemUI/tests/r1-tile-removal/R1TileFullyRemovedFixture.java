package com.android.systemui.qs.external;

public final class R1TileFullyRemovedFixture {
    static final int USER=10, UID=1010042, SYSTEM=1000;
    static int pass;
    static void ok(boolean p,String n){if(!p)throw new AssertionError(n);pass++;System.out.println("PASS "+n);}
    static boolean packet(int receiving,int extra,int uid,String pkg,int sender,
            boolean fully,boolean data,boolean replace,boolean archive,boolean systemUpdate){
        return R1TileFullyRemovedEvidence.scoped(USER,UID,"com.example.primary", receiving,
                extra,uid,pkg,sender,fully,data,replace,archive,systemUpdate);
    }
    public static void main(String[] args){
        String p="com.example.primary";
        ok(packet(USER,USER,UID,p,SYSTEM,true,true,false,false,false),"exact protected done event matches scoped original");
        ok(packet(USER,USER,UID,p,-1,true,true,false,false,false),
                "unshared sender metadata does not invent a system identity; PMS witness still mandatory before write");
        ok(!packet(USER,USER,UID,p,UID,true,true,false,false,false),"known non-system sender refused");
        ok(!packet(USER,USER,UID,p,-10000,true,true,false,false,false),"only actual INVALID_UID sentinel can mean absent sender");
        ok(!packet(0,USER,UID,p,SYSTEM,true,true,false,false,false),"delivery user mismatch refused");
        ok(!packet(USER,0,UID,p,SYSTEM,true,true,false,false,false),"extra target user mismatch refused");
        ok(!packet(USER,-10000,UID,p,SYSTEM,true,true,false,false,false),"unscoped target user not accepted");
        ok(!packet(USER,USER,10042,p,SYSTEM,true,true,false,false,false),"appId alone does not stand for full UID");
        ok(!packet(USER,USER,UID,"com.example.different",SYSTEM,true,true,false,false,false),"same UID in other package refused");
        ok(!packet(USER,USER,UID,p,SYSTEM,false,true,false,false,false),"ordinary package change not final proof");
        ok(!packet(USER,USER,UID,p,SYSTEM,true,false,false,false,false),"removed but retain data is not selected");
        ok(!packet(USER,USER,UID,p,SYSTEM,true,true,true,false,false),"active replacement not removed");
        ok(!packet(USER,USER,UID,p,SYSTEM,true,true,false,true,false),"archive preserves existing slot");
        ok(!packet(USER,USER,UID,p,SYSTEM,true,true,false,false,true),"system update rollback preserves slot");
        System.out.println("PASS "+pass+" protection-bound packet validations; no real broadcast");
    }
}
