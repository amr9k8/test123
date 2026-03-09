package com.manageengine.ads.fw.common.reports.servlet;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.handler.CustomReportsHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class CustomReportsAPI {
   private static volatile CustomReportsAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(CustomReportsAPI.class.getName());

   public static CustomReportsAPI getInstance() {
      if (instance == null) {
         synchronized (CustomReportsAPI.class) {
            if (instance == null) {
               instance = new CustomReportsAPI();
            }
         }
      }

      return instance;
   }

   public String getCustomReportsDefaults(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.getCustomReportsDefault(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String getCustomReportsGroups(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.getCustomReportGroups(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String addCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.addCustomReport(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String editCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.editCustomReport(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String updateCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.updateCustomReport(this.reqJSONObject, this.responseBuilder);
         }
      }).getResult();
   }

   public String deleteCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.deleteCustomReport(this.reqJSONObject);
         }
      }).getResult();
   }

   public String enableCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.enableCustomReport(this.reqJSONObject);
         }
      }).getResult();
   }

   public String disableCustomReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.disableCustomReport(this.reqJSONObject);
         }
      }).getResult();
   }

   public String getCustomReportCreators(HttpServletRequest request, HttpServletResponse response) throws IOException {
      return (new CustomReportsAPI.CustomReportsRequestHandler(request, response) {
         @Override
         void execute() throws Exception {
            this.status = CustomReportsHandler.getCustomReportCreators(this.responseBuilder);
         }
      }).getResult();
   }

   abstract class CustomReportsRequestHandler {
      ClientRequestHandler requestHandler;
      ResponseBuilder responseBuilder;
      int status = 65535;
      JSONObject reqJSONObject = new JSONObject();

      CustomReportsRequestHandler(HttpServletRequest req, HttpServletResponse res) {
         this.requestHandler = new ClientRequestHandler(req, res);
         this.responseBuilder = new ResponseBuilder();
         String request = this.requestHandler.getRequestParameter("request");
         if (request != null) {
            this.reqJSONObject = new JSONObject(request);
         }

         this.requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      }

      abstract void execute() throws Exception;

      public String getResult() throws IOException {
         if (this.reqJSONObject != null) {
            try {
               this.execute();
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(this.status));
               if (this.status == 2000) {
                  this.responseBuilder.setCustomStatusMsg(I18N.getInstance().getBundle().getString("ads.statuscode.displaytext.duplicateentry"));
               }
            } catch (BaseStatusCode var2) {
               this.responseBuilder.setStatus(var2);
            } catch (JSONException var3) {
               CustomReportsAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing CustomReportsAPI", (Throwable)var3);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            } catch (DataAccessException var4) {
               CustomReportsAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing CustomReportsAPI", (Throwable)var4);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
            } catch (Exception var5) {
               CustomReportsAPI.LOGGER.log(Level.SEVERE, "Exception occurred executing CustomReportsAPI", (Throwable)var5);
               this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
            }
         } else {
            this.responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }

         this.requestHandler.writeResponse(this.responseBuilder.resolveStatusMsg(this.requestHandler.getLocale()).getResponse());
         return null;
      }
   }
}
