package com.manageengine.ads.fw.common.incident.api;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentBasicDataProvider;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentBasicDataUpdater;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentTabDataUpdater;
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

public class IncidentDetailsAPI {
   private static final IncidentDetailsAPI INCIDENT_DETAILS_API = new IncidentDetailsAPI();
   private static final Logger LOGGER = Logger.getLogger(IncidentDetailsAPI.class.getName());

   public static IncidentDetailsAPI getInstance() {
      return INCIDENT_DETAILS_API;
   }

   private IncidentDetailsAPI() {
   }

   public String getIncidentDropDownDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject responseJson = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = null;

         try {
            resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         } catch (Exception var8) {
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentFeatureAllowed(requestHandler.getUserID())) {
            responseJson.put("ASSIGNEE", IncidentBasicDataProvider.getUsersWithUnassignedOption(requestHandler.getUserID(), resourceBundle));
            responseJson.put(
               "SEVERITY", IncidentBasicDataProvider.getSeverityOrStatusTableData(IncidentDBUtil.getSeverityDO(null), "ADSIncidentSeverity", resourceBundle)
            );
            responseJson.put(
               "STATUS", IncidentBasicDataProvider.getSeverityOrStatusTableData(IncidentDBUtil.getStatusDO(null), "ADSIncidentStatus", resourceBundle)
            );
            responseBuilder.setResponse(responseJson);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         }
      } catch (DataAccessException var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident data : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var10) {
         responseBuilder.setStatus(var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while getting new incident data : ", (Throwable)var11);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getIncidentList(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);

      try {
         Integer startValue = requestJSON.getInt("START_FROM");
         Integer limit = requestJSON.getInt("LIMIT") + 1;
         String searchValue = requestJSON.getString("SEARCH_VALUE");
         if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentFeatureAllowed(requestHandler.getUserID())) {
            JSONArray incidentJSONArray = IncidentBasicDataProvider.getIncidentList(requestHandler.getUserID(), startValue, limit, searchValue);
            if (incidentJSONArray == null || incidentJSONArray.length() <= 0) {
               throw BaseStatusCode.getBaseStatusCode(7430);
            }

            JSONObject responseJson = new JSONObject();
            boolean showMoreDetailsLink = incidentJSONArray.length() == limit;
            responseJson.put("SHOW_MORE_DETAILS", showMoreDetailsLink);
            incidentJSONArray.remove(limit - 1);
            responseJson.put("INCIDENT_LIST", incidentJSONArray);
            responseBuilder.setResponse(responseJson);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         }
      } catch (BaseStatusCode var13) {
         responseBuilder.setStatus(var13);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception while creating incident : ", (Throwable)var14);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveNewIncident(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);

      try {
         if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentFeatureAllowed(requestHandler.getUserID())) {
            if (IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToCreateIncident(requestHandler.getUserID())) {
               JSONObject createJSON = requestJSON.getJSONObject("INCIDENT_DATA");
               boolean isNotesAvailable = IncidentAdapterFactory.getIncidentDetailsAdapter().isNotesAvailable(createJSON);
               JSONObject responseJSON = IncidentBasicDataUpdater.createIncident(
                  requestHandler.getUserID(), createJSON, isNotesAvailable, requestHandler.getLocale(), false
               );
               if (responseJSON.has("INCIDENT_ID") && createJSON.has("INCIDENT_TAB_DATA")) {
                  Long incidentId = responseJSON.getLong("INCIDENT_ID");
                  JSONObject createTabJSON = new JSONObject(createJSON.get("INCIDENT_TAB_DATA").toString());
                  responseJSON = IncidentTabDataUpdater.updateIncidentDetails(
                     incidentId,
                     requestHandler.getUserID(),
                     responseJSON.getLong("CREATED_TIME"),
                     createTabJSON,
                     requestHandler.getTimeZone(),
                     requestHandler.getLocale()
                  );
               }

               responseBuilder.setResponse(responseJSON);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         }
      } catch (BaseStatusCode var12) {
         responseBuilder.setStatus(var12);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception while creating incident : ", (Throwable)var13);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getIncidentBasicDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      if (requestJSON != null && requestJSON.has("INCIDENT_ID")) {
         Long incidentId = requestJSON.getLong("INCIDENT_ID");
         if (IncidentBasicDataProvider.isAccessGrantedForViewIncident(requestHandler.getUserID(), incidentId)) {
            try {
               if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentFeatureAllowed(requestHandler.getUserID())) {
                  JSONObject responseObject = IncidentBasicDataProvider.getIncidentDetails(
                     incidentId, requestHandler.getUserID(), requestJSON, requestHandler.getLocale(), requestHandler.getTimeZone()
                  );
                  responseBuilder.setResponse(responseObject);
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               }
            } catch (DataAccessException var9) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
            } catch (BaseStatusCode var10) {
               responseBuilder.setStatus(var10);
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, "Exception while getting incident basic details : ", (Throwable)var11);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            }
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String updateIncidentBasicDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      if (requestJSON != null && requestJSON.has("INCIDENT_ID")) {
         Long incidentId = requestJSON.getLong("INCIDENT_ID");
         if (IncidentBasicDataUpdater.isAccessGrantedForEditIncident(requestHandler.getUserID(), incidentId)) {
            try {
               if (IncidentAdapterFactory.getIncidentUtilAdapter().isIncidentFeatureAllowed(requestHandler.getUserID())) {
                  JSONObject responseObject = IncidentBasicDataUpdater.updateIncidentDetails(
                     incidentId, requestHandler.getUserID(), requestJSON, requestHandler.getLocale()
                  );
                  responseBuilder.setResponse(responseObject);
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               }
            } catch (DataAccessException var9) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
            } catch (BaseStatusCode var10) {
               responseBuilder.setStatus(var10);
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, "Exception while updating incident basic details : ", (Throwable)var11);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            }
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String deleteIncident(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      if (requestJSON != null && requestJSON.has("INCIDENT_ID")) {
         Long[] incidentIds = JSONUtil.toLongArray(requestJSON.getJSONArray("INCIDENT_ID"));
         if (IncidentBasicDataUpdater.isAccessGrantedToDeleteIncidents(requestHandler.getUserID(), incidentIds)) {
            try {
               IncidentTabDataUpdater.deleteIncidents(incidentIds);
               if (IncidentBasicDataUpdater.deleteIncident(incidentIds)) {
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               } else {
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7433));
               }
            } catch (BaseStatusCode var9) {
               responseBuilder.setStatus(var9);
            }
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
