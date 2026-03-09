package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.adlds;

import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NativeErrorHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import org.json.JSONObject;

public class ADLDSHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private String user;
   private String objectClass;

   public native String domainAuthenticate(String var1, String var2, String var3, String var4, String var5, String var6, boolean var7);

   public static native JSONObject getUserAccount(
      String var0, String var1, String var2, String var3, String var4, String var5, String var6, boolean var7, String var8
   );

   public native String resetPassword(String var1, String var2, String var3, String var4, String var5, String var6, String var7, String var8, JSONObject var9);

   public native String changePassword(String var1, String var2, String var3, String var4, String var5, String var6, String var7, String var8, JSONObject var9);

   public native String unlockUserAccount(String var1, String var2, String var3, String var4, String var5, String var6, String var7, JSONObject var8);

   public native String userAuthenticate(String var1, String var2, String var3, String var4, String var5);

   public static boolean isValidDN(String name) {
      try {
         new LdapName(name);
         return true;
      } catch (InvalidNameException var2) {
         logger.log(Level.INFO, "{0} is not valid DN", name);
         return false;
      }
   }

   private String getConnection() throws Exception {
      boolean isDN = isValidDN(this.host.getString("USER_NAME"));
      return this.domainAuthenticate(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         isDN
      );
   }

   private void openConnection(JSONObject host) throws Exception {
      this.host = host;
      String err = this.getConnection();
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.adlds");
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.host_error");
         } else {
            this.status.put("eSTATUS", errorCode);
         }

         throw new ADLDSException(this.status.getString("eSTATUS"));
      }
   }

   private void closeConnection() {
      logger.log(Level.INFO, "AD LDS connection closed.");
   }

   private boolean loadUserInformation(String username) throws Exception {
      this.user = null;
      this.objectClass = null;
      logger.log(Level.INFO, "Mapped Attribute for AD LDS Server is::{0} ", this.host.getString("MAPPED_APP_ATTRIBUTE"));
      boolean isDN = isValidDN(this.host.getString("USER_NAME"));
      JSONObject obj = getUserAccount(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         username,
         isDN,
         this.host.getString("MAPPED_APP_ATTRIBUTE")
      );
      logger.log(Level.INFO, "User Status returned from ADLDS Server is {0}", obj);
      if (obj != null) {
         if (obj.has("errorCode")) {
            String errorCode = obj.optString("errorCode", null);
            if (errorCode.equalsIgnoreCase("user_not_found")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.user_not_found");
            } else if (errorCode.equalsIgnoreCase("multiple_accounts_matched")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.multiple_account_match");
            }
         } else {
            if (obj.has("distinguishedName")) {
               this.user = obj.optString("distinguishedName", null);
               this.objectClass = obj.optString("objectClass", null);
               return true;
            }

            this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.user_not_found");
         }
      } else {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.connect_error");
      }

      throw new ADLDSException(this.status.getString("eSTATUS"));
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
         this.host.put("LDAP_PORT", String.valueOf(details.get("LDAP_PORT")));
         this.host.put("SSL_PORT", String.valueOf(details.get("SSL_PORT")));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      this.openConnection(this.getHostInfo(details));
      return true;
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.openConnection(details);
      if (this.loadUserInformation(details.getString("END_USER_NAME"))) {
         details.put("END_USER_DN", this.user);
      }

      boolean isDN = isValidDN(this.host.getString("USER_NAME"));
      JSONObject props = new JSONObject();
      props.put("objectClass", this.objectClass);
      props.put("isDN", isDN);
      String err = this.resetPassword(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         details.getString("END_USER_DN"),
         this.host.getString("NEW_PASSWORD"),
         props
      );
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.adlds");
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.password_reset_failure");
         } else {
            this.status.put("eSTATUS", errorCode);
         }
      } else {
         logger.log(Level.INFO, "Password Reset in AD LDS Server for the user: {0} is done", details.getString("END_USER_NAME"));
         this.status.put("sSTATUS", "idm.nonad.pwdsync.adlds.password_reset_success");
      }
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.openConnection(details);
      if (this.loadUserInformation(details.getString("END_USER_NAME"))) {
         details.put("END_USER_DN", this.user);
      }

      boolean isDN = isValidDN(this.host.getString("USER_NAME"));
      JSONObject props = new JSONObject();
      props.put("objectClass", this.objectClass);
      props.put("isDN", isDN);
      String err = this.changePassword(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         details.getString("END_USER_DN"),
         this.host.getString("NEW_PASSWORD"),
         props
      );
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.adlds");
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.password_reset_failure");
         } else {
            this.status.put("eSTATUS", errorCode);
         }
      } else {
         logger.log(Level.INFO, "Password Change in AD LDS Server for the user: {0} is done", details.getString("END_USER_NAME"));
         this.status.put("sSTATUS", "idm.nonad.pwdsync.adlds.password_change_success");
      }
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      this.openConnection(details);
      if (this.loadUserInformation(details.getString("END_USER_NAME"))) {
         details.put("END_USER_DN", this.user);
      }

      boolean isDN = isValidDN(this.host.getString("USER_NAME"));
      JSONObject props = new JSONObject();
      props.put("objectClass", this.objectClass);
      props.put("isDN", isDN);
      String err = this.unlockUserAccount(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         details.getString("END_USER_DN"),
         props
      );
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.adlds");
         logger.log(Level.INFO, "Account Unlock failed {0}", errorCode);
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.account_unlock_failure");
         } else {
            this.status.put("eSTATUS", errorCode);
         }
      } else {
         logger.log(Level.INFO, "Account Unlock in AD LDS system for the user: {0} is done", details.getString("END_USER_NAME"));
         this.status.put("sSTATUS", "idm.nonad.pwdsync.adlds.account_unlock_success");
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
      this.openConnection(details);
      if (this.loadUserInformation(username)) {
         details.put("USER_DN", this.user);
         details.put("USER_NAME", username);
         details.put("PASSWORD", password);
         String err = this.userAuthenticate(
            this.host.getString("HOST_NAME"),
            String.valueOf(this.host.get("LDAP_PORT")),
            String.valueOf(this.host.get("SSL_PORT")),
            details.getString("USER_DN"),
            details.getString("PASSWORD")
         );
         if (!err.equals("0")) {
            String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.adlds");
            if (err.equals(errorCode)) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.adlds.connect_error");
            } else {
               this.status.put("eSTATUS", errorCode);
            }

            throw new ADLDSException(this.status.getString("eSTATUS"));
         } else {
            return true;
         }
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

   static {
      System.loadLibrary("passwordSync");
   }
}
