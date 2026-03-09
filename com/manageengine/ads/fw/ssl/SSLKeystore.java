package com.manageengine.ads.fw.ssl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Security;
import java.security.KeyStore.PasswordProtection;
import java.security.KeyStore.PrivateKeyEntry;
import java.security.KeyStore.ProtectionParameter;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SSLKeystore {
   private KeyStore keystore;
   private File keystoreFile = null;
   private String keystorePassword = null;
   private String keystoreType = SSLConstants.isFIPSModeEnabled ? "BCFKS" : KeyStore.getDefaultType();
   private static Logger out = Logger.getLogger("ADSLogger");

   SSLKeystore() throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException {
      this.keystoreFile = new File(SSLConstants.SERVER_HOME + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_KEYSTORE_FILE);
      this.setKeystorePassword("adventnet");
      this.initKeystore();
   }

   SSLKeystore(String path, String keystoreFile, String keystorePassword, String keystoreType) throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException, BaseStatusCode {
      String scriptFolder = SSLConstants.SERVER_HOME + File.separator + path + File.separator;
      this.keystoreFile = SecurityFileUtil.getFile(scriptFolder + keystoreFile, scriptFolder);
      this.setKeystorePassword(keystorePassword);
      this.setKeystoreType(keystoreType != null && !keystoreType.equals("") ? keystoreType : this.keystoreType);
      this.initKeystore();
   }

   SSLKeystore(String keystoreFile, String keystorePassword, String keystoreType) throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException, Exception {
      this("conf", keystoreFile, keystorePassword, keystoreType);
   }

   private void initKeystore() throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException {
      this.loadKeystore(this.keystoreFile, this.keystorePassword, this.keystoreType);
      if (!this.keystoreFile.exists()) {
         this.saveKeystore(this.keystoreFile, this.keystorePassword);
      }
   }

   private void saveKeystore() throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException {
      this.saveKeystore(this.keystoreFile, this.keystorePassword);
   }

   private void saveKeystore(File keystoreFile, String keystorePassword) throws IOException, CertificateException, NoSuchAlgorithmException, KeyStoreException {
      FileOutputStream fos = null;

      try {
         this.keystore.store(fos = new FileOutputStream(keystoreFile), this.getCharArray(keystorePassword));
      } finally {
         if (fos != null) {
            try {
               fos.close();
            } catch (Exception var10) {
               var10.printStackTrace();
            }
         }
      }
   }

   private void loadKeystore() throws CertificateException, NoSuchAlgorithmException, KeyStoreException, IOException {
      this.loadKeystore(this.keystoreFile, this.keystorePassword, this.keystoreType);
   }

   private void loadKeystore(File keystoreFile, String keystorePassword, String keystoreType) throws KeyStoreException, CertificateException, NoSuchAlgorithmException, IOException {
      this.keystore = KeyStore.getInstance(keystoreType != null ? keystoreType : this.keystoreType);
      FileInputStream fis = null;

      try {
         if (keystoreFile.exists()) {
            try {
               this.keystore.load(fis = new FileInputStream(keystoreFile), this.getCharArray(keystorePassword));
            } catch (IOException var17) {
               Throwable cause = var17.getCause();
               if (!(cause instanceof NoSuchAlgorithmException)) {
                  throw var17;
               }

               try {
                  this.keystore = KeyStore.getInstance(keystoreType != null ? keystoreType : KeyStore.getDefaultType(), "BC");
                  this.keystore.load(fis = new FileInputStream(keystoreFile), this.getCharArray(keystorePassword));
               } catch (Exception var16) {
                  out.log(Level.INFO, "Exception when using BonucyCastle provider also", (Throwable)var16);
                  throw var17;
               }
            }
         } else {
            this.keystore.load(null, this.getCharArray(keystorePassword));
         }
      } finally {
         if (fis != null) {
            try {
               fis.close();
            } catch (Exception var15) {
               var15.printStackTrace();
            }
         }
      }
   }

   boolean containsAlias(String alias) throws KeyStoreException, CertificateException, NoSuchAlgorithmException, IOException {
      return this.keystore.containsAlias(alias);
   }

   void deleteEntry(String alias) throws CertificateException, NoSuchAlgorithmException, IOException {
      try {
         this.keystore.deleteEntry(alias);
         this.deleteKeyMappingEntry(alias);
         this.saveKeystore();
      } catch (KeyStoreException var3) {
         out.log(Level.INFO, " Alias not found in the specified keystore : " + this.keystoreFile + " alias : " + alias);
      }
   }

   private void backupEntry(String alias) {
      try {
         if (this.keystore.containsAlias(alias)) {
            String keyEntryPassword = this.getKeyEntryPassword(alias);
            ProtectionParameter protectionParam = new PasswordProtection(this.getCharArray(keyEntryPassword));
            PrivateKeyEntry pkEntry = (PrivateKeyEntry)this.keystore.getEntry(alias, protectionParam);
            PrivateKey privateKey = pkEntry.getPrivateKey();
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd_MM_yy_HH_mm");
            X509Certificate[] certArr = (X509Certificate[])pkEntry.getCertificateChain();
            String backupFile = alias.replace("*", "_") + "_" + dateFormat.format(new Date()) + ".jks";
            SSLKeystore backupKeystore = new SSLKeystore("conf", backupFile, keyEntryPassword, null);
            backupKeystore.loadKeystore();
            backupKeystore.getKeystore().setEntry(alias, new PrivateKeyEntry(privateKey, certArr), protectionParam);
            backupKeystore.saveKeystore();
         } else {
            out.log(Level.INFO, "KeyEntry not found for alias : " + alias + " . Hence no backup is done");
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }
   }

   static void setKeystoreMapping(String alias, String keyEntryPassword) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSKeystoreEntry", "ALIAS"), alias, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSKeystoreEntry", c);
         Row r = dO.getRow("ADSKeystoreEntry");
         if (r == null) {
            r = new Row("ADSKeystoreEntry");
            r.set("ALIAS", alias);
            r.set("KEY_PASS", keyEntryPassword);
            dO.addRow(r);
         } else {
            r.set("KEY_PASS", keyEntryPassword);
            dO.updateRow(r);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   private void deleteKeyMappingEntry(String alias) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSKeystoreEntry", "ALIAS"), alias, 0);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   private String getKeyEntryPassword(String alias) {
      String password = "adventnet";

      try {
         Criteria c = new Criteria(Column.getColumn("ADSKeystoreEntry", "ALIAS"), alias, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSKeystoreEntry", c);
         if (!dO.isEmpty()) {
            password = (String)dO.getRow("ADSKeystoreEntry").get("KEY_PASS");
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return password;
   }

   static boolean isDBEntryExists(String alias) {
      boolean result = false;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSKeystoreEntry", "ALIAS"), alias, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSKeystoreEntry", c);
         if (!dO.isEmpty()) {
            result = true;
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return result;
   }

   void applyCertificate(X509Certificate primaryCert, ArrayList<X509Certificate> additionalCerts, PrivateKey privateKey, String keyEntryPassword) throws Exception {
      String alias = CertificateUtil.getCNFromCertificate(primaryCert);
      String tempFile = "temp_server_" + System.currentTimeMillis() + SSLConstants.DEFAULT_STORE_FILE_EXT;
      X509Certificate[] certChain = additionalCerts.toArray(new X509Certificate[additionalCerts.size()]);
      String password = keyEntryPassword != null ? keyEntryPassword : this.getKeyEntryPassword(alias);
      ProtectionParameter protectionParam = new PasswordProtection(password.toCharArray());
      if (privateKey == null) {
         PrivateKeyEntry pkEntry = (PrivateKeyEntry)this.keystore.getEntry(alias, protectionParam);
         privateKey = pkEntry.getPrivateKey();
      }

      PublicKey publicKey = primaryCert.getPublicKey();
      List<String> extendedKeyUsageList = primaryCert.getExtendedKeyUsage();
      if (extendedKeyUsageList != null && !extendedKeyUsageList.contains("1.3.6.1.5.5.7.3.1")) {
         out.log(Level.INFO, " INVALID_CERTIFICATE_FILE extendedKeyUsageList = " + extendedKeyUsageList);
         throw new Exception("00006006");
      } else {
         boolean isKeyPairMatched = false;

         try {
            String[] algorithms;
            if (SSLConstants.isFIPSModeEnabled) {
               algorithms = new String[]{"SHA256withRSA"};
            } else {
               algorithms = new String[]{"SHA256withRSA", "SHA1withECDSA"};
            }

            for (int i = 0; i < algorithms.length; i++) {
               isKeyPairMatched = CertificateUtil.verifyKeyPair(privateKey, publicKey, algorithms[i]);
               if (isKeyPairMatched) {
                  break;
               }
            }
         } catch (Exception var15) {
            out.log(Level.INFO, " ", (Throwable)var15);
         }

         if (!isKeyPairMatched) {
            out.log(Level.INFO, "KeyPair Mismatched");
            throw new Exception("00006007");
         } else {
            this.addEntry(alias, privateKey, certChain, password);
            if (keyEntryPassword != null) {
               setKeystoreMapping(alias, password);
            }

            SSLKeystore pfxKeystore = new SSLKeystore(SSLConstants.DEFAULT_CERTIFICATE_DIR, tempFile, password, SSLConstants.DEFAULT_KEYSTORE_TYPE);
            pfxKeystore.loadKeystore();
            pfxKeystore.getKeystore().setEntry(alias, new PrivateKeyEntry(privateKey, certChain), protectionParam);
            pfxKeystore.saveKeystore();
            SSLAPI.generatedP12FilePassword.set(password);
            SSLAPI.generatedP12File.set(tempFile);
            SSLAPI.primaryCertCN.set(alias);
            SSLAPI.sanNames.set(CertificateUtil.getSubjectAlternativeNames(primaryCert));
         }
      }
   }

   void applyCertificate(
      X509Certificate primaryCert,
      ArrayList<X509Certificate> additionalCerts,
      PrivateKey privateKey,
      String keyEntryPassword,
      String keyStoreFileName,
      String keyStoreDirectory
   ) throws Exception {
      String alias = CertificateUtil.getCNFromCertificate(primaryCert);
      X509Certificate[] certChain = additionalCerts.toArray(new X509Certificate[additionalCerts.size()]);
      String password = keyEntryPassword != null ? keyEntryPassword : this.getKeyEntryPassword(alias);
      ProtectionParameter protectionParam = new PasswordProtection(password.toCharArray());
      if (privateKey == null) {
         PrivateKeyEntry pkEntry = (PrivateKeyEntry)this.keystore.getEntry(alias, protectionParam);
         privateKey = pkEntry.getPrivateKey();
      }

      this.addEntry(alias, privateKey, certChain, password);
      if (keyEntryPassword != null) {
         setKeystoreMapping(alias, password);
      }

      SSLKeystore pfxKeystore = new SSLKeystore(keyStoreDirectory, keyStoreFileName, password, SSLConstants.DEFAULT_KEYSTORE_TYPE);
      pfxKeystore.loadKeystore();
      pfxKeystore.getKeystore().setEntry(alias, new PrivateKeyEntry(privateKey, certChain), protectionParam);
      pfxKeystore.saveKeystore();
   }

   void addEntry(String alias, PrivateKey privateKey, X509Certificate[] certChain, String password) throws Exception {
      this.backupEntry(alias);
      this.loadKeystore();
      this.keystore.setEntry(alias, new PrivateKeyEntry(privateKey, certChain), new PasswordProtection(password.toCharArray()));
      this.saveKeystore();
   }

   private char[] getCharArray(String password) {
      return password != null ? password.toCharArray() : null;
   }

   private void setKeystoreType(String keystoreType) {
      this.keystoreType = keystoreType;
   }

   KeyStore getKeystore() {
      return this.keystore;
   }

   String getPassword() {
      return this.keystorePassword;
   }

   String getKeyStorePath() {
      return this.keystoreFile.getPath();
   }

   public File getKeystoreFile() {
      return this.keystoreFile;
   }

   public void setKeystoreFile(File keystoreFile) {
      this.keystoreFile = keystoreFile;
   }

   public String getKeystorePassword() {
      return this.keystorePassword;
   }

   private void setKeystorePassword(String keystorePassword) {
      this.keystorePassword = keystorePassword;
   }

   static {
      if (!SSLConstants.isFIPSModeEnabled) {
         try {
            Security.addProvider(com.manageengine.ads.fw.common.util.CommonUtil.getBouncyCastleProvider(false));
         } catch (Exception var1) {
            throw new RuntimeException(var1);
         }
      }
   }
}
