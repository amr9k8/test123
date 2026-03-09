package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.export.ReportExporter;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.JSONUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class InstallGina implements Task {
   private static final Logger OUT = Logger.getLogger(InstallGina.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      DataSet dataSet = null;
      Connection connection = null;

      try {
         OUT.log(Level.INFO, "InstallGina TaskEngine called");
         Long scheduleId = taskContext.getScheduleID();
         if (!AccessURLHandler.isHttpsEnabled()) {
            throw new ADSSPException("Please enable HTTPS protocol in the Access URL to install the Login Agent on remote machines.");
         }

         if (!LogonAgentInstallationHandler.isRemoteActionLicensed()) {
            throw new ADSSPException("Insufficient License permissions, restricting agent installation scheduler");
         }

         Long agentAuditId = GinaUtil.addToAgentAuditActions(new Long(-1L), "SCHED_INSTALL_GINA");
         String configTableName = new String("SSPASConfiguration");
         Table configTable = Table.getTable(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         Criteria crit = new Criteria(new Column(configTableName, "SCHEDULE_ID"), scheduleId, 0);
         query.setCriteria(crit);
         Join configFilterJoin = new Join(configTableName, "SSPASDomainOUs", new String[]{"AGENT_ID"}, new String[]{"AGENT_ID"}, 2);
         query.addJoin(configFilterJoin);
         query.addSelectColumn(new Column("SSPASDomainOUs", "DOMAIN_NAME"));
         query.addSelectColumn(new Column("SSPASDomainOUs", "OU_DN"));
         query.addSelectColumn(new Column(configTableName, "AGENT_ID"));
         query.addSelectColumn(new Column(configTableName, "INHERIT_CHILD_OUS"));
         RelationalAPI rApi = RelationalAPI.getInstance();
         connection = rApi.getConnection();
         dataSet = rApi.executeQuery(query, connection);
         Hashtable ouTable = new Hashtable();
         Long agentId = new Long(-1L);
         String domainName = "";

         while (dataSet.next()) {
            agentId = (Long)dataSet.getValue("AGENT_ID");
            domainName = (String)dataSet.getValue("DOMAIN_NAME");
            JSONObject ouData = (JSONObject)ouTable.get(domainName);
            if (ouData == null) {
               ouData = new JSONObject();
            }

            JSONArray ouList = ouData.optJSONArray("OU_LIST", new JSONArray());
            ouList.put(dataSet.getValue("OU_DN"));
            ouData.put("OU_LIST", ouList);
            boolean inheritChildOus = (Boolean)dataSet.getValue("INHERIT_CHILD_OUS");
            ouData.put("INHERIT_CHILD_OUS", inheritChildOus);
            ouTable.put(domainName, ouData);
         }

         int computerListSize = 0;
         String randId = MSIPatchUpdate.getUniqueID();
         ServerThreadPool serverPool = ServerThreadPool.getInstance();
         serverPool.addSessionId(randId);
         Enumeration e = ouTable.keys();

         while (e.hasMoreElements()) {
            String keyName = (String)e.nextElement();
            ArrayList arrList = CommonUtil.getDomainUserDetails(keyName);
            JSONObject ouData = (JSONObject)ouTable.get(domainName);
            ArrayList ouList = JSONUtil.getArrayListFromJson(ouData.optJSONArray("OU_LIST"));
            boolean inheritChildOus = ouData.optBoolean("INHERIT_CHILD_OUS", true);
            ArrayList compList = AgentSchedulerUtil.getComputerList(keyName, ouList, inheritChildOus);
            computerListSize = compList.size();
            new Properties();

            for (int z = 0; z < computerListSize; z++) {
               Properties inputParams = (Properties)compList.get(z);
               OUT.log(Level.INFO, "INSTALL_NEW :: The machine name is " + inputParams.get("sAMAccountName"));
               LogonAgentInstallationHandler.generateAccessKey(inputParams);
               MSIPatchUpdate.AgentRunnable agentRunnable = new MSIPatchUpdate.AgentRunnable(
                  inputParams, (String)arrList.get(0), (String)arrList.get(1), agentAuditId
               );
               serverPool.runTask(randId, agentRunnable);
            }
         }

         serverPool.removeSessionId(randId);
         Row auditRow = taskContext.getAuditRow();
         Long scheduleAuditId = (Long)auditRow.get("AUDIT_ID");
         AgentSchedulerUtil.mapAgentAuditAction(agentId, scheduleAuditId, agentAuditId);
         boolean isCompleted = false;
         int loopCount = 0;
         Criteria agentAuditCrit = new Criteria(Column.getColumn("AgentAuditActionResult", "AGENT_ACTION_ID"), agentAuditId, 0);

         while (!isCompleted) {
            try {
               if (loopCount > computerListSize) {
                  break;
               }

               isCompleted = DBUtil.getRowsCount("AgentAuditActionResult", agentAuditCrit, new SSPPersistenceBean[0]) == computerListSize;
               OUT.log(Level.INFO, "InstallGina Task Waiting for the agent installation completion to export and send the report result in mail to amdin...");
               Thread.sleep(150000L);
               loopCount++;
            } catch (Exception var41) {
               OUT.log(Level.SEVERE, "Exception in InstallGina Task");
            }
         }

         JSONObject scheduleProps = new JSONObject();
         SchedulerHandler.getInstance();
         SchedulerHandler.getSchedulerProps(scheduleId, scheduleProps);
         scheduleProps.put("DOMAIN_NAME", domainName);
         scheduleProps.put("AGENT_ACTION_ID", agentAuditId);
         ArrayList reportIds = new ArrayList();
         reportIds.add(401);
         reportIds.add(402);
         scheduleProps.put("SCHEDULED_REPORT_IDS", reportIds);
         scheduleProps.put("SCHEDULE_NAME", "adssp.configuration.admin_tools.gina_install_scheduler_title");
         scheduleProps.put("EXPORT", Boolean.TRUE);
         scheduleProps.put("SEND_REPORT_MAIL", false);
         scheduleProps.put("DIRECTORY_NAME", "ScheduleAgentReports_");
         scheduleProps.put("DIRECTORY_PATH", "");
         scheduleProps.put("INSTALLED_COUNT", 0);
         scheduleProps.put("ERROR_COUNT", 0);
         ReportHandler.executeLogonAgentScheduleAuditReport(scheduleProps);
         JSONObject inputParams = (JSONObject)scheduleProps.get("inputParams");
         String attachType = scheduleProps.optString("ATTACHMENT_TYPE");
         boolean isRepAvail = scheduleProps.optBoolean("IS_REPORT_AVAILABLE", false);
         String fileFormat = scheduleProps.optString("FILE_FORMAT");
         String dirPath = scheduleProps.optString("DIRECTORY_PATH");
         if (isRepAvail) {
            ReportExporter.checkAndProtectReportAttachment(scheduleProps, dirPath, attachType, fileFormat);
         }

         String notifyAdmin = inputParams.optString("NOTIFY_ADMIN", null);
         if (notifyAdmin == null) {
            notifyAdmin = scheduleProps.optString("NOTIFY_ADMIN", "false");
         }

         if ("true".equals(notifyAdmin)) {
            Hashtable macrosValues = new Hashtable();
            macrosValues.put("attemptedMachineCount", computerListSize);
            macrosValues.put("successMachineCount", scheduleProps.get("INSTALLED_COUNT"));
            macrosValues.put("failureMachineCount", scheduleProps.get("ERROR_COUNT"));
            scheduleProps.put("DOMAIN_LIST", domainName);
            scheduleProps.put("MACRO_KEY_VALUES", macrosValues);
            scheduleProps.put("DOMAIN_NAME", "ADSelfService Plus Authentication");
            scheduleProps.put("actionName", "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_gina")
               .put("scheduleName", "adssp.configuration.admin_tools.gina_install_scheduler_title");
            OUT.log(Level.INFO, "InstallGina Task :: Initiated Admin Notification task");
            ReportHandler.mailToAdmin(scheduleProps, isRepAvail);
            OUT.log(Level.INFO, "InstallGina Task :: Completed Admin Notification task");
         }
      } catch (Exception var42) {
         OUT.log(Level.INFO, "InstallGina :: executeTask :: exception - ", (Throwable)var42);
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var40) {
            OUT.log(Level.INFO, "InstallGina :: executeTask :: exception - ", (Throwable)var40);
         }
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
