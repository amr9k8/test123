package com.adventnet.sym.adsm.start.util;

public class SDInstallUtil {
   private static PortCheckerUtil pcUtil = null;
   public static final String PRODUCT_SERVICE_NAME = "ADSelfServicePlus";
   public static final int NO_PROBLEM = 0;
   public static final int PORT_OCCUPIED_BY_OTHERS = 1;
   public static final int PORT_OUT_OF_RANGE = 3;

   public static String getAliasName(String webServerPortFile) {
      if (webServerPortFile == null) {
         webServerPortFile = "..\\conf\\server.xml";
      }

      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getAliasName();
   }

   public static int getWebServerPort(String webServerPortFile) {
      if (webServerPortFile == null) {
         webServerPortFile = "..\\conf\\server.xml";
      }

      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getPort("WebServer");
   }

   public static String getContextPathName(String webServerPortFile) {
      if (webServerPortFile == null) {
         webServerPortFile = "..\\conf\\server.xml";
      }

      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getContextPathName(webServerPortFile);
   }

   public static String getWebServerAddr(String webServerPortFile) {
      if (webServerPortFile == null) {
         webServerPortFile = "..\\conf\\server.xml";
      }

      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getWebServerAddr("WebServer");
   }

   private static void createPortCheckUtil() {
      if (pcUtil == null) {
         String webServerPortFile = "..\\conf\\server.xml";
         pcUtil = new PortCheckerUtil(webServerPortFile);
      }
   }

   public static int getWebServerPort() {
      String webServerPortFile = "..\\conf\\server.xml";
      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getPort("WebServer");
   }

   public static int getSSLPort() {
      String webServerPortFile = "..\\conf\\server.xml";
      if (pcUtil == null) {
         pcUtil = new PortCheckerUtil(webServerPortFile);
      } else {
         pcUtil.parseXml(webServerPortFile);
      }

      return pcUtil.getPort("SSL");
   }

   public static int getHttpPortRelevantToHttps(int port) {
      int diffVal = 363;
      return port - diffVal;
   }

   public static int getSSLPortForWebServerPort(int port) {
      int diffVal = 363;
      return port + diffVal;
   }
}
