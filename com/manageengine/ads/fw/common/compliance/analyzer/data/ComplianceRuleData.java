package com.manageengine.ads.fw.common.compliance.analyzer.data;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.AbstractComplianceRuleAnalyzer;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.ComplianceRuleAnalyzerInterface;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceRuleData {
   Long ruleId;
   Long productId;
   ArrayList<ComplianceRuleParamData> paramsList;
   JSONArray columnList;
   AbstractComplianceRuleAnalyzer analyzer;
   JSONArray selectedSource;
   String analyzerClassName;
   ArrayList<SourceCriteria> sourceCriteriaList = new ArrayList<>();
   JSONObject resultParams;
   String ruleName;
   String responseType;

   void init(Row adscompliancerulesRow, DataObject dataObject) throws ClassNotFoundException, InstantiationException, IllegalAccessException, DataAccessException {
      this.ruleId = (Long)adscompliancerulesRow.get("RULE_ID");
      this.analyzerClassName = (String)adscompliancerulesRow.get("RULE_ANALYZER_CLASS");
      this.analyzer = (AbstractComplianceRuleAnalyzer)Class.forName(this.analyzerClassName).newInstance();
      this.paramsList = new ArrayList<>();
      this.ruleName = (String)adscompliancerulesRow.get("RULE_NAME");
      this.sourceCriteriaList = new ArrayList<>();
      if (dataObject != null) {
         long policyId = (Long)dataObject.getFirstRow("CompliancePolicy").get("POLICY_ID");
         Iterator iterator = dataObject.getRows(
            "FwCompliancePolicyVsCriteria", new Criteria(Column.getColumn("FwCompliancePolicyVsCriteria", "POLICY_ID"), policyId, 0)
         );
         Row ruleVsPolicyRow = dataObject.getRow(
            "FwComplianceRuleVsPolicy",
            new Criteria(Column.getColumn("FwComplianceRuleVsPolicy", "RULE_ID"), this.ruleId, 0)
               .and(new Criteria(Column.getColumn("FwComplianceRuleVsPolicy", "POLICY_ID"), policyId, 0))
         );
         long ruleVsPolicyMapId = (Long)ruleVsPolicyRow.get("MAP_ID");
         this.responseType = String.valueOf(ruleVsPolicyRow.get("RESPONSE_TYPE"));
         this.setColumnList(ruleVsPolicyMapId, dataObject);
         HashSet<String> criteriaSet = new HashSet<>();

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Row ruleVsPolicyCriteriaRow = dataObject.getRow(
               "FwComplianceRulesVsPolicyCriteria",
               new Criteria(Column.getColumn("FwComplianceRulesVsPolicyCriteria", "RULE_ID"), this.ruleId, 0)
                  .and(new Criteria(Column.getColumn("FwComplianceRulesVsPolicyCriteria", "POLICY_VS_CRITERIA_ID"), row.get("MAP_ID"), 0))
            );
            if (ruleVsPolicyCriteriaRow != null) {
               Row criteriaRow = dataObject.getRow("FwSourceCriteria", row);
               String criteriaName = (String)criteriaRow.get("CRITERIA_NAME");
               Long productId = (Long)criteriaRow.get("PRODUCT_ID");
               if (!criteriaSet.contains(criteriaName)) {
                  criteriaSet.add(criteriaName);
                  if (dataObject.getRows("FwComplianceRulesVsPolicyCriteria", row).hasNext()) {
                     String analyzerClass = (String)ruleVsPolicyCriteriaRow.get("RULE_CRITERIA_ANALYZER_CLASS");
                     SourceCriteria sourceCriteria = new SourceCriteria(criteriaName, analyzerClass, productId);
                     this.sourceCriteriaList.add(sourceCriteria);
                  }
               }
            }
         }
      }
   }

   public ComplianceRuleData(Row adscompliancerulesRow, DataObject dataObject) throws ClassNotFoundException, InstantiationException, IllegalAccessException, DataAccessException {
      this.init(adscompliancerulesRow, dataObject);
   }

   public ComplianceRuleData(Row adscompliancerulesRow) throws ClassNotFoundException, InstantiationException, IllegalAccessException, InvocationTargetException, NoSuchMethodException {
      this.ruleId = (Long)adscompliancerulesRow.get("RULE_ID");
      String analyzerClassName = (String)adscompliancerulesRow.get("RULE_ANALYZER_CLASS");
      WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
      ruleAnalyzerClassHandler.forName(analyzerClassName, AbstractComplianceRuleAnalyzer.class.getName(), ComplianceRuleAnalyzerInterface.class.getName());
      this.analyzer = (AbstractComplianceRuleAnalyzer)ruleAnalyzerClassHandler.newInstance();
      this.paramsList = new ArrayList<>();
      this.ruleName = (String)adscompliancerulesRow.get("RULE_NAME");
   }

   public JSONArray getColumnList() {
      return this.columnList;
   }

   public void setColumnList(long ruleVsPolicyMapId, DataObject dataObject) throws DataAccessException {
      this.columnList = new JSONArray();
      this.columnList.put(this.responseType);
      Iterator<?> iterator = dataObject.getRows(
         "FwComplianceRulePolicyVsColumnMapping",
         new Criteria(Column.getColumn("FwComplianceRulePolicyVsColumnMapping", "RULE_VS_POLICY_MAP_ID"), ruleVsPolicyMapId, 0)
      );

      while (iterator.hasNext()) {
         Row rulePolicyVsColumnRow = (Row)iterator.next();
         this.columnList.put(rulePolicyVsColumnRow.get("COLUMN_NAME"));
      }

      this.columnList.put("STATUS");
   }

   public void setRuleParams(ArrayList paramsList) {
      this.paramsList = paramsList;
   }

   public void addRuleParam(String paramName, String paramValue, int comparator) {
      this.paramsList.add(new ComplianceRuleParamData(paramName, paramValue, comparator));
   }

   public void setExecutor(AbstractComplianceRuleAnalyzer analyzer) {
      this.analyzer = analyzer;
   }

   public ComplianceRuleAnalyzerInterface getAnalyzer() throws ClassNotFoundException, InstantiationException, IllegalAccessException {
      return (ComplianceRuleAnalyzerInterface)(!this.sourceCriteriaList.isEmpty()
         ? (ComplianceRuleAnalyzerInterface)Class.forName("com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.MultiSourceRuleAnalyzer")
            .newInstance()
         : this.analyzer);
   }

   public JSONArray getSelectedSourceArray() {
      return this.selectedSource;
   }

   public JSONArray getSelectedSource() {
      return this.sourceCriteriaList.size() == 1 ? this.sourceCriteriaList.get(0).getSelectedSource() : null;
   }

   public SourceCriteria getSelectedSourceCriteria() {
      return this.sourceCriteriaList.size() == 1 ? this.sourceCriteriaList.get(0) : null;
   }

   public ArrayList<SourceCriteria> getSourceCriteriaList() {
      return this.sourceCriteriaList;
   }

   public void setSelectedSourceData(ComplianceData complianceData) {
      if (complianceData.getSelectedSourceFilter() != null && complianceData.getSelectedSourceFilter().length() != 0) {
         this.selectedSource = complianceData.getSelectedSourceFilter();
      } else {
         for (SourceCriteria sourceCriteriaData : this.sourceCriteriaList) {
            String criteria = sourceCriteriaData.getCriteriaName();
            JSONObject sourceData = complianceData.getSelectedSourceData(criteria);
            if (complianceData.isSourceFilterAvailable()) {
               JSONArray sourceArray = new JSONArray();
               if (sourceData != null) {
                  sourceArray.put(sourceData.getJSONArray("SELECTED_ELEMENTS").get(0));
               }

               this.selectedSource = sourceArray;
            } else {
               JSONArray selectedSource = new JSONArray();
               if (sourceData != null) {
                  JSONArray groupData = sourceData.optJSONArray("GROUP_DATA");

                  for (int i = 0; i < groupData.length(); i++) {
                     JSONArray elements = groupData.getJSONObject(i).getJSONArray("ELEMENTS");
                     JSONArray elementID = new JSONArray();

                     for (int j = 0; j < elements.length(); j++) {
                        if (elements.getJSONObject(j).opt("DETAILS") != null) {
                           elementID.put(
                              elements.getJSONObject(j).getJSONObject("DETAILS").getString("NAME")
                                 + "@"
                                 + elements.getJSONObject(j).getJSONObject("DETAILS").getString("DOMAIN")
                           );
                        } else if (!criteria.equals("windowsList")) {
                           elementID.put(elements.getJSONObject(j).get("ELEMENT_ID").toString());
                        }
                     }

                     JSONUtil.concatJSONArray(selectedSource, elementID, false);
                  }
               }

               this.selectedSource = selectedSource;
            }

            sourceCriteriaData.setSelectedSource(this.selectedSource);
         }
      }
   }

   public void setRuleParams(DataObject dataObject) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "RULE_ID"), this.ruleId, 0);
      Long policyId = (Long)dataObject.getRow("CompliancePolicy").get("POLICY_ID");
      criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "POLICY_ID"), policyId, 0));
      Iterator iterator = dataObject.getRows("FwComplianceRuleParamMapping", criteria);

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         Row paramRow = dataObject.getRow("FwComplianceRuleParams", row);
         String paramName = (String)paramRow.get("PARAM_NAME");
         Row paramValueRow = dataObject.getRow("FwComplianceRuleParamMapping", row);
         String paramValue = (String)paramValueRow.get("PARAM_VALUE");
         int comparator = (Integer)paramValueRow.get("COMPARATOR");
         this.addRuleParam(paramName, paramValue, comparator);
      }

      this.paramsList.sort(Comparator.comparing(ComplianceRuleParamData::getParamName));
   }

   public ArrayList<ComplianceRuleParamData> getRuleParams() {
      return this.paramsList;
   }

   public void setResultParams(JSONObject jsonObject) {
      this.resultParams = jsonObject;
   }

   public JSONObject getResultParams() {
      return this.resultParams;
   }

   public Long getProductId() {
      return this.productId;
   }

   public Long getRuleId() {
      return this.ruleId;
   }

   public String getRuleName() {
      return this.ruleName;
   }

   public String getResponseType() {
      return this.responseType;
   }
}
