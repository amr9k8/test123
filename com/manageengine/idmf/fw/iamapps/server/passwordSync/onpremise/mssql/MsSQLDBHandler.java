package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.mssql;

import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.sourceforge.jtds.jdbcx.JtdsDataSource;
import org.json.JSONObject;

public class MsSQLDBHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private JtdsDataSource mssqldatasource;
   private String errorState;
   private String errorMessage;
   private int errorCode = -1;
   private Connection mssqlserverconnection = null;
   String operation;
   MsSQLDBAuthentication mssqlauth = new MsSQLDBAuthentication();

   public MsSQLDBHandler() {
      this.host = null;
      this.status = new JSONObject();
   }

   private void openConnection(JSONObject host) throws Exception {
      this.mssqlserverconnection = this.mssqlauth.openConnection(host);
   }

   private void closeConnection() throws Exception {
      try {
         this.mssqlserverconnection.close();
         logger.log(Level.INFO, "sqlserver connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Problem while closing sqlserver domain. {0} ", var2.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.internal_error");
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("HOST_NAME", details.get("HOST_NAME"));
      this.host.put("USER_NAME", details.get("USER_NAME"));
      this.host.put("PASSWORD", details.get("PASSWORD"));
      this.host.put("PROTOCOL", details.get("PROTOCOL"));
      String authType = details.getString("AUTHENTICATION_TYPE");
      this.host.put("AUTHENTICATION_TYPE", authType);
      if (authType.equalsIgnoreCase("WIN")) {
         this.host.put("DOMAIN_NAME", details.get("DOMAIN_NAME"));
      }

      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.getString(pName));
         }
      } else {
         this.host.put("PORT_NO", String.valueOf(details.get("PORT_NO")));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.mssqlauth.authenticate(details);
   }

   public void passwordOps(JSONObject details) throws Exception {
      PreparedStatement preStatement = null;
      ResultSet result = null;

      try {
         this.openConnection(this.getHostInfo(details));
         String username = details.getString("END_USER_NAME");
         String newPassword = details.getString("NEW_PASSWORD");
         String queryUserName = StringUtil.escapeSqlLikeQuery(username);
         String userCheck = "SELECT * FROM sys.syslogins WHERE loginname like N'" + StrUtil.queryEscape(queryUserName) + "'";
         preStatement = this.mssqlserverconnection.prepareStatement(userCheck);
         result = preStatement.executeQuery();
         if (result.next()) {
            String resetQuery = "ALTER LOGIN \"" + username.replace("\"", "\"\"") + "\" WITH PASSWORD = '" + StrUtil.queryEscape(newPassword) + "'";
            preStatement = this.mssqlserverconnection.prepareStatement(resetQuery);
            if (preStatement.executeUpdate() == 0) {
               logger.log(Level.INFO, "Password Reset in sqlserver Domain for the user: {0} has been done", username);
               this.status.put("sSTATUS", "idm.nonad.pwdsync.mssql.password_" + this.operation + "_success");
            } else {
               logger.log(Level.INFO, "Password Reset in sqlserver Domain for the user: {0} Failed!", username);
               this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql." + this.operation + "_internal_error");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.user_not_found");
         }
      } catch (SQLException var19) {
         this.errorState = var19.getSQLState();
         this.errorCode = var19.getErrorCode();
         this.errorMessage = var19.getMessage();
         MsSQLDBException.setErrorStatus(this.status, this.errorCode);
         logger.log(
            Level.INFO,
            "Exception occuredduring {0} password in SQL server. ERROR CODE : {1} Detailed Message :{2}",
            new Object[]{this.operation, this.errorCode, this.errorMessage}
         );
      } catch (Exception var20) {
         this.errorMessage = var20.getMessage();
         if (this.errorMessage.contains("idm.nonad.pwdsync.mssql.error.host_port")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_down");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_outdated");
         }

         logger.log(Level.INFO, "Exception occured during {0} password in SQL server.Exception thrown : {1}", new Object[]{this.operation, this.errorMessage});
      } finally {
         try {
            if (preStatement != null) {
               preStatement.close();
            }

            if (this.mssqlserverconnection != null) {
               this.closeConnection();
            }

            if (result != null) {
               result.close();
            }
         } catch (Exception var18) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var18);
         }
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
      PreparedStatement preStatement = null;
      ResultSet result = null;

      try {
         this.openConnection(this.getHostInfo(details));
         String username = details.getString("END_USER_NAME");
         String queryUserName = StringUtil.escapeSqlLikeQuery(username);
         String userCheck = "SELECT * FROM sys.syslogins WHERE loginname like N'" + StrUtil.queryEscape(queryUserName) + "'";
         preStatement = this.mssqlserverconnection.prepareStatement(userCheck);
         result = preStatement.executeQuery();
         if (result.next()) {
            String isLockedQuery = "SELECT LOGINPROPERTY('" + StrUtil.queryEscape(username) + "', 'IsLocked') as locked";
            preStatement = this.mssqlserverconnection.prepareStatement(isLockedQuery);
            result = preStatement.executeQuery();
            if (result.next() && result.getObject(1) != null) {
               String isLocked = result.getObject(1).toString();
               if (isLocked.equals("1")) {
                  String queryUser = username.replace("\"", "\"\"");
                  String unlockQuery = "ALTER LOGIN \"" + queryUser + "\" WITH CHECK_POLICY=OFF";
                  unlockQuery = unlockQuery + ";ALTER LOGIN \"" + queryUser + "\" WITH CHECK_POLICY=ON";
                  preStatement = this.mssqlserverconnection.prepareStatement(unlockQuery);
                  if (preStatement.executeUpdate() == 0) {
                     logger.log(Level.INFO, "User {0} is unlocked successfully in sqlserver domain", username);
                     this.status.put("sSTATUS", "idm.nonad.pwdsync.mssql.password_unlock_success");
                  } else {
                     logger.log(Level.INFO, "Unlock failed for the user {0} is sqlserver domain", username);
                     this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_unlock_failed");
                  }
               } else {
                  logger.log(Level.INFO, "User {0} is not Locked in sqlserver Domain", username);
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_cannot_unlock");
               }
            } else {
               logger.log(Level.INFO, "Unlock account for {0} failed in sqlserver Domain", username);
               this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.unlock_sql_login");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.user_not_found");
         }
      } catch (SQLException var21) {
         this.errorState = var21.getSQLState();
         this.errorCode = var21.getErrorCode();
         this.errorMessage = var21.getMessage();
         MsSQLDBException.setErrorStatus(this.status, this.errorCode);
         logger.log(
            Level.INFO,
            "Exception occured during unlock account in SQL server. ERROR CODE :{0} Detailed Message : {1}",
            new Object[]{this.errorCode, this.errorMessage}
         );
      } catch (Exception var22) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var22);
         this.errorMessage = var22.getMessage();
         if (this.errorMessage.contains("idm.nonad.pwdsync.mssql.error.host_port")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_down");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_outdated");
         }

         logger.log(Level.INFO, "Exception occured during unlock account in SQL server.Exception thrown : {0} ", this.errorMessage);
      } finally {
         try {
            if (preStatement != null) {
               preStatement.close();
            }

            if (this.mssqlserverconnection != null) {
               this.closeConnection();
            }

            if (result != null) {
               result.close();
            }
         } catch (Exception var20) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var20);
         }
      }
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      PreparedStatement preStatement = null;
      Statement st = null;
      ResultSet result = null;

      try {
         String username = details.getString("USER_NAME");
         String password = details.getString("PASSWORD");
         details.put("USER_NAME", details.getString("ADMIN_USER_NAME"));
         details.put("PASSWORD", details.getString("ADMIN_PASSWORD"));
         details.put("END_USER_NAME", username);
         this.openConnection(this.getHostInfo(details));
         String queryUserName = StringUtil.escapeSqlLikeQuery(username);
         String userCheck = "SELECT * FROM sys.syslogins WHERE loginname like N'" + StrUtil.queryEscape(queryUserName) + "'";
         preStatement = this.mssqlserverconnection.prepareStatement(userCheck);
         result = preStatement.executeQuery();
         if (result.next()) {
            try {
               this.mssqldatasource = new JtdsDataSource();
               this.mssqldatasource.setPortNumber(this.host.getInt("PORT_NO"));
               this.mssqldatasource.setServerName(this.host.getString("HOST_NAME"));
               String protocol = this.host.getString("PROTOCOL");
               if (protocol.equalsIgnoreCase("SSL")) {
                  this.mssqldatasource.setSsl("authenticate");
               }

               this.mssqldatasource.setUser(username);
               this.mssqldatasource.setPassword(password);
               this.mssqlserverconnection = this.mssqldatasource.getConnection();
               details.put("USER_NAME", username);
               details.put("PASSWORD", password);
            } catch (SQLException var41) {
               this.errorState = var41.getSQLState();
               this.errorCode = var41.getErrorCode();
               this.errorMessage = var41.getMessage();
               if (this.errorCode == 18488 || this.errorCode == 18487) {
                  details.put("USER_NAME", username);
                  details.put("PASSWORD", password);
               } else if (this.errorMessage
                  .contains("sun.security.validator.ValidatorException: PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException:")
                  )
                {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.not_trussted_ca");
               } else {
                  MsSQLDBException.setErrorStatus(this.status, this.errorCode);
               }

               logger.log(Level.INFO, "Problem while connecting sqlserver domain. [{0}]", this.errorMessage);
            } catch (Exception var42) {
               logger.log(Level.INFO, "Problem while connecting sqlserver domain. {0} ", var42.getMessage());
            } finally {
               try {
                  if (this.mssqlserverconnection != null) {
                     this.mssqlserverconnection.close();
                  }
               } catch (Exception var39) {
                  logger.log(Level.INFO, "Error In closing Connections");
               }
            }
         } else {
            logger.log(Level.INFO, " User not found");
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.user_not_found");
         }
      } catch (SQLException var44) {
         this.errorState = var44.getSQLState();
         this.errorCode = var44.getErrorCode();
         this.errorMessage = var44.getMessage();
         MsSQLDBException.setErrorStatus(this.status, this.errorCode);
         logger.log(Level.INFO, "Account Linking in SQL server Failed: ERROR CODE :{0} Error Message: {1}", new Object[]{this.errorCode, this.errorMessage});
      } catch (Exception var45) {
         this.errorMessage = var45.getMessage();
         if (this.errorMessage.contains("idm.nonad.pwdsync.mssql.error.host_port")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_down");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.server_outdated");
         }

         logger.log(Level.INFO, "Account Linking in SQL server Failed: {0}", this.errorMessage);
      } finally {
         try {
            if (st != null) {
               st.close();
            }

            if (preStatement != null) {
               preStatement.close();
            }

            if (this.mssqlserverconnection != null) {
               this.mssqlserverconnection.close();
            }

            if (this.status.has("eSTATUS")) {
               throw new MsSQLDBException(this.status, this.errorCode);
            }

            if (result != null) {
               result.close();
            }
         } catch (Exception var40) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var40);
            throw new MsSQLDBException(this.status, this.errorCode);
         }
      }

      return true;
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

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
