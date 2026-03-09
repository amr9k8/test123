package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.roboupdate.AutoDownload;
import com.manageengine.adssp.server.license.LicenseManager;

public class SSPRoboUpdate extends AutoDownload {
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Boolean isFreeTool = LicenseManager.getInstance().isFreeTool();
      if (isFreeTool) {
         super.executeTask(taskContext);
      }
   }
}
