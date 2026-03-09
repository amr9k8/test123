package com.manageengine.ads.fw.dbsync;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterWideChangeHandler;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.input.ReversedLinesFileReader;
import org.json.JSONArray;
import org.json.JSONObject;

public class DBSyncLogHandler {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private static String filePath;
   private static String logIndexFileName = "logIndex";
   private static String logFileName = "adsDbSync";
   private static String fileExtension = ".dat";
   private static int fileIndex = 0;
   private static long fileSize = 10000L;
   private static long previousEventId = 0L;
   private static String cipherKey = "DBSYNC_ENCRYPT_DECRYPT";

   public static void initializeFilePath() {
      try {
         JSONObject logConfiguration = DBSyncModulesContainer.getLogFileConfiguration();
         filePath = logConfiguration.optString("LOG_FILE_PATH", null);
         logFileName = logConfiguration.optString("LOG_FILE_NAME", null);
         fileSize = logConfiguration.getLong("LOG_FILE_SIZE");
         fileIndex = 0;
         loadData();
      } catch (Exception var1) {
         out.log(Level.INFO, " ", (Throwable)var1);
      }
   }

   public static synchronized boolean addEvent(JSONObject eventObject) {
      boolean result = false;
      Long eventTime = null;
      if ("true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED"))
         && !"true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_PRIMARY"))) {
         try {
            ClusterWideChangeHandler.sendEventToDBSyncNode(eventObject, new Date().getTime());
            return true;
         } catch (Exception var8) {
            out.log(Level.INFO, "Error in DBSyncLogHandler.addEvent", (Throwable)var8);
            return false;
         }
      } else {
         if (eventObject != null && eventObject.length() > 0) {
            eventTime = new Date().getTime();
            int eventSize = eventObject.toString().getBytes().length;
            if (eventTime == previousEventId) {
               eventTime = eventTime + 1L;
               previousEventId = eventTime;
            }

            try {
               String fileName = filePath + File.separator + logFileName + fileIndex + fileExtension;
               File logFile = new File(fileName);
               long eventPosition = logFile.length();
               if (eventPosition + eventSize < fileSize) {
                  eventObject.put("EVENT_ID", eventTime + "," + fileIndex + "," + eventPosition);
               } else {
                  fileIndex++;
                  fileName = filePath + File.separator + logFileName + fileIndex + fileExtension;
                  storeData(filePath + File.separator + logIndexFileName + fileExtension, "" + fileIndex, false);
                  eventObject.put("EVENT_ID", eventTime + "," + fileIndex + "," + 0);
               }

               storeData(fileName, eventObject.toString(), true);
               result = true;
            } catch (Exception var9) {
               result = false;
               out.log(Level.INFO, "Exception in DBSyncLogHandler.addEvent::" + var9.getMessage());
            }
         }

         return result;
      }
   }

   public static JSONArray getAllEventsAfter(String eventId) {
      return getAllEventsAfter(eventId, -1, -1L);
   }

   public static JSONArray getAllEventsAfter(String eventId, int batchSyncEventCount, Long productId) {
      out.log(Level.INFO, "Getting events after " + eventId + " isBatchSyncenabled " + batchSyncEventCount + " product_id " + productId);
      JSONArray result = new JSONArray();
      int eventIndex = 0;
      long skipLength = 0L;
      boolean skipFirst = false;
      if (eventId != null && !eventId.equals("0")) {
         String[] eventData = eventId.split(",");
         eventIndex = Integer.parseInt(eventData[1]);
         skipLength = Long.parseLong(eventData[2]);
         skipFirst = true;
      }

      for (int index = eventIndex; index <= fileIndex; index++) {
         String fileName = filePath + File.separator + logFileName + index + fileExtension;

         try {
            JSONArray data = getData(fileName, skipLength);

            for (int i = 0; i < data.length(); i++) {
               if (batchSyncEventCount > -1 && result.length() >= batchSyncEventCount) {
                  return result;
               }

               if (skipFirst) {
                  skipFirst = false;
               } else {
                  String eventString = data.optString(i, null);
                  JSONObject event = new JSONObject(eventString);
                  if (productId != -1L) {
                     String productName = CommonUtil.getProductName(productId);
                     String publishedFor = event.optString("PUBLISHED_FOR", null);
                     if (publishedFor == null || productName.equalsIgnoreCase(publishedFor)) {
                        JSONArray rows = event.getJSONArray("ROWS");
                        int rowLength = rows.length();

                        for (int j = 0; j < rowLength; j++) {
                           if (!canDistributeBatchSyncModules(rows.getJSONObject(j), productId)) {
                              rows.remove(j);
                           }
                        }

                        if (rows.length() > 0) {
                           event.put("ROWS", rows);
                           result.put(event);
                        }
                     }
                  } else {
                     result.put(event);
                  }

                  skipFirst = false;
               }
            }
         } catch (Exception var19) {
            out.log(Level.INFO, "Exception in DBSyncLogHandler.getAllEventsAfter():fileIndex:" + index + "ErrorMessage:" + var19.getMessage());
         }

         skipLength = 0L;
      }

      out.log(Level.INFO, "Distributing number of events for product id " + productId + " count : " + result.length());
      return result;
   }

   public static boolean removeLogFilesBefore(int logIndex) {
      boolean removed = true;

      for (int i = 0; i < logIndex; i++) {
         File file = new File(filePath + File.separator + logFileName + i + fileExtension);
         if (file.exists() && !file.delete()) {
            removed = false;
         }
      }

      return removed;
   }

   private static void loadData() throws Exception {
      FileInputStream in = null;
      BufferedReader reader = null;

      try {
         if (filePath == null) {
            initializeFilePath();
         }

         File fileLocation = new File(filePath);
         if (!fileLocation.exists()) {
            fileLocation.mkdirs();
         } else {
            File indexFile = new File(fileLocation, logIndexFileName + fileExtension);
            if (indexFile.exists() && indexFile.length() > 0L) {
               reader = new BufferedReader(new InputStreamReader(new FileInputStream(indexFile)));
               fileIndex = Integer.parseInt(CipherUtil.decrypt(reader.readLine(), cipherKey));
               fileIndex = fileIndex == 0 ? getFileIndex() : fileIndex;
            } else {
               storeData(filePath + File.separator + logIndexFileName + fileExtension, "" + fileIndex, false);
            }
         }
      } finally {
         if (in != null) {
            in.close();
         }

         if (reader != null) {
            reader.close();
         }
      }
   }

   private static boolean storeData(String fileName, String data, boolean append) throws Exception {
      boolean result = false;
      PrintWriter writer = null;

      try {
         writer = new PrintWriter(new FileOutputStream(fileName, append));
         writer.println(CipherUtil.encrypt(data, cipherKey));
         result = true;
      } catch (Exception var9) {
         result = false;
         out.log(Level.INFO, " ", (Throwable)var9);
      } finally {
         if (writer != null) {
            writer.close();
         }
      }

      return result;
   }

   private static JSONArray getData(String fileName, long skip) throws Exception {
      JSONArray data = new JSONArray();
      BufferedReader reader = null;
      File file = new File(fileName);
      String event = null;

      try {
         if (file.exists()) {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file)));
            reader.skip(skip);

            while ((event = reader.readLine()) != null) {
               try {
                  data.put(CipherUtil.decrypt(event, cipherKey));
               } catch (Exception var11) {
                  out.log(Level.INFO, "Problem While Decrypting Data:" + var11.getMessage());
               }
            }
         } else {
            file.createNewFile();
         }
      } finally {
         if (reader != null) {
            reader.close();
         }
      }

      return data;
   }

   private static int getFileIndex() {
      int fileIndex = 0;
      String[] fileNames = new File(filePath).list();
      Pattern p = Pattern.compile("[0-9]+");

      for (String fileName : fileNames) {
         Matcher m = p.matcher(fileName);
         if (m.find()) {
            int n = Integer.parseInt(m.group());
            fileIndex = n > fileIndex ? n : fileIndex;
         }
      }

      return fileIndex;
   }

   public static void resetLog() {
      try {
         FileUtils.deleteDirectory(new File(filePath));
         initializeFilePath();
      } catch (Exception var1) {
         out.log(Level.INFO, "Exception in DBSyncLogHandler.resetLog:" + var1.getMessage());
      }
   }

   public static String getLatestIndex() {
      String existingIndex = "0";

      try {
         String fileName = filePath + File.separator + logFileName + fileIndex + fileExtension;
         File logFile = new File(fileName);
         if (logFile.exists() && logFile.length() == 0L && fileIndex != 0 || !logFile.exists()) {
            fileIndex--;
            fileName = filePath + File.separator + logFileName + fileIndex + fileExtension;
            logFile = new File(fileName);
         }

         ReversedLinesFileReader reader = new ReversedLinesFileReader(logFile);
         String line = reader.readLine();
         if (line != null && !line.trim().equals("")) {
            JSONObject lastEvent = new JSONObject(CipherUtil.decrypt(line, cipherKey));
            existingIndex = lastEvent.optString("EVENT_ID", null);
         }

         reader.close();
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in getLatestIndex:" + var6.getMessage());
      }

      return existingIndex;
   }

   private static boolean canDistributeBatchSyncModules(JSONObject row, Long productId) {
      String moduleName = row.getString("MODULE_NAME");
      boolean canDistribute = true;

      try {
         String[] modules = DBSyncModulesContainer.modules;
         boolean batchSyncEnabled = FeatureUtil.isFeatureEnabled(productId, "BATCH_UPDATE");

         for (String value : modules) {
            if (value.equalsIgnoreCase(moduleName) && !batchSyncEnabled) {
               return false;
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in canDistributeBatchSyncModules:" + var10.getMessage());
      }

      return canDistribute;
   }

   static {
      initializeFilePath();
   }
}
