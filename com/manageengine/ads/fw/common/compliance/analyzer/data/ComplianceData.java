package com.manageengine.ads.fw.common.compliance.analyzer.data;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceData {
   private static final Logger LOGGER = Logger.getLogger(ComplianceData.class.getName());
   Long complianceId;
   Long executerId;
   Long layoutId;
   Boolean isSecurityPosturePolicy;
   DataObject dataObject;
   boolean isCustomCompliance = false;
   boolean isSourceFilterAvailable = true;
   ArrayList<String> selectedSourceFilterList;
   HashMap<String, JSONObject> sourceCriteriaMap;
   JSONArray selectedSourceFilter = null;

   public void setSelectedSourceFilter(JSONArray selectedSourceFilter) {
      this.selectedSourceFilter = selectedSourceFilter;
   }

   public JSONArray getSelectedSourceFilter() {
      return this.selectedSourceFilter;
   }

   public ComplianceData(Long complianceId) throws DataAccessException {
      this(complianceId, !ComplianceUtil.isPredefinedCompliance(complianceId));
   }

   public ComplianceData(Long complianceId, boolean isCustomCompliance) throws DataAccessException {
      this.complianceId = complianceId;
      this.isCustomCompliance = isCustomCompliance;
      this.init();
   }

   public DataObject getDataObject() {
      return this.dataObject;
   }

   public void init() throws DataAccessException {
      this.dataObject = ComplianceDBUtil.getComplianceAnalyzerDataObject(this.complianceId, this.isCustomCompliance);
      Row policyRow = this.dataObject.getRow("CompliancePolicy", (Criteria)null);
      this.layoutId = (Long)policyRow.get("LAYOUT_ID");
      this.isSecurityPosturePolicy = (Boolean)policyRow.get("IS_SECURITY_POSTURE");
      this.sourceCriteriaMap = new HashMap<>();
      this.selectedSourceFilterList = new ArrayList<>();
      this.setSelectedSourceData(this.dataObject);
   }

   public Long getComplianceId() {
      return this.complianceId;
   }

   public Long getLayoutId() {
      return this.layoutId;
   }

   public Long getExecuterId() {
      return this.executerId;
   }

   public void setSelectedSourceData(DataObject dataObject) {
      try {
         Iterator iterator = dataObject.getRows("ComplianceCategoryCriteria");

         while (iterator.hasNext()) {
            Row categoryCriteriaRow = (Row)iterator.next();
            JSONObject sourceData = new JSONObject((String)categoryCriteriaRow.get("REPORT_CRITERIA"));
            this.sourceCriteriaMap.put(sourceData.getString("CRITERIA_NAME"), sourceData);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, String.format("Exception while getting selected domain list | complianceId : %s", this.complianceId), (Throwable)var5);
      }
   }

   public JSONObject getSelectedSourceDataForClient() {
      JSONObject sourceData = new JSONObject();

      for (String criteriaName : this.sourceCriteriaMap.keySet()) {
         sourceData.put("CRITERIA", criteriaName);
         sourceData.put("SOURCE_DATA", this.sourceCriteriaMap.get(criteriaName).getJSONArray("GROUP_DATA"));
      }

      return sourceData;
   }

   public JSONArray getSelectedSourceDataForClient(List<String> criteriaName) {
      JSONArray sourceDataList = new JSONArray();

      for (String criteria : this.sourceCriteriaMap.keySet()) {
         if (criteriaName.contains(criteria)) {
            JSONObject sourceData = new JSONObject();
            sourceData.put("CRITERIA", criteria);
            sourceData.put("SOURCE_DATA", this.sourceCriteriaMap.get(criteria).getJSONArray("GROUP_DATA"));
            sourceDataList.put(sourceData);
         }
      }

      return sourceDataList;
   }

   public JSONArray getSelectedElements() {
      JSONArray sourceDataList = new JSONArray();

      for (String criteria : this.sourceCriteriaMap.keySet()) {
         JSONObject sourceData = new JSONObject();
         sourceData.put("CRITERIA", criteria);
         sourceData.put("SELECTED_ELEMENTS", this.sourceCriteriaMap.get(criteria).getJSONArray("SELECTED_ELEMENTS"));
         sourceDataList.put(sourceData);
      }

      return sourceDataList;
   }

   public JSONObject getSelectedSourceData(String criteria) {
      return this.sourceCriteriaMap.get(criteria);
   }

   public HashMap<String, JSONObject> getSelectedSourceData() {
      return this.sourceCriteriaMap;
   }

   public boolean isSourceFilterAvailable() {
      return this.isSecurityPosturePolicy && this.isSourceFilterAvailable;
   }

   public void setSourceFilterAvailable(boolean isSourceFilterAvailable) {
      this.isSourceFilterAvailable = isSourceFilterAvailable;
   }

   public boolean isSourceSelected() {
      return this.sourceCriteriaMap.size() != 0;
   }

   public boolean isSecurityPosturePolicy() {
      return this.isSecurityPosturePolicy;
   }
}
