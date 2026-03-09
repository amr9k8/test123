package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.dir389;

import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.net.UnknownHostException;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.AuthenticationException;
import javax.naming.CommunicationException;
import javax.naming.NameNotFoundException;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import org.json.JSONObject;

public class Dir389Authentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host;
   private JSONObject status;
   private DirContext connection = null;

   public Dir389Authentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      this.openConnection(this.getHostInfo(details));
      this.connection.close();
      this.connection = null;
      logger.log(Level.INFO, "Dir389 connection closed.");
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
      logger.log(Level.INFO, "Dir389 connection established, URL:{0}", systemname);
      return ctx;
   }

   public DirContext openConnection(JSONObject host) throws Exception {
      try {
         this.host = host;
         String port_type = host.getBoolean("ENABLE_LDAP_SSL") ? "ldaps" : "ldap";
         if (port_type.equalsIgnoreCase("LDAPS")) {
            try {
               this.connection = this.getConnection();
            } catch (Exception var6) {
               TrustStoreUtil.installCertificateToTrustStore(host.optString("HOST_NAME", null), Integer.parseInt(host.optString("PORT_NO", null)));

               try {
                  this.connection = this.getConnection();
               } catch (Exception var5) {
                  throw new Dir389Exception(ADSErrorHandler.getFormattedError("00011"));
               }
            }
         } else {
            this.connection = this.getConnection();
         }

         return this.connection;
      } catch (Dir389Exception var7) {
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
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.user_password_invalid");
         }
      } catch (NameNotFoundException var12) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00006"));
      } catch (Exception var13) {
         String message = var13.getMessage();
         if (message.contains("Exceed password retry limit")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.user_account_locked");
         } else if (message.contains("Account inactivated")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.user_account_inactivated");
         } else if (message.contains("48")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.user_credential_invalid");
         } else if (message.contains("34")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.user_dn_wrong");
         } else {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
         }

         logger.log(Level.INFO, "Problem while connecting Dir389 system. [{0}]", message);
      }

      throw new Dir389Exception(this.status.getString("eSTATUS"));
   }

   public JSONObject getHostInfo(JSONObject details) throws Exception {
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
         this.host.put("ENABLE_LDAP_SSL", details.get("ENABLE_LDAP_SSL").toString());
      }

      return this.host;
   }
}
