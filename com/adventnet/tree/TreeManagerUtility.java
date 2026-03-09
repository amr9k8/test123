package com.adventnet.tree;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeManagerUtility {
   static Logger logger = Logger.getLogger(TreeManagerUtility.class.getName());

   public static void safeClose(DataSet ds) {
      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void safeClose(ResultSet ds) {
      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void safeClose(Statement ds) {
      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void safeClose(Connection conn) {
      try {
         conn.close();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Criteria getTreeIdentifierAsCriteria(DataObject tdef, Row treeIdentifier) throws QueryConstructionException, DataAccessException {
      Criteria criteria = null;
      String[] treeIdentifierColumnNames = getTreeIdentifierColumns(tdef);
      String baseTreeNodeTable = getBaseTreeNodeTable(tdef);

      for (String columnName : treeIdentifierColumnNames) {
         Object value = treeIdentifier.get(columnName);
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn(baseTreeNodeTable, columnName), value, 0);
         } else {
            criteria = criteria.and(Column.getColumn(baseTreeNodeTable, columnName), value, 0);
         }
      }

      return criteria;
   }

   public static Criteria getStartingParentAsCriteria(String parentTableName, String parentTreeNodeTableName, Row startingParentKey) throws QueryConstructionException, MetaDataException {
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(parentTableName);
      PrimaryKeyDefinition pk = tableDefinition.getPrimaryKey();
      List columnNames = startingParentKey.getPKColumns();
      Criteria criteria = null;

      for (int i = 0; i < columnNames.size(); i++) {
         String columnName = (String)columnNames.get(i);
         Object obj = startingParentKey.get(columnName);
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn(parentTreeNodeTableName, columnName), obj, 0);
         } else {
            criteria = criteria.and(Column.getColumn(parentTreeNodeTableName, columnName), obj, 0);
         }
      }

      return criteria;
   }

   public static Criteria getStartingParentAsCriteria(Row startingParentKey, DataObject tdef) throws QueryConstructionException, DataAccessException {
      String parentTableName = startingParentKey.getTableName();
      String parentTreeNodeTableName = getTreeNodeTable(tdef, parentTableName);
      List columnNames = startingParentKey.getPKColumns();
      Criteria criteria = null;

      for (int i = 0; i < columnNames.size(); i++) {
         String columnName = (String)columnNames.get(i);
         Object obj = startingParentKey.get(columnName);
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn(parentTreeNodeTableName, columnName), obj, 0);
         } else {
            criteria = criteria.and(Column.getColumn(parentTreeNodeTableName, columnName), obj, 0);
         }
      }

      return criteria;
   }

   public static Criteria getPreparedStatementCriteria(String treeNodeTable, String associatedTable) throws MetaDataException {
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(associatedTable);
      PrimaryKeyDefinition pk = tableDefinition.getPrimaryKey();
      List columnNames = pk.getColumnList();
      Criteria criteria = null;

      for (int i = 0; i < columnNames.size(); i++) {
         String columnName = (String)columnNames.get(i);
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn(treeNodeTable, columnName), QueryConstants.PREPARED_STMT_CONST, 0);
         } else {
            criteria = criteria.and(Column.getColumn(treeNodeTable, columnName), QueryConstants.PREPARED_STMT_CONST, 0);
         }
      }

      return criteria;
   }

   public static String[] getKeyColumns(String tableName) throws QueryConstructionException, MetaDataException {
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
      PrimaryKeyDefinition pkd = tableDefinition.getPrimaryKey();
      List columnNames = pkd.getColumnList();
      String[] keyColumns = new String[columnNames.size()];
      return columnNames.toArray(keyColumns);
   }

   public static boolean compare(Row startingParent1, Row startingParent2) throws QueryConstructionException, MetaDataException {
      if (!startingParent2.getTableName().equals(startingParent1.getTableName())) {
         return false;
      } else {
         String parentTableName = startingParent1.getTableName();
         TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(parentTableName);
         PrimaryKeyDefinition pk = tableDefinition.getPrimaryKey();
         List columnNames = pk.getColumnList();

         for (int i = 0; i < columnNames.size(); i++) {
            String columnName = (String)columnNames.get(i);
            Object obj1 = startingParent1.get(columnName);
            Object obj2 = startingParent2.get(columnName);
            if (!obj1.equals(obj2)) {
               return false;
            }
         }

         return true;
      }
   }

   public static boolean compare(DataObject tdef, Row treeId1, Row treeId2) throws QueryConstructionException, DataAccessException {
      if (!treeId2.getTableName().equals(treeId1.getTableName())) {
         logger.severe("######## TreeidentifierClass did not match this should not occur");
         return false;
      } else {
         String[] treeIdentifierColumnNames = getTreeIdentifierColumns(tdef);
         String baseTreeNodeTable = getBaseTreeNodeTable(tdef);

         for (String columnName : treeIdentifierColumnNames) {
            Object value1 = treeId1.get(columnName);
            Object value2 = treeId2.get(columnName);
            if (!value2.equals(value1)) {
               return false;
            }
         }

         return true;
      }
   }

   public static String[] getTreeIdentifierColumns(DataObject tdef) throws DataAccessException {
      ArrayList v = new ArrayList();
      Iterator iter = tdef.getRows("TreeIdentifierColumns");

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         v.add(row.get(2));
      }

      String[] treeIdentifierColumnNames = new String[v.size()];
      return v.toArray(treeIdentifierColumnNames);
   }

   static Object getFromBase(DataObject tdef, String columnName) throws DataAccessException {
      Row row = tdef.getFirstRow("TreeDefinition");
      return row.get(columnName);
   }

   public static String getBaseTreeNodeTable(DataObject tdef) throws DataAccessException {
      return (String)getFromBase(tdef, "BASETREENODETABLE");
   }

   public static String getTreeInfoTable(DataObject tdef) throws DataAccessException {
      return (String)getFromBase(tdef, "TREEINFOTABLE");
   }

   public static String getTreeType(DataObject tdef) throws DataAccessException {
      return (String)getFromBase(tdef, "TREETYPE");
   }

   public static String getTreeNodeTable(DataObject tdef, String tableName) throws DataAccessException {
      Row condition = new Row("TablesInTree");
      condition.set(3, tableName);
      Iterator iter = tdef.getRows("TablesInTree");

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         if (row.get(3).equals(tableName)) {
            return (String)row.get(2);
         }
      }

      return null;
   }

   public static boolean getSiblingOrdered(DataObject tdef) throws DataAccessException {
      return (Boolean)getFromBase(tdef, "SIBLINGORDERED");
   }

   public static DataObject getTreeDefinition(String treeType) throws TreeException {
      try {
         Persistence persistence = (Persistence)BeanUtil.lookup("Persistence");
         SelectQuery sq = new SelectQueryImpl(Table.getTable("TreeDefinition"));
         sq.addJoin(new Join(Table.getTable("TreeDefinition"), Table.getTable("TablesInTree"), new String[]{"TREEID"}, new String[]{"TREEID"}, 2));
         sq.addJoin(new Join(Table.getTable("TreeDefinition"), Table.getTable("TreeIdentifierColumns"), new String[]{"TREEID"}, new String[]{"TREEID"}, 2));
         Criteria condition = new Criteria(Column.getColumn("TreeDefinition", "TREETYPE"), treeType, 0);
         sq.addSelectColumn(Column.getColumn("TreeDefinition", "*"));
         sq.addSelectColumn(Column.getColumn("TablesInTree", "*"));
         sq.addSelectColumn(Column.getColumn("TreeIdentifierColumns", "*"));
         sq.setCriteria(condition);
         DataObject tdef = persistence.get(sq);
         logger.log(Level.FINEST, "Tree definition got is {0}", tdef);
         return tdef;
      } catch (Exception var5) {
         throw new TreeException(var5);
      }
   }

   public static String[] getTablesInTree(DataObject tdef) throws DataAccessException {
      new Row("TablesInTree");
      ArrayList list = new ArrayList();
      Iterator iter = tdef.getRows("TablesInTree");

      while (iter.hasNext()) {
         Row row = (Row)iter.next();
         list.add(row.get(3));
      }

      String[] tableNames = new String[list.size()];
      return list.toArray(tableNames);
   }
}
