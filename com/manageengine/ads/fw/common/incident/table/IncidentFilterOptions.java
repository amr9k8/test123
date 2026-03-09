package com.manageengine.ads.fw.common.incident.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentBasicDataProvider;
import com.manageengine.ads.fw.common.table.filter.ADSUITableFilterDataProviderOptions;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.sql.Connection;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentFilterOptions extends ADSUITableFilterDataProviderOptions {
   public static JSONArray getIncidentCreatedByFilterOptions(JSONObject requestJson) throws Exception {
      Long userId = requestJson.getLong("userId");
      JSONArray userArray = new JSONArray();
      if (IncidentBasicDataProvider.isAccessGrantedForViewingAllIncidents(userId)) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidents"));
         selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "CREATED_BY_USER_ID").distinct());
         Connection connection = null;
         DataSet ds = null;

         try {
            connection = DBUtilHandler.getRelationalAPI().getConnection();
            ds = DBUtilHandler.executeQuery(selectQuery, connection);

            while (ds != null && ds.next()) {
               Object createByUserIdObj = ds.getValue(1);
               if (createByUserIdObj != null) {
                  Long createByUserId = (Long)createByUserIdObj;
                  JSONObject userObj = new JSONObject();
                  userObj.put("SERVER_VALUE", createByUserId);
                  userObj.put("CLIENT_VALUE", UserHandler.getUserDisplayName(createByUserId));
                  userArray.put(userObj);
               }
            }
         } finally {
            DBUtil.safeClose(null, ds, null, null, connection);
         }

         formatUsersArray(userArray);
      }

      return userArray;
   }

   public static JSONArray getIncidentSeverityFilterOptions(JSONObject requestJson) throws Exception {
      ADSResourceBundle adsResourceBundle = (ADSResourceBundle)requestJson.get("RESOURCE_BUNDLE");
      JSONArray resultArray = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentSeverity"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentSeverity", "SEVERITY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentSeverity", "SEVERITY"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentSeverity", "IS_CUSTOMIZED"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentSeverity")) {
         Iterator<Row> severityTableRows = dataObject.getRows("ADSIncidentSeverity");

         while (severityTableRows.hasNext()) {
            Row severityRow = severityTableRows.next();
            JSONObject severityObject = new JSONObject();
            severityObject.put("key", severityRow.get("SEVERITY"));
            severityObject.put("title", severityRow.get("SEVERITY"));
            if ((Boolean)severityRow.get("IS_CUSTOMIZED")) {
               severityObject.put("name", severityRow.get("SEVERITY"));
            } else {
               severityObject.put("name", adsResourceBundle.getString((String)severityRow.get("SEVERITY")));
            }

            severityObject.put("selected", Boolean.FALSE);
            severityObject.put("display", Boolean.TRUE);
            resultArray.put(severityObject);
         }
      }

      return resultArray;
   }

   public static JSONArray getIncidentStatusFilterOptions(JSONObject requestJson) throws Exception {
      ADSResourceBundle adsResourceBundle = (ADSResourceBundle)requestJson.get("RESOURCE_BUNDLE");
      JSONArray resultArray = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentStatus"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentStatus", "STATUS_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentStatus", "STATUS"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentStatus", "IS_CUSTOMIZED"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentStatus")) {
         Iterator<Row> statusTableRows = dataObject.getRows("ADSIncidentStatus");

         while (statusTableRows.hasNext()) {
            Row statusRow = statusTableRows.next();
            JSONObject statusObject = new JSONObject();
            statusObject.put("key", statusRow.get("STATUS"));
            statusObject.put("title", statusRow.get("STATUS"));
            if ((Boolean)statusRow.get("IS_CUSTOMIZED")) {
               statusObject.put("name", statusRow.get("STATUS"));
            } else {
               statusObject.put("name", adsResourceBundle.getString((String)statusRow.get("STATUS")));
            }

            statusObject.put("selected", Boolean.FALSE);
            statusObject.put("display", Boolean.TRUE);
            resultArray.put(statusObject);
         }
      }

      return resultArray;
   }

   public static JSONArray getIncidentAssigneeFilterOptions(JSONObject requestJson) throws Exception {
      ADSResourceBundle adsResourceBundle = (ADSResourceBundle)requestJson.get("RESOURCE_BUNDLE");
      Long userId = requestJson.getLong("userId");
      JSONArray resultArray = IncidentBasicDataProvider.getUsersWithUnassignedOption(userId, adsResourceBundle);
      if (resultArray != null && resultArray.length() == 1) {
         resultArray = null;
      } else {
         formatUsersArray(resultArray);
      }

      return resultArray;
   }

   private static void formatUsersArray(JSONArray usersArray) {
      for (int i = 0; i < usersArray.length(); i++) {
         JSONObject userJson = usersArray.getJSONObject(i);
         if (userJson.has("SERVER_VALUE") && userJson.has("CLIENT_VALUE")) {
            userJson.put("key", userJson.remove("SERVER_VALUE"));
            String value = (String)userJson.remove("CLIENT_VALUE");
            userJson.put("value", value);
            userJson.put("name", value);
            userJson.put("selected", false);
            userJson.put("display", true);
         }
      }
   }
}
