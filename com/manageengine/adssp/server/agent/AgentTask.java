package com.manageengine.adssp.server.agent;

import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider.SSHCommandOutput;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class AgentTask {
   private static Logger logger = Logger.getLogger(AgentTask.class.getName());
   public static final String INSTALL = "install";
   public static final String UNINSTALL = "uninstall";
   public static final String CUSTOMIZE = "customize";
   public static final String REINSTALL = "reinstall";
   public static final String ENFORCE_MFA = "enforce_mfa";
   public static final String TASK_STATUS = "installStatus";
   public static final String TASK_TYPE = "installAction";
   public static final String COMPUTER_HAS_AGENT = "COMPUTER_HAS_AGENT";
   public static final String SUCCESS_STATUS_INSTALL = "adssp_admin_gina_install_success";
   public static final String SUCCESS_STATUS_UNINSTALL = "adssp_admin_gina_uninstall_success";
   public static final String SUCCESS_STATUS_REINSTALL = "adssp_admin_gina_reinstall_success";
   public static final String FAILURE_STATUS = "adssp_config_gina_mac_err_failed";
   protected static final String REMOTE_INSTALL_PARAM = "remoteInstall";
   protected static final String HOST_RESOLUTION_DNS = "dNSHostName";
   protected static final String HOST_RESOLUTION_SAM = "sAMAccountName";
   protected static final String DOMAIN_NAME = "domainName";
   protected static final String DOMAIN_FLAT_NAME = "DOMAIN_FLAT_NAME";
   private static final String UNIX_CMD_MACHINE_ARCH = "uname -m";
   private static final String UNIX_CMD_REMOVE = "rm -f";
   private static final String MFA_ENFORCEMENT_KEY = "IS_MFA_ENFORCED";
   protected String userName;
   protected String password;
   protected String userUPNName;
   protected String remoteHost;
   protected String hostResolutionType;
   protected Properties taskProperties;
   protected String machineArchitecture;
   private Properties agentCustomizationProps;
   private ADSSPResourceBundle resourceBundle;

   public AgentTask(Properties taskProps, String userName, String password, String hostResolutionType) {
      this.taskProperties = taskProps;
      this.userName = userName;
      this.password = password;
      this.hostResolutionType = hostResolutionType;
      this.agentCustomizationProps = GinaUtil.getAgentCustomizationParams();
      this.resourceBundle = ResourceBundleMgr.getInstance().getBundle();
      this.remoteHost = this.getRemoteHostName();
      this.userUPNName = this.getUPNFormatName();
      this.machineArchitecture = null;
   }

   public abstract void install() throws Exception;

   public abstract void uninstall() throws Exception;

   public abstract void customize() throws Exception;

   public abstract void reinstall() throws Exception;

   public abstract void enforceMFA() throws Exception;

   protected String getTaskProperty(String property) {
      return this.taskProperties.getProperty(property, "");
   }

   protected void setTaskProperty(String property, String propertyValue) {
      this.taskProperties.put(property, propertyValue);
   }

   private String getRemoteHostName() {
      return this.hostResolutionType.equals("dNSHostName") ? this.getTaskProperty("dNSHostName") : this.getTaskProperty("sAMAccountName");
   }

   private String getUPNFormatName() {
      StringBuilder userUpn = new StringBuilder();
      if (!StringUtil.isEmpty(this.userName)) {
         userUpn.append(this.userName);
         String domainFlatName = DomainUtil.getDomainData(this.getTaskProperty("domainName"), "DOMAIN_FLAT_NAME");
         if (!StringUtil.isEmpty(domainFlatName)) {
            userUpn.insert(0, domainFlatName + "\\");
         }
      }

      return userUpn.toString();
   }

   protected String getAgentCustomValue(String key) {
      String value = null;
      if (this.agentCustomizationProps.containsKey(key)) {
         value = String.valueOf(this.agentCustomizationProps.get(key));
         if (value.startsWith("adssp.")) {
            value = this.resourceBundle.getString(value);
         }
      }

      return value;
   }

   protected void updateTaskStatus(Boolean isSuccess, String statusMsg) throws Exception {
      if (!isSuccess) {
         this.setTaskProperty("installStatus", statusMsg != null && statusMsg.startsWith("adssp") ? statusMsg : "adssp_config_gina_mac_err_failed");
      } else {
         String var3 = this.getTaskProperty("installAction").toLowerCase();
         switch (var3) {
            case "install":
            case "customize":
            case "enforce_mfa":
               this.setTaskProperty("installStatus", statusMsg != null ? statusMsg : "adssp_admin_gina_install_success");
               break;
            case "uninstall":
               this.setTaskProperty("installStatus", statusMsg != null ? statusMsg : "adssp_admin_gina_uninstall_success");
               break;
            case "reinstall":
               this.setTaskProperty("installStatus", statusMsg != null ? statusMsg : "adssp_admin_gina_reinstall_success");
               break;
            default:
               logger.log(Level.WARNING, "AgentTaskExecutor - updateTaskStatus : unknown task");
         }
      }
   }

   protected void updateTaskStatus(Exception e) throws Exception {
      this.setTaskProperty("installStatus", e.getMessage());
   }

   protected void updateTaskStatus(SSHCommandOutput response) throws Exception {
      int exitStatus = response.getExecutionStatusCode();
      String outputstream = response.getOutput();
      String errorStream = response.getErrorMessage();
      logger.log(Level.INFO, "AgentTask(SSH) - updateTaskStatus : exitStatus - " + exitStatus);
      logger.log(Level.INFO, "AgentTask(SSH) - updateTaskStatus : OutputStream - " + outputstream);
      if (exitStatus == 0) {
         this.updateTaskStatus(true, null);
      } else {
         logger.log(Level.WARNING, "AgentTask(SSH) - updateTaskStatus : ErrorStream - " + errorStream);
         this.updateTaskStatus(false, null);
      }
   }

   protected String getRemoteSudoCommand(String command) throws Exception {
      return String.format("echo '%s' | sudo -S -u root %s", StringUtil.escapeSingleQuotedShellString(this.password), command);
   }

   protected String getShellScriptCommand(String shell, String scriptFile, String args) throws Exception {
      return String.format("%s %s %s", shell, scriptFile, args);
   }

   protected String getShellScriptCommand(String shell, String scriptFile, String taskType, String args) throws Exception {
      return args != null
         ? this.getShellScriptCommand(shell, scriptFile, String.format("-%s -%s %s", "remoteInstall", taskType, args))
         : this.getShellScriptCommand(shell, scriptFile, String.format("-%s -%s", "remoteInstall", taskType));
   }

   protected String getShellScriptCommandParams(String[] customProps, String[] scriptParams) throws Exception {
      StringBuilder scriptParamsCmd = new StringBuilder();
      this.agentCustomizationProps.put("IS_MFA_ENFORCED", this.getTaskProperty("isMachineMFAEnforced"));
      this.agentCustomizationProps.put("AGENT_ID", this.getTaskProperty("AGENT_ID"));
      this.agentCustomizationProps.put("ACCESS_KEY", this.getTaskProperty("ACCESS_KEY"));

      for (int i = 0; i < scriptParams.length; i++) {
         String paramValue = this.getAgentCustomValue(customProps[i]);
         if (!StringUtil.isEmpty(paramValue)) {
            scriptParamsCmd.append("-" + scriptParams[i] + " '").append(StringUtil.escapeSingleQuotedShellString(paramValue) + "'");
         }

         scriptParamsCmd.append(" ");
      }

      return scriptParamsCmd.toString();
   }

   protected SSHCommandOutput executeSSHCommand(String command) throws Exception {
      SSHConnectionProvider connectionProvider = new SSHConnectionProvider(this.remoteHost, this.userUPNName, this.password, 22);
      connectionProvider.connect();

      SSHCommandOutput response;
      try {
         response = connectionProvider.executeCommand(command);
      } finally {
         connectionProvider.disconnect();
      }

      return response;
   }

   protected Boolean executeSCPCommand(String sourceFilePath, String destination) throws Exception {
      SSHConnectionProvider connectionProvider = new SSHConnectionProvider(this.remoteHost, this.userUPNName, this.password, 22);
      connectionProvider.connect();

      Boolean var5;
      try {
         return connectionProvider.copyToRemoteHost(sourceFilePath, destination);
      } catch (Exception var9) {
         var5 = false;
      } finally {
         connectionProvider.disconnect();
      }

      return var5;
   }

   protected String getUnixMachineArch() throws Exception {
      String machineArch = null;
      SSHCommandOutput response = this.executeSSHCommand("uname -m");
      if (response.getExecutionStatusCode() == 0) {
         machineArch = response.getOutput().toLowerCase();
      } else {
         logger.log(Level.WARNING, "AgentTask(SSH) - getUnixMachineArch : OutputStream - " + response.getOutput());
         logger.log(Level.WARNING, "AgentTask(SSH) - getUnixMachineArch : ErrorStream - " + response.getErrorMessage());
      }

      return machineArch;
   }

   protected int removeFileSSH(String fileLocation, String option) throws Exception {
      String removeFileCmd = this.getRemoteSudoCommand(this.getShellScriptCommand("rm -f", option != null ? option : "", fileLocation));
      SSHCommandOutput response = this.executeSSHCommand(removeFileCmd);
      int status = response.getExecutionStatusCode();
      if (status != 0) {
         logger.log(Level.WARNING, "AgentTask(SSH) - removeFileSSH : OutputStream - " + response.getOutput());
         logger.log(Level.WARNING, "AgentTask(SSH) - removeFileSSH : ErrorStream - " + response.getErrorMessage());
      }

      return status;
   }

   @Override
   public String toString() {
      return this.userUPNName != null && this.remoteHost != null && this.taskProperties != null
         ? "AgentTask: Tasktype - "
            + this.getTaskProperty("installAction")
            + "; remoteHost - "
            + this.remoteHost
            + "; OS - "
            + this.getTaskProperty("os")
            + "; Domain user - "
            + this.userUPNName
         : null;
   }
}
