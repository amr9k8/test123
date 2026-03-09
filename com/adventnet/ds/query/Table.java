package com.adventnet.ds.query;

import java.io.Serializable;
import java.lang.ref.SoftReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Table implements Serializable, Cloneable {
   private static final long serialVersionUID = 8606752790505210237L;
   private static final transient Logger OUT = Logger.getLogger(Column.class.getName());
   private String tableName = null;
   private String tableAlias = null;
   private static final Map<String, SoftReference<Table>> KEYVSTABLE = new ConcurrentHashMap<>(2000, 0.25F, 5);
   String key = null;
   int hashCode = -1;

   public Table(String tableName) {
      this(tableName, tableName);
   }

   public Table(String tableName, String tableAlias) {
      this.tableName = tableName;
      this.tableAlias = tableAlias;
   }

   public static Table getTable(String tableName) {
      return getTable(tableName, null);
   }

   public static Table getTable(String tableName, String tableAlias) {
      if (tableName != null && !tableName.equals("")) {
         String keyName = (tableName + (tableAlias != null && !tableAlias.equals(tableName) ? "_" + tableAlias : "")).intern();
         SoftReference<Table> sr = KEYVSTABLE.get(keyName);
         Table retTable = null;
         if (sr != null) {
            retTable = sr.get();
            if (retTable == null) {
               OUT.log(
                  Level.FINER,
                  "SoftReference object cleared but finalize method not invoked hence Null Table obtained from Cache for the tableName :: [${0}] tableAlias :: [${1}]",
                  new Object[]{tableName, tableAlias}
               );
               retTable = getNewTableInstanceFromCache(tableName, tableAlias, keyName);
            }
         } else {
            retTable = getNewTableInstanceFromCache(tableName, tableAlias, keyName);
         }

         return retTable;
      } else {
         throw new IllegalArgumentException("TableName cannot be specified as null/empty");
      }
   }

   private static Table getNewTableInstanceFromCache(String tableName, String tableAlias, String keyName) {
      Table retTable = null;
      retTable = new Table(tableName, tableAlias == null ? tableName : tableAlias);
      SoftReference<Table> sr = new SoftReference<>(retTable);
      KEYVSTABLE.put(keyName, sr);
      retTable.key = keyName;
      return retTable;
   }

   public String getTableName() {
      return this.tableName;
   }

   public String getTableAlias() {
      return this.tableAlias;
   }

   @Override
   public boolean equals(Object obj) {
      Table table = null;
      if (this == obj) {
         return true;
      } else if (obj instanceof Table) {
         table = (Table)obj;
         return table.getTableName().equals(this.getTableName()) && table.getTableAlias().equals(this.getTableAlias());
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.hashCode(this.tableName) + this.hashCode(this.tableAlias);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj == null ? 0 : obj.hashCode();
   }

   @Override
   public String toString() {
      return this.tableName + " AS " + this.tableAlias;
   }

   @Override
   public Object clone() {
      return new Table(this.tableName, this.tableAlias);
   }
}
