package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.ibm;

import com.ibm.as400.access.AS400;
import com.ibm.as400.access.AS400SecurityException;
import com.ibm.as400.access.CommandCall;
import com.ibm.as400.access.ExtendedIllegalArgumentException;
import com.ibm.as400.access.User;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IBMAS400Authentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   public final int sIGNIN = 7;
   private AS400 connection = null;
   private User user = null;
   private CommandCall prompt = null;
   private JSONObject status = new JSONObject();

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.connection = new AS400();
         this.connection.setGuiAvailable(false);
         this.connection.setSystemName((String)host.get("HOST_NAME"));
         this.connection.setUserId((String)host.get("USER_NAME"));
         this.connection.setPassword((String)host.get("PASSWORD"));
         this.connection.connectService(7);
         this.prompt = new CommandCall(this.connection);
         logger.log(Level.INFO, "IBM i/AS400 connection established, system:{0}", (String)host.get("HOST_NAME"));
         return;
      } catch (ConnectException var3) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00012"));
      } catch (UnknownHostException var4) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00012"));
      } catch (ExtendedIllegalArgumentException var5) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
      } catch (AS400SecurityException var6) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00013"));
         if (var6.getMessage().contains("character")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
         } else if (var6.getMessage().contains("disabled")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00016"));
         } else if (var6.getMessage().contains("Password")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
         }
      } catch (Exception var7) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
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
      this.openConnection(host);
      this.closeConnection();
      return true;
   }
}
