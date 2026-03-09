package com.manageengine.ads.fw.common.reports.servlet;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.handler.ReportsViewsHandler;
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

public class ReportsViewsServletAPI {
   private static final Logger LOGGER = Logger.getLogger(ReportsViewsServletAPI.class.getName());
   private static final ReportsViewsServletAPI INSTANCE = new ReportsViewsServletAPI();

   public static synchronized ReportsViewsServletAPI getInstance() {
      return INSTANCE;
   }

   public void getViewsDetails(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject reqJSONObject = new JSONObject(request);
            String operation = reqJSONObject.getString("OPERATION");
            ReportsUtil.modifyReportsRequest(reqJSONObject, requestHandler);
            byte var9 = -1;
            switch (operation.hashCode()) {
               case -112051702:
                  if (operation.equals("GET_VIEW_FIELDS")) {
                     var9 = 0;
                  }
               default:
                  switch (var9) {
                     case 0:
                        ReportsViewsHandler.getViewFields(reqJSONObject, requestHandler, responseBuilder);
                        responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                        break;
                     default:
                        throw BaseStatusCode.getBaseStatusCode(65535);
                  }
            }
         } catch (JSONException var10) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var10);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (DataAccessException var11) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var11);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         } catch (BaseStatusCode var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var12);
            responseBuilder.setStatus(var12);
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var13);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }

   public void viewsActions(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject reqJSONObject = new JSONObject(request);
            String operation = reqJSONObject.getString("OPERATION");
            switch (operation) {
               case "ADD_VIEW_TAB":
                  ReportsViewsHandler.addViewTab(reqJSONObject);
                  break;
               case "UPDATE_VIEW_TAB":
                  ReportsViewsHandler.updateViewTab(reqJSONObject);
                  break;
               case "DELETE_VIEW_TAB":
                  ReportsViewsHandler.deleteViewTab(reqJSONObject);
                  break;
               case "ENABLE_DISABLE_VIEW_TAB":
                  ReportsViewsHandler.enableDisableViewTab(reqJSONObject);
                  break;
               case "REORDER_VIEW_TABS":
                  ReportsViewsHandler.reOrderViewTabs(reqJSONObject);
                  break;
               default:
                  throw BaseStatusCode.getBaseStatusCode(65535);
            }

            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } catch (JSONException var10) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var10);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         } catch (DataAccessException var11) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var11);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
         } catch (BaseStatusCode var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var12);
            responseBuilder.setStatus(var12);
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred at ReportsViewsServletAPI", (Throwable)var13);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(65535));
         }
      } else {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
