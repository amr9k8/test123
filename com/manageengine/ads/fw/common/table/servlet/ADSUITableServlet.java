package com.manageengine.ads.fw.common.table.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.model.ADSUITableModel;
import com.manageengine.ads.fw.common.table.model.ADSUITableModelContainer;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ADSUITableServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ADSUITableServlet.class.getName());

   protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      this.doPost(req, resp);
   }

   protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(req, resp);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);

      try {
         JSONObject request = new JSONObject(clientRequestHandler.getRequestParameter("request"));
         if (!request.isNull("TABLE_NAME")) {
            String tableName = request.optString("TABLE_NAME", null);
            TableUniqueIdentifier tableIdentifier = new TableUniqueIdentifier(request, clientRequestHandler.getLocale());
            if (request.optBoolean("clearCache", false)) {
               ClientTableStructureHandler.removeTableStructureFromCache(tableIdentifier);
            }

            if (request.optBoolean("INCLUDE_STRUCTURE", false)) {
               JSONObject tableStructure = ClientTableStructureHandler.getTableStructure(tableIdentifier);
               if (request.optBoolean("INCLUDE_FILTER", false)) {
                  tableStructure.put(
                     "filterData", ClientTableStructureHandler.getTableFilterStructure(tableIdentifier, clientRequestHandler.getUserID(), request)
                  );
               }

               responseBuilder.addKeyPair("TABLE_STRUCTURE", tableStructure);
            }

            ADSUITableModel model = ADSUITableModelContainer.getModel(tableIdentifier);
            model.execute(clientRequestHandler, request, responseBuilder);
            if (!responseBuilder.hasKey("STATUS_MSG")) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            }
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ADS-UI Table Servlet's POST Request", (Throwable)var10);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      clientRequestHandler.writeResponse(responseBuilder.resolveStatusMsg(clientRequestHandler.getLocale()).getResponse());
   }
}
