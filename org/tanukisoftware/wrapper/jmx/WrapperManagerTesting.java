package org.tanukisoftware.wrapper.jmx;

public class WrapperManagerTesting implements WrapperManagerTestingMBean {
   public void appearHung() {
      org.tanukisoftware.wrapper.WrapperManager.appearHung();
   }

   public void accessViolationNative() {
      new WrapperManagerTesting$1(this).start();
   }

   public void stopImmediate(int exitCode) {
      new WrapperManagerTesting$2(this, exitCode).start();
   }
}
