package android.content; import android.content.res.Resources;
public class Context {
 public final boolean allowed; public final Resources resources=new Resources();
 public Context(boolean allowed){this.allowed=allowed;}
 public String getPackageName(){return "com.android.systemui";}
 public int checkSelfPermission(String p){ if(!"android.permission.MOUNT_UNMOUNT_FILESYSTEMS".equals(p))throw new AssertionError(p);return allowed?0:-1;}
 public Resources getResources(){return resources;}
 public String getString(int id,Object...args){if(id==8)return args[0]+" inserted";throw new Resources.NotFoundException();}
}