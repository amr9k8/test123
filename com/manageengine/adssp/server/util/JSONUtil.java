package com.manageengine.adssp.server.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class JSONUtil extends com.manageengine.ads.fw.common.util.JSONUtil {
   public static JSONObject filterKeysFromJsonObject(JSONObject jsonObject, String[] keys) {
      JSONObject filteredJsonObject = new JSONObject();

      for (String key : keys) {
         Object value = jsonObject.get(key);
         filteredJsonObject.put(key, value);
      }

      return filteredJsonObject;
   }

   public static JSONObject filterKeysFromProperties(Properties properties, String[] keys) {
      JSONObject filteredJsonObject = new JSONObject();

      for (String key : keys) {
         Object value = properties.get(key);
         filteredJsonObject.put(key, value);
      }

      return filteredJsonObject;
   }

   public static JSONObject shallowMerge(JSONObject o1, JSONObject o2) {
      JSONObject result = new JSONObject();
      o1 = new JSONObject(o1.toMap());
      o2 = new JSONObject(o2.toMap());
      Iterator<String> iterator1 = o1.keys();

      while (iterator1.hasNext()) {
         String key = iterator1.next();
         result.put(key, o1.get(key));
      }

      Iterator<String> iterator2 = o2.keys();

      while (iterator2.hasNext()) {
         String key = iterator2.next();
         result.put(key, o2.get(key));
      }

      return result;
   }

   public static ArrayList getArrayListFromJSONKeys(JSONArray jsonArr, String key) {
      ArrayList list = new ArrayList();
      if (!jsonArr.isEmpty()) {
         for (int i = 0; i < jsonArr.length(); i++) {
            JSONObject jsonObj = (JSONObject)jsonArr.get(i);
            list.add(jsonObj.get(key).toString());
         }
      }

      return list;
   }
}
