package com.adventnet.beans.xtable.events;

import java.util.EventListener;

public interface ColumnSortedListener extends EventListener {
   void beforeColumnSorted(ColumnSortedEvent var1);

   void afterColumnSorted(ColumnSortedEvent var1);
}
