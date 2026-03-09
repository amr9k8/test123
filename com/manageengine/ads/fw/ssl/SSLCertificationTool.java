package com.manageengine.ads.fw.ssl;

import com.adventnet.iam.security.IAMSecurityException;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.zoho.security.api.wrapper.ZipInputStreamWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.DirectoryStream.Filter;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Security;
import java.security.UnrecoverableKeyException;
import java.security.KeyStore.PasswordProtection;
import java.security.KeyStore.PrivateKeyEntry;
import java.security.KeyStore.ProtectionParameter;
import java.security.cert.CertPathBuilderException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.crypto.BadPaddingException;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.bouncycastle.asn1.pkcs.ContentInfo;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.openssl.EncryptionException;
import org.bouncycastle.openssl.PEMDecryptorProvider;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.openssl.jcajce.JcePEMDecryptorProviderBuilder;
import org.bouncycastle.operator.InputDecryptorProvider;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;
import org.bouncycastle.pkcs.PKCSException;

public class SSLCertificationTool {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void initCertDirectory() throws IOException {
      FileUtils.forceMkdir(new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR));
   }

   public static void HandleZIPUpload(File zipFile, String password) throws Exception {
      File extractDir = new File(
         SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + FilenameUtils.removeExtension(zipFile.getName())
      );
      if (!extractDir.exists()) {
         extractDir.mkdir();
      } else {
         FileUtils.deleteDirectory(extractDir);
      }

      try {
         ZipSanitizerRule zipSanityRule = getZipSanitizerRule();
         ZipInputStreamWrapper zipIn = null;

         try {
            zipIn = new ZipInputStreamWrapper(
               new FileInputStream(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + zipFile.getName()),
               zipSanityRule
            );

            ZSecZipEntry entry;
            while ((entry = zipIn.getNextEntry()) != null) {
               String entryName = entry.getName();
               if (!entry.isDirectory()) {
                  String filePath = SSLConstants.SERVER_HOME
                     + File.separator
                     + SSLConstants.DEFAULT_CERTIFICATE_DIR
                     + File.separator
                     + FilenameUtils.removeExtension(zipFile.getName())
                     + File.separator
                     + entryName.substring(entryName.lastIndexOf("/") + 1);

                  try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(filePath))) {
                     byte[] bytesIn = new byte[1024];

                     int read;
                     while ((read = zipIn.read(bytesIn, 0, bytesIn.length)) != -1) {
                        bos.write(bytesIn, 0, read);
                     }
                  }
               }
            }
         } catch (IAMSecurityException var116) {
            out.log(Level.INFO, "Exception occured while validate the zip file " + var116.getMessage());
            throw new Exception("00006020");
         } finally {
            if (zipIn != null) {
               zipIn.close();
            }
         }

         ArrayList<X509Certificate> certList = new ArrayList<>();
         if (extractDir.listFiles() == null) {
            throw new IOException("00006005");
         }

         Filter<Path> filter = new Filter<Path>() {
            public boolean accept(Path fileEntry) throws IOException {
               String extension = FilenameUtils.getExtension(fileEntry.getFileName().toString()).toLowerCase();
               switch (extension) {
                  case "pem":
                  case "cer":
                  case "crt":
                  case "key":
                  case "pkcs8":
                  case "p7b":
                     return true;
                  default:
                     SSLCertificationTool.out.log(Level.INFO, "Invalid file found in ZIP Extract : " + fileEntry.getFileName());
                     return false;
               }
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public boolean accept(Object var1) throws IOException {
               return this.accept((Path)var1);
            }
         };
         PrivateKey privateKey = null;

         try (DirectoryStream<Path> paths = Files.newDirectoryStream(Paths.get(extractDir.getPath()), filter)) {
            Security.addProvider(CommonUtil.getBouncyCastleProvider(SSLConstants.isFIPSModeEnabled));

            for (Path path : paths) {
               try {
                  String extension = FilenameUtils.getExtension(path.getFileName().toString()).toLowerCase();
                  if (extension.equals("crt") || extension.equals("cer")) {
                     certList.addAll(CertificateUtil.readX509Certificates(path.toFile()));
                  }
               } catch (Exception var118) {
                  out.log(Level.INFO, " Error occurred while parsing zip content : File name : " + path.getFileName() + "\n" + var118);
               }

               if (FileUtil.isBOMEncoded(path)) {
                  out.log(Level.INFO, " File contains BOM Encoding : " + path.getFileName());
                  throw new Exception("00006020");
               }

               try {
                  PEMParser pemParser = new PEMParser(Files.newBufferedReader(path, StandardCharsets.UTF_8));
                  Throwable var13 = null;

                  try {
                     Object certObject;
                     try {
                        while ((certObject = pemParser.readObject()) != null) {
                           if (certObject instanceof PEMKeyPair) {
                              privateKey = new JcaPEMKeyConverter().getKeyPair((PEMKeyPair)certObject).getPrivate();
                           } else if (certObject instanceof PrivateKeyInfo) {
                              privateKey = new JcaPEMKeyConverter().getPrivateKey((PrivateKeyInfo)certObject);
                           } else if (certObject instanceof ContentInfo) {
                              certList.addAll(CertificateUtil.readX509Certificates(path.toFile()));
                           } else if (certObject instanceof PKCS8EncryptedPrivateKeyInfo) {
                              if (password.length() <= SSLConstants.REQUIRED_PASSWORD_LENGTH) {
                                 throw new IllegalArgumentException();
                              }

                              InputDecryptorProvider pkcs8Decrypt = new JceOpenSSLPKCS8DecryptorProviderBuilder().build(password.toCharArray());
                              privateKey = new JcaPEMKeyConverter()
                                 .getPrivateKey(((PKCS8EncryptedPrivateKeyInfo)certObject).decryptPrivateKeyInfo(pkcs8Decrypt));
                           } else if (certObject instanceof PEMEncryptedKeyPair) {
                              if (password.length() <= SSLConstants.REQUIRED_PASSWORD_LENGTH) {
                                 throw new IllegalArgumentException();
                              }

                              PEMDecryptorProvider pemDecrypt = new JcePEMDecryptorProviderBuilder().build(password.toCharArray());
                              privateKey = new JcaPEMKeyConverter().getKeyPair(((PEMEncryptedKeyPair)certObject).decryptKeyPair(pemDecrypt)).getPrivate();
                           }
                        }
                     } catch (Throwable var119) {
                        var13 = var119;
                        throw var119;
                     }
                  } finally {
                     if (pemParser != null) {
                        if (var13 != null) {
                           try {
                              pemParser.close();
                           } catch (Throwable var113) {
                              var13.addSuppressed(var113);
                           }
                        } else {
                           pemParser.close();
                        }
                     }
                  }
               } catch (IllegalArgumentException var121) {
                  if (SSLConstants.isFIPSModeEnabled) {
                     throw new Exception("00006021");
                  }

                  throw new Exception("00006015");
               } catch (PKCSException | EncryptionException var122) {
                  throw new Exception("00006003");
               } catch (Exception var123) {
                  out.log(Level.INFO, " Error occurred while parsing zip content : File name : " + path.getFileName() + "\n" + var123);
               }
            }

            paths.close();
         }

         if (certList.size() == 0) {
            throw new Exception("00006020");
         }

         X509Certificate primaryCertificate = null;

         for (X509Certificate cert : certList) {
            if (cert.getBasicConstraints() == -1) {
               primaryCertificate = cert;
               break;
            }
         }

         if (primaryCertificate == null) {
            throw new Exception("00006016");
         }

         applyCertificate(primaryCertificate, certList, privateKey, true, null);
      } finally {
         if (extractDir.exists()) {
            FileUtils.deleteDirectory(extractDir);
         }

         if (zipFile.exists()) {
            FileUtils.deleteQuietly(zipFile);
         }
      }
   }

   static void handleRawCertData(String stringContent, String password) throws Exception {
      BufferedWriter bufferedWriter = null;
      File pemFile = null;
      if (stringContent.isEmpty()) {
         throw new Exception("00006017");
      } else {
         try {
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd_MM_yy_HH_mm");
            pemFile = new File(
               SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + dateFormat.format(new Date()) + ".pem"
            );
            pemFile.createNewFile();
            bufferedWriter = new BufferedWriter(new FileWriter(pemFile));
            bufferedWriter.write(stringContent);
            bufferedWriter.close();
            handlePemCertificate(pemFile, password);
         } catch (IOException var12) {
            out.log(Level.INFO, " ", (Throwable)var12);
            throw new Exception("00006030");
         } finally {
            if (bufferedWriter != null) {
               try {
                  bufferedWriter.close();
               } catch (Exception var11) {
                  out.log(Level.INFO, " ", (Throwable)var11);
               }
            }

            if (pemFile != null && pemFile.exists()) {
               FileUtils.deleteQuietly(pemFile);
            }
         }
      }
   }

   public static void handleCertFile(File cert, File[] caFiles, String certType, String password) throws Exception {
      switch (certType) {
         case "pem":
            handlePemCertificate(cert, password);
            break;
         case "cer":
         case "crt":
         case "p7b":
         case "der":
            ArrayList<X509Certificate> certList = CertificateUtil.readX509Certificates(cert);
            certList.addAll(getCAFiles(caFiles));
            handleCERCertificate(certList);
            break;
         case "pfx":
         case "p12":
            handleKeystoreFile(cert, password, SSLConstants.DEFAULT_KEYSTORE_TYPE);
            break;
         case "jks":
         case "keystore":
            handleKeystoreFile(cert, password, null);
            break;
         default:
            throw new Exception("00006018");
      }
   }

   private static ArrayList<X509Certificate> getCAFiles(File[] certFiles) throws Exception {
      if (certFiles.length == 0) {
         return new ArrayList<>();
      } else {
         ArrayList<X509Certificate> caCerts = new ArrayList<>(certFiles.length);

         for (File file : certFiles) {
            caCerts.addAll(CertificateUtil.readX509Certificates(file));
         }

         return caCerts;
      }
   }

   private static void handleKeystoreFile(File cert, String password, String keystoreType) throws Exception {
      try {
         SSLKeystore pfx = new SSLKeystore(SSLConstants.DEFAULT_CERTIFICATE_DIR, cert.getName(), password, keystoreType);
         KeyStore keystore = pfx.getKeystore();
         String alias = "tomcat";
         Enumeration<String> aliases = keystore.aliases();
         if (aliases.hasMoreElements()) {
            alias = aliases.nextElement();
         }

         X509Certificate primaryCertificate = null;
         Certificate[] chain = keystore.getCertificateChain(alias);
         ArrayList<X509Certificate> certList = new ArrayList<>();

         for (Certificate cer : chain) {
            X509Certificate x509Cert = (X509Certificate)cer;
            if (x509Cert.getBasicConstraints() == -1) {
               primaryCertificate = x509Cert;
            } else {
               certList.add(x509Cert);
            }
         }

         ProtectionParameter protectionParam = new PasswordProtection(password.toCharArray());
         PrivateKeyEntry pkEntry = (PrivateKeyEntry)keystore.getEntry(alias, protectionParam);
         applyCertificate(primaryCertificate, certList, pkEntry.getPrivateKey(), false, password);
      } catch (IOException var15) {
         out.log(Level.INFO, " ", (Throwable)var15);
         Throwable t = var15.getCause();
         if (!(t instanceof UnrecoverableKeyException)
            && !(t instanceof BadPaddingException)
            && !var15.getMessage().equalsIgnoreCase("BCFKS KeyStore corrupted: MAC calculation failed")) {
            throw new Exception("00006030");
         } else if (password.length() == 0) {
            throw new Exception("00006015");
         } else {
            throw new Exception("00006003");
         }
      } catch (CertificateException var16) {
         out.log(Level.INFO, " ", (Throwable)var16);
         throw new Exception("00006006");
      } catch (Exception var17) {
         out.log(Level.INFO, " ", (Throwable)var17);
         throw var17;
      }
   }

   private static void handlePemCertificate(File certFile, String password) throws Exception {
      Security.addProvider(CommonUtil.getBouncyCastleProvider(SSLConstants.isFIPSModeEnabled));
      PrivateKey privateKey = null;
      ArrayList<X509Certificate> certList = new ArrayList<>();
      if (FileUtil.isBOMEncoded(certFile.toPath())) {
         out.log(Level.INFO, " File contains BOM Encoding : " + certFile.toPath().getFileName());
         throw new Exception("00006006");
      } else {
         PEMParser pemParser = new PEMParser(new FileReader(certFile));
         Throwable var6 = null;

         try {
            Object certObject;
            try {
               while ((certObject = pemParser.readObject()) != null) {
                  if (certObject instanceof X509CertificateHolder) {
                     certList.add(new JcaX509CertificateConverter().getCertificate((X509CertificateHolder)certObject));
                  } else if (certObject instanceof PEMEncryptedKeyPair) {
                     if (password.length() < 1) {
                        pemParser.close();
                        throw new Exception("00006015");
                     }

                     try {
                        privateKey = new JcaPEMKeyConverter()
                           .getKeyPair(((PEMEncryptedKeyPair)certObject).decryptKeyPair(new JcePEMDecryptorProviderBuilder().build(password.toCharArray())))
                           .getPrivate();
                     } catch (EncryptionException var21) {
                        pemParser.close();
                        throw new Exception("00006003");
                     }
                  } else if (certObject instanceof ContentInfo) {
                     certList.addAll(CertificateUtil.readX509Certificates(certFile));
                  } else if (certObject instanceof PrivateKeyInfo) {
                     privateKey = new JcaPEMKeyConverter().getPrivateKey((PrivateKeyInfo)certObject);
                  } else if (certObject instanceof PKCS8EncryptedPrivateKeyInfo) {
                     if (password.length() <= 0) {
                        pemParser.close();
                        throw new Exception("00006015");
                     }

                     InputDecryptorProvider pkcs8Decrypt = new JceOpenSSLPKCS8DecryptorProviderBuilder().build(password.toCharArray());

                     try {
                        privateKey = new JcaPEMKeyConverter().getPrivateKey(((PKCS8EncryptedPrivateKeyInfo)certObject).decryptPrivateKeyInfo(pkcs8Decrypt));
                     } catch (PKCSException var20) {
                        pemParser.close();
                        throw new Exception("00006003");
                     }
                  } else {
                     try {
                        privateKey = new JcaPEMKeyConverter().getKeyPair((PEMKeyPair)certObject).getPrivate();
                     } catch (ClassCastException var19) {
                        pemParser.close();
                        throw new Exception("00006018");
                     }
                  }
               }
            } catch (Throwable var22) {
               var6 = var22;
               throw var22;
            }
         } finally {
            if (pemParser != null) {
               if (var6 != null) {
                  try {
                     pemParser.close();
                  } catch (Throwable var18) {
                     var6.addSuppressed(var18);
                  }
               } else {
                  pemParser.close();
               }
            }
         }

         X509Certificate primaryCertificate = null;
         if (certList.size() < 1) {
            throw new Exception("00006006");
         } else {
            for (X509Certificate cert : certList) {
               if (cert.getBasicConstraints() == -1) {
                  primaryCertificate = cert;
                  break;
               }
            }

            if (primaryCertificate != null) {
               applyCertificate(primaryCertificate, certList, privateKey, true, null);
            } else {
               throw new Exception("00006016");
            }
         }
      }
   }

   private static void handleCERCertificate(ArrayList<X509Certificate> x509Certificates) throws Exception {
      X509Certificate primaryCertificate = null;

      for (X509Certificate cert : x509Certificates) {
         String cn = CertificateUtil.getCNFromCertificate(cert);
         if (SSLKeystore.isDBEntryExists(cn)) {
            primaryCertificate = cert;
            break;
         }
      }

      if (primaryCertificate != null) {
         applyCertificate(primaryCertificate, x509Certificates, null, true, null);
      } else {
         throw new Exception("00006007");
      }
   }

   private static void applyCertificate(
      X509Certificate primaryCertificate, ArrayList<X509Certificate> additionalCerts, PrivateKey privateKey, boolean needsPathValidation, String password
   ) throws Exception {
      try {
         primaryCertificate.checkValidity();

         try {
            Calendar c = Calendar.getInstance();
            c.setTime(new Date());
            c.add(5, 15);
            primaryCertificate.checkValidity(c.getTime());
         } catch (CertificateExpiredException var6) {
            throw new CertificateException("00006013");
         }

         additionalCerts.remove(primaryCertificate);
         if (needsPathValidation) {
            CertificateUtil.validatePath(primaryCertificate, additionalCerts);
         } else {
            additionalCerts.add(0, primaryCertificate);
         }

         new SSLKeystore().applyCertificate(primaryCertificate, additionalCerts, privateKey, password);
      } catch (IllegalStateException var7) {
         throw new Exception("00006030");
      } catch (CertificateException var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
         if (var8 instanceof CertificateNotYetValidException) {
            throw new Exception("00006012");
         } else if (var8 instanceof CertificateExpiredException) {
            throw new Exception("00006011");
         } else if (var8 instanceof CertificateParsingException) {
            throw new IOException("00006006");
         } else if ("00006013".equals(var8.getMessage())) {
            throw new Exception("00006013");
         } else {
            throw var8;
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
         if (var9 instanceof KeyStoreException) {
            throw new Exception("00006010");
         } else if (var9 instanceof CertPathBuilderException) {
            throw new Exception("00006009");
         } else if (var9 instanceof NoSuchAlgorithmException) {
            throw new Exception("00006008");
         } else if (var9 instanceof IOException) {
            if (var9.getCause() instanceof UnrecoverableKeyException) {
               throw new Exception("00006003");
            } else {
               throw new Exception("00006030");
            }
         } else if (var9 instanceof NullPointerException) {
            throw new Exception("00006007");
         } else if (var9 != null && "00006007".equals(var9.getMessage())) {
            throw new Exception("00006007");
         } else if (var9 != null && "00006006".equals(var9.getMessage())) {
            throw new Exception("00006006");
         } else {
            throw new Exception("00006030");
         }
      }
   }

   private static ZipSanitizerRule getZipSanitizerRule() {
      String name = "SSLCertificateRule";
      String action = "error";
      long max_extraction_size = 20000L;
      int max_level = 2;
      int max_files_count = 50;
      String[] extensions = new String[]{"cer", "key", "der", "crt", "pfx", "p12", "pem", "p7b", "jks", "keystore"};
      List<String> allowedExtensions = Arrays.asList(extensions);
      Pattern allowedContentTypes = Pattern.compile(
         "application/octet-stream|application/x-pkcs12|application/x-pkcs7-certificates|application/pkcs7-signature|application/x-java-keystore|application/x-x509-ca-cert|text/plain|application/x-x509-cert; format=pem|application/x-x509-cert; format=der|application/x-x509-key; format=.*"
      );
      return new ZipSanitizerRule(name, action, max_extraction_size, max_level, max_files_count, allowedExtensions, null, allowedContentTypes, null);
   }
}
