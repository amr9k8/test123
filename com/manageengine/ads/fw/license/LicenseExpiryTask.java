package com.manageengine.ads.fw.license;

import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.alarm.LicenseExpiryAlarm;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LicenseExpiryTask implements Task {
   Logger out = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      this.out.log(Level.INFO, "Inside License Expiry Task");
      Boolean isAMSEnabled = false;

      try {
         Iterator it = taskContext.getDefaultTaskInputs();

         while (it.hasNext()) {
            Row row = (Row)it.next();
            if ("IS_AMS_ENABLED".equalsIgnoreCase((String)row.get("VARIABLE_NAME")) && Boolean.parseBoolean((String)row.get("VARIABLE_VALUE"))) {
               isAMSEnabled = true;
            }
         }

         LicenseExpiryAlarm.triggerMail(isAMSEnabled);
      } catch (Exception var5) {
         this.out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
