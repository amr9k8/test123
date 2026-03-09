package com.manageengine.ads.fw.mail;

import com.manageengine.ads.fw.oauth.environment.Environment;
import com.manageengine.ads.fw.oauth.exception.OAuthException;
import com.manageengine.ads.fw.oauth.token.Token;
import org.json.JSONObject;

public interface APIDataProviderInterface {
   JSONObject constructMailContent(JSONObject var1, JSONObject var2) throws OAuthException;

   Token getAccessToken(JSONObject var1, Environment var2) throws OAuthException;

   String handleError(JSONObject var1);
}
