package com.manageengine.ads.fw.common.search.datamodel;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logsourceconfig.SearchTopLeastDataHandlerAdapter;
import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import com.manageengine.ads.fw.common.queryexecutor.QueryResult;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.SearchRequest;
import com.manageengine.ads.fw.common.search.adapters.SearchCustomizationAdapter;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TopLeastDataModel implements SearchDataModel {
   private static final Logger LOGGER = Logger.getLogger(TopLeastDataModel.class.getName());

   @Override
   public JSONObject getClientData(SearchRequest request) throws Exception {
      return this.getData(request, false, true, true);
   }

   @Override
   public JSONObject getExportData(SearchRequest request) throws Exception {
      boolean isTop = request.getRequestJSON().optBoolean("IS_TOP_DATA");
      return this.getData(request, true, isTop, !isTop);
   }

   private JSONObject getData(SearchRequest request, boolean isExportData, boolean isTopData, boolean isLeastData) throws Exception {
      QueryExecutor queryExecutor = SearchDataFactory.getSearchQueryExecutorImpl(false);
      queryExecutor.clear();
      queryExecutor.setLogType(ObjectFactory.getServiceProperty("ads.zlogs.logtype", null));
      String reqCriteria = request.getStringCriteria();
      queryExecutor.setCriteria(reqCriteria);
      if (reqCriteria == null || SearchUtil.couldSearchApiUsed(reqCriteria)) {
         queryExecutor.setApiName("/searchApi");
      }

      queryExecutor.setRange(request.getStartIndex(), request.getLimit());
      queryExecutor.setDate(request.getStartDate(), request.getEndDate());
      queryExecutor.setTimeZone(request.getTimeZone());
      queryExecutor.setDayHours(request.getDayHours());
      long aggregrationLimit = 10L;
      SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(false);
      if (searchCustomizationAdapter != null) {
         aggregrationLimit = searchCustomizationAdapter.getTopNRowsRange();
      }

      JSONObject topLeastData = new JSONObject();
      String exportType = request.getRequestJSON().optString("EXPORT_TYPE", "pdf");
      SearchTopLeastDataHandlerAdapter topLeastHandler = SearchDataFactory.getTopLeastDataHandlerImpl();
      topLeastHandler.setAggregation(queryExecutor, aggregrationLimit, request.getViewField());
      Map<String, String> mapObj = topLeastHandler.getObjFieldMap(request.getViewField());
      if (isTopData) {
         queryExecutor.setSortCriteria("_count", false);
         QueryResult topResponse = queryExecutor.execute();
         if (!topResponse.isSuccess()) {
            JSONObject respJson = topResponse.getContent();
            LOGGER.log(Level.FINE, "Result Url : {0}", respJson);
            int statusCode = respJson.optInt("ErrorCode");
            String errorMessage = respJson.optString("Message");
            JSONObject clientResponse = new JSONObject();
            if (statusCode == 100 && "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED".equals(errorMessage)) {
               clientResponse.put("THROTTLES_LIMIT_EXCEEDED", true);
            } else {
               clientResponse.put("showNoDataMessage", true);
            }

            return clientResponse;
         }

         JSONObject topData = topResponse.getContent();
         topLeastData.put("TOPDATA", this.formatTopLeastData(request, topData, isExportData, exportType, mapObj));
      }

      if (isLeastData) {
         queryExecutor.setSortCriteria("_count", true);
         QueryResult leastResponse = queryExecutor.execute();
         if (!leastResponse.isSuccess()) {
            JSONObject respJson = new JSONObject(leastResponse.getContent());
            LOGGER.log(Level.FINE, "Result Url : {0}", respJson);
            int statusCode = respJson.optInt("ErrorCode");
            String errorMessage = respJson.optString("Message");
            JSONObject clientResponse = new JSONObject();
            if (statusCode == 100 && "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED".equals(errorMessage)) {
               clientResponse.put("THROTTLES_LIMIT_EXCEEDED", true);
            } else {
               clientResponse.put("showNoDataMessage", true);
            }

            return clientResponse;
         }

         JSONObject leastData = leastResponse.getContent();
         topLeastData.put("LEASTDATA", this.formatTopLeastData(request, leastData, isExportData, exportType, mapObj));
      }

      return topLeastData;
   }

   private JSONObject formatTopLeastData(SearchRequest request, JSONObject data, boolean isExportData, String exportType, Map<String, String> mapObj) throws Exception {
      DecimalFormat twoDigit = new DecimalFormat("0.00");
      JSONObject formattedData = new JSONObject();
      String field = request.getViewField();
      List<List<JSONObject>> rows = new ArrayList<>();
      JSONArray exportData = new JSONArray();
      List<String> columns = new ArrayList<>();
      columns.add(field);
      columns.add("count");
      formattedData.putOpt("COLUMN", columns);
      if (data.optInt("ErrorCode") != 0) {
         LOGGER.log(Level.INFO, "Data with ErrorCode: {0}", data);
         if (isExportData) {
            formattedData.put("ROWS", exportData);
         } else {
            formattedData.putOpt("ROWS", rows);
         }

         return formattedData;
      } else {
         long numFound = data.getLong("numFound");
         JSONArray zlResponseValues = data.getJSONArray("tableValues");
         if (isExportData && "csv".equalsIgnoreCase(exportType)) {
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
            String csvData = "\""
               + resourceBundle.handleGetObject("FIELD").toString()
               + "\",\""
               + resourceBundle.handleGetObject("COUNT").toString()
               + "\",\""
               + resourceBundle.handleGetObject("PERCENT").toString()
               + "\",";
            exportData.put(new JSONObject().put("data", csvData));
         }

         for (int i = 0; i < zlResponseValues.length(); i++) {
            JSONObject zlResponseValue = zlResponseValues.getJSONObject(i);
            Object fieldValue = zlResponseValue.opt("_zlf_" + field);
            if (fieldValue == null) {
               fieldValue = zlResponseValue.get(field).toString();
            }

            long count = zlResponseValue.getLong("count");
            String percent = twoDigit.format((double)zlResponseValue.getLong("count") / numFound * 100.0);
            SearchTopLeastDataHandlerAdapter searchHandler = SearchDataFactory.getTopLeastDataHandlerImpl();
            String onClickValue = searchHandler.getOnClickValue(zlResponseValue, field, mapObj);
            JSONObject obj = new JSONObject();
            if (isExportData) {
               if ("csv".equalsIgnoreCase(exportType)) {
                  String csvData = "\"" + fieldValue + "\",\"" + count + "\",\"" + percent + "\",";
                  exportData.put(new JSONObject().put("data", csvData));
               } else {
                  obj.put("FIELD", fieldValue);
                  obj.put("COUNT", count);
                  obj.put("PERCENT", percent);
                  exportData.put(obj);
               }
            } else {
               List<JSONObject> fieldData = new ArrayList<>();
               obj.put("FIELD", field);
               obj.put("KEY", field);
               obj.put("VALUE", fieldValue);
               if (onClickValue != null) {
                  obj.put("ONCLICKVALUE", onClickValue);
               }

               fieldData.add(obj);
               obj = new JSONObject();
               obj.put("VALUE", count);
               fieldData.add(obj);
               obj = new JSONObject();
               obj.put("PERCENT", percent);
               fieldData.add(obj);
               rows.add(fieldData);
            }
         }

         if (isExportData) {
            formattedData.put("ROWS", exportData);
         } else {
            formattedData.putOpt("ROWS", rows);
         }

         return formattedData;
      }
   }
}
