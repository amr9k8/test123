package com.adventnet.db.adapter;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public interface DBCrashHandler {
   Logger LOGGER = Logger.getLogger(DBCrashHandler.class.getName());
   Properties DB_CONNECTION_PROPS = PersistenceInitializer.getProps("DBConnectionProps");
   int DB_CONNECTION_RETRY_COUNT = DB_CONNECTION_PROPS != null ? Integer.parseInt(DB_CONNECTION_PROPS.getProperty("DBConnectionRetryCount", "2")) : 2;
   int DB_CONNECTION_RETRY_INTERVAL = DB_CONNECTION_PROPS != null ? Integer.parseInt(DB_CONNECTION_PROPS.getProperty("DBConnectionRetryInterval", "5")) : 5;

   void preHandleForSystemHalt();

   default boolean isDBConnectionRestored() {
      for (int i = 0; i < DB_CONNECTION_RETRY_COUNT; i++) {
         try {
            Long startTime = System.currentTimeMillis();
            Thread.sleep(TimeUnit.SECONDS.toMillis(DB_CONNECTION_RETRY_INTERVAL));
            Long var3 = System.currentTimeMillis();
         } catch (InterruptedException var16) {
            LOGGER.log(Level.INFO, "Exception : {0}", var16.getMessage());
         }

         try (Connection connection = RelationalAPI.getInstance().getConnection()) {
            if (RelationalAPI.getInstance().getDBAdapter().isActive(connection)) {
               return true;
            }
         } catch (SQLException var19) {
            LOGGER.log(Level.WARNING, "Exception occurred while retrying DB connection :: ", (Throwable)var19);
         }
      }

      return false;
   }
}
