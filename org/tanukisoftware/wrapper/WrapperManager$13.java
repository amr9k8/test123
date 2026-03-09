package org.tanukisoftware.wrapper;

class WrapperManager$13 extends Thread {
   // $VF: synthetic field
   private final Integer[] val$codeF;

   WrapperManager$13(String x0, Integer[] val$codeF) {
      super(x0);
      this.val$codeF = val$codeF;
   }

   public void run() {
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("WrapperListener.stop runner thread started."));
      }

      Thread thisThread = Thread.currentThread();
      thisThread.setPriority(5);
      if (WrapperManager.access$200()) {
         WrapperManager.access$300()
            .println(
               WrapperManager.getRes()
                  .getString("Application stop main thread: {0} Priority: {1}", thisThread.getName(), new Integer(thisThread.getPriority()))
            );
      }

      try {
         this.val$codeF[0] = new Integer(WrapperManager.access$3600().stop(this.val$codeF[0]));
      } catch (Throwable var7) {
         WrapperManager.access$3700().println(WrapperManager.getRes().getString("Error in WrapperListener.stop callback."));
         var7.printStackTrace(WrapperManager.access$3700());
      } finally {
         if (WrapperManager.access$200()) {
            WrapperManager.access$300().println(WrapperManager.getRes().getString("WrapperListener.stop runner thread stopped."));
         }
      }
   }
}
