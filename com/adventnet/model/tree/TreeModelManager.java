package com.adventnet.model.tree;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.tree.DefaultHierarchyNode;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.query.TreeQuery;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeModelManager {
   Logger logger = Logger.getLogger(this.getClass().getName());
   static TreeModelManager manager;

   protected TreeModelManager() throws Exception {
   }

   public static TreeModelManager getInstance() throws TreeException {
      if (manager == null) {
         try {
            manager = new TreeModelManager();
         } catch (Exception var1) {
            throw new TreeException("cannot construct model manager ", var1);
         }
      }

      return manager;
   }

   public DOTreeModel getModel(TreeQuery treeQuery) throws TreeException {
      if (!treeQuery.isCompiled()) {
         throw new TreeException("TreeQuery has not been compiled");
      } else {
         try {
            treeQuery = (TreeQuery)RelationalAPI.getInstance().getModifiedQuery(treeQuery);
            Integer rootLevel = new Integer(-1);
            String baseTableName = ((Table)treeQuery.getTableList().get(0)).getTableName();
            WritableDataObject treeData = (WritableDataObject)DataAccess.get(treeQuery);
            List dataObjects = treeData.getDataObjects();
            HierarchyNode rootNode = null;
            ArrayList descendantIDs = this.getDescendantIDs(treeData, treeQuery);
            ArrayList anscestorIDs = this.getAncestorIDs(treeData, treeQuery);
            HashMap nodeVsID = new HashMap();
            if (descendantIDs.size() == 0) {
               DOTreeModel dom = new DOTreeModel(null, treeQuery, treeData);
               this.setColumns(dom, treeQuery);
               return dom;
            } else {
               if (!anscestorIDs.get(0).equals(new Long(-1L))) {
                  int index = descendantIDs.indexOf(anscestorIDs.get(0));
                  if (index != -1) {
                     Object desID = descendantIDs.remove(index);
                     Object ansID = anscestorIDs.remove(index);
                     descendantIDs.add(0, desID);
                     anscestorIDs.add(0, ansID);
                  }
               }

               int size = descendantIDs.size();

               for (int i = 0; i < size; i++) {
                  Long descendantID = (Long)descendantIDs.get(i);
                  Long anscestorID = (Long)anscestorIDs.get(i);
                  DataObject doo = this.getDataObject(dataObjects, descendantID, baseTableName);
                  this.logger.log(Level.FINER, "DataObject formed is  :{0}", doo);
                  HierarchyNode des = new DefaultHierarchyNode();
                  des.setNodeID(descendantID);
                  des.setDataObject(doo);
                  nodeVsID.put(descendantID, des);
                  Row keyRow = null;
                  Iterator iter = treeQuery.getTreeDefinition().getRows("TablesInTree");

                  while (iter.hasNext()) {
                     Row tableInTree = (Row)iter.next();
                     String tableName = (String)tableInTree.get(3);
                     if (doo.containsTable(tableName)) {
                        keyRow = doo.getFirstRow(tableName);
                        break;
                     }
                  }

                  if (keyRow == null) {
                     throw new TreeException("KEY ROW CANNOT BE FOUND.... ");
                  }

                  des.setKey(keyRow);
                  if (i == 0) {
                     rootNode = des;
                     rootLevel = (Integer)des.getDataObject().getFirstRow("A1").get("NODELEVEL");
                  } else {
                     HierarchyNode parent = (HierarchyNode)nodeVsID.get(anscestorID);
                     if (parent != null) {
                        parent.add(des);
                        des.setParentKey(parent.getKey());
                     } else {
                        this.logger.log(Level.FINER, " parent node for child node : {0} does not exists", des);
                     }
                  }
               }

               if (treeQuery.getStartingParentKey() == null) {
                  if (rootLevel == 1) {
                     DOTreeModel dom = new DOTreeModel(rootNode, treeQuery, treeData);
                     this.setColumns(dom, treeQuery);
                     return dom;
                  } else {
                     DOTreeModel dom = new DOTreeModel(null, treeQuery, treeData);
                     this.setColumns(dom, treeQuery);
                     return dom;
                  }
               } else if (this.comparePK(rootNode.getKey(), treeQuery.getStartingParentKey())) {
                  DOTreeModel dom = new DOTreeModel(rootNode, treeQuery, treeData);
                  this.setColumns(dom, treeQuery);
                  return dom;
               } else {
                  DOTreeModel dom = new DOTreeModel(null, treeQuery, treeData);
                  this.setColumns(dom, treeQuery);
                  return dom;
               }
            }
         } catch (Exception var20) {
            throw new TreeException(var20);
         }
      }
   }

   private void setColumns(DOTreeModel dom, TreeQuery treeQuery) throws Exception {
      String[] tableNames = TreeManagerUtility.getTablesInTree(treeQuery.getTreeDefinition());
      ArrayList columnNameList = new ArrayList();

      for (int i = 0; i < tableNames.length; i++) {
         SelectQuery sq = treeQuery.getSelectQuery(tableNames[i]);
         sq = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery(sq);

         for (int j = 0; j < sq.getSelectColumns().size(); j++) {
            Column column = (Column)sq.getSelectColumns().get(j);
            columnNameList.add(sq.getSelectColumns().get(j));
         }
      }

      Column[] columns = new Column[columnNameList.size()];
      columns = columnNameList.toArray(columns);
      dom.setColumns(columns);
   }

   private ArrayList getDescendantIDs(DataObject treeData, TreeQuery tq) throws Exception {
      ArrayList descendantIDs = new ArrayList();
      Iterator iter = treeData.get(TreeManagerUtility.getBaseTreeNodeTable(tq.getTreeDefinition()), "NODEID");

      while (iter.hasNext()) {
         descendantIDs.add(iter.next());
      }

      return descendantIDs;
   }

   private ArrayList getAncestorIDs(DataObject treeData, TreeQuery tq) throws Exception {
      ArrayList anscestorIDs = new ArrayList();
      Iterator iter = treeData.get("A2", "ANCESTORID");

      while (iter.hasNext()) {
         anscestorIDs.add(iter.next());
      }

      return anscestorIDs;
   }

   DataObject getDataObject(List dataObjects, Long descendantID, String baseTableName) throws Exception {
      for (int i = 0; i < dataObjects.size(); i++) {
         DataObject doo = (DataObject)dataObjects.get(i);
         if (doo.getFirstRow(baseTableName).get("NODEID").equals(descendantID)) {
            return doo;
         }
      }

      return null;
   }

   boolean comparePK(Row key1, Row key2) {
      if (!key1.getTableName().equals(key2.getTableName())) {
         return false;
      } else {
         for (int i = 0; i < key1.getPKColumns().size(); i++) {
            String columnName = (String)key1.getPKColumns().get(i);
            if (!key1.get(columnName).equals(key2.get(columnName))) {
               return false;
            }
         }

         return true;
      }
   }
}
