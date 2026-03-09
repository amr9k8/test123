package com.zoho.tools.util;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProxyProperties {
   private static final Logger LOGGER = Logger.getLogger(ProxyProperties.class.getName());
   private String proxyAddress;
   private String proxyPort;
   private String proxyUserName;
   private String proxyPass;
   private static final File PROPS_FILE = Paths.get(UpdateManagerUtil.getHomeDirectory(), "conf", "um_proxy.props").toFile();
   private static final File PROPS_FILE_TEMP = Paths.get(UpdateManagerUtil.getHomeDirectory(), "conf", "um_proxy.props.old").toFile();

   public String getProxyAddress() {
      return this.proxyAddress;
   }

   public void setProxyAddress(String proxyAddress) {
      this.proxyAddress = proxyAddress;
   }

   public String getProxyPort() {
      return this.proxyPort;
   }

   public void setProxyPort(String proxyPort) {
      this.proxyPort = proxyPort;
   }

   public String getProxyUserName() {
      return this.proxyUserName;
   }

   public void setProxyUserName(String proxyUserName) {
      this.proxyUserName = proxyUserName;
   }

   public String getProxyPass() {
      return this.proxyPass;
   }

   public void setProxyPass(String proxyPass) {
      this.proxyPass = proxyPass;
   }

   public static void write(ProxyProperties props) throws Exception {
      if (props != null) {
         if (Files.exists(PROPS_FILE.toPath())) {
            FileUtil.moveDirectory(PROPS_FILE, PROPS_FILE_TEMP);
         }

         try (FileOutputStream fos = new FileOutputStream(PROPS_FILE)) {
            Properties properties = new Properties();
            properties.put(ProxyProperties.ProxySettings.PROXY_ADDRESS.getKey(), props.getProxyAddress() != null ? props.getProxyAddress() : "");
            properties.put(ProxyProperties.ProxySettings.PROXY_PORT.getKey(), props.getProxyPort() != null ? props.getProxyPort() : "");
            properties.put(ProxyProperties.ProxySettings.PROXY_USERNAME.getKey(), props.getProxyUserName() != null ? props.getProxyUserName() : "");
            if (CryptoHelper.isInitialized()) {
               if (CryptoHelper.isEncrypted(props.getProxyPass())) {
                  props.setProxyPass(CryptoHelper.decrypt(props.getProxyPass()));
               }

               properties.put(
                  ProxyProperties.ProxySettings.PROXY_PASSWORD.getKey(), props.getProxyPass() != null ? CryptoHelper.encrypt(props.getProxyPass()) : ""
               );
            } else {
               properties.put(ProxyProperties.ProxySettings.PROXY_PASSWORD.getKey(), props.getProxyPass() != null ? props.getProxyPass() : "");
            }

            properties.store(fos, "Proxy Settings");
            Files.deleteIfExists(PROPS_FILE_TEMP.toPath());
            LOGGER.log(Level.INFO, "Stored Proxy information successfully");
         } catch (Exception var14) {
            Files.deleteIfExists(PROPS_FILE.toPath());
            FileUtil.moveDirectory(PROPS_FILE_TEMP, PROPS_FILE);
            throw var14;
         }
      }
   }

   public static ProxyProperties read() throws Exception {
      ProxyProperties props = null;
      if (Files.exists(PROPS_FILE.toPath())) {
         boolean isReWrite = false;

         try (FileInputStream fis = new FileInputStream(PROPS_FILE)) {
            Properties properties = new Properties();
            props = new ProxyProperties();
            properties.load(fis);
            props.setProxyAddress(properties.getProperty(ProxyProperties.ProxySettings.PROXY_ADDRESS.getKey(), ""));
            props.setProxyPort(properties.getProperty(ProxyProperties.ProxySettings.PROXY_PORT.getKey(), ""));
            props.setProxyUserName(properties.getProperty(ProxyProperties.ProxySettings.PROXY_USERNAME.getKey(), ""));
            String password = properties.getProperty(ProxyProperties.ProxySettings.PROXY_PASSWORD.getKey(), "");
            if (password != null && !password.isEmpty()) {
               if (CryptoHelper.isEncrypted(password)) {
                  password = CryptoHelper.decrypt(password);
               } else {
                  isReWrite = true;
               }
            }

            props.setProxyPass(password);
         }

         if (isReWrite) {
            write(props);
            LOGGER.log(Level.INFO, "Proxy password encrypted and successfully written to um_proxy.props file");
         }
      }

      return props;
   }

   private static enum ProxySettings {
      PROXY_ADDRESS("PROXY_ADDRESS"),
      PROXY_PORT("PROXY_PORT"),
      PROXY_USERNAME("PROXY_USERNAME"),
      PROXY_PASSWORD("PROXY_PASSWORD");

      String key;

      private ProxySettings(String key) {
         this.key = key;
      }

      public String getKey() {
         return this.key;
      }
   }
}
