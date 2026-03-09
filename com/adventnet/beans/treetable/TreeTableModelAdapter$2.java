package com.adventnet.beans.treetable;

import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;

class TreeTableModelAdapter$2 implements TreeModelListener {
   // $VF: synthetic field
   private final TreeTableModelAdapter this$0;

   TreeTableModelAdapter$2(TreeTableModelAdapter var1) {
      this.this$0 = var1;
   }

   public void treeNodesChanged(TreeModelEvent var1) {
      this.this$0.delayedFireTableDataChanged();
   }

   public void treeNodesInserted(TreeModelEvent var1) {
      this.this$0.delayedFireTableDataChanged();
   }

   public void treeNodesRemoved(TreeModelEvent var1) {
      this.this$0.delayedFireTableDataChanged();
   }

   public void treeStructureChanged(TreeModelEvent var1) {
      this.this$0.delayedFireTableDataChanged();
   }
}
