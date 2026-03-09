package com.adventnet.persistence;

import com.adventnet.db.adapter.DTTransformationUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataChangeEvent;
import com.adventnet.db.persistence.metadata.MetaDataChangeListener;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.MetaDataPreChangeEvent;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.GetUtil;
import com.adventnet.persistence.internal.Operation;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.template.TemplateUtil;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URISyntaxException;
import java.net.URL;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.transaction.Transaction;
import javax.transaction.TransactionManager;

public class DataAccess {
   private static final Logger OUT = Logger.getLogger(DataAccess.class.getName());
   private static final String CLASS_NAME = DataAccess.class.getName();
   private static TransactionManager tm;
   private static List nullList = new ArrayList();
   private static String transactionMgrJNDIName = "java:/TransactionManager";
   private static Map<String, HashSet<String>> convertableDataTypes = new HashMap<>();
   private static final String TABLE_NAME = "TABLE_NAME";
   private static DataSource dataSource = null;
   private static boolean readOnlyMode = Boolean.getBoolean("app.readonly.mode");
   private static List listenerList = new ArrayList();
   private static final String ENABLE_CBH = "enable.callbackhandlers";
   private static boolean isCallbackHandlersEnabled = false;
   private static ThreadLocal<Boolean> invokeCBH = new ThreadLocal<>();
   private static Map<String, MigrationCallbackHandler> tbNameVsCBH = new HashMap<>();

   private DataAccess() {
   }

   public static void setDataSource(DataSource ds) {
      if (dataSource != null) {
         Exception exc = new Exception("Stack Trace");
         OUT.log(Level.WARNING, "Somebody is trying to change the data source. Ignoring.", (Throwable)exc);
      } else {
         dataSource = ds;
         initializeMigrationCallbackHandlerMap();
      }
   }

   public static void setTransactionManager(TransactionManager transMgr) {
      if (tm != null) {
         Exception exc = new Exception("Transaction Manager is already set");
         OUT.log(Level.WARNING, "Somebody is trying to change the Transaction Manager. Ignoring.", (Throwable)exc);
      } else {
         tm = transMgr;
      }
   }

   public static TransactionManager getTransactionManager() {
      return tm;
   }

   public static DataObject constructDataObject() throws DataAccessException {
      DataObject dob = new WritableDataObject();
      return dob;
   }

   public static DataObject add(DataObject dataObject) throws DataAccessException {
      return add(dataObject, true);
   }

   static DataObject add(DataObject dataObject, boolean checkSystem) throws DataAccessException {
      OUT.entering(CLASS_NAME, "add", dataObject);
      if (!dataObject.isValidated()) {
         dataObject.validate();
      }

      if (PersistenceInitializer.onSAS()) {
         invokeCallbackHandlersFor(dataObject);
      }

      List tableNames = dataObject.getTableNames();
      if (tableNames != null && !tableNames.isEmpty()) {
         if (checkSystem) {
            for (String tableName : tableNames) {
               checkForSystemTable(tableName);
            }
         }

         List sortedTableNames = PersistenceUtil.sortTables(tableNames);
         Connection conn = null;

         try {
            conn = getRelationalAPI().getConnection();
            int size = sortedTableNames.size();
            PersistenceUtil.handlePreExec(sortedTableNames, conn, dataObject);

            for (int i = 0; i < size; i++) {
               String tableName = (String)sortedTableNames.get(i);
               Iterator iterator = dataObject.getRows(tableName);

               try {
                  while (iterator.hasNext()) {
                     Row thisRow = (Row)iterator.next();
                     List<String> columns = MetaDataUtil.getTableDefinitionByName(tableName).getColumnNames();
                     fillGenValues(tableName, columns.toArray(new String[columns.size()]), thisRow.getValues().toArray(), thisRow);
                     Operation.addRow(1, thisRow);
                     dataObject.updateRow(thisRow);
                  }

                  iterator = dataObject.getRows(tableName);
                  insertRows(tableName, iterator, conn);
               } catch (DataAccessException var33) {
                  int[] err = var33.getUpdateCounts();
                  if (err != null) {
                     var33.setErrRows(dataObject.getRows(tableName));
                  }

                  OUT.log(
                     Level.FINE,
                     "\nException occured while inserting the following row(s) in the table ["
                        + tableName
                        + "]: \n\n"
                        + var33.getErrRowsAsString()
                        + "\n\nMessage : "
                        + var33.getMessage()
                        + "\n\nError code : "
                        + var33.getErrorCode()
                        + "\n\n"
                  );
                  throw var33;
               } catch (MetaDataException var34) {
                  throw new DataAccessException("Exception occured while getting the table definition for the table " + tableName, var34);
               }
            }
         } catch (SQLException var35) {
            OUT.log(Level.WARNING, "SQL Exception while fetching connection ", (Throwable)var35);
            throw createDataAccessException(var35);
         } finally {
            try {
               if (conn != null) {
                  PersistenceUtil.handlePostExec(sortedTableNames, conn, dataObject);
               }
            } finally {
               safeClose(conn);
            }
         }

         clearAndStartRecording(dataObject);
         OUT.exiting(CLASS_NAME, "add", dataObject);
         return dataObject;
      } else {
         OUT.exiting(CLASS_NAME, "add", "No rows found for insertion");
         return dataObject;
      }
   }

   private static void processInsertRows(List sortedTableList, HashMap tableVsActionInfo, Connection conn, DataObject writDataObject) throws DataAccessException {
      int size = sortedTableList.size();
      RelationalAPI relAPI = getRelationalAPI();
      PersistenceUtil.handlePreExec(sortedTableList, conn, writDataObject);

      try {
         for (int i = 0; i < size; i++) {
            String tableName = (String)sortedTableList.get(i);
            ArrayList insertActionsList = (ArrayList)tableVsActionInfo.get(tableName);
            int insertListSize = insertActionsList.size();
            if (insertListSize > 0) {
               Iterator itr = insertActionsList.iterator();
               ArrayList rowList = new ArrayList(insertListSize);

               while (itr.hasNext()) {
                  ActionInfo insertActInfo = (ActionInfo)itr.next();
                  Row thisRow = insertActInfo.getValue();

                  List<String> columns;
                  try {
                     columns = MetaDataUtil.getTableDefinitionByName(tableName).getColumnNames();
                  } catch (MetaDataException var20) {
                     throw new DataAccessException("Exception occured while getting the table definition for the table " + tableName, var20);
                  }

                  fillGenValues(tableName, columns.toArray(new String[columns.size()]), thisRow.getValues().toArray(), thisRow);
                  Operation.addRow(1, thisRow);
                  rowList.add(insertActInfo.getValue());
               }

               try {
                  insertRows(tableName, rowList.iterator(), conn);
               } catch (DataAccessException var21) {
                  int[] err = var21.getUpdateCounts();
                  if (err != null) {
                     var21.setErrRows(rowList.iterator());
                  }

                  OUT.log(
                     Level.FINE,
                     "\nException occured while inserting the following row(s) in the table ["
                        + tableName
                        + "]: \n\n"
                        + var21.getErrRowsAsString()
                        + "\n\nMessage : "
                        + var21.getMessage()
                        + "\n\nError code : "
                        + var21.getErrorCode()
                        + "\n\n"
                  );
                  throw var21;
               }
            }
         }
      } finally {
         PersistenceUtil.handlePostExec(sortedTableList, conn, writDataObject);
      }
   }

   private static void processUpdateRows(List sortedTableList, HashMap tableVsActionInfo, Connection conn, DataObject writDataObject) throws DataAccessException, MetaDataException, QueryConstructionException {
      int size = sortedTableList.size();
      RelationalAPI relAPI = getRelationalAPI();
      PersistenceUtil.handlePreExec(sortedTableList, conn, writDataObject);
      Map<String, Object> dyValues = new LinkedHashMap<>();
      Map<String, Integer> dyColVsSQLTypes = new LinkedHashMap<>();

      try {
         for (int k = 0; k < size; k++) {
            ArrayList actionInfosList = (ArrayList)tableVsActionInfo.get(sortedTableList.get(k));
            int tabActSize = actionInfosList.size();
            int[] changedColumnIndices = null;
            PreparedStatement ps = null;
            List rows = new ArrayList(tabActSize);

            try {
               for (int i = 0; i < tabActSize; i++) {
                  ActionInfo info = (ActionInfo)actionInfosList.get(i);
                  Row thisRow = info.getValue();
                  rows.add(thisRow);
                  if (changedColumnIndices == null) {
                     ps = relAPI.createUpdateStatement(thisRow.getOriginalTableName(), thisRow.getChangedColumnIndex(), thisRow.getValues(), conn);
                     if (ps == null) {
                        continue;
                     }
                  } else if (!Arrays.equals(changedColumnIndices, thisRow.getChangedColumnIndex())) {
                     try {
                        getRelationalAPI().executeBatch(ps);
                     } catch (SQLException var77) {
                        OUT.log(Level.WARNING, "SQLException while updating the Row {0}", thisRow);
                        throw createDataAccessException(var77.getMessage(), var77, thisRow.getTableName());
                     } finally {
                        safeClose(ps);
                     }

                     ps = relAPI.createUpdateStatement(thisRow.getOriginalTableName(), thisRow.getChangedColumnIndex(), thisRow.getValues(), conn);
                     if (ps == null) {
                        continue;
                     }
                  }

                  changedColumnIndices = thisRow.getChangedColumnIndex();
                  int dcSize = changedColumnIndices.length;
                  int actIndexForKey = 0;
                  int dyIndex = -1;
                  String dcType = MetaDataUtil.getTableDefinitionByName(thisRow.getOriginalTableName()).getDynamicColumnType();
                  dyValues.clear();
                  dyColVsSQLTypes.clear();
                  int functionArgs = 0;

                  for (int j = 0; j < dcSize; j++) {
                     int changedIndex = changedColumnIndices[j];
                     Object value = thisRow.get(changedIndex);
                     if (value instanceof UniqueValueHolder) {
                        value = generateValue(thisRow.getTableName(), (UniqueValueHolder)value);
                        thisRow.setBlindly(changedIndex, value, false);
                     }

                     String datatype = thisRow.getColumnType(changedIndex);
                     int javaSQLType = thisRow.getSQLType(changedIndex);
                     String database = relAPI.getDBAdapter().getDBType();
                     if (DataTypeUtil.isUDT(datatype)) {
                        DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(datatype);

                        try {
                           value = DTTransformationUtil.transform(
                              thisRow.getTableName(), (String)thisRow.getColumns().get(changedIndex - 1), value, datatype, database
                           );
                        } catch (Exception var76) {
                           throw new SQLException("Exception while transforming data." + var76);
                        }

                        if (dataDef.getDTAdapter(database) == null) {
                           throw new IllegalArgumentException("DTAdapter not defined for type :: " + datatype);
                        }

                        javaSQLType = dataDef.getDTAdapter(database).getJavaSQLType();
                     }

                     if (!(value instanceof Function)) {
                        relAPI.setValue(ps, j + 1 + functionArgs, javaSQLType, value);
                     } else {
                        Object[] args = ((Function)value).getFunctionArguments();
                        int colArgs = 0;

                        for (int it = 0; it < args.length; it++) {
                           if (!(args[it] instanceof Column)) {
                              int valueType = findValType(args[it]);
                              relAPI.setValue(ps, j + 1 + it - colArgs + functionArgs, valueType, args[it]);
                           } else {
                              colArgs++;
                           }
                        }

                        functionArgs += args.length - colArgs - 1;
                     }

                     TableDefinition td = MetaDataUtil.getTableDefinitionByName(thisRow.getOriginalTableName());
                     if (((ColumnDefinition)td.getColumnList().get(changedIndex - 1)).isDynamic()) {
                        if (dyValues.size() == 0) {
                           dyIndex = j;
                        }

                        dyValues.put(((ColumnDefinition)td.getColumnList().get(changedIndex - 1)).getColumnName(), value);
                        dyColVsSQLTypes.put(((ColumnDefinition)td.getColumnList().get(changedIndex - 1)).getColumnName(), javaSQLType);
                     } else {
                        actIndexForKey++;
                     }
                  }

                  if (dyValues != null && dyValues.size() != 0) {
                     relAPI.setValue(ps, dyIndex + 1, dyColVsSQLTypes, dyValues, dcType);
                     actIndexForKey = ps.getParameterMetaData().getParameterCount() - thisRow.getKeyIndices().length;
                  }

                  int[] keyIndices = thisRow.getKeyIndices();

                  for (int j = 0; j < keyIndices.length; j++) {
                     int changedIndexx = keyIndices[j];
                     Object valuex = thisRow.getOriginalValue(changedIndexx);
                     if (valuex == null || valuex instanceof UniqueValueHolder) {
                        valuex = thisRow.get(changedIndexx);
                     }

                     String datatypex = thisRow.getColumnType(changedIndexx);
                     int javaSQLTypex = thisRow.getSQLType(changedIndexx);
                     String databasex = relAPI.getDBAdapter().getDBType();
                     DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(datatypex);
                     if (dataDef != null && dataDef.getMeta() != null) {
                        try {
                           valuex = DTTransformationUtil.transform(
                              thisRow.getTableName(), (String)thisRow.getColumns().get(changedIndexx - 1), valuex, datatypex, databasex
                           );
                        } catch (Exception var75) {
                           throw new SQLException("Exception while transforming data." + var75);
                        }

                        if (dataDef.getDTAdapter(databasex) == null) {
                           throw new IllegalArgumentException("DTAdapter not defined for type :: " + datatypex);
                        }

                        javaSQLTypex = dataDef.getDTAdapter(databasex).getJavaSQLType();
                     }

                     relAPI.setValue(ps, j + actIndexForKey + functionArgs + 1, javaSQLTypex, valuex);
                  }

                  TableDefinition tabDef = null;

                  try {
                     tabDef = MetaDataUtil.getTableDefinitionByName(thisRow.getOriginalTableName());
                  } catch (MetaDataException var74) {
                     throw new DataAccessException("Invalid tableName specified " + thisRow.getOriginalTableName(), var74);
                  }

                  List<String> dirtywritecheckcols = tabDef.getPKExcludingDirtyWriteCheckColumnNames();
                  if (dirtywritecheckcols != null) {
                     for (int j = 0; j < dirtywritecheckcols.size(); j++) {
                        String columnName = dirtywritecheckcols.get(j);
                        Object origValue = thisRow.getOriginalValue(columnName);
                        int columnIndex = thisRow.findColumn(columnName);
                        int javaSQLTypex = thisRow.getSQLType(columnIndex);
                        String databasex = relAPI.getDBAdapter().getDBType();
                        String datatypex = thisRow.getColumnType(columnIndex);
                        DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(datatypex);
                        if (dataDef != null && dataDef.getMeta() != null) {
                           try {
                              origValue = DTTransformationUtil.transform(thisRow.getTableName(), columnName, origValue, datatypex, databasex);
                           } catch (Exception var73) {
                              throw new SQLException("Exception while transforming data." + var73);
                           }

                           if (dataDef.getDTAdapter(databasex) == null) {
                              throw new IllegalArgumentException("DTAdapter not defined for type :: " + datatypex);
                           }

                           javaSQLTypex = dataDef.getDTAdapter(databasex).getJavaSQLType();
                        }

                        relAPI.setValue(ps, j + dcSize + functionArgs + keyIndices.length + 1, javaSQLTypex, origValue);
                     }
                  }

                  ps.addBatch();
                  Operation.addRow(2, thisRow);
               }

               if (ps != null) {
                  int[] updatedRowCount = getRelationalAPI().executeBatch(ps);
                  if (!readOnlyMode) {
                     for (int i = 0; i < updatedRowCount.length; i++) {
                        try {
                           if (updatedRowCount[i] == 0
                              && MetaDataUtil.getTableDefinitionByName(((Row)rows.get(i)).getOriginalTableName()).isDirtyWriteCheckColumnsDefined()) {
                              DataAccessException dae = new DataAccessException(
                                 "Batch update returns '0' as no. of row updated, it should not be happened for this dirty-write protected table: [ "
                                    + ((Row)rows.get(i)).getOriginalTableName()
                                    + " ]"
                              );
                              dae.setErrorCode(100001);
                              throw dae;
                           }
                        } catch (MetaDataException var79) {
                           throw new DataAccessException("Invalid tableName specified " + var79);
                        }
                     }
                  }
               }
            } catch (BatchUpdateException var80) {
               BatchUpdateException bae = var80;
               String tableName = (String)sortedTableList.get(k);
               if (!PersistenceInitializer.onSAS()) {
                  try {
                     if (TableArchiverUtil.isArchiveEnabled()) {
                        getRelationalAPI().getArchiveAdapter().restoreUnArchivedInvisibleTable(tableName, conn, bae);
                     }
                  } catch (Exception var72) {
                     OUT.warning("Exception while handling archive(restoreUnArchivedInvisibleTable) inside catch!");
                     var72.printStackTrace();
                  }
               }

               DataAccessException dae = createDataAccessException(var80.getMessage(), var80, tableName);
               dae.setUpdateCounts(var80.getUpdateCounts());
               dae.setErrRows(rows.iterator());
               OUT.log(
                  Level.WARNING,
                  "\nException occured while updating the following row(s) in the table ["
                     + tableName
                     + "]: \n\n"
                     + dae.getErrRowsAsString()
                     + "\n\nMessage : "
                     + dae.getMessage()
                     + "\n\nError code : "
                     + dae.getErrorCode()
                     + "\n\n"
               );
               throw dae;
            } catch (SQLException var81) {
               OUT.log(Level.WARNING, "SQLException while updating the Rows of table {0}", sortedTableList.get(k));
               throw createDataAccessException(var81.getMessage(), var81, (String)sortedTableList.get(k));
            } finally {
               safeClose(ps);
            }
         }
      } finally {
         PersistenceUtil.handlePostExec(sortedTableList, conn, writDataObject);
      }
   }

   private static void processDeleteRows(List sortedTableList, HashMap tableVsActionInfo, Connection conn, boolean checkSystem) throws DataAccessException {
      int size = sortedTableList.size();
      RelationalAPI relAPI = getRelationalAPI();

      for (int i = size - 1; i >= 0; i--) {
         ArrayList deleteActionInfo = (ArrayList)tableVsActionInfo.get(sortedTableList.get(i));
         int delListSize = deleteActionInfo.size();

         for (int k = 0; k < delListSize; k++) {
            ActionInfo info = (ActionInfo)deleteActionInfo.get(k);
            Row thisRow = info.getValue();
            Criteria criteria = QueryConstructor.formCriteria(thisRow);
            DeleteUtil.setBdfkStack(new Stack());

            try {
               DeleteUtil.delete(thisRow.getOriginalTableName(), criteria, checkSystem);
            } catch (DataAccessException var14) {
               OUT.log(Level.WARNING, "Exception occured while deleting the Row {0}", thisRow);
               throw var14;
            }
         }
      }
   }

   private static HashMap getOrigTables(WritableDataObject dob, List involvedTables) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getOrigTables", new Object[]{dob, involvedTables});
      int size = involvedTables.size();
      HashMap retMap = new HashMap(size);

      for (int i = 0; i < size; i++) {
         String aliasTableName = (String)involvedTables.get(i);
         String origTableName = dob.getOrigTableName(aliasTableName);
         OUT.log(Level.FINER, "Alias Table {0} Orig Table {1}", new Object[]{aliasTableName, origTableName});
         if (origTableName == null) {
            throw new DataAccessException("Unknown table encounted " + aliasTableName);
         }

         List aliasList = (List)retMap.get(origTableName);
         if (aliasList == null) {
            aliasList = new ArrayList();
            retMap.put(origTableName, aliasList);
         }

         OUT.log(Level.FINER, "Alias {0} added to the List {1}", new Object[]{aliasTableName, aliasList});
         aliasList.add(aliasTableName);
      }

      OUT.exiting(CLASS_NAME, "getOrigTables", retMap);
      return retMap;
   }

   private static List sortTables(WritableDataObject writDataObject, List involvedTables) throws DataAccessException {
      OUT.entering(CLASS_NAME, "sortTables", new Object[]{writDataObject, involvedTables});
      int size = involvedTables.size();
      List toSortList = new ArrayList(size);

      for (int i = 0; i < size; i++) {
         String alias = (String)involvedTables.get(i);
         String realTableName = writDataObject.getOrigTableName(alias);
         toSortList.add(realTableName);
      }

      OUT.log(Level.FINER, "toSortList {0}", toSortList);
      toSortList = PersistenceUtil.sortTables(toSortList);
      OUT.log(Level.FINER, "Sorted List {0}", toSortList);
      HashMap realTablesMap = getOrigTables(writDataObject, involvedTables);
      List retTableList = new ArrayList(size);
      int compSize = toSortList.size();

      for (int i = 0; i < compSize; i++) {
         String realTableName = (String)toSortList.get(i);
         List aliasList = (List)realTablesMap.get(realTableName);
         retTableList.addAll(aliasList);
      }

      OUT.exiting(CLASS_NAME, "sortTables", retTableList);
      return retTableList;
   }

   private static void checkForSystemTable(WritableDataObject dataObject) throws DataAccessException {
      Map map = dataObject.getOperationTables();

      for (WritableDataObject.OperationTables op : map.values()) {
         HashMap tableVsActionInfo = op.getActions();

         for (String tableName : tableVsActionInfo.keySet()) {
            checkForSystemTable(tableName, dataObject);
         }
      }
   }

   private static void checkForSystemTable(String tableName, WritableDataObject data) throws DataAccessException {
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
         if (tabDef == null) {
            String orgTableName = data.getOrigTableName(tableName);
            tabDef = MetaDataUtil.getTableDefinitionByName(orgTableName);
         }

         if (tabDef == null) {
            OUT.log(Level.WARNING, "Operation exists for an unknown table :: {0}", tableName);
         } else if (tabDef.isSystem()) {
            throw new DataAccessException("Data cannot be added/upated/deleted in system Table : " + tableName);
         }
      } catch (MetaDataException var4) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var4);
      }
   }

   private static void checkForSystemTable(String tableName) throws DataAccessException {
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var3) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var3);
      }

      if (tabDef == null) {
         OUT.log(Level.WARNING, "Operation exists for an unknown table :: {0}", tableName);
      } else if (tabDef.isSystem()) {
         throw new DataAccessException("Data cannot be added/upated/deleted in system Table : " + tableName);
      }
   }

   private static void checkForSystemTable(SelectQuery query) throws DataAccessException {
      for (Table table : query.getTableList()) {
         String tableName = table.getTableName();

         try {
            checkForSystemTable(tableName);
         } catch (Exception var6) {
            throw new DataAccessException("System table cannot be fetched : " + tableName);
         }
      }
   }

   public static DataObject update(DataObject dataObject) throws DataAccessException {
      return update(dataObject, true);
   }

   static DataObject update(DataObject dataObject, boolean checkSystem) throws DataAccessException {
      OUT.entering(CLASS_NAME, "update", dataObject);
      if (!dataObject.isValidated()) {
         dataObject.validate();
      }

      Connection conn = null;

      try {
         WritableDataObject writDataObject = (WritableDataObject)dataObject;
         if (checkSystem) {
            checkForSystemTable(writDataObject);
         }

         conn = getRelationalAPI().getConnection();
         if (PersistenceInitializer.onSAS()) {
            invokeCallbackHandlersFor(dataObject);
         }

         List involvedTables = writDataObject.getModifiedTablesFor("insert");
         if (involvedTables != null) {
            List insertSortedTables = PersistenceUtil.sortTables(writDataObject, involvedTables);
            processInsertRows(insertSortedTables, writDataObject.getActionsFor("insert"), conn, writDataObject);
         }

         involvedTables = writDataObject.getModifiedTablesFor("update");
         if (involvedTables != null) {
            List updateSortedTables = PersistenceUtil.sortTables(writDataObject, involvedTables);
            processUpdateRows(updateSortedTables, writDataObject.getActionsFor("update"), conn, writDataObject);
         }

         involvedTables = writDataObject.getModifiedTablesFor("delete");
         if (involvedTables != null) {
            List deleteSortedTables = PersistenceUtil.sortTables(writDataObject, involvedTables);
            processDeleteRows(deleteSortedTables, writDataObject.getActionsFor("delete"), conn, false);
         }
      } catch (SQLException var11) {
         OUT.log(Level.WARNING, "SQL Exception while getting connection", (Throwable)var11);
         throw createDataAccessException(var11);
      } catch (MetaDataException var12) {
         OUT.log(Level.WARNING, "Exception while getting table definition", (Throwable)var12);
         throw new DataAccessException("Exception while getting table definition", var12);
      } catch (QueryConstructionException var13) {
         OUT.log(Level.WARNING, "Exception while constructing query for update", (Throwable)var13);
         throw new DataAccessException("Exception while constructing query for update", var13);
      } finally {
         safeClose(conn);
      }

      clearAndStartRecording(dataObject);
      OUT.exiting(CLASS_NAME, "update", dataObject);
      return dataObject;
   }

   public static int update(UpdateQuery updateQuery) throws DataAccessException {
      return update(updateQuery, true);
   }

   private static int update(UpdateQuery updateQuery, boolean checkSystem) throws DataAccessException {
      OUT.entering(CLASS_NAME, "update", updateQuery);
      if (PersistenceInitializer.onSAS()) {
         if (AppResources.VALIDATE_UPDATEQUERY) {
            validateUpdateQuery(updateQuery);
         }
      } else {
         validateUpdateQuery(updateQuery);
      }

      Connection conn = null;
      PreparedStatement ps = null;
      String tableName = null;
      List<String> tables = new ArrayList<>(1);

      int var34;
      try {
         tableName = updateQuery.getTableName();
         if (checkSystem) {
            checkForSystemTable(tableName);
         }

         invokeCallbackHandlersFor(updateQuery, tableName);
         conn = getRelationalAPI().getConnection();
         if (!PersistenceInitializer.onSAS()) {
            tables.add(tableName);
            PersistenceUtil.handlePreExec(tables, conn, null);
         }

         ps = getRelationalAPI().createUpdateStatement(updateQuery, conn);
         int index = 1;
         Map values = updateQuery.getUpdateColumns();
         Iterator keyItr = values.keySet().iterator();
         Map<String, Object> dyValues = null;
         Map<String, Integer> dyColVsSQLTypes = null;
         int dyIndex = -1;
         String dcType = MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnType();

         while (keyItr.hasNext()) {
            Column column = (Column)keyItr.next();
            if (!(values.get(column) instanceof Column)) {
               Object value = values.get(column);
               String datatype = column.getDataType();
               int javaSQLType = column.getType();
               String database = getRelationalAPI().getDBAdapter().getDBType();
               if (DataTypeUtil.isUDT(datatype)) {
                  DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(datatype);

                  try {
                     value = DTTransformationUtil.transform(tableName, column.getColumnName(), value, datatype, database);
                  } catch (Exception var28) {
                     throw new SQLException("Exception while transforming data." + var28);
                  }

                  if (dataDef.getDTAdapter(database) == null) {
                     throw new IllegalArgumentException("DTAdapter not defined for type :: " + datatype);
                  }

                  javaSQLType = dataDef.getDTAdapter(database).getJavaSQLType();
               }

               if (MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(column.getColumnName()).isDynamic()) {
                  if (dyValues == null) {
                     dyValues = new LinkedHashMap<>();
                     dyColVsSQLTypes = new LinkedHashMap<>();
                     dyIndex = index;
                  }

                  dyValues.put(column.getColumnName(), value);
                  dyColVsSQLTypes.put(column.getColumnName(), javaSQLType);
               } else {
                  getRelationalAPI().setValue(ps, index, javaSQLType, value);
                  index++;
               }
            }
         }

         if (dyValues != null) {
            getRelationalAPI().setValue(ps, dyIndex, dyColVsSQLTypes, dyValues, dcType);
         }

         var34 = getRelationalAPI().executeUpdate(ps);
      } catch (MetaDataException var29) {
         throw new DataAccessException("Exception occured while forming update sql as preparedStatement for the table " + tableName, var29);
      } catch (QueryConstructionException var30) {
         throw new DataAccessException("exception occured while forming update sql for the table ", var30);
      } catch (SQLException var31) {
         SQLException sqle = var31;
         if (!PersistenceInitializer.onSAS()) {
            try {
               if (TableArchiverUtil.isArchiveEnabled()) {
                  getRelationalAPI().getArchiveAdapter().restoreUnArchivedInvisibleTable(tableName, conn, sqle);
               }
            } catch (Exception var27) {
               var27.printStackTrace();
            }
         }

         throw createDataAccessException("Exception occured while executing the update sql ", var31, tableName);
      } finally {
         if (!PersistenceInitializer.onSAS() && conn != null) {
            PersistenceUtil.handlePostExec(tables, conn, null);
         }

         safeClose(ps);
         safeClose(conn);
      }

      return var34;
   }

   private static void validateUpdateQuery(UpdateQuery updateQuery) {
      String tableName = updateQuery.getTableName();
      List<Table> tableList = updateQuery.getTableList();
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var15) {
         throw new IllegalArgumentException(var15);
      }

      if (td == null) {
         throw new IllegalArgumentException("No table exists with name " + tableName);
      } else {
         Map values = updateQuery.getUpdateColumns();
         if (values.isEmpty()) {
            throw new IllegalArgumentException("Table cannot be updated without update Columns.");
         } else {
            for (Column col : values.keySet()) {
               String columnName = col.getColumnName();
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               if (cd == null) {
                  throw new IllegalArgumentException("No column exists with name " + columnName + " in table " + tableName);
               }

               String updateColumnDatatype = cd.getDataType();
               Object updateValue = values.get(col);
               if (updateValue == null) {
                  if (cd.isNullable() || cd.getPhysicalColumn() == null) {
                     if (!cd.isNullable() || cd.isKey()) {
                        throw new IllegalArgumentException("Cannot update Non-nullable column " + tableName + "." + columnName + " with NULL value.");
                     }
                  } else {
                     OUT.log(Level.WARNING, "Cannot allow null update for a not nullable column(JSON column cannot have not-null constraint check). ");
                  }
               } else if (!(updateValue instanceof Column)) {
                  values.put(col, validateValue(cd, updateValue));
               } else if (!(updateValue instanceof CaseExpression)) {
                  if (updateValue instanceof Column) {
                     validateUpdateColumnDataType(tableList, (Column)updateValue, updateColumnDatatype);
                  }
               } else {
                  CaseExpression ce = (CaseExpression)updateValue;

                  for (CaseExpression.WhenExpr expr : ce.getWhenExpressions()) {
                     Object value = expr.getValue();
                     if (value instanceof Column) {
                        validateUpdateColumnDataType(tableList, (Column)value, updateColumnDatatype);
                     } else {
                        validateValue(cd, value);
                     }
                  }

                  Object elseVal = ce.getElseVal();
                  if (elseVal != null) {
                     if (elseVal instanceof Column) {
                        validateUpdateColumnDataType(tableList, (Column)elseVal, updateColumnDatatype);
                     } else {
                        ((CaseExpression)updateValue).elseVal(validateValue(cd, ce.getElseVal()));
                     }
                  }

                  values.put(col, updateValue);
               }
            }
         }
      }
   }

   private static void validateUpdateColumnDataType(List<Table> tabList, Column column, String columnDatatype) throws IllegalArgumentException {
      if (!(column instanceof com.adventnet.ds.query.Operation) && !(column instanceof Function) && !(column instanceof DerivedColumn)) {
         String tableAlias = column.getTableAlias();
         String columnAlias = column.getColumnAlias();
         String columnName = column.getColumnName();
         Table table = getTable(tableAlias, tabList);
         if (table == null) {
            throw new IllegalArgumentException("Unknow column [" + column.getTableAlias() + "." + column.getColumnName() + "] is specified for update value.");
         } else {
            String tableName = table.getTableName();
            if (table instanceof DerivedTable) {
               SelectQuery sq = (SelectQuery)((DerivedTable)table).getSubQuery();
               List selectCols = sq.getSelectColumns();
               int size = selectCols.size();

               for (int i = 0; i < size; i++) {
                  if (columnAlias.equals(((Column)selectCols.get(i)).getColumnAlias())) {
                     Column derivedTabColumn = (Column)selectCols.get(i);
                     if (derivedTabColumn instanceof com.adventnet.ds.query.Operation
                        || derivedTabColumn instanceof Function
                        || derivedTabColumn instanceof DerivedColumn) {
                        return;
                     }

                     columnName = derivedTabColumn.getColumnName();
                     Table derivedtable = getTable(derivedTabColumn.getTableAlias(), sq.getTableList());
                     tableName = derivedtable.getTableName();
                  }
               }
            }

            TableDefinition td = null;

            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (MetaDataException var14) {
               throw new IllegalArgumentException(var14);
            }

            if (td != null) {
               ColumnDefinition existingColumn = td.getColumnDefinitionByName(columnName);
               if (existingColumn == null) {
                  throw new IllegalArgumentException("Unknow column " + column.getColumnName() + " is specified for update value.");
               } else if (!existingColumn.getDataType().equals(columnDatatype)) {
                  throw new IllegalArgumentException("Different dataType column has been given for Update.");
               }
            } else {
               throw new IllegalArgumentException("Unknow table " + tableName + " column is specified for update value.");
            }
         }
      }
   }

   private static Table getTable(String tableAlias, List tableList) {
      int size = tableList.size();

      for (int i = 0; i < size; i++) {
         if (tableAlias != null && tableAlias.equals(((Table)tableList.get(i)).getTableAlias())) {
            return (Table)tableList.get(i);
         }
      }

      return null;
   }

   private static Object validateValue(ColumnDefinition cd, Object updateValue) {
      String dataType = cd.getDataType();
      if (updateValue instanceof String) {
         if (!dataType.equals("CHAR") && !dataType.equals("SCHAR") && !dataType.equals("NCHAR")) {
            try {
               updateValue = MetaDataUtil.convert((String)updateValue, dataType);
            } catch (MetaDataException var5) {
               throw new IllegalArgumentException(var5);
            }
         } else {
            String value = (String)updateValue;
            if (cd.getMaxLength() > 0 && cd.getMaxLength() < 256 && value.length() > cd.getMaxLength()) {
               throw new IllegalArgumentException("The size of the value " + value + " is greater than the maxLength(" + cd.getMaxLength() + ") of the Column.");
            }
         }
      } else {
         try {
            MetaDataUtil.validate(updateValue, dataType);
         } catch (MetaDataException var4) {
            throw new IllegalArgumentException(var4);
         }
      }

      AllowedValues av = cd.getAllowedValues();
      if (av != null) {
         av.validateInput(updateValue);
      }

      return updateValue;
   }

   private static void insert(InsertQueryImpl query, boolean checkSystem) throws DataAccessException {
      String tableName = query.getTableName();
      if (checkSystem) {
         checkForSystemTable(tableName);
      }

      SelectQuery sq = query.getSelectQuery();
      String[] columnNames = query.getColumns();
      InsertQueryImpl.Condition condition = query.getCondition();
      Statement insertStmt = null;
      Connection conn = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         insertStmt = RelationalAPI.getInstance().getInsertStatement(tableName, columnNames, sq, condition, conn, query.getTableDefinition());
         getRelationalAPI().executeBatch(insertStmt);
         String idxTableName = null;
         boolean indexed = false;
         TableDefinition indexTD = null;
         TableDefinition td = null;

         try {
            td = MetaDataUtil.getTableDefinitionByName(tableName);
         } catch (MetaDataException var37) {
            throw new DataAccessException(var37);
         }

         String dominantTableName = PersonalityConfigurationUtil.getDominantTable(tableName);
         if (dominantTableName != null) {
            try {
               indexTD = MetaDataUtil.getTableDefinitionByName(dominantTableName + "_PIDX");
               if (indexTD != null) {
                  idxTableName = dominantTableName + "_PIDX";
               }
            } catch (MetaDataException var36) {
               OUT.log(Level.WARNING, var36.getMessage(), (Throwable)var36);
            }
         }

         indexed = idxTableName != null;
         String[] keyColumnNames = null;
         boolean isDominantTable = false;
         boolean sharesSamePK = false;
         if (indexed) {
            List<String> indexCols = indexTD.getColumnNames();
            Join joinWithDominantTable = PersistenceUtil.getJoinWithDominantTable(tableName);
            isDominantTable = joinWithDominantTable == null;
            if (joinWithDominantTable != null) {
               OUT.log(Level.FINER, " Not a Dominant Table!! {0}", new Object[]{tableName});
               keyColumnNames = PersistenceUtil.getColumns(joinWithDominantTable, false);
               sharesSamePK = isPKEquals(tableName, keyColumnNames);
            } else {
               OUT.log(Level.FINER, " Is a Dominant Table!! {0}", new Object[]{tableName});
               List columnList = td.getPrimaryKey().getColumnList();
               int size = columnList.size();
               keyColumnNames = columnList.toArray(new String[size]);
               sharesSamePK = true;
            }

            OUT.log(Level.FINER, " index:::: keys: {0} SharesSamePK: {1}", new Object[]{Arrays.asList(keyColumnNames), sharesSamePK});
            List<Column> selectColumns = sq.getSelectColumns();
            String[] selectQueryKeyColumns = new String[keyColumnNames.length];
            int j = 0;

            for (String KeyName : keyColumnNames) {
               for (int i = 0; i < columnNames.length; i++) {
                  if (KeyName.equals(columnNames[i])) {
                     selectQueryKeyColumns[j++] = selectColumns.get(i).getColumnName();
                  }
               }
            }

            List<Row> rows = query.getRows();
            List indexTableRows = new ArrayList();
            List<String> indexTableCharactersetCols = getCharacterSetColumnsOfTable(idxTableName);
            List<Object[]> indexRows = new ArrayList<>();

            for (Row row : rows) {
               Row indexRow = constructIndexRow(idxTableName, tableName, columnNames, row.getValues().toArray(), selectQueryKeyColumns);
               if (!isDominantTable && !sharesSamePK) {
                  if (indexTableRows.contains(indexRow.getPKValues()) || isPresent(indexRow)) {
                     continue;
                  }

                  indexTableRows.add(indexRow.getPKValues());
               }

               indexRows.add(indexRow.getValues().toArray());
            }

            try {
               executeInsert(indexTD, selectQueryKeyColumns, indexRows, null, conn, query.hasDifferentPatternRowValues());
            } catch (SQLException var35) {
               OUT.log(Level.FINE, "Exception occured while inserting rows for the table {0}", idxTableName);
               OUT.log(Level.FINE, "", (Throwable)var35);
               throw createDataAccessException("Exception occured while inserting rows ", var35, idxTableName);
            }
         }
      } catch (QueryConstructionException var38) {
         throw new DataAccessException(var38.getMessage(), var38);
      } catch (SQLException var39) {
         OUT.log(Level.FINE, "Exception occured while inserting rows for the table {0}", tableName);
         OUT.log(Level.FINE, "", (Throwable)var39);
         throw createDataAccessException("Exception occured while inserting rows ", var39, tableName);
      } finally {
         safeClose(insertStmt);
         safeClose(conn);
      }
   }

   public static void add(InsertQueryImpl insertQuery) throws DataAccessException {
      add(insertQuery, true);
   }

   public static void add(InsertQueryImpl insertQuery, boolean checkSystem) throws DataAccessException {
      if (insertQuery.getSelectQuery() != null) {
         insert(insertQuery, checkSystem);
      } else {
         insertRows(insertQuery, checkSystem);
      }
   }

   private static void insertRows(InsertQueryImpl insertQuery, boolean checkSystem) throws DataAccessException {
      String tableName = insertQuery.getTableName();
      if (checkSystem) {
         checkForSystemTable(tableName);
      }

      Object[] rowValues = insertQuery.getRowValues();
      Connection conn = null;
      List<String> tableNames = new ArrayList<>();

      try {
         conn = RelationalAPI.getInstance().getConnection();
         tableNames.add(tableName);
         PersistenceUtil.handlePreExec(tableNames, conn, null);
         if (PersistenceInitializer.onSAS()) {
            invokeCallbackHandlersFor(insertQuery);
         }

         insertRows(
            tableName,
            rowValues,
            insertQuery.getColumns(),
            conn,
            insertQuery.getCondition(),
            insertQuery.hasDifferentPatternRowValues(),
            insertQuery.getNumberOfRowsAdded()
         );
      } catch (DataAccessException var26) {
         int[] err = var26.getUpdateCounts();
         if (err != null) {
            var26.setErrRows(insertQuery.getRows().iterator());
         }

         OUT.log(
            Level.WARNING,
            "\nException occured while inserting the following row(s) in the table ["
               + tableName
               + "]: \n\n"
               + var26.getErrRowsAsString()
               + "\n\nMessage : "
               + var26.getMessage()
               + "\n\nError code : "
               + var26.getErrorCode()
               + "\n\n"
         );
         throw var26;
      } catch (SQLException var27) {
         throw createDataAccessException(var27);
      } finally {
         try {
            if (conn != null) {
               PersistenceUtil.handlePostExec(tableNames, conn, null);
            }
         } finally {
            safeClose(conn);
         }
      }
   }

   private static int[] executeInsert(
      TableDefinition td,
      String[] columns,
      List<Object[]> rowValues,
      InsertQueryImpl.Condition onDuplicateCondition,
      Connection conn,
      boolean hasDifferentPatternRowValues
   ) throws DataAccessException, SQLException {
      int[] retVal = null;
      String tableName = td.getTableName();
      int numberOfRows = rowValues.size();
      String[] columnNames = null;
      if (columns == null) {
         List cols = td.getColumnNames();
         columnNames = cols.toArray(new String[cols.size()]);
      } else {
         columnNames = columns;
      }

      PreparedStatement psWithSpecifiedRows = null;

      try {
         psWithSpecifiedRows = getRelationalAPI()
            .getInsertPreparedStatement(td, columnNames, rowValues, numberOfRows, onDuplicateCondition, conn, hasDifferentPatternRowValues);
      } catch (QueryConstructionException var21) {
         throw new DataAccessException(var21.getMessage(), var21);
      }

      setValues(psWithSpecifiedRows, td, columns, rowValues);
      psWithSpecifiedRows.addBatch();

      try {
         long startExecution = System.currentTimeMillis();
         retVal = getRelationalAPI().executeBatch(psWithSpecifiedRows);
         long var13 = System.currentTimeMillis();
      } catch (BatchUpdateException var19) {
         DataAccessException dae = createDataAccessException(var19.getMessage(), var19, tableName);
         dae.setUpdateCounts(var19.getUpdateCounts());
         throw dae;
      } finally {
         safeClose(psWithSpecifiedRows);
      }

      return retVal;
   }

   private static void insertRows(
      String tableName,
      Object[] rowValues,
      String[] columns,
      Connection conn,
      InsertQueryImpl.Condition condition,
      boolean hasDifferentPatternRowValues,
      int numberOfRows
   ) throws DataAccessException {
      String idxTableName = null;
      boolean indexed = false;
      String[] indexColumnNames = null;
      int indexColCount = 0;
      TableDefinition indexTD = null;
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var26) {
         throw new DataAccessException(var26);
      }

      String dominantTableName = PersonalityConfigurationUtil.getDominantTable(tableName);
      if (dominantTableName != null) {
         try {
            indexTD = MetaDataUtil.getTableDefinitionByName(dominantTableName + "_PIDX");
            if (indexTD != null) {
               idxTableName = dominantTableName + "_PIDX";
               indexColCount = indexTD.getColumnList().size();
               indexColumnNames = indexTD.getColumnNames().toArray(new String[indexColCount]);
            }
         } catch (MetaDataException var25) {
            OUT.log(Level.WARNING, var25.getMessage(), (Throwable)var25);
         }
      }

      indexed = idxTableName != null;
      String[] keyColumnNames = null;
      boolean isDominantTable = false;
      boolean sharesSamePK = false;
      if (indexed) {
         Join joinWithDominantTable = PersistenceUtil.getJoinWithDominantTable(tableName);
         isDominantTable = joinWithDominantTable == null;
         if (joinWithDominantTable != null) {
            OUT.log(Level.FINER, " Not a Dominant Table!! {0}", new Object[]{tableName});
            keyColumnNames = PersistenceUtil.getColumns(joinWithDominantTable, false);
            sharesSamePK = isPKEquals(tableName, keyColumnNames);
         } else {
            OUT.log(Level.FINER, " Is a Dominant Table!! {0}", new Object[]{tableName});
            List columnList = td.getPrimaryKey().getColumnList();
            int size = columnList.size();
            keyColumnNames = columnList.toArray(new String[size]);
            sharesSamePK = true;
         }

         OUT.log(Level.FINER, " index:::: keys: {0} SharesSamePK: {1}", new Object[]{Arrays.asList(keyColumnNames), sharesSamePK});
      }

      try {
         List indexTableRows = new ArrayList();
         List<Object[]> currentBatchRows = new ArrayList<>();
         List<Object[]> indexRows = new ArrayList<>();
         int numberOfColumns = columns.length;

         for (int i = 0; i < numberOfRows; i++) {
            Object[] thisRowValues = new Object[columns.length];
            int rowIndex = i * numberOfColumns;

            for (int j = 0; j < numberOfColumns; j++) {
               thisRowValues[j] = rowValues[rowIndex++];
            }

            fillGenValues(tableName, columns, thisRowValues, null);
            if (indexed) {
               Row indexRow = constructIndexRow(idxTableName, tableName, columns, thisRowValues, keyColumnNames);
               if (!isDominantTable && !sharesSamePK && !indexTableRows.contains(indexRow.getPKValues()) && !isPresent(indexRow)) {
                  indexTableRows.add(indexRow.getPKValues());
                  indexRows.add(indexRow.getValues().toArray());
               }
            }

            currentBatchRows.add(thisRowValues);
         }

         executeInsert(td, columns, currentBatchRows, condition, conn, hasDifferentPatternRowValues);
         if (indexed) {
            executeInsert(indexTD, indexColumnNames, indexRows, null, conn, hasDifferentPatternRowValues);
         }
      } catch (SQLException var27) {
         OUT.log(Level.FINE, "Exception occured while inserting rows for the table {0}", tableName);
         OUT.log(Level.FINE, "", (Throwable)var27);
         throw createDataAccessException("Exception occured while inserting rows ", var27, tableName);
      }
   }

   public static void update(List updateQueries) throws DataAccessException {
      update(updateQueries, true);
   }

   private static void update(List updateQueries, boolean checkSystem) throws DataAccessException {
      OUT.entering(CLASS_NAME, "update", updateQueries);
      if (checkSystem) {
         for (int i = 0; i < updateQueries.size(); i++) {
            UpdateQuery updateQuery = (UpdateQuery)updateQueries.get(i);
            String tableName = updateQuery.getTableName();
            checkForSystemTable(tableName);
         }
      }

      Connection conn = null;
      Statement stmt = null;

      try {
         conn = dataSource.getConnection();
         stmt = conn.createStatement();

         for (int i = 0; i < updateQueries.size(); i++) {
            UpdateQuery updateQuery = (UpdateQuery)updateQueries.get(i);
            if (!PersistenceInitializer.onSAS()) {
               validateUpdateQuery(updateQuery);
            }

            String tableName = updateQuery.getTableName();
            Criteria criteria = updateQuery.getCriteria();
            Map values = updateQuery.getUpdateColumns();
            String updatesql = getRelationalAPI().getUpdateSQL(tableName, values, criteria);
            OUT.log(Level.FINEST, "update query ", updatesql);
            if (updatesql != null) {
               stmt.addBatch(updatesql);
            }
         }

         getRelationalAPI().executeBatch(stmt);
      } catch (QueryConstructionException var14) {
         throw new DataAccessException("exception occured while forming update sql for the table ", var14);
      } catch (SQLException var15) {
         throw createDataAccessException("Exception occured while executing the update sql ", var15);
      } finally {
         safeClose(stmt);
         safeClose(conn);
      }
   }

   public static void delete(Row row) throws DataAccessException {
      delete(row, true);
   }

   private static void delete(Row row, boolean checkSystem) throws DataAccessException {
      Operation.clear();
      Criteria criteria = QueryConstructor.formCriteria(row);
      DeleteUtil.setBdfkStack(new Stack());
      DeleteUtil.delete(row.getOriginalTableName(), criteria, checkSystem);
      Operation.clear();
   }

   public static void delete(Criteria condition) throws DataAccessException {
      delete(condition, true);
   }

   private static void delete(Criteria condition, boolean checkSystem) throws DataAccessException {
      String tableName = getTableName(condition);
      DeleteUtil.setBdfkStack(new Stack());
      DeleteUtil.delete(tableName, condition, checkSystem);
   }

   private static String getTableName(Criteria criteria) {
      while (criteria.getLeftCriteria() != null) {
         criteria = criteria.getLeftCriteria();
      }

      if (criteria.getColumn() instanceof Function) {
         Function func = (Function)criteria.getColumn();
         Object[] obj = func.getFunctionArguments();

         for (Object object : obj) {
            if (object instanceof Column) {
               return ((Column)object).getTableAlias();
            }
         }
      }

      if (criteria.getColumn() instanceof com.adventnet.ds.query.Operation) {
         com.adventnet.ds.query.Operation oper = (com.adventnet.ds.query.Operation)criteria.getColumn();
         if (oper.getLHSArgument() instanceof Column) {
            return ((Column)oper.getLHSArgument()).getTableAlias();
         }

         if (oper.getRHSArgument() instanceof Column) {
            return ((Column)oper.getRHSArgument()).getTableAlias();
         }
      }

      return criteria.getColumn().getTableAlias();
   }

   public static void delete(String tableName, Row condition) throws DataAccessException {
      delete(tableName, condition, true);
   }

   private static void delete(String tableName, Row condition, boolean checkSystem) throws DataAccessException {
      try {
         if (tableName == null || MetaDataUtil.getTableDefinitionByName(tableName) == null) {
            throw new DataAccessException("Invalid tableName specified " + tableName);
         }
      } catch (MetaDataException var4) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var4);
      }

      if (condition != null) {
         if (!tableName.equals(condition.getTableName())) {
            throw new DataAccessException("The From tableName and condition tableName does not match");
         }

         Criteria ct = QueryConstructor.formCriteria(condition);
         delete(tableName, ct, checkSystem);
      }
   }

   public static void delete(String tableName, Criteria criteria) throws DataAccessException {
      delete(tableName, criteria, true);
   }

   private static void delete(String tableName, Criteria criteria, boolean checkSystem) throws DataAccessException {
      if (Operation.getContextInfo(criteria) == null) {
         DeleteUtil.setBdfkStack(new Stack());
         if (PersistenceInitializer.onSAS()) {
            invokeCallbackHandlersFor(criteria, tableName);
         }

         DeleteUtil.delete(tableName, criteria, checkSystem);
      } else {
         List criteriaList = Operation.getDeleteCriteriaList();

         for (int i = 0; i < criteriaList.size(); i++) {
            Criteria delCriteria = (Criteria)criteriaList.get(i);
            String delCriTableName = getTableName(delCriteria);
            if (PersistenceInitializer.onSAS()) {
               invokeCallbackHandlersFor(delCriteria, delCriTableName);
            }

            DeleteUtil.executeDelete(delCriTableName, delCriteria);
         }

         Operation.clearCriteriaList();
      }
   }

   public static int delete(DeleteQuery delQry) throws DataAccessException {
      int noOfRowsDeleted = 0;
      if (Operation.getContextInfo(delQry) == null) {
         DeleteUtil.setBdfkStack(new Stack());
         if (PersistenceInitializer.onSAS()) {
            invokeCallbackHandlersFor(delQry, delQry.getTableName());
         }

         noOfRowsDeleted = DeleteUtil.delete(delQry, true);
      } else {
         if (PersistenceInitializer.onSAS()) {
            invokeCallbackHandlersFor(delQry, delQry.getTableName());
         }

         noOfRowsDeleted = DeleteUtil.executeDelete(delQry);
         List criteriaList = Operation.getDeleteCriteriaList();

         for (int i = 0; i < criteriaList.size(); i++) {
            Criteria delCriteria = (Criteria)criteriaList.get(i);
            String delCriTableName = getTableName(delCriteria);
            if (PersistenceInitializer.onSAS()) {
               invokeCallbackHandlersFor(delCriteria, delCriTableName);
            }

            DeleteUtil.executeDelete(delCriTableName, delCriteria);
         }

         Operation.clearCriteriaList();
      }

      return noOfRowsDeleted;
   }

   public static DataObject get(String tableName, Row instance) throws DataAccessException {
      return get(tableName, instance, true);
   }

   static DataObject get(String tableName, Row instance, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instance);
      return get(sq, checkSystem);
   }

   public static DataObject get(String tableName, List instances) throws DataAccessException {
      return get(tableName, instances, true);
   }

   static DataObject get(String tableName, List instances, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instances);
      return get(sq, checkSystem);
   }

   public static DataObject get(String tableName, Criteria condition) throws DataAccessException {
      return get(tableName, condition, true);
   }

   static DataObject get(String tableName, Criteria condition, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, condition);
      return get(sq, checkSystem);
   }

   public static DataObject get(List tableNames, Row instance) throws DataAccessException {
      return get(tableNames, instance, true);
   }

   static DataObject get(List tableNames, Row instance, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instance);
      return get(sq, checkSystem);
   }

   public static DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      return get(tableNames, optionalTableNames, condition, true);
   }

   static DataObject get(List tableNames, List optionalTableNames, Criteria condition, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, optionalTableNames, condition);
      return get(sq, checkSystem);
   }

   public static DataObject get(List tableNames, List instances) throws DataAccessException {
      return get(tableNames, instances, true);
   }

   static DataObject get(List tableNames, List instances, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instances);
      return get(sq, checkSystem);
   }

   public static DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      return get(tableNames, condition, true);
   }

   static DataObject get(List tableNames, Criteria condition, boolean checkSystem) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, condition);
      return get(sq, checkSystem);
   }

   public static DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      checkForSystemTable(query);
      return GetUtil.get(query, values);
   }

   public static DataObject get(SelectQuery query) throws DataAccessException {
      return get(query, true);
   }

   static DataObject get(SelectQuery query, boolean checkSystem) throws DataAccessException {
      if (checkSystem) {
         checkForSystemTable(query);
      }

      return GetUtil.get(query);
   }

   public static DataObject getPrimaryKeys(String tableName, Criteria condition) throws DataAccessException {
      throw new DataAccessException("Not yet supported");
   }

   public static DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instance);
      return get(query);
   }

   public static DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instances);
      return get(query);
   }

   public static DataObject getForPersonality(String personalityName, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, condition);
      return get(query);
   }

   public static DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instance);
      return get(query);
   }

   public static DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instances);
      return get(query);
   }

   public static DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, condition);
      return get(query);
   }

   public static DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getForPersonalities", new Object[]{personalities, deepRetrievedPersonalities, instance});
      Criteria condition = QueryConstructor.formCriteria(instance);
      return getForPersonalities(personalities, deepRetrievedPersonalities, condition);
   }

   public static DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getForPersonalities", new Object[]{personalities, deepRetrievedPersonalities, instances});
      Criteria condition = QueryConstructor.formCriteria(instances);
      return getForPersonalities(personalities, deepRetrievedPersonalities, condition);
   }

   public static DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getForPersonalities", new Object[]{personalities, deepRetrievedPersonalities, condition});
      if (personalities == null || personalities.contains(null)) {
         throw new DataAccessException("Personality cannot be null or contain null");
      } else if (deepRetrievedPersonalities != null && deepRetrievedPersonalities.contains(null)) {
         throw new DataAccessException("Deep Retrieved Personalities cannot contain null");
      } else if (deepRetrievedPersonalities != null && !personalities.containsAll(deepRetrievedPersonalities)) {
         OUT.log(
            Level.WARNING,
            "Not all the personalities requested for deep retrieval {0} are listed in the personalities {1}",
            new Object[]{deepRetrievedPersonalities, personalities}
         );
         throw new DataAccessException("Not all the personalities requested for deep retrieval are listed in the personalities");
      } else {
         DataObject dObj;
         if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
            OUT.log(Level.FINEST, "All personalities in given list {0} are NOT indexed - optimizing", deepRetrievedPersonalities);
            SelectQuery sq = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
            dObj = get(sq);
            OUT.log(Level.FINEST, "DataObject returned from deep fetch : {0} ", dObj);
         } else {
            OUT.log(Level.FINEST, "list {0} contains indexed personality", deepRetrievedPersonalities);
            dObj = getForPersonalities(personalities, condition);
            fillDeepRetrievedData(dObj, deepRetrievedPersonalities);
         }

         OUT.exiting(CLASS_NAME, "getForPersonalities", dObj);
         return dObj;
      }
   }

   private static void fillDeepRetrievedData(DataObject dob, List deepRetrievedPersonalities) throws DataAccessException {
      OUT.log(Level.FINEST, "fillDeepRetrievedData :: {0}", deepRetrievedPersonalities);
      WritableDataObject dObj = (WritableDataObject)dob;
      List deepRetDominantTables = new ArrayList();
      int deepRetPerSize = deepRetrievedPersonalities.size();

      for (int i = 0; i < deepRetPerSize; i++) {
         String personality = (String)deepRetrievedPersonalities.get(i);
         String dominantTable = PersonalityConfigurationUtil.getDominantTableForPersonality(personality);
         if (!deepRetDominantTables.contains(dominantTable)) {
            deepRetDominantTables.add(dominantTable);
         }
      }

      int deepRetDomTableSize = deepRetDominantTables.size();

      for (int ix = 0; ix < deepRetDomTableSize; ix++) {
         String dominantTable = (String)deepRetDominantTables.get(ix);
         OUT.log(Level.FINEST, "Deep retrieving for the dominant table {0}", dominantTable);
         Iterator itr = dObj.getRows(dominantTable);

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            OUT.log(Level.FINE, "Deep retrieving for the row {0}", row);
            DataObject deepRetDObj = get(QueryConstructor.getCompleteQuery(row));
            OUT.log(Level.FINE, "Merging the deep retrieved DataObject.");
            dObj.merge(deepRetDObj);
         }
      }

      OUT.exiting(CLASS_NAME, "get", dObj);
   }

   public static DataObject getCompleteData(Row row) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getCompleteData", new Object[]{row});
      String tableName = row.getTableName();
      String idxTableName = PersistenceUtil.getIndexTableName(tableName);
      boolean isIndexed = PersonalityConfigurationUtil.isIndexed(tableName);
      if (idxTableName == null && isIndexed) {
         String msg = "Table " + tableName + " is not indexed";
         OUT.log(Level.FINEST, msg);
         throw new DataAccessException(msg);
      } else {
         List containingTables = PersistenceUtil.getContainingTables(row);
         if (containingTables.isEmpty()) {
            return constructDataObject();
         } else {
            List sortedContainingTables = PersistenceUtil.sortTables(containingTables);
            OUT.log(Level.FINEST, "Sorted tables are {0}", sortedContainingTables);
            boolean[] isLeftJoins = new boolean[sortedContainingTables.size()];
            Arrays.fill(isLeftJoins, true);
            Criteria criteria = QueryConstructor.formCriteria(row);
            SelectQuery query = QueryConstructor.get(sortedContainingTables, isLeftJoins, criteria);
            DataObject deepRetDObj = get(query);
            OUT.exiting(CLASS_NAME, "get", deepRetDObj);
            return deepRetDObj;
         }
      }
   }

   public static boolean isInstanceOf(Row instance, String personalityName) throws DataAccessException {
      OUT.entering(CLASS_NAME, "isInstanceOf", instance);
      List personalitiesFromDB = getPersonalities(instance);
      boolean isInstanceOf = personalitiesFromDB.contains(personalityName);
      OUT.exiting(CLASS_NAME, "isInstanceOf", isInstanceOf);
      return isInstanceOf;
   }

   public static boolean isInstanceOf(Row instance, List personalities) throws DataAccessException {
      OUT.entering(CLASS_NAME, "isInstanceOf", instance);
      List personalitiesFromDB = getPersonalities(instance);
      boolean isInstanceOf = personalitiesFromDB.containsAll(personalities);
      OUT.exiting(CLASS_NAME, "isInstanceOf", isInstanceOf);
      return isInstanceOf;
   }

   public static List getPersonalities(Row instance) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getPersonalities", instance);
      List tableList = PersistenceUtil.getContainingTables(instance);
      List personalities = PersonalityConfigurationUtil.getPersonalities(tableList);
      OUT.exiting(CLASS_NAME, "getPersonalities", personalities);
      return personalities;
   }

   public static List getDominantPersonalities(Row instance) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getDominantPersonalities", instance);
      List tableList = PersistenceUtil.getContainingTables(instance);
      List personalities = PersonalityConfigurationUtil.getDominantPersonalities(tableList);
      OUT.exiting(CLASS_NAME, "getDominantPersonalities", personalities);
      return personalities;
   }

   private static boolean isPresent(Row instance) throws DataAccessException {
      boolean found = false;
      String tableName = instance.getTableName();
      Connection conn = null;
      DataSet ds = null;
      SelectQuery sq = null;

      try {
         Table table = Table.getTable(tableName);
         sq = new SelectQueryImpl(table);
         List pkColumns = instance.getPKColumns();
         sq.addSelectColumn(Column.getColumn(tableName, (String)pkColumns.get(0)));
         Criteria criteria = QueryConstructor.formCriteria(instance);
         sq.setCriteria(criteria);
         conn = getRelationalAPI().getConnection();
         ds = getRelationalAPI().executeQuery(sq, conn);
         if (ds.next()) {
            found = true;
         } else {
            found = false;
         }
      } catch (QueryConstructionException var13) {
         OUT.log(Level.FINER, "Exception occured when constructing SQL corresponding to the SelectQuery {0}", sq);
         OUT.log(Level.FINER, "QueryConstructionException thrown", (Throwable)var13);
         String mess = "SQLException occured while constructing SQL to check if a row is present in the table " + tableName;
         throw new DataAccessException(mess, var13);
      } catch (SQLException var14) {
         OUT.log(Level.FINER, "SQLException occured while executing query to check if the row {0} is present in the database", instance);
         OUT.log(Level.FINER, "SQLException thrown", (Throwable)var14);
         String messx = "SQLException occured while executing query to check if a row is present in the table " + tableName;
         throw createDataAccessException(messx, var14, tableName);
      } finally {
         safeClose(ds);
         safeClose(conn);
      }

      OUT.exiting(CLASS_NAME, "isPresent", found);
      return found;
   }

   private static void clearAndStartRecording(DataObject dataObj) {
      WritableDataObject dataObject = (WritableDataObject)dataObj;
      dataObject.clearOperations();
      dataObject.clearIndices();
   }

   private static String constructInsertQuery(String tableName, Map<String, Object> newValues) throws DataAccessException {
      OUT.entering(CLASS_NAME, "constructInsertQuery", tableName);

      String insertSQL;
      try {
         LinkedHashMap insertColumnsMap = new LinkedHashMap();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td == null) {
            OUT.log(Level.FINER, "Unknown table {0} specified for constructing SQL", tableName);
            throw new DataAccessException("Unknown table " + tableName);
         }

         List columnNames = td.getColumnNames();
         int colCount = columnNames.size();

         for (int i = 0; i < colCount; i++) {
            String columnName = (String)columnNames.get(i);
            Column column = Column.getColumn(tableName, columnName);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            column.setDefinition(cd);
            column.setDataType(cd.getDataType());
            Object newValue = null;
            if (newValues != null) {
               newValue = newValues.get(columnName);
            }

            if (newValue != null) {
               insertColumnsMap.put(column, newValue);
            } else {
               insertColumnsMap.put(column, QueryConstants.PREPARED_STMT_CONST);
            }
         }

         insertSQL = getRelationalAPI().getInsertSQL(tableName, insertColumnsMap);
      } catch (QueryConstructionException var12) {
         throw new DataAccessException(var12.getMessage(), var12);
      } catch (MetaDataException var13) {
         throw new DataAccessException("Exception occured while getting the table definition for the table " + tableName, var13);
      }

      OUT.exiting(CLASS_NAME, "constructInsertQuery", insertSQL);
      return insertSQL;
   }

   private static String constructInsertQuery(Row thisRow) throws DataAccessException {
      OUT.entering(CLASS_NAME, "constructInsertQuery", thisRow);
      String insertSQL = null;

      try {
         String tableName = thisRow.getTableName();
         List columns = thisRow.getColumns();
         int size = columns.size();
         HashMap values = new LinkedHashMap();

         for (int i = 0; i < size; i++) {
            values.put(Column.getColumn(tableName, (String)columns.get(i)), thisRow.get(i + 1));
         }

         insertSQL = getRelationalAPI().getInsertSQL(tableName, values);
      } catch (QueryConstructionException var7) {
         throw new DataAccessException("Exception occured while forming InsertSQL for the table " + thisRow.getTableName(), var7);
      }

      OUT.exiting(CLASS_NAME, "constructInsertQuery", insertSQL);
      return insertSQL;
   }

   private static String constructUpdateQuery(Row thisRow) throws DataAccessException {
      OUT.entering(CLASS_NAME, "constructUpdateQuery", thisRow);
      String updateSQL = null;

      try {
         String tableName = thisRow.getOriginalTableName();
         List columns = thisRow.getColumns();
         int[] dirtyColumns = thisRow.getChangedColumnIndex();
         if (dirtyColumns == null) {
            OUT.exiting(CLASS_NAME, "constructUpdateQuery", null);
            return null;
         }

         int size = dirtyColumns.length;
         HashMap values = new LinkedHashMap();

         for (int i = 0; i < size; i++) {
            int index = dirtyColumns[i];
            String columnName = (String)columns.get(index - 1);
            Column col = Column.getColumn(tableName, columnName);
            Object value = thisRow.get(index);
            if (value instanceof Function) {
               Map<String, Object> valueType = new HashMap<>();
               valueType.put("ValueType", "PreparedStatement");
               valueType.put("ActualValue", value);
               values.put(col, valueType);
            } else {
               values.put(col, QueryConstants.PREPARED_STMT_CONST);
            }
         }

         Criteria criteria = getCriteria(thisRow, true);
         OUT.log(Level.FINER, "For  UpdateSQL tablename {0} values {1}, criteria {2}", new Object[]{tableName, values, criteria});
         updateSQL = getRelationalAPI().getUpdateSQL(tableName, values, criteria);
      } catch (QueryConstructionException var13) {
         throw new DataAccessException("Exception occured while forming Update SQL for the table " + thisRow.getTableName(), var13);
      }

      OUT.exiting(CLASS_NAME, "constructUpdateQuery", updateSQL);
      return updateSQL;
   }

   private static Criteria getCriteria(Row thisRow, boolean forPreparedStmt) throws DataAccessException {
      Criteria criteria = null;
      String tableName = thisRow.getOriginalTableName();
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var10) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var10);
      }

      List<String> dirtywritecheckcols = tabDef.getPKExcludingDirtyWriteCheckColumnNames();
      int[] keyIndices = thisRow.getKeyIndices();

      for (int i = 0; i < keyIndices.length; i++) {
         Column column = new Column(thisRow.getOriginalTableName(), keyIndices[i]);
         Object value = forPreparedStmt ? QueryConstants.PREPARED_STMT_CONST : thisRow.get(keyIndices[i]);
         if (criteria == null) {
            criteria = new Criteria(column, value, 0);
         } else {
            criteria = criteria.and(column, value, 0);
         }
      }

      if (dirtywritecheckcols != null) {
         for (int ix = 0; ix < dirtywritecheckcols.size(); ix++) {
            criteria = criteria.and(
               Column.getColumn(tableName, dirtywritecheckcols.get(ix)),
               forPreparedStmt ? QueryConstants.PREPARED_STMT_CONST : thisRow.getOriginalValue(dirtywritecheckcols.get(ix)),
               0
            );
         }
      }

      return criteria;
   }

   static String[] getGeneratorNames(String tableName) throws DataAccessException {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         List columnDefns = td.getColumnList();
         int size = columnDefns.size();
         String[] generatorNames = new String[size];

         for (int i = 0; i < size; i++) {
            ColumnDefinition cd = (ColumnDefinition)columnDefns.get(i);
            UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
            if (uvg != null) {
               generatorNames[i] = uvg.getGeneratorName();
            } else {
               generatorNames[i] = null;
            }
         }

         return generatorNames;
      } catch (MetaDataException var8) {
         throw new DataAccessException("Exception occured while identifying the data types for the table " + tableName, var8);
      }
   }

   public static boolean generateValues(Row row) throws DataAccessException {
      int size = row.getColumns().size();
      boolean hasUVH = false;

      for (int i = 0; i < size; i++) {
         Object holderObj = row.get(i + 1);
         if (holderObj instanceof UniqueValueHolder) {
            UniqueValueHolder holder = (UniqueValueHolder)holderObj;
            Object value = generateValue(holder.getTableName(), holder);
            OUT.log(Level.FINEST, "The unique value generated for the column index {0} for the row {1} is {2}", new Object[]{new Integer(i + 1), row, value});
            row.setBlindly(i + 1, value);
            hasUVH = true;
         }
      }

      return hasUVH;
   }

   static Object generateValue(String tableName, UniqueValueHolder holder) throws DataAccessException {
      String templateInstanceId;
      try {
         Operation.suspend();
         String generatorName = holder.getGeneratorName();
         OUT.log(Level.FINE, "Generating value for the generator {0} for table {1} for UVH {2}", new Object[]{generatorName, tableName, holder});
         SequenceGenerator gen = SequenceGeneratorRepository.get(generatorName);
         if (gen == null) {
            try {
               TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
               templateInstanceId = null;
               if (tabDef.isTemplate() && !tabDef.getTableName().equals(tableName)) {
                  templateInstanceId = tableName.substring(tabDef.getTableName().length() + 1, tableName.length());
               }

               SequenceGeneratorRepository.initGeneratorValues(tabDef, templateInstanceId);
               gen = SequenceGeneratorRepository.get(generatorName);
            } catch (Exception var9) {
               throw new DataAccessException("Problem in initializing the SequenceGenerator for the tableName : " + tableName, var9);
            }
         }

         Object value = null;
         if (!holder.isGenerated()) {
            value = gen.nextValue();
            holder.setValue(value);
            holder.setGenerated(true);
         } else {
            value = holder.getValue();
            gen.setValue(value);
         }

         OUT.log(Level.FINEST, "The generated value for UVH {0} is {1}", new Object[]{holder, value});
         templateInstanceId = (String)value;
      } finally {
         Operation.resume();
      }

      return templateInstanceId;
   }

   private static void setValueForUVHColumn(String tableName, String columnName, UniqueValueGeneration uvg, Object value) throws DataAccessException {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         String templateInstanceId = null;
         OUT.log(Level.FINE, "uvg is not null");
         String generatorName;
         if (uvg.isInstanceSpecificSequenceGeneratorEnabled()) {
            generatorName = uvg.getGeneratorNameForTemplateInstance(tableName, columnName);
         } else {
            generatorName = uvg.getGeneratorName();
         }

         SequenceGenerator gen = SequenceGeneratorRepository.get(generatorName);
         if (gen == null) {
            if (td.isTemplate() && !tableName.equalsIgnoreCase(td.getTableName())) {
               templateInstanceId = tableName.substring(td.getTableName().length() + 1, tableName.length());
            }

            SequenceGeneratorRepository.initGeneratorValues(td, templateInstanceId);
            gen = SequenceGeneratorRepository.get(generatorName);
         }

         OUT.log(Level.FINE, "Setting value {0} to the SequenceGenerator", value);
         Comparable currentvalue = (Comparable)value;
         Comparable genValue = (Comparable)gen.getCurrentValue();
         int compare = -999;
         if (genValue != null) {
            compare = currentvalue.compareTo(genValue);
         }

         if (compare >= 0 || genValue == null) {
            gen.setValue(value);
         }
      } catch (Exception var11) {
         OUT.log(Level.SEVERE, "Exception during UVH value reset for column [" + columnName + "] in tableName [" + tableName + "] ", (Throwable)var11);
         throw new DataAccessException(var11.getMessage(), var11);
      }
   }

   private static RelationalAPI getRelationalAPI() {
      return RelationalAPI.getInstance();
   }

   private static List<String> getCharacterSetColumnsOfTable(String tableName) throws DataAccessException {
      try {
         if (!MetaDataUtil.isAttributePresentFor(tableName)) {
            return null;
         }
      } catch (MetaDataException var10) {
         OUT.log(Level.SEVERE, "Exception occurred while getting attributes of table.");
         throw new DataAccessException("Exception occurred while getting attributes of table: " + tableName, var10);
      }

      List columnNames = null;

      try {
         columnNames = MetaDataUtil.getTableDefinitionByName(tableName).getColumnNames();
      } catch (MetaDataException var9) {
         OUT.log(Level.SEVERE, "Exception occurred while getting tabledefinition.");
         throw new DataAccessException("Exception occurred while getting tabledefinition for table: " + tableName, var9);
      }

      int colSize = columnNames.size();
      List<String> charactersetCols = null;

      for (int i = 1; i <= colSize; i++) {
         String columnName = (String)columnNames.get(i - 1);
         String characterSet = null;

         try {
            characterSet = MetaDataUtil.getAttribute(tableName + "." + columnName + ".characterset-" + getRelationalAPI().getDBAdapter().getDBType());
         } catch (MetaDataException var8) {
            OUT.log(Level.SEVERE, "Exception occurred while getting characterset and collation.");
            throw new DataAccessException("Exception occurred while getting charcaterset and collation for column: " + columnName, var8);
         }

         if (characterSet != null) {
            if (charactersetCols == null) {
               charactersetCols = new ArrayList<>();
            }

            charactersetCols.add(columnName);
         }
      }

      return charactersetCols;
   }

   private static boolean addInsertPreparedStatementForRow(
      String tableName, List<String> charactersetCols, Row row, String insertSQL, boolean isRowsSplitted, List<PreparedStatement> listOfPstmts, Connection conn
   ) throws DataAccessException, SQLException {
      Map<String, Object> newValues = new HashMap<>();
      if (charactersetCols != null) {
         for (String characterSetCol : charactersetCols) {
            if (row.get(characterSetCol) == null) {
               newValues.put(characterSetCol, "PreparedStatementIgnoreCharacterset");
            }
         }
      }

      List columnNames = row.getColumns();
      int size = columnNames.size();
      int colIndex = 1;

      for (int i = 1; i <= size; i++) {
         Object value = row.get(i);
         if (value instanceof Function) {
            Map<String, Object> valueType = new HashMap<>();
            valueType.put("ValueType", "PreparedStatement");
            valueType.put("ActualValue", value);
            newValues.put((String)columnNames.get(i - 1), valueType);
         }
      }

      TableDefinition td = null;
      List<String> columns = null;
      List<Object[]> rowValues = new ArrayList<>();

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var16) {
         throw new DataAccessException("Exception occurred while getting tabledefinition of table: " + tableName, var16);
      }

      columns = td.getColumnNames();
      if (newValues.isEmpty()) {
         PreparedStatement ps = null;
         if (isRowsSplitted || listOfPstmts.isEmpty()) {
            ps = conn.prepareStatement(insertSQL);
            listOfPstmts.add(ps);
            isRowsSplitted = false;
         }

         ps = listOfPstmts.get(listOfPstmts.size() - 1);
         rowValues.add(row.getValues().toArray());
         setValues(ps, td, columns.toArray(new String[columns.size()]), rowValues);
         ps.addBatch();
      } else {
         String insertSQLWithNulls = constructInsertQuery(tableName, newValues);
         PreparedStatement psWithNulls = conn.prepareStatement(insertSQLWithNulls);
         listOfPstmts.add(psWithNulls);
         rowValues.add(row.getValues().toArray());
         setValues(psWithNulls, td, columns.toArray(new String[columns.size()]), rowValues);
         psWithNulls.addBatch();
         isRowsSplitted = true;
      }

      return isRowsSplitted;
   }

   private static void insertRows(String tableName, Iterator rowIterator, Connection conn) throws DataAccessException {
      String idxTableName = null;
      boolean indexed = false;
      TableDefinition indexTD = null;
      String dominantTableName = PersonalityConfigurationUtil.getDominantTable(tableName);
      if (dominantTableName != null) {
         try {
            indexTD = MetaDataUtil.getTableDefinitionByName(dominantTableName + "_PIDX");
            if (indexTD != null) {
               idxTableName = dominantTableName + "_PIDX";
            }
         } catch (MetaDataException var28) {
            OUT.log(Level.WARNING, var28.getMessage(), (Throwable)var28);
         }
      }

      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var27) {
         throw new DataAccessException(var27);
      }

      indexed = idxTableName != null;
      List<String> cols = td.getColumnNames();
      String insertSQL = constructInsertQuery(tableName, null);
      String indexInsertSQL = null;
      String[] keyColumnNames = null;
      boolean isDominantTable = false;
      boolean sharesSamePK = false;
      if (indexed) {
         List<String> indexcols = indexTD.getColumnNames();
         indexInsertSQL = constructInsertQuery(idxTableName, null);
         Join joinWithDominantTable = PersistenceUtil.getJoinWithDominantTable(tableName);
         isDominantTable = joinWithDominantTable == null;
         if (joinWithDominantTable != null) {
            OUT.log(Level.FINER, " Not a Dominant Table!! {0}", new Object[]{tableName});
            keyColumnNames = PersistenceUtil.getColumns(joinWithDominantTable, false);
            sharesSamePK = isPKEquals(tableName, keyColumnNames);
         } else {
            OUT.log(Level.FINER, " Is a Dominant Table!! {0}", new Object[]{tableName});
            List columnList = td.getPrimaryKey().getColumnList();
            int size = columnList.size();
            keyColumnNames = columnList.toArray(new String[size]);
            sharesSamePK = true;
         }

         OUT.log(Level.FINER, " index:::: keys: {0} SharesSamePK: {1}", new Object[]{Arrays.asList(keyColumnNames), sharesSamePK});
      }

      List<PreparedStatement> listOfPstmts = new ArrayList<>();
      List<PreparedStatement> listOfIndexPstmts = new ArrayList<>();

      try {
         List indexTableRows = new ArrayList();
         int[] result = null;
         boolean isRowsSplitted = false;
         boolean isIndexRowsSplitted = false;
         List<String> charactersetCols = getCharacterSetColumnsOfTable(tableName);
         List<String> indexTableCharactersetCols = getCharacterSetColumnsOfTable(idxTableName);

         while (rowIterator.hasNext()) {
            Row thisRow = (Row)rowIterator.next();
            isRowsSplitted = addInsertPreparedStatementForRow(tableName, charactersetCols, thisRow, insertSQL, isRowsSplitted, listOfPstmts, conn);
            if (indexed) {
               List<String> columns = td.getColumnNames();
               Row indexRow = constructIndexRow(
                  idxTableName, tableName, columns.toArray(new String[columns.size()]), thisRow.getValues().toArray(), keyColumnNames
               );
               if (!isDominantTable && !sharesSamePK) {
                  if (indexTableRows.contains(indexRow.getPKValues()) || isPresent(indexRow)) {
                     continue;
                  }

                  indexTableRows.add(indexRow.getPKValues());
               }

               isIndexRowsSplitted = addInsertPreparedStatementForRow(
                  idxTableName, indexTableCharactersetCols, indexRow, indexInsertSQL, isIndexRowsSplitted, listOfIndexPstmts, conn
               );
            }
         }

         executeBatch(listOfPstmts, tableName);
         if (indexed) {
            try {
               executeBatch(listOfIndexPstmts, idxTableName);
            } catch (SQLException var26) {
               OUT.log(Level.FINE, "Exception occured while inserting rows for the table {0}", idxTableName);
               OUT.log(Level.FINE, "", (Throwable)var26);
               throw createDataAccessException("Exception occured while inserting rows ", var26, idxTableName);
            }
         }
      } catch (BatchUpdateException var29) {
         BatchUpdateException bae = var29;

         try {
            if (!PersistenceInitializer.onSAS() && TableArchiverUtil.isArchiveEnabled()) {
               getRelationalAPI().getArchiveAdapter().restoreUnArchivedInvisibleTable(tableName, conn, bae);
            }
         } catch (Exception var25) {
            var25.printStackTrace();
         }

         DataAccessException dae = createDataAccessException(var29.getMessage(), var29, tableName);
         dae.setUpdateCounts(var29.getUpdateCounts());
         throw dae;
      } catch (SQLException var30) {
         OUT.log(Level.FINE, "Exception occured while inserting rows for the table {0}", tableName);
         OUT.log(Level.FINE, "", (Throwable)var30);
         throw createDataAccessException("Exception occured while inserting rows ", var30, tableName);
      }

      for (PreparedStatement ptstmt : listOfIndexPstmts) {
         safeClose(ptstmt);
      }

      for (PreparedStatement ptstmt : listOfPstmts) {
         safeClose(ptstmt);
      }
   }

   private static int[] executeBatch(List<PreparedStatement> listOfPrstmts, String tableName) throws DataAccessException, SQLException {
      return executeBatch(listOfPrstmts, null, tableName);
   }

   private static int[] executeBatch(List<PreparedStatement> listOfPrstmts, List<Integer> updateCounts, String tableName) throws DataAccessException, SQLException {
      int numOfPtstmtExecuted = -1;
      if (updateCounts == null) {
         updateCounts = new ArrayList<>();
      }

      try {
         int[] retVal = null;

         for (PreparedStatement ptstmt : listOfPrstmts) {
            numOfPtstmtExecuted++;
            retVal = getRelationalAPI().executeBatch(ptstmt);

            for (int i = 0; i < retVal.length; i++) {
               updateCounts.add(retVal[i]);
            }
         }
      } catch (BatchUpdateException var10) {
         if (PersistenceInitializer.onSAS()) {
            int[] result = var10.getUpdateCounts();

            for (int i = 0; i < result.length; i++) {
               updateCounts.add(result[i]);
            }

            List<PreparedStatement> ptstmtToBeExecuted = new ArrayList<>();

            for (int i = numOfPtstmtExecuted + 1; i < listOfPrstmts.size(); i++) {
               ptstmtToBeExecuted.add(listOfPrstmts.get(i));
            }

            if (!ptstmtToBeExecuted.isEmpty()) {
               executeBatch(ptstmtToBeExecuted, updateCounts, tableName);
            }

            DataAccessException dae = createDataAccessException(var10.getMessage(), var10, tableName);
            int[] batchUpdateCounts = new int[updateCounts.size()];

            for (int i = 0; i < updateCounts.size(); i++) {
               batchUpdateCounts[i] = updateCounts.get(i);
            }

            dae.setUpdateCounts(batchUpdateCounts);
            throw dae;
         }

         throw var10;
      }

      int[] batchUpdateCounts = new int[updateCounts.size()];

      for (int i = 0; i < updateCounts.size(); i++) {
         batchUpdateCounts[i] = updateCounts.get(i);
      }

      return batchUpdateCounts;
   }

   private static Row constructIndexRow(String idxTableName, String tableName, String[] columns, Object[] thisRowValues, String[] keys) {
      Row idxRow = new Row(idxTableName);
      int size = keys.length;

      for (int i = 0; i < size; i++) {
         for (int j = 0; j < columns.length; j++) {
            if (keys[i].equals(columns[j])) {
               Object value = thisRowValues[j];
               idxRow.set(i + 1, value);
            }
         }
      }

      idxRow.set("TABLE_NAME", tableName);
      OUT.log(Level.FINER, " Returning index Row {0} ", new Object[]{idxRow});
      return idxRow;
   }

   private static boolean isPKEquals(String tableName, String[] columnNames) throws DataAccessException {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td == null) {
            String mess = "Exception occured while getting the definition for the table " + tableName;
            OUT.log(Level.FINER, mess);
            throw new DataAccessException(mess);
         } else {
            PrimaryKeyDefinition pkDef = td.getPrimaryKey();
            List colList = pkDef.getColumnList();
            String[] pkColumns = colList.toArray(new String[colList.size()]);
            return Arrays.equals((Object[])columnNames, (Object[])pkColumns);
         }
      } catch (MetaDataException var6) {
         String mess = "Exception occured while getting the definition for the table " + tableName;
         OUT.log(Level.FINER, mess, (Throwable)var6);
         throw new DataAccessException(mess, var6);
      }
   }

   private static void fillGenValues(String tableName, String[] columns, Object[] rowValues, Row row) throws DataAccessException {
      OUT.entering(CLASS_NAME, "fillGenValues", new Object[]{tableName});

      for (int i = 0; i < columns.length; i++) {
         Object value = rowValues[i];
         String columnName = columns[i];
         if (value instanceof UniqueValueHolder) {
            UniqueValueHolder holder = (UniqueValueHolder)value;
            value = holder.getValue();
            if (value == null || !holder.isGenerated()) {
               value = generateValue(holder.getTableName(), holder);
            }

            rowValues[i] = value;
            if (row != null) {
               row.setBlindly(i + 1, value);
            }
         } else {
            try {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
               if (uvg != null) {
                  setValueForUVHColumn(tableName, columnName, uvg, value);
               }
            } catch (Exception var10) {
               OUT.log(Level.SEVERE, "Exception during UVH value reset for column [" + columnName + "] in tableName [" + tableName + "] ", (Throwable)var10);
               throw new DataAccessException(var10.getMessage(), var10);
            }
         }
      }
   }

   private static void setValues(PreparedStatement ps, TableDefinition td, String[] columns, List<Object[]> rowsValues) throws DataAccessException {
      OUT.entering(CLASS_NAME, "setValues", new Object[]{ps});
      int size = columns.length;
      String columnName = null;
      String dcType = null;
      Map<String, Object> dyValues = null;
      Map<String, Integer> dyColVsSQLTypes = null;
      int parameterIndex = 1;
      int dyIndex = -1;
      String dataType = null;

      for (Object[] rowValues : rowsValues) {
         try {
            for (int i = 0; i < size; i++) {
               Object value = rowValues[i];
               columnName = columns[i];
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               dataType = cd.getDataType();
               if (!DataTypeUtil.isUDT(dataType) || DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()) {
                  int javaSQLType = cd.getSQLType();
                  String database = getRelationalAPI().getDBAdapter().getDBType();
                  if (DataTypeUtil.isUDT(dataType)) {
                     DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(dataType);

                     try {
                        value = DTTransformationUtil.transform(td.getTableName(), columnName, value, dataType, database);
                     } catch (Exception var21) {
                        throw new SQLException("Exception while transforming data." + var21);
                     }

                     if (dataDef.getDTAdapter(database) == null) {
                        throw new IllegalArgumentException("DTAdapter not defined for type :: " + dataType);
                     }

                     javaSQLType = dataDef.getDTAdapter(database).getJavaSQLType();
                  }

                  dcType = td.getDynamicColumnType();
                  if (td.getColumnDefinitionByName(columnName).isDynamic()) {
                     if (dyValues == null) {
                        dyValues = new LinkedHashMap<>();
                        dyColVsSQLTypes = new LinkedHashMap<>();
                     }

                     dyValues.put(columnName, value);
                     dyColVsSQLTypes.put(columnName, new Integer(javaSQLType));
                  } else if (value instanceof Function) {
                     Object[] args = ((Function)value).getFunctionArguments();

                     for (int index = 0; index < args.length; index++) {
                        if (!(args[index] instanceof Column) && !(args[index] instanceof Criteria)) {
                           javaSQLType = findValType(args[index]);
                           getRelationalAPI().setValue(ps, parameterIndex++, javaSQLType, args[index]);
                        }
                     }
                  } else {
                     getRelationalAPI().setValue(ps, parameterIndex++, javaSQLType, value);
                  }
               }
            }

            if (dyValues != null) {
               getRelationalAPI().setValue(ps, parameterIndex, dyColVsSQLTypes, dyValues, dcType);
            }
         } catch (SQLException var22) {
            DataAccessException dae = createDataAccessException(
               "Exception occured while setting value in PreparedStatement for the Column ["
                  + columnName
                  + "]\nCheck whether the datatype for this column is given as specified in the data-dictionary\n",
               var22,
               td.getTableName()
            );
            Row row = new Row(td.getTableName());

            for (int ix = 0; ix < columns.length; ix++) {
               row.set(columns[ix], rowValues[ix]);
            }

            dae.addErrRow(row);
            throw dae;
         } catch (ClassCastException var23) {
            throw new DataAccessException("Invalid Type specified", var23);
         }
      }
   }

   private static void index(PreparedStatement idxPS, String idxTableName, Row row) throws DataAccessException {
      OUT.entering(CLASS_NAME, "index", new Object[]{idxPS, idxTableName, row});

      try {
         String tableName = row.getTableName();
         Join joinWithDominantTable = PersistenceUtil.getJoinWithDominantTable(tableName);
         Row idxRow = new Row(idxTableName);
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(idxTableName);
         List columnList = td.getColumnList();
         int size = columnList.size();
         if (joinWithDominantTable != null) {
            String[] dominantColumns = PersistenceUtil.getColumns(joinWithDominantTable, true);
            String[] slaveColumns = PersistenceUtil.getColumns(joinWithDominantTable, false);

            for (int i = 0; i < size - 1; i++) {
               ColumnDefinition cd = (ColumnDefinition)columnList.get(i);
               String pkColumnName = cd.getColumnName();
               int index = PersistenceUtil.indexOf(dominantColumns, pkColumnName);
               String columnName = joinWithDominantTable.getReferencedTableColumn(index);
               Object value = row.get(columnName);
               idxRow.set(i + 1, value);
            }
         } else {
            for (int i = 0; i < size - 1; i++) {
               ColumnDefinition cd = (ColumnDefinition)columnList.get(i);
               String columnName = cd.getColumnName();
               Object value = row.get(columnName);
               idxRow.set(i + 1, value);
            }
         }

         idxRow.set(size, row.getTableName());
         boolean present = isPresent(idxRow);
         if (!present) {
            List<Object[]> rowValues = new ArrayList<>();
            rowValues.add(idxRow.getValues().toArray());
            List<String> columns = td.getColumnNames();
            setValues(idxPS, td, columns.toArray(new String[columns.size()]), rowValues);
            idxPS.executeUpdate();
         }
      } catch (SQLException var17) {
         OUT.log(Level.FINER, "SQLException occured while trying to insert value in to the index table {0}", idxTableName);
         OUT.log(Level.FINER, "Exception Stack trace:", (Throwable)var17);
         String mess = "Exception occured while trying to insert value in to the index table " + idxTableName;
         throw createDataAccessException(mess, var17);
      } catch (MetaDataException var18) {
         String messx = "Exception occured while getting the definition for the table " + idxTableName;
         OUT.log(Level.FINER, messx, (Throwable)var18);
         throw new DataAccessException(messx, var18);
      }
   }

   private static int findValType(Object value) throws IllegalArgumentException {
      if (value instanceof String) {
         return 12;
      } else if (value instanceof Integer) {
         return 4;
      } else if (value instanceof Long) {
         return -5;
      } else if (value instanceof Float) {
         return 6;
      } else if (value instanceof Double) {
         return 8;
      } else if (value instanceof Boolean) {
         return 16;
      } else if (value instanceof BigDecimal) {
         return 3;
      } else {
         throw new IllegalArgumentException("Unknown value type specified " + value.getClass().getName());
      }
   }

   private static void safeClose(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private static void safeClose(Statement stmt) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private static void safeClose(DataSet ds) {
      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var2) {
         OUT.log(Level.WARNING, "Exception occured while closing DataSet {0}", ds);
         OUT.log(Level.WARNING, "Exception Stack trace:", (Throwable)var2);
      }
   }

   public static DataObject fillGeneratedValues(DataObject dObj) throws DataAccessException {
      List tableNames = ((WritableDataObject)dObj).getModifiedTables();
      if (tableNames == null) {
         OUT.log(Level.WARNING, "There are no modified rows in the given dataObject. So, fillGeneratedValues is skipped.");
         return dObj;
      } else {
         List sortedTableNames = PersistenceUtil.sortTables((WritableDataObject)dObj, tableNames);
         int size = sortedTableNames.size();

         for (int i = 0; i < size; i++) {
            String tableName = (String)sortedTableNames.get(i);
            Iterator iterator = dObj.getRows(tableName);

            while (iterator.hasNext()) {
               Row thisRow = (Row)iterator.next();
               if (generateValues(thisRow)) {
                  ((WritableDataObject)dObj).indexRow(thisRow);
               }
            }
         }

         return dObj;
      }
   }

   private static boolean setUniqueValue(Row row) throws DataAccessException {
      List columnNames = row.getColumns();
      int size = columnNames.size();
      boolean changed = false;

      for (int i = 1; i <= size; i++) {
         Object value = row.get(i);
         if (value instanceof UniqueValueHolder) {
            UniqueValueHolder holder = (UniqueValueHolder)value;
            value = holder.getValue();
            row.setBlindly(i, value);
            changed = true;
         }
      }

      return changed;
   }

   private static DataAccessException createDataAccessException(SQLException sqle) {
      return createDataAccessException(sqle.getMessage(), sqle, null);
   }

   private static DataAccessException createDataAccessException(String message, SQLException sqle) {
      return createDataAccessException(message, sqle, null);
   }

   private static DataAccessException createDataAccessException(String message, SQLException sqle, String tableName) {
      DataAccessException dae = new DataAccessException(message, sqle);
      dae.setErrorCode(sqle.getErrorCode());
      dae.setTableName(tableName);
      return dae;
   }

   public static void addDataDictionary(DataDictionary dd) throws DataAccessException {
      try {
         DataObject data = SchemaBrowserUtil.getDOForDataDictionary(dd);
         SchemaBrowserUtil.fillTableOrderInDO(data);
         data = add(data, false);
      } catch (MetaDataException var2) {
         throw new DataAccessException(var2.getMessage(), var2);
      } catch (Exception var3) {
         throw new DataAccessException(var3.getMessage(), var3);
      }
   }

   private static List getAllSlaveTables(String tableName) throws MetaDataException {
      List relatedTables = new ArrayList();
      List slaveTables = MetaDataUtil.getAllRelatedTableDefinitions(tableName);
      if (slaveTables != null) {
         for (int i = 0; i < slaveTables.size(); i++) {
            TableDefinition slaveTD = (TableDefinition)slaveTables.get(i);
            String slaveTable = slaveTD.getTableName();
            if (!tableName.equals(slaveTable)) {
               relatedTables.add(slaveTable);
            }
         }
      }

      OUT.log(Level.FINEST, "Related tables to the table getting dropped {0}", relatedTables);
      return relatedTables;
   }

   private static List getTables(String schemaName) throws SQLException {
      List tablesPresent = RelationalAPI.getInstance().getTables(schemaName);
      List tables = new ArrayList();
      int size = tablesPresent.size();

      for (int i = 0; i < size; i++) {
         tables.add(((String)tablesPresent.get(i)).toLowerCase(Locale.ENGLISH));
      }

      OUT.log(Level.FINEST, "Tables present in the database are {0}", tablesPresent);
      return tables;
   }

   public static void createTables(String ddName) throws DataAccessException, SQLException {
      String schemaName = null;
      DataDictionary dd = null;

      try {
         dd = MetaDataUtil.getDataDictionary(ddName);
      } catch (MetaDataException var5) {
         String mess = "Exception occured while getting DataDictionary for the module " + ddName;
         OUT.log(Level.FINER, mess, (Throwable)var5);
         throw new DataAccessException(mess, var5);
      }

      if (dd == null) {
         OUT.log(Level.SEVERE, "Table creation requested for unknown module {0}", ddName);
         throw new DataAccessException("Table creation requested for unknown module or module which doesnot have datadictionary" + ddName);
      } else {
         List tableDefns = dd.getTableDefinitions();
         createTables(schemaName, tableDefns);
      }
   }

   public static void createTables(List tableNames) throws DataAccessException, SQLException {
      if (tableNames != null && !tableNames.isEmpty()) {
         String schemaName = null;
         List tableDefns = new ArrayList();
         List tablesPresent = null;
         String tableName = null;

         try {
            Iterator iterator = tableNames.iterator();

            while (iterator.hasNext()) {
               tableName = (String)iterator.next();
               TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
               tableDefns.add(tabDef);
            }
         } catch (MetaDataException var7) {
            String mess = "No table eith the name  " + tableName;
            OUT.log(Level.FINER, mess, (Throwable)var7);
            throw new DataAccessException(mess, var7);
         }

         createTables(schemaName, tableDefns);
      }
   }

   private static void createTables(String schemaName, List tableDefns) throws DataAccessException, SQLException {
      List tablesPresent = null;
      Transaction oldTransaction = null;

      try {
         tablesPresent = getTables(schemaName);
      } catch (SQLException var16) {
         OUT.log(
            Level.SEVERE,
            "Exception occured while finding out the list of tables available in the database. Skipping table creation for the module {0}",
            schemaName
         );
         OUT.log(Level.SEVERE, "", (Throwable)var16);
         throw new DataAccessException(var16.getMessage(), var16);
      }

      try {
         RelationalAPI relapi = RelationalAPI.getInstance();
         oldTransaction = suspendTransaction();
         relapi.createTables(schemaName, tableDefns, null);
      } catch (SQLException var12) {
         throw var12;
      } catch (RuntimeException var13) {
         throw var13;
      } catch (DataAccessException var14) {
         throw var14;
      } catch (Exception var15) {
         OUT.log(Level.WARNING, "Exception in creating table. ", (Throwable)var15);
         throw new DataAccessException("Exception in creating tables ", var15);
      } finally {
         if (oldTransaction != null) {
            OUT.log(Level.FINEST, "Resuming the suspended Transaction {0}", oldTransaction);
         }

         resumeTransaction(oldTransaction);
      }

      notifyAllListeners(4, tableDefns);
   }

   public static void dropTables(String moduleName) throws DataAccessException, SQLException {
      Transaction oldTransaction = null;
      List tableDefns = null;
      Criteria criteria = null;

      try {
         criteria = new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), moduleName, 2);
         delete("SB_Applications", criteria, false);
         oldTransaction = suspendTransaction();
         DataDictionary dd = MetaDataUtil.getDataDictionary(moduleName);
         if (dd == null) {
            throw new DataAccessException("No such module with the name : " + moduleName);
         }

         tableDefns = dd.getTableDefinitions();
         List existingTables = getTables(null);
         int size = tableDefns.size();

         for (int i = size - 1; i >= 0; i--) {
            TableDefinition td = (TableDefinition)tableDefns.get(i);
            OUT.log(Level.FINEST, "****************************  TableDefinition ************ {0}", td.getTableName());
            SequenceGeneratorRepository.removeGeneratorValues(td);
            String tableName = td.getTableName();
            if (existingTables.contains(tableName.toLowerCase(Locale.ENGLISH))) {
               RelationalAPI.getInstance().dropTable(tableName, false, null);
            } else {
               OUT.log(Level.INFO, "Table Not exists in DB.");
            }

            MetaDataUtil.removeTableDefinition(tableName);
         }

         MetaDataUtil.removeDataDictionaryConfiguration(moduleName);
      } catch (SQLException var16) {
         throw var16;
      } catch (RuntimeException var17) {
         throw var17;
      } catch (DataAccessException var18) {
         throw var18;
      } catch (Exception var19) {
         OUT.log(Level.WARNING, "Exception in creating table. ", (Throwable)var19);
         throw new DataAccessException("Exception in creating tables ", var19);
      } finally {
         if (oldTransaction != null) {
            OUT.log(Level.FINEST, "Resuming the suspended Transaction {0}", oldTransaction);
         }

         resumeTransaction(oldTransaction);
      }

      notifyAllListeners(5, tableDefns);
   }

   public static void createTable(String moduleName, TableDefinition tableDefinition) throws DataAccessException, SQLException {
      createTable(moduleName, tableDefinition, (DataObject)null);
   }

   public static void createTable(String moduleName, TableDefinition tableDefinition, String createTableOptions) throws DataAccessException, SQLException {
      createTable(moduleName, tableDefinition, createTableOptions, (DataObject)null);
   }

   public static void createTable(String moduleName, DataObject tableDetails) throws DataAccessException, SQLException, MetaDataException {
      createTable(moduleName, SchemaBrowserUtil.getTableDefinition(tableDetails, tableDetails.getRow("TableDetails")), tableDetails);
   }

   public static void createTable(String moduleName, TableDefinition tableDefinition, DataObject tableDetails) throws DataAccessException, SQLException {
      createTable(moduleName, tableDefinition, null, tableDetails);
   }

   public static void createTable(String moduleName, TableDefinition tableDefinition, String createTableOptions, DataObject tableDetails) throws DataAccessException, SQLException {
      try {
         if (!MetaDataUtil.getAllModuleNames().contains(moduleName)) {
            throw new DataAccessException("No such module exists :: " + moduleName);
         }

         List columnList = tableDefinition.getColumnList();
         MetaDataUtil.validateTableDefinition(tableDefinition);
         if (tableDefinition.getPrimaryKey() == null || columnList == null || columnList.isEmpty()) {
            throw new DataAccessException("Table cannot be created without PrimaryKey or without columns");
         }

         if (tableDefinition.getDynamicColumnList() != null && !tableDefinition.getDynamicColumnList().isEmpty()) {
            throw new DataAccessException("Table cannot have dynamic columns during table creation");
         }

         createTheTable(moduleName, tableDefinition, createTableOptions, tableDetails);
         MetaDataUtil.addTableDefinition(moduleName, tableDefinition);
      } catch (MetaDataException var5) {
         throw new DataAccessException(var5.getMessage(), var5);
      }

      notifyAllListeners(1, tableDefinition.getTableName());
   }

   private static void createTheTable(String ddName, TableDefinition tableDefinition, String createTableOptions, DataObject data) throws DataAccessException, SQLException {
      DataObject addedData = null;
      if (data == null) {
         try {
            data = constructDataObject();
            SchemaBrowserUtil.addTableDefinitionInDO(ddName, tableDefinition, data);
         } catch (MetaDataException var15) {
            throw new DataAccessException(var15.getMessage(), var15);
         }
      }

      Transaction oldTransaction = null;

      try {
         oldTransaction = suspendTransaction();
         getTransactionManager().begin();

         try {
            SchemaBrowserUtil.fillTableOrderInDO(data);
            addedData = add(data, false);
            if (!tableDefinition.isTemplate()) {
               RelationalAPI.getInstance().createTable(tableDefinition, createTableOptions, null);
            }

            getTransactionManager().commit();
         } catch (Exception var16) {
            getTransactionManager().rollback();
            throw var16;
         }
      } catch (SQLException var17) {
         throw var17;
      } catch (RuntimeException var18) {
         throw var18;
      } catch (DataAccessException var19) {
         throw var19;
      } catch (Exception var20) {
         throw new DataAccessException(var20.getMessage(), var20);
      } finally {
         if (oldTransaction != null) {
            OUT.log(Level.FINEST, "Resuming the suspended Transaction {0}", oldTransaction);
         }

         resumeTransaction(oldTransaction);
      }
   }

   public static void alterTable(AlterTableQuery alterTableQuery) throws DataAccessException, SQLException {
      alterTable(alterTableQuery, true);
   }

   public static void alterTable(AlterTableQuery alterTableQuery, boolean validate) throws DataAccessException, SQLException {
      RelationalAPI relapi = RelationalAPI.getInstance();
      DataObject alterDO = null;
      TableDefinition tableDefinition = null;
      Transaction oldTransac1 = null;

      boolean isTemplate;
      try {
         String tableName = alterTableQuery.getTableName();
         tableDefinition = alterTableQuery.getTableDefinition();
         if (tableDefinition == null) {
            tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
            alterTableQuery.setTableDefinition(tableDefinition);
         }

         if (tableDefinition == null) {
            throw new DataAccessException("No such table exists :: " + tableName);
         }

         isTemplate = tableDefinition.isTemplate();
         if (isTemplate && !tableName.equals(tableDefinition.getTableName())) {
            throw new UnsupportedOperationException("Not Applicable.[" + tableName + "] is a template-instance");
         }

         if (isTemplate) {
            TemplateMetaHandler templateMeta = MetaDataUtil.getTemplateHandler(tableDefinition.getModuleName());
            templateMeta.alterTemplate(alterTableQuery);
         }

         alterTableQuery.setTableDefinition(tableDefinition);
         if (!PersistenceInitializer.onSAS() && TableArchiverUtil.isParticipatedInArchiveProcess(tableName)) {
            for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
               int alterType = ao.getOperationType();
               String actualName = null;
               switch (alterType) {
                  case 2:
                  case 21:
                     String columnName = ((ColumnDefinition)ao.getAlterObject()).getColumnName();
                     PrimaryKeyDefinition pkDef = tableDefinition.getPrimaryKey();
                     if (pkDef.getColumnList().contains(columnName)) {
                        actualName = SchemaBrowserUtil.getOriginalContraintName(pkDef.getName());
                     }

                     List<UniqueKeyDefinition> ukDefList = tableDefinition.getUniqueKeys();
                     if (ukDefList != null) {
                        for (UniqueKeyDefinition ukDef : ukDefList) {
                           if (ukDef.getColumns().contains(columnName)) {
                              actualName = SchemaBrowserUtil.getOriginalContraintName(pkDef.getName());
                           }
                        }
                     }

                     ao.setActualConstraintName(actualName);
                  case 3:
                  case 4:
                  case 6:
                  case 9:
                  case 10:
                  case 12:
                  case 13:
                  case 18:
                  case 19:
                  case 20:
                  default:
                     continue;
                  case 5:
                  case 7:
                  case 8:
                  case 11:
                     actualName = SchemaBrowserUtil.getOriginalContraintName((String)ao.getAlterObject());
                     OUT.log(
                        Level.INFO,
                        "table participated in archive process... \n actual constarint name of [{0}] is [{1}]",
                        new Object[]{ao.getAlterObject(), actualName}
                     );
                     ao.setActualConstraintName(actualName);
                     OUT.log(Level.INFO, "actual name in ao :::: {0}", ao.getActualConstraintName());
                     continue;
                  case 14:
                     actualName = SchemaBrowserUtil.getOriginalContraintName(((ForeignKeyDefinition)ao.getAlterObject()).getName());
                     ao.setActualConstraintName(actualName);
                     continue;
                  case 15:
                     actualName = SchemaBrowserUtil.getOriginalContraintName(((UniqueKeyDefinition)ao.getAlterObject()).getName());
                     ao.setActualConstraintName(actualName);
                     continue;
                  case 16:
                     actualName = SchemaBrowserUtil.getOriginalContraintName(((IndexDefinition)ao.getAlterObject()).getName());
                     ao.setActualConstraintName(actualName);
                     continue;
                  case 17:
               }

               actualName = SchemaBrowserUtil.getOriginalContraintName(((PrimaryKeyDefinition)ao.getAlterObject()).getName());
               ao.setActualConstraintName(actualName);
            }
         }
      } catch (Exception var33) {
         throw new DataAccessException(var33.getMessage(), var33);
      }

      try {
         try {
            if (!alterTableQuery.isValid()) {
               alterTableQuery.validate();
            }

            if (validate) {
               MetaDataUtil.validateAlterTableQuery(alterTableQuery);
            }
         } catch (QueryConstructionException var28) {
            throw new DataAccessException(
               "Exception occurred while validating the tableDefinition for the tableName :: [" + alterTableQuery.getTableName() + "]", var28
            );
         }

         preNotifyAllListeners(2, alterTableQuery);
         oldTransac1 = suspendTransaction();
         List<String> preExecuteSQLs = new ArrayList<>();
         List<String> postExecuteSQLs = new ArrayList<>();
         TableDefinition td_beforeUpdate = MetaDataUtil.getTableDefinitionByName(alterTableQuery.getTableName());

         for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
            if (ao.getOperationType() == 3) {
               String columnNamex = (String)ao.getAlterObject();
               ColumnDefinition colDef = td_beforeUpdate.getColumnDefinitionByName(columnNamex);
               if (colDef.getUniqueValueGeneration() != null) {
                  Criteria cri = new Criteria(Column.getColumn("SeqGenState", "SEQNAME"), colDef.getUniqueValueGeneration().getGeneratorName(), 0);
                  delete(cri);
                  SequenceGeneratorRepository.remove(colDef.getUniqueValueGeneration().getGeneratorName());
               }
            } else if (ao.getOperationType() == 2) {
               ColumnDefinition newColDef = (ColumnDefinition)ao.getAlterObject();
               ColumnDefinition oldColDef = td_beforeUpdate.getColumnDefinitionByName(newColDef.getColumnName());
               if (oldColDef.getUniqueValueGeneration() != null
                  && oldColDef.getUniqueValueGeneration().getGeneratorClass() == null
                  && newColDef.getUniqueValueGeneration() != null
                  && newColDef.getUniqueValueGeneration().getGeneratorClass() != null) {
                  Object maxVal = getMaxValue(alterTableQuery.getTableName(), newColDef.getColumnName());
                  if (maxVal != null && Long.parseLong(maxVal.toString()) > 0L) {
                     Long currentSize = Long.parseLong(maxVal.toString());
                     Row row = new Row("SeqGenState");
                     row.set("SEQNAME", newColDef.getUniqueValueGeneration().getGeneratorName());
                     DataObject dobj = get("SeqGenState", row);
                     if (!dobj.isEmpty()) {
                        Row currow = dobj.getFirstRow("SeqGenState");
                        currow.set("CURRENTBATCHEND", currentSize);
                        dobj.updateRow(currow);
                        update(dobj);
                     }
                  }

                  SequenceGeneratorRepository.remove(oldColDef.getUniqueValueGeneration().getGeneratorName());
               }

               if (ao.isGeneratorNameNeedToBeRenamed()) {
                  String oldGenName = oldColDef.getUniqueValueGeneration().getGeneratorName();
                  String newGenName = newColDef.getUniqueValueGeneration().getGeneratorName();
                  SequenceGeneratorRepository.rename(oldGenName, newGenName, newColDef.getDataType(), newColDef.getUniqueValueGeneration().getGeneratorClass());
               }

               String newDataType = newColDef.getDataType();
               String oldDataType = oldColDef.getDataType();
               String database = RelationalAPI.getInstance().getDBAdapter().getDBType();
               String tableNamex = alterTableQuery.getTableName();
               if (DataTypeUtil.isUDT(oldDataType)) {
                  List<String> sqls = DataTypeManager.getDataTypeDefinition(oldDataType)
                     .getDTSQLGenerator(database)
                     .getSQLForPreExecuteModifyColumn(oldColDef, newColDef, alterTableQuery.isRevert());
                  if (sqls != null) {
                     preExecuteSQLs.addAll(sqls);
                  }
               }

               if (DataTypeUtil.isUDT(newDataType)) {
                  List<String> sqls = DataTypeManager.getDataTypeDefinition(newDataType)
                     .getDTSQLGenerator(database)
                     .getSQLForPreExecuteModifyColumn(oldColDef, newColDef, alterTableQuery.isRevert());
                  if (sqls != null) {
                     preExecuteSQLs.addAll(sqls);
                  }
               }
            }
         }

         for (String sql : preExecuteSQLs) {
            relapi.execute(sql);
         }

         if (alterTableQuery.isExecutable() && !isTemplate) {
            relapi.alterTable(alterTableQuery);
         }

         for (AlterOperation aox : alterTableQuery.getAlterOperations()) {
            if (aox.getOperationType() == 2) {
               ColumnDefinition cd = (ColumnDefinition)aox.getAlterObject();
               String newDataTypex = cd.getDataType();
               ColumnDefinition oldCD = tableDefinition.getColumnDefinitionByName(cd.getColumnName());
               String oldDataTypex = oldCD.getDataType();
               String databasex = RelationalAPI.getInstance().getDBAdapter().getDBType();
               String tableNamexx = alterTableQuery.getTableName();
               if (DataTypeManager.isDataTypeSupported(oldDataTypex) && DataTypeManager.getDataTypeDefinition(oldDataTypex).getMeta() != null) {
                  List<String> sqls = DataTypeManager.getDataTypeDefinition(oldDataTypex)
                     .getDTSQLGenerator(databasex)
                     .getSQLForPostExecuteModifyColumn(oldCD, cd, alterTableQuery.isRevert());
                  if (sqls != null) {
                     postExecuteSQLs.addAll(sqls);
                  }
               }

               if (DataTypeManager.isDataTypeSupported(newDataTypex) && DataTypeManager.getDataTypeDefinition(newDataTypex).getMeta() != null) {
                  List<String> sqls = DataTypeManager.getDataTypeDefinition(newDataTypex)
                     .getDTSQLGenerator(databasex)
                     .getSQLForPostExecuteModifyColumn(oldCD, cd, alterTableQuery.isRevert());
                  if (sqls != null) {
                     postExecuteSQLs.addAll(sqls);
                  }
               }
            }
         }

         for (String sql : postExecuteSQLs) {
            relapi.execute(sql);
         }

         alterDO = SchemaBrowserUtil.alterTableDefinition(alterTableQuery);
         if (!alterDO.isEmpty()) {
            getTransactionManager().begin();

            try {
               fillGeneratedValues(alterDO);
               OUT.log(Level.FINE, "alterDO :: {0}", alterDO);
               DataObject upData = update(alterDO, false);
               MetaDataUtil.alterTableDefinition(alterTableQuery);
               getTransactionManager().commit();
            } catch (Exception var27) {
               getTransactionManager().rollback();
               throw var27;
            }
         } else {
            OUT.log(
               Level.SEVERE,
               "MetaData Information not found in the DB, hence this change [{0}] in the MetaData will not reflect in next startup, unless the respective data-dictionary.xml is changed accordingly.",
               alterTableQuery
            );
            MetaDataUtil.alterTableDefinition(alterTableQuery);
         }

         for (AlterOperation aoxx : alterTableQuery.getAlterOperations()) {
            if (aoxx.getOperationType() == 1) {
               ColumnDefinition cdx = (ColumnDefinition)aoxx.getAlterObject();
               if (cdx.getDataType().equals("BIGINT") || cdx.getDataType().equals("INTEGER")) {
                  UniqueValueGeneration uvg = cdx.getUniqueValueGeneration();
                  if (uvg != null) {
                     Object maxVal = getMaxValue(alterTableQuery.getTableName(), cdx.getColumnName());
                     if (maxVal != null && Long.parseLong(maxVal.toString()) > 0L) {
                        long currentSize;
                        if (uvg.getGeneratorClass() != null) {
                           currentSize = Long.parseLong(maxVal.toString());
                        } else {
                           currentSize = (Long.parseLong(maxVal.toString()) / 300L + 1L) * 300L;
                        }

                        Row row = new Row("SeqGenState");
                        row.set("SEQNAME", uvg.getGeneratorName());
                        row.set("CURRENTBATCHEND", currentSize);
                        DataObject dobj = new WritableDataObject();
                        dobj.addRow(row);
                        add(dobj);
                     }
                  }
               }
            } else if (aoxx.getOperationType() == 19) {
               ColumnDefinition cdx = (ColumnDefinition)aoxx.getAlterObject();
               if (cdx.getDefaultValue() != null) {
                  UpdateQuery uq = new UpdateQueryImpl(cdx.getTableName());
                  uq.setUpdateColumn(cdx.getColumnName(), cdx.getDefaultValue());
                  update(uq);
               }
            }
         }
      } catch (RuntimeException var29) {
         throw var29;
      } catch (DataAccessException var30) {
         throw var30;
      } catch (Exception var31) {
         throw new DataAccessException(var31.getMessage(), var31);
      } finally {
         if (oldTransac1 != null) {
            OUT.log(Level.FINEST, "Resuming the suspended Transaction {0}", oldTransac1);
         }

         resumeTransaction(oldTransac1);
      }

      notifyAllListeners(2, alterTableQuery);
   }

   private static Object getMaxValue(String tabName, String colName) throws SQLException, QueryConstructionException {
      RelationalAPI relapi = RelationalAPI.getInstance();
      Table table = Table.getTable(tabName);
      SelectQuery sq = new SelectQueryImpl(table);
      sq.addSelectColumn(Column.getColumn(table.getTableName(), colName).maximum());
      Connection c = null;
      DataSet ds = null;
      Object maxVal = null;

      try {
         c = relapi.getConnection();
         ds = relapi.executeQuery(sq, c);

         while (ds.next()) {
            maxVal = ds.getValue(1);
         }
      } finally {
         safeClose(ds);
         safeClose(c);
      }

      return maxVal;
   }

   public static void dropTable(String tableName) throws DataAccessException, SQLException {
      dropTable(tableName, true);
   }

   static void dropTable(String tableName, boolean validate) throws DataAccessException, SQLException {
      TableDefinition td = _getTableDefinitionByName(tableName);
      if (td.isTemplate() && !tableName.equals(td.getTableName())) {
         throw new UnsupportedOperationException("Not Applicable.[" + tableName + "] is a template-instance");
      } else {
         if (validate) {
            List slaveTables = null;

            try {
               slaveTables = getAllSlaveTables(tableName);
               if (slaveTables != null && slaveTables.size() > 0) {
                  throw new DataAccessException(
                     "This table [" + tableName + "] cannot be dropped because it has these " + slaveTables + " tables dependent on it."
                  );
               }

               if (PersonalityConfigurationUtil.isPartOfPersonality(tableName)) {
                  throw new DataAccessException("This table [" + tableName + "] cannot be dropped, since it participates in some personalities");
               }
            } catch (MetaDataException var20) {
               throw new DataAccessException(var20.getMessage(), var20);
            }
         }

         if (td.isTemplate()) {
            try {
               TemplateMetaHandler templateMeta = MetaDataUtil.getTemplateHandler(td.getModuleName());
               templateMeta.removeTemplate(tableName);
            } catch (MetaDataException var19) {
               throw new DataAccessException(var19.getMessage(), var19);
            }
         }

         Transaction oldTransaction = null;

         try {
            oldTransaction = suspendTransaction();
            getTransactionManager().begin();

            try {
               Long tableId = MetaDataUtil.getTableDefinitionByName(tableName).getTableID();
               Criteria criteria;
               if (tableId != null) {
                  criteria = new Criteria(Column.getColumn("TableDetails", "TABLE_ID"), tableId, 0);
               } else {
                  criteria = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0);
               }

               delete("TableDetails", criteria, false);
               if (!td.isTemplate()) {
                  RelationalAPI.getInstance().dropTable(tableName, false, null);
               }

               getTransactionManager().commit();
            } catch (Exception var21) {
               getTransactionManager().rollback();
               throw var21;
            }
         } catch (SQLException var22) {
            throw var22;
         } catch (RuntimeException var23) {
            throw var23;
         } catch (DataAccessException var24) {
            throw var24;
         } catch (Exception var25) {
            throw new DataAccessException(var25.getMessage(), var25);
         } finally {
            if (oldTransaction != null) {
               OUT.log(Level.FINEST, "Resuming the suspended Transaction {0}", oldTransaction);
            }

            resumeTransaction(oldTransaction);
         }

         try {
            SequenceGeneratorRepository.removeGeneratorValues(td);
            MetaDataUtil.removeTableDefinition(tableName);
         } catch (PersistenceException var17) {
            throw new DataAccessException(var17.getMessage(), var17);
         } catch (MetaDataException var18) {
            throw new DataAccessException(var18.getMessage(), var18);
         }

         notifyAllListeners(3, td);
      }
   }

   private static long[] getFirstRowFromDB(String tableName, String columnName) throws SQLException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.addSelectColumn(Column.getColumn(null, "*").count());
      if (columnName != null) {
         sq.addSelectColumn(Column.getColumn(tableName, columnName).distinct().count());
         sq.addSelectColumn(Column.getColumn(tableName, columnName).count());
      }

      RelationalAPI relAPI = RelationalAPI.getInstance();
      Connection connection = null;
      DataSet ds = null;

      long[] var15;
      try {
         connection = relAPI.getConnection();

         try {
            ds = relAPI.executeQuery(sq, connection);
         } catch (QueryConstructionException var13) {
            throw new SQLException(var13.getMessage());
         }

         int size = ds.getColumnCount();
         long[] returnObject = new long[size];
         ds.next();

         for (int i = 1; i <= size; i++) {
            Object val = ds.getValue(i);
            OUT.log(Level.FINEST, "Val :: " + val);
            OUT.log(Level.FINEST, "Instance of :: " + val.getClass().getName());
            returnObject[i - 1] = val != null ? ((Integer)val).longValue() : 0L;
         }

         var15 = returnObject;
      } finally {
         safeClose(ds);
         safeClose(connection);
      }

      return var15;
   }

   private static boolean participatesInUKorFK(String tableName, String columnName) throws MetaDataException {
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
      List unqList = tableDefinition.getUniqueKeys();
      if (unqList != null) {
         for (UniqueKeyDefinition ukd : unqList) {
            Iterator colIterator = ukd.getColumns().iterator();

            while (colIterator.hasNext()) {
               if (((String)colIterator.next()).equals(columnName)) {
                  return true;
               }
            }
         }
      }

      List fkList = tableDefinition.getForeignKeyList();
      if (fkList != null) {
         for (ForeignKeyDefinition fkd : fkList) {
            for (ForeignKeyColumnDefinition fkcd : fkd.getForeignKeyColumns()) {
               if (fkcd.getLocalColumnDefinition().getColumnName().equals(columnName)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static void registerForMetaDataChanges(MetaDataChangeListener listener) {
      listenerList.add(listener);
   }

   public static void unRegisterMetaDataChanges(MetaDataChangeListener listener) {
      listenerList.remove(listener);
   }

   private static void notifyAllListeners(int operationType, Object notifyObject) {
      Iterator iterator = listenerList.iterator();
      MetaDataChangeEvent event = new MetaDataChangeEvent(notifyObject, operationType);

      while (iterator.hasNext()) {
         try {
            MetaDataChangeListener listener = (MetaDataChangeListener)iterator.next();
            listener.metaDataChanged(event);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      }
   }

   private static void preNotifyAllListeners(int operationType, Object notifyObject) {
      Iterator iterator = listenerList.iterator();
      MetaDataPreChangeEvent preEvent = new MetaDataPreChangeEvent(notifyObject, operationType);

      while (iterator.hasNext()) {
         try {
            MetaDataChangeListener listener = (MetaDataChangeListener)iterator.next();
            listener.preMetaDataChange(preEvent);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      }
   }

   private static Transaction suspendTransaction() throws DataAccessException {
      try {
         Transaction tx = tm.getTransaction();
         return tm.suspend();
      } catch (Exception var1) {
         OUT.log(Level.WARNING, var1.getMessage(), (Throwable)var1);
         throw new DataAccessException(var1.getMessage());
      }
   }

   private static void resumeTransaction(Transaction oldTransaction) throws DataAccessException {
      if (oldTransaction != null) {
         try {
            tm.resume(oldTransaction);
         } catch (Exception var2) {
            OUT.log(Level.WARNING, var2.getMessage(), (Throwable)var2);
            throw new DataAccessException(var2.getMessage());
         }
      }
   }

   private static TableDefinition _getTableDefinitionByName(String tableName) {
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var3) {
         throw new RuntimeException(var3);
      }

      if (td == null) {
         throw new IllegalArgumentException("The specified table [" + tableName + "] doesn't exists");
      } else {
         return td;
      }
   }

   public static void createTableInstance(String templateTableName, String instanceId, String createTableOptions) throws DataAccessException, SQLException {
      try {
         TableDefinition template_td = _getTableDefinitionByName(templateTableName);
         TableDefinition new_td = TemplateUtil.createTableDefnForTemplateInstance(template_td, instanceId);
         invokeCallbackHandlersFor(templateTableName, new_td);
         RelationalAPI.getInstance().createTable(new_td, createTableOptions, null);
         MetaDataUtil.addTemplateInstance(templateTableName, instanceId);
      } catch (SQLException var5) {
         throw var5;
      } catch (Exception var6) {
         throw new DataAccessException(var6.getMessage(), var6);
      }

      notifyAllListeners(6, new Object[]{templateTableName, instanceId});
   }

   public static void dropTableInstance(String templateTableName, String instanceId) throws DataAccessException, SQLException {
      TableDefinition td = _getTableDefinitionByName(templateTableName);

      try {
         if (!td.isTemplate()) {
            throw new IllegalArgumentException("Specified table [" + templateTableName + "] is NOT a template-table");
         }

         String tableName = TemplateUtil.getTableName(templateTableName, instanceId);
         RelationalAPI.getInstance().dropTable(tableName, false, null);
         MetaDataUtil.removeTemplateInstance(templateTableName, instanceId);
      } catch (MetaDataException var5) {
         throw new DataAccessException(var5.getMessage(), var5);
      }

      try {
         SequenceGeneratorRepository.removeGeneratorValues(td, instanceId);
      } catch (PersistenceException var4) {
         throw new DataAccessException(var4.getMessage(), var4);
      }

      notifyAllListeners(7, new Object[]{templateTableName, instanceId});
   }

   public static void addDataType(DataTypeDefinition udtDefinition) throws DataAccessException {
      try {
         if (!udtDefinition.isValidated()) {
            udtDefinition.validate();
         }

         DataTypeManager.addDataType(udtDefinition.getDataType(), udtDefinition);
      } catch (IOException var2) {
         throw new DataAccessException(var2.getMessage(), var2);
      }
   }

   /** @deprecated */
   public static void loadErrorCodes(URL errorCodesURL) throws DataAccessException {
      try {
         PersistenceInitializer.loadErrorCodes(new File(errorCodesURL.toURI()).getAbsolutePath());
      } catch (URISyntaxException var2) {
         var2.printStackTrace();
      }
   }

   private static void initializeMigrationCallbackHandlerMap() throws RuntimeException {
      isCallbackHandlersEnabled = Configuration.getBoolean("enable.callbackhandlers");
      if (isCallbackHandlersEnabled) {
         Properties cbhClassNameVsTbNames = new Properties();
         InputStream fis = null;

         try {
            fis = new FileInputStream(new File(Configuration.getString("app.home") + "/conf/callback_handlers.props"));
            cbhClassNameVsTbNames.load(fis);

            for (String className : cbhClassNameVsTbNames.keySet()) {
               MigrationCallbackHandler mcbh = (MigrationCallbackHandler)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
               List<String> tbNames = new ArrayList<>();
               String tableNameStr = cbhClassNameVsTbNames.getProperty(className);
               tableNameStr = tableNameStr.replaceAll(" ", "");
               String[] tableNames = tableNameStr.split(",");

               for (String tableName : tableNames) {
                  if (tbNameVsCBH.containsKey(tableName)) {
                     throw new IllegalArgumentException(
                        "One table can have only one Callback Handler, but tableName :: [" + tableName + "]  is having more than one."
                     );
                  }

                  tbNameVsCBH.put(tableName, mcbh);
                  tbNames.add(tableName);
               }
            }
         } catch (Exception var19) {
            throw new RuntimeException(var19);
         } finally {
            if (fis != null) {
               try {
                  fis.close();
               } catch (Exception var18) {
                  OUT.log(Level.WARNING, var18.getMessage(), (Throwable)var18);
               }
            }
         }
      }
   }

   private static void invokeCallbackHandlersFor(UpdateQuery updateQuery, String tableName) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null && tbNameVsCBH.get(tableName) != null) {
         invokeCBH.set(Boolean.FALSE);

         try {
            tbNameVsCBH.get(tableName).handleMigrationForUpdate(updateQuery);
         } finally {
            invokeCBH.set(null);
         }
      }
   }

   private static void invokeCallbackHandlersFor(DeleteQuery deleteQuery, String tableName) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null && tbNameVsCBH.get(tableName) != null) {
         invokeCBH.set(Boolean.FALSE);

         try {
            tbNameVsCBH.get(tableName).handleMigrationForDelete(deleteQuery);
         } finally {
            invokeCBH.set(null);
         }
      }
   }

   private static void invokeCallbackHandlersFor(Criteria criteria, String tableName) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null && tbNameVsCBH.get(tableName) != null) {
         invokeCBH.set(Boolean.FALSE);

         try {
            tbNameVsCBH.get(tableName).handleMigrationForDelete(criteria);
         } finally {
            invokeCBH.set(null);
         }
      }
   }

   private static void invokeCallbackHandlersFor(DataObject data) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null) {
         List<String> tableNames = data.getTableNames();
         Map<MigrationCallbackHandler, List<String>> map = new HashMap<>();

         for (String tableName : tableNames) {
            MigrationCallbackHandler mcbh = tbNameVsCBH.get(tableName);
            if (mcbh != null) {
               List<String> tbNames = map.get(mcbh);
               if (tbNames == null) {
                  tbNames = new ArrayList<>();
                  map.put(mcbh, tbNames);
               }

               tbNames.add(tableName);
            }
         }

         if (map.size() != 0) {
            invokeCBH.set(Boolean.FALSE);

            try {
               for (MigrationCallbackHandler mcbh : map.keySet()) {
                  mcbh.handleMigration(data, map.get(mcbh));
               }
            } finally {
               invokeCBH.set(null);
            }
         }
      }
   }

   private static void invokeCallbackHandlersFor(InsertQueryImpl insertQuery) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null) {
         String tableName = insertQuery.getTableName();
         MigrationCallbackHandler mcbh = tbNameVsCBH.get(tableName);
         if (mcbh != null) {
            invokeCBH.set(Boolean.FALSE);

            try {
               throw new DataAccessException("Migration call back handlers is not yet supported for InsertQuery.");
            } finally {
               invokeCBH.set(null);
            }
         }
      }
   }

   private static void invokeCallbackHandlersFor(String templateTableName, TableDefinition templateInstanceTD) throws DataAccessException {
      if (isCallbackHandlersEnabled && invokeCBH.get() == null && tbNameVsCBH.get(templateTableName) != null) {
         invokeCBH.set(Boolean.FALSE);

         try {
            tbNameVsCBH.get(templateTableName).handleMigrationForTemplateInstanceCreation(templateTableName, templateInstanceTD);
         } finally {
            invokeCBH.set(null);
         }
      }
   }

   static {
      nullList.add(null);
      HashSet<String> set = new HashSet<>();
      set.add("BIGINT");
      set.add("FLOAT");
      set.add("DOUBLE");
      convertableDataTypes.put("INTEGER", set);
      set = new HashSet<>();
      set.add("DOUBLE");
      convertableDataTypes.put("BIGINT", set);
      convertableDataTypes.put("FLOAT", set);
      set = new HashSet<>();
      set.add("VARBINARY");
      set.add("BLOB");
      set.add("NCHAR");
      convertableDataTypes.put("CHAR", set);
      set = new HashSet<>();
      set.add("BLOB");
      convertableDataTypes.put("VARBINARY", set);
      set = new HashSet<>();
      set.add("DATETIME");
      set.add("TIMESTAMP");
      convertableDataTypes.put("DATE", set);
      set = new HashSet<>();
      set.add("TIMESTAMP");
      convertableDataTypes.put("DATETIME", set);
      set = new HashSet<>();
      set.add("DATETIME");
      convertableDataTypes.put("TIMESTAMP", set);
   }
}
