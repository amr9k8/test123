package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileSystemUtils;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class FreeSpaceNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static final String LOW_SPACE_ALERT = "1";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String notificationName = "FREE_SPACE_NOTIFIER";

   public FreeSpaceNotifier() {
      try {
         notifications.put("0", new JSONObject());
         notifications.put("1", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in instantiating class: FreeSpaceNotifier " + var2.getMessage());
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;
      JSONObject obj = new JSONObject();

      try {
         if (getTreshold() == null) {
            obj.put("ICON", NotificationConstants.Icon.WARNING);
            obj.put("MESSAGE", "ads.notification_center.disk_space_configure");
            obj.put("ACTION_TEXT", "ads.notification_center.configure_now");
            obj.put("ACTION", "configureDiskSpaceAlert");
            obj.put("NOTIFICATION_NAME", notificationName);
            obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
            obj.put("IS_ENABLED", true);
            isNotificationAvailable = true;
            notifications.put("0", obj);
         } else {
            notifications.getJSONObject("0").put("IS_ENABLED", false);
            if (calculateLowDiskSpace() > 0L) {
               obj.put("ICON", NotificationConstants.Icon.CRITICAL);
               obj.put("MESSAGE", "ads.notification_center.disk_cleanup_manual_message");
               obj.put("ACTION_TEXT", "ads.notification_center.recalculate");
               obj.put("ACTION", "recalculateDiskSpace");
               obj.put("NOTIFICATION_NAME", notificationName);
               obj.put("NOTIFICATION_ID", Integer.parseInt("1"));
               obj.put("IS_ENABLED", true);
               isNotificationAvailable = true;
               notifications.put("1", obj);
            } else {
               notifications.getJSONObject("1").put("IS_ENABLED", false);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return isNotificationAvailable;
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      Iterator it = notifications.keys();

      while (it.hasNext()) {
         JSONObject obj = notifications.getJSONObject((String)it.next());
         if (obj.optBoolean("IS_ENABLED")) {
            arr.put(obj);
         }
      }

      return arr;
   }

   @Override
   public Boolean setNotification(JSONObject obj) throws Exception {
      notifications.put(obj.optString("NOTIFICATION_ID"), obj);
      return true;
   }

   @Override
   public JSONObject notificationAction(JSONObject params) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      JSONObject status = new JSONObject();

      try {
         Long lowSpace = calculateLowDiskSpace();
         if (lowSpace > 0L) {
            status.put("eSTATUS", rb.getString("ads.notification_center.disk_space_low_status") + lowSpace.toString() + " MB");
         } else {
            status.put("sSTATUS", rb.getString("ads.notification_center.disk_space_above_treshold"));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return status;
   }

   public static void updateDiskSpaceConfiguration(Long treshold) {
      CommonUtil.setProductParamValue(Long.toString(CommonUtil.getProductId()), "DISK_SPACE_THRESHOLD_VALUE", treshold.toString());
   }

   public static Long calculateLowDiskSpace() {
      try {
         Long treshold = getTreshold();
         Long belowTresholdinKb = getFreeDiskSpace();
         return treshold - belowTresholdinKb / 1024L;
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static Long getTreshold() throws Exception {
      String tresholdValue = CommonUtil.getProductParamValue("DISK_SPACE_THRESHOLD_VALUE");
      return Long.parseLong(tresholdValue);
   }

   public static Long getFreeDiskSpace() throws IOException {
      return FileSystemUtils.freeSpaceKb(FilenameUtils.getPrefix(System.getProperty("server.dir")));
   }
}
