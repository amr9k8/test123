package com.manageengine.ads.fw.onpremise.compliance;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceAnalyzerHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceDataFetcher;
import com.manageengine.ads.fw.common.compliance.export.handler.ComplianceExportData;
import com.manageengine.ads.fw.common.compliance.reporter.adapter.ComplianceAdapter;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceCriteriaHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.metrack.METrackerAdapter;
import com.manageengine.ads.fw.common.metrack.METrackerUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.ComplianceAnalyzerUtil;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.handler.ComplianceDataHandler;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.ruleAnalyzer.DocumentBasedRuleAnalyzer;
import com.manageengine.ads.fw.onpremise.compliance.schedule.ComplianceAnalyzerScheduleTask;
import com.manageengine.ads.fw.onpremise.compliance.schedule.ComplianceScheduleHandler;
import com.manageengine.ads.fw.onpremise.export.ExportHistory;
import com.manageengine.ads.fw.onpremise.export.ExportStatusUpdater;
import com.manageengine.ads.fw.onpremise.export.schedule.ExportScheduleUtil;
import com.manageengine.ads.fw.onpremise.file.OnPremFileImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.CalendarScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductComponentUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.fw.version.VersionManager;
import com.zoho.security.api.wrapper.ZipFileWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipOutputStream;
import net.lingala.zip4j.ZipFile;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class OnPremComplianceImpl implements ComplianceAdapter {
   private static HashMap<Long, List<String>> productVsSupportedAPIS = new HashMap<>();
   private static final Logger LOGGER = Logger.getLogger(OnPremComplianceImpl.class.getName());
   private final long waitInterval = Long.parseLong(ObjectFactory.getServiceProperty("export.wait_interval", String.valueOf(3600000L)));
   private final long sleepInterval = Long.parseLong(ObjectFactory.getServiceProperty("export.sleep_interval", String.valueOf(5000L)));
   private final int connectionReadTimeout = 50000;

   @Override
   public boolean isProductActivated(Long productId) {
      return JumpToHandler.isProductActivated(productId);
   }

   @Override
   public boolean isOperationAuthorized(Object object, String action, ResponseBuilder responseBuilder, long userId) {
      boolean isAuthorized = false;
      switch (action) {
         case "LOAD_ADD_COMPLIANCE":
         case "CREATE_COMPLIANCE":
         case "saveViewFields":
         case "getExportReportList":
            isAuthorized = true;
            break;
         case "ENABLE_OR_DISABLE":
         case "EDIT_COMPLIANCE":
         case "UPDATE_COMPLIANCE":
         case "DELETE_COMPLIANCE":
            try {
               if (!UserHandler.isAdmin(userId)) {
                  JSONObject json = (JSONObject)object;
                  Long layout_id = json.getJSONObject("REQUIRED_DATA").getLong("LAYOUT_ID");
                  Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layout_id, 0);
                  criteria = criteria.and(new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0));
                  DataObject dataObject = CommonUtil.getPersistence().get("ADSLayout", criteria);
                  if (!dataObject.isEmpty()) {
                     isAuthorized = true;
                  }
               } else {
                  isAuthorized = true;
               }
            } catch (DataAccessException var18) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var18);
            } catch (Exception var19) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var19);
            }
            break;
         case "addUpdateSchedule":
         case "editSchedule":
            try {
               if (!UserHandler.isAdmin(userId)) {
                  JSONObject json = (JSONObject)object;
                  if (json.getJSONObject("SCHEDULE_REQUEST_PARAMS").has("EXPORT_ID")) {
                     long Export_id = json.getJSONObject("SCHEDULE_REQUEST_PARAMS").getLong("EXPORT_ID");
                     Criteria criteria = new Criteria(new Column("ExportScheduleConfigurations", "EXPORT_ID"), Export_id, 0)
                        .and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
                     DataObject dataObject = CommonUtil.getPersistence().get("ExportScheduleConfigurations", criteria);
                     if (!dataObject.isEmpty()) {
                        isAuthorized = true;
                     }
                  } else {
                     isAuthorized = true;
                  }
               } else {
                  isAuthorized = true;
               }
            } catch (DataAccessException var16) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var16);
            } catch (Exception var17) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var17);
            }
            break;
         case "enableOrDisableSchedule":
         case "deleteSchedule":
            try {
               JSONObject json = (JSONObject)object;
               isAuthorized = ExportScheduleUtil.isActionAllowed(json.getJSONObject("SCHEDULE_REQUEST_PARAMS").getJSONArray("EXPORT_IDS"), userId);
            } catch (Exception var15) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var15);
            }
            break;
         case "VIEW_RISK_POSTURE":
            try {
               if (UserHandler.isAdmin(userId)) {
                  isAuthorized = true;
               }
            } catch (Exception var14) {
               LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var14);
            }
      }

      return isAuthorized;
   }

   @Override
   public void addOrUpdateSchedule(Long userId, JSONObject reqJSONObject, Locale locale, ResponseBuilder responseBuilder) throws BaseStatusCode {
      ComplianceScheduleHandler.addOrUpdateSchedule(userId, reqJSONObject, locale, responseBuilder);
   }

   @Override
   public void deleteSchedule(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode {
      ComplianceScheduleHandler.deleteSchedule(userId, reqJSONObject, responseBuilder);
   }

   @Override
   public void deleteScheduleOnComplianceDelete(Long policyID) {
      ComplianceScheduleHandler.deleteScheduleOnComplianceDelete(policyID);
   }

   @Override
   public void getScheduleInfo(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode {
      ComplianceScheduleHandler.getScheduleInfo(userId, reqJSONObject, responseBuilder);
   }

   @Override
   public void enableDisableSchedule(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode, JSONException {
      if (ExportScheduleUtil.isActionAllowed(reqJSONObject.getJSONObject("SCHEDULE_REQUEST_PARAMS").getJSONArray("EXPORT_IDS"), userId)) {
         ComplianceScheduleHandler.enableDisableSchedule(userId, reqJSONObject, responseBuilder);
         LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Mail Send Completed");
      } else {
         throw BaseStatusCode.getBaseStatusCode(7426);
      }
   }

   @Override
   public boolean getComponentAvailability(
      HashMap<String, HashSet<Long>> productIdsInTabMap, ArrayList<Long> runningProductList, JSONObject responseJSON, Locale locale
   ) throws JSONException {
      HashSet<Long> productIdsForReport = productIdsInTabMap.get("productIdsForReport");
      HashSet<Long> productIdsForAnalysis = productIdsInTabMap.get("productIdsForAnalysis");
      HashSet<Long> productIdsInTab = new HashSet<>(productIdsForReport);
      productIdsInTab.addAll(productIdsForAnalysis);
      if (productIdsInTab.size() == 1 && CommonUtil.isSameProduct(productIdsInTab.iterator().next())) {
         ComplianceUtils.setDeviceNotAvailableMessage(responseJSON);
         return true;
      } else {
         boolean showReportGroupList = true;
         HashSet<Long> notIntegratedProductsInTab = new HashSet<>();
         HashSet<Long> notRunningProductsInTab = new HashSet<>();
         HashSet<Long> unSupportedVersionProductsInTab = new HashSet<>();
         HashSet<Long> inValidComponentsInTab = new HashSet<>();
         HashSet<Long> unAuthorizedProductsInTab = new HashSet<>();
         JSONObject deviceNotAvailable = new JSONObject();

         for (Long productId : productIdsInTab) {
            try {
               if (CommonUtil.isSameProduct(productId) || ComplianceUtils.isProductIntegrated(productId) && ComplianceHandler.isProductActivated(productId)) {
                  String overwriteCriteria = null;

                  try {
                     if (this.hasChildComponents(productId)) {
                        JSONObject reportCriteria = ComplianceUtils.getReportCriteria(productId, new JSONObject().put("GET_CRITERIA", true), true);
                        if (reportCriteria.has("OVERWRITE_CRITERIA")) {
                           overwriteCriteria = String.valueOf(reportCriteria.get("CRITERIA_NAME"));
                        }
                     }
                  } catch (Exception var26) {
                     LOGGER.log(Level.SEVERE, "Exception getting overwrite criteria from product. Exception : ", (Throwable)var26);
                  }

                  boolean isSupportedVersion = this.isFeatureSupportedByProduct(productId, true, responseJSON.optBoolean("IS_SECURITY_POSTURE", false));
                  boolean isValidComponent = ProductComponentUtil.isValidProduct(productId);
                  deviceNotAvailable.put("availability", false);
                  if (!runningProductList.contains(productId)) {
                     notRunningProductsInTab.add(productId);
                  } else if (!ComplianceUtils.isUserAvailableInProduct(productId)) {
                     unAuthorizedProductsInTab.add(productId);
                  } else if (!isValidComponent) {
                     inValidComponentsInTab.add(productId);
                  } else if (!isSupportedVersion) {
                     unSupportedVersionProductsInTab.add(productId);
                  } else if (!CommonUtil.isSameProduct(productId)) {
                     deviceNotAvailable.put("url", CommonUtil.getProductURL(productId));
                     deviceNotAvailable.put(
                        "displayText",
                        "ads.compliance.source_not_available."
                           + (overwriteCriteria == null ? ComplianceUtils.getCriteriaName(responseJSON) : overwriteCriteria)
                     );
                  } else {
                     deviceNotAvailable.put("url", ComplianceHandler.getProductURL(productId));
                     String criteriaName = overwriteCriteria == null ? ComplianceUtils.getCriteriaName(responseJSON) : overwriteCriteria;
                     deviceNotAvailable.put("displayText", "ads.compliance.source_not_available." + criteriaName);
                  }

                  responseJSON.put("deviceNotAvailable", deviceNotAvailable);
               } else {
                  notIntegratedProductsInTab.add(productId);
               }
            } catch (Exception var27) {
               LOGGER.log(Level.SEVERE, "Exception in getComponentAvailability", (Throwable)var27);
            }
         }

         if (!notIntegratedProductsInTab.isEmpty()) {
            JSONObject multipleComponentJSON = new JSONObject();
            JSONArray productsArray = new JSONArray();

            for (Long productId : notIntegratedProductsInTab) {
               JSONObject productJSON = new JSONObject();
               String tagName = CommonUtil.getProductTagName(productId);
               String displayName = CommonUtil.getProductDisplayName(productId);
               productJSON.put("TAG_NAME", tagName);
               productJSON.put("DISPLAY_NAME", displayName);
               productJSON.put("IS_INTEGRATED", false);
               productJSON.put("ICON_STYLE", CommonUtil.getProductIconStyle(productId));

               try {
                  if (JumpToHandler.isProductActivated(productId)) {
                     try {
                        ADSResourceBundle rb = I18N.getInstance().getBundle();
                        productJSON.put("DOWNLOAD_URL", rb.getString(CommonUtil.getDownloadUrl(tagName)));
                        productJSON.put("IS_ACTIVATED", true);
                     } catch (Exception var24) {
                        LOGGER.log(Level.SEVERE, "Exception in getComponentAvailability", (Throwable)var24);
                     }
                  } else {
                     String productName = CommonUtil.getProductName(productId.toString());
                     String activationUrl = CommonUtil.getProductParamValue("ACTIVATION_PROMOTION_URL");
                     if (activationUrl != null) {
                        activationUrl = activationUrl + productName;
                     } else {
                        activationUrl = "/Promotion.do?mTCall=unspecified&pName=" + displayName;
                     }

                     productJSON.put("TRY_NOW_URL", activationUrl);
                     productJSON.put("IS_ACTIVATED", false);
                  }
               } catch (Exception var25) {
                  LOGGER.log(Level.SEVERE, "Exception in getComponentAvailability", (Throwable)var25);
               }

               productsArray.put(productJSON);
            }

            multipleComponentJSON.put("products", productsArray);
            responseJSON.put("componentNotAvailable", multipleComponentJSON);
         }

         int totalInvalidProductsCount = notIntegratedProductsInTab.size()
            + notRunningProductsInTab.size()
            + unAuthorizedProductsInTab.size()
            + unSupportedVersionProductsInTab.size()
            + inValidComponentsInTab.size();
         int[] invalidProductsCount = this.getTotalInvalidProductsCount(
            notIntegratedProductsInTab,
            notRunningProductsInTab,
            unAuthorizedProductsInTab,
            unSupportedVersionProductsInTab,
            inValidComponentsInTab,
            productIdsForReport,
            productIdsForAnalysis
         );
         if (!productIdsForReport.isEmpty() && productIdsForReport.size() == notIntegratedProductsInTab.size()) {
            showReportGroupList = false;
         } else if (totalInvalidProductsCount != 0
            && (!(showReportGroupList = productIdsForReport.size() != invalidProductsCount[0]) || productIdsForAnalysis.size() == invalidProductsCount[1])) {
            StringBuilder productNames = new StringBuilder();
            StringBuilder errorMessage = new StringBuilder();
            if (!notRunningProductsInTab.isEmpty()) {
               for (Long productId : notRunningProductsInTab) {
                  if (productNames.length() != 0) {
                     productNames.append(" & ");
                  }

                  productNames.append(CommonUtil.getProductDisplayName(productId));
               }

               errorMessage.append(productNames + " " + ComplianceUtils.getMessage(locale, "ads.compliance.manage.product_should_be_running"));
               productNames.setLength(0);
            }

            if (!unAuthorizedProductsInTab.isEmpty()) {
               for (Long productId : unAuthorizedProductsInTab) {
                  if (productNames.length() != 0) {
                     productNames.append(" & ");
                  }

                  productNames.append(CommonUtil.getProductDisplayName(productId));
               }

               errorMessage.append(ComplianceUtils.getMessage(locale, "ads.common.error.user_not_found_for_products", productNames.toString()));
               productNames.setLength(0);
            }

            if (!inValidComponentsInTab.isEmpty()) {
               for (Long productId : inValidComponentsInTab) {
                  if (productNames.length() != 0) {
                     productNames.append(" & ");
                  }

                  productNames.append(CommonUtil.getProductDisplayName(productId));
               }

               errorMessage.append(
                  ComplianceUtils.getMessage(locale, "ads.admin.integration_settings.message.invalid_product_details", productNames.toString())
               );
               productNames.setLength(0);
            }

            if (!unSupportedVersionProductsInTab.isEmpty()) {
               for (Long productId : unSupportedVersionProductsInTab) {
                  if (productNames.length() != 0) {
                     productNames.append(" & ");
                  }

                  productNames.append(CommonUtil.getProductDisplayName(productId));
               }

               errorMessage.append(ComplianceUtils.getMessage(locale, "ads.compliance.product_version_unsupported", productNames.toString()));
               productNames.setLength(0);
            }

            if (!errorMessage.toString().isEmpty()) {
               deviceNotAvailable.put("displayText", errorMessage);
               responseJSON.put("deviceNotAvailable", deviceNotAvailable);
            }
         }

         if (notIntegratedProductsInTab.size() == productIdsForReport.size()) {
            responseJSON.put("removeNotAvailableMessage", true);
         }

         return showReportGroupList;
      }
   }

   private int[] getTotalInvalidProductsCount(
      HashSet<Long> notIntegratedProductsInTab,
      HashSet<Long> notRunningProductsInTab,
      HashSet<Long> unAuthorizedProductsInTab,
      HashSet<Long> unSupportedVersionProductsInTab,
      HashSet<Long> inValidComponentsInTab,
      HashSet<Long> productIdsForReport,
      HashSet<Long> productIdsForAnalysis
   ) {
      HashSet<Long> totalInvalidProducts = new HashSet<>(notIntegratedProductsInTab);
      totalInvalidProducts.addAll(notRunningProductsInTab);
      totalInvalidProducts.addAll(unAuthorizedProductsInTab);
      totalInvalidProducts.addAll(unSupportedVersionProductsInTab);
      totalInvalidProducts.addAll(inValidComponentsInTab);
      int[] invalidProducts = new int[2];

      for (Long productId : totalInvalidProducts) {
         invalidProducts[0] += productIdsForReport.contains(productId) ? 1 : 0;
         invalidProducts[1] += productIdsForAnalysis.contains(productId) ? 1 : 0;
      }

      return invalidProducts;
   }

   @Override
   public void percentageAnalysis(final long complianceId, final boolean isCustomCompliance, final boolean isRunNowTriggered) {
      new Thread(new Runnable() {
         @Override
         public void run() {
            try {
               ComplianceAnalyzerUtil.setUserCredentials();
               if (!isRunNowTriggered) {
                  ComplianceSchedulerUtil.initiateAnalysisSchedules(complianceId, isCustomCompliance, null);
               }

               ComplianceSchedulerUtil.waitTillAnalysisCompletes(complianceId, isCustomCompliance);
               OnPremComplianceImpl.this.analyzerPercentageCalculation(complianceId, isCustomCompliance);
            } catch (Exception var2) {
               OnPremComplianceImpl.LOGGER.log(Level.SEVERE, "Exception at calculating Analysis Percentage", (Throwable)var2);
            }
         }
      }).start();
   }

   @Override
   public boolean analyzerPercentageCalculation(long complianceId, boolean isCustomCompliance) {
      boolean isExceptionThrown = false;

      try {
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         ComplianceData complianceData = new ComplianceData(complianceId, isCustomCompliance);
         complianceData.setSourceFilterAvailable(false);
         JSONArray actResults = ComplianceAnalyzerHandler.getComplianceAnalyzerActResults(
            complianceData, responseBuilder, resourceBundle, true, !complianceData.isSecurityPosturePolicy(), false
         );
         if (!complianceData.isSecurityPosturePolicy()) {
            ComplianceAnalyzerHandler.calculatePercentage(actResults, complianceId);
         } else {
            ComplianceAnalyzerHandler.calculatePercentage(
               actResults,
               complianceId,
               complianceData.getSelectedElements().optJSONObject(0, new JSONObject()).optJSONArray("SELECTED_ELEMENTS", new JSONArray())
            );
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception at calculating Analysis Percentage", (Throwable)var9);
         isExceptionThrown = true;
      }

      return isExceptionThrown;
   }

   @Override
   public boolean isProductRunning(Long productId) {
      return JumpToHandler.isProductRunning(productId);
   }

   @Override
   public JSONObject getCategoryCriteria(Long userId, JSONObject reqJSON, Locale locale) throws Exception {
      JSONObject criteriaJSON = null;
      boolean isAnalysisSupported = reqJSON.optBoolean("IS_ANALYSIS_SUPPORTED");
      boolean isSecurityPosture = reqJSON.optBoolean("IS_SECURITY_POSTURE");
      boolean isExportRequest = reqJSON.optBoolean("IS_EXPORT_REQUEST", false);
      Long productID = reqJSON.optLong("PRODUCT_ID", 0L);
      ArrayList<Long> integratedProductList = new ArrayList<>();
      ArrayList<Long> notIntegratedProductList = new ArrayList<>();
      ArrayList<Long> notRunningProductList = new ArrayList<>();
      ArrayList<Long> unSupportedProductList = new ArrayList<>();
      ArrayList<Long> notRunningChildProductComponentList = new ArrayList<>();
      ArrayList<Long> productIdList = null;
      ArrayList<Long> unAuthorizedProductList = new ArrayList<>();
      boolean isComponentNotAvailable = true;
      if (productID == 0L) {
         Criteria criteria = null;
         if (reqJSON.has("TAB_ID")) {
            Long tabId = reqJSON.optLong("TAB_ID", 0L);
            criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
         } else if (reqJSON.has("REPORT_ID")) {
            Long reportId = reqJSON.optLong("REPORT_ID", 0L);
            criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0);
         }

         HashMap<String, HashSet<Long>> productIdsInTabMap = ComplianceUtils.getProductIdsInTab(criteria, isAnalysisSupported);
         productIdList = new ArrayList<>(productIdsInTabMap.get(isAnalysisSupported ? "productIdsForAnalysis" : "productIdsForReport"));
         ArrayList availableElementIdList = new ArrayList();

         for (Long productId : productIdList) {
            productID = productId;
            if (productId != 0L) {
               boolean isProductIntegrated = CommonUtil.isSameProduct(productId)
                  || ComplianceUtils.isProductIntegrated(productId) && ComplianceHandler.isProductActivated(productId);
               boolean isProductRunning = ComplianceUtils.isProductRunning(productId);
               boolean hasChildProdComp = ProductComponentUtil.getChildProductsCount(productId) > 0L;
               boolean isChildProdCompRunning = false;
               if (hasChildProdComp && isProductRunning) {
                  isChildProdCompRunning = this.isChildProdCompRunning(productId, reqJSON, reqJSON.optLong("SELECTED_COMPONENT", -1L));
               }

               if (isProductIntegrated) {
                  integratedProductList.add(productId);
               }

               if (!isProductIntegrated) {
                  notIntegratedProductList.add(productId);
               } else if (!isProductRunning) {
                  notRunningProductList.add(productId);
               } else if (hasChildProdComp && !isChildProdCompRunning) {
                  notRunningChildProductComponentList.add(productId);
               } else if (!ComplianceUtils.isUserAvailableInProduct(productId)) {
                  unAuthorizedProductList.add(productId);
               } else if (!this.isFeatureSupportedByProduct(productId, !isAnalysisSupported, isSecurityPosture)) {
                  unSupportedProductList.add(productId);
               } else {
                  isComponentNotAvailable = false;
                  JSONObject criteriaJSONForEachProduct = ComplianceUtils.getCategoryCriteriaForOverviewPage(productId, reqJSON);
                  if (criteriaJSON != null && criteriaJSON.length() > 0) {
                     if (criteriaJSONForEachProduct.has("GROUP_DATA")) {
                        try {
                           JSONArray groupArray = criteriaJSONForEachProduct.getJSONArray("GROUP_DATA");
                           if (groupArray.length() > 0) {
                              JSONObject groupObject = groupArray.getJSONObject(0);
                              JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

                              for (int j = 0; j < elementsArray.length(); j++) {
                                 JSONObject elementObject = elementsArray.getJSONObject(j);
                                 String elementId = elementObject.optString("ELEMENT_ID", null);
                                 if (availableElementIdList.contains(elementId)) {
                                    if (elementObject.has("ADDITIONAL_CRITERIA")) {
                                       JSONArray existingGroupArray = criteriaJSON.getJSONArray("GROUP_DATA");
                                       if (existingGroupArray.length() > 0) {
                                          JSONObject existingGroupObject = existingGroupArray.getJSONObject(0);
                                          JSONArray existingElementsArray = existingGroupObject.getJSONArray("ELEMENTS");

                                          for (int k = 0; k < existingElementsArray.length(); k++) {
                                             JSONObject existingElementObject = existingElementsArray.getJSONObject(k);
                                             String existingElementId = existingElementObject.optString("ELEMENT_ID", null);
                                             if (existingElementId.equalsIgnoreCase(elementId)) {
                                                existingElementObject.put("ADDITIONAL_CRITERIA", elementObject.get("ADDITIONAL_CRITERIA"));
                                                break;
                                             }
                                          }
                                       }
                                    }
                                 } else {
                                    JSONArray existingGroupArray = criteriaJSON.getJSONArray("GROUP_DATA");
                                    if (existingGroupArray.length() > 0) {
                                       JSONObject existingGroupObject = existingGroupArray.getJSONObject(0);
                                       JSONArray existingElementsArray = existingGroupObject.getJSONArray("ELEMENTS");
                                       existingElementsArray.put(elementObject);
                                    }

                                    availableElementIdList.add(elementId);
                                 }
                              }
                           }
                        } catch (JSONException var44) {
                           LOGGER.log(Level.SEVERE, "JSON Exception occurred in OnPremComplianceImpl.getCategoryCriteria method ", (Throwable)var44);
                        }
                     }
                  } else if (criteriaJSONForEachProduct != null && criteriaJSONForEachProduct.length() > 0) {
                     criteriaJSON = criteriaJSONForEachProduct;

                     try {
                        JSONArray groupArray = criteriaJSON.optJSONArray("GROUP_DATA");
                        if (groupArray != null && groupArray.length() > 0) {
                           JSONObject groupObject = groupArray.getJSONObject(0);
                           JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

                           for (int jx = 0; jx < elementsArray.length(); jx++) {
                              JSONObject elementObject = elementsArray.getJSONObject(jx);
                              String elementId = elementObject.optString("ELEMENT_ID", null);
                              if (!availableElementIdList.contains(elementId)) {
                                 availableElementIdList.add(elementId);
                              }
                           }
                        }
                     } catch (JSONException var43) {
                        LOGGER.log(Level.SEVERE, "JSON Exception occurred in OnPremComplianceImpl.getCategoryCriteria method ", (Throwable)var43);
                     }
                  }
               }
            }
         }
      } else {
         boolean isProductIntegratedx = ComplianceUtils.isProductIntegrated(productID);
         if (!isProductIntegratedx) {
            notIntegratedProductList.add(productID);
         } else {
            criteriaJSON = ComplianceUtils.getCategoryCriteriaForOverviewPage(productID, reqJSON);
         }
      }

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject componentNotAvailableJSON = new JSONObject();
         if (criteriaJSON == null) {
            criteriaJSON = new JSONObject();
         }

         if (!notRunningChildProductComponentList.isEmpty()) {
            JSONObject deviceNotAvailable = new JSONObject();
            deviceNotAvailable.put("availability", false);
            if (isExportRequest) {
               deviceNotAvailable.put("PRODUCT_ID", notRunningChildProductComponentList.get(0));
            }

            deviceNotAvailable.put("customUrl", this.getProductURL(notRunningChildProductComponentList.get(0)));
            deviceNotAvailable.put("customAnchor", "ads.compliance.managed_server_settings");
            deviceNotAvailable.put("displayText", "ads.compliance.source_not_available.ms_down");
            criteriaJSON.put("deviceNotAvailable", deviceNotAvailable);
         } else if (!unSupportedProductList.isEmpty() && unSupportedProductList.size() == integratedProductList.size()) {
            JSONObject deviceNotAvailable = new JSONObject();
            StringBuffer productDisplayNames = new StringBuffer();
            JSONObject productVsStatusObject = new JSONObject();

            for (int i = 0; i < unSupportedProductList.size(); i++) {
               Long productIdx = unSupportedProductList.get(i);
               String productDisplayName = CommonUtil.getProductDisplayName(productIdx);
               productDisplayNames.append(productDisplayName);
               productVsStatusObject.put(
                  productIdx.toString(),
                  ComplianceUtils.getMessage(
                     locale,
                     ProductComponentUtil.isValidProduct(unSupportedProductList.get(0))
                        ? "ads.compliance.product_version_unsupported"
                        : "ads.admin.integration_settings.message.invalid_product_details",
                     productDisplayName
                  )
               );
               if (unSupportedProductList.size() != 0 && i + 1 != unSupportedProductList.size()) {
                  if (i + 2 == unSupportedProductList.size()) {
                     productDisplayNames.append(" & ");
                  } else {
                     productDisplayNames.append(" , ");
                  }
               }
            }

            if (isExportRequest) {
               deviceNotAvailable.put("PRODUCTS", productVsStatusObject);
            }

            deviceNotAvailable.put("availability", false);
            deviceNotAvailable.put(
               "displayText",
               ComplianceUtils.getMessage(
                  locale,
                  ProductComponentUtil.isValidProduct(unSupportedProductList.get(0))
                     ? "ads.compliance.product_version_unsupported"
                     : "ads.admin.integration_settings.message.invalid_product_details",
                  productDisplayNames.toString()
               )
            );
            criteriaJSON.put("deviceNotAvailable", deviceNotAvailable);
         } else {
            if (!notIntegratedProductList.isEmpty()) {
               componentNotAvailableJSON.put("componentNotAvailable", isComponentNotAvailable);
               componentNotAvailableJSON.put("multipleComponent", true);
               JSONObject multipleComponentJSON = new JSONObject();
               JSONArray productsArray = new JSONArray();

               for (Long productIdx : notIntegratedProductList) {
                  JSONObject productJSON = new JSONObject();
                  String tagName = CommonUtil.getProductTagName(productIdx);
                  String displayName = CommonUtil.getProductDisplayName(productIdx);
                  productJSON.put("TAG_NAME", tagName);
                  productJSON.put("DISPLAY_NAME", displayName);
                  productJSON.put("IS_INTEGRATED", false);
                  productJSON.put("ICON_STYLE", CommonUtil.getProductIconStyle(productIdx));

                  try {
                     if (JumpToHandler.isProductActivated(productIdx)) {
                        try {
                           productJSON.put("DOWNLOAD_URL", rb.getString(CommonUtil.getDownloadUrl(tagName)));
                           productJSON.put("IS_ACTIVATED", true);
                        } catch (Exception var40) {
                           LOGGER.log(Level.SEVERE, "Exception in getCategoryCriteria", (Throwable)var40);
                        }
                     } else {
                        String productName = CommonUtil.getProductName(productIdx.toString());
                        String activationUrl = CommonUtil.getProductParamValue("ACTIVATION_PROMOTION_URL");
                        if (activationUrl != null) {
                           activationUrl = activationUrl + productName;
                        } else {
                           activationUrl = "/Promotion.do?mTCall=unspecified&pName=" + displayName;
                        }

                        productJSON.put("TRY_NOW_URL", activationUrl);
                        productJSON.put("IS_ACTIVATED", false);
                     }
                  } catch (Exception var41) {
                     LOGGER.log(Level.SEVERE, "Exception in getCategoryCriteria", (Throwable)var41);
                  }

                  productsArray.put(productJSON);
               }

               multipleComponentJSON.put("products", productsArray);
               componentNotAvailableJSON.put("multiple", multipleComponentJSON);
            }

            if (notIntegratedProductList.size() < productIdList.size()) {
               JSONArray groupArrayFromDB = criteriaJSON.optJSONArray("GROUP_DATA");
               ComplianceCriteriaHandler criteriaHandler = ComplianceCriteriaHandler.getInstance();
               JSONObject reportCriteriaFromDB = criteriaHandler.getReportCriteria(reqJSON);
               boolean isReportCriteriaNull = reportCriteriaFromDB.has("CRITERIA_NAME") && reportCriteriaFromDB.get("CRITERIA_NAME").equals(null);
               boolean hasChildNode = false;

               try {
                  hasChildNode = this.hasChildComponents(productID);
               } catch (Exception var39) {
                  LOGGER.log(Level.SEVERE, "Exception while checking product is distributed or not ", (Throwable)var39);
               }

               if (isReportCriteriaNull || (groupArrayFromDB == null || groupArrayFromDB.length() != 0) && groupArrayFromDB != null) {
                  if (hasChildNode
                     && reportCriteriaFromDB.has("SELECTED_ELEMENTS")
                     && !reportCriteriaFromDB.getJSONArray("SELECTED_ELEMENTS").toString().contains(reqJSON.get("SELECTED_COMPONENT").toString())) {
                     JSONObject deviceNotAvailable = new JSONObject();
                     deviceNotAvailable.put("availability", false);
                     deviceNotAvailable.put("url", "true");
                     deviceNotAvailable.put("displayText", "ads.compliance.source_not_available.ms_not_available");
                     if (isExportRequest) {
                        deviceNotAvailable.put("PRODUCT_ID", productID);
                     }

                     criteriaJSON.put("deviceNotAvailable", deviceNotAvailable);
                  } else {
                     JSONObject deviceNotAvailable = new JSONObject();
                     deviceNotAvailable.put("availability", true);
                     criteriaJSON.put("deviceNotAvailable", deviceNotAvailable);
                     if (isExportRequest) {
                        deviceNotAvailable.put("PRODUCT_ID", productID);
                     }
                  }
               } else {
                  String tagName = CommonUtil.getProductTagName(productID);
                  JSONObject deviceNotAvailable = new JSONObject();
                  if (isExportRequest) {
                     deviceNotAvailable.put("PRODUCT_ID", productID);
                  }

                  String criteriaName = ComplianceUtils.getCriteriaName(reqJSON);
                  JSONObject reportCriteria = new JSONObject();
                  if (hasChildNode) {
                     JSONObject requestJSON = new JSONObject();
                     requestJSON.put("GET_CRITERIA", true);
                     if (isAnalysisSupported) {
                        requestJSON.put("IS_ANALYSIS_SUPPORTED", true);
                     }

                     reportCriteria = ComplianceUtils.getReportCriteria(productID, requestJSON, true);
                     if (reportCriteria.has("OVERWRITE_CRITERIA")) {
                        criteriaName = String.valueOf(reportCriteria.get("CRITERIA_NAME"));
                     }
                  }

                  deviceNotAvailable.put("availability", false);
                  if (reportCriteria.has("CUSTOM_MESSAGE")) {
                     deviceNotAvailable.put("displayText", reportCriteria.get("CUSTOM_MESSAGE"));
                  } else if (criteriaName != null) {
                     deviceNotAvailable.put("displayText", "ads.compliance.source_not_available." + criteriaName);
                  } else {
                     deviceNotAvailable.put("displayText", "ads.compliance.source_not_available." + tagName);
                  }

                  if (reqJSON.has("LAYOUT_ID")
                     && ComplianceUtils.isUserAccessAllowed(userId, Long.parseLong(reqJSON.get("LAYOUT_ID").toString()))
                     && !reportCriteria.has("CUSTOM_MESSAGE")) {
                     deviceNotAvailable.put("url", "true");
                  }

                  criteriaJSON.put("deviceNotAvailable", deviceNotAvailable);
               }

               if (!notRunningProductList.isEmpty() && notRunningProductList.size() == integratedProductList.size()) {
                  JSONObject deviceNotAvailablex = new JSONObject();
                  StringBuilder productNames = new StringBuilder();
                  JSONObject productVsStatusObject = new JSONObject();

                  for (Long productIdx : notRunningProductList) {
                     if (productNames.length() != 0) {
                        productNames.append(" & ");
                     }

                     String productDisplayName = CommonUtil.getProductDisplayName(productIdx);
                     productNames.append(productDisplayName);
                     productVsStatusObject.put(
                        productIdx.toString(), productDisplayName + " " + ComplianceUtils.getMessage(locale, "ads.compliance.report.product_should_be_running")
                     );
                  }

                  if (isExportRequest) {
                     deviceNotAvailablex.put("PRODUCTS", productVsStatusObject);
                  }

                  deviceNotAvailablex.put(
                     "displayText", productNames + " " + ComplianceUtils.getMessage(locale, "ads.compliance.report.product_should_be_running")
                  );
                  criteriaJSON.put("deviceNotAvailable", deviceNotAvailablex);
               } else if (!unAuthorizedProductList.isEmpty() && unAuthorizedProductList.size() == integratedProductList.size()) {
                  JSONObject deviceNotAvailablex = new JSONObject();
                  StringBuilder productNames = new StringBuilder();
                  deviceNotAvailablex.put("availability", false);
                  deviceNotAvailablex.put("permissionNotAvailable", true);
                  JSONObject productVsStatusObject = new JSONObject();

                  for (Long productIdx : unAuthorizedProductList) {
                     if (productNames.length() != 0) {
                        productNames.append(" & ");
                     }

                     String productDisplayName = CommonUtil.getProductDisplayName(productIdx);
                     productNames.append(productDisplayName);
                     productVsStatusObject.put(
                        productIdx.toString(), ComplianceUtils.getMessage(locale, "ads.common.error.user_not_found_for_products", productDisplayName)
                     );
                  }

                  if (isExportRequest) {
                     deviceNotAvailablex.put("PRODUCTS", productVsStatusObject);
                  }

                  deviceNotAvailablex.put(
                     "displayText", ComplianceUtils.getMessage(locale, "ads.common.error.user_not_found_for_products", productNames.toString())
                  );
                  criteriaJSON.put("deviceNotAvailable", deviceNotAvailablex);
               } else if (!notRunningProductList.isEmpty()
                  && !unAuthorizedProductList.isEmpty()
                  && unAuthorizedProductList.size() + notRunningProductList.size() == integratedProductList.size()) {
                  JSONObject deviceNotAvailablex = new JSONObject();
                  StringBuilder productNames = new StringBuilder();
                  StringBuilder errorMessage = new StringBuilder();

                  for (Long productIdx : notRunningProductList) {
                     if (productNames.length() != 0) {
                        productNames.append(" & ");
                     }

                     productNames.append(CommonUtil.getProductDisplayName(productIdx));
                  }

                  errorMessage.append(productNames + " " + ComplianceUtils.getMessage(locale, "ads.compliance.report.product_should_be_running") + "<br><br>");
                  productNames.setLength(0);

                  for (Long productIdx : unAuthorizedProductList) {
                     if (productNames.length() != 0) {
                        productNames.append(" & ");
                     }

                     productNames.append(CommonUtil.getProductDisplayName(productIdx));
                  }

                  errorMessage.append(ComplianceUtils.getMessage(locale, "ads.common.error.user_not_found_for_products", productNames.toString()));
                  deviceNotAvailablex.put("displayText", errorMessage);
                  deviceNotAvailablex.put("availability", false);
                  deviceNotAvailablex.put("permissionNotAvailable", true);
                  criteriaJSON.put("deviceNotAvailable", deviceNotAvailablex);
               }
            }
         }

         criteriaJSON.put("componentNotAvailable", componentNotAvailableJSON);
         reqJSON.put("REPORT_CRITERIA", criteriaJSON);
      } catch (Exception var42) {
         LOGGER.log(Level.SEVERE, "JSON Exception occurred in OnPremComplianceImpl.trackExportStatus method ", (Throwable)var42);
      }

      return criteriaJSON;
   }

   @Override
   public boolean isFeatureSupportedByProduct(Long productId, boolean isBaseCompliance, boolean isSecurityPosture) {
      List<String> apisToCheck = new ArrayList<>();
      List<String> supportedAPIs = new ArrayList<>();
      boolean isSupported = false;
      if (CommonUtil.isSameProduct(productId)) {
         return true;
      } else {
         if (isSecurityPosture) {
            apisToCheck.add("UPDATE_COMPLIANCE_SCHEDULE_HISTORY");
            apisToCheck.add("GET_COMPONENT_COMPLIANCE_ANALYZER_RESULTS");
         } else if (isBaseCompliance) {
            apisToCheck.add("GET_COMPLIANCE_DATA");
         }

         if (isSecurityPosture
            && Long.valueOf((String)VersionManager.getCachedProductVersion(productId).get("BUILD_NUMBER"))
               < CommonUtil.getSupportedVersion(productId, "SECURITY_POSTURE")) {
            return false;
         } else {
            if (productVsSupportedAPIS.containsKey(productId)) {
               supportedAPIs = productVsSupportedAPIS.get(productId);

               for (String apiToCheck : apisToCheck) {
                  if (supportedAPIs.contains(apiToCheck)) {
                     return true;
                  }
               }
            }

            try {
               for (String apiToCheckx : apisToCheck) {
                  try {
                     RestAPI restAPI = new RestAPI();
                     restAPI.execute(productId, apiToCheckx, new Properties());
                     String responseText = restAPI.getResponseText();
                     if (responseText != null && !responseText.contains("00000006") && restAPI.getResponseJSON() != null) {
                        supportedAPIs.add(apiToCheckx);
                        isSupported = true;
                        break;
                     }
                  } catch (Exception var11) {
                     if (!var11.getMessage().contains("00000006")) {
                        supportedAPIs.add(apiToCheckx);
                        isSupported = true;
                        break;
                     }
                  }
               }

               if (isSupported) {
                  List<String> supportedAPIList = new ArrayList<>();
                  if (productVsSupportedAPIS.containsKey(productId)) {
                     supportedAPIList = productVsSupportedAPIS.get(productId);
                  }

                  supportedAPIList.addAll(supportedAPIs);
                  productVsSupportedAPIS.put(productId, supportedAPIList);
               }
            } catch (Exception var12) {
               LOGGER.log(Level.SEVERE, "Exception at isFeatureSupportedByProduct", (Throwable)var12);
            }

            return isSupported;
         }
      }
   }

   @Override
   public void trackExportStatus(ComplianceExportData complianceExportData, ExportAdapter exportAdapter) throws Exception {
      long exportID = complianceExportData.getExportId();
      String exportBaseLocation = complianceExportData.getUserExportFolder() + complianceExportData.getExportFolder() + File.separator;
      ArrayList<File> filesToBeZipped = new ArrayList<>();
      JSONObject exportData = complianceExportData.getExportData();
      String exportedReportspath = null;
      Iterator<String> productIdsIterator = exportData.keys();
      List<String> productIdsList = new ArrayList<>();
      int exportedEntriesCount = 0;
      int currentExportedEntriesCount = 0;

      while (productIdsIterator.hasNext()) {
         productIdsList.add(productIdsIterator.next());
      }

      long completedCount = exportAdapter.getCompletedCount(exportID);
      long startTime = complianceExportData.getStartedTime();

      label425:
      while (productIdsList.size() > 0) {
         int i = 0;

         while (true) {
            while (true) {
               if (i >= productIdsList.size()) {
                  if (!complianceExportData.isSameProduct() && exportAdapter.getCompletedCount(exportID) != 0L) {
                     if (completedCount == exportAdapter.getCompletedCount(exportID)) {
                        if (startTime + this.waitInterval < System.currentTimeMillis()) {
                           LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Time Exceeds Wait Interval Marking Export as Stopped");
                           exportAdapter.updateExportStatus(exportID, "STOPPED");
                           return;
                        }
                     } else {
                        if (completedCount == exportAdapter.getTotalEntries(exportID) - 1L) {
                           break label425;
                        }

                        completedCount = exportAdapter.getCompletedCount(exportID);
                        startTime = System.currentTimeMillis();
                     }
                  } else if (startTime + this.waitInterval / 2L < System.currentTimeMillis()) {
                     exportAdapter.updateExportStatus(exportID, "STOPPED");
                     return;
                  }

                  try {
                     Thread.sleep(this.sleepInterval);
                  } catch (InterruptedException var60) {
                     LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.getComplianceData method ", (Throwable)var60);
                  }
                  continue label425;
               }

               String productIdString = productIdsList.get(i);
               if (productIdString == null || "0".equals(productIdString)) {
                  break;
               }

               JSONObject requestJSON = new JSONObject();
               Long productId = Long.parseLong(productIdString);
               Properties params = new Properties();
               String status = "failure";
               byte[] returnresponse = null;

               try {
                  requestJSON.put("EXPORT_OPERATION", "GET_STATUS");
                  requestJSON.put("EXPORT_ID", exportID);
                  requestJSON.put("IS_SCHEDULED", complianceExportData.isScheduled());
                  if (exportData.getJSONObject(productIdString).has("SELECTED_COMPONENT")) {
                     requestJSON.put("SELECTED_COMPONENT", exportData.getJSONObject(productIdString).getLong("SELECTED_COMPONENT"));
                  }

                  params.put("request", URLEncoder.encode(requestJSON.toString()));
                  params.put("includeHeaders", "true");
                  LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Waiting for Report to Complete Export :: Going to Track Report Status ");
                  JSONObject repsonseData = ComplianceHandler.getComplianceData(
                     productId, "COMPLIANCE_EXPORT", requestJSON, params, complianceExportData.getOutputStream()
                  );
                  LOGGER.log(
                     Level.FINE,
                     "OnPremComplianceImpl :: Waiting for Report to Complete Export :: Report Export Status - {0} :: Old Exported Entries - {1} :: New Exported Entries - {2} :: Waiting Time :: {3} Seconds",
                     new Object[]{
                        repsonseData.optString("EXPORT_STATUS".toLowerCase()),
                        exportedEntriesCount,
                        repsonseData.optInt("EXPORTED_COUNT"),
                        (System.currentTimeMillis() - complianceExportData.getStartedTime()) / 1000L
                     }
                  );
                  if (com.manageengine.ads.fw.common.util.CommonUtil.isSameProduct(productId)) {
                     status = repsonseData.optString("EXPORT_STATUS".toLowerCase(), "FAILED");
                     currentExportedEntriesCount = repsonseData.optInt("EXPORTED_COUNT", currentExportedEntriesCount);
                     if (currentExportedEntriesCount > exportedEntriesCount) {
                        complianceExportData.updateExportedEntries(currentExportedEntriesCount - exportedEntriesCount);
                        exportedEntriesCount = currentExportedEntriesCount;
                     }

                     LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Waiting for Report to Complete Export :: Updated Count :: Same Product");
                  } else {
                     File file = new File(exportBaseLocation + complianceExportData.getExportFileName());
                     if (!file.exists()) {
                        file.mkdirs();
                     }

                     returnresponse = (byte[])repsonseData.get("response");
                     JSONObject returnJSON = repsonseData.getJSONObject("header");
                     status = returnJSON != null ? returnJSON.optString("EXPORT_STATUS".toLowerCase(), "failed") : "failed";
                  }

                  if (status.equalsIgnoreCase("completed")) {
                     if (com.manageengine.ads.fw.common.util.CommonUtil.isSameProduct(productId)) {
                        complianceExportData.setOutputStream(null);
                        complianceExportData.setOutputStream((OutputStream)repsonseData.get("ZIP_OUTPUT_STREAM"));
                        LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Report Export Completed :: Same Product");
                        return;
                     }

                     productIdsList.remove(productIdString);
                     String filePath = complianceExportData.getExportFileName();
                     Path path = SecurityFileUtil.getPath(
                        exportBaseLocation
                           + filePath
                           + File.separator
                           + complianceExportData.getExportFileName()
                           + "_"
                           + CommonUtil.getProductName(productId)
                           + ".zip"
                     );
                     Files.write(path, returnresponse, StandardOpenOption.CREATE);
                     File file = path.toFile();
                     ZipFile zipFileEncryption = new ZipFile(file.getAbsolutePath());
                     if (file.exists() && zipFileEncryption.isValidZipFile() && !zipFileEncryption.isEncrypted()) {
                        ZipFileWrapper zipFile = new ZipFileWrapper(file);

                        try {
                           Enumeration<? extends ZSecZipEntry> entries = zipFile.entries();

                           while (entries.hasMoreElements()) {
                              ZSecZipEntry entry = entries.nextElement();
                              String fileName = entry.getName();
                              String exractedfile = exportBaseLocation + filePath + File.separator + fileName;

                              try (FileSystem zipfs = FileSystems.newFileSystem(path, null)) {
                                 Path externalFile = Paths.get(exractedfile);
                                 int count = 0;
                                 String actualName = null;

                                 for (String extension = null; externalFile.toFile().exists(); count++) {
                                    if (actualName == null && extension == null) {
                                       actualName = FilenameUtils.getBaseName(fileName);
                                       extension = FilenameUtils.getExtension(fileName);
                                    }

                                    exractedfile = exportBaseLocation + filePath + File.separator + actualName + "(" + count + ")." + extension;
                                    externalFile = Paths.get(exractedfile);
                                 }

                                 Path pathInZipfile = zipfs.getPath(fileName);
                                 Files.copy(pathInZipfile, externalFile, StandardCopyOption.REPLACE_EXISTING);
                                 filesToBeZipped.add(new File(exractedfile));
                              }
                           }
                        } catch (ZipException var64) {
                           LOGGER.log(Level.SEVERE, "Zip Exception occurred in OnPremComplianceImpl.getScheduleInfo method ", (Throwable)var64);
                        } finally {
                           zipFile.close();
                        }

                        complianceExportData.updateExportedEntries(1);
                     } else if (zipFileEncryption.isValidZipFile() && zipFileEncryption.isEncrypted()) {
                        filesToBeZipped.add(file);
                        complianceExportData.updateExportedEntries(1);
                     } else if (!zipFileEncryption.isValidZipFile()) {
                        complianceExportData.updateExportedEntries(1);
                     }
                  } else {
                     if (!status.equalsIgnoreCase("failed")) {
                        break;
                     }

                     LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Report Export returned failed");
                     productIdsList.remove(productIdString);
                     complianceExportData.updateExportedEntries(1);
                     if (complianceExportData.isSameProduct()) {
                        throw new Exception("FAILED");
                     }
                  }
               } catch (Exception var66) {
                  LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.trackExportStatus method ", (Throwable)var66);
                  productIdsList.remove(productIdString);
                  complianceExportData.updateExportedEntries(1);
                  exportAdapter.updateExportStatus(exportID, "FAILED");
                  if (!complianceExportData.isSameProduct()) {
                     break;
                  }

                  throw new Exception("FAILED");
               }
            }

            i++;
         }
      }

      if (completedCount == exportAdapter.getTotalEntries(exportID) - 1L) {
         if (!complianceExportData.isSameProduct()) {
            this.zipExportResult(complianceExportData, filesToBeZipped, exportAdapter);
         }
      }
   }

   @Override
   public void postExportProcess(ComplianceExportData complianceExportData) {
      try {
         String userExportFolder = complianceExportData.getUserExportFolder();
         String exportBaseLocation = userExportFolder + complianceExportData.getExportFolder();
         Path path = Paths.get(exportBaseLocation + complianceExportData.getExportFileName() + ".zip");
         if (Files.exists(path)) {
            FileSystem zipfs = FileSystems.newFileSystem(path, null);
            File overviewFile = SecurityFileUtil.getFile(userExportFolder + File.separator + complianceExportData.getOutFileName(), userExportFolder);
            Path externalFile = Paths.get(overviewFile.getAbsolutePath());
            Path pathInZipfile = zipfs.getPath(overviewFile.getName());
            Files.copy(externalFile, pathInZipfile, StandardCopyOption.REPLACE_EXISTING);
            zipfs.close();
            Path parent = externalFile.getParent();
            complianceExportData.setOutFileName(complianceExportData.getExportFolder() + complianceExportData.getExportFileName() + ".zip");
            Files.deleteIfExists(externalFile);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.FINE, "Exception occured while completing module Export", (Throwable)var10);
      }

      LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Mail Send Completed");
   }

   @Override
   public JSONObject getComplianceData(Long productId, String apiName, JSONObject requestJSON, Properties params, OutputStream outputStream) {
      if (!CommonUtil.isSameProduct(productId)) {
         RestAPI restAPI = new RestAPI();
         params.put("request", URLEncoder.encode(requestJSON.toString()));

         try {
            if (!apiName.equals("COMPLIANCE_EXPORT")) {
               restAPI.execute(productId, apiName, params);
               return restAPI.getResponseJSON();
            }

            JSONObject responseJson = new JSONObject();
            responseJson.put("response", restAPI.getConnectionData(productId, apiName, params));
            responseJson.put("header", restAPI.getResponseHeaders());
            return responseJson;
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception occured while getting compliance data : ", (Throwable)var8);
         }
      } else {
         ComplianceDataHandler complianceDatahandler = null;

         try {
            complianceDatahandler = (ComplianceDataHandler)ObjectFactory.getInstance().getImpl("COMPLIANCE_DATA_HANDLER_IMPL");
            if (complianceDatahandler != null) {
               if (apiName.equals("COMPLIANCE_EXPORT")) {
                  return complianceDatahandler.getExportData(requestJSON, outputStream);
               }

               if (apiName.equals("GET_COMPONENT_COMPLIANCE_ANALYZER_RESULTS")) {
                  return complianceDatahandler.getRuleAnalyzerData(requestJSON);
               }

               if (apiName.equals("RUN_COMPLIANCE_ANALYSIS")) {
                  return complianceDatahandler.runAnalysis(requestJSON);
               }

               if (!requestJSON.has("USER_ID")) {
                  requestJSON.put("USER_ID", UserHandler.getUserId());
               }

               return complianceDatahandler.getComplianceData(requestJSON);
            }

            return new ComplianceDataFetcher().getComplianceData(requestJSON);
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.trackExportStatus method ", (Throwable)var9);
         }
      }

      return null;
   }

   @Override
   public void postManagerProcess(JSONObject params) {
      this.createAnalysisSchedule(params);
   }

   @Override
   public void createAnalysisSchedule(JSONObject scheduleParams) {
      try {
         Long policyId = scheduleParams.getLong("POLICY_ID");
         if (DBUtil.getFirstRow(
               "FWComplianceAnalysisScheduleConfiguration",
               new Criteria(Column.getColumn("FWComplianceAnalysisScheduleConfiguration", "COMPLIANCE_POLICY_ID"), policyId, 0)
            )
            == null) {
            String layoutName = scheduleParams.getString("LAYOUT_NAME");
            layoutName = layoutName.substring(layoutName.lastIndexOf(".") + 1);
            JSONObject scheduleProps = new JSONObject();
            scheduleProps.put("SCHEDULE_NAME", "ComplianceAnalysisSchedule_" + layoutName);
            scheduleProps.put("DESCRIPTION", "");
            scheduleProps.put("SCHEDULE_FREQUENCY", "Daily");
            scheduleProps.put("TIME_OF_DAY", 0L);
            scheduleProps.put("MIN_OF_HOUR", 0L);
            DataObject scheduleDataObject = new WritableDataObject();
            SchedulerUtil.populateScheduleTables(scheduleProps, scheduleDataObject);
            Row calendarRow = scheduleDataObject.getFirstRow("Calendar");
            calendarRow.set("UNIT_OF_TIME", "Seconds");
            scheduleDataObject.updateRow(calendarRow);
            Row scheduleRow = scheduleDataObject.getRow("Schedule");
            Row taskEngineTaskRow = new Row("TaskEngine_Task");
            taskEngineTaskRow.set("CLASS_NAME", ComplianceAnalyzerScheduleTask.class.getName());
            taskEngineTaskRow.set("TASK_NAME", "ComplianceAnalyzer_RunAnalysis_" + layoutName);
            scheduleDataObject.addRow(taskEngineTaskRow);
            Row taskInputRow = scheduleDataObject.getFirstRow("Task_Input");
            taskInputRow.set("TASK_ID", taskEngineTaskRow.get("TASK_ID"));
            if (!ComplianceHandler.isGapAnalysisAddOnEnabled() && scheduleParams.optBoolean("IS_ANALYSIS_SUPPORTED")) {
               taskInputRow.set("ADMIN_STATUS", 4);
            }

            scheduleDataObject.updateRow(taskInputRow);
            Row scheduleTaskRow = scheduleDataObject.getFirstRow("Scheduled_Task");
            scheduleTaskRow.set("TASK_ID", taskEngineTaskRow.get("TASK_ID"));
            scheduleDataObject.updateRow(scheduleTaskRow);
            Row analysisScheduleRow = new Row("FWComplianceAnalysisScheduleConfiguration");
            analysisScheduleRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
            analysisScheduleRow.set("COMPLIANCE_POLICY_ID", policyId);
            scheduleDataObject.addRow(analysisScheduleRow);
            CommonUtil.getPersistence().add(scheduleDataObject);
         }
      } catch (Exception var12) {
         throw new RuntimeException(var12);
      }
   }

   public void updateIntegratedProductCache(Long productId) {
      productVsSupportedAPIS.remove(productId);
   }

   public JSONObject updateComplianceScheduleHistory(Long productId, String apiName, JSONObject requestJSON, Properties params) {
      ComplianceDataHandler complianceDatahandler = null;

      try {
         List<Long> productIdList = new ArrayList<>();
         boolean isSameProductStorage = requestJSON.optBoolean("IS_SAME_PRODUCT_STORAGE", true);
         complianceDatahandler = (ComplianceDataHandler)ObjectFactory.getInstance().getImpl("COMPLIANCE_DATA_HANDLER_IMPL");
         if (complianceDatahandler != null && isSameProductStorage) {
            complianceDatahandler.updateComplianceScheduleHistory(requestJSON);
         }

         if (CommonUtil.isSameProduct(productId)) {
            Criteria criteria = new Criteria(Column.getColumn("ADSProductAPIs", "API_NAME"), apiName, 0);
            DataObject dataObject = CommonUtil.getPersistence().get("ADSProductAPIs", criteria);
            Iterator iterator = dataObject.getRows("ADSProductAPIs");

            while (iterator.hasNext()) {
               Long productIdFromDB = (Long)((Row)iterator.next()).get("PRODUCT_ID");
               if (!CommonUtil.isSameProduct(productIdFromDB)) {
                  productIdList.add(productIdFromDB);
               }
            }
         } else {
            productIdList.add(productId);
         }

         RestAPI restAPI = new RestAPI();
         params.put("request", URLEncoder.encode(requestJSON.toString()));

         for (Long productID : productIdList) {
            if (CommonUtil.isProductIntegrated(productID)) {
               restAPI.execute(productID, apiName, params);
               restAPI.getResponseJSON();
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.updateComplianceScheduleHistory method ", (Throwable)var12);
      }

      return null;
   }

   @Override
   public String getProductURL(Long productId) {
      return CommonUtil.getProductURL(productId);
   }

   @Override
   public boolean isProductIntegrated(Long productID) {
      return CommonUtil.isProductIntegrated(productID);
   }

   @Override
   public boolean isChildProdCompRunning(Long productId, JSONObject requestJson, long selectedComponent) {
      return ProductComponentUtil.isChildProdCompRunning(productId, requestJson, selectedComponent);
   }

   @Override
   public boolean hasChildComponents(Long productId) {
      return ProductComponentUtil.hasChildComponents(productId);
   }

   private boolean zipExportResult(ComplianceExportData complianceExportData, ArrayList<File> filesToBeZipped, ExportAdapter exportAdapter) throws Exception {
      String exportBaseLocation = complianceExportData.getUserExportFolder() + complianceExportData.getExportFolder();
      String fileName = exportBaseLocation + complianceExportData.getExportFileName() + ".zip";
      complianceExportData.setOutFileName(complianceExportData.getExportFolder() + complianceExportData.getExportFileName() + ".zip");
      Path destinationPath = SecurityFileUtil.getPath(fileName, exportBaseLocation);
      File destinationFile = destinationPath.toFile();
      if (filesToBeZipped != null) {
         filesToBeZipped.addAll(complianceExportData.documentsToBeZipped);
      } else {
         filesToBeZipped = complianceExportData.documentsToBeZipped;
      }

      if (!destinationFile.exists()) {
         if (filesToBeZipped != null && filesToBeZipped.size() == 1) {
            File file = filesToBeZipped.get(0);

            try {
               if ("zip".equalsIgnoreCase(FilenameUtils.getExtension(file.getAbsolutePath()))) {
                  ZipFile zipFileEncryption = new ZipFile(file.getAbsolutePath());
                  if (zipFileEncryption.isEncrypted()) {
                     file.renameTo(destinationFile);
                     return true;
                  }
               }
            } catch (net.lingala.zip4j.exception.ZipException var28) {
               exportAdapter.updateExportStatus(complianceExportData.getExportId(), "FAILED");
               LOGGER.log(Level.SEVERE, "Zip Exception occurred in OnPremComplianceImpl.zipExportResult method ", (Throwable)var28);
               return false;
            }
         }

         try {
            Files.createFile(destinationPath);
            ZipOutputStream out = new ZipOutputStream(new FileOutputStream(destinationFile));
            out.putNextEntry(new ZipEntry(""));
            out.closeEntry();
            out.close();
         } catch (IOException var27) {
            LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.zipExportResult method ", (Throwable)var27);
            return false;
         }
      }

      if (filesToBeZipped != null) {
         try (FileSystem zipfs = FileSystems.newFileSystem(destinationPath, null)) {
            String parentDirectory = null;

            for (File file : filesToBeZipped) {
               if (parentDirectory == null) {
                  parentDirectory = file.getParent();
               }

               Path externalFile = Paths.get(file.getAbsolutePath());
               Path pathInZipfile = zipfs.getPath(file.getName());
               Files.copy(externalFile, pathInZipfile, StandardCopyOption.REPLACE_EXISTING);
               SecurityFileUtil.deleteIfExists(file.getAbsolutePath());
            }

            if (parentDirectory != null) {
               File parentFile = new File(parentDirectory);
               if (parentFile.isDirectory()) {
                  File[] reportFiles = parentFile.listFiles();

                  for (File slcFile : reportFiles) {
                     slcFile.delete();
                  }
               } else {
                  SecurityFileUtil.deleteFile(parentFile);
               }

               SecurityFileUtil.deleteIfExists(parentDirectory);
            }
         } catch (IOException var31) {
            exportAdapter.updateExportStatus(complianceExportData.getExportId(), "FAILED");
            LOGGER.log(Level.SEVERE, "Exception occurred in OnPremComplianceImpl.zipExportResult method ", (Throwable)var31);
            return false;
         }
      }

      return true;
   }

   @Override
   public String getTimeZone(String timeZone, Long userId, Locale locale) {
      return timeZone;
   }

   @Override
   public void addAdditionalFieldDetails(long productId, JSONObject obj) {
   }

   @Override
   public JSONObject getAnalyzerScheduleDetails(long policyID) {
      JSONObject scheduleDetails = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Schedule"));
         selectQuery.addJoin(new Join(Table.getTable("Schedule"), Table.getTable("Calendar"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1));
         selectQuery.addJoin(
            new Join(Table.getTable("Schedule"), Table.getTable("Scheduled_Task"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1)
         );
         selectQuery.addJoin(new Join(Table.getTable("Scheduled_Task"), Table.getTable("Task_Input"), new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 1));
         selectQuery.addJoin(
            new Join(
               Table.getTable("Schedule"),
               Table.getTable("FWComplianceAnalysisScheduleConfiguration"),
               new String[]{"SCHEDULE_ID"},
               new String[]{"SCHEDULE_ID"},
               1
            )
         );
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("FWComplianceAnalysisScheduleConfiguration", "COMPLIANCE_POLICY_ID"), policyID, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("Calendar");
            scheduleDetails.put("SCHEDULE_ID", row.get("SCHEDULE_ID"));
            int frequency = 0;
            String frequencyFromDb = (String)row.get("REPEAT_FREQUENCY");
            if (frequencyFromDb.equalsIgnoreCase(CalendarScheduleImpl.RepeatFrequency.DAILY.getFrequency())) {
               frequency = SchedulerUtil.Frequency.DAILY.ordinal();
            } else if (frequencyFromDb.equalsIgnoreCase(CalendarScheduleImpl.RepeatFrequency.WEEKLY.getFrequency())) {
               frequency = SchedulerUtil.Frequency.WEEKLY.ordinal();
            } else if (frequencyFromDb.equalsIgnoreCase(CalendarScheduleImpl.RepeatFrequency.MONTHLY.getFrequency())) {
               frequency = SchedulerUtil.Frequency.MONTHLY.ordinal();
            }

            scheduleDetails.put("FREQUENCY", frequency);
            scheduleDetails.put("SECONDS", row.get("TIME_OF_DAY"));
            scheduleDetails.put("DATE_OF_MONTH", row.get("DATE_OF_MONTH"));
            scheduleDetails.put("DAY_OF_WEEK", row.get("DAY_OF_WEEK"));
            if (dataObject.containsTable("Task_Input")) {
               row = dataObject.getFirstRow("Task_Input");
               scheduleDetails.put("END_TIME", row.get("EXECUTION_FINISH_TIME"));
               scheduleDetails.put("NEXT_SCHEDULE_TIME", TimeUtil.convertDateAsMillisec(row.get("SCHEDULE_TIME").toString(), "yyyy-MM-dd HH:mm:ss.SSS"));
            }
         }

         return scheduleDetails;
      } catch (Exception var9) {
         throw new RuntimeException(var9);
      }
   }

   @Override
   public void saveHistoryAndSendMail(ComplianceExportData complianceExportData) {
      LOGGER.log(Level.FINE, "OnPremComplianceImpl :: Going to send Mail");
      JSONObject scheduleExportData = complianceExportData.getScheduleExportData();
      boolean isSingleFileExport = Boolean.parseBoolean(CommonUtil.getProductParamValue("COMPLIANCE_SINGLE_FILE_EXPORT"));
      boolean isMailZipNeeded = Boolean.parseBoolean(CommonUtil.getProductParamValue("COMPLIANCE_MAIL_ZIP_ATTACHMENT"));
      File zipFolder = null;
      File targetZipFile = null;

      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(complianceExportData.getLocale());
         DataObject dataObject = com.manageengine.ads.fw.common.util.CommonUtil.getPersistence().constructDataObject();
         Row historyTableRow = new Row("ExportScheduleHistory");
         historyTableRow.set("DOWNLOAD_PATH", complianceExportData.getOutFileName());
         historyTableRow.set("EXPORT_ID", scheduleExportData.get("EXPORT_ID"));
         historyTableRow.set("EXPORT_START_TIME", complianceExportData.getStartedTime());
         historyTableRow.set("EXPORT_END_TIME", System.currentTimeMillis());
         dataObject.addRow(historyTableRow);
         CommonUtil.getPersistence().add(dataObject);
         String outputFileName = complianceExportData.getOutFileName();
         File outputFile = new File(OnPremFileImpl.buildFilePath(complianceExportData.getUserId(), outputFileName));
         String toEmailAddress = scheduleExportData.optString("EMAIL_ADDRESS");
         if (toEmailAddress != null && toEmailAddress.length() > 0) {
            String emailSubject = scheduleExportData.optString("EMAIL_SUBJECT", resourceBundle.getString("ads.compliance.export.default_subject"));
            String emailMessage = scheduleExportData.optString("EMAIL_MESSAGE", resourceBundle.getString("ads.compliance.export.default_message"));
            JSONObject mailProperties = new JSONObject();
            mailProperties.put("TO_ADDRESSES", toEmailAddress);
            mailProperties.put("SUBJECT", emailSubject);
            mailProperties.put("MESSAGE", emailMessage);
            JSONArray fileArray = new JSONArray();
            if ("zip".equalsIgnoreCase(FilenameUtils.getExtension(outputFile.getName()))
               && isSingleFileExport
               && !isMailZipNeeded
               && complianceExportData.getPassword() == null) {
               zipFolder = new File(OnPremFileImpl.buildFilePath(complianceExportData.getUserId(), FilenameUtils.removeExtension(outputFileName)));
               zipFolder.mkdirs();
               FileUtil.unZip(outputFile.getCanonicalPath(), zipFolder.getCanonicalPath());
               File[] files = zipFolder.listFiles();

               for (File file : files) {
                  fileArray.put(this.getAttachmentProperties(file, true));
               }
            } else {
               fileArray.put(this.getAttachmentProperties(outputFile, false));
            }

            mailProperties.put("FILE_NAME", fileArray);

            try {
               MailAction.sendMail(mailProperties, MailHandler.getMailSettings(), resourceBundle, true);
            } catch (Exception var26) {
               LOGGER.log(Level.SEVERE, "Exception occured, While Sending Compliance Export completion Mail ", (Throwable)var26);
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.FINE, "Exception Occurred during compliance Post Export Action ", (Throwable)var27);
      } finally {
         if (zipFolder != null) {
            FileUtil.deleteDir(zipFolder);
         } else if (targetZipFile != null) {
            FileUtil.deleteFile(targetZipFile);
         }
      }
   }

   @Override
   public void addDocumentToExport(Long fileId, ComplianceExportData complianceExportData, String fileName) {
      try {
         File targetFolder = new File(
            OnPremFileImpl.buildFilePath(complianceExportData.getUserId(), complianceExportData.getExportFolder() + complianceExportData.getExportFileName())
         );
         if (!targetFolder.exists()) {
            targetFolder.mkdirs();
         }

         DocumentBasedRuleAnalyzer.getInstance().copyDecryptedDocumentToFolder(fileId, fileName, targetFolder.getCanonicalPath());
         File targetFile = new File(targetFolder.getCanonicalPath() + File.separator + fileName);
         if (targetFile.exists()) {
            complianceExportData.documentsToBeZipped.add(targetFile);
         }
      } catch (IOException var6) {
         LOGGER.log(Level.SEVERE, "Exception Occured while adding file to export");
      }
   }

   @Override
   public void setExportLoadingMessage(Long exportId, String loadingMessage) {
      ExportStatusUpdater statusUpdater = ExportHistory.getInstance().get(exportId);
      statusUpdater.setLoadingMessage(loadingMessage);
   }

   private JSONObject getAttachmentProperties(File file, boolean removeTimeStamp) throws Exception {
      JSONObject fileProperties = new JSONObject();
      String fileName = file.getName();
      fileProperties.put("ATTACHMENT_TYPE", "FILE");
      fileProperties.put("DIRECTORY_PATH", file.getParentFile().getCanonicalPath());
      fileProperties.put("SERVER_FILE_NAME", fileName);
      fileProperties.put("CLIENT_FILE_NAME", fileName);
      return fileProperties;
   }

   @Override
   public boolean isSecurityPostureRestricted(JSONObject requestData) {
      return false;
   }

   @Override
   public void trackModuleUsage(ClientRequestHandler requestHandler) {
      String mtCall = requestHandler.getRequestParameter("mTCall");
      JSONObject details = new JSONObject();
      Long complianceId = null;
      if (mtCall.equalsIgnoreCase("complianceOverviewLeftPane")) {
         String params = requestHandler.getRequestParameter("params");
         complianceId = new JSONObject(params).getLong("SELECTED_POLICY");
         details.put("SELECTED_POLICY", complianceId);
      } else {
         complianceId = Long.parseLong(requestHandler.getRequestParameter("POLICY_ID"));
         details.put("POLICY_ID", complianceId);
      }

      details.put("mTCall", mtCall);
      METrackerUtil.updateDetailsInMETracker(METrackerAdapter.Modules.COMPLIANCE, details);
   }

   @Override
   public JSONObject getPolicyCreatedByData(Object object, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Long userID = (Long)row.get(Column.getColumn("ADSLayout", "USER_ID"));
      boolean isPredefinedCompliance = (Boolean)row.get(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"));
      String createdBy;
      String iconClassName;
      if (userID != null && !isPredefinedCompliance) {
         createdBy = UserHandler.getUserDisplayName(userID);
         iconClassName = "fw-s2-inline-icon fw-s2-icn-instance-user";
      } else {
         createdBy = CommonUtil.getProductDisplayName();
         iconClassName = "fw-s2-inline-icon fw-s2-icn-" + CommonUtil.getProductTagName().toLowerCase();
      }

      JSONObject createdByJson = new JSONObject();
      createdByJson.put("CLASS", iconClassName);
      createdByJson.put("TEXT", createdBy);
      JSONObject createdByComponentData = new JSONObject();
      createdByComponentData.put("json", createdByJson);
      createdByComponentData.put("tagName", "span");
      return createdByComponentData;
   }

   @Override
   public String getCompliancePolicyExtensionIcon(String extensionID, String fileName) {
      return null;
   }
}
