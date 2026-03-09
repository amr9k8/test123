package com.manageengine.ads.fw.iamapps.handler.sso.idpauth;

import com.manageengine.ads.fw.iamapps.handler.sso.SSOSAMLConstants;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.FileUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import javax.xml.bind.DatatypeConverter;
import org.apache.commons.codec.binary.Base64;
import org.bouncycastle.asn1.x509.X509Name;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMWriter;
import org.bouncycastle.x509.X509V3CertificateGenerator;
import org.jgroups.Address;
import org.json.JSONObject;
import org.opensaml.Configuration;
import org.opensaml.common.SignableSAMLObject;
import org.opensaml.xml.security.BasicSecurityConfiguration;
import org.opensaml.xml.security.SecurityHelper;
import org.opensaml.xml.security.x509.BasicX509Credential;
import org.opensaml.xml.signature.Signature;
import org.opensaml.xml.signature.Signer;
import sun.misc.BASE64Decoder;

public class SAMLIDPUtil {
   private static final Logger LOGGER = Logger.getLogger(SAMLIDPUtil.class.getName());

   public static X509Certificate getX509Certificate(String shaMethod) throws Exception {
      String productHome = System.getProperty("server.home");
      String filePath = productHome + File.separator + SSOSAMLConstants.X509_CERT_PATH;
      if (shaMethod.equals("SHA256")) {
         filePath = productHome + File.separator + SSOSAMLConstants.SAML_PUBLIC_CERT256;
      }

      byte[] bytes = getBytesFromFile(filePath);
      return getX509Certificate(bytes);
   }

   public static PrivateKey getPrivateKeyFromFile(String shaMethod) throws Exception {
      String productHome = System.getProperty("server.home");
      String filePath = productHome + File.separator + SSOSAMLConstants.PRIVATE_KEY_PATH;
      if (shaMethod.equals("SHA256")) {
         filePath = productHome + File.separator + SSOSAMLConstants.SAML_PRIVATE_KEY256;
      }

      byte[] bytes = getBytesFromFile(filePath);
      return getPrivateKey(bytes);
   }

   public static PublicKey getPublicKey(String shaMethod) throws Exception {
      String productHome = System.getProperty("server.home");
      String filePath = productHome + File.separator + SSOSAMLConstants.PUBLIC_KEY_PATH;
      if (shaMethod.equals("SHA256")) {
         filePath = productHome + File.separator + SSOSAMLConstants.SAML_PUBLIC_KEY256;
      }

      byte[] bytes = getBytesFromFile(filePath);
      return getPublicKey(bytes);
   }

   public static byte[] getBytesFromFile(String filePath) {
      byte[] bytes = null;
      FileInputStream fis = null;

      try {
         fis = new FileInputStream(filePath);
         bytes = new byte[fis.available()];
         fis.read(bytes);
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, null, var12);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (IOException var11) {
            LOGGER.log(Level.WARNING, null, var11);
         }
      }

      return bytes;
   }

   public static byte[] getBytesFromFile(File file) {
      byte[] bytes = null;
      FileInputStream fis = null;

      try {
         fis = new FileInputStream(file);
         bytes = new byte[fis.available()];
         fis.read(bytes);
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, null, var12);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (IOException var11) {
            LOGGER.log(Level.WARNING, null, var11);
         }
      }

      return bytes;
   }

   public static X509Certificate getX509Certificate(byte[] x509CertBytes) throws Exception {
      CertificateFactory cf = CertificateFactory.getInstance("X.509");
      Certificate cert = cf.generateCertificate(new ByteArrayInputStream(x509CertBytes));
      return (X509Certificate)cert;
   }

   public static PrivateKey getPrivateKey(byte[] privKeyBytes) throws Exception {
      Security.addProvider(new BouncyCastleProvider());
      PKCS8EncodedKeySpec privKeySpec = new PKCS8EncodedKeySpec(privKeyBytes);
      KeyFactory keyFactory = KeyFactory.getInstance("RSA");
      return keyFactory.generatePrivate(privKeySpec);
   }

   public static PublicKey getPublicKey(byte[] pubKeyBytes) throws Exception {
      Security.addProvider(new BouncyCastleProvider());
      X509EncodedKeySpec pubKeySpec = new X509EncodedKeySpec(pubKeyBytes);
      KeyFactory keyFactory = KeyFactory.getInstance("RSA");
      return keyFactory.generatePublic(pubKeySpec);
   }

   public static String getSelfSignedKeyFromFile(String keyPath) {
      FileInputStream fis = null;
      DataInputStream dis = null;
      String keyStr = null;

      try {
         String productHome = System.getProperty("server.home");
         File keyFile = new File(productHome + File.separator + keyPath);
         fis = new FileInputStream(keyFile);
         dis = new DataInputStream(fis);
         byte[] keyBytes = new byte[(int)keyFile.length()];
         dis.readFully(keyBytes);
         keyStr = new String(keyBytes);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception :: " + var15.getMessage());
      } finally {
         try {
            fis.close();
            dis.close();
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, var14.getMessage() + " occured at getSelfSignedKeyFromFile");
         }
      }

      return keyStr;
   }

   public static void setSignature(SignableSAMLObject signableSAMLObject, PrivateKey privateKey, X509Certificate x509Certificate) {
      setSignature(
         signableSAMLObject, privateKey, x509Certificate, "http://www.w3.org/2001/10/xml-exc-c14n#WithComments", "http://www.w3.org/2001/04/xmlenc#sha256"
      );
   }

   public static void setSignature(
      SignableSAMLObject signableSAMLObject, PrivateKey privateKey, X509Certificate x509Certificate, String cnMethod, String signRefDigestMethod
   ) {
      try {
         BasicX509Credential credential = new BasicX509Credential();
         credential.setEntityCertificate(x509Certificate);
         credential.setPrivateKey(privateKey);
         Signature signature = (Signature)Configuration.getBuilderFactory()
            .getBuilder(Signature.DEFAULT_ELEMENT_NAME)
            .buildObject(Signature.DEFAULT_ELEMENT_NAME);
         signature.setSigningCredential(credential);
         BasicSecurityConfiguration secConfig = (BasicSecurityConfiguration)Configuration.getGlobalSecurityConfiguration();
         secConfig.setSignatureCanonicalizationAlgorithm(cnMethod);
         secConfig.setSignatureReferenceDigestMethod(signRefDigestMethod);
         SecurityHelper.prepareSignatureParams(signature, credential, secConfig, null);
         signableSAMLObject.setSignature(signature);
         Configuration.getMarshallerFactory().getMarshaller(signableSAMLObject).marshall(signableSAMLObject);
         Signer.signObject(signature);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while generating the XML signature :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static String generateSAMLCertificates() {
      String result = "success";

      try {
         LOGGER.log(Level.INFO, "Checking for SAML SSO Certificates, if not it will be generated...");
         boolean isLBConfigured = FeatureUtil.isFeatureConfigured("LOAD_BALANCING");
         if (isLBConfigured && !ClusterUtil.isPrimaryNodeActive()) {
            result = "cluster_admin_check_fail";
         } else {
            File samlPrivateKey = new File(System.getProperty("server.home") + File.separator + SSOSAMLConstants.SAML_PRIVATE_KEY);
            if (!samlPrivateKey.exists()) {
               JSONObject certProps = new JSONObject();
               certProps.put("LENGTH", "1024");
               certProps.put("SIGN_ALG", "SHA1withRSA");
               certProps.put("PRIVATE_KEY_PATH", SSOSAMLConstants.SAML_PRIVATE_KEY);
               certProps.put("PUBLIC_KEY_PATH", SSOSAMLConstants.SAML_PUBLIC_KEY);
               certProps.put("PUBLIC_PEM_PATH", SSOSAMLConstants.SAML_PUBLIC_CERT);
               x509CertGenerator(certProps);
               LOGGER.log(Level.INFO, "SAMLPrivate key, Public key and Public certificates have been generated successfully for SHA1withRSA");
            } else {
               LOGGER.log(Level.INFO, "SAML Certificates are already generated for SSO with SHA1withRSA");
            }

            samlPrivateKey = new File(System.getProperty("server.home") + File.separator + SSOSAMLConstants.SAML_PRIVATE_KEY256);
            if (!samlPrivateKey.exists()) {
               JSONObject certProps = new JSONObject();
               certProps.put("LENGTH", "2048");
               certProps.put("SIGN_ALG", "SHA256withRSA");
               certProps.put("PRIVATE_KEY_PATH", SSOSAMLConstants.SAML_PRIVATE_KEY256);
               certProps.put("PUBLIC_KEY_PATH", SSOSAMLConstants.SAML_PUBLIC_KEY256);
               certProps.put("PUBLIC_PEM_PATH", SSOSAMLConstants.SAML_PUBLIC_CERT256);
               x509CertGenerator(certProps);
               LOGGER.log(Level.INFO, "SAMLPrivate key, Public key and Public certificates have been generated successfully for SHA256withRSA");
            } else {
               LOGGER.log(Level.INFO, "SAML Certificates are already generated for SSO with SHA256withRSA");
            }

            if (isLBConfigured && ClusterUtil.isClusteringEnabledAndActive()) {
               updateSAMLCertificatesInCluster(null);
            }
         }
      } catch (Exception var4) {
         result = "failure";
         LOGGER.log(Level.SEVERE, var4.getMessage() + " occurred at generateSAMLCertificates");
      }

      return result;
   }

   public static void updateSAMLCertificatesInCluster(List<Address> addresses) {
      FileInputStream fis = null;
      File file = null;
      byte[] bytes = null;

      try {
         HashMap<String, byte[]> files = new HashMap<>();
         String[] certFiles = new String[]{
            SSOSAMLConstants.SAML_PUBLIC_KEY,
            SSOSAMLConstants.SAML_PRIVATE_KEY,
            SSOSAMLConstants.SAML_PUBLIC_CERT,
            SSOSAMLConstants.SAML_PUBLIC_KEY256,
            SSOSAMLConstants.SAML_PRIVATE_KEY256,
            SSOSAMLConstants.SAML_PUBLIC_CERT256
         };

         for (int i = 0; i < certFiles.length; i++) {
            file = new File(System.getProperty("server.dir") + File.separator + certFiles[i]);
            fis = new FileInputStream(file);
            bytes = new byte[fis.available()];
            fis.read(bytes);
            files.put(File.separator + certFiles[i], bytes);
            fis.close();
         }

         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "UPDATE_SAML_CERTS");
         data.put("FILES", files);
         ClusterManager.getInstance().sendMessage(data, addresses, -1L);
      } catch (Exception var10) {
         Logger.getLogger("ADSLogger").log(Level.SEVERE, "", (Throwable)var10);
      } finally {
         CommonUtil.closeSilently(fis);
      }
   }

   public static void x509CertGenerator(JSONObject certProps) throws Exception {
      String productHome = System.getProperty("server.home");
      FileOutputStream keyfos = null;

      try {
         Security.addProvider(new BouncyCastleProvider());
         KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
         keyGen.initialize(Integer.parseInt(certProps.getString("LENGTH")));
         KeyPair key = keyGen.generateKeyPair();
         RSAPrivateKey privateKey = (RSAPrivateKey)key.getPrivate();
         RSAPublicKey publickKey = (RSAPublicKey)key.getPublic();
         byte[] privKey = privateKey.getEncoded();
         keyfos = new FileOutputStream(productHome + File.separator + certProps.getString("PRIVATE_KEY_PATH"));
         keyfos.write(privKey);
         keyfos.close();
         byte[] pubKey = publickKey.getEncoded();
         keyfos = new FileOutputStream(productHome + File.separator + certProps.getString("PUBLIC_KEY_PATH"));
         keyfos.write(pubKey);
         keyfos.close();
         X509V3CertificateGenerator x509Cert = getX509Cert(publickKey, certProps.getString("SIGN_ALG"));
         X509Certificate[] cert = new X509Certificate[]{x509Cert.generate(privateKey, "BC")};
         if (certProps.has("PUBLIC_PEM_PATH")) {
            String rsaCert = productHome + File.separator + certProps.getString("PUBLIC_PEM_PATH");
            PEMWriter pemWriter = new PEMWriter(new FileWriter(rsaCert));
            pemWriter.writeObject(cert[0]);
            pemWriter.close();
         }

         if (certProps.has("PRIVATE_PEM_PATH")) {
            String certPrivateKey = productHome + File.separator + certProps.getString("PRIVATE_PEM_PATH");
            PEMWriter pemWriterPrivKey = new PEMWriter(new FileWriter(certPrivateKey));
            pemWriterPrivKey.writeObject(key.getPrivate());
            pemWriterPrivKey.close();
         }
      } finally {
         try {
            keyfos.close();
         } catch (Exception var18) {
            LOGGER.log(Level.SEVERE, var18.getMessage() + " occured at generateSAMLCertificates");
         }
      }
   }

   public static X509V3CertificateGenerator getX509Cert(RSAPublicKey publickKey, String rsaShaAlgorithm) {
      X509V3CertificateGenerator x509Cert = new X509V3CertificateGenerator();

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject certDetails = dataProvider.getSAMLCertConfigDetails();
         Hashtable attrs = new Hashtable();
         Vector ordering = new Vector();
         ordering.add(X509Name.CN);
         ordering.add(X509Name.OU);
         ordering.add(X509Name.O);
         ordering.add(X509Name.L);
         ordering.add(X509Name.ST);
         ordering.add(X509Name.C);
         attrs.put(X509Name.CN, certDetails.optString("CN", CommonUtil.getProductTagName()));
         attrs.put(X509Name.OU, certDetails.optString("ORGANIZATIONALUNIT", "samlsso"));
         attrs.put(X509Name.O, certDetails.optString("ORGANIZATION", "Zohocorp"));
         attrs.put(X509Name.L, certDetails.optString("CITY", "Chennai"));
         attrs.put(X509Name.ST, certDetails.optString("STATE", "TN"));
         attrs.put(X509Name.C, certDetails.optString("COUNTRYCODE", "IN"));
         X509Name issuerDN = new X509Name(ordering, attrs);
         X509Name subjectDN = new X509Name(ordering, attrs);
         Date validFrom = new Date();
         validFrom.setTime(validFrom.getTime() - 600000L);
         Calendar cal = Calendar.getInstance();
         cal.add(1, certDetails.optInt("VALIDITY", 1));
         Date validTo = new Date();
         validTo.setTime(cal.getTime().getTime());
         x509Cert.setSignatureAlgorithm(rsaShaAlgorithm);
         x509Cert.setIssuerDN(issuerDN);
         x509Cert.setSubjectDN(subjectDN);
         x509Cert.setPublicKey(publickKey);
         x509Cert.setNotBefore(validFrom);
         x509Cert.setNotAfter(validTo);
         x509Cert.setSerialNumber(new BigInteger(128, new SecureRandom()));
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception : " + var12.getMessage());
      }

      return x509Cert;
   }

   public static Boolean generateSPEncCertificate() {
      boolean result = true;

      try {
         boolean isLBConfigured = FeatureUtil.isFeatureConfigured("LOAD_BALANCING");
         if (isLBConfigured && !ClusterUtil.isPrimaryNodeActive()) {
            LOGGER.log(Level.INFO, "cluster_admin_check_fail");
            result = false;
         } else {
            File spSamlEncPrivate = new File(System.getProperty("server.home") + File.separator + SSOSAMLConstants.SP_SAML_ENC_PRIV_KEY);
            if (!spSamlEncPrivate.exists()) {
               LOGGER.log(Level.INFO, "Initiate generating SP SAML Self-signed Encryption Certificate ");
               JSONObject certProps = new JSONObject();
               certProps.put("LENGTH", "2048");
               certProps.put("SIGN_ALG", "SHA256withRSA");
               certProps.put("PRIVATE_KEY_PATH", SSOSAMLConstants.SP_SAML_ENC_PRIV_KEY);
               certProps.put("PUBLIC_KEY_PATH", SSOSAMLConstants.SP_SAML_ENC_PUB_KEY);
               certProps.put("PRIVATE_PEM_PATH", SSOSAMLConstants.SP_SAML_ENC_PRIV_PEM);
               certProps.put("PUBLIC_PEM_PATH", SSOSAMLConstants.SP_SAML_ENC_PUB_PEM);
               x509CertGenerator(certProps);
               LOGGER.log(Level.INFO, "Completed generating SP SAML Self-signed Encryption Certificate ");
            } else {
               LOGGER.log(Level.INFO, "SP SAML Self-signed Encryption Certificate already present in conf ");
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exeception :: " + var4.getMessage());
         result = false;
      }

      return result;
   }

   public static void backupSAMLCertficates(String certType) {
      File file = new File(System.getProperty("server.home") + File.separator + "backupcert");
      if (!file.exists()) {
         if (file.mkdir()) {
            LOGGER.log(Level.INFO, "Create a new folder backupcert for old certificates ");
         } else {
            LOGGER.log(Level.INFO, "Creating new folder fails ");
         }
      }

      String[] certFiles;
      if (certType.equalsIgnoreCase("ENCRYPTION")) {
         certFiles = new String[]{
            SSOSAMLConstants.SP_SAML_ENC_PRIV_KEY,
            SSOSAMLConstants.SP_SAML_ENC_PUB_KEY,
            SSOSAMLConstants.SP_SAML_ENC_PRIV_PEM,
            SSOSAMLConstants.SP_SAML_ENC_PUB_PEM
         };
      } else {
         certFiles = new String[]{
            SSOSAMLConstants.SAML_PUBLIC_KEY,
            SSOSAMLConstants.SAML_PRIVATE_KEY,
            SSOSAMLConstants.SAML_PUBLIC_CERT,
            SSOSAMLConstants.SAML_PUBLIC_KEY256,
            SSOSAMLConstants.SAML_PRIVATE_KEY256,
            SSOSAMLConstants.SAML_PUBLIC_CERT256
         };
      }

      File certFile = null;

      for (int i = 0; i < certFiles.length; i++) {
         certFile = new File(System.getProperty("server.home") + File.separator + certFiles[i]);
         if (certFile.renameTo(new File(System.getProperty("server.home") + File.separator + "backupcert" + File.separator + certFile.getName()))) {
            LOGGER.log(Level.INFO, "Moving older certificate file to backupcert  " + certFile.getName());
         } else {
            LOGGER.log(Level.INFO, "Moving certificate file fails " + certFile.getName());
         }

         certFile.delete();
      }
   }

   public static void getDefaultCertificateDetails(JSONObject data, String certType) {
      String certStatus = "VALID_CERT";

      try {
         X509Certificate cert = getDefault509Cert("SHA256", certType);
         if (cert != null) {
            Date sysDate = new Date();
            Date certNotAfter = cert.getNotAfter();
            data.put("IS_SP_CERTIFICATE_EXPIRED", sysDate.compareTo(certNotAfter) > 0);
            ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            data.put("SP_CERTIFICATE_EXPIRY_DATE", productData.getFormattedDateTime(certNotAfter.getTime()));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting certificate expiry date : " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void getCertificateDetails(JSONObject data, String x509PemStr) {
      try {
         X509Certificate cert = get509Cert(x509PemStr);
         if (cert != null) {
            Date sysDate = new Date();
            Date certNotAfter = cert.getNotAfter();
            data.put("IS_SP_CERTIFICATE_EXPIRED", sysDate.compareTo(certNotAfter) > 0);
            ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            data.put("SP_CERTIFICATE_EXPIRY_DATE", productData.getFormattedDateTime(certNotAfter.getTime()));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting certificate expiry date : " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static BasicX509Credential getBasicX509Credential(String publicKeyStr) throws Exception {
      X509Certificate cert = getX509Certificate(publicKeyStr.getBytes());
      BasicX509Credential credential = new BasicX509Credential();
      credential.setEntityCertificate(cert);
      return credential;
   }

   public static boolean validateSPEncCert(File spEncCertFile) throws Exception {
      boolean isValid = false;
      FileInputStream fileInputStream = null;

      try {
         byte[] certByte = new byte[(int)spEncCertFile.length()];
         fileInputStream = new FileInputStream(spEncCertFile);
         fileInputStream.read(certByte);
         String spEnccertStr = new String(certByte);
         isValid = isValidCertificate(spEnccertStr);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured while validating SP Enc Certificate :: " + var12.getMessage(), (Throwable)var12);
         throw new Exception("ads.iamapps.saml_sso.add_app.error.invalid_sp_cert");
      } finally {
         try {
            fileInputStream.close();
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception occured while validating SP Enc Certificate :: " + var11.getMessage(), (Throwable)var11);
         }
      }

      return isValid;
   }

   public static String getCertificateExpiry() {
      String certStatus = "VALID_CERT";

      try {
         String productHome = System.getProperty("server.home");
         File privateKeyFile = new File(productHome + File.separator + SSOSAMLConstants.PRIVATE_KEY_PATH);
         if (privateKeyFile.exists()) {
            X509Certificate cert = getDefault509Cert("SHA1");
            if (cert == null) {
               return "CERT_NOT_FOUND";
            }

            Date sysDate = new Date();
            Date certNotAfter = cert.getNotAfter();
            if (sysDate.compareTo(certNotAfter) > 0) {
               certStatus = "CERT_EXPIRED";
            }
         } else {
            String result = generateSAMLCertificates();
            certStatus = result.equals("success") ? getCertificateExpiry() : "CERT_NOT_FOUND";
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting certificate expiry date : " + var6.getMessage());
      }

      return certStatus;
   }

   public static String getSAMLFingerPrint(String certFile, String shaMethod) {
      String productHome = System.getProperty("server.home");
      String rsaCert = productHome + File.separator + certFile;
      FileInputStream fis = null;

      try {
         fis = new FileInputStream(rsaCert);
         CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
         X509Certificate cert = (X509Certificate)certificateFactory.generateCertificate(fis);
         MessageDigest md = MessageDigest.getInstance(shaMethod);
         byte[] der = cert.getEncoded();
         md.update(der);
         byte[] digest = md.digest();
         String fingerPrint = DatatypeConverter.printHexBinary(digest);
         fingerPrint = getFormattedFingerPrint(fingerPrint);
         fis.close();
         return fingerPrint;
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting SAML Fingerprint :: " + var21.getMessage(), (Throwable)var21);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var20) {
            LOGGER.log(Level.SEVERE, "Exception occurred while closing outputstream :: " + var20.getMessage(), (Throwable)var20);
         }
      }

      return null;
   }

   public static String getFormattedFingerPrint(String fingerPrint) {
      String formattedFingerPrint = "";

      try {
         formattedFingerPrint = fingerPrint.substring(0, 2);

         for (int i = 2; i < fingerPrint.length(); i += 2) {
            formattedFingerPrint = formattedFingerPrint + ":" + fingerPrint.substring(i, i + 2);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting formatted fingerprint :: " + var3.getMessage(), (Throwable)var3);
      }

      return formattedFingerPrint;
   }

   public static String getSPEncCert(File spEncCertFile) throws Exception {
      FileInputStream fileInputStream = null;
      String spEncCertStr = null;

      try {
         byte[] certByte = new byte[(int)spEncCertFile.length()];
         fileInputStream = new FileInputStream(spEncCertFile);
         fileInputStream.read(certByte);
         spEncCertStr = new String(certByte);
         if (spEncCertStr.contains("-----BEGIN CERTIFICATE-----") && spEncCertStr.contains("-----END CERTIFICATE-----")) {
            spEncCertStr = spEncCertStr.replaceAll("-----BEGIN CERTIFICATE-----", "-----BEGIN CERTIFICATE-----\n");
         } else {
            spEncCertStr = "-----BEGIN CERTIFICATE-----\n" + spEncCertStr + "-----END CERTIFICATE-----";
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting SP Enc Certificate :: " + var12.getMessage(), (Throwable)var12);
      } finally {
         try {
            fileInputStream.close();
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception occured while getting SP Enc Certificate :: " + var11.getMessage(), (Throwable)var11);
         }
      }

      return spEncCertStr;
   }

   public static JSONObject generateNewCertificate() {
      JSONObject result = new JSONObject();

      try {
         backupSAMLCertficates("SIGNING");
         String res = generateSAMLCertificates();
         if (res.equals("success")) {
            result.put("sSTATUS", res);
         } else {
            result.put("eSTATUS", res);
         }

         LOGGER.log(Level.INFO, "Re-Generating new certificate status " + result);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while generating new certificate :: " + var2.getMessage(), (Throwable)var2);
      }

      return result;
   }

   public static JSONObject generateNewSPEncCertificate() {
      JSONObject result = new JSONObject();

      try {
         backupSAMLCertficates("ENCRYPTION");
         boolean res = generateSPEncCertificate();
         result.put("sSTATUS", res ? "success" : "failure");
         LOGGER.log(Level.INFO, "Re-Generating new SP encryption certificate status " + result);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred while regenerating new SP encryption certificate :: " + var2.getMessage(), (Throwable)var2);
      }

      return result;
   }

   public static boolean isValidCertificate(String publicKey) throws Exception {
      boolean isValid = true;

      try {
         if (publicKey.contains("-----BEGIN CERTIFICATE-----") && publicKey.contains("-----END CERTIFICATE-----")) {
            publicKey = publicKey.replaceAll("-----BEGIN CERTIFICATE-----", "-----BEGIN CERTIFICATE-----\n");
         } else {
            publicKey = "-----BEGIN CERTIFICATE-----\n" + publicKey + "-----END CERTIFICATE-----";
         }

         byte[] certByte = publicKey.getBytes();
         CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
         InputStream certInputStream = new ByteArrayInputStream(certByte);
         CertificateFactory cf = CertificateFactory.getInstance("X.509");
         Certificate c = cf.generateCertificate(certInputStream);

         try {
            ((X509Certificate)c).checkValidity();
         } catch (CertificateExpiredException var8) {
            throw new Exception("ads.iamapps.saml_sso.exception.certificate_expired");
         } catch (CertificateNotYetValidException var9) {
            throw new Exception("ads.iamapps.saml_sso.exception.certificate_not_yet_valid");
         }
      } catch (CertificateEncodingException var10) {
         throw new Exception("ads.iamapps.saml_sso.exception.certificate_encoding");
      } catch (CertificateParsingException var11) {
         throw new Exception("ads.iamapps.saml_sso.exception.certificate_parsing");
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, var12.getMessage());
         isValid = false;
      }

      return isValid;
   }

   public static PrivateKey getPrivateKey(String privateKeyStr) throws NoSuchAlgorithmException, InvalidKeySpecException {
      try {
         privateKeyStr = privateKeyStr.replace("-----BEGIN RSA PRIVATE KEY-----", "");
         privateKeyStr = privateKeyStr.replace("-----END RSA PRIVATE KEY-----", "");
         BASE64Decoder b64 = new BASE64Decoder();
         byte[] decoded = b64.decodeBuffer(privateKeyStr);
         return getPrivateKey(decoded);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: " + var3.getMessage());
         return null;
      }
   }

   public static String getCAEncPublicKey(File caPublicKey) throws Exception {
      try {
         byte[] caPublicKeyBytes = getBytesFromFile(caPublicKey);
         InputStream certInputStream = new ByteArrayInputStream(caPublicKeyBytes);
         CertificateFactory publicCertFact = CertificateFactory.getInstance("X.509");
         Certificate publicKeyCert = publicCertFact.generateCertificate(certInputStream);

         try {
            ((X509Certificate)publicKeyCert).checkValidity();
            return new String(caPublicKeyBytes);
         } catch (CertificateExpiredException var6) {
            throw new Exception("ads.iamapps.saml_sso.exception.certificate_expired");
         } catch (CertificateNotYetValidException var7) {
            throw new Exception("ads.iamapps.saml_sso.exception.certificate_not_yet_valid");
         }
      } catch (CertificateEncodingException var8) {
         throw new Exception("ads.iamapps.saml_sso.exception.certificate_encoding");
      } catch (CertificateParsingException var9) {
         throw new Exception("ads.iamapps.saml_sso.exception.certificate_parsing");
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, var10.getMessage());
         throw new Exception("ads.saml.config.error.certificate_invalid");
      }
   }

   public static String getCAEncPrivateKey(File caPrivateKey) throws Exception {
      try {
         byte[] caPrivateKeyBytes = getBytesFromFile(caPrivateKey);
         PrivateKey privateKey = getPrivateKey(new String(caPrivateKeyBytes));
         if (!privateKey.getAlgorithm().equals("RSA")) {
            throw new Exception("ads.iamapps.saml_sso.exception.rsa_algorithm_mismatch");
         } else {
            return new String(caPrivateKeyBytes);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, var3.getMessage());
         throw new Exception("ads.saml.config.error.certificate_invalid");
      }
   }

   public static String getSigAlgStr(String sigAlg) {
      String sigAlgStr = "";

      try {
         sigAlgStr = SAMLIDPUtil.SignatureAlgorithm.valueOf(sigAlg).getSignatureAlgorithm();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred :: ", (Throwable)var3);
      }

      return sigAlgStr;
   }

   public static X509Certificate get509Cert(InputStream is) throws CertificateException {
      CertificateFactory cf = CertificateFactory.getInstance("X.509");
      Certificate cert = cf.generateCertificate(is);
      return (X509Certificate)cert;
   }

   public static X509Certificate get509Cert(String x509PemStr) {
      InputStream is = null;

      try {
         is = new ByteArrayInputStream(x509PemStr.getBytes(StandardCharsets.UTF_8));
         return get509Cert(is);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Error while fetching x509 certificate", (Throwable)var12);
      } finally {
         try {
            if (is != null) {
               is.close();
            }
         } catch (IOException var11) {
            LOGGER.log(Level.SEVERE, "Error while closing input stream", (Throwable)var11);
         }
      }

      return null;
   }

   public static X509Certificate getDefault509Cert(String shaMethod) {
      return getDefault509Cert(shaMethod, "SIGNING");
   }

   public static X509Certificate getDefault509Cert(String shaMethod, String certType) {
      FileInputStream is = null;

      Object var4;
      try {
         String productHome = System.getProperty("server.home");
         is = new FileInputStream(productHome + File.separator + SSOSAMLConstants.SP_SAML_ENC_PUB_PEM);
         if (certType.equalsIgnoreCase("SIGNING")) {
            is = new FileInputStream(
               productHome + File.separator + (shaMethod.equalsIgnoreCase("SHA256") ? SSOSAMLConstants.SAML_PUBLIC_CERT256 : SSOSAMLConstants.X509_CERT_PATH)
            );
         }

         return get509Cert(is);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var14.getMessage(), (Throwable)var14);
         var4 = null;
      } finally {
         try {
            if (is != null) {
               is.close();
            }
         } catch (IOException var13) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var13.getMessage(), (Throwable)var13);
         }
      }

      return (X509Certificate)var4;
   }

   public static String decode(String encodedString) {
      try {
         byte[] decoded = Base64.decodeBase64(encodedString);

         try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream(1024);
            Inflater inf = new Inflater(true);
            inf.setInput(decoded);
            byte[] message = new byte[1024];

            while (!inf.finished()) {
               int resultLength = inf.inflate(message);
               outputStream.write(message, 0, resultLength);
            }

            outputStream.flush();
            outputStream.close();
            inf.end();
            return outputStream.toString("UTF-8");
         } catch (DataFormatException var6) {
            LOGGER.log(Level.SEVERE, "The SAMLRequest was not deflated. Hence returning the Base64Decoded string. due to an exception :: ", var6.getMessage());
            return new String(decoded);
         }
      } catch (Exception var7) {
         throw new RuntimeException(var7);
      }
   }

   public static void updateSAMLCerts(HashMap<String, byte[]> files) {
      FileOutputStream fos = null;

      try {
         backupSAMLCertficates("SIGNING");

         for (String path : files.keySet()) {
            FileUtil.writeToFile(System.getProperty("server.dir") + path, files.get(path));
         }
      } catch (Exception var8) {
         Logger.getLogger("ADSLogger").log(Level.SEVERE, "", (Throwable)var8);
      } finally {
         CommonUtil.closeSilently(fos);
      }
   }

   public static enum SignatureAlgorithm {
      SHA1("http://www.w3.org/2000/09/xmldsig#rsa-sha1"),
      SHA256("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"),
      SHA384("http://www.w3.org/2001/04/xmldsig-more#rsa-sha384"),
      SHA512("http://www.w3.org/2001/04/xmldsig-more#rsa-sha512");

      private String signAlgorithm;

      private SignatureAlgorithm(String signAlgorithm) {
         this.signAlgorithm = signAlgorithm;
      }

      public String getSignatureAlgorithm() {
         return this.signAlgorithm;
      }
   }
}
