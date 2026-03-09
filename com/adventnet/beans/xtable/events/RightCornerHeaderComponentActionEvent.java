package com.adventnet.beans.xtable.events;

import java.util.EventObject;

public class RightCornerHeaderComponentActionEvent extends EventObject {
   int x;
   int y;

   public RightCornerHeaderComponentActionEvent(Object var1, int var2, int var3) {
      super(var1);
      this.x = var2;
      this.y = var3;
   }

   int getX() {
      return this.x;
   }

   int getY() {
      return this.y;
   }
}
