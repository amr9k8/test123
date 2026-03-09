package com.zoho.me.security.alert.common.ec;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.me.security.alert.common.CollectBuildNumber;
import com.zoho.me.security.alert.common.Config;
import java.io.IOException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ECContactSchedule implements Task {
   private static final Logger LOGGER = Logger.getLogger(ECContactSchedule.class.getName());

   public void executeTask(TaskContext context) throws TaskExecutionException {
      Properties secProp = Config.getInstance().getConfig();
      secProp.setProperty("update_required", "true");
      Config.getInstance().storeProperties(secProp);
      CollectBuildNumber cbn = new CollectBuildNumber();
      String currentVersion = cbn.getProductVersion();
      String currentBuild = cbn.getBuildNumber();
      if (this.isBuildNumberUpdateRequired(currentVersion, currentBuild)) {
         LOGGER.info("Going to update build num for security contact collection");
         ECSecurityAlertContact sac = new ECSecurityAlertContact();

         try {
            sac.updateBuilInfo(currentBuild, currentVersion);
         } catch (IOException var8) {
            LOGGER.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
         }
      }
   }

   public void stopTask() throws TaskExecutionException {
      LOGGER.log(Level.INFO, "Stop Task ContactSchedule --- ");
   }

   private boolean isBuildNumberUpdateRequired(String currentVersion, String currentBuild) {
      Config conf = Config.getInstance();
      return !conf.getLastUpdateBuild().equalsIgnoreCase(currentBuild) || !conf.getLastUpdatedVersion().equalsIgnoreCase(currentVersion);
   }
}
