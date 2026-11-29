package android.widget; import android.app.PendingIntent;
public class RemoteViews {
 public static final int MARGIN_END=5, FLAG_REAPPLY_DISALLOWED=1;
 public static boolean rejectAdd;
 public final String owner; public final int layout; public RemoteViews child; public PendingIntent click; public int flags; public float margin;
 public RemoteViews(String p,int l){owner=p;layout=l;}
 public int getLayoutId(){return layout;}
 public RemoteViews clone(){return new RemoteViews(owner,layout);}
 public void setOnClickPendingIntent(int view,PendingIntent pi){if(view!=2)throw new AssertionError(); click=pi;}
 public void setViewLayoutMargin(int v,int side,float m,int u){if(v!=7||side!=5||u!=1)throw new AssertionError();margin=m;}
 public void addView(int p,RemoteViews b){if(rejectAdd)throw new SecurityException("fixture denied");if(p!=6||child!=null)throw new AssertionError();child=b;}
 public void addFlags(int flag){flags|=flag;}
}