package org.tanukisoftware.wrapper;

class WrapperManager$2 extends Thread {
   WrapperManager$2(String x0) {
      super(x0);
   }

   public void run() {
      WrapperManager.access$102(true);
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("ShutdownHook started"));
      }

      WrapperManager.access$402(null);
      WrapperManager.stop(0);
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("ShutdownHook complete"));
      }

      if (WrapperManager.access$200()) {
         WrapperManager.access$300()
            .println(WrapperManager.getRes().getString("WrapperManager stopped due to {0}", WrapperManager.getRes().getString("Shutdown Hook")));
      }

      WrapperManager.access$502(true);
   }
}
