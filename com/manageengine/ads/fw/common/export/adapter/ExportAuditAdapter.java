package com.manageengine.ads.fw.common.export.adapter;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import org.json.JSONObject;

public interface ExportAuditAdapter {
   JSONObject preAuditExportOperation(ClientRequestHandler var1, String var2);

   void postAuditExportOperation(ClientRequestHandler var1, String var2, boolean var3, JSONObject var4);
}
