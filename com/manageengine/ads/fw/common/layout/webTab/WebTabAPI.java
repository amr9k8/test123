package com.manageengine.ads.fw.common.layout.webTab;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.LayoutAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class WebTabAPI {
   private static final Logger LOGGER = Logger.getLogger(WebTabAPI.class.getName());
   private static volatile WebTabAPI instance = null;
   private static final LayoutAdapter LAYOUT_ADAPTER_IMPL;

   public static WebTabAPI getInstance() {
      if (instance == null) {
         synchronized (WebTabAPI.class) {
            if (instance == null) {
               instance = new WebTabAPI();
            }
         }
      }

      return instance;
   }

   public String addWebTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         WebTabAdapter tabAdapter = (WebTabAdapter)ObjectFactory.getInstance().getImpl("WEB_TAB_ADAPTER_IMPL");
         if (!tabAdapter.isAllowedToAddWebTab()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED");
         } else {
            Long widgetCount = DBUtil.getCount("FwWebTabs", new Criteria(Column.getColumn("FwWebTabs", "IS_DEFAULT"), Boolean.FALSE, 0));
            Long maxCount = tabAdapter.getMaxTabLimit();
            if (widgetCount >= maxCount) {
               JSONObject responseJSON = new JSONObject();
               responseJSON.put("errorMsg", I18NUtil.getMessage("ads.webtab.error.max_webtab_creation_limit_reached", String.valueOf(maxCount)));
               responseJSON.put("Status", "Failed");
               responseJSON.put("STATUS_CODE", 7000);
               CommonUtil.setResponseJSON(response, responseJSON.toString());
            } else {
               String tabName = request.getParameter("TAB_NAME");
               JSONObject params = new JSONObject();
               params.put("TAB_NAME", tabName);
               params.put("PRIORITY", request.getParameter("PRIORITY"));
               params.put("CONTAINER_PARAMS", new JSONObject(request.getParameter("CONTAINER_PARAMS")));
               JSONObject result = WebTabHandler.addTabDetails(params);
               responseBuilder.addKeyPair("TAB_ID", result.optLong("TAB_ID"));
               responseBuilder.addKeyPair("LAYOUT_ID", result.optLong("LAYOUT_ID"));
               responseBuilder.addKeyPair("STATUS_CODE", 7000);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while adding web tab", (Throwable)var11);
      }

      return null;
   }

   public static void deleteWebTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            String tabName = request.getParameter("TAB_NAME");
            Long tabId = Long.valueOf(request.getParameter("TAB_ID"));
            Long layoutId = Long.valueOf(request.getParameter("LAYOUT_ID"));
            JSONObject params = new JSONObject();
            params.put("TAB_NAME", tabName);
            params.put("tabId", tabId);
            params.put("layoutId", layoutId);
            WebTabHandler.removeWebTab(params);
            responseBuilder.addKeyPair("TAB_ID", tabId);
            responseBuilder.addKeyPair("LAYOUT_ID", layoutId);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while deleting web tab", (Throwable)var8);
      }
   }

   public String updateWebTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            Long tabId = Long.valueOf(request.getParameter("TAB_ID"));
            JSONObject params = new JSONObject();
            params.put("tabName", request.getParameter("TAB_NAME"));
            params.put("tabId", tabId);
            params.put("tabStatus", request.getParameter("IS_ENABLED"));
            WebTabHandler.updateTabDetails(params);
            responseBuilder.addKeyPair("TAB_ID", tabId);
            responseBuilder.setCustomStatusMsg("TABS_DETAILS_UPDATED");
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while setting web tab status", (Throwable)var7);
      }

      return null;
   }

   public String enableWebTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            JSONObject params = new JSONObject();
            params.put("tabName", request.getParameter("TAB_NAME"));
            params.put("tabId", request.getParameter("TAB_ID"));
            params.put("tabStatus", request.getParameter("IS_ENABLED"));
            ResponseBuilder responseBuilder = new ResponseBuilder();
            WebTabHandler.updateTabDetails(params);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while setting web tab ", (Throwable)var6);
      }

      return null;
   }

   public String disableWebTab(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      if (CommonUtil.isDemo()) {
         CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
      } else {
         JSONObject params = new JSONObject();
         params.put("tabName", request.getParameter("TAB_NAME"));
         params.put("tabId", request.getParameter("TAB_ID"));
         params.put("tabStatus", request.getParameter("IS_ENABLED"));

         try {
            WebTabHandler.updateTabDetails(params);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Exception while disabling web tab", (Throwable)var7);
         }
      }

      return null;
   }

   public String setWebTabOrder(HttpServletRequest request, HttpServletResponse response) {
      try {
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            JSONArray tabDetails = new JSONArray(request.getParameter("order"));
            if (LAYOUT_ADAPTER_IMPL.validateWebTabs(tabDetails)) {
               WebTabHandler.setTabOrder(tabDetails);
               responseBuilder.setCustomStatusMsg("TABS_ORDER_UPDATED");
               requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            } else {
               CommonUtil.setResponseText(response, "INVALID_PARAMETERS");
            }
         }
      } catch (BaseStatusCode var6) {
         CommonUtil.setResponseText(response, "INVALID_PARAMETERS");
         LOGGER.log(Level.SEVERE, "Invalid Parameters", (Throwable)var6);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while re-ordering web tabs", (Throwable)var7);
      }

      return null;
   }

   static {
      LayoutAdapter customLayoutAdapter = null;

      try {
         customLayoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in creating layout adapter instance ", (Throwable)var5);
      } finally {
         LAYOUT_ADAPTER_IMPL = customLayoutAdapter;
      }
   }
}
