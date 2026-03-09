package com.manageengine.ads.fw.common.technicianaudit.export;

import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.technicianaudit.TechnicianAuditHandler;
import com.manageengine.ads.fw.common.technicianaudit.fields.TechnicianAuditFieldHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

public class TechnicianAuditExportData extends ExportData {
   private static final String TECHNICIAN_AUDIT_LOGS = "technician_audit.export.subtitle";
   private List<ExportItem> exportItems;

   @Override
   public List<ExportItem> getExportItems() throws Exception {
      if (this.exportItems == null) {
         JSONObject exportDetails = ObjectFactory.getInstance().getExportAdapter().getExportParams(this.getExportId());
         this.exportItems = new ArrayList<>();
         this.exportItems.add(this.getTableDataExportItem(1, exportDetails));
      }

      return this.exportItems;
   }

   private ExportItem getTableDataExportItem(int id, JSONObject exportDetails) throws Exception {
      ExportDataList technicianAuditDataList = TechnicianAuditHandler.getExportDataList(exportDetails);
      DataSource dataSource = (DataSource)ObjectFactory.getInstance().getImpl("EXPORT_DATA_SOURCE_IMPL_CLASS", true);
      dataSource.init(id, this.getExportId(), technicianAuditDataList);
      String[] selectedFields = TechnicianAuditFieldHandler.getSelectedFields(UserHandler.getUserId());
      JSONObject headers = new JSONObject();

      for (int i = 0; i < selectedFields.length; i++) {
         headers.put(i + 1 + "", selectedFields[i]);
      }

      ExportItem exportItem = new ExportItem();
      exportItem.setDataSource(dataSource);
      exportItem.setTitle(I18N.getInstance().getBundle().handleGetObject("technician_audit.export.subtitle").toString());
      exportItem.setType("ITEM_TABLE");
      exportItem.setParams(new JSONObject().put("headers", headers));
      return exportItem;
   }
}
