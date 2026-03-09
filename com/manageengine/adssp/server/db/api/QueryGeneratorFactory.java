package com.manageengine.adssp.server.db.api;

import com.adventnet.db.api.RelationalAPI;
import com.manageengine.adssp.server.reports.querygenerator.AuditMsSQLGenerator;
import com.manageengine.adssp.server.reports.querygenerator.AuditMySQL4Generator;
import com.manageengine.adssp.server.reports.querygenerator.AuditMySQL5Generator;
import com.manageengine.adssp.server.reports.querygenerator.AuditPgSQLGenerator;
import com.manageengine.adssp.server.reports.querygenerator.AuditQueryGenerator;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryGeneratorFactory {
   private static Logger logger = Logger.getLogger(QueryGeneratorFactory.class.getName());
   private static AuditQueryGenerator qgObj;

   private static AuditQueryGenerator getQGInstance() {
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         DatabaseMetaData dbm = connection.getMetaData();
         int dbVersion = dbm.getDatabaseMajorVersion();
         String dbName = dbm.getDatabaseProductName();
         logger.log(Level.INFO, "DB NAME : VERSION :::::::::::::::: " + dbName + ":" + dbVersion);
         if ("MySQL".equalsIgnoreCase(dbName) && dbVersion < 5) {
            qgObj = new AuditMySQL4Generator();
         } else if ("MySQL".equalsIgnoreCase(dbName)) {
            qgObj = new AuditMySQL5Generator();
         } else if ("PostgreSQL".equalsIgnoreCase(dbName)) {
            qgObj = new AuditPgSQLGenerator();
         } else {
            qgObj = new AuditMsSQLGenerator();
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      }

      return qgObj;
   }

   public static synchronized AuditQueryGenerator getInstance() {
      if (qgObj == null) {
         qgObj = getQGInstance();
      }

      return qgObj;
   }
}
