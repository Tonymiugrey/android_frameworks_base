package com.android.server.am;

import java.util.Objects;
import java.util.function.Supplier;

/** system_server owner lane. Call transitions only from real UserController ownership edges. */
public final class R1TileForegroundEpoch {
    public record Owner(int user,long serial,long generation) {}
    private static final class SystemOwner {
        static final R1TileForegroundEpoch INSTANCE=new R1TileForegroundEpoch();
    }
    public static boolean productOptIn(){return false;}
    public static R1TileForegroundEpoch system(){return SystemOwner.INSTANCE;}
    private long epoch;
    private Owner stable;

    public synchronized void switching(){
        stable=null;
        if(epoch<Long.MAX_VALUE)epoch++;
    }
    public synchronized void settled(int user,long serial){
        if(user<0||serial<0||epoch==Long.MAX_VALUE)return;
        if(stable!=null&&stable.user()==user&&stable.serial()==serial)return;
        if(stable!=null&&epoch<Long.MAX_VALUE)epoch++;
        if(epoch<Long.MAX_VALUE)stable=new Owner(user,serial,epoch);
    }
    public synchronized Owner snapshot(){return stable;}
    public synchronized long revision(){return epoch;}

    /** Only contained ledger state transition under this lock: never PM, Binder, I/O or callbacks. */
    public synchronized <T> T ifCurrent(Owner expected,Supplier<T> transition,T refused){
        return expected!=null&&Objects.equals(stable,expected)?transition.get():refused;
    }
}
