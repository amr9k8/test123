package com.manageengine.ads.fw.oauth.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.oauth.OAuthState;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.URI;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpRequestBase;
import org.json.JSONObject;

public class OAuthUtil {
   public static String[] getAdditionalParams(JSONObject oauthJson) {
      JSONObject additionalParams = oauthJson.getJSONObject("ADDITIONAL_PARAMS");
      String[] params = new String[additionalParams.length()];
      Iterator keys = additionalParams.keys();
      int i = 0;

      while (keys.hasNext()) {
         params[i++] = additionalParams.getString((String)keys.next());
      }

      return params;
   }

   public static void storeToken(Token token, Long auth_credential_id) throws Exception {
      Row row = null;
      boolean isNewRow = false;
      Criteria authCredCriteria = new Criteria(Column.getColumn("ADSOAuthToken", "AUTH_CREDENTIAL_ID"), auth_credential_id, 0);
      DataObject dataObject = CommonUtil.getPersistence().get("ADSOAuthToken", authCredCriteria);
      if (!dataObject.isEmpty()) {
         row = dataObject.getRow("ADSOAuthToken");
      } else {
         row = new Row("ADSOAuthToken");
         isNewRow = true;
      }

      row.set("AUTH_CREDENTIAL_ID", auth_credential_id);
      row.set("ACCESS_TOKEN", token.getAccessToken());
      row.set("ACCESS_TOKEN_EXPIRY", token.getAccessTokenExpiry());
      if (token.getRefreshToken() != null) {
         row.set("REFRESH_TOKEN", token.getRefreshToken());
      }

      if (isNewRow) {
         dataObject = CommonUtil.getPersistence().constructDataObject();
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } else {
         dataObject.updateRow(row);
         CommonUtil.getPersistence().update(dataObject);
      }
   }

   public static Token getTokenUsingCredentialId(Long auth_credential_id) throws Exception {
      DataObject dataObject = CommonUtil.getPersistence().get("ADSOAuthToken", (Criteria)null);
      Criteria oauthIdCriteria = new Criteria(Column.getColumn("ADSOAuthToken", "AUTH_CREDENTIAL_ID"), auth_credential_id, 0);
      Row row = dataObject.getRow("ADSOAuthToken", oauthIdCriteria);
      if (row == null) {
         throw new NullPointerException("No oauth row found for " + auth_credential_id);
      } else {
         Long accessTokenExpiry = Long.valueOf((String)row.get("ACCESS_TOKEN_EXPIRY"));
         return new Token((String)row.get("ACCESS_TOKEN"), (String)row.get("REFRESH_TOKEN"), accessTokenExpiry);
      }
   }

   public static String parseCodeResponse(Map<String, String[]> parameterMap, OAuthState oauthSessionState) throws Exception {
      Map<String, List<String>> params = new HashMap<>();

      for (Entry<String, String[]> entry : parameterMap.entrySet()) {
         params.put(entry.getKey(), Arrays.asList(entry.getValue()));
      }

      if (params.get("state") == null || !params.get("state").get(0).equals(oauthSessionState.getParam())) {
         throw new Exception("Unexpected state value!");
      } else if (params.get("code") != null) {
         return params.get("code").get(0);
      } else if (params.get("error") == null) {
         throw new Exception("Error occurred");
      } else {
         String error = params.get("error").get(0);
         String errorMessage = !error.equals("consent_required") && !error.equals("access_denied")
            ? error
            : "ads.admin.server_settings.mail_server.consent_not_given";
         throw new Exception(errorMessage);
      }
   }

   public static HttpUtil.HttpResult handleAPIRequest(String apiUrl, String method, String requestEntity, JSONObject headers, JSONObject proxySetting) throws Exception {
      HttpRequestBase httpRequestBase = HttpUtil.getHttpRequestBase(method, requestEntity);
      httpRequestBase.setURI(URI.create(apiUrl));
      httpRequestBase.setHeader("Content-Type", headers.getString("Content-Type"));
      if (headers.has("Authorization")) {
         httpRequestBase.setHeader("Authorization", headers.getString("Authorization"));
      }

      if (proxySetting == null || proxySetting.isEmpty()) {
         try {
            proxySetting = ProxyHandler.getProxySettings();
         } catch (Exception var7) {
         }
      }

      HttpClient httpClient = HttpUtil.getHttpClientWithProxy(httpRequestBase, proxySetting);
      return HttpUtil.getHttpResponse(httpRequestBase, httpClient);
   }
}
