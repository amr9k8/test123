package com.adventnet.sym.adsm.start;

import com.adventnet.mfw.Starter;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.start.InvokeClass;
import com.adventnet.sym.adsm.start.util.SDClientUtil;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.PatchHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Image;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.JWindow;

public class StartADSM implements InvokeClass {
   private JProgressBar progressBar;
   private JWindow jw = new JWindow();
   private Properties msgProps = new Properties();
   protected static Logger logger = Logger.getLogger("StartLog");
   String urlStr = "http://";
   SDClientUtil sdClientUtil = new SDClientUtil();
   public static ConfigurationParser customerConfigParser;
   private boolean isServerAlreadyRunning;

   public void showSplashScreen(Properties additionalParams, String serverAddr, int webPort, String contextPathName) {
      this.jw.getContentPane().setLayout(new BorderLayout());
      JLabel imageLabel = new JLabel();
      ImageIcon splashIcon = new ImageIcon(additionalParams.getProperty("SplashImageFileName"));
      Image spImg = splashIcon.getImage();
      int width = spImg.getWidth(splashIcon.getImageObserver());
      int height = spImg.getHeight(splashIcon.getImageObserver());
      imageLabel.setIcon(splashIcon);
      imageLabel.setSize(width, height);
      this.progressBar = new JProgressBar();
      this.progressBar.setStringPainted(true);
      this.progressBar.setBackground(this.getColor(additionalParams.getProperty("BackgroundColor")));
      this.progressBar.setForeground(this.getColor(additionalParams.getProperty("ForegroundColor")));
      this.jw.setSize(width, height + 15);
      this.jw.getContentPane().add(imageLabel, "Center");
      this.jw.getContentPane().add(this.progressBar, "South");
      StartupUtil.centerWindow(this.jw);
      this.jw.setVisible(true);
      logger.log(Level.INFO, "The webPort is :::" + webPort);
      this.urlStr = this.urlStr + serverAddr + ":" + webPort;
      if (contextPathName != null && !contextPathName.equals("")) {
         this.urlStr = this.urlStr + (contextPathName.startsWith("/") ? contextPathName : "/" + contextPathName);
      }

      logger.log(Level.INFO, "The urlStr is ::: " + this.urlStr);
      this.showProgress(this.getMessageVector(additionalParams.getProperty("StartupMsgsFileName")));
   }

   private Color getColor(String colorString) {
      if (colorString == null) {
         return Color.white;
      } else {
         StringTokenizer rgbTokens = new StringTokenizer(colorString, "-");
         int r = Integer.parseInt(rgbTokens.nextToken());
         int g = Integer.parseInt(rgbTokens.nextToken());
         int b = Integer.parseInt(rgbTokens.nextToken());
         return new Color(r, g, b);
      }
   }

   private ArrayList getMessageVector(String fileName) {
      ArrayList al = new ArrayList();

      try {
         RandomAccessFile ram = new RandomAccessFile(fileName, "r");
         String line = null;

         while ((line = ram.readLine()) != null) {
            line = new String(line.getBytes("ISO-8859-1"), "UTF-8");
            StringTokenizer str = new StringTokenizer(line, ",");
            if (str.hasMoreTokens()) {
               String msg = str.nextToken();
               al.add(msg);
            }
         }
      } catch (Exception var7) {
         System.err.println("Exception while reading Startup messages conf file");
         var7.printStackTrace();
      }

      return al;
   }

   public void showProgress(ArrayList msgs) {
      Iterator msgIte = msgs.iterator();
      int percentage = 0;
      int count = 0;
      this.startIsServerAlreadyRunningCheck(this.urlStr);

      for (; percentage < 90; percentage++) {
         if (this.isServerAlreadyRunning) {
            percentage = 90;
         }

         if (count == 0 && msgIte.hasNext()) {
            this.progressBar.setString(msgIte.next() + "");
         }

         this.progressBar.setValue(percentage);

         try {
            Thread.sleep(900L);
            if (count < 4) {
               count++;
            } else {
               count = 0;
            }
         } catch (Exception var7) {
         }
      }

      for (; !this.isServerAlreadyRunning; this.progressBar.setString(this.progressBar.getString() + ".")) {
         try {
            Thread.sleep(500L);
         } catch (Exception var6) {
         }
      }

      this.progressBar.setString("ManageEngine ADSelfService Plus Started.");
      this.progressBar.setValue(100);
      this.progressBar.setString("ManageEngine ADSelfService Plus Started.");
      this.jw.setVisible(false);
      this.progressBar = null;
      this.jw = null;
   }

   private void startIsServerAlreadyRunningCheck(String urlStr) {
      final String urlStrToTest = urlStr;
      Thread serverRunningCheckThread = new Thread("ServerRunningCheckThread") {
         @Override
         public void run() {
            do {
               try {
                  Thread.sleep(2000L);
               } catch (Exception var2) {
               }

               StartADSM.this.isServerAlreadyRunning = StartADSM.this.sdClientUtil.isServerAlreadyRunning(urlStrToTest);
            } while (!StartADSM.this.isServerAlreadyRunning);
         }
      };
      serverRunningCheckThread.start();
   }

   public void checkServerStartup(Properties additionalParams) {
      int webPort = SDInstallUtil.getWebServerPort(additionalParams.getProperty("WebServerPortFileName"));
      String serverAddr = SDInstallUtil.getWebServerAddr(additionalParams.getProperty("WebServerPortFileName"));
      String contextPathName = SDInstallUtil.getContextPathName(additionalParams.getProperty("WebServerPortFileName"));
      this.urlStr = this.urlStr + serverAddr + ":" + webPort;
      if (contextPathName != null && !contextPathName.equals("")) {
         this.urlStr = this.urlStr + (contextPathName.startsWith("/") ? contextPathName : "/" + contextPathName);
      }

      this.startIsServerAlreadyRunningCheck(this.urlStr);

      while (!this.isServerAlreadyRunning) {
         try {
            Thread.sleep(500L);
         } catch (Exception var6) {
         }
      }
   }

   private void startDBServer(Properties additionalParams) {
      String dbcommand = (String)additionalParams.get("DBCommand");

      try {
         logger.log(Level.INFO, "STARTING DB SERVER: : " + dbcommand);
         Runtime.getRuntime().exec(dbcommand);
      } catch (Exception var4) {
         throw new RuntimeException("Error occured while starting DB Server", var4);
      }
   }

   @Override
   public void executeProgram(Properties additionalParams, String[] args) {
      try {
         preSetHAProps();
         startPostgresAsService();
      } catch (Exception var13) {
         throw new RuntimeException(var13);
      }

      if (!StartupUtil.isHAEnabled()) {
         logger.log(Level.INFO, "::PatchHandler loadStartUpPatch called::");
         PatchHandler.loadStartupPatch();
      }

      String argStr = (String)additionalParams.get("ARGS");
      final String[] params = new String[]{argStr};
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "Starting the ManageEngine ADSelfService Plus Server...");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      String serverAddr = SDInstallUtil.getWebServerAddr(additionalParams.getProperty("WebServerPortFileName"));
      int webPort = SDInstallUtil.getWebServerPort(additionalParams.getProperty("WebServerPortFileName"));
      String contextPathName = SDInstallUtil.getContextPathName(additionalParams.getProperty("WebServerPortFileName"));
      Thread mainThread = new Thread("MainThread") {
         @Override
         public void run() {
            try {
               StartADSM.logger.log(Level.INFO, "Invoking the main class: com.adventnet.mfw.Starter.main(): : ");
               Starter.main(params);
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      };
      mainThread.start();
      String splashImageName = additionalParams.getProperty("SplashImageFileName");
      String confFileName = (String)additionalParams.get("client_startup_settings_filename");
      if (confFileName != null && splashImageName != null) {
         try {
            Properties props = StartupUtil.getProperties(confFileName);
            String launchClient = props.getProperty("LAUNCH_BROWSER_CLIENT");
            if (launchClient == null || !launchClient.equalsIgnoreCase("false")) {
               this.showSplashScreen(additionalParams, serverAddr, webPort, contextPathName);
            }
         } catch (Exception var14) {
            logger.log(Level.INFO, "Caught exception while retrieving client parameter LAUNCH_BROWSER_CLIENT." + var14);
         }
      } else {
         this.checkServerStartup(additionalParams);
      }
   }

   private static void startPostgresAsService() {
      logger.log(Level.INFO, "startPostgresAsService called");
      String serviceName = null;
      if (HAHandler.isHAEnabled()) {
         serviceName = CommonUtil.getProductName().replace(" ", "") + "Postgres";
      } else if ("true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))
         && "true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_PRIMARY", null))) {
         serviceName = CommonUtil.getProductName().replace(" ", "") + "PostgresService";
      }

      if (serviceName != null) {
         String script = "\"net\" \"start " + serviceName + "\"";
         logger.log(Level.INFO, "The script ::: " + script);

         try {
            ProcessUtil.execute(true, script);
         } catch (Exception var3) {
            logger.log(Level.INFO, "The Postgresservice startup error ::: " + var3.toString());
         }
      }

      logger.log(Level.INFO, "startPostgresAsService finished");
   }

   private static void preSetHAProps() {
      try {
         Boolean isHAEnabled = HAHandler.isHAEnabled();
         System.setProperty("IS_HA_ENABLED", Boolean.toString(isHAEnabled));
         if (isHAEnabled) {
            customerConfigParser = new ConfigurationParser(
               System.getProperty("user.dir") + File.separator + ".." + File.separator + "conf" + File.separator + "customer-config.xml"
            );
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in HA Precheck", (Throwable)var1);
      }
   }
}
