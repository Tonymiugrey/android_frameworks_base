package com.android.systemui.statusbar;

public final class R1TilePairedUiFixture {
    record K(int user,long serial,long epoch,long id) {}
    static int pass;
    static void ok(boolean cond,String name){if(!cond)throw new AssertionError(name);pass++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        var slot=new R1TilePairedUiSlot<K,Object>();
        var old=new K(0,41,1,14);var next=new K(0,41,2,15);
        var a=new Object();var b=new Object();
        ok(slot.admit(old,a)&&!slot.admit(next,b)&&slot.peek()==a,"another incoming request never overwrites existing prompt");
        ok(slot.cancel(new K(10,41,1,14))==null&&slot.peek()==a,"foreign user cannot cancel UI slot");
        ok(slot.cancel(new K(0,42,1,14))==null&&slot.peek()==a,"serial mismatch cannot cancel UI slot");
        ok(slot.cancel(old)==a&&slot.admit(next,b),"exact old cancel opens capacity for replacement");
        ok(slot.cancel(old)==null&&slot.peek()==b,"queued old same-package cancel cannot dismiss new prompt");
        ok(slot.cancel(new K(0,41,1,15))==null&&slot.peek()==b,"wrong epoch at same request ID cannot dismiss new prompt");
        ok(slot.cancel(next)==b&&slot.cancel(next)==null,"current exact cancel consumes once");
        System.out.println("PASS "+pass+" actual main-lane UI slot checks, synthetic source");
    }
}
