package com.manageengine.ads.fw.agent.installation.executors;

import com.manageengine.ads.fw.agent.installation.AgentNativeHandler;
import com.manageengine.ads.fw.agent.installation.ProcessResponse;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.util.WMIUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class WMIImpl implements RemoteExecuteInterface {
   private String errorMessage = "";
   private String outputMessage = "";
   private int resultCode = 21;
   private static boolean logMsiexec = Boolean.parseBoolean(CommonUtil.getProductParamValue("LOG_MSIEXEC"));
   private static String msiLogFileName = CommonUtil.getProductTagName(CommonUtil.getProductId()) + "_wmiLog.txt";
   private Long executorID;
   private String executorTechName;
   private Long priority;
   public static Logger logger = Logger.getLogger("ADSAgentInstall");

   public WMIImpl() {
      this.executorID = 1L;
      this.executorTechName = "WMI";
      this.priority = 1L;
   }

   public WMIImpl(Long executorID, String executorName, Long priority) {
      this.executorID = executorID;
      this.executorTechName = executorName;
      this.priority = priority != null ? priority : 1L;
   }

   @Override
   public Boolean isAgentCopyActionRequired() {
      return true;
   }

   @Override
   public String getErrorMessage() {
      return this.errorMessage;
   }

   @Override
   public String getOutputMessage() {
      return this.outputMessage;
   }

   @Override
   public int executeCommand(String machineName, String userName, String password, String command, boolean toWaitForCompletion, HashMap result) {
      String domainName = null;
      if (userName != null && !userName.equalsIgnoreCase("")) {
         domainName = WMIUtil.getDomainName(userName);
         userName = WMIUtil.getUserName(userName);
      } else {
         domainName = "";
         userName = "";
      }

      password = password == null ? "" : password;
      if (logMsiexec && command.contains("msiexec")) {
         command = command + " /L*V+ " + msiLogFileName;
      }

      return this.executeCommandInProcess(machineName, userName, domainName, password, command, null, toWaitForCompletion, result);
   }

   @Override
   public int sanitizeArgsAndExecuteCommand(
      String machineName, String username, String password, String command, List<String> arguments, boolean toWaitForCompletion, HashMap result
   ) {
      return 0;
   }

   @Override
   public int installMsi(String machineName, String userName, String password, String msiCommand, boolean toWaitForCompletion, HashMap additionalProperties) {
      String domainName = null;
      int copyStatusCode = (Integer)(additionalProperties.get("copyStatusCode") == null ? 70 : additionalProperties.get("copyStatusCode"));
      if (copyStatusCode != 79) {
         this.resultCode = copyStatusCode;
         return this.resultCode;
      } else {
         if (userName != null && !userName.equalsIgnoreCase("")) {
            domainName = WMIUtil.getDomainName(userName);
            userName = WMIUtil.getUserName(userName);
         } else {
            userName = "";
            domainName = "";
         }

         password = password != null && !password.equalsIgnoreCase("") ? password : "";
         HashMap result = null;
         String workingDirectory = "\\\\" + machineName + "\\ADMIN$\\system32\\";
         return this.executeCommandInProcess(machineName, userName, domainName, password, msiCommand, workingDirectory, toWaitForCompletion, result);
      }
   }

   @Override
   public int copyThenExecute(String machineName, String username, String password, String fileName, boolean toWaitForCompletion) {
      return 0;
   }

   @Override
   public int copyThenExecute(
      String machineName, String username, String password, String fileName, boolean toWaitForCompletion, String workingDir, HashMap result
   ) {
      return 0;
   }

   @Override
   public int copyFileToWorkstation(
      String machineName, String username, String password, String filename, String locationInWorkStation, boolean toWaitForCompletion
   ) {
      return 0;
   }

   @Override
   public ProcessResponse executeRemoteCommand(String hostname, String user, String pass, String command, Boolean waitForComplete, Boolean redirectErrorStream) throws Exception {
      return null;
   }

   @Override
   public ProcessResponse sanitizeArgsAndExecuteRemoteCommand(
      String hostname, String user, String pass, String command, List<String> arguments, Boolean waitForComplete, Boolean redirectErrorStream
   ) throws Exception {
      return null;
   }

   private int executeCommandInProcess(
      String machineName, String userName, String domainName, String password, String command, String workingDirectory, boolean toWaitForCompletion
   ) {
      return this.executeCommandInProcess(machineName, userName, domainName, password, command, workingDirectory, toWaitForCompletion, null);
   }

   private int executeCommandInProcess(
      String machineName,
      String userName,
      String domainName,
      String password,
      String command,
      String workingDirectory,
      boolean toWaitForCompletion,
      HashMap result
   ) {
      int WMIWaitTime = 600000;
      WMIImpl.WMITask wmiTask = new WMIImpl.WMITask(machineName, userName, domainName, password, command, workingDirectory);
      wmiTask.start();
      if (!toWaitForCompletion) {
         return this.resultCode;
      } else {
         do {
            try {
               Thread.sleep(3000L);
               WMIWaitTime -= 3000;
            } catch (Exception var12) {
               var12.printStackTrace();
            }
         } while (!wmiTask.isOver() && WMIWaitTime > 0);

         String responseCode = wmiTask.getResponeCode();
         logger.log(Level.INFO, "( {0} ) MachineName :: {1} - ResponseCode :: {2}", new Object[]{this.executorTechName, machineName, responseCode});
         this.resultCode = this.getErrorMsg(responseCode);
         return this.resultCode;
      }
   }

   private int getErrorMsg(String errorCode) {
      try {
         JSONObject errorMapping = new JSONObject();
         errorMapping.put("80041002", 66);
         errorMapping.put("80041003", 65);
         errorMapping.put("80041008", 67);
         errorMapping.put("80041009", 74);
         errorMapping.put("80070003", 73);
         errorMapping.put("80070005", 75);
         errorMapping.put("80070553", 72);
         errorMapping.put("800706ba", 71);
         errorMapping.put("8007052e", 17);
         errorMapping.put("0", 16);
         return errorMapping.optInt(errorCode, 19);
      } catch (Exception var3) {
         var3.printStackTrace();
         return 19;
      }
   }

   @Override
   public String constructRemoteCommand(HashMap additionalParameters) {
      StringBuilder remoteCommand = new StringBuilder();
      remoteCommand.append("msiexec.exe /i ");
      if (additionalParameters != null) {
         remoteCommand.append(additionalParameters.get("INSTALLATION_FILE_LOCATION") + " ");
         additionalParameters.remove("INSTALLATION_FILE_LOCATION");

         for (Entry paramKeyVsValue : additionalParameters.entrySet()) {
            if (paramKeyVsValue.getValue() != null) {
               remoteCommand.append(paramKeyVsValue.getKey() + "=\"" + this.escapeStr(paramKeyVsValue.getValue().toString()) + "\" ");
            }
         }

         remoteCommand.append("/qn /norestart");
         if (logMsiexec && remoteCommand.toString().contains("msiexec")) {
            remoteCommand.append(" /L*V+ ");
            remoteCommand.append(msiLogFileName);
         }
      }

      return remoteCommand.toString();
   }

   @Override
   public Long getExecutorID() {
      return this.executorID;
   }

   @Override
   public Boolean isCompletedSuccessfully() {
      return 16 == this.resultCode;
   }

   @Override
   public String getExecutorName() {
      return this.executorTechName;
   }

   @Override
   public Long getPriority() {
      return this.priority;
   }

   public String escapeStr(String str) {
      String ret = str;
      if (str != null) {
         ret = str.replaceAll("\r\n", " ").replaceAll("\n", " ");
         ret = ret.replaceAll("\"", "\"\"");
      }

      return ret;
   }

   class WMITask extends Thread {
      private boolean isFinished = false;
      private String responeCode;
      private String machineName;
      private String userName;
      private String domainName;
      private String password;
      private String command;
      private String workingDirectory;

      public WMITask(String machineName, String userName, String domainName, String password, String command, String workingDirectory) {
         this.machineName = machineName;
         this.userName = userName;
         this.domainName = domainName;
         this.password = password;
         this.command = command;
         this.workingDirectory = workingDirectory;
      }

      @Override
      public void run() {
         this.responeCode = AgentNativeHandler.createNewWMIProcess(
            this.machineName, this.userName, this.domainName, this.password, this.command, this.workingDirectory
         );
         this.isFinished = true;
      }

      public String getResponeCode() {
         return this.responeCode;
      }

      public boolean isOver() {
         return this.isFinished;
      }
   }
}
