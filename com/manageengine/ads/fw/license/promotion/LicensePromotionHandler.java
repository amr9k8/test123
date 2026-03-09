package com.manageengine.ads.fw.license.promotion;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.license.LicenseXMLParser;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.HtmlUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.File;
import java.text.DateFormat;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicensePromotionHandler {
   static Logger out = Logger.getLogger("ADSLogger");

   public static void updatePromotionComponents(Boolean isAppliedLocally, JSONObject existingLicenseDetails) {
      try {
         String parentLicenseName = LicenseManager.getParentAppLicenseFile();
         File parentLicense = new File(parentLicenseName);
         if (parentLicense.exists()) {
            LicenseXMLParser xmlParser = new LicenseXMLParser(parentLicenseName);
            String licenseProducts = xmlParser.getAllProductNames().toString();
            String tableName = "ADSLicPromotionSettings";
            DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
            Iterator<Row> dObjIterator = dObj.getRows(tableName);

            while (dObjIterator.hasNext()) {
               Row promotionRow = dObjIterator.next();
               String productName = CommonUtil.getProductName(promotionRow.get("PRODUCT_ID").toString());
               String displayName = CommonUtil.getProductDisplayName((Long)promotionRow.get("PRODUCT_ID"));
               String componentName = LicenseManager.getProductComponentName(productName);
               String expiryDate = null;
               String componentLicense = null;

               try {
                  componentLicense = xmlParser.getComponentLicense(productName);
               } catch (Exception var17) {
                  out.log(Level.INFO, "Going to check with componentName");
               }

               try {
                  componentLicense = xmlParser.getComponentLicense(componentName);
               } catch (Exception var16) {
                  out.log(Level.INFO, "License not available");
               }

               if (componentLicense != null) {
                  JSONObject licenseDetails = new JSONObject();
                  if (xmlParser.isComponentPresent(productName)) {
                     licenseDetails = xmlParser.getLicenseDetails(productName);
                     expiryDate = xmlParser.getLicenseExpiryDate(productName);
                  } else if (xmlParser.isComponentPresent(componentName)) {
                     licenseDetails = xmlParser.getLicenseDetails(componentName);
                     expiryDate = xmlParser.getLicenseExpiryDate(componentName);
                  }

                  if (licenseDetails.has("licenseusertype") && licenseDetails.optString("licenseusertype").equalsIgnoreCase("complement")) {
                     promotionRow.set("IS_PROMOTION_ENABLED", true);
                     promotionRow.set("EXPIRY_DATE", expiryDate);
                  } else {
                     promotionRow.set("IS_PROMOTION_ENABLED", false);
                     promotionRow.set("EXPIRY_DATE", null);
                     promotionRow.set("IS_LICENSE_APPLIED", false);
                  }
               } else {
                  promotionRow.set("IS_PROMOTION_ENABLED", false);
                  promotionRow.set("EXPIRY_DATE", null);
                  promotionRow.set("IS_LICENSE_APPLIED", false);
               }

               dObj.updateRow(promotionRow);
            }

            CommonUtil.getPersistence().update(dObj);
            tableName = "ADSLicPromotionParams";
            JSONObject promotionProduct = getPromotionProduct();
            if (promotionProduct.has("PRODUCT_NAME")) {
               String license = LicenseManager.getComponentLicense(xmlParser, promotionProduct.optString("PRODUCT_NAME", null));
               String expiryDate = xmlParser.getLicenseExpiryDate();
               DataObject dO = CommonUtil.getPersistence().get(tableName, (Criteria)null);
               Row r = dO.getRow(tableName);
               r.set("EXPIRY_DATE", expiryDate);
               r.set("IS_ENABLED", true);
               r.set("REMINDER_STATUS", true);
               dO.updateRow(r);
               CommonUtil.getPersistence().update(dO);
               if (isAppliedLocally) {
                  sendPromotionMail(licenseProducts, existingLicenseDetails);
               }
            }
         } else {
            DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionParams", (Criteria)null);
            Row r = dO.getRow("ADSLicPromotionParams");
            r.set("IS_ENABLED", false);
            r.set("REMINDER_STATUS", false);
            dO.updateRow(r);
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var18) {
         out.log(Level.INFO, "Error occured in updatePromotionComponents", (Throwable)var18);
      }
   }

   public static void updatePromotionComponents(Boolean isAppliedLocally) {
      try {
         updatePromotionComponents(isAppliedLocally, null);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception while calling updatePromotionCoponents", (Throwable)var2);
      }
   }

   public static JSONObject getPromotionProduct() {
      JSONObject promotionDetails = new JSONObject();

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSLicPromotionSettings"));
         Column promotionCols = Column.getColumn("ADSLicPromotionSettings", "*");
         Column productCols = Column.getColumn("ADSProducts", "*");
         ArrayList colList = new ArrayList();
         colList.add(promotionCols);
         colList.add(productCols);
         sq.addSelectColumns(colList);
         sq.addJoin(new Join("ADSLicPromotionSettings", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0);
         sq.setCriteria(cri);
         SortColumn sortCol = new SortColumn(Column.getColumn("ADSLicPromotionSettings", "PRIORITY"), true);
         sq.addSortColumn(sortCol);
         DataObject dO = CommonUtil.getPersistence().get(sq);
         Iterator iterator = dO.getRows("ADSProducts");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            if (!CommonUtil.isProductIntegrated((String)row.get("PRODUCT_NAME"))) {
               promotionDetails.put("PRODUCT_NAME", (String)row.get("PRODUCT_NAME"));
               promotionDetails.put("COMPONENT_NAME", (String)row.get("COMPONENT_NAME"));
               break;
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Error while getting promotion product", (Throwable)var10);
      }

      return promotionDetails;
   }

   public static void sendPromotionMail(String licensedProducts, JSONObject oldLicenseDetails) {
      try {
         JSONObject params = new JSONObject();
         String templateName = "Promotion_Mailer";
         if (oldLicenseDetails != null && oldLicenseDetails.optString("LICENSE_TYPE_CODE").equals("R")) {
            templateName = "Promotion_Mailer_Renewal";
         }

         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         String adminName = licenseDetails.optString("LICENSE_MAIL_ID", null);
         adminName = adminName.substring(0, adminName.indexOf(64));
         String productName = CommonUtil.getProductName();
         JSONObject promotionProducts = formatPromotionProducts(licensedProducts);
         Long templateId = HtmlUtil.getTemplateId(templateName);
         if (!promotionProducts.has("PROMOTION_LIST") || !promotionProducts.has("PRODUCTS")) {
            return;
         }

         String promotionList = promotionProducts.optString("PROMOTION_LIST", null);
         String products = promotionProducts.optString("PRODUCTS", null);
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         params.put("PRODUCT", productName);
         params.put("PRODUCT_LIST", promotionList);
         params.put("LICENSE_TO", adminName);
         if (!CommonUtil.isProductIntegrated(1L) && CommonUtil.getProductId() != 1L) {
            params.put("PARENT_DETAIL", rb.getString("ads.mail.license_promotion.ad360_not_integrated_detail"));
         } else {
            params.put("PARENT_DETAIL", rb.getString("ads.mail.license_promotion.ad360_integrated_detail"));
         }

         String template = HtmlUtil.constructTemplate(params, templateId);
         String toAddress = null;
         JSONObject settings = new JSONObject();
         JSONObject mailSettings = MailHandler.getMailSettings();
         String licenseAdmin = CommonUtil.getProductParamValue("LICENSE_ADMIN_MAIL");
         if (licenseAdmin != null) {
            toAddress = licenseAdmin;
         } else {
            toAddress = LicenseManager.getLicenseDetails().optString("LICENSE_MAIL_ID", null);
            if (mailSettings.has("ADMIN_MAIL_ID") && !mailSettings.optString("ADMIN_MAIL_ID").equals(toAddress)) {
               toAddress = toAddress == null ? mailSettings.optString("ADMIN_MAIL_ID", null) : toAddress + "," + mailSettings.optString("ADMIN_MAIL_ID", null);
            }
         }

         String subject = MessageFormat.format(rb.getString("ads.mail.license_promotion.subject"), products);
         settings.put("MESSAGE", template);
         settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
         settings.put("TO_ADDRESSES", toAddress);
         settings.put("SUBJECT", subject);
         settings.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(settings);
      } catch (Exception var18) {
         out.log(Level.INFO, "Error Occurred while triggering Promotion mail", (Throwable)var18);
      }
   }

   public static JSONObject formatPromotionProducts(String licensedProducts) {
      JSONObject promotionProducts = new JSONObject();

      try {
         String modTemplate = "{0}";
         Table baseTable = new Table("ADSProducts");
         Table srcTable = new Table("ADSLicPromotionSettings");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Column promotionCols = Column.getColumn("ADSLicPromotionSettings", "*");
         Column productCols = Column.getColumn("ADSProducts", "*");
         ArrayList colList = new ArrayList();
         colList.add(promotionCols);
         colList.add(productCols);
         query.addSelectColumns(colList);
         query.setCriteria(new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0));
         query.addJoin(new Join(baseTable, srcTable, new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSLicPromotionSettings", "PRIORITY"), true));
         DataObject dO = CommonUtil.getPersistence().get(query);
         JSONObject paramJSON = new JSONObject();
         JSONObject templateJson = new JSONObject();
         JSONArray templateArray = new JSONArray();
         JSONObject promotionSettings = JSONUtil.getTableDataAsJSON(dO, "ADSLicPromotionSettings", "PRODUCT_ID");
         String products = null;
         int index = 0;

         for (Iterator<Row> dOIterator = dO.getRows("ADSProducts"); dOIterator.hasNext(); paramJSON = new JSONObject()) {
            Row r = dOIterator.next();
            if (promotionSettings.getJSONObject(String.valueOf(r.get("PRODUCT_ID"))).get("MAILER_CONTENT") != null
               && (
                  licensedProducts.contains((String)r.get("COMPONENT_NAME"))
                     || licensedProducts.contains((String)r.get("PRODUCT_NAME"))
                     || licensedProducts.contains((String)r.get("DISPLAY_NAME"))
               )
               && !CommonUtil.isProductIntegrated((String)r.get("PRODUCT_NAME"))) {
               paramJSON.put("{0}", promotionSettings.getJSONObject(String.valueOf((Long)r.get("PRODUCT_ID"))).optString("MAILER_CONTENT", null));
               templateArray.put(paramJSON);
               new JSONObject();
               products = products != null ? products + ", " + (String)r.get("DISPLAY_NAME") : (String)r.get("DISPLAY_NAME");
               templateJson.put(Integer.toString(index), templateArray);
               index++;
            }

            templateArray = new JSONArray();
         }

         paramJSON.put("0", templateJson);
         if (products == null) {
            return null;
         }

         String promotionList = HtmlUtil.constructDynamicTemplate(paramJSON, null, null, modTemplate);
         promotionProducts.put("PROMOTION_LIST", promotionList);
         promotionProducts.put("PRODUCTS", products);
      } catch (Exception var18) {
         out.log(Level.INFO, "Error while constructing promotion products ", (Throwable)var18);
      }

      return promotionProducts;
   }

   public static JSONArray getLoginPromotionProducts() {
      JSONArray promotionArray = new JSONArray();

      try {
         String promotionTableName = "ADSLicPromotionSettings";
         Criteria cri = new Criteria(Column.getColumn(promotionTableName, "IS_PROMOTION_ENABLED"), true, 0);
         DataObject promotionObj = CommonUtil.getPersistence().get(promotionTableName, cri);
         if (!promotionObj.isEmpty()) {
            JSONObject promotionJSON = JSONUtil.getTableDataAsJSON(promotionObj, "ADSLicPromotionSettings", "PRIORITY");
            promotionArray = JSONUtil.sortJSONArray(promotionJSON);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Error occured in getPromotionalProducts", (Throwable)var5);
      }

      return promotionArray;
   }

   public static boolean isPromotionEnabled() {
      boolean status = false;

      try {
         String tableName = "ADSLicPromotionParams";
         DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         if (dObj.isEmpty()) {
            return false;
         }

         JSONObject paramJSON = JSONUtil.getTableFirstRowAsJSON(dObj, tableName);
         Row r = dObj.getRow("ADSLicPromotionParams");
         boolean promotionStatus = isPromotionAvailable();
         if (paramJSON != null && paramJSON.getBoolean("IS_ENABLED") && promotionStatus) {
            if (!paramJSON.getBoolean("REMINDER_STATUS")
               && compareDate(null, paramJSON.optString("EXPIRY_DATE", null)) > 0L
               && compareDate(null, paramJSON.optString("REMINDER_DATE", null)) <= 0L) {
               r.set("REMINDER_STATUS", true);
               dObj.updateRow(r);
               status = true;
            } else if (paramJSON.getBoolean("REMINDER_STATUS") && compareDate(null, paramJSON.optString("EXPIRY_DATE", null)) <= 0L) {
               r.set("IS_ENABLED", false);
               r.set("REMINDER_STATUS", false);
               dObj.updateRow(r);
            } else if (paramJSON.getBoolean("IS_ENABLED") && paramJSON.getBoolean("REMINDER_STATUS")) {
               status = true;
            }

            CommonUtil.getPersistence().update(dObj);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Error in getting Promotion Status", (Throwable)var6);
      }

      return status;
   }

   public static Long compareDate(String firstDate, String secondDate) {
      Long difference = 0L;

      try {
         if ((firstDate == null || !firstDate.equals("never")) && (secondDate == null || !secondDate.equals("never"))) {
            DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
            Date currentDate = firstDate != null ? dateFormat.parse(firstDate) : new Date();
            Date scheduleDate = secondDate != null ? dateFormat.parse(secondDate) : new Date();
            difference = scheduleDate.getTime() - currentDate.getTime();
            return TimeUnit.DAYS.convert(difference, TimeUnit.MILLISECONDS);
         } else {
            return 1L;
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         return difference;
      }
   }

   public static JSONObject getRhsPromotionDetails(Long contId) {
      JSONObject promotionDetails = new JSONObject();

      try {
         if (isPromotionEnabled()) {
            Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0);
            SelectQuery productQuery = new SelectQueryImpl(Table.getTable("ADSProducts"));
            productQuery.addSelectColumn(Column.getColumn(null, "*"));
            if (contId != null) {
               cri = cri.and(new Criteria(Column.getColumn("ADSLayoutRHSPromotion", "CONTAINER_ID"), contId, 0));
               productQuery.addJoin(
                  new Join(Table.getTable("ADSProducts"), Table.getTable("ADSLayoutRHSPromotion"), new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2)
               );
            }

            productQuery.addJoin(
               new Join(Table.getTable("ADSProducts"), Table.getTable("ADSLicPromotionSettings"), new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2)
            );
            productQuery.addSortColumn(new SortColumn(Column.getColumn("ADSLicPromotionSettings", "PRIORITY"), true));
            productQuery.setCriteria(cri);
            DataObject dO = CommonUtil.getPersistence().get(productQuery);
            JSONObject promotionData = JSONUtil.getTableDataAsJSON(dO, "ADSLicPromotionSettings", "PRODUCT_ID");
            if (!dO.isEmpty()) {
               Iterator iterator = dO.getRows("ADSLicPromotionSettings");

               while (iterator.hasNext()) {
                  Row r = (Row)iterator.next();
                  JSONObject productDetails = CommonUtil.getADSProductDetails("PRODUCT_ID", String.valueOf((Long)r.get("PRODUCT_ID")));
                  Criteria cr = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), (Long)r.get("PRODUCT_ID"), 0);
                  DataObject dObj = CommonUtil.getPersistence().get("ADSProductDetails", cr);
                  Boolean isIntegrated = !dObj.isEmpty();
                  if ((
                        (String)r.get("RHS_DISPLAY_DATE") == null
                           || (String)r.get("RHS_DISPLAY_DATE") == ""
                           || (String)r.get("RHS_DISPLAY_DATE") != null && compareDate(null, (String)r.get("RHS_DISPLAY_DATE")) == 0L
                     )
                     && !isIntegrated) {
                     Long productId = (Long)r.get("PRODUCT_ID");
                     promotionDetails.put("PRODUCT_ID", productId);
                     promotionDetails.put("DASHBOARD_CONTENT", (String)r.get("DASHBOARD_CONTENT"));
                     promotionDetails.put("PROMOTION", true);
                     promotionDetails.put("TAG_NAME", productDetails.optString("TAG_NAME").toLowerCase());
                     DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
                     r.set("RHS_DISPLAY_DATE", dateFormat.format(new Date()));
                     dO.updateRow(r);
                     CommonUtil.getPersistence().update(dO);
                     return promotionDetails;
                  }
               }

               return resetDate(contId);
            }
         }
      } catch (Exception var14) {
         out.log(Level.INFO, "Exception in getPromotionDetails", (Throwable)var14);
      }

      return promotionDetails;
   }

   private static JSONObject resetDate(Long contId) {
      try {
         UpdateQuery s = new UpdateQueryImpl("ADSLicPromotionSettings");
         Criteria cri = new Criteria(new Column("ADSLicPromotionSettings", "RHS_DISPLAY_DATE"), null, 1);
         s.setCriteria(cri);
         s.setUpdateColumn("RHS_DISPLAY_DATE", null);
         CommonUtil.getPersistence().update(s);
      } catch (Exception var3) {
         out.log(Level.INFO, "Error during date reset ", (Throwable)var3);
      }

      return getRhsPromotionDetails(contId);
   }

   private static boolean isPromotionAvailable() {
      boolean status = false;

      try {
         String tableName = "ADSLicPromotionSettings";
         Criteria cri = new Criteria(Column.getColumn(tableName, "IS_PROMOTION_ENABLED"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get(tableName, cri);
         if (!dO.isEmpty()) {
            Iterator<Row> dObjIterator = dO.getRows(tableName);

            while (dObjIterator.hasNext()) {
               Row r = dObjIterator.next();
               if (!CommonUtil.isProductIntegrated((Long)r.get("PRODUCT_ID"))) {
                  return true;
               }
            }

            tableName = "ADSLicPromotionParams";
            DataObject dObj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
            JSONObject paramJSON = JSONUtil.getTableFirstRowAsJSON(dObj, tableName);
            Row r = dObj.getRow(tableName);
            r.set("IS_ENABLED", false);
            r.set("REMINDER_STATUS", false);
            dObj.updateRow(r);
            CommonUtil.getPersistence().update(dObj);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return status;
   }

   public static void updatePromotionStatus(JSONObject promotionDetails) {
      try {
         Iterator<?> keys = promotionDetails.keys();

         while (keys.hasNext()) {
            String productName = (String)keys.next();
            Long productID = CommonUtil.getProductId(productName);
            Criteria cr = new Criteria(Column.getColumn("ADSLicPromotionSettings", "PRODUCT_ID"), productID, 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cr);
            if (!dO.isEmpty()) {
               Row r = dO.getRow("ADSLicPromotionSettings");
               r.set("IS_PROMOTION_ENABLED", promotionDetails.getBoolean(productName));
               if (!promotionDetails.getBoolean(productName)) {
                  r.set("EXPIRY_DATE", null);
                  r.set("IS_LICENSE_APPLIED", false);
               }

               dO.updateRow(r);
               CommonUtil.getPersistence().update(dO);
               out.log(Level.INFO, "Promotion status of " + productName + " changed to:" + promotionDetails.getBoolean(productName));
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception while updating promotion status", (Throwable)var7);
      }
   }

   private static boolean isComplementaryComponentAvailable() {
      boolean isComplementaryAvailable = false;

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cri);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSLicPromotionSettings");

            while (it.hasNext()) {
               Row promotionRow = (Row)it.next();
               String expiryDate = (String)promotionRow.get("EXPIRY_DATE");
               if (expiryDate == null || compareDate(null, expiryDate) <= 0L && !expiryDate.equalsIgnoreCase("never")) {
                  promotionRow.set("IS_PROMOTION_ENABLED", false);
                  promotionRow.set("EXPIRY_DATE", null);
                  promotionRow.set("IS_LICENSE_APPLIED", false);
                  dObj.updateRow(promotionRow);
                  CommonUtil.getPersistence().update(dObj);
                  out.log(
                     Level.INFO,
                     "Complementary promotion has been disabled (expired) for the component :"
                        + CommonUtil.getProductName((Long)promotionRow.get("PRODUCT_ID"))
                  );
               } else {
                  isComplementaryAvailable = true;
               }
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return isComplementaryAvailable;
   }

   public static JSONArray getComplementaryComponents(boolean isParentApp) {
      JSONArray promotionComponentsDetails = new JSONArray();

      try {
         if (isComplementaryComponentAvailable()) {
            JSONArray promotionSettings = getLoginPromotionProducts();

            for (int i = 0; i < promotionSettings.length(); i++) {
               JSONObject promotionSetting = promotionSettings.getJSONObject(i);
               promotionComponentsDetails.put(i, formatComplementaryComponents(promotionSetting, isParentApp));
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "", (Throwable)var5);
      }

      return promotionComponentsDetails;
   }

   public static JSONArray getComplementaryComponents(JSONArray licensedProducts, boolean isParentApp) {
      JSONArray promotionComponentsDetails = new JSONArray();

      try {
         if (isComplementaryComponentAvailable() && licensedProducts != null) {
            JSONArray promotionSettings = getLoginPromotionProducts();

            for (int i = 0; i < promotionSettings.length(); i++) {
               JSONObject promotionSetting = promotionSettings.getJSONObject(i);
               Long productID = promotionSetting.getLong("PRODUCT_ID");
               String productName = CommonUtil.getProductName(productID);
               String licensedProductNames = licensedProducts.toString().toLowerCase();
               if (productName != null && licensedProductNames.contains(productName.toLowerCase())) {
                  promotionComponentsDetails.put(i, formatComplementaryComponents(promotionSetting, isParentApp));
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "", (Throwable)var9);
      }

      return promotionComponentsDetails;
   }

   public static JSONArray getComplementaryComponents(JSONObject existingLicenseComponentDetails) {
      JSONArray promotionComponentsDetails = new JSONArray();

      try {
         if (isComplementaryComponentAvailable()) {
            JSONArray promotionSettings = getLoginPromotionProducts();

            for (int i = 0; i < promotionSettings.length(); i++) {
               JSONObject promotionSetting = promotionSettings.getJSONObject(i);
               Long productID = promotionSetting.getLong("PRODUCT_ID");
               String complementaryDate = promotionSetting.optString("EXPIRY_DATE", null);
               String componentName = CommonUtil.getADSProductDetails(CommonUtil.getProductName(productID)).optString("COMPONENT_NAME", null);
               JSONObject existingLicenseDetails = existingLicenseComponentDetails.has(componentName)
                  ? existingLicenseComponentDetails.getJSONObject(componentName)
                  : null;
               if (existingLicenseDetails != null) {
                  promotionSetting.put("RUNNING_STATUS", existingLicenseDetails.getBoolean("RUNNING_STATUS"));
                  JSONObject promotionDisplayData = validateExistingLicenseDetails(productID, complementaryDate, existingLicenseDetails);
                  if (promotionDisplayData.length() > 0) {
                     if (!promotionDisplayData.getBoolean("IS_PROMOTION_ENABLED")) {
                        continue;
                     }

                     promotionSetting.put("IS_PROMOTION_ENABLED", promotionDisplayData.getBoolean("IS_PROMOTION_ENABLED"));
                     promotionSetting.put("EXPIRY_DATE", promotionDisplayData.optString("EXPIRY_DATE", null));
                     promotionSetting.put("IS_LICENSE_APPLIED", promotionDisplayData.getBoolean("IS_LICENSE_APPLIED"));
                  }
               }

               promotionComponentsDetails.put(formatComplementaryComponents(promotionSetting, true));
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "", (Throwable)var10);
      }

      return promotionComponentsDetails;
   }

   private static JSONObject formatComplementaryComponents(JSONObject promotionSetting, boolean isParentApp) throws Exception {
      JSONObject productDetails = new JSONObject();
      Long productID = promotionSetting.getLong("PRODUCT_ID");
      productDetails.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(productID));
      productDetails.put("TAG_NAME", CommonUtil.getProductTagName(productID));
      productDetails.put("ICON_STYLE", CommonUtil.getProductIconStyle(productID));
      SimpleDateFormat sdf = new SimpleDateFormat("dd, MMM yyyy");
      Date expiryDate = promotionSetting.optString("EXPIRY_DATE", null) != null
         ? new SimpleDateFormat("yyyy-MM-dd").parse(promotionSetting.optString("EXPIRY_DATE", null))
         : new Date();
      productDetails.put("EXPIRY_DATE", sdf.format(expiryDate));
      productDetails.put("DOWNLOAD_LINK", promotionSetting.optString("DOWNLOAD_LINK", null));
      if (isParentApp) {
         if (CommonUtil.isProductIntegrated(productID)) {
            productDetails.put("IS_INTEGRATED", true);
            boolean isServerRunning = promotionSetting.has("RUNNING_STATUS")
               ? promotionSetting.getBoolean("RUNNING_STATUS")
               : JumpToHandler.testConnection(CommonUtil.getProductURL(promotionSetting.getLong("PRODUCT_ID")));
            productDetails.put("SERVER_STATUS", isServerRunning ? "up" : "down");
            productDetails.put("IS_LICENSE_APPLIED", promotionSetting.getBoolean("IS_LICENSE_APPLIED"));
         } else {
            productDetails.put("IS_INTEGRATED", false);
         }
      }

      return productDetails;
   }

   public static void updateLicenseAppliedStatus(JSONArray licensedProducts, boolean isLicenseApplied) {
      try {
         for (int i = 0; i < licensedProducts.length(); i++) {
            Criteria cr = new Criteria(Column.getColumn("ADSLicPromotionSettings", "PRODUCT_ID"), licensedProducts.getLong(i), 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cr);
            if (!dO.isEmpty()) {
               Row r = dO.getRow("ADSLicPromotionSettings");
               r.set("IS_LICENSE_APPLIED", isLicenseApplied);
               dO.updateRow(r);
               CommonUtil.getPersistence().update(dO);
               out.log(Level.INFO, "License Applied status of " + CommonUtil.getProductName(licensedProducts.getLong(i)) + " , to:" + isLicenseApplied);
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public static JSONObject formatComplementaryLicStatus(JSONObject responseText, ADSResourceBundle rb) {
      JSONObject licenseStatus = new JSONObject();

      try {
         JSONArray successComponents = new JSONArray();
         JSONArray failureComponents = new JSONArray();
         DataObject dObj = CommonUtil.getPersistence().get("ADSProducts", (Criteria)null);
         dObj.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         if (dObj.containsTable("ADSProducts")) {
            Iterator iter = dObj.getRows("ADSProducts");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String productName = (String)row.get("PRODUCT_NAME");
               if (responseText.has(productName)) {
                  String displayName = (String)row.get("DISPLAY_NAME");
                  if (responseText.optString(productName).equalsIgnoreCase("Success")) {
                     successComponents.put(displayName);
                  } else {
                     failureComponents.put(new JSONObject().put(displayName, rb.getString(responseText.optString(productName, null))));
                  }
               }
            }
         }

         if (successComponents.length() > 0) {
            licenseStatus.put("SUCCESS_COMPONENTS", successComponents);
         }

         if (failureComponents.length() > 0) {
            licenseStatus.put("FAILED_COMPONENTS", failureComponents);
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "", (Throwable)var10);
      }

      return licenseStatus;
   }

   public static JSONObject applyComplementaryLicForUnAppliedComponents() {
      JSONObject status = new JSONObject();

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_LICENSE_APPLIED"), false, 0);
         cr = cr.and(new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cr);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSLicPromotionSettings");
            JSONObject parentAppLicense = LicenseManager.getParentAppLicense();

            while (it.hasNext()) {
               Row promotionRow = (Row)it.next();
               Long productID = (Long)promotionRow.get("PRODUCT_ID");
               String productName = CommonUtil.getProductName(productID);
               if (productName != null && CommonUtil.isProductIntegrated(productName) && parentAppLicense.has(productName)) {
                  JSONObject existingLicenseDetails = LicenseHandler.getComponentDetails(null, productID);
                  JSONObject promotionDisplayData = validateExistingLicenseDetails(productID, (String)promotionRow.get("EXPIRY_DATE"), existingLicenseDetails);
                  if (promotionDisplayData.length() == 0 || promotionDisplayData.getBoolean("IS_PROMOTION_ENABLED")) {
                     status.put(productName, applyComplementaryLicense(productID, productName, parentAppLicense));
                  }
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "", (Throwable)var10);
      }

      return status;
   }

   public static void applyComplementaryLicense(Long productID) {
      try {
         if (isComplementaryComponentAvailable()) {
            Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "PRODUCT_ID"), productID, 0);
            cri = cri.and(new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0));
            DataObject dObj = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cri);
            if (!dObj.isEmpty()) {
               String productName = CommonUtil.getProductName(productID);
               JSONObject parentAppLicense = LicenseManager.getParentAppLicense();
               if (CommonUtil.isProductIntegrated(productName) && parentAppLicense.has(productName)) {
                  JSONObject existingLicenseDetails = LicenseHandler.getComponentDetails(null, productID);
                  if (existingLicenseDetails.has("LICENSE_TYPE_CODE") && existingLicenseDetails.optString("LICENSE_TYPE_CODE").equalsIgnoreCase("F")
                     || existingLicenseDetails.optString("LICENSE_TYPE_CODE").equalsIgnoreCase("T")) {
                     out.log(Level.INFO, "Complementary License Available, Applying to component : " + productName);
                     applyComplementaryLicense(productID, productName, parentAppLicense);
                  }
               }
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }
   }

   private static String applyComplementaryLicense(Long productID, String productName, JSONObject parentAppLicense) throws Exception {
      String responseResult;
      try {
         boolean isAPIPresent = RestAPIUtil.checkApiExists(CommonUtil.getProductId(productName), "UPGRADE_BUNDLED_LICENSE");
         if (isAPIPresent) {
            responseResult = LicenseManager.applyBundledParentLicense(productName, parentAppLicense.optString("PARENT_LICENSE", null));
         } else {
            responseResult = LicenseManager.applyProductLicense(productName, parentAppLicense.optString(productName, null));
         }

         if (responseResult.equalsIgnoreCase("Success")) {
            updateLicenseAppliedStatus(new JSONArray().put(productID), true);
            out.log(Level.INFO, "Complementary license applied successfully, for component :" + productName);
         } else {
            responseResult = "ads.header.tab_component.license.invalid_component_license";
            out.log(Level.INFO, "Invalid License! unable to apply complementary in component :" + productName);
         }
      } catch (Exception var5) {
         if (RestAPIUtil.isAuthorizationFailed(var5.getMessage())) {
            responseResult = "ads.restapi.error.user_not_authorized";
         } else {
            responseResult = "ads.header.tab_component.license.component_unable_to_upgrade";
         }

         out.log(Level.INFO, "Unable to apply complementary license in component :" + productName, (Throwable)var5);
      }

      return responseResult;
   }

   private static JSONObject validateExistingLicenseDetails(Long productID, String complementaryDate, JSONObject existingLicenseDetails) {
      JSONObject promotionDisplayData = new JSONObject();

      try {
         if (complementaryDate != null && existingLicenseDetails != null && existingLicenseDetails.has("PRODUCT_CID")) {
            boolean isPromotionEnabled = true;
            boolean isLicenseApplied = true;
            Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "PRODUCT_ID"), productID, 0);
            DataObject dObj = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cri);
            if (!dObj.isEmpty()) {
               Row promotionRow = dObj.getFirstRow("ADSLicPromotionSettings");
               Long existingExpiryDays = existingLicenseDetails.has("DAYS_TO_EXPIRE") ? existingLicenseDetails.getLong("DAYS_TO_EXPIRE") : 0L;
               Long complementaryExpiryDays = compareDate(null, complementaryDate);
               if (complementaryExpiryDays > 0L) {
                  String licenseTypeCode = existingLicenseDetails.optString("LICENSE_TYPE_CODE", null);
                  if (licenseTypeCode == null
                     || licenseTypeCode.equalsIgnoreCase("F") && licenseTypeCode.equalsIgnoreCase("T")
                     || existingExpiryDays < complementaryExpiryDays) {
                     isLicenseApplied = false;
                  } else if (existingExpiryDays > complementaryExpiryDays) {
                     isPromotionEnabled = false;
                  }

                  promotionRow.set("IS_LICENSE_APPLIED", isLicenseApplied);
                  dObj.updateRow(promotionRow);
                  CommonUtil.getPersistence().update(dObj);
               }

               promotionDisplayData.put("IS_PROMOTION_ENABLED", isPromotionEnabled);
               promotionDisplayData.put("EXPIRY_DATE", complementaryDate);
               promotionDisplayData.put("IS_LICENSE_APPLIED", isLicenseApplied);
            }
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "", (Throwable)var12);
      }

      return promotionDisplayData;
   }

   public static List getPurchasedProductIDs(List<Long> productIDs) {
      List<Long> registeredPIDs = new ArrayList<>();

      try {
         for (Long productID : productIDs) {
            Criteria cri = new Criteria(Column.getColumn("ADSLicPromotionSettings", "PRODUCT_ID"), productID, 0);
            cri = cri.and(new Criteria(Column.getColumn("ADSLicPromotionSettings", "IS_PROMOTION_ENABLED"), true, 0));
            DataObject dObj = CommonUtil.getPersistence().get("ADSLicPromotionSettings", cri);
            if (dObj.isEmpty()) {
               registeredPIDs.add(productID);
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return registeredPIDs;
   }
}
