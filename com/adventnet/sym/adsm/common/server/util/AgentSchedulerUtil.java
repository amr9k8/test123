package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.clustering.ClusterChangeListener;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler.EnforceLoginPPEScenario;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class AgentSchedulerUtil {
   public static final String LOGON_SCRIPT = "ADSelfService_Enroll.hta";
   private static final String TABLE_NAME = new String("AgentComputerDetails");
   public static final String SERVER_NAME = "SERVER_NAME";
   public static final String PORT_NO = "PORT_NO";
   public static final String GINA_INSTALL_SCHEDULE = "adssp.configuration.admin_tools.gina_install_scheduler_title";
   public static final String GINA_CUSTOM_SCHEDULE = "adssp.configuration.admin_tools.gina_custom_scheduler_title";
   public static final String ENROLL_REMIND_SCHEDULE = "adssp.config.management.agent_scheduler.enroll_remind_scheduler";
   private static Logger logger = CommonUtil.getDefaultLogger();

   public static void addToPendingTable(Long agentId, Hashtable domainOUSelected) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPASPendingComputers", "AGENT_ID"), agentId, 0);
         CommonUtil.getPersistence().delete(c);
         Enumeration domainSelectedName = domainOUSelected.keys();

         while (domainSelectedName.hasMoreElements()) {
            DataObject pendTblDObj = CommonUtil.getPersistence().constructDataObject();
            String domainName = (String)domainSelectedName.nextElement();
            String tableName = CommonUtil.getDomainComputerTableName(domainName);
            SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
            selQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
            selQuery.addSelectColumn(Column.getColumn(tableName, "DN_STRING"));
            ArrayList ouList = (ArrayList)domainOUSelected.get(domainName);
            ouList = OUUtil.getParentOUs(ouList);
            Criteria successCrit = new Criteria(Column.getColumn(TABLE_NAME, "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0);
            successCrit = successCrit.or(new Criteria(Column.getColumn(TABLE_NAME, "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0));
            Criteria crit = null;

            for (int ouCount = 0; ouCount < ouList.size(); ouCount++) {
               Criteria ouCrit = new Criteria(Column.getColumn(tableName, "DN_STRING"), "*" + ouList.get(ouCount), 2, false);
               crit = crit != null ? crit.or(ouCrit) : ouCrit;
            }

            Join join = new Join(tableName, "AgentComputerDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
            selQuery.addJoin(join);
            Criteria finalCrit = crit.and(successCrit);
            selQuery.setCriteria(finalCrit);
            DataObject dataObject = CommonUtil.getPersistence().get(selQuery);
            Iterator iterator = dataObject.getRows(tableName);

            while (iterator.hasNext()) {
               Row pendingRow = new Row("SSPASPendingComputers");
               Row r = (Row)iterator.next();
               pendingRow.set("AGENT_ID", agentId);
               pendingRow.set("COMPUTER_DN", (String)r.get("DN_STRING"));
               pendingRow.set("OBJECT_GUID", (String)r.get("OBJECT_GUID"));
               pendTblDObj.addRow(pendingRow);
            }

            CommonUtil.getPersistenceLite().add(pendTblDObj);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public static ArrayList getComputerList(String domainName, ArrayList ouList, boolean inheritChildOus) {
      ArrayList compList = new ArrayList();

      try {
         String domComptable = CommonUtil.getDomainComputerTableName(domainName);
         Table domainTable = Table.getTable(domComptable);
         SelectQuery selQuery = new SelectQueryImpl(domainTable);
         Join join = new Join(domComptable, TABLE_NAME, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         ouList = inheritChildOus ? OUUtil.getParentOUs(ouList) : ouList;
         Criteria filterCrit = OUUtil.getOUCriteria(domComptable, new JSONArray(ouList), inheritChildOus);
         Criteria statusCrit = new Criteria(Column.getColumn(TABLE_NAME, "INSTALL_STATUS"), "adssp_admin_gina_install_success", 1);
         statusCrit = statusCrit.and(new Criteria(Column.getColumn(TABLE_NAME, "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 1));
         Criteria nullCrit = new Criteria(Column.getColumn(TABLE_NAME, "INSTALL_STATUS"), null, 0);
         Criteria finalCrit = nullCrit.or(statusCrit);
         finalCrit = filterCrit.and(finalCrit);
         selQuery.setCriteria(finalCrit);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(selQuery);
         new String();
         new String();
         DNSIPCache dnsipcache = DNSIPCache.getInstance();
         Iterator iter = dataObject.getRows(domComptable);

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            Properties compProps = new Properties();
            compProps.put("sAMAccountName", (String)row.get("NAME"));
            compProps.put("objectGUID", (String)row.get("OBJECT_GUID"));
            String dnsName = (String)row.get("DNS_NAME");
            if (dnsName == null) {
               dnsName = "--";
            }

            compProps.put("dNSHostName", dnsName);
            compProps.put("ouName", (String)row.get("OU_NAME"));
            compProps.put("distinguishedName", (String)row.get("DN_STRING"));
            compProps.put("domainName", domainName);
            String ipaddress = dnsipcache.getIP(compProps.getProperty("sAMAccountName"));
            compProps.put("computerIP", ipaddress);
            compProps.put("installAction", "Install");
            if ((String)row.get("OS") != null) {
               compProps.setProperty("os", (String)row.get("OS"));
            } else {
               compProps.setProperty("os", "");
            }

            compList.add(compProps);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return compList;
   }

   public static Properties getCustomProps(Long agentId) {
      Properties customProps = new Properties();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String[] customOpts = new String[]{
         "AGENT_ID",
         "FRAME_TEXT",
         "BUTTON_TEXT",
         "ICON",
         "SHOW_ADSSP_TILE",
         "SHOW_ADSSP_LINK",
         "SHOW_SELECTED_TILE",
         "WINDOWS_LOGON_TFA",
         "OFFLINE_MFA",
         "BYPASS_ADSSPSERVER_UNREACH",
         "RESTRICT_BAD_CERT",
         "INSTALL_WITH",
         "TITLE_ICON",
         "PPE_POPUP",
         "FORCE_REBOOT",
         "MACHINE_MFA_USAGE_SCENARIO_MASK"
      };

      try {
         boolean isHTTPSEnabled = AccessURLHandler.isHttpsEnabled();
         Criteria crit = new Criteria(Column.getColumn("SSPASCustomValues", "AGENT_ID"), agentId, 0);
         DataObject obj = CommonUtil.getCachedPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");

            for (String customOpt : customOpts) {
               if (!customOpt.equals("ICON") && !customOpt.equals("TITLE_ICON")) {
                  Object val = r.get(customOpt);
                  if (val != null) {
                     if (customOpt.equalsIgnoreCase("WINDOWS_LOGON_TFA") && String.valueOf(val).equalsIgnoreCase("true") && !isHTTPSEnabled) {
                        val = "false";
                     } else if (customOpt.equalsIgnoreCase("OFFLINE_MFA") && String.valueOf(val).equalsIgnoreCase("true") && !isHTTPSEnabled) {
                        val = "false";
                     }

                     String objValue = rb.getString(String.valueOf(val));
                     customProps.put(customOpt, objValue);
                  }
               } else {
                  String iconName = (String)r.get(customOpt);
                  if (iconName != null) {
                     if (iconName.startsWith("images")) {
                        iconName = System.getProperty("user.dir")
                           + File.separator
                           + ".."
                           + File.separator
                           + "webapps"
                           + File.separator
                           + "adssp"
                           + File.separator
                           + iconName;
                     }

                     customProps.put(customOpt, iconName);
                  }
               }
            }
         }

         String enforceWinLogonPPE = String.valueOf(PPEHandler.isForceCpEnabledForUsageScenario(EnforceLoginPPEScenario.MACHINE_LOGIN.getBitValue(), -1L));
         if (enforceWinLogonPPE.equalsIgnoreCase("true")) {
            customProps.put("ENFORCE_WIN_LOGON_PPE", enforceWinLogonPPE.equalsIgnoreCase("true") && isHTTPSEnabled ? enforceWinLogonPPE : "false");
         }

         JSONObject logoProps = ADSSPPersUtil.getLogoProps();
         if (logoProps != null && !logoProps.optString("LOGO_PATH").equalsIgnoreCase("images/ssp-logo-w@2x.png")) {
            String fileName = logoProps.optString("LOGO_PATH");
            JSONObject logoDetails = FileUtil.getCustomLogoDetails(fileName);
            customProps.put("CUSTOM_LOGO", logoDetails.get("LOGO_FULL_PATH"));
            customProps.put("LOGO_EXTENSION", logoDetails.get("LOGO_EXTENSION"));
            customProps.put("OFFLINE_WEB_LOGO_NAME", logoDetails.get("LOGO_FILE_NAME"));
         }

         getAccessURLProperties(customProps);
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      String prodTitle = rb.getString("adssp.common.text.product_title");

      try {
         DataObject dObj = CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemUtility");
            prodTitle = rb.getString((String)r.get("TITLE"));
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         customProps.put("PROD_TITLE", prodTitle);
         customProps.put("GINA_HOST_EXCLUDE", GinaUtil.getExcludedHosts());
      }

      String serverUnreach = rb.getString("adssp.configuration.gina.system_mfa.server_unreach");
      customProps.put("SERVER_UNREACH", serverUnreach);
      String title = rb.getString("adssp.configuration.gina.system_mfa.verification_window_title");
      customProps.put("MFA_WINDOW_TITLE", title);
      title = rb.getString("adssp.configuration.gina.system_mfa.enrollment_window_title");
      customProps.put("MFA_ENROLLMENT_WINDOW_TITLE", title);
      return customProps;
   }

   public static Properties getDetails(String objGuid) {
      new String();
      Properties machineProp = new Properties();

      try {
         new Properties();
         ArrayList domainList = DomainHandler.getDomainList();

         for (int x = 0; x < domainList.size(); x++) {
            Properties e = (Properties)domainList.get(x);
            String domainName = (String)e.get("DOMAIN_NAME");
            String compTableName = CommonUtil.getDomainComputerTableName(domainName);
            Criteria crit = new Criteria(Column.getColumn(compTableName, "OBJECT_GUID"), objGuid, 0);
            DataObject dObj = CommonUtil.getPersistence().get(compTableName, crit);
            if (!dObj.isEmpty()) {
               Row r = dObj.getFirstRow(compTableName);
               machineProp.setProperty("sAMAccountName", (String)r.get("NAME"));
               machineProp.setProperty("distinguishedName", (String)r.get("DN_STRING"));
               machineProp.setProperty("objectGUID", objGuid);
               machineProp.setProperty("dNSHostName", (String)r.get("DNS_NAME"));
               machineProp.setProperty("domainName", domainName);
               if ((String)r.get("OS") != null) {
                  machineProp.setProperty("os", (String)r.get("OS"));
               } else {
                  machineProp.setProperty("os", "");
               }

               if ((String)r.get("OS_VERSION") != null) {
                  machineProp.setProperty("osVersion", (String)r.get("OS_VERSION"));
               } else {
                  machineProp.setProperty("osVersion", "");
               }
               break;
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return machineProp;
   }

   public static void removePendingComp(String objGuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPASPendingComputers", "OBJECT_GUID"), objGuid, 0);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void addToAuditActionResult(String objGuid, Long actionId, String status) {
      try {
         DataObject o = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("AgentAuditActionResult");
         r.set("AGENT_ACTION_ID", actionId);
         r.set("OBJECT_GUID", objGuid);
         r.set("STATUS", status);
         o.addRow(r);
         CommonUtil.getPersistence().add(o);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void mapAgentAuditAction(Long agentId, Long scheduleAuditId, Long agentAuditId) {
      try {
         DataObject o = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ScheduleAgentAuditMapping");
         r.set("AGENT_ID", agentId);
         r.set("SCHEDULE_AUDIT_ID", scheduleAuditId);
         r.set("AGENT_ACTION_ID", agentAuditId);
         o.addRow(r);
         CommonUtil.getPersistence().add(o);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static String getADSSPServerName(String webServerPortFile) {
      String hostName = SDInstallUtil.getAliasName(webServerPortFile);
      if (hostName == null) {
         logger.log(Level.INFO, "Alias Name not given. Using the web server name");
         hostName = SDInstallUtil.getWebServerAddr(webServerPortFile);
      }

      if (hostName.equalsIgnoreCase("localhost")) {
         try {
            InetAddress i = InetAddress.getLocalHost();
            hostName = i.getHostName();
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }

      return hostName;
   }

   public static void writeScriptFile() {
      FileOutputStream pwdFilestream = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;
      BufferedReader in = null;

      try {
         String fileName = System.getProperty("server.home") + File.separator + "bin" + File.separator + "ADSelfService_Enroll.hta";
         String enrollURL = AdminHandler.getAccessURL();
         in = new BufferedReader(new InputStreamReader(new FileInputStream(fileName), "UTF8"));
         String s = "";

         StringBuffer bufferStr;
         for (bufferStr = new StringBuffer(); (s = in.readLine()) != null; bufferStr.append("\n")) {
            if (s.startsWith("serverURL=")) {
               bufferStr.append("serverURL=\"" + enrollURL + "\"");
            } else {
               bufferStr.append(s);
            }
         }

         in.close();
         pwdFilestream = new FileOutputStream(fileName);
         osr = new OutputStreamWriter(pwdFilestream, "UTF-8");
         out = new BufferedWriter(osr);
         if (FileUtil.isWritePermitted(new File(fileName).getCanonicalPath(), WHITE_LISTED_FILE_PATHS.LOGON_SCRIPT)) {
            out.write(bufferStr.toString());
         }

         out.close();
         osr.close();
         pwdFilestream.close();
         ClusterChangeListener.copyLogonScriptToCluster(null);
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         try {
            if (pwdFilestream != null) {
               pwdFilestream.close();
            }

            if (out != null) {
               out.close();
            }

            if (osr != null) {
               osr.close();
            }

            if (in != null) {
               in.close();
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }
   }

   public static Properties getScriptDetails(Long policyId, Boolean skipPolicySelection, Boolean forceEnroll) {
      Properties scriptDetails = new Properties();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "POLICY_ID"), policyId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPEnrollmentLogonScript", c);
         if (!dObj.isEmpty() && !skipPolicySelection) {
            Row r = dObj.getFirstRow("SSPEnrollmentLogonScript");
            scriptDetails.put("ENROLL_UI_TEXT", (String)r.get("ENROLL_UI_TEXT"));
            scriptDetails.put("ENFORCE", (Boolean)r.get("ENFORCE"));
            scriptDetails.put("WINDOW_TITLE", r.get("WINDOW_TITLE"));
            scriptDetails.put("ENROLL_BUTTON_TEXT", r.get("ENROLL_BUTTON_TEXT"));
            scriptDetails.put("CANCEL_BUTTON_TEXT", r.get("CANCEL_BUTTON_TEXT"));
            scriptDetails.put("CLOSE_BUTTON_TEXT", r.get("CLOSE_BUTTON_TEXT"));
            scriptDetails.put("LOADING_TEXT", r.get("LOADING_TEXT"));
         }

         if (skipPolicySelection) {
            if (forceEnroll) {
               scriptDetails.put("ENFORCE", true);
            } else {
               scriptDetails.put("ENFORCE", false);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return scriptDetails;
   }

   public static Properties copyScriptFile(Long policyId) throws Exception {
      Properties prop = new Properties();
      String msg = "adssp.config.management.agent_scheduler.file_copy_success";
      String sourceFile = System.getProperty("server.home") + File.separator + "bin" + File.separator + "ADSelfService_Enroll.hta";
      String dnsName = "";
      String domainName = "";
      if (policyId != null && policyId != 0L) {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("PolicyConfiguration");
            domainName = (String)r.get("DOMAIN_NAME");
            dnsName = DomainHandler.getDomainDNSName(domainName);
            String sysvolPath = "\\\\" + dnsName + File.separator + "SYSVOL" + File.separator + dnsName + File.separator + "scripts";
            String destFile = sysvolPath + File.separator + "ADSelfService_Enroll.hta";

            try {
               msg = ADHandler.CopyFileToClient(sourceFile, destFile, null, domainName);
            } catch (NativeException var16) {
               msg = var16.getExceptionMsg();
               logger.log(Level.INFO, "NativeException Thrown : " + msg);
            } catch (Exception var17) {
               var17.printStackTrace();
            }

            if (!"adssp.config.management.agent_scheduler.file_copy_success".equals(msg)) {
               String machineName = DCConfigUtil.getFirstDC(domainName);
               String netlogonPath = "\\\\" + machineName + File.separator + "NETLOGON";
               destFile = netlogonPath + File.separator + "ADSelfService_Enroll.hta";

               try {
                  msg = ADHandler.CopyFileToClient(sourceFile, destFile, machineName, domainName);
               } catch (NativeException var14) {
                  msg = var14.getExceptionMsg();
                  logger.log(Level.INFO, "NativeException Thrown : " + msg);
               } catch (Exception var15) {
                  var15.printStackTrace();
               }

               if (!"adssp.config.management.agent_scheduler.file_copy_success".equals(msg)) {
                  prop.put("MSG_STATUS", "error");
               }
            }
         }
      }

      prop.put("MESSAGE", msg);
      prop.put("DOMAIN_NAME", domainName);
      return prop;
   }

   public static void populateTaskSchedulers(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPASConfiguration", "AGENT_ID"), null, 1);
         DataObject dObj = CommonUtil.getPersistence().get("SSPASConfiguration", crit);
         if (!dObj.isEmpty()) {
            return;
         }

         logger.log(Level.INFO, "Populating the values for TaskScheduler");
         String[] schedulerNames = new String[]{
            "adssp.configuration.admin_tools.gina_install_scheduler_title", "adssp.configuration.admin_tools.gina_custom_scheduler_title"
         };

         for (String schedulerName : schedulerNames) {
            Criteria criter = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
            DataObject schObj = CommonUtil.getPersistence().get("Schedule", criter);
            if (!schObj.isEmpty()) {
               Row sr = schObj.getFirstRow("Schedule");
               Row cR = new Row("SSPASConfiguration");
               cR.set("SCHEDULE_ID", (Long)sr.get("SCHEDULE_ID"));
               dObj.addRow(cR);
            }
         }

         populateASCustomValues();
         CommonUtil.getPersistence().add(dObj);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void populateASCustomValues() {
      try {
         Long agentId = -1L;
         DataObject dObj = CommonUtil.getPersistence().get("SSPASCustomValues", new Criteria(Column.getColumn("SSPASCustomValues", "AGENT_ID"), agentId, 0));
         if (dObj.isEmpty()) {
            logger.log(Level.INFO, "Adding the Default server name, port name, protocol, Frame text, custom text etc., to the table SSPASCustomValues");
            Row customRow = new Row("SSPASCustomValues");
            customRow.set("AGENT_ID", agentId);
            customRow.set("FRAME_TEXT", "adssp.config.management.gina_custom.def_frame_text");
            customRow.set("BUTTON_TEXT", "adssp.config.management.gina_custom.def_button_text");
            customRow.set("SHOW_ADSSP_TILE", "true");
            customRow.set("SHOW_ADSSP_LINK", "true");
            customRow.set("SHOW_SELECTED_TILE", true);
            customRow.set("WINDOWS_LOGON_TFA", false);
            customRow.set("BYPASS_ADSSPSERVER_UNREACH", false);
            customRow.set("RESTRICT_BAD_CERT", "true");
            customRow.set("INSTALL_WITH", "1");
            dObj.addRow(customRow);
            CommonUtil.getPersistence().add(dObj);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void removeScriptPath(String domainName, String samAccName) {
      try {
         Long agentAuditId = GinaUtil.addToAgentAuditActions(new Long(-1L), "RSP_MANUAL_ENROLL");
         String domUserTableName = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery userSelQuery = new SelectQueryImpl(Table.getTable(domUserTableName));
         Criteria sidCrit = new Criteria(Column.getColumn(domUserTableName, "SAM_ACCOUNT_NAME"), samAccName, 0);
         userSelQuery.setCriteria(sidCrit);
         userSelQuery.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(userSelQuery);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(domUserTableName);
            String sidString = (String)row.get("SID_STRING");
            String status = ADHandler.removeScriptPath(domainName, sidString, "ADSelfService_Enroll.hta");
            addToAuditActionResult(sidString, agentAuditId, status);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void setDefaultProps(DynaValidatorForm bean, Long loginId) {
      try {
         Hashtable domains = DomainHandler.getDomainsAndOUs(loginId);
         bean.set("dnDomainNameMap", domains.get("dnDomainNameMap"));
         ArrayList domainList = (ArrayList)bean.get("domainList");
         if (domainList == null || domainList.size() == 0) {
            bean.set("domains", new String[0]);
         }

         bean.set("domainList", domains.get("domainList"));
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void getAccessURLProperties(Properties customProps) {
      try {
         JSONObject accessURLProp = AccessURLHandler.getAccessURLProperties();
         customProps.put("SERVER_NAME", accessURLProp.get("SERVER_NAME"));
         customProps.put("PORT_NO", accessURLProp.get("PORT"));
         customProps.put("PROTOCOL", accessURLProp.get("PROTOCOL"));
         String contextPath = accessURLProp.optString("CONTEXT", "");
         customProps.put("CONTEXT", contextPath.isEmpty() ? contextPath : (contextPath.startsWith("/") ? contextPath.replaceFirst("//", "/") : contextPath));
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Properties populateServerDetails(boolean isAdd) {
      Properties prop = new Properties();

      try {
         String productInstallPath = System.getProperty("server.home");
         String webServerPortFile = productInstallPath + "\\conf\\server.xml";
         int portNo = SDInstallUtil.getSSLPort();
         String protocol = "https";
         if (portNo == -1) {
            portNo = SDInstallUtil.getWebServerPort(webServerPortFile);
            protocol = "http";
         }

         String adsspServer = getADSSPServerName(webServerPortFile);
         String context = SDInstallUtil.getContextPathName(webServerPortFile);
         context = context != null ? context : "";
         prop.put("HOST", adsspServer);
         prop.put("PORT", portNo);
         prop.put("PROTOCOL", protocol);
         prop.put("CONTEXT", context);
         if (isAdd) {
            AdminHandler.addProductDetails(com.manageengine.ads.fw.util.CommonUtil.getProductName(), prop);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return prop;
   }
}
