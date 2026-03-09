package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.hp;

import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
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
import javax.naming.NamingEnumeration;
import javax.naming.directory.Attribute;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.ModificationItem;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

public class HPUXHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host;
   private JSONObject status;
   private DirContext connection;
   private String user;
   HPUXAuthentication hpauth = new HPUXAuthentication();

   public HPUXHandler() {
      this.connection = null;
      this.host = null;
      this.status = new JSONObject();
   }

   private DirContext getConnection() throws Exception {
      Hashtable env = new Hashtable();
      InitialDirContext ctx = null;
      env.put("java.naming.factory.initial", "com.sun.jndi.ldap.LdapCtxFactory");
      env.put("java.naming.security.authentication", "simple");
      String port_type = Boolean.valueOf(this.host.optString("ENABLE_LDAP_SSL", "false")) ? "ldaps" : "ldap";
      String systemname = port_type + "://" + this.host.getString("HOST_NAME") + ":" + this.host.get("PORT_NO");
      env.put("java.naming.provider.url", systemname);
      env.put("java.naming.security.principal", this.host.getString("USER_NAME"));
      env.put("java.naming.security.credentials", this.host.getString("PASSWORD"));
      ctx = new InitialDirContext(env);
      ctx.lookup(this.host.getString("DOMAIN_NAME"));
      logger.log(Level.INFO, "HPUX connection established, URL:{0}", systemname);
      return ctx;
   }

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.host = host;
         String port_type = Boolean.valueOf(host.optString("ENABLE_LDAP_SSL", "false")) ? "ldaps" : "ldap";
         if (port_type.equalsIgnoreCase("LDAPS")) {
            try {
               this.connection = this.getConnection();
            } catch (Exception var6) {
               this.installCertificateToKeyStore();

               try {
                  this.connection = this.getConnection();
               } catch (Exception var5) {
                  throw new HPUXException("idm.nonad.pwdsync.hpux.certificate_installed_needed_restart");
               }
            }
         } else {
            this.connection = this.getConnection();
         }

         return;
      } catch (HPUXException var7) {
         this.status.put("eSTATUS", var7.getMessage());
      } catch (UnknownHostException var8) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.host_unreachable");
      } catch (NumberFormatException var9) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.port_invalid");
      } catch (CommunicationException var10) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.host_unreachable");
      } catch (AuthenticationException var11) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.user_not_found");
         if (var11.getMessage().contains("49")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.user_password_invalid");
         }
      } catch (NameNotFoundException var12) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.domain_name_invalid");
      } catch (Exception var13) {
         logger.log(Level.INFO, "Problem while connecting HPUX system. {0} ", var13.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.internal_error");
      }

      throw new HPUXException(this.status.getString("eSTATUS"));
   }

   private void closeConnection() {
      try {
         this.connection.close();
         this.connection = null;
         logger.log(Level.INFO, "HPUX connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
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

      logger.log(Level.INFO, "Loading KeyStore {0}...", file);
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
         throw new HPUXException("idm.nonad.pwdsync.hpux.no_certificate_installed");
      } else {
         logger.log(Level.INFO, "Server sent {0} certificate(s):", chain.length);

         for (int i = 0; i < chain.length; i++) {
            X509Certificate cert = chain[i];
            int index = i + 1;
            logger.log(Level.INFO, "{0} Subject {1}", new Object[]{index, cert.getSubjectDN()});
            logger.log(Level.INFO, "   Issuer  {0}", cert.getIssuerDN());
            String alias = hostname + "-" + (i + 1);
            ks.setCertificateEntry(alias, cert);
            OutputStream out = new FileOutputStream(file.getPath());
            ks.store(out, passphrase);
            out.close();
            logger.log(Level.INFO, "Added certificate to keystore {0} using alias '{1}'", new Object[]{file.getPath(), alias});
         }
      }
   }

   private void loadUserInformation(String username, String mappedAppAttribute) throws Exception {
      String dn = null;
      int resultCount = 0;
      logger.log(Level.INFO, "Mapped Attribute name for the provider is {0}", mappedAppAttribute);
      String MY_FILTER = mappedAppAttribute + "=" + username;
      SearchControls constraints = new SearchControls();
      constraints.setSearchScope(2);
      NamingEnumeration results = this.connection.search(this.host.getString("DOMAIN_NAME"), MY_FILTER, constraints);
      if (results != null && results.hasMore()) {
         SearchResult sr = (SearchResult)results.next();
         dn = sr.getName() + "," + this.host.getString("DOMAIN_NAME");
         resultCount++;
      }

      if (dn == null) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.user_not_found");
         throw new HPUXException("idm.nonad.pwdsync.hpux.user_not_found");
      } else if (resultCount > 1) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.multiple_accounts_matched");
         throw new HPUXException("idm.nonad.pwdsync.hpux.multiple_accounts_matched");
      } else {
         this.user = dn;
      }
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
         this.host.put("ENABLE_LDAP_SSL", details.getString("ENABLE_LDAP_SSL"));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.hpauth.authenticate(details);
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      try {
         try {
            this.openConnection(details);

            try {
               String username = details.getString("END_USER_NAME");
               String defaultAppAtrribute = details.getString("MAPPED_APP_ATTRIBUTE");
               this.loadUserInformation(username, defaultAppAtrribute);
            } catch (Exception var9) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.user_not_found");
               logger.log(Level.INFO, "Exception :: ", (Throwable)var9);
               return;
            }

            ModificationItem[] mods = new ModificationItem[1];
            Attribute mod0 = new BasicAttribute("userpassword", details.getString("NEW_PASSWORD"));
            mods[0] = new ModificationItem(2, mod0);
            this.connection.modifyAttributes(this.user, mods);
            logger.log(Level.INFO, "Password Reset in HPUX system for the user: {0} has done", details.getString("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.hpux.password_reset_success");
         } catch (HPUXException var10) {
            this.status.put("eSTATUS", var10.getMessage());
         } catch (Exception var11) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.internal_error");
         }
      } finally {
         this.closeConnection();
      }
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      try {
         try {
            this.openConnection(details);

            try {
               String username = details.getString("END_USER_NAME");
               String defaultAppAtrribute = details.getString("MAPPED_APP_ATTRIBUTE");
               this.loadUserInformation(username, defaultAppAtrribute);
            } catch (Exception var9) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.user_not_found");
               logger.log(Level.INFO, "Exception :: ", (Throwable)var9);
               return;
            }

            ModificationItem[] mods = new ModificationItem[1];
            Attribute mod0 = new BasicAttribute("userpassword", details.getString("NEW_PASSWORD"));
            mods[0] = new ModificationItem(2, mod0);
            this.connection.modifyAttributes(this.user, mods);
            logger.log(Level.INFO, "Password Reset in HPUX system for the user: {0} has done", details.getString("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.hpux.password_change_success");
         } catch (HPUXException var10) {
            this.status.put("eSTATUS", var10.getMessage());
         } catch (Exception var11) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.internal_error");
         }
      } finally {
         this.closeConnection();
      }
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      try {
         try {
            ModificationItem[] mods = new ModificationItem[1];
            this.openConnection(details);

            try {
               String username = details.getString("END_USER_NAME");
               String defaultAppAtrribute = details.getString("MAPPED_APP_ATTRIBUTE");
               this.loadUserInformation(username, defaultAppAtrribute);
            } catch (Exception var14) {
               logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
               return;
            }

            try {
               mods[0] = new ModificationItem(3, new BasicAttribute("accountUnlockTime"));
               this.connection.modifyAttributes(this.user, mods);
            } catch (Exception var13) {
               throw new HPUXException("idm.nonad.pwdsync.hpux.account_not_locked");
            }

            try {
               mods[0] = new ModificationItem(3, new BasicAttribute("passwordRetryCount"));
               this.connection.modifyAttributes(this.user, mods);
            } catch (Exception var12) {
               logger.log(Level.INFO, "Exception :: ", (Throwable)var12);
            }

            logger.log(Level.INFO, "Account unlock in HPUX system for the user: {0} has done", details.getString("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.hpux.account_unlock_success");
         } catch (HPUXException var15) {
            this.status.put("eSTATUS", var15.getMessage());
         } catch (Exception var16) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.hpux.internal_error");
         }
      } finally {
         this.closeConnection();
      }
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS") + "_message");
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS") + "_message");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      String username = details.getString("USER_NAME");
      String password = details.getString("PASSWORD");
      details.put("USER_NAME", details.getString("ADMIN_USER_NAME"));
      details.put("PASSWORD", details.getString("ADMIN_PASSWORD"));
      this.openConnection(this.getHostInfo(details));
      String defaultAppAtrribute = details.getString("MAPPED_APP_ATTRIBUTE");
      logger.log(Level.INFO, "Connecting account mapping app attribute is {0}", defaultAppAtrribute);
      this.loadUserInformation(username, defaultAppAtrribute);
      details.put("USER_NAME", this.user);
      details.put("PASSWORD", password);
      if (this.authenticate(details)) {
         details.put("USER_NAME", username);
         return true;
      } else {
         return false;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
