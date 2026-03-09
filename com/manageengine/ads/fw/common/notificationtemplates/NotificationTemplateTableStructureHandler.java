package com.manageengine.ads.fw.common.notificationtemplates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureProviderImpl;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class NotificationTemplateTableStructureHandler extends ClientTableStructureProviderImpl {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplateTableStructureHandler.class.getName());

   @Override
   protected JSONArray getAllColumns(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws DataAccessException, BaseStatusCode, JSONException {
      Iterator rowIterator = dobj.getRows("ADSUIColumnConfigurations");
      JSONArray customizableColumns = new JSONArray();

      while (rowIterator.hasNext()) {
         Row row = (Row)rowIterator.next();
         String customExp = (String)row.get("CUSTOMEXPRESSION");
         JSONObject customObj = null;

         try {
            if (customExp != null) {
               customObj = new JSONObject(customExp);
            }
         } catch (JSONException var16) {
            LOGGER.log(Level.SEVERE, "Exception While parsing customExpression", (Throwable)var16);
         }

         if (customObj != null && !customObj.optBoolean("NOT_CUSTOMIZABLE")) {
            Long columnId = (Long)row.get("CONFIG_ID");
            String displayName = (String)row.get("DISPLAY_KEY");
            String columnName = (String)row.get("COLUMNNAME");
            String columnDisplayType = (String)row.get("COLUMN_DISPLAY_TYPE");
            String columnTableName = (String)row.get("COLUMN_TABLENAME");
            Float columnIndex = (Float)row.get("INDEX");
            Integer isSortable = (Integer)row.get("ISSORTABLE");
            JSONObject colOBj = new JSONObject();
            colOBj.put("COLUMN_DISPLAY_NAME", displayName);
            colOBj.put("FIELD_ID", columnId);
            colOBj.put("FIELD_NAME", columnName);
            colOBj.put("TABLE_NAME", columnTableName);
            colOBj.put("COLUMN_ID", columnTableName + "_" + columnName);
            colOBj.put("IS_SORTABLE", isSortable);
            colOBj.put("FIELD_INDEX", columnIndex);
            colOBj.put("COLUMN_DISPLAY_TYPE", columnDisplayType);
            colOBj.put("IS_MANDATORY", "FIXED".equals(columnDisplayType));
            customizableColumns.put(colOBj);
         }
      }

      return customizableColumns;
   }

   public static JSONObject addRemoveColumnsRequest(JSONObject request) {
      try {
         TableUniqueIdentifier tableUniqueIdentifier = new TableUniqueIdentifier(request, null);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSUIColumnConfigurations"));
         query.addSelectColumn(Column.getColumn("ADSUITableDetails", "TABLEID"));
         query.addSelectColumn(Column.getColumn("ADSUITableDetails", "NAME"));
         query.addSelectColumn(Column.getColumn("ADSUIColumnConfigurations", "*"));
         query.addJoin(new Join("ADSUIColumnConfigurations", "ADSUITableDetails", new String[]{"TABLEID"}, new String[]{"TABLEID"}, 2));
         Criteria c = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableUniqueIdentifier.getTableName(), 0);
         query.setCriteria(c);
         DataObject dataObject = DBHandler.getPersistenceLiteObject().get(query);
         JSONArray hidden = request.getJSONArray("HIDDEN_COLUMNS");
         JSONArray visible = request.getJSONArray("VISIBLE_COLUMNS");

         for (int i = 0; i < hidden.length(); i++) {
            JSONObject object = hidden.getJSONObject(i);
            Long columnId = object.getLong("FIELD_ID");
            Row row = dataObject.getRow("ADSUIColumnConfigurations", new Criteria(Column.getColumn("ADSUIColumnConfigurations", "CONFIG_ID"), columnId, 0));
            row.set("INDEX", object.get("FIELD_INDEX"));
            if (!row.get("COLUMN_DISPLAY_TYPE").equals("FIXED")) {
               row.set("COLUMN_DISPLAY_TYPE", "HIDDEN");
            }

            dataObject.updateRow(row);
         }

         for (int i = 0; i < visible.length(); i++) {
            JSONObject object = visible.getJSONObject(i);
            Long columnId = object.getLong("FIELD_ID");
            Row row = dataObject.getRow("ADSUIColumnConfigurations", new Criteria(Column.getColumn("ADSUIColumnConfigurations", "CONFIG_ID"), columnId, 0));
            row.set("INDEX", object.get("FIELD_INDEX"));
            if (!row.get("COLUMN_DISPLAY_TYPE").equals("FIXED")) {
               row.set("COLUMN_DISPLAY_TYPE", "VISIBLE");
            }

            dataObject.updateRow(row);
         }

         DBHandler.getPersistenceLiteObject().update(dataObject);
         ClientTableStructureHandler.removeTableStructureFromCache(tableUniqueIdentifier);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while updating addremove columns in notification templates table:: ", (Throwable)var11);
      }

      return request;
   }
}
