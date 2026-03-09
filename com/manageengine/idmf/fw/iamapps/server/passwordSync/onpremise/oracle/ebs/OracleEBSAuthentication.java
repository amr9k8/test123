package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.ebs;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db.OracleDBException;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import oracle.jdbc.OracleConnection;
import oracle.jdbc.pool.OracleDataSource;
import org.json.JSONObject;

public class OracleEBSAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private OracleDataSource oracleDataSource;
   private OracleConnection oracleConnection;

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.oracleDataSource = new OracleDataSource();
         this.oracleDataSource.setDriverType("thin");
         this.oracleDataSource.setNetworkProtocol("tcp");
         this.oracleDataSource.setDatabaseName(host.getString("SCHEMA_NAME"));
         this.oracleDataSource.setServerName(host.getString("HOST_NAME"));
         this.oracleDataSource.setPortNumber(host.getInt("PORT_NO"));
         this.oracleDataSource.setUser(host.getString("USER_NAME"));
         this.oracleDataSource.setPassword(host.getString("PASSWORD"));
         this.oracleConnection = (OracleConnection)this.oracleDataSource.getConnection();
         return;
      } catch (IllegalArgumentException var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00017"));
      } catch (SQLException var4) {
         if (var4.getMessage().contains("ORA-01017")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
         } else if (var4.getMessage().contains("ORA-12505")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00019"));
         } else if (var4.getMessage().contains("ORA-28000")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_ebs.account_locked");
         } else if (var4.getMessage().contains("ORA-28001")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.oracle_db.password_expired");
         } else {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00033"));
         }

         logger.log(Level.INFO, "Exception :: ", (Throwable)var4);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Problem while connecting Oracle domain. {0} ", var5.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
         logger.log(Level.INFO, "Exception :: ", (Throwable)var5);
      }

      throw new OracleDBException(this.status.getString("eSTATUS"));
   }

   private void closeConnection() throws Exception {
      try {
         this.oracleDataSource.close();
         this.oracleConnection.close();
         logger.log(Level.INFO, "Oracle connection closed.");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
         logger.log(Level.INFO, "Problem while closing Oracle domain. {0} ", var2.getMessage());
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
         this.host.put("SCHEMA_NAME", details.getString("SCHEMA_NAME"));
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
