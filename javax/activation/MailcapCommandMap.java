package javax.activation;

import com.sun.activation.registries.MailcapFile;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Vector;

public class MailcapCommandMap extends CommandMap {
   private static MailcapFile defDB = null;
   private MailcapFile[] DB;
   private static final int PROG = 0;
   private static boolean debug = false;
   // $VF: synthetic field
   static Class class$javax$activation$MailcapCommandMap;

   static {
      try {
         debug = Boolean.getBoolean("javax.activation.debug");
      } catch (Throwable var0) {
      }
   }

   public MailcapCommandMap() {
      Vector var1 = new Vector(5);
      Object var2 = null;
      var1.addElement(null);
      if (debug) {
         System.out.println("MailcapCommandMap: load HOME");
      }

      try {
         String var3 = System.getProperty("user.home");
         if (var3 != null) {
            String var4 = var3 + File.separator + ".mailcap";
            var2 = this.loadFile(var4);
            if (var2 != null) {
               var1.addElement(var2);
            }
         }
      } catch (SecurityException var6) {
      }

      if (debug) {
         System.out.println("MailcapCommandMap: load SYS");
      }

      try {
         String var10 = System.getProperty("java.home") + File.separator + "lib" + File.separator + "mailcap";
         var2 = this.loadFile(var10);
         if (var2 != null) {
            var1.addElement(var2);
         }
      } catch (SecurityException var5) {
      }

      if (debug) {
         System.out.println("MailcapCommandMap: load JAR");
      }

      this.loadAllResources(var1, "META-INF/mailcap");
      if (debug) {
         System.out.println("MailcapCommandMap: load DEF");
      }

      Class var11 = class$javax$activation$MailcapCommandMap != null
         ? class$javax$activation$MailcapCommandMap
         : (class$javax$activation$MailcapCommandMap = class$("javax.activation.MailcapCommandMap"));
      synchronized (var11) {
         if (defDB == null) {
            defDB = this.loadResource("/META-INF/mailcap.default");
         }
      }

      if (defDB != null) {
         var1.addElement(defDB);
      }

      this.DB = new MailcapFile[var1.size()];
      var1.copyInto(this.DB);
   }

   public MailcapCommandMap(InputStream var1) {
      this();
      if (debug) {
         System.out.println("MailcapCommandMap: load PROG");
      }

      if (this.DB[0] == null) {
         try {
            this.DB[0] = new MailcapFile(var1);
         } catch (IOException var2) {
         }
      }
   }

   public MailcapCommandMap(String var1) throws IOException {
      this();
      if (debug) {
         System.out.println("MailcapCommandMap: load PROG from " + var1);
      }

      if (this.DB[0] == null) {
         this.DB[0] = new MailcapFile(var1);
      }
   }

   public synchronized void addMailcap(String var1) {
      if (debug) {
         System.out.println("MailcapCommandMap: add to PROG");
      }

      if (this.DB[0] == null) {
         this.DB[0] = new MailcapFile();
      }

      this.DB[0].appendToMailcap(var1);
   }

   private void appendCmdsToVector(Hashtable var1, Vector var2) {
      Enumeration var3 = var1.keys();

      while (var3.hasMoreElements()) {
         String var4 = (String)var3.nextElement();
         Vector var5 = (Vector)var1.get(var4);
         Enumeration var6 = var5.elements();

         while (var6.hasMoreElements()) {
            String var7 = (String)var6.nextElement();
            var2.insertElementAt(new CommandInfo(var4, var7), 0);
         }
      }
   }

   private void appendPrefCmdsToVector(Hashtable var1, Vector var2) {
      Enumeration var3 = var1.keys();

      while (var3.hasMoreElements()) {
         String var4 = (String)var3.nextElement();
         if (!this.checkForVerb(var2, var4)) {
            Vector var5 = (Vector)var1.get(var4);
            String var6 = (String)var5.firstElement();
            var2.addElement(new CommandInfo(var4, var6));
         }
      }
   }

   private boolean checkForVerb(Vector var1, String var2) {
      Enumeration var3 = var1.elements();

      while (var3.hasMoreElements()) {
         String var4 = ((CommandInfo)var3.nextElement()).getCommandName();
         if (var4.equals(var2)) {
            return true;
         }
      }

      return false;
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   public synchronized DataContentHandler createDataContentHandler(String var1) {
      if (debug) {
         System.out.println("MailcapCommandMap: createDataContentHandler for " + var1);
      }

      for (int var2 = 0; var2 < this.DB.length; var2++) {
         if (this.DB[var2] != null) {
            if (debug) {
               System.out.println("  search DB #" + var2);
            }

            Hashtable var3 = this.DB[var2].getMailcapList(var1);
            if (var3 != null) {
               Vector var4 = (Vector)var3.get("content-handler");
               if (var4 != null) {
                  if (debug) {
                     System.out.println("    got content-handler");
                  }

                  try {
                     if (debug) {
                        System.out.println("      class " + (String)var4.firstElement());
                     }

                     return (DataContentHandler)Class.forName((String)var4.firstElement()).newInstance();
                  } catch (IllegalAccessException var5) {
                  } catch (ClassNotFoundException var6) {
                  } catch (InstantiationException var7) {
                  }
               }
            }
         }
      }

      return null;
   }

   public synchronized CommandInfo[] getAllCommands(String var1) {
      Vector var2 = new Vector();

      for (int var3 = 0; var3 < this.DB.length; var3++) {
         if (this.DB[var3] != null) {
            Hashtable var4 = this.DB[var3].getMailcapList(var1);
            if (var4 != null) {
               this.appendCmdsToVector(var4, var2);
            }
         }
      }

      CommandInfo[] var5 = new CommandInfo[var2.size()];
      var2.copyInto(var5);
      return var5;
   }

   public synchronized CommandInfo getCommand(String var1, String var2) {
      for (int var3 = 0; var3 < this.DB.length; var3++) {
         if (this.DB[var3] != null) {
            Hashtable var4 = this.DB[var3].getMailcapList(var1);
            if (var4 != null) {
               Vector var5 = (Vector)var4.get(var2);
               if (var5 != null) {
                  String var6 = (String)var5.firstElement();
                  if (var6 != null) {
                     return new CommandInfo(var2, var6);
                  }
               }
            }
         }
      }

      return null;
   }

   public synchronized CommandInfo[] getPreferredCommands(String var1) {
      Vector var2 = new Vector();

      for (int var3 = 0; var3 < this.DB.length; var3++) {
         if (this.DB[var3] != null) {
            Hashtable var4 = this.DB[var3].getMailcapList(var1);
            if (var4 != null) {
               this.appendPrefCmdsToVector(var4, var2);
            }
         }
      }

      CommandInfo[] var5 = new CommandInfo[var2.size()];
      var2.copyInto(var5);
      return var5;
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
               pr("MailcapCommandMap: getResources");
            }

            for (int var6 = 0; var6 < var4.length; var6++) {
               URL var7 = var4[var6];
               InputStream var8 = null;
               if (debug) {
                  pr("MailcapCommandMap: URL " + var7);
               }

               try {
                  var8 = SecuritySupport.getInstance().openStream(var7);
                  if (var8 != null) {
                     var1.addElement(new MailcapFile(var8));
                     var3 = true;
                     if (debug) {
                        pr("MailcapCommandMap: successfully loaded mailcap file from URL: " + var7);
                     }
                  } else if (debug) {
                     pr("MailcapCommandMap: not loading mailcap file from URL: " + var7);
                  }
               } catch (IOException var19) {
                  if (debug) {
                     pr("MailcapCommandMap: " + var19);
                  }
               } catch (SecurityException var20) {
                  if (debug) {
                     pr("MailcapCommandMap: " + var20);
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
            pr("MailcapCommandMap: " + var22);
         }
      }

      if (!var3) {
         if (debug) {
            pr("MailcapCommandMap: !anyLoaded");
         }

         MailcapFile var23 = this.loadResource("/" + var2);
         if (var23 != null) {
            var1.addElement(var23);
         }
      }
   }

   private MailcapFile loadFile(String var1) {
      MailcapFile var2 = null;

      try {
         var2 = new MailcapFile(var1);
      } catch (IOException var3) {
      }

      return var2;
   }

   private MailcapFile loadResource(String var1) {
      InputStream var2 = null;

      MailcapFile var3;
      try {
         var2 = SecuritySupport.getInstance().getResourceAsStream(this.getClass(), var1);
         if (var2 == null) {
            if (debug) {
               pr("MailcapCommandMap: not loading mailcap file: " + var1);
            }

            return null;
         }

         MailcapFile var6 = new MailcapFile(var2);
         if (debug) {
            pr("MailcapCommandMap: successfully loaded mailcap file: " + var1);
         }

         var3 = var6;
      } catch (IOException var14) {
         if (debug) {
            pr("MailcapCommandMap: " + var14);
         }

         return null;
      } catch (SecurityException var15) {
         if (debug) {
            pr("MailcapCommandMap: " + var15);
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
