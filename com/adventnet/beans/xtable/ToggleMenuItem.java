package com.adventnet.beans.xtable;

import java.awt.event.ActionEvent;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

public class ToggleMenuItem extends JMenuItem {
   private boolean state;

   public ToggleMenuItem(String var1) {
      this(var1, false);
   }

   public ToggleMenuItem(String var1, boolean var2) {
      super(var1);
      this.setState(var2);
   }

   public void setState(boolean var1) {
      this.state = var1;
      if (var1) {
         ImageIcon var2 = new ImageIcon(this.getClass().getResource("/com/adventnet/beans/xtable/tickmark.png"));
         this.setIcon(var2);
         this.setText(super.getText().trim());
      } else {
         this.setIcon(null);
         String var3 = "    " + super.getText().trim();
         this.setText(var3);
      }
   }

   public String getLabel() {
      return this.getText().trim();
   }

   public boolean getState() {
      return this.state;
   }

   public void actionPerformed(ActionEvent var1) {
      this.setState(!this.getState());
   }

   protected void fireActionPerformed(ActionEvent var1) {
      this.actionPerformed(var1);
      super.fireActionPerformed(var1);
   }
}
