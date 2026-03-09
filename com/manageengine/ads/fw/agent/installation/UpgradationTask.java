package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class UpgradationTask extends AgentTask {
   private String agentGUID = null;
   private boolean setIsRestartNeededInMiddle = false;

   public UpgradationTask(Properties workstationProp, Properties agentProperties) {
      super(workstationProp, agentProperties);
      String objectGUID = workstationProp.getProperty("OBJECT_GUID");
      this.agentGUID = agentProperties.getProperty("AGENT_GUID");
   }

   public void setIsRestartNeededInMiddle(boolean setIsRestartNeededInMiddle) {
      this.setIsRestartNeededInMiddle = setIsRestartNeededInMiddle;
   }

   @Override
   public Hashtable execute() {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      logger.log(Level.INFO, "Upgradation started in : " + this.machineName);
      Hashtable<String, Object> returnStatusProp = new Hashtable<>();
      returnStatusProp.put("EXECUTION_STATUS", 7);
      Long agentID = Long.parseLong(this.agentProperties.getProperty("AGENT_ID"));

      label143: {
         Hashtable var11;
         try {
            if (!this.executePreActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PreAction failed in " + this.machineName + " and further operations are cancelled.");
               return returnStatusProp;
            }

            String agentUninstallCommand = "";
            int uninstallationStatus = 19;
            if (this.isMac()) {
               agentUninstallCommand = "";
               SSHConnectionProvider sshConnectionProvider = this.createSession();
               uninstallationStatus = sshConnectionProvider.executeCommand(agentUninstallCommand).getExecutionStatusCode();
               this.destroySession(sshConnectionProvider);
            } else {
               agentUninstallCommand = "msiexec.exe /x " + this.agentGUID + " /qn";
               logger.log(Level.INFO, "Agent uninstall command execution started in : " + this.machineName);
               JSONObject uninstallationResponse = WindowsHandler.executeCommand(
                  agentID, this.machineName, this.userName, this.password, agentUninstallCommand, true
               );
               returnStatusProp.put("EXECUTION_TRACERT", uninstallationResponse);
               uninstallationStatus = uninstallationResponse.getInt("EXECUTION_STATUS");
               if (uninstallationStatus == 20) {
                  logger.log(Level.INFO, "Agent not installed for uninstallation. Hence, trying to get old agentGUID from registry in : " + this.machineName);

                  try {
                     agentUninstallCommand = AgentNativeHandler.getUninstallString(this.machineName, this.domainName, this.getAgentDisplayName());
                  } catch (Exception var16) {
                     var16.printStackTrace();
                  }

                  if (agentUninstallCommand == null || agentUninstallCommand.equals("")) {
                     logger.log(Level.INFO, "Couldn't get the agentGUID from registry in : " + this.machineName + ". Hence cancelling execution.");
                     returnStatusProp.put("UNINSTALLATION_STATUS", 7);
                     returnStatusProp.put("EXECUTION_STATUS", 7);
                     return returnStatusProp;
                  }

                  logger.log(
                     Level.INFO, "Agent uninstall command execution started again in : " + this.machineName + " and the command is : " + agentUninstallCommand
                  );
                  uninstallationResponse = WindowsHandler.executeCommand(agentID, this.machineName, this.userName, this.password, agentUninstallCommand, true);
                  returnStatusProp.put("EXECUTION_TRACERT", uninstallationResponse);
                  uninstallationStatus = uninstallationResponse.getInt("EXECUTION_STATUS");
               }
            }

            if (uninstallationStatus != 16) {
               logger.log(Level.INFO, "Uninstallation failed in " + this.machineName);
               returnStatusProp.put("UNINSTALLATION_STATUS", uninstallationStatus);
               returnStatusProp.put("EXECUTION_STATUS", 7);
               break label143;
            }

            logger.log(Level.INFO, "Uninstallation successful in " + this.machineName);
            returnStatusProp.put("UNINSTALLATION_STATUS", 6);
            returnStatusProp.put("EXECUTION_STATUS", 6);
            if (this.setIsRestartNeededInMiddle) {
               boolean var25 = false;
            }

            String additionalParametersAsString = this.getMsiParametersAsString(this.additionalParameters);
            String agentInstallCommand = "";
            int installationStatus = 19;
            if (this.isMac()) {
               agentInstallCommand = "";
               SSHConnectionProvider sshConnectionProvider = this.createSession();
               installationStatus = sshConnectionProvider.executeCommand(agentInstallCommand).getExecutionStatusCode();
               this.destroySession(sshConnectionProvider);
            } else {
               agentInstallCommand = "msiexec.exe /i " + this.agentProperties.get("INSTALLATION_FILE_LOCATION") + " " + additionalParametersAsString + " /qn";
               logger.log(Level.INFO, "MSI Installation started in : " + this.machineName);
               JSONObject installationResponse = WindowsHandler.executeCommand(
                  agentID, this.machineName, this.userName, this.password, agentInstallCommand, true
               );
               returnStatusProp.put("EXECUTION_TRACERT", installationResponse);
               installationStatus = installationResponse.getInt("EXECUTION_STATUS");
            }

            if (installationStatus != 16) {
               logger.log(Level.INFO, "Installation failed in " + this.machineName);
               returnStatusProp.put("INSTALLATION_STATUS", installationStatus);
               returnStatusProp.put("EXECUTION_STATUS", 5);
               break label143;
            }

            logger.log(Level.INFO, "Installation successful in " + this.machineName);
            returnStatusProp.put("INSTALLATION_STATUS", 4);
            returnStatusProp.put("EXECUTION_STATUS", 4);
            if (!this.executePostActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PostAction execution failed in " + this.machineName);
               return returnStatusProp;
            }

            if (!this.restartNeeded) {
               break label143;
            }

            logger.log(Level.INFO, "Going to execute restart command in " + this.machineName);
            int restartStatus = this.restartWorkstation();
            logger.log(Level.INFO, "Restart operation finished in " + this.machineName + " restartStatus:" + restartStatus);
            returnStatusProp.put("RESTART_STATUS", restartStatus);
            if (restartStatus != 12) {
               break label143;
            }

            logger.log(Level.INFO, "Restart_Up failed in " + this.machineName);
            returnStatusProp.put("EXECUTION_STATUS", 12);
            var11 = returnStatusProp;
         } catch (Exception var17) {
            var17.printStackTrace();
            break label143;
         } finally {
            this.storeAgentExecutionStatus(returnStatusProp, "upgrade");
         }

         return var11;
      }

      logger.log(Level.INFO, "Upgradation finished in : " + this.machineName);
      return returnStatusProp;
   }
}
