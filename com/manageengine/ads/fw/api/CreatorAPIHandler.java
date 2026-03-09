package com.manageengine.ads.fw.api;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CreatorAPIHandler {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject addData(String moduleName, String formName, JSONObject params) {
      try {
         CreatorV2API creatorV2API = new CreatorV2API(moduleName);
         return creatorV2API.addRecord(formName, params);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in CreatorAPIHandler.addData():" + var5.getMessage());
         return null;
      }
   }

   public static JSONArray getAllData(String moduleName, String viewName, String criteria) {
      try {
         CreatorV2API creatorV2API = new CreatorV2API(moduleName);
         JSONObject result = creatorV2API.viewRecords(viewName, criteria);
         if (result.optInt("RESPONSE_CODE", 0) == 200 && result.optString("RESPONSE_STR", null) != null) {
            JSONObject responseJSON = new JSONObject(result.optString("RESPONSE_STR", null));
            if (responseJSON.has("data")) {
               return responseJSON.getJSONArray("data");
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in CreatorAPIHandler.getAllData():" + var6.getMessage());
      }

      return null;
   }

   public static void updateData(String moduleName, String viewName, JSONObject params, String criteria) {
      try {
         CreatorV2API creatorV2API = new CreatorV2API(moduleName);
         creatorV2API.updateRecord(viewName, params, criteria);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in CreatorAPIHandler.updateData():" + var5.getMessage());
      }
   }
}
