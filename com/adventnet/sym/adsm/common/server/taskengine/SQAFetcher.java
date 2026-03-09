package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.ProviderHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.configuration.autoenrollment.datafetcher.DataProviderEnrollmentHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SQAFetcher implements Task {
   private static final Logger LOGGER = Logger.getLogger(SQAFetcher.class.getName());
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskcontext) throws TaskExecutionException {
      try {
         reportLogger.log(Level.INFO, "Scheduling the QA Fetcher Starting............");
         Long scheduleId = taskcontext.getScheduleID();
         JSONObject props = SchedulerHandler.getSchedulerDefaultTaskInputs(scheduleId);
         SchedulerHandler.getInstance();
         SchedulerHandler.getSchedulerProps(scheduleId, props);
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "SCHEDULE_ID"), scheduleId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
         if (!dataobject.isEmpty()) {
            Iterator iterator = dataobject.getRows("SSPSQAVerification");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long policyId = (Long)row.get("POLICY_ID");
               Long verId = (Long)row.get("VERIFICATION_ID");
               Boolean overwrite = (Boolean)row.get("OVERWRITE");
               props.put("SCHEDULE_NAME", (String)row.get("VERIFICATION_NAME"));
               reportLogger.log(Level.INFO, "Fetcher Scheduler Started for " + (String)row.get("VERIFICATION_NAME"));
               Hashtable<String, ArrayList> hashtable = ProviderHandler.fetchData(verId, policyId);
               Hashtable hash = DataProviderEnrollmentHandler.populate(props, hashtable, policyId, overwrite);
               this.printStatusMessage(hash);
            }
         }

         reportLogger.log(Level.INFO, "Scheduling the QA Fetcher Ending............");
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in executeTask ::" + var13.getMessage(), (Throwable)var13);
      }
   }

   private void printStatusMessage(Hashtable hashtable) {
      try {
         int size = (Integer)hashtable.get("TOTALSIZE");
         Map<String, String> failedUsersMap = (Map<String, String>)hashtable.get("FAILED");
         StringBuilder failedUsers = new StringBuilder();
         failedUsers.append("{");

         for (Entry<String, String> entry : failedUsersMap.entrySet()) {
            failedUsers.append(entry.getKey()).append(": ").append(entry.getValue()).append(", ");
         }

         if (!failedUsersMap.isEmpty()) {
            failedUsers.setLength(failedUsers.length() - 2);
         }

         failedUsers.append("}");
         String msg;
         if (size == 0) {
            msg = "adssp.admin.policies.external_sources.sqa_no_users_found";
         } else if (size == failedUsersMap.size()) {
            msg = "adssp.admin.policies.external_sources.sqa_failure_all_users";
         } else if (failedUsersMap.size() != 0) {
            msg = "adssp.admin.policies.external_sources.sqa_failure_some_users";
         } else {
            msg = "adssp.admin.policies.import_ans.auto_enroll_success";
         }

         reportLogger.log(Level.INFO, "StatusMessage : " + msg);
         reportLogger.log(Level.INFO, new StringBuilder().append("FailureList : ").append((CharSequence)failedUsers).toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in printStatusMessage ::" + var7.getMessage(), (Throwable)var7);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "SQAFetcher";
   }
}
