package com.manageengine.ads.fw.common.compliance.reporter.handler;

import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import java.io.OutputStream;
import java.util.ArrayList;
import org.json.JSONObject;

public interface ComplianceDataHandler {
   JSONObject getComplianceData(JSONObject var1);

   JSONObject getExportData(JSONObject var1, OutputStream var2);

   void auditComplianceChange(ArrayList<String> var1, ComplianceUtils.AuditActionType var2);

   void auditComplianceScheduleChange(ArrayList<String> var1, ComplianceUtils.AuditActionType var2);
}
