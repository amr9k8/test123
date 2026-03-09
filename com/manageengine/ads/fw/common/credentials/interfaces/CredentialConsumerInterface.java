package com.manageengine.ads.fw.common.credentials.interfaces;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.types.BasicCredentials;
import com.manageengine.ads.fw.common.credentials.types.KeyBasedCredentials;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import org.json.JSONObject;

public interface CredentialConsumerInterface {
   JSONObject getConsumerDetailsForCredential(BaseCredential var1) throws Exception;

   Object getOAuthRenewRequest(JSONObject var1, Oauth2Credentials var2) throws Exception;

   Object getOAuthTokenRequest(JSONObject var1, Oauth2Credentials var2) throws Exception;

   Object getOAuthValidateRequest(JSONObject var1, Oauth2Credentials var2) throws Exception;

   Object getAPIKeyValidateRequest(JSONObject var1, KeyBasedCredentials var2) throws Exception;

   Object getBasicTokenValidateRequest(JSONObject var1, BasicCredentials var2) throws Exception;

   Object getOAuthTokenRevokeRequest(JSONObject var1, Oauth2Credentials var2) throws Exception;

   Object getTFARequestDetails(JSONObject var1) throws Exception;

   Object getTFAExchangeRequestDetails(JSONObject var1) throws Exception;
}
