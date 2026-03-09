package com.manageengine.idmf.fw.iamapps.filter;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthErrorCode;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthRequestHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IDMOAuthFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthFilter.class.getName());

   public void init(FilterConfig fc) throws ServletException {
   }

   public void doFilter(ServletRequest req, ServletResponse res, FilterChain fc) throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest)req;
      HttpServletResponse response = (HttpServletResponse)res;
      String requestUrlPath = request.getPathInfo();
      JSONObject urlPaths = IDMOAuthRequestHandler.getURLPaths(requestUrlPath);
      String oauthAction = urlPaths.optString("OAUTH_ACTION");
      String configIdentifier = urlPaths.optString("CONFIG_IDENTIFIER");
      IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
      idmApplicationsImpl.setOauthInitCookies(response);

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (configIdentifier.equalsIgnoreCase("common")) {
            fc.doFilter(req, res);
         } else {
            boolean isValidOAuthReqUri = IDMAPIFactory.getIdmApplicationsImpl().isValidOAuthReqUri(configIdentifier);
            if (!isValidOAuthReqUri) {
               throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZE_REQUEST.getI18nMsg());
            }

            IDMApplicationsInterface idmAppImpl = IDMAPIFactory.getIdmApplicationsImpl();
            idmAppImpl.handlePersistence(configIdentifier);
            Long appConfigId = IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", configIdentifier).getLong("APP_CONFIG_ID");
            if (!IDMOAuthHandler.isValidToOAuthLogin(configIdentifier)) {
               Long userId = idmAppImpl.getCurrentUserId();
               if (appConfigId != null && userId != null && userId != 0L) {
                  JSONObject userDetails = idmAppImpl.getUserLoginDetails(request);
                  JSONObject auditParams = new JSONObject();
                  auditParams.put("APP_CONFIG_ID", appConfigId);
                  auditParams.put("USER_ID", userDetails.optLong("LOGIN_ID"));
                  auditParams.put("USER_NAME", userDetails.optString("USERNAME"));
                  auditParams.put("TIMESTAMP", System.currentTimeMillis());
                  auditParams.put("ACCESS_STATUS", false);
                  auditParams.put("REMARKS", "idmf.iamapps.sso.oauth.error.app_not_enabled");
                  auditParams.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
                  auditParams.put("IS_IDP_INITIATED", false);
                  auditParams.put("MODULE", "idmf.iamapps.module.sso.oauth");
                  auditParams.put("MODULE_NAME", "OAUTH_SSO");
                  auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(appConfigId).optString("APPLICATION_NAME"));
                  IDMAPIFactory.getIdmApplicationsImpl().auditApplicationAccess(request, auditParams);
               }

               throw new Exception(IDMOAuthErrorCode.INVALID_AUTHORIZE_REQUEST.getI18nMsg());
            }

            if (oauthAction.equals("authorize")) {
               Long auditId = IDMOAuthHandler.auditOAuthAuthorizationRequest(request);
               String oauthRequestId = IDMOAuthHandler.addAuthorizationReqBuffer(request, auditId);
               idmAppImpl.addOAuthCookieSession(appConfigId, oauthRequestId, request, response);
               response.sendRedirect(idmAppImpl.getSSOInitURL(request, oauthRequestId, "OAUTH"));
            } else {
               fc.doFilter(req, res);
            }
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var19);
         request.setAttribute("error", var19.getMessage());

         try {
            IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            JSONObject ssoResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            request.getRequestDispatcher(ssoResponseFormJSPPath.getString("OAUTH_RESP_ERROR_JSP_PATH")).forward(request, response);
         } catch (Exception var18) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var18);
         }
      }
   }

   public void destroy() {
   }
}
