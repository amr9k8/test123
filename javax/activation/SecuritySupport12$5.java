package javax.activation;

import java.io.IOException;
import java.net.URL;
import java.security.PrivilegedExceptionAction;

final class SecuritySupport12$5 implements PrivilegedExceptionAction {
   // $VF: synthetic field
   private final URL val$url;

   // $VF: synthetic method
   SecuritySupport12$5(URL var1) {
      this.val$url = var1;
   }

   public Object run() throws IOException {
      return this.val$url.openStream();
   }
}
