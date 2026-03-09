package org.tanukisoftware.wrapper;

class WrapperManager$12 extends Thread {
   // $VF: synthetic field
   private final int val$exitCode;

   WrapperManager$12(String x0, int val$exitCode) {
      super(x0);
      this.val$exitCode = val$exitCode;
   }

   public void run() {
      if (WrapperManager.access$200()) {
         WrapperManager.access$300().println(WrapperManager.getRes().getString("Stopper started"));
      }

      WrapperManager.access$2900(this.val$exitCode);
   }
}
