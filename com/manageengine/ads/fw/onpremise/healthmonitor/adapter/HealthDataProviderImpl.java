package com.manageengine.ads.fw.onpremise.healthmonitor.adapter;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.version.VersionManager;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class HealthDataProviderImpl extends HealthDataProvider {
   private static Logger out = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject fetchHealthData(List<Long> productList) {
      JSONObject result = new JSONObject();
      if (productList == null) {
         productList = CommonUtil.getIntegratedProductDetailsID(CommonUtil.getProductName());
         Collections.sort(productList);
      }

      for (Long productId : productList) {
         JSONObject componentHealthDetails = new JSONObject();
         String status = "UP";
         String buildNo;
         if (productId.equals(CommonUtil.getProductId())) {
            buildNo = CommonUtil.getBuildNumber();
            componentHealthDetails.put("IS_DEFAULT_ADMIN_PASSWORD_CHANGED", ForcePasswordResetHandler.isDefaultAdminPasswordChanged());
            componentHealthDetails.put("IS_LICENSE_PURCHASED", LicenseHandler.isLicensePurchased());
         } else {
            try {
               buildNo = VersionManager.getProductVersion(productId).getString("BUILD_NUMBER");
            } catch (Exception var14) {
               buildNo = "-";
               status = "DOWN";
            }

            if (buildNo.equals("-") && CommonUtil.isProductIntegrated(productId)) {
               try {
                  String apiName = "GET_LICENSE_DETAILS";
                  Long apiId = RestAPIUtil.getAPIId(productId, apiName);
                  StringBuilder url = new StringBuilder(RestAPIUtil.getAPIURL(apiId, productId));
                  if (!CommonUtil.isSameHost(new URL(url.toString()).getHost())) {
                     RestAPI restApi = new RestAPI(productId);
                     restApi.execute(apiId, url, new Properties());
                     JSONObject versionDetails = restApi.getResponseJSON();
                     if (versionDetails != null && versionDetails.has("BUILD_NO")) {
                        buildNo = versionDetails.getString("BUILD_NO");
                        status = "UP";
                     }
                  }
               } catch (Exception var13) {
                  out.log(Level.INFO, "Exception in RestAPI", (Throwable)var13);
               }
            }
         }

         String displayName = CommonUtil.getProductDisplayName(productId);
         componentHealthDetails.put("DISPLAY_NAME", displayName != null ? displayName : CommonUtil.getProductName(productId));
         componentHealthDetails.put("PRODUCT_NAME", CommonUtil.getProductName(productId));
         componentHealthDetails.put("BUILD_NUMBER", buildNo);
         componentHealthDetails.put("STATUS", status);
         result.put(String.valueOf(productId), componentHealthDetails);
      }

      return result;
   }
}
