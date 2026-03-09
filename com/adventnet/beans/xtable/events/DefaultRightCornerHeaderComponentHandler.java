package com.adventnet.beans.xtable.events;

import com.adventnet.beans.xtable.ToggleMenuItem;
import com.adventnet.beans.xtable.XTable;
import com.adventnet.beans.xtable.XTableColumn;
import com.adventnet.beans.xtable.XTableHeader;
import java.awt.Component;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.border.BevelBorder;

public class DefaultRightCornerHeaderComponentHandler implements RightCornerHeaderComponentActionListener {
   private JPopupMenu p = new JPopupMenu();
   private JMenuItem mi;
   private RightCornerHeaderComponentActionEvent rccae;

   public DefaultRightCornerHeaderComponentHandler() {
      this.p.setBorder(new BevelBorder(0));
   }

   public void rightCornerHeaderComponentInvoked(RightCornerHeaderComponentActionEvent var1) {
      XTableHeader var2 = (XTableHeader)var1.getSource();
      XTable var3 = (XTable)var2.getTable();
      if (!this.p.isVisible()) {
         this.constructPopup(var3);
         int var4 = this.p.getPreferredSize().width;
         this.p.show((Component)var1.getSource(), var1.getX() - var4, var1.getY());
      } else {
         this.p.setVisible(false);
      }
   }

   private void constructPopup(XTable var1) {
      this.p = new JPopupMenu();
      this.p.setBorder(new BevelBorder(0));

      for (int var2 = 0; var2 < var1.getColumnCount(); var2++) {
         XTableColumn var3 = var1.getColumn(var2);
         if (!var3.isMandatoryColumn()) {
            ToggleMenuItem var4 = new ToggleMenuItem(var3.getHeaderValue().toString(), !var3.isHidden());
            var4.addActionListener(new DefaultRightCornerHeaderComponentHandler$1(this, var4, var1));
            this.p.add(var4);
         }
      }
   }
}
