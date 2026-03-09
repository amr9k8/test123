package com.manageengine.ads.fw.dbsync;

import com.adventnet.mfw.message.MessageFilter;
import com.adventnet.persistence.OperationInfo;
import java.util.List;
import java.util.logging.Logger;

public class DBSyncFilter implements MessageFilter {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private List<String> publicationTables;

   public DBSyncFilter() {
      this.loadPublicationTables();
   }

   public boolean matches(Object object) {
      boolean result = false;
      OperationInfo incomingOI = (OperationInfo)object;

      for (String tableName : incomingOI.getOrigTableNames() != null ? incomingOI.getOrigTableNames() : incomingOI.getTableNames()) {
         if (this.publicationTables != null && this.publicationTables.contains(tableName)) {
            return true;
         }
      }

      return result;
   }

   private void loadPublicationTables() {
      this.publicationTables = DBSyncModulesContainer.getPublicationTables();
   }
}
