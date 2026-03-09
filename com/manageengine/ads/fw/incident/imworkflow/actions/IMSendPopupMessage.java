package com.manageengine.ads.fw.incident.imworkflow.actions;

import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.ssh.SSHConnectionProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.WMIUtil;
import java.io.BufferedReader;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;

public class IMSendPopupMessage extends IMBlockAction {
   @Override
   protected void execute(HashMap input, Properties status) {
      BufferedReader br = null;

      try {
         String destinationDevice = (String)input.get("destinationDevice");
         String message = (String)input.get("message");
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.popup_to_machine", new String[]{destinationDevice}));
         if (CommonUtil.isSameHost(destinationDevice)) {
            this.sendPopupLocalHost(destinationDevice, message, status);
            return;
         }

         Properties credentialDetails = new Properties();
         credentialDetails.setProperty("destinationDevice", destinationDevice);
         Properties credentials = IMUtil.getCredentials(credentialDetails, false);
         String osName = new String();
         if (credentials != null && credentials.get("TYPE") != null) {
            osName = (String)credentials.get("TYPE");
         }

         if (osName.equalsIgnoreCase("windows")) {
            if (message.indexOf("-") == 0) {
               message = message.replace("-", "\\-");
            }

            if (message.indexOf("/") == 0) {
               message = message.replace("/", "\\/");
            }

            String userName = null;
            String password = null;
            if (credentials.get("USERNAME") != null) {
               userName = (String)credentials.get("USERNAME");
               password = (String)credentials.get("PASSWORD");
            } else {
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.could_not_get_cred_try_anyway"));
            }

            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.popup_cmd_used", new String[]{destinationDevice, message}));
            if (message.length() > 255) {
               this.addExecutionAudit(
                  3, rb.handleGetObject("ads.incident_workflow.label_max_length", new String[]{rb.getString("ads.incident_workflow.message"), "255"})
               );
               status.put("status", "false");
               return;
            }

            HashMap resultMap = WMIUtil.createNewProcess(
               "createProcess.vbs", credentials, destinationDevice, "msg.exe * /server:" + destinationDevice + " " + message, null
            );
            boolean result = (Boolean)resultMap.get("status");
            if (result) {
               status.put("status", "true");
               this.addExecutionAudit(2, rb.getString("ads.incident_workflow.exec_status.popup_sent"));
               resultMap = WMIUtil.createNewProcess(
                  "createProcess.vbs",
                  credentials,
                  destinationDevice,
                  "cmd.exe /c powershell -command (New-Object Media.SoundPlayer C:\\Windows\\Media\\notify.wav).PlaySync();",
                  null
               );
               result = (Boolean)resultMap.get("status");
               if (result) {
                  this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.send_sound_alert", new String[]{destinationDevice}));
               } else {
                  status.put("status", "false");
                  String errorMessage = rb.getString("ads.incident_workflow.error_occured");
                  if (resultMap.get("statusMessage") != null) {
                     errorMessage = errorMessage + " " + rb.getString((String)resultMap.get("statusMessage"));
                  }

                  this.addExecutionAudit(3, errorMessage);
               }
            } else {
               status.put("status", "false");
               String errorMessage = rb.getString("ads.incident_workflow.error_occured");
               if (resultMap.get("statusMessage") != null) {
                  errorMessage = errorMessage + " " + rb.getString((String)resultMap.get("statusMessage"));
               }

               this.addExecutionAudit(3, errorMessage);
            }
         } else {
            if (!osName.equalsIgnoreCase("Linux") && !osName.equalsIgnoreCase("Unix")) {
               credentialDetails.setProperty("credentialType", "linux");
               credentials = IMUtil.getCredentials(credentialDetails, false);
            }

            String userNamex = credentials.getProperty("USERNAME");
            String passwordx = credentials.getProperty("PASSWORD");
            if (passwordx == null) {
               passwordx = credentials.getProperty("AUTH_CHALLENGE");
            }

            Integer port = 22;
            if (credentials.get("PORT") != null && credentials.get("PORT") != "null") {
               port = Integer.parseInt((String)credentials.get("PORT"));
            }

            this.sendPopupLinux(credentials, input, status, userNamex, passwordx, port);
         }
      } catch (Exception var14) {
         status.put("status", "false");
         logger.log(Level.INFO, "", (Throwable)var14);
         this.addExecutionAudit(3, var14.toString());
      }
   }

   private boolean sendWallMessage(SSHConnectionProvider sshSession, String message) throws Exception {
      HashMap resultMap = sshSession.executeCommandGetOutput("echo \"" + message + "\" | wall -n");
      return this.updateExecutionAudit(
         resultMap, rb.handleGetObject("ads.incident_workflow.executing_command", new String[]{"echo \"" + message + "\" | wall -n"})
      );
   }

   private String getActiveUsers(SSHConnectionProvider sshSession) throws Exception {
      HashMap resultMap = sshSession.executeCommandGetOutput("who|grep -E \"\\(tty[0-9]|:[0-9](\\.[0-9])*\\)\"|awk '{print $1\";;\"$5}'|sort -u");
      return resultMap.get("outputMessage") != null && resultMap.get("outputMessage").toString().length() != 0
         ? (String)resultMap.get("outputMessage")
         : "ERROR";
   }

   private boolean notifySendToAll(SSHConnectionProvider sshSession, String message, String linuxFlavor, String userStr) throws Exception {
      boolean popupResult = true;
      new HashMap();
      String[] outputArr = userStr.split("\n");

      for (int i = 0; i < outputArr.length; i++) {
         String[] arr = outputArr[i].split(";;");

         try {
            boolean notifResult = true;
            String display = arr[1].substring(1, arr[1].length() - 1);
            if (linuxFlavor.equalsIgnoreCase("ubuntu")) {
               HashMap resultMap = sshSession.initAndExecuteCommand("id -u " + arr[0]);
               String id = (String)resultMap.get("outputMessage");
               resultMap = sshSession.executeCommandGetOutput(
                  "DISPLAY=" + display + " sudo -u " + arr[0] + " DBUS_SESSION_BUS_ADDRESS=unix:path=/run/user/" + id + "/bus notify-send \"" + message + "\""
               );
               notifResult = this.updateExecutionAudit(
                  resultMap,
                  rb.handleGetObject(
                     "ads.incident_workflow.executing_command",
                     new String[]{
                        "DISPLAY="
                           + display
                           + " sudo -u "
                           + arr[0]
                           + " DBUS_SESSION_BUS_ADDRESS=unix:path=/run/user/"
                           + id
                           + "/bus notify-send \""
                           + message
                           + "\""
                     }
                  )
               );
            } else {
               HashMap var15 = sshSession.executeCommandGetOutput("DISPLAY=" + display + " sudo -u " + arr[0] + " notify-send \"" + message + "\"");
               notifResult = this.updateExecutionAudit(
                  var15,
                  rb.handleGetObject(
                     "ads.incident_workflow.executing_command", new String[]{"DISPLAY=" + display + " sudo -u " + arr[0] + " notify-send \"" + message + "\""}
                  )
               );
            }

            if (popupResult) {
               popupResult = notifResult;
            }
         } catch (Exception var13) {
            logger.log(Level.INFO, "", (Throwable)var13);
            this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_active_displays"));
            popupResult = false;
         }
      }

      return popupResult;
   }

   private boolean notifySend(SSHConnectionProvider sshSession, String message) throws Exception {
      HashMap resultMap = sshSession.initAndExecuteCommand("DISPLAY=0 notify-send \"" + message + "\"");
      return this.updateExecutionAudit(
         resultMap, rb.handleGetObject("ads.incident_workflow.executing_command", new String[]{"DISPLAY=:0 notify-send " + message})
      );
   }

   private void sendPopupLinux(Properties credentials, HashMap input, Properties status, String userName, String password, int port) throws Exception {
      String message = (String)input.get("message");
      String destinationDevice = (String)input.get("destinationDevice");
      new HashMap();
      SSHConnectionProvider sshSession = new SSHConnectionProvider(destinationDevice, userName, password, port);
      String linuxFlavor = sshSession.getLinuxDistribution();
      if (linuxFlavor.equalsIgnoreCase("ERROR")) {
         linuxFlavor = "linux";
      }

      boolean popupResult = this.sendWallMessage(sshSession, message);
      if (!linuxFlavor.equalsIgnoreCase("linux") && !linuxFlavor.equalsIgnoreCase("ubuntu") && !linuxFlavor.equalsIgnoreCase("debian")) {
         popupResult = this.notifySend(sshSession, message);
      } else {
         String users = this.getActiveUsers(sshSession);
         popupResult = this.notifySendToAll(sshSession, message, linuxFlavor, users);
      }

      if (popupResult) {
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.send_popup_success_linux"));
         status.put("status", "true");
         HashMap resultMap = this.sendSoundNotifLinux(sshSession, userName);
         int result = resultMap.get("executionStatus") == null ? 1 : (Integer)resultMap.get("executionStatus");
         if (result == 0) {
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.send_sound_alert", new String[]{destinationDevice}));
         } else {
            String errorMessage = new String();
            if (resultMap.get("errorMessage") != null && resultMap.get("errorMessage").toString().length() > 0) {
               errorMessage = resultMap.get("errorMessage").toString();
            } else if (resultMap.get("output") != null) {
               errorMessage = resultMap.get("output").toString();
            }

            this.addExecutionAudit(
               3,
               rb.handleGetObject("ads.incident_workflow.send_sound_alert", new String[]{destinationDevice})
                  + ". "
                  + rb.getString("ads.incident_workflow.error_occured")
                  + ". "
                  + errorMessage
            );
         }
      } else {
         status.put("status", "false");
         if (credentials.get("isCommonCred") != null && !(Boolean)credentials.get("isCommonCred")) {
            this.addExecutionAudit(2, rb.getString("ads.incident_workflow.executing_with_common_cred"));
            Properties credentialDetails = new Properties();
            credentialDetails.setProperty("credentialType", "linux");
            credentials = IMUtil.getCredentials(credentialDetails, true);
            if (credentials.get("USERNAME") != null && ((String)credentials.get("USERNAME")).length() != 0) {
               userName = credentials.getProperty("USERNAME");
               password = credentials.getProperty("PASSWORD");
               if (password == null) {
                  password = credentials.getProperty("AUTH_CHALLENGE");
               }

               sshSession.disconnect();
               this.sendPopupLinux(
                  credentials, input, status, userName, password, credentials.get("PORT") == null ? 22 : Integer.parseInt(credentials.get("PORT").toString())
               );
            } else {
               this.addExecutionAudit(3, rb.getString("ads.incident_workflow.no_common_cred"));
            }
         }
      }

      sshSession.disconnect();
   }

   private HashMap sendSoundNotifLinux(SSHConnectionProvider sshSession, String userName) {
      try {
         String command = "aplay";
         if (userName.equalsIgnoreCase("root")) {
            command = "sudo aplay";
         }

         return sshSession.copyThenExecute(
            "ringin.wav",
            System.getProperty("server.dir") + File.separator + "bin" + File.separator + "adsf" + File.separator + "ringin.wav",
            "%USERHOMEDIR%",
            command,
            "",
            5
         );
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
         this.addExecutionAudit(3, rb.getString("ads.incident_workflow.error_occured"));
         return new HashMap();
      }
   }

   private void sendPopupLocalHost(String destinationDevice, String message, Properties status) {
      new String();
      String params = new String();
      ArrayList<String> soundAlert = new ArrayList<>();
      String command;
      if (osName.toLowerCase().contains("windows")) {
         if (message.indexOf("-") == 0) {
            message = message.replace("-", "\\-");
         }

         if (message.indexOf("/") == 0) {
            message = message.replace("/", "\\/");
         }

         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.popup_cmd_used", new String[]{destinationDevice, message}));
         command = "msg.exe";
         params = "\"*\" \"/server:" + destinationDevice + "\" \"" + message + "\"";
         soundAlert.add("powershell.exe");
         soundAlert.add("-command");
         soundAlert.add("\"(New-Object Media.SoundPlayer 'C:\\Windows\\Media\\notify.wav').PlaySync();\"");
      } else {
         this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.executing_command", new String[]{"echo  \"" + message + "\" | wall -n"}));
         command = "echo \"" + message + "\" | wall -n";
         soundAlert.add("aplay");
         soundAlert.add(System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + "ringin.wav");
      }

      HashMap resultMap = ProcessUtil.executeAndGetOutputAndExitCode(false, command, params);
      Integer exitCode = (Integer)resultMap.get("exitCode");
      ArrayList<String> resultArr = (ArrayList<String>)resultMap.get("messages");
      if (exitCode == 0) {
         status.put("status", "true");
         this.addExecutionAudit(2, rb.getString("ads.incident_workflow.exec_status.popup_sent"));
         int result = ProcessUtil.getExitCode(soundAlert.toArray(new String[0]));
         if (result == 0) {
            this.addExecutionAudit(2, rb.handleGetObject("ads.incident_workflow.send_sound_alert", new String[]{destinationDevice}));
         } else {
            logger.log(Level.INFO, "Error Occurred sending sound alert to local machine. Error code :: " + result);
            this.addExecutionAudit(
               3, rb.handleGetObject("ads.incident_workflow.send_sound_alert", new String[]{destinationDevice}) + ". " + resultArr.toString()
            );
         }
      } else {
         status.put("status", "false");
         this.addExecutionAudit(3, rb.handleGetObject("ads.incident_workflow.error_code", new String[]{exitCode.toString()}) + ". " + resultArr.toString());
      }
   }

   private Boolean updateExecutionAudit(HashMap result, String resultStr) {
      int returnCode = (Integer)result.get("executionStatus");
      if (returnCode == 0) {
         this.addExecutionAudit(2, resultStr);
         return true;
      } else {
         new String();
         String errorMessage;
         if (result.get("errorMessage") != null && result.get("errorMessage").toString().length() > 0) {
            errorMessage = result.get("errorMessage").toString();
         } else {
            errorMessage = result.get("outputMessage").toString();
         }

         this.addExecutionAudit(
            3, resultStr + ".\n" + rb.handleGetObject("ads.incident_workflow.error_code", new String[]{returnCode + ""}) + "\n" + rb.getString(errorMessage)
         );
         return false;
      }
   }
}
