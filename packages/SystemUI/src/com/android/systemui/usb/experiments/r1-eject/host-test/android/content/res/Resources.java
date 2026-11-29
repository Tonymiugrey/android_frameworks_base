package android.content.res;
public class Resources {
 public boolean missing; public static class NotFoundException extends RuntimeException {}
 public int getIdentifier(String n,String type,String p){
  if(missing)return 0;
  switch(n){
   case "r1_usb_eject_action":return 1;case "r1_usb_eject_button": return 2;
   case "smartisan_notification_template_material_base":return 3;
   case "smartisan_notification_template_material_big_base":return 4;
   case "smartisan_notification_template_material_big_text":return 5;
   case "status_bar_latest_event_content":return 6;case "notification_main_column":return 7;
   case "r1_usb_storage_inserted":return 8;
  }throw new AssertionError(n);
 }
}