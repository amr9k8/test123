package com.manageengine.ads.fw.onpremise.delegation.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CentralisedTechnicianUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void handleTechnicianApi(
      ExecutorService executorService,
      final Long productId,
      final String productName,
      final Properties apiProperties,
      final String apiName,
      JSONObject productResponseDetails
   ) throws Exception {
      final Credential credential = AuthUtil.getUserCredential();
      String operation;
      if (!apiName.equalsIgnoreCase("ENABLE_DISABLE_CENTRALISED_TECHNICIAN") && !apiName.equalsIgnoreCase("ENABLE_DISABLE_CENTRALISED_CLIENT_TECHNICIAN")) {
         operation = apiName.split("_")[0];
      } else {
         operation = (String)apiProperties.get("action");
      }

      final JSONObject productResponseJSON = new JSONObject();
      productResponseJSON.put("OPERATION", operation);

      try {
         executorService.execute(
            new Runnable() {
               @Override
               public void run() {
                  RestAPI api = new RestAPI();

                  JSONObject apiResponseJSON;
                  try {
                     AuthUtil.setUserCredential(credential);
                     api.execute(productId, apiName, apiProperties);
                     apiResponseJSON = api.getResponseJSON();
                     CentralisedTechnicianUtil.out
                        .log(
                           Level.INFO,
                           "Technician Api called for product {0} apiName {1} \n\n response {2} ",
                           new Object[]{productName, apiName, apiResponseJSON.toString()}
                        );
                  } catch (Exception var4) {
                     apiResponseJSON = new JSONObject();
                  }

                  productResponseJSON.put("RESPONSE", apiResponseJSON);
               }
            }
         );
      } catch (Exception var10) {
         productResponseJSON.put("RESPONSE", new JSONObject());
      }

      productResponseDetails.put(CommonUtil.getProductName(productId), productResponseJSON);
   }
}
