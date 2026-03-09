package com.manageengine.ads.fw.iamapps.interfaces;

import org.json.JSONArray;
import org.json.JSONObject;

public interface AttributesInterface {
   JSONObject getAttributeDetails(String var1, String var2);

   JSONObject getAttributeDetails(Long var1);

   JSONArray getAttributes();

   JSONArray getAttributes(String var1);

   JSONArray getCustomAttributes();

   JSONArray getCustomAttributes(String var1);

   Long addCustomAttribute(JSONObject var1);

   void deleteCustomAttribute(Long var1) throws Exception;

   void updateCustomAttribute(JSONObject var1) throws Exception;

   JSONObject getAttributeDetails(Long[] var1);
}
