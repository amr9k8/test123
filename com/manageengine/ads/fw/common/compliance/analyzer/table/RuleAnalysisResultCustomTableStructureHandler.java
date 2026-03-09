package com.manageengine.ads.fw.common.compliance.analyzer.table;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.AbstractComplianceRuleAnalyzer;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.ComplianceRuleAnalyzerInterface;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureProviderImpl;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.lang.reflect.InvocationTargetException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class RuleAnalysisResultCustomTableStructureHandler extends ClientTableStructureProviderImpl {
   private static final Logger LOGGER = Logger.getLogger(RuleAnalysisResultCustomTableStructureHandler.class.getName());
   private static final String FIELD_NAME_PREFIX = "ads.compliance.analyzer.column.";

   @Override
   protected JSONArray getColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      JSONArray columns = new JSONArray();
      JSONObject requestParams = tableIdentifier.getRequest();
      Long complianceId = Long.parseLong(requestParams.get("POLICY_ID").toString());

      try {
         DataObject complianceDataObject = Objects.requireNonNull(
            ComplianceDBUtil.getComplianceAnalyzerRuleDataObject(
               complianceId, !Boolean.parseBoolean(requestParams.get("IS_PREDEFINED").toString()), Long.parseLong(requestParams.get("ACT_ID").toString())
            )
         );
         Row ruleRow = Objects.requireNonNull(complianceDataObject.getRow("FwComplianceRules"));
         WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
         ruleAnalyzerClassHandler.forName(
            ruleRow.get("RULE_ANALYZER_CLASS").toString(), AbstractComplianceRuleAnalyzer.class.getName(), ComplianceRuleAnalyzerInterface.class.getName()
         );
         AbstractComplianceRuleAnalyzer ruleAnalyzerClass = (AbstractComplianceRuleAnalyzer)ruleAnalyzerClassHandler.newInstance();
         boolean isSecurityPosture = (Boolean)Objects.requireNonNull(complianceDataObject.getRow("CompliancePolicy")).get("IS_SECURITY_POSTURE");
         JSONObject resultTypeDetails = Objects.requireNonNull(ruleAnalyzerClass.getResultTypeDetails(new ComplianceRuleData(ruleRow, complianceDataObject)));
         if (!resultTypeDetails.getString("TYPE").equals("TABLE")) {
            LOGGER.log(Level.SEVERE, "Type mismatch. Expected type TABLE but found {0}", resultTypeDetails.getString("TYPE"));
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         JSONArray resultTypeColumns = resultTypeDetails.getJSONArray("COLUMNS");
         int width = 100 / resultTypeColumns.length();

         for (int i = 0; i < resultTypeColumns.length(); i++) {
            JSONObject columnObj = new JSONObject();
            String columnName = !resultTypeColumns.getString(i).isEmpty() ? resultTypeColumns.getString(i) : (isSecurityPosture ? "OU_PATH" : "COMPUTER");
            String fieldName = "ads.compliance.analyzer.column." + columnName.toLowerCase();
            columnObj.put("COLUMNNAME", columnName);
            columnObj.put("DISPLAY_NAME", fieldName);
            columnObj.put("FIELD_ID", columnName);
            columnObj.put("CONFIG_ID", columnName);
            columnObj.put("COLUMN_DISPLAY_TYPE", "Fixed");
            columnObj.put("COLUMN_TABLENAME", "ComplianceRuleResultList");
            columnObj.put("INDEX", i);
            columnObj.put("ISSORTABLE", 0);
            if (columnName.equals("STATUS")) {
               columnObj.put("ISHTML", 3);
               columnObj.put("CUSTOMEXPRESSION", "{\"COMPONENT\":{\"NAME\":\"compliance/policy-detail/rule-additional-details/table-status-name\"}}");
            } else {
               columnObj.put("WIDTH", width + "%");
               columnObj.put("ISHTML", 0);
               columnObj.put("CUSTOMEXPRESSION", new JSONObject().toString());
            }

            columns.put(columnObj);
         }
      } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | DataAccessException var18) {
         LOGGER.log(Level.SEVERE, String.format("Exception while setting table structure for table : %s", tableIdentifier.getTableName()), (Throwable)var18);
      } catch (NoSuchMethodException | InvocationTargetException var19) {
         throw new RuntimeException(var19);
      }

      return columns;
   }
}
