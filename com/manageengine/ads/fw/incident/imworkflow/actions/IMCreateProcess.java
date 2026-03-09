package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.WMIUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;

public class IMCreateProcess extends IMBlockAction {
   private static final String SCRIPTNAME = "createProcess.vbs";

   @Override
   public void execute(HashMap input, Properties status) {
      try {
         String destinationDevice = (String)input.get("destinationDevice");
         String operation = (String)input.get("operation");
         String processCmd = (String)input.get("processCmd");
         String startDir = (String)input.get("startDir");
         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", destinationDevice);
         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         this.addExecutionAudit(
            2,
            rb.handleGetObject("ads.incident_workflow.process_on", new String[]{rb.getString("ads.incident_workflow.starting"), processCmd, destinationDevice})
         );
         startDir = startDir.length() == 0 ? null : startDir;
         String osName = new String();
         if (credentials != null && credentials.get("TYPE") != null) {
            osName = (String)credentials.get("TYPE");
         }

         if (CommonUtil.isSameHost(destinationDevice)) {
            osName = System.getProperty("os.name");
         }

         if (osName.toLowerCase().contains("windows")) {
            this.createWindowsProcess(credentials, destinationDevice, processCmd, startDir, status);
         } else {
            if (!osName.equalsIgnoreCase("Linux") && !osName.equalsIgnoreCase("Unix")) {
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, false);
            }

            this.createLinuxProcess(credentials, destinationDevice, processCmd, startDir, status);
         }
      } catch (Exception var10) {
         status.put("status", "false");
         this.addExecutionAudit(3, var10.getMessage());
         logger.log(Level.INFO, "", (Throwable)var10);
      }
   }

   private void createLinuxProcess(Properties credentials, String destinationDevice, String processCmd, String startDir, Properties status) throws Exception {
      String command = "";
      if (!processCmd.startsWith("nohup")) {
         command = "nohup " + processCmd;
      }

      if (CommonUtil.isSameHost(destinationDevice)) {
         HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, command, "");
         Integer exitCode = (Integer)resultMap.get("exitCode");
         ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
         if (exitCode == 0) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_started"));
            status.put("status", "true");
         } else {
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
         HashMap result = sshSession.changeDirExecuteCommand(command, startDir);
         sshSession.disconnect();
         int returnCode = (Integer)result.get("executionStatus");
         if (returnCode == 0) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_started"));
            status.put("status", "true");
         } else {
            new String();
            String errorMessage;
            if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
               errorMessage = (String)result.get("errorMessage");
               if (errorMessage.equalsIgnoreCase("SSH session timed out")) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_started"));
                  status.put("status", "true");
                  return;
               }
            } else {
               errorMessage = (String)result.get("output");
            }

            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + rb.getString(errorMessage));
            status.put("status", "false");
            if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
               Properties credentialDetails = new Properties();
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, true);
               if (credentials.get("USERNAME") != null && ((String)credentials.get("USERNAME")).length() != 0) {
                  this.createLinuxProcess(credentials, destinationDevice, processCmd, startDir, status);
               } else {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
               }
            }
         }
      }
   }

   private void createWindowsProcess(Properties credentials, String destinationDevice, String processCmd, String startDir, Properties status) throws Exception {
      HashMap resultMap = WMIUtil.createNewProcess("createProcess.vbs", credentials, destinationDevice, processCmd, startDir);
      boolean isExecuted = (Boolean)resultMap.get("status");
      if (isExecuted) {
         status.put("status", "true");
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.process_started"));
      } else {
         status.put("status", "false");
         String errorMessage = rb.getString("ads.incident_workflow.error_occured");
         if (resultMap.get("statusMessage") != null) {
            errorMessage = errorMessage + " " + rb.getString((String)resultMap.get("statusMessage"));
         }

         this.addExecutionAudit(3, errorMessage);
      }
   }
}
