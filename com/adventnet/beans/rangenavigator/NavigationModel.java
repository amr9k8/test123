package com.adventnet.beans.rangenavigator;

import com.adventnet.beans.rangenavigator.events.NavigationListener;

public interface NavigationModel {
   long getStartIndex();

   long getEndIndex();

   long getPageLength();

   long getTotalRecordsCount();

   void showRange(long var1, long var3);

   void setPageLength(long var1);

   void addNavigationListener(NavigationListener var1);

   void removeNavigationListener(NavigationListener var1);
}
