package com.adventnet.db.persistence.metadata;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PrimaryKeyDefinition implements Serializable, Cloneable {
   private static final long serialVersionUID = -5103814665197522316L;
   private Long id = null;
   private String name;
   private List<String> columnList = new ArrayList<>(1);
   private String tableName;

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

   @Override
   public Object clone() throws CloneNotSupportedException {
      PrimaryKeyDefinition copy = (PrimaryKeyDefinition)super.clone();
      copy.columnList = new ArrayList<>(this.columnList);
      return copy;
   }

   public List<String> getColumnList() {
      return Collections.unmodifiableList(this.columnList);
   }

   public void addColumnName(String columnName) {
      this.columnList.add(columnName);
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("\n\t\t<PrimaryKeyDefinition>");
      buffer.append("\n\t\t\t<primary-key-name>" + this.name + "</primary-key-name>");
      buffer.append("\n\t\t\t<table-name>" + this.tableName + "</table-name>");
      buffer.append("\n\t\t\t<primary-key-columns>" + this.columnList + "</primary-key-columns>");
      buffer.append("\n\t\t</PrimaryKeyDefinition>");
      return buffer.toString();
   }

   protected void renameColumn(String oldColumnName, String newColumnName) {
      int columnIndex = this.columnList.indexOf(oldColumnName);
      if (columnIndex > -1) {
         this.columnList.set(columnIndex, newColumnName);
      }
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("primarykeyname", this.name);
      jsonObject.put("tablename", this.tableName);
      JSONArray jsonArray = new JSONArray();

      for (String column : this.columnList) {
         jsonArray.put(column);
      }

      jsonObject.put("primarykeycolumns", jsonArray);
      return jsonObject;
   }
}
