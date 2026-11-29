package com.android.systemui.statusbar;

import java.util.Objects;

/** Exactly the sole main-lane slot used by the paired future CommandQueue. */
final class R1TilePairedUiSlot<K,E> {
    private K key;
    private E entry;
    E peek(){return entry;}
    boolean admit(K claim,E value){
        if(claim==null||value==null||entry!=null)return false;
        key=claim;entry=value;return true;
    }
    E cancel(K expected){
        if(expected==null||!Objects.equals(expected,key))return null;
        E previous=entry;
        entry=null;key=null;return previous;
    }
}
