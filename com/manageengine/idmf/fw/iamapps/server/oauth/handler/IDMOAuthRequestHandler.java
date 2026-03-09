package com.manageengine.idmf.fw.iamapps.server.oauth.handler;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthConstants;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthErrorCode;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthUtils;
import com.nimbusds.jose.Algorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey.Builder;
import io.jsonwebtoken.Claims;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.Base64.Decoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMOAuthRequestHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthRequestHandler.class.getName());

   public static String setURLParams(JSONObject urlParams) {
      String queryParams = "";

      try {
         Iterator it = urlParams.keys();

         while (it.hasNext()) {
            String paramName = (String)it.next();
            queryParams = queryParams + paramName + "=" + URLEncoder.encode(String.valueOf(urlParams.get(paramName)), "UTF-8") + "&";
         }

         queryParams = queryParams.substring(0, queryParams.length() - 1);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error Occurred at setURLParams :: ", (Throwable)var4);
      }

      return queryParams;
   }

   public static JSONObject validateClientAuthentication(HttpServletRequest request, String endPoint, String oauthConfigIdentifier) {
      JSONObject resultObj = new JSONObject();
      String reqClientId = null;

      try {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentifier);
         int authMethodType = getAuthMethodType(request, oauthConfigProps);
         if (endPoint.equalsIgnoreCase("revoke") && authMethodType != IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_BASIC) {
            throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_AUTHENTICATION_REVOKE.getI18nMsg());
         }

         if (authMethodType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_POST) {
            reqClientId = clientSecretPostValidation(request, oauthConfigIdentifier);
         } else if (authMethodType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_BASIC) {
            reqClientId = clientSecretBasicValidation(request, endPoint, oauthConfigIdentifier);
         } else if (authMethodType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_JWT) {
            reqClientId = jwtValidation(request, oauthConfigIdentifier);
         }

         if (reqClientId == null) {
            reqClientId = request.getParameter("client_id");
         }

         resultObj.put("OAUTH_CLIENT_ID", reqClientId);
      } catch (Exception var8) {
         Exception e = var8;
         LOGGER.log(Level.SEVERE, "Error Occurred at validateClientAuthentication :: " + var8.getMessage(), (Throwable)var8);

         try {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", e.getMessage());
            resultObj.put("error", errorObj);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Error occurred at validateClientAuthentication :: ", (Throwable)var8);
         }
      }

      return resultObj;
   }

   public static String clientSecretBasicValidation(HttpServletRequest request, String endPoint, String oauthConfigIdentifier) throws Exception {
      String clientCredentials = request.getHeader("Authorization");
      if (!clientCredentials.startsWith("Basic ")) {
         throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZATION_HEADER_CSB.getI18nMsg());
      } else {
         clientCredentials = clientCredentials.replace("Basic ", "");
         Decoder decoder = Base64.getUrlDecoder();
         String[] credentials = new String(decoder.decode(clientCredentials)).split(":");
         if (credentials.length != 2) {
            throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_CREDENTIAL_CSB.getI18nMsg());
         } else {
            String reqClientId = credentials[0];
            if (!IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, reqClientId)) {
               throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ID_CS.getI18nMsg());
            } else {
               JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(reqClientId);
               String clientSecret = oauthConfigProps.getString("CLIENT_SECRET");
               if ((oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD") & IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET)
                     != IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET
                  && !endPoint.equalsIgnoreCase("revoke")) {
                  throw new Exception(IDMOAuthErrorCode.NOT_ENABLED_CS.getI18nMsg());
               } else if (credentials[1] == null) {
                  throw new Exception(IDMOAuthErrorCode.NO_CLIENTSECRET_FOUND_CSB.getI18nMsg());
               } else if (!clientSecret.equals(credentials[1])) {
                  throw new Exception(IDMOAuthErrorCode.CLIENT_SECRET_MISMATCH_CSB.getI18nMsg());
               } else {
                  return reqClientId;
               }
            }
         }
      }
   }

   public static String clientSecretPostValidation(HttpServletRequest request, String oauthConfigIdentifier) throws Exception {
      String reqClientId = request.getParameter("client_id");
      if (!IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, reqClientId)) {
         throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ID_CS.getI18nMsg());
      } else {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(reqClientId);
         String clientSecret = oauthConfigProps.getString("CLIENT_SECRET");
         if ((oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD") & IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET)
            != IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET) {
            throw new Exception(IDMOAuthErrorCode.NOT_ENABLED_CS.getI18nMsg());
         } else if (request.getParameter("client_secret") == null) {
            throw new Exception(IDMOAuthErrorCode.NO_CLIENTSECRET_FOUND_CSP.getI18nMsg());
         } else if (!clientSecret.equals(request.getParameter("client_secret"))) {
            throw new Exception(IDMOAuthErrorCode.CLIENT_SECRET_MISMATCH_CSP.getI18nMsg());
         } else {
            return reqClientId;
         }
      }
   }

   public static void pkceCodeChallengeValidation(HttpServletRequest request, String authCode, JSONObject requestParams) throws Exception {
      String codeVerifier = request.getParameter("code_verifier");
      if (codeVerifier.length() < 43 || codeVerifier.length() > 128) {
         IDMOAuthTokenHandler.disableTokenDetails(authCode, "AUTHORIZATION_CODE");
         throw new Exception(IDMOAuthErrorCode.CODE_VERIFIER_LENGTH.getI18nMsg());
      } else if (!IDMOAuthUtils.verifyCodeChallenge(
         codeVerifier, requestParams.optString("code_challenge_method", "plain"), requestParams.getString("code_challenge")
      )) {
         IDMOAuthTokenHandler.disableTokenDetails(authCode, "AUTHORIZATION_CODE");
         throw new Exception(IDMOAuthErrorCode.CODE_CHALLENGE_MISMATCH.getI18nMsg());
      }
   }

   public static String jwtValidation(HttpServletRequest request, String oauthConfigIdentifier) throws Exception {
      String jwtToken = request.getParameter("client_assertion").trim();
      String reqClientId = "";
      if (request.getParameter("client_assertion_type") != null
         && "urn:ietf:params:oauth:client-assertion-type:jwt-bearer".equals(request.getParameter("client_assertion_type"))) {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentifier);
         int index = jwtToken.indexOf(".");
         JSONObject headerObj = new JSONObject(new String(Base64.getDecoder().decode(jwtToken.substring(0, index))));
         String algorithm = headerObj.get("alg").toString();
         if (algorithm.startsWith("HS")) {
            if ((oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD") & IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET)
               != IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET) {
               throw new Exception(IDMOAuthErrorCode.NOT_ENABLED_CS.getI18nMsg());
            }
         } else {
            if (!algorithm.startsWith("RS")) {
               throw new Exception(IDMOAuthErrorCode.ALGORITHM_NOT_FOUND.getI18nMsg());
            }

            if ((oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD") & IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT)
               != IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT) {
               throw new Exception(IDMOAuthErrorCode.NOT_ENABLED_PKJ.getI18nMsg());
            }
         }

         try {
            Claims claims = IDMOAuthTokenHandler.verifyAndParseJWTToken(jwtToken, oauthConfigProps);
            reqClientId = (String)claims.get("iss");
         } catch (Exception var9) {
            throw new Exception(var9.getMessage());
         }

         if (reqClientId != null && IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, reqClientId)) {
            return reqClientId;
         } else {
            throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ID_CS.getI18nMsg());
         }
      } else {
         throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ASSERTION.getI18nMsg());
      }
   }

   public static JSONObject verifyAccessToken(HttpServletRequest request) {
      JSONObject resultObj = new JSONObject();

      try {
         String[] tokenArray = request.getHeader("Authorization").split(" ");
         String jwtToken = tokenArray[tokenArray.length - 1];
         if (tokenArray.length != 2 || !tokenArray[0].equalsIgnoreCase("Bearer")) {
            throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZATION_HEADER.getI18nMsg());
         }

         if (!IDMOAuthTokenHandler.isValidToken(jwtToken, "ACCESS_TOKEN", null)) {
            throw new Exception(IDMOAuthErrorCode.INVALID_ACCESS_TOKEN.getI18nMsg());
         }

         JSONObject tokenDetails = IDMOAuthTokenHandler.getTokenDetails(jwtToken, "ACCESS_TOKEN");
         Long authorizationId = tokenDetails.getLong("AUTHORIZATION_ID");
         JSONObject requestDetails = IDMOAuthHandler.getOauthRequestDetails(authorizationId);
         Long appConfigId = requestDetails.getLong("APP_CONFIG_ID");
         if (!IDMOAuthHandler.isOauthAppEnabled(appConfigId)) {
            throw new Exception(IDMOAuthErrorCode.APP_NOT_ENABLED.getI18nMsg());
         }

         Long userId = requestDetails.getLong("USER_ID");
         if (!IDMEntityMappedAppsHandler.isAppAssignedForEntity(userId, appConfigId)) {
            throw new Exception(IDMOAuthErrorCode.USER_ACCESS_REVOKED.getI18nMsg());
         }

         JSONObject oauthConfigDetails = IDMOAuthHandler.getOauthConfigProps(appConfigId);
         Long accessTokenLifeTime = oauthConfigDetails.getLong("ACCESS_TOKEN_LIFE_TIME") * 1000L;
         if (!IDMOAuthTokenHandler.isValidToken(jwtToken, "ACCESS_TOKEN", accessTokenLifeTime)) {
            throw new Exception(IDMOAuthErrorCode.INVALID_ACCESS_TOKEN.getI18nMsg());
         }

         resultObj.put("OAUTH_USER_ID", userId);
         resultObj.put("OAUTH_AUTHORIZATION_ID", authorizationId);
      } catch (Exception var12) {
         Exception e = var12;
         LOGGER.log(Level.SEVERE, "Error Occurred at verifyToken :: ", (Throwable)var12);

         try {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", e.getMessage());
            resultObj.put("error", errorObj);
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Error Occurred at verifyToken :: ", (Throwable)var11);
         }
      }

      return resultObj;
   }

   public static JSONArray validateUrlParameter(HttpServletRequest request, String[] requiredParameters, JSONObject cachedParams) {
      JSONArray paramsList = new JSONArray();

      try {
         if (cachedParams != null) {
            for (String paramName : requiredParameters) {
               if (!cachedParams.has(paramName)) {
                  paramsList.put(paramName);
               }
            }
         } else {
            for (String paramNamex : requiredParameters) {
               if (request.getParameter(paramNamex) == null) {
                  paramsList.put(paramNamex);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error Occurred at validateUrlParameter :: ", (Throwable)var8);
      }

      return paramsList;
   }

   public static String[] validateScopeList(List<String> scopeList, Boolean refreshTokenStatus) throws Exception {
      if ((scopeList.contains("email") || scopeList.contains("profile") || scopeList.contains("ADDRESS") || scopeList.contains("PHONE"))
         && !scopeList.contains("openid")) {
         throw new Exception(IDMOAuthErrorCode.OPENID_SCOPE_REQUIRED.getMessage());
      } else {
         if (scopeList.contains("offline_access") && !refreshTokenStatus) {
            scopeList.remove("offline_access");
         }

         return scopeList.toArray(new String[0]);
      }
   }

   public static int getResponseTypeBit(List responseTypeList) {
      int responseTypeBit = 0;

      try {
         if (responseTypeList.contains("code")) {
            responseTypeBit = (int)(responseTypeBit + IDMOAuthConstants.ResponseTypeBit.CODE);
         }

         if (responseTypeList.contains("token")) {
            responseTypeBit = (int)(responseTypeBit + IDMOAuthConstants.ResponseTypeBit.TOKEN);
         }

         if (responseTypeList.contains("id_token")) {
            responseTypeBit = (int)(responseTypeBit + IDMOAuthConstants.ResponseTypeBit.ID_TOKEN);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getResponseTypeBit :: ", (Throwable)var3);
      }

      return responseTypeBit;
   }

   public static Boolean isTokenResponseType(int responseTypeBit) {
      Boolean isTokenResponseType = false;

      try {
         isTokenResponseType = (responseTypeBit & IDMOAuthConstants.ResponseTypeBit.TOKEN) == IDMOAuthConstants.ResponseTypeBit.TOKEN
            || (responseTypeBit & IDMOAuthConstants.ResponseTypeBit.ID_TOKEN) == IDMOAuthConstants.ResponseTypeBit.ID_TOKEN;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred at isTokenResponseType :: ", (Throwable)var3);
      }

      return isTokenResponseType;
   }

   public static JSONObject getAuthoriseRequestData(JSONObject requestParams) {
      JSONObject requestData = new JSONObject();

      try {
         String[] authoriseReqParams = IDMOAuthConstants.AUTHORIZED_REQUEST_PARAMS;

         for (String reqParam : authoriseReqParams) {
            if (requestParams.has(reqParam)) {
               requestData.put(reqParam, (String)requestParams.get(reqParam));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getAuthoriseRequestData :: ", (Throwable)var7);
      }

      return requestData;
   }

   public static JSONObject getAuthoriseRequestData(HttpServletRequest request) {
      JSONObject requestData = new JSONObject();

      try {
         String[] authoriseReqParams = IDMOAuthConstants.AUTHORIZED_REQUEST_PARAMS;

         for (String reqParam : authoriseReqParams) {
            if (request.getParameter(reqParam) != null) {
               requestData.put(reqParam, request.getParameter(reqParam));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getAuthoriseRequestData :: ", (Throwable)var7);
      }

      return requestData;
   }

   public static int getAuthMethodType(HttpServletRequest request, JSONObject oauthConfigProps) throws Exception {
      List<Integer> multiAuthTypes = Arrays.asList(3, 5, 6, 7);
      int authMethodType = (request.getParameter("client_secret") != null ? 2 : 0)
         + (request.getParameter("client_assertion") != null ? 4 : 0)
         + (request.getHeader("Authorization") != null ? 1 : 0);
      if (multiAuthTypes.contains(authMethodType)) {
         throw new Exception(IDMOAuthErrorCode.MULTIPLE_CLIENT_AUTHENTICATION.getI18nMsg());
      } else {
         if (authMethodType == 0) {
            Long noneAuthType = (Long)oauthConfigProps.get("CLIENT_AUTHENTICATION_METHOD") & IDMOAuthConstants.TokenConfiguredClientAuthType.NONE;
            Boolean isPKCEEnabled = (Boolean)oauthConfigProps.get("IS_PKCE_ENABLED");
            if (!IDMOAuthConstants.TokenConfiguredClientAuthType.NONE.equals(noneAuthType) || !isPKCEEnabled) {
               throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_AUTHENTICATION.getI18nMsg());
            }

            authMethodType = -1;
         }

         return authMethodType;
      }
   }

   public static JSONObject handleAuthorizationCodeGrant(HttpServletRequest request, String oauthConfigIdentifier, Boolean isPKCEEnforced) throws Exception {
      new JSONObject();

      try {
         JSONArray paramsList = validateUrlParameter(request, IDMOAuthConstants.TOKEN_AUTHCODE_GRANT_TYPE, null);
         if (paramsList.length() > 0) {
            throw new Exception(IDMOAuthErrorCode.MISSING_PARAMETERS_CODE.getI18nMsg() + paramsList);
         } else {
            String authCode = new String(URLDecoder.decode(request.getParameter("code"), "UTF-8"));
            if (!IDMOAuthTokenHandler.isValidToken(authCode, "AUTHORIZATION_CODE", 360000L)) {
               throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZATION_CODE.getI18nMsg());
            } else {
               JSONObject tokenDetails = IDMOAuthTokenHandler.getTokenDetails(authCode, "AUTHORIZATION_CODE");
               Long requestAudId = tokenDetails.getLong("AUTHORIZATION_ID");
               JSONObject requestDetails = IDMOAuthHandler.getOauthRequestDetails(requestAudId);
               Long configId = (Long)requestDetails.get("APP_CONFIG_ID");
               if (!IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, configId)) {
                  throw new Exception(IDMOAuthErrorCode.MISMATCH_TOKEN_REQUEST.getI18nMsgWithValue("authorization_code"));
               } else {
                  JSONObject requestParams = new JSONObject(requestDetails.getString("REQUEST_PARAMS"));
                  if (isPKCEEnforced && tokenDetails != null && tokenDetails.length() != 0 || requestParams.opt("code_challenge") != null) {
                     if (request.getParameter("code_verifier") == null) {
                        IDMOAuthTokenHandler.disableTokenDetails(authCode, "AUTHORIZATION_CODE");
                        throw new Exception(IDMOAuthErrorCode.CODE_VERIFIER_NOT_FOUND.getI18nMsg());
                     }

                     pkceCodeChallengeValidation(request, authCode, requestParams);
                  }

                  String redirectUri = requestDetails.getString("REDIRECT_URI");
                  if (!redirectUri.equals(request.getParameter("redirect_uri"))) {
                     throw new Exception(IDMOAuthErrorCode.INVALID_REDIRECT_URI.getI18nMsg());
                  } else {
                     IDMOAuthTokenHandler.disableTokenDetails(authCode, "AUTHORIZATION_CODE");
                     return requestDetails;
                  }
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Error occurred at handleAuthorizationCodeGrant :: " + var11.getMessage(), (Throwable)var11);
         throw new Exception(var11.getMessage());
      }
   }

   public static JSONObject handleRefreshTokenGrant(HttpServletRequest request, Boolean refreshTokenStatus, String oauthConfigIdentifier) throws Exception {
      new JSONObject();

      try {
         if (!refreshTokenStatus) {
            throw new Exception(IDMOAuthErrorCode.NOT_ENABLED_REFRESHTOKEN.getI18nMsg());
         } else {
            JSONArray paramsList = validateUrlParameter(request, IDMOAuthConstants.TOKEN_REFRESH_TOKEN_GRANT_TYPE, null);
            if (paramsList.length() > 0) {
               throw new Exception(IDMOAuthErrorCode.MISSING_PARAMETERS_REFRESHTOKEN.getI18nMsg() + paramsList);
            } else {
               String refreshToken = request.getParameter("refresh_token");
               if (!IDMOAuthTokenHandler.isValidRefreshToken(refreshToken)) {
                  throw new Exception(IDMOAuthErrorCode.INVALID_REFRESH_TOKEN.getI18nMsg());
               } else {
                  JSONObject refreshTokenDetails = IDMOAuthTokenHandler.getRefreshTokenDetails(refreshToken);
                  Long authorizationId = IDMOAuthHandler.addAuthorizationReqBuffer(refreshTokenDetails);
                  JSONObject requestDetails = IDMOAuthHandler.getOauthRequestDetails(authorizationId);
                  Long configId = (Long)requestDetails.get("APP_CONFIG_ID");
                  if (!IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, configId)) {
                     throw new Exception(IDMOAuthErrorCode.MISMATCH_TOKEN_REQUEST.getI18nMsgWithValue("refresh_token"));
                  } else {
                     return requestDetails;
                  }
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error occurred at handleRefreshTokenGrant :: " + var9.getMessage(), (Throwable)var9);
         throw new Exception(var9.getMessage());
      }
   }

   public static Long getOAuthRequestUser(HttpServletRequest request, String operationType) {
      try {
         JSONObject tokenDetails = null;
         if (operationType.equalsIgnoreCase("token")) {
            if (request.getParameter("grant_type").equalsIgnoreCase("authorization_code")) {
               String authCode = new String(URLDecoder.decode(request.getParameter("code"), "UTF-8"));
               tokenDetails = IDMOAuthTokenHandler.getTokenDetails(authCode, "AUTHORIZATION_CODE");
            } else if (request.getParameter("grant_type").equalsIgnoreCase("refresh_token")) {
               String refreshToken = new String(URLDecoder.decode(request.getParameter("refresh_token"), "UTF-8"));
               tokenDetails = IDMOAuthTokenHandler.getRefreshTokenDetails(refreshToken);
               return tokenDetails.getLong("USER_ID");
            }
         } else if (operationType.equalsIgnoreCase("userinfo")) {
            String[] tokenArray = request.getHeader("Authorization").split(" ");
            String jwtToken = tokenArray[tokenArray.length - 1];
            tokenDetails = IDMOAuthTokenHandler.getTokenDetails(jwtToken, "ACCESS_TOKEN");
         }

         if (tokenDetails != null && tokenDetails.length() > 0) {
            return IDMOAuthHandler.getOauthRequestDetails(tokenDetails.getLong("AUTHORIZATION_ID")).getLong("USER_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOAuthRequestUser :: " + var5.getMessage(), (Throwable)var5);
      }

      return -1L;
   }

   public static void processIdpFlow(HttpServletRequest request, HttpServletResponse response, String oauthConfigId) {
      try {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigId);
         Long appConfigId = oauthConfigProps.getLong("APP_CONFIG_ID");
         String clientId = oauthConfigProps.getString("CLIENT_ID");
         Long userId = IDMAPIFactory.getIdmApplicationsImpl().getCurrentUserId();
         Long responseTypeBit = IDMOAuthConstants.ResponseTypeBit.ID_TOKEN;
         String[] defaultScopeArray = new String[]{"openid", "profile", "email"};
         JSONObject oauthClaimObject = IDMOAuthHandler.getTokenClaims(appConfigId, responseTypeBit, defaultScopeArray);
         JSONObject claimObject = null;
         if (oauthClaimObject.has("claims")) {
            claimObject = oauthClaimObject.getJSONObject("claims");
         }

         JSONObject userInfo = IDMOAuthHandler.getUserClaims(userId, appConfigId, claimObject, IDMOAuthHandler.getOAuthAppAttributeList(appConfigId));
         if (oauthConfigProps.getString("SELECTED_OAUTH_FLOW").equals("IDP")) {
            String idpInitiateUrl = oauthConfigProps.getString("IDP_INITIATE_URL");
            JSONObject idTokenObj = IDMOAuthUtils.generateIDToken(
               appConfigId,
               clientId,
               null,
               null,
               null,
               "pwd",
               System.currentTimeMillis(),
               userInfo,
               oauthConfigId,
               oauthClaimObject.getJSONArray("idTokenClaims"),
               oauthClaimObject.getJSONArray("customIDTokenClaims")
            );
            JSONObject urlParams = new JSONObject().put("id_token", idTokenObj.getString("ID_TOKEN"));
            String queryParams = setURLParams(urlParams);
            request.setAttribute("redirect_uri", idpInitiateUrl);
            request.setAttribute("params", urlParams);
            JSONObject ssoRedirectUrls = IDMAPIFactory.getIdmApplicationsImpl().getSSORediectUrls();
            request.getRequestDispatcher(ssoRedirectUrls.getString("OAUTH_RESP_FORM_JSP_PATH")).forward(request, response);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Error occurred at handleIDPInitiation :: " + var17.getMessage(), (Throwable)var17);
      }
   }

   public static JSONObject authorize(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams) throws Exception {
      JSONObject resultObj = new JSONObject();

      try {
         Long authorizationId = requestParams.getLong("AUTHORIZATION_ID");
         JSONArray paramsList = validateUrlParameter(request, IDMOAuthConstants.AUTHORIZE_ENDPOINT_REQUIRED_PARAMS, requestParams);
         if (paramsList.length() > 0) {
            throw new Exception(IDMOAuthErrorCode.INVALID_MISSING_PARAMETERS_AUTHORIZE.getI18nMsg() + paramsList);
         } else {
            new JSONObject();
            JSONObject requestData;
            if (requestParams != null) {
               requestData = getAuthoriseRequestData(requestParams);
            } else {
               requestData = getAuthoriseRequestData(request);
            }

            JSONObject responseData = new JSONObject();
            resultObj.put("REQUEST_DATA", requestData);
            if (requestParams.getString("client_id") != null
               && IDMOAuthHandler.isValidClientId(requestParams.getString("client_id"), requestParams.getLong("APP_CONFIG_ID"))) {
               String clientId = requestData.getString("client_id");
               String redirectUri = requestData.optString("redirect_uri", "");
               String requestScope = requestData.optString("scope", "");
               String responseTypeStr = requestData.getString("response_type");
               String responseModeStr = requestData.optString("response_mode", responseTypeStr.equalsIgnoreCase("code") ? "query" : "form_post");
               String nonceStr = requestData.optString("nonce", null);
               JSONObject userDetails = IDMAPIFactory.getIdmApplicationsImpl().getUserLoginDetails(request);
               Long userId = userDetails.optLong("LOGIN_ID");
               JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(clientId);
               Long appConfigId = oauthConfigProps.getLong("APP_CONFIG_ID");
               Boolean refreshTokenStatus = oauthConfigProps.getBoolean("IS_REFRESH_TOKEN_ENABLED");
               Long accessTokenLifeTime = oauthConfigProps.getLong("ACCESS_TOKEN_LIFE_TIME");
               Long allowedReponseTypes = oauthConfigProps.getLong("IMPLICIT_CONFIG_BITS");
               if (!IDMOAuthHandler.isOauthAppEnabled(appConfigId)) {
                  throw new Exception(IDMOAuthErrorCode.APP_NOT_ENABLED.getI18nMsg());
               } else if (!IDMEntityMappedAppsHandler.isAppAssignedForEntity(userId, appConfigId)) {
                  throw new Exception(IDMOAuthErrorCode.USER_NOT_ASSIGNED.getI18nMsg());
               } else if ("".equals(redirectUri) || !IDMOAuthHandler.isValidCallbackURI(appConfigId, "LOGIN_REDIRECT_URI", redirectUri)) {
                  throw new Exception(IDMOAuthErrorCode.INVALID_REDIRECT_URI.getI18nMsg());
               } else if ("".equals(requestScope)) {
                  throw new Exception(IDMOAuthErrorCode.SCOPE_NOT_LISTED.getI18nMsg());
               } else {
                  requestScope = requestScope.replaceAll("\\+", " ");
                  String[] scopeArray = requestScope.split(" ");
                  List<String> scopeList = new ArrayList<>(Arrays.asList(scopeArray));
                  scopeArray = validateScopeList(scopeList, refreshTokenStatus);
                  String reqScope = "";

                  for (String scope : scopeArray) {
                     reqScope = reqScope + scope + ",";
                  }

                  reqScope = reqScope.substring(0, reqScope.length() - 1);
                  responseTypeStr = responseTypeStr.replaceAll("\\+", " ");
                  String[] responseTypeArray = responseTypeStr.split(" ");
                  List<String> responseTypeList = new ArrayList<>(Arrays.asList(responseTypeArray));
                  int responseTypeBit = getResponseTypeBit(responseTypeList);
                  if (responseTypeBit == 0L) {
                     throw new Exception(IDMOAuthErrorCode.INVALID_RESPONSE_TYPE.getI18nMsg());
                  } else if ((allowedReponseTypes & responseTypeBit) != responseTypeBit) {
                     throw new Exception(IDMOAuthErrorCode.DISABLED_RESPONSE_TYPE.getI18nMsg());
                  } else if (!IDMOAuthConstants.RESPONSE_MODE_TYPES.contains(responseModeStr)) {
                     throw new Exception(IDMOAuthErrorCode.INVALID_RESPONSE_MODE.getI18nMsg());
                  } else if (isTokenResponseType(responseTypeBit) && "query".equals(responseModeStr)) {
                     throw new Exception(IDMOAuthErrorCode.INVALID_QUERY_RESPONSE_MODE.getI18nMsg());
                  } else if ((responseTypeBit & 4) == 4 && !scopeList.contains("openid")) {
                     throw new Exception(IDMOAuthErrorCode.OPENID_SCOPE_NOT_LISTED.getI18nMsg());
                  } else {
                     String c_hash = null;
                     String at_hash = null;
                     if ((responseTypeBit & 1) == 1) {
                        JSONObject authCodeObj = IDMOAuthUtils.generateAuthCode();
                        String authCode = authCodeObj.getString("AUTH_CODE");
                        c_hash = authCodeObj.getString("C_HASH");
                        responseData.put("code", authCode);
                        Boolean isPKCEEnabled = (Boolean)oauthConfigProps.get("IS_PKCE_ENABLED");
                        if (isPKCEEnabled && requestParams.opt("code_challenge") == null) {
                           throw new Exception(IDMOAuthErrorCode.NO_CODE_CHALLENGE.getI18nMsg());
                        }

                        IDMOAuthTokenHandler.addTokenDetails(authorizationId, authCode, "AUTHORIZATION_CODE", null);
                     }

                     JSONObject oauthClaimObject = new JSONObject();
                     JSONObject claimsObject = null;
                     JSONObject userInfo = new JSONObject();
                     if ((responseTypeBit & 2) == 2 || (responseTypeBit & 4) == 4) {
                        oauthClaimObject = IDMOAuthHandler.getTokenClaims(appConfigId, (long)responseTypeBit, scopeArray);
                        if (oauthClaimObject.has("claims")) {
                           claimsObject = oauthClaimObject.getJSONObject("claims");
                        }

                        userInfo = IDMOAuthHandler.getUserClaims(userId, appConfigId, claimsObject, IDMOAuthHandler.getOAuthAppAttributeList(appConfigId));
                     }

                     if ((responseTypeBit & 2) == 2) {
                        JSONObject accessTokenObj = IDMOAuthUtils.generateAccessToken(
                           appConfigId,
                           clientId,
                           accessTokenLifeTime,
                           userInfo,
                           oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"),
                           oauthClaimObject.getJSONArray("accessTokenClaims")
                        );
                        String accessToken = accessTokenObj.getString("ACCESS_TOKEN");
                        String jti = accessTokenObj.getString("JTI");
                        at_hash = accessTokenObj.getString("AT_HASH");
                        responseData.put("token", accessToken);
                        responseData.put("token_type", "bearer");
                        responseData.put("expires_in", accessTokenLifeTime);
                        IDMOAuthTokenHandler.addTokenDetails(authorizationId, accessToken, "ACCESS_TOKEN", jti);
                     }

                     if ((responseTypeBit & 4) == 4) {
                        JSONObject idTokenObj = IDMOAuthUtils.generateIDToken(
                           appConfigId,
                           clientId,
                           nonceStr,
                           c_hash,
                           at_hash,
                           requestParams.getString("AUTHENTICATED_TYPE"),
                           requestParams.getLong("AUTHENTICATED_TIME"),
                           userInfo,
                           oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"),
                           oauthClaimObject.getJSONArray("idTokenClaims"),
                           oauthClaimObject.getJSONArray("customIDTokenClaims")
                        );
                        String idToken = idTokenObj.getString("ID_TOKEN");
                        String jti = idTokenObj.getString("JTI");
                        responseData.put("id_token", idToken);
                        IDMOAuthTokenHandler.addTokenDetails(authorizationId, idToken, "ID_TOKEN", jti);
                     }

                     if (requestData.has("state")) {
                        responseData.put("state", requestData.getString("state"));
                     }

                     resultObj.put("RESPONSE_DATA", responseData);
                     return resultObj;
                  }
               }
            } else {
               throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ID.getI18nMsg());
            }
         }
      } catch (Exception var35) {
         throw new Exception(var35.getMessage());
      }
   }

   public static JSONObject getOauthToken(HttpServletRequest request, String clientId, String oauthConfigIdentifier) {
      JSONObject resultObj = new JSONObject();

      try {
         if (!IDMOAuthHandler.isValidTokenRequest(oauthConfigIdentifier, clientId)) {
            throw new Exception(IDMOAuthErrorCode.INVALID_CLIENT_ID_CS.getI18nMsg());
         }

         String grantType = request.getParameter("grant_type");
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(clientId);
         Long appConfigId = oauthConfigProps.getLong("APP_CONFIG_ID");
         Boolean refreshTokenStatus = oauthConfigProps.getBoolean("IS_REFRESH_TOKEN_ENABLED");
         Long accessTokenLifeTime = oauthConfigProps.getLong("ACCESS_TOKEN_LIFE_TIME");
         if (grantType == null) {
            throw new Exception(IDMOAuthErrorCode.NO_GRANT_TYPE.getI18nMsg());
         }

         if (!Arrays.asList(IDMOAuthConstants.TOKEN_GRANT_TYPES_ALLOWED).contains(grantType)) {
            throw new Exception(IDMOAuthErrorCode.INVALID_GRANT_TYPE.getI18nMsg());
         }

         JSONObject requestBufferData = new JSONObject();
         if (grantType.equals("authorization_code")) {
            requestBufferData = handleAuthorizationCodeGrant(request, oauthConfigIdentifier, (Boolean)oauthConfigProps.get("IS_PKCE_ENABLED"));
         } else if (grantType.equals("refresh_token")) {
            requestBufferData = handleRefreshTokenGrant(request, refreshTokenStatus, oauthConfigIdentifier);
         }

         resultObj.put("token_type", "Bearer");
         resultObj.put("expires_in", accessTokenLifeTime);
         Long authorizationId = requestBufferData.getLong("AUTHORIZATION_ID");
         String scope = requestBufferData.getString("SCOPE");
         String authType = requestBufferData.getString("AUTHENTICATED_TYPE");
         Long authTime = requestBufferData.getLong("AUTHENTICATED_TIME");
         Long userId = requestBufferData.getLong("USER_ID");
         String nonceStr = requestBufferData.optString("nonce", null);
         List<String> scopeList = Arrays.asList(scope.split(" "));
         Long responseTypeBit = IDMOAuthConstants.ResponseTypeBit.TOKEN;
         if (scopeList.contains("openid")) {
            responseTypeBit = responseTypeBit + IDMOAuthConstants.ResponseTypeBit.ID_TOKEN;
         }

         String[] scopeArray = scopeList.toArray(new String[0]);
         JSONObject oauthClaimObject = IDMOAuthHandler.getTokenClaims(appConfigId, responseTypeBit, scopeArray);
         JSONObject claimObject = null;
         if (oauthClaimObject.has("claims")) {
            claimObject = oauthClaimObject.getJSONObject("claims");
         }

         JSONObject userInfo = IDMOAuthHandler.getUserClaims(userId, appConfigId, claimObject, IDMOAuthHandler.getOAuthAppAttributeList(appConfigId));
         JSONObject accessTokenObj = IDMOAuthUtils.generateAccessToken(
            appConfigId,
            clientId,
            accessTokenLifeTime,
            userInfo,
            oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"),
            oauthClaimObject.getJSONArray("accessTokenClaims")
         );
         String accessToken = accessTokenObj.getString("ACCESS_TOKEN");
         String jti = accessTokenObj.getString("JTI");
         String at_hash = accessTokenObj.getString("AT_HASH");
         resultObj.put("access_token", accessToken);
         IDMOAuthTokenHandler.addTokenDetails(authorizationId, accessToken, "ACCESS_TOKEN", jti);
         if (scopeList.contains("openid")) {
            JSONObject idTokenObj = IDMOAuthUtils.generateIDToken(
               appConfigId,
               clientId,
               nonceStr,
               null,
               at_hash,
               authType,
               authTime,
               userInfo,
               oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"),
               oauthClaimObject.getJSONArray("idTokenClaims"),
               oauthClaimObject.getJSONArray("customIDTokenClaims")
            );
            String idToken = idTokenObj.getString("ID_TOKEN");
            jti = idTokenObj.getString("JTI");
            resultObj.put("id_token", idToken);
            IDMOAuthTokenHandler.addTokenDetails(authorizationId, idToken, "ID_TOKEN", jti);
         }

         if (scopeList.contains("offline_access") && refreshTokenStatus) {
            String refreshToken = null;
            if (!grantType.equals("refresh_token")) {
               JSONObject refreshTokenObj = IDMOAuthUtils.generateRefreshToken();
               refreshToken = refreshTokenObj.getString("REFRESH_TOKEN");
               IDMOAuthTokenHandler.addRefreshTokenDetails(authorizationId, refreshToken);
            }

            resultObj.put("refresh_token", refreshToken != null ? refreshToken : request.getParameter("refresh_token"));
         }
      } catch (Exception var29) {
         Exception e = var29;
         LOGGER.log(Level.SEVERE, "Error Occurred at getOauthToken :: " + var29.getMessage(), (Throwable)var29);

         try {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", e.getMessage());
            resultObj.put("error", errorObj);
         } catch (Exception var28) {
            LOGGER.log(Level.SEVERE, "Error Occurred at getOauthToken :: " + var29.getMessage(), (Throwable)var29);
         }
      }

      return resultObj;
   }

   public static JSONObject revokeToken(HttpServletRequest request, String clientId) {
      JSONObject resultObj = new JSONObject();

      try {
         if (request.getParameter("token") == null || request.getParameter("token_type_hint") == null) {
            throw new Exception(IDMOAuthErrorCode.MISSING_PARAMS_REVOKE.getI18nMsg());
         }

         String token = request.getParameter("token");
         String tokenTypeHint = request.getParameter("token_type_hint");
         if (!tokenTypeHint.equalsIgnoreCase("access_token") && !tokenTypeHint.equalsIgnoreCase("refresh_token")) {
            throw new Exception(IDMOAuthErrorCode.INVALID_TOKEN_TYPE_REVOKE.getI18nMsg());
         }

         String tokenType = tokenTypeHint.equalsIgnoreCase("access_token") ? "ACCESS_TOKEN" : "REFRESH_TOKEN";
         if (IDMOAuthTokenHandler.isValidToken(token, tokenType, null)) {
            IDMOAuthTokenHandler.deleteTokenDetails(token, tokenType);
         }
      } catch (Exception var7) {
         Exception e = var7;
         LOGGER.log(Level.SEVERE, "Error Occurred at revoking token :: " + var7.getMessage(), (Throwable)var7);

         try {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", e.getMessage());
            resultObj.put("error", errorObj);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Error Occurred at revoking token :: " + var7.getMessage(), (Throwable)var7);
         }
      }

      return resultObj;
   }

   public static JSONObject getUserInfo(Long userId, Long authorizationId) {
      JSONObject resultObj = new JSONObject();

      try {
         JSONObject requestBufferDetails = IDMOAuthHandler.getOauthRequestDetails(authorizationId);
         String scopes = requestBufferDetails.getString("SCOPE");
         String[] scopeArray = scopes.split(" ");
         JSONObject oauthClaims = IDMOAuthHandler.getTokenClaims(requestBufferDetails.getLong("APP_CONFIG_ID"), 0L, scopeArray);
         JSONObject claimObject = oauthClaims.getJSONObject("claims");
         Long appId = IDMAppHandler.getAppIdFromAppConfigId(requestBufferDetails.getLong("APP_CONFIG_ID"));
         JSONObject oauthProps = IDMOAuthHandler.getOAuthProps(appId);
         JSONObject appAttributes = new JSONObject(
            oauthProps != null ? oauthProps.optString("DEFAULT_APP_ATTRIB_MAPPING") : IDMOAuthHandler.getDefaultOAuthMappingAttribute()
         );
         JSONObject userClaims = IDMOAuthHandler.getUserClaims(userId, requestBufferDetails.getLong("APP_CONFIG_ID"), claimObject, appAttributes);
         Iterator<String> claimsItr = claimObject.keys();

         while (claimsItr.hasNext()) {
            String claimKey = claimsItr.next();
            if (!userClaims.optString(claimKey, "").equals("")) {
               resultObj.put(claimKey, userClaims.get(claimKey));
            } else {
               resultObj.put(claimKey, userClaims.optString("sub", ""));
            }
         }
      } catch (Exception var15) {
         Exception e = var15;
         LOGGER.log(Level.SEVERE, "Error occurred at getUserInfo :: ", (Throwable)var15);

         try {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", e.getMessage());
            resultObj.put("error", errorObj);
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Error occurred at getUserInfo :: ", (Throwable)var15);
         }
      }

      return resultObj;
   }

   public static JSONObject getJWKS(String oauthConfigIdentifier) {
      JSONObject keySet = new JSONObject();

      try {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentifier);
         Long appConfigId = oauthConfigProps.getLong("APP_CONFIG_ID");
         String algorithm = oauthConfigProps.getString("ALGORITHM");
         if (algorithm.startsWith("RS")) {
            JSONObject keysInfo = IDMOAuthHandler.getCurrentKeyInfo(appConfigId);
            if (keysInfo != null && keysInfo.length() > 0) {
               String publicKeyStr = keysInfo.getString("PUBLIC_KEY");
               byte[] data = Base64.getDecoder().decode(publicKeyStr.getBytes());
               KeyFactory keyFactory = KeyFactory.getInstance("RSA");
               RSAPublicKey publicKey = (RSAPublicKey)keyFactory.generatePublic(new X509EncodedKeySpec(data));
               JWK jwk = new Builder(publicKey)
                  .keyUse(KeyUse.SIGNATURE)
                  .keyID(keysInfo.getString("KID"))
                  .algorithm(new Algorithm(keysInfo.getString("ALGORITHM")))
                  .build();
               JSONObject key = new JSONObject(jwk.toJSONString());
               JSONArray keys = new JSONArray().put(key);
               keySet.put("keys", keys);
            }
         } else {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", IDMOAuthErrorCode.INVALID_KEY_ALGORITHM.getI18nMsg());
            keySet.put("error", errorObj);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Error occurred at getJWKS :: ", (Throwable)var13);
      }

      return keySet;
   }

   public static JSONObject getURLPaths(String requestUrlPath) {
      requestUrlPath = requestUrlPath.substring(1, requestUrlPath.length());
      String[] urlPathList = requestUrlPath.split("/");
      int urlPathListLength = urlPathList.length;
      JSONObject urlPaths = new JSONObject();
      String oauthAction = null;
      String configIdentifier = null;

      try {
         if (requestUrlPath.endsWith(".well-known/openid-configuration")) {
            oauthAction = urlPathList[urlPathListLength - 2];
            configIdentifier = urlPathList[urlPathListLength - 3];
         } else {
            oauthAction = urlPathList[urlPathListLength - 1];
            configIdentifier = urlPathList[urlPathListLength - 2];
         }

         urlPaths.put("OAUTH_ACTION", oauthAction);
         urlPaths.put("CONFIG_IDENTIFIER", configIdentifier);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Unable to process the request URL :: ", (Throwable)var7);
      }

      return urlPaths;
   }
}
