package org.tanukisoftware.wrapper;

import java.security.PrivilegedAction;

class WrapperManager$5 implements PrivilegedAction {
   // $VF: synthetic field
   private final WrapperListener val$listener;
   // $VF: synthetic field
   private final String[] val$args;

   WrapperManager$5(WrapperListener val$listener, String[] val$args) {
      this.val$listener = val$listener;
      this.val$args = val$args;
   }

   public Object run() {
      WrapperManager.access$2500(this.val$listener, this.val$args);
      return null;
   }
}
