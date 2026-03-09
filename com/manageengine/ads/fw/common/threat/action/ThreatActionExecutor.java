package com.manageengine.ads.fw.common.threat.action;

import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.locks.ReentrantLock;

public abstract class ThreatActionExecutor implements Runnable {
   protected final long serverId;
   protected final ReentrantLock serverActionsLock;
   protected final PriorityQueue<ThreatAction> serverActions = new PriorityQueue<>(1, new Comparator<ThreatAction>() {
      public int compare(ThreatAction o1, ThreatAction o2) {
         return o1 != null && o2 != null ? Integer.compare(o1.getPriority(), o2.getPriority()) : -1;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compare(Object var1, Object var2) {
         return this.compare((ThreatAction)var1, (ThreatAction)var2);
      }
   });

   protected ThreatActionExecutor(long serverId, ReentrantLock serverActionsLock) {
      this.serverId = serverId;
      this.serverActionsLock = serverActionsLock;
   }

   public void startAction(final Runnable runnable) {
      this.serverActions.add(new ThreatAction(ThreatAction.Priority.POLL.ordinal()) {
         @Override
         public void run() {
            runnable.run();
         }
      });
   }

   public abstract void startAction(ThreatAction var1);

   public abstract boolean stop();

   public abstract boolean stopAction(ThreatAction.Priority var1);

   public abstract boolean stopAction(ThreatAction.Priority var1, Object var2);
}
