package com.manageengine.ads.fw.common.incident.impl;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.IncidentManagementConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementInterface;
import com.manageengine.ads.fw.common.incident.IncidentManagementTicketDetailsAdapter;
import com.manageengine.ads.fw.common.incident.IncidentManagementUtil;
import com.manageengine.ads.fw.common.incident.IncidentTicketResponse;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.Header;
import org.json.JSONObject;

public class CustomIncidentToolManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(CustomIncidentToolManager.class.getName());
   private String customClass = null;
   private IncidentManagementInterface customClassObject = null;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject customDO = this.getConfigDO();
      if (customDO != null && !customDO.isEmpty() && customDO.containsTable("ADSIncidentToolConfiguration")) {
         Row r = customDO.getFirstRow("ADSIncidentToolConfiguration");
         response.put("CUSTOM_CLASS_NAME", r.get("CUSTOM_CLASS_NAME"));
         return response;
      } else {
         return response;
      }
   }

   private void setConfigDetails() throws Exception {
      DataObject customDO = this.getConfigDO();
      this.setConfigDetails(customDO);
   }

   @Override
   public void setConfigDetails(DataObject customDO) {
      try {
         if (customDO != null && !customDO.isEmpty() && customDO.containsTable("ADSIncidentToolConfiguration")) {
            Row r = customDO.getFirstRow("ADSIncidentToolConfiguration");
            this.customClass = (String)r.get("CUSTOM_CLASS_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in CustomIncidentToolManager.setConfigDetails method : ", (Throwable)var3);
      }
   }

   @Override
   public IncidentTicketResponse createTicket(
      DataObject configDataObject,
      JSONObject macroMap,
      int numRetries,
      Boolean processResponse,
      IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter
   ) throws Exception {
      this.setConfigDetails();
      return this.createTicket(macroMap, numRetries, processResponse, incidentManagementTicketDetailsAdapter);
   }

   @Override
   public IncidentTicketResponse createTicket(
      JSONObject macroMap, int numRetries, Boolean processResponse, IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter
   ) throws Exception {
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      this.incidentManagementTicketDetailsAdapter = incidentManagementTicketDetailsAdapter;
      return obj.createTicket(macroMap, numRetries, processResponse, incidentManagementTicketDetailsAdapter);
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject response = new JSONObject();
      if (request != null) {
         this.customClass = request.optString("CUSTOM_CLASS_NAME", null);
      }

      IncidentManagementInterface object;
      try {
         Class<?> ref = new WhitelistedReflectionHandler().forName(this.customClass, "", IncidentManagementInterface.class.getName());
         object = (IncidentManagementInterface)ref.newInstance();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured in CustomIncidentToolManager.saveConfiguration Method : ", (Throwable)var7);
         response.put("STATUS", "FILE_NOT_FOUND");
         return response;
      }

      boolean status = object.testConnection(rb);
      JSONObject testConnectionResponse = new JSONObject().put("STATUS", status);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "OTHERS");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("OTHERS");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", null);
      rowMap.put("PORT", null);
      rowMap.put("PROTOCOL", null);
      rowMap.put("USERNAME", null);
      rowMap.put("PASSWORD", null);
      rowMap.put("AUTHENTICATION", null);
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("CONTENT_TYPE", null);
      rowMap.put("API_URL", null);
      rowMap.put("BODY_FIELDS", null);
      rowMap.put("CUSTOM_CLASS_NAME", this.customClass);
      return rowMap;
   }

   @Override
   public boolean testConnection(ADSResourceBundle rb) throws Exception {
      this.setConfigDetails();
      Class<?> ref = new WhitelistedReflectionHandler().forName(this.customClass, "", IncidentManagementInterface.class.getName());
      IncidentManagementInterface obj = (IncidentManagementInterface)ref.newInstance();
      return obj.testConnection(rb);
   }

   @Override
   public JSONObject getTicket(JSONObject requestBody, DataObject dataObject) {
      this.setConfigDetails(dataObject);
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      return obj.getTicket(requestBody, dataObject);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      return obj.getTicket(ticketID);
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      return obj.updateTicket(ticketID, change, processResponse);
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      return obj.deleteTicket(ticketID);
   }

   @Override
   public JSONObject processResponse(String data, Boolean isResolvedKeysNeeded) {
      try {
         IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
         if (obj != null) {
            return obj.processResponse(data, isResolvedKeysNeeded);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred in CustomIncidentToolManager.processResponse : ", (Throwable)var4);
      }

      return null;
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      IncidentManagementInterface obj = this.getCustomClassObject(this.customClass);
      return obj.processErrorResponse(data, statusCode, contentType);
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public IncidentManagementInterface getCustomClassObject(String customClassName) {
      try {
         if (this.customClassObject == null) {
            WhitelistedReflectionHandler whitelist = new WhitelistedReflectionHandler();
            Class<?> ref = whitelist.forName(customClassName, "", IncidentManagementInterface.class.getName());
            this.customClassObject = (IncidentManagementInterface)ref.newInstance();
         }

         return this.customClassObject;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred in CustomIncidentToolManager.getCustomClassObject : ", (Throwable)var4);
         return null;
      }
   }
}
