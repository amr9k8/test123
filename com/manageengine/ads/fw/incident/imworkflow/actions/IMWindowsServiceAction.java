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

public class IMWindowsServiceAction extends IMBlockAction {
   private static final String SCRIPTNAME = "testService.vbs";
   private static final String TEST_SERVICE = "0";
   private static final String START_SERVICE = "1";
   private static final String STOP_SERVICE = "2";

   @Override
   public void execute(HashMap input, Properties status) {
      try {
         String operation = (String)input.get("operation");
         String serviceName = (String)input.get("serviceName");
         String destinationDevice = (String)input.get("destinationDevice");
         String osName = new String();
         String domainName = null;
         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", destinationDevice);
         if (input.get("domainName") != null) {
            credentialDetails.setProperty("domainName", (String)input.get("domainName"));
         }

         String operationReadable = this.getOperationReadable(operation);
         if (operationReadable.equals("ERROR")) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.unknown_operation"));
            return;
         }

         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         if (credentials != null && credentials.get("TYPE") != null) {
            osName = (String)credentials.get("TYPE");
         }

         if (CommonUtil.isSameHost(destinationDevice)) {
            osName = System.getProperty("os.name");
         }

         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.service_test_start", new String[]{operationReadable, serviceName}));
         if (osName.toLowerCase().contains("windows")) {
            this.doWindowsServiceAction(credentials, destinationDevice, operation, serviceName, status);
         } else {
            if (!osName.equalsIgnoreCase("Linux") && !osName.equalsIgnoreCase("Unix")) {
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, false);
            }

            this.doLinuxServiceAction(credentials, destinationDevice, operation, serviceName, status);
         }
      } catch (Exception var11) {
         status.put("status", "false");
         this.addExecutionAudit(3, var11.getMessage());
         logger.log(Level.INFO, "", (Throwable)var11);
      }
   }

   private void doLinuxServiceAction(Properties credentials, String destinationDevice, String operation, String serviceName, Properties status) throws Exception {
      String linuxCmd = this.getLinuxCommand(operation, serviceName);
      if (CommonUtil.isSameHost(destinationDevice)) {
         if (!operation.equals("0")) {
            HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "sudo systemctl show -p SubState " + serviceName, "");
            Integer exitCode = (Integer)resultMap.get("exitCode");
            ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
            if (exitCode == 0) {
               String outputMessage = resultArr.toString();
               String servcieStatus = outputMessage.substring(9, outputMessage.length()).toLowerCase();
               if (!servcieStatus.contains("running") && operation.equals("2")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.stopped"));
                  return;
               }

               if (servcieStatus.contains("running") && operation.equals("1")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.10"));
                  return;
               }
            } else if (operation.equals("2")) {
               status.put("status", "true");
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.stopped"));
               return;
            }
         }

         HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, linuxCmd, "");
         Integer exitCode = (Integer)resultMap.get("exitCode");
         ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
         if (exitCode == 0) {
            if (operation.equals("0")) {
               String outputMessagex = resultArr.toString();
               String servcieStatusx = outputMessagex.substring(9, outputMessagex.length()).toLowerCase();
               if (servcieStatusx.contains("running")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.0"));
               } else {
                  status.put("status", "true");
                  status.put("statusInternal", "false");
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.service_not_running"));
               }
            } else {
               boolean isExecutionSuccess = false;
               if (operation.equals("2")) {
                  if (this.testService(serviceName)) {
                     ProcessUtil.executeAndGetOutputAndExitCode(false, "sudo service " + serviceName + " stop", "");
                     if (this.testService(serviceName)) {
                        status.put("status", "true");
                        status.put("statusInternal", "false");
                        this.addExecutionAudit(3, rb.getString("ads.incident_workflow.service_not_stopped"));
                     } else {
                        isExecutionSuccess = true;
                     }
                  } else {
                     isExecutionSuccess = true;
                  }
               } else {
                  isExecutionSuccess = true;
               }

               if (isExecutionSuccess) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.0"));
               }
            }
         } else {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + resultArr.toString());
         }
      } else {
         String userName = credentials.getProperty("USERNAME");
         String password = credentials.getProperty("PASSWORD");
         if (password == null) {
            password = credentials.getProperty("AUTH_CHALLENGE");
         }

         Integer port = 22;
         if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
            port = Integer.parseInt((String)credentials.get("PORT"));
         }

         SSHConnectionProvider sshSession = new SSHConnectionProvider(destinationDevice, userName, password, port);
         sshSession.connect();
         if (!operation.equals("0")) {
            HashMap resultMap = sshSession.executeCommandGetOutput("sudo systemctl show -p SubState " + serviceName);
            int returnCode = (Integer)resultMap.get("executionStatus");
            if (returnCode == 0) {
               String outputMessagex = (String)resultMap.get("outputMessage");
               String servcieStatusx = outputMessagex.substring(9, outputMessagex.length()).toLowerCase();
               if (!servcieStatusx.contains("running") && operation.equals("2")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.stopped"));
                  return;
               }

               if (servcieStatusx.contains("running") && operation.equals("1")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.10"));
                  return;
               }
            } else if (operation.equals("2")) {
               status.put("status", "true");
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.stopped"));
               return;
            }
         }

         HashMap result = sshSession.executeCommandGetOutput(linuxCmd);
         int returnCode = (Integer)result.get("executionStatus");
         if (returnCode == 0) {
            if (operation.equals("0")) {
               String outputMessagexx = (String)result.get("outputMessage");
               String servcieStatusxx = outputMessagexx.substring(9, outputMessagexx.length()).toLowerCase();
               if (servcieStatusxx.contains("running")) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.0"));
               } else {
                  status.put("status", "true");
                  status.put("statusInternal", "false");
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.service_not_running"));
               }
            } else {
               boolean isExecutionSuccessx = false;
               if (operation.equals("2")) {
                  if (this.sshTestService(serviceName, sshSession)) {
                     sshSession.executeCommandGetOutput("sudo service " + serviceName + " stop");
                     if (this.sshTestService(serviceName, sshSession)) {
                        status.put("status", "true");
                        status.put("statusInternal", "false");
                        this.addExecutionAudit(3, rb.getString("ads.incident_workflow.service_not_stopped"));
                     } else {
                        isExecutionSuccessx = true;
                     }
                  } else {
                     isExecutionSuccessx = true;
                  }
               } else {
                  isExecutionSuccessx = true;
               }

               if (isExecutionSuccessx) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.win_service.status.0"));
               }
            }
         } else {
            new String();
            String var31;
            if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() != 0) {
               var31 = (String)result.get("errorMessage");
            } else {
               var31 = (String)result.get("outputMessage");
            }

            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + rb.getString(var31));
            status.put("status", "false");
            if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
               Properties credentialDetails = new Properties();
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, true);
               if (credentials.get("USERNAME") != null && ((String)credentials.get("USERNAME")).length() != 0) {
                  this.doLinuxServiceAction(credentials, destinationDevice, operation, serviceName, status);
               } else {
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
               }
            }
         }

         sshSession.disconnect();
      }
   }

   private void doWindowsServiceAction(Properties credentials, String destinationDevice, String operation, String serviceName, Properties status) {
      String userName = credentials.getProperty("USERNAME");
      String password = credentials.getProperty("PASSWORD");
      ArrayList<String> runtimeInputs = new ArrayList<>();
      StringBuilder command = new StringBuilder();
      command.append("\"" + System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + "testService.vbs" + "\"");
      command.append(" \"//Nologo\"");
      command.append(" \"/deviceName:" + destinationDevice + "\"");
      if (userName != null && userName.length() > 0) {
         command.append(" \"/userName:" + userName + "\"");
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
      command.append(" \"/ntServices:" + serviceName + "\"");
      ArrayList resultArr = ProcessUtil.executeAndGetOutput(false, "cscript", command.toString(), runtimeInputs);
      this.processOutput(resultArr, status, operation);
   }

   private boolean testService(String serviceName) {
      HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, "sudo systemctl show -p SubState " + serviceName, "");
      Integer exitCode = (Integer)resultMap.get("exitCode");
      if (exitCode == 0) {
         ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
         String outputMessage = resultArr.toString();
         String servcieStatus = outputMessage.substring(9, outputMessage.length()).toLowerCase();
         return servcieStatus.contains("running");
      } else {
         return false;
      }
   }

   private boolean sshTestService(String serviceName, SSHConnectionProvider sshSession) throws Exception {
      HashMap result = sshSession.executeCommandGetOutput("sudo systemctl show -p SubState " + serviceName);
      int returnCode = (Integer)result.get("executionStatus");
      if (returnCode == 0) {
         String outputMessage = (String)result.get("outputMessage");
         String servcieStatus = outputMessage.substring(9, outputMessage.length()).toLowerCase();
         return servcieStatus.contains("running");
      } else {
         return false;
      }
   }

   private String getLinuxCommand(String operationCode, String serviceName) {
      switch (operationCode) {
         case "0":
            return "sudo systemctl show -p SubState " + serviceName;
         case "1":
            return "sudo systemctl start " + serviceName;
         case "2":
            return "sudo systemctl stop " + serviceName;
         default:
            return "ERROR";
      }
   }

   private String getOperationReadable(String operationCode) {
      switch (operationCode) {
         case "0":
            return rb.getString("ads.incident_workflow.testing");
         case "1":
            return rb.getString("ads.incident_workflow.starting");
         case "2":
            return rb.getString("ads.incident_workflow.stopping");
         default:
            return "ERROR";
      }
   }

   protected void processOutput(ArrayList resultArr, Properties status, String operation) {
      String resultStr = resultArr.toString();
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
         if (resultArr == null || resultArr.size() == 0 || !((String)resultArr.get(0)).startsWith("Service_Count:")) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.win_service_no_service"));
            return;
         }

         int count = Integer.parseInt(((String)resultArr.get(0)).substring("Service_Count:".length()));
         if (count < 1) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.win_service_no_service"));
            return;
         }

         Matcher m = Pattern.compile("(.*):(.*):Ret_Code:([\\d]+) - (.*)").matcher((String)resultArr.get(1));
         if (m.find()) {
            if (Integer.parseInt(m.group(3)) == 0) {
               this.addExecutionAudit(2, rb.getString(m.group(4)));
               status.put("status", "true");
            } else if (operation.equals("0") && Integer.parseInt(m.group(3)) == 1) {
               this.addExecutionAudit(2, rb.getString(m.group(4)));
               status.put("status", "true");
               status.put("statusInternal", "false");
            } else if (!operation.equals("0") && Integer.parseInt(m.group(3)) == 10) {
               this.addExecutionAudit(2, rb.getString(m.group(4)));
               status.put("status", "true");
            } else {
               this.addExecutionAudit(3, rb.getString(m.group(4)));
               status.put("status", "false");
            }
         }
      }
   }
}
