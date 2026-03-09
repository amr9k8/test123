package com.adventnet.beans.xtable;

public class SortColumn {
   private int colIndex;
   private boolean asc;

   public SortColumn(int var1, boolean var2) {
      this.colIndex = var1;
      this.asc = var2;
   }

   public void setColumnIndex(int var1) {
      this.colIndex = var1;
   }

   public int getColumnIndex() {
      return this.colIndex;
   }

   public boolean isAscending() {
      return this.asc;
   }

   public void setAscending(boolean var1) {
      this.asc = var1;
   }
}
