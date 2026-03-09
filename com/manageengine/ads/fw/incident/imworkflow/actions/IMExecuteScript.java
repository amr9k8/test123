package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.util.WMIUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Scanner;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;

public class IMExecuteScript extends IMBlockAction {
   private static final boolean EXECUTE_LOCAL_WORKFLOW = Boolean.parseBoolean(CommonUtil.getProductParamValue("EXECUTE_LOCAL_WORKFLOW"));

   @Override
   public synchronized void execute(HashMap input, Properties status) {
      try {
         String deviceName = (String)input.get("destinationDevice");
         String arguments = (String)input.get("arguments");
         String workingDir = (String)input.get("workingDir");
         String scriptType = (String)input.get("scriptType");
         Integer timeOut = Integer.parseInt((String)input.get("timeOut"));
         String scriptFileWithoutPath = (String)input.get("script");
         new Hashtable();
         String scriptFolder = System.getProperty("server.dir")
            + File.separator
            + "data"
            + File.separator
            + "imworkflow"
            + File.separator
            + "script"
            + File.separator;
         String scriptFileWithPath = scriptFolder + scriptFileWithoutPath.trim();
         File srcScriptFile = new File(scriptFileWithPath);
         String scriptFileName = srcScriptFile.getName();
         ArrayList<String> whitelistedPathList = new ArrayList<>();
         whitelistedPathList.add(scriptFolder);
         if (!SecurityFileUtil.isFilePathMatched(srcScriptFile, whitelistedPathList)) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.file_not_in_scripts_folder"));
            logger.info("File path not in scripts folder: " + scriptFileName);
            return;
         }

         if (!srcScriptFile.exists()) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.file_not_found"));
            logger.info("File Not Found: " + scriptFileName);
            return;
         }

         if (com.manageengine.ads.fw.util.CommonUtil.isSameHost(deviceName)) {
            if (EXECUTE_LOCAL_WORKFLOW) {
               this.executeScriptLocally(scriptType, srcScriptFile, scriptFileName, arguments, workingDir, timeOut, status);
            } else {
               status.put("status", "false");
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.localhost_execution_disabled"));
               logger.info("Script execution disabled on localhost: " + scriptFileName);
            }
         } else {
            StringBuilder argumentStr = new StringBuilder();
            if (arguments != null && arguments.length() > 0) {
               String[] argumentArr = arguments.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");

               for (int i = 0; i < argumentArr.length; i++) {
                  if (i != 0) {
                     argumentStr.append(" ");
                  }

                  argumentStr.append("\"" + argumentArr[i] + "\"");
               }
            }

            Properties credentialDetails = new Properties();
            credentialDetails.setProperty("destinationDevice", deviceName);
            String hostOs = (String)input.get("hostOs");
            credentialDetails.setProperty("credentialType", hostOs);
            String domainName = null;
            if (input.containsKey("domainName")) {
               domainName = (String)input.get("domainName");
               credentialDetails.setProperty("domainName", domainName);
            }

            Properties credentials = IMUtil.getCredentials(credentialDetails, false);
            if (credentials == null || credentials.isEmpty()) {
               status.put("status", "false");
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_credentials"));
               return;
            }

            String userName = null;
            String password = null;
            if (credentials.get("USERNAME") != null) {
               userName = credentials.getProperty("USERNAME");
               password = credentials.getProperty("PASSWORD");
               if (password == null) {
                  password = credentials.getProperty("AUTH_CHALLENGE");
               }
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
            }

            if (hostOs.equalsIgnoreCase("linux")) {
               int port = 22;
               if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
                  port = Integer.parseInt((String)credentials.get("PORT"));
               }

               SSHConnectionProvider sshSession = new SSHConnectionProvider(deviceName, userName, password, port);
               HashMap resultMap = sshSession.copyThenExecute(scriptFileName, scriptFileWithPath, workingDir, scriptType, argumentStr.toString(), timeOut);
               logger.log(Level.FINE, "Result of copy and execute with SSH :: " + resultMap);
               if ((Integer)resultMap.get("executionStatus") == 0) {
                  status.put("status", "true");
                  String auditMessage = rb.getString("ads.incident_workflow.executed") + ". " + rb.getString((String)resultMap.get("output"));
                  this.addExecutionAudit(2, auditMessage);
               } else {
                  status.put("status", "false");
                  this.addExecutionAudit(3, rb.getString((String)resultMap.get("output")));
                  if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
                     this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
                     credentials = IMUtil.getCredentials(credentialDetails, true);
                     if (credentials.get("USERNAME") == null || ((String)credentials.get("USERNAME")).length() == 0) {
                        this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
                        return;
                     }

                     userName = credentials.getProperty("USERNAME");
                     password = credentials.getProperty("PASSWORD");
                     if (password == null) {
                        password = credentials.getProperty("AUTH_CHALLENGE");
                     }

                     SSHConnectionProvider sshSessionCommCred = new SSHConnectionProvider(deviceName, userName, password, port);
                     resultMap = sshSessionCommCred.copyThenExecute(scriptFileName, scriptFileWithPath, workingDir, scriptType, argumentStr.toString(), timeOut);
                     sshSessionCommCred.disconnect();
                     logger.log(Level.FINE, "Result of copy and execute with SSH :: " + resultMap);
                     if ((Integer)resultMap.get("executionStatus") == 0) {
                        status.put("status", "true");
                        this.addExecutionAudit(2, rb.getString((String)resultMap.get("output")));
                     } else {
                        status.put("status", "false");
                        this.addExecutionAudit(3, rb.getString((String)resultMap.get("output")));
                     }
                  }
               }

               sshSession.disconnect();
            } else if (hostOs.equalsIgnoreCase("windows")) {
               String tempWorkingDir = "\\\\" + deviceName + "\\" + workingDir.replace(":", "$");
               String command = workingDir + "\\" + scriptFileName + " " + argumentStr.toString();
               if (!scriptType.equalsIgnoreCase("bat") && !scriptType.equalsIgnoreCase("exe")) {
                  if (scriptType.equalsIgnoreCase("cmd")) {
                     command = scriptType + " /c " + command;
                  } else {
                     command = scriptType + " " + command;
                  }
               }

               if (tempWorkingDir.contains("%USERHOMEDIR%")) {
                  tempWorkingDir = tempWorkingDir.replace("%USERHOMEDIR%", "ADMIN$");
               }

               ADSNativeHandler.copyFile(scriptFileWithPath, tempWorkingDir + "\\" + scriptFileName, deviceName, userName, password, false);
               this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.file_copied_to", new String[]{deviceName}));
               HashMap resultMap = WMIUtil.createNewProcess("createProcess.vbs", credentials, deviceName, command, tempWorkingDir);
               boolean isExecuted = (Boolean)resultMap.get("status");
               if (isExecuted) {
                  status.put("status", "true");
                  this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed"));
               } else {
                  status.put("status", "false");
                  this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + rb.getString((String)resultMap.get("statusMessage")));
               }

               this.wait(2000L);
               ADSNativeHandler.deleteFile(tempWorkingDir + "\\" + scriptFileName, deviceName, userName, password);
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.file_deleted"));
            }
         }
      } catch (ADSADException var26) {
         this.addExecutionAudit(3, rb.getString(var26.getExceptionMsg()));
         status.put("status", "false");
      } catch (Exception var27) {
         status.put("status", "false");
         logger.log(Level.INFO, "", (Throwable)var27);
         String message = var27.getMessage();
         if (message == null) {
            message = var27.toString();
         }

         this.addExecutionAudit(3, rb.getString(message));
      }
   }

   private void executeScriptLocally(
      String scriptType, File srcScriptFile, String scriptFileName, String arguments, String workingDir, int timeOut, Properties status
   ) throws Exception {
      ArrayList<String> command = new ArrayList<>();
      if ("powershell".equalsIgnoreCase(scriptType)) {
         command.add(scriptType);
         command.add("-File");
      } else if (!scriptType.equalsIgnoreCase("bat") && !scriptType.equalsIgnoreCase("exe")) {
         if (scriptType.equalsIgnoreCase("cmd")) {
            command.add(scriptType);
            command.add("/c");
         } else {
            command.add(scriptType);
         }
      }

      command.add("\"" + srcScriptFile.toPath().toString() + "\"");
      if (arguments.length() > 0) {
         String[] argumentsArr = arguments.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
         command.addAll(Arrays.asList(argumentsArr));
      }

      logger.log(Level.FINE, "command array {0}", command);
      File directory = null;
      if (workingDir.equalsIgnoreCase("%USERHOMEDIR%")) {
         String userDir = System.getProperty("user.home");
         if (userDir == null) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.directory_not_found"));
            return;
         }

         workingDir = workingDir.replace("%USERHOMEDIR%", userDir);
      }

      if (workingDir.contains("%SERVER_HOME%")) {
         String serverDir = System.getProperty("product.home");
         if (serverDir == null) {
            serverDir = System.getProperty("server.home");
         }

         if (serverDir == null) {
            status.put("status", "false");
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.directory_not_found"));
            return;
         }

         workingDir = workingDir.replace("%SERVER_HOME%", serverDir);
      }

      directory = new File(workingDir);
      ProcessBuilder pb = new ProcessBuilder(command.toArray(new String[0]));
      pb.redirectErrorStream(true);
      pb.directory(directory);
      Process p = null;

      try {
         p = pb.start();
      } catch (Exception var29) {
         throw new Exception(rb.getString("ads.incident_workflow.wrong.cmd"));
      }

      p.getOutputStream().close();
      StringBuilder buffer = new StringBuilder();

      int processStatus;
      try {
         Timer timer = new Timer();
         timer.schedule(new IMExecuteScript.InterruptCommand(Thread.currentThread()), Long.valueOf((long)(timeOut * 1000)));
         IMExecuteScript.CommandOutputListener col = new IMExecuteScript.CommandOutputListener(p, buffer);
         col.start();

         try {
            processStatus = p.waitFor();
         } catch (InterruptedException var27) {
            Thread.interrupted();
            throw new TimeoutException(rb.getString("ads.incident_workflow.script.timeout"));
         } finally {
            timer.cancel();
         }

         if (col.isAlive()) {
            col.interrupt();
         }
      } finally {
         if (p != null) {
            p.destroy();
         }
      }

      if (processStatus == 0) {
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executed") + ". " + buffer.toString());
         status.put("status", "true");
      } else {
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured") + ". " + buffer.toString());
         status.put("status", "false");
      }
   }

   private class CommandOutputListener extends Thread {
      Process p;
      StringBuilder sb;

      public CommandOutputListener(Process p, StringBuilder sb) {
         this.p = p;
         this.sb = sb;
      }

      @Override
      public void run() {
         Scanner s = null;

         try {
            String encoding = "UTF-8";
            if (System.getProperty("os.name").toLowerCase().startsWith("windows")) {
               int codePage = ADSNativeHandler.getConsoleCodePage();
               switch (codePage) {
                  case 932:
                     encoding = "Shift_JIS";
                     break;
                  case 936:
                     encoding = "GBK";
                     break;
                  default:
                     encoding = "UTF-8";
               }
            }

            s = new Scanner(new BufferedReader(new InputStreamReader(this.p.getInputStream(), encoding)));
            if (s.hasNextLine()) {
               this.sb.append(s.nextLine());
            }

            while (s.hasNextLine()) {
               this.sb.append("\n").append(s.nextLine());
            }
         } catch (Exception var12) {
            IMBlockAction.logger.log(Level.INFO, "", (Throwable)var12);
         } finally {
            try {
               if (s != null) {
                  s.close();
               }
            } catch (Exception var11) {
               IMBlockAction.logger.log(Level.INFO, "", (Throwable)var11);
            }
         }
      }
   }

   private class InterruptCommand extends TimerTask {
      Thread target = null;

      public InterruptCommand(Thread target) {
         this.target = target;
      }

      @Override
      public void run() {
         this.target.interrupt();
      }
   }
}
