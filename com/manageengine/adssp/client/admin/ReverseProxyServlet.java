package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReverseProxyServlet {
   private static Logger logger = Logger.getLogger(ReverseProxyServlet.class.getName());
   private static volatile ReverseProxyServlet instance = null;

   public static ReverseProxyServlet getInstance() {
      if (instance == null) {
         synchronized (ReverseProxyServlet.class) {
            if (instance == null) {
               instance = new ReverseProxyServlet();
            }
         }
      }

      return instance;
   }

   private ReverseProxyServlet() {
   }

   public void getFSDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject productSettings = new JSONObject();
      RestAPI restApi = new RestAPI();

      try {
         productSettings.put("NO_CONFIG", true);
         Long apiId1 = null;

         try {
            apiId1 = RestAPIUtil.getAPIId(1L, "GET_FORWARDING_SERVER_CONFIG");
         } catch (Exception var17) {
            logger.log(Level.INFO, "GET_FORWARDING_SERVER_CONFIG api not found" + var17.getMessage());
         }

         if (apiId1 != null) {
            restApi.execute(1L, "GET_FORWARDING_SERVER_CONFIG");
            JSONObject jsonStatus = restApi.getResponseJSON();
            if (!jsonStatus.has("STATUS_MESSAGE") || !jsonStatus.optString("STATUS_MESSAGE", null).equals("ads.restapi.error.api_not_found")) {
               String responseText = restApi.getResponseText();
               JSONObject responseJson = new JSONObject(responseText);
               JSONObject contextConfig = responseJson.getJSONObject("CONTEXT_CONFIG");
               JSONObject portConfig = responseJson.getJSONObject("PORT_CONFIG");
               new JSONObject();
               if (contextConfig.getJSONObject("CONFIG").has("IS_ENABLED") && contextConfig.getJSONObject("CONFIG").getBoolean("IS_ENABLED")) {
                  JSONArray configArray = contextConfig.getJSONObject("CONFIG").getJSONArray("PRODUCT_CONFIG");

                  for (int i = 0; i < configArray.length(); i++) {
                     JSONObject productConfig = configArray.getJSONObject(i);
                     if (productConfig.has("IS_ENABLED")
                        && productConfig.getBoolean("IS_ENABLED")
                        && productConfig.optString("PRODUCT_ID", null).equalsIgnoreCase("4")) {
                        productSettings.put("IS_CONTEXT_CONFIGURED", true);
                        productSettings.put("NO_CONFIG", false);
                        JSONObject targetUrl = new JSONObject();
                        targetUrl.put("PROTOCOL", productConfig.optString("PROTOCOL", null).toLowerCase());
                        targetUrl.put("HOST", productConfig.optString("HOST", null));
                        targetUrl.put("PORT", productConfig.optString("PORT", null));
                        productConfig.put(
                           "ACCESS_URL",
                           contextConfig.getJSONObject("CONFIG").optString("PROTOCOL", null).toLowerCase()
                              + "://"
                              + contextConfig.getJSONObject("CONFIG").optString("HOST", null)
                              + ":"
                              + contextConfig.getJSONObject("CONFIG").optString("PORT", null)
                              + "/"
                              + productConfig.optString("CONTEXT", null)
                        );
                        productConfig.put("TARGET_URL", targetUrl);
                        productConfig.put("CONFIG_PROTOCOL", contextConfig.getJSONObject("CONFIG").optString("PROTOCOL", null));
                        productConfig.put("CONFIG_PORT", contextConfig.getJSONObject("CONFIG").optString("PORT", null));
                        productConfig.put("CONFIG_HOST", contextConfig.getJSONObject("CONFIG").optString("HOST", null));
                        productSettings.put("ADSSP_CONTEXT_CONFIG", productConfig);
                     } else if (productConfig.optString("PRODUCT_ID", null).equalsIgnoreCase("1")) {
                        JSONObject ad360Url = new JSONObject();
                        ad360Url.put("PROTOCOL", productConfig.optString("PROTOCOL", null).toLowerCase());
                        ad360Url.put("HOST", productConfig.optString("HOST", null).toLowerCase());
                        ad360Url.put("PORT", productConfig.optString("PORT", null).toLowerCase());
                        productSettings.put("AD360_TARGET_URL", ad360Url);
                     }
                  }
               }

               JSONArray configArrayPort = portConfig.getJSONArray("CONFIG");

               for (int ix = 0; ix < configArrayPort.length(); ix++) {
                  JSONArray productConfigArray = configArrayPort.getJSONObject(ix).getJSONArray("PRODUCT_CONFIG");
                  if (productConfigArray.getJSONObject(0).optString("PRODUCT_ID", null).equalsIgnoreCase("4")
                     && configArrayPort.getJSONObject(ix).getBoolean("IS_ENABLED")) {
                     JSONObject adsspConfig = configArrayPort.getJSONObject(ix);
                     adsspConfig.put("HOST", portConfig.optString("HOST", null));
                     productSettings.put("IS_PORT_CONFIGURED", true);
                     productSettings.put("NO_CONFIG", false);
                     JSONObject targetUrl = new JSONObject();
                     targetUrl.put("PROTOCOL", productConfigArray.getJSONObject(0).optString("PROTOCOL", null).toLowerCase());
                     targetUrl.put("HOST", productConfigArray.getJSONObject(0).optString("HOST", null));
                     targetUrl.put("PORT", productConfigArray.getJSONObject(0).optString("PORT", null));
                     adsspConfig.put(
                        "ACCESS_URL",
                        adsspConfig.optString("PROTOCOL", null).toLowerCase()
                           + "://"
                           + adsspConfig.optString("HOST", null)
                           + ":"
                           + adsspConfig.optString("PORT", null)
                     );
                     adsspConfig.put("TARGET_URL", targetUrl);
                     productSettings.put("ADSSP_PORT_CONFIG", adsspConfig);
                  } else if (productConfigArray.getJSONObject(0).optString("PRODUCT_ID", null).equalsIgnoreCase("1")) {
                     JSONObject ad360Url = new JSONObject();
                     ad360Url.put("PROTOCOL", productConfigArray.getJSONObject(0).optString("PROTOCOL", null).toLowerCase());
                     ad360Url.put("HOST", productConfigArray.getJSONObject(0).optString("HOST", null).toLowerCase());
                     ad360Url.put("PORT", productConfigArray.getJSONObject(0).optString("PORT", null).toLowerCase());
                     productSettings.put("AD360_TARGET_URL", ad360Url);
                  }
               }
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, productSettings.toString());
   }
}
