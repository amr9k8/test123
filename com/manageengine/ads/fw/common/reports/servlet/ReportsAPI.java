package com.manageengine.ads.fw.common.reports.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.adapter.ReportsHandlerInterface;
import com.manageengine.ads.fw.common.reports.handler.ReportsHandler;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsAPI {
   private static final Logger LOGGER = Logger.getLogger(ReportsAPI.class.getName());
   private static volatile ReportsAPI instance = null;

   private ReportsAPI() {
   }

   public static ReportsAPI getInstance() {
      if (instance == null) {
         synchronized (ReportsAPI.class) {
            if (instance == null) {
               instance = new ReportsAPI();
            }
         }
      }

      return instance;
   }

   public String getOuterFrameData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ReportsHandlerInterface reportHandler = ReportsFactory.getInstance().getOuterFrameHandlerAdapter();
            if (reportHandler != null) {
               this.status = reportHandler.getOuterFrameData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
            }
         }
      }).getResult();
   }

   public String getInnerFrameData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            ReportsHandlerInterface reportHandler = ReportsFactory.getInstance().getInnerFrameHandlerAdapter();
            if (reportHandler != null) {
               this.status = reportHandler.getInnerFrameData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
            }
         }
      }).getResult();
   }

   public String getViewTabData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getViewTabData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getTopLeastData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getTopLeastData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getTopData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getTopData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getLeastData(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getLeastData(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getFilterFields(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getFilterFields(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getPinToDashboardDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return this.pinToDashboard(request, response);
   }

   public String pinToDashboard(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.pinToDashboard(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getFields(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getFields(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String saveFields(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.saveFields(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String getAllCategories(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getAllCategories(this.reqJSONObject, this.responseBuilder, this.requestHandler.getUserID());
         }
      }).getResult();
   }

   public String getReportListforCategory(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getReportListforCategory(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String addRemoveFields(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.addRemoveFields(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getCriteriaFields(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getCriteriaFields(this.reqJSONObject, this.responseBuilder, this.requestHandler);
         }
      }).getResult();
   }

   public String getReportDetailsForUITable(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getReportDetailsForUITable(this.reqJSONObject, this.requestHandler, this.responseBuilder);
         }
      }).getResult();
   }

   public String getSelectedReportDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new ReportsAPI.ReportRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = ReportsHandler.getSelectedReportDetails(this.reqJSONObject, this.responseBuilder, this.requestHandler.getLocale());
         }
      }).getResult();
   }

   abstract class ReportRequestHandler {
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      int status = 65535;
      JSONObject reqJSONObject;

      ReportRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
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
               ReportsUtil.modifyReportsRequest(this.reqJSONObject, this.requestHandler);
               this.execute();
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(this.status));
            } catch (BaseStatusCode var2) {
               this.responseBuilder.setStatus(var2);
            } catch (JSONException var3) {
               ReportsAPI.LOGGER.log(Level.SEVERE, "Exception occurred at ReportsAPI", (Throwable)var3);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            } catch (Exception var4) {
               ReportsAPI.LOGGER.log(Level.SEVERE, "Exception occurred at ReportsAPI", (Throwable)var4);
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
