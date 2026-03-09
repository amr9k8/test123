package com.adventnet.model.table.internal;

import java.io.Serializable;
import java.util.List;

public class CVTableModelRow implements Serializable {
   private List tablesList;
   private List rowContents;
   private List key;

   public void setTableList(List tablesList) {
      this.tablesList = tablesList;
   }

   public List getTableList() {
      return this.tablesList;
   }

   public CVTableModelRow(List rowContents, List key) {
      this.rowContents = rowContents;
      this.key = key;
   }

   public List getRowContents() {
      return this.rowContents;
   }

   public void setRowContents(List v) {
      this.rowContents = v;
   }

   public List getKey() {
      return this.key;
   }

   public void setKey(List v) {
      this.key = v;
   }

   @Override
   public String toString() {
      return "<CVTableModelRow key=" + this.key + " rowContents=" + this.rowContents + " tableList=" + this.tablesList + " />";
   }

   @Override
   public int hashCode() {
      return this.toString().hashCode();
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else {
         CVTableModelRow row = (CVTableModelRow)obj;
         return this.isEqual(this.key, row.key) && this.isEqual(this.tablesList, row.tablesList) && this.isEqual(this.rowContents, row.rowContents);
      }
   }

   private boolean isEqual(List list1, List list2) {
      if (list1 == list2) {
         return true;
      } else {
         return list1 != null && list2 != null ? list1.equals(list2) : false;
      }
   }
}
