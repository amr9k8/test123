package com.manageengine.ads.fw.notifications;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class NotificationAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile NotificationAPI instance = null;

   private NotificationAPI() {
   }

   public static NotificationAPI getInstance() {
      if (instance == null) {
         synchronized (NotificationAPI.class) {
            if (instance == null) {
               instance = new NotificationAPI();
            }
         }
      }

      return instance;
   }

   public String getAllNotifications(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject notifications = new JSONObject();
         Long loggedOnUserId = AuthUtil.getUserCredential().getUserId();
         notifications.put("NOTIFICATIONS", NotificationHandler.getAllNotifications(loggedOnUserId));
         CommonUtil.setResponseText(response, notifications.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String getCriticalNotifications(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject notifications = new JSONObject();
         Long loggedOnUserId = AuthUtil.getUserCredential().getUserId();
         notifications.put("NOTIFICATIONS", NotificationHandler.getCriticalNotifications(loggedOnUserId));
         CommonUtil.setResponseText(response, notifications.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public String getNotification(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject notification = new JSONObject();
         String notificationName = request.getParameter("NOTIFICATION_NAME");
         Long loggedOnUserId = AuthUtil.getUserCredential().getUserId();
         notification.put(notificationName, NotificationHandler.getNotification(notificationName, loggedOnUserId));
         CommonUtil.setResponseText(response, "application/json", notification.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String executeAction(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject params = new JSONObject();
      params.put("NOTIFICATION_NAME", request.getParameter("NOTIFICATION_NAME"));
      params.put("HTTP_SESSION", request.getSession());
      Long loggedOnUserId = UserHandler.getUserId();
      params.put("USER_ID", loggedOnUserId);
      String notificationParams = request.getParameter("NOTIFICATION_PARAMS");
      if (notificationParams != null) {
         JSONObject parameter = new JSONObject(notificationParams);
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            params.put(pName, parameter.get(pName).toString());
         }
      }

      JSONObject status = NotificationHandler.executeAction(params);
      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   public String remoteNotification(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         Long pId = Long.parseLong(request.getParameter("PRODUCT_ID"));
         String notificationName = request.getParameter("NOTIFICATION_NAME");
         String notificationParams = request.getParameter("NOTIFICATION_PARAMS");
         if (notificationParams != null) {
            status = NotificationHandler.remoteNotification(pId, notificationName, notificationParams);
         }

         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      return null;
   }
}
