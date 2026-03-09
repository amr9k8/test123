package com.zoho.mickey.cp;

import com.adventnet.ds.DSUtil;
import com.zoho.cp.SQLExceptionHandler;
import java.sql.SQLException;

public class BaseSQLExceptionHandler implements SQLExceptionHandler {
   public void handleSQLException(SQLException sqlException) {
   }

   public void onConnectException(SQLException sqlException) {
      String message = sqlException.getMessage();
      if (message != null && message.contains("No ManagedConnections")) {
         DSUtil.dumpInUseConnections();
      }
   }
}
