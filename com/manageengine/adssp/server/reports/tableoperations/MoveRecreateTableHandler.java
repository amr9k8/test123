package com.manageengine.adssp.server.reports.tableoperations;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.api.MetaTableHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import java.sql.Connection;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MoveRecreateTableHandler {
   private static final Logger LOGGER = Logger.getLogger(MoveRecreateTableHandler.class.getName());
   private RelationalAPI relationalAPI = null;
   private static volatile MoveRecreateTableHandler moveRecreateTableHandler = null;

   private MoveRecreateTableHandler() {
      this.relationalAPI = RelationalAPI.getInstance();
   }

   public static MoveRecreateTableHandler getInstance() {
      if (moveRecreateTableHandler == null) {
         synchronized (MoveRecreateTableHandler.class) {
            if (moveRecreateTableHandler == null) {
               moveRecreateTableHandler = new MoveRecreateTableHandler();
            }
         }
      }

      return moveRecreateTableHandler;
   }

   public void moveRecreateTable(String tableName) {
      this.moveRecreateTable(tableName, System.currentTimeMillis());
   }

   public void moveRecreateTable(String tableName, Long currentTime) {
      Connection connection = null;
      Statement statement = null;

      try {
         connection = this.relationalAPI.getConnection();
         statement = connection.createStatement();
         String newTableName = tableName + "_" + currentTime;
         AlterTableQueryImpl alt = new AlterTableQueryImpl(tableName);
         alt.renameTable(newTableName);
         CommonUtil.getPersistence(new boolean[0]).alterTable(alt);
         AuditMgmtUtil.getInstance();
         String uniqueColumnName = AuditMgmtUtil.auditTables.optJSONObject(tableName.toUpperCase()).optString("PK");
         String changeQuery = "UPDATE ColumnDetails SET GENERATOR_NAME = NULL WHERE GENERATOR_NAME = '" + tableName + "." + uniqueColumnName + "';";
         QueryUtil.executeUpdate("Removing Unique Value Gen", statement, changeQuery);
         CreateAuditTable.create(tableName);
         MetaTableHandler.addMetaTableRow(tableName, newTableName, statement, uniqueColumnName);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception during moveRecreateTable ", (Throwable)var12);
      } finally {
         DBUtil.closeQuietly(connection, null, statement);
      }
   }
}
