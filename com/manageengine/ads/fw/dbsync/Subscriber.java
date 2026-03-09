package com.manageengine.ads.fw.dbsync;

import org.json.JSONArray;

public interface Subscriber {
   JSONArray fetchEvents(boolean... var1);

   void storeSubscriptionDetails();

   void sortEvents();

   JSONArray getEventsToExecute();

   JSONArray getBatchEventsToExecute(int var1, int var2);

   int getBatchEventsCount();

   Long getTotalEventsCount();

   void deleteBatchEvents();
}
