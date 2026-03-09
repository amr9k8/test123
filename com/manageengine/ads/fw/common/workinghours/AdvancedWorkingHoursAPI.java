package com.manageengine.ads.fw.common.workinghours;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class AdvancedWorkingHoursAPI {
   private static volatile AdvancedWorkingHoursAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(AdvancedWorkingHoursAPI.class.getName());

   public static AdvancedWorkingHoursAPI getInstance() {
      if (instance == null) {
         synchronized (AdvancedWorkingHoursAPI.class) {
            if (instance == null) {
               instance = new AdvancedWorkingHoursAPI();
            }
         }
      }

      return instance;
   }

   public static void getWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            responseBuilder.setCustomResponse(this.advancedWorkingHourHandler.getWorkingHours());
         }
      }).getResult();
   }

   public static void addWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            String requestString = this.req.getParameter("request");
            JSONObject request = requestString == null ? new JSONObject() : new JSONObject(requestString);
            this.advancedWorkingHourHandler.addWorkingHours(request);
         }
      }).getResult();
   }

   public static void updateWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            String requestString = this.req.getParameter("request");
            JSONObject request = requestString == null ? new JSONObject() : new JSONObject(requestString);
            AdvancedWorkingHour advancedWorkingHour = this.advancedWorkingHourHandler.updateWorkingHours(request);
            this.req.setAttribute("WORKING_HOURS", advancedWorkingHour.workingHours);
            if (request.optBoolean("isUpdateResponseRequired", false)) {
               responseBuilder.setCustomResponse(new JSONObject(advancedWorkingHour.toString()));
            }
         }
      }).getResult();
   }

   public static void enableOrDisableWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            String requestString = this.req.getParameter("request");
            JSONObject request = requestString == null ? new JSONObject() : new JSONObject(requestString);
            this.advancedWorkingHourHandler.enableOrDisableWorkingHours(request, request.getBoolean("enableStatus"));
         }
      }).getResult();
   }

   public static void setDefaultWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            String requestString = this.req.getParameter("request");
            JSONObject request = requestString == null ? new JSONObject() : new JSONObject(requestString);
            this.advancedWorkingHourHandler.setDefaultWorkingHours(request.getLong("unique_id"));
         }
      }).getResult();
   }

   public static void deleteWorkingHours(HttpServletRequest req, HttpServletResponse resp) throws Exception {
      (new AdvancedWorkingHoursAPI.RequestPreExecutor(req, resp) {
         @Override
         void execute(ResponseBuilder responseBuilder) throws Exception {
            String requestString = this.req.getParameter("request");
            JSONObject request = requestString == null ? new JSONObject() : new JSONObject(requestString);
            this.advancedWorkingHourHandler.deleteWorkingHours(request.getLong("unique_id"));
         }
      }).getResult();
   }

   abstract static class RequestPreExecutor {
      ClientRequestHandler requestHandler;
      AdvancedWorkingHourHandler advancedWorkingHourHandler;
      HttpServletRequest req;

      public RequestPreExecutor(HttpServletRequest req, HttpServletResponse resp) throws Exception {
         this.requestHandler = new ClientRequestHandler(req, resp);
         this.requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         this.advancedWorkingHourHandler = (AdvancedWorkingHourHandler)ObjectFactory.getInstance().getImpl("WORKING_HOURS_IMPL_CLASS");
         this.req = req;
      }

      abstract void execute(ResponseBuilder var1) throws Exception;

      public void getResult() throws Exception {
         ResponseBuilder responseBuilder = new ResponseBuilder();

         try {
            this.execute(responseBuilder);
         } catch (BaseStatusCode var3) {
            responseBuilder.setStatus(var3);
         } catch (Exception var4) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
            AdvancedWorkingHoursAPI.LOGGER.log(Level.SEVERE, "Exception occurred while performing the operation", (Throwable)var4);
         }

         this.requestHandler.writeResponse(responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
      }
   }
}
