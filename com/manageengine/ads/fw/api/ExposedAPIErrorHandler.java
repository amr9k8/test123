package com.manageengine.ads.fw.api;

import org.json.JSONObject;

public interface ExposedAPIErrorHandler {
   JSONObject getErrorResponse(String var1);

   JSONObject getErrorResponse(String var1, String var2);
}
