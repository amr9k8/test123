package com.manageengine.ads.fw.agent.installation;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.agent.installation.executors.RemoteExecuteInterface;
import java.lang.reflect.Constructor;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;

public class InstallationUtil {
   private static Persistence persistence = null;

   private InstallationUtil() {
   }

   public static Persistence getPersistence() {
      if (persistence != null) {
         return persistence;
      } else {
         try {
            persistence = (Persistence)BeanUtil.lookup("Persistence");
            return persistence;
         } catch (Exception var1) {
            var1.printStackTrace();
            return null;
         }
      }
   }

   public static Properties getAgentDetails(String agentName) {
      Properties resultantProp = null;

      try {
         resultantProp = new Properties();
         Persistence pers = getPersistence();
         DataObject resultantDO = pers.get("ADSAgentConfiguration", new Criteria(new Column("ADSAgentConfiguration", "AGENT_NAME"), agentName, 0));
         Iterator iter = resultantDO.getRows("ADSAgentConfiguration");
         if (iter.hasNext()) {
            Row r = (Row)iter.next();
            Integer agentID = ((Long)r.get("AGENT_ID")).intValue();
            String agentGUID = (String)r.get("AGENT_GUID");
            String agentDisplayName = (String)r.get("AGENT_DISPLAY_NAME");
            String fileLocation = (String)r.get("AGENT_LOCATION");
            String version = (String)r.get("AGENT_VERSION");
            Integer remcomWaitTime = (Integer)r.get("REMCOM_WAIT_TIME");
            Integer restartWaitTime = (Integer)r.get("RESTART_WAIT_TIME");
            resultantProp.setProperty("AGENT_ID", String.valueOf(agentID));
            resultantProp.setProperty("AGENT_GUID", agentGUID);
            resultantProp.setProperty("AGENT_NAME", agentName);
            resultantProp.setProperty("AGENT_DISPLAY_NAME", agentDisplayName);
            resultantProp.setProperty("INSTALLATION_FILE_LOCATION", fileLocation);
            resultantProp.setProperty("AGENT_VERSION", version);
            resultantProp.setProperty("REMCOM_WAIT_TIME", String.valueOf(remcomWaitTime));
            resultantProp.setProperty("RESTART_WAIT_TIME", String.valueOf(restartWaitTime));
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return resultantProp;
   }

   public static ArrayList<RemoteExecuteInterface> getRemoteExecutorsInstance(Long agentId, String platform) {
      ArrayList<RemoteExecuteInterface> remoteExecInstances = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Column agentIdColumn = Column.getColumn("ADSAgentVsRemoteExecutors", "AGENT_ID");
         Column remoteExecImplColumn = Column.getColumn("ADSAgentRemoteExecutors", "REM_EXEC_IMPL_CLASS");
         Column remoteExecImplID = Column.getColumn("ADSAgentRemoteExecutors", "REMOTE_EXECUTOR_ID");
         Column remoteExecImplName = Column.getColumn("ADSAgentRemoteExecutors", "REMOTE_EXECUTOR_NAME");
         Column priorityColumn = Column.getColumn("ADSAgentVsRemoteExecutors", "PRIORITY");
         SortColumn sortByAgentExecPriority = new SortColumn(Column.getColumn("ADSAgentVsRemoteExecutors", "PRIORITY"), true);
         Join agentExecTechJoin = new Join(
            "ADSAgentRemoteExecutors", "ADSAgentVsRemoteExecutors", new String[]{"REMOTE_EXECUTOR_ID"}, new String[]{"REMOTE_EXECUTOR_ID"}, 1
         );
         Criteria agentIDMatchCrit = new Criteria(agentIdColumn, agentId, 0);
         agentIDMatchCrit = agentIDMatchCrit.and(new Criteria(Column.getColumn("ADSAgentVsRemoteExecutors", "MACHINE_PLATFORM"), platform.toUpperCase(), 0));
         agentIDMatchCrit = agentIDMatchCrit.and(new Criteria(Column.getColumn("ADSAgentVsRemoteExecutors", "IS_ENABLED"), true, 0));
         Table agentExecTechniqueTable = new Table("ADSAgentRemoteExecutors");
         SelectQuery agentExecTechQuery = new SelectQueryImpl(agentExecTechniqueTable);
         agentExecTechQuery.addJoin(agentExecTechJoin);
         agentExecTechQuery.addSelectColumn(agentIdColumn);
         agentExecTechQuery.addSelectColumn(remoteExecImplColumn);
         agentExecTechQuery.addSelectColumn(remoteExecImplName);
         agentExecTechQuery.addSelectColumn(remoteExecImplID);
         agentExecTechQuery.addSelectColumn(priorityColumn);
         agentExecTechQuery.addSortColumn(sortByAgentExecPriority);
         agentExecTechQuery.setCriteria(agentIDMatchCrit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(agentExecTechQuery, connection);

         while (dataSet.next()) {
            String remoteExecutionTechniqueImpl = (String)dataSet.getValue("REM_EXEC_IMPL_CLASS");
            Long remoteExecutionTechniqueId = (Long)dataSet.getValue("REMOTE_EXECUTOR_ID");
            String remoteExecutionTechniqueName = (String)dataSet.getValue("REMOTE_EXECUTOR_NAME");
            Long priority = (Long)dataSet.getValue("PRIORITY");
            Constructor constructor = Class.forName(remoteExecutionTechniqueImpl).getConstructor(Long.class, String.class, Long.class);
            RemoteExecuteInterface eachExecutionInstance = (RemoteExecuteInterface)constructor.newInstance(
               remoteExecutionTechniqueId, remoteExecutionTechniqueName, priority
            );
            if (remoteExecInstances == null) {
               remoteExecInstances = new ArrayList<>();
            }

            remoteExecInstances.add(eachExecutionInstance);
         }
      } catch (Exception var30) {
         var30.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var29) {
            var29.printStackTrace();
         }
      }

      return remoteExecInstances;
   }

   public static int addAgentExecutionStatus(Properties workstationProp, String agentID, String operation, boolean isSuccessOperation, String statusMessage) {
      try {
         String workstationGUID = workstationProp.getProperty("OBJECT_GUID");
         Persistence pers = getPersistence();
         Criteria crit1 = new Criteria(Column.getColumn("ADSAgentWorkstationAudit", "OBJECT_GUID"), workstationGUID, 0);
         Criteria crit2 = new Criteria(Column.getColumn("ADSAgentWorkstationAudit", "AGENT_ID"), agentID, 0);
         Criteria crit3 = new Criteria(Column.getColumn("ADSAgentWorkstationAudit", "IS_SUCCESS"), isSuccessOperation, 0);
         Criteria crit4 = crit1.and(crit2).and(crit3);
         DataObject resultDO = pers.get("ADSAgentWorkstationAudit", crit4);
         Row resultRow = resultDO.getRow("ADSAgentWorkstationAudit");
         if (resultRow == null) {
            DataObject workstationsDO = new WritableDataObject();
            Row row = new Row("ADSAgentWorkstationAudit");
            row.set("OBJECT_GUID", workstationGUID);
            row.set("MACHINE_NAME", workstationProp.getProperty("WORKSTATION_NAME"));
            row.set("MACHINE_IP", workstationProp.getProperty("WORKSTATION_IP"));
            row.set("MACHINE_OS", workstationProp.getProperty("WORKSTATION_OS"));
            row.set("DNS_NAME", workstationProp.getProperty("DNS_NAME"));
            row.set("DOMAIN_NAME", workstationProp.getProperty("DOMAIN_NAME"));
            row.set("DISTINGUISHED_NAME", workstationProp.getProperty("DISTINGUISHED_NAME"));
            row.set("AGENT_ID", agentID);
            row.set("OPERATION", operation);
            row.set("IS_SUCCESS", isSuccessOperation);
            row.set("COMPLETED_TIME", new Timestamp(System.currentTimeMillis()));
            row.set("STATUS_MESSAGE", statusMessage);
            workstationsDO.addRow(row);
            pers.add(workstationsDO);
         } else {
            resultRow.set("OPERATION", operation);
            resultRow.set("COMPLETED_TIME", new Timestamp(System.currentTimeMillis()));
            resultRow.set("STATUS_MESSAGE", statusMessage);
            resultDO.updateRow(resultRow);
            pers.update(resultDO);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return 0;
   }

   public static String getAgentGUIDOfAgentInstalled(String objectGUID, String agentID) {
      if (objectGUID == null) {
         return null;
      } else {
         String resultantValue = null;
         Connection connection = null;

         try {
            SelectQuery sq = new SelectQueryImpl(new Table("ADSAgentWorkstationAudit"));
            ArrayList selectColumnList = new ArrayList();
            Column column = new Column("ADSAgentConfiguration", "AGENT_GUID");
            selectColumnList.add(column);
            sq.addSelectColumns(selectColumnList);
            Join join = new Join("ADSAgentWorkstationAudit", "ADSAgentConfiguration", new String[]{"AGENT_ID"}, new String[]{"AGENT_ID"}, 2);
            sq.addJoin(join);
            Criteria crit1 = new Criteria(Column.getColumn("ADSAgentWorkstationAudit", "OBJECT_GUID"), objectGUID, 0);
            Criteria crit2 = new Criteria(Column.getColumn("ADSAgentWorkstationAudit", "AGENT_ID"), agentID, 0);
            Criteria crit3 = crit1.and(crit2);
            sq.setCriteria(crit3);
            RelationalAPI relAPI = RelationalAPI.getInstance();
            connection = relAPI.getConnection();
            DataSet resultDS = relAPI.executeQuery(sq, connection);
            if (resultDS.next()) {
               resultantValue = String.valueOf(resultDS.getValue(1));
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         } finally {
            try {
               if (connection != null) {
                  connection.close();
               }
            } catch (SQLException var20) {
               var20.printStackTrace();
            }
         }

         return resultantValue;
      }
   }

   public static boolean isMac(String os) {
      return os.equalsIgnoreCase("mac");
   }

   public static boolean isWindows(String os) {
      return os.equalsIgnoreCase("windows");
   }
}
