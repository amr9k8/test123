package com.manageengine.ads.fw.common.threat.action;

import java.util.concurrent.locks.ReentrantLock;

public class CreatorActionExecutor extends ThreatActionExecutor {
   public CreatorActionExecutor(long serverId, ReentrantLock serverActionsLock) {
      super(serverId, serverActionsLock);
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
                  Thread.interrupted();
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
   public boolean stopAction(ThreatAction.Priority threatActionPriority) {
      throw new UnsupportedOperationException();
   }

   @Override
   public boolean stopAction(ThreatAction.Priority threatActionPriority, Object actionIdentifier) {
      throw new UnsupportedOperationException();
   }
}
