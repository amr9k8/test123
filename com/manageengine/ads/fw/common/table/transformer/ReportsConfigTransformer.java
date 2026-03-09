package com.manageengine.ads.fw.common.table.transformer;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.table.converter.ConversionConstants;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsConfigTransformer {
   public Object getCheckedName(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Column[] defaultArgs = (Column[])additionalArgs.get(ConversionConstants.DEFAULT_ARGS);
      return ReportsUtil.getReportsViewName((String)row.get(defaultArgs[0]), (String)row.get(defaultArgs[1]), (Boolean)row.get(defaultArgs[2]));
   }

   public Object getViewsFields(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) throws Exception {
      Long viewTabId = (Long)row.get(Column.getColumn("FwReportsViews", "VIEW_ID"));
      List<SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo>> fields = FieldsUtil.getRowFields(viewTabId);
      Locale locale = (Locale)additionalArgs.get("conversionLocale");
      JSONArray fieldsList = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle(locale);

      for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> reportsFieldInfo : fields) {
         JSONObject field = new JSONObject();
         ReportsFieldInfo fieldInfo = reportsFieldInfo.getKey();
         field.put("ID", fieldInfo.getFieldId());
         field.put("KEY", rb.getString(fieldInfo.getDisplayName()));
         field.put("NAME", fieldInfo.getFieldKey());
         fieldsList.put(field);
      }

      return fieldsList;
   }
}
