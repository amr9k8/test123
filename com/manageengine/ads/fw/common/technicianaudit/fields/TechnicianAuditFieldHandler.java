package com.manageengine.ads.fw.common.technicianaudit.fields;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TechnicianAuditFieldHandler {
   public static final String ALL_FIELDS = "username,time,module,operation,action,status,oldvalue,newvalue,message";
   public static final String DEFAULT_SELECTED_FIELDS = "username,time,module,operation,action,status";

   private static void initFields(Long userId, DataObject dataObject) throws DataAccessException {
      String auditFields = ObjectFactory.getServiceProperty("ads.technician_audit.default_fields", "username,time,module,operation,action,status");
      Row row = new Row("ADSTechnicianAuditUserVsFields");
      row.set("USER_ID", userId);
      row.set("SELECTED_FIELDS", auditFields);
      dataObject.addRow(row);
      DBHandler.getPersistenceObject().update(dataObject);
   }

   public static JSONObject getFields(Long userId) throws Exception {
      JSONObject fields = new JSONObject();
      JSONArray availableFields = new JSONArray();
      JSONArray selectedFields = new JSONArray();
      String[] availableFieldsArr = getAvailableFields();
      String[] selectedFieldsArr = getSelectedFields(userId);
      List<String> availableFieldsList = Arrays.asList(availableFieldsArr);
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();

      for (int index = 0; index < availableFieldsArr.length; index++) {
         JSONObject field = new JSONObject();
         String fieldName = availableFieldsArr[index];
         field.put("id", index);
         field.put("field", fieldName);
         field.put("title", resourceBundle.handleGetObject(fieldName.toUpperCase()).toString());
         availableFields.put(field);
      }

      for (int index = 0; index < selectedFieldsArr.length; index++) {
         JSONObject field = new JSONObject();
         String fieldName = selectedFieldsArr[index];
         field.put("id", availableFieldsList.indexOf(fieldName));
         field.put("field", fieldName);
         field.put("title", resourceBundle.handleGetObject(fieldName.toUpperCase()).toString());
         selectedFields.put(field);
      }

      fields.put("AVAILABLE_FIELDS", availableFields);
      fields.put("SELECTED_FIELDS", selectedFields);
      return fields;
   }

   public static void setFields(Long userId, JSONArray fields) throws DataAccessException, JSONException, BaseStatusCode {
      if (fields != null) {
         StringBuilder selectedFields = new StringBuilder();
         int length = fields.length();

         for (int index = 0; index < length - 1; index++) {
            String fieldName = fields.getJSONObject(index).getString("field");
            selectedFields.append(fieldName).append(",");
         }

         if (length > 0) {
            String fieldName = fields.getJSONObject(length - 1).getString("field");
            selectedFields.append(fieldName);
         }

         UpdateQuery updateQuery = new UpdateQueryImpl("ADSTechnicianAuditUserVsFields");
         updateQuery.setCriteria(new Criteria(Column.getColumn("ADSTechnicianAuditUserVsFields", "USER_ID"), userId, 0));
         updateQuery.setUpdateColumn("SELECTED_FIELDS", selectedFields.toString());
         DBHandler.getPersistenceObject().update(updateQuery);
         ClientTableStructureHandler.removeTableStructureFromCache("ADSTechnicianAuditTable");
      }
   }

   public static String[] getAvailableFields() {
      return ObjectFactory.getServiceProperty("ads.technician_audit.all_fields", "username,time,module,operation,action,status,oldvalue,newvalue,message")
         .split(",");
   }

   public static String[] getSelectedFields(Long userId) throws DataAccessException {
      DataObject dataObject = getUserVsFieldsDO(userId);
      if (dataObject.isEmpty()) {
         initFields(userId, dataObject);
      }

      Row row = dataObject.getRow("ADSTechnicianAuditUserVsFields");
      return ((String)row.get("SELECTED_FIELDS")).split(",");
   }

   private static DataObject getUserVsFieldsDO(Long userId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianAuditUserVsFields", "USER_ID"), userId, 0);
      return DBHandler.getPersistenceObject().get("ADSTechnicianAuditUserVsFields", criteria);
   }
}
