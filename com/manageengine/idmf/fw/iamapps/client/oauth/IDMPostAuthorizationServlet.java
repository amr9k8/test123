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
import org.json.JSONObject;

public class IDMPostAuthorizationServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(IDMPostAuthorizationServlet.class.getName());

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.doPost(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String oauthRequestId = null;
      IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();

      try {
         oauthRequestId = applicationsInterface.getSSOReqID(request, response, "OAUTH");
         if (oauthRequestId == null) {
            throw new Exception(IDMOAuthErrorCode.INVALID_OAUTH_REQUEST.getI18nMsg());
         }

         if (oauthRequestId == null || !IDMOAuthHandler.validateOAuthRequest(oauthRequestId)) {
            throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZE_REQUEST.getI18nMsg());
         }

         IDMOAuthHandler.updateAuthorizationReqBuffer(request, oauthRequestId);
         JSONObject cachedRequestParams = IDMOAuthHandler.getOAuthRequestParams(oauthRequestId);
         Long userId = applicationsInterface.getUserLoginDetails(request).optLong("LOGIN_ID");
         JSONObject authorizeObj = this.authorize(request, response, cachedRequestParams);
         IDMOAuthHandler.updateOAuthAuthorizationAudit(true, userId, null, cachedRequestParams.getLong("AUDIT_ID"));
         IDMOAuthHandler.addAppAccessAudit(request, cachedRequestParams.getLong("AUDIT_ID"));
         this.sendOauthResponse(request, response, authorizeObj);
      } catch (Exception var15) {
         Exception e = var15;
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var15);
         request.setAttribute("error", var15.getMessage());

         try {
            JSONObject cachedRequestParams = IDMOAuthHandler.getOAuthRequestParams(oauthRequestId);
            Long userId = applicationsInterface.getUserLoginDetails(request).optLong("LOGIN_ID");
            IDMOAuthHandler.updateOAuthAuthorizationAudit(false, userId, e.getMessage(), cachedRequestParams.optLong("AUDIT_ID", -1L));
            IDMOAuthHandler.addAppAccessAudit(request, cachedRequestParams.optLong("AUDIT_ID", -1L));
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
         } finally {
            JSONObject ssoResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            request.getRequestDispatcher(ssoResponseFormJSPPath.optString("OAUTH_RESP_ERROR_JSP_PATH", null)).forward(request, response);
         }
      }
   }

   public JSONObject authorize(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams) throws Exception {
      try {
         JSONObject authorizeObj = IDMOAuthRequestHandler.authorize(request, response, requestParams);
         if (authorizeObj.has("error")) {
            JSONObject errorObj = (JSONObject)authorizeObj.get("error");
            String errorMsg = errorObj.optString("error_description", null);
            response.setStatus(errorObj.optInt("ERROR_STATUS_CODE", 400));
            throw new Exception(errorMsg);
         } else {
            JSONObject requestData = authorizeObj.getJSONObject("REQUEST_DATA");
            String responseMode = requestData.optString(
               "response_mode", requestData.optString("response_type", null).equalsIgnoreCase("code") ? "query" : "form_post"
            );
            if (!"query".equals(responseMode) && !"fragment".equals(responseMode) && !"form_post".equals(responseMode)) {
               throw new Exception(IDMOAuthErrorCode.INVALID_RESPONSE_MODE.getI18nMsg());
            } else {
               return authorizeObj;
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while authorize of OAuth Request :: " + var7.getMessage(), (Throwable)var7);
         throw new Exception(var7.getMessage());
      }
   }

   private void sendOauthResponse(HttpServletRequest request, HttpServletResponse response, JSONObject authorizeObj) throws Exception {
      try {
         JSONObject requestData = (JSONObject)authorizeObj.get("REQUEST_DATA");
         JSONObject responseData = (JSONObject)authorizeObj.get("RESPONSE_DATA");
         String responseMode = requestData.optString(
            "response_mode", requestData.optString("response_type", null).equalsIgnoreCase("code") ? "query" : "form_post"
         );
         String redirectUri = requestData.optString("redirect_uri");
         String respParams = IDMOAuthRequestHandler.setURLParams(responseData);
         IDMAPIFactory.getIdmApplicationsImpl().postOAuthLogin(request, response);
         if ("query".equals(responseMode)) {
            redirectUri = redirectUri + (redirectUri.contains("?") ? "&" : "?") + respParams;
            response.sendRedirect(redirectUri);
         } else if ("fragment".equals(responseMode)) {
            redirectUri = redirectUri + "#" + respParams;
            response.sendRedirect(redirectUri);
         } else if ("form_post".equals(responseMode)) {
            request.setAttribute("redirect_uri", redirectUri);
            request.setAttribute("params", responseData);
            IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            JSONObject ssoResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            request.getRequestDispatcher(ssoResponseFormJSPPath.optString("OAUTH_RESP_FORM_JSP_PATH", null)).forward(request, response);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while sending Oauth Response :: " + var11.getMessage(), (Throwable)var11);
         throw new Exception("General Exception");
      }
   }
}
