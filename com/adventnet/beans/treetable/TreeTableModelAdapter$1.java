package com.adventnet.beans.treetable;

import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;

class TreeTableModelAdapter$1 implements TreeExpansionListener {
   // $VF: synthetic field
   private final TreeTableModelAdapter this$0;

   TreeTableModelAdapter$1(TreeTableModelAdapter var1) {
      this.this$0 = var1;
   }

   public void treeExpanded(TreeExpansionEvent var1) {
      this.this$0.fireTableDataChanged();
   }

   public void treeCollapsed(TreeExpansionEvent var1) {
      this.this$0.fireTableDataChanged();
   }
}
