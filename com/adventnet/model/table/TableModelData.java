package com.adventnet.model.table;

import com.adventnet.model.ModelData;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

public class TableModelData implements ModelData {
   Vector tableData;
   long startIndex;
   long endIndex;
   long total;
   Vector keys;
   List keyColumns;
   protected Class[] colClasses = null;
   protected int[] columnTypes = null;
   protected String[] colTypes = null;
   int[] keyColumnIndices;

   public TableModelData(Vector tableData) {
      this.tableData = tableData;
   }

   public String getType() {
      return "TABLE";
   }

   public Vector getTableData() {
      return this.tableData;
   }

   public void setTableData(Vector v) {
      this.tableData = v;
   }

   public long getStartIndex() {
      return this.startIndex;
   }

   public void setStartIndex(long v) {
      this.startIndex = v;
   }

   public long getEndIndex() {
      return this.endIndex;
   }

   public void setEndIndex(long v) {
      this.endIndex = v;
   }

   public long getTotal() {
      return this.total;
   }

   public void setTotal(long v) {
      this.total = v;
   }

   public Vector getKeys() {
      return this.keys;
   }

   public void setKeys(Vector v) {
      this.keys = v;
   }

   public List getKeyColumns() {
      return this.keyColumns;
   }

   public void setKeyColumns(List v) {
      this.keyColumns = v;
   }

   public Class[] getColumnClasses() {
      return this.colClasses;
   }

   public void setColumnClasses(Class[] colClasses) {
      this.colClasses = colClasses;
   }

   public int[] getColumnSQLTypes() {
      return this.columnTypes;
   }

   public String[] getColSQLTypes() {
      return this.colTypes;
   }

   public void setColumnSQLTypes(int[] columnTypes) {
      this.columnTypes = columnTypes;
   }

   public void setColSQLTypes(String[] colTypes) {
      this.colTypes = colTypes;
   }

   public int[] getKeyColumnIndices() {
      return this.keyColumnIndices;
   }

   public void setKeyColumnIndices(int[] v) {
      this.keyColumnIndices = v;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("\n<TABLEMODELDATA ");
      buff.append("START-INDEX=\"");
      buff.append(this.startIndex);
      buff.append("\" END-INDEX=\"");
      buff.append(this.endIndex);
      buff.append("\" TOTAL=\"");
      buff.append(this.total);
      buff.append("\">");
      buff.append("\n\t<KEYCOLUMNS>");
      buff.append(this.keyColumns);
      buff.append("</KEYCOLUMNS>");
      if (this.keyColumnIndices != null) {
         buff.append("\n\t<KEYCOLUMNINDICES>");

         for (int i = 0; i < this.keyColumnIndices.length; i++) {
            buff.append(this.keyColumnIndices[i]);
            buff.append(",");
         }

         buff.append("</KEYCOLUMNINDICES>");
      }

      buff.append("\n\t<COLCLASSES>");
      String colClassesStr = this.colClasses == null ? "null" : Arrays.asList(this.colClasses).toString();
      buff.append(colClassesStr);
      buff.append("</COLCLASSES>");
      buff.append("\n\t<ROWS>");
      int i = this.tableData.size();

      for (int j = 0; j < i; j++) {
         buff.append("\n\t\t<ROW index=\"");
         buff.append(j);
         buff.append("\">");
         buff.append(this.tableData.get(j));
         buff.append("</ROW><KEY>" + this.keys.get(j) + "</KEY>");
      }

      buff.append("\n\t</ROWS>");
      buff.append("\n</TABLEMODELDATA>");
      return buff.toString();
   }
}
