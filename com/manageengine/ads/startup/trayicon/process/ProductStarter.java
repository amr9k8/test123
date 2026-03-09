package com.manageengine.ads.startup.trayicon.process;

import com.adventnet.mfw.Starter;
import com.manageengine.ads.startup.process.InvokeClass;
import com.manageengine.ads.startup.util.PatchHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Image;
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

public class ProductStarter implements InvokeClass {
   private JProgressBar progressBar;
   private JWindow jw = new JWindow();
   protected static Logger logger = Logger.getLogger("StartLog");
   protected static String backupUrlStr = null;
   String urlStr = "http://localhost:";
   String productName = null;
   protected boolean isServerAlreadyRunning = false;

   public void showSplashScreen(Properties addionalParams, int webPort, String contextPathName) {
      this.jw.getContentPane().setLayout(new BorderLayout());
      JLabel imageLabel = new JLabel();
      ImageIcon splashIcon = new ImageIcon(addionalParams.getProperty("SplashImageFileName"));
      Image spImg = splashIcon.getImage();
      int width = spImg.getWidth(splashIcon.getImageObserver());
      int height = spImg.getHeight(splashIcon.getImageObserver());
      imageLabel.setIcon(splashIcon);
      imageLabel.setSize(width, height);
      this.progressBar = new JProgressBar();
      this.progressBar.setStringPainted(true);
      this.progressBar.setBackground(this.getColor(addionalParams.getProperty("BackgroundColor")));
      this.progressBar.setForeground(this.getColor(addionalParams.getProperty("ForegroundColor")));
      this.jw.setSize(width, height + 15);
      this.jw.getContentPane().add(imageLabel, "Center");
      this.jw.getContentPane().add(this.progressBar, "South");
      StartupUtil.centerWindow(this.jw);
      this.jw.setVisible(true);
      logger.log(Level.INFO, "The webPort is :::" + webPort);
      String url1 = ServerHandler.getWebServerAddress(addionalParams.getProperty("WebServerPortFileName"));
      if (url1 == null || url1 == "") {
         url1 = "localhost";
      }

      if (StartupUtil.isHAEnabled()) {
         url1 = StartupUtil.getPublicIp();
      }

      this.urlStr = (StartupUtil.isSSLEnabled() ? "https://" : "http://") + url1 + ":" + webPort;
      if (contextPathName != null && !contextPathName.equals("")) {
         if (!contextPathName.startsWith("/")) {
            this.urlStr = this.urlStr.concat("/");
         }

         this.urlStr = this.urlStr.concat(contextPathName);
      }

      logger.log(Level.INFO, "The urlStr is ::: " + this.urlStr);
      this.showProgress(this.getMessageVector(addionalParams.getProperty("StartupMsgsFileName")));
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
         var7.printStackTrace();
      }

      return al;
   }

   public void showProgress(ArrayList msgs) {
      Iterator msgIte = msgs.iterator();
      int percentage = 0;
      int count = 0;
      this.startIsServerAlreadyRunningCheck();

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
            var7.printStackTrace();
         }
      }

      this.progressBar.setString(this.progressBar.getString() + " ...");

      while (!this.isServerAlreadyRunning) {
         try {
            Thread.sleep(500L);
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      }

      this.progressBar.setString(this.productName + " Started.");
      this.progressBar.setValue(100);
      this.progressBar.setString(this.productName + " Started.");
      this.jw.setVisible(false);
      this.progressBar = null;
      this.jw = null;
   }

   private boolean checkForDefaultProduct() {
      if (backupUrlStr == null) {
         backupUrlStr = this.urlStr;
         this.urlStr = StartupUtil.getDefaultProductURL(this.urlStr);
         if (!backupUrlStr.equalsIgnoreCase(this.urlStr)) {
            logger.log(Level.INFO, "[ProductStarter] default product url : " + this.urlStr);
            return ServerHandler.isServerAlreadyRunning(this.urlStr);
         }
      }

      return true;
   }

   private void startIsServerAlreadyRunningCheck() {
      Thread serverRunningCheckThread = new Thread("ServerRunningCheckThread") {
         @Override
         public void run() {
            int count = 80;

            do {
               try {
                  Thread.sleep(2000L);
               } catch (Exception var3) {
                  var3.printStackTrace();
               }

               if (ServerHandler.isServerAlreadyRunning(ProductStarter.this.urlStr) && ProductStarter.this.checkForDefaultProduct()) {
                  ProductStarter.this.setServerRunningStatus();
               }

               if (ProductStarter.backupUrlStr != null && !ProductStarter.backupUrlStr.equalsIgnoreCase(ProductStarter.this.urlStr)) {
                  if (--count == 0) {
                     ProductStarter.this.isServerAlreadyRunning = true;
                     StartupUtil.deleteDefaultProductConf();
                     break;
                  }
               }
            } while (!ProductStarter.this.isServerAlreadyRunning);
         }
      };
      serverRunningCheckThread.start();
   }

   protected void setServerRunningStatus() {
      this.isServerAlreadyRunning = true;
   }

   public void checkServerStartup(Properties addionalParams, String contextPathName) {
      int webPort = ServerHandler.getWebServerPort(addionalParams.getProperty("WebServerPortFileName"));
      this.urlStr = this.urlStr + webPort;
      if (contextPathName != null && contextPathName.equals("")) {
         this.urlStr = this.urlStr + "/" + contextPathName;
      }

      this.startIsServerAlreadyRunningCheck();

      while (!this.isServerAlreadyRunning) {
         try {
            Thread.sleep(500L);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      }
   }

   private void startDBServer(Properties addionalParams) {
      String dbcommand = (String)addionalParams.get("DBCommand");

      try {
         logger.log(Level.INFO, "STARTING DB SERVER: : " + dbcommand);
         Runtime.getRuntime().exec(dbcommand);
      } catch (Exception var4) {
         throw new RuntimeException("Error occured while starting DB Server", var4);
      }
   }

   @Override
   public void executeProgram(Properties addionalParams, String[] args) {
      String argStr = (String)addionalParams.get("ARGS");
      final String[] params = new String[]{argStr};
      this.productName = addionalParams.getProperty("ProductName");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "Starting the " + this.productName + " Server...");
      logger.log(Level.INFO, "===================================================");
      logger.log(Level.INFO, "===================================================");
      int webPort = ServerHandler.getWebServerPort(addionalParams.getProperty("WebServerPortFileName"));
      String contextPathName = ServerHandler.getContextPathName(addionalParams.getProperty("WebServerPortFileName"));
      if (!StartupUtil.isHAEnabled()) {
         PatchHandler.loadStartupPatch();
      }

      Thread mainThread = new Thread("MainThread") {
         @Override
         public void run() {
            try {
               ProductStarter.logger.log(Level.INFO, "Invoking the main class: com.adventnet.mfw.Starter.main(): : ");
               Starter.main(params);
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      };
      mainThread.start();
      String splashImageName = addionalParams.getProperty("SplashImageFileName");
      if (splashImageName != null) {
         this.showSplashScreen(addionalParams, webPort, contextPathName);
      }

      this.checkServerStartup(addionalParams, contextPathName);
   }
}
