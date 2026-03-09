package com.manageengine.ads.fw.common.reports.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FavReportsHandler {
   public static int getFavDefStatus(long userId, JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws JSONException, DataAccessException {
      JSONObject result = new JSONObject();
      long reportId = reqJSONObject.getLong("REPORT_ID");
      Criteria crit = new Criteria(Column.getColumn("FwUserFavouriteReports", "USER_ID"), userId, 0);
      DataObject dobj = DBHandler.getPersistenceObject()
         .get("FwUserFavouriteReports", crit.and(new Criteria(Column.getColumn("FwUserFavouriteReports", "REPORT_ID"), reportId, 0)));
      result.put("IS_FAVOURITE", !dobj.isEmpty());
      crit = new Criteria(Column.getColumn("FwUserDefaultReports", "USER_ID"), userId, 0);
      dobj = DBHandler.getPersistenceObject()
         .get("FwUserDefaultReports", crit.and(new Criteria(Column.getColumn("FwUserDefaultReports", "REPORT_ID"), reportId, 0)));
      result.put("IS_DEFAULT", !dobj.isEmpty());
      responseBuilder.setStatus(result);
      return 0;
   }

   public static int getFavorites(long userId, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray data = new JSONArray();
      ADSResourceBundle instance = I18N.getInstance().getBundle(userId);
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwUserFavouriteReports"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      String[] reportIdCol = new String[]{"REPORT_ID"};
      String[] groupIdCol = new String[]{"GROUP_ID"};
      String[] categoryIdCol = new String[]{"CATEGORY_ID"};
      query.addJoin(new Join("FwUserFavouriteReports", "FwReports", reportIdCol, reportIdCol, 2));
      query.addJoin(new Join("FwReports", "FwReportsGroups", groupIdCol, groupIdCol, 2));
      query.addJoin(new Join("FwReportsGroups", "FwReportsCategories", categoryIdCol, categoryIdCol, 2));
      query.setCriteria(new Criteria(Column.getColumn("FwUserFavouriteReports", "USER_ID"), userId, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      if (!dobj.isEmpty()) {
         Iterator<?> it = dobj.getRows("FwReports");

         while (it.hasNext()) {
            JSONObject favReport = new JSONObject();
            Row row = (Row)it.next();
            long reportId = (Long)row.get("REPORT_ID");
            favReport.put("ID", reportId);
            String title = (String)row.get("DISPLAY_NAME");
            if (title == null) {
               title = (String)row.get("REPORT_NAME");
            }

            favReport.put("NAME", instance.getString(title));
            row = dobj.getRow("FwReportsGroups", new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), row.get("GROUP_ID"), 0));
            row = dobj.getRow("FwReportsCategories", new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), row.get("CATEGORY_ID"), 0));
            favReport.put("ICON", row.get("ICON"));
            data.put(favReport);
         }
      }

      result.put("DATA", data);
      responseBuilder.setResponse(result);
      return 0;
   }

   public static int addFavorite(long userId, JSONObject reqJSONObject) throws Exception {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      long limit = Long.parseLong(ReportsUtil.getPropertyValue("FAVOURITES_LIMIT", 20).toString());
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwUserFavouriteReports"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwUserFavouriteReports", "USER_ID"), userId, 0));
      if (limit <= DBUtilHandler.getTotalCount(query)) {
         return 11061;
      } else {
         DataObject dobj = new WritableDataObject();
         Row row = new Row("FwUserFavouriteReports");
         row.set("USER_ID", userId);
         row.set("REPORT_ID", reportId);
         dobj.addRow(row);
         DBHandler.getPersistenceObject().update(dobj);
         return 0;
      }
   }

   public static int removeFavorite(long userId, JSONObject reqJSONObject) throws Exception {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      Criteria cri = new Criteria(Column.getColumn("FwUserFavouriteReports", "USER_ID"), userId, 0);
      cri = cri.and(new Criteria(Column.getColumn("FwUserFavouriteReports", "REPORT_ID"), reportId, 0));
      DBHandler.getPersistenceObject().delete(cri);
      return 0;
   }

   public static int setDefault(long userId, JSONObject reqJSONObject) throws JSONException, DataAccessException {
      if (CommonUtil.isDemo()) {
         return 7426;
      } else {
         long reportId = reqJSONObject.getLong("REPORT_ID");
         Criteria userIdCriteria = new Criteria(Column.getColumn("FwUserDefaultReports", "USER_ID"), userId, 0);
         Long existingCount = DBUtilHandler.getTotalCount("FwUserDefaultReports", userIdCriteria);
         if (existingCount > 0L) {
            UpdateQuery updateQuery = new UpdateQueryImpl("FwUserDefaultReports");
            updateQuery.setUpdateColumn("REPORT_ID", reportId);
            updateQuery.setCriteria(userIdCriteria);
            DBHandler.getPersistenceObject().update(updateQuery);
         } else {
            DataObject dobj = new WritableDataObject();
            Row row = new Row("FwUserDefaultReports");
            row.set("USER_ID", userId);
            row.set("REPORT_ID", reportId);
            dobj.addRow(row);
            DBHandler.getPersistenceObject().add(dobj);
         }

         return 0;
      }
   }

   public static int removeDefault(long userId, JSONObject reqJSONObject) throws JSONException, DataAccessException {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      Criteria cri = new Criteria(Column.getColumn("FwUserDefaultReports", "USER_ID"), userId, 0);
      cri = cri.and(new Criteria(Column.getColumn("FwUserDefaultReports", "REPORT_ID"), reportId, 0));
      DBHandler.getPersistenceObject().delete(cri);
      return 0;
   }
}
