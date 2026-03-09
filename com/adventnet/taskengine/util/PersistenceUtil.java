package com.adventnet.taskengine.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.internal.RefreshController;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.TransactionManager;

public class PersistenceUtil {
   private static Logger out = Logger.getLogger(PersistenceUtil.class.getName());
   private static ReadOnlyPersistence cachedPersistence = null;
   private static TransactionManager transactionManager = null;
   private static Hashtable offsetTable = new Hashtable();
   private static Persistence persistence = null;
   private static Persistence purePersistenceLite = null;
   private static Persistence purePersistenceLiteNoTrans = null;
   private static Hashtable classReference = new Hashtable();
   private static Map<String, Long> poolNameVsID;
   private static Map<Long, String> poolIDVsName;
   private static Map<String, Integer> poolNameVsPoolSize;
   private static List<String> threadPoolNames;
   public static HashMap<String, ScheduledThreadPoolExecutor> poolNameVsExecutor;

   public static ReadOnlyPersistence getCachedPersistence() {
      return cachedPersistence;
   }

   public static Persistence getPersistence() {
      return persistence;
   }

   public static Persistence getPurePersistenceLite() {
      return purePersistenceLite;
   }

   public static Persistence getPurePersistenceLiteNoTrans() {
      return purePersistenceLiteNoTrans;
   }

   public static TransactionManager getTransactionManager() {
      return transactionManager;
   }

   public static int getTransactionTimeOut() {
      String timeOut = PersistenceInitializer.getConfigurationValue("TransactionTimeOut");
      return new Integer(timeOut);
   }

   public static void updateSkipSchedules() throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("Task_Input"));
      String[] relation = new String[]{"SCHEDULE_ID", "TASK_ID"};
      Join join = new Join("Task_Input", "Scheduled_Task", relation, relation, 2);
      sq.addJoin(join);
      Column selectCol = Column.getColumn("Task_Input", "*");
      sq.addSelectColumn(selectCol);
      Integer status = 3;
      Long timeLimit = System.currentTimeMillis();
      Criteria criteria = RefreshController.getCriteria("Task_Input", "ADMIN_STATUS", status, 0, null);
      criteria = RefreshController.getCriteria("Scheduled_Task", "ADMIN_STATUS", status, 0, criteria);
      criteria = RefreshController.getCriteria("Task_Input", "SCHEDULE_TIME", new Timestamp(timeLimit), 7, criteria);
      criteria = RefreshController.getCriteria("Task_Input", "SCHEDULE_TIME", null, 1, criteria);
      criteria = RefreshController.getCriteria("Scheduled_Task", "SKIP_MISSED_SCHEDULE", true, 0, criteria);
      sq.setCriteria(criteria);
      WritableDataObject taskInputs = (WritableDataObject)getCachedPersistence().get(sq);

      for (DataObject skipDO : taskInputs.getDataObjects()) {
         Row taskInputRow = skipDO.getFirstRow("Task_Input");
         Long scheduleID = (Long)taskInputRow.get("SCHEDULE_ID");
         Long taskID = (Long)taskInputRow.get("TASK_ID");
         DataObject schedule = getSchedule(scheduleID, true);
         DataObject scheduledTask = getScheduledTask(scheduleID, taskID);
         if (!scheduledTask.containsTable("Scheduled_Task")) {
            return;
         }

         Long scheduleTime = -1L;
         if (taskInputRow.get("SCHEDULE_TIME") != null && ((Timestamp)taskInputRow.get("SCHEDULE_TIME")).getTime() != 0L) {
            scheduleTime = ((Timestamp)taskInputRow.get("SCHEDULE_TIME")).getTime();
         }

         Long nextScheduleTime = null;
         nextScheduleTime = ScheduleUtil.calculateNextScheduleTime(schedule, scheduleTime, true);
         long nextSchTime = nextScheduleTime;
         DataObject clonedSkipDO = (DataObject)skipDO.clone();
         Row clonedTaskInputRow = clonedSkipDO.getRow("Task_Input", taskInputRow);
         if (nextSchTime != -1L) {
            clonedTaskInputRow.set("SCHEDULE_TIME", new Timestamp(nextSchTime));
            clonedTaskInputRow.set("ACTUAL_SCHEDULED_TIME", new Timestamp(nextSchTime));
         } else {
            clonedTaskInputRow.set("SCHEDULE_TIME", null);
            clonedTaskInputRow.set("ACTUAL_SCHEDULED_TIME", null);
         }

         clonedSkipDO.updateRow(clonedTaskInputRow);
         persistence.update(clonedSkipDO);
      }
   }

   public static Row getScheduledTask_RetryRow(Long scheduleID, Long taskID) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ScheduledTask_Retry", "SCHEDULE_ID"), scheduleID, 0);
      criteria = criteria.and(Column.getColumn("ScheduledTask_Retry", "TASK_ID"), taskID, 0);
      DataObject retryDO = cachedPersistence.get("ScheduledTask_Retry", criteria);
      return retryDO.getRow("ScheduledTask_Retry");
   }

   public static DataObject getSchedule(Long scheduleID, boolean deepFetch) throws Exception {
      Row schRow = new Row("Schedule");
      schRow.set(1, scheduleID);
      return cachedPersistence.getForPersonality("Schedule_Pers", schRow);
   }

   public static DataObject getSchedule(Long scheduleID) throws DataAccessException {
      Table tb = Table.getTable("Schedule");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Schedule", "*");
      query.addSelectColumn(cc);
      Column cc1 = Column.getColumn("Schedule", "SCHEDULE_ID");
      Criteria ct = new Criteria(cc1, scheduleID, 0);
      query.setCriteria(ct);
      return cachedPersistence.get(query);
   }

   public static DataObject getScheduledTaskFromCache(String scheduleName, String taskName) throws Exception {
      long scheduleID = getIDByNameForSchedule(scheduleName);
      long taskID = getIDByNameForTask(taskName);
      return getScheduledTaskFromCache(scheduleID, taskID);
   }

   public static DataObject getScheduledTaskFromCache(Long scheduleID, Long taskID) throws Exception {
      Table tb = Table.getTable("Scheduled_Task");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Scheduled_Task", "*");
      query.addSelectColumn(cc);
      Column schColumn = Column.getColumn("Scheduled_Task", "SCHEDULE_ID");
      Criteria ct = new Criteria(schColumn, scheduleID, 0);
      Column taskColumn = Column.getColumn("Scheduled_Task", "TASK_ID");
      Criteria ct1 = new Criteria(taskColumn, taskID, 0);
      Criteria ct2 = ct.and(ct1);
      query.setCriteria(ct2);
      return cachedPersistence.get(query);
   }

   public static DataObject getScheduledTask(long scheduleID, long taskID) throws DataAccessException {
      Table tb = Table.getTable("Scheduled_Task");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Scheduled_Task", "*");
      query.addSelectColumn(cc);
      Column schColumn = Column.getColumn("Scheduled_Task", "SCHEDULE_ID");
      Criteria ct = new Criteria(schColumn, scheduleID, 0);
      Column taskColumn = Column.getColumn("Scheduled_Task", "TASK_ID");
      Criteria ct1 = new Criteria(taskColumn, taskID, 0);
      Criteria ct2 = ct.and(ct1);
      query.setCriteria(ct2);
      return persistence.get(query);
   }

   public static String getNameByIDForSchedule(Long scheduleID) throws Exception {
      Table tb = Table.getTable("Schedule");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Schedule", "*");
      query.addSelectColumn(cc);
      Column c = Column.getColumn("Schedule", "SCHEDULE_ID");
      Criteria ct = new Criteria(c, scheduleID, 0);
      query.setCriteria(ct);
      DataObject bv = cachedPersistence.get(query);
      Row tempRow = bv.getRow("Schedule");
      return (String)tempRow.get("SCHEDULE_NAME");
   }

   public static Row getWorkingHoursByID(Long WorkingHoursID) throws Exception {
      Table tb = Table.getTable("Working_Hours");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Working_Hours", "*");
      query.addSelectColumn(cc);
      Column c = Column.getColumn("Working_Hours", "WORKING_HOURS_ID");
      Criteria ct = new Criteria(c, WorkingHoursID, 0);
      query.setCriteria(ct);
      DataObject bv = cachedPersistence.get(query);
      return bv.getRow("Working_Hours");
   }

   public static long getIDByNameForTask(String taskName) throws DataAccessException {
      Table tb = Table.getTable("TaskEngine_Task");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("TaskEngine_Task", "TASK_ID");
      query.addSelectColumn(cc);
      Column c = Column.getColumn("TaskEngine_Task", "TASK_NAME");
      Criteria ct = new Criteria(c, taskName, 0);
      query.setCriteria(ct);
      Long idLong = -1L;
      DataObject bv = cachedPersistence.get(query);
      Row tempRow = bv.getFirstRow("TaskEngine_Task");
      idLong = (Long)tempRow.get("TASK_ID");
      return idLong;
   }

   public static long getIDByNameForSchedule(String name) throws DataAccessException {
      Table tb = Table.getTable("Schedule");
      SelectQuery query = new SelectQueryImpl(tb);
      Column cc = Column.getColumn("Schedule", "SCHEDULE_ID");
      query.addSelectColumn(cc);
      Column c = Column.getColumn("Schedule", "SCHEDULE_NAME");
      Criteria ct = new Criteria(c, name, 0);
      query.setCriteria(ct);
      Long idLong = -1L;
      DataObject bv = cachedPersistence.get(query);
      Row tempRow = bv.getFirstRow("Schedule");
      idLong = (Long)tempRow.get("SCHEDULE_ID");
      return idLong;
   }

   public static DataObject checkAndAddScheduledTask(Long scheduleID, Long taskID, Integer rescheduleMode, Integer offset) throws Exception {
      return checkAndAddScheduledTask(scheduleID, taskID, rescheduleMode, offset, 0);
   }

   public static DataObject checkAndAddScheduledTask(Long scheduleID, Long taskID, Integer rescheduleMode, Integer offset, int transactionTime) throws Exception {
      DataObject scheduledTask = getScheduledTaskFromCache(scheduleID, taskID);
      if (!scheduledTask.containsTable("Scheduled_Task")) {
         scheduledTask = persistence.constructDataObject();
         Row scheduledTaskRow = new Row("Scheduled_Task");
         scheduledTaskRow.set("SCHEDULE_ID", scheduleID);
         scheduledTaskRow.set("TASK_ID", taskID);
         scheduledTaskRow.set("SCHEDULE_MODE", rescheduleMode);
         scheduledTaskRow.set("OFFSET_MS", offset);
         scheduledTaskRow.set("TRANSACTION_TIME", transactionTime);
         scheduledTask.addRow(scheduledTaskRow);
         scheduledTask = persistence.add(scheduledTask);
      } else {
         Row scheduledTaskRow = scheduledTask.getRow("Scheduled_Task");
         int actualRescheduleModule = (Integer)scheduledTaskRow.get(4);
         int actualOffset = (Integer)scheduledTaskRow.get(3);
         int actualTransTime = (Integer)scheduledTaskRow.get(7);
         if (actualRescheduleModule != rescheduleMode || actualOffset != offset || actualTransTime != transactionTime) {
            DataObject clonedScheduledTaskDO = (DataObject)scheduledTask.clone();
            Row clonedScheduledTaskRow = (Row)scheduledTaskRow.clone();
            clonedScheduledTaskRow.set("SCHEDULE_MODE", rescheduleMode);
            clonedScheduledTaskRow.set("OFFSET_MS", offset);
            clonedScheduledTaskRow.set("TRANSACTION_TIME", transactionTime);
            clonedScheduledTaskDO.updateRow(clonedScheduledTaskRow);
            out.log(Level.FINE, "updated scheduledTask :: " + clonedScheduledTaskDO);
            scheduledTask = persistence.update(clonedScheduledTaskDO);
         }
      }

      return scheduledTask;
   }

   public static long getOffsetForScheduledTask(Long scheduleID, Long taskID) throws Exception {
      Integer incrementFactor = 1;
      DataObject scheduledTask = getScheduledTaskFromCache(scheduleID, taskID);
      int offSet = (Integer)scheduledTask.getRow("Scheduled_Task").get("OFFSET_MS");
      String key = scheduleID + ":" + taskID;
      if (offsetTable.containsKey(key)) {
         incrementFactor = (Integer)offsetTable.get(key);
         offsetTable.put(key, incrementFactor + 1);
      } else {
         offsetTable.put(key, incrementFactor);
      }

      return incrementFactor * offSet;
   }

   public static DataObject getAllTaskInput(long scheduleID) throws DataAccessException {
      Table tb = Table.getTable("Task_Input");
      SelectQuery query = new SelectQueryImpl(tb);
      Column co1 = Column.getColumn("Task_Input", "*");
      query.addSelectColumn(co1);
      Column co2 = Column.getColumn("Task_Input", "SCHEDULE_ID");
      Criteria ct1 = new Criteria(co2, scheduleID, 0);
      query.setCriteria(ct1);
      return cachedPersistence.get(query);
   }

   public static DataObject getAllTaskInput(long scheduleID, long taskID) throws DataAccessException {
      List<String> tableNames = new ArrayList<>();
      tableNames.add("Scheduled_Task");
      tableNames.add("Task_Input");
      tableNames.add("Default_Task_Input");
      List<String> opTableNames = new ArrayList<>();
      opTableNames.add("Default_Task_Input");
      Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleID, 0);
      criteria = criteria.and(Column.getColumn("Task_Input", "TASK_ID"), taskID, 0);
      return cachedPersistence.get(tableNames, opTableNames, criteria);
   }

   public static DataObject getTaskInput(long instanceID) throws DataAccessException {
      List tableList = new ArrayList();
      tableList.add("Task_Input");
      tableList.add("Default_Task_Input");
      List optTableList = new ArrayList();
      optTableList.add("Default_Task_Input");
      Criteria ct = new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), instanceID, 0);
      return persistence.get(tableList, optTableList, ct);
   }

   public static void unscheduleTask(Long scheduleID, Long taskID) throws Exception {
      Row row = new Row("Scheduled_Task");
      row.set("SCHEDULE_ID", scheduleID);
      row.set("TASK_ID", taskID);
      persistence.delete(row);
      String key = scheduleID + ":" + taskID;
      offsetTable.remove(key);
   }

   public static long addSchedule(DataObject sch) throws Exception {
      Long scheduleID = -1L;
      DataObject dob = persistence.add(sch);
      Iterator it = dob.getRows("Schedule");

      while (it.hasNext()) {
         Row tmpRow = (Row)it.next();
         scheduleID = (Long)tmpRow.get("SCHEDULE_ID");
      }

      return scheduleID;
   }

   public static void removeSchedule(long scheduleID) throws Exception {
      Row schRow = new Row("Schedule");
      schRow.set("SCHEDULE_ID", scheduleID);
      persistence.delete(schRow);
   }

   public static DataObject updateSchedule(DataObject schedule) throws Exception {
      return persistence.update(schedule);
   }

   public static DataObject getAllSchedules() throws DataAccessException {
      List tableList = new Vector();
      tableList.add("Schedule_Pers");
      Column co1 = Column.getColumn("Schedule", "SCHEDULE_ID");
      Criteria ct = new Criteria(co1, 0, 5);
      return cachedPersistence.getForPersonalities(tableList, tableList, ct);
   }

   public static Class getClass(String className) throws Exception {
      Class c = (Class)classReference.get(className);
      if (c == null) {
         c = PersistenceUtil.class.getClassLoader().loadClass(className);
         classReference.put(className, c);
      }

      return c;
   }

   public static ScheduledThreadPoolExecutor getExecutor(String poolName) throws Exception {
      ScheduledThreadPoolExecutor executor = poolNameVsExecutor.get(poolName);
      if (executor == null && poolNameVsExecutor.isEmpty()) {
         fillThreadPoolMaps();
         executor = poolNameVsExecutor.get(poolName);
      }

      return executor;
   }

   public static List<String> getThreadPoolNames() throws Exception {
      if (threadPoolNames.isEmpty()) {
         fillThreadPoolMaps();
      }

      return Collections.unmodifiableList(threadPoolNames);
   }

   public static void logThreadPoolDetails() throws Exception {
      for (String poolName : getThreadPoolNames()) {
         out.log(Level.INFO, "PoolName : " + poolName + "Poolsize : " + getThreadPoolSize(poolName));
      }
   }

   public static Long getPoolID(String poolName) throws Exception {
      if (poolName == null) {
         throw new IllegalArgumentException("");
      } else {
         String pName = poolName.toUpperCase(Locale.ENGLISH);
         Long poolID = poolNameVsID.get(pName);
         if (poolID == null && poolNameVsID.isEmpty()) {
            fillThreadPoolMaps();
            poolID = poolNameVsID.get(pName);
         }

         return poolID;
      }
   }

   public static String getPoolName(Long poolID) throws Exception {
      if (poolID == null) {
         return "default";
      } else {
         String poolName = poolIDVsName.get(poolID);
         if (poolName == null && poolIDVsName.isEmpty()) {
            fillThreadPoolMaps();
            poolName = poolIDVsName.get(poolID);
         }

         return poolName;
      }
   }

   public static int getThreadPoolSize(String poolName) throws Exception {
      Integer poolSize = poolNameVsPoolSize.get(poolName);
      if (poolSize == null && poolNameVsPoolSize.isEmpty()) {
         fillThreadPoolMaps();
         poolSize = poolNameVsPoolSize.get(poolName);
      }

      return poolSize;
   }

   private static synchronized void fillThreadPoolMaps() throws Exception {
      DataObject threadPoolDO = getCachedPersistence().get("ThreadPool", (Criteria)null);
      Iterator rows = threadPoolDO.getRows("ThreadPool");

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         String poolName = (String)row.get(2);
         threadPoolNames.add(poolName);
         poolNameVsID.put(poolName.toUpperCase(Locale.ENGLISH), (Long)row.get(1));
         poolIDVsName.put((Long)row.get(1), poolName);
         poolNameVsPoolSize.put(poolName, (Integer)row.get(3));
         PersistenceUtil.TEThreadFactory threadFacInstance = new PersistenceUtil.TEThreadFactory(poolName);
         poolNameVsExecutor.put(poolName, new ScheduledThreadPoolExecutor((Integer)row.get(3), threadFacInstance));
      }
   }

   public static DataObject getTaskInputDO(Long taskInputInstanceID) throws DataAccessException {
      List<String> tableNames = new ArrayList<>();
      tableNames.add("TaskEngine_Task");
      tableNames.add("Schedule");
      tableNames.add("Scheduled_Task");
      tableNames.add("Task_Input");
      tableNames.add("Periodic");
      tableNames.add("Calendar");
      tableNames.add("Composite");
      tableNames.add("Calendar_Periodicity");
      tableNames.add("ScheduledTask_Retry");
      tableNames.add("Default_Task_Input");
      List<String> optionalTableNames = new ArrayList<>();
      optionalTableNames.add("Periodic");
      optionalTableNames.add("Calendar");
      optionalTableNames.add("Composite");
      optionalTableNames.add("Calendar_Periodicity");
      optionalTableNames.add("ScheduledTask_Retry");
      optionalTableNames.add("Default_Task_Input");
      optionalTableNames.add("Default_Task_Input");
      Criteria criteria = new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), taskInputInstanceID, 0);
      return getCachedPersistence().get(tableNames, optionalTableNames, criteria);
   }

   public static void updateStartedReminders() throws Exception {
      UpdateQuery update = new UpdateQueryImpl("Task_Input");
      update.setUpdateColumn("LAST_REMINDER_STATUS", -1);
      Criteria c = new Criteria(Column.getColumn("Task_Input", "LAST_REMINDER_STATUS"), 1, 0);
      update.setCriteria(c);
      out.log(Level.INFO, "Going to update already started reminder tasks : {0}", RelationalAPI.getInstance().getUpdateSQL(update));
      persistence.update(update);
   }

   public static boolean validateDeferTime(int deferByTimeInMinutes, TaskContext context) throws Exception {
      int[] validDeferTime = getValidDeferTime(context);
      if (deferByTimeInMinutes >= validDeferTime[0]) {
         boolean isExecuteWithInEnabled = validDeferTime[1] != -1;
         return isExecuteWithInEnabled ? deferByTimeInMinutes <= validDeferTime[1] : true;
      } else {
         return false;
      }
   }

   public static int[] getValidDeferTime(TaskContext context) {
      int[] validDeferTimeRange = new int[2];
      long taskExecutionTime = context.getCurrentScheduleTime();
      long currentTime = System.currentTimeMillis();
      long deferredTime = taskExecutionTime < currentTime ? currentTime : taskExecutionTime;
      int deferByTime = (int)((System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(context.getRemindBefore()) - deferredTime) / 60000L);
      validDeferTimeRange[0] = deferByTime + 1;
      int executeWithin = context.getExecuteWithInTime();
      if (executeWithin != -1) {
         validDeferTimeRange[1] = (int)((context.getConfiguredScheduleTime() + executeWithin * 60 * 1000L - taskExecutionTime) / 60000L);
      } else {
         validDeferTimeRange[1] = -1;
      }

      out.log(Level.INFO, "Valid Defer Time Range is : {0} - {1}", new Object[]{validDeferTimeRange[0], validDeferTimeRange[1]});
      return validDeferTimeRange;
   }

   static {
      try {
         cachedPersistence = (ReadOnlyPersistence)BeanUtil.lookup("CachedPersistence");
         persistence = (Persistence)BeanUtil.lookup("Persistence");
         purePersistenceLite = (Persistence)BeanUtil.lookup("PurePersistenceLite");
         purePersistenceLiteNoTrans = (Persistence)BeanUtil.lookup("PurePersistenceLite-NoTrans");
         transactionManager = DataAccess.getTransactionManager();
      } catch (Exception var1) {
         var1.printStackTrace();
      }

      poolNameVsID = new HashMap<>();
      poolIDVsName = new HashMap<>();
      poolNameVsPoolSize = new HashMap<>();
      threadPoolNames = new ArrayList<>();
      poolNameVsExecutor = new HashMap<>();
   }

   static class TEThreadFactory implements ThreadFactory {
      String poolName = "";
      int count = 0;

      public TEThreadFactory(String poolName) {
         this.poolName = poolName;
      }

      @Override
      public Thread newThread(Runnable r) {
         return new Thread(r, this.poolName + "_" + this.count++);
      }
   }
}
