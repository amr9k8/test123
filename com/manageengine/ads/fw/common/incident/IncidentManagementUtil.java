package com.manageengine.ads.fw.common.incident;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpClientUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.text.DateFormat;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.http.Header;
import org.apache.http.NoHttpResponseException;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentManagementUtil implements IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(IncidentManagementUtil.class.getName());
   private String toolName = "";
   private static String startDelimiter = "$";
   private static String endDelimiter = "";
   private static Boolean isReqEncrypted = null;

   public static IncidentManagementTicketDetailsAdapter getTicketHandlerObj() {
      IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;

      try {
         incidentManagementTicketDetailsAdapter = (IncidentManagementTicketDetailsAdapter)ObjectFactory.getInstance().getImpl("TICKET_HANDLER_CLASS", true);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.getTicketHandlerObj method : ", (Throwable)var2);
      }

      return incidentManagementTicketDetailsAdapter;
   }

   public static boolean checkAPIAccess(Long userId) throws Exception {
      return checkAPIAccess(userId, "CONFIGURE_TICKETING_TOOLS", null);
   }

   public static boolean checkAPIAccess(Long userId, String action, JSONObject requestBody) throws Exception {
      IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = getTicketHandlerObj();
      boolean hasAccess;
      if (incidentManagementTicketDetailsAdapter == null) {
         hasAccess = UserHandler.isAdmin();
      } else if (requestBody != null) {
         hasAccess = incidentManagementTicketDetailsAdapter.hasAccess(userId, action, requestBody);
      } else {
         hasAccess = incidentManagementTicketDetailsAdapter.hasAccess(userId, action);
      }

      return hasAccess;
   }

   public static ADSResourceBundle getResourceBundle(Long userId) {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(userId);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.getResourceBundle :", (Throwable)var3);
      }

      return rb;
   }

   public static ADSResourceBundle getResourceBundle(Locale locale) {
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle(locale);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.getResourceBundle :", (Throwable)var3);
      }

      return rb;
   }

   public static String getTestMessage(ADSResourceBundle rb) {
      return rb.getString("ads.incident.testconnection.message_prefix")
         + " "
         + rb.getString("ads.incident.testconnection.product_name")
         + ". "
         + rb.getString("ads.incident.testconnection.message_suffix");
   }

   public static String getTestSubject(ADSResourceBundle rb) {
      return rb.getString("ads.incident.testconnection.subject_prefix") + " " + rb.getString("ads.incident.testconnection.product_name") + ".";
   }

   public static String getProductName(ADSResourceBundle rb) {
      return rb.getString("ads.incident.testconnection.product_name");
   }

   public static void log(String message, String arg) {
      LOGGER.log(Level.INFO, message, arg);
   }

   public static void log(String message, Object[] arg) {
      LOGGER.log(Level.INFO, message, arg);
   }

   public static void log(String message, Exception e) {
      LOGGER.log(Level.INFO, message, (Throwable)e);
   }

   public static void log(String message) {
      LOGGER.log(Level.INFO, message);
   }

   public static void log(Level level, String message, String arg) {
      LOGGER.log(level, message, arg);
   }

   public static void log(Level level, String message, Object[] arg) {
      LOGGER.log(level, message, arg);
   }

   public static void log(Level level, String message, Object arg) {
      LOGGER.log(level, message, arg);
   }

   public static void log(Level level, String message, Exception e) {
      LOGGER.log(level, message, (Throwable)e);
   }

   public static void log(Level level, String message) {
      LOGGER.log(level, message);
   }

   public static String unescapeHTML(String key) {
      return StringEscapeUtils.unescapeHtml4(key);
   }

   public static void removeFromCache(String key) {
      if (CacheHandler.containsKey(key)) {
         CacheHandler.removeCache(key);
      }
   }

   public static Object getFromCache(String key) {
      return CacheHandler.containsKey(key) ? CacheHandler.get(key) : null;
   }

   public static void saveInCache(String key, Object value) {
      CacheHandler.put(key, value);
   }

   public static void saveInCache(String key, Object value, long timeOutInSec) {
      CacheHandler.put(key, value, timeOutInSec);
   }

   public static JSONObject saveConfigurationInDb(JSONObject testConnectionResponse, Map<String, Object> rowMap, String toolName) throws Exception {
      JSONObject response = new JSONObject();
      if (!testConnectionResponse.getBoolean("STATUS")) {
         response.put("STATUS", "CONNECTION_FAILED");
         response.put("MESSAGE", testConnectionResponse.optString("MESSAGE", null));
         return response;
      } else {
         DataObject dobj = getConfigDO(toolName);
         if (!dobj.containsTable("ADSIncidentManagementCenter")) {
            return response.put("STATUS", "UNABLE_TO_UPDATE");
         } else {
            if (dobj.containsTable("ADSIncidentToolConfiguration")) {
               Row detailsRow = dobj.getFirstRow("ADSIncidentToolConfiguration");
               response.put("PASSWORD", detailsRow.get("PASSWORD"));
               response.put("AUTHENTICATION", detailsRow.get("AUTHENTICATION"));
               deletePreviousIncidentConfiguration((Long)detailsRow.get("CONFIG_ID"));

               for (Entry<String, Object> row : rowMap.entrySet()) {
                  detailsRow.set(row.getKey(), row.getValue());
               }

               detailsRow.set("CONNECTION_STATUS", true);
               dobj.updateRow(detailsRow);
               updateConfigDO(dobj);
            } else {
               deletePreviousIncidentConfiguration(null);
               Row detailsRow = new Row("ADSIncidentToolConfiguration");
               Row toolRow = dobj.getFirstRow("ADSIncidentManagementCenter");

               for (Entry<String, Object> row : rowMap.entrySet()) {
                  detailsRow.set(row.getKey(), row.getValue());
               }

               dobj.addRow(detailsRow);
               updateConfigDO(dobj);
               Long configID = (Long)detailsRow.get("CONFIG_ID");
               Row r = new Row("ADSIncidentToolVsConfig");
               r.set("TOOL_ID", toolRow.get("TOOL_ID"));
               r.set("CONFIG_ID", configID);
               dobj.addRow(r);
               updateConfigDO(dobj);
            }

            return response.put("STATUS", "SUCCESS");
         }
      }
   }

   public static void deletePreviousIncidentConfiguration(Long configID) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSIncidentToolConfiguration");
         if (configID != null) {
            deleteQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidentToolConfiguration", "CONFIG_ID"), configID, 1));
         } else {
            deleteQuery.setCriteria(null);
         }

         ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence().delete(deleteQuery);
         removeFromCache("TICKETING_TOOL_CONFIGURATION_DATA");
         removeFromCache("TICKETING_TOOL_CUSTOM_HEADER_DATA");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured in IncidentManagementUtil.deletePreviousConfiguration Method : ", (Throwable)var2);
      }
   }

   public static DataObject getConfigDO(String toolName) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIncidentManagementCenter"));
      query.addSelectColumn(Column.getColumn("ADSIncidentManagementCenter", "*"));
      query.addSelectColumn(Column.getColumn("ADSIncidentToolVsConfig", "*"));
      query.addSelectColumn(Column.getColumn("ADSIncidentToolConfiguration", "*"));
      query.setCriteria(new Criteria(Column.getColumn("ADSIncidentManagementCenter", "TOOL_NAME"), toolName, 0));
      query.addJoin(new Join("ADSIncidentManagementCenter", "ADSIncidentToolVsConfig", new String[]{"TOOL_ID"}, new String[]{"TOOL_ID"}, 1));
      query.addJoin(new Join("ADSIncidentToolVsConfig", "ADSIncidentToolConfiguration", new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 1));
      return ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence().get(query);
   }

   public static DataObject updateConfigDO(DataObject dobj) throws Exception {
      return ObjectFactory.getInstance().getDBAdapter().getCachedWritePersistence().update(dobj);
   }

   public static String getSDPODDataCenter(String serverName) {
      String domain = serverName.substring(serverName.lastIndexOf(".") + 1);
      return domain.equalsIgnoreCase("com") ? "US" : domain.toUpperCase();
   }

   public static String getSDPODURL(String dataCenter) {
      switch (dataCenter) {
         case "US":
            return "sdpondemand.manageengine.com";
         case "EU":
            return "sdpondemand.manageengine.eu";
         case "IN":
            return "sdpondemand.manageengine.in";
         case "CN":
            return "servicedeskplus.cn";
         case "AU":
            return "servicedeskplus.net.au";
         case "JP":
            return "servicedeskplus.jp";
         case "CA":
            return "servicedeskplus.ca";
         case "UK":
            return "servicedeskplus.uk";
         case "SA":
            return "servicedeskplus.sa";
         default:
            return null;
      }
   }

   public static String getSDPODAuthenticationURL(String dataCenter) {
      switch (dataCenter) {
         case "US":
            return "accounts.zoho.com";
         case "EU":
            return "accounts.zoho.eu";
         case "IN":
            return "accounts.zoho.in";
         case "CN":
            return "accounts.zoho.com.cn";
         case "AU":
            return "accounts.zoho.com.au";
         case "JP":
            return "accounts.zoho.jp";
         case "CA":
            return "accounts.zohocloud.ca";
         case "UK":
            return "accounts.zoho.uk";
         case "SA":
            return "accounts.zoho.sa";
         default:
            return null;
      }
   }

   public static String getSDPODProtocol(String dataCenter) {
      return dataCenter.equalsIgnoreCase(CommonUtil.getDataCenter()) ? "HTTP" : "HTTPS";
   }

   public static String getAlarmsOneProtocol() {
      return "US".equalsIgnoreCase(CommonUtil.getDataCenter()) ? "HTTP" : "HTTPS";
   }

   public static void setMacroStartDelimiter(String delimiter) {
      startDelimiter = delimiter;
   }

   public static void setMacroEndDelimiter(String delimiter) {
      endDelimiter = delimiter;
   }

   public static void setMacroStartAndEndDelimiter(String delimiter) {
      endDelimiter = delimiter;
      startDelimiter = delimiter;
   }

   public static String replaceMacros(String template, JSONObject macroMap) {
      return replaceMacros(template, macroMap, "-");
   }

   public static String replaceMacros(String template, JSONObject macroMap, String placeholder) {
      String startDelimiterEscaped = "";
      String endDelimiterEscaped = "";
      StringBuffer buffer = new StringBuffer();
      if (!startDelimiter.isEmpty()) {
         startDelimiterEscaped = "\\" + startDelimiter;
      }

      if (!endDelimiter.isEmpty()) {
         endDelimiterEscaped = "\\" + endDelimiter;
      }

      String patternString = startDelimiterEscaped + "(\\w+)" + endDelimiterEscaped;
      Pattern pattern = Pattern.compile(patternString, 2);
      Matcher matcher = pattern.matcher(template);

      while (matcher.find()) {
         String match = matcher.group(1);
         String replacement = placeholder;
         if (macroMap.has(match) && !macroMap.get(match).toString().isEmpty()) {
            replacement = macroMap.get(match).toString();
         }

         matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
      }

      matcher.appendTail(buffer);
      return buffer.toString();
   }

   public static boolean toolMismatch(Long createdTicketToolId, Long configuredToolId) {
      return !configuredToolId.equals(createdTicketToolId);
   }

   public static HttpRequestBase setMethodParams(HttpRequestBase method, String contentType, String authorization) {
      return setMethodParams(10000, method, contentType, authorization);
   }

   public static HttpRequestBase setMethodParams(int timeOut, HttpRequestBase method, String contentType, String authorization) {
      method.setConfig(RequestConfig.custom().setSocketTimeout(timeOut).build());
      if (contentType != null) {
         method.setHeader("Content-Type", contentType);
      }

      if (authorization != null) {
         method.setHeader("Authorization", authorization);
      }

      return method;
   }

   public static IncidentTicketResponse createTicket(JSONObject macroMap, int numRetries) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADSIncidentToolConfiguration"));
         query.addSelectColumn(Column.getColumn("ADSIncidentToolConfiguration", "*"));
         query.addSelectColumn(Column.getColumn("ADSIncidentToolVsConfig", "*"));
         query.addSelectColumn(Column.getColumn("ADSIncidentManagementCenter", "*"));
         query.addJoin(new Join("ADSIncidentToolConfiguration", "ADSIncidentToolVsConfig", new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 1));
         query.addJoin(new Join("ADSIncidentToolVsConfig", "ADSIncidentManagementCenter", new String[]{"TOOL_ID"}, new String[]{"TOOL_ID"}, 1));
         DataObject configDataObject = CommonUtil.getCachedPersistence().get(query);
         response = createTicket(numRetries, configDataObject, macroMap, "", null, false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementUtil.createTicket method : ", (Throwable)var5);
      }

      return response;
   }

   public static JSONObject createTicket(
      JSONObject macroMap, String alertID, IncidentManagementTicketDetailsAdapter adapterClass, DataObject configuredToolDO, Boolean processResponse
   ) {
      IncidentTicketResponse response = createTicket(0, configuredToolDO, macroMap, alertID, adapterClass, processResponse);
      return response.getResponseJSON();
   }

   public static JSONObject createTicket(
      IncidentManagementInterface managerImpl,
      String toolName,
      JSONObject macroMap,
      String alertID,
      IncidentManagementTicketDetailsAdapter adapterClass,
      DataObject configuredToolDO,
      Boolean processResponse
   ) {
      IncidentTicketResponse response = createTicket(managerImpl, toolName, 0, configuredToolDO, macroMap, alertID, adapterClass, processResponse);
      return response.getResponseJSON();
   }

   public static IncidentTicketResponse createTicket(
      int numRetries,
      DataObject configDataObject,
      JSONObject macroMap,
      String alertID,
      IncidentManagementTicketDetailsAdapter adapterClass,
      Boolean processResponse
   ) {
      return createTicket(null, null, numRetries, configDataObject, macroMap, alertID, adapterClass, processResponse);
   }

   public static IncidentTicketResponse createTicket(
      IncidentManagementInterface managerImpl,
      String toolName,
      int numRetries,
      DataObject configDataObject,
      JSONObject macroMap,
      String alertID,
      IncidentManagementTicketDetailsAdapter adapterClass,
      Boolean processResponse
   ) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      try {
         if (configDataObject != null && !configDataObject.isEmpty()) {
            adapterClass = adapterClass == null ? getTicketHandlerObj() : adapterClass;
            if (managerImpl == null && toolName == null) {
               Row r = configDataObject.getFirstRow("ADSIncidentManagementCenter");
               WhitelistedReflectionHandler whitelist = new WhitelistedReflectionHandler();
               Class<?> implClass = whitelist.forName((String)r.get("IMPL_CLASS"), "", IncidentManagementInterface.class.getName());
               toolName = (String)r.get("TOOL_NAME");
               managerImpl = (IncidentManagementInterface)implClass.newInstance();
            }

            response = managerImpl.createTicket(configDataObject, macroMap, numRetries, processResponse, adapterClass);
            JSONObject responseJson = response.getResponseJSON();
            responseJson.put(
               "STATUS",
               response.getStatus()
                  ? IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS
                  : IncidentManagementStatus.IncidentManagementServerStatus.TICKET_CREATION_FAILED
            );
            JSONObject requestBody = new JSONObject();
            requestBody.put("alert_id", alertID);
            requestBody.put("integration_tool", toolName);
            requestBody.put("integration_type", "TICKETING_TOOL");
            responseJson.put("TICKET_REQUEST_BODY", requestBody.toString());
            response.setResponseJSON(responseJson);
         }
      } catch (DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "DataAccessException occurred in IncidentManagementUtil.createTicket method : ", (Throwable)var12);
      } catch (ClassNotFoundException var13) {
         LOGGER.log(Level.SEVERE, "ClassNotFoundException occurred in IncidentManagementUtil.createTicket method : ", (Throwable)var13);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.createTicket method : ", (Throwable)var14);
      }

      return response;
   }

   public static IncidentTicketResponse sendRequest(HttpRequestBase method, int numRetries, String toolName) throws JSONException, IOException {
      IncidentTicketResponse ticketResponse = new IncidentTicketResponse();
      String ticketResult = "";

      try {
         CloseableHttpResponse response = HttpClientUtil.getConcurrentHttpClientWithProxy().execute(method);
         Throwable var6 = null;

         IncidentTicketResponse var12;
         try {
            int statusCode = response.getStatusLine().getStatusCode();
            String httpEntity = response.getEntity() == null ? null : response.getEntity().toString();
            String contentType = httpEntity != null && (httpEntity == null || response.getEntity().getContentType() != null)
               ? response.getEntity().getContentType().toString()
               : null;
            ticketResponse.setStatusCode(statusCode);
            ticketResponse.setStatus(
               (contentType == null || contentType.contains("application/json"))
                  && (statusCode == 200 || statusCode == 202 || statusCode == 201 || statusCode == 204)
            );
            ticketResponse.setContentType(contentType == null ? "NO_CONTENT" : contentType);
            ticketResult = parseResponseBody(contentType, response);
            ticketResponse.setResponseHeaders(response.getAllHeaders());
            ticketResponse.setResponse(ticketResult);
            LOGGER.log(Level.FINE, "{0} Ticket Creation Response: {1}", new Object[]{toolName, ticketResponse.getResponse()});
            if (numRetries <= 0) {
               return ticketResponse;
            }

            if (!response.containsHeader("Retry-After")) {
               if (statusCode != 429 && statusCode != 503 && statusCode != 500) {
                  return ticketResponse;
               }

               return retryCreateTicket(method, numRetries, 5000L, toolName);
            }

            long retryAfterDuration = Integer.parseInt(response.getHeaders("Retry-After")[0].getValue()) * 1000L;
            var12 = retryCreateTicket(method, numRetries, retryAfterDuration, toolName);
         } catch (Throwable var26) {
            var6 = var26;
            throw var26;
         } finally {
            if (response != null) {
               if (var6 != null) {
                  try {
                     response.close();
                  } catch (Throwable var25) {
                     var6.addSuppressed(var25);
                  }
               } else {
                  response.close();
               }
            }
         }

         return var12;
      } catch (SocketTimeoutException | NoHttpResponseException | SocketException var28) {
         LOGGER.log(Level.SEVERE, "IOException occurred in " + toolName + " IncidentManagementUtil.sendRequest method : ", (Throwable)var28);
         HttpClientUtil.closeExpiredConnections();
         if (numRetries > 0) {
            return retryCreateTicket(method, numRetries, 1000L, toolName);
         }
      } catch (IOException var29) {
         HttpClientUtil.closeExpiredConnections();
         throw new IOException(var29);
      } catch (Exception var30) {
         LOGGER.log(Level.SEVERE, "Exception occurred in " + toolName + " IncidentManagementUtil.sendRequest method : ", (Throwable)var30);
      }

      return ticketResponse;
   }

   public static String parseResponseBody(String contentType, CloseableHttpResponse response) throws Exception {
      String ticketResult = "";
      if (contentType != null && !contentType.contains("application/json") && !contentType.contains("text/plain")) {
         if (!contentType.contains("text/html")) {
            LOGGER.log(Level.SEVERE, "Couldn't parse ticket response body.");
            throw new Exception("Couldn't parse ticket response body.");
         }

         try (BufferedReader br = new BufferedReader(new InputStreamReader(response.getEntity().getContent(), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();

            for (String x = br.readLine(); x != null; x = br.readLine()) {
               sb.append(x);
            }

            ticketResult = sb.toString();
         }
      } else {
         ticketResult = contentType == null ? new JSONObject().toString() : EntityUtils.toString(response.getEntity(), "UTF-8");
      }

      return ticketResult;
   }

   private static IncidentTicketResponse retryCreateTicket(HttpRequestBase method, int retryCount, long retryAfterDuration, String toolName) throws IOException {
      waitForRetry(retryCount, retryAfterDuration, 0.2, toolName);
      return sendRequest(method, retryCount - 1, toolName);
   }

   public static void waitForRetry(int retryCount, long retryAfterDuration, double jitterMultiplier, String toolName) {
      int jitter = (int)Math.ceil(Math.random() * retryAfterDuration * jitterMultiplier);
      long waitDuration = retryAfterDuration + jitter;
      LOGGER.log(Level.SEVERE, "Retrying {0} Ticket Creation. Retry Count: {1}. Wait Duration (ms): {2}", new Object[]{toolName, retryCount, waitDuration});
      sleep(waitDuration);
   }

   public static void sleep(long duration) {
      try {
         Thread.sleep(duration);
      } catch (InterruptedException var3) {
         LOGGER.log(Level.SEVERE, "InterruptedException occurred while retrying Ticket Creation: ", (Throwable)var3);
      }
   }

   public static JSONObject getTicketDetails(JSONObject requestBody) {
      JSONObject responseJson = null;

      try {
         boolean needToUpdateTicket = false;
         Long toolID = requestBody.getLong("TOOL_ID");
         IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = getTicketHandlerObj();
         DataObject dataObject = incidentManagementTicketDetailsAdapter.getUserTicketConfigData(null);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSIncidentManagementCenter");
            String className = (String)r.get("IMPL_CLASS");
            Long configuredToolId = (Long)r.get("TOOL_ID");
            String ticketDetailsResolved = null;
            if (toolMismatch(toolID, configuredToolId)) {
               responseJson = getExceptionMessageForTicket(
                  7425, IncidentManagementStatus.IncidentManagementClientStatus.TOOL_MISMATCH_MESSAGE.getMessage(), null
               );
               getResolvedTicketErrorData(responseJson);
               return responseJson;
            }

            WhitelistedReflectionHandler whitelist = new WhitelistedReflectionHandler();
            Class ticketingToolClass = whitelist.forName(className, "", IncidentManagementInterface.class.getName());
            IncidentManagementInterface imInterface = (IncidentManagementInterface)ticketingToolClass.newInstance();
            responseJson = imInterface.getTicket(requestBody, dataObject);
            JSONObject ticketIntegrationData = new JSONObject(responseJson.getString("integration_data"));
            if (IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS == responseJson.opt("STATUS")) {
               ticketDetailsResolved = (String)ticketIntegrationData.remove("details_resolved_arr");
               responseJson.put("integration_data", ticketIntegrationData.toString());
               needToUpdateTicket = true;
            } else {
               getResolvedTicketErrorData(responseJson);
               int statusCode = new JSONObject(ticketIntegrationData.getString("error")).optInt("status_code");
               if (statusCode == 404) {
                  needToUpdateTicket = true;
               }
            }

            if (needToUpdateTicket) {
               incidentManagementTicketDetailsAdapter.updateTicketDetails(responseJson, requestBody);
            }

            if (ticketDetailsResolved != null) {
               ticketIntegrationData.put("details", ticketDetailsResolved);
               responseJson.put("integration_data", ticketIntegrationData.toString());
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.getTicketDetails method : ", (Throwable)var15);
      }

      return responseJson;
   }

   public static JSONObject setStatusType(int statusCode, JSONObject obj) {
      switch (statusCode) {
         case 400:
            obj.put("type", "PLEASE CHECK THE DETAILS ENTERED ARE VALID");
            break;
         case 401:
            obj.put("type", "AUTHENTICATION FAILED");
            break;
         case 403:
            obj.put("type", "LICENSE EXPIRED");
            break;
         case 404:
            obj.put("type", "RESOURCE/DETAILS NOT FOUND.CHECK THE DETAILS ENTERED");
            break;
         case 500:
            obj.put("type", "INTERNAL SERVER ERROR");
            break;
         default:
            obj.put("type", "FAILED TO FETCH/UPDATE TICKET");
      }

      return obj;
   }

   public static JSONObject getExceptionMessageForTicket(String displayValue, String helpDocLink) {
      return getExceptionMessageForTicket(-1, displayValue, helpDocLink);
   }

   public static JSONObject getExceptionMessageForTicket(int statusCode, String displayValue, String helpDocLink) {
      JSONObject fullTicketDetails = new JSONObject();
      JSONObject ticketInfoDetails = new JSONObject();
      JSONObject ticketErrorDetails = new JSONObject();
      if (statusCode != -1) {
         ticketErrorDetails.put("status_code", statusCode);
         setStatusType(statusCode, ticketErrorDetails);
      }

      if (helpDocLink != null) {
         ticketErrorDetails.put("LINK", helpDocLink);
      }

      ticketErrorDetails.put("display_key", displayValue);
      ticketInfoDetails.put("error", ticketErrorDetails.toString());
      fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
      fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_UNABLE_TO_UPDATE);
      return fullTicketDetails;
   }

   public static JSONObject getTicketBody(String ticketID, String resourceURL, Long toolID) {
      return getTicketBody(ticketID, resourceURL, toolID, null);
   }

   public static JSONObject getTicketBody(String ticketID, String resourceURL, Long toolID, String dateFormat) {
      JSONObject ticketInfoDetails = new JSONObject();
      ticketInfoDetails.put("id", ticketID);
      ticketInfoDetails.put("url", resourceURL);
      ticketInfoDetails.put("tool_id", toolID);
      if (dateFormat != null) {
         ticketInfoDetails.put("date_format", dateFormat);
      }

      return ticketInfoDetails;
   }

   public static boolean checkAccessTokenExpired(int statusCode, String errorMsg, String expiredStatus) {
      return statusCode == 401 && expiredStatus.equals(errorMsg);
   }

   public static void addTicketResponseData(
      JSONArray ticketDetailsArray, JSONArray ticketDetailsResolvedArray, List<JSONObject> ticketDetails, Boolean isResolvedKeysNeeded, Long userId
   ) {
      ADSResourceBundle rb = getResourceBundle(userId);

      for (int ticketFieldNo = 0; ticketFieldNo < ticketDetails.size(); ticketFieldNo++) {
         JSONObject ticketField = ticketDetails.get(ticketFieldNo);
         String displayKey = ticketField.getString("display_key");
         String value = ticketField.optString("value");
         String utcTime = ticketField.optString("utc_time", null);
         value = value != null && value.length() > 0 ? value : "-";
         ticketField.put("value", value);
         if (utcTime != null && utcTime.length() == 0) {
            utcTime = "-";
            ticketField.put("utc_time", utcTime);
         }

         ticketDetailsArray.put(ticketField);
         if (isResolvedKeysNeeded && userId != null) {
            ticketField = new JSONObject(ticketField.toString());
            ticketField.put("display_key", rb.handleGetObject(displayKey).toString());
            ticketDetailsResolvedArray.put(ticketField);
         }
      }
   }

   public static String getReadableTimeFromUnixTime(String unixTime, Long userId, TimeZone timeZone, String userDateFormat) {
      if (unixTime.length() > 0 && userId != null) {
         Long milliseconds = Long.valueOf(unixTime);
         Date date = new Date(milliseconds);
         DateFormat formatter = new SimpleDateFormat(userDateFormat);
         formatter.setTimeZone(timeZone);
         unixTime = formatter.format(date);
      }

      return unixTime;
   }

   public static JSONArray resolveTicketDoc(JSONArray ticketDetailsArr, String dateFormat, Long userId, TimeZone timeZone, Locale locale) {
      JSONArray resolvedTicketDetailsArr = new JSONArray();
      ADSResourceBundle rb = getResourceBundle(userId);
      String userDateFormat = PersonalizeUtil.getDateTimeFormat(userId, locale, timeZone.toString()).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");

      for (int field = 0; field < ticketDetailsArr.length(); field++) {
         JSONObject ticketField = ticketDetailsArr.getJSONObject(field);
         String displayKey = ticketField.getString("display_key");
         ticketField.put("display_key", rb.handleGetObject(displayKey).toString());
         String unixTime = ticketField.optString("unix_time", null);
         String utcTime = ticketField.optString("utc_time", "-");
         if (unixTime != null) {
            ticketField.put("value", getReadableTimeFromUnixTime(unixTime, userId, timeZone, userDateFormat));
         } else if (!utcTime.equals("-")) {
            ticketField.put("value", convertUTCTimeZoneToLocal(utcTime, dateFormat, timeZone, userDateFormat));
         }

         resolvedTicketDetailsArr.put(ticketField);
      }

      return resolvedTicketDetailsArr;
   }

   public static String convertJIRATimeToNormalTime(String jiraTime) {
      jiraTime = jiraTime.contains("T") ? jiraTime.replace("T", " ") : jiraTime;
      return jiraTime.contains(".") && jiraTime.contains("+") ? jiraTime.substring(0, jiraTime.indexOf(".")) : jiraTime;
   }

   public static String convertUTCTimeZoneToLocal(String utcTime, String dateFormat, TimeZone timeZone, String userDateFormat) {
      String localTime = "";

      try {
         DateFormat utcFormat = new SimpleDateFormat(dateFormat);
         utcFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
         Date date = utcFormat.parse(utcTime);
         DateFormat personalizedDateFormat = new SimpleDateFormat(userDateFormat);
         personalizedDateFormat.setTimeZone(timeZone);
         localTime = personalizedDateFormat.format(date);
      } catch (Exception var8) {
         LOGGER.log(
            Level.SEVERE,
            "Exception occurred in IncidentManagementUtil.convertUTCTimeZoneToLocal method. Passed UTC Time: "
               + utcTime
               + " Date Format: "
               + dateFormat
               + " TimeZone : "
               + timeZone
               + " exception: ",
            (Throwable)var8
         );
         localTime = utcTime;
      }

      return localTime;
   }

   public static String getLocalTime(String time, String dateFormat, Long userId, TimeZone timeZone, String userDateFormat) {
      if (time.length() > 0 && userId != null) {
         time = convertUTCTimeZoneToLocal(time, dateFormat, timeZone, userDateFormat);
      }

      return time;
   }

   public static String getResponseHeaderValue(Header[] responseHeaders, String headerName) {
      for (int i = 0; i < responseHeaders.length; i++) {
         Header header = responseHeaders[i];
         if (header.getName().equals(headerName)) {
            return header.getValue();
         }
      }

      return null;
   }

   public static IncidentManagementOperationInterface getIncidentManagementOperationObj() {
      IncidentManagementOperationInterface handler = null;

      try {
         handler = (IncidentManagementOperationInterface)ObjectFactory.getInstance().getImpl("INCIDENT_MANAGEMENT_OPERATIONS_HANDLER", true);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in IncidentManagementUtil.getIncidentManagementOperationsObj method : ", (Throwable)var2);
      }

      return handler;
   }

   public static boolean isRequestEncrypted() {
      if (isReqEncrypted == null) {
         isReqEncrypted = Boolean.valueOf(ObjectFactory.getServiceProperty("product.request.isEncrypted", "true"));
      }

      return isReqEncrypted;
   }

   public static void getResolvedTicketErrorData(JSONObject ticketStatus) {
      JSONObject integrationData = new JSONObject(ticketStatus.get("integration_data").toString());
      String error = integrationData.optString("error", null);
      if (error != null) {
         JSONObject errorDetails = new JSONObject(error);
         ADSResourceBundle rb = getResourceBundle(UserHandler.getUserId());
         String displayKey = errorDetails.getString("display_key");
         String[] messageParts = displayKey.split("\\^&\\*@#");
         String errorValue = rb.getString(messageParts[0]);
         if (messageParts.length > 1) {
            List<String> arguments = new ArrayList<>();

            for (int i = 1; i < messageParts.length; i++) {
               arguments.add(rb.getString(messageParts[i]));
            }

            errorValue = MessageFormat.format(errorValue, arguments.toArray());
         }

         errorDetails.put("display_key", errorValue);
         integrationData.put("error", errorDetails.toString());
         ticketStatus.put("integration_data", integrationData.toString());
      }
   }

   public static String getResolvedMessage(String message) {
      ADSResourceBundle rb = getResourceBundle(UserHandler.getUserId());
      return rb.getString(message);
   }
}
