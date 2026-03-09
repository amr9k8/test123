package com.manageengine.ads.fw.dbsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EventConflictResolver {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private JSONArray addRows = new JSONArray();
   private JSONArray updateRows = new JSONArray();
   private JSONArray deleteRows = new JSONArray();
   private JSONArray resolvedEvents = new JSONArray();
   private JSONObject eventMap = new JSONObject();
   private JSONObject resolvedEventMap = new JSONObject();

   public EventConflictResolver(JSONArray events) {
      this(events, false);
   }

   public EventConflictResolver(JSONArray events, Boolean batchUpdate) {
      try {
         out.log(Level.INFO, "EventConflictResolver called batchUpdate " + batchUpdate);
         if (events != null) {
            for (int i = 0; i < events.length(); i++) {
               try {
                  JSONObject event = events.getJSONObject(i);
                  String eventId = event.optString("EVENT_ID", null) + event.get("PRODUCT_ID");
                  JSONArray rows = this.getRows(event);
                  if (batchUpdate) {
                     this.checkAndAddByBatch(event);
                  } else {
                     for (int j = 0; j < rows.length(); j++) {
                        JSONObject row = rows.getJSONObject(j);
                        this.checkAndAdd(row);
                     }
                  }

                  event.put("ROWS", new JSONArray());
                  this.eventMap.put(eventId, event);
               } catch (Exception var9) {
                  out.log(Level.INFO, " ", (Throwable)var9);
               }
            }

            this.resolveAddDeleteConflict();
            this.constructResolvedEvents();
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }
   }

   private void checkAndAddByBatch(JSONObject event) throws Exception {
      Long productId = event.getLong("PRODUCT_ID");
      JSONArray rows = this.getRows(event);

      for (int e = 0; e < rows.length(); e++) {
         JSONArray eventRows = new JSONArray();
         JSONObject row = rows.getJSONObject(e);
         Long eventId = row.getLong("EVENT_ID");
         String productName = CommonUtil.getProductName(productId);
         String moduleName = row.getString("MODULE_NAME");
         JSONObject uniqueColumns = row.getJSONObject("UNIQUE_COLUMNS");
         Long rowId = 0L;
         String tableName = "ADSDBSyncEvents";
         SelectQueryImpl selectQueryImpl = new SelectQueryImpl(Table.getTable(tableName));
         selectQueryImpl.addSelectColumn(Column.getColumn(null, "*"));
         selectQueryImpl.addSortColumn(new SortColumn(Column.getColumn(tableName, "ROW_ID"), true));
         Join join1 = new Join(tableName, "ADSDBSyncRowUniqueColumns", new String[]{"ROW_ID"}, new String[]{"ROW_ID"}, 2);
         selectQueryImpl.addJoin(join1);
         String uniqueColumnTable = "ADSDBSyncRowUniqueColumns";
         SelectQueryImpl uniqueColumnSql = new SelectQueryImpl(Table.getTable(uniqueColumnTable));
         uniqueColumnSql.addSelectColumn(Column.getColumn(uniqueColumnTable, "*"));
         Iterator keys = uniqueColumns.keys();
         Criteria c = new Criteria(Column.getColumn(tableName, "EVENT_ID"), eventId, 1);
         c = c.and(new Criteria(Column.getColumn(tableName, "PRODUCT_NAME"), productName, 1));
         c = c.and(new Criteria(Column.getColumn(tableName, "MODULE_NAME"), moduleName, 0));
         if (keys.hasNext()) {
            c = c.and(new Criteria(Column.getColumn(tableName, "ROW_ID"), getDerivedColumn(uniqueColumns, keys, uniqueColumnTable), 8));
         }

         selectQueryImpl.setCriteria(c);
         DataObject eventsDo = CommonUtil.getPersistence().get(selectQueryImpl);
         Iterator<Row> it1 = eventsDo.getRows(tableName);

         while (it1.hasNext()) {
            Row r = it1.next();
            JSONObject dbRow = new JSONObject((String)r.get("ROW"));
            dbRow = this.convertRow(dbRow);
            dbRow.put("EVENT_ID", eventId);
            eventRows.put(dbRow);
         }

         boolean conflictExists = false;
         if (row.has("MODULE_NAME") && row.optString("MODULE_NAME").equalsIgnoreCase("ADSProductAPIs")) {
            break;
         }

         conflictExists = this.checkAndResolveConflict(eventRows, row, conflictExists, true);
         if (conflictExists) {
            rows.remove(e);
         }
      }

      if (rows.length() > 0) {
         for (int k = 0; k < rows.length(); k++) {
            JSONArray comparedRows = null;
            JSONObject eventRow = rows.getJSONObject(k);
            int operation = eventRow.getInt("OPERATION");
            if (operation == 1) {
               comparedRows = this.addRows;
            } else if (operation == 2) {
               comparedRows = this.updateRows;
            } else {
               comparedRows = this.deleteRows;
            }

            comparedRows.put(rows.getJSONObject(k));
         }
      }
   }

   public JSONArray getResolvedEvents() {
      return this.resolvedEvents;
   }

   private void checkAndAdd(JSONObject eventRow) throws Exception {
      JSONArray comparedRows = null;
      boolean conflictExists = false;
      int operation = eventRow.getInt("OPERATION");
      if (operation == 1) {
         comparedRows = this.addRows;
      } else if (operation == 2) {
         comparedRows = this.updateRows;
      } else {
         comparedRows = this.deleteRows;
      }

      if (eventRow.has("MODULE_NAME") && eventRow.optString("MODULE_NAME").equalsIgnoreCase("ADSProductAPIs")) {
         comparedRows.put(eventRow);
      } else {
         conflictExists = this.checkAndResolveConflict(comparedRows, eventRow, conflictExists, false);
         if (!conflictExists) {
            comparedRows.put(eventRow);
         }
      }
   }

   private Boolean checkAndResolveConflict(JSONArray comparedRows, JSONObject eventRow, boolean conflictExists, boolean batchUpdate) throws Exception {
      int addedIndex = -1;
      int operation = eventRow.getInt("OPERATION");

      for (int i = 0; i < comparedRows.length(); i++) {
         if (comparedRows.get(i) != JSONObject.NULL) {
            JSONObject existingRow = comparedRows.getJSONObject(i);
            if (batchUpdate || this.checkRowLevelConflict(eventRow, existingRow)) {
               if (operation != 1 && operation != 3) {
                  JSONObject existingChangedColumns = existingRow.getJSONObject("CHANGED_COLUMNS");
                  JSONObject eventChangedColumns = eventRow.getJSONObject("CHANGED_COLUMNS");
                  JSONArray changedColumnNames = eventChangedColumns.names();
                  boolean updateConflictExists = false;

                  for (int j = 0; j < changedColumnNames.length(); j++) {
                     if (existingChangedColumns.has(changedColumnNames.optString(j, null))) {
                        updateConflictExists = true;
                        break;
                     }
                  }

                  if (updateConflictExists) {
                     conflictExists = true;
                     JSONObject resolvedRow = this.getResolvedRow(eventRow, existingRow);
                     if (resolvedRow != eventRow) {
                        if (addedIndex != -1) {
                           comparedRows.put(addedIndex, JSONObject.NULL);
                        }
                        break;
                     }

                     if (addedIndex == -1) {
                        comparedRows.put(i, resolvedRow);
                        addedIndex = i;
                     } else {
                        comparedRows.put(i, JSONObject.NULL);
                     }
                  }
               } else {
                  conflictExists = true;
                  JSONObject resolvedRowx = this.getResolvedRow(eventRow, existingRow);
                  if (resolvedRowx != eventRow) {
                     if (addedIndex != -1) {
                        comparedRows.put(addedIndex, JSONObject.NULL);
                     }
                     break;
                  }

                  if (addedIndex == -1) {
                     comparedRows.put(i, eventRow);
                     addedIndex = i;
                  } else {
                     comparedRows.put(i, JSONObject.NULL);
                  }
               }
            }
         }
      }

      return conflictExists;
   }

   private JSONArray getRows(JSONObject event) throws Exception {
      JSONArray result = new JSONArray();
      JSONArray eventRows = event.getJSONArray("ROWS");

      for (int i = 0; i < eventRows.length(); i++) {
         JSONObject row = eventRows.getJSONObject(i);
         JSONObject convertedRow = this.convertRow(row);
         convertedRow.put("EVENT_ID", event.optString("EVENT_ID", null) + event.get("PRODUCT_ID"));
         result.put(convertedRow);
      }

      return result;
   }

   private JSONObject convertRow(JSONObject row) throws Exception {
      JSONObject result = new JSONObject();
      String moduleName = row.optString("MODULE_NAME", null);
      JSONObject uniqueColumns = new JSONObject();
      JSONObject changedColumns = new JSONObject();
      JSONArray columns = row.getJSONArray("COLUMNS");
      List<String> uniqueColumnsList = DBSyncModulesContainer.getUniqueModuleColumnsForModule(moduleName);

      for (int i = 0; i < columns.length(); i++) {
         JSONObject column = columns.getJSONObject(i);
         String columnName = column.optString("NAME", null);
         String value = column.optString("VALUE");
         String originalValue = column.optString("ORIGINAL_VALUE");
         if (uniqueColumnsList.contains(columnName)) {
            uniqueColumns.put(columnName, value);
         }

         if (value != null && !value.equals(originalValue)) {
            changedColumns.put(columnName, value);
         }
      }

      result.put("MODULE_NAME", moduleName);
      result.put("UNIQUE_COLUMNS", uniqueColumns);
      result.put("CHANGED_COLUMNS", changedColumns);
      result.put("ACTUAL_ROW", row);
      result.put("OPERATION", row.getInt("OPERATION"));
      return result;
   }

   private JSONObject getResolvedRow(JSONObject row, JSONObject conflictingRow) throws Exception {
      long rowTime = Long.parseLong(row.optString("EVENT_ID").split(",")[0]);
      long conflictingRowTime = Long.parseLong(conflictingRow.optString("EVENT_ID").split(",")[0]);
      return rowTime > conflictingRowTime ? row : conflictingRow;
   }

   private boolean checkRowLevelConflict(JSONObject row1, JSONObject row2) throws Exception {
      if (!row1.optString("EVENT_ID").equals(row2.optString("EVENT_ID", null)) && row1.optString("MODULE_NAME").equals(row2.optString("MODULE_NAME", null))) {
         JSONObject existingUniqueColumns = row1.getJSONObject("UNIQUE_COLUMNS");
         JSONObject eventUnqiueColumns = row2.getJSONObject("UNIQUE_COLUMNS");
         JSONArray columnNames = existingUniqueColumns.names();
         if (columnNames != null) {
            boolean rowMatches = true;

            for (int j = 0; j < columnNames.length(); j++) {
               String columnName = columnNames.optString(j, null);
               if (!existingUniqueColumns.optString(columnName).equals(eventUnqiueColumns.optString(columnName, null))) {
                  rowMatches = false;
                  break;
               }
            }

            return rowMatches;
         }
      }

      return false;
   }

   private void resolveAddDeleteConflict() throws Exception {
      for (int i = 0; i < this.deleteRows.length(); i++) {
         if (this.deleteRows.get(i) != JSONObject.NULL) {
            JSONObject deleteRow = this.deleteRows.getJSONObject(i);

            for (int j = 0; j < this.addRows.length(); j++) {
               if (this.addRows.get(j) != JSONObject.NULL) {
                  JSONObject addRow = this.addRows.getJSONObject(j);
                  if (this.checkRowLevelConflict(addRow, deleteRow)) {
                     JSONObject resolvedRow = this.getResolvedRow(addRow, deleteRow);
                     if (resolvedRow != deleteRow) {
                        this.deleteRows.put(i, JSONObject.NULL);
                        break;
                     }

                     this.addRows.put(j, JSONObject.NULL);
                  }
               }
            }
         }
      }
   }

   private void constructResolvedEvents() throws Exception {
      this.constructResolvedEvents(this.addRows);
      this.constructResolvedEvents(this.updateRows);
      this.constructResolvedEvents(this.deleteRows);
      this.sortResolvedEvents();
   }

   private void constructResolvedEvents(JSONArray rows) throws Exception {
      for (int i = 0; i < rows.length(); i++) {
         if (rows.get(i) != JSONObject.NULL) {
            JSONObject row = rows.getJSONObject(i);
            String eventId = row.optString("EVENT_ID", null);
            JSONObject event;
            if (this.resolvedEventMap.has(eventId)) {
               event = this.resolvedEventMap.getJSONObject(eventId);
            } else {
               event = this.eventMap.getJSONObject(eventId);
               this.resolvedEventMap.put(eventId, event);
               this.resolvedEvents.put(event);
            }

            event.accumulate("ROWS", row.getJSONObject("ACTUAL_ROW"));
         }
      }
   }

   private void sortResolvedEvents() {
      try {
         if (this.resolvedEvents != null && this.resolvedEvents.length() > 0) {
            int eventsLength = this.resolvedEvents.length();

            for (int i = 0; i < eventsLength - 1; i++) {
               long iEventId = Long.parseLong(this.resolvedEvents.getJSONObject(i).optString("EVENT_ID").split(",")[0]);

               for (int j = i + 1; j < eventsLength; j++) {
                  long jEventId = Long.parseLong(this.resolvedEvents.getJSONObject(j).optString("EVENT_ID").split(",")[0]);
                  if (iEventId > jEventId) {
                     JSONObject iEvent = this.resolvedEvents.getJSONObject(i);
                     this.resolvedEvents.put(i, this.resolvedEvents.getJSONObject(j));
                     this.resolvedEvents.put(j, iEvent);
                     iEventId = jEventId;
                  }
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in EventConflictResolver:sortEvents:" + var9.getMessage());
      }
   }

   private static DerivedColumn getDerivedColumn(JSONObject uniqueColumns, Iterator keys, String tableName) throws Exception {
      if (keys.hasNext()) {
         SelectQuery subQuery = new SelectQueryImpl(Table.getTable(tableName));
         subQuery.addSelectColumn(Column.getColumn(tableName, "ROW_ID"));
         String paramName = (String)keys.next();
         String paramValue = uniqueColumns.getString(paramName);
         Criteria uniqueColumnCri = new Criteria(Column.getColumn(tableName, "PARAM_NAME"), paramName, 0);
         uniqueColumnCri = uniqueColumnCri.and(new Criteria(Column.getColumn(tableName, "PARAM_VALUE"), paramValue, 0));
         if (keys.hasNext()) {
            DerivedColumn d = getDerivedColumn(uniqueColumns, keys, tableName);
            Criteria c = new Criteria(Column.getColumn(tableName, "ROW_ID"), d, 8);
            uniqueColumnCri = uniqueColumnCri.and(c);
            subQuery.setCriteria(uniqueColumnCri);
            return new DerivedColumn("ROW_ID", subQuery);
         } else {
            subQuery.setCriteria(uniqueColumnCri);
            return new DerivedColumn("ROW_ID", subQuery);
         }
      } else {
         return null;
      }
   }
}
