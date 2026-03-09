package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import oracle.jdbc.OracleConnection;
import oracle.jdbc.pool.OracleDataSource;
import org.json.JSONObject;

public class OracleDBAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private OracleDataSource oracleDataSource;

   private OracleConnection openConnection(JSONObject host) throws Exception {
      try {
         String connectionType = host.getString("CONNECTION_TYPE");
         this.oracleDataSource = new OracleDataSource();
         this.oracleDataSource.setDriverType("thin");
         this.oracleDataSource.setNetworkProtocol("tcp");
         this.oracleDataSource.setServerName(host.getString("HOST_NAME"));
         this.oracleDataSource.setPortNumber(host.getInt("PORT_NO"));
         this.oracleDataSource.setUser(host.getString("USER_NAME"));
         this.oracleDataSource.setPassword(host.getString("PASSWORD"));
         if (connectionType.equals("SERVICE_NAME")) {
            this.oracleDataSource.setServiceName(host.getString("SCHEMA_NAME"));
         } else {
            this.oracleDataSource.setDatabaseName(host.getString("SCHEMA_NAME"));
         }

         return (OracleConnection)this.oracleDataSource.getConnection();
      } catch (IllegalArgumentException var10) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00017"));
      } catch (SQLException var11) {
         if (var11.getMessage().contains("ORA-01017")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
         } else if (var11.getMessage().contains("ORA-12505")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.sid_error");
         } else if (var11.getMessage().contains("ORA-12514")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.service_error");
         } else if (var11.getMessage().contains("ORA-28000")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.account_locked");
         } else if (var11.getMessage().contains("ORA-28001")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.password_expired");
         } else if (var11.getMessage().contains("ORA-01109")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.database_closed");
         } else {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00033"));
         }

         logger.log(Level.SEVERE, "Oracle Exception while connecting Oracle domain :: ", (Throwable)var11);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Problem while connecting Oracle domain::{0}", var12.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      } finally {
         this.oracleDataSource.close();
      }

      throw new OracleDBException((String)this.status.get("eSTATUS"));
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("HOST_NAME", details.getString("HOST_NAME"));
      this.host.put("USER_NAME", details.getString("USER_NAME"));
      this.host.put("PASSWORD", details.getString("PASSWORD"));
      this.host.put("CONNECTION_TYPE", details.getString("ORCL_CONNECTION_TYPE"));
      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.getString(pName));
         }
      } else {
         this.host.put("SCHEMA_NAME", details.getString("SCHEMA_NAME"));
         this.host.put("PORT_NO", String.valueOf(details.get("PORT_NO")));
      }

      return this.host;
   }

   public void closeConnection(OracleConnection oracleConnection) throws Exception {
      if (oracleConnection != null) {
         oracleConnection.close();
      }
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      OracleConnection connection = this.openConnection(this.getHostInfo(details));
      this.closeConnection(connection);
      return true;
   }

   public OracleConnection getOracleDBConnection(JSONObject details) throws Exception {
      return this.openConnection(this.getHostInfo(details));
   }
}
