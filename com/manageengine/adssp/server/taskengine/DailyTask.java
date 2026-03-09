package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.audit.AuditOperation;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DailyTask implements Task {
   private static Logger logger = Logger.getLogger(DailyTask.class.getName());
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         reportLogger.log(Level.INFO, "Daily task scheduler Starting............");
         this.checkAndRotateAuditTable();
         reportLogger.log(Level.INFO, "Daily task scheduler Ending............");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in DailyTask.executeTask method ::" + var3.getMessage(), (Throwable)var3);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "DailyTask";
   }

   private void checkAndRotateAuditTable() {
      try {
         for (AuditOperation.AUDIT_TABLES auditTable : AuditOperation.AUDIT_TABLES.values()) {
            AuditOperation.getInstance(auditTable.getName()).checkAndRotateTable();
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in checkAndRotateAuditTable method :: " + var5.getMessage(), (Throwable)var5);
      }
   }
}
