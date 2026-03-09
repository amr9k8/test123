package com.manageengine.ads.fw.common.delegation;

import org.json.JSONObject;

public interface TechnicianListener {
   boolean preInvokeForAdd(JSONObject var1) throws Exception;

   boolean preInvokeForModify(JSONObject var1) throws Exception;

   boolean preInvokeForDelete(JSONObject var1) throws Exception;

   void postInvokeForAdd(JSONObject var1);

   void postInvokeForModify(JSONObject var1);

   void postInvokeForDelete(JSONObject var1);
}
