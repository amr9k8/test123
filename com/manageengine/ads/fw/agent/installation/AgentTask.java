package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class AgentTask {
   protected String machineName = null;
   protected String workstationGUID = "";
   protected String domainName = null;
   protected String userName = null;
   protected String password = null;
   protected String os = null;
   protected String workstationIP = "";
   protected RemoteCommand preActions = null;
   protected RemoteCommand postActions = null;
   protected boolean restartNeeded = false;
   protected Properties agentProperties = null;
   protected HashMap additionalParameters = null;
   protected String executionStatus = "";
   protected int generationID;
   protected Properties workstationProp = null;
   protected int port = 22;

   protected SSHConnectionProvider createSession() throws Exception {
      SSHConnectionProvider sshSession = null;

      try {
         sshSession = new SSHConnectionProvider(this.machineName, this.userName, this.password, this.port);
         sshSession.connect();
         return sshSession;
      } catch (Exception var3) {
         this.destroySession(sshSession);
         throw var3;
      }
   }

   protected void destroySession(SSHConnectionProvider sshSession) {
      sshSession.disconnect();
   }

   protected AgentTask(Properties workstationProp, Properties agentProperties) {
      this.machineName = workstationProp.getProperty("WORKSTATION_NAME");
      this.workstationGUID = workstationProp.getProperty("OBJECT_GUID");
      this.domainName = workstationProp.getProperty("DOMAIN_NAME");
      this.userName = workstationProp.getProperty("USERNAME");
      this.password = workstationProp.getProperty("PASSWORD");
      this.os = workstationProp.getProperty("OS");
      this.workstationIP = workstationProp.getProperty("WORKSTATION_IP");
      this.agentProperties = agentProperties;
      this.workstationProp = workstationProp;
   }

   public abstract Hashtable execute();

   public void setPreActions(RemoteCommand preActions) {
      this.preActions = preActions;
   }

   public void setPostActions(RemoteCommand postActions) {
      this.postActions = postActions;
   }

   public void setAdditionalParameters(HashMap additionalParameters) {
      this.additionalParameters = additionalParameters;
   }

   public void setIsRestartNeeded(boolean restartNeeded) {
      this.restartNeeded = restartNeeded;
   }

   public void setGenerationID(int generationID) {
      this.generationID = generationID;
   }

   public String getWorkstationGUID() {
      return this.workstationGUID;
   }

   public int getGenerationID() {
      return this.generationID;
   }

   public static int executionTaskResult(String errorMessage, String outputMessage) {
      if ((errorMessage == null || errorMessage.equals("")) && outputMessage.indexOf("Remote command returned 0(0x0)") != -1) {
         return 16;
      } else if (outputMessage.indexOf("Initiating Connection to Remote Service . . .  Failed") != -1) {
         return 17;
      } else if (outputMessage.indexOf("Remote command returned 1638") != -1) {
         return 18;
      } else if (outputMessage.indexOf("1605(0x645)") != -1) {
         return 20;
      } else if (outputMessage.indexOf("3010") != -1) {
         return 22;
      } else if (outputMessage.indexOf("Remote command returned 13") != -1) {
         return 23;
      } else if (outputMessage.indexOf("Remote command returned 87") != -1) {
         return 24;
      } else if (outputMessage.indexOf("1601") != -1) {
         return 25;
      } else if (outputMessage.indexOf("1602") != -1) {
         return 26;
      } else if (outputMessage.indexOf("1603") != -1) {
         return 27;
      } else if (outputMessage.indexOf("1604") != -1) {
         return 28;
      } else if (outputMessage.indexOf("1606") != -1) {
         return 29;
      } else if (outputMessage.indexOf("1607") != -1) {
         return 30;
      } else if (outputMessage.indexOf("1608") != -1) {
         return 31;
      } else if (outputMessage.indexOf("1609") != -1) {
         return 32;
      } else if (outputMessage.indexOf("1610") != -1) {
         return 33;
      } else if (outputMessage.indexOf("1611") != -1) {
         return 34;
      } else if (outputMessage.indexOf("1612") != -1) {
         return 35;
      } else if (outputMessage.indexOf("1613") != -1) {
         return 36;
      } else if (outputMessage.indexOf("1614") != -1) {
         return 37;
      } else if (outputMessage.indexOf("1615") != -1) {
         return 38;
      } else if (outputMessage.indexOf("1616") != -1) {
         return 39;
      } else if (outputMessage.indexOf("1618") != -1) {
         return 40;
      } else if (outputMessage.indexOf("1619") != -1) {
         return 41;
      } else if (outputMessage.indexOf("1620") != -1) {
         return 42;
      } else if (outputMessage.indexOf("1621") != -1) {
         return 43;
      } else if (outputMessage.indexOf("1622") != -1) {
         return 44;
      } else if (outputMessage.indexOf("1623") != -1) {
         return 45;
      } else if (outputMessage.indexOf("1624") != -1) {
         return 46;
      } else if (outputMessage.indexOf("1625") != -1) {
         return 47;
      } else if (outputMessage.indexOf("1626") != -1) {
         return 48;
      } else if (outputMessage.indexOf("1627") != -1) {
         return 49;
      } else if (outputMessage.indexOf("1628") != -1) {
         return 50;
      } else if (outputMessage.indexOf("1629") != -1) {
         return 51;
      } else if (outputMessage.indexOf("1630") != -1) {
         return 52;
      } else if (outputMessage.indexOf("1631") != -1) {
         return 53;
      } else if (outputMessage.indexOf("1632") != -1) {
         return 54;
      } else if (outputMessage.indexOf("1633") != -1) {
         return 55;
      } else if (outputMessage.indexOf("1634") != -1) {
         return 56;
      } else if (outputMessage.indexOf("1635") != -1) {
         return 57;
      } else if (outputMessage.indexOf("1636") != -1) {
         return 58;
      } else if (outputMessage.indexOf("1637") != -1) {
         return 59;
      } else if (outputMessage.indexOf("1639") != -1) {
         return 60;
      } else if (outputMessage.indexOf("1640") != -1) {
         return 61;
      } else if (outputMessage.indexOf("1641") != -1) {
         return 62;
      } else if (outputMessage.indexOf("1642") != -1) {
         return 63;
      } else {
         return errorMessage.indexOf("timeExceeds") != -1 ? 21 : 19;
      }
   }

   protected boolean executePreActionTasks(Hashtable<String, Object> returnStatusProp) throws Exception {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      if (this.preActions != null) {
         logger.log(Level.INFO, "PreActions execution started in : " + this.machineName);
         ArrayList preActionExecutionStatus = new ArrayList();
         int returnedPreActionStatus = this.processRemoteProcessExecutionTasks(this.preActions, preActionExecutionStatus);
         returnStatusProp.put("PREACTION_STATUS", preActionExecutionStatus);
         if (returnedPreActionStatus == 0) {
            returnStatusProp.put("EXECUTION_STATUS", 1);
            return false;
         }
      }

      return true;
   }

   protected boolean executePostActionTasks(Hashtable<String, Object> returnStatusProp) throws Exception {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      if (this.postActions != null) {
         logger.log(Level.INFO, "PostActions execution started in : " + this.machineName);
         ArrayList postActionExecutionStatus = new ArrayList();
         int returnedPostActionStatus = this.processRemoteProcessExecutionTasks(this.postActions, postActionExecutionStatus);
         returnStatusProp.put("POSTACTION_STATUS", postActionExecutionStatus);
         if (returnedPostActionStatus == 0) {
            returnStatusProp.put("EXECUTION_STATUS", 3);
            return false;
         }
      }

      return true;
   }

   protected boolean isAgentInstalled() {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      String agentGUID = this.agentProperties.getProperty("AGENT_GUID");
      String agentDisplayName = this.agentProperties.getProperty("AGENT_DISPLAY_NAME");
      String outputMessage = null;

      try {
         outputMessage = AgentNativeHandler.getUninstallString(this.workstationProp, this.domainName, agentDisplayName);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return outputMessage != null && outputMessage.contains(agentGUID);
   }

   protected int restartWorkstation() {
      int applyRestartStatus = 10;
      Long agentID = Long.parseLong(this.agentProperties.getProperty("AGENT_ID"));

      try {
         if (this.isMac()) {
            SSHConnectionProvider sshConnectionProvider = this.createSession();
            applyRestartStatus = sshConnectionProvider.executeCommand("").getExecutionStatusCode();
            this.destroySession(sshConnectionProvider);
         } else {
            JSONObject executionCmdStatus = WindowsHandler.executeCommand(agentID, this.machineName, this.userName, this.password, "shutdown /t 0 /r /f", true);
            applyRestartStatus = executionCmdStatus.getInt("EXECUTION_STATUS");
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         return applyRestartStatus;
      }

      if (applyRestartStatus != 16) {
         return 10;
      } else {
         InetAddress dcInetAddr = null;

         try {
            dcInetAddr = InetAddress.getByName(this.machineName);
         } catch (UnknownHostException var9) {
            return 10;
         }

         int restartWaitTime = 900;
         int currentElapsedTime = 0;

         try {
            while (dcInetAddr.isReachable(15000)) {
               currentElapsedTime += 15;
               if (currentElapsedTime > restartWaitTime) {
                  return 11;
               }
            }

            while (!dcInetAddr.isReachable(15000)) {
               currentElapsedTime += 15;
               if (currentElapsedTime > restartWaitTime) {
                  return 12;
               }
            }

            return 13;
         } catch (IOException var7) {
            var7.printStackTrace();
            return 12;
         } catch (Exception var8) {
            var8.printStackTrace();
            return 10;
         }
      }
   }

   protected int processRemoteProcessExecutionTasks(RemoteCommand executionTaskObj, ArrayList executionStatusList) throws Exception {
      Logger logger = Logger.getLogger("ADSAgentInstall");
      Long agentID = Long.parseLong(this.agentProperties.getProperty("AGENT_ID"));
      if (executionTaskObj.isToUseCustomizedCode()) {
         int executionStatus = 0;

         try {
            logger.log(Level.INFO, "Custom code going to be called for the Preactions in " + this.machineName);
            executionStatus = executionTaskObj.executeCustomizedCode();
            executionStatusList.add("Customized code called successfully. ");
         } catch (Exception var13) {
            executionStatusList.add("Customized code execution failed. ");
            var13.printStackTrace();
         }

         return executionStatus;
      } else {
         ArrayList<RemoteCommand.ExecutionTask> executionTasks = executionTaskObj.getExecutionTasks(this.os);
         logger.log(Level.INFO, "Pre/Post actions execution started in " + this.machineName);

         for (int i = 0; i < executionTasks.size(); i++) {
            if (executionTasks.get(i).operation == 0) {
               String filename = executionTasks.get(i).value1;
               String locationInWorkstation = executionTasks.get(i).value2;
               int returnStatus = 19;
               if (this.isMac()) {
                  SSHConnectionProvider sshConnectionProvider = this.createSession();
                  returnStatus = sshConnectionProvider.putFile(filename, locationInWorkstation);
                  this.destroySession(sshConnectionProvider);
               } else {
                  try {
                     JSONObject copyTaskStatus = WindowsHandler.copyFileToWorkstation(
                        agentID, this.machineName, this.userName, this.password, filename, locationInWorkstation, true
                     );
                     returnStatus = copyTaskStatus.getInt("EXECUTION_STATUS");
                  } catch (Exception var16) {
                     var16.printStackTrace();
                  }
               }

               if (returnStatus == 16) {
                  logger.log(Level.INFO, "Copied " + filename + " to the location " + locationInWorkstation + ". ");
                  executionStatusList.add("Copied " + filename + " to the location " + locationInWorkstation + ". ");
               } else {
                  executionStatusList.add("Copy task failed(" + filename + " to the location " + locationInWorkstation + "). ");
                  if (executionTasks.get(i).isStopExecutionOnFailure) {
                     logger.log(
                        Level.INFO, "Copy task failed (" + filename + " to the location " + locationInWorkstation + "). Going to stop further execution. "
                     );
                     return 0;
                  }

                  logger.log(Level.INFO, "Copy task failed(" + filename + " to the location " + locationInWorkstation + "). ");
               }
            } else if (executionTasks.get(i).operation == 1) {
               String commandToExecute = executionTasks.get(i).value1;
               int returnStatusx = 19;

               try {
                  if (this.isMac()) {
                     SSHConnectionProvider sshConnectionProvider = this.createSession();
                     returnStatusx = sshConnectionProvider.executeCommand(commandToExecute).getExecutionStatusCode();
                     this.destroySession(sshConnectionProvider);
                  } else {
                     JSONObject executionCmdStatus = WindowsHandler.executeCommand(
                        agentID, this.machineName, this.userName, this.password, commandToExecute, true
                     );
                     returnStatusx = executionCmdStatus.getInt("EXECUTION_STATUS");
                  }
               } catch (Exception var15) {
                  var15.printStackTrace();
               }

               if (returnStatusx == 16) {
                  logger.log(Level.INFO, "Executed the command (" + commandToExecute + ") successfully. ");
                  executionStatusList.add("Executed the command (" + commandToExecute + ") successfully. ");
               } else {
                  executionStatusList.add("Execution of the command (" + commandToExecute + ") failed. ");
                  if (executionTasks.get(i).isStopExecutionOnFailure) {
                     logger.log(Level.INFO, "Execution of the command (" + commandToExecute + ") failed. Going to stop further execution.");
                     return 0;
                  }

                  logger.log(Level.INFO, "Execution of the command (" + commandToExecute + ") failed.");
               }
            } else if (executionTasks.get(i).operation == 2) {
               String hKey = executionTasks.get(i).value1;
               String registryPath = executionTasks.get(i).value2;
               String key = executionTasks.get(i).value3;
               String value = executionTasks.get(i).value4;
               int returnStatusx = 19;
               if (InstallationUtil.isWindows(this.os)) {
                  returnStatusx = WindowsHandler.writeRegistry(this.machineName, this.domainName, this.userName, this.password, hKey, registryPath, key, value);
                  if (returnStatusx == 16) {
                     logger.log(Level.INFO, "write registry successful for " + hKey + "\\" + registryPath + "\\" + key + " and its value-" + value);
                     executionStatusList.add("write registry successful. ");
                  } else {
                     executionStatusList.add("write registry failed. ");
                     if (executionTasks.get(i).isStopExecutionOnFailure) {
                        logger.log(
                           Level.INFO,
                           "write registry failed for "
                              + hKey
                              + "\\"
                              + registryPath
                              + "\\"
                              + key
                              + " and its value-"
                              + value
                              + ". Going to stop further execution."
                        );
                        return 0;
                     }

                     logger.log(Level.INFO, "write registry failed for " + hKey + "\\" + registryPath + "\\" + key + " and its value-" + value + ".");
                  }
               }
            } else if (executionTasks.get(i).operation == 3) {
               String fileName = executionTasks.get(i).value1;
               int returnStatusx = 19;

               try {
                  if (this.isMac()) {
                     SSHConnectionProvider sshConnectionProvider = this.createSession();
                     returnStatusx = sshConnectionProvider.copyThenExecute(fileName);
                     this.destroySession(sshConnectionProvider);
                  } else {
                     JSONObject executionStatus = WindowsHandler.copyThenExecute(agentID, this.machineName, this.userName, this.password, fileName, true);
                     returnStatusx = executionStatus.optInt("EXECUTION_STATUS");
                  }
               } catch (Exception var14) {
                  var14.printStackTrace();
               }

               if (returnStatusx == 16) {
                  logger.log(Level.INFO, "The file " + fileName + " copied and executed successfully.");
                  executionStatusList.add("Remote file execution successful. ");
               } else {
                  executionStatusList.add("Remote file execution failed. ");
                  if (executionTasks.get(i).isStopExecutionOnFailure) {
                     logger.log(Level.INFO, "CopyThenExecute task failed for " + fileName + ". Going to stop further execution.");
                     return 0;
                  }

                  logger.log(Level.INFO, "CopyThenExecute task failed for " + fileName + ".");
               }
            }
         }

         return 2;
      }
   }

   protected String getMsiParametersAsString(HashMap additionalParameters) {
      String paramString = "";
      if (additionalParameters != null) {
         for (int i = 0; i < additionalParameters.size(); i++) {
            paramString = paramString + additionalParameters.get(i) + " ";
         }
      }

      return paramString;
   }

   protected int storeAgentExecutionStatus(Hashtable<String, Object> returnStatusProp, String operation) {
      try {
         Integer executionStatus = (Integer)returnStatusProp.get("EXECUTION_STATUS");
         boolean isSuccessOperation = false;
         String statusMessage = "";
         if (executionStatus == 4) {
            isSuccessOperation = true;
         } else if (executionStatus == 5) {
            isSuccessOperation = false;
            statusMessage = String.valueOf(returnStatusProp.get("INSTALLATION_STATUS"));
         } else if (executionStatus == 6) {
            isSuccessOperation = true;
         } else if (executionStatus == 7) {
            isSuccessOperation = false;
            statusMessage = String.valueOf(returnStatusProp.get("UNINSTALLATION_STATUS"));
         } else if (executionStatus == 1) {
            isSuccessOperation = false;
            statusMessage = String.valueOf(1);
         } else if (executionStatus == 3) {
            isSuccessOperation = true;
            statusMessage = String.valueOf(3);
         } else if (executionStatus == 12) {
            isSuccessOperation = true;
            statusMessage = String.valueOf(12);
         }

         InstallationUtil.addAgentExecutionStatus(
            this.workstationProp, this.agentProperties.getProperty("AGENT_ID"), operation, isSuccessOperation, statusMessage
         );
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return 0;
   }

   protected boolean isMac() {
      return InstallationUtil.isMac(this.os);
   }

   protected String getAgentDisplayName() {
      return this.agentProperties.getProperty("AGENT_DISPLAY_NAME");
   }
}
