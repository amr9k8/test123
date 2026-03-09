package org.tanukisoftware.wrapper.jmx;

class WrapperManager$2 extends Thread {
   // $VF: synthetic field
   private final int val$exitCode;
   // $VF: synthetic field
   private final WrapperManager this$0;

   WrapperManager$2(WrapperManager this$0, int val$exitCode) {
      this.this$0 = this$0;
      this.val$exitCode = val$exitCode;
   }

   public void run() {
      try {
         Thread.sleep(1000L);
      } catch (InterruptedException var2) {
      }

      org.tanukisoftware.wrapper.WrapperManager.stop(this.val$exitCode);
   }
}
