package com.manageengine.ads.fw.common.reports.util;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.ReportValueInfo;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.reports.adapter.CustomReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.DataFetchAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsConsumerAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsHandlerInterface;
import com.manageengine.ads.fw.common.reports.adapter.ReportsQueryAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsResponseAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsScheduleAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsViewsAdapter;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ReportsFactory {
   private static ReportsFactory instance;
   private final HashMap<String, Class<?>> handlersCache = new HashMap<>();
   private static final Logger LOGGER = Logger.getLogger(ReportsFactory.class.getName());
   private static HashSet<String> reportsHandlersSafelist = new HashSet<>();
   private static HashMap<String, String> reportTypeHandler = new HashMap<>();
   private static JSONObject defaultImplMapping;

   public static ReportsFactory getInstance() throws DataAccessException, ClassNotFoundException {
      if (instance == null) {
         instance = new ReportsFactory();
      }

      return instance;
   }

   private ReportsFactory() throws ClassNotFoundException, DataAccessException {
      DataObject dataObject = DBHandler.getPersistenceLiteObject().get("FwReportsHandlers", (Criteria)null);
      if (!dataObject.isEmpty()) {
         Iterator<?> it = dataObject.getRows("FwReportsHandlers");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String handleClass = (String)row.get("HANDLER_CLASS");
            this.handlersCache.put((String)row.get("KEY"), Class.forName(handleClass));
         }
      }

      dataObject = DBHandler.getPersistenceLiteObject().get("FwReportsTypes", (Criteria)null);
      if (!dataObject.isEmpty()) {
         Iterator<?> it = dataObject.getRows("FwReportsTypes");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String handleClass = (String)row.get("HANDLER_CLASS");
            String reportType = (String)row.get("REPORT_TYPE");
            reportTypeHandler.put(reportType, handleClass);
         }
      }

      defaultImplMapping = new JSONObject(
         "{\"OUTER_FRAME_HANDLER\":\"com.manageengine.ads.fw.common.reports.handler.ReportsHandler\",\"INNER_FRAME_HANDLER\":\"com.manageengine.ads.fw.common.reports.handler.ReportsHandler\",}"
      );
   }

   private Class<?> getHandlerClass(String key) throws ClassNotFoundException, IllegalAccessException {
      Class<?> className = this.handlersCache.get(key);
      if (className == null && defaultImplMapping.has(key)) {
         className = Class.forName((String)defaultImplMapping.get(key), false, this.getClass().getClassLoader());
      }

      return className;
   }

   private Object getHandlerInstance(String key) throws InstantiationException, IllegalAccessException {
      try {
         Class<?> cls = this.getHandlerClass(key);
         return cls != null ? cls.newInstance() : null;
      } catch (ClassNotFoundException var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting handler class ", (Throwable)var3);
         return null;
      }
   }

   public ReportsQueryAdapter getOuterFrameQueryAdapter() throws Exception {
      return (ReportsQueryAdapter)this.getHandlerInstance("OUTER_FRAME_QUERY");
   }

   public ReportsQueryAdapter getOuterFrameDataObjectAdapter() throws Exception {
      return (ReportsQueryAdapter)this.getHandlerInstance("OUTER_FRAME_DATAOBJECT");
   }

   public ReportsResponseAdapter getOuterFrameDataAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_OUTER_FRAME_DATA");
   }

   public ReportsResponseAdapter getInnerFrameDataAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_INNER_FRAME_DATA");
   }

   public ReportsResponseAdapter getViewTabDataAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_VIEW_TAB_DATA");
   }

   public ReportsResponseAdapter getTopLeastDataAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_TOP_LEAST_DATA");
   }

   public ReportsResponseAdapter pinToDashboardAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("PIN_TO_DASHBOARD");
   }

   public ReportsResponseAdapter getCriteriaFieldsAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_CRITERIA_FIELDS");
   }

   public ReportsResponseAdapter getFilterFieldsAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_FILTER_FIELDS");
   }

   public ReportsResponseAdapter addRemoveFieldsAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("ADD_REMOVE_FIELDS");
   }

   public ReportsResponseAdapter getFieldsAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("GET_FIELDS");
   }

   public ReportsResponseAdapter getSaveFieldsAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("SAVE_FIELDS");
   }

   public ReportsScheduleAdapter getScheduleReportDataAdapter() throws Exception {
      return (ReportsScheduleAdapter)this.getHandlerInstance("REPORT_SCHEDULE_DATA");
   }

   public ReportsAdapter getReportsAdapter() throws Exception {
      return (ReportsAdapter)this.getHandlerInstance("REPORTS_ADAPTER");
   }

   public ReportsConsumerAdapter getReportsConsumerAdapter() throws Exception {
      return (ReportsConsumerAdapter)this.getHandlerInstance("REPORTS_CONSUMER_ADAPTER");
   }

   public ReportsResponseAdapter customReportsResponseAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("CUSTOM_REPORTS_ADAPTER");
   }

   public ReportsQueryAdapter customReportsQueryAdapter() throws Exception {
      return (ReportsQueryAdapter)this.getHandlerInstance("CUSTOM_REPORTS_ADAPTER");
   }

   public ReportsQueryAdapter predefinedReportsFilterQueryAdapter() throws Exception {
      return (ReportsQueryAdapter)this.getHandlerInstance("PREDEFINED_REPORT_FILTER");
   }

   public ReportsResponseAdapter saveUserFieldsResponseAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("SAVE_USER_FIELDS");
   }

   public ReportsResponseAdapter getReportsViewsResponseAdapter() throws Exception {
      return (ReportsResponseAdapter)this.getHandlerInstance("REPORTS_VIEWS_ADAPTER");
   }

   public ReportsViewsAdapter getReportsViewsAdapter() throws Exception {
      return (ReportsViewsAdapter)this.getHandlerInstance("REPORTS_VIEWS_ADAPTER");
   }

   public ReportsFieldInfo getReportsFieldInfoHandlerClass() throws Exception {
      return (ReportsFieldInfo)this.getHandlerInstance("REPORTS_FIELD_INFO");
   }

   public ReportValueInfo getReportsValueInfoHandlerClass() throws Exception {
      return (ReportValueInfo)this.getHandlerInstance("REPORTS_VALUE_INFO");
   }

   public DataFetchAdapter getDataFetchAdapter(String handlerClassName) throws Exception {
      return (DataFetchAdapter)this.getHandlerInstance(handlerClassName);
   }

   public ReportsHandlerInterface getOuterFrameHandlerAdapter() throws Exception {
      return (ReportsHandlerInterface)this.getHandlerInstance("OUTER_FRAME_HANDLER");
   }

   public ReportsHandlerInterface getInnerFrameHandlerAdapter() throws Exception {
      return (ReportsHandlerInterface)this.getHandlerInstance("INNER_FRAME_HANDLER");
   }

   public ReportsFieldInfo getreportsfieldsinfo() throws Exception {
      return (ReportsFieldInfo)this.getHandlerInstance("INNER_FRAME_HANDLER");
   }

   public String getReportTypeHandler(String reportType) throws Exception {
      return reportTypeHandler.get(reportType);
   }

   public Object getReportDataFetchHandler(Long reportId) throws Exception {
      Map<Long, String> reportVsDataFetchhandler = (Map<Long, String>)CacheHandler.get("REPORT_VS_DATA_FETCH_HANDLER");
      if (reportVsDataFetchhandler == null || reportsHandlersSafelist.isEmpty()) {
         reportVsDataFetchhandler = new HashMap<>();
         DataObject dataObject = DBHandler.getPersistence().get("FwReportsVsDataFetchHandler", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator<?> it = dataObject.getRows("FwReportsVsDataFetchHandler");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String handlerClass = (String)row.get("HANDLER_CLASS");
               reportVsDataFetchhandler.put((Long)row.get("REPORT_ID"), handlerClass);
               reportsHandlersSafelist.add(handlerClass);
            }
         }

         CacheHandler.put("REPORT_VS_DATA_FETCH_HANDLER", reportVsDataFetchhandler);
      }

      String handlerClass = reportVsDataFetchhandler.get(reportId);
      return handlerClass != null ? new WhitelistedReflectionHandler().forName(handlerClass, reportsHandlersSafelist).newInstance() : null;
   }

   public CustomReportsAdapter getCustomReportsAdapter() throws Exception {
      return (CustomReportsAdapter)this.getHandlerInstance("CUSTOM_REPORTS_ADAPTER");
   }

   public Object getViewExportHandler(Long viewId) throws DataAccessException, InstantiationException, IllegalAccessException {
      return this.getHandlerInstance((String)ViewsUtil.getViewTypeDetails(viewId, "HANDLER_CLASS"));
   }

   public Object getReportExportHandler(Long reportId) throws DataAccessException, InstantiationException, IllegalAccessException {
      return this.getHandlerInstance((String)ReportsUtil.getReportTypeDetails(reportId, "HANDLER_CLASS"));
   }

   public Object getHandlerInstanceOrDefault(String key, String defaultClass, String interfaceClass) throws IllegalAccessException, InstantiationException, ClassNotFoundException {
      Object instance = this.getHandlerInstance(key);
      if (instance == null && !defaultClass.isEmpty()) {
         instance = new WhitelistedReflectionHandler().forName(defaultClass, "", interfaceClass).newInstance();
      }

      return instance;
   }
}
