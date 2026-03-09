package com.manageengine.ads.fw.common.reports.util;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.adapter.DataFetchAdapter;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DataFetchUtil {
   private static final Logger LOGGER = Logger.getLogger(DataFetchUtil.class.getName());

   public static JSONObject getReportData(Long reportId, ClientRequestHandler requestHandler) throws Exception {
      Long[] timeTaken = new Long[4];

      JSONObject var10;
      try {
         DataFetchAdapter dataFetchAdapter = getDataFetchAdapter((String)ReportsUtil.getReportTypeDetails(reportId, "HANDLER_CLASS"));
         Long startTime = System.currentTimeMillis();
         Object reportsData = dataFetchAdapter.getReportsData(reportId, requestHandler);
         Long endTime = System.currentTimeMillis();
         timeTaken[0] = endTime - startTime;
         Object query = dataFetchAdapter.constructQuery(reportsData);
         Long var17 = System.currentTimeMillis();
         timeTaken[1] = var17 - endTime;
         Object response = dataFetchAdapter.executeQuery(query, reportsData);
         endTime = System.currentTimeMillis();
         timeTaken[2] = endTime - var17;
         JSONObject result = dataFetchAdapter.transform(response, reportsData);
         Long var19 = System.currentTimeMillis();
         timeTaken[3] = var19 - endTime;
         var10 = result;
      } finally {
         LOGGER.log(
            Level.INFO,
            "Time taken to load reportsData is {0} ms, to construct query is {1} ms, to execute query is {2} ms and to transform response is {3} ms",
            timeTaken
         );
      }

      return var10;
   }

   public static JSONObject getViewTabData(Long reportId, Long viewTabId, ClientRequestHandler requestHandler) throws Exception {
      Long[] timeTaken = new Long[4];

      JSONObject var11;
      try {
         DataFetchAdapter dataFetchAdapter = getDataFetchAdapter((String)ViewsUtil.getViewTypeDetails(viewTabId, "HANDLER_CLASS"));
         Long startTime = System.currentTimeMillis();
         Object reportsData = dataFetchAdapter.getReportsData(reportId, viewTabId, requestHandler);
         Long endTime = System.currentTimeMillis();
         timeTaken[0] = endTime - startTime;
         Object query = dataFetchAdapter.constructQuery(reportsData);
         Long var18 = System.currentTimeMillis();
         timeTaken[1] = var18 - endTime;
         Object response = dataFetchAdapter.executeQuery(query, reportsData);
         endTime = System.currentTimeMillis();
         timeTaken[2] = endTime - var18;
         JSONObject result = dataFetchAdapter.transform(response, reportsData);
         Long var20 = System.currentTimeMillis();
         timeTaken[3] = var20 - endTime;
         var11 = result;
      } finally {
         LOGGER.log(
            Level.INFO,
            "Time taken to load reportsData is {0} ms, to construct query is {1} ms, to execute query is {2} ms and to transform response is {3} ms",
            timeTaken
         );
      }

      return var11;
   }

   public static JSONObject getViewTabData(Long reportId, Long viewTabId, JSONObject requestJSON) throws Exception {
      Long[] timeTaken = new Long[4];

      JSONObject var11;
      try {
         DataFetchAdapter dataFetchAdapter = getDataFetchAdapter((String)ViewsUtil.getViewTypeDetails(viewTabId, "HANDLER_CLASS"));
         Long startTime = System.currentTimeMillis();
         Object reportsData = dataFetchAdapter.getReportsData(reportId, viewTabId, requestJSON);
         Long endTime = System.currentTimeMillis();
         timeTaken[0] = endTime - startTime;
         Object query = dataFetchAdapter.constructQuery(reportsData);
         Long var18 = System.currentTimeMillis();
         timeTaken[1] = var18 - endTime;
         Object response = dataFetchAdapter.executeQuery(query, reportsData);
         endTime = System.currentTimeMillis();
         timeTaken[2] = endTime - var18;
         JSONObject result = dataFetchAdapter.transform(response, reportsData);
         Long var20 = System.currentTimeMillis();
         timeTaken[3] = var20 - endTime;
         var11 = result;
      } finally {
         LOGGER.log(
            Level.INFO,
            "Time taken to load reportsData is {0} ms, to construct query is {1} ms, to execute query is {2} ms and to transform response is {3} ms",
            timeTaken
         );
      }

      return var11;
   }

   public static JSONObject getReportData(Long reportId, JSONObject requestJSON) throws Exception {
      Long[] timeTaken = new Long[4];

      JSONObject var10;
      try {
         DataFetchAdapter dataFetchAdapter = getDataFetchAdapter((String)ReportsUtil.getReportTypeDetails(reportId, "HANDLER_CLASS"));
         Long startTime = System.currentTimeMillis();
         Object reportsData = dataFetchAdapter.getReportsData(reportId, requestJSON);
         Long endTime = System.currentTimeMillis();
         timeTaken[0] = endTime - startTime;
         Object query = dataFetchAdapter.constructQuery(reportsData);
         Long var17 = System.currentTimeMillis();
         timeTaken[1] = var17 - endTime;
         Object response = dataFetchAdapter.executeQuery(query, reportsData);
         endTime = System.currentTimeMillis();
         timeTaken[2] = endTime - var17;
         JSONObject result = dataFetchAdapter.transform(response, reportsData);
         Long var19 = System.currentTimeMillis();
         timeTaken[3] = var19 - endTime;
         var10 = result;
      } finally {
         LOGGER.log(
            Level.INFO,
            "Time taken to load reportsData is {0} ms, to construct query is {1} ms, to execute query is {2} ms and to transform response is {3} ms",
            timeTaken
         );
      }

      return var10;
   }

   public static JSONObject getTopLeastData(Long reportId, String field, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      DataFetchAdapter dataFetchAdapter = getDataFetchAdapter(ViewsUtil.getViewTypeHandler("TOPLEAST"));
      result.put("TOPDATA", getTopData(dataFetchAdapter, reportId, field, requestHandler));
      result.put("LEASTDATA", getLeastData(dataFetchAdapter, reportId, field, requestHandler));
      return result;
   }

   public static JSONObject getTopData(DataFetchAdapter dataFetchAdapter, Long reportId, String field, ClientRequestHandler requestHandler) throws Exception {
      ADSResourceBundle instance = I18N.getInstance().getBundle();
      Object reportsData = dataFetchAdapter.getReportsData(reportId, field, requestHandler, true);
      Object query = dataFetchAdapter.constructQuery(reportsData);
      Object response = dataFetchAdapter.executeQuery(query, reportsData);
      JSONObject topDataResponse = dataFetchAdapter.transform(response, reportsData);
      String name = topDataResponse.optString("NAME", instance.getString("ads.top.values"));
      topDataResponse.put("NAME", name);
      topDataResponse.put("FIELD_DISPLAY_NAME", instance.getString(field.toUpperCase()));
      return topDataResponse;
   }

   public static JSONObject getLeastData(DataFetchAdapter dataFetchAdapter, Long reportId, String field, ClientRequestHandler requestHandler) throws Exception {
      ADSResourceBundle instance = I18N.getInstance().getBundle();
      Object reportsData = dataFetchAdapter.getReportsData(reportId, field, requestHandler, false);
      Object query = dataFetchAdapter.constructQuery(reportsData);
      Object response = dataFetchAdapter.executeQuery(query, reportsData);
      JSONObject leastDataResponse = dataFetchAdapter.transform(response, reportsData);
      String name = leastDataResponse.optString("NAME", instance.getString("ads.least.values"));
      leastDataResponse.put("NAME", name);
      leastDataResponse.put("FIELD_DISPLAY_NAME", instance.getString(field.toUpperCase()));
      return leastDataResponse;
   }

   public static DataFetchAdapter getDataFetchAdapter(String handlerClassName) throws Exception {
      ReportsFactory reportsFactory = ReportsFactory.getInstance();

      DataFetchAdapter instance;
      try {
         instance = (DataFetchAdapter)Class.forName(handlerClassName, false, DataFetchUtil.class.getClassLoader()).newInstance();
      } catch (ClassNotFoundException | IllegalAccessException var4) {
         instance = reportsFactory.getDataFetchAdapter(handlerClassName);
      }

      return instance;
   }

   public static DataFetchAdapter getDataFetchAdapter(Long reportId, Long viewId) throws Exception {
      String className;
      if (viewId != null) {
         className = (String)ViewsUtil.getViewTypeDetails(viewId, "HANDLER_CLASS");
      } else {
         className = (String)ReportsUtil.getReportTypeDetails(reportId, "HANDLER_CLASS");
      }

      return getDataFetchAdapter(className);
   }
}
