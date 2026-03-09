package com.adventnet.db.persistence.metadata;

import java.util.Objects;
import java.util.StringJoiner;
import org.json.JSONObject;

public class IndexColumnDefinition implements Cloneable {
   private String columnName;
   private int size = -1;
   private Boolean isNullsFirst = null;
   private boolean isAscending = true;
   private ColumnDefinition columnDefinition;
   private String dataType = null;

   @Deprecated
   public IndexColumnDefinition(String columnName) {
      this(columnName, null, -1);
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition) {
      this(columnDefinition, true);
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition, boolean isAscending) {
      this(columnDefinition, isAscending, null);
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition, boolean isAscending, Boolean isNullsFirst) {
      this(columnDefinition, -1, isAscending, isNullsFirst);
   }

   @Deprecated
   public IndexColumnDefinition(String columnName, String dataType, int size) {
      this.columnDefinition = new ColumnDefinition();
      this.columnDefinition.setColumnName(columnName);
      this.columnName = columnName;
      this.dataType = dataType;
      this.size = size;
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition, int size) {
      this(columnDefinition, size, true);
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition, int size, boolean isAscending) {
      this(columnDefinition, size, isAscending, null);
   }

   public IndexColumnDefinition(ColumnDefinition columnDefinition, int size, boolean isAscending, Boolean isNullsFirst) {
      this.columnDefinition = columnDefinition;
      this.columnName = columnDefinition.getColumnName();
      this.dataType = columnDefinition.getDataType();
      this.size = size;
      this.isAscending = isAscending;
      this.isNullsFirst = isNullsFirst;
   }

   public int getSize() {
      return this.size;
   }

   public Boolean isNullsFirst() {
      return this.isNullsFirst;
   }

   public String getColumnName() {
      return this.columnName;
   }

   public String getDataType() {
      return this.dataType;
   }

   public boolean isAscending() {
      return this.isAscending;
   }

   public ColumnDefinition getColumnDefinition() {
      return this.columnDefinition;
   }

   @Override
   public String toString() {
      StringJoiner indexColString = new StringJoiner("", "\n\t\t\t<IndexColumnDefinition>", "</IndexColumnDefinition>");
      indexColString.add(this.getColumnName());
      int size = this.getSize();
      if (size != -1) {
         indexColString.add("(" + size + ")");
      }

      if (this.isAscending()) {
         indexColString.add(" ASC");
      } else {
         indexColString.add(" DESC");
      }

      if (this.isNullsFirst() != null) {
         if (this.isNullsFirst()) {
            indexColString.add(" NULLS FIRST");
         } else {
            indexColString.add(" NULLS LAST");
         }
      }

      return indexColString.toString();
   }

   public JSONObject toJSON() {
      JSONObject jsonObj = new JSONObject();
      jsonObj.put("columndefinition", this.columnDefinition.toJSON());
      jsonObj.put("size", this.size);
      jsonObj.put("isascending", this.isAscending);
      jsonObj.put("isnullsfirst", this.isNullsFirst);
      return jsonObj;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      IndexColumnDefinition copy = (IndexColumnDefinition)super.clone();
      copy.columnDefinition = (ColumnDefinition)this.columnDefinition.clone();
      return copy;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!(obj instanceof IndexColumnDefinition)) {
         return false;
      } else {
         IndexColumnDefinition icd = (IndexColumnDefinition)obj;
         return Objects.equals(this.columnDefinition, icd.columnDefinition)
            && Objects.equals(this.size, icd.size)
            && Objects.equals(this.isAscending, icd.isAscending)
            && Objects.equals(this.isNullsFirst, icd.isNullsFirst);
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.columnDefinition, this.size, this.isAscending, this.isNullsFirst);
   }
}
