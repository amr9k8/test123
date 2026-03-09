package com.manageengine.ads.fw.agent.installation.executors;

import com.manageengine.ads.fw.agent.installation.AgentConstants;
import com.manageengine.ads.fw.agent.installation.CreateProcess;
import com.manageengine.ads.fw.agent.installation.CreateProcessHandler;
import com.manageengine.ads.fw.agent.installation.ProcessResponse;
import com.manageengine.ads.fw.common.security.ProcessBuilderWrapper;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RemComImpl implements RemoteExecuteInterface, AgentConstants {
   private String errorMessage = "";
   private String outputMessage = "";
   private int resultCode = 21;
   private static String executorName = CommonUtil.getProductParamValue("CUSTOM_REM_EXE_M1_NAME");
   public static Logger logger;
   private Long executorID;
   private String executorTechName;
   private Long priority;

   @Override
   public Boolean isAgentCopyActionRequired() {
      return false;
   }

   @Override
   public String getErrorMessage() {
      return this.errorMessage;
   }

   @Override
   public String getOutputMessage() {
      return this.outputMessage;
   }

   public RemComImpl() {
      this.executorID = 1L;
      this.executorTechName = "REMCOM";
      this.priority = 1L;
   }

   public RemComImpl(Long executorID, String executorName, Long priority) {
      this.executorID = executorID;
      this.executorTechName = executorName;
      this.priority = priority != null ? priority : 1L;
   }

   private String combineArgumentsAsString(ArrayList<String> arguments) {
      StringBuilder paramString = new StringBuilder();
      if (arguments != null) {
         for (String parameter : arguments) {
            paramString.append(parameter).append(" ");
         }
      }

      return paramString.toString();
   }

   @Override
   public int executeCommand(String machineName, String username, String password, String command, boolean toWaitForCompletion, HashMap result) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null && !username.contains("-\\-")) {
         inputParams.add("/user:" + (username.contains("###") ? username : username + "###" + password));
         inputParams.add("/pwd:*");
      }

      inputParams.add("\"" + command + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion, result);
   }

   @Override
   public int sanitizeArgsAndExecuteCommand(
      String machineName, String username, String password, String command, List<String> arguments, boolean toWaitForCompletion, HashMap result
   ) {
      command = command + " " + this.combineArgumentsAsString(ProcessBuilderWrapper.sanitizeArguments(arguments));
      return this.executeCommand(machineName, username, password, command.trim(), toWaitForCompletion, result);
   }

   public int installMsiWithPasswordParam(
      String machineName, String username, String password, String msiCommand, boolean toWaitForCompletion, HashMap additionalProperties
   ) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null && !username.contains("-\\-")) {
         inputParams.add("/user:" + username);
         inputParams.add("/pwd:" + password);
      }

      inputParams.add("/c");
      inputParams.add("\"/\"" + msiCommand + "\"");
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion);
   }

   @Override
   public int installMsi(String machineName, String username, String password, String msiCommand, boolean toWaitForCompletion, HashMap additionalProperties) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null && !username.contains("-\\-")) {
         inputParams.add("/user:" + (username.contains("###") ? username : username + "###" + password));
         inputParams.add("/pwd:*");
      }

      inputParams.add("/c");
      inputParams.add(msiCommand);
      String[] commandToExecute = new String[inputParams.size()];
      inputParams.toArray(commandToExecute);
      return this.executeCommandInProcess(machineName, commandToExecute, toWaitForCompletion);
   }

   @Override
   public int copyThenExecute(String machineName, String username, String password, String fileName, boolean toWaitForCompletion) {
      ArrayList inputParams = new ArrayList();
      inputParams.add(executorName);
      inputParams.add("\\\\" + machineName);
      if (username != null) {
         inputParams.add("/user:" + username + "###" + password);
         inputParams.add("/pwd:*");
      }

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
         inputParams.add("/user:" + username + "###" + password);
         inputParams.add("/pwd:*");
      }

      if (workingDir != null) {
         inputParams.add("/d:" + workingDir);
      }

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
         inputParams.add("/user:" + username + "###" + password);
         inputParams.add("/pwd:*");
      }

      inputParams.add("/d:" + locationInWorkStation);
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
            list.add("/user:" + (user.contains("###") ? user : user + "###" + pass));
            list.add("/pwd:*");
         }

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
      command = command + " " + this.combineArgumentsAsString(ProcessBuilderWrapper.sanitizeArguments(arguments));
      return this.executeRemoteCommand(hostname, user, pass, command.trim(), waitForComplete, redirectErrorStream);
   }

   private int executeCommandInProcess(String machineName, String[] command, boolean toWaitForCompletion) {
      return this.executeCommandInProcess(machineName, command, toWaitForCompletion, null);
   }

   private int executeCommandInProcess(String machineName, String[] command, boolean toWaitForCompletion, HashMap result) {
      CreateProcess regCreateProc = new CreateProcess(command);
      regCreateProc.start();
      int remcomWaitTime = 600000;
      if (!toWaitForCompletion) {
         return this.resultCode;
      } else {
         do {
            try {
               Thread.sleep(3000L);
               remcomWaitTime -= 3000;
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         } while (!regCreateProc.finished && remcomWaitTime > 0);

         this.errorMessage = regCreateProc.getErrorStream();
         this.outputMessage = regCreateProc.getOutputStream();
         if (result != null) {
            result.put("errorMessage", this.errorMessage);
            result.put("outputMessage", this.outputMessage);
         }

         logger.log(
            Level.INFO,
            "( {0} ) MachineName:: {1} - ErrorMessage :: {2} - OutputMessage :: {3} ",
            new Object[]{this.executorTechName, machineName, this.errorMessage, this.outputMessage}
         );
         this.resultCode = this.executionTaskResult(this.errorMessage, this.outputMessage);
         return this.resultCode;
      }
   }

   @Override
   public String constructRemoteCommand(HashMap additionalParameters) {
      StringBuilder remoteCommand = new StringBuilder();
      if (additionalParameters != null) {
         String installationLocation = additionalParameters.get("INSTALLATION_FILE_LOCATION") + " ";
         remoteCommand.append(installationLocation);
         additionalParameters.remove("INSTALLATION_FILE_LOCATION");

         for (Entry paramKeyVsValue : additionalParameters.entrySet()) {
            if (paramKeyVsValue.getValue() != null) {
               remoteCommand.append(paramKeyVsValue.getKey() + "=\"\\\"" + this.escapeStr(paramKeyVsValue.getValue().toString()) + "\\\"\" ");
            }
         }

         remoteCommand.append("/qn /norestart");
      }

      return remoteCommand.toString();
   }

   private int executionTaskResult(String errorMessage, String outputMessage) {
      if ((errorMessage == null || errorMessage.equals("")) && outputMessage.indexOf("Remote command returned 0(0x0)") != -1) {
         return 16;
      } else if (errorMessage.indexOf("Multiple connections to a server or shared resource by the same user") != -1) {
         return 64;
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
      } else if (outputMessage.contains("Overlapped I/O")) {
         return 68;
      } else {
         return errorMessage.indexOf("timeExceeds") != -1 ? 21 : 19;
      }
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
         String[] chars = new String[]{"^", "&", "<", ">", "|", "\""};
         ret = str.replaceAll("\r\n", " ").replaceAll("\n", " ");
         ret = ret.replaceAll("\\\\", "\\\\\\\\");

         for (String s : chars) {
            if (s.equalsIgnoreCase("\"")) {
               ret = ret.replaceAll("\"", "\\\\\"\\\\\"");
            } else if (ret.contains(s)) {
               ret = ret.replaceAll(Pattern.quote(s), Matcher.quoteReplacement("^" + s));
            }
         }
      }

      return ret;
   }

   public static String getExecutorExeName() {
      return executorName;
   }

   static {
      if (executorName == null) {
         executorName = "RemoteExecM1.exe";
      }

      logger = Logger.getLogger("ADSAgentInstall");
   }
}
