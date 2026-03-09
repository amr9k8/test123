package javax.activation;

import java.security.PrivilegedAction;

final class SecuritySupport12$1 implements PrivilegedAction {
   public Object run() {
      ClassLoader var1 = null;

      try {
         var1 = Thread.currentThread().getContextClassLoader();
      } catch (SecurityException var2) {
      }

      return var1;
   }
}
