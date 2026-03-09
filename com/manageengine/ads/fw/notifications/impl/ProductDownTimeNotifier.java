package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.Collection;
import java.util.Iterator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProductDownTimeNotifier implements NotificationConstants, NotificationInterface {
   private static final String DOWNTIME_NOTIFIER = "0";
   private static ExecutorService exec = Executors.newFixedThreadPool(1);
   private static String notificationName = "PRODUCT_DOWN_NOTIFIER";
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static JSONObject productStatus = new JSONObject();
   private static JSONObject notification = new JSONObject();

   public ProductDownTimeNotifier() {
      initializeProductStatus();
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getLocale(I18NUtil.getLocaleId(userId)));
      JSONObject obj = new JSONObject();
      JSONArray prod = getInActiveProducts();
      StringBuffer content = new StringBuffer();
      int len = prod.length();
      if (len > 0) {
         int i = 0;

         while (i < len) {
            content.append(prod.get(i++));
            if (i < len) {
               content.append("&#44;&nbsp;");
            }
         }

         content.append(len == 1 ? rb.getString("ads.notification_center.component_is_down") : rb.getString("ads.notification_center.component_are_down"));
         obj.put("ICON", NotificationConstants.Icon.WARNING);
         obj.put("NOTIFICATION_HEADER", rb.getString("ads.browser_notification_center.product_down_notification"));
         obj.put("MESSAGE", content.toString());
         obj.put("ACTION_TEXT", (Collection)null);
         obj.put("ACTION", (Collection)null);
         obj.put("NOTIFICATION_NAME", notificationName);
         obj.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(NotificationConstants.Icon.WARNING)));
         obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
         obj.put("IS_ENABLED", true);
         obj.put("IS_DISMISSABLE", true);
         obj.put("DISABLE_MSG_ENCODE", true);
         notification.put("0", obj);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      arr.put(notification.getJSONObject("0"));
      return arr;
   }

   @Override
   public Boolean setNotification(JSONObject obj) throws Exception {
      JSONArray arr = new JSONArray(obj.optString("PRODUCT_STATUS", new JSONArray().toString()));

      for (int i = 0; i < arr.length(); i++) {
         JSONObject statusObj = new JSONObject(arr.getString(i));
         Long pId = statusObj.getLong("PRODUCT_ID");
         Boolean status = statusObj.getBoolean("DOWN_STATUS");
         productStatus.put(Long.toString(pId), status);
      }

      return true;
   }

   @Override
   public JSONObject notificationAction(JSONObject params) throws Exception {
      this.setNotification(params);
      this.notifyBrowserNotification(params);
      return new JSONObject();
   }

   private void notifyBrowserNotification(JSONObject params) {
      try {
         if (params.optBoolean("IS_BROWSER_NOTIFICATION_ENABLED", false) && params.has("HTTP_SESSION") && params.has("USER_ID")) {
            Long userId = params.getLong("USER_ID");
            HttpSession httpSession = (HttpSession)params.get("HTTP_SESSION");
            if (this.isNotificationAvailable(userId)) {
               JSONArray notificationList = this.getNotification(params.getLong("USER_ID"));

               for (int i = 0; i < notificationList.length(); i++) {
                  JSONObject notificationData = notificationList.getJSONObject(i);
                  String notficationMessage = notificationData.optString("MESSAGE", null);
                  if (!isDownTimeNotificationShown((HttpSession)params.get("HTTP_SESSION"), notficationMessage)) {
                     notificationData.put("USER_ID", userId);
                     com.manageengine.ads.fw.notifications.browser.impl.ProductDownTimeNotifier.notifyMessage(notificationData);
                     setNotificationSessionAudit(httpSession, notficationMessage);
                  }
               }
            } else {
               this.deleteNotificationSessionAudit(httpSession);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   private void deleteNotificationSessionAudit(HttpSession httpSession) {
      if (httpSession.getAttribute("LAST_SHOWN_DOWNTIME_NOTIFICATION") != null) {
         httpSession.removeAttribute("LAST_SHOWN_DOWNTIME_NOTIFICATION");
      }
   }

   private static void setNotificationSessionAudit(HttpSession httpSession, String message) {
      httpSession.setAttribute("LAST_SHOWN_DOWNTIME_NOTIFICATION", message);
   }

   private static boolean isDownTimeNotificationShown(HttpSession httpSession, String notificationContent) {
      String lastShownMsg = (String)httpSession.getAttribute("LAST_SHOWN_DOWNTIME_NOTIFICATION");
      return lastShownMsg != null && lastShownMsg.equals(notificationContent);
   }

   private static JSONArray getInActiveProducts() throws Exception {
      JSONArray arr = new JSONArray();
      Iterator it = productStatus.keys();

      while (it.hasNext()) {
         Long pId = Long.parseLong((String)it.next());
         if (CommonUtil.isProductIntegrated(pId) && CommonUtil.isProductActivated(pId) && productStatus.getBoolean(Long.toString(pId))) {
            arr.put(CommonUtil.getProductDisplayName(pId));
         }
      }

      return arr;
   }

   private static void initializeProductStatus() {
      try {
         JSONObject productsettings = JumpToHandler.getProductSettingsWOP();
         Iterator<String> keys = productsettings.keys();

         while (keys.hasNext()) {
            JSONObject productAttributes = productsettings.getJSONObject(keys.next());
            productStatus.put(productAttributes.optString("PRODUCT_ID"), false);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }
}
