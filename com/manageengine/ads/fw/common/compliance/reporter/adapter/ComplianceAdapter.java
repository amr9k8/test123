package com.manageengine.ads.fw.common.compliance.reporter.adapter;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.export.handler.ComplianceExportData;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import org.json.JSONException;
import org.json.JSONObject;

public interface ComplianceAdapter {
   boolean isProductActivated(Long var1);

   boolean isOperationAuthorized(Object var1, String var2, ResponseBuilder var3, long var4);

   void addOrUpdateSchedule(Long var1, JSONObject var2, Locale var3, ResponseBuilder var4) throws BaseStatusCode;

   void deleteSchedule(Long var1, JSONObject var2, ResponseBuilder var3) throws BaseStatusCode;

   void deleteScheduleOnComplianceDelete(Long var1);

   void getScheduleInfo(Long var1, JSONObject var2, ResponseBuilder var3) throws BaseStatusCode;

   void enableDisableSchedule(Long var1, JSONObject var2, ResponseBuilder var3) throws BaseStatusCode, JSONException;

   boolean getComponentAvailability(HashMap<String, HashSet<Long>> var1, ArrayList<Long> var2, JSONObject var3, Locale var4) throws JSONException;

   boolean isProductRunning(Long var1);

   JSONObject getCategoryCriteria(Long var1, JSONObject var2, Locale var3) throws Exception;

   boolean isFeatureSupportedByProduct(Long var1, boolean var2, boolean var3);

   void trackExportStatus(ComplianceExportData var1, ExportAdapter var2) throws Exception;

   void percentageAnalysis(long var1, boolean var3, boolean var4);

   boolean analyzerPercentageCalculation(long var1, boolean var3);

   void postExportProcess(ComplianceExportData var1);

   JSONObject getComplianceData(Long var1, String var2, JSONObject var3, Properties var4, OutputStream var5);

   void postManagerProcess(JSONObject var1);

   void createAnalysisSchedule(JSONObject var1);

   String getProductURL(Long var1);

   boolean isProductIntegrated(Long var1);

   boolean isChildProdCompRunning(Long var1, JSONObject var2, long var3);

   boolean hasChildComponents(Long var1);

   String getTimeZone(String var1, Long var2, Locale var3);

   void addAdditionalFieldDetails(long var1, JSONObject var3);

   JSONObject getAnalyzerScheduleDetails(long var1);

   void saveHistoryAndSendMail(ComplianceExportData var1);

   boolean isSecurityPostureRestricted(JSONObject var1);

   void addDocumentToExport(Long var1, ComplianceExportData var2, String var3);

   void setExportLoadingMessage(Long var1, String var2);

   void trackModuleUsage(ClientRequestHandler var1);

   JSONObject getPolicyCreatedByData(Object var1, Map<Column, Object> var2, Map<Object, Object> var3) throws Exception;

   String getCompliancePolicyExtensionIcon(String var1, String var2);
}
