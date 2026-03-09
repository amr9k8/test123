package com.zoho.me.security.alert.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import java.sql.Timestamp;
import java.util.List;
import java.util.logging.Logger;

public class CreateSchedule {
   private static Logger logger = Logger.getLogger(CreateSchedule.class.getName());

   public void createDailySchedule(String schName, String schClass, String unitOfTime, int timePeriod, long nextExeTime, boolean scheduleTask) {
      try {
         Persistence pers = (Persistence)BeanUtil.lookup("Persistence");
         Criteria cri = new Criteria(new Column("TaskEngine_Task", "CLASS_NAME"), schClass, 0);
         DataObject checkObj = pers.get("TaskEngine_Task", cri);
         if (checkObj != null && checkObj.size("TaskEngine_Task") > 0) {
            logger.info("Schedule already there " + schClass);
         } else {
            DataObject data = pers.constructDataObject();
            Row taskengineRow = new Row("TaskEngine_Task");
            taskengineRow.set(2, schName);
            taskengineRow.set(3, schClass);
            Row scheduleRow = new Row("Schedule");
            scheduleRow.set(2, schName);
            Row scheduledTaskRow = new Row("Scheduled_Task");
            scheduledTaskRow.set(1, scheduleRow.get(1));
            scheduledTaskRow.set(2, taskengineRow.get(1));
            scheduledTaskRow.set("TRANSACTION_TIME", new Integer(-1));
            Row periodicRow = new Row("Periodic");
            periodicRow.set(1, scheduleRow.get(1));
            periodicRow.set("TIME_PERIOD", new Long(timePeriod));
            periodicRow.set("UNIT_OF_TIME", unitOfTime);
            data.addRow(taskengineRow);
            data.addRow(scheduleRow);
            data.addRow(periodicRow);
            data.addRow(scheduledTaskRow);
            pers.add(data);
            if (scheduleTask) {
               this.scheduleTask(schName, nextExeTime);
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   public void scheduleTask(String schName, long nextExeTime) {
      try {
         Persistence pers = (Persistence)BeanUtil.lookup("Persistence");
         Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
         List list = s.getAllTaskInput(schName, schName);
         if (list.size() <= 0) {
            DataObject taskInputDO = pers.constructDataObject();
            Long timeLimit = new Long(nextExeTime);
            Row taskInputRow = new Row("Task_Input");
            taskInputRow.set("SCHEDULE_TIME", new Timestamp(timeLimit));
            taskInputDO.addRow(taskInputRow);
            s.scheduleTask(schName, schName, taskInputDO);
         } else {
            logger.info("Al ready scheduled ");
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }
}
