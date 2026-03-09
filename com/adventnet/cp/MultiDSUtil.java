package com.adventnet.cp;

import com.adventnet.persistence.PersistenceInitializer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MultiDSUtil {
   public static int readIndex = -1;
   static Logger OUT = Logger.getLogger(MultiDSUtil.class.getName());
   private static boolean isEnabled = false;
   private static ThreadLocal<Integer> readDB = new ThreadLocal<>();

   public static void setThreadLocal() {
      readDB.set(readIndex);
   }

   public static Integer getThreadLocal() {
      return readDB.get();
   }

   public static void removeThreadLocal() {
      readDB.remove();
   }

   public static boolean isMultiDataSourceEnabled() {
      return isEnabled;
   }

   public static void enableMWSR() {
      isEnabled = true;
   }

   public static void disableMWSR() {
      isEnabled = false;
   }

   public static void setDefaultDB(String defaultDatabase) {
      if (PersistenceInitializer.getDatabases().contains(defaultDatabase)) {
         readIndex = PersistenceInitializer.getDatabases().indexOf(defaultDatabase);
      } else {
         OUT.log(Level.SEVERE, defaultDatabase + " is not configured");
      }
   }

   public static String getDefaultDB() {
      return PersistenceInitializer.getDatabases().get(readDB.get());
   }
}
