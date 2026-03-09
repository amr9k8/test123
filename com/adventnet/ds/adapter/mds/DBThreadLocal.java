package com.adventnet.ds.adapter.mds;

import java.util.HashMap;

public class DBThreadLocal {
   private static ThreadLocal threadLocal = new ThreadLocal();
   private static final String DSNAME = "dsName";
   private static final String DBNAME = "dbName";

   public static void set(HashMap hashMap) {
      threadLocal.set(hashMap);
   }

   public static void set(String dataSourceName) {
      if (dataSourceName != null) {
         HashMap hashMap = new HashMap(1);
         hashMap.put("dsName", dataSourceName);
         threadLocal.set(hashMap);
      } else {
         throw new IllegalArgumentException("DataSourceName cannot be null");
      }
   }

   public static void set(String dataSourceName, String dbName) {
      if (dataSourceName != null) {
         HashMap hashMap = new HashMap(1);
         hashMap.put("dsName", dataSourceName);
         if (dbName != null) {
            hashMap.put("dbName", dbName);
         }

         threadLocal.set(hashMap);
      } else {
         throw new IllegalArgumentException("DataSourceName cannot be null");
      }
   }

   public static HashMap get() {
      return (HashMap)threadLocal.get();
   }
}
