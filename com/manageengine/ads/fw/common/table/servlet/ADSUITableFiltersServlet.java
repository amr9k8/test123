package com.manageengine.ads.fw.common.table.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.table.filter.ADSUITableFilterDataProvider;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSUITableFiltersServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ADSUITableFiltersServlet.class.getName());

   protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      this.doPost(req, resp);
   }

   protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, resp);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String request = requestHandler.getRequestParameter("request");

      try {
         JSONObject reqJSONObject = null;
         if (request != null) {
            reqJSONObject = new JSONObject(request);
            reqJSONObject.put("conversionLocale", requestHandler.getLocale());
            Long userId = requestHandler.getUserID();
            String tableName = reqJSONObject.optString("TABLE_NAME", null);
            requestHandler.setContentType(ResponseType.APPLICATIONJSON);
            String operation = reqJSONObject.optString("OPERATION", null);
            if (operation != null) {
               switch (operation) {
                  case "GET_ALL_FILTERS":
                     JSONArray resultArray = ADSUITableFilterDataProvider.getFilters(userId, tableName, reqJSONObject);
                     responseBuilder.addKeyPair("filterData", resultArray);
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                     break;
                  case "GET_ALL_VIEWS":
                     responseBuilder.setResponse(ADSUITableFilterDataProvider.getAllViews(userId, tableName, reqJSONObject));
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                     break;
                  case "GET_FILTER_CRITERIA":
                     JSONArray filterData = ADSUITableFilterDataProvider.getFilterModelData(tableName, reqJSONObject);
                     responseBuilder.addKeyPair("filterData", filterData);
                     responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               }
            }
         }
      } catch (BaseStatusCode var14) {
         responseBuilder.setStatus(var14);
      } catch (Exception var15) {
         LOGGER.log(Level.INFO, "Exception while getting filter data : ", (Throwable)var15);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
