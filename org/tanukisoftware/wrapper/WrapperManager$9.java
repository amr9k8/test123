package org.tanukisoftware.wrapper;

import java.security.AccessController;

class WrapperManager$9 extends Thread {
   // $VF: synthetic field
   private final int val$exitCode;

   WrapperManager$9(String x0, int val$exitCode) {
      super(x0);
      this.val$exitCode = val$exitCode;
   }

   public void run() {
      WrapperManager.access$3000(this.val$exitCode, 1000);
      AccessController.doPrivileged(new WrapperManager$10(this));
   }

   // $VF: synthetic method
   static int access$3100(WrapperManager$9 x0) {
      return x0.val$exitCode;
   }
}
