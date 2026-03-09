package javax.activation;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

class SecuritySupport {
   private static final Object securitySupport;

   static {
      Object var0 = null;

      try {
         Class var3 = Class.forName("java.security.AccessController");
         var0 = new SecuritySupport12();
      } catch (Exception var6) {
      } finally {
         if (var0 == null) {
            var0 = new SecuritySupport();
         }

         securitySupport = var0;
      }
   }

   public ClassLoader getContextClassLoader() {
      return null;
   }

   public static SecuritySupport getInstance() {
      return (SecuritySupport)securitySupport;
   }

   public InputStream getResourceAsStream(Class var1, String var2) throws IOException {
      return var1.getResourceAsStream(var2);
   }

   public URL[] getResources(ClassLoader var1, String var2) {
      return null;
   }

   public URL[] getSystemResources(String var1) {
      return null;
   }

   public InputStream openStream(URL var1) throws IOException {
      return var1.openStream();
   }
}
