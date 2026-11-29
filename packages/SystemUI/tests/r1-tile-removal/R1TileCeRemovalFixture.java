package com.android.systemui.qs.external;
import java.util.List;
import java.util.function.BooleanSupplier;
import static com.android.systemui.qs.external.R1TileCeStore.*;
import static com.android.systemui.qs.external.R1TileCeStore.Outcome.*;
public final class R1TileCeRemovalFixture {
    static final Owner OWNER=new Owner(0,41);
    static final String CUSTOM="custom(a.b/.Tile)";
    static int pass;
    static class H implements Disk,Authority {
        Page data;
        int writes;
        boolean live=true;
        final R1TileCeStore actor;
        H(String input){
            data=new Page(OWNER,1,Origin.IN_PLACE_QUIESCENT,new Legacy(input,null),input);
            actor=new R1TileCeStore(this,this);
        }
        public Page read(Owner o){return data;}
        public void write(Page p,BooleanSupplier guard){if(guard.getAsBoolean()){data=p;writes++;}}
        public boolean editable(Owner o){return live&&OWNER.equals(o);}
        public boolean seedAllowed(Source s){return false;}
        public Legacy readLegacy(Source s){throw new AssertionError();}
    }
    static void yes(boolean p,String n){if(!p)throw new AssertionError(n);pass++;System.out.println("PASS "+n);}
    public static void main(String[] args){
        H h=new H("quality|"+CUSTOM+"|other");
        var old=h.actor.read(OWNER);
        yes(h.actor.removeExact(OWNER,old,"a.b/a.b.Tile",()->true)==SAVED
                &&h.data.layout().equals("quality|other")&&h.data.revision()==2
                &&h.data.legacy().equals(old.legacy())&&h.writes==1,
                "remove exactly one real component, leave raw legacy and ordering alone");
        yes(h.actor.edit(OWNER,old,List.of(CUSTOM),()->true)==CONFLICT&&h.writes==1,
                "old editor cannot resurrect component after real same-lane removal");
        yes(h.actor.removeExact(OWNER,h.data,"a.b/.Tile",()->true)==INVALID&&h.writes==1,
                "absent target never writes twice");
        h=new H("quality|"+CUSTOM);
        yes(h.actor.removeExact(OWNER,h.data,"a.b/.Tile",()->false)==REFUSED&&h.writes==0,
                "replacing/identity unavailable never mutates store");
        yes(h.actor.removeExact(new Owner(10,41),h.data,"a.b/.Tile",()->true)==REFUSED&&h.writes==0,
                "another user never reaches same CE table");
        h=new H(CUSTOM+"|custom(a.b/a.b.Tile)");
        yes(h.actor.removeExact(OWNER,h.data,"a.b/.Tile",()->true)==INVALID&&h.writes==0,
                "ambiguous duplicate representation not silently cleaned");
        h=new H("base|"+CUSTOM);
        old=h.data;
        yes(h.actor.add(OWNER,old,"custom(c.d/.T)",()->true)==SAVED
                &&h.actor.removeExact(OWNER,old,"a.b/.Tile",()->true)==CONFLICT&&h.writes==1,
                "stale removal cannot overwrite newer external add");
        yes(h.actor.removeExact(OWNER,h.actor.read(OWNER),"a.b/.Tile",()->true)==SAVED
                &&h.data.layout().equals("base|custom(c.d/.T)")&&h.writes==2,
                "refreshed exact removal preserves later independently added tile");
        System.out.println("PASS "+pass+" same CE writer removal checks, no actual uninstall or device");
    }
}
