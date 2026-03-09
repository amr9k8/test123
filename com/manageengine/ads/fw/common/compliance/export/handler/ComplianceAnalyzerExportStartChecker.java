package com.manageengine.ads.fw.common.compliance.export.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.export.adapter.ExportStartChecker;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import org.json.JSONObject;

public class ComplianceAnalyzerExportStartChecker implements ExportStartChecker {
   int statusCode = 0;
   String statusMessage;

   @Override
   public boolean canStartExport(JSONObject exportDetails) throws Exception {
      if (exportDetails.optBoolean("IS_SCHEDULED")) {
         return true;
      } else {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         Long policyId = exportDetails.getLong("POLICY_ID");
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_NAME"));
         selectQuery.addJoin(new Join("ADSLayout", "CompliancePolicy", new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "POLICY_ID"));
         selectQuery.addSelectColumn(Column.getColumn("CompliancePolicy", "LAYOUT_ID"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject.containsTable("ADSLayout")) {
            String layoutName = resourceBundle.getString((String)dataObject.getFirstValue("ADSLayout", "LAYOUT_NAME"));
            exportDetails.put("EXPORT_NAME", layoutName);
            return true;
         } else {
            this.statusCode = 7427;
            this.statusMessage = BaseStatusCode.getBaseStatusCode(7427).getMessage();
            return false;
         }
      }
   }

   @Override
   public int getStatusCode() throws Exception {
      return this.statusCode;
   }

   @Override
   public String getstatusMsg() {
      return this.statusMessage;
   }
}
