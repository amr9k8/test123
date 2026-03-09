package com.manageengine.ads.fw.common.reports.util;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.reports.adapter.CustomReportsAdapter;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CustomReportDefaults {
   private static String[] defaultTableFields;
   private static final Logger LOGGER = Logger.getLogger(CustomReportDefaults.class.getName());

   public static void setDefaultADSTableFields(DataObject dObj, Object reportId) throws DataAccessException {
      HashMap<String, Long> fieldNameVsIdMap = new HashMap<>();
      if (defaultTableFields.length > 0) {
         fieldNameVsIdMap = ReportsUtil.getFieldIds(defaultTableFields);
      }

      for (int i = 0; i < defaultTableFields.length; i++) {
         Row row = new Row("FwReportsVsADSFields");
         row.set("REPORT_ID", reportId);
         row.set("FIELD_ID", fieldNameVsIdMap.get(defaultTableFields[i]));
         row.set("DISPLAY_NAME", defaultTableFields[i]);
         row.set("PRIORITY", i + 1);
         dObj.addRow(row);
      }
   }

   public static void setDefaultView(DataObject dObj, Object reportId, long userId) throws Exception {
      CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
      if (customReportsAdapter != null) {
         customReportsAdapter.setDefaultView(dObj, reportId, userId);
      }
   }

   static {
      try {
         defaultTableFields = ReportsUtil.getPropertyValue("DEFAULT_TABLE_FIELDS", "").toString().split(",");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while getting default table fields", (Throwable)var1);
      }
   }
}
