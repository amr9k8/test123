package com.adventnet.beans.smartsearchcomponent.events;

import java.util.EventListener;

public interface SearchListener extends EventListener {
   void startSearch(SearchEvent var1);

   void stopSearch(SearchEvent var1);
}
