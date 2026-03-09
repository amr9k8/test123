package com.manageengine.adssp.server.api.idmf.cafeatures;

import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureAnalyzer;
import org.json.JSONObject;

public class CAPNTLMFeatureAnalyzer extends CAPFeatureAnalyzer {
   public CAPNTLMFeatureAnalyzer(Object policyId, int featureId) {
      super(policyId, featureId);
   }

   public JSONObject getConfigurationDetails() {
      JSONObject configDetails = new JSONObject();

      try {
         boolean IS_NTLM_SSO_ENABLED = false;
         String ssoAuthType = ADSMPersUtil.getSyMParameter("SSOAuthType");
         String singleSignOn = ADSMPersUtil.getSyMParameter("SingleSignOn");
         if ("NTLM".equals(ssoAuthType) && "true".equals(singleSignOn)) {
            IS_NTLM_SSO_ENABLED = true;
         }

         configDetails.put("NTLM_SSO_ENABLED", IS_NTLM_SSO_ENABLED);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return configDetails;
   }
}
