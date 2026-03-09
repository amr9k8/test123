package org.tanukisoftware.wrapper;

import java.io.UnsupportedEncodingException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public class WrapperSimpleApp implements WrapperListener, Runnable {
   private static WrapperPrintStream m_outInfo;
   private static WrapperPrintStream m_outError;
   private static WrapperPrintStream m_outDebug;
   private Method m_mainMethod;
   private String[] m_appArgs;
   private boolean m_mainStarted;
   private boolean m_mainComplete;
   private Integer m_mainExitCode;
   private boolean m_ignoreMainExceptions;
   private boolean m_startComplete;
   private boolean m_initFailed;
   private String m_initError;
   private boolean m_initShowUsage;
   private Throwable m_initException;
   // $VF: synthetic field
   static Class class$org$tanukisoftware$wrapper$WrapperManager;

   protected WrapperSimpleApp(String[] args) {
      if (class$org$tanukisoftware$wrapper$WrapperManager == null) {
         class$org$tanukisoftware$wrapper$WrapperManager = class$("org.tanukisoftware.wrapper.WrapperManager");
      }

      this.m_mainMethod = null;
      boolean streamsSet = false;
      if ("true".equals(System.getProperty("wrapper.use_sun_encoding"))) {
         String sunStdoutEncoding = System.getProperty("sun.stdout.encoding");
         if (sunStdoutEncoding != null && !sunStdoutEncoding.equals(System.getProperty("file.encoding"))) {
            try {
               m_outInfo = new WrapperPrintStream(System.out, false, sunStdoutEncoding, "WrapperSimpleApp: ");
               m_outError = new WrapperPrintStream(System.out, false, sunStdoutEncoding, "WrapperSimpleApp Error: ");
               m_outDebug = new WrapperPrintStream(System.out, false, sunStdoutEncoding, "WrapperSimpleApp Debug: ");
               streamsSet = true;
            } catch (UnsupportedEncodingException var17) {
               System.out
                  .println(
                     WrapperManager.getRes()
                        .getString(
                           "Failed to set the encoding ''{0}'' when creating a WrapperPrintStream.\n Make sure the value of sun.stdout.encoding is correct.",
                           sunStdoutEncoding
                        )
                  );
            }
         }
      }

      if (!streamsSet) {
         m_outInfo = new WrapperPrintStream(System.out, "WrapperSimpleApp: ");
         m_outError = new WrapperPrintStream(System.out, "WrapperSimpleApp Error: ");
         m_outDebug = new WrapperPrintStream(System.out, "WrapperSimpleApp Debug: ");
      }

      String[] appArgs;
      if (args.length < 1) {
         this.m_initFailed = true;
         this.m_initError = WrapperManager.getRes().getString("Not enough arguments.  Minimum {0} required.", "1");
         this.m_initShowUsage = true;
         appArgs = new String[0];
      } else {
         String[] ar = args[0].split("/");
         String mainClassString;
         String mainMethodString;
         if (ar.length > 1) {
            mainClassString = ar[0];
            mainMethodString = ar[1];
         } else {
            mainClassString = args[0];
            mainMethodString = "main";
         }

         Class mainClass;
         try {
            mainClass = Class.forName(mainClassString);
         } catch (ClassNotFoundException var14) {
            this.m_initFailed = true;
            this.m_initError = WrapperManager.getRes().getString("Unable to locate the class {0} : {1}", mainClassString, var14);
            this.m_initShowUsage = true;
            mainClass = null;
         } catch (ExceptionInInitializerError var15) {
            this.m_initFailed = true;
            this.m_initError = WrapperManager.getRes().getString("Class {0} found but could not be initialized due to:", mainClassString);
            this.m_initException = var15;
            mainClass = null;
         } catch (LinkageError var16) {
            this.m_initFailed = true;
            this.m_initError = WrapperManager.getRes().getString("Class {0} found but could not be initialized: {1}", mainClassString, var16);
            mainClass = null;
         }

         if (!this.m_initFailed) {
            try {
               this.m_mainMethod = mainClass.getMethod(mainMethodString, String[].class);
            } catch (NoSuchMethodException var12) {
               try {
                  this.m_mainMethod = mainClass.getMethod(mainMethodString);
               } catch (NoSuchMethodException var11) {
               }

               if (this.m_mainMethod == null) {
                  this.m_initFailed = true;
                  this.m_initError = WrapperManager.getRes()
                     .getString("Unable to locate a public static {2} method in class {0} : {1}", mainClassString, var12, mainMethodString);
               }
            } catch (SecurityException var13) {
               this.m_initFailed = true;
               this.m_initError = WrapperManager.getRes()
                  .getString("Unable to locate a public static {2} method in class {0} : {1}", mainClassString, var13, mainMethodString);
            }

            if (!this.m_initFailed) {
               int modifiers = this.m_mainMethod.getModifiers();
               if (!Modifier.isPublic(modifiers) || !Modifier.isStatic(modifiers)) {
                  this.m_initFailed = true;
                  this.m_initError = WrapperManager.getRes()
                     .getString("The {1} method in class {0} must be declared public and static.", mainClassString, mainMethodString);
               }
            }
         }

         appArgs = new String[args.length - 1];
         System.arraycopy(args, 1, appArgs, 0, appArgs.length);
      }

      WrapperManager.start(this, appArgs);
   }

   public void run() {
      synchronized (this) {
         this.m_mainStarted = true;
         this.notifyAll();
      }

      Throwable t = null;

      try {
         if (WrapperManager.isDebugEnabled()) {
            m_outDebug.println(WrapperManager.getRes().getString("invoking main method"));
         }

         try {
            this.m_mainMethod.invoke(null, this.m_appArgs);
         } catch (IllegalArgumentException var16) {
            this.m_mainMethod.invoke(null);
         } finally {
            Thread.currentThread().setPriority(10);
         }

         if (WrapperManager.isDebugEnabled()) {
            m_outDebug.println(WrapperManager.getRes().getString("main method completed"));
         }

         synchronized (this) {
            this.m_mainComplete = true;
            this.notifyAll();
            return;
         }
      } catch (IllegalAccessException var19) {
         t = var19;
      } catch (IllegalArgumentException var20) {
         t = var20;
      } catch (InvocationTargetException var21) {
         t = var21.getTargetException();
         if (t == null) {
            t = var21;
         }
      }

      m_outInfo.println();
      m_outError.println(WrapperManager.getRes().getString("Encountered an error running main:"));
      t.printStackTrace(m_outError);
      synchronized (this) {
         if (this.m_ignoreMainExceptions) {
            if (!this.m_startComplete) {
               this.m_mainComplete = true;
               this.notifyAll();
            }
         } else if (this.m_startComplete) {
            WrapperManager.stop(1);
         } else {
            this.m_mainComplete = true;
            this.m_mainExitCode = new Integer(1);
            this.notifyAll();
         }
      }
   }

   public Integer start(String[] args) {
      if (this.m_initFailed) {
         if (this.m_initError != null) {
            m_outError.println(this.m_initError);
         }

         if (this.m_initException != null) {
            this.m_initException.printStackTrace(m_outError);
         }

         if (this.m_initShowUsage) {
            this.showUsage();
         }

         return new Integer(1);
      } else {
         boolean waitForStartMain = WrapperSystemPropertyUtil.getBooleanProperty(WrapperSimpleApp.class.getName() + ".waitForStartMain", false);
         this.m_ignoreMainExceptions = WrapperSystemPropertyUtil.getBooleanProperty(WrapperSimpleApp.class.getName() + ".ignoreMainExceptions", false);
         int maxStartMainWait = WrapperSystemPropertyUtil.getIntProperty(WrapperSimpleApp.class.getName() + ".maxStartMainWait", 2);
         maxStartMainWait = Math.max(1, maxStartMainWait);
         int maxLoops;
         if (waitForStartMain) {
            maxLoops = Integer.MAX_VALUE;
            if (WrapperManager.isDebugEnabled()) {
               m_outDebug.println(WrapperManager.getRes().getString("start(args) Will wait indefinitely for the main method to complete."));
            }
         } else {
            maxLoops = maxStartMainWait;
            if (WrapperManager.isDebugEnabled()) {
               m_outDebug.println(
                  WrapperManager.getRes().getString("start(args) Will wait up to {0} seconds for the main method to complete.", new Integer(maxStartMainWait))
               );
            }
         }

         Thread mainThread = new Thread(this, "WrapperSimpleAppMain");
         synchronized (this) {
            this.m_appArgs = args;
            mainThread.start();
            Thread.currentThread().setPriority(10);

            while (!this.m_mainStarted) {
               try {
                  this.wait(1000L);
               } catch (InterruptedException var11) {
               }
            }

            for (int loops = 0; loops < maxLoops && !this.m_mainComplete; loops++) {
               try {
                  this.wait(1000L);
               } catch (InterruptedException var10) {
               }

               if (!this.m_mainComplete) {
                  WrapperManager.signalStarting(5000);
               }
            }

            this.m_startComplete = true;
            if (WrapperManager.isDebugEnabled()) {
               m_outDebug.println(
                  WrapperManager.getRes()
                     .getString("start(args) end.  Main Completed={0}, exitCode={1}", new Boolean(this.m_mainComplete), this.m_mainExitCode)
               );
            }

            return this.m_mainExitCode;
         }
      }
   }

   public int stop(int exitCode) {
      if (WrapperManager.isDebugEnabled()) {
         m_outDebug.println(WrapperManager.getRes().getString("stop({0})", new Integer(exitCode)));
      }

      return exitCode;
   }

   public void controlEvent(int event) {
      if (event != 202 || !WrapperManager.isLaunchedAsService() && !WrapperManager.isIgnoreUserLogoffs()) {
         if (WrapperManager.isDebugEnabled()) {
            m_outDebug.println(WrapperManager.getRes().getString("controlEvent({0}) Stopping", new Integer(event)));
         }

         WrapperManager.stop(0);
      } else {
         m_outInfo.println(WrapperManager.getRes().getString("User logged out.  Ignored."));
      }
   }

   protected void showUsage() {
      System.out.println();
      System.out.println(WrapperManager.getRes().getString("WrapperSimpleApp Usage:"));
      System.out
         .println(WrapperManager.getRes().getString("  java org.tanukisoftware.wrapper.WrapperSimpleApp '{'app_class'{'/app_method'}}' [app_arguments]"));
      System.out.println();
      System.out.println(WrapperManager.getRes().getString("Where:"));
      System.out.println(WrapperManager.getRes().getString("  app_class:      The fully qualified class name of the application to run."));
      System.out.println(WrapperManager.getRes().getString("  app_arguments:  The arguments that would normally be passed to the"));
      System.out.println(WrapperManager.getRes().getString("                  application."));
   }

   public static void main(String[] args) {
      new WrapperSimpleApp(args);
   }
}
