package com.manageengine.ads.fw.onpremise.scheduler.config;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map.Entry;

public abstract class BaseScheduleImpl implements Schedule {
   private String className = null;
   protected Row scheduleRow = null;
   protected DataObject scheduleDobj = null;
   protected DataObject depedntDO = null;
   protected Date initialScheduleTime = null;
   private boolean isExecuteImediately = false;
   private boolean skipMissedSchedule = false;
   private BaseScheduleImpl.UnitofTime unitsOfTime = null;
   private static final String HARDCODED_CALENDAR_DATEFORMAT = "yyyy-MM-dd HH:mm:ss";
   public static final SimpleDateFormat DATEFORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

   public BaseScheduleImpl(String scheduleName, String className, String scheduleDescription) {
      this.className = className;
      this.scheduleRow = new Row("Schedule");
      this.scheduleRow.set("SCHEDULE_NAME", scheduleName);
      this.scheduleRow.set("DESCRIPTION", scheduleDescription);
   }

   @Override
   public String getScheduleExecutor() {
      return this.className;
   }

   @Override
   public void addDependentDO(DataObject dobj) {
      this.depedntDO = dobj;
   }

   @Override
   public DataObject createSchedule() throws DataAccessException, BaseStatusCode {
      if (this.scheduleDobj == null) {
         this.getDataObject();
      }

      try {
         SchedulerUtil.getScheduler().updateSchedule(this.scheduleDobj);
         return this.scheduleDobj;
      } catch (DataAccessException var2) {
         throw var2;
      } catch (Exception var3) {
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   @Override
   public DataObject getDataObject() throws DataAccessException, BaseStatusCode {
      if (this.scheduleDobj != null) {
         return this.scheduleDobj;
      } else {
         this.scheduleDobj = CommonUtil.getPersistence().constructDataObject();
         this.scheduleDobj.addRow(this.scheduleRow);
         Row taskengineRow = new Row("TaskEngine_Task");
         taskengineRow.set("TASK_NAME", this.scheduleRow.get("SCHEDULE_NAME"));
         taskengineRow.set("CLASS_NAME", this.getScheduleExecutor());
         this.scheduleDobj.addRow(taskengineRow);
         Row row = new Row("Scheduled_Task");
         row.set("SCHEDULE_ID", this.scheduleRow.get("SCHEDULE_ID"));
         row.set("TASK_ID", taskengineRow.get("TASK_ID"));
         row.set("SKIP_MISSED_SCHEDULE", this.isSkipMissedSchedule());
         row.set("SCHEDULE_MODE", 1);
         this.scheduleDobj.addRow(row);
         row = new Row("Task_Input");
         row.set("SCHEDULE_ID", this.scheduleRow.get("SCHEDULE_ID"));
         row.set("SCHEDULE_TIME", DATEFORMAT.format(this.getInitialScheduleTime()));
         row.set("TASK_ID", taskengineRow.get("TASK_ID"));
         this.scheduleDobj.addRow(row);
         this.scheduleDobj.addRow(this.getConfigRow());
         if (this.depedntDO != null) {
            this.scheduleDobj.append(this.depedntDO);
         }

         return this.scheduleDobj;
      }
   }

   public boolean isExecuteImediately() {
      return this.isExecuteImediately;
   }

   public void setExecuteImediately(boolean isExecuteImediately) {
      this.isExecuteImediately = isExecuteImediately;
   }

   @Override
   public Object getScheduleId() {
      return this.scheduleRow.get("SCHEDULE_ID");
   }

   public void setInitialScheduleTime(Date date) {
      this.initialScheduleTime = date;
   }

   public Date getInitialScheduleTime() {
      return this.initialScheduleTime == null ? new Date() : this.initialScheduleTime;
   }

   public void setDefaultTaskInput(HashMap<String, String> variables) throws DataAccessException, BaseStatusCode {
      if (this.scheduleDobj != null && !variables.isEmpty()) {
         DataObject dobj = CommonUtil.getPersistence().constructDataObject();
         Long instanceId = Long.parseLong(this.scheduleDobj.getFirstRow("Task_Input").get("INSTANCE_ID").toString());

         for (Entry<String, String> mapEntry : variables.entrySet()) {
            Row row = new Row("Default_Task_Input");
            row.set("INSTANCE_ID", instanceId);
            row.set("VARIABLE_NAME", mapEntry.getKey());
            row.set("VARIABLE_VALUE", mapEntry.getValue());
            dobj.addRow(row);
         }

         CommonUtil.getPersistence().add(dobj);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public BaseScheduleImpl.UnitofTime getUnitsOfTime() {
      return this.unitsOfTime;
   }

   public void setUnitsOfTime(BaseScheduleImpl.UnitofTime unitsOfTime) {
      this.unitsOfTime = unitsOfTime;
   }

   public boolean isSkipMissedSchedule() {
      return this.skipMissedSchedule;
   }

   public void setSkipMissedSchedule(boolean skipMissedSchedule) {
      this.skipMissedSchedule = skipMissedSchedule;
   }

   public static enum UnitofTime {
      HOURS("Hours"),
      MINUTES("Minutes"),
      SECONDS("Seconds");

      String condn = null;

      private UnitofTime(String type) {
         this.condn = type;
      }

      public String getCondnString() {
         return this.condn;
      }
   }
}
