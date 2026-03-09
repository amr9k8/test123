package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Hashtable;
import java.util.List;
import java.util.Base64.Encoder;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;

class CustomScriptCallable implements Callable<JSONObject> {
   private final Logger logger = Logger.getLogger(CustomScriptCallable.class.getName());
   private final String prop_IS_VALID_COMMAND = "IS_VALID_COMMAND";
   private final String prop_ERROR_MSG = "ERROR_MSG";
   private final String err_REL_PATH_IS_RESTRICTED = "Restricted string '..' is found. The custom script cannot include '..'";
   private final String err_INVALID_FILE_LOCATION = "Invalid file location. Please move the file to <installation dir>/Scripts.";
   private final String err_INVALID_FILE = "The first argument of the command should be a ps1 or vbs file and must be located in the <installation dir>/Scripts folder";
   private final String command;
   private final Hashtable keyPairValue;

   public CustomScriptCallable(String command, Hashtable keyPairValue) {
      this.command = command;
      this.keyPairValue = keyPairValue;
   }

   public JSONObject call() {
      String ERR_SCRIPT_IO_EXCEPTION = "IOException occurred while executing the script";
      String ERR_SCRIPT_SECURITY_EXCEPTION = "SecurityException occurred while executing the script";
      String ERR_SCRIPT_EXCEPTION = "An exception occurred while executing the script";
      String ERR_NO_COMMAND_FOUND = "No command was provided to the CustomScriptCallable";
      this.logger.log(Level.INFO, "CustomScriptCallable Execution started");
      if (this.command == null) {
         return new JSONObject().put("ERROR", "No command was provided to the CustomScriptCallable");
      } else {
         JSONObject result = new JSONObject();

         try {
            File safeFolder = new File(System.getProperty("server.dir") + File.separator + "Scripts");
            JSONObject commandDetails = this.getProcessedCommand(this.command, safeFolder);
            if (!commandDetails.getBoolean("IS_VALID_COMMAND")) {
               result.put("ERROR", commandDetails.get("ERROR_MSG"));
               return result;
            }

            JSONArray jsonArray = (JSONArray)commandDetails.get("COMMAND_LIST");
            List<String> commandList = new ArrayList<>();
            jsonArray.forEach(cmdStr -> {
               commandList.add(cmdStr.toString());
            });
            ProcessBuilder processBuilder = new ProcessBuilder(commandList).directory(safeFolder);
            Process process = processBuilder.start();
            InputStream pInputStream = process.getInputStream();
            InputStream pErrorStream = process.getErrorStream();
            String pOutput = IOUtils.toString(pInputStream, "UTF-8");
            String pError = IOUtils.toString(pErrorStream, "UTF-8");
            if (!pOutput.isEmpty()) {
               result.put("OUTPUT", pOutput);
            }

            if (!pError.isEmpty()) {
               result.put("ERROR", pError);
            }

            pInputStream.close();
            pErrorStream.close();
            process.destroy();
         } catch (IOException var16) {
            result.put("ERROR", "IOException occurred while executing the script");
            var16.printStackTrace();
         } catch (SecurityException var17) {
            result.put("ERROR", "SecurityException occurred while executing the script");
            var17.printStackTrace();
         } catch (Exception var18) {
            result.put("ERROR", "An exception occurred while executing the script");
            var18.printStackTrace();
         }

         this.logger.log(Level.INFO, "CustomScriptCallable Execution finished...");
         return result;
      }
   }

   private JSONObject getProcessedCommand(String command, File safeFolder) {
      JSONObject commandDetails = new JSONObject();
      commandDetails.put("IS_VALID_COMMAND", Boolean.TRUE);
      commandDetails.put("ERROR_MSG", "");
      ArrayList<String> finalCommandList = new ArrayList<>();
      ArrayList<String> commandArray = this.getScriptCommandArray(command);
      String fileType = "";

      for (int i = 0; i < commandArray.size(); i++) {
         String currentArgument = commandArray.get(i);
         boolean currentArgumentIsFileName = i == 0;
         if (currentArgumentIsFileName) {
            JSONObject validateFileObj = this.validateFile(currentArgument, safeFolder);
            if (validateFileObj.has("ERROR")) {
               return this.setError(commandDetails, (String)validateFileObj.get("ERROR"));
            }

            String fileNameWithPath = (String)validateFileObj.get("FILE_NAME");
            fileType = (String)validateFileObj.get("FILE_TYPE");
            boolean fileTypeIsPS1 = fileType.equalsIgnoreCase(".ps1");
            boolean fileTypeIsVBS = fileType.equalsIgnoreCase(".vbs");
            if (!fileTypeIsPS1 && !fileTypeIsVBS) {
               return this.setError(
                  commandDetails, "The first argument of the command should be a ps1 or vbs file and must be located in the <installation dir>/Scripts folder"
               );
            }

            if (fileTypeIsVBS) {
               finalCommandList.add("cscript");
            } else {
               finalCommandList.add("powershell");
               finalCommandList.add("-File");
            }

            finalCommandList.add("\"" + fileNameWithPath + "\"");
         } else {
            Encoder base64Encoder = Base64.getEncoder();
            String doubleQuotes = "\"";
            String escapedDoubleQuotes = "\\\"";
            String preprocessedArgument = currentArgument;
            if (currentArgument.startsWith(doubleQuotes) && currentArgument.endsWith(doubleQuotes)) {
               preprocessedArgument = currentArgument.substring(1, currentArgument.length() - 1);
               preprocessedArgument = preprocessedArgument.replaceAll(Pattern.quote(escapedDoubleQuotes), doubleQuotes);
            }

            String macroReplacedArgument = FormatUtil.getNameFormats(null, preprocessedArgument, null, null, this.keyPairValue, false);
            String encodedArgument = base64Encoder.encodeToString(macroReplacedArgument.getBytes());
            finalCommandList.add(encodedArgument);
         }
      }

      commandDetails.put("COMMAND_LIST", finalCommandList);
      return commandDetails;
   }

   private ArrayList<String> getScriptCommandArray(String command) {
      ArrayList<String> cmdArr = new ArrayList<>();
      Pattern regex = Pattern.compile("(\").*?(?<!\\\\)\\1|\\S+");
      Matcher regexMatcher = regex.matcher(command);

      while (regexMatcher.find()) {
         cmdArr.add(regexMatcher.group());
      }

      return cmdArr;
   }

   private JSONObject setError(JSONObject commandDetails, String message) {
      commandDetails.put("IS_VALID_COMMAND", Boolean.FALSE);
      commandDetails.put("ERROR_MSG", message);
      return commandDetails;
   }

   private JSONObject validateFile(String fileName, File safeFolder) {
      JSONObject returnObj = new JSONObject();
      String doubleQuotes = "\"";
      String backSlash = "\\";
      if (fileName.contains("..")) {
         return returnObj.put("ERROR", "Restricted string '..' is found. The custom script cannot include '..'");
      } else {
         if (fileName.startsWith("\"") && fileName.endsWith("\"")) {
            fileName = fileName.substring(1, fileName.length() - 1);
         }

         if (!fileName.contains("\\") && fileName.contains(".")) {
            fileName = safeFolder.getAbsolutePath() + File.separator + fileName;
            File file = new File(fileName);
            if (file.exists() && file.isFile()) {
               File fileFolder = file.getParentFile();
               boolean isParentFolderSameAsSafeFolder = fileFolder.getAbsolutePath().equals(safeFolder.getAbsolutePath());
               if (!isParentFolderSameAsSafeFolder) {
                  return returnObj.put("ERROR", "Invalid file location. Please move the file to <installation dir>/Scripts.");
               } else {
                  fileName = file.getName();
                  String fileType = fileName.substring(fileName.lastIndexOf("."));
                  returnObj.put("FILE_NAME", fileName);
                  returnObj.put("FILE_TYPE", fileType);
                  return returnObj;
               }
            } else {
               return returnObj.put(
                  "ERROR", "The first argument of the command should be a ps1 or vbs file and must be located in the <installation dir>/Scripts folder"
               );
            }
         } else {
            return returnObj.put(
               "ERROR", "The first argument of the command should be a ps1 or vbs file and must be located in the <installation dir>/Scripts folder"
            );
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }
}
