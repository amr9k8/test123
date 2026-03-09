package com.manageengine.ads.fw.common.technicianaudit.adapter;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface TechnicianAuditAdapter {
   void indexAuditLog(HttpServletRequest var1, JSONObject var2);

   ExportDataList getExportDataList(JSONObject var1) throws Exception;

   boolean handlePreAudit();

   void handlePostAudit();

   void loadAdditionalConfig(JSONObject var1);
}
