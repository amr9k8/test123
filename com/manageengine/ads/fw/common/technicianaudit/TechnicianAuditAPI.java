package com.manageengine.ads.fw.common.technicianaudit;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.technicianaudit.fields.TechnicianAuditFieldHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianAuditAPI {
   private static final Logger LOGGER = Logger.getLogger(TechnicianAuditAPI.class.getName());
   private static volatile TechnicianAuditAPI instance = null;

   private TechnicianAuditAPI() {
   }

   public static TechnicianAuditAPI getInstance() {
      if (instance == null) {
         synchronized (TechnicianAuditAPI.class) {
            if (instance == null) {
               instance = new TechnicianAuditAPI();
            }
         }
      }

      return instance;
   }

   public String getFields(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      int status;
      try {
         responseBuilder.setResponse(TechnicianAuditFieldHandler.getFields(UserHandler.getUserId()));
         status = 0;
      } catch (Exception var7) {
         status = 65535;
         LOGGER.log(Level.SEVERE, "Exception while getFields()", (Throwable)var7);
      }

      responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status));
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveFields(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      int status;
      try {
         String requestString = request.getParameter("request");
         JSONObject requestJSON = new JSONObject(requestString);
         JSONArray fields = new JSONArray(String.valueOf(requestJSON.get("FIELDS")));
         TechnicianAuditFieldHandler.setFields(UserHandler.getUserId(), fields);
         status = 0;
      } catch (Exception var9) {
         status = 65535;
         LOGGER.log(Level.SEVERE, "Exception while saveFields()", (Throwable)var9);
      }

      responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status));
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getTechnicianGroups(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         responseBuilder.setResponse(TechnicianAuditHandler.getTechnicianDetails());
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (Exception var6) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         LOGGER.log(Level.SEVERE, "Exception while getTechnicianGroups()", (Throwable)var6);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
