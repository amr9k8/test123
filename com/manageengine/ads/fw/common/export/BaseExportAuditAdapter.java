package com.manageengine.ads.fw.common.export;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportAuditAdapter;
import org.json.JSONObject;

public class BaseExportAuditAdapter implements ExportAuditAdapter {
   @Override
   public JSONObject preAuditExportOperation(ClientRequestHandler request, String operation) {
      return null;
   }

   @Override
   public void postAuditExportOperation(ClientRequestHandler request, String operation, boolean status, JSONObject auditParams) {
   }
}
