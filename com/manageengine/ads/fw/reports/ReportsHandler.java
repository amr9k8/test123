package com.manageengine.ads.fw.reports;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductComponentUtil;
import com.manageengine.ads.fw.version.VersionManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static ArrayList<String> reportProducts = getReportProducts();

   public static ArrayList<String> getReportProducts() {
      ArrayList<String> products = new ArrayList<>();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSReportTabs"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addSortColumn(new SortColumn("ADSReportTabs", "PRIORITY_ID", true));
         selectQuery.setCriteria(new Criteria(new Column("ADSReportTabs", "LOGIN_ID"), null, 2));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator it = dataObject.getRows("ADSReportTabs");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String tabName = (String)r.get("TAB_NAME");
            if (tabName != null && !products.contains(tabName)) {
               products.add(tabName);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getReportProducts", (Throwable)var6);
      }

      return products;
   }

   public static boolean isReportsEnabled() {
      boolean isEnabled = false;

      try {
         for (String productName : reportProducts) {
            if (CommonUtil.isProductIntegrated("DISPLAY_NAME", productName)) {
               return true;
            }
         }

         SelectQuery select = new SelectQueryImpl(new Table("ADSProducts"));
         select.addSelectColumn(Column.getColumn(null, "*"));
         select.addJoin(new Join("ADSProducts", "ADSReportTabs", new String[]{"DISPLAY_NAME"}, new String[]{"TAB_NAME"}, 2));
         Criteria cri = new Criteria(Column.getColumn("ADSProducts", "IS_PRIMARY_PRODUCT"), true, 2);
         cri = cri.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), true, 2));
         cri = cri.and(new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), null, 2));
         select.setCriteria(cri);
         DataObject dataObject = CommonUtil.getPersistence().get(select);
         if (!dataObject.isEmpty()) {
            isEnabled = true;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ReportsHandler.isReportsEnabled:", (Throwable)var4);
      }

      return isEnabled;
   }

   public static JSONObject getProductsStatus(JSONArray products, Boolean isReload) {
      JSONObject status = new JSONObject();
      JSONArray reportsEnabledProducts = new JSONArray();
      JSONArray nonReportsEnabledProducts = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         Long userId = UserHandler.getUserId();

         for (int i = 0; i < products.length(); i++) {
            String productDisplayName = products.optString(i, null);
            JSONObject productDetails = CommonUtil.getADSProductDetails("DISPLAY_NAME", productDisplayName);
            String productName = productDetails.optString("PRODUCT_NAME", null);
            if ((!productDetails.has("IS_ENABLED") || productDetails.getBoolean("IS_ENABLED"))
               && (!productDetails.has("IS_PRIMARY_PRODUCT") || productDetails.getBoolean("IS_PRIMARY_PRODUCT") || CommonUtil.isProductIntegrated(productName))
               )
             {
               Long productId = productDetails.getLong("PRODUCT_ID");
               if (TechnicianUtil.isProductDelegated(userId, productId)) {
                  Long supportedVersion = CommonUtil.getSupportedVersion(productId, "REPORTS_CUSTOMIZATION");
                  productDetails.put("TAB_NAME", productDetails.optString("DISPLAY_NAME", null));
                  productDetails.put("PRIORITY_ID", i + 1);
                  productDetails.put("SUPPORTED_VERSION", supportedVersion);
                  productDetails.put("DOWNLOAD_URL", rb.getString(CommonUtil.getDownloadUrl(productDetails.optString("TAG_NAME", null))));
                  productDetails.put("SERVICEPACK_URL", CommonUtil.getServicePackUrl(productDetails.getLong("PRODUCT_ID")));
                  if (!CommonUtil.isProductActivated(productId)) {
                     productDetails.put("TAB_ID", i + 1);
                     productDetails.put("IS_ACTIVATED", false);
                     productDetails.put("TRY_NOW_URL", "/Promotion.do?pName=" + productDisplayName);
                     nonReportsEnabledProducts.put(productDetails);
                  } else if (CommonUtil.isProductIntegrated(productName)) {
                     productDetails.put("IS_INTEGRATED", true);
                     productDetails.put("IS_ACTIVATED", true);

                     try {
                        RestAPIUtil.getAPIId(productId, "GET_URI_RESPONSE");
                        reportsEnabledProducts.put(productDetails);
                     } catch (Exception var16) {
                        try {
                           JSONObject versionDetails = VersionManager.getProductVersion(productId);
                           if (versionDetails.has("BUILD_NUMBER") && versionDetails.getLong("BUILD_NUMBER") >= supportedVersion && !isReload) {
                              logger.log(Level.INFO, "Calling Synchronizer for " + productName);
                              new DBSynchronizer().synchronize(true);
                              return getProductsStatus(products, true);
                           }
                        } catch (Exception var15) {
                           logger.log(Level.INFO, "Exception in ReportsHandler finding version details:" + var15.getMessage());
                        }

                        productDetails.put("TAB_ID", i + 1);
                        nonReportsEnabledProducts.put(productDetails);
                        logger.log(Level.INFO, "Exception in ReportsHandler.getProductStatus():" + var16.getMessage());
                     }
                  } else {
                     productDetails.put("TAB_ID", i + 1);
                     productDetails.put("IS_INTEGRATED", false);
                     productDetails.put("IS_ACTIVATED", true);
                     nonReportsEnabledProducts.put(productDetails);
                  }
               }
            }
         }

         status.put("REPORTS_ENABLED_PRODUCTS", reportsEnabledProducts);
         status.put("NON_REPORTS_ENABLED_PRODUCTS", nonReportsEnabledProducts);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in getProductStatus", (Throwable)var17);
      }

      return status;
   }

   public static Long addProductTabEntry(Long loginId, String tabName, Long priorityId) {
      return addProductTabEntry(loginId, tabName, priorityId, true);
   }

   public static Long addProductTabEntry(Long loginId, String tabName, Long priorityId, boolean isEnabled) {
      Long tabId = 0L;

      try {
         DataObject newTab = CommonUtil.getPersistence().get("ADSReportTabs", (Criteria)null);
         Row row = new Row("ADSReportTabs");
         row.set("LOGIN_ID", loginId);
         row.set("TAB_NAME", tabName);
         row.set("IS_CUSTOMIZABLE", false);
         row.set("IS_ENABLED", isEnabled);
         row.set("PRIORITY_ID", priorityId);
         newTab.addRow(row);
         CommonUtil.getPersistence().update(newTab);
         tabId = (Long)row.get("TAB_ID");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in createNewView", (Throwable)var7);
      }

      return tabId;
   }

   public static Long getDefaultTabId(Long loginId, String tabName) {
      Long tabId = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_NAME"), tabName, 0);
         Criteria criteria2 = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria2);
         if (!dataObj.isEmpty()) {
            tabId = (Long)dataObj.getFirstValue("ADSReportTabs", "TAB_ID");
         }

         if (tabId == 0L) {
            dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
            dataObj.sortRows("ADSReportTabs", new SortColumn[]{new SortColumn(new Column("ADSReportTabs", "TAB_ID"), true)});
            tabId = (Long)dataObj.getFirstValue("ADSReportTabs", "TAB_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getDefaultTabId", (Throwable)var6);
      }

      return tabId;
   }

   public static JSONArray populateReports(Long loginId, JSONArray products, String locale, Long selectedProdComp) {
      JSONArray status = new JSONArray();

      for (int i = 0; i < products.length(); i++) {
         try {
            JSONObject product = products.getJSONObject(i);
            Long productId = product.getLong("PRODUCT_ID");
            String tabName = product.optString("TAB_NAME", null);
            Long priorityId = product.getLong("PRIORITY_ID");
            if (!isReportsPopulated(loginId, tabName)) {
               JSONObject productStatus = new JSONObject();
               productStatus.put("PRODUCT_NAME", product.optString("PRODUCT_NAME", null));
               productStatus.put("DISPLAY_NAME", product.optString("DISPLAY_NAME", null));

               try {
                  RestAPIUtil.getAPIId(productId, "GET_URI_RESPONSE");
                  JSONArray reportsList = getReportsListFromProduct(productId, locale, selectedProdComp);
                  if (reportsList == null || reportsList.length() == 0) {
                     throw new Exception(new JSONObject().put("ERROR_CODE", "00000008").toString());
                  }

                  Long tabId = addProductTabEntry(loginId, tabName, priorityId);
                  JSONArray toBeSavedList = new JSONArray();
                  constructReportsList(reportsList, toBeSavedList, 0L, null, productId, tabId, true, true);
                  addReportsToDB(toBeSavedList, tabId);
                  productStatus.put("STATUS", "success");
               } catch (Exception var14) {
                  JSONObject errorMessage = new JSONObject(var14.getMessage());
                  if (!errorMessage.has("ERROR_CODE") && errorMessage.has("eSTATUS")) {
                     errorMessage.put("STATUS_MESSAGE", errorMessage.getString("eSTATUS"));
                  } else if (errorMessage.get("ERROR_CODE").equals("00000004") || errorMessage.get("ERROR_CODE").equals("00000003")) {
                     errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.no_user_found");
                  } else if (errorMessage.get("ERROR_CODE").equals("00000008")) {
                     errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.user_not_authorized");
                  } else if (errorMessage.get("ERROR_CODE").equals("00000006")) {
                     errorMessage.put("STATUS_MESSAGE", "ads.reports.viewreports.unsupported_version");
                  } else if (errorMessage.get("ERROR_CODE").equals("00000013")) {
                     errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.user_is_disabled");
                  }

                  productStatus.put("STATUS", "failure");
                  productStatus.put("MESSAGE", errorMessage);
                  logger.log(Level.INFO, "Exception in ReportsHandler.populateReports():" + var14.getMessage());
               }

               status.put(productStatus);
            }
         } catch (Exception var15) {
            logger.log(Level.SEVERE, "Exception in populateReports", (Throwable)var15);
         }
      }

      return status;
   }

   public static void addReportsToDB(JSONArray reportData, Long tabId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 0);
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSReports");
         deleteQuery.addJoin(new Join("ADSReports", "ADSReportCategories", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         deleteQuery.addJoin(new Join("ADSReportCategories", "ADSReportTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         deleteQuery.setCriteria(criteria);
         CommonUtil.getPersistence().delete(deleteQuery);

         for (int i = 0; i < reportData.length(); i++) {
            JSONObject report = reportData.getJSONObject(i);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSReports", (Criteria)null);
            Row row = new Row("ADSReports");

            for (String column : row.getColumns()) {
               if (report.has(column)) {
                  row.set(column, MetaDataUtil.convert(report.optString(column, null), row.getColumnType(column)));
               }
            }

            dataObj.addRow(row);
            if (!dataObj.isEmpty()) {
               CommonUtil.getPersistence().update(dataObj);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in addReportsToDB", (Throwable)var11);
      }
   }

   public static Long addCategoryToDB(JSONObject categoryDetails, Long tabId, Long parentId, String categoryName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportCategories", "PARENT_CATEGORY_ID"), parentId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_NAME"), categoryName, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSReportCategories");
            return Long.parseLong(String.valueOf(r.get("CATEGORY_ID")));
         } else {
            Row row = new Row("ADSReportCategories");

            for (String column : row.getColumns()) {
               if (categoryDetails.has(column)) {
                  if (column.equals("PARENT_CATEGORY_ID") && categoryDetails.get(column) != null) {
                     row.set(column, MetaDataUtil.convert(categoryDetails.optString(column, null), row.getColumnType(column)));
                  } else {
                     row.set(column, MetaDataUtil.convert(categoryDetails.optString(column, null), row.getColumnType(column)));
                  }
               }
            }

            dataObj.addRow(row);
            CommonUtil.getPersistence().add(dataObj);
            return Long.parseLong(String.valueOf(row.get("CATEGORY_ID")));
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in addCategoryToDB", (Throwable)var10);
         return 0L;
      }
   }

   private static void constructReportsList(
      JSONArray reportsList,
      JSONArray toBeSavedReports,
      Long categoryId,
      Long parentId,
      Long productId,
      Long tabId,
      boolean saveAll,
      boolean saveNativeCategory
   ) {
      JSONObject adscategories = new JSONObject();

      for (int i = 0; i < reportsList.length(); i++) {
         try {
            JSONObject reportData = reportsList.getJSONObject(i);
            if (reportData.has("REPORT_ID")) {
               JSONObject reports = new JSONObject();
               reports.put("REPORT_ID", reportData.get("REPORT_ID"));
               reports.put("REPORT_NAME", reportData.get("NAME"));
               reports.put("ROUTE_NAME", reportData.has("ROUTE") ? reportData.get("ROUTE") : reportData.get("ROUTE_NAME"));
               reports.put("REPORT_URL", reportData.has("REPORT_URL") ? reportData.get("REPORT_URL") : null);
               reports.put("CATEGORY_ID", categoryId);
               if (reportData.has("IS_SELECTED")) {
                  reports.put("IS_SELECTED", reportData.get("IS_SELECTED"));
               } else if (saveAll) {
                  reports.put("IS_SELECTED", true);
               }

               if (reportData.has("PRODUCT_ID")) {
                  reports.put("PRODUCT_ID", reportData.get("PRODUCT_ID"));
               } else {
                  reports.put("PRODUCT_ID", productId);
               }

               if (reportData.has("MENU_ID")) {
                  reports.put("MENU_ID", reportData.get("MENU_ID"));
               }

               if (reportData.has("UNIQUE_ID")) {
                  reports.put("UNIQUE_ID", reportData.get("UNIQUE_ID"));
               }

               toBeSavedReports.put(reports);
            } else if (reportData.has("LIST")) {
               if (saveNativeCategory) {
                  adscategories.put("CATEGORY_NAME", reportData.optString("NAME", null));
                  adscategories.put("PARENT_CATEGORY_ID", parentId);
                  adscategories.put("TAB_ID", tabId);
                  categoryId = addCategoryToDB(adscategories, tabId, parentId, reportData.optString("NAME", null));
                  parentId = categoryId;
               }

               constructReportsList(reportData.getJSONArray("LIST"), toBeSavedReports, categoryId, parentId, productId, tabId, saveAll, saveNativeCategory);
               parentId = getParentId(categoryId);
            }
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Exception in constructReportsList", (Throwable)var12);
         }
      }
   }

   public static Long getParentId(Long categoryId) {
      Long returnValue = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_ID"), categoryId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSReportCategories");
            returnValue = (Long)r.get("PARENT_CATEGORY_ID");
         }

         return returnValue;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getParentId", (Throwable)var5);
         return null;
      }
   }

   public static JSONArray getReportsListFromProduct(Long productId, String locale, Long selectedProdComp) throws Exception {
      new JSONArray();

      try {
         RestAPI restAPI = new RestAPI();
         Properties params = new Properties();
         params.put("locale", locale);

         try {
            JSONObject request = new JSONObject();
            request.put("selectedProdComp", selectedProdComp);
            params.put("request", request);
         } catch (Exception var7) {
            var7.printStackTrace();
         }

         restAPI.execute(productId, "GET_REPORTS_LIST", params);

         try {
            return new JSONArray(restAPI.getResponseText());
         } catch (JSONException var9) {
            if (restAPI.getResponseText().contains("eSTATUS")) {
               throw new Exception(restAPI.getResponseText());
            } else {
               throw new Exception(var9.getMessage() + " " + restAPI.getResponseText());
            }
         }
      } catch (Exception var10) {
         String errorMessage = var10.getMessage();

         try {
            new JSONObject(errorMessage);
         } catch (Exception var8) {
            if (errorMessage.contains("Connection refused")) {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000011")).toString();
            } else if (errorMessage.contains("code: 403")) {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000006")).toString();
            } else if (errorMessage.contains("00005003")) {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000015")).toString();
            } else if (errorMessage.contains("00005004")) {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000016")).toString();
            } else if (errorMessage.contains("JSONArray")) {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000004")).toString();
            } else {
               errorMessage = new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000011")).toString();
            }
         }

         throw new Exception(errorMessage);
      }
   }

   private static boolean isReportsPopulated(Long loginId, String tabName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "TAB_NAME"), tabName, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         return !dataObj.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isReportsPopulated", (Throwable)var4);
         return false;
      }
   }

   public static JSONArray getAllReports(Long tabId) {
      return getAllReports(tabId, -1L);
   }

   public static JSONArray getAllReports(Long tabId, Long seletedProdComp) {
      JSONArray result = new JSONArray();
      boolean isSelected = false;
      ArrayList excludedCategory = getExcludedCategory(seletedProdComp);

      try {
         SelectQuery select = new SelectQueryImpl(new Table("ADSReportTabs"));
         select.addSelectColumn(Column.getColumn(null, "*"));
         select.addJoin(new Join("ADSReportTabs", "ADSReportCategories", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         select.addJoin(new Join("ADSReportCategories", "ADSReports", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         Criteria cri = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 2);
         Criteria cri1 = new Criteria(Column.getColumn("ADSReports", "CATEGORY_ID"), excludedCategory.toArray(), 9);
         select.setCriteria(cri.and(cri1));
         DataObject dataObject = CommonUtil.getPersistence().get(select);
         dataObject.sortRows("ADSReports", new SortColumn[]{new SortColumn(new Column("ADSReports", "UNIQUE_ID"), true)});
         Iterator iterator = dataObject.getRows("ADSReports");

         while (iterator.hasNext()) {
            Row row1 = (Row)iterator.next();
            List<String> columns = row1.getColumns();
            JSONObject rowData = new JSONObject();
            if (Boolean.parseBoolean(String.valueOf(row1.get("IS_SELECTED")))) {
               for (String column : columns) {
                  rowData.put(column, row1.get(column));
               }

               result.put(rowData);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getAllReports", (Throwable)var15);
      }

      return result;
   }

   private static ArrayList getExcludedCategory(Long selectedProdComp) {
      ArrayList<Long> excludedCategoryIDList = new ArrayList<>();

      try {
         String selectedProdCompName = ProductComponentUtil.getProdCompName(selectedProdComp);
         if (selectedProdCompName != null) {
            SelectQuery select1 = new SelectQueryImpl(Table.getTable("ADSReportCategories"));
            select1.addSelectColumn(Column.getColumn("ADSReportCategories", "*"));
            DataObject dataObject1 = CommonUtil.getPersistence().get(select1);
            Criteria criteria1 = new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_NAME"), "Custom Reports", 0);
            Row row1 = dataObject1.getRow("ADSReportCategories", criteria1);
            if (row1 != null) {
               Long category_id = (Long)row1.get("CATEGORY_ID");
               Criteria criteria2 = new Criteria(Column.getColumn("ADSReportCategories", "PARENT_CATEGORY_ID"), category_id, 0);
               Iterator rows = dataObject1.getRows("ADSReportCategories", criteria2);

               while (rows.hasNext()) {
                  Row row2 = (Row)rows.next();
                  if (!((String)row2.get("CATEGORY_NAME")).endsWith(selectedProdCompName)) {
                     Long category_ID = (Long)row2.get("CATEGORY_ID");
                     excludedCategoryIDList.add(category_ID);
                  }
               }
            }
         }
      } catch (DataAccessException var12) {
         logger.log(Level.SEVERE, "Exception in getExcludedCategory", (Throwable)var12);
      }

      return excludedCategoryIDList;
   }

   public static JSONObject getAllReportsAsJSONObject(Long loginId, Long tabId) {
      JSONObject reports = new JSONObject();

      try {
         SelectQuery select = new SelectQueryImpl(new Table("ADSReportTabs"));
         select.addSelectColumn(Column.getColumn(null, "*"));
         select.addJoin(new Join("ADSReportTabs", "ADSReportCategories", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         select.addJoin(new Join("ADSReportCategories", "ADSReports", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         Criteria cri = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 2);
         select.setCriteria(cri);
         DataObject dataObject = CommonUtil.getPersistence().get(select);
         dataObject.sortRows("ADSReports", new SortColumn[]{new SortColumn(new Column("ADSReports", "UNIQUE_ID"), true)});
         Iterator iterator = dataObject.getRows("ADSReports");

         while (iterator.hasNext()) {
            Row row1 = (Row)iterator.next();
            if (Boolean.parseBoolean(String.valueOf(row1.get("IS_SELECTED")))) {
               List<String> columns = row1.getColumns();
               JSONObject rowData = new JSONObject();

               for (String column : columns) {
                  rowData.put(column, row1.get(column));
               }

               reports.put(
                  rowData.has("MENU_ID")
                     ? rowData.optString("MENU_ID", null) + "-" + rowData.optString("REPORT_ID", null)
                     : rowData.optString("REPORT_ID", null),
                  rowData
               );
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "getAllReportsAsJSONObject", (Throwable)var12);
      }

      return reports;
   }

   public static JSONArray getAllReportsForLHSMenu(Long loginId, Long tabId, Long selectedProdComp) {
      JSONArray reportsList = getAllReports(tabId, selectedProdComp);
      return getLHSMenuFromReportsList(reportsList);
   }

   public static void removeCustomTab(Long tabId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 0);
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in removeView", (Throwable)var2);
      }
   }

   public static void removeProductReportTab(Long productId) {
      try {
         String productName = CommonUtil.getProductDisplayName(productId);
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), null, 1);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "TAB_NAME"), productName, 0));
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in removeUserTab", (Throwable)var3);
      }
   }

   public static boolean deleteReports(Long productId) {
      boolean status = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReports", "PRODUCT_ID"), productId, 0);
         CommonUtil.getPersistence().delete(criteria);
         removeProductReportTab(productId);
         status = true;
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred while deleting reports data for product ID - >" + productId);
      }

      return status;
   }

   public static void removeCategory(Long categoryId, Long tabId) {
      new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_ID"), categoryId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0));
         CommonUtil.getPersistence().delete(criteria);
         Boolean var4 = true;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in removeCategory", (Throwable)var5);
      }
   }

   public static String getCategoryName(Long categoryId) {
      String categoryName = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_ID"), categoryId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         Row r = dataObject.getFirstRow("ADSReportCategories");
         categoryName = (String)r.get("CATEGORY_NAME");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getCategoryName", (Throwable)var5);
      }

      return categoryName;
   }

   private static JSONArray getLHSMenuFromReportsList(JSONArray reportsList) {
      JSONArray result = new JSONArray();
      JSONObject reportMap = new JSONObject();
      new JSONObject();
      JSONArray mainCategory = new JSONArray();

      try {
         for (int i = 0; i < reportsList.length(); i++) {
            JSONObject report = reportsList.getJSONObject(i);
            JSONObject childReport = report;
            Long categoryId = report.getLong("CATEGORY_ID");
            Long parentId = getParentId(categoryId);
            String parentCategory = getCategoryName(categoryId);
            boolean endcategory = true;

            boolean newSubmenu;
            for (newSubmenu = true; parentId != null; endcategory = false) {
               if (!reportMap.has(parentCategory + parentId)) {
                  JSONObject list = new JSONObject();
                  list.put("NAME", parentCategory);
                  list.put("LIST", new JSONArray());
                  reportMap.put(parentCategory + parentId, list);
                  reportMap.getJSONObject(parentCategory + parentId).getJSONArray("LIST").put(childReport);
                  childReport = list;
                  newSubmenu = true;
               } else {
                  if (endcategory || childReport.has("LIST")) {
                     reportMap.getJSONObject(parentCategory + parentId).getJSONArray("LIST").put(childReport);
                  }

                  newSubmenu = false;
               }

               categoryId = parentId;
               parentId = getParentId(parentId);
               parentCategory = getCategoryName(categoryId);
            }

            if (!reportMap.has(parentCategory)) {
               JSONObject list = new JSONObject();
               list.put("NAME", parentCategory);
               list.put("LIST", new JSONArray());
               reportMap.put(parentCategory, list);
               mainCategory.put(parentCategory);
               reportMap.getJSONObject(parentCategory).getJSONArray("LIST").put(childReport);
            } else if (newSubmenu) {
               reportMap.getJSONObject(parentCategory).getJSONArray("LIST").put(childReport);
            }
         }

         for (int i = 0; i < mainCategory.length(); i++) {
            result.put(reportMap.getJSONObject(mainCategory.optString(i, null)));
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getLHSMenuFromReportsList", (Throwable)var14);
      }

      return result;
   }

   public static Boolean saveReportsDetails(Long loginId, JSONArray reportsDetails) throws Exception {
      try {
         for (int i = 0; i < reportsDetails.length(); i++) {
            JSONObject reportsData = reportsDetails.getJSONObject(i);
            Long tabId = reportsData.getLong("TAB_ID");
            boolean customTab = false;
            Long productId = 0L;
            if (reportsData.has("PRODUCT_ID")) {
               productId = reportsData.getLong("PRODUCT_ID");
            }

            if (reportsData.has("IS_CUSTOM_TAB")) {
               customTab = reportsData.getBoolean("IS_CUSTOM_TAB");
            }

            if (reportsData.has("TAB_NAME_UPDATED")) {
               updateCustomView(loginId, reportsData);
            }

            if (reportsData.has("LIST")) {
               checkForUpdate(loginId, tabId, reportsData.getJSONArray("LIST"));
               setTabDetails(tabId, customTab, reportsData.getBoolean("IS_SELECTED"));
               JSONArray toBeSavedData = new JSONArray();
               removeCategories(tabId);
               constructReportsList(reportsData.getJSONArray("LIST"), toBeSavedData, 0L, null, productId, tabId, false, true);
               addReportsToDB(toBeSavedData, tabId);
            }
         }

         updateAudit();
         return true;
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in saveReportsDetails", (Throwable)var8);
         return false;
      }
   }

   public static void updateAudit() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportsCustomizationAudit", (Criteria)null);
         Row r = dataObj.getRow("ADSReportsCustomizationAudit");
         Long accessCount = 1L;
         if (r == null) {
            r = new Row("ADSReportsCustomizationAudit");
            r.set("CUSTOMIZE_ACTION_COUNT", accessCount);
            dataObj.addRow(r);
            CommonUtil.getPersistence().add(dataObj);
         } else {
            accessCount = (Long)r.get("CUSTOMIZE_ACTION_COUNT");
            accessCount = accessCount + 1L;
            r.set("CUSTOMIZE_ACTION_COUNT", accessCount);
            dataObj.updateRow(r);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in updateAudit", (Throwable)var5);
      }
   }

   public static void removeCategories(Long tabId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0);
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in removeCategories", (Throwable)var2);
      }
   }

   public static void checkForUpdate(Long loginId, Long tabId, JSONArray list) {
      try {
         for (int i = 0; i < list.length(); i++) {
            JSONObject category = list.getJSONObject(i);
            if (category.has("CATEGORY_UPDATED")) {
               updateCategoryName(loginId, tabId, category);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in checkForUpdate", (Throwable)var5);
      }
   }

   public static String getProductIndexContent(Long productId, String selectedProdComp) {
      String result = null;

      try {
         RestAPI restAPI = new RestAPI();
         Properties params = new Properties();
         params.put("url", "index.html");
         params.put("isResource", true);
         params.put("locale", I18NUtil.getDefaultLocale());
         if (selectedProdComp != null) {
            params.put("selectedProdComp", selectedProdComp);
         }

         byte[] data = restAPI.getConnectionData(productId, "GET_URI_RESPONSE", params);
         result = new String(Base64.isBase64(data) ? Base64.decodeBase64(data) : data);
         Pattern pattern = Pattern.compile("integrity=\"(.*?)\"");
         Matcher matcher = pattern.matcher(result);
         result = matcher.replaceAll("");
         if (result.isEmpty()) {
            result = null;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getProductIndexContent", (Throwable)var8);
      }

      return result;
   }

   public static JSONObject getReportsForModification(Long loginId, Long productId, Long tabId, String locale) throws Exception {
      JSONObject result = new JSONObject();

      try {
         JSONObject selectedReports = getAllReportsAsJSONObject(loginId, tabId);
         result.put("IS_SELECTED", selectedReports.length() > 0);
         JSONArray reportsList = getReportsListFromProduct(productId, locale, -1L);
         if (selectedReports.length() > 0) {
            updateSelectedReports(reportsList, selectedReports, productId);
         }

         result.put("LIST", reportsList);
      } catch (Exception var7) {
         JSONObject errorMessage = new JSONObject(var7.getMessage());
         if (!errorMessage.has("ERROR_CODE") && errorMessage.has("eSTATUS")) {
            errorMessage.put("STATUS_MESSAGE", errorMessage.getString("eSTATUS"));
         } else if (!ProductComponentUtil.isValidProduct(productId)) {
            errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.invalid_product_details");
         } else if (errorMessage.get("ERROR_CODE").equals("00000004")) {
            errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.no_user_found");
         } else if (errorMessage.get("ERROR_CODE").equals("00000006")) {
            errorMessage.put("STATUS_MESSAGE", "ads.reports.viewreports.unsupported_version");
         }

         result.put("ERROR_DATA", errorMessage);
      }

      return result;
   }

   public static JSONObject getReportsListDetails(Long loginId, Long tabId, Long productId, String locale, Long selectedProdComp) throws Exception {
      JSONObject result = new JSONObject();
      new JSONArray();
      JSONArray lhsMenuList = null;

      try {
         JSONArray selectedReports = getAllReports(tabId, selectedProdComp);
         if (selectedReports.length() > 0) {
            result.put("REPORTS_LIST", selectedReports);
            result.put("LHS_MENU", getLHSMenuFromReportsList(selectedReports));
         }
      } catch (Exception var9) {
         lhsMenuList = getAllReportsForLHSMenu(loginId, tabId, selectedProdComp);
         result.put("LHS_MENU", lhsMenuList);
      }

      return result;
   }

   private static boolean updateSelectedReports(JSONArray reportsList, JSONObject selectedList, Long productId) {
      boolean returnValue = false;

      for (int i = 0; i < reportsList.length(); i++) {
         try {
            JSONObject reportData = reportsList.getJSONObject(i);
            reportData.put("IS_SELECTED", false);
            reportData.put("PRODUCT_ID", productId);
            reportData.put("REPORT_NAME", reportData.get("NAME"));
            if (reportData.has("ROUTE")) {
               reportData.put("ROUTE_NAME", reportData.get("ROUTE"));
            }

            if (reportData.has("REPORT_ID")) {
               if (selectedList.has(
                  reportData.has("MENU_ID")
                     ? reportData.optString("MENU_ID", null) + "-" + reportData.optString("REPORT_ID", null)
                     : reportData.optString("REPORT_ID", null)
               )) {
                  reportData.put("IS_SELECTED", true);
                  returnValue = true;
               }
            } else if (reportData.has("LIST") && updateSelectedReports(reportData.getJSONArray("LIST"), selectedList, productId)) {
               reportData.put("IS_SELECTED", true);
               returnValue = true;
            }
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Exception in updateSelectedReports", (Throwable)var6);
         }
      }

      return returnValue;
   }

   public static String updateCustomView(Long loginId, JSONObject details) {
      String id = "0";

      try {
         String tabName = details.optString("NAME", details.optString("TAB_NAME", null));
         if (tabName.length() > 50) {
            tabName = tabName.substring(0, 51);
         }

         for (String defaultProduct : reportProducts) {
            if (defaultProduct.equalsIgnoreCase(tabName)) {
               return "-1";
            }
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_NAME"), tabName, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0));
         DataObject tabObject = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         if (!tabObject.isEmpty()) {
            return "-1";
         }

         if (details.has("TAB_ID")) {
            Criteria criteria2 = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), details.optString("TAB_ID", null), 0);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria2);
            Row updatedRow = dataObj.getFirstRow("ADSReportTabs");
            updatedRow.set("TAB_NAME", tabName);
            dataObj.updateRow(updatedRow);
            CommonUtil.getPersistence().update(dataObj);
         } else {
            DataObject newTabObject = new WritableDataObject();
            Row row = new Row("ADSReportTabs");
            row.set("TAB_NAME", tabName);
            row.set("IS_CUSTOMIZABLE", true);
            row.set("IS_ENABLED", true);
            row.set("LOGIN_ID", loginId);
            Long priority = getMaxPriorityId() + 1L;
            if (priority <= reportProducts.size()) {
               priority = 100L;
            }

            row.set("PRIORITY_ID", priority);
            newTabObject.addRow(row);
            CommonUtil.getPersistence().add(newTabObject);
            id = String.valueOf(row.get("TAB_ID"));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in updateCustomView", (Throwable)var9);
      }

      return id;
   }

   public static Long getMaxPriorityId() {
      Long priority = 0L;

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         Iterator it = dataObject.getRows("ADSReportTabs");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long priorityValue = Long.parseLong(String.valueOf(r.get("PRIORITY_ID")));
            if (priorityValue > priority) {
               priority = priorityValue;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getMaxPriorityId", (Throwable)var7);
      }

      return priority;
   }

   public static String updateCategoryName(Long loginId, Long tabId, JSONObject categoryDetails) {
      String result = null;

      try {
         String categoryName = categoryDetails.optString("NAME", null);
         if (categoryName.length() > 50) {
            categoryName = categoryName.substring(0, 51);
         }

         Criteria cri = new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0);
         Criteria criteria = cri.and(new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_NAME"), categoryName, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         if (!dataObject.isEmpty()) {
            result = "-1";
         } else {
            criteria = cri.and(new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_ID"), categoryDetails.getLong("SUB_CATEGORY_ID"), 0));
            dataObject = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
            Row rr = dataObject.getFirstRow("ADSReportCategories");
            rr.set("CATEGORY_NAME", categoryName);
            dataObject.updateRow(rr);
            CommonUtil.getPersistence().update(dataObject);
            result = "success";
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in updateCategoryName", (Throwable)var9);
      }

      return result;
   }

   public static JSONArray getSubCategoryDetails(Long loginId) {
      Set<String> categories = new HashSet<>();
      JSONArray dataDetails = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "IS_CUSTOMIZABLE"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         Iterator i = dataObj.getRows("ADSReportTabs");

         while (i.hasNext()) {
            Row row = (Row)i.next();
            criteria = new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), row.get("TAB_ID"), 0);
            DataObject dataObject = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
            dataObject.sortRows("ADSReportCategories", new SortColumn[]{new SortColumn(new Column("ADSReportCategories", "CATEGORY_NAME"), true, true)});
            Iterator it2 = dataObject.getRows("ADSReportCategories");

            while (it2.hasNext()) {
               Row row2 = (Row)it2.next();
               if (!categories.contains(String.valueOf(row2.get("CATEGORY_NAME")))) {
                  categories.add((String)row2.get("CATEGORY_NAME"));
                  JSONObject viewDetails = new JSONObject();
                  viewDetails.put("CATEGORY_ID", (Long)row2.get("CATEGORY_ID"));
                  viewDetails.put("NAME", row2.get("CATEGORY_NAME"));
                  dataDetails.put(viewDetails);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getSubCategoryDetails", (Throwable)var11);
      }

      return dataDetails;
   }

   public static boolean isCategoryPresent(Long tabId, Long categoryId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "CATEGORY_ID"), categoryId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         return !dataObj.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isCategoryPresent", (Throwable)var4);
         return false;
      }
   }

   public static JSONArray getCustomTabDetails(Long loginId, JSONArray dataDetails, Boolean showEmptyTab) {
      return getCustomTabDetails(loginId, null, dataDetails, showEmptyTab);
   }

   public static JSONArray getCustomTabDetails(Long loginId, Long tabId, JSONArray dataDetails, Boolean showEmptyTab) {
      try {
         if (tabId == null) {
            Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "IS_CUSTOMIZABLE"), true, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), loginId, 0));
            DataObject dataObject = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
            dataObject.sortRows("ADSReportTabs", new SortColumn[]{new SortColumn(new Column("ADSReportTabs", "PRIORITY_ID"), true)});
            Iterator iterator = dataObject.getRows("ADSReportTabs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Long tabsId = (Long)r.get("TAB_ID");
               JSONObject tabDetails = new JSONObject();
               tabDetails.put("IS_SELECTED", r.get("IS_ENABLED"));
               tabDetails.put("TAB_ID", tabsId);
               tabDetails.put("NAME", String.valueOf(r.get("TAB_NAME")));
               tabDetails.put("IS_CUSTOM_TAB", true);
               JSONArray reports = getAllReports(tabsId);
               JSONObject reportsList = getLHSCategoriesList(tabsId, showEmptyTab);
               if (reports.length() == 0) {
                  tabDetails.put("IS_DISABLED", true);
               } else {
                  tabDetails.put("LIST", reportsList.getJSONArray("LIST"));
                  tabDetails.put("REPORTS_LIST", reports);
               }

               if (showEmptyTab || reports.length() != 0 && tabDetails.getBoolean("IS_SELECTED")) {
                  dataDetails.put(tabDetails);
               }
            }
         } else {
            Criteria criteria2 = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 0);
            DataObject dataObject = CommonUtil.getPersistence().get("ADSReportTabs", criteria2);
            Row rx = dataObject.getFirstRow("ADSReportTabs");
            JSONObject tabDetailsx = new JSONObject();
            tabDetailsx.put("IS_SELECTED", rx.get("IS_ENABLED"));
            tabDetailsx.put("TAB_ID", tabId);
            tabDetailsx.put("NAME", String.valueOf(rx.get("TAB_NAME")));
            tabDetailsx.put("IS_CUSTOM_TAB", true);
            JSONArray reportsx = getAllReports(tabId);
            JSONObject reportsListx = getLHSCategoriesList(tabId, showEmptyTab);
            if (reportsx.length() == 0) {
               tabDetailsx.put("IS_DISABLED", true);
            } else {
               tabDetailsx.put("LIST", reportsListx.getJSONArray("LIST"));
               tabDetailsx.put("REPORTS_LIST", reportsx);
            }

            if (showEmptyTab || reportsx.length() != 0 && tabDetailsx.getBoolean("IS_SELECTED")) {
               dataDetails.put(tabDetailsx);
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in getCustomTabDetails", (Throwable)var12);
      }

      return dataDetails;
   }

   public static JSONObject getLHSCategoriesList(Long tabId, Boolean addEmptyTab) {
      JSONArray customReportsList = new JSONArray();
      JSONObject fullList = new JSONObject();
      Boolean isSelected = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSReportCategories", criteria);
         dataObject.sortRows("ADSReportCategories", new SortColumn[]{new SortColumn(new Column("ADSReportCategories", "CATEGORY_ID"), true)});
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSReportCategories");

            while (iterator.hasNext()) {
               JSONObject categoryDetails = new JSONObject();
               Row row = (Row)iterator.next();
               Long subCategoryId = (Long)row.get("CATEGORY_ID");
               categoryDetails.put("SUB_CATEGORY_ID", subCategoryId);
               categoryDetails.put("NAME", row.get("CATEGORY_NAME"));
               JSONObject list = getLHSReportsList(subCategoryId, addEmptyTab);
               categoryDetails.put("IS_SELECTED", list.getBoolean("IS_SELECTED"));
               if (list.getJSONArray("LIST").length() != 0) {
                  categoryDetails.put("LIST", list.getJSONArray("LIST"));
                  customReportsList.put(categoryDetails);
               }

               if (!isSelected) {
                  isSelected = list.getBoolean("IS_SELECTED");
               }
            }
         }

         fullList.put("LIST", customReportsList);
         fullList.put("IS_SELECTED", isSelected);
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in ReportsHandler.getLHSCategoriesList():", (Throwable)var12);
      }

      return fullList;
   }

   public static JSONObject getLHSReportsList(Long categoryId, Boolean addEmptyTab) {
      JSONObject fullList = new JSONObject();
      JSONArray customReportsList = new JSONArray();
      Boolean isSelected = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReports", "CATEGORY_ID"), categoryId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSReports", criteria);
         dataObject.sortRows("ADSReports", new SortColumn[]{new SortColumn(new Column("ADSReports", "UNIQUE_ID"), true)});
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSReports");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               if (addEmptyTab || (Boolean)row.get("IS_SELECTED")) {
                  JSONObject reportDetails = new JSONObject();
                  reportDetails.put("IS_SELECTED", (Boolean)row.get("IS_SELECTED"));
                  reportDetails.put("NAME", row.get("REPORT_NAME"));
                  reportDetails.put("PRODUCT_ID", (Long)row.get("PRODUCT_ID"));
                  reportDetails.put("ROUTE_NAME", row.get("ROUTE_NAME"));
                  reportDetails.put("REPORT_ID", (Long)row.get("REPORT_ID"));
                  reportDetails.put("MENU_ID", (Long)row.get("MENU_ID"));
                  reportDetails.put("REPORT_NAME", row.get("REPORT_NAME"));
                  reportDetails.put("REPORT_URL", row.get("REPORT_URL"));
                  customReportsList.put(reportDetails);
               }

               if (!isSelected) {
                  isSelected = (Boolean)row.get("IS_SELECTED");
               }
            }
         }

         fullList.put("LIST", customReportsList);
         fullList.put("IS_SELECTED", isSelected);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in ReportsHandler.getLHSReportsList():", (Throwable)var10);
      }

      return fullList;
   }

   public static JSONArray saveCustomReportsDetails(JSONArray reportsDetails, Long categoryId, Long tabId) throws Exception {
      JSONArray reportsList = new JSONArray();

      try {
         JSONArray toBeSavedData = new JSONArray();
         constructReportsList(reportsDetails, toBeSavedData, categoryId, 0L, null, tabId, false, false);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReports", (Criteria)null);

         for (int i = 0; i < toBeSavedData.length(); i++) {
            JSONObject report = toBeSavedData.getJSONObject(i);
            Criteria cri = new Criteria(Column.getColumn("ADSReports", "CATEGORY_ID"), report.getLong("CATEGORY_ID"), 0);
            cri = cri.and(new Criteria(Column.getColumn("ADSReports", "REPORT_ID"), report.getLong("REPORT_ID"), 0));
            cri = cri.and(new Criteria(Column.getColumn("ADSReports", "PRODUCT_ID"), report.getLong("PRODUCT_ID"), 0));
            if (report.has("MENU_ID")) {
               cri = cri.and(new Criteria(Column.getColumn("ADSReports", "PRODUCT_ID"), report.getLong("PRODUCT_ID"), 0));
            }

            DataObject dataObject = CommonUtil.getPersistence().get("ADSReports", cri);
            if (dataObject.isEmpty()) {
               Row row = new Row("ADSReports");
               row.set("CATEGORY_ID", report.getLong("CATEGORY_ID"));
               row.set("PRODUCT_ID", report.getLong("PRODUCT_ID"));
               row.set("REPORT_ID", report.getLong("REPORT_ID"));
               row.set("IS_SELECTED", true);
               if (report.has("MENU_ID")) {
                  row.set("MENU_ID", report.getLong("MENU_ID"));
               }

               row.set("REPORT_NAME", report.optString("REPORT_NAME", null));
               row.set("ROUTE_NAME", report.optString("ROUTE_NAME", null));
               row.set("REPORT_URL", report.optString("REPORT_URL", null));
               dataObj.addRow(row);
            }
         }

         if (!dataObj.isEmpty()) {
            CommonUtil.getPersistence().update(dataObj);
         }

         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Boolean addEmptyTab = true;
         reportsList = getCustomTabDetails(loginId, tabId, reportsList, addEmptyTab);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in saveCustomReportsDetails", (Throwable)var11);
      }

      return reportsList;
   }

   public static String getReportName(Long reportId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReports", "REPORT_ID"), reportId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReports", criteria);
         if (!dataObj.isEmpty()) {
            return (String)dataObj.getRow("ADSReports").get("REPORT_NAME");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in getReportName", (Throwable)var3);
      }

      return null;
   }

   public static JSONObject getReportsForCustomization(Long loginId, Long productId, Long tabId, String locale) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject selectedReports = new JSONObject();
      JSONArray updatedList = new JSONArray();

      try {
         JSONArray list = getReportsListFromProduct(productId, locale, -1L);
         updateSelectedReports(list, selectedReports, productId);
         updatedList = customReportsList(list, updatedList);
         result.put("LIST", updatedList);
      } catch (Exception var9) {
         JSONObject errorMessage = new JSONObject(var9.getMessage());
         if (!errorMessage.has("ERROR_CODE") && errorMessage.has("eSTATUS")) {
            errorMessage.put("STATUS_MESSAGE", errorMessage.getString("eSTATUS"));
         } else if (errorMessage.get("ERROR_CODE").equals("00000004")) {
            errorMessage.put("STATUS_MESSAGE", "ads.restapi.error.reports.no_user_found");
         } else if (errorMessage.get("ERROR_CODE").equals("00000006")) {
            errorMessage.put("STATUS_MESSAGE", "ads.reports.viewreports.unsupported_version");
         }

         result.put("ERROR_DATA", errorMessage);
      }

      return result;
   }

   private static JSONArray customReportsList(JSONArray reportsList, JSONArray updatedList) {
      try {
         for (int i = 0; i < reportsList.length(); i++) {
            JSONObject reportsData = reportsList.getJSONObject(i);
            if (reportsData.has("LIST")) {
               JSONArray firstLevelList = reportsData.getJSONArray("LIST");
               JSONObject firstLevelData = firstLevelList.getJSONObject(0);
               if (firstLevelData.has("LIST")) {
                  JSONArray secondLevelList = firstLevelData.getJSONArray("LIST");
                  JSONObject secondLevelData = secondLevelList.getJSONObject(0);
                  if (secondLevelData.has("LIST")) {
                     updatedList = getNextLevelReportsList(firstLevelList, updatedList, reportsData.optString("NAME", null));
                  } else {
                     JSONArray updatedReportsList = new JSONArray();
                     getReportsAsSingleList(reportsData.getJSONArray("LIST"), updatedReportsList);
                     reportsData.put("LIST", updatedReportsList);
                     String name = reportsData.optString("NAME").replaceAll("\\p{Punct}", "");
                     reportsData.put("LHS_NAME", "LHS" + name.replaceAll(" ", "_"));
                     reportsData.put("RHS_NAME", "RHS" + name.replaceAll(" ", "_"));
                     if (updatedReportsList.length() > 0) {
                        updatedList.put(reportsData);
                     }
                  }
               } else {
                  JSONArray updatedReportsList = new JSONArray();
                  getReportsAsSingleList(reportsData.getJSONArray("LIST"), updatedReportsList);
                  reportsData.put("LIST", updatedReportsList);
                  String name = reportsData.optString("NAME").replaceAll("\\p{Punct}", "");
                  reportsData.put("LHS_NAME", "LHS" + name.replaceAll(" ", "_"));
                  reportsData.put("RHS_NAME", "RHS" + name.replaceAll(" ", "_"));
                  if (updatedReportsList.length() > 0) {
                     updatedList.put(reportsData);
                  }
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in customReportList", (Throwable)var10);
      }

      return updatedList;
   }

   private static JSONArray getNextLevelReportsList(JSONArray reportsList, JSONArray updatedList, String parentName) {
      try {
         for (int j = 0; j < reportsList.length(); j++) {
            JSONObject reportData = reportsList.getJSONObject(j);
            if (reportData.has("LIST")) {
               JSONArray updatedReportsList = new JSONArray();
               getReportsAsSingleList(reportData.getJSONArray("LIST"), updatedReportsList);
               reportData.put("LIST", updatedReportsList);
               String name = parentName.replaceAll("\\p{Punct}", "");
               reportData.put("LHS_NAME", "LHS" + name.replaceAll(" ", "_") + j);
               reportData.put("RHS_NAME", "RHS" + name.replaceAll(" ", "_") + j);
               reportData.put("NAME", parentName + "~" + reportData.optString("NAME", null));
               if (updatedReportsList.length() > 0) {
                  updatedList.put(reportData);
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getSecondLevelReportsList", (Throwable)var7);
      }

      return updatedList;
   }

   private static void getReportsAsSingleList(JSONArray reportsList, JSONArray updatedList) {
      for (int i = 0; i < reportsList.length(); i++) {
         try {
            JSONObject reportData = reportsList.getJSONObject(i);
            if (reportData.has("REPORT_ID")) {
               JSONObject resultEntry = new JSONObject();
               resultEntry.put("REPORT_ID", reportData.get("REPORT_ID"));
               resultEntry.put("NAME", reportData.get("NAME"));
               resultEntry.put("ROUTE", reportData.get("ROUTE"));
               resultEntry.put("IS_SELECTED", false);
               if (reportData.has("PRODUCT_ID")) {
                  resultEntry.put("PRODUCT_ID", reportData.get("PRODUCT_ID"));
               }

               if (reportData.has("MENU_ID")) {
                  resultEntry.put("MENU_ID", reportData.get("MENU_ID"));
               }

               if (reportData.has("REPORT_URL")) {
                  resultEntry.put("REPORT_URL", reportData.get("REPORT_URL"));
               }

               if (!reportData.getBoolean("IS_SELECTED")) {
                  updatedList.put(resultEntry);
               }
            } else if (reportData.has("LIST")) {
               getReportsAsSingleList(reportData.getJSONArray("LIST"), updatedList);
            }
         } catch (Exception var5) {
            logger.log(Level.SEVERE, "Exception in getReportsAsSingleList", (Throwable)var5);
         }
      }
   }

   public static void setTabsOrder(JSONArray tabList) {
      try {
         for (int i = 0; i < tabList.length(); i++) {
            JSONObject currentTabDetails = tabList.getJSONObject(i);
            Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), currentTabDetails.getLong("TAB_ID"), 0);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
            Row r = dataObj.getFirstRow("ADSReportTabs");
            r.set("PRIORITY_ID", currentTabDetails.getLong("PRIORITY_ID"));
            dataObj.updateRow(r);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "setTabsOrder", (Throwable)var6);
      }
   }

   public static void setTabDetails(Long tabId, Boolean isCustomTab, Boolean isSelectValue) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 0);
         criteria = criteria.and(Column.getColumn("ADSReportTabs", "IS_CUSTOMIZABLE"), isCustomTab, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSReportTabs");
            r.set("IS_ENABLED", isSelectValue);
            dataObj.updateRow(r);
            CommonUtil.getPersistenceLite().update(dataObj);
         } else {
            Row row = new Row("ADSReportTabs");
            row.set("TAB_ID", tabId);
            row.set("IS_CUSTOMIZABLE", isCustomTab);
            row.set("IS_ENABLED", isSelectValue);
            dataObj.addRow(row);
            CommonUtil.getPersistence().add(dataObj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setTabDetails", (Throwable)var6);
      }
   }

   public static Boolean isTabSelected(Long tabId) {
      Boolean returnVal = true;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReportTabs", "TAB_ID"), tabId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSReportTabs", criteria);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSReportTabs");
            returnVal = (Boolean)r.get("IS_ENABLED");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isTabSelected", (Throwable)var5);
      }

      return returnVal;
   }

   public static void removeReport(JSONObject reportDetails) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long tabId = reportDetails.getLong("TAB_ID");
         Criteria criteria = new Criteria(Column.getColumn("ADSReports", "CATEGORY_ID"), reportDetails.getLong("CATEGORY_ID"), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReports", "REPORT_ID"), reportDetails.getLong("REPORT_ID"), 0));
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in  removeReport", (Throwable)var4);
      }
   }
}
