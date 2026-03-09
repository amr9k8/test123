package com.zoho.mickey.db.adapter;

import com.adventnet.db.adapter.DBCrashHandler;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.exception.DataBaseException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FailOverDBCrashHandler implements DBCrashHandler {
   public static final Logger LOGGER = Logger.getLogger(DBCrashHandler.class.getName());

   @Override
   public void preHandleForSystemHalt() {
   }

   @Override
   public boolean isDBConnectionRestored() {
      if (!DBCrashHandler.super.isDBConnectionRestored()) {
         return false;
      } else if (!PersistenceInitializer.getConfigurationValue("DBName").equals("mssql")) {
         return true;
      } else {
         try (Connection connection = RelationalAPI.getInstance().getConnection()) {
            RelationalAPI.getInstance().getDBAdapter().prepareDatabase(connection);
            return true;
         } catch (DataBaseException | SQLException var15) {
            LOGGER.log(Level.WARNING, "Exception occurred during database setup :: ", (Throwable)var15);
            return false;
         }
      }
   }
}
