package com.manageengine.ads.fw.common.reports.servlet;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.handler.ReportManagementHandler;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsManagementServletAPI {
   private static final Logger LOGGER = Logger.getLogger(ReportsManagementServletAPI.class.getName());
   private static final ReportsManagementServletAPI INSTANCE = new ReportsManagementServletAPI();

   public static synchronized ReportsManagementServletAPI getInstance() {
      return INSTANCE;
   }

   public void getReportsManagementDetails(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject reqJSONObject = new JSONObject(request);
            String operation = reqJSONObject.getString("OPERATION");
            switch (operation) {
               case "GET_PREDEFINED_REPORT_MODULES":
                  responseBuilder.setResponse(ReportsUtil.getReportModules(requestHandler.getUserID()));
                  break;
               case "GET_ALL_REPORT_CATEGORIES":
                  responseBuilder.setResponse(ReportsUtil.getReportCategories(requestHandler.getUserID(), reqJSONObject.optLong("MODULE")));
                  break;
               case "GET_REPORT_GROUPS_REPORTS":
                  responseBuilder.setResponse(ReportsUtil.getReportGroups(requestHandler.getUserID(), reqJSONObject.getLong("REPORT_GROUP_ID")));
                  break;
               default:
                  throw BaseStatusCode.getBaseStatusCode(65535);
            }

            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } catch (JSONException var10) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var10);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (DataAccessException var11) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var11);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         } catch (BaseStatusCode var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var12);
            responseBuilder.setStatus(var12);
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var13);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void reportsManagementActions(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject reqJSONObject = new JSONObject(request);
            String operation = reqJSONObject.getString("OPERATION");
            switch (operation) {
               case "ENABLE_DISABLE_REPORT_CATEGORIES":
                  ReportManagementHandler.enableOrDisableReportCategories(reqJSONObject, requestHandler.getUserID());
                  break;
               case "ENABLE_DISABLE_REPORT_GROUPS":
                  ReportManagementHandler.enableOrDisableReportGroups(reqJSONObject, requestHandler.getUserID());
                  break;
               case "ENABLE_DISABLE_REPORTS":
                  ReportManagementHandler.enableOrDisableReports(reqJSONObject, requestHandler.getUserID());
                  break;
               case "REPORT_CATEGORY_REORDER":
                  ReportManagementHandler.reorderReportsCategory(reqJSONObject, requestHandler.getUserID());
                  break;
               case "REPORT_GROUP_REORDER":
                  ReportManagementHandler.reorderReportGroups(reqJSONObject, requestHandler.getUserID());
                  break;
               case "REPORT_REORDER":
                  ReportManagementHandler.reorderReports(reqJSONObject, requestHandler.getUserID());
                  break;
               default:
                  throw BaseStatusCode.getBaseStatusCode(65535);
            }

            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } catch (JSONException var10) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var10);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (DataAccessException var11) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var11);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         } catch (BaseStatusCode var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var12);
            responseBuilder.setStatus(var12);
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsManagementServletAPI", (Throwable)var13);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
