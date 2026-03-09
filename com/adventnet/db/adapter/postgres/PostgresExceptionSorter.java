package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.BaseExceptionSorter;
import java.io.Serializable;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PostgresExceptionSorter extends BaseExceptionSorter implements Serializable {
   private static Logger logger = Logger.getLogger(PostgresExceptionSorter.class.getName());

   @Override
   public boolean isDBAlive(SQLException e) {
      int eCode = e.getErrorCode();
      String eState = e.getSQLState();
      boolean retValue = 0 == eCode && ("57P01".equalsIgnoreCase(eState) || "57P02".equalsIgnoreCase(eState) || "08006".equals(eState));
      logger.log(Level.SEVERE, "Returning [{0}] from isDBAlive method ErrorCode: {1} SqlState: {2}", new Object[]{!retValue, eCode, eState});
      return !retValue && super.isDBAlive(e);
   }
}
