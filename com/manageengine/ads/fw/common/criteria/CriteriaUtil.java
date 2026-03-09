package com.manageengine.ads.fw.common.criteria;

import java.util.Collection;
import org.json.JSONArray;
import org.json.JSONObject;

public class CriteriaUtil {
   public static void extractFieldsFromCriteria(Collection<String> fields, JSONObject criteria) {
      if (criteria.has("isArr")) {
         if (criteria.getBoolean("isArr")) {
            JSONArray jsonArray = criteria.getJSONArray("crit");

            for (int i = 0; i < jsonArray.length(); i++) {
               extractFieldsFromCriteria(fields, jsonArray.getJSONObject(i));
            }
         } else {
            fields.add((String)criteria.get("key"));
         }
      }
   }
}
