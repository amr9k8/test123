package com.manageengine.ads.fw.common.layout;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class DefaultComponentDataProvider implements ComponentDataProvider {
   @Override
   public boolean isDataAvailable() {
      return true;
   }

   @Override
   public JSONObject getDataModel(HttpServletRequest request, JSONObject params) {
      return new JSONObject();
   }
}
