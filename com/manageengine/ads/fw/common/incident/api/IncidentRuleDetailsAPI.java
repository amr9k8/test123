package com.manageengine.ads.fw.common.incident.api;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentBasicDataProvider;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentRuleDataProvider;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentRuleUpdater;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentRuleDetailsAPI {
   private static final IncidentRuleDetailsAPI INCIDENT_RULE_DETAILS_API = new IncidentRuleDetailsAPI();
   private static final Logger LOGGER = Logger.getLogger(IncidentRuleDetailsAPI.class.getName());

   public static IncidentRuleDetailsAPI getInstance() {
      return INCIDENT_RULE_DETAILS_API;
   }

   private IncidentRuleDetailsAPI() {
   }

   public String getCreateIncidentRuleDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject responseJson = null;

      try {
         ADSResourceBundle resourceBundle = null;

         try {
            resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         } catch (Exception var8) {
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         responseJson = new JSONObject();
         responseJson.put("OPERATORS", IncidentRuleDataProvider.getCriteriaFieldComparisonOptions(resourceBundle));
         responseJson.put("FIELDS", IncidentRuleDataProvider.getIncidentRuleCriteriaFieldDetails(requestHandler.getUserID(), resourceBundle));
         responseJson.put("ASSIGNEE", IncidentAdapterFactory.getIncidentDetailsAdapter().getUsersList(requestHandler.getUserID(), false));
         responseJson.put(
            "SEVERITY", IncidentBasicDataProvider.getSeverityOrStatusTableData(IncidentDBUtil.getSeverityDO(null), "ADSIncidentSeverity", resourceBundle)
         );
         responseBuilder.setResponse(responseJson);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (DataAccessException var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident rule data : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var10) {
         responseBuilder.setStatus(var10);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String editIncidentRuleDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      JSONObject responseJson = null;

      try {
         Long incidentRuleId = requestJSON.optLong("INCIDENT_RULE_ID", -1L);
         if (incidentRuleId <= 0L) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         if (!IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToCreateOrEditRule(requestHandler.getUserID(), incidentRuleId)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         ADSResourceBundle resourceBundle = null;

         try {
            resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         } catch (Exception var11) {
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         responseJson = new JSONObject()
            .put("INCIDENT_RULE_DATA", IncidentRuleDataProvider.getIncidentRuleDetails(requestHandler.getUserID(), incidentRuleId, resourceBundle));
         responseBuilder.setResponse(responseJson);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident rule data : ", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var13) {
         responseBuilder.setStatus(var13);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String createOrUpdateIncidentRule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      JSONObject responseJson = null;

      try {
         JSONObject incidentRuleJson = requestJSON.optJSONObject("INCIDENT_RULE_DATA");
         if (incidentRuleJson == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         Long incidentRuleId = incidentRuleJson.optLong("INCIDENT_RULE_ID", -1L);
         if (!IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToCreateOrEditRule(requestHandler.getUserID(), incidentRuleId)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         responseJson = IncidentRuleUpdater.createOrUpdateIncidentRuleDetails(requestHandler.getUserID(), incidentRuleId, incidentRuleJson);
         responseBuilder.setResponse(responseJson);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (DataAccessException var10) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident rule data : ", (Throwable)var10);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var11) {
         responseBuilder.setStatus(var11);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public void enableIncidentRule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      this.enableOrDisableIncidentRule(request, response, true);
   }

   public void disableIncidentRule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      this.enableOrDisableIncidentRule(request, response, false);
   }

   public String enableOrDisableIncidentRule(HttpServletRequest request, HttpServletResponse response, Boolean enableStatus) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);

      try {
         JSONArray incidentRuleIdsJSONArray = requestJSON.optJSONArray("INCIDENT_RULE_ID");
         if (incidentRuleIdsJSONArray == null || incidentRuleIdsJSONArray.length() <= 0) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         Long[] incidentRuleIds = JSONUtil.toLongArray(incidentRuleIdsJSONArray);
         if (!IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToCreateOrEditRule(requestHandler.getUserID(), incidentRuleIds)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         if (IncidentRuleUpdater.enableOrDisableIncidentRules(requestHandler.getUserID(), incidentRuleIds, enableStatus)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
         }
      } catch (DataAccessException var10) {
         LOGGER.log(Level.SEVERE, "Exception while enable or disable incident rule data : ", (Throwable)var10);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var11) {
         responseBuilder.setStatus(var11);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String deleteIncidentRule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      JSONObject responseJson = null;

      try {
         JSONArray incidentRuleIdsArray = requestJSON.getJSONArray("INCIDENT_RULE_ID");
         Long[] incidentRuleIds = JSONUtil.toLongArray(incidentRuleIdsArray);
         if (!IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToDeleteRules(requestHandler.getUserID(), incidentRuleIds)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         responseJson = IncidentRuleUpdater.deleteIncidentRules(requestHandler.getUserID(), incidentRuleIds);
         responseBuilder.setResponse(responseJson);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (DataAccessException var10) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident rule data : ", (Throwable)var10);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var11) {
         responseBuilder.setStatus(var11);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
