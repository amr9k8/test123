package com.manageengine.ads.fw.common.search;

import com.manageengine.ads.fw.common.antlr.searchquery.SearchQueryEngine;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.search.handlers.TagHandler;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.util.Locale;
import java.util.TimeZone;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class SearchRequest {
   public static final int TABLE = 1;
   public static final int GRAPH = 2;
   public static final int TOP_LEAST = 3;
   private JSONObject request;
   private long startTime;
   private long endTime;
   private long limit;
   private long startIndex;
   private boolean isLimitRestricted = false;
   private String timeSlice;
   private TimeZone timeZone;
   private String dateTimeFormat;
   private String viewField;
   private String query;
   private HttpServletRequest httpServletRequest;
   private Object additionalParam = null;
   private long dateTimeFilter;
   private Object dayHours;
   private boolean isAsc = true;
   private int requestType = -1;

   public void setDayHours(Object dayHours) {
      this.dayHours = dayHours;
   }

   public Object getDayHours() {
      return this.dayHours;
   }

   public void setAdditionalParam(Object additionalParam) {
      this.additionalParam = additionalParam;
   }

   public Object getAdditionalParam() {
      return this.additionalParam;
   }

   public int getRequestType() {
      return this.requestType;
   }

   public SearchRequest(JSONObject request, HttpServletRequest httpServletRequest, int type) throws Exception {
      this.requestType = type;
      this.request = request;
      this.httpServletRequest = httpServletRequest;
      JSONObject date;
      if (request.get("DATE") instanceof JSONObject) {
         date = request.getJSONObject("DATE");
      } else {
         date = new JSONObject(request.optString("DATE", new JSONObject().toString()));
      }

      this.startTime = (Long)date.get("startTime");
      this.endTime = (Long)date.get("endTime");
      this.startIndex = request.optLong("FROM");
      this.dateTimeFilter = date.optLong("dateTimeFilter");
      this.limit = request.optLong("LIMIT", 10L);
      this.isAsc = request.optLong("SORT_TYPE", 0L) == 0L;
      this.timeSlice = date.optString("interval", null);
      this.timeZone = TimeZone.getTimeZone(request.optString("TIMEZONE", "Asia/Kolkata"));
      this.isLimitRestricted = request.optBoolean("isLimitRestricted", false);
      this.viewField = request.optString("VIEWFIELD", null);
      Long userId;
      if (request.has("USER_ID")) {
         userId = Long.parseLong(request.optString("USER_ID", null));
      } else {
         userId = UserHandler.getUserId();
      }

      Locale locale = I18NUtil.getDefaultLocale();
      if (httpServletRequest != null) {
         locale = httpServletRequest.getLocale();
      }

      JSONObject dateTimeFormat = PersonalizeUtil.getDateTimeFormat(userId, locale);
      this.dateTimeFormat = dateTimeFormat.optString("TIME_FORMAT", null);
      this.query = request.optString("QUERY", "");
      if (this.query.isEmpty()) {
         this.query = null;
      } else if (!SearchUtil.isUsingAlternativeDataSource()) {
         TagHandler tagHandler = new TagHandler();
         this.query = tagHandler.checkAndReplace(this.query);
         this.query = SearchUtil.quoteReplacement(this.query);
         this.query = SearchQueryEngine.translateToDSQuery(this.query);
      }
   }

   public boolean getIsLimitRestricted() {
      return this.isLimitRestricted;
   }

   public HttpServletRequest getHttpRequest() {
      return this.httpServletRequest;
   }

   public JSONObject getRequestJSON() {
      return this.request;
   }

   public String getViewField() {
      return this.viewField;
   }

   public Long getStartIndex() {
      return this.startIndex;
   }

   public void setStartIndex(Long startIndex) {
      this.startIndex = startIndex;
   }

   public long getStartDate() {
      return this.startTime;
   }

   public long getEndDate() {
      return this.endTime;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public String getDateTimeFormat() {
      return this.dateTimeFormat;
   }

   public String getTimeSlice() {
      return this.timeSlice;
   }

   public long getDateTimeFilter() {
      return this.dateTimeFilter;
   }

   public Long getLimit() {
      return this.limit;
   }

   public void setLimit(Long limit) {
      this.limit = limit;
   }

   public void setStringCriteria(String criteria) {
      this.query = criteria;
   }

   public String getStringCriteria() {
      if (this.query != null && this.query.isEmpty()) {
         this.query = null;
      }

      return this.query;
   }

   public boolean isAsc() {
      return this.isAsc;
   }
}
