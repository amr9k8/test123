package com.manageengine.ads.fw.integration;

import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.WrapperUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class GetProductVersionAPI {
   private static volatile GetProductVersionAPI instance = null;

   private GetProductVersionAPI() {
   }

   public static GetProductVersionAPI getInstance() {
      if (instance == null) {
         synchronized (GetProductVersionAPI.class) {
            if (instance == null) {
               instance = new GetProductVersionAPI();
            }
         }
      }

      return instance;
   }

   public String getProductVersion(HttpServletRequest request, HttpServletResponse response) {
      JSONObject versionDetails = this.getProductDetails();
      CommonUtil.setResponseJSON(response, versionDetails);
      return null;
   }

   public JSONObject getProductDetails() {
      JSONObject versionDetails = new JSONObject();

      try {
         Properties productDetails = CommonUtil.getProductDetails();
         versionDetails.put("PRODUCT_NAME", productDetails.getProperty("product.name"));
         versionDetails.put("PRODUCT_VERSION", productDetails.getProperty("product.version"));
         versionDetails.put("BUILD_NUMBER", productDetails.getProperty("product.build_number"));
         versionDetails.put("BUILD_ARCHITECTURE", productDetails.getProperty("product.processor_architecture"));
         versionDetails.put("ELASTICSEARCH_SUPPORTED", CommonUtil.getProductParamValue("ELASTICSEARCH_SUPPORTED"));
         versionDetails.put("HA_SUPPORTED", productDetails.getProperty("product.ha_support", "false"));
         versionDetails.put("DB_TYPE", PersistenceInitializer.getConfigurationValue("DBName"));
         versionDetails.put("IS_BUNDLED_DB", PersistenceInitializer.getConfigurationValue("StartDBServer"));
         versionDetails.put("PRODUCT_SEQ_NO", ProductUniqueSeqGenerator.getCurrentSeqNumber());
         Boolean isHAEnabled = Boolean.valueOf(versionDetails.optString("HA_SUPPORTED", "false"));
         if (isHAEnabled && CommonUtil.isWindows()) {
            versionDetails.put("INSTALLED_AS_SERVICE", WrapperUtil.isInstalledAsService());
            versionDetails.put("RUNNING_AS_SERVICE", WrapperManager.isLaunchedAsService());

            try {
               versionDetails.put("RUNNING_AS_SERVICE", WrapperManager.isLaunchedAsService());
               versionDetails.put("SERVICE_ACCOUNT_PRIVILEGED", WrapperUtil.isRunningWithPrivilege(ADSNativeHandler.getDomainAdminsName()));
            } catch (Exception var5) {
               Logger.getLogger("ADSLogger").log(Level.INFO, " Exception in getting service details" + var5.getMessage());
            }
         }

         return versionDetails;
      } catch (Exception var6) {
         throw var6;
      }
   }
}
