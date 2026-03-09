package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.sapnw;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import com.sap.conn.jco.JCoDestination;
import com.sap.conn.jco.JCoDestinationManager;
import com.sap.conn.jco.JCoException;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SAPNetweaverAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   static String DESTINATION_NAME = "ABAP_AS_WITHOUT_POOL";
   private JSONObject status = new JSONObject();

   private void openConnection(JSONObject host) throws Exception {
      try {
         JSONObject params = new JSONObject();
         if (host.has("PARAMS")) {
            params = (JSONObject)host.get("PARAMS");
         }

         Properties connectProperties = new Properties();
         connectProperties.setProperty("jco.client.ashost", host.optString("HOST_NAME", null));
         connectProperties.setProperty("jco.client.sysnr", host.optString("SYSTEM_NUMBER", params.optString("SYSTEM_NUMBER", "00")));
         connectProperties.setProperty("jco.client.client", host.optString("CLIENT_ID", params.optString("CLIENT_ID", "001")));
         connectProperties.setProperty("jco.client.user", host.optString("USER_NAME", null));
         connectProperties.setProperty("jco.client.passwd", host.optString("PASSWORD", null));
         String productHome = System.getProperty("server.home");
         File destinationConfig = new File(
            productHome + File.separator + "bin" + File.separator + DESTINATION_NAME + host.optString("APP_CONFIG_ID", "") + ".jcoDestination"
         );
         FileOutputStream fos = new FileOutputStream(destinationConfig, false);

         try {
            connectProperties.store(fos, "SAP AuthPermission");
            fos.close();
         } catch (Exception var14) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
            throw new RuntimeException("Unable to create the destination file", var14);
         } finally {
            fos.close();
         }

         JCoDestination destination = JCoDestinationManager.getDestination(DESTINATION_NAME + host.optString("APP_CONFIG_ID", ""));
         destination.ping();
         logger.log(Level.INFO, "SAP NW connection established, system: {0}", (String)host.get("HOST_NAME"));
      } catch (ExceptionInInitializerError var16) {
         throw new Exception("ads.iamapps.config.sapnetweaver.invalid_sap_api");
      } catch (JCoException var17) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var17);
         if (var17.getGroup() == 101) {
            logger.log(Level.INFO, "Connect to SAP gateway failed due to Invalid Username/Password or System number");
            throw new Exception("ads.iamapps.config.sapnetweaver.invalid_sap_client_id_or_sys_num");
         } else if (var17.getGroup() == 102) {
            logger.log(Level.INFO, "Connect to SAP gateway failed due to Invalid HostName/System Number.");
            throw new Exception(ADSErrorHandler.getFormattedError("00012"));
         } else if (var17.getGroup() == 103) {
            if ("RFC_NO_AUTHORITY".equals(var17.getMessageText())) {
               logger.log(Level.INFO, "User dont have permission to perform this funtion modules.");
               throw new Exception("ads.iamapps.config.sapnetweaver.error_sap_no_authorization");
            } else if ("JCO_ERROR_LOGON_FAILURE".equals(var17.getMessageText())) {
               logger.log(Level.INFO, "Admin login failure due to system time issue.");
               throw new Exception("ads.iamapps.config.sapnetweaver.error_system_time");
            } else {
               logger.log(Level.INFO, "Invalid Username/Password or Client ID for ADMIN.");
               throw new Exception("ads.iamapps.config.sapnetweaver.error_sap_server_credentials");
            }
         } else {
            throw new SAPNetweaverException((String)this.status.get("eSTATUS"));
         }
      } catch (Exception var18) {
         throw new Exception(ADSErrorHandler.getFormattedError("00009"));
      }
   }

   private void closeConnection() {
      try {
         logger.log(Level.INFO, "SAP NW connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }
   }

   @Override
   public boolean authenticate(JSONObject host) throws Exception {
      try {
         this.openConnection(host);
         return true;
      } catch (Exception var3) {
         throw new Exception(var3.getMessage());
      }
   }
}
