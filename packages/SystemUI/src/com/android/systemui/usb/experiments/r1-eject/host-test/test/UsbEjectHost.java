package test;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.widget.RemoteViews;
import com.android.systemui.r1.R1UsbEjectNotification;
public class UsbEjectHost {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static final String SYS="com.android.systemui";
 static void normal(int big){
  Context c=new Context(true); PendingIntent pi=new PendingIntent(true,SYS);
  Notification.Builder b=new Notification.Builder(3,big);
  Notification got=R1UsbEjectNotification.build(c,b,pi);
  check(got.originalBrowse==b.originalBrowse);
  check(got.small!=null && got.big!=null && got.small!=got.big);
  for(RemoteViews v:new RemoteViews[]{got.small,got.big}){
   check(v.child!=null && v.child.click==pi && SYS.equals(v.child.owner) && v.child.layout==1);
   check(v.margin==63f && v.flags==RemoteViews.FLAG_REAPPLY_DISALLOWED);
  }
  check("disk inserted".contentEquals(R1UsbEjectNotification.usbTitle(c,"disk")));
 }
 static void denied(Context c, PendingIntent pi, int small, int big) {
  Notification.Builder b=new Notification.Builder(small,big);
  Notification got=R1UsbEjectNotification.build(c,b,pi);
  check(got.small==null&&got.big==null&&got.originalBrowse==b.originalBrowse);
 }
 public static void main(String[] args){
  normal(4); normal(5); normal(0);
  PendingIntent ok=new PendingIntent(true,SYS);
  Context yes=new Context(true);
  denied(new Context(false),ok,3,4);
  denied(yes,new PendingIntent(false,SYS),3,4);
  denied(yes,new PendingIntent(true,"foreign"),3,4);
  denied(yes,null,3,4);
  denied(yes,ok,50,4);
  denied(yes,ok,3,50);
  yes.resources.missing=true;
  denied(yes,ok,3,4);
  check("disk".contentEquals(R1UsbEjectNotification.usbTitle(yes,"disk")));
  yes.resources.missing=false;
  RemoteViews.rejectAdd=true;
  denied(yes,ok,3,4);
  RemoteViews.rejectAdd=false;
  normal(5);
  System.out.println("PASS real helper: compact + big/base + big/text + optional expanded; repeated notice; unavailable resource; permission, immutable, creator and framework rejection; unmodified original browse.");
 }
}