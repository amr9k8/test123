package com.manageengine.ads.fw.common.workinghours;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.workinghours.util.AdvancedWorkingHourUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AdvancedWorkingHourHandler {
   protected static final Logger LOGGER = Logger.getLogger(AdvancedWorkingHourHandler.class.getName());

   public void addWorkingHours(JSONObject requestJson) throws Exception {
      if (AdvancedWorkingHourUtil.getIsMultipleAllowed()) {
         AdvancedWorkingHour.AdvancedWorkingHourBuilder workingHoursBuilder = getWorkingHourBuilder(requestJson);
         AdvancedWorkingHour advancedWorkingHour = workingHoursBuilder.build();
         this.addWorkingHours(advancedWorkingHour);
      } else {
         LOGGER.log(Level.INFO, "Single Working Hours Product cannot add working hours but only update");
         throw BaseStatusCode.getBaseStatusCode(7431);
      }
   }

   private void addWorkingHours(AdvancedWorkingHour advancedWorkingHour) throws Exception {
      JSONObject newRow = new JSONObject();
      newRow.put("WORKING_HOURS", advancedWorkingHour.workingHours.toString());
      newRow.put("WORKING_DAYS", advancedWorkingHour.workingDays.toString());
      newRow.put("IS_ENABLED", advancedWorkingHour.isEnabled);
      if (advancedWorkingHour.name != null) {
         newRow.put("NAME", advancedWorkingHour.name);
         newRow.put("DISPLAY_NAME", advancedWorkingHour.displayName);
      }

      DBUtil.addRow("FwAdvancedWorkingHours", newRow);
   }

   public JSONObject getWorkingHours() throws Exception {
      DataObject obj = DBUtil.getDataObject("FwAdvancedWorkingHours", null, null);
      Iterator<?> rows = obj.getRows("FwAdvancedWorkingHours");
      return this.getSingleOrMultipleWorkingHours(rows);
   }

   protected JSONObject getSingleOrMultipleWorkingHours(Iterator<?> rows) {
      JSONObject result = new JSONObject();
      JSONArray workingHourObjects = new JSONArray();

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         String workingHours = (String)row.get("WORKING_HOURS");
         String workingDays = (String)row.get("WORKING_DAYS");
         JSONObject workingHoursObject = new JSONObject();
         workingHoursObject.put("workingHours", new JSONArray(workingHours));
         workingHoursObject.put("workingDays", new JSONArray(workingDays));
         workingHourObjects.put(workingHoursObject);
      }

      if (AdvancedWorkingHourUtil.getIsMultipleAllowed()) {
         result.put("workingHoursType", "multiple");
         result.put("workingHoursSettings", workingHourObjects);
      } else {
         result.put("workingHoursType", "single");
         result.put("workingHoursSettings", workingHourObjects.length() > 0 ? workingHourObjects.get(0) : null);
      }

      return result;
   }

   public AdvancedWorkingHour updateWorkingHours(JSONObject requestJson) throws Exception {
      AdvancedWorkingHour.AdvancedWorkingHourBuilder workingHoursBuilder = getWorkingHourBuilder(requestJson);
      AdvancedWorkingHour advancedWorkingHour = workingHoursBuilder.build();
      String name = advancedWorkingHour.getName();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwAdvancedWorkingHours"));
      selectQuery.addSelectColumn(Column.getColumn("FwAdvancedWorkingHours", "*"));
      Criteria criteria = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "NAME"), name, 0);
      if (AdvancedWorkingHourUtil.getIsMultipleAllowed()) {
         long uniqueId = requestJson.getLong("unique_id");
         criteria = criteria.and(new Criteria(Column.getColumn("FwAdvancedWorkingHours", "UNIQUE_ID"), uniqueId, 0));
      }

      selectQuery.setCriteria(criteria);
      DataObject obj = CommonUtil.getPersistence().get(selectQuery);
      Row row = obj.getRow("FwAdvancedWorkingHours");
      if (row == null) {
         LOGGER.log(Level.INFO, "No rows present for the given criteria");
         return null;
      } else if (AdvancedWorkingHourUtil.hasSameWorkingHours(new JSONArray((String)row.get("WORKING_HOURS")), advancedWorkingHour.workingHours)
         && AdvancedWorkingHourUtil.hasSameWorkingDays(new JSONArray((String)row.get("WORKING_DAYS")), advancedWorkingHour.workingDays)) {
         throw BaseStatusCode.getBaseStatusCode(7432, I18N.getInstance().getBundle().getString("ads.working_hour_settings.errmsg.same_entry"));
      } else {
         row.set("WORKING_HOURS", advancedWorkingHour.workingHours.toString());
         row.set("WORKING_DAYS", advancedWorkingHour.workingDays.toString());
         row.set("NAME", advancedWorkingHour.name);
         row.set("DISPLAY_NAME", advancedWorkingHour.displayName);
         obj.updateRow(row);
         CommonUtil.getPersistence().update(obj);
         return advancedWorkingHour;
      }
   }

   public void enableOrDisableWorkingHours(JSONObject requestJson, boolean enableOrDisable) throws Exception {
      String name = requestJson.getString("NAME").replaceAll(" ", "_");
      Criteria criteria = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "NAME"), name, 0);
      if (requestJson.has("unique_id")) {
         long uniqueId = requestJson.getLong("unique_id");
         criteria = criteria.and(new Criteria(Column.getColumn("FwAdvancedWorkingHours", "UNIQUE_ID"), uniqueId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("FwAdvancedWorkingHours", "IS_DEFAULT"), false, 0));
      }

      DBUtil.updateColumn("FwAdvancedWorkingHours", criteria, "IS_ENABLED", enableOrDisable);
   }

   public void setDefaultWorkingHours(long uniqueId) throws Exception {
      if (AdvancedWorkingHourUtil.getIsMultipleAllowed()) {
         Criteria criteriaToMatchDefault = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "IS_DEFAULT"), true, 0);
         Criteria criteriaToMatchUID = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "UNIQUE_ID"), uniqueId, 0);
         DataObject obj = CommonUtil.getPersistence().get("FwAdvancedWorkingHours", criteriaToMatchDefault.or(criteriaToMatchUID));
         Iterator<?> rows = obj.getRows("FwAdvancedWorkingHours");
         if (rows != null && obj.size("FwAdvancedWorkingHours") == 2) {
            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               if ((Long)row.get("UNIQUE_ID") == uniqueId) {
                  row.set("IS_DEFAULT", true);
               } else {
                  row.set("IS_DEFAULT", false);
               }

               obj.updateRow(row);
            }

            CommonUtil.getPersistence().update(obj);
         } else {
            LOGGER.log(Level.INFO, "Can't able to set default for the given WorkingHours");
         }
      }
   }

   public void deleteWorkingHours(long uniqueId) throws Exception {
      if (AdvancedWorkingHourUtil.getIsMultipleAllowed()) {
         Criteria criteria = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "UNIQUE_ID"), uniqueId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwAdvancedWorkingHours", "IS_DEFAULT"), false, 0));
         DBUtil.deleteRow("FwAdvancedWorkingHours", criteria);
      }
   }

   public JSONObject getDefaultWorkingHour() throws Exception {
      Criteria criteriaToMatchDefault = new Criteria(Column.getColumn("FwAdvancedWorkingHours", "IS_DEFAULT"), true, 0);
      Row row = DBUtil.getRowFromTable("FwAdvancedWorkingHours", criteriaToMatchDefault);
      if (row != null) {
         JSONObject result = new JSONObject();
         result.put("workingHours", new JSONArray(row.get("WORKING_HOURS").toString()));
         result.put("workingDays", new JSONArray(row.get("WORKING_DAYS").toString()));
         return result;
      } else {
         return null;
      }
   }

   protected static AdvancedWorkingHour.AdvancedWorkingHourBuilder getWorkingHourBuilder(JSONObject requestJson) {
      JSONArray workingHoursArray = new JSONArray(requestJson.getString("WORKING_HOURS"));
      JSONArray workingDaysArray = new JSONArray(requestJson.getString("WORKING_DAYS"));
      AdvancedWorkingHour.AdvancedWorkingHourBuilder hoursObjectBuilder = new AdvancedWorkingHour.AdvancedWorkingHourBuilder();
      hoursObjectBuilder.setWorkingDays(workingDaysArray);
      hoursObjectBuilder.setWorkingHours(workingHoursArray);
      hoursObjectBuilder.setIsOptimisationNeeded(AdvancedWorkingHourUtil.getIsOptimisationNeeded());
      if (requestJson.has("NAME")) {
         String name = requestJson.getString("NAME");
         hoursObjectBuilder.setDisplayName(name);
         hoursObjectBuilder.setName(name);
      }

      if (requestJson.has("IS_ENABLED")) {
         hoursObjectBuilder.setEnabled(requestJson.getBoolean("IS_ENABLED"));
      }

      return hoursObjectBuilder;
   }
}
