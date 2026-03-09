package com.manageengine.ads.fw.common.table.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.table.structure.ADSUITableAddOnStructureProvider;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSUITableAddOnStructureServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ADSUITableAddOnStructureServlet.class.getName());

   protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
      this.doPost(req, res);
   }

   protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, resp);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String request = requestHandler.getRequestParameter("request");

      try {
         JSONObject reqJSONObject = null;
         if (request != null) {
            reqJSONObject = new JSONObject(request);
            String tableName = reqJSONObject.optString("TABLE_NAME", null);
            Long userId = requestHandler.getUserID();
            requestHandler.setContentType(ResponseType.APPLICATIONJSON);
            String operation = reqJSONObject.optString("OPERATION", null);
            if (operation != null) {
               byte var12 = -1;
               switch (operation.hashCode()) {
                  case 1343051210:
                     if (operation.equals("GET_CATEGORY_DETAILS")) {
                        var12 = 0;
                     }
                  default:
                     switch (var12) {
                        case 0:
                           JSONArray resultArray = ADSUITableAddOnStructureProvider.getCategoryStructure(tableName, requestHandler.getLocale());
                           responseBuilder.addKeyPair("alertWidgetData", resultArray);
                           responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
                     }
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ADS-UI Table AddOnStructure Servlet's POST Request", (Throwable)var13);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
