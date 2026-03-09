package com.manageengine.ads.fw.util;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductAccessHostUpdater implements Task {
   Logger logger = Logger.getLogger(ProductAccessHostUpdater.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         if (FeatureUtil.isFeatureEnabled("FW_PRODUCT_ACCESS_HOSTS_SYNC")) {
            ProductAccessHostHandler.updateRealTimeProductHosts();
         }
      } catch (Exception var3) {
         this.logger.log(Level.SEVERE, "Exception while updating the Product Hosts");
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
