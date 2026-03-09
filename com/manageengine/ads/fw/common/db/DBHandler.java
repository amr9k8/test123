package com.manageengine.ads.fw.common.db;

import com.adventnet.customview.CustomViewManager;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBHandler {
   private static final DBAdapter DB_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(DBHandler.class.getName());

   public static Persistence getPersistenceObject(boolean... flags) {
      return DB_ADAPTER.getPersistenceObject(flags);
   }

   public static Persistence getPersistence(String... params) {
      return DB_ADAPTER.getPersistence(params);
   }

   public static Persistence getPersistenceLiteObject(String... params) {
      return DB_ADAPTER.getPersistenceLiteObject(params);
   }

   public static CustomViewManager getCustomViewManager(String... params) {
      return DB_ADAPTER.getCustomViewManager(params);
   }

   public static ReadOnlyPersistence getCachedReadPersistence(String... params) {
      return DB_ADAPTER.getCachedReadPersistence(params);
   }

   public static Persistence getCachedWritePersistence(String... params) {
      return DB_ADAPTER.getCachedWritePersistence(params);
   }

   public static RelationalAPI getRelationalAPI(String... params) {
      return DB_ADAPTER.getRelationalApi(params);
   }

   static {
      DBAdapter dbAdapter = null;

      try {
         dbAdapter = ObjectFactory.getInstance().getDBAdapter();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while loading DBAdapter", (Throwable)var5);
      } finally {
         DB_ADAPTER = dbAdapter;
      }
   }
}
