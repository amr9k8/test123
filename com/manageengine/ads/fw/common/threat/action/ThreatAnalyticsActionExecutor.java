package com.manageengine.ads.fw.common.threat.action;

import java.util.concurrent.locks.ReentrantLock;

public class ThreatAnalyticsActionExecutor extends ThreatActionExecutor {
   public ThreatAnalyticsActionExecutor(long serverId, ReentrantLock serverActionsLock) {
      super(serverId, serverActionsLock);
   }

   @Override
   public void startAction(ThreatAction threatAction) {
      this.serverActions.add(threatAction);
   }

   @Override
   public boolean stop() {
      this.serverActions.clear();
      return true;
   }

   @Override
   public boolean stopAction(ThreatAction.Priority priority) {
      if (priority == ThreatAction.Priority.POLL) {
         this.serverActions.clear();
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean stopAction(ThreatAction.Priority priority, Object actionIdentifier) {
      return this.stopAction(priority);
   }

   @Override
   public void run() {
      ThreatAction threatAction = this.serverActions.poll();
      if (threatAction != null) {
         do {
            threatAction.run();
            this.serverActionsLock.lock();

            try {
               if (Thread.currentThread().isInterrupted()) {
                  Thread.currentThread().interrupt();
                  break;
               }

               threatAction = this.serverActions.poll();
               if (threatAction == null) {
                  ThreatActionExecutorServiceAPI.removeServerActionExecutor(this.serverId);
               }
            } finally {
               this.serverActionsLock.unlock();
            }
         } while (threatAction != null);
      }
   }
}
