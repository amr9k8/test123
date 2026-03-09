package com.manageengine.ads.startup.trayicon;

import com.manageengine.ads.startup.actions.ProcessStreamReader;
import com.manageengine.ads.startup.process.InvokeClass;
import com.manageengine.ads.startup.util.ConfigInfoParser;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TrayIconManager implements InvokeClass {
   public static String homeDir = "";
   public static String userHome = System.getProperty("user.dir");
   public static List<String> classpathList = null;
   public static String trayIconFile = File.separator + "conf" + File.separator + "TrayIconManager.xml";
   protected static Logger logger = Logger.getLogger("TrayIcon");

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      try {
         int m = userHome.lastIndexOf("\\");
         homeDir = userHome.substring(0, m);
         if (StartupUtil.isRunningAsService(homeDir)) {
            logger.log(Level.INFO, "Product running as Service. Quitting TrayIcon process");
         } else {
            while (System.getProperty("IS_PRODUCT_DETAILS_POPULATED") == null || !System.getProperty("IS_PRODUCT_DETAILS_POPULATED").equalsIgnoreCase("true")) {
               Thread.sleep(1000L);
            }

            logger.log(Level.INFO, "Product Not Running as Service. Running command for TrayIcon ");
            String classPath = null;
            String productHome = System.getProperty("product.home");
            String libraryHome = System.getProperty("java.library.path");
            String dbHome = new File(userHome, System.getProperty("db.home")).getCanonicalPath();
            classpathList = new ConfigInfoParser(trayIconFile).getClasspathForProcess("TrayIcon");
            classPath = constructClassPath(classpathList, homeDir);
            String javaProps = " -Dserver.home=\""
               + homeDir
               + "\" -Dhaltjvm.on.dbcrash=\"false\" -Djava.library.path=\""
               + libraryHome
               + "\" -Dproduct.home=\""
               + productHome
               + "\" -Ddb.home=\""
               + dbHome
               + "\" -Dconf.dir=\""
               + homeDir
               + "\\conf\" -Djava.util.logging.manager=org.apache.juli.ClassLoaderLogManager -Djava.util.logging.config.file=\""
               + homeDir
               + "/conf/logging.properties\"  -Dlog.dir=\""
               + homeDir
               + "\\ppmLog\" ";
            String systemResource = System.getProperty("java.i18n.resource.system_baseName");
            if (systemResource != null) {
               javaProps = javaProps + "-Djava.i18n.resource.system_baseName=" + systemResource + " ";
            }

            String command = "\""
               + homeDir
               + "\\jre\\bin\\java.exe\" "
               + javaProps
               + " -cp \""
               + classPath
               + "\" com.manageengine.ads.startup.trayicon.TrayIconHandler "
               + additionalParams.getProperty("trayInfoFileName")
               + " "
               + additionalParams.getProperty("processInfoFileName")
               + " "
               + additionalParams.getProperty("WebServerPortFileName");
            process(command);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }
   }

   public static void startTrayIcon(String productTagName, String parentProductTagName) {
      try {
         boolean isWindows = StartupUtil.isWindows();
         if (isWindows) {
            String parentLocation = TrayIconHandler.getInstallationLocation(parentProductTagName);
            String productLocation = TrayIconHandler.getInstallationLocation(productTagName);
            String confFileName = productLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
            String isProductStarted = StartupUtil.getProductDetails("PRODUCT_STATUS", confFileName);
            if (!StartupUtil.isRunningAsService(parentLocation.trim()) && isProductStarted != null && isProductStarted.equalsIgnoreCase("STARTED")) {
               logger.log(Level.INFO, "Parent Product Not Running as Service. Running command for TrayIcon " + productTagName);
               productLocation = productLocation.trim() + File.separator + "bin";
               String batFileName = new ConfigInfoParser(trayIconFile).getProperty("trayiconBat");
               String batFileLocation = productLocation + batFileName;
               if (!new File(batFileLocation).exists()) {
                  batFileLocation = productLocation + File.separator + "adsf" + batFileName;
               }

               String command = "\"" + batFileLocation + "\" \"" + productLocation + "\"";
               process(command);
            } else if (isProductStarted != null && !isProductStarted.equalsIgnoreCase("STOPPED")) {
               logger.log(Level.INFO, "Parent Product running as Service. Quitting TrayIcon process");
            } else {
               logger.log(Level.INFO, "Product is not Running. Quitting TrayIcon process");
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }
   }

   public static void process(String command) {
      try {
         ArrayList commandList = new ArrayList();
         commandList.add("cmd.exe");
         commandList.add("/c");
         commandList.add(command);
         ProcessBuilder probuilder = new ProcessBuilder(commandList);
         probuilder.redirectErrorStream(true);
         Process p1 = probuilder.start();
         ProcessStreamReader inputReader = new ProcessStreamReader(p1.getInputStream(), System.out);
         ProcessStreamReader outputReader = new ProcessStreamReader(p1.getErrorStream(), System.err);
         inputReader.start();
         outputReader.start();
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   private static String constructClassPath(List<String> referencedFiles, String homeDir) {
      StringBuilder result = new StringBuilder();

      for (String file : referencedFiles) {
         result.append(homeDir + file + ";");
      }

      return result.toString();
   }
}
