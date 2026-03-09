package com.adventnet.ds.query.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class SelectQueryScanner {
   private SelectQuery selectQuery;
   private Table mainTable = null;

   public SelectQuery visitElement_select_query(Element selectElement) {
      List sortColumns = null;
      List selectColumns = null;
      Criteria mainCriteria = null;
      NodeList nodes = selectElement.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("select-clause")) {
                  selectColumns = this.visitElement_select_clause(nodeElement);
               }

               if (nodeElement.getTagName().equals("from-clause")) {
                  this.visitElement_from_clause(nodeElement);
               }

               if (nodeElement.getTagName().equals("where-clause")) {
                  mainCriteria = this.visitElement_where_clause(nodeElement);
               }

               if (nodeElement.getTagName().equals("order-by-clause")) {
                  sortColumns = this.visitElement_order_by_clause(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      if (this.selectQuery != null) {
         this.selectQuery.addSelectColumns(selectColumns);
         if (sortColumns != null) {
            this.selectQuery.addSortColumns(sortColumns);
         }

         this.selectQuery.setCriteria(mainCriteria);
      }

      return this.selectQuery;
   }

   private List visitElement_select_clause(Element selectClause) {
      List selectCols = new ArrayList();
      NodeList nodes = selectClause.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("select-column")) {
                  this.visitElement_select_column(nodeElement, selectCols);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return selectCols;
   }

   private void visitElement_select_column(Element selectColElement, List list) {
      Column column = new Column();
      NamedNodeMap cols = selectColElement.getAttributes();

      for (int i = 0; i < cols.getLength(); i++) {
         Attr col = (Attr)cols.item(i);
         if (col.getName().equals("alias")) {
            column.setColumnAlias(col.getValue());
         }

         if (col.getName().equals("table-name")) {
            String tableAlias = col.getValue();
            if (tableAlias.equals("null")) {
               tableAlias = null;
            }

            column.setTableAlias(tableAlias);
         }

         if (col.getName().equals("name")) {
            column.setColumnName(col.getValue());
         }
      }

      if (column.getColumnAlias() == null) {
         column.setColumnAlias(column.getColumnName());
      }

      list.add(column);
      NodeList nodes = selectColElement.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               break;
            case 4:
            case 7:
         }
      }
   }

   private void visitElement_from_clause(Element fromElement) {
      NodeList nodes = fromElement.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("table")) {
                  this.visitElement_table(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   private void visitElement_table(Element tableElement) {
      NamedNodeMap cols = tableElement.getAttributes();
      String tableName = null;
      String tableAlias = null;

      for (int i = 0; i < cols.getLength(); i++) {
         Attr col = (Attr)cols.item(i);
         if (col.getName().equals("alias")) {
            tableAlias = col.getValue();
         }

         if (col.getName().equals("name")) {
            tableName = col.getValue();
         }
      }

      if (tableAlias == null) {
         tableAlias = tableName;
      }

      Table table = new Table(tableName, tableAlias);
      NodeList nodes = tableElement.getChildNodes();
      int relSize = nodes.getLength();
      if (relSize == 0) {
         this.mainTable = table;
         this.selectQuery = new SelectQueryImpl(this.mainTable);
      }

      int i = 0;

      while (i < relSize) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("relation")) {
                  this.visitElement_relation(nodeElement, table);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   private void visitElement_relation(Element relationElement, Table table) {
      NamedNodeMap cols = relationElement.getAttributes();
      int joinType = -1;
      String referedTableName = table.getTableName();
      String referedTableAlias = table.getTableAlias();
      String baseTableAlias = null;

      for (int i = 0; i < cols.getLength(); i++) {
         Attr col = (Attr)cols.item(i);
         if (col.getName().equals("join-type")) {
            if (col.getValue().equals("left-join")) {
               joinType = 1;
            } else if (col.getValue().equals("equi-join")) {
               joinType = 2;
            }
         }

         if (col.getName().equals("related-table")) {
            baseTableAlias = col.getValue();
         }
      }

      NodeList nodes = relationElement.getChildNodes();
      List localColList = new ArrayList();
      List relatedColList = new ArrayList();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("key-map")) {
                  this.visitElement_key_map(nodeElement, localColList, relatedColList);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      String[] referencedTableColumns = new String[localColList.size()];
      String[] baseTableColumns = new String[relatedColList.size()];
      String[] var20 = localColList.toArray(referencedTableColumns);
      baseTableColumns = relatedColList.toArray(baseTableColumns);
      String baseTableName = null;
      List retTableList = this.selectQuery.getTableList();
      Table baseTable = null;

      for (int ix = 0; ix < retTableList.size(); ix++) {
         baseTable = (Table)retTableList.get(ix);
         if (baseTable.getTableAlias().equals(baseTableAlias)) {
            baseTableName = baseTable.getTableName();
            break;
         }
      }

      Join join = new Join(baseTableName, referedTableName, baseTableColumns, var20, baseTableAlias, referedTableAlias, joinType);
      this.selectQuery.addJoin(join);
   }

   private void visitElement_key_map(Element keyElement, List localColList, List relatedColList) {
      NamedNodeMap cols = keyElement.getAttributes();

      for (int i = 0; i < cols.getLength(); i++) {
         Attr col = (Attr)cols.item(i);
         if (col.getName().equals("local-column-name")) {
            localColList.add(col.getValue());
         }

         if (col.getName().equals("related-column-name")) {
            relatedColList.add(col.getValue());
         }
      }
   }

   private Criteria visitElement_where_clause(Element element) {
      List criteriaList = new ArrayList();
      String operatorName = null;
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("criteria")) {
                  Criteria criteria = this.visitElement_criteria(nodeElement);
                  if (criteria != null) {
                     criteriaList.add(criteria);
                  }
               }

               if (nodeElement.getTagName().equals("operator")) {
                  operatorName = this.visitElement_operator(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      if (criteriaList.size() > 1 && operatorName != null) {
         Criteria criteria1 = (Criteria)criteriaList.get(0);
         Criteria criteria2 = (Criteria)criteriaList.get(1);
         if (operatorName.equals("AND")) {
            return criteria1.and(criteria2);
         }

         if (operatorName.equals("OR")) {
            return criteria1.or(criteria2);
         }
      }

      return (Criteria)criteriaList.get(0);
   }

   public Criteria visitElement_criteria(Node node) {
      Node firstChild = node.getFirstChild();
      Element validElement = this.getValidElement(firstChild);
      if (validElement.getTagName().equals("relational-criteria")) {
         return this.visitElement_relational_criteria(validElement);
      } else {
         Criteria criteria1 = null;
         Criteria criteria2 = null;
         String operatorName = null;
         if (validElement.getTagName().equals("criteria")) {
            criteria1 = this.visitElement_criteria(validElement);
         }

         validElement = this.getValidElement(validElement.getNextSibling());
         if (validElement.getTagName().equals("operator")) {
            operatorName = this.visitElement_operator(validElement);
         }

         validElement = this.getValidElement(validElement.getNextSibling());
         if (validElement.getTagName().equals("criteria")) {
            criteria2 = this.visitElement_criteria(validElement);
         }

         if (operatorName.equals("AND")) {
            return criteria1.and(criteria2);
         } else {
            return operatorName.equals("OR") ? criteria1.or(criteria2) : null;
         }
      }
   }

   private Element getValidElement(Node node) {
      while (node.getNodeType() != 1) {
         node = node.getNextSibling();
      }

      return (Element)node;
   }

   private Criteria visitElement_relational_criteria(Element element) {
      Column column = new Column();
      Object value = null;
      int comparator = -1;
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("table-name")) {
                  column.setTableAlias(this.visitElement_table_name(nodeElement));
               }

               if (nodeElement.getTagName().equals("column")) {
                  column.setColumnName(this.visitElement_column(nodeElement));
               }

               if (nodeElement.getTagName().equals("comparator")) {
                  comparator = this.visitElement_comparator(nodeElement);
               }

               if (nodeElement.getTagName().equals("value")) {
                  value = this.visitElement_value(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return new Criteria(column, value, comparator);
   }

   private String visitElement_table_name(Element element) {
      NodeList nodes = element.getChildNodes();
      String tableName = null;

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               tableName = node.getNodeValue();
         }
      }

      return tableName;
   }

   private String visitElement_column(Element element) {
      String columnName = null;
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               columnName = node.getNodeValue();
         }
      }

      return columnName;
   }

   private int visitElement_comparator(Element element) {
      String comparator = null;
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               comparator = node.getNodeValue();
         }
      }

      return this.getComparator(comparator);
   }

   private int getComparator(String comparatorStr) {
      comparatorStr = comparatorStr.toUpperCase();
      if (comparatorStr.equals("EQUAL")) {
         return 0;
      } else if (comparatorStr.equals("NOT_EQUAL")) {
         return 1;
      } else if (comparatorStr.equals("LIKE")) {
         return 2;
      } else if (comparatorStr.equals("NOT_LIKE")) {
         return 3;
      } else if (comparatorStr.equals("GREATER_EQUAL")) {
         return 4;
      } else if (comparatorStr.equals("GREATER_THAN")) {
         return 5;
      } else if (comparatorStr.equals("LESS_EQUAL")) {
         return 6;
      } else if (comparatorStr.equals("LESS_THAN")) {
         return 7;
      } else if (comparatorStr.equals("IN")) {
         return 8;
      } else {
         return comparatorStr.equals("NOT_IN") ? 9 : 0;
      }
   }

   private Object visitElement_value(Element element) {
      Object value = null;
      NodeList nodes = element.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               value = node.getNodeValue();
         }
      }

      return value;
   }

   private String visitElement_operator(Element element) {
      NodeList nodes = element.getChildNodes();
      String operatorName = null;

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 4:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               operatorName = node.getNodeValue();
         }
      }

      return operatorName;
   }

   private List visitElement_order_by_clause(Element element) {
      List sortCols = new ArrayList();
      NodeList nodes = element.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("sort-column")) {
                  this.visitElement_sort_column(nodeElement, sortCols);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }

      return sortCols;
   }

   void visitElement_sort_column(Element element, List list) {
      NamedNodeMap cols = element.getAttributes();
      String tableName = null;
      String colName = null;
      String order = null;

      for (int i = 0; i < cols.getLength(); i++) {
         Attr attr = (Attr)cols.item(i);
         if (attr.getName().equals("table-name")) {
            tableName = attr.getValue();
         }

         if (attr.getName().equals("name")) {
            colName = attr.getValue();
         }

         if (attr.getName().equals("order")) {
            order = attr.getValue();
         }
      }

      boolean isAscending = false;
      if (order != null && order.equals("ASC")) {
         isAscending = true;
      }

      SortColumn sortCol = new SortColumn(tableName, colName, isAscending);
      list.add(sortCol);
   }
}
