package com.adventnet.db.persistence.metadata;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IndexDefinition implements Cloneable, Serializable {
   private Long id = null;
   private List<IndexColumnDefinition> indexColumns = new ArrayList<>(1);
   private String name;

   @Deprecated
   public Long getID() {
      return this.id;
   }

   public void setID(Long id) {
      this.id = id;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   @Deprecated
   public int getSize(String column) {
      if (!this.indexColumns.isEmpty()) {
         for (IndexColumnDefinition icd : this.indexColumns) {
            if (icd.getColumnName().equals(column)) {
               return icd.getSize();
            }
         }
      }

      return -1;
   }

   @Deprecated
   public void setSize(String column, int size) throws MetaDataException {
      if (column == null) {
         throw new MetaDataException("column name cannot be null");
      } else {
         if (!this.indexColumns.isEmpty()) {
            for (IndexColumnDefinition icd : this.indexColumns) {
               if (icd.getColumnName().equals(column)) {
                  IndexColumnDefinition newDef = new IndexColumnDefinition(icd.getColumnDefinition(), size);
                  int position = this.indexColumns.indexOf(icd);
                  this.indexColumns.remove(icd);
                  this.indexColumns.add(position, newDef);
                  break;
               }
            }
         }
      }
   }

   public boolean isPartialIndex() {
      if (!this.indexColumns.isEmpty()) {
         for (IndexColumnDefinition icd : this.indexColumns) {
            if (icd.getSize() != -1) {
               return true;
            }
         }
      }

      return false;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      IndexDefinition copy = (IndexDefinition)super.clone();
      copy.indexColumns = new ArrayList<>(this.indexColumns);
      return copy;
   }

   @Deprecated
   public List<String> getColumns() {
      List<String> cols = new ArrayList<>();

      for (IndexColumnDefinition icd : this.indexColumns) {
         cols.add(icd.getColumnName());
      }

      return cols;
   }

   public List<IndexColumnDefinition> getColumnDefnitions() {
      return Collections.unmodifiableList(this.indexColumns);
   }

   @Deprecated
   public void addColumn(String columnName) {
      ColumnDefinition cd = new ColumnDefinition();
      cd.setColumnName(columnName);
      IndexColumnDefinition icd = new IndexColumnDefinition(cd);
      this.indexColumns.add(icd);
   }

   @Deprecated
   public void addColumn(String columnName, int size) throws MetaDataException {
      if (columnName == null) {
         throw new MetaDataException("column name cannot be null");
      } else if (this.isColumnAlreadyAdded(columnName)) {
         throw new MetaDataException("column already present in the column list");
      } else {
         ColumnDefinition cd = new ColumnDefinition();
         cd.setColumnName(columnName);
         IndexColumnDefinition icd = new IndexColumnDefinition(cd, size);
         this.indexColumns.add(icd);
      }
   }

   private boolean isColumnAlreadyAdded(String columnName) {
      if (!this.indexColumns.isEmpty()) {
         for (IndexColumnDefinition col : this.indexColumns) {
            if (col.getColumnName().equals(columnName)) {
               return true;
            }
         }
      }

      return false;
   }

   public void addIndexColumnDefinition(IndexColumnDefinition icd) {
      this.indexColumns.add(icd);
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("\n\t\t<IndexDefinition>\n\t\t\t<index-key-name>");
      buffer.append(this.name + "</index-key-name>\n\t\t\t<index-key-id>");
      buffer.append(this.getID() + "</index-key-id>");

      for (IndexColumnDefinition icd : this.indexColumns) {
         buffer.append(String.join("", icd.toString()));
      }

      buffer.append("\n\t\t</IndexDefinition>");
      return buffer.toString();
   }

   void renameColumn(String oldColName, String newColName) {
      for (IndexColumnDefinition icd : this.indexColumns) {
         if (icd.getColumnName().equals(oldColName)) {
            IndexColumnDefinition newDef = new IndexColumnDefinition(icd.getColumnDefinition(), icd.getSize());
            int position = this.indexColumns.indexOf(icd);
            this.indexColumns.remove(icd);
            this.indexColumns.add(position, newDef);
            break;
         }
      }
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("indexname", this.name);
      JSONArray jsonArray = new JSONArray();
      this.getColumnDefnitions().forEach(col -> {
         jsonArray.put(col.toJSON());
      });
      jsonObject.put("indexcolumns", jsonArray);
      return jsonObject;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!(obj instanceof IndexDefinition)) {
         return false;
      } else {
         IndexDefinition idx = (IndexDefinition)obj;
         return Objects.equals(this.name, idx.name) && Objects.equals(this.indexColumns, idx.indexColumns);
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.name, this.indexColumns);
   }
}
