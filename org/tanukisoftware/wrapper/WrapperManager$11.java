package org.tanukisoftware.wrapper;

class WrapperManager$11 extends Thread {
   // $VF: synthetic field
   private final Integer[] val$resultF;
   // $VF: synthetic field
   private final Throwable[] val$tF;

   WrapperManager$11(String x0, Integer[] val$resultF, Throwable[] val$tF) {
      super(x0);
      this.val$resultF = val$resultF;
      this.val$tF = val$tF;
   }

   public void run() {
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("WrapperListener.start runner thread started."));
      }

      Thread thisThread = Thread.currentThread();
      thisThread.setPriority(5);
      if (WrapperManager.access$200()) {
         WrapperManager.access$300()
            .println(
               WrapperManager.getRes()
                  .getString("Application start main thread: {0} Priority: {1}", thisThread.getName(), new Integer(thisThread.getPriority()))
            );
      }

      try {
         this.val$resultF[0] = WrapperManager.access$3600().start(WrapperManager.access$3500());
      } catch (Throwable var12) {
         this.val$tF[0] = var12;
      } finally {
         thisThread.setPriority(10);
         if (this.val$tF[0] != null) {
            WrapperManager.access$3700().println(WrapperManager.getRes().getString("Error in WrapperListener.start callback.  {0}", this.val$tF[0]));
            this.val$tF[0].printStackTrace(WrapperManager.access$3700());
            WrapperManager.access$2900(1);
            return;
         }

         if (WrapperManager.access$200()) {
            WrapperManager.access$300().println(WrapperManager.getRes().getString("returned from WrapperListener.start()"));
         }

         if (this.val$resultF[0] != null) {
            int exitCode = this.val$resultF[0];
            if (WrapperManager.access$200()) {
               WrapperManager.access$300()
                  .println(WrapperManager.getRes().getString("WrapperListener.start() returned an exit code of {0}.", new Integer(exitCode)));
            }

            WrapperManager.stop(exitCode);
            return;
         }

         synchronized (WrapperManager.class$org$tanukisoftware$wrapper$WrapperManager == null
            ? (WrapperManager.class$org$tanukisoftware$wrapper$WrapperManager = WrapperManager.class$("org.tanukisoftware.wrapper.WrapperManager"))
            : WrapperManager.class$org$tanukisoftware$wrapper$WrapperManager) {
            WrapperManager.access$3800();
         }

         if (WrapperManager.access$200()) {
            WrapperManager.access$300().println(WrapperManager.getRes().getString("WrapperListener.start runner thread stopped."));
         }
      }
   }
}
