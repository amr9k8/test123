package com.manageengine.ads.fw.globalsearch;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Timestamp;
import java.util.Calendar;
import java.util.Iterator;
import java.util.ResourceBundle;
import java.util.concurrent.TimeUnit;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class GlobalSearchHandler implements GlobalSearchInterface {
   public void updateFavoritesSearch(JSONObject params, Long userId) {
      String adsSearchHistory = "ADSSearchHistory";

      try {
         Criteria crit = new Criteria(Column.getColumn(adsSearchHistory, "USER_ID"), userId, 0);
         crit = crit.and(Column.getColumn(adsSearchHistory, "MENU_NAME"), params.optString("MENU_NAME", null), 0);
         crit = crit.and(Column.getColumn(adsSearchHistory, "TAB_NAME"), params.optString("TAB_NAME", null), 0);
         crit = crit.and(Column.getColumn(adsSearchHistory, "SUBTAB_NAME"), params.optString("SUBTAB_NAME", null), 0);
         String report_id = null;
         if (params.has("REPORT_ID")) {
            crit = crit.and(Column.getColumn(adsSearchHistory, "REPORT_ID"), params.getInt("REPORT_ID"), 0);
            report_id = params.optString("REPORT_ID", null);
         }

         DataObject dob = CommonUtil.getPersistence().get(adsSearchHistory, crit);
         Row row = dob.getRow(adsSearchHistory);
         Long accessedTimeMillis = params.getLong("ACCESSED_TIME_MILLIS");
         Timestamp accessedTime = new Timestamp(accessedTimeMillis);
         if (row == null) {
            row = new Row(adsSearchHistory);
            row.set("USER_ID", userId);
            row.set("MENU_NAME", params.optString("MENU_NAME", null));
            row.set("TAB_NAME", params.optString("TAB_NAME", null));
            row.set("SUBTAB_NAME", params.optString("SUBTAB_NAME", null));
            row.set("REPORT_ID", report_id);
            row.set("SEARCH_COUNT", 1);
            row.set("SEARCH_COUNT_PER_DAY", 1);
            row.set("SEARCH_FREQUENCY", 90);
            row.set("LAST_ACCESSED_TIME", accessedTime);
            dob.addRow(row);
            CommonUtil.getPersistence().add(dob);
         } else {
            Long searchCount = (Long)row.get("SEARCH_COUNT");
            Double searchFrequency = (Double)row.get("SEARCH_FREQUENCY");
            Double searchCountPerDay = (Double)row.get("SEARCH_COUNT_PER_DAY");
            Long lastAccessedTimeMillis = ((Timestamp)row.get("LAST_ACCESSED_TIME")).getTime();
            Calendar cal1 = Calendar.getInstance();
            cal1.setTimeInMillis(lastAccessedTimeMillis);
            cal1.set(cal1.get(1), cal1.get(2), cal1.get(5), 0, 0, 0);
            Calendar cal2 = Calendar.getInstance();
            cal2.setTimeInMillis(accessedTimeMillis);
            cal2.set(cal2.get(1), cal2.get(2), cal2.get(5), 0, 0, 0);
            Double timeDiff = new Double((cal2.getTimeInMillis() - cal1.getTimeInMillis()) / TimeUnit.DAYS.toMillis(1L));
            row.set("LAST_ACCESSED_TIME", accessedTime);
            if (timeDiff > 0.0) {
               searchFrequency = Double.valueOf(searchFrequency * searchCount.longValue() + timeDiff) / (searchCount + 1L);
               searchCount = searchCount + 1L;
               row.set("SEARCH_COUNT", searchCount);
               row.set("SEARCH_FREQUENCY", searchFrequency);
            }

            searchCountPerDay = Double.valueOf(searchCountPerDay * searchCount.longValue() + 1.0) / searchCount.longValue();
            row.set("SEARCH_COUNT_PER_DAY", searchCountPerDay);
            dob.updateRow(row);
            CommonUtil.getPersistence().update(dob);
         }

         this.deleteOldSearchData();
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public void deleteOldSearchData() {
      try {
         DataObject dtObj = CommonUtil.getPersistence().get("ADSSearchHistory", (Criteria)null);
         Iterator itr = dtObj.getRows("ADSSearchHistory");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            Long lastAccessedTime = ((Timestamp)row.get("LAST_ACCESSED_TIME")).getTime();
            Long timeMillisBefore3Months = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(90L);
            Boolean isOld = lastAccessedTime < timeMillisBefore3Months;
            if (isOld) {
               dtObj.deleteRow(row);
               itr.remove();
            } else {
               Double searchFrequency = (Double)row.get("SEARCH_FREQUENCY");
               Long searchCount = new Double((lastAccessedTime - timeMillisBefore3Months) / (searchFrequency * TimeUnit.DAYS.toMillis(1L)) + 1.0).longValue();
               row.set("SEARCH_COUNT", searchCount);
               dtObj.updateRow(row);
            }
         }

         CommonUtil.getPersistence().update(dtObj);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public JSONObject getFavoriteSearches(ResourceBundle rb, Long userId, Long productId) {
      JSONObject favourites = new JSONObject();
      JSONArray recent = new JSONArray();
      JSONArray frequent = new JSONArray();

      try {
         String adsSearchHistory = "ADSSearchHistory";
         SelectQuery sq1 = new SelectQueryImpl(Table.getTable(adsSearchHistory));
         Criteria crit = new Criteria(Column.getColumn(adsSearchHistory, "USER_ID"), userId, 0);
         sq1.setCriteria(crit);
         sq1.addSelectColumn(Column.getColumn(null, "*"));
         sq1.addSortColumn(new SortColumn(Column.getColumn(adsSearchHistory, "LAST_ACCESSED_TIME"), false));
         sq1.setRange(new Range(0, 15));
         DataObject[] dtObj = new DataObject[]{CommonUtil.getPersistence().get(sq1), null};
         SelectQuery frequentSearchQuery = new SelectQueryImpl(Table.getTable(adsSearchHistory));
         frequentSearchQuery.setCriteria(crit);
         frequentSearchQuery.addSelectColumn(Column.getColumn(null, "*"));
         frequentSearchQuery.addSortColumn(new SortColumn(Column.getColumn(adsSearchHistory, "SEARCH_FREQUENCY"), true));
         frequentSearchQuery.addSortColumn(new SortColumn(Column.getColumn(adsSearchHistory, "SEARCH_COUNT_PER_DAY"), false));
         frequentSearchQuery.addSortColumn(new SortColumn(Column.getColumn(adsSearchHistory, "SEARCH_COUNT"), false));
         frequentSearchQuery.setRange(new Range(0, 15));
         dtObj[1] = CommonUtil.getPersistence().get(frequentSearchQuery);
         Iterator itr = dtObj[0].getRows("ADSSearchHistory");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject menuDetails = new JSONObject();
            menuDetails.put("MENU_NAME", (String)row.get("MENU_NAME"));
            menuDetails.put("TAB_NAME", (String)row.get("TAB_NAME"));
            menuDetails.put("SUBTAB_NAME", (String)row.get("SUBTAB_NAME"));
            if (row.get("REPORT_ID") != null) {
               menuDetails.put("REPORT_ID", (Long)row.get("REPORT_ID"));
            }

            recent.put(menuDetails);
         }

         itr = dtObj[1].getRows("ADSSearchHistory");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject menuDetails = new JSONObject();
            menuDetails.put("MENU_NAME", (String)row.get("MENU_NAME"));
            menuDetails.put("TAB_NAME", (String)row.get("TAB_NAME"));
            menuDetails.put("SUBTAB_NAME", (String)row.get("SUBTAB_NAME"));
            menuDetails.put("REPORT_ID", row.get("REPORT_ID"));
            frequent.put(menuDetails);
         }

         favourites.put("NEW_FEATURES", this.getNewFeatures(productId));
         favourites.put("RECENT_SEARCHES", recent);
         favourites.put("FREQUENT_SEARCHES", frequent);
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return favourites;
   }

   @Override
   public JSONArray getNewFeatures(Long productId) {
      JSONArray newFeatures = new JSONArray();

      try {
         String className = CommonUtil.getProductParamValue(productId, "GlobalSearchHandlerClass");
         Class cls = Class.forName(className);
         GlobalSearchInterface gs = (GlobalSearchInterface)cls.newInstance();
         newFeatures = gs.getNewFeatures(productId);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return newFeatures;
   }

   @Override
   public JSONArray getGlobalSearchData(HttpServletRequest request) {
      JSONArray arr = new JSONArray();

      try {
         new JSONObject(request.getParameter("params"));
         Long productId = CommonUtil.getProductId();
         String className = CommonUtil.getProductParamValue(productId, "GlobalSearchHandlerClass");
         Class cls = Class.forName(className);
         GlobalSearchInterface gs = (GlobalSearchInterface)cls.newInstance();
         arr = gs.getGlobalSearchData(request);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return arr;
   }
}
