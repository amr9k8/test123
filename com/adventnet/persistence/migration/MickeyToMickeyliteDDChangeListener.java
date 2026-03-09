package com.adventnet.persistence.migration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Logger;

public class MickeyToMickeyliteDDChangeListener extends DefaultDDChangeListener {
   private static final Logger LOGGER = Logger.getLogger(MickeyToMickeyliteDDChangeListener.class.getName());

   @Override
   public boolean preInvokeForAlterTable(AlterTableQuery atq) throws Exception {
      AlterOperation ao = atq.getAlterOperations().get(0);
      String dbType = PersistenceInitializer.getConfigurationValue("DBName");
      String tableName = null;
      if (dbType.equals("postgres")) {
         tableName = atq.getTableName().toLowerCase();
      } else {
         tableName = atq.getTableName();
      }

      if (ao.getOperationType() == 7) {
         String fkName = (String)ao.getAlterObject();
         if (!this.isFKExistsInDB(tableName, fkName)) {
            LOGGER.info("Going to Skip Delete_Foreign_Key operation in DB for the table  :: " + atq.getTableName());
            atq.setIsExecutable(false);
         }
      }

      return super.preInvokeForAlterTable(atq);
   }

   private boolean isFKExistsInDB(String tableName, String fkName) throws Exception {
      Connection conn = null;
      ResultSet rs = null;
      boolean isExists = false;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         DatabaseMetaData dbMeta = conn.getMetaData();
         rs = dbMeta.getImportedKeys(null, null, tableName);

         while (rs.next()) {
            String fetchedFKName = rs.getString("FK_NAME");
            LOGGER.info("fetchedFKName :: " + fetchedFKName);
            if (fetchedFKName.equalsIgnoreCase(fkName)) {
               isExists = true;
            }
         }
      } catch (SQLException var11) {
         var11.printStackTrace();
      } finally {
         if (rs != null) {
            rs.close();
         }

         if (conn != null) {
            conn.close();
         }
      }

      return isExists;
   }
}
