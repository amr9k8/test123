package com.manageengine.adssp.server.configuration.logonagent.installer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentListener;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LogonAgentInstallationListener extends LogonAgentListener {
   private static final Logger LOGGER = Logger.getLogger(LogonAgentInstallationListener.class.getName());

   public static void installedMachines(String domainName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0);
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0);
         crit = crit.or(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0));
         criteria = criteria.and(crit);
         DataObject dataObject = CommonUtil.getPersistence().get("AgentComputerDetails", criteria);
         String productPath = System.getProperty("server.dir");
         File logsDir = new File(productPath, "logs");
         File f = new File(logsDir, domainName + "_InstalledMachines.txt");
         if (!FileUtil.isSafeFilePath(f, logsDir)) {
            LOGGER.log(Level.WARNING, "Blocked potential path traversal: " + f.getAbsolutePath());
            throw new IOException("Blocked potential path traversal: " + f.getAbsolutePath());
         }

         if (!dataObject.isEmpty()) {
            if (!f.exists()) {
               f.createNewFile();
               LOGGER.log(Level.INFO, "The file " + domainName + "_InstalledMachines.txt has been created");
            }
         } else if (f.exists()) {
            f.delete();
            LOGGER.log(Level.INFO, "The file " + domainName + "_InstalledMachines.txt has been deleted, as there are no installed machines present");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in installedMachines", (Throwable)var7);
      }
   }

   @Override
   public void start(String sessionId, List<Properties> selectedComputers, String domainName, String installWith, String installAction) {
      LOGGER.log(Level.INFO, "Install With : " + installWith);
      this.processorThread = new LogonAgentInstallationProcess(sessionId, domainName, selectedComputers, this, installWith);
      this.initialize(sessionId, installAction, this.processorThread);
      this.processorThread.start();
   }

   @Override
   public synchronized void updateDB(Properties prop) {
      this.installedCount++;
      String installAction = prop.getProperty("installAction");
      String installStatus = prop.getProperty("installStatus");
      StringBuffer statusValue = new StringBuffer(prop.getProperty("installStatus"));
      if (statusValue.indexOf(")") != -1) {
         statusValue.replace(statusValue.indexOf(")") + 1, statusValue.length(), "");
      }

      String statusMsg = statusValue.toString();
      prop.setProperty("installStatus", statusMsg);
      boolean isAdd = true;

      try {
         String objGuid = (String)prop.get("objectGUID");
         AgentSchedulerUtil.addToAuditActionResult(objGuid, this.generationId, statusMsg);
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), prop.get("objectGUID"), 0);
         DataObject obj = CommonUtil.getPersistenceLite().get("AgentComputerDetails", c);
         if (installAction.equalsIgnoreCase("Uninstall") && installStatus.equalsIgnoreCase("adssp_admin_gina_uninstall_success")) {
            isAdd = false;
         }

         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("AgentComputerDetails");
            String installStatusindb = (String)r.get("INSTALL_STATUS");
            if (!installAction.equalsIgnoreCase("Uninstall")
               || !installStatus.equalsIgnoreCase("adssp_admin_gina_uninstall_success")
                  && (
                     installStatusindb.equalsIgnoreCase("adssp_admin_gina_reinstall_success")
                        || installStatusindb.equalsIgnoreCase("adssp_admin_gina_install_success")
                  )) {
               if (installAction.equalsIgnoreCase("Reinstall")
                  && (
                     installStatus.equalsIgnoreCase("adssp_admin_gina_reinstall_success")
                        || (
                              "adssp_admin_gina_install_success".equalsIgnoreCase(installStatusindb)
                                 || "adssp_admin_gina_reinstall_success".equalsIgnoreCase(installStatusindb)
                           )
                           && !"adssp_admin_gina_reinstall_success".equalsIgnoreCase(installStatus)
                           && "false".equalsIgnoreCase(prop.getProperty("COMPUTER_HAS_AGENT"))
                        || !installStatusindb.equalsIgnoreCase("adssp_admin_gina_reinstall_success")
                           && !installStatusindb.equalsIgnoreCase("adssp_admin_gina_install_success")
                           && !installStatusindb.equalsIgnoreCase(installStatus)
                  )) {
                  this.customizeRow(prop, isAdd, true);
               }
            } else {
               CommonUtil.getPersistence().delete(c);
            }
         } else {
            this.customizeRow(prop, isAdd, false);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in updateDB", (Throwable)var13);
      }

      try {
         if (this.isCompleted()) {
            String domainName = prop.getProperty("domainName");
            installedMachines(domainName);
            LOGGER.log(Level.INFO, "Installation completed for Generation Id " + this.generationId);
            ServerThreadPool tPool = ServerThreadPool.getInstance();
            tPool.removeSessionId(this.processorThread.getSessionId());
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in updateDB", (Throwable)var12);
      }
   }

   private void customizeRow(Properties prop, boolean isAdd, boolean isUpdate) {
      ArrayList rowList = new ArrayList();
      Row r = null;

      for (int j = 0; j < GinaUtil.strLdap.length; j++) {
         String ldapName = GinaUtil.strLdap[j];
         String columnName = GinaUtil.strColumn[j];
         StringBuffer buf = new StringBuffer();
         Object ldapValue = prop.get(ldapName);
         if (ldapValue != null && ldapValue != "") {
            if (isAdd && (!columnName.equalsIgnoreCase("OS_ID") || !((Long)ldapValue).equals(0L))) {
               if (r == null) {
                  r = new Row("AgentComputerDetails");
               }

               r.set(columnName, ldapValue);
            }

            buf.append(ldapValue);
         } else {
            if (isAdd) {
               if (r == null) {
                  r = new Row("AgentComputerDetails");
               }

               if (!"AGENT_INSTALLED_ON".equals(columnName)
                  && !"REMOTE_EXECUTOR_ID".equals(columnName)
                  && !"OS_TYPE_ID".equals(columnName)
                  && !"AGENT_VERSION_NUMBER".equals(columnName)) {
                  r.set(columnName, "-");
               }
            }

            buf.append("-");
         }
      }

      if (r != null) {
         if (!isUpdate) {
            rowList.add(r);
            this.addToComputerTable(rowList);
         } else {
            GinaUtil.updateComputerTable((String)r.get("OBJECT_GUID"), r);
         }
      }
   }

   private void addToComputerTable(ArrayList list) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < list.size(); i++) {
            Row r = (Row)list.get(i);
            obj.addRow(r);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in addToComputerTable", (Throwable)var5);
      }
   }
}
