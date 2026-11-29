package com.android.server.statusbar;

import com.android.server.am.R1TileForegroundEpoch;
import com.android.server.am.R1TileForegroundEpoch.Owner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import static com.android.server.statusbar.R1TileRequestLedger.*;

public final class R1TilePairedLedgerFixture {
    static final int SYSUI=10110, APP=10220;
    static final String TILE="a.b/.Tile";
    static int pass;
    static void ok(boolean x,String n){if(!x)throw new AssertionError(n);pass++;System.out.println("PASS "+n);}
    public static void main(String[] args)throws Exception{
        var u=new R1TileForegroundEpoch();
        var m=new R1TileRequestLedger(u);
        var peer=new Bar(SYSUI,new Object());
        m.replace(peer);
        ok(u.snapshot()==null&&m.offer(null,peer,APP,TILE)==null,"unstable initial source cannot issue native ticket");
        u.settled(0,41);
        var a=u.snapshot(); var r=m.offer(a,peer,APP,TILE);
        ok(r!=null&&m.isCurrent(r,SYSUI,r.key()),"stable user grants exact new server request");
        ok(m.offer(a,peer,APP,"a.b/.Other")==null,"same package pending paired request remains exclusive");
        ok(m.offer(a,peer,1_010_220,TILE)==null,"foreign UID rejected without rewriting user");
        ok(!m.isCurrent(r,APP,r.key())&&m.finish(r,APP,r.key(),3)==null,"app cannot consume current bar's capability");
        ok(!m.isCurrent(r,SYSUI,new Key(new Owner(0,42,a.generation()),r.key().id())),
                "serial mismatch cannot admit");
        ok(!m.isCurrent(r,SYSUI,new Key(a,r.key().id()+1)),"wrong request ID cannot admit");
        ok(m.finish(r,SYSUI,r.key(),2)==null&&m.isCurrent(r,SYSUI,r.key()),
                "unimplemented CE commit cannot advertise added");
        ok(!m.cancelLegacyPackage("a.b")&&m.isCurrent(r,SYSUI,r.key()),
                "old package-only cancel never consumes a new paired record");
        u.switching();
        ok(!m.isCurrent(r,SYSUI,r.key())&&m.offer(a,peer,APP,TILE)==null
                &&m.finish(r,SYSUI,r.key(),3)==null,"pre-switch invalidate runs before positive validation");
        u.settled(10,51); u.switching(); u.settled(0,41);
        var a2=u.snapshot();
        var newSame=m.offer(a2,peer,APP,TILE);
        ok(a2.generation()!=a.generation()&&newSame!=null&&m.isCurrent(newSame,SYSUI,newSame.key()),
                "ABA switch to same user and serial still different true authority epoch");
        ok(m.finish(r,SYSUI,r.key(),3)==null&&m.isCurrent(newSame,SYSUI,newSame.key()),
                "old callback cannot clear same-package successor");
        ok(m.cancel(r)&&m.isCurrent(newSame,SYSUI,newSame.key())&&!m.cancel(r),
                "server exact timeout retires just the old request once");
        ok(m.finish(newSame,SYSUI,newSame.key(),3)!=null
                &&m.finish(newSame,SYSUI,newSame.key(),3)==null,"matching result consumes only exact new record once");
        var oldBarRequest=m.offer(a2,peer,APP,TILE);
        var newPeer=new Bar(SYSUI,peer.registration());
        var blocked=m.replace(newPeer);
        ok(blocked.size()==1&&blocked.get(0)==oldBarRequest,
                "peer reset hands back only exact retired record and original callback");
        var successor=m.offer(a2,newPeer,APP,TILE);
        ok(oldBarRequest!=null&&successor!=null&&!m.cancel(oldBarRequest)
                &&m.finish(oldBarRequest,SYSUI,oldBarRequest.key(),3)==null
                &&m.isCurrent(successor,SYSUI,successor.key()),"same UID and binder string cannot bypass replaced registration");
        ok(m.cancel(successor)&&m.finish(successor,SYSUI,successor.key(),3)==null,
                "exact cancellation wins an already queued result");
        var r2=m.offer(a2,newPeer,APP,TILE);
        ok(r2.key().id()>successor.key().id(),"server never reuses IDs across request/registration incarnations");
        var results=new AtomicReference<Finished>();
        u.switching();
        Thread waiter=new Thread(()->results.set(m.finish(r2,SYSUI,r2.key(),3)));
        waiter.start();waiter.join();
        ok(results.get()==null,"result crossing the authoritative switch lock cannot win later");
        System.out.println("PASS "+pass+" paired server ledger checks, no device IPC or CE write");
    }
}
