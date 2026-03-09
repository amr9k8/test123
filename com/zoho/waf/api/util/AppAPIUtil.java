package com.zoho.waf.api.util;

import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.util.format.FormatFactory;
import org.json.JSONArray;
import org.json.JSONObject;

public final class AppAPIUtil {
   public static JSONArray toJSONArray(WAFAppAPIConfiguration apiConfiguration) {
      JSONArray appAPIArray = new JSONArray();

      for (WAFAppAPIConfiguration config : apiConfiguration.getProtocolConfiguration().values()) {
         for (WAFAppAPI appAPI : config.getConfigurations()) {
            JSONObject appAPIObj = (JSONObject)appAPI.getData(FormatFactory.JSON).getOriginal();
            appAPIArray.put(appAPIObj);
         }
      }

      return appAPIArray;
   }
}
