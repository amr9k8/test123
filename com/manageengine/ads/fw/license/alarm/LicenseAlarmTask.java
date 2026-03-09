package com.manageengine.ads.fw.license.alarm;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LicenseAlarmTask implements Task {
   Logger out = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      this.out.log(Level.INFO, "Inside License Expiry Task");

      try {
         boolean executeTask = true;
         executeTask = CommonUtil.isParentProduct() && !LicenseHandler.isAnyProductLicensed();
         if (executeTask) {
            LicenseAlarm.evaluateTask();
         }
      } catch (Exception var3) {
         this.out.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
