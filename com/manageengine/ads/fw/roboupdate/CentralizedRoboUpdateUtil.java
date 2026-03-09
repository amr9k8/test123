package com.manageengine.ads.fw.roboupdate;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class CentralizedRoboUpdateUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static HashMap<Long, JSONObject> patchDetailsCache = new HashMap<>();
   public static HashMap<Long, TimerTask> productvsTask = new HashMap<>();
   public static AtomicBoolean isParentProductUpgrading = new AtomicBoolean(false);

   public static JSONArray getIntegratedProductsPatchDetails(ADSResourceBundle rb) {
      JSONArray result = new JSONArray();
      JSONObject prodDetails = null;
      JSONObject featuredProducts = FeatureUtil.getFeatures("CENTRALIZED_ROBO_UPDATER");
      featuredProducts.remove(String.valueOf(CommonUtil.getProductId()));
      Iterator keys = featuredProducts.keys();

      while (keys.hasNext()) {
         try {
            Long productId = featuredProducts.getJSONObject(String.valueOf(keys.next())).getLong("PRODUCT_ID");
            if (featuredProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED")) {
               Criteria c = new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "PRODUCT_ID"), productId, 0);
               c = DBUtil.andCriteria(
                  c,
                  DBUtil.orCriteria(
                     new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "STATUS_FLAG"), 4L, 0),
                     new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "STATUS_FLAG"), 8L, 0)
                  )
               );
               Row r = DBUtil.getFirstRow("ADSCentralizedRoboUpdateAudit", c);
               Long currentBuild = null;
               Long statusCode = null;
               if (r != null) {
                  currentBuild = (Long)r.get("CURRENT_BUILD_NO");
                  statusCode = (Long)r.get("STATUS_FLAG");
               }

               try {
                  JSONObject patchJSON = null;
                  if (patchDetailsCache.containsKey(productId)) {
                     patchJSON = patchDetailsCache.get(productId);
                  } else {
                     Properties params = new Properties();
                     params.put("PRODUCT_ID", productId);
                     RestAPI api = new RestAPI();
                     api.execute(productId, "GET_CENTRALIZED_ROBOUPDATE_DETAILS", params);
                     prodDetails = api.getResponseJSON();
                     if (RestAPIUtil.isAuthorizationFailed(prodDetails)) {
                        throw new Exception("UNAUTHORIZED");
                     }

                     patchJSON = prodDetails.getJSONArray("AVAILABLE_PATCH_DETAILS").getJSONObject(0);
                     if (patchJSON.optLong("UPDATE_STATUS_FLAG") == 16L) {
                        throw new Exception("DOWNLOAD_NOT_COMPLETED");
                     }

                     if (currentBuild != null) {
                        changeStatus(productId, patchJSON.getLong("CURRENT_BUILD_NO"), (Long)r.get("LATEST_PPM_BUILD_NO"), c);
                     }
                  }

                  if (patchJSON.optBoolean("CENTRALIZED_ROBO_UPDATE_SUPPORTED", true)) {
                     getReleaseNoteLink(patchJSON, productId, rb);
                     result.put(patchJSON);
                  }
               } catch (Exception var13) {
                  prodDetails = new JSONObject();
                  getReleaseNoteLink(prodDetails, productId, rb);
                  prodDetails.put("PRODUCT_ID", productId);
                  if (statusCode != null && statusCode.equals(4L)) {
                     long ppmStatusCode = var13.getMessage().equals("DOWNLOAD_NOT_COMPLETED") ? 16L : 32L;
                     prodDetails.put("UPDATE_STATUS_FLAG", ppmStatusCode);
                     prodDetails.put("CURRENT_BUILD_NO", currentBuild);
                  } else if (statusCode != null && statusCode.equals(8L)) {
                     prodDetails.put("UPDATE_STATUS_FLAG", 128L);
                     prodDetails.put("CURRENT_BUILD_NO", currentBuild);
                  } else if (var13.getMessage().equals("UNAUTHORIZED")) {
                     prodDetails.put("UPDATE_STATUS_FLAG", 1025L);
                  } else {
                     prodDetails.put("UPDATE_STATUS_FLAG", 512L);
                  }

                  result.put(prodDetails);
               }
            }
         } catch (Exception var14) {
            logger.log(Level.INFO, "Exception occured while getting IntegratedProductsPatchDetails", (Throwable)var14);
         }
      }

      return result;
   }

   public static JSONObject getUpgradeStatus(JSONObject queryParams) {
      JSONObject upgradeStatus = null;

      try {
         JSONObject patchDetails = new JSONObject(queryParams.getString("PATCH_DETAILS"));
         Long productId = patchDetails.getLong("PRODUCT_ID");
         if (patchDetailsCache.isEmpty() && productvsTask.isEmpty() && !isParentProductUpgrading.get()) {
            String currentBuilNo = patchDetails.optString("CURRENT_BUILD_NO", null);
            String ppmBuildNO = patchDetails.optString("BUILD_NO", null);
            boolean isPPMDownloaded = queryParams.optBoolean("IS_PPM_DOWNLOADED");
            if (!isPPMDownloaded) {
               patchDetails.put("UPDATE_STATUS_FLAG", 16L);
            }

            patchDetailsCache.put(productId, patchDetails);
            Properties params = new Properties();
            params.put("IS_PPM_DOWNLOADED", isPPMDownloaded);

            try {
               RestAPI api = new RestAPI();
               api.execute(productId, "PERFORM_ROBOUPDATE", params);
               upgradeStatus = api.getResponseJSON();
            } catch (Exception var13) {
               logger.log(Level.INFO, "Exception occured: ", (Throwable)var13);
               upgradeStatus = new JSONObject();
               if (var13.getMessage().equals("Read timed out")) {
                  upgradeStatus.put("PERFORM_RU_STATUS", true);
                  upgradeStatus.put("UPDATE_STATUS_FLAG", 64L);
               } else {
                  upgradeStatus.put("UPDATE_STATUS_FLAG", 512L);
               }
            }

            if (upgradeStatus.optBoolean("RESTART_SERVER")) {
               upgradeStatus.put("RESTART_SERVER", false);
            }

            if (upgradeStatus.optBoolean("PERFORM_RU_STATUS")) {
               DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
               Row row = new Row("ADSCentralizedRoboUpdateAudit");
               row.set("PRODUCT_ID", productId);
               row.set("CURRENT_BUILD_NO", currentBuilNo);
               row.set("LATEST_PPM_BUILD_NO", ppmBuildNO);
               row.set("STATUS_FLAG", 4L);
               dataObject.addRow(row);
               CommonUtil.getPersistence().add(dataObject);
               Long delayAndPeriod = Long.valueOf(CommonUtil.getProductParamValue("CENTRALIZED_RU_TIMER_DELAY", "600000"));
               Timer timer = new Timer();
               TimerTask upl = new CentralizedRoboUpdateUtil.UpdateStatusListner(productId);
               timer.schedule(upl, delayAndPeriod, delayAndPeriod);
               productvsTask.put(productId, upl);
            }

            patchDetailsCache.clear();
         } else {
            upgradeStatus = new JSONObject();
            upgradeStatus.put("UPDATE_STATUS_FLAG", 1024L);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occured in getUpgradeStatus", (Throwable)var14);
      }

      return upgradeStatus;
   }

   public static boolean isCentralizedRUSupported() {
      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         return dataProvider.isCentralizedRUSupported();
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception occured in isCentralizedRUSupported", (Throwable)var1);
         return false;
      }
   }

   public static JSONArray getChildPatchDetails(HttpServletRequest request, JSONObject queryParams, ADSResourceBundle rb) throws Exception {
      boolean isCentralizedRUSupported = isCentralizedRUSupported();
      JSONArray result = new JSONArray();
      JSONObject prodDetails = new JSONObject();
      prodDetails.put("CENTRALIZED_ROBO_UPDATE_SUPPORTED", isCentralizedRUSupported);
      if (!isCentralizedRUSupported) {
         result.put(prodDetails);
      } else if (!patchDetailsCache.isEmpty()) {
         prodDetails.put("UPDATE_STATUS_FLAG", 16L);
         result.put(prodDetails);
      } else {
         Boolean isHAEnabled = HAHandler.isHAEnabled();
         Boolean isLBEnabled = FeatureUtil.isFeatureConfigured("LOAD_BALANCING");
         Boolean isDBSupported = BackupDBUtil.isDBSupported();
         String buildNumber = CommonUtil.getBuildNumber();
         if (!isHAEnabled && !isLBEnabled && isDBSupported) {
            try {
               prodDetails = RoboUpdateUtil.getPatchStatus(request);
            } catch (Exception var11) {
               prodDetails.put("UPDATE_STATUS_FLAG", 256L);
               prodDetails.put("CURRENT_BUILD_NO", buildNumber);
            }
         } else {
            prodDetails.put("CURRENT_BUILD_NO", buildNumber);
         }

         prodDetails.put("IS_UPDATE_AUDIT_AVAILABLE", RoboUpdateHandler.isRUMAuditAvailable());
         prodDetails.put("IS_HA_ENABLED", isHAEnabled);
         prodDetails.put("IS_LOAD_BALANCING_ENABLED", isLBEnabled);
         prodDetails.put("IS_DB_SUPPORTED", isDBSupported);
         prodDetails.put("PRODUCT_ID", queryParams.getLong("PRODUCT_ID"));
         result.put(prodDetails);
      }

      return result;
   }

   public static JSONObject performRoboUpdate(JSONObject queryParams) throws Exception {
      JSONObject upgradeStatus = null;

      try {
         if (queryParams.optBoolean("IS_PPM_DOWNLOADED")) {
            upgradeStatus = new JSONObject();
            upgradeStatus.put("PERFORM_RU_STATUS", true);
            upgradeStatus.put("RESTART_SERVER", true);
         } else {
            JSONObject proxySettings = ProxyHandler.getProxySettings();
            CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
            checkPatchVersion.setProxy(proxySettings);
            boolean patchAvailable = checkPatchVersion.isPatchAvailableForDownload(CommonUtil.getProductName());
            if (patchAvailable) {
               List<Properties> patchList = checkPatchVersion.getPatchList();
               patchDetailsCache.put(CommonUtil.getProductId(), new JSONObject().put("UPDATE_STATUS_FLAG", 16L));
               upgradeStatus = RoboUpdateUtil.downloadPPM(patchList);
               if (upgradeStatus.optBoolean("IS_DOWNLOAD_DONE")) {
                  upgradeStatus.put("RESTART_SERVER", true);
                  upgradeStatus.put("PERFORM_RU_STATUS", true);
               }

               patchDetailsCache.clear();
            }
         }
      } catch (Exception var6) {
         upgradeStatus = new JSONObject();
         upgradeStatus.put("IS_DOWNLOAD_DONE", false);
         logger.log(Level.INFO, "Exception occured in performRoboUpdate:", (Throwable)var6);
      }

      return upgradeStatus;
   }

   private static void changeStatus(Long productId, Long currentBuild, Long latestBuild, Criteria c) {
      try {
         if (productvsTask.containsKey(productId)) {
            TimerTask upl = productvsTask.get(productId);
            upl.cancel();
            productvsTask.remove(productId);
         }

         Long status = 2L;
         if (currentBuild.equals(latestBuild) || currentBuild > latestBuild) {
            status = 0L;
         }

         DBUtil.updateColumn("ADSCentralizedRoboUpdateAudit", c, "STATUS_FLAG", String.valueOf(status));
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private static void getReleaseNoteLink(JSONObject prodDetails, Long productId, ADSResourceBundle rb) {
      JSONObject productInfo = CommonUtil.getProductInfo(productId);
      if (productInfo.has("RELEASE_NOTE_LINK")) {
         prodDetails.put("RELEASE_NOTE_LINK", rb.getString(productInfo.getString("RELEASE_NOTE_LINK")));
      }

      prodDetails.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productId));
      prodDetails.put("PRODUCT_TAG_NAME", CommonUtil.getProductTagName(productId).toLowerCase());
      prodDetails.put("PRODUCT_ICON_STYLE", CommonUtil.getProductIconStyle(productId));
   }

   public static JSONObject getUpgradeAudit(JSONObject queryParams) {
      JSONObject upgradeAudit = new JSONObject();
      if (CommonUtil.isParentProduct()) {
         try {
            Long productId = queryParams.has("PRODUCT_ID") ? queryParams.getLong("PRODUCT_ID") : 0L;
            JSONObject settings = TimeUtil.getConfiguredSettings();
            String dateTimeFormat = settings.getString("DATE_TIME_FORMAT");
            JSONObject timeFormat = new JSONObject();
            timeFormat.put("TIME_FORMAT", dateTimeFormat);
            Properties params = new Properties();
            params.put("GET_UPGRADE_AUDIT", true);
            params.put("DATE_FORMAT", timeFormat);
            RestAPI api = new RestAPI();
            api.execute(productId, "GET_CENTRALIZED_ROBOUPDATE_DETAILS", params);
            JSONObject apiResponse = api.getResponseJSON();
            JSONArray history = apiResponse.getJSONArray("UPDATE_AUDIT");
            int pos = dateTimeFormat.contains(" hh") ? dateTimeFormat.indexOf(" hh") : dateTimeFormat.indexOf(" HH");
            String dateOnly = dateTimeFormat.substring(0, pos);
            String timeOnly = dateTimeFormat.substring(pos + 1);
            SimpleDateFormat sdf = new SimpleDateFormat(dateTimeFormat);

            for (int i = 0; i < history.length(); i++) {
               Date updatedDateTime = sdf.parse(history.getJSONObject(i).getString("UPDATE_TIME"));
               Calendar cal = Calendar.getInstance();
               cal.setTime(updatedDateTime);
               SimpleDateFormat dateFormatter = new SimpleDateFormat(dateOnly);
               SimpleDateFormat timeFormatter = new SimpleDateFormat(timeOnly.replace("z", ""));
               history.getJSONObject(i).put("STARTED_DATE", dateFormatter.format(cal.getTime()));
               history.getJSONObject(i).put("STARTED_TIME", timeFormatter.format(cal.getTime()));
            }

            upgradeAudit.put("UPDATE_AUDIT", history);
         } catch (Exception var20) {
            logger.log(Level.INFO, "Exception occured in getUpgradeAudit", (Throwable)var20);
         }
      } else {
         try {
            JSONArray history = RoboUpdateHandler.getUpdateHistoryList(new JSONObject(queryParams.getString("DATE_FORMAT")));
            upgradeAudit.put("UPDATE_AUDIT", history);
         } catch (Exception var19) {
            logger.log(Level.INFO, "Exception occured in getUpgradeAudit", (Throwable)var19);
         }
      }

      return upgradeAudit;
   }

   public static void changeStatusToAbort() {
      changeStatusToAbort(null);
   }

   public static void changeStatusToAbort(Long productId) {
      Criteria c = new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "STATUS_FLAG"), 4L, 0);
      if (productId != null) {
         c = DBUtil.andCriteria(c, new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "PRODUCT_ID"), productId, 0));
      }

      try {
         DBUtil.updateRow("ADSCentralizedRoboUpdateAudit", c, new JSONObject().put("STATUS_FLAG", 8L));
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occured while changing status in UpdateStatusListner", (Throwable)var3);
      }
   }

   public static boolean isUpgradeProcessAllowed() {
      boolean isAnyChildProductUpgrading = false;
      if (CommonUtil.isParentProduct() && isCentralizedRUFeatureEnabled(String.valueOf(CommonUtil.getProductId()))) {
         JSONObject productStatus = new JSONObject();
         new CentralizedRoboUpdateUtil.CheckUpdateStatus().updateRunningStatus(productStatus);
         isAnyChildProductUpgrading = productStatus.optBoolean("IS_ANY_UPDATE_IN_PROGRESS");
      }

      return !isAnyChildProductUpgrading && !isParentProductUpgrading.get();
   }

   public static boolean checkPatchDetails(JSONArray patchDetails) {
      JSONObject patch = null;

      for (int i = 0; i < patchDetails.length(); i++) {
         try {
            patch = patchDetails.getJSONObject(i);
            if (patch.optLong("UPDATE_STATUS_FLAG") == 32L || patch.optLong("UPDATE_STATUS_FLAG") == 16L) {
               return true;
            }
         } catch (Exception var4) {
            logger.log(Level.INFO, "Exception occure while checking checkPatchDetails: ", (Throwable)var4);
         }
      }

      return false;
   }

   public static void removeCentralizedRoboUpdateAudits(Long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "PRODUCT_ID"), productId, 0);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception Occured: ", (Throwable)var2);
      }
   }

   public static boolean isCentralizedRUFeatureEnabled(String productId) {
      boolean isEnabled = false;

      try {
         JSONObject featuredProducts = FeatureUtil.getFeatures("CENTRALIZED_ROBO_UPDATER");
         if (featuredProducts.has(productId)) {
            isEnabled = featuredProducts.getJSONObject(productId).optBoolean("IS_ENABLED");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred in isCentralizedRUFeatureEnabled:", var3.getMessage());
      }

      return isEnabled;
   }

   public static class CheckUpdateStatus extends Thread {
      private boolean isAnyProcessRunning = false;
      private boolean isChildProductAvailable = false;
      private Logger logger = Logger.getLogger("ADSLogger");

      public boolean getUpdateRunningStatus() {
         return this.isAnyProcessRunning;
      }

      public boolean isChildProductAvailable() {
         return this.isChildProductAvailable;
      }

      public void setUpdateProcessStatus(boolean isAnyProcessRunning) {
         this.isAnyProcessRunning = isAnyProcessRunning;
      }

      public void setChildProductAvailableStatus(boolean isChildProductAvailable) {
         this.isChildProductAvailable = isChildProductAvailable;
      }

      @Override
      public void run() {
         if (CommonUtil.isParentProduct() && CentralizedRoboUpdateUtil.isCentralizedRUFeatureEnabled(String.valueOf(CommonUtil.getProductId()))) {
            try {
               JSONObject productStatus = new JSONObject();
               this.updateRunningStatus(productStatus);
               this.setUpdateProcessStatus(productStatus.optBoolean("IS_ANY_UPDATE_IN_PROGRESS"));
               this.setChildProductAvailableStatus(productStatus.optBoolean("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU"));
            } catch (Exception var2) {
               this.logger.log(Level.INFO, " ", (Throwable)var2);
            }
         }
      }

      public void updateRunningStatus(JSONObject productStatus) {
         if (!CentralizedRoboUpdateUtil.patchDetailsCache.isEmpty()) {
            productStatus.put("IS_ANY_UPDATE_IN_PROGRESS", true);
            productStatus.put("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU", true);
         } else {
            try {
               Criteria c = new Criteria(Column.getColumn("ADSCentralizedRoboUpdateAudit", "STATUS_FLAG"), 4L, 0);
               Row r = DBUtil.getFirstRow("ADSCentralizedRoboUpdateAudit", c);
               Properties params = new Properties();
               params.put("GET_PRODUCT_RUNNING_STATUS", true);
               if (r != null) {
                  Long productId = (Long)r.get("PRODUCT_ID");

                  try {
                     RestAPI api = new RestAPI();
                     api.execute(productId, "GET_CENTRALIZED_ROBOUPDATE_DETAILS", params);
                     JSONObject responseDetails = api.getResponseJSON();
                     if (responseDetails.optLong("UPDATE_STATUS_FLAG") == 16L) {
                        productStatus.put("IS_ANY_UPDATE_IN_PROGRESS", true);
                     } else {
                        CentralizedRoboUpdateUtil.changeStatus(productId, responseDetails.getLong("CURRENT_BUILD_NO"), (Long)r.get("LATEST_PPM_BUILD_NO"), c);
                     }
                  } catch (Exception var11) {
                     if (!var11.getMessage().contains("Connection refused")) {
                        throw new Exception(var11.getMessage());
                     }

                     this.logger.log(Level.INFO, "Exception occure while checking process running status: ", (Throwable)var11);
                     productStatus.put("IS_ANY_UPDATE_IN_PROGRESS", true);
                  }

                  productStatus.put("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU", true);
               } else {
                  JSONObject featuredProducts = FeatureUtil.getFeatures("CENTRALIZED_ROBO_UPDATER");
                  featuredProducts.remove(String.valueOf(CommonUtil.getProductId()));
                  Iterator keys = featuredProducts.keys();

                  while (keys.hasNext()) {
                     try {
                        Long productId = featuredProducts.getJSONObject(keys.next().toString()).getLong("PRODUCT_ID");
                        if (featuredProducts.getJSONObject(String.valueOf(productId)).optBoolean("IS_ENABLED")) {
                           RestAPI api = new RestAPI();
                           api.execute(productId, "GET_CENTRALIZED_ROBOUPDATE_DETAILS", params);
                           JSONObject responseDetails = api.getResponseJSON();
                           if (responseDetails.optBoolean("CENTRALIZED_ROBO_UPDATE_SUPPORTED")) {
                              productStatus.put("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU", true);
                              break;
                           }
                        }
                     } catch (Exception var10) {
                        this.logger.log(Level.INFO, "Exception occured:", (Throwable)var10);
                     }
                  }
               }
            } catch (Exception var12) {
               this.logger.log(Level.INFO, "Exception occured: ", (Throwable)var12);
            }
         }
      }
   }

   public static class UpdateStatusListner extends TimerTask {
      Long productId;

      public UpdateStatusListner(Long productId) {
         this.productId = productId;
      }

      @Override
      public void run() {
         CentralizedRoboUpdateUtil.logger.log(Level.INFO, "Going to abort Child product update status");
         CentralizedRoboUpdateUtil.changeStatusToAbort(this.productId);
         CentralizedRoboUpdateUtil.productvsTask.remove(this.productId);
         this.cancel();
      }
   }
}
