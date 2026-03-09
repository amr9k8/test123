package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.hp;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.UnknownHostException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.AuthenticationException;
import javax.naming.CommunicationException;
import javax.naming.NameNotFoundException;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

public class HPUXAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host;
   private JSONObject status;
   private DirContext connection = null;
   private String user;

   public HPUXAuthentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      this.openConnection(this.getHostInfo(details));
      this.connection.close();
      this.connection = null;
      logger.log(Level.INFO, "HPUX connection closed.");
      return true;
   }

   private DirContext getConnection() throws Exception {
      Hashtable env = new Hashtable();
      InitialDirContext ctx = null;
      env.put("java.naming.factory.initial", "com.sun.jndi.ldap.LdapCtxFactory");
      env.put("java.naming.security.authentication", "simple");
      String port_type = this.host.getBoolean("ENABLE_LDAP_SSL") ? "ldaps" : "ldap";
      String systemname = port_type + "://" + this.host.getString("HOST_NAME") + ":" + this.host.get("PORT_NO");
      env.put("java.naming.provider.url", systemname);
      env.put("java.naming.security.principal", this.host.getString("USER_NAME"));
      env.put("java.naming.security.credentials", this.host.getString("PASSWORD"));
      ctx = new InitialDirContext(env);
      ctx.lookup(this.host.getString("DOMAIN_NAME"));
      logger.log(Level.INFO, "HPUX connection established, URL: {0}", systemname);
      return ctx;
   }

   private void installCertificateToKeyStore() throws Exception {
      String hostname = this.host.getString("HOST_NAME");
      int port = this.host.getInt("PORT_NO");
      char SEP = File.separatorChar;
      char[] passphrase = "changeit".toCharArray();
      File dir = new File(System.getProperty("java.home") + SEP + "lib" + SEP + "security");
      File file = new File(dir, "jssecacerts");
      if (!file.isFile()) {
         file = new File(dir, "cacerts");
      }

      logger.log(Level.INFO, "Loading KeyStore {0} ...", file);
      InputStream in = new FileInputStream(file);
      KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
      ks.load(in, passphrase);
      in.close();
      SSLContext context = SSLContext.getInstance("TLS");
      TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(ks);
      X509TrustManager defaultTrustManager = (X509TrustManager)tmf.getTrustManagers()[0];
      SavingTrustManager tm = new SavingTrustManager(defaultTrustManager);
      context.init(null, new TrustManager[]{tm}, null);
      SSLSocketFactory factory = context.getSocketFactory();
      logger.log(Level.INFO, "Opening connection to {0} : {1}...", new Object[]{hostname, port});

      try {
         logger.log(Level.INFO, "Starting SSL handshake...");
         SSLSocket socket = (SSLSocket)factory.createSocket(hostname, port);
         socket.setSoTimeout(10000);
         socket.startHandshake();
         socket.close();
         logger.log(Level.INFO, "No errors, certificate is already trusted");
      } catch (Exception var20) {
         logger.log(Level.INFO, "SSL handshake failed. {0} ", var20.getMessage());
      }

      X509Certificate[] chain = tm.chain;
      if (chain == null) {
         logger.log(Level.INFO, "Unable to obtain server certificate chain.");
         throw new HPUXException(ADSErrorHandler.getFormattedError("00010"));
      } else {
         logger.log(Level.INFO, "Server sent {0} certificate(s):", chain.length);

         for (int i = 0; i < chain.length; i++) {
            X509Certificate cert = chain[i];
            int index = i + 1;
            logger.log(Level.INFO, "{0} Subject {1}", new Object[]{index, cert.getSubjectDN()});
            logger.log(Level.INFO, " Issuer  {0}", cert.getIssuerDN());
            String alias = hostname + "-" + (i + 1);
            ks.setCertificateEntry(alias, cert);
            OutputStream out = new FileOutputStream(file.getPath());
            ks.store(out, passphrase);
            out.close();
            logger.log(Level.INFO, "Added certificate to keystore {0} using alias '{1}'", new Object[]{file.getPath(), alias});
         }
      }
   }

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.host = host;
         String port_type = host.getBoolean("ENABLE_LDAP_SSL") ? "ldaps" : "ldap";
         if (port_type.equalsIgnoreCase("LDAPS")) {
            try {
               this.connection = this.getConnection();
            } catch (Exception var6) {
               this.installCertificateToKeyStore();

               try {
                  this.connection = this.getConnection();
               } catch (Exception var5) {
                  throw new HPUXException(ADSErrorHandler.getFormattedError("00011"));
               }
            }
         } else {
            this.connection = this.getConnection();
         }

         return;
      } catch (HPUXException var7) {
         this.status.put("eSTATUS", var7.getMessage());
      } catch (UnknownHostException var8) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00012"));
      } catch (NumberFormatException var9) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00018"));
      } catch (CommunicationException var10) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00012"));
      } catch (AuthenticationException var11) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00013"));
         if (var11.getMessage().contains("49")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.hpux.user_password_invalid");
         }
      } catch (NameNotFoundException var12) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00006"));
      } catch (Exception var13) {
         logger.log(Level.INFO, "Problem while connecting HPUX system. {0} ", var13.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }

      throw new HPUXException(this.status.getString("eSTATUS"));
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("HOST_NAME", details.getString("HOST_NAME"));
      this.host.put("USER_NAME", details.getString("USER_NAME"));
      this.host.put("PASSWORD", details.getString("PASSWORD"));
      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.getString(pName));
         }
      } else {
         this.host.put("DOMAIN_NAME", details.getString("DOMAIN_NAME"));
         this.host.put("PORT_NO", String.valueOf(details.get("PORT_NO")));
         this.host.put("ENABLE_LDAP_SSL", details.getBoolean("ENABLE_LDAP_SSL"));
      }

      return this.host;
   }
}
