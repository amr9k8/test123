package com.manageengine.ads.fw.common.table.structure;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.io.Serializable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableStructureProviderImpl implements ClientTableStructureProvider, Serializable {
   private static final Logger LOGGER = Logger.getLogger(ClientTableStructureProviderImpl.class.getName());

   @Override
   public JSONObject retrieveStructure(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      try {
         SelectQuery query = this.getTableStrucutureQuery(tableIdentifier);
         DataObject dataObject = DBHandler.getPersistenceObject().get(query);
         JSONObject tableDef = this.processDataObject(tableIdentifier, dataObject);
         JSONObject tableDetails = new JSONObject();
         tableDetails.put("table_properties", tableDef);
         JSONObject columnDef = new JSONObject();
         JSONArray columndefn = this.getColumnDefinition(tableIdentifier, dataObject);
         columnDef.put("COLUMNDEFINITION", columndefn);
         JSONArray customColumns = this.getAllColumns(tableIdentifier, dataObject);
         columnDef.put("CUSTOMCOLUMNS", customColumns);
         tableDetails.put("column_properties", columnDef);
         JSONObject tableMetaDetails = this.getTablesMetaDetails(tableIdentifier, dataObject);
         tableDetails.put("TABLE_META_PROPERTIES", tableMetaDetails);
         return tableDetails;
      } catch (BaseStatusCode var10) {
         throw var10;
      } catch (DataAccessException var11) {
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (JSONException var12) {
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   @Override
   public JSONObject handleStructureModifications(TableUniqueIdentifier identifier, JSONObject structure) throws BaseStatusCode {
      return structure;
   }

   @Override
   public void customizeColumns(TableUniqueIdentifier identifier, String[] columns, boolean makeVisible) throws BaseStatusCode {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSUIColumnConfigurations");
         Criteria criteria = new Criteria(Column.getColumn("ADSUIColumnConfigurations", "NAME"), identifier.getTableName(), 0);
         criteria = criteria.and(Column.getColumn("ADSUIColumnConfigurations", "DISPLAY_KEY"), columns, 8);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("COLUMN_DISPLAY_TYPE", makeVisible ? "VISIBLE" : "HIDDEN");
         DBHandler.getPersistenceObject().update(updateQuery);
      } catch (DataAccessException var6) {
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   protected SelectQuery getTableStrucutureQuery(TableUniqueIdentifier tableIdentifier) throws DataAccessException {
      Criteria parent = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableIdentifier.getTableName(), 0);
      SelectQueryImpl tableDetailsQuery = new SelectQueryImpl(Table.getTable("ADSUITableDetails"));
      tableDetailsQuery.addSelectColumn(Column.getColumn(null, "*"));
      tableDetailsQuery.addSortColumn(new SortColumn(Column.getColumn("ADSUIColumnConfigurations", "INDEX"), true));
      tableDetailsQuery.setCriteria(parent);
      tableDetailsQuery.addJoin(
         new Join(Table.getTable("ADSUITableDetails"), Table.getTable("ADSUIColumnConfigurations"), new String[]{"TABLEID"}, new String[]{"TABLEID"}, 2)
      );
      tableDetailsQuery.addJoin(
         new Join(Table.getTable("ADSUITableDetails"), Table.getTable("ADSUIColumnJoinDetails"), new String[]{"TABLEID"}, new String[]{"TABLE_ID"}, 1)
      );
      tableDetailsQuery.addJoin(
         new Join(Table.getTable("ADSUITableDetails"), Table.getTable("ADSUIColumnGroupDetails"), new String[]{"TABLEID"}, new String[]{"TABLE_ID"}, 1)
      );
      tableDetailsQuery.addJoin(
         new Join(
            Table.getTable("ADSUIColumnConfigurations"), Table.getTable("ADSUIColumnDefaultCriteria"), new String[]{"CONFIG_ID"}, new String[]{"COLUMN_ID"}, 1
         )
      );
      return tableDetailsQuery;
   }

   protected JSONObject processDataObject(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws DataAccessException, JSONException {
      return JSONUtil.rowToJSON(dobj.getRow("ADSUITableDetails"));
   }

   protected JSONArray getColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws JSONException, DataAccessException, BaseStatusCode {
      JSONArray columnDefinitionArray = new JSONArray();
      Criteria child = new Criteria(Column.getColumn("ADSUIColumnConfigurations", "COLUMN_DISPLAY_TYPE"), new String[]{"VISIBLE", "FIXED"}, 8);
      Iterator<?> rowIterator = dobj.getRows("ADSUIColumnConfigurations", child);
      Boolean isInserted = false;

      while (rowIterator.hasNext()) {
         Row row = (Row)rowIterator.next();
         Float index = (Float)row.get("INDEX");
         if (!isInserted && index >= this.getCustomColumnInsertionIndex()) {
            JSONArray additionalCols = this.customizeColumnDefinition(tableIdentifier, dobj);
            if (additionalCols != null) {
               for (int i = 0; i < additionalCols.length(); i++) {
                  columnDefinitionArray.put(additionalCols.getJSONObject(i));
               }
            }

            isInserted = true;
         }

         columnDefinitionArray.put(JSONUtil.rowToJSON(row));
      }

      if (!isInserted) {
         JSONArray additionalCols = this.customizeColumnDefinition(tableIdentifier, dobj);
         if (additionalCols != null) {
            for (int i = 0; i < additionalCols.length(); i++) {
               columnDefinitionArray.put(additionalCols.get(i));
            }
         }
      }

      return columnDefinitionArray;
   }

   protected JSONArray getAllColumns(TableUniqueIdentifier tableIdentifier, DataObject dobj) throws DataAccessException, BaseStatusCode, JSONException {
      Criteria child = new Criteria(Column.getColumn("ADSUIColumnConfigurations", "COLUMN_DISPLAY_TYPE"), new String[]{"VISIBLE", "HIDDEN"}, 8);
      child = child.and(new Criteria(Column.getColumn("ADSUIColumnConfigurations", "ISINDICATOR"), 0, 0));
      Iterator rowIterator = dobj.getRows("ADSUIColumnConfigurations", child);
      JSONArray columnDisplayName = new JSONArray();

      while (rowIterator.hasNext()) {
         Row row = (Row)rowIterator.next();
         String colName = (String)row.get("DISPLAY_KEY");
         Long colId = (Long)row.get("CONFIG_ID");
         JSONObject colOBj = new JSONObject();

         try {
            colOBj.put("DISPLAY_NAME", I18N.getInstance().getBundle(tableIdentifier.getLocale()).getString(colName));
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception while getting I18n value for display name: ", (Throwable)var11);
         }

         colOBj.put("FIELD_ID", colId);
         columnDisplayName.put(colOBj);
      }

      return columnDisplayName;
   }

   protected JSONArray customizeColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      return null;
   }

   protected JSONArray customizeFullColumnList(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      return null;
   }

   protected Float getCustomColumnInsertionIndex() {
      return 0.0F;
   }

   protected JSONObject getTablesMetaDetails(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      JSONObject metaDetailsObj = new JSONObject();

      try {
         metaDetailsObj.put("ADSUITableDetails", new JSONArray().put(JSONUtil.rowToJSON(dataObject.getRow("ADSUITableDetails"))));
         Iterator<Row> itr = dataObject.getRows("ADSUIColumnConfigurations");
         JSONArray metaChildArr = new JSONArray();

         while (itr.hasNext()) {
            metaChildArr.put(JSONUtil.rowToJSON(itr.next()));
         }

         metaDetailsObj.put("ADSUIColumnConfigurations", JSONUtil.sortJSONArray(metaChildArr, "ISSORTABLE", true));
         itr = dataObject.getRows("ADSUIColumnGroupDetails");
         metaChildArr = new JSONArray();

         while (itr.hasNext()) {
            metaChildArr.put(JSONUtil.rowToJSON(itr.next()));
         }

         metaDetailsObj.put("ADSUIColumnGroupDetails", metaChildArr);
         itr = dataObject.getRows("ADSUIColumnJoinDetails");
         metaChildArr = new JSONArray();

         while (itr.hasNext()) {
            metaChildArr.put(JSONUtil.rowToJSON(itr.next()));
         }

         metaDetailsObj.put("ADSUIColumnJoinDetails", JSONUtil.sortJSONArray(metaChildArr, "JOIN_ORDER", true));
         itr = dataObject.getRows("ADSUIColumnDefaultCriteria");
         metaChildArr = new JSONArray();

         while (itr.hasNext()) {
            metaChildArr.put(JSONUtil.rowToJSON(itr.next()));
         }

         metaDetailsObj.put("ADSUIColumnDefaultCriteria", JSONUtil.sortJSONArray(metaChildArr, "PRIORITY", true));
         return metaDetailsObj;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while fetching ADSUITableMetaDetails :: ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
