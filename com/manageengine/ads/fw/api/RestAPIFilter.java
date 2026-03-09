package com.manageengine.ads.fw.api;

import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthScopeHandler;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthToken;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.URLEncoder;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.FilterConfig;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class RestAPIFilter implements RestAPIConstants {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static RequestDispatcher root = null;
   private static String apiAuthClass = null;
   private static String apiErrorClass = null;

   public static boolean doAction(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject config, FilterConfig filterConfig) {
      HttpServletRequest httpServletRequest = (HttpServletRequest)servletRequest;
      String productName = httpServletRequest.getParameter("PRODUCT_NAME");
      String responseType = httpServletRequest.getParameter("RESPONSE_TYPE");
      String userName = httpServletRequest.getParameter("userName");
      String domainName = httpServletRequest.getParameter("domainName");
      String requestURI = SecurityUtil.getNormalizedURI(httpServletRequest.getRequestURI());
      String contextPath = httpServletRequest.getContextPath();
      requestURI = requestURI.replaceFirst(contextPath, "");
      requestURI = requestURI.replaceAll("//", "/");
      out.log(Level.INFO, "productHost " + httpServletRequest.getRemoteHost());
      out.log(Level.INFO, "productName " + productName);
      out.log(Level.INFO, "responseType " + responseType);
      out.log(Level.INFO, "userName " + userName);
      out.log(Level.INFO, "domainName " + domainName);
      out.log(Level.INFO, "requestURI " + requestURI);
      out.log(Level.INFO, "contextPath " + contextPath);
      out.log(Level.FINE, "requestMethod " + httpServletRequest.getMethod());

      try {
         Properties parameters = RestAPIUtil.getParameters(httpServletRequest);
         JSONObject apiDetails = RestAPIUtil.getAPIDetails(requestURI, parameters);
         if (apiDetails == null) {
            throw new Exception("00000006");
         } else {
            boolean isAPIExposed = apiDetails.has("IS_API_EXPOSED") && apiDetails.getBoolean("IS_API_EXPOSED");
            boolean isAPIAuthDefined = false;
            if (isAPIExposed) {
               String apiAuthClass = config.optString("EXPOSED_API_AUTHORIZATION", "com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenAuthorization");
               String apiErrorClass = config.optString("EXPOSED_API_ERROR_HANDLER", "com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenErrorHandler");
               apiAuthClass = apiDetails.optString("API_AUTHORIZATION", apiAuthClass);
               apiErrorClass = apiDetails.optString("API_ERROR_HANDLER", apiErrorClass);
               httpServletRequest.setAttribute("API_AUTHORIZATION", apiAuthClass);
               httpServletRequest.setAttribute("API_ERROR_HANDLER", apiErrorClass);
            } else if (apiDetails.has("API_AUTHORIZATION") && apiDetails.has("API_ERROR_HANDLER")) {
               RestAPIFilter.apiAuthClass = apiDetails.optString("API_AUTHORIZATION", null);
               RestAPIFilter.apiErrorClass = apiDetails.optString("API_ERROR_HANDLER", null);
               isAPIAuthDefined = true;
            } else {
               RestAPIFilter.apiAuthClass = config.optString("API_AUTHORIZATION", "com.manageengine.ads.fw.api.RestAPIAuthorizationImpl");
               RestAPIFilter.apiErrorClass = config.optString("API_ERROR_HANDLER", "com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl");
            }

            if (!RestAPIUtil.isParameterAuthorized(apiDetails.getLong("API_ID"), parameters)) {
               throw new Exception("00000007");
            } else if (!apiDetails.getBoolean("IS_ALLOWED_ON_DEMO") && CommonUtil.isDemo()) {
               throw new Exception("00000014");
            } else if (apiDetails.getBoolean("IS_HS_REQUIRED") && !checkHandshake(servletRequest, servletResponse, apiDetails, filterConfig)) {
               return false;
            } else {
               httpServletRequest.setAttribute("API_ID", apiDetails.getLong("API_ID"));
               if (isAPIExposed) {
                  if (!checkExposedAPI(servletRequest, servletResponse, apiDetails)) {
                     return false;
                  }

                  setUserCredentialsForExposedAPI(httpServletRequest);
               } else {
                  Class classToInvoke = Class.forName(RestAPIFilter.apiAuthClass);
                  RestAPIAuthorization apiAuth = (RestAPIAuthorization)classToInvoke.newInstance();
                  httpServletRequest.setAttribute("API_AUTHORIZATION_CLASS_INSTANCE", apiAuth);
                  String apiAuthUrlPattern = config.optString("API_AUTH_URL_PATTERN", "/RestAPI/WC/.*");
                  if (isAPIAuthDefined || Pattern.matches(apiAuthUrlPattern, requestURI)) {
                     if (apiAuth.isAuthorized(httpServletRequest)) {
                        return true;
                     }

                     throw new Exception("00000009");
                  }
               }

               return true;
            }
         }
      } catch (Exception var18) {
         out.log(Level.INFO, "Exception in RestAPIFilter doAction(): ", (Throwable)var18);
         forwardHtmlResponse(responseType, var18.getMessage(), servletRequest, servletResponse, filterConfig);
         return false;
      }
   }

   private static boolean checkHandshake(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject apiDetails, FilterConfig filterConfig) {
      HttpServletRequest httpServletRequest = (HttpServletRequest)servletRequest;
      String token = ADSAuthTokenHandler.getFwToken(httpServletRequest);

      try {
         if (!isAllowedHTTPMethod(httpServletRequest.getMethod(), apiDetails.getLong("API_ID"))) {
            throw new Exception("00000017");
         }

         boolean isAccessTokenAPI = apiDetails.getString("API_NAME").equals("GET_ACCESS_TOKEN");
         boolean isTokenHandshake = apiDetails.getBoolean("TOKEN_HANDSHAKE");
         if (token == null || !isTokenHandshake && !isAccessTokenAPI) {
            String productName = httpServletRequest.getParameter("PRODUCT_NAME");
            String handshakeKey = httpServletRequest.getParameter("HANDSHAKE_KEY");
            String sequenceNo = httpServletRequest.getParameter("SEQUENCE_ID");
            if (handshakeKey == null && httpServletRequest.getMethod().equalsIgnoreCase(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.GET.toString())) {
               String authzType = "HANDSHAKE_KEY ";
               String authz = httpServletRequest.getHeader("Authorization");
               handshakeKey = authz != null && authz.startsWith("HANDSHAKE_KEY ") ? authz.substring("HANDSHAKE_KEY ".length()) : null;
            }

            if (productName == null || handshakeKey == null) {
               throw new Exception("00000007");
            }

            out.log(Level.INFO, "Inside Handshake using HS_KEY");
            String result = "";
            Long productId = CommonUtil.isMSSP() && sequenceNo != null ? CommonUtil.getProductIdBySequenceNo(sequenceNo) : CommonUtil.getProductId(productName);
            String url = RestAPIUtil.getAPIURL(CommonUtil.getProductName(productId), "HSKEY_AUTHENTICATOR");
            if (productName.equalsIgnoreCase("ServiceNow")) {
               JSONObject payLoad = new JSONObject();
               payLoad.put("PRODUCT_NAME", URLEncoder.encode(CommonUtil.getProductName()));
               payLoad.put("HANDSHAKE_KEY", URLEncoder.encode(handshakeKey));
               Properties requestHeaders = new Properties();
               requestHeaders.put("Content-Type", "application/json;charset=UTF-8");
               Properties params = new Properties();
               params.put("header", requestHeaders);
               params.put("rawPayLoad", payLoad.toString());
               params.put("method", "post");
               result = RestAPIUtil.getConnectionResult(url, params);
            } else {
               String params = "PRODUCT_NAME=" + URLEncoder.encode(CommonUtil.getProductName()) + "&" + "HANDSHAKE_KEY" + "=" + URLEncoder.encode(handshakeKey);
               result = RestAPIUtil.getConnectionResult(url, params);
            }

            if (!result.equalsIgnoreCase("Success")) {
               throw new Exception("00000003");
            }
         } else {
            try {
               out.info("Inside handshake using token.");
               ADSAuthToken authtoken = isAccessTokenAPI
                  ? ADSAuthTokenHandler.getRefreshTokenInstance(token)
                  : ADSAuthTokenHandler.getAccessTokenInstance(token);
               if (!authtoken.isValid()) {
                  throw new Exception("AT001");
               }

               if (!isAccessTokenAPI && ADSAuthScopeHandler.getADSAuthTokenInterface().isScopesRestricted()) {
                  Set<Long> apis;
                  if (authtoken.getAccountId() != null) {
                     Set<Long> roles = ADSAuthTokenHandler.getADSAuthTokenInterface().getRoles(authtoken.getAccountId());
                     apis = ADSAuthScopeHandler.getMappedAPIs(roles);
                  } else {
                     apis = ADSAuthScopeHandler.getMappedAPIs(authtoken.getProductId());
                  }

                  if (!apis.isEmpty() && !apis.contains(apiDetails.getLong("API_ID"))) {
                     throw new Exception("AT002");
                  }
               }
            } catch (Exception var17) {
               out.log(Level.FINE, "Exception in Rest API token handshake: ", (Throwable)var17);
               servletRequest.setAttribute("API_ERROR_HANDLER", "com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenErrorHandler");
               forwardJSONResponse(var17.getMessage(), servletRequest, servletResponse);
               return false;
            }
         }
      } catch (Exception var18) {
         out.log(Level.INFO, "Exception in Rest API Filter handshake: ", (Throwable)var18);
         String responseType = httpServletRequest.getParameter("RESPONSE_TYPE");
         forwardHtmlResponse(responseType, var18.getMessage(), servletRequest, servletResponse, filterConfig);
         return false;
      }

      out.log(Level.INFO, "Handshake Completed");
      return true;
   }

   private static boolean checkExposedAPI(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject apiDetails) {
      HttpServletRequest httpServletRequest = (HttpServletRequest)servletRequest;

      try {
         if (!isAllowedHTTPMethod(httpServletRequest.getMethod(), apiDetails.getLong("API_ID"))) {
            throw new Exception("AT003");
         } else {
            RestAPIAuthorization apiAuth;
            try {
               Class classToInvoke = Class.forName((String)httpServletRequest.getAttribute("API_AUTHORIZATION"));
               apiAuth = (RestAPIAuthorization)classToInvoke.newInstance();
               httpServletRequest.setAttribute("API_AUTHORIZATION_CLASS_INSTANCE", apiAuth);
            } catch (Exception var6) {
               out.log(Level.SEVERE, "Unable to instantiate RestAPIAuthorization class: ", (Throwable)var6);
               forwardJSONResponse(var6.getMessage(), servletRequest, servletResponse);
               return false;
            }

            if (!apiAuth.isAuthorized(httpServletRequest)) {
               throw new Exception("AT002");
            } else {
               return true;
            }
         }
      } catch (Exception var7) {
         out.log(Level.FINE, "Exception in checking exposed API: ", (Throwable)var7);
         forwardJSONResponse(var7.getMessage(), servletRequest, servletResponse);
         return false;
      }
   }

   private static void setUserCredentialsForExposedAPI(HttpServletRequest request) {
      try {
         Object accountID = request.getAttribute("ACCOUNT_ID");
         if (accountID != null) {
            SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
            query.addSelectColumn(Column.getColumn((String)null, "*"));
            query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
            Criteria criteria = new Criteria(Column.getColumn("AaaAccount", "ACCOUNT_ID"), accountID, 0);
            query.setCriteria(criteria);
            DataObject accountDO = DataAccess.get(query);
            WritableCredential wcr = AuthDBUtil.constructCredential(accountDO);
            AuthUtil.setUserCredential(AuthUtil.transform(wcr));
         }
      } catch (DataAccessException var6) {
         out.log(Level.FINE, "Exception while setting user credentials for exposed API: ", (Throwable)var6);
      }
   }

   public static void forwardHtmlResponse(String resType, String errorCode, ServletRequest servletRequest, ServletResponse servletResponse, FilterConfig config) {
      try {
         HttpServletRequest request = (HttpServletRequest)servletRequest;
         HttpServletResponse response = (HttpServletResponse)servletResponse;
         Class classToInvoke = null;
         String resultResponse = null;
         if (request.getAttribute("API_ERROR_HANDLER") != null) {
            classToInvoke = Class.forName((String)request.getAttribute("API_ERROR_HANDLER"));
         } else {
            classToInvoke = Class.forName(apiErrorClass);
         }

         RestAPIErrorHandler errorHandler = (RestAPIErrorHandler)classToInvoke.newInstance();
         Properties statusProps = errorHandler.getErrorProperties(errorCode);
         if (resType == null || resType.equalsIgnoreCase("json")) {
            resultResponse = CommonUtil.getJSONString(statusProps);
         }

         out.log(Level.INFO, "Error occured in filter : " + resultResponse);
         ADSObjectBuilder.getInstance().getProductDataProviderImpl().preResponseAction(request, response);
         ADSObjectBuilder.getInstance().getProductDataProviderImpl().restApiErrorResponseAction(request, response, errorCode, resultResponse);
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }
   }

   public static void forwardJSONResponse(String errorCode, ServletRequest request, ServletResponse response) {
      try {
         String apiErrorClass = request.getAttribute("API_ERROR_HANDLER") != null
            ? (String)request.getAttribute("API_ERROR_HANDLER")
            : RestAPIFilter.apiErrorClass;
         Class classToInvoke = Class.forName(apiErrorClass);
         RestAPIErrorHandler errorHandler = (RestAPIErrorHandler)classToInvoke.newInstance();
         Properties statusProps = errorHandler.getErrorProperties(errorCode);
         CommonUtil.setResponseJSON((HttpServletResponse)response, CommonUtil.getJSONString(statusProps));
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   public static boolean isAllowedHTTPMethod(String method, long apiId) {
      List<String> allowedMethods = RestAPIUtil.getAllowedMethods(apiId);
      return allowedMethods.contains(method);
   }

   public static boolean isAPIExposed(HttpServletRequest httpServletRequest, JSONObject config) {
      String requestURI = httpServletRequest.getRequestURI();
      String contextPath = httpServletRequest.getContextPath();
      requestURI = requestURI.replaceFirst(contextPath, "");

      try {
         Properties parameters = RestAPIUtil.getParameters(httpServletRequest);
         JSONObject apiDetails = RestAPIUtil.getAPIDetails(requestURI.replaceAll("//", "/"), parameters);
         if (apiDetails != null && apiDetails.has("IS_API_EXPOSED") && apiDetails.getBoolean("IS_API_EXPOSED")) {
            String apiAuthClass = config.optString("EXPOSED_API_AUTHORIZATION", "com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenAuthorization");
            String apiErrorClass = config.optString("EXPOSED_API_ERROR_HANDLER", "com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenErrorHandler");
            apiAuthClass = apiDetails.optString("API_AUTHORIZATION", apiAuthClass);
            apiErrorClass = apiDetails.optString("API_ERROR_HANDLER", apiErrorClass);
            httpServletRequest.setAttribute("API_AUTHORIZATION", apiAuthClass);
            httpServletRequest.setAttribute("API_ERROR_HANDLER", apiErrorClass);
            return true;
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Unable to get api details. ", (Throwable)var8);
      }

      return false;
   }

   public static void doCleanUpTask(HttpServletRequest request, HttpServletResponse response) {
      try {
         Object instanceObj = request.getAttribute("API_AUTHORIZATION_CLASS_INSTANCE");
         if (instanceObj != null) {
            RestAPIAuthorization apiAuth = (RestAPIAuthorization)instanceObj;
            apiAuth.cleanupTask(request, response);
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "doCleanUpTask: Unable to perform response processor: ", (Throwable)var4);
      }
   }
}
