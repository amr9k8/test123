package javax.activation;

import java.io.IOException;
import java.security.PrivilegedExceptionAction;

final class SecuritySupport12$2 implements PrivilegedExceptionAction {
   // $VF: synthetic field
   private final String val$name;
   // $VF: synthetic field
   private final Class val$c;

   // $VF: synthetic method
   SecuritySupport12$2(Class var1, String var2) {
      this.val$c = var1;
      this.val$name = var2;
   }

   public Object run() throws IOException {
      return this.val$c.getResourceAsStream(this.val$name);
   }
}
