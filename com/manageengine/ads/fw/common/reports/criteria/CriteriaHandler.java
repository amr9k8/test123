package com.manageengine.ads.fw.common.reports.criteria;

import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CriteriaHandler {
   ArrayList<CriteriaGroup> groupList = new ArrayList<>();
   private static final Logger LOGGER = Logger.getLogger(CriteriaHandler.class.getName());

   public void addCriteriaGroup(CriteriaGroup group) {
      this.groupList.add(group);
   }

   public CriteriaGroup getLastCriteriaGroup() {
      return this.groupList.get(this.groupList.size() - 1);
   }

   public JSONObject getJSON() throws JSONException {
      JSONObject result = new JSONObject();
      result.put("isArr", Boolean.TRUE);
      JSONArray groups = new JSONArray();

      for (int i = 0; i < this.groupList.size(); i++) {
         CriteriaGroup eachGroup = this.groupList.get(i);
         groups.put(eachGroup.getJSON());
      }

      result.put("crit", groups);
      result.put("logic", 111);
      return result;
   }

   private static void populate(CriteriaHandler ch, JSONObject criteria) throws JSONException {
      JSONArray groups = criteria.optJSONArray("crit");

      for (int i = 0; i < groups.length(); i++) {
         JSONObject eachGroup = groups.getJSONObject(i);
         CriteriaGroup cg = CriteriaGroup.populate(eachGroup);
         if (cg != null) {
            ch.addCriteriaGroup(cg);
         }
      }
   }

   public static CriteriaHandler populate(JSONObject criteria) throws JSONException {
      CriteriaHandler ch = new CriteriaHandler();

      try {
         populate(ch, criteria);
      } catch (Exception var5) {
         try {
            criteria = criteria.getJSONArray("crit").getJSONObject(0);
            populate(ch, criteria);
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception occurred while parsing criteria :: " + criteria.toString(), (Throwable)var4);
            return ch;
         }
      }

      return ch;
   }

   public boolean isEmpty() {
      return this.groupList.isEmpty();
   }
}
