package com.manageengine.ads.fw.common.compliance.common;

import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceDataHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceDataFetcher implements ComplianceDataHandler {
   private static final Logger LOGGER = Logger.getLogger(ComplianceDataFetcher.class.getName());

   @Override
   public JSONObject getComplianceData(JSONObject requestJSON) {
      JSONArray domainDetailsArray = new JSONArray();
      JSONObject domainNames = new JSONObject();
      JSONObject returnJSONObject = new JSONObject();

      try {
         JSONArray domainsList = ADSDomainHandler.getAllDomainDetails();
         Iterator itr = domainsList.iterator();
         JSONArray selectedElements = new JSONArray();
         JSONArray selectedElementsFromRequest = new JSONArray();
         if (requestJSON.has("SELECTED_ELEMENTS")) {
            selectedElementsFromRequest = requestJSON.getJSONArray("SELECTED_ELEMENTS");
         }

         List<String> selectedElementsFromRequestList = new ArrayList<>();

         for (int i = 0; i < selectedElementsFromRequest.length(); i++) {
            selectedElementsFromRequestList.add(selectedElementsFromRequest.get(i).toString());
         }

         while (itr.hasNext()) {
            JSONObject domainDetails = new JSONObject();
            JSONObject domainProperties = (JSONObject)itr.next();
            String domainName = domainProperties.getString("DOMAIN_NAME");
            String domainFlatName = domainProperties.getString("DOMAIN_FLAT_NAME");
            String domainDefaultName = domainProperties.getString("DEFAULT_NAMING_CONTEXT");
            domainDetails.put("ELEMENT_DISPLAY_NAME", domainFlatName);
            domainDetails.put("ELEMENT_ID", domainDefaultName);
            domainDetails.put("ELEMENT_BACKUP_ID", domainName);
            domainDetailsArray.put(domainDetails);
            if (selectedElementsFromRequestList.contains(domainDefaultName)) {
               selectedElements.put(domainProperties.getString("DEFAULT_NAMING_CONTEXT"));
               returnJSONObject.put("SELECTED_ELEMENTS", selectedElements);
            }
         }

         domainNames.put("ELEMENTS", domainDetailsArray);
         JSONArray domainArray = new JSONArray();
         domainArray.put(domainNames);
         returnJSONObject.put("GROUP_DATA", domainArray);
         returnJSONObject.put("CRITERIA_NAME", "domainList");
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance data", (Throwable)var15);
      }

      JSONObject responseJSON = new JSONObject();
      responseJSON.put("REPORT_CRITERIA", returnJSONObject);
      return responseJSON;
   }

   @Override
   public JSONObject getExportData(JSONObject requestJSON, OutputStream outputStream) {
      return null;
   }

   @Override
   public void auditComplianceChange(ArrayList<String> resourceName, ComplianceUtils.AuditActionType auditActionType) {
   }

   @Override
   public void auditComplianceScheduleChange(ArrayList<String> resourceName, ComplianceUtils.AuditActionType auditActionType) {
   }
}
