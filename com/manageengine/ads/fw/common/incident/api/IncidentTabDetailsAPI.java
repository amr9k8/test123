package com.manageengine.ads.fw.common.incident.api;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentBasicDataProvider;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentTabDataProvider;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentBasicDataUpdater;
import com.manageengine.ads.fw.common.incident.data.updater.IncidentTabDataUpdater;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IncidentTabDetailsAPI {
   private static final IncidentTabDetailsAPI INCIDENT_TAB_DETAILS_API = new IncidentTabDetailsAPI();
   private static final Logger LOGGER = Logger.getLogger(IncidentTabDetailsAPI.class.getName());

   public static IncidentTabDetailsAPI getInstance() {
      return INCIDENT_TAB_DETAILS_API;
   }

   private IncidentTabDetailsAPI() {
   }

   public String getIncidentTabUIDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject responseObject = IncidentTabDataProvider.getIncidentTabUIDetails(requestHandler.getLocale());
         responseBuilder.setResponse(responseObject);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (DataAccessException var6) {
         LOGGER.log(Level.SEVERE, "DataAccess exception while getting incident data : ", (Throwable)var6);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getIncidentTabData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);
      if (requestJSON != null && requestJSON.has("INCIDENT_ID")) {
         Long incidentId = requestJSON.getLong("INCIDENT_ID");
         if (IncidentBasicDataProvider.isAccessGrantedForViewIncident(requestHandler.getUserID(), incidentId)) {
            try {
               JSONObject responseObject = IncidentTabDataProvider.getIncidentTabDetails(
                  incidentId, requestHandler.getUserID(), requestJSON, requestHandler.getLocale(), requestHandler.getTimeZone()
               );
               responseBuilder.setResponse(responseObject);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } catch (DataAccessException var9) {
               LOGGER.log(Level.SEVERE, "DataAccess exception while getting incident data : ", (Throwable)var9);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
            } catch (BaseStatusCode var10) {
               responseBuilder.setStatus(var10);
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

   public String updateIncidentTabData(HttpServletRequest request, HttpServletResponse response) throws IOException {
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
                  JSONObject responseObject = IncidentTabDataUpdater.updateIncidentDetails(
                     incidentId, requestHandler.getUserID(), null, requestJSON, requestHandler.getTimeZone(), requestHandler.getLocale()
                  );
                  boolean isNotesAvailable = IncidentAdapterFactory.getIncidentDetailsAdapter().isNotesAvailable(requestJSON);
                  if (isNotesAvailable) {
                     IncidentBasicDataUpdater.setIsNotesAvailable(incidentId, isNotesAvailable);
                  }

                  responseBuilder.setResponse(responseObject);
                  responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               }
            } catch (BaseStatusCode var10) {
               responseBuilder.setStatus(var10);
            } catch (DataAccessException var11) {
               LOGGER.log(Level.SEVERE, "Exception while updating incident tab data : ", (Throwable)var11);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
            } catch (Exception var12) {
               LOGGER.log(Level.SEVERE, "Exception while updating incident tab data : ", (Throwable)var12);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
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

   public String getUnsavedIncidentTabData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestString = requestHandler.getRequestParameter("request");
      JSONObject requestJSON = new JSONObject(requestString);

      try {
         JSONObject responseObject = IncidentTabDataProvider.getUnsavedIncidentTabDetails(
            requestHandler.getUserID(), requestJSON, requestHandler.getTimeZone(), requestHandler.getLocale()
         );
         responseBuilder.setResponse(responseObject);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (DataAccessException var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting unsaved incident tab data : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
