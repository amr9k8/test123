package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants.AuthenticatorAttachment;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants.ResidentKeyRequirement;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants.SecureQRState;
import com.manageengine.adssp.server.mfa.util.FIDOUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.validator.exception.BadOriginException;
import com.webauthn4j.validator.exception.BadRpIdException;
import com.webauthn4j.validator.exception.ValidationException;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class FIDORegister {
   private static Logger logger = Logger.getLogger(FIDORegister.class.getName());

   public static Hashtable validateEnrollmentResponse(Long loginId, HttpServletRequest request) {
      String status = "error";
      String statusMsg = "adssp.common.text.unexpected_error";
      Hashtable response = new Hashtable();
      response.put("errorStatus", status);
      response.put("errorMessage", statusMsg);
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      HttpSession session = request.getSession();
      Properties enrollmentProps = (Properties)session.getAttribute("enrollmentProps");
      Long policyId = (Long)enrollmentProps.get("POLICY_ID");
      JSONObject authenticatorAttestationResponse = new JSONObject(StringUtil.decodeURIComponent(request.getParameter("FIDO_ENROLLMENT_RESPONSE")));
      JSONObject publicKeyCredentialCreationOptions = (JSONObject)session.getAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
      if (FIDOAuthenticator.isEnrollmentLimitReached(loginId, policyId)) {
         response.put("errorMessage", "adssp.domain_user.enrollment.fido.enrollment_limit_reached");
         return response;
      } else {
         if (authenticatorAttestationResponse != null) {
            try {
               if (FIDOAuthenticator.isFIDOCredentialIdExist(authenticatorAttestationResponse.getString("id"), loginId)) {
                  return response;
               }

               RegistrationData registrationData = FIDOUtil.validateEnrollmentResponse(authenticatorAttestationResponse, publicKeyCredentialCreationOptions);
               JSONObject configData = FIDOAuthenticator.getConfigurationDetails(policyId, requestObject);
               boolean isPasskeyAllowed = configData.getBoolean("IS_PASSKEY_ALLOWED");
               boolean isPasskey = registrationData.getAttestationObject().getAuthenticatorData().isFlagBE();
               if (!isPasskeyAllowed && isPasskey) {
                  response.put("errorMessage", "adssp.domain_user.enrollment.fido.error.passkey_not_allowed");
                  return response;
               }

               int configuredFIDOType = configData.getInt("FIDO_TYPES");
               int transportsBitValue = FIDOUtil.getTransportsBitValue(registrationData.getTransports());
               int currentCredentialFIDOType = isPasskey
                     || transportsBitValue != 0 && (transportsBitValue & 1) == 0 && (transportsBitValue & 2) == 0 && (transportsBitValue & 4) == 0
                  ? AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
                  : AuthenticatorAttachment.SECURITY_KEY.ordinal();
               Boolean isFIDOSecureLinkQRMode = session.getAttribute("FIDO_SECURE_QR_STATE") != null
                  && ((String)session.getAttribute("FIDO_SECURE_QR_STATE")).equalsIgnoreCase(SecureQRState.LINK_ACCESSED.getStringValue());
               if (configuredFIDOType == AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
                     && currentCredentialFIDOType == AuthenticatorAttachment.SECURITY_KEY.ordinal()
                  || configuredFIDOType == AuthenticatorAttachment.SECURITY_KEY.ordinal()
                     && currentCredentialFIDOType == AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
                  || isFIDOSecureLinkQRMode && !isPasskey && currentCredentialFIDOType != AuthenticatorAttachment.SECURITY_KEY.ordinal()) {
                  response.put("errorMessage", "adssp.domain_user.enrollment.fido.error.not_configured_type");
                  return response;
               }

               session.setAttribute("FIDO_ENROLLMENT_RESPONSE", registrationData);
               session.setAttribute("FIDO_TYPE", currentCredentialFIDOType);
               response.put("FIDO_CREDENTIAL_TYPE", currentCredentialFIDOType);
               boolean isPlatformAuth = currentCredentialFIDOType == AuthenticatorAttachment.DEVICE_PLATFORM.ordinal();
               status = "success";
               statusMsg = isPlatformAuth ? "adssp.domain_user.enrollment.fido.device_verified" : "adssp.domain_user.enrollment.fido.security_key_verified";
            } catch (ValidationException var20) {
               logger.log(Level.SEVERE, "Exception in FIDORegister.validateEnrollmentResponse() ::: " + var20.getMessage(), (Throwable)var20);
               if (var20 instanceof BadOriginException || var20 instanceof BadRpIdException) {
                  statusMsg = "adssp.domain_user.enrollment.fido.error.invalid_rp_id";
               }
            } catch (Exception var21) {
               logger.log(Level.SEVERE, "Exception in FIDORegister.validateEnrollmentResponse() ::: " + var21.getMessage(), (Throwable)var21);
            }
         }

         response.put("errorStatus", status);
         response.put("errorMessage", statusMsg);
         return response;
      }
   }

   public static Hashtable saveCredentialName(EnrollmentToken enrollmentToken, HttpServletRequest request) {
      String status = "error";
      String statusMsg = "adssp.common.text.unexpected_error";
      Hashtable response = new Hashtable();
      HttpSession session = request.getSession();
      Properties enrollmentProps = (Properties)session.getAttribute("enrollmentProps");
      Long policyId = (Long)enrollmentProps.get("POLICY_ID");
      String credentialName = request.getParameter("CREDENTIAL_NAME");
      if (credentialName != null) {
         credentialName = StringUtil.decodeURIComponent(credentialName.trim());
      }

      String clientUserAgent = request.getParameter("CLIENT_USER_AGENT");
      int FIDOType = (Integer)session.getAttribute("FIDO_TYPE");
      if (FIDOAuthenticator.isEnrollmentLimitReached(enrollmentToken.getLoginId(), policyId)) {
         statusMsg = "adssp.domain_user.enrollment.fido.enrollment_limit_reached";
      } else if (credentialName != null && credentialName.isEmpty()) {
         statusMsg = "adssp.domain_user.enrollment.fido.error.empty_credential_name";
      } else if (credentialName != null && session.getAttribute("FIDO_ENROLLMENT_RESPONSE") != null) {
         try {
            if (FIDOAuthenticator.isCredentialNameExist(null, credentialName, enrollmentToken.getLoginId())) {
               statusMsg = "adssp.domain_user.enrollment.fido.error.credential_name_exist";
            } else {
               RegistrationData registrationData = (RegistrationData)session.getAttribute("FIDO_ENROLLMENT_RESPONSE");
               JSONObject publicKeyCredentialCreationOptions = (JSONObject)session.getAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
               JSONObject requestObject = new JSONObject().put("CREDENTIAL_NAME", credentialName).put("CLIENT_USER_AGENT", clientUserAgent);
               FIDOUtil.saveEnrollment(FIDOType, registrationData, publicKeyCredentialCreationOptions, requestObject, enrollmentToken);
               session.removeAttribute("FIDO_ENROLLMENT_RESPONSE");
               session.removeAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
               session.removeAttribute("RESIDENT_KEY_OPTION");
               session.removeAttribute("FIDO_TYPE");
               boolean isPlatformAuth = FIDOType == AuthenticatorAttachment.DEVICE_PLATFORM.ordinal();
               status = "success";
               statusMsg = isPlatformAuth ? "adssp.domain_user.enrollment.fido.device_added" : "adssp.domain_user.enrollment.fido.security_key_added";
            }
         } catch (Exception var15) {
            logger.log(Level.SEVERE, "Exception in FIDORegister.saveCredentialName() ::: " + var15.getMessage(), (Throwable)var15);
         }
      }

      response.put("errorStatus", status);
      response.put("errorMessage", statusMsg);
      return response;
   }

   public static Hashtable updateCredential(EnrollmentToken enrollmentToken, HttpServletRequest request) {
      Hashtable response = new Hashtable();
      String status = "error";
      String statusMsg = "adssp.common.text.unexpected_error";
      String credentialId = request.getParameter("CREDENTIAL_ID");
      String credentialName = request.getParameter("CREDENTIAL_NAME");
      if (credentialName != null) {
         credentialName = StringUtil.decodeURIComponent(credentialName.trim());
      }

      try {
         if (credentialName != null && credentialName.trim().isEmpty()) {
            statusMsg = "adssp.domain_user.enrollment.fido.error.empty_credential_name";
         } else if (FIDOAuthenticator.isCredentialNameExist(Long.parseLong(credentialId), credentialName, enrollmentToken.getLoginId())) {
            statusMsg = "adssp.domain_user.enrollment.fido.error.credential_name_exist";
         } else if (FIDOAuthenticator.updateCredential(
            Long.parseLong(credentialId), new String[]{"CREDENTIAL_NAME"}, new JSONObject().put("CREDENTIAL_NAME", credentialName)
         )) {
            status = "success";
            statusMsg = "adssp.domain_user.enrollment.status_msg.success_update";
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in FIDORegister.updateCredential() ::: " + var8.getMessage(), (Throwable)var8);
      }

      response.put("errorStatus", status);
      response.put("errorMessage", statusMsg);
      return response;
   }

   public static Hashtable disEnrollCredential(EnrollmentToken enrollmentToken, HttpServletRequest request) {
      Hashtable response = new Hashtable();
      String status = "error";
      String statusMsg = "adssp.common.text.unexpected_error";
      String credentialId = request.getParameter("CREDENTIAL_ID");

      try {
         JSONObject responseObject = new JSONObject();
         JSONObject requestObject = new JSONObject().put("CREDENTIAL_ID", credentialId);
         if (EnrollmentHandler.isAbleToRemove(
            enrollmentToken, MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, enrollmentToken.getPolicyId(), requestObject, responseObject
         )) {
            if (FIDOAuthenticator.removeCredential(Long.parseLong(credentialId))) {
               status = "success";
               statusMsg = "adssp.domain_user.enrollment.status_msg.success_update";
            }
         } else {
            statusMsg = responseObject.getString("eSTATUS");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in FIDORegister.disEnrollCredential() ::: " + var8.getMessage(), (Throwable)var8);
      }

      response.put("errorStatus", status);
      response.put("errorMessage", statusMsg);
      return response;
   }

   public static void loadCredentialsData(EnrollmentToken enrollmentToken, HttpServletRequest request) {
      HttpSession session = request.getSession();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);

      try {
         if (session.getAttribute("FIDO_ENROLLMENT_RESPONSE") != null) {
            session.removeAttribute("FIDO_ENROLLMENT_RESPONSE");
         }

         boolean isEnrollmentLimitReached = FIDOAuthenticator.isEnrollmentLimitReached(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId());
         session.setAttribute("IS_ENROLLMENT_LIMIT_REACHED", isEnrollmentLimitReached);
         if (!isEnrollmentLimitReached) {
            JSONObject configData = FIDOAuthenticator.getConfigurationDetails(enrollmentToken.getPolicyId(), requestObject);
            JSONObject rpData = FIDOAuthenticator.getRelyingPartyData(com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request));
            configData.put("RELYING_PARTY_NAME", rpData.getString("RELYING_PARTY_NAME"));
            if (session.getAttribute("SESSION_EXPIRY_TIME") != null) {
               configData.put("CREDENTIAL_CREATION_TIMEOUT", Long.parseLong((String)session.getAttribute("SESSION_EXPIRY_TIME")) * 60000L);
            }

            JSONObject publicKeyCredentialCreationOptions = FIDOUtil.getFIDOEnrollmentParam(enrollmentToken, configData);
            session.setAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS", publicKeyCredentialCreationOptions);
            session.setAttribute("FIDO_TYPES", configData.getInt("FIDO_TYPES"));
            session.setAttribute("RESIDENT_KEY_OPTION", ResidentKeyRequirement.REQUIRED.getStringValue());
         }

         new JSONArray();
         JSONArray devicePlatformEnrolledCredentials = new JSONArray();
         JSONArray securityKeyEnrolledCredentials = new JSONArray();
         Long userEnrollmentId = FIDOAuthenticator.getUserEnrollmentId(enrollmentToken.getLoginId());
         if (userEnrollmentId == null) {
            session.setAttribute("ENROLLED_CREDENTIALS", new JSONObject());
         } else {
            Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
            JSONArray var14 = DBUtil.getTableData(
               "SSPFIDOUserEnrollmentVsCredential",
               criteria,
               Arrays.asList("CREDENTIAL_ID", "CREDENTIAL_NAME", "FIDO_TYPE", "ENROLLED_TIME"),
               new SSPPersistenceBean[0]
            );

            for (int i = 0; i < var14.length(); i++) {
               JSONObject credentialDetail = var14.getJSONObject(i);
               credentialDetail.put(
                  "ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat(credentialDetail.optLong("ENROLLED_TIME"), enrollmentToken.getLoginId(), rb.getLocale())
               );
               if (credentialDetail.getInt("FIDO_TYPE") == AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()) {
                  devicePlatformEnrolledCredentials.put(credentialDetail);
               } else {
                  securityKeyEnrolledCredentials.put(credentialDetail);
               }
            }

            session.setAttribute(
               "ENROLLED_CREDENTIALS",
               new JSONObject().put("DEVICE_PLATFORM", devicePlatformEnrolledCredentials).put("SECURITY_KEY", securityKeyEnrolledCredentials)
            );
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in FIDORegister.loadCredentialsData() ::: " + var13.getMessage(), (Throwable)var13);
      }
   }
}
