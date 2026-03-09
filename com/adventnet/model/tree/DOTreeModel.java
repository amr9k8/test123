package com.adventnet.model.tree;

import com.adventnet.beans.rangenavigator.events.NavigationListener;
import com.adventnet.beans.treetable.TreeTableModel;
import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import com.adventnet.customview.CustomViewManager;
import com.adventnet.customview.CustomViewManagerUser;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.idioms.treetablenavigator.TreeTableNavigatorModel;
import com.adventnet.model.Model;
import com.adventnet.persistence.DataObject;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.query.TreeQuery;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Vector;
import javax.swing.tree.DefaultTreeModel;

public class DOTreeModel extends DefaultTreeModel implements Model, Cloneable, CustomViewManagerUser, TreeTableNavigatorModel {
   protected TreeQuery query;
   private int columnCount;
   private Column[] columns;
   CustomViewManager customViewManager;
   CustomViewRequest customViewRequest;
   private transient DataObject fullDataObject;
   SortColumn[] viewSortedColumns;
   SortColumn[] modelSortedColumns;
   long endIndex;
   long pageLength;
   long startIndex = 1L;
   long totalRecordCount = 1L;

   public DOTreeModel(HierarchyNode rootNode, TreeQuery treeQuery, DataObject fullDataObject) throws Exception {
      super(rootNode);
      this.query = treeQuery;
      if (this.root != null) {
         this.endIndex = this.pageLength = this.root.getChildCount();
         if (this.pageLength == 0L) {
            this.pageLength = 5L;
         }
      }

      this.fullDataObject = fullDataObject;
   }

   public DataObject getDataObjectForAllNodes() {
      return this.fullDataObject;
   }

   public void setColumns(Column[] columns) {
      this.columns = columns;
      this.columnCount = columns.length;
   }

   public Column[] getColumns() {
      return this.columns;
   }

   private void init() throws Exception {
      String[] tableNames = TreeManagerUtility.getTablesInTree(this.query.getTreeDefinition());
      ArrayList columnNameList = new ArrayList();
      columnNameList.add(new Column("DUMMY", ""));

      for (int i = 0; i < tableNames.length; i++) {
         SelectQuery sq = this.query.getSelectQuery(tableNames[i]);

         for (int j = 0; j < sq.getSelectColumns().size(); j++) {
            Column column = (Column)sq.getSelectColumns().get(j);
            if (column.getColumnAlias().equals("*")) {
               TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(this.getTableName(column.getTableAlias(), sq));
               List columnList = tableDef.getColumnList();

               for (int k = 0; k < columnList.size(); k++) {
                  ColumnDefinition clDef = (ColumnDefinition)columnList.get(k);
                  columnNameList.add(Column.getColumn(clDef.getTableName(), clDef.getColumnName()));
               }
            } else {
               columnNameList.add(sq.getSelectColumns().get(j));
            }
         }
      }

      this.columns = new Column[columnNameList.size()];
      this.columns = columnNameList.toArray(this.columns);
      this.columnCount = this.columns.length;
   }

   private String getTableName(String tableAlias, SelectQuery sq) throws TreeException {
      for (int i = 0; i < sq.getTableList().size(); i++) {
         Table table = (Table)sq.getTableList().get(i);
         if (table.getTableAlias().equals(tableAlias)) {
            return table.getTableName();
         }
      }

      throw new TreeException("Invalid Table Alias " + tableAlias);
   }

   @Override
   public void fireTreeStructureChanged(Object source, Object[] path, int[] childIndices, Object[] children) {
      super.fireTreeStructureChanged(source, path, childIndices, children);
   }

   @Override
   public void fireTreeNodesChanged(Object source, Object[] path, int[] childIndices, Object[] children) {
      super.fireTreeNodesChanged(source, path, childIndices, children);
   }

   @Override
   public void fireTreeNodesInserted(Object source, Object[] path, int[] childIndices, Object[] children) {
      super.fireTreeNodesInserted(source, path, childIndices, children);
   }

   @Override
   public void fireTreeNodesRemoved(Object source, Object[] path, int[] childIndices, Object[] children) {
      super.fireTreeNodesRemoved(source, path, childIndices, children);
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      DOTreeModel obj = (DOTreeModel)super.clone();
      obj.query = (TreeQuery)this.query.clone();
      return obj;
   }

   @Override
   public String toString() {
      return " " + super.toString() + "\n" + TreeModelData.getString((HierarchyNode)this.getRoot());
   }

   public Object getValueAt(Object node, int column) {
      try {
         DataObject doo = ((HierarchyNode)node).getDataObject();
         Vector values = new Vector();
         Column columnObject = this.columns[column];
         Iterator iter = doo.get(columnObject.getTableAlias(), columnObject.getColumnName());

         while (iter.hasNext()) {
            values.add(iter.next());
         }

         if (values.size() == 0) {
            return null;
         } else {
            return values.size() == 1 ? values.get(0) : values;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public String getColumnName(int column) {
      return this.columns[column].getColumnAlias() != null ? this.columns[column].getColumnAlias() : this.columns[column].getColumnName();
   }

   public int getColumnCount() {
      return this.columnCount;
   }

   public Class getColumnClass(int column) {
      return column == 0 ? TreeTableModel.class : String.class;
   }

   public boolean isCellEditable(Object node, int column) {
      return column == 0;
   }

   public void setValueAt(Object aValue, Object node, int column) {
      throw new UnsupportedOperationException("Modification is not supported");
   }

   public void sortView(Object object, SortColumn[] sortColumns) throws ModelException {
      this.viewSortedColumns = sortColumns;
   }

   public SortColumn[] getViewSortedColumns() {
      return this.viewSortedColumns;
   }

   public void sortModel(Object object, SortColumn[] sortColumns) throws ModelException {
      this.modelSortedColumns = sortColumns;
   }

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedColumns;
   }

   public void addNavigationListener(NavigationListener listener) {
   }

   public long getEndIndex() {
      return this.endIndex;
   }

   public long getPageLength() {
      return this.pageLength;
   }

   public long getStartIndex() {
      return this.startIndex;
   }

   public long getTotalRecordsCount() {
      return this.totalRecordCount;
   }

   public void removeNavigationListener(NavigationListener listener) {
   }

   public void setPageLength(long length) {
      this.pageLength = length;
   }

   public void showRange(long from, long to) {
   }

   @Override
   public void setCustomViewManager(CustomViewManager customViewManager) {
      this.customViewManager = customViewManager;
   }

   @Override
   public void setCustomViewRequest(CustomViewRequest customViewRequest) {
      this.customViewRequest = customViewRequest;
   }
}
