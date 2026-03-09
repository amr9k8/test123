package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleResult;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleResultController;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.onpremise.compliance.OnPremComplianceImpl;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.db.ComplianceDBUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComponentComplianceAnalyzerAPI {
   private static volatile ComponentComplianceAnalyzerAPI instance = null;
   public static final Logger LOGGER = Logger.getLogger(ComponentComplianceAnalyzerAPI.class.getName());
   public static final ExecutorService EXECUTOR_SERVICE = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());

   public static ComponentComplianceAnalyzerAPI getInstance() {
      if (instance == null) {
         synchronized (ComponentComplianceAnalyzerAPI.class) {
            if (instance == null) {
               instance = new ComponentComplianceAnalyzerAPI();
            }
         }
      }

      return instance;
   }

   public void getAnalysisResults(HttpServletRequest request, HttpServletResponse response) throws IOException, JSONException {
      JSONObject responseJSON = new JSONObject();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      if (request.getParameter("request") != null) {
         responseJSON = this.getAnalysisResults(new JSONObject(request.getParameter("request")));
      }

      requestHandler.writeResponse(responseJSON.toString());
   }

   public JSONObject getAnalysisResults(JSONObject requestJSON) throws JSONException {
      JSONObject responseJSON = new JSONObject();
      JSONObject ruleDetails = requestJSON.getJSONObject("ruleDetails");
      JSONArray selectedSources = ruleDetails.getJSONArray("selectedSources");
      responseJSON.put("STATUS", "FAILURE");
      responseJSON.put("selectedSources", selectedSources);

      try {
         WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
         ruleAnalyzerClassHandler.forName(this.getAnalyzerClassName(ruleDetails.getString("ruleName")), AbstractComponentComplianceAnalyzer.class.getName());
         AbstractComponentComplianceAnalyzer analyzerInterface = (AbstractComponentComplianceAnalyzer)ruleAnalyzerClassHandler.newInstance();
         analyzerInterface.getAnalysisResults(ruleDetails, responseJSON);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception at compliance analyzer getAnalysisResults : ", (Throwable)var7);
      }

      return responseJSON;
   }

   private String getAnalyzerClassName(String ruleName) throws DataAccessException {
      if (!CacheHandler.containsKey(ruleName)) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwRuleVsClassMapping"));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwRuleVsClassMapping", "RULE_NAME"), ruleName, 0));
         Iterator iterator = CommonUtil.getCachedPersistence().get(selectQuery).getRows("FwRuleVsClassMapping");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            CacheHandler.put(row.get("RULE_NAME").toString(), row.get("ANALYZER_CLASS_NAME").toString());
         }
      }

      return (String)CacheHandler.get(ruleName);
   }

   public void runAnalysis(HttpServletRequest request, HttpServletResponse response) throws IOException, JSONException {
      JSONObject responseJSON = this.runAnalysis(new JSONObject(request.getParameter("request")));
      response.getWriter().write(responseJSON.toString());
   }

   public JSONObject runAnalysis(JSONObject requestJSON) throws JSONException {
      JSONObject responseJSON = new JSONObject();
      responseJSON.put("STATUS", "SUCCESS");

      try {
         final Long productId = CommonUtil.getProductId(requestJSON.getString("PRODUCT_NAME"));
         final String scheduleName = requestJSON.getString("SCHEDULE_NAME");
         final JSONArray sourceList = requestJSON.getJSONArray("SOURCE_LIST");
         final String policyUniqueName = requestJSON.optString("POLICY_UNIQUE_NAME");
         final boolean isSameProductStorage = requestJSON.optBoolean("IS_SAME_PRODUCT_STORAGE", true);
         final String analyzerRuleName = requestJSON.optString("RULE_NAME");
         Long tempScheduleId = null;
         if (isSameProductStorage) {
            tempScheduleId = (Long)ComplianceDBUtil.getComplianceAnalyzerSchedulerRow(scheduleName).get("SCHEDULE_ID");
            ComplianceSchedulerUtil.updateScheduleStatus(null, policyUniqueName, tempScheduleId, "STARTED", System.currentTimeMillis(), null);
         }

         final Long scheduleId = tempScheduleId;
         Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
               try {
                  OnPremComplianceImpl onPremComplianceImpl = new OnPremComplianceImpl();
                  JSONObject reqJSONObject = new JSONObject();
                  if (isSameProductStorage) {
                     HashSet<String> successSourceList = ComponentComplianceAnalyzerAPI.this.getSuccessSourceList(scheduleId, policyUniqueName, sourceList);
                     String analysisStatus = "COMPLETED";
                     if (successSourceList.size() == 0) {
                        analysisStatus = "FAILED";
                     } else if (successSourceList.size() != sourceList.length()) {
                        analysisStatus = "PARTIALLY_COMPLETED";
                     }

                     reqJSONObject.put("STATUS", analysisStatus);
                     reqJSONObject.put("END_TIME", System.currentTimeMillis());
                  } else {
                     String analyzerClassName = ComponentComplianceAnalyzerAPI.this.getAnalyzerClassName(analyzerRuleName);
                     WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
                     ruleAnalyzerClassHandler.forName(analyzerClassName, AbstractComponentComplianceAnalyzer.class.getName());
                     AbstractComponentComplianceAnalyzer analyzerInterface = (AbstractComponentComplianceAnalyzer)ruleAnalyzerClassHandler.newInstance();
                     JSONObject analysisResult = analyzerInterface.runAnalysis(sourceList);
                     reqJSONObject.put("ANALYSIS_RESULT", analysisResult.toString());
                     reqJSONObject.put("IS_SAME_PRODUCT_STORAGE", false);
                  }

                  reqJSONObject.put("SCHEDULE_NAME", scheduleName);
                  reqJSONObject.put("POLICY_UNIQUE_NAME", policyUniqueName);
                  onPremComplianceImpl.updateComplianceScheduleHistory(productId, "UPDATE_COMPLIANCE_SCHEDULE_HISTORY", reqJSONObject, new Properties());
               } catch (Exception var7) {
                  ComponentComplianceAnalyzerAPI.LOGGER.log(Level.SEVERE, "Exception at compliance analyzer runAnalysis thread : ", (Throwable)var7);
               }
            }
         });
         EXECUTOR_SERVICE.execute(thread);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception at compliance analyzer runAnalysis : ", (Throwable)var12);
         responseJSON.put("STATUS", "FAILURE");
      }

      return responseJSON;
   }

   private HashSet<String> getSuccessSourceList(Long scheduleId, String policyUniqueName, JSONArray sourceList) throws Exception {
      HashMap<String, List<ComplianceRuleData>> analyzerVsRulesList = new HashMap<>();
      DataObject dataObject = ComplianceDBUtil.getComplianceAnalyzerScheduleDetailsDataObject(scheduleId, null, policyUniqueName);
      Iterator rulesIterator = dataObject.getRows("FwComplianceRules");

      while (rulesIterator.hasNext()) {
         Row rulesRow = (Row)rulesIterator.next();
         ComplianceRuleData complianceRuleData = new ComplianceRuleData(rulesRow, dataObject);
         String analyzerClassName = this.getAnalyzerClassName(complianceRuleData.getRuleName());
         List<ComplianceRuleData> ruleList;
         if (!analyzerVsRulesList.containsKey(analyzerClassName)) {
            ruleList = new ArrayList<>();
         } else {
            ruleList = analyzerVsRulesList.get(analyzerClassName);
         }

         ruleList.add(complianceRuleData);
         analyzerVsRulesList.put(analyzerClassName, ruleList);
      }

      HashSet<String> successSourceList = new HashSet<>();

      for (Entry<String, List<ComplianceRuleData>> analyzerVsRules : analyzerVsRulesList.entrySet()) {
         WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
         ruleAnalyzerClassHandler.forName(analyzerVsRules.getKey(), AbstractComponentComplianceAnalyzer.class.getName());
         AbstractComponentComplianceAnalyzer analyzerInterface = (AbstractComponentComplianceAnalyzer)ruleAnalyzerClassHandler.newInstance();
         List<ComplianceRuleResult> ruleResults = analyzerInterface.runAnalysis(analyzerVsRules.getValue(), sourceList);
         if (ruleResults.size() > 0) {
            successSourceList = ComplianceRuleResultController.saveComplianceRuleResults(ruleResults);
         }
      }

      return successSourceList;
   }
}
