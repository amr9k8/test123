package com.adventnet.beans.xtable.events;

import java.util.EventListener;

public interface ColumnViewListener extends EventListener {
   void columnShown(ColumnViewEvent var1);

   void columnHidden(ColumnViewEvent var1);
}
