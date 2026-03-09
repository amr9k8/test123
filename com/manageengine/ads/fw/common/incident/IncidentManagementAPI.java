package com.manageengine.ads.fw.common.incident;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IncidentManagementAPI {
   private static volatile IncidentManagementAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(IncidentManagementAPI.class.getName());

   private IncidentManagementAPI() {
   }

   public static IncidentManagementAPI getInstance() {
      if (instance == null) {
         synchronized (IncidentManagementAPI.class) {
            if (instance == null) {
               instance = new IncidentManagementAPI();
            }
         }
      }

      return instance;
   }

   public String getAllIncidentTools(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         if (IncidentManagementUtil.checkAPIAccess(userId)) {
            IncidentManagementHandler.getAllToolsList(responseBuilder);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.getAllIncidentTools : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getConfigurationDetails(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         if (IncidentManagementUtil.checkAPIAccess(userId)) {
            String toolName = requestHandler.getRequestParameter("SELECTED_TOOL");
            IncidentManagementHandler.getConfigDetails(toolName, responseBuilder);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.getConfigurationDetails : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String testToolConnection(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         if (IncidentManagementUtil.checkAPIAccess(userId)) {
            String toolName = requestHandler.getRequestParameter("SELECTED_TOOL");
            IncidentManagementHandler.testConnection(toolName, I18N.getInstance().getBundle(request), responseBuilder);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.testToolConnection : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String testToolAuthentication(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         if (IncidentManagementUtil.checkAPIAccess(userId)) {
            IncidentManagementHandler.testAuthentication(request, responseBuilder);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.testToolAuthentication : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveConfigurationDetails(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         if (IncidentManagementUtil.checkAPIAccess(userId) && !CommonUtil.isDemo()) {
            IncidentManagementHandler.saveConfigurations(request, I18N.getInstance().getBundle(request), responseBuilder);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.saveConfigurationDetails : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   private ClientRequestHandler getRequestHandler(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      return requestHandler;
   }

   public ResponseBuilder getTicketDetails(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = this.getRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      Long userId = requestHandler.getUserID();

      try {
         JSONObject requestBody = new JSONObject(requestHandler.getRequestParameter("REQUEST"));
         if (IncidentManagementUtil.checkAPIAccess(userId, "VIEW_TICKETS", requestBody)) {
            requestBody.put("user_id", userId);
            requestBody.put("timezone", requestHandler.getTimeZone());
            requestBody.put("locale", request.getLocale());
            responseBuilder = IncidentManagementHandler.getTicketDetails(requestBody);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred in IncidentManagementAPI.getTicketDetails method : ", (Throwable)var7);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
