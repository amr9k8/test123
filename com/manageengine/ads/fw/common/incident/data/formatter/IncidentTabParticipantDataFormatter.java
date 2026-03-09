package com.manageengine.ads.fw.common.incident.data.formatter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentParticipantAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentTabParticipantDataFormatter {
   private static final IncidentTabParticipantDataFormatter INCIDENT_TAB_PARTICIPANT_DATA_FORMATTER = new IncidentTabParticipantDataFormatter();
   private static final Logger LOGGER = Logger.getLogger(IncidentTabParticipantDataFormatter.class.getName());
   private static HashMap<String, JSONArray> participantTableData;

   public static IncidentTabParticipantDataFormatter getInstance() {
      return INCIDENT_TAB_PARTICIPANT_DATA_FORMATTER;
   }

   private IncidentTabParticipantDataFormatter() {
   }

   public HashMap<String, JSONArray> getParticipantTableData() throws DataAccessException {
      if (participantTableData == null || participantTableData.size() == 0) {
         participantTableData = new HashMap<>();
         populateParticipantTableData();
      }

      return participantTableData;
   }

   private static void populateParticipantTableData() throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentParticipantsDataHandler"));
      selectQuery.addJoin(new Join("ADSIncidentParticipantsDataHandler", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addJoin(new Join("ADSIncidentParticipantsDataHandler", "ADSIncidentUITabDetails", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentParticipantsDataHandler")) {
         Iterator<Row> participantsIterator = dataObject.getRows("ADSIncidentParticipantsDataHandler");

         while (participantsIterator.hasNext()) {
            Row participantsRow = participantsIterator.next();
            Long tabId = (Long)participantsRow.get("TAB_ID");
            Row tabRow = dataObject.getRow("ADSIncidentUITabDetails", new Criteria(Column.getColumn("ADSIncidentUITabDetails", "TAB_ID"), tabId, 0));
            String tabName = (String)tabRow.get("TAB_NAME");
            JSONArray participantDetails = null;
            if (participantTableData.containsKey(tabName)) {
               participantDetails = participantTableData.get(tabName);
            } else {
               participantDetails = new JSONArray();
               participantTableData.put(tabName, participantDetails);
            }

            JSONObject participantObject = new JSONObject();
            Long fieldId = (Long)participantsRow.get("FIELD_ID");
            participantObject.put("FIELD_ID", fieldId);
            Row adsFieldsRow = dataObject.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0));
            String fieldName = (String)adsFieldsRow.get("NAME");
            participantObject.put("NAME", fieldName);
            participantObject.put("PARTICIPANT_DISPLAY_NAME", participantsRow.get("PARTICIPANT_DISPLAY_NAME"));
            String dataFormatterAdapter = (String)participantsRow.get("DATA_FORMATTER_CLASS");
            if (!StringUtil.isNullOrEmpty(dataFormatterAdapter)) {
               try {
                  participantObject.put(
                     "DATA_FORMATTER_CLASS",
                     new WhitelistedReflectionHandler().forName(dataFormatterAdapter, "", IncidentParticipantAdapter.class.getName()).newInstance()
                  );
               } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var14) {
                  LOGGER.log(Level.SEVERE, "Exception while creating formatter adapter class : ", (Throwable)var14);
               }
            }

            participantDetails.put(participantObject);
         }
      }
   }

   public void formatParticipantData(Long userId, Locale locale, String tabName, JSONObject incidentData) throws BaseStatusCode, DataAccessException {
      JSONArray participantMeta = this.getParticipantTableData().get(tabName);
      if (participantMeta != null && participantMeta.length() > 0) {
         JSONArray participantsData = incidentData.optJSONArray("ACTORS");
         if (participantsData == null) {
            participantsData = new JSONArray();
         }

         ADSResourceBundle adsResourceBundle = null;

         try {
            adsResourceBundle = I18N.getInstance().getBundle(locale);
         } catch (Exception var18) {
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         HashMap<String, JSONArray> titleVsValueArrayMap = new HashMap<>();
         HashMap<String, HashSet<String>> duplicateValueCheckSetMap = new HashMap<>();
         JSONArray tabDataArray = null;

         try {
            tabDataArray = incidentData.getJSONArray(tabName);

            for (int i = 0; i < participantMeta.length(); i++) {
               JSONObject participantMetaObject = participantMeta.getJSONObject(i);
               String fieldName = participantMetaObject.getString("NAME");
               IncidentParticipantAdapter incidentParticipantAdapter = (IncidentParticipantAdapter)participantMetaObject.opt("DATA_FORMATTER_CLASS");
               String title = adsResourceBundle.getString(participantMetaObject.getString("PARTICIPANT_DISPLAY_NAME"));
               JSONArray participantValues = new JSONArray();
               if (titleVsValueArrayMap.containsKey(title)) {
                  participantValues = titleVsValueArrayMap.get(title);
               }

               HashSet<String> duplicateCheckSet = new HashSet<>();
               if (duplicateValueCheckSetMap.containsKey(title)) {
                  duplicateCheckSet = duplicateValueCheckSetMap.get(title);
               }

               fillValuesArray(userId, locale, participantValues, duplicateCheckSet, fieldName, tabDataArray, incidentParticipantAdapter);
               if (participantValues.length() > 0 && !titleVsValueArrayMap.containsKey(title)) {
                  titleVsValueArrayMap.put(title, participantValues);
               }
            }

            for (Entry<String, JSONArray> entry : titleVsValueArrayMap.entrySet()) {
               JSONObject participantJson = new JSONObject();
               participantJson.put("TITLE", entry.getKey());
               participantJson.put("VALUE", entry.getValue());
               participantsData.put(participantJson);
            }

            incidentData.put("ACTORS", participantsData);
         } catch (JSONException var19) {
            LOGGER.log(Level.SEVERE, "Exception while formatting participant data : ", (Throwable)var19);
         }
      }
   }

   private static void fillValuesArray(
      Long userId,
      Locale locale,
      JSONArray participantValues,
      HashSet<String> duplicateCheckList,
      String fieldName,
      JSONArray tabDataArray,
      IncidentParticipantAdapter incidentParticipantAdapter
   ) throws JSONException, BaseStatusCode {
      Object valuesGeneratedFromDataStore = null;
      if (incidentParticipantAdapter != null) {
         valuesGeneratedFromDataStore = incidentParticipantAdapter.getValuesFromDataStore(userId, tabDataArray, fieldName);
      }

      for (int i = 0; i < tabDataArray.length(); i++) {
         JSONObject tabData = tabDataArray.getJSONObject(i);
         Object fieldValue = tabData.opt(fieldName);
         if (fieldValue == null) {
            fieldValue = tabData.opt(fieldName.toUpperCase());
         }

         JSONObject participantDataObject = new JSONObject();
         if (incidentParticipantAdapter != null && fieldValue != null) {
            fieldValue = incidentParticipantAdapter.formatParticipantData(
               userId, locale, fieldName, fieldValue, participantDataObject, tabData, valuesGeneratedFromDataStore
            );
         }

         participantDataObject.put("NAME", fieldValue);
         if (fieldValue != null && duplicateCheckList.add(fieldValue.toString().trim())) {
            participantValues.put(participantDataObject);
         }
      }
   }
}
