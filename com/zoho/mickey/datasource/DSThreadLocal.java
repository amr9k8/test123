package com.zoho.mickey.datasource;

public class DSThreadLocal {
   private static ThreadLocal<String> dsName = new ThreadLocal<>();
   public static final String DSNAME = "DSName";

   public static void setDSName(String name) {
      dsName.set(name);
   }

   public static String getDSName() {
      return dsName.get();
   }

   public static void clearThreadLocal() {
      dsName.remove();
   }
}
