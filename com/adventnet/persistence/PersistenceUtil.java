package com.adventnet.persistence;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.QueryToJsonConverter;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.ConfPopulator;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.GetUtil;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.persistence.json.JsonUtil;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.xml.ConfUrlInfo;
import com.adventnet.persistence.xml.DataAccessPopulationHandler;
import com.adventnet.persistence.xml.DynamicValueHandlingException;
import com.adventnet.persistence.xml.XmlDoUtil;
import com.adventnet.persistence.xml.XmlParserUtil;
import com.zoho.mickey.crypto.DBPasswordProvider;
import com.zoho.mickey.crypto.DefaultDBPasswordProvider;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLDecoder;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PersistenceUtil {
   private static final String CLASS_NAME = PersistenceUtil.class.getName();
   private static Map<String, DBPasswordProvider> dbPasswordProviderMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   private static final Logger OUT = Logger.getLogger(PersistenceUtil.class.getName());
   private static String server_home = AppResources.SERVER_HOME;
   private static final String TABLE_NAME = "TABLE_NAME";
   private static List<String> sqlServerKeys;
   private static List<String> configurations;

   private PersistenceUtil() {
   }

   public static boolean match(Row instance, Row condition) throws DataAccessException {
      if (instance != null && condition != null) {
         String insTableName = instance.getTableName();
         String condTableName = condition.getTableName();
         if (insTableName.equals(condTableName)) {
            return matchRows(instance, instance.getKeyIndices(), condition, condition.getKeyIndices());
         } else {
            ForeignKeyDefinition fkDef = getSuitableFK(insTableName, condTableName);
            Join join = QueryConstructor.getJoin(fkDef);
            return matchRows(instance, condition, join);
         }
      } else {
         return false;
      }
   }

   public static boolean matchRows(Row instance, Row condition, Join join) throws DataAccessException {
      if (instance == null || condition == null || join == null) {
         return false;
      } else if (join.getCriteria() == null) {
         if (join.getBaseTableColumnIndices() == null) {
            populateColumnIndicesInformation(join);
         }

         int[] baseColumnIndices = join.getBaseTableColumnIndices();
         int[] refColumnIndices = join.getReferencedTableColumnIndices();
         if (instance.getOriginalTableName().equals(join.getBaseTableName())) {
            return matchRows(instance, baseColumnIndices, condition, refColumnIndices);
         } else {
            return condition.getOriginalTableName().equals(join.getBaseTableName())
               ? matchRows(condition, baseColumnIndices, instance, refColumnIndices)
               : false;
         }
      } else {
         join.setCriteria(QueryUtil.syncForDataType(join.getCriteria()));
         Map hmap = new HashMap();
         if (instance.getOriginalTableName().equals(join.getBaseTableName())) {
            fillMapWithColumnAndValues(join, instance, hmap, true);
         } else if (instance.getOriginalTableName().equals(join.getReferencedTableName())) {
            fillMapWithColumnAndValues(join, instance, hmap, false);
         }

         if (condition.getOriginalTableName().equals(join.getBaseTableName())) {
            fillMapWithColumnAndValues(join, condition, hmap, true);
         } else if (condition.getOriginalTableName().equals(join.getReferencedTableName())) {
            fillMapWithColumnAndValues(join, condition, hmap, false);
         }

         return join.getCriteria().matches(hmap);
      }
   }

   private static void fillMapWithColumnAndValues(Join join, Row row, Map hMap, boolean isBase) throws DataAccessException {
      String tableAlias = isBase ? join.getBaseTableAlias() : join.getReferencedTableAlias();
      List colNames = row.getColumns();

      for (int i = 0; i < colNames.size(); i++) {
         String columnName = (String)colNames.get(i);
         Column col = new Column(tableAlias, i + 1);
         col.setColumnName(columnName);
         hMap.put(col, row.get(i + 1));
      }
   }

   public static void populateColumnIndicesInformation(Join join) throws DataAccessException {
      int size = join.getNumberOfColumns();
      int[] insColumnIndices = new int[size];
      int[] condColumnIndices = new int[size];

      for (int i = 0; i < size; i++) {
         insColumnIndices[i] = getColumnIndex(join.getBaseTableName(), join.getBaseTableColumn(i));
         condColumnIndices[i] = getColumnIndex(join.getReferencedTableName(), join.getReferencedTableColumn(i));
      }

      join.setBaseTableColumnIndices(insColumnIndices);
      join.setReferencedTableColumnIndices(condColumnIndices);
   }

   public static int getColumnIndex(String tableName, String columnName) throws DataAccessException {
      try {
         TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
         return tableDefinition.getColumnIndex(columnName, true);
      } catch (MetaDataException var3) {
         throw new DataAccessException("Exception occured while fetching table definition for the table " + tableName, var3);
      }
   }

   private static String toString(int[] vals) {
      if (vals != null && vals.length != 0) {
         StringBuffer buff = new StringBuffer();
         buff.append("[");

         for (int i = 0; i < vals.length; i++) {
            buff.append(vals[i]);
            if (i < vals.length - 1) {
               buff.append(",");
            }
         }

         buff.append("]");
         return buff.toString();
      } else {
         return "";
      }
   }

   public static boolean matchRows(Row row1, int[] row1ColIndices, Row row2, int[] row2ColIndices) throws DataAccessException {
      boolean matches = true;
      if (row1ColIndices.length != row2ColIndices.length) {
         throw new DataAccessException("The given column lists are not of same size");
      } else {
         int size = row1ColIndices.length;

         for (int i = 0; i < size; i++) {
            matches = matches && matchValues(row1.get(row1ColIndices[i]), row2.get(row2ColIndices[i]));
         }

         return matches;
      }
   }

   public static boolean matchRows(Row row1, List columns1, Row row2, List columns2) throws DataAccessException {
      boolean matches = true;
      if (columns1.size() != columns2.size()) {
         throw new DataAccessException("The given column lists are not of same size");
      } else {
         int size = columns1.size();

         for (int i = 0; i < size; i++) {
            matches = matches && matchValues(row1.get((String)columns1.get(i)), row2.get((String)columns2.get(i)));
         }

         if (OUT.isLoggable(Level.FINEST)) {
            OUT.log(Level.FINEST, "Matching result for Row1 {0} Row2 {1} is : {2}", new Object[]{row1, row2, matches});
         }

         return matches;
      }
   }

   private static boolean matchValues(Object value1, Object value2) {
      try {
         return value1 == null ? value2 == null : value1.equals(value2);
      } catch (RuntimeException var3) {
         OUT.log(Level.WARNING, "Error: [{0}], value1:[{1}],value2:[{2}]", new Object[]{var3.getMessage(), value1, value2});
         throw var3;
      }
   }

   public static ForeignKeyDefinition getSuitableFK(String tableName1, String tableName2) throws DataAccessException {
      ForeignKeyDefinition fkDefn = null;
      List fks = null;

      try {
         fks = MetaDataUtil.getForeignKeys(tableName1, tableName2);
         OUT.log(Level.FINEST, "Relationships between tables {0} and {1} are {2}", new Object[]{tableName1, tableName2, fks});
      } catch (MetaDataException var5) {
         throw new DataAccessException("Exception occured while fetching relationship between the tables " + tableName1 + " and " + tableName2, var5);
      }

      fkDefn = QueryConstructor.getPKLinkedFK(fks);
      if (fkDefn == null && fks != null && fks.size() != 0) {
         if (fks.size() > 1) {
            OUT.log(
               Level.FINE,
               "More than one foreign key found between tables {0} and {1}. Rows can't be matched in such cases",
               new Object[]{tableName1, tableName2}
            );
            throw new DataAccessException(
               "More than one foreign key found between tables " + tableName1 + " and " + tableName2 + ". Rows can't be matched in such cases"
            );
         }

         fkDefn = (ForeignKeyDefinition)fks.get(0);
      }

      return fkDefn;
   }

   static String getIndexTableName(String tableName) throws DataAccessException {
      String idxTableName = null;
      String dominantTable = getDominantTable(tableName);
      if (dominantTable == null) {
         return null;
      } else {
         boolean isIndexed = PersonalityConfigurationUtil.isIndexed(dominantTable);
         if (dominantTable != null && isIndexed) {
            idxTableName = dominantTable + "_PIDX";
         }

         return idxTableName;
      }
   }

   static String getDominantTable(String tableName) throws DataAccessException {
      String dominantTable = null;
      List personalityNames = PersonalityConfigurationUtil.getContainedPersonalities(tableName);
      if (personalityNames != null && personalityNames.size() != 0) {
         String personalityName = (String)personalityNames.get(0);
         dominantTable = PersonalityConfigurationUtil.getDominantTableForPersonality(personalityName);
      } else {
         OUT.log(Level.FINEST, "The table {0} does not participate in any personality", tableName);
         dominantTable = null;
      }

      return dominantTable;
   }

   static Join getJoinWithDominantTable(String tableName) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getJoinWithDominantTable", tableName);
      Join retJoin = null;
      List personalityNames = PersonalityConfigurationUtil.getContainedPersonalities(tableName);
      if (personalityNames != null && personalityNames.size() != 0) {
         String personalityName = (String)personalityNames.get(0);
         List constituentTables = PersonalityConfigurationUtil.getConstituentTables(personalityName);
         retJoin = getJoinWithDominantTable(constituentTables, tableName);
         OUT.exiting(CLASS_NAME, "getJoinWithDominantTable", retJoin);
         return retJoin;
      } else {
         OUT.exiting(CLASS_NAME, "getJoinWithDominantTable", null);
         return null;
      }
   }

   private static Join getJoinWithDominantTable(List constituentTables, String tableName) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getJoinWithDominantTable", new Object[]{constituentTables, tableName});
      int index = constituentTables.indexOf(tableName);
      if (index == 0) {
         OUT.exiting(CLASS_NAME, "getJoinWithDominantTable", null);
         return null;
      } else {
         for (int i = 0; i < index; i++) {
            String parentTable = (String)constituentTables.get(i);
            List fks = null;

            try {
               fks = MetaDataUtil.getForeignKeys(parentTable, tableName);
            } catch (MetaDataException var11) {
               OUT.log(
                  Level.FINER,
                  "MetaDataException occured while getting foreign key definitions connecting the tables {0} and {1}",
                  new Object[]{parentTable, tableName}
               );
               OUT.log(Level.FINER, "Exception thrown", (Throwable)var11);
               throw new DataAccessException(var11);
            }

            if (fks != null) {
               for (int j = 0; j < fks.size(); j++) {
                  ForeignKeyDefinition fk = (ForeignKeyDefinition)fks.get(j);
                  if (QueryConstructor.isPKLinkedFK(fk)) {
                     Join join = QueryConstructor.getJoin(fk);
                     OUT.log(Level.FINEST, "Join found between parentTable {0} and given table {1} is {2}", new Object[]{parentTable, tableName, join});
                     Join retJoin = join;
                     Join parentJoin = getJoinWithDominantTable(constituentTables, parentTable);
                     if (parentJoin != null) {
                        retJoin = mergeJoins(parentJoin, join);
                     }

                     OUT.exiting(CLASS_NAME, "getJoinWithDominantTable", retJoin);
                     return retJoin;
                  }
               }
            }
         }

         OUT.log(
            Level.WARNING,
            "No join found between the table {0} and the tables listed prior to that in the list {1}",
            new Object[]{tableName, constituentTables}
         );
         throw new DataAccessException("No join found between the table " + tableName + " and the tables listed prior to that in the list " + constituentTables);
      }
   }

   private static Join mergeJoins(Join parentJoin, Join childJoin) throws DataAccessException {
      OUT.entering(CLASS_NAME, "mergeJoins", new Object[]{parentJoin, childJoin});
      String parentTableName = parentJoin.getBaseTableName();
      String childTableName = childJoin.getReferencedTableName();
      String[] parentColumns = getColumns(parentJoin, true);
      String[] intermediateColumns = getColumns(parentJoin, false);
      String[] childColumns = new String[parentColumns.length];
      String[] intermediateColumnsInChild = getColumns(childJoin, true);
      String[] childColumnsInChild = getColumns(childJoin, false);

      for (int i = 0; i < parentColumns.length; i++) {
         String intermediateCol = intermediateColumns[i];
         int index = indexOf(intermediateColumnsInChild, intermediateCol);
         if (index == -1) {
            OUT.log(
               Level.FINER, "No matching column found in the join {0} for the column {1} in the join {2}", new Object[]{childJoin, intermediateCol, parentJoin}
            );
            throw new DataAccessException(
               "No matching column found in the join " + childJoin + " for the column " + intermediateCol + " in the join " + parentJoin
            );
         }

         childColumns[i] = childColumnsInChild[index];
      }

      return new Join(parentTableName, childTableName, parentColumns, childColumns, 2);
   }

   static int indexOf(String[] arr, String value) {
      for (int i = 0; i < arr.length; i++) {
         if (value.equals(arr[i])) {
            return i;
         }
      }

      return -1;
   }

   static String[] getColumns(Join join, boolean isBase) {
      int count = join.getNumberOfColumns();
      String[] retArr = new String[count];

      for (int i = 0; i < count; i++) {
         retArr[i] = isBase ? join.getBaseTableColumn(i) : join.getReferencedTableColumn(i);
      }

      return retArr;
   }

   public static void safeClose(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (Exception var2) {
         OUT.log(Level.SEVERE, "Exception while closing connection", (Throwable)var2);
      }
   }

   public static void safeClose(Statement stmt) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var2) {
         OUT.log(Level.SEVERE, "Exception while closing statement", (Throwable)var2);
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

   public static List getContainingTables(Row instance) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getContainingTables", instance);
      String tableName = instance.getTableName();
      String dominantTabName = getDominantTable(tableName);
      if (!PersonalityConfigurationUtil.isIndexed(dominantTabName)) {
         return getContainingTablesForNonIndexedPersonality(dominantTabName, instance);
      } else {
         List containingTables = new ArrayList();
         String idxTableName = getIndexTableName(tableName);
         if (idxTableName == null) {
            OUT.log(Level.FINEST, "Table {0} is not indexed", tableName);
            return containingTables;
         } else {
            Criteria criteria = null;
            Join joinWithDominantTable = getJoinWithDominantTable(tableName);
            String[] dominantColumns = null;
            String[] slaveColumns = null;
            if (joinWithDominantTable != null) {
               dominantColumns = getColumns(joinWithDominantTable, true);
               slaveColumns = getColumns(joinWithDominantTable, false);
            }

            TableDefinition idxTD = null;

            try {
               idxTD = MetaDataUtil.getTableDefinitionByName(idxTableName);
               if (idxTD == null) {
                  throw new DataAccessException("Table definition not found for the index table " + idxTableName);
               }

               List columnDefns = idxTD.getColumnList();
               int size = columnDefns.size();

               for (int i = 0; i < size - 1; i++) {
                  ColumnDefinition cd = (ColumnDefinition)columnDefns.get(i);
                  String pkColumnName = cd.getColumnName();
                  String columnName = null;
                  if (joinWithDominantTable == null) {
                     columnName = pkColumnName;
                  } else {
                     int index = indexOf(dominantColumns, pkColumnName);
                     columnName = joinWithDominantTable.getReferencedTableColumn(index);
                  }

                  Column col = Column.getColumn(idxTableName, pkColumnName);
                  Object value = instance.get(columnName);
                  Criteria oneCriteria = new Criteria(col, value, 0);
                  if (criteria == null) {
                     criteria = oneCriteria;
                  } else {
                     criteria = criteria.and(oneCriteria);
                  }
               }

               SelectQuery sq = QueryConstructor.get(idxTableName, criteria);
               DataObject dObj = GetUtil.get(sq);
               OUT.log(Level.FINEST, "The DataObject holding the list of tables, which have the data is {0}", dObj);
               Iterator itr = dObj.getRows(idxTableName);

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String containingTableName = (String)row.get("TABLE_NAME");
                  containingTables.add(containingTableName);
               }
            } catch (MetaDataException var19) {
               String mess = "Exception occured while getting the definition for the index table " + idxTableName;
               OUT.log(Level.FINER, mess, (Throwable)var19);
               throw new DataAccessException(mess, var19);
            }

            OUT.exiting(CLASS_NAME, "getContainingTables", containingTables);
            return containingTables;
         }
      }
   }

   private static List getContainingTablesForNonIndexedPersonality(String dominantTableName, Row row) throws DataAccessException {
      OUT.log(Level.FINE, "getContainingTables called for NonIndexedPersonality with dominant table {0}", new Object[]{dominantTableName});
      List personalites = PersonalityConfigurationUtil.getContainedPersonalities(dominantTableName);
      OUT.log(Level.FINE, "Personalities with dominant table {0} are {1}", new Object[]{dominantTableName, personalites});
      if (personalites != null && personalites.size() != 0) {
         List tableNames = PersonalityConfigurationUtil.getConstituentTables(personalites);
         List sortedContainingTables = sortTables(tableNames);
         OUT.log(Level.FINEST, "Sorted tables are {0}", sortedContainingTables);
         boolean[] isLeftJoins = new boolean[sortedContainingTables.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria criteria = QueryConstructor.formCriteria(row);
         SelectQuery query = QueryConstructor.get(sortedContainingTables, isLeftJoins, criteria);
         DataObject deepRetDObj = GetUtil.get(query);
         OUT.log(Level.FINEST, "DataObject in getContainingTablesForNonIndexedPersonality {0}", deepRetDObj);
         List tableNamesToReturn = deepRetDObj.getTableNames();
         OUT.log(Level.FINE, "Containing Tables for the personality {0} are {1}", new Object[]{personalites, tableNamesToReturn});
         return tableNamesToReturn;
      } else {
         throw new DataAccessException("No Personality exists with constitutent table as " + dominantTableName);
      }
   }

   public static List sortTables(WritableDataObject writDataObject, List involvedTables) throws DataAccessException {
      OUT.entering(CLASS_NAME, "sortTables", new Object[]{writDataObject, involvedTables});
      int size = involvedTables.size();
      List toSortList = new ArrayList(size);
      HashMap realTablesMap = new HashMap(size);

      for (int i = 0; i < size; i++) {
         String aliasTableName = (String)involvedTables.get(i);
         String origTableName = writDataObject.getOrigTableName(aliasTableName);
         OUT.log(Level.FINER, "Alias Table {0} Orig Table {1}", new Object[]{aliasTableName, origTableName});
         if (origTableName == null) {
            throw new DataAccessException("Unknown table encounted " + aliasTableName);
         }

         toSortList.add(origTableName);
         List aliasList = (List)realTablesMap.get(origTableName);
         if (aliasList == null) {
            aliasList = new ArrayList();
            realTablesMap.put(origTableName, aliasList);
         }

         OUT.log(Level.FINER, "Alias {0} added to the List {1}", new Object[]{aliasTableName, aliasList});
         aliasList.add(aliasTableName);
      }

      OUT.log(Level.FINER, "toSortList {0}", toSortList);
      toSortList = sortTables(toSortList);
      OUT.log(Level.FINER, "Sorted List {0}", toSortList);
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

   public static List sortTables(List tableNames) throws DataAccessException {
      OUT.entering(CLASS_NAME, "sortTables", tableNames);
      List var10 = new ArrayList(tableNames);
      List<String> nonTemplateInstanceTableNames = new ArrayList<>();
      List sortedTableNames = new ArrayList();
      Map<String, List<String>> templateNameVsInstanceName = new HashMap<>();

      for (Object o : var10) {
         String tableName = (String)o;

         try {
            String templateName = MetaDataUtil.getTableDefinitionByName(tableName).getTableName();
            if (!templateName.equals(tableName)) {
               if (templateNameVsInstanceName.containsKey(templateName)) {
                  List<String> instances = templateNameVsInstanceName.get(templateName);
                  instances.add(tableName);
               } else {
                  List<String> instances = new ArrayList<>();
                  instances.add(tableName);
                  templateNameVsInstanceName.put(templateName, instances);
               }
            } else {
               nonTemplateInstanceTableNames.add(tableName);
            }
         } catch (MetaDataException var9) {
            throw new DataAccessException(var9);
         }
      }

      String tableName = null;

      while (nonTemplateInstanceTableNames.size() != 0) {
         tableName = nonTemplateInstanceTableNames.remove(0);
         sortTable(tableName, nonTemplateInstanceTableNames, sortedTableNames);
      }

      List<String> templateNames = new ArrayList<>();
      templateNames.addAll(templateNameVsInstanceName.keySet());
      List<String> sortedTemplateTableNames = new ArrayList<>();

      while (templateNames.size() != 0) {
         tableName = templateNames.remove(0);
         sortTable(tableName, templateNames, sortedTemplateTableNames);
      }

      for (String templateName : sortedTemplateTableNames) {
         sortedTableNames.addAll(templateNameVsInstanceName.get(templateName));
      }

      OUT.exiting(CLASS_NAME, "sortTables", sortedTableNames);
      return sortedTableNames;
   }

   public static List<String> getTableNamesInTableOrder() throws DataAccessException, SQLException {
      DataSet ds = null;
      Connection con = null;
      List<String> list = new ArrayList<>();
      SelectQuery selQuery = new SelectQueryImpl(new Table("TableDetails"));
      selQuery.addSelectColumn(new Column("TableDetails", "TABLE_NAME"));
      SortColumn sortCol = new SortColumn(new Column("TableDetails", "TABLE_ORDER"), true);
      selQuery.addSortColumn(sortCol);
      RelationalAPI relapi = RelationalAPI.getInstance();

      try {
         con = relapi.getConnection();
         con.setAutoCommit(false);
         ds = relapi.executeQuery(selQuery, con, 0);

         while (ds.next()) {
            list.add(ds.getAsString("TABLE_NAME"));
         }
      } catch (Exception var17) {
         throw new DataAccessException("Exception occured while executing Query. " + var17.getMessage());
      } finally {
         try {
            if (ds != null) {
               ds.close();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }

         try {
            if (con != null) {
               con.setAutoCommit(true);
               con.close();
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }

      return list;
   }

   private static void sortTable(String tableName, List tableNames, List sortedTableNames) throws DataAccessException {
      OUT.entering(CLASS_NAME, "sortTable", new Object[]{tableName, tableNames, sortedTableNames});

      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td == null) {
            throw new DataAccessException("Unknown table " + tableName + " specified for insertion");
         }

         List fkDefns = td.getForeignKeyList();
         if (fkDefns != null) {
            int size = fkDefns.size();

            for (int i = 0; i < size; i++) {
               ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkDefns.get(i);
               String masterTable = fkDefn.getMasterTableName();
               if (tableNames.remove(masterTable)) {
                  sortTable(masterTable, tableNames, sortedTableNames);
               }
            }
         }

         sortedTableNames.add(tableName);
      } catch (MetaDataException var9) {
         throw new DataAccessException("Exception occured while identifying the order of tables for insertion", var9);
      }

      OUT.exiting(CLASS_NAME, "sortTable", sortedTableNames);
   }

   public static List diff(DataObject dObjX, DataObject dObjY) throws DataAccessException {
      OUT.entering(CLASS_NAME, "diff", new Object[]{dObjX, dObjY});
      List actionInfos = new ArrayList();
      List tableNamesX = new ArrayList(dObjX.getTableNames());
      List tableNamesY = new ArrayList(dObjY.getTableNames());
      List commonTables = new ArrayList();
      List deletedTables = new ArrayList();
      int tableNamesLenX = tableNamesX.size();

      for (int m = 0; m < tableNamesLenX; m++) {
         String tableName = (String)tableNamesX.get(m);
         if (!tableNamesY.remove(tableName)) {
            deletedTables.add(tableName);
         } else {
            commonTables.add(tableName);
            Iterator i1 = dObjX.getRows(tableName);
            List rowList1 = getRowsAsList(i1);
            Iterator i2 = dObjY.getRows(tableName);
            List rowList2 = getRowsAsList(i2);
            int len1 = rowList1.size();

            TableDefinition td;
            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (MetaDataException var30) {
               throw new DataAccessException(var30);
            }

            List<String> colNames = td.getColumnNames();
            PrimaryKeyDefinition pkDef = td.getPrimaryKey();
            List pkCols = pkDef.getColumnList();
            int pkColsLen = pkCols.size();
            int totolCols = colNames.size();
            int[] colIndices = new int[pkColsLen];

            for (int i = 0; i < pkColsLen; i++) {
               colIndices[i] = colNames.indexOf(pkCols.get(i)) + 1;
            }

            Map pkListVsRowsX = new HashMap();
            List unchangedRows = new ArrayList();

            for (int i = 0; i < len1; i++) {
               Row row = (Row)rowList1.get(i);
               if (rowList2.contains(row)) {
                  unchangedRows.add(row);
               } else {
                  List pkList = new ArrayList();

                  for (int j = 0; j < pkColsLen; j++) {
                     pkList.add(row.get(colIndices[j]));
                  }

                  pkListVsRowsX.put(pkList, row);
               }
            }

            rowList1.removeAll(unchangedRows);
            rowList2.removeAll(unchangedRows);
            int rowList2Len = rowList2.size();

            for (int ix = 0; ix < rowList2Len; ix++) {
               Row rowY = (Row)rowList2.get(ix);
               List pkList = new ArrayList();

               for (int j = 0; j < pkColsLen; j++) {
                  pkList.add(rowY.get(colIndices[j]));
               }

               if (!pkListVsRowsX.containsKey(pkList)) {
                  ActionInfo actionInfo = new ActionInfo(1, rowY);
                  actionInfos.add(actionInfo);
               } else {
                  Row rowXToY = (Row)((Row)pkListVsRowsX.get(pkList)).clone();
                  rowList1.remove(rowXToY);

                  for (int j = totolCols; j > 0; j--) {
                     rowXToY.set(j, rowY.get(j));
                  }

                  ActionInfo actionInfo = new ActionInfo(2, rowXToY);
                  actionInfos.add(actionInfo);
               }
            }

            int rowList1Len = rowList1.size();

            for (int ix = 0; ix < rowList1Len; ix++) {
               Row rowX = (Row)rowList1.get(ix);
               ActionInfo actionInfo = new ActionInfo(3, rowX);
               actionInfos.add(actionInfo);
            }
         }
      }

      addActionInfos(actionInfos, dObjX, deletedTables, 3);
      addActionInfos(actionInfos, dObjY, tableNamesY, 1);
      OUT.exiting(CLASS_NAME, "diff", actionInfos);
      return actionInfos;
   }

   private static void addActionInfos(List actionInfos, DataObject dObj, List tableNames, int actionType) throws DataAccessException {
      int tableNamesLen = tableNames.size();

      for (int i = 0; i < tableNamesLen; i++) {
         String tableName = (String)tableNames.get(i);
         Iterator iter = dObj.getRows(tableName);

         while (iter.hasNext()) {
            Row rowForActionInfo = (Row)iter.next();
            ActionInfo actionInfo = new ActionInfo(actionType, rowForActionInfo);
            actionInfos.add(actionInfo);
         }
      }
   }

   private static List getRowsAsList(Iterator iter) throws DataAccessException {
      List rowList = new ArrayList();

      while (iter.hasNext()) {
         Row rowInIter = (Row)iter.next();
         Row rowToAdd = (Row)rowInIter.clone();
         rowList.add(rowToAdd);
      }

      return rowList;
   }

   public static String convertToString(int[] o) {
      StringBuffer sb = new StringBuffer(100);
      int size = o.length;
      sb.append("[");

      for (int i = 0; i < size; i++) {
         sb.append(o[i] + (i < size - 1 ? "," : ""));
      }

      sb.append("]");
      return sb.toString();
   }

   public static String convertToString(String[] o) {
      StringBuffer sb = new StringBuffer(100);
      int size = o.length;
      sb.append("[");

      for (int i = 0; i < size; i++) {
         sb.append(o[i] + (i < size - 1 ? "," : ""));
      }

      sb.append("]");
      return sb.toString();
   }

   public static String convertToString(Object[] o) {
      StringBuffer sb = new StringBuffer(100);
      int size = o.length;
      sb.append("[");

      for (int i = 0; i < size; i++) {
         sb.append(o[i] + (i < size - 1 ? "," : ""));
      }

      sb.append("]");
      return sb.toString();
   }

   public static void addChildRowsIntoDO(DataObject dataObject, Iterator iterator) throws DataAccessException {
      if (iterator != null) {
         while (iterator.hasNext()) {
            Row childRow = (Row)iterator.next();
            addChildRowIntoDO(dataObject, childRow);
         }
      }
   }

   public static void addChildRowIntoDO(DataObject dataObject, Row childRow) throws DataAccessException {
      try {
         String actualTableName = childRow.getOriginalTableName();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(actualTableName);
         List fks = td.getForeignKeyList();
         if (fks != null) {
            for (ForeignKeyDefinition fkd : fks) {
               String masterTbName = fkd.getMasterTableName();
               Row masterRow = dataObject.getRow(masterTbName);
               if (masterRow != null) {
                  List refColNames = fkd.getFkRefColumns();
                  List curColNames = fkd.getFkColumns();

                  for (int i = 0; i < curColNames.size(); i++) {
                     Object parentValue = masterRow.get((String)refColNames.get(i));
                     childRow.set((String)curColNames.get(i), parentValue);
                  }
               }
            }
         }

         dataObject.addRow(childRow);
      } catch (MetaDataException var13) {
         throw new DataAccessException("Exception occured while processing the ForeignKeys.");
      }
   }

   public static DataObject getDOForPersonality(String personalityName) throws DataAccessException {
      DataObject dataObject = new WritableDataObject();
      List unSortedtableNames = PersonalityConfigurationUtil.getConstituentTables(personalityName);

      for (String tableName : sortTables(unSortedtableNames)) {
         Row r = new Row(tableName);
         addChildRowIntoDO(dataObject, r);
      }

      return dataObject;
   }

   public static boolean matches(DataObject dataObject, Criteria criteria) throws Exception {
      return matches(dataObject, criteria, false, false);
   }

   public static boolean matches(DataObject dataObject, Criteria criteria, boolean considerTablesNotPresentInDO) throws Exception {
      return matches(dataObject, criteria, considerTablesNotPresentInDO, false);
   }

   public static boolean matches(DataObject dataObject, Criteria criteria, boolean considerTablesNotPresentInDO, boolean treatNullAsValue) throws Exception {
      boolean found = false;
      Criteria lc = criteria.getLeftCriteria();
      Criteria rc = criteria.getRightCriteria();
      if (lc == null && rc == null) {
         boolean initialValue = criteria.isNullTreatedAsValue();

         try {
            criteria.treatNullAsValue(treatNullAsValue);
            String tableName = criteria.getColumn().getTableAlias();
            if (dataObject.containsTable(tableName)) {
               found = dataObject.getRow(tableName, criteria) != null;
            } else if (considerTablesNotPresentInDO && criteria.getValue() == null) {
               int comparator = criteria.getComparator();
               boolean eql_comparator = comparator == 0 || comparator == 2;
               boolean neq_comparator = comparator == 1 || comparator == 3;
               if (!eql_comparator && !neq_comparator) {
                  OUT.log(
                     Level.WARNING,
                     "PersistenceUtil.matches() is returning false since the comparator in the Criteria can be anyone of the following (EQUAL, NOT_EQUAL, LIKE, NOT_LIKE) when the criteria-value is NULL but the given criteria is {0}",
                     criteria
                  );
               } else {
                  found = eql_comparator && !criteria.isNegate() || neq_comparator && criteria.isNegate();
               }
            }
         } finally {
            criteria.treatNullAsValue(initialValue);
         }
      } else {
         String operator = criteria.getOperator();
         if (operator.equals(" AND ")) {
            found = matches(dataObject, lc, considerTablesNotPresentInDO, treatNullAsValue)
               && matches(dataObject, rc, considerTablesNotPresentInDO, treatNullAsValue);
         } else {
            found = matches(dataObject, lc, considerTablesNotPresentInDO, treatNullAsValue)
               || matches(dataObject, rc, considerTablesNotPresentInDO, treatNullAsValue);
         }

         found = criteria.isNegate() ? !found : found;
      }

      return found;
   }

   /** @deprecated */
   public static boolean isPortFree(int port) {
      return isPortFree(port, null);
   }

   public static boolean isPortFree(int port, String hostName) {
      if (port <= 0) {
         return false;
      } else {
         ServerSocket sock = null;

         boolean var4;
         try {
            sock = hostName == null ? new ServerSocket(port) : new ServerSocket(port, 0, InetAddress.getByName(hostName));
            return true;
         } catch (Exception var14) {
            var4 = false;
         } finally {
            if (sock != null) {
               try {
                  sock.close();
               } catch (Exception var13) {
                  OUT.log(Level.SEVERE, "Exception while closing socket", (Throwable)var13);
               }
            }
         }

         return var4;
      }
   }

   public static int getPort(String urlstr) {
      return getPort(urlstr, Pattern.compile("(.*url=.*)(jdbc.*):([0-9]*)(.*)"));
   }

   public static int getPort(String urlstr, Pattern pat) {
      int toReturn = 0;
      String patstr = "url=" + urlstr;
      Matcher mat = pat.matcher(patstr);
      if (mat.matches()) {
         try {
            toReturn = Integer.parseInt(mat.group(3));
         } catch (Exception var6) {
            OUT.log(Level.INFO, "Exception occurred while getting port number from jdbc url - {0}", (Throwable)var6);
         }
      }

      return toReturn;
   }

   public static void constructDOWithGivenPatternValues(
      DataObject dob, Map<String, String> generatedPatternVsDefinedPattern, Map<String, Object> patternVsGenValues
   ) throws DataAccessException, MetaDataException, DynamicValueHandlingException {
      if (generatedPatternVsDefinedPattern != null) {
         List<ActionInfo> actions = dob.getOperations();
         Row operRow = null;
         List<String> colNames = null;
         Object colValue = null;
         String tableName = null;
         new ArrayList();
         new ArrayList();
         new ArrayList();
         boolean isPatternGenerated = false;

         for (ActionInfo acinfo : actions) {
            operRow = acinfo.getValue();
            tableName = operRow.getOriginalTableName();
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            List fks = null;
            Map<String, String> lcColNameVsRefTabColPattern = new HashMap<>();
            fks = td.getForeignKeyList();
            if (fks != null) {
               for (ForeignKeyDefinition fkDef : fks) {
                  List fkColDefs = fkDef.getForeignKeyColumns();

                  for (int i = 0; i < fkColDefs.size(); i++) {
                     ColumnDefinition lcColDef = ((ForeignKeyColumnDefinition)fkColDefs.get(i)).getLocalColumnDefinition();
                     String lcColName = lcColDef.getColumnName();
                     String rootColPattern = lcColDef.getRootColumn().getTableName()
                        + ":"
                        + lcColDef.getRootColumn().getColumnName()
                        + ":"
                        + operRow.get(lcColName);
                     lcColNameVsRefTabColPattern.put(lcColName, rootColPattern);
                  }
               }
            }

            for (String colName : operRow.getColumns()) {
               colValue = operRow.get(colName);
               if (!(colValue instanceof UniqueValueHolder)) {
                  Object newValue = getColumnValue(
                     tableName, colName, colValue, dob, lcColNameVsRefTabColPattern, generatedPatternVsDefinedPattern, patternVsGenValues
                  );
                  operRow.set(colName, newValue);
               }
            }
         }
      }
   }

   private static Object getColumnValue(
      String tableName,
      String columnName,
      Object colValue,
      DataObject dob,
      Map<String, String> lcColNameVsRefTabColPattern,
      Map<String, String> generatedPatternVsDefinedPattern,
      Map<String, Object> patternVsGenValues
   ) throws DataAccessException, MetaDataException, DynamicValueHandlingException {
      String generatedPattern = null;
      String definedPattern = null;
      Object colValueToBeReplaced = null;
      String dataType = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName).getDataType();
      generatedPattern = tableName + ":" + columnName + ":" + colValue;
      definedPattern = generatedPatternVsDefinedPattern.get(generatedPattern);
      if (definedPattern == null) {
         generatedPattern = lcColNameVsRefTabColPattern.get(columnName);
         definedPattern = generatedPatternVsDefinedPattern.get(generatedPattern);
      }

      if (definedPattern == null) {
         OUT.fine("No defined pattern found for the generated value  " + colValue + " of the column " + columnName + " in the table " + tableName);
         return colValue;
      } else if (!definedPattern.startsWith("DVH-")) {
         if (definedPattern.startsWith("parent-")) {
            String[] args = definedPattern.substring(7).split(":");
            return getColumnValue(args[0], args[1], args[2], dob, lcColNameVsRefTabColPattern, generatedPatternVsDefinedPattern, patternVsGenValues);
         } else {
            if (patternVsGenValues != null) {
               colValueToBeReplaced = patternVsGenValues.get(definedPattern);
            }

            if (colValueToBeReplaced == null) {
               DataObject uvhData = DataAccess.get("UVHValues", new Criteria(Column.getColumn("UVHValues", "PATTERN"), definedPattern, 0));
               if (!uvhData.isEmpty()) {
                  Row uvhRow = uvhData.getRow("UVHValues");
                  return uvhRow.get("GENVALUES");
               } else {
                  return colValue;
               }
            } else {
               return colValueToBeReplaced;
            }
         }
      } else {
         Map tableVsRowList = new HashMap();

         for (String dOTableName : dob.getTableNames()) {
            tableVsRowList.put(dOTableName, dob.getRows(dOTableName));
         }

         Object value = colValue == null ? null : XmlParserUtil.getDynamicValue(tableName, columnName, definedPattern.substring(4), tableVsRowList);
         if (value != null) {
            return value instanceof UniqueValueHolder ? value : XmlDoUtil.convert(value.toString(), dataType);
         } else {
            return colValue;
         }
      }
   }

   public static DataObject constructDO(DataObject templateDO) throws Exception {
      if (!Boolean.valueOf(PersistenceInitializer.getConfigurationValue("use.old.construct.do.behavior"))) {
         return constructDO(templateDO, null, null);
      } else if (templateDO == null) {
         return null;
      } else {
         DataObject newDataObject = new WritableDataObject();
         Row newRow = null;
         List subDOs = ((WritableDataObject)templateDO).getDataObjects();
         Iterator subDOIterator = subDOs.iterator();

         while (subDOIterator.hasNext()) {
            HashMap keyVsValue = new HashMap();
            DataObject subDO = (DataObject)subDOIterator.next();
            DataObject newSubDO = new WritableDataObject();
            List tableNames = subDO.getTableNames();
            tableNames = sortTables(tableNames);
            Iterator iterator = tableNames.iterator();
            Row row = null;

            while (iterator.hasNext()) {
               Iterator rowIterator = subDO.getRows((String)iterator.next());

               while (rowIterator.hasNext()) {
                  row = (Row)rowIterator.next();
                  newRow = new Row(row.getTableName());

                  for (int i = 1; i <= row.getColumns().size(); i++) {
                     if (!(newRow.get(i) instanceof UniqueValueHolder)) {
                        newRow.set(i, row.get(i));
                     } else {
                        String key = newRow.getOriginalTableName() + ":" + newRow.getColumns().get(i - 1) + ":" + row.get(i);
                        Object value = newRow.get(i);
                        keyVsValue.put(key, value);
                     }
                  }

                  addChildRowIntoDO(newSubDO, newRow, keyVsValue);

                  for (int ix = 1; ix <= row.getColumns().size(); ix++) {
                     if (newRow.get(ix) instanceof UniqueValueHolder) {
                        String key = newRow.getOriginalTableName() + ":" + newRow.getColumns().get(ix - 1) + ":" + row.get(ix);
                        if (!keyVsValue.containsKey(key)) {
                           Object value = newRow.get(ix);
                           keyVsValue.put(key, value);
                        }
                     }
                  }
               }
            }

            newDataObject.append(newSubDO);
         }

         return newDataObject;
      }
   }

   public static DataObject constructDO(DataObject templateDO, DataObject destDO, Map<String, Map<Object, Object>> oldVsNewPK) throws Exception {
      if (templateDO == null) {
         return null;
      } else {
         DataObject newDataObject = null;
         if (destDO != null) {
            newDataObject = destDO;
         } else {
            newDataObject = new WritableDataObject();
         }

         List tableNames = templateDO.getTableNames();
         if (tableNames.size() == 0) {
            return newDataObject;
         } else {
            Map<String, String> tableNameVsActual = new HashMap<>();

            for (String name : tableNames) {
               tableNameVsActual.put(name, templateDO.getRow(name, (Criteria)null).getOriginalTableName());
            }

            OUT.log(Level.FINE, "templateDO :: {0}", templateDO);
            List sortedTableNames = sortTables(tableNames);
            OUT.log(Level.FINE, "sortTables :: {0}", sortedTableNames);
            Map<String, Map> map = new HashMap<>();
            if (oldVsNewPK != null) {
               map.putAll(oldVsNewPK);
            }

            List<String> processedTableNames = new ArrayList<>();

            for (String tableName : sortedTableNames) {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableNameVsActual.get(tableName));
               List fks = null;
               Map<String, String> lcColNameVsRefTabCol = new HashMap<>();
               fks = td.getForeignKeyList();
               if (fks != null) {
                  for (ForeignKeyDefinition fkDef : fks) {
                     List fkColDefs = fkDef.getForeignKeyColumns();

                     for (int i = 0; i < fkColDefs.size(); i++) {
                        ColumnDefinition lcColDef = ((ForeignKeyColumnDefinition)fkColDefs.get(i)).getLocalColumnDefinition();
                        String lcColName = lcColDef.getColumnName();
                        String value = lcColDef.getRootColumn().getTableName() + "_" + lcColDef.getRootColumn().getColumnName();
                        lcColNameVsRefTabCol.put(lcColName, value);
                     }
                  }
               }

               OUT.log(Level.FINE, "lcColNameVsRefTabCol :: {0}", lcColNameVsRefTabCol);
               Iterator rows = templateDO.getRows(tableName, (Criteria)null);

               while (rows.hasNext()) {
                  Row templateRow = (Row)rows.next();
                  OUT.log(Level.FINE, "templateRow :: {0}", templateRow);
                  Row newRow = new Row(templateRow.getOriginalTableName(), tableName);
                  List columnNames = MetaDataUtil.getTableDefinitionByName(templateRow.getOriginalTableName()).getColumnNames();
                  OUT.log(Level.FINE, "columnNames :: {0}", columnNames);
                  List values = newRow.getValues();
                  OUT.log(Level.FINE, "values :: {0}", values);

                  for (int i = 0; i < columnNames.size(); i++) {
                     Object obj = values.get(i);
                     if (obj instanceof UniqueValueHolder) {
                        String key = tableName + "_" + columnNames.get(i);
                        Map m = map.get(key);
                        if (m == null) {
                           m = new HashMap();
                           map.put(key, m);
                        }

                        Object newPK = m.get(templateRow.get(i + 1));
                        if (newPK != null) {
                           newRow.set(i + 1, newPK);
                        } else {
                           m.put(templateRow.get(i + 1), obj);
                        }
                     } else {
                        String keyx = lcColNameVsRefTabCol.get(columnNames.get(i));
                        if (keyx != null) {
                           Map mx = map.get(keyx);
                           if (mx != null) {
                              Object value = mx.get(templateRow.get(i + 1));
                              if (value != null) {
                                 newRow.set(i + 1, value);
                                 continue;
                              }
                           }
                        }

                        keyx = tableName + "_" + columnNames.get(i);
                        Map mx = map.get(keyx);
                        if (mx != null) {
                           Object value = mx.get(templateRow.get(i + 1));
                           if (value != null) {
                              newRow.set(i + 1, value);
                              continue;
                           }
                        }

                        newRow.set(i + 1, templateRow.get(i + 1));
                     }
                  }

                  if (newDataObject.findRow(newRow) == null) {
                     newDataObject.addRow(newRow);
                     OUT.log(Level.FINE, "newRow :: {0}", newRow);
                  }
               }

               processedTableNames.add(tableName);
            }

            OUT.log(Level.FINE, "map :: {0}", map);
            OUT.log(Level.FINE, "newDataObject :: {0}", newDataObject);
            return newDataObject;
         }
      }
   }

   private static void addChildRowIntoDO(DataObject dataObject, Row childRow, HashMap keyVsValue) throws DataAccessException {
      try {
         String actualTableName = childRow.getOriginalTableName();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(actualTableName);
         List fks = td.getForeignKeyList();
         if (fks != null) {
            for (ForeignKeyDefinition fkd : fks) {
               String masterTbName = fkd.getMasterTableName();
               List refColNames = fkd.getFkRefColumns();
               List curColNames = fkd.getFkColumns();

               for (int i = 0; i < curColNames.size(); i++) {
                  String key = masterTbName + ":" + refColNames.get(i) + ":" + childRow.get((String)curColNames.get(i));
                  Object value = keyVsValue.get(key);
                  if (value != null) {
                     childRow.set((String)curColNames.get(i), value);
                  }
               }
            }
         }

         dataObject.addRow(childRow);
      } catch (MetaDataException var14) {
         throw new DataAccessException("Exception occured while processing the ForeignKeys.");
      }
   }

   public static void populate(String moduleName, String fileName) throws Exception {
      Long moduleId = ConfPopulator.getModuleId(moduleName);
      ConfUrlInfo info = new ConfUrlInfo(moduleName, moduleId, new URL(URLDecoder.decode(new File(server_home).toURI().toURL().toExternalForm(), "UTF-8")));
      Row confFileRow = new Row("ConfFile");
      confFileRow.set("URL", fileName);
      DataObject confFileDO = new WritableDataObject();
      confFileDO.addRow(confFileRow);
      new DataAccessPopulationHandler().populate(info, confFileDO);
   }

   public static TableDefinition changeTableName(String ddFileName, String tableNameToBeChanged, String newTableName) throws Exception {
      if (tableNameToBeChanged == null) {
         throw new IllegalArgumentException("TableName to be Changed Cannot be Null");
      } else if (newTableName == null) {
         throw new IllegalArgumentException("New TableName Cannot be Null");
      } else if (newTableName.length() > 26) {
         throw new IllegalArgumentException("New TableName Cannot be greator Than 26");
      } else {
         File file = new File(ddFileName);
         if (!file.exists()) {
            throw new FileNotFoundException("File [" + file.getCanonicalPath() + "] Not Found");
         } else {
            DataDictionary dd = getDataDictionary(new URL(URLDecoder.decode(file.toURI().toURL().toExternalForm(), "UTF-8")));
            TableDefinition tabDef = dd.getTableDefinitionByName(tableNameToBeChanged);
            return changeTableName(tabDef, newTableName);
         }
      }
   }

   public static TableDefinition changeTableName(TableDefinition tabDef, String newTableName) throws Exception {
      if (newTableName == null) {
         throw new IllegalArgumentException("New TableName Cannot be Null");
      } else if (newTableName.length() > 26) {
         throw new IllegalArgumentException("New TableName Cannot be greator Than 26");
      } else {
         TableDefinition newTabDef = new TableDefinition();
         newTabDef.setTableName(newTableName);
         newTabDef.setDescription(tabDef.getDescription());
         newTabDef.setDisplayName(tabDef.getDisplayName());

         for (ColumnDefinition columnDef : tabDef.getColumnList()) {
            UniqueValueGeneration uvg = columnDef.getUniqueValueGeneration();
            if (uvg != null) {
               String uvgName = uvg.getGeneratorName();
               int index = uvgName.lastIndexOf(46) == -1 ? uvgName.lastIndexOf(95) : uvgName.lastIndexOf(46);
               if (index == -1) {
                  throw new IllegalArgumentException(
                     "Given TableDefintion's UniqueValueGeneration generateName [" + uvgName + "] is InValid for column [" + columnDef.getColumnName() + "]"
                  );
               }

               uvgName = newTableName + uvgName.substring(index);
               uvg.setGeneratorName(uvgName);
               columnDef.setUniqueValueGeneration(uvg);
            }

            newTabDef.addColumnDefinition(columnDef);
         }

         PrimaryKeyDefinition pkDef = tabDef.getPrimaryKey();
         String pkCon = pkDef.getName();
         pkCon = newTableName + pkCon.substring(pkCon.lastIndexOf(95));
         pkDef.setName(pkCon);
         newTabDef.setPrimaryKey(pkDef);
         List fkList = tabDef.getForeignKeyList();
         if (fkList != null) {
            for (ForeignKeyDefinition fkDef : fkList) {
               String fkCon = fkDef.getName();
               if (fkCon.lastIndexOf(95) == -1) {
                  throw new IllegalArgumentException("Cannot able to find TableName from FKConstarintName [" + fkCon + "]");
               }

               fkCon = newTableName + fkCon.substring(fkCon.lastIndexOf(95));
               fkDef.setName(fkCon);
               newTabDef.addForeignKey(fkDef);
            }
         }

         List ukList = tabDef.getUniqueKeys();
         if (ukList != null) {
            for (UniqueKeyDefinition ukDef : ukList) {
               String ukCon = ukDef.getName();
               if (ukCon.lastIndexOf(95) == -1) {
                  throw new IllegalArgumentException("Cannot able to find TableName from UKConstarintName [" + ukCon + "]");
               }

               ukCon = newTableName + ukCon.substring(ukCon.lastIndexOf(95));
               ukDef.setName(ukCon);
               newTabDef.addUniqueKey(ukDef);
            }
         }

         List idxList = tabDef.getIndexes();
         if (idxList != null) {
            for (IndexDefinition idxDef : idxList) {
               String idxCon = idxDef.getName();
               if (idxCon.lastIndexOf(95) == -1) {
                  throw new IllegalArgumentException("Cannot able to find TableName from INDEX ConstarintName [" + idxCon + "]");
               }

               idxCon = newTableName + idxCon.substring(idxCon.lastIndexOf(95));
               idxDef.setName(idxCon);
               newTabDef.addIndex(idxDef);
            }
         }

         return newTabDef;
      }
   }

   public static DataDictionary getDataDictionary(URL ddURL) throws Exception {
      return DataDictionaryParser.getDataDictionary(ddURL);
   }

   public static String generateRandomPassword() {
      String matrix = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
      int count = 16;
      String passwd = "";

      for (int i = 0; i < count; i++) {
         SecureRandom generator = new SecureRandom();
         long range = 62L;
         int rnd = (int)(range * generator.nextDouble());
         passwd = passwd + matrix.substring(rnd, rnd + 1);
      }

      return passwd;
   }

   public static boolean removeKeyInDBConf(String key) throws IOException {
      String fileNameWithAbsolutePath = PersistenceInitializer.getDBParamsFilePath();
      File dbparamsPath = new File(fileNameWithAbsolutePath);
      if (!dbparamsPath.exists()) {
         throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
      } else {
         StringBuffer buffer = new StringBuffer();

         String str;
         try (BufferedReader br = new BufferedReader(new FileReader(dbparamsPath))) {
            while ((str = br.readLine()) != null) {
               str = str.trim();
               if (!str.matches("(#*)(" + key + ")(=| ).*")) {
                  buffer.append(str + "\n");
               }
            }
         } catch (IOException var34) {
            var34.printStackTrace();
            return false;
         }

         try (BufferedWriter bw = new BufferedWriter(new FileWriter(dbparamsPath))) {
            bw.write(buffer.toString());
         }

         return true;
      }
   }

   public static boolean updateUserNameInDBConf(String userName) throws IOException {
      String fileNameWithAbsolutePath = PersistenceInitializer.getDBParamsFilePath();
      File dbparamsPath = new File(fileNameWithAbsolutePath);
      if (!dbparamsPath.exists()) {
         throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
      } else {
         StringBuffer buffer = new StringBuffer();
         BufferedReader br = null;
         BufferedWriter bw = null;

         try {
            br = new BufferedReader(new FileReader(dbparamsPath));
            String str = br.readLine();
            boolean addedNewUserName = false;

            for (Pattern pat = Pattern.compile("(#*)(username)(=| ).*"); str != null; str = br.readLine()) {
               str = str.trim();
               if (str.matches("(#*)(username)(=| ).*")) {
                  if (!addedNewUserName) {
                     buffer.append("username=" + userName + "\n");
                     addedNewUserName = true;
                  }
               } else {
                  buffer.append(str + "\n");
               }
            }

            if (!addedNewUserName) {
               buffer.append("username=" + userName + "\n");
               addedNewUserName = true;
            }

            bw = new BufferedWriter(new FileWriter(dbparamsPath));
            bw.write(buffer.toString());
         } catch (Exception var12) {
            var12.printStackTrace();
         } finally {
            if (br != null) {
               br.close();
            }

            if (bw != null) {
               bw.close();
            }
         }

         return true;
      }
   }

   public static boolean updatePasswordInDBConf(String password) throws IOException {
      String fileNameWithAbsolutePath = PersistenceInitializer.getDBParamsFilePath();
      File dbparamsPath = new File(fileNameWithAbsolutePath);
      if (!dbparamsPath.exists()) {
         throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
      } else {
         StringBuffer buffer = new StringBuffer();
         BufferedReader br = null;
         BufferedWriter bw = null;

         boolean addedNewPassword;
         try {
            br = new BufferedReader(new FileReader(dbparamsPath));
            String str = br.readLine();
            addedNewPassword = false;

            for (Pattern pat = Pattern.compile("(#*)(password)(=| ).*"); str != null; str = br.readLine()) {
               str = str.trim();
               if (str.matches("(#*)(password)(=| ).*")) {
                  if (!addedNewPassword) {
                     buffer.append("password=" + password + "\n");
                     addedNewPassword = true;
                  }
               } else {
                  buffer.append(str + "\n");
               }
            }

            if (!addedNewPassword) {
               buffer.append("password=" + password + "\n");
               addedNewPassword = true;
            }

            bw = new BufferedWriter(new FileWriter(dbparamsPath));
            bw.write(buffer.toString());
            return true;
         } catch (Exception var12) {
            var12.printStackTrace();
            addedNewPassword = false;
         } finally {
            if (br != null) {
               br.close();
            }

            if (bw != null) {
               bw.close();
            }
         }

         return addedNewPassword;
      }
   }

   public static boolean addKeyInDBConf(String key, String value) throws IOException {
      String fileNameWithAbsolutePath = PersistenceInitializer.getDBParamsFilePath();
      File dbparamsPath = new File(fileNameWithAbsolutePath);
      if (!dbparamsPath.exists()) {
         throw new FileNotFoundException("Specified File Not Found :: [" + fileNameWithAbsolutePath + "]");
      } else {
         StringBuffer buffer = new StringBuffer();
         BufferedReader br = null;
         BufferedWriter bw = null;

         boolean var8;
         try {
            br = new BufferedReader(new FileReader(dbparamsPath));

            for (String str = br.readLine(); str != null; str = br.readLine()) {
               buffer.append(str + "\n");
            }

            buffer.append(key + "=" + value + "\n");
            bw = new BufferedWriter(new FileWriter(dbparamsPath));
            bw.write(buffer.toString());
            return true;
         } catch (Exception var12) {
            var12.printStackTrace();
            var8 = false;
         } finally {
            if (br != null) {
               br.close();
            }

            if (bw != null) {
               bw.close();
            }
         }

         return var8;
      }
   }

   /** @deprecated */
   public static boolean updateDBConf(String password) throws IOException {
      updatePasswordInDBConf(password);
      return true;
   }

   public static String generateRandomValue(int length) {
      String source = "ABCDEFGHIJKLMNOPQRSTUVWXYZ-_1234567890abcdefghijklmnopqrstuvwxyz";
      length = length < 10 ? 10 : length;
      SecureRandom secureRnd = new SecureRandom();
      StringBuilder sb = new StringBuilder(length);

      for (int i = 0; i < length; i++) {
         sb.append(source.charAt(secureRnd.nextInt(source.length())));
      }

      return sb.toString();
   }

   public static AlterTableQuery getAlterTableQuery(String ddFileName, String tableName, String columnName) throws Exception {
      if (tableName == null) {
         throw new IllegalArgumentException("Table Name Cannot be Null");
      } else if (columnName == null) {
         throw new IllegalArgumentException("Column Name Cannot be Null");
      } else {
         File file = new File(ddFileName);
         if (!file.exists()) {
            throw new FileNotFoundException("File [" + file.getCanonicalPath() + "] Not Found");
         } else {
            DataDictionary dd = getDataDictionary(new URL(URLDecoder.decode(file.toURI().toURL().toExternalForm(), "UTF-8")));
            TableDefinition tabDef = dd.getTableDefinitionByName(tableName);
            if (tabDef == null) {
               throw new IllegalArgumentException("Table [" + tableName + "] not found in given dataDictionary.");
            } else {
               ColumnDefinition colDef = tabDef.getColumnDefinitionByName(columnName);
               if (colDef == null) {
                  throw new IllegalArgumentException("Column [" + tableName + "] not found in given Table [" + tableName + "].");
               } else {
                  TableDefinition oldTabDef = MetaDataUtil.getTableDefinitionByName(tableName);
                  if (oldTabDef == null) {
                     throw new IllegalArgumentException("Table [" + tableName + "] not exists in DB (MetaDataCache).");
                  } else {
                     ColumnDefinition oldColDef = oldTabDef.getColumnDefinitionByName(columnName);
                     AlterTableQuery atq = null;
                     if (oldColDef == null && colDef != null) {
                        atq = new AlterTableQueryImpl(tableName, 1);
                     } else if (oldColDef != null && colDef != null) {
                        atq = new AlterTableQueryImpl(tableName, 2);
                     }

                     if (atq == null) {
                        return atq;
                     } else {
                        if (colDef.getAllowedValues() != null) {
                           atq.setAllowedValues(colDef.getAllowedValues());
                        }

                        atq.setColumnName(columnName);
                        atq.setDataType(colDef.getDataType());
                        if (colDef.getDefaultValue() != null) {
                           atq.setDefaultValue(colDef.getDefaultValue());
                        }

                        if (colDef.getDescription() != null) {
                           atq.setDescription(colDef.getDescription());
                        }

                        if (colDef.getDisplayName() != null) {
                           atq.setDisplayName(colDef.getDisplayName());
                        }

                        if (colDef.getMaxLength() > 0) {
                           atq.setMaxLength(colDef.getMaxLength());
                        }

                        atq.setNullable(colDef.isNullable());
                        if (colDef.getUniqueValueGeneration() != null) {
                           atq.setUniqueValueGeneration(colDef.getUniqueValueGeneration());
                        }

                        return atq;
                     }
                  }
               }
            }
         }
      }
   }

   public static void initLog(String logFileNameWithAbsolutePath) throws FileNotFoundException {
      File file = new File(logFileNameWithAbsolutePath);
      String logDir = logFileNameWithAbsolutePath.lastIndexOf(47) > 0
         ? logFileNameWithAbsolutePath.substring(0, logFileNameWithAbsolutePath.lastIndexOf(47))
         : null;
      if (logDir != null) {
         File dir = new File(logDir);
         dir.mkdirs();
      }

      PrintStream logOut = new PrintStream(new FileOutputStream(file, true), true);
      System.setOut(logOut);
      System.setErr(logOut);
      OUT.fine("\n\n");
      OUT.fine("===========================================================================");
   }

   private static List<String> getEncryptedColumnNames(List<String> tableNames, DataObject data) throws DataAccessException {
      List<String> encrpytColList = new ArrayList<>();
      int size = tableNames.size();

      for (int i = 0; i < size; i++) {
         String tableName = tableNames.get(i);

         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (td == null && data != null) {
               td = MetaDataUtil.getTableDefinitionByName(((WritableDataObject)data).getOrigTableName(tableName));
            }

            if (td == null) {
               OUT.log(
                  Level.SEVERE,
                  "getEncryptedColumnNames :: Unknown tableName found :: [{0}] in tableNames :: [{1}] and dataObject :: [{2}]",
                  new Object[]{tableName, tableNames, data}
               );
               throw new DataAccessException("getEncryptedColumnNames :: Unknown tableName found :: " + tableName);
            }

            List<String> encryptCols = td.getEncryptedColumnNames();
            if (encryptCols != null && encryptCols.size() > 0) {
               encrpytColList.addAll(encryptCols);
            }
         } catch (MetaDataException var8) {
            OUT.log(Level.SEVERE, "Exception during finding the defintion for table {0} {1}", new Object[]{tableName, var8.getMessage()});
            throw new DataAccessException(var8);
         }
      }

      return encrpytColList;
   }

   public static void handlePreExec(List sortedTableList, Connection conn, DataObject data) throws DataAccessException {
      try {
         List<String> encryptColList = getEncryptedColumnNames(sortedTableList, data);
         RelationalAPI.getInstance().getDBAdapter().handlePreExecute(conn, sortedTableList, encryptColList);
      } catch (Exception var4) {
         OUT.log(Level.SEVERE, "Exception during preexecution", (Throwable)var4);
         throw new DataAccessException(var4);
      }
   }

   public static void handlePostExec(List sortedTableList, Connection conn, DataObject data) throws DataAccessException {
      try {
         List<String> encryptColList = getEncryptedColumnNames(sortedTableList, data);
         RelationalAPI.getInstance().getDBAdapter().handlePostExecute(conn, sortedTableList, encryptColList);
      } catch (Exception var4) {
         OUT.log(Level.SEVERE, "Exception during postexecution", (Throwable)var4);
         throw new DataAccessException(var4);
      }
   }

   public static String escapeSpecialCharacters(String valueStr) {
      return RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().escapeSpecialCharacters(valueStr, 12);
   }

   public static JSONObject serializeAsJson(DataObject dobj) throws JSONException, DataAccessException {
      JSONObject mainjson = new JSONObject();
      Map rowIdVsOpr = new HashMap();

      for (ActionInfo acinfo : dobj.getOperations()) {
         Row.RowIdentifier rowid = acinfo.getValue().getPKValues();
         rowIdVsOpr.put(rowid, acinfo.getOperation());
      }

      JSONObject dataJsonObj = new JSONObject();
      JSONObject metadataJsonObj = new JSONObject();

      for (String tableAlias : dobj.getTableNames()) {
         try {
            String tableName = ((WritableDataObject)dobj).getOrigTableName(tableAlias);
            TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tabDef == null) {
               throw new DataAccessException("TableDefinition for table " + tableName + " is not found in metadata on serializing DO");
            }

            if (metadataJsonObj.isNull(tableName)) {
               metadataJsonObj.put(tableName, getMetaDataJSON(tabDef));
            }

            if (dataJsonObj.isNull(tableName)) {
               dataJsonObj.put(tableName, new JSONArray());
            }

            JSONArray tableJA = dataJsonObj.getJSONArray(tableName);
            Iterator<Row> rows = dobj.getRows(tableAlias);

            while (rows.hasNext()) {
               Row row = rows.next();
               JSONArray rowJA = getRowJA(row, tabDef);
               if (rowIdVsOpr.containsKey(row.getPKValues())) {
                  rowJA.put(1, rowIdVsOpr.get(row.getPKValues()));
               } else {
                  rowJA.put(1, 0);
               }

               tableJA.put(rowJA);
            }

            dataJsonObj.put(tableName, tableJA);
         } catch (MetaDataException var22) {
            OUT.log(Level.INFO, "metadata exception on serializing DO: {0} ", (Throwable)var22);
         }
      }

      Map operTypeVsOperTables = ((WritableDataObject)dobj).getOperationTables();
      WritableDataObject.OperationTables tAction = (WritableDataObject.OperationTables)operTypeVsOperTables.get("delete");
      if (tAction != null) {
         Map tableVsDelActionInfo = tAction.getActions();

         for (String tableAlias : tableVsDelActionInfo.keySet()) {
            try {
               String tableNamex = ((WritableDataObject)dobj).getOrigTableName(tableAlias);
               TableDefinition tabDefx = MetaDataUtil.getTableDefinitionByName(tableNamex);
               if (tabDefx == null) {
                  throw new DataAccessException("TableDefinition for table " + tableNamex + " is not found in metadata on serializing DO");
               }

               List<String> columnnames = tabDefx.getColumnNames();
               if (metadataJsonObj.isNull(tableNamex)) {
                  metadataJsonObj.put(tableNamex, getMetaDataJSON(tabDefx));
               }

               if (dataJsonObj.isNull(tableNamex)) {
                  dataJsonObj.put(tableNamex, new JSONArray());
               }

               JSONArray tableJA = dataJsonObj.getJSONArray(tableNamex);

               for (ActionInfo delinfo : (List)tableVsDelActionInfo.get(tableNamex)) {
                  Row row = delinfo.getValue();
                  JSONArray rowJA = getRowJA(row, tabDefx);
                  rowJA.put(1, delinfo.getOperation());
                  tableJA.put(rowJA);
               }

               dataJsonObj.put(tableNamex, tableJA);
            } catch (MetaDataException var21) {
               OUT.log(Level.INFO, "metadata exception on serializing DO: {0} ", (Throwable)var21);
               throw new DataAccessException(var21.getMessage());
            }
         }
      }

      mainjson.put("metadata", metadataJsonObj);
      mainjson.put("data", dataJsonObj);
      OUT.log(Level.FINEST, "Serilized JSONObject {0} for DataObject {1}  ", new Object[]{mainjson, dobj});
      return mainjson;
   }

   public static JSONObject serializeAsJsonWithJoin(DataObject dobj) throws JSONException, DataAccessException {
      JSONObject jsonObject = serializeAsJson(dobj);
      List<Join> joins = ((WritableDataObject)dobj).getAllJoins();
      if (joins != null & !joins.isEmpty()) {
         JSONArray joinJsonArray = QueryToJsonConverter.createNewQueryToJsonConverter().fromJoins(joins);
         jsonObject.put("joins", joinJsonArray);
      }

      OUT.log(Level.FINEST, "Serilized JSONObject {0} for DataObject {1}  ", new Object[]{jsonObject, dobj});
      return jsonObject;
   }

   public static DataObject deserializeJson(JSONObject jsonObject, boolean validateSchema) throws JSONException, DataAccessException {
      JSONObject metadataJson = jsonObject.getJSONObject("metadata");
      JSONObject datajsonObject = jsonObject.getJSONObject("data");
      WritableDataObject dobj = new WritableDataObject();
      new ArrayList();
      Map<String, UniqueValueHolder> oldToNewUVHMapping = new HashMap<>();
      Iterator<String> keys = datajsonObject.keys();

      while (keys.hasNext()) {
         String tableName = keys.next();

         try {
            TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tabDef == null) {
               throw new DataAccessException("TableDefinition for table " + tableName + " is not found in metadata on de-serializing json into DO");
            }

            Long metadigest = tabDef.metaDigest();
            JSONObject metatable = metadataJson.getJSONObject(tableName);
            JSONArray colJA = metatable.getJSONArray("columns");
            JSONArray datatypeJA = metatable.getJSONArray("datatype");
            List<String> columnsinJson = new ArrayList<>();
            List<String> datatypesInJson = new ArrayList<>();

            for (int j = 0; j < colJA.length(); j++) {
               String columnName = (String)colJA.get(j);
               columnsinJson.add(columnName);
               datatypesInJson.add((String)datatypeJA.get(j));
            }

            List<String> columns = tabDef.getColumnNames();
            if (validateSchema) {
               if (!new HashSet<>(columnsinJson).equals(new HashSet<>(columns))) {
                  OUT.log(
                     Level.INFO,
                     "columns in Json {0} differs with table definition columns {1} of table [{2}]",
                     new Object[]{columnsinJson, columns, tableName}
                  );
                  throw new DataAccessException(
                     "Columns in serialized JsonObject differs for the table "
                        + tableName
                        + ".. Check whether the Tabledefinition during serialization and de-serailization is same"
                  );
               }

               for (String columnName : columns) {
                  int columnIndex = columnsinJson.indexOf(columnName);
                  String colDataTypeInJson = datatypesInJson.get(columnIndex);
                  String colDataType = tabDef.getColumnType(columnName);
                  if (!colDataType.equalsIgnoreCase(colDataTypeInJson)) {
                     OUT.log(
                        Level.INFO,
                        "datatype in Json [{0}] differs with table definition datatype [{1}] for column [{2}] of table [{3}]",
                        new Object[]{colDataTypeInJson, colDataType, columnName, tableName}
                     );
                     throw new DataAccessException(
                        "Datatype differs for the column ["
                           + columnName
                           + "] of table ["
                           + tableName
                           + "].. Check whether the Tabledefinition during serialization and de-serailization is same"
                     );
                  }
               }
            }

            JSONArray rowsArr = datajsonObject.getJSONArray(tableName);

            for (int i = 0; i < rowsArr.length(); i++) {
               JSONArray rowJA = rowsArr.getJSONArray(i);
               List rowValues = new ArrayList();
               JSONArray valJA = rowJA.getJSONArray(0);

               for (int j = 0; j < valJA.length(); j++) {
                  if (!valJA.isNull(j)) {
                     rowValues.add(valJA.get(j));
                  } else {
                     rowValues.add(null);
                  }
               }

               String tableAlias = tableName;
               if (!rowJA.isNull(4)) {
                  tableAlias = rowJA.getString(4);
               }

               Row row = new Row(tableName, tableAlias);

               for (String columnNamex : columns) {
                  int columnIndex = columnsinJson.indexOf(columnNamex);
                  if (columnIndex != -1) {
                     Object value = rowValues.get(columnIndex);
                     String colDataType = tabDef.getColumnDefinitionByName(columnNamex).getDataType();
                     if (value != null) {
                        String valueStr = value.toString();
                        if ("SCHAR".equals(colDataType) || "SBLOB".equals(colDataType)) {
                           try {
                              valueStr = JsonUtil.decryptValue((String)value);
                           } catch (Exception var34) {
                              OUT.log(Level.FINE, "Exception when handling SCHAR object", var34.getMessage());
                           }
                        }

                        try {
                           row.set(columnNamex, value instanceof UniqueValueHolder ? value : MetaDataUtil.convert(valueStr, colDataType));
                           row.setAppropOrigValue(columnNamex, valueStr);
                        } catch (Exception var35) {
                           if (valueStr.startsWith("UVH@")) {
                              if (row.get(columnNamex) instanceof UniqueValueHolder) {
                                 oldToNewUVHMapping.put(valueStr, (UniqueValueHolder)row.get(columnNamex));
                              } else {
                                 row.set(columnNamex, valueStr);
                              }
                           } else {
                              OUT.log(Level.FINE, "Exception in setting Row value ::{0}", var35.getMessage());
                              row.set(columnNamex, value);
                           }
                        }
                     } else {
                        row.set(columnNamex, value);
                     }
                  }
               }

               JSONArray dirtyArrIdx = rowJA.getJSONArray(2);
               JSONArray origValuesJA = rowJA.getJSONArray(3);

               for (int index = 0; index < dirtyArrIdx.length(); index++) {
                  int dirtyIndex = dirtyArrIdx.getInt(index);
                  String columnNamexx = columnsinJson.get(dirtyIndex - 1);
                  if (tabDef.getColumnIndex(columnNamexx) != -1) {
                     row.markAsDirty(columnNamexx);
                     if (!origValuesJA.isNull(index)) {
                        Object origValue = origValuesJA.get(index);
                        String valueStr = origValue.toString();

                        try {
                           String colDataType = tabDef.getColumnType(columnNamexx);
                           if ("SCHAR".equals(colDataType) || "SBLOB".equals(colDataType)) {
                              try {
                                 valueStr = JsonUtil.decryptValue(valueStr);
                              } catch (Exception var33) {
                                 OUT.log(Level.FINE, "Exception when handling SCHAR object", var33.getMessage());
                              }
                           }

                           row.setAppropOrigValue(columnNamexx, valueStr);
                        } catch (Exception var36) {
                           if (!valueStr.startsWith("UVH@")) {
                              OUT.log(Level.FINE, "Exception in setting Row Original value ::{0}", var36.getMessage());
                           }
                        }
                     } else {
                        row.setAppropOrigValue(columnNamexx, null);
                     }
                  }
               }

               OUT.log(Level.FINEST, "constructed row :: " + row);
               int operation = rowJA.getInt(1);
               if (operation == 1) {
                  dobj.addRow(row);
               } else if (operation == 2) {
                  dobj.updateBlindly(row);
               } else if (operation == 3) {
                  dobj.add(row);
                  dobj.deleteRowIgnoreFK(row);
               } else {
                  dobj.add(row);
               }
            }
         } catch (MetaDataException var37) {
            OUT.log(Level.INFO, "metadata exception on de-serializing JSON into DO: {0} ", (Throwable)var37);
         }
      }

      List<String> involvedTables = dobj.getModifiedTablesFor("insert");
      if (involvedTables != null) {
         HashMap tableVsActionInfo = dobj.getActionsFor("insert");

         for (String table : involvedTables) {
            ArrayList insertActionsList = (ArrayList)tableVsActionInfo.get(table);
            int insertListSize = insertActionsList.size();
            if (insertListSize > 0) {
               for (ActionInfo insertActInfo : insertActionsList) {
                  Row thisRow = insertActInfo.getValue();

                  for (String column : thisRow.getColumns()) {
                     if (thisRow.get(column) instanceof String && oldToNewUVHMapping.containsKey((String)thisRow.get(column))) {
                        thisRow.set(column, oldToNewUVHMapping.get((String)thisRow.get(column)));
                     }
                  }
               }
            }
         }
      }

      if (jsonObject.has("joins")) {
         JSONArray joinJson = jsonObject.getJSONArray("joins");

         for (Join join : QueryToJsonConverter.createNewQueryToJsonConverter().toJoins(joinJson)) {
            dobj.addJoin(join);
         }
      }

      OUT.log(Level.FINEST, "Deserialized DataObject {0} for JSONObject {1} ", new Object[]{dobj, jsonObject});
      return dobj;
   }

   private static JSONObject getMetaDataJSON(TableDefinition tabDef) throws JSONException {
      JSONObject tableMetaData = new JSONObject();
      List<String> columnnames = tabDef.getColumnNames();
      JSONArray columnNamesJA = new JSONArray();
      JSONArray colDataTypeJA = new JSONArray();

      for (String columnName : columnnames) {
         columnNamesJA.put(columnName);
         String datatype = tabDef.getColumnType(columnName);
         colDataTypeJA.put(datatype);
      }

      long metaDigest = tabDef.metaDigest();
      tableMetaData.put("columns", columnNamesJA);
      tableMetaData.put("datatype", colDataTypeJA);
      return tableMetaData;
   }

   private static JSONArray getRowJA(Row row, TableDefinition tabDef) throws JSONException {
      String tableName = row.getOriginalTableName();
      String tableAlias = row.getTableName();
      List<String> columnnames = tabDef.getColumnNames();
      JSONArray rowJA = new JSONArray();
      List values = row.getValues();
      JSONArray rowValues = new JSONArray();

      for (int i = 0; i < values.size(); i++) {
         String columnName = columnnames.get(i);
         Object value = values.get(i);
         ColumnDefinition colDef = tabDef.getColumnDefinitionByName(columnName);
         String colDataType = colDef.getDataType();
         rowValues.put(getValue(value, colDataType));
      }

      rowJA.put(0, rowValues);
      List<Integer> dirtyArr = row.getChangedColumnIndices();
      JSONArray dirtycols = new JSONArray();
      JSONArray origValuesJA = new JSONArray();
      if (dirtyArr != null) {
         for (int dirtyIndex : dirtyArr) {
            dirtycols.put(dirtyIndex);
            Object origValue = row.getOriginalValue(dirtyIndex);
            String dirtyColDataType = tabDef.getColumnType(dirtyIndex);
            origValuesJA.put(getValue(origValue, dirtyColDataType));
         }
      }

      rowJA.put(2, dirtycols);
      rowJA.put(3, origValuesJA);
      if (!tableAlias.equals(tableName)) {
         rowJA.put(4, tableAlias);
      }

      return rowJA;
   }

   private static Object getValue(Object value, String colDataType) {
      if (value instanceof ByteArrayInputStream) {
         try {
            value = IOUtils.toString((InputStream)value, (String)null);
         } catch (IOException var4) {
            var4.printStackTrace();
         }
      }

      if ("SCHAR".equals(colDataType) || "SBLOB".equals(colDataType)) {
         try {
            value = JsonUtil.encryptValue((String)value);
         } catch (Exception var3) {
            OUT.log(Level.FINE, "Exception when handling SCHAR object", var3.getMessage());
         }
      }

      if (value instanceof Date) {
         if ("DATE".equals(colDataType)) {
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
            value = formatter.format((Date)value);
         }

         if ("DATETIME".equals(colDataType) || "TIMESTAMP".equals(colDataType)) {
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            value = formatter.format((Date)value);
         }
      }

      return value;
   }

   public static DBPasswordProvider getDBPasswordProvider() throws PersistenceException {
      return getDBPasswordProvider(PersistenceInitializer.getConfigurationValue("DBName"));
   }

   public static DBPasswordProvider getDBPasswordProvider(String dbType) throws PersistenceException {
      if (dbPasswordProviderMap.get(dbType) == null) {
         String className = null;

         try {
            Properties props = PersistenceInitializer.getConfigurationProps(dbType);
            className = props.getProperty("dbpasswordprovider") != null ? props.getProperty("dbpasswordprovider") : DefaultDBPasswordProvider.class.getName();
            DBPasswordProvider dbPasswordProvider = (DBPasswordProvider)Class.forName(className).newInstance();
            dbPasswordProviderMap.put(dbType, dbPasswordProvider);
         } catch (Exception var4) {
            throw new PersistenceException("Exception while instantiating the class: " + className, var4);
         }
      }

      return dbPasswordProviderMap.get(dbType);
   }

   public static int removeOrphanRows(ForeignKeyDefinition fkDef) throws MetaDataException, QueryConstructionException, SQLException {
      int var3;
      try (Connection con = RelationalAPI.getInstance().getConnection()) {
         var3 = removeOrphanRows(RelationalAPI.getInstance().getDBAdapter(), con, fkDef);
      }

      return var3;
   }

   public static int removeOrphanRows(DBAdapter dbAdapter, Connection con, ForeignKeyDefinition fkDef) throws MetaDataException, QueryConstructionException, SQLException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(fkDef.getSlaveTableName()));

      for (String columnName : MetaDataUtil.getTableDefinitionByName(fkDef.getSlaveTableName()).getPrimaryKey().getColumnList()) {
         Column column = Column.getColumn(fkDef.getSlaveTableName(), columnName);
         sq.addSelectColumn(column);
      }

      Join join = new Join(
         fkDef.getSlaveTableName(),
         fkDef.getMasterTableName(),
         fkDef.getFkColumns().toArray(new String[fkDef.getFkColumns().size()]),
         fkDef.getFkRefColumns().toArray(new String[fkDef.getFkRefColumns().size()]),
         fkDef.getSlaveTableName(),
         fkDef.getMasterTableName() + "_alias",
         1
      );
      sq.addJoin(join);
      Criteria criteria = null;

      for (String columnName : fkDef.getFkRefColumns()) {
         Column column = Column.getColumn(fkDef.getMasterTableName() + "_alias", columnName);
         criteria = criteria == null ? new Criteria(column, null, 0) : criteria.and(column, null, 0);
      }

      if (criteria != null) {
         for (String columnName : fkDef.getFkColumns()) {
            if (MetaDataUtil.getTableDefinitionByName(fkDef.getSlaveTableName()).getColumnDefinitionByName(columnName).isNullable()) {
               Column column = Column.getColumn(fkDef.getSlaveTableName(), columnName);
               criteria = criteria.and(column, null, 1);
            }
         }
      }

      DeleteQuery dq = new DeleteQueryImpl(fkDef.getSlaveTableName());
      dq.addJoin(join);
      dq.setCriteria(criteria);
      String sql = dbAdapter.getSQLGenerator().getSQLForDelete(dq);

      int var12;
      try (Statement statement = con.createStatement()) {
         OUT.fine("Query to be executed :: " + sql);
         int affectedRows = dbAdapter.executeUpdate(statement, sql);
         OUT.fine("No of rows affected ::: " + affectedRows);
         var12 = affectedRows;
      }

      return var12;
   }

   public static List<String> getEncryptedSqlServerProps() {
      if (sqlServerKeys == null) {
         sqlServerKeys = new ArrayList<>();
         sqlServerKeys.add("certificate.name");
         sqlServerKeys.add("certificate.subject");
         sqlServerKeys.add("symmetrickey.name");
         sqlServerKeys.add("masterkey.password");
         sqlServerKeys = Collections.unmodifiableList(sqlServerKeys);
      }

      return sqlServerKeys;
   }

   public static List<String> getEncryptedConfigurations() {
      if (configurations == null) {
         configurations = new ArrayList<>();
         configurations.add("ECTag");
         configurations.add("LVInstance");
         configurations = Collections.unmodifiableList(configurations);
      }

      return configurations;
   }

   public static String getEnDecryptionValueHandler(String property) {
      String className = null;
      if (PersistenceInitializer.getConfigurationProps("EnDecryptionHandler") != null) {
         Properties props = PersistenceInitializer.getConfigurationProps("EnDecryptionHandler");
         if (props.get(property) != null && !props.getProperty(property).isEmpty()) {
            className = props.getProperty(property);
         }
      }

      if (className == null) {
         String enDecryptionHandler = PersistenceInitializer.getConfigurationValue("EnDecryptionHandler");
         if (enDecryptionHandler != null && !enDecryptionHandler.isEmpty()) {
            className = enDecryptionHandler;
         }
      }

      return className;
   }
}
