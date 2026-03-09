package com.adventnet.ds.query;

import java.io.Serializable;

public class ArchiveTable extends Table implements Serializable, Cloneable {
   private String arcTableName = null;
   private String arcTableAlias = null;
   private String invTableName = null;
   private String invTableAlias = null;
   int hashCode = -1;

   public ArchiveTable(String tableName, String archiveTableName, String invisibleName) {
      this(tableName, tableName, archiveTableName, archiveTableName, invisibleName, invisibleName);
   }

   public ArchiveTable(
      String tableName, String tableNameAlias, String archiveTableName, String archiveTableAlias, String invisibleName, String invisibleNameAlias
   ) {
      super(tableName);
      this.arcTableName = archiveTableName;
      this.arcTableAlias = archiveTableAlias;
      this.invTableName = invisibleName;
      this.invTableAlias = invisibleNameAlias;
   }

   public String getArchiveTableAlias() {
      return this.arcTableAlias;
   }

   public String getArchiveTableName() {
      return this.arcTableName;
   }

   public void setArcchiveTableAlias(String arcTableAlias) {
      this.arcTableAlias = arcTableAlias;
   }

   public void setArchiveTableName(String arcTableName) {
      this.arcTableName = arcTableName;
   }

   public String getInvisibleTableAlias() {
      return this.invTableAlias;
   }

   public String getInvisibleTableName() {
      return this.invTableName;
   }

   public void setInvisibleTableAlias(String arcTableAlias) {
      this.invTableAlias = arcTableAlias;
   }

   public void setInvisibleTableName(String arcTableName) {
      this.invTableName = arcTableName;
   }

   @Override
   public boolean equals(Object obj) {
      ArchiveTable table = null;
      if (this == obj) {
         return true;
      } else if (obj instanceof ArchiveTable) {
         table = (ArchiveTable)obj;
         return super.equals(obj) ? true : true;
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = super.hashCode();
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj == null ? 0 : obj.hashCode();
   }

   @Override
   public String toString() {
      return this.arcTableName + " AS " + this.arcTableAlias;
   }

   @Override
   public Object clone() {
      return new ArchiveTable(this.arcTableName, this.arcTableName, this.invTableName);
   }
}
