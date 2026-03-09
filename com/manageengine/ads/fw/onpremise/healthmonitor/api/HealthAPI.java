package com.manageengine.ads.fw.onpremise.healthmonitor.api;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.onpremise.healthmonitor.datastore.HealthDataStore;
import java.io.IOException;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;

public class HealthAPI {
   public static final String GET_INTEGRATED_PRODUCT_HEALTH_API = "GET_INTEGRATED_PRODUCT_HEALTH_API";
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static volatile HealthAPI instance = null;

   public static HealthAPI getInstance() {
      if (instance == null) {
         synchronized (HealthAPI.class) {
            if (instance == null) {
               instance = new HealthAPI();
            }
         }
      }

      return instance;
   }

   public String getIntegratedProductsHealth(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ResponseBuilder responseBuilder = new ResponseBuilder();
      responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);

      try {
         String productId = request.getParameter("PRODUCT_ID");
         JSONArray healthDataArray = HealthDataStore.getInstance().getProductHealthData(productId != null ? Long.parseLong(productId) : null, false);
         responseBuilder.setResponse(healthDataArray);
      } catch (Exception var7) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(9002));
      }

      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);
      clientRequestHandler.writeResponse(responseBuilder.getResponse());
      return null;
   }
}
