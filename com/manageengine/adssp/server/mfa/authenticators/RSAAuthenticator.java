package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.rsa.RSAAPIConnector;
import com.manageengine.adssp.server.mfa.authenticators.rsa.RSAConnector;
import com.manageengine.adssp.server.mfa.authenticators.rsa.RSASDKConnector;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class RSAAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger out = Logger.getLogger(RSAAuthenticator.class.getName());
   public static final String CONFIG_VS_POLICY_MAPPING_TABLE = "SSPAuthConfigVsPolicies";
   public static final String RSA_CONFIG_TABLE = "SSPRSAAuthnConfiguration";
   public static final String API_ACCESS_KEY = "RESTAPI_ACCESS_KEY";
   public static final String API_ACCESS_ID = "RESTAPI_ACCESS_ID";
   public static final String IS_API_HMAC_ENABLED = "RESTAPI_IS_HMAC_ENABLED";
   public static final String RSA_SDK_CONFIG_PATH = System.getProperty("server.dir")
      + File.separator
      + "bin"
      + File.separator
      + "rsa"
      + File.separator
      + "sdk"
      + File.separator;
   public static final String RSA_SDCONF_PATH_PREFIX = RSA_SDK_CONFIG_PATH + "sdconf_";
   public static final String RSA_SDK_PROPS_PATH_PREFIX = RSA_SDK_CONFIG_PATH + "rsa_api_";
   public static final String[] SUPPORTED_RSA_USER_PREFIX_SUFFIX = new String[]{
      "%domainDNSName%", "%domainFlatName%", "%emailId%", "%%", "%userName%", "%userPrincipalName%"
   };
   public static final String[] SUPPORTED_RSA_USER_PREFIX_SUFFIX_LABEL = new String[]{
      "domain_dns_name", "domain_flat_name", "emailId", "EMPTY", "user_name", "userPrincipalName"
   };
   public static final String SUPPORTED_RSA_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String SUPPORTED_RSA_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";
   List<RSAConnector.RSAAuthnStatus> allowedPasscodeRequests = Arrays.asList(
      RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED, RSAConnector.RSAAuthnStatus.PIN_ACCEPTED, RSAConnector.RSAAuthnStatus.PIN_REJECTED
   );

   private RSAConnector getRSAConnector(Long policyId, JSONObject sessionObject, String rsaUserName) throws Exception {
      int integType = 1;
      if (sessionObject.has("RSA_AUTH_SESSION_OBJECTS")) {
         integType = sessionObject.optJSONObject("RSA_AUTH_SESSION_OBJECTS").optInt("INTEG_TYPE");
      } else {
         JSONObject rsaProps = getServerProps(policyId);
         if (rsaProps.has("INTEGRATION_TYPE")) {
            integType = rsaProps.optInt("INTEGRATION_TYPE");
         }
      }

      return (RSAConnector)(1 == integType
         ? new RSASDKConnector(policyId, sessionObject, rsaUserName)
         : new RSAAPIConnector(policyId, sessionObject, rsaUserName));
   }

   public boolean authenticate(String loginName, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Boolean closeSession = false;
      String messageType = "error";
      JSONObject authStatus = null;
      String errMsg = "";
      String errorMessage = null;
      RSAConnector rsaConnector = null;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));

      boolean e;
      try {
         authStatus = (JSONObject)session.getAttribute("RSA_AUTH_STATUS");
         if (authStatus == null || authStatus.length() == 0) {
            return false;
         }

         RSAConnector.RSAAuthnStatus status = RSAConnector.RSAAuthnStatus.ACCESS_DENIED;
         authStatus.put("PASS_CODE_POLICY", new JSONObject());
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         String passCode = ClientEncryptionHandler.getPlainText(requestObject.optString("passCode", null), false);
         if (session.getAttribute("RSA_AUTHENTICATION") == null) {
            session.setAttribute("RSA_AUTHENTICATION", new JSONObject());
         }

         JSONObject sessionObject = (JSONObject)session.getAttribute("RSA_AUTHENTICATION");
         Long policyId = enrollmentToken.getPolicyId();
         String rsaUserName = "";
         if (session.getAttribute("RSA_USER_NAME") != null) {
            rsaUserName = (String)session.getAttribute("RSA_USER_NAME");
         } else {
            String userName = getServerProps(policyId).optString("USER_NAME");
            rsaUserName = getUserName(userName, enrollmentToken.getDomainName(), loginName);
         }

         rsaConnector = this.getRSAConnector(policyId, sessionObject, rsaUserName);
         if (authStatus.has("STATUS")) {
            status = (RSAConnector.RSAAuthnStatus)authStatus.getEnum(RSAConnector.RSAAuthnStatus.class, "STATUS");
         }

         if (!RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED.equals(status)) {
            if (RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED.equals(status)) {
               status = rsaConnector.verifyNextPasscode(passCode);
               authStatus.put("STATUS", status);
               closeSession = true;
            } else {
               status = rsaConnector.verifyPasscode(passCode);
            }

            if (RSAConnector.RSAAuthnStatus.ACCESS_OK.equals(status)) {
               if (requestObject.opt("onDemandAccess") == null) {
                  closeSession = true;
                  return true;
               }

               authStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED);
            } else if (RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED.equals(status)) {
               rsaConnector.handlePinChange(authStatus);
               if (authStatus.has("statusObject")) {
                  responseObject.put("statusMessage", authStatus.optJSONObject("statusObject").optString("statusMessage"));
                  responseObject.put("status", authStatus.optJSONObject("statusObject").optString("status"));
                  authStatus.remove("statusObject");
                  return false;
               }
            } else if (RSAConnector.RSAAuthnStatus.ACCESS_DENIED.equals(status) || RSAConnector.RSAAuthnStatus.NEXT_CODE_BAD.equals(status)) {
               closeSession = true;
               messageType = "error";
               errorMessage = "adssp.mfa.domain_user.rsa.invalid_username_or_passcode";
               authStatus.put("STATUS", status);
               responseObject.put("statusMessage", errorMessage);
               responseObject.put("status", messageType);
               return false;
            }

            if (RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED.equals(status)) {
               JSONObject rsaPinData = new JSONObject();
               authStatus.put("PASS_CODE_POLICY", rsaPinData);
               authStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED);
               messageType = "success";
               errorMessage = "adssp.login.tfa.rsa_next_code_required";
               responseObject.put("statusMessage", errorMessage);
               responseObject.put("status", messageType);
               return false;
            }

            responseObject.put("statusMessage", errorMessage);
            responseObject.put("status", messageType);
            return false;
         }

         String pin = ClientEncryptionHandler.getPlainText(requestObject.optString("pin", null), false);
         status = rsaConnector.setPin(pin);
         closeSession = true;
         authStatus.put("STATUS", status);
         if (!RSAConnector.RSAAuthnStatus.PIN_ACCEPTED.equals(status)) {
            messageType = "error";
            errorMessage = "adssp.login.tfa.rsa_new_pin_not_accepted";
            responseObject.put("statusMessage", errorMessage);
            responseObject.put("status", messageType);
            return false;
         }

         if (requestObject.opt("onDemandAccess") == null) {
            messageType = "success";
            errorMessage = "adssp.login.tfa.rsa_new_pin_accepted";
            responseObject.put("statusMessage", errorMessage);
            responseObject.put("status", messageType);
            return false;
         }

         messageType = "success";
         errorMessage = "adssp.login.tfa.rsa_new_oda_pin_accepted";
         responseObject.put("statusMessage", errorMessage);
         responseObject.put("status", messageType);
         e = false;
      } catch (Exception var39) {
         if (authStatus != null) {
            try {
               authStatus.put("AUTH_STATE", 2);
            } catch (Exception var38) {
               out.log(Level.SEVERE, "RSAAuthenticator :: authenticate :: Exception", (Throwable)var38);
            }
         }

         if (!"TWO_FACTOR".equals(var39.getMessage())) {
            errMsg = var39.getMessage();
            errMsg = errMsg.contains("sdconf.rec not found") ? rb.getString("adssp.configuration.rsa.sdconf_absent_error") : errMsg;
            responseObject.put("statusMessage", errMsg);
            responseObject.put("status", messageType);
         }

         if (errorMessage != null) {
            responseObject.put("statusMessage", errorMessage);
            responseObject.put("status", messageType);
         }

         return false;
      } finally {
         if (closeSession) {
            try {
               rsaConnector.clearAuthnSession();
            } catch (Exception var37) {
               out.log(Level.SEVERE, "RSAAuthenticator :: authenticate :: Exception", (Throwable)var37);
            }
         }
      }

      return e;
   }

   public static String getUserName(String userName, String domainName, String loginName) throws Exception {
      try {
         if (CommonUtil.isADSSPDomain(domainName)) {
            userName = loginName;
         } else {
            if (userName.toLowerCase().contains("domainDNSName%".toLowerCase())) {
               String domainDNSName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
               userName = userName.replace("%domainDNSName%", domainDNSName.toLowerCase());
            }

            if (userName.toLowerCase().contains("domainFlatName%".toLowerCase())) {
               String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
               userName = userName.replace("%domainFlatName%", domainFlatName.toLowerCase());
            }

            if (userName.toLowerCase().contains("userName%".toLowerCase())) {
               userName = userName.replace("%userName%", loginName.toLowerCase());
            }

            if (userName.toLowerCase().contains("userPrincipalName%".toLowerCase()) || userName.toLowerCase().contains("emailId%".toLowerCase())) {
               Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               ArrayList<String> attrList = new ArrayList<>();
               String userPrincipalName = "";
               String eMail = "";
               attrList.add("userPrincipalName");
               attrList.add("mail");
               Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
               if (userDetails.get("userPrincipalName") != null) {
                  userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
               } else if (userName.toLowerCase().contains("userPrincipalName%".toLowerCase()) && "".equals(userPrincipalName)) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               if (userDetails.get("mail") != null) {
                  eMail = (String)((ArrayList)userDetails.get("mail")).get(0);
               } else if (userDetails.get("mail") == null && userName.toLowerCase().contains("emailId%".toLowerCase())) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               userName = userName.replace("%userPrincipalName%", userPrincipalName);
               userName = userName.replace("%emailId%", eMail);
            }

            JSONArray customfields = ReportAttributeHandler.getInstance().getFieldList();
            if (customfields.length() > 0) {
               ArrayList<String> ldapAttributes = new ArrayList<>();

               for (int i = 0; i < customfields.length(); i++) {
                  JSONObject prop = customfields.getJSONObject(i);
                  ldapAttributes.add(prop.optString("LDAP_NAME", null));
               }

               Properties propertiesx = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               Properties customAttrDetails = UserUtil.getObjValList(loginName, propertiesx, ldapAttributes);

               for (int i = 0; i < customfields.length(); i++) {
                  String customAttrValue = "";
                  JSONObject prop = customfields.getJSONObject(i);
                  if (userName.toLowerCase().contains("%" + prop.optString("LDAP_NAME").toLowerCase() + "%")) {
                     if (customAttrDetails.get(prop.optString("LDAP_NAME", null)) != null) {
                        customAttrValue = (String)((ArrayList)customAttrDetails.get(prop.optString("LDAP_NAME", null))).get(0);
                     }

                     userName = userName.replace("%" + prop.optString("LDAP_NAME", null) + "%", customAttrValue);
                  }
               }
            }

            userName = userName.replace("%\\%", "\\");
            userName = userName.replace("%@%", "@");
            userName = userName.replace("%%", "");
            if ("".equals(userName) || "\\".equals(userName) || "@".equals(userName)) {
               throw new Exception("adssp.login.tfa.duoweb_username_error");
            }
         }

         return userName;
      } catch (Exception var10) {
         out.log(Level.SEVERE, "RSAAuthenticator :: getUserName :: Exception", (Throwable)var10);
         throw new Exception("adssp.login.tfa.duoweb_username_error");
      }
   }

   public static int getUserNameInfixIndex(String value, JSONArray infixArray) {
      try {
         for (int i = 0; i < infixArray.length(); i++) {
            if (value.equals(infixArray.get(i))) {
               return i;
            }
         }
      } catch (Exception var3) {
         out.log(Level.SEVERE, "RSAAuthenticator :: getUserNameInfixIndex :: Exception", (Throwable)var3);
      }

      return 0;
   }

   public static String getUserNamePrefixSufixValue(String value, JSONArray array) {
      String result = "";

      try {
         for (int i = 0; i < array.length(); i++) {
            if (value.equals(array.getJSONObject(i).optString("SERVER_VALUE", null))) {
               result = array.getJSONObject(i).optString("CLIENT_VALUE", null);
            }
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, "RSAAuthenticator :: getUserNamePrefixSufixValue :: Exception", (Throwable)var4);
      }

      return result;
   }

   public void load(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject authStatus = (JSONObject)session.getAttribute("RSA_AUTH_STATUS");
      if (authStatus == null || authStatus.length() == 0) {
         authStatus = new JSONObject();
         authStatus.put("AUTH_STATE", 1);
         session.setAttribute("RSA_AUTH_STATUS", authStatus);
      }

      responseObject.put("RSA_AUTH_STATUS", authStatus);
   }

   public boolean remove(Long loginId) throws Exception {
      try {
         EnrollmentHandler.removeRegistered(loginId, MFAConfigurationHandler.RSA_VERIFICATION_ID);
         return true;
      } catch (Exception var3) {
         out.log(Level.SEVERE, "RSAAuthenticator :: remove :: Exception", (Throwable)var3);
         return false;
      }
   }

   public void validate(String loginName, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String status;
      String message;
      try {
         JSONObject tmpObject = new JSONObject();
         if (this.authenticate(loginName, requestObject, tmpObject)) {
            responseObject.put("IS_RSA_AUTHENTICATED", true);
            status = "success";
         } else {
            status = "failure";
            responseObject.put("MESSAGE_TYPE", tmpObject.optString("status"));
         }

         message = tmpObject.optString("statusMessage");
      } catch (Exception var7) {
         status = "error";
         message = "adssp.mfa.domain_user.rsa.error_unexpected";
         out.log(Level.SEVERE, "RSAAuthenticator :: validate :: Exception", (Throwable)var7);
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message);
   }

   public void register(Long loginId) throws Exception {
      EnrollmentHandler.register(loginId, MFAConfigurationHandler.RSA_VERIFICATION_ID, System.currentTimeMillis());
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return "TRUE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         DerivedColumn userIDColumn = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
         EnrollmentHandler.removeRegistered(userIDColumn, MFAConfigurationHandler.RSA_VERIFICATION_ID, isIN);

         for (int i = 0; i < users.length; i++) {
            if ((64L & usersEnrollmentType.optLong(users[i])) == 64L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  "ADSelfService Plus Authentication".equalsIgnoreCase(domainName)
                     ? PolicyHandler.getPolicyName(PolicyHandler.getTechnicianPolicyID())
                     : PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[i])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.RSA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         out.log(Level.INFO, "RSAAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var10) {
         Exception e = var10;

         for (int ix = 0; ix < users.length; ix++) {
            if ((64L & usersEnrollmentType.optLong(users[ix])) == 64L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  "ADSelfService Plus Authentication".equalsIgnoreCase(domainName)
                     ? PolicyHandler.getPolicyName(PolicyHandler.getTechnicianPolicyID())
                     : PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[ix])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.RSA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         throw e;
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (this.remove(enrollmentToken.getLoginId())) {
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.RSA_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.RSA_VERIFICATION_ID, 3, "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("passCode")) {
         JSONObject result = new JSONObject();
         String loginName = enrollmentToken.getLoginName();
         if (ADSSPPersUtil.getSyMParameter("RSA_AUTH_MAPPING_ATTR") != null) {
            String mappingAttr = ADSSPPersUtil.getSyMParameter("RSA_AUTH_MAPPING_ATTR");
            String domainName = enrollmentToken.getDomainName();
            Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add(mappingAttr);
            Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
            if (userDetails.get(mappingAttr) != null) {
               loginName = (String)((ArrayList)userDetails.get(mappingAttr)).get(0);
            }
         }

         this.validate(loginName, requestObject, result);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            this.register(enrollmentToken.getLoginId());
            responseObject.put("sSTATUS", "SUCCESS");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.RSA_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         this.load(requestObject, responseObject);
         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_ENROLLMENT",
            "Enroll",
            MFAConfigurationHandler.RSA_VERIFICATION_ID,
            result.optString("STATUS", "").equalsIgnoreCase("error") ? 3 : 6,
            result.optString("MESSAGE", "adssp.common.text.failure")
         );
         responseObject.put(result.optString("MESSAGE_TYPE").equalsIgnoreCase("SUCCESS") ? "sSTATUS" : "eSTATUS", result.optString("MESSAGE", null));
      } else {
         this.load(requestObject, responseObject);
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      Long captchaBitValueForRSA = MFAUtil.getDefaultCaptchaBitValues().getLong("RSA_AUTHENTICATOR");
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      JSONObject authStatus = (JSONObject)session.getAttribute("RSA_AUTH_STATUS");
      boolean isPasscode = requestObject.has("passCode")
         && (
            !authStatus.has("STATUS")
               || !((RSAConnector.RSAAuthnStatus)authStatus.getEnum(RSAConnector.RSAAuthnStatus.class, "STATUS"))
                  .equals(RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED)
         );
      boolean isPin = requestObject.has("pin")
         && ((RSAConnector.RSAAuthnStatus)authStatus.getEnum(RSAConnector.RSAAuthnStatus.class, "STATUS")).equals(RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED);
      if (!isPasscode && !isPin) {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RSA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      } else if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForRSA) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
         JSONObject result = new JSONObject();
         String loginName = enrollmentToken.getLoginName();
         if (ADSSPPersUtil.getSyMParameter("RSA_AUTH_MAPPING_ATTR") != null) {
            String mappingAttr = ADSSPPersUtil.getSyMParameter("RSA_AUTH_MAPPING_ATTR");
            String domainName = enrollmentToken.getDomainName();
            Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add(mappingAttr);
            Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
            if (userDetails.get(mappingAttr) != null) {
               loginName = (String)((ArrayList)userDetails.get(mappingAttr)).get(0);
            }
         }

         this.validate(loginName, requestObject, result);
         String statusMessage = result.optString("MESSAGE", null);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            MFAAudit.addMFAAccessAuthenticatorAudit(MFAConfigurationHandler.RSA_VERIFICATION_ID, "adssp.login.tfa.rsa_heading", 1, "adssp.common.text.success");
            MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), true, requestObject);
            throw new ADSSPException("VERIFICATION_SUCCESS");
         }

         if (result.optString("STATUS").equalsIgnoreCase("FAILURE")) {
            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            if (!statusMessage.equalsIgnoreCase("adssp.login.tfa.rsa_new_pin_accepted")
               && !statusMessage.equalsIgnoreCase("adssp.login.tfa.rsa_new_pin_required")) {
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.RSA_VERIFICATION_ID,
                  "adssp.login.tfa.rsa_heading",
                  !"adssp.login.tfa.rsa_invalid_passcode".equals(result.optString("MESSAGE"))
                        && !"adssp.mfa.domain_user.rsa.invalid_username_or_passcode".equals(result.optString("MESSAGE"))
                     ? 3
                     : (isModuleEnabled ? 2 : 6),
                  result.optString("MESSAGE")
               );
            } else {
               MFAAudit.addMFAAccessAuthenticatorAudit(MFAConfigurationHandler.RSA_VERIFICATION_ID, "adssp.login.tfa.rsa_heading", 1, statusMessage);
            }

            if ((
                  "adssp.login.tfa.rsa_invalid_passcode".equals(result.optString("MESSAGE"))
                     || "adssp.mfa.domain_user.rsa.invalid_username_or_passcode".equals(result.optString("MESSAGE"))
               )
               && isModuleEnabled) {
               JSONObject prop = MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
               if (prop.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  session.removeAttribute("RSA_AUTH_STATUS");
               }
            }

            responseObject.put(result.optString("MESSAGE_TYPE").equalsIgnoreCase("SUCCESS") ? "sSTATUS" : "eSTATUS", result.optString("MESSAGE", null));
         }
      }

      try {
         String userName = getServerProps(enrollmentToken.getPolicyId()).optString("USER_NAME");
         String rsaUserName = getUserName(userName, enrollmentToken.getDomainName(), enrollmentToken.getLoginName());
         session.setAttribute("RSA_USER_NAME", rsaUserName);
      } catch (Exception var17) {
         responseObject.put("AUTH_ERROR_MESSAGE", "adssp.login.tfa.duoweb_username_error");
         out.log(Level.SEVERE, "RSAAuthenticator :: doAuthenticate :: Exception", (Throwable)var17);
      }

      this.load(requestObject, responseObject);
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForRSA) == 0L);
   }

   public static JSONObject getServerProps(Long policyId) {
      return MFAConfigurationHandler.getServerProps(MFAConfigurationHandler.RSA_VERIFICATION_ID, policyId, "SSPRSAAuthnConfiguration");
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject rsaProps = getServerProps(policyId);
      JSONArray prefixSufixOptions = new JSONArray();

      for (int i = 0; i < SUPPORTED_RSA_USER_PREFIX_SUFFIX_LABEL.length; i++) {
         prefixSufixOptions.put(
            new JSONObject().put("CLIENT_VALUE", SUPPORTED_RSA_USER_PREFIX_SUFFIX_LABEL[i]).put("SERVER_VALUE", SUPPORTED_RSA_USER_PREFIX_SUFFIX[i])
         );
      }

      JSONArray customfields = ReportAttributeHandler.getInstance().getFieldList();

      for (int i = 0; i < customfields.length(); i++) {
         JSONObject prop = customfields.getJSONObject(i);
         prefixSufixOptions.put(
            new JSONObject().put("CLIENT_VALUE", (String)prop.get("DISPLAY_NAME")).put("SERVER_VALUE", "%" + (String)prop.get("LDAP_NAME") + "%")
         );
      }

      Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
      if ("".equals(rsaProps.optString("USER_NAME"))) {
         rsaProps.put("RSA_USER_PREFIX", new JSONArray(SUPPORTED_RSA_USER_PREFIX_SUFFIX).get(4));
         rsaProps.put(
            "RSA_USER_INFIX", isLocalUserPolicy ? new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(2) : new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(1)
         );
         rsaProps.put(
            "RSA_USER_SUFFIX",
            isLocalUserPolicy ? new JSONArray(SUPPORTED_RSA_USER_PREFIX_SUFFIX).get(3) : new JSONArray(SUPPORTED_RSA_USER_PREFIX_SUFFIX).get(0)
         );
      } else {
         String userName = rsaProps.optString("USER_NAME");
         Pattern pattern = Pattern.compile("%(.*?)%");
         Matcher match = pattern.matcher(userName);
         String preFix = match.find() ? match.group(0) : "%userName%";
         rsaProps.put("RSA_USER_PREFIX", preFix);
         preFix = getUserNamePrefixSufixValue(match.group(0), prefixSufixOptions);
         String inFix = match.find() ? match.group(0) : "%@%";
         rsaProps.put("RSA_USER_INFIX", inFix);
         inFix = new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]")
            .get(getUserNameInfixIndex(match.group(0), new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]")))
            .toString();
         String suFix = match.find() ? match.group(0) : "%domainDNSName%";
         rsaProps.put("RSA_USER_SUFFIX", suFix);
         suFix = getUserNamePrefixSufixValue(match.group(0), prefixSufixOptions);
         rsaProps.put("USER_NAME", (preFix + inFix + suFix).replaceAll("EMPTY", ""));
      }

      rsaProps.put("RSA_USER_PREFIX_SUFFIX_OPTIONS", prefixSufixOptions);
      rsaProps.put("SUPPORTED_RSA_USER_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
      rsaProps.put("SUPPORTED_RSA_USER_INFIX_LABEL", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]"));
      rsaProps.put("RESTAPI_ACCESS_KEY", "");
      rsaProps.put("RESTAPI_ACCESS_ID", "");
      Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
      Long configuredId = (Long)DBUtil.getColumnValue("SSPAuthConfigVsPolicies", "CONFIG_ID", criteria);
      Long configId;
      if (configuredId != null) {
         configId = requestObject.has("CONFIG_ID") ? requestObject.optLong("CONFIG_ID") : configuredId;
      } else {
         configId = requestObject.has("CONFIG_ID") ? requestObject.optLong("CONFIG_ID") : null;
      }

      responseObject.put("IS_RSA_API_PRESENT", RSASDKConnector.isRSASDKPresent());
      if (configId != null) {
         String sdConf = RSASDKConnector.getNameOfSdconf(configId);
         if (sdConf != null) {
            responseObject.put("RSA_FILE_NAME", sdConf);
         }
      }

      responseObject.put("RSA_PROPS", rsaProps);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      responseObject.put(
         "ENROLLED_TIME",
         EnrollmentHandler.getFormattedEnrolledTime(
            enrollmentToken.getLoginId(),
            (Locale)requestObject.get("LOCALE"),
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.RSA_VERIFICATION_ID)
         )
      );
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      boolean isRSAValuesChanged = requestObject.optBoolean("isRSAValuesChanged");
      Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;

      boolean var10;
      try {
         if (!isRSAValuesChanged) {
            if (configId != null) {
               MFAConfigurationHandler.setAuthConfigVsPolicyMapping(MFAConfigurationHandler.RSA_VERIFICATION_ID, policyId, configId);
            }

            return true;
         }

         String accountName = requestObject.getString("RSA_USER_PREFIX")
            + requestObject.getString("RSA_USER_INFIX")
            + requestObject.getString("RSA_USER_SUFFIX");
         requestObject.put("USER_NAME", accountName);
         String userPatternPrefix = requestObject.getString("RSA_USER_PREFIX");
         String userPatternSuffix = requestObject.getString("RSA_USER_SUFFIX");
         if ((userPatternPrefix.equals("%domainFlatName%") || userPatternPrefix.equals("%domainDNSName%"))
            && (userPatternSuffix.equals("%domainFlatName%") || userPatternSuffix.equals("%domainDNSName%"))) {
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.alert_invalid_user_name_pattern");
         }

         if (userPatternPrefix.equals(userPatternSuffix)) {
            throw new Exception("adssp.configuration.mfa.authenticators.rsa.alert_invalid_user_name_pattern");
         }

         if (configId != null && configId == 0L) {
            configId = null;
         }

         int integType = requestObject.optInt("INTEGRATION_TYPE");
         if (integType == 2) {
            requestObject.put("RESTAPI_ACCESS_KEY", ClientEncryptionHandler.getPlainText(requestObject.optString("RESTAPI_ACCESS_KEY", null), false));
            if (requestObject.optBoolean("RESTAPI_IS_HMAC_ENABLED")) {
               requestObject.put("RESTAPI_ACCESS_ID", ClientEncryptionHandler.getPlainText(requestObject.optString("RESTAPI_ACCESS_ID", null), false));
            }
         }

         var10 = setServerProps(policyId, configId, requestObject);
      } catch (Exception var14) {
         String message = var14.getMessage().startsWith("adssp.") ? var14.getMessage() : "adssp.nonad.pwdsync.servicenow.config_internal_error";
         responseObject.put("messageType", "error");
         responseObject.put("statusMessage", message);
         return false;
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var10;
   }

   public static boolean setServerProps(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      int integType = requestObject.optInt("INTEGRATION_TYPE");
      String rsaApiProps = "";
      String sdconfPath = "";
      Long configuredId = null;
      RSAConnector rsaConnector;
      JSONObject testParams;
      if (integType == 1) {
         rsaConnector = new RSASDKConnector();
         testParams = (JSONObject)requestObject.get("RSA_SD_CONF");
         if (configId == null) {
            Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), MFAConfigurationHandler.RSA_VERIFICATION_ID, 0));
            configuredId = (Long)DBUtil.getColumnValue("SSPAuthConfigVsPolicies", "CONFIG_ID", criteria);
            testParams.put("configId", configuredId);
         } else {
            testParams.put("configId", configId);
         }
      } else {
         rsaConnector = new RSAAPIConnector();
         testParams = new JSONObject(requestObject.toString());
      }

      rsaConnector.test(testParams);
      if (integType == 2 && configId != null) {
         rsaApiProps = RSA_SDK_PROPS_PATH_PREFIX + configId + ".properties";
         sdconfPath = RSA_SDCONF_PATH_PREFIX + configId + ".rec";
      }

      boolean isServerDetailsSet = false;

      try {
         isServerDetailsSet = MFAConfigurationHandler.setServerDetails(
            MFAConfigurationHandler.RSA_VERIFICATION_ID, policyId, configId, "SSPRSAAuthnConfiguration", requestObject
         );
         if (integType == 1) {
            File recFile = null;
            String recFileName = null;
            recFileName = testParams.optString("FILE_NAME");
            if (configuredId == null || recFileName != null && !"".equalsIgnoreCase(recFileName)) {
               recFile = (File)testParams.opt("FILE");
            } else {
               recFileName = RSA_SDCONF_PATH_PREFIX + configuredId + ".rec";
               recFile = new File(recFileName);
            }

            if (recFileName != null && !"".equalsIgnoreCase(recFileName)) {
               FileOutputStream outputStream = null;

               try {
                  Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
                  criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), MFAConfigurationHandler.RSA_VERIFICATION_ID, 0));
                  if (!DBUtil.getDataObject("SSPAuthConfigVsPolicies", criteria).isEmpty()) {
                     Long newConfiguredId = (Long)DBUtil.getColumnValue("SSPAuthConfigVsPolicies", "CONFIG_ID", criteria);
                     Properties rsaPropsFile = new Properties();
                     FileUtils.copyFile(recFile, SecurityFileUtil.getFile(RSA_SDCONF_PATH_PREFIX + newConfiguredId + ".rec", new String[]{RSA_SDK_CONFIG_PATH}));
                     String existingRsaAPIPropsInBin = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "rsa_api.properties";
                     String existingRsaAPIProps = RSA_SDK_PROPS_PATH_PREFIX + newConfiguredId + ".properties";
                     if (new File(existingRsaAPIProps).exists()) {
                        try (FileInputStream fis = new FileInputStream(existingRsaAPIProps)) {
                           rsaPropsFile.load(fis);
                        } catch (Exception var71) {
                           out.log(Level.SEVERE, "RSAAuthenticator :: setServerProps :: Exception - Loading File", (Throwable)var71);
                        }
                     } else if (new File(existingRsaAPIPropsInBin).exists()) {
                        try (FileInputStream fis = new FileInputStream(existingRsaAPIPropsInBin)) {
                           rsaPropsFile.load(fis);
                        } catch (Exception var69) {
                           out.log(Level.SEVERE, "RSAAuthenticator :: setServerProps :: Exception - Loading File", (Throwable)var69);
                        }
                     }

                     rsaPropsFile.setProperty("SDCONF_LOC", RSA_SDCONF_PATH_PREFIX + newConfiguredId + ".rec");
                     outputStream = new FileOutputStream(existingRsaAPIProps);
                     rsaPropsFile.store(outputStream, "");
                  }
               } catch (Exception var72) {
                  throw new Exception("adssp.configuration.mfa.authenticators.rsa.sdk.alert_invalid_rsa_rec_file");
               } finally {
                  outputStream.close();
               }
            }
         }

         if (integType == 2 && new File(rsaApiProps).exists()) {
            FileUtils.forceDelete(new File(sdconfPath));
            FileUtils.forceDelete(new File(rsaApiProps));
         }

         return isServerDetailsSet;
      } catch (Exception var74) {
         throw var74;
      }
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      try {
         String rsaApiProps = RSA_SDK_PROPS_PATH_PREFIX + configId + ".properties";
         String sdconfPath = RSA_SDCONF_PATH_PREFIX + configId + ".rec";
         if (new File(rsaApiProps).exists()) {
            FileUtils.forceDelete(new File(sdconfPath));
            FileUtils.forceDelete(new File(rsaApiProps));
         }

         DBUtil.delete("SSPRSAAuthnConfiguration", "CONFIG_ID", configId, 0);
         MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
      } catch (Exception var5) {
         throw var5;
      }
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      if (operation.equals("MFA")) {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         session.removeAttribute("RSA_AUTH_STATUS");
         session.removeAttribute("RSA_API_SESSION");
         session.removeAttribute("RSA_API");
         session.removeAttribute("RSA_USER_NAME");
      }
   }
}
