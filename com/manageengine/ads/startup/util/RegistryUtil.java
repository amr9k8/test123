package com.manageengine.ads.startup.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class RegistryUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String[] searchLocations = new String[]{
      "HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\",
      "HKEY_LOCAL_MACHINE\\SOFTWARE\\Wow6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\"
   };
   private static String pathExtractionCommand = "reg query %s /f \"%s\" /d /s /e";
   private static String dataExtractionCommand = "reg query %s /v \"%s\"";
   private static String addEntryCommand = "reg add \"%s\" /v %s /t REG_EXPAND_SZ /d \"%s\"";
   private static String installPathKey = "InstallLocation";

   public static String getInstalledLocation(String guid) throws Exception {
      return getRegValue(guid, installPathKey);
   }

   public static String getValue(String softwareName, String key, String alternateKey) throws Exception {
      String result = null;
      String command = null;

      for (String searchLocation : searchLocations) {
         command = String.format(pathExtractionCommand, searchLocation, softwareName.trim());
         List<String> resultList = executeCommand(command);
         String dataPath = getDataPath(resultList, alternateKey, softwareName);
         if (dataPath != null) {
            command = String.format(dataExtractionCommand, dataPath, key);
            resultList = executeCommand(command);
            result = getData(resultList, key);
            break;
         }
      }

      return result;
   }

   public static String getValue(String softwareName, String key) throws Exception {
      return getValue(softwareName, key, null);
   }

   public static String getValue(String[] searchLocations, String key) throws Exception {
      String result = null;

      for (String searchLocation : searchLocations) {
         String command = String.format(dataExtractionCommand, searchLocation, key);
         List<String> resultList = executeCommand(command);
         if (resultList != null && !resultList.isEmpty()) {
            result = getData(resultList, key);
            break;
         }
      }

      return result;
   }

   public static String getRegValue(String guid, String regKey) throws Exception {
      String result = null;
      if (guid != null && regKey != null) {
         String command = null;

         for (String searchLocation : searchLocations) {
            command = String.format(dataExtractionCommand, searchLocation + guid, regKey);
            List<String> resultList = executeCommand(command);
            result = getData(resultList, regKey);
            if (result != null) {
               break;
            }

            command = String.format(dataExtractionCommand, searchLocation + guid, "Readme");
            resultList = executeCommand(command);
            result = getData(resultList, "Readme");
            if (result != null) {
               result = result.substring(0, result.lastIndexOf("\\")).trim();
               command = String.format(addEntryCommand, searchLocation + guid, regKey, result);
               executeCommand(command);
               break;
            }
         }
      }

      return result;
   }

   private static List<String> executeCommand(String command) throws Exception {
      List<String> dataList = null;
      Process p1 = Runtime.getRuntime().exec(command);
      String line = null;
      BufferedReader in = null;

      try {
         in = new BufferedReader(new InputStreamReader(p1.getInputStream()));
         dataList = new ArrayList<>();

         while ((line = in.readLine()) != null) {
            if (!line.equals("")) {
               dataList.add(line);
            }
         }
      } finally {
         if (in != null) {
            in.close();
         }
      }

      return dataList;
   }

   private static String getDataPath(List<String> dataList) {
      String result = null;

      try {
         result = getDataPath(dataList, null, null);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return result;
   }

   private static String getDataPath(List<String> dataList, String alternateKey, String alternateKeyVal) throws Exception {
      String result = null;
      if (dataList != null) {
         for (String data : dataList) {
            String compareData = data.toUpperCase();
            if (compareData.indexOf("UNINSTALL") != -1) {
               result = data.trim();
               if (alternateKey != null) {
                  String command = String.format(dataExtractionCommand, result, alternateKey);
                  String valueInReg = getData(executeCommand(command), alternateKey).trim();
                  if (valueInReg.toLowerCase().contains(alternateKeyVal.toLowerCase()) || alternateKeyVal.toLowerCase().contains(valueInReg)) {
                     break;
                  }
               }
            }
         }
      }

      return result;
   }

   private static String getData(List<String> dataList, String name) {
      String result = null;
      if (dataList != null) {
         for (String data : dataList) {
            if (data.indexOf(name) != -1) {
               data = data.trim().replace("   ", "  ");
               String[] dataArray = data.split("  ");
               if (dataArray.length == 3) {
                  result = dataArray[2];
               }
            }
         }
      }

      return result;
   }

   static String readRegKey(InputStream is) {
      StringWriter sw = new StringWriter();

      try {
         int c;
         while ((c = is.read()) != -1) {
            sw.write(c);
         }

         return sw.toString();
      } catch (IOException var4) {
         return null;
      }
   }

   public static String isKeyAvailable(String location, String value) {
      try {
         Process process = Runtime.getRuntime().exec("reg query " + location);
         String result = readRegKey(process.getInputStream());
         int p = result.indexOf(value);
         if (p == -1) {
            return null;
         } else {
            process.waitFor();
            return result.substring(p + value.length()).trim();
         }
      } catch (Exception var5) {
         return null;
      }
   }

   public static String getInstalledLocationByProductName(String softwareName) throws Exception {
      String result = null;
      String command = null;
      String pathExtractionCommand = "reg query %s /f \"%s\" /d /s /e";

      for (String searchLocation : searchLocations) {
         command = String.format(pathExtractionCommand, searchLocation, softwareName.trim());
         List<String> resultList = executeCommand(command);
         String dataPath = getDataPath(resultList);
         if (dataPath != null) {
            command = String.format(dataExtractionCommand, dataPath, installPathKey);
            resultList = executeCommand(command);
            result = getData(resultList, installPathKey);
            if (result == null) {
               command = String.format(dataExtractionCommand, dataPath, "Readme");
               resultList = executeCommand(command);
               result = getData(resultList, "Readme");
               if (result != null) {
                  result = result.substring(0, result.lastIndexOf("\\")).trim();
                  command = String.format(addEntryCommand, dataPath, installPathKey, result);
                  executeCommand(command);
               }
            }
            break;
         }
      }

      return result;
   }
}
