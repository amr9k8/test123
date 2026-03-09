package javax.activation;

import java.io.IOException;
import java.net.URL;
import java.security.PrivilegedAction;
import java.util.Enumeration;
import java.util.Vector;

final class SecuritySupport12$3 implements PrivilegedAction {
   // $VF: synthetic field
   private final String val$name;
   // $VF: synthetic field
   private final ClassLoader val$cl;

   // $VF: synthetic method
   SecuritySupport12$3(ClassLoader var1, String var2) {
      this.val$cl = var1;
      this.val$name = var2;
   }

   public Object run() {
      URL[] var1 = null;

      try {
         Vector var2 = new Vector();
         Enumeration var3 = this.val$cl.getResources(this.val$name);

         while (var3 != null && var3.hasMoreElements()) {
            URL var4 = (URL)var3.nextElement();
            if (var4 != null) {
               var2.addElement(var4);
            }
         }

         if (var2.size() > 0) {
            var1 = new URL[var2.size()];
            var2.copyInto(var1);
         }
      } catch (IOException var5) {
      } catch (SecurityException var6) {
      }

      return var1;
   }
}
