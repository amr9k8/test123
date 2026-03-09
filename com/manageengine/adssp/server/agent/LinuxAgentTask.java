package com.manageengine.adssp.server.agent;

import com.manageengine.ads.fw.ssh.SSHConnectionProvider.SSHCommandOutput;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LinuxAgentTask extends AgentTask {
   private static Logger logger = Logger.getLogger(LinuxAgentTask.class.getName());
   private static final String CLIENT_TAR = "ADSSPLinuxClient.tar.gz";
   private static final String CLIENT_TAR_64 = "ADSSPLinuxClient64.tar.gz";
   private static final String CLIENT_SHELL_SCRIPT = "installLinuxAgent.sh";
   private static final String CLIENT_TAR_PATH = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "ADSSPLinuxClient.tar.gz";
   private static final String CLIENT_TAR_64_PATH = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "ADSSPLinuxClient64.tar.gz";
   private static final String CLIENT_SHELL_SCRIPT_PATH = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "installLinuxAgent.sh";
   private static final String BASH_SHELL = "bash";
   private static final String LINUX_TEMP_PATH = "/tmp";
   private static final String LINUX_ARCH_32 = "i686";
   private static final String LINUX_ARCH_64 = "x86_64";
   private static final String REMOTE_SHELL_SCRIPT_PATH = "/tmp/installLinuxAgent.sh";
   private static final String[] SCRIPT_PARAMS = new String[]{
      "serverName",
      "protocol",
      "portNumber",
      "title",
      "restrictBadCert",
      "loginMFA",
      "bypassMFA",
      "selfService",
      "linkText",
      "contextPath",
      "serverUnreachMsg",
      "forceReboot",
      "isMFAEnforced",
      "agentId",
      "accessKey"
   };
   private static final String[] AGENT_CUSTOM_PROPS = new String[]{
      "SERVER_NAME",
      "PROTOCOL",
      "PORT_NO",
      "PROD_TITLE",
      "RESTRICT_BAD_CERT",
      "WINDOWS_LOGON_TFA",
      "BYPASS_ADSSPSERVER_UNREACH",
      "SHOW_ADSSP_LINK",
      "BUTTON_TEXT",
      "CONTEXT",
      "SERVER_UNREACH",
      "FORCE_REBOOT",
      "IS_MFA_ENFORCED",
      "AGENT_ID",
      "ACCESS_KEY"
   };
   private static final String SYSTEM_DEFAULT_DOMAIN_PARAM = "SYSTEM_DEFAULT_DOMAIN";
   private static final String SYSTEM_DEFAULT_DOMAIN_SCRIPT_PARAM = "defaultDomain";

   public LinuxAgentTask(Properties taskProps, String userName, String password, String hostResolutionType) {
      super(taskProps, userName, password, hostResolutionType);
   }

   private void preCheck() throws Exception {
      if (!StringUtil.isEmpty(this.userUPNName) && !StringUtil.isEmpty(this.password)) {
         File tarFile = new File(CLIENT_TAR_PATH);
         File tar64File = new File(CLIENT_TAR_64_PATH);
         File scriptFile = new File(CLIENT_SHELL_SCRIPT_PATH);
         if (tarFile.exists() && !tarFile.isDirectory() && scriptFile.exists() && !scriptFile.isDirectory() && tar64File.exists() && !tar64File.isDirectory()) {
            logger.log(Level.INFO, this.toString());
            this.machineArchitecture = this.getUnixMachineArch();
            if (!StringUtil.isEmpty(this.machineArchitecture)
               && (this.machineArchitecture.indexOf("x86_64") != -1 || this.machineArchitecture.indexOf("i686") != -1)) {
               logger.log(Level.INFO, "LinuxAgentTask - preCheck : Machine architecture of " + this.remoteHost + " is " + this.machineArchitecture);
            } else {
               throw new Exception("adssp_configuration_gina_mac_error_unsupported_architecture");
            }
         } else {
            logger.log(Level.WARNING, "LinuxAgentTask - preCheck : File not found - " + tarFile + "(or 64bit version) or " + scriptFile);
            throw new Exception("adssp_admin_gina_no_file");
         }
      } else {
         logger.log(Level.WARNING, "LinuxAgentTask - preCheck : Domain admin credentials missing");
         throw new Exception("adssp_configuration_gina_mac_error_no_domain_auth_found");
      }
   }

   private void copyFilesToRemoteHost(Boolean needToCopyArchive) throws Exception {
      if (needToCopyArchive) {
         String tarFileName = null;
         if (this.machineArchitecture.indexOf("x86_64") != -1) {
            tarFileName = new String(CLIENT_TAR_64_PATH);
         } else if (this.machineArchitecture.indexOf("i686") != -1) {
            tarFileName = new String(CLIENT_TAR_PATH);
         }

         if (!this.executeSCPCommand(tarFileName, "/tmp")) {
            logger.log(Level.WARNING, "LinuxAgentTask - copyFilesToClient : Failed to copy " + tarFileName + " to " + this.remoteHost);
            throw new Exception("adssp_config_gina_mac_err_couldnt_copy_linux_tar");
         }
      }

      if (!this.executeSCPCommand(CLIENT_SHELL_SCRIPT_PATH, "/tmp")) {
         logger.log(Level.WARNING, "LinuxAgentTask - copyFilesToClient : Failed to copy installLinuxAgent.sh to " + this.remoteHost);
         throw new Exception("adssp_config_gina_mac_err_couldnt_copy_linux_install_sh");
      }
   }

   private void removeFilesFromRemoteHost() throws Exception {
      try {
         String tarFilePath = this.machineArchitecture.indexOf("i686") != -1 ? "/tmp/ADSSPLinuxClient.tar.gz" : "/tmp/ADSSPLinuxClient64.tar.gz";
         this.removeFileSSH("/tmp/installLinuxAgent.sh", tarFilePath);
      } catch (Exception var2) {
         logger.log(Level.WARNING, "LinuxAgentTask - Exception in removeFilesFromRemoteHost : Exception message is " + var2.getMessage());
      }
   }

   private void prepareForRemoteOperation(Boolean needToCopyArchive) throws Exception {
      this.preCheck();
      this.copyFilesToRemoteHost(needToCopyArchive);
   }

   @Override
   public String getShellScriptCommandParams(String[] customProps, String[] scriptParams) throws Exception {
      String scriptParamsCmd = super.getShellScriptCommandParams(customProps, scriptParams);
      String defaultDomainInMachine = ADSSPPersUtil.getSyMParameter("SYSTEM_DEFAULT_DOMAIN");
      return !StringUtil.isEmpty(defaultDomainInMachine)
         ? String.format("%s -%s '%s'", scriptParamsCmd, "defaultDomain", defaultDomainInMachine)
         : scriptParamsCmd;
   }

   @Override
   public void install() throws Exception {
      try {
         this.prepareForRemoteOperation(true);
         String installCmdParams = this.getShellScriptCommandParams(AGENT_CUSTOM_PROPS, SCRIPT_PARAMS);
         String installCmd = this.getShellScriptCommand("bash", "/tmp/installLinuxAgent.sh", "install", installCmdParams);
         installCmd = this.getRemoteSudoCommand(installCmd);
         SSHCommandOutput response = this.executeSSHCommand(installCmd);
         this.updateTaskStatus(response);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "LinuxAgentTask - install failed : Exception message is " + var4.getMessage());
         this.updateTaskStatus(var4);
         throw var4;
      }
   }

   @Override
   public void uninstall() throws Exception {
      try {
         this.prepareForRemoteOperation(false);
         String uninstallCmdParams = String.format(
            "-%s %s -%s", "remoteInstall", this.getShellScriptCommandParams(new String[]{"FORCE_REBOOT"}, new String[]{"forceReboot"}), "uninstall"
         );
         String uninstallCmd = this.getShellScriptCommand("bash", "/tmp/installLinuxAgent.sh", uninstallCmdParams);
         uninstallCmd = this.getRemoteSudoCommand(uninstallCmd);
         SSHCommandOutput response = this.executeSSHCommand(uninstallCmd);
         this.updateTaskStatus(response);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "LinuxAgentTask - uninstall failed : Exception message is " + var4.getMessage());
         this.updateTaskStatus(var4);
         throw var4;
      }
   }

   @Override
   public void customize() throws Exception {
      try {
         this.prepareForRemoteOperation(false);
         String customizeCmdParams = this.getShellScriptCommandParams(AGENT_CUSTOM_PROPS, SCRIPT_PARAMS);
         String customizeCmd = this.getShellScriptCommand("bash", "/tmp/installLinuxAgent.sh", "customize", customizeCmdParams);
         customizeCmd = this.getRemoteSudoCommand(customizeCmd);
         SSHCommandOutput response = this.executeSSHCommand(customizeCmd);
         this.updateTaskStatus(response);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "LinuxAgentTask - customize failed : Exception message is " + var4.getMessage());
         this.updateTaskStatus(var4);
         throw var4;
      }
   }

   @Override
   public void enforceMFA() throws Exception {
      try {
         this.prepareForRemoteOperation(false);
         String customizeCmdParams = "-isMFAEnforced '" + StringUtil.escapeSingleQuotedShellString(this.getTaskProperty("isMachineMFAEnforced")) + "'";
         String customizeCmd = this.getShellScriptCommand("bash", "/tmp/installLinuxAgent.sh", "customize", customizeCmdParams);
         customizeCmd = this.getRemoteSudoCommand(customizeCmd);
         SSHCommandOutput response = this.executeSSHCommand(customizeCmd);
         this.updateTaskStatus(response);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "LinuxAgentTask - enforceMFA failed : Exception message is " + var4.getMessage());
         this.updateTaskStatus(var4);
         throw var4;
      }
   }

   @Override
   public void reinstall() throws Exception {
      try {
         this.prepareForRemoteOperation(true);
         String reinstallCmdParams = this.getShellScriptCommandParams(AGENT_CUSTOM_PROPS, SCRIPT_PARAMS);
         String reinstallCmd = this.getShellScriptCommand("bash", "/tmp/installLinuxAgent.sh", "reinstall", reinstallCmdParams);
         reinstallCmd = this.getRemoteSudoCommand(reinstallCmd);
         SSHCommandOutput response = this.executeSSHCommand(reinstallCmd);
         if (response.getExecutionStatusCode() != 0 && response.getErrorMessage().indexOf("uninstall_completed") != -1) {
            this.setTaskProperty("COMPUTER_HAS_AGENT", "false");
         }

         this.updateTaskStatus(response);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "LinuxAgentTask - reinstall failed : Exception message is " + var4.getMessage());
         this.updateTaskStatus(var4);
         throw var4;
      }
   }

   @Override
   protected void updateTaskStatus(SSHCommandOutput response) throws Exception {
      int exitStatus = response.getExecutionStatusCode();
      String outputstream = response.getOutput();
      String errorStream = response.getErrorMessage();
      logger.log(Level.INFO, "LinuxAgentTask - updateTaskStatus : exitStatus - " + exitStatus);
      logger.log(Level.INFO, "LinuxAgentTask - updateTaskStatus : OutputStream - " + outputstream);
      if (exitStatus == 0) {
         this.updateTaskStatus(true, null);
      } else {
         logger.log(Level.WARNING, "LinuxAgentTask - updateTaskStatus : ErrorStream - " + errorStream);
         errorStream = errorStream.toLowerCase();
         if (errorStream.indexOf("remoteconnection reset") != -1 || errorStream.indexOf("io error") != -1 || errorStream.indexOf("eof received") != -1) {
            this.updateTaskStatus(false, "adssp_connection_error_timed_out");
         }

         if (errorStream.indexOf("password has expired") != -1
            || errorStream.indexOf("password change required") != -1
            || errorStream.indexOf("password:sudo") != -1) {
            this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_authentication_failed");
         } else if (errorStream.indexOf("sudoers") != -1 || errorStream.indexOf("permission denied") != -1 || errorStream.indexOf("password:sudo") != -1) {
            this.updateTaskStatus(false, "adssp_config_gina_mac_err_permission_denied");
         } else if (errorStream.indexOf("not allowed to execute") != -1 || errorStream.indexOf("password:sorry") != -1) {
            this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_authorization_failed");
         } else if (errorStream.indexOf("unsupported linux") != -1) {
            this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_unsupported_os");
         } else if (errorStream.indexOf("dependencies error") != -1) {
            this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_login_screen_customization");
         } else if (errorStream.indexOf("agent customization error") != -1) {
            this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_agent_configuration");
         } else {
            this.updateTaskStatus(false, null);
         }
      }

      if (exitStatus != 0 || StringUtil.isEmpty(outputstream) || outputstream.indexOf("reboot_initiated") == -1) {
         this.removeFilesFromRemoteHost();
      }
   }

   @Override
   protected void updateTaskStatus(Exception e) throws Exception {
      String exceptionsMsg = e.toString();
      if (exceptionsMsg.indexOf("adssp_") != -1) {
         this.updateTaskStatus(false, exceptionsMsg);
      } else if (exceptionsMsg.indexOf("UnknownHostException") != -1) {
         this.updateTaskStatus(false, "adssp_admin_gina_network_path_not_found");
      } else if (exceptionsMsg.indexOf("Connection refused") != -1) {
         this.updateTaskStatus(false, "adssp_connection_error_refused");
      } else if (exceptionsMsg.indexOf("ConnectException") != -1 || exceptionsMsg.indexOf("ChannelOpenException") != -1) {
         this.updateTaskStatus(false, "adssp_connection_error_timed_out");
      } else if (exceptionsMsg.indexOf("connection is not authenticated") != -1 || exceptionsMsg.indexOf("IOException") != -1) {
         this.updateTaskStatus(false, "adssp_configuration_gina_mac_error_authentication_failed");
      } else if (exceptionsMsg.indexOf("Permission denied") != -1) {
         this.updateTaskStatus(false, "adssp_config_gina_mac_err_permission_denied");
      }
   }
}
