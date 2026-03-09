package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.admin.VPNSettingsHandler;
import com.manageengine.adssp.server.agent.AgentTaskExecutor;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CustomizeGina implements Task {
   private static Logger out = Logger.getLogger("ADSAgentInstall");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      DataSet dataSet = null;
      Connection connection = null;

      try {
         out.log(Level.INFO, "CustomizeGina TaskEngine called");
         Long scheduleId = taskContext.getScheduleID();
         if (!LogonAgentInstallationHandler.isRemoteActionLicensed()) {
            throw new ADSSPException("Insufficient License permissions, restricting agent customization scheduler");
         }

         Long agentAuditId = GinaUtil.addToAgentAuditActions(new Long(-1L), "SCHED_CUSTOM_GINA");
         DataObject dObj = CommonUtil.getPersistence().get("SSPASConfiguration", new Criteria(new Column("SSPASConfiguration", "SCHEDULE_ID"), scheduleId, 0));
         Row r = dObj.getFirstRow("SSPASConfiguration");
         Long agentId = (Long)r.get("AGENT_ID");
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         String configTableName = new String("SSPASConfiguration");
         Table configTable = new Table(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         Criteria crit = new Criteria(new Column(configTableName, "SCHEDULE_ID"), scheduleId, 0);
         query.setCriteria(crit);
         Join pendCompJoin = new Join("SSPASConfiguration", "SSPASPendingComputers", new String[]{"AGENT_ID"}, new String[]{"AGENT_ID"}, 2);
         query.addJoin(pendCompJoin);
         query.addSelectColumn(new Column("SSPASPendingComputers", "OBJECT_GUID"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);
         String randId = MSIPatchUpdate.getUniqueID();

         while (dataSet.next()) {
            customize((String)dataSet.getValue("OBJECT_GUID"), customProps, agentAuditId);
         }

         Row auditRow = taskContext.getAuditRow();
         Long scheduleAuditId = (Long)auditRow.get("AUDIT_ID");
         AgentSchedulerUtil.mapAgentAuditAction(agentId, scheduleAuditId, agentAuditId);
      } catch (Exception var27) {
         out.log(Level.SEVERE, "CustomizeGina :: executeTask :: Exception - ", (Throwable)var27);
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var26) {
            out.log(Level.SEVERE, "CustomizeGina :: executeTask :: Exception - ", (Throwable)var26);
         }
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   public static void customize(String objGuid, Properties customProps, Long actionId) {
      String status = new String();

      try {
         Properties machineProp = AgentSchedulerUtil.getDetails(objGuid);
         if (!machineProp.isEmpty()) {
            boolean isMachineMFAEnforced = MachineMFAHandler.isEnforced(machineProp.getProperty("sAMAccountName"), machineProp.getProperty("domainName"));
            machineProp.setProperty("isMachineMFAEnforced", String.valueOf(isMachineMFAEnforced));
            Properties defaultCustomProps = AgentSchedulerUtil.getCustomProps(new Long(-1L));
            String installWith = ((String)defaultCustomProps.get("INSTALL_WITH")).equalsIgnoreCase("1") ? "sAMAccountName" : "dNSHostName";
            String os = machineProp.getProperty("os");
            if (GinaUtil.isMac(os)) {
               machineProp.setProperty("installAction", "customize");
               ArrayList arrList = CommonUtil.getDomainUserDetails(machineProp.getProperty("domainName"));
               if (arrList.size() > 0) {
                  GinaUtil.installMacPackage(machineProp, (String)arrList.get(0), (String)arrList.get(1), installWith);
                  status = machineProp.getProperty("installStatus");
               }
            } else if (GinaUtil.isWindows(os)) {
               String compName = machineProp.getProperty(installWith);
               String destPath = "\\\\" + compName + "\\ADMIN$\\System32\\reset_icon.bmp";
               String titleIconPath = "\\\\" + compName + "\\ADMIN$\\System32\\ADSSPDesktop.ico";
               if (customProps.get("OFFLINE_WEB_LOGO_NAME") != null) {
                  String logoPath = "\\\\" + compName + "\\ADMIN$\\System32\\" + customProps.getProperty("OFFLINE_WEB_LOGO_NAME");
                  customProps.put("CUSTOM_LOGO_DESTINATION", logoPath);
               }

               customProps.put("DESTINATION", destPath);
               customProps.put("TITLEICON_DESTINATION", titleIconPath);
               customProps.put("PORT_NO", String.valueOf(customProps.get("PORT_NO")));
               customProps.put("IS_MFA_ENFORCED", String.valueOf(isMachineMFAEnforced));
               getVPNProperties(customProps);
               status = ADHandler.UpdateRegistry(compName, customProps, machineProp.getProperty("domainName"), false);
            } else if (GinaUtil.isSupportedLinuxDistro(os)) {
               machineProp.setProperty("installAction", "customize");
               ArrayList arrList = CommonUtil.getDomainUserDetails(machineProp.getProperty("domainName"));
               if (arrList.size() > 0) {
                  AgentTaskExecutor.handleRemoteTask(machineProp, (String)arrList.get(0), (String)arrList.get(1), installWith);
                  status = machineProp.getProperty("installStatus");
               }
            } else {
               out.log(Level.INFO, "Unknown OS, skipping push with failure status");
               machineProp.put("installStatus", "adssp_configuration_gina_mac_error_unsupported_os");
            }

            out.log(Level.FINE, "Gina customization status [" + machineProp.getProperty("sAMAccountName") + "] : " + status);
            if (status.equals("adssp.config.management.agent_scheduler.update_registry_success") || status.equals("adssp_admin_gina_install_success")) {
               AgentSchedulerUtil.removePendingComp(objGuid);
            }
         }
      } catch (com.adventnet.sym.adsm.common.server.ADSSPException var14) {
         status = var14.getMessage();
      } catch (Exception var15) {
         out.log(Level.SEVERE, "CustomizeGina :: customize :: Exception - ", (Throwable)var15);
      }

      try {
         AgentSchedulerUtil.addToAuditActionResult(objGuid, actionId, status);
      } catch (Exception var13) {
         out.log(Level.SEVERE, "CustomizeGina :: customize :: Exception - ", (Throwable)var13);
      }
   }

   public static void getVPNProperties(Properties customProps) {
      try {
         out.log(Level.SEVERE, "CustomizeGina :: getVPNProperties :: Started ");
         JSONObject VPNProviderSettings = VPNSettingsHandler.getVPNProviderSettings(true);
         customProps.put("IS_VPN_ENABLED", "");
         customProps.put("IS_TP_VPN_ENABLED", "");
         customProps.put("VPN_SERVER_NAME", "");
         customProps.put("VPN_PORT_NO", "");
         customProps.put("PRE_SHARED_KEY", "");
         customProps.put("VPN_GROUP_NAME", "");
         customProps.put("VPN_DOMAIN_NAME", "");
         customProps.put("VPN_TYPE", "");
         customProps.put("VPN_CLIENT_LOCATION", "");
         customProps.put("VPN_CONNECT_CMD", "");
         customProps.put("VPN_DISCONNECT_CMD", "");
         if (VPNProviderSettings.optBoolean("IS_VPN_ENABLED", false)) {
            out.log(Level.SEVERE, "CustomizeGina :: getVPNProperties :: VPN is Enabled ");
            JSONObject VPNProviderParams = VPNProviderSettings.optJSONObject("VPN_PARAMS");
            String vpnName = VPNProviderSettings.optString("VPN_NAME");
            customProps.put("VPN_SERVER_NAME", VPNProviderSettings.optString("VPN_SERVER_NAME"));
            customProps.put("VPN_PORT_NO", VPNProviderSettings.optString("VPN_PORT_NO"));
            out.log(Level.SEVERE, "CustomizeGina :: getVPNProperties :: VPN Name - " + vpnName);
            if (vpnName.equalsIgnoreCase("WINDOWS_NATIVE")) {
               customProps.put("PRE_SHARED_KEY", VPNProviderParams.optString("PRE_SHARED_KEY"));
               customProps.put("IS_TP_VPN_ENABLED", "f");
            } else {
               customProps.put("VPN_CLIENT_LOCATION", VPNProviderParams.optString("VPN_CLIENT_LOCATION"));
               customProps.put("VPN_CONNECT_CMD", VPNProviderParams.optString("CONNECT_CMD"));
               if (VPNProviderParams.has("DISCONNECT_CMD")) {
                  customProps.put("VPN_DISCONNECT_CMD", VPNProviderParams.optString("DISCONNECT_CMD"));
               }

               if (VPNProviderParams.has("VPN_GROUP_NAME")) {
                  customProps.put("VPN_GROUP_NAME", VPNProviderParams.optString("VPN_GROUP_NAME"));
               }

               if (VPNProviderParams.has("VPN_DOMAIN_NAME")) {
                  customProps.put("VPN_DOMAIN_NAME", VPNProviderParams.optString("VPN_DOMAIN_NAME"));
               }

               customProps.put("IS_TP_VPN_ENABLED", "t");
            }

            customProps.put("IS_VPN_ENABLED", "t");
            customProps.put("VPN_TYPE", VPNProviderSettings.optString("VPN_TYPE"));
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, "CustomizeGina :: getVPNProperties :: Exception - ", var4.getMessage());
      }
   }
}
