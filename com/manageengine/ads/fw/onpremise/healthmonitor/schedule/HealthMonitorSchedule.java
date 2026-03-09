package com.manageengine.ads.fw.onpremise.healthmonitor.schedule;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.onpremise.healthmonitor.datastore.HealthDataStore;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HealthMonitorSchedule implements Task {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         HealthDataStore.getInstance().repopulateProductHealthData(null);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured in HealthMonitor Schedule:", (Throwable)var3);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
