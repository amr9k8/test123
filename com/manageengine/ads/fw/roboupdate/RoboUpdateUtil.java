package com.manageengine.ads.fw.roboupdate;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.util.JarFileUtil;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateInfoParser;
import com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.me.tools.zcutil.METrack;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URLEncoder;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.FileSystemUtils;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class RoboUpdateUtil extends com.manageengine.ads.fw.onpremise.roboupdate.RoboUpdateUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static JSONObject failedUpdateDetails = null;
   private static Object sap = null;
   private static String fs = File.separator;

   public static void initializeStandAloneInstance() {
      if (sap == null) {
         try {
            sap = Class.forName("com.adventnet.persistence.StandAlonePersistence").newInstance();
         } catch (Exception var1) {
            logger.log(Level.INFO, " ", (Throwable)var1);
         }
      }
   }

   public static boolean isPatchAvaiable(String productName) {
      boolean patchAvailable = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            patchAvailable = (Boolean)r.get("IS_PATCH_AVAILABLE");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return patchAvailable;
   }

   public static boolean isConnectionFailed(String productName) {
      boolean connectionFailed = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            connectionFailed = (Boolean)r.get("IS_CONNECTION_FAILED");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return connectionFailed;
   }

   public static JSONObject isPatchAvaiableOrConnectionFailed(String productName) {
      JSONObject columnDetails = null;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            columnDetails = new JSONObject();
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            columnDetails.put("IS_PATCH_AVAILABLE", (Boolean)r.get("IS_PATCH_AVAILABLE"));
            columnDetails.put("IS_CONNECTION_FAILED", (Boolean)r.get("IS_CONNECTION_FAILED"));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return columnDetails;
   }

   public static void updateColumnsAllProducts(Properties patchAvailable, Properties connectionFailed) {
      Persistence per = CommonUtil.getPersistence();

      try {
         DataObject obj = per.get(Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), null, 1));
         if (obj.containsTable("ADSRUMServerDetails")) {
            for (String productName : patchAvailable.keySet()) {
               Row r = obj.getRow("ADSRUMServerDetails", new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0));
               r.set("IS_PATCH_AVAILABLE", MetaDataUtil.convert((String)patchAvailable.get(productName), r.getColumnType("IS_PATCH_AVAILABLE")));
               r.set("IS_CONNECTION_FAILED", MetaDataUtil.convert((String)connectionFailed.get(productName), r.getColumnType("IS_CONNECTION_FAILED")));
               obj.updateRow(r);
            }

            per.update(obj);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   public static void updateColumnsSelfProduct(String productName, boolean x, boolean y) {
      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            r.set("IS_PATCH_AVAILABLE", MetaDataUtil.convert(String.valueOf(x), r.getColumnType("IS_PATCH_AVAILABLE")));
            r.set("IS_CONNECTION_FAILED", MetaDataUtil.convert(String.valueOf(y), r.getColumnType("IS_CONNECTION_FAILED")));
            obj.updateRow(r);
            per.update(obj);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public static void updateIsConnectionFailed(String productName, boolean x) {
      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            r.set("IS_CONNECTION_FAILED", MetaDataUtil.convert(String.valueOf(x), r.getColumnType("IS_CONNECTION_FAILED")));
            obj.updateRow(r);
            per.update(obj);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static void updateIsPatchAvailable(String productName, boolean x) {
      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(
            Arrays.asList("ADSRUMServerDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0)
         );
         if (obj.containsTable("ADSRUMServerDetails")) {
            Row r = obj.getFirstRow("ADSRUMServerDetails");
            r.set("IS_PATCH_AVAILABLE", MetaDataUtil.convert(String.valueOf(x), r.getColumnType("IS_PATCH_AVAILABLE")));
            obj.updateRow(r);
            per.update(obj);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static String getRUMParam() {
      String url = null;

      try {
         url = getRoboUpdateCreatorURL();
         Properties productDetails = CommonUtil.getProductDetails();
         String existingProductName = (String)productDetails.get("product.name");
         String existingBuildNumber = (String)productDetails.get("product.build_number");
         String[] emailId = CreatorCriteriaUtil.getEmail(false);
         JSONObject locationDetails = CountryUtil.getLocationDetails();
         String country = locationDetails.has("countryName") ? locationDetails.optString("countryName").toUpperCase() : null;
         String productLocale = I18NUtil.getProductLocale().toString().toUpperCase();
         String customerId = "unknown";

         try {
            customerId = METrack.getCustomerID();
         } catch (Exception var19) {
            logger.log(Level.INFO, "RobuopdateUtil.parseCreatorList:Exception in getting CustomerId ", var19.getMessage());
         }

         JSONObject criteriaObject = constructCriteria(existingProductName, existingBuildNumber, null, emailId, customerId, country, productLocale);
         String productCriteria = criteriaObject.optString("productCriteria", null);
         String buildNumberCriteria = criteriaObject.optString("higherBuildNumberCriteria", null);
         String subscriberCriteria = criteriaObject.optString("subscriberCriteria", null);
         String excludedEmailCriteria = criteriaObject.optString("excludedEmailCriteria", null);
         String excludedCustomerIdCriteria = criteriaObject.optString("excludedCustomerIdCriteria", null);
         String localeIncludedCriteria = criteriaObject.optString("localeIncludedCriteria", null);
         String localeExcludedCriteria = criteriaObject.optString("localeExcludedCriteria", null);
         String localeCriteria = localeIncludedCriteria + " && " + localeExcludedCriteria;
         String criteria = "("
            + productCriteria
            + " && "
            + buildNumberCriteria
            + " && "
            + subscriberCriteria
            + " && "
            + excludedEmailCriteria
            + " && "
            + excludedCustomerIdCriteria
            + " && "
            + localeCriteria
            + ")";
         url = url + "&criteria=" + URLEncoder.encode(criteria, "UTF-8");
      } catch (Exception var20) {
         logger.log(Level.INFO, " ", (Throwable)var20);
         logger.log(Level.INFO, "Error in building creator URL ");
      }

      return url;
   }

   public static String getRoboUpdateCreatorURL() {
      JSONObject creatorDetails = CreatorV2API.getCreatorDetails("ROBO_UPDATE_MANAGER");
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink=" + creatorDetails.optString("REPORT_PRIVATE_LINK", null);
      return MessageFormat.format(creatorAPIURL, creatorDetails.optString("OWNER_NAME"), creatorDetails.optString("APP_LINK_NAME"), "Robo_Update_Manager_View1");
   }

   public static List<Properties> parseCreatorList(String creatorURL, String patchString) {
      List<Properties> creatorPropList = new ArrayList<>();

      try {
         Hashtable<String, Properties> hash = new Hashtable<>();
         ArrayList list = new ArrayList();
         patchString = StrUtil.decodeURIComponent(patchString);
         JSONObject ppmObject = new JSONObject(patchString);
         JSONArray ppmArray = ppmObject.optJSONArray("data");
         JSONObject valObj = null;
         String existingBuildNumber = CommonUtil.getBuildNumber();
         String productName = CommonUtil.getProductName();
         String productVersion = CommonUtil.getProductVerion();
         Long buildNo = Long.parseLong(existingBuildNumber);
         String features = parseFeaturesArray(ppmArray, buildNo);
         if (ppmArray != null && ppmArray.length() != 0) {
            for (int i = 0; i < ppmArray.length(); i++) {
               valObj = new JSONObject(ppmArray.optString(i, new JSONObject().toString()));
               String ppmURL = valObj.optString("PPM_URL", null);
               Long ppmBuildNumber = valObj.getLong("BUILD_NO");
               String baseBuild = valObj.optString("BASE_BUILD");
               String ppmProductName = valObj.optString("PRODUCT_NAME", null);
               if (ppmProductName.equals(productName) && ppmBuildNumber > buildNo) {
                  DataObject dob = CommonUtil.getPersistence()
                     .get(
                        Arrays.asList("ADSRUMServerDetails", "ADSProducts"),
                        new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), valObj.optString("PRODUCT_NAME", null), 0)
                     );
                  Row r = dob.getFirstRow("ADSProducts");
                  Properties creatorProp = new Properties();
                  creatorProp.put("CREATOR_URL", creatorURL);
                  creatorProp.put("PPM_URL", ppmURL);
                  creatorProp.put("EXISTING_BUILD_NO", existingBuildNumber);
                  creatorProp.put("EXISTING_VERSION", productVersion);
                  creatorProp.put("BUILD_NO", ppmBuildNumber.toString());
                  creatorProp.put("BASE_BUILD", baseBuild);
                  creatorProp.put("PRODUCT_VERSION", valObj.optString("VERSION", null));
                  creatorProp.put("PRODUCT_ID", r.get("PRODUCT_ID"));
                  creatorProp.put("PRODUCT_NAME", valObj.optString("PRODUCT_NAME", null));
                  creatorProp.put("DOWNLOAD_LIMIT", valObj.optString("DOWNLOAD_LIMIT", null));
                  creatorProp.put("DOWNLOADED_COUNT", valObj.optString("DOWNLOADED_COUNT", null));
                  creatorProp.put("FEATURES", features);
                  creatorProp.put("CX_DOWNLOAD_LIMIT", valObj.optString("CX_DOWNLOAD_LIMIT", null));
                  creatorProp.put("CX_DOWNLOADED_COUNT", valObj.optString("CX_DOWNLOADED_COUNT", null));
                  hash.put(ppmBuildNumber.toString(), creatorProp);
                  list.add(ppmBuildNumber);
               }
            }

            Collections.sort(list);

            for (int ix = 0; ix < list.size(); ix++) {
               String ppmBuildNumber = list.get(ix).toString();
               creatorPropList.add(hash.get(ppmBuildNumber));
            }
         }
      } catch (Exception var21) {
         logger.log(Level.INFO, " ", (Throwable)var21);
         logger.log(Level.INFO, "Error in parsing creator URL ");
      }

      return creatorPropList;
   }

   public static void deleteDB() {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSRUMPatchDetails", "PRODUCT_ID"), null, 1));
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }
   }

   public static void addToDB(Properties patchDetails) {
      try {
         Persistence per = CommonUtil.getPersistence();
         Criteria criteria = new Criteria(new Column("ADSRUMPatchDetails", "PRODUCT_ID"), patchDetails.get("PRODUCT_ID"), 0);
         criteria = criteria.and(new Column("ADSRUMPatchDetails", "BASE_BUILD"), patchDetails.getProperty("BASE_BUILD"), 0);
         criteria = criteria.and(new Column("ADSRUMPatchDetails", "BUILD_NO"), patchDetails.getProperty("BUILD_NO"), 6);
         DataObject obj = per.get("ADSRUMPatchDetails", criteria);
         Row r = obj.isEmpty() ? new Row("ADSRUMPatchDetails") : obj.getRow("ADSRUMPatchDetails");
         r.set("PRODUCT_ID", MetaDataUtil.convert(String.valueOf(patchDetails.get("PRODUCT_ID")), r.getColumnType("PRODUCT_ID")));
         r.set("VERSION", MetaDataUtil.convert(String.valueOf(patchDetails.get("PRODUCT_VERSION")), r.getColumnType("VERSION")));
         r.set("BUILD_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("BUILD_NO")), r.getColumnType("BUILD_NO")));
         r.set("PATCH_FILE", MetaDataUtil.convert(String.valueOf(patchDetails.get("PPM_URL")), r.getColumnType("PATCH_FILE")));
         r.set("BASE_BUILD", MetaDataUtil.convert(String.valueOf(patchDetails.get("BASE_BUILD")), r.getColumnType("BASE_BUILD")));
         if (obj.isEmpty()) {
            obj.addRow(r);
         } else {
            obj.updateRow(r);
         }

         RoboUpdateFileUtil.addPatchDetailsToFile(patchDetails);
         per.update(obj);
         updateDownloadedPPMCount(patchDetails);
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static void clearFolder(String folderName) {
      String homeDir = System.getProperty("server.home");
      String folder = homeDir + folderName;
      File file = new File(folder);
      if (file.exists()) {
         String[] children = file.list();

         for (String x : children) {
            new File(folder, x).delete();
         }

         file.delete();
      }
   }

   public static List<JSONObject> getUpdateHistory(String productName) {
      List<JSONObject> updateHistory = null;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject obj = per.get(Arrays.asList("ADSRUMAudit", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0));
         if (obj.containsTable("ADSRUMAudit")) {
            updateHistory = new ArrayList<>();
            Iterator it = obj.getRows("ADSRUMAudit");

            while (it.hasNext()) {
               JSONObject history = new JSONObject();
               Row row = (Row)it.next();
               String productFullName = CommonUtil.getProductName() + " " + (String)row.get("VERSION") + " Build " + row.get("BUILD_NO");
               SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMMM yyyy aaa HH:mm:ss");
               Date installedOn = new Date((Long)row.get("UPDATED_TIME"));
               String statusMessage = (String)row.get("STATUS_MESSAGE");
               history.put("PRODUCT_NAME", productFullName);
               history.put("DISPLAY_NAME", CommonUtil.getProductName());
               history.put("BUILD_NO", row.get("BUILD_NO"));
               history.put("INSTALLED_ON", dateFormat.format(installedOn));
               history.put("STATUS_MESSAGE", statusMessage);
               updateHistory.add(history);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
         logger.log(Level.INFO, "Error in reading update history");
      }

      return updateHistory;
   }

   public static JSONObject getPatchForUpdate() {
      JSONObject patchDetails = null;

      try {
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         DataObject dataObject = per.get(tableList, criteria);
         Iterator iterator = dataObject.getRows("ADSRUMPatchDetails");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long buildNo = Long.parseLong(row.get("BUILD_NO").toString());
            Long status = (Long)row.get("STATUS_FLAG");
            if (status.equals(512L)) {
               try {
                  row.set("STATUS_FLAG", 1024L);
                  dataObject.updateRow(row);
                  CommonUtil.getPersistence().update(dataObject);
               } catch (Exception var10) {
                  logger.log(Level.INFO, "Exception in RoboUpdateUtil:getPatchForUpdate()", var10.getMessage());
               }

               return null;
            }

            if (patchDetails == null || buildNo < patchDetails.getLong("buildNo")) {
               if (patchDetails == null) {
                  patchDetails = new JSONObject();
               }

               patchDetails.put("buildNo", buildNo);
               patchDetails.put("productId", row.get("PRODUCT_ID"));
               patchDetails.put("patchFile", row.get("PATCH_FILE"));
               patchDetails.put("version", row.get("VERSION"));
               patchDetails.put("status", row.get("STATUS_FLAG"));
               patchDetails.put("baseBuild", row.get("BASE_BUILD"));
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return patchDetails;
   }

   public static void removePreviousPatches(Long productBuildNo) {
      try {
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         Criteria cri = new Criteria(Column.getColumn("ADSRUMPatchDetails", "BUILD_NO"), productBuildNo, 6);
         DataObject dataObject = per.get(tableList, criteria);
         dataObject.deleteRows("ADSRUMPatchDetails", cri);
         per.update(dataObject);
         RoboUpdateFileUtil.removePreviousPatchFromFile(productBuildNo);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public static boolean updatePatchStatus(Long productId, Long buildNo, Long status) {
      return updatePatchStatus(productId, buildNo, status, null);
   }

   public static boolean updatePatchStatus(Long productId, Long buildNo, Long status, Long triedCount) {
      boolean updated = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         Criteria criteria = new Criteria(Column.getColumn("ADSRUMPatchDetails", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSRUMPatchDetails", "BUILD_NO"), buildNo, 0);
         DataObject dataObject = per.get("ADSRUMPatchDetails", criteria);
         if (dataObject.containsTable("ADSRUMPatchDetails")) {
            Row row = dataObject.getFirstRow("ADSRUMPatchDetails");
            row.set("STATUS_FLAG", MetaDataUtil.convert(String.valueOf(status), row.getColumnType("STATUS_FLAG")));
            if (triedCount != null) {
               row.set("TRIED_COUNT", MetaDataUtil.convert(String.valueOf(triedCount), row.getColumnType("TRIED_COUNT")));
            }

            dataObject.updateRow(row);
            per.update(dataObject);
            updated = true;
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return updated;
   }

   public static void startDB() {
      try {
         System.setProperty("concurrent.tablecreation", "false");
         Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("startServer");
         method.invoke(sap);
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }
   }

   public static void stopDB() {
      try {
         Method method = Class.forName("com.adventnet.persistence.StandAlonePersistence").getDeclaredMethod("stopDB");
         method.invoke(sap);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Error occurred in RoboUpdateUtil.stopDB()");
      }
   }

   public static boolean updateRUMProcessAudit(JSONObject patchDetails) {
      boolean updated = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         DataObject dataObject = per.constructDataObject();
         Row row = new Row("ADSRUMProcessAudit");
         String time = patchDetails.optString("updatedTime", null) != null ? patchDetails.optString("updatedTime", null) : String.valueOf(new Date().getTime());
         row.set("PRODUCT_ID", MetaDataUtil.convert(String.valueOf(patchDetails.optString("productId", null)), row.getColumnType("PRODUCT_ID")));
         row.set("BUILD_NO", MetaDataUtil.convert(String.valueOf(patchDetails.optString("buildNo", null)), row.getColumnType("BUILD_NO")));
         row.set("VERSION", MetaDataUtil.convert(String.valueOf(patchDetails.optString("version", null)), row.getColumnType("VERSION")));
         row.set("STATUS", MetaDataUtil.convert(String.valueOf(patchDetails.optString("updateStatus", null)), row.getColumnType("STATUS")));
         row.set("STATUS_MESSAGE", MetaDataUtil.convert(String.valueOf(patchDetails.optString("statusMessage", null)), row.getColumnType("STATUS_MESSAGE")));
         row.set("PROCESS_NAME", MetaDataUtil.convert(String.valueOf(patchDetails.optString("processName", null)), row.getColumnType("PROCESS_NAME")));
         row.set("UPDATED_TIME", MetaDataUtil.convert(time, row.getColumnType("UPDATED_TIME")));
         dataObject.addRow(row);
         per.add(dataObject);
         updated = true;
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return updated;
   }

   public static boolean updateAudit(JSONObject patchDetails) {
      boolean updated = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         Criteria criteria = new Criteria(Column.getColumn("ADSRUMAudit", "PRODUCT_ID"), patchDetails.optString("productId", null), 0);
         criteria = criteria.and(Column.getColumn("ADSRUMAudit", "BUILD_NO"), patchDetails.optString("buildNo", null), 0);
         DataObject dataObject = per.get("ADSRUMAudit", criteria);
         Row row = null;
         if (dataObject.isEmpty()) {
            dataObject = per.constructDataObject();
            row = new Row("ADSRUMAudit");
            row.set("PRODUCT_ID", MetaDataUtil.convert(String.valueOf(patchDetails.optString("productId", null)), row.getColumnType("PRODUCT_ID")));
            row.set("BUILD_NO", MetaDataUtil.convert(String.valueOf(patchDetails.optString("buildNo", null)), row.getColumnType("BUILD_NO")));
            row.set("VERSION", MetaDataUtil.convert(String.valueOf(patchDetails.optString("version", null)), row.getColumnType("VERSION")));
            row.set("STATUS", MetaDataUtil.convert(String.valueOf(patchDetails.optString("updateStatus", null)), row.getColumnType("STATUS")));
            row.set("STATUS_MESSAGE", MetaDataUtil.convert(String.valueOf(patchDetails.optString("statusMessage", null)), row.getColumnType("STATUS_MESSAGE")));
            row.set(
               "UPDATED_TIME",
               MetaDataUtil.convert(patchDetails.optString("updateTime", String.valueOf(new Date().getTime())), row.getColumnType("UPDATED_TIME"))
            );
            row.set("START_TIME", patchDetails.optLongObject("startTime", null));
            dataObject.addRow(row);
            per.add(dataObject);
         } else {
            row = dataObject.getFirstRow("ADSRUMAudit");
            row.set("VERSION", MetaDataUtil.convert(String.valueOf(patchDetails.optString("version", null)), row.getColumnType("VERSION")));
            row.set("STATUS", MetaDataUtil.convert(String.valueOf(patchDetails.optString("updateStatus", null)), row.getColumnType("STATUS")));
            row.set("STATUS_MESSAGE", MetaDataUtil.convert(String.valueOf(patchDetails.optString("statusMessage", null)), row.getColumnType("STATUS_MESSAGE")));
            row.set("UPDATED_TIME", MetaDataUtil.convert(String.valueOf(new Date().getTime()), row.getColumnType("UPDATED_TIME")));
            row.set("START_TIME", patchDetails.optLongObject("startTime", null));
            dataObject.updateRow(row);
            per.update(dataObject);
         }

         updated = true;
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return updated;
   }

   public static boolean removePatchDetails(Long productId, Long buildNo) {
      boolean removed = false;

      try {
         Persistence per = CommonUtil.getPersistence();
         Criteria criteria = new Criteria(Column.getColumn("ADSRUMPatchDetails", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSRUMPatchDetails", "BUILD_NO"), buildNo, 0);
         per.delete(criteria);
         removed = true;
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return removed;
   }

   public static List<String> getExistingPatchBuild(String productName) {
      List<String> existingPatchBuildNo = new ArrayList<>();

      try {
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         DataObject dataObject = per.get(tableList, criteria);
         Iterator rows = dataObject.getRows("ADSRUMPatchDetails");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            if (isPatchExists(row.get("PATCH_FILE").toString())) {
               existingPatchBuildNo.add(row.get("BUILD_NO").toString());
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return existingPatchBuildNo;
   }

   public static Hashtable getExistingBaseVsPatchBuild(String productName) {
      Hashtable<String, Long> hash = new Hashtable<>();

      try {
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         DataObject dataObject = per.get(tableList, criteria);
         Iterator rows = dataObject.getRows("ADSRUMPatchDetails");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            if (isPatchExists(row.get("PATCH_FILE").toString())) {
               String baseBuild = row.get("BASE_BUILD") != null && !"".equals(row.get("BASE_BUILD"))
                  ? row.get("BASE_BUILD").toString()
                  : row.get("BUILD_NO").toString();
               hash.put(baseBuild, (Long)row.get("BUILD_NO"));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return hash;
   }

   public static long getLatestPatchBuild(String productName) {
      long buildNo = 0L;

      try {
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
         Iterator rows = dataObject.getRows("ADSRUMPatchDetails");
         if (rows.hasNext()) {
            Row row = (Row)rows.next();
            buildNo = (Long)row.get("BUILD_NO");
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }

      return buildNo;
   }

   public static boolean isPreviousUpgradeFailed(String productName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSRUMPatchDetails", "BUILD_NO"), CommonUtil.getBuildNumber(), 6);
         CommonUtil.getPersistence().delete(crit);
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         Criteria statusCrit = new Criteria(Column.getColumn("ADSRUMPatchDetails", "STATUS_FLAG"), 8L, 0);
         statusCrit = statusCrit.or(Column.getColumn("ADSRUMPatchDetails", "STATUS_FLAG"), 8192L, 0);
         statusCrit = statusCrit.or(Column.getColumn("ADSRUMPatchDetails", "STATUS_FLAG"), 16384L, 0);
         statusCrit = statusCrit.or(Column.getColumn("ADSRUMPatchDetails", "STATUS_FLAG"), 131056L, 0);
         criteria = criteria.and(statusCrit);
         DataObject dataObject = per.get(tableList, criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSRUMPatchDetails");
            JSONObject updateDetails = new JSONObject();

            for (String column : row.getColumns()) {
               updateDetails.put(column, row.get(column).toString());
            }

            failedUpdateDetails = failedUpdateDetails == null ? new JSONObject() : failedUpdateDetails;
            failedUpdateDetails.put(productName, updateDetails);
            logger.log(Level.INFO, "isPreviousUpgradeFailed : true");
            return true;
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }

      return false;
   }

   public static JSONObject getFailedUpdateDetails(String productName) {
      try {
         return failedUpdateDetails.getJSONObject(productName);
      } catch (JSONException var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static Properties getLatestPatchDetails(String productName, Boolean skipReadyForUpdate) {
      Properties patchDetails = null;

      try {
         String existingBuildNumber = CommonUtil.getBuildNumber();
         Persistence per = CommonUtil.getPersistence();
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSRUMPatchDetails");
         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         DataObject dataObject = per.get(tableList, criteria);
         Iterator iterator = dataObject.getRows("ADSRUMPatchDetails");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long buildNo = (Long)row.get("BUILD_NO");
            Long status = (Long)row.get("STATUS_FLAG");
            if (!skipReadyForUpdate && status.equals(1024L)) {
               return null;
            }

            if (patchDetails == null || buildNo > (Long)patchDetails.get("BUILD_NO")) {
               patchDetails = patchDetails == null ? new Properties() : patchDetails;
               patchDetails.put("PRODUCT_ID", row.get("PRODUCT_ID"));
               patchDetails.put("PRODUCT_VERSION", row.get("VERSION"));
               patchDetails.put("STATUS", row.get("STATUS_FLAG"));
               patchDetails.put("PPM_URL", row.get("PATCH_FILE"));
               patchDetails.put("EXISTING_BUILD_NO", existingBuildNumber);
               patchDetails.put("BUILD_NO", buildNo);
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }

      return patchDetails;
   }

   private static boolean isPatchExists(String patchFile) {
      try {
         patchFile = patchFile.substring(patchFile.lastIndexOf("/") + 1);
         File file = new File(System.getProperty("server.home") + File.separator + "/Patch/Roboupdate", patchFile);
         return file.exists();
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
         return false;
      }
   }

   public static String getDBName() {
      return getPersistenceConfig("DBName");
   }

   public static String getPersistenceConfig(String configName) {
      String value = null;

      try {
         String fileName = System.getProperty("server.home") + "/conf/Persistence/persistence-configurations.xml";
         ConfigurationParser parser = new ConfigurationParser(fileName);
         value = parser.getConfigurationValue(configName);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return value;
   }

   public static void updateDownloadedPPMCount(Properties patchDetails) throws Exception {
      try {
         String productName = CommonUtil.getProductName();
         String buildNumber = (String)patchDetails.get("BUILD_NO");
         String criteria = "BUILD_NO == " + buildNumber + " && PRODUCT_NAME==\"" + productName + "\"";
         boolean isLicensedUser = Boolean.parseBoolean((String)patchDetails.get("IS_LICENSED_USER"));
         JSONObject parameters = new JSONObject();
         if (isLicensedUser) {
            parameters.put("CX_DOWNLOADED_COUNT", "-1");
         } else {
            parameters.put("DOWNLOADED_COUNT", "-1");
         }

         CreatorAPIHandler.updateData("ROBO_UPDATE_MANAGER", "Robo_Update_Manager_View1", parameters, criteria);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
         logger.log(Level.INFO, "Error in updateDownloadedPPMCount");
      }
   }

   public static boolean isDiskSpaceAvailable(String patchFilePath) throws Exception {
      boolean result = false;

      try {
         String partition = System.getProperty("server.home");
         result = UpdateManagerUtil.isDiskSpaceAvailable(patchFilePath, "logs", partition);
         if (result) {
            try {
               long freeDiskSpace = FileSystemUtils.freeSpaceKb() * 1024L;
               long compareSize = 0L;
               long unCompressedSize = 0L;
               ZipFile zf = new ZipFile(patchFilePath);
               Enumeration e = zf.entries();

               while (e.hasMoreElements()) {
                  ZipEntry ze = (ZipEntry)e.nextElement();
                  unCompressedSize += ze.getSize();
               }

               compareSize = unCompressedSize * 3L;
               long patchSize = new File(patchFilePath).length();
               compareSize += patchSize * 2L;
               compareSize += unCompressedSize;
               logger.log(Level.INFO, "Free Space Available :" + freeDiskSpace);
               logger.log(Level.INFO, "PPM Extract size :" + unCompressedSize);
               logger.log(Level.INFO, "Compare value :" + compareSize);
               result = freeDiskSpace > compareSize;
            } catch (Exception var14) {
               logger.log(Level.INFO, " ", (Throwable)var14);
            }
         }
      } catch (NoSuchMethodError var15) {
         try {
            long freeDiskSpace = FileSystemUtils.freeSpaceKb() * 1024L;
            long ppmSize = 0L;
            ZipFile zf = new ZipFile(patchFilePath);
            Enumeration e = zf.entries();

            while (e.hasMoreElements()) {
               ZipEntry ze = (ZipEntry)e.nextElement();
               ppmSize += ze.getSize();
            }

            logger.log(Level.INFO, "Free Space Available :" + freeDiskSpace);
            logger.log(Level.INFO, "PPM Size :" + ppmSize);
            result = freeDiskSpace > ppmSize * 2L;
         } catch (Exception var13) {
            logger.log(Level.INFO, " ", (Throwable)var13);
         }
      } catch (Exception var16) {
         throw var16;
      }

      return result;
   }

   private static String parseFeaturesArray(JSONArray ppmArray, Long buildNo) {
      String parsedList = "";

      try {
         JSONArray featureList = new JSONArray();

         for (int i = 0; i < ppmArray.length(); i++) {
            if (buildNo < ppmArray.getJSONObject(i).getLong("BUILD_NO") && ppmArray.getJSONObject(i).has("Features")) {
               try {
                  String features = ppmArray.getJSONObject(i).optString("Features", null);
                  if (features != null && !features.isEmpty()) {
                     JSONArray featureArray = new JSONArray(features);

                     for (int j = 0; j < featureArray.length(); j++) {
                        featureList.put(featureArray.get(j));
                     }
                  }
               } catch (Exception var8) {
                  logger.log(Level.INFO, "Exception parsing features array exception is " + var8);
               }
            }
         }

         parsedList = parseFeatureList(featureList);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception parsing features array " + var9.getMessage());
      }

      return parsedList;
   }

   private static String parseFeatureList(JSONArray featureList) {
      StringBuilder featureStr = new StringBuilder();

      try {
         JSONArray parsedFeatures = new JSONArray();
         int size = featureList.length();
         parseCategory(featureList, parsedFeatures, "Features");
         parseCategory(featureList, parsedFeatures, "New Feature");
         if (size < 10) {
            parseCategory(featureList, parsedFeatures, "Enhancements");
         }

         if (size < 5) {
            parseCategory(featureList, parsedFeatures, "Fixes");
         }

         featureStr.append(parseFeatureMap(parsedFeatures));
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception parsing features array ", (Throwable)var4);
      }

      return featureStr.toString();
   }

   private static void parseCategory(JSONArray featureList, JSONArray parsedFeatures, String category) {
      try {
         int startSize = parsedFeatures.length();
         int i = startSize;

         for (int j = 0; j < featureList.length(); j++) {
            JSONObject featureObj = featureList.getJSONObject(j);
            if (featureObj.optString("TYPE", null).equalsIgnoreCase(category)) {
               parsedFeatures.put(featureObj);
               i++;
            }
         }

         sortByImportance(parsedFeatures, startSize);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception parsing list ", (Throwable)var7);
      }
   }

   private static void sortByImportance(JSONArray parsedFeatures, int startSize) {
      try {
         int trueSize = parsedFeatures.length();

         for (int i = startSize; i < trueSize; i++) {
            for (int j = startSize; j < trueSize; j++) {
               if (parsedFeatures.getJSONObject(i).getInt("FEATURE_IMPORTANCE") > parsedFeatures.getJSONObject(j).getInt("FEATURE_IMPORTANCE")) {
                  JSONObject temp = parsedFeatures.getJSONObject(i);
                  parsedFeatures.put(i, parsedFeatures.getJSONObject(j));
                  parsedFeatures.put(j, temp);
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while sorting the features map ", (Throwable)var6);
      }
   }

   private static String parseFeatureMap(JSONArray parsedFeatures) {
      StringBuilder featureHtml = new StringBuilder();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(Locale.getDefault());

         for (int i = 0; i < parsedFeatures.length() && i <= 4; i++) {
            JSONObject featureObj = parsedFeatures.getJSONObject(i);
            String feature = featureObj.optString("FEATURE_NAME", null);
            String featureDesc = featureObj.optString("FEATURE_DESC", null);
            featureHtml.append(MessageFormat.format(rb.getString("ads.support.roboupdate.features_list"), feature, featureDesc));
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception forming the features html ", (Throwable)var7);
      }

      return featureHtml.toString();
   }

   public static String getNotifyAdminMessage(Properties patchDetails, ADSResourceBundle rb) {
      Object[] params = new Object[]{
         CommonUtil.getBuildNumber(),
         patchDetails.get("BUILD_NO"),
         patchDetails.get("PRODUCT_NAME"),
         rb.getString("ads.support.roboupdate.service_pack_link"),
         patchDetails.get("FEATURES"),
         rb.getString("ads.support.roboupdate.release_notes_link"),
         rb.getString("ads.support.roboupdate.support_mail"),
         rb.getString("ads.support.roboupdate.phone_number"),
         rb.getString("ads.support.roboupdate.24_5_chat_link")
      };
      String mailContent = MessageFormat.format(rb.getString("ads.support.roboupdate.mail.latest_version_available"), params);
      return mailContent.toString();
   }

   public static String getHomeDir() {
      return System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
   }

   public static String getProcessCommand(JSONObject patchDetails, RoboUpdateInfoParser parser, String processName, String actionName) {
      String command = "";

      try {
         String roboupdate = System.getProperty("roboupdate");
         String ppmLib = System.getProperty("ppmLib");
         String homeDir = getHomeDir();
         String patchLocation = homeDir + "/Patch/Roboupdate";
         String tempPPMDir = patchLocation + File.separator + "temp";
         String jreFolder = System.getProperty("jreFolder") != null ? System.getProperty("jreFolder") : "jre";
         String ppmPatch = patchDetails.optString("patchFile", null);
         String ppmFileName = ppmPatch.substring(ppmPatch.lastIndexOf("/") + 1);
         String processorClassName = parser.getProcessInfo(processName, "className");
         ArrayList<String> dependentClassList = parser.getDependentJarForProcess(processName);
         List<String> dependentClassPathList = parser.getDependentClassPathForProcess(processName);
         String classpath = "";
         String nativePath = "";
         if (roboupdate != null && roboupdate.equalsIgnoreCase("true")) {
            classpath = constructClassPath(parser.getClasspathForProcess(processName), dependentClassPathList, homeDir, ppmLib, tempPPMDir);
            nativePath = constructNativePath(homeDir, ppmLib, tempPPMDir);
         } else {
            classpath = constructClassPath(parser.getClasspathForProcess(processName), dependentClassPathList, homeDir, null, tempPPMDir);
            nativePath = constructNativePath(homeDir, "lib", tempPPMDir);
         }

         File file = new File(patchLocation + File.separator + ppmFileName);
         if (!file.exists()) {
            return command;
         }

         JarFileUtil.extractJarFile(patchLocation + File.separator + ppmFileName, dependentClassList, new File(tempPPMDir));
         command = "\"" + homeDir + "\\" + jreFolder + "\\bin\\java.exe\" ";
         String maxMemory = parser.getProperty("Xmx");
         if (maxMemory != null) {
            command = command + "-Xmx" + maxMemory;
         }

         if ("BackUpRestore".equalsIgnoreCase(processName)) {
            String backUpDir = parser.getProperty("backUpLocation") == null ? "/patch/roboupdate/Backup" : parser.getProperty("backUpLocation");
            command = command + " -DbackUpDir=\"" + backUpDir + "\"";
         }

         if ("InstallPatch".equalsIgnoreCase(processName) && "INSTALL".equalsIgnoreCase(actionName)) {
            String existingJarFilePath = homeDir + File.separator + "lib" + File.separator + "AdventNetUpdateManagerInstaller.jar";
            String newJarFilePath = tempPPMDir + File.separator + "lib" + File.separator + "AdventNetUpdateManagerInstaller.jar_new";
            File newJarFile = new File(newJarFilePath);
            File existingNewJar = new File(existingJarFilePath + "_new");
            File existingJarFile = new File(existingJarFilePath);
            if (existingNewJar.exists()) {
               logger.log(Level.INFO, "Found new AdventNetUpdateManagerInstaller.jar,Renaming it");
               FileUtils.copyFile(existingNewJar, existingJarFile);
               existingNewJar.delete();
            }

            if (newJarFile.exists() && existingJarFile.exists()) {
               boolean diff = FileUtil.checkFilesDiffer(newJarFile, existingJarFile);
               if (diff) {
                  command = command + " -DUM_NEWSOURCE_INVOKED=yes ";
               }
            }

            command = command + " -Droboupdate=true";
         }

         command = command
            + " -Djava.library.path=\""
            + nativePath
            + "\" -Dserver.home=\""
            + homeDir
            + "\" -Ddb.home=\""
            + System.getProperty("db.home")
            + "\" -DppmLib="
            + ppmLib
            + " -DjreFolder="
            + jreFolder
            + " -cp \""
            + classpath
            + "\" com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcess "
            + actionName
            + " "
            + processorClassName;
      } catch (Exception var26) {
         var26.printStackTrace();
      }

      return command;
   }

   private static String constructNativePath(String homeDir, String lib, String tempPPMDir) {
      return homeDir + File.separator + lib + File.separator + "native;" + tempPPMDir + File.separator + "lib" + File.separator + "native";
   }

   public static String constructClassPath(List<String> referencedFiles, List<String> dependentClassFiles, String homeDir, String ppmLib, String tempPPMDir) {
      StringBuilder result = new StringBuilder();
      String[] wildCardPaths = new String[]{"\\*", "\\*.jar"};

      for (int i = 0; dependentClassFiles != null && i < dependentClassFiles.size(); i++) {
         String file = dependentClassFiles.get(i);
         String tempFile = tempPPMDir != null ? tempPPMDir : homeDir;
         result.append(tempFile + file + ";");
      }

      for (int i = 0; referencedFiles != null && i < referencedFiles.size(); i++) {
         String file = referencedFiles.get(i);
         String dirName = "";
         boolean isDir = false;

         try {
            File dir = new File(homeDir, file);
            isDir = dir.isDirectory();
         } catch (Exception var18) {
            logger.log(Level.FINE, "Exception while checking for directory");
         }

         if (!dependentClassFiles.contains(file) || isDir) {
            result.append(homeDir);
            if (ppmLib == null) {
               result.append(file);
            } else {
               String tempFileName = file;
               String currentWildCard = "\\";

               for (String wildCardPath : wildCardPaths) {
                  if (tempFileName.endsWith(wildCardPath)) {
                     tempFileName = tempFileName.substring(0, tempFileName.lastIndexOf(wildCardPath));
                     currentWildCard = wildCardPath;
                  }
               }

               try {
                  File tempFile = new File(homeDir, tempFileName);
                  if (tempFile.isDirectory()) {
                     dirName = !"lib".equals(tempFile.getName()) ? tempFile.getName() : "";
                     result.append(File.separator + ppmLib + File.separator + dirName + currentWildCard);
                  } else {
                     String[] fileName = file.split("\\\\");
                     result.append(File.separator + ppmLib + File.separator + fileName[fileName.length - 1]);
                  }
               } catch (Exception var17) {
                  var17.printStackTrace();
               }
            }

            result.append(";");
         }
      }

      return result.toString();
   }

   public static String getParserFilePath(JSONObject patchDetails, String tempPPMDir) throws Exception {
      return RoboUpdateProcessUtil.getParserFilePath(patchDetails, tempPPMDir);
   }

   public static void restartServer() {
      logger.log(Level.INFO, "Restarting Server...");
      System.setProperty("isRoboUpdateRunning", "true");
      WrapperManager.restartAndReturn();
   }

   public static JSONObject fetchPatchDetails(HttpServletRequest request) throws Exception {
      JSONObject patchStatus = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Properties patchDetails = null;
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
         checkPatchVersion.setProxy(proxySettings);
         boolean patchAvailable = checkPatchVersion.isPatchAvailableForDownload(CommonUtil.getProductName());
         if (patchAvailable) {
            patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
            List<Properties> patchList = checkPatchVersion.getPatchList();
            session.setAttribute("IS_PATCH_AVAILABLE", true);
            session.setAttribute("PATCH_DETAILS", patchDetails);
            session.setAttribute("PATCH_LIST", patchList);
            patchStatus.put("IS_PATCH_AVAILABLE", true);
            String statusMessage = MessageFormat.format(rb.getString("ads.support.roboupdate.latest_version_available"), (String)patchDetails.get("BUILD_NO"));
            patchStatus.put("PATCH_STATUS", statusMessage);
            patchStatus.put("BUILD_NO", patchDetails.get("BUILD_NO"));
            patchStatus.put("BASE_BUILD", patchDetails.get("BASE_BUILD"));
            patchStatus.put("CURRENT_BUILD_NO", patchDetails.get("EXISTING_BUILD_NO"));
         } else if ((patchDetails = checkPatchVersion.getLatestPatchDetails(true)) != null) {
            if (checkPatchVersion.isUpdatePending(Long.valueOf(CommonUtil.getBuildNumber()))) {
               patchStatus.put("IS_RU_TRIED", true);
               session.setAttribute("IS_RU_TRIED", true);
            }

            patchStatus.put("IS_DOWNLOAD_DONE", true);
            patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            patchStatus.put("BUILD_NO", patchDetails.get("BUILD_NO"));
            session.setAttribute("IS_DOWNLOAD_DONE", true);
         } else {
            session.setAttribute("IS_PATCH_AVAILABLE", false);
            patchStatus.put("IS_PATCH_AVAILABLE", false);
            if (checkPatchVersion.isDownloadCountExceeded()) {
               session.setAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO", checkPatchVersion.downloadCountExceededBuildNo);
               patchStatus.put("IS_DOWNLOAD_COUNT_EXCEEDED", true);
               patchStatus.put(
                  "PATCH_STATUS",
                  MessageFormat.format(
                     rb.getString("ads.support.roboupdate.update_manually"),
                     checkPatchVersion.downloadCountExceededBuildNo,
                     rb.getString("ads.common.link.service_pack_link")
                  )
               );
               patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            } else {
               patchStatus.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
            }

            patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
         }

         return patchStatus;
      } catch (Exception var10) {
         throw new Exception(var10);
      }
   }

   public static JSONObject getPatchStatus(HttpServletRequest request) throws Exception {
      String productName = CommonUtil.getProductName();
      JSONObject patchStatus;
      if (!isPreviousUpgradeFailed(productName)) {
         patchStatus = fetchPatchDetails(request);
      } else {
         patchStatus = new JSONObject();
         patchStatus.put("IS_PREVIOUS_UPGRADE_FAILED", true);
         patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
         JSONObject failedUpdateDetail = getFailedUpdateDetails(productName);
         patchStatus.put("buildNo", failedUpdateDetail.optString("BUILD_NO", null));
      }

      return patchStatus;
   }

   public static JSONObject downloadPPM(List<Properties> patchList) throws Exception {
      JSONObject downloadStatus = new JSONObject();
      List<DownloadPatch> downloadPatchList = new ArrayList<>();
      JSONObject proxySettings = ProxyHandler.getProxySettings();

      for (Properties patch : patchList) {
         DownloadPatch downloadPatch = new DownloadPatch(patch);
         downloadPatch.setProxy(proxySettings);
         downloadPatch.start();
         downloadPatchList.add(downloadPatch);
      }

      boolean allPatchesDownloaded = true;

      for (DownloadPatch downloadPatch : downloadPatchList) {
         downloadPatch.join();
         if (!downloadPatch.getDownloadStatus()) {
            allPatchesDownloaded = false;
         }
      }

      if (allPatchesDownloaded) {
         for (Properties patch : patchList) {
            addToDB(patch);
         }

         downloadStatus.put("IS_DOWNLOAD_DONE", true);
         System.setProperty("isRUPatchDownloaded", "true");
      } else {
         downloadStatus.put("IS_DOWNLOAD_DONE", false);
      }

      return downloadStatus;
   }

   public static void removePreLaunchEntriesInWrapper(boolean skipNewFilesExistCheck) {
      try {
         String homeDir = getHomeDir();
         String wrapperLocation = homeDir + "/conf/wrapper.conf";
         if (!skipNewFilesExistCheck) {
            File jreNew = new File(homeDir + File.separator + "jre_new");
            if (jreNew.exists() || new File(homeDir + File.separator + "lib" + File.separator + "AdventnetUpdateManagerInstaller.jar_new").exists()) {
               logger.log(Level.INFO, "Skipped removePreLaunchEntriesInWrapper because jre_new/AdventnetUpdateManagerInstaller.jar_new is exist");
               return;
            }
         }

         List<String> wrapperData = FileUtils.readLines(new File(wrapperLocation), (String)null);
         List<String> jreCorrectorData = new ArrayList<>();
         boolean writeToFile = false;
         jreCorrectorData.add(
            "wrapper.event.jvm_prelaunch.command.argv.1=\".." + File.separator + "bin" + File.separator + "adsf" + File.separator + "ADSChangeJRE.bat\""
         );
         jreCorrectorData.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
         jreCorrectorData.add("wrapper.event.jvm_prelaunch.command.block.timeout=20");
         jreCorrectorData.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
         jreCorrectorData.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
         jreCorrectorData.add(
            "wrapper.event.jvm_prelaunch.command.argv.1=.." + File.separator + "bin" + File.separator + "adsf" + File.separator + "ADSChangeJRE.bat"
         );
         List<String> wrapperContent = new ArrayList<>(wrapperData);

         for (int i = 0; i < wrapperData.size(); i++) {
            String line = wrapperData.get(i).trim();
            if (jreCorrectorData.contains(line)) {
               wrapperContent.remove(line);
               writeToFile = true;
            }
         }

         if (writeToFile) {
            FileUtils.writeLines(new File(wrapperLocation), null, wrapperContent);
            logger.log(Level.INFO, "Sucessfully removed PreLaunchEntries from wrapper file");
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception while trying to remove PreLaunchEntries from wrapper file : ", (Throwable)var9);
      }
   }
}
