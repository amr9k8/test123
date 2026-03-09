package com.manageengine.ads.fw.common.compliance.analyzer.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.AbstractComplianceRuleAnalyzer;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.ComplianceRuleAnalyzerInterface;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.model.ClientTableModel;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class RuleAnalysisResultTableModel extends ClientTableModel {
   private static final Logger LOGGER = Logger.getLogger(RuleAnalysisResultTableModel.class.getName());

   @Override
   public void execute(ClientRequestHandler requestHandler, JSONObject reqJsonObject, ResponseBuilder responseBuilder) {
      try {
         Long complianceId = Long.parseLong(reqJsonObject.get("POLICY_ID").toString());
         DataObject dataObject = Objects.requireNonNull(
            ComplianceDBUtil.getComplianceAnalyzerRuleDataObject(
               complianceId, !Boolean.parseBoolean(reqJsonObject.get("IS_PREDEFINED").toString()), Long.parseLong(reqJsonObject.get("ACT_ID").toString())
            )
         );
         Row ruleRow = Objects.requireNonNull(dataObject.getRow("FwComplianceRules"));
         WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
         ruleAnalyzerClassHandler.forName(
            ruleRow.get("RULE_ANALYZER_CLASS").toString(), AbstractComplianceRuleAnalyzer.class.getName(), ComplianceRuleAnalyzerInterface.class.getName()
         );
         AbstractComplianceRuleAnalyzer ruleAnalyzerClass = (AbstractComplianceRuleAnalyzer)ruleAnalyzerClassHandler.newInstance();
         Row actRow = Objects.requireNonNull(dataObject.getRow("CompliancePolicyAct"));
         ComplianceRuleData complianceRuleData = new ComplianceRuleData(ruleRow, dataObject);
         ComplianceData complianceData = new ComplianceData(complianceId);
         if (reqJsonObject.has("SELECTED_SOURCE")) {
            complianceData.setSelectedSourceFilter(new JSONArray().put(reqJsonObject.get("SELECTED_SOURCE")));
         }

         complianceRuleData.setSelectedSourceData(complianceData);
         complianceRuleData.setRuleParams(dataObject.getDataObject(dataObject.getTableNames(), actRow));
         JSONObject resultParams = new JSONObject();
         resultParams.put("TYPE", "TABLE");
         resultParams.put("LIMIT", reqJsonObject.get("LIMIT"));
         resultParams.put("STARTFROM", reqJsonObject.get("STARTFROM"));
         resultParams.put("FILTER_CRITERIA", reqJsonObject.get("CRITERIA"));
         String page = "";
         String indexKey = "";
         if (reqJsonObject.has("START_INDEX")) {
            indexKey = "START_INDEX";
            page = "NEXT";
         } else if (reqJsonObject.has("END_INDEX")) {
            indexKey = "END_INDEX";
            page = "PREVIOUS";
         }

         JSONObject index = reqJsonObject.optString(indexKey) != null && !reqJsonObject.optString(indexKey).isEmpty()
            ? new JSONObject(reqJsonObject.optString(indexKey))
            : null;
         if (index == null) {
            Integer indexValue = resultParams.getInt("STARTFROM") == 1 ? 0 : null;
            page = resultParams.getInt("STARTFROM") == 1 ? "NEXT" : "PREVIOUS";
            index = new JSONObject();

            for (SourceCriteria sourceCriteria : complianceRuleData.getSourceCriteriaList()) {
               index.put(sourceCriteria.getCriteriaName(), indexValue);
            }
         }

         resultParams.put("INDEX", index);
         resultParams.put("PAGE", page);
         complianceRuleData.setResultParams(resultParams);
         long layoutId = (Long)dataObject.getFirstRow("CompliancePolicy").get("LAYOUT_ID");
         String layoutName = (String)DBUtil.getColumnValue("ADSLayout", "LAYOUT_NAME", new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0));
         resultParams.put("LAYOUT_NAME", layoutName);
         JSONObject resultObj = ruleAnalyzerClass.getResults(complianceRuleData, complianceRuleData.getSelectedSourceCriteria(), false, true);
         JSONArray tableRows = resultObj.getJSONArray("RESULT_LIST");
         JSONArray resultArray = new JSONArray();
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String tablePrefix = "ComplianceRuleResultList_";

         for (int i = 0; i < tableRows.length(); i++) {
            JSONObject ruleObject = new JSONObject();
            JSONObject tableRowObject = (JSONObject)tableRows.get(i);
            JSONArray columns = ruleAnalyzerClass.getResultTypeDetails(complianceRuleData).getJSONArray("COLUMNS");

            for (int j = 0; j < columns.length(); j++) {
               String columnName = columns.getString(j);
               if (columnName.equals("STATUS")) {
                  JSONObject status = new JSONObject();
                  status.put("STATUS", tableRowObject.getJSONObject("STATUS").getString("STATUS"));
                  status.put("VALUE", rb.getString(tableRowObject.getJSONObject("STATUS").getString("VALUE")));
                  status.put("USER_LIST", tableRowObject.getJSONObject("STATUS").optJSONArray("USER_LIST"));
                  ruleObject.put(tablePrefix + "STATUS", status);
               } else {
                  ruleObject.put(tablePrefix + columnName, tableRowObject.getString(columnName));
               }
            }

            ruleObject.put("HELP_DOC_LINK", tableRowObject.optString("HELP_DOC_LINK"));
            resultArray.put(ruleObject);
         }

         responseBuilder.addKeyPair("NEXTINDEX", resultObj.optJSONObject("NEXTINDEX"));
         responseBuilder.addKeyPair("CURRENTINDEX", resultObj.optJSONObject("CURRENTINDEX"));
         responseBuilder.setResponse(resultArray);
         responseBuilder.setTotalCount(resultObj.getJSONObject("STATUS_RESULT_TABLE_LIST").getLong(reqJsonObject.getString("CRITERIA")));
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Exception while loading result table", (Throwable)var31);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      }
   }
}
