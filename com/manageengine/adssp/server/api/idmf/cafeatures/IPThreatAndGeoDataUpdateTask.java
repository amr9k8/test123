package com.manageengine.adssp.server.api.idmf.cafeatures;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.idmf.fw.conditionalaccess.CAPGeoLocationDataCollector;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IPThreatAndGeoDataUpdateTask implements Task {
   private static Logger ipThreatAndGeoDataUpdateTaskLogger = Logger.getLogger(IPThreatAndGeoDataUpdateTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         if (CAPGeoLocationDataCollector.isGeoLocationEnabledForAnyPolicy()) {
            ipThreatAndGeoDataUpdateTaskLogger.log(Level.INFO, "Geo data update started");
            CAPGeoLocationDataCollector.getInstance().updateGeoLocationInfo();
            ipThreatAndGeoDataUpdateTaskLogger.log(Level.INFO, "Geo data update ends");
         }
      } catch (Exception var3) {
         ipThreatAndGeoDataUpdateTaskLogger.log(
            Level.SEVERE, "Exception while executing IP threat and Geo data update task ::" + var3.getMessage(), (Throwable)var3
         );
         throw new TaskExecutionException();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
