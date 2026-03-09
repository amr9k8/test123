package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.sym.adsm.common.server.admin.SoonToExpireHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SoonToExpTask implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Long scheduleId = null;

      try {
         Boolean isFreeTool = LicenseManager.getInstance().isFreeTool();
         Boolean isPSSPurchased = LicenseUtil.isPSSModulePurchased();
         if (isFreeTool && !isPSSPurchased) {
            String className = "com.manageengine.adssp.server.taskengine.SoonToExpTask";
            Class caller = Class.forName(className);
            Object getInstanceMethod = caller.newInstance();
            Class[] argTypes = new Class[]{TaskContext.class};
            Method executionMethod = caller.getMethod("executeTask", argTypes);
            executionMethod.invoke(getInstanceMethod, taskContext);
         } else {
            reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Report Starting............");
            Integer reportId = 2;
            Hashtable props = new Hashtable();
            Long mailSentTime = 0L;
            scheduleId = taskContext.getScheduleID();
            if (scheduleId == null) {
               Iterator it = taskContext.getDefaultTaskInputs();

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  reportLogger.log(Level.INFO, "Row : " + r);
                  if (r != null && r.get("VARIABLE_NAME").toString().equalsIgnoreCase("SCHEDULE_ID") && r.get("VARIABLE_VALUE") != null) {
                     scheduleId = Long.parseLong(r.get("VARIABLE_VALUE").toString());
                  }
               }

               if (scheduleId == null) {
                  throw new Exception("Schedule Id is null");
               }
            }

            props.put("SCHEDULE_ID", scheduleId);
            String poolName = taskContext.getPoolName();
            if (poolName == null || poolName == "") {
               poolName = "default";
            }

            props.put("POOL_NAME", poolName);
            props.put("GROUP_SELECTION", true);
            SchedulerHandler.getInstance();
            SchedulerHandler.getSchedulerProps(scheduleId, props, true);
            Long notifyTypeId = 1L;
            Hashtable inputs = (Hashtable)props.get("inputParams");
            if (inputs != null && !"true".equals(inputs.get("UpdateDashBoard"))) {
               SoonToExpireHandler.getInstance();
               SoonToExpireHandler.setNotifyMailProps(scheduleId, props);
               notifyTypeId = (Long)props.get("NOTIFY_TYPE_ID");
               if (notifyTypeId == 2L) {
                  reportId = 4;
               }

               mailSentTime = System.currentTimeMillis();
               props.put("MAIL_SENT_TIME", mailSentTime);
               props.put("NOTIFY_USERS", "true");
               inputs.put("noOfDays", Integer.parseInt(props.get("MAX_CONFIG_DAYS").toString()));
               props.put("CHECK_LICENSE", true);
            } else {
               SchedulerHandler.getInstance();
               SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
            }

            ArrayList repIds = new ArrayList();
            repIds.add(reportId);
            if (props.containsKey("NOTIFY_PWD_EXPIRED_USERS") && props.get("NOTIFY_PWD_EXPIRED_USERS").toString().equalsIgnoreCase("true")) {
               if (notifyTypeId == 2L) {
                  reportLogger.log(Level.INFO, "NOTIFY_ACC_EXPIRED_USERS enabled");
                  repIds.add(new Integer(5));
               } else {
                  reportLogger.log(Level.INFO, "NOTIFY_PWD_EXPIRED_USERS enabled");
                  repIds.add(new Integer(3));
               }
            }

            props.put("SCHEDULED_REPORT_IDS", repIds);
            props.put("DIRECTORY_NAME", "Expiry Notification");
            String uuid = UUID.randomUUID().toString();
            ReportHandler.executeReport(props);
            reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Report Ending............");
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         if (scheduleId != null) {
            SchedulerHandler.getInstance().removeAsyncSchedulerEntry(scheduleId.toString());
         }
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "SoonToExpTask";
   }
}
