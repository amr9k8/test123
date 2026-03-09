package com.manageengine.ads.fw.security.fips;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import com.zoho.mickey.fips.DefaultFIPSHandler;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.KeyStore;
import java.security.Security;
import java.security.KeyStore.Entry;
import java.security.KeyStore.PasswordProtection;
import java.text.MessageFormat;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSFIPSHandler extends DefaultFIPSHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSFIPSHandler.class.getName());
   protected String keystoreFilePath = System.getProperty("server.home") + File.separator + "conf" + File.separator;

   public void configureSecureConnection() {
      try {
         CommonUtil.setFIPSModeStatus(true);
         this.loadFIPSJars();
         Security.addProvider(CommonUtil.getBouncyCastleProvider(CommonUtil.isFIPSModeEnabled()));
         this.migrateCert();
         super.configureSecureConnection();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred while configuring secure connection ", (Throwable)var2);
      }
   }

   private void migrateCert() throws Exception {
      SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
      String cerPass = sslImpl.getKeystorePass();
      this.migrateCert("server.p12", cerPass, cerPass, "PKCS12", "BCFKS");
      this.migrateCert("ssl.jks", "adventnet", cerPass, "JKS", "BCFKS");
      Properties properties = new Properties();
      properties.setProperty("keystoreFile", "./conf/server.bcfks");
      properties.setProperty("keystoreType", "BCFKS");
      properties.setProperty("ciphers", XMLHandler.getProductCiphers());
      properties.setProperty("sslEnabledProtocols", XMLHandler.getProductProtocols());
      ServerHandler.updateValues("Connector", "name", "SSL", properties);
      ServerHandler.remove("Connector", "name", "WebServer");
   }

   private void migrateCert(String certFileName, String certFilePass, String certKSPass, String curKsType, String destKsType) throws Exception {
      String certFileLocation = this.keystoreFilePath + certFileName;
      File curFile = new File(certFileLocation);
      if (!curFile.exists()) {
         LOGGER.log(Level.WARNING, "Certificate file doesn't exist: " + certFileLocation);
      } else {
         String curFilePath = curFile.getAbsolutePath();
         String bkpFile = curFilePath.substring(0, curFilePath.lastIndexOf(".")) + "_old" + curFilePath.substring(curFilePath.lastIndexOf("."));

         try (FileInputStream inputStream = new FileInputStream(curFilePath)) {
            KeyStore sourceKeyStore = KeyStore.getInstance(curKsType);
            sourceKeyStore.load(inputStream, certFilePass.toCharArray());
            KeyStore destKeyStore = KeyStore.getInstance(destKsType);
            destKeyStore.load(null, null);
            Enumeration<String> aliases = sourceKeyStore.aliases();

            while (aliases.hasMoreElements()) {
               String aliasName = aliases.nextElement();
               Entry entry = sourceKeyStore.getEntry(aliasName, new PasswordProtection(certKSPass.toCharArray()));
               destKeyStore.setEntry(aliasName, entry, new PasswordProtection(certKSPass.toCharArray()));
            }

            certFileLocation = curFilePath.substring(0, curFilePath.lastIndexOf(".")) + ".bcfks";

            try (FileOutputStream outputStream = new FileOutputStream(certFileLocation)) {
               destKeyStore.store(outputStream, certFilePass.toCharArray());
               LOGGER.log(Level.INFO, "Converted certificate " + certFileName + " to " + destKsType);
            }
         } catch (Exception var45) {
            LOGGER.log(Level.INFO, "Error migrating certificate: " + var45.getMessage(), (Throwable)var45);
            return;
         }

         boolean isRenamed = curFile.renameTo(new File(bkpFile));
         if (isRenamed) {
            LOGGER.log(Level.INFO, "Successfully backed up old file to: " + bkpFile);
         }
      }
   }

   private void loadFIPSJars() throws MalformedURLException, FileNotFoundException, InvocationTargetException, IllegalAccessException, NoSuchMethodException {
      URLClassLoader urlClassLoader = (URLClassLoader)ClassLoader.getSystemClassLoader();
      Class<?> urlClass = URLClassLoader.class;
      Method method = urlClass.getDeclaredMethod("addURL", URL.class);
      method.setAccessible(true);
      File folder = new File(System.getProperty("server.home") + File.separator + "lib" + File.separator + "fips");
      File[] jarFile = folder.listFiles();

      for (File file : jarFile) {
         if (!file.getName().endsWith(".jar")) {
            throw new FileNotFoundException("FIPS dependent jar file doesn't exist ::: " + file);
         }

         method.invoke(urlClassLoader, file.toURI().toURL());
      }

      LOGGER.log(Level.INFO, "FIPS dependent jars are successfully added to classpath");
   }

   public void preHandle() {
      try {
         PersistenceInitializer.loadModule("adsf");
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (NTLMSSOUtil.isSSOEnabled()) {
            ConsoleOut.println(MessageFormat.format(rb.getString("ads.fips.ntlm_enabled_restriction_exception"), CommonUtil.getProductDisplayName()));
            System.exit(1);
         }

         if (!this.isSSLEnabled()) {
            ConsoleOut.println(MessageFormat.format(rb.getString("ads.fips.http_exception"), CommonUtil.getProductDisplayName()));
            System.exit(1);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in preHandle()", (Throwable)var2);
      }
   }

   public void postHandle() {
      FeatureUtil.setFeatureDetails(CommonUtil.getProductId(), "FIPS", true, null, true);
      this.enableLDAPSSL();
   }

   public void enableLDAPSSL() {
      Criteria c = new Criteria(new Column("ADSDomainConfiguration", "IS_LDAP_SSL_ENABLED"), false, 0);
      Iterator it = DBUtil.getRows("ADSDomainConfiguration", c);

      while (it.hasNext()) {
         Row row = (Row)it.next();
         ADSDomainHandler.updateLDAPSSL(row.getString("DOMAIN_NAME"), true);
      }
   }

   public boolean isSSLEnabled() {
      XMLHandler serverXML = new XMLHandler("server.xml");
      return serverXML.getConnectionSettings().optBoolean("SSL");
   }
}
