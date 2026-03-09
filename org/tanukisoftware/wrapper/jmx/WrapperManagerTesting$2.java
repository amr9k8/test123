package org.tanukisoftware.wrapper.jmx;

class WrapperManagerTesting$2 extends Thread {
   // $VF: synthetic field
   private final int val$exitCode;
   // $VF: synthetic field
   private final WrapperManagerTesting this$0;

   WrapperManagerTesting$2(WrapperManagerTesting this$0, int val$exitCode) {
      this.this$0 = this$0;
      this.val$exitCode = val$exitCode;
   }

   public void run() {
      try {
         Thread.sleep(1000L);
      } catch (InterruptedException var2) {
      }

      org.tanukisoftware.wrapper.WrapperManager.stopImmediate(this.val$exitCode);
   }
}
