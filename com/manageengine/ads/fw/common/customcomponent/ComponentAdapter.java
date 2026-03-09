package com.manageengine.ads.fw.common.customcomponent;

import org.json.JSONObject;

public interface ComponentAdapter {
   void modifyQuery(JSONObject var1, Object var2) throws Exception;

   void getComponentData(JSONObject var1) throws Exception;
}
