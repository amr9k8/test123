package com.manageengine.ads.fw.common.threat.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ThreatSourceData extends JSONObject {
   public int getReputation() throws JSONException {
      return this.getInt("r");
   }

   public void setReputation(int reputation) throws JSONException {
      this.put("r", reputation);
   }

   public JSONArray getCategories() throws JSONException {
      return this.getJSONArray("c");
   }

   public void setCategories(JSONArray categories) throws JSONException {
      this.put("c", categories);
   }

   public ThreatSourceData(int reputation, JSONArray categories) throws JSONException {
      this.put("r", reputation);
      this.put("c", categories);
   }

   public ThreatSourceData() {
   }

   public ThreatSourceData(String source) throws JSONException {
      super(source);
   }
}
