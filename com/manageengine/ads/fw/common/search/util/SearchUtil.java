package com.manageengine.ads.fw.common.search.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.antlr.searchquery.SearchQueryEngine;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.criteria.CriteriaUtil;
import com.manageengine.ads.fw.common.customcomponent.CustomComponentsHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.Field;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.adapters.LogSearchInitialDataAdapter;
import com.manageengine.ads.fw.common.search.adapters.SearchCustomizationAdapter;
import com.manageengine.ads.fw.common.search.constants.SearchTableConstants;
import com.manageengine.ads.fw.common.search.handlers.SaveSearchHandler;
import com.manageengine.ads.fw.common.search.handlers.TagHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class SearchUtil {
   private static final Logger LOGGER = Logger.getLogger(SearchUtil.class.getName());
   private static Map customComponentDetails;
   private static JSONObject predefinedLogTypeData;
   public static final Pattern LOCATE_SPL_CHAR = Pattern.compile("[\\s@#*()&=+}|><\\\\$-/:-?{-~!\"^_`]");

   private static JSONObject getCustomComponentDetails() throws Exception {
      if (customComponentDetails == null) {
         customComponentDetails = new CustomComponentsHandler().getCustomComponents("SEARCH");
      }

      LogSearchInitialDataAdapter dataAdapter = SearchDataFactory.getSearchInitialDataImpl();
      JSONObject componentsdetails = new JSONObject();

      for (Object renderTo : customComponentDetails.keySet()) {
         JSONObject componentDetail = new JSONObject();
         String componentName = (String)customComponentDetails.get(renderTo);
         componentDetail.put("NAME", componentName);
         componentDetail.put("DATA", dataAdapter.getCustomComponentData((String)renderTo));
         componentDetail.put("PARAMS", "");
         componentsdetails.put((String)renderTo, componentDetail);
      }

      return componentsdetails;
   }

   public static JSONObject getLogtypesAndFields() throws Exception {
      LOGGER.log(Level.INFO, "Getting log type and fields");
      JSONObject logTypeData = new JSONObject();
      Criteria logtypeJoinCriteria = new Criteria(
         Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), Column.getColumn("ADSLogTypeFieldValueOptions", "MAP_ID"), 0
      );
      SelectQuery logTypeFieldsQuery = new SelectQueryImpl(new Table("ADSLogTypes"));
      logTypeFieldsQuery.addJoin(new Join("ADSLogTypes", "ADSLogTypeVsFields", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
      logTypeFieldsQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      logTypeFieldsQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      logTypeFieldsQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      logTypeFieldsQuery.addJoin(new Join("ADSFields", "ADSFieldsVsValueProviders", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      logTypeFieldsQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSLogTypeFieldValueOptions", logtypeJoinCriteria, 1));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSLogTypeFieldValueOptions", "*"));
      logTypeFieldsQuery.addSelectColumn(Column.getColumn("ADSFieldsVsValueProviders", "*"));
      List<SortColumn> sortColumns = new ArrayList<>();
      sortColumns.add(new SortColumn("ADSLogTypes", "PRIORITY", true));
      sortColumns.add(new SortColumn("ADSFields", "FIELD_ID", true));
      logTypeFieldsQuery.addSortColumns(sortColumns);
      DataObject logTypeDO = SearchDataFactory.getLogTypeCacheImpl().getDataObject(logTypeFieldsQuery);
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      if (predefinedLogTypeData == null) {
         getPredefinedLogTypeData(logTypeDO);
      }

      JSONArray allLogTypes = new JSONArray(predefinedLogTypeData.get("ALL_LOGTYPES").toString());
      logTypeData.put("ALL_LOGTYPES", JSONUtil.concatJSONArray(allLogTypes, getCustomLogTypes(logTypeDO, adsResourceBundle)));
      translateLogTypeNames(logTypeData.getJSONArray("ALL_LOGTYPES"));
      Iterator<?> fieldsIterator = logTypeDO.getRows("ADSFields", new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), true, 1));
      JSONObject criteriaFields = new JSONObject(predefinedLogTypeData.getJSONObject("CRITERIA_FIELDS").toString());
      JSONArray customUserFields = new JSONArray();
      JSONArray fieldNames = new JSONArray(predefinedLogTypeData.get("ALL_FIELD_NAMES").toString());
      JSONObject fieldVsType = new JSONObject(predefinedLogTypeData.getJSONObject("FIELD_VS_TYPE").toString());
      JSONObject group = new JSONObject();
      group.put("value", "");
      group.put("title", "");
      JSONArray options = predefinedLogTypeData.getJSONArray("OPTIONS");
      JSONArray modifiedOptions = new JSONArray();

      for (int i = 0; i < options.length(); i++) {
         JSONObject field = options.getJSONObject(i);

         try {
            field.put("title", adsResourceBundle.getString(field.getString("value")));
         } catch (MissingResourceException var27) {
            field.put("title", field.getString("value"));
         }

         modifiedOptions.put(field);
      }

      while (fieldsIterator.hasNext()) {
         Row fieldRow = (Row)fieldsIterator.next();
         Row adsFieldTypesRow = logTypeDO.getRow("ADSFieldTypes", fieldRow);
         Row adsFieldRunTimeTypesRow = logTypeDO.getRow("ADSFieldRunTimeTypes", fieldRow);
         Long fieldId = (Long)fieldRow.get("FIELD_ID");
         Field fieldDetails = new Field(fieldRow, adsFieldTypesRow, adsFieldRunTimeTypesRow);
         Criteria mapCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldId, 0);
         Iterator<?> mapIdIterator = logTypeDO.getRows("ADSLogTypeVsFields", mapCrit);
         ArrayList<Long> mapIDs = new ArrayList<>();

         while (mapIdIterator.hasNext()) {
            Row mapRow = (Row)mapIdIterator.next();
            mapIDs.add((Long)mapRow.get("MAP_ID"));
         }

         if (!mapIDs.isEmpty()) {
            Criteria valueCrit = new Criteria(Column.getColumn("ADSLogTypeFieldValueOptions", "MAP_ID"), mapIDs.toArray(), 8);
            Iterator<?> optionsIterator = logTypeDO.getRows("ADSLogTypeFieldValueOptions", valueCrit);
            if (optionsIterator.hasNext()) {
               fieldDetails.setOptions(optionsIterator);
            }
         }

         JSONObject criteriaField = new JSONObject();
         if (!SearchDataFactory.CRITERIABUILDER_EXCLUDED_FIELDS.contains(fieldDetails.getName())) {
            fieldNames.put(fieldDetails.getName());
            criteriaField.put("id", fieldDetails.getName());
            criteriaField.put("value", fieldDetails.getName());
            String title;
            if (fieldDetails.isPredefinedField()) {
               try {
                  title = adsResourceBundle.getString(fieldDetails.getDisplayName());
               } catch (MissingResourceException var26) {
                  title = fieldDetails.getName();
               }
            } else {
               title = fieldDetails.getDisplayName();
               customUserFields.put(fieldDetails.getDisplayName());
            }

            criteriaField.put("title", title);
            criteriaField.put("type", fieldDetails.getEsTypeClientID());
            criteriaField.put("runTimeType", fieldDetails.getRunTimeTypeClientID());
            criteriaField.put("valueOptions", fieldDetails.getOptions());
            fieldVsType.put(fieldDetails.getName(), fieldDetails.getEsTypeClientID());
            modifiedOptions.put(criteriaField);
         }
      }

      group.put("options", modifiedOptions);
      criteriaFields.put("groups", new JSONArray().put(group));
      logTypeData.put("CRITERIA_FIELDS", criteriaFields);
      logTypeData.put("CUSTOM_USER_FIELDS", customUserFields);
      logTypeData.put("FIELDS_WITH_RESERVED_CHARACTERS", SearchDataFactory.getSearchConfigProperty("ads.search.fields.withReservedCharacters", ""));
      logTypeData.put("FIELD_SELECTION_DEFAULT_FIELDS", SearchDataFactory.getSearchConfigProperty("ads.search.fields.fieldSelection.defaultFields", ""));
      logTypeData.put("ALL_FIELD_NAMES", fieldNames);
      logTypeData.put("FIELD_VS_TYPE", fieldVsType);
      return logTypeData;
   }

   private static void translateLogTypeNames(JSONArray logTypes) throws Exception {
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();

      for (Object logTypeObj : logTypes) {
         JSONObject logType = (JSONObject)logTypeObj;
         logType.put("DISPLAY_NAME", adsResourceBundle.getString(logType.getString("DISPLAY_NAME")));
      }
   }

   private static void getPredefinedLogTypeData(DataObject logTypeDO) throws Exception {
      SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(true);
      predefinedLogTypeData = new JSONObject();
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      predefinedLogTypeData.put("ALL_LOGTYPES", getLogTypes(logTypeDO, adsResourceBundle, true));
      JSONObject criteriaFields = new JSONObject();
      JSONArray fieldNames = new JSONArray();
      JSONArray options = new JSONArray();
      JSONObject fieldVsRunTimeType = new JSONObject();
      JSONObject fieldVsType = new JSONObject();
      DataObject fieldsDO = logTypeDO;
      Iterator<?> fieldsIterator;
      if (SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_SHOW_ALL_FIELDS")) {
         SelectQuery fieldsQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
         fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
         fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
         fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldsVsValueProviders", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFieldsVsValueProviders", "*"));
         fieldsQuery.addSortColumn(new SortColumn("ADSFields", "FIELD_ID", true));
         fieldsDO = SearchDataFactory.getLogTypeCacheImpl().getDataObject(fieldsQuery);
         fieldsIterator = fieldsDO.getRows("ADSFields", new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), true, 0));
      } else {
         fieldsIterator = logTypeDO.getRows("ADSFields", new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), true, 0));
      }

      while (fieldsIterator.hasNext()) {
         Row fieldRow = (Row)fieldsIterator.next();
         Row adsFieldTypesRow = fieldsDO.getRow("ADSFieldTypes", fieldRow);
         Row adsFieldRunTimeTypesRow = fieldsDO.getRow("ADSFieldRunTimeTypes", fieldRow);
         Long fieldId = (Long)fieldRow.get("FIELD_ID");
         Field fieldDetails = new Field(fieldRow, adsFieldTypesRow, adsFieldRunTimeTypesRow);
         boolean isViewField = true;
         JSONArray fieldOptions = LogtypeFieldUtil.getCustomClassFieldValues(fieldId, logTypeDO);
         if (fieldOptions.length() != 0) {
            fieldDetails.setOptions(fieldOptions);
         } else {
            Criteria mapCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldId, 0);
            Iterator<?> mapIdIterator = logTypeDO.getRows("ADSLogTypeVsFields", mapCrit);
            ArrayList<Long> mapIDs = new ArrayList<>();

            while (mapIdIterator.hasNext()) {
               Row mapRow = (Row)mapIdIterator.next();
               mapIDs.add((Long)mapRow.get("MAP_ID"));
            }

            if (!mapIDs.isEmpty()) {
               Criteria valueCrit = new Criteria(Column.getColumn("ADSLogTypeFieldValueOptions", "MAP_ID"), mapIDs.toArray(), 8);
               Iterator<?> optionsIterator = logTypeDO.getRows("ADSLogTypeFieldValueOptions", valueCrit);
               if (optionsIterator.hasNext()) {
                  fieldDetails.setOptions(optionsIterator);
               }
            }
         }

         JSONObject criteriaField = new JSONObject();
         if (searchCustomizationAdapter != null) {
            isViewField = searchCustomizationAdapter.isViewField(fieldDetails.getName());
         }

         criteriaField.put("id", fieldDetails.getName());
         criteriaField.put("value", fieldDetails.getName());
         criteriaField.put("title", fieldDetails.getName());
         criteriaField.put("type", fieldDetails.getEsTypeClientID());
         criteriaField.put("runTimeType", fieldDetails.getRunTimeTypeClientID());
         criteriaField.put("valueOptions", fieldDetails.getOptions());
         if (!SearchDataFactory.CRITERIABUILDER_EXCLUDED_FIELDS.contains(fieldDetails.getName()) && isViewField) {
            criteriaField.put("isExcluded", false);
            fieldNames.put(fieldDetails.getName());
         } else {
            criteriaField.put("isExcluded", true);
         }

         fieldVsRunTimeType.put(fieldDetails.getName(), fieldDetails.getRunTimeTypeClientID());
         fieldVsType.put(fieldDetails.getName(), fieldDetails.getEsTypeClientID());
         options.put(criteriaField);
      }

      if (searchCustomizationAdapter != null) {
         searchCustomizationAdapter.postProcessPredefinedFields(options, criteriaFields, fieldVsType);
      }

      SearchDataFactory.getSearchProductCustomizationImpl(false).postProcessPredefinedFields(options, criteriaFields, fieldVsRunTimeType);
      predefinedLogTypeData.put("OPTIONS", options);
      predefinedLogTypeData.put("CRITERIA_FIELDS", criteriaFields);
      predefinedLogTypeData.put("ALL_FIELD_NAMES", fieldNames);
      predefinedLogTypeData.put("FIELD_VS_TYPE", fieldVsType);
   }

   private static JSONArray getCustomLogTypes(DataObject logTypeDO, ADSResourceBundle adsResourceBundle) throws Exception {
      Object customLogTypesObj = CacheHandler.get("CUSTOM_LOGTYPES");
      if (customLogTypesObj == null) {
         JSONArray customLogTypes = getLogTypes(logTypeDO, adsResourceBundle, false);
         CacheHandler.put("CUSTOM_LOGTYPES", customLogTypes.toString());
         return customLogTypes;
      } else {
         return new JSONArray((String)customLogTypesObj);
      }
   }

   private static JSONArray getLogTypes(DataObject logTypeDO, ADSResourceBundle adsResourceBundle, boolean isPredefined) throws Exception {
      JSONArray logTypes = new JSONArray();
      SearchCustomizationAdapter searchCustomizationAdapter = (SearchCustomizationAdapter)ObjectFactory.getInstance()
         .getImpl("SEARCH_PRODUCT_CUSTOMIZATION_IMPL", true);
      Criteria criteria;
      if (searchCustomizationAdapter != null) {
         criteria = searchCustomizationAdapter.getFilteredLogFormatCriteria(isPredefined);
      } else {
         criteria = new Criteria(Column.getColumn("ADSLogTypes", "IS_PREDEFINED"), isPredefined, 0);
      }

      Iterator<?> logtypesIterator = logTypeDO.getRows("ADSLogTypes", criteria);
      boolean showLogtype = true;

      while (logtypesIterator.hasNext()) {
         Row logTypeRow = (Row)logtypesIterator.next();
         JSONObject logtype = new JSONObject();
         if (searchCustomizationAdapter != null) {
            showLogtype = !(Boolean)logTypeRow.get("IS_PREDEFINED") || searchCustomizationAdapter.showLogtype((String)logTypeRow.get("SERVER_VALUE"));
         }

         if (showLogtype) {
            logtype.put("ID", logTypeRow.get("SERVER_VALUE"));
            logtype.put("IS_ENABLED", false);
            logtype.put("DISPLAY_NAME", (String)logTypeRow.get("NAME"));
            logtype.put("LOGTYPE_ID", logTypeRow.get("LOGTYPE_ID"));
            logTypes.put(logtype);
         }
      }

      return logTypes;
   }

   public static JSONObject getInitialData() throws Exception {
      JSONObject initialData = new JSONObject();
      initialData.put("CUSTOM_COMPONENTS", getCustomComponentDetails());
      LogSearchInitialDataAdapter dataAdapter = SearchDataFactory.getSearchInitialDataImpl();
      dataAdapter.customiseInitialData(initialData);
      SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(true);
      if (searchCustomizationAdapter != null) {
         initialData.put("ROWS_PER_PAGE", searchCustomizationAdapter.getRowsPerPage());
      }

      initialData.put("LOGTYPES_AND_FIELD_DETAILS", getLogtypesAndFields());
      if (isTagEnabled()) {
         TagHandler tagHandler = new TagHandler();
         initialData.put("ALL_TAGS", tagHandler.getTagNamesArray());
      }

      if (isSsEnabled()) {
         SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
         initialData.put("SAVED_SEARCHES", saveSearchHandler.getAllSavedSearch());
      }

      initialData.put("SEARCH_HISTORY_LIMIT", SearchDataFactory.MAX_NUM_SEARCH_HISTORY);
      return initialData;
   }

   public static boolean isUsingAlternativeDataSource() throws Exception {
      return SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_ALTERNATE_DATA_SOURCE");
   }

   public static boolean isTagEnabled() throws Exception {
      return SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_TAGS_ENABLED");
   }

   public static boolean isFsEnabled() throws Exception {
      return SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_FS_ENABLED");
   }

   public static boolean isSsEnabled() throws Exception {
      return SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_SS_ENABLED");
   }

   public static boolean couldSearchApiUsed(String query) {
      if (query.length() > 10000) {
         return false;
      } else {
         if (!"US".equalsIgnoreCase(CommonUtil.getDataCenter())) {
            Matcher m = Pattern.compile("in.\\((.*?)\\)").matcher(query);

            while (m.find()) {
               String matchedQuery = m.group();
               if (matchedQuery.indexOf("(") + 1 != matchedQuery.indexOf(")")) {
                  int hostCount = matchedQuery.substring(matchedQuery.indexOf("(") + 1, matchedQuery.indexOf(")")).split(",").length;
                  if (hostCount > 20) {
                     return false;
                  }
               }
            }
         }

         return true;
      }
   }

   public static void setPredefinedLogTypeData(JSONObject predefinedLogTypeData) {
      SearchUtil.predefinedLogTypeData = predefinedLogTypeData;
      CacheHandler.removeCache("CUSTOM_LOGTYPES");
   }

   public static JSONObject getFormattedLogTypeVsFields(DataObject logTypeFieldDO) throws Exception {
      JSONObject formattedFieldDetails = new JSONObject();
      JSONArray formattedLogTypes = new JSONArray();
      JSONObject formattedAvailableFields = new JSONObject();
      SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(true);
      Iterator<?> logtypeIterator = logTypeFieldDO.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         JSONArray availableFieldsList = new JSONArray();
         Row logtype = (Row)logtypeIterator.next();
         String logtypeServerValue = (String)logtype.get("SERVER_VALUE");
         boolean showLogtype = true;
         if (searchCustomizationAdapter != null) {
            showLogtype = !(Boolean)logtype.get("IS_PREDEFINED") || searchCustomizationAdapter.showLogtype((String)logtype.get("SERVER_VALUE"));
         }

         if (showLogtype) {
            Long logTypeId = (Long)logtype.get("LOGTYPE_ID");
            String logtypeName = (String)logtype.get("NAME");

            try {
               logtypeName = I18N.getInstance().getBundle().getString(logtypeName);
            } catch (MissingResourceException var23) {
            }

            JSONObject logtypeObject = new JSONObject();
            logtypeObject.put("id", logtypeServerValue);
            logtypeObject.put("logtype_id", logTypeId);
            logtypeObject.put("title", logtypeName);
            formattedLogTypes.put(logtypeObject);
            Iterator<?> logTypeFieldsIterator = logTypeFieldDO.getRows(
               "ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeId, 0)
            );

            while (logTypeFieldsIterator.hasNext()) {
               Row logTypeFieldRow = (Row)logTypeFieldsIterator.next();
               Long fieldId = (Long)logTypeFieldRow.get("FIELD_ID");
               Row adsFieldRow = logTypeFieldDO.getRow("ADSFields", logTypeFieldRow);
               String fieldName = (String)adsFieldRow.get("NAME");
               String displayName = (String)adsFieldRow.get("DISPLAY_NAME");
               boolean isPreDefined = (Boolean)adsFieldRow.get("IS_PREDEFINED");
               if (!SearchDataFactory.FIELD_SELECTION_EXCLUDED_FIELDS.contains(fieldName)) {
                  JSONObject fieldObject = new JSONObject();
                  fieldObject.put("id", fieldId);
                  fieldObject.put("NAME", fieldName);
                  if (isPreDefined) {
                     try {
                        displayName = I18N.getInstance().getBundle().getString(displayName);
                     } catch (MissingResourceException var22) {
                        displayName = fieldName;
                     }
                  }

                  fieldObject.put("title", displayName);
                  availableFieldsList.put(fieldObject);
               }
            }

            formattedAvailableFields.put(String.valueOf(logTypeId), availableFieldsList);
         }
      }

      formattedFieldDetails.put("FIELD_SELECTION_LOG_TYPES", formattedLogTypes);
      formattedFieldDetails.put("AVAILABLE_FIELDS", formattedAvailableFields);
      return formattedFieldDetails;
   }

   public static void saveSearchPreferences(JSONObject request) throws Exception {
      Long userId = UserHandler.getUserId();
      Criteria crit = new Criteria(Column.getColumn("ADSSearchPreferences", "USER_ID"), userId, 0);
      DataObject dobj = DBHandler.getPersistenceObject().get("ADSSearchPreferences", crit);
      SearchTableConstants.ADSSEARCHPREFERENCES.KEYS[] keys = SearchTableConstants.ADSSEARCHPREFERENCES.KEYS.values();

      for (SearchTableConstants.ADSSEARCHPREFERENCES.KEYS key : keys) {
         String param = key.toString();
         if (request.has(param)) {
            boolean isNew = false;
            Row row = dobj.getRow("ADSSearchPreferences", new Criteria(Column.getColumn("ADSSearchPreferences", "KEY"), param, 0));
            if (row == null) {
               row = new Row("ADSSearchPreferences");
               row.set("USER_ID", userId);
               row.set("KEY", param);
               isNew = true;
            }

            row.set("VALUE", request.get(param));
            if (isNew) {
               dobj.addRow(row);
            } else {
               dobj.updateRow(row);
            }
         }
      }

      DBHandler.getPersistenceObject().update(dobj);
   }

   public static JSONObject getADSSearchPreferenceValues() throws Exception {
      JSONObject searchPreferences = new JSONObject();
      Long userId = UserHandler.getUserId();
      Criteria criteria = new Criteria(Column.getColumn("ADSSearchPreferences", "USER_ID"), userId, 0);
      DataObject dataObject = DBHandler.getPersistenceObject().get("ADSSearchPreferences", criteria);
      if (!dataObject.isEmpty()) {
         SearchTableConstants.ADSSEARCHPREFERENCES.KEYS[] keys = SearchTableConstants.ADSSEARCHPREFERENCES.KEYS.values();

         for (SearchTableConstants.ADSSEARCHPREFERENCES.KEYS key : keys) {
            Row adsSearchPreferenceRow = dataObject.getRow("ADSSearchPreferences", new Criteria(Column.getColumn("ADSSearchPreferences", "KEY"), key.name(), 0));
            if (adsSearchPreferenceRow != null) {
               searchPreferences.put(key.toString(), adsSearchPreferenceRow.get("VALUE").toString());
            } else {
               searchPreferences.put(key.toString(), SearchDataFactory.getSearchConfigProperty(key.getPreferenceName()));
            }
         }
      } else {
         searchPreferences = getDefaultSearchPreferences();
      }

      return searchPreferences;
   }

   public static JSONObject getDefaultSearchPreferences() {
      JSONObject defaultSearchPreferences = new JSONObject();
      SearchTableConstants.ADSSEARCHPREFERENCES.KEYS[] keys = SearchTableConstants.ADSSEARCHPREFERENCES.KEYS.values();

      for (SearchTableConstants.ADSSEARCHPREFERENCES.KEYS key : keys) {
         defaultSearchPreferences.put(key.toString(), SearchDataFactory.getSearchConfigProperty(key.getPreferenceName()));
      }

      return defaultSearchPreferences;
   }

   public static JSONObject updateADSSearchPreferences(String sid) throws Exception {
      JSONObject adsSavedSearchPreferences = new JSONObject();
      Criteria criteria = new Criteria(Column.getColumn("ADSSavedSearchPreferences", "SAVEDSEARCH_ID"), sid, 0);
      DataObject dataObject = DBHandler.getPersistenceObject().get("ADSSavedSearchPreferences", criteria);
      if (!dataObject.isEmpty()) {
         SearchTableConstants.ADSSEARCHPREFERENCES.KEYS[] keys = SearchTableConstants.ADSSEARCHPREFERENCES.KEYS.values();

         for (SearchTableConstants.ADSSEARCHPREFERENCES.KEYS key : keys) {
            String adsSearchPreference = dataObject.getRow(
                  "ADSSavedSearchPreferences", new Criteria(Column.getColumn("ADSSavedSearchPreferences", "KEY"), key.name(), 0)
               )
               .get("VALUE")
               .toString();
            adsSavedSearchPreferences.put(key.toString(), adsSearchPreference);
         }
      } else {
         adsSavedSearchPreferences = getDefaultSearchPreferences();
      }

      saveSearchPreferences(adsSavedSearchPreferences);
      return adsSavedSearchPreferences;
   }

   public static String quoteReplacement(String s) {
      if (s.indexOf(92) == -1) {
         return s;
      } else {
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
               sb.append('\\');
            }

            sb.append(c);
         }

         return sb.toString();
      }
   }

   public static void restrictGuest() throws Exception {
      if (UserHandler.isGuest(UserHandler.getUserId())) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      }
   }

   public static Set<String> getFieldsUsedInTag() throws Exception {
      Set<String> tagFields = new HashSet<>();
      SelectQuery selectQuery = new SelectQueryImpl(new Table("ADSTagDetails"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "TAGID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTagDetails", "TAG_CRITERIA"));
      DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
      Iterator<?> iterator = dataObject.getRows("ADSTagDetails");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         CriteriaUtil.extractFieldsFromCriteria(tagFields, new JSONObject((String)row.get("TAG_CRITERIA")));
      }

      return tagFields;
   }

   public static Set<String> getFieldsUsedInSavedSearch() throws Exception {
      Set<String> ssFieldsSet = new HashSet<>();
      SelectQuery selectQuery = new SelectQueryImpl(new Table("ADSSavedSearches"));
      selectQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "CRITERIA_TYPE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "CRITERIA"));
      DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
      Iterator<?> iterator = dataObject.getRows("ADSSavedSearches");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String criteriaStr = (String)row.get("CRITERIA");
         Object criteriaType = row.get("CRITERIA_TYPE");
         if (!StringUtil.isNullOrEmpty(criteriaStr)) {
            JSONObject criteriaJson = null;
            if (criteriaType.equals("advanced")) {
               criteriaJson = new JSONObject(criteriaStr);
            } else if (criteriaType.equals("basic")) {
               criteriaJson = SearchQueryEngine.translateToAdvancedCriteria(criteriaStr);
            }

            if (criteriaJson != null) {
               CriteriaUtil.extractFieldsFromCriteria(ssFieldsSet, criteriaJson);
            }
         }
      }

      return ssFieldsSet;
   }
}
