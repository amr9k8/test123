package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IMProcessTask extends IMBlockAction {
   private static final String SCRIPTNAME = "processTask.vbs";
   private static final String TEST_PROCESS = "0";
   private static final String STOP_PROCESS = "1";

   @Override
   public void execute(HashMap input, Properties status) {
      try {
         String operation = (String)input.get("operation");
         String destinationDevice = (String)input.get("destinationDevice");
         String processName = (String)input.get("processName");
         String arguments = null;
         String path = null;
         if (input.get("arguments") != null) {
            arguments = (String)input.get("arguments");
         }

         if (input.get("path") != null) {
            path = (String)input.get("path");
         }

         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", destinationDevice);
         String operationReadable = this.getOperationReadable(operation);
         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         String osName = new String();
         if (credentials != null && credentials.get("TYPE") != null) {
            osName = (String)credentials.get("TYPE");
         }

         if (CommonUtil.isSameHost(destinationDevice)) {
            osName = System.getProperty("os.name");
         }

         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.process_on", new String[]{operationReadable, processName, destinationDevice}));
         if (osName.toLowerCase().contains("windows")) {
            this.doWindowsProcessAction(credentials, destinationDevice, processName, arguments, path, operation, status);
         } else {
            if (!osName.equalsIgnoreCase("Linux") && !osName.equalsIgnoreCase("Unix")) {
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, false);
            }

            if (path != null) {
               this.doLinuxProcessAction(credentials, destinationDevice, processName, arguments, path, operation, status);
            } else {
               this.linuxProcessCheckPath(credentials, destinationDevice, processName, path, operation, status);
            }
         }
      } catch (Exception var12) {
         status.put("status", "false");
         logger.log(Level.INFO, "", (Throwable)var12);
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ": " + var12.getMessage());
      }
   }

   private void linuxProcessCheckPath(Properties credentials, String destinationDevice, String processName, String path, String operation, Properties status) throws Exception {
      boolean isLocalHost = CommonUtil.isSameHost(destinationDevice);
      Integer exitCode = 0;
      new HashMap();
      if (isLocalHost) {
         HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "pidof " + processName, "");
         exitCode = (Integer)resultMap.get("exitCode");
         if (exitCode == 0) {
            ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
            String outputMessage = resultArr.get(0);
            String[] pidArr = outputMessage.split(" ");
            boolean processFound = false;
            boolean errorPresent = false;

            for (int i = 0; i < pidArr.length; i++) {
               resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "pwdx " + pidArr[i], "");
               resultArr = (ArrayList<String>)resultMap.get("messages");
               outputMessage = resultArr.get(0);
               if (outputMessage.contains(path)) {
                  processFound = true;
                  if (operation.equals("0")) {
                     this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_running"));
                     status.put("status", "true");
                     return;
                  }

                  resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "kill " + pidArr[i], "");
                  exitCode = (Integer)resultMap.get("exitCode");
                  if (exitCode != 0) {
                     this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + (String)resultMap.get("outputMessage"));
                     status.put("status", "false");
                     errorPresent = true;
                  } else {
                     logger.log(Level.INFO, "Error in process task :: " + resultMap);
                  }
               }
            }

            if (!processFound) {
               status.put("status", "true");
               if (operation.equals("0")) {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
                  status.put("statusInternal", "false");
               } else if (operation.equals("1")) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.noactive_process"));
               }
            }

            if (processFound && !errorPresent) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
               status.put("status", "true");
            }
         } else if (operation.equals("0")) {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
            status.put("status", "true");
            status.put("statusInternal", "false");
         } else if (operation.equals("1")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.noactive_process"));
            status.put("status", "true");
         }
      } else {
         Integer port = 22;
         if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
            port = Integer.parseInt((String)credentials.get("PORT"));
         }

         String userName = credentials.getProperty("USERNAME");
         String password = credentials.getProperty("PASSWORD");
         if (password == null) {
            password = credentials.getProperty("AUTH_CHALLENGE");
         }

         SSHConnectionProvider sshSession = new SSHConnectionProvider(destinationDevice, userName, password, port);
         HashMap var25 = sshSession.initAndExecuteCommand("pidof " + processName);
         exitCode = (Integer)var25.get("executionStatus");
         if (exitCode == 0) {
            String outputMessage = (String)var25.get("outputMessage");
            String[] pidArr = outputMessage.split(" ");
            boolean processFound = false;
            boolean errorPresent = false;

            for (int ix = 0; ix < pidArr.length; ix++) {
               var25 = sshSession.executeCommandGetOutput("pwdx " + pidArr[ix]);
               outputMessage = (String)var25.get("outputMessage");
               if (outputMessage.contains(path)) {
                  processFound = true;
                  if (operation.equals("0")) {
                     this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_running"));
                     status.put("status", "true");
                     return;
                  }

                  var25 = sshSession.executeCommandGetOutput("kill " + pidArr[ix]);
                  exitCode = (Integer)var25.get("executionStatus");
                  if (exitCode != 0) {
                     this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + (String)var25.get("outputMessage"));
                     status.put("status", "false");
                     errorPresent = true;
                  } else {
                     logger.log(Level.INFO, "Error in process task :: " + var25);
                  }
               }
            }

            sshSession.disconnect();
            if (!processFound) {
               status.put("status", "true");
               if (operation.equals("0")) {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
                  status.put("statusInternal", "false");
               } else if (operation.equals("1")) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.noactive_process"));
               }
            }

            if (processFound && !errorPresent) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
               status.put("status", "true");
            }
         } else if (operation.equals("0")) {
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
            status.put("status", "true");
            status.put("statusInternal", "false");
         } else if (operation.equals("1")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.noactive_process"));
            status.put("status", "true");
         }
      }
   }

   private void doLinuxProcessAction(
      Properties credentials, String destinationDevice, String processName, String arguments, String path, String operation, Properties status
   ) throws Exception {
      String command = new String();
      switch (operation) {
         case "0":
            command = "pidof " + processName;
            break;
         case "1":
            command = "pkill " + processName;
      }

      if (CommonUtil.isSameHost(destinationDevice)) {
         new HashMap();
         Integer exitCode = 0;
         if (operation.equals("1")) {
            HashMap var18 = ProcessUtil.executeAndGetOutputAndExitCode(false, "pidof " + processName, "");
            exitCode = (Integer)var18.get("exitCode");
            if (exitCode != 0) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
               status.put("status", "true");
               return;
            }
         }

         HashMap var19 = ProcessUtil.executeAndGetOutputAndExitCode(false, command, "");
         exitCode = (Integer)var19.get("exitCode");
         ArrayList<String> resultArr = (ArrayList<String>)var19.get("messages");
         if (exitCode == 0) {
            if (operation.equals("0")) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_running"));
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
            }

            status.put("status", "true");
         } else {
            if (operation.equals("0")) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
               status.put("status", "true");
               status.put("statusInternal", "false");
               return;
            }

            status.put("status", "false");
            this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.error_code", new String[]{exitCode.toString()}) + ". " + resultArr.toString());
         }
      } else {
         Integer port = 22;
         if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
            port = Integer.parseInt((String)credentials.get("PORT"));
         }

         String userName = credentials.getProperty("USERNAME");
         String password = credentials.getProperty("PASSWORD");
         if (password == null) {
            password = credentials.getProperty("AUTH_CHALLENGE");
         }

         SSHConnectionProvider sshSession = new SSHConnectionProvider(destinationDevice, userName, password, port);
         HashMap result = sshSession.initAndExecuteCommand(command);
         sshSession.disconnect();
         int returnCode = (Integer)result.get("executionStatus");
         if (returnCode == 0) {
            if (operation.equals("0")) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_running"));
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
            }

            status.put("status", "true");
         } else {
            if (operation.equals("0")) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
               status.put("status", "true");
               status.put("statusInternal", "false");
               return;
            }

            new String();
            String errorMessage;
            if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
               errorMessage = (String)result.get("errorMessage");
            } else {
               errorMessage = (String)result.get("outputMessage");
            }

            if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + errorMessage);
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
            }

            status.put("status", "false");
            if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
               Properties credentialDetails = new Properties();
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, true);
               if (credentials.get("USERNAME") != null && ((String)credentials.get("USERNAME")).length() != 0) {
                  this.doLinuxProcessAction(credentials, destinationDevice, processName, arguments, path, operation, status);
               } else {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
               }
            }
         }
      }
   }

   private void doWindowsProcessAction(
      Properties credentials, String destinationDevice, String processName, String arguments, String path, String operation, Properties status
   ) {
      StringBuilder command = new StringBuilder();
      command.append("\"" + System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + "processTask.vbs" + "\"");
      command.append(" \"//Nologo\"");
      command.append(" \"/deviceName:" + destinationDevice + "\"");
      String password = null;
      ArrayList<String> runtimeInputs = new ArrayList<>();
      if (processName.contains("\\")) {
         processName = processName.substring(processName.lastIndexOf("\\") + 1);
      } else if (processName.contains("/")) {
         processName = processName.substring(processName.lastIndexOf("/") + 1);
      }

      if (credentials != null && !credentials.isEmpty() && credentials.get("USERNAME") != null) {
         command.append(" \"/userName:" + credentials.getProperty("USERNAME") + "\"");
         password = credentials.getProperty("PASSWORD");
         if (password != null && password.length() > 0) {
            command.append(" \"/runtimePassword\"");
            runtimeInputs.add(password);
         }
      } else {
         command.append(" \"/userName:no_login\"");
         command.append(" \"/password:no_login\"");
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
      }

      if (arguments != null && arguments.length() > 0) {
         command.append(" \"/arguments:" + arguments + "\"");
         command.append(" \"/matchArgs:true\"");
      } else {
         command.append(" \"/matchArgs:false\"");
      }

      if (path != null && path.length() > 0) {
         command.append(" \"/path:" + path + "\"");
         command.append(" \"/matchPath:true\"");
      } else {
         command.append(" \"/matchPath:false\"");
      }

      command.append(" \"/processName:" + processName + "\"");
      command.append(" \"/operation:" + operation + "\"");
      ArrayList resultArr = ProcessUtil.executeAndGetOutput(false, "cscript", command.toString(), runtimeInputs);
      String resultStr = resultArr.toString();
      if (resultStr.indexOf("Error #") != -1 && resultStr.indexOf("Error #  NO INSTANCE") == -1) {
         for (int i = 0; i < resultArr.size(); i++) {
            String result = (String)resultArr.get(i);
            if (result.indexOf("Error #") != -1 && result.indexOf("Error #  NO INSTANCE") == -1) {
               status.put("status", "false");
               this.addExecutionAudit(3, result);
               return;
            }
         }
      }

      int count = this.getCount(resultArr, 0, "Process_Count");
      switch (operation) {
         case "0":
            if (count == 0) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
               status.put("status", "true");
               status.put("statusInternal", "false");
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_running"));
               status.put("status", "true");
               status.put("statusInternal", "true");
            }
            break;
         case "1":
            if (count == 0) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.noactive_process"));
               status.put("status", "false");
            } else {
               int termCount = this.getCount(resultArr, resultArr.size() - 1, "Terminated_Count");
               if (termCount == count) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_stopped"));
                  status.put("status", "true");
               } else {
                  for (int ix = 1; ix < resultArr.size() - 1; ix++) {
                     this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + (String)resultArr.get(ix));
                  }

                  status.put("status", "true");
               }
            }
      }
   }

   protected int getCount(ArrayList resultArr, int index, String type) {
      if (resultArr.size() > index) {
         Matcher m = Pattern.compile(type + ":([\\d]+)").matcher((String)resultArr.get(index));
         if (m.find()) {
            return Integer.parseInt(m.group(1));
         }
      }

      return 0;
   }

   private String getOperationReadable(String operationCode) {
      switch (operationCode) {
         case "0":
            return rb.getString("ads.incident_workflow.testing");
         case "1":
            return rb.getString("ads.incident_workflow.stopping");
         default:
            return "ERROR";
      }
   }
}
