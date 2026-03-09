package com.manageengine.ads.fw.common.search.handlers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TagsTableDataHandler extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(TagsTableDataHandler.class.getName());
   private static final String ADS_TAG_DETAILS = "ADSTagDetails_";
   private static final String ADS_TAG_NOTE = "ADSTagNote_";

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSTagDetails", "TAG_NAME"), true);
   }

   @Override
   protected Column getDefaultSearchColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return Column.getColumn("ADSTagDetails", "TAG_NAME");
   }

   @Override
   public void finalizeSelectQuery(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
      try {
         if (!UserHandler.hasFullReadAccess()) {
            ((ClientTableDBDataAdapter)tableDataAdapter).addCriteria(new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), UserHandler.getUserId(), 0));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while finalizing Query", (Throwable)var6);
      }
   }

   @Override
   public void initializeDataAdapters(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
      SelectQuery tagsQuery = new SelectQueryImpl(Table.getTable("ADSTagDetails"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(tagsQuery);
   }

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      ArrayList<Column> selectedColumns = new ArrayList<>();
      selectedColumns.add(Column.getColumn("ADSTagDetails", "TAGID"));
      selectedColumns.add(Column.getColumn("ADSTagDetails", "TAG_CRITERIA"));
      selectedColumns.add(Column.getColumn("ADSTagDetails", "TAG_NAME"));
      selectedColumns.add(Column.getColumn("ADSTagDetails", "USER_ID"));
      ((ClientTableDBDataAdapter)tableDataAdapter).addSelectColumn(selectedColumns);
   }

   @Override
   public JSONArray loadResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws BaseStatusCode, JSONException {
      JSONArray tagArray = new JSONArray();

      try {
         if (((ClientTableDBRequestHandler)tableRequestHandler).isAutoComplete()) {
            Criteria tagNameCrit = new Criteria(
               ((ClientTableDBRequestHandler)tableRequestHandler).getSQLSearchByColumn(),
               ((ClientTableDBRequestHandler)tableRequestHandler).getSQLSearchActionValue(),
               12,
               false
            );
            if (!UserHandler.hasFullReadAccess()) {
               Long userId = UserHandler.getUserId();
               tagNameCrit.and(new Criteria(Column.getColumn("ADSTagDetails", "USER_ID"), userId, 0));
            }

            DataObject tagsDO = DBHandler.getPersistenceObject().get("ADSTagDetails", tagNameCrit);
            Iterator tagsIterator = tagsDO.getRows("ADSTagDetails");

            while (tagsIterator.hasNext()) {
               Row row = (Row)tagsIterator.next();
               String tagName = (String)row.get("TAG_NAME");
               JSONObject obj = new JSONObject();
               obj.put("ADSTagDetails_TAG_NAME", tagName);
               obj.put("ADSTagDetails_TAGID", row.get("TAGID"));
               tagArray.put(obj);
            }
         } else {
            Long tagId = tableRequestHandler.getOptLong("ID", null);
            if (tagId != null) {
               TagHandler tagHandler = new TagHandler();
               tagHandler.delete(tagId, "ADSTagDetails");
            }

            SelectQuery tagQuery = ((ClientTableDBDataAdapter)tableDataAdapter).getSelectQuery();
            tagQuery.setRange(
               new Range(((ClientTableDBRequestHandler)tableRequestHandler).getOffset(), ((ClientTableDBRequestHandler)tableRequestHandler).getLimit())
            );
            LOGGER.log(Level.INFO, "Formed Query : {0}", tagQuery);
            DataObject tagsDO = DBHandler.getPersistenceObject().get(tagQuery);
            Iterator tagsIterator = tagsDO.getRows("ADSTagDetails");

            while (tagsIterator.hasNext()) {
               Row row = (Row)tagsIterator.next();
               String tagName = (String)row.get("TAG_NAME");
               JSONObject obj = new JSONObject();
               obj.put("ADSTagDetails_TAG_NAME", tagName);
               obj.put("ADSTagDetails_TAGID", row.get("TAGID"));
               obj.put("ADSTagDetails_TAG_CRITERIA", this.getCriteriaString(new JSONObject((String)row.get("TAG_CRITERIA"))));
               Iterator tagNotesIterator = tagsDO.getRows("ADSTagNote", new Criteria(Column.getColumn("ADSTagNote", "TAGID"), row.get("TAGID"), 0));
               SelectQuery notesCountQuery = new SelectQueryImpl(Table.getTable("ADSTagNote"));
               notesCountQuery.setCriteria(new Criteria(Column.getColumn("ADSTagNote", "TAGID"), row.get("TAGID"), 0));
               notesCountQuery.addSelectColumn(Column.getColumn("ADSTagNote", "*"));
               long tagNotesCounts = DBUtilHandler.getTotalCount(notesCountQuery);
               obj.put("ADSTagNote_TAG_NOTE", tagNotesCounts == 0L ? "-" : tagNotesCounts);
               obj.put("ADSTagDetails_TAG_ACTION", " ");
               obj.put("ADSTagDetails_SEARCH", " ");
               tagArray.put(obj);
            }

            tagQuery.setRange(new Range(0, ((ClientTableDBRequestHandler)tableRequestHandler).getLimit()));
            long totalCount = ((ClientTableDBDataAdapter)tableDataAdapter).getTotalCount();
            responseBuilder.setTotalCount(totalCount);
         }

         return tagArray;
      } catch (DataAccessException var17) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag Details  ", (Throwable)var17);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception while getting tag details  ", (Throwable)var18);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public String getCriteriaString(JSONObject criteria) throws JSONException {
      StringBuilder criteriaString = new StringBuilder();
      JSONArray critArray = criteria.getJSONArray("crit").getJSONObject(0).getJSONArray("crit");

      for (int index = 0; index < critArray.length(); index++) {
         if (criteriaString.length() > 0) {
            criteriaString.append(" AND ");
         }

         JSONObject critObject = critArray.getJSONObject(index);
         String field = critObject.optString("key", null);
         int operator = critObject.getInt("condi");
         String[] values = critObject.optString("value").split(",");
         StringBuilder crit = new StringBuilder();

         for (String value : values) {
            if (crit.length() > 0) {
               crit.append(" OR ");
            }

            crit.append(field).append(" ");
            crit.append(getOperator(operator)).append(" ");
            crit.append(value);
         }

         if (values.length > 1) {
            crit.insert(0, "(").append(")");
         }

         criteriaString.append(crit.toString());
      }

      return criteriaString.toString();
   }

   public static String getOperator(int condition) {
      String operator = null;
      switch (condition) {
         case 1:
            operator = "=";
            break;
         case 2:
            operator = "!=";
            break;
         case 3:
            operator = "starts_with";
         case 4:
         case 5:
         case 6:
         case 7:
         case 8:
         case 9:
         case 10:
         case 13:
         case 14:
         default:
            break;
         case 11:
            operator = "<";
            break;
         case 12:
            operator = ">";
            break;
         case 15:
            operator = "ends_with";
      }

      return operator;
   }
}
