package com.manageengine.ads.fw.onpremise.logging.logforwarder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SyslogForwardFileConfigHandler {
   private ArrayList<HashMap> forwarderMap = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile SyslogForwardFileConfigHandler instance = null;
   private HashMap<String, LogForwardInterface> logForwarderInstanceMap = null;
   private static String[] configKeys = new String[]{
      "PORT",
      "FORWARDER_NAME",
      "FORWARDER_CLASS",
      "IS_ENABLED",
      "HOST",
      "severity",
      "protocol",
      "keyValueSeparator",
      "keyPrefix",
      "valueSuffix",
      "PRODUCT_NAME",
      "DEBUG_LOGS",
      "version",
      "IS_DEFAULT",
      "CONFIG_ID",
      "TYPE",
      "ACCESS_LOGS",
      "SAVE_AS_FILE",
      "LOGFORWARDER_WAIT_ON_SOCKET_ERROR"
   };
   private static String fileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "logforwarding.properties";

   public static SyslogForwardFileConfigHandler getInstance() {
      if (instance == null) {
         instance = new SyslogForwardFileConfigHandler();
         instance.init();
      }

      return instance;
   }

   private void init() {
      try {
         File confFile = new File(fileName);
         if (confFile.exists() && confFile.length() != 0L) {
            Properties props = new Properties();

            try (InputStream in = new FileInputStream(confFile)) {
               props.load(in);
               String forwarders = props.getProperty("FORWARDERS");
               String[] arr = forwarders.split(",");
               this.forwarderMap = new ArrayList<>();

               for (int i = 0; i < arr.length; i++) {
                  String name = arr[i];
                  if (!name.equals("")) {
                     HashMap<String, String> map = new HashMap<>();

                     for (int j = 0; j < configKeys.length; j++) {
                        String configName = configKeys[j];
                        map.put(configName, props.getProperty(name + "_" + configName, ""));
                     }

                     this.forwarderMap.add(map);
                  }
               }
            } catch (Exception var23) {
               this.forwarderMap = null;
            }
         }

         this.initForwarderMap();
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "Exception in ApplicationLogForwarderFileHandler.init() : ", (Throwable)var24);
      }
   }

   private void initForwarderMap() {
      try {
         if (this.forwarderMap != null && !this.forwarderMap.isEmpty()) {
            this.logForwarderInstanceMap = new HashMap<>();

            for (HashMap map : this.forwarderMap) {
               String className = (String)map.get("FORWARDER_CLASS");
               LogForwardInterface instance = (LogForwardInterface)Class.forName(className, false, this.getClass().getClassLoader()).newInstance();
               this.logForwarderInstanceMap.put((String)map.get("FORWARDER_NAME"), instance);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in ApplicationLogForwarderFileHandler.initForwarderMap() : ", (Throwable)var5);
      }
   }

   public ArrayList<?> getForwarderMap() {
      return this.forwarderMap;
   }

   public void updateConfiguration(Properties configProps) {
      OutputStream outStream = null;

      try {
         File confFile = new File(fileName);
         if (!confFile.exists()) {
            confFile.createNewFile();
            outStream = new FileOutputStream(confFile);
            configProps.store(outStream, "");
         } else if (confFile.exists() && confFile.length() != 0L) {
            InputStream in = new FileInputStream(confFile);
            Properties props = new Properties();
            props.load(in);
            in.close();
            String oldForwarders = props.getProperty("FORWARDERS");
            String newForwarder = configProps.getProperty("FORWARDERS");
            newForwarder = newForwarder.replaceAll(",", "");
            List<String> forwarders = Arrays.asList(oldForwarders.split(","));
            if (forwarders.contains(newForwarder)) {
               configProps.put("FORWARDERS", oldForwarders);
            } else {
               configProps.put("FORWARDERS", oldForwarders + newForwarder + ",");
            }

            props.putAll(configProps);
            outStream = new FileOutputStream(confFile);
            outStream.write("".getBytes());
            props.store(outStream, null);
         }

         this.revokeInstance();
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "ApplicationLogForwarderFileHandler.updateConfiguration :", (Throwable)var17);
      } finally {
         try {
            outStream.close();
         } catch (Exception var16) {
            logger.log(Level.SEVERE, "Exception while closing OutputStream ApplicationLogForwarderFileHandler.updateConfiguration :", (Throwable)var16);
         }
      }
   }

   public void removeConfig(Long configId) {
      try {
         String forwarderName = "";

         for (HashMap map : this.forwarderMap) {
            if (Long.parseLong((String)map.get("CONFIG_ID")) == configId) {
               forwarderName = (String)map.get("FORWARDER_NAME");
               break;
            }
         }

         File confFile = new File(fileName);
         InputStream in = new FileInputStream(confFile);
         Properties prop = new Properties();
         prop.load(in);
         in.close();
         String forwarders = prop.getProperty("FORWARDERS");

         for (int j = 0; j < configKeys.length; j++) {
            String configName = configKeys[j];
            String key = forwarderName + "_" + configName;
            if (prop.containsKey(key)) {
               prop.remove(key);
            }
         }

         forwarders = forwarders.replace(forwarderName + ",", "");
         prop.put("FORWARDERS", forwarders);
         OutputStream out = new FileOutputStream(confFile);
         prop.store(out, null);
         out.close();
         this.revokeInstance();
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in ApplicationLogForwarderFileHandler.removeConfig :", (Throwable)var11);
      }
   }

   public void initiateForwarding(String forwarderName, HashMap msg, HashMap config) {
      try {
         this.logForwarderInstanceMap.get(forwarderName).sendMessage(msg, config);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "SyslogForwardFileConfigHandler.initiateForwarding() :", (Throwable)var5);
      }
   }

   public void revokeInstance() {
      try {
         instance.init();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while revoking instance ApplicationLogForwarderFileHandler.revokeInstance :", (Throwable)var2);
      }
   }
}
