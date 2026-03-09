package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.UniqueValueHolder;
import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.Serializable;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.Spliterators;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.commons.collections4.CollectionUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class WritableDataObject implements DataObject, DeepCloneable, Externalizable {
   private static final String CLASS_NAME = WritableDataObject.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private static final long serialVersionUID = 11L;
   static String getDataObjectCloneExtent = "all";
   private boolean trackOperations = true;
   protected HashMap<String, List<Row>> tableToRowList;
   protected HashMap<String, String> tableAliasToTableName;
   private boolean validated = false;
   private HashMap<String, WritableDataObject.OperationTables> operTypeVsOperTables = new HashMap<>();
   private Row actualRowDeleted;
   private SelectQuery query;
   private List joins;
   private HashMap deleteRowIndex = null;
   private transient boolean immutable = false;
   protected transient int modCount = 0;
   private String[] operName = new String[]{"noaction", "insert", "update", "delete", "on_delete_cascade"};
   private List<String> writeProtectedTables = new ArrayList<>();
   private static final Iterator EMPTY_ITERATOR;
   private transient Map transientRowIndex = null;

   public WritableDataObject() {
      this.tableToRowList = new HashMap<>();
      this.tableAliasToTableName = new HashMap<>();
      this.joins = new ArrayList();
   }

   public WritableDataObject(Iterator rowIterator) throws DataAccessException {
      this.tableToRowList = new HashMap<>();
      this.tableAliasToTableName = new HashMap<>();
      this.cloneIntoList(rowIterator);
      this.joins = new ArrayList();
   }

   public WritableDataObject(DataSet ds) throws DataAccessException {
      this.tableToRowList = new HashMap<>();
      this.tableAliasToTableName = new HashMap<>();
      this.process(ds);
      this.query = (SelectQuery)ds.getSelectQuery();
      this.getDirtyWriteProtectedTables(this.query);

      for (Table table : this.query.getTableList()) {
         this.fillTableAliasToTableName(table.getTableAlias(), table.getTableName());
      }

      this.joins = this.query.getJoins();
   }

   private void getDirtyWriteProtectedTables(SelectQuery query) throws DataAccessException {
      Iterator<Table> tabItr = query.getTableList().iterator();
      new ArrayList();

      while (tabItr.hasNext()) {
         Table tab = tabItr.next();

         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tab.getTableName());
            if (td != null && td.isDirtyWriteCheckColumnsDefined()) {
               Iterator<String> dirtywritecheckcolsItr = td.getPKExcludingDirtyWriteCheckColumnNames().iterator();
               List<Column> dirtywritecheckcols = new ArrayList<>();

               while (dirtywritecheckcolsItr.hasNext()) {
                  dirtywritecheckcols.add(Column.getColumn(tab.getTableAlias(), dirtywritecheckcolsItr.next()));
               }

               if (!query.getSelectColumns().containsAll(dirtywritecheckcols)) {
                  this.writeProtectedTables.add(tab.getTableName());
               }
            }
         } catch (MetaDataException var8) {
            throw new DataAccessException("Invalid tableName specified " + tab.getTableName(), var8);
         }
      }
   }

   public WritableDataObject(Element element) {
      this(element, null);
   }

   public WritableDataObject(Element element, Map<String, Object> patternVsValue) {
      this();
      if (null == patternVsValue) {
         patternVsValue = new HashMap<>();
      }

      HashMap holderMap = new HashMap();
      NodeList childNodes = element.getChildNodes();

      for (int i = 0; i < childNodes.getLength(); i++) {
         Node childNodeN = childNodes.item(i);
         if (childNodeN.getNodeType() == 1) {
            Element childNode = (Element)childNodes.item(i);
            if (childNode.getNodeType() == 1) {
               Element rowNode = childNode;
               String currentTableName = rowNode.getAttribute("tablename").trim();
               String deletedAt = "-1";
               if (rowNode.hasAttribute("deletedAt")) {
                  deletedAt = rowNode.getAttribute("deletedAt").trim();
                  OUT.log(Level.FINE, "Deletedat attribute does exists");
               } else {
                  OUT.log(Level.FINE, "Deletedat attribute does not exists");
               }

               OUT.log(Level.FINE, "DELETD AT IS :" + deletedAt);
               Element actionInfoNode = null;
               Row currentRow = new Row(currentTableName);
               currentRow.deletedAt = deletedAt;
               NodeList columnNodes = rowNode.getChildNodes();

               for (int j = 0; j < columnNodes.getLength(); j++) {
                  if (columnNodes.item(j).getNodeType() == 1) {
                     Element columnNode = (Element)columnNodes.item(j);
                     if (columnNode.getNodeName().equals("ActionInfo")) {
                        actionInfoNode = columnNode;
                     } else {
                        String columnName = columnNode.getAttribute("name");
                        String value = null;
                        if (columnNode.hasAttribute("value")) {
                           value = columnNode.getAttribute("value");
                        }

                        String oldValue = columnNode.getAttribute("oldvalue");
                        String uniquevalueholder = columnNode.getAttribute("uniquevalueholder");
                        if (uniquevalueholder != null && !uniquevalueholder.trim().equals("")) {
                           Object holder = holderMap.get(uniquevalueholder);
                           if (holder == null) {
                              OUT.log(Level.FINE, "Unique Holder NULL");
                              holder = currentRow.get(columnName);
                              holderMap.put(uniquevalueholder, holder);
                           } else {
                              OUT.log(Level.FINE, "Unique Holder not null {0}", holder);
                              currentRow.set(columnName, holder);
                           }
                        } else if (value != null && !value.equals("NULL")) {
                           OUT.log(Level.FINE, "setting value for column {0} , value {1}", new Object[]{columnName, value});
                           currentRow.setAppropValue(columnName, patternVsValue.get(value) == null ? value : patternVsValue.get(value));
                        } else {
                           currentRow.set(columnName, null);
                        }

                        if (oldValue != null && oldValue.trim().length() > 0) {
                           OUT.log(Level.FINE, "setting old value for column {0} , value {1}", new Object[]{columnName, value});
                           if ("(null)".equals(oldValue)) {
                              OUT.log(Level.FINER, "Setting null original value for column {0}", columnName);
                              oldValue = null;
                           }

                           currentRow.setAppropOrigValue(columnName, patternVsValue.get(oldValue) == null ? oldValue : patternVsValue.get(oldValue));
                           currentRow.markAsDirty(columnName);
                        }
                     }
                  }
               }

               OUT.log(Level.FINEST, "ActionInfo Node for Row {0} is {1}", new Object[]{currentRow, actionInfoNode});
               if (actionInfoNode != null) {
                  String operation = actionInfoNode.getAttribute("operation");
                  if (operation.equals("INSERT")) {
                     OUT.log(Level.FINEST, "Insert Operation for currentRow {0}", currentRow);
                     this.addBlindly(currentRow);
                     this.addToOperations(1, currentRow, null);
                  } else if (operation.equals("UPDATE")) {
                     this.addBlindly(currentRow);
                     this.addToOperations(2, currentRow, null);
                  } else if (operation.equals("DELETE")) {
                     Criteria cr = null;
                     if (actionInfoNode.hasAttribute("criteria")) {
                        cr = new Criteria(actionInfoNode.getAttribute("criteria").trim());
                     }

                     this.addToOperations(3, currentRow, cr);
                  } else if (operation.equals("ON_DELETE_CASCADE")) {
                     Criteria cr = null;
                     if (actionInfoNode.hasAttribute("criteria")) {
                        cr = new Criteria(actionInfoNode.getAttribute("criteria").trim());
                     }

                     this.addToOperations(4, currentRow, cr);
                  }
               } else {
                  this.addBlindly(currentRow);
               }
            }
         }
      }
   }

   public Element getDOMElement() throws DataAccessException {
      return this.getDOMElement(true);
   }

   public Element getDOMElement(boolean setOldValue) throws DataAccessException {
      try {
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         DocumentBuilder db = dbf.newDocumentBuilder();
         Document doc = db.newDocument();
         Element dooNode = doc.createElement("DataObject");
         List<String> sortedTableNames = PersistenceUtil.sortTables(this.getTableNames());
         String tableToBeAddedInLast = "UVHValues";
         boolean hasUVHalues = sortedTableNames.contains(tableToBeAddedInLast);
         if (hasUVHalues) {
            sortedTableNames.remove(tableToBeAddedInLast);
            sortedTableNames.add(tableToBeAddedInLast);
            hasUVHalues = false;
         }

         for (int k = 0; k < sortedTableNames.size(); k++) {
            String sortedTableName = sortedTableNames.get(k);
            Iterator iterator = this.getRows(sortedTableName);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Element rowNode = this.getRowNode(row, doc, setOldValue);
               dooNode.appendChild(rowNode);
            }
         }

         for (ActionInfo info : this.getOperations()) {
            Row row = info.getValue();
            if (info.getOperation() == 3 || info.getOperation() == 4) {
               Element rowNode = this.getRowNode(row, doc, setOldValue);
               dooNode.appendChild(rowNode);
            }
         }

         return dooNode;
      } catch (Exception var14) {
         OUT.log(Level.FINE, "Exception occured in constructing getDOMElement for the DO {0}", this);
         throw new DataAccessException("Exception occured in constructing getDOMElement for the DO " + this + "Exception Message :: ", var14);
      }
   }

   ActionInfo getActionInfo(Row row, int operType) {
      WritableDataObject.OperationTables operTable = this.operTypeVsOperTables.get(this.operName[operType]);
      HashMap tableVsActions = operTable.getActions();
      ArrayList actList = (ArrayList)tableVsActions.get(row.getTableName());
      int listIndex = row.listIndex;
      int totalActions = actList.size();
      int startLoop = listIndex >= totalActions ? totalActions - 1 : listIndex;

      for (int l = startLoop; l >= 0; l--) {
         ActionInfo actInfo = (ActionInfo)actList.get(l);
         Row actionRow = actInfo.getValue();
         if (actionRow.equals(row)) {
            return actInfo;
         }
      }

      return null;
   }

   Element getRowNode(Row row, Document doc, boolean setOldValue) {
      Element rowNode = doc.createElement("Row");
      rowNode.setAttribute("tablename", row.getTableName());
      rowNode.setAttribute("deletedAt", row.deletedAt);
      int operIndex = row.operationIndex;
      if (operIndex != -1) {
         Element actionInfoNode = doc.createElement("ActionInfo");
         switch (operIndex) {
            case 1:
               actionInfoNode.setAttribute("operation", "INSERT");
               break;
            case 2:
               actionInfoNode.setAttribute("operation", "UPDATE");
               break;
            case 3:
               actionInfoNode.setAttribute("operation", "DELETE");
               ActionInfo aix = this.getActionInfo(row, 3);
               if (aix != null && aix.getCondition() != null) {
                  actionInfoNode.setAttribute("criteria", aix.getCondition().toString());
               }
               break;
            case 4:
               actionInfoNode.setAttribute("operation", "ON_DELETE_CASCADE");
               ActionInfo ai = this.getActionInfo(row, 4);
               if (ai != null && ai.getCondition() != null) {
                  actionInfoNode.setAttribute("criteria", ai.getCondition().toString());
               }
         }

         rowNode.appendChild(actionInfoNode);
      }

      List columns = row.getColumns();

      for (int j = 0; j < columns.size(); j++) {
         String columnName = (String)columns.get(j);
         Object value = row.get(columnName);
         Element columnNode = doc.createElement("ColumnDetail");
         columnNode.setAttribute("name", columnName);
         if (value instanceof UniqueValueHolder) {
            columnNode.setAttribute("uniquevalueholder", Integer.toString(value.hashCode()));
         } else if (value != null) {
            columnNode.setAttribute("value", value.toString());
         } else {
            columnNode.setAttribute("value", "NULL");
         }

         if (row.getChangedColumnIndex() != null) {
            Object originalValue = row.getOriginalValue(columnName);
            if (originalValue != null && !(originalValue instanceof UniqueValueHolder) && setOldValue) {
               columnNode.setAttribute("oldvalue", originalValue.toString());
            } else if (this.search(row.getChangedColumnIndex(), j + 1)) {
               OUT.log(Level.FINE, "Column {0} has null as the original value", columnName);
               columnNode.setAttribute("oldvalue", "(null)");
            }
         }

         rowNode.appendChild(columnNode);
      }

      return rowNode;
   }

   private boolean search(int[] index, int value) {
      for (int i = 0; i < index.length; i++) {
         if (index[i] == value) {
            return true;
         }
      }

      return false;
   }

   private Iterator<Row> getIteratorFor(String tableName, String operationType) {
      WritableDataObject.OperationTables oTables = this.operTypeVsOperTables.get(operationType);
      List<ActionInfo> aInfos = null;
      if (oTables != null) {
         HashMap<String, List<ActionInfo>> tableNameVsActionInfos = oTables.tableVsActionInfo;
         aInfos = tableNameVsActionInfos.get(tableName);
      }

      if (aInfos == null || aInfos.size() == 0) {
         aInfos = new ArrayList<>();
      }

      return new WritableDataObject.ActionInfoIterator(aInfos);
   }

   @Override
   public Iterator<Row> getAddedRows(String tableName) {
      return this.getIteratorFor(tableName, "insert");
   }

   @Override
   public Iterator<Row> getUpdatedRows(String tableName) {
      return this.getIteratorFor(tableName, "update");
   }

   @Override
   public Iterator<Row> getDeletedRows(String tableName) {
      return this.getIteratorFor(tableName, "delete");
   }

   public void setTrackOperations(boolean track) throws DataAccessException {
      this.trackOperations = track;
   }

   public boolean getTrackOperations() {
      return this.trackOperations;
   }

   @Override
   public synchronized void addJoin(Join join) throws DataAccessException {
      if (this.hasJoin(join)) {
         String exceptionMsg = "Join already available in DataObject." + join;
         OUT.log(Level.FINE, exceptionMsg);
         throw new DataAccessException(exceptionMsg);
      } else {
         this.joins.add(join);
      }
   }

   @Override
   public synchronized boolean hasJoin(Join join) {
      return this.findIndex(join) > -1;
   }

   private int findIndex(Join join) {
      if (join == null) {
         throw new NullPointerException("Join cannot be null");
      } else {
         int len = this.joins.size();
         String table1InJoin = join.getBaseTableAlias();
         String table2InJoin = join.getReferencedTableAlias();

         for (int i = 0; i < len; i++) {
            Join joinInList = (Join)this.joins.get(i);
            String table1InJoinInList = joinInList.getBaseTableAlias();
            String table2InJoinInList = joinInList.getReferencedTableAlias();
            if (table1InJoin.equals(table1InJoinInList) && table2InJoin.equals(table2InJoinInList)
               || table1InJoin.equals(table2InJoinInList) && table2InJoin.equals(table1InJoinInList)) {
               return i;
            }
         }

         return -1;
      }
   }

   @Override
   public synchronized boolean removeJoin(Join join) {
      int index = this.findIndex(join);
      if (index > -1) {
         this.joins.remove(index);
         return true;
      } else {
         return false;
      }
   }

   protected List getRowsFor(String tableAlias) {
      return this.tableToRowList.get(tableAlias);
   }

   @Override
   public Iterator getRows(String tableAlias) throws DataAccessException {
      if (tableAlias == null) {
         return this.transientRowIndex != null ? this.transientRowIndex.values().iterator() : this.getAllRows().iterator();
      } else {
         List rowList = this.getRowsFor(tableAlias);
         return (Iterator)(rowList != null ? new RowIterator(rowList, tableAlias, null, null, this) : EMPTY_ITERATOR);
      }
   }

   @Override
   public Iterator getRows(String tableAlias, Row condition) throws DataAccessException {
      Join join = null;
      List rowList = this.getRowsFor(tableAlias);
      if (rowList == null) {
         return EMPTY_ITERATOR;
      } else {
         if (condition != null) {
            String condTable = condition.getTableName();
            if (!condTable.equals(tableAlias)) {
               join = this.getJoin(tableAlias, condTable);
            }
         }

         return new RowIterator(rowList, tableAlias, condition, join, this);
      }
   }

   @Override
   public Iterator getRows(String tableAlias, Row row, Join join) throws DataAccessException {
      if (join != null) {
         String table1InJoin = join.getBaseTableAlias();
         String table2InJoin = join.getReferencedTableAlias();
         if (row == null) {
            OUT.log(Level.FINE, "Condition Row cannot be null when there is a join.");
            throw new DataAccessException("single tableName - join mismatch : [" + tableAlias + "], " + join);
         }

         String tableOfRow = row.getTableName();
         if (table1InJoin.equals(table2InJoin) && tableAlias.equals(tableOfRow) && tableAlias.equals(table1InJoin)) {
            Criteria selfJoinCriteria = this.getCriteriaForSelfRefTable(tableAlias, row, join);
            OUT.log(Level.FINER, "selfJoin criteria is {0}", selfJoinCriteria);
            return this.getRows(tableAlias, selfJoinCriteria);
         }

         if (!tableAlias.equals(table1InJoin) && !tableAlias.equals(table2InJoin) || !tableOfRow.equals(table1InJoin) && !tableOfRow.equals(table2InJoin)) {
            throw new DataAccessException("tableNames - join mismatch : [" + tableAlias + "], [" + tableOfRow + "], " + join);
         }
      }

      List rowList = this.getRowsFor(tableAlias);
      return (Iterator)(rowList == null ? EMPTY_ITERATOR : new RowIterator(rowList, tableAlias, row, join, this));
   }

   private Iterator getRows(CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor, String tableName, Criteria criteria, Join join) throws DataAccessException {
      List list = this.getRowsFor(tableName);
      if (list == null || list.isEmpty()) {
         return EMPTY_ITERATOR;
      } else if (criteria == null) {
         return this.getIterator(iteratorFor, tableName);
      } else if (tableName != null) {
         String criteriaTableName = null;

         try {
            criteriaTableName = CriteriaBasedRowIterator.getTableName(criteria, this);
         } catch (Exception var10) {
            throw new DataAccessException("Exception occurred while CriteriaBasedRowIterator.getTableName :: ", var10);
         }

         list = this.getRowsFor(criteriaTableName);
         if (list == null || list.isEmpty()) {
            return EMPTY_ITERATOR;
         } else if (criteriaTableName.equals(tableName)) {
            return this.getIterator(iteratorFor, tableName, criteria);
         } else {
            Join joinToUse = join;
            if (join == null) {
               String colName = null;

               try {
                  if (criteria != null && criteria.getColumn() != null) {
                     colName = criteria.getColumn().getColumnName();
                  }

                  if (colName != null) {
                     joinToUse = this.getJoin(tableName, criteriaTableName, colName);
                  }

                  if (joinToUse == null) {
                     joinToUse = this.getJoin(tableName, criteriaTableName);
                  }
               } catch (Exception var11) {
                  throw new DataAccessException("Exception occurred while resolving the join", var11);
               }

               if (joinToUse == null) {
                  throw new DataAccessException(
                     "No join found between the table :: [" + tableName + "] and the criteriaTableName :: [" + criteriaTableName + "]"
                  );
               }
            }

            return this.getIterator(iteratorFor, tableName, criteria, joinToUse);
         }
      } else {
         return EMPTY_ITERATOR;
      }
   }

   @Override
   public Iterator getRows(String tableName, Criteria criteria) throws DataAccessException {
      return this.getRows(CriteriaBasedRowIterator.ITERATOR_FOR.MULTIPLE_ROWS, tableName, criteria, null);
   }

   @Override
   public DataObject getDataObject(String tableName, Criteria criteria) throws DataAccessException {
      Iterator iterator = this.getRows(CriteriaBasedRowIterator.ITERATOR_FOR.MULTIPLE_ROWS, tableName, criteria, null);
      WritableDataObject dataObject = new WritableDataObject();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         if (getDataObjectCloneExtent.equalsIgnoreCase("ignore_uvh")) {
            dataObject.add((Row)row.clone());
         } else {
            dataObject.add(row);
         }
      }

      return (DataObject)(getDataObjectCloneExtent.equalsIgnoreCase("all") ? (DataObject)dataObject.clone() : dataObject);
   }

   @Override
   public Iterator getRows(String tableName, Criteria criteria, Join join) throws DataAccessException {
      return this.getRows(CriteriaBasedRowIterator.ITERATOR_FOR.MULTIPLE_ROWS, tableName, criteria, join);
   }

   private Iterator getIterator(CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor, String projectedTableName) throws DataAccessException {
      return new CriteriaBasedRowIterator(iteratorFor, this.getRowsFor(projectedTableName), null, this);
   }

   private Iterator getIterator(CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor, String projectedTableName, Criteria projectedTableCriteria) throws DataAccessException {
      return new CriteriaBasedRowIterator(iteratorFor, this.getRowsFor(projectedTableName), projectedTableCriteria, this);
   }

   private Iterator getIterator(CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor, String projectedTableName, Criteria criteria, Join join) throws DataAccessException {
      return new CriteriaBasedRowIterator(
         iteratorFor,
         projectedTableName,
         this.getRowsFor(projectedTableName),
         criteria,
         this.getRowsFor(CriteriaBasedRowIterator.getTableName(criteria, this)),
         this,
         join
      );
   }

   @Override
   public Row getFirstRow(String tableAlias) throws DataAccessException {
      if (tableAlias == null) {
         throw new DataAccessException("TableAlias cannot be null");
      } else {
         List rowList = this.getRowsFor(tableAlias);
         if (rowList != null && rowList.size() > 0) {
            return (Row)rowList.get(0);
         } else {
            throw new DataAccessException("No rows found for the table " + tableAlias + " in this DataObject");
         }
      }
   }

   @Override
   public Row getFirstRow(String tableAlias, Row condition) throws DataAccessException {
      if (condition != null && tableAlias != null && tableAlias.equals(condition.getTableName())) {
         Row presentRow = this.findRow(condition);
         if (presentRow == null) {
            OUT.log(Level.FINEST, "Row {0} not found in the Index {1} in this DataObject {2}", new Object[]{condition, this.transientRowIndex, this});
            throw new DataAccessException("No rows found for the table [" + tableAlias + "] matching the condition " + condition + " in this DataObject");
         } else {
            return presentRow;
         }
      } else {
         Iterator itr = this.getRows(tableAlias, condition);
         if (itr.hasNext()) {
            return (Row)itr.next();
         } else if (condition == null) {
            OUT.log(Level.FINE, "No rows found for the table {0} in the object {1}", new Object[]{tableAlias, this});
            throw new DataAccessException("No rows found for the table [" + tableAlias + "] in this DataObject");
         } else {
            OUT.log(Level.FINE, "No rows found for the table {0} matching the condition {1} in the object {2}", new Object[]{tableAlias, condition, this});
            throw new DataAccessException("No rows found for the table [" + tableAlias + "] matching the condition " + condition + " in this DataObject");
         }
      }
   }

   @Override
   public Row getFirstRow(String tableAlias, Row condition, Join join) throws DataAccessException {
      Iterator itr = this.getRows(tableAlias, condition, join);
      if (itr.hasNext()) {
         return (Row)itr.next();
      } else {
         OUT.log(
            Level.FINE,
            "No rows found for the table {0}, joined by {3}, matching the condition {1} in the object {2}",
            new Object[]{tableAlias, condition, this, join}
         );
         throw new DataAccessException(
            "No rows found for the table [" + tableAlias + "], joined by " + join + ", matching the condition " + condition + " in this DataObject"
         );
      }
   }

   protected Row getFirstRow(Iterator iterator) {
      return iterator.hasNext() ? (Row)iterator.next() : null;
   }

   @Override
   public Row getRow(String tableAlias, Criteria condition) throws DataAccessException {
      return this.getFirstRow(this.getRows(CriteriaBasedRowIterator.ITERATOR_FOR.SINGLE_ROW, tableAlias, condition, null));
   }

   @Override
   public Row getRow(String tableAlias, Criteria condition, Join join) throws DataAccessException {
      return this.getFirstRow(this.getRows(CriteriaBasedRowIterator.ITERATOR_FOR.SINGLE_ROW, tableAlias, condition, join));
   }

   @Override
   public Row getRow(String tableAlias) throws DataAccessException {
      if (tableAlias == null) {
         throw new DataAccessException("TableAlias cannot be null");
      } else {
         List rowList = this.getRowsFor(tableAlias);
         return rowList != null && rowList.size() > 0 ? (Row)rowList.get(0) : null;
      }
   }

   @Override
   public Row getRow(String tableAlias, Row condition) throws DataAccessException {
      return condition != null && tableAlias != null && tableAlias.equals(condition.getTableName())
         ? this.findRow(condition)
         : this.getFirstRow(this.getRows(tableAlias, condition));
   }

   @Override
   public Row getRow(String tableAlias, Row condition, Join join) throws DataAccessException {
      return this.getFirstRow(this.getRows(tableAlias, condition, join));
   }

   @Override
   public DataObject getDataObject(List tableNames, Row instance) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getDataObject", new Object[]{tableNames, instance});
      if (instance != null && tableNames != null) {
         WritableDataObject dObj = new WritableDataObject();
         dObj.query = this.query;
         dObj.joins = this.joins;
         dObj.tableAliasToTableName = this.tableAliasToTableName;
         String tableName = instance.getTableName();
         if (!tableNames.contains(tableName)) {
            OUT.log(
               Level.FINER,
               "The table corresponding to the specified Row instance {1} should be in the tableNames list {0}",
               new Object[]{tableNames, instance}
            );
            tableNames.add(tableName);
         }

         List joinsForTables = null;
         joinsForTables = this.query == null && this.joins.isEmpty() ? QueryConstructor.getJoins(tableNames) : this.getJoins(tableNames);
         this.populate(dObj, joinsForTables, instance);
         OUT.exiting(CLASS_NAME, "getDataObject", dObj);
         return (DataObject)(getDataObjectCloneExtent.equalsIgnoreCase("all") ? (DataObject)dObj.clone() : dObj);
      } else {
         throw new DataAccessException("Both the condition row and the list of tableNames cannot be of null");
      }
   }

   private void cloneIntoList(Iterator iterator) throws DataAccessException {
      OUT.entering(CLASS_NAME, "cloneIntoList", iterator.hasNext());

      while (iterator.hasNext()) {
         this.add((Row)iterator.next());
      }
   }

   @Override
   public Iterator get(String tableAlias, String columnName) throws DataAccessException {
      OUT.entering(CLASS_NAME, "get", new Object[]{tableAlias, columnName});
      Iterator rows = this.getRows(tableAlias);
      if (!rows.hasNext()) {
         return EMPTY_ITERATOR;
      } else {
         List values = new ArrayList();

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Object value = row.get(columnName);
            values.add(value);
         }

         OUT.exiting(CLASS_NAME, "get", values);
         return values.iterator();
      }
   }

   @Override
   public Iterator get(String tableAlias, int columnIndex) throws DataAccessException {
      Iterator rows = this.getRows(tableAlias);
      if (!rows.hasNext()) {
         return EMPTY_ITERATOR;
      } else {
         List values = new ArrayList();

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Object value = row.get(columnIndex);
            values.add(value);
         }

         OUT.exiting(CLASS_NAME, "get", values);
         return values.iterator();
      }
   }

   @Override
   public Object getFirstValue(String tableAlias, String columnName) throws DataAccessException {
      Row firstRow = this.getFirstRow(tableAlias);
      return firstRow.get(columnName);
   }

   @Override
   public Object getFirstValue(String tableAlias, int columnIndex) throws DataAccessException {
      Row firstRow = this.getFirstRow(tableAlias);
      return firstRow.get(columnIndex);
   }

   @Override
   public Object getValue(String tableAlias, int columnIndex, Row condition) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, condition);
      return firstRow != null ? firstRow.get(columnIndex) : null;
   }

   @Override
   public Object getValue(String tableAlias, String columnName, Row condition) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, condition);
      return firstRow != null ? firstRow.get(columnName) : null;
   }

   @Override
   public Object getValue(String tableAlias, int columnIndex, Row condition, Join join) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, condition, join);
      return firstRow != null ? firstRow.get(columnIndex) : null;
   }

   @Override
   public Object getValue(String tableAlias, String columnName, Row condition, Join join) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, condition, join);
      return firstRow != null ? firstRow.get(columnName) : null;
   }

   @Override
   public Object getValue(String tableAlias, int columnIndex, Criteria criteria) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, criteria);
      return firstRow != null ? firstRow.get(columnIndex) : null;
   }

   @Override
   public Object getValue(String tableAlias, String columnName, Criteria criteria) throws DataAccessException {
      Row firstRow = this.getRow(tableAlias, criteria);
      return firstRow != null ? firstRow.get(columnName) : null;
   }

   @Override
   public List getTableNames() throws DataAccessException {
      Iterator itr = this.tableToRowList.keySet().iterator();
      ArrayList tableNamesList = new ArrayList();

      while (itr.hasNext()) {
         tableNamesList.add(itr.next());
      }

      return tableNamesList;
   }

   @Override
   public void sortRows(String tableAlias, final SortColumn... sortCols) throws DataAccessException {
      if (!AppResources.ALLOW_SORTROWS_ON_IMMUTABLE_DO.equals("true")) {
         this.checkImmutable();
      }

      List<Row> rowList = this.tableToRowList.get(tableAlias);
      if (sortCols == null) {
         throw new DataAccessException("Sort Columns cannot be null.");
      } else {
         if (rowList != null) {
            Row temp = rowList.get(0);

            for (SortColumn column : sortCols) {
               if (column == null) {
                  throw new DataAccessException("The SortColumn cannot be null");
               }

               if (temp.getColumnType(column.getColumnName()).equals("BLOB") || temp.getColumnType(column.getColumnName()).equals("SBLOB")) {
                  OUT.log(Level.SEVERE, "The Column name {0} specified is of BLOB type.", column.getColumnName());
                  throw new DataAccessException("The Column name specified is of BLOB type");
               }

               if (!tableAlias.equals(column.getTableAlias())) {
                  throw new DataAccessException("The specified sortcolumn has different table name");
               }
            }

            Collections.sort(
               rowList,
               new Comparator<Row>() {
                  private int i = 0;
                  private Object obj1;
                  private Object obj2;

                  protected String nextName() {
                     return this.i < sortCols.length ? sortCols[this.i].getColumn().getColumnName() : "";
                  }

                  protected int getMultiplier() {
                     return sortCols[this.i].isAscending() ? 1 : -1;
                  }

                  public int compare(Row r1, Row r2) {
                     try {
                        int result = 0;
                        String name = this.nextName();
                        if (!name.isEmpty()) {
                           this.obj1 = r1.get(name);
                           this.obj2 = r2.get(name);
                           if (this.obj1 instanceof String && this.obj2 instanceof String && !sortCols[this.i].isCaseSensitive()) {
                              result = this.obj1 == null && this.obj2 == null
                                 ? 0
                                 : (
                                    this.obj1 == null
                                       ? -1 * this.getMultiplier()
                                       : (
                                          this.obj2 == null
                                             ? 1 * this.getMultiplier()
                                             : ((String)this.obj1).compareToIgnoreCase((String)this.obj2) * this.getMultiplier()
                                       )
                                 );
                           } else {
                              result = this.obj1 == null && this.obj2 == null
                                 ? 0
                                 : (
                                    this.obj1 == null
                                       ? -1 * this.getMultiplier()
                                       : (
                                          this.obj2 == null
                                             ? 1 * this.getMultiplier()
                                             : ((Comparable)this.obj1).compareTo((Comparable)this.obj2) * this.getMultiplier()
                                       )
                                 );
                           }

                           if (result == 0) {
                              this.i++;
                              return this.compare(r1, r2);
                           }
                        }

                        this.i = 0;
                        return result;
                     } catch (ClassCastException var5) {
                        WritableDataObject.OUT.log(Level.SEVERE, "Only Column values of the same type is supported.");
                        throw var5;
                     }
                  }

                  // $VF: synthetic method
                  // $VF: bridge method
                  @Override
                  public int compare(Object var1, Object var2) {
                     return this.compare((Row)var1, (Row)var2);
                  }
               }
            );
         }
      }
   }

   @Override
   public boolean containsTable(String tableAlias) throws DataAccessException {
      return this.tableToRowList.get(tableAlias) != null;
   }

   @Override
   public void set(String tableAlias, String columnName, Object value) throws DataAccessException {
      this.checkImmutable();
      Iterator itr = this.getRows(tableAlias);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnName, value);
         this.updateRow(row);
      }
   }

   @Override
   public void set(String tableAlias, int columnIndex, Object value) throws DataAccessException {
      this.checkImmutable();
      Iterator itr = this.getRows(tableAlias);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnIndex, value);
         this.updateRow(row);
      }
   }

   @Override
   public void set(String tableAlias, String columnName, Object value, Criteria criteria) throws DataAccessException {
      this.checkImmutable();
      Iterator<?> itr = this.getRows(tableAlias, criteria);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnName, value);
         this.updateRow(row);
      }
   }

   @Override
   public void set(String tableAlias, int columnIndex, Object value, Row condition) throws DataAccessException {
      this.checkImmutable();
      Iterator<?> itr = this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnIndex, value);
         this.updateRow(row);
      }
   }

   @Override
   public void set(String tableAlias, String columnName, Object value, Row condition) throws DataAccessException {
      this.checkImmutable();
      Iterator<?> itr = this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnName, value);
         this.updateRow(row);
      }
   }

   @Override
   public void set(String tableAlias, int columnIndex, Object value, Criteria criteria) throws DataAccessException {
      this.checkImmutable();
      Iterator<?> itr = this.getRows(tableAlias, criteria);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         row.set(columnIndex, value);
         this.updateRow(row);
      }
   }

   @Override
   public void addRow(Row newRow) throws DataAccessException {
      this.checkImmutable();
      this.modCount++;
      if (this.isPKNull(newRow)) {
         OUT.log(Level.FINE, "Value for at least one of the PK columns is null in the row {0}", newRow);
      }

      if (!this.add(newRow)) {
         OUT.log(Level.FINEST, "Already a row with the same set of primary keys as the passed row {0} found in this object {1}", new Object[]{newRow, this});
         throw new DataAccessException(
            "Already a row with the same set of primary keys found in this object, this row " + newRow + " already exists in this dataobject " + this
         );
      } else {
         this.validated = false;
         this.addToOperations(1, newRow, null);
      }
   }

   @Override
   public void updateBlindly(Row row) throws DataAccessException {
      String tableName = row.getOriginalTableName();
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var5) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var5);
      }

      if (tabDef != null && tabDef.isDirtyWriteCheckColumnsDefined()) {
         throw new DataAccessException("DO.updateBlindly(row) is not allowed for dirty-write protected table : " + tableName);
      } else {
         Row existingRow = this.findRow(row);
         if (existingRow != null) {
            throw new DataAccessException(
               "Already a row ["
                  + existingRow
                  + "] with the same set of Primary Key found in this DO, hence updateBlindly(row) cannot be used for this row :: ["
                  + row
                  + "]. Instead use updateRow(row)"
            );
         } else if (row.hasUVGColInPK() && row.hasUVHValueInPK()) {
            throw new DataAccessException("The value in the PK Column cannot be a UniqueValueHolder object, it should be proper Integer/Long value :: " + row);
         } else {
            if (row.getChangedColumnIndex() != null) {
               this.validated = false;
               this.addBlindly(row);
               this.addToOperations(2, row, null);
            } else {
               OUT.log(Level.WARNING, "No column value seems to be changed in this row :: [{0}], hence ignoring this row for the updateBlindly operation", row);
            }
         }
      }
   }

   @Override
   public void updateRow(Row modifRow) throws DataAccessException {
      this.updateRow(modifRow, true);
   }

   private void updateRow(Row modifRow, boolean useChangeColumnIndex) throws DataAccessException {
      if (this.writeProtectedTables.contains(modifRow.getOriginalTableName())) {
         throw new DataAccessException(
            "Dirty-write-check-Columns is not included in selectColumns for this table: [ " + modifRow.getOriginalTableName() + " ] in the SelectQuery"
         );
      } else {
         this.checkImmutable();
         if (!useChangeColumnIndex || modifRow.getChangedColumnIndex() != null) {
            Row row = this.findRow(modifRow);
            boolean pkModif = false;
            if (row == null) {
               if (modifRow.hasPKChanged()) {
                  this.reIndex(modifRow);
                  row = this.findRow(modifRow);
                  pkModif = true;
               }

               if (row == null) {
                  OUT.log(Level.FINEST, "Specified row {0} is not found in this object {1}", new Object[]{modifRow, this});
                  return;
               }
            }

            if (!pkModif) {
               this.update(row, modifRow);
            }

            this.validated = false;
            if (row.getChangedColumnIndex() != null) {
               this.addToOperations(2, row, null);
            }
         }
      }
   }

   private void updateRow(Row modifRow, List<Column> passedDOSelectCols, List<Column> selectCols) throws DataAccessException {
      if (this.writeProtectedTables.contains(modifRow.getOriginalTableName())) {
         throw new DataAccessException(
            "Dirty-write-check-Columns is not included in selectColumns for this table: [ " + modifRow.getOriginalTableName() + " ] in the SelectQuery"
         );
      } else {
         this.checkImmutable();
         Row row = this.findRow(modifRow);
         int size = passedDOSelectCols.size();

         for (int i = 0; i < size; i++) {
            Column col = passedDOSelectCols.get(i);
            String colTable = col.getTableAlias();
            if (selectCols.contains(col) && modifRow.getOriginalTableName().equals(colTable)) {
               int colIndx = col.getColumnIndex();
               Object modifValue = modifRow.get(colIndx);
               if (!this.checkEquals(row.get(colIndx), modifValue)) {
                  row.set(colIndx, modifValue);
               }
            }
         }

         this.validated = false;
         if (row.getChangedColumnIndex() != null) {
            this.addToOperations(2, row, null);
         }
      }
   }

   public HashMap getOperationTables() {
      return this.operTypeVsOperTables;
   }

   @Override
   public int size(String tableAlias) {
      if (tableAlias == null) {
         OUT.log(Level.FINEST, "TableAlias must not be null {0}", tableAlias);
         return -1;
      } else if (this.tableToRowList == null) {
         OUT.log(Level.FINEST, "No row found in DataObject {0}", this);
         return -1;
      } else if (!this.tableToRowList.containsKey(tableAlias)) {
         OUT.log(Level.FINEST, "No row found for tableName {0} in DataObject {1}", new Object[]{tableAlias, this});
         return -1;
      } else {
         List rows = this.tableToRowList.get(tableAlias);
         return rows.size();
      }
   }

   @Override
   public void deleteRow(Row delRow) throws DataAccessException {
      this.deleteRow(delRow, false);
   }

   @Override
   public void deleteRowIgnoreFK(Row delRow) throws DataAccessException {
      this.deleteRow(delRow, false, false);
   }

   int deleteRow(Row delRow, boolean sameRef) throws DataAccessException {
      return this.deleteRow(delRow, sameRef, true);
   }

   int deleteRow(Row delRow, boolean sameRef, boolean onDeleteCascade) throws DataAccessException {
      this.checkImmutable();
      this.modCount++;
      Row row = null;
      if (sameRef) {
         row = delRow;
      } else {
         row = this.findRow(delRow);
      }

      if (row == null) {
         OUT.log(Level.FINEST, "Specified row {0} is not found in this object {1}", new Object[]{delRow, this});
         return -1;
      } else {
         this.actualRowDeleted = row;
         if (onDeleteCascade) {
            List referringRows = new ArrayList();
            this.loadRefRows(row.getTableName(), row, referringRows);
            Object obj = null;

            for (int i = 0; i < referringRows.size(); i++) {
               obj = referringRows.get(i);
               if (obj == row) {
                  referringRows.remove(i);
                  i--;
               }
            }

            int size = referringRows.size();
            if (size > 0) {
               for (int ix = 0; ix < size; ix++) {
                  Row rowToDelete = (Row)referringRows.get(ix);
                  this.deleteAndUpdateOperInfo(rowToDelete, rowToDelete.getTableName());
               }
            }
         }

         Object obj1 = null;
         List rowList = this.getRowsFor(row.getTableName());
         int delIndex = -1;
         if (rowList == null) {
            return -1;
         } else {
            for (int ix = 0; ix < rowList.size(); ix++) {
               obj1 = rowList.get(ix);
               if (obj1 == row) {
                  delIndex = ix;
                  break;
               }
            }

            if (delIndex != -1) {
               this.deleteAndUpdateOperInfo(row, row.getTableName());
               this.actualRowDeleted = null;
               this.validated = false;
            }

            return delIndex;
         }
      }
   }

   int deleteAndReturnIndex(Row toDelete) throws DataAccessException {
      return this.deleteAndReturnIndex(toDelete, false);
   }

   int deleteAndReturnIndex(Row toDelete, boolean sameRef) throws DataAccessException {
      return this.deleteRow(toDelete, sameRef);
   }

   int deleteAndReturnIndex(Row toDelete, boolean sameRef, boolean onDeleteCascade) throws DataAccessException {
      return this.deleteRow(toDelete, sameRef, onDeleteCascade);
   }

   private void loadRefRows(String tableAlias, Row toDelete, List referringRows) throws DataAccessException {
      List tablesToDelete = this.getListOfReferringTableNames(tableAlias);
      OUT.log(Level.FINE, "List of referring table are {0} for table {1}", new Object[]{tablesToDelete, tableAlias});
      if (tablesToDelete == null) {
         referringRows.add(toDelete);
      } else {
         int size = tablesToDelete.size();

         for (int i = 0; i < size; i++) {
            String name = (String)tablesToDelete.get(i);
            Join join = null;
            List fkDefs = null;

            try {
               fkDefs = MetaDataUtil.getForeignKeys(tableAlias, name);
            } catch (MetaDataException var15) {
               OUT.log(Level.FINEST, "Exception occured while getting the foreign key definitions between {0} and {1}", new Object[]{tableAlias, name});
               fkDefs = new ArrayList();
            }

            if (name.equals(tableAlias)) {
               join = this.getJoinForSelfRefTables(name);
            } else {
               join = this.getJoin(tableAlias, name);
            }

            OUT.log(Level.FINEST, "Join returned {0}", join);
            Iterator itr = this.getRows(name, toDelete, join);

            while (itr.hasNext()) {
               Row refRow = (Row)itr.next();
               int fkSize = fkDefs.size();

               for (int j = 0; j < fkSize; j++) {
                  ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkDefs.get(j);
                  this.handleFKConstraint(toDelete, refRow, fkDef, referringRows);
               }
            }
         }

         referringRows.add(toDelete);
      }
   }

   private void handleFKConstraint(Row toDelete, Row refRow, ForeignKeyDefinition fkDef, List referringRows) throws DataAccessException {
      int constraint = fkDef.getConstraints();
      switch (constraint) {
         case 0:
            OUT.log(
               Level.FINEST,
               "Encountered a table {0} with ON_DELETE_RESTRICT option. So, avoiding the delete of Row {1}",
               new Object[]{refRow.getTableName(), toDelete}
            );
            throw new DataAccessException("ForeignKey constraint fails. Cannot delete Row" + toDelete);
         case 1:
            this.loadRefRows(refRow.getTableName(), refRow, referringRows);
            break;
         case 2:
            List columnList = fkDef.getForeignKeyColumns();
            int colSize = columnList.size();

            for (int i = 0; i < colSize; i++) {
               ForeignKeyColumnDefinition fkcd = (ForeignKeyColumnDefinition)columnList.get(i);
               ColumnDefinition lcd = fkcd.getLocalColumnDefinition();
               String refColumnName = fkcd.getReferencedColumnDefinition().getColumnName();
               String columnName = lcd.getColumnName();
               if (toDelete.get(refColumnName).equals(refRow.get(columnName))) {
                  refRow.set(lcd.getColumnName(), null);
               }
            }

            this.updateRow(refRow);
            break;
         case 3:
            List columnList = fkDef.getForeignKeyColumns();
            int colSize = columnList.size();

            for (int i = 0; i < colSize; i++) {
               ForeignKeyColumnDefinition fkcd = (ForeignKeyColumnDefinition)columnList.get(i);
               ColumnDefinition lcd = fkcd.getLocalColumnDefinition();
               Object defaultValue = lcd.getDefaultValue();
               refRow.set(lcd.getColumnName(), defaultValue);
            }

            this.updateRow(refRow);
      }
   }

   private Join getJoinForSelfRefTables(String tableName) throws DataAccessException {
      ForeignKeyDefinition fkDef = QueryConstructor.getSuitableFK(tableName, tableName);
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

      return new Join(slaveTable, masterTable, slaveColumns, masterColumns, 2);
   }

   private void deleteAndUpdateOperInfo(Row toDelete, String tableAlias) throws DataAccessException {
      this.delete(toDelete);
      this.cleanUpTableName(tableAlias);
      OUT.log(Level.FINEST, "Adding Delete ActionInfo for {0} ", toDelete);
      this.addToOperations(3, toDelete, null);
   }

   private List getListOfReferringTableNames(String parentTableName) throws DataAccessException {
      List refTableList = null;

      try {
         List tableNames = this.getTableNames();
         List tableDefs = MetaDataUtil.getAllRelatedTableDefinitions(parentTableName);
         if (tableDefs == null) {
            return null;
         } else {
            int size = tableDefs.size();

            for (int i = 0; i < size; i++) {
               String tableName = ((TableDefinition)tableDefs.get(i)).getTableName();
               if (tableNames.contains(tableName)) {
                  if (refTableList == null) {
                     refTableList = new ArrayList();
                  }

                  refTableList.add(tableName);
               }
            }

            return refTableList;
         }
      } catch (MetaDataException var8) {
         throw new DataAccessException(var8.getMessage(), var8);
      }
   }

   @Override
   public void deleteRows(String tableAlias, Criteria condition) throws DataAccessException {
      this.checkImmutable();
      Iterator itr = this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         itr.next();
         itr.remove();
      }
   }

   @Override
   public void deleteRows(String tableAlias, Row condition) throws DataAccessException {
      this.checkImmutable();
      Iterator itr = this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         itr.next();
         itr.remove();
      }
   }

   @Override
   public void deleteRowsIgnoreFK(String tableAlias, Criteria condition) throws DataAccessException {
      this.checkImmutable();
      CriteriaBasedRowIterator itr = (CriteriaBasedRowIterator)this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         itr.next();
         itr.removeIgnoreFK();
      }
   }

   @Override
   public void deleteRowsIgnoreFK(String tableAlias, Row condition) throws DataAccessException {
      this.checkImmutable();
      RowIterator itr = (RowIterator)this.getRows(tableAlias, condition);

      while (itr.hasNext()) {
         itr.next();
         itr.removeIgnoreFK();
      }
   }

   private void cleanUpTableName(String tableAlias) throws DataAccessException {
      List tableNames = this.getTableNames();
      Iterator itr = this.getRows(tableAlias);
      if (!itr.hasNext()) {
         tableNames.remove(tableAlias);
      }
   }

   public List getDataObjects() throws DataAccessException {
      OUT.entering(CLASS_NAME, "getDataObjects");
      if (this.query == null) {
         OUT.log(
            Level.FINER,
            "DataObject.getDataObjects() method can be invoked only on DataObject instances that are retrieved from the database. The object, which the method is invoked on, is {0}",
            this
         );
         throw new DataAccessException("DataObject.getDataObjects() method can be invoked only on DataObject instances that are retrieved from the database");
      } else {
         List subObjects = new ArrayList();
         List tableNames = this.query.getTableList();
         Table primaryTable = (Table)tableNames.get(0);
         String primaryTableName = primaryTable.getTableAlias();
         Iterator itr = this.getRows(primaryTableName);

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            WritableDataObject subDObj = new WritableDataObject();
            subDObj.query = this.query;
            subDObj.joins = this.joins;
            subDObj.tableAliasToTableName = this.tableAliasToTableName;
            this.populate(subDObj, this.joins, row);
            if (getDataObjectCloneExtent.equalsIgnoreCase("all")) {
               subObjects.add((DataObject)subDObj.clone());
            } else {
               subObjects.add(subDObj);
            }
         }

         OUT.exiting(CLASS_NAME, "getDataObjects", subObjects);
         return subObjects;
      }
   }

   @Override
   public List getOperations() {
      List operations = new ArrayList();

      for (WritableDataObject.OperationTables ot : this.operTypeVsOperTables.values()) {
         Iterator actionItr = ot.getActions().values().iterator();

         while (actionItr.hasNext()) {
            operations.addAll((List)actionItr.next());
         }
      }

      return operations;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      if (AppResources.DISABLE_DO_LOGGING) {
         OUT.log(Level.FINE, "Dataobject is not logged as disable.do.logging property is set");
         return buff.toString();
      } else {
         buff.append("<WritableDataObject");
         if (this.immutable) {
            buff.append(" immutable=true");
         }

         buff.append(">\n");

         try {
            List tableNames = this.getTableNames();
            if (tableNames != null) {
               buff.append(" <Tables>\n");
               buff.append(tableNames);
               buff.append(" </Tables>\n");
            }
         } catch (Exception var6) {
            OUT.log(Level.FINER, "Exception while appending tablenames", (Throwable)var6);
         }

         if (this.query != null) {
            buff.append(this.query + "\n");
         }

         if (this.joins != null) {
            buff.append(" <JoinsInDO>\n");
            int joinsSize = this.joins.size();

            for (int i = 0; i < joinsSize; i++) {
               buff.append("  ").append(this.joins.get(i)).append("\n");
            }

            buff.append(" </JoinsInDO>\n");
         }

         List operations = this.getOperations();
         if (operations != null) {
            buff.append(" <Operations>\n");
            int operationSize = operations.size();

            for (int i = 0; i < operationSize; i++) {
               buff.append("  ").append(operations.get(i)).append("\n");
            }

            buff.append(" </Operations>\n");
         }

         List rowList = this.getAllRows();
         if (rowList != null) {
            buff.append(" <Rows>\n");
            int rowSize = rowList.size();

            for (int i = 0; i < rowSize; i++) {
               buff.append("  ").append(rowList.get(i)).append("\n");
            }

            buff.append(" </Rows>\n");
         }

         buff.append("</WritableDataObject>\n");
         return buff.toString();
      }
   }

   public void clearOperations() {
      this.clearOperations(false);
   }

   /** @deprecated */
   public void clearOperations(boolean clearOriginalValues) {
      this.checkImmutable();
      List operations = this.getOperations();
      int size = operations.size();

      for (int i = 0; i < size; i++) {
         ActionInfo info = (ActionInfo)operations.get(i);
         Row row = info.getValue();
         row.markAsClean();
      }

      if (clearOriginalValues) {
         for (Row r : this.getAllRows()) {
            r.clearOriginalValues();
         }
      }

      this.operTypeVsOperTables = new HashMap<>();
      this.deleteRowIndex = null;
      this.transientRowIndex = null;
   }

   private void populate(WritableDataObject dObj, List joins, Row row) throws DataAccessException {
      ArrayList clonedJoins = new ArrayList(joins);
      Iterator dObjIterator = null;
      int dObjInitialSize = 0;
      int dObjChangedSize = 0;
      String rowTableName = row.getTableName();
      Row condRow = this.findRow(row);
      if (condRow == null) {
         OUT.log(
            Level.FINEST,
            "Specified row {0} not found in the dataObject {1} , the transientRowIndex {2} and is PK changed {3}",
            new Object[]{row, this, this.transientRowIndex, row.hasPKChanged()}
         );
         throw new DataAccessException("Specified row " + row + " not found in the dataObject.");
      } else {
         if (getDataObjectCloneExtent.equalsIgnoreCase("ignore_uvh")) {
            dObj.addBlindly((Row)condRow.clone());
         } else {
            dObj.addBlindly(condRow);
         }

         dObjChangedSize++;

         label70:
         while (dObjChangedSize > dObjInitialSize) {
            dObjInitialSize = dObjChangedSize;
            Iterator joinIterator = clonedJoins.iterator();
            String tableNameToBeFetchedFromdObj = null;
            String tableNameToBeFetchedFromActualDO = null;

            while (true) {
               Join join;
               while (true) {
                  if (!joinIterator.hasNext()) {
                     continue label70;
                  }

                  join = (Join)joinIterator.next();
                  OUT.log(Level.FINEST, "Starting to process the join :: {0}", join);
                  String baseTableName = join.getBaseTableAlias();
                  String referenceTableName = join.getReferencedTableAlias();
                  tableNameToBeFetchedFromActualDO = null;
                  tableNameToBeFetchedFromdObj = null;
                  if (dObj.containsTable(baseTableName) && !dObj.containsTable(referenceTableName)) {
                     tableNameToBeFetchedFromdObj = baseTableName;
                     tableNameToBeFetchedFromActualDO = referenceTableName;
                     break;
                  }

                  if (!dObj.containsTable(baseTableName) && dObj.containsTable(referenceTableName)) {
                     tableNameToBeFetchedFromdObj = referenceTableName;
                     tableNameToBeFetchedFromActualDO = baseTableName;
                     break;
                  }
               }

               dObjIterator = dObj.getRows(tableNameToBeFetchedFromdObj);

               while (dObjIterator.hasNext()) {
                  Row r = (Row)dObjIterator.next();
                  OUT.log(Level.FINEST, "Processing Row :: {0} for Join :: {1}", new Object[]{r, join});

                  for (Iterator iterator = this.getRows(tableNameToBeFetchedFromActualDO, r, join); iterator.hasNext(); dObjChangedSize++) {
                     Row rowToBeAdded = (Row)iterator.next();
                     if (dObj.findRow(rowToBeAdded) == null) {
                        if (getDataObjectCloneExtent.equalsIgnoreCase("ignore_uvh")) {
                           dObj.addBlindly((Row)rowToBeAdded.clone());
                        } else {
                           dObj.addBlindly(rowToBeAdded);
                        }
                     }

                     OUT.log(Level.FINEST, "Row added in the returnDO :: {0}", rowToBeAdded);
                  }
               }

               if (dObjChangedSize > dObjInitialSize) {
                  OUT.log(Level.FINEST, "Removed Join :: {0}", join);
                  joinIterator.remove();
               }
            }
         }

         OUT.log(Level.FINEST, "dObj :: {0}", dObj);
      }
   }

   void deleteActionInfo(String tableName) {
      for (int i = 1; i < this.operName.length; i++) {
         WritableDataObject.OperationTables operTables = this.operTypeVsOperTables.get(this.operName[i]);
         if (operTables != null) {
            operTables.getActions().remove(tableName);
         }
      }
   }

   void addToOperations(int operation, Row value, Criteria condition) {
      if (this.getTrackOperations()) {
         if (!value.getTableName().equals(value.getOriginalTableName())) {
            this.tableAliasToTableName.put(value.getTableName(), value.getOriginalTableName());
         }

         WritableDataObject.OperationTables tAction = this.operTypeVsOperTables.get(this.operName[operation]);
         if (tAction == null) {
            tAction = new WritableDataObject.OperationTables(operation);
            this.operTypeVsOperTables.put(this.operName[operation], tAction);
         }

         tAction.addActionInfo(value, condition);
      }
   }

   public HashMap sortActionInfos() throws DataAccessException {
      HashMap sortedLists = new HashMap();

      for (int i = 1; i < this.operName.length; i++) {
         String operationName = this.operName[i];
         WritableDataObject.OperationTables operTable = this.operTypeVsOperTables.get(operationName);
         if (operTable != null) {
            HashMap tableVsActionList = operTable.getActions();
            List involvedTables = operTable.getTablesInvolved();
            List sortedTables = PersistenceUtil.sortTables(this, involvedTables);
            if (operationName.equals("delete")) {
               ArrayList deleteTableList = new ArrayList();

               for (int k = sortedTables.size() - 1; k >= 0; k--) {
                  deleteTableList.add(sortedTables.get(k));
               }

               sortedTables = deleteTableList;
            }

            for (String tableName : sortedTables) {
               List actList = (List)tableVsActionList.get(tableName);
               List sortedActList = (List)sortedLists.get(operationName);
               if (sortedActList == null) {
                  sortedActList = new ArrayList();
                  sortedLists.put(operationName, sortedActList);
               }

               sortedActList.addAll(actList);
            }
         }
      }

      return sortedLists;
   }

   private void remove(Row toRemove, Map tableNameToRowList) {
      String name = toRemove.getTableName();
      List list = (List)tableNameToRowList.get(name);
      boolean remove = list.remove(toRemove);
   }

   private Criteria getCriteriaForSelfRefTable(String tableAlias, Row row) throws DataAccessException {
      Criteria criteria = null;
      String name = row.getTableName();
      ForeignKeyDefinition fkDefn = QueryConstructor.getSuitableFK(name, name);
      if (fkDefn == null) {
         return null;
      } else {
         List fkColDefs = fkDefn.getForeignKeyColumns();
         if (fkColDefs != null && !fkColDefs.isEmpty()) {
            int size = fkColDefs.size();

            for (int i = 0; i < size; i++) {
               ForeignKeyColumnDefinition fkCol = (ForeignKeyColumnDefinition)fkColDefs.get(i);
               ColumnDefinition refColDef = fkCol.getReferencedColumnDefinition();
               ColumnDefinition localColDef = fkCol.getLocalColumnDefinition();
               String refColName = refColDef.getColumnName();
               String localColName = localColDef.getColumnName();
               if (criteria == null) {
                  criteria = new Criteria(Column.getColumn(row.getTableName(), refColName), row.get(localColName), 0);
               } else {
                  Criteria crt = new Criteria(Column.getColumn(tableAlias, refColName), row.get(localColName), 0);
                  criteria = criteria.and(crt);
               }
            }

            return criteria;
         } else {
            return null;
         }
      }
   }

   private Criteria getCriteriaForSelfRefTable(String tableAlias, Row row, Join join) throws DataAccessException {
      OUT.log(Level.FINER, "Table {0} Row {1} Join {2}", new Object[]{tableAlias, row, join});
      if (join.getBaseTableColumnIndices() == null) {
         PersistenceUtil.populateColumnIndicesInformation(join);
      }

      int[] refColIndices = join.getReferencedTableColumnIndices();
      int[] baseColIndices = join.getBaseTableColumnIndices();
      int[] keyIndices = row.getKeyIndices();
      int[] toComp = Arrays.equals(keyIndices, baseColIndices) ? refColIndices : baseColIndices;
      Criteria criteria = null;
      int length = toComp.length;

      for (int i = 0; i < length; i++) {
         OUT.log(Level.FINER, "BaseTableColumn {0} ReferenceTableColumn {1}", new Object[]{join.getBaseTableColumn(i), join.getReferencedTableColumn(i)});
         if (criteria == null) {
            criteria = new Criteria(new Column(tableAlias, toComp[i]), row.get(keyIndices[i]), 0);
         } else {
            Criteria crt = new Criteria(new Column(tableAlias, toComp[i]), row.get(keyIndices[i]), 0);
            criteria = criteria.and(crt);
         }
      }

      return criteria;
   }

   private ActionInfo getActionInfoForDelete(Row originalRow, ActionInfo inCache) {
      Row clonedRow = (Row)originalRow.clone();
      clonedRow.deletedAt = String.valueOf(System.currentTimeMillis());
      if (inCache == null) {
         inCache = new ActionInfo(3, clonedRow, null);
      } else {
         inCache.setValue(clonedRow);
         inCache.setOperation(3);
      }

      return inCache;
   }

   @Override
   public void merge(DataObject dob) throws DataAccessException {
      this.merge(dob, false);
   }

   @Override
   public void merge(DataObject dob, boolean considerChangedColsAlone) throws DataAccessException {
      this.checkImmutable();
      this.modCount++;
      WritableDataObject writableDO = null;

      try {
         writableDO = (WritableDataObject)dob;
      } catch (ClassCastException var16) {
         throw new DataAccessException("Merge can be called only passing WritableDataObject, merging other implementations of DataObject are not supported");
      }

      List passedOperations = writableDO.getOperations();
      int operSize = passedOperations.size();

      for (int i = 0; i < operSize; i++) {
         boolean alreadyDeleted = false;
         ActionInfo action = (ActionInfo)passedOperations.get(i);
         int operation = action.getOperation();
         Row row = action.getValue();
         row = (Row)row.clone();
         Row origRow = this.findRow(row);

         for (ActionInfo actInfo : this.getOperations()) {
            Row oldRow = actInfo.getValue();
            if (actInfo.getOperation() == 3 && oldRow.getPKValues().equals(row.getPKValues())) {
               alreadyDeleted = true;
            }
         }

         if (!alreadyDeleted) {
            switch (operation) {
               case 1:
                  if (origRow != null) {
                     OUT.log(
                        Level.FINEST, "Already a row with the same set of primary keys and ActionInfo {0} found in this object {1}", new Object[]{row, this}
                     );
                     throw new DataAccessException("Already a row with the same set of primary keys and ActionInfo " + row + " found in this object " + this);
                  }

                  this.addBlindly(row);
                  this.addToOperations(operation, row, null);
                  break;
               case 2:
                  if (origRow != null) {
                     if (AppResources.USE_MERGE_UPDATE_OLD_BEHAVIOR) {
                        this.update(origRow, row);
                        this.addToOperations(operation, row, null);
                     } else if (origRow.getOperationIndex() == 2) {
                        this.updateMerge(origRow, row);
                     } else if (considerChangedColsAlone) {
                        this.updateMerge(origRow, row);
                        this.addToOperations(operation, row, null);
                     } else {
                        this.updateRow(row);
                     }
                  } else {
                     this.addBlindly(row);
                     this.addToOperations(operation, row, null);
                  }
                  break;
               case 3:
                  if (origRow != null) {
                     this.deleteRow(row);
                  } else {
                     this.addToOperations(operation, row, null);
                  }
                  break;
               default:
                  throw new DataAccessException("Unknown operation " + operation + " specified in the passed DataObject.");
            }
         }
      }

      List rows = writableDO.getAllRows();
      int rowSize = rows.size();

      for (int j = 0; j < rowSize; j++) {
         boolean alreadyDeleted = false;
         Row passedRow = (Row)rows.get(j);

         for (ActionInfo actInfox : this.getOperations()) {
            Row oldRow = actInfox.getValue();
            if (actInfox.getOperation() == 3 && oldRow.getPKValues().equals(passedRow.getPKValues())) {
               alreadyDeleted = true;
            }
         }

         if (!alreadyDeleted) {
            if (AppResources.CLONE_ROWS_IN_MERGE_INCOMINGDO) {
               this.add(passedRow, true);
            } else {
               this.add(passedRow);
            }

            this.fillTableAliasToTableName(passedRow);
         }
      }

      List joinsInDataObjToMerge = writableDO.joins;
      int joinsSize = joinsInDataObjToMerge.size();

      for (int j = 0; j < joinsSize; j++) {
         Join joinToAdd = (Join)joinsInDataObjToMerge.get(j);
         if (!this.hasJoin(joinToAdd)) {
            this.addJoin(joinToAdd);
         }
      }
   }

   private void fillTableAliasToTableName(Row row) {
      String tabAlias = row.getTableName();
      String tabName = row.getOriginalTableName();
      this.fillTableAliasToTableName(tabAlias, tabName);
   }

   private void fillTableAliasToTableName(String tabAlias, String tabName) {
      if (!tabAlias.equals(tabName)) {
         this.tableAliasToTableName.put(tabAlias, tabName);
      }
   }

   private Map getTableVsKeyIndices(Map tableVsIndices) throws DataAccessException {
      HashMap map = new HashMap(tableVsIndices.size());

      try {
         for (Entry entry : tableVsIndices.entrySet()) {
            Table table = (Table)entry.getKey();
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(table.getTableName());
            int[] keyIndices = td.getKeyIndices();
            map.put(table, keyIndices);
         }

         return map;
      } catch (MetaDataException var8) {
         throw new DataAccessException(var8.getMessage(), var8);
      }
   }

   private boolean isKeyIndex(int index, int[] keyIndices) {
      for (int i = 0; i < keyIndices.length; i++) {
         if (keyIndices[i] == index) {
            return true;
         }
      }

      return false;
   }

   private void process(DataSet ds) throws DataAccessException {
      OUT.entering(CLASS_NAME, "process", ds);
      Row DUMMY_ROW = new Row();

      try {
         SelectQuery sq = (SelectQuery)ds.getSelectQuery();
         List tables = sq.getTableList();
         OUT.log(Level.FINEST, "Table List {0}", tables);
         List selectColumns = sq.getSelectColumns();
         WritableDataObject.TableMappings[] tMapArr = this.getTableMappings(tables, selectColumns, sq);

         while (ds.next()) {
            for (int k = 0; k < tMapArr.length; k++) {
               WritableDataObject.TableMappings tMap = tMapArr[k];
               int[] keyIndices = tMap.getKeyIndices();
               int[] indices = tMap.getColumnIndices();
               Object[] values = new Object[indices.length];

               for (int i = 0; i < indices.length; i++) {
                  if (indices[i] == 0) {
                     values[i] = null;
                  } else {
                     values[i] = ds.getValue(indices[i]);
                  }

                  if (values[i] == null && Arrays.binarySearch(keyIndices, i + 1) >= 0) {
                     values = null;
                     break;
                  }
               }

               if (values != null) {
                  DUMMY_ROW.reinit(tMap.getTableName(), tMap.getTableAlias(), values);
                  this.add(DUMMY_ROW, true);
               }
            }
         }
      } catch (SQLException var13) {
         var13.printStackTrace();
         OUT.log(Level.SEVERE, "Exception occured during processing the DataSet {0}", ds);
         throw new DataAccessException("Exception occured during processing the DataSet " + ds, var13);
      }
   }

   private List getJoins(List tableNames) throws DataAccessException {
      List toBeJoined = new ArrayList(tableNames);
      String tableName = (String)toBeJoined.remove(0);
      List newJoins = new ArrayList();
      if (this.joins != null) {
         this.formJoinsFromJoins(tableName, newJoins, toBeJoined);
      }

      this.formJoinsFromMetaData(tableName, newJoins, toBeJoined);
      return newJoins;
   }

   private void formJoinsFromJoins(String tableName, List newJoins, List toBeJoined) throws DataAccessException {
      OUT.entering(CLASS_NAME, "formJoinsFromJoins", new Object[]{tableName, newJoins, toBeJoined});

      for (int i = 0; i < toBeJoined.size(); i++) {
         String relatedTableName = (String)toBeJoined.get(i);
         Join join = this.getJoinFromJoins(tableName, relatedTableName);
         if (join != null) {
            toBeJoined.remove(i);
            newJoins.add(join);
            this.formJoinsFromJoins(relatedTableName, newJoins, toBeJoined);
            i = -1;
         }
      }

      OUT.log(Level.FINEST, "Returning from formJoins joins={0} toBeJoined={1}", new Object[]{newJoins, toBeJoined});
   }

   private void formJoinsFromMetaData(String tableName, List newJoins, List toBeJoined) throws DataAccessException {
      OUT.entering(CLASS_NAME, "formJoinsFromMetaData", new Object[]{tableName, newJoins, toBeJoined});

      for (int i = 0; i < toBeJoined.size(); i++) {
         String relatedTableName = (String)toBeJoined.get(i);
         Join join = this.getJoinFromMetaData(tableName, relatedTableName);
         if (join != null) {
            toBeJoined.remove(i);
            newJoins.add(join);
            this.formJoinsFromMetaData(relatedTableName, newJoins, toBeJoined);
            i = -1;
         }
      }

      OUT.log(Level.FINEST, "Returning from formJoins joins={0} toBeJoined={1}", new Object[]{newJoins, toBeJoined});
   }

   private Join getJoin(String table1, String table2) throws DataAccessException {
      return this.getJoin(table1, table2, null);
   }

   private Join getJoin(String table1, String table2, String colName) throws DataAccessException {
      Join join = null;
      if (this.joins != null) {
         join = this.getJoinFromJoins(table1, table2);
      }

      if (join == null) {
         if (colName == null) {
            join = this.getJoinFromMetaData(table1, table2);
         } else {
            join = this.getJoinFromMetaData(table1, table2, colName);
         }
      }

      return join;
   }

   private Join getJoinFromMetaData(String table1, String table2) throws DataAccessException {
      return this.getJoinFromMetaData(table1, table2, null);
   }

   private Join getJoinFromMetaData(String table1, String table2, String colName) throws DataAccessException {
      Join join = null;
      ForeignKeyDefinition fkDefn = null;
      if (colName != null) {
         fkDefn = QueryConstructor.getSuitableFK(table1, table2, colName);
      } else {
         fkDefn = QueryConstructor.getSuitableFK(table1, table2);
      }

      if (fkDefn != null) {
         join = QueryConstructor.getJoin(fkDefn);
      }

      return join;
   }

   private Join getJoinFromJoins(String table1, String table2) throws DataAccessException {
      int size = this.joins.size();

      for (int i = 0; i < size; i++) {
         Join join = (Join)this.joins.get(i);
         String baseTab = join.getBaseTableAlias();
         String refTab = join.getReferencedTableAlias();
         if (table1.equals(baseTab) && table2.equals(refTab) || table1.equals(refTab) && table2.equals(baseTab)) {
            return join;
         }
      }

      OUT.log(Level.FINER, "No join is found connecting the tables {0} and {1} in the SelectQuery {2}", new Object[]{table1, table2, this.query});
      return null;
   }

   private Map getTableBasedIndices(List tables, List selectColumns) throws DataAccessException {
      Map tableVsIndices = new HashMap();
      int size = tables.size();

      for (int i = 0; i < size; i++) {
         Table table = (Table)tables.get(i);
         String tableName = table.getTableName();
         String tableAlias = table.getTableAlias();
         int[] indices = this.getIndices(tableName, tableAlias, selectColumns, null);
         if (indices != null) {
            tableVsIndices.put(table, indices);
         }
      }

      return tableVsIndices;
   }

   private boolean hasSelectColumns(String tableAlias, List selectColumns) {
      for (int i = 0; i < selectColumns.size(); i++) {
         Column col = (Column)selectColumns.get(i);
         if (tableAlias.equals(col.getTableAlias())) {
            return true;
         }
      }

      return false;
   }

   private WritableDataObject.TableMappings[] getTableMappings(List tables, List selectColumns, Query sq) throws DataAccessException {
      int size = tables.size();
      WritableDataObject.TableMappings[] tMappingsArr = new WritableDataObject.TableMappings[size];
      int counter = 0;

      for (int i = 0; i < size; i++) {
         Table table = (Table)tables.get(i);
         String tableName = table.getTableName();
         String tableAlias = table.getTableAlias();
         if (table instanceof CommonTableExpression && this.hasSelectColumns(tableAlias, selectColumns)) {
            throw new DataAccessException("DataObject is not allowed for SelectQuery containing CommonTableExpression. Kindly use DataSet.");
         }

         if (table instanceof DerivedTable) {
            if (!PersistenceInitializer.onSAS()) {
               if (this.hasSelectColumns(tableAlias, selectColumns)) {
                  throw new DataAccessException("DataObject is not allowed for SelectQuery containing DerivedTable. Kindly use DataSet.");
               }
               continue;
            }

            if (AppResources.IGNORE_DERIVEDTABLE_IN_SELECTCOLS_OF_DOB) {
               if (this.hasSelectColumns(tableAlias, selectColumns)) {
                  OUT.log(Level.WARNING, "DataObject is not allowed for SelectQuery containing DerivedTable. Kindly use DataSet.");
               }
               continue;
            }

            if (sq != null) {
               tableName = getTableNameFromDerivedTable(tableName, sq);
            }
         }

         int[] indices = this.getIndices(tableName, tableAlias, selectColumns, sq);

         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (indices != null) {
               WritableDataObject.TableMappings tMap = new WritableDataObject.TableMappings(tableName, tableAlias);
               tMap.setColumnIndices(indices);
               tMap.setKeyIndices(td.getKeyIndices());
               tMappingsArr[counter++] = tMap;
            }
         } catch (MetaDataException var14) {
            throw new DataAccessException("Exception occured while getting the table definition for " + tableName);
         }
      }

      if (counter < size) {
         WritableDataObject.TableMappings[] retMapArr = new WritableDataObject.TableMappings[counter];
         System.arraycopy(tMappingsArr, 0, retMapArr, 0, counter);
         return retMapArr;
      } else {
         return tMappingsArr;
      }
   }

   private static String getTableNameFromDerivedTable(String tableName, Query sq) {
      if (((SelectQuery)sq).getDerivedTables().size() > 0) {
         for (DerivedTable dt : ((SelectQuery)sq).getDerivedTables()) {
            if (dt.getTableAlias().equalsIgnoreCase(tableName)) {
               if (dt.getSubQuery() instanceof SelectQuery) {
                  return ((SelectQuery)dt.getSubQuery()).getTableList().get(0).getTableName();
               }

               if (dt.getSubQuery() instanceof UnionQuery) {
                  UnionQuery current = (UnionQuery)dt.getSubQuery();
                  Query leftQuery = current.getLeftQuery();
                  Query rightQuery = current.getRightQuery();
                  if (leftQuery != null) {
                     getTableNameFromDerivedTable(tableName, leftQuery);
                  }

                  if (rightQuery != null) {
                     getTableNameFromDerivedTable(tableName, rightQuery);
                  }
               }
            }

            if (dt.getSubQuery() != null && dt.getSubQuery() instanceof SelectQuery) {
               getTableNameFromDerivedTable(tableName, dt.getSubQuery());
            } else if (dt.getSubQuery() != null && dt.getSubQuery() instanceof UnionQuery) {
               UnionQuery currentx = (UnionQuery)dt.getSubQuery();
               Query leftQueryx = currentx.getLeftQuery();
               Query rightQueryx = currentx.getRightQuery();
               if (leftQueryx != null) {
                  getTableNameFromDerivedTable(tableName, leftQueryx);
               }

               if (rightQueryx != null) {
                  getTableNameFromDerivedTable(tableName, rightQueryx);
               }
            }
         }
      }

      return tableName;
   }

   private int[] getIndices(String tableName, String tableAlias, List selectColumns, Query sq) throws DataAccessException {
      OUT.entering(CLASS_NAME, "getIndices", new Object[]{tableName, tableAlias, selectColumns});

      try {
         if (!AppResources.IGNORE_DERIVEDTABLE_IN_SELECTCOLS_OF_DOB && sq != null) {
            tableName = getTableNameFromDerivedTable(tableName, sq);
         }

         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         List<String> columnNames = td.getColumnNames();
         int[] indices = new int[columnNames.size()];
         boolean hasSelectColumn = false;
         int[] keyIndices = td.getKeyIndices();
         int nullPKcount = 0;

         for (int i = 0; i < indices.length; i++) {
            int pos = this.findPosition(selectColumns, tableAlias, columnNames.get(i));
            if (pos != -1) {
               hasSelectColumn = true;
            } else {
               int searchIndex = Arrays.binarySearch(keyIndices, i + 1);
               if (searchIndex >= 0) {
                  return null;
               }
            }

            indices[i] = pos + 1;
         }

         OUT.log(Level.FINEST, this.getString(indices));
         return hasSelectColumn ? indices : null;
      } catch (MetaDataException var14) {
         throw new DataAccessException("Exception occured while getting the table definition for [" + tableName + "]");
      }
   }

   private String getString(int[] indices) {
      StringBuffer buff = new StringBuffer("Positions:");

      for (int i = 0; i < indices.length; i++) {
         buff.append(indices[i] + ", ");
      }

      return buff.toString();
   }

   private int findPosition(List selectColumns, String tableAlias, String columnName) {
      for (int i = 0; i < selectColumns.size(); i++) {
         Column col = (Column)selectColumns.get(i);
         if (tableAlias.equals(col.getTableAlias()) && columnName.equals(col.getColumnName())) {
            return i;
         }
      }

      return -1;
   }

   @Override
   public Row findRow(Row row) throws DataAccessException {
      if (this.transientRowIndex == null) {
         this.indexAllRows();
      }

      Object rowId = row.getPKValues();
      return (Row)this.transientRowIndex.get(rowId);
   }

   void indexAllRows() {
      OUT.log(Level.FINEST, "Indexing All Rows!!!");
      List rowList = this.getAllRows();
      int size = rowList.size();
      OUT.log(Level.FINEST, "RowList{0}", rowList);
      this.transientRowIndex = new LinkedHashMap();

      for (int i = 0; i < size; i++) {
         Row thisRow = (Row)rowList.get(i);
         this.transientRowIndex.put(thisRow.getPKValues(), thisRow);
      }
   }

   boolean indexRow(Row thisRow) {
      return this.indexRow(thisRow, true);
   }

   private boolean indexRow(Row thisRow, boolean addToIndex) {
      if (this.transientRowIndex == null) {
         this.indexAllRows();
      }

      Object pkValues = thisRow.getPKValues();
      boolean found = this.transientRowIndex.containsKey(pkValues);
      if (addToIndex && !found) {
         this.transientRowIndex.put(thisRow.getPKValues(), thisRow);
         thisRow.clearOldPKValues();
      }

      return !found;
   }

   private void delIndex(Row delRow) {
      if (this.transientRowIndex != null) {
         this.transientRowIndex.remove(delRow.getPKValues());
      }
   }

   public void reIndex(Row modifRow) {
      Row newRow = null;
      if (modifRow.hasPKChanged()) {
         if (this.transientRowIndex != null) {
            Object oldPK = modifRow.getOldPKValues();
            newRow = (Row)this.transientRowIndex.remove(oldPK);
            if (newRow == null) {
               newRow = (Row)this.transientRowIndex.remove(modifRow.getPKValues());
            }
         } else {
            newRow = modifRow;
         }

         this.indexRow(newRow);
      }
   }

   void clearIndices() {
      this.transientRowIndex = null;
      this.deleteRowIndex = null;
   }

   boolean add(Row row) throws DataAccessException {
      return this.add(row, false);
   }

   private boolean add(Row row, boolean cloneIt) throws DataAccessException {
      this.checkImmutable();
      return this.addBlindly(row, cloneIt);
   }

   boolean addBlindly(Row newRow) {
      return this.addBlindly(newRow, false);
   }

   boolean addBlindly(Row newRow, boolean cloneIt) {
      boolean isIndexed = false;
      if (this.indexRow(newRow, false)) {
         String tableName = newRow.getTableName();
         List rowList = this.getRowsFor(tableName);
         if (rowList == null) {
            rowList = new ArrayList();
            this.tableToRowList.put(tableName, rowList);
         }

         if (cloneIt) {
            newRow = (Row)newRow.clone();
         }

         rowList.add(newRow);
         this.indexRow(newRow);
         isIndexed = true;
      }

      this.fillTableAliasToTableName(newRow);
      return isIndexed;
   }

   boolean addBlindlyWithoutIndex(Row newRow, boolean cloneIt) {
      String tableName = newRow.getTableName();
      List rowList = this.getRowsFor(tableName);
      if (rowList == null) {
         rowList = new ArrayList();
         this.tableToRowList.put(tableName, rowList);
      }

      if (cloneIt) {
         newRow = (Row)newRow.clone();
      }

      boolean added = rowList.add(newRow);
      this.fillTableAliasToTableName(newRow);
      return added;
   }

   private boolean isPKNull(Row row) {
      boolean isNull = false;
      int[] pkColumns = row.getKeyIndices();

      for (int i = 0; i < pkColumns.length; i++) {
         Object value = row.get(pkColumns[i]);
         if (value == null) {
            isNull = true;
            break;
         }
      }

      return isNull;
   }

   private boolean update(Row row, Row modifRow) throws DataAccessException {
      if (row != modifRow) {
         int size = row.getColumns().size();

         for (int i = 1; i <= size; i++) {
            Object modifValue = modifRow.get(i);
            if (!this.checkEquals(row.get(i), modifValue)) {
               row.set(i, modifValue);
            }
         }
      }

      this.reIndex(row);
      return true;
   }

   private boolean updateMerge(Row row, Row modifRow) {
      for (Integer index : modifRow.getChangedColumnIndices()) {
         row.set(index, modifRow.get(index));
      }

      this.reIndex(row);
      return true;
   }

   boolean delete(Row row) {
      boolean delRow = false;
      Object obj = null;
      if (row == null) {
         return false;
      } else {
         String tableName = row.getTableName();
         List rowList = this.tableToRowList.get(tableName);
         if (rowList == null) {
            return false;
         } else {
            for (int i = 0; i < rowList.size(); i++) {
               obj = rowList.get(i);
               if (obj == row) {
                  rowList.remove(i);
                  i--;
                  delRow = true;
                  break;
               }
            }

            if (rowList.isEmpty()) {
               this.tableToRowList.remove(tableName);
            }

            this.delIndex(row);
            return delRow;
         }
      }
   }

   int deleteRows(String tableAlias) throws DataAccessException {
      this.checkImmutable();
      int counter = 0;
      List rowList = this.getRowsFor(tableAlias);
      if (rowList == null) {
         return 0;
      } else {
         new ArrayList(rowList);

         for (Iterator iterator = this.getRows(tableAlias); iterator.hasNext(); counter++) {
            iterator.remove();
            iterator.next();
         }

         return counter;
      }
   }

   private boolean checkEquals(Object value1, Object value2) {
      return value1 == null ? value2 == null : value1.equals(value2);
   }

   private void deepClone(WritableDataObject clone) throws CloneNotSupportedException {
      List rowList = this.getAllRows();
      IdentityHashMap oldVsNewRow = new IdentityHashMap(rowList.size());
      IdentityHashMap oldVsNewUVH = new IdentityHashMap();

      for (int i = 0; i < rowList.size(); i++) {
         Row row = (Row)rowList.get(i);
         Row newRow = (Row)row.clone();
         int count = newRow.getColumns().size();

         for (int kk = 1; kk < count + 1; kk++) {
            Object value = newRow.get(kk);
            if (value instanceof UniqueValueHolder) {
               UniqueValueHolder olduvh = (UniqueValueHolder)value;
               UniqueValueHolder newuvh = (UniqueValueHolder)oldVsNewUVH.get(value);
               if (newuvh == null) {
                  newuvh = (UniqueValueHolder)olduvh.clone();
                  oldVsNewUVH.put(value, newuvh);
               }

               newRow.setBlindly(kk, newuvh);
            }
         }

         clone.addBlindly(newRow);
         oldVsNewRow.put(row, newRow);
      }

      for (ActionInfo actInfo : this.getOperations()) {
         Row oldRow = actInfo.getValue();
         Row newRow = (Row)oldVsNewRow.get(oldRow);
         if (actInfo.getOperation() == 3 || actInfo.getOperation() == 4) {
            newRow = (Row)oldRow.clone();
         }

         clone.addToOperations(actInfo.getOperation(), newRow, actInfo.getCondition());
      }
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == null) {
         return false;
      } else if (this == obj) {
         return true;
      } else {
         WritableDataObject dob = null;

         try {
            dob = (WritableDataObject)obj;
         } catch (ClassCastException var4) {
            OUT.log(Level.FINEST, "Exception while type casting ", obj);
            return false;
         }

         return this.checkRowEquals(this.tableToRowList, dob.tableToRowList);
      }
   }

   @Override
   public int hashCode() {
      try {
         ArrayList tableNames = (ArrayList)this.getTableNames();
         return tableNames == null ? 0 : tableNames.hashCode();
      } catch (Exception var2) {
         OUT.log(Level.FINER, "Exception while getting tablenames ", (Throwable)var2);
         return -1;
      }
   }

   private boolean checkRowEquals(Map map1, Map map2) {
      boolean equals = true;
      if (map1 == null) {
         equals = map2 == null;
      } else if (map2 == null) {
         equals = false;
      } else {
         equals = map1.equals(map2);
      }

      return equals;
   }

   @Override
   public void validate() throws DataAccessException {
      for (Object obj : this.getOperations()) {
         ActionInfo actInfo = (ActionInfo)obj;
         actInfo.getValue().validate();
      }

      this.validated = true;
   }

   @Override
   public Object clone() {
      WritableDataObject clone = null;

      try {
         clone = (WritableDataObject)super.clone();
         clone.clearIndices();
         clone.tableToRowList = new HashMap<>(this.tableToRowList.size());
         clone.operTypeVsOperTables = new HashMap<>(this.operTypeVsOperTables.size());
         this.deepClone(clone);
         clone.clearIndices();
         clone.query = this.query;
         clone.immutable = false;
      } catch (CloneNotSupportedException var3) {
         OUT.log(Level.FINEST, "Exception occured while cloning the WritableDataObject {0}", new Object[]{this});
         OUT.log(Level.FINEST, "", (Throwable)var3);
      }

      return clone;
   }

   @Override
   public DataObject dataClone() throws IllegalArgumentException, DataAccessException, MetaDataException {
      return this.dataClone(null);
   }

   @Override
   public DataObject dataClone(DODataCloneHandler doDatacloneHandler) throws IllegalArgumentException, DataAccessException, MetaDataException {
      DataObject newDataObject = new WritableDataObject();
      List tableNames = this.getTableNames();
      if (tableNames.size() == 0) {
         return newDataObject;
      } else {
         for (String name : tableNames) {
            if (!name.equals(this.getRow(name, (Criteria)null).getOriginalTableName())) {
               throw new IllegalArgumentException("DataObject containing aliased row is not supported for data clone as it is meant for new inserts.");
            }
         }

         OUT.log(Level.FINE, "DataObject to be cloned :: {0}", this);
         List sortedTableNames = PersistenceUtil.sortTables(tableNames);
         OUT.log(Level.FINE, "sortTables :: {0}", sortedTableNames);
         Map<String, Map> map = new HashMap<>();
         List<String> processedTableNames = new ArrayList<>();

         for (String tableName : sortedTableNames) {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            List fks = null;
            Map<String, String> lcColNameVsRefTabCol = new HashMap<>();
            fks = td.getForeignKeyList();
            if (fks != null) {
               for (ForeignKeyDefinition fkDef : fks) {
                  List fkColDefs = fkDef.getForeignKeyColumns();

                  for (int i = 0; i < fkColDefs.size(); i++) {
                     ColumnDefinition lcColDef = ((ForeignKeyColumnDefinition)fkColDefs.get(i)).getLocalColumnDefinition();
                     if (lcColDef.getRootColumn().getUniqueValueGeneration() != null) {
                        String lcColName = lcColDef.getColumnName();
                        String parentTableName = lcColDef.getRootColumn().getTableName();
                        if (MetaDataUtil.getTableDefinitionByName(parentTableName).isTemplate()) {
                           parentTableName = parentTableName + "_" + tableName.substring(td.getTableName().length() + 1);
                        }

                        String value = parentTableName + "_" + lcColDef.getRootColumn().getColumnName();
                        lcColNameVsRefTabCol.put(lcColName, value);
                     }
                  }
               }
            }

            OUT.log(Level.FINE, "lcColNameVsRefTabCol :: {0}", lcColNameVsRefTabCol);
            Iterator rows = this.getRows(tableName, (Criteria)null);

            while (rows.hasNext()) {
               Row sourceRow = (Row)rows.next();
               OUT.log(Level.FINE, "sourceRow :: {0}", sourceRow);
               Row newRow = new Row(sourceRow.getOriginalTableName(), tableName);
               List columnNames = MetaDataUtil.getTableDefinitionByName(sourceRow.getOriginalTableName()).getColumnNames();
               OUT.log(Level.FINE, "columnNames :: {0}", columnNames);
               List values = newRow.getValues();
               OUT.log(Level.FINE, "values :: {0}", values);

               for (int ix = 0; ix < columnNames.size(); ix++) {
                  Object obj = values.get(ix);
                  if (obj instanceof UniqueValueHolder) {
                     String key = tableName + "_" + columnNames.get(ix);
                     Map m = map.get(key);
                     if (m == null) {
                        m = new HashMap();
                        map.put(key, m);
                     }

                     m.put(sourceRow.get(ix + 1), obj);
                  } else {
                     String key = lcColNameVsRefTabCol.get(columnNames.get(ix));
                     if (key != null) {
                        Map m = map.get(key);
                        if (m != null) {
                           Object value = m.get(sourceRow.get(ix + 1));
                           if (value != null) {
                              newRow.set(ix + 1, value);
                              continue;
                           }

                           if (doDatacloneHandler == null) {
                              throw new IllegalArgumentException(
                                 "The given row " + sourceRow + " doesn't have respective parent row in the given DataObject: " + this
                              );
                           }
                        }
                     }

                     newRow.set(ix + 1, sourceRow.get(ix + 1));
                  }
               }

               if (doDatacloneHandler != null) {
                  boolean toBeAdded = doDatacloneHandler.getClonedRow(sourceRow, newRow);
                  if (!toBeAdded) {
                     continue;
                  }
               }

               newDataObject.addRow(newRow);
               OUT.log(Level.FINE, "newRow :: {0}", newRow);
            }

            processedTableNames.add(tableName);
         }

         OUT.log(Level.FINE, "map :: {0}", map);
         OUT.log(Level.FINE, "newDataObject :: {0}", newDataObject);
         return newDataObject;
      }
   }

   @Override
   public boolean isEmpty() {
      return this.tableToRowList.isEmpty();
   }

   @Override
   public boolean isValidated() {
      return this.validated;
   }

   public void cleanupOnDeleteCascadeOperations() {
      this.checkImmutable();
      List operations = this.getOperations();
      int size = operations.size();

      for (int i = 0; i < size; i++) {
         ActionInfo info = (ActionInfo)operations.get(i);
         if (info.getCause() == 4) {
            operations.remove(info);
            i--;
            size--;
         }
      }
   }

   public void reverse() throws DataAccessException {
      List operationList = this.getOperations();
      int size = operationList.size();

      for (int i = size - 1; i >= 0; i--) {
         ActionInfo info = (ActionInfo)operationList.get(i);
         int operation = info.getOperation();
         Row thisRow = info.getValue();
         switch (operation) {
            case 1:
               this.deleteRow(thisRow, true);
               break;
            case 2:
               this.reverseUpdateRow(thisRow);
               break;
            case 3:
               this.addRow(thisRow);
               thisRow.deletedAt = "-1";
               break;
            default:
               Exception dTrace = new Exception("Stack Trace");
               OUT.log(Level.WARNING, "Unknown operation: {0} ", new Object[]{new Integer(operation)});
               OUT.log(Level.WARNING, "", (Throwable)dTrace);
         }
      }

      this.clearOperations();
   }

   private void reverseUpdateRow(Row row) throws DataAccessException {
      for (String colName : row.getColumns()) {
         row.set(colName, row.getOriginalValue(colName));
      }

      this.updateRow(row);
   }

   private List getAllRows() {
      Iterator itr = this.tableToRowList.keySet().iterator();
      List returnList = new ArrayList(this.tableToRowList.size());

      while (itr.hasNext()) {
         Object key = itr.next();
         List values = this.getRowsFor((String)key);
         returnList.addAll(values);
      }

      return returnList;
   }

   @Override
   public void append(DataObject dob) throws DataAccessException {
      this.checkImmutable();
      this.modCount++;
      WritableDataObject writableDO = null;

      try {
         writableDO = (WritableDataObject)dob;
      } catch (ClassCastException var7) {
         throw new DataAccessException("Append can be called only passing WritableDataObject, appending other implementations of DataObject are not supported");
      }

      List rowList = writableDO.getAllRows();
      int rows = rowList.size();

      for (int i = 0; i < rows; i++) {
         Row doRow = (Row)rowList.get(i);
         doRow = (Row)doRow.clone();
         this.addBlindly(doRow);
         this.addToOperations(1, doRow, null);
      }
   }

   private void copy(Map destination, Map source) throws DataAccessException {
      if (destination != null && source != null) {
         for (Object key : source.keySet()) {
            Object value = source.get(key);
            if (key != null || value != null) {
               Row row = (Row)key;
               ActionInfo ai = (ActionInfo)value;
               if (destination.get(row) != null) {
                  throw new DataAccessException("Already a Row " + row + " exists in the destination DataObject");
               }

               destination.put(row, ai);
            }
         }
      }
   }

   public void makeImmutable() {
      if (!this.immutable) {
         this.indexAllRows();
         this.markAllRowsImmutable();
         this.immutable = true;
      }
   }

   private void markAllRowsImmutable() {
      for (List rows : this.tableToRowList.values()) {
         for (int i = 0; i < rows.size(); i++) {
            Row row = (Row)rows.get(i);
            row.makeImmutable();
         }
      }
   }

   private void checkImmutable() {
      if (this.immutable) {
         throw new UnsupportedOperationException("Trying to change the WritableDataObject used in the Notification. It is not allowed.");
      }
   }

   private SelectQuery getSelectQuery() {
      return this.query;
   }

   @Override
   public DataObject diff(DataObject dob) throws DataAccessException {
      return this.diff(dob, false);
   }

   @Override
   public DataObject diff(DataObject dob, boolean processOnlySelectedCols) throws DataAccessException {
      OUT.log(Level.FINEST, "This DO = {0} \n Incoming DO = {1}", new Object[]{this, dob});
      List incomingTableList = dob.getTableNames();
      WritableDataObject retDo = new WritableDataObject();
      Row newThisRow = null;
      Row matchingRHSRow = null;
      Row newIncomingRow = null;
      Row matchingLHSRow = null;
      Row clonedIncomingRow = null;

      for (String tableName : this.getTableNames()) {
         OUT.log(Level.FINEST, "Iterating the tableNames {0} ", tableName);
         if (!incomingTableList.contains(tableName)) {
            OUT.log(Level.FINEST, "Table {0} is not present in the incoming DO. Removing.. [", tableName + "]");
            Iterator thisRows = this.getRows(tableName);

            while (thisRows.hasNext()) {
               newThisRow = (Row)thisRows.next();
               retDo.addToOperations(3, (Row)newThisRow.clone(), null);
            }
         }
      }

      for (String tableNamex : incomingTableList) {
         OUT.log(Level.FINEST, "New Table data that is added {0}", tableNamex);
         Iterator thisRows = this.getRows(tableNamex);

         while (thisRows.hasNext()) {
            newThisRow = (Row)thisRows.next();
            OUT.log(Level.FINEST, "New Row from this {0}", newThisRow);
            matchingRHSRow = dob.findRow(newThisRow);
            OUT.log(Level.FINEST, "Matching row from RHS DO {0}", matchingRHSRow);
            if (null == matchingRHSRow) {
               retDo.addToOperations(3, (Row)newThisRow.clone(), null);
            } else if (!newThisRow.equals(matchingRHSRow)) {
               retDo.addBlindly((Row)newThisRow.clone(), true);
               OUT.log(Level.FINEST, "Row {0} not the same as in the incoming DO Row {1}. Updating ", new Object[]{newThisRow, matchingRHSRow});
               Row incomingRow = (Row)matchingRHSRow.clone();
               if (processOnlySelectedCols) {
                  retDo.updateRow(incomingRow, ((WritableDataObject)dob).getSelectQuery().getSelectColumns(), this.getSelectQuery().getSelectColumns());
               } else {
                  retDo.updateRow(incomingRow, false);
               }

               Row retRow = retDo.findRow(incomingRow);
               if (retRow.getChangedColumnIndices() == null) {
                  retDo.delete(retRow);
               }
            }
         }

         Iterator rows = dob.getRows(tableNamex);

         while (rows.hasNext()) {
            newIncomingRow = (Row)rows.next();
            matchingLHSRow = this.findRow(newIncomingRow);
            if (null == matchingLHSRow) {
               OUT.log(Level.FINEST, "Adding incoming DO Row {0}", newIncomingRow);
               clonedIncomingRow = (Row)newIncomingRow.clone();
               retDo.addBlindly(clonedIncomingRow, false);
               retDo.addToOperations(1, clonedIncomingRow, null);
            }
         }
      }

      return retDo;
   }

   public List getModifiedTables() {
      Set modiTables = null;

      for (int i = 1; i < this.operName.length; i++) {
         WritableDataObject.OperationTables operTable = this.operTypeVsOperTables.get(this.operName[i]);
         if (operTable != null) {
            List tablesInvolved = operTable.getTablesInvolved();
            if (modiTables == null) {
               modiTables = new HashSet();
            }

            modiTables.addAll(tablesInvolved);
         }
      }

      return null != modiTables ? new ArrayList(modiTables) : null;
   }

   public List getModifiedTablesFor(String operationName) {
      if (operationName != null && this.operTypeVsOperTables.containsKey(operationName)) {
         WritableDataObject.OperationTables operTable = this.operTypeVsOperTables.get(operationName);
         return operTable.getTablesInvolved();
      } else {
         OUT.log(Level.FINEST, "No tables found for specified operation {0}", operationName);
         return null;
      }
   }

   public HashMap getActionsFor(String operationName) {
      if (operationName != null && this.operTypeVsOperTables.containsKey(operationName)) {
         WritableDataObject.OperationTables operTable = this.operTypeVsOperTables.get(operationName);
         return operTable.getActions();
      } else {
         OUT.log(Level.FINEST, "No actions for specified operation {0} ", operationName);
         return null;
      }
   }

   public List removeActionsFor(String operationName) {
      if (operationName != null && this.operTypeVsOperTables.containsKey(operationName)) {
         WritableDataObject.OperationTables remOperTable = this.operTypeVsOperTables.remove(operationName);
         HashMap tableVsActions = remOperTable.getActions();
         List tablesInvolved = remOperTable.getTablesInvolved();
         List allTablesActions = new ArrayList();

         try {
            List sortedTables = PersistenceUtil.sortTables(this, tablesInvolved);
            int size = sortedTables.size();

            for (int i = 0; i < size; i++) {
               allTablesActions.addAll((List)tableVsActions.get(sortedTables.get(i)));
            }

            if (operationName.equals("delete")) {
               this.deleteRowIndex = null;
            }
         } catch (Exception var9) {
            OUT.log(Level.FINEST, "Exception while removing actions ", (Throwable)var9);
         }

         for (int i = 0; i < allTablesActions.size(); i++) {
            ((ActionInfo)allTablesActions.get(i)).getValue().operationIndex = -1;
         }

         return allTablesActions;
      } else {
         OUT.log(Level.FINEST, "No actions for specified operation {0} ", operationName);
         return null;
      }
   }

   public String getOrigTableName(String tableAlias) {
      return this.tableAliasToTableName.containsKey(tableAlias) ? this.tableAliasToTableName.get(tableAlias) : tableAlias;
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      long startTime = System.currentTimeMillis();
      out.writeInt(-99);
      int size = this.joins.size();
      out.writeInt(size);

      for (int i = 0; i < size; i++) {
         ((Join)this.joins.get(i)).writeExternal(out);
      }

      out.writeInt(this.operTypeVsOperTables.size());
      WritableDataObject.OperationTables operTables = null;
      if (this.operTypeVsOperTables.size() > 0) {
         for (Object operKey : this.operTypeVsOperTables.keySet()) {
            out.writeUTF((String)operKey);
            operTables = this.operTypeVsOperTables.get(operKey);
            operTables.writeExternal(out);
         }
      }

      Set keySet = this.tableToRowList.keySet();
      size = keySet.size();
      out.writeInt(size);
      Iterator keyIter = keySet.iterator();
      List rowList = null;
      String key = null;
      Row tempRow = null;

      while (keyIter.hasNext()) {
         key = (String)keyIter.next();
         rowList = this.tableToRowList.get(key);
         out.writeUTF(key);
         size = rowList.size();
         out.writeInt(size);

         for (int i = 0; i < size; i++) {
            tempRow = (Row)rowList.get(i);
            tempRow.writeExternal(out);
         }
      }

      OUT.log(Level.INFO, " *** Time Taken to Serialize " + (System.currentTimeMillis() - startTime));
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      long startTime = System.currentTimeMillis();
      int size = in.readInt();
      boolean old = Boolean.TRUE;
      if (size == -99) {
         size = in.readInt();
         old = Boolean.FALSE;
      }

      this.joins = new ArrayList(size);
      Join tempJoin = null;

      for (int i = 0; i < size; i++) {
         tempJoin = new Join();
         tempJoin.readExternal(in);
         this.joins.add(tempJoin);
      }

      if (!old) {
         int mapSize = in.readInt();
         if (mapSize > 0) {
            this.operTypeVsOperTables = new HashMap<>();
            String operKey = "";
            WritableDataObject.OperationTables operTables = null;

            for (int noOfOperations = 0; noOfOperations < mapSize; noOfOperations++) {
               operKey = in.readUTF();
               operTables = new WritableDataObject.OperationTables(this.getOperation(operKey));
               operTables.readExternal(in);
               this.operTypeVsOperTables.put(operKey, operTables);
            }
         }
      }

      this.tableToRowList = new HashMap<>();
      size = in.readInt();
      String key = null;
      int rowSize = 0;
      List rowList = null;
      Row tempRow = null;

      for (int i = 0; i < size; i++) {
         key = in.readUTF();
         rowSize = in.readInt();
         List var24 = new ArrayList();

         for (int j = 0; j < rowSize; j++) {
            tempRow = new Row();
            tempRow.readExternal(in);
            var24.add(tempRow);
         }

         this.tableToRowList.put(key, var24);
      }

      if (!old) {
         try {
            this.updateActionInfo();
         } catch (Exception var13) {
            OUT.info("An exception occured while updating ActionInfo!!!");
            var13.printStackTrace();
         }
      }

      this.indexAllRows();
      OUT.log(Level.INFO, " *** Time Taken to DESerialize  " + (System.currentTimeMillis() - startTime));
   }

   private int getOperation(String oper) {
      if (oper.equalsIgnoreCase("INSERT")) {
         return 1;
      } else if (oper.equalsIgnoreCase("UPDATE")) {
         return 2;
      } else if (oper.equalsIgnoreCase("DELETE")) {
         return 3;
      } else {
         return oper.equalsIgnoreCase("ON_DELETE_CASCADE") ? 4 : 0;
      }
   }

   private void updateActionInfo() throws DataAccessException {
      Row originalRow = null;
      int[] indices = null;
      WritableDataObject.OperationTables operTables = null;

      for (Object type : this.operTypeVsOperTables.keySet()) {
         operTables = this.operTypeVsOperTables.get(type);

         for (Object operTableName : operTables.getTablesInvolved()) {
            for (Object acInfo : (List)operTables.getActions().get(operTableName)) {
               if (((ActionInfo)acInfo).getOperation() != 3 && ((ActionInfo)acInfo).getOperation() != 4) {
                  originalRow = this.findRow(((ActionInfo)acInfo).getValue());
                  if (null != originalRow) {
                     ((ActionInfo)acInfo).setValue(originalRow);
                  }
               }
            }
         }
      }
   }

   public List getAllJoins() {
      return this.joins;
   }

   @Override
   public Stream<Row> getRowsAsStream(String tableAlias) throws DataAccessException {
      Iterator<Row> rowIterator = this.getRows(tableAlias);
      return this.stream(rowIterator);
   }

   @Override
   public Stream<Row> getRowsAsStream(String tableAlias, Row condition) throws DataAccessException {
      Iterator<Row> rowIterator = this.getRows(tableAlias, condition);
      return this.stream(rowIterator);
   }

   @Override
   public Stream<Row> getRowsAsStream(String tableAlias, Row condition, Join join) throws DataAccessException {
      Iterator<Row> rowIterator = this.getRows(tableAlias, condition, join);
      return this.stream(rowIterator);
   }

   @Override
   public Stream<Row> getRowsAsStream(String tableAlias, Criteria criteria) throws DataAccessException {
      Iterator<Row> rowIterator = this.getRows(tableAlias, criteria);
      return this.stream(rowIterator);
   }

   @Override
   public Stream<Row> getRowsAsStream(String tableAlias, Criteria criteria, Join join) throws DataAccessException {
      Iterator<Row> rowIterator = this.getRows(tableAlias, criteria, join);
      return this.stream(rowIterator);
   }

   private Stream<Row> stream(Iterator<Row> rowIterator) {
      return rowIterator == EMPTY_ITERATOR ? Stream.empty() : StreamSupport.stream(Spliterators.spliteratorUnknownSize(rowIterator, 0), false);
   }

   @Override
   public Row getLastRow(String tableAlias) throws DataAccessException {
      if (tableAlias == null) {
         throw new DataAccessException("TableAlias cannot be null");
      } else {
         List<Row> rowList = this.getRowsFor(tableAlias);
         if (CollectionUtils.isEmpty(rowList)) {
            throw new DataAccessException("No rows found for the table " + tableAlias + " in this DataObject");
         } else {
            return rowList.get(rowList.size() - 1);
         }
      }
   }

   static {
      if (AppResources.DISABLE_CLONE_CHILDDO.equals("true")) {
         getDataObjectCloneExtent = "none";
      } else {
         getDataObjectCloneExtent = AppResources.GET_DATAOBJECT_CLONE_EXTENT;
      }

      OUT.log(Level.FINE, "clone extent of getDataObject is: " + getDataObjectCloneExtent);
      EMPTY_ITERATOR = new Iterator() {
         @Override
         public boolean hasNext() {
            return false;
         }

         @Override
         public Object next() {
            throw new NoSuchElementException("No element to iterate");
         }

         @Override
         public void remove() {
            throw new IllegalStateException("No element to remove");
         }
      };
   }

   class ActionInfoIterator implements Iterator<Row> {
      Iterator<ActionInfo> iterator = null;

      public ActionInfoIterator(List<ActionInfo> aInfos) {
         this.iterator = aInfos.iterator();
      }

      @Override
      public boolean hasNext() {
         return this.iterator.hasNext();
      }

      public Row next() {
         return this.iterator.next().getValue();
      }

      @Override
      public void remove() {
         throw new UnsupportedOperationException("This iterator is read-only, hence remove operation cannot be performed.");
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object next() {
         return this.next();
      }
   }

   class OperationTables implements Externalizable, Serializable {
      int operType = -1;
      HashMap<String, List<ActionInfo>> tableVsActionInfo = new HashMap<>();

      public OperationTables(int operType) {
         this.operType = operType;
      }

      public void addActionInfo(Row value, Criteria condition) {
         ActionInfo info = null;
         if (this.operType == 3 && WritableDataObject.this.actualRowDeleted != null && !WritableDataObject.this.actualRowDeleted.equals(value)) {
            info = new ActionInfo(this.operType, value, condition, 4);
         } else {
            info = new ActionInfo(this.operType, value, condition);
         }

         this.addActionInfoToList(value, info);
      }

      public HashMap getActions() {
         return this.tableVsActionInfo;
      }

      public List getTablesInvolved() {
         ArrayList tablesList = new ArrayList();
         Iterator it = this.tableVsActionInfo.keySet().iterator();

         while (it.hasNext()) {
            tablesList.add(it.next());
         }

         return tablesList;
      }

      private void moveToUpdateOperations(Row value) {
         String tableName = value.getTableName();
         WritableDataObject.OperationTables deleteOperTable = WritableDataObject.this.operTypeVsOperTables.get(WritableDataObject.this.operName[3]);
         HashMap tableVsDelActions = deleteOperTable.getActions();
         ArrayList deleteList = (ArrayList)tableVsDelActions.get(tableName);
         int deleteListSize = deleteList.size();
         int origListIndex = value.listIndex;
         if (origListIndex == -1) {
            Row delRow = (Row)WritableDataObject.this.deleteRowIndex.get(value.getPKValues());
            origListIndex = delRow.listIndex;
         }

         int length = origListIndex >= deleteListSize ? deleteListSize - 1 : origListIndex;

         for (int k = length; k >= 0; k--) {
            ActionInfo deletedInfo = (ActionInfo)deleteList.get(k);
            Row deletedRow = deletedInfo.getValue();
            if (deletedRow.getPKValues().equals(value.getPKValues())) {
               if (AppResources.UPDATE_DEFAULTVALUES_IN_CONSTRUCTED_ROW_ON_SET && value != deletedRow) {
                  for (Integer index : value.getChangedColumnIndices()) {
                     deletedRow.set(index, value.get(index));
                  }

                  WritableDataObject.this.delete(value);
                  WritableDataObject.this.addBlindly(deletedRow);
               }

               deleteList.remove(k);
               if (deleteList.size() == 0) {
                  tableVsDelActions.remove(tableName);
               }
               break;
            }
         }

         value.operationIndex = -1;
         value.listIndex = -1;
         WritableDataObject.this.addToOperations(2, value, null);
      }

      private void addActionInfoToList(Row value, ActionInfo info) {
         String tableName = value.getTableName();
         ArrayList actionInfoList = (ArrayList)this.tableVsActionInfo.get(tableName);
         if (actionInfoList == null) {
            actionInfoList = new ArrayList();
            this.tableVsActionInfo.put(tableName, actionInfoList);
         }

         switch (this.operType) {
            case 1:
               if (WritableDataObject.this.deleteRowIndex != null && WritableDataObject.this.deleteRowIndex.containsKey(value.getPKValues())) {
                  WritableDataObject.OUT.log(Level.FINEST, "Delete RowIndex is {0}", WritableDataObject.this.deleteRowIndex.keySet());
                  WritableDataObject.OUT.log(Level.FINEST, "Value passed is :{0}", value.getPKValues());
                  this.moveToUpdateOperations(value);
                  if (actionInfoList.isEmpty()) {
                     this.tableVsActionInfo.remove(tableName);
                  }

                  return;
               }

               value.operationIndex = 1;
               value.listIndex = actionInfoList.size();
               actionInfoList.add(info);
               break;
            case 2:
               if (value.operationIndex == -1) {
                  value.operationIndex = 2;
                  value.listIndex = actionInfoList.size();
                  actionInfoList.add(info);
               }
               break;
            case 3:
               if (value.operationIndex != 1 && value.operationIndex != 2) {
                  value.operationIndex = 3;
                  value.listIndex = actionInfoList.size();
                  if (WritableDataObject.this.deleteRowIndex == null) {
                     WritableDataObject.this.deleteRowIndex = new HashMap();
                  }

                  WritableDataObject.this.deleteRowIndex.put(value.getPKValues(), value);
                  actionInfoList.add(info);
               } else {
                  WritableDataObject.OperationTables operTable = WritableDataObject.this.operTypeVsOperTables
                     .get(WritableDataObject.this.operName[value.operationIndex]);
                  ArrayList existingActList = (ArrayList)operTable.getActions().get(value.getTableName());
                  ActionInfo deletedInfo = null;
                  WritableDataObject.OUT
                     .log(
                        Level.FINEST,
                        "Existing ActionInfo Lists {0} , Passed ActionInfo {1} , Passed ActionInfo index {2}",
                        new Object[]{existingActList, info, new Integer(value.listIndex)}
                     );
                  int length = value.listIndex >= existingActList.size() ? existingActList.size() - 1 : value.listIndex;

                  for (int l = length; l >= 0; l--) {
                     deletedInfo = (ActionInfo)existingActList.get(l);
                     if (deletedInfo.getValue().getPKValues().equals(info.getValue().getPKValues())) {
                        existingActList.remove(l);
                        if (existingActList.isEmpty()) {
                           operTable.getActions().remove(value.getTableName());
                        }

                        if (deletedInfo.getOperation() == 2) {
                           value.operationIndex = 3;
                           value.listIndex = actionInfoList.size();
                           if (WritableDataObject.this.deleteRowIndex == null) {
                              WritableDataObject.this.deleteRowIndex = new HashMap();
                           }

                           WritableDataObject.this.deleteRowIndex.put(value.getPKValues(), value);
                           actionInfoList.add(info);
                        } else {
                           value.operationIndex = -1;
                           value.listIndex = -1;
                        }
                        break;
                     }
                  }
               }
         }

         if (actionInfoList.isEmpty()) {
            this.tableVsActionInfo.remove(tableName);
         }
      }

      @Override
      public String toString() {
         StringBuffer sb = new StringBuffer();
         sb.append("<TableActions>");
         sb.append("<Operation type=");
         sb.append(WritableDataObject.this.operName[this.operType]);
         sb.append("/>");
         Iterator tablesItr = this.getTablesInvolved().iterator();

         while (tablesItr.hasNext()) {
            sb.append("<Tables>");
            sb.append(tablesItr.next());
            sb.append("</Tables>");
         }

         sb.append("<TableVsActionInfos>");
         sb.append(this.getActions());
         sb.append("</TableVsActionInfos>");
         sb.append("</TableActionos>");
         return sb.toString();
      }

      @Override
      public void writeExternal(ObjectOutput output) throws IOException {
         Row row = null;
         Criteria condition = null;
         output.writeInt(this.getTablesInvolved().size());

         for (Object operTableName : this.getTablesInvolved()) {
            output.writeUTF((String)operTableName);
            output.writeInt(((List)this.getActions().get(operTableName)).size());

            for (Object acInfo : (List)this.getActions().get(operTableName)) {
               output.writeInt(((ActionInfo)acInfo).getOperation());
               row = ((ActionInfo)acInfo).getValue();
               if (((ActionInfo)acInfo).getOperation() != 3 && ((ActionInfo)acInfo).getOperation() != 4) {
                  output.writeInt(row.getKeyIndices().length);

                  for (int pK = 0; pK < row.getKeyIndices().length; pK++) {
                     output.writeObject(row.get(row.getKeyIndices()[pK]));
                  }
               } else {
                  row.writeExternal(output);
               }

               output.writeInt(((ActionInfo)acInfo).getCause());
               condition = ((ActionInfo)acInfo).getCondition();
               if (null != condition) {
                  output.writeBoolean(true);
                  condition.writeExternal(output);
               } else {
                  output.writeBoolean(false);
               }
            }
         }
      }

      @Override
      public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
         this.tableVsActionInfo = new HashMap<>();
         String operTableName = "";
         int acInfoSize = -1;
         List actionInfos = null;
         int operation = -1;
         Row value = null;
         int cause = -1;
         ActionInfo acInfo = null;
         Criteria condition = null;
         boolean hasCondition = Boolean.FALSE;
         int pks = 0;
         Object temp = null;
         int operSize = in.readInt();

         for (int noOfTables = 0; noOfTables < operSize; noOfTables++) {
            operTableName = in.readUTF();
            acInfoSize = in.readInt();
            List var19 = new ArrayList(acInfoSize);

            for (int actions = 0; actions < acInfoSize; actions++) {
               operation = in.readInt();
               value = new Row(operTableName);
               if (operation != 3 && operation != 4) {
                  pks = in.readInt();

                  for (int pkIndex = 0; pkIndex < pks; pkIndex++) {
                     temp = in.readObject();
                     value.set(value.getKeyIndices()[pkIndex], temp);
                  }
               } else {
                  value.readExternal(in);
               }

               cause = in.readInt();
               condition = null;
               hasCondition = in.readBoolean();
               if (hasCondition) {
                  condition = new Criteria();
                  condition.readExternal(in);
               }

               acInfo = new ActionInfo(operation, value, condition, cause);
               var19.add(acInfo);
            }

            this.tableVsActionInfo.put(operTableName, var19);
         }
      }
   }

   class TableMappings {
      String tableName = null;
      String tableAlias = null;
      int[] primaryIndices = null;
      int[] columnIndices = null;
      int[] rowIndexes = new int[1];

      public TableMappings(String tableName, String tableAlias) {
         this.tableName = tableName;
         this.tableAlias = tableAlias;
      }

      public String getTableName() {
         return this.tableName;
      }

      public String getTableAlias() {
         return this.tableAlias;
      }

      public void setKeyIndices(int[] primaryIndices) {
         this.primaryIndices = primaryIndices;
      }

      public void setColumnIndices(int[] columnIndices) {
         this.columnIndices = columnIndices;
      }

      public int[] getKeyIndices() {
         return this.primaryIndices;
      }

      public int[] getColumnIndices() {
         return this.columnIndices;
      }

      public boolean putRowHashCode(int hashCode) {
         if (this.rowIndexes.length == 1) {
            this.rowIndexes[0] = hashCode;
            return true;
         } else {
            Arrays.sort(this.rowIndexes);
            if (Arrays.binarySearch(this.rowIndexes, hashCode) < 0) {
               int rowArrLen = this.rowIndexes.length;
               int[] tempArr = new int[rowArrLen + 1];
               System.arraycopy(this.rowIndexes, 0, tempArr, 0, rowArrLen);
               tempArr[rowArrLen] = hashCode;
               this.rowIndexes = tempArr;
               return true;
            } else {
               return false;
            }
         }
      }

      @Override
      public String toString() {
         StringBuffer buff = new StringBuffer();
         buff.append("TableAlias: ");
         buff.append(this.tableAlias);
         buff.append(",TableName: ");
         buff.append(this.tableName);
         buff.append(",colIndex: " + WritableDataObject.this.getString(this.columnIndices));
         buff.append(",KeyIndex: " + WritableDataObject.this.getString(this.primaryIndices));
         return buff.toString();
      }
   }
}
