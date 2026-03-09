package com.adventnet.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataInfo;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.util.DCManager;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.ds.Record;
import com.zoho.mickey.ds.RecordCollectors;
import com.zoho.mickey.ds.Records;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SchemaBrowserUtil {
   private static final Logger LOGGER = Logger.getLogger(SchemaBrowserUtil.class.getName());
   private static boolean isReady = false;
   private static boolean canAppend = false;

   private SchemaBrowserUtil() throws Exception {
   }

   public static boolean isReady() {
      return isReady;
   }

   public static void addSBApplicationsForDD(DataDictionary dd) throws DataAccessException {
      String templateMetaHandler = dd.getTemplateMetaHandler() != null ? dd.getTemplateMetaHandler().getClass().getName() : null;
      DataObject data = DataAccess.get("SB_Applications", new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), dd.getName(), 0));
      Row row = data.getRow("SB_Applications");
      if (row == null) {
         row = new Row("SB_Applications");
         row.set(2, dd.getName());
         row.set(3, dd.getDescription());
         row.set("TEMPLATE_META_HANDLER", templateMetaHandler);
         row.set("DC_TYPE", dd.getDynamicColumnType());
         data.addRow(row);
         DataAccess.add(data);
      }
   }

   public static DataObject getSBDO() throws DataAccessException {
      return getData(true);
   }

   public static void setReady(boolean ready) {
      isReady = ready;
   }

   public static boolean isDDExists(String moduleName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), moduleName, 2);
      SelectQuery selectQuery = QueryConstructor.get("SB_Applications", criteria);
      List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
      return !records.isEmpty();
   }

   private static Object getApplicationID(String applicationName, DataObject data) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), applicationName, 0);
      Row sbRow = data.getRow("SB_Applications", c);
      if (sbRow != null) {
         return sbRow.get("APPL_ID");
      } else {
         SelectQuery selectQuery = QueryConstructor.get("SB_Applications", c);
         List<Record> sbRecord = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
         return sbRecord.isEmpty() ? null : sbRecord.get(0).getLong("APPL_ID");
      }
   }

   private static Long getTableID(String tableName) throws DataAccessException {
      Column col = Column.getColumn("TableDetails", "TABLE_NAME");
      Criteria ct = new Criteria(col, tableName, 0);
      SelectQuery selectQuery = QueryConstructor.get("TableDetails", ct);
      List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
      return records.isEmpty() ? null : records.get(0).getLong("TABLE_ID");
   }

   private static Object getTableID(String tableName, DataObject data) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0);
      Row tableRow = data.getRow("TableDetails", c);
      if (tableRow != null) {
         Object tableID_DO = tableRow.get("TABLE_ID");
         if (tableID_DO != null) {
            return tableID_DO;
         }
      }

      try {
         Object tableID_MetaData = MetaDataUtil.getTableDefinitionByName(tableName).getTableID();
         if (tableID_MetaData != null) {
            return tableID_MetaData;
         }
      } catch (MetaDataException var5) {
         throw new DataAccessException(var5);
      }

      return getTableID(tableName);
   }

   private static Object getColumnID(String tableName, String columnName, DataObject data) throws DataAccessException {
      Object columnID_DO = getColumnID1(getTableID(tableName, data), columnName, data);
      if (columnID_DO != null) {
         return columnID_DO;
      } else {
         try {
            Object columnID_MetaData = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName).getColumnID();
            if (columnID_MetaData != null) {
               return columnID_MetaData;
            }
         } catch (MetaDataException var5) {
            throw new DataAccessException(var5);
         }

         return getColumnID(tableName, columnName);
      }
   }

   private static Object getColumnID1(Object tableID, String columnName, DataObject data) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("ColumnDetails", "COLUMN_NAME"), columnName, 0);
      c = c.and(new Criteria(Column.getColumn("ColumnDetails", "TABLE_ID"), tableID, 0));
      Row columnRow = data.getRow("ColumnDetails", c);
      return columnRow == null ? null : columnRow.get("COLUMN_ID");
   }

   public static void addTableDefinitionInDO(String ddName, TableDefinition td, DataObject data) throws DataAccessException, MetaDataException {
      Object applID = getApplicationID(ddName, data);
      String tableName = td.getTableName();
      Row tableRow = new Row("TableDetails");
      tableRow.set("TABLE_NAME", tableName);
      tableRow.set("TABLE_DESC", td.getDescription());
      tableRow.set("APPL_ID", applID);
      tableRow.set("DISPLAY_NAME", td.getDisplayName());
      tableRow.set("SYSTEM", td.isSystem());
      tableRow.set("CREATETABLE", td.creatable());
      tableRow.set("ISTEMPLATE", td.isTemplate());
      tableRow.set("DC_TYPE", td.getDynamicColumnType());
      tableRow.set(
         "DIRTYWRITECHECKCOLS",
         null != td.getDirtyWriteCheckColumnNames()
            ? td.getDirtyWriteCheckColumnNames().toString().substring(1, td.getDirtyWriteCheckColumnNames().toString().length() - 1)
            : null
      );
      tableRow.set("TIP", null != td.getTemplateInstancePatternName() ? td.getTemplateInstancePatternName() : null);
      DataAccess.generateValues(tableRow);
      Object tableID = tableRow.get(1);
      if (!tableID.equals(td.getTableID())) {
         if (td.getTableID() != null) {
            LOGGER.log(
               Level.WARNING,
               "addTableDefinitionsInDO :: TABLE_ID for table [{0}] is being over-written from [{1}] to [{2}]",
               new Object[]{td.getTableName(), td.getTableID(), tableID}
            );
         }

         td.setTableID((Long)tableRow.get(1));
      }

      data.addRow(tableRow);
      List<String> colNames = td.getColumnNames();

      for (int i = 0; i < colNames.size(); i++) {
         Row colRow = new Row("ColumnDetails");
         String columnName = colNames.get(i);
         ColumnDefinition colDef = td.getColumnDefinitionByName(columnName);
         setColumnAttributesInRow(colDef, colRow, tableID);
         data.addRow(colRow);
         DataAccess.generateValues(colRow);
         Object columnID = colRow.get(1);
         if (!columnID.equals(colDef.getColumnID())) {
            if (colDef.getColumnID() != null) {
               LOGGER.log(
                  Level.WARNING,
                  "addTableDefinitionsInDO :: COLUMN_ID for column [{0}] in table [{1}] is being over-written from [{2}] to [{3}]",
                  new Object[]{colDef.getColumnName(), colDef.getTableName(), colDef.getColumnID(), columnID}
               );
            }

            colDef.setColumnID((Long)columnID);
         }

         AllowedValues alv = colDef.getAllowedValues();
         boolean addAllowedValuesInDO = false;
         if (DataTypeUtil.isEDT(colDef.getDataType())) {
            if (alv != null && !alv.equals(DataTypeManager.getDataTypeDefinition(colDef.getDataType()).getAllowedValues())) {
               addAllowedValuesInDO = true;
            }
         } else {
            addAllowedValuesInDO = true;
         }

         if (alv != null && addAllowedValuesInDO) {
            if (alv.getFromVal() == null && alv.getToVal() == null) {
               String pattern = alv.getPattern();
               if (pattern != null) {
                  Row dataRow = new Row("AllowedPattern");
                  dataRow.set(1, columnID);
                  dataRow.set(2, pattern);
                  data.addRow(dataRow);
               } else {
                  List valuesList = alv.getValueList();
                  if (valuesList != null) {
                     for (int k = 0; k < valuesList.size(); k++) {
                        Row dataRow = new Row("AllowedValues");
                        dataRow.set(1, columnID);
                        dataRow.set(2, valuesList.get(k).toString());
                        data.addRow(dataRow);
                     }
                  }
               }
            } else {
               Row dataRow = new Row("RangeValues");
               dataRow.set(1, columnID);
               dataRow.set(2, alv.getFromVal().toString());
               dataRow.set(3, alv.getToVal().toString());
               data.addRow(dataRow);
            }
         }
      }

      PrimaryKeyDefinition pkDef = td.getPrimaryKey();
      List pkColumnList = null;
      if (pkDef != null) {
         pkColumnList = pkDef.getColumnList();
         Row constDefRow = new Row("ConstraintDefinition");
         constDefRow.set(2, pkDef.getName());
         constDefRow.set(3, tableID);
         DataAccess.generateValues(constDefRow);
         Long id = (Long)constDefRow.get(1);
         if (!id.equals(pkDef.getID())) {
            if (pkDef.getID() != null) {
               LOGGER.log(
                  Level.WARNING,
                  "addTableDefinitionsInDO :: The constraint ID for the PK [{0}] is being changed from [{1}] to [{2}]",
                  new Object[]{pkDef.getName(), pkDef.getID(), id}
               );
            }

            pkDef.setID(id);
         }

         data.addRow(constDefRow);

         for (int i = 0; i < pkColumnList.size(); i++) {
            Row pkDefRow = new Row("PKDefinition");
            pkDefRow.set(2, constDefRow.get("CONSTRAINT_ID"));
            pkDefRow.set(1, getColumnID(tableName, (String)pkColumnList.get(i), data));
            pkDefRow.set(3, new Integer(i + 1));
            data.addRow(pkDefRow);
         }
      }

      List fkDefList = td.getForeignKeyList();
      if (!fkDefList.isEmpty()) {
         for (int i = 0; i < fkDefList.size(); i++) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkDefList.get(i);
            Row constDefRow = new Row("ConstraintDefinition");
            constDefRow.set(2, fkDef.getName());
            constDefRow.set(3, tableID);
            DataAccess.generateValues(constDefRow);
            Long id = (Long)constDefRow.get(1);
            if (!id.equals(fkDef.getID())) {
               if (fkDef.getID() != null) {
                  LOGGER.log(
                     Level.WARNING,
                     "addTableDefinitionsInDO :: The constraint ID for the FK [{0}] is being changed from [{1}] to [{2}]",
                     new Object[]{fkDef.getName(), fkDef.getID(), id}
                  );
               }

               fkDef.setID(id);
            }

            data.addRow(constDefRow);
            Object fkDefConstID = constDefRow.get(1);
            Row fkDefRow = new Row("FKDefinition");
            fkDefRow.set(1, fkDefConstID);
            Boolean isBidirectional = fkDef.isBidirectional();
            fkDefRow.set(4, isBidirectional);
            String fkDesc = fkDef.getDescription();
            if (fkDesc != null) {
               fkDefRow.set(5, fkDesc);
            }

            fkDefRow.set(3, fkDef.getConstraintsAsString());
            String masterTableName = fkDef.getMasterTableName();
            String slaveTableName = fkDef.getSlaveTableName();
            Object masterId = getTableID(masterTableName, data);
            Object slaveId = getTableID(slaveTableName, data);
            fkDefRow.set(2, masterId);
            data.addRow(fkDefRow);
            List fkColumns = fkDef.getForeignKeyColumns();
            Object localColId = null;
            Object refColId = null;

            for (int m = 0; m < fkColumns.size(); m++) {
               ForeignKeyColumnDefinition fkDefColDef = (ForeignKeyColumnDefinition)fkColumns.get(m);
               ColumnDefinition colDefx = fkDefColDef.getLocalColumnDefinition();
               localColId = getColumnID(slaveTableName, colDefx.getColumnName(), data);
               colDefx = fkDefColDef.getReferencedColumnDefinition();
               refColId = getColumnID(masterTableName, colDefx.getColumnName(), data);
               Row fkColDefRow = new Row("FKColumnDefinition");
               fkColDefRow.set(1, fkDefConstID);
               fkColDefRow.set(2, localColId);
               fkColDefRow.set(3, refColId);
               fkColDefRow.set(4, new Integer(m + 1));
               data.addRow(fkColDefRow);
            }
         }
      }

      List ukDefList = td.getUniqueKeys();
      if (ukDefList != null) {
         for (int i = 0; i < ukDefList.size(); i++) {
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)ukDefList.get(i);
            Row constDefRowx = new Row("ConstraintDefinition");
            constDefRowx.set(2, ukDef.getName());
            constDefRowx.set(3, tableID);
            DataAccess.generateValues(constDefRowx);
            Object consId = constDefRowx.get(1);
            if (!consId.equals(ukDef.getID())) {
               if (ukDef.getID() != null) {
                  LOGGER.log(
                     Level.WARNING,
                     "addTableDefinitionsInDO :: The constraint ID for the UK [{0}] is being changed from [{1}] to [{2}]",
                     new Object[]{ukDef.getName(), ukDef.getID(), consId}
                  );
               }

               ukDef.setID((Long)consId);
            }

            data.addRow(constDefRowx);
            List ukColList = ukDef.getColumns();

            for (int m = 0; m < ukColList.size(); m++) {
               Object ukColumnID = getColumnID(tableName, (String)ukColList.get(m), data);
               Row ukDefRow = new Row("UniqueKeyDefinition");
               ukDefRow.set(1, consId);
               ukDefRow.set(2, ukColumnID);
               ukDefRow.set(3, new Integer(m + 1));
               data.addRow(ukDefRow);
            }
         }
      }

      List indexes = td.getIndexes();
      if (indexes != null) {
         for (int i = 0; i < indexes.size(); i++) {
            IndexDefinition idxDef = (IndexDefinition)indexes.get(i);
            Row constDefRowx = new Row("ConstraintDefinition");
            constDefRowx.set(2, idxDef.getName());
            constDefRowx.set(3, tableID);
            DataAccess.generateValues(constDefRowx);
            Object consId = constDefRowx.get(1);
            if (!consId.equals(idxDef.getID())) {
               if (idxDef.getID() != null) {
                  LOGGER.log(
                     Level.WARNING,
                     "addTableDefinitionsInDO :: The constraint ID for the IDX [{0}] is being changed from [{1}] to [{2}]",
                     new Object[]{idxDef.getName(), idxDef.getID(), consId}
                  );
               }

               idxDef.setID((Long)consId);
            }

            data.addRow(constDefRowx);
            List<IndexColumnDefinition> idxColDefList = idxDef.getColumnDefnitions();

            for (int idx = 0; idx < idxColDefList.size(); idx++) {
               IndexColumnDefinition icd = idxColDefList.get(idx);
               Row idxDefRow = new Row("IndexDefinition");
               idxDefRow.set(1, consId);
               idxDefRow.set(2, getColumnID(tableName, icd.getColumnName(), data));
               idxDefRow.set(3, new Integer(idx + 1));
               idxDefRow.set("SIZE", icd.getSize());
               idxDefRow.set("ISASCENDING", icd.isAscending());
               idxDefRow.set("ISNULLSFIRST", icd.isNullsFirst());
               data.addRow(idxDefRow);
            }
         }
      }
   }

   public static DataObject getDOForDataDictionary(DataDictionary dataDictionary) throws DataAccessException, MetaDataException {
      String moduleName = dataDictionary.getName();
      DataObject ddDO = null;
      List<TableDefinition> tabledefns = dataDictionary.getTableDefinitions();
      TableDefinition td = null;
      int size = tabledefns.size();
      ddDO = DataAccess.constructDataObject();
      String templateMetaHandler = dataDictionary.getTemplateMetaHandler() != null ? dataDictionary.getTemplateMetaHandler().getClass().getName() : null;
      String dcType = dataDictionary.getDynamicColumnType();
      Row dataRow = null;
      dataRow = new Row("SB_Applications");
      dataRow.set(2, dataDictionary.getName());
      dataRow.set(3, dataDictionary.getDescription());
      dataRow.set("TEMPLATE_META_HANDLER", templateMetaHandler);
      dataRow.set("DC_TYPE", dcType);
      ddDO.addRow(dataRow);

      for (int i = 0; i < size; i++) {
         td = tabledefns.get(i);
         addTableDefinitionInDO(dataDictionary.getName(), td, ddDO);
      }

      return ddDO;
   }

   public static void loadAllDDs(DataObject sbDO) throws Exception {
      if (sbDO == null) {
         sbDO = getSBDO();
      }

      DataDictionary dd = null;
      SelectQuery sq = new SelectQueryImpl(new Table("SB_Applications"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      TableDefinition td = MetaDataUtil.getTableDefinitionByName("Module");
      sq.addJoin(new Join("SB_Applications", "Module", new String[]{"APPL_NAME"}, new String[]{"MODULENAME"}, 2));
      sq.addSortColumn(new SortColumn(Column.getColumn("Module", "MODULEORDER"), true));
      sq.setCriteria(new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), new String[]{"MetaPersistence"}, 9));
      Map tableIDVsTableName = new HashMap();
      Map columnIDVsColumnName = new HashMap();
      DataObject sbApplDO = DataAccess.get(sq);
      Iterator iterator = sbApplDO.getRows("SB_Applications");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String moduleName = (String)row.get("APPL_NAME");
         DataDictionary ddFromMetaData = MetaDataUtil.getDataDictionary(moduleName);
         if (ddFromMetaData == null) {
            LOGGER.log(Level.INFO, "Loading module :: [" + moduleName + "]");
            dd = getDataDictionary(sbDO, moduleName, tableIDVsTableName, columnIDVsColumnName);
            LOGGER.log(Level.FINER, "DataDictionary being added to moduleName {0} is {1}", new Object[]{moduleName, dd});
            MetaDataUtil.addDataDictionaryConfiguration(dd);
            LOGGER.log(Level.FINE, "DataDictionary for the module :: [{0}] has been loaded sucessfully.", moduleName);
         }
      }
   }

   public static void loadAllDDs() throws Exception {
      loadAllDDs(null);
   }

   public static void loadAllModuleDDInMetaDataInfo(MetaDataInfo metaDataInfo) throws DataAccessException, MetaDataException {
      Map tableIDVsTableName = new HashMap();
      Map columnIDVsColumnName = new HashMap();
      DataObject sbDO = getData(null, true);
      Iterator iterator = sbDO.getRows("SB_Applications");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String moduleName = (String)row.get("APPL_NAME");
         DataDictionary dd = getDataDictionary(sbDO, moduleName, tableIDVsTableName, columnIDVsColumnName);
         LOGGER.log(Level.INFO, "DataDictionary being added to moduleName {0} is {1}", new Object[]{moduleName, dd});
         metaDataInfo.addDataDictionaryConfiguration(dd);
      }
   }

   public static DataDictionary getDataDictionary(String moduleName) throws DataAccessException, MetaDataException {
      return getDataDictionary(null, moduleName, new HashMap(), new HashMap());
   }

   static DataDictionary getDataDictionary(DataObject data, String moduleName, Map tableIDVsTableName, Map columnIDVsColumnName) throws DataAccessException, MetaDataException {
      DataDictionary dd = null;
      LOGGER.log(Level.FINER, "Fetching dd for module : " + moduleName);
      if (data == null) {
         data = getSBDO();
      }

      Criteria criteria = new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), moduleName, 2);
      Row applnRow = null;
      Iterator iterator = data.getRows("SB_Applications", criteria);
      if (iterator.hasNext()) {
         applnRow = (Row)iterator.next();
         dd = new DataDictionary((String)applnRow.get("APPL_NAME"), false);
         dd.setDescription((String)applnRow.get("APPL_DESC"));
         dd.setTemplateMetaHandler((String)applnRow.get("TEMPLATE_META_HANDLER"));
         dd.setDynamicColumnType((String)applnRow.get("DC_TYPE"));
         iterator = data.getRows("TableDetails", applnRow);

         while (iterator.hasNext()) {
            Row tRow = (Row)iterator.next();
            String tableName = (String)tRow.get("TABLE_NAME");
            tableIDVsTableName.put(tRow.get("TABLE_ID"), tableName);
            if (dd.getTableDefinitionByName(tableName) == null) {
               TableDefinition tabDef = getTableDefinition(tableName, dd, data, tRow, tableIDVsTableName, columnIDVsColumnName);
               dd.addTableDefinition(tabDef);
            }
         }

         return dd;
      } else {
         LOGGER.log(Level.FINER, "There is no such module named " + moduleName + " in schema browser");
         return null;
      }
   }

   private static Row getTableRow(String tableName, DataObject data) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 2);
      Row row = data.getRow("TableDetails", criteria);
      return row != null ? row : row;
   }

   public static TableDefinition getTableDefinition(DataObject data, Row tRow) throws DataAccessException, MetaDataException {
      TableDefinition td = getTableDefinition(tRow, null);
      Map columnIDVsColumnName = addColumnDefinitionsInTableDefinition(data, tRow, td);
      addConstraintDefinition(data, tRow, td, null, columnIDVsColumnName, new HashMap());
      return td;
   }

   public static TableDefinition getTableDefinition(Row tRow, String tableName) {
      tableName = tableName == null ? (String)tRow.get("TABLE_NAME") : tableName;
      Boolean isSystem = (Boolean)tRow.get("SYSTEM");
      Boolean creatable = (Boolean)tRow.get("CREATETABLE");
      Boolean isTemplate = (Boolean)tRow.get("ISTEMPLATE");
      TableDefinition tabDef = new TableDefinition(isSystem, creatable, (String)tRow.get("DIRTYWRITECHECKCOLS"));
      tabDef.setTemplate(isTemplate);
      tabDef.setTableName(tableName);
      tabDef.setDisplayName((String)tRow.get("DISPLAY_NAME"));
      tabDef.setDescription((String)tRow.get("TABLE_DESC"));
      tabDef.setTableID((Long)tRow.get("TABLE_ID"));
      tabDef.setDynamicColumnType((String)tRow.get("DC_TYPE"));
      tabDef.setTemplateInstancePatternName((String)tRow.get("TIP"));
      return tabDef;
   }

   public static ColumnDefinition getColumnDefinition(Row cRow, String tableName) throws DataAccessException, MetaDataException {
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setColumnID((Long)cRow.get("COLUMN_ID"));
      String columnName = (String)cRow.get("COLUMN_NAME");
      colDef.setTableName(tableName);
      colDef.setColumnName(columnName);
      String dataType = (String)cRow.get("DATA_TYPE");
      if (dataType.startsWith("DECIMAL")) {
         if (dataType.indexOf(",") >= 0) {
            String precision = dataType.substring(dataType.indexOf(",") + 1, dataType.indexOf(")"));
            colDef.setPrecision(new Integer(precision.trim()));
         } else {
            colDef.setPrecision(new Integer(2));
         }

         dataType = "DECIMAL";
      }

      if (DataTypeUtil.isUDT(dataType)) {
         DataTypeDefinition dt = DataTypeManager.getDataTypeDefinition(dataType);
         colDef.setMaxLength(dt.getMaxLength());
         colDef.setPrecision(dt.getPrecision());
         colDef.setAllowedValues(dt.getAllowedValues());
      }

      Integer maxSize = (Integer)cRow.get("MAX_SIZE");
      if (maxSize != null) {
         colDef.setMaxLength(maxSize);
      }

      colDef.setDataType(dataType);
      int sqlType = QueryUtil.getJavaSQLType(dataType);
      colDef.setSQLType(sqlType);
      colDef.setDefaultValue(cRow.get("DEFAULT_VALUE"));
      colDef.setDescription((String)cRow.get("COLUMN_DESC"));
      colDef.setDisplayName((String)cRow.get("DISPLAY_NAME"));
      colDef.setNullable((Boolean)cRow.get("ISNULLABLE"));
      String generationName = (String)cRow.get("GENERATOR_NAME");
      String genClass = null;
      if (generationName != null) {
         UniqueValueGeneration generation = new UniqueValueGeneration();
         if (generationName.indexOf("/") > 0) {
            String[] genDetails = generationName.split("/");
            generationName = genDetails[0];
            genClass = genDetails[1];
         }

         generation.setGeneratorName(generationName);
         generation.setNameColumn((String)cRow.get("NAME_COLUMN"));
         generation.setInstanceSpecificSequenceGenerator((Boolean)cRow.get("IS_INSTANCESPECIFIC_SEQGEN"));
         if (genClass != null) {
            generation.setGeneratorClass(genClass);
         }

         colDef.setUniqueValueGeneration(generation);
      }

      colDef.setDynamic((Boolean)cRow.get("IS_DYNAMIC"));
      colDef.setPhysicalColumn((String)cRow.get("PHYSICAL_COLUMN"));
      return colDef;
   }

   public static Map addColumnDefinitionsInTableDefinition(DataObject data, Row tRow, TableDefinition tabDef) throws DataAccessException, MetaDataException {
      Map columnIDVsColumnName = new HashMap();
      String tableName = tabDef.getTableName();
      Iterator iterator2 = data.getRows("ColumnDetails", tRow);

      while (iterator2.hasNext()) {
         Row cRow = (Row)iterator2.next();
         ColumnDefinition colDef = getColumnDefinition(cRow, tableName);
         columnIDVsColumnName.put(cRow.get("COLUMN_ID"), colDef.getColumnName());
         addAllowedValuesInColDefinition(data, cRow, colDef);
         colDef.init();
         tabDef.addColumnDefinition(colDef);
      }

      return columnIDVsColumnName;
   }

   public static void addAllowedValuesInColDefinition(DataObject data, Row cRow, ColumnDefinition colDef) throws DataAccessException, MetaDataException {
      String dataType = colDef.getDataType();
      if (DataTypeUtil.isEDT(dataType)) {
         DataTypeDefinition udt = DataTypeManager.getDataTypeDefinition(dataType);
         dataType = udt.getBaseType();
      }

      AllowedValues allowed = null;
      Iterator rangeIterator = data.getRows("RangeValues", cRow);
      if (rangeIterator.hasNext()) {
         Row rangeRow = (Row)rangeIterator.next();
         allowed = new AllowedValues();
         String fromVal = (String)rangeRow.get("RANGE_FROM");
         Object setVal = MetaDataUtil.convertToCorrespondingDataType(fromVal, dataType);
         allowed.setFromVal(setVal);
         String toVal = (String)rangeRow.get("RANGE_TO");
         setVal = MetaDataUtil.convertToCorrespondingDataType(toVal, dataType);
         allowed.setToVal(setVal);
      } else {
         rangeIterator = data.getRows("AllowedValues", cRow);
         if (rangeIterator.hasNext()) {
            allowed = new AllowedValues();

            while (rangeIterator.hasNext()) {
               Row row = (Row)rangeIterator.next();
               Object value = row.get("VALUE");
               Object setVal = MetaDataUtil.convertToCorrespondingDataType((String)value, dataType);
               allowed.addValue(setVal);
            }
         } else {
            Iterator patternIterator = data.getRows("AllowedPattern", cRow);
            if (patternIterator.hasNext()) {
               allowed = new AllowedValues();
               Row row = (Row)patternIterator.next();
               allowed.setPattern((String)row.get("PATTERN"));
            }
         }
      }

      if (allowed != null) {
         colDef.setAllowedValues(allowed);
      }
   }

   private static void addConstraintDefinition(
      DataObject data, Row tRow, TableDefinition tabDef, DataDictionary dd, Map columnIDVsColumnName, Map tableIDVsTableName
   ) throws DataAccessException, MetaDataException {
      Iterator consIterator = data.getRows("ConstraintDefinition", tRow);

      while (consIterator.hasNext()) {
         Row consRow = (Row)consIterator.next();
         ForeignKeyDefinition fkDef = getForeignKeyDefinition(data, consRow, tabDef, dd, columnIDVsColumnName, tableIDVsTableName);
         if (fkDef != null) {
            tabDef.addForeignKey(fkDef);
         } else {
            UniqueKeyDefinition ukDef = getUniqueKeyDefinition(data, consRow, columnIDVsColumnName);
            if (ukDef != null) {
               tabDef.addUniqueKey(ukDef);
            } else {
               PrimaryKeyDefinition pkDef = getPrimaryKeyDefinition(data, consRow, tabDef, columnIDVsColumnName);
               if (pkDef != null) {
                  tabDef.setPrimaryKey(pkDef);
               } else {
                  IndexDefinition iDef = getIndexDefinition(data, consRow, columnIDVsColumnName, tabDef);
                  if (iDef != null) {
                     tabDef.addIndex(iDef);
                  }
               }
            }
         }
      }

      if (tabDef.getPrimaryKey() == null) {
         throw new MetaDataException("PrimaryKeyDefinition entry for table \"" + tabDef.getTableName() + "\" is missing in meta-data tables.");
      }
   }

   private static PrimaryKeyDefinition getPrimaryKeyDefinition(DataObject data, Row consRow, TableDefinition tabDef, Map columnIDVsColumnName) throws DataAccessException, MetaDataException {
      String tableName = tabDef.getTableName();
      String keyName = (String)consRow.get("CONSTRAINT_NAME");
      Iterator pkIterator = data.getRows("PKDefinition", consRow);
      PrimaryKeyDefinition pkDef = null;
      if (pkIterator.hasNext()) {
         TreeMap posMap = new TreeMap();
         pkDef = new PrimaryKeyDefinition();
         pkDef.setID((Long)consRow.get("CONSTRAINT_ID"));
         pkDef.setTableName(tableName);
         pkDef.setName(keyName);

         while (pkIterator.hasNext()) {
            Row pkRow = (Row)pkIterator.next();
            String columnName = (String)columnIDVsColumnName.get(pkRow.get("PK_COLUMN_ID"));
            pkRow.get("PK_ID");
            posMap.put(pkRow.get("POSITION"), columnName);
         }

         for (String colname : posMap.values()) {
            pkDef.addColumnName(colname);
         }
      }

      return pkDef;
   }

   private static ForeignKeyDefinition getForeignKeyDefinition(
      DataObject data, Row consRow, TableDefinition tabDef, DataDictionary dd, Map columnIDVsColumnName, Map tableIDVsTableName
   ) throws DataAccessException, MetaDataException {
      String tableName = tabDef.getTableName();
      String keyName = (String)consRow.get("CONSTRAINT_NAME");
      Row fetchRow = new Row("FKDefinition");
      fetchRow.set(1, consRow.get(1));
      Row fkRow = data.findRow(fetchRow);
      ForeignKeyDefinition fkDef = null;
      if (fkRow != null) {
         fkDef = new ForeignKeyDefinition();
         fkDef.setName(keyName);
         fkDef.setSlaveTableName(tableName);
         fkDef.setID((Long)consRow.get("CONSTRAINT_ID"));
         fkDef.setDescription((String)fkRow.get("FK_DESC"));
         fkDef.setBidirectional((Boolean)fkRow.get("IS_BIDIRECTIONAL"));
         String constraintStr = (String)fkRow.get("FK_CONSTRAINT");
         int constraints = getIntVal(constraintStr);
         fkDef.setConstraints(constraints);
         fkDef.setDescription((String)fkRow.get("FK_DESC"));
         Row parentRow = null;
         String masterTableName = getTableName(fkRow.get("FK_REF_TABLE_ID"));
         if (masterTableName == null) {
            masterTableName = (String)tableIDVsTableName.get(fkRow.get("FK_REF_TABLE_ID"));
            if (masterTableName == null) {
               parentRow = data.getRow("TableDetails", fkRow);
               if (parentRow == null) {
                  throw new DataAccessException(
                     "Cannot find suitable fk reference table for the table [" + tableName + "] refTableID is [" + fkRow.get("FK_REF_TABLE_ID") + "]"
                  );
               }

               masterTableName = (String)parentRow.get("TABLE_NAME");
            }
         }

         fkDef.setMasterTableName(masterTableName);
         TableDefinition refTabDef = null;
         if (masterTableName.equals(tableName)) {
            refTabDef = tabDef;
         } else {
            refTabDef = getTableDefinitionByName(masterTableName, dd);
         }

         if (refTabDef == null) {
            if (parentRow == null) {
               parentRow = data.getRow("TableDetails", fkRow);
            }

            refTabDef = getTableDefinition(masterTableName, dd, data, parentRow, tableIDVsTableName, columnIDVsColumnName);
            if (dd != null) {
               dd.addTableDefinition(refTabDef);
            }
         }

         Iterator fkColIterator = data.getRows("FKColumnDefinition", fkRow);
         TreeMap posMap = new TreeMap();

         while (fkColIterator.hasNext()) {
            Row fkColRow = (Row)fkColIterator.next();
            String locColName = (String)columnIDVsColumnName.get(fkColRow.get("FK_LOCAL_COL_ID"));
            String refColName = getColumnName(fkColRow.get("FK_REF_COL_ID"));
            if (refColName == null) {
               refColName = (String)columnIDVsColumnName.get(fkColRow.get("FK_REF_COL_ID"));
            }

            ColumnDefinition locColDef = tabDef.getColumnDefinitionByName(locColName);
            ColumnDefinition refColDef = refTabDef.getColumnDefinitionByName(refColName);
            ForeignKeyColumnDefinition fkColDef = new ForeignKeyColumnDefinition();
            fkColDef.setLocalColumnDefinition(locColDef);
            fkColDef.setReferencedColumnDefinition(refColDef);
            posMap.put(fkColRow.get("POSITION"), fkColDef);
         }

         Iterator tempIterator = posMap.values().iterator();

         while (tempIterator.hasNext()) {
            fkDef.addForeignKeyColumns((ForeignKeyColumnDefinition)tempIterator.next());
         }
      }

      return fkDef;
   }

   private static UniqueKeyDefinition getUniqueKeyDefinition(DataObject data, Row consRow, Map columnIDVsColumnName) throws DataAccessException, MetaDataException {
      String keyName = (String)consRow.get("CONSTRAINT_NAME");
      Iterator uniIterator = data.getRows("UniqueKeyDefinition", consRow);
      UniqueKeyDefinition ukDef = null;
      if (uniIterator.hasNext()) {
         TreeMap posMap = new TreeMap();
         ukDef = new UniqueKeyDefinition();
         ukDef.setName(keyName);
         ukDef.setID((Long)consRow.get("CONSTRAINT_ID"));

         while (uniIterator.hasNext()) {
            Row uRow = (Row)uniIterator.next();
            String columnName = (String)columnIDVsColumnName.get(uRow.get("COLUMN_ID"));
            posMap.put(uRow.get("POSITION"), columnName);
         }

         for (String colname : posMap.values()) {
            ukDef.addColumn(colname);
         }
      }

      return ukDef;
   }

   private static IndexDefinition getIndexDefinition(DataObject data, Row consRow, Map columnIDVsColumnName, TableDefinition td) throws DataAccessException, MetaDataException {
      String keyName = (String)consRow.get("CONSTRAINT_NAME");
      Iterator indexIterator = data.getRows("IndexDefinition", consRow);
      IndexDefinition iDef = null;
      if (indexIterator.hasNext()) {
         TreeMap posMap = new TreeMap();
         HashMap<String, Integer> sizeMap = new HashMap<>();
         HashMap<String, Boolean> isAscMap = new HashMap<>();
         HashMap<String, Boolean> isNullsFirstMap = new HashMap<>();
         iDef = new IndexDefinition();
         iDef.setID((Long)consRow.get("CONSTRAINT_ID"));
         iDef.setName(keyName);

         while (indexIterator.hasNext()) {
            Row idxRow = (Row)indexIterator.next();
            String columnName = (String)columnIDVsColumnName.get(idxRow.get("COLUMN_ID"));
            posMap.put(idxRow.get("POSITION"), columnName);
            sizeMap.put(columnName, (Integer)idxRow.get("SIZE"));
            isAscMap.put(columnName, (Boolean)idxRow.get("ISASCENDING"));
            isNullsFirstMap.put(columnName, (Boolean)idxRow.get("ISNULLSFIRST"));
         }

         for (String colName : posMap.values()) {
            iDef.addIndexColumnDefinition(
               new IndexColumnDefinition(td.getColumnDefinitionByName(colName), sizeMap.get(colName), isAscMap.get(colName), isNullsFirstMap.get(colName))
            );
         }
      }

      return iDef;
   }

   public static void clearCache() {
   }

   public static TableDefinition getTableDefinition(String tableName) throws DataAccessException, MetaDataException {
      TableDefinition tabDef = null;
      tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      if (tabDef != null) {
         return tabDef;
      } else {
         DataObject tableData = getTableData(tableName);
         return getTableDefinition(tableName, null, tableData, tableData.getRow("TableDetails"), new HashMap(), new HashMap());
      }
   }

   private static TableDefinition getTableDefinition(
      String tableName, DataDictionary dd, DataObject data, Row tRow, Map tableIDVsTableName, Map columnIDVsColumnName
   ) throws DataAccessException, MetaDataException {
      if (dd != null && dd.getTableDefinitionByName(tableName) != null) {
         return dd.getTableDefinitionByName(tableName);
      } else {
         TableDefinition tabDef = null;
         tabDef = getTableDefinition(tRow, tableName);
         tabDef.setModuleName(dd.getName());
         if (tabDef.getDynamicColumnType() == null) {
            tabDef.setDynamicColumnType(dd.getDynamicColumnType());
         }

         columnIDVsColumnName.putAll(addColumnDefinitionsInTableDefinition(data, tRow, tabDef));
         addConstraintDefinition(data, tRow, tabDef, dd, columnIDVsColumnName, tableIDVsTableName);
         return tabDef;
      }
   }

   private static DataObject getTableData(String tableName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0, false);
      return getData(criteria, false);
   }

   static DataObject getData(boolean includeSB) throws DataAccessException {
      List<String> tableNames = new ArrayList<>(10);
      if (includeSB) {
         tableNames.add("SB_Applications");
      }

      tableNames.add("TableDetails");
      tableNames.add("ColumnDetails");
      tableNames.add("RangeValues");
      tableNames.add("AllowedValues");
      tableNames.add("ConstraintDefinition");
      tableNames.add("UniqueKeyDefinition");
      tableNames.add("PKDefinition");
      tableNames.add("FKDefinition");
      tableNames.add("FKColumnDefinition");
      tableNames.add("IndexDefinition");
      tableNames.add("AllowedPattern");
      DataObject tableDO = new WritableDataObject();
      int count = 0;

      for (String tableName : tableNames) {
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         sq.addSelectColumn(Column.getColumn(null, "*"));
         if (tableName.equals("TableDetails")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("TableDetails", "TABLE_ORDER"), true));
         } else if (tableName.equals("ColumnDetails")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("ColumnDetails", "COLUMN_ID"), true));
         } else if (tableName.equals("ConstraintDefinition")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("ConstraintDefinition", "CONSTRAINT_ID"), true));
         } else if (tableName.equals("UniqueKeyDefinition")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("UniqueKeyDefinition", "POSITION"), true));
         } else if (tableName.equals("IndexDefinition")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("IndexDefinition", "POSITION"), true));
         }

         DataObject dataObject = DataAccess.get(sq, false);
         count += dataObject.size(tableName);
         tableDO.append(dataObject);
      }

      return tableDO;
   }

   public static DataObject getData(Criteria criteria, boolean includeSB) throws DataAccessException {
      List tableNames = new ArrayList(10);
      if (includeSB) {
         tableNames.add("SB_Applications");
      }

      tableNames.add("TableDetails");
      tableNames.add("ColumnDetails");
      tableNames.add("RangeValues");
      tableNames.add("AllowedValues");
      tableNames.add("ConstraintDefinition");
      tableNames.add("UniqueKeyDefinition");
      tableNames.add("PKDefinition");
      tableNames.add("FKDefinition");
      tableNames.add("FKColumnDefinition");
      tableNames.add("IndexDefinition");
      tableNames.add("AllowedPattern");
      List optionalTableNames = new ArrayList(5);
      optionalTableNames.add("RangeValues");
      optionalTableNames.add("ConstraintDefinition");
      optionalTableNames.add("AllowedValues");
      optionalTableNames.add("UniqueKeyDefinition");
      optionalTableNames.add("PKDefinition");
      optionalTableNames.add("FKDefinition");
      optionalTableNames.add("FKColumnDefinition");
      optionalTableNames.add("IndexDefinition");
      optionalTableNames.add("AllowedPattern");
      SelectQuery query = QueryConstructor.get(tableNames, optionalTableNames, criteria);
      query.addSortColumn(new SortColumn(Column.getColumn("TableDetails", "TABLE_ORDER"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("ColumnDetails", "COLUMN_ID"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("ConstraintDefinition", "CONSTRAINT_ID"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("UniqueKeyDefinition", "POSITION"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("IndexDefinition", "POSITION"), true));

      try {
         if (getTableDefinition("ColumnDetails").hasColumn("IS_DYNAMIC")) {
            query.addSortColumn(new SortColumn(Column.getColumn("ColumnDetails", "IS_DYNAMIC"), true));
         }
      } catch (MetaDataException var6) {
         throw new DataAccessException(var6.getMessage(), var6);
      }

      return DataAccess.get(query, false);
   }

   private static void addAllowedValuesInDO(AllowedValues allowValues, Row columnRow, DataObject tableData) throws DataAccessException {
      Iterator allIterator = null;
      if (allowValues != null) {
         List allowedValuesList = allowValues.getValueList();
         if (allowedValuesList != null && allowedValuesList.size() > 0) {
            allIterator = allowedValuesList.iterator();

            while (allIterator.hasNext()) {
               Row allowedRow = new Row("AllowedValues");
               allowedRow.set(1, columnRow.get(1));
               allowedRow.set(2, allIterator.next().toString());
               tableData.addRow(allowedRow);
            }
         }

         String pattern = allowValues.getPattern();
         if (pattern != null) {
            Row allowedRow = new Row("AllowedPattern");
            allowedRow.set(1, columnRow.get(1));
            allowedRow.set(2, pattern);
            tableData.addRow(allowedRow);
         }

         Object from = allowValues.getFromVal();
         Object to = allowValues.getToVal();
         if (from != null || to != null) {
            Row allowedRow = new Row("RangeValues");
            allowedRow.set(1, columnRow.get(1));
            allowedRow.set(2, from.toString());
            allowedRow.set(3, to.toString());
            tableData.addRow(allowedRow);
         }
      }
   }

   private static void setColumnAttributesInRow(ColumnDefinition cd, Row dataRow, Object tableId) {
      dataRow.set(3, cd.getColumnName());
      dataRow.set(2, tableId);
      dataRow.set(4, cd.getDataType());
      dataRow.set(10, new Integer(cd.getMaxLength()));
      int precision = cd.getPrecision();
      if (cd.getDataType().equals("DECIMAL")) {
         dataRow.set(4, cd.getDataType() + "(" + dataRow.get("MAX_SIZE") + "," + precision + ")");
      }

      dataRow.set(11, cd.getDisplayName());
      dataRow.set(8, cd.getDescription());
      UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
      if (uvg != null) {
         String generatorName = uvg.getGeneratorName();
         String genClass = uvg.getGeneratorClass();
         if (genClass != null) {
            generatorName = generatorName + "/" + genClass;
         }

         dataRow.set(6, generatorName);
         dataRow.set(7, uvg.getNameColumn());
         dataRow.set("IS_INSTANCESPECIFIC_SEQGEN", uvg.isInstanceSpecificSequenceGeneratorEnabled());
      } else {
         dataRow.set(6, null);
         dataRow.set(7, null);
         dataRow.set("IS_INSTANCESPECIFIC_SEQGEN", false);
      }

      if (cd.getDefaultValue() != null) {
         dataRow.set(9, cd.getDefaultValue().toString());
      } else {
         dataRow.set(9, null);
      }

      dataRow.set(5, cd.isNullable());
      dataRow.set(14, cd.isDynamic());
      dataRow.set(15, cd.getPhysicalColumn());
   }

   private static void updateAllowedValuesInDO(AllowedValues allowValues, Row columnRow, DataObject tableData, String dataType) throws DataAccessException, MetaDataException {
      Iterator allValRows = tableData.getRows("AllowedValues", columnRow);
      List allowedValuesList = null;
      if (allowValues.getValueList() == null || allowValues.getValueList().size() <= 0) {
         tableData.deleteRows("AllowedValues", columnRow);
      } else if (allValRows != null) {
         List var12 = new ArrayList(allowValues.getValueList());
         List deleteList = new ArrayList();

         while (allValRows.hasNext()) {
            Row allValRow = (Row)allValRows.next();
            Object value = MetaDataUtil.convert((String)allValRow.get("VALUE"), dataType);
            if (dataType.equals("CHAR") || dataType.equals("NCHAR")) {
               value = ((String)value).toLowerCase(Locale.ENGLISH);
            }

            if (var12.contains(value)) {
               var12.remove(value);
            } else {
               deleteList.add(allValRow);
            }
         }

         if (deleteList.size() > 0) {
            for (Row row : deleteList) {
               tableData.deleteRow(row);
            }
         }

         if (var12.size() > 0) {
            Iterator allIterator = var12.iterator();

            while (allIterator.hasNext()) {
               Row allowedRow = new Row("AllowedValues");
               allowedRow.set(1, columnRow.get(1));
               allowedRow.set(2, allIterator.next().toString());
               tableData.addRow(allowedRow);
            }
         }
      } else if (allowedValuesList != null && allowedValuesList.size() > 0) {
         Iterator allIterator = allowedValuesList.iterator();

         while (allIterator.hasNext()) {
            Row allowedRow = new Row("AllowedValues");
            allowedRow.set(1, columnRow.get(1));
            allowedRow.set(2, allIterator.next().toString());
            tableData.addRow(allowedRow);
         }
      }

      Row allPattRow = tableData.getRow("AllowedPattern", columnRow);
      String pattern = allowValues.getPattern();
      if (allPattRow != null) {
         if (pattern != null) {
            Row allowedRow = new Row("AllowedPattern");
            allowedRow.set(1, columnRow.get(1));
            allowedRow.set(2, pattern);
            tableData.updateRow(allowedRow);
         } else {
            tableData.deleteRows("AllowedPattern", columnRow);
         }
      } else if (pattern != null) {
         Row allowedRow = new Row("AllowedPattern");
         allowedRow.set(1, columnRow.get(1));
         allowedRow.set(2, pattern);
         tableData.addRow(allowedRow);
      }

      Row ranValRow = tableData.getRow("RangeValues", columnRow);
      Object from = allowValues.getFromVal();
      Object to = allowValues.getToVal();
      if (ranValRow != null) {
         if (from == null && to == null) {
            tableData.deleteRows("RangeValues", columnRow);
         } else {
            Row allowedRow = new Row("RangeValues");
            allowedRow.set(1, columnRow.get(1));
            allowedRow.set(2, from.toString());
            allowedRow.set(3, to.toString());
            tableData.updateRow(allowedRow);
         }
      } else if (from != null || to != null) {
         Row allowedRow = new Row("RangeValues");
         allowedRow.set(1, columnRow.get(1));
         allowedRow.set(2, from.toString());
         allowedRow.set(3, to.toString());
         tableData.addRow(allowedRow);
      }
   }

   public static DataObject alterTableDefinition(AlterTableQuery atq) throws MetaDataException, DataAccessException {
      String tableName = atq.getTableName();
      DataObject tableData = getTableData(tableName);
      if (tableData.isEmpty()) {
         return tableData;
      } else {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         AlterOperation ao = null;
         Object tableId = tableData.getFirstValue("TableDetails", 1);

         for (int index = 0; index < atq.getAlterOperations().size(); index++) {
            ao = atq.getAlterOperations().get(index);
            int operation = ao.getOperationType();
            Row dataRow = null;
            switch (operation) {
               case 1:
                  ColumnDefinition addColDef = (ColumnDefinition)ao.getAlterObject();
                  dataRow = new Row("ColumnDetails");
                  setColumnAttributesInRow(addColDef, dataRow, tableId);
                  DataAccess.generateValues(dataRow);
                  tableData.addRow(dataRow);
                  addColDef.setColumnID((Long)dataRow.get(1));
                  AllowedValues allowValues = addColDef.getAllowedValues();
                  if (DataTypeManager.getDataTypeDefinition(addColDef.getDataType()) == null && allowValues != null) {
                     addAllowedValuesInDO(allowValues, dataRow, tableData);
                  } else if (DataTypeUtil.isEDT(addColDef.getDataType())
                     && allowValues != null
                     && !allowValues.equals(DataTypeManager.getDataTypeDefinition(addColDef.getDataType()).getAllowedValues())) {
                     addAllowedValuesInDO(allowValues, dataRow, tableData);
                  }
                  break;
               case 2:
               case 21:
                  ColumnDefinition modColDef = (ColumnDefinition)ao.getAlterObject();
                  String modColName = modColDef.getColumnName();
                  Iterator iterator = tableData.getRows("ColumnDetails", new Criteria(Column.getColumn("ColumnDetails", "COLUMN_NAME"), modColName, 2));
                  if (!iterator.hasNext()) {
                     throw new MetaDataException("column to be modified is not in tha table's existing columns " + tableName + "." + modColName);
                  }

                  dataRow = (Row)iterator.next();
                  setColumnAttributesInRow(modColDef, dataRow, tableId);
                  tableData.updateRow(dataRow);
                  AllowedValues allowValues = modColDef.getAllowedValues();
                  if (allowValues != null) {
                     if (DataTypeUtil.isEDT(modColDef.getDataType())) {
                        if (!allowValues.equals(DataTypeManager.getDataTypeDefinition(modColDef.getDataType()).getAllowedValues())) {
                           updateAllowedValuesInDO(allowValues, dataRow, tableData, modColDef.getDataType());
                        }
                     } else {
                        updateAllowedValuesInDO(allowValues, dataRow, tableData, modColDef.getDataType());
                     }
                  } else {
                     tableData.deleteRows("AllowedValues", dataRow);
                     tableData.deleteRows("AllowedPattern", dataRow);
                     tableData.deleteRows("RangeValues", dataRow);
                  }
                  break;
               case 3:
               case 20:
                  tableData.deleteRows("ColumnDetails", new Criteria(Column.getColumn("ColumnDetails", "COLUMN_NAME"), (String)ao.getAlterObject(), 2));
                  break;
               case 4:
                  UniqueKeyDefinition ukDef = (UniqueKeyDefinition)ao.getAlterObject();
                  List columns = new ArrayList(2);
                  List uniqCols = ukDef.getColumns();
                  Iterator ucIterator = uniqCols.iterator();

                  while (ucIterator.hasNext()) {
                     columns.add(getColumnID(tableName, (String)ucIterator.next(), tableData));
                  }

                  addUniqueKey(tableData, columns, ukDef, tableId);
                  break;
               case 5:
                  String delUkName = (String)ao.getAlterObject();
                  tableData.deleteRows("ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), delUkName, 2));
                  break;
               case 6:
                  ForeignKeyDefinition fkDef = (ForeignKeyDefinition)ao.getAlterObject();
                  String masterTableName = fkDef.getMasterTableName();
                  DataObject masterTableDO = getTableData(masterTableName);
                  Row constdef = new Row("ConstraintDefinition");
                  constdef.set(2, fkDef.getName());
                  constdef.set(3, tableId);
                  DataAccess.generateValues(constdef);
                  tableData.addRow(constdef);
                  Long fkid = (Long)constdef.get("CONSTRAINT_ID");
                  fkDef.setID(fkid);
                  dataRow = new Row("FKDefinition");
                  dataRow.set(1, fkid);
                  Object masterId = masterTableDO.getFirstValue("TableDetails", "TABLE_ID");
                  dataRow.set(2, masterId);
                  dataRow.set(4, fkDef.isBidirectional());
                  dataRow.set(5, fkDef.getDescription());
                  dataRow.set(3, fkDef.getConstraintsAsString());
                  tableData.addRow(dataRow);
                  List<String> lc = fkDef.getFkColumns();
                  List<String> rc = fkDef.getFkRefColumns();
                  Object localColId = null;
                  Object refColId = null;

                  for (int m = 0; m < lc.size(); m++) {
                     localColId = getColumnID(tableName, lc.get(m), tableData);
                     refColId = getColumnID(fkDef.getMasterTableName(), rc.get(m), getTableData(fkDef.getMasterTableName()));
                     dataRow = new Row("FKColumnDefinition");
                     dataRow.set(1, fkid);
                     dataRow.set(2, localColId);
                     dataRow.set(3, refColId);
                     dataRow.set(4, new Integer(m + 1));
                     tableData.addRow(dataRow);
                  }
                  break;
               case 7:
               case 8:
               case 11:
                  tableData.deleteRows(
                     "ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), ao.getAlterObject(), 2)
                  );
                  break;
               case 9:
                  if (!atq.isExecutable()) {
                     break;
                  }

                  PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)ao.getAlterObject();
                  pkDef.setID(td.getPrimaryKey().getID());
                  Object pk_id = pkDef.getID();
                  Row pkConstraintRow = new Row("ConstraintDefinition");
                  pkConstraintRow.set(2, pkDef.getName());
                  pkConstraintRow.set(3, tableId);
                  tableData.addRow(pkConstraintRow);
                  Iterator iteratorx = pkDef.getColumnList().iterator();

                  for (int i = 1; iteratorx.hasNext(); i++) {
                     String colName = (String)iteratorx.next();
                     Row colRow = tableData.getRow("ColumnDetails", new Criteria(Column.getColumn("ColumnDetails", "COLUMN_NAME"), colName, 0));
                     Long colID = (Long)colRow.get(1);
                     Row newPkRow = new Row("PKDefinition");
                     newPkRow.set(2, pkConstraintRow.get(1));
                     newPkRow.set(1, colID);
                     newPkRow.set(3, i);
                     tableData.addRow(newPkRow);
                  }
                  break;
               case 10:
                  IndexDefinition idxDef = (IndexDefinition)ao.getAlterObject();
                  List idxColumns = new ArrayList(2);
                  List idxCols = idxDef.getColumns();
                  Iterator idxIterator = idxCols.iterator();

                  while (idxIterator.hasNext()) {
                     idxColumns.add(getColumnID(tableName, (String)idxIterator.next(), tableData));
                  }

                  addIndexKey(tableData, idxColumns, idxDef, tableId);
                  break;
               case 12:
               case 22:
                  String[] names = (String[])ao.getAlterObject();
                  Iterator iterator = tableData.getRows("ColumnDetails", new Criteria(Column.getColumn("ColumnDetails", "COLUMN_NAME"), names[0], 2));
                  if (!iterator.hasNext()) {
                     throw new MetaDataException("Column to be renamed is not exist in the table " + tableName + "." + names[0]);
                  }

                  dataRow = (Row)iterator.next();
                  dataRow.set(3, names[1]);
                  tableData.updateRow(dataRow);
                  break;
               case 13: {
                  String newTableName = (String)ao.getAlterObject();
                  Row tableRow = tableData.getRow("TableDetails");
                  tableRow.set(3, newTableName);
                  tableData.updateRow(tableRow);
                  break;
               }
               case 14:
                  ForeignKeyDefinition fk = (ForeignKeyDefinition)ao.getAlterObject();
                  DataObject referenceTableDO = getTableData(fk.getMasterTableName());
                  Criteria cr = new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), fk.getName(), 0);
                  Row ro = tableData.getRow("ConstraintDefinition", cr);
                  Long fkID = (Long)ro.get("CONSTRAINT_ID");
                  cr = new Criteria(Column.getColumn("FKDefinition", "FK_CONSTRAINT_ID"), fkID, 0);
                  Row r = tableData.getRow("FKDefinition", cr);
                  r.set("FK_REF_TABLE_ID", referenceTableDO.getRow("TableDetails").get("TABLE_ID"));
                  r.set("IS_BIDIRECTIONAL", fk.isBidirectional());
                  r.set("FK_DESC", fk.getDescription());
                  r.set("FK_CONSTRAINT", fk.getConstraintsAsString());
                  tableData.updateRow(r);
                  cr = new Criteria(Column.getColumn("FKColumnDefinition", "FK_CONSTRAINT_ID"), fkID, 0);
                  tableData.deleteRows("FKColumnDefinition", cr);
                  List<String> refCols = fk.parentColumnNames();
                  List<String> locCols = fk.childColumnNames();

                  for (int i = 0; i < refCols.size(); i++) {
                     Long locColID = getColumnID(tableName, locCols.get(i));
                     Long refColID = getColumnID(fk.getMasterTableName(), refCols.get(i));
                     Row rw = new Row("FKColumnDefinition");
                     rw.set("FK_CONSTRAINT_ID", fkID);
                     rw.set("FK_LOCAL_COL_ID", locColID);
                     rw.set("FK_REF_COL_ID", refColID);
                     rw.set("POSITION", i + 1);
                     tableData.addRow(rw);
                  }
                  break;
               case 15:
                  UniqueKeyDefinition uk = (UniqueKeyDefinition)ao.getAlterObject();
                  Row constarintRow = tableData.getRow(
                     "ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), uk.getName(), 2)
                  );
                  Long ukId = (Long)constarintRow.get("CONSTRAINT_ID");
                  tableData.deleteRows("UniqueKeyDefinition", new Criteria(Column.getColumn("UniqueKeyDefinition", "UNIQUE_CONS_ID"), ukId, 0));
                  List<String> ukCols = uk.getColumns();

                  for (int i = 0; i < ukCols.size(); i++) {
                     Row ukDefRow = new Row("UniqueKeyDefinition");
                     ukDefRow.set("UNIQUE_CONS_ID", ukId);
                     ukDefRow.set("COLUMN_ID", getColumnID(tableName, ukCols.get(i), tableData));
                     ukDefRow.set(3, i + 1);
                     tableData.addRow(ukDefRow);
                  }
                  break;
               case 16:
                  IndexDefinition indexDef = (IndexDefinition)ao.getAlterObject();
                  Row constarintRow = tableData.getRow(
                     "ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), indexDef.getName(), 2)
                  );
                  Long idxId = (Long)constarintRow.get("CONSTRAINT_ID");
                  tableData.deleteRows("IndexDefinition", new Criteria(Column.getColumn("IndexDefinition", "INDEX_CONS_ID"), idxId, 0));
                  List<IndexColumnDefinition> idxColDefList = indexDef.getColumnDefnitions();

                  for (int idx = 0; idx < idxColDefList.size(); idx++) {
                     IndexColumnDefinition icd = idxColDefList.get(idx);
                     Object idxColId = null;
                     Row idxDefRow = new Row("IndexDefinition");
                     idxDefRow.set(1, idxId);
                     idxDefRow.set(2, getColumnID(tableName, icd.getColumnName(), tableData));
                     idxDefRow.set(3, new Integer(idx + 1));
                     idxDefRow.set("SIZE", icd.getSize());
                     idxDefRow.set("ISASCENDING", icd.isAscending());
                     idxDefRow.set("ISNULLSFIRST", icd.isNullsFirst());
                     tableData.addRow(idxDefRow);
                  }
                  break;
               case 17:
                  PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])ao.getAlterObject())[1];
                  String oldPKName = ((Object[])ao.getAlterObject())[0].toString();
                  Row constarintRow = tableData.getRow(
                     "ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), oldPKName, 2)
                  );
                  Long pkId = (Long)constarintRow.get("CONSTRAINT_ID");
                  constarintRow.set("CONSTRAINT_NAME", pk.getName());
                  tableData.updateRow(constarintRow);
                  tableData.deleteRows("PKDefinition", new Criteria(Column.getColumn("PKDefinition", "PK_ID"), pkId, 0));
                  List<String> pkCols = pk.getColumnList();

                  for (int i = 0; i < pkCols.size(); i++) {
                     Row pkRow = new Row("PKDefinition");
                     pkRow.set("PK_ID", pkId);
                     pkRow.set("PK_COLUMN_ID", getColumnID(tableName, pkCols.get(i), tableData));
                     pkRow.set("POSITION", i + 1);
                     tableData.addRow(pkRow);
                  }
                  break;
               case 18: {
                  Properties tableProp = (Properties)ao.getAlterObject();
                  Row tableRow = tableData.getRow("TableDetails");

                  for (String key : tableProp.keySet()) {
                     if (key.equals("description")) {
                        String newDesc = tableProp.getProperty(key);
                        tableRow.set("TABLE_DESC", newDesc.isEmpty() ? null : newDesc);
                     } else if (key.equals("display-name")) {
                        String newDisplayName = tableProp.getProperty(key);
                        tableRow.set("DISPLAY_NAME", newDisplayName);
                     } else if (key.equals("createtable")) {
                        boolean createTable = Boolean.valueOf(tableProp.getProperty(key));
                        tableRow.set("CREATETABLE", createTable);
                     } else if (key.equals("modulename")) {
                        String newModuleName = tableProp.getProperty(key);
                        Object appl_id = getApplicationID(newModuleName, tableData);
                        if (appl_id == null) {
                           throw new MetaDataException("Entry for module \"" + newModuleName + "\" not exists in " + "SB_Applications" + " table.");
                        }

                        tableRow.set("APPL_ID", appl_id);
                     } else if (key.equals("dc-type")) {
                        String oldDCType = td.getDynamicColumnType();
                        String newDCType = tableProp.getProperty(key);
                        if (newDCType.isEmpty()) {
                           newDCType = null;
                        }

                        if (oldDCType != null && !oldDCType.equals("nodc") && (newDCType == null || newDCType.equals("nodc"))) {
                           tableData.deleteRows("ColumnDetails", new Criteria(Column.getColumn("ColumnDetails", "IS_DYNAMIC"), true, 0));
                        }

                        tableRow.set("DC_TYPE", newDCType);
                     }
                  }

                  tableData.updateRow(tableRow);
                  break;
               }
               case 19:
                  ColumnDefinition addDyColDef = (ColumnDefinition)ao.getAlterObject();
                  dataRow = new Row("ColumnDetails");
                  setColumnAttributesInRow(addDyColDef, dataRow, tableId);
                  DataAccess.generateValues(dataRow);
                  tableData.addRow(dataRow);
                  addDyColDef.setColumnID((Long)dataRow.get(1));
                  AllowedValues dyAllowValues = addDyColDef.getAllowedValues();
                  if (DataTypeManager.getDataTypeDefinition(addDyColDef.getDataType()) == null && dyAllowValues != null) {
                     addAllowedValuesInDO(dyAllowValues, dataRow, tableData);
                  } else if (DataTypeUtil.isEDT(addDyColDef.getDataType())
                     && dyAllowValues != null
                     && !dyAllowValues.equals(DataTypeManager.getDataTypeDefinition(addDyColDef.getDataType()).getAllowedValues())) {
                     addAllowedValuesInDO(dyAllowValues, dataRow, tableData);
                  }
            }
         }

         return tableData;
      }
   }

   private static void addIndexKey(DataObject data, List columns, IndexDefinition idxDef, Object tableId) throws DataAccessException {
      Row constdef = new Row("ConstraintDefinition");
      constdef.set(2, idxDef.getName());
      constdef.set(3, tableId);
      DataAccess.generateValues(constdef);
      Long consId = (Long)constdef.get(1);
      idxDef.setID(consId);
      data.addRow(constdef);
      Row dataRow = null;
      List<IndexColumnDefinition> idxColDefList = idxDef.getColumnDefnitions();

      for (int idx = 0; idx < idxColDefList.size(); idx++) {
         IndexColumnDefinition icd = idxColDefList.get(idx);
         Row idxDefRow = new Row("IndexDefinition");
         idxDefRow.set(1, consId);
         idxDefRow.set(2, columns.get(idx));
         idxDefRow.set(3, new Integer(idx + 1));
         idxDefRow.set("SIZE", icd.getSize());
         idxDefRow.set("ISASCENDING", icd.isAscending());
         idxDefRow.set("ISNULLSFIRST", icd.isNullsFirst());
         data.addRow(idxDefRow);
      }
   }

   private static void addUniqueKey(DataObject data, List columns, UniqueKeyDefinition ukDef, Object tableId) throws DataAccessException {
      String constraintName = ukDef.getName();
      Row constdef = new Row("ConstraintDefinition");
      DataAccess.generateValues(constdef);
      Long consId = (Long)constdef.get("CONSTRAINT_ID");
      ukDef.setID(consId);
      constdef.set(2, constraintName);
      constdef.set(3, tableId);
      data.addRow(constdef);
      Row dataRow = null;

      for (int m = 0; m < columns.size(); m++) {
         dataRow = new Row("UniqueKeyDefinition");
         dataRow.set(1, consId);
         dataRow.set(2, columns.get(m));
         dataRow.set(3, m + 1);
         data.addRow(dataRow);
      }
   }

   private static TableDefinition getTableDefinitionByName(String tableName, DataDictionary dd) throws MetaDataException {
      TableDefinition td = null;
      td = dd != null ? dd.getTableDefinitionByName(tableName) : null;
      if (td == null) {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      }

      return td;
   }

   public static int getIntVal(String constraintStr) throws MetaDataException {
      if (constraintStr.equalsIgnoreCase("ON-DELETE-CASCADE")) {
         return 1;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-SET-DEFAULT")) {
         return 3;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-SET-NULL")) {
         return 2;
      } else if (constraintStr.equalsIgnoreCase("ON-DELETE-RESTRICT")) {
         return 0;
      } else {
         throw new MetaDataException("Unknown fk-constraint specified \"" + constraintStr + "\"");
      }
   }

   public static void fillTableOrderInDO(DataObject dataObject) throws DataAccessException {
      dataObject = DataAccess.fillGeneratedValues(dataObject);
      Iterator iterator = dataObject.getRows("TableDetails");

      while (iterator.hasNext()) {
         Row tableRow = (Row)iterator.next();
         Long tableId = (Long)tableRow.get(1);
         long tableOrder = tableId * 10L;
         tableRow.set("TABLE_ORDER", new Long(tableOrder));
      }
   }

   static List updateSBWithPCData(DataObject pcDO) throws DataAccessException, MetaDataException {
      throw new MetaDataException("Don't use SBCache use MetaDataUtil instead.");
   }

   static void dumpData() throws DataAccessException, MetaDataException {
      throw new MetaDataException("Don't use SBCache use MetaDataUtil instead.");
   }

   public static void init() throws DataAccessException {
      LOGGER.log(Level.WARNING, "Don't use this method, use getSBDO instead.");
   }

   private static String getTableName(Object tableID) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("TableDetails", "TABLE_ID"), tableID, 0);
      SelectQuery selectQuery = QueryConstructor.get("TableDetails", c);
      List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
      return records.isEmpty() ? null : records.get(0).getString("TABLE_NAME");
   }

   private static String getColumnName(Object columnID) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("ColumnDetails", "COLUMN_ID"), columnID, 0);
      SelectQuery selectQuery = QueryConstructor.get("ColumnDetails", c);
      List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
      return records.isEmpty() ? null : records.get(0).getString("COLUMN_NAME");
   }

   private static Long getColumnID(String tableName, String columnName) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0);
      c = c.and(Column.getColumn("ColumnDetails", "COLUMN_NAME"), columnName, 0);
      SelectQuery selectQuery = QueryConstructor.get("ColumnDetails", c);
      List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
      return records.isEmpty() ? null : records.get(0).getLong("COLUMN_ID");
   }

   public static String getOriginalContraintName(String constraintName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_NAME"), constraintName, 0);
         SelectQuery selectQuery = QueryConstructor.get("ConstraintDefinition", c);
         List<Record> records = (List<Record>)Records.query(selectQuery).collect(RecordCollectors.toReadOnlyList());
         return records.isEmpty() ? null : records.get(0).getString("ACTUAL_CONSTRAINT_NAME");
      } catch (DataAccessException var4) {
         return null;
      }
   }

   public static Map<String, Map<String, List<ColumnDefinition>>> getAllDynamicColumnDetails() throws DataAccessException, MetaDataException {
      List<String> tableNames = new ArrayList<>(2);
      tableNames.add("TableDetails");
      tableNames.add("ColumnDetails");
      Criteria criteria = new Criteria(new Column("ColumnDetails", "IS_DYNAMIC"), true, 0);
      DataObject tableDO = DataAccess.get(tableNames, criteria);
      Map<String, Map<String, List<ColumnDefinition>>> dyCols = new HashMap<>();

      for (String dcType : DCManager.getDCTypes()) {
         dyCols.put(dcType, new HashMap<>());
      }

      Iterator tableRows = tableDO.getRows("TableDetails");

      while (tableRows.hasNext()) {
         Row tableRow = (Row)tableRows.next();
         String tableName = (String)tableRow.get("TABLE_NAME");
         String dcType = MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnType();
         dyCols.get(dcType).put(tableName, MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnList());
      }

      return dyCols;
   }

   public static HashMap getPatternValues(String urlLocation) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ConfFile"));
      HashMap patternVsValue = null;

      try {
         query.addSelectColumn(Column.getColumn("UVHValues", "*"));
         Join confToUVHValues = new Join("ConfFile", "UVHValues", new String[]{"FILEID"}, new String[]{"FILEID"}, 2);
         query.addJoin(confToUVHValues);
         Column urlCol = Column.getColumn("ConfFile", "URL");
         Criteria urlCriteria = new Criteria(urlCol, "*" + urlLocation, 2);
         query.setCriteria(urlCriteria);
         LOGGER.log(Level.INFO, " Query  to fetch uvh pattern  :" + RelationalAPI.getInstance().getSelectSQL(query));
         DataObject sqlDO = DataAccess.get(query);
         if (sqlDO.size("UVHValues") > 0) {
            patternVsValue = new HashMap();
            Iterator keyiter = sqlDO.get("UVHValues", "PATTERN");
            Iterator valueiter = sqlDO.get("UVHValues", "GENVALUES");

            while (keyiter.hasNext()) {
               patternVsValue.put(keyiter.next(), valueiter.next());
            }
         }

         return patternVsValue;
      } catch (Exception var9) {
         var9.printStackTrace();
         throw var9;
      }
   }

   public static DataObject getData(Long... tableIDs) throws DataAccessException {
      Criteria tableCR = new Criteria(Column.getColumn("TableDetails", "TABLE_ID"), tableIDs, 8);
      Criteria columnCR = new Criteria(Column.getColumn("ColumnDetails", "TABLE_ID"), tableIDs, 8);
      new Criteria(Column.getColumn("ConstraintDefinition", "TABLE_ID"), tableIDs, 8);
      Table sbAppTable = Table.getTable("SB_Applications");
      Table tbDetailTable = Table.getTable("TableDetails");
      Table colDetailTable = Table.getTable("ColumnDetails");
      Table rangeValTable = Table.getTable("RangeValues");
      Table allowedValTable = Table.getTable("AllowedValues");
      Table allowedPatTable = Table.getTable("AllowedPattern");
      Table constDefTable = Table.getTable("ConstraintDefinition");
      Table uniqueDefTable = Table.getTable("UniqueKeyDefinition");
      Table pkDefTable = Table.getTable("PKDefinition");
      Table indexDefTable = Table.getTable("IndexDefinition");
      Table fkDefTable = Table.getTable("FKDefinition");
      Table fkColumnDefTable = Table.getTable("FKColumnDefinition");
      Join sbAppToTableJoin = new Join(sbAppTable, tbDetailTable, new String[]{"APPL_ID"}, new String[]{"APPL_ID"}, 1);
      Join tableToColJoin = new Join(tbDetailTable, colDetailTable, new String[]{"TABLE_ID"}, new String[]{"TABLE_ID"}, 1);
      Join tableToConsDefJoin = new Join(tbDetailTable, constDefTable, new String[]{"TABLE_ID"}, new String[]{"TABLE_ID"}, 1);
      Join consDefToUniqueDefJoin = new Join(constDefTable, uniqueDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"UNIQUE_CONS_ID"}, 1);
      Join consDefToPkDefJoin = new Join(constDefTable, pkDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"PK_ID"}, 1);
      Join consDefToFkDefJoin = new Join(constDefTable, fkDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"FK_CONSTRAINT_ID"}, 1);
      Join fkDefTofkColDefJoin = new Join(fkDefTable, fkColumnDefTable, new String[]{"FK_CONSTRAINT_ID"}, new String[]{"FK_CONSTRAINT_ID"}, 2);
      Join colToRangeJoin = new Join(colDetailTable, rangeValTable, new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1);
      Join colToAllValJoin = new Join(colDetailTable, allowedValTable, new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1);
      Join colToAllPatJoin = new Join(colDetailTable, allowedPatTable, new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1);
      SelectQuery query = new SelectQueryImpl(tbDetailTable);
      query.addSelectColumn(new Column("TableDetails", "*"));
      query.addSortColumn(new SortColumn(Column.getColumn("TableDetails", "TABLE_ORDER"), true));
      query.setCriteria(tableCR);
      DataObject tableInfoDO = DataAccess.get(query, false);
      Set<Long> appIDs = new HashSet<>();
      Iterator<Row> iter = tableInfoDO.getRows("TableDetails");

      while (iter.hasNext()) {
         appIDs.add((Long)iter.next().get("APPL_ID"));
      }

      query = new SelectQueryImpl(sbAppTable);
      query.addSelectColumn(new Column("SB_Applications", "*"));
      query.setCriteria(new Criteria(Column.getColumn("SB_Applications", "APPL_ID"), appIDs.toArray(), 8));
      DataObject sbAppInfoDO = DataAccess.get(query, false);
      SelectQuery var39 = new SelectQueryImpl(colDetailTable);
      var39.addSelectColumn(new Column(null, "*"));
      var39.addSortColumn(new SortColumn(Column.getColumn("ColumnDetails", "COLUMN_ID"), true));
      var39.setCriteria(columnCR);
      var39.addJoin(colToRangeJoin);
      var39.addJoin(colToAllValJoin);
      var39.addJoin(colToAllPatJoin);
      DataObject columnDetailDO = DataAccess.get(var39, false);
      SelectQuery var40 = new SelectQueryImpl(constDefTable);
      Join CriteriaUniqueJoin = new Join(constDefTable, uniqueDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"UNIQUE_CONS_ID"}, 1);
      Join CriteriaPkJoin = new Join(constDefTable, pkDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"PK_ID"}, 1);
      Join CriteriaIndexJoin = new Join(constDefTable, indexDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"INDEX_CONS_ID"}, 1);
      Join CriteriaFKJoin = new Join(constDefTable, fkDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"FK_CONSTRAINT_ID"}, 1);
      Join CriteriafkColDefJoin = new Join(constDefTable, fkColumnDefTable, new String[]{"CONSTRAINT_ID"}, new String[]{"FK_CONSTRAINT_ID"}, 1);
      var40.addSelectColumn(new Column(null, "*"));
      var40.addJoin(CriteriaUniqueJoin);
      var40.addJoin(CriteriaPkJoin);
      var40.addJoin(CriteriaIndexJoin);
      var40.addJoin(CriteriaFKJoin);
      var40.addJoin(CriteriafkColDefJoin);
      var40.setCriteria(new Criteria(Column.getColumn("ConstraintDefinition", "TABLE_ID"), tableIDs, 8));
      var40.addSortColumn(new SortColumn(Column.getColumn("ConstraintDefinition", "CONSTRAINT_ID"), true));
      var40.addSortColumn(new SortColumn(Column.getColumn("PKDefinition", "POSITION"), true));
      DataObject combinedDefDO = DataAccess.get(var40);
      WritableDataObject returnDO = new WritableDataObject();
      returnDO.append(tableInfoDO);
      returnDO.append(sbAppInfoDO);
      returnDO.append(columnDetailDO);
      returnDO.append(combinedDefDO);
      returnDO.clearOperations();
      returnDO.addJoin(sbAppToTableJoin);
      returnDO.addJoin(tableToColJoin);
      returnDO.addJoin(tableToConsDefJoin);
      returnDO.addJoin(consDefToUniqueDefJoin);
      returnDO.addJoin(consDefToPkDefJoin);
      returnDO.addJoin(consDefToFkDefJoin);
      returnDO.addJoin(fkDefTofkColDefJoin);
      returnDO.addJoin(colToRangeJoin);
      returnDO.addJoin(colToAllValJoin);
      returnDO.addJoin(colToAllPatJoin);
      return returnDO;
   }
}
