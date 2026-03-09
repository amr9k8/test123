package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.handler.ComplianceDataHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ComplianceAnalyzerUtil {
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalyzerUtil.class.getName());

   public static JSONObject getRiskPostureRedirectionParams() {
      ComplianceDataHandler complianceDatahandler = null;

      try {
         JSONObject redirectionParam = new JSONObject();
         Long parentProductId = CommonUtil.getParentProductId();
         if (!CommonUtil.isParentProduct() && parentProductId != null) {
            JSONObject parentProductDetails = JumpToHandler.getProductSettings(CommonUtil.getParentAppName()).optJSONObject(parentProductId.toString());
            if (parentProductDetails.optBoolean("IS_INTEGRATED") && ComplianceHandler.isFeatureSupportedByProduct(parentProductId, true, true)) {
               redirectionParam.put("PRODUCT_NAME", parentProductDetails.getString("PRODUCT_NAME"));
               redirectionParam.put("URL", parentProductDetails.getString("URL"));
               return redirectionParam;
            }
         }

         complianceDatahandler = (ComplianceDataHandler)ObjectFactory.getInstance().getImpl("COMPLIANCE_DATA_HANDLER_IMPL");
         if (complianceDatahandler != null) {
            return complianceDatahandler.getRiskPostureRedirectionParams();
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getRiskPostureRedirectionParam : ", (Throwable)var4);
      }

      return null;
   }

   public static void setUserCredentials() {
      try {
         if (AuthUtil.getUserCredential() == null) {
            ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            JSONObject adminCredentials = dataProvider.getDefaultAdminCredentials();
            AuthUtil.setUserCredential(
               new Credential(
                  TechnicianUtil.getDefaultAdminuserId(),
                  null,
                  null,
                  null,
                  null,
                  adminCredentials.optString("ADMIN_USER_NAME", ""),
                  adminCredentials.optString("SERVICE_NAME", ""),
                  null,
                  null,
                  null,
                  null,
                  adminCredentials.optString("DOMAIN_NAME", "")
               )
            );
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting the user credentials : ", (Throwable)var2);
      }
   }
}
