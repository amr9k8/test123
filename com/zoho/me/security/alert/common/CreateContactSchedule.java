package com.zoho.me.security.alert.common;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.PersistenceUtil;

public class CreateContactSchedule {
   public static void addScheduler(int firstExeHour, String schClass) {
      try {
         DataObject dobject = DataAccess.constructDataObject();
         Row schedRow = new Row("Schedule");
         schedRow.set("SCHEDULE_NAME", "SecurityAlertContactCollection");
         schedRow.set("DESCRIPTION", "To recollect contact for security advisory mailers ");
         Row perRow = new Row("Periodic");
         perRow.set("SCHEDULE_ID", schedRow.get("SCHEDULE_ID"));
         perRow.set("TIME_PERIOD", new Long(24L));
         perRow.set("UNIT_OF_TIME", "Hours");
         dobject.addRow(schedRow);
         dobject.addRow(perRow);
         Row taskEngineRow = new Row("TaskEngine_Task");
         taskEngineRow.set("TASK_NAME", "SecurityAlertContactCollection");
         taskEngineRow.set("CLASS_NAME", schClass);
         dobject.addRow(taskEngineRow);
         Row scheduleTaskRow = new Row("Scheduled_Task");
         scheduleTaskRow.set("SCHEDULE_ID", schedRow.get("SCHEDULE_ID"));
         scheduleTaskRow.set("TASK_ID", taskEngineRow.get("TASK_ID"));
         scheduleTaskRow.set("TRANSACTION_TIME", new Integer(-1));
         dobject.addRow(scheduleTaskRow);
         Row taskInputRow = new Row("Task_Input");
         taskInputRow.set("SCHEDULE_ID", scheduleTaskRow.get("SCHEDULE_ID"));
         taskInputRow.set("TASK_ID", scheduleTaskRow.get("TASK_ID"));
         dobject.addRow(taskInputRow);
         PersistenceUtil.addSchedule(dobject);
         Util.putScheduleInRetry((Long)taskEngineRow.get("TASK_ID"), firstExeHour);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }
}
