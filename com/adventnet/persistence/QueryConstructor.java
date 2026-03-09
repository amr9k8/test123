package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.GetUtil;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryConstructor {
   private static final String CLASS_NAME = QueryConstructor.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private static List nullList = new ArrayList();
   private static QueryConstructor.MultiKeyMap personalityCache = new QueryConstructor.MultiKeyMap();

   private QueryConstructor() {
   }

   public static SelectQuery get(String tableName, Row rowInstance) throws DataAccessException {
      Criteria criteria = formCriteria(rowInstance);
      return get(tableName, criteria);
   }

   public static SelectQuery get(String tableName, List rowInstances) throws DataAccessException {
      Criteria criteria = formCriteria(rowInstances);
      return get(tableName, criteria);
   }

   public static SelectQuery get(String tableName, Criteria condition) throws DataAccessException {
      boolean[] isLeftJoins = new boolean[]{false};
      List tablesList = new ArrayList(1);
      tablesList.add(tableName);
      return get(tablesList, isLeftJoins, condition);
   }

   public static SelectQuery get(List tableNames, Row rowInstance) throws DataAccessException {
      Criteria criteria = formCriteria(rowInstance);
      return get(tableNames, criteria);
   }

   public static SelectQuery get(List tableNames, List rowInstances) throws DataAccessException {
      Criteria criteria = formCriteria(rowInstances);
      return get(tableNames, criteria);
   }

   public static SelectQuery get(List tableNames, Criteria condition) throws DataAccessException {
      boolean[] isLeftJoins = new boolean[tableNames.size()];
      Arrays.fill(isLeftJoins, false);
      return get(tableNames, isLeftJoins, condition);
   }

   public static SelectQuery get(String tableName, Row rowInstance, String... columnNames) throws DataAccessException {
      Criteria criteria = formCriteria(rowInstance);
      SelectQuery sq = get(tableName, columnNames);
      sq.setCriteria(criteria);
      return sq;
   }

   public static SelectQuery get(String tableName, Criteria criteria, String... columnNames) {
      SelectQuery sq = get(tableName, columnNames);
      sq.setCriteria(criteria);
      return sq;
   }

   public static SelectQuery get(String tableName, String... columnNames) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      if (columnNames != null && columnNames.length != 0) {
         for (String columnName : columnNames) {
            sq.addSelectColumn(Column.getColumn(tableName, columnName));
         }

         return sq;
      } else {
         throw new IllegalArgumentException("Atleast one column should be selected");
      }
   }

   public static SelectQuery getForPersonality(String personalityName, Row instance) throws DataAccessException {
      Criteria criteria = formCriteria(instance);
      return getForPersonality(personalityName, criteria);
   }

   public static SelectQuery getForPersonality(String personalityName, List instances) throws DataAccessException {
      Criteria criteria = formCriteria(instances);
      return getForPersonality(personalityName, criteria);
   }

   public static SelectQuery getForPersonality(String personalityName, Criteria criteria) throws DataAccessException {
      if (personalityName != null && !personalityName.trim().equals("")) {
         List personalities = new ArrayList();
         personalities.add(personalityName);
         return getForPersonalities(personalities, criteria);
      } else {
         throw new DataAccessException("Personality cannot be null");
      }
   }

   public static SelectQuery getForPersonalities(List personalities, Row instance) throws DataAccessException {
      Criteria criteria = formCriteria(instance);
      return getForPersonalities(personalities, criteria);
   }

   public static SelectQuery getForPersonalities(List personalities, List instances) throws DataAccessException {
      Criteria criteria = formCriteria(instances);
      return getForPersonalities(personalities, criteria);
   }

   public static SelectQuery getForPersonalities(List<String> personalities, Criteria criteria) throws DataAccessException {
      return getForPersonalities(personalities, null, criteria);
   }

   private static List<String> getTableNames(SelectQuery sq) {
      List<String> tableNames = null;
      if (sq != null) {
         tableNames = new ArrayList<>();

         for (Table table : sq.getTableList()) {
            tableNames.add(table.getTableName());
         }
      }

      return tableNames;
   }

   private static void CheckForFKConsistency(List<String> tableNames, List<String> fkNames) throws MetaDataException {
      ForeignKeyDefinition fkDef = null;

      for (int i = 0; i < fkNames.size(); i++) {
         fkDef = MetaDataUtil.getForeignKeyDefinitionByName(fkNames.get(i));
         if (!tableNames.contains(fkDef.getMasterTableName())) {
            throw new MetaDataException("No rows found for the table:: " + fkDef.getMasterTableName());
         }
      }
   }

   public static SelectQuery getCompleteQuery(Row domTbRow) throws DataAccessException {
      try {
         Column allColumns = Column.getColumn(null, "*");
         String tableName = domTbRow.getTableName();
         String domTbName = PersonalityConfigurationUtil.getDominantTable(tableName);
         SelectQuery sq = new SelectQueryImpl(Table.getTable(domTbName));
         sq.addSelectColumn(allColumns);
         List<String> consTabs = new ArrayList<>();
         new ArrayList();
         List<String> persNames = null;
         List<String> fkNames = new ArrayList<>();
         String idxTableName = domTbName + "_PIDX";
         TableDefinition idxTD = MetaDataUtil.getTableDefinitionByName(idxTableName);
         Object tableNameList;
         if (idxTD != null) {
            SelectQuery idxQry = new SelectQueryImpl(Table.getTable(idxTableName));
            idxQry.addSelectColumn(allColumns);
            List idxPkColNames = idxTD.getPrimaryKey().getColumnList();
            Criteria criteria = null;

            for (int i = 0; i < idxPkColNames.size(); i++) {
               String colName = (String)idxPkColNames.get(i);
               if (!colName.equals("TABLE_NAME")) {
                  if (criteria == null) {
                     criteria = new Criteria(Column.getColumn(idxTableName, colName), domTbRow.get(colName), 0);
                  } else {
                     criteria = criteria.and(new Criteria(Column.getColumn(idxTableName, colName), domTbRow.get(colName), 0));
                  }
               }
            }

            idxQry.setCriteria(criteria);
            DataObject idxDO = GetUtil.get(idxQry);
            List<String> persList = PersonalityConfigurationUtil.getContainedPersonalities(domTbName);
            Iterator iterator = idxDO.get(idxTableName, "TABLE_NAME");

            while (iterator.hasNext()) {
               String tbName = (String)iterator.next();
               if (!tbName.equals(domTbName)) {
                  consTabs.add(tbName);
                  String fkName = null;

                  for (String persName : persList) {
                     fkName = PersonalityConfigurationUtil.getFKsForConstituentTables(persName).get(tbName);
                     if (fkName != null) {
                        fkNames.add(fkName);
                        break;
                     }
                  }

                  if (fkName == null) {
                     throw new DataAccessException(
                        "Cannot able to resolve the ForeignKey Constraint for the tableName :: ["
                           + tbName
                           + "]. For more reference, dominantTableName ["
                           + domTbName
                           + "] and persList ::"
                           + persList
                     );
                  }
               }
            }

            tableNameList = consTabs;
            consTabs.add(domTbName);
         } else {
            persNames = PersonalityConfigurationUtil.getContainedPersonalities(domTbName);
            Iterator<String> persIterator = persNames.iterator();
            consTabs.add(domTbName);

            while (persIterator.hasNext()) {
               String persNamex = persIterator.next();
               List<String> consTbNames = PersonalityConfigurationUtil.getConstituentTables(persNamex);
               Map<String, String> fkNameMap = PersonalityConfigurationUtil.getFKsForConstituentTables(persNamex);

               for (String consTbName : consTbNames) {
                  String fkName = fkNameMap.get(consTbName);
                  if (fkName == null) {
                     throw new DataAccessException("No ForeignKey found for the table :: [" + consTbName + "]");
                  }

                  if (!consTabs.contains(consTbName)) {
                     consTabs.add(consTbName);
                     fkNames.add(fkName);
                  }
               }
            }

            tableNameList = consTabs;
         }

         CheckForFKConsistency((List<String>)tableNameList, fkNames);
         addJoinsIntoQuery(sq, fkNames);
         sq.setCriteria(formCriteria(domTbRow));
         return sq;
      } catch (MetaDataException var21) {
         OUT.severe("Exception occurred while getting complete query:: " + var21.getMessage());
         var21.printStackTrace();
         throw new DataAccessException(var21);
      }
   }

   public static void addJoinsIntoQuery(SelectQuery sq, List<String> fkNames) throws MetaDataException, DataAccessException {
      if (sq != null) {
         ForeignKeyDefinition fkDef = null;
         List<String> clonedFKNames = new ArrayList<>(fkNames);

         while (true) {
            while (true) {
               if (clonedFKNames.size() <= 0) {
                  return;
               }

               String fn = clonedFKNames.get(0);
               clonedFKNames.remove(0);

               try {
                  fkDef = MetaDataUtil.getForeignKeyDefinitionByName(fn);
                  if (containsTableName(sq.getTableList(), fkDef.getMasterTableName())) {
                     break;
                  }

                  clonedFKNames.add(fn);
               } catch (MetaDataException var10) {
                  throw new DataAccessException(var10.getMessage(), var10);
               }
            }

            List<String> slaveCols = fkDef.getFkColumns();
            List<String> masterCols = fkDef.getFkRefColumns();
            String[] masterColNames = new String[masterCols.size()];
            String[] slaveColNames = new String[slaveCols.size()];

            for (int j = 0; j < masterCols.size(); j++) {
               masterColNames[j] = masterCols.get(j);
               slaveColNames[j] = slaveCols.get(j);
            }

            sq.addJoin(new Join(fkDef.getMasterTableName(), fkDef.getSlaveTableName(), masterColNames, slaveColNames, 1));
         }
      }
   }

   private static boolean containsTableName(List<Table> tables, String tableName) {
      for (Table t : tables) {
         if (t.getTableName().equals(tableName)) {
            return true;
         }
      }

      return false;
   }

   private static SelectQuery addConstituentTablesIntoSelectQuery(SelectQuery sq, List<String> personalityNames, boolean deepRetrPersList) throws DataAccessException {
      try {
         if (personalityNames.size() == 0) {
            return sq;
         } else {
            List<String> processedTableNames = null;
            if (sq == null) {
               processedTableNames = new ArrayList<>();
               String domTbName = PersonalityConfigurationUtil.getDominantTableForPersonality(personalityNames.get(0));
               sq = new SelectQueryImpl(Table.getTable(domTbName));
               sq.addSelectColumn(Column.getColumn(domTbName, "*"));
               processedTableNames.add(domTbName);
            } else {
               processedTableNames = getTableNames(sq);
            }

            List<String> unprocessedTableNames = new ArrayList<>();
            HashMap<String, ForeignKeyDefinition> fkDefns = new HashMap<>();
            HashMap<String, Boolean> tableNameVsMandatory = new HashMap<>();

            for (String persName : personalityNames) {
               List<String> consTbNames = PersonalityConfigurationUtil.getConstituentTables(persName);
               List<String> mandatoryTbNames = PersonalityConfigurationUtil.getMandatoryConstituentTables(persName);
               Map<String, String> fkNameMap = PersonalityConfigurationUtil.getFKsForConstituentTables(persName);

               for (String consTbName : consTbNames) {
                  if (!processedTableNames.contains(consTbName) && !unprocessedTableNames.contains(consTbName)) {
                     unprocessedTableNames.add(consTbName);
                     fkDefns.put(consTbName, MetaDataUtil.getForeignKeyDefinitionByName(fkNameMap.get(consTbName)));
                     if (mandatoryTbNames.contains(consTbName)) {
                        tableNameVsMandatory.put(consTbName, Boolean.TRUE);
                     } else {
                        tableNameVsMandatory.put(consTbName, Boolean.FALSE);
                     }
                  }
               }

               int unprocessedSize = unprocessedTableNames.size();
               int previousSize = unprocessedSize + 1;

               while (unprocessedTableNames.size() > 0 && previousSize > unprocessedTableNames.size()) {
                  previousSize = unprocessedTableNames.size();

                  for (String tableName : unprocessedTableNames) {
                     ForeignKeyDefinition fkDefn = fkDefns.get(tableName);
                     if (fkDefn == null) {
                        fkDefn = getSuitableFK(processedTableNames, tableName);
                     }

                     if (fkDefn == null) {
                        throw new DataAccessException(
                           "No Join found between the tableList :: " + processedTableNames + "and the tableName :: [" + tableName + "]"
                        );
                     }

                     boolean mandatory = tableNameVsMandatory.get(tableName);
                     addJoin(sq, tableName, fkDefn, deepRetrPersList || !mandatory);
                     sq.addSelectColumn(Column.getColumn(tableName, "*"));
                     processedTableNames.add(tableName);
                  }

                  unprocessedTableNames.removeAll(processedTableNames);
               }
            }

            return sq;
         }
      } catch (MetaDataException var18) {
         throw new DataAccessException(var18.getMessage(), var18);
      }
   }

   public static SelectQuery getForPersonalities(List personalities, List nonIndexedDeepRetrievedPersonalities, Criteria criteria) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getForPersonalities", new Object[]{personalities, nonIndexedDeepRetrievedPersonalities, criteria});
      if (personalities != null && !personalities.contains(null)) {
         Set key2 = null;
         if (nonIndexedDeepRetrievedPersonalities == null) {
            key2 = Collections.EMPTY_SET;
         } else {
            if (nonIndexedDeepRetrievedPersonalities.contains(null)) {
               throw new DataAccessException("Deep Retrieved Personalities cannot contain null");
            }

            if (!personalities.containsAll(nonIndexedDeepRetrievedPersonalities)) {
               OUT.log(
                  Level.FINER,
                  "Not all the personalities requested for deep retrieval {0} are listed in the personalities {1}",
                  new Object[]{nonIndexedDeepRetrievedPersonalities, personalities}
               );
               throw new DataAccessException("Not all the personalities requested for deep retrieval are listed in the personalities");
            }

            key2 = new HashSet(nonIndexedDeepRetrievedPersonalities);
         }

         if (personalities.size() == 0) {
            throw new DataAccessException("No Such Personality Exists. The list of tables specified to form SelectQuery can not be null/empty");
         } else {
            SelectQuery selqry = null;
            if (personalities.size() == 0) {
               throw new DataAccessException("No Such Personality Exists. The list of tables specified to form SelectQuery can not be null/empty");
            } else {
               Set key1 = new HashSet(personalities);
               if (personalityCache.containsKey(key1, key2)) {
                  SelectQuery query = (SelectQuery)personalityCache.get(key1, key2);
                  selqry = (SelectQuery)query.clone();
               } else {
                  selqry = addConstituentTablesIntoSelectQuery(selqry, personalities, false);
                  if (nonIndexedDeepRetrievedPersonalities != null && nonIndexedDeepRetrievedPersonalities.size() > 0) {
                     List domTables = getDominantTables(nonIndexedDeepRetrievedPersonalities);
                     List deepRetrPers = getContainedPersonalities(domTables);
                     selqry = addConstituentTablesIntoSelectQuery(selqry, deepRetrPers, true);
                  }

                  if (selqry == null) {
                     throw new DataAccessException("No Such Personality Exists :: " + personalities);
                  }

                  personalityCache.put(key1, key2, selqry.clone());
               }

               addTables(selqry, criteria);
               selqry.setCriteria(criteria);
               return selqry;
            }
         }
      } else {
         throw new DataAccessException("Personality cannot be null or contain null");
      }
   }

   private static List getDominantTables(List persList) throws DataAccessException {
      if (persList != null && !persList.contains(null)) {
         int persListSize = persList.size();
         List domTables = new ArrayList(persListSize);

         for (int i = 0; i < persListSize; i++) {
            String persName = (String)persList.get(i);
            String dominantTable = PersonalityConfigurationUtil.getDominantTableForPersonality(persName);
            if (!domTables.contains(dominantTable)) {
               domTables.add(dominantTable);
            }
         }

         return domTables;
      } else {
         throw new DataAccessException("Personality cannot be null or contain null");
      }
   }

   private static List getContainedPersonalities(List domTableList) throws DataAccessException {
      OUT.log(Level.FINEST, "getContainedPersonalities for domTableList : {0}", domTableList);
      List containedPersonalitiesToReturn = new ArrayList();
      int domTablesSize = domTableList.size();

      for (int i = 0; i < domTablesSize; i++) {
         String domTable = (String)domTableList.get(i);
         List containedPers = PersonalityConfigurationUtil.getContainedPersonalities(domTable);
         OUT.log(Level.FINEST, "containedPers[{0}] : {1}", new Object[]{domTable, containedPers});
         int containedPersSize = containedPers.size();

         for (int j = 0; j < containedPersSize; j++) {
            String containedPersJ = (String)containedPers.get(j);
            if (!containedPersonalitiesToReturn.contains(containedPersJ)) {
               containedPersonalitiesToReturn.add(containedPersJ);
            }
         }
      }

      OUT.log(Level.FINEST, "getContainedPersonalities returning : {0}", containedPersonalitiesToReturn);
      return containedPersonalitiesToReturn;
   }

   public static SelectQuery get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      if (tableNames == null) {
         throw new DataAccessException("List of tableNames cannot be null");
      } else {
         tableNames.removeAll(nullList);
         boolean[] isLeftJoins = new boolean[tableNames.size()];
         if (tableNames.size() == 0) {
            throw new DataAccessException("List of tableNames doesnot contain any names");
         } else {
            if (optionalTableNames != null) {
               optionalTableNames.removeAll(nullList);
               if (!tableNames.containsAll(optionalTableNames)) {
                  throw new DataAccessException("All OptionalTableNames are not found in the tableNames List");
               }
            }

            for (int i = 0; i < isLeftJoins.length; i++) {
               isLeftJoins[i] = optionalTableNames != null ? optionalTableNames.contains(tableNames.get(i)) : false;
            }

            return get(tableNames, isLeftJoins, condition);
         }
      }
   }

   public static SelectQuery get(List tableNames, Criteria condition, Map<String, ArchiveTable> archiveTabMap) throws DataAccessException {
      boolean[] isLeftJoins = new boolean[tableNames.size()];
      Arrays.fill(isLeftJoins, false);
      return get(tableNames, isLeftJoins, condition, archiveTabMap);
   }

   public static SelectQuery get(List tableNames, boolean[] isLeftJoins, Criteria condition) throws DataAccessException {
      return get(tableNames, isLeftJoins, condition, new HashMap<>());
   }

   public static SelectQuery get(List tableNames, boolean[] isLeftJoins, Criteria condition, Map<String, ArchiveTable> archiveTabMap) throws DataAccessException {
      OUT.entering(CLASS_NAME, "get", new Object[]{tableNames, isLeftJoins, condition});
      int size = 0;
      if (tableNames == null || (size = tableNames.size()) == 0) {
         OUT.log(Level.FINER, "The list of tables specified to form SelectQuery can not be null/empty: {0}", tableNames);
         throw new DataAccessException("The list of tables specified to form SelectQuery can not be null/empty");
      } else if (isLeftJoins == null) {
         OUT.log(Level.FINER, "The list specifying whether to left join each table can't be null: {0}", tableNames);
         throw new DataAccessException("The list specifying whether to left join each table can't be null");
      } else if (isLeftJoins.length != size) {
         OUT.log(
            Level.FINER,
            "The list specifying whether to left join each table should contain the same number of elements as the list of tables. Tables length: {0}. IsLeftJoin length: {1}",
            new Object[]{new Integer(tableNames.size()), new Integer(isLeftJoins.length)}
         );
         String mess = "The list specifying whether to left join each table should contain the same number of elements as the list of tables";
         throw new DataAccessException(mess);
      } else {
         List clonedTableNames = new ArrayList(tableNames);
         List clonedLeftJoins = new ArrayList();

         for (int i = 0; i < isLeftJoins.length; i++) {
            clonedLeftJoins.add(new Boolean(isLeftJoins[i]));
         }

         String tableName = (String)clonedTableNames.get(0);
         ArchiveTable arcTable = archiveTabMap.get(tableName);
         Table firstTable = (Table)(arcTable != null ? arcTable : Table.getTable(tableName));
         SelectQuery sq = new SelectQueryImpl(firstTable);
         addSelectColumn(sq, firstTable, "*");
         int initialSize = clonedTableNames.size();
         clonedTableNames.remove(0);
         clonedLeftJoins.remove(0);

         int changedSize;
         for (changedSize = clonedTableNames.size(); changedSize < initialSize && changedSize != 0; changedSize = clonedTableNames.size()) {
            initialSize = changedSize;
            Iterator tableNameIterator = clonedTableNames.iterator();
            Iterator leftJoinsIterator = clonedLeftJoins.iterator();

            while (tableNameIterator.hasNext()) {
               tableName = (String)tableNameIterator.next();
               boolean isLeftJoin = (Boolean)leftJoinsIterator.next();
               if (addTable(sq, tableName, isLeftJoin, archiveTabMap)) {
                  tableNameIterator.remove();
                  leftJoinsIterator.remove();
               }

               Table joinTable = archiveTabMap.get(tableName);
               if (joinTable == null) {
                  joinTable = Table.getTable(tableName);
               }

               addSelectColumn(sq, joinTable, "*");
            }
         }

         if (changedSize > 0) {
            OUT.log(
               Level.FINE,
               "No foreign key is found between the table {0} and other tables specified prior to that: {1}",
               new Object[]{clonedTableNames, sq.getTableList()}
            );
            throw new DataAccessException("No foreign key is found between the table " + clonedTableNames + " and other tables specified in the List");
         } else {
            addTables(sq, condition);
            sq.setCriteria(condition);
            OUT.exiting(CLASS_NAME, "get", sq);
            return sq;
         }
      }
   }

   private static void addSelectColumn(SelectQuery sq, Table table, String columnName) {
      if (table instanceof ArchiveTable) {
         sq.addSelectColumn(Column.getColumn(((ArchiveTable)table).getArchiveTableAlias(), "*"));
      } else {
         sq.addSelectColumn(Column.getColumn(table.getTableAlias(), "*"));
      }
   }

   public static SelectQuery reArrangeJoins(SelectQuery sq) {
      SelectQuery clonedSQ = (SelectQuery)sq.clone();
      Table t = sq.getTableList().get(0);
      SelectQuery retSQ = new SelectQueryImpl(t);
      List joins = clonedSQ.getJoins();
      int size = joins.size();

      for (int i = 0; i < size - 1; i++) {
         Join fjoin = (Join)joins.get(i);

         for (int j = i + 1; j < size; j++) {
            Join sjoin = (Join)joins.get(j);
            if (fjoin.getReferencedTableAlias().equals(sjoin.getBaseTableAlias())) {
               joins.remove(sjoin);
               joins.add(i + 1, sjoin);
               break;
            }
         }
      }

      for (int i = 0; i < size; i++) {
         retSQ.addJoin((Join)joins.get(i));
      }

      retSQ.addSelectColumns(clonedSQ.getSelectColumns());
      if (clonedSQ.getSortColumns() != null && clonedSQ.getSortColumns().size() > 0) {
         retSQ.addSortColumns(clonedSQ.getSortColumns());
      }

      if (clonedSQ.getGroupByClause() != null) {
         retSQ.setGroupByClause(clonedSQ.getGroupByClause());
      }

      if (clonedSQ.getCriteria() != null) {
         retSQ.setCriteria(clonedSQ.getCriteria());
      }

      return retSQ;
   }

   private static void addTables(SelectQuery sq, Criteria criteria) throws DataAccessException {
      addTables(sq, criteria, (Map<String, ArchiveTable>)null);
   }

   private static void addTables(SelectQuery sq, Criteria criteria, Map<String, ArchiveTable> archiveTabMap) throws DataAccessException {
      if (criteria == null) {
         OUT.exiting(CLASS_NAME, "addTables", sq);
      } else {
         Criteria leftCriteria = criteria.getLeftCriteria();
         Criteria rightCriteria = criteria.getRightCriteria();
         if (leftCriteria == null || rightCriteria == null) {
            Column column = criteria.getColumn();
            String tableName = column.getTableAlias();
            List tableList = sq.getTableList();
            boolean found = false;
            int size = tableList.size();

            for (int i = 0; i < size; i++) {
               Table table = (Table)tableList.get(i);
               if (tableName.equals(table.getTableName())) {
                  found = true;
                  break;
               }

               if (table instanceof ArchiveTable) {
                  found = ((ArchiveTable)table).getArchiveTableAlias().equals(tableName) || ((ArchiveTable)table).getInvisibleTableAlias().equals(tableName);
                  if (found) {
                     break;
                  }
               }
            }

            if (!found && !addTable(sq, tableName, false, null)) {
               OUT.log(
                  Level.WARNING,
                  "No foreign key is found between the table {0} and other tables specified prior to that: {1}",
                  new Object[]{tableName, sq.getTableList()}
               );
               throw new DataAccessException(
                  "No foreign key is found between the table " + tableName + " and other tables specified in the List :: " + sq.getTableList()
               );
            }
         } else if (leftCriteria != null) {
            addTables(sq, leftCriteria);
         }

         if (rightCriteria != null) {
            addTables(sq, rightCriteria);
         }

         OUT.exiting(CLASS_NAME, "addTables", sq);
      }
   }

   private static boolean addTable(SelectQuery sq, String tableName, boolean isLeftJoin, Map<String, ArchiveTable> arcTabMap) throws DataAccessException {
      OUT.entering(CLASS_NAME, "addTable", new Object[]{sq, tableName});
      List processedTables = sq.getTableList();
      int size = processedTables.size();
      List processedTableNames = new ArrayList(size);

      for (int i = 0; i < size; i++) {
         Table table = (Table)processedTables.get(i);
         processedTableNames.add(table.getTableName());
      }

      boolean added = addJoin(processedTableNames, tableName, sq, isLeftJoin, true, arcTabMap);
      if (!added) {
         added = addJoin(processedTableNames, tableName, sq, isLeftJoin, false, arcTabMap);
      }

      return added;
   }

   private static boolean addJoin(
      List processedTables, String tableName, SelectQuery sq, boolean isLeftJoin, boolean pkBased, Map<String, ArchiveTable> arcTabMap
   ) throws DataAccessException {
      OUT.entering(CLASS_NAME, "addJoin", new Object[]{processedTables, tableName, sq, isLeftJoin, pkBased});
      ForeignKeyDefinition fkDefn = null;
      int size = processedTables.size();

      for (int i = 0; i < size; i++) {
         String processedTableName = (String)processedTables.get(i);
         fkDefn = getSuitableFK(processedTableName, tableName, pkBased);
         if (fkDefn != null) {
            sq.addJoin(getSuitableJoin(processedTableName, tableName, fkDefn, isLeftJoin, arcTabMap));
            return true;
         }
      }

      return false;
   }

   private static Join getSuitableJoin(
      String processedTableName, String tableName, ForeignKeyDefinition fkDefn, boolean isLeftJoin, Map<String, ArchiveTable> arcTabMap
   ) throws DataAccessException {
      TableDefinition td1 = getTableDefinition(processedTableName);
      String[] cols1 = new String[fkDefn.getFkRefColumns().size()];
      String[] cols2 = new String[fkDefn.getFkColumns().size()];

      for (int j = 0; j < fkDefn.getFkColumns().size(); j++) {
         cols1[j] = fkDefn.getFkRefColumns().get(j);
         cols2[j] = fkDefn.getFkColumns().get(j);
      }

      Table slaveTable;
      Table masterTable;
      if (arcTabMap != null) {
         if (arcTabMap.containsKey(processedTableName)) {
            masterTable = arcTabMap.get(processedTableName);
         } else {
            masterTable = Table.getTable(processedTableName);
         }

         if (arcTabMap.containsKey(tableName)) {
            slaveTable = arcTabMap.get(tableName);
         } else {
            slaveTable = Table.getTable(tableName);
         }
      } else {
         masterTable = Table.getTable(processedTableName);
         slaveTable = Table.getTable(tableName);
      }

      if (td1.getTableName().equals(fkDefn.getMasterTableName())) {
         return new Join(masterTable, slaveTable, cols1, cols2, isLeftJoin ? 1 : 2);
      } else {
         return td1.getTableName().equals(fkDefn.getSlaveTableName()) ? new Join(masterTable, slaveTable, cols2, cols1, isLeftJoin ? 1 : 2) : null;
      }
   }

   public static ForeignKeyDefinition getSuitableFK(List processedTables, String tableName) throws DataAccessException {
      ForeignKeyDefinition fkDefn = null;
      fkDefn = getSuitableFK(processedTables, tableName, true);
      if (fkDefn == null) {
         fkDefn = getSuitableFK(processedTables, tableName, false);
      }

      return fkDefn;
   }

   public static ForeignKeyDefinition getSuitableFK(List processedTables, String tableName, boolean pkBased) throws DataAccessException {
      ForeignKeyDefinition fkDefn = null;
      int size = processedTables.size();

      for (int i = 0; i < size; i++) {
         String processedTableName = (String)processedTables.get(i);
         fkDefn = getSuitableFK(processedTableName, tableName, pkBased);
         if (fkDefn != null) {
            break;
         }
      }

      return fkDefn;
   }

   public static ForeignKeyDefinition getSuitableFK(String tableName1, String tableName2, String colName) throws DataAccessException {
      ForeignKeyDefinition retFkDefn = null;
      List fks = null;

      try {
         fks = MetaDataUtil.getForeignKeys(tableName1, tableName2);
         if (fks == null) {
            return null;
         } else {
            for (ForeignKeyDefinition fkDef : fks) {
               if (fkDef.getSlaveTableName().equals(tableName2)) {
                  if (fkDef.getFkColumns().contains(colName)) {
                     return fkDef;
                  }

                  if (fkDef.getFkRefColumns().contains(colName)) {
                     return fkDef;
                  }
               }
            }

            return null;
         }
      } catch (MetaDataException var7) {
         String mess = "Exception occurred while fetching relationship between the tables " + tableName1 + " and " + tableName2 + " colName " + colName;
         OUT.log(Level.FINER, mess, (Throwable)var7);
         throw new DataAccessException(mess, var7);
      }
   }

   public static ForeignKeyDefinition getSuitableFK(String tableName1, String tableName2) throws DataAccessException {
      ForeignKeyDefinition fkDefn = getSuitableFK(tableName1, tableName2, true);
      if (fkDefn == null) {
         fkDefn = getSuitableFK(tableName1, tableName2, false);
      }

      return fkDefn;
   }

   public static ForeignKeyDefinition getSuitableFK(String tableName1, String tableName2, boolean pkBased) throws DataAccessException {
      ForeignKeyDefinition fkDefn = null;
      List fks = null;

      try {
         fks = MetaDataUtil.getForeignKeys(tableName1, tableName2);
         OUT.log(Level.FINEST, "Relationships between tables {0} and {1} are {2}", new Object[]{tableName1, tableName2, fks});
      } catch (MetaDataException var7) {
         String mess = "Exception occurred while fetching relationship between the tables " + tableName1 + " and " + tableName2;
         OUT.log(Level.FINER, mess, (Throwable)var7);
         throw new DataAccessException(mess, var7);
      }

      if (pkBased) {
         fkDefn = getPKLinkedFK(fks);
      } else if (fks != null && fks.size() != 0) {
         if (fks.size() > 1) {
            OUT.log(
               Level.WARNING,
               "More than one foreign key found between tables {0} and {1}. SelectQuery can not be formed in such cases",
               new Object[]{tableName1, tableName2}
            );
         }

         fkDefn = (ForeignKeyDefinition)fks.get(0);
      }

      return fkDefn;
   }

   public static void addJoin(SelectQuery sq, String tableName, ForeignKeyDefinition fkDefn, boolean isLeftJoin, Map<String, ArchiveTable> arcTabMap) throws DataAccessException {
      sq.addJoin(getJoin(tableName, fkDefn, isLeftJoin, arcTabMap));
   }

   public static void addJoin(SelectQuery sq, String tableName, ForeignKeyDefinition fkDefn, boolean isLeftJoin) throws DataAccessException {
      sq.addJoin(getJoin(tableName, fkDefn, isLeftJoin, null));
   }

   private static Join getJoin(String tableName, ForeignKeyDefinition fkDefn, boolean isLeftJoin, Map<String, ArchiveTable> arcTabMap) throws DataAccessException {
      boolean isMaster = fkDefn.getMasterTableName().equals(tableName);
      String processedTabName = isMaster ? fkDefn.getSlaveTableName() : fkDefn.getMasterTableName();
      List fkColDefns = fkDefn.getForeignKeyColumns();
      int size = fkColDefns.size();
      String[] fkColumns = new String[size];
      String[] processedTableCols = new String[size];

      for (int i = 0; i < size; i++) {
         ForeignKeyColumnDefinition fkColumnDefn = (ForeignKeyColumnDefinition)fkColDefns.get(i);
         String localCol = fkColumnDefn.getLocalColumnDefinition().getColumnName();
         String refCol = fkColumnDefn.getReferencedColumnDefinition().getColumnName();
         if (isMaster) {
            fkColumns[i] = refCol;
            processedTableCols[i] = localCol;
         } else {
            fkColumns[i] = localCol;
            processedTableCols[i] = refCol;
         }

         OUT.log(Level.FINEST, "FK cols: ", fkColumns);
         OUT.log(Level.FINEST, "Processedtablecols: ", processedTableCols);
      }

      int joinType = isLeftJoin ? 1 : 2;
      Table masterTable;
      Table slaveTable;
      if (arcTabMap != null) {
         if (arcTabMap.containsKey(processedTabName)) {
            masterTable = arcTabMap.get(processedTabName);
         } else {
            masterTable = Table.getTable(processedTabName);
         }

         if (arcTabMap.containsKey(tableName)) {
            slaveTable = arcTabMap.get(tableName);
         } else {
            slaveTable = Table.getTable(tableName);
         }
      } else {
         masterTable = Table.getTable(processedTabName);
         slaveTable = Table.getTable(tableName);
      }

      return new Join(masterTable, slaveTable, processedTableCols, fkColumns, joinType);
   }

   public static ForeignKeyDefinition getPKLinkedFK(List fkDefns) throws DataAccessException {
      if (fkDefns == null) {
         return null;
      } else {
         int size = fkDefns.size();
         ForeignKeyDefinition retFK = null;

         for (int i = 0; i < size; i++) {
            ForeignKeyDefinition fk = (ForeignKeyDefinition)fkDefns.get(i);
            boolean found = isPKLinkedFK(fk);
            if (found) {
               if (retFK != null) {
               }

               return fk;
            }
         }

         return retFK;
      }
   }

   public static boolean isPKLinkedFK(ForeignKeyDefinition fk) throws DataAccessException {
      boolean found = true;
      String slave = fk.getSlaveTableName();
      TableDefinition td = getTableDefinition(slave);
      PrimaryKeyDefinition pkDef = td.getPrimaryKey();
      List pkCols = pkDef.getColumnList();
      List fkColDefns = fk.getForeignKeyColumns();

      for (int j = 0; j < fkColDefns.size(); j++) {
         ForeignKeyColumnDefinition fkColDefn = (ForeignKeyColumnDefinition)fkColDefns.get(j);
         ColumnDefinition cd = fkColDefn.getLocalColumnDefinition();
         String colName = cd.getColumnName();
         if (!pkCols.contains(colName)) {
            found = false;
            break;
         }
      }

      return found;
   }

   public static Criteria formCriteria(List instances) throws DataAccessException {
      Criteria criteria = null;
      OUT.log(Level.FINEST, "Entering into formCriteria: {0}", instances);
      if (instances != null) {
         int size = instances.size();

         for (int i = 0; i < size; i++) {
            Row instance = (Row)instances.get(i);
            Criteria thisCriteria = formCriteria(instance);
            if (criteria == null) {
               criteria = thisCriteria;
            } else if (thisCriteria != null) {
               criteria = criteria.or(thisCriteria);
            }
         }

         OUT.log(Level.FINEST, "Exiting formCriteria: {0}", criteria);
      }

      return criteria;
   }

   public static Criteria formCriteria(Row instance) throws DataAccessException {
      if (instance == null) {
         return null;
      } else {
         String tableName = instance.getOriginalTableName();
         List columns = getPKColumns(tableName);
         Criteria criteria = null;
         boolean addDirtyColumnsInCriteria = false;

         for (int i = 0; i < columns.size(); i++) {
            String columnName = (String)columns.get(i);
            Object value = instance.get(columnName);
            if (!(value instanceof UniqueValueHolder) && value != null) {
               Criteria newCriteria = new Criteria(Column.getColumn(tableName, columnName), instance.get(columnName), 0);
               if (criteria == null) {
                  criteria = newCriteria;
               } else {
                  criteria = criteria.and(newCriteria);
               }
            } else {
               addDirtyColumnsInCriteria = true;
            }
         }

         if (addDirtyColumnsInCriteria) {
            int[] dirtyCols = instance.getChangedColumnIndex();
            int[] pkColIdx = instance.getKeyIndices();
            if (dirtyCols != null) {
               int dirtyColsLen = dirtyCols.length;

               for (int ix = 0; ix < dirtyColsLen; ix++) {
                  if (Arrays.binarySearch(pkColIdx, dirtyCols[ix]) < 0) {
                     String columnName = (String)instance.getColumns().get(dirtyCols[ix] - 1);
                     Criteria newCriteria = new Criteria(Column.getColumn(tableName, columnName), instance.get(dirtyCols[ix]), 0);
                     if (criteria == null) {
                        criteria = newCriteria;
                     } else {
                        criteria = criteria.and(newCriteria);
                     }
                  }
               }
            }
         }

         if (AppResources.TREAT_EMPTYPK_ASNOCRITERIA && criteria == null) {
            OUT.log(Level.SEVERE, "No values set in given Row instance :: {0}", instance);
            throw new DataAccessException("No values set in given Row instance");
         } else {
            return criteria;
         }
      }
   }

   public static Join getJoin(ForeignKeyDefinition fkDef) {
      if (fkDef == null) {
         return null;
      } else {
         String masterTable = fkDef.getMasterTableName();
         String slaveTable = fkDef.getSlaveTableName();
         List fkCols = fkDef.getForeignKeyColumns();
         int size = fkCols.size();
         String[] masterColumns = new String[size];
         String[] slaveColumns = new String[size];

         for (int i = 0; i < size; i++) {
            ForeignKeyColumnDefinition fkColDef = (ForeignKeyColumnDefinition)fkCols.get(i);
            slaveColumns[i] = fkColDef.getLocalColumnDefinition().getColumnName();
            masterColumns[i] = fkColDef.getReferencedColumnDefinition().getColumnName();
         }

         return new Join(masterTable, slaveTable, masterColumns, slaveColumns, 2);
      }
   }

   private static List getPKColumns(String tableName) throws DataAccessException {
      List pkColumns = null;
      TableDefinition td = getTableDefinition(tableName);
      PrimaryKeyDefinition pkDef = td.getPrimaryKey();
      if (pkDef == null) {
         throw new DataAccessException("Primary Key not defined for " + tableName);
      } else {
         return pkDef.getColumnList();
      }
   }

   public static TableDefinition getTableDefinition(String tableName) throws DataAccessException {
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var4) {
         String mess = "Exception occurred while getting the definition for the table " + tableName;
         OUT.log(Level.FINEST, mess, (Throwable)var4);
         throw new DataAccessException(var4.getMessage(), var4);
      }

      if (td == null) {
         throw new DataAccessException("Unknown table specified " + tableName);
      } else {
         return td;
      }
   }

   public static List getJoins(List tableNames) throws DataAccessException {
      if (tableNames == null) {
         return null;
      } else {
         int initialSize = tableNames.size();
         List joinsList = new ArrayList(initialSize - 1);
         List clonedTableNames = new ArrayList(tableNames);
         List processedTableNames = new ArrayList(initialSize);
         if (initialSize > 1) {
            processedTableNames.add(clonedTableNames.get(0));
            clonedTableNames.remove(0);

            for (int changedSize = clonedTableNames.size(); changedSize < initialSize && changedSize != 0; changedSize = clonedTableNames.size()) {
               initialSize = changedSize;
               Iterator tableNameIterator = clonedTableNames.iterator();

               while (tableNameIterator.hasNext()) {
                  String tableName = (String)tableNameIterator.next();
                  ForeignKeyDefinition fkDefinition = getSuitableFK(processedTableNames, tableName, true);
                  if (fkDefinition == null) {
                     fkDefinition = getSuitableFK(processedTableNames, tableName, true);
                  }

                  if (fkDefinition == null) {
                     fkDefinition = getSuitableFK(processedTableNames, tableName, false);
                  }

                  if (fkDefinition != null) {
                     tableNameIterator.remove();
                     processedTableNames.add(tableName);
                     Join join = getJoin(tableName, fkDefinition, false, null);
                     if (join == null) {
                        throw new DataAccessException(
                           "Exception thrown while creating a join between the table :: " + tableName + " using the ForeignKey Definition :: " + fkDefinition
                        );
                     }

                     joinsList.add(join);
                  }
               }
            }

            if (clonedTableNames.size() > 0) {
               throw new DataAccessException("These tables " + clonedTableNames + " doesn't have any relation with the other tables " + processedTableNames);
            }
         }

         return joinsList;
      }
   }

   static {
      nullList.add(null);
   }

   static class MultiKeyMap {
      private ConcurrentHashMap<List, Object> map = new ConcurrentHashMap<>();

      public void put(Object value, Object... key) {
         this.map.put(Arrays.asList(key), value);
      }

      public Object get(Object... key) {
         return this.map.get(Arrays.asList(key));
      }

      public boolean containsKey(Object... key) {
         return this.map.containsKey(Arrays.asList(key));
      }
   }
}
