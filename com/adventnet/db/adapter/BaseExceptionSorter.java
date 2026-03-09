package com.adventnet.db.adapter;

import com.adventnet.db.api.RelationalAPI;
import com.zoho.conf.Configuration;
import com.zoho.cp.ExceptionSorter;
import java.io.Serializable;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BaseExceptionSorter implements ExceptionSorter, Serializable {
   private static HashSet<String> sqlStates = new HashSet<>();
   private static Logger logger = Logger.getLogger(BaseExceptionSorter.class.getName());

   public boolean isDBAlive(SQLException e) {
      String ss = e.getSQLState();
      logger.log(Level.SEVERE, "SQLState :: [{0}], Error Code:: [{1}]", new Object[]{ss, e.getErrorCode()});
      boolean returnValue = ss != null ? !sqlStates.contains(ss.toUpperCase(Locale.US)) : true;
      logger.log(Level.SEVERE, "Returning [{0}] from isDBAlive method", returnValue);
      return returnValue;
   }

   public boolean isExceptionFatal(SQLException e) {
      if (!this.isDBAlive(e)) {
         logger.log(Level.SEVERE, "Going to Halt the JVM");
         RelationalAPI.getInstance().logAndHalt(Configuration.getInteger("check.dbcrash.delay", 0));
         return true;
      } else {
         return false;
      }
   }

   public void checkAndSetFatality(SQLException sqlException) {
   }

   static {
      sqlStates.add("08S01");
      sqlStates.add("08000");
      sqlStates.add("08001");
      sqlStates.add("08002");
      sqlStates.add("08003");
      sqlStates.add("08004");
      sqlStates.add("08007");
      sqlStates.add("08900");
   }
}
