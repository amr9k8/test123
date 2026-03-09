package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.ibm;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400Exception;
import com.ibm.as400.access.AS400Message;
import com.ibm.as400.access.AS400SecurityException;
import com.ibm.as400.access.CommandCall;
import com.ibm.as400.access.ExtendedIllegalArgumentException;
import com.ibm.as400.access.SystemValue;
import com.ibm.as400.access.User;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AS400Handler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   public final int sIGNIN = 7;
   private AS400 connection;
   private User user;
   private CommandCall prompt;
   private JSONObject status;
   IBMAS400Authentication ibmauth = new IBMAS400Authentication();

   public AS400Handler() {
      this.connection = null;
      this.user = null;
      this.prompt = null;
      this.status = new JSONObject();
   }

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.connection = new AS400();
         this.connection.setGuiAvailable(false);
         this.connection.setSystemName((String)host.get("HOST_NAME"));
         this.connection.setUserId((String)host.get("USER_NAME"));
         this.connection.setPassword((String)host.get("PASSWORD"));
         this.connection.connectService(7);
         this.prompt = new CommandCall(this.connection);
         logger.log(Level.INFO, "IBM i/AS400 connection established, system: {0}", (String)host.get("HOST_NAME"));
         return;
      } catch (ConnectException var3) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.host_unreachable");
      } catch (UnknownHostException var4) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.host_unreachable");
      } catch (ExtendedIllegalArgumentException var5) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.invalid_credentials");
      } catch (AS400SecurityException var6) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.user_not_found");
         if (var6.getMessage().contains("character")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.invalid_credentials");
         } else if (var6.getMessage().contains("disabled")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.user_id_diabled");
         } else if (var6.getMessage().contains("Password")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.user_password_invalid");
         }
      } catch (Exception var7) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.internal_error");
      }

      throw new IBMAS400Exception((String)this.status.get("eSTATUS"));
   }

   private void closeConnection() {
      try {
         this.connection.disconnectAllServices();
         this.connection = null;
         logger.log(Level.INFO, "IBM i/AS400 connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   @Override
   public boolean authenticate(JSONObject host) throws Exception {
      return this.ibmauth.authenticate(host);
   }

   private void loadUserInformation(String username) throws Exception {
      try {
         this.user = new User(this.connection, username);
         this.user.loadUserInformation();
      } catch (AS400Exception var3) {
         this.closeConnection();
         throw new IBMAS400Exception("idm.nonad.pwdsync.ibmas400.user_not_found");
      }
   }

   private boolean accountIsLocked() {
      boolean isLocked = true;
      if (this.user.getStatus().equalsIgnoreCase("*ENABLED")) {
         isLocked = false;
      }

      return isLocked;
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
   public void resetPassword(JSONObject details) throws Exception {
      try {
         try {
            this.openConnection(details);

            try {
               this.loadUserInformation((String)details.get("END_USER_NAME"));
            } catch (Exception var14) {
               logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
               this.status.put("eSTATUS", var14.getMessage());
               return;
            }

            SystemValue sv = new SystemValue(this.connection, "QPWDLVL");
            int pwdLevel = (Integer)sv.getValue();
            logger.log(Level.INFO, "the Password level is {0}", pwdLevel);
            String password = (String)details.get("NEW_PASSWORD");
            if (pwdLevel > 1) {
               password = "'" + password + "'";
            }

            String cmd = "CHGUSRPRF USRPRF(" + this.user.getName() + ") PASSWORD(" + password + ")";
            if (details.has("AS400_CUSTOM_LIBRARY_NAME")) {
               cmd = details.getString("AS400_CUSTOM_LIBRARY_NAME") + "/" + cmd;
            }

            Boolean result = this.prompt.run(cmd);
            if (!result) {
               AS400Message[] messagelist = this.prompt.getMessageList();

               for (int i = 0; i < messagelist.length; i++) {
                  logger.log(Level.INFO, " {0} : {1}", new Object[]{messagelist[i].getID(), messagelist[i].getText()});
               }

               throw new IBMAS400Exception("idm.nonad.pwdsync.ibmas400.new_password_invalid");
            }

            logger.log(Level.INFO, "Password Reset in IBM i/AS400 system for the user: {0} has done", (String)details.get("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.ibmas400.password_reset_success");
         } catch (IBMAS400Exception var15) {
            this.status.put("eSTATUS", var15.getMessage());
         } catch (Exception var16) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var16);
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.internal_error");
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
               this.loadUserInformation((String)details.get("END_USER_NAME"));
            } catch (Exception var14) {
               logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
               this.status.put("eSTATUS", var14.getMessage());
               return;
            }

            SystemValue sv = new SystemValue(this.connection, "QPWDLVL");
            int pwdLevel = (Integer)sv.getValue();
            logger.log(Level.INFO, "the Password level is {0}", pwdLevel);
            String password = (String)details.get("NEW_PASSWORD");
            if (pwdLevel > 1) {
               password = "'" + password + "'";
            }

            String cmd = "CHGUSRPRF USRPRF(" + this.user.getName() + ") PASSWORD(" + password + ")";
            if (details.has("AS400_CUSTOM_LIBRARY_NAME")) {
               cmd = details.getString("AS400_CUSTOM_LIBRARY_NAME") + "/" + cmd;
            }

            Boolean result = this.prompt.run(cmd);
            if (!result) {
               AS400Message[] messagelist = this.prompt.getMessageList();

               for (int i = 0; i < messagelist.length; i++) {
                  logger.log(Level.INFO, " {0} : {1}", new Object[]{messagelist[i].getID(), messagelist[i].getText()});
               }

               throw new IBMAS400Exception("idm.nonad.pwdsync.ibmas400.new_password_invalid");
            }

            logger.log(Level.INFO, "Password Reset in IBM i/AS400 system for the user: {0} has done", (String)details.get("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.ibmas400.password_change_success");
         } catch (IBMAS400Exception var15) {
            this.status.put("eSTATUS", var15.getMessage());
         } catch (Exception var16) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var16);
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.internal_error");
         }
      } finally {
         this.closeConnection();
      }
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      try {
         try {
            this.openConnection(details);

            try {
               this.loadUserInformation((String)details.get("END_USER_NAME"));
            } catch (Exception var9) {
               logger.log(Level.INFO, "Exception :: ", (Throwable)var9);
               this.status.put("eSTATUS", var9.getMessage());
               return;
            }

            if (!this.accountIsLocked()) {
               throw new IBMAS400Exception("idm.nonad.pwdsync.ibmas400.account_not_locked");
            }

            String cmd = "CHGUSRPRF USRPRF(" + this.user.getName() + ") STATUS(*ENABLED)";
            if (details.has("AS400_CUSTOM_LIBRARY_NAME")) {
               cmd = details.getString("AS400_CUSTOM_LIBRARY_NAME") + "/" + cmd;
            }

            Boolean result = this.prompt.run(cmd);
            if (!result) {
               throw new IBMAS400Exception("idm.nonad.pwdsync.ibmas400.account_unlock_failed");
            }

            logger.log(Level.INFO, "Account unlock in IBM i/AS400 system for the user: {0} has done", (String)details.get("END_USER_NAME"));
            this.status.put("sSTATUS", "idm.nonad.pwdsync.ibmas400.account_unlock_success");
         } catch (IBMAS400Exception var10) {
            this.status.put("eSTATUS", var10.getMessage());
         } catch (Exception var11) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.ibmas400.internal_error");
         }
      } finally {
         this.closeConnection();
      }
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      return this.authenticate(details);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
