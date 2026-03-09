package com.manageengine.ads.fw.common.compliance.reporter.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.export.handler.ComplianceExportData;
import com.manageengine.ads.fw.common.compliance.reporter.adapter.ComplianceAdapter;
import com.manageengine.ads.fw.common.compliance.reporter.formatter.ComplianceDataFormatter;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceReportFieldsUtil;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceHandler {
   private static final ComplianceAdapter COMPLIANCE_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(ComplianceHandler.class.getName());
   private static List<String> restrictedDemoActions = null;

   public static JSONArray getCompliancePolicies(Long userId, boolean onlyEnabledCompliance, boolean excludeSecurityPosture, boolean excludeIsSourceConfigured) {
      JSONArray compliancePolicyDetails = new JSONArray();

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
         selectQuery.addJoin(new Join("CompliancePolicy", "ADSLayout", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, excludeSecurityPosture ? 2 : 1));
         if (isAnalyzerFeatureEnabled()) {
            selectQuery.addJoin(new Join("CompliancePolicy", "FwCompliancePolicyResults", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         }

         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria criteria = null;
         if (onlyEnabledCompliance) {
            criteria = new Criteria(Column.getColumn("CompliancePolicy", "IS_ENABLED"), true, 0);
         }

         if (excludeSecurityPosture) {
            Criteria securityPostureCriteria = new Criteria(Column.getColumn("CompliancePolicy", "IS_SECURITY_POSTURE"), false, 0);
            criteria = DBUtil.andCriteria(criteria, securityPostureCriteria);
         }

         boolean isExtensionFeatureEnabled = ObjectFactory.getInstance().getFeatureAdapter().isEnabled("EXTENSION");
         if (isExtensionFeatureEnabled) {
            selectQuery.addJoin(new Join("CompliancePolicy", "FwComplianceVsInstalledExtension", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
            selectQuery.addJoin(new Join("FwComplianceVsInstalledExtension", "FwInstalledExtensions", new String[]{"EXTENSION_UID"}, new String[]{"UID"}, 1));
         }

         selectQuery.setCriteria(criteria);
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSLayout", "PRIORITY_ID"), true));
         DataObject policyDataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator policyIterator = policyDataObject.getRows("CompliancePolicy");
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         boolean isAnalyzerSupportEnabled = isGapAnalysisFeatureEnabled();
         DataObject sourceDataObject = null;
         if (!excludeIsSourceConfigured) {
            sourceDataObject = ComplianceDBUtil.isSourceConfiguredDataObject(null);
         }

         while (policyIterator.hasNext()) {
            JSONObject individualPolicyDetail = new JSONObject();
            Row policyRow = (Row)policyIterator.next();
            Long policyID = (Long)policyRow.get("POLICY_ID");
            individualPolicyDetail.put("IS_PREDEFINED", policyRow.get("IS_PREDEFINED"));
            individualPolicyDetail.put("POLICY_ID", policyID.toString());
            boolean isAnalysisSupported = (Boolean)policyRow.get("IS_ANALYSIS_SUPPORTED");
            boolean isSecurityPosture = (Boolean)policyRow.get("IS_SECURITY_POSTURE");
            Long layoutID = (Long)policyRow.get("LAYOUT_ID");
            individualPolicyDetail.put("LAYOUT_ID", layoutID.toString());
            Row layoutRow = policyDataObject.getRow("ADSLayout", new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutID, 0));
            String layoutName = policyRow.get("IS_PREDEFINED")
               ? rb.getString((String)layoutRow.get("LAYOUT_NAME"))
               : StringUtil.htmlEscape((String)layoutRow.get("LAYOUT_NAME"));
            individualPolicyDetail.put("LAYOUT_NAME_KEY", (String)layoutRow.get("LAYOUT_NAME"));
            Long priorityId = (Long)layoutRow.get("PRIORITY_ID");
            Long policyUserId = layoutRow.get("USER_ID") != null ? (Long)layoutRow.get("USER_ID") : -1L;
            individualPolicyDetail.put("LAYOUT_NAME", layoutName);
            individualPolicyDetail.put("PRIORITY_ID", priorityId);
            boolean isSourceConfigured = false;
            if (sourceDataObject != null) {
               isSourceConfigured = ComplianceDBUtil.isSourceConfigured(sourceDataObject, policyID);
               individualPolicyDetail.put("IS_SOURCE_CONFIGURED", isSourceConfigured);
            }

            individualPolicyDetail.put("DESCRIPTION", rb.getString(policyRow.get("DESCRIPTION").toString()));
            individualPolicyDetail.put("POLICY_USER_ID", policyUserId.toString());
            individualPolicyDetail.put("ICON_DETAILS", getIconDetails(isExtensionFeatureEnabled, policyDataObject, policyRow));
            isAnalysisSupported = (isSecurityPosture || isAnalysisSupported) && UserHandler.isAdmin();
            individualPolicyDetail.put("IS_ANALYSIS_SUPPORTED", isAnalysisSupported);
            individualPolicyDetail.put("NAME", layoutName);
            individualPolicyDetail.put("IS_SECURITY_POSTURE", isSecurityPosture);
            individualPolicyDetail.put("GAP_ANALYSIS_ADD_ON", isAnalysisSupported && !isSecurityPosture && isAnalyzerSupportEnabled);
            if (isAnalysisSupported && isGapAnalysisAddOnEnabled() || isSecurityPosture && !isSecurityPostureRestricted(individualPolicyDetail)) {
               individualPolicyDetail.put("IS_PROMOTION_REQUIRED", policyRow.get("IS_PROMOTION_REQUIRED"));
               Row percentageRow = policyDataObject.getRow("FwCompliancePolicyResults", policyRow);
               if (percentageRow == null && isSourceConfigured) {
                  boolean isPercentageAnalysisFailed = analyzerPercentageCalculation(policyID, !(Boolean)policyRow.get("IS_PREDEFINED"));
                  if (!isPercentageAnalysisFailed) {
                     percentageRow = getPercentageRow(policyID);
                  }
               }

               if (percentageRow != null) {
                  int statusId = isSecurityPosture
                     ? ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                     : ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus();
                  JSONArray status = new JSONObject((String)percentageRow.get("PERCENTAGE")).getJSONArray("PERCENTAGE_LIST");

                  for (int i = 0; i < status.length(); i++) {
                     if (status.getJSONObject(i).getInt("STATUS_ID") == statusId) {
                        individualPolicyDetail.put("PERCENTAGE", status.getJSONObject(i).getInt("PERCENTAGE"));
                     }

                     if (status.getJSONObject(i).getInt("STATUS_ID") == ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()) {
                        individualPolicyDetail.put("FAILED_COUNT", status.getJSONObject(i).getInt("COUNT"));
                     }
                  }
               }

               HashMap scheduleDetails = ComplianceSchedulerUtil.getScheduleDetails(
                  policyID, ComplianceDBUtil.getComplianceAnalyzerDataObject(policyID, !(Boolean)policyRow.get("IS_PREDEFINED"))
               );
               individualPolicyDetail.put("IS_ANALYSIS_RUNNING", false);
               if (scheduleDetails.get("SCHEDULE_STATUS").equals("RUNNING")) {
                  individualPolicyDetail.put("IS_ANALYSIS_RUNNING", true);
               }

               compliancePolicyDetails.put(individualPolicyDetail);
            } else if (!isSecurityPosture) {
               compliancePolicyDetails.put(individualPolicyDetail);
            }
         }
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance Policies", (Throwable)var28);
      }

      return compliancePolicyDetails;
   }

   private static JSONObject getIconDetails(boolean isExtensionFeatureEnabled, DataObject policyDataObject, Row policyRow) throws DataAccessException {
      JSONObject iconDetails = new JSONObject();
      boolean isExtension = false;

      try {
         if (isExtensionFeatureEnabled) {
            Row complianceVsExtnRow = policyDataObject.getRow("FwComplianceVsInstalledExtension", policyRow);
            if (complianceVsExtnRow != null) {
               Row extensionRow = policyDataObject.getRow("FwInstalledExtensions", complianceVsExtnRow);
               iconDetails.put(
                  "ICON_DATA",
                  getCompliancePolicyExtensionIcon(extensionRow.get("EXTENSION_ID").toString(), complianceVsExtnRow.get("ICON_FILE_NAME").toString())
               );
               isExtension = true;
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance Policy icon", (Throwable)var7);
      }

      if (!isExtension) {
         iconDetails.put("ICON_CLASS_NAME", policyRow.get("ICON_CLASS_NAME"));
      }

      iconDetails.put("IS_EXTENSION", isExtension);
      return iconDetails;
   }

   public static String getCompliancePolicyExtensionIcon(String extensionID, String fileName) {
      return COMPLIANCE_ADAPTER.getCompliancePolicyExtensionIcon(extensionID, fileName);
   }

   public static Row getPercentageRow(long policyID) {
      try {
         SelectQuery percentageQuery = new SelectQueryImpl(Table.getTable("FwCompliancePolicyResults"));
         percentageQuery.setCriteria(new Criteria(Column.getColumn("FwCompliancePolicyResults", "POLICY_ID"), policyID, 0));
         percentageQuery.addSelectColumn(Column.getColumn("FwCompliancePolicyResults", "*"));
         DataObject percentageObject = CommonUtil.getPersistence().get(percentageQuery);
         if (percentageObject.containsTable("FwCompliancePolicyResults")) {
            return percentageObject.getFirstRow("FwCompliancePolicyResults");
         }
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance Policy percentage", (Throwable)var4);
      }

      return null;
   }

   public static JSONObject getComplianceSpecificReportDetails(Long userId, JSONObject requestJSON, Locale locale) {
      JSONObject responseJSON = new JSONObject();
      JSONArray policyActDetails = new JSONArray();

      try {
         if (requestJSON.has("SELECTED_POLICY")) {
            Long requestedLayoutID = requestJSON.getLong("SELECTED_POLICY");
            boolean isPredefinedCompliance = ComplianceUtils.isPredefinedCompliance(requestedLayoutID);
            if (!ComplianceUtils.isValidComplianceLayoutId(requestedLayoutID) || !ComplianceUtils.isComplianceEnabled(userId, requestedLayoutID)) {
               return null;
            }

            DataObject policyDetailsDO = ComplianceUtils.getPolicyDO(userId, requestedLayoutID, isPredefinedCompliance, (Criteria)null);
            if (policyDetailsDO != null) {
               if (isPredefinedCompliance) {
                  policyDetailsDO.sortRows("CompliancePolicyAct", new SortColumn[]{new SortColumn(Column.getColumn("CompliancePolicyAct", "ACT_ID"), true)});
                  policyDetailsDO.sortRows(
                     "CompliancePolicyAct", new SortColumn[]{new SortColumn(Column.getColumn("CompliancePolicyAct", "PRIORITY_ID"), true)}
                  );
                  Iterator actIterator = policyDetailsDO.getRows("CompliancePolicyAct");

                  while (actIterator.hasNext()) {
                     Row actRow = (Row)actIterator.next();
                     JSONObject actJSONObject = new JSONObject();
                     Long actID = (Long)actRow.get("ACT_ID");
                     actJSONObject.put("ACT_NAME", (String)actRow.get("ACT_NAME"));
                     actJSONObject.put("ACT_ID", actID.toString());
                     actJSONObject.put("DESCRIPTION", (String)actRow.get("DESCRIPTION"));
                     Iterator actToReportGroupIterator = policyDetailsDO.getRows(
                        "CompliancePolicyActToGroup", new Criteria(Column.getColumn("CompliancePolicyActToGroup", "ACT_ID"), actID, 0)
                     );
                     JSONArray reportGroupsOverallJSONArray = new JSONArray();

                     while (actToReportGroupIterator.hasNext()) {
                        Row actToReportGroupRow = (Row)actToReportGroupIterator.next();
                        Iterator reportGroupIterator = policyDetailsDO.getRows(
                           "ComplianceReportGroup",
                           new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), actToReportGroupRow.get("COMPONENT_ID"), 0)
                        );
                        JSONArray reportGroupsJSONArray = getReportGroupDetailsFromIterator(reportGroupIterator, policyDetailsDO, locale);
                        reportGroupsOverallJSONArray = JSONUtil.concatJSONArray(reportGroupsOverallJSONArray, reportGroupsJSONArray);
                     }

                     actJSONObject.put("REPORT_GROUP", reportGroupsOverallJSONArray);
                     policyActDetails.put(actJSONObject);
                  }
               } else {
                  Iterator groupToPolicyIterator = policyDetailsDO.getRows("ADSModuleVsComponent");
                  JSONArray reportGroupsOverallJSONArray = new JSONArray();
                  JSONObject groupToPolicyJSONObject = new JSONObject();

                  while (groupToPolicyIterator.hasNext()) {
                     Row groupToPolicyRow = (Row)groupToPolicyIterator.next();
                     Iterator reportGroupIterator = policyDetailsDO.getRows(
                        "ComplianceReportGroup",
                        new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), groupToPolicyRow.get("COMPONENT_ID"), 0)
                     );
                     JSONArray reportGroupsJSONArray = getReportGroupDetailsFromIterator(reportGroupIterator, policyDetailsDO, locale);
                     reportGroupsOverallJSONArray = JSONUtil.concatJSONArray(reportGroupsOverallJSONArray, reportGroupsJSONArray);
                  }

                  groupToPolicyJSONObject.put("REPORT_GROUP", reportGroupsOverallJSONArray);
                  policyActDetails.put(groupToPolicyJSONObject);
               }

               Row compliancePolicyRow = policyDetailsDO.getRow("CompliancePolicy");
               String description = "";
               if (compliancePolicyRow.get("DESCRIPTION") != null) {
                  description = (String)compliancePolicyRow.get("DESCRIPTION");
               }

               responseJSON.put("DESCRIPTION", description);
               Row layoutRow = policyDetailsDO.getRow("ADSLayout");
               String layoutName = (String)layoutRow.get("LAYOUT_NAME");
               responseJSON.put("LAYOUT_NAME", layoutName);
            }
         }

         responseJSON.put("ACT_AND_REPORT_LIST", policyActDetails);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getting complaince specific Reports", (Throwable)var17);
      }

      return responseJSON;
   }

   private static JSONArray getReportGroupDetailsFromIterator(Iterator<Row> reportGroupIterator, DataObject policyDetailsDO, Locale locale) {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(locale);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", (Throwable)var16);
      }

      JSONArray reportGroupJSONArray = new JSONArray();

      try {
         while (reportGroupIterator.hasNext()) {
            JSONObject reportGroupObject = new JSONObject();
            Row reportGroupRow = reportGroupIterator.next();
            Long groupID = (Long)reportGroupRow.get("COMPONENT_ID");
            Row componentRow = policyDetailsDO.getRow(
               "ADSModuleVsComponent", new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), groupID, 0)
            );
            reportGroupObject.put("GROUP_ID", groupID.toString());
            reportGroupObject.put("GROUP_NAME", rb.getString((String)componentRow.get("COMPONENT_NAME")));
            reportGroupObject.put("PRODUCT_ID", String.valueOf(reportGroupRow.get("PRODUCT_ID")));
            reportGroupObject.put("GRAPH_TYPE", reportGroupRow.get("GRAPH_TYPE"));
            JSONArray reportListJSONArray = new JSONArray();
            Iterator reportListIterator = policyDetailsDO.getRows(
               "ComplianceReportDetails", new Criteria(Column.getColumn("ComplianceReportDetails", "COMPONENT_ID"), groupID, 0)
            );

            while (reportListIterator.hasNext()) {
               Row reportRow = (Row)reportListIterator.next();
               JSONObject reportJSON = new JSONObject();
               Long reportId = (Long)reportRow.get("REPORT_ID");
               reportJSON.put("REPORT_ID", reportId.toString());
               String reportName = (String)reportRow.get("REPORT_NAME");
               if (rb != null) {
                  reportName = rb.getString(reportName);
               }

               reportJSON.put("REPORT_NAME", reportName);
               reportJSON.put("PRODUCT_REPORT_NAME", reportRow.get("PRODUCT_REPORT_NAME"));
               Row reportGraphData = policyDetailsDO.getRow(
                  "ComplianceReportGraphDetails", new Criteria(Column.getColumn("ComplianceReportGraphDetails", "REPORT_ID"), reportId, 0)
               );
               if (reportGraphData != null) {
                  reportJSON.put("REPORT_GRAPH_TYPE", reportGraphData.get("REPORT_GRAPH_TYPE"));
                  reportJSON.put(
                     "X_COLUMN",
                     reportGraphData.get("X_COLUMN") != null ? rb.getString((String)reportGraphData.get("X_COLUMN")) : reportGraphData.get("X_COLUMN")
                  );
                  reportJSON.put(
                     "Y_COLUMN",
                     reportGraphData.get("Y_COLUMN") != null ? rb.getString((String)reportGraphData.get("Y_COLUMN")) : reportGraphData.get("Y_COLUMN")
                  );
                  reportJSON.put("GRAPH_COLOUR", reportGraphData.get("GRAPH_COLOUR"));
               }

               reportListJSONArray.put(reportJSON);
            }

            reportGroupObject.put("REPORT_LIST", reportListJSONArray);
            reportGroupJSONArray.put(reportGroupObject);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getting ReportGroupDetails", (Throwable)var17);
      }

      return reportGroupJSONArray;
   }

   public static JSONArray getComplianceSpecificOverviewLeftPaneDetails(Long userId, JSONObject requestJSON, Locale locale) {
      JSONArray groupDataArray = new JSONArray();

      try {
         if (requestJSON.has("SELECTED_POLICY")) {
            Long requestLayoutId = requestJSON.getLong("SELECTED_POLICY");
            JSONObject policyJSON = new JSONObject();
            policyJSON.put("GROUP_NAME", I18N.getInstance().getBundle(locale).getString("ads.complance.overview"));
            policyJSON.put("REPORT_ID", "-1");
            policyJSON.put("POLICY_ID", requestLayoutId.toString());
            groupDataArray.put(policyJSON);
            boolean isPredefinedCompliance = ComplianceUtils.isPredefinedCompliance(requestLayoutId);
            DataObject policyDO = ComplianceUtils.getPolicyDO(userId, requestLayoutId, isPredefinedCompliance, (Criteria)null);
            if (policyDO != null && policyDO.containsTable("ComplianceReportGroup")) {
               Iterator groupIterator = policyDO.getRows("ComplianceReportGroup");
               JSONArray reportGroupArray = getReportGroupDetailsFromIterator(groupIterator, policyDO, locale);
               groupDataArray = JSONUtil.concatJSONArray(groupDataArray, reportGroupArray);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Handler", (Throwable)var10);
      }

      return groupDataArray;
   }

   public static JSONArray getComplianceTabs(Long userId, JSONObject requestJSON) {
      JSONArray groupDataArray = new JSONArray();

      try {
         if (requestJSON.has("SELECTED_POLICY")) {
            Long requestedLayoutID = requestJSON.getLong("SELECTED_POLICY");
            groupDataArray = ComplianceUtils.getTabsDetails(requestedLayoutID);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance tabs", (Throwable)var4);
      }

      return groupDataArray;
   }

   public static JSONObject getReportGroupOverviewData(Long userId, JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      JSONObject complianceGroupData = new JSONObject();

      try {
         ComplianceUtils.preProcessJSONForDataRequest(requestJSON);
         ADSResourceBundle rb = null;

         try {
            rb = I18N.getInstance().getBundle(locale);
         } catch (Exception var15) {
            LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", (Throwable)var15);
         }

         if (requestJSON.has("PRODUCT_ID")) {
            Long productId = requestJSON.getLong("PRODUCT_ID");
            boolean isProductRunning = ComplianceUtils.isProductRunning(productId);
            boolean isProductVersionSupported = isFeatureSupportedByProduct(productId, true, false);
            boolean hasChildProdComp = hasChildComponents(productId);
            boolean isChildProdCompRunning = false;
            if (hasChildProdComp && isProductRunning) {
               isChildProdCompRunning = isChildProdCompRunning(productId, requestJSON, requestJSON.optLong("SELECTED_COMPONENT", -1L));
            }

            JSONObject restAPIResponse = new JSONObject();
            if (!ComplianceUtils.isProductIntegrated(productId)) {
               complianceGroupData.put(
                  "DATA",
                  "<p class='fwdash-no-product fw-w-400 fw-align-left'><i class='no-data-icon'></i><span>"
                     + CommonUtil.getProductDisplayName(productId)
                     + " "
                     + rb.getString("ads.compliance.report.product_should_be_integrated")
                     + "</span></p>"
               );
               complianceGroupData.put("STATUS", "not_integrated");
               complianceGroupData.put("responseType", "JSON");
               complianceGroupData.put("NAME", "html-component");
            } else if (isProductVersionSupported && isProductRunning) {
               Properties params = new Properties();
               if (requestJSON.has("REST_API_REQUEST_PARAMETERS")) {
                  Object object = requestJSON.get("REST_API_REQUEST_PARAMETERS");
                  if (object.getClass().equals(Properties.class)) {
                     params.putAll((Properties)object);
                  }
               }

               JSONObject reportCriteria = ComplianceUtils.getReportCriteria(productId, requestJSON, false);
               if (!requestJSON.has("REPORT_CRITERIA") || reportCriteria != null && reportCriteria.optBoolean("ADDITIONAL_CRITERIA", false)) {
                  requestJSON.put("REPORT_CRITERIA", reportCriteria);
               }

               if (requestJSON.has("GET_CRITERIA")) {
                  requestJSON.remove("GET_CRITERIA");
               }

               params.put("request", URLEncoder.encode(requestJSON.toString()));
               requestJSON.put("USER_ID", userId);

               try {
                  restAPIResponse = getComplianceData(productId, "GET_COMPLIANCE_DATA", requestJSON, params, null);
               } catch (Exception var14) {
                  LOGGER.log(Level.SEVERE, "Exception in compliance Handler Action : getting compliance data", (Throwable)var14);
               }

               if (restAPIResponse != null) {
                  if (restAPIResponse.has("ERROR_CODE")) {
                     String errorCode = restAPIResponse.optString("ERROR_CODE", null);
                     if (errorCode.equals("00000004") || errorCode.equals("00000008") || errorCode.equals("00000013")) {
                        complianceGroupData.put(
                           "DATA",
                           "<table><tbody><tr><td height='250'><i class='no-data-icon' style='margin-right:10px'></i></td><td><span class='text-lg'>"
                              + rb.getString("ads.restapi.error.reports.no_user_found_description")
                              + "</span></td></tr></tbody></table>"
                        );
                        complianceGroupData.put("STATUS", "not_supported");
                        complianceGroupData.put("responseType", "JSON");
                        complianceGroupData.put("NAME", "html-component");
                        return complianceGroupData;
                     }
                  } else {
                     complianceGroupData = restAPIResponse;
                  }
               }

               complianceGroupData.put("request", requestJSON);
               if (!checkDomainAvailability(complianceGroupData.getJSONObject("request"))) {
                  complianceGroupData = new JSONObject();
                  complianceGroupData.put(
                     "DATA",
                     "<table><tbody><tr><td height='250'><i class='no-data-icon' style='margin-right:10px'></i></td><td><span class='text-lg'>"
                        + rb.handleGetObject("ads.compliance.no.specific.domain", new String[]{CommonUtil.getProductDisplayName(productId)})
                        + "</td></tr></tbody></table>"
                  );
                  complianceGroupData.put("NAME", "html-component");
                  complianceGroupData.put("responseType", "JSON");
                  complianceGroupData.put("STATUS", "domain_not_integrated");
               } else if (requestJSON.optBoolean("IS_GRAPH_FORMAT_REQUIRED", false)) {
                  complianceGroupData = ComplianceUtils.getFormatHandler(productId).formatGraphData(complianceGroupData, locale);
               }
            } else if (!isProductRunning) {
               complianceGroupData.put(
                  "DATA",
                  "<p class='fwdash-no-product fw-w-400 fw-align-left'><i class='no-data-icon'></i><span>"
                     + CommonUtil.getProductDisplayName(productId)
                     + " "
                     + rb.getString("ads.compliance.report.product_should_be_running")
                     + "</span></p>"
               );
               complianceGroupData.put("STATUS", "not_supported");
               complianceGroupData.put("responseType", "JSON");
               complianceGroupData.put("NAME", "html-component");
            } else if (!isProductVersionSupported) {
               complianceGroupData.put(
                  "DATA",
                  "<p class='fwdash-no-product fw-w-400 fw-align-left'><i class='no-data-icon'></i><span>"
                     + rb.handleGetObject("ads.compliance.product_version_unsupported", new String[]{CommonUtil.getProductDisplayName(productId)})
                     + "</span></p>"
               );
               complianceGroupData.put("STATUS", "not_supported");
               complianceGroupData.put("responseType", "JSON");
               complianceGroupData.put("NAME", "html-component");
            } else if (hasChildProdComp && !isChildProdCompRunning) {
               complianceGroupData.put(
                  "DATA",
                  "<p class='fwdash-no-product fw-w-400 fw-align-left'><i class='no-data-icon'></i><span>"
                     + rb.handleGetObject("ads.compliance.source_not_available.ms_down")
                     + ". "
                     + rb.getString("ads.common.text.go_to")
                     + " <a target='_blank' href='"
                     + getProductURL(productId)
                     + "'>"
                     + rb.getString("ads.compliance.managed_server_settings")
                     + "</a></span></p>"
               );
               complianceGroupData.put("STATUS", "not_supported");
               complianceGroupData.put("responseType", "JSON");
               complianceGroupData.put("NAME", "html-component");
            }
         }
      } catch (JSONException var16) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Handler getReportGroupOverviewData ", (Throwable)var16);
      }

      return complianceGroupData;
   }

   public static JSONObject getReportData(JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      JSONObject complianceReportData = new JSONObject();
      new JSONObject();

      try {
         ADSResourceBundle rb = null;

         try {
            rb = I18N.getInstance().getBundle(locale);
         } catch (Exception var15) {
            LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", (Throwable)var15);
         }

         ComplianceUtils.preProcessJSONForDataRequest(requestJSON);
         if (!requestJSON.has("REPORT_ID")) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         Long reportId = requestJSON.getLong("REPORT_ID");
         Criteria criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0);
         Long productId = 0L;
         if (requestJSON.has("PRODUCT_ID")) {
            productId = requestJSON.getLong("PRODUCT_ID");
         } else {
            productId = ComplianceUtils.getProductId(criteria, false).get(0);
         }

         if (requestJSON.optBoolean("GET_GRAPH_DATA")) {
            DataObject dataObject = ComplianceUtils.getReportDO(criteria);
            if (dataObject != null && dataObject.containsTable("ComplianceReportGraphDetails")) {
               Boolean isGraphAvailable = (Boolean)dataObject.getFirstValue("ComplianceReportGraphDetails", "IS_REPORT_GRAPH_AVAILABLE");
               complianceReportData.put("IS_GRAPH_AVAILABLE", isGraphAvailable);
               if (!isGraphAvailable) {
                  return complianceReportData;
               }
            }
         }

         if (!ComplianceUtils.isProductIntegrated(productId)) {
            throw BaseStatusCode.getBaseStatusCode(1000);
         }

         if (!ComplianceUtils.isProductRunning(productId)) {
            JSONObject data = new JSONObject();
            data.put("ERROR_MESSAGE", "ads.restapi.error.service_unavailable");
            data.put("DOMAIN_NAME", " ");
            data.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productId));
            complianceReportData.put("IS_CUSTOM", true);
            complianceReportData.put("DATA", data);
            complianceReportData.put("IS_SERVER_DOWN", true);
            return complianceReportData;
         }

         JSONArray viewFields = ComplianceReportFieldsUtil.getViewFields(requestJSON);
         requestJSON.put("VIEW_FIELDS", viewFields);
         JSONObject reportCriteria = ComplianceUtils.getReportCriteria(productId, requestJSON, false);
         if (!requestJSON.has("REPORT_CRITERIA")) {
            if (reportCriteria.has("SELECTED_ELEMENTS")) {
               requestJSON.put("REPORT_CRITERIA", reportCriteria);
            }
         } else {
            JSONObject requestedReportCriteria = requestJSON.getJSONObject("REPORT_CRITERIA");
            reportCriteria.remove("SELECTED_ELEMENTS");
            reportCriteria.remove("SELECTED_GROUPS");
            requestedReportCriteria = JSONUtil.appendJSON(requestedReportCriteria, reportCriteria);
            requestJSON.put("REPORT_CRITERIA", requestedReportCriteria);
         }

         if (requestJSON.has("GET_CRITERIA")) {
            requestJSON.remove("GET_CRITERIA");
         }

         ComplianceDataFormatter complianceDataFormatter = ComplianceUtils.getFormatHandler(productId);
         Properties params = complianceDataFormatter.formatRequestParameters(requestJSON);
         requestJSON.put("LOCALE", locale);

         JSONObject responseJSON;
         try {
            responseJSON = getComplianceData(productId, "GET_COMPLIANCE_DATA", requestJSON, params, null);
         } catch (Exception var14) {
            throw BaseStatusCode.getBaseStatusCode(7428);
         }

         if (responseJSON != null) {
            if (responseJSON.has("ERROR_CODE")) {
               String errorCode = responseJSON.optString("ERROR_CODE", null);
               if (errorCode.equals("00000004") || errorCode.equals("00000008") || errorCode.equals("00000013")) {
                  JSONObject deviceNotAvailable = new JSONObject();
                  deviceNotAvailable.put("availability", false);
                  deviceNotAvailable.put("permissionNotAvailable", true);
                  deviceNotAvailable.put("displayText", rb.getString("ads.restapi.error.reports.no_user_found_description"));
                  complianceReportData.put("deviceNotAvailable", deviceNotAvailable);
                  return complianceReportData;
               }
            } else if (responseJSON.has("CUSTOM_MESSAGE")) {
               JSONObject deviceNotAvailable = new JSONObject();
               deviceNotAvailable.put("availability", false);
               deviceNotAvailable.put("displayText", rb.getString(responseJSON.optString("CUSTOM_MESSAGE")));
               complianceReportData.put("deviceNotAvailable", deviceNotAvailable);
               return complianceReportData;
            }

            responseJSON.put("request", requestJSON);
            if (requestJSON.optBoolean("GET_GRAPH_DATA")) {
               complianceReportData = complianceDataFormatter.formatReportGraphData(responseJSON, locale);
            } else {
               complianceReportData = complianceDataFormatter.formatReportTableData(responseJSON);
            }
         }
      } catch (DataAccessException | JSONException var16) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Handler : getting ReportData", (Throwable)var16);
      }

      return complianceReportData;
   }

   public static BaseStatusCode saveViewFields(JSONObject reqJSON, Locale locale) {
      boolean status = ComplianceReportFieldsUtil.saveViewFields(reqJSON, locale);
      return status ? BaseStatusCode.getBaseStatusCode(0) : BaseStatusCode.getBaseStatusCode(65535);
   }

   public static JSONArray getViewFields(JSONObject reqJSON) {
      return ComplianceReportFieldsUtil.getViewFields(reqJSON);
   }

   public static JSONArray tabWiseReportList(Long layoutId, Locale locale) throws BaseStatusCode {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(locale);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", (Throwable)var22);
      }

      JSONArray responseJSONArray = new JSONArray();
      Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
      DataObject policyDO = ComplianceUtils.getReportDO(criteria);

      try {
         if (policyDO != null && policyDO.containsTable("ADSLayoutTabs") && policyDO.containsTable("ComplianceReportDetails")) {
            Iterator<Row> tabIterator = policyDO.getRows("ADSLayoutTabs");

            while (tabIterator.hasNext()) {
               JSONObject tabJSON = new JSONObject();
               Row tabRow = tabIterator.next();
               Long tabId = (Long)tabRow.get("TAB_ID");
               String tabName = (String)tabRow.get("TAB_NAME");
               tabJSON.put("GROUP_NAME", rb.getString(tabName));
               tabJSON.put("GROUP_ID", tabId.toString());
               Iterator<Row> tabVsContainerRowsIterator = policyDO.getRows(
                  "ADSTabVsContainer", new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0)
               );
               JSONArray reportList = new JSONArray();

               while (tabVsContainerRowsIterator.hasNext()) {
                  Row tabVsContainerRow = tabVsContainerRowsIterator.next();
                  Long containerId = (Long)tabVsContainerRow.get("CONTAINER_ID");
                  Row containerVsComponentRow = policyDO.getRow(
                     "ADSContainerVsComponent", new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0)
                  );
                  if (containerVsComponentRow != null) {
                     Long componentId = (Long)containerVsComponentRow.get("COMPONENT_ID");
                     Iterator<Row> reportRows = policyDO.getRows(
                        "ComplianceReportDetails", new Criteria(Column.getColumn("ComplianceReportDetails", "COMPONENT_ID"), componentId, 0)
                     );

                     while (reportRows.hasNext()) {
                        JSONObject reportJSON = new JSONObject();
                        Row reportRow = reportRows.next();
                        String reportName = (String)reportRow.get("REPORT_NAME");
                        reportName = rb.getString(reportName);
                        Long reportId = (Long)reportRow.get("REPORT_ID");
                        reportJSON.put("ELEMENT_DISPLAY_NAME", reportName);
                        reportJSON.put("ELEMENT_ID", reportId.toString());
                        reportList.put(reportJSON);
                     }

                     tabJSON.put("ELEMENTS", reportList);
                  }
               }

               tabJSON.put("TOTAL_COUNT", reportList.length());
               tabJSON.put("SELECTED_COUNT", 0);
               responseJSONArray.put(tabJSON);
            }
         }

         return responseJSONArray;
      } catch (DataAccessException var23) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Handler : getting tab wise report list", (Throwable)var23);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (JSONException var24) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Handler : getting tab wise report list", (Throwable)var24);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static JSONObject getComplianceData(Long productId, String apiName, JSONObject requestJSON, Properties params, OutputStream outputStream) {
      return COMPLIANCE_ADAPTER.getComplianceData(productId, apiName, requestJSON, params, outputStream);
   }

   public static void percentageAnalysis(long complianceId, boolean isCustomCompliance, boolean isRunNowTriggered) {
      COMPLIANCE_ADAPTER.percentageAnalysis(complianceId, isCustomCompliance, isRunNowTriggered);
   }

   public static boolean analyzerPercentageCalculation(long complianceId, boolean isCustomCompliance) {
      return COMPLIANCE_ADAPTER.analyzerPercentageCalculation(complianceId, isCustomCompliance);
   }

   public static boolean isProductActivated(Long productId) {
      return COMPLIANCE_ADAPTER.isProductActivated(productId);
   }

   public static void addOrUpdateSchedule(Long userId, JSONObject reqJSONObject, Locale locale, ResponseBuilder responseBuilder) throws BaseStatusCode {
      COMPLIANCE_ADAPTER.addOrUpdateSchedule(userId, reqJSONObject, locale, responseBuilder);
   }

   public static void deleteSchedule(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode {
      COMPLIANCE_ADAPTER.deleteSchedule(userId, reqJSONObject, responseBuilder);
   }

   public static void deleteScheduleOnComplianceDelete(Long policyID) {
      COMPLIANCE_ADAPTER.deleteScheduleOnComplianceDelete(policyID);
   }

   public static void getScheduleInfo(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode {
      COMPLIANCE_ADAPTER.getScheduleInfo(userId, reqJSONObject, responseBuilder);
   }

   public static void enableDisableSchedule(Long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws BaseStatusCode, JSONException {
      COMPLIANCE_ADAPTER.enableDisableSchedule(userId, reqJSONObject, responseBuilder);
   }

   public static boolean getComponentAvailability(
      HashMap<String, HashSet<Long>> productIdsInTab, ArrayList<Long> runningProductList, JSONObject responseJSON, Locale locale
   ) throws JSONException {
      return COMPLIANCE_ADAPTER.getComponentAvailability(productIdsInTab, runningProductList, responseJSON, locale);
   }

   public static boolean isProductRunning(Long productId) {
      return COMPLIANCE_ADAPTER.isProductRunning(productId);
   }

   public static JSONObject getCategoryCriteria(Long userId, JSONObject reqJSONObject, Locale locale) throws Exception {
      JSONObject criteriaJSON = COMPLIANCE_ADAPTER.getCategoryCriteria(userId, reqJSONObject, locale);
      long tabID = reqJSONObject.optLong("TAB_ID");
      long reportID = reqJSONObject.optLong("REPORT_ID");
      if (reportID != 0L || tabID != 0L) {
         JSONObject selectorDisplayNamesForReport = getSelectorDisplayNames(tabID, reportID);
         if (selectorDisplayNamesForReport.has("SELECTOR_DISPLAY_NAME")) {
            criteriaJSON.put("SELECTOR_DISPLAY_NAME", selectorDisplayNamesForReport.get("SELECTOR_DISPLAY_NAME"));
         }

         if (reportID != 0L && selectorDisplayNamesForReport.has("SUB_HEAD_NAME")) {
            criteriaJSON.put("SUB_HEAD_NAME", selectorDisplayNamesForReport.get("SUB_HEAD_NAME"));
         }
      }

      return criteriaJSON;
   }

   public static boolean isFeatureSupportedByProduct(Long productId, boolean isCompliance, boolean isSecurityPosture) {
      return COMPLIANCE_ADAPTER.isFeatureSupportedByProduct(productId, isCompliance, isSecurityPosture);
   }

   public static void trackExportStatus(ComplianceExportData complianceExportData, ExportAdapter exportAdapter) throws Exception {
      COMPLIANCE_ADAPTER.trackExportStatus(complianceExportData, exportAdapter);
   }

   public static void saveHistoryAndSendMail(ComplianceExportData complianceExportData) {
      COMPLIANCE_ADAPTER.saveHistoryAndSendMail(complianceExportData);
   }

   public static void postManagerProcess(JSONObject params) {
      COMPLIANCE_ADAPTER.postManagerProcess(params);
   }

   public static void createAnalysisSchedule(JSONObject params) {
      COMPLIANCE_ADAPTER.postManagerProcess(params);
   }

   public static void postExportProcess(ComplianceExportData complianceExportData) {
      COMPLIANCE_ADAPTER.postExportProcess(complianceExportData);
   }

   public static boolean isOperationAuthorized(Object objectData, String action, ResponseBuilder responseBuilder, long userId) {
      boolean isAuthorized = false;
      byte var7 = -1;
      switch (action.hashCode()) {
         case 736155571:
            if (action.equals("enableDisableGapAnalysisAddOn")) {
               var7 = 0;
            }
         default:
            switch (var7) {
               case 0:
                  try {
                     if (UserHandler.isAdmin(userId)) {
                        isAuthorized = true;
                     }
                  } catch (Exception var9) {
                     LOGGER.log(Level.SEVERE, "Exception in checking user admin ", (Throwable)var9);
                  }
                  break;
               default:
                  isAuthorized = COMPLIANCE_ADAPTER.isOperationAuthorized(objectData, action, responseBuilder, userId);
            }

            if (!isAuthorized) {
               LOGGER.log(Level.SEVERE, "Unauthorized User | USER ID: {0} | Action: {1}", new Object[]{userId, action});
               if (responseBuilder != null) {
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
               }
            }

            return isAuthorized;
      }
   }

   public static JSONArray getExportModes(boolean isSecurityPosture) throws DataAccessException, JSONException {
      JSONArray exportModes = new JSONArray();
      DataObject dataObject = CommonUtil.getPersistence()
         .get("ADSComplianceExportModes", new Criteria(Column.getColumn("ADSComplianceExportModes", "IS_SECURITY_POSTURE"), isSecurityPosture, 0));
      Iterator iterator = dataObject.getRows("ADSComplianceExportModes");

      while (iterator.hasNext()) {
         JSONObject exportOtions = new JSONObject();
         Row row = (Row)iterator.next();
         String exportModeName = (String)row.get("DISPLAY_NAME");
         Long exportMode = (Long)row.get("EXPORT_MODE");
         exportOtions.put("DISPLAY_NAME", exportModeName);
         exportOtions.put("EXPORT_MODE", exportMode);
         exportModes.put(exportOtions);
      }

      return exportModes;
   }

   public static String getProductURL(Long productId) {
      return COMPLIANCE_ADAPTER.getProductURL(productId);
   }

   public static boolean isProductIntegrated(Long productID) {
      return COMPLIANCE_ADAPTER.isProductIntegrated(productID);
   }

   public static boolean handleDemoMode(Object objectData, String action, ResponseBuilder responseBuilder) throws Exception {
      boolean status = false;
      if (CommonUtil.isDemo()) {
         if (restrictedDemoActions == null) {
            String[] defaultRestrictedDemoActions = new String[]{
               "CREATE_COMPLIANCE",
               "ENABLE_OR_DISABLE",
               "DELETE_COMPLIANCE",
               "UPDATE_COMPLIANCE",
               "addUpdateSchedule",
               "deleteSchedule",
               "enableOrDisableSchedule",
               "RUN_COMPLIANCE_ANALYSIS"
            };
            String customRestrictedDemoActions = ObjectFactory.getServiceProperty("ads.compliance.custom.restricted_demo_actions", null);
            restrictedDemoActions = customRestrictedDemoActions != null
               ? Arrays.asList(customRestrictedDemoActions.split(","))
               : Arrays.asList(defaultRestrictedDemoActions);
         }

         if (restrictedDemoActions.contains(action)) {
            status = true;
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            responseBuilder.setCustomStatusMsg("ads.common.error.demo_mode");
         }
      }

      return status;
   }

   public static boolean isChildProdCompRunning(Long productId, JSONObject requestJSON, long selected_component) {
      return COMPLIANCE_ADAPTER.isChildProdCompRunning(productId, requestJSON, selected_component);
   }

   public static boolean hasChildComponents(Long productId) {
      return COMPLIANCE_ADAPTER.hasChildComponents(productId);
   }

   public static String getTimeZone(String timeZone, Long userId, Locale locale) {
      return COMPLIANCE_ADAPTER.getTimeZone(timeZone, userId, locale);
   }

   public static boolean checkDomainAvailability(JSONObject complianceGroupData) throws BaseStatusCode, JSONException {
      boolean result = false;
      JSONObject reportCriteria = complianceGroupData.getJSONObject("REPORT_CRITERIA");
      if (reportCriteria.has("CRITERIA_NAME") && reportCriteria.get("CRITERIA_NAME").toString().equalsIgnoreCase("domainList")) {
         ComplianceCriteriaHandler criteriaHandler = ComplianceCriteriaHandler.getInstance();
         JSONObject requestJSON = new JSONObject();
         requestJSON.put("LAYOUT_ID", (Long)complianceGroupData.get("LAYOUT_ID"));
         JSONObject domainData = criteriaHandler.getReportCriteriaFromProduct(requestJSON, (Long)complianceGroupData.get("PRODUCT_ID"));
         JSONArray domainAvailable = domainData.getJSONArray("GROUP_DATA").getJSONObject(0).getJSONArray("ELEMENTS");
         JSONArray requestedDomain = reportCriteria.getJSONArray("SELECTED_ELEMENTS");

         for (int i = 0; i < domainAvailable.length(); i++) {
            if (domainAvailable.getJSONObject(i).getString("ELEMENT_ID").equalsIgnoreCase(requestedDomain.getString(0))) {
               result = true;
            }
         }
      } else {
         result = true;
      }

      return result;
   }

   public static void validateFeatureLimit() throws BaseStatusCode {
      try {
         FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
         featureAdapter.validateFeatureLimit("COMPLIANCE");
      } catch (BaseStatusCode var1) {
         throw var1;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while validating license: ", (Throwable)var2);
         throw BaseStatusCode.getBaseStatusCode();
      }
   }

   public static JSONObject getSelectorDisplayNames(long tabID, long reportID) throws DataAccessException {
      Criteria criteria;
      if (reportID != 0L) {
         criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportID, 0);
      } else {
         criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabID, 0);
      }

      SelectQuery selectQuery = ComplianceUtils.getSelectQueryWithAllComplianceTables();
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
      selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(criteria);
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      JSONObject selectorDisplayNames = new JSONObject();
      if (dataObject.size("ComplianceReportGroup") > 0) {
         String subHeadName = (String)dataObject.getFirstValue("ComplianceReportGroup", "SUB_HEAD_NAME");
         String selectorDisplay = (String)dataObject.getFirstValue("ComplianceTabs", "SELECTOR_DISPLAY_NAME");
         selectorDisplayNames.put("SUB_HEAD_NAME", subHeadName);
         selectorDisplayNames.put("SELECTOR_DISPLAY_NAME", selectorDisplay);
      }

      return selectorDisplayNames;
   }

   public static void addAdditionalFieldDetails(long productId, JSONObject obj) {
      COMPLIANCE_ADAPTER.addAdditionalFieldDetails(productId, obj);
   }

   public static JSONObject getAnalyzerScheduleDetails(long policyID) {
      return COMPLIANCE_ADAPTER.getAnalyzerScheduleDetails(policyID);
   }

   public static void addDocumentToExport(Long fileId, ComplianceExportData complianceExportData, String fileName) {
      COMPLIANCE_ADAPTER.addDocumentToExport(fileId, complianceExportData, fileName);
   }

   public static void setExportLoadingMessage(Long exportId, String loadingMessage) {
      COMPLIANCE_ADAPTER.setExportLoadingMessage(exportId, loadingMessage);
   }

   public static ComplianceAdapter getComplianceAdapter() {
      return COMPLIANCE_ADAPTER;
   }

   public static boolean isSecurityPostureRestricted(JSONObject requestData) {
      return COMPLIANCE_ADAPTER.isSecurityPostureRestricted(requestData);
   }

   public static void trackModuleUsage(ClientRequestHandler requestHandler) {
      COMPLIANCE_ADAPTER.trackModuleUsage(requestHandler);
   }

   public static boolean isAnalyzerFeatureEnabled() {
      try {
         return ObjectFactory.getInstance().getFeatureAdapter().isEnabled("SECURITY_POSTURE") || isGapAnalysisFeatureEnabled();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking isAnalyzerSupportEnabled ", (Throwable)var1);
         return false;
      }
   }

   public static boolean isGapAnalysisAddOnEnabled() {
      return Boolean.parseBoolean(CommonUtil.getProductParamValue("COMPLIANCE_GAP_ANALYSIS_ADD_ON", "false"));
   }

   public static boolean isGapAnalysisFeatureEnabled() {
      try {
         return ObjectFactory.getInstance().getFeatureAdapter().isEnabled("COMPLIANCE_GAP_ANALYSIS_ADD_ON");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking isGapAnalysisFeatureEnabled ", (Throwable)var1);
         return false;
      }
   }

   public static JSONObject getGapAnalysisDetails() {
      JSONObject gapAnalysisJson = new JSONObject();
      gapAnalysisJson.put("SHOW_ADD_ON", isGapAnalysisFeatureEnabled());
      gapAnalysisJson.put("ADD_ON_ENABLED", isGapAnalysisAddOnEnabled());
      return gapAnalysisJson;
   }

   public static JSONObject getPolicyCreatedByData(Object object, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      return COMPLIANCE_ADAPTER.getPolicyCreatedByData(object, row, additionalArgs);
   }

   static {
      ComplianceAdapter complianceAdapter = null;

      try {
         complianceAdapter = (ComplianceAdapter)ObjectFactory.getInstance().getImpl("COMPLIANCE_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getting complaince Adapter", (Throwable)var5);
      } finally {
         COMPLIANCE_ADAPTER = complianceAdapter;
      }
   }
}
