package android.app;
public class PendingIntent {
 public final boolean immutable; public final String creator;
 public PendingIntent(boolean i,String p){immutable=i;creator=p;}
 public boolean isImmutable(){return immutable;} public String getCreatorPackage(){return creator;}
}