package com.adventnet.mfw.message;

import com.adventnet.persistence.OperationInfo;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DataObjectFilter implements MessageFilter {
   private static final Logger LOGGER = Logger.getLogger(DataObjectFilter.class.getName());
   List tableNames = null;
   int operationType = -1;
   String dataSource = null;

   public void setTableList(List tbNames) {
      this.tableNames = tbNames;
   }

   public void setOperationType(int oType) {
      this.operationType = oType;
   }

   public void setDSName(String dsName) {
      this.dataSource = dsName;
   }

   @Override
   public boolean matches(Object obj) {
      LOGGER.log(Level.FINEST, "Object in DataObjectFilter.matches :: {0}", obj);

      try {
         OperationInfo incomingOI = (OperationInfo)obj;
         if (this.operationType != -1 && this.operationType != incomingOI.getOperation()) {
            if (incomingOI.getOperation() == 1 && this.operationType != 4 && this.operationType != 5) {
               LOGGER.log(Level.FINEST, "operationType doesnot match");
               return false;
            }

            if (incomingOI.getOperation() == 2 && this.operationType != 4 && this.operationType != 6) {
               LOGGER.log(Level.FINEST, "operationType doesnot match");
               return false;
            }

            if (incomingOI.getOperation() == 3 && this.operationType != 5 && this.operationType != 6) {
               LOGGER.log(Level.FINEST, "operationType doesnot match");
               return false;
            }
         }

         if (this.dataSource != null && this.dataSource.equalsIgnoreCase(incomingOI.getDSName())) {
            LOGGER.log(Level.FINEST, "dataSource doesnot match");
            return false;
         } else {
            return this.isTableNameMatches(this.tableNames, incomingOI.getTableNames());
         }
      } catch (Exception var3) {
         throw new RuntimeException("Exception thrown while checking the filter.matches for the Object :: " + obj, var3);
      }
   }

   protected boolean isTableNameMatches(List<String> tableNames, List<String> incomingTableNames) {
      if (tableNames == null) {
         return true;
      } else {
         for (int i = 0; i < tableNames.size(); i++) {
            if (incomingTableNames.contains(tableNames.get(i))) {
               return true;
            }
         }

         LOGGER.log(Level.FINEST, "dataObject doesnot match");
         return false;
      }
   }
}
