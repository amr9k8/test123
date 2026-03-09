package javax.activation;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.AccessController;
import java.security.PrivilegedActionException;

class SecuritySupport12 extends SecuritySupport {
   public ClassLoader getContextClassLoader() {
      return AccessController.doPrivileged(new SecuritySupport12$1());
   }

   public InputStream getResourceAsStream(Class var1, String var2) throws IOException {
      try {
         return AccessController.doPrivileged(new SecuritySupport12$2(var1, var2));
      } catch (PrivilegedActionException var4) {
         throw (IOException)var4.getException();
      }
   }

   public URL[] getResources(ClassLoader var1, String var2) {
      return AccessController.doPrivileged(new SecuritySupport12$3(var1, var2));
   }

   public URL[] getSystemResources(String var1) {
      return AccessController.doPrivileged(new SecuritySupport12$4(var1));
   }

   public InputStream openStream(URL var1) throws IOException {
      try {
         return AccessController.doPrivileged(new SecuritySupport12$5(var1));
      } catch (PrivilegedActionException var3) {
         throw (IOException)var3.getException();
      }
   }
}
