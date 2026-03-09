package com.zoho.tools;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.zoho.tools.util.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.security.InvalidKeyException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.SignatureException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;
import java.util.logging.Logger;
import sun.security.pkcs.PKCS7;
import sun.security.util.SignatureFileVerifier;
import sun.security.x509.BasicConstraintsExtension;
import sun.security.x509.X509CertImpl;

public class CertificateUtil {
   public static final Logger LOGGER = Logger.getLogger(CertificateUtil.class.getName());
   public static final String KEYSTORE = UpdateManagerUtil.getKeyStoreBasedOnDomain();
   public static final String BLACKLISTED_IDENTIFIER = "blacklisted_";
   public static final String KEYSTORE_TYPE = new SecureRandom().getProvider().getName().equals("BCFIPS") ? "bcfks" : KeyStore.getDefaultType();

   public static void importCertificate(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      if (certificateFilePath == null) {
         throw new IllegalArgumentException("Certificate path cannot be null");
      } else if (!certificateFilePath.endsWith(".cer") && !certificateFilePath.endsWith(".crt")) {
         throw new IllegalArgumentException("Invalid Certificate File is specified");
      } else {
         importCertificate(getCertificate(certificateFilePath), keyStoreDir, keyStorePass);
      }
   }

   public static void importCertificate(X509Certificate newCertificate, String keyStoreDir, String keyStorePass) throws Exception {
      if (newCertificate == null) {
         throw new IllegalArgumentException("Invalid X.509 certificate specified");
      } else if (keyStorePass == null || keyStorePass.isEmpty()) {
         throw new IllegalArgumentException("Invalid keystore password is specified");
      } else if (keyStoreDir != null && !keyStoreDir.isEmpty()) {
         KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
         char[] password = keyStorePass.toCharArray();
         File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
         if (!keystoreFile.exists()) {
            LOGGER.log(Level.INFO, "Creating new Keystore at {0} :: {1}", new Object[]{keystoreFile.getAbsolutePath(), keystoreFile.createNewFile()});
            keystore.load(null, password);
         } else {
            try (FileInputStream kis = new FileInputStream(keystoreFile)) {
               keystore.load(kis, password);
            }
         }

         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            X509Certificate certificate = (X509Certificate)keystore.getCertificate(alias);
            if (certificate.equals(newCertificate)) {
               LOGGER.log(Level.INFO, "Certificate already exists");
               return;
            }
         }

         keystore.setCertificateEntry(String.valueOf(UUID.randomUUID()), newCertificate);

         try (FileOutputStream out = new FileOutputStream(keystoreFile)) {
            keystore.store(out, password);
         }

         LOGGER.log(Level.INFO, "Certificate identified by alias {0} imported successfully", getAlias(newCertificate, keyStoreDir, keyStorePass));
      } else {
         throw new IllegalArgumentException("Invalid keystore directory is specified");
      }
   }

   public static List<X509Certificate> getCertificates(String keyStoreDir, String keyStorePass) {
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
      if (!keystoreFile.exists()) {
         return Collections.emptyList();
      } else {
         List<X509Certificate> certificateList = new ArrayList<>();

         try {
            char[] password = keyStorePass.toCharArray();
            KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);

            try (FileInputStream kis = new FileInputStream(keystoreFile)) {
               keystore.load(kis, password);
            }

            Enumeration<String> aliases = keystore.aliases();

            while (aliases.hasMoreElements()) {
               String alias = aliases.nextElement();
               if (!alias.startsWith("blacklisted_")) {
                  X509Certificate certificate = (X509Certificate)keystore.getCertificate(alias);
                  certificateList.add(certificate);
               }
            }
         } catch (NoSuchAlgorithmException | IOException | KeyStoreException | CertificateException var19) {
            LOGGER.log(Level.SEVERE, "Exception occurred while fetching certificates");
            LOGGER.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
         }

         return certificateList;
      }
   }

   public static X509Certificate getClientCertificate(X509Certificate[] certificates) {
      if (certificates == null) {
         return null;
      } else {
         for (X509Certificate certificate : certificates) {
            try {
               if (!KEYSTORE_TYPE.equals("bcfks")) {
                  if (certificate instanceof X509CertImpl) {
                     Object bc = ((BasicConstraintsExtension)((X509CertImpl)certificate).get("x509.info.extensions.BasicConstraints")).get("is_ca");
                     if (!Boolean.parseBoolean(String.valueOf(bc))) {
                        return certificate;
                     }
                  } else if (certificate.getBasicConstraints() != -1) {
                     return certificate;
                  }
               } else if (certificate.getBasicConstraints() == -1) {
                  return certificate;
               }
            } catch (IOException | CertificateException var6) {
               return certificate;
            }
         }

         return certificates[0];
      }
   }

   private static X509Certificate getCertificate(String certificateFilePath) throws IOException, CertificateException {
      CertificateFactory fac = CertificateFactory.getInstance("X509");

      X509Certificate var4;
      try (FileInputStream is = new FileInputStream(certificateFilePath)) {
         var4 = (X509Certificate)fac.generateCertificate(is);
      }

      return var4;
   }

   public static boolean isSelfSigned(String certificateFilePath) throws Exception {
      return isSelfSigned(getCertificate(certificateFilePath));
   }

   public static boolean isSelfSigned(X509Certificate cert) throws CertificateException, NoSuchAlgorithmException, NoSuchProviderException {
      try {
         PublicKey key = cert.getPublicKey();
         cert.verify(key);
         return true;
      } catch (InvalidKeyException | SignatureException var2) {
         return false;
      }
   }

   public static boolean removeCertificate(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);

      try (FileInputStream fis = new FileInputStream(keystoreFile)) {
         keystore.load(fis, keyStorePass.toCharArray());
         X509Certificate certificate = getCertificate(certificateFilePath);
         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (keystore.isCertificateEntry(alias)) {
               X509Certificate certFromKeystore = (X509Certificate)keystore.getCertificate(alias);
               if (certFromKeystore.equals(certificate)) {
                  keystore.deleteEntry(alias);
                  LOGGER.log(Level.INFO, "removed a certificate {0} from the keystore", alias);
                  keystore.store(new FileOutputStream(keystoreFile), keyStorePass.toCharArray());
                  return true;
               }
            }
         }

         return false;
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Could not remove a certificate from the keystore : {0}", KEYSTORE);
         throw var24;
      }
   }

   public static boolean blackListCertificate(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      if (certificateFilePath == null) {
         throw new IllegalArgumentException("Certificate path cannot be null");
      } else if (!certificateFilePath.endsWith(".cer") && !certificateFilePath.endsWith(".crt")) {
         throw new IllegalArgumentException("Invalid Certificate File is specified");
      } else {
         return blackListCertificate(getCertificate(certificateFilePath), keyStoreDir, keyStorePass);
      }
   }

   public static boolean blackListCertificate(X509Certificate certificate, String keyStoreDir, String keyStorePass) throws Exception {
      KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);

      try (FileInputStream fis = new FileInputStream(keystoreFile)) {
         keystore.load(fis, keyStorePass.toCharArray());
         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (keystore.isCertificateEntry(alias)) {
               X509Certificate certFromKeystore = (X509Certificate)keystore.getCertificate(alias);
               if (certFromKeystore.equals(certificate)) {
                  keystore.deleteEntry(alias);
                  String newAliasName = "blacklisted_" + alias;
                  keystore.setCertificateEntry(newAliasName, certFromKeystore);
                  keystore.store(new FileOutputStream(keystoreFile), keyStorePass.toCharArray());
                  LOGGER.log(Level.INFO, "blacklisted a certificate {0} from the keystore", alias);
                  return true;
               }
            }
         }

         return false;
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "could not blacklist a certificate from the keystore : {0}", KEYSTORE);
         throw var24;
      }
   }

   public static boolean isBlackListed(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      X509Certificate certificate = getCertificate(certificateFilePath);
      return isBlackListed(certificate, keyStoreDir, keyStorePass);
   }

   public static boolean isBlackListed(X509Certificate certificate, String keyStoreDir, String keyStorePass) throws Exception {
      KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);

      try (FileInputStream fis = new FileInputStream(keystoreFile)) {
         keystore.load(fis, keyStorePass.toCharArray());
         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            if (keystore.isCertificateEntry(alias)) {
               X509Certificate certFromKeystore = (X509Certificate)keystore.getCertificate(alias);
               if (certFromKeystore.equals(certificate)) {
                  return alias.startsWith("blacklisted_");
               }
            }
         }

         return false;
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting a certificate from the keystore : {0}", KEYSTORE);
         throw var23;
      }
   }

   public static boolean isKeyStoreExists(String keyStoreDir) {
      return new File(keyStoreDir + File.separator + KEYSTORE).exists();
   }

   public static String getAlias(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      if (certificateFilePath == null) {
         throw new IllegalArgumentException("Certificate path cannot be null");
      } else if (!certificateFilePath.endsWith(".cer") && !certificateFilePath.endsWith(".crt")) {
         throw new IllegalArgumentException("Invalid Certificate File is specified");
      } else {
         return getAlias(getCertificate(certificateFilePath), keyStoreDir, keyStorePass);
      }
   }

   public static String getAlias(X509Certificate newCertificate, String keyStoreDir, String keyStorePass) throws Exception {
      KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
      char[] password = keyStorePass.toCharArray();
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
      if (!keystoreFile.exists()) {
         return null;
      } else {
         try (FileInputStream kis = new FileInputStream(keystoreFile)) {
            keystore.load(kis, password);
         }

         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            X509Certificate certificate = (X509Certificate)keystore.getCertificate(alias);
            if (certificate.equals(newCertificate)) {
               return alias;
            }
         }

         return null;
      }
   }

   public static boolean isCertificateExists(String certificateFilePath, String keyStoreDir, String keyStorePass) throws Exception {
      X509Certificate newCertificate = getCertificate(certificateFilePath);
      return isCertificateExists(newCertificate, keyStoreDir, keyStorePass);
   }

   public static boolean isCertificateExists(X509Certificate newCertificate, String keyStoreDir, String keyStorePass) throws Exception {
      KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
      char[] password = keyStorePass.toCharArray();
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
      if (!keystoreFile.exists()) {
         return false;
      } else {
         try (FileInputStream kis = new FileInputStream(keystoreFile)) {
            keystore.load(kis, password);
         }

         Enumeration<String> aliases = keystore.aliases();

         while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            X509Certificate certificate = (X509Certificate)keystore.getCertificate(alias);
            if (certificate.equals(newCertificate)) {
               return true;
            }
         }

         return false;
      }
   }

   /** @deprecated */
   public static List<X509Certificate> getCertificates(String ppmFilePath) {
      List<X509Certificate> signatures = new ArrayList<>();

      try (JarFile jarFile = new JarFile(ppmFilePath, true)) {
         boolean hasSignature = false;
         Enumeration<JarEntry> entries = jarFile.entries();

         while (entries.hasMoreElements()) {
            JarEntry jarEntry = entries.nextElement();

            try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
               String name = jarEntry.getName();
               if (SignatureFileVerifier.isSigningRelated(name) && SignatureFileVerifier.isBlockOrSF(name)) {
                  hasSignature = hasSignature || SignatureFileVerifier.isBlockOrSF(name);

                  try {
                     if (!name.endsWith(".SF")) {
                        PKCS7 pkcs7 = new PKCS7(inputStream);
                        signatures.addAll(Arrays.asList(pkcs7.getCertificates()));
                     }
                  } catch (IOException var36) {
                     LOGGER.log(Level.SEVERE, "Unable to parse signature file {0}", name);
                     LOGGER.log(Level.SEVERE, var36.getMessage(), (Throwable)var36);
                  }
               }
            }
         }
      } catch (IOException var41) {
         LOGGER.log(Level.SEVERE, var41.getMessage(), (Throwable)var41);
      }

      return signatures;
   }

   public static Map<String, X509Certificate> getCertificatesWithAlias(String keyStoreDir, String keyStorePass) {
      return getCertificatesWithAlias(keyStoreDir, keyStorePass, KEYSTORE_TYPE);
   }

   private static Map<String, X509Certificate> getCertificatesWithAlias(String keyStoreDir, String keyStorePass, String keyStoreType) {
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
      if (!keystoreFile.exists()) {
         return Collections.emptyMap();
      } else {
         Map<String, X509Certificate> certificateList = new HashMap<>();

         try {
            char[] password = keyStorePass.toCharArray();
            KeyStore keystore = KeyStore.getInstance(keyStoreType);

            try (FileInputStream kis = new FileInputStream(keystoreFile)) {
               keystore.load(kis, password);
            }

            Enumeration<String> aliases = keystore.aliases();

            while (aliases.hasMoreElements()) {
               String alias = aliases.nextElement();
               X509Certificate certificate = (X509Certificate)keystore.getCertificate(alias);
               certificateList.put(alias, certificate);
            }
         } catch (NoSuchAlgorithmException | IOException | KeyStoreException | CertificateException var20) {
            LOGGER.log(
               Level.SEVERE,
               "Unable to fetch certificates from keystore. Reason:: {0}. Returning empty certificate list and continuing to proceed with other process(es).",
               var20.getMessage()
            );
            LOGGER.log(Level.FINE, var20.getMessage(), (Throwable)var20);
         }

         return certificateList;
      }
   }

   public static boolean rotateKeyStorePassword(String keyStoreDir, String oldPassword, String newPassword) {
      return rotateKeyStorePassword(keyStoreDir, newPassword, getCertificatesWithAlias(keyStoreDir, oldPassword));
   }

   private static boolean rotateKeyStorePassword(String keyStoreDir, String newPassword, Map<String, X509Certificate> certificates) {
      File keystoreFile = new File(keyStoreDir + File.separator + KEYSTORE);
      File oldKeystoreFile = new File(keyStoreDir + File.separator + KEYSTORE + ".old");

      boolean ioException;
      try {
         FileUtil.moveDirectory(keystoreFile, oldKeystoreFile);
         KeyStore keystore = KeyStore.getInstance(KEYSTORE_TYPE);
         LOGGER.log(Level.INFO, "Creating new Keystore at {0} :: {1}", new Object[]{keystoreFile.getAbsolutePath(), keystoreFile.createNewFile()});
         keystore.load(null, newPassword.toCharArray());

         for (String alias : certificates.keySet()) {
            keystore.setCertificateEntry(alias, certificates.get(alias));
         }

         try (FileOutputStream out = new FileOutputStream(keystoreFile)) {
            keystore.store(out, newPassword.toCharArray());
         }

         LOGGER.log(Level.INFO, "Keystore password rotated successfully");
         return true;
      } catch (Exception var30) {
         LOGGER.log(Level.SEVERE, "Exception occurred while rotating password :: " + var30.getMessage(), (Throwable)var30);
         if (keystoreFile.exists() && oldKeystoreFile.exists()) {
            try {
               LOGGER.log(Level.INFO, "Deleting keystore file :: {0}", keystoreFile.delete());
               FileUtil.moveDirectory(oldKeystoreFile, keystoreFile);
            } catch (IOException var26) {
               LOGGER.log(Level.INFO, "Exception occurred while reverting to old keystore file :: " + var26.getMessage(), (Throwable)var26);
            }
         }

         ioException = false;
      } finally {
         if (oldKeystoreFile.exists()) {
            LOGGER.log(Level.INFO, "Deleting old keystore file :: {0}", oldKeystoreFile.delete());
         }
      }

      return ioException;
   }

   public static void migrateKeyStoreInFIPS() throws Exception {
      String home = UpdateManagerUtil.getHomeDirectory();
      String keyStoreDir = Paths.get(home, "conf").toString();
      String password = UpdateManagerUtil.getInstanceConfig(Paths.get(home, "conf", "um_instance.config").toString()).getKeyStorePassword();
      LOGGER.log(Level.INFO, "Going to migrate the keystore created in non-fips mode to fips mode.");
      rotateKeyStorePassword(keyStoreDir, password, getCertificatesWithAlias(keyStoreDir, password, KeyStore.getDefaultType()));
      LOGGER.log(Level.INFO, "Keystore is migrated to fips mode.");
   }
}
