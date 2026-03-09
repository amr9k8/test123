package com.manageengine.adssp.server.license;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LicenseComponentUpdateTask implements Task {
   private static Logger logger = Logger.getLogger(LicenseComponentUpdateTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      logger.log(Level.INFO, "Executing the LicenseComponentUpdateTask Scheduler Task.....");

      try {
         Long scheduleId = taskContext.getScheduleID();
         Long instanceId = taskContext.getID();
         Row defTaskInputIter = taskContext.getTaskInputDO().getFirstRow("Task_Input");
         Criteria criteria = new Criteria(Column.getColumn("Default_Task_Input", "INSTANCE_ID"), defTaskInputIter.get("INSTANCE_ID"), 0);
         DataObject dataObject = DBUtil.getPersistence().get("Default_Task_Input", criteria);
         Boolean isDataImportTask = false;
         if (!dataObject.isEmpty()) {
            Row defTaskInputRow = dataObject.getFirstRow("Default_Task_Input");
            isDataImportTask = defTaskInputRow.get("VARIABLE_VALUE").toString().equals("DATA_IMPORT_TASK");
         }

         Double newVersionNumber = LicenseManager.getInstance().getLicenseProductVersion(null);
         if (isDataImportTask) {
            LicenseUtil.checkAndImportDataFromAAALogin();
         } else if (newVersionNumber >= 6.0) {
            LicenseUtil.updateUserActiveStatus();
         }

         this.removeDefInputTask(instanceId);
         logger.log(Level.INFO, "Executing the LicenseComponentUpdateTask Scheduler Task..... id -" + scheduleId);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error while executing LicenseComponentUpdateTask", (Throwable)var9);
         throw new TaskExecutionException();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   public void removeDefInputTask(Long instanceId) {
      Criteria delCrit = new Criteria(Column.getColumn("Default_Task_Input", "INSTANCE_ID"), instanceId, 0);
      delCrit = delCrit.and(new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "LICENSE_TASK_TO_BE_EXECUTED", 0));

      try {
         DBUtil.getPersistence().delete(delCrit);
      } catch (DataAccessException var4) {
         var4.printStackTrace();
      }

      logger.log(Level.INFO, "Finished CleanUp of Databases.....");
   }
}
