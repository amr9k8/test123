package com.manageengine.ads.fw.agent.installation.executors;

import com.manageengine.ads.fw.agent.installation.CreateProcess;
import com.manageengine.ads.fw.agent.installation.CreateProcessHandler;
import com.manageengine.ads.fw.agent.installation.ProcessResponse;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PAExeImpl implements RemoteExecuteInterface {
   private String errorMessage = "";
   private String outputMessage = "";
   private int processStatus = 0;
   private int resultCode = 21;
   private static String executorName = CommonUtil.getProductParamValue("CUSTOM_REM_EXE_M2_NAME");
   public static Logger logger;
   private Long executorID;
   private String executorTechName;
   private Long priority;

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

   public static String getExecutorExeName() {
      return executorName;
   }

   public PAExeImpl() {
      this.executorID = 1L;
      this.executorTechName = "PAExec";
      this.priority = 1L;
   }

   public PAExeImpl(Long executorID, String executorName, Long priority) {
      this.executorID = executorID;
      this.executorTechName = executorName;
      this.priority = priority != null ? priority : 1L;
   }

   @Override
   public int executeCommand(String machineName, String username, String password, String command, boolean toWaitForCompletion, HashMap result) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null && !username.contains("-\\-")) {
         inputParams.add("-h");
         inputParams.add("-u");
         inputParams.add(username);
         inputParams.add("-p");
         inputParams.add(password);
      }

      inputParams.add("cmd");
      inputParams.add("/c");
      inputParams.add("\"" + command + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion, result);
   }

   @Override
   public int sanitizeArgsAndExecuteCommand(
      String machineName, String username, String password, String command, List<String> arguments, boolean toWaitForCompletion, HashMap result
   ) {
      return 0;
   }

   @Override
   public int installMsi(String machineName, String username, String password, String msiCommand, boolean toWaitForCompletion, HashMap additionalProperties) {
      int copyStatusCode = (Integer)(additionalProperties.get("copyStatusCode") == null ? 70 : additionalProperties.get("copyStatusCode"));
      if (copyStatusCode != 79) {
         this.resultCode = copyStatusCode;
         return this.resultCode;
      } else {
         ArrayList inputParams = new ArrayList();
         inputParams.add(executorName);
         inputParams.add("\\\\" + machineName);
         if (username != null && !username.contains("-\\-")) {
            inputParams.add("-h");
            inputParams.add("-u");
            inputParams.add(username);
            inputParams.add("-p");
            inputParams.add(password);
         }

         inputParams.add("cmd");
         inputParams.add("/c");
         inputParams.add(msiCommand);
         String[] commandToExecute = new String[inputParams.size()];
         inputParams.toArray(commandToExecute);
         return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion);
      }
   }

   @Override
   public int copyThenExecute(String machineName, String username, String password, String fileName, boolean toWaitForCompletion) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null) {
         inputParams.add("-h");
         inputParams.add("-u");
         inputParams.add(username);
         inputParams.add("-p");
         inputParams.add(password);
      }

      inputParams.add("cmd");
      inputParams.add("/c");
      inputParams.add("\"" + fileName + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion);
   }

   @Override
   public int copyThenExecute(
      String machineName, String username, String password, String fileName, boolean toWaitForCompletion, String workingDir, HashMap result
   ) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null) {
         inputParams.add("-h");
         inputParams.add("-u");
         inputParams.add(username);
         inputParams.add("-p");
         inputParams.add(password);
      }

      if (workingDir != null) {
         inputParams.add("-w");
         inputParams.add(workingDir);
      }

      inputParams.add("cmd");
      inputParams.add("/c");
      inputParams.add("\"" + fileName + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion, result);
   }

   @Override
   public int copyFileToWorkstation(
      String machineName, String username, String password, String filename, String locationInWorkStation, boolean toWaitForCompletion
   ) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null) {
         inputParams.add("-h");
         inputParams.add("-u");
         inputParams.add(username);
         inputParams.add("-p");
         inputParams.add(password);
      }

      inputParams.add("-w");
      inputParams.add(locationInWorkStation);
      inputParams.add("cmd");
      inputParams.add("/c");
      inputParams.add("\"" + filename + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion);
   }

   @Override
   public ProcessResponse executeRemoteCommand(String hostname, String user, String pass, String command, Boolean waitForComplete, Boolean redirectErrorStream) throws Exception {
      try {
         ArrayList<String> list = new ArrayList<>();
         Path rootPath = Paths.get(System.getProperty("server.home"), "bin", executorName);
         list.add("\"" + rootPath + "\"");
         list.add("\\\\" + hostname);
         if (user != null && !user.isEmpty()) {
            list.add("-h");
            list.add("-u");
            list.add(user);
            list.add("-p");
            list.add(pass);
         }

         list.add("cmd");
         list.add("/c");
         list.add("\"" + command + "\"");
         String[] cmd = new String[list.size()];
         list.toArray(cmd);
         CreateProcessHandler remobj = new CreateProcessHandler(cmd, waitForComplete, redirectErrorStream);
         return remobj.execute();
      } catch (Exception var11) {
         var11.printStackTrace();
         logger.severe("Exception while Executing command on remote machine. Error:" + var11.getLocalizedMessage());
         throw var11;
      }
   }

   @Override
   public ProcessResponse sanitizeArgsAndExecuteRemoteCommand(
      String hostname, String user, String pass, String command, List<String> arguments, Boolean waitForComplete, Boolean redirectErrorStream
   ) throws Exception {
      return null;
   }

   private int executeCommandInProcess(String machineName, String[] command, boolean toWaitForCompletion) {
      return this.executeCommandInProcess(machineName, command, toWaitForCompletion, null);
   }

   private int executeCommandInProcess(String machineName, String[] command, boolean toWaitForCompletion, HashMap result) {
      CreateProcess regCreateProc = new CreateProcess(command);
      regCreateProc.start();
      int PAExecWaitTime = 600000;
      if (!toWaitForCompletion) {
         return this.resultCode;
      } else {
         do {
            try {
               Thread.sleep(3000L);
               PAExecWaitTime -= 3000;
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         } while (!regCreateProc.finished && PAExecWaitTime > 0);

         this.errorMessage = regCreateProc.getErrorStream();
         this.outputMessage = regCreateProc.getOutputStream();
         this.processStatus = regCreateProc.getProcessStatus();
         if (result != null) {
            result.put("errorMessage", this.errorMessage);
            result.put("outputMessage", this.outputMessage);
         }

         logger.log(
            Level.INFO,
            "( {0} ) MachineName :: {1} - ProcessStatus :: {2} - ErrorMessage :: {3} - OutputMessage - {4}",
            new Object[]{this.executorTechName, machineName, this.processStatus, this.errorMessage, this.outputMessage}
         );
         this.resultCode = this.executionTaskResult(this.processStatus);
         return this.resultCode;
      }
   }

   private int executionTaskResult(int processStatus) {
      switch (processStatus) {
         case -7:
            return 78;
         case -6:
            return 17;
         case -5:
            return 77;
         case -4:
            return 76;
         case 0:
            return 16;
         case 1605:
            return 69;
         default:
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
      }

      return remoteCommand.toString();
   }

   @Override
   public Boolean isCompletedSuccessfully() {
      return 16 == this.resultCode;
   }

   @Override
   public Long getExecutorID() {
      return this.executorID;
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

   static {
      if (executorName == null) {
         executorName = "RemoteExecM2.exe";
      }

      logger = Logger.getLogger("ADSAgentInstall");
   }
}
