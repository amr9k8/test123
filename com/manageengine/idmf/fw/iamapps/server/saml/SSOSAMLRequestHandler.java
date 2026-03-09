package com.manageengine.idmf.fw.iamapps.server.saml;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.io.ByteArrayInputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import org.json.JSONObject;
import org.opensaml.DefaultBootstrap;
import org.opensaml.saml2.core.AuthnRequest;
import org.opensaml.saml2.core.RequestAbstractType;
import org.opensaml.xml.Configuration;
import org.opensaml.xml.XMLObject;
import org.opensaml.xml.io.Unmarshaller;
import org.opensaml.xml.io.UnmarshallerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class SSOSAMLRequestHandler extends SSOSAMLConstants {
   private static final Logger LOGGER = Logger.getLogger(SSOSAMLRequestHandler.class.getName());

   public static Boolean isValidToSAMLLogin(HttpServletRequest request, JSONObject samlSSOAttribs) {
      Long appConfigId = 0L;
      String samlRequest = null;

      try {
         String servletPath = request != null ? request.getServletPath() : null;
         String contextPath = request != null ? request.getContextPath() : null;
         if (servletPath != null && !servletPath.equals("")) {
            String uri = request.getRequestURI();
            String iamAppLocatePath = uri.replace(contextPath + servletPath + "/", "");
            String[] iamAppPathLocation = iamAppLocatePath.split("/");
            String iamAppName = iamAppPathLocation[0];
            String iamURLConfigId = iamAppPathLocation[1];
            LOGGER.log(Level.INFO, "SAMLSSO Login for {0} of configuration {1}", new String[]{iamAppName, iamURLConfigId});
            if (iamAppName != null && !iamAppName.equals("")) {
               iamAppName = StrUtil.queryEscape(iamAppName);
               appConfigId = SSOSAMLHandler.getAppConfigIdForSSOApp(iamURLConfigId);
               samlRequest = request.getParameter("SAMLRequest");
               if (!SSOSAMLHandler.isSSOModuleEnabledForSamlApp(iamURLConfigId)) {
                  auditAppAccess(request, appConfigId, "idmf.iamapps.sso.saml.error.sso_app_not_enabled", samlRequest);
                  request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.sso_app_not_enabled");
                  return false;
               }

               setRequestAttribs(request, samlSSOAttribs);
               String authMethod = "idpInitiatedSSO";
               if (samlRequest != null || !SSOSAMLHandler.isIDPInitiateSSO(appConfigId)) {
                  authMethod = "spInitiatedSSO";
                  if (StringUtil.isNullOrEmpty(samlRequest)) {
                     request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.unable_to_process_sso_req");
                     return false;
                  }

                  String decodedSAMLRequest = SSOSAMLUtil.decode(samlRequest);
                  if (decodedSAMLRequest.equals("")) {
                     auditAppAccess(request, appConfigId, "idmf.iamapps.sso.saml.error.sso_request_invalid", samlRequest);
                     request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.sso_request_invalid");
                     return false;
                  }
               }

               samlSSOAttribs.put("APP_NAME", iamAppName);
               samlSSOAttribs.put("APP_CONFIG_ID", appConfigId);
               samlSSOAttribs.put("CONFIG_IDENTIFIER", iamURLConfigId);
               samlSSOAttribs.put("AUTHENTICATION_METHOD", authMethod);
               samlSSOAttribs.put("SAML_SSO_LOGIN", true);
               String ssoReqID = SSOSAMLHandler.storeRequestData(samlSSOAttribs);
               samlSSOAttribs.put("SSO_REQ_ID", ssoReqID);
               samlSSOAttribs.put("SSO_MODULE", "SAML");
               return true;
            }

            LOGGER.log(Level.INFO, "SAMLSSOLogin is not enable for this provider");
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception while checking valid SAML login or not :: " + var13.getMessage(), (Throwable)var13);
      }

      auditAppAccess(request, appConfigId, "idmf.iamapps.sso.saml.error.unable_to_process_sso_req", samlRequest);
      request.setAttribute("saml_error", "idmf.iamapps.sso.saml.error.unable_to_process_sso_req");
      return false;
   }

   public static void setRequestAttribs(HttpServletRequest request, JSONObject samlSSOAttribs) {
      try {
         String[] requestParams = new String[]{"SAMLRequest", "SAML_RESPONSE", "RelayState", "RELAY_STATE"};

         for (int i = 0; i < requestParams.length; i += 2) {
            String requestKey = requestParams[i];
            String requestValue = request.getParameter(requestKey) != null ? request.getParameter(requestKey) : null;
            if (requestValue != null) {
               samlSSOAttribs.put(requestParams[i + 1], requestValue);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }
   }

   public static JSONObject parseAuthnRequest(String samlRequest, HttpServletRequest request, Long appConfigId) throws Exception {
      JSONObject issuerProps = new JSONObject();

      try {
         DefaultBootstrap.bootstrap();
         String assertionConsumerServiceUrl = null;
         String requestId = null;
         String audienceRestriction = null;
         ByteArrayInputStream is = new ByteArrayInputStream(samlRequest.getBytes());
         DocumentBuilder docBuilder = CommonUtil.getSecurityDocumentBuilder();
         Document document = docBuilder.parse(is);
         Element element = document.getDocumentElement();
         UnmarshallerFactory unmarshallerFactory = Configuration.getUnmarshallerFactory();
         Unmarshaller unmarshaller = unmarshallerFactory.getUnmarshaller(element);
         XMLObject responseXmlObj = unmarshaller.unmarshall(element);
         AuthnRequest samlRequestObject = (AuthnRequest)responseXmlObj;
         requestId = samlRequestObject.getID();
         RequestAbstractType reqAbstType = (RequestAbstractType)responseXmlObj;
         audienceRestriction = reqAbstType.getIssuer().getValue();
         if (audienceRestriction != null && !audienceRestriction.equals("")) {
            issuerProps.put("Audience", audienceRestriction);
         }

         assertionConsumerServiceUrl = SSOSAMLHandler.validateAssertionConsumerServiceURL(
            appConfigId, samlRequestObject.getAssertionConsumerServiceURL(), samlRequestObject.getAssertionConsumerServiceIndex()
         );
         request.setAttribute("SERVICE_URL", assertionConsumerServiceUrl);
         issuerProps.put("AssertionConsumerServiceURL", assertionConsumerServiceUrl);
         issuerProps.put("ID", requestId);
         LOGGER.log(Level.INFO, "Audience_restriction : {0} Consumer_service : {1}", new String[]{audienceRestriction, assertionConsumerServiceUrl});
      } catch (SecurityException var16) {
         throw new Exception(var16.getMessage());
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured while parsing AuthnRequest :: ", (Throwable)var17);
      }

      return issuerProps;
   }

   public static void auditAppAccess(HttpServletRequest request, Long appConfigId, String errMsg, String samlRequest) {
      IDMApplicationsInterface idmAppImpl = IDMAPIFactory.getIdmApplicationsImpl();
      Long userId = idmAppImpl.getCurrentUserId();
      if (appConfigId != null && appConfigId != 0L && userId != null && userId != 0L) {
         JSONObject userDetails = idmAppImpl.getUserLoginDetails(request);
         JSONObject auditParams = new JSONObject();
         auditParams.put("APP_CONFIG_ID", appConfigId);
         auditParams.put("USER_ID", userDetails.optLong("LOGIN_ID"));
         auditParams.put("USER_NAME", userDetails.optString("USERNAME"));
         auditParams.put("TIMESTAMP", System.currentTimeMillis());
         auditParams.put("ACCESS_STATUS", false);
         auditParams.put("REMARKS", errMsg);
         auditParams.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
         auditParams.put("IS_IDP_INITIATED", samlRequest == null && SSOSAMLHandler.isIDPInitiateSSO(appConfigId));
         auditParams.put("MODULE", "idmf.iamapps.module.sso.saml");
         auditParams.put("MODULE_NAME", "SAML_SSO");
         auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(appConfigId).optString("APPLICATION_NAME"));
         idmAppImpl.auditApplicationAccess(request, auditParams);
      }
   }
}
