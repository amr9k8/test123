package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataAccess;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.extended.CustomAttributeHandler;
import com.adventnet.db.persistence.metadata.extended.CustomAttributeValidator;
import com.adventnet.db.persistence.metadata.parser.ParserUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.migration.MigrationUtil;
import com.adventnet.persistence.util.DCManager;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.Vector;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LocalMetaDataInfo implements MetaDataInfo {
   private static final Logger OUT = Logger.getLogger(LocalMetaDataInfo.class.getName());
   private static final String DEFAULT_TEMPLATE_HANDLER = "DEFAULT_TEMPLATE_HANDLER";
   private static boolean getTdForAnyTableNameCase = false;
   protected ConcurrentHashMap<String, String> customAttributes = new ConcurrentHashMap<>(16, 0.75F, 1);
   private static CustomAttributeHandler customAttributeHandler = null;
   private boolean areDynamicCustomAttrLoaded = false;
   private List<ColumnDefinition> uvgColumns = new ArrayList<>();
   private List<ColumnDefinition> uvgReferringColumns = new ArrayList<>();
   private TemplateMetaHandler defaultTemplateHandler = null;
   private Map<String, TemplateMetaHandler> ddNameVsTemplateHandler = new HashMap<>();
   private Map<String, TableDefinition> definitionsMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   private Map<String, String> tableNameVsDefinedTableName = new HashMap<>();
   private Map<String, DataDictionary> moduleToEntitiesMap = new LinkedHashMap<>();
   private Map<String, List<TableDefinition>> referringTablesHash = new HashMap<>();
   private Map<String, List<ForeignKeyDefinition>> referringFKsHash = new HashMap<>();
   private Map<String, ForeignKeyDefinition> fkMap = new HashMap<>();
   private boolean isLoaded = false;
   private Map<String, String> displayNameVsDefinedTableName = new HashMap<>();
   private HashSet<String> constraintNames = new HashSet<>();
   private static final int THROW_EXCEPTION_IF_EXISTS = 1001;
   private static final int THROW_EXCEPTION_IF_NOT_EXISTS = 1002;

   public LocalMetaDataInfo() {
      boolean throughSqlCreation = Boolean.getBoolean("generate.datadic.diffs");
      if (!throughSqlCreation) {
         this.initTemplateMetaHandler("DEFAULT_TEMPLATE_HANDLER", PersistenceInitializer.getConfigurationValue("TemplateMetaHandler"));
      } else {
         this.initTemplateMetaHandler("DEFAULT_TEMPLATE_HANDLER", "com.adventnet.sas.metadata.DummyTemplateHandler");
      }

      getTdForAnyTableNameCase = AppResources.GET_TD_FOR_ANY_TABLENAME_CASE;
      if (customAttributeHandler == null) {
         String handler = PersistenceInitializer.getConfigurationValue("CustomAttributeHandler");
         if (handler == null) {
            handler = "com.adventnet.db.persistence.metadata.extended.MECustomAttributeHandler";
         }

         try {
            customAttributeHandler = (CustomAttributeHandler)Class.forName(handler).newInstance();
         } catch (Exception var4) {
            var4.printStackTrace();
            throw new RuntimeException(var4);
         }
      }
   }

   protected void initTemplateMetaHandler(String ddName, String clazzName) {
      if (clazzName != null) {
         if (this.defaultTemplateHandler != null) {
            OUT.warning("Old Default_Template_Meta_Handler instance is deleted and new instance is being created");
         }

         this.defaultTemplateHandler = DataDictionary.initTemplateMetaHandler(clazzName);
         OUT.log(Level.INFO, "Loaded TemplateMetaHandler [{0}]", clazzName);
      }
   }

   @Override
   public TemplateMetaHandler getTemplateHandler(String ddName) throws MetaDataException {
      TemplateMetaHandler tmh = null;
      DataDictionary dd = this.moduleToEntitiesMap.get(ddName);
      if (dd != null) {
         tmh = dd.getTemplateMetaHandler();
      }

      if (tmh == null && this.defaultTemplateHandler != null) {
         tmh = this.defaultTemplateHandler;
      }

      if (tmh == null) {
         throw new MetaDataException("Neither default nor DD [" + ddName + "] specific TemplateMetaHandler is defined");
      } else {
         return tmh;
      }
   }

   @Override
   public DataDictionary loadDataDictionary(URL url) throws MetaDataException {
      return this.loadDataDictionary(url, true);
   }

   @Override
   public DataDictionary loadDataDictionary(URL url, boolean createTables) throws MetaDataException {
      return MetaDataAccess.loadDataDictionary(url, createTables);
   }

   @Override
   public DataDictionary loadDataDictionary(URL url, boolean createTables, String module) throws MetaDataException {
      return MetaDataAccess.loadDataDictionary(url, createTables, module);
   }

   @Override
   public List getReferringForeignKeyDefinitions(String tableName, String columnName) throws MetaDataException {
      List retFKs = new ArrayList();
      List fkDefs = this.getReferringForeignKeyDefinitions(tableName);
      if (fkDefs != null) {
         for (ForeignKeyDefinition fkd : fkDefs) {
            for (ForeignKeyColumnDefinition fkcd : fkd.getForeignKeyColumns()) {
               if (fkcd.getReferencedColumnDefinition().getColumnName().equalsIgnoreCase(columnName)) {
                  retFKs.add(fkd);
                  break;
               }
            }
         }
      }

      return retFKs;
   }

   public MetaDataInfo init() {
      return this;
   }

   @Override
   public void addDataDictionaryConfiguration(DataDictionary dd) throws MetaDataException {
      String moduleName = dd.getName();
      if (moduleName == null) {
         throw new MetaDataException("DataDictionary doesn't have a moduleName");
      } else if (this.moduleToEntitiesMap.containsKey(moduleName)) {
         throw new MetaDataException("Data Dictionary with name " + moduleName + " already defined. Please use a different name");
      } else {
         this.moduleToEntitiesMap.put(moduleName, dd);
         List entityDefinitionList = dd.getTableDefinitions();
         if (entityDefinitionList != null && !entityDefinitionList.isEmpty()) {
            int size = entityDefinitionList.size();

            for (int i = 0; i < size; i++) {
               TableDefinition td = (TableDefinition)entityDefinitionList.get(i);
               if (!dd.isValidated()) {
                  try {
                     this.validateTableDefinition(td);
                  } catch (MetaDataException var8) {
                     OUT.info(var8.getMessage());
                     this.removeDataDictionaryConfiguration(moduleName);
                     throw var8;
                  }
               }

               td.setModuleName(moduleName);
               this.mapTableDefinition(moduleName, td);
               if (td.hasBDFK()) {
                  List list = new ArrayList();
                  list.add(td.getTableName());
                  this.markAsBDFK(td, list);
               }

               if (td.getDynamicColumnType() == null && !td.isTemplate()) {
                  td.setDynamicColumnType(dd.getDynamicColumnType());
               }
            }
         }
      }
   }

   @Override
   public String[] getAllDataDictionarNames() throws MetaDataException {
      Set keys = this.moduleToEntitiesMap.keySet();
      String[] names = new String[keys.size()];
      Iterator iterator = keys.iterator();
      int counter = 0;

      while (iterator.hasNext()) {
         names[counter++] = (String)iterator.next();
      }

      return names;
   }

   @Override
   public Set getAllModuleNames() {
      return this.moduleToEntitiesMap.keySet();
   }

   @Override
   public void addTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      TableDefinition td = this.getTableDefinitionByName(templateTableName);
      if (td != null && td.isTemplate()) {
         TemplateMetaHandler templateMeta = this.getTemplateHandler(td.getModuleName());
         templateMeta.addTemplateInstance(templateTableName, instanceId);
      } else {
         throw new IllegalArgumentException("No such template-table [" + templateTableName + "]");
      }
   }

   @Override
   public void addTableDefinition(String moduleName, TableDefinition td) throws MetaDataException {
      if (!PersistenceInitializer.onSAS()) {
         if (!this.moduleToEntitiesMap.containsKey(moduleName)) {
            throw new MetaDataException("The specified moduleName " + moduleName + " for table " + td.getTableName() + " is incorrect");
         }

         td.setModuleName(moduleName);
      }

      DataDictionary dd = this.moduleToEntitiesMap.get(moduleName);
      if (dd == null) {
         throw new MetaDataException("There is no such module with the name :: [" + moduleName + "] exists");
      } else {
         this.validateTableDefinition(td);
         dd.addTableDefinition(td);
         this.mapTableDefinition(moduleName, td);
         if (!PersistenceInitializer.onSAS() && td.hasBDFK()) {
            List list = new ArrayList();
            list.add(td.getTableName());
            this.markAsBDFK(td, list);
         }
      }
   }

   @Override
   public void validateTableDefinition(TableDefinition tableDefinition) throws MetaDataException {
      if (PersistenceInitializer.onSAS() && !tableDefinition.isValidated()) {
         tableDefinition.validate();
      }

      String tableName = tableDefinition.getTableName();
      if (tableName == null || tableName.trim().equals("")) {
         throw new MetaDataException("TableName cannot be null/empty");
      } else if (tableName.length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
         throw new MetaDataException(
            "The tableName \"" + tableName + "\" has " + tableName.length() + " characters. But it should not exceed " + MetaDataUtil.DBOBJECT_NAMELENGTH + "."
         );
      } else if (this.getTableDefinitionByName(tableName) != null) {
         throw new MetaDataException("Table with name " + tableName + " is already defined. Please use a different name");
      } else {
         if (tableDefinition.isTemplate() && tableDefinition.getTemplateInstancePatternName() != null) {
            String patternName = tableDefinition.getTemplateInstancePatternName();
            if (!patternName.contains("${instancename}")) {
               throw new MetaDataException(
                  " The template table [" + tableName + "] should define pattern with ${instancename} for proper replacing of this holder with instance-name."
               );
            }
         }

         if (tableDefinition.isTemplate() && tableDefinition.getDynamicColumnType() != null) {
            throw new MetaDataException("Template table cannot have dynamic column handler");
         } else {
            String dcType = tableDefinition.getDynamicColumnType();
            if (dcType != null && !dcType.equalsIgnoreCase("nodc") && !DCManager.getDCTypes().contains(tableDefinition.getDynamicColumnType())) {
               throw new MetaDataException("dc-type :: " + tableDefinition.getDynamicColumnType() + " not defined in dynamic-column-types.props");
            } else {
               for (Object column : tableDefinition.getColumnList()) {
                  ColumnDefinition cd = (ColumnDefinition)column;
                  cd.validate();
                  String columnName = cd.getColumnName();
                  if (columnName.length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
                     throw new IllegalArgumentException(
                        "The ColumnName \""
                           + columnName
                           + "\" has "
                           + columnName.length()
                           + " characters. But it should not exceed "
                           + MetaDataUtil.DBOBJECT_NAMELENGTH
                           + "."
                     );
                  }
               }

               PrimaryKeyDefinition pk = tableDefinition.getPrimaryKey();
               if (pk == null) {
                  throw new MetaDataException("Table " + tableName + " cannot be created without Primary key.");
               } else {
                  ParserUtil.validatePrimaryKey(tableDefinition, pk, null);
                  List<UniqueKeyDefinition> ukdefs = tableDefinition.getUniqueKeys();
                  if (ukdefs != null) {
                     for (UniqueKeyDefinition ukdef : ukdefs) {
                        ParserUtil.validateUniqueKey(tableDefinition, ukdef, null);
                     }
                  }

                  List<IndexDefinition> indexes = tableDefinition.getIndexes();
                  if (indexes != null) {
                     for (IndexDefinition idx : indexes) {
                        ParserUtil.validateIndexDefinition(tableDefinition, idx, null);
                     }
                  }

                  List fkList = tableDefinition.getForeignKeyList();
                  if (fkList != null) {
                     int size = fkList.size();

                     for (int i = 0; i < size; i++) {
                        ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(i);
                        String fkName = fkDef.getName();
                        ForeignKeyDefinition oldFK = this.getForeignKeyDefinitionByName(fkName);
                        if (oldFK != null) {
                           throw new MetaDataException(
                              "Foreign Key with name ["
                                 + fkName
                                 + "] is already defined in table ["
                                 + oldFK.getSlaveTableName()
                                 + "] Please use a different foreign key name in the definition of ["
                                 + tableName
                                 + "]"
                           );
                        }

                        String masterTableName = fkDef.getMasterTableName();
                        if (masterTableName == null) {
                           throw new MetaDataException("The Reference Table name in the Foreign Key " + fkDef + " of table " + tableName + " cannot be null.");
                        }

                        TableDefinition masterTabDef = this.getTableDefinitionByName(masterTableName);
                        if (masterTabDef == null) {
                           if (!masterTableName.equals(tableName)) {
                              throw new MetaDataException("Unknown table referenced as Foreign Key " + masterTableName + " in the definition " + tableName);
                           }

                           masterTabDef = tableDefinition;
                        }

                        this.validateFK(masterTabDef, tableDefinition, fkDef);

                        for (ForeignKeyColumnDefinition fkColDef : fkDef.getForeignKeyColumns()) {
                           ColumnDefinition locColDefn = fkColDef.getLocalColumnDefinition();
                           ColumnDefinition refColDefn = fkColDef.getReferencedColumnDefinition();
                           ColumnDefinition actRefColDefn = masterTabDef.getColumnDefinitionByName(refColDefn.getColumnName());
                           if (actRefColDefn == null) {
                              throw new MetaDataException(
                                 "Unknown Column Name specified "
                                    + refColDefn.getColumnName()
                                    + " as reference column in the Foreign Key Definition "
                                    + fkDef.getName()
                                    + " for Table Definition "
                                    + tableName
                              );
                           }

                           if (!locColDefn.matches(actRefColDefn)) {
                              throw new MetaDataException(
                                 "Mismatch in the Foreign Key definition: The datatype and/or size of columns "
                                    + locColDefn.getColumnName()
                                    + ", "
                                    + refColDefn.getColumnName()
                                    + " defined for Foreign Key "
                                    + fkDef.getName()
                                    + " in table "
                                    + tableName
                                    + " does not match"
                              );
                           }

                           fkColDef.setReferencedColumnDefinition(actRefColDefn);
                        }

                        if (fkDef.isBidirectional() && masterTabDef.isSystem() && !tableDefinition.isSystem()) {
                           throw new MetaDataException(
                              "Non system table ["
                                 + tableName
                                 + "] cannot have  Bidirectional Foreign Key with System table ["
                                 + fkDef.getMasterTableName()
                                 + "]"
                           );
                        }

                        if (fkDef.isBidirectional() && !masterTabDef.isTemplate() && tableDefinition.isTemplate()) {
                           throw new MetaDataException(
                              "Template table ["
                                 + tableName
                                 + "] cannot have  Bidirectional Foreign Key with Non-Template table ["
                                 + fkDef.getMasterTableName()
                                 + "]"
                           );
                        }
                     }
                  }

                  if (tableDefinition.isTemplate() && this.getTemplateHandler(tableDefinition.getModuleName()) == null) {
                     throw new MetaDataException(
                        "Template Table "
                           + tableDefinition.getTableName()
                           + " cannot be defined without a TemplateMetaHandler. Implement TemplateMetaHandler interface to make use of Template Table feature."
                     );
                  } else {
                     List<IndexDefinition> idxList = tableDefinition.getIndexes();
                     if (idxList != null) {
                        for (IndexDefinition idx : idxList) {
                           this.validateIndexDefinition(tableDefinition, idx);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   protected void validateFK(TableDefinition parent, TableDefinition child, ForeignKeyDefinition fkDef) {
      ParserUtil.validateFK(parent, child, fkDef, null);
   }

   private void markAsBDFK(TableDefinition td, List tableNames) throws MetaDataException {
      List fkList = td.getForeignKeyList();
      boolean setBDFKImpactforAllFK = false;
      boolean isInitialTable = tableNames.indexOf(td.getTableName()) == 0;
      if (isInitialTable) {
         List<String> refTableNames = new ArrayList<>(fkList.size());

         for (int i = 0; i < fkList.size(); i++) {
            ForeignKeyDefinition fk = (ForeignKeyDefinition)fkList.get(i);
            if (fk.isBidirectional() && !refTableNames.contains(fk.getMasterTableName())) {
               refTableNames.add(fk.getMasterTableName());
            }
         }

         if (refTableNames.size() > 1) {
            setBDFKImpactforAllFK = true;
         }
      }

      if (fkList != null) {
         for (int ix = 0; ix < fkList.size(); ix++) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(ix);
            if (setBDFKImpactforAllFK || !isInitialTable || !fkDef.isBidirectional()) {
               TableDefinition masterDef = this.getTableDefinitionByName(((ForeignKeyDefinition)fkList.get(ix)).getMasterTableName());
               if (!tableNames.contains(masterDef.getTableName())) {
                  masterDef.setBDFKImpact(true);
                  tableNames.add(masterDef.getTableName());
                  this.markAsBDFK(masterDef, tableNames);
               }
            }
         }
      }
   }

   private void mapTableDefinition(String moduleName, TableDefinition td) throws MetaDataException {
      if (td == null) {
         throw new MetaDataException("Table definition cannot be NULL. Please check whether the table has been dropped in any thread.");
      } else if (td.getPrimaryKey() == null) {
         throw new MetaDataException("Table '" + td.getTableName() + "' doesn't have a primary key.");
      } else {
         this.addConstraintName(td.getPrimaryKey().getName());
         if (td.getUniqueKeys() != null) {
            for (UniqueKeyDefinition ukd : td.getUniqueKeys()) {
               this.addConstraintName(ukd.getName());
            }
         }

         if (td.getIndexes() != null) {
            for (IndexDefinition idx : td.getIndexes()) {
               this.addConstraintName(idx.getName());
            }
         }

         if (!PersistenceInitializer.onSAS()) {
            this.markIsUnique(td);
         }

         td.setModuleName(moduleName);
         String tableName = td.getTableName();
         this.addTableDefinitionToDefinitionMap(tableName, td);
         this.tableNameVsDefinedTableName.put(tableName.toLowerCase(Locale.ENGLISH), tableName);
         String displayName = td.getDisplayName().toLowerCase(Locale.ENGLISH);
         this.displayNameVsDefinedTableName.put(displayName, tableName);
         List fkList = td.getForeignKeyList();
         if (fkList != null) {
            int size = fkList.size();

            for (int i = 0; i < size; i++) {
               this.findAndAddToRelatedTables((ForeignKeyDefinition)fkList.get(i));
            }
         }

         if (td.hasBDFK()) {
            List list = new ArrayList();
            list.add(td.getTableName());
            this.markAsBDFK(td, list);
         }

         if (td.isTemplate()) {
            TemplateMetaHandler templateMeta = this.getTemplateHandler(moduleName);
            if (templateMeta == null) {
               throw new MetaDataException(
                  "Template Table "
                     + td.getTableName()
                     + " cannot be defined without a TemplateMetaHandler. Implement TemplateMetaHandler interface to make use of Template Table feature."
               );
            }

            templateMeta.addTemplate(moduleName, td);
         }
      }
   }

   private void validateIndexDefinition(TableDefinition tableDefinition, IndexDefinition idx) throws MetaDataException {
      if (idx != null && idx.isPartialIndex()) {
         for (String col : idx.getColumns()) {
            String dataType = tableDefinition.getColumnDefinitionByName(col).getDataType();
            DataTypeDefinition udt = DataTypeManager.getDataTypeDefinition(dataType);
            boolean isUDT = udt != null && udt.getMeta() != null;
            if (idx.getSize(col) != -1 && (isUDT && !udt.getMeta().isPartialIndexSupported() || !isUDT && !dataType.equals("CHAR"))) {
               throw new MetaDataException("Partial Indexing is not supported for this column " + tableDefinition.getTableName() + "." + col + " type ");
            }
         }
      }
   }

   @Override
   public List getReferringTableNames(String tableName) {
      List list = this.referringTablesHash.get(tableName);
      List retList = new ArrayList();
      if (list != null) {
         for (int i = 0; i < list.size(); i++) {
            retList.add(((TableDefinition)list.get(i)).getTableName());
         }
      }

      return retList;
   }

   private void findAndAddToRelatedTables(ForeignKeyDefinition fkDef) throws MetaDataException {
      this.fkMap.put(fkDef.getName(), fkDef);
      String masterTableName = fkDef.getMasterTableName();
      String slaveTableName = fkDef.getSlaveTableName();
      TableDefinition masterTable = this.getTableDefinitionByName(masterTableName);
      TableDefinition slaveTable = this.getTableDefinitionByName(slaveTableName);
      if (masterTable != null && slaveTable != null) {
         List referringTableList = this.referringTablesHash.get(masterTableName);
         if (referringTableList == null) {
            referringTableList = new Vector();
            this.referringTablesHash.put(masterTableName, referringTableList);
         }

         referringTableList.add(slaveTable);
         List referringFKList = this.referringFKsHash.get(masterTableName);
         if (referringFKList == null) {
            referringFKList = new Vector();
            this.referringFKsHash.put(masterTableName, referringFKList);
         }

         referringFKList.add(fkDef);
         this.addConstraintName(fkDef.getName());

         for (ForeignKeyColumnDefinition fkColDef : fkDef.getForeignKeyColumns()) {
            fkColDef.setLocalColumnDefinition(slaveTable.getColumnDefinitionByName(fkColDef.getLocalColumnDefinition().getColumnName()));
            fkColDef.setReferencedColumnDefinition(masterTable.getColumnDefinitionByName(fkColDef.getReferencedColumnDefinition().getColumnName()));
         }
      }
   }

   private void markIsUnique(TableDefinition td) {
      for (ColumnDefinition cd : td.getColumnList()) {
         cd.setUnique(false);
      }

      PrimaryKeyDefinition pk = td.getPrimaryKey();
      List<String> pkColumns = pk.getColumnList();
      if (pkColumns.size() == 1) {
         ColumnDefinition pkCol = td.getColumnDefinitionByName(pkColumns.get(0));
         pkCol.setUnique(true);
      }

      List<UniqueKeyDefinition> uniqueKeys = td.getUniqueKeys();
      if (uniqueKeys != null) {
         for (UniqueKeyDefinition uk : uniqueKeys) {
            List<String> ukColumns = uk.getColumns();
            if (ukColumns.size() == 1) {
               ColumnDefinition columnDefinition = td.getColumnDefinitionByName(ukColumns.get(0));
               columnDefinition.setUnique(true);
            }
         }
      }
   }

   @Override
   public void alterTableDefinition(AlterTableQuery atq) throws MetaDataException {
      String tableName = atq.getTableName();
      TableDefinition tableDefinition = this.getTableDefinitionByName(tableName);
      if (null != atq) {
         tableDefinition.resetMetaDigest();
         OUT.fine("MetaDigest reset!!!");
      }

      boolean template = tableDefinition.isTemplate();

      for (AlterOperation ao : atq.getAlterOperations()) {
         int operation = ao.getOperationType();
         ColumnDefinition columnDefinition = null;
         switch (operation) {
            case 1:
               ColumnDefinition addCD = (ColumnDefinition)ao.getAlterObject();
               columnDefinition = new ColumnDefinition();
               columnDefinition.setTableName(tableName);
               columnDefinition.setColumnID(addCD.getColumnID());
               columnDefinition.setColumnName(addCD.getColumnName());
               columnDefinition.setDataType(addCD.getDataType());
               columnDefinition.setDefaultValue(addCD.getDefaultValue());
               columnDefinition.setMaxLength(addCD.getMaxLength());
               columnDefinition.setNullable(addCD.isNullable());
               columnDefinition.setAllowedValues(addCD.getAllowedValues());
               columnDefinition.setUniqueValueGeneration(addCD.getUniqueValueGeneration());
               columnDefinition.setDescription(addCD.getDescription());
               columnDefinition.setDisplayName(addCD.getDisplayName());
               columnDefinition.setPrecision(addCD.getPrecision());
               columnDefinition.setUnique(addCD.isUnique());
               columnDefinition.setSQLType(QueryUtil.getJavaSQLType(addCD.getDataType()));
               tableDefinition.addColumnDefinition(columnDefinition);
               break;
            case 2:
               ColumnDefinition modCD = (ColumnDefinition)ao.getAlterObject();
               tableDefinition.modifyColumnDefinition(modCD);
               break;
            case 3:
               ColumnDefinition cd = tableDefinition.removeColumnDefinition((String)ao.getAlterObject());
               break;
            case 4:
               UniqueKeyDefinition ukDef = (UniqueKeyDefinition)ao.getAlterObject();
               UniqueKeyDefinition ukd = new UniqueKeyDefinition();
               ukd.setID(ukDef.getID());
               ukd.setName(ukDef.getName());

               for (String ukColName : ukDef.getColumns()) {
                  ukd.addColumn(ukColName);
               }

               tableDefinition.addUniqueKey(ukd);
               this.addConstraintName(ukDef.getName());
               break;
            case 5:
               UniqueKeyDefinition uk = tableDefinition.removeUniqueKey((String)ao.getAlterObject());
               this.constraintNames.remove(uk.getName());
               break;
            case 6:
               ForeignKeyDefinition fkDef = (ForeignKeyDefinition)ao.getAlterObject();
               TableDefinition masterTableDefinition = this.getTableDefinitionByName(fkDef.getMasterTableName());
               ForeignKeyDefinition fkd = new ForeignKeyDefinition();
               fkd.setID(fkDef.getID());
               fkd.setName(fkDef.getName());
               fkd.setMasterTableName(fkDef.getMasterTableName());
               fkd.setSlaveTableName(tableName);
               fkd.setConstraints(fkDef.getConstraints());
               fkd.setBidirectional(fkDef.isBidirectional());
               fkd.setDescription(fkDef.getDescription());
               List<String> lc = fkDef.getFkColumns();
               List<String> rc = fkDef.getFkRefColumns();

               for (int i = 0; i < lc.size(); i++) {
                  ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
                  fkcd.setLocalColumnDefinition(tableDefinition.getColumnDefinitionByName(lc.get(i)));
                  fkcd.setReferencedColumnDefinition(masterTableDefinition.getColumnDefinitionByName(rc.get(i)));
                  fkd.addForeignKeyColumns(fkcd);
               }

               tableDefinition.addForeignKey(fkd);
               this.findAndAddToRelatedTables(fkd);
               break;
            case 7:
               String delFKName = (String)ao.getAlterObject();
               this.constraintNames.remove(delFKName);
               ForeignKeyDefinition fkToBeRemoved = this.fkMap.remove(delFKName);
               String masterTableName = fkToBeRemoved.getMasterTableName();
               String slaveTableName = fkToBeRemoved.getSlaveTableName();
               tableDefinition.removeForeignKey(fkToBeRemoved.getName());
               List foreignKeyList = this.referringFKsHash.get(masterTableName);
               foreignKeyList.remove(fkToBeRemoved);
               List referringTableList = this.referringTablesHash.get(masterTableName);
               if (referringTableList != null) {
                  referringTableList.remove(this.getTableDefinitionByName(slaveTableName));
               }

               if (foreignKeyList.isEmpty()) {
                  this.referringFKsHash.remove(masterTableName);
               }

               foreignKeyList = this.getForeignKeys(masterTableName, slaveTableName);
               if (foreignKeyList != null && foreignKeyList.isEmpty()) {
                  List refTables = this.referringTablesHash.get(masterTableName);
                  refTables.remove(slaveTableName);
               }

               this.fkMap.remove(fkToBeRemoved.getName());
               break;
            case 8:
               PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
               pk.setName((String)ao.getAlterObject());
               tableDefinition.setPrimaryKey(pk);
               this.constraintNames.remove((String)ao.getAlterObject());
               break;
            case 9:
            case 17:
               PrimaryKeyDefinition pkDef;
               if (operation == 17) {
                  pkDef = (PrimaryKeyDefinition)((Object[])ao.getAlterObject())[1];
                  this.constraintNames.remove(((Object[])ao.getAlterObject())[0].toString());
               } else {
                  pkDef = (PrimaryKeyDefinition)ao.getAlterObject();
               }

               PrimaryKeyDefinition newPKDef = new PrimaryKeyDefinition();
               newPKDef.setID(pkDef.getID());
               newPKDef.setName(pkDef.getName());
               newPKDef.setTableName(tableName);

               for (String colName : pkDef.getColumnList()) {
                  newPKDef.addColumnName(colName);
               }

               tableDefinition.setPrimaryKey(newPKDef);
               this.addConstraintName(newPKDef.getName());
               break;
            case 10: {
               IndexDefinition iDef = (IndexDefinition)ao.getAlterObject();
               IndexDefinition idxDef = new IndexDefinition();
               idxDef.setID(iDef.getID());
               idxDef.setName(iDef.getName());

               for (IndexColumnDefinition idxColDef : iDef.getColumnDefnitions()) {
                  IndexColumnDefinition icd = new IndexColumnDefinition(
                     idxColDef.getColumnDefinition(), idxColDef.getSize(), idxColDef.isAscending(), idxColDef.isNullsFirst()
                  );
                  idxDef.addIndexColumnDefinition(icd);
               }

               tableDefinition.addIndex(idxDef);
               this.addConstraintName(iDef.getName());
               break;
            }
            case 11: {
               IndexDefinition idxDef = tableDefinition.removeIndex((String)ao.getAlterObject());
               this.constraintNames.remove(idxDef.getName());
               break;
            }
            case 12:
            case 22:
               String[] names = (String[])ao.getAlterObject();
               tableDefinition.renameColumn(names[0], names[1]);
               List<ForeignKeyDefinition> referredFKs = this.getReferringForeignKeyDefinitions(tableName, names[0]);
               if (referredFKs != null) {
                  for (ForeignKeyDefinition fk : referredFKs) {
                     fk.renameColumn(names[0], names[1], false);
                  }
               }
               break;
            case 13:
               String newTableName = (String)ao.getAlterObject();
               this.definitionsMap.remove(tableName);
               this.tableNameVsDefinedTableName.remove(tableName.toLowerCase(Locale.ENGLISH));
               this.addTableDefinitionToDefinitionMap(newTableName, tableDefinition);
               tableDefinition.renameTableName(newTableName);
               this.tableNameVsDefinedTableName.put(newTableName.toLowerCase(Locale.ENGLISH), tableDefinition.getTableName());
               List fks = this.getReferringForeignKeyDefinitions(tableName);
               if (null != fks) {
                  for (Object o : fks) {
                     ForeignKeyDefinition fkDef = (ForeignKeyDefinition)o;
                     fkDef.setMasterTableName(newTableName);
                  }
               }

               this.constraintNames.remove(tableName);
               this.addConstraintName(newTableName);
               List<ForeignKeyDefinition> refFKs = this.referringFKsHash.get(tableName);
               if (refFKs != null) {
                  this.referringFKsHash.put(newTableName, refFKs);
                  this.referringFKsHash.remove(tableName);
               }

               List<TableDefinition> refferingTables = this.referringTablesHash.get(tableName);
               if (refferingTables != null) {
                  this.referringTablesHash.put(newTableName, refferingTables);
                  this.referringTablesHash.remove(tableName);
               }

               String moduleName = this.getModuleNameOfTable(tableName);
               DataDictionary dd = this.moduleToEntitiesMap.get(moduleName);
               dd.renameTable(tableName, newTableName);
               break;
            case 14:
               ForeignKeyDefinition modFK = (ForeignKeyDefinition)ao.getAlterObject();
               this.constraintNames.remove(modFK.getName());
               ForeignKeyDefinition oldFK = this.fkMap.remove(modFK.getName());
               String oldMasterTableName = oldFK.getMasterTableName();
               tableDefinition.removeForeignKey(oldFK.getName());
               List fkList = this.referringFKsHash.get(oldMasterTableName);
               fkList.remove(oldFK);
               List referenceList = this.referringTablesHash.get(oldMasterTableName);
               if (referenceList != null) {
                  referenceList.remove(this.getTableDefinitionByName(tableName));
               }

               if (fkList.isEmpty()) {
                  this.referringFKsHash.remove(oldMasterTableName);
               }

               fkList = this.getForeignKeys(oldMasterTableName, tableName);
               if (fkList != null && fkList.isEmpty()) {
                  List referringTables = this.referringTablesHash.get(oldMasterTableName);
                  referringTables.remove(tableName);
               }

               this.fkMap.remove(oldFK.getName());
               String newMasterTableName = modFK.getMasterTableName();
               TableDefinition referenceTableDefinition = this.getTableDefinitionByName(newMasterTableName);
               ForeignKeyDefinition newFK = new ForeignKeyDefinition();
               newFK.setName(modFK.getName());
               newFK.setID(modFK.getID());
               newFK.setSlaveTableName(tableName);
               newFK.setMasterTableName(newMasterTableName);
               newFK.setBidirectional(modFK.isBidirectional());
               newFK.setConstraints(modFK.getConstraints());
               newFK.setDescription(modFK.getDescription());
               List<String> locCols = modFK.childColumnNames();
               List<String> refCols = modFK.parentColumnNames();

               for (int j = 0; j < locCols.size(); j++) {
                  ForeignKeyColumnDefinition fkCol = new ForeignKeyColumnDefinition();
                  fkCol.setLocalColumnDefinition(tableDefinition.getColumnDefinitionByName(locCols.get(j)));
                  fkCol.setReferencedColumnDefinition(referenceTableDefinition.getColumnDefinitionByName(refCols.get(j)));
                  newFK.addForeignKeyColumns(fkCol);
               }

               tableDefinition.addForeignKey(newFK);
               this.findAndAddToRelatedTables(newFK);
               break;
            case 15:
               UniqueKeyDefinition uniqueKey = (UniqueKeyDefinition)ao.getAlterObject();
               UniqueKeyDefinition oldUK = tableDefinition.removeUniqueKey(uniqueKey.getName());
               this.constraintNames.remove(oldUK.getName());
               UniqueKeyDefinition newUK = new UniqueKeyDefinition();
               newUK.setID(uniqueKey.getID());
               newUK.setName(uniqueKey.getName());

               for (String ukColName : uniqueKey.getColumns()) {
                  newUK.addColumn(ukColName);
               }

               tableDefinition.addUniqueKey(newUK);
               this.addConstraintName(newUK.getName());
               break;
            case 16:
               IndexDefinition indexDef = (IndexDefinition)ao.getAlterObject();
               IndexDefinition oldIdx = tableDefinition.removeIndex(indexDef.getName());
               this.constraintNames.remove(oldIdx.getName());
               IndexDefinition newIdx = new IndexDefinition();
               newIdx.setID(indexDef.getID());
               newIdx.setName(indexDef.getName());

               for (IndexColumnDefinition idxColDef : indexDef.getColumnDefnitions()) {
                  IndexColumnDefinition icd = new IndexColumnDefinition(
                     idxColDef.getColumnDefinition(), idxColDef.getSize(), idxColDef.isAscending(), idxColDef.isNullsFirst()
                  );
                  newIdx.addIndexColumnDefinition(icd);
               }

               tableDefinition.addIndex(newIdx);
               this.addConstraintName(newIdx.getName());
               break;
            case 18:
               Properties tableProp = (Properties)ao.getAlterObject();

               for (String key : tableProp.keySet()) {
                  if (key.equals("description")) {
                     String newDesc = tableProp.getProperty(key);
                     tableDefinition.setDescription(newDesc);
                  } else if (key.equals("display-name")) {
                     String newDisplayName = tableProp.getProperty(key);
                     tableDefinition.setDisplayName(newDisplayName);
                  } else if (key.equals("createtable")) {
                     boolean createTable = Boolean.valueOf(tableProp.getProperty(key));
                     tableDefinition.setCreateTable(createTable);
                  } else if (key.equals("modulename")) {
                     String newModuleName = tableProp.getProperty(key);
                     DataDictionary dD = this.moduleToEntitiesMap.get(tableDefinition.getModuleName());
                     TableDefinition td = dD.getTableDefinitionByName(tableName);
                     dD.removeTableDefinition(tableName);
                     tableDefinition.setModuleName(newModuleName);
                     td.setModuleName(newModuleName);
                     this.moduleToEntitiesMap.get(newModuleName).addTableDefinition(td);
                  } else if (key.equals("dc-type")) {
                     String oldDCType = tableDefinition.getDynamicColumnType();
                     String newDCType = tableProp.getProperty(key);
                     if (newDCType.isEmpty()) {
                        newDCType = null;
                     }

                     if (oldDCType != null
                        && !oldDCType.equals("nodc")
                        && (newDCType == null || newDCType.equals("nodc"))
                        && tableDefinition.getDynamicColumnNames() != null) {
                        for (String dynamicColumnName : new ArrayList<>(tableDefinition.getDynamicColumnNames())) {
                           tableDefinition.removeColumnDefinition(dynamicColumnName);
                        }
                     }

                     tableDefinition.setDynamicColumnType(newDCType);
                  }
               }
               break;
            case 19:
               ColumnDefinition addDynamicCD = (ColumnDefinition)ao.getAlterObject();
               columnDefinition = new ColumnDefinition();
               columnDefinition.setTableName(tableName);
               columnDefinition.setColumnID(addDynamicCD.getColumnID());
               columnDefinition.setColumnName(addDynamicCD.getColumnName());
               columnDefinition.setDataType(addDynamicCD.getDataType());
               columnDefinition.setDefaultValue(addDynamicCD.getDefaultValue());
               columnDefinition.setMaxLength(addDynamicCD.getMaxLength());
               columnDefinition.setNullable(addDynamicCD.isNullable());
               columnDefinition.setAllowedValues(addDynamicCD.getAllowedValues());
               columnDefinition.setUniqueValueGeneration(addDynamicCD.getUniqueValueGeneration());
               columnDefinition.setDescription(addDynamicCD.getDescription());
               columnDefinition.setDisplayName(addDynamicCD.getDisplayName());
               columnDefinition.setPrecision(addDynamicCD.getPrecision());
               columnDefinition.setSQLType(QueryUtil.getJavaSQLType(addDynamicCD.getDataType()));
               columnDefinition.setDynamic(addDynamicCD.isDynamic());
               columnDefinition.setUnique(addDynamicCD.isUnique());
               columnDefinition.setPhysicalColumn(addDynamicCD.getPhysicalColumn());
               tableDefinition.addColumnDefinition(columnDefinition);
               break;
            case 20:
               ColumnDefinition deleteDynamicCD = tableDefinition.removeColumnDefinition((String)ao.getAlterObject());
               break;
            case 21:
               ColumnDefinition modDynamicCD = (ColumnDefinition)ao.getAlterObject();
               columnDefinition = tableDefinition.getColumnDefinitionByName(modDynamicCD.getColumnName());
               columnDefinition.setDataType(modDynamicCD.getDataType());
               columnDefinition.setDefaultValue(modDynamicCD.getDefaultValue());
               columnDefinition.setMaxLength(modDynamicCD.getMaxLength());
               columnDefinition.setNullable(modDynamicCD.isNullable());
               columnDefinition.setAllowedValues(modDynamicCD.getAllowedValues());
               columnDefinition.setUniqueValueGeneration(modDynamicCD.getUniqueValueGeneration());
               columnDefinition.setDescription(modDynamicCD.getDescription());
               columnDefinition.setDisplayName(modDynamicCD.getDisplayName());
               columnDefinition.setSQLType(QueryUtil.getJavaSQLType(modDynamicCD.getDataType()));
               columnDefinition.setDynamic(modDynamicCD.isDynamic());
               columnDefinition.setPhysicalColumn(modDynamicCD.getPhysicalColumn());
               columnDefinition.setPrecision(modDynamicCD.getPrecision());
               columnDefinition.setUnique(modDynamicCD.isUnique());
         }
      }

      if (template) {
         TemplateMetaHandler templateMeta = this.getTemplateHandler(tableDefinition.getModuleName());
         templateMeta.alterTemplate(atq);
      }

      this.markIsUnique(tableDefinition);
   }

   private void addTableDefinitionToDefinitionMap(String newTableName, TableDefinition tableDefinition) {
      this.definitionsMap.put(newTableName, tableDefinition);
   }

   @Override
   public String getDefinedTableName(String tableName) throws MetaDataException {
      if (tableName != null) {
         String definedTableName = this.tableNameVsDefinedTableName.get(tableName.toLowerCase(Locale.ENGLISH));
         if (definedTableName != null) {
            return definedTableName;
         }
      }

      throw new MetaDataException("No such tableName exists :: [" + tableName + "]");
   }

   @Override
   public String getDefinedTableNameByDisplayName(String displayName) throws MetaDataException {
      if (displayName != null) {
         String displayNameinLC = displayName.toLowerCase(Locale.ENGLISH);
         if (this.displayNameVsDefinedTableName.containsKey(displayNameinLC)) {
            return this.displayNameVsDefinedTableName.get(displayNameinLC);
         }
      }

      return null;
   }

   @Override
   public String getDefinedColumnName(String tableName, String columnName) throws MetaDataException {
      TableDefinition td = this.getTableDefinitionByName(this.getDefinedTableName(tableName));
      String actualColName = td.getDefinedColumnName(columnName);
      if (actualColName == null) {
         throw new MetaDataException("No such column :: [" + columnName + "] exists in the tableName :: [" + tableName + "]");
      } else {
         return actualColName;
      }
   }

   @Override
   public String getModuleNameOfTable(String tableName) {
      if (tableName == null) {
         return null;
      } else {
         for (Entry entry : this.moduleToEntitiesMap.entrySet()) {
            DataDictionary dd = (DataDictionary)entry.getValue();
            if (dd.getTableDefinitionByName(tableName) != null) {
               return (String)entry.getKey();
            }
         }

         return null;
      }
   }

   @Override
   public Enumeration getAllTableDefinitions() throws MetaDataException {
      return Collections.enumeration(this.definitionsMap.values());
   }

   @Override
   public List getTableDefinitions() throws MetaDataException {
      List list = new ArrayList<>(this.definitionsMap.values());
      return Collections.unmodifiableList(list);
   }

   @Override
   public List<String> getTableNamesInDefinedOrder() throws MetaDataException {
      List list = new ArrayList<>(this.definitionsMap.keySet());
      List sortedList = null;

      try {
         sortedList = PersistenceUtil.sortTables(list);
      } catch (DataAccessException var4) {
         throw new MetaDataException("Exception occured while sorting tables: " + var4.getMessage());
      }

      return Collections.unmodifiableList(sortedList);
   }

   @Override
   public TableDefinition getTableDefinitionByName(String tableName) throws MetaDataException {
      return this.getTableDefinitionInternal(tableName);
   }

   private TableDefinition getTableDefinitionInternal(String tableName) throws MetaDataException {
      if (AppResources.GET_TD_FOR_ANY_TABLENAME_CASE) {
         String definedTableName = this.tableNameVsDefinedTableName.get(tableName.toLowerCase(Locale.ENGLISH));
         if (definedTableName != null) {
            tableName = definedTableName;
         }
      }

      TableDefinition toRet = this.definitionsMap.get(tableName);
      if (toRet != null) {
         return toRet;
      } else {
         String templateTableName = null;

         for (String moduleName : this.moduleToEntitiesMap.keySet()) {
            TemplateMetaHandler tmh = this.moduleToEntitiesMap.get(moduleName).getTemplateMetaHandler();
            if (tmh != null) {
               templateTableName = tmh.getTemplateName(tableName);
               if (templateTableName != null) {
                  toRet = this.definitionsMap.get(templateTableName);
                  if (toRet != null) {
                     return toRet;
                  }
               }
            }
         }

         if (this.defaultTemplateHandler != null) {
            templateTableName = this.defaultTemplateHandler.getTemplateName(tableName);
            if (templateTableName != null) {
               return this.definitionsMap.get(templateTableName);
            }
         }

         return null;
      }
   }

   @Override
   public ForeignKeyDefinition getForeignKeyDefinitionByName(String fkName) throws MetaDataException {
      return this.fkMap.get(fkName);
   }

   @Override
   public DataDictionary getDataDictionary(String moduleName) throws MetaDataException {
      return this.moduleToEntitiesMap.get(moduleName);
   }

   @Override
   public List getAllRelatedTableDefinitions(String tableName) throws MetaDataException {
      return this.referringTablesHash.get(tableName);
   }

   @Override
   public List getForeignKeys(String tableName1, String tableName2) throws MetaDataException {
      TableDefinition t1 = this.getTableDefinitionByName(tableName1);
      TableDefinition t2 = this.getTableDefinitionByName(tableName2);
      if (t1 != null && t2 != null) {
         List fkDefs = this.findFKs(t1, t2.getTableName());
         if (fkDefs == null) {
            fkDefs = this.findFKs(t2, t1.getTableName());
         }

         return fkDefs;
      } else {
         return null;
      }
   }

   private List findFKs(TableDefinition slaveTable, String masterTableName) {
      List foreignKeys = slaveTable.getForeignKeyList();
      if (foreignKeys == null) {
         return null;
      } else {
         List retList = new ArrayList();
         int size = foreignKeys.size();

         for (int i = 0; i < size; i++) {
            ForeignKeyDefinition fd = (ForeignKeyDefinition)foreignKeys.get(i);
            if (fd.getMasterTableName().equals(masterTableName)) {
               retList.add(fd);
            }
         }

         return retList.isEmpty() ? null : retList;
      }
   }

   @Override
   public void removeDataDictionaryConfiguration(String moduleName) throws MetaDataException {
      if (moduleName != null && this.moduleToEntitiesMap.get(moduleName) != null) {
         DataDictionary dd = this.moduleToEntitiesMap.get(moduleName);
         if (dd != null) {
            List definitionList = dd.getTableDefinitions();
            int size = definitionList.size();

            for (int i = 0; i < size; i++) {
               TableDefinition tableDefinition = (TableDefinition)definitionList.get(i);
               this.removeReferencesOf(tableDefinition);
            }
         }

         this.moduleToEntitiesMap.remove(moduleName);
      } else {
         throw new MetaDataException("Invalid module name " + moduleName);
      }
   }

   @Override
   public boolean removeTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      TableDefinition td = this.getTableDefinitionByName(templateTableName);
      if (td != null && td.isTemplate()) {
         TemplateMetaHandler templateMeta = this.getTemplateHandler(td.getModuleName());
         return templateMeta.removeTemplateInstance(templateTableName, instanceId);
      } else {
         throw new IllegalArgumentException("No such template-table [" + templateTableName + "]");
      }
   }

   @Override
   public boolean removeTableDefinition(String tableName) throws MetaDataException {
      String moduleName = null;
      if (tableName != null && (moduleName = this.getModuleNameOfTable(tableName)) != null) {
         DataDictionary dd = this.moduleToEntitiesMap.get(moduleName);
         if (dd == null) {
            OUT.log(Level.WARNING, "Problem in removeTableDefinition of [{0}]. No such module [{1}]", new Object[]{tableName, moduleName});
         }

         TableDefinition tableDefinition = this.getTableDefinitionByName(tableName);
         this.removeReferencesOf(tableDefinition);
         OUT.log(Level.FINEST, "Removing the table :: [{0}] from the Cache", tableName);
         if (dd != null) {
            dd.removeTableDefinition(tableName);
         }

         return true;
      } else {
         throw new MetaDataException("Invalid table name " + tableName);
      }
   }

   private void removeReferencesOf(TableDefinition tableDefinition) {
      String tableDefinitionName = tableDefinition.getTableName();
      OUT.log(Level.FINE, " Removing table definition {0}", tableDefinitionName);
      this.definitionsMap.remove(tableDefinitionName);
      this.tableNameVsDefinedTableName.remove(tableDefinition.getTableName().toLowerCase(Locale.ENGLISH));
      String displayName = tableDefinition.getDisplayName().toLowerCase(Locale.ENGLISH);
      this.displayNameVsDefinedTableName.remove(displayName);
      this.constraintNames.remove(tableDefinition.getPrimaryKey().getName());
      if (tableDefinition.getIndexes() != null) {
         for (IndexDefinition idx : tableDefinition.getIndexes()) {
            this.constraintNames.remove(idx.getName());
         }
      }

      if (tableDefinition.getUniqueKeys() != null) {
         for (UniqueKeyDefinition uk : tableDefinition.getUniqueKeys()) {
            this.constraintNames.remove(uk.getName());
         }
      }

      List fkList = tableDefinition.getForeignKeyList();
      this.referringFKsHash.remove(tableDefinitionName);
      if (fkList != null) {
         int fkSize = fkList.size();

         for (int j = 0; j < fkSize; j++) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(j);
            String fkName = fkDef.getName();
            ForeignKeyDefinition conDef = this.fkMap.remove(fkName);
            this.constraintNames.remove(fkName);
            String masterTableName = fkDef.getMasterTableName();
            List referringFKList = this.referringFKsHash.get(masterTableName);
            if (referringFKList != null) {
               Iterator itr = referringFKList.iterator();

               while (itr.hasNext()) {
                  ForeignKeyDefinition fk = (ForeignKeyDefinition)itr.next();
                  if (fk.getName().equals(fkName)) {
                     itr.remove();
                     break;
                  }
               }
            }
         }
      }

      this.referringTablesHash.remove(tableDefinitionName);

      for (String tableName : this.referringTablesHash.keySet()) {
         List referringTablesList = this.referringTablesHash.get(tableName);
         boolean loop = true;

         do {
            loop = referringTablesList.remove(tableDefinition);
         } while (loop);
      }
   }

   @Override
   public List getReferringForeignKeyDefinitions(String tableName) {
      return this.referringFKsHash.get(tableName);
   }

   @Override
   public void dump() {
      StringBuffer buff = new StringBuffer();
      buff.append("<Information_in_MetaDataUtil>");
      buff.append("<definitionsMap>");

      for (String defnName : this.definitionsMap.keySet()) {
         buff.append("<definition name=" + defnName + "/>");
      }

      buff.append("</definitionsMap>");
      buff.append("<moduleToEntitiesMap>");

      for (String defnName : this.moduleToEntitiesMap.keySet()) {
         buff.append("<module name=" + defnName + " ddName=" + this.moduleToEntitiesMap.get(defnName).getName() + "/>");
      }

      buff.append("</moduleToEntitiesMap>");
      buff.append("<referringTablesHash>");

      for (String defnName : this.referringTablesHash.keySet()) {
         buff.append("<table name=" + defnName + ">");
         List referringTables = this.referringTablesHash.get(defnName);

         for (int i = 0; i < referringTables.size(); i++) {
            buff.append("<referredTable name=" + ((TableDefinition)referringTables.get(i)).getTableName() + "/>");
         }

         buff.append("</table>");
      }

      buff.append("</referringTablesHash>");
      buff.append("<referringFKsHash>");

      for (String defnName : this.referringFKsHash.keySet()) {
         buff.append("<table name=" + defnName + ">");
         List referringFKs = this.referringFKsHash.get(defnName);

         for (int i = 0; i < referringFKs.size(); i++) {
            buff.append("<referringFK name=" + ((ForeignKeyDefinition)referringFKs.get(i)).getName() + "/>");
         }

         buff.append("</table>");
      }

      buff.append("</referringFKsHash>");
      buff.append("<fkMap>");

      for (String defnName : this.fkMap.keySet()) {
         buff.append("<foreignKey name=" + defnName + " fkName=" + this.fkMap.get(defnName).getName() + "/>");
      }

      buff.append("</fkMap>");
      buff.append("</Information_in_MetaDataUtil>");
      OUT.log(Level.INFO, buff.toString());
   }

   @Override
   public void setLoaded(boolean isLoaded) {
      this.isLoaded = isLoaded;
   }

   @Override
   public boolean isLoaded() {
      return this.isLoaded;
   }

   @Override
   public List<TemplateMetaHandler> getTemplateHandlers() {
      return new ArrayList<>(this.ddNameVsTemplateHandler.values());
   }

   private void addConstraintName(String name) throws MetaDataException {
      if (!this.constraintNames.contains(name)) {
         this.constraintNames.add(name);
      } else {
         throw new MetaDataException("Already a tableName / constraintName has been defined with this name :: [" + name + "], hence cannot be reused.");
      }
   }

   @Override
   public void clearConstrainsMap() {
      this.constraintNames.clear();
   }

   private void validateColumn(TableDefinition td, String columnName, int throwException) throws MetaDataException {
      if (throwException == 1002 && td.getColumnDefinitionByName(columnName) == null) {
         throw new MetaDataException("No column with this name [" + columnName + "] found in this table [" + td.getTableName() + "]");
      } else if (throwException == 1001 && td.getColumnDefinitionByName(columnName) != null) {
         throw new MetaDataException("Already a column with this name [" + columnName + "] found in this table [" + td.getTableName() + "]");
      }
   }

   private void validate_Table_Constraint_Name(String name, int throwException) throws MetaDataException {
      if (throwException == 1001) {
         if (this.definitionsMap.containsKey(name)) {
            throw new MetaDataException("Already a tableName with this name :: [" + name + "] found");
         }

         if (this.constraintNames.contains(name)) {
            throw new MetaDataException("Already a constraintName with this name :: [" + name + "] found");
         }
      } else if (throwException == 1002 && !this.constraintNames.contains(name)) {
         throw new MetaDataException("No constraint with this name [" + name + "] is defined");
      }
   }

   @Override
   public void validateAlterTableQuery(AlterTableQuery alterTableQuery) throws MetaDataException {
      String tableName = alterTableQuery.getTableName();
      TableDefinition td = this.getTableDefinitionByName(tableName);
      List<AlterOperation> operations = alterTableQuery.getAlterOperations();
      List<ColumnDefinition> newColumns = new ArrayList<>();

      for (int i = 0; i < operations.size(); i++) {
         AlterOperation alterOperation = operations.get(i);
         if (alterOperation.getOperationType() == 1) {
            newColumns.add((ColumnDefinition)alterOperation.getAlterObject());
         }
      }

      for (AlterOperation ao : operations) {
         switch (ao.getOperationType()) {
            case 1:
               ColumnDefinition addColDef = (ColumnDefinition)ao.getAlterObject();
               addColDef.validate();
               if (addColDef.getColumnName().length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
                  throw new MetaDataException(
                     "The ColumnName \""
                        + addColDef.getColumnName()
                        + "\" has "
                        + addColDef.getColumnName().length()
                        + " characters. But it should not exceed "
                        + MetaDataUtil.DBOBJECT_NAMELENGTH
                        + "."
                  );
               }

               this.validateColumn(td, addColDef.getColumnName(), 1001);
               break;
            case 2:
               ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
               colDef.validate();
               this.validateColumn(td, colDef.getColumnName(), 1002);
               if (td.getColumnDefinitionByName(colDef.getColumnName()).isDynamic()) {
                  throw new MetaDataException("The table is of dynamic type. Kindly use modifyDynamicColumn API instead of modifyColumn.");
               }

               boolean isPkColumn = td.getPrimaryKey().getColumnList().contains(colDef.getColumnName());
               String oldDataType = td.getColumnDefinitionByName(colDef.getColumnName()).getDataType();
               if (!isPkColumn || !colDef.getDataType().equals("SCHAR") && !colDef.getDataType().equals("BLOB") && !colDef.getDataType().equals("SBLOB")) {
                  break;
               }

               throw new MetaDataException(
                  "The data-type of Primary-key column \""
                     + tableName
                     + "."
                     + colDef.getColumnName()
                     + "\" cannot be changed from \""
                     + oldDataType
                     + "\" to \""
                     + colDef.getDataType()
                     + "\""
               );
            case 3:
            case 20:
               String delColName = (String)ao.getAlterObject();
               this.validateColumn(td, delColName, 1002);
               break;
            case 4:
            case 15:
               UniqueKeyDefinition ukDef = (UniqueKeyDefinition)ao.getAlterObject();
               if (ao.getOperationType() == 4) {
                  this.validate_Table_Constraint_Name(ukDef.getName(), 1001);
               } else {
                  this.validate_Table_Constraint_Name(ukDef.getName(), 1002);
               }

               ParserUtil.validateUniqueKey(td, ukDef, newColumns);
               break;
            case 5:
               String delUKName = (String)ao.getAlterObject();
               this.validate_Table_Constraint_Name(delUKName, 1002);
               break;
            case 6:
            case 14:
               ForeignKeyDefinition fkDef = (ForeignKeyDefinition)ao.getAlterObject();
               if (ao.getOperationType() == 6) {
                  this.validate_Table_Constraint_Name(fkDef.getName(), 1001);
               } else {
                  this.validate_Table_Constraint_Name(fkDef.getName(), 1002);
               }

               TableDefinition masterTable = this.getTableDefinitionByName(fkDef.getMasterTableName());
               if (masterTable == null) {
                  throw new MetaDataException(
                     "The master table \"" + fkDef.getMasterTableName() + "\" in foreign-key \"" + tableName + "." + fkDef.getName() + "\" doesn't exists."
                  );
               }

               if (fkDef.getSlaveTableName() != null && !fkDef.getSlaveTableName().equals(tableName)) {
                  throw new MetaDataException(
                     "The table Name \""
                        + tableName
                        + "\" and slave table Name \""
                        + fkDef.getSlaveTableName()
                        + "\" were not same in the foreign-key\""
                        + fkDef.getName()
                        + "\"."
                  );
               }

               ParserUtil.validateFK(masterTable, td, fkDef, newColumns);
               break;
            case 7:
               String delFKName = (String)ao.getAlterObject();
               this.validate_Table_Constraint_Name(delFKName, 1002);
               break;
            case 8:
               String delPKName = (String)ao.getAlterObject();
               this.validate_Table_Constraint_Name(delPKName, 1002);
               PrimaryKeyDefinition existingPK = td.getPrimaryKey();
               if (existingPK.getColumnList().isEmpty()) {
                  throw new MetaDataException("Primary-key not exists for table \"" + tableName + "\".");
               }
               break;
            case 9:
               PrimaryKeyDefinition existingPK = td.getPrimaryKey();
               if (!existingPK.getColumnList().isEmpty()) {
                  throw new MetaDataException("Already Primary-key exists for table \"" + tableName + "\".");
               }

               ParserUtil.validatePrimaryKey(td, (PrimaryKeyDefinition)ao.getAlterObject(), newColumns);
               break;
            case 10:
            case 16:
               IndexDefinition idxDef = (IndexDefinition)ao.getAlterObject();
               if (ao.getOperationType() == 10) {
                  this.validate_Table_Constraint_Name(idxDef.getName(), 1001);
                  td.validateIndexDefinition(idxDef);
               } else {
                  this.validate_Table_Constraint_Name(idxDef.getName(), 1002);
               }

               ParserUtil.validateIndexDefinition(td, idxDef, newColumns);
               break;
            case 11:
               String delIdxName = (String)ao.getAlterObject();
               this.validate_Table_Constraint_Name(delIdxName, 1002);
               break;
            case 12:
            case 22:
               String[] names = (String[])ao.getAlterObject();
               this.validateColumn(td, names[0], 1002);
               this.validateColumn(td, names[1], 1001);
               String newColumnName = names[1];
               if (newColumnName.length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
                  throw new MetaDataException(
                     "The new ColumnName \""
                        + newColumnName
                        + "\" has "
                        + newColumnName.length()
                        + " characters. But it should not exceed "
                        + MetaDataUtil.DBOBJECT_NAMELENGTH
                        + "."
                  );
               }
               break;
            case 13:
               String newTableName = (String)ao.getAlterObject();
               this.validate_Table_Constraint_Name(newTableName, 1001);
               if (newTableName.length() > MetaDataUtil.DBOBJECT_NAMELENGTH) {
                  throw new MetaDataException(
                     "The new tableName \""
                        + newTableName
                        + "\" has "
                        + newTableName.length()
                        + " characters. But it should not exceed "
                        + MetaDataUtil.DBOBJECT_NAMELENGTH
                        + "."
                  );
               }
               break;
            case 17:
               PrimaryKeyDefinition existingPK = td.getPrimaryKey();
               if (existingPK.getColumnList().isEmpty()) {
                  throw new MetaDataException("Primary-key not exists for table \"" + tableName + "\".");
               }

               String oldName = ((Object[])ao.getAlterObject())[0].toString();
               this.validate_Table_Constraint_Name(oldName, 1002);
               PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])ao.getAlterObject())[1];
               ParserUtil.validatePrimaryKey(td, pk, newColumns);
               break;
            case 18:
               Properties tableProp = (Properties)ao.getAlterObject();

               for (String key : tableProp.keySet()) {
                  if (key.equals("dc-type") && !MigrationUtil.isMigrationRunning() && !DBMigrationUtil.isDBMigrationRunning()) {
                     throw new IllegalArgumentException("Cannot modify dc-type for the given table :: " + tableName);
                  }
               }

               if (tableProp.containsKey("dc-type")) {
                  String oldDcType = td.getDynamicColumnType();
                  String newDcType = tableProp.getProperty("dc-type");
                  if (oldDcType != null && !newDcType.isEmpty() && !oldDcType.equals(newDcType)) {
                     throw new MetaDataException(
                        "The dc-type of table \"" + tableName + "\" cannot be changed from \"" + oldDcType + "\" to \"" + newDcType + "\"."
                     );
                  }
               }
               break;
            case 19:
               ColumnDefinition addDyColDef = (ColumnDefinition)ao.getAlterObject();
               addDyColDef.setDynamic(true);
               addDyColDef.validate();
               this.validateColumn(td, addDyColDef.getColumnName(), 1001);
               break;
            case 21:
               ColumnDefinition colDyDef = (ColumnDefinition)ao.getAlterObject();
               colDyDef.setDynamic(true);
               colDyDef.validate();
               this.validateColumn(td, colDyDef.getColumnName(), 1002);
               if (!td.getColumnDefinitionByName(colDyDef.getColumnName()).isDynamic()) {
                  throw new MetaDataException("The table is not of dynamic type. Kindly use modifyColumn API instead of modifyDynamicColumn.");
               }

               boolean isPkCol = td.getPrimaryKey().getColumnList().contains(colDyDef.getColumnName());
               String oldDyDataType = td.getColumnDefinitionByName(colDyDef.getColumnName()).getDataType();
               if (!isPkCol || !colDyDef.getDataType().equals("SCHAR") && !colDyDef.getDataType().equals("BLOB") && !colDyDef.getDataType().equals("SBLOB")) {
                  break;
               }

               throw new MetaDataException(
                  "The data-type of Primary-key column \""
                     + tableName
                     + "."
                     + colDyDef.getColumnName()
                     + "\" cannot be changed from \""
                     + oldDyDataType
                     + "\" to \""
                     + colDyDef.getDataType()
                     + "\""
               );
            default:
               throw new IllegalArgumentException(
                  "Unknown operationType :: [" + ao.getOperationType() + "] found in this alterTableQuery :: " + alterTableQuery
               );
         }
      }
   }

   @Override
   public void loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      if (!this.areDynamicCustomAttrLoaded) {
         this.customAttributes.putAll(customAttributeHandler.loadDynamicCustomDDAttributes());
         this.areDynamicCustomAttrLoaded = true;
      }
   }

   @Override
   public String getAttribute(String tableName, String columnName, String attributeName) throws MetaDataException {
      return this.getAttribute(this.getKey(tableName, columnName, attributeName));
   }

   @Override
   public String getAttribute(String tableName, String attributeName) throws MetaDataException {
      return this.getAttribute(this.getKey(tableName, null, attributeName));
   }

   @Override
   public String getAttribute(String key) throws MetaDataException {
      try {
         this.loadDynamicCustomDDAttributes();
      } catch (Exception var3) {
         var3.printStackTrace();
         throw new MetaDataException("Exception occurred while loading dynamic custom Attributes", var3);
      }

      return this.customAttributes.get(key);
   }

   @Override
   public boolean isAttributePresentFor(String tableName) throws MetaDataException {
      try {
         this.loadDynamicCustomDDAttributes();
      } catch (Exception var4) {
         OUT.log(Level.SEVERE, "Exception occurred while loading dynamic custom Attributes", (Throwable)var4);
         throw new MetaDataException("Exception occurred while loading dynamic custom Attributes", var4);
      }

      for (String key : this.customAttributes.keySet()) {
         if (key.startsWith(tableName + ".")) {
            return true;
         }
      }

      return false;
   }

   private String getKey(String tableName, String columnName, String attributeName) {
      String key = null;
      if (columnName != null) {
         key = tableName + "." + columnName + "." + attributeName;
      } else {
         key = tableName + "." + attributeName;
      }

      return key;
   }

   @Override
   public void loadCustomAttributes(List<URL> listOfExtendedDDFiles, boolean validate, boolean loadDynamicAttributes) throws Exception {
      if (this.customAttributes == null) {
         this.customAttributes = new ConcurrentHashMap<>(16, 0.75F, 1);
      }

      this.customAttributes.putAll(MetaDataUtil.getCustomAttributes(listOfExtendedDDFiles, validate));
      if (loadDynamicAttributes) {
         this.loadDynamicCustomDDAttributes();
      }
   }

   @Override
   public boolean setAttribute(String tableName, String columnName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      CustomAttributeValidator instance = MetaDataUtil.getValidator(attributeName);
      String key = this.getKey(tableName, columnName, attributeName);
      if (instance.validateDynamicAttribute(key, this.getAttribute(key), value)
         && customAttributeHandler.setAttribute(tableName, columnName, attributeName, value)) {
         this.customAttributes.put(key, value);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean setAttribute(String tableName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      return this.setAttribute(tableName, null, attributeName, value);
   }

   @Override
   public boolean removeAttribute(String tableName, String columnName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      if (customAttributeHandler.removeAttribute(tableName, columnName, attributeName)) {
         this.customAttributes.remove(this.getKey(tableName, columnName, attributeName));
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean removeAttribute(String tableName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return this.removeAttribute(tableName, null, attributeName);
   }

   @Override
   public void removeCustomAttributeConfigurations() {
      this.customAttributes.clear();
   }
}
