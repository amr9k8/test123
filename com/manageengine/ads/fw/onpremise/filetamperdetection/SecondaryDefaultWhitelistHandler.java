package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.StandAlonePersistence;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class SecondaryDefaultWhitelistHandler extends StandAlonePersistence {
   private static final Logger LOGGER = Logger.getLogger(SecondaryDefaultWhitelistHandler.class.getName());
   private static String baseDirectory = System.getProperty("server.home");
   private static Map<String, Long> whitelistedFileId = null;

   public void postPopulation() throws IOException {
      BufferedReader reader = null;

      try {
         ConsoleOut.println("Enter fileDir: ");
         reader = new BufferedReader(new InputStreamReader(System.in));
         String dir = reader.readLine();
         if (dir != null) {
            ConsoleOut.println("File Scanning started...");
            if (scanDirectory(dir)) {
               ConsoleOut.println("Scanning completed. Secondary checksum updated!!");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      } finally {
         if (reader != null) {
            reader.close();
         }
      }
   }

   private static boolean scanDirectory(String dir) {
      try {
         File buildDir = new File(baseDirectory + dir);
         if (!buildDir.exists()) {
            ConsoleOut.println("Invalid path");
            return false;
         } else {
            String whitelistExtensions = FileTamperDetectionHandler.getWhitelistExtensions();
            whitelistedFileId = FileTamperDetectionHandler.getWhitelistedFileIdMap(true);
            if (buildDir.isDirectory()) {
               scanDirectory(baseDirectory + dir, whitelistExtensions);
            } else {
               scanFile(baseDirectory + dir, whitelistExtensions);
            }

            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
         return false;
      }
   }

   private static void scanDirectory(String dir, String whitelistExtensions) {
      try {
         File directory = new File(dir);
         String[] childEntries = directory.list();
         if (childEntries.length > 0) {
            for (int iter = 0; iter < childEntries.length; iter++) {
               String childEntry = childEntries[iter];
               int extIndex = childEntry.lastIndexOf(46);
               File childType = new File(dir + File.separator + childEntry);
               if (childType.isDirectory()) {
                  scanDirectory(dir + File.separator + childEntry, whitelistExtensions);
               } else {
                  scanFile(dir + File.separator + childEntry, whitelistExtensions);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception in scanDirectory()", (Throwable)var8);
      }
   }

   private static void scanFile(String fileDir, String whitelistExtensions) {
      try {
         Path inputFile = Paths.get(fileDir);
         String fileName = inputFile.getFileName().toString();
         int extIndex = fileName.lastIndexOf(46);
         if (extIndex != -1 && whitelistExtensions != null && Pattern.matches(whitelistExtensions, fileName.substring(extIndex))) {
            String fullFileName = new File(fileDir.substring(baseDirectory.length())).toString();
            String filePath = "";
            String formattedFilePath = "";
            if (!new File(fullFileName).getParent().toString().equalsIgnoreCase(File.separator)) {
               filePath = new File(fullFileName).getParent();
               formattedFilePath = filePath.replace("/", "\\");
            }

            if (whitelistedFileId.containsKey(fullFileName)) {
               JSONObject rowDataAsJSON = new JSONObject();
               rowDataAsJSON.put("FILE_ID", whitelistedFileId.get(fullFileName));
               rowDataAsJSON.put("CHECKSUM", FileTamperDetectionUtil.getFileChecksum(baseDirectory, fullFileName));
               DBUtil.addRow("FwFileTamperDetectionSecondaryWhitelistedFiles", rowDataAsJSON);
            } else {
               FileTamperDetectionHandler.addDefaultWhitelistedFile(baseDirectory, formattedFilePath, fileName);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception in scanFile()", (Throwable)var9);
      }
   }
}
