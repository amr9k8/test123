package com.manageengine.ads.fw.common.layout;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface ComponentDataProvider {
   boolean isDataAvailable();

   JSONObject getDataModel(HttpServletRequest var1, JSONObject var2);
}
