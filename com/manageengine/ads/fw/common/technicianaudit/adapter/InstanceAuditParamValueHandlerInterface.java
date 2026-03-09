package com.manageengine.ads.fw.common.technicianaudit.adapter;

import org.json.JSONObject;

public interface InstanceAuditParamValueHandlerInterface {
   Object getOldValues(Object var1) throws Exception;

   Object getNewValues(Object var1) throws Exception;

   void loadInstanceData(JSONObject var1) throws Exception;
}
