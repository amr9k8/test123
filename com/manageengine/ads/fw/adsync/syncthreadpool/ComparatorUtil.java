package com.manageengine.ads.fw.adsync.syncthreadpool;

import com.manageengine.ads.fw.adsync.AsynchronousADSyncThreadHandler;
import java.util.Comparator;
import java.util.Hashtable;

public class ComparatorUtil implements Comparator {
   private String key;
   private Boolean isAscending;

   public ComparatorUtil(String key, Boolean isAscending) {
      this.key = key;
      this.isAscending = isAscending;
   }

   @Override
   public int compare(Object obj1, Object obj2) {
      if (obj1 instanceof AsynchronousADSyncThreadHandler) {
         return ((AsynchronousADSyncThreadHandler)obj1).getPriority() - ((AsynchronousADSyncThreadHandler)obj2).getPriority();
      } else {
         Integer v1 = (Integer)((Hashtable)obj1).get(this.key);
         Integer v2 = (Integer)((Hashtable)obj2).get(this.key);
         return this.isAscending ? v1 - v2 : v2 - v1;
      }
   }
}
