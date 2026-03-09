package javax.activation;

import com.sun.activation.registries.MimeTypeFile;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Vector;

public class MimetypesFileTypeMap extends FileTypeMap {
   private static MimeTypeFile defDB = null;
   private MimeTypeFile[] DB;
   private static final int PROG = 0;
   private static String defaultType = "application/octet-stream";
   private static boolean debug = false;
   // $VF: synthetic field
   static Class class$javax$activation$MimetypesFileTypeMap;

   static {
      try {
         debug = Boolean.getBoolean("javax.activation.debug");
      } catch (Throwable var0) {
      }
   }

   public MimetypesFileTypeMap() {
      Vector var1 = new Vector(5);
      Object var2 = null;
      var1.addElement(null);
      if (debug) {
         System.out.println("MimetypesFileTypeMap: load HOME");
      }

      try {
         String var3 = System.getProperty("user.home");
         if (var3 != null) {
            String var4 = var3 + File.separator + ".mime.types";
            var2 = this.loadFile(var4);
            if (var2 != null) {
               var1.addElement(var2);
            }
         }
      } catch (SecurityException var6) {
      }

      if (debug) {
         System.out.println("MimetypesFileTypeMap: load SYS");
      }

      try {
         String var10 = System.getProperty("java.home") + File.separator + "lib" + File.separator + "mime.types";
         var2 = this.loadFile(var10);
         if (var2 != null) {
            var1.addElement(var2);
         }
      } catch (SecurityException var5) {
      }

      if (debug) {
         System.out.println("MimetypesFileTypeMap: load JAR");
      }

      this.loadAllResources(var1, "META-INF/mime.types");
      if (debug) {
         System.out.println("MimetypesFileTypeMap: load DEF");
      }

      Class var11 = class$javax$activation$MimetypesFileTypeMap != null
         ? class$javax$activation$MimetypesFileTypeMap
         : (class$javax$activation$MimetypesFileTypeMap = class$("javax.activation.MimetypesFileTypeMap"));
      synchronized (var11) {
         if (defDB == null) {
            defDB = this.loadResource("/META-INF/mimetypes.default");
         }
      }

      if (defDB != null) {
         var1.addElement(defDB);
      }

      this.DB = new MimeTypeFile[var1.size()];
      var1.copyInto(this.DB);
   }

   public MimetypesFileTypeMap(InputStream var1) {
      this();

      try {
         this.DB[0] = new MimeTypeFile(var1);
      } catch (IOException var2) {
      }
   }

   public MimetypesFileTypeMap(String var1) throws IOException {
      this();
      this.DB[0] = new MimeTypeFile(var1);
   }

   public synchronized void addMimeTypes(String var1) {
      if (this.DB[0] == null) {
         this.DB[0] = new MimeTypeFile();
      }

      this.DB[0].appendToRegistry(var1);
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   public String getContentType(File var1) {
      return this.getContentType(var1.getName());
   }

   public synchronized String getContentType(String var1) {
      int var2 = var1.lastIndexOf(".");
      if (var2 < 0) {
         return defaultType;
      } else {
         String var3 = var1.substring(var2 + 1);
         if (var3.length() == 0) {
            return defaultType;
         } else {
            for (int var4 = 0; var4 < this.DB.length; var4++) {
               if (this.DB[var4] != null) {
                  String var5 = this.DB[var4].getMIMETypeString(var3);
                  if (var5 != null) {
                     return var5;
                  }
               }
            }

            return defaultType;
         }
      }
   }

   private void loadAllResources(Vector var1, String var2) {
      boolean var3 = false;

      try {
         Object var5 = null;
         var5 = SecuritySupport.getInstance().getContextClassLoader();
         if (var5 == null) {
            var5 = this.getClass().getClassLoader();
         }

         URL[] var4;
         if (var5 != null) {
            var4 = SecuritySupport.getInstance().getResources((ClassLoader)var5, var2);
         } else {
            var4 = SecuritySupport.getInstance().getSystemResources(var2);
         }

         if (var4 != null) {
            if (debug) {
               pr("MimetypesFileTypeMap: getResources");
            }

            for (int var6 = 0; var6 < var4.length; var6++) {
               URL var7 = var4[var6];
               InputStream var8 = null;
               if (debug) {
                  pr("MimetypesFileTypeMap: URL " + var7);
               }

               try {
                  var8 = SecuritySupport.getInstance().openStream(var7);
                  if (var8 != null) {
                     var1.addElement(new MimeTypeFile(var8));
                     var3 = true;
                     if (debug) {
                        pr("MimetypesFileTypeMap: successfully loaded mime types from URL: " + var7);
                     }
                  } else if (debug) {
                     pr("MimetypesFileTypeMap: not loading mime types from URL: " + var7);
                  }
               } catch (IOException var19) {
                  if (debug) {
                     pr("MimetypesFileTypeMap: " + var19);
                  }
               } catch (SecurityException var20) {
                  if (debug) {
                     pr("MimetypesFileTypeMap: " + var20);
                  }
               } finally {
                  try {
                     if (var8 != null) {
                        var8.close();
                     }
                  } catch (IOException var18) {
                  }
               }
            }
         }
      } catch (Exception var22) {
         if (debug) {
            pr("MimetypesFileTypeMap: " + var22);
         }
      }

      if (!var3) {
         if (debug) {
            pr("MimetypesFileTypeMap: !anyLoaded");
         }

         MimeTypeFile var23 = this.loadResource("/" + var2);
         if (var23 != null) {
            var1.addElement(var23);
         }
      }
   }

   private MimeTypeFile loadFile(String var1) {
      MimeTypeFile var2 = null;

      try {
         var2 = new MimeTypeFile(var1);
      } catch (IOException var3) {
      }

      return var2;
   }

   private MimeTypeFile loadResource(String var1) {
      InputStream var2 = null;

      MimeTypeFile var3;
      try {
         var2 = SecuritySupport.getInstance().getResourceAsStream(this.getClass(), var1);
         if (var2 == null) {
            if (debug) {
               pr("MimetypesFileTypeMap: not loading mime types file: " + var1);
            }

            return null;
         }

         MimeTypeFile var6 = new MimeTypeFile(var2);
         if (debug) {
            pr("MimetypesFileTypeMap: successfully loaded mime types file: " + var1);
         }

         var3 = var6;
      } catch (IOException var14) {
         if (debug) {
            pr("MimetypesFileTypeMap: " + var14);
            var14.printStackTrace();
         }

         return null;
      } catch (SecurityException var15) {
         if (debug) {
            pr("MimetypesFileTypeMap: " + var15);
         }

         return null;
      } finally {
         try {
            if (var2 != null) {
               var2.close();
            }
         } catch (IOException var13) {
         }
      }

      return var3;
   }

   private static final void pr(String var0) {
      System.out.println(var0);
   }
}
