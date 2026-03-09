package com.manageengine.ads.fw.common.credentials.tfa.validator;

import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAType;
import org.json.JSONObject;

public class ADSTFABaseValidatorImpl implements ADSCredentialTFAValidatorInterface {
   @Override
   public Long processTFARequestForCredential(ADSCredentialTFAType tfaType, JSONObject request, String consumerName) throws Exception {
      return null;
   }

   @Override
   public JSONObject validateTFAResponse(
      ADSCredentialTFAType tfaType, JSONObject request, Long bufferId, String clientIdentifierExpression, String consumerName
   ) throws Exception {
      return null;
   }
}
