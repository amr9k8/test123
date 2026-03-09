package com.manageengine.idmf.fw.iamapps.client.oauth;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthErrorCode;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthRequestHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.http.entity.ContentType;
import org.json.JSONObject;

public class IDMOAuthApiValidationServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthApiValidationServlet.class.getName());

   public static void sendResponse(HttpServletRequest request, HttpServletResponse response, JSONObject result) throws IOException {
      response.setContentType(ContentType.APPLICATION_JSON.toString());
      LOGGER.log(Level.FINEST, "Path :: {0} | Status :: {1}", new Object[]{request.getPathInfo(), response.getStatus()});
      IDMOAuthHandler.auditOAuthRequest(request, result);
      if (result.has("error")) {
         response.setStatus(400);
      } else {
         response.setStatus(200);
      }

      response.getWriter().print(result);
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      JSONObject resultObj = new JSONObject();
      String requestUrlPath = request.getPathInfo();
      JSONObject urlPaths = IDMOAuthRequestHandler.getURLPaths(requestUrlPath);
      String oauthAction = urlPaths.optString("OAUTH_ACTION");
      String configIdentifier = urlPaths.optString("CONFIG_IDENTIFIER");

      try {
         if (oauthAction.equalsIgnoreCase(".well-known")) {
            if (configIdentifier.equalsIgnoreCase("common")) {
               sendResponse(request, response, IDMOAuthHandler.getWellKnowConfiguration(configIdentifier));
            } else {
               sendResponse(request, response, IDMOAuthHandler.getWellKnowConfiguration(configIdentifier));
            }
         } else if (oauthAction.equals("token")) {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", IDMOAuthErrorCode.GET_NOT_SUPPORTED_TOKEN.getI18nMsg());
            resultObj.put("error", errorObj);
            sendResponse(request, response, resultObj);
         } else if (oauthAction.equals("userinfo")) {
            this.doPost(request, response);
         } else if (oauthAction.equals("revoke")) {
            JSONObject errorObj = new JSONObject();
            errorObj.put("error_description", IDMOAuthErrorCode.GET_NOT_SUPPORTED_REVOKE.getI18nMsg());
            resultObj.put("error", errorObj);
            sendResponse(request, response, resultObj);
         } else if (oauthAction.equals("keys")) {
            this.handleKeysInfo(request, response, configIdentifier);
         } else if (oauthAction.equals("idpinit")) {
            IDMOAuthRequestHandler.processIdpFlow(request, response, configIdentifier);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
         request.setAttribute("error", var12.getMessage());

         try {
            IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            JSONObject ssoResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            request.getRequestDispatcher(ssoResponseFormJSPPath.getString("OAUTH_RESP_ERROR_JSP_PATH")).forward(request, response);
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var11);
         }
      }
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      String requestUrlPath = request.getPathInfo();
      requestUrlPath = requestUrlPath.substring(1, requestUrlPath.length());
      String[] urlPathList = requestUrlPath.split("/");
      int urlPathListLength = urlPathList.length;
      String oauthAction = urlPathList[urlPathListLength - 1];
      String configIdentifier = urlPathList[urlPathListLength - 2];

      try {
         if (oauthAction.equals("token")) {
            this.handleOauthToken(request, response, configIdentifier);
         } else if (oauthAction.equals("userinfo")) {
            this.handleUserInfo(request, response, configIdentifier);
         } else if (oauthAction.equals("keys")) {
            this.handleKeysInfo(request, response, configIdentifier);
         } else if (oauthAction.equals("revoke")) {
            this.handleTokenRevokation(request, response, configIdentifier);
         } else if (oauthAction.equals(".well-known/openid-configuration")) {
            sendResponse(request, response, IDMOAuthHandler.getWellKnowConfiguration(configIdentifier));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
         request.setAttribute("error", var12.getMessage());

         try {
            IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            JSONObject ssoResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            request.getRequestDispatcher(ssoResponseFormJSPPath.getString("OAUTH_RESP_ERROR_JSP_PATH")).forward(request, response);
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var11);
         }
      }
   }

   public void handleOauthToken(HttpServletRequest request, HttpServletResponse response, String oauthConfigIdentifier) {
      try {
         JSONObject resultObj = IDMOAuthRequestHandler.validateClientAuthentication(request, "token", oauthConfigIdentifier);
         if (!resultObj.has("error")) {
            String clientId = resultObj.getString("OAUTH_CLIENT_ID");
            resultObj = IDMOAuthRequestHandler.getOauthToken(request, clientId, oauthConfigIdentifier);
         }

         sendResponse(request, response, resultObj);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at sendOauthToken :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public void handleUserInfo(HttpServletRequest request, HttpServletResponse response, String oauthConfigIdentifier) {
      try {
         JSONObject resultObj = IDMOAuthRequestHandler.verifyAccessToken(request);
         if (!resultObj.has("error")) {
            Long userId = resultObj.getLong("OAUTH_USER_ID");
            Long authorizationId = resultObj.getLong("OAUTH_AUTHORIZATION_ID");
            resultObj = IDMOAuthRequestHandler.getUserInfo(userId, authorizationId);
         }

         sendResponse(request, response, resultObj);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred at sendUserInfo :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public void handleKeysInfo(HttpServletRequest request, HttpServletResponse response, String oauthConfigIdentifier) {
      try {
         JSONObject resultObj = IDMOAuthRequestHandler.getJWKS(oauthConfigIdentifier);
         sendResponse(request, response, resultObj);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at sendUserInfo :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public void handleTokenRevokation(HttpServletRequest request, HttpServletResponse response, String oauthConfigIdentifier) {
      try {
         JSONObject resultObj = IDMOAuthRequestHandler.validateClientAuthentication(request, "revoke", oauthConfigIdentifier);
         if (!resultObj.has("error")) {
            String clientId = resultObj.getString("OAUTH_CLIENT_ID");
            resultObj = IDMOAuthRequestHandler.revokeToken(request, clientId);
         }

         sendResponse(request, response, resultObj);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at sendUserInfo :: " + var6.getMessage(), (Throwable)var6);
      }
   }
}
