package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class UninstallationTask extends AgentTask {
   private String agentGUID = null;

   public UninstallationTask(Properties workstationProp, Properties agentProperties) {
      super(workstationProp, agentProperties);
      String objectGUID = workstationProp.getProperty("OBJECT_GUID");
      this.agentGUID = agentProperties.getProperty("AGENT_GUID");
   }

   @Override
   public Hashtable execute() {
      return this.uninstall();
   }

   private Hashtable uninstall() {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      logger.log(Level.INFO, "Uninstallation started in : " + this.machineName);
      Hashtable<String, Object> returnStatusProp = new Hashtable<>();
      returnStatusProp.put("EXECUTION_STATUS", 7);

      label108: {
         Hashtable var7;
         try {
            if (!this.executePreActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PreAction failed in " + this.machineName + " and further operations are cancelled.");
               return returnStatusProp;
            }

            String additionalParametersAsString = this.getMsiParametersAsString(this.additionalParameters);
            String agentUninstallCommand = "";
            int uninstallationStatus = 19;
            if (this.isMac()) {
               agentUninstallCommand = "";
               SSHConnectionProvider sshConnectionProvider = this.createSession();
               uninstallationStatus = sshConnectionProvider.executeCommand(agentUninstallCommand).getExecutionStatusCode();
               this.destroySession(sshConnectionProvider);
            } else {
               if (this.agentGUID == null || this.agentGUID.equals("")) {
                  logger.log(Level.INFO, "The agentGUID for the configured agent is null. Hence cancelling execution.");
                  returnStatusProp.put("UNINSTALLATION_STATUS", 7);
                  returnStatusProp.put("EXECUTION_STATUS", 7);
                  return returnStatusProp;
               }

               agentUninstallCommand = "msiexec.exe /x " + this.agentGUID + " " + additionalParametersAsString + " /qn /norestart";
               logger.log(Level.INFO, "Agent uninstall command execution started in : " + this.machineName);
               JSONObject unintallationResponse = WindowsHandler.executeCommand(
                  Long.parseLong(this.agentProperties.getProperty("AGENT_ID")), this.machineName, this.userName, this.password, agentUninstallCommand, true
               );
               returnStatusProp.put("EXECUTION_TRACERT", unintallationResponse);
               uninstallationStatus = unintallationResponse.getInt("EXECUTION_STATUS");
            }

            if (uninstallationStatus != 16) {
               logger.log(Level.INFO, "Uninstallation failed in " + this.machineName);
               returnStatusProp.put("UNINSTALLATION_STATUS", uninstallationStatus);
               returnStatusProp.put("EXECUTION_STATUS", 7);
               break label108;
            }

            logger.log(Level.INFO, "Uninstallation successful in " + this.machineName);
            returnStatusProp.put("UNINSTALLATION_STATUS", 6);
            returnStatusProp.put("EXECUTION_STATUS", 6);
            if (!this.executePostActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PostAction execution failed in " + this.machineName);
               return returnStatusProp;
            }

            if (!this.restartNeeded) {
               break label108;
            }

            logger.log(Level.INFO, "Going to execute restart command in " + this.machineName);
            int restartStatus = this.restartWorkstation();
            logger.log(Level.INFO, "Restart operation finished in " + this.machineName + " restartStatus:" + restartStatus);
            returnStatusProp.put("RESTART_STATUS", restartStatus);
            if (restartStatus != 12) {
               break label108;
            }

            logger.log(Level.INFO, "Restart_Up failed in " + this.machineName);
            returnStatusProp.put("EXECUTION_STATUS", 12);
            var7 = returnStatusProp;
         } catch (Exception var11) {
            var11.printStackTrace();
            break label108;
         } finally {
            this.storeAgentExecutionStatus(returnStatusProp, "uninstall");
         }

         return var7;
      }

      logger.log(Level.INFO, "Uninstallation finished in : " + this.machineName);
      return returnStatusProp;
   }
}
