package com.zoho.mickey.tools.crypto;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.RowIterator;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.dt.DTKeyModifier;
import com.zoho.mickey.dt.DefaultDTKeyModifier;
import com.zoho.mickey.exception.KeyModificationException;
import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;

public class ECTagModifierUtil {
   static Logger out = Logger.getLogger(ECTagModifierUtil.class.getName());
   private static ECTagPrePostHandler handler = null;
   private static String dbType = null;
   private static Map<String, String> diffMap = new HashMap<>();
   private static ConfTree configTree = null;
   static String confFilePath = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "key_modifier.conf";
   private static Map<String, DTKeyModifier> dtVsModifierClass = new HashMap<>();
   private static String newKey = null;
   private static ECTagModifierStatus statusObj = null;
   private static String topicName = "ECTagModifier";

   public static void modifyECTag(String newTag) throws KeyModificationException {
      try {
         newKey = newTag;
         dbType = PersistenceInitializer.getConfigurationValue("DBName");
         if (!dbType.equalsIgnoreCase("postgres") && !dbType.equalsIgnoreCase("mysql")) {
            throw new KeyModificationException("ECTag migration has been supported only for Postgres and Mysql!!");
         }

         initializeConfiguration();
         initializePrePostHandler();
         if (isHandlerExists()) {
            handler.preHandle();
            out.info("pre handler is called");
         }

         startECTagMigration();
         if (isHandlerExists()) {
            handler.postHandle(true);
            out.info("post handler is called");
         }
      } catch (Exception var9) {
         throw new KeyModificationException("Exception while modifying the ECTag " + var9.getMessage(), var9);
      } finally {
         try {
            PersistenceInitializer.stopDB();
            if (isHandlerExists()) {
               handler.postHandle(false);
               out.info("post handler is called");
            }
         } catch (Exception var8) {
            throw new KeyModificationException("Exception while stopping the database " + var8.getMessage(), var8);
         }
      }
   }

   private static boolean isHandlerExists() {
      return handler != null;
   }

   public static void initializeConfiguration() throws Exception {
      File keyModifierConf = new File(System.getProperty("key.modifier.config.file.path", confFilePath));
      if (!keyModifierConf.exists()) {
         out.info("key_modifier.conf file not found...");
      } else {
         configTree = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(keyModifierConf.getCanonicalPath())).build();
         out.info("key_modifier.conf file is initialized");
         out.info("configurations:: " + configTree);
      }

      initializeDTModifiers(configTree);
      validateDTModifiers(dtVsModifierClass);
   }

   public static String getNewKey() {
      return newKey;
   }

   protected static void validateDTModifiers(Map<String, DTKeyModifier> dtVsModifierClass) throws Exception {
      if (getDTKeyModifier("SCHAR") == null || getDTKeyModifier("SBLOB") == null) {
         throw new Exception(" DTKeyModifier has not been implemented for basic database encryption datatype (ie) schar, sblob");
      }
   }

   protected static void initializeDTModifiers(ConfTree confTree) throws Exception {
      Properties dbProps = PersistenceInitializer.getConfigurationProps(dbType);
      dbProps.setProperty("ECTag", newKey);
      if (confTree == null) {
         DTKeyModifier keyModifier = (DTKeyModifier)Class.forName(DefaultDTKeyModifier.class.getName()).newInstance();
         keyModifier.initialize(dbProps);
         dtVsModifierClass.put("schar", keyModifier);
         dtVsModifierClass.put("sblob", keyModifier);
      } else {
         List<String> dataTypes = Arrays.asList(confTree.get("migrate.dt").split(","));
         String className = null;

         for (String dataType : dataTypes) {
            dataType = dataType.trim();
            className = confTree.get(dbType + "." + dataType + ".dtkeymodifier");
            if (className == null) {
               className = confTree.get(dataType + ".dtkeymodifier");
            }

            DTKeyModifier modifier = (DTKeyModifier)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
            modifier.initialize(dbProps);
            dtVsModifierClass.put(dataType, modifier);
         }
      }

      out.info("dtVsModifierClass :: " + dtVsModifierClass);
   }

   public static String getConfigurationValue(String configName) {
      return configTree != null ? configTree.get(configName) : null;
   }

   private static void initializePrePostHandler() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String className = getConfigurationValue("key.modifier.prepost.handler");
      if (className == null) {
         className = DefaultECTagPrePostHandler.class.getName();
      }

      if (className != null) {
         out.info("key.modifier.prepost.handler ::: " + className);
         handler = (ECTagPrePostHandler)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      }
   }

   public static DTKeyModifier getDTKeyModifier(String dataType) {
      if (DataTypeUtil.isEDT(dataType)) {
         DataTypeDefinition dt = DataTypeManager.getDataTypeDefinition(dataType);
         dataType = dt.getBaseType();
      }

      return dtVsModifierClass.get(dataType.toLowerCase(Locale.ENGLISH));
   }

   private static void startECTagMigration() throws Exception {
      TableDefinition auditTable = getAuditTableDefinition();
      if (MetaDataUtil.getTableDefinitionByName(auditTable.getTableName()) != null) {
         DataAccess.dropTable(auditTable.getTableName());
         out.info("Audit table dropped");
      }

      DataAccess.createTable("Persistence", auditTable);
      out.info("Audit table created");
      List<String> tableNames = MetaDataUtil.getTableNamesInDefinedOrder();
      statusObj = new ECTagModifierStatus();
      statusObj.initialize(tableNames);
      statusObj.setCurrentStatus(8);
      Messenger.publish(topicName, statusObj);

      try {
         DTKeyModifier modifier = null;
         List<String> colNames = null;
         ColumnDefinition colDef = null;
         String dataType = null;
         TableDefinition tabDef = null;
         int processedTableCount = 0;

         for (String tableName : tableNames) {
            statusObj.setProcessingTableName(tableName);
            tabDef = MetaDataUtil.getTableDefinitionByName(tableName);

            for (String colName : new ArrayList(tabDef.getColumnNames())) {
               colDef = tabDef.getColumnDefinitionByName(colName);
               dataType = colDef.getDataType();
               if (colDef.isEncryptedColumn()) {
                  modifier = getDTKeyModifier(dataType);
                  if (modifier != null) {
                     statusObj.setProcessingColumnName(colName);
                     statusObj.setCurrentStatus(1);
                     Messenger.publish(topicName, statusObj);
                     modifier.changeKey(tableName, colName);
                     if (getConfigurationValue("run.sanity") != null && getConfigurationValue("run.sanity").equals("true")) {
                        modifier.sanitize(tableName, colName, diffMap);
                     }

                     statusObj.setCurrentStatus(7);
                     Messenger.publish(topicName, statusObj);
                  }
               }
            }

            statusObj.setCompletedTableCount(++processedTableCount);
            Messenger.publish(topicName, statusObj);
         }

         if (!diffMap.isEmpty()) {
            out.severe("Diff identified:: " + diffMap);
            throw new Exception("There is difference in the encrypted data!!. Please check logs for diff map!!");
         } else {
            dropTempColumn();
            statusObj.setCurrentStatus(9);
            Messenger.publish(topicName, statusObj);
         }
      } catch (Exception var13) {
         out.severe("Error while reencrypting with new ectag:: " + var13.getMessage());
         var13.printStackTrace();

         try {
            revertData();
         } catch (Exception var12) {
            var12.printStackTrace();
         }

         throw var13;
      }
   }

   private static void dropTempColumn() throws SQLException {
      try {
         DataObject dobj = DataAccess.get("ECMStatus", new Criteria(new Column("ECMStatus", "STATUS"), 6, 0));
         if (!dobj.isEmpty()) {
            RowIterator itr = (RowIterator)dobj.getRows("ECMStatus");
            Row row = null;
            String tableName = null;
            String columnName = null;
            TableDefinition td = null;
            ColumnDefinition cd = null;
            DTKeyModifier modifier = null;

            while (itr.hasNext()) {
               row = (Row)itr.next();
               tableName = (String)row.get("TABLENAME");
               columnName = (String)row.get("COLUMNNAME");
               td = MetaDataUtil.getTableDefinitionByName(tableName);
               cd = td.getColumnDefinitionByName(columnName);
               modifier = getDTKeyModifier(cd.getDataType());
               modifier.cleanUp(tableName, columnName, true);
            }
         }
      } catch (Exception var8) {
         throw new SQLException("Exception while dropping the temp column ", var8);
      }
   }

   private static void revertData() throws Exception {
      try {
         DataObject dobj = DataAccess.get("ECMStatus", (Criteria)null);
         if (!dobj.isEmpty()) {
            RowIterator itr = (RowIterator)dobj.getRows("ECMStatus");
            Row row = null;
            String tableName = null;
            String columnName = null;
            TableDefinition td = null;
            ColumnDefinition cd = null;
            DTKeyModifier modifier = null;

            while (itr.hasNext()) {
               row = (Row)itr.next();
               tableName = (String)row.get("TABLENAME");
               columnName = (String)row.get("COLUMNNAME");
               td = MetaDataUtil.getTableDefinitionByName(tableName);
               cd = td.getColumnDefinitionByName(columnName);
               modifier = getDTKeyModifier(cd.getDataType());
               modifier.cleanUp(tableName, columnName, false);
            }
         }
      } catch (Exception var8) {
         throw new SQLException("Exception while dropping the temp column ", var8);
      }
   }

   public static void addStatusRow(String tableName, String columnName) throws DataAccessException {
      DataObject dob = new WritableDataObject();
      Row row = new Row("ECMStatus");
      row.set("TABLENAME", tableName);
      row.set("COLUMNNAME", columnName);
      row.set("STATUS", 1);
      dob.addRow(row);
      DataAccess.add(dob);
      out.info("stating migration for the table:: " + tableName + " col name:: " + columnName);
   }

   public static void updateStatus(String tableName, String columnName, int status) throws DataAccessException {
      UpdateQuery uq = new UpdateQueryImpl("ECMStatus");
      uq.setUpdateColumn("STATUS", status);
      Criteria cri = new Criteria(new Column("ECMStatus", "TABLENAME"), tableName, 0);
      cri = cri.and(new Criteria(new Column("ECMStatus", "COLUMNNAME"), columnName, 0));
      uq.setCriteria(cri);
      DataAccess.update(uq);
      out.info("status " + status + " update for the table " + tableName + " of the column : " + columnName);
   }

   private static TableDefinition getAuditTableDefinition() throws MetaDataException {
      TableDefinition td = new TableDefinition();
      PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
      td.setTableName("ECMStatus");
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setColumnName("TABLENAME");
      colDef.setDataType("CHAR");
      colDef.setMaxLength(255);
      td.addColumnDefinition(colDef);
      ColumnDefinition colDef1 = new ColumnDefinition();
      colDef1.setColumnName("COLUMNNAME");
      colDef1.setDataType("CHAR");
      colDef1.setMaxLength(255);
      td.addColumnDefinition(colDef1);
      pk.setTableName(td.getTableName());
      pk.setName(td.getTableName() + "_PK");
      pk.addColumnName(colDef.getColumnName());
      pk.addColumnName(colDef1.getColumnName());
      td.setPrimaryKey(pk);
      ColumnDefinition c1 = new ColumnDefinition();
      c1.setColumnName("STATUS");
      c1.setDataType("INTEGER");
      c1.setDefaultValue(1);
      td.addColumnDefinition(c1);
      td.setModuleName("Persitence");
      return td;
   }
}
