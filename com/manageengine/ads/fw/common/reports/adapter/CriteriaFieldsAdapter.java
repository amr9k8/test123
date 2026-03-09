package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class CriteriaFieldsAdapter implements ReportsResponseAdapter {
   @Override
   public JSONObject getModifiedResponse(JSONObject reqJSON, JSONObject resJSON) throws Exception {
      ADSResourceBundle i18n = I18N.getInstance().getBundle();
      Long reportId = reqJSON.getLong("REPORT_ID");
      JSONArray availableFields = new JSONArray();
      List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> allFields = FieldsUtil.getTableFields(reportId);
      DataObject adsFieldValueOptionsDO = LogtypeFieldUtil.getFieldTypeDataobject();

      for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> fieldValue : allFields) {
         ReportsFieldInfo fieldInfo = fieldValue.getKey();
         if (fieldInfo.isClickable() && fieldInfo.isFilterable() && !fieldInfo.isHidden()) {
            JSONObject field = new JSONObject();
            field.put("id", fieldInfo.getFieldKey());
            field.put("value", fieldInfo.getFieldKey());
            field.put("title", i18n.getString(fieldInfo.getDisplayName()));
            field.put("type", fieldInfo.getFieldTypeClientID());
            field.put("runTimeType", fieldInfo.getRunTimeTypeClientID());
            field.put("valueOptions", ReportsUtil.getFieldValue(fieldInfo.getFieldKey(), adsFieldValueOptionsDO));
            availableFields.put(field);
         }
      }

      resJSON.put("AVAILABLE_FIELDS", availableFields);
      return resJSON;
   }

   @Override
   public JSONObject getModifiedResponse(JSONObject reqJSON, DataObject dataObject, JSONObject resJSON) throws Exception {
      return null;
   }
}
