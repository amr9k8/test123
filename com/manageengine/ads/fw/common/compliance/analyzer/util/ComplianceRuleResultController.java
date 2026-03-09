package com.manageengine.ads.fw.common.compliance.analyzer.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleResult;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleResultDetails;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ComplianceRuleResultController {
   private static final Logger LOGGER = Logger.getLogger(ComplianceRuleResultController.class.getName());

   public static HashSet<String> saveComplianceRuleResults(List<ComplianceRuleResult> complianceRuleResults) {
      HashSet<String> sourceList = new HashSet<>();

      try {
         List<Long> ruleIdList = new ArrayList<>();
         DataObject dataObject = CommonUtil.getPersistenceLite().constructDataObject();

         for (ComplianceRuleResult complianceRuleResult : complianceRuleResults) {
            ruleIdList.add(complianceRuleResult.getRuleId());
            sourceList.add(complianceRuleResult.getSourceData());
            Row ruleResultRow = new Row("FwComplianceRuleResults");
            ruleResultRow.set("RULE_ID", complianceRuleResult.getRuleId());
            ruleResultRow.set("RESULT_STATUS", complianceRuleResult.getAnalysisStatus());
            ruleResultRow.set("SOURCE", complianceRuleResult.getSourceData());
            List<ComplianceRuleResultDetails> resultDataList = complianceRuleResult.getResultData();
            dataObject.addRow(ruleResultRow);

            for (ComplianceRuleResultDetails complianceRuleResultDetails : resultDataList) {
               Row resultDataRow = new Row("FwComplianceRuleResultDetails");
               resultDataRow.set("RESULT_ID", ruleResultRow.get("RESULT_ID"));
               resultDataRow.set("STATUS", complianceRuleResultDetails.getStatus());
               resultDataRow.set("OBJECT", complianceRuleResultDetails.getValue());
               dataObject.addRow(resultDataRow);
            }
         }

         Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleResults", "RULE_ID"), ruleIdList.toArray(), 8);
         criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleResults", "SOURCE"), sourceList.toArray(), 8));
         DataObject oldDataObject = CommonUtil.getPersistenceLite().get("FwComplianceRuleResults", criteria);
         if (!oldDataObject.isEmpty()) {
            oldDataObject.deleteRows("FwComplianceRuleResults", criteria);
            CommonUtil.getPersistenceLite().update(oldDataObject);
         }

         CommonUtil.getPersistenceLite().update(dataObject);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while saving compliance rule results", (Throwable)var11);
      }

      return sourceList;
   }

   public static Long getComplianceRuleResultCount(Long ruleId, String source, String filterCriteria) {
      try {
         return DBUtilHandler.getTotalCount(formSelectQuery(ruleId, source, filterCriteria));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while reading compliance rule result count", (Throwable)var4);
         return null;
      }
   }

   private static SelectQuery formSelectQuery(Long ruleId, String source, String filterCriteria) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwComplianceRuleResults"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResults", "RESULT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResults", "SOURCE"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResults", "RESULT_STATUS"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResultDetails", "RESULT_DATA_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResultDetails", "OBJECT"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRuleResultDetails", "STATUS"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRules", "RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRules", "RULE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwComplianceRules", "RULE_ANALYZER_CLASS"));
      Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleResults", "RULE_ID"), ruleId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleResults", "SOURCE"), source, 0));
      selectQuery.addJoin(new Join("FwComplianceRuleResults", "FwComplianceRuleResultDetails", new String[]{"RESULT_ID"}, new String[]{"RESULT_ID"}, 1));
      selectQuery.addJoin(new Join("FwComplianceRuleResults", "FwComplianceRules", new String[]{"RULE_ID"}, new String[]{"RULE_ID"}, 1));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwComplianceRuleResultDetails", "OBJECT"), true));
      if (!filterCriteria.equals("ALL")) {
         criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleResultDetails", "STATUS"), filterCriteria.equals("SUCCESS") ? 1 : 0, 0));
      }

      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   public static ComplianceRuleResult getComplianceRuleResults(
      Long ruleId, String source, int limit, int offset, String responseType, boolean isSummary, String filterCriteria
   ) {
      ComplianceRuleResult complianceRuleResult = null;

      try {
         SelectQuery selectQuery = formSelectQuery(ruleId, source, filterCriteria);
         if (limit != -1 && offset != -1) {
            selectQuery.setRange(new Range(offset, limit));
         }

         DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row ruleResultRow = dataObject.getFirstRow("FwComplianceRuleResults");
            List<ComplianceRuleResultDetails> resultDataList = new ArrayList<>();
            Row ruleRow = dataObject.getFirstRow("FwComplianceRules");
            Iterator resultDataIterator = dataObject.getRows("FwComplianceRuleResultDetails");

            while (resultDataIterator.hasNext()) {
               Row resultDataRow = (Row)resultDataIterator.next();
               ComplianceRuleResultDetails resultData = new ComplianceRuleResultDetails((Long)resultDataRow.get("STATUS"), (String)resultDataRow.get("OBJECT"));
               resultData.setResponseType(responseType);
               resultDataList.add(resultData);
               if (isSummary) {
                  break;
               }
            }

            complianceRuleResult = new ComplianceRuleResult(
               (Long)ruleRow.get("RULE_ID"), (String)ruleResultRow.get("SOURCE"), (Long)ruleResultRow.get("RESULT_STATUS"), resultDataList
            );
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception while reading compliance rule results", (Throwable)var16);
      }

      return complianceRuleResult;
   }
}
