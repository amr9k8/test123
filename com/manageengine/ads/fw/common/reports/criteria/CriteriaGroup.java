package com.manageengine.ads.fw.common.reports.criteria;

import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CriteriaGroup {
   ArrayList<CriteriaRow> criteriaList = new ArrayList<>();
   private int logic = 111;

   public CriteriaGroup(int logic) {
      this.logic = logic;
   }

   public void addCriteriaRow(CriteriaRow row) {
      this.criteriaList.add(row);
   }

   public CriteriaRow getLastCriteriaRow() {
      return this.criteriaList.get(this.criteriaList.size() - 1);
   }

   public void removeLastCriteriaRow() {
      this.criteriaList.remove(this.criteriaList.size() - 1);
   }

   public JSONObject getJSON() throws JSONException {
      JSONObject result = new JSONObject();
      result.put("isArr", Boolean.TRUE);
      JSONArray rows = new JSONArray();

      for (int i = 0; i < this.criteriaList.size(); i++) {
         CriteriaRow eachGroup = this.criteriaList.get(i);
         rows.put(eachGroup.getJSON());
      }

      result.put("crit", rows);
      result.put("logic", this.logic);
      return result;
   }

   public static CriteriaGroup populate(JSONObject group) throws JSONException {
      CriteriaGroup cg = null;
      if (group.length() == 0) {
         return null;
      } else {
         if (group.has("logic")) {
            int criteriaLogic = group.getInt("logic");
            cg = new CriteriaGroup(criteriaLogic);
            JSONArray rows = group.getJSONArray("crit");

            for (int i = 0; i < rows.length(); i++) {
               JSONObject eachGRow = rows.getJSONObject(i);
               cg.addCriteriaRow(CriteriaRow.populate(eachGRow));
            }
         } else {
            cg = new CriteriaGroup(111);
            cg.addCriteriaRow(CriteriaRow.populate(group));
         }

         return cg;
      }
   }

   public boolean isEmpty() {
      return this.criteriaList.isEmpty();
   }
}
