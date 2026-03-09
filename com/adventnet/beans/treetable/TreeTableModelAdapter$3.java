package com.adventnet.beans.treetable;

class TreeTableModelAdapter$3 implements Runnable {
   // $VF: synthetic field
   private final TreeTableModelAdapter this$0;

   TreeTableModelAdapter$3(TreeTableModelAdapter var1) {
      this.this$0 = var1;
   }

   public void run() {
      this.this$0.fireTableDataChanged();
   }
}
