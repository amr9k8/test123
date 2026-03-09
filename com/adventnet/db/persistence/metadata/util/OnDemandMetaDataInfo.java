package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.WritableDataObject;
import com.zoho.conf.Configuration;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class OnDemandMetaDataInfo implements MetaDataInfo {
   private static final Logger LOGGER = Logger.getLogger(OnDemandMetaDataInfo.class.getName());
   private static TableListProvider tableListProvider = null;
   private LocalMetaDataInfo localMeta = new LocalMetaDataInfo();
   private OnDemandMetaDataInfo.IdBasedIndex idBasedIndex = new OnDemandMetaDataInfo.IdBasedIndex();
   private Set<String> danglingPIDXTables = new HashSet<>();
   private static OnDemandMetaDataInfo.Depth depth;

   @Override
   public Set getAllModuleNames() {
      return this.localMeta.getAllModuleNames();
   }

   @Override
   public synchronized void addDataDictionaryConfiguration(DataDictionary dd) throws MetaDataException {
      if (this.getDataDictionary(dd.getName()) == null) {
         this.localMeta.addDataDictionaryConfiguration(dd);
      }
   }

   @Override
   public synchronized void addTableDefinition(String moduleName, TableDefinition td) throws MetaDataException {
      if (this.localMeta.getTableDefinitionByName(td.getTableName()) != null) {
         LOGGER.log(Level.WARNING, "Table [{0}] is already loaded.Hence returning.", td.getTableName());
      } else {
         for (ForeignKeyDefinition fkDefn : td.getForeignKeyList()) {
            this.loadTableIfNeeded(fkDefn.getMasterTableName());
         }

         this.localMeta.addTableDefinition(moduleName, td);
         this.idBasedIndex.addToIndex(td);
         LOGGER.log(Level.INFO, "Added table [{0}] to OnDemandMetaDataInfo", td.getTableName());
      }
   }

   @Override
   public void validateTableDefinition(TableDefinition tableDefinition) throws MetaDataException {
      this.localMeta.validateTableDefinition(tableDefinition);
   }

   @Override
   public synchronized void alterTableDefinition(AlterTableQuery atq) throws MetaDataException {
      if (this.localMeta.getTableDefinitionByName(atq.getTableName()) != null) {
         this.localMeta.alterTableDefinition(atq);
      }
   }

   @Override
   public Enumeration getAllTableDefinitions() throws MetaDataException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List getTableDefinitions() throws MetaDataException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public DataDictionary getDataDictionary(String moduleName) throws MetaDataException {
      return this.localMeta.getDataDictionary(moduleName);
   }

   private void loadTableIfNeeded(String tableName) throws MetaDataException {
      if (tableName != null
         && tableListProvider != null
         && !this.danglingPIDXTables.contains(tableName)
         && this.localMeta.getTableDefinitionByName(tableName) == null) {
         LOGGER.log(Level.INFO, "Delegating to TableListProvider for table [{0}]", tableName);
         Collection<Long> tableIDs = tableListProvider.getTablesToBeLoaded(tableName);
         if (tableIDs != null && !tableIDs.isEmpty()) {
            this.loadTables(tableIDs);
         } else {
            LOGGER.log(Level.WARNING, "The received TableID List for table [{0}] is EMPTY", tableName);
            this.nonExistentTableHandling(tableName);
         }
      }
   }

   private void nonExistentTableHandling(String tableName) throws MetaDataException {
      try {
         boolean isLoaded = this.loadTableFromDB(tableName);
         if (!isLoaded && tableName.endsWith("_PIDX")) {
            LOGGER.log(Level.WARNING, "Adding the _PIDX Table [{0}] to Dangling List", tableName);
            this.danglingPIDXTables.add(tableName);
         }
      } catch (DataAccessException var3) {
         throw new MetaDataException("", var3);
      }
   }

   private synchronized void loadTables(Collection<Long> tableIDs) throws MetaDataException {
      LOGGER.log(Level.FINEST, "Tables to be loaded [{0}]", tableIDs);
      this.removeAlreadyLoadedTables(tableIDs);
      if (tableIDs.isEmpty()) {
         LOGGER.log(Level.WARNING, "All the specified tables [{0}] are already loaded", tableIDs);
      } else {
         try {
            this.loadTablesFromDB(tableIDs.toArray(new Long[tableIDs.size()]));
         } catch (DataAccessException var3) {
            throw new MetaDataException("", var3);
         }
      }
   }

   private void removeAlreadyLoadedTables(Collection<Long> tableIDs) throws MetaDataException {
      Iterator<Long> it = tableIDs.iterator();

      while (it.hasNext()) {
         Long tableId = it.next();
         if (this.getTableDefnFromMemory(tableId) != null) {
            it.remove();
         }
      }
   }

   private void _loadTableIfNeeded(String tableName) {
      try {
         this.loadTableIfNeeded(tableName);
      } catch (MetaDataException var3) {
         throw new RuntimeException(var3);
      }
   }

   public TableDefinition getTableDefnFromMemory(Long tableId) {
      return this.idBasedIndex.getTableDefinition(tableId);
   }

   @Override
   public TableDefinition getTableDefinitionByName(String tableName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getTableDefinitionByName(tableName);
   }

   @Override
   public ForeignKeyDefinition getForeignKeyDefinitionByName(String fkName) throws MetaDataException {
      return this.localMeta.getForeignKeyDefinitionByName(fkName);
   }

   @Override
   public List getAllRelatedTableDefinitions(String tableName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getAllRelatedTableDefinitions(tableName);
   }

   @Override
   public List getForeignKeys(String tableName1, String tableName2) throws MetaDataException {
      this.loadTableIfNeeded(tableName1);
      this.loadTableIfNeeded(tableName2);
      return this.localMeta.getForeignKeys(tableName1, tableName2);
   }

   @Override
   public String getDefinedTableName(String tableName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getDefinedTableName(tableName);
   }

   @Override
   public String getDefinedTableNameByDisplayName(String displayName) throws MetaDataException {
      return this.localMeta.getDefinedTableNameByDisplayName(displayName);
   }

   @Override
   public String getDefinedColumnName(String tableName, String columnName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getDefinedColumnName(tableName, columnName);
   }

   @Override
   public String getModuleNameOfTable(String tableName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getModuleNameOfTable(tableName);
   }

   @Override
   public synchronized void removeDataDictionaryConfiguration(String moduleName) throws MetaDataException {
      this.localMeta.removeDataDictionaryConfiguration(moduleName);
   }

   @Override
   public synchronized boolean removeTableDefinition(String tableName) throws MetaDataException {
      this.idBasedIndex.removeFromIndex(tableName);
      LOGGER.log(Level.INFO, "Removed table [{0}] from OnDemandMetaDataInfo", tableName);
      return this.localMeta.removeTableDefinition(tableName);
   }

   @Override
   public List getReferringForeignKeyDefinitions(String tableName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getReferringForeignKeyDefinitions(tableName);
   }

   @Override
   public List getReferringForeignKeyDefinitions(String tableName, String columnName) throws MetaDataException {
      this.loadTableIfNeeded(tableName);
      return this.localMeta.getReferringForeignKeyDefinitions(tableName, columnName);
   }

   @Override
   public List getReferringTableNames(String tableName) {
      this._loadTableIfNeeded(tableName);
      return this.localMeta.getReferringTableNames(tableName);
   }

   @Override
   public void dump() throws MetaDataException {
      this.localMeta.dump();
   }

   @Override
   public DataDictionary loadDataDictionary(URL url) throws MetaDataException {
      throw new UnsupportedOperationException("Not Supported for OnDemand MetaData loading");
   }

   @Override
   public DataDictionary loadDataDictionary(URL url, boolean createTable) throws MetaDataException {
      throw new UnsupportedOperationException("Not Supported for OnDemand MetaData loading");
   }

   @Override
   public DataDictionary loadDataDictionary(URL url, boolean createTable, String module) throws MetaDataException {
      throw new UnsupportedOperationException("Not Supported for OnDemand MetaData loading");
   }

   @Override
   public String[] getAllDataDictionarNames() throws MetaDataException {
      return this.localMeta.getAllDataDictionarNames();
   }

   @Override
   public void setLoaded(boolean isloaded) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public boolean isLoaded() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   private boolean loadTableFromDB(String tableName) throws DataAccessException, MetaDataException {
      if (tableName == null) {
         throw new IllegalArgumentException("tableName is NULL");
      } else {
         DataObject tablesDO = SchemaBrowserUtil.getData(new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0), true);
         if (tablesDO != null && !tablesDO.isEmpty()) {
            this.createAndAddTableDefinitions(tablesDO);
            return true;
         } else {
            LOGGER.log(Level.WARNING, "DataObject is EMPTY for table [{0}]", tableName);
            return false;
         }
      }
   }

   private void loadTablesFromDB(Long... tableIDs) throws DataAccessException, MetaDataException {
      if (tableIDs != null && tableIDs.length != 0) {
         DataObject tablesDO = this.getTableDOFromDB(tableIDs);
         if (tablesDO != null && !tablesDO.isEmpty()) {
            if (tablesDO.size("SB_Applications") != 1) {
               throw new IllegalArgumentException("The specified tables {" + Arrays.toString((Object[])tableIDs) + "} doesn't belong to same module");
            } else {
               this.createAndAddTableDefinitions(tablesDO);
            }
         } else {
            LOGGER.log(Level.SEVERE, "TablesDO is EMPTY for tableIds [{0}]", Arrays.toString((Object[])tableIDs));
         }
      } else {
         throw new IllegalArgumentException("tableIDs array is EMPTY");
      }
   }

   private DataObject getTableDOFromDB(Long... tableIDs) throws DataAccessException {
      DataObject tablesDO = SchemaBrowserUtil.getData(tableIDs);
      if (tablesDO == null || tablesDO.isEmpty()) {
         LOGGER.log(Level.SEVERE, "TablesDO is EMPTY for tableIds [{0}]", Arrays.toString((Object[])tableIDs));
      }

      if (tablesDO.size("SB_Applications") != 1) {
         throw new IllegalArgumentException("The specified tables {" + Arrays.toString((Object[])tableIDs) + "} doesn't belong to same module");
      } else {
         return tablesDO;
      }
   }

   private static Criteria createTablesFilter(Long... tableIDs) {
      return tableIDs.length == 1 ? new Criteria(new Column("TableDetails", 1), tableIDs[0], 0) : new Criteria(new Column("TableDetails", 1), tableIDs, 8);
   }

   private void createAndAddTableDefinitions(DataObject tablesDO) throws DataAccessException, MetaDataException {
      Set<Long> parentTablesTobeLoaded = new HashSet<>();
      List<String> orderedTableNames = new ArrayList<>();
      Map<Long, String> appIDVsName = new HashMap<>();
      Map<String, TableDefinition> map = new HashMap<>();
      Map<Long, String> tableIdVsName = new HashMap<>();
      Map<Long, String> consIdVsName = new HashMap<>();
      Map<Long, String> consIdVsTbName = new HashMap<>();
      Map<String, Long> parentTbNameVsTbId = new HashMap<>();
      int count = 0;
      DataObject tempDO = tablesDO;

      while (++count <= 20) {
         Iterator iterator = tempDO.getRows("SB_Applications");

         while (iterator.hasNext()) {
            Row sRow = (Row)iterator.next();
            Long appID = (Long)sRow.get(1);
            if (!appIDVsName.containsKey(appID)) {
               String moduleName = (String)sRow.get(2);
               this.addDataDictionaryConfiguration(new DataDictionary(moduleName));
               appIDVsName.put(appID, moduleName);
            }
         }

         iterator = tempDO.getRows("TableDetails");

         while (iterator.hasNext()) {
            Row tRow = (Row)iterator.next();
            TableDefinition td = SchemaBrowserUtil.getTableDefinition(tRow, null);
            td.setModuleName(appIDVsName.get((Long)tRow.get(2)));
            map.put(td.getTableName(), td);
            orderedTableNames.add(td.getTableName());
            tableIdVsName.put(td.getTableID(), td.getTableName());
            parentTablesTobeLoaded.remove(td.getTableID());
         }

         if (parentTablesTobeLoaded.size() > 0) {
            throw new MetaDataException("Following parentTableIDs could not be loaded from DB :: " + parentTablesTobeLoaded);
         }

         iterator = tempDO.getRows("ConstraintDefinition");

         while (iterator.hasNext()) {
            Row cRow = (Row)iterator.next();
            consIdVsName.put((Long)cRow.get(1), (String)cRow.get(2));
            consIdVsTbName.put((Long)cRow.get(1), tableIdVsName.get((Long)cRow.get(3)));
         }

         iterator = tempDO.getRows("FKDefinition");

         while (iterator.hasNext()) {
            Row fRow = (Row)iterator.next();
            Long refTbID = (Long)fRow.get(2);
            String refTbName = tableIdVsName.get(refTbID);
            if (refTbName == null) {
               TableDefinition refTD = this.idBasedIndex.getTableDefinition(refTbID);
               if (refTD == null) {
                  parentTablesTobeLoaded.add(refTbID);
               }
            }
         }

         LOGGER.log(Level.INFO, "ParentTableIDs need to be loaded: {0}", new Object[]{parentTablesTobeLoaded});
         if (parentTablesTobeLoaded.size() > 0) {
            Collection<Long> tableIDs = tableListProvider.getTablesToBeLoaded(parentTablesTobeLoaded);
            LOGGER.log(Level.INFO, "ParentTableIDs and its app TablesIDs : {0}", new Object[]{tableIDs});
            if (tableIDs.size() > 0) {
               tempDO = this.getTableDOFromDB(tableIDs.toArray(new Long[tableIDs.size()]));
               tablesDO.append(tempDO);
            } else {
               tempDO = new WritableDataObject();
            }
         }

         if (parentTablesTobeLoaded.size() <= 0) {
            Map<Long, ColumnDefinition> colIdVsDef = new HashMap<>();
            iterator = tablesDO.getRows("ColumnDetails");

            while (iterator.hasNext()) {
               Row cRow = (Row)iterator.next();
               ColumnDefinition cd = SchemaBrowserUtil.getColumnDefinition(cRow, tableIdVsName.get((Long)cRow.get(2)));
               colIdVsDef.put(cd.getColumnID(), cd);
               map.get(cd.getTableName()).addColumnDefinition(cd);
            }

            iterator = tablesDO.getRows("AllowedValues");

            while (iterator.hasNext()) {
               Row aRow = (Row)iterator.next();
               Long colID = (Long)aRow.get(1);
               ColumnDefinition cd = colIdVsDef.get(colID);
               AllowedValues av = cd.getAllowedValues();
               if (av == null) {
                  av = new AllowedValues();
                  cd.setAllowedValues(av);
               }

               String value = (String)aRow.get(2);
               av.addValue(MetaDataUtil.convert(value, cd.getDataType()));
            }

            iterator = tablesDO.getRows("AllowedPattern");

            while (iterator.hasNext()) {
               Row aRow = (Row)iterator.next();
               Long colID = (Long)aRow.get(1);
               ColumnDefinition cd = colIdVsDef.get(colID);
               AllowedValues av = cd.getAllowedValues();
               if (av == null) {
                  av = new AllowedValues();
                  cd.setAllowedValues(av);
               }

               av.setPattern((String)aRow.get(2));
            }

            iterator = tablesDO.getRows("RangeValues");

            while (iterator.hasNext()) {
               Row aRow = (Row)iterator.next();
               Long colID = (Long)aRow.get(1);
               ColumnDefinition cd = colIdVsDef.get(colID);
               AllowedValues av = cd.getAllowedValues();
               if (av == null) {
                  av = new AllowedValues();
                  cd.setAllowedValues(av);
               }

               String fromValue = (String)aRow.get(2);
               String toValue = (String)aRow.get(3);
               av.setFromVal(MetaDataUtil.convert(fromValue, cd.getDataType()));
               av.setToVal(MetaDataUtil.convert(toValue, cd.getDataType()));
            }

            Long oldcID = null;
            Long newcID = null;
            List<String> names = new ArrayList<>();
            iterator = tablesDO.getRows("PKDefinition");

            while (iterator.hasNext()) {
               Row pkRow = (Row)iterator.next();
               if (oldcID == null) {
                  oldcID = (Long)pkRow.get(2);
               }

               newcID = (Long)pkRow.get(2);
               if (oldcID != null && !newcID.equals(oldcID)) {
                  TableDefinition td = map.get(consIdVsTbName.get(oldcID));
                  PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
                  pk.setID(oldcID);
                  pk.setName(consIdVsName.get(oldcID));
                  pk.setTableName(td.getTableName());

                  for (String cName : names) {
                     pk.addColumnName(cName);
                  }

                  td.setPrimaryKey(pk);
                  oldcID = newcID;
                  names.clear();
               }

               names.add(colIdVsDef.get(pkRow.get("PK_COLUMN_ID")).getColumnName());
            }

            if (newcID != null) {
               TableDefinition td = map.get(consIdVsTbName.get(newcID));
               PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
               pk.setID(newcID);
               pk.setName(consIdVsName.get(newcID));
               pk.setTableName(td.getTableName());

               for (String cName : names) {
                  pk.addColumnName(cName);
               }

               td.setPrimaryKey(pk);
            }

            iterator = tablesDO.getRows("UniqueKeyDefinition");
            oldcID = null;
            newcID = null;
            names = new ArrayList<>();

            while (iterator.hasNext()) {
               Row pkRowx = (Row)iterator.next();
               if (oldcID == null) {
                  oldcID = (Long)pkRowx.get(1);
               }

               newcID = (Long)pkRowx.get(1);
               if (oldcID != null && !newcID.equals(oldcID)) {
                  TableDefinition td = map.get(consIdVsTbName.get(oldcID));
                  UniqueKeyDefinition uk = new UniqueKeyDefinition();
                  uk.setID(oldcID);
                  uk.setName(consIdVsName.get(oldcID));

                  for (String cName : names) {
                     uk.addColumn(cName);
                  }

                  td.addUniqueKey(uk);
                  oldcID = newcID;
                  names.clear();
               }

               names.add(colIdVsDef.get(pkRowx.get("COLUMN_ID")).getColumnName());
            }

            if (newcID != null) {
               TableDefinition td = map.get(consIdVsTbName.get(newcID));
               UniqueKeyDefinition uk = new UniqueKeyDefinition();
               uk.setID(newcID);
               uk.setName(consIdVsName.get(newcID));

               for (String cName : names) {
                  uk.addColumn(cName);
               }

               td.addUniqueKey(uk);
            }

            iterator = tablesDO.getRows("IndexDefinition");
            oldcID = null;
            newcID = null;
            List<String> var68 = new ArrayList();

            while (iterator.hasNext()) {
               Row pkRowxx = (Row)iterator.next();
               if (oldcID == null) {
                  oldcID = (Long)pkRowxx.get(1);
               }

               newcID = (Long)pkRowxx.get(1);
               if (oldcID != null && !newcID.equals(oldcID)) {
                  TableDefinition td = map.get(consIdVsTbName.get(oldcID));
                  IndexDefinition idx = new IndexDefinition();
                  idx.setID(oldcID);
                  idx.setName(consIdVsName.get(oldcID));

                  for (String cName : var68) {
                     idx.addColumn(cName);
                  }

                  td.addIndex(idx);
                  oldcID = newcID;
                  var68.clear();
               }

               var68.add(colIdVsDef.get(pkRowxx.get("COLUMN_ID")).getColumnName());
            }

            if (newcID != null) {
               TableDefinition td = map.get(consIdVsTbName.get(newcID));
               IndexDefinition idx = new IndexDefinition();
               idx.setID(newcID);
               idx.setName(consIdVsName.get(newcID));

               for (String cName : var68) {
                  idx.addColumn(cName);
               }

               td.addIndex(idx);
            }

            Map<Long, ForeignKeyDefinition> fkMap = new HashMap<>();
            iterator = tablesDO.getRows("FKDefinition");

            while (iterator.hasNext()) {
               Row fRow = (Row)iterator.next();
               Long cID = (Long)fRow.get(1);
               ForeignKeyDefinition fk = new ForeignKeyDefinition();
               fk.setID(cID);
               fk.setName(consIdVsName.get(cID));
               String slaveTbName = consIdVsTbName.get(cID);
               fk.setSlaveTableName(slaveTbName);
               Long refTbID = (Long)fRow.get(2);
               String refTbName = tableIdVsName.get(refTbID);
               if (refTbName == null) {
                  TableDefinition refTD = this.idBasedIndex.getTableDefinition(refTbID);
                  if (refTD == null) {
                     throw new MetaDataException("TableName not resolved for the parentTableID :: [" + refTbID + "] for the fk :: " + fk);
                  }

                  refTbName = refTD.getTableName();
               } else {
                  int slaveIndex = orderedTableNames.indexOf(slaveTbName);
                  int masterIndex = orderedTableNames.indexOf(refTbName);
                  if (slaveIndex < masterIndex) {
                     orderedTableNames.remove(refTbName);
                     orderedTableNames.add(slaveIndex == 0 ? 0 : slaveIndex - 1, refTbName);
                  }
               }

               parentTbNameVsTbId.put(refTbName, refTbID);
               fk.setMasterTableName(refTbName);
               int fkConstraint = SchemaBrowserUtil.getIntVal((String)fRow.get(3));
               fk.setConstraints(fkConstraint);
               TableDefinition td = map.get(consIdVsTbName.get(cID));
               td.addForeignKey(fk);
               fkMap.put(cID, fk);
            }

            iterator = tablesDO.getRows("FKColumnDefinition");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long cID = (Long)row.get(1);
               ForeignKeyDefinition fk = fkMap.get(cID);
               Long lColID = (Long)row.get(2);
               ColumnDefinition lcd = colIdVsDef.get(lColID);
               Long rColID = (Long)row.get(3);
               ColumnDefinition rcd = colIdVsDef.get(rColID);
               if (rcd == null) {
                  Long refTbId = parentTbNameVsTbId.get(fk.getMasterTableName());
                  TableDefinition tabledef = this.idBasedIndex.getTableDefinition(refTbId);
                  if (tabledef == null) {
                     throw new MetaDataException("Error Loading fkDefinition : " + fk);
                  }

                  String refColName = tabledef.getColumnNameForID(rColID);
                  rcd = tabledef.getColumnDefinitionByName(refColName);
               }

               ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
               fkcd.setLocalColumnDefinition(lcd);
               fkcd.setReferencedColumnDefinition(rcd);
               fk.addForeignKeyColumns(fkcd);
            }

            for (String tableName : orderedTableNames) {
               TableDefinition tabledef = map.get(tableName);
               this.addTableDefinition(tabledef.getModuleName(), tabledef);
            }

            return;
         }
      }

      throw new MetaDataException("MetaData Loading failed : Unable to load tables with complex cyclic dependencies");
   }

   @Override
   public void addTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      throw new UnsupportedOperationException("addTemplateInstance:" + templateTableName + " " + instanceId);
   }

   @Override
   public boolean removeTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      throw new UnsupportedOperationException("removeTemplateInstance:" + templateTableName + " " + instanceId);
   }

   @Override
   public List<TemplateMetaHandler> getTemplateHandlers() {
      return this.localMeta.getTemplateHandlers();
   }

   @Override
   public TemplateMetaHandler getTemplateHandler(String ddName) throws MetaDataException {
      return this.localMeta.getTemplateHandler(ddName);
   }

   @Override
   public void validateAlterTableQuery(AlterTableQuery alterTableQuery) throws MetaDataException {
      this.localMeta.validateAlterTableQuery(alterTableQuery);
   }

   @Override
   public void clearConstrainsMap() {
   }

   @Override
   public List<String> getTableNamesInDefinedOrder() throws MetaDataException {
      return null;
   }

   @Override
   public String getAttribute(String tableName, String columnName, String attributeName) throws MetaDataException {
      return this.localMeta.getAttribute(tableName, columnName, attributeName);
   }

   @Override
   public String getAttribute(String tableName, String attributeName) throws MetaDataException {
      return this.localMeta.getAttribute(tableName, attributeName);
   }

   @Override
   public String getAttribute(String attrName) throws MetaDataException {
      return this.localMeta.getAttribute(attrName);
   }

   @Override
   public boolean isAttributePresentFor(String tableName) throws MetaDataException {
      return this.localMeta.isAttributePresentFor(tableName);
   }

   @Override
   public void loadCustomAttributes(List<URL> listOfExtendedDDFiles, boolean validate, boolean loadDynamicAttributes) throws Exception {
      this.localMeta.loadCustomAttributes(listOfExtendedDDFiles, validate, loadDynamicAttributes);
   }

   @Override
   public boolean setAttribute(String tableName, String columnName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      return this.localMeta.setAttribute(tableName, columnName, attributeName, value);
   }

   @Override
   public boolean setAttribute(String tableName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      return this.localMeta.setAttribute(tableName, attributeName, value);
   }

   @Override
   public boolean removeAttribute(String tableName, String columnName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return this.localMeta.removeAttribute(tableName, columnName, attributeName);
   }

   @Override
   public boolean removeAttribute(String tableName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return this.localMeta.removeAttribute(tableName, attributeName);
   }

   @Override
   public void loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      this.localMeta.loadDynamicCustomDDAttributes();
   }

   @Override
   public void removeCustomAttributeConfigurations() {
      this.localMeta.removeCustomAttributeConfigurations();
   }

   static {
      String clazName = Configuration.getString(TableListProvider.class.getName());
      if (clazName != null) {
         try {
            tableListProvider = (TableListProvider)Class.forName(clazName).newInstance();
         } catch (Exception var2) {
            throw new RuntimeException(var2);
         }

         LOGGER.log(Level.INFO, "Loaded TableListProvider [{0}]", clazName);
      }

      depth = new OnDemandMetaDataInfo.Depth();
   }

   private static class Depth extends InheritableThreadLocal {
      int value;

      private Depth() {
      }

      private void incr() throws MetaDataException {
         this.value++;
         if (this.value > 20) {
            throw new MetaDataException("ERROR: createAndAddTableDefinitions() method is invoked more than 20 times recursively !!");
         }
      }

      private void decr() {
         this.value--;
      }
   }

   private class IdBasedIndex {
      private Map<Long, String> idVsNameMap = new HashMap<>();

      private IdBasedIndex() {
      }

      private TableDefinition getTableDefinition(Long tableId) {
         String tableName = this.idVsNameMap.get(tableId);
         if (tableName == null) {
            return null;
         } else {
            TableDefinition td = null;

            try {
               td = OnDemandMetaDataInfo.this.localMeta.getTableDefinitionByName(tableName);
            } catch (MetaDataException var5) {
               throw new RuntimeException(var5);
            }

            if (td == null) {
               OnDemandMetaDataInfo.LOGGER.log(Level.WARNING, "tableIdVsName not in sync with LocalMetaDataInfo.Removing the key [{0}]", tableId);
               this.idVsNameMap.remove(tableId);
            }

            return td;
         }
      }

      private void addToIndex(TableDefinition td) {
         Long tableId = td.getTableID();
         if (tableId != null) {
            this.idVsNameMap.put(tableId, td.getTableName());
         }
      }

      private void removeFromIndex(String tableName) {
         TableDefinition td = null;

         try {
            td = OnDemandMetaDataInfo.this.localMeta.getTableDefinitionByName(tableName);
         } catch (MetaDataException var4) {
            throw new RuntimeException(var4);
         }

         if (td != null) {
            Long tableId = td.getTableID();
            if (tableId != null) {
               this.idVsNameMap.remove(tableId);
            }
         }
      }
   }
}
