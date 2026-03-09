package com.zoho.mickey.db;

import com.zoho.mickey.cp.BaseSQLExceptionHandler;
import com.zoho.mickey.server.DefaultServerInfoDump;
import com.zoho.mickey.server.ServerInfoDump;
import java.sql.SQLException;
import java.util.logging.Logger;

public class DefaultConnectExceptionHandler extends BaseSQLExceptionHandler {
   protected static final Logger LOGGER = Logger.getLogger(DefaultConnectExceptionHandler.class.getName());
   protected ServerInfoDump infoDump = new DefaultServerInfoDump();

   public void onConnectException(SQLException sqlException) {
      String message = sqlException.getMessage();
      if (message != null && message.contains("No ManagedConnections")) {
         this.operationForNoManagedConnection();
      }
   }

   protected synchronized void operationForNoManagedConnection() {
      this.dumpInfo();
   }

   protected void dumpInfo() {
      LOGGER.info("Dumping info");
      this.infoDump.dump(new String[0]);
   }
}
