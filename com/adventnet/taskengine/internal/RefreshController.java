package com.adventnet.taskengine.internal;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.Function.ReservedParameter;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.zoho.conf.Configuration;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.Map;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RefreshController extends TimerTask {
   private static Logger logger = Logger.getLogger(RefreshController.class.getName());
   protected static int REFRESH_TIMELIMIT = 900000;
   private static boolean isScheduleSkipped = false;

   @Override
   public void run() {
      try {
         logger.log(Level.FINE, "RefreshController thread Started");
         this.refresh();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception from  RefreshController :", (Throwable)var2);
      }
   }

   public void refresh() throws Exception {
      if (!isScheduleSkipped) {
         PersistenceUtil.updateSkipSchedules();
         isScheduleSkipped = true;
         logger.fine("ScheduleSkipped ");
         PersistenceUtil.updateStartedReminders();
         logger.fine("RemindersUpdated ");
      }

      Connection conn = null;
      DataSet ds = null;

      try {
         RelationalAPI relAPI = RelationalAPI.getInstance();
         conn = relAPI.getConnection();
         String dbName = PersistenceInitializer.getConfigurationValue("DBName");
         if (dbName.equalsIgnoreCase("mssql")) {
            relAPI.execute(conn, "SET DATEFORMAT ymd");
            logger.fine("Dateformat has been changed to ymd");
         }

         ds = relAPI.executeQuery(this.getQuery(), conn);

         while (ds.next()) {
            Long instanceID = ds.getAsLong("INSTANCE_ID");
            Long scheduleTime = ds.getAsTimestamp("SCHEDULE_TIME").getTime();
            int remindBefore = (Integer)ds.getValue("REMIND_BEFORE");
            boolean isReminderEnabled = remindBefore > 0;
            int lastReminderStatus = (Integer)ds.getValue("LAST_REMINDER_STATUS");
            int maxReminderCount = (Integer)ds.getValue("MAX_REMINDER_COUNT");
            int remindedCount = (Integer)ds.getValue("REMINDED_COUNT");
            int executeWithIn = (Integer)ds.getValue("EXECUTE_WITHIN");
            if (isReminderEnabled && executeWithIn > 0 && maxReminderCount > 0) {
               logger.log(
                  Level.WARNING,
                  "Either maximum reminder count or remind with in specific time shoule be set, but not both. Hence ignoring the schedule having instance ID : {0}",
                  instanceID
               );
            } else {
               long actualScheduleTime = -1L;
               if (ds.getAsTimestamp("ACTUAL_SCHEDULED_TIME") != null) {
                  actualScheduleTime = Long.valueOf(ds.getAsTimestamp("ACTUAL_SCHEDULED_TIME").getTime());
               }

               Map batchMap = TaskEngineService.updateController.getMap();
               Long timeInBatchMap = (Long)batchMap.get(instanceID);
               Long poolID = ds.getAsLong("POOL_ID");
               String poolname = PersistenceUtil.getPoolName(poolID);
               Long reqTime = timeInBatchMap == null ? scheduleTime : timeInBatchMap;
               logger.log(
                  Level.FINE,
                  "Reminder Enabled : {0} for instance ID : {1} having schedule time : {2}",
                  new Object[]{isReminderEnabled, instanceID, new Timestamp(reqTime)}
               );
               if (reqTime != -1L) {
                  TaskContext ctx = null;
                  if (instanceID != null) {
                     ctx = new TaskContext(instanceID);
                     if (Configuration.getBoolean("save.retry.state", "false")) {
                        ctx.getTaskInputDO();
                     }
                  } else {
                     ctx = new TaskContext();
                  }

                  ctx.setReminder(isReminderEnabled);
                  ctx.setRemindBefore(remindBefore);
                  ctx.setRemindStatus(lastReminderStatus);
                  if (maxReminderCount > 0) {
                     ctx.setAlreadyRemindedCount(remindedCount);
                     ctx.setMaxReminderLimit(maxReminderCount);
                  }

                  if (executeWithIn > 0L) {
                     ctx.setExecuteWithinTime(executeWithIn);
                  }

                  if (actualScheduleTime != -1L) {
                     ctx.setConfiguredScheduleTime(actualScheduleTime);
                  }

                  if (isReminderEnabled && (!isReminderEnabled || lastReminderStatus != 3)) {
                     if (isReminderEnabled && (lastReminderStatus == -1 || lastReminderStatus == 2)) {
                        reqTime = reqTime - TaskEngineService.getTimeInMillis(remindBefore);
                        TimeMap timeMap = TimeMap.getInstance(poolname);
                        timeMap.addToTimeMap(instanceID, reqTime, ctx);
                        logger.log(
                           Level.INFO,
                           "Added reminder task to TimeMap with InstanceId: {0} having reminder time : {1} ",
                           new Object[]{instanceID, new Timestamp(reqTime)}
                        );
                     }
                  } else {
                     TimeMap timeMap = TimeMap.getInstance(poolname);
                     timeMap.addToTimeMap(instanceID, reqTime, ctx);
                     logger.log(Level.INFO, "Added task to TimeMap, InstanceId: {0}", instanceID);
                  }
               }
            }
         }
      } finally {
         if (ds != null) {
            ds.close();
         }

         if (conn != null) {
            conn.close();
         }
      }
   }

   public static Criteria getCriteria(String table, String column, Object value, int comparator, Criteria andCriteria) {
      Column newColumn = Column.getColumn(table, column);
      Criteria criteria = new Criteria(newColumn, value, comparator);
      return andCriteria == null ? criteria : andCriteria.and(criteria);
   }

   private SelectQuery getQuery() throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("Task_Input"));
      String[] relation = new String[]{"SCHEDULE_ID", "TASK_ID"};
      Join join = new Join("Task_Input", "Scheduled_Task", relation, relation, 2);
      sq.addJoin(join);
      Column instanceIDCol = Column.getColumn("Task_Input", "INSTANCE_ID");
      sq.addSelectColumn(instanceIDCol);
      Column schTimeCol = Column.getColumn("Task_Input", "SCHEDULE_TIME");
      sq.addSelectColumn(schTimeCol);
      Column poolIdCol = Column.getColumn("Task_Input", "POOL_ID");
      sq.addSelectColumn(poolIdCol);
      Column remindCol = Column.getColumn("Scheduled_Task", "REMIND_BEFORE");
      sq.addSelectColumn(remindCol);
      Column maxReminderCol = Column.getColumn("Scheduled_Task", "MAX_REMINDER_COUNT");
      sq.addSelectColumn(maxReminderCol);
      Column remindedCol = Column.getColumn("Scheduled_Task", "REMINDED_COUNT");
      sq.addSelectColumn(remindedCol);
      Column executeWithinCol = Column.getColumn("Scheduled_Task", "EXECUTE_WITHIN");
      sq.addSelectColumn(executeWithinCol);
      Column remindStatusCol = Column.getColumn("Task_Input", "LAST_REMINDER_STATUS");
      sq.addSelectColumn(remindStatusCol);
      Column actualSchTimeCol = Column.getColumn("Task_Input", "ACTUAL_SCHEDULED_TIME");
      sq.addSelectColumn(actualSchTimeCol);
      Integer status = 3;
      Long timeLimit = System.currentTimeMillis() + REFRESH_TIMELIMIT;
      Column reminderAdditionOnRightHandSide = Column.createFunction(
         "ADDDATE", new Object[]{new Timestamp(timeLimit).toString(), Column.getColumn("Scheduled_Task", "REMIND_BEFORE"), new ReservedParameter("minute")}
      );
      reminderAdditionOnRightHandSide.setDataType("CHAR");
      CaseExpression ce = new CaseExpression("REMINDER");
      ce.addWhen(
         new Criteria(Column.getColumn("Scheduled_Task", "REMIND_BEFORE"), 0, 0)
            .or(new Criteria(Column.getColumn("Scheduled_Task", "REMIND_BEFORE"), 0, 7))
            .or(
               new Criteria(Column.getColumn("Scheduled_Task", "REMIND_BEFORE"), 0, 5)
                  .and(new Criteria(Column.getColumn("Task_Input", "LAST_REMINDER_STATUS"), 3, 0))
            ),
         new Timestamp(timeLimit).toString()
      );
      ce.elseVal(reminderAdditionOnRightHandSide);
      Criteria criteria = null;
      criteria = new Criteria(Column.getColumn("Task_Input", "ADMIN_STATUS"), status, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("Scheduled_Task", "ADMIN_STATUS"), status, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("Task_Input", "SCHEDULE_TIME"), null, 1));
      criteria = criteria.and(new Criteria(Column.getColumn("Task_Input", "SCHEDULE_TIME"), ce, 7));
      sq.setCriteria(criteria);
      logger.log(Level.FINE, "Query : {0}", RelationalAPI.getInstance().getSelectSQL(sq));
      return sq;
   }
}
