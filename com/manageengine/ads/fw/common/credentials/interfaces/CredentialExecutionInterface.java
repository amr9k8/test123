package com.manageengine.ads.fw.common.credentials.interfaces;

import com.manageengine.ads.fw.common.credentials.types.BasicCredentials;
import com.manageengine.ads.fw.common.credentials.types.KeyBasedCredentials;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.common.util.HttpUtil;
import org.json.JSONObject;

public interface CredentialExecutionInterface {
   JSONObject renewOAuthToken(Object var1, Oauth2Credentials var2, JSONObject var3) throws Exception;

   JSONObject introspectOAuthToken(Oauth2Credentials var1, JSONObject var2) throws Exception;

   HttpUtil.HttpResult validateOAuth2Credentials(Object var1, Oauth2Credentials var2, JSONObject var3) throws Exception;

   JSONObject getOAuthToken(Object var1, Oauth2Credentials var2, JSONObject var3) throws Exception;

   HttpUtil.HttpResult validateKeyCredential(Object var1, KeyBasedCredentials var2, JSONObject var3) throws Exception;

   HttpUtil.HttpResult validateBasicCredential(Object var1, BasicCredentials var2, JSONObject var3) throws Exception;

   HttpUtil.HttpResult revokeOAuthToken(Object var1, Oauth2Credentials var2, JSONObject var3) throws Exception;

   HttpUtil.HttpResult executeCredentialTFARequest(Object var1, JSONObject var2) throws Exception;

   HttpUtil.HttpResult validateTFAResponseForCredential(Object var1, JSONObject var2) throws Exception;

   void initProductCredentialSchedule(Long var1);

   void addCredentialRotationJob();
}
