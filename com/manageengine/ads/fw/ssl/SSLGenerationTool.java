package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.x500.X500Principal;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.Extensions;
import org.bouncycastle.asn1.x509.ExtensionsGenerator;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.asn1.x509.GeneralNames;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.PKCS10CertificationRequest;
import org.bouncycastle.pkcs.PKCS10CertificationRequestBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.bouncycastle.util.io.pem.PemObject;
import org.json.JSONObject;
import sun.security.x509.X500Name;

public class SSLGenerationTool {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public SSLGenerationTool() throws IOException {
      SSLCertificationTool.initCertDirectory();
   }

   public void createCSR(JSONObject sslSettings) throws Exception {
      String cn = sslSettings.optString("COMMON_NAME", null);
      String filePath = SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + cn.replace("*", "_") + ".csr";
      KeyPair keyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", null), sslSettings.optInt("KEY_LENGTH", 2048));
      X500Name x500Name = new X500Name(
         sslSettings.optString("COMMON_NAME", null),
         sslSettings.optString("OU", null),
         sslSettings.optString("ORGANIZATION", null),
         sslSettings.optString("LOCALITY", null),
         sslSettings.optString("STATE", null),
         sslSettings.optString("COUNTRY_CODE", null)
      );
      X500Principal x500Principal = new X500Principal(x500Name.getName());
      PKCS10CertificationRequestBuilder p10Builder = new JcaPKCS10CertificationRequestBuilder(x500Principal, keyPair.getPublic());
      p10Builder.addAttribute(PKCSObjectIdentifiers.pkcs_9_at_extensionRequest, new Extensions(this.getSANExtensions(sslSettings.optString("SAN_NAMES", null))));
      JcaContentSignerBuilder csBuilder = new JcaContentSignerBuilder("SHA256withRSA");
      PKCS10CertificationRequest csr = p10Builder.build(csBuilder.build(keyPair.getPrivate()));
      if (SecurityFileUtil.isFilePathMatched(filePath, SSLConstants.SERVER_HOME)) {
         JcaPEMWriter pemWriter = new JcaPEMWriter(new FileWriter(filePath));
         Throwable cert = null;

         try {
            PemObject pemObject = new PemObject("CERTIFICATE REQUEST", csr.getEncoded());
            pemWriter.writeObject(pemObject);
         } catch (Throwable var20) {
            cert = var20;
            throw var20;
         } finally {
            if (pemWriter != null) {
               if (cert != null) {
                  try {
                     pemWriter.close();
                  } catch (Throwable var19) {
                     cert.addSuppressed(var19);
                  }
               } else {
                  pemWriter.close();
               }
            }
         }

         Extension basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(true).toASN1Primitive().getEncoded("DER"));
         X509Certificate certx = new CertificateUtil()
            .signCert(keyPair, x500Principal, x500Principal, sslSettings.getInt("VALIDITY"), new Extension[]{basicConstraints});
         new SSLKeystore()
            .addEntry(sslSettings.optString("COMMON_NAME", null), keyPair.getPrivate(), new X509Certificate[]{certx}, sslSettings.optString("PASSWORD", null));
         SSLKeystore.setKeystoreMapping(sslSettings.optString("COMMON_NAME", null), sslSettings.optString("PASSWORD", null));
      } else {
         logger.log(Level.INFO, "Invalid Directory Received in Scanning");
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public void generateSelfSignedCertificate(String hostName, String password) throws Exception {
      this.generateSelfSignedCertificate(hostName, password, false);
   }

   public void generateSelfSignedCertificate(String hostName, String password, Boolean createWithCA) throws Exception {
      JSONObject sslSettings = new JSONObject();
      sslSettings.put("COMMON_NAME", hostName);
      sslSettings.put("SAN_NAMES", hostName);
      sslSettings.put("PASSWORD", password);
      sslSettings.put("VALIDITY", "365");
      sslSettings.put("KEY_LENGTH", "2048");
      if (createWithCA) {
         X500Name x500NameCA = new X500Name(CommonUtil.getProductName(), "ManageEngineCA", "ManageEngine Zoho Corporation", "Pleasanton", "CA", "US");
         X500Principal CAPrincipal = new X500Principal(x500NameCA.getName());
         this.applySelfSignedCertificateWithCA(sslSettings, CAPrincipal);
      } else {
         this.applySelfSignedCertificate(sslSettings);
      }

      File generatedFile = new File(
         SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + SSLAPI.generatedP12File.get()
      );
      File defaultP12File = new File(SSLConstants.SERVER_HOME + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_STORE_FILE);
      if (defaultP12File.exists() && defaultP12File.isFile()) {
         defaultP12File.renameTo(
            new File(
               SSLConstants.SERVER_HOME
                  + File.separator
                  + "conf"
                  + File.separator
                  + "server_cert_backup_"
                  + System.currentTimeMillis()
                  + SSLConstants.DEFAULT_STORE_FILE_EXT
            )
         );
      }

      Files.copy(generatedFile.toPath(), defaultP12File.toPath());
      new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + SSLAPI.generatedP12File.get()).delete();
   }

   public void applySelfSignedCertificate(JSONObject sslSettings) throws Exception {
      String password = sslSettings.optString("PASSWORD", null);
      KeyPair keyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", "RSA"), sslSettings.optInt("KEY_LENGTH", 2048));
      X500Name x500Name = new X500Name(
         sslSettings.optString("COMMON_NAME", null),
         sslSettings.optString("OU", ""),
         sslSettings.optString("ORGANIZATION", ""),
         sslSettings.optString("LOCALITY", ""),
         sslSettings.optString("STATE", ""),
         sslSettings.optString("COUNTRY_CODE", "")
      );
      X500Principal x500Principal = new X500Principal(x500Name.getName());
      Extension basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(true).toASN1Primitive().getEncoded("DER"));
      Extension sanName = this.getSANExtensions(sslSettings.optString("SAN_NAMES", null));
      X509Certificate cert = new CertificateUtil()
         .signCert(keyPair, x500Principal, x500Principal, sslSettings.optInt("VALIDITY", 90), new Extension[]{basicConstraints, sanName});
      ArrayList<X509Certificate> certList = new ArrayList<>(1);
      certList.add(cert);
      new SSLKeystore().applyCertificate(cert, certList, keyPair.getPrivate(), password);
   }

   public void applySelfSignedCertificateWithCA(JSONObject sslSettings, X500Principal x500CAPrincipal) throws Exception {
      String keyStorePassword = sslSettings.optString("PASSWORD", null);
      KeyPair caKeyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", "RSA"), sslSettings.optInt("KEY_LENGTH", 2048));
      Extension basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(true).toASN1Primitive().getEncoded("DER"));
      Extension sanName = this.getSANExtensions(x500CAPrincipal.getName());
      X509Certificate caCert = new CertificateUtil()
         .signCert(caKeyPair, x500CAPrincipal, x500CAPrincipal, sslSettings.optInt("VALIDITY", 365), new Extension[]{basicConstraints, sanName});
      KeyPair sslCertKeyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", "RSA"), sslSettings.optInt("KEY_LENGTH", 2048));
      X500Name x500NameSSL = new X500Name(
         sslSettings.optString("COMMON_NAME", null),
         sslSettings.optString("OU", ""),
         sslSettings.optString("ORGANIZATION", ""),
         sslSettings.optString("LOCALITY", ""),
         sslSettings.optString("STATE", ""),
         sslSettings.optString("COUNTRY_CODE", "")
      );
      X500Principal SSLPrincipal = new X500Principal(x500NameSSL.getName());
      basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(false).toASN1Primitive().getEncoded("DER"));
      sanName = this.getSANExtensions(sslSettings.optString("SAN_NAMES", null));
      KeyPair sslSigningKeyPair = new KeyPair(sslCertKeyPair.getPublic(), caKeyPair.getPrivate());
      X509Certificate sslCert = new CertificateUtil()
         .signCert(sslSigningKeyPair, x500CAPrincipal, SSLPrincipal, sslSettings.optInt("VALIDITY", 365), new Extension[]{basicConstraints, sanName});
      ArrayList<X509Certificate> certList = new ArrayList<>(2);
      certList.add(sslCert);
      certList.add(caCert);
      new SSLKeystore().applyCertificate(sslCert, certList, sslCertKeyPair.getPrivate(), keyStorePassword);
      File generatedFile = new File(
         SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + SSLAPI.generatedP12File.get()
      );
      File defaultP12File = new File(SSLConstants.SERVER_HOME + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_STORE_FILE);
      if (defaultP12File.exists() && defaultP12File.isFile()) {
         defaultP12File.renameTo(
            new File(
               SSLConstants.SERVER_HOME
                  + File.separator
                  + "conf"
                  + File.separator
                  + "server_cert_backup_"
                  + System.currentTimeMillis()
                  + SSLConstants.DEFAULT_STORE_FILE_EXT
            )
         );
      }

      Files.copy(generatedFile.toPath(), defaultP12File.toPath());
   }

   public void generateSelfSignedCertChainMDM(JSONObject sslSettings, X500Principal x500CAPrincipal, String keyStoreFileName) throws Exception {
      String keyStorePassword = sslSettings.optString("PASSWORD", null);
      KeyPair caKeyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", "RSA"), sslSettings.optInt("KEY_LENGTH", 2048));
      Extension basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(true).toASN1Primitive().getEncoded("DER"));
      Extension sanName = this.getSANExtensions("ManageEngineCA");
      X509Certificate caCert = new CertificateUtil()
         .signCert(caKeyPair, x500CAPrincipal, x500CAPrincipal, sslSettings.optInt("VALIDITY", 365), new Extension[]{basicConstraints, sanName});
      KeyPair sslCertKeyPair = this.generateKeyPair(sslSettings.optString("SIGN_ALG", "RSA"), sslSettings.optInt("KEY_LENGTH", 2048));
      X500Name x500NameSSL = new X500Name(
         sslSettings.optString("COMMON_NAME", null),
         sslSettings.optString("OU", ""),
         sslSettings.optString("ORGANIZATION", ""),
         sslSettings.optString("LOCALITY", ""),
         sslSettings.optString("STATE", ""),
         sslSettings.optString("COUNTRY_CODE", "")
      );
      X500Principal SSLPrincipal = new X500Principal(x500NameSSL.getName());
      basicConstraints = new Extension(Extension.basicConstraints, true, new BasicConstraints(false).toASN1Primitive().getEncoded("DER"));
      sanName = this.getSANExtensions(sslSettings.optString("SAN_NAMES", null));
      KeyPair sslSigningKeyPair = new KeyPair(sslCertKeyPair.getPublic(), caKeyPair.getPrivate());
      X509Certificate sslCert = new CertificateUtil()
         .signCert(sslSigningKeyPair, x500CAPrincipal, SSLPrincipal, sslSettings.optInt("VALIDITY", 365), new Extension[]{basicConstraints, sanName});
      ArrayList<X509Certificate> certList = new ArrayList<>(2);
      certList.add(sslCert);
      certList.add(caCert);
      new SSLKeystore()
         .applyCertificate(sslCert, certList, sslCertKeyPair.getPrivate(), keyStorePassword, keyStoreFileName, SSLConstants.DEFAULT_CERTIFICATE_DIR);
   }

   public KeyPair generateKeyPair(String alg, int keySize) throws NoSuchAlgorithmException {
      if (alg.equals("RSA") && keySize <= 1024) {
         throw new IllegalArgumentException();
      } else {
         KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance(alg);
         keyPairGenerator.initialize(keySize, new SecureRandom());
         return keyPairGenerator.generateKeyPair();
      }
   }

   public Extension getSANExtensions(String sanNames) throws IOException {
      String[] sanName = sanNames.split(",");
      GeneralName[] subjectAltNames = new GeneralName[sanName.length];

      for (int i = sanName.length - 1; i >= 0; i--) {
         subjectAltNames[i] = new GeneralName(2, sanName[i]);
      }

      ExtensionsGenerator extGen = new ExtensionsGenerator();
      extGen.addExtension(Extension.subjectAlternativeName, false, new GeneralNames(subjectAltNames));
      return extGen.generate().getExtension(Extension.subjectAlternativeName);
   }
}
