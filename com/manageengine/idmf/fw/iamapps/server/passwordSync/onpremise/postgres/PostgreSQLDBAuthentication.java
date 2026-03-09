package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.postgres;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.postgresql.ds.PGSimpleDataSource;

public class PostgreSQLDBAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   private String errorState;
   private String errorMessage;
   private PGSimpleDataSource pgsimpledatasource;
   private Connection pgconnection = null;
   private int port;

   public PostgreSQLDBAuthentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   public Connection openConnection(JSONObject host) throws Exception {
      logger.log(Level.INFO, "Connecting PostgreSQL server Database...");

      try {
         this.pgsimpledatasource = new PGSimpleDataSource();
         int portNo = host.getInt("PORT_NO");
         if (portNo > 0) {
            this.pgsimpledatasource.setPortNumber(portNo);
            this.pgsimpledatasource.setServerName(host.getString("HOST_NAME"));
            this.pgsimpledatasource.setDatabaseName(host.getString("DATABASE_NAME"));
            this.pgsimpledatasource.setUser(host.getString("USER_NAME"));
            this.pgsimpledatasource.setPassword(host.getString("PASSWORD"));
            this.port = this.pgsimpledatasource.getPortNumber();
            this.pgconnection = this.pgsimpledatasource.getConnection();
            logger.log(Level.INFO, "Connection established successfully for PostgreSQL server Database...");
            return this.pgconnection;
         }

         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00018"));
      } catch (NumberFormatException var3) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00018"));
      } catch (IllegalArgumentException var4) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00017"));
      } catch (SQLException var5) {
         this.errorState = var5.getSQLState();
         this.errorMessage = var5.getMessage();
         logger.log(Level.INFO, "Exception occured while authenticating with PostgreSQL DB server: {0}", this.errorMessage);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occured while authenticating with PostgreSQL DB server: {0}", var6.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }

      throw new PostgreSQLDBException(this.status, this.errorState, this.errorMessage);
   }

   private void closeConnection() throws Exception {
      try {
         this.pgconnection.close();
         logger.log(Level.INFO, "PostgreSQL connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occured while authenticating with PostgreSQL DB server: {0}", var2.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }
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
         this.host.put("DATABASE_NAME", details.getString("DATABASE_NAME"));
         this.host.put("PORT_NO", String.valueOf(details.get("PORT_NO")));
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
