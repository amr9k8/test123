package com.manageengine.ads.fw.dbsync;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.GroupByColumn;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SubscriberImpl implements Subscriber {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   protected JSONArray events;
   private JSONArray batchEvents;
   protected Map<String, String> serverTransactionMap = null;

   @Override
   public JSONArray fetchEvents(boolean... forcePublish) {
      JSONArray fetchStatus = new JSONArray();

      try {
         this.serverTransactionMap = DBSyncModulesContainer.getLastSubscriptionDetails();
         Set<String> serverList = this.serverTransactionMap.keySet();
         this.events = new JSONArray();
         this.batchEvents = new JSONArray();

         for (String productId : serverList) {
            JSONObject productStatus = new JSONObject();
            productStatus.put("PRODUCT_ID", productId);
            productStatus.put("PRODUCT_NAME", CommonUtil.getProductName(productId));
            String lastTransactionIndex = this.serverTransactionMap.get(productId);
            boolean isBatchUpdateEnabled = FeatureUtil.isFeatureEnabled(CommonUtil.getProductId(), "BATCH_UPDATE");
            JSONArray serverEvents = null;

            try {
               serverEvents = this.getEventsFromServer(productId, lastTransactionIndex, forcePublish);
               productStatus.put("FETCH_STATUS", "success");
            } catch (Exception var13) {
               productStatus.put("FETCH_STATUS", "failure");
               productStatus.put("FETCH_ERROR", var13.getMessage());
               out.log(Level.INFO, " ", (Throwable)var13);
            }

            if (serverEvents != null && serverEvents.length() != 0) {
               JSONObject lastEvent = serverEvents.getJSONObject(serverEvents.length() - 1);
               lastTransactionIndex = lastEvent.optString("EVENT_ID", null);
               this.serverTransactionMap.put(productId, lastTransactionIndex);

               for (int i = 0; i < serverEvents.length(); i++) {
                  if (!isBatchUpdateEnabled) {
                     this.events.put(serverEvents.getJSONObject(i));
                  } else {
                     JSONObject event = serverEvents.getJSONObject(i);
                     if (event != null) {
                        this.batchEvents.put(event);
                     }
                  }
               }
            }

            fetchStatus.put(productStatus);
         }

         if (this.batchEvents.length() > 0) {
            this.storeBatchEvents(this.batchEvents);
            this.storeSubscriptionDetails();
         }

         if (this.getTotalEventsCount() > 0L && this.events != null && this.events.length() > 0) {
            this.storeBatchEvents(this.events);
         }
      } catch (Exception var14) {
         out.log(Level.INFO, " ", (Throwable)var14);
      }

      return fetchStatus;
   }

   @Override
   public void storeSubscriptionDetails() {
      try {
         if (this.serverTransactionMap == null) {
            this.serverTransactionMap = DBSyncModulesContainer.getLastSubscriptionDetails();
         }

         DBSyncModulesContainer.storeSubscriptionDetails(this.serverTransactionMap);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   @Override
   public JSONArray getEventsToExecute() {
      return this.events;
   }

   @Override
   public void sortEvents() {
      try {
         if (this.events != null) {
            int length = this.events.length();

            for (int i = 0; i < length - 1; i++) {
               JSONObject currentEvent = this.events.getJSONObject(i);
               long currentEventId = Long.parseLong(currentEvent.optString("EVENT_ID").split(",")[0]);

               for (int j = i + 1; j < length; j++) {
                  JSONObject newEvent = this.events.getJSONObject(j);
                  long newEventId = Long.parseLong(newEvent.optString("EVENT_ID").split(",")[0]);
                  if (currentEventId > newEventId) {
                     this.events.put(i, newEvent);
                     this.events.put(j, currentEvent);
                     currentEvent = newEvent;
                     currentEventId = newEventId;
                  }
               }
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }
   }

   protected JSONArray getEventsFromServer(String productId, String lastEventId, boolean... forcePublish) throws Exception {
      JSONArray result = null;
      RestAPI restApi = new RestAPI();
      String apiName = "FETCH_EVENTS";
      Properties properties = new Properties();
      properties.put("LAST_EVENT_ID", lastEventId);
      if (forcePublish.length != 0 && forcePublish[0]) {
         properties.put("FORCE_PUBLISH", true);
      }

      out.log(Level.INFO, "getting Events from product ID " + productId);
      restApi.execute(Long.parseLong(productId), apiName, properties);
      String responseText = restApi.getResponseText();
      if (responseText != null && !responseText.equals("null")) {
         result = new JSONArray(responseText);
      }

      return result;
   }

   @Override
   public int getBatchEventsCount() {
      return this.batchEvents != null ? this.batchEvents.length() : 0;
   }

   public void storeBatchEvents(JSONArray events) {
      try {
         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         if (events != null) {
            for (int i = 0; i < events.length(); i++) {
               JSONObject event = events.getJSONObject(i);
               JSONArray eventRows = event.getJSONArray("ROWS");
               Long eventId = Long.parseLong(events.getJSONObject(i).optString("EVENT_ID").split(",")[0]);

               for (int j = 0; j < eventRows.length(); j++) {
                  JSONObject eventRow = eventRows.getJSONObject(j);
                  Row r = new Row("ADSDBSyncEvents");
                  String productTagName = eventRow.getString("PUBLISHER_PRODUCT_TAG_NAME");
                  String productName = CommonUtil.getProductName(CommonUtil.getProductIdByTagName(productTagName));
                  if (productName != null) {
                     r.set("EVENT_ID", eventId);
                     r.set("ROW", eventRow.toString());
                     r.set("MODULE_NAME", eventRow.get("MODULE_NAME"));
                     r.set("PRODUCT_NAME", productName);
                     dataobject.addRow(r);
                     List<String> uniqueColumnsList = DBSyncModulesContainer.getUniqueModuleColumnsForModule((String)eventRow.get("MODULE_NAME"));
                     JSONArray columns = eventRow.getJSONArray("COLUMNS");

                     for (int k = 0; k < columns.length(); k++) {
                        JSONObject column = columns.getJSONObject(k);
                        String columnName = column.optString("NAME", null);
                        if (uniqueColumnsList.contains(columnName)) {
                           Row uniqueColumnRow = new Row("ADSDBSyncRowUniqueColumns");
                           String value = column.optString("VALUE", null);
                           uniqueColumnRow.set("ROW_ID", r.get("ROW_ID"));
                           uniqueColumnRow.set("PARAM_NAME", columnName);
                           uniqueColumnRow.set("PARAM_VALUE", value);
                           dataobject.addRow(uniqueColumnRow);
                        }
                     }
                  }
               }
            }

            CommonUtil.getPersistence().add(dataobject);
         }
      } catch (Exception var19) {
         out.log(Level.INFO, "Exception in storeBatchEvents:" + var19.getMessage());
      }
   }

   @Override
   public void deleteBatchEvents() {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSDBSyncEvents");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in deleteBatchEvents:" + var2.getMessage());
      }
   }

   @Override
   public Long getTotalEventsCount() {
      Long count = 0L;

      try {
         String tableName = "ADSDBSyncEvents";
         SelectQuery selectQueryImpl = new SelectQueryImpl(Table.getTable(tableName));
         Column countColumn = Column.getColumn(tableName, "EVENT_ID");
         countColumn = countColumn.distinct();
         selectQueryImpl.addSelectColumn(countColumn.count());
         GroupByColumn groupByColumn = new GroupByColumn(Column.getColumn(tableName, "EVENT_ID"), true);
         ArrayList<GroupByColumn> groupByColumns = new ArrayList<>();
         groupByColumns.add(groupByColumn);
         selectQueryImpl.setGroupByClause(new GroupByClause(groupByColumns));
         count = (long)DBUtil.getQueryResultCount(selectQueryImpl, "ADSDBSyncEvents", "EVENT_ID", true);
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in getTotalEventsCount:" + var7.getMessage());
      }

      return count;
   }

   @Override
   public JSONArray getBatchEventsToExecute(int start, int limit) {
      JSONArray events = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tableName = "ADSDBSyncEvents";
         SelectQuery selectQueryImpl = new SelectQueryImpl(Table.getTable(tableName));
         selectQueryImpl.setRange(new Range(start, limit));
         SortColumn sortColumn = new SortColumn("ADSDBSyncEvents", "EVENT_ID", true);
         selectQueryImpl.addSortColumn(sortColumn);
         selectQueryImpl.addSelectColumn(Column.getColumn(tableName, "EVENT_ID"));
         GroupByColumn groupByColumn = new GroupByColumn(Column.getColumn(tableName, "EVENT_ID"), true);
         ArrayList<GroupByColumn> groupByColumns = new ArrayList<>();
         groupByColumns.add(groupByColumn);
         selectQueryImpl.setGroupByClause(new GroupByClause(groupByColumns));
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQueryImpl, connection);
         int i = 0;

         while (dataSet.next()) {
            JSONObject event = new JSONObject();
            Long eventId = (Long)dataSet.getValue("EVENT_ID");
            event.put("EVENT_ID", eventId);
            JSONArray rows = new JSONArray();
            SelectQuery sql = new SelectQueryImpl(Table.getTable(tableName));
            sql.addSelectColumn(Column.getColumn(null, "*"));
            Criteria c = new Criteria(Column.getColumn(tableName, "EVENT_ID"), eventId, 0);
            sql.setCriteria(c);
            DataObject eventsDo = CommonUtil.getPersistence().get(sql);
            Iterator<Row> it = eventsDo.getRows(tableName);

            while (it.hasNext()) {
               Row r = it.next();
               JSONObject row = new JSONObject((String)r.get("ROW"));
               rows.put(row);
               if (!event.has("PRODUCT_ID")) {
                  event.put("PRODUCT_ID", CommonUtil.getProductId((String)r.get("PRODUCT_NAME")));
               }
            }

            event.put("ROWS", rows);
            events.put(event);
         }
      } catch (Exception var24) {
         out.log(Level.INFO, "Exception in getBatchEventsToExecute:" + var24.getMessage());
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return events;
   }
}
