package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.Field;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class AddRemoveFieldsAdapter implements ReportsResponseAdapter {
   @Override
   public JSONObject getModifiedResponse(JSONObject reqJSON, JSONObject resJSON) throws Exception {
      ADSResourceBundle i18n = I18N.getInstance().getBundle();
      Long reportId = reqJSON.getLong("REPORT_ID");
      DataObject dObj = DBHandler.getPersistence().get("FwReports", new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      boolean isPredefined = (Boolean)dObj.getFirstValue("FwReports", "IS_PREDEFINED");
      JSONArray availableFields = new JSONArray();
      JSONArray selectedFields = new JSONArray();
      if (isPredefined) {
         for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> fieldValue : FieldsUtil.getTableFields(reportId)) {
            ReportsFieldInfo fieldInfo = fieldValue.getKey();
            if (!fieldInfo.isHidden()) {
               JSONObject field = new JSONObject();
               field.put("id", fieldInfo.getFieldId());
               field.put("field", fieldInfo.getFieldKey());
               field.put("title", i18n.getString(fieldInfo.getDisplayName()));
               availableFields.put(field);
               if (fieldInfo.isEnabled()) {
                  selectedFields.put(field);
               }
            }
         }
      } else {
         Long selectedLogTypeID = reqJSON.optLong("FIELD_TYPE_ID");
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSLogTypes"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(new Join("ADSLogTypes", "ADSLogTypeVsFields", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
         query.addJoin(new Join("ADSLogTypeVsFields", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSLogTypes", "PRIORITY"), true));
         dObj = DBHandler.getPersistence().get(query);
         JSONArray logTypes = new JSONArray();
         Iterator<?> it = dObj.getRows("ADSLogTypes");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject logType = new JSONObject();
            logType.put("id", row.get("LOGTYPE_ID"));
            logType.put("title", i18n.getString((String)row.get("NAME")));
            logTypes.put(logType);
         }

         resJSON.put("FIELDTYPES", logTypes);
         selectedLogTypeID = selectedLogTypeID != 0L ? selectedLogTypeID : Long.parseLong(dObj.getFirstRow("ADSLogTypes").get("LOGTYPE_ID").toString());
         Row selectedLogTypeRow = dObj.getRow(
            "ADSLogTypes", selectedLogTypeID == null ? null : new Criteria(Column.getColumn("ADSLogTypes", "LOGTYPE_ID"), selectedLogTypeID, 0)
         );
         resJSON.put("SELECTED_FIELD_TYPE", selectedLogTypeRow.get("NAME"));
         List<String> metaFields = Arrays.asList(ReportsUtil.getPropertyValue("META_FIELDS", "").toString().split(","));
         dObj = dObj.getDataObject(Arrays.asList("ADSLogTypes", "ADSLogTypeVsFields", "ADSFields"), selectedLogTypeRow);
         it = dObj.getRows("ADSFields");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            Field adsField = new Field(row);
            String fieldName = adsField.getName();
            if (!metaFields.contains(fieldName)) {
               JSONObject field = new JSONObject();
               field.put("id", adsField.getFieldId());
               field.put("field", fieldName);
               String title;
               if (adsField.isPredefinedField()) {
                  title = i18n.getString(fieldName);
               } else {
                  title = adsField.getDisplayName();
               }

               field.put("title", title);
               field.put("FIELD_ID", adsField.getFieldId());
               field.put("DISPLAY_NAME", adsField.getName());
               availableFields.put(field);
            }
         }

         for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> fieldValuex : FieldsUtil.getTableFields(reportId)) {
            ReportsFieldInfo fieldInfo = fieldValuex.getKey();
            if (fieldInfo.isEnabled()) {
               JSONObject field = new JSONObject();
               field.put("id", fieldInfo.getFieldId());
               field.put("field", fieldInfo.getFieldKey());
               field.put("title", i18n.getString(fieldInfo.getDisplayName()));
               field.put("FIELD_ID", fieldInfo.getFieldId());
               field.put("DISPLAY_NAME", fieldInfo.getDisplayName());
               selectedFields.put(field);
            }
         }
      }

      resJSON.put("AVAILABLE_FIELDS", availableFields);
      resJSON.put("SELECTED_FIELDS", selectedFields);
      return resJSON;
   }

   @Override
   public JSONObject getModifiedResponse(JSONObject reqJSON, DataObject dataObject, JSONObject resJSON) throws Exception {
      return null;
   }
}
