package com.manageengine.ads.fw.util.virtualip;

import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.startup.process.ProcessInfoParser;
import com.manageengine.ads.startup.util.ServerHandler;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;
import java.util.logging.Logger;

public class ConfigureVirtualIP {
   public static String systemPropsConf = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "system_properties.conf";
   public static String processInfoConf = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "ProcessInfo.xml";
   public static ADSResourceBundle i18n = getResourceBundle(System.getProperty("LOCALE"));
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static ADSResourceBundle getADSResourceBundle() {
      return i18n;
   }

   public static void updateConfFiles(String address, String httpPort, String httpsPort) throws Exception {
      updateServerConf(address, httpPort, httpsPort);
      updateSystemProperties(address);
      ProcessInfoParser processInfoParser = new ProcessInfoParser(processInfoConf);
      processInfoParser.updateProcessUrlInfo(address);
   }

   private static void updateServerConf(String address, String httpPort, String httpsPort) throws Exception {
      String message = null;

      try {
         Properties prop = new Properties();
         prop.setProperty("WebServer", httpPort);
         if (httpsPort != null) {
            prop.setProperty("SSL", httpsPort);
         }

         prop.setProperty("address", address);
         Properties props = ServerHandler.updateServerConfig(prop);
         if (props.containsKey("HTTP") || props.containsKey("HTTPS")) {
            message = getPortExceptionMessage(props);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
         throw new Exception("Error in updating server.xml. ");
      }

      if (message != null) {
         throw new Exception(message);
      }
   }

   private static String getPortExceptionMessage(Properties props) {
      Integer httpMsg = (Integer)props.get("HTTP");
      Integer httpsMsg = (Integer)props.get("HTTPS");
      String message = "";
      if (httpMsg != null && httpMsg == 1) {
         message = message + i18n.getString("ads.fw.util.virtualip.http_port_alreay_in_use");
      }

      if (httpsMsg != null && httpsMsg == 1) {
         message = message + i18n.getString("ads.fw.util.virtualip.https_port_alreay_in_use");
      }

      if (httpMsg != null && httpMsg == 3 || httpsMsg != null && httpsMsg == 3) {
         message = message + i18n.getString("ads.fw.util.virtualip.port_out_of_range");
      }

      return message;
   }

   private static void updateSystemProperties(String address) throws Exception {
      try {
         Properties prop = new Properties();
         prop.load(new FileInputStream(systemPropsConf));
         prop.setProperty("address", address);
         prop.store(new FileOutputStream(systemPropsConf), null);
      } catch (Exception var2) {
         var2.printStackTrace();
         throw new Exception("Error in updating system_properties.conf. ");
      }
   }

   public static String getSystemProperties(String key) {
      String str = null;

      try {
         if (!new File(systemPropsConf).exists()) {
            systemPropsConf = ".." + File.separator + "conf" + File.separator + "system_properties.conf";
         }

         Properties prop = new Properties();
         prop.load(new FileInputStream(systemPropsConf));
         str = prop.getProperty(key);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return str;
   }

   public static boolean isHttpsEnabled() {
      return ServerHandler.getSSLPort() != -1;
   }

   private static ADSResourceBundle getResourceBundle(String localeString) {
      ADSResourceBundle rb = null;

      try {
         StandAlonePersistence standAlonePersistence = new StandAlonePersistence();
         standAlonePersistence.startServer();
         rb = I18N.getInstance().getBundle(I18NUtil.getLocale(localeString));
         standAlonePersistence.stopDB();
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return rb;
   }
}
