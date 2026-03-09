package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RemoveClusterSetup {
   public static void main(String[] args) {
      Logger logger = Logger.getLogger("ADSLogger");

      try {
         if (!"true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED"))) {
            ConsoleOut.println("Clustering is not enabled.No Changes done.");
            logger.log(Level.INFO, "Clustering is not enabled.No Changes done.");
            return;
         }

         if (!"true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_PRIMARY"))) {
            ClusterUtil.revertDBConfig();
            ClusterUtil.revertCustomerConfig();
            StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
         } else {
            System.setProperty("concurrent.tablecreation", "false");
            StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

            try {
               standAlonePersistence.startServer();
            } catch (Exception var6) {
            }

            ConsoleOut.println("Removing cluster setup....");
            logger.log(Level.INFO, "Removing cluster setup....");

            for (Map<String, Object> nodeDetail : ClusterUtil.getAllNodeDetails()) {
               ClusterUtil.removeNode(nodeDetail);
               if (ClusterUtil.isBundledDB()) {
                  BundledDBHandler.removeAccessToDB(nodeDetail);
                  BundledDBHandler.cleanUpHostAccess();
               }
            }

            ClusterHandler.disableCluster();
            standAlonePersistence.stopDB();
         }

         ConsoleOut.println("Setup successfully removed.");
         logger.log(Level.INFO, "Setup successfully removed.");
         System.exit(0);
      } catch (Exception var7) {
         ConsoleOut.println("Error occurred.Please try again or contact support.");
         logger.log(Level.INFO, "Error occurred.Please try again or contact support.");
      }
   }
}
