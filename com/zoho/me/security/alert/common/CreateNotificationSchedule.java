package com.zoho.me.security.alert.common;

import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import java.sql.Timestamp;

public class CreateNotificationSchedule {
   public static void addScheduler() {
      try {
         Persistence pers = (Persistence)BeanUtil.lookup("Persistence");
         DataObject data = pers.constructDataObject();
         Row taskengineRow = new Row("TaskEngine_Task");
         taskengineRow.set(2, "Security Notification Scheduler");
         taskengineRow.set(3, "com.zoho.me.security.alert.common.NotificationSchedule");
         Row scheduleRow = new Row("Schedule");
         scheduleRow.set(2, "Security Notification Scheduler");
         Row scheduledTaskRow = new Row("Scheduled_Task");
         scheduledTaskRow.set(1, scheduleRow.get(1));
         scheduledTaskRow.set(2, taskengineRow.get(1));
         scheduledTaskRow.set("TRANSACTION_TIME", new Integer(-1));
         Row periodicRow = new Row("Periodic");
         periodicRow.set(1, scheduleRow.get(1));
         periodicRow.set("TIME_PERIOD", new Long(24L));
         periodicRow.set("UNIT_OF_TIME", "Hours");
         data.addRow(taskengineRow);
         data.addRow(scheduleRow);
         data.addRow(periodicRow);
         data.addRow(scheduledTaskRow);
         pers.add(data);
         Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
         DataObject taskInputDO = pers.constructDataObject();
         Long timeLimit = new Long(System.currentTimeMillis() + 86400000L);
         Row taskInputRow = new Row("Task_Input");
         taskInputRow.set("SCHEDULE_TIME", new Timestamp(timeLimit));
         taskInputDO.addRow(taskInputRow);
         s.scheduleTask("Security Notification Scheduler", "Security Notification Scheduler", taskInputDO);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }
}
