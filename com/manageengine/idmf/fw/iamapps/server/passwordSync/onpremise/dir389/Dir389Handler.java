package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.dir389;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.NamingEnumeration;
import javax.naming.directory.Attribute;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;
import org.json.JSONObject;

public class Dir389Handler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final String iNITCTX = "com.sun.jndi.ldap.LdapCtxFactory";
   private JSONObject host;
   private JSONObject status;
   private DirContext dir389connection;
   private String user;
   String operation;
   Dir389Authentication dir389auth = new Dir389Authentication();

   public Dir389Handler() {
      this.dir389connection = null;
      this.host = null;
      this.status = new JSONObject();
   }

   private void openConnection(JSONObject host) throws Exception {
      this.dir389connection = this.dir389auth.openConnection(host);
   }

   private void closeConnection() {
      try {
         this.dir389connection.close();
         this.dir389connection = null;
         logger.log(Level.INFO, "Dir389 connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.dir389auth.authenticate(details);
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = this.dir389auth.getHostInfo(details);
      return this.host;
   }

   private boolean loadUserInformation(JSONObject details) throws Exception {
      try {
         this.openConnection(this.getHostInfo(details));
      } catch (Dir389Exception var10) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.server_outdated");
         throw new Dir389Exception((String)this.status.get("eSTATUS"));
      } catch (Exception var11) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.internal_error");
         throw new Dir389Exception((String)this.status.get("eSTATUS"));
      }

      String dn = null;
      int resultCount = 0;
      String username = (String)details.get("END_USER_NAME");
      String mappedAppAttribute = (String)details.get("MAPPED_APP_ATTRIBUTE");
      logger.log(Level.INFO, "Mapped Attribute name for the provider is {0}", mappedAppAttribute);
      String userSearchFilter = mappedAppAttribute + "=" + username;
      SearchControls constraints = new SearchControls();
      constraints.setSearchScope(2);

      for (NamingEnumeration results = this.dir389connection.search((String)this.host.get("DOMAIN_NAME"), userSearchFilter, constraints);
         results != null && results.hasMore();
         resultCount++
      ) {
         SearchResult sr = (SearchResult)results.next();
         dn = sr.getName() + "," + (String)this.host.get("DOMAIN_NAME");
      }

      if (dn == null) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.user_not_found");
      } else {
         if (resultCount <= 1) {
            this.user = dn;
            return true;
         }

         this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.multiple_accounts_matched");
      }

      throw new Dir389Exception((String)this.status.get("eSTATUS"));
   }

   public void passwordOps(JSONObject details) throws Exception {
      try {
         if (this.loadUserInformation(details)) {
            ModificationItem[] mods = new ModificationItem[1];
            String encryptMethod = details.optString("ENCRYPT_METHOD", "MD5");
            String password = (String)details.get("NEW_PASSWORD");
            if (encryptMethod.equalsIgnoreCase("MD5")) {
               password = "{MD5}" + AuthUtil.getEncryptedPassword(password, "", "MD5");
            } else if (encryptMethod.equalsIgnoreCase("SSHA")) {
               password = "{SSHA}" + AuthUtil.getEncryptedPassword(password, String.valueOf(System.currentTimeMillis()), "SHA-1");
            }

            Attribute mod0 = new BasicAttribute("userpassword", password);
            mods[0] = new ModificationItem(2, mod0);
            this.dir389connection.modifyAttributes(this.user, mods);
            logger.log(
               Level.INFO, "Password {0} in Dir389 system for the user: {1} has done", new Object[]{this.operation, (String)details.get("END_USER_NAME")}
            );
            this.status.put("sSTATUS", "idm.nonad.pwdsync.dir389.password_" + this.operation + "_success");
         }
      } catch (Exception var9) {
         String message = var9.getMessage();
         if (message.contains("50")) {
            this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.insufficient_right_to_user");
         } else {
            this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.dir389.internal_error"));
         }

         logger.log(Level.INFO, "Problem while resetting password in Dir389 server: [{0}]", message);
      } finally {
         this.closeConnection();
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.operation = "reset";
      this.passwordOps(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.operation = "change";
      this.passwordOps(details);
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      try {
         ModificationItem[] mods = new ModificationItem[1];
         if (this.loadUserInformation(details)) {
            try {
               mods[0] = new ModificationItem(3, new BasicAttribute("accountUnlockTime"));
               this.dir389connection.modifyAttributes(this.user, mods);
               mods[0] = new ModificationItem(3, new BasicAttribute("passwordRetryCount"));
               this.dir389connection.modifyAttributes(this.user, mods);
               this.status.put("sSTATUS", "idm.nonad.pwdsync.dir389.account_unlock_success");
            } catch (Exception var10) {
               String message = var10.getMessage();
               if (message.contains("No Such Attribute")) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.account_not_locked");
               } else if (message.contains("50")) {
                  this.status.put("eSTATUS", "ads.nonad.pwdsync.dir389.insufficient_right_to_user");
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.dir389.internal_error");
               }

               logger.log(Level.INFO, "Exception :: ", (Throwable)var10);
            }

            logger.log(Level.INFO, "Account unlock in dir389 system for the user: {0} has done", (String)details.get("END_USER_NAME"));
         }
      } catch (Dir389Exception var11) {
         this.status.put("eSTATUS", this.status.optString("eSTATUS", var11.getMessage()));
      } catch (Exception var12) {
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.dir389.internal_error"));
      } finally {
         this.closeConnection();
      }
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS"));
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS"));
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      String username = (String)details.get("USER_NAME");
      String password = (String)details.get("PASSWORD");
      details.put("USER_NAME", (String)details.get("ADMIN_USER_NAME"));
      details.put("PASSWORD", (String)details.get("ADMIN_PASSWORD"));
      details.put("END_USER_NAME", username);
      if (this.loadUserInformation(details)) {
         details.put("USER_NAME", this.user);
         details.put("PASSWORD", password);
         if (this.authenticate(details)) {
            details.put("USER_NAME", username);
            return true;
         } else {
            return false;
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
}
