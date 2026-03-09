package com.manageengine.ads.fw.common.compliance.reporter.table.model;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceCriteriaHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceReportFieldsUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureProviderImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceCustomTableStructureHandler extends ClientTableStructureProviderImpl {
   private static final Logger LOGGER = Logger.getLogger(ComplianceCustomTableStructureHandler.class.getName());

   @Override
   protected Float getCustomColumnInsertionIndex() {
      return 2.0F;
   }

   @Override
   protected JSONArray customizeColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(tableIdentifier.getLocale());
         JSONArray arr = new JSONArray();
         if (tableIdentifier.getCustomStructureRequest().has("REPORT_ID")) {
            Long reportID = tableIdentifier.getCustomStructureRequest().optLong("REPORT_ID", 0L);
            if (reportID != 0L) {
               JSONArray complianceReportViewFieldsArray = ComplianceReportFieldsUtil.getViewFields(tableIdentifier.getCustomStructureRequest());
               long productId = tableIdentifier.getRequest().getLong("PRODUCT_ID");

               for (int fieldIndex = 0; fieldIndex < complianceReportViewFieldsArray.length(); fieldIndex++) {
                  JSONObject fieldJSON = complianceReportViewFieldsArray.getJSONObject(fieldIndex);
                  Long fieldID = fieldJSON.getLong("FIELD_ID");
                  JSONObject obj = new JSONObject();
                  obj.put("COLUMNNAME", fieldJSON.optString("FIELD_NAME", null));
                  obj.put("FIELD_ID", fieldID);
                  obj.put("CONFIG_ID", fieldID);
                  obj.put("COLUMN_DISPLAY_TYPE", "Fixed");
                  obj.put("COLUMN_TABLENAME", "ComplianceTableData");
                  obj.put("CUSTOMEXPRESSION", new JSONObject().toString());
                  String displayName = fieldJSON.optString("DISPLAY_NAME", null);
                  displayName = rb.getString(displayName);
                  obj.put("DISPLAY_NAME", displayName);
                  Float index = this.getCustomColumnInsertionIndex() + Integer.valueOf(fieldIndex).floatValue();
                  obj.put("INDEX", index);
                  obj.put("ISINDICATOR", 0);
                  obj.put("ISSORTABLE", 0);
                  obj.put("ISHTML", 0);
                  obj.put("IS_PSEUDO", Boolean.FALSE);
                  obj.put("IS_EXPORTABLE", Boolean.FALSE);
                  ComplianceHandler.addAdditionalFieldDetails(productId, obj);
                  arr.put(obj);
               }
            }
         } else if (tableIdentifier.getCustomStructureRequest().has("CRITERIA_COMPONENT_ID")) {
            Long criteriaComponentId = tableIdentifier.getCustomStructureRequest().optLong("CRITERIA_COMPONENT_ID", 0L);
            if (criteriaComponentId != 0L) {
               ComplianceCriteriaHandler.getInstance();
               JSONArray complianceAdditionalCriteriaFieldsArray = ComplianceCriteriaHandler.getCriteriaComponentTableFields(
                  tableIdentifier.getCustomStructureRequest()
               );

               for (int fieldIndex = 0; fieldIndex < complianceAdditionalCriteriaFieldsArray.length(); fieldIndex++) {
                  JSONObject fieldJSON = complianceAdditionalCriteriaFieldsArray.getJSONObject(fieldIndex);
                  Long fieldID = fieldJSON.getLong("CRITERIA_FIELD_ID");
                  JSONObject obj = new JSONObject();
                  obj.put("COLUMNNAME", fieldJSON.optString("FIELD_NAME", null));
                  obj.put("FIELD_ID", fieldID);
                  obj.put("CONFIG_ID", fieldID);
                  obj.put("COLUMN_DISPLAY_TYPE", "Fixed");
                  obj.put("COLUMN_TABLENAME", "ComplianceTableData");
                  obj.put("CUSTOMEXPRESSION", new JSONObject().toString());
                  String displayName = fieldJSON.optString("DISPLAY_NAME", null);
                  displayName = rb.getString(displayName);
                  obj.put("DISPLAY_NAME", displayName);
                  if (fieldJSON.optBoolean("ID_COLUMN", false)) {
                     obj.put("CLASS", "hidden");
                     obj.put("INDEX", "-1");
                  } else {
                     Float index = this.getCustomColumnInsertionIndex() + Integer.valueOf(fieldIndex).floatValue();
                     obj.put("INDEX", index);
                  }

                  obj.put("ISINDICATOR", 0);
                  obj.put("ISSORTABLE", 0);
                  obj.put("IS_PSEUDO", Boolean.FALSE);
                  obj.put("IS_EXPORTABLE", Boolean.FALSE);
                  obj.put("IS_SEARCHABLE", fieldJSON.optBoolean("IS_SEARCHABLE", false));
                  arr.put(obj);
               }
            }
         }

         return arr;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in customizing column definition", (Throwable)var15);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   @Override
   protected JSONArray getAllColumns(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws DataAccessException, BaseStatusCode, JSONException {
      JSONArray complianceReportViewFieldsArray = new JSONArray();
      if (tableIdentifier.getCustomStructureRequest().has("REPORT_ID")) {
         Long reportID = tableIdentifier.getCustomStructureRequest().optLong("REPORT_ID", 0L);
         if (reportID != 0L) {
            complianceReportViewFieldsArray = ComplianceReportFieldsUtil.getAllFields(tableIdentifier.getCustomStructureRequest());
         }
      }

      return complianceReportViewFieldsArray;
   }
}
