package com.manageengine.idmf.fw.iamapps.client.saml;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLRequestHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLUtil;
import java.io.IOException;
import java.security.cert.CertificateExpiredException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMSAMLAuthenticationServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(IDMSAMLAuthenticationServlet.class.getName());

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.doPost(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) {
      try {
         IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
         String samlReqID = applicationsInterface.getSSOReqID(request, response, "SAML");
         response.setContentType("text/html");
         if (samlReqID == null) {
            throw new Exception("idmf.iamapps.sso.saml.error.invalid_request");
         }

         JSONObject samlRequestData = SSOSAMLHandler.getSAMLReqData(samlReqID);
         String authMethod = samlRequestData.optString("AUTHENTICATION_METHOD");
         if (authMethod.equalsIgnoreCase("idpInitiatedSSO")) {
            this.idpInitiatedSSO(request, response, samlReqID);
         } else if (authMethod.equalsIgnoreCase("spInitiatedSSO")) {
            this.spInitiatedSSO(request, response, samlReqID);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
         request.setAttribute("saml_error", var8.getMessage());

         try {
            IDMApplicationsInterface applicationsInterfacex = IDMAPIFactory.getIdmApplicationsImpl();
            JSONObject samlResponseFormJSPPath = applicationsInterfacex.getSSORediectUrls();
            request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
         }
      }
   }

   private void idpInitiatedSSO(HttpServletRequest request, HttpServletResponse response, String samlReqID) {
      JSONObject samlResponseFormJSPPath = new JSONObject();
      JSONObject auditParams = new JSONObject();
      JSONObject userLoginDetails = new JSONObject();

      try {
         IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();

         try {
            JSONObject samlRequestData = SSOSAMLHandler.getSAMLReqData(samlReqID);
            String appName = samlRequestData.optString("APP_NAME");
            Long appConfigId = samlRequestData.optLong("APP_CONFIG_ID");
            String configIdentifier = samlRequestData.optString("CONFIG_IDENTIFIER");
            auditParams.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
            auditParams.put("APP_CONFIG_ID", appConfigId);
            auditParams.put("IS_IDP_INITIATED", true);
            auditParams.put("ACCESS_STATUS", true);
            auditParams.put("MODULE", "idmf.iamapps.module.sso.saml");
            auditParams.put("MODULE_NAME", "SAML_SSO");
            auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(appConfigId).optString("APPLICATION_NAME"));
            samlResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            userLoginDetails = applicationsInterface.getUserLoginDetails(request);
            auditParams.put("USER_ID", userLoginDetails.optLong("LOGIN_ID"));
            auditParams.put("USER_NAME", userLoginDetails.optString("USER_DISPLAY_NAME"));
            if (!userLoginDetails.optBoolean("IS_VALID_USER")) {
               throw new Exception("idmf.iamapps.sso.saml.error.invalid_user_or_not_found");
            }

            Long entityId = userLoginDetails.optLong("ENTITY_ID");
            if (!IDMEntityMappedAppsHandler.isAppAssignedForEntity(userLoginDetails.optLong("LOGIN_ID"), appConfigId)) {
               throw new Exception("idmf.iamapps.sso.saml.error.app_not_assigned");
            }

            auditParams.put("ENTITY_ID", entityId);
            JSONObject samlProps = SSOSAMLHandler.getSAMLIssuerProps(request, appConfigId);
            JSONObject samlConfigProps = SSOSAMLHandler.getSamlConfigProps(appConfigId);
            String relayState = samlConfigProps.has("RELAY_STATE") && !samlConfigProps.optString("RELAY_STATE", null).equals("")
               ? samlConfigProps.optString("RELAY_STATE", null)
               : null;
            SSOSAMLHandler.setSAMLResponse(request, response, samlProps, appName, appConfigId, relayState, userLoginDetails, configIdentifier);
            request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_FORM_JSP_PATH", null)).include(request, response);
         } catch (CertificateExpiredException var25) {
            LOGGER.log(Level.SEVERE, "Exception :: " + var25.getMessage(), (Throwable)var25);
            request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.cert_expired_alert");

            try {
               auditParams.put("REMARKS", "idmf.iamapps.sso.saml.error.cert_expired_alert");
               auditParams.put("ACCESS_STATUS", false);
               request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
            } catch (Exception var24) {
               LOGGER.log(Level.SEVERE, "Exception :: " + var24.getMessage(), (Throwable)var24);
            }
         } catch (Exception var26) {
            Exception e = var26;
            LOGGER.log(Level.SEVERE, "Exception :: " + var26.getMessage(), (Throwable)var26);
            request.setAttribute("saml_error", var26.getMessage());

            try {
               auditParams.put("REMARKS", e.getMessage());
               auditParams.put("ACCESS_STATUS", false);
               request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
            } catch (Exception var23) {
               LOGGER.log(Level.SEVERE, "Exception :: " + var23.getMessage(), (Throwable)var23);
            }
         } finally {
            SSOSAMLHandler.deleteRequestData(samlReqID);
            applicationsInterface.auditApplicationAccess(request, auditParams);
            applicationsInterface.postActionOfSAMLLogin(request, response, userLoginDetails);
         }
      } catch (JSONException var28) {
         LOGGER.log(Level.SEVERE, "Exception :: " + var28.getMessage(), (Throwable)var28);
      }
   }

   private void spInitiatedSSO(HttpServletRequest request, HttpServletResponse response, String samlReqID) {
      JSONObject samlResponseFormJSPPath = new JSONObject();
      JSONObject auditParams = new JSONObject();
      JSONObject userLoginDetails = new JSONObject();

      try {
         IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();

         try {
            JSONObject samlRequestData = SSOSAMLHandler.getSAMLReqData(samlReqID);
            String samlRequest = samlRequestData.optString("SAML_RESPONSE");
            String relayState = samlRequestData.optString("RELAY_STATE");
            String appName = samlRequestData.optString("APP_NAME");
            Long appConfigId = samlRequestData.optLong("APP_CONFIG_ID");
            String configIdentifier = samlRequestData.optString("CONFIG_IDENTIFIER");
            auditParams.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
            auditParams.put("APP_CONFIG_ID", appConfigId);
            auditParams.put("IS_IDP_INITIATED", false);
            auditParams.put("ACCESS_STATUS", true);
            auditParams.put("MODULE", "idmf.iamapps.module.sso.saml");
            auditParams.put("MODULE_NAME", "SAML_SSO");
            auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(appConfigId).optString("APPLICATION_NAME"));
            samlResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
            userLoginDetails = applicationsInterface.getUserLoginDetails(request);
            auditParams.put("USER_ID", userLoginDetails.optLong("LOGIN_ID"));
            auditParams.put("USER_NAME", userLoginDetails.optString("USER_DISPLAY_NAME"));
            if (!userLoginDetails.optBoolean("IS_VALID_USER")) {
               throw new Exception("idmf.iamapps.sso.saml.error.invalid_user_or_not_found");
            }

            Long entityId = userLoginDetails.optLong("ENTITY_ID");
            if (!IDMEntityMappedAppsHandler.isAppAssignedForEntity(userLoginDetails.optLong("LOGIN_ID"), appConfigId)) {
               throw new Exception("idmf.iamapps.sso.saml.error.app_not_assigned");
            }

            auditParams.put("ENTITY_ID", entityId);
            String decodedSAMLRequest = SSOSAMLUtil.decode(samlRequest);
            JSONObject samlProps = SSOSAMLRequestHandler.parseAuthnRequest(decodedSAMLRequest, request, appConfigId);
            SSOSAMLHandler.setSAMLResponse(request, response, samlProps, appName, appConfigId, relayState, userLoginDetails, configIdentifier);
            request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_FORM_JSP_PATH", null)).include(request, response);
         } catch (CertificateExpiredException var26) {
            LOGGER.log(Level.SEVERE, "Exception :: " + var26.getMessage(), (Throwable)var26);
            request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.cert_expired_alert");

            try {
               auditParams.put("REMARKS", "idmf.iamapps.sso.saml.error.cert_expired_alert");
               auditParams.put("ACCESS_STATUS", false);
               request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
            } catch (Exception var25) {
               LOGGER.log(Level.SEVERE, "Exception :: " + var25.getMessage(), (Throwable)var25);
            }
         } catch (Exception var27) {
            Exception e = var27;
            LOGGER.log(Level.SEVERE, "Exception :: " + var27.getMessage(), (Throwable)var27);
            request.setAttribute("saml_error", var27.getMessage());

            try {
               auditParams.put("REMARKS", e.getMessage());
               auditParams.put("ACCESS_STATUS", false);
               request.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
            } catch (Exception var24) {
               LOGGER.log(Level.SEVERE, "Exception :: " + var24.getMessage(), (Throwable)var24);
            }
         } finally {
            SSOSAMLHandler.deleteRequestData(samlReqID);
            applicationsInterface.auditApplicationAccess(request, auditParams);
            applicationsInterface.postActionOfSAMLLogin(request, response, userLoginDetails);
         }
      } catch (JSONException var29) {
         LOGGER.log(Level.SEVERE, "Exception :: " + var29.getMessage(), (Throwable)var29);
      }
   }
}
