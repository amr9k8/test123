package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.openldap;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NativeErrorHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OpenLDAPHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private String user;

   public native String domainAuthenticate(String var1, String var2, String var3, String var4, String var5, String var6, boolean var7);

   public static native String getUserAccount(String var0, String var1, String var2, String var3, String var4, String var5, String var6, String var7);

   public native String resetPassword(String var1, String var2, String var3, String var4, String var5, String var6, String var7, String var8, boolean var9);

   public native String changePassword(String var1, String var2, String var3, String var4, String var5, String var6, String var7, String var8, boolean var9);

   public native String userAuthenticate(String var1, String var2, String var3, String var4, String var5);

   private String getConnection() throws Exception {
      return this.domainAuthenticate(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         this.host.optBoolean("CHECK_PWD_MODIFY_EXT")
      );
   }

   private void openConnection(JSONObject host) throws Exception {
      this.host = host;
      String err = this.getConnection();
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.openldap");
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.host_error");
         } else {
            this.status.put("eSTATUS", errorCode);
         }

         throw new OpenLDAPException(this.status.getString("eSTATUS"));
      }
   }

   private void closeConnection() {
      logger.log(Level.INFO, "OpenLDAP connection closed.");
   }

   private boolean loadUserInformation(String username) throws Exception {
      this.user = null;
      String userData = null;
      String appAttribName = this.host.optBoolean("IS_AUTO_LINKING_ENABLED")
         ? IDMAttributeHandler.getMappedAttributeforApp((Long)this.host.get("APP_CONFIG_ID"))
         : "default";
      logger.log(Level.INFO, "Mapped Attribute for Open LDAP Server is {0}", appAttribName);
      userData = getUserAccount(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         username,
         appAttribName
      );
      logger.log(Level.INFO, "User Status returned from Open LDAP Server is {0}", userData);
      if (userData != null) {
         if (userData.equalsIgnoreCase("user_not_found")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.user_not_found");
         } else {
            if (!userData.equalsIgnoreCase("multiple_accounts_matched")) {
               this.user = userData;
               return true;
            }

            this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.multiple_account_match");
         }
      } else {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.user_not_found");
      }

      throw new OpenLDAPException(this.status.getString("eSTATUS"));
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
      JSONObject hostDetails = this.getHostInfo(details);
      hostDetails.put("CHECK_PWD_MODIFY_EXT", details.optBoolean("LDAP_EXT_PWD_MODIFY"));
      this.openConnection(hostDetails);
      return true;
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      try {
         this.openConnection(details);
         if (this.loadUserInformation(details.getString("END_USER_NAME"))) {
            details.put("END_USER_DN", this.user);
         }

         String encryptMethod = details.optString("PASSWORD_HASH_METHOD", "MD5");
         String newPassword = this.host.optString("NEW_PASSWORD", null);
         boolean isLdapExtPwdModify = details.optBoolean("LDAP_EXT_PWD_MODIFY");
         if (!isLdapExtPwdModify) {
            if (encryptMethod.equalsIgnoreCase("MD5")) {
               newPassword = "{MD5}" + AuthUtil.getEncryptedPassword(newPassword, "", "MD5");
            } else if (encryptMethod.equalsIgnoreCase("SSHA")) {
               newPassword = "{SSHA}" + AuthUtil.getEncryptedPassword(newPassword, String.valueOf(System.currentTimeMillis()), "SHA-1");
            }
         }

         String err = this.resetPassword(
            this.host.getString("HOST_NAME"),
            this.host.getString("USER_NAME"),
            this.host.getString("PASSWORD"),
            this.host.getString("DOMAIN_NAME"),
            String.valueOf(this.host.get("LDAP_PORT")),
            String.valueOf(this.host.get("SSL_PORT")),
            details.getString("END_USER_DN"),
            newPassword,
            isLdapExtPwdModify
         );
         if (!err.equals("0")) {
            String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.openldap");
            if (err.equals(errorCode)) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.password_reset_failure");
            } else {
               this.status.put("eSTATUS", errorCode);
            }
         } else {
            logger.log(Level.INFO, "Password Reset in OpenLDAP Server for the user: {0} is done", details.getString("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.openldap.password_reset_success");
         }
      } catch (OpenLDAPException var7) {
         if (var7.getMessage().equals("idm.nonad.pwdsync.openldap.user_password_invalid")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.server_outdated");
         } else {
            this.status.put("eSTATUS", var7.getMessage());
         }
      }
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.openConnection(details);
      if (this.loadUserInformation(details.getString("END_USER_NAME"))) {
         details.put("END_USER_DN", this.user);
      }

      String encryptMethod = details.optString("PASSWORD_HASH_METHOD", "MD5");
      String newPassword = this.host.optString("NEW_PASSWORD", null);
      boolean isLdapExtPwdModify = details.optBoolean("LDAP_EXT_PWD_MODIFY");
      if (!isLdapExtPwdModify) {
         if (encryptMethod.equalsIgnoreCase("MD5")) {
            newPassword = "{MD5}" + AuthUtil.getEncryptedPassword(newPassword, "", "MD5");
         } else if (encryptMethod.equalsIgnoreCase("SSHA")) {
            newPassword = "{SSHA}" + AuthUtil.getEncryptedPassword(newPassword, String.valueOf(System.currentTimeMillis()), "SHA-1");
         }
      }

      String err = this.changePassword(
         this.host.getString("HOST_NAME"),
         this.host.getString("USER_NAME"),
         this.host.getString("PASSWORD"),
         this.host.getString("DOMAIN_NAME"),
         String.valueOf(this.host.get("LDAP_PORT")),
         String.valueOf(this.host.get("SSL_PORT")),
         details.getString("END_USER_DN"),
         newPassword,
         isLdapExtPwdModify
      );
      if (!err.equals("0")) {
         String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.openldap");
         if (err.equals(errorCode)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.password_change_failure");
         } else {
            this.status.put("eSTATUS", errorCode);
         }
      } else {
         logger.log(Level.INFO, "Password Change in OpenLDAP Server for the user: {0} is done", details.getString("END_USER_NAME"));
         this.status.put("sSTATUS", "idm.nonad.pwdsync.openldap.password_change_success");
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
         details.put("USER_NAME", username);
         details.put("USER_DN", this.user);
         details.put("PASSWORD", password);
         String err = this.userAuthenticate(
            this.host.getString("HOST_NAME"),
            String.valueOf(this.host.get("LDAP_PORT")),
            String.valueOf(this.host.get("SSL_PORT")),
            details.getString("USER_DN"),
            details.getString("PASSWORD")
         );
         if (!err.equals("0")) {
            String errorCode = NativeErrorHandler.findNonADNativeError(err, "idm.native.error.openldap");
            if (err.equals(errorCode)) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.openldap.connect_error");
            } else {
               this.status.put("eSTATUS", errorCode);
            }

            throw new OpenLDAPException(this.status.getString("eSTATUS"));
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
