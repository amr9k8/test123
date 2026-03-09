package com.manageengine.ads.fw.common.table.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class TableStructureServlet extends HttpServlet {
   public void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      this.doPost(req, resp);
   }

   public void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(req, resp);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         String request = requestHandler.getRequestParameter("params");
         if (request == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         JSONObject reqJsonObject = new JSONObject(request);
         JSONArray array = reqJsonObject.getJSONArray("TABLES");

         for (int index = 0; index < array.length(); index++) {
            JSONObject requestObject = array.getJSONObject(index);
            String tableName = requestObject.optString("TABLE_NAME", null);
            if (requestObject.has("OPERATION") && "EditTableColumns".equalsIgnoreCase(requestObject.optString("OPERATION", null))) {
               ClientTableStructureHandler.editColumn(requestObject, requestHandler.getLocale());
            }

            JSONObject result = ClientTableStructureHandler.getTableStructure(new TableUniqueIdentifier(array.getJSONObject(index), requestHandler.getLocale()));
            responseBuilder.addKeyPair("TABLE_STRUCTURE", result);
         }

         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      } catch (BaseStatusCode var12) {
         responseBuilder.setStatus(var12);
      } catch (Exception var13) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
   }
}
