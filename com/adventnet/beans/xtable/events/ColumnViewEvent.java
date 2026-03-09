package com.adventnet.beans.xtable.events;

import java.util.EventObject;

public class ColumnViewEvent extends EventObject {
   int fromIndex;
   int toIndex;

   public ColumnViewEvent(Object var1, int var2, int var3) {
      super(var1);
      this.fromIndex = var2;
      this.toIndex = var3;
   }

   public int getFromIndex() {
      return this.fromIndex;
   }

   public int getToIndex() {
      return this.toIndex;
   }
}
