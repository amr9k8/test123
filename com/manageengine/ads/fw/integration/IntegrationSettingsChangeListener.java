package com.manageengine.ads.fw.integration;

import org.json.JSONObject;

public interface IntegrationSettingsChangeListener {
   boolean preRemove(JSONObject var1) throws Exception;

   void postRemove(JSONObject var1);

   boolean preUpdate(JSONObject var1) throws Exception;

   void postUpdate(JSONObject var1);
}
