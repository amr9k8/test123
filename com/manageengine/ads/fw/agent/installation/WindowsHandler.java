package com.manageengine.ads.fw.agent.installation;

import com.manageengine.ads.fw.agent.installation.executors.RemComImpl;
import com.manageengine.ads.fw.agent.installation.executors.RemoteExecuteInterface;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class WindowsHandler {
   private static String errorMessage = "";
   private static String outputMessage = "";
   public static Logger logger = Logger.getLogger("ADSAgentInstall");
   private static final Integer ENGLISH_PAGE_CODE = 437;

   public static String getLastErrorMessage() {
      return errorMessage;
   }

   public static String getLastOutputMessage() {
      return outputMessage;
   }

   public static int executeCommand(String machineName, String username, String password, String command, boolean toWaitForCompletion) {
      logger.log(Level.INFO, "( {0} ) executeCommand started in : {1} and the command is :{2}", new Object[]{"REMCOM", machineName, command});
      return new RemComImpl().executeCommand(machineName, username, password, command, toWaitForCompletion, null);
   }

   public static JSONObject executeCommand(Long agentID, String machineName, String username, String password, String command, boolean toWaitForCompletion) {
      return executeCommand(agentID, machineName, username, password, command, toWaitForCompletion, null);
   }

   public static JSONObject executeCommand(
      Long agentID, String machineName, String username, String password, String command, boolean toWaitForCompletion, HashMap result
   ) {
      JSONObject executionResponses = new JSONObject();

      for (RemoteExecuteInterface remoteTaskExecutor : getRemoteExecutorsInstance(agentID)) {
         logger.log(
            Level.INFO,
            "( {0} ) executeCommand started in : {1} and the command is :{2}",
            new Object[]{remoteTaskExecutor.getExecutorName(), machineName, command}
         );
         int executionResult = remoteTaskExecutor.executeCommand(machineName, username, password, command, toWaitForCompletion, result);
         constructResult(executionResult, remoteTaskExecutor, executionResponses);
         if (remoteTaskExecutor.isCompletedSuccessfully()) {
            break;
         }
      }

      return executionResponses;
   }

   public static JSONObject copyThenExecute(Long agentID, String machineName, String username, String password, String fileName, boolean toWaitForCompletion) {
      JSONObject executionResponses = new JSONObject();

      for (RemoteExecuteInterface remoteTaskExecutor : getRemoteExecutorsInstance(agentID)) {
         int executionResult = remoteTaskExecutor.copyThenExecute(machineName, username, password, fileName, toWaitForCompletion);
         constructResult(executionResult, remoteTaskExecutor, executionResponses);
         if (remoteTaskExecutor.isCompletedSuccessfully()) {
            break;
         }
      }

      return executionResponses;
   }

   public static JSONObject copyThenExecute(
      Long agentID, String machineName, String username, String password, String fileName, boolean toWaitForCompletion, String workingDir, HashMap result
   ) {
      JSONObject executionResponses = new JSONObject();

      for (RemoteExecuteInterface remoteTaskExecutor : getRemoteExecutorsInstance(agentID)) {
         int executionResult = remoteTaskExecutor.copyThenExecute(machineName, username, password, fileName, toWaitForCompletion, workingDir, result);
         constructResult(executionResult, remoteTaskExecutor, executionResponses);
         if (remoteTaskExecutor.isCompletedSuccessfully()) {
            break;
         }
      }

      return executionResponses;
   }

   public static JSONObject copyFileToWorkstation(
      Long agentID, String machineName, String username, String password, String filename, String locationInWorkStation, boolean toWaitForCompletion
   ) {
      JSONObject executionResponses = new JSONObject();

      for (RemoteExecuteInterface remoteTaskExecutor : getRemoteExecutorsInstance(agentID)) {
         int executionResult = remoteTaskExecutor.copyFileToWorkstation(machineName, username, password, filename, locationInWorkStation, toWaitForCompletion);
         constructResult(executionResult, remoteTaskExecutor, executionResponses);
         if (remoteTaskExecutor.isCompletedSuccessfully()) {
            break;
         }
      }

      return executionResponses;
   }

   public static ProcessResponse executeRemoteCommand(String hostname, String user, String pass, String command) throws Exception {
      return executeRemoteCommand(hostname, user, pass, command, Boolean.TRUE, Boolean.FALSE);
   }

   public static ProcessResponse executeRemoteCommandWithEnglish(String hostname, String user, String pass, String command) throws Exception {
      return executeRemoteCommand(-1L, hostname, user, pass, command, Boolean.TRUE, Boolean.FALSE, ENGLISH_PAGE_CODE);
   }

   public static ProcessResponse executeRemoteCommand(
      String hostname, String user, String pass, String command, Boolean waitForComplete, Boolean redirectErrorStream
   ) throws Exception {
      return executeRemoteCommand(-1L, hostname, user, pass, command, waitForComplete, redirectErrorStream, null);
   }

   public static ProcessResponse executeRemoteCommand(Long agentID, String hostname, String user, String pass, String command) throws Exception {
      return executeRemoteCommand(agentID, hostname, user, pass, command, Boolean.TRUE, Boolean.FALSE, null);
   }

   public static ProcessResponse executeRemoteCommandWithPageCode(
      String hostname, String user, String pass, String command, Boolean waitForComplete, Boolean redirectErrorStream, Integer pageCode
   ) throws Exception {
      ProcessResponse finalExecutorProcessResponse = null;
      command = pageCode != null ? "CHCP " + pageCode + " && " + command : command;
      RemComImpl executor = new RemComImpl();
      ProcessResponse processResponse = executor.executeRemoteCommand(hostname, user, pass, command, waitForComplete, redirectErrorStream);
      if (processResponse != null) {
         finalExecutorProcessResponse = processResponse;
      }

      errorMessage = executor.getErrorMessage();
      outputMessage = executor.getOutputMessage();
      return finalExecutorProcessResponse;
   }

   public static ProcessResponse executeRemoteCommand(
      Long agentID, String hostname, String user, String pass, String command, Boolean waitForComplete, Boolean redirectErrorStream, Integer pageCode
   ) throws Exception {
      ProcessResponse finalExecutorProcessResponse = null;
      ArrayList<RemoteExecuteInterface> agentRemoteExecInstanceList = getRemoteExecutorsInstance(agentID);
      Iterator agentRemoteExecIterator = agentRemoteExecInstanceList.iterator();
      command = pageCode != null ? "CHCP " + pageCode + " && " + command : command;

      while (agentRemoteExecIterator.hasNext()) {
         RemoteExecuteInterface remoteTaskExecutor = (RemoteExecuteInterface)agentRemoteExecIterator.next();
         ProcessResponse processResponse = remoteTaskExecutor.executeRemoteCommand(hostname, user, pass, command, waitForComplete, redirectErrorStream);
         if (processResponse != null) {
            finalExecutorProcessResponse = processResponse;
         }

         errorMessage = remoteTaskExecutor.getErrorMessage();
         outputMessage = remoteTaskExecutor.getOutputMessage();
      }

      return finalExecutorProcessResponse;
   }

   public static int installMsi(String machineName, String username, String password, String msiCommand, boolean toWaitForCompletion) {
      return new RemComImpl().installMsiWithPasswordParam(machineName, username, password, msiCommand, toWaitForCompletion, null);
   }

   public static JSONObject installMsi(
      Long agentID, String machineName, String username, String password, HashMap additionalParameters, boolean toWaitForCompletion
   ) {
      return installMsi(agentID, machineName, username, password, additionalParameters, toWaitForCompletion, null);
   }

   public static JSONObject installMsi(
      Long agentID,
      String machineName,
      String username,
      String password,
      HashMap additionalParameters,
      boolean toWaitForCompletion,
      ArrayList<String> sensitiveParameters
   ) {
      JSONObject installationResponses = new JSONObject();
      HashMap additionalProperties = getAdditionalProperties(additionalParameters);
      ArrayList<RemoteExecuteInterface> agentRemoteExecInstanceList = getRemoteExecutorsInstance(agentID);
      Iterator agentRemoteExecIterator = agentRemoteExecInstanceList.iterator();
      boolean isAgentCopied = false;

      while (agentRemoteExecIterator.hasNext()) {
         RemoteExecuteInterface remoteTaskExecutor = (RemoteExecuteInterface)agentRemoteExecIterator.next();
         String additionalParametersAsString = additionalParameters == null
            ? ""
            : remoteTaskExecutor.constructRemoteCommand((HashMap)additionalParameters.clone());
         String additionalParametersToLog = sensitiveParameters == null
            ? additionalParametersAsString
            : maskRemoteCommand(additionalParametersAsString, (HashMap)additionalParameters.clone(), sensitiveParameters);
         logger.log(
            Level.INFO,
            "( "
               + remoteTaskExecutor.getExecutorName()
               + " ) MSI Installation started in : "
               + machineName
               + " and the command is '"
               + additionalParametersToLog
               + "'"
         );
         if (remoteTaskExecutor.isAgentCopyActionRequired() && !isAgentCopied) {
            int copyStatusCode = copyAgentToMachine(additionalProperties, machineName, username, password);
            isAgentCopied = copyStatusCode == 79;
            additionalProperties.put("copyStatusCode", copyStatusCode);
         }

         int result = remoteTaskExecutor.installMsi(machineName, username, password, additionalParametersAsString, toWaitForCompletion, additionalProperties);
         constructResult(result, remoteTaskExecutor, installationResponses);
         if (remoteTaskExecutor.isCompletedSuccessfully()) {
            break;
         }
      }

      if (isAgentCopied) {
         deleteAgent(additionalProperties, machineName, username, password);
      }

      return installationResponses;
   }

   private static HashMap getAdditionalProperties(HashMap additionalParameters) {
      HashMap additionalProperties = new HashMap();
      if (additionalParameters != null) {
         String sourcePath = additionalParameters.get("SOURCE_PATH") == null ? "" : (String)additionalParameters.get("SOURCE_PATH");
         String destinationPath = additionalParameters.get("DESTINATION_PATH") == null ? "" : (String)additionalParameters.get("DESTINATION_PATH");
         additionalParameters.remove("SOURCE_PATH");
         additionalParameters.remove("DESTINATION_PATH");
         additionalProperties.put("SOURCE_PATH", sourcePath);
         additionalProperties.put("DESTINATION_PATH", destinationPath);
      }

      return additionalProperties;
   }

   private static String maskRemoteCommand(String additionalParametersAsString, HashMap additionalParameters, ArrayList<String> sensitiveParameters) {
      for (String key : sensitiveParameters) {
         if (additionalParameters != null && additionalParameters.get(key) != null) {
            String value = (String)additionalParameters.get(key);
            if (!StringUtil.isNullOrEmpty(value)) {
               additionalParametersAsString = additionalParametersAsString.replace(value, "******");
            }
         }
      }

      return additionalParametersAsString;
   }

   private static void constructResult(int result, RemoteExecuteInterface remoteTaskExecutor, JSONObject executionResults) {
      String errorMessage = remoteTaskExecutor.getErrorMessage();
      String outputMessage = remoteTaskExecutor.getOutputMessage();

      try {
         JSONObject executionResult = new JSONObject();
         executionResult.put("REMOTE_EXEC_ID", remoteTaskExecutor.getExecutorID());
         executionResult.put("EXECUTION_STATUS", result);
         executionResult.put("ERROR_MESSAGE", errorMessage);
         executionResult.put("OUTPUT_MESSAGE", outputMessage);
         executionResult.put("PRIORITY", remoteTaskExecutor.getPriority());
         String executorName = remoteTaskExecutor.getExecutorName();
         executionResults.put(executorName, executionResult);
         if (remoteTaskExecutor.isCompletedSuccessfully() || !executionResults.has("EXECUTION_STATUS")) {
            executionResults.put("EXECUTION_STATUS", result);
            executionResults.put("EXECUTOR_NAME", executorName);
            executionResults.put("EXECUTOR", remoteTaskExecutor);
            executionResults.put("ERROR_MESSAGE", errorMessage);
            executionResults.put("OUTPUT_MESSAGE", outputMessage);
         }
      } catch (JSONException var7) {
         var7.printStackTrace();
      }
   }

   public static String readRegistry(String machineName, String domainName, String username, String password, String registryPath, String key) {
      String resultantValue = "";

      try {
         resultantValue = AgentNativeHandler.readRegistry(machineName, domainName, "HKEY_LOCAL_MACHINE", registryPath, key);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return resultantValue;
   }

   public static int writeRegistry(
      String machineName, String domainName, String username, String password, String hKey, String registryPath, String key, String value
   ) {
      boolean resultantStatus = false;

      try {
         resultantStatus = AgentNativeHandler.writeRegistry(machineName, domainName, hKey, registryPath, key, value);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return resultantStatus ? 16 : 19;
   }

   public static ProcessResponse mapVirtualDrive(String hostName, String userName, String password, String remoteDrive, String virtualDrive) {
      try {
         ArrayList<String> list = new ArrayList<>();
         list.add("net use");
         if (!virtualDrive.equalsIgnoreCase("*")) {
            virtualDrive = virtualDrive + ":";
         }

         list.add(virtualDrive);
         list.add("\\\\" + hostName + "\\" + remoteDrive.substring(0, 1) + "$");
         if (userName != null) {
            list.add("/user:" + userName);
            list.add(password);
         }

         list.add("/p:no");
         String[] cmd = new String[list.size()];
         list.toArray(cmd);
         CreateProcessHandler remobj = new CreateProcessHandler(cmd);
         return remobj.execute();
      } catch (Exception var9) {
         var9.printStackTrace();
         logger.severe("Exception while mapping Remote machine to virtual drive. Error:" + var9.getLocalizedMessage());
         return null;
      }
   }

   public static ProcessResponse unMapVirtualDrive(String virtualDrive) {
      try {
         ArrayList<String> list = new ArrayList<>();
         list.add("net use");
         list.add("/d");
         list.add(virtualDrive + ":");
         list.add("/Y");
         String[] cmd = new String[list.size()];
         list.toArray(cmd);
         CreateProcessHandler remobj = new CreateProcessHandler(cmd);
         return remobj.execute();
      } catch (Exception var4) {
         var4.printStackTrace();
         logger.severe("Exception while unmapping virtual drive. Error:" + var4.getLocalizedMessage());
         return null;
      }
   }

   public static ProcessResponse copyDirectory(String sourceDirectory, String destinationDirectory, String pathToExcludeFile) throws Exception {
      try {
         ArrayList<String> list = new ArrayList<>();
         list.add("xcopy");
         list.add("\"" + sourceDirectory + "\"");
         list.add("\"" + destinationDirectory + "\"");
         list.add("/e /i /Y /C /q");
         if (pathToExcludeFile != null && !pathToExcludeFile.isEmpty()) {
            list.add("/Exclude:" + pathToExcludeFile);
         }

         String[] cmd = new String[list.size()];
         list.toArray(cmd);
         CreateProcessHandler remobj = new CreateProcessHandler(cmd);
         return remobj.execute();
      } catch (Exception var6) {
         var6.printStackTrace();
         logger.severe("Exception while Copying local Files. Error:" + var6.getLocalizedMessage());
         throw var6;
      }
   }

   public static ProcessResponse copyDirectory(String sourceDirectory, String destinationDirectory) throws Exception {
      return copyDirectory(sourceDirectory, destinationDirectory, null);
   }

   private static String getMappedDriveFromResponse(ProcessResponse response) {
      try {
         String output = response.getOutputstream();
         if (response.getProcessStatus() == 0) {
            int pos = output.indexOf(": ");
            char drive = output.charAt(pos - 1);
            return drive + "";
         } else {
            return null;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
         logger.severe("Exception while getting Mapped drive. Error:" + var4.getLocalizedMessage());
         return null;
      }
   }

   public static ProcessResponse copyDirectoryToRemoteHost(
      String hostname, String user, String password, String source, String destination, String pathToExcludeList
   ) throws Exception {
      String virtualDrive = "";

      ProcessResponse response;
      try {
         ProcessResponse mapResponse = mapVirtualDrive(hostname, user, password, destination, "*");
         virtualDrive = getMappedDriveFromResponse(mapResponse);
         if (virtualDrive != null) {
            destination = virtualDrive + destination.substring(1);
            response = copyDirectory(source, destination, pathToExcludeList);
            unMapVirtualDrive(virtualDrive);
            return response;
         }

         response = mapResponse;
      } catch (Exception var13) {
         var13.printStackTrace();
         logger.severe("Exception while Copying files to remote machine. Error:" + var13.getLocalizedMessage());
         throw var13;
      } finally {
         unMapVirtualDrive(virtualDrive);
      }

      return response;
   }

   public static synchronized int copyAgentToMachine(HashMap agentFileProperties, String machineName, String userName, String password) {
      int copyStatus = 70;

      try {
         String msiSourcePath = (String)agentFileProperties.get("SOURCE_PATH");
         String msiDestPath = (String)agentFileProperties.get("DESTINATION_PATH");
         userName = userName == null ? "" : userName;
         password = password == null ? "" : password;
         if (msiSourcePath != null && msiDestPath != null && machineName != null) {
            ADSNativeHandler.copyFile(msiSourcePath, msiDestPath, machineName, userName, password, false);
            copyStatus = 79;
         }
      } catch (ADSADException var7) {
         logger.log(
            Level.INFO,
            " Exception Copy Failed - MachineName :: {0} - Code :: {1} - Message :: {2}",
            new Object[]{machineName, var7.getExceptionCode(), var7.getExceptionMsg()}
         );
         copyStatus = getCopyTaskResult(var7.getExceptionCode());
      } catch (Exception var8) {
         logger.log(Level.INFO, " Exception while copying agent to machine :: " + machineName + " - " + agentFileProperties, (Throwable)var8);
         copyStatus = 70;
      }

      return copyStatus;
   }

   private static int getCopyTaskResult(String copyStatusCode) {
      switch (copyStatusCode) {
         case "5":
            return 75;
         case "35":
            return 17;
         default:
            return 70;
      }
   }

   public static void deleteAgent(HashMap agentFileProperties, String machineName, String userName, String password) {
      try {
         String msiSourcePath = (String)agentFileProperties.get("SOURCE_PATH");
         String msiDestPath = (String)agentFileProperties.get("DESTINATION_PATH");
         userName = userName == null ? "" : userName;
         password = password == null ? "" : password;
         if (msiSourcePath != null && msiDestPath != null && machineName != null) {
            ADSNativeHandler.deleteFile(msiDestPath, machineName, userName, password);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " Failed to delete Agent :: " + var6.getMessage() + " - MachineName :: " + machineName + " - " + agentFileProperties);
      }
   }

   public static ArrayList<RemoteExecuteInterface> getRemoteExecutorsInstance(Long agentId) {
      ArrayList<RemoteExecuteInterface> remoteExecInstances = InstallationUtil.getRemoteExecutorsInstance(agentId, "windows");
      if (remoteExecInstances == null) {
         remoteExecInstances = new ArrayList<>();
         RemoteExecuteInterface remCom = new RemComImpl();
         remoteExecInstances.add(remCom);
      }

      return remoteExecInstances;
   }
}
