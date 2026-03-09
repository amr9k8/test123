package javax.activation;

import java.io.File;

public abstract class FileTypeMap {
   private static FileTypeMap defaultMap = null;
   // $VF: synthetic field
   static Class class$javax$activation$FileTypeMap;

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   public abstract String getContentType(File var1);

   public abstract String getContentType(String var1);

   public static FileTypeMap getDefaultFileTypeMap() {
      if (defaultMap == null) {
         defaultMap = new MimetypesFileTypeMap();
      }

      return defaultMap;
   }

   public static void setDefaultFileTypeMap(FileTypeMap var0) {
      SecurityManager var1 = System.getSecurityManager();
      if (var1 != null) {
         try {
            var1.checkSetFactory();
         } catch (SecurityException var3) {
            if ((class$javax$activation$FileTypeMap != null
                     ? class$javax$activation$FileTypeMap
                     : (class$javax$activation$FileTypeMap = class$("javax.activation.FileTypeMap")))
                  .getClassLoader()
               != var0.getClass().getClassLoader()) {
               throw var3;
            }
         }
      }

      defaultMap = var0;
   }
}
