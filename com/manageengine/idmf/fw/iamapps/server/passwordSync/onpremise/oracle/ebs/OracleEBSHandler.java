package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.ebs;

import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db.OracleDBAuthentication;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db.OracleDBException;
import java.sql.CallableStatement;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import oracle.jdbc.OracleConnection;
import org.json.JSONObject;

public class OracleEBSHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject status;
   private OracleConnection oracleConnection;
   private OracleDBAuthentication oracleauth = null;
   private static final String CHANGE_PWD_ACTION = "changePassword";
   private static final String RESET_PWD_ACTION = "resetPassword";

   public OracleEBSHandler() {
      this.status = new JSONObject();
      this.oracleauth = new OracleDBAuthentication();
   }

   public void updatePassword(JSONObject details, String operation) throws Exception {
      try {
         this.oracleConnection = this.oracleauth.getOracleDBConnection(details);
         String username = ((String)details.get("END_USER_NAME")).toUpperCase();
         String newPassword = (String)details.get("NEW_PASSWORD");
         String customPkgForCP = details.optString("ORCL_CUSTOM_PKG_FOR_CP", null);
         logger.log(Level.INFO, "CUSTOMPKG:::" + customPkgForCP);
         if (StrUtil.isEmpty(customPkgForCP)) {
            customPkgForCP = "apps.FND_USER_PKG.changePassword";
         }

         String call = "declare x BOOLEAN; y varchar2(2); begin x := "
            + customPkgForCP
            + "(?,?); if x !=TRUE then y := 'N'; else y :='Y'; end if; ? := y; end;";
         logger.log(Level.INFO, "Package call method::" + call);
         CallableStatement cstmt = this.oracleConnection.prepareCall(call);
         cstmt.registerOutParameter(3, 12);
         cstmt.setString(1, username.toUpperCase());
         cstmt.setString(2, newPassword);
         cstmt.executeUpdate();
         if (cstmt.getString(3).equalsIgnoreCase("Y")) {
            logger.log(Level.INFO, "Password " + operation + " in Oracle ebs for the user: {0} has done", (String)details.get("END_USER_NAME"));
            if (operation.equals("changePassword")) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_ebs.password_change_success");
            } else if (operation.equals("resetPassword")) {
               this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_ebs.password_reset_success");
            }
         } else {
            logger.log(Level.INFO, "Password " + operation + " in Oracle ebs for the user: {0} has failed", (String)details.get("END_USER_NAME"));
            if (operation.equals("changePassword")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.password_change_failure");
            } else if (operation.equals("resetPassword")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.password_reset_failure");
            }
         }

         cstmt.close();
      } catch (SQLException var12) {
         if (var12.getMessage().contains("ORA-01918")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.user_not_found");
         } else if (var12.getMessage().contains("ORA-00922")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.password_complexity_mismatch");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.reset_internal_error");
         }

         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
         this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.reset_internal_error");
      } finally {
         this.oracleauth.closeConnection(this.oracleConnection);
      }
   }

   @Override
   public void resetPassword(JSONObject details) {
      try {
         this.updatePassword(details, "resetPassword");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in oracle EBS reset password  :: ", (Throwable)var3);
      }
   }

   @Override
   public void changePassword(JSONObject details) {
      try {
         this.updatePassword(details, "changePassword");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in oracle EBS change password  :: ", (Throwable)var3);
      }
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      JSONObject adminDetails = new JSONObject(details.toString());

      boolean var7;
      try {
         adminDetails.put("USER_NAME", (String)details.get("ADMIN_USER_NAME"));
         adminDetails.put("PASSWORD", (String)details.get("ADMIN_PASSWORD"));
         String username = ((String)details.get("USER_NAME")).toUpperCase();
         String password = (String)details.get("PASSWORD");
         this.oracleConnection = this.oracleauth.getOracleDBConnection(adminDetails);
         if (username.equals("") || password.equals("")) {
            throw new OracleDBException((String)this.status.get("eSTATUS"));
         }

         String call = "declare x BOOLEAN; y varchar2(2);begin  y:= apps.fnd_web_sec.validate_login(?,?); ? := y;end;";
         CallableStatement cstmt = this.oracleConnection.prepareCall(call);
         cstmt.registerOutParameter(3, 12);
         cstmt.setString(1, username.toUpperCase());
         cstmt.setString(2, password);
         cstmt.executeUpdate();
         if (!cstmt.getString(3).equalsIgnoreCase("Y")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.invalid_credential");
            cstmt.close();
            throw new OracleDBException((String)this.status.get("eSTATUS"));
         }

         this.status.put("sSTATUS", "idm.nonad.pwdsync.oracle_ebs.acc_linked");
         var7 = true;
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var11);
         this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.invalid_credential");
         throw new OracleDBException((String)this.status.get("eSTATUS"));
      } finally {
         this.oracleauth.closeConnection(this.oracleConnection);
      }

      return var7;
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

   @Override
   public JSONObject getUserDetails(JSONObject details) throws Exception {
      return null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
