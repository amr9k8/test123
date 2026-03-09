package com.manageengine.ads.fw.notifications.browser.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.notifications.browser.BrowserNotification;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationConstants;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationHandler;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SecurityHardeningNotifier extends BrowserNotification implements BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static SecurityHardeningNotifier securityHardeningNotifier = null;
   private static String notificationName = "SECURITY_HARDENING_NOTIFIER";

   public static void notifyMessage(JSONObject notificationData) {
      try {
         Long userId = notificationData.optLong("USER_ID");
         ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getLocale(I18NUtil.getLocaleId(userId)));
         JSONObject browserNotification = new JSONObject();
         browserNotification.put(
            "NOTIFICATION_TITLE",
            MessageFormat.format(rb.getString("ads.browser_notification_center.secure_product.title"), notificationData.optInt("SECURE_PERCENTAGE"))
         );
         browserNotification.put(
            "NOTIFICATION_CONTENT",
            MessageFormat.format(rb.getString("ads.browser_notification_center.secure_product.content"), CommonUtil.getProductDisplayName())
         );
         browserNotification.put("USER_ID", userId);
         browserNotification.put("ICON_ID", notificationData.optString("ICON_ID"));
         browserNotification.put("NOTIFICATION_NAME", notificationName);
         browserNotification.put("NOTIFICATION_CENTER_ID", BrowserNotificationUtil.getBrowserNotificationCenterId(notificationName));
         browserNotification.put("NOTIFICATION_TYPE", notificationName);
         String onClickURL = CommonUtil.getProductParamValue("SECURITY_HARDENING_URL");
         if (onClickURL != null) {
            browserNotification.put("ONCLICK_URL", onClickURL);
         }

         if (securityHardeningNotifier == null) {
            securityHardeningNotifier = new SecurityHardeningNotifier();
         }

         List<Long> notificationIds = BrowserNotificationUtil.getBrowserNotificationIds(notificationName, userId);
         BrowserNotificationHandler.removeBrowserNotification(notificationIds);
         securityHardeningNotifier.notify(browserNotification);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   @Override
   public JSONObject onWebClientMessage(JSONObject webClientData) throws Exception {
      return null;
   }
}
