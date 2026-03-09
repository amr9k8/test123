package com.manageengine.idmf.fw.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLResponseBuilder;
import java.net.URLDecoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;
import ua_parser.Client;
import ua_parser.Parser;

public class IDMAuthenticationUtil {
   private static final Logger LOGGER = Logger.getLogger(IDMAuthenticationUtil.class.getName());

   public static String getServiceUrl() {
      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         return IDMAuthenticationAdapter.getServiceUrl();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var1);
         return null;
      }
   }

   public static boolean handleIDMAuthentication(boolean authEnable) throws Exception {
      return handleIDMAuthentication(authEnable, true);
   }

   public static boolean handleIDMAuthentication(boolean authEnable, boolean syncUsers) throws Exception {
      boolean result = false;

      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         String serviceUrl = IDMAuthenticationAdapter.getServiceUrl();
         String loginEndpoint = IDMAPIFactory.getProperty("IDM_SAML_LOGIN_ENDPOINT", "/idm-login");
         String logoutEndpoint = IDMAPIFactory.getProperty("IDM_SAML_LOGOUT_ENDPOINT", "/idm-logout");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlConfiguration", (Criteria)null);
         JSONObject samlCertificates = new JSONObject();
         if (!dataObject.containsTable("IDMFSamlConfiguration")) {
            samlCertificates.put("CERTIFICATE_PARAMS", new JSONObject().put("CERTIFICATE_EXPIRY_DATE", IDMAuthenticationAdapter.getDefaultSamlCertValidity()));
            SSOSAMLHandler.fillSAMLCertificateProps(samlCertificates);
         } else {
            Row r = dataObject.getFirstRow("IDMFSamlConfiguration");
            samlCertificates.put("SAML_RSA_CERTIFICATE", r.get("CERTIFICATE"));
            samlCertificates.put("SAML_PUBLIC_KEY", r.get("PUBLIC_KEY"));
            samlCertificates.put("SAML_PRIVATE_KEY", r.get("PRIVATE_KEY"));
         }

         String algorithm = "rsa";
         String acsUrl = IDMAuthenticationAdapter.handleIDMAuthentication(
            authEnable, serviceUrl + loginEndpoint, serviceUrl + logoutEndpoint, samlCertificates.getString("SAML_RSA_CERTIFICATE"), algorithm, syncUsers
         );
         if (acsUrl != null && !acsUrl.equals("")) {
            result = true;
            if (dataObject.containsTable("IDMFSamlConfiguration")) {
               Row r = dataObject.getFirstRow("IDMFSamlConfiguration");
               r.set("IS_ENABLED", authEnable);
               r.set("LOGIN_URL_PATH", serviceUrl + loginEndpoint);
               r.set("LOGOUT_URL_PATH", serviceUrl + logoutEndpoint);
               r.set("ACS_URL_PATH", acsUrl);
               dataObject.updateRow(r);
               CommonUtil.getPersistence(new boolean[0]).update(dataObject);
            } else {
               DataObject idmSamlDO = new WritableDataObject();
               Row r = new Row("IDMFSamlConfiguration");
               r.set("IS_ENABLED", authEnable);
               r.set("LOGIN_URL_PATH", serviceUrl + loginEndpoint);
               r.set("LOGOUT_URL_PATH", serviceUrl + logoutEndpoint);
               r.set("CERTIFICATE", samlCertificates.getString("SAML_RSA_CERTIFICATE"));
               r.set("PUBLIC_KEY", samlCertificates.getString("SAML_PUBLIC_KEY"));
               r.set("PRIVATE_KEY", samlCertificates.getString("SAML_PRIVATE_KEY"));
               r.set("ALGORITHM", algorithm);
               r.set("ACS_URL_PATH", acsUrl);
               idmSamlDO.addRow(r);
               CommonUtil.getPersistence(new boolean[0]).add(idmSamlDO);
            }
         }

         return result;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var13);
         throw var13;
      }
   }

   public static String getBaseLoginRedirectUrl() {
      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         return IDMAuthenticationAdapter.getBaseLoginRedirectUrl(null);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var1);
         return null;
      }
   }

   public static String getBaseLoginRedirectUrl(String loginName, boolean isSAMLRequest) {
      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         return IDMAuthenticationAdapter.getBaseLoginRedirectUrl(loginName, isSAMLRequest);
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var31);
         return null;
      }
   }

   public static String requestAuthorization(JSONObject authenticatorDetails) {
      try {
         JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(authenticatorDetails.getString("TAG_NAME"));
         IDMAuthentication authenticationImpl = (IDMAuthentication)Class.forName(providerDetails.getString("IMPL_CLASS")).newInstance();
         return authenticationImpl.requestAuthorization(authenticatorDetails);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
         return null;
      }
   }

   public static boolean verifyUserSession() {
      boolean result = false;

      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         result = IDMAuthenticationAdapter.isCurrentUserInSession();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var2);
      }

      return result;
   }

   public static boolean verifyIDMA(HttpServletRequest request) {
      boolean result = false;

      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         result = IDMAuthenticationAdapter.verifyIDMA(request.getParameter("loginName"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var3);
      }

      return result;
   }

   public static JSONObject getSAMLResponseAttrs(String emailId) {
      JSONObject samlResponse = new JSONObject();

      try {
         String samlResp = getSAMLResponse(emailId);
         String acsUrl = getACSUrl();
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         String relayState = IDMAuthenticationAdapter.getRelayState();
         samlResponse.put("SAML_RESPONSE", samlResp);
         samlResponse.put("ACS_URL", acsUrl);
         samlResponse.put("RELAY_STATE", relayState);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var6);
      }

      return samlResponse;
   }

   private static String getACSUrl() {
      String acsUrl = null;

      try {
         JSONObject obj = IDMAuthenticationHandler.getIDMSAMLConfiguration();
         if (obj.length() > 0) {
            acsUrl = obj.getString("ACS_URL_PATH");
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var2);
      }

      return acsUrl;
   }

   private static String getSAMLResponse(String emailId) {
      String samlResponse = null;

      try {
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         JSONObject samlAttrs = new JSONObject();
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlConfiguration", (Criteria)null);
         if (dataObject.containsTable("IDMFSamlConfiguration")) {
            Row r = dataObject.getFirstRow("IDMFSamlConfiguration");
            samlAttrs.put("SAML_RESPONSE_ISSUER", r.get("LOGIN_URL_PATH").toString());
            samlAttrs.put("AssertionConsumerServiceURL", r.get("ACS_URL_PATH").toString());
            samlAttrs.put("_ASSRTION_URL", r.get("ACS_URL_PATH").toString());
            samlAttrs.put("PUBLIC_KEY", r.get("PUBLIC_KEY").toString());
            samlAttrs.put("PRIVATE_KEY", r.get("PRIVATE_KEY").toString());
            samlAttrs.put("CERTIFICATE", r.get("CERTIFICATE").toString());
            samlAttrs.put("SHA_METHOD", r.get("ALGORITHM").toString());
            samlAttrs.put("SIGNED_SAML_RESPONSE", true);
            samlAttrs.put("CN_METHOD", "http://www.w3.org/2001/10/xml-exc-c14n#WithComments");
         }

         samlAttrs.put("EMAIL_ID", emailId);
         samlAttrs.put("SAML_RESPONSE_SESSION_NOTONORAFTER", IDMAuthenticationAdapter.getSamlSessionTimeout());
         samlResponse = SSOSAMLResponseBuilder.getSAMLResponse(samlAttrs);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var6);
      }

      return samlResponse;
   }

   public static boolean passwordAuthenticate(
      String loginName, String password, Long authenticatorId, String authenticationProvider, String ipaddress, String userAgent
   ) {
      boolean result = false;

      try {
         JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(authenticationProvider);
         IDMAuthentication authenticationImpl = (IDMAuthentication)Class.forName(providerDetails.getString("IMPL_CLASS")).newInstance();
         result = authenticationImpl.authenticate(loginName, password, authenticatorId, ipaddress, userAgent);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var9);
      }

      return result;
   }

   public static JSONObject handleAuthorization(JSONObject request) {
      JSONObject response = new JSONObject();

      try {
         String state = request.optString("state", null);
         if (state != null && (request.has("code") || request.has("error"))) {
            String id = URLDecoder.decode(state, "UTF-8");
            int delimiterIndex = id.indexOf("-");
            IDMAuthenticationAdapter authenticationApi = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
            authenticationApi.handlePersistence(id.substring(delimiterIndex + 1));
            id = id.substring(0, delimiterIndex);
            request.put("state", id);
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFDataStore", new Criteria(Column.getColumn("IDMFDataStore", "UNIQUE_ID"), id, 0));
            if (!dataObject.isEmpty()) {
               Criteria paramCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "AUTHENTICATOR_DETAILS_ID", 0);
               paramCrit = paramCrit.and(new Criteria(Column.getColumn("IDMFDataStoreParams", "DATASTORE_ID"), id, 0));
               DataObject dataStoreParamsDo = CommonUtil.getPersistence(new boolean[0]).get("IDMFDataStoreParams", paramCrit);
               if (!dataStoreParamsDo.isEmpty()) {
                  Row paramsRow = dataStoreParamsDo.getFirstRow("IDMFDataStoreParams");
                  Long authenticatorId = Long.parseLong(String.valueOf(paramsRow.get("PARAM_VALUE")));
                  JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(authenticatorId);
                  if (authenticatorDetails.optBoolean("IS_AUTHENTICATOR_ENABLED")) {
                     Row row = dataObject.getFirstRow("IDMFDataStore");
                     String dataStoreType = row.get("DATASTORE_TYPE").toString();
                     JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(dataStoreType);
                     IDMAuthentication authenticationImpl = (IDMAuthentication)Class.forName(providerDetails.getString("IMPL_CLASS")).newInstance();
                     response = authenticationImpl.handleAuthorization(request);
                  } else {
                     response.put("IS_AUTHENTICATED", false);
                     response.put("error_description", "idmf.login.exception.authenticator_not_enabled");
                  }
               }
            }
         } else if (state == null && request.has("error")) {
            response.put("IS_AUTHENTICATED", false);
         }

         if (!response.has("AUTHENTICATION_SUCCESS")) {
            response.put("AUTHENTICATION_SUCCESS", false);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var16);
      }

      return response;
   }

   public static void syncDirectoryToIDMA(long directoryId, String directoryName, String tagName, boolean isInclusion) {
      try {
         if (isInclusion) {
            IDMAuthenticationHandler.addDirectoryToIDMA(directoryId, directoryName, tagName);
         } else {
            IDMAuthenticationHandler.removeDirectoryFromIDMA(directoryId, tagName);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var6);
      }
   }

   public static void syncUserToIDMA(long userId, boolean isInclusion) throws Exception {
      try {
         Long[] userIds = new Long[]{userId};
         syncUserToIDMA(userIds, isInclusion);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var4);
         throw var4;
      }
   }

   public static void syncUserToIDMA(Long[] userIds, boolean isInclusion) throws Exception {
      try {
         IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         idmAuthenticationAdapter.syncUserToIDMA(userIds, isInclusion);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
         throw var3;
      }
   }

   public static boolean isAccountConfiguredForIDMAuthn(String loginName, Long directoryID) {
      try {
         IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         return idmAuthenticationAdapter.isAccountConfiguredForIDMAuthn(loginName, directoryID);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while checking IDMA configuration for user :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static boolean isAccountConfiguredForIDMAuthn(String loginName) {
      try {
         IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         return idmAuthenticationAdapter.isAccountConfiguredForIDMAuthn(loginName);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while checking IDMA configuration for user :: " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static void auditLoginActivity(HttpServletRequest request, JSONObject auditProperties) {
      long authenticatorId = auditProperties.getLong("AUTHENTICATOR_ID");
      boolean status = auditProperties.getBoolean("STATUS");
      String loginName = auditProperties.getString("USERNAME");
      String failureReason = auditProperties.optString("FAILURE_REASON");
      String remarks = auditProperties.optString("REMARKS");
      auditLoginActivity(authenticatorId, status, loginName, request, failureReason, remarks);
   }

   public static void auditLoginActivity(
      Long authenticatorId, boolean status, String loginName, HttpServletRequest request, String failureReason, String remark
   ) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String userAgent = request.getHeader("User-Agent");
         Parser parser = new Parser();
         Client clientInfo = parser.parse(userAgent);
         String clientBrowser = clientInfo.userAgent.family;
         String ip = request.getRemoteAddr();
         DataObject auditDO = new WritableDataObject();
         Row r = new Row("IDMFLoginAudit");
         r.set("USERNAME", loginName);
         r.set("STATUS", status);
         r.set("CLIENT_IPADDRESS", ip);
         r.set("CLIENT_BROWSER", clientBrowser);
         r.set("LOGON_TIME", System.currentTimeMillis());
         if (authenticatorId != null) {
            JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(authenticatorId);
            r.set("AUTHENTICATION_PROVIDER_ID", authenticatorDetails.opt("AUTHENTICATOR_ID"));
            r.set("AUTHENTICATOR_NAME", authenticatorDetails.opt("AUTHENTICATOR_NAME"));
         }

         if (remark != null) {
            r.set("REMARKS", rb.getString(remark));
         }

         if (failureReason != null && !status) {
            r.set("FAILURE_REASON", rb.getString(failureReason));
         }

         auditDO.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(auditDO);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var15);
      }
   }

   public static JSONObject getLoginAuditProps(long authenticatorId, boolean status, String loginName, String remarks, String errorMsg) {
      JSONObject auditProps = new JSONObject();
      auditProps.put("AUTHENTICATOR_ID", authenticatorId);
      auditProps.put("STATUS", status);
      auditProps.put("USERNAME", loginName);
      auditProps.put("REMARKS", remarks);
      auditProps.put("FAILURE_REASON", errorMsg);
      return auditProps;
   }
}
