package com.adventnet.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.internal.Operation;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DeleteUtil {
   private static final String CLASS_NAME = DeleteUtil.class.getName();
   private static RelationalAPI relAPI = RelationalAPI.getInstance();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private static Logger err = Logger.getLogger(CLASS_NAME);
   private static Properties operationHandlerProps = PersistenceInitializer.getConfigurationProps("OperationHandler");
   private static ThreadLocal readOnly = new ThreadLocal();
   private static ThreadLocal bdfkStack = new ThreadLocal();

   public static OperationInfo getDeleteInfo(String tableName, Criteria criteria, boolean fetchSlaves) throws DataAccessException {
      readOnly.set(Boolean.TRUE);
      deleteData(tableName, criteria, fetchSlaves);
      WritableDataObject wdo = (WritableDataObject)Operation.getDataObject();
      if (wdo != null) {
         wdo.cleanupOnDeleteCascadeOperations();
      }

      OperationInfo delInfo = Operation.getOperationInfo();
      readOnly.set(null);
      Operation.clearPKs();
      return delInfo;
   }

   public static OperationInfo getDeleteInfo(DeleteQuery query, boolean fetchSlaves) throws DataAccessException {
      readOnly.set(Boolean.TRUE);
      deleteData(query, fetchSlaves);
      WritableDataObject wdo = (WritableDataObject)Operation.getDataObject();
      if (wdo != null) {
         wdo.cleanupOnDeleteCascadeOperations();
      }

      OperationInfo delInfo = Operation.getOperationInfo();
      readOnly.set(null);
      Operation.clearPKs();
      return delInfo;
   }

   public static OperationInfo getDeleteInfo(String tableName, Criteria criteria) throws DataAccessException {
      return getDeleteInfo(tableName, criteria, true);
   }

   public static OperationInfo getDeleteInfo(DeleteQuery query) throws DataAccessException {
      return getDeleteInfo(query, true);
   }

   private static void delete(String tableName, Criteria criteria) throws DataAccessException {
   }

   private static void checkForSystemTable(TableDefinition tabDef) throws DataAccessException {
      if (tabDef.isSystem()) {
         throw new DataAccessException("Data cannot be added/upated/deleted in system Table : " + tabDef.getTableName());
      }
   }

   static void delete(String tableName, Criteria criteria, boolean checkSystem) throws DataAccessException {
      OUT.entering(CLASS_NAME, "delete", new Object[]{tableName, criteria});

      do {
         TableDefinition td = null;

         try {
            td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (td == null) {
               throw new DataAccessException("No table exists with name " + tableName);
            }
         } catch (MetaDataException var5) {
            throw new DataAccessException(var5.getMessage(), var5);
         }

         if (checkSystem) {
            checkForSystemTable(td);
         }

         if (td.hasBDFK() || td.hasBDFKImpact() || PersonalityConfigurationUtil.isPartOfIndexedPersonality(tableName)) {
            deleteData(tableName, criteria, true);
         }

         executeDelete(tableName, criteria);
         criteria = null;

         while (criteria == null && !isBdfkStackEmpty()) {
            HashMap map = popBdfkStack();
            criteria = getCondition(map);
         }

         if (criteria != null) {
            tableName = getTableName(criteria);
         }
      } while (criteria != null);

      OUT.exiting(CLASS_NAME, "delete");
   }

   static int delete(DeleteQuery query, boolean checkSystem) throws DataAccessException {
      int noOfRowsDeleted = 0;
      String tableName = query.getTableName();
      Criteria criteria = query.getCriteria();
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var7) {
         throw new DataAccessException(var7.getMessage(), var7);
      }

      if (checkSystem) {
         checkForSystemTable(td);
      }

      if (td.hasBDFK() || td.hasBDFKImpact()) {
         deleteData(query, true);
      }

      noOfRowsDeleted = executeDelete(query);
      criteria = null;

      while (criteria == null && !isBdfkStackEmpty()) {
         HashMap map = popBdfkStack();
         criteria = getCondition(map);
      }

      if (criteria != null) {
         tableName = getTableName(criteria);
         delete(tableName, criteria, checkSystem);
      }

      OUT.exiting(CLASS_NAME, "delete");
      return noOfRowsDeleted;
   }

   private static Stack getBdfkStack() {
      return (Stack)bdfkStack.get();
   }

   public static boolean isBdfkStackEmpty() {
      return getBdfkStack() == null || getBdfkStack().empty();
   }

   public static void setBdfkStack(Stack stack) {
      bdfkStack.set(stack);
   }

   public static HashMap popBdfkStack() {
      return (HashMap)getBdfkStack().pop();
   }

   private static void pushBdfkStack(HashMap map) {
      getBdfkStack().push(map);
   }

   public static Criteria getCondition(HashMap map) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getCondition", map);

      try {
         ForeignKeyDefinition fk = (ForeignKeyDefinition)map.get("ForeignKeyDefinition");
         String slaveTableName = fk.getSlaveTableName();
         Table slaveTable = Table.getTable(slaveTableName);
         SelectQuery query = new SelectQueryImpl(slaveTable);
         Column column = Column.getColumn(null, "*");
         query.addSelectColumn(column.count());
         String masterTableName = fk.getMasterTableName();
         TableDefinition masterTableDef = MetaDataUtil.getTableDefinitionByName(masterTableName);
         List fkCols = fk.getForeignKeyColumns();
         int colCount = fkCols.size();
         int[] masterColPositions = new int[colCount];
         Column[] masterCols = new Column[colCount];
         List<String> columnNames = masterTableDef.getColumnNames();
         String[] baseTableColumns = new String[colCount];
         String[] referencedTableColumns = new String[colCount];

         for (int i = 0; i < colCount; i++) {
            ForeignKeyColumnDefinition fkCol = (ForeignKeyColumnDefinition)fkCols.get(i);
            String masterColumnName = fkCol.getReferencedColumnDefinition().getColumnName();
            masterColPositions[i] = columnNames.indexOf(masterColumnName);
            masterCols[i] = Column.getColumn(masterTableName, masterColumnName);
            baseTableColumns[i] = fkCol.getLocalColumnDefinition().getColumnName();
            referencedTableColumns[i] = masterColumnName;
         }

         Join join = new Join(slaveTableName, masterTableName, baseTableColumns, referencedTableColumns, 2);
         query.addJoin(join);
         ArrayList candidateRows = (ArrayList)map.get("CandidateRows");
         int rowSize = candidateRows.size();
         List pkColumns = masterTableDef.getPrimaryKey().getColumnList();
         Object[] values = new Object[rowSize];
         Criteria returnedCriteria = null;
         ArrayList addedCriteria = new ArrayList();

         for (int i = 0; i < rowSize; i++) {
            Row row = (Row)candidateRows.get(i);
            Criteria criteria = getOneCriteria(row, masterColPositions, masterCols);
            query.setCriteria(criteria);
            OUT.log(Level.FINEST, "SQL formed to fetch the slave table rows is:{0}", query);
            Connection conn = null;
            DataSet ds = null;

            try {
               conn = relAPI.getConnection();
               ds = relAPI.executeQuery(query, conn);
               ds.next();
               if ((Integer)ds.getValue(1) == 0) {
                  OUT.log(Level.FINEST, "No Rows found from the slave table {0}.", slaveTableName);
                  int pkColCount = pkColumns.size();
                  Criteria rowcriteria = null;

                  for (int j = 0; j < pkColCount; j++) {
                     String pkColumnName = (String)pkColumns.get(j);
                     Object pkColumnValue = row.get(pkColumnName);
                     if (rowcriteria == null) {
                        rowcriteria = new Criteria(Column.getColumn(masterTableName, pkColumnName), pkColumnValue, 0);
                     } else {
                        rowcriteria = rowcriteria.and(new Criteria(Column.getColumn(masterTableName, pkColumnName), pkColumnValue, 0));
                     }
                  }

                  OUT.log(Level.FINEST, "Criteria formed for the row {0} is {1}.", new Object[]{row, rowcriteria});
                  if (!addedCriteria.contains(rowcriteria)) {
                     if (pkColumns.size() == 1) {
                        values[i] = rowcriteria.getValue();
                     } else if (returnedCriteria == null) {
                        returnedCriteria = rowcriteria;
                     } else {
                        returnedCriteria = returnedCriteria.or(rowcriteria);
                     }

                     addedCriteria.add(rowcriteria);
                  }
               }

               if (pkColumns.size() == 1) {
                  returnedCriteria = new Criteria(Column.getColumn(masterTableName, (String)pkColumns.get(0)), values, 8);
               }
            } catch (QueryConstructionException var37) {
               String message = "QueryConstructionException occured while constructing SQL to retrieve rows.";
               err.log(Level.FINE, message, (Throwable)var37);
               err.log(Level.FINE, "SelectQuery being used, when the exception was thrown, is {0}", query);
               throw new DataAccessException(message, var37);
            } catch (SQLException var38) {
               String messagex = "SQLException occured while retrieving candidate rows from the master table " + masterTableName;
               err.log(Level.FINE, messagex, (Throwable)var38);
               err.log(Level.FINE, "SelectQuery being executed, when the exception was thrown, is {0}", query);
               throw new DataAccessException(messagex, var38);
            } finally {
               safeClose(ds);
               safeClose(conn);
            }
         }

         OUT.exiting(CLASS_NAME, "getCondition", returnedCriteria);
         return returnedCriteria;
      } catch (MetaDataException var40) {
         throw new DataAccessException(var40);
      }
   }

   private static void deleteData(String tableName, Criteria criteria, boolean fetchSlaves) throws DataAccessException {
      OUT.entering(CLASS_NAME, "deleteData", new Object[]{tableName, criteria});
      if (readOnly.get() != null) {
         Operation.addDeleteCriteria(criteria);
      }

      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.setCriteria(criteria);
      fetchRows(sq, tableName, null, 1, fetchSlaves);
      OUT.log(Level.FINEST, "Completed deleteData for the table {0} and the criteria {1}.", new Object[]{tableName, criteria});
      OUT.exiting(CLASS_NAME, "deleteData");
   }

   private static void deleteData(DeleteQuery query, boolean fetchSlaves) throws DataAccessException {
      OUT.entering(CLASS_NAME, "deleteData by query", query);
      String tableName = query.getTableName();
      Criteria criteria = query.getCriteria();
      List sortColumns = query.getSortColumns();
      List<Join> joins = query.getJoins();
      int limit = query.getLimit();
      if (readOnly.get() != null) {
         Operation.addDeleteQuery(query);
      }

      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.setCriteria(criteria);

      for (Join join : joins) {
         sq.addJoin(join);
      }

      if (limit > 0) {
         String dbName = PersistenceInitializer.getConfigurationValue("DBName");
         Range range = new Range(1, limit);
         sq.setRange(range);
         if (!sortColumns.isEmpty()) {
            sq.addSortColumns(sortColumns);
         } else if (dbName != null && dbName.equals("mssql")) {
            throw new DataAccessException("In mssql, Cannot construct range query without 'ORDER BY' clause");
         }
      }

      fetchRows(sq, tableName, null, 1, fetchSlaves);
      OUT.log(Level.FINEST, "Completed deleteData for the Query {0}.", query);
      OUT.exiting(CLASS_NAME, "deleteData by query");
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
      } else if (criteria.getColumn() instanceof com.adventnet.ds.query.Operation) {
         com.adventnet.ds.query.Operation oper = (com.adventnet.ds.query.Operation)criteria.getColumn();
         Object obj = oper.getLHSArgument();

         Column col;
         for (col = null; obj != null; obj = oper.getLHSArgument()) {
            if (!(obj instanceof Operation)) {
               col = (Column)obj;
               break;
            }
         }

         if (oper.getRHSArgument() instanceof Column) {
            col = (Column)oper.getRHSArgument();
         }

         return col.getTableAlias();
      }

      return criteria.getColumn().getTableAlias();
   }

   public static void executeDelete(String tableName, Criteria criteria) throws DataAccessException {
      Connection conn = null;
      String deleteSQL = null;
      List<String> tables = new ArrayList<>(1);
      tables.add(tableName);

      try {
         if (criteria != null) {
            List<Table> tableList = new ArrayList<>();
            tableList.add(Table.getTable(tableName));
            QueryUtil.setTypeForCriteria(criteria, tableList);
         }

         conn = relAPI.getConnection();
         PersistenceUtil.handlePreExec(tables, conn, null);
         relAPI.executeDelete(tableName, criteria, conn);
      } catch (QueryConstructionException var14) {
         err.log(
            Level.FINE,
            "QueryConstructionException occured, while constructing SQL to delete rows from table {0}. Criteria being used is {1}",
            new Object[]{tableName, criteria}
         );
         err.log(Level.FINE, "QueryConstructionException is thrown", (Throwable)var14);
         throw new DataAccessException("QueryConstructionException is thrown, while generating delete SQL", var14);
      } catch (SQLException var15) {
         SQLException sqle = var15;
         String message = "Exception occured while executing SQL to delete rows";
         err.log(Level.FINE, "{0}. SQL executed: {1} ", new Object[]{message, deleteSQL});
         err.log(Level.FINE, "", (Throwable)var15);

         try {
            if (TableArchiverUtil.isArchiveEnabled()) {
               relAPI.getArchiveAdapter().restoreUnArchivedInvisibleTable(tableName, conn, sqle);
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }

         throw new DataAccessException(message, var15);
      } finally {
         if (conn != null) {
            PersistenceUtil.handlePostExec(tables, conn, null);
         }

         safeClose(conn);
      }
   }

   public static int executeDelete(DeleteQuery query) throws DataAccessException {
      Connection conn = null;
      String deleteSQL = null;
      PreparedStatement pstmt = null;
      List<String> tables = new ArrayList<>(1);
      tables.add(query.getTableName());

      int sqle;
      try {
         conn = relAPI.getConnection();
         PersistenceUtil.handlePreExec(tables, conn, null);
         deleteSQL = relAPI.getDeleteSQL(query);
         OUT.log(Level.FINEST, "Executing delete SQL: {0}", deleteSQL);
         pstmt = conn.prepareStatement(deleteSQL);
         sqle = relAPI.executeUpdate(pstmt);
      } catch (QueryConstructionException var11) {
         err.log(Level.FINE, "QueryConstructionException is thrown", (Throwable)var11);
         throw new DataAccessException("QueryConstructionException while generating delete SQL ::" + var11.getMessage(), var11);
      } catch (SQLException var12) {
         String message = "Exception occured while executing SQL to delete rows";
         err.log(Level.FINE, "{0}. SQL executed: {1} ", new Object[]{message, deleteSQL});
         err.log(Level.FINE, "", (Throwable)var12);
         throw new DataAccessException(message, var12);
      } finally {
         safeClose(pstmt);
         if (conn != null) {
            PersistenceUtil.handlePostExec(tables, conn, null);
         }

         safeClose(conn);
      }

      return sqle;
   }

   private static void fetchRows(SelectQuery sq, String tableAlias, String[] fkCols, int foreignKeyConstraint, boolean fetchSlaves) throws DataAccessException {
      int maxRowsPerTable = Integer.parseInt(operationHandlerProps.getProperty("max-rows-per-table", "50"));
      Range range = new Range(0, maxRowsPerTable + 1);
      sq.setRange(range);
      if (sq.getSortColumns().isEmpty()) {
         try {
            String tableName = sq.getTableNameForTableAlias(tableAlias);
            List<String> pkColumns = MetaDataUtil.getTableDefinitionByName(tableName).getPrimaryKey().getColumnList();
            List<SortColumn> sortColumns = new ArrayList<>();
            pkColumns.forEach(pkColumnName -> {
               sortColumns.add(new SortColumn(tableAlias, pkColumnName, true));
            });
            sq.addSortColumns(sortColumns);
         } catch (Exception var18) {
            OUT.log(Level.INFO, "Exception while getting table definition in delete operation :: {0} ", var18.getMessage());
         }
      }

      OUT.entering(CLASS_NAME, "fetchRows", new Object[]{sq, tableAlias});
      ArrayList rowsList = new ArrayList();
      String tableName = getTableName(sq, tableAlias);

      try {
         TableDefinition tabDefn = MetaDataUtil.getTableDefinitionByName(tableName);
         sq.addSelectColumn(Column.getColumn(tableName, "*"));
         DataObject dobj = DataAccess.get(sq);
         Iterator rows = dobj.getRows(tableName);

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            if (readOnly.get() != null) {
               if (foreignKeyConstraint == 3 && fkCols != null) {
                  for (String fkCol : fkCols) {
                     Object defaultValue = tabDefn.getColumnDefinitionByName(fkCol).getDefaultValue();
                     row.set(fkCol, defaultValue);
                  }
               } else if (foreignKeyConstraint == 2 && fkCols != null) {
                  for (String fkCol : fkCols) {
                     row.set(fkCol, null);
                  }
               }

               Operation.addRow(3, row, foreignKeyConstraint);
            }

            rowsList.add(row);
         }

         if (dobj.size(tableName) <= 0) {
            OUT.log(Level.FINEST, "No rows have to be deleted from the table {0}. Returning.", tableName);
            OUT.exiting(CLASS_NAME, "fetchRows");
            return;
         }

         if (tabDefn.hasBDFK()) {
            loadCandidateMasterRows(tableName, rowsList);
         }

         if (readOnly.get() != null) {
            Operation.addSelectQuery((SelectQuery)sq.clone());
         }

         cleanUpIndex(tableName, rowsList);
         Object var28 = null;
      } catch (MetaDataException var20) {
         String message = "MetaDataException while getting information from DataDictionary";
         err.log(Level.FINE, message, (Throwable)var20);
         throw new DataAccessException(message, var20);
      }

      try {
         if (!fetchSlaves) {
            return;
         }

         List referringFKs = MetaDataUtil.getReferringForeignKeyDefinitions(tableName);
         if (referringFKs != null) {
            int size = referringFKs.size();

            for (int i = 0; i < size; i++) {
               ForeignKeyDefinition fk = (ForeignKeyDefinition)referringFKs.get(i);
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(fk.getSlaveTableName());
               if (td == null || !td.isTemplate()) {
                  fetchRowsForSlave(sq, tableAlias, fk);
               }
            }
         }
      } catch (MetaDataException var19) {
         String message = "MetaDataException while getting information from DataDictionary";
         err.log(Level.FINE, message, (Throwable)var19);
         throw new DataAccessException(message, var19);
      }

      OUT.exiting(CLASS_NAME, "fetchRows");
   }

   private static void loadCandidateMasterRows(String slaveTableName, ArrayList rows) throws DataAccessException {
      OUT.entering(CLASS_NAME, "loadCandidateMasterRows");

      try {
         TableDefinition slaveTableDef = MetaDataUtil.getTableDefinitionByName(slaveTableName);
         List fkList = slaveTableDef.getForeignKeyList();
         if (fkList == null) {
            OUT.log(Level.FINEST, "No foreign key definition for the {0} table. Skipping loadCandidateMasterRows.", slaveTableName);
            OUT.exiting(CLASS_NAME, "loadCandidateMasterRows");
            return;
         }

         List<String> columnNames = slaveTableDef.getColumnNames();
         int size = fkList.size();

         for (int i = 0; i < size; i++) {
            ForeignKeyDefinition fk = (ForeignKeyDefinition)fkList.get(i);
            if (!fk.isBidirectional()) {
               OUT.log(Level.FINEST, "The foreign key definition {0} is not defined as bi-directional. Skipping loadCandidateMasterRows.", fk.getName());
            } else {
               String masterTableName = fk.getMasterTableName();
               SelectQuery query = new SelectQueryImpl(Table.getTable(masterTableName));
               TableDefinition masterTableDef = MetaDataUtil.getTableDefinitionByName(masterTableName);
               List pkColumns = masterTableDef.getPrimaryKey().getColumnList();

               for (String pkColumnName : pkColumns) {
                  Column column = Column.getColumn(masterTableName, pkColumnName);
                  query.addSelectColumn(column);
               }

               List fkCols = fk.getForeignKeyColumns();
               int colCount = fkCols.size();
               int[] slaveColPositions = new int[colCount];
               Column[] slaveCols = new Column[colCount];
               String[] baseTableColumns = new String[colCount];
               String[] referencedTableColumns = new String[colCount];

               for (int j = 0; j < colCount; j++) {
                  ForeignKeyColumnDefinition fkCol = (ForeignKeyColumnDefinition)fkCols.get(j);
                  String slaveColumnName = fkCol.getLocalColumnDefinition().getColumnName();
                  slaveColPositions[j] = columnNames.indexOf(slaveColumnName);
                  slaveCols[j] = Column.getColumn(slaveTableName, slaveColumnName);
                  baseTableColumns[j] = fkCol.getReferencedColumnDefinition().getColumnName();
                  referencedTableColumns[j] = slaveColumnName;
               }

               Criteria criteria = getCriteria(rows, slaveColPositions, slaveCols);
               query.setCriteria(criteria);
               Join join = new Join(masterTableName, slaveTableName, baseTableColumns, referencedTableColumns, 2);
               query.addJoin(join);
               OUT.log(Level.FINEST, "SQL formed to fetch the master table candidate rows is:{0}", query);
               Connection conn = null;
               DataSet ds = null;

               try {
                  conn = relAPI.getConnection();
                  ds = relAPI.executeQuery(query, conn);
                  List<String> masterColumnNames = masterTableDef.getColumnNames();
                  int pkColCount = pkColumns.size();
                  ArrayList candidateRows = new ArrayList();

                  while (ds.next()) {
                     Row candidateRow = new Row(masterTableName);

                     for (int j = 0; j < pkColCount; j++) {
                        candidateRow.set((String)pkColumns.get(j), ds.getValue(j + 1));
                     }

                     if (!candidateRows.contains(candidateRow)) {
                        candidateRows.add(candidateRow);
                     }
                  }

                  OUT.log(Level.FINEST, "Rows retrieved from the master table {0} are {1}", new Object[]{masterTableName, candidateRows});
                  if (!candidateRows.isEmpty()) {
                     HashMap map = new HashMap();
                     map.put("ForeignKeyDefinition", fk);
                     map.put("CandidateRows", candidateRows);
                     pushBdfkStack(map);
                  }
               } catch (QueryConstructionException var42) {
                  String message = "QueryConstructionException occured while constructing SQL to retrieve rows.";
                  err.log(Level.FINE, message, (Throwable)var42);
                  err.log(Level.FINE, "SelectQuery being used, when the exception was thrown, is {0}", query);
                  throw new DataAccessException(message, var42);
               } catch (SQLException var43) {
                  String messagex = "SQLException occured while retrieving candidate rows from the master table " + masterTableName;
                  err.log(Level.FINE, messagex, (Throwable)var43);
                  err.log(Level.FINE, "SelectQuery being executed, when the exception was thrown, is {0}", query);
                  throw new DataAccessException(messagex, var43);
               } finally {
                  safeClose(ds);
                  safeClose(conn);
               }
            }
         }
      } catch (DataAccessException var45) {
         throw var45;
      } catch (Exception var46) {
         String message = "Exception while loading candidate rows of the master tables.";
         err.log(Level.FINE, message, (Throwable)var46);
         throw new DataAccessException(message, var46);
      } finally {
         OUT.exiting(CLASS_NAME, "loadCandidateMasterRows");
      }
   }

   private static List getColumnNames(String tableName) throws DataAccessException {
      List columnNames = new ArrayList();

      try {
         TableDefinition tableDefn = MetaDataUtil.getTableDefinitionByName(tableName);
         List colDefns = tableDefn.getColumnList();

         for (int i = 0; i < colDefns.size(); i++) {
            String columnName = ((ColumnDefinition)colDefns.get(i)).getColumnName();
            columnNames.add(columnName);
         }

         return columnNames;
      } catch (MetaDataException var6) {
         String message = "MetaDataException while getting information from DataDictionary";
         err.log(Level.FINE, message, (Throwable)var6);
         throw new DataAccessException(message, var6);
      }
   }

   private static void fetchRowsForSlave(SelectQuery masterSQ, String masterTableAlias, ForeignKeyDefinition fk) throws DataAccessException {
      OUT.entering(CLASS_NAME, "fetchRowsForSlave", new Object[]{masterSQ, masterTableAlias, fk.getName()});
      SelectQuery sq = (SelectQuery)masterSQ.clone();
      List oldSelectColList = sq.getSelectColumns();
      if (oldSelectColList != null) {
         for (int i = oldSelectColList.size() - 1; i >= 0; i--) {
            sq.removeSelectColumn(i);
         }
      }

      String slaveTableName = fk.getSlaveTableName();
      String slaveTableAlias = slaveTableName;
      List fkCols = fk.getForeignKeyColumns();
      int size = fkCols.size();
      String[] masterCols = new String[size];
      String[] slaveCols = new String[size];

      for (int i = 0; i < size; i++) {
         ForeignKeyColumnDefinition fkCol = (ForeignKeyColumnDefinition)fkCols.get(i);
         slaveCols[i] = fkCol.getLocalColumnDefinition().getColumnName();
         masterCols[i] = fkCol.getReferencedColumnDefinition().getColumnName();
      }

      int counter = 0;

      while (containsAlias(sq, slaveTableAlias)) {
         slaveTableAlias = "t" + ++counter;
      }

      Join join = new Join(fk.getMasterTableName(), slaveTableName, masterCols, slaveCols, masterTableAlias, slaveTableAlias, 2);
      sq.addJoin(join);
      switch (fk.getConstraints()) {
         case 1:
            fetchRows(sq, slaveTableAlias, slaveCols, 1, true);
            break;
         case 2:
            fetchRows(sq, slaveTableAlias, slaveCols, 2, true);
            break;
         case 3:
            fetchRows(sq, slaveTableAlias, slaveCols, 3, true);
      }

      OUT.exiting(CLASS_NAME, "fetchRowsForSlave");
   }

   private static boolean containsAlias(SelectQuery sq, String tableAlias) {
      List tables = sq.getTableList();

      for (int i = 0; i < tables.size(); i++) {
         Table table = (Table)tables.get(i);
         if (tableAlias.equals(table.getTableAlias())) {
            return true;
         }
      }

      return false;
   }

   private static Criteria getCriteria(List rows, int[] colPositions, Column[] critCols) {
      OUT.entering(CLASS_NAME, "getCriteria", rows);
      Criteria returnCriteria = null;
      int size = rows.size();
      int colCount = colPositions.length;
      if (colCount == 1) {
         if (size == 0) {
            return null;
         }

         Object[] values = new Object[size];

         for (int i = 0; i < size; i++) {
            Row row = (Row)rows.get(i);
            values[i] = row.getValues().get(colPositions[0]);
         }

         values = removeRedundentValues(values);
         returnCriteria = new Criteria(critCols[0], values, 8);
      } else {
         for (int i = 0; i < size; i++) {
            Row row = (Row)rows.get(i);
            Criteria oneCriteria = getOneCriteria(row, colPositions, critCols);
            if (returnCriteria == null) {
               returnCriteria = oneCriteria;
            } else {
               returnCriteria = returnCriteria.or(oneCriteria);
            }
         }
      }

      OUT.exiting(CLASS_NAME, "getCriteria", returnCriteria);
      return returnCriteria;
   }

   private static Object[] removeRedundentValues(Object[] values) {
      int length = values.length;
      HashSet set = new HashSet();

      for (int i = 0; i < length; i++) {
         set.add(values[i]);
      }

      return set.toArray();
   }

   private static Criteria getOneCriteria(Row row, int[] colPositions, Column[] columns) {
      Criteria returnCriteria = null;

      for (int i = 0; i < colPositions.length; i++) {
         List values = row.getValues();
         Object value = values.get(colPositions[i]);
         Criteria criteria = new Criteria(columns[i], value, 0);
         if (returnCriteria == null) {
            returnCriteria = criteria;
         } else {
            returnCriteria = returnCriteria.and(criteria);
         }
      }

      return returnCriteria;
   }

   private static void cleanUpIndex(String tableName, List deletedRows) throws DataAccessException {
      OUT.log(Level.FINEST, "cleanUpIndex :: tableName :: {0},   deletedRows :: {1}", new Object[]{tableName, deletedRows});
      String idxTableName = null;
      if (PersonalityConfigurationUtil.isPartOfPersonality(tableName)) {
         idxTableName = PersistenceUtil.getIndexTableName(tableName);
      }

      if (idxTableName == null) {
         OUT.log(Level.FINEST, "Table {0} is not indexed", tableName);
      } else {
         String dominantTable = PersistenceUtil.getDominantTable(tableName);
         if (tableName.equals(dominantTable)) {
            OUT.log(Level.FINEST, "Table {0} is the dominant table itself. Avoiding Index cleanup", tableName);
         } else {
            Join joinWithDominantTable = PersistenceUtil.getJoinWithDominantTable(tableName);
            String[] dominantColumns = null;
            String[] slaveColumns = null;
            if (joinWithDominantTable != null) {
               dominantColumns = PersistenceUtil.getColumns(joinWithDominantTable, true);
               slaveColumns = PersistenceUtil.getColumns(joinWithDominantTable, false);
            }

            Criteria criteria = null;
            TableDefinition td = QueryConstructor.getTableDefinition(idxTableName);
            List columnList = td.getColumnList();
            int size = columnList.size();

            for (int i = 0; i < size - 1; i++) {
               ColumnDefinition cd = (ColumnDefinition)columnList.get(i);
               String columnName = null;
               if (joinWithDominantTable == null) {
                  columnName = cd.getColumnName();
               } else {
                  String pkColumnName = cd.getColumnName();
                  int index = PersistenceUtil.indexOf(dominantColumns, pkColumnName);
                  columnName = joinWithDominantTable.getReferencedTableColumn(index);
               }

               Column column = Column.getColumn(tableName, columnName);
               Criteria oneCriteria = new Criteria(column, QueryConstants.PREPARED_STMT_CONST, 0);
               if (criteria == null) {
                  criteria = oneCriteria;
               } else {
                  criteria = criteria.and(oneCriteria);
               }
            }

            OUT.log(Level.FINEST, "Criteria formed to check if more rows present with dominant PK is {0}", criteria);
            Connection conn = null;
            PreparedStatement ps = null;
            String sqlToCheckPresence = null;
            SelectQuery sq = null;

            try {
               conn = relAPI.getConnection();
               SelectQuery var50 = new SelectQueryImpl(Table.getTable(tableName));
               Column cntColumn = Column.getColumn(null, "*").count();
               cntColumn.setColumnAlias("CNT");
               var50.addSelectColumn(cntColumn);
               var50.setCriteria(criteria);
               sqlToCheckPresence = relAPI.getSelectSQL(var50);
               OUT.log(Level.FINEST, "SQL formed to check if more rows present with dominant PK is {0}", sqlToCheckPresence);
               ps = conn.prepareStatement(sqlToCheckPresence);
               int rowCount = deletedRows.size();

               for (int i = 0; i < rowCount; i++) {
                  Row row = (Row)deletedRows.get(i);
                  DataSet ds = null;

                  try {
                     for (int j = 0; j < size - 1; j++) {
                        ColumnDefinition cdx = (ColumnDefinition)columnList.get(j);
                        String columnNamex = null;
                        if (joinWithDominantTable == null) {
                           columnNamex = cdx.getColumnName();
                        } else {
                           String pkColumnName = cdx.getColumnName();
                           int index = PersistenceUtil.indexOf(dominantColumns, pkColumnName);
                           columnNamex = joinWithDominantTable.getReferencedTableColumn(index);
                        }

                        Object value = row.get(columnNamex);
                        ps.setObject(j + 1, value);
                     }

                     ds = relAPI.executeQuery(ps, var50);
                     if (ds.next() && new Long(String.valueOf(ds.getValue(1))) > 1L) {
                        OUT.log(Level.FINEST, "More rows with dominant PK found corresponding to row {0}", row);
                     } else {
                        OUT.log(
                           Level.FINEST,
                           "No extra rows with dominant PK found corresponding to row {0}. Hence, index corresponding to this row will be deleted.",
                           row
                        );
                        Row idxRow = new Row(idxTableName);

                        for (int j = 0; j < size - 1; j++) {
                           ColumnDefinition cdx = (ColumnDefinition)columnList.get(j);
                           String columnNamex = null;
                           if (joinWithDominantTable == null) {
                              columnNamex = cdx.getColumnName();
                           } else {
                              String pkColumnName = cdx.getColumnName();
                              int index = PersistenceUtil.indexOf(dominantColumns, pkColumnName);
                              columnNamex = joinWithDominantTable.getReferencedTableColumn(index);
                           }

                           Object value = row.get(columnNamex);
                           idxRow.set(j + 1, value);
                        }

                        idxRow.set(size, tableName);
                        Criteria idxCriteria = QueryConstructor.formCriteria(idxRow);
                        if (readOnly.get() != null) {
                           Operation.addDeleteCriteria(idxCriteria);
                        } else {
                           executeDelete(idxTableName, idxCriteria);
                        }
                     }
                  } catch (SQLException var38) {
                     String message = "SQLException occured while cleaning up rows that are to be deleted from the index table " + idxTableName;
                     err.log(Level.FINER, message, (Throwable)var38);
                     err.log(Level.FINER, "SelectQuery being executed, when the exception was thrown, is {0}", sqlToCheckPresence);
                     throw new DataAccessException(message, var38);
                  } finally {
                     safeClose(ds);
                  }
               }
            } catch (SQLException var40) {
               String message = "SQLException occured while cleaning up rows that are to be deleted from the index table " + idxTableName;
               err.log(Level.FINER, message, (Throwable)var40);
               err.log(Level.FINER, "SQL being executed, when the exception was thrown, is {0}", sqlToCheckPresence);
               throw new DataAccessException(message, var40);
            } catch (QueryConstructionException var41) {
               err.log(
                  Level.FINE,
                  "QueryConstructionException occured, while constructing SQL to delete rows from index for the table {0}. Criteria being used is {1}",
                  new Object[]{tableName, criteria}
               );
               err.log(Level.FINE, "QueryConstructionException is thrown", (Throwable)var41);
               throw new DataAccessException(var41);
            } finally {
               safeClose(ps);
               safeClose(conn);
            }
         }
      }
   }

   private static String getTableName(SelectQuery sq, String tableAlias) throws DataAccessException {
      List tableList = sq.getTableList();
      int size = tableList.size();

      for (int i = 0; i < size; i++) {
         Table table = (Table)tableList.get(i);
         if (table.getTableAlias().equals(tableAlias)) {
            return table.getTableName();
         }
      }

      OUT.log(Level.FINER, "Table alias {0} is not found the in the passed SelectQuery: {1}", new Object[]{tableAlias, sq});
      throw new DataAccessException("Table alias " + tableAlias + " is not found the in the passed SelectQuery");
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
         OUT.log(Level.FINEST, "Exception occured while closing DataSet {0}", ds);
         OUT.log(Level.FINEST, "Exception Stack trace:", (Throwable)var2);
      }
   }
}
