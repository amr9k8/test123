package com.manageengine.ads.fw.common.search.datamodel;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.Field;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldHandler;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import com.manageengine.ads.fw.common.queryexecutor.QueryResult;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.SearchRequest;
import com.manageengine.ads.fw.common.search.adapters.LogSearchFormattingAdapter;
import com.manageengine.ads.fw.common.search.handlers.FieldSelectionHandler;
import com.manageengine.ads.fw.common.search.handlers.TagHandler;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TableDataModel implements SearchDataModel {
   private static final Logger LOGGER = Logger.getLogger(TableDataModel.class.getName());

   @Override
   public JSONObject getClientData(SearchRequest request) throws Exception {
      return this.getData(request, SearchUtil.isTagEnabled(), false);
   }

   @Override
   public JSONObject getExportData(SearchRequest request) throws Exception {
      return this.getData(request, false, true);
   }

   public JSONObject getData(SearchRequest request, boolean isTagEnabled, boolean isExportData) throws Exception {
      JSONObject searchReq = request.getRequestJSON();
      boolean restSearch = searchReq.optBoolean("REST_SEARCH");
      boolean bulkSearch = searchReq.optBoolean("BULK_SEARCH");
      String bulkSearchReqID = searchReq.optString("REQUEST_ID");
      boolean responseTypeClient = searchReq.optString("response_type", "client").equalsIgnoreCase("client");
      QueryExecutor queryExecutor = SearchDataFactory.getSearchQueryExecutorImpl(true);
      queryExecutor.setLogType(ObjectFactory.getServiceProperty("ads.zlogs.logtype", null));
      if (!isExportData) {
         queryExecutor.setSortCriteria(SearchDataFactory.getSearchConfigProperty("ads.search.fields.time.field"), request.isAsc());
      }

      if (bulkSearch && !bulkSearchReqID.isEmpty()) {
         queryExecutor.setRequestID(bulkSearchReqID);
         queryExecutor.setRange(request.getStartIndex(), request.getLimit());
         queryExecutor.setApiName("/searchRestExport");
      } else {
         String reqCriteria = request.getStringCriteria();
         queryExecutor.setCriteria(reqCriteria);
         queryExecutor.setRange(request.getStartIndex(), request.getLimit());
         queryExecutor.setDate(request.getStartDate(), request.getEndDate());
         queryExecutor.setTimeZone(request.getTimeZone());
         queryExecutor.setDayHours(request.getDayHours());
         queryExecutor.setExportId(request.getRequestJSON().optLong("EXPORT_ID"));
         if (bulkSearch) {
            queryExecutor.setApiName("/searchRestExport");
         } else if (restSearch) {
            queryExecutor.setApiName("/searchRestApi");
         } else if (isExportData) {
            queryExecutor.setApiName("/searchexportV2");
         } else if (reqCriteria == null || SearchUtil.couldSearchApiUsed(reqCriteria)) {
            queryExecutor.setApiName("/searchApi");
         }
      }

      SelectQueryImpl fieldsLogtypesQuery = new SelectQueryImpl(new Table("ADSFields"));
      fieldsLogtypesQuery.addJoin(new Join("ADSFields", "ADSLogTypeVsFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      fieldsLogtypesQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSLogTypes", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
      fieldsLogtypesQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      fieldsLogtypesQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      fieldsLogtypesQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      fieldsLogtypesQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      fieldsLogtypesQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
      fieldsLogtypesQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      fieldsLogtypesQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      DataObject fieldsLogtypesDO = LogtypeFieldUtil.getDataObject(fieldsLogtypesQuery);
      QueryResult response = queryExecutor.execute();
      if (bulkSearch && bulkSearchReqID.isEmpty()) {
         return response.getContent();
      } else if (response.isSuccess()) {
         JSONObject result = response.getContent();
         String exportType = request.getRequestJSON().optString("EXPORT_TYPE", "pdf");
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
         HashMap<String, String> i18nKeyValuePair = new HashMap<>();
         HashSet allFieldsOfSelectedLogTypes = null;
         Map logtypeServerVsClientValueMap;
         Map fieldHashMap;
         FieldSelectionHandler fieldSelectionHandler;
         if (request.getAdditionalParam() == null) {
            LogtypeFieldHandler logtypeFieldHandler = new LogtypeFieldHandler();
            logtypeServerVsClientValueMap = logtypeFieldHandler.getAllLogtypeServerVsClientValueMap(fieldsLogtypesDO);
            fieldHashMap = logtypeFieldHandler.getFormattedFieldDetails(fieldsLogtypesDO);
            fieldSelectionHandler = new FieldSelectionHandler();
            if (isExportData && SearchUtil.isFsEnabled() && "csv".equalsIgnoreCase(exportType)) {
               Object logTypes = request.getRequestJSON().opt("LOGTYPE");
               JSONArray logTypesArray = null;
               if (logTypes instanceof JSONArray) {
                  logTypesArray = (JSONArray)logTypes;
               } else if (logTypes instanceof String) {
                  logTypesArray = new JSONArray((String)logTypes);
               }

               allFieldsOfSelectedLogTypes = fieldSelectionHandler.getAllFieldsOfSelectedLogTypes(logTypesArray, fieldsLogtypesDO);
            }

            JSONObject cache = new JSONObject();
            cache.putOpt("logtypeServerVsClientValueMap", logtypeServerVsClientValueMap);
            cache.putOpt("fieldHashMap", fieldHashMap);
            cache.put("fieldSelectionHandler", fieldSelectionHandler);
            cache.putOpt("allFieldsOfSelectedLogTypes", allFieldsOfSelectedLogTypes);
            request.setAdditionalParam(cache);
         } else {
            JSONObject cache = (JSONObject)request.getAdditionalParam();
            logtypeServerVsClientValueMap = (Map)cache.opt("logtypeServerVsClientValueMap");
            fieldHashMap = (Map)cache.opt("fieldHashMap");
            fieldSelectionHandler = (FieldSelectionHandler)cache.opt("fieldSelectionHandler");
            allFieldsOfSelectedLogTypes = (HashSet)cache.opt("allFieldsOfSelectedLogTypes");
         }

         boolean formCsvHeader = request.getStartIndex() == 1L;
         StringBuilder csvHeader = new StringBuilder();
         JSONArray logsArray = new JSONArray();
         JSONArray logs = result.getJSONArray("docs");
         TagHandler tagHandler = new TagHandler();
         i18nKeyValuePair.put("message", (String)adsResourceBundle.handleGetObject("message"));
         LogSearchFormattingAdapter searchImpl = SearchDataFactory.getSearchFormattingImpl(true);

         for (int i = 0; i < logs.length(); i++) {
            JSONObject log = logs.getJSONObject(i);
            JSONArray logFieldsArray = new JSONArray();
            StringBuilder data = new StringBuilder();
            JSONObject dataJson = new JSONObject();
            if (isTagEnabled) {
               JSONObject tags = new JSONObject();
               tags.put("TAGS", tagHandler.addTags(log));
               tags.put("hide", true);
               tags.put("isKeyClickable", false);
               tags.put("isValueClickable", false);
               logFieldsArray.put(tags);
            }

            if (log.has("message")) {
               String message = log.optString("message").replaceAll("\\u0000", "");
               log.put("message", message);
               if (isExportData || restSearch) {
                  List<String> fields = fieldSelectionHandler.getSelectedLogTypeFields(log);
                  if (fields == null || fields.contains("message")) {
                     String key = responseTypeClient ? i18nKeyValuePair.get("message") : "message";
                     if (restSearch) {
                        dataJson.put(key, message);
                     } else if ("pdf".equalsIgnoreCase(exportType)) {
                        data.append(key).append(" : ").append(message).append("\n");
                     } else {
                        if (formCsvHeader) {
                           csvHeader.append("\"").append(key).append("\",");
                        }

                        data.append("\"").append(message).append("\",");
                     }
                  }
               }
            }

            if (log.has("_zl_timestamp")) {
               log.put("time", log.getLong("_zl_timestamp"));
            }

            Iterator iterator;
            if (SearchUtil.isFsEnabled()) {
               if (isExportData && "csv".equalsIgnoreCase(exportType) && allFieldsOfSelectedLogTypes != null) {
                  iterator = allFieldsOfSelectedLogTypes.iterator();
               } else {
                  iterator = fieldSelectionHandler.getSelectedFieldsIterator(log);
               }
            } else {
               iterator = log.keys();
            }

            while (iterator.hasNext()) {
               JSONObject fieldValue = new JSONObject();
               String key = (String)iterator.next();
               if (!"message".equals(key) || !isExportData && !SearchDataFactory.MESSAGE_HIDDEN_LOGTYPES.contains(log.getString("hosttype"))) {
                  String value = "-";
                  if (log.has("_zlf_" + key)) {
                     value = log.get("_zlf_" + key).toString();
                  } else if (log.has(key)) {
                     value = log.get(key).toString();
                  }

                  if (!key.contains("_zl_")) {
                     fieldValue.put("key", key);
                     fieldValue.put("value", value);
                     Field field = (Field)fieldHashMap.get(key.toUpperCase());
                     if (field == null) {
                        field = (Field)fieldHashMap.get(key);
                     }

                     String displayName;
                     if (field != null) {
                        fieldValue.put("clientID", field.getEsTypeClientID());
                        fieldValue.put("runTimeType", field.getRunTimeType());
                        fieldValue.put("esType", field.getEsType());
                        if (!field.isPredefinedField() || !responseTypeClient) {
                           displayName = field.getDisplayName();
                        } else if (!i18nKeyValuePair.containsKey(key)) {
                           displayName = (String)adsResourceBundle.handleGetObject(key);
                           i18nKeyValuePair.put(key, displayName);
                        } else {
                           displayName = i18nKeyValuePair.get(key);
                        }
                     } else if (responseTypeClient) {
                        if (!i18nKeyValuePair.containsKey(key)) {
                           displayName = (String)adsResourceBundle.handleGetObject(key);
                           i18nKeyValuePair.put(key, displayName);
                        } else {
                           displayName = i18nKeyValuePair.get(key);
                        }
                     } else {
                        displayName = key;
                     }

                     fieldValue.put("displayName", displayName);
                     searchImpl.modifyLogField(fieldValue, request, logtypeServerVsClientValueMap, log, isExportData);
                     if (!isExportData && !restSearch) {
                        logFieldsArray.put(fieldValue);
                     } else if (!fieldValue.optBoolean("hide")) {
                        if (restSearch) {
                           dataJson.put(fieldValue.optString("displayName", "-"), fieldValue.optString("value", "-"));
                        } else if ("pdf".equalsIgnoreCase(exportType)) {
                           data.append(fieldValue.optString("displayName", "-")).append(" : ").append(fieldValue.optString("value", "-")).append("    ");
                        } else {
                           if (formCsvHeader) {
                              csvHeader.append("\"").append(fieldValue.optString("displayName", "-")).append("\",");
                           }

                           data.append("\"").append(fieldValue.optString("value", "-")).append("\",");
                        }
                     }
                  }
               }
            }

            if (restSearch) {
               logsArray.put(dataJson);
            } else if (isExportData) {
               if ("pdf".equalsIgnoreCase(exportType)) {
                  logsArray.put(new JSONObject().put("message", data.toString()));
               } else {
                  if (formCsvHeader) {
                     logsArray.put(new JSONObject().put("data", csvHeader.toString()));
                     formCsvHeader = false;
                  }

                  logsArray.put(new JSONObject().put("data", data.toString()));
               }
            } else {
               if (log.has("log_uuid")) {
                  JSONObject fieldValue = new JSONObject();
                  fieldValue.put("hide", true);
                  fieldValue.put("isKeyClickable", false);
                  fieldValue.put("isValueClickable", false);
                  fieldValue.put("key", "log_uuid");
                  fieldValue.put("value", log.optString("log_uuid"));
                  logFieldsArray.put(fieldValue);
               }

               if (log.has("rawlog_ns")) {
                  JSONObject fieldValue = new JSONObject();
                  fieldValue.put("hide", true);
                  fieldValue.put("isKeyClickable", false);
                  fieldValue.put("isValueClickable", false);
                  fieldValue.put("key", "RAWLOG_NS");
                  fieldValue.put("value", log.getString("rawlog_ns"));
                  logFieldsArray.put(fieldValue);
               }

               logsArray.put(logFieldsArray);
            }
         }

         JSONObject clientResponse = new JSONObject();
         clientResponse.put("ROWS", logsArray);
         if (!request.getIsLimitRestricted()) {
            clientResponse.put("COUNT", result.optLong("numFound", 0L));
         } else {
            clientResponse.put("COUNT", request.getLimit());
         }

         return clientResponse;
      } else {
         LOGGER.log(Level.INFO, "Error Response: {0}", response.getContent());
         JSONObject respJson = new JSONObject(response.getContent());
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
   }
}
