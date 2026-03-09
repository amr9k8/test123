package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class IMWindowsAdminTask extends IMBlockAction {
   private static final String SCRIPTNAME = "restartServer.vbs";
   private static final int LOG_OFF = 0;
   private static final int SHUTDOWN = 1;
   private static final int RESTART = 2;
   private static final int FORCE_LOG_OFF = 4;
   private static final int FORCE_SHUTDOWN = 5;
   private static final int FORCE_RESTART = 6;
   private static final boolean EXECUTE_LOCAL_WORKFLOW = Boolean.parseBoolean(CommonUtil.getProductParamValue("EXECUTE_LOCAL_WORKFLOW"));

   @Override
   public void execute(HashMap input, Properties status) {
      try {
         ArrayList<String> runtimeInputs = new ArrayList<>();
         String shutDownOption = (String)input.get("shutDownOption");
         String isForced = (String)input.get("isForced");
         String destinationDevice = (String)input.get("destinationDevice");
         String hostOs = (String)input.get("hostOs");
         Integer operation = Integer.parseInt(shutDownOption);
         operation = Boolean.parseBoolean(isForced) ? operation + 4 : operation;
         String password = null;
         String operationReadable = this.getOperationReadable(operation);
         if (operationReadable.equals("ERROR")) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.unknown_operation"));
            return;
         }

         if (com.manageengine.ads.fw.util.CommonUtil.isSameHost(destinationDevice) && !EXECUTE_LOCAL_WORKFLOW) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.cannot_perform_localhost", new String[]{operationReadable}));
            return;
         }

         if (hostOs.equalsIgnoreCase("windows")) {
            Properties credentialDetails = new Properties();
            credentialDetails.setProperty("credentialType", "windows");
            credentialDetails.setProperty("destinationDevice", destinationDevice);
            if (input.get("domainName") != null) {
               credentialDetails.setProperty("domainName", (String)input.get("domainName"));
            }

            Properties credentials = IMUtil.getCredentials(credentialDetails, false);
            StringBuilder command = new StringBuilder();
            command.append(
               "\"" + System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + "restartServer.vbs" + "\""
            );
            command.append(" \"//Nologo\"");
            command.append(" \"/deviceName:" + destinationDevice + "\"");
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

            command.append(" \"/operation:" + operation + "\"");
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.windows_device_operation", new String[]{operationReadable, destinationDevice}));
            if (com.manageengine.ads.fw.util.CommonUtil.isSameHost(destinationDevice)) {
               try {
                  Thread.sleep(60000L);
               } catch (Exception var15) {
                  logger.log(Level.INFO, "Thread sleep interrupted while executing IMWindowsAdminTask", (Throwable)var15);
               }
            }

            HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "cscript", command.toString(), runtimeInputs);
            this.processOutput(resultMap, status, operation);
         } else if (hostOs.equalsIgnoreCase("linux")) {
            this.shutdownLinux(destinationDevice, operation, status);
         }
      } catch (Exception var16) {
         status.put("status", "false");
         this.addExecutionAudit(3, var16.getMessage());
         logger.log(Level.INFO, "", (Throwable)var16);
      }
   }

   private void shutdownLinux(String destinationDevice, int operation, Properties status) throws Exception {
      Properties credentialDetails = new Properties();
      credentialDetails.setProperty("credentialType", "linux");
      credentialDetails.setProperty("destinationDevice", destinationDevice);
      Properties credentials = IMUtil.getCredentials(credentialDetails, false);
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
      String linuxDistribution = sshSession.getLinuxDistribution();
      String command = "poweroff";
      if (linuxDistribution.equalsIgnoreCase("freebsd")) {
         switch (operation) {
            case 2:
            case 6:
               command = "reboot";
         }
      } else {
         switch (operation) {
            case 2:
               command = "reboot";
            case 3:
            case 4:
            default:
               break;
            case 5:
               command = "poweroff -f";
               break;
            case 6:
               command = "reboot -f";
         }
      }

      this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.executing_command_on_machine", new String[]{command, destinationDevice}));
      HashMap result = sshSession.initAndExecuteCommand(command);
      int executionStatus = (Integer)result.get("executionStatus");
      if (executionStatus == 0) {
         status.put("status", "true");
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed"));
      } else {
         new String();
         String errorMessage;
         if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
            errorMessage = (String)result.get("errorMessage");
         } else {
            errorMessage = (String)result.get("outputMessage");
         }

         status.put("status", "false");
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + rb.getString(errorMessage));
         if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
            credentials = IMUtil.getCredentials(credentialDetails, true);
            if (credentials == null || credentials.get("USERNAME") == null || ((String)credentials.get("USERNAME")).length() == 0) {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
               return;
            }

            userName = credentials.getProperty("USERNAME");
            password = credentials.getProperty("PASSWORD");
            if (password == null) {
               password = credentials.getProperty("AUTH_CHALLENGE");
            }

            SSHConnectionProvider sshSession1 = new SSHConnectionProvider(destinationDevice, userName, password, port);
            sshSession1.connect();
            result = sshSession1.executeCommandGetOutput(command);
            sshSession1.disconnect();
            if ((Integer)result.get("executionStatus") == 0) {
               status.put("status", "true");
               this.addExecutionAudit(2, rb.getString((String)result.get("outputMessage")));
            } else {
               status.put("status", "false");
               if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
                  errorMessage = (String)result.get("errorMessage");
               } else {
                  errorMessage = (String)result.get("outputMessage");
               }

               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + rb.getString(errorMessage));
            }

            sshSession.disconnect();
         }
      }
   }

   private String getOperationReadable(int operationCode) {
      switch (operationCode) {
         case 0:
            return rb.getString("ads.incident_workflow.log_off");
         case 1:
            return rb.getString("ads.incident_workflow.shutdown");
         case 2:
            return rb.getString("ads.incident_workflow.restart");
         case 3:
         default:
            return "ERROR";
         case 4:
            return rb.getString("ads.incident_workflow.log_off_force");
         case 5:
            return rb.getString("ads.incident_workflow.shutdown_force");
         case 6:
            return rb.getString("ads.incident_workflow.restart_force");
      }
   }

   protected void processOutput(HashMap resultMap, Properties status, int operation) {
      ArrayList resultArr = (ArrayList)resultMap.get("messages");
      String resultStr = resultArr.toString();
      String errorStr = ((ArrayList)resultMap.get("errorMessage")).toString();
      int exitCode = (Integer)resultMap.get("exitCode");
      if (resultStr.indexOf("Error #") != -1 && resultStr.indexOf("Error #  NO INSTANCE") == -1) {
         new String();

         for (int i = 0; i < resultArr.size(); i++) {
            String result = (String)resultArr.get(i);
            if (result.indexOf("Error #") != -1 && result.indexOf("Error #  NO INSTANCE") == -1) {
               status.put("status", "false");
               this.addExecutionAudit(3, result);
               return;
            }
         }
      } else {
         if (errorStr.indexOf("restartServer.vbs(26, 3)") != -1 && operation == 0 && exitCode == 0) {
            status.put("status", "true");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_user_logged_in"));
            return;
         }

         if (resultArr != null && resultArr.size() != 0 && ((String)resultArr.get(0)).startsWith("Restart_Server:")) {
            Matcher m = Pattern.compile(": Ret Code:([\\d]+) - (.*)").matcher((String)resultArr.get(0));
            if (m.find()) {
               if (Integer.parseInt(m.group(1)) == 0) {
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed"));
                  status.put("status", "true");
               } else {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + m.group(1) + m.group(2));
                  status.put("status", "false");
               }
            }
         } else {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured"));
         }
      }
   }
}
