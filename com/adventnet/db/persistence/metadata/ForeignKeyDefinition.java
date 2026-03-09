package com.adventnet.db.persistence.metadata;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ForeignKeyDefinition implements Serializable, Cloneable {
   private static final long serialVersionUID = 4572236700169239135L;
   private Long id = null;
   public static final int ON_DELETE_RESTRICT = 0;
   public static final int ON_DELETE_CASCADE = 1;
   public static final int ON_DELETE_SET_NULL = 2;
   public static final int ON_DELETE_SET_DEFAULT = 3;
   private String masterTableName;
   private String slaveTableName;
   private List<ForeignKeyColumnDefinition> foreignKeyColumns = new ArrayList<>(1);
   private String name;
   private boolean bidirectional;
   private int constraints = 0;
   private String description;
   private List<String> fkColumns = new ArrayList<>(2);
   private List<String> fkRefColumns = new ArrayList<>(2);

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

   public String getDescription() {
      return this.description;
   }

   public void setDescription(String v) {
      this.description = v;
   }

   public String getMasterTableName() {
      return this.masterTableName;
   }

   public void setMasterTableName(String masterTableName) {
      this.masterTableName = masterTableName;
   }

   public String getSlaveTableName() {
      return this.slaveTableName;
   }

   public void setSlaveTableName(String slaveTableName) {
      this.slaveTableName = slaveTableName;
   }

   public List<ForeignKeyColumnDefinition> getForeignKeyColumns() {
      return Collections.unmodifiableList(this.foreignKeyColumns);
   }

   public void addForeignKeyColumns(ForeignKeyColumnDefinition fkcd) {
      this.foreignKeyColumns.add(fkcd);
      this.fkColumns.add(fkcd.getLocalColumnDefinition().getColumnName());
      this.fkRefColumns.add(fkcd.getReferencedColumnDefinition().getColumnName());
   }

   public List<String> getFkColumns() {
      return Collections.unmodifiableList(this.fkColumns);
   }

   public List<String> getFkRefColumns() {
      return Collections.unmodifiableList(this.fkRefColumns);
   }

   /** @deprecated */
   public void setForeignKeyColumns(List<ForeignKeyColumnDefinition> foreignKeyColumns) {
      for (ForeignKeyColumnDefinition fkcd : foreignKeyColumns) {
         this.addForeignKeyColumns(fkcd);
      }
   }

   public boolean isBidirectional() {
      return this.bidirectional;
   }

   public void setBidirectional(boolean bidirectional) {
      this.bidirectional = bidirectional;
   }

   public int getConstraints() {
      return this.constraints;
   }

   public void setConstraints(int constraints) {
      this.constraints = constraints;
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("\n\t\t<Foreign-Key-Definition>");
      buffer.append("\n\t\t\t<name>" + this.name + "</name>");
      buffer.append("\n\t\t\t<description>" + this.description + "</description");
      buffer.append("\n\t\t\t<master-table-name>" + this.masterTableName + "</master-table-name>");
      buffer.append("\n\t\t\t<slave-table-name>" + this.slaveTableName + "</slave-table-name>");
      buffer.append("\n\t\t\t<foreign-key-columns>" + this.foreignKeyColumns + "\n\t\t\t</foreign-key-columns>");
      buffer.append("\n\t\t\t<bidirectional>" + this.bidirectional + "</bidirectional>");
      buffer.append("\n\t\t\t<foreign-key-constraint>" + this.constraints + "</constraints>");
      buffer.append("\n\t\t</Foreign-Key-Definition>");
      return buffer.toString();
   }

   public String parentTableName() {
      return this.getMasterTableName();
   }

   public String childTableName() {
      return this.getSlaveTableName();
   }

   public List<String> parentColumnNames() {
      return this.fkRefColumns;
   }

   public List<String> childColumnNames() {
      return this.fkColumns;
   }

   public void renameColumn(String oldColumnName, String newColumnName, boolean isChildColumn) {
      List<String> columns = isChildColumn ? this.fkColumns : this.fkRefColumns;
      int columnIndex = columns.indexOf(oldColumnName);
      if (columnIndex > -1) {
         columns.set(columnIndex, newColumnName);
      }
   }

   public String getConstraintsAsString() {
      switch (this.constraints) {
         case 0:
         default:
            return "ON-DELETE-RESTRICT";
         case 1:
            return "ON-DELETE-CASCADE";
         case 2:
            return "ON-DELETE-SET-NULL";
         case 3:
            return "ON-DELETE-SET-DEFAULT";
      }
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      ForeignKeyDefinition copy = (ForeignKeyDefinition)super.clone();
      copy.fkColumns = new ArrayList<>(this.fkColumns);
      copy.fkRefColumns = new ArrayList<>(this.fkRefColumns);
      copy.foreignKeyColumns = new ArrayList<>();

      for (ForeignKeyColumnDefinition fkcd : this.foreignKeyColumns) {
         copy.foreignKeyColumns.add((ForeignKeyColumnDefinition)fkcd.clone());
      }

      return copy;
   }

   private boolean isEquals(Object o1, Object o2) {
      return o1 == null ? o2 == null : o1.equals(o2);
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) {
         return true;
      } else {
         if (o instanceof ForeignKeyDefinition) {
            ForeignKeyDefinition fk = (ForeignKeyDefinition)o;
            if (this.isEquals(fk.name, this.name)
               && this.isEquals(fk.slaveTableName, this.slaveTableName)
               && this.isEquals(fk.masterTableName, this.masterTableName)
               && this.isEquals(fk.foreignKeyColumns, this.foreignKeyColumns)
               && this.isEquals(fk.constraints, this.constraints)
               && this.isEquals(fk.description, this.description)
               && this.isEquals(fk.bidirectional, this.bidirectional)) {
               return true;
            }
         }

         return false;
      }
   }

   @Override
   public int hashCode() {
      return super.hashCode();
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("foreignkeyname", this.name);
      jsonObject.put("description", this.description);
      jsonObject.put("mastertablename", this.masterTableName);
      jsonObject.put("slavetablename", this.slaveTableName);
      JSONArray jsonArray = new JSONArray();

      for (ForeignKeyColumnDefinition fkcd : this.foreignKeyColumns) {
         jsonArray.put(fkcd.toJSON());
      }

      jsonObject.put("foreignkeycolumns", jsonArray);
      jsonObject.put("bidirectional", this.bidirectional);
      jsonObject.put("constraints", this.getConstraintsAsString());
      return jsonObject;
   }
}
