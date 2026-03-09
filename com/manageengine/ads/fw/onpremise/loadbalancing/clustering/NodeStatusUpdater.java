package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.protocols.rules.Rule;

public class NodeStatusUpdater extends Rule {
   public String name() {
      return NodeStatusUpdater.class.getSimpleName();
   }

   public String description() {
      return "Updates the status of nodes timely";
   }

   public boolean eval() {
      return ClusterUtil.isClusteringEnabled();
   }

   public String condition() {
      return null;
   }

   public void trigger() throws Throwable {
      try {
         if (ClusterUtil.isPrimaryNode()) {
            ClusterHandler.checkAndUpdateNodeStatus();
         }

         boolean isScheduleRunningInOtherNode = false;
         String nodeName = ClusterUtil.getCurrNodeName();
         String schedulerStartedAfterChange = ClusterUtil.getClusterParam("SCHEDULER_STARTED_AFTER_NODE_CHANGE");
         if (!nodeName.equalsIgnoreCase(schedulerStartedAfterChange)) {
            isScheduleRunningInOtherNode = true;
         }

         boolean stopScheduler = !ClusterUtil.isSchedulerNode() && isScheduleRunningInOtherNode;
         if (stopScheduler && "false".equalsIgnoreCase(System.getProperty("ignore.scheduler", "false"))) {
            ClusterUtil.stopAndIgnoreScheduler();
         }
      } catch (Exception var5) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var5);
      }
   }
}
