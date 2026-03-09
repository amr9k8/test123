package org.tanukisoftware.wrapper;

class WrapperManager$4 extends Thread {
   WrapperManager$4(String x0) {
      super(x0);
   }

   public void run() {
      Thread.currentThread().setPriority(10);
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("Startup runner thread started."));
      }

      try {
         while (WrapperManager.access$400() != null) {
            try {
               Thread.sleep(100L);
            } catch (InterruptedException var6) {
            }
         }
      } finally {
         if (WrapperManager.access$200()) {
            WrapperManager.access$300().println(WrapperManager.getRes().getString("Startup runner thread stopped."));
         }
      }
   }
}
