package com.manageengine.ads.fw.common.compliance.reporter.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.common.compliance.reporter.formatter.ComplianceDataFormatter;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceCriteriaHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceDataHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceUtils {
   private static final Logger LOGGER = Logger.getLogger(ComplianceUtils.class.getName());

   public static boolean isPredefinedCompliance(Long requestLayoutId) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria policyCriteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestLayoutId, 0);
         selectQuery.setCriteria(policyCriteria);
         DataObject policyTableDO = CommonUtil.getPersistence().get(selectQuery);
         if (policyTableDO != null && policyTableDO.containsTable("CompliancePolicy")) {
            return (Boolean)policyTableDO.getFirstRow("CompliancePolicy").get("IS_PREDEFINED");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in checking predefined Compliance ", (Throwable)var4);
      }

      return false;
   }

   public static DataObject getPolicyDO(Long userID, Long requestedLayoutID, boolean isPredefinedCompliance, Criteria requestCriteria) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestedLayoutID, 0);
         criteria.and(new Criteria(Column.getColumn("CompliancePolicy", "USER_ID"), userID, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportGroup", "IS_ENABLED"), true, 0));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         if (isPredefinedCompliance) {
            selectQuery.addJoin(new Join("CompliancePolicy", "CompliancePolicyAct", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
            selectQuery.addJoin(new Join("CompliancePolicyAct", "CompliancePolicyActToGroup", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 2));
            selectQuery.addJoin(new Join("CompliancePolicyActToGroup", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
         } else {
            selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
            selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
            selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
            selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
         }

         selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
         selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
         selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportDetails", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
         selectQuery.addJoin(new Join("ComplianceReportDetails", "ComplianceReportGraphDetails", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceTabs", "ORDER"), true));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), true));
         if (requestCriteria != null) {
            criteria = criteria.and(requestCriteria);
         }

         selectQuery.setCriteria(criteria);
         return CommonUtil.getPersistence().get(selectQuery);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getting policy DO ", (Throwable)var6);
         return null;
      }
   }

   public static boolean isProductIntegrated(Long productID) {
      return CommonUtil.isSameProduct(productID) || ComplianceHandler.isProductIntegrated(productID);
   }

   public static ComplianceDataFormatter getFormatHandler(Long productID) {
      return ComplianceDataFormatter.getInstance();
   }

   public static JSONObject getCategoryCriteriaForOverviewPage(long productID, JSONObject requestJSON) throws BaseStatusCode {
      JSONObject reportCriteria = null;
      JSONObject reportCriteriaFromDB = null;
      ComplianceCriteriaHandler criteriaHandler = ComplianceCriteriaHandler.getInstance();
      reportCriteriaFromDB = criteriaHandler.getReportCriteria(requestJSON);

      try {
         if (reportCriteriaFromDB != null && reportCriteriaFromDB.has("GROUP_DATA")) {
            reportCriteria = criteriaHandler.getReportCriteriaFromProduct(requestJSON, productID);
            if (reportCriteria != null && reportCriteria.length() > 0 && reportCriteria.has("GROUP_DATA")) {
               JSONArray selectedElementsFromDB = reportCriteriaFromDB.optJSONArray("SELECTED_ELEMENTS");
               JSONArray selectedGroupsFromDB = reportCriteriaFromDB.optJSONArray("SELECTED_GROUPS");
               JSONArray finalSelectedElements = new JSONArray();
               ArrayList<String> finalSelectedElementsList = new ArrayList<>();
               JSONArray finalSelectedGroups = new JSONArray();
               JSONArray finalGroupArray = new JSONArray();
               JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");
               JSONArray groupArrayFromDB = reportCriteriaFromDB.getJSONArray("GROUP_DATA");
               HashMap<String, JSONArray> selectedGroupElementsMap = new HashMap<>();
               HashMap<String, JSONObject> listofAllElements = new HashMap<>();
               ArrayList<String> listOfAllGroups = new ArrayList<>();
               boolean hasChildComp = false;

               try {
                  hasChildComp = ComplianceHandler.hasChildComponents(productID);
               } catch (Exception var30) {
                  LOGGER.log(Level.SEVERE, "Exception while checking product is distributed or not ", (Throwable)var30);
               }

               if (groupArray != null && groupArray.length() > 0) {
                  for (int i = 0; i < groupArray.length(); i++) {
                     JSONObject groupData = groupArray.getJSONObject(i);
                     JSONArray elementsJSONArray = groupData.getJSONArray("ELEMENTS");
                     if (groupData.has("GROUP_ID")) {
                        String groupId = groupData.get("GROUP_ID").toString();
                        listOfAllGroups.add(groupId);
                        if (selectedGroupsFromDB != null && selectedGroupsFromDB.length() > 0) {
                           for (int j = 0; j < selectedGroupsFromDB.length(); j++) {
                              Object groupIdObject = selectedGroupsFromDB.get(j);
                              String selectedGroupId = groupIdObject.toString();
                              if (selectedGroupId != null && selectedGroupId.equalsIgnoreCase(groupId)) {
                                 finalSelectedGroups.put(groupIdObject);
                                 selectedGroupElementsMap.put(selectedGroupId, elementsJSONArray);
                              }
                           }
                        }
                     }

                     for (int jx = 0; jx < elementsJSONArray.length(); jx++) {
                        JSONObject element = elementsJSONArray.getJSONObject(jx);
                        if (element.has("ELEMENT_ID")) {
                           Object elementIdObject = element.get("ELEMENT_ID");
                           String elementId = elementIdObject.toString();
                           listofAllElements.put(elementId, element);
                        }
                     }
                  }

                  if (selectedElementsFromDB != null && selectedElementsFromDB.length() > 0 && !hasChildComp) {
                     for (int i = 0; i < selectedElementsFromDB.length(); i++) {
                        Object elementIdObject = selectedElementsFromDB.get(i);
                        String elementId = elementIdObject.toString();
                        if (listofAllElements.containsKey(elementId)) {
                           finalSelectedElements.put(listofAllElements.get(elementId));
                           finalSelectedElementsList.add(elementId);
                        }
                     }

                     reportCriteria.put("SELECTED_ELEMENTS", finalSelectedElements);
                  }

                  if (selectedGroupsFromDB != null && selectedGroupsFromDB.length() > 0) {
                     reportCriteria.put("SELECTED_GROUPS", finalSelectedGroups);
                  }

                  if (groupArrayFromDB != null && groupArrayFromDB.length() > 0 && !hasChildComp) {
                     for (int ix = 0; ix < groupArrayFromDB.length(); ix++) {
                        JSONObject groupData = groupArrayFromDB.getJSONObject(ix);
                        JSONArray elementsJSONArray = groupData.getJSONArray("ELEMENTS");
                        JSONObject finalGroupData = new JSONObject();
                        if (groupData.has("GROUP_ID")) {
                           String groupId = groupData.get("GROUP_ID").toString();
                           if (selectedGroupElementsMap.containsKey(groupId)) {
                              elementsJSONArray = selectedGroupElementsMap.get(groupId);
                           }

                           if (!listOfAllGroups.contains(groupId)) {
                              continue;
                           }

                           finalGroupData.put("GROUP_ID", groupData.get("GROUP_ID"));
                           finalGroupData.put("GROUP_NAME", groupData.get("GROUP_NAME"));
                        }

                        JSONArray finalElementArray = new JSONArray();
                        long totalCount = 0L;
                        long selectedCount = 0L;

                        for (int jxx = 0; jxx < elementsJSONArray.length(); jxx++) {
                           JSONObject element = elementsJSONArray.getJSONObject(jxx);
                           String elementId = element.get("ELEMENT_ID").toString();
                           if (listofAllElements.containsKey(elementId)) {
                              finalElementArray.put(listofAllElements.get(elementId));
                              totalCount++;
                              if (finalSelectedElementsList.contains(elementId)) {
                                 selectedCount++;
                              }
                           }
                        }

                        if (finalElementArray.length() > 0) {
                           finalGroupData.put("ELEMENTS", finalElementArray);
                           finalGroupData.put("TOTAL_COUNT", totalCount);
                           finalGroupData.put("SELECTED_COUNT", selectedCount);
                           finalGroupArray.put(finalGroupData);
                        }
                     }

                     reportCriteria.put("GROUP_DATA", finalGroupArray);
                  }
               }
            } else {
               reportCriteria = JSONUtil.appendJSON(reportCriteria, reportCriteriaFromDB);
            }
         } else if (reportCriteriaFromDB != null && reportCriteriaFromDB.has("CRITERIA_NAME")) {
            reportCriteria = reportCriteriaFromDB;
         }

         if (reportCriteria != null && (requestJSON.has("REPORT_ID") || requestJSON.has("TAB_ID"))) {
            SelectQuery selectQuery = getSelectQueryWithComplianceCriteriaTables(true);
            Criteria criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "IS_TIME_FRAME_REQUIRED"), true, 0);
            if (requestJSON.has("REPORT_ID")) {
               criteria = criteria.and(new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), requestJSON.getLong("REPORT_ID"), 0));
            } else {
               criteria = criteria.and(new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), requestJSON.getLong("TAB_ID"), 0));
               criteria = criteria.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestJSON.optLong("LAYOUT_ID"), 0));
            }

            selectQuery.setCriteria(criteria);
            DataObject criteriaDO = CommonUtil.getPersistence().get(selectQuery);
            reportCriteria.put("isTimeFrameRequired", criteriaDO.getRows("ComplianceReportDetails").hasNext());
         }

         return reportCriteria;
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Exception in checking predefined Compliance ", (Throwable)var31);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static String getCriteriaName(JSONObject requestJSON) {
      String criteriaName = null;
      Criteria criteria = null;
      if (requestJSON.has("CRITERIA_NAME")) {
         return requestJSON.getString("CRITERIA_NAME");
      } else {
         try {
            if (requestJSON.has("TAB_ID")) {
               criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), requestJSON.getLong("TAB_ID"), 0);
            }

            if (requestJSON.has("TAB_NAME")) {
               criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), requestJSON.optString("TAB_NAME", null), 0);
            } else if (requestJSON.has("containerId")) {
               criteria = new Criteria(Column.getColumn("ADSTabVsContainer", "CONTAINER_ID"), requestJSON.getLong("containerId"), 0);
            } else if (requestJSON.has("COMPONENT_ID")) {
               criteria = new Criteria(Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), requestJSON.getLong("COMPONENT_ID"), 0);
            } else if (requestJSON.has("REPORT_ID")) {
               criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), requestJSON.getLong("REPORT_ID"), 0);
            }

            if (criteria != null) {
               SelectQueryImpl selectQuery = getSelectQueryWithComplianceCriteriaTables(false);
               boolean isAnalysisSupported = requestJSON.optBoolean("IS_ANALYSIS_SUPPORTED");
               String tableToFetchCriteriaName;
               if (isAnalysisSupported) {
                  selectQuery.addSelectColumn(Column.getColumn("ComplianceTabs", "TAB_ID"));
                  selectQuery.addSelectColumn(Column.getColumn("ComplianceTabs", "CRITERIA_NAME"));
                  tableToFetchCriteriaName = "ComplianceTabs";
               } else {
                  selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"));
                  selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "CRITERIA_NAME"));
                  tableToFetchCriteriaName = "ComplianceReportGroup";
               }

               selectQuery.setCriteria(criteria);
               selectQuery.setRange(new Range(0, 1));
               DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQuery);
               if (dataObject != null && dataObject.containsTable(tableToFetchCriteriaName)) {
                  Row criteriaRow = dataObject.getRow(tableToFetchCriteriaName);
                  criteriaName = (String)criteriaRow.get("CRITERIA_NAME");
               }
            }
         } catch (DataAccessException | JSONException var8) {
            LOGGER.log(Level.SEVERE, "Exception in getting criteria name", (Throwable)var8);
         }

         return criteriaName;
      }
   }

   public static JSONObject getReportCriteria(long productID, JSONObject requestJSON, boolean forceFetchFromProduct) throws BaseStatusCode {
      ComplianceCriteriaHandler criteriaHandler = ComplianceCriteriaHandler.getInstance();
      JSONObject reportCriteria;
      if (!forceFetchFromProduct) {
         reportCriteria = criteriaHandler.getReportCriteria(requestJSON);
      } else {
         reportCriteria = criteriaHandler.getReportCriteriaFromProduct(requestJSON, productID);
      }

      return reportCriteria;
   }

   public static JSONArray getReportList(Criteria criteria, Locale locale) {
      SelectQueryImpl selectQuery = getSelectQueryWithAllComplianceTables();
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportDetails", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGraphDetails", "*"));
      DataObject dataObject = null;

      try {
         dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && dataObject.containsTable("ComplianceReportDetails")) {
            JSONArray returnArray = new JSONArray();
            Iterator<Row> reportDetailsRowsIterator = dataObject.getRows("ComplianceReportDetails");

            while (reportDetailsRowsIterator.hasNext()) {
               Row reportDetailsRow = reportDetailsRowsIterator.next();
               JSONObject reportObject = new JSONObject();
               Long reportId = (Long)reportDetailsRow.get("REPORT_ID");
               reportObject.put("REPORT_ID", reportId);
               String reportName = (String)reportDetailsRow.get("REPORT_NAME");
               reportObject.put("REPORT_NAME", reportName);
               reportObject.put("PRODUCT_REPORT_NAME", reportDetailsRow.get("PRODUCT_REPORT_NAME").toString());
               Row reportGraphRow = dataObject.getRow(
                  "ComplianceReportGraphDetails", new Criteria(Column.getColumn("ComplianceReportGraphDetails", "REPORT_ID"), reportId, 0)
               );
               if (reportGraphRow != null) {
                  reportObject.put("GRAPH_COLOUR", reportGraphRow.get("GRAPH_COLOUR"));
                  reportObject.put("REPORT_GRAPH_TYPE", reportGraphRow.get("REPORT_GRAPH_TYPE"));
                  reportObject.put("X_COLUMN", reportGraphRow.get("X_COLUMN"));
                  reportObject.put("Y_COLUMN", reportGraphRow.get("Y_COLUMN"));
               }

               returnArray.put(reportObject);
            }

            return returnArray;
         }
      } catch (JSONException | DataAccessException var11) {
         LOGGER.log(Level.SEVERE, "Exception in getting report list ", (Throwable)var11);
      }

      return null;
   }

   public static DataObject getReportDO(Criteria criteria) {
      SelectQueryImpl selectQuery = getSelectQueryWithAllComplianceTables();
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(criteria);
      DataObject dataObject = null;

      try {
         dataObject = CommonUtil.getPersistence().get(selectQuery);
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting report DO", (Throwable)var4);
      }

      return dataObject;
   }

   public static ArrayList<Long> getProductId(Criteria criteria, boolean getAllProductIds) {
      ArrayList<Long> productIdList = new ArrayList<>();
      if (criteria != null) {
         SelectQueryImpl selectQuery = getSelectQueryWithAllComplianceTables();
         selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "*"));
         selectQuery.setCriteria(criteria);

         try {
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            if (dataObject != null && dataObject.containsTable("ComplianceReportGroup")) {
               if (getAllProductIds) {
                  Iterator<Row> complianceReportGroupRows = dataObject.getRows("ComplianceReportGroup");

                  while (complianceReportGroupRows.hasNext()) {
                     Row complianceReportGroupRow = complianceReportGroupRows.next();
                     Long productId = (Long)complianceReportGroupRow.get("PRODUCT_ID");
                     if (!productIdList.contains(productId)) {
                        productIdList.add(productId);
                     }
                  }
               } else {
                  Row complianceReportGroupRow = dataObject.getRow("ComplianceReportGroup");
                  Long productId = (Long)complianceReportGroupRow.get("PRODUCT_ID");
                  if (!productIdList.contains(productId)) {
                     productIdList.add(productId);
                  }
               }
            }
         } catch (DataAccessException var8) {
            LOGGER.log(Level.SEVERE, "Exception in complianceUtil : getProductId", (Throwable)var8);
         }
      }

      return productIdList;
   }

   public static JSONArray getTabsDetails(Long layoutId) {
      JSONArray tabArray = new JSONArray();
      if (layoutId != null && layoutId != 0L) {
         SelectQueryImpl selectQuery = getSelectQueryWithAllComplianceTables();
         selectQuery.addJoin(new Join(Table.getTable("ADSLayoutTabs"), Table.getTable("ADSLayoutLHS"), new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutLHS", "*"));
         selectQuery.removeSortColumn(new SortColumn(Column.getColumn("ADSTabVsContainer", "PRIORITY_ID"), true));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), true));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSLayoutLHS", "LAYOUT_ID"), layoutId, 0));

         try {
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            if (dataObject != null && dataObject.containsTable("ADSLayoutTabs")) {
               Iterator<Row> tabIterator = dataObject.getRows("ADSLayoutTabs");

               while (tabIterator.hasNext()) {
                  Row tabRow = tabIterator.next();
                  JSONObject tabJSON = new JSONObject();
                  tabJSON.put("TAB_ID", String.valueOf(tabRow.get("TAB_ID")));
                  tabJSON.put("TAB_NAME", tabRow.get("TAB_NAME"));
                  tabArray.put(tabJSON);
               }
            }
         } catch (JSONException | DataAccessException var7) {
            LOGGER.log(Level.SEVERE, "Exception in getting tab details", (Throwable)var7);
         }
      }

      return tabArray;
   }

   public static SelectQueryImpl getSelectQueryWithAllComplianceTables() {
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
      selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
      selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
      selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportDetails", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 2));
      selectQuery.addJoin(new Join("ComplianceReportDetails", "ComplianceReportGraphDetails", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSTabVsContainer", "PRIORITY_ID"), true));
      return selectQuery;
   }

   public static SelectQueryImpl getSelectQueryWithComplianceCriteriaTables(boolean selectAllColumns) {
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      String[] layoutArray = new String[]{"LAYOUT_ID"};
      String[] layoutGroupArray = new String[]{"LAYOUT_GROUP_ID"};
      String[] componentArray = new String[]{"COMPONENT_ID"};
      String[] criteriaComponentArray = new String[]{"CRITERIA_COMPONENT_ID"};
      if (selectAllColumns) {
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      }

      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutGroup", layoutGroupArray, layoutGroupArray, 1));
      selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", layoutArray, layoutArray, 1));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutContainers", layoutArray, layoutArray, 1));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", layoutArray, layoutArray, 1));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSLayoutLHS", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ComplianceCategoryCriteria", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportDetails", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ADSLayout", "ComplianceReportGroupCriteria", layoutArray, layoutArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", componentArray, componentArray, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      if (ComplianceHandler.isAnalyzerFeatureEnabled()) {
         selectQuery.addJoin(new Join("ComplianceTabs", "FwSourceCriteria", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 1));
      }

      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsCriteriaComponent", componentArray, componentArray, 1));
      selectQuery.addJoin(
         new Join("ComplianceReportGroupVsCriteriaComponent", "ComplianceAdditionalCriteriaComponent", criteriaComponentArray, criteriaComponentArray, 1)
      );
      selectQuery.addJoin(
         new Join("ComplianceAdditionalCriteriaComponent", "ComplianceAdditionalCriteriaFields", criteriaComponentArray, criteriaComponentArray, 1)
      );
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSTabVsContainer", "PRIORITY_ID"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceReportGroupVsCriteriaComponent", "ORDER"), true));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceAdditionalCriteriaFields", "ORDER"), true));
      return selectQuery;
   }

   public static void preProcessJSONForDataRequest(JSONObject requestJSON) throws JSONException {
      if (requestJSON.has("criteria")) {
         JSONObject criteriaJSON = new JSONObject(String.valueOf(requestJSON.get("criteria")));
         JSONObject dateJSON = criteriaJSON.optJSONObject("DATE");
         requestJSON.put("DATE", dateJSON);
         if (criteriaJSON.has("REPORT_CRITERIA")) {
            JSONObject reportCriteriaJSON = criteriaJSON.optJSONObject("REPORT_CRITERIA");
            requestJSON.put("REPORT_CRITERIA", reportCriteriaJSON);
         }
      }
   }

   public void getCriteriaData(DataObject selectedDataObject, JSONObject responseJSON, JSONObject tabsJson) throws BaseStatusCode, DataAccessException {
      boolean selectAllElementsByDefault = false;
      HashMap<String, HashMap<String, JSONObject>> criteriaNameVsGroupElementsMap = new HashMap<>();
      HashMap<String, HashSet<String>> criteriaNameVsGroupsMap = new HashMap<>();
      Iterator<Row> categoryCriteriaIterator = selectedDataObject.getRows("ComplianceCategoryCriteria");

      while (categoryCriteriaIterator.hasNext()) {
         Row categoryCriteriaRow = categoryCriteriaIterator.next();
         String categoryCriteriaString = (String)categoryCriteriaRow.get("REPORT_CRITERIA");

         try {
            JSONObject categoryCriteriaJSON = new JSONObject(categoryCriteriaString);
            if (categoryCriteriaJSON.has("SELECT_ALL_ELEMENTS")) {
               selectAllElementsByDefault = categoryCriteriaJSON.getBoolean("SELECT_ALL_ELEMENTS");
            }

            if (categoryCriteriaJSON.has("CRITERIA_NAME")) {
               String criteriaName = categoryCriteriaJSON.optString("CRITERIA_NAME", null);
               HashMap<String, JSONObject> elementIdVsElementMap = null;
               if (criteriaNameVsGroupElementsMap.containsKey(criteriaName)) {
                  elementIdVsElementMap = criteriaNameVsGroupElementsMap.get(criteriaName);
               } else {
                  elementIdVsElementMap = new HashMap<>();
                  criteriaNameVsGroupElementsMap.put(criteriaName, elementIdVsElementMap);
               }

               JSONArray groupArrayFromTable = categoryCriteriaJSON.optJSONArray("GROUP_DATA");
               JSONArray selectedElementsArray = new JSONArray();
               if (groupArrayFromTable != null && groupArrayFromTable.length() > 0) {
                  for (int i = 0; i < groupArrayFromTable.length(); i++) {
                     JSONObject elementJSON = groupArrayFromTable.getJSONObject(i);
                     String groupId = elementJSON.optString("GROUP_ID", "");
                     if (groupId != null) {
                        if (criteriaNameVsGroupsMap.containsKey(criteriaName)) {
                           criteriaNameVsGroupsMap.get(criteriaName).add(groupId);
                        } else {
                           HashSet<String> groupIdSet = new HashSet<>();
                           groupIdSet.add(groupId);
                           criteriaNameVsGroupsMap.put(criteriaName, groupIdSet);
                        }
                     }

                     if (elementJSON.has("ELEMENTS")) {
                        JSONArray elementsArray = elementJSON.getJSONArray("ELEMENTS");

                        for (int k = 0; k < elementsArray.length(); k++) {
                           JSONObject elementJSONObject = elementsArray.getJSONObject(k);
                           String elementId = String.valueOf(elementJSONObject.get("ELEMENT_ID"));
                           selectedElementsArray.put(elementId);
                           elementIdVsElementMap.put(elementId, elementJSONObject);
                        }
                     }

                     categoryCriteriaJSON.put("SELECTED_ELEMENTS", selectedElementsArray);
                  }
               }
            }
         } catch (JSONException var42) {
            LOGGER.log(Level.SEVERE, "Exception while getting criteria data", (Throwable)var42);
         }
      }

      ArrayList availableElementIdList = new ArrayList();
      HashMap<Long, HashSet<String>> runningProductsMapWithCriteriaName = getRunningProductIdsWithCriteriaName();
      HashMap<String, HashSet<String>> criteriaNameVsAvailableElementsMap = new HashMap<>();
      HashMap<String, HashSet<String>> criteriaNameVsAvailableGroupsMap = new HashMap<>();

      for (Long productId : runningProductsMapWithCriteriaName.keySet()) {
         for (String criteriaNamex : runningProductsMapWithCriteriaName.get(productId)) {
            JSONObject criteriaRequestJSON = new JSONObject();
            criteriaRequestJSON.put("CRITERIA_NAME", criteriaNamex);
            JSONObject reportCriteria = getReportCriteria(productId, criteriaRequestJSON, true);
            if (reportCriteria.has("OVERWRITE_CRITERIA") && reportCriteria.optBoolean("OVERWRITE_CRITERIA", false)) {
               Iterator it = tabsJson.keys();

               while (it.hasNext()) {
                  String order = String.valueOf(it.next());
                  JSONObject tabJson = tabsJson.getJSONObject(order);
                  if (tabJson.optString("CRITERIA_NAME", "").equalsIgnoreCase(criteriaNamex)) {
                     tabJson.put("CRITERIA_NAME", reportCriteria.get("CRITERIA_NAME"));
                     tabJson.put("SELECTOR_DISPLAY_NAME", reportCriteria.get("SELECTOR_DISPLAY_NAME"));
                     tabJson.put("SOURCE_SELECTION", reportCriteria.get("SOURCE_SELECTION"));
                  }

                  tabsJson.put(order, tabJson);
               }

               criteriaNamex = String.valueOf(reportCriteria.get("CRITERIA_NAME"));
            }

            HashSet<String> overallAvailableElementSet = null;
            if (criteriaNameVsAvailableElementsMap.containsKey(criteriaNamex)) {
               overallAvailableElementSet = criteriaNameVsAvailableElementsMap.get(criteriaNamex);
            } else if (reportCriteria.optBoolean("IS_PRODUCT_RUNNING", true)) {
               overallAvailableElementSet = new HashSet<>();
               criteriaNameVsAvailableElementsMap.put(criteriaNamex, overallAvailableElementSet);
            }

            if (reportCriteria.has("CRITERIA_NAME")) {
               if (responseJSON.has(reportCriteria.optString("CRITERIA_NAME", null))) {
                  JSONObject reportCriteriaFromTable = responseJSON.getJSONObject(reportCriteria.optString("CRITERIA_NAME", null));
                  JSONArray groupArray = reportCriteria.optJSONArray("GROUP_DATA");
                  if (groupArray != null && groupArray.length() > 0) {
                     for (int i = 0; i < groupArray.length(); i++) {
                        JSONObject elementJSONx = groupArray.getJSONObject(i);
                        String groupIdx = elementJSONx.optString("GROUP_ID", "");
                        if (criteriaNameVsGroupsMap.containsKey(criteriaNamex) && criteriaNameVsGroupsMap.get(criteriaNamex).contains(groupIdx)) {
                           if (criteriaNameVsAvailableGroupsMap.containsKey(criteriaNamex)) {
                              criteriaNameVsAvailableGroupsMap.get(criteriaNamex).add(groupIdx);
                           } else {
                              HashSet<String> selectedGroupSet = new HashSet<>();
                              selectedGroupSet.add(groupIdx);
                              criteriaNameVsAvailableGroupsMap.put(criteriaNamex, selectedGroupSet);
                           }
                        }

                        JSONArray elementsArray = new JSONArray();
                        if (elementJSONx.has("ELEMENTS")) {
                           elementsArray = elementJSONx.getJSONArray("ELEMENTS");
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
                                       if (groupIdx != null && groupIdx.equalsIgnoreCase(existingGroupObjectId) || groupIdx == null || "".equals(groupIdx)) {
                                          JSONArray existingElementsArray = existingGroupObject.getJSONArray("ELEMENTS");

                                          for (int l = 0; l < existingElementsArray.length(); l++) {
                                             JSONObject existingElementObject = existingElementsArray.getJSONObject(l);
                                             String existingElementId = existingElementObject.optString("ELEMENT_ID", null);
                                             if (existingElementId.equalsIgnoreCase(elementId)) {
                                                if (criteriaNameVsGroupElementsMap.containsKey(criteriaNamex)) {
                                                   HashMap<String, JSONObject> elementIdVsElementMapx = criteriaNameVsGroupElementsMap.get(criteriaNamex);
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

                                                existingElementObject.put("ADDITIONAL_CRITERIA", elementJSONObject.get("ADDITIONAL_CRITERIA"));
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
                                    if (elementJSONx.has("GROUP_ID")) {
                                       newGroupJSON.put("GROUP_ID", groupIdx);
                                    }

                                    if (elementJSONx.has("GROUP_NAME")) {
                                       newGroupJSON.put("GROUP_NAME", elementJSONx.optString("GROUP_NAME", null));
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
               } else if (reportCriteria.has("GROUP_DATA")) {
                  try {
                     JSONArray groupArray = reportCriteria.getJSONArray("GROUP_DATA");

                     for (int i = 0; i < groupArray.length(); i++) {
                        JSONObject groupObject = groupArray.getJSONObject(i);
                        String groupIdxx = groupObject.optString("GROUP_ID", "");
                        if (criteriaNameVsGroupsMap.containsKey(criteriaNamex) && criteriaNameVsGroupsMap.get(criteriaNamex).contains(groupIdxx)) {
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
                                 if (criteriaNameVsGroupElementsMap.containsKey(criteriaNamex)) {
                                    HashMap<String, JSONObject> elementIdVsElementMapx = criteriaNameVsGroupElementsMap.get(criteriaNamex);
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
                              responseJSON.put(reportCriteria.optString("CRITERIA_NAME"), reportCriteria);
                           }
                        }
                     }
                  } catch (JSONException var41) {
                     LOGGER.log(Level.SEVERE, "Exception in getting Criteria Data", (Throwable)var41);
                  }
               }
            }
         }
      }

      for (Entry<String, HashSet<String>> entry : criteriaNameVsAvailableElementsMap.entrySet()) {
         String criteriaNamex = entry.getKey();
         if (criteriaNameVsAvailableElementsMap.containsKey(criteriaNamex) && responseJSON.has(criteriaNamex)) {
            HashSet<String> overallElementSet = criteriaNameVsAvailableElementsMap.get(criteriaNamex);
            if (overallElementSet != null && overallElementSet.size() > 0) {
               JSONObject reportCriteriax = responseJSON.getJSONObject(criteriaNamex);
               JSONArray groupArray = reportCriteriax.getJSONArray("GROUP_DATA");
               HashMap<String, JSONObject> selectedElementData = criteriaNameVsGroupElementsMap.get(criteriaNamex);
               Set<String> selectedElementSet = selectedElementData != null ? selectedElementData.keySet() : null;
               JSONArray finalSelectedElements = new JSONArray();

               for (int i = 0; i < groupArray.length(); i++) {
                  JSONObject groupObjectx = groupArray.getJSONObject(i);
                  JSONArray elementsArray = groupObjectx.getJSONArray("ELEMENTS");
                  JSONArray finalElementsArray = new JSONArray();

                  for (int jxxx = 0; jxxx < elementsArray.length(); jxxx++) {
                     if (elementsArray.getJSONObject(jxxx) != null) {
                        JSONObject elementObject = elementsArray.getJSONObject(jxxx);
                        String elementIdx = String.valueOf(elementObject.get("ELEMENT_ID"));
                        if (overallElementSet.contains(elementIdx)) {
                           finalElementsArray.put(elementObject);
                           if (selectedElementSet != null && selectedElementSet.contains(elementIdx) || selectAllElementsByDefault) {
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

                     reportCriteriax.put("SELECTED_GROUPS", selectedGroupsArray);
                  }
               }

               reportCriteriax.put("SELECTED_ELEMENTS", finalSelectedElements);
            } else {
               responseJSON.remove(criteriaNamex);
            }
         }
      }
   }

   public static ArrayList<Long> getRunningProductIdsOfAllReports() throws BaseStatusCode {
      ArrayList<Long> productIdsList = getProductIdListOfAllReports();
      return getRunningProductIdsOfAllReports(productIdsList);
   }

   public static ArrayList<Long> getRunningProductIdsOfAllReports(ArrayList<Long> productIdsList) throws BaseStatusCode {
      ArrayList<Long> runningProductsList = new ArrayList<>();
      if (productIdsList.size() == 1 && CommonUtil.isSameProduct(productIdsList.get(0))) {
         runningProductsList.add(productIdsList.get(0));
      } else if (productIdsList != null && productIdsList.size() > 0) {
         for (int i = 0; i < productIdsList.size(); i++) {
            Long productId = productIdsList.get(i);
            if (isProductRunning(productId) && ComplianceHandler.isFeatureSupportedByProduct(productId, true, false)) {
               runningProductsList.add(productId);
            }
         }
      }

      return runningProductsList;
   }

   public static boolean isProductRunning(Long productId) {
      if (CommonUtil.isSameProduct(productId)) {
         return true;
      } else {
         try {
            return ComplianceHandler.isProductRunning(productId);
         } catch (Exception var2) {
            LOGGER.log(Level.SEVERE, "Exception in isProductRunning", (Throwable)var2);
            return false;
         }
      }
   }

   public static ArrayList<Long> getProductIdListOfAllReports() throws BaseStatusCode {
      ArrayList<Long> productList = new ArrayList<>();
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ComplianceReportGroup"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"));

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null) {
            Iterator<Row> productIterator = dataObject.getRows("ComplianceReportGroup");

            while (productIterator.hasNext()) {
               Row productRow = productIterator.next();
               Long productId = (Long)productRow.get("PRODUCT_ID");
               if (!productList.contains(productId)) {
                  productList.add(productId);
               }
            }
         }

         return productList;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getting product list of all reports", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static HashMap<Long, HashSet<String>> getRunningProductIdsWithCriteriaName() throws BaseStatusCode {
      HashMap<Long, HashSet<String>> productMap = new HashMap<>();
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ComplianceReportGroup"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "CRITERIA_NAME"));

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null) {
            Iterator<Row> productIterator = dataObject.getRows("ComplianceReportGroup");

            while (productIterator.hasNext()) {
               Row productRow = productIterator.next();
               Long productId = (Long)productRow.get("PRODUCT_ID");
               String criteriaName = (String)productRow.get("CRITERIA_NAME");
               if (productMap.containsKey(productId)) {
                  productMap.get(productId).add(criteriaName);
               } else {
                  HashSet<String> criteriaNamesSet = new HashSet<>();
                  criteriaNamesSet.add(criteriaName);
                  productMap.put(productId, criteriaNamesSet);
               }
            }
         }

         return productMap;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getRunningProductIdsWithCriteriaName", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static HashMap<String, HashSet<Long>> getProductIdsInTab(Criteria criteria, boolean isAnalysisSupported) {
      HashSet<Long> productIdsForReport = new HashSet<>();
      HashSet<Long> productIdsForAnalysis = new HashSet<>();
      HashMap<String, HashSet<Long>> productIdsMap = new HashMap<>();
      productIdsMap.put("productIdsForReport", productIdsForReport);
      productIdsMap.put("productIdsForAnalysis", productIdsForAnalysis);
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportDetails", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportDetails", "ComplianceReportGraphDetails", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
      if (isAnalysisSupported) {
         selectQuery.addJoin(new Join("ADSLayoutTabs", "ComplianceTabs", new String[]{"TAB_NAME"}, new String[]{"TAB_NAME"}, 1));
         selectQuery.addJoin(new Join("ComplianceTabs", "FwSourceCriteria", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 1));
         selectQuery.addJoin(new Join("FwSourceCriteria", "FwCompliancePolicyVsCriteria", new String[]{"CRITERIA_ID"}, new String[]{"CRITERIA_ID"}, 1));
         selectQuery.addJoin(
            new Join("FwCompliancePolicyVsCriteria", "FwComplianceRulesVsPolicyCriteria", new String[]{"MAP_ID"}, new String[]{"POLICY_VS_CRITERIA_ID"}, 1)
         );
         selectQuery.addJoin(new Join("ADSLayoutTabs", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      }

      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null) {
            if (dataObject.containsTable("ComplianceReportGroup")) {
               Iterator<Row> rowIterator = dataObject.getRows("ComplianceReportGroup");

               while (rowIterator.hasNext()) {
                  productIdsForReport.add((Long)rowIterator.next().get("PRODUCT_ID"));
               }
            }

            if (dataObject.containsTable("FwCompliancePolicyVsCriteria")) {
               Row policyRow = dataObject.getRow("CompliancePolicy");
               Iterator<Row> rowIterator = dataObject.getRows("FwCompliancePolicyVsCriteria", policyRow);

               while (rowIterator.hasNext()) {
                  Row policyVsCriteriaRow = rowIterator.next();
                  Row criteriaRow = dataObject.getRow("FwSourceCriteria", policyVsCriteriaRow);
                  Long productId = criteriaRow.get("PRODUCT_ID") != null ? (Long)criteriaRow.get("PRODUCT_ID") : CommonUtil.getProductId();
                  productIdsForAnalysis.add(productId);
               }
            }
         }
      } catch (DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "Exception in getting products under a tab ", (Throwable)var12);
      }

      return productIdsMap;
   }

   public static String getMessage(Locale locale, String key, String... params) {
      String value;
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         value = rb.handleGetObject(key, params);
      } catch (Exception var6) {
         value = key;
         LOGGER.log(Level.SEVERE, "Exception in Compliance getMessage", (Throwable)var6);
      }

      return value;
   }

   public static boolean isUserAvailableInProduct(Long productId) {
      boolean response = true;

      try {
         JSONObject responseJSON = ComplianceHandler.getComplianceData(productId, "GET_COMPLIANCE_DATA", new JSONObject(), new Properties(), null);
         if (responseJSON != null && responseJSON.has("ERROR_CODE")) {
            String errorCode = responseJSON.optString("ERROR_CODE", null);
            if (errorCode.equals("00000004") || errorCode.equals("00000008") || errorCode.equals("00000013")) {
               response = false;
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in checking user availability in product ", (Throwable)var4);
      }

      return response;
   }

   public static boolean isComplianceExists(String complianceName, Long groupId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), complianceName, 0);
      criteria = criteria.and(Column.getColumn("ADSLayout", "LAYOUT_GROUP_ID"), groupId, 0);
      return Long.valueOf(DBUtilHandler.getTotalCount("ADSLayout", criteria)) > 0L;
   }

   public static void enableReportGroupsFromProduct() throws BaseStatusCode {
      ArrayList<String> tableList = new ArrayList<>();
      tableList.add("ADSModuleVsComponent");
      tableList.add("ComplianceReportGroup");
      tableList.add("ComplianceReportGroupVsTab");
      tableList.add("ComplianceTabs");
      tableList.add("ComplianceReportDetails");
      ArrayList<String> predefinedTableList = new ArrayList<>();
      predefinedTableList.add("ADSLayout");
      predefinedTableList.add("CompliancePolicy");
      predefinedTableList.add("ADSLayoutTabs");
      predefinedTableList.add("ADSLayoutContainers");
      predefinedTableList.add("ADSContainerVsComponent");
      HashMap<Long, JSONObject> productIdVsDisabledReportMap = new HashMap<>();
      HashMap<Long, JSONObject> componentIdVsTabNameMap = new HashMap<>();
      HashSet<Long> allEnabledComponentIDs = new HashSet<>();

      try {
         ArrayList<Long> runningProductList = getRunningProductIdsOfAllReports();
         Criteria criteria = new Criteria(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"), runningProductList.toArray(), 8);
         DataObject dataObject = CommonUtil.getPersistence().get(tableList, criteria);
         List<Object> containerEntriesMapped = DBUtil.getValuesFromDO(
            CommonUtil.getPersistence().get("ADSTabVsContainer", (Criteria)null), "ADSTabVsContainer", "CONTAINER_ID", null
         );
         if (dataObject != null && !dataObject.isEmpty()) {
            Iterator<Row> reportGroupRows = dataObject.getRows("ComplianceReportGroup");

            while (reportGroupRows.hasNext()) {
               Row reportGroupRow = reportGroupRows.next();
               Long productId = (Long)reportGroupRow.get("PRODUCT_ID");
               boolean isEnabled = (Boolean)reportGroupRow.get("IS_ENABLED");
               Long componentId = (Long)reportGroupRow.get("COMPONENT_ID");
               if (isEnabled) {
                  allEnabledComponentIDs.add(componentId);
               }

               Criteria reportGroupTabCriteria = new Criteria(Column.getColumn("ComplianceReportGroupVsTab", "COMPONENT_ID"), componentId, 0);
               Row complianceReportGroupVsTabRow = dataObject.getRow("ComplianceReportGroupVsTab", reportGroupTabCriteria);
               if (complianceReportGroupVsTabRow != null) {
                  Long tabId = (Long)complianceReportGroupVsTabRow.get("TAB_ID");
                  Criteria complianceTabCriteria = new Criteria(Column.getColumn("ComplianceTabs", "TAB_ID"), tabId, 0);
                  Row complianceTabRow = dataObject.getRow("ComplianceTabs", complianceTabCriteria);
                  Criteria adsModuleVsComponentCriteria = new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), componentId, 0);
                  Row adsModuleComponentRow = dataObject.getRow("ADSModuleVsComponent", adsModuleVsComponentCriteria);
                  if (complianceTabRow != null && adsModuleComponentRow != null) {
                     String tabName = (String)complianceTabRow.get("TAB_NAME");
                     String componentName = (String)adsModuleComponentRow.get("COMPONENT_NAME");
                     JSONObject tabDataJSON = new JSONObject();
                     tabDataJSON.put("TAB_NAME", tabName);
                     tabDataJSON.put("CONTAINER_NAME", componentName);
                     componentIdVsTabNameMap.put(componentId, tabDataJSON);
                  }
               }

               if (!isEnabled) {
                  JSONObject reportGroupsObject;
                  if (productIdVsDisabledReportMap.containsKey(productId)) {
                     reportGroupsObject = productIdVsDisabledReportMap.get(productId);
                  } else {
                     reportGroupsObject = new JSONObject();
                     productIdVsDisabledReportMap.put(productId, reportGroupsObject);
                  }

                  Criteria reportCriteria = new Criteria(Column.getColumn("ComplianceReportDetails", "COMPONENT_ID"), componentId, 0);
                  JSONArray reportArray = new JSONArray();
                  Iterator<Row> reportRows = dataObject.getRows("ComplianceReportDetails", reportCriteria);

                  while (reportRows.hasNext()) {
                     Row reportRow = reportRows.next();
                     reportArray.put(reportRow.get("PRODUCT_REPORT_NAME"));
                  }

                  if (reportArray.length() != 0) {
                     reportGroupsObject.put(componentId.toString(), reportArray);
                  }
               }
            }

            DataObject newDataObjectForPredefinedCompliance = CommonUtil.getPersistence().constructDataObject();
            if (!productIdVsDisabledReportMap.isEmpty()) {
               for (Long productIdx : productIdVsDisabledReportMap.keySet()) {
                  JSONObject reportList = productIdVsDisabledReportMap.get(productIdx);
                  JSONObject requestJSON = new JSONObject();
                  Properties params = new Properties();
                  requestJSON.put("GET_ENABLED_REPORTS", true);
                  requestJSON.put("REPORT_LIST", reportList);
                  params.put("request", URLEncoder.encode(requestJSON.toString()));
                  JSONObject restAPIResponse = new JSONObject();

                  try {
                     restAPIResponse = ComplianceHandler.getComplianceData(productIdx, "GET_COMPLIANCE_DATA", requestJSON, params, null);
                  } catch (Exception var27) {
                     LOGGER.log(Level.SEVERE, "Exception in getting compliance data", (Throwable)var27);
                  }

                  if (restAPIResponse != null) {
                     JSONArray enabledReportGroupList = restAPIResponse.optJSONArray("REPORT_LIST");
                     if (enabledReportGroupList != null && enabledReportGroupList.length() != 0) {
                        ArrayList<Long> componentIdList = new ArrayList<>();

                        for (int i = 0; i < enabledReportGroupList.length(); i++) {
                           componentIdList.add(Long.parseLong(enabledReportGroupList.get(i).toString()));
                        }

                        Criteria reportGroupCriteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentIdList.toArray(), 8);
                        UpdateQueryImpl updateQuery = new UpdateQueryImpl("ComplianceReportGroup");
                        updateQuery.setCriteria(reportGroupCriteria);
                        updateQuery.setUpdateColumn("IS_ENABLED", true);
                        CommonUtil.getPersistence().update(updateQuery);
                        allEnabledComponentIDs.addAll(componentIdList);
                     }
                  }
               }
            }

            Criteria criteriaForPredefinedCompliance = new Criteria(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"), true, 0);
            criteriaForPredefinedCompliance = criteriaForPredefinedCompliance.and(
               Column.getColumn("ADSContainerVsComponent", "COMPONENT_ID"), allEnabledComponentIDs.toArray(), 8
            );
            DataObject predefinedDataObject = CommonUtil.getPersistence().get(predefinedTableList, criteriaForPredefinedCompliance);
            if (predefinedDataObject != null && !predefinedDataObject.isEmpty()) {
               for (Long componentIdx : allEnabledComponentIDs) {
                  JSONObject componentTabJSON = componentIdVsTabNameMap.get(componentIdx);
                  if (componentTabJSON != null) {
                     String containerName = componentTabJSON.optString("CONTAINER_NAME", null);
                     String tabName = componentTabJSON.optString("TAB_NAME", null);
                     Criteria containerCriteria = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_NAME"), containerName, 0);
                     containerCriteria = containerCriteria.and(
                        new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerEntriesMapped.toArray(), 9)
                     );
                     Iterator<Row> containerRows = predefinedDataObject.getRows("ADSLayoutContainers", containerCriteria);

                     while (containerRows.hasNext()) {
                        Row containerRow = containerRows.next();
                        Long layoutId = (Long)containerRow.get("LAYOUT_ID");
                        Long containerId = (Long)containerRow.get("CONTAINER_ID");
                        Criteria tabCriteria = new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0);
                        tabCriteria = tabCriteria.and(Column.getColumn("ADSLayoutTabs", "TAB_NAME"), tabName, 0);
                        Row layoutTabRow = predefinedDataObject.getRow("ADSLayoutTabs", tabCriteria);
                        if (layoutTabRow != null) {
                           Long tabId = (Long)layoutTabRow.get("TAB_ID");
                           Row newTabVsContainerRow = new Row("ADSTabVsContainer");
                           newTabVsContainerRow.set("TAB_ID", tabId);
                           newTabVsContainerRow.set("CONTAINER_ID", containerId);
                           newTabVsContainerRow.set("PRIORITY_ID", containerId);
                           newDataObjectForPredefinedCompliance.addRow(newTabVsContainerRow);
                        }
                     }
                  }
               }
            }

            if (!newDataObjectForPredefinedCompliance.isEmpty()) {
               CommonUtil.getPersistence().update(newDataObjectForPredefinedCompliance);
            }
         }
      } catch (JSONException | DataAccessException var28) {
         LOGGER.log(Level.SEVERE, "Exception in processing enabled reports", (Throwable)var28);
      }
   }

   public static boolean isUserAccessAllowed(Long userId, Long layoutId) {
      boolean isActionAllowedCompliance = false;

      try {
         if (UserHandler.isAdmin(userId)) {
            return true;
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         Criteria predefinedAndUserCriteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
         predefinedAndUserCriteria = predefinedAndUserCriteria.and(new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0));
         selectQuery.setCriteria(predefinedAndUserCriteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject.size("ADSLayout") > 0) {
            isActionAllowedCompliance = true;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in checking user access ", (Throwable)var6);
      }

      return isActionAllowedCompliance;
   }

   public static boolean isComplianceEnabled(Long userID, Long requestedLayoutID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestedLayoutID, 0);
         criteria.and(new Criteria(Column.getColumn("CompliancePolicy", "USER_ID"), userID, 0));
         DataObject policyTableDO = CommonUtil.getPersistence().get(Arrays.asList("CompliancePolicy", "ADSLayout"), criteria);
         if (policyTableDO != null && policyTableDO.containsTable("CompliancePolicy")) {
            return (Boolean)policyTableDO.getFirstRow("CompliancePolicy").get("IS_ENABLED");
         }
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception in checking status of Compliance ", (Throwable)var4);
      }

      return false;
   }

   public static boolean isValidComplianceLayoutId(Long requestedLayoutID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), requestedLayoutID, 0);
         DataObject policyTableDO = CommonUtil.getPersistence().get(Arrays.asList("CompliancePolicy", "ADSLayout"), criteria);
         if (policyTableDO != null && policyTableDO.containsTable("CompliancePolicy")) {
            return true;
         }
      } catch (DataAccessException var3) {
         LOGGER.log(Level.SEVERE, "Exception in checking Compliance layoutID is valid ", (Throwable)var3);
      }

      return false;
   }

   public static String getComplianceName(Long layoutId, Locale locale) {
      try {
         ADSResourceBundle rb = null;

         try {
            rb = I18N.getInstance().getBundle(locale);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception in getting resource bundle : ", (Throwable)var6);
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
         DataObject policyTableDO = CommonUtil.getPersistence().get("ADSLayout", criteria);
         if (policyTableDO != null) {
            Row row = policyTableDO.getFirstRow("ADSLayout");
            return rb.getString((String)row.get("LAYOUT_NAME"));
         }
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception in getComplianceName", (Throwable)var7);
      }

      return null;
   }

   public static void setDeviceNotAvailableMessage(JSONObject responseJSON) throws JSONException {
      JSONObject deviceNotAvailable = new JSONObject();
      String criteriaName = responseJSON.has("CRITERIA_NAME") ? responseJSON.getString("CRITERIA_NAME") : getCriteriaName(responseJSON);
      deviceNotAvailable.put("displayText", "ads.compliance.source_not_available." + criteriaName);
      deviceNotAvailable.put("availability", false);
      responseJSON.put("deviceNotAvailable", deviceNotAvailable);
   }

   public static void auditComplianceChange(ArrayList<String> resourceName, ComplianceUtils.AuditActionType auditActionType, boolean isSchedule) {
      try {
         if (!Boolean.parseBoolean(CommonUtil.getProductParamValue("IS_COMPLIANCE_AUDIT_ENABLED"))) {
            return;
         }

         ComplianceDataHandler complianceDataHandler = (ComplianceDataHandler)ObjectFactory.getInstance().getImpl("COMPLIANCE_DATA_HANDLER_IMPL");
         if (complianceDataHandler != null) {
            if (isSchedule) {
               complianceDataHandler.auditComplianceScheduleChange(resourceName, auditActionType);
            } else {
               complianceDataHandler.auditComplianceChange(resourceName, auditActionType);
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting Compliance Data Handler", (Throwable)var4);
      }
   }

   public static ArrayList<Long> getTabProductIds(Long tabId) throws Exception {
      ArrayList<Long> productList = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ComplianceReportGroup"));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ComplianceTabs", "TAB_ID"), tabId, 0));
      selectQuery.addSelectColumn(Column.getColumn("ADSProducts", "*"));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      Iterator<Row> iterator = dataObject.getRows("ADSProducts");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         productList.add((Long)row.get("PRODUCT_ID"));
      }

      return productList;
   }

   public static JSONArray getComplianceDataForGlobalSearch(ClientRequestHandler clientRequestHandler, Long userId) throws Exception {
      JSONArray resultArray = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
      DataObject complianceTableDo = ComplianceDBUtil.getComplianceDataObjectForGlobalSearch();
      HashMap<String, ArrayList<String>> subTabVsCategory = new HashMap<>();
      ArrayList<String> complianceCategory = new ArrayList<>(Arrays.asList("PREDEFINED_COMPLIANCE", "CUSTOM_COMPLIANCE"));
      subTabVsCategory.put("COMPLIANCE_STANDARDS", complianceCategory);
      if (UserHandler.isAdmin(userId)) {
         ArrayList<String> riskPostureCategory = new ArrayList<>(Arrays.asList("RISK_POSTURE"));
         subTabVsCategory.put("RISK_POSTURE", riskPostureCategory);
      }

      for (String subTab : subTabVsCategory.keySet()) {
         String searchTag = "";
         JSONObject subTabGlobalSearch = new JSONObject();
         if (subTab.equals("COMPLIANCE_STANDARDS")) {
            subTabGlobalSearch.put("DISPLAYNAME", rb.getString("ads.compliance.compliance_standards"));
            searchTag = rb.getString("ads.compliance.compliance_standards") + ",";
         }

         subTabGlobalSearch.put("TYPE", "SUBTAB");
         JSONArray categoryArray = new JSONArray();
         ArrayList<String> getCategory = subTabVsCategory.get(subTab);

         for (int i = 0; i < getCategory.size(); i++) {
            JSONObject categoryGlobalSearch = new JSONObject();
            String categoryType = getCategory.get(i);
            categoryGlobalSearch.put("TYPE", "CATEGORY");
            JSONArray childArray = new JSONArray();
            String categoryDisplayName = "";
            Boolean isSecurityPosture = false;
            Boolean isPredefined;
            if (categoryType.equals("PREDEFINED_COMPLIANCE")) {
               isPredefined = true;
               searchTag = searchTag + rb.getString("ads.compliance.policy") + ",";
               categoryDisplayName = rb.getString("ads.compliance.predefined_compliance");
            } else if (categoryType.equals("RISK_POSTURE")) {
               isPredefined = true;
               isSecurityPosture = true;
               categoryDisplayName = rb.getString("ads.compliance.security_posture");
            } else {
               isPredefined = false;
               searchTag = searchTag + rb.getString("ads.globalsearch.compliance.policy_search_tag") + ",";
               categoryDisplayName = rb.getString("ads.compliance.custom_compliance");
            }

            categoryGlobalSearch.put("NAME", categoryType);
            categoryGlobalSearch.put("DISPLAYNAME", categoryDisplayName);
            Iterator<?> it = complianceTableDo.getRows(
               "ADSLayout",
               new Criteria(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"), isPredefined, 0)
                  .and(
                     new Criteria(Column.getColumn("CompliancePolicy", "IS_SECURITY_POSTURE"), isSecurityPosture, 0)
                        .and(new Criteria(Column.getColumn("CompliancePolicy", "IS_ENABLED"), true, 0))
                  )
            );

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Row policyRow = complianceTableDo.getRow("CompliancePolicy", row);
               JSONObject childGlobalSearch = new JSONObject();
               String layoutName = (String)row.get("LAYOUT_NAME");
               childGlobalSearch.put("DISPLAYNAME", rb.getString(layoutName));
               childGlobalSearch.put("MODELID", row.get("LAYOUT_ID"));
               childGlobalSearch.put("POLICYID", policyRow.get("POLICY_ID"));
               if (isSecurityPosture && !ComplianceDBUtil.isSourceConfigured(complianceTableDo, (Long)policyRow.get("POLICY_ID"))) {
                  childGlobalSearch.put("LINKTO", "compliance.addcompliance");
               } else {
                  childGlobalSearch.put("LINKTO", "compliance.mainpage");
               }

               childGlobalSearch.put("ISPREDEFINED", policyRow.get("IS_PREDEFINED"));
               childGlobalSearch.put("IS_SECURITY_POSTURE", isSecurityPosture);
               childGlobalSearch.put("SEARCH_TAG", searchTag + categoryDisplayName);
               childGlobalSearch.put("ANALYZER_SUPPORT", ComplianceUtil.isAnalysisSupported(policyRow, null, userId, clientRequestHandler.getRequest()));
               childGlobalSearch.put("TYPE", "CHILDMENU");
               childGlobalSearch.put("NAME", layoutName);
               childArray.put(childGlobalSearch);
            }

            categoryGlobalSearch.put("LIST", childArray);
            categoryArray.put(categoryGlobalSearch);
         }

         subTabGlobalSearch.put("LIST", categoryArray);
         subTabGlobalSearch.put("NAME", subTab);
         resultArray.put(subTabGlobalSearch);
      }

      return resultArray;
   }

   public static enum AuditActionType {
      ADDED,
      UPDATED,
      DELETED,
      ENABLED,
      DISABLED;
   }
}
