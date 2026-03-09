package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class InstallationTask extends AgentTask {
   public InstallationTask(Properties workstationProp, Properties agentProperties) {
      super(workstationProp, agentProperties);
   }

   @Override
   public Hashtable execute() {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      logger.log(Level.INFO, "Installation started in : " + this.machineName);
      Hashtable<String, Object> returnStatusProp = new Hashtable<>();
      returnStatusProp.put("EXECUTION_STATUS", 5);

      label100: {
         Hashtable var17;
         try {
            if (!this.executePreActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PreAction failed in " + this.machineName + " and further operations are cancelled.");
               return returnStatusProp;
            }

            String agentInstallCommand = "";
            int installationStatus = 19;
            if (this.isMac()) {
               agentInstallCommand = "";
               String additionalParametersAsString = this.getMsiParametersAsString(this.additionalParameters);
               SSHConnectionProvider sshConnectionProvider = this.createSession();
               installationStatus = sshConnectionProvider.executeCommand(agentInstallCommand).getExecutionStatusCode();
               this.destroySession(sshConnectionProvider);
            } else if (InstallationUtil.isWindows(this.os)) {
               if (!this.isAgentInstalled()) {
                  if (this.additionalParameters == null) {
                     this.additionalParameters = new HashMap();
                     this.additionalParameters.put("INSTALLATION_FILE_LOCATION", this.agentProperties.get("INSTALLATION_FILE_LOCATION"));
                  }

                  JSONObject installationResponse = WindowsHandler.installMsi(
                     Long.parseLong(this.agentProperties.getProperty("AGENT_ID")),
                     this.machineName,
                     this.userName,
                     this.password,
                     this.additionalParameters,
                     true
                  );
                  returnStatusProp.put("EXECUTION_TRACERT", installationResponse);
                  installationStatus = installationResponse.getInt("EXECUTION_STATUS");
               } else {
                  installationStatus = 18;
               }
            }

            if (installationStatus != 16) {
               logger.log(Level.INFO, "Installation failed in " + this.machineName);
               returnStatusProp.put("INSTALLATION_STATUS", installationStatus);
               returnStatusProp.put("EXECUTION_STATUS", 5);
               break label100;
            }

            logger.log(Level.INFO, "Installation successful in " + this.machineName);
            returnStatusProp.put("INSTALLATION_STATUS", 4);
            returnStatusProp.put("EXECUTION_STATUS", 4);
            if (!this.executePostActionTasks(returnStatusProp)) {
               logger.log(Level.INFO, "PostAction execution failed in " + this.machineName);
               return returnStatusProp;
            }

            if (!this.restartNeeded) {
               break label100;
            }

            logger.log(Level.INFO, "Going to execute restart command in " + this.machineName);
            int restartStatus = this.restartWorkstation();
            logger.log(Level.INFO, "Restart operation finished in " + this.machineName + " restartStatus:" + restartStatus);
            returnStatusProp.put("RESTART_STATUS", restartStatus);
            if (restartStatus != 12) {
               break label100;
            }

            logger.log(Level.INFO, "Restart_Up failed in " + this.machineName);
            returnStatusProp.put("EXECUTION_STATUS", 12);
            var17 = returnStatusProp;
         } catch (Exception var10) {
            var10.printStackTrace();
            break label100;
         } finally {
            this.storeAgentExecutionStatus(returnStatusProp, "install");
         }

         return var17;
      }

      logger.log(Level.INFO, "Installation finished in : " + this.machineName);
      return returnStatusProp;
   }
}
