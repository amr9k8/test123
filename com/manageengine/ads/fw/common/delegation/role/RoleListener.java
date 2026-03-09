package com.manageengine.ads.fw.common.delegation.role;

import org.json.JSONObject;

public interface RoleListener {
   boolean preInvokeForCreate(JSONObject var1) throws Exception;

   void postInvokeForCreate(JSONObject var1);

   boolean preInvokeForModify(JSONObject var1) throws Exception;

   void postInvokeForModify(JSONObject var1);

   boolean preInvokeForDelete(JSONObject var1) throws Exception;

   void postInvokeForDelete(JSONObject var1);

   boolean preInvokeForCopy(JSONObject var1) throws Exception;

   void postInvokeForCopy(JSONObject var1);
}
