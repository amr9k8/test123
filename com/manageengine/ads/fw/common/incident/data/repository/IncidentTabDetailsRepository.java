package com.manageengine.ads.fw.common.incident.data.repository;

import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.incident.adapter.IncidentTabDataAdapter;
import com.manageengine.ads.fw.common.incident.constants.IncidentTableNameConstants;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentTabDetailsRepository {
   private static final Logger LOGGER = Logger.getLogger(IncidentTabDetailsRepository.class.getName());
   private static final IncidentTabDetailsRepository INCIDENT_TAB_DETAILS_REPOSITORY = new IncidentTabDetailsRepository();
   private static JSONArray tabDetailsJsonArray;
   private static JSONObject tabVsUIComponentObject;
   private static HashMap<String, IncidentTabDataAdapter> tabNameVsAdapterMap;

   public static IncidentTabDetailsRepository getInstance() {
      return INCIDENT_TAB_DETAILS_REPOSITORY;
   }

   private IncidentTabDetailsRepository() {
      this.populateTableData();
   }

   private void populateTableData() {
      DataObject tabDataObject = null;

      try {
         tabDataObject = IncidentDBUtil.getEntireTableDO("ADSIncidentUITabDetails", null, new SortColumn("ADSIncidentUITabDetails", "PRIORITY", true));
         Iterator<Row> tabDataIterator = tabDataObject.getRows("ADSIncidentUITabDetails");
         tabDetailsJsonArray = new JSONArray();
         tabVsUIComponentObject = new JSONObject();
         tabNameVsAdapterMap = new HashMap<>();

         while (tabDataIterator.hasNext()) {
            Row tabDataRow = tabDataIterator.next();
            JSONObject tabObject = new JSONObject();
            tabObject.put("id", tabDataRow.get("TAB_ID"));
            tabObject.put("title", tabDataRow.get("DISPLAY_NAME"));
            String tabName = (String)tabDataRow.get("TAB_NAME");
            String className = (String)tabDataRow.get("TAB_DATA_HANDLER_CLASS");
            if (!StringUtil.isNullOrEmpty(className)) {
               tabNameVsAdapterMap.put(
                  tabName,
                  (IncidentTabDataAdapter)new WhitelistedReflectionHandler()
                     .forName(
                        IncidentTableNameConstants.ADSIncidentTabSecurityConstants.ALLOWED_TAB_HANDLER_CLASS,
                        IncidentTableNameConstants.ADSIncidentTabSecurityConstants.ALLOWED_TAB_HANDLER_INTERFACE,
                        className
                     )
                     .newInstance()
               );
            }

            tabObject.put("TAB_NAME", tabName);
            tabVsUIComponentObject.put(tabName, tabDataRow.get("UI_COMPONENT_TYPE"));
            Integer priority = (Integer)tabDataRow.get("PRIORITY");
            tabObject.put("PRIORITY", priority);
            tabDetailsJsonArray.put(tabObject);
         }
      } catch (ClassNotFoundException | IllegalAccessException | InstantiationException | DataAccessException var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting incident tab details : ", (Throwable)var8);
      }
   }

   public JSONArray getTabDetailsJsonArray() {
      if (tabDetailsJsonArray == null || tabDetailsJsonArray.length() == 0) {
         this.populateTableData();
      }

      return new JSONArray(tabDetailsJsonArray.toString());
   }

   public JSONObject getTabVsUIComponentObject() {
      if (tabVsUIComponentObject == null || tabVsUIComponentObject.length() == 0) {
         this.populateTableData();
      }

      return tabVsUIComponentObject;
   }

   public IncidentTabDataAdapter getTabDataAdapter(String tabName) {
      if (tabNameVsAdapterMap == null || tabNameVsAdapterMap.size() == 0) {
         this.populateTableData();
      }

      return tabNameVsAdapterMap.get(tabName);
   }
}
