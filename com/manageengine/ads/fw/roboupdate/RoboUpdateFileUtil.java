package com.manageengine.ads.fw.roboupdate;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.db.changedb.ChangeDBServer;
import com.manageengine.ads.fw.diskspace.DiskSpaceHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mail.MailInterface;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.security.AES256BlockCipher;
import com.manageengine.ads.fw.security.SecretHandler;
import com.manageengine.ads.fw.security.SecurityCipher;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.io.FileWriter;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.filefilter.SuffixFileFilter;
import org.json.JSONArray;
import org.json.JSONObject;

public class RoboUpdateFileUtil {
   private static String fs = File.separator;
   public static String roboUpdateConfTempDir = File.separator + "Patch" + File.separator + "RoboUpdateTemp";
   public static String mailSettingsTempFile = roboUpdateConfTempDir + fs + "MailSettings.json";
   public static String roboUpdateAuditFile = roboUpdateConfTempDir + fs + "RoboUpdateAuditInfo.json";
   public static String roboUpdateParamFile = roboUpdateConfTempDir + fs + "RoboUpdateParams.json";
   public static JSONObject roboUpdateParams = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void addPatchDetailsToFile(Properties patchDetails) {
      JSONObject json = patchDetails != null ? new JSONObject() : null;

      try {
         String ruRetryThreshold = getRUMParamValue("RU_RETRY_THRESHOLD");
         json.put("PRODUCT_ID", String.valueOf(patchDetails.get("PRODUCT_ID")));
         json.put("PRODUCT_VERSION", (String)patchDetails.get("PRODUCT_VERSION"));
         json.put("BUILD_NO", String.valueOf(patchDetails.get("BUILD_NO")));
         json.put("BASE_BUILD", String.valueOf(patchDetails.get("BASE_BUILD")));
         json.put("PPM_URL", (String)patchDetails.get("PPM_URL"));
         json.put("STATUS", "0");
         json.put("TRIED_COUNT", "0");
         json.put("RETRY_THRESHOLD", ruRetryThreshold != null ? ruRetryThreshold : "0");
         addPatchDetailsToFile(json);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static JSONArray getPPMDetailsFromFile() {
      JSONArray arr = null;
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");

      try {
         if (file.exists()) {
            String jsonString = FileUtils.readFileToString(file, "UTF-8");
            arr = "".equals(jsonString) ? new JSONArray() : new JSONArray(jsonString);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return arr;
   }

   public static JSONObject getPatchForUpdateFromFile() {
      JSONObject patchDetails = null;
      String homeDir = System.getProperty("server.home");
      if (ChangeDBServer.removeReInitializeFile(true)) {
         logger.log(
            Level.INFO,
            "Presence of \".reinitialized\" file in bin indicates product was reinitialized and starting for the first time.So deleting RoboUpdate related json files"
         );
         File jsonFile = new File(homeDir, File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
         jsonFile.delete();
         jsonFile = new File(homeDir, roboUpdateAuditFile);
         jsonFile.delete();
         return null;
      } else {
         Long productBuildNo = Long.parseLong(CommonUtil.getBuildNumber(true));
         JSONArray arr = getPPMDetailsFromFile();
         logger.log(Level.INFO, "getPatchForUpdateFromFile productBuildNo : " + productBuildNo + " : " + arr);

         try {
            for (int i = 0; arr != null && i < arr.length(); i++) {
               JSONObject buildJson = arr.optJSONObject(i);
               Long buildNo = buildJson.optLong("BUILD_NO");
               Long status = buildJson.optLong("STATUS");
               logger.log(Level.INFO, "Status for patch is : " + status + " : " + status.equals(512L));
               if (patchDetails == null || patchDetails.optLong("buildNo") > buildNo) {
                  patchDetails = new JSONObject();
                  patchDetails.put("buildNo", buildJson.get("BUILD_NO"));
                  patchDetails.put("baseBuild", buildJson.get("BASE_BUILD"));
                  patchDetails.put("productId", buildJson.get("PRODUCT_ID"));
                  patchDetails.put("patchFile", buildJson.get("PPM_URL"));
                  patchDetails.put("version", buildJson.get("PRODUCT_VERSION"));
                  patchDetails.put("status", buildJson.get("STATUS"));
                  patchDetails.put("triedCount", buildJson.get("TRIED_COUNT"));
                  patchDetails.put("retryThreshold", buildJson.get("RETRY_THRESHOLD"));
               }

               if (status.equals(512L)) {
                  try {
                     Long productId = buildJson.optLong("PRODUCT_ID");
                     updateStatusToFile(productId, buildNo, 1024L);
                     patchDetails.put("status", String.valueOf(1024L));
                  } catch (Exception var9) {
                     logger.log(Level.INFO, "Exception in RoboUpdateFileUtil:getPatchForUpdateFromFile()", var9.getMessage());
                  }
               }
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }

         return patchDetails;
      }
   }

   public static void addPatchDetailsToFile(JSONObject json) {
      try {
         JSONArray arr = getPPMDetailsFromFile() != null ? getPPMDetailsFromFile() : new JSONArray();
         Long productBuildNo = json.optLong("BUILD_NO");
         Long productBaseBuild = json.optLong("BASE_BUILD");
         logger.log(Level.INFO, "addPatchDetailsToFile : " + arr + " : " + json);
         boolean isExists = false;

         for (int i = 0; i < arr.length(); i++) {
            JSONObject patchDetails = arr.optJSONObject(i);
            Long buildNo = patchDetails.optLong("BUILD_NO");
            Long baseBuild = patchDetails.optLong("BASE_BUILD");
            if (baseBuild.equals(productBaseBuild) && productBuildNo.compareTo(buildNo) > 0) {
               arr.put(i, json);
               writeToFile(arr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
               isExists = true;
               break;
            }

            if (baseBuild.equals(productBaseBuild)) {
               isExists = true;
            }
         }

         if (!isExists) {
            arr.put(json);
            writeToFile(arr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void removePreviousPatchFromFile(Long productBuildNo) {
      JSONArray arr = getPPMDetailsFromFile();
      if (arr != null) {
         JSONArray finalArr = new JSONArray();

         for (int i = 0; i < arr.length(); i++) {
            JSONObject json = arr.optJSONObject(i);
            Long buildNo = json.optLong("BUILD_NO");
            if (buildNo.compareTo(productBuildNo) > 0) {
               finalArr.put(json);
            }
         }

         writeToFile(finalArr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
      }
   }

   public static void removePatchDetailsFromFile(Long productId, Long buildNo) {
      JSONArray arr = getPPMDetailsFromFile();
      if (arr != null) {
         JSONArray finalArr = new JSONArray();

         for (int i = 0; i < arr.length(); i++) {
            JSONObject json = arr.optJSONObject(i);
            Long tempBuildNo = json.optLong("BUILD_NO");
            Long tempProductId = json.optLong("PRODUCT_ID");
            if (tempProductId.equals(productId) && !tempBuildNo.equals(buildNo)) {
               finalArr.put(json);
            }
         }

         writeToFile(finalArr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
      }
   }

   public static void writeToFile(String str, String fileLocation) {
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, fileLocation);

      try {
         if (!file.exists()) {
            file.createNewFile();
         }

         FileWriter fileWriter = new FileWriter(file);
         fileWriter.write(str);
         fileWriter.flush();
         fileWriter.close();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static boolean updateAuditToFile(JSONObject patchDetails) {
      boolean isUpdated = false;
      logger.log(Level.INFO, "Gonna update patchdetails in file : " + patchDetails);
      JSONArray arr = getAuditFromFile();

      try {
         Long buildNo = Long.valueOf(patchDetails.optString("buildNo", null));
         Long prodId = Long.valueOf(patchDetails.optString("productId", null));
         patchDetails.put("updateTime", String.valueOf(new Date().getTime()));
         boolean isAdded = false;

         for (int i = 0; arr != null && i < arr.length(); i++) {
            new JSONObject();
            JSONObject patchObj = arr.optJSONObject(i);
            Long objProdId = patchObj.optLong("productId");
            Long objBuildNo = patchObj.optLong("buildNo");
            if (objProdId.equals(prodId) && objBuildNo.equals(buildNo)) {
               patchDetails.put("startTime", patchObj.optLong("startTime"));
               arr.put(i, patchDetails);
               isAdded = true;
               break;
            }
         }

         if (!isAdded) {
            arr.put(patchDetails);
         }

         JSONObject json = getRoboUpdateAudit();
         json.put("ADSRUMAudit", arr);
         writeToFile(json.toString(), roboUpdateAuditFile);
         isUpdated = true;
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return isUpdated;
   }

   public static boolean updateProcessAuditToFile(
      String prodId, String buildNo, String version, String updateStatus, String statusMessage, String processName, String updatedTime
   ) {
      boolean isUpdated = false;

      try {
         JSONObject json = new JSONObject();
         json.put("productId", prodId);
         json.put("buildNo", buildNo);
         json.put("version", version);
         json.put("updateStatus", updateStatus);
         json.put("statusMessage", statusMessage);
         json.put("processName", processName);
         json.put("updatedTime", updatedTime);
         isUpdated = updateProcessAuditToFile(json);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return isUpdated;
   }

   public static boolean updateProcessAuditToFile(JSONObject patchDetails) {
      boolean isUpdated = false;
      logger.log(Level.INFO, "Gonna update process details in file : " + patchDetails);
      JSONArray arr = getProcessAuditFromFile();

      try {
         JSONObject json = getRoboUpdateAudit();
         arr.put(patchDetails);
         json.put("ADSRUMProcessAudit", arr);
         String homeDir = System.getProperty("server.home");
         CommonUtil.isValidLocation(homeDir + roboUpdateConfTempDir);
         writeToFile(json.toString(), roboUpdateAuditFile);
         isUpdated = true;
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isUpdated;
   }

   public static void updateStatusToFile(Long productId, Long productBuildNo, Long status) {
      updateStatusToFile(productId, productBuildNo, status, null);
   }

   public static void updateStatusToFile(Long productId, Long productBuildNo, Long status, String isRetryableFailure) {
      updateStatusToFile(productId, productBuildNo, status, isRetryableFailure, false);
   }

   public static void updateStatusToFile(Long productId, Long productBuildNo, Long status, String isRetryableFailure, Boolean skipUpdate) {
      logger.log(Level.INFO, "Gonna update patch status in file : " + productId + " : " + productBuildNo + " : " + status + " : " + isRetryableFailure);

      try {
         JSONArray arr = getPPMDetailsFromFile() != null ? getPPMDetailsFromFile() : new JSONArray();
         boolean statusUpdateOnNextRestart = status.equals(512L);

         for (int i = 0; i < arr.length(); i++) {
            JSONObject patchDetails = arr.optJSONObject(i);
            Long buildNo = patchDetails.optLong("BUILD_NO");
            if (buildNo.equals(productBuildNo)) {
               patchDetails.put("STATUS", Long.toString(status));
               if (isRetryableFailure != null && "true".equalsIgnoreCase(isRetryableFailure) || statusUpdateOnNextRestart) {
                  int triedCount = patchDetails.optInt("TRIED_COUNT", 0) + 1;
                  int threshold = patchDetails.optInt("RETRY_THRESHOLD", 0);
                  patchDetails.put("TRIED_COUNT", Integer.toString(triedCount));
                  if (triedCount < threshold) {
                     patchDetails.put("STATUS", Long.toString(512L));
                  } else if (threshold > 0 && (skipUpdate || statusUpdateOnNextRestart)) {
                     patchDetails.put("STATUS", Long.toString(131056L));
                  }
               }
            }
         }

         logger.log(Level.INFO, "Gonna update patch status array in file : " + arr);
         writeToFile(arr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static JSONObject getRoboUpdateAudit() {
      JSONObject json = new JSONObject();
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, roboUpdateAuditFile);

      try {
         if (file.exists()) {
            String jsonString = FileUtils.readFileToString(file, "UTF-8");
            if (!"".equals(jsonString) && !new JSONArray().toString().equals(jsonString)) {
               json = new JSONObject(jsonString);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return json;
   }

   public static JSONArray getAuditFromFile() {
      JSONObject json = getRoboUpdateAudit();
      JSONArray arr = json.optJSONArray("ADSRUMAudit") != null ? json.optJSONArray("ADSRUMAudit") : new JSONArray();
      logger.log(Level.INFO, "ADSRUMAudit : " + json);
      return arr;
   }

   public static JSONArray getProcessAuditFromFile() {
      JSONObject json = getRoboUpdateAudit();
      return json.optJSONArray("ADSRUMProcessAudit") != null ? json.optJSONArray("ADSRUMProcessAudit") : new JSONArray();
   }

   public static void movePatchStatusFromFile() {
      try {
         JSONObject patchDetails = getPatchForUpdateFromFile();
         logger.log(Level.INFO, "Patch Details in ADSFService : " + patchDetails);
         if (patchDetails != null) {
            Long status = patchDetails.getLong("status");
            Long productId = patchDetails.getLong("productId");
            Long rumBuildNo = patchDetails.getLong("buildNo");
            Long triedCount = patchDetails.getLong("triedCount");
            RoboUpdateUtil.updatePatchStatus(productId, rumBuildNo, status, triedCount);
            logger.log(Level.INFO, "Status : " + status + " : " + (status.equals(0L) || status.equals(1024L) || status.equals(512L)));
            if (status.equals(0L) || status.equals(1024L) || status.equals(512L)) {
               int triedCountInt = patchDetails.optInt("triedCount", 0);
               int retryThreshold = patchDetails.optInt("retryThreshold", 0);
               if (triedCountInt < retryThreshold) {
                  String productName = CommonUtil.getProductName(productId);
                  String configFrequency = getRUMParamValue(productName, "RU_RETRY_FREQUENCY", false);
                  String ruFrequency = configFrequency != null ? configFrequency : "24";
                  Long currTime = System.currentTimeMillis();
                  Long nextRun = currTime + Long.valueOf(ruFrequency) * 60L * 60L * 1000L;
                  logger.log(Level.INFO, "TimeStamp(Current) : " + new Timestamp(currTime) + " (Next Day)" + new Timestamp(nextRun));
                  SchedulerUtil.updateScheduleTime("AutomaticDownloadSchedule", nextRun);
               }
            }
         } else {
            Persistence per = CommonUtil.getPersistence();
            List<String> tableList = new ArrayList<>();
            tableList.add("ADSProducts");
            tableList.add("ADSRUMPatchDetails");
            Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
            Criteria cri = new Criteria(Column.getColumn("ADSRUMPatchDetails", "STATUS_FLAG"), 0L, 6);
            DataObject dataObject = per.get(tableList, criteria);
            dataObject.deleteRows("ADSRUMPatchDetails", cri);
            per.update(dataObject);
            String homeDir = System.getProperty("server.home");
            File ppmInfo = new File(homeDir, File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
            ppmInfo.delete();
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void moveRUMAuditFromFile() {
      try {
         Boolean sendMail = false;
         Boolean updateStatus = null;
         String buildNo = CommonUtil.getBuildNumber();
         JSONArray processAudit = getProcessAuditFromFile();

         for (int i = 0; i < processAudit.length(); i++) {
            JSONObject json = processAudit.getJSONObject(i);
            RoboUpdateUtil.updateRUMProcessAudit(json);
         }

         JSONArray arr = getAuditFromFile();
         String failedBuild = buildNo;
         logger.log(Level.INFO, "Roboupdate Audit from file : " + arr + " : " + buildNo);

         for (int i = 0; i < arr.length(); i++) {
            JSONObject json = arr.getJSONObject(i);
            long tempBuildNo = Long.valueOf(json.optString("buildNo", "0"));
            long tempBaseBuild = Long.valueOf(json.optString("baseBuild", "0"));
            long currentBuildNo = Long.valueOf(buildNo);
            RoboUpdateUtil.updateAudit(json);
            if (tempBaseBuild <= currentBuildNo && currentBuildNo <= tempBuildNo) {
               sendMail = json.optBoolean("sendMail");
               updateStatus = json.optBoolean("updateStatus");
               failedBuild = json.optString("buildNo");
            }
         }

         logger.log(Level.INFO, "arr : " + (arr != null && arr.length() > 0));
         if (arr != null && arr.length() > 0 || processAudit != null && processAudit.length() > 0) {
            writeToFile(new JSONArray().toString(), roboUpdateAuditFile);
         }

         logger.log(Level.INFO, "sendMail : " + sendMail + " : " + updateStatus);
         if (sendMail && updateStatus != null) {
            ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getLocale((Long)null));
            String mailMessage = MessageFormat.format(rb.getString("ads.support.robo_update.updatefailed.message"), failedBuild);
            String mailTitle = rb.getString("ads.support.robo_update.updatefailed.title");
            if (updateStatus) {
               mailMessage = MessageFormat.format(rb.getString("ads.support.robo_update.updatecompleted.message"), buildNo);
               mailTitle = rb.getString("ads.support.robo_update.updatecompleted.title");
            }

            JSONObject mailSettings = MailHandler.getMailSettings();
            mailSettings.put("MESSAGE", mailMessage);
            mailSettings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            mailSettings.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID"));
            mailSettings.put("SUBJECT", mailTitle);
            MailAction.sendMail(mailSettings);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static void cleanUpPPMFiles() {
      Thread t = new Thread(new Runnable() {
         @Override
         public void run() {
            String homeDir = System.getProperty("server.home");
            String fileName = homeDir + RoboUpdateFileUtil.mailSettingsTempFile;
            RoboUpdateFileUtil.logger.log(Level.INFO, "Going to delete " + fileName);
            FileUtil.deleteFile(fileName);
            String tempFolderName = homeDir + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "temp";
            File tempFile = new File(tempFolderName);
            FileUtil.deleteDir(tempFile);
            String patchTempFile = homeDir + File.separator + "patchtemp";
            tempFile = new File(patchTempFile);
            FileUtil.deleteDir(tempFile);
            String retainCount = CommonUtil.getProductParamValue("PPM_RETAIN_COUNT");
            if (retainCount != null) {
               DiskSpaceHandler.cleanPatch(Integer.valueOf(retainCount), false);
            }
         }
      });
      t.start();
   }

   public static void movePatchDetailsToFile(String productName) {
      try {
         logger.log(Level.INFO, "Moving Patch details from DB to file...");
         JSONArray arr = new JSONArray();
         String ruRetryThreshold = getRUMParamValue("RU_RETRY_THRESHOLD");
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         SelectQuery query = QueryConstructor.get(tableList, isLeftJoins, criteria);
         SortColumn sortColumn = new SortColumn("ADSRUMPatchDetails", "BUILD_NO", false);
         query.addSortColumn(sortColumn);
         DataObject dataObject = per.get(query);
         Iterator iterator = dataObject.getRows("ADSRUMPatchDetails");

         while (iterator.hasNext()) {
            JSONObject json = new JSONObject();
            Row row = (Row)iterator.next();
            json.put("PRODUCT_ID", String.valueOf(row.get("PRODUCT_ID")));
            json.put("PRODUCT_VERSION", String.valueOf(row.get("VERSION")));
            json.put("BUILD_NO", String.valueOf(row.get("BUILD_NO")));
            json.put("PPM_URL", String.valueOf(row.get("PATCH_FILE")));
            json.put("BASE_BUILD", row.get("BASE_BUILD") != null ? String.valueOf(row.get("BASE_BUILD")) : "0");
            json.put("STATUS", String.valueOf(row.get("STATUS_FLAG")));
            json.put("TRIED_COUNT", "0");
            json.put("RETRY_THRESHOLD", ruRetryThreshold != null ? ruRetryThreshold : "0");
            arr.put(json);
         }

         writeToFile(arr.toString(), File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static JSONObject getRUMParamsFromFile() {
      JSONObject paramData = new JSONObject();
      String homeDir = System.getProperty("server.home");
      File file = new File(homeDir, roboUpdateParamFile);

      try {
         if (file.exists()) {
            String jsonString = FileUtils.readFileToString(file, "UTF-8");
            if (!"".equals(jsonString)) {
               paramData = new JSONObject(jsonString);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return paramData;
   }

   public static void updateRUMParamsToFile(JSONObject paramData) {
      try {
         paramData = paramData != null ? paramData : getRUMParams(CommonUtil.getProductName());
         writeToFile(paramData.toString(), roboUpdateParamFile);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static JSONObject getRUMParams(String productName) {
      JSONObject paramData = new JSONObject();

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(Arrays.asList("ADSRUMParams", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0));
         if (obj.containsTable("ADSRUMParams")) {
            Iterator iterator = obj.getRows("ADSRUMParams");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               paramData.put(String.valueOf(row.get("PARAM_NAME")), String.valueOf(row.get("PARAM_VALUE")));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      String ruSecretKey = SecretHandler.getSecret("RU_ENCRYPT_DECRYPT");
      if (ruSecretKey != null) {
         paramData.put("RU_ENCRYPT_DECRYPT", ruSecretKey);
      }

      return paramData;
   }

   public static String getRUMParamValue(String paramName) {
      return getRUMParamValue(null, paramName, false);
   }

   public static String getRUMParamValueFromFile(String paramName) {
      return getRUMParamValue(null, paramName, true);
   }

   public static String getRUMParamValue(String productName, String paramName, boolean readFromFile) {
      String paramValue = null;

      try {
         if (productName != null && !productName.equalsIgnoreCase(CommonUtil.getProductName())) {
            JSONObject paramData = getRUMParams(productName);
            paramValue = paramData.optString(paramName);
         } else if (roboUpdateParams != null && roboUpdateParams.has(paramName)) {
            paramValue = roboUpdateParams.optString(paramName, null);
         } else {
            roboUpdateParams = readFromFile ? getRUMParamsFromFile() : getRUMParams(CommonUtil.getProductName());
            paramValue = roboUpdateParams.optString(paramName, null);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return paramValue;
   }

   public static void setMailSettingsToFile() {
      try {
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (mailSettings.optBoolean("IS_MODERN_SMTP_AUTH")) {
            Token tokens = OAuthUtil.getTokenUsingCredentialId(mailSettings.getLong("AUTH_CREDENTIAL_ID"));
            mailSettings.put("TOKENS", new JSONObject(tokens));
            mailSettings.put("PROXY_SETTING", ProxyHandler.getProxySettings());
            mailSettings.put("PERSIST_TOKEN", false);
         }

         MailInterface mailHandler = MailHandler.getMailInterfaceFromSettings(mailSettings);
         String mailHandlerClassName = mailHandler.getClass().getName();
         mailSettings.put("MAIL_HANDLER", mailHandlerClassName);
         String homeDir = System.getProperty("server.home");
         CommonUtil.isValidLocation(homeDir + roboUpdateConfTempDir);
         logger.log(Level.INFO, "Going to write mail details to file");
         String secretKey = SecretHandler.getSecret("RU_ENCRYPT_DECRYPT");
         secretKey = secretKey != null ? secretKey : getRUMParamValue("RU_ENCRYPT_DECRYPT");
         String className = getRUMParamValue("FILE_ENDECRYPT_CLASS");
         SecurityCipher encryptor = (SecurityCipher)(className != null ? (SecurityCipher)Class.forName(className).newInstance() : new AES256BlockCipher());
         String encryptedStr = encryptor.encrypt(mailSettings.toString(), secretKey);
         writeToFile(encryptedStr, mailSettingsTempFile);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error Getting writing mail settings to file ", var8.getMessage());
      }
   }

   public static JSONObject getMailSettingsFromFile() throws Exception {
      String homeDir = System.getProperty("server.home");
      String mailConfigFile = homeDir + mailSettingsTempFile;
      File file = new File(mailConfigFile);
      String encryptedStr = file.exists() ? FileUtil.getFileContent(mailConfigFile, null) : null;
      JSONObject mailSettings = null;

      try {
         String secreateKey = getRUMParamValue(null, "RU_ENCRYPT_DECRYPT", true);
         String className = getRUMParamValue(null, "FILE_ENDECRYPT_CLASS", true);
         SecurityCipher decryptor = (SecurityCipher)(className != null ? (SecurityCipher)Class.forName(className).newInstance() : new AES256BlockCipher());
         mailSettings = encryptedStr != null ? new JSONObject(decryptor.decrypt(encryptedStr, secreateKey)) : null;
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return mailSettings;
   }

   public static void prepareFilesForUpdate() {
      setMailSettingsToFile();
      updateRUMParamsToFile(null);
   }

   public static void resetUpdateProcess() {
      try {
         String homeDir = System.getProperty("server.home");
         File file = new File(homeDir, File.separator + "Patch" + File.separator + "RoboUpdatePPMInfo.json");
         file.delete();
         String tempFolderName = homeDir + File.separator + "Patch" + File.separator + "Roboupdate" + File.separator + "temp";
         File tempFile = new File(tempFolderName);
         FileUtil.deleteDir(tempFile);
         String patchTempFile = homeDir + File.separator + "patchtemp";
         tempFile = new File(patchTempFile);
         FileUtil.deleteDir(tempFile);
         String fs = File.separator;
         String ruDir = homeDir + fs + "patch" + fs + "Roboupdate";
         File[] ruFiles = new File(ruDir).listFiles(new SuffixFileFilter(".ppm"));
         if (ruFiles != null) {
            for (File ruFile : ruFiles) {
               FileUtils.deleteQuietly(ruFile);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }
}
