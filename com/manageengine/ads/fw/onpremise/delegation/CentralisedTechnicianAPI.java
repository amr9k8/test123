package com.manageengine.ads.fw.onpremise.delegation;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class CentralisedTechnicianAPI {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static volatile CentralisedTechnicianAPI instance = null;
   private static final CentralisedTechnicianInterface CENTRALISED_TECHNICIAN_INTERFACE;

   private CentralisedTechnicianAPI() {
   }

   public static CentralisedTechnicianAPI getInstance() {
      if (instance == null) {
         synchronized (CentralisedTechnicianAPI.class) {
            if (instance == null) {
               instance = new CentralisedTechnicianAPI();
            }
         }
      }

      return instance;
   }

   public String addTechnician(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      Locale locale = requestHandler.getLocale();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject handlerResponse = CentralisedTechnicianHandler.getInstance().addTechnician(params, resourceBundle);
         JSONArray failedProductsList = handlerResponse.has("failedProductList") ? handlerResponse.getJSONArray("failedProductList") : new JSONArray();
         JSONObject responseJSON = handlerResponse.has("RESPONSE") ? handlerResponse.getJSONObject("RESPONSE") : new JSONObject();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(handlerResponse.optInt("STATUS_CODE", 0)));
         if (failedProductsList.length() > 0) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(9002));
            responseBuilder.addKeyPair("FAILED_PRODUCTS", failedProductsList);
         }

         if (responseJSON.has("ROWS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7425));
            TechnicianUtil.formatClientErrorResponse(responseJSON);
            responseBuilder.setCustomStatusMsg(resourceBundle.getString("ads.centralised_technician.create_error"));
            responseBuilder.addKeyPair("STATUS_MSG_DETAILED", responseJSON);
         }

         responseBuilder.addKeyPair("COMPONENT_RESPONSE", handlerResponse.getJSONObject("COMPONENT_RESPONSE"));
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in create technician", (Throwable)var11);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String updateTechnician(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      Locale locale = requestHandler.getLocale();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject handlerResponse = CentralisedTechnicianHandler.getInstance().updateTechnician(params, resourceBundle);
         JSONObject responseJSON = handlerResponse.has("RESPONSE") ? handlerResponse.getJSONObject("RESPONSE") : new JSONObject();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(handlerResponse.optInt("STATUS_CODE", 0)));
         if (responseJSON.has("ROWS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7425));
            TechnicianUtil.formatClientErrorResponse(responseJSON);
            responseBuilder.setCustomStatusMsg(resourceBundle.getString("ads.centralised_technician.update_error"));
            responseBuilder.addKeyPair("STATUS_MSG_DETAILED", responseJSON);
         }

         if (CommonUtil.isProductIntegrated(CommonUtil.getProductId())) {
            DBSyncModulesContainer.synchronizeNow();
         }

         CENTRALISED_TECHNICIAN_INTERFACE.postUpdateAction(handlerResponse);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in modify technician", (Throwable)var10);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String deleteTechnicians(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      Locale locale = requestHandler.getLocale();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject handlerResponse = CentralisedTechnicianHandler.getInstance().deleteTechnicians(params, resourceBundle);
         JSONObject responseJSON = handlerResponse.has("RESPONSE") ? handlerResponse.getJSONObject("RESPONSE") : new JSONObject();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(handlerResponse.optInt("STATUS_CODE", 0)));
         if (responseJSON.has("ROWS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7425));
            TechnicianUtil.formatClientErrorResponse(responseJSON);
            responseBuilder.setCustomStatusMsg(resourceBundle.getString("ads.centralised_technician.deletion_error"));
            responseBuilder.addKeyPair("STATUS_MSG_DETAILED", responseJSON);
         }

         if (CommonUtil.isProductIntegrated(CommonUtil.getProductId())) {
            DBSyncModulesContainer.synchronizeNow();
         }

         CENTRALISED_TECHNICIAN_INTERFACE.postDeleteAction(handlerResponse);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in delete technician", (Throwable)var10);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String enableDisableTechnicians(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      Locale locale = requestHandler.getLocale();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         JSONObject handlerResponse = CentralisedTechnicianHandler.getInstance().enableDisableTechnicians(params, resourceBundle);
         JSONObject responseJSON = handlerResponse.has("RESPONSE") ? handlerResponse.getJSONObject("RESPONSE") : new JSONObject();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(handlerResponse.optInt("STATUS_CODE", 0)));
         if (responseJSON.has("ROWS")) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7425));
            TechnicianUtil.formatClientErrorResponse(responseJSON);
            responseBuilder.setCustomStatusMsg(
               resourceBundle.getString(
                  params.getBoolean("IS_ENABLED") ? "ads.centralised_technician.enable_error" : "ads.centralised_technician.disable_error"
               )
            );
            responseBuilder.addKeyPair("STATUS_MSG_DETAILED", responseJSON);
         }

         responseBuilder.addKeyPair("COMPONENT_RESPONSE", handlerResponse.getJSONObject("COMPONENT_RESPONSE"));
         if (CommonUtil.isProductIntegrated(CommonUtil.getProductId())) {
            DBSyncModulesContainer.synchronizeNow();
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured while enable/disable technician", (Throwable)var10);
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getTechnicianDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         JSONObject params = request.getParameter("params") != null ? new JSONObject(request.getParameter("params")) : new JSONObject();
         JSONObject handlerResponse = CentralisedTechnicianHandler.getInstance().getTechnicianDetails(params, resourceBundle);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(handlerResponse.optInt("STATUS_CODE", 0)));
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         JSONObject responseKeyPair = handlerResponse.getJSONObject("RESPONSE_KEY_PAIR");
         Iterator<String> keys = responseKeyPair.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            responseBuilder.addKeyPair(key, responseKeyPair.get(key));
         }

         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in getting technician details", (Throwable)var11);
      }

      return null;
   }

   static {
      CentralisedTechnicianInterface centralisedTechnicianInterface = null;

      try {
         centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance().getImpl("CENTRALISED_TECHNICIAN_IMPL");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getting Centralized Technician Impl", (Throwable)var5);
      } finally {
         CENTRALISED_TECHNICIAN_INTERFACE = centralisedTechnicianInterface;
      }
   }
}
