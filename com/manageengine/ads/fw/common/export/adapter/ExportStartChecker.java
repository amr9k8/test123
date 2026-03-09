package com.manageengine.ads.fw.common.export.adapter;

import org.json.JSONObject;

public interface ExportStartChecker {
   boolean canStartExport(JSONObject var1) throws Exception;

   int getStatusCode() throws Exception;

   String getstatusMsg();
}
