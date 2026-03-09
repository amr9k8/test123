package com.manageengine.ads.fw.ssl;

import com.adventnet.persistence.PersistenceUtil;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.IOException;
import java.security.KeyStore;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONObject;

public class SSLImpl implements SSLInterface {
   private static Logger out = Logger.getLogger("ADSLogger");
   protected String keystoreDir = SSLConstants.SERVER_HOME + File.separator + "conf";
   protected boolean isSSLEnabled = false;
   protected String keystoreFile = null;
   protected String keystorePass = null;
   protected String keystoreType = null;
   protected boolean isKeystoreEncryptionEnabled = false;

   public SSLImpl() {
      this.initalize(null, null, null, null);
   }

   @Override
   public void initalize(String keystoreFile, String keystorePass, String keystoreType, Boolean isEncryptEnabled) {
      this.isSSLEnabled = this.isSSLEnabled();
      this.keystoreFile = keystoreFile != null ? keystoreFile : this.getKeystoreFile();
      this.keystorePass = keystorePass != null ? keystorePass : this.getKeystorePass();
      this.keystoreType = keystoreType != null ? keystoreType : this.getKeystoreType();
      this.isKeystoreEncryptionEnabled = isEncryptEnabled != null ? isEncryptEnabled : this.isKeystoreEncryptionEnabled();
   }

   @Override
   public boolean isSSLEnabled() {
      JSONObject connection = SSLHandler.getConnectionDetails();
      return connection.optBoolean("IS_SSL_ENABLED");
   }

   @Override
   public boolean isKeystoreEncryptionEnabled() {
      return StartupUtil.getProperties(System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf")
         .getProperty("product.keystorepass.encrypt", "false")
         .equals("true");
   }

   @Override
   public String getKeystorePass() {
      String keystorePass = null;

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         keystorePass = serverXML.getConnectionSettings("name", "SSL", "keystorePass");
         if (this.getMaskedKeystorePass().equals(keystorePass)) {
            keystorePass = this.getEncryptedKeystorePass();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in getKeystorePass ", (Throwable)var3);
      }

      return keystorePass;
   }

   @Override
   public String getHTTPSPortConnectionSettings() {
      return new XMLHandler("server.xml").getConnectionSettings("name", "ssl", "port");
   }

   @Override
   public String getEncryptedKeystorePass() {
      String keystorePass = null;

      try {
         keystorePass = CipherUtil.decrypt(CommonUtil.getProductParamValue("KEYSTORE_PASS"));
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in getEncryptedKeystorePass ", (Throwable)var3);
      }

      return keystorePass;
   }

   @Override
   public String getKeystoreType() {
      XMLHandler serverXML = new XMLHandler("server.xml");
      String type = serverXML.getConnectionSettings("name", "SSL", "keystoreType");
      return type != null && !"".equalsIgnoreCase(type) ? type : KeyStore.getDefaultType();
   }

   @Override
   public String getKeystoreFile() {
      XMLHandler serverXML = new XMLHandler("server.xml");
      return serverXML.getConnectionSettings("name", "SSL", "keystoreFile");
   }

   @Override
   public String getMaskedKeystorePass() {
      return "${" + CommonUtil.getProductTagName() + ".keystorePass}";
   }

   @Override
   public void setSSLConfiguration() {
      try {
         if (this.isSSLEnabled) {
            try {
               String ts = new SimpleDateFormat("dd_MM_yyyy_HH_mm").format(new Date());
               FileUtils.copyFile(
                  new File(this.keystoreDir + File.separator + "server.xml"), new File(this.keystoreDir + File.separator + "server_backup_" + ts + ".xml")
               );
            } catch (IOException var3) {
               out.log(Level.INFO, "Error occurred while taking backup of server.xml : " + var3);
            }

            boolean canMaskPass = false;
            if (this.isKeystoreEncryptionEnabled && this.verifyKeystorePass()) {
               canMaskPass = true;
               this.setEncryptedKeystorePass();
            }

            XMLHandler serverXML = new XMLHandler("server.xml");
            serverXML.updateConnectionSettings("name", "ssl", "keystoreFile", this.keystoreFile);
            serverXML.updateConnectionSettings("name", "ssl", "keystorePass", canMaskPass ? this.getMaskedKeystorePass() : this.keystorePass);
            serverXML.updateConnectionSettings("name", "ssl", "keystoreType", this.keystoreType);
            serverXML.writeToFile();
         } else {
            this.enableSSLConfiguration();
         }

         this.setKeystoreEncryptionStatus(this.isKeystoreEncryptionEnabled);
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in getKeystorePass ", (Throwable)var4);
      }
   }

   @Override
   public void enableSSLConfiguration() {
      try {
         try {
            String ts = new SimpleDateFormat("dd_MM_yyyy_HH_mm").format(new Date());
            FileUtils.copyFile(
               new File(this.keystoreDir + File.separator + "server.xml"), new File(this.keystoreDir + File.separator + "server_backup_" + ts + ".xml")
            );
            FileUtils.copyFile(
               new File(this.keystoreDir + File.separator + "web.xml"), new File(this.keystoreDir + File.separator + "web_backup_" + ts + ".xml")
            );
         } catch (IOException var5) {
            out.log(Level.INFO, "Error occurred while taking backup of web.xml and server.xml : " + var5);
         }

         boolean canMaskPass = false;
         if (this.isKeystoreEncryptionEnabled && this.verifyKeystorePass()) {
            canMaskPass = true;
            this.setEncryptedKeystorePass();
         }

         XMLHandler serverXML = new XMLHandler("server.xml");
         int currentHTTPPort = Integer.valueOf(serverXML.getConnectionSettings("name", "WebServer", "port"));
         int sslPort = System.getProperty("SSL_PORT") != null ? Integer.valueOf(System.getProperty("SSL_PORT")) : currentHTTPPort + 363;

         while (!PersistenceUtil.isPortFree(sslPort, null) && sslPort != SSLAPI.portNo) {
            out.log(Level.INFO, "Checking Free port : " + sslPort++);
         }

         serverXML.updateConnectionSettings("name", "WebServer", "redirectPort", Integer.toString(sslPort));
         serverXML.createSSLConnector(
            String.valueOf(sslPort), this.keystoreFile, canMaskPass ? this.getMaskedKeystorePass() : this.keystorePass, this.keystoreType
         );
         new XMLHandler("web.xml").updateConfidential(true);
         CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "NOTIFY_CONNECTION_CHANGE", "true");
         CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "NOTIFY_CONNECTION_CHANGE_ON_STARTUP", "true");
         ServerHandler.resetRootElement();
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in enableSSLConfiguration ", (Throwable)var6);
      }
   }

   @Override
   public boolean verifyKeystorePass() {
      boolean result = true;

      try {
         new SSLKeystore(FilenameUtils.getName(this.keystoreFile), this.keystorePass, this.keystoreType);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in verifyKeystorePass ", var3.getMessage());
         result = false;
      }

      return result;
   }

   @Override
   public boolean setKeystoreMacro() {
      boolean result = false;

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         result = serverXML.updateConnectionSettings("name", "ssl", "keystorePass", this.getMaskedKeystorePass());
         if (result) {
            serverXML.writeToFile();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in setKeystoreMacro", (Throwable)var3);
      }

      return result;
   }

   @Override
   public boolean removeKeystoreMacro() {
      boolean result = false;

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         result = serverXML.updateConnectionSettings("name", "ssl", "keystorePass", this.getKeystorePass());
         if (result) {
            serverXML.writeToFile();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in removeKeystoreMacro", (Throwable)var3);
      }

      return result;
   }

   @Override
   public void setEncryptedKeystorePass() {
      try {
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "KEYSTORE_PASS", CipherUtil.encrypt(this.keystorePass));
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in setEncryptedKeystorePass ", (Throwable)var2);
      }
   }

   @Override
   public void setKeystoreEncryptionStatus(boolean status) {
      Properties keystoreProp = new Properties();
      keystoreProp.setProperty("product.keystorepass.encrypt", Boolean.toString(status));
      StartupUtil.storeProperties(keystoreProp, System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf");
   }

   @Override
   public boolean isKeystoreMacroRemoved() {
      return StartupUtil.getProperties(System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf")
         .getProperty("product.keystorepass.macro_removed", "false")
         .equals("true");
   }

   @Override
   public void setKeystoreMacroRemoveStatus(boolean status) {
      Properties keystoreProp = new Properties();
      keystoreProp.setProperty("product.keystorepass.macro_removed", Boolean.toString(status));
      StartupUtil.storeProperties(keystoreProp, System.getProperty("server.home") + File.separator + "conf" + File.separator + "system_properties.conf");
   }
}
