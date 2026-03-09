package com.manageengine.ads.fw.common.table.api;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.table.adapter.TableViewAdapter;
import com.manageengine.ads.fw.common.table.filter.ADSUITableViewsHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ADSUITableViewAPI {
   private static final ADSUITableViewAPI ADSUI_TABLE_VIEW_API = new ADSUITableViewAPI();
   private static final Logger LOGGER = Logger.getLogger(ADSUITableViewAPI.class.getName());

   private ADSUITableViewAPI() {
   }

   public static ADSUITableViewAPI getInstance() {
      return ADSUI_TABLE_VIEW_API;
   }

   public String getTableViewDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      JSONObject responseJson = null;
      String requestParameter = requestHandler.getRequestParameter("request");

      try {
         JSONObject reqJSONObject = null;
         if (requestParameter != null) {
            Long userId = requestHandler.getUserID();
            TableViewAdapter tableViewAdapter = (TableViewAdapter)ObjectFactory.getInstance().getImpl("UI_TABLE_VIEW_ADAPTER_IMPL_CLASS");
            reqJSONObject = new JSONObject(requestParameter);
            Long viewId = reqJSONObject.getLong("VIEW_ID");
            boolean viewAccess = tableViewAdapter.isViewAccessGranted(userId, viewId);
            responseJson = ADSUITableViewsHandler.getViewDetails(userId, viewId, requestHandler.getLocale(), viewAccess);
            responseBuilder.setResponse(responseJson);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         }
      } catch (DataAccessException var12) {
         LOGGER.log(Level.INFO, "Exception while getting table view data : ", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var13) {
         responseBuilder.setStatus(var13);
      } catch (Exception var14) {
         LOGGER.log(Level.INFO, "Exception while getting view data : ", (Throwable)var14);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveTableViewDetails(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestParameter = requestHandler.getRequestParameter("request");

      try {
         JSONObject reqJSONObject = null;
         if (requestParameter != null) {
            reqJSONObject = new JSONObject(requestParameter);
            Long userId = requestHandler.getUserID();
            TableViewAdapter tableViewAdapter = (TableViewAdapter)ObjectFactory.getInstance().getImpl("UI_TABLE_VIEW_ADAPTER_IMPL_CLASS");
            Long viewId = reqJSONObject.optLong("VIEW_ID", -1L);
            boolean saveAccess = tableViewAdapter.isUpdateAccessGranted(userId, viewId);
            tableViewAdapter.processRequestData(reqJSONObject);
            JSONObject responseJson = ADSUITableViewsHandler.saveView(userId, reqJSONObject, saveAccess);
            responseBuilder.setResponse(responseJson);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         }
      } catch (DataAccessException var12) {
         LOGGER.log(Level.INFO, "Exception while saving table view data : ", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var13) {
         responseBuilder.setStatus(var13);
      } catch (Exception var14) {
         LOGGER.log(Level.INFO, "Exception while saving view data : ", (Throwable)var14);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String deleteTableView(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String requestParameter = requestHandler.getRequestParameter("request");

      try {
         JSONObject reqJSONObject = null;
         if (requestParameter != null) {
            reqJSONObject = new JSONObject(requestParameter);
            Long userId = requestHandler.getUserID();
            TableViewAdapter tableViewAdapter = (TableViewAdapter)ObjectFactory.getInstance().getImpl("UI_TABLE_VIEW_ADAPTER_IMPL_CLASS");
            Long viewId = reqJSONObject.getLong("VIEW_ID");
            boolean deleteAccess = tableViewAdapter.isDeleteAccessGranted(userId, viewId);
            if (ADSUITableViewsHandler.deleteView(userId, viewId, deleteAccess)) {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7433));
            }
         }
      } catch (DataAccessException var11) {
         LOGGER.log(Level.INFO, "Exception while deleting table view : ", (Throwable)var11);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7429));
      } catch (BaseStatusCode var12) {
         responseBuilder.setStatus(var12);
      } catch (Exception var13) {
         LOGGER.log(Level.INFO, "Exception while deleting view : ", (Throwable)var13);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
