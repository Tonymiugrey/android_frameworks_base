package android.app; import android.widget.RemoteViews;
public class Notification {
 public final RemoteViews small,big; public final Object originalBrowse;
 public Notification(RemoteViews s,RemoteViews b,Object browse){small=s;big=b;originalBrowse=browse;}
 public static class Builder {
  public final RemoteViews builtSmall,builtBig; public final Object originalBrowse=new Object();
  public RemoteViews small,big;
  public Builder(int s, int b){builtSmall=new RemoteViews("android",s);builtBig=b==0?null:new RemoteViews("android",b);}
  public RemoteViews createContentView(){return builtSmall;}
  public RemoteViews createBigContentView(){return builtBig;}
  public Builder setCustomContentView(RemoteViews v){small=v;return this;}
  public Builder setCustomBigContentView(RemoteViews v){big=v;return this;}
  public Notification build(){return new Notification(small,big,originalBrowse);}
 }
}