package com.manageengine.ads.fw.util;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WMIUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static HashMap createNewProcess(String scriptFileName, Properties credentials, String deviceName, String processCmd, String workingDir) throws Exception {
      StringBuilder command = new StringBuilder();
      String password = null;
      HashMap resultMap = new HashMap();
      ArrayList<String> runtimeInputs = new ArrayList<>();
      command.append("\"" + System.getProperty("server.home") + File.separator + "bin" + File.separator + "adsf" + File.separator + scriptFileName + "\"");
      command.append(" \"//Nologo\"");
      command.append(" \"/deviceName:" + deviceName + "\"");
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
      }

      if (workingDir != null) {
         command.append(" \"/startDir:" + workingDir + "\"");
      }

      command.append(" \"/processCmd:" + processCmd + "\"");
      ArrayList resultArr = ProcessUtil.executeAndGetOutput(false, "cscript", command.toString(), runtimeInputs);
      out.log(Level.FINE, "Result of create process :: " + resultArr);
      String resultStr = resultArr.toString();
      if (resultStr.indexOf("Error #") != -1 && resultStr.indexOf("Error #  NO INSTANCE") == -1) {
         new String();

         for (int i = 0; i < resultArr.size(); i++) {
            String result = (String)resultArr.get(i);
            if (result.indexOf("Error #") != -1 && result.indexOf("Error #  NO INSTANCE") == -1) {
               resultMap.put("status", false);
               resultMap.put("statusMessage", result);
            }
         }
      } else if (resultArr != null && resultArr.size() != 0 && ((String)resultArr.get(0)).startsWith("Create_Process:")) {
         Matcher m = Pattern.compile(": Ret Code:([\\d]+) - (.*)").matcher((String)resultArr.get(0));
         if (m.find()) {
            if (Integer.parseInt(m.group(1)) == 0) {
               if (Pattern.compile("process ID is :([\\d]+)").matcher((String)resultArr.get(0)).find()) {
                  resultMap.put("status", true);
               }
            } else {
               resultMap.put("status", false);
               resultMap.put("statusMessage", m.group(2));
            }
         }
      } else {
         resultMap.put("status", false);
         resultMap.put("statusMessage", "ads.incident_workflow.noactive_proces");
      }

      return resultMap;
   }

   public static String getDomainName(String userName) {
      return userName.split("\\\\")[0];
   }

   public static String getUserName(String userName) {
      return userName.split("\\\\")[1];
   }
}
