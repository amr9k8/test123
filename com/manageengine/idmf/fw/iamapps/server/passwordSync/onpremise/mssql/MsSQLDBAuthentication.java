package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.mssql;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.sourceforge.jtds.jdbcx.JtdsDataSource;
import org.json.JSONObject;

public class MsSQLDBAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private String errorState;
   private String errorMessage;
   private int errorCode = -1;
   private JtdsDataSource mssqldatasource;
   private Connection mssqlserverconnection = null;

   public MsSQLDBAuthentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   public Connection openConnection(JSONObject host) throws Exception {
      logger.log(Level.INFO, "Connecting MSSQL server Database...");

      try {
         this.mssqldatasource = new JtdsDataSource();
         this.mssqldatasource.setPortNumber(host.getInt("PORT_NO"));
         this.mssqldatasource.setServerName(host.getString("HOST_NAME"));
         this.mssqldatasource.setUser(host.getString("USER_NAME"));
         this.mssqldatasource.setPassword(host.getString("PASSWORD"));
         String protocol = host.getString("PROTOCOL");
         if (protocol.equalsIgnoreCase("SSL")) {
            this.mssqldatasource.setSsl("authenticate");
         }

         String authType = host.getString("AUTHENTICATION_TYPE");
         if (authType.equalsIgnoreCase("WIN")) {
            this.mssqldatasource.setDomain(host.getString("DOMAIN_NAME"));
         }

         this.mssqlserverconnection = this.mssqldatasource.getConnection();
         logger.log(Level.INFO, "Connection established successfully for MSSQL server database.");
         return this.mssqlserverconnection;
      } catch (SQLException var4) {
         this.errorState = var4.getSQLState();
         this.errorCode = var4.getErrorCode();
         this.errorMessage = var4.getMessage();
         if (this.errorMessage
            .contains("sun.security.validator.ValidatorException: PKIX path building failed: sun.security.provider.certpath.SunCertPathBuilderException:")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.mssql.not_trussted_ca");
         }

         logger.log(Level.INFO, "Exception occured while connecting to MsSQL Server - Detailed Message : {0}", this.errorMessage);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Problem while connecting sqlserver domain. {0} ", var5.getMessage());
      }

      throw new MsSQLDBException(this.status, this.errorCode);
   }

   private void closeConnection() throws Exception {
      try {
         this.mssqlserverconnection.close();
         logger.log(Level.INFO, "SQLServer connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Problem while closing SQLServer domain. {0} ", var2.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("HOST_NAME", details.optString("HOST_NAME", null));
      this.host.put("USER_NAME", details.optString("USER_NAME", null));
      this.host.put("PASSWORD", details.optString("PASSWORD", null));
      this.host.put("PROTOCOL", details.optString("PROTOCOL", null));
      String authType = details.optString("AUTHENTICATION_TYPE", null);
      this.host.put("AUTHENTICATION_TYPE", authType);
      if (authType.equalsIgnoreCase("WIN")) {
         this.host.put("DOMAIN_NAME", details.optString("DOMAIN_NAME", null));
      }

      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.optString(pName, null));
         }
      } else {
         this.host.put("PORT_NO", details.optString("PORT_NO", null));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      this.openConnection(this.getHostInfo(details));
      this.closeConnection();
      return true;
   }
}
