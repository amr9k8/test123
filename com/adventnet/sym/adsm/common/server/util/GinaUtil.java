package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.ssh.SSHUtil;
import com.manageengine.ads.fw.agent.installation.InstallationUtil;
import com.manageengine.ads.fw.agent.installation.WindowsHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.agent.AgentTaskExecutor;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class GinaUtil {
   private static Class className = GinaUtil.class;
   private static Logger logger = Logger.getLogger("ADSAgentInstall");
   public static String[] strLdap = new String[]{
      "objectGUID",
      "sAMAccountName",
      "computerIP",
      "dNSHostName",
      "domainName",
      "distinguishedName",
      "installedTime",
      "version",
      "installStatus",
      "statusList",
      "remoteExecId",
      "isMachineMFAEnforced",
      "osType",
      "AGENT_ID",
      "GENERATED_ACCESS_KEY",
      "versionNumber",
      "osId"
   };
   public static String[] strColumn = new String[]{
      "OBJECT_GUID",
      "COMPUTER_NAME",
      "COMPUTER_IP",
      "DNS_NAME",
      "DOMAIN_NAME",
      "COMPUTER_DN",
      "AGENT_INSTALLED_ON",
      "AGENT_VERSION",
      "INSTALL_STATUS",
      "STATUS_LIST",
      "REMOTE_EXECUTOR_ID",
      "IS_MFA_ENFORCED",
      "OS_TYPE_ID",
      "AGENT_ID",
      "ACCESS_KEY",
      "AGENT_VERSION_NUMBER",
      "OS_ID"
   };
   public static final String INSTALL_ACTION = "Install";
   public static final String REINSTALL_ACTION = "Reinstall";
   public static final String UNINSTALL_ACTION = "Uninstall";
   public static final String RESPONSE_CODE = "RESPONSE_CODE";
   public static final String INSTALLATION_STATUS = "INSTALLATION_STATUS";
   public static final String WINDOWS_MSI_AGENT = "ADSelfServicePlusClientSoftware.msi";
   private static String installRemoteLocation = "C:\\\\windows\\installer\\ADSelfServicePlusClientSoftware.msi";
   public static final String WINDOWS_CLIENT_SOFTWARE = "Windows Client Software";
   private static Properties winAgentProperties = null;
   public static final String[] SUPPORTED_LINUX_DISTROS = new String[]{"ubuntu", "centos", "fedora", "redhat", "red hat distro"};

   public static Long addToAgentAuditActions(Long loginId, String installType) {
      Long ret = null;

      try {
         DataObject dataObj = CommonUtil.getPersistenceLite().constructDataObject();
         Row r = new Row("AgentAuditActions");
         r.set("TYPE", installType);
         r.set("TIME", new Long(System.currentTimeMillis()));
         r.set("LOGIN_ID", loginId);
         dataObj.addRow(r);
         CommonUtil.getPersistenceLite().add(dataObj);
         ret = (Long)r.get("AGENT_ACTION_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return ret;
   }

   public static Long getRecentGenerationId() {
      Long ret = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AgentComputerReports"));
         sq.addSelectColumn(Column.getColumn("AgentComputerReports", "REPORT_GENERATION_ID"));
         Column column = Column.getColumn("AgentComputerReports", "REPORT_GENERATION_TIME");
         SortColumn sortCol = new SortColumn(column, false);
         sq.addSortColumn(sortCol);
         DataObject dataObj = CommonUtil.getPersistenceLite().get(sq);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow("AgentComputerReports");
            ret = (Long)r.get("REPORT_GENERATION_ID");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ret;
   }

   public static void addOrUpdateComputer(Properties prop) {
      String tableName = "AgentComputerDetails";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), (String)prop.get("objectGUID"), 0);
         DataObject obj = CommonUtil.getPersistenceLite().get(tableName, c);
         if (obj.isEmpty()) {
            addComputer(prop, obj);
         } else {
            updateComputer((String)prop.get("objectGUID"), (String)prop.get("installStatus"), (String)prop.get("os"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void removeComputer(String objectGuid) {
      try {
         DataObject d = DataAccess.get("AgentComputerDetails", (Criteria)null);
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGuid, 0);
         d.deleteRows("AgentComputerDetails", c);
         DataAccess.update(d);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void updateComputer(String objectGuid, String installStatus, String os) {
      logger.log(Level.FINE, "updateComputer:: Updating the installStatus for the given ObjectGuid :: AgentComputerDetails");

      try {
         HashMap packageDetails = com.manageengine.adssp.server.util.CommonUtil.getAgentVersionDetails();
         String agentVersion = os.equalsIgnoreCase("Mac OS X")
            ? (String)packageDetails.get("MacAgentVersion")
            : (isSupportedLinuxDistro(os) ? (String)packageDetails.get("LinuxAgentVersion") : (String)packageDetails.get("WindowsAgentVersion"));
         Long currentTime = System.currentTimeMillis();
         UpdateQuery query = new UpdateQueryImpl("AgentComputerDetails");
         query.setCriteria(new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGuid, 0));
         query.setUpdateColumn("INSTALL_STATUS", installStatus);
         query.setUpdateColumn("AGENT_INSTALLED_ON", currentTime);
         query.setUpdateColumn("AGENT_VERSION", agentVersion);
         DataAccess.update(query);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void addComputer(Properties prop, DataObject dataObj) {
      logger.log(Level.FINE, "addComputer :: Add Row :: AgentComputerDetails");

      try {
         Row r = new Row("AgentComputerDetails");

         for (int j = 0; j < strLdap.length; j++) {
            String ldapName = strLdap[j];
            String columnName = strColumn[j];
            if (!columnName.equalsIgnoreCase("OS_ID") || !prop.get(ldapName).equals(0L)) {
               r.set(columnName, prop.get(ldapName));
            }
         }

         dataObj.addRow(r);
         CommonUtil.getPersistenceLite().update(dataObj);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void updateComputerTable(String objectGuid, Row r) {
      try {
         logger.log(Level.FINE, "Updating AgentComputerDetails table");
         UpdateQuery query = new UpdateQueryImpl("AgentComputerDetails");
         query.setCriteria(new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGuid, 0));

         for (int i = 0; i < strColumn.length; i++) {
            if (!strColumn[i].equalsIgnoreCase("OBJECT_GUID") && !strColumn[i].equalsIgnoreCase("IS_MFA_ENFORCED") && r.get(strColumn[i]) != null) {
               query.setUpdateColumn(strColumn[i], r.get(strColumn[i]));
            }
         }

         DataAccess.update(query);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static String getVersionInServer(String machineName, String domainName) {
      String version = null;

      try {
         Table table = Table.getTable("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), machineName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0));
         query.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         if (dataObject.size("AgentComputerDetails") != -1) {
            Row row = dataObject.getRow("AgentComputerDetails");
            version = (String)row.get("AGENT_VERSION");
         }

         return version;
      } catch (Exception var8) {
         var8.printStackTrace();
         return null;
      }
   }

   public static String getOSByCompNameAndDomain(String computerName, String domainName) {
      String os = null;
      String domainCompTableName = CommonUtil.getDomainComputerTableName(domainName.toUpperCase());
      domainCompTableName = domainCompTableName.trim();

      try {
         Criteria criteria = new Criteria(Column.getColumn(domainCompTableName, "NAME"), computerName, 0);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(domainCompTableName, criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(domainCompTableName);
            os = (String)row.get(6);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return os;
   }

   public static boolean isMac(String os) {
      boolean isMac = false;

      try {
         isMac = os != null && !os.equals("") && (os.toLowerCase().indexOf("macos") != -1 || os.toLowerCase().indexOf("mac os x") != -1);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return isMac;
   }

   public static boolean isWindows(String os) {
      boolean isWindows = false;

      try {
         isWindows = os != null && !os.equals("") && os.toLowerCase().indexOf("windows") != -1;
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return isWindows;
   }

   public static boolean isSupportedLinuxDistro(String os) {
      if (!StringUtil.isEmpty(os)) {
         for (String distro : SUPPORTED_LINUX_DISTROS) {
            if (os.toLowerCase().contains(distro)) {
               return true;
            }
         }
      }

      return false;
   }

   public static void installPackage(Properties machineProp, String userName, String passWord, String installWith) {
      logger.log(Level.FINE, "Gina installation" + machineProp);
      String os = "";
      if (machineProp.containsKey("os")) {
         os = machineProp.getProperty("os");
      }

      if (isMac(os)) {
         installMacPackage(machineProp, userName, passWord, installWith);
      } else if (isWindows(os)) {
         installWindowsPackage(machineProp, userName, passWord, installWith);
      } else if (isSupportedLinuxDistro(os)) {
         AgentTaskExecutor.handleRemoteTask(machineProp, userName, passWord, installWith);
      } else {
         logger.log(Level.INFO, "Unknown OS, skipping push with failure status");
         machineProp.put("installStatus", "adssp_configuration_gina_mac_error_unsupported_os");
      }

      machineProp.put("osId", LogonAgentInstallationHandler.getOsId(machineProp.getProperty("os")));
   }

   public static void installMacPackage(Properties machineProp, String userName, String passWord, String installWith) {
      String installStatus = "adssp_admin_gina_install_success";
      SSHUtil ssh = null;
      String installAction = (String)machineProp.get("installAction");
      HashMap packageDetails = com.manageengine.adssp.server.util.CommonUtil.getAgentVersionDetails();
      String macPackageVersion = (String)packageDetails.get("MacAgentVersion");

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         if (userName == null || userName.equals("")) {
            throw new Exception("adssp_configuration_gina_mac_error_no_domain_auth_found");
         }

         String host = installWith != null && installWith.equalsIgnoreCase("dNSHostName")
            ? machineProp.getProperty("dNSHostName")
            : machineProp.getProperty("sAMAccountName");
         logger.log(
            Level.INFO,
            "GinaUtil : installMacPackage - host : "
               + host
               + "\t| installAction : "
               + installAction
               + " | domainName : "
               + machineProp.getProperty("domainName")
         );
         String domainFlatName = DomainUtil.getDomainData(machineProp.getProperty("domainName"), "DOMAIN_FLAT_NAME");
         userName = domainFlatName + "\\" + userName;
         ssh = new SSHUtil(userName, passWord, host);
         if (!ssh.connectionError.equals("")) {
            throw new Exception(ssh.connectionError);
         }

         if (!ssh.isAuthenticated()) {
            throw new Exception("adssp_config_gina_err_logon_failure_unknow_user_bad_pwd");
         }

         StringBuilder tmpDir = new StringBuilder();

         try {
            tmpDir.append(ssh.executeCommand("echo $TMPDIR"));
         } catch (Exception var32) {
            tmpDir.append("/tmp/");
         }

         if (tmpDir.toString().toLowerCase().indexOf("warning") != -1) {
            String exceptionMsg = "adssp_config_gina_mac_err_failed";
            if (tmpDir.toString().toLowerCase().indexOf("password has expired") != -1
               || tmpDir.toString().toLowerCase().indexOf("password change required") != -1) {
               exceptionMsg = "adssp_configuration_gina_mac_error_authentication_failed";
            }

            throw new Exception(exceptionMsg);
         }

         StringBuilder binDir = new StringBuilder();
         binDir.append(System.getProperty("server.dir")).append("\\bin\\");
         if (!ssh.copyTo(
            new StringBuilder().append((CharSequence)binDir).append("\\installMacAgent.sh").toString(),
            new StringBuilder().append((CharSequence)tmpDir).append("installMacAgent.sh").toString()
         )) {
            throw new Exception("adssp_config_gina_mac_err_couldnt_copy_install_sh");
         }

         String sshEscapedPassword = StringUtil.escapeSingleQuotedShellString(passWord);
         StringBuilder cmd = new StringBuilder()
            .append("echo '")
            .append(sshEscapedPassword)
            .append("' | sudo -S -u root sh ")
            .append((CharSequence)tmpDir)
            .append("installMacAgent.sh -remoteInstall");
         Properties customProps = new Properties();
         if (!installAction.equalsIgnoreCase("Install")
            && !installAction.equalsIgnoreCase("Reinstall")
            && !installAction.equalsIgnoreCase("customize")
            && !installAction.equalsIgnoreCase("enforce_mfa")) {
            String versionInServer = getVersionInServer(machineProp.getProperty("sAMAccountName"), machineProp.getProperty("domainName"));
            if (versionInServer == null || versionInServer.equals("")) {
               versionInServer = macPackageVersion;
            }

            versionInServer = StrUtil.sshEscape(versionInServer);
            installStatus = "adssp_admin_gina_uninstall_success";
            cmd.append(" -version \"").append(versionInServer).append("\"");
            cmd.append(" -uninstall");
         } else {
            if (!installAction.equalsIgnoreCase("customize") && !installAction.equalsIgnoreCase("enforce_mfa")) {
               if (!ssh.copyTo(
                  new StringBuilder().append((CharSequence)binDir).append("\\ADSelfServicePlusMacLoginAgent.pkg").toString(),
                  new StringBuilder().append((CharSequence)tmpDir).append("ADSelfServicePlusMacLoginAgent.pkg").toString()
               )) {
                  throw new Exception("adssp_config_gina_mac_err_couldnt_copy_pkg");
               }

               cmd.append(" -install -pkg ").append(StrUtil.sshEscape(tmpDir.toString())).append("ADSelfServicePlusMacLoginAgent.pkg");
            } else {
               cmd.append(" -customize");
            }

            if (installAction.equalsIgnoreCase("enforce_mfa")) {
               cmd.append(" -isMFAEnforced \"").append(StrUtil.sshEscape(rb.getString(machineProp.getProperty("isMachineMFAEnforced")))).append("\"");
            } else {
               String[] macCustomProps = new String[]{
                  "SERVER_NAME",
                  "PROD_TITLE",
                  "CONTEXT",
                  "RESTRICT_BAD_CERT",
                  "WINDOWS_LOGON_TFA",
                  "BYPASS_ADSSPSERVER_UNREACH",
                  "SHOW_ADSSP_LINK",
                  "BUTTON_TEXT",
                  "IS_MFA_ENFORCED",
                  "OFFLINE_MFA"
               };
               String[] macAgentInstallParams = new String[]{
                  "serverName",
                  "prodTitle",
                  "contextPath",
                  "restrictBadCert",
                  "loginMFA",
                  "bypassMFAServerUnreach",
                  "showRPUALink",
                  "buttonText",
                  "isMFAEnforced",
                  "offlineMFA"
               };
               customProps = getAgentCustomizationParams();
               if (customProps.get("CONTEXT") == null || customProps.get("CONTEXT").equals("")) {
                  String context = CommonUtil.getContextPathFromServerXml();
                  customProps.put("CONTEXT", context);
               }

               customProps.put("IS_MFA_ENFORCED", machineProp.getProperty("isMachineMFAEnforced"));

               for (int i = 0; i < macCustomProps.length; i++) {
                  String param = StrUtil.sshEscape((String)customProps.get(macCustomProps[i]));
                  if (param != null && !param.equals("")) {
                     cmd.append(" -" + macAgentInstallParams[i] + " \"").append(StrUtil.sshEscape(rb.getString(param))).append("\"");
                  }
               }

               String param = (String)customProps.get("ICON");
               if (param != null && !param.equals("")) {
                  cmd.append(" -imagePath \"reset_icon.png\"");
               }

               param = StrUtil.sshEscape(rb.getString("adssp.configuration.gina.system_mfa.server_unreach"));
               if (param != null && !param.equals("")) {
                  cmd.append(" -serverUnreachMsg \"").append(param + "\"");
               }

               param = StrUtil.sshEscape(String.valueOf(customProps.get("PORT_NO")));
               if (param != null && !param.equals("") && !param.equals("null")) {
                  cmd.append(" -portNumber \"").append(param + "\"");
               }

               param = (String)customProps.get("OFFLINE_WEB_LOGO_NAME");
               if (param != null && !param.equals("")) {
                  cmd.append(" -offlineWebLogoName \"").append(StrUtil.sshEscape(param)).append("\"");
               }

               cmd.append(" -agentId \"").append(machineProp.getProperty("AGENT_ID")).append("\"");
               cmd.append(" -accessKey \"").append(machineProp.getProperty("ACCESS_KEY")).append("\"");
            }
         }

         String output = "";

         try {
            output = ssh.executeCommand(cmd.toString());
         } catch (Exception var31) {
            output = var31.getMessage();
            var31.printStackTrace();
         }

         logger.log(Level.INFO, host + " : " + installAction + " : result : " + output);
         if (output == null
            || output.equals("")
            || output.indexOf("success") == -1
            || !installAction.equalsIgnoreCase("Install") && !installAction.equalsIgnoreCase("Reinstall") && !installAction.equalsIgnoreCase("customize")) {
            if (output != null && !output.equals("") && output.indexOf("success") == -1) {
               if (output.toLowerCase().indexOf("permission denied") != -1
                  || output.toLowerCase().indexOf("sudoers file") != -1
                  || output.toLowerCase().indexOf("password:sudo") != -1) {
                  installStatus = "adssp_config_gina_mac_err_permission_denied";
               } else if (output.toLowerCase().indexOf("not allowed to execute") != -1 || output.toLowerCase().indexOf("password:sorry") != -1) {
                  installStatus = "adssp_configuration_gina_mac_error_authorization_failed";
               } else if (output.toLowerCase().indexOf("insufficient install permissions") != -1) {
                  installStatus = "adssp_configuration_gina_mac_error_insufficient_permissions";
               } else {
                  installStatus = "adssp_config_gina_mac_err_failed";
               }
            }
         } else {
            String srcPath = (String)customProps.get("ICON");
            if (srcPath != null && !srcPath.equals("") && ssh.copyTo(srcPath, tmpDir.toString())) {
               ssh.executeCommand(
                  "echo '"
                     + StringUtil.escapeSingleQuotedShellString(passWord)
                     + "' | sudo -S -u root mv "
                     + StrUtil.sshEscape(tmpDir.toString())
                     + "reset_icon.bmp /Library/Application\\ Support/ADSSPLoginAgent/reset_icon.png"
               );
            }

            srcPath = (String)customProps.get("CUSTOM_LOGO");
            if (srcPath != null && !srcPath.equals("") && ssh.copyTo(srcPath, tmpDir.toString())) {
               ssh.executeCommand(
                  "echo '"
                     + StringUtil.escapeSingleQuotedShellString(passWord)
                     + "' | sudo -S -u root mv "
                     + StrUtil.sshEscape(tmpDir.toString())
                     + (String)customProps.get("OFFLINE_WEB_LOGO_NAME")
                     + " /Library/Application\\ Support/ADSSPLoginAgent/"
                     + (String)customProps.get("OFFLINE_WEB_LOGO_NAME")
               );
            }
         }
      } catch (Exception var33) {
         installStatus = var33.getMessage();
         if (installStatus.toLowerCase().indexOf("remoteconnection reset") != -1
            || installStatus.toLowerCase().indexOf("io error") != -1
            || installStatus.toLowerCase().indexOf("eof received") != -1) {
            installStatus = "adssp_connection_error_timed_out";
         }

         var33.printStackTrace();
      } finally {
         if (installAction.equalsIgnoreCase("Reinstall") && installStatus.equals("adssp_admin_gina_install_success")) {
            installStatus = "adssp_admin_gina_reinstall_success";
         }

         installStatus = installStatus.startsWith("adssp_") ? installStatus : "adssp_config_gina_mac_err_failed";
         machineProp.put("installedTime", new Long(System.currentTimeMillis()));
         machineProp.put("version", macPackageVersion);
         machineProp.put("versionNumber", LogonAgentUtils.getAgentVersionNumber(macPackageVersion));
         machineProp.put("installStatus", installStatus);
         machineProp.put("osType", LogonAgentUtils.getOsType("mac"));

         try {
            if (ssh != null) {
               ssh.exit();
            }
         } catch (Exception var30) {
            var30.printStackTrace();
         }
      }
   }

   public static void installWindowsPackage(Properties machineProp, String userName, String passWord, String installWith) {
      new Properties();

      try {
         Properties customProps = getAccessURLRegistryValues();
         if (customProps == null) {
            customProps = new Properties();
         }

         if (customProps.get("CONTEXT") == null || customProps.get("CONTEXT").equals("")) {
            String context = CommonUtil.getContextPathFromServerXml();
            customProps.put("CONTEXT", context);
         }

         if (customProps.get("CONTEXT") != null) {
            customProps.put("SERVERCONTEXTPATH", customProps.get("CONTEXT"));
         }

         String clientMachine = installWith != null && installWith.equalsIgnoreCase("dNSHostName")
            ? machineProp.getProperty("dNSHostName")
            : machineProp.getProperty("sAMAccountName");
         String domainName = (String)machineProp.get("domainName");
         if (userName != null && !userName.trim().equalsIgnoreCase("")) {
            userName = domainName + "\\" + userName;
         }

         String installAction = (String)machineProp.get("installAction");
         customProps.put("ACCESS_KEY", machineProp.getProperty("ACCESS_KEY"));
         customProps.put("AGENT_ID", machineProp.getProperty("AGENT_ID"));
         customProps.put("ISMACHINEMFAENFORCED", machineProp.getProperty("isMachineMFAEnforced"));
         JSONObject executionResponse = performAction(clientMachine, userName, passWord, machineProp, customProps, installAction);
         postAction(executionResponse, machineProp, customProps, userName, passWord);
      } catch (NativeException var9) {
         logger.log(Level.INFO, "Native Exception Thrown By GinaUtil while copy file to client........");
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static String getExcludedHosts() {
      String excludeHostName = "";

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "PARAM_NAME"), "LOGIN_URL", 0);
         DataObject dO = CommonUtil.getPersistenceLite().get("ADSIAMIDPAuthConfigParams", c);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMIDPAuthConfigParams");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String loginUrl = (String)r.get("PARAM_VALUE");
               URI uri = new URI(loginUrl);
               String hostName = uri.getHost();
               hostName = hostName.startsWith("www.") ? hostName.substring(4) : hostName;
               excludeHostName = excludeHostName + hostName + ",";
            }
         }

         excludeHostName = excludeHostName + "okta,onelogin,duo";
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return excludeHostName;
   }

   private static Properties getAccessURLRegistryValues() throws Exception {
      String[] ginaCustomProps = new String[]{
         "FRAME_TEXT",
         "BUTTON_TEXT",
         "SHOW_ADSSP_TILE",
         "SHOW_ADSSP_LINK",
         "SHOW_SELECTED_TILE",
         "RESTRICT_BAD_CERT",
         "WINDOWS_LOGON_TFA",
         "BYPASS_ADSSPSERVER_UNREACH",
         "SERVER_UNREACH",
         "PROD_TITLE",
         "GINA_HOST_EXCLUDE",
         "PPE_POPUP",
         "MFA_WINDOW_TITLE",
         "MFA_ENROLLMENT_WINDOW_TITLE",
         "MACHINE_MFA_USAGE_SCENARIO_MASK",
         "OFFLINE_MFA",
         "ENFORCE_WIN_LOGON_PPE"
      };
      String[] ginaAgentInstallParams = new String[]{
         "FRAMETEXT",
         "BUTTONTEXT",
         "SHOWADSSPTILE",
         "SHOWADSSPLINK",
         "SHOW_SELECTED_TILE",
         "RESTRICTBADCERT",
         "WINDOWSLOGONTFA",
         "BYPASS",
         "SERVERUNREACH",
         "PROD_TITLE",
         "GINAHOSTEXCLUDE",
         "PPE_POPUP",
         "MFAWINDOWTITLE",
         "MFAENROLLMENTWINDOWTITLE",
         "MACHINEMFAUSAGESCENARIO",
         "OFFLINEMFA",
         "ENFORCE_WIN_LOGON_PPE"
      };
      String[] ginaPropsKey = new String[]{"TITLE_ICON"};
      String[] ginaPropsNewKey = new String[]{"CUSTOMTITLEICON"};
      JSONObject prop = AccessURLHandler.getAccessURLProperties();
      Properties customProps = getAgentCustomizationParams();

      for (int i = 0; i < ginaCustomProps.length; i++) {
         if (customProps.get(ginaCustomProps[i]) != null) {
            String customPropValue = (String)customProps.remove(ginaCustomProps[i]);
            if (!StringUtil.isEmpty(customPropValue)) {
               customProps.put(ginaAgentInstallParams[i], customPropValue);
            }
         }
      }

      for (int ix = 0; ix < ginaPropsKey.length; ix++) {
         String customPropValue = customProps.getProperty(ginaPropsKey[ix]);
         String customPropNewValue = customPropValue != null && !customPropValue.equalsIgnoreCase("") ? "true" : "false";
         customProps.setProperty(ginaPropsNewKey[ix], customPropNewValue);
      }

      if (prop != null) {
         customProps.put("SERVERNAME", prop.opt("SERVER_NAME"));
         customProps.put("PORTNO", prop.opt("PORT") + "");
      }

      return customProps;
   }

   private static void postAction(JSONObject executionResponse, Properties machineProp, Properties customProps, String userName, String password) throws Exception {
      String installStatus = executionResponse.optString("INSTALLATION_STATUS", null);
      if (installStatus.equals("adssp_admin_gina_install_success") || installStatus.equals("adssp_admin_gina_reinstall_success")) {
         copyResourcesToMachine(machineProp, customProps, userName, password);
         machineProp.put("remoteExecId", executionResponse.opt("REMOTE_EXEC_ID"));
      }

      String productInstallPath = System.getProperty("server.home");
      Hashtable packageDetails = CommonUtil.getPackageDetails(productInstallPath);
      String agentVersion = (String)packageDetails.get("GinaAgentVersion");
      machineProp.put("installedTime", new Long(System.currentTimeMillis()));
      machineProp.put("version", agentVersion);
      machineProp.put("versionNumber", LogonAgentUtils.getAgentVersionNumber(agentVersion));
      machineProp.put("installStatus", installStatus);
      machineProp.put("statusList", executionResponse.toString());
      machineProp.put("osType", LogonAgentUtils.getOsType("windows"));
   }

   private static synchronized void copyResourcesToMachine(Properties machineProp, Properties customProps, String userName, String password) {
      try {
         String[] copyingResourcesList = new String[]{"ICON", "TITLE_ICON", "CUSTOM_LOGO"};
         JSONObject copyingResourcesMapping = new JSONObject(
            "{\"ICON\":\"reset_icon.bmp\",\"TITLE_ICON\":\"ADSSPDesktop.ico\",\"CUSTOM_LOGO\":\"customLogo.\"}"
         );

         for (String copyingResource : copyingResourcesList) {
            String srcPath = (String)customProps.get(copyingResource);
            if (srcPath != null && !srcPath.equals("")) {
               String machineName = machineProp.getProperty("sAMAccountName");
               String fileName = copyingResourcesMapping.optString(copyingResource, null);
               if (copyingResource.equals("CUSTOM_LOGO")) {
                  fileName = fileName + customProps.getProperty("LOGO_EXTENSION");
               }

               String destPath = "\\\\" + machineName + "\\ADMIN$\\System32\\" + fileName;
               userName = userName == null ? "" : userName;
               password = password == null ? "" : password;
               logger.log(Level.FINE, "The source path is " + srcPath + " and the destination is " + destPath);
               ADSNativeHandler.copyFile(srcPath, destPath, machineName, userName, password, false);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, " Exception while copying resources to machine :: " + machineProp.getProperty("sAMAccountName"), var14.getMessage());
      }
   }

   public static JSONObject performAction(
      String machineName, String userName, String password, Properties machineProp, Properties customProps, String installAction
   ) {
      JSONObject executionResponse = null;

      try {
         Long agentID = Long.parseLong(winAgentProperties.getProperty("AGENT_ID"));
         JSONObject responseObj = WindowsHandler.executeCommand(
            agentID, machineName, userName, password, constructWindowUninstallCommand(false, installAction), true
         );
         executionResponse = getLocalizedResponse(installAction, responseObj);
         if (executionResponse.optString("INSTALLATION_STATUS").contains("1605(0x645)")) {
            logger.log(Level.INFO, "Uninstalling the client software in 4300 branch " + machineName);
            responseObj = WindowsHandler.executeCommand(agentID, machineName, userName, password, constructWindowUninstallCommand(true, installAction), true);
            executionResponse = getLocalizedResponse(installAction, responseObj);
         }

         if (installAction.equalsIgnoreCase("Reinstall")
            && executionResponse.optString("INSTALLATION_STATUS").equalsIgnoreCase("adssp_admin_gina_reinstall_success")) {
            machineProp.put("COMPUTER_HAS_AGENT", "false");
         }

         if (installAction.equalsIgnoreCase("Install") || installAction.equalsIgnoreCase("Reinstall")) {
            HashMap additonalParameters = new HashMap();

            for (String customPropKey : customProps.keySet()) {
               additonalParameters.put(customPropKey, customProps.getProperty(customPropKey));
            }

            additonalParameters.put("INSTALLATION_FILE_LOCATION", "ADSelfServicePlusClientSoftware.msi");
            String agentSrcPath = System.getProperty("server.home") + File.separator + "bin" + File.separator + "ADSelfServicePlusClientSoftware.msi";
            String destPath = "\\\\" + machineName + "\\ADMIN$\\system32\\" + "ADSelfServicePlusClientSoftware.msi";
            additonalParameters.put("SOURCE_PATH", agentSrcPath);
            additonalParameters.put("DESTINATION_PATH", destPath);
            ArrayList<String> sensitiveParams = new ArrayList<>();
            sensitiveParams.add("ACCESS_KEY");
            sensitiveParams.add("INSTALLATION_KEY");
            sensitiveParams.add("AGENT_ID");
            responseObj = WindowsHandler.installMsi(agentID, machineName, userName, password, additonalParameters, true, sensitiveParams);
            executionResponse = getLocalizedResponse(installAction, responseObj);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, " Exception - MachineName :: " + machineName + " - Action :: " + installAction, (Throwable)var14);
      }

      return executionResponse;
   }

   private static JSONObject getLocalizedResponse(String installAction, JSONObject commandResponse) throws Exception {
      JSONObject localizedResponse = new JSONObject();
      if (commandResponse.has("EXECUTION_STATUS")) {
         String installationStatus = null;
         String executorName = commandResponse.optString("EXECUTOR_NAME", null);
         int executionStatus = commandResponse.getInt("EXECUTION_STATUS");
         JSONArray statusArr = new JSONArray();
         if (commandResponse.has("REMCOM")) {
            JSONObject remcomStatus = commandResponse.getJSONObject("REMCOM");
            String errorMessage = remcomStatus.optString("ERROR_MESSAGE", null);
            String outputMessage = remcomStatus.optString("OUTPUT_MESSAGE", null);
            String remcomStatusMsg = getLocalizedStringStatus(installAction, errorMessage, outputMessage);
            JSONObject currentMethod = new JSONObject()
               .put("METHOD_NAME", "adssp.admin.gina.method_name.remcom")
               .put("STATUS_MESSAGE", remcomStatusMsg)
               .put("PRIORITY", remcomStatus.getLong("PRIORITY"));
            statusArr.put(currentMethod);
            if (executorName.equalsIgnoreCase("REMCOM")) {
               installationStatus = remcomStatusMsg;
            }
         }

         if (commandResponse.has("WMI")) {
            JSONObject wmiStatus = commandResponse.getJSONObject("WMI");
            int wmiExecStatus = wmiStatus.getInt("EXECUTION_STATUS");
            String wmiStatusMsg = getLocalizedStringStatus(wmiExecStatus, installAction);
            JSONObject currentMethod = new JSONObject()
               .put("METHOD_NAME", "adssp.admin.gina.method_name.wmi")
               .put("STATUS_MESSAGE", wmiStatusMsg)
               .put("PRIORITY", wmiStatus.getLong("PRIORITY"));
            statusArr.put(currentMethod);
            if (executorName.equalsIgnoreCase("WMI")) {
               installationStatus = wmiStatusMsg;
            }
         }

         if (commandResponse.has("PAExec")) {
            JSONObject paExeStatus = commandResponse.getJSONObject("PAExec");
            int paExeExecStatus = paExeStatus.getInt("EXECUTION_STATUS");
            String paExeStatusMsg = getLocalizedStringStatus(paExeExecStatus, installAction);
            if (paExeStatusMsg.equals("adssp_admin_gina_err_fatal_error") && paExeStatus.optString("ERROR_MESSAGE").indexOf("RemoteExec") != -1) {
               paExeStatusMsg = paExeStatus.optString("ERROR_MESSAGE");
            }

            JSONObject currentMethod = new JSONObject()
               .put("METHOD_NAME", "adssp.admin.gina.method_name.paexec")
               .put("STATUS_MESSAGE", paExeStatusMsg)
               .put("PRIORITY", paExeStatus.getLong("PRIORITY"));
            statusArr.put(currentMethod);
            if (executorName.equalsIgnoreCase("PAExec")) {
               installationStatus = paExeStatusMsg;
            }
         }

         localizedResponse.put("INSTALLATION_STATUS", installationStatus);
         if (executionStatus != 16) {
            localizedResponse.put("STATUS", JSONUtil.sortJSONArray(statusArr, "PRIORITY", true));
         }

         JSONObject executorObj = commandResponse.optJSONObject(commandResponse.optString("EXECUTOR_NAME"));
         localizedResponse.put("REMOTE_EXEC_ID", executorObj != null ? executorObj.opt("REMOTE_EXEC_ID") : null);
      }

      logger.log(Level.INFO, " LocalizedResponse :: " + localizedResponse);
      return localizedResponse;
   }

   private static String getLocalizedStringStatus(int responseCode, String installAction) {
      String installStatus = null;
      if (responseCode == 16) {
         if (installAction.equalsIgnoreCase("Install")) {
            installStatus = "adssp_admin_gina_install_success";
         } else if (installAction.equalsIgnoreCase("Reinstall")) {
            installStatus = "adssp_admin_gina_reinstall_success";
         } else if (installAction.equalsIgnoreCase("Uninstall")) {
            installStatus = "adssp_admin_gina_uninstall_success";
         }
      } else if (responseCode == 17 || responseCode == 73) {
         installStatus = "adssp_admin_gina_network_path_invalid_cred";
      } else if (responseCode == 69 && installAction.equalsIgnoreCase("Uninstall")) {
         installStatus = "adssp_admin_gina_uninstall_success";
      } else if (responseCode == 70) {
         installStatus = "adssp_admin_gina_couldnt_copy_client_software";
      } else if (responseCode == 75 || responseCode == 65) {
         installStatus = "adssp_admin_gina_access_denied_invalid_cred";
      } else if (responseCode == 76) {
         installStatus = "adssp_config_gina_err_could_not_copy_paexe";
      } else if (responseCode == 78) {
         installStatus = "adssp_config_gina_err_paexe_install_or_start_failure";
      } else if (responseCode == 66) {
         installStatus = "adssp_config_gina_err_wmi_obj_not_found";
      } else if (responseCode == 74) {
         installStatus = "adssp_config_gina_err_wmi_server_unavailable";
      } else if (responseCode == 72) {
         installStatus = "adssp_config_gina_err_logon_session_exists";
      } else if (responseCode == 71) {
         installStatus = "adssp_config_gina_err_rpc_server_unavailable";
      } else {
         installStatus = "adssp_admin_gina_err_fatal_error";
      }

      return installStatus;
   }

   public static String getLocalizedStringStatus(String installAction, String systemStatus, String systemOutput) {
      String installStatus = null;
      if ((systemStatus == null || systemStatus.equals("")) && systemOutput.indexOf("Remote command returned 0(0x0)") != -1) {
         if (installAction.equalsIgnoreCase("Install")) {
            installStatus = "adssp_admin_gina_install_success";
         } else if (installAction.equalsIgnoreCase("Reinstall")) {
            installStatus = "adssp_admin_gina_reinstall_success";
         } else if (installAction.equalsIgnoreCase("Uninstall")) {
            installStatus = "adssp_admin_gina_uninstall_success";
         }
      } else if ((systemStatus == null || systemStatus.equals(""))
         && systemOutput.indexOf("Initiating Connection to Remote Service . . .  Ok") != -1
         && systemOutput.indexOf("Remote command returned") == -1) {
         installStatus = "adssp_admin_gina_err_could_not_install_client_software";
      } else if (systemStatus != null && (!systemStatus.equals("") || systemOutput.indexOf("Remote command returned") == -1)) {
         if (systemStatus != null && (!systemStatus.equals("") || systemOutput.indexOf("Initiating Connection to Remote Service . . .  Failed") != -1)) {
            if (systemStatus == null
               || systemStatus.equals("") && systemOutput.indexOf("The specified network name is no longer available") == -1
               || systemOutput.indexOf("Couldn't connect to") == -1) {
               installStatus = "adssp_admin_gina_err_could_not_reach_client_machine_troubleshoot";
            } else if (systemStatus != null && !systemStatus.equals("")) {
               installStatus = systemStatus.trim();
            } else {
               installStatus = "adssp_admin_gina_err_couldnotconnect";
            }
         } else {
            installStatus = "adssp_admin_gina_network_path_invalid_cred";
         }
      } else {
         installStatus = systemOutput.substring(systemOutput.indexOf("Remote command returned"));
      }

      if (installStatus.indexOf("\n") != -1) {
         Pattern pattern = Pattern.compile("\n");
         Matcher matcher = pattern.matcher(installStatus);
         String str = matcher.replaceAll(".");
         installStatus = str;
      }

      if (installStatus.equalsIgnoreCase("Initiating Connection to Remote Service . . .  Failed")) {
         installStatus = "adssp_admin_gina_err_remote_connection";
      } else if (installStatus.indexOf("network path was not found") != -1 || installStatus.indexOf("network path was either typed incorrectly") != -1) {
         installStatus = "adssp_admin_gina_network_path_not_found";
      } else if (installStatus.indexOf("Couldn't copy ADSelfServicePlusClientSoftware.msi") != -1) {
         installStatus = "adssp_admin_gina_couldnt_copy_client_software";
      } else if (installStatus.indexOf("Couldn't connect to") != -1 && installStatus.indexOf("ADMIN$.Access is denied") != -1) {
         installStatus = "adssp_config_gina_err_could_not_connect_adminshare_enable";
      } else if (installStatus.indexOf("Logon Failure: The target account name is incorrect") != -1) {
         installStatus = "adssp_config_gina_err_logon_failure_target_ac_incorrect";
      } else if (installStatus.indexOf("Logon failure: unknown user name or bad password") != -1) {
         installStatus = "adssp_config_gina_err_logon_failure_unknow_user_bad_pwd";
      } else if (installStatus.equalsIgnoreCase("Install action is Null")) {
         installStatus = "adssp_admin_gina_no_install_action";
      } else if (installStatus.equalsIgnoreCase("Couldn't start remote service.Access is denied.")) {
         installStatus = "adssp_admin_gina_couldnot_start_remote_service";
      } else if (installStatus.equalsIgnoreCase("Could not parse server install path")) {
         installStatus = "adssp_admin_gina_couldnot_parse_server_install_path";
      } else if (installStatus.indexOf("Remote command returned") != -1) {
         if (installStatus.indexOf("(0x1)") != -1) {
            installStatus = "adssp_admin_gina_err_incorrect";
         } else if (installStatus.indexOf("(0x666)") != -1) {
            installStatus = "adssp_admin_gina_another_ver";
         } else if (installStatus.indexOf("(0x64E)") != -1) {
            installStatus = "adssp_admin_gina_no_product";
         } else if (installStatus.indexOf("(0x652)") != -1) {
            installStatus = "adssp_admin_gina_err_in_progress";
         } else if (installStatus.indexOf("(0x2)") != -1) {
            installStatus = "adssp_admin_gina_no_file";
         } else if (installStatus.indexOf("(0x643)") != -1) {
            installStatus = "adssp_admin_gina_err_fatal_error";
         }
      }

      return installStatus;
   }

   private static String constructWindowUninstallCommand(boolean isLowerVersion, String installAction) {
      ArrayList<String> ginaInputParams = new ArrayList<>();
      ginaInputParams.add("msiexec");
      ginaInputParams.add("/x");
      String msiId = isLowerVersion ? "{43930BEA-C935-42A4-AD18-B2BC11C9D4BC}" : "{E451B224-C4E6-452E-BB61-2EFD4DC79A9C}";
      ginaInputParams.add(msiId);
      if (installAction.equalsIgnoreCase("Reinstall")) {
         ginaInputParams.add("IS_REINSTALL=\"true\"");
      }

      ginaInputParams.add("/norestart REBOOT=ReallySuppress /qn");
      return constructCommandAsString(ginaInputParams);
   }

   private static String constructCommandAsString(ArrayList ginaInputParams) {
      String[] commandToExecutes = new String[ginaInputParams.size()];
      ginaInputParams.toArray(commandToExecutes);
      StringBuilder commandToExecute = new StringBuilder();

      for (String eachCommand : commandToExecutes) {
         commandToExecute.append(eachCommand + " ");
      }

      return commandToExecute.toString();
   }

   public static Properties getAgentCustomizationParams() {
      Properties customProps = AgentSchedulerUtil.getCustomProps(new Long(-1L));
      LicenseManager licenseManager = LicenseManager.getInstance();
      if (!licenseManager.isModuleLicensed("GINA_SSPR")) {
         customProps.put("SHOW_ADSSP_LINK", "false");
         customProps.put("SHOW_ADSSP_TILE", "false");
      }

      return customProps;
   }

   static {
      winAgentProperties = InstallationUtil.getAgentDetails("Windows Client Software");
   }
}
