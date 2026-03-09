package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db;

import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;
import oracle.jdbc.OracleConnection;
import org.json.JSONObject;

public class OracleDBHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject status;
   private OracleConnection oracleConnection = null;
   private OracleDBAuthentication oracleDBAuthentication = null;
   private static final String CHANGE_PWD_ACTION = "changePassword";
   private static final String RESET_PWD_ACTION = "resetPassword";

   public OracleDBHandler() {
      this.status = new JSONObject();
      this.oracleDBAuthentication = new OracleDBAuthentication();
   }

   public void updatePassword(JSONObject details, String operation) throws Exception {
      Statement st = null;

      try {
         this.oracleConnection = this.oracleDBAuthentication.getOracleDBConnection(details);
         this.oracleConnection.setAutoCommit(false);
         String username = ((String)details.get("END_USER_NAME")).toUpperCase();
         String newPassword = (String)details.get("NEW_PASSWORD");
         String changeQuery = "alter user \"" + username + "\" identified by \"" + newPassword + "\"";
         st = this.oracleConnection.createStatement();
         if (st.executeUpdate(changeQuery) == 0) {
            this.oracleConnection.commit();
            logger.log(Level.INFO, "Password " + operation + " in Oracle DB for the user: {0} has done", (String)details.get("END_USER_NAME"));
            if (operation.equals("changePassword")) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_db.password_change_success");
            } else if (operation.equals("resetPassword")) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_db.password_reset_success");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.change_internal_error");
         }

         st.close();
      } catch (SQLException var17) {
         if (var17.getMessage().contains("ORA-01918")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.user_not_found");
         } else if (var17.getMessage().contains("ORA-00922")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.password_complexity_mismatch");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.change_internal_error");
         }
      } catch (Exception var18) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.change_internal_error");
      } finally {
         this.oracleDBAuthentication.closeConnection(this.oracleConnection);

         try {
            if (st != null) {
               st.close();
            }
         } catch (Exception var16) {
            logger.log(Level.SEVERE, "Exception :: ", (Throwable)var16);
         }
      }
   }

   @Override
   public void resetPassword(JSONObject details) {
      try {
         this.updatePassword(details, "resetPassword");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at oracle reset password :: ", (Throwable)var3);
      }
   }

   @Override
   public void changePassword(JSONObject details) {
      try {
         this.updatePassword(details, "changePassword");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at oracle change password :: ", (Throwable)var3);
      }
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      PreparedStatement preStatement = null;
      Statement st = null;
      ResultSet result = null;

      try {
         this.oracleConnection = this.oracleDBAuthentication.getOracleDBConnection(details);
         String username = ((String)details.get("END_USER_NAME")).toUpperCase();
         preStatement = this.oracleConnection.prepareStatement("select account_status from sys.dba_users where username=?");
         preStatement.setString(1, username);
         result = preStatement.executeQuery();
         if (result.next()) {
            if ("OPEN".equals(result.getString("ACCOUNT_STATUS").toUpperCase())) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.account_not_locked");
            } else {
               String unlockQuery = "alter user \"" + username + "\"  account unlock";
               st = this.oracleConnection.createStatement();
               if (st.executeUpdate(unlockQuery) == 0) {
                  this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_db.account_unlock_success");
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.account_unlock_failed");
               }
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.user_not_found");
         }

         preStatement.close();
      } catch (Exception var15) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.unlock.internal_error");
      } finally {
         try {
            if (st != null) {
               st.close();
            }

            if (preStatement != null) {
               preStatement.close();
            }

            if (result != null) {
               result.close();
            }

            this.oracleDBAuthentication.closeConnection(this.oracleConnection);
         } catch (Exception var14) {
            logger.log(Level.SEVERE, "Exception :: ", (Throwable)var14);
         }
      }
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      PreparedStatement preStatement = null;
      Statement st = null;
      ResultSet result = null;
      JSONObject adminDetails = new JSONObject(details.toString());
      OracleConnection endUserConnection = null;

      boolean var29;
      try {
         String username = ((String)details.get("USER_NAME")).toUpperCase();
         adminDetails.put("USER_NAME", (String)details.get("ADMIN_USER_NAME"));
         adminDetails.put("PASSWORD", (String)details.get("ADMIN_PASSWORD"));
         this.oracleConnection = this.oracleDBAuthentication.getOracleDBConnection(adminDetails);
         preStatement = this.oracleConnection.prepareStatement("SELECT * FROM dba_users WHERE username = ?");
         preStatement.setString(1, username);
         result = preStatement.executeQuery();
         if (!result.next()) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.user_not_found");
            return false;
         }

         preStatement = this.oracleConnection.prepareStatement("select granted_role priv from dba_role_privs where grantee=? and granted_role ='CONNECT'");
         preStatement.setString(1, username);
         result = preStatement.executeQuery();
         this.oracleConnection.setAutoCommit(false);
         if (result.next()) {
            try {
               endUserConnection = this.oracleDBAuthentication.getOracleDBConnection(details);
               details.put("USER_NAME", username);
               return true;
            } catch (Exception var24) {
               this.status.put("eSTATUS", var24.getMessage());
               return false;
            }
         }

         String grant = "grant connect to " + username;
         st = this.oracleConnection.createStatement();
         if (st.executeUpdate(grant) != 0) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.invalid_credential_user");
            return false;
         }

         try {
            endUserConnection = this.oracleDBAuthentication.getOracleDBConnection(details);
            String revoke = "revoke connect from " + username;
            st = this.oracleConnection.createStatement();
            if (st.executeUpdate(revoke) == 0) {
               this.oracleConnection.commit();
            }

            details.put("USER_NAME", username);
            var29 = true;
         } catch (Exception var25) {
            String revoke = "revoke connect from " + username;
            st = this.oracleConnection.createStatement();
            if (st.executeUpdate(revoke) == 0) {
               this.oracleConnection.commit();
            }

            this.status.put("eSTATUS", var25.getMessage());
            return false;
         }
      } catch (Exception var26) {
         this.status.put("eSTATUS", var26.getMessage());
         logger.log(Level.SEVERE, "Problem while connecting Oracle domain. {0} ", var26.getMessage());
         return false;
      } finally {
         try {
            this.oracleDBAuthentication.closeConnection(this.oracleConnection);
            this.oracleDBAuthentication.closeConnection(endUserConnection);
            if (st != null) {
               st.close();
            }

            if (preStatement != null) {
               preStatement.close();
            }

            if (this.status.has("eSTATUS")) {
               throw new OracleDBException((String)this.status.get("eSTATUS"));
            }

            if (result != null) {
               result.close();
            }
         } catch (Exception var23) {
            logger.log(Level.SEVERE, "Exception :: ", (Throwable)var23);
            throw new OracleDBException((String)this.status.get("eSTATUS"));
         }
      }

      return var29;
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS") + "_message");
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS") + "_message");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
