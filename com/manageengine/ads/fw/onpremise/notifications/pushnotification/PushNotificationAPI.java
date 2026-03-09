package com.manageengine.ads.fw.onpremise.notifications.pushnotification;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class PushNotificationAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile PushNotificationAPI instance = null;

   private PushNotificationAPI() {
   }

   public static PushNotificationAPI getInstance() {
      if (instance == null) {
         synchronized (PushNotificationAPI.class) {
            if (instance == null) {
               instance = new PushNotificationAPI();
            }
         }
      }

      return instance;
   }

   public void getPushNotification(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseJSON = new JSONObject();

      try {
         HttpSession session = request.getSession();
         boolean isNotificationClosed = session.getAttribute("PUSH_NOTIFICATION_CLOSED") != null
            ? (Boolean)session.getAttribute("PUSH_NOTIFICATION_CLOSED")
            : false;
         if (!isNotificationClosed) {
            String userLocale = I18NUtil.getLocale(request).toString();
            userLocale = userLocale != null ? userLocale : "en_US";
            Long userId = AuthUtil.getUserCredential().getUserId();
            responseJSON = PushNotificationHandler.getPushNotification(userId, userLocale);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in PushNotificationAPI.getPushNotification(): ", (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, responseJSON.toString());
   }

   public void updateNotificationViewStatus(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long statusFlag = Long.parseLong(request.getParameter("STATUS_FLAG"));
         if (statusFlag.equals(PushNotificationConstants.STATUS_REMIND)) {
            request.getSession().setAttribute("PUSH_NOTIFICATION_CLOSED", true);
         } else {
            Long notificationId = Long.parseLong(request.getParameter("NOTIFICATION_ID"));
            Long userId = AuthUtil.getUserCredential().getUserId();
            String severity = request.getParameter("SEVERITY");
            if (statusFlag.equals(PushNotificationConstants.STATUS_VIEWED)) {
               PushNotificationHandler.updateViewCount(notificationId, userId);
            }

            if (!severity.equals("IMPORTANT")) {
               request.getSession().setAttribute("PUSH_NOTIFICATION_CLOSED", true);
            }

            PushNotificationHandler.addNotifierAudit(userId, statusFlag, notificationId, severity);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in PushNotificationAPI.updateNotificationViewStatus(): ", (Throwable)var7);
      }
   }
}
