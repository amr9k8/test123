package com.manageengine.idmf.fw.conditionalaccess;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPGeoLocationDataCollector {
   private static Logger capGeoLocationDataCollectorLogger = Logger.getLogger(CAPGeoLocationDataCollector.class.getName());
   private static CAPGeoLocationDataCollector capGeoLocationDataCollectorInstance = null;
   public static final String CREATOR_V2_DOWLOAD_URL_FORMAT = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}/{3}/{4}/download?filepath={5}&privatelink={6}";
   public static final String GEO_DATA_TABLE = "IPGeoLocationData";
   public static final String IP_RANGE_START = "IP_RANGE_START";
   public static final String IP_RANGE_END = "IP_RANGE_END";
   public static final String COUNTRY_CODE = "COUNTRY_CODE";
   public static final String DENY_UPDATE = "DENY_UPDATE";
   public static final String PARTIAL_UPDATE = "PARTIAL_UPDATE";
   public static final String FULL_UPDATE = "FULL_UPDATE";
   public static final String GEO_VERSION = "IDMF_CA_LAST_UPDATED_GEO_VERSION";
   public static final String ADS_PRODUCT_PARAMS_TABLE = "ADSProductParams";

   public static synchronized CAPGeoLocationDataCollector getInstance() {
      if (capGeoLocationDataCollectorInstance == null) {
         capGeoLocationDataCollectorInstance = new CAPGeoLocationDataCollector();
      }

      return capGeoLocationDataCollectorInstance;
   }

   public void updateGeoLocationInfo() {
      try {
         if (isGeoLocationEnabledForAnyPolicy()) {
            JSONObject geoFileDetails = getFileDetailsFromCreator("Sno == \"GeoInfo\"");
            JSONObject geoFileDataUrlDetails = checkForFullSync(geoFileDetails, "GeoInfo");
            if (geoFileDataUrlDetails.optBoolean("UPDATE_NEEDED")) {
               if (geoFileDataUrlDetails.optBoolean("IS_FULL_SYNC_NEEDED")) {
                  String fullSyncUrl = geoFileDataUrlDetails.optString("All_field");
                  if (!StrUtil.isEmpty(fullSyncUrl)) {
                     this.addGeoInfoDataInDB(fullSyncUrl, true);
                  }
               } else {
                  String expiredFieldUrl = geoFileDataUrlDetails.optString("Expired_field");
                  String newFieldUrl = geoFileDataUrlDetails.optString("New_field");
                  if (!StrUtil.isEmpty(expiredFieldUrl)) {
                     deleteExpiredData(expiredFieldUrl, "IPGeoLocationData", "IP_RANGE_START", "GeoInfo");
                  }

                  if (!StrUtil.isEmpty(newFieldUrl)) {
                     this.addGeoInfoDataInDB(newFieldUrl, false);
                  }
               }

               CommonUtil.setProductParamValue("IDMF_CA_LAST_UPDATED_GEO_VERSION", geoFileDetails.optString("Time", null));
            }
         }
      } catch (Exception var5) {
         capGeoLocationDataCollectorLogger.log(Level.INFO, "Exception in method updateGeoLocationInfo Method::" + var5.getMessage(), (Throwable)var5);
      }
   }

   public static JSONObject getFileDetailsFromCreator(String snoCriteria) {
      JSONObject fileDetails = new JSONObject();

      try {
         CreatorV2API creatorV2API = new CreatorV2API("ZA_THREAT_INFO");
         String viewLink = "Form_Report";
         JSONObject records = creatorV2API.viewRecords(viewLink, snoCriteria);
         String response = records.optString("RESPONSE_STR", null);
         JSONObject fileResponseObject = new JSONObject(response);
         JSONArray fileResponseData = fileResponseObject.getJSONArray("data");
         if (fileResponseData.length() > 0) {
            return fileResponseData.getJSONObject(0);
         }
      } catch (Exception var8) {
         capGeoLocationDataCollectorLogger.log(
            Level.INFO, "Exception while getting file details from creator form in getFileDetailsFromCreator:: " + var8.getMessage(), (Throwable)var8
         );
      }

      return fileDetails;
   }

   public static JSONObject checkForFullSync(JSONObject fileDetails, String fileName) {
      JSONObject syncDetails = new JSONObject();
      String syncUpdateStatus = null;
      if (fileName.equalsIgnoreCase("GeoInfo")) {
         syncUpdateStatus = checkGeoVersionUpdateStatus(fileDetails.optString("Time", null), fileDetails.optString("Last_time", null));
      }

      boolean isUpdatedNeeded = !syncUpdateStatus.equalsIgnoreCase("DENY_UPDATE");
      if (isUpdatedNeeded) {
         boolean isFullSyncNeeded = false;
         if (syncUpdateStatus.equalsIgnoreCase("PARTIAL_UPDATE")) {
            String newFieldFileName = fileDetails.optString("New_field", null);
            String expiredFieldFileName = fileDetails.optString("Expired_field", null);
            if (StrUtil.isEmpty(newFieldFileName) && StrUtil.isEmpty(expiredFieldFileName)) {
               isFullSyncNeeded = true;
            } else {
               String newFieldFileNameUrl = getCreatorUrlForFileName(newFieldFileName, "New_field", fileDetails.optString("ID"));
               String expiredFieldFileNameUrl = getCreatorUrlForFileName(expiredFieldFileName, "Expired_field", fileDetails.optString("ID"));
               syncDetails.put("New_field", newFieldFileNameUrl);
               syncDetails.put("Expired_field", expiredFieldFileNameUrl);
            }
         } else if (syncUpdateStatus.equalsIgnoreCase("FULL_UPDATE") || isFullSyncNeeded) {
            String fullSyncFileName = fileDetails.optString("All_field", null);
            String fullSyncUrl = getCreatorUrlForFileName(fullSyncFileName, "All_field", fileDetails.optString("ID"));
            syncDetails.put("All_field", fullSyncUrl);
            isFullSyncNeeded = true;
         }

         syncDetails.put("IS_FULL_SYNC_NEEDED", isFullSyncNeeded);
      }

      syncDetails.put("UPDATE_NEEDED", isUpdatedNeeded);
      return syncDetails;
   }

   public static String checkGeoVersionUpdateStatus(String time, String lastTime) {
      String updateStatus = "DENY_UPDATE";
      Float newVersionFromForm = Float.valueOf(time);
      Float previousVersionFromForm = Float.valueOf(lastTime);
      Float currentVersionInDB = Float.valueOf(CommonUtil.getProductParamValue("IDMF_CA_LAST_UPDATED_GEO_VERSION", "0"));
      if (currentVersionInDB < newVersionFromForm) {
         if (currentVersionInDB == previousVersionFromForm) {
            updateStatus = "PARTIAL_UPDATE";
         } else {
            updateStatus = "FULL_UPDATE";
         }
      }

      return updateStatus;
   }

   public static String getCreatorUrlForFileName(String fileName, String fieldName, String id) {
      JSONObject creatorApiDetails = CreatorV2API.getCreatorDetails("ZA_THREAT_INFO");
      String viewLink = "Form_Report";
      fileName = fileName.substring(fileName.indexOf("filepath") + 9);
      fileName = fileName.contains("&") ? fileName.substring(0, fileName.indexOf("&")) : fileName;
      return MessageFormat.format(
         "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}/{3}/{4}/download?filepath={5}&privatelink={6}",
         creatorApiDetails.optString("OWNER_NAME"),
         creatorApiDetails.optString("APP_LINK_NAME"),
         viewLink,
         id,
         fieldName,
         fileName,
         creatorApiDetails.optString("REPORT_PRIVATE_LINK")
      );
   }

   public void addGeoInfoDataInDB(String updateUrl, boolean isFullSync) {
      try {
         HttpURLConnection urlConnection = ADSURLConnection.openADSURLConnection(updateUrl);

         try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()))) {
            if (isFullSync) {
               RelationalAPI relapi = RelationalAPI.getInstance();
               relapi.truncateTable("IPGeoLocationData");
            }

            DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            String ipGeoData;
            for (int i = 0; (ipGeoData = bufferedReader.readLine()) != null; i++) {
               if (i > 0 && ipGeoData.trim().length() > 0) {
                  String[] splitGeoData = ipGeoData.split("\t");
                  Row row = new Row("IPGeoLocationData");
                  row.set("IP_RANGE_START", Long.parseLong(splitGeoData[0]));
                  row.set("IP_RANGE_END", Long.parseLong(splitGeoData[1]));
                  row.set("COUNTRY_CODE", splitGeoData[2]);
                  obj.addRow(row);
                  if (i % 1000 == 0) {
                     CommonUtil.getPersistence(new boolean[0]).add(obj);
                     obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
                  }
               }
            }

            if (!obj.isEmpty()) {
               CommonUtil.getPersistence(new boolean[0]).add(obj);
            }
         }
      } catch (Exception var21) {
         capGeoLocationDataCollectorLogger.log(Level.INFO, "updateGeoInfoData error message::" + var21.getMessage(), (Throwable)var21);
      }
   }

   public static void deleteExpiredData(String expiredFieldUrl, String tableName, String colName, String fileName) {
      try {
         HttpURLConnection urlConnection = ADSURLConnection.openADSURLConnection(expiredFieldUrl);

         try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()))) {
            ArrayList<String> list = new ArrayList<>();

            String geoData;
            for (int i = 0; (geoData = bufferedReader.readLine()) != null; i++) {
               if (!fileName.equalsIgnoreCase("GeoInfo") || fileName.equalsIgnoreCase("GeoInfo") && i > 0) {
                  list.add(geoData);
                  if (i % 1000 == 0) {
                     Criteria crit = new Criteria(Column.getColumn(tableName, colName), list.toArray(), 8);
                     DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
                     deleteQuery.setCriteria(crit);
                     CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
                     list.clear();
                  }
               }
            }

            if (!list.isEmpty()) {
               Criteria crit = new Criteria(Column.getColumn(tableName, colName), list.toArray(), 8);
               DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
               deleteQuery.setCriteria(crit);
               CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
               list.clear();
            }
         }
      } catch (Exception var22) {
         capGeoLocationDataCollectorLogger.log(Level.INFO, "Exception in method deleteIPExpiredData Method::" + var22.getMessage(), (Throwable)var22);
      }
   }

   public static boolean isGeoLocationEnabledForAnyPolicy() {
      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("IDMFConditionalAccessPoliciesVsFactors"));
         Criteria geoLocationCriteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "IS_ENABLED"), true, 0);
         geoLocationCriteria = geoLocationCriteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessFactors", "FACTOR_NAME"), "GEO", 0));
         Join join = new Join("IDMFConditionalAccessPoliciesVsFactors", "IDMFConditionalAccessFactors", new String[]{"FACTOR_ID"}, new String[]{"FACTOR_ID"}, 2);
         sq.addSelectColumn(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "*"));
         sq.setCriteria(geoLocationCriteria);
         sq.addJoin(join);
         DataObject geoLocationDataObject = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!geoLocationDataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         capGeoLocationDataCollectorLogger.log(Level.INFO, "Exception while getting geolocation enabled policy ::" + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }
}
