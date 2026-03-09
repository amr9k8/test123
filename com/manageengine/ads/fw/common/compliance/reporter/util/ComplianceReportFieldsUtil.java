package com.manageengine.ads.fw.common.compliance.reporter.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceReportFieldsUtil {
   private static final Logger LOGGER = Logger.getLogger(ComplianceReportFieldsUtil.class.getName());

   public static boolean saveViewFields(JSONObject fieldsJSON, Locale locale) {
      boolean status = false;
      TableUniqueIdentifier tableUniqueIdentifier = new TableUniqueIdentifier(fieldsJSON, locale);
      if (fieldsJSON.has("REPORT_ID") && tableUniqueIdentifier != null) {
         Long reportID = fieldsJSON.optLong("REPORT_ID");
         if (reportID != 0L && fieldsJSON.has("VISIBLE")) {
            try {
               JSONArray fieldsJSONArray = fieldsJSON.getJSONArray("VISIBLE");
               if (fieldsJSONArray.length() > 0) {
                  Criteria fieldCriteria = new Criteria(Column.getColumn("ComplianceReportVsFields", "REPORT_ID"), reportID, 0);
                  Long[] fieldsArray = new Long[fieldsJSONArray.length()];
                  DataObject fieldsDO = ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence().get("ComplianceReportVsFields", fieldCriteria);

                  for (int i = 0; i < fieldsJSONArray.length(); i++) {
                     Long fieldID = fieldsJSONArray.getLong(i);
                     Integer order = i + 1;
                     fieldsArray[i] = fieldID;
                     Row fieldRow = fieldsDO.getRow(
                        "ComplianceReportVsFields", new Criteria(Column.getColumn("ComplianceReportVsFields", "MAP_ID"), fieldID, 0)
                     );
                     if (fieldRow != null) {
                        fieldRow.set("IS_VIEW_FIELD", true);
                        fieldRow.set("ORDER", order);
                        fieldsDO.updateRow(fieldRow);
                     }
                  }

                  Iterator iterator = fieldsDO.getRows(
                     "ComplianceReportVsFields", new Criteria(Column.getColumn("ComplianceReportVsFields", "MAP_ID"), fieldsArray, 9)
                  );

                  while (iterator.hasNext()) {
                     Row fieldRow = (Row)iterator.next();
                     if (fieldRow != null) {
                        fieldRow.set("IS_VIEW_FIELD", false);
                        fieldRow.set("ORDER", 100);
                        fieldsDO.updateRow(fieldRow);
                     }
                  }

                  ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence().update(fieldsDO);
                  ClientTableStructureHandler.removeTableStructureFromCache(tableUniqueIdentifier);
                  status = true;
               }
            } catch (Exception var13) {
               LOGGER.log(Level.SEVERE, "Exception in saving View Fields", (Throwable)var13);
            }
         }
      }

      return status;
   }

   public static JSONArray getViewFields(JSONObject reqJSON) {
      return getFields(reqJSON, true);
   }

   public static JSONArray getAllFields(JSONObject reqJSON) {
      return getFields(reqJSON, false);
   }

   public static JSONArray getViewFieldsArray(JSONObject reqJSON) {
      JSONArray viewFields = getViewFields(reqJSON);
      JSONArray viewFieldsArray = new JSONArray();

      try {
         for (int i = 0; i < viewFields.length(); i++) {
            JSONObject viewFieldObject = viewFields.getJSONObject(i);
            viewFieldsArray.put(viewFieldObject.getString("FIELD_NAME"));
         }
      } catch (JSONException var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getViewFieldsArray, ", (Throwable)var5);
      }

      return viewFieldsArray;
   }

   public static JSONArray getFields(JSONObject reqJSON, boolean getViewField) {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(I18NUtil.getDefaultLocale());
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", rb);
      }

      JSONArray allFieldJSON = new JSONArray();
      if (reqJSON.has("REPORT_ID")) {
         Long reportID = reqJSON.optLong("REPORT_ID");
         if (reportID != 0L) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
            selectQuery.addJoin(new Join("ADSFields", "ComplianceReportVsFields", new String[]{"FIELD_ID"}, new String[]{"ADSFIELD_ID"}, 2));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            Criteria viewFieldCriteria = new Criteria(Column.getColumn("ComplianceReportVsFields", "REPORT_ID"), reportID, 0);
            if (getViewField) {
               viewFieldCriteria = viewFieldCriteria.and(new Criteria(Column.getColumn("ComplianceReportVsFields", "IS_VIEW_FIELD"), true, 0));
            }

            selectQuery.setCriteria(viewFieldCriteria);
            selectQuery.addSortColumn(new SortColumn(Column.getColumn("ComplianceReportVsFields", "ORDER"), true));
            DataObject reportFieldDO = null;

            try {
               reportFieldDO = ObjectFactory.getInstance().getDBAdapter().getCachedReadPersistence().get(selectQuery);
               if (reportFieldDO != null && reportFieldDO.containsTable("ComplianceReportVsFields")) {
                  Iterator reportFieldRows = reportFieldDO.getRows("ComplianceReportVsFields");

                  while (reportFieldRows.hasNext()) {
                     Row reportFieldRow = (Row)reportFieldRows.next();
                     Long fieldId = (Long)reportFieldRow.get("ADSFIELD_ID");
                     Row adsLogFieldRows = reportFieldDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0));
                     String fieldName = (String)adsLogFieldRows.get("NAME");
                     String displayName = (String)reportFieldRow.get("DISPLAY_NAME");
                     displayName = rb != null ? rb.getString(displayName) : displayName;
                     JSONObject reportFieldJSONRow = new JSONObject();
                     reportFieldJSONRow.put("FIELD_ID", (Long)reportFieldRow.get("MAP_ID"));
                     reportFieldJSONRow.put("FIELD_NAME", fieldName);
                     reportFieldJSONRow.put("REPORT_ID", String.valueOf(reportFieldRow.get("REPORT_ID")));
                     reportFieldJSONRow.put("DISPLAY_NAME", displayName);
                     boolean isViewField = (Boolean)reportFieldRow.get("IS_VIEW_FIELD");
                     reportFieldJSONRow.put("IS_VIEW_FIELD", isViewField);
                     allFieldJSON.put(reportFieldJSONRow);
                  }
               }
            } catch (Exception var17) {
               LOGGER.log(Level.SEVERE, "Exception in getting compliance Fields", (Throwable)var17);
            }
         }
      }

      return allFieldJSON;
   }
}
