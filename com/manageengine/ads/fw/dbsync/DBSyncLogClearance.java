package com.manageengine.ads.fw.dbsync;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBSyncLogClearance implements Task {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         List<String> lastDistributedEventIdList = DBSyncModulesContainer.getDistributedEventIdList();
         int leastIndex = -1;

         for (String eventId : lastDistributedEventIdList) {
            if (!eventId.equals("0")) {
               String[] eventIdData = eventId.split(",");
               int logIndex = Integer.parseInt(eventIdData[1]);
               if (leastIndex == -1) {
                  leastIndex = logIndex;
               } else if (logIndex < leastIndex) {
                  leastIndex = logIndex;
               }
            }
         }

         if (leastIndex != -1) {
            DBSyncLogHandler.removeLogFilesBefore(leastIndex);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   public void stopTask() {
   }
}
