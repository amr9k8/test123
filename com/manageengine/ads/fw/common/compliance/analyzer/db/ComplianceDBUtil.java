package com.manageengine.ads.fw.common.compliance.analyzer.db;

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
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceDBUtil {
   public static DataObject getComplianceAnalyzerDataObject(Long compliancePolicyId, boolean isCustomCompliance) throws DataAccessException {
      return getComplianceAnalyzerDataObject(compliancePolicyId, isCustomCompliance, null, null, true, true, true, true, true, true, true, true, true, false);
   }

   public static DataObject getComplianceAnalyzerRuleDataObject(Long compliancePolicyId, boolean isCustomCompliance, Long actId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("CompliancePolicyAct", "ACT_ID"), actId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("FwCompliancePolicyVsCriteria", "POLICY_ID"), compliancePolicyId, 0));
      return getComplianceAnalyzerDataObject(
         compliancePolicyId, isCustomCompliance, null, criteria, true, true, false, false, false, false, false, false, true, false
      );
   }

   public static DataObject getComplianceAnalyzerScheduleDataObject(Long compliancePolicyId, boolean isCustomCompliance) throws DataAccessException {
      List<Column> columnList = new ArrayList<>();
      columnList.add(Column.getColumn("FwComplianceRuleSchedules", "*"));
      columnList.add(Column.getColumn("FwComplianceRuleScheduleHistory", "*"));
      return getComplianceAnalyzerDataObject(
         compliancePolicyId, isCustomCompliance, columnList, null, false, false, true, false, false, false, true, false, false, false
      );
   }

   public static DataObject getComplianceAnalyzerScheduleHistoryDataObject(Long policyId, Long scheduleId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleScheduleHistory", "POLICY_ID"), policyId, 0)
         .and(new Criteria(Column.getColumn("FwComplianceRuleScheduleHistory", "SCHEDULE_ID"), scheduleId, 0));
      return CommonUtil.getPersistence().get("FwComplianceRuleScheduleHistory", criteria);
   }

   public static DataObject getComplianceAnalyzerDataObject(Long compliancePolicyId) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
      Criteria criteria = compliancePolicyId != null ? new Criteria(Column.getColumn("CompliancePolicyAct", "POLICY_ID"), compliancePolicyId, 0) : null;
      selectQuery.addJoin(new Join("CompliancePolicy", "CompliancePolicyAct", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("CompliancePolicyAct", "ACT_NAME"), true));
      if (criteria != null) {
         selectQuery.setCriteria(criteria);
      }

      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject getComplianceAnalyzerScheduleDetailsDataObject(Long scheduleId, Long policyId, String policyUniqueName) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwComplianceRuleSchedules"));
      Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleSchedules", "SCHEDULE_ID"), scheduleId, 0);
      selectQuery.addJoin(
         new Join("FwComplianceRuleSchedules", "FwCompliancePolicyCriteriaVsSchedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1)
      );
      selectQuery.addJoin(
         new Join("FwCompliancePolicyCriteriaVsSchedule", "FwCompliancePolicyVsCriteria", new String[]{"POLICY_VS_CRITERIA_ID"}, new String[]{"MAP_ID"}, 1)
      );
      selectQuery.addJoin(
         new Join("FwCompliancePolicyVsCriteria", "FwComplianceRulesVsPolicyCriteria", new String[]{"MAP_ID"}, new String[]{"POLICY_VS_CRITERIA_ID"}, 1)
      );
      selectQuery.addJoin(new Join("FwComplianceRulesVsPolicyCriteria", "FwComplianceRules", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addJoin(new Join("FwCompliancePolicyVsCriteria", "FwSourceCriteria", new String[]{"CRITERIA_ID"}, new String[]{"CRITERIA_ID"}, 1));
      selectQuery.addJoin(new Join("FwComplianceRules", "FwComplianceActVsRules", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addJoin(new Join("FwComplianceRules", "FwComplianceRuleVsPolicy", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addJoin(new Join("FwComplianceActVsRules", "CompliancePolicyAct", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
      selectQuery.addJoin(new Join("CompliancePolicyAct", "CompliancePolicy", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
      selectQuery.addJoin(new Join("CompliancePolicy", "FWCompliancePolicyVsUniqueName", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
      if (policyUniqueName != null) {
         criteria = criteria.and(new Criteria(Column.getColumn("FWCompliancePolicyVsUniqueName", "UNIQUE_NAME"), policyUniqueName, 0));
      } else if (policyId != null) {
         criteria = criteria.and(new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyId, 0));
      }

      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(criteria);
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject getComplianceAnalyzerDataObject(
      Long compliancePolicyId,
      boolean isCustomCompliance,
      List<Column> columnList,
      Criteria inputCriteria,
      boolean isRuleDataRequired,
      boolean isRuleParamDataRequired,
      boolean isScheduleDataRequired,
      boolean isActModeRequired,
      boolean isDocumentRepositoryRequired,
      boolean isReportDataRequired,
      boolean isSelectedSourceCriteriaRequired,
      boolean isProductMappingRequired,
      boolean isRuleCriteriaDataRequired,
      boolean isTabDataRequired
   ) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
      Criteria criteria = compliancePolicyId != null ? new Criteria(Column.getColumn("CompliancePolicyAct", "POLICY_ID"), compliancePolicyId, 0) : null;
      if (isCustomCompliance) {
         selectQuery.addJoin(new Join("CompliancePolicy", "FwCustomCompliancePolicyVsRules", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         selectQuery.addJoin(new Join("FwCustomCompliancePolicyVsRules", "FwComplianceRules", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      } else {
         selectQuery.addJoin(new Join("CompliancePolicy", "CompliancePolicyAct", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         selectQuery.addJoin(new Join("CompliancePolicyAct", "FwComplianceActVsRules", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceActVsRules", "FwComplianceRules", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceRules", "FwComplianceRuleVsPolicy", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceRuleVsPolicy", "FwCompliancePolicyVsCriteria", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("CompliancePolicyAct", "PRIORITY_ID"), true));
      }

      if (isProductMappingRequired) {
         selectQuery.addJoin(new Join("CompliancePolicyAct", "FwComplianceActVsProducts", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceActVsProducts", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      }

      if (isScheduleDataRequired) {
         selectQuery.addJoin(
            new Join("FwCompliancePolicyVsCriteria", "FwCompliancePolicyCriteriaVsSchedule", new String[]{"MAP_ID"}, new String[]{"POLICY_VS_CRITERIA_ID"}, 1)
         );
         selectQuery.addJoin(
            new Join("FwCompliancePolicyCriteriaVsSchedule", "FwComplianceRuleSchedules", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1)
         );
         selectQuery.addJoin(
            new Join("FwCompliancePolicyVsCriteria", "FwComplianceRuleScheduleHistory", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1)
         );
      }

      if (isActModeRequired) {
         selectQuery.addJoin(new Join("CompliancePolicyAct", "FwComplianceActVsMode", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceActVsMode", "FwComplianceActVerificationModes", new String[]{"MODE_ID"}, new String[]{"MODE_ID"}, 1));
      }

      if (isDocumentRepositoryRequired) {
         selectQuery.addJoin(new Join("CompliancePolicyAct", "FwComplianceDocuments", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
      }

      if (isRuleParamDataRequired) {
         selectQuery.addJoin(new Join("FwComplianceRules", "FwComplianceRuleParamMapping", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
         selectQuery.addJoin(new Join("FwComplianceRuleParamMapping", "FwComplianceRuleParams", new String[]{"PARAM_ID"}, new String[]{"PARAM_ID"}, 1));
      }

      if (isRuleCriteriaDataRequired) {
         selectQuery.addJoin(
            new Join("FwCompliancePolicyVsCriteria", "FwComplianceRulesVsPolicyCriteria", new String[]{"MAP_ID"}, new String[]{"POLICY_VS_CRITERIA_ID"}, 1)
         );
         selectQuery.addJoin(
            new Join("FwComplianceRuleVsPolicy", "FwComplianceRulePolicyVsColumnMapping", new String[]{"MAP_ID"}, new String[]{"RULE_VS_POLICY_MAP_ID"}, 1)
         );
         selectQuery.addJoin(new Join("FwCompliancePolicyVsCriteria", "FwSourceCriteria", new String[]{"CRITERIA_ID"}, new String[]{"CRITERIA_ID"}, 1));
      }

      if (isTabDataRequired) {
         selectQuery.addJoin(new Join("FwSourceCriteria", "ComplianceTabs", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 2));
      }

      if (isReportDataRequired) {
         if (!isCustomCompliance) {
            selectQuery.addJoin(new Join("CompliancePolicyAct", "CompliancePolicyActToGroup", new String[]{"ACT_ID"}, new String[]{"ACT_ID"}, 1));
            selectQuery.addJoin(new Join("CompliancePolicyActToGroup", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
         } else {
            selectQuery.addJoin(new Join("CompliancePolicy", "ADSLayout", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
            selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
            selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
            selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
            selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
         }

         selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
         selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportDetails", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), true));
      }

      if (isSelectedSourceCriteriaRequired) {
         if (!isReportDataRequired || isReportDataRequired && !isCustomCompliance) {
            selectQuery.addJoin(new Join("CompliancePolicy", "ADSLayout", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
         }

         selectQuery.addJoin(new Join("ADSLayout", "ComplianceCategoryCriteria", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      }

      if (columnList == null) {
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      } else {
         selectQuery.addSelectColumns(columnList);
      }

      if (compliancePolicyId == null && inputCriteria != null) {
         criteria = inputCriteria;
      } else if (compliancePolicyId != null && inputCriteria != null) {
         criteria = criteria.and(inputCriteria);
      }

      if (criteria != null) {
         selectQuery.setCriteria(criteria);
      }

      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject getSourceConfiguredDataObject(Criteria customCriteria) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
      selectQuery.addJoin(
         new Join(Table.getTable("CompliancePolicy"), Table.getTable("ComplianceCategoryCriteria"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "TAB_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "REPORT_CRITERIA"));
      selectQuery.setCriteria(customCriteria);
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject getComplianceTabsDataObject(Criteria customCriteria) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
      selectQuery.addJoin(new Join("CompliancePolicy", "ADSLayout", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutContainers", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1));
      selectQuery.addJoin(new Join("ADSLayoutContainers", "ADSContainerVsComponent", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSContainerVsComponent", "ADSModuleVsComponent", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1));
      selectQuery.addJoin(new Join("ADSModuleVsComponent", "ComplianceReportGroup", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ComplianceReportGroupVsTab", new String[]{"COMPONENT_ID"}, new String[]{"COMPONENT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroup", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addJoin(new Join("ComplianceReportGroupVsTab", "ComplianceTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "POLICY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceTabs", "TAB_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceTabs", "CRITERIA_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceTabs", "SOURCE_SELECTION"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSProducts", "PRODUCT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsComponent", "CONTAINER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSContainerVsComponent", "MODULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSModuleVsComponent", "MODULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroup", "PRODUCT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroupVsTab", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceReportGroupVsTab", "TAB_ID"));
      selectQuery.setCriteria(customCriteria);
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject isSourceConfiguredDataObject(Criteria customCriteria) throws DataAccessException {
      DataObject sourceConfiguredDataObject = getComplianceTabsDataObject(customCriteria);
      sourceConfiguredDataObject.append(getSourceConfiguredDataObject(customCriteria));
      sourceConfiguredDataObject.addJoin(
         new Join(Table.getTable("CompliancePolicy"), Table.getTable("ComplianceCategoryCriteria"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1)
      );
      return sourceConfiguredDataObject;
   }

   public static DataObject getComplianceDataObjectForGlobalSearch() throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("CompliancePolicy"));
      selectQuery.addJoin(new Join("CompliancePolicy", "ADSLayout", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
      selectQuery.addJoin(
         new Join(Table.getTable("CompliancePolicy"), Table.getTable("ComplianceCategoryCriteria"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "POLICY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_ANALYSIS_SUPPORTED"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "IS_SECURITY_POSTURE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "LAYOUT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "TAB_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ComplianceCategoryCriteria", "REPORT_CRITERIA"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static boolean isSourceConfigured(DataObject criteriaDataObject, Long policyID) throws Exception {
      Criteria sourceCriteria = null;
      if (policyID != null) {
         sourceCriteria = new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyID, 0);
      }

      DataObject policyDataObject = criteriaDataObject.getDataObject(
         criteriaDataObject.getTableNames(), criteriaDataObject.getRow("CompliancePolicy", sourceCriteria)
      );
      if (!policyDataObject.getRows("ComplianceCategoryCriteria").hasNext()) {
         Iterator<?> iterator = policyDataObject.getRows("ComplianceTabs", new Criteria(Column.getColumn("ComplianceTabs", "SOURCE_SELECTION"), null, 0));

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            long tabId = (Long)row.get("TAB_ID");
            DataObject tabDataObject = policyDataObject.getDataObject(
               policyDataObject.getTableNames(),
               policyDataObject.getRow("ComplianceTabs", new Criteria(Column.getColumn("ComplianceTabs", "TAB_ID"), tabId, 0))
            );
            Iterator<?> productIterator = tabDataObject.getRows("ADSProducts");

            while (productIterator.hasNext()) {
               if (ComplianceUtils.isProductIntegrated((Long)((Row)productIterator.next()).get("PRODUCT_ID"))) {
                  return true;
               }
            }
         }
      } else {
         Iterator<?> sourceIterator = policyDataObject.getRows("ComplianceCategoryCriteria");

         while (sourceIterator.hasNext()) {
            Row categoryCriteriaRow = (Row)sourceIterator.next();
            JSONObject sourceData = new JSONObject((String)categoryCriteriaRow.get("REPORT_CRITERIA"));
            if (!sourceData.optJSONArray("SELECTED_ELEMENTS").isEmpty()
               || !sourceData.optJSONArray("SELECTED_GROUPS").isEmpty()
               || sourceData.optBoolean("SELECT_ALL_ELEMENTS")) {
               return true;
            }
         }
      }

      return false;
   }

   public static JSONArray getConfiguredSourceList(Long policyID) throws DataAccessException {
      JSONArray sourceList = new JSONArray();
      Criteria sourceCriteria;
      if (policyID != null) {
         sourceCriteria = new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyID, 0);
      } else {
         sourceCriteria = new Criteria(Column.getColumn("CompliancePolicy", "IS_ENABLED"), true, 0);
      }

      DataObject criteriaDataObject = CommonUtil.getPersistence()
         .get(Arrays.asList("ComplianceCategoryCriteria", "ADSLayout", "CompliancePolicy"), sourceCriteria);
      Iterator sourceIterator = criteriaDataObject.getRows("ComplianceCategoryCriteria");

      while (sourceIterator.hasNext()) {
         Row categoryCriteriaRow = (Row)sourceIterator.next();
         JSONObject sourceData = new JSONObject((String)categoryCriteriaRow.get("REPORT_CRITERIA"));
         JSONArray distinguishedSourceList = sourceData.getJSONArray("SELECTED_ELEMENTS");

         for (int j = 0; j < distinguishedSourceList.length(); j++) {
            if (sourceData.getString("CRITERIA_NAME").equals("domainList")) {
               sourceList.put(ComplianceRuleADGPOUtil.getDomainName(distinguishedSourceList.getString(j)));
            } else {
               sourceList.put(distinguishedSourceList.get(j));
            }
         }
      }

      return sourceList;
   }

   public static boolean isPredefinedCompliance(Long policyId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyId, 0);
      criteria.and(new Criteria(Column.getColumn("CompliancePolicy", "IS_PREDEFINED"), true, 0));
      return !CommonUtil.getPersistence().get("CompliancePolicy", criteria).isEmpty();
   }

   public static Long getPolicyId(String policyUniqueName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("FWCompliancePolicyVsUniqueName", "UNIQUE_NAME"), policyUniqueName, 0);
      return (Long)CommonUtil.getPersistence().get("FWCompliancePolicyVsUniqueName", criteria).getFirstValue("FWCompliancePolicyVsUniqueName", "POLICY_ID");
   }
}
