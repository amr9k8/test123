package com.manageengine.ads.fw.reports;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductComponentUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsAPI {
   Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ReportsAPI instance = null;

   private ReportsAPI() {
   }

   public static ReportsAPI getInstance() {
      if (instance == null) {
         synchronized (ReportsAPI.class) {
            if (instance == null) {
               instance = new ReportsAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      return null;
   }

   public String getReportDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject defaultData = new JSONObject();
      JSONObject reportDetails = new JSONObject();
      JSONArray dataDetails = new JSONArray();
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long selectedProdComp = -1L;
      if (request.getParameter("selectedProdComp") != null) {
         selectedProdComp = new Long(request.getParameter("selectedProdComp"));
      }

      Locale locale = I18NUtil.getLocale(request);
      ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
      JSONArray productsArray = new JSONArray(ReportsHandler.reportProducts);
      JSONObject productsStatus = ReportsHandler.getProductsStatus(productsArray, false);
      JSONArray reportsEnabledProducts = productsStatus.getJSONArray("REPORTS_ENABLED_PRODUCTS");
      List<String> excludeData = new ArrayList<>(Arrays.asList("PORT", "HOST", "SEQUENCE_ID"));
      JSONUtil.removeExcludeData(productsStatus, excludeData);
      reportDetails.put("PRODUCTS_STATUS", productsStatus);
      ParentProductReportsAdapter parentProductReportsAdapter = (ParentProductReportsAdapter)ObjectFactory.getInstance()
         .getImpl("PARENT_PRODUCTS_REPORTS_ADAPTER");
      if (parentProductReportsAdapter != null) {
         for (int i = 0; i < reportsEnabledProducts.length(); i++) {
            JSONObject productDetails = reportsEnabledProducts.optJSONObject(i);
            String productID = productDetails.optString("PRODUCT_ID", null);
            if (productID != null && parentProductReportsAdapter.isRePopulationNeeded(Long.valueOf(productID))) {
               parentProductReportsAdapter.repopulateReport(locale.toString(), Long.valueOf(productID));
            }
         }
      }

      reportDetails.put("REPORTS_STATUS", ReportsHandler.populateReports(loginId, reportsEnabledProducts, locale.toString(), selectedProdComp));

      for (int ix = 0; ix < reportsEnabledProducts.length(); ix++) {
         JSONObject productDetails = reportsEnabledProducts.getJSONObject(ix);
         long tabId = ReportsHandler.getDefaultTabId(loginId, productDetails.optString("DISPLAY_NAME", null));
         JSONArray reportsList = ReportsHandler.getAllReports(tabId);
         if (reportsList.length() > 0) {
            JSONObject reportData = new JSONObject();
            JSONObject reportsListData = ReportsHandler.getReportsListDetails(
               loginId, tabId, productDetails.getLong("PRODUCT_ID"), locale.toString(), selectedProdComp
            );
            reportData.put("PRODUCT_ID", productDetails.optString("PRODUCT_ID", null));
            reportData.put("TAB_ID", tabId);
            reportData.put("PRODUCT_NAME", productDetails.optString("PRODUCT_NAME", null));
            reportData.put("DISPLAY_NAME", productDetails.optString("DISPLAY_NAME", null));
            reportData.put("NAME", productDetails.optString("DISPLAY_NAME", null));
            reportData.put("LIST", reportsListData.get("LHS_MENU"));
            reportData.put("REPORTS_LIST", reportsListData.has("REPORTS_LIST") ? reportsListData.getJSONArray("REPORTS_LIST") : reportsList);
            reportData.put("URL", CommonUtil.getProductURL(productDetails.getLong("PRODUCT_ID")));
            reportData.put("HAS_CHILD_PRODUCTS", ProductComponentUtil.hasChildComponents(productDetails.getLong("PRODUCT_ID")));
            if (defaultData.length() == 0) {
               defaultData = reportData;
            }

            if (ReportsHandler.isTabSelected(tabId)) {
               dataDetails.put(reportData);
            }
         }
      }

      Boolean showEmptyTab = false;
      dataDetails = ReportsHandler.getCustomTabDetails(loginId, dataDetails, showEmptyTab);
      if (dataDetails.length() == 0 && defaultData.length() > 0) {
         ReportsHandler.setTabDetails(defaultData.getLong("PRODUCT_ID"), false, true);
         dataDetails.put(defaultData);
      }

      reportDetails.put("REPORTS_DATA", dataDetails);
      CommonUtil.setResponseText(response, reportDetails.toString());
      return null;
   }

   public String getReportDetailsForModification(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONArray reportDetails = new JSONArray();
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      JSONArray productsArray = new JSONArray(ReportsHandler.reportProducts);
      JSONObject productsStatus = ReportsHandler.getProductsStatus(productsArray, false);
      JSONArray reportsEnabledProducts = productsStatus.getJSONArray("REPORTS_ENABLED_PRODUCTS");

      for (int i = 0; i < reportsEnabledProducts.length(); i++) {
         JSONObject productDetails = reportsEnabledProducts.getJSONObject(i);
         long tabId = ReportsHandler.getDefaultTabId(loginId, productDetails.optString("DISPLAY_NAME", null));
         JSONObject reportData = new JSONObject();
         reportData.put("PRODUCT_ID", productDetails.optString("PRODUCT_ID", null));
         reportData.put("TAB_ID", tabId);
         reportData.put("PRODUCT_NAME", productDetails.optString("PRODUCT_NAME", null));
         reportData.put("DISPLAY_NAME", productDetails.optString("DISPLAY_NAME", null));
         reportData.put("NAME", productDetails.optString("DISPLAY_NAME", null));
         JSONObject reports = ReportsHandler.getReportsForModification(
            loginId, productDetails.getLong("PRODUCT_ID"), tabId, I18NUtil.getLocale(request).toString()
         );
         reportData.put("IS_SELECTED", ReportsHandler.isTabSelected(tabId));
         reportData.put("LIST", reports.has("LIST") ? reports.getJSONArray("LIST") : null);
         reportData.put("ERROR_DATA", reports.has("ERROR_DATA") ? reports.getJSONObject("ERROR_DATA") : null);
         reportDetails.put(reportData);
      }

      Boolean showEmptyTab = true;
      reportDetails = ReportsHandler.getCustomTabDetails(loginId, reportDetails, showEmptyTab);
      CommonUtil.setResponseText(response, reportDetails.toString());
      return null;
   }

   public String viewReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long productId = Long.parseLong(request.getParameter("productId"));
      String hashChange = request.getParameter("hashChange");

      try {
         String responseData = ReportsHandler.getProductIndexContent(productId, request.getParameter("selectedProdComp"));
         if (responseData != null && responseData.contains("ERROR_CODE")) {
            try {
               JSONObject errorData = new JSONObject(responseData);
               if (!ProductComponentUtil.isValidProduct(productId)) {
                  errorData.put("STATUS_MESSAGE", "ads.restapi.error.reports.invalid_product_details");
               }

               request.setAttribute("errorData", errorData);
            } catch (JSONException var7) {
               if (hashChange != null) {
                  request.setAttribute("newRoute", hashChange);
               } else {
                  request.setAttribute("indexContent", responseData);
               }
            }
         } else if (responseData != null && responseData.trim().equals(new JSONObject().toString())) {
            request.setAttribute("errorData", new JSONObject(new RestAPIErrorHandlerImpl().getErrorProperties("00000003").toString()));
         } else if (hashChange != null) {
            request.setAttribute("newRoute", hashChange);
         } else {
            request.setAttribute("indexContent", responseData);
         }
      } catch (Exception var8) {
         this.logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return "reports";
   }

   public String saveReportsDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONArray reportsDetails = new JSONArray(request.getParameter("reportDetails"));
         CommonUtil.setResponseText(response, ReportsHandler.saveReportsDetails(loginId, reportsDetails).toString());
      } catch (Exception var5) {
         this.logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public String updateCustomView(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONObject customViewDetails = new JSONObject(request.getParameter("customViewDetails"));
         CommonUtil.setResponseText(response, ReportsHandler.updateCustomView(loginId, customViewDetails));
      } catch (Exception var5) {
         this.logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public String getProductsList(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray productsArray = new JSONArray(ReportsHandler.reportProducts);
         JSONObject productsStatus = ReportsHandler.getProductsStatus(productsArray, false);
         JSONArray reportsEnabledProducts = productsStatus.getJSONArray("REPORTS_ENABLED_PRODUCTS");
         CommonUtil.setResponseText(response, reportsEnabledProducts.toString());
      } catch (Exception var6) {
         this.logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return null;
   }

   public String getCategoriesList(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         CommonUtil.setResponseText(response, ReportsHandler.getSubCategoryDetails(loginId).toString());
      } catch (Exception var4) {
         this.logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public String addReportsToCustomView(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         JSONArray reportsDetails = new JSONArray(request.getParameter("reportDetails"));
         Long tabId = Long.parseLong(request.getParameter("TAB_ID"));
         String categoryName = request.getParameter("CATEGORY_NAME").trim();
         Long categoryId = Long.parseLong(request.getParameter("CATEGORY_ID").trim());
         if (ReportsHandler.isCategoryPresent(tabId, categoryId)) {
            categoryId = Long.parseLong(request.getParameter("CATEGORY_ID").trim());
         } else {
            JSONObject catDetails = new JSONObject();
            catDetails.put("TAB_ID", tabId);
            catDetails.put("CATEGORY_NAME", categoryName);
            catDetails.put("PARENT_CATEGORY_ID", (Long)null);
            categoryId = ReportsHandler.addCategoryToDB(catDetails, tabId, null, categoryName);
         }

         CommonUtil.setResponseText(response, ReportsHandler.saveCustomReportsDetails(reportsDetails, categoryId, tabId).toString());
      } catch (Exception var9) {
         this.logger.log(Level.SEVERE, "Exception in addReportsToCustomView", (Throwable)var9);
      }

      return null;
   }

   public String addCategory(HttpServletRequest request, HttpServletResponse response) {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long tabId = Long.parseLong(request.getParameter("TAB_ID"));

      try {
         JSONObject customViewDetails = new JSONObject();
         customViewDetails.put("TAB_ID", tabId);
         customViewDetails.put("CATEGORY_NAME", request.getParameter("CATEGORY_NAME"));
         customViewDetails.put("PARENT_CATEGORY_ID", (Long)null);
         long categoryId = ReportsHandler.addCategoryToDB(customViewDetails, tabId, null, request.getParameter("CATEGORY_NAME"));
         CommonUtil.setResponseText(response, String.valueOf(categoryId));
      } catch (Exception var8) {
         this.logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return null;
   }

   public String removeReport(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reportDetails = new JSONObject(request.getParameter("reportDetails"));
         ReportsHandler.removeReport(reportDetails);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Boolean showEmptyTab = true;
         JSONArray dataDetails = new JSONArray();
         dataDetails = ReportsHandler.getCustomTabDetails(loginId, reportDetails.getLong("TAB_ID"), dataDetails, showEmptyTab);
         CommonUtil.setResponseText(response, dataDetails.toString());
      } catch (Exception var7) {
         this.logger.log(Level.SEVERE, var7.getMessage());
      }

      return null;
   }

   public String removeCategory(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray dataDetails = new JSONArray();
         long categoryId = Long.valueOf(request.getParameter("CATEGORY_ID"));
         long tabId = Long.valueOf(request.getParameter("TAB_ID"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         ReportsHandler.removeCategory(categoryId, tabId);
         Boolean showEmptyTab = true;
         dataDetails = ReportsHandler.getCustomTabDetails(loginId, tabId, dataDetails, showEmptyTab);
         CommonUtil.setResponseText(response, dataDetails.toString());
      } catch (Exception var10) {
         this.logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return null;
   }

   public String removeCustomTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         long tabId = Long.valueOf(request.getParameter("TAB_ID"));
         ReportsHandler.removeCustomTab(tabId);
         CommonUtil.setResponseText(response, rb.getString("ads.reports.alert.delete_message"));
      } catch (Exception var6) {
         this.logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return null;
   }

   public String getReportsForCustomization(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         long productId = Long.valueOf(request.getParameter("PRODUCT_ID"));
         long tabId = Long.valueOf(request.getParameter("TAB_ID"));
         CommonUtil.setResponseText(
            response, ReportsHandler.getReportsForCustomization(loginId, productId, tabId, I18NUtil.getLocale(request).toString()).toString()
         );
      } catch (Exception var8) {
         this.logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return null;
   }

   public String setTabsOrder(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray tabDetails = new JSONArray(request.getParameter("tabDetails"));
         ReportsHandler.setTabsOrder(tabDetails);
      } catch (Exception var4) {
         this.logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return null;
   }
}
