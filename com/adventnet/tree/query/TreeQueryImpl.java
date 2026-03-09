package com.adventnet.tree.query;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.tree.TreeManagerUtility;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeQueryImpl extends SelectQueryImpl implements TreeQuery {
   private String treeType;
   private Row treeIdentifier;
   private int depth;
   private Row startingParentKey;
   private HashMap selectQueries = new HashMap();
   private ArrayList sortColumns = new ArrayList();
   private DataObject tdef;
   private boolean compiled = false;

   public TreeQueryImpl(String treeType, Row treeIdentifier, Row startingParentKey, int depth) {
      this.treeType = treeType;
      this.treeIdentifier = treeIdentifier;
      this.depth = depth;
      this.startingParentKey = startingParentKey;
   }

   public void addSelectColumn(Column column) {
      throw new IllegalArgumentException("Criteria are not alowed ");
   }

   public void addSelectColumns(List columns) {
      throw new IllegalArgumentException("Criteria are not alowed ");
   }

   public void addSortColumns(List columns) {
      this.sortColumns.addAll(columns);
   }

   public void addSortColumn(SortColumn column) {
      this.sortColumns.add(column);
   }

   public void addJoin(Join join) {
      throw new IllegalArgumentException("Criteria are not alowed ");
   }

   @Override
   public void setSelectQuery(SelectQuery selectQuery) {
      Table table = (Table)selectQuery.getTableList().get(0);
      this.selectQueries.put(table.getTableName(), selectQuery);
   }

   @Override
   public SelectQuery getSelectQuery(String tableName) {
      SelectQuery sq = (SelectQuery)this.selectQueries.get(tableName);
      if (sq == null) {
         sq = new SelectQueryImpl(Table.getTable(tableName));
         sq.addSelectColumn(Column.getColumn(tableName, "*"));
      }

      return sq;
   }

   @Override
   public void compile(DataObject tdef) throws QueryConstructionException, MetaDataException, DataAccessException {
      if (!this.compiled) {
         this.compiled = true;
         this.tdef = tdef;
         List filteredTables = this.formFilteredTables(tdef);
         String baseTreeNodeTable = TreeManagerUtility.getBaseTreeNodeTable(tdef);
         this.setBaseTable(Table.getTable(baseTreeNodeTable));

         try {
            String parentTableName = null;
            String parentTreeNodeTableName = null;
            if (this.startingParentKey != null) {
               parentTableName = this.startingParentKey.getTableName();
               parentTreeNodeTableName = TreeManagerUtility.getTreeNodeTable(tdef, parentTableName);
            }

            super.addJoin(
               new Join(
                  Table.getTable(baseTreeNodeTable),
                  Table.getTable(TreeManagerUtility.getTreeInfoTable(tdef), "A1"),
                  new String[]{"NODEID"},
                  new String[]{"DESCENDANTID"},
                  2
               )
            );
            super.addJoin(
               new Join(
                  Table.getTable(TreeManagerUtility.getTreeInfoTable(tdef), "A1"),
                  Table.getTable(TreeManagerUtility.getTreeInfoTable(tdef), "A2"),
                  new String[]{"DESCENDANTID"},
                  new String[]{"DESCENDANTID"},
                  2
               )
            );
            if (this.startingParentKey != null) {
               super.addJoin(
                  new Join(
                     Table.getTable(TreeManagerUtility.getTreeInfoTable(tdef), "A1"),
                     Table.getTable(parentTreeNodeTableName, "STP"),
                     new String[]{"ANCESTORID"},
                     new String[]{"NODEID"},
                     1
                  )
               );
            }
         } catch (Exception var14) {
            Logger.getLogger(this.getClass().getName()).log(Level.FINER, "Exception while compiling TreeQuery: ", (Throwable)var14);
            throw new QueryConstructionException("Exception while compiling TreeQuery: ", var14);
         }

         int size = 0;
         if (filteredTables != null) {
            size = filteredTables.size();
         }

         for (int i = 0; i < size; i++) {
            String tableName = (String)filteredTables.get(i);
            String treeNodeTable = TreeManagerUtility.getTreeNodeTable(tdef, tableName);
            Join baseVsTreeNodeJoin = new Join(
               Table.getTable(baseTreeNodeTable), Table.getTable(treeNodeTable), new String[]{"NODEID"}, new String[]{"NODEID"}, 1
            );
            super.addJoin(baseVsTreeNodeJoin);
            super.addSelectColumn(Column.getColumn(treeNodeTable, "*"));
            String[] keyColumns = TreeManagerUtility.getKeyColumns(tableName);
            Join treeNodeVsTable = new Join(Table.getTable(treeNodeTable), Table.getTable(tableName), keyColumns, keyColumns, 1);
            super.addJoin(treeNodeVsTable);
         }

         super.addSelectColumn(Column.getColumn(baseTreeNodeTable, "NODEID"));
         super.addSelectColumn(Column.getColumn("A2", "*"));
         super.addSelectColumn(Column.getColumn("A1", "*"));
         super.addSortColumn(new SortColumn("A1", "NODELEVEL", true));
         if (this.sortColumns.size() > 0) {
            super.addSortColumns(this.sortColumns);
         } else if (TreeManagerUtility.getSiblingOrdered(tdef)) {
            super.addSortColumn(new SortColumn(TreeManagerUtility.getBaseTreeNodeTable(tdef), "NODEINDEX", true));
         }

         Criteria actualCriteria = null;
         int i = 0;
         Iterator iter = tdef.getRows("TablesInTree");

         while (iter.hasNext()) {
            Row tableInTree = (Row)iter.next();
            String tableName = (String)tableInTree.get(3);
            SelectQuery sq = this.getSelectQuery(tableName);
            SelectQuery modifiedSelectQuery = this.modifySelectQuery((SelectQuery)sq.clone(), tableName, ++i);
            Criteria sqCriteria = modifiedSelectQuery.getCriteria();
            super.addSelectColumns(modifiedSelectQuery.getSelectColumns());

            for (int j = 0; j < modifiedSelectQuery.getJoins().size(); j++) {
               super.addJoin((Join)modifiedSelectQuery.getJoins().get(j));
            }

            if (actualCriteria == null) {
               actualCriteria = sqCriteria;
            } else {
               actualCriteria = actualCriteria.or(sqCriteria);
            }
         }

         if (actualCriteria == null) {
            actualCriteria = this.getTreeCriteria();
         } else {
            actualCriteria = actualCriteria.and(this.getTreeCriteria());
         }

         super.setCriteria(actualCriteria);
      }
   }

   private Criteria getTreeCriteria() throws QueryConstructionException, MetaDataException, DataAccessException {
      Criteria criteria = TreeManagerUtility.getTreeIdentifierAsCriteria(this.tdef, this.treeIdentifier);
      criteria = criteria.and(Column.getColumn("A2", "NODELEVEL"), new Integer(1), 0);
      TableDefinition tableDefinition = null;
      if (this.startingParentKey != null) {
         String tableName = this.startingParentKey.getTableName();
         Criteria first = TreeManagerUtility.getStartingParentAsCriteria(tableName, "STP", this.startingParentKey);
         String[] keyColumns = TreeManagerUtility.getKeyColumns(tableName);
         Criteria second = new Criteria(Column.getColumn("STP", keyColumns[0]), null, 0);

         for (int i = 0; i < keyColumns.length; i++) {
            second = second.and(
               new Criteria(
                  Column.getColumn(TreeManagerUtility.getTreeNodeTable(this.tdef, tableName), keyColumns[i]), this.startingParentKey.get(keyColumns[i]), 0
               )
            );
         }

         first = first.or(second);
         criteria = criteria.and(first);
      } else {
         criteria = criteria.and(Column.getColumn("A1", "ANCESTORID"), new Integer(-1), 0);
      }

      return criteria;
   }

   private SelectQuery modifySelectQuery(SelectQuery sq, String tableName, int i) throws QueryConstructionException, MetaDataException {
      SelectQuery modifiedSelectQuery = null;
      List tableList = sq.getTableList();
      Table baseTable = (Table)tableList.get(0);
      SelectQuery var17 = new SelectQueryImpl(baseTable);
      new Properties();

      for (int j = 0; j < sq.getJoins().size(); j++) {
         Join join = (Join)sq.getJoins().get(j);
         int num = join.getNumberOfColumns();
         String[] baseColumns = new String[num];
         String[] refColumns = new String[num];

         for (int k = 0; k < num; k++) {
            baseColumns[k] = join.getBaseTableColumn(k);
            refColumns[k] = join.getReferencedTableColumn(k);
         }

         String baseTableAlias = join.getBaseTableAlias();
         String referencedTableAlias = join.getReferencedTableAlias();
         var17.addJoin(
            new Join(
               Table.getTable(join.getBaseTableName(), baseTableAlias),
               Table.getTable(join.getReferencedTableName(), referencedTableAlias),
               baseColumns,
               refColumns,
               1
            )
         );
         if (join.getJoinType() == 2) {
            String pkColumn1 = TreeManagerUtility.getKeyColumns(join.getReferencedTableName())[0];
            Criteria pkColumn1Criteria = new Criteria(Column.getColumn(referencedTableAlias, pkColumn1), null, 1);
            if (sq.getCriteria() == null) {
               sq.setCriteria(pkColumn1Criteria);
            } else {
               pkColumn1Criteria = pkColumn1Criteria.and(sq.getCriteria());
               sq.setCriteria(pkColumn1Criteria);
            }
         }
      }

      Criteria cr = sq.getCriteria();
      if (cr == null) {
         cr = this.getDummyCriteria(tableName);
      }

      var17.setCriteria(cr);
      if (sq.getSelectColumns().contains(Column.getColumn(null, "*"))) {
         for (int l = 0; l < sq.getTableList().size(); l++) {
            String tableAlias = ((Table)sq.getTableList().get(l)).getTableAlias();
            var17.addSelectColumn(Column.getColumn(tableAlias, "*"));
         }
      } else {
         var17.addSelectColumns(sq.getSelectColumns());
      }

      return var17;
   }

   private Criteria getDummyCriteria(String tableName) throws QueryConstructionException, MetaDataException {
      Criteria cr = null;
      String pkColumn1 = TreeManagerUtility.getKeyColumns(tableName)[0];
      ColumnDefinition cdef = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(pkColumn1);
      if (!cdef.getDataType().equals("INTEGER") && !cdef.getDataType().equals("BIGINT")) {
         cr = new Criteria(Column.getColumn(tableName, pkColumn1), "*", 2);
      } else {
         cr = new Criteria(Column.getColumn(tableName, pkColumn1), new Integer(-10), 5);
      }

      return cr;
   }

   @Override
   public boolean isCompiled() {
      return this.compiled;
   }

   @Override
   public Row getTreeIdentifier() {
      return this.treeIdentifier;
   }

   @Override
   public DataObject getTreeDefinition() {
      return this.tdef;
   }

   @Override
   public void setTreeDefinition(DataObject tdef) {
      this.tdef = tdef;
   }

   @Override
   public Row getStartingParentKey() {
      return this.startingParentKey;
   }

   @Override
   public TreeQuery getTreeQuery(Row startingParentKey1) {
      TreeQueryImpl tq = new TreeQueryImpl(this.treeType, this.treeIdentifier, startingParentKey1, this.depth);
      tq.selectQueries = cloneHashMap(this.selectQueries);
      tq.sortColumns = (ArrayList)this.sortColumns.clone();
      tq.compiled = false;
      return tq;
   }

   @Override
   public synchronized Object clone() {
      TreeQueryImpl tqi = (TreeQueryImpl)super.clone();
      tqi.treeType = this.treeType;
      tqi.treeIdentifier = this.treeIdentifier;
      tqi.startingParentKey = this.startingParentKey;
      tqi.selectQueries = cloneHashMap(this.selectQueries);
      tqi.sortColumns = (ArrayList)this.sortColumns.clone();
      return tqi;
   }

   private static HashMap cloneHashMap(HashMap selectQueries) {
      HashMap map = new HashMap(selectQueries.size());

      for (String key : selectQueries.keySet()) {
         SelectQuery sq = (SelectQuery)((SelectQuery)selectQueries.get(key)).clone();
         map.put(key, sq);
      }

      return map;
   }

   ArrayList formFilteredTables(DataObject tdef) throws DataAccessException {
      ArrayList ff = new ArrayList();
      Iterator iter = tdef.getRows("TablesInTree");

      while (iter.hasNext()) {
         Row tableInTree = (Row)iter.next();
         String tableName = (String)tableInTree.get("TABLENAME");
         ff.add(tableName);
      }

      return ff;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      if (this.isCompiled()) {
         buf.append("\n<TREEQUERY>");
         buf.append("\n  <COMPILED>" + this.isCompiled() + "</COMPILED>");
         buf.append("\n  " + super.toString().replaceAll("\n", "\n    "));
         buf.append("\n  " + this.selectQueries.toString().replaceAll("\n", "\n    "));
         buf.append("\n</TREEQUERY>");
         return buf.toString();
      } else {
         buf.append("\n<TREEQUERY>");
         buf.append("\n  <COMPILED>" + this.isCompiled() + "</COMPILED>");
         if (this.startingParentKey != null) {
            buf.append("\n  <STARTING PARENT>");
            buf.append("\n    " + this.startingParentKey.toString().replaceAll("\n", "\n    "));
            buf.append("\n  </STARTING PARENT>");
         } else {
            buf.append("\n  <STARTING PARENT>null</STARTING PARENT>");
         }

         buf.append("\n  <TREE IDENTIFIER>");
         buf.append("\n    " + this.treeIdentifier.toString().replaceAll("\n", "\n    "));
         buf.append("  </TREE IDENTIFIER>");
         buf.append("\n  " + this.selectQueries.toString().replaceAll("\n", "\n    "));
         buf.append("\n</TREEQUERY>");
         return buf.toString();
      }
   }

   @Override
   public String getTreeType() {
      return this.treeType;
   }

   public HashMap getSelectQueries() {
      return this.selectQueries;
   }

   @Override
   public int getDepth() {
      return this.depth;
   }

   @Override
   public boolean equals(Object object) {
      if (object == null) {
         return false;
      } else if (this == object) {
         return true;
      } else if (!(object instanceof TreeQueryImpl)) {
         return false;
      } else {
         TreeQueryImpl passedSQ = (TreeQueryImpl)object;
         return !super.equals(passedSQ)
            ? false
            : this.treeType.equals(passedSQ.treeType)
               && this.equals(this.treeIdentifier, passedSQ.treeIdentifier)
               && this.depth == passedSQ.depth
               && this.equals(this.startingParentKey, passedSQ.startingParentKey)
               && this.selectQueries.equals(passedSQ.selectQueries)
               && this.sortColumns.equals(passedSQ.sortColumns)
               && this.equals(this.tdef, passedSQ.tdef)
               && this.compiled == passedSQ.compiled;
      }
   }

   private boolean equals(Object o1, Object o2) {
      if (o1 == o2) {
         return true;
      } else {
         return o1 != null && o2 != null ? o1.equals(o2) : false;
      }
   }
}
