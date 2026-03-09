package com.manageengine.ads.fw.onpremise.roboupdate.patchupdater;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.onpremise.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.URLEncoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PatchUpdateUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String APPLY_PATCH_ON_NEXT_STARTUP = "APPLY_PATCH_ON_NEXT_STARTUP";

   public static String getPUMParam() {
      String url = null;

      try {
         url = getPatchUpdateCreatorURL();
         Properties productDetails = CommonUtil.getProductDetails();
         String existingProductName = (String)productDetails.get("product.name");
         String existingBuildNumber = (String)productDetails.get("product.build_number");
         String[] emailId = CreatorCriteriaUtil.getEmail(false);
         JSONObject locationDetails = CountryUtil.getLocationDetails();
         String country = locationDetails.has("countryName") ? locationDetails.optString("countryName").toUpperCase() : null;
         String productLocale = I18NUtil.getProductLocale().toString().toUpperCase();
         String customerId = "unknown";
         Long patchNo = getPatchNumber();

         try {
            customerId = CommonUtil.getCustomerId();
         } catch (Exception var22) {
            logger.log(Level.INFO, "PatchUpdateUtil.parseCreatorList:Exception in getting CustomerId ", var22.getMessage());
         }

         if (customerId == null) {
            customerId = "unknown";
         }

         JSONObject criteriaObject = RoboUpdateUtil.constructCriteria(
            existingProductName, existingBuildNumber, patchNo, emailId, customerId, country, productLocale
         );
         String productCriteria = criteriaObject.optString("productCriteria", null);
         String buildNumberCriteria = criteriaObject.optString("sameBuildNumberCriteria", null);
         String higherPatchNumberCriteria = criteriaObject.optString("higherPatchNumberCriteria", null);
         String subscriberCriteria = criteriaObject.optString("subscriberCriteria", null);
         String excludedEmailCriteria = criteriaObject.optString("excludedEmailCriteria", null);
         String excludedCustomerIdCriteria = criteriaObject.optString("excludedCustomerIdCriteria", null);
         String downloadCountCriteria = criteriaObject.optString("downloadCountCriteria", null);
         String localeIncludedCriteria = criteriaObject.optString("localeIncludedCriteria", null);
         String localeExcludedCriteria = criteriaObject.optString("localeExcludedCriteria", null);
         String localeCriteria = localeIncludedCriteria + " && " + localeExcludedCriteria;
         String criteria = "("
            + productCriteria
            + " && "
            + higherPatchNumberCriteria
            + " && "
            + buildNumberCriteria
            + " && "
            + subscriberCriteria
            + " && "
            + excludedEmailCriteria
            + " && "
            + excludedCustomerIdCriteria
            + " && "
            + downloadCountCriteria
            + " && "
            + localeCriteria
            + ")";
         url = url + "&criteria=" + URLEncoder.encode(criteria, "UTF-8");
      } catch (Exception var23) {
         logger.log(Level.INFO, " ", (Throwable)var23);
         logger.log(Level.INFO, "Error in building creator URL ");
      }

      return url;
   }

   public static String getPatchUpdateCreatorURL() {
      JSONObject creatorDetails = CreatorV2API.getCreatorDetails("PATCH_UPDATE_MANAGER");
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink=" + creatorDetails.optString("REPORT_PRIVATE_LINK", null);
      return MessageFormat.format(
         creatorAPIURL, creatorDetails.optString("OWNER_NAME"), creatorDetails.optString("APP_LINK_NAME"), "Patch_Update_Manager_Report"
      );
   }

   public static Long getPatchNumber() {
      Long patchNo = 0L;

      try {
         Long existingBuildNumber = Long.parseLong(CommonUtil.getBuildNumber());
         Persistence per = DBHandler.getPersistenceObject();
         Criteria criteria = new Criteria(Column.getColumn("ADSPUMPatchDetails", "BUILD_NO"), existingBuildNumber, 0);
         DataObject dataObject = per.get("ADSPUMPatchDetails", criteria);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getRow("ADSPUMPatchDetails");
            patchNo = (Long)r.get("PATCH_NO");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return patchNo;
   }

   public static List<Properties> parsePUMCreatorList(String creatorURL, String patchString) {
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
         if (ppmArray != null && ppmArray.length() != 0) {
            for (int i = 0; i < ppmArray.length(); i++) {
               valObj = new JSONObject(ppmArray.optString(i, new JSONObject().toString()));
               String patchURL = valObj.optString("PATCH_URL", null);
               Long patchBuildNumber = valObj.getLong("BUILD_NO");
               Long patchNo = valObj.getLong("PATCH_NO");
               String patchProductName = valObj.optString("PRODUCT_NAME", null);
               if (patchProductName.equals(productName) && patchBuildNumber.equals(buildNo)) {
                  DataObject dob = DBHandler.getPersistenceObject()
                     .get(
                        Arrays.asList("ADSPUMServerDetails", "ADSProducts"),
                        new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), valObj.optString("PRODUCT_NAME", null), 0)
                     );
                  Row r = dob.getFirstRow("ADSProducts");
                  Properties creatorProp = new Properties();
                  creatorProp.put("CREATOR_URL", creatorURL);
                  creatorProp.put("PATCH_URL", patchURL);
                  creatorProp.put("EXISTING_BUILD_NO", existingBuildNumber);
                  creatorProp.put("EXISTING_VERSION", productVersion);
                  creatorProp.put("BUILD_NO", patchBuildNumber.toString());
                  creatorProp.put("PATCH_NO", patchNo.toString());
                  creatorProp.put("PRODUCT_ID", r.get("PRODUCT_ID"));
                  creatorProp.put("PRODUCT_NAME", valObj.optString("PRODUCT_NAME", null));
                  creatorProp.put("DOWNLOAD_LIMIT", valObj.optString("DOWNLOAD_LIMIT", null));
                  creatorProp.put("DOWNLOADED_COUNT", valObj.optString("DOWNLOADED_COUNT", null));
                  creatorProp.put("FIXES", valObj.optString("FIXES", null));
                  creatorProp.put("CX_DOWNLOAD_LIMIT", valObj.optString("CX_DOWNLOAD_LIMIT", null));
                  creatorProp.put("CX_DOWNLOADED_COUNT", valObj.optString("CX_DOWNLOADED_COUNT", null));
                  hash.put(patchNo.toString(), creatorProp);
                  list.add(patchNo);
               }
            }

            Collections.sort(list);
            if (list.size() > 0) {
               String patchNo = list.get(list.size() - 1).toString();
               creatorPropList.add(hash.get(patchNo));
            }
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, " ", (Throwable)var20);
         logger.log(Level.INFO, "Error in parsing creator URL ");
      }

      return creatorPropList;
   }

   public static boolean addPatchDetailsToDB(Properties patchDetails) {
      boolean isAdded = false;

      try {
         long maxCount = Long.parseLong(patchDetails.getProperty("DOWNLOAD_LIMIT"));
         long downloadedCount = Long.parseLong(patchDetails.getProperty("DOWNLOADED_COUNT"));
         if (CreatorCriteriaUtil.isLicensedUser()) {
            maxCount = Long.parseLong(patchDetails.getProperty("CX_DOWNLOAD_LIMIT"));
            downloadedCount = Long.parseLong(patchDetails.getProperty("CX_DOWNLOADED_COUNT"));
            patchDetails.setProperty("IS_LICENSED_USER", "true");
         }

         if (maxCount == 0L || downloadedCount < maxCount) {
            Persistence per = DBHandler.getPersistenceObject();
            Criteria criteria = new Criteria(new Column("ADSPUMPatchDetails", "PRODUCT_ID"), patchDetails.get("PRODUCT_ID"), 0);
            criteria = criteria.and(new Column("ADSPUMPatchDetails", "BUILD_NO"), patchDetails.getProperty("BUILD_NO"), 0);
            DataObject obj = per.get("ADSPUMPatchDetails", criteria);
            Row r = obj.isEmpty() ? new Row("ADSPUMPatchDetails") : obj.getRow("ADSPUMPatchDetails");
            Long patchNo = Long.parseLong((String)patchDetails.get("PATCH_NO"));
            if (obj.isEmpty()) {
               r.set("PRODUCT_ID", MetaDataUtil.convert(String.valueOf(patchDetails.get("PRODUCT_ID")), r.getColumnType("PRODUCT_ID")));
               r.set("BUILD_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("BUILD_NO")), r.getColumnType("BUILD_NO")));
               r.set("PATCH_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("PATCH_NO")), r.getColumnType("PATCH_NO")));
               r.set("FIXES", MetaDataUtil.convert(String.valueOf(patchDetails.get("FIXES")), r.getColumnType("FIXES")));
               r.set("PATCH_FILE", MetaDataUtil.convert(String.valueOf(patchDetails.get("PATCH_URL")), r.getColumnType("PATCH_FILE")));
               r.set("STATUS_FLAG", MetaDataUtil.convert(String.valueOf("0"), r.getColumnType("STATUS_FLAG")));
               obj.addRow(r);
               isAdded = true;
            } else {
               Long buildPatchNo = (Long)r.get("PATCH_NO");
               if (patchNo > buildPatchNo) {
                  r.set("PATCH_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("PATCH_NO")), r.getColumnType("PATCH_NO")));
                  r.set("FIXES", MetaDataUtil.convert(String.valueOf(patchDetails.get("FIXES")), r.getColumnType("FIXES")));
                  r.set("PATCH_FILE", MetaDataUtil.convert(String.valueOf(patchDetails.get("PATCH_URL")), r.getColumnType("PATCH_FILE")));
                  r.set("STATUS_FLAG", MetaDataUtil.convert(String.valueOf("0"), r.getColumnType("STATUS_FLAG")));
               }

               obj.updateRow(r);
               isAdded = true;
            }

            if (isAdded) {
               per.update(obj);
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }

      return isAdded;
   }

   public static boolean updatePatchAudit(Properties patchDetails) {
      boolean updated = false;

      try {
         Persistence per = DBHandler.getPersistenceObject();
         DataObject dataObject = per.get("ADSPUMAudit", (Criteria)null);
         Row row = null;
         dataObject = per.constructDataObject();
         row = new Row("ADSPUMAudit");
         row.set("PRODUCT_ID", MetaDataUtil.convert(String.valueOf(patchDetails.get("PRODUCT_ID")), row.getColumnType("PRODUCT_ID")));
         row.set("BUILD_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("BUILD_NO")), row.getColumnType("BUILD_NO")));
         row.set("PATCH_NO", MetaDataUtil.convert(String.valueOf(patchDetails.get("PATCH_NO")), row.getColumnType("PATCH_NO")));
         row.set("FIXES", MetaDataUtil.convert(String.valueOf(patchDetails.get("FIXES")), row.getColumnType("FIXES")));
         row.set("STATUS", MetaDataUtil.convert(String.valueOf(patchDetails.get("IS_APPLIED")), row.getColumnType("STATUS")));
         row.set("UPDATED_TIME", MetaDataUtil.convert(String.valueOf(new Date().getTime()), row.getColumnType("UPDATED_TIME")));
         dataObject.addRow(row);
         per.add(dataObject);
         updated = true;
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return updated;
   }

   public static void updateDownloadedPatchCount(Properties patchDetails) throws Exception {
      try {
         logger.log(Level.INFO, "Updating downloadcount");
         String productName = CommonUtil.getProductName();
         String buildNumber = (String)patchDetails.get("BUILD_NO");
         String patchNo = (String)patchDetails.get("PATCH_NO");
         String criteria = "BUILD_NO == " + buildNumber + " && PRODUCT_NAME==\"" + productName + "\" && PATCH_NO==" + patchNo;
         boolean isLicensedUser = Boolean.parseBoolean((String)patchDetails.get("IS_LICENSED_USER"));
         JSONObject parameters = new JSONObject();
         if (isLicensedUser) {
            parameters.put("CX_DOWNLOADED_COUNT", "-1");
         } else {
            parameters.put("DOWNLOADED_COUNT", "-1");
         }

         CreatorAPIHandler.updateData("PATCH_UPDATE_MANAGER", "Patch_Update_Manager_Report", parameters, criteria);
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
         logger.log(Level.INFO, "Error in updateDownloadedPatchCount");
      }
   }

   public static Boolean isInstantPatchingDisabled() {
      try {
         String autoRestartValue = CommonUtil.getProductParamValue("APPLY_PATCH_ON_NEXT_STARTUP");
         if (autoRestartValue != null) {
            return Boolean.valueOf(autoRestartValue);
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }

      return Boolean.FALSE;
   }
}
