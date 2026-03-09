package com.adventnet.tree.query;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Logger;

public class TreeQueryUtil {
   private static final String CLASS_NAME = TreeQueryUtil.class.getName();
   private static Logger out = Logger.getLogger(CLASS_NAME);

   public static Row addTreeQueryIntoDO(TreeQuery select, DataObject dataObject) throws DataAccessException, MetaDataException {
      Row row = getTreeQueryRow(select, dataObject);
      dataObject.addRow(row);
      addTreeIdentifier(dataObject, select, select.getTreeIdentifier(), row);
      addObjectIdentifier(dataObject, select, select.getStartingParentKey(), row);
      getSQinTreeQueryRow(select, dataObject, row);
      return row;
   }

   private static void addTreeIdentifier(DataObject dataObject, TreeQuery select, Row treeIdentifier, Row treeIDRow) throws DataAccessException, MetaDataException {
      DataObject dao = select.getTreeDefinition();
      Iterator itr = dao.getRows("TreeIdentifierColumns");

      while (itr.hasNext()) {
         Row treeId = (Row)itr.next();
         String colName = String.valueOf(treeId.get(2));
         String colVal = String.valueOf(treeIdentifier.get(colName));
         Row row = new Row("TreeQueryIdentifierColumns");
         row.set(1, treeIDRow.get(1));
         row.set(2, treeIdentifier.getTableName());
         row.set(3, colName);
         row.set(4, colVal);
         dataObject.addRow(row);
      }
   }

   private static void addObjectIdentifier(DataObject dataObject, TreeQuery select, Row objectIdentifier, Row objectIDRow) throws DataAccessException {
      if (objectIdentifier != null) {
         List colList = objectIdentifier.getPKColumns();
         int colSize = colList.size();

         for (int i = 1; i <= colSize; i++) {
            String colName = String.valueOf(colList.get(i - 1));
            String colVal = String.valueOf(objectIdentifier.get(colName));
            Row row = new Row("ObjectIdentifierColumns");
            row.set(1, objectIDRow.get("QUERYID"));
            row.set(2, objectIdentifier.getTableName());
            row.set(3, colName);
            row.set(4, colVal);
            dataObject.addRow(row);
         }
      }
   }

   private static Row getTreeQueryRow(TreeQuery select, DataObject dataObject) throws DataAccessException {
      Row selectQRow = QueryUtil.addSelectQueryIntoDO(select, dataObject);
      int depth = 0;
      String treeType = null;
      Row row = new Row("TreeQuery");
      row.set(1, selectQRow.get("QUERYID"));
      row.set(3, new Integer(select.getDepth()));
      row.set(2, new String(select.getTreeType()));
      return row;
   }

   private static void getSQinTreeQueryRow(TreeQuery select, DataObject dataObject, Row treeRow) throws DataAccessException {
      HashMap selectQueries = ((TreeQueryImpl)select).getSelectQueries();

      for (String key : selectQueries.keySet()) {
         SelectQuery sqForTable = (SelectQuery)selectQueries.get(key);
         Row sqRow = QueryUtil.addSelectQueryIntoDO(sqForTable, dataObject);
         Object keyForSqRow = sqRow.get("QUERYID");
         Row sqinTQ = new Row("SQinTreeQuery");
         sqinTQ.set(1, treeRow.get("QUERYID"));
         sqinTQ.set(2, keyForSqRow);
         sqinTQ.set(3, key);
         dataObject.addRow(sqinTQ);
      }
   }

   public static TreeQuery[] getTreeQueryFromDO(DataObject dataObject) throws DataAccessException, MetaDataException {
      List treeQueries = new ArrayList();
      Iterator itr = dataObject.getRows("TreeQuery");

      while (itr.hasNext()) {
         TreeQueryImpl treeQ = null;
         new ArrayList();
         Row treeRow = (Row)itr.next();
         Row parentRow = getCorrespondingRow(dataObject, "ObjectIdentifierColumns", treeRow);
         Row treeIdRow = getCorrespondingRow(dataObject, "TreeQueryIdentifierColumns", treeRow);
         int depth = (Integer)treeRow.get(3);
         String treetype = (String)treeRow.get(2);
         Iterator sqitr = dataObject.getRows("SQinTreeQuery");
         Row sqRow = null;
         SelectQuery squery = null;
         treeQ = new TreeQueryImpl(treetype, treeIdRow, parentRow, depth);

         while (sqitr.hasNext()) {
            sqRow = (Row)sqitr.next();
            Object qid = sqRow.get("QUERYID");
            squery = QueryUtil.getSelectQuery((Long)qid);
            treeQ.setSelectQuery(squery);
         }

         treeQueries.add(treeQ);
      }

      return treeQueries.toArray(new TreeQuery[treeQueries.size()]);
   }

   private static Row getCorrespondingRow(DataObject dataObject, String corresTable, Row corresRow) throws DataAccessException, MetaDataException {
      List tabRowsList = new ArrayList();
      DataObject corresDO = DataAccess.constructDataObject();
      long treeId = (Long)corresRow.get("QUERYID");
      Iterator tabitr = dataObject.getRows(corresTable);

      while (tabitr.hasNext()) {
         Row corresTreeRow = (Row)tabitr.next();
         if ((Long)corresRow.get("QUERYID") == treeId) {
            corresDO.addRow(corresTreeRow);
         }
      }

      Iterator tabItr = corresDO.getRows(corresTable);
      String objectTabName = null;

      while (tabItr.hasNext()) {
         Row tabRow = (Row)tabItr.next();
         tabRowsList.add(tabRow);
         objectTabName = (String)tabRow.get("TABLENAME");
      }

      ArrayList columnList = new ArrayList();
      ArrayList columnValList = new ArrayList();
      int tabsSize = tabRowsList.size();

      for (int i = 0; i < tabsSize; i++) {
         Row selectTab = (Row)tabRowsList.get(i);
         objectTabName = (String)selectTab.get("TABLENAME");
         columnList.add(selectTab.get("COLUMNNAME"));
         columnValList.add(selectTab.get("COLUMNVALUE"));
      }

      Row parentRow = null;
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(objectTabName);

      for (int j = 0; j < columnList.size(); j++) {
         parentRow = new Row(objectTabName);
         ColumnDefinition cd = td.getColumnDefinitionByName((String)columnList.get(j));
         String dataType = cd.getDataType();
         Object objDataType = QueryUtil.convert((String)columnValList.get(j), dataType);
         parentRow.set((String)columnList.get(j), objDataType);
      }

      return parentRow;
   }
}
