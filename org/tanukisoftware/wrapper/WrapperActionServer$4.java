package org.tanukisoftware.wrapper;

class WrapperActionServer$4 implements Runnable {
   // $VF: synthetic field
   private final WrapperActionServer this$0;

   WrapperActionServer$4(WrapperActionServer this$0) {
      this.this$0 = this$0;
   }

   public void run() {
      WrapperManager.requestThreadDump();
   }
}
