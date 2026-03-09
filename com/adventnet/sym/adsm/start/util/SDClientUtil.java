package com.adventnet.sym.adsm.start.util;

import com.manageengine.ads.fw.ssl.ADSURLConnection;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.HttpURLConnection;

public class SDClientUtil {
   private String servlet = "/servlet/ADSMServerStatusServlet";
   private static final int MAX_COUNT = 3;
   static int currentCount = 0;

   public static void main(String[] args) {
      if (args.length < 2) {
         System.out.println("Usage : java com.adventnet.sym.adsm.server.utils.ClientUtil <server.xml path> <timeout in second> ");
         System.exit(1);
      }

      long timeout = 0L;
      String urlStr = "http://";
      String filePath = args[0];
      int webPort = SDInstallUtil.getWebServerPort(filePath);
      String serverAddr = SDInstallUtil.getWebServerAddr(filePath);
      urlStr = urlStr + serverAddr + ":" + webPort;
      System.out.println("The URL STR in sdclient Util : " + urlStr);

      try {
         timeout = Long.parseLong(args[1]);
      } catch (NumberFormatException var13) {
         System.out.println("Timeout should be in integer value");
         System.exit(1);
      }

      SDClientUtil statusChecker = new SDClientUtil();
      long startTime = System.currentTimeMillis();
      timeout *= 1000L;

      boolean status;
      for (status = statusChecker.isServerAlreadyRunning(urlStr);
         !status && System.currentTimeMillis() - startTime < timeout;
         status = statusChecker.isServerAlreadyRunning(urlStr)
      ) {
         try {
            Thread.sleep(1000L);
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      }

      if (status) {
         System.exit(webPort);
      } else {
         System.out.println(" ADSM Server is not running. Please start the server and connect client");
         System.exit(-2);
      }

      System.exit(webPort);
   }

   public boolean isServerAlreadyRunning(String url) {
      HttpURLConnection connection = null;
      boolean toReturn = false;

      boolean exp;
      try {
         connection = ADSURLConnection.openADSURLConnection(url + this.servlet);
         if (connection != null) {
            connection.setRequestMethod("GET");
            connection.connect();
            BufferedReader rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line = null;

            while ((line = rd.readLine()) != null) {
               sb.append(line);
            }

            String serverResponse = sb.toString();
            currentCount = 0;
            if (!"ADSMServerRunning".equalsIgnoreCase(serverResponse)) {
               return toReturn;
            }

            return true;
         }

         exp = false;
      } catch (ConnectException var26) {
         System.out.println("Exception while checking server status." + var26.getMessage());
         return toReturn;
      } catch (IOException var27) {
         var27.printStackTrace();
         currentCount++;
         if (this.canCheckAgain()) {
            try {
               Thread.sleep(500L);
            } catch (Exception var25) {
               var25.printStackTrace();
            }

            toReturn = this.isServerAlreadyRunning(url);
         }

         return toReturn;
      } catch (Exception var28) {
         var28.printStackTrace();
         return toReturn;
      } finally {
         try {
            this.closeConnection(connection);
         } catch (Exception var24) {
            var24.printStackTrace();
         }
      }

      return exp;
   }

   private String getReqURL(String serverAddress, int serverPortNo, String path) {
      System.out.println("Requesting URL");
      StringBuffer sb = new StringBuffer(30);
      sb.append("http://");
      sb.append(serverAddress);
      sb.append(":");
      sb.append(serverPortNo);
      sb.append(path);
      return sb.toString();
   }

   private void closeConnection(HttpURLConnection connection) {
      if (connection != null) {
         connection.disconnect();
         HttpURLConnection var2 = null;
      }
   }

   private boolean canCheckAgain() {
      return currentCount < 3;
   }
}
