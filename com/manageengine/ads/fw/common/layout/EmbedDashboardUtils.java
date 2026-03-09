package com.manageengine.ads.fw.common.layout;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EmbedDashboardUtils implements LayoutConstants {
   private static Logger out = Logger.getLogger("ADSLayoutLogger");

   public static JSONObject createEmbedLink(JSONObject params) throws BaseStatusCode {
      String accessToken = null;
      JSONObject result = new JSONObject();
      boolean isDashboard = params.getBoolean("isDashboard");
      String tableName = isDashboard ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      Long createdTime = ZonedDateTime.now(ZoneId.systemDefault()).toEpochSecond();
      Long expiryTime = 0L;
      int format = params.optInt("selectedExpiry", 0);
      if (format != 0) {
         if (params.getInt("expiryValue") < 0 || params.getInt("expiryValue") > (format == 1 ? 365 : (format == 2 ? 52 : 12))) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         int expiryDay = format == 1 ? 1 : (format == 2 ? 7 : 30);
         expiryTime = createdTime + expiryDay * params.getInt("expiryValue") * 86400;
      }

      try {
         DataObject dataObject = new WritableDataObject();
         Long refreshTime = params.optLong("refreshTime");
         if (refreshTime == 0L || refreshTime >= 60L && refreshTime <= 1440L) {
            if (params.has("UNIQUE_ID")) {
               Criteria criteria = new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), params.getLong("UNIQUE_ID"), 0);
               dataObject = CommonUtil.getPersistence().get(tableName, criteria);
               Row row = dataObject.getFirstRow(tableName);
               if (params.optBoolean("IS_REGENERATE_URL")) {
                  if (isLinkExpired((Long)row.get("EXPIRY_ON"))) {
                     throw BaseStatusCode.getBaseStatusCode(9006);
                  }

                  if (!getEmbedDashboardAdapter().isTokenRequired()) {
                     return getEmbedDashboardAdapter().regenerateUrl(row, isDashboard);
                  }

                  accessToken = Layout.generateAccessToken();
                  row.set("ACCESS_TOKEN", accessToken);
               } else {
                  row.set("EXPIRY_ON", expiryTime);
                  row.set("LINK_NAME", params.getString("linkName"));
                  row.set("TIME_RANGE", params.getInt("timeRange"));
                  row.set("REFRESH_INTERVAL", params.getLong("refreshTime"));
                  row.set("EXPIRY_UNIT", params.getInt("selectedExpiry"));
                  row.set("EXPIRY_VALUE", params.getInt("expiryValue"));
               }

               dataObject.updateRow(row);
               CommonUtil.getPersistenceLite().update(dataObject);
            } else {
               int limit = getEmbedDashboardAdapter().getCreationLimit();
               if (limit != 0) {
                  boolean maxLimit = checkCreationLimit(UserHandler.getUserId(), limit);
                  if (!maxLimit) {
                     throw BaseStatusCode.getBaseStatusCode(9007);
                  }
               }

               if (getEmbedDashboardAdapter().isTokenRequired()) {
                  accessToken = Layout.generateAccessToken();
               }

               Row row = new Row(tableName);
               row.set("CREATED_ON", createdTime);
               row.set("EXPIRY_ON", expiryTime);
               row.set("USER_ID", UserHandler.getUserId());
               row.set("LOCALE", I18NUtil.getLocale(I18NUtil.getLocaleId(UserHandler.getUserId())));
               row.set("ACCESS_TOKEN", accessToken);
               row.set("TAB_ID", params.getLong("tabId"));
               row.set("LINK_NAME", params.getString("linkName"));
               row.set("TIME_RANGE", params.getInt("timeRange"));
               row.set("EXPIRY_UNIT", params.getInt("selectedExpiry"));
               row.set("EXPIRY_VALUE", params.getInt("expiryValue"));
               row.set("REFRESH_INTERVAL", params.getLong("refreshTime"));
               if (!isDashboard) {
                  row.set("CONTAINER_ID", params.getLong("containerId"));
                  row.set("CONTAINER_NAME", params.optString("containerName"));
               }

               if (params.has("domain") && getEmbedDashboardAdapter().checkForDomainFilter(params)) {
                  row.set("DOMAIN_NAME", params.getString("DOMAIN_NAME"));
                  if (!params.getString("domain").equals("All_Domains")) {
                     row.set("DOMAIN_ID", params.getString("domain"));
                  }
               }

               dataObject.addRow(row);
               dataObject = CommonUtil.getPersistence().add(dataObject);
            }

            Row var18 = dataObject.getFirstRow(tableName);
            long uniqueId = (Long)var18.get("UNIQUE_ID");
            result.put("ID", uniqueId);
            result.put("ACCESS_TOKEN", accessToken);
            getEmbedDashboardAdapter().fillResponse(result);
            getEmbedDashboardAdapter().postProcess(params);
            return result;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (DataAccessException var13) {
         out.log(Level.INFO, "Exception occurred while get/add embed link", (Throwable)var13);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var14) {
         throw var14;
      }
   }

   public static boolean isLinkExpired(long expiryon) {
      long currentTime = ZonedDateTime.now(ZoneId.systemDefault()).toEpochSecond();
      return expiryon != 0L && currentTime > expiryon;
   }

   public static void deleteEmbedLink(JSONObject params) throws DataAccessException {
      boolean isDashboard = params.getString("tableName").equals("EmbedDashboardManageLinks");
      String tableName = isDashboard ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      Long[] uniqueId = JSONUtil.toLongArray(params.getJSONArray("UNIQUE_ID"));
      Criteria deleteCriteria = new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), uniqueId, 8);
      deleteCriteria = deleteCriteria.and(new Criteria(Column.getColumn(tableName, "USER_ID"), UserHandler.getUserId(), 0));
      CommonUtil.getPersistence().delete(deleteCriteria);
   }

   public static EmbedDashboardAdapter getEmbedDashboardAdapter() throws BaseStatusCode {
      try {
         return (EmbedDashboardAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_EMBED_IMPL_CLASS");
      } catch (Exception var1) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static JSONObject getI18NKeys(JSONObject params) throws Exception {
      JSONObject i18nKeys = new JSONObject();
      getEmbedDashboardAdapter().setParams(params);
      i18nKeys.put("i18nResource", new JSONObject(I18N.getInstance().getJSBundle(null)));
      return i18nKeys;
   }

   public static JSONObject getDefaultEmbedValues() throws Exception {
      JSONObject result = new JSONObject();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
      String timeRangeList = "[{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.today")
         + "},{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.yesterday")
         + "},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.last24hours")
         + "},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.last_seven_days")
         + "},{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.last_thirty_days")
         + "},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.this_month")
         + "},{\"SERVER_VALUE\":7,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.ember.date_range_picker.last_month")
         + "}]";
      String expiryList = "[{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.text.days")
         + "},{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.text.weeks")
         + "},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.text.months")
         + "},{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.text.never")
         + "}]";
      result.put("TimeRangeList", new JSONArray(timeRangeList));
      result.put("ExpiryList", new JSONArray(expiryList));
      return result;
   }

   public static JSONObject getCreatedUrls(JSONObject params) throws BaseStatusCode {
      JSONObject result = new JSONObject();
      JSONObject urlList = new JSONObject();
      Long Id = params.getLong("id");
      boolean isDashboard = params.getBoolean("isDashboard");
      String tableName = isDashboard ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      String columnName = isDashboard ? "TAB_ID" : "CONTAINER_ID";
      Criteria criteria = new Criteria(Column.getColumn(tableName, columnName), Id, 0);
      criteria = criteria.and(new Criteria(Column.getColumn(tableName, "USER_ID"), UserHandler.getUserId(), 0));
      SelectQuery selectQuery = new SelectQueryImpl(new Table(tableName));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "LINK_NAME"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "ACCESS_TOKEN"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "EXPIRY_ON"));
      selectQuery.setCriteria(criteria);

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject.isEmpty()) {
            result.put("history", false);
         } else {
            Iterator rows = dataObject.getRows(tableName);

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               JSONObject list = row.getAsJSON();
               if (!isLinkExpired((Long)row.get("EXPIRY_ON"))) {
                  urlList.put(String.valueOf(row.get("UNIQUE_ID")), list);
                  getEmbedDashboardAdapter().fillResponse(list);
               }
            }

            if (urlList.isEmpty()) {
               result.put("history", false);
            } else {
               result.put("urlList", urlList);
            }
         }

         return result;
      } catch (BaseStatusCode var13) {
         throw var13;
      } catch (DataAccessException var14) {
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static boolean checkCreationLimit(long userId, int limit) throws DataAccessException, BaseStatusCode {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addSelectColumn(Column.getColumn("AaaUser", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSEmbedDashboardDetails", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSEmbedDashboardDetails", "USER_ID"));
      Column distinctCountDashboardUQID = Column.getColumn("ADSEmbedDashboardDetails", "UNIQUE_ID").distinct().count();
      distinctCountDashboardUQID.setColumnAlias("dDashUQID");
      selectQuery.addSelectColumn(distinctCountDashboardUQID);
      selectQuery.addSelectColumn(Column.getColumn("ADSEmbedWidgetDetails", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSEmbedWidgetDetails", "USER_ID"));
      Column distinctCountWidgetUQID = Column.getColumn("ADSEmbedWidgetDetails", "UNIQUE_ID").distinct().count();
      distinctCountWidgetUQID.setColumnAlias("dWUQID");
      selectQuery.addSelectColumn(distinctCountWidgetUQID);
      Join userToDashboard = new Join("AaaUser", "ADSEmbedDashboardDetails", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1);
      Join userToWidget = new Join("AaaUser", "ADSEmbedWidgetDetails", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1);
      selectQuery.addJoin(userToDashboard);
      selectQuery.addJoin(userToWidget);
      Criteria userCriteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
      selectQuery.setCriteria(userCriteria);
      Connection connection = null;
      DataSet dataSet = null;
      int count = 0;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue("dDashUQID") + (Integer)dataSet.getValue("dWUQID");
         }
      } catch (Exception var16) {
         out.log(Level.INFO, "Exception occurred while getting sql connection/executing query for checkCreationLimit", (Throwable)var16);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return limit > count;
   }

   public static JSONObject getTimeRange(JSONObject params) throws BaseStatusCode {
      JSONObject timePeriod = new JSONObject();
      long StartTime = 0L;
      long EndTime = 0L;
      int timeRange = 0;
      ZoneId timeZoneId = params.has("productTimeZoneId") ? ZoneId.of(params.getString("productTimeZoneId")) : ZoneId.systemDefault();
      String tableName = params.getBoolean("isDashboard") ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      Criteria criteria = new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), params.getLong("uniqueId"), 0);

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, criteria);
         Row row = dataObject.getFirstRow(tableName);
         timeRange = Integer.parseInt(String.valueOf((Long)row.get("TIME_RANGE")));
      } catch (DataAccessException var12) {
         throw BaseStatusCode.getBaseStatusCode(7429);
      }

      switch (EmbedDashboardConstants.TimeRange.getType(timeRange)) {
         case Today:
            StartTime = ZonedDateTime.of(LocalDate.now(), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(LocalDate.now().plusDays(1L), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         case Yesterday:
            StartTime = ZonedDateTime.of(LocalDate.now().minusDays(1L), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(LocalDate.now(), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         case Last24hours:
            StartTime = LocalDateTime.now().minusHours(24L).atZone(timeZoneId).toInstant().toEpochMilli();
            EndTime = LocalDateTime.now().plusSeconds(1L).atZone(timeZoneId).toInstant().toEpochMilli();
            break;
         case Last7Days:
            StartTime = ZonedDateTime.of(LocalDate.now().minusDays(6L), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(LocalDate.now().plusDays(1L), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         case Thismonth:
            StartTime = ZonedDateTime.of(YearMonth.now().atDay(1), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(YearMonth.now().plusMonths(1L).atDay(1), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         case Last30Days:
            StartTime = ZonedDateTime.of(LocalDate.now().minusDays(29L), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(LocalDate.now().plusDays(1L), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         case Lastmonth:
            StartTime = ZonedDateTime.of(YearMonth.now().minusMonths(1L).atDay(1), LocalTime.MIDNIGHT, timeZoneId).toInstant().toEpochMilli();
            EndTime = ZonedDateTime.of(YearMonth.now().atDay(1), LocalTime.MIDNIGHT, timeZoneId).minusSeconds(1L).toInstant().toEpochMilli();
            break;
         default:
            StartTime = LocalDateTime.now().minusDays(1L).atZone(timeZoneId).toInstant().toEpochMilli();
            EndTime = LocalDateTime.now().atZone(timeZoneId).toInstant().toEpochMilli();
      }

      timePeriod.put("startTime", StartTime);
      timePeriod.put("endTime", EndTime);
      return timePeriod;
   }

   public static String getTimeRangeValue(Locale locale, int timeRange) throws Exception {
      ADSResourceBundle resourceBundle = locale != null ? I18N.getInstance().getBundle(locale) : I18N.getInstance().getBundle();
      switch (timeRange) {
         case 1:
            return resourceBundle.getString("ads.common.text.today");
         case 2:
            return resourceBundle.getString("ads.common.text.yesterday");
         case 3:
            return resourceBundle.getString("ads.common.text.last_24_hours");
         case 4:
            return resourceBundle.getString("ads.common.text.last_7_days");
         case 5:
            return resourceBundle.getString("ads.common.text.last_30_days");
         case 6:
            return resourceBundle.getString("ads.common.text.this_month");
         case 7:
            return resourceBundle.getString("ads.common.text.last_month");
         default:
            return null;
      }
   }

   public static void deleteAllEmbedLinksBasedOnUserIds(Set<Long> userIds) throws DataAccessException {
      String[] tableNames = new String[]{"ADSEmbedDashboardDetails", "ADSEmbedWidgetDetails"};

      for (String tableName : tableNames) {
         Criteria deleteCriteria = new Criteria(Column.getColumn(tableName, "USER_ID"), userIds.toArray(), 8);
         CommonUtil.getPersistence().delete(deleteCriteria);
      }
   }

   public static Set<Long> getEmbedDashboardRoleIds() throws BaseStatusCode {
      Set<Long> roleIds = new HashSet<>();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(new Table("ADSActions"));
         selectQuery.addJoin(new Join("ADSActions", "ADSRoleVsActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn("ADSRoleVsActions", "ACTION_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSRoleVsActions", "ROLE_ID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSActions", "ACTION_NAME"), "EMBED_DASHBOARD", 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null) {
            Iterator<?> iterator = dataObject.getRows("ADSRoleVsActions");

            while (iterator.hasNext()) {
               Row actionsRow = (Row)iterator.next();
               Long roleId = (Long)actionsRow.get("ROLE_ID");
               roleIds.add(roleId);
            }
         }

         return roleIds;
      } catch (DataAccessException var7) {
         out.log(Level.INFO, "Exception occurred while getting roleIds for 'EMBED_DASHBOARD' from ADSActions table", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static Long getEmbedDashboardActionId() throws DataAccessException {
      Long actionId = null;
      DataObject dataObject = CommonUtil.getPersistence().get("ADSActions", new Criteria(Column.getColumn("ADSActions", "ACTION_NAME"), "EMBED_DASHBOARD", 0));
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getFirstRow("ADSActions");
         actionId = (Long)row.get("ACTION_ID");
      }

      return actionId;
   }

   public static String getLinksDeleteResourceName(Object params) throws Exception {
      JSONObject uniqueIdJson = (JSONObject)params;
      ArrayList<String> linkNameList = new ArrayList<>();
      JSONArray uniqueIDArray = null;
      if (uniqueIdJson.has("UNIQUE_ID") && uniqueIdJson.opt("UNIQUE_ID") instanceof JSONArray) {
         uniqueIDArray = uniqueIdJson.getJSONArray("UNIQUE_ID");
      } else if (uniqueIdJson.optLong("UNIQUE_ID") != 0L) {
         uniqueIDArray = new JSONArray().put(uniqueIdJson.getLong("UNIQUE_ID"));
      }

      String tableName = uniqueIdJson.getBoolean("isDashboard") ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "LINK_NAME"));
      selectQuery.setCriteria(new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), uniqueIDArray.toList().toArray(), 8));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      if (dataObject != null && !dataObject.isEmpty()) {
         Iterator rows = dataObject.getRows(tableName);

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            linkNameList.add((String)row.get("LINK_NAME"));
         }
      }

      return linkNameList.size() > 1 ? linkNameList.toString() : linkNameList.get(0);
   }

   public static JSONObject getEmbedDetails(String accessToken, boolean isDashBoard) {
      JSONObject result = new JSONObject();

      try {
         String tableName = isDashBoard ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
         Criteria c = new Criteria(Column.getColumn(tableName, "ACCESS_TOKEN"), accessToken, 0);
         DataObject dO = CommonUtil.getPersistence().get(tableName, c);
         result = JSONUtil.getTableFirstRowAsJSON(dO, tableName);
         Locale locale = UserHandler.getUserAdapter().getLocale(result.getLong("USER_ID"));
         ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(locale) : I18N.getInstance().getBundle();
         String tabName = TabsHandler.getTabName(result.getLong("TAB_ID"), rb);
         result.put("TAB_NAME", tabName);
         result.put("TIME_RANGE", getTimeRangeValue(locale, result.getInt("TIME_RANGE")));
         if (!isDashBoard) {
            result.put("CONTAINER_NAME", rb.getString(WidgetsHandler.getContainerName(result.getLong("CONTAINER_ID"))));
         }

         result.put("isDashboard", isDashBoard);
         getEmbedDashboardAdapter().fillResponse(result);
      } catch (Exception var9) {
         out.log(Level.INFO, "", (Throwable)var9);
      }

      return result;
   }

   public static void removeEmbedWidget(Long tabId, Long containerId) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "TAB_ID"), tabId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "CONTAINER_ID"), containerId, 0));
      CommonUtil.getPersistence().delete(criteria);
   }

   public static String getUpdateLinkDetails(Object object) throws Exception {
      JSONObject params = (JSONObject)object;
      String tableName = params.getBoolean("isDashboard") ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "LINK_NAME"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "REFRESH_INTERVAL"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "TIME_RANGE"));
      selectQuery.setCriteria(new Criteria(Column.getColumn(tableName, "UNIQUE_ID"), params.getLong("UNIQUE_ID"), 0));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      JSONObject row = JSONUtil.getTableFirstRowAsJSON(dataObject, tableName);
      JSONObject result = new JSONObject();
      result.put("linkName", row.getString("LINK_NAME"));
      result.put("timeRange", getTimeRangeValue(null, row.getInt("TIME_RANGE")));
      result.put("refreshTime", row.getLong("REFRESH_INTERVAL"));
      return result.toString();
   }

   public static String getCreateLinkDetails(Object object) throws Exception {
      JSONObject params = (JSONObject)object;
      params.put("timeRange", getTimeRangeValue(null, params.getInt("timeRange")));
      return params.toString();
   }
}
