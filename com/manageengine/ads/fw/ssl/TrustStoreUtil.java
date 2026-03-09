package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

public class TrustStoreUtil {
   private static ADSTrustManager adsTrustManager = null;
   private static SSLSocketFactory adsSSLSocketFactory = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   private static File getTrustStore() {
      String trustStore = ".." + File.separator + "jre" + File.separator + "lib" + File.separator + "security" + File.separator + "cacerts";
      if (System.getProperty("javax.net.ssl.trustStore") != null) {
         trustStore = System.getProperty("javax.net.ssl.trustStore");
      }

      return new File(trustStore);
   }

   private static String getTrustStorePwd() {
      String trustStorePwd = "changeit";
      if (System.getProperty("javax.net.ssl.trustStorePassword") != null) {
         trustStorePwd = System.getProperty("javax.net.ssl.trustStorePassword");
      }

      return trustStorePwd;
   }

   public static KeyStore getKeyStore() throws Exception {
      File trustStore = getTrustStore();
      InputStream in = new FileInputStream(trustStore);
      KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
      keyStore.load(in, getTrustStorePwd().toCharArray());
      in.close();
      return keyStore;
   }

   public static X509TrustManager getDefaultTrustManager(KeyStore keyStore) throws Exception {
      TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(keyStore);
      return (X509TrustManager)tmf.getTrustManagers()[0];
   }

   public static ADSTrustManager getADSTrustManager(KeyStore keyStore) throws Exception {
      if (adsTrustManager == null) {
         adsTrustManager = new ADSTrustManager(getDefaultTrustManager(keyStore));
      }

      return adsTrustManager;
   }

   public static SSLSocketFactory getSSLSocketFactory(String type, TrustManager tm) throws Exception {
      SSLContext context = SSLContext.getInstance(type);
      context.init(null, new TrustManager[]{tm}, null);
      return context.getSocketFactory();
   }

   public static SSLSocketFactory getADSSSLSocketFactory() {
      if (adsSSLSocketFactory == null) {
         try {
            ADSTrustManager adsTrustManager = getADSTrustManager(getKeyStore());
            adsSSLSocketFactory = getSSLSocketFactory("TLS", adsTrustManager);
         } catch (Exception var1) {
            logger.log(Level.FINE, "Exception while getting ADS SSL SocketFactory : " + var1.getMessage());
            return HttpsURLConnection.getDefaultSSLSocketFactory();
         }
      }

      return adsSSLSocketFactory;
   }

   public static void installCertificateToTrustStore(String hostname, int port) {
      OutputStream out = null;

      try {
         File trustStore = getTrustStore();
         KeyStore keyStore = getKeyStore();
         X509TrustManager defaultTrustManager = getDefaultTrustManager(keyStore);
         SSLSocketFactory factory = getSSLSocketFactory("TLS", defaultTrustManager);

         try {
            logger.log(Level.FINE, "Trying to Connect to Server");
            SSLSocket socket = (SSLSocket)factory.createSocket(hostname, port);
            socket.setSoTimeout(10000);
            socket.startHandshake();
            socket.close();
            logger.log(Level.FINE, "No Error Server Already Trusted");
         } catch (Exception var20) {
            logger.log(Level.FINE, "SSL Handshake Failed :" + var20.getMessage());
         }

         X509Certificate[] chain = defaultTrustManager.getAcceptedIssuers();
         if (chain == null) {
            logger.log(Level.FINE, "Unable to obtain Certificate Chain");
            throw new Exception("no_certificate_installed");
         }

         logger.log(Level.FINE, "Server sent " + chain.length + " certificate(s)");

         for (int i = 0; i < chain.length; i++) {
            X509Certificate cert = chain[i];
            String alias = hostname + "-" + port + "-" + (i + 1);
            keyStore.setCertificateEntry(alias, cert);
            out = new FileOutputStream(trustStore.getPath());
            keyStore.store(out, getTrustStorePwd().toCharArray());
            logger.log(Level.FINE, "Added certificate to keystore " + trustStore.getPath() + " using alias '" + alias + "'");
         }
      } catch (Exception var21) {
         logger.log(Level.FINE, "Error while installing certificate : " + var21);
      } finally {
         try {
            if (out != null) {
               out.close();
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }
   }

   public static JSONObject getCertificateDetails(String urlString) throws Exception {
      JSONObject certDetails = new JSONObject();
      URLConnection connection = ADSURLConnection.openADSURLConnection(urlString);
      if (!connection.getURL().getProtocol().equalsIgnoreCase("HTTPS")) {
         throw new Exception("Not a valid HTTPS Connection. Trying to access a HTTP connection");
      } else {
         connection.connect();
         Certificate[] certs = ((HttpsURLConnection)connection).getServerCertificates();
         if (certs[0] instanceof X509Certificate) {
            certDetails.put("DN", ((X509Certificate)certs[0]).getSubjectDN().getName());
            LdapName ldapName = new LdapName(((X509Certificate)certs[0]).getSubjectDN().getName());

            for (Rdn rdn : ldapName.getRdns()) {
               certDetails.put(rdn.getType(), (String)rdn.getValue());
            }

            certDetails.put("VALID_FROM", ((X509Certificate)certs[0]).getNotBefore().toString());
            certDetails.put("VALID_TO", ((X509Certificate)certs[0]).getNotAfter().toString());
            certDetails.put("TYPE", ((X509Certificate)certs[0]).getType());
            certDetails.put("VERSION", "" + ((X509Certificate)certs[0]).getVersion());
            certDetails.put("ISSUER", ((X509Certificate)certs[0]).getIssuerDN());
            certDetails.putOpt("SAN", ((X509Certificate)certs[0]).getSubjectAlternativeNames());

            try {
               ((X509Certificate)certs[0]).checkValidity();
            } catch (CertificateExpiredException var7) {
               if (!CommonUtil.isDemo()) {
                  certDetails.put("EXCEPTION", "ads.admin.integration_settings.message.certificate_got_expired");
               }
            } catch (CertificateNotYetValidException var8) {
               certDetails.put("EXCEPTION", "ads.admin.integration_settings.message.certificate_not_yet_valid");
            }
         }

         return certDetails;
      }
   }

   public static void trustProductURL(String urlString) {
      try {
         URL url = new URL(urlString);
         if (url.getProtocol().equalsIgnoreCase("HTTPS")) {
            installCertificateToTrustStore(url.getHost(), url.getPort());
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Unable to trust the cerificate. Exception has occured : " + var2);
      }
   }

   public static void addCertificateToTrustedStore(File certificateFile, String aliasName) throws CertificateException, KeyStoreException, IOException, NoSuchAlgorithmException {
      FileOutputStream truststoreOutputStream = null;

      try (
         FileInputStream truststoreInputStream = new FileInputStream(getTrustStore());
         FileInputStream certificateInputStream = new FileInputStream(certificateFile);
      ) {
         KeyStore truststore = KeyStore.getInstance("JKS");
         truststore.load(truststoreInputStream, getTrustStorePwd().toCharArray());
         Certificate certificate = CertificateFactory.getInstance("X.509").generateCertificate(certificateInputStream);
         truststore.setCertificateEntry(aliasName, certificate);
         truststoreOutputStream = new FileOutputStream(getTrustStore());
         truststore.store(truststoreOutputStream, getTrustStorePwd().toCharArray());
      } catch (Exception var49) {
         logger.log(Level.INFO, "", (Throwable)var49);
         throw var49;
      } finally {
         CommonUtil.closeSilently(truststoreOutputStream);
      }
   }

   public static void removeCertificateFromTrustedStore(String aliasName) {
      FileOutputStream truststoreOutputStream = null;

      try (FileInputStream truststoreInputStream = new FileInputStream(getTrustStore())) {
         String truststorePass = getTrustStorePwd();
         KeyStore truststore = KeyStore.getInstance("JKS");
         truststore.load(truststoreInputStream, getTrustStorePwd().toCharArray());
         if (truststore.containsAlias(aliasName)) {
            truststore.deleteEntry(aliasName);
            truststoreOutputStream = new FileOutputStream(getTrustStore());
            truststore.store(truststoreOutputStream, truststorePass.toCharArray());
            logger.info("Certificate removed from truststore successfully.");
         } else {
            logger.info("Alias not found in truststore.");
         }
      } catch (Exception var24) {
         logger.log(Level.INFO, "", (Throwable)var24);
      } finally {
         CommonUtil.closeSilently(truststoreOutputStream);
      }
   }

   public static void copyCacertsCertificate(File scrFile, File destFile, String appendToAliasName) {
      InputStream newJREIs = null;
      InputStream oldJREIs = null;

      try {
         KeyStore oldJREStore = KeyStore.getInstance("JKS");
         KeyStore newJREStore = KeyStore.getInstance("JKS");
         char[] oldJreCacertPass = getTrustStorePwd().toCharArray();
         char[] newJreCacertPass = "changeit".toCharArray();
         newJREIs = new FileInputStream(destFile);
         newJREStore.load(newJREIs, newJreCacertPass);
         ArrayList newJreCacertsAlias = new ArrayList();
         Enumeration newJreEnum = newJREStore.aliases();

         while (newJreEnum.hasMoreElements()) {
            String alias = (String)newJreEnum.nextElement();
            newJreCacertsAlias.add(alias);
         }

         oldJREIs = new FileInputStream(scrFile);
         oldJREStore.load(oldJREIs, oldJreCacertPass);
         ArrayList modifiedCacertsAlias = new ArrayList();
         Enumeration oldJrecertenum = oldJREStore.aliases();

         while (oldJrecertenum.hasMoreElements()) {
            String alias = (String)oldJrecertenum.nextElement();
            String tempAlias = alias;
            if (appendToAliasName != null && !appendToAliasName.isEmpty() && !alias.contains(appendToAliasName)) {
               tempAlias = alias + appendToAliasName;
            }

            if (!newJreCacertsAlias.contains(tempAlias)) {
               modifiedCacertsAlias.add(alias);
               Certificate cer = oldJREStore.getCertificate(alias);
               newJREStore.setCertificateEntry(alias, cer);
            }
         }

         logger.log(Level.INFO, "Modified cacerts : " + modifiedCacertsAlias);
         if (modifiedCacertsAlias.size() > 0) {
            try (FileOutputStream fos = new FileOutputStream(destFile)) {
               newJREStore.store(fos, newJreCacertPass);
            } catch (Exception var42) {
               logger.log(Level.SEVERE, "Exception while restoring a file :" + var42.getMessage());
            }
         }
      } catch (Exception var43) {
         logger.log(Level.INFO, "Exception while copying trustStore", (Throwable)var43);
      } finally {
         try {
            newJREIs.close();
            oldJREIs.close();
         } catch (IOException var38) {
            logger.log(Level.INFO, "Exception while closing inputStreams", (Throwable)var38);
         }
      }
   }

   public static synchronized String executeTrustStoreCommand(String command) {
      String result = "";

      try {
         logger.log(Level.INFO, "Command : " + command);
         BufferedReader br = null;
         BufferedReader br1 = null;
         Runtime rt = Runtime.getRuntime();
         Process proc = rt.exec(command);
         if (System.getProperty("user.language").equals("ja")) {
            br = new BufferedReader(new InputStreamReader(proc.getInputStream(), "Shift_JIS"));
            br1 = new BufferedReader(new InputStreamReader(proc.getErrorStream(), "Shift_JIS"));
         } else {
            br = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            br1 = new BufferedReader(new InputStreamReader(proc.getErrorStream()));
         }

         proc.waitFor();

         for (String str = br.readLine(); str != null; str = br.readLine()) {
            result = result + str + "\n";
         }

         for (String var10 = br1.readLine(); var10 != null; var10 = br1.readLine()) {
            result = result + var10;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return result;
   }
}
