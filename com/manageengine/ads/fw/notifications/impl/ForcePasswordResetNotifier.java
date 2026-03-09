package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ForcePasswordResetNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static String notificationName = "PASSWORD_RESET_NOTIFIER";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public ForcePasswordResetNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in instantiating class: ForcePasswordResetNotifier " + var2.getMessage());
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;
      new JSONObject();

      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         Properties prop = CommonUtil.getLoginProperties(userId, "USER_ID");
         String loginName = prop.getProperty("NAME");
         ArrayList<String> users = new ArrayList<>();
         if (UserHandler.isDefaultAdmin(userId)) {
            for (int i = 0; i < defaultAccounts.length(); i++) {
               JSONObject userObject = defaultAccounts.getJSONObject(i);
               if (!ForcePasswordResetHandler.isDefaultPasswordChanged(userObject)) {
                  users.add(userObject.optString("USER_NAME", null));
               }
            }

            if (users != null && !users.isEmpty()) {
               JSONObject obj = this.getNotificationDetails(userId, users);
               isNotificationAvailable = true;
            }
         } else if (!ForcePasswordResetHandler.isDefaultPasswordChanged(
            JSONUtil.getJSONObject(adsobject.getProductDataProviderImpl().getAllDefaultAccounts(), "USER_NAME", loginName)
         )) {
            JSONObject var12 = this.getNotificationDetails(userId, null);
            isNotificationAvailable = true;
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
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
      throw new UnsupportedOperationException("Not supported yet.");
   }

   public JSONObject getNotificationDetails(Long userId, ArrayList users) throws Exception {
      JSONObject obj = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
      obj.put("ICON", NotificationConstants.Icon.CRITICAL);
      if (users != null && !users.isEmpty()) {
         obj.put(
            "MESSAGE",
            MessageFormat.format(
               rb.getString("ads.notification_center.defaultpassword.change_for_all_users"), users.toString().replace("[", "(").replace("]", ")")
            )
         );
      } else {
         obj.put("MESSAGE", "ads.notification_center.defaultpassword.change");
      }

      obj.put("ACTION_TEXT", "ads.admin.personalize.change_pwd.changeNow");
      obj.put("ACTION", "changePassword");
      obj.put("NOTIFICATION_NAME", notificationName);
      obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
      obj.put("IS_ENABLED", true);
      obj.put("IS_DISMISSABLE", false);
      notifications.put("0", obj);
      return obj;
   }

   public String getNotificationName() {
      return notificationName;
   }
}
