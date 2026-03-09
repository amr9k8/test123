package com.adventnet.tree.manager;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.model.tree.DOTreeModel;
import com.adventnet.model.tree.TreeModelManager;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.adventnet.tree.DefaultHierarchyNode;
import com.adventnet.tree.HierarchyNode;
import com.adventnet.tree.OrderedHierarchyNode;
import com.adventnet.tree.TreeException;
import com.adventnet.tree.TreeManagerUtility;
import com.adventnet.tree.query.TreeQuery;
import com.adventnet.tree.query.TreeQueryImpl;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TreeManagerImpl {
   private DataObject tdef;
   private RelationalAPI relAPI;
   private long nodeID;
   private HashMap allAncestores = new HashMap();
   private HashMap findIndexes = new HashMap();
   private HashMap deleteSelectQueries = new HashMap();
   private Logger logger = Logger.getLogger(this.getClass().getName());
   String treeType;
   TreeNotificationHandler treeNotificationHandler = null;
   private SequenceGenerator seqgen = null;

   public TreeManagerImpl(DataObject tdef) throws TreeException {
      this.relAPI = RelationalAPI.getInstance();
      this.tdef = tdef;
      System.out.println("Tdef" + tdef);

      try {
         this.formQueries();
         this.treeNotificationHandler = new TreeNotificationHandler();
         this.treeType = TreeManagerUtility.getTreeType(tdef);
      } catch (Exception var3) {
         throw new TreeException("Exception while initializing Queries and Method mappings for tree :" + this.treeType, var3);
      }
   }

   public HierarchyNode addNode(Row treeIdentifier, HierarchyNode hierarchyNode) throws TreeException {
      return this.addNode(treeIdentifier, hierarchyNode, true);
   }

   private HierarchyNode addNode(Row treeIdentifier, HierarchyNode hierarchyNode, boolean sendNotification) throws TreeException {
      if (hierarchyNode.getKey() != null && treeIdentifier != null) {
         new ArrayList();
         long[] path = null;
         long parentNodeID = -1L;
         PreparedStatement ansprep = null;
         Connection connection = null;

         try {
            OrderedHierarchyNode orderedHierarchyNode = null;
            connection = this.relAPI.getConnection();
            ansprep = this.getAllAncestorsPrep(treeIdentifier, hierarchyNode, connection);
            ArrayList ancestorids = new ArrayList();
            if (hierarchyNode.getParentKey() != null) {
               parentNodeID = this.fillTreeInfo(ancestorids, ansprep);
               ArrayList pathV = (ArrayList)ancestorids.clone();
               if (parentNodeID == -1L) {
                  throw new TreeException("No parent node exist for the node " + hierarchyNode + " specified parent is : " + hierarchyNode.getParentKey());
               }
            }

            int dbindex = -1;
            if (TreeManagerUtility.getSiblingOrdered(this.tdef)) {
               dbindex = this.findIndex(hierarchyNode.getParentKey(), treeIdentifier, connection);
            }

            DataObject fullDataObject = DataAccess.constructDataObject();
            this.addCachedNode(parentNodeID, ancestorids, this.generateNodeID(), hierarchyNode, treeIdentifier, dbindex, fullDataObject);
            DataAccess.add(fullDataObject);
         } catch (SQLException var18) {
            throw new TreeException("EXception while getting conection", var18);
         } catch (DataAccessException var19) {
            throw new TreeException("EXception while getting conection", var19);
         } finally {
            TreeManagerUtility.safeClose(ansprep);
            TreeManagerUtility.safeClose(connection);
         }

         if (sendNotification) {
            this.treeNotificationHandler.sendTreeNodeNotification(1000, hierarchyNode.getRootPath(), null, hierarchyNode, treeIdentifier, this.tdef);
         }

         return hierarchyNode;
      } else {
         throw new TreeException("treeIdentifier or key is null", new IllegalArgumentException("TreeIdentifier or key is null"));
      }
   }

   public HierarchyNode deleteNode(Row treeIdentifier, Row startingParentKey) throws TreeException {
      return this.deleteNode(treeIdentifier, startingParentKey, true);
   }

   public HierarchyNode deleteNode(Row treeIdentifier, Row startingParentKey, boolean sendNotification) throws TreeException {
      if (startingParentKey == null) {
         throw new TreeException("Starting parent key cannot be null", new IllegalArgumentException());
      } else {
         ArrayList ancestorids = new ArrayList();
         long[] path = null;
         long treeNodeID = -1L;
         ResultSet ds = null;
         Connection conn = null;
         Statement stmt = null;
         PreparedStatement prep = null;
         PreparedStatement ansprep = null;
         HierarchyNode oldNode = null;

         try {
            conn = this.relAPI.getConnection();
            stmt = conn.createStatement();
            oldNode = this.getNode(treeIdentifier, startingParentKey);
            if (oldNode == null) {
               return null;
            }

            oldNode.setDataObject(null);
            ansprep = this.getAllAncestorsPrep(treeIdentifier, startingParentKey, conn);
            treeNodeID = this.fillTreeInfo(ancestorids, ansprep);
            if (treeNodeID == -1L) {
               throw new TreeException("Delete operation: TreeNode does not exist for : " + startingParentKey);
            }

            prep = this.getPreparedStatementForSelectDescendantIDS(treeIdentifier, startingParentKey, conn);
            ds = prep.executeQuery();
            ArrayList descendantIDs = new ArrayList();

            for (boolean start = true; ds.next(); descendantIDs.add(new Long(ds.getLong(1)))) {
               if (start) {
                  descendantIDs.add(new Long(ds.getLong(2)));
                  start = false;
               }
            }

            if (descendantIDs.size() == 0) {
               this.logger.info("Nodes size is zero : this node might be leaf node");
               HierarchyNode hn = this.getNode(treeIdentifier, startingParentKey);
               if (hn == null) {
                  throw new TreeException("Descedant does not exist for the specofied node");
               }

               descendantIDs.add(new Long(hn.getNodeID()));
            }

            String tableName = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);
            DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
            deleteQuery.setCriteria(new Criteria(Column.getColumn(tableName, "NODEID"), descendantIDs.toArray(), 8));
            DataAccess.delete(deleteQuery);
         } catch (Exception var22) {
            throw new TreeException("Exception while delete node", var22);
         } finally {
            TreeManagerUtility.safeClose(ds);
            TreeManagerUtility.safeClose(stmt);
            TreeManagerUtility.safeClose(prep);
            TreeManagerUtility.safeClose(ansprep);
            TreeManagerUtility.safeClose(conn);
         }

         path = this.convert(ancestorids, -1L);
         oldNode.setRootPath(this.getRootPath(ancestorids, -1L, oldNode.getNodeID()));
         if (sendNotification) {
            this.treeNotificationHandler.sendTreeNodeNotification(1001, null, oldNode.getRootPath(), oldNode, treeIdentifier, this.tdef, oldNode.getNodeID());
         }

         return oldNode;
      }
   }

   public void deleteNode(TreeQuery treeQueryObject) throws TreeException {
      throw new TreeException("NOT supported ");
   }

   public HierarchyNode moveNode(Row treeIdentifier, Row key, Row newParentKey) throws TreeException {
      HierarchyNode oldNode = this.deleteNode(treeIdentifier, key, false);
      if (oldNode == null) {
         return null;
      } else {
         HierarchyNode newNode = (HierarchyNode)oldNode.clone();
         newNode.setParentKey(newParentKey);
         newNode = this.addNode(treeIdentifier, newNode, false);
         this.treeNotificationHandler
            .sendTreeNodeNotification(1002, newNode.getRootPath(), oldNode.getRootPath(), newNode, treeIdentifier, this.tdef, oldNode.getNodeID());
         return newNode;
      }
   }

   public HierarchyNode getNode(Row treeIdentifier, Row key, int numberOfLevels) throws TreeException {
      try {
         TreeModelManager manager = TreeModelManager.getInstance();
         TreeQuery query = new TreeQueryImpl(this.treeType, treeIdentifier, key, numberOfLevels);
         query.compile(this.tdef);
         DOTreeModel data = manager.getModel(query);
         return (HierarchyNode)data.getRoot();
      } catch (Exception var7) {
         throw new TreeException(var7.getMessage(), var7);
      }
   }

   public HierarchyNode getNode(Row treeIdentifier, Row key) throws TreeException {
      try {
         TreeModelManager manager = TreeModelManager.getInstance();
         TreeQuery query = new TreeQueryImpl(this.treeType, treeIdentifier, key, -1);
         query.compile(this.tdef);
         DOTreeModel data = manager.getModel(query);
         return (HierarchyNode)data.getRoot();
      } catch (Exception var6) {
         throw new TreeException(var6.getMessage(), var6);
      }
   }

   public HierarchyNode getNode(TreeQuery treeQuery) throws TreeException {
      try {
         TreeModelManager manager = TreeModelManager.getInstance();
         if (!this.treeType.equals(treeQuery.getTreeType())) {
            throw new TreeException("Given TreeType : " + treeQuery.getTreeType() + " does not match with : " + this.treeType);
         } else {
            treeQuery.compile(this.tdef);
            DOTreeModel data = manager.getModel(treeQuery);
            return (HierarchyNode)data.getRoot();
         }
      } catch (Exception var4) {
         throw new TreeException(var4.getMessage(), var4);
      }
   }

   private HierarchyNode formAncestorsNode(Iterator rows, DataObject doo, Row key) throws Exception {
      HierarchyNode root = null;
      HierarchyNode pr = null;

      while (rows.hasNext()) {
         Row ansRow = (Row)rows.next();
         DataObject inner = formDataObject(doo, ansRow, key.getTableName());
         HierarchyNode hn = new DefaultHierarchyNode();
         hn.setKey(inner.getFirstRow(key.getTableName()));
         hn.setDataObject(inner);
         if (root == null) {
            root = hn;
         } else {
            hn.setParentKey(pr.getKey());
            pr.add(hn);
         }

         pr = hn;
      }

      return root;
   }

   public HierarchyNode getAncestors(Row treeIdentifier, Row key) throws TreeException {
      try {
         SelectQuery ancestorsSQ = this.getAncestorQuery(treeIdentifier, key);
         DataObject doo = DataAccess.get(ancestorsSQ);
         return this.formAncestorsNode(doo.getRows("ANS"), doo, key);
      } catch (Exception var5) {
         throw new TreeException(var5);
      }
   }

   public Map getAncestors(Row treeIdentifier, List keyList) throws TreeException {
      if (keyList != null && keyList.size() != 0) {
         HashMap map = new HashMap();
         DataSet ds = null;
         Connection conn = null;

         HashMap var26;
         try {
            Row kk = (Row)keyList.get(0);
            String associatedTable = kk.getTableName();
            String treeNodeTable = TreeManagerUtility.getTreeNodeTable(this.tdef, associatedTable);
            List pkColumns = kk.getPKColumns();
            List columns = kk.getColumns();
            int pkCount = pkColumns.size();
            SelectQuery ancestorsSQ = this.getBulkAncestorQuery(treeIdentifier, keyList);
            Criteria cr = TreeManagerUtility.getTreeIdentifierAsCriteria(this.tdef, treeIdentifier);
            conn = this.relAPI.getConnection();
            ds = this.relAPI.executeQuery(ancestorsSQ, conn);

            while (ds.next()) {
               Row keyRow = this.formKeyRow(ds, pkColumns, associatedTable);
               Row ancestorRow = this.formAncestorRow(ds, pkCount, columns, associatedTable);
               Long nodeID = (Long)ds.getValue(pkCount + 1);
               HierarchyNode hn = new DefaultHierarchyNode();
               DataObject doo = DataAccess.constructDataObject();
               doo.addRow(ancestorRow);
               hn.setNodeID(nodeID);
               hn.setDataObject(doo);
               hn.setKey(ancestorRow);
               HierarchyNode parentNode = (HierarchyNode)map.get(keyRow);
               if (parentNode != null) {
                  parentNode.add(hn);
                  hn.setParentKey(parentNode.getKey());
               }

               map.put(keyRow, hn);
            }

            for (Object key : map.keySet()) {
               DefaultHierarchyNode dhn = (DefaultHierarchyNode)map.get(key);
               map.put(key, dhn.getRoot());
            }

            var26 = map;
         } catch (Exception var23) {
            throw new TreeException(var23);
         } finally {
            TreeManagerUtility.safeClose(ds);
            TreeManagerUtility.safeClose(conn);
         }

         return var26;
      } else {
         throw new TreeException("Keylist cannot be null or empty" + keyList);
      }
   }

   Row formKeyRow(DataSet ds, List pkColumns, String associatedTable) throws Exception {
      int pkCount = pkColumns.size();
      Row row = new Row(associatedTable);

      for (int i = 1; i <= pkCount; i++) {
         row.set((String)pkColumns.get(i - 1), ds.getValue(i));
      }

      return row;
   }

   Row formAncestorRow(DataSet ds, int pkCount, List columns, String associatedTable) throws Exception {
      Row row = new Row(associatedTable);
      int columnCount = ds.getColumnCount();
      int columnIncrementer = 0;

      for (int i = pkCount + 2; i <= columnCount; i++) {
         row.set((String)columns.get(columnIncrementer), ds.getValue(i));
         columnIncrementer++;
      }

      return row;
   }

   Criteria getCriteria(Row key, DataObject doo, String treeNodeTable) throws Exception {
      Iterator rows = doo.getRows(treeNodeTable, key);
      Criteria criteria = null;
      if (rows.hasNext()) {
         Row firstRow = (Row)rows.next();
         Object nodeID = firstRow.get("NODEID");
         criteria = new Criteria(Column.getColumn(TreeManagerUtility.getTreeInfoTable(this.tdef), "DESCENDANTID"), nodeID, 0);
      }

      return criteria;
   }

   public SelectQuery getBulkAncestorQuery(Row treeIdentifier, List keyList) throws TreeException {
      try {
         String associatedTable = ((Row)keyList.get(0)).getTableName();
         String treeNodeTable = TreeManagerUtility.getTreeNodeTable(this.tdef, associatedTable);
         String baseTreeNode = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);
         String infoTable = TreeManagerUtility.getTreeInfoTable(this.tdef);
         String[] pks = TreeManagerUtility.getKeyColumns(associatedTable);
         SelectQuery ancestorsSQ = new SelectQueryImpl(Table.getTable(infoTable));
         ancestorsSQ.addJoin(new Join(Table.getTable(infoTable), Table.getTable(baseTreeNode), new String[]{"DESCENDANTID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(baseTreeNode), Table.getTable(treeNodeTable), new String[]{"NODEID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(infoTable), Table.getTable(treeNodeTable, "ANS"), new String[]{"ANCESTORID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(treeNodeTable, "ANS"), Table.getTable(associatedTable), pks, pks, 2));

         for (int i = 0; i < pks.length; i++) {
            ancestorsSQ.addSelectColumn(Column.getColumn(treeNodeTable, pks[i]));
         }

         ancestorsSQ.addSelectColumn(Column.getColumn("ANS", "NODEID"));
         ancestorsSQ.addSelectColumn(Column.getColumn(associatedTable, "*"));
         ancestorsSQ.addSortColumn(new SortColumn(infoTable, "NODELEVEL", false));
         Criteria cr = TreeManagerUtility.getTreeIdentifierAsCriteria(this.tdef, treeIdentifier);
         Criteria keysCriteria = null;

         for (int i = 0; i < keyList.size(); i++) {
            Row key = (Row)keyList.get(i);
            Criteria local = TreeManagerUtility.getStartingParentAsCriteria(associatedTable, treeNodeTable, key);
            if (keysCriteria == null) {
               keysCriteria = local;
            } else {
               keysCriteria = keysCriteria.or(local);
            }
         }

         cr = cr.and(keysCriteria);
         ancestorsSQ.setCriteria(cr);
         return ancestorsSQ;
      } catch (Exception var14) {
         throw new TreeException(var14);
      }
   }

   public SelectQuery getAncestorQuery(Row treeIdentifier, Row key) throws TreeException {
      try {
         String associatedTable = key.getTableName();
         String treeNodeTable = TreeManagerUtility.getTreeNodeTable(this.tdef, associatedTable);
         String baseTreeNode = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);
         String infoTable = TreeManagerUtility.getTreeInfoTable(this.tdef);
         String[] pks = TreeManagerUtility.getKeyColumns(associatedTable);
         SelectQuery ancestorsSQ = new SelectQueryImpl(Table.getTable(infoTable));
         ancestorsSQ.addJoin(new Join(Table.getTable(infoTable), Table.getTable(baseTreeNode), new String[]{"DESCENDANTID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(baseTreeNode), Table.getTable(treeNodeTable), new String[]{"NODEID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(infoTable), Table.getTable(treeNodeTable, "ANS"), new String[]{"ANCESTORID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(treeNodeTable, "ANS"), Table.getTable(associatedTable), pks, pks, 2));
         ancestorsSQ.addSelectColumn(Column.getColumn(infoTable, "*"));
         ancestorsSQ.addSelectColumn(Column.getColumn(baseTreeNode, "*"));
         ancestorsSQ.addSelectColumn(Column.getColumn(treeNodeTable, "*"));
         ancestorsSQ.addSelectColumn(Column.getColumn("ANS", "*"));
         ancestorsSQ.addSelectColumn(Column.getColumn(associatedTable, "*"));
         ancestorsSQ.addSortColumn(new SortColumn(infoTable, "NODELEVEL", false));
         Criteria cr = TreeManagerUtility.getTreeIdentifierAsCriteria(this.tdef, treeIdentifier);
         cr = cr.and(TreeManagerUtility.getStartingParentAsCriteria(associatedTable, treeNodeTable, key));
         ancestorsSQ.setCriteria(cr);
         return ancestorsSQ;
      } catch (Exception var10) {
         throw new TreeException(var10);
      }
   }

   public HierarchyNode getAncestors(Row treeIdentifier, Row key, int level) throws TreeException {
      return null;
   }

   private int findIndex(Row key, Row treeIdentifier, Connection connection) throws TreeException, SQLException, DataAccessException {
      if (key == null) {
         return -1;
      } else {
         String findIndexSQL = this.getIndexQuery(key.getTableName());
         this.check(findIndexSQL, key);
         PreparedStatement prepFindIndex = connection.prepareStatement(findIndexSQL);
         this.setValues(prepFindIndex, key, treeIdentifier);
         ResultSet ds = null;

         int var7;
         try {
            ds = prepFindIndex.executeQuery();
            ds.next();
            var7 = ds.getInt(1);
         } finally {
            TreeManagerUtility.safeClose(ds);
            TreeManagerUtility.safeClose(prepFindIndex);
         }

         return var7;
      }
   }

   private PreparedStatement getAllAncestorsPrep(Row treeIdentifier, HierarchyNode hierarchyNode, Connection connection) throws SQLException, TreeException, DataAccessException {
      if (hierarchyNode.getParentKey() == null) {
         return null;
      } else {
         String ancestorsSQL = this.getAncestorQuery(hierarchyNode.getParentKey().getTableName());
         this.check(ancestorsSQL, hierarchyNode.getKey());
         PreparedStatement prepFindAllAncestors = connection.prepareStatement(ancestorsSQL);
         this.setValues(prepFindAllAncestors, hierarchyNode.getParentKey(), treeIdentifier);
         return prepFindAllAncestors;
      }
   }

   private PreparedStatement setValuesForPrep(String sql, Row treeIdentifier, Row key, Connection connection) throws SQLException, TreeException, DataAccessException {
      PreparedStatement prepFindAllAncestors = connection.prepareStatement(sql);
      this.setValues(prepFindAllAncestors, key, treeIdentifier);
      return prepFindAllAncestors;
   }

   private PreparedStatement getAllAncestorsPrep(Row treeIdentifier, Row key, Connection connection) throws SQLException, TreeException, DataAccessException {
      if (key == null) {
         return null;
      } else {
         String ancestorsSQL = this.getAncestorQuery(key.getTableName());
         this.check(ancestorsSQL, key);
         PreparedStatement prepFindAllAncestors = connection.prepareStatement(ancestorsSQL);
         this.setValues(prepFindAllAncestors, key, treeIdentifier);
         return prepFindAllAncestors;
      }
   }

   private String getArrayAsCommaSeparatedValues(ArrayList descendantIDs) throws TreeException {
      String string = ((Long)descendantIDs.get(0)).toString();

      for (int i = 1; i < descendantIDs.size(); i++) {
         string = string + "," + ((Long)descendantIDs.get(i)).toString();
      }

      return string;
   }

   private long fillTreeInfo(ArrayList ancestorids, PreparedStatement ansprep) throws TreeException {
      long parentID = -1L;
      ResultSet ds = null;
      int levelIncrementor = 1;

      try {
         for (ds = ansprep.executeQuery(); ds.next(); levelIncrementor++) {
            if (levelIncrementor == 1) {
               parentID = ds.getLong(2);
            }

            long ans = ds.getLong(1);
            ancestorids.add(new Long(ans));
         }
      } catch (Exception var12) {
         this.logger.log(Level.SEVERE, "Exception while processing ancestorid's ", (Throwable)var12);
         throw new TreeException(var12.getMessage(), var12);
      } finally {
         TreeManagerUtility.safeClose(ds);
      }

      return parentID;
   }

   private void addCachedNode(
      long parentNodeID, ArrayList ancestorids, long uniqueID, HierarchyNode hierarchyNode, Row treeIdentifier, int nodeIndex, DataObject fullDataObject
   ) throws TreeException {
      try {
         hierarchyNode.setRootPath(this.getRootPath(ancestorids, parentNodeID, uniqueID));
         this.addTreeNodeObject(hierarchyNode, treeIdentifier, nodeIndex, fullDataObject);
         Row row = new Row(TreeManagerUtility.getTreeInfoTable(this.tdef));
         row.set("NODELEVEL", new Integer(1));
         row.set("ANCESTORID", new Long(parentNodeID));
         row.set("DESCENDANTID", new Long(uniqueID));
         fullDataObject.addRow(row);

         for (int i = 0; i < ancestorids.size(); i++) {
            long ans = (Long)ancestorids.get(i);
            Row localRow = new Row(TreeManagerUtility.getTreeInfoTable(this.tdef));
            localRow.set("NODELEVEL", new Integer(i + 2));
            localRow.set("ANCESTORID", new Long(ans));
            localRow.set("DESCENDANTID", new Long(uniqueID));
            fullDataObject.addRow(localRow);
         }
      } catch (Exception var15) {
         throw new TreeException(var15.getMessage(), var15);
      }

      int childCount = hierarchyNode.getChildCount();

      for (int i = 0; i < childCount; i++) {
         ArrayList localAncestorids = (ArrayList)ancestorids.clone();
         localAncestorids.add(0, new Long(parentNodeID));
         HierarchyNode childNode = (HierarchyNode)hierarchyNode.getChildAt(i);
         this.addCachedNode(hierarchyNode.getNodeID(), localAncestorids, this.generateNodeID(), childNode, treeIdentifier, i, fullDataObject);
      }
   }

   private long generateNodeID() throws TreeException {
      try {
         if (this.seqgen == null) {
            String columnName = "NODEID";
            String tableName = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
            String seqGenName = uvg.getGeneratorName();
            this.seqgen = SequenceGeneratorRepository.get(seqGenName);
            if (this.seqgen == null) {
               SequenceGeneratorRepository.initGeneratorValues(td);
               this.seqgen = SequenceGeneratorRepository.get(seqGenName);
               this.logger
                  .log(Level.INFO, "SequenceGenerator for the table :: {0} has been initialized and the seqgen is :: {1}", new Object[]{tableName, this.seqgen});
            }
         }

         return (Long)this.seqgen.nextValue();
      } catch (Exception var7) {
         throw new TreeException(var7);
      }
   }

   private Criteria getTreeIdentifierCriteria() throws Exception {
      Criteria criteria = null;
      String[] treeIdentifierColumnNames = TreeManagerUtility.getTreeIdentifierColumns(this.tdef);
      String baseTreeNodeTable = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);

      for (String columnName : treeIdentifierColumnNames) {
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn(baseTreeNodeTable, columnName), QueryConstants.PREPARED_STMT_CONST, 0);
         } else {
            criteria = criteria.and(Column.getColumn(baseTreeNodeTable, columnName), QueryConstants.PREPARED_STMT_CONST, 0);
         }
      }

      return criteria;
   }

   private PreparedStatement getPreparedStatementForSelectDescendantIDS(Row treeIdentifier, Row startingParentKey, Connection conn) throws TreeException, SQLException, DataAccessException {
      String selectDescendantIDSQL = this.getDeleteSelectQuery(startingParentKey.getTableName());
      this.check(selectDescendantIDSQL, startingParentKey);
      PreparedStatement prepForDelete = conn.prepareStatement(selectDescendantIDSQL);
      this.setValues(prepForDelete, startingParentKey, treeIdentifier);
      return prepForDelete;
   }

   private void setValues(PreparedStatement pstmt, Row key, Row treeIdentifier) throws SQLException, TreeException, DataAccessException {
      List pkColumns = key.getPKColumns();
      int keySize = pkColumns.size();

      for (int i = 0; i < keySize; i++) {
         String columnName = (String)pkColumns.get(i);
         Object value = key.get(columnName);
         pstmt.setObject(i + 1, value);
      }

      int len = TreeManagerUtility.getTreeIdentifierColumns(this.tdef).length;

      for (int i = 0; i < len; i++) {
         String columnName = TreeManagerUtility.getTreeIdentifierColumns(this.tdef)[i];
         Object value = treeIdentifier.get(columnName);
         pstmt.setObject(i + keySize + 1, value);
      }
   }

   private void formQueries() throws Exception {
      SelectQuery allAncestor = this.getBaseAncestorQuery();
      SelectQuery findIndex = this.getBaseFindIndexQuery();
      SelectQuery selectIDForDelete = this.getBaseDeleteQuery();
      Criteria treeIdentifierCriteria = this.getTreeIdentifierCriteria();
      Iterator iter = this.tdef.getRows("TablesInTree");

      while (iter.hasNext()) {
         Row tableInTree = (Row)iter.next();
         String associatedTable = (String)tableInTree.get("TABLENAME");
         String treeNodeTable = (String)tableInTree.get("TREENODETABLE");
         Criteria tableCriteria = TreeManagerUtility.getPreparedStatementCriteria(treeNodeTable, associatedTable);
         tableCriteria = tableCriteria.and(treeIdentifierCriteria);
         SelectQuery tableAncestorQuery = (SelectQuery)allAncestor.clone();
         tableAncestorQuery.addJoin(
            new Join(
               Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
               Table.getTable(treeNodeTable),
               new String[]{"NODEID"},
               new String[]{"NODEID"},
               2
            )
         );
         tableAncestorQuery.setCriteria(tableCriteria);
         String tableAncestorQuerySQL = this.relAPI.getSelectSQL(tableAncestorQuery);
         this.allAncestores.put(associatedTable, tableAncestorQuerySQL);
         if (TreeManagerUtility.getSiblingOrdered(this.tdef)) {
            SelectQuery prepFindIndexSQL = (SelectQuery)findIndex.clone();
            Join jj = new Join(
               Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
               Table.getTable(treeNodeTable),
               new String[]{"NODEID"},
               new String[]{"NODEID"},
               2
            );
            prepFindIndexSQL.addJoin(jj);
            Criteria criteria = (Criteria)tableCriteria.clone();
            criteria = criteria.and(Column.getColumn("A1", "NODELEVEL"), new Integer(1), 0);
            criteria = criteria.and(Column.getColumn("A2", "NODELEVEL"), new Integer(1), 0);
            prepFindIndexSQL.setCriteria(criteria);
            String prepFindIndexSQLString = this.relAPI.getSelectSQL(prepFindIndexSQL);
            this.findIndexes.put(associatedTable, prepFindIndexSQLString);
         }

         SelectQuery tableDelete = (SelectQuery)selectIDForDelete.clone();
         Join jj2 = new Join(
            Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
            Table.getTable(treeNodeTable),
            new String[]{"NODEID"},
            new String[]{"NODEID"},
            2
         );
         tableDelete.addJoin(jj2);
         tableDelete.setCriteria(tableCriteria);
         String tableDeleteQuerySQL = this.relAPI.getSelectSQL(tableDelete);
         this.deleteSelectQueries.put(associatedTable, tableDeleteQuerySQL);
      }
   }

   String getIndexQuery(String tableName) throws TreeException {
      try {
         SelectQuery prepFindIndexSQL = this.getBaseFindIndexQuery();
         Criteria treeIdentifierCriteria = this.getTreeIdentifierCriteria();
         Iterator iter = this.tdef.getRows("TablesInTree");

         while (iter.hasNext()) {
            Row tableInTree = (Row)iter.next();
            String associatedTable = (String)tableInTree.get("TABLENAME");
            if (tableName.equals(associatedTable)) {
               String treeNodeTable = (String)tableInTree.get("TREENODETABLE");
               Criteria tableCriteria = TreeManagerUtility.getPreparedStatementCriteria(treeNodeTable, associatedTable);
               tableCriteria = tableCriteria.and(treeIdentifierCriteria);
               if (TreeManagerUtility.getSiblingOrdered(this.tdef)) {
                  Join jj = new Join(
                     Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
                     Table.getTable(treeNodeTable),
                     new String[]{"NODEID"},
                     new String[]{"NODEID"},
                     2
                  );
                  prepFindIndexSQL.addJoin(jj);
                  Criteria criteria = (Criteria)tableCriteria.clone();
                  criteria = criteria.and(Column.getColumn("A1", "NODELEVEL"), new Integer(1), 0);
                  criteria = criteria.and(Column.getColumn("A2", "NODELEVEL"), new Integer(1), 0);
                  prepFindIndexSQL.setCriteria(criteria);
                  return this.relAPI.getSelectSQL(prepFindIndexSQL);
               }
            }
         }

         return null;
      } catch (Exception var12) {
         throw new TreeException("Exception while fetching the index Query for the table : " + tableName, var12);
      }
   }

   String getAncestorQuery(String tableName) throws TreeException {
      try {
         SelectQuery tableAncestorQuery = this.getBaseAncestorQuery();
         Criteria treeIdentifierCriteria = this.getTreeIdentifierCriteria();
         Iterator iter = this.tdef.getRows("TablesInTree");

         while (iter.hasNext()) {
            Row tableInTree = (Row)iter.next();
            String associatedTable = (String)tableInTree.get("TABLENAME");
            if (tableName.equals(associatedTable)) {
               String treeNodeTable = (String)tableInTree.get("TREENODETABLE");
               Criteria tableCriteria = TreeManagerUtility.getPreparedStatementCriteria(treeNodeTable, associatedTable);
               tableCriteria = tableCriteria.and(treeIdentifierCriteria);
               tableAncestorQuery.addJoin(
                  new Join(
                     Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
                     Table.getTable(treeNodeTable),
                     new String[]{"NODEID"},
                     new String[]{"NODEID"},
                     2
                  )
               );
               tableAncestorQuery.setCriteria(tableCriteria);
               return this.relAPI.getSelectSQL(tableAncestorQuery);
            }
         }

         return null;
      } catch (Exception var10) {
         throw new TreeException("Exception while fetching the ancestor Query for the table : " + tableName, var10);
      }
   }

   String getDeleteSelectQuery(String startingParentTableName) throws TreeException {
      try {
         SelectQuery tableDelete = this.getBaseDeleteQuery();
         Criteria treeIdentifierCriteria = this.getTreeIdentifierCriteria();
         Iterator iter = this.tdef.getRows("TablesInTree");

         while (iter.hasNext()) {
            Row tableInTree = (Row)iter.next();
            String associatedTable = (String)tableInTree.get("TABLENAME");
            if (startingParentTableName.equals(associatedTable)) {
               String treeNodeTable = (String)tableInTree.get("TREENODETABLE");
               Criteria tableCriteria = TreeManagerUtility.getPreparedStatementCriteria(treeNodeTable, associatedTable);
               tableCriteria = tableCriteria.and(treeIdentifierCriteria);
               Join jj2 = new Join(
                  Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
                  Table.getTable(treeNodeTable),
                  new String[]{"NODEID"},
                  new String[]{"NODEID"},
                  2
               );
               tableDelete.addJoin(jj2);
               tableDelete.setCriteria(tableCriteria);
               return this.relAPI.getSelectSQL(tableDelete);
            }
         }

         return null;
      } catch (Exception var11) {
         throw new TreeException("Exception while fetching the delete Query for the table : " + startingParentTableName, var11);
      }
   }

   private SelectQuery getBaseAncestorQuery() throws Exception {
      SelectQuery allAncestor = new SelectQueryImpl(Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)));
      allAncestor.addJoin(
         new Join(
            Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
            Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef)),
            new String[]{"NODEID"},
            new String[]{"DESCENDANTID"},
            2
         )
      );
      allAncestor.addSelectColumn(Column.getColumn(TreeManagerUtility.getTreeInfoTable(this.tdef), "ANCESTORID"));
      allAncestor.addSelectColumn(Column.getColumn(TreeManagerUtility.getBaseTreeNodeTable(this.tdef), "NODEID"));
      allAncestor.addSortColumn(new SortColumn(TreeManagerUtility.getTreeInfoTable(this.tdef), "NODELEVEL", true));
      return allAncestor;
   }

   private SelectQuery getBaseFindIndexQuery() throws Exception {
      SelectQuery findIndex = new SelectQueryImpl(Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef), "A1"));
      Column column = Column.getColumn("A1", "DESCENDANTID");
      findIndex.addSelectColumn(column.count());
      findIndex.addJoin(
         new Join(
            Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef), "A1"),
            Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef), "A2"),
            new String[]{"DESCENDANTID"},
            new String[]{"DESCENDANTID"},
            2
         )
      );
      findIndex.addJoin(
         new Join(
            Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef), "A2"),
            Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
            new String[]{"ANCESTORID"},
            new String[]{"NODEID"},
            2
         )
      );
      return findIndex;
   }

   private SelectQuery getBaseDeleteQuery() throws Exception {
      SelectQuery selectIDForDelete = new SelectQueryImpl(Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef)));
      selectIDForDelete.addSelectColumn(Column.getColumn(TreeManagerUtility.getTreeInfoTable(this.tdef), "DESCENDANTID"));
      selectIDForDelete.addSelectColumn(Column.getColumn(TreeManagerUtility.getTreeInfoTable(this.tdef), "ANCESTORID"));
      Join jj1 = new Join(
         Table.getTable(TreeManagerUtility.getTreeInfoTable(this.tdef)),
         Table.getTable(TreeManagerUtility.getBaseTreeNodeTable(this.tdef)),
         new String[]{"ANCESTORID"},
         new String[]{"NODEID"},
         2
      );
      selectIDForDelete.addJoin(jj1);
      return selectIDForDelete;
   }

   private void check(String sql, Row key) throws TreeException {
      if (sql == null) {
         String tableName = key.getTableName();
         throw new TreeException("Table " + tableName + " does not defined as part of the hierarchy for tree definition " + this.treeType);
      }
   }

   private void addTreeNodeObject(HierarchyNode hierarchyNode, Row treeIdentifier, int nodeIndex, DataObject fullDataObject) throws TreeException {
      try {
         Row key = hierarchyNode.getKey();
         String treeNodeTable = TreeManagerUtility.getTreeNodeTable(this.tdef, key.getTableName());
         if (treeNodeTable == null) {
            throw new TreeException("Table " + key.getTableName() + " does not participate in the tree :" + this.treeType);
         } else {
            DataObject treeNodeInfo = DataAccess.constructDataObject();
            Row baseRow = new Row(TreeManagerUtility.getBaseTreeNodeTable(this.tdef));
            Row subRow = new Row(treeNodeTable);
            subRow.set("NODEID", new Long(hierarchyNode.getNodeID()));
            baseRow.set("NODEID", new Long(hierarchyNode.getNodeID()));

            for (int i = 0; i < TreeManagerUtility.getTreeIdentifierColumns(this.tdef).length; i++) {
               String columnName = TreeManagerUtility.getTreeIdentifierColumns(this.tdef)[i];
               baseRow.set(columnName, treeIdentifier.get(columnName));
            }

            List pkColumns = key.getPKColumns();

            for (int i = 0; i < pkColumns.size(); i++) {
               String pkColumn = (String)pkColumns.get(i);
               subRow.set(pkColumn, key.get(pkColumn));
            }

            if (TreeManagerUtility.getSiblingOrdered(this.tdef)) {
               baseRow.set("NODEINDEX", new Integer(nodeIndex));
            }

            fullDataObject.addRow(baseRow);
            fullDataObject.addRow(subRow);
         }
      } catch (Exception var13) {
         throw new TreeException(var13.getMessage(), var13);
      }
   }

   private long[] convert(ArrayList ancestorsparam, long parentNodeID) {
      ArrayList ancestors = (ArrayList)ancestorsparam.clone();
      if (ancestors.contains(new Long(-1L))) {
         int ansindex = ancestors.indexOf(new Long(-1L));
         ancestors.remove(ansindex);
      }

      if (parentNodeID != -1L) {
         ancestors.add(0, new Long(parentNodeID));
      }

      Collections.reverse(ancestors);
      int size = ancestors.size();
      long[] path = new long[size];
      int j = 0;

      for (int i = 0; i < size; i++) {
         Long ans = (Long)ancestors.get(i);
         path[i] = ans;
      }

      return path;
   }

   public long[] getTreePath(Row treeIdentifier, Row key) throws TreeException {
      Connection conn = null;
      PreparedStatement ansprep = null;

      Object e;
      try {
         if (key != null) {
            conn = this.relAPI.getConnection();
            ansprep = this.getAllAncestorsPrep(treeIdentifier, key, conn);
            ArrayList ancestorids = new ArrayList();
            long parentNodeID = this.fillTreeInfo(ancestorids, ansprep);
            return this.convert(ancestorids, parentNodeID);
         }

         e = null;
      } catch (Exception var12) {
         throw new TreeException(var12.getMessage(), var12);
      } finally {
         TreeManagerUtility.safeClose(ansprep);
         TreeManagerUtility.safeClose(conn);
      }

      return (long[])e;
   }

   public void cleanup() throws TreeException {
      try {
         this.treeNotificationHandler.cleanup();
      } catch (Exception var2) {
         throw new TreeException("Exception while cleanup of treeManager for treetype :" + this.treeType, var2);
      }
   }

   private long[] getRootPath(ArrayList ancestorids, long parentNodeID, long uniqueID) {
      ArrayList ancestors = (ArrayList)ancestorids.clone();
      if (ancestors.contains(new Long(-1L))) {
         int ansindex = ancestors.indexOf(new Long(-1L));
         ancestors.remove(ansindex);
      }

      if (parentNodeID != -1L) {
         ancestors.add(0, new Long(parentNodeID));
      }

      ancestors.add(0, new Long(uniqueID));
      Collections.reverse(ancestors);
      int size = ancestors.size();
      long[] path = new long[size];
      int j = 0;

      for (int i = 0; i < size; i++) {
         Long ans = (Long)ancestors.get(i);
         path[i] = ans;
      }

      return path;
   }

   public static DataObject formDataObject(DataObject doo, Row ansRow, String associatedTable) throws Exception {
      DataObject rdo = DataAccess.constructDataObject();
      Row asRow = doo.getFirstRow(associatedTable, ansRow);
      rdo.addRow(ansRow);
      rdo.addRow(asRow);
      return rdo;
   }

   public int levelOfElement(Row treeIdentifier, Row key) throws TreeException {
      try {
         String associatedTable = key.getTableName();
         String treeNodeTable = TreeManagerUtility.getTreeNodeTable(this.tdef, associatedTable);
         String baseTreeNode = TreeManagerUtility.getBaseTreeNodeTable(this.tdef);
         String infoTable = TreeManagerUtility.getTreeInfoTable(this.tdef);
         String[] pks = TreeManagerUtility.getKeyColumns(associatedTable);
         SelectQuery ancestorsSQ = new SelectQueryImpl(Table.getTable(infoTable));
         ancestorsSQ.addSelectColumn(Column.getColumn(infoTable, "*"));
         ancestorsSQ.addJoin(new Join(Table.getTable(infoTable), Table.getTable(treeNodeTable), new String[]{"DESCENDANTID"}, new String[]{"NODEID"}, 2));
         ancestorsSQ.addJoin(new Join(Table.getTable(treeNodeTable), Table.getTable(baseTreeNode), new String[]{"NODEID"}, new String[]{"NODEID"}, 2));
         Criteria cr = TreeManagerUtility.getTreeIdentifierAsCriteria(this.tdef, treeIdentifier);
         cr = cr.and(TreeManagerUtility.getStartingParentAsCriteria(associatedTable, treeNodeTable, key));
         cr = cr.and(new Criteria(Column.getColumn(infoTable, "ANCESTORID"), new Long(-1L), 0));
         ancestorsSQ.setCriteria(cr);
         DataObject doo = DataAccess.get(ancestorsSQ);
         Integer nodeLevel = (Integer)doo.getFirstRow(infoTable).get("NODELEVEL");
         return nodeLevel;
      } catch (Exception var12) {
         throw new TreeException(var12);
      }
   }
}
