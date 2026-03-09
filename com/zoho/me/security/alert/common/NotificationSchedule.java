package com.zoho.me.security.alert.common;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.me.security.alert.bean.PullNotificationHandler;
import java.util.Properties;
import java.util.logging.Logger;
import org.json.JSONObject;

public class NotificationSchedule implements Task {
   private static final Logger LOGGER = Logger.getLogger(NotificationSchedule.class.getName());

   public void executeTask(TaskContext context) throws TaskExecutionException {
      PullNotificationHandler pnh = null;

      try {
         Properties secProp = Config.getInstance().getConfig();
         pnh = (PullNotificationHandler)Class.forName(secProp.getProperty("notification_handler")).newInstance();
         Notification notify = new Notification();
         JSONObject notificationObj = null;
         if (pnh.getFilterByField() != null) {
            notificationObj = notify.getNotification(pnh.getProductName(), pnh.getFilterByField(), pnh.getFilterByFieldValue(), pnh.getNotificationType());
         } else {
            notificationObj = notify.getAllNotification(pnh.getProductName(), pnh.getNotificationType());
         }

         pnh.pushNotificationData(notificationObj);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
      LOGGER.info("NotificationSchedule stopped");
   }
}
