package com.manageengine.ads.fw.common.incident.data.repository;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IncidentActivityRepository {
   private static final Logger LOGGER = Logger.getLogger(IncidentActivityRepository.class.getName());
   private static Map<String, JSONObject> activityNameVsKeyMap = null;
   private static final IncidentActivityRepository INCIDENT_ACTIVITY_REPO = new IncidentActivityRepository();
   private static final String INCIDENT_ACTIVITY_KEY_SEPARATOR = "_";

   public static IncidentActivityRepository getInstance() {
      return INCIDENT_ACTIVITY_REPO;
   }

   private IncidentActivityRepository() {
      activityNameVsKeyMap = new HashMap<>();
      this.populateHashMaps();
   }

   public String getIncidentActivityKeySeparator() {
      return "_";
   }

   public JSONObject getMessageKeyFromActivityName(String activityName) {
      return activityNameVsKeyMap.get(activityName);
   }

   private void populateHashMaps() {
      SelectQuery activitySelectQuery = this.getActivitySelectQuery();

      try {
         DataObject dataObject = DBHandler.getPersistenceObject().get(activitySelectQuery);
         if (dataObject.containsTable("ADSIncidentActivityDetails")) {
            Iterator<Row> activityDetailsRows = dataObject.getRows("ADSIncidentActivityDetails");

            while (activityDetailsRows.hasNext()) {
               Row activityDetailsRow = activityDetailsRows.next();
               String activityName = (String)activityDetailsRow.get("ACTIVITY_NAME");
               JSONObject activityKeysObject = new JSONObject();
               activityKeysObject.put("HEADER_KEY", activityDetailsRow.get("HEADER_KEY"));
               activityKeysObject.put("MESSAGE_KEY", activityDetailsRow.get("MESSAGE_KEY"));
               activityNameVsKeyMap.put(activityName, activityKeysObject);
            }
         }
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception while populating activity details : ", (Throwable)var7);
      }
   }

   private SelectQuery getActivitySelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentActivityDetails"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return selectQuery;
   }

   public static enum IncidentActivities {
      CREATE,
      UPDATE,
      DELETE;
   }
}
