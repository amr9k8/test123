package com.adventnet.beans.xtable.events;

import com.adventnet.beans.xtable.ToggleMenuItem;
import com.adventnet.beans.xtable.XTable;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

class DefaultRightCornerHeaderComponentHandler$1 implements ActionListener {
   // $VF: synthetic field
   private final ToggleMenuItem val$mi;
   // $VF: synthetic field
   private final XTable val$table;
   // $VF: synthetic field
   private final DefaultRightCornerHeaderComponentHandler this$0;

   DefaultRightCornerHeaderComponentHandler$1(DefaultRightCornerHeaderComponentHandler var1, ToggleMenuItem var2, XTable var3) {
      this.this$0 = var1;
      this.val$mi = var2;
      this.val$table = var3;
   }

   public void actionPerformed(ActionEvent var1) {
      if (!this.val$mi.getState()) {
         this.val$table.hideColumn(this.val$mi.getLabel());
      } else {
         this.val$table.showColumn(this.val$mi.getLabel());
      }
   }
}
