package com.manageengine.ads.fw.common.compliance.reporter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.delegation.EndpointInterface;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceManager {
   private static final Logger LOGGER = Logger.getLogger(ComplianceManager.class.getName());

   public static void manageCompliance(Long userId, HttpServletRequest request, JSONObject requestJSONObject, ResponseBuilder responseBuilder, Locale locale) throws BaseStatusCode {
      try {
         if (requestJSONObject.has("ACTION") && requestJSONObject.has("REQUIRED_DATA")) {
            String action = requestJSONObject.optString("ACTION", null);
            JSONObject requiredData = requestJSONObject.getJSONObject("REQUIRED_DATA");
            JSONObject responseJSON = null;
            boolean status = false;
            switch (action) {
               case "ENABLE_OR_DISABLE":
                  Long layoutIdx = requiredData.getLong("LAYOUT_ID");
                  Boolean isEnabled = requiredData.getBoolean("IS_ENABLED");
                  if (!isEnabled && isLastCompliance()) {
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
                     responseBuilder.setCustomStatusMsg("ads.compliance.manage.cannot_disable");
                  } else {
                     if (!enableOrDisableCompliance(layoutIdx, isEnabled)) {
                        throw BaseStatusCode.getBaseStatusCode(65535);
                     }

                     ComplianceUtils.auditComplianceChange(
                        new ArrayList<>(Arrays.asList(ComplianceUtils.getComplianceName(layoutIdx, locale))),
                        isEnabled ? ComplianceUtils.AuditActionType.ENABLED : ComplianceUtils.AuditActionType.DISABLED,
                        false
                     );
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                  }
                  break;
               case "LOAD_ADD_COMPLIANCE":
                  responseJSON = loadReportDataForNewCompliance(locale, request);
                  if (responseJSON == null || responseJSON.length() <= 0) {
                     throw BaseStatusCode.getBaseStatusCode(65535);
                  }

                  responseBuilder.setResponse(responseJSON);
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                  break;
               case "CREATE_COMPLIANCE":
                  status = saveNewCompliance(userId, requiredData, locale);
                  if (!status) {
                     throw BaseStatusCode.getBaseStatusCode(65535);
                  }

                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                  ComplianceUtils.auditComplianceChange(
                     new ArrayList<>(Arrays.asList(requiredData.getString("LAYOUT_NAME"))), ComplianceUtils.AuditActionType.ADDED, false
                  );
                  break;
               case "EDIT_COMPLIANCE":
                  responseJSON = editCompliance(request, requiredData, locale);
                  if (responseJSON == null || responseJSON.length() <= 0) {
                     throw BaseStatusCode.getBaseStatusCode(65535);
                  }

                  responseBuilder.setResponse(responseJSON);
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                  break;
               case "UPDATE_COMPLIANCE":
                  status = updateCompliance(userId, requiredData, locale, request);
                  if (!status) {
                     throw BaseStatusCode.getBaseStatusCode(65535);
                  }

                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                  ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
                  ComplianceUtils.auditComplianceChange(
                     new ArrayList<>(Arrays.asList(rb.getString(requiredData.getString("LAYOUT_NAME")))), ComplianceUtils.AuditActionType.UPDATED, false
                  );
                  break;
               case "DELETE_COMPLIANCE":
                  Long layoutId = requiredData.getLong("LAYOUT_ID");
                  String layoutName = ComplianceUtils.getComplianceName(layoutId, locale);
                  if (isLastCompliance()) {
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
                     responseBuilder.setCustomStatusMsg("ads.compliance.manage.cannot_delete");
                  } else {
                     status = deleteCompliance(layoutId, userId);
                     if (!status) {
                        throw BaseStatusCode.getBaseStatusCode(7433);
                     }

                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                     ComplianceUtils.auditComplianceChange(new ArrayList<>(Arrays.asList(layoutName)), ComplianceUtils.AuditActionType.DELETED, false);
                  }
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (JSONException var14) {
         LOGGER.log(Level.SEVERE, "Exception while performing action in manageCompliance : ", (Throwable)var14);
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (BaseStatusCode var15) {
         LOGGER.log(Level.SEVERE, "Exception while performing action in manageCompliance : ", (Throwable)var15);
         throw var15;
      } catch (DataAccessException var16) {
         LOGGER.log(Level.SEVERE, "Exception while performing action in manageCompliance : ", (Throwable)var16);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception while performing action in manageCompliance : ", (Throwable)var17);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static boolean enableOrDisableCompliance(Long layoutId, Boolean action) throws BaseStatusCode, DataAccessException {
      if (layoutId != null && layoutId != 0L && action != null) {
         if (action) {
            ComplianceHandler.validateFeatureLimit();
         }

         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && dataObject.containsTable("ADSLayout") && dataObject.containsTable("CompliancePolicy")) {
            Row layoutRow = dataObject.getRow("ADSLayout");
            Row compliancePolicyRow = dataObject.getRow("CompliancePolicy");
            compliancePolicyRow.set("IS_ENABLED", action);
            dataObject.updateRow(layoutRow);
            dataObject.updateRow(compliancePolicyRow);
            CommonUtil.getPersistence().update(dataObject);
            return true;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static JSONObject loadReportDataForNewCompliance(Locale locale, HttpServletRequest request) throws BaseStatusCode {
      JSONObject responseJSON = new JSONObject();
      ArrayList<Long> runningProductList = ComplianceUtils.getRunningProductIdsOfAllReports();
      SelectQuery selectQuery = getComplianceReportGroupQuery();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && dataObject.containsTable("ComplianceReportGroup")) {
            Iterator<Row> reportGroupVsTabRows = dataObject.getRows("ComplianceReportGroupVsTab");
            JSONArray tabsArray = null;
            JSONObject tabsJson = new JSONObject();

            while (reportGroupVsTabRows.hasNext()) {
               Row reportGroupVsTabRow = reportGroupVsTabRows.next();
               addSingleReportGroupRow(reportGroupVsTabRow, tabsJson, dataObject, runningProductList, locale, request);
            }

            Iterator<String> tabIds = tabsJson.keys();

            while (tabIds.hasNext()) {
               String tabId = tabIds.next();
               JSONObject tabDetails = (JSONObject)tabsJson.get(tabId);
               tabDetails.remove("showReportList");
            }

            ArrayList availableElementIdList = new ArrayList();
            HashMap<Long, HashSet<String>> runningProductsMapWithCriteriaName = ComplianceUtils.getRunningProductIdsWithCriteriaName();

            for (Long productId : runningProductsMapWithCriteriaName.keySet()) {
               HashSet<String> criteriaNameSet = runningProductsMapWithCriteriaName.get(productId);
               boolean hasChildProdComps = ComplianceHandler.hasChildComponents(productId);

               for (String criteriaName : criteriaNameSet) {
                  JSONObject criteriaRequestJSON = new JSONObject();
                  criteriaRequestJSON.put("CRITERIA_NAME", criteriaName);
                  JSONObject reportCriteria = ComplianceUtils.getReportCriteria(productId, criteriaRequestJSON, true);
                  handleTabsJsonBasedOnReportCriteria(tabsJson, reportCriteria, criteriaName, productId, locale);
                  if (reportCriteria != null && reportCriteria.has("CRITERIA_NAME")) {
                     if (responseJSON != null && responseJSON.has(reportCriteria.optString("CRITERIA_NAME", null))) {
                        JSONObject criteriaJSON = responseJSON.getJSONObject(reportCriteria.optString("CRITERIA_NAME", null));
                        if (reportCriteria.has("GROUP_DATA")) {
                           try {
                              JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");
                              if (groupArray.length() > 0 && !hasChildProdComps) {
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
                           } catch (JSONException var34) {
                              LOGGER.log(Level.SEVERE, "Exception in ComplianceManager : ", (Throwable)var34);
                           }
                        }
                     } else if (reportCriteria.has("GROUP_DATA")) {
                        try {
                           JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");

                           for (int i = 0; i < groupArray.length(); i++) {
                              JSONObject groupObject = groupArray.getJSONObject(i);
                              JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");
                              if (elementsArray.length() > 0) {
                                 responseJSON.put(reportCriteria.optString("CRITERIA_NAME"), reportCriteria);
                              }

                              for (int jx = 0; jx < elementsArray.length(); jx++) {
                                 JSONObject elementObject = elementsArray.getJSONObject(jx);
                                 if (elementObject.has("ELEMENT_ID")) {
                                    String elementId = elementObject.optString("ELEMENT_ID", null);
                                    if (!availableElementIdList.contains(elementId)) {
                                       availableElementIdList.add(elementId);
                                    }
                                 }
                              }
                           }
                        } catch (JSONException var33) {
                           LOGGER.log(Level.SEVERE, "Exception while performing action in manageCompliance : ", (Throwable)var33);
                        }
                     } else if (reportCriteria.has("CRITERIA_NAME") && JSONObject.NULL.equals(reportCriteria.get("CRITERIA_NAME"))) {
                        responseJSON.put(reportCriteria.optString("CRITERIA_NAME"), reportCriteria);
                     }
                  }
               }
            }

            tabsArray = JSONUtil.getOrderedJSONArray(tabsJson);
            responseJSON.put("compData", tabsArray);

            for (int i = 0; i < tabsArray.length(); i++) {
               JSONObject tabJson = tabsArray.getJSONObject(i);
               if (tabJson.has("CRITERIA_NAME") || tabJson.get("SOURCE_SELECTION") == JSONObject.NULL) {
                  String criteriaNamex = tabJson.optString("CRITERIA_NAME", null);
                  if (!responseJSON.has(criteriaNamex) && tabJson.get("SOURCE_SELECTION") != JSONObject.NULL) {
                     tabJson.remove("REPORT_GROUP_LIST");
                  } else if (criteriaNamex != null || tabJson.has("REPORT_GROUP_LIST")) {
                     tabJson.remove("deviceNotAvailable");
                  }
               }
            }
         }

         return responseJSON;
      } catch (JSONException | DataAccessException var35) {
         LOGGER.log(Level.SEVERE, "Exception while performing action in LoadReportData : ", (Throwable)var35);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static boolean saveNewCompliance(Long userId, JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      boolean status = false;
      if (requestJSON != null && requestJSON.has("COMP_DATA")) {
         try {
            ComplianceHandler.validateFeatureLimit();
            JSONArray jsonArray = requestJSON.getJSONArray("COMP_DATA");
            ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
            Long newPriorityId = 0L;
            Long layoutGroupId = null;
            String newLayoutName = requestJSON.optString("LAYOUT_NAME", null);
            SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
            selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            DataObject policyDataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator policyIterator = policyDataObject.getRows("CompliancePolicy");

            while (policyIterator.hasNext()) {
               Row policyRow = (Row)policyIterator.next();
               Long layoutID = (Long)policyRow.get("LAYOUT_ID");
               Row layoutRow = policyDataObject.getRow("ADSLayout", new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutID, 0));
               String layoutName = (String)layoutRow.get("LAYOUT_NAME");
               boolean ispredefined = (Boolean)policyRow.get("IS_PREDEFINED");
               if (ispredefined && rb.getString(layoutName).equalsIgnoreCase(newLayoutName) || layoutName.equalsIgnoreCase(newLayoutName)) {
                  throw BaseStatusCode.getBaseStatusCode(2000);
               }

               Long priorityId = (Long)layoutRow.get("PRIORITY_ID");
               if (newPriorityId < priorityId) {
                  newPriorityId = priorityId;
               }

               layoutGroupId = (Long)layoutRow.get("LAYOUT_GROUP_ID");
            }

            if (layoutGroupId != null) {
               newPriorityId = newPriorityId + 1L;
               DataObject newDataObject = DataAccess.constructDataObject();
               String description = requestJSON.optString("DESCRIPTION", "-");
               if (description.trim().isEmpty()) {
                  description = "-";
               }

               Row newLayoutRow = new Row("ADSLayout");
               newLayoutRow.set("LAYOUT_NAME", newLayoutName);
               newLayoutRow.set("LAYOUT_GROUP_ID", layoutGroupId);
               newLayoutRow.set("PRIORITY_ID", newPriorityId);
               newLayoutRow.set("USER_ID", userId);
               newDataObject.addRow(newLayoutRow);
               Row compliancePolicyRow = new Row("CompliancePolicy");
               compliancePolicyRow.set("LAYOUT_ID", newLayoutRow.get("LAYOUT_ID"));
               compliancePolicyRow.set("DESCRIPTION", description);
               compliancePolicyRow.set("IS_PREDEFINED", false);
               compliancePolicyRow.set("IS_ENABLED", true);
               newDataObject.addRow(compliancePolicyRow);

               for (int i = 0; i < jsonArray.length(); i++) {
                  JSONObject tabJSON = jsonArray.getJSONObject(i);
                  String criteriaName = tabJSON.optString("CRITERIA_NAME", null);
                  if (criteriaName != null) {
                     tabJSON.put("TAB_CRITERIA", requestJSON.getJSONObject(criteriaName));
                  }

                  addNewTabDataToDataObject(newLayoutRow, tabJSON, newDataObject, null, i + 1);
               }

               CommonUtil.getPersistence().update(newDataObject);
               status = true;
            }

            return status;
         } catch (BaseStatusCode var19) {
            LOGGER.log(Level.SEVERE, "Exception while performing action in saveNewCompliance : ", (Throwable)var19);
            throw var19;
         } catch (Exception var20) {
            LOGGER.log(Level.SEVERE, "Exception while performing action in saveNewCompliance : ", (Throwable)var20);
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static boolean updateCompliance(Long userId, JSONObject requestJSON, Locale locale, HttpServletRequest request) throws Exception {
      boolean status = false;
      if (requestJSON != null && requestJSON.has("COMP_DATA")) {
         Long layoutId = requestJSON.getLong("LAYOUT_ID");
         String newLayoutName = requestJSON.optString("LAYOUT_NAME", null);
         boolean isPredefinedCompliance = ComplianceUtils.isPredefinedCompliance(layoutId);
         JSONArray tabsArray = requestJSON.getJSONArray("COMP_DATA");
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         SelectQueryImpl policyselectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         policyselectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         policyselectQuery.addSelectColumn(Column.getColumn(null, "*"));
         DataObject policyDataObject = CommonUtil.getPersistence().get(policyselectQuery);
         Iterator policyIterator = policyDataObject.getRows("CompliancePolicy");
         if (!isPredefinedCompliance) {
            while (policyIterator.hasNext()) {
               Row policyRow = (Row)policyIterator.next();
               Long layoutIDValue = (Long)policyRow.get("LAYOUT_ID");
               Row layoutRow = policyDataObject.getRow("ADSLayout", new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutIDValue, 0));
               String layoutName = (String)layoutRow.get("LAYOUT_NAME");
               boolean ispredefined = (Boolean)policyRow.get("IS_PREDEFINED");
               if (!layoutIDValue.equals(layoutId)
                  && (ispredefined && rb.getString(layoutName).equalsIgnoreCase(newLayoutName) || layoutName.equalsIgnoreCase(newLayoutName))) {
                  throw BaseStatusCode.getBaseStatusCode(2000);
               }
            }
         }

         SelectQueryImpl selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
         Criteria criteria = new Criteria(Column.getColumn("CompliancePolicy", "LAYOUT_ID"), layoutId, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         ArrayList<String> overallReportGroupList = new ArrayList<>();
         ArrayList<Long> componentIdList = new ArrayList<>();
         long policyId = requestJSON.optLong("POLICY_ID");
         if (dataObject != null) {
            Row compliancePolicyRow = dataObject.getRow("CompliancePolicy");
            Row updateLayoutRow = dataObject.getRow("ADSLayout");
            if (!isPredefinedCompliance) {
               dataObject.updateRow(updateLayoutRow);
               Row updateCompliancePolicyRow = dataObject.getRow("CompliancePolicy");
               String description = requestJSON.optString("DESCRIPTION", "-");
               if (description.trim().isEmpty()) {
                  description = "-";
               }

               updateCompliancePolicyRow.set("DESCRIPTION", description);
               dataObject.updateRow(updateCompliancePolicyRow);
            }

            requestJSON.put("LAYOUT_NAME", rb.getString(updateLayoutRow.get("LAYOUT_NAME").toString()));
            String[] tabNamesArray = new String[tabsArray.length()];

            for (int i = 0; i < tabsArray.length(); i++) {
               JSONObject tabJSON = tabsArray.getJSONObject(i);
               String criteriaName = tabJSON.optString("CRITERIA_NAME", null);
               JSONObject tabCriteria = requestJSON.optJSONObject(criteriaName);
               tabJSON.put("TAB_CRITERIA", tabCriteria);
               String tabName = tabJSON.optString("TAB_NAME", null);
               tabNamesArray[i] = tabName;
               Long priorityId = 0L;
               Row updateTabRow = dataObject.getRow("ADSLayoutTabs", new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), tabName, 0));
               if (updateTabRow != null) {
                  Long tabId = (Long)updateTabRow.get("TAB_ID");
                  Row updateComplianceCategoryCriteriaRow = dataObject.getRow(
                     "ComplianceCategoryCriteria", new Criteria(Column.getColumn("ComplianceCategoryCriteria", "TAB_ID"), tabId, 0)
                  );
                  JSONArray selectedGroups = tabCriteria != null ? tabCriteria.optJSONArray("SELECTED_GROUPS") : null;
                  JSONArray selectedElements = tabCriteria != null ? tabCriteria.optJSONArray("SELECTED_ELEMENTS") : null;
                  if (updateComplianceCategoryCriteriaRow != null) {
                     if ((selectedGroups == null || selectedGroups.length() == 0) && (selectedElements == null || selectedElements.length() == 0)) {
                        dataObject.deleteRow(updateComplianceCategoryCriteriaRow);
                     } else {
                        updateComplianceCategoryCriteriaRow.set("REPORT_CRITERIA", tabCriteria);
                        dataObject.updateRow(updateComplianceCategoryCriteriaRow);
                     }
                  } else if (tabCriteria != null
                     && tabCriteria.has("GROUP_DATA")
                     && (selectedGroups != null && selectedGroups.length() != 0 || selectedElements != null && selectedElements.length() != 0)) {
                     Row newComplianceCategoryCriteriaRow = new Row("ComplianceCategoryCriteria");
                     newComplianceCategoryCriteriaRow.set("TAB_ID", updateTabRow.get("TAB_ID"));
                     newComplianceCategoryCriteriaRow.set("LAYOUT_ID", updateLayoutRow.get("LAYOUT_ID"));
                     newComplianceCategoryCriteriaRow.set("REPORT_CRITERIA", tabCriteria);
                     dataObject.addRow(newComplianceCategoryCriteriaRow);
                  }

                  if (tabJSON.has("REPORT_GROUP_LIST")) {
                     JSONArray reportGroupList = tabJSON.getJSONArray("REPORT_GROUP_LIST");

                     for (int j = 0; j < reportGroupList.length(); j++) {
                        JSONObject reportGroup = reportGroupList.getJSONObject(j);
                        String groupName = reportGroup.optString("GROUP_NAME", null);
                        overallReportGroupList.add(groupName);
                        JSONObject groupCriteria = reportGroup.optJSONObject("REPORT_CRITERIA");
                        Criteria componentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_NAME"), groupName, 0);
                        Row componentRow = dataObject.getRow("ADSModuleVsComponent", componentCriteria);
                        if (componentRow != null) {
                           componentIdList.add((Long)componentRow.get("COMPONENT_ID"));
                           Criteria reportGroupCriteria = new Criteria(
                              Column.getColumn("ComplianceReportGroupCriteria", "COMPONENT_ID"), componentRow.get("COMPONENT_ID"), 0
                           );
                           reportGroupCriteria = reportGroupCriteria.and(
                              new Criteria(Column.getColumn("ComplianceReportGroupCriteria", "LAYOUT_ID"), layoutId, 0)
                           );
                           Row updateReportGroupCriteriaRow = dataObject.getRow("ComplianceReportGroupCriteria", reportGroupCriteria);
                           if (groupCriteria != null && groupCriteria.length() != 0) {
                              if (updateReportGroupCriteriaRow != null) {
                                 updateReportGroupCriteriaRow.set("REPORT_CRITERIA", groupCriteria);
                                 dataObject.updateRow(updateReportGroupCriteriaRow);
                              } else {
                                 Row newReportGroupCriteriaRow = new Row("ComplianceReportGroupCriteria");
                                 newReportGroupCriteriaRow.set("COMPONENT_ID", componentRow.get("COMPONENT_ID"));
                                 newReportGroupCriteriaRow.set("LAYOUT_ID", layoutId);
                                 newReportGroupCriteriaRow.set("REPORT_CRITERIA", groupCriteria.toString());
                                 dataObject.addRow(newReportGroupCriteriaRow);
                              }
                           } else if (updateReportGroupCriteriaRow != null) {
                              dataObject.deleteRow(updateReportGroupCriteriaRow);
                           }
                        } else if (!isPredefinedCompliance) {
                           Criteria groupPriorityCriteria = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0);
                           if (priorityId == 0L) {
                              priorityId = DBUtilHandler.getMaximumValue("ADSTabVsContainer", "PRIORITY_ID", groupPriorityCriteria);
                           }

                           priorityId = priorityId + 1L;
                           String priorityIdString = priorityId.toString();
                           addNewReportGroupToDataObject(updateLayoutRow, updateTabRow, reportGroup, dataObject, new Integer(priorityIdString));
                        }
                     }
                  }
               } else if (!isPredefinedCompliance) {
                  addNewTabDataToDataObject(updateLayoutRow, tabJSON, dataObject, overallReportGroupList, i + 1);
               }

               if (tabJSON.has("RULE_DATA")) {
                  SelectQuery ruleParamMappingQuery = new SelectQueryImpl(Table.getTable("FwComplianceRuleParamMapping"));
                  ruleParamMappingQuery.addSelectColumn(Column.getColumn("FwComplianceRuleParamMapping", "*"));
                  ruleParamMappingQuery.setCriteria(
                     new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "POLICY_ID"), compliancePolicyRow.get("POLICY_ID"), 0)
                  );
                  DataObject ruleParamMappingObject = CommonUtil.getPersistence().get(ruleParamMappingQuery);
                  JSONArray ruleParamMapping = tabJSON.getJSONArray("RULE_DATA");

                  for (int jx = 0; jx < ruleParamMapping.length(); jx++) {
                     JSONArray paramData = ruleParamMapping.getJSONObject(jx).getJSONArray("PARAM_DATA");

                     for (int k = 0; k < paramData.length(); k++) {
                        JSONObject data = paramData.getJSONObject(k);
                        Row row = ruleParamMappingObject.getRow(
                           "FwComplianceRuleParamMapping", new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "MAP_ID"), data.getLong("ID"), 0)
                        );
                        row.set("PARAM_VALUE", data.getString("VALUE"));
                        ruleParamMappingObject.updateRow(row);
                     }
                  }

                  CommonUtil.getPersistence().update(ruleParamMappingObject);
               }
            }

            if (!isPredefinedCompliance) {
               dataObject.deleteRows("ADSLayoutTabs", new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), tabNamesArray, 9));
               if (overallReportGroupList.size() > 0) {
                  dataObject.deleteRows(
                     "ADSLayoutContainers", new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_NAME"), overallReportGroupList.toArray(), 9)
                  );
               }
            }

            if (componentIdList != null && componentIdList.size() > 0) {
               dataObject.deleteRows(
                  "ComplianceReportGroupCriteria",
                  new Criteria(Column.getColumn("ComplianceReportGroupCriteria", "COMPONENT_ID"), componentIdList.toArray(), 9)
               );
            }

            CommonUtil.getPersistence().update(dataObject);
            status = true;
            Boolean isSecurityPosture = (Boolean)compliancePolicyRow.get("IS_SECURITY_POSTURE");
            if (isSecurityPosture || ComplianceUtil.isAnalysisSupported(compliancePolicyRow, null, userId, request)) {
               ComplianceHandler.percentageAnalysis(policyId, !isPredefinedCompliance, false);
            }

            if (isSecurityPosture
               || (Boolean)compliancePolicyRow.get("IS_ANALYSIS_SUPPORTED")
                  && ComplianceHandler.isGapAnalysisFeatureEnabled()
                  && ComplianceHandler.isOperationAuthorized(request, "VIEW_GAP_ANALYSIS", null, userId)) {
               JSONObject params = new JSONObject();
               params.put("POLICY_ID", policyId);
               params.put("USER_ID", userId);
               params.put("LAYOUT_NAME", updateLayoutRow.get("LAYOUT_NAME"));
               params.put("IS_ANALYSIS_SUPPORTED", compliancePolicyRow.get("IS_ANALYSIS_SUPPORTED"));
               ComplianceHandler.postManagerProcess(params);
            }
         }

         return status;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static JSONObject editCompliance(HttpServletRequest request, JSONObject requestJSON, Locale locale) throws Exception {
      JSONObject responseJSON = new JSONObject();
      if (requestJSON != null) {
         Long layoutId = requestJSON.getLong("LAYOUT_ID");
         boolean isPredefinedCompliance = ComplianceUtils.isPredefinedCompliance(layoutId);
         boolean selectAllElementsByDefault = false;
         SelectQueryImpl selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0));
         DataObject selectedDataObject = CommonUtil.getPersistence().get(selectQuery);
         DataObject reportGroupVsTabDataObject;
         if (!isPredefinedCompliance) {
            SelectQuery reportGroupVsTabNameQuery = getComplianceReportGroupQuery();
            reportGroupVsTabDataObject = CommonUtil.getPersistence().get(reportGroupVsTabNameQuery);
         } else {
            reportGroupVsTabDataObject = selectedDataObject;
         }

         Row compliancePolicyRow = selectedDataObject.getRow("CompliancePolicy");
         boolean isSecurityPosture = (Boolean)compliancePolicyRow.get("IS_SECURITY_POSTURE");
         boolean isAnalysisSupported = ComplianceUtil.isAnalysisSupported(compliancePolicyRow, null, UserHandler.getUserId(), request);
         Long policyId = requestJSON.getLong("POLICY_ID");
         DataObject ruleVsTabDataObject = null;
         if (isSecurityPosture || isAnalysisSupported) {
            List<Column> columnList = new ArrayList<>();
            columnList.add(Column.getColumn("FwComplianceRules", "*"));
            columnList.add(Column.getColumn("FwComplianceRuleParams", "*"));
            columnList.add(Column.getColumn("FwComplianceRuleParamMapping", "*"));
            columnList.add(Column.getColumn("FwCompliancePolicyVsCriteria", "*"));
            columnList.add(Column.getColumn("FwSourceCriteria", "*"));
            columnList.add(Column.getColumn("FwComplianceRulesVsPolicyCriteria", "*"));
            columnList.add(Column.getColumn("CompliancePolicy", "*"));
            columnList.add(Column.getColumn("ComplianceTabs", "*"));
            Criteria criteria = new Criteria(Column.getColumn("FwCompliancePolicyVsCriteria", "POLICY_ID"), policyId, 0);
            ruleVsTabDataObject = ComplianceDBUtil.getComplianceAnalyzerDataObject(
               policyId, false, columnList, criteria, true, true, false, false, false, false, false, false, true, true
            );
         }

         boolean isRuleListAvailable = ruleVsTabDataObject != null && ruleVsTabDataObject.containsTable("FwComplianceRules");
         ArrayList<Long> requiredProducts = ComplianceUtil.getRequiredProducts(reportGroupVsTabDataObject, ruleVsTabDataObject);
         ArrayList<Long> runningProductList = ComplianceUtils.getRunningProductIdsOfAllReports(requiredProducts);
         ArrayList<String> selectedTabsList = new ArrayList<>();
         if (selectedDataObject != null && selectedDataObject.containsTable("ADSLayoutTabs")) {
            Row layoutRow = selectedDataObject.getRow("ADSLayout");
            ADSResourceBundle rb = null;
            String layoutName = (String)layoutRow.get("LAYOUT_NAME");

            try {
               rb = I18N.getInstance().getBundle(locale);
            } catch (Exception var66) {
               LOGGER.log(Level.SEVERE, "Exception in getting resource bundle : ", (Throwable)var66);
            }

            responseJSON.put("LAYOUT_NAME", layoutName);
            responseJSON.put("IS_PREDEFINED", isPredefinedCompliance);
            responseJSON.put(
               "DESCRIPTION", isPredefinedCompliance ? rb.getString((String)compliancePolicyRow.get("DESCRIPTION")) : compliancePolicyRow.get("DESCRIPTION")
            );
            Iterator<Row> tabRows = selectedDataObject.getRows("ADSLayoutTabs");
            JSONArray tabsArray = null;
            JSONObject tabsJson = new JSONObject();

            while (tabRows.hasNext()) {
               JSONObject tabJSON = new JSONObject();
               Row tabRow = tabRows.next();
               String tabName = (String)tabRow.get("TAB_NAME");
               Long tabId = (Long)tabRow.get("TAB_ID");
               Long complianceTabId = 0L;
               tabJSON.put("TAB_NAME", tabName);
               tabJSON.put("TAB_ID", tabId.toString());
               Row complianceTabRow = null;
               Criteria complianceTabRowCriteria = new Criteria(Column.getColumn("ComplianceTabs", "TAB_NAME"), tabName, 0);
               if (isSecurityPosture || isAnalysisSupported) {
                  complianceTabRow = ruleVsTabDataObject.getRow("ComplianceTabs", complianceTabRowCriteria);
               }

               if (complianceTabRow == null) {
                  complianceTabRow = reportGroupVsTabDataObject.getRow("ComplianceTabs", complianceTabRowCriteria);
               }

               if (complianceTabRow != null) {
                  tabJSON.put("SELECTOR_DISPLAY_NAME", complianceTabRow.get("SELECTOR_DISPLAY_NAME"));
                  tabJSON.put(
                     "SOURCE_SELECTION", (String)complianceTabRow.get("SOURCE_SELECTION") == null ? JSONObject.NULL : complianceTabRow.get("SOURCE_SELECTION")
                  );
                  tabJSON.put("IS_SECURITY_POSTURE", isSecurityPosture);
                  tabJSON.put("IS_ANALYSIS_SUPPORTED", isAnalysisSupported);
                  tabJSON.put("CRITERIA_NAME", complianceTabRow.get("CRITERIA_NAME"));
                  Integer order = (Integer)complianceTabRow.get("ORDER");
                  complianceTabId = (Long)complianceTabRow.get("TAB_ID");
                  if (!tabsJson.has(order.toString())) {
                     tabsJson.put(order.toString(), tabJSON);
                  }
               }

               selectedTabsList.add(tabName);
               Criteria adsLayoutTabCriteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), tabId, 0);
               Criteria tabVsContainerCriteria = isPredefinedCompliance
                  ? new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0)
                  : new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), tabName, 0);
               boolean showReportGroupList;
               if (requiredProducts.size() == 1 && runningProductList.size() == 1 && CommonUtil.isSameProduct(runningProductList.get(0))) {
                  showReportGroupList = true;
                  ComplianceUtils.setDeviceNotAvailableMessage(tabJSON);
               } else {
                  showReportGroupList = getComponentAvailability(
                     isPredefinedCompliance ? adsLayoutTabCriteria : tabVsContainerCriteria, runningProductList, tabJSON, locale, request
                  );
               }

               if (tabJSON.has("IS_SECURITY_POSTURE")) {
                  tabJSON.remove("IS_SECURITY_POSTURE");
               }

               Iterator<Row> tabVsContainerRows = selectedDataObject.getRows("ADSTabVsContainer", tabVsContainerCriteria);
               JSONArray reportGroupList = new JSONArray();
               ArrayList<Long> selectedComponentIdList = new ArrayList<>();
               if (showReportGroupList) {
                  addReportGroupsData(tabVsContainerRows, selectedDataObject, selectedComponentIdList, tabJSON, reportGroupList, isPredefinedCompliance, rb);
               }

               if (selectedComponentIdList.size() > 0 && showReportGroupList) {
                  if (!tabJSON.has("CRITERIA_NAME") && complianceTabRow != null) {
                     Criteria complianceReportGroupVsTabCriteria = new Criteria(Column.getColumn("ComplianceReportGroupVsTab", "TAB_ID"), complianceTabId, 0);
                     Row complianceReportGroupVsTabRow = reportGroupVsTabDataObject.getRow("ComplianceReportGroupVsTab", complianceReportGroupVsTabCriteria);
                     if (complianceReportGroupVsTabRow != null) {
                        Long componentId = (Long)complianceReportGroupVsTabRow.get("COMPONENT_ID");
                        Criteria componentToReportGroupCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
                        Row reportGroupRow = reportGroupVsTabDataObject.getRow("ComplianceReportGroup", componentToReportGroupCriteria);
                        tabJSON.put("CRITERIA_NAME", reportGroupRow.get("CRITERIA_NAME"));
                     }
                  }

                  Criteria predefinedTabRowCriteria = new Criteria(
                     Column.getColumn("ComplianceReportGroupVsTab", "COMPONENT_ID"), selectedComponentIdList.toArray(), 9
                  );
                  predefinedTabRowCriteria = predefinedTabRowCriteria.and(
                     new Criteria(Column.getColumn("ComplianceReportGroupVsTab", "TAB_ID"), complianceTabId, 0)
                  );
                  Iterator<Row> complianceReportGroupVsTabRows = reportGroupVsTabDataObject.getRows("ComplianceReportGroupVsTab", predefinedTabRowCriteria);

                  while (complianceReportGroupVsTabRows != null && complianceReportGroupVsTabRows.hasNext() && !isPredefinedCompliance) {
                     Row complianceReportGroupVsTabRow = complianceReportGroupVsTabRows.next();
                     Long componentId = (Long)complianceReportGroupVsTabRow.get("COMPONENT_ID");
                     Criteria moduleComponentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0);
                     Row moduleComponentRow = reportGroupVsTabDataObject.getRow("ADSModuleVsComponent", moduleComponentCriteria);
                     Criteria componentToReportGroupCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
                     Row reportGroupRow = reportGroupVsTabDataObject.getRow("ComplianceReportGroup", componentToReportGroupCriteria);
                     if (reportGroupRow != null && moduleComponentRow != null) {
                        JSONObject reportGroupJSON = new JSONObject();
                        Long groupId = (Long)reportGroupRow.get("COMPONENT_ID");
                        String subHeadName = (String)reportGroupRow.get("SUB_HEAD_NAME");
                        String groupName = (String)moduleComponentRow.get("COMPONENT_NAME");
                        JSONArray additionalCriteriaArray = new JSONArray();
                        Criteria reportGroupToAdditionalCriteria = new Criteria(
                           Column.getColumn("ComplianceReportGroupVsCriteriaComponent", "COMPONENT_ID"), componentId, 0
                        );
                        Iterator<Row> reportGroupToAdditionalCriteriaIterator = reportGroupVsTabDataObject.getRows(
                           "ComplianceReportGroupVsCriteriaComponent", reportGroupToAdditionalCriteria
                        );

                        while (reportGroupToAdditionalCriteriaIterator.hasNext()) {
                           JSONObject additionalCriteriaObject = new JSONObject();
                           Row reportGroupToAdditionalCriteriaRow = reportGroupToAdditionalCriteriaIterator.next();
                           Long criteriaComponentId = (Long)reportGroupToAdditionalCriteriaRow.get("CRITERIA_COMPONENT_ID");
                           String multiGroupName = (String)reportGroupToAdditionalCriteriaRow.get("CRITERIA_MULTI_GROUP_NAME");
                           String parentCompName = (String)reportGroupToAdditionalCriteriaRow.get("PARENT_COMPONENT_NAME");
                           if (parentCompName != null) {
                              reportGroupJSON.put("ADDITIONAL_CRITERIA_COMPONENT_NAME", parentCompName);
                           }

                           if (multiGroupName != null) {
                              additionalCriteriaObject.put("CRITERIA_MULTI_GROUP_NAME", multiGroupName);
                           }

                           if (criteriaComponentId != null) {
                              additionalCriteriaObject.put("CRITERIA_COMPONENT_ID", criteriaComponentId.toString());
                              Row criteriaComponentRow = reportGroupVsTabDataObject.getRow(
                                 "ComplianceAdditionalCriteriaComponent",
                                 new Criteria(Column.getColumn("ComplianceAdditionalCriteriaComponent", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
                              );
                              if (criteriaComponentRow != null) {
                                 String componentType = (String)criteriaComponentRow.get("CRITERIA_UI_COMPONENT_TYPE");
                                 String componentDataSource = (String)criteriaComponentRow.get("CRITERIA_DATA_SOURCE");
                                 String componentName = (String)criteriaComponentRow.get("CRITERIA_COMPONENT_NAME");
                                 additionalCriteriaObject.put("CRITERIA_UI_COMPONENT_TYPE", componentType);
                                 additionalCriteriaObject.put("CRITERIA_COMPONENT_NAME", componentName);
                                 additionalCriteriaObject.put("CRITERIA_DATA_SOURCE", componentDataSource);
                                 if (componentDataSource != null && componentDataSource.equalsIgnoreCase("DATABASE")) {
                                    JSONArray criteriaFields = JSONUtil.getTableDataAsJSON(
                                       "ComplianceAdditionalCriteriaFields",
                                       new Criteria(Column.getColumn("ComplianceAdditionalCriteriaFields", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
                                    );

                                    for (int i = 0; i < criteriaFields.length(); i++) {
                                       JSONObject criteriaFieldRow = criteriaFields.getJSONObject(i);
                                       if (criteriaFieldRow.has("CRITERIA_COMPONENT_ID")) {
                                          criteriaFieldRow.put("CRITERIA_COMPONENT_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_COMPONENT_ID")));
                                       }

                                       if (criteriaFieldRow.has("CRITERIA_FIELD_ID")) {
                                          criteriaFieldRow.put("CRITERIA_FIELD_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_FIELD_ID")));
                                       }

                                       if (criteriaFieldRow.has("DISPLAY_NAME")) {
                                          String displayName = criteriaFieldRow.optString("DISPLAY_NAME", null);
                                          if (displayName != null && !displayName.trim().isEmpty()) {
                                             criteriaFieldRow.put("DISPLAY_NAME", rb.getString(displayName));
                                          }
                                       }
                                    }

                                    additionalCriteriaObject.put("CRITERIA_FIELDS", criteriaFields);
                                 }
                              }
                           }

                           additionalCriteriaArray.put(additionalCriteriaObject);
                        }

                        reportGroupJSON.put("ADDITIONAL_CRITERIA", additionalCriteriaArray);
                        if (!tabJSON.has("subHead") && subHeadName != null && !subHeadName.isEmpty()) {
                           tabJSON.put("subHead", subHeadName);
                        }

                        reportGroupJSON.put("GROUP_NAME", groupName);
                        reportGroupJSON.put("GROUP_ID", groupId.toString());
                        reportGroupJSON.put("IS_SELECTED", false);
                        reportGroupList.put(reportGroupJSON);
                     }
                  }
               }

               if (isRuleListAvailable && complianceTabRow != null) {
                  String criteriaName = complianceTabRow.get("CRITERIA_NAME").toString();
                  Row complianceRuleRow = ruleVsTabDataObject.getRow("FwComplianceRules");
                  if (complianceRuleRow != null) {
                     tabJSON.put("CRITERIA_NAME", complianceTabRow.get("CRITERIA_NAME"));
                     tabJSON.put("RULE_DATA", ComplianceRuleUtil.getRuleData(criteriaName, ruleVsTabDataObject));
                  }
               }

               if (showReportGroupList) {
                  if (reportGroupList.length() != 0) {
                     tabJSON.put("REPORT_GROUP_LIST", reportGroupList);
                  }

                  tabJSON.put("removeNotAvailableMessage", true);
               }
            }

            if (!isPredefinedCompliance) {
               Criteria nonSelectedTabsCriteria = new Criteria(Column.getColumn("ComplianceTabs", "TAB_NAME"), selectedTabsList.toArray(), 9);
               Iterator<Row> nonSelectedComplianceTabRows = reportGroupVsTabDataObject.getRows("ComplianceTabs", nonSelectedTabsCriteria);
               ArrayList<Long> nonSelectedTabIdsList = new ArrayList<>();

               while (nonSelectedComplianceTabRows.hasNext()) {
                  Row nonSelectedTabRow = nonSelectedComplianceTabRows.next();
                  Long tabIdx = (Long)nonSelectedTabRow.get("TAB_ID");
                  nonSelectedTabIdsList.add(tabIdx);
               }

               if (nonSelectedTabIdsList.size() > 0) {
                  Criteria nonSelectedReportGroupsCriteria = new Criteria(
                     Column.getColumn("ComplianceReportGroupVsTab", "TAB_ID"), nonSelectedTabIdsList.toArray(), 8
                  );
                  Iterator<Row> nonSelectedReportGroupRows = reportGroupVsTabDataObject.getRows("ComplianceReportGroupVsTab", nonSelectedReportGroupsCriteria);

                  while (nonSelectedReportGroupRows.hasNext()) {
                     Row reportGroupRow = nonSelectedReportGroupRows.next();
                     addSingleReportGroupRow(reportGroupRow, tabsJson, reportGroupVsTabDataObject, runningProductList, locale, request);
                  }

                  Iterator<String> tabIds = tabsJson.keys();

                  while (tabIds.hasNext()) {
                     String tabIdx = tabIds.next();
                     JSONObject tabDetails = (JSONObject)tabsJson.get(tabIdx);
                     tabDetails.remove("showReportList");
                  }
               }
            }

            tabsArray = JSONUtil.getOrderedJSONArray(tabsJson);
            responseJSON.put("compData", tabsArray);
            HashMap<String, HashMap<String, JSONObject>> criteriaNameVsSelElementsMap = new HashMap<>();
            HashMap<String, HashSet<String>> criteriaNameVsSelGroupsMap = new HashMap<>();
            Iterator<Row> categoryCriteriaIterator = selectedDataObject.getRows("ComplianceCategoryCriteria");

            while (categoryCriteriaIterator.hasNext()) {
               Row categoryCriteriaRow = categoryCriteriaIterator.next();
               String categoryCriteriaString = (String)categoryCriteriaRow.get("REPORT_CRITERIA");

               try {
                  JSONObject tabCriteriaFromDB = new JSONObject(categoryCriteriaString);
                  JSONArray selectedGroupsFromDB = tabCriteriaFromDB.optJSONArray("SELECTED_GROUPS");
                  if (tabCriteriaFromDB.has("CRITERIA_NAME")) {
                     String criteriaName = tabCriteriaFromDB.optString("CRITERIA_NAME", null);
                     HashMap<String, JSONObject> elementIdVsElementMap = null;
                     if (criteriaNameVsSelElementsMap.containsKey(criteriaName)) {
                        elementIdVsElementMap = criteriaNameVsSelElementsMap.get(criteriaName);
                     } else {
                        elementIdVsElementMap = new HashMap<>();
                        criteriaNameVsSelElementsMap.put(criteriaName, elementIdVsElementMap);
                     }

                     JSONArray groupArrayFromTable = tabCriteriaFromDB.optJSONArray("GROUP_DATA");
                     JSONArray selectedElementsArray = new JSONArray();
                     if (groupArrayFromTable != null && groupArrayFromTable.length() > 0) {
                        for (int i = 0; i < groupArrayFromTable.length(); i++) {
                           JSONObject elementJSON = groupArrayFromTable.getJSONObject(i);
                           if (elementJSON.has("ELEMENTS")) {
                              JSONArray elementsArray = elementJSON.getJSONArray("ELEMENTS");

                              for (int k = 0; k < elementsArray.length(); k++) {
                                 JSONObject elementJSONObject = elementsArray.getJSONObject(k);
                                 String elementId = String.valueOf(elementJSONObject.get("ELEMENT_ID"));
                                 selectedElementsArray.put(elementId);
                                 elementIdVsElementMap.put(elementId, elementJSONObject);
                              }
                           }
                        }
                     }

                     if (selectedGroupsFromDB != null) {
                        for (Object groupId : selectedGroupsFromDB) {
                           if (criteriaNameVsSelGroupsMap.containsKey(criteriaName)) {
                              criteriaNameVsSelGroupsMap.get(criteriaName).add(groupId.toString());
                           } else {
                              HashSet<String> groupIdSet = new HashSet<>();
                              groupIdSet.add(groupId.toString());
                              criteriaNameVsSelGroupsMap.put(criteriaName, groupIdSet);
                           }
                        }
                     }
                  }
               } catch (JSONException var68) {
                  LOGGER.log(Level.SEVERE, "Exception while performing action in edit Compliance : ", (Throwable)var68);
               }
            }

            ArrayList availableElementIdList = new ArrayList();
            HashMap<Long, HashSet<String>> runningProductsMapWithCriteriaName = ComplianceUtil.getRunningProductIdsWithCriteriaName(
               reportGroupVsTabDataObject, ruleVsTabDataObject
            );
            HashMap<String, HashSet<String>> criteriaNameVsAvailableElementsMap = new HashMap<>();
            HashMap<String, HashSet<String>> criteriaNameVsAvailableGroupsMap = new HashMap<>();

            for (Long productId : runningProductsMapWithCriteriaName.keySet()) {
               for (String criteriaNamex : runningProductsMapWithCriteriaName.get(productId)) {
                  JSONObject criteriaRequestJSON = new JSONObject();
                  criteriaRequestJSON.put("CRITERIA_NAME", criteriaNamex);
                  criteriaRequestJSON.put("IS_ANALYSIS_SUPPORTED", isAnalysisSupported);
                  JSONObject reportCriteriaFromProduct = ComplianceUtils.getReportCriteria(productId, criteriaRequestJSON, true);
                  criteriaNamex = handleTabsJsonBasedOnReportCriteria(tabsJson, reportCriteriaFromProduct, criteriaNamex, productId, locale);
                  HashSet<String> overallAvailableElementSet = null;
                  if (criteriaNameVsAvailableElementsMap.containsKey(criteriaNamex)) {
                     overallAvailableElementSet = criteriaNameVsAvailableElementsMap.get(criteriaNamex);
                  } else if (reportCriteriaFromProduct.optBoolean("IS_PRODUCT_RUNNING", true)) {
                     overallAvailableElementSet = new HashSet<>();
                     criteriaNameVsAvailableElementsMap.put(criteriaNamex, overallAvailableElementSet);
                  }

                  if (reportCriteriaFromProduct.has("CRITERIA_NAME")) {
                     if (responseJSON.has(reportCriteriaFromProduct.optString("CRITERIA_NAME", null))) {
                        JSONObject reportCriteriaFromTable = responseJSON.getJSONObject(reportCriteriaFromProduct.optString("CRITERIA_NAME", null));
                        JSONArray groupArray = reportCriteriaFromProduct.optJSONArray("GROUP_DATA");
                        if (groupArray != null && groupArray.length() > 0) {
                           for (int ix = 0; ix < groupArray.length(); ix++) {
                              JSONObject elementJSON = groupArray.getJSONObject(ix);
                              String groupIdx = elementJSON.optString("GROUP_ID", "");
                              if (criteriaNameVsSelGroupsMap.containsKey(criteriaNamex) && criteriaNameVsSelGroupsMap.get(criteriaNamex).contains(groupIdx)) {
                                 if (criteriaNameVsAvailableGroupsMap.containsKey(criteriaNamex)) {
                                    criteriaNameVsAvailableGroupsMap.get(criteriaNamex).add(groupIdx);
                                 } else {
                                    HashSet<String> selectedGroupSet = new HashSet<>();
                                    selectedGroupSet.add(groupIdx);
                                    criteriaNameVsAvailableGroupsMap.put(criteriaNamex, selectedGroupSet);
                                 }
                              }

                              JSONArray elementsArray = new JSONArray();
                              if (elementJSON.has("ELEMENTS")) {
                                 elementsArray = elementJSON.getJSONArray("ELEMENTS");
                              }

                              for (int k = 0; k < elementsArray.length(); k++) {
                                 JSONObject elementJSONObject = elementsArray.getJSONObject(k);
                                 if (elementJSONObject.has("ELEMENT_ID")) {
                                    String elementId = elementJSONObject.optString("ELEMENT_ID", null);
                                    overallAvailableElementSet.add(elementId);
                                    if (availableElementIdList.contains(elementId)) {
                                       if (elementJSONObject.has("ADDITIONAL_CRITERIA")) {
                                          JSONArray existingGroupArray = reportCriteriaFromTable.getJSONArray("GROUP_DATA");

                                          for (int j = 0; j < existingGroupArray.length(); j++) {
                                             JSONObject existingGroupObject = existingGroupArray.getJSONObject(j);
                                             String existingGroupObjectId = existingGroupObject.optString("GROUP_ID", "");
                                             if (groupIdx != null && groupIdx.equalsIgnoreCase(existingGroupObjectId)
                                                || groupIdx == null
                                                || "".equals(groupIdx)) {
                                                JSONArray existingElementsArray = existingGroupObject.getJSONArray("ELEMENTS");

                                                for (int l = 0; l < existingElementsArray.length(); l++) {
                                                   JSONObject existingElementObject = existingElementsArray.getJSONObject(l);
                                                   String existingElementId = existingElementObject.optString("ELEMENT_ID", null);
                                                   if (existingElementId.equalsIgnoreCase(elementId)) {
                                                      if (criteriaNameVsSelElementsMap.containsKey(criteriaNamex)) {
                                                         HashMap<String, JSONObject> elementIdVsElementMapx = criteriaNameVsSelElementsMap.get(criteriaNamex);
                                                         if (elementIdVsElementMapx.containsKey(elementId)) {
                                                            JSONObject elementDetails = elementIdVsElementMapx.get(elementId);
                                                            Iterator<String> iterator = elementDetails.keys();

                                                            while (iterator.hasNext()) {
                                                               String key = iterator.next();
                                                               if (!existingElementObject.has(key)) {
                                                                  existingElementObject.put(key, elementDetails.get(key));
                                                               }
                                                            }
                                                         }
                                                      }

                                                      if (!ComplianceUtil.isSecurityPosture(policyId)) {
                                                         existingElementObject.put("ADDITIONAL_CRITERIA", elementJSONObject.get("ADDITIONAL_CRITERIA"));
                                                      }
                                                      break;
                                                   }
                                                }
                                             }
                                          }
                                       }
                                    } else {
                                       JSONArray existingGroupArray = reportCriteriaFromTable.getJSONArray("GROUP_DATA");
                                       boolean elementInserted = false;

                                       for (int jx = 0; jx < existingGroupArray.length(); jx++) {
                                          JSONObject existingGroupObject = existingGroupArray.getJSONObject(jx);
                                          String existingGroupObjectId = existingGroupObject.optString("GROUP_ID", "");
                                          if (groupIdx != null && groupIdx.equalsIgnoreCase(existingGroupObjectId) || groupIdx == null || "".equals(groupIdx)) {
                                             boolean elementExist = false;
                                             JSONArray existingElementsArray = existingGroupObject.getJSONArray("ELEMENTS");

                                             for (int lx = 0; lx < existingElementsArray.length(); lx++) {
                                                JSONObject existingElementObject = existingElementsArray.getJSONObject(lx);
                                                String existingElementId = existingElementObject.optString("ELEMENT_ID", null);
                                                if (existingElementId.equalsIgnoreCase(elementId)) {
                                                   elementExist = true;
                                                }
                                             }

                                             if (!elementExist) {
                                                existingElementsArray.put(elementJSONObject);
                                             }

                                             elementInserted = true;
                                             break;
                                          }
                                       }

                                       if (!elementInserted) {
                                          JSONObject newGroupJSON = new JSONObject();
                                          if (elementJSON.has("GROUP_ID")) {
                                             newGroupJSON.put("GROUP_ID", groupIdx);
                                          }

                                          if (elementJSON.has("GROUP_NAME")) {
                                             newGroupJSON.put("GROUP_NAME", elementJSON.optString("GROUP_NAME", null));
                                          }

                                          JSONArray newElementsJsonArray = new JSONArray();
                                          newElementsJsonArray.put(elementJSONObject);
                                          newGroupJSON.put("ELEMENTS", newElementsJsonArray);
                                          existingGroupArray.put(newGroupJSON);
                                       }

                                       availableElementIdList.add(elementId);
                                    }
                                 }
                              }
                           }
                        }
                     } else if (reportCriteriaFromProduct.has("GROUP_DATA")) {
                        try {
                           JSONArray groupArray = reportCriteriaFromProduct.getJSONArray("GROUP_DATA");

                           for (int ix = 0; ix < groupArray.length(); ix++) {
                              JSONObject groupObject = groupArray.getJSONObject(ix);
                              String groupIdxx = groupObject.optString("GROUP_ID");
                              if (criteriaNameVsSelGroupsMap.containsKey(criteriaNamex) && criteriaNameVsSelGroupsMap.get(criteriaNamex).contains(groupIdxx)) {
                                 if (criteriaNameVsAvailableGroupsMap.containsKey(criteriaNamex)) {
                                    criteriaNameVsAvailableGroupsMap.get(criteriaNamex).add(groupIdxx);
                                 } else {
                                    HashSet<String> selectedGroupSet = new HashSet<>();
                                    selectedGroupSet.add(groupIdxx);
                                    criteriaNameVsAvailableGroupsMap.put(criteriaNamex, selectedGroupSet);
                                 }
                              }

                              if (groupObject.has("ELEMENTS")) {
                                 JSONArray elementsArray = groupObject.getJSONArray("ELEMENTS");

                                 for (int jxx = 0; jxx < elementsArray.length(); jxx++) {
                                    JSONObject elementObject = elementsArray.getJSONObject(jxx);
                                    if (elementObject.has("ELEMENT_ID")) {
                                       String elementId = String.valueOf(elementObject.get("ELEMENT_ID"));
                                       if (criteriaNameVsSelElementsMap.containsKey(criteriaNamex)) {
                                          HashMap<String, JSONObject> elementIdVsElementMapx = criteriaNameVsSelElementsMap.get(criteriaNamex);
                                          if (elementIdVsElementMapx.containsKey(elementId)) {
                                             JSONObject elementObjectFromDB = elementIdVsElementMapx.get(elementId);
                                             if (elementObjectFromDB.has("ADDITIONAL_CRITERIA")) {
                                                elementObject = elementObjectFromDB;
                                             }

                                             elementsArray.put(jxx, elementObject);
                                          }
                                       }

                                       overallAvailableElementSet.add(elementId);
                                       if (!availableElementIdList.contains(elementId)) {
                                          availableElementIdList.add(elementId);
                                       }
                                    }
                                 }

                                 if (elementsArray.length() > 0) {
                                    responseJSON.put(reportCriteriaFromProduct.optString("CRITERIA_NAME"), reportCriteriaFromProduct);
                                 }
                              }
                           }
                        } catch (JSONException var67) {
                           LOGGER.log(Level.SEVERE, "Exception while performing action in edit compliance : ", (Throwable)var67);
                        }
                     } else if (reportCriteriaFromProduct.has("CRITERIA_NAME") && null == reportCriteriaFromProduct.get("CRITERIA_NAME")) {
                        responseJSON.put(reportCriteriaFromProduct.optString("CRITERIA_NAME"), reportCriteriaFromProduct);
                     }
                  }
               }
            }

            for (Entry<String, HashSet<String>> entry : criteriaNameVsAvailableElementsMap.entrySet()) {
               String criteriaNamex = entry.getKey();
               if (criteriaNameVsAvailableElementsMap.containsKey(criteriaNamex) && responseJSON.has(criteriaNamex)) {
                  HashSet<String> overallElementSet = criteriaNameVsAvailableElementsMap.get(criteriaNamex);
                  if (overallElementSet != null && !overallElementSet.isEmpty()) {
                     JSONObject reportCriteria = responseJSON.getJSONObject(criteriaNamex);
                     JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");
                     HashMap<String, JSONObject> selectedElementData = criteriaNameVsSelElementsMap.get(criteriaNamex);
                     HashSet<String> selectedGroupData = criteriaNameVsSelGroupsMap.get(criteriaNamex);
                     Set<String> selectedElementSet = selectedElementData != null ? selectedElementData.keySet() : null;
                     JSONArray finalSelectedElements = new JSONArray();

                     for (int ix = 0; ix < groupArray.length(); ix++) {
                        JSONObject groupObjectx = groupArray.getJSONObject(ix);
                        JSONArray elementsArray = groupObjectx.getJSONArray("ELEMENTS");
                        JSONArray finalElementsArray = new JSONArray();

                        for (int jxxx = 0; jxxx < elementsArray.length(); jxxx++) {
                           if (elementsArray.getJSONObject(jxxx) != null) {
                              JSONObject elementObject = elementsArray.getJSONObject(jxxx);
                              String elementIdx = String.valueOf(elementObject.get("ELEMENT_ID"));
                              if (overallElementSet.contains(elementIdx)) {
                                 finalElementsArray.put(elementObject);
                                 if (selectedElementSet != null
                                       && selectedElementSet.contains(elementIdx)
                                       && (selectedGroupData == null || !selectedGroupData.contains(groupObjectx.get("GROUP_ID").toString()))
                                    || selectAllElementsByDefault) {
                                    finalSelectedElements.put(elementObject.get("ELEMENT_ID"));
                                 }
                              }
                           }
                        }

                        groupObjectx.put("ELEMENTS", finalElementsArray);
                        groupObjectx.put("TOTAL_COUNT", finalElementsArray.length());
                     }

                     if (criteriaNameVsAvailableGroupsMap.containsKey(criteriaNamex)) {
                        HashSet<String> groupIdsSet = criteriaNameVsAvailableGroupsMap.get(criteriaNamex);
                        if (groupIdsSet.size() > 0) {
                           JSONArray selectedGroupsArray = new JSONArray();

                           for (String groupIdxxx : groupIdsSet) {
                              selectedGroupsArray.put(groupIdxxx);
                           }

                           reportCriteria.put("SELECTED_GROUPS", selectedGroupsArray);
                        }
                     }

                     reportCriteria.put("SELECTED_ELEMENTS", finalSelectedElements);
                  } else {
                     responseJSON.remove(criteriaNamex);
                  }
               }
            }

            for (int ix = 0; ix < tabsArray.length(); ix++) {
               JSONObject tabJson = tabsArray.getJSONObject(ix);
               if (!tabJson.has("CRITERIA_NAME") && tabJson.get("SOURCE_SELECTION") != JSONObject.NULL) {
                  tabJson.remove("REPORT_GROUP_LIST");
               } else {
                  String criteriaNamex = tabJson.optString("CRITERIA_NAME", null);
                  if (!responseJSON.has(criteriaNamex) && tabJson.get("SOURCE_SELECTION") != JSONObject.NULL) {
                     tabJson.remove("REPORT_GROUP_LIST");
                     tabJson.remove("RULE_DATA");
                  } else if (criteriaNamex != null
                     || tabJson.has("REPORT_GROUP_LIST") && tabJson.getJSONArray("REPORT_GROUP_LIST").length() > 0
                     || tabJson.optBoolean("removeNotAvailableMessage")) {
                     tabJson.remove("deviceNotAvailable");
                  }
               }

               tabJson.remove("removeNotAvailableMessage");
               if (isTabEmpty(tabJson)) {
                  tabsArray.remove(ix--);
               }
            }
         }

         return responseJSON;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static boolean deleteCompliance(Long layoutId, Long userId) throws Exception {
      boolean status = false;
      Long policyID = 0L;
      boolean isExtensionFeatureEnabled = ObjectFactory.getInstance().getFeatureAdapter().isEnabled("EXTENSION");
      if (layoutId != null && layoutId != 0L && userId != null && userId != 0L) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
         if (isExtensionFeatureEnabled) {
            selectQuery.addJoin(new Join("CompliancePolicy", "FwComplianceVsInstalledExtension", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         } else {
            criteria.and(new Criteria(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"), false, 0));
         }

         if (!UserHandler.isAdmin(userId)) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0));
         }

         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null
            && (
               !(Boolean)dataObject.getFirstValue("CompliancePolicy", "IS_PREDEFINED")
                  || !isExtensionFeatureEnabled
                  || dataObject.containsTable("FwComplianceVsInstalledExtension")
            )) {
            if (dataObject.containsTable("CompliancePolicy")) {
               Row compliancePolicyRow = dataObject.getRow("CompliancePolicy");
               if (compliancePolicyRow != null) {
                  policyID = (Long)compliancePolicyRow.get("POLICY_ID");
               }
            }

            if (dataObject.containsTable("ADSLayout")) {
               Row adsLayoutRow = dataObject.getRow("ADSLayout");
               if (adsLayoutRow != null) {
                  CommonUtil.getPersistence().delete(adsLayoutRow);
                  status = true;
                  ComplianceHandler.deleteScheduleOnComplianceDelete(policyID);
               }
            }

            return status;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static void addReportGroupsData(
      Iterator<Row> tabVsContainerRows,
      DataObject dataObject,
      ArrayList<Long> selectedComponentIdList,
      JSONObject tabJSON,
      JSONArray reportGroupList,
      boolean isPredefinedCompliance,
      ADSResourceBundle adsResourceBundle
   ) throws DataAccessException, JSONException, BaseStatusCode {
      while (tabVsContainerRows.hasNext()) {
         JSONObject reportGroupJSON = null;
         Row tabVsContainerRow = tabVsContainerRows.next();
         Long containerId = (Long)tabVsContainerRow.get("CONTAINER_ID");
         Criteria containerVsComponentCriteria = new Criteria(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"), containerId, 0);
         Row containerVsComponentRow = dataObject.getRow("ADSContainerVsComponent", containerVsComponentCriteria);
         if (containerVsComponentRow != null) {
            Long componentId = (Long)containerVsComponentRow.get("COMPONENT_ID");
            if (selectedComponentIdList != null) {
               selectedComponentIdList.add(componentId);
            }

            Criteria moduleComponentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0);
            Row moduleComponentRow = dataObject.getRow("ADSModuleVsComponent", moduleComponentCriteria);
            Criteria componentToReportGroupCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
            Row reportGroupRow = dataObject.getRow("ComplianceReportGroup", componentToReportGroupCriteria);
            if (reportGroupRow != null && moduleComponentRow != null) {
               reportGroupJSON = new JSONObject();
               String subHeadName = (String)reportGroupRow.get("SUB_HEAD_NAME");
               String groupName = (String)moduleComponentRow.get("COMPONENT_NAME");
               JSONArray additionalCriteriaArray = new JSONArray();
               Criteria reportGroupToAdditionalCriteria = new Criteria(
                  Column.getColumn("ComplianceReportGroupVsCriteriaComponent", "COMPONENT_ID"), componentId, 0
               );
               Iterator<Row> reportGroupToAdditionalCriteriaIterator = dataObject.getRows(
                  "ComplianceReportGroupVsCriteriaComponent", reportGroupToAdditionalCriteria
               );

               while (reportGroupToAdditionalCriteriaIterator.hasNext()) {
                  JSONObject additionalCriteriaObject = new JSONObject();
                  Row reportGroupToAdditionalCriteriaRow = reportGroupToAdditionalCriteriaIterator.next();
                  Long criteriaComponentId = (Long)reportGroupToAdditionalCriteriaRow.get("CRITERIA_COMPONENT_ID");
                  String multiGroupName = (String)reportGroupToAdditionalCriteriaRow.get("CRITERIA_MULTI_GROUP_NAME");
                  String parentCompName = (String)reportGroupToAdditionalCriteriaRow.get("PARENT_COMPONENT_NAME");
                  if (parentCompName != null) {
                     reportGroupJSON.put("ADDITIONAL_CRITERIA_COMPONENT_NAME", parentCompName);
                  }

                  if (multiGroupName != null) {
                     additionalCriteriaObject.put("CRITERIA_MULTI_GROUP_NAME", multiGroupName);
                  }

                  if (criteriaComponentId != null) {
                     additionalCriteriaObject.put("CRITERIA_COMPONENT_ID", criteriaComponentId.toString());
                     Row criteriaComponentRow = dataObject.getRow(
                        "ComplianceAdditionalCriteriaComponent",
                        new Criteria(Column.getColumn("ComplianceAdditionalCriteriaComponent", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
                     );
                     if (criteriaComponentRow != null) {
                        String componentType = (String)criteriaComponentRow.get("CRITERIA_UI_COMPONENT_TYPE");
                        String componentDataSource = (String)criteriaComponentRow.get("CRITERIA_DATA_SOURCE");
                        String componentName = (String)criteriaComponentRow.get("CRITERIA_COMPONENT_NAME");
                        additionalCriteriaObject.put("CRITERIA_UI_COMPONENT_TYPE", componentType);
                        additionalCriteriaObject.put("CRITERIA_COMPONENT_NAME", componentName);
                        additionalCriteriaObject.put("CRITERIA_DATA_SOURCE", componentDataSource);
                        if (componentDataSource != null && componentDataSource.equalsIgnoreCase("DATABASE")) {
                           JSONArray criteriaFields = JSONUtil.getTableDataAsJSON(
                              "ComplianceAdditionalCriteriaFields",
                              new Criteria(Column.getColumn("ComplianceAdditionalCriteriaFields", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
                           );

                           for (int i = 0; i < criteriaFields.length(); i++) {
                              JSONObject criteriaFieldRow = criteriaFields.getJSONObject(i);
                              if (criteriaFieldRow.has("CRITERIA_COMPONENT_ID")) {
                                 criteriaFieldRow.put("CRITERIA_COMPONENT_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_COMPONENT_ID")));
                              }

                              if (criteriaFieldRow.has("CRITERIA_FIELD_ID")) {
                                 criteriaFieldRow.put("CRITERIA_FIELD_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_FIELD_ID")));
                              }

                              if (criteriaFieldRow.has("DISPLAY_NAME")) {
                                 String displayName = criteriaFieldRow.optString("DISPLAY_NAME", null);
                                 if (displayName != null && !displayName.trim().isEmpty()) {
                                    criteriaFieldRow.put("DISPLAY_NAME", adsResourceBundle.getString(displayName));
                                 }
                              }
                           }

                           additionalCriteriaObject.put("CRITERIA_FIELDS", criteriaFields);
                        }
                     }
                  }

                  additionalCriteriaArray.put(additionalCriteriaObject);
               }

               reportGroupJSON.put("ADDITIONAL_CRITERIA", additionalCriteriaArray);
               if (!tabJSON.has("subHead") && subHeadName != null && !subHeadName.isEmpty()) {
                  tabJSON.put("subHead", subHeadName);
               }

               reportGroupJSON.put("GROUP_NAME", groupName);
               reportGroupJSON.put("GROUP_ID", componentId.toString());
               if (selectedComponentIdList != null) {
                  Criteria reportGroupCriteriaObject = new Criteria(Column.getColumn("ComplianceReportGroupCriteria", "COMPONENT_ID"), componentId, 0);
                  Row reportGroupCriteriaRow = dataObject.getRow("ComplianceReportGroupCriteria", reportGroupCriteriaObject);
                  if (reportGroupCriteriaRow != null) {
                     JSONObject reportGroupCriteria = new JSONObject((String)reportGroupCriteriaRow.get("REPORT_CRITERIA"));
                     reportGroupJSON.put("REPORT_CRITERIA", reportGroupCriteria);
                  }

                  reportGroupJSON.put("IS_SELECTED", true);
                  if (isPredefinedCompliance) {
                     reportGroupJSON.put("IS_DISABLED", true);
                  }
               } else {
                  reportGroupJSON.put("IS_SELECTED", false);
               }
            }
         }

         if (reportGroupJSON != null && reportGroupJSON.length() != 0) {
            reportGroupList.put(reportGroupJSON);
         }
      }
   }

   private static void addSingleReportGroupRow(
      Row reportGroupVsTabRow, JSONObject tabsJson, DataObject dataObject, ArrayList<Long> runningProductList, Locale locale, HttpServletRequest request
   ) throws JSONException, DataAccessException {
      JSONObject tabJSON = null;
      Long tabId = (Long)reportGroupVsTabRow.get("TAB_ID");
      Row complianceTabRow = dataObject.getRow("ComplianceTabs", new Criteria(Column.getColumn("ComplianceTabs", "TAB_ID"), tabId, 0));
      String tabName = (String)complianceTabRow.get("TAB_NAME");
      Integer order = (Integer)complianceTabRow.get("ORDER");
      JSONArray reportGroupList = null;
      boolean showReportList = false;
      JSONObject reportGroupJSON = new JSONObject();
      Long componentId = (Long)reportGroupVsTabRow.get("COMPONENT_ID");
      Criteria moduleComponentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0);
      Row moduleComponentRow = dataObject.getRow("ADSModuleVsComponent", moduleComponentCriteria);
      Criteria componentToReportGroupCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
      Row reportGroupRow = dataObject.getRow("ComplianceReportGroup", componentToReportGroupCriteria);
      if (tabsJson.has(order.toString())) {
         tabJSON = tabsJson.getJSONObject(order.toString());
         if (tabJSON.has("REPORT_GROUP_LIST")) {
            reportGroupList = tabJSON.getJSONArray("REPORT_GROUP_LIST");
         } else {
            reportGroupList = new JSONArray();
         }
      } else {
         tabJSON = new JSONObject();
         reportGroupList = new JSONArray();
         tabJSON.put("ORDER", order);
         tabJSON.put("TAB_NAME", tabName);
         tabJSON.put("TAB_ID", order.toString());
         tabJSON.put("SELECTOR_DISPLAY_NAME", (String)complianceTabRow.get("SELECTOR_DISPLAY_NAME"));
         tabJSON.put("SOURCE_SELECTION", (String)complianceTabRow.get("SOURCE_SELECTION") == null ? JSONObject.NULL : complianceTabRow.get("SOURCE_SELECTION"));
         tabsJson.put(order.toString(), tabJSON);
      }

      if (reportGroupRow != null && moduleComponentRow != null) {
         if (!tabJSON.has("CRITERIA_NAME")) {
            tabJSON.put("CRITERIA_NAME", reportGroupRow.get("CRITERIA_NAME") != null ? reportGroupRow.get("CRITERIA_NAME") : JSONObject.NULL);
         }

         String subHeadName = (String)reportGroupRow.get("SUB_HEAD_NAME");
         String groupName = (String)moduleComponentRow.get("COMPONENT_NAME");
         Criteria criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), tabName, 0);
         if (tabJSON.has("showReportList")) {
            showReportList = (Boolean)tabJSON.get("showReportList");
         } else {
            if (runningProductList.size() == 1 && CommonUtil.isSameProduct(runningProductList.get(0))) {
               showReportList = true;
               ComplianceUtils.setDeviceNotAvailableMessage(tabJSON);
            } else {
               showReportList = getComponentAvailability(criteria, runningProductList, tabJSON, locale, request);
            }

            tabJSON.put("showReportList", showReportList);
         }

         JSONArray additionalCriteriaArray = new JSONArray();
         Criteria reportGroupToAdditionalCriteria = new Criteria(Column.getColumn("ComplianceReportGroupVsCriteriaComponent", "COMPONENT_ID"), componentId, 0);
         Iterator<Row> reportGroupToAdditionalCriteriaIterator = dataObject.getRows("ComplianceReportGroupVsCriteriaComponent", reportGroupToAdditionalCriteria);

         while (reportGroupToAdditionalCriteriaIterator.hasNext()) {
            JSONObject additionalCriteriaObject = new JSONObject();
            Row reportGroupToAdditionalCriteriaRow = reportGroupToAdditionalCriteriaIterator.next();
            Long criteriaComponentId = (Long)reportGroupToAdditionalCriteriaRow.get("CRITERIA_COMPONENT_ID");
            String multiGroupName = (String)reportGroupToAdditionalCriteriaRow.get("CRITERIA_MULTI_GROUP_NAME");
            String parentCompName = (String)reportGroupToAdditionalCriteriaRow.get("PARENT_COMPONENT_NAME");
            if (parentCompName != null) {
               reportGroupJSON.put("ADDITIONAL_CRITERIA_COMPONENT_NAME", parentCompName);
            }

            if (multiGroupName != null) {
               additionalCriteriaObject.put("CRITERIA_MULTI_GROUP_NAME", multiGroupName);
            }

            if (criteriaComponentId != null) {
               additionalCriteriaObject.put("CRITERIA_COMPONENT_ID", criteriaComponentId);
               Row criteriaComponentRow = dataObject.getRow(
                  "ComplianceAdditionalCriteriaComponent",
                  new Criteria(Column.getColumn("ComplianceAdditionalCriteriaComponent", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
               );
               if (criteriaComponentRow != null) {
                  String componentType = (String)criteriaComponentRow.get("CRITERIA_UI_COMPONENT_TYPE");
                  String componentDataSource = (String)criteriaComponentRow.get("CRITERIA_DATA_SOURCE");
                  String componentName = (String)criteriaComponentRow.get("CRITERIA_COMPONENT_NAME");
                  additionalCriteriaObject.put("CRITERIA_UI_COMPONENT_TYPE", componentType);
                  additionalCriteriaObject.put("CRITERIA_COMPONENT_NAME", componentName);
                  additionalCriteriaObject.put("CRITERIA_DATA_SOURCE", componentDataSource);
                  if (componentDataSource != null && componentDataSource.equalsIgnoreCase("DATABASE")) {
                     JSONArray criteriaFields = JSONUtil.getTableDataAsJSON(
                        "ComplianceAdditionalCriteriaFields",
                        new Criteria(Column.getColumn("ComplianceAdditionalCriteriaFields", "CRITERIA_COMPONENT_ID"), criteriaComponentId, 0)
                     );

                     for (int i = 0; i < criteriaFields.length(); i++) {
                        JSONObject criteriaFieldRow = criteriaFields.getJSONObject(i);
                        if (criteriaFieldRow.has("CRITERIA_COMPONENT_ID")) {
                           criteriaFieldRow.put("CRITERIA_COMPONENT_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_COMPONENT_ID")));
                        }

                        if (criteriaFieldRow.has("CRITERIA_FIELD_ID")) {
                           criteriaFieldRow.put("CRITERIA_FIELD_ID", String.valueOf(criteriaFieldRow.get("CRITERIA_FIELD_ID")));
                        }

                        if (criteriaFieldRow.has("DISPLAY_NAME")) {
                           String displayName = criteriaFieldRow.optString("DISPLAY_NAME", null);
                           if (displayName != null && !displayName.trim().isEmpty()) {
                              criteriaFieldRow.put("DISPLAY_NAME", ComplianceUtils.getMessage(locale, displayName));
                           }
                        }
                     }

                     additionalCriteriaObject.put("CRITERIA_FIELDS", criteriaFields);
                  }
               }
            }

            additionalCriteriaArray.put(additionalCriteriaObject);
         }

         reportGroupJSON.put("ADDITIONAL_CRITERIA", additionalCriteriaArray);
         if (!tabJSON.has("subHead") && subHeadName != null && !subHeadName.isEmpty()) {
            tabJSON.put("subHead", subHeadName);
         }

         reportGroupJSON.put("GROUP_NAME", groupName);
         reportGroupJSON.put("GROUP_ID", componentId.toString());
         reportGroupJSON.put("IS_SELECTED", false);
      }

      reportGroupList.put(reportGroupJSON);
      if (showReportList) {
         tabJSON.put("REPORT_GROUP_LIST", reportGroupList);
      }
   }

   private static void addNewTabDataToDataObject(
      Row layoutRow, JSONObject tabJSON, DataObject newDataObject, ArrayList<String> overallReportGroupList, int priorityId
   ) throws Exception {
      JSONObject tabCriteria = tabJSON.optJSONObject("TAB_CRITERIA");
      String tabName = tabJSON.optString("TAB_NAME", null);
      Row newTabRow = new Row("ADSLayoutTabs");
      newTabRow.set("TAB_NAME", tabName);
      newTabRow.set("LAYOUT_ID", layoutRow.get("LAYOUT_ID"));
      newDataObject.addRow(newTabRow);
      UniqueValueHolder tabId = (UniqueValueHolder)newTabRow.get("TAB_ID");
      Row newLayoutLhsRow = new Row("ADSLayoutLHS");
      newLayoutLhsRow.set("TAB_ID", tabId);
      newLayoutLhsRow.set("PRIORITY_ID", priorityId);
      newLayoutLhsRow.set("LAYOUT_ID", layoutRow.get("LAYOUT_ID"));
      newDataObject.addRow(newLayoutLhsRow);
      EndpointInterface endPoint = ObjectFactory.getEndpoint();
      if (endPoint != null) {
         endPoint.addFwLayoutTabsVsEndpoints(tabId, newDataObject);
      }

      if (tabCriteria != null && tabCriteria.has("GROUP_DATA") && tabCriteria.getJSONArray("GROUP_DATA").length() > 0) {
         Row newComplianceCategoryCriteriaRow = new Row("ComplianceCategoryCriteria");
         newComplianceCategoryCriteriaRow.set("TAB_ID", newTabRow.get("TAB_ID"));
         newComplianceCategoryCriteriaRow.set("LAYOUT_ID", layoutRow.get("LAYOUT_ID"));
         newComplianceCategoryCriteriaRow.set("REPORT_CRITERIA", tabCriteria);
         newDataObject.addRow(newComplianceCategoryCriteriaRow);
      }

      JSONArray reportGroupList = tabJSON.getJSONArray("REPORT_GROUP_LIST");

      for (int j = 0; j < reportGroupList.length(); j++) {
         JSONObject reportGroup = reportGroupList.getJSONObject(j);
         if (overallReportGroupList != null) {
            overallReportGroupList.add(reportGroup.optString("GROUP_NAME", null));
         }

         addNewReportGroupToDataObject(layoutRow, newTabRow, reportGroup, newDataObject, j + 1);
      }
   }

   private static void addNewReportGroupToDataObject(Row layoutRow, Row newTabRow, JSONObject reportGroup, DataObject newDataObject, int priorityId) throws JSONException, DataAccessException {
      String groupName = reportGroup.optString("GROUP_NAME", null);
      JSONObject groupCriteria = reportGroup.optJSONObject("REPORT_CRITERIA");
      Row newContainerRow = new Row("ADSLayoutContainers");
      newContainerRow.set("LAYOUT_ID", layoutRow.get("LAYOUT_ID"));
      newContainerRow.set("CONTAINER_NAME", groupName);
      newDataObject.addRow(newContainerRow);
      Row newTabVsContainerRow = new Row("ADSTabVsContainer");
      newTabVsContainerRow.set("TAB_ID", newTabRow.get("TAB_ID"));
      newTabVsContainerRow.set("CONTAINER_ID", newContainerRow.get("CONTAINER_ID"));
      newTabVsContainerRow.set("PRIORITY_ID", priorityId);
      newDataObject.addRow(newTabVsContainerRow);
      Criteria componentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_NAME"), groupName, 0);
      DataObject dataObject = CommonUtil.getPersistence().get("ADSModuleVsComponent", componentCriteria);
      if (dataObject != null && dataObject.containsTable("ADSModuleVsComponent")) {
         Row componentRow = dataObject.getRow("ADSModuleVsComponent");
         Row newContainerVsComponentRow = new Row("ADSContainerVsComponent");
         newContainerVsComponentRow.set("CONTAINER_ID", newContainerRow.get("CONTAINER_ID"));
         newContainerVsComponentRow.set("COMPONENT_ID", componentRow.get("COMPONENT_ID"));
         newContainerVsComponentRow.set("MODULE_ID", componentRow.get("MODULE_ID"));
         newDataObject.addRow(newContainerVsComponentRow);
         if (groupCriteria != null && groupCriteria.length() != 0) {
            Row newReportGroupCriteriaRow = new Row("ComplianceReportGroupCriteria");
            newReportGroupCriteriaRow.set("COMPONENT_ID", componentRow.get("COMPONENT_ID"));
            newReportGroupCriteriaRow.set("LAYOUT_ID", layoutRow.get("LAYOUT_ID"));
            newReportGroupCriteriaRow.set("REPORT_CRITERIA", groupCriteria.toString());
            newDataObject.addRow(newReportGroupCriteriaRow);
         }
      }
   }

   private static DataObject getPredefinedComplianceDataObject() throws DataAccessException {
      SelectQueryImpl selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
      Long predefinedLayoutId = getPredefinedComplianceLayoutId();
      Criteria criteria = null;
      if (predefinedLayoutId != null && predefinedLayoutId != 0L) {
         criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), predefinedLayoutId, 0);
      }

      selectQuery.setCriteria(criteria);
      return CommonUtil.getPersistence().get(selectQuery);
   }

   private static Long getPredefinedComplianceLayoutId() throws DataAccessException {
      Long layoutId = 0L;
      SelectQueryImpl selectQuery = ComplianceUtils.getSelectQueryWithComplianceCriteriaTables(true);
      Criteria criteria = new Criteria(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"), true, 0);
      selectQuery.setCriteria(criteria);
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      if (dataObject != null && dataObject.containsTable("ADSLayout")) {
         Row layoutRow = dataObject.getRow("ADSLayout");
         layoutId = (Long)layoutRow.get("LAYOUT_ID");
      }

      return layoutId;
   }

   private static boolean getComponentAvailability(
      Criteria criteria, ArrayList<Long> runningProductList, JSONObject responseJSON, Locale locale, HttpServletRequest request
   ) throws JSONException {
      try {
         HashMap<String, HashSet<Long>> productIdsInTab = ComplianceUtils.getProductIdsInTab(
            criteria,
            responseJSON.optBoolean("IS_SECURITY_POSTURE") || ComplianceUtil.isAnalysisSupported(null, responseJSON, UserHandler.getUserId(), request)
         );
         return ComplianceHandler.getComponentAvailability(productIdsInTab, runningProductList, responseJSON, locale);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting componentAvailability : ", (Throwable)var6);
         return false;
      }
   }

   private static SelectQuery getComplianceReportGroupQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ComplianceReportDetails"));
      String[] componentArray = new String[]{"COMPONENT_ID"};
      String[] tabArray = new String[]{"TAB_ID"};
      String[] criteriaComponentArray = new String[]{"CRITERIA_COMPONENT_ID"};
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ComplianceReportDetails", "ComplianceReportGroup", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsCriteriaComponent", componentArray, componentArray, 1));
      selectQuery.addJoin(
         new Join("ComplianceReportGroupVsCriteriaComponent", "ComplianceAdditionalCriteriaComponent", criteriaComponentArray, criteriaComponentArray, 1)
      );
      selectQuery.addJoin(
         new Join("ComplianceAdditionalCriteriaComponent", "ComplianceAdditionalCriteriaFields", criteriaComponentArray, criteriaComponentArray, 1)
      );
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ADSModuleVsComponent", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", tabArray, tabArray, 1));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceReportGroupVsCriteriaComponent", "ORDER"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceAdditionalCriteriaFields", "ORDER"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceTabs", "ORDER"), true));
      Criteria criteria = new Criteria(Column.getColumn("ComplianceReportGroup", "IS_ENABLED"), true, 0);
      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   private static boolean isLastCompliance() {
      Criteria criteria = new Criteria(Column.getColumn("CompliancePolicy", "IS_ENABLED"), true, 0);
      Long count = DBUtilHandler.getTotalCount("CompliancePolicy", criteria);
      return count <= 1L;
   }

   private static String handleTabsJsonBasedOnReportCriteria(
      JSONObject tabsJson, JSONObject reportCriteriaFromProduct, String criteriaName, Long productId, Locale locale
   ) {
      String overwriteCriteria = criteriaName;
      Iterator it = tabsJson.keys();

      while (it.hasNext()) {
         String order = String.valueOf(it.next());
         JSONObject tabJson = tabsJson.getJSONObject(order);
         String criteriaNameFromTab = tabJson.optString("CRITERIA_NAME");
         if (criteriaNameFromTab.equalsIgnoreCase(criteriaName)) {
            if (reportCriteriaFromProduct.has("CUSTOM_MESSAGE") && tabJson.has("RULE_DATA")) {
               JSONObject deviceNotAvailable = new JSONObject();
               deviceNotAvailable.put("availability", false);
               deviceNotAvailable.put("displayText", reportCriteriaFromProduct.getString("CUSTOM_MESSAGE"));
               tabJson.put("deviceNotAvailable", deviceNotAvailable);
            } else if (reportCriteriaFromProduct.has("OVERWRITE_CRITERIA") && reportCriteriaFromProduct.optBoolean("OVERWRITE_CRITERIA", false)) {
               tabJson.put("CRITERIA_NAME", reportCriteriaFromProduct.get("CRITERIA_NAME"));
               tabJson.put("SELECTOR_DISPLAY_NAME", reportCriteriaFromProduct.get("SELECTOR_DISPLAY_NAME"));
               tabJson.put(
                  "SOURCE_SELECTION",
                  (String)reportCriteriaFromProduct.get("SOURCE_SELECTION") == null ? JSONObject.NULL : reportCriteriaFromProduct.get("SOURCE_SELECTION")
               );
               overwriteCriteria = reportCriteriaFromProduct.optString("CRITERIA_NAME");
            } else if (reportCriteriaFromProduct.has("CRITERIA_NAME") && !reportCriteriaFromProduct.getString("CRITERIA_NAME").equals(criteriaNameFromTab)) {
               JSONObject deviceNotAvailable = new JSONObject();
               deviceNotAvailable.put("availability", false);
               deviceNotAvailable.put(
                  "displayText", ComplianceUtils.getMessage(locale, "ads.compliance.product_version_unsupported", CommonUtil.getProductDisplayName(productId))
               );
               tabJson.put("deviceNotAvailable", deviceNotAvailable);
            }
         }
      }

      return overwriteCriteria;
   }

   private static boolean isTabEmpty(JSONObject tabJson) {
      return !tabJson.has("RULE_DATA")
            && (!tabJson.has("REPORT_GROUP_LIST") || tabJson.getJSONArray("REPORT_GROUP_LIST").length() == 0)
            && !tabJson.has("deviceNotAvailable")
            && !tabJson.has("componentNotAvailable")
         || (!tabJson.has("SOURCE_SELECTION") || !tabJson.get("SOURCE_SELECTION").equals(JSONObject.NULL))
            && (!tabJson.has("CRITERIA_NAME") || tabJson.get("CRITERIA_NAME") == null);
   }
}
