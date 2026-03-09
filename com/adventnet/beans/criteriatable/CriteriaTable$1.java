package com.adventnet.beans.criteriatable;

import com.adventnet.beans.criteriatable.events.CriteriaChangeEvent;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;

class CriteriaTable$1 implements TableModelListener {
   // $VF: synthetic field
   private final CriteriaTable this$0;

   CriteriaTable$1(CriteriaTable var1) {
      this.this$0 = var1;
   }

   public void tableChanged(TableModelEvent var1) {
      if (var1.getType() == 0) {
         CriteriaChangeEvent var2 = new CriteriaChangeEvent(this, 8);
         CriteriaTable.access$000(this.this$0, var2);
         this.this$0.repaint();
      }
   }
}
