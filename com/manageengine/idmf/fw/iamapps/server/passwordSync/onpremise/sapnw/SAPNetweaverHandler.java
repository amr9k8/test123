package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.sapnw;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLUtil;
import com.sap.conn.jco.JCoContext;
import com.sap.conn.jco.JCoDestination;
import com.sap.conn.jco.JCoDestinationManager;
import com.sap.conn.jco.JCoException;
import com.sap.conn.jco.JCoFunction;
import com.sap.conn.jco.JCoParameterList;
import com.sap.conn.jco.JCoStructure;
import com.sap.conn.jco.JCoTable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SAPNetweaverHandler extends IDMBasePasswordSyncAppImpl {
   SAPNetweaverAuthentication sapnetweaverAuth = new SAPNetweaverAuthentication();
   private static Logger logger = Logger.getLogger("IDMFLogger");
   protected JSONObject host = null;
   protected JSONObject status = new JSONObject();
   static String DESTINATION_NAME = "ABAP_AS_WITHOUT_POOL";
   private static final String UNAME_OR_PASSWORD_INCORRECT = "152";
   private static final String PASSWORD_CHANGE_FREQUENCY_RESTRICTION = "180";
   private static final String PASSWORD_LENGTH_RESTRICTION = "187";
   private static final String USER_LOCKED_OUT = "190";
   private static final String PRE_USED_PASSWORD = "193";
   private static final String RESTRICTED_PASSWORD = "194";
   private static final String PASSWORD_COMPLEXITY_RESTRICTION = "281";

   private void closeConnection() throws Exception {
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      try {
         this.sapnetweaverAuth.authenticate(details);
         return true;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         throw new SAPNetweaverException("idm.nonad.pwdsync.sapnetweaver.internal_error");
      }
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      logger.log(Level.ALL, "Calling SAP Netweaver Change Password function");

      try {
         this.resetPassword(details);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      JCoDestination destination = null;

      try {
         this.sapnetweaverAuth.authenticate(details);
         this.host = details;
         String destinationName = DESTINATION_NAME + this.host.optString("APP_CONFIG_ID", "");
         String userName = this.getUserName();
         String userType = getUserType(userName, destinationName);
         Boolean restrictExpiredUsers = Boolean.parseBoolean(details.optString("RESTRICT_EXPIRED_USERS", "false"));
         Boolean restrictAdminLockedAccs = Boolean.parseBoolean(details.optString("RESTRICT_ADMIN_LOCKED_ACCOUNTS", "false"));
         if (restrictExpiredUsers && this.isUserExpired(userName, destinationName)
            || restrictAdminLockedAccs && this.isUserLockedByAdmin(userName, destinationName)) {
            return;
         }

         String newPassword = this.host.optString("NEW_PASSWORD", null);
         String tempPassword = newPassword;
         if (userType.equalsIgnoreCase("A")) {
            tempPassword = this.generatePassword(details);
            if (tempPassword == null) {
               tempPassword = SSOSAMLUtil.base64Encode(newPassword);
            }
         }

         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction changePassFunction = destination.getRepository().getFunctionTemplate("BAPI_USER_CHANGE").getFunction();
         if (changePassFunction == null) {
            logger.log(Level.ALL, "BAPI_USER_CHANGE API is not found in SAP");
            this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure");
            return;
         }

         JCoParameterList changePassInput = changePassFunction.getImportParameterList();
         JCoStructure sPassword = changePassInput.getStructure("PASSWORD");
         JCoStructure sPasswordx = changePassInput.getStructure("PASSWORDX");
         sPassword.setValue("BAPIPWD", tempPassword);
         sPasswordx.setValue("BAPIPWD", 'X');
         changePassInput.setValue("USERNAME", userName);
         changePassInput.setValue("PASSWORD", sPassword);
         changePassInput.setValue("PASSWORDX", sPasswordx);
         changePassFunction.execute(destination);
         if (!userType.equalsIgnoreCase("A")) {
            return;
         }

         JCoFunction resetPassFunction = destination.getRepository().getFunction("SUSR_USER_CHANGE_PASSWORD_RFC");
         if (resetPassFunction == null) {
            logger.log(Level.ALL, "SUSR_USER_CHANGE_PASSWORD_RFC is not found in SAP");
            this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure");
            return;
         }

         logger.log(Level.ALL, "SAP change pasword done...");
         resetPassFunction.getImportParameterList().setValue("BNAME", userName);
         resetPassFunction.getImportParameterList().setValue("PASSWORD", tempPassword);
         resetPassFunction.getImportParameterList().setValue("NEW_PASSWORD", newPassword);

         try {
            resetPassFunction.execute(destination);
            this.status.put("sSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_success");
            return;
         } catch (JCoException var24) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var24);
            if (var24.getGroup() == 126 && "193".equalsIgnoreCase(var24.getMessageNumber())) {
               logger.log(Level.ALL, "Choose a password that is different from your last & passwords for user");
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_password_history_enforced");
               return;
            }

            if (var24.getGroup() != 126 || !"190".equalsIgnoreCase(var24.getMessageNumber())) {
               if (var24.getGroup() != 126
                  || !"152".equalsIgnoreCase(var24.getMessageNumber())
                     && !"180".equalsIgnoreCase(var24.getMessageNumber())
                     && !"187".equalsIgnoreCase(var24.getMessageNumber())
                     && !"281".equalsIgnoreCase(var24.getMessageNumber())
                     && !"194".equalsIgnoreCase(var24.getMessageNumber())) {
                  logger.log(Level.ALL, "Password CHANGE_NOT_ALLOWED");
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure");
                  return;
               }

               logger.log(Level.ALL, "Password is not satisfying the password complexity");
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_complexity_failed");
               return;
            }

            logger.log(Level.ALL, "User {0} is locked after too many failed logins, try to unlocking", userName);
            JCoFunction unlockFunction = destination.getRepository().getFunction("BAPI_USER_UNLOCK");
            if (unlockFunction != null) {
               unlockFunction.getImportParameterList().setValue("USERNAME", userName);

               try {
                  unlockFunction.execute(destination);
                  resetPassFunction.execute(destination);
                  logger.log(Level.ALL, "Reset Password is done after unlocking the user account");
                  this.status.put("sSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_success");
               } catch (JCoException var23) {
                  logger.log(Level.INFO, "Exception :: ", (Throwable)var23);
                  logger.log(Level.ALL, "Password is not yet changeable remotely, please unlock user in SAP GUI");
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure");
               }

               return;
            }

            logger.log(Level.ALL, "BAPI_USER_UNLOCK API is not found in SAP");
            this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure");
         }
      } catch (Exception var25) {
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.password_change_failure"));
         logger.log(Level.ALL, var25.getMessage());
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var25);
         return;
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      JCoDestination destination = null;

      try {
         this.sapnetweaverAuth.authenticate(details);
         this.host = details;
         String destinationName = DESTINATION_NAME + this.host.optString("APP_CONFIG_ID", "");
         String userName = this.getUserName();
         if (!isUserLocked(userName, destinationName)) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_not_locked");
            return;
         }

         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction unlockFunction = destination.getRepository().getFunctionTemplate("BAPI_USER_UNLOCK").getFunction();
         if (unlockFunction != null) {
            JCoParameterList userInput = unlockFunction.getImportParameterList();
            userInput.setValue("USERNAME", userName);
            unlockFunction.execute(destination);
            logger.log(Level.ALL, "SAP UNLOCK ACCOUNT Action success");
            this.status.put("sSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_unlocked");
            return;
         }

         logger.log(Level.ALL, "BAPI_USER_UNLOCK API is not found in SAP");
         this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.unlock_failure");
      } catch (Exception var10) {
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.unlock_failure"));
         logger.log(Level.ALL, var10.getMessage());
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var10);
         return;
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }
   }

   public String getUserName() throws Exception {
      JCoDestination destination = null;

      String var11;
      try {
         JSONObject attributeParams = new JSONObject();
         attributeParams.put("USERNAME", "USERNAME");
         attributeParams.put("E_MAIL", "ADDRESS");
         String mappedUserValue = this.host.optString("END_USER_NAME", null);
         String appAttribName = this.host.optString("MAPPED_APP_ATTRIBUTE", null);
         String destinationName = DESTINATION_NAME + this.host.optString("APP_CONFIG_ID", "");
         logger.log(Level.INFO, "Mapped Attribute name for the provider is {0}", appAttribName);
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction function = destination.getRepository().getFunctionTemplate("BAPI_USER_GETLIST").getFunction();
         JCoTable exp = function.getTableParameterList().getTable("SELECTION_EXP");
         if (function == null) {
            throw new Exception("BAPI_USER_GETLIST API is not found in SAP");
         }

         String parameter = attributeParams.optString(appAttribName, null);
         exp.appendRow();
         exp.setValue("PARAMETER", parameter);
         exp.setValue("OPTION", "EQ");
         if (!parameter.equalsIgnoreCase("USERNAME")) {
            exp.setValue("FIELD", appAttribName);
         }

         exp.setValue("LOW", mappedUserValue);
         function.execute(destination);
         JCoTable userList = function.getTableParameterList().getTable("USERLIST");
         int resultCount = userList.getNumRows();
         if (resultCount != 1) {
            if (resultCount == 0) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_not_found");
            } else if (resultCount > 1) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.multiple_accounts_matched");
               throw new Exception((String)this.status.get("eSTATUS"));
            }

            throw new Exception((String)this.status.get("eSTATUS"));
         }

         logger.log(Level.INFO, "Mapped user name for {0} is {1}", new Object[]{mappedUserValue, userList.getString("USERNAME")});
         var11 = userList.getString("USERNAME");
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var15);
         throw new Exception((String)this.status.get("eSTATUS"));
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }

      return var11;
   }

   public static boolean isUserLocked(String userName, String destinationName) throws Exception {
      JCoDestination destination = null;

      boolean var6;
      try {
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction bapiUserExist = destination.getRepository().getFunctionTemplate("BAPI_USER_GET_DETAIL").getFunction();
         if (bapiUserExist == null) {
            throw new Exception("BAPI_USER_GET_DETAIL API is not found in SAP");
         }

         JCoParameterList userInput = bapiUserExist.getImportParameterList();
         userInput.setValue("USERNAME", userName);
         bapiUserExist.execute(destination);
         JCoStructure resultData = bapiUserExist.getExportParameterList().getStructure("ISLOCKED");
         if (!"U".equals(resultData.getString("WRNG_LOGON")) || !"U".equals(resultData.getString("NO_USER_PW"))) {
            return true;
         }

         var6 = false;
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var10);
         return true;
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }

      return var6;
   }

   public boolean isUserExpired(String userName, String destinationName) throws Exception {
      JCoDestination destination = null;

      boolean var8;
      try {
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction bapiUserExist = destination.getRepository().getFunctionTemplate("BAPI_USER_GET_DETAIL").getFunction();
         if (bapiUserExist == null) {
            throw new Exception("BAPI_USER_GET_DETAIL API is not found in SAP");
         }

         JCoParameterList userInput = bapiUserExist.getImportParameterList();
         userInput.setValue("USERNAME", userName);
         bapiUserExist.execute(destination);
         JCoStructure resultData = bapiUserExist.getExportParameterList().getStructure("LOGONDATA");
         String date = resultData.getString("GLTGB");
         if (!new SimpleDateFormat("yyyyMMdd").parse(date.replaceAll("[-/]", "")).before(new Date())) {
            return false;
         }

         this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_is_expired");
         logger.log(Level.INFO, "User is Expired in SAP");
         var8 = true;
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
         return false;
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }

      return var8;
   }

   public boolean isUserLockedByAdmin(String userName, String destinationName) throws Exception {
      JCoDestination destination = null;

      boolean var7;
      try {
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction bapiUserExist = destination.getRepository().getFunctionTemplate("BAPI_USER_GET_DETAIL").getFunction();
         if (bapiUserExist == null) {
            throw new Exception("BAPI_USER_GET_DETAIL API is not found in SAP");
         }

         JCoParameterList userInput = bapiUserExist.getImportParameterList();
         userInput.setValue("USERNAME", userName);
         bapiUserExist.execute(destination);
         JCoStructure resultData = bapiUserExist.getExportParameterList().getStructure("ISLOCKED");
         if (!"L".equals(resultData.getString("LOCAL_LOCK"))) {
            return false;
         }

         logger.log(Level.INFO, "User is Locked in SAP By Admin");
         this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_is_admin_locked");
         var7 = true;
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var11);
         return false;
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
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
   public boolean connectAccount(JSONObject details) throws Exception {
      JCoDestination destination = null;

      boolean var15;
      try {
         String userId = details.optString("USER_NAME", null);
         String password = details.optString("PASSWORD", null);
         details.put("USER_NAME", details.optString("ADMIN_USER_NAME", null));
         details.put("PASSWORD", details.optString("ADMIN_PASSWORD", null));
         this.sapnetweaverAuth.authenticate(details);
         details.put("USER_NAME", userId);
         details.put("PASSWORD", password);
         String destinationName = DESTINATION_NAME + details.optString("APP_CONFIG_ID", "");
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction bapiUserValid = destination.getRepository().getFunctionTemplate("SUSR_CHECK_LOGON_DATA").getFunction();
         if (bapiUserValid == null) {
            throw new Exception("SUSR_LOGIN_CHECK_RFC API is not found in SAP");
         }

         JCoParameterList userChangeInput = bapiUserValid.getImportParameterList();
         userChangeInput.setValue("AUTH_METHOD", 'P');
         userChangeInput.setValue("USERID", userId);
         userChangeInput.setValue("PASSWORD", password);
         bapiUserValid.execute(destination);
         var15 = true;
      } catch (JCoException var12) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
         if (var12.getGroup() == 126 && "USER_OR_PASSWORD_INCORRECT".equals(var12.getKey())) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.invalid_credential");
            throw new SAPNetweaverException((String)this.status.get("eSTATUS"));
         } else {
            if (var12.getGroup() == 126 && "USER_OUTSIDE_VALIDITY".equals(var12.getKey())) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_account_expired");
            } else if (var12.getGroup() == 126 && "USER_LOCKED".equals(var12.getKey())) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.user_account_locked");
               throw new SAPNetweaverException((String)this.status.get("eSTATUS"));
            }

            throw new SAPNetweaverException((String)this.status.get("eSTATUS"));
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.sapnetweaver.account_linking_failed"));
         throw new SAPNetweaverException((String)this.status.get("eSTATUS"));
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }

      return var15;
   }

   protected String generatePassword(JSONObject details) {
      IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
      return idmApplicationsImpl.generatePassword(details);
   }

   private static String getUserType(String userName, String destinationName) throws Exception {
      String userType = "";
      JCoDestination destination = null;

      try {
         destination = JCoDestinationManager.getDestination(destinationName);
         JCoContext.begin(destination);
         JCoFunction bapiUserExist = destination.getRepository().getFunctionTemplate("BAPI_USER_GET_DETAIL").getFunction();
         if (bapiUserExist == null) {
            throw new Exception("BAPI_USER_GET_DETAIL API is not found in SAP");
         }

         JCoParameterList userInput = bapiUserExist.getImportParameterList();
         userInput.setValue("USERNAME", userName);
         bapiUserExist.execute(destination);
         JCoStructure logonData = bapiUserExist.getExportParameterList().getStructure("LOGONDATA");
         userType = logonData.getString("USTYP");
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getUserType method :: ", (Throwable)var10);
      } finally {
         if (destination != null) {
            logger.log(Level.INFO, "CONNECTION CLOSED....");
            JCoContext.end(destination);
         }
      }

      logger.log(Level.INFO, "Password Change User type code - " + userType);
      return userType;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
