package com.manageengine.ads.fw.common.table.api;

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
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ADSUITableAPI {
   private static final ADSUITableAPI ADSUI_TABLE_API = new ADSUITableAPI();
   private static final Logger LOGGER = Logger.getLogger(ADSUITableAPI.class.getName());

   private ADSUITableAPI() {
   }

   public static ADSUITableAPI getInstance() {
      return ADSUI_TABLE_API;
   }

   public String getTableData(HttpServletRequest req, HttpServletResponse res) throws IOException {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(req, res);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);

      try {
         JSONObject request = new JSONObject(clientRequestHandler.getRequestParameter("request"));
         if (!request.isNull("TABLE_NAME")) {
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
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception while getting table data : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      clientRequestHandler.writeResponse(responseBuilder.resolveStatusMsg(clientRequestHandler.getLocale()).getResponse());
      return null;
   }
}
