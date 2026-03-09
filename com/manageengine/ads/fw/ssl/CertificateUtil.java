package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.Proxy;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.net.Proxy.Type;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.SignatureException;
import java.security.KeyStore.PasswordProtection;
import java.security.KeyStore.PrivateKeyEntry;
import java.security.KeyStore.ProtectionParameter;
import java.security.cert.CertPathBuilder;
import java.security.cert.CertPathBuilderException;
import java.security.cert.CertPathBuilderResult;
import java.security.cert.CertStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateParsingException;
import java.security.cert.CollectionCertStoreParameters;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.mail.internet.MimeUtility;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.net.ssl.HttpsURLConnection;
import javax.security.auth.x500.X500Principal;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FilenameUtils;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x500.style.IETFUtils;
import org.bouncycastle.asn1.x509.AccessDescription;
import org.bouncycastle.asn1.x509.AuthorityInformationAccess;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.cert.CertIOException;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CertificateUtil {
   private static Logger out = Logger.getLogger(CertificateUtil.class.getName());

   private static boolean isSelfSigned(X509Certificate cert) throws NoSuchAlgorithmException {
      boolean isSelfSigned = false;

      try {
         cert.verify(cert.getPublicKey());
         isSelfSigned = true;
      } catch (SignatureException | InvalidKeyException var3) {
         isSelfSigned = false;
      } catch (NoSuchAlgorithmException | NoSuchProviderException | CertificateException var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return isSelfSigned;
   }

   static String getCNFromCertificate(X509Certificate cert) {
      X500Principal principal = cert.getSubjectX500Principal();
      X500Name x500name = new X500Name(principal.getName());
      if (x500name.getRDNs(BCStyle.CN).length > 0) {
         return IETFUtils.valueToString(x500name.getRDNs(BCStyle.CN)[0].getFirst().getValue());
      } else {
         out.log(Level.INFO, "CN not present in subject. Proceeding with OU");
         return IETFUtils.valueToString(x500name.getRDNs(BCStyle.OU)[0].getFirst().getValue());
      }
   }

   public static X509Certificate readX509Certificate(File file) throws CertificateException {
      InputStream inStream = null;
      X509Certificate X509Cert = null;

      try {
         inStream = new FileInputStream(file);
         CertificateFactory cf = CertificateFactory.getInstance("X.509");
         X509Cert = (X509Certificate)cf.generateCertificate(inStream);
      } catch (FileNotFoundException var12) {
         out.log(Level.INFO, "Exception occurred while parsing Certificate - Read Error : " + file.getName());
      } finally {
         if (inStream != null) {
            try {
               inStream.close();
            } catch (IOException var11) {
               var11.printStackTrace();
            }
         }
      }

      return X509Cert;
   }

   public static PrivateKey readPrivateKey(File file) throws Exception {
      FileInputStream finStream = null;
      PrivateKey privateKey = null;

      try {
         finStream = new FileInputStream(file);
         byte[] encodedPrivateKey = new byte[(int)file.length()];
         finStream.read(encodedPrivateKey);
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         if (new String(encodedPrivateKey).contains("-----BEGIN PRIVATE KEY-----")) {
            out.log(Level.INFO, "Private key is in pem encoded (ie) base64 encoded format");
            BufferedReader in = new BufferedReader(new FileReader(file));
            String line = null;
            StringBuilder sb = new StringBuilder();

            while ((line = in.readLine()) != null) {
               if (!line.contains("BEGIN") && !line.contains("END")) {
                  sb.append(line);
                  sb.append("\n");
               }
            }

            encodedPrivateKey = Base64.decodeBase64(sb.toString());
         }

         privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(encodedPrivateKey));
      } catch (FileNotFoundException var16) {
         out.log(Level.WARNING, "Exception occurred while parsing privatekey file - Read Error : " + file.getName());
      } finally {
         if (finStream != null) {
            try {
               finStream.close();
            } catch (IOException var15) {
               var15.printStackTrace();
            }
         }
      }

      return privateKey;
   }

   static void validatePath(X509Certificate primaryCert, ArrayList<X509Certificate> additionalCerts) throws Exception {
      X509Certificate endPointCertificate = null;
      X509CertSelector target = new X509CertSelector();
      target.setCertificate(primaryCert);

      for (X509Certificate cert : additionalCerts) {
         if (isSelfSigned(cert)) {
            endPointCertificate = cert;
            break;
         }
      }

      additionalCerts.add(primaryCert);
      if (endPointCertificate != null) {
         additionalCerts.remove(endPointCertificate);
         HashSet<TrustAnchor> trustAnchors = new HashSet<>();
         trustAnchors.add(new TrustAnchor(endPointCertificate, null));
         PKIXBuilderParameters params = new PKIXBuilderParameters(trustAnchors, target);
         params.setRevocationEnabled(false);
         params.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(additionalCerts)));

         CertPathBuilderResult result;
         try {
            result = CertPathBuilder.getInstance("PKIX").build(params);
         } catch (CertPathBuilderException var10) {
            fetchIntermediates(primaryCert, additionalCerts);
            params = new PKIXBuilderParameters(trustAnchors, target);
            params.setRevocationEnabled(false);
            params.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(additionalCerts)));
            result = CertPathBuilder.getInstance("PKIX").build(params);
         }

         additionalCerts.clear();

         for (Certificate certx : result.getCertPath().getCertificates()) {
            additionalCerts.add((X509Certificate)certx);
         }

         additionalCerts.add(endPointCertificate);
      } else {
         validatePathWithTrustStore(primaryCert, additionalCerts);
      }
   }

   private static void validatePathWithTrustStore(X509Certificate primaryCert, ArrayList<X509Certificate> additionalCerts) throws Exception {
      KeyStore trustStore;
      try {
         trustStore = TrustStoreUtil.getKeyStore();
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception occurred while parsing Trusted Root CA Certs from JAVA : " + var10);
         throw new IllegalStateException("00006004");
      }

      X509CertSelector target = new X509CertSelector();
      target.setCertificate(primaryCert);
      PKIXBuilderParameters params = new PKIXBuilderParameters(trustStore, target);
      params.setRevocationEnabled(false);
      params.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(additionalCerts)));

      CertPathBuilderResult result;
      try {
         result = CertPathBuilder.getInstance("PKIX").build(params);
      } catch (CertPathBuilderException var9) {
         fetchIntermediates(primaryCert, additionalCerts);
         params = new PKIXBuilderParameters(trustStore, target);
         params.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(additionalCerts)));
         params.setRevocationEnabled(false);
         result = CertPathBuilder.getInstance("PKIX").build(params);
      }

      additionalCerts.clear();

      for (Certificate cert : result.getCertPath().getCertificates()) {
         additionalCerts.add((X509Certificate)cert);
      }
   }

   private static void fetchIntermediates(X509Certificate primaryCert, ArrayList<X509Certificate> additionalCerts) throws CertPathBuilderException {
      try {
         X509Certificate issuerCert = getIssuerCertificate(primaryCert);
         if (!additionalCerts.contains(issuerCert)) {
            additionalCerts.add(issuerCert);
         }
      } catch (Exception var8) {
         throw new CertPathBuilderException();
      }

      ArrayList<X509Certificate> intermediates = new ArrayList<X509Certificate>() {
         public boolean add(X509Certificate cert) {
            return cert != null && super.add(cert);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         public boolean add(Object var1) {
            return this.add((X509Certificate)var1);
         }
      };

      for (X509Certificate cert : additionalCerts) {
         try {
            X509Certificate issuerCert = getIssuerCertificate(cert);
            if (!intermediates.contains(issuerCert) && !additionalCerts.contains(issuerCert)) {
               intermediates.add(issuerCert);
            }
         } catch (IOException var6) {
            if (!(var6 instanceof MalformedURLException)) {
               out.log(Level.INFO, " ", (Throwable)var6);
               break;
            }

            out.log(Level.INFO, " URL Parsing error for : " + cert.getSubjectX500Principal());
         } catch (Exception var7) {
            out.log(Level.INFO, " Exception occurred while fetching issuer for : " + cert.getSubjectX500Principal() + " With Message : " + var7.getMessage());
         }
      }

      additionalCerts.addAll(intermediates);
   }

   static ArrayList<X509Certificate> readX509Certificates(File file) throws Exception {
      InputStream inStream = null;
      ArrayList<X509Certificate> certList = new ArrayList<>();

      try {
         inStream = new FileInputStream(file);
         CertificateFactory cf = CertificateFactory.getInstance("X.509");

         for (Certificate cer : cf.generateCertificates(inStream)) {
            certList.add((X509Certificate)cer);
         }
      } finally {
         if (inStream != null) {
            try {
               inStream.close();
            } catch (IOException var12) {
               out.log(Level.INFO, " ", (Throwable)var12);
            }
         }
      }

      return certList;
   }

   private static X509Certificate readX509Certificate(URL certURL) throws IOException, CertificateException, JSONException {
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      URLConnection connection = certURL.openConnection(Proxy.NO_PROXY);
      if (proxySettings.length() != 0) {
         Proxy proxy = new Proxy(
            Type.HTTP, new InetSocketAddress((String)proxySettings.get("SERVER_NAME"), Integer.parseInt((String)proxySettings.get("PORT")))
         );
         if (proxySettings.has("USER_NAME")) {
            String encodedUserPwd = MimeUtility.encodeText(proxySettings.get("USER_NAME") + ":" + proxySettings.get("PASSWORD"));
            connection.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
         }

         connection = certURL.openConnection(proxy);
      }

      connection.setDoOutput(true);
      connection.setDoInput(true);
      connection.setUseCaches(false);
      connection.setReadTimeout(60000);
      connection.setConnectTimeout(3000);
      connection.setRequestProperty("Connection", "close");
      connection.connect();
      CertificateFactory cf = CertificateFactory.getInstance("X.509");
      return (X509Certificate)cf.generateCertificate(connection.getInputStream());
   }

   static JSONArray getSubjectAlternativeNames(X509Certificate cert) {
      JSONArray sanNames = new JSONArray();

      try {
         Collection<List<?>> altNames = cert.getSubjectAlternativeNames();
         if (altNames == null) {
            return sanNames;
         }

         for (List item : altNames) {
            if ((Integer)item.get(0) == 2 && item.get(1) instanceof String) {
               sanNames.put(item.get(1));
            }
         }
      } catch (CertificateParsingException var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return sanNames;
   }

   static void verifyCommonName(String certCN, JSONArray sanNames) throws Exception {
      ArrayList<String> hostNames = getLocalHostNames();
      if (!verifyDNSHostName(certCN, hostNames)) {
         int i = 0;

         for (int limit = sanNames.length(); i < limit; i++) {
            String sanName = sanNames.optString(i, null);
            if (verifyDNSHostName(sanName, hostNames)) {
               return;
            }
         }

         throw new Exception("00006014");
      }
   }

   private static ArrayList<String> getLocalHostNames() {
      ArrayList<String> hostNames = new ArrayList<>();

      try {
         for (InetAddress hostAddress : InetAddress.getAllByName(InetAddress.getLocalHost().getCanonicalHostName())) {
            hostNames.add(hostAddress.getCanonicalHostName());
         }
      } catch (UnknownHostException var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return hostNames;
   }

   private static boolean verifyWildCardHostName(String wildCardHostName, ArrayList<String> machineHostNames) {
      String wildCardPattern = "^((\\*|[\\w\\d]+(-[\\w\\d]+)*)\\.)*(" + wildCardHostName.replace("*.", "") + ")$";
      Pattern pattern = Pattern.compile(wildCardPattern, 2);

      for (String host : machineHostNames) {
         if (pattern.matcher(host).find()) {
            return true;
         }
      }

      return false;
   }

   private static boolean verifyDNSHostName(String hostName, ArrayList<String> machineHostNames) {
      return hostName.startsWith("*") && verifyWildCardHostName(hostName, machineHostNames) ? true : CommonUtil.isSameHost(hostName);
   }

   private static X509Certificate getIssuerCertificate(X509Certificate cert) throws Exception {
      X509Certificate issuerCert = null;
      byte[] aiaExtensionValue = cert.getExtensionValue(Extension.authorityInfoAccess.getId());
      if (aiaExtensionValue != null) {
         AuthorityInformationAccess aia = AuthorityInformationAccess.getInstance(JcaX509ExtensionUtils.parseExtensionValue(aiaExtensionValue));

         for (AccessDescription accessDescription : aia.getAccessDescriptions()) {
            if (AccessDescription.id_ad_caIssuers.equals(accessDescription.getAccessMethod())) {
               GeneralName generalName = accessDescription.getAccessLocation();
               if (generalName.getTagNo() == 6) {
                  String uriName = generalName.getName().toString();
                  issuerCert = readX509Certificate(new URL(uriName));
                  break;
               }
            }
         }
      }

      return issuerCert;
   }

   public X509Certificate signCert(KeyPair keyPair, X500Principal issuer, X500Principal subjectPrincipal, int validity, Extension[] extensions) throws OperatorCreationException, CertIOException, CertificateException {
      long now = System.currentTimeMillis();
      Date startDate = new Date(now);
      BigInteger certSerialNumber = new BigInteger(Long.toString(now));
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(startDate);
      calendar.add(5, validity);
      Date endDate = calendar.getTime();
      String signatureAlgorithm = "SHA256WithRSA";
      ContentSigner contentSigner = new JcaContentSignerBuilder(signatureAlgorithm).build(keyPair.getPrivate());
      JcaX509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
         issuer, certSerialNumber, startDate, endDate, subjectPrincipal, keyPair.getPublic()
      );

      for (int i = extensions != null ? extensions.length - 1 : -1; i >= 0; i--) {
         certBuilder.addExtension(extensions[i]);
      }

      JcaX509CertificateConverter jcaX509CertificateConverter = new JcaX509CertificateConverter();
      if (!com.manageengine.ads.fw.common.util.CommonUtil.isFIPSModeEnabled()) {
         jcaX509CertificateConverter.setProvider(CommonUtil.getBouncyCastleProvider(false));
      }

      return jcaX509CertificateConverter.getCertificate(certBuilder.build(contentSigner));
   }

   public static X509Certificate getCACertificate(String urlString) throws Exception {
      X509Certificate rootCertificate = null;
      Certificate[] certs = getCertificateChain(urlString);

      for (Certificate cert : certs) {
         if (cert instanceof X509Certificate) {
            X509Certificate x509Cert = (X509Certificate)cert;
            if (isSelfSigned(x509Cert)) {
               rootCertificate = x509Cert;
               break;
            }
         }
      }

      return rootCertificate;
   }

   public static int getCertificateChainLength(String urlString) throws Exception {
      Certificate[] certs = getCertificateChain(urlString);
      return certs.length;
   }

   public static X509Certificate getCACertificate() throws Exception {
      X509Certificate rootCertificate = null;
      Certificate[] chain = getCertificateChain();
      int i = 0;

      for (Certificate cert : chain) {
         X509Certificate x509Cert = (X509Certificate)cert;
         if (isSelfSigned(x509Cert)) {
            rootCertificate = x509Cert;
            break;
         }
      }

      return rootCertificate;
   }

   public static int getCertificateChainLength() throws Exception {
      Certificate[] chain = getCertificateChain();
      return chain.length;
   }

   public static JSONObject getCertificateSubject() throws Exception {
      Certificate primaryCert = getPrimaryCertificate();
      return getCertificateSubject(primaryCert);
   }

   public static JSONObject getCertificateSubject(Certificate certificate) throws Exception {
      JSONObject subject = new JSONObject();
      if (certificate instanceof X509Certificate) {
         X509Certificate x509Cert = (X509Certificate)certificate;
         Principal principal = x509Cert.getSubjectDN();
         String subjectDN = principal.getName();
         LdapName ldapName = new LdapName(subjectDN);

         for (Rdn rdn : ldapName.getRdns()) {
            String type = rdn.getType().toUpperCase();
            String value = (String)rdn.getValue();
            subject.put(type, value);
         }
      }

      return subject;
   }

   public static Certificate getPrimaryCertificate() throws Exception {
      Certificate primaryCert = null;
      SSLInterface sslHandler = ADSObjectBuilder.getInstance().getSSLImpl();
      String keyStoreFile = sslHandler.getKeystoreFile();
      String keyStorePass = sslHandler.getKeystorePass();
      File file = new File(System.getProperty("server.home"), keyStoreFile);
      String ext = FilenameUtils.getExtension(file.getName()).toLowerCase();
      String type = "JKS";
      if (ext.equals("p12") || ext.equals("pfx")) {
         type = "pkcs12";
      }

      KeyStore keyStore = KeyStore.getInstance(type);
      keyStore.load(new FileInputStream(file.getAbsolutePath()), keyStorePass.toCharArray());
      Enumeration<String> aliases = keyStore.aliases();

      while (aliases.hasMoreElements()) {
         String alias = aliases.nextElement();
         if (keyStore.isKeyEntry(alias)) {
            primaryCert = keyStore.getCertificate(alias);
            break;
         }
      }

      return primaryCert;
   }

   public static Certificate[] getCertificateChain() throws Exception {
      Certificate[] chain = null;
      SSLInterface sslHandler = ADSObjectBuilder.getInstance().getSSLImpl();
      String keyStoreFile = sslHandler.getKeystoreFile();
      String keyStorePass = sslHandler.getKeystorePass();
      File file = new File(System.getProperty("server.home"), keyStoreFile);
      String ext = FilenameUtils.getExtension(file.getName()).toLowerCase();
      String type = "JKS";
      if (ext.equals("p12") || ext.equals("pfx")) {
         type = "pkcs12";
      }

      KeyStore keyStore = KeyStore.getInstance(type);
      keyStore.load(new FileInputStream(file.getAbsolutePath()), keyStorePass.toCharArray());
      Enumeration<String> aliases = keyStore.aliases();

      while (aliases.hasMoreElements()) {
         String alias = aliases.nextElement();
         if (keyStore.isKeyEntry(alias)) {
            chain = keyStore.getCertificateChain(alias);
            break;
         }
      }

      return chain;
   }

   public static PrivateKey getPrivateKey() throws Exception {
      PrivateKey privateKey = null;
      SSLInterface sslHandler = ADSObjectBuilder.getInstance().getSSLImpl();
      String keyStoreFile = sslHandler.getKeystoreFile();
      String keyStorePass = sslHandler.getKeystorePass();
      File file = new File(System.getProperty("server.home"), keyStoreFile);
      String ext = FilenameUtils.getExtension(file.getName()).toLowerCase();
      String type = "JKS";
      if (ext.equals("p12") || ext.equals("pfx")) {
         type = "pkcs12";
      }

      KeyStore keyStore = KeyStore.getInstance(type);
      keyStore.load(new FileInputStream(file.getAbsolutePath()), keyStorePass.toCharArray());
      Enumeration<String> aliases = keyStore.aliases();

      while (aliases.hasMoreElements()) {
         String alias = aliases.nextElement();
         if (keyStore.isKeyEntry(alias)) {
            ProtectionParameter protectionParam = new PasswordProtection(keyStorePass.toCharArray());
            PrivateKeyEntry pkEntry = (PrivateKeyEntry)keyStore.getEntry(alias, protectionParam);
            privateKey = pkEntry.getPrivateKey();
            break;
         }
      }

      return privateKey;
   }

   public static Certificate[] getCertificateChain(String urlString) throws Exception {
      Certificate[] chain = null;
      URLConnection connection = ADSURLConnection.openADSURLConnection(urlString);
      if (connection.getURL().getProtocol().equalsIgnoreCase("https")) {
         connection.connect();
         return ((HttpsURLConnection)connection).getServerCertificates();
      } else {
         throw new Exception("Not a Secure connection.");
      }
   }

   public static void createPKCS12File(
      X509Certificate primaryCert,
      ArrayList<X509Certificate> additionalCerts,
      PrivateKey privateKey,
      String keyEntryPassword,
      String keyStoreFileName,
      String keyStoreDirectory
   ) throws Exception {
      new SSLKeystore().applyCertificate(primaryCert, additionalCerts, privateKey, keyEntryPassword, keyStoreFileName, keyStoreDirectory);
   }

   public static boolean verifyKeyPair(PrivateKey privateKey, PublicKey publicKey) throws Exception {
      return verifyKeyPair(privateKey, publicKey, "SHA256withRSA");
   }

   public static boolean verifyKeyPair(PrivateKey privateKey, PublicKey publicKey, String algorithm) {
      boolean keyPairMatches = false;

      try {
         byte[] challenge = new byte[10000];
         SecureRandom secureRandom = new SecureRandom();
         secureRandom.nextBytes(challenge);
         Signature sig = Signature.getInstance(algorithm);
         sig.initSign(privateKey);
         sig.update(challenge);
         byte[] signature = sig.sign();
         sig.initVerify(publicKey);
         sig.update(challenge);
         keyPairMatches = sig.verify(signature);
      } catch (Exception var8) {
         out.log(Level.INFO, "CertificateUtil - verifyKeyPair - keyPairMatches :" + var8.getMessage());
      }

      out.log(Level.INFO, "CertificateUtil - verifyKeyPair - keyPairMatches :" + keyPairMatches);
      return keyPairMatches;
   }
}
