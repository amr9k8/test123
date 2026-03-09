package com.manageengine.adssp.server.reports.tableoperations;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CreateAuditTable {
   private static final Logger LOGGER = Logger.getLogger(CreateAuditTable.class.getName());

   public static boolean create(String tableName) {
      try {
         TableDefinition tableDef = new TableDefinition();
         tableDef.setTableName(tableName);
         fillColumns(tableDef);
         DBUtil.getPersistence().createTable("adssp", tableDef);
         return true;
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Exception message :  " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   private static void fillColumns(TableDefinition def) {
      try {
         String tableName = def.getTableName().toUpperCase();
         AuditMgmtUtil.getInstance();
         JSONObject table = (JSONObject)AuditMgmtUtil.auditTables.get(tableName);
         JSONObject columns = table.getJSONObject("COLUMNS");
         String[] columnNames = JSONObject.getNames(columns);
         String[] indexColumns = (String[])table.get("INDEX");
         String uniqueKeyColumnName = table.optString("PK", null);

         for (int i = 0; i < columnNames.length; i++) {
            ColumnDefinition coldef = new ColumnDefinition();
            JSONObject column = columns.getJSONObject(columnNames[i]);
            boolean nullable = true;
            String type = column.optString("type", null);
            coldef.setColumnName(columnNames[i]);
            coldef.setDescription(column.optString("desc", null));
            coldef.setDataType(type);
            if (column.has("length")) {
               coldef.setMaxLength(column.getInt("length"));
            }

            if (column.has("default")) {
               if (type.equalsIgnoreCase("BIGINT") || type.equalsIgnoreCase("INTEGER")) {
                  coldef.setDefaultValue(column.getInt("default"));
               }

               if (type.equalsIgnoreCase("NCHAR")) {
                  coldef.setDefaultValue(column.optString("default", null));
               }
            }

            if (column.has("nullable")) {
               nullable = column.getBoolean("nullable");
            }

            coldef.setNullable(nullable);
            def.addColumnDefinition(coldef);
         }

         for (int i = 0; i < indexColumns.length; i++) {
            IndexDefinition iDef = new IndexDefinition();
            iDef.addColumn(indexColumns[i]);
            iDef.setName(indexColumns[i] + "Index" + System.currentTimeMillis());
            def.addIndex(iDef);
         }

         if (table.has("FK")) {
            String[][] fk = (String[][])table.get("FK");
            if (fk == null) {
               return;
            }

            for (int i = 0; i < fk.length; i++) {
               String refTable = fk[i][0];
               String refColumn = fk[i][1];
               String localColumn = fk[i][2];
               TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(refTable);
               ColumnDefinition rcd = tableDefinition.getColumnDefinitionByName(refColumn);
               ColumnDefinition cd = new ColumnDefinition();
               cd.setColumnName(localColumn);
               cd.setTableName(tableName);
               cd.setDataType(rcd.getDataType());
               cd.setDisplayName(rcd.getDisplayName());
               cd.setMaxLength(rcd.getMaxLength());
               cd.setKey(true);
               cd.setRootColumn(rcd);
               ForeignKeyColumnDefinition fkc = new ForeignKeyColumnDefinition();
               fkc.setLocalColumnDefinition(cd);
               fkc.setReferencedColumnDefinition(rcd);
               ForeignKeyDefinition fkDef = new ForeignKeyDefinition();
               fkDef.setName(tableName + "_FK" + System.currentTimeMillis());
               fkDef.setMasterTableName(refTable);
               fkDef.setBidirectional(false);
               fkDef.addForeignKeyColumns(fkc);
               fkDef.setConstraints(1);
               def.addForeignKey(fkDef);
            }
         }

         ColumnDefinition uniqueColumnDefinition = new ColumnDefinition();
         uniqueColumnDefinition.setColumnName(uniqueKeyColumnName);
         uniqueColumnDefinition.setDescription("Unique ID");
         uniqueColumnDefinition.setDataType("BIGINT");
         uniqueColumnDefinition.setNullable(false);
         UniqueValueGeneration uniqGen = new UniqueValueGeneration();
         uniqGen.setGeneratorName(tableName + "." + uniqueKeyColumnName);
         uniqGen.setNameColumn(uniqueKeyColumnName);
         uniqueColumnDefinition.setUniqueValueGeneration(uniqGen);
         def.addColumnDefinition(uniqueColumnDefinition);
         PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
         pkDef.setName(tableName + "_PK" + System.currentTimeMillis());
         pkDef.addColumnName(uniqueKeyColumnName);
         pkDef.setTableName(tableName);
         def.setPrimaryKey(pkDef);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exeption in FillColumns ", (Throwable)var17);
      }
   }
}
