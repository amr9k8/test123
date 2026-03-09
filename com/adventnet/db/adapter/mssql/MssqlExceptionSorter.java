package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.BaseExceptionSorter;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlExceptionSorter extends BaseExceptionSorter {
   private static Logger logger = Logger.getLogger(MssqlExceptionSorter.class.getName());

   @Override
   public boolean isDBAlive(SQLException e) {
      String sqlState = e.getSQLState();
      boolean returnValue = e.getErrorCode() == 0 && ("08S01".equalsIgnoreCase(sqlState) || "HY010".equalsIgnoreCase(sqlState));
      logger.log(Level.SEVERE, "Returning [{0}] from isDBAlive method", !returnValue);
      return !returnValue && super.isDBAlive(e);
   }
}
