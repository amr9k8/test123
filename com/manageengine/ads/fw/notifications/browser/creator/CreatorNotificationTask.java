package com.manageengine.ads.fw.notifications.browser.creator;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.notifications.browser.impl.CreatorNotifier;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CreatorNotificationTask implements Task, CreatorNotificationConstants {
   Logger logger = Logger.getLogger("ADSLogger");
   private static final String MODULE_NAME = "BROWSER_NOTIFICATION";
   private static final String VIEW_NAME = "Browser_Notification_Report";
   private static final String BROWSER_NOTIFICATION = "Browser_Notification";
   private static final String NOTIFICATION_ICON = "PROMOTION";
   private static final String CREATOR_NOTIFIER = "CREATOR_NOTIFIER";

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         String criteria = CreatorNotificationHandler.getNotificationCreatorCriteria();
         JSONArray creatorDataList = CreatorAPIHandler.getAllData("BROWSER_NOTIFICATION", "Browser_Notification_Report", criteria);
         if (creatorDataList != null && creatorDataList.length() > 0) {
            CreatorNotificationHandler.insertCreatorNotifications(creatorDataList, "PROMOTION");
            JSONArray notificationList = CreatorNotificationHandler.getAvailableNotifications();

            for (int i = 0; i < notificationList.length(); i++) {
               JSONObject browserNotification = notificationList.getJSONObject(i).put("NOTIFICATION_NAME", "CREATOR_NOTIFIER");
               CreatorNotifier.notifyMessage(browserNotification);
            }

            ArrayList creatorNotificationIds = CreatorNotificationHandler.getCreatorNotificationIds();
            CreatorNotificationHandler.deleteRemovedCreatorNotifications(creatorNotificationIds, creatorDataList);
         }
      } catch (Exception var7) {
         this.logger.log(Level.INFO, "Exception during Creator Notification executeTask ", (Throwable)var7);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
