package org.tanukisoftware.wrapper.jmx;

class WrapperManager$1 extends Thread {
   // $VF: synthetic field
   private final WrapperManager this$0;

   WrapperManager$1(WrapperManager this$0) {
      this.this$0 = this$0;
   }

   public void run() {
      try {
         Thread.sleep(1000L);
      } catch (InterruptedException var2) {
      }

      org.tanukisoftware.wrapper.WrapperManager.restart();
   }
}
