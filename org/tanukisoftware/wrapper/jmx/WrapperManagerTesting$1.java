package org.tanukisoftware.wrapper.jmx;

class WrapperManagerTesting$1 extends Thread {
   // $VF: synthetic field
   private final WrapperManagerTesting this$0;

   WrapperManagerTesting$1(WrapperManagerTesting this$0) {
      this.this$0 = this$0;
   }

   public void run() {
      try {
         Thread.sleep(1000L);
      } catch (InterruptedException var2) {
      }

      org.tanukisoftware.wrapper.WrapperManager.accessViolationNative();
   }
}
