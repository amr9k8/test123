package com.adventnet.ds.query;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public class UpdateQueryImpl implements UpdateQuery {
   private static final long serialVersionUID = 1946717031040477342L;
   private String tableName;
   private Criteria criteria;
   private Map<Column, Object> updateColumns = new HashMap<>();
   private ArrayList<Table> tableList = new ArrayList<>();
   private List<CommonTableExpression> commonTableExpressions = new ArrayList<>(1);
   private ArrayList<Join> joins = new ArrayList<>();

   public UpdateQueryImpl(String tableName) {
      this.tableName = tableName;
      this.tableList.add(new Table(tableName));
   }

   @Override
   public String getTableName() {
      return this.tableName;
   }

   @Override
   public Criteria getCriteria() {
      return this.criteria;
   }

   @Override
   public void setCriteria(Criteria criteria) {
      this.criteria = criteria;
   }

   @Override
   public Map getUpdateColumns() {
      return this.updateColumns;
   }

   @Override
   public void setUpdateColumn(String columnName, Object value) {
      Column column = Column.getColumn(this.tableName, columnName);
      this.updateColumns.put(column, value);
   }

   private String getJoinString() {
      int joinsSize = this.joins.size();
      StringBuilder overAllJoinBuffer = new StringBuilder();

      for (int i = 0; i < joinsSize; i++) {
         if (i != 0) {
            overAllJoinBuffer.append(" , ");
         }

         overAllJoinBuffer.append(this.joins.get(i).toString());
      }

      return overAllJoinBuffer.toString();
   }

   @Override
   public void addJoin(Join join) {
      if (join != null) {
         if (!this.checkTable(join.getBaseTableAlias())) {
            throw new IllegalArgumentException("Base table " + join.getBaseTableAlias() + " specified in this join is not already added to this query");
         }

         if (this.checkTable(join.getReferencedTableAlias())) {
            throw new IllegalArgumentException(
               "Referenced table " + join.getReferencedTableAlias() + " is already specified in this query. So it can't be added again"
            );
         }

         Table referencedTable = join.getReferencedTable();
         Table toAddTable = new Table(join.getReferencedTableName(), join.getReferencedTableAlias());
         if (referencedTable instanceof DerivedTable) {
            toAddTable = new DerivedTable(referencedTable.getTableAlias(), ((DerivedTable)referencedTable).getSubQuery());
         }

         if (referencedTable instanceof CommonTableExpression) {
            toAddTable = (CommonTableExpression)referencedTable;
            this.commonTableExpressions.add((CommonTableExpression)toAddTable);
         }

         this.joins.add(join);
         this.tableList.add(toAddTable);
      }
   }

   private boolean checkTable(String tableAlias) {
      int size = this.tableList.size();

      for (int i = 0; i < size; i++) {
         if (tableAlias.equals(this.tableList.get(i).getTableAlias())) {
            return true;
         }
      }

      return false;
   }

   @Override
   public List<Join> getJoins() {
      return this.joins;
   }

   @Override
   public List<Table> getTableList() {
      return this.tableList;
   }

   @Override
   public Object clone() {
      UpdateQueryImpl query = null;

      try {
         query = (UpdateQueryImpl)super.clone();
      } catch (CloneNotSupportedException var7) {
         return null;
      }

      query.tableName = this.tableName;
      query.updateColumns = new HashMap<>();

      for (Entry entry : this.updateColumns.entrySet()) {
         Object clonedColumn = ((Column)entry.getKey()).clone();
         Object value = entry.getValue();
         if (value instanceof Column) {
            value = ((Column)value).clone();
         }

         if (value instanceof DerivedColumn) {
            value = ((DerivedColumn)value).clone();
         }

         query.updateColumns.put((Column)clonedColumn, value);
      }

      if (this.criteria != null) {
         query.criteria = (Criteria)this.criteria.clone();
      }

      query.tableList = (ArrayList<Table>)this.tableList.clone();
      query.joins = (ArrayList<Join>)this.joins.clone();
      return query;
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("UpdateQuery Object:");
      buf.append("\n\tTableName=" + this.tableName);
      buf.append("\n\tColumnVsNewValues=");
      buf.append(this.updateColumns);
      buf.append("\n\tCriteria=");
      buf.append(String.valueOf(this.criteria));
      buf.append("\n\tTable List=");
      buf.append(String.valueOf(this.tableList));
      buf.append("\n\tJoins= " + this.getJoinString());
      return buf.toString();
   }

   @Override
   public List<CommonTableExpression> getCteList() {
      return this.commonTableExpressions != null ? new ArrayList<>(this.commonTableExpressions) : new ArrayList<>();
   }

   public void writeExternal(ObjectOutput out) throws IOException {
      if (this.tableName != null) {
         out.writeUTF(this.tableName);
         if (this.criteria != null) {
            out.writeUTF("CRITERIA_NOT_NULL");
            this.criteria.writeExternal(out);
         } else {
            out.writeUTF("CRITERIA_NULL");
         }

         if (!this.updateColumns.isEmpty()) {
            out.writeUTF("UPDATECOLUMNS_NOT_EMPTY");
            out.writeInt(this.updateColumns.size());

            for (Entry entry : this.updateColumns.entrySet()) {
               Column uc = (Column)entry.getKey();
               Object value = entry.getValue();
               uc.writeExternal(out);
               if (value instanceof Column) {
                  out.writeUTF("VALUE_IS_COLUMN");
                  ((Column)value).writeExternal(out);
               } else {
                  out.writeUTF("VALUE_IS_NOT_COLUMN");
                  out.writeObject(value);
               }
            }
         } else {
            out.writeUTF("UPDATECOLUMNS_EMPTY");
         }

         if (!this.tableList.isEmpty()) {
            out.writeUTF("TABLELIST_NOT_EMPTY");
            out.writeInt(this.tableList.size());

            for (Table tab : this.tableList) {
               out.writeObject(tab);
            }
         } else {
            out.writeUTF("TABLELIST_EMPTY");
         }

         if (!this.commonTableExpressions.isEmpty()) {
            out.writeUTF("CTE_NOT_EMPTY");
            out.writeInt(this.commonTableExpressions.size());

            for (CommonTableExpression cte : this.commonTableExpressions) {
               out.writeObject(cte);
            }
         } else {
            out.writeUTF("CTE_EMPTY");
         }

         if (!this.joins.isEmpty()) {
            out.writeUTF("JOINLIST_NOT_EMPTY");
            out.writeInt(this.joins.size());

            for (Join jo : this.joins) {
               jo.writeExternal(out);
            }
         } else {
            out.writeUTF("JOINLIST_EMPTY");
         }
      } else {
         throw new IllegalArgumentException("Table Name cannot be null for UpdateQuery");
      }
   }

   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      this.tableName = in.readUTF();
      if (this.tableName.trim().length() == 0) {
         throw new IOException("Table name does not exist in the deserialized object");
      } else {
         String criNull = in.readUTF();
         if (criNull.equals("CRITERIA_NOT_NULL")) {
            this.criteria.readExternal(in);
         }

         String ucNull = in.readUTF();
         if (ucNull.equals("UPDATECOLUMNS_NOT_EMPTY")) {
            int numOfCols = in.readInt();

            for (int i = 0; i < numOfCols; i++) {
               Column uc = new Column();
               uc.readExternal(in);
               String val = in.readUTF();
               if (val.equals("VALUE_IS_COLUMN")) {
                  Column valCol = new Column();
                  valCol.readExternal(in);
                  this.updateColumns.put(uc, valCol);
               } else if (val.equals("VALUE_IS_NOT_COLUMN")) {
                  Object value = in.readObject();
                  this.updateColumns.put(uc, value);
               }
            }
         }

         String tabNull = in.readUTF();
         if (tabNull.equals("TABLELIST_NOT_EMPTY")) {
            int numOfTabs = in.readInt();

            for (int j = 0; j < numOfTabs; j++) {
               this.tableList.add((Table)in.readObject());
            }
         }

         String cteNull = in.readUTF();
         String joNull = null;
         if (cteNull.equals("CTE_NOT_EMPTY")) {
            int ctes = in.readInt();

            for (int j = 0; j < ctes; j++) {
               this.commonTableExpressions.add((CommonTableExpression)in.readObject());
            }
         } else if (cteNull.equals("CTE_EMPTY")) {
            joNull = in.readUTF();
         }

         if (joNull != null && joNull.equals("JOINLIST_NOT_EMPTY") || joNull == null && cteNull.equals("JOINLIST_NOT_EMPTY")) {
            int numOfJoins = in.readInt();

            for (int k = 0; k < numOfJoins; k++) {
               Join ucJo = new Join();
               ucJo.readExternal(in);
               this.joins.add(ucJo);
            }
         }
      }
   }
}
