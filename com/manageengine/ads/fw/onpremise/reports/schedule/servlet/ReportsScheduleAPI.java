package com.manageengine.ads.fw.onpremise.reports.schedule.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.onpremise.reports.schedule.handler.ReportsScheduleHandler;
import java.io.IOException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsScheduleAPI {
   private static final Logger LOGGER = Logger.getLogger(ReportsScheduleAPI.class.getName());
   private static volatile ReportsScheduleAPI instance = null;

   public static ReportsScheduleAPI getInstance() {
      if (instance == null) {
         synchronized (ReportsScheduleAPI.class) {
            if (instance == null) {
               instance = new ReportsScheduleAPI();
            }
         }
      }

      return instance;
   }

   public String addOrUpdateSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsScheduleAPI.ReportScheduleRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.responseBuilder.setResponse(ReportsScheduleHandler.addOrUpdateSchedule(this.userId, this.reqJSONObject, this.locale));
         }
      }).getResult();
   }

   public String enableDisableSchedules(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsScheduleAPI.ReportScheduleRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ReportsScheduleHandler.enableDisableSchedules(this.userId, this.reqJSONObject);
         }
      }).getResult();
   }

   public String deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsScheduleAPI.ReportScheduleRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ReportsScheduleHandler.deleteSchedule(this.userId, this.reqJSONObject);
         }
      }).getResult();
   }

   public String getExportDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsScheduleAPI.ReportScheduleRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.responseBuilder.addKeyPair("SCHEDULE_DETAILS", ReportsScheduleHandler.getExportDetails(this.userId, this.reqJSONObject));
            this.responseBuilder.setCustomResponse(ReportsScheduleHandler.getReportScheduleInfo(this.userId, this.reqJSONObject));
         }
      }).getResult();
   }

   public String getGroupElementData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsScheduleAPI.ReportScheduleRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.responseBuilder.setCustomResponse(ReportsScheduleHandler.getGroupElementData());
         }
      }).getResult();
   }

   abstract class ReportScheduleRequestHandler {
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      JSONObject reqJSONObject;
      Long userId;
      Locale locale;

      ReportScheduleRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
         this.userId = this.requestHandler.getUserID();
         this.locale = this.requestHandler.getLocale();
         this.responseBuilder = new ResponseBuilder();
         String request = this.requestHandler.getRequestParameter("request");
         if (request != null) {
            this.reqJSONObject = new JSONObject(request);
         }
      }

      abstract void execute() throws Exception;

      public String getResult() throws IOException {
         if (this.reqJSONObject != null) {
            try {
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
               this.execute();
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } catch (BaseStatusCode var2) {
               this.responseBuilder.setStatus(var2);
            } catch (JSONException var3) {
               ReportsScheduleAPI.LOGGER.log(Level.INFO, var3.getMessage(), (Throwable)var3);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            } catch (Exception var4) {
               ReportsScheduleAPI.LOGGER.log(Level.INFO, var4.getMessage(), (Throwable)var4);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
            }
         } else {
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
