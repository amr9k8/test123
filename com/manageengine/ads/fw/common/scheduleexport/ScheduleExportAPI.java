package com.manageengine.ads.fw.common.scheduleexport;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ScheduleExportAPI {
   private static final Logger LOGGER = Logger.getLogger(ScheduleExportAPI.class.getName());
   private static volatile ScheduleExportAPI instance = null;

   private ScheduleExportAPI() {
   }

   public static ScheduleExportAPI getInstance() {
      if (instance == null) {
         synchronized (ScheduleExportAPI.class) {
            if (instance == null) {
               instance = new ScheduleExportAPI();
            }
         }
      }

      return instance;
   }

   public String createSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.reqJSONObject.put("userId", this.requestHandler.getUserID());
            this.reqJSONObject.put("uniqueId", UUID.randomUUID().toString());
            this.reqJSONObject.put("locale", this.requestHandler.getLocale());
            ScheduleExportHandler.createSchedule(this.reqJSONObject);
         }
      }).getResult();
   }

   public String enableOrDisableSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ScheduleExportHandler.enableOrDisableSchedule(this.reqJSONObject);
         }
      }).getResult();
   }

   public String deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ScheduleExportHandler.deleteSchedule(this.reqJSONObject);
         }
      }).getResult();
   }

   public String editSchedule(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.reqJSONObject.put("userId", this.requestHandler.getUserID());
            this.reqJSONObject.put("uniqueId", UUID.randomUUID().toString());
            this.reqJSONObject.put("locale", this.requestHandler.getLocale());
            ScheduleExportHandler.editSchedule(this.reqJSONObject);
         }
      }).getResult();
   }

   public String getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            JSONObject result = ScheduleExportHandler.getScheduleDetails(this.reqJSONObject);
            this.responseBuilder.setResponse(result);
            this.status = 0;
         }
      }).getResult();
   }

   public String getInitialData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            JSONObject result = ScheduleExportHandler.getInitialData();
            this.responseBuilder.setResponse(result);
            this.status = 0;
         }
      }).getResult();
   }

   public String downloadExport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ScheduleExportAPI.ScheduleExportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ScheduleExportHandler.downloadExport(this.requestHandler, this.response);
         }
      }).getResult();
   }

   abstract static class ScheduleExportRequestHandler {
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      HttpServletResponse response;
      int status = 0;
      JSONObject reqJSONObject;

      ScheduleExportRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.response = res;
         this.requestHandler = new ClientRequestHandler(req, res);
         this.responseBuilder = new ResponseBuilder();
         if (this.requestHandler.getRequestParameter("request") != null) {
            this.reqJSONObject = new JSONObject(this.requestHandler.getRequestParameter("request"));
         }
      }

      abstract void execute() throws Exception;

      public String getResult() throws IOException {
         try {
            this.execute();
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(this.status));
         } catch (BaseStatusCode var2) {
            ScheduleExportAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing ScheduleExportAPI", (Throwable)var2);
            this.responseBuilder.setStatus(var2);
         } catch (JSONException var3) {
            ScheduleExportAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing ScheduleExportAPI", (Throwable)var3);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (Exception var4) {
            ScheduleExportAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing ScheduleExportAPI", (Throwable)var4);
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
