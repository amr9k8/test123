package com.adventnet.beans.xtable;

import com.adventnet.beans.xtable.events.DefaultRightCornerHeaderComponentHandler;
import com.adventnet.beans.xtable.events.RightCornerHeaderComponentActionEvent;
import com.adventnet.beans.xtable.events.RightCornerHeaderComponentActionListener;
import java.net.URL;
import java.util.Vector;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;

public class RightCornerHeaderComponent extends JButton {
   public Vector listeners = new Vector(1);
   private DefaultRightCornerHeaderComponentHandler h;
   private Icon icon;

   public RightCornerHeaderComponent() {
      URL var1 = this.getClass().getResource("RCHCicon.png");
      ImageIcon var2 = new ImageIcon(var1);
      this.setIcon(var2);
      this.h = new DefaultRightCornerHeaderComponentHandler();
      this.addRightCornerHeaderComponentActionListener(this.h);
   }

   public void addRightCornerHeaderComponentActionListener(RightCornerHeaderComponentActionListener var1) {
      this.listeners.add(var1);
   }

   public void removeRightCornerHeaderComponentActionListeher(RightCornerHeaderComponentActionListener var1) {
      this.listeners.remove(var1);
   }

   public void enableDefaultHandler(boolean var1) {
      if (var1) {
         this.listeners.add(this.h);
      } else {
         this.listeners.remove(this.h);
      }
   }

   public void fireRightCornerHeaderComponentActionEvent(Object var1, int var2, int var3) {
      RightCornerHeaderComponentActionEvent var4 = new RightCornerHeaderComponentActionEvent(var1, var2, var3);

      for (int var5 = 0; var5 < this.listeners.size(); var5++) {
         ((RightCornerHeaderComponentActionListener)this.listeners.get(var5)).rightCornerHeaderComponentInvoked(var4);
      }
   }
}
