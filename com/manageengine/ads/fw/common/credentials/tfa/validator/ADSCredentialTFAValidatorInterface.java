package com.manageengine.ads.fw.common.credentials.tfa.validator;

import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAType;
import org.json.JSONObject;

public interface ADSCredentialTFAValidatorInterface {
   Long processTFARequestForCredential(ADSCredentialTFAType var1, JSONObject var2, String var3) throws Exception;

   JSONObject validateTFAResponse(ADSCredentialTFAType var1, JSONObject var2, Long var3, String var4, String var5) throws Exception;
}
