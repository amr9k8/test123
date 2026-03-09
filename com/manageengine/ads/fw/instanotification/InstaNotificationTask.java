package com.manageengine.ads.fw.instanotification;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class InstaNotificationTask implements Task {
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Logger logger = Logger.getLogger("ADSLogger");

      try {
         logger.log(Level.INFO, "Insta Mail Notification task started");
         InstaNotificationHandler notifyHandle = new InstaNotificationHandler();
         if (notifyHandle.isNotificationAvailable()) {
            logger.log(Level.INFO, "Insta Mail Notification is available");
            notifyHandle.sendNotification();
         } else {
            logger.log(Level.INFO, "Insta Mail Notification is not available");
         }

         logger.log(Level.INFO, "Insta Mail Notification task ended");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception during Insta Mail Notification executeTask ", (Throwable)var4);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
