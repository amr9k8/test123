package com.adventnet.persistence.migration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.io.File;
import java.net.InetAddress;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultDDChangeListener implements DDChangeListener {
   private static Logger logger = Logger.getLogger(DefaultDDChangeListener.class.getName());
   private DDChangeListener.MigrationType migrationType = DDChangeListener.MigrationType.INSTALL;
   private final HashMap<Long, String> tableIdVsTableName = new HashMap<>();

   @Override
   public void setMigrationType(DDChangeListener.MigrationType migrationType) {
      this.migrationType = migrationType;
   }

   @Override
   public DDChangeListener.MigrationType getMigrationType() {
      return this.migrationType;
   }

   @Override
   public void postInvokeForAlterTable(AlterTableQuery atq) throws Exception {
      AlterOperation ao = atq.getAlterOperations().get(0);
      if (ao.getOperationType() == 1) {
         ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
         if (atq.getTableName().equals("AaaAccSession") && colDef.getColumnName().equals("USER_HOST_NAME")) {
            Connection con = null;
            Statement statement = null;

            try {
               con = RelationalAPI.getInstance().getConnection();
               statement = con.createStatement();
               String sql = "UPDATE AaaAccSession SET USER_HOST_NAME = '-'";
               logger.log(Level.INFO, "Going to execute SQL :: [" + sql + "]");
               statement.execute(sql);
               AlterTableQuery newATQ = new AlterTableQueryImpl("AaaAccSession");
               colDef.setNullable(false);
               newATQ.modifyColumn("USER_HOST_NAME", colDef);
               DataAccess.alterTable(newATQ);
            } finally {
               try {
                  if (statement != null) {
                     statement.close();
                  }
               } catch (Exception var16) {
                  var16.printStackTrace();
               }

               try {
                  if (con != null) {
                     con.close();
                  }
               } catch (Exception var15) {
                  var15.printStackTrace();
               }
            }
         } else if (atq.getTableName().equals("TierComponent") && colDef.getColumnName().equals("PATH")) {
            UpdateQuery uq = new UpdateQueryImpl(atq.getTableName());
            String jbossHomeDir = System.getProperty("jboss.home.dir");
            uq.setUpdateColumn(colDef.getColumnName(), new File(jbossHomeDir).getCanonicalPath());
            uq.setUpdateColumn("HOST", InetAddress.getLocalHost().getHostName());
            logger.log(
               Level.INFO, "Going to execute :: " + RelationalAPI.getInstance().getUpdateSQL(uq.getTableName(), uq.getUpdateColumns(), uq.getCriteria())
            );
            DataAccess.update(uq);
         } else if (atq.getTableName().equals("UVHValues")) {
            if (colDef.getColumnName().equals("TABLE_ID")) {
               logger.log(Level.INFO, " Successfully UVHValues table revert changes are done");
               this.generateValues_UVHValuesForRevert();
            }

            if (colDef.getColumnName().equals("COLUMN_NAME")) {
               logger.log(Level.INFO, "Successfully UVHValues table install changes are done");
               this.generateValues_UVHValues();
            }
         }
      } else if ((this.migrationType == DDChangeListener.MigrationType.UNINSTALL || this.migrationType == DDChangeListener.MigrationType.INSTALL_FAILURE)
         && ao.getOperationType() == 2
         && ao.getTableName().equals("AaaLogin")
         && ((ColumnDefinition)ao.getAlterObject()).getColumnName().equals("DOMAINNAME")) {
         ColumnDefinition cd = (ColumnDefinition)ao.getAlterObject();
         if (cd.getDefaultValue() == null) {
            UpdateQuery uq = new UpdateQueryImpl("AaaLogin");
            uq.setUpdateColumn("DOMAINNAME", null);
            Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "-", 0);
            uq.setCriteria(criteria);
            DataAccess.update(uq);
         }
      }
   }

   @Override
   public void postInvokeForCreateTable(TableDefinition tabDef) throws Exception {
   }

   @Override
   public void postInvokeForDropTable(TableDefinition tableDefinition) throws Exception {
   }

   @Override
   public boolean preInvokeForAlterTable(AlterTableQuery atq) throws Exception {
      if (this.migrationType != DDChangeListener.MigrationType.INSTALL && this.migrationType != DDChangeListener.MigrationType.UNINSTALL_FAILURE) {
         if (this.migrationType == DDChangeListener.MigrationType.UNINSTALL || this.migrationType == DDChangeListener.MigrationType.INSTALL_FAILURE) {
            AlterOperation ao = atq.getAlterOperations().get(0);
            if (ao.getOperationType() == 1
               && (
                  ao.getTableName().equals("Scheduled_Task") && ((ColumnDefinition)ao.getAlterObject()).getColumnName().equals("OFFSET")
                     || ao.getTableName().equals("Calendar") && ((ColumnDefinition)ao.getAlterObject()).getColumnName().equals("WEEK_OF_MONTH")
               )) {
               return false;
            }

            if (ao.getOperationType() == 3) {
               if (ao.getTableName().equals("Scheduled_Task") && ((String)ao.getAlterObject()).equals("OFFSET_MS")) {
                  AlterTableQuery newATQ = new AlterTableQueryImpl("Scheduled_Task");
                  newATQ.renameColumn("OFFSET_MS", "OFFSET");
                  String query = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getSQLForAlterTable(newATQ);
                  logger.log(
                     Level.INFO,
                     "Skipping add column {0}, drop column {1} queries and going to execute rename query :: {2}",
                     new String[]{"OFFSET", "OFFSET_MS", query}
                  );
                  DataAccess.alterTable(newATQ);
                  return false;
               }

               if (ao.getTableName().equals("Calendar") && ((String)ao.getAlterObject()).equals("WEEK")) {
                  this.revertWeekColumn();
                  return false;
               }

               if (ao.getTableName().equalsIgnoreCase("SAMLIDP") && ((String)ao.getAlterObject()).equalsIgnoreCase("NAME_ID_FORMAT")) {
                  SelectQuery sq = new SelectQueryImpl(Table.getTable("SAMLIDP"));
                  Column nameIDCount = Column.getColumn("SAMLIDP", "NAME_ID_FORMAT").distinct().count();
                  nameIDCount.setType(4);
                  sq.addSelectColumn(nameIDCount);

                  try (
                     Connection connection = RelationalAPI.getInstance().getConnection();
                     DataSet ds = RelationalAPI.getInstance().executeQuery(sq, connection);
                  ) {
                     if (ds.next() && (Integer)ds.getValue(1) == 1) {
                        String nameIDFormat = DataAccess.get("SAMLIDP", (Criteria)null).getFirstRow("SAMLIDP").getString("NAME_ID_FORMAT");
                        UpdateQuery uq = new UpdateQueryImpl("SAMLSP");
                        uq.setUpdateColumn("NAME_ID_FORMAT", nameIDFormat);
                        DataAccess.update(uq);
                     }
                  }

                  return true;
               }
            }

            if (ao.getOperationType() == 2
               && (
                  ao.getTableName().equals("ACSQLString") && atq.getColumnName().equals("SQL")
                     || ao.getTableName().equals("AaaTablePermission") && atq.getColumnName().equals("CRITERIA")
               )) {
               logger.log(
                  Level.INFO,
                  "MaxLength Change from -1 to "
                     + atq.getMaxLength()
                     + " is skipped to execute in DB for column "
                     + atq.getTableName()
                     + "."
                     + atq.getColumnName()
                     + "(i.e. isExecutable set as false in AlterTableQuery)."
               );
               atq.setIsExecutable(false);
            }
         }
      } else {
         AlterOperation aox = atq.getAlterOperations().get(0);
         if (aox.getOperationType() == 1) {
            if (aox.getTableName().equals("Scheduled_Task") && ((ColumnDefinition)aox.getAlterObject()).getColumnName().equals("OFFSET_MS")) {
               AlterTableQuery newATQ = new AlterTableQueryImpl("Scheduled_Task");
               newATQ.renameColumn("OFFSET", "OFFSET_MS");
               String query = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getSQLForAlterTable(newATQ);
               logger.log(Level.INFO, "Skipping add column OFFSET_MS, drop column OFFSET queries and going to execute rename query :: " + query);
               DataAccess.alterTable(newATQ);
               return false;
            }

            if (aox.getTableName().equals("Calendar") && ((ColumnDefinition)aox.getAlterObject()).getColumnName().equals("WEEK")) {
               this.installWeekColumn();
               return false;
            }
         }

         if (aox.getOperationType() == 3) {
            if (aox.getTableName().equals("Scheduled_Task") && ((String)aox.getAlterObject()).equals("OFFSET")
               || aox.getTableName().equals("Calendar") && ((String)aox.getAlterObject()).equals("WEEK_OF_MONTH")) {
               return false;
            }

            if (aox.getTableName().equalsIgnoreCase("SAMLSP") && ((String)aox.getAlterObject()).equalsIgnoreCase("NAME_ID_FORMAT")) {
               SelectQuery sq = new SelectQueryImpl(Table.getTable("SAMLSP"));
               Column nameIDCount = Column.getColumn("SAMLSP", "NAME_ID_FORMAT").distinct().count();
               nameIDCount.setType(4);
               sq.addSelectColumn(nameIDCount);

               try (
                  Connection connectionx = RelationalAPI.getInstance().getConnection();
                  DataSet dsx = RelationalAPI.getInstance().executeQuery(sq, connectionx);
               ) {
                  if (dsx.next() && (Integer)dsx.getValue(1) == 1) {
                     String nameIDFormat = DataAccess.get("SAMLSP", (Criteria)null).getFirstRow("SAMLSP").getString("NAME_ID_FORMAT");
                     UpdateQuery uq = new UpdateQueryImpl("SAMLIDP");
                     uq.setUpdateColumn("NAME_ID_FORMAT", nameIDFormat);
                     DataAccess.update(uq);
                  }
               }

               return true;
            }
         }

         if (aox.getOperationType() == 2
            && aox.getTableName().equals("AaaLogin")
            && ((ColumnDefinition)aox.getAlterObject()).getColumnName().equals("DOMAINNAME")) {
            ColumnDefinition cd = (ColumnDefinition)aox.getAlterObject();
            if (cd.getDefaultValue() != null) {
               UpdateQuery uq = new UpdateQueryImpl("AaaLogin");
               uq.setUpdateColumn("DOMAINNAME", "-");
               Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), null, 0);
               uq.setCriteria(criteria);
               DataAccess.update(uq);
            }

            return true;
         }
      }

      AlterOperation aoxx = atq.getAlterOperations().get(0);
      if (aoxx.getOperationType() == 1
         && aoxx.getTableName().equals("AaaAccSession")
         && ((ColumnDefinition)aoxx.getAlterObject()).getColumnName().equals("USER_HOST_NAME")) {
         ((ColumnDefinition)aoxx.getAlterObject()).setNullable(true);
         return true;
      } else {
         if (aoxx.getOperationType() == 2) {
            if (aoxx.getTableName().equals("OpenViewInContentArea") && ((ColumnDefinition)aoxx.getAlterObject()).getColumnName().equals("CONTENTAREANAME")) {
               UpdateQuery uq = new UpdateQueryImpl("OpenViewInContentArea");
               uq.setUpdateColumn("CONTENTAREANAME", "DEFAULTCONTENTAREA");
               Criteria criteria = new Criteria(Column.getColumn("OpenViewInContentArea", "CONTENTAREANAME"), null, 0);
               uq.setCriteria(criteria);
               DataAccess.update(uq);
               return true;
            }

            if (aoxx.getTableName().equals("AaaAccSession")) {
               ColumnDefinition modifiedColumn = (ColumnDefinition)aoxx.getAlterObject();
               if (modifiedColumn.getColumnName().equals("STATUS") && modifiedColumn.getDefaultValue().equals("OPEN")) {
                  ((ColumnDefinition)aoxx.getAlterObject()).setDefaultValue("ACTIVE");
               }

               return true;
            }
         }

         return true;
      }
   }

   @Override
   public boolean preInvokeForCreateTable(TableDefinition tabDef) throws Exception {
      if (this.migrationType != DDChangeListener.MigrationType.INSTALL && this.migrationType != DDChangeListener.MigrationType.UNINSTALL_FAILURE) {
         if (tabDef.getTableName().equals("MssqlErrorCode")) {
            String oldTableName = "MsSQLErrorCode";
            if (MetaDataUtil.getTableDefinitionByName(oldTableName) != null) {
               DataAccess.dropTable(oldTableName);
            }
         }
      } else if (tabDef.getTableName().equals("MsSQLErrorCode")) {
         String oldTableName = "MssqlErrorCode";
         if (MetaDataUtil.getTableDefinitionByName(oldTableName) != null) {
            DataAccess.dropTable(oldTableName);
         }
      }

      return true;
   }

   @Override
   public boolean preInvokeForDropTable(TableDefinition tableDefinition) throws Exception {
      if (this.migrationType != DDChangeListener.MigrationType.INSTALL && this.migrationType != DDChangeListener.MigrationType.UNINSTALL_FAILURE) {
         if (tableDefinition.getTableName().equals("MsSQLErrorCode")) {
            return false;
         }
      } else if (tableDefinition.getTableName().equals("MssqlErrorCode")) {
         return false;
      }

      return true;
   }

   @Override
   public void handleExceptionForAlterTable(AlterTableQuery atq, Exception e) throws Exception {
      throw e;
   }

   @Override
   public void handleExceptionForCreateTable(TableDefinition tabDef, Exception e) throws Exception {
      throw e;
   }

   @Override
   public void handleExceptionForDropTable(TableDefinition tabDef, Exception e) throws Exception {
      throw e;
   }

   private void generateValues_UVHValuesForRevert() throws Exception {
      DataObject dataObject = DataAccess.get("UVHValues", (Criteria)null);
      Iterator iterator = dataObject.getRows("UVHValues");
      logger.log(Level.INFO, "generateValuesForNewUVGColumn_REVERT :: dataObject :: {0}", dataObject);

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String tableName = (String)row.get("TABLE_NAME");
         if (null == tableName) {
            logger.log(Level.SEVERE, "UVHValues Revert: TableName is  null for {0}", row);
         } else {
            Long tableId = this.getTableID(tableName);
            if (null == tableId) {
               logger.log(Level.INFO, "UVHValues Revert: Unable to find TableID for {0}", row);
            } else {
               row.set("TABLE_ID", tableId);
               dataObject.updateRow(row);
            }
         }
      }

      logger.log(Level.INFO, "UVHValues Revert: generateValuesFor TableID :: dataObject :: [{0}]", dataObject);
      DataAccess.update(dataObject);
   }

   private void generateValues_UVHValues() throws Exception {
      DataObject dataObject = DataAccess.get("UVHValues", (Criteria)null);
      Iterator iterator = dataObject.getRows("UVHValues");
      logger.log(Level.INFO, "generateValuesForNewUVGColumn :: dataObject :: {0}", dataObject);

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String tableName = null;
         String columnName = null;
         if (row.getTableDefinition().hasColumn("TABLE_ID")) {
            Long tableId = (Long)row.get("TABLE_ID");
            if (tableId != null) {
               tableName = this.tableIdVsTableName.get(tableId);
               if (tableName == null) {
                  tableName = this.getTableName(tableId);
               }
            }
         }

         String uvhPattern = (String)row.get("PATTERN");
         String[] patternVals = uvhPattern.split(":");
         if (tableName == null) {
            tableName = patternVals[0];
         }

         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td != null) {
            ColumnDefinition cd = null;
            if (patternVals.length > 1) {
               columnName = patternVals[1];
               cd = td.getColumnDefinitionByName(columnName);
            }

            if (cd == null) {
               cd = this.getSingleUVHColumn(td);
               columnName = cd != null ? cd.getColumnName() : null;
            }

            row.set("TABLE_NAME", tableName);
            row.set("COLUMN_NAME", columnName);
            dataObject.updateRow(row);
         }
      }

      logger.log(Level.INFO, "generateValuesFor Table, Column columns::\tdataObject :: [{0}]", dataObject);
      DataAccess.update(dataObject);
   }

   private long getTableID(String tableName) throws SQLException, QueryConstructionException {
      Connection c = null;
      Statement s = null;
      ResultSet rs = null;

      try {
         c = RelationalAPI.getInstance().getConnection();
         s = c.createStatement();
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("TableDetails"));
         sq.addSelectColumn(Column.getColumn("TableDetails", "TABLE_ID"));
         sq.setCriteria(new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0));
         String sql = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getSQLForSelect(sq);
         logger.log(Level.INFO, "Going to execute the SQL :: [{0}]", sql);
         rs = s.executeQuery(sql);
         if (rs.next()) {
            return rs.getLong(1);
         }
      } finally {
         try {
            if (rs != null) {
               rs.close();
            }
         } catch (Exception var24) {
            var24.printStackTrace();
         }

         try {
            if (s != null) {
               s.close();
            }
         } catch (Exception var23) {
            var23.printStackTrace();
         }

         try {
            if (c != null) {
               c.close();
            }
         } catch (Exception var22) {
            var22.printStackTrace();
         }
      }

      return -1L;
   }

   private String getTableName(Long tableId) throws Exception {
      SelectQuery sq = new SelectQueryImpl(new Table("TableDetails"));
      sq.addSelectColumn(Column.getColumn("TableDetails", "TABLE_ID"));
      sq.addSelectColumn(Column.getColumn("TableDetails", "TABLE_NAME"));
      Criteria criteria = new Criteria(Column.getColumn("TableDetails", "TABLE_ID"), tableId, 0);
      sq.setCriteria(criteria);
      logger.log(
         Level.INFO,
         "Going to execute this SelectQuery --> {0}",
         new Object[]{RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getSQLForSelect(sq)}
      );
      DataObject data = DataAccess.get(sq);
      String tableName = (String)data.getFirstRow("TableDetails").get("TABLE_NAME");
      this.tableIdVsTableName.put(tableId, tableName);
      return tableName;
   }

   private ColumnDefinition getSingleUVHColumn(TableDefinition tDef) throws Exception {
      for (ColumnDefinition colDef : (ArrayList)tDef.getColumnList()) {
         String uvgName = colDef.getUniqueValueGeneration().getGeneratorName();
         if (uvgName != null) {
            logger.info("Returning ColumnDefinition from getSingleUVHColumn method");
            return colDef;
         }
      }

      logger.info("Returning null from getSingleUVHColumn method");
      return null;
   }

   private void installWeekColumn() throws Exception {
      AlterTableQuery aq1 = new AlterTableQueryImpl("Calendar");
      aq1.renameColumn("WEEK_OF_MONTH", "WEEK");
      logger.log(Level.INFO, "Going to execute the AlterTableQuery :: [{0}]", aq1);
      DataAccess.alterTable(aq1);
      logger.log(Level.INFO, "Successfully executed the AlterTableQuery :: [{0}]", aq1);
      ColumnDefinition cd = MetaDataUtil.getTableDefinitionByName("Calendar").getColumnDefinitionByName("WEEK");
      AlterTableQuery aq2 = new AlterTableQueryImpl("Calendar");
      cd.setDataType("BIGINT");
      cd.setDefaultValue(new Integer(-1));
      aq2.modifyColumn(cd.getColumnName(), cd);
      logger.log(Level.INFO, "Going to execute the AlterTableQuery :: [{0}]", aq2);
      DataAccess.alterTable(aq2, false);
      logger.log(Level.INFO, "Successfully executed the AlterTableQuery :: [{0}]", aq2);
   }

   private void revertWeekColumn() throws Exception {
      AlterTableQuery aq1 = new AlterTableQueryImpl("Calendar");
      aq1.renameColumn("WEEK", "WEEK_OF_MONTH");
      logger.log(Level.INFO, "Going to execute the AlterTableQuery :: [{0}]", aq1);
      DataAccess.alterTable(aq1);
      logger.log(Level.INFO, "Successfully executed the AlterTableQuery :: [{0}]", aq1);
      ColumnDefinition cd = MetaDataUtil.getTableDefinitionByName("Calendar").getColumnDefinitionByName("WEEK_OF_MONTH");
      AlterTableQuery aq2 = new AlterTableQueryImpl("Calendar");
      cd.setDataType("INTEGER");
      cd.setDefaultValue(new Integer(-1));
      aq2.modifyColumn(cd.getColumnName(), cd);
      logger.log(Level.INFO, "Going to execute the AlterTableQuery :: [{0}]", aq2);
      DataAccess.alterTable(aq2, false);
      logger.log(Level.INFO, "Successfully executed the AlterTableQuery :: [{0}]", aq2);
   }
}
