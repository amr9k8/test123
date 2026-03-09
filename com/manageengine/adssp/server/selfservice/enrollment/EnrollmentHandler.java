package com.manageengine.adssp.server.selfservice.enrollment;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.ProfileBuilder;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.ZohoOneAuthenticator;
import com.manageengine.adssp.server.mfa.util.EnrollmentSyncUpdate;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TabCustomization;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentHandler {
   private static final Logger LOGGER = Logger.getLogger(EnrollmentHandler.class.getName());
   public static Long[] authIdVsEnrollment = new Long[]{
      0L, 2L, 4L, 16L, 32L, 64L, 128L, 256L, 512L, 1024L, 2048L, 4096L, 8192L, 8L, 16384L, 32768L, 65536L, 131072L, 262144L, 524288L, 1048576L
   };

   public static EnrollmentToken computeEnrollmentToken(JSONObject requestObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      if (session.getAttribute("ENROLLMENT_CLIENT_PROPS") != null) {
         JSONObject enrollmentClientProps = (JSONObject)session.getAttribute("ENROLLMENT_CLIENT_PROPS");
         Long loginId = enrollmentClientProps.getLong("LOGIN_ID");
         Long policyId = enrollmentClientProps.getLong("POLICY_ID");
         return new EnrollmentToken(loginId, policyId, requestObject);
      } else if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         return new EnrollmentToken(loginId, policyId, requestObject);
      } else {
         throw new RedirectException("/ErrorPage.do", true);
      }
   }

   public static void doAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      final Long policyId = enrollmentToken.getPolicyId();
      final Long loginId = enrollmentToken.getLoginId();

      try {
         if (enrollmentToken == null) {
            enrollmentToken = computeEnrollmentToken(requestObject);
            session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
         }

         if (enrollmentToken.containsEnrollableAuths()) {
            Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, MFAConstants.BlockingModule.ENROLLMENT.getBitValue());
            session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
            session.setAttribute("BLOCKING_MODULE_TYPE", MFAConstants.BlockingModule.ENROLLMENT.getBitValue());
            enrollmentToken.doEnrollAction(requestObject, responseObject);
         }

         if (enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) {
            JSONObject enrollmentStatus = new JSONObject();
            enrollmentStatus.put("STATUS", "SUCCESS");
            session.setAttribute("ENROLLMENT_STATUS", enrollmentStatus);
            responseObject.put("LOAD", "ENROLLMENT_SUCCESS");
            if (enrollmentToken.isSupportEnrollmentAckNotification()) {
               sendEnrolledAcknowledgement(
                  requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "NEW_USER_ENROLLMENT"
               );
            }

            String pssOperation = (String)session.getAttribute("PSS_OPERATION");
            session.removeAttribute("BLOCKING_MODULE_TYPE");
            session.removeAttribute("IS_MODULE_BLOCKING_ENABLED");
            if (MFAUtil.hasSystemMFASession(session) && Boolean.valueOf(String.valueOf(session.getAttribute("IS_SYSTEM_MFA_ENROLLMENT")))) {
               (new Thread() {
                  @Override
                  public void run() {
                     try {
                        EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
                     } catch (Exception var2) {
                        EnrollmentHandler.LOGGER.log(Level.SEVERE, ":: Exception in the doAction : " + var2.getMessage(), (Throwable)var2);
                     }
                  }
               }).start();
            }

            Boolean isHideEnrollment = Boolean.valueOf(String.valueOf(session.getAttribute("HIDE_ENROLLMENT_TAB")))
               && enrollmentToken.isProductEnrollmentToken()
               && enrollmentToken.isEnrolled();
            if (isHideEnrollment) {
               PrivilegeAuthorizer.Handler.addOrRemovePermission(
                  (Hashtable)session.getAttribute("ADMP_AAA_DETAILS"), PrivilegeAuthorizer.PERMISSION.ENROLLMENT, false
               );
               Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
               JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
               ADSSPRoleHandler.removeFromAvailableTabs(TabCustomization.ENROLLMENT_TAB_ID, availableTabs);
               if (session.getAttribute("IS_TFA_SKIPPED_USER") != null) {
                  session.removeAttribute("IS_TFA_SKIPPED_USER");
               }
            }

            if (!StringUtil.isEmpty(enrollmentToken.getResponseAPI())) {
               if (enrollmentToken.getResponseAPI().equalsIgnoreCase("/ServletAPI/selfservice/getListViewData")) {
                  if (!isHideEnrollment) {
                     throw new RedirectException(enrollmentToken.getResponseAPI(), true);
                  }

                  if (StringUtil.isEmpty(requestObject.optJSONObject("COOKIES").optString("SAML_REQ_ID"))
                        && StringUtil.isEmpty(requestObject.optJSONObject("COOKIES").optString("OAUTH_REQUEST_ID"))
                     || responseObject.has("DUO_V4_sSTATUS")) {
                     responseObject.put("HIDE_ENROLLMENT_TAB_AFTER_SUCCESSFUL_ENROLLMENT", true);
                  }

                  responseObject.put("LOAD", "N/A");
                  throw new ADSSPException("Enrollment action is restricted for the user");
               }

               if (!enrollmentToken.getResponseAPI().equalsIgnoreCase("/SecureLinkMFAResponse.cc") && session.getAttribute("FIDO_SECURE_QR_STATE") == null) {
                  throw new RedirectException(enrollmentToken.getResponseAPI());
               }
            }
         } else if (responseObject.has("eSTATUS") && enrollmentToken.isSupportEnrollmentAckNotification()) {
            sendEnrollmentFailureAcknowledgment(
               requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "NEW_USER_ENROLLMENT"
            );
         }
      } catch (RedirectException var18) {
         throw var18;
      } catch (ADSSPException var19) {
         throw var19;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Error Occurred While : " + var20.getMessage(), (Throwable)var20);
      } finally {
         responseObject.put(
            "WELCOME_NAME", PersonalizeHandler.getUserDisplayName(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId()).optString("WELCOME_NAME")
         );
         responseObject.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
         responseObject.put("DOMAIN_NAME", enrollmentToken.getDomainName());
         responseObject.put("TOTAL_STEPS", enrollmentToken.getTotalSteps());
         responseObject.put("CURRENT_STEP", enrollmentToken.getCurrentStep());
         responseObject.put("IS_ENROLLED", !enrollmentToken.containsEnrollableAuths());
         if (session != null && session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null && (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")) {
            JSONObject userBlockedDetails = MFAUtil.getUserBlockedDetails(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId());
            if (userBlockedDetails.has("attemptsRemaining")) {
               responseObject.put("ATTEMPTS_REMAINING", userBlockedDetails.optLong("attemptsRemaining"));
            }

            responseObject.remove("IS_BLOCKING_ENABLED_ENROLLMENT");
         }

         if (session.getAttribute("PSS_PROPS") != null) {
            JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
            if (pssProps.has("SESSION_EXPIRY_TIME")) {
               responseObject.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME"));
               int expiryTime = pssProps.optInt("SESSION_EXPIRY_TIME", 5);
               session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
            }
         } else if ((
               Boolean.valueOf(String.valueOf(session.getAttribute("IS_TFA_SKIPPED_USER")))
                  || Boolean.valueOf(String.valueOf(session.getAttribute("IS_SYSTEM_MFA_ENROLLMENT")))
                  || Boolean.valueOf(String.valueOf(session.getAttribute("IS_RADIUS_MFA_ENROLLMENT")))
                  || Boolean.valueOf(String.valueOf(session.getAttribute("IS_FIDO_MACHINE_MFA_ENROLLMENT")))
            )
            && session.getAttribute("SESSION_EXPIRY_TIME") != null) {
            responseObject.put("SESSION_EXPIRY_TIME", session.getAttribute("SESSION_EXPIRY_TIME"));
            int expiryTime = Integer.parseInt((String)session.getAttribute("SESSION_EXPIRY_TIME"));
            session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
         }

         if (responseObject.has("AUTH_OPTIONS")) {
            JSONArray disabledAuthList = session.getAttribute("DISABLED_AUTH_LIST") != null
               ? (JSONArray)session.getAttribute("DISABLED_AUTH_LIST")
               : new JSONArray();
            MFAConfigurationHandler.setDisabledAuthStatus(responseObject.getJSONArray("AUTH_OPTIONS"), disabledAuthList);
         }
      }
   }

   public static void register(Long loginId, Long verificationId, DataObject dataObject) {
      try {
         Long enrolledTime = System.currentTimeMillis();
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentDetails", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentDetails", "AUTHENTICATOR_ID"), verificationId, 0));
         Row row = dataObject.getRow("SSPEnrollmentDetails", criteria);
         if (row == null) {
            row = new Row("SSPEnrollmentDetails");
            row.set("LOGIN_ID", loginId);
            row.set("AUTHENTICATOR_ID", verificationId);
            row.set("ENROLLED_TIME", enrolledTime);
            dataObject.addRow(row);
         } else {
            row.set("ENROLLED_TIME", enrolledTime);
            dataObject.updateRow(row);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in enrollmentRegister method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void register(Long loginId, Long verificationId, Long enrolledTime) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentDetails", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentDetails", "AUTHENTICATOR_ID"), verificationId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPEnrollmentDetails", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPEnrollmentDetails");
            row.set("ENROLLED_TIME", enrolledTime);
            dataObject.updateRow(row);
         } else {
            Row row = new Row("SSPEnrollmentDetails");
            row.set("LOGIN_ID", loginId);
            row.set("AUTHENTICATOR_ID", verificationId);
            row.set("ENROLLED_TIME", enrolledTime);
            dataObject.addRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in register method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void removeRegistered(Long loginId, Long verificationId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentDetails", "LOGIN_ID"), loginId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentDetails", "AUTHENTICATOR_ID"), verificationId, 0));
      CommonUtil.getPersistence().delete(criteria);
   }

   public static void removeRegistered(DerivedColumn derivedLoginId, Long verificationId, boolean isIN) throws Exception {
      int queryConstant = isIN ? 8 : 9;
      Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentDetails", "LOGIN_ID"), derivedLoginId, queryConstant);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentDetails", "AUTHENTICATOR_ID"), verificationId, 0));
      DataAccess.delete(criteria);
   }

   public static Long getEnrollmentType(Long loginId, String columnName) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPUserPropertyMap");
            return (Long)row.get(columnName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getEnrollmentType method :: " + var5.getMessage(), (Throwable)var5);
      }

      return 0L;
   }

   public static Long getEnrollmentType(Long loginId) {
      return getEnrollmentType(loginId, "ENROLLMENT_TYPE");
   }

   public static void updateEnrollmentType(Long loginId, Long enrollmentType, Boolean isEnrolled, boolean isModified) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (obj.isEmpty() && enrollmentType > 0L) {
            Row row = new Row("SSPUserPropertyMap");
            row.set("ENROLLED_TIME", System.currentTimeMillis());
            row.set("USER_LOGIN_ID", loginId);
            row.set("REGISTRATION_STATUS", 1);
            row.set("ENROLLMENT_TYPE", enrollmentType);
            row.set("IS_PARTIALLY_ENROLLED", isEnrolled != null && isEnrolled ? 0 : 1);
            obj.addRow(row);
         } else if (obj.isEmpty() && enrollmentType == 0L) {
            Row row = new Row("SSPUserPropertyMap");
            row.set("USER_LOGIN_ID", loginId);
            row.set("IS_PARTIALLY_ENROLLED", 1);
            obj.addRow(row);
         } else if (enrollmentType > 0L) {
            Row row = obj.getFirstRow("SSPUserPropertyMap");
            Long enrollmentTypeValue = (Long)row.get("ENROLLMENT_TYPE");
            row.set("REGISTRATION_STATUS", 1);
            row.set("ENROLLMENT_TYPE", enrollmentType);
            row.set("IS_PARTIALLY_ENROLLED", isEnrolled != null && isEnrolled ? 0 : 1);
            if (enrollmentTypeValue == 0L) {
               row.set("ENROLLED_TIME", System.currentTimeMillis());
            }

            if (isModified) {
               row.set("MODIFIED_TIME", System.currentTimeMillis());
            }

            obj.updateRow(row);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in updateEnrollmentType method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void updateEnrollmentType(EnrollmentToken enrollmentToken, boolean isModified) {
      try {
         Long oldEnrollmentType = getEnrollmentType(enrollmentToken.getLoginId());
         Long policyId = enrollmentToken.getPolicyId();
         List<Long> enabledAuths = enrollmentToken.getEnabledAuths();
         Set<Long> enrolledAuths = new HashSet<>(enrollmentToken.getEnrolledAuths());
         enrolledAuths.addAll(enrollmentToken.getPartiallyEnrolledAuths());

         for (long authId : enabledAuths) {
            long authEnrollmentType = authIdVsEnrollment[(int)authId];
            if (enrolledAuths.contains(authId)) {
               if ((oldEnrollmentType & authEnrollmentType) == 0L) {
                  oldEnrollmentType = oldEnrollmentType | authEnrollmentType;
               }
            } else if ((oldEnrollmentType & authEnrollmentType) != 0L) {
               oldEnrollmentType = oldEnrollmentType - authEnrollmentType;
            }
         }

         JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();
         Set<Long> configuredAuths = new HashSet<>();
         configuredAuths.addAll(enrolledAuths);
         configuredAuths.add(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         configuredAuths.add(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);

         for (long authIdx : configuredAuths) {
            Boolean isEnrolled = false;
            Boolean isSkip = enrolledAuths.contains(authIdx);
            if (isSkip) {
               isEnrolled = true;
            } else {
               JSONObject authProp = authDetails.getJSONObject(Long.toString(authIdx));
               Class c = Class.forName(authProp.optString("AUTHENTICATOR_CLASS", null));
               MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
               String enrollmentValue = authInstance.isEnrolled(
                  authIdx, enrollmentToken.getLoginId(), policyId, enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), new JSONObject()
               );
               isEnrolled = "TRUE".equalsIgnoreCase(enrollmentValue) || "PARTIAL".equalsIgnoreCase(enrollmentValue);
            }

            Long currentEnrollmentType = authIdVsEnrollment[(int)authIdx];
            if (!isSkip && isEnrolled) {
               oldEnrollmentType = oldEnrollmentType | currentEnrollmentType;
            } else if (!isEnrolled && (oldEnrollmentType & currentEnrollmentType) != 0L) {
               oldEnrollmentType = oldEnrollmentType - currentEnrollmentType;
            }
         }

         if (!enrollmentToken.isEnrollmentUpdateScheduler() && enrollmentToken.getLoginId() != null && enrollmentToken.getLoginId() != 0L) {
            updateEnrollmentType(enrollmentToken.getLoginId(), oldEnrollmentType, enrollmentToken.isEnrolled(), isModified);
         } else {
            enrollmentToken.setEnrollmentType(oldEnrollmentType);
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in updateEnrollmentType method :: " + var17.getMessage(), (Throwable)var17);
      }
   }

   public static void updateBulkEnrollmentType(JSONObject enrollmentTypeDetails, ArrayList usersList) {
      String tableName = "SSPUserPropertyMap";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "USER_LOGIN_ID"), usersList.toArray(), 8);
         DataObject obj = CommonUtil.getPersistence().get(tableName, c);

         for (int i = 0; i < usersList.size(); i++) {
            Long loginId = (Long)usersList.get(i);
            JSONObject userDetails = enrollmentTypeDetails.getJSONObject(loginId.toString());
            Long enrollmentType = userDetails.getLong("ENROLLMENT_TYPE");
            Boolean isEnrolled = userDetails.getBoolean("IS_ENROLLED");
            Long tokenGeneratedTime = userDetails.optLong("TOKEN_GENERATED_TIME");
            Row row = obj.getRow(tableName, new Criteria(Column.getColumn(tableName, "USER_LOGIN_ID"), loginId, 0));
            if (row == null && enrollmentType > 0L) {
               row = new Row(tableName);
               row.set("ENROLLED_TIME", System.currentTimeMillis());
               row.set("USER_LOGIN_ID", loginId);
               row.set("REGISTRATION_STATUS", 1);
               row.set("ENROLLMENT_TYPE", enrollmentType);
               row.set("IS_PARTIALLY_ENROLLED", isEnrolled != null && isEnrolled ? 0 : 1);
               obj.addRow(row);
            } else if (row != null
               && enrollmentType >= 0L
               && tokenGeneratedTime > (Long)row.get("ENROLLED_TIME")
               && tokenGeneratedTime > (Long)row.get("MODIFIED_TIME")) {
               Long enrollmentTypeValue = (Long)row.get("ENROLLMENT_TYPE");
               row.set("REGISTRATION_STATUS", enrollmentType != 0L ? 1 : 0);
               row.set("ENROLLMENT_TYPE", enrollmentType);
               row.set("IS_PARTIALLY_ENROLLED", isEnrolled != null && isEnrolled ? 0 : 1);
               if (enrollmentTypeValue == 0L) {
                  row.set("ENROLLED_TIME", System.currentTimeMillis());
               }

               obj.updateRow(row);
            }
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in updateBulkEnrollmentType method :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   public static void updateEnrollmentType(Long loginId, boolean isDisenroll, long authId, boolean isModified) {
      try {
         Long enrollmentType = getEnrollmentType(loginId);
         Long authEnrollmentType = authIdVsEnrollment[(int)authId];
         if (isDisenroll && (enrollmentType & authEnrollmentType) != 0L) {
            enrollmentType = enrollmentType - authEnrollmentType;
         } else if ((enrollmentType & authEnrollmentType) == 0L) {
            enrollmentType = enrollmentType | authEnrollmentType;
         }

         updateEnrollmentType(loginId, enrollmentType, null, isModified);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in updateEnrollmentType method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static boolean updateDisabledModes(Long loginId, Long tfaModes, Long winTFAModes, Long ssoMFAModes, Long owaMFAModes, Long offlineMFAModes) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPUserPropertyMap");
            row.set("DISABLED_TFA_ENROLLMENTS", tfaModes);
            row.set("DISABLED_SSO_APPS_MFA_ENROLLMENTS", ssoMFAModes);
            row.set("DISABLED_WIN_TFA_ENROLLMENTS", winTFAModes);
            row.set("DISABLED_OWA_MFA_ENROLLMENTS", owaMFAModes);
            row.set("DISABLED_OFFLINE_MFA_ENROLLMENTS", offlineMFAModes);
            obj.updateRow(row);
            CommonUtil.getPersistenceLite().update(obj);
            return true;
         } else {
            return false;
         }
      } catch (Exception var9) {
         throw var9;
      }
   }

   public static boolean updateDisabledModes(Long loginId, String columnName, Long columnValue) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPUserPropertyMap");
            row.set(columnName, columnValue);
            obj.updateRow(row);
            CommonUtil.getPersistenceLite().update(obj);
            return true;
         } else {
            return false;
         }
      } catch (Exception var6) {
         throw var6;
      }
   }

   public static void setEnrolled(Long loginId, Long policyId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         ProfileBuilder.updateEnrollStatusDO(obj, loginId, policyId);
         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in setEnrolled method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static Long getEnrolledTime(Long loginId, Long verificationId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentDetails", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentDetails", "AUTHENTICATOR_ID"), verificationId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPEnrollmentDetails", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPEnrollmentDetails");
            return (Long)row.get("ENROLLED_TIME");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getEnrolledTime method :: " + var5.getMessage(), (Throwable)var5);
      }

      return 0L;
   }

   public static String getFormattedEnrolledTime(Long loginId, Locale locale, Long enrolledTime) {
      if (locale == null) {
         locale = ResourceBundleMgr.getInstance().getBundle().getLocale();
      }

      return enrolledTime <= 0L
         ? ResourceBundleMgr.getInstance().getBundle(locale).getString("adssp.reports.enrollment.status.NA")
         : TimeZoneUtil.getTimeInCustomFormat(enrolledTime, loginId, locale);
   }

   public static boolean isAbleToRemove(EnrollmentToken enrollmentToken, Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Hashtable<String, List<Long>> enrollmentConf = MFAConfigurationHandler.getConfiguredAuthDetails(policyId);
      List<Long> enrollmentMandatoryAuths = enrollmentConf.get("MANDATORY_AUTHS");
      Hashtable<String, List<Long>> rpMfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.RESET_MODULE_ID);
      Hashtable<String, List<Long>> uaMfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID);
      List<Long> rpMfaOptional = rpMfaConf.get("ENABLED_AUTHS");
      List<Long> uaMfaOptional = uaMfaConf.get("ENABLED_AUTHS");
      JSONArray columns = new JSONArray();
      columns.put("RP_MFA_NO_OF_FACTORS")
         .put("UA_MFA_NO_OF_FACTORS")
         .put("PRODUCT_MFA_NO_OF_FACTORS")
         .put("SSO_APPS_MFA_NO_OF_FACTORS")
         .put("SYSTEM_MFA_NO_OF_FACTORS")
         .put("VPN_MFA_NO_OF_FACTORS");
      JSONObject authenticationFactors = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
      Hashtable<String, List<Long>> tfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID);
      List<Long> tfaOptional = tfaConf.get("ENABLED_AUTHS");
      boolean isAuthConfiguredTFA = tfaOptional.contains(authId);
      tfaOptional.removeAll(MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_TFA_ENROLLMENTS"));
      Hashtable<String, List<Long>> ssoMfaconf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID);
      List<Long> ssoMfaOptional = ssoMfaconf.get("ENABLED_AUTHS");
      boolean isAuthConfiguredSSOMFA = ssoMfaOptional.contains(authId);
      ssoMfaOptional.removeAll(MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_SSO_APPS_MFA_ENROLLMENTS"));
      Hashtable<String, List<Long>> winTfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
      List<Long> winTfaOptional = winTfaConf.get("ENABLED_AUTHS");
      boolean isAuthConfiguredWinTFA = winTfaOptional.contains(authId);
      winTfaOptional.removeAll(MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_WIN_TFA_ENROLLMENTS"));
      Hashtable<String, List<Long>> vpnMfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID);
      List<Long> vpnMfaOptional = vpnMfaConf.get("ENABLED_AUTHS");
      Hashtable<String, List<Long>> owaMfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.OWA_LOGIN_MODULE_ID);
      List<Long> owaMfaOptional = owaMfaConf.get("ENABLED_AUTHS");
      boolean isAuthConfiguredOwaMFA = owaMfaOptional.contains(authId);
      owaMfaOptional.removeAll(MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_OWA_MFA_ENROLLMENTS"));
      Hashtable<String, List<Long>> offlineMfaConf = MFAConfigurationHandler.getAuthDetails(policyId, MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
      List<Long> offlineMfaOptional = offlineMfaConf.get("ENABLED_AUTHS");
      boolean isAuthConfiguredOfflineMFA = offlineMfaOptional.contains(authId);
      offlineMfaOptional.removeAll(MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_OFFLINE_MFA_ENROLLMENTS"));
      int offlineMFANoOfFactor = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings"));
      int tfaEnrollCount = 0;
      int ssoMfaEnrollCount = 0;
      int rpMfaEnrollCount = 0;
      int uaMfaEnrollCount = 0;
      int winTFAEnrollCount = 0;
      int owaMFAEnrollCount = 0;
      int vpnMFAEnrollCount = 0;
      int offlineMFAEnrollCount = 0;

      for (Long tfaAuth : tfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(tfaAuth)) {
            tfaEnrollCount++;
         }
      }

      for (Long tfaAuthx : ssoMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(tfaAuthx)) {
            ssoMfaEnrollCount++;
         }
      }

      for (Long tfaAuthxx : winTfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(tfaAuthxx)) {
            winTFAEnrollCount++;
         }
      }

      for (Long tfaAuthxxx : owaMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(tfaAuthxxx)) {
            owaMFAEnrollCount++;
         }
      }

      for (Long tfaAuthxxxx : offlineMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(tfaAuthxxxx)) {
            offlineMFAEnrollCount++;
         }
      }

      for (Long mfaAuth : vpnMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(mfaAuth)) {
            vpnMFAEnrollCount++;
         }
      }

      for (Long mfaAuthx : rpMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(mfaAuthx)) {
            rpMfaEnrollCount++;
         }
      }

      for (Long mfaAuthxx : uaMfaOptional) {
         if (enrollmentToken.getEnrolledAuths().contains(mfaAuthxx)) {
            uaMfaEnrollCount++;
         }
      }

      if (authId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID) && VCMailAuthenticator.isAbleToRemove(enrollmentToken)) {
         return true;
      } else if (authId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID) && VCMobileAuthenticator.isAbleToRemove(enrollmentToken)) {
         return true;
      } else if (authId.equals(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID) && FIDOAuthenticator.isAbleToRemove(enrollmentToken, requestObject)) {
         return true;
      } else if (enrollmentMandatoryAuths.contains(authId)) {
         responseObject.put("eSTATUS", "adssp.domain_user.enrollment.authenticators.remove_forced");
         return false;
      } else if ((!tfaOptional.contains(authId) || tfaEnrollCount != authenticationFactors.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1))
         && (!ssoMfaOptional.contains(authId) || ssoMfaEnrollCount != authenticationFactors.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1))
         && (!isAuthConfiguredSSOMFA || ssoMfaEnrollCount != 0)
         && (!isAuthConfiguredTFA || tfaEnrollCount != 0)
         && (!isAuthConfiguredWinTFA || winTFAEnrollCount != 0)
         && (!isAuthConfiguredOfflineMFA || offlineMFAEnrollCount != 0)
         && (!isAuthConfiguredOwaMFA || owaMFAEnrollCount != 0)
         && (!rpMfaOptional.contains(authId) || rpMfaEnrollCount > authenticationFactors.optInt("RP_MFA_NO_OF_FACTORS", 1))
         && (!uaMfaOptional.contains(authId) || uaMfaEnrollCount > authenticationFactors.optInt("UA_MFA_NO_OF_FACTORS", 1))
         && (!winTfaOptional.contains(authId) || winTFAEnrollCount > authenticationFactors.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1))
         && (!offlineMfaOptional.contains(authId) || offlineMFAEnrollCount > offlineMFANoOfFactor)
         && (!vpnMfaOptional.contains(authId) || vpnMFAEnrollCount > authenticationFactors.optInt("VPN_MFA_NO_OF_FACTORS", 1))
         && (!owaMfaOptional.contains(authId) || owaMFAEnrollCount > authenticationFactors.optInt("OWA_MFA_NO_OF_FACTORS", 1))) {
         return true;
      } else {
         responseObject.put("eSTATUS", "adssp.domain_user.enrollment.authenticators.remove_used");
         return false;
      }
   }

   public static EnrollmentToken getEnrollmentTokenForMFAModule(Long loginId, Long policyId, JSONObject requestObject, boolean isMobile, String moduleName) throws Exception {
      JSONArray enrollmentModules = new JSONArray();
      JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, moduleName, true);
      String factorConstant = "SSPWinTFAVerificationsSettings".equalsIgnoreCase(moduleName)
         ? "SYSTEM_MFA_NO_OF_FACTORS"
         : ("SSPSSOAppsMFAVerificationsSettings".equalsIgnoreCase(moduleName) ? "SSO_APPS_MFA_NO_OF_FACTORS" : "PRODUCT_MFA_NO_OF_FACTORS");
      int noOfFactors = MFAUtil.getRequiredPCValues(policyId, new JSONArray().put(factorConstant), "SSPSecurity").optInt(factorConstant, 1);
      if (tfaAuthDetails.length() > 0) {
         enrollmentModules.put(new JSONObject().put("AUTH_DETAILS", tfaAuthDetails).put("NO_OF_FACTORS", noOfFactors).put("MODULE_TABLE", moduleName));
      }

      requestObject.put("ENROLL_MODULES", enrollmentModules);
      requestObject.put("RESPONSE_API", "SSPWinTFAVerificationsSettings".equalsIgnoreCase(moduleName) ? null : "/ServletAPI/selfservice/getListViewData");
      requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
      return new EnrollmentToken(loginId, policyId, requestObject);
   }

   public static EnrollmentToken getProductEnrollmentToken(Long loginId, Long policyId, JSONObject requestObject) throws Exception {
      Properties dNDet = ADAuthHandler.getLoginUserDetails(loginId);
      String domainName = dNDet.getProperty("LOGIN_DOMAIN_NAME");
      String loginName = dNDet.getProperty("LOGIN_NAME");
      return getProductEnrollmentToken(loginId, loginName, domainName, policyId, requestObject);
   }

   public static JSONArray getProductEnrollmentModule(Long policyId, JSONObject requestObject) throws Exception {
      JSONArray columns = new JSONArray();
      columns.put("RP_MFA_NO_OF_FACTORS")
         .put("UA_MFA_NO_OF_FACTORS")
         .put("PRODUCT_MFA_NO_OF_FACTORS")
         .put("SSO_APPS_MFA_NO_OF_FACTORS")
         .put("SYSTEM_MFA_NO_OF_FACTORS")
         .put("VPN_MFA_NO_OF_FACTORS")
         .put("OWA_MFA_NO_OF_FACTORS");
      JSONObject authenticationFactors = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
      JSONArray enrollmentModules = new JSONArray();
      Hashtable<String, List<Long>> enrollmentAuths = MFAConfigurationHandler.getConfiguredAuthDetails(policyId);
      List<Long> mandatoryAuths = enrollmentAuths.get("MANDATORY_AUTHS");
      if (mandatoryAuths.size() > 0) {
         JSONArray enrollmentAuthDetails = new JSONArray();

         for (Long authId : mandatoryAuths) {
            enrollmentAuthDetails.put(new JSONObject().put("AUTHENTICATOR_ID", authId).put("IS_ENABLED", true).put("IS_MANDATORY", true));
         }

         enrollmentModules.put(
            new JSONObject().put("NO_OF_FACTORS", mandatoryAuths.size()).put("AUTH_DETAILS", enrollmentAuthDetails).put("MODULE_ID", "SSPEnrollmentSettings")
         );
      }

      if (PolicyHandler.isEnrollAllowed(policyId)) {
         if (PolicyHandler.isRPEnabled(policyId)) {
            JSONArray rpMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "RESET_PASSWORD", "PRODUCT", true);
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", rpMfaAuthDetails)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("RP_MFA_NO_OF_FACTORS", 1))
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.RESET_MODULE_ID)
            );
         }

         if (PolicyHandler.isUAEnabled(policyId)) {
            JSONArray uaMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "UNLOCK_ACCOUNT", "PRODUCT", true);
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", uaMfaAuthDetails)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("UA_MFA_NO_OF_FACTORS", 1))
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID)
            );
         }
      }

      JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "PRODUCT", true);
      JSONArray ssoMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "SSO_APPLICATIONS", true);
      JSONArray winTFAAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
      JSONArray owaMFAAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "OWA", true);
      JSONArray vpnMfaAuthDetails = RadiusMFAHandler.getRadiusMfaConfiguration(policyId, requestObject, true, true);
      JSONArray offlineMfaAuthDetails = OfflineMFAHandler.getConfiguration(policyId, requestObject, true, true);
      LicenseManager licenseMgr = LicenseManager.getInstance();
      boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
      boolean isSSOAppsModuleLicensed = licenseMgr.getLicenseProductVersion(null) >= 6.0 ? isMFAModLicensed : licenseMgr.isModuleLicensed("CLOUD_APPS_MFA");
      if (tfaAuthDetails.length() > 0) {
         enrollmentModules.put(
            new JSONObject()
               .put("AUTH_DETAILS", tfaAuthDetails)
               .put("NO_OF_FACTORS", authenticationFactors.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1))
               .put("MODULE_ID", MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID)
         );
      }

      if (ssoMfaAuthDetails.length() > 0 && isSSOAppsModuleLicensed) {
         enrollmentModules.put(
            new JSONObject()
               .put("AUTH_DETAILS", ssoMfaAuthDetails)
               .put("NO_OF_FACTORS", authenticationFactors.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1))
               .put("MODULE_ID", MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID)
         );
      }

      if (ADSSPPersUtil.isSSLEnabled() && isMFAModLicensed) {
         if (winTFAAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA)) {
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", winTFAAuthDetails)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1))
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID)
            );
         }

         if (owaMFAAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_OWA_MFA)) {
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", owaMFAAuthDetails)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("OWA_MFA_NO_OF_FACTORS", 1))
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.OWA_LOGIN_MODULE_ID)
            );
         }

         if (vpnMfaAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_VPN_MFA)) {
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", vpnMfaAuthDetails)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("VPN_MFA_NO_OF_FACTORS", 1))
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID)
            );
         }

         if (offlineMfaAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)) {
            int offlineMFANoOfFactor = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings"));
            enrollmentModules.put(
               new JSONObject()
                  .put("AUTH_DETAILS", offlineMfaAuthDetails)
                  .put("NO_OF_FACTORS", offlineMFANoOfFactor)
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID)
            );
         }
      }

      return enrollmentModules;
   }

   public static JSONArray getUnSupportedEnrollmentMethods(Long policyId, JSONObject requestObject) throws Exception {
      JSONArray UNSUPPORTED_ENROLL_METHODS = new JSONArray();
      UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID);
      if (requestObject.optBoolean("IS_NATIVE_APP")) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);
      }

      if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 145L, 141L)) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID);
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
      }

      if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 161L, 157L)) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      }

      if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 163L, 158L) && TOTPUtil.isHardwareToken(policyId)) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      }

      if (!VCMailAuthenticator.isSecondaryMailEnrollmentAllowed(policyId)) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
      }

      if (!VCMobileAuthenticator.isSecondaryMobileEnrollmentAllowed(policyId)) {
         UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.SMS_VERIFICATION_ID);
      }

      return UNSUPPORTED_ENROLL_METHODS;
   }

   public static EnrollmentToken getProductEnrollmentToken(Long loginId, String loginName, String domainName, Long policyId, JSONObject requestObject) throws Exception {
      HttpSession session = requestObject.has("SESSION") ? (HttpSession)requestObject.get("SESSION") : null;
      if (session != null) {
         EnrollmentToken enrollmentToken = session.getAttribute("ENROLLMENT_TOKEN") != null ? (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN") : null;
         if (enrollmentToken != null && enrollmentToken.isProductEnrollmentToken() && loginId.equals(enrollmentToken.getLoginId())) {
            return enrollmentToken;
         }
      }

      if (!requestObject.has("ENROLL_MODULES")) {
         JSONArray enrollmentModules = getProductEnrollmentModule(policyId, requestObject);
         if (enrollmentModules.length() <= 0) {
            LOGGER.log(Level.INFO, "Enrollment Module is Empty for userId: " + LOGGER + " policyId: " + policyId + " domainName: " + domainName);
            return null;
         }

         requestObject.put("ENROLL_MODULES", enrollmentModules);
      }

      requestObject.put("IS_PRODUCT_ENROLLMENT_TOKEN", true);
      if (!requestObject.has("RESPONSE_API")) {
         requestObject.put("RESPONSE_API", "/ServletAPI/selfservice/getListViewData");
      }

      requestObject.put("UNSUPPORTED_ENROLL_METHODS", getUnSupportedEnrollmentMethods(policyId, requestObject));
      requestObject.put("UPDATE_ENROLLMENT_TYPE", true);
      EnrollmentToken productEnrollmentToken = new EnrollmentToken(loginId, policyId, loginName, domainName, requestObject);
      requestObject.remove("UPDATE_ENROLLMENT_TYPE");
      return productEnrollmentToken;
   }

   public static void reComputeEnrollmentToken(EnrollmentToken enrollmentToken, JSONObject requestObject) throws Exception {
      requestObject.put("ENROLL_MODULES", getProductEnrollmentModule(enrollmentToken.getPolicyId(), requestObject));
      requestObject.put("IS_PRODUCT_ENROLLMENT_TOKEN", true);
      requestObject.put("UNSUPPORTED_ENROLL_METHODS", getUnSupportedEnrollmentMethods(enrollmentToken.getPolicyId(), requestObject));
      requestObject.put("UPDATE_ENROLLMENT_TYPE", true);
      enrollmentToken.reComputeEnrollmentToken(requestObject);
      requestObject.remove("UPDATE_ENROLLMENT_TYPE");
   }

   public static boolean isMobileAuthEnabledPolicy(JSONArray array) {
      for (int i = 0; i < array.length(); i++) {
         Long authenticatorId = array.getJSONObject(i).getLong("AUTHENTICATOR_ID");
         if (authenticatorId == MFAConfigurationHandler.PN_VERIFICATION_ID
            || authenticatorId == MFAConfigurationHandler.TOTP_VERIFICATION_ID
            || authenticatorId == MFAConfigurationHandler.QR_CODE_VERIFICATION_ID
            || authenticatorId == MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID) {
            return true;
         }
      }

      return false;
   }

   public static boolean isEnrollmentEnabledForMobileAuth(Long policyId, Long loginId) {
      Boolean resetPwd = false;
      Boolean unlockPwd = false;
      boolean isTFAEnabled = false;
      boolean isSSOMFAEnabled = false;
      boolean isWinTFAEnabled = false;
      boolean isVpnMFAEnabled = false;
      boolean isOwaMFAEnabled = false;

      try {
         JSONObject permit = PolicyHandler.getUserPermissionsfromPId(policyId, loginId);
         isTFAEnabled = isMobileAuthEnabledPolicy(MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "PRODUCT", true));
         isSSOMFAEnabled = isMobileAuthEnabledPolicy(
            MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "SSO_APPLICATIONS", true)
         );
         isWinTFAEnabled = isMobileAuthEnabledPolicy(MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGON", "MACHINE", true));
         isOwaMFAEnabled = isMobileAuthEnabledPolicy(MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "OWA", true));
         isVpnMFAEnabled = isMobileAuthEnabledPolicy(RadiusMFAHandler.getRadiusMfaConfiguration(policyId, new JSONObject(), true, true));
         if (permit != null) {
            resetPwd = (Boolean)permit.get("RESET_PASSWORD");
            unlockPwd = (Boolean)permit.get("UNLOCK_ACCOUNT");
         }
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrollmentEnabledForMobileAuth method :: " + var10.getMessage(), (Throwable)var10);
      }

      return resetPwd || unlockPwd || isTFAEnabled || isSSOMFAEnabled || isWinTFAEnabled || isVpnMFAEnabled || isOwaMFAEnabled;
   }

   public static boolean isEnrollmentEnabled(Long policyId, Long loginId) {
      Boolean resetPwd = false;
      Boolean unlockPwd = false;
      boolean isTFAEnabled = false;
      boolean isSSOMFAEnabled = false;
      boolean isWinTFAEnabled = false;
      boolean isVpnMFAEnabled = false;
      boolean isOwaMFAEnabled = false;
      boolean isOfflineMFAEnabled = false;

      try {
         isTFAEnabled = MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "PRODUCT", true).length() > 0;
         isSSOMFAEnabled = MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "SSO_APPLICATIONS", true).length() > 0;
         isWinTFAEnabled = MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGON", "MACHINE", true).length() > 0;
         isOwaMFAEnabled = MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "LOGIN", "OWA", true).length() > 0;
         isVpnMFAEnabled = RadiusMFAHandler.getRadiusMfaConfiguration(policyId, new JSONObject(), true, true).length() > 0;
         isOfflineMFAEnabled = OfflineMFAHandler.getConfiguration(policyId, new JSONObject(), true, true).length() > 0;
         if (!policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
            JSONObject permit = PolicyHandler.getPolicyConfigProps(policyId);
            if (permit != null) {
               resetPwd = (Boolean)permit.get("RESET_PASSWORD");
               unlockPwd = (Boolean)permit.get("UNLOCK_ACCOUNT");
            }
         }
      } catch (JSONException var11) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrollmentEnabled method :: " + var11.getMessage(), (Throwable)var11);
      }

      return resetPwd || unlockPwd || isTFAEnabled || isSSOMFAEnabled || isWinTFAEnabled || isVpnMFAEnabled || isOwaMFAEnabled || isOfflineMFAEnabled;
   }

   public static boolean isEnrolled(String sAMAccountName, String domainName) {
      Long loginId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), sAMAccountName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", crit);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("AaaLogin");
            if (row != null) {
               loginId = (Long)row.get("LOGIN_ID");
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrolled method :: " + var6.getMessage(), (Throwable)var6);
      }

      return isEnrolled(loginId, new JSONObject());
   }

   public static boolean isEnrolled(Long loginId, JSONObject requestObject) {
      boolean isEnrolled = false;

      try {
         Long policyId = null;
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         new JSONObject();
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            if (requestObject != null) {
               HttpSession session = (HttpSession)requestObject.opt("SESSION");
               policyId = (Long)session.getAttribute("POLICY_ID");
            }

            if (policyId == null) {
               JSONObject policyObj = PolicyHandler.checkPermission(domainName, logonName);
               policyId = (Long)policyObj.get("policyId");
            }

            isEnrolled = getProductEnrollmentToken(loginId, policyId, requestObject).isEnrolled();
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrollmentEnabledForMobileAuth method :: " + var9.getMessage(), (Throwable)var9);
      }

      return isEnrolled;
   }

   public static void keyPairValueData(JSONObject request, Hashtable keyPairValue, Long policyId, String action, JSONObject result) throws Exception {
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
      keyPairValue.put("hostName", result.get("host"));
      keyPairValue.put("ipAddress", result.get("ip"));
      keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
      if (request.optBoolean("IS_NATIVE_APP") && request.has("DEVICE_ID")) {
         keyPairValue.put("EXEMPTED_DEVICE", request.optString("DEVICE_ID"));
      }
   }

   public static void sendEnrollmentFailureAcknowledgment(JSONObject request, Long policyId, String domainName, String logonName, String action) throws Exception {
      ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
      Hashtable keyPairValue = new Hashtable();
      String ipAddress = request.optString("IP_ADDRESS");
      JSONObject result = CommonUtil.getHostDetails(request, ipAddress);
      keyPairValueData(request, keyPairValue, policyId, action, result);
      List<Long> authListFailure = getAuthIdFailure(request);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String authenticatorName = constructAuthDisplayName(getLocalizedAuthenticatorNames(authListFailure, policyId, rb));
      keyPairValue.put("authenticatorName", authenticatorName);
      if (action.equals("NEW_USER_ENROLLMENT")) {
         keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.new_user_fail_enrollment"));
      } else if (action.equals("ENROLLMENT_MODIFICATION")) {
         keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.enrollment_fail_modification"));
      } else if (action.equals("DISENROLLMENT")) {
         keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.dis_fail_enrollment"));
      }

      keyPairValue.put("actionPhrase", keyPairValue.get("EnrollmentAction"));
      keyPairValue.put("action", adminRb.getString("adssp.common.text.mfa_enrollment"));
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
      PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, keyPairValue, "ENROLLMENT", false);
   }

   public static void sendEnrolledAcknowledgement(JSONObject request, Long policyId, String domainName, String logonName, String action) {
      try {
         ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
         Hashtable keyPairValue = new Hashtable();
         String ipAddress = request.optString("IP_ADDRESS");
         JSONObject result = CommonUtil.getHostDetails(request, ipAddress);
         keyPairValueData(request, keyPairValue, policyId, action, result);
         List<Long> authList = getAuthId(request);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String authenticatorName = constructAuthDisplayName(getLocalizedAuthenticatorNames(authList, policyId, rb));
         keyPairValue.put("authenticatorName", authenticatorName);
         if (action.equals("NEW_USER_ENROLLMENT")) {
            keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.new_user_enrollment"));
         } else if (action.equals("ENROLLMENT_MODIFICATION")) {
            keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.enrollment_modification"));
         } else if (action.equals("DISENROLLMENT")) {
            keyPairValue.put("EnrollmentAction", adminRb.getString("adssp.admin.policies.adv_policy_config.dis_enrollment"));
         }

         ArrayList nIds = new ArrayList();
         if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "ENROLLMENT_MAIL_NOTIFICATION_TYPES", action)) {
            nIds.add(13L);
         }

         if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "ENROLLMENT_SMS_NOTIFICATION_TYPES", action)) {
            nIds.add(14L);
         }

         if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "ENROLLMENT_PUSH_NOTIFICATION_TYPES", action)) {
            nIds.add(19L);
         }

         if (!nIds.isEmpty()) {
            PolicyNotifications.sendNotification(domainName, logonName, policyId, nIds, keyPairValue);
         }

         JSONObject jsonLog = AuditAPI.getInstance()
            .setAuditProps(
               logonName,
               domainName,
               System.currentTimeMillis(),
               "adssp.admin.policies.policy_config.apc_enrollment",
               result.optString("ip"),
               result.optString("host"),
               "",
               "adssp.common.text.success"
            );
         LOGGER.log(Level.INFO, "calling logForwarder : " + jsonLog.toString());
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
         keyPairValue.put("actionPhrase", keyPairValue.get("EnrollmentAction"));
         keyPairValue.put("action", adminRb.getString("adssp.common.text.mfa_enrollment"));
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
         PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, keyPairValue, "ENROLLMENT", true);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrollmentEnabledForMobileAuth method :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   private static List<Long> getAuthId(JSONObject request) throws Exception {
      HttpSession session = (HttpSession)request.get("SESSION");
      List<Long> authList = (List<Long>)session.getAttribute("authList");
      session.removeAttribute("authList");
      return authList;
   }

   private static List<Long> getAuthIdFailure(JSONObject request) throws Exception {
      HttpSession session = (HttpSession)request.get("SESSION");
      List<Long> authList = (List<Long>)session.getAttribute("authListFailure");
      session.removeAttribute("authListFailure");
      return authList;
   }

   public static List<Long> getAuthsByDefaultPriority(List<Long> authsToBeSorted) {
      try {
         List<Long> sortedAuthList = new ArrayList<>();
         Long[] sortedAuths = new Long[20];
         JSONObject authenticatorDetails = MFAConfigurationHandler.getAuthenticatorDetails();

         for (Long authId : authsToBeSorted) {
            JSONObject authDetails = authenticatorDetails.optJSONObject(authId.toString());
            long priority = authDetails.optLong("PRIORITY");
            sortedAuths[(int)priority - 1] = authId;
         }

         for (Long sortedAuth : sortedAuths) {
            if (sortedAuth != null) {
               sortedAuthList.add(sortedAuth);
            }
         }

         return sortedAuthList;
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception while sorting auths. So, returning parameter itself");
         return authsToBeSorted;
      }
   }

   public static List<String> getAuthenticatorDisplayNames(List<Long> authList, Long policyId) {
      List authenticatorNames = new ArrayList();
      JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();

      for (int i = 0; i < authList.size(); i++) {
         Long authId = authList.get(i);
         String authName = authId != MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID
            ? authDetails.getJSONObject(Long.toString(authId)).optString("AUTHENTICATOR_DISPLAY_NAME", "")
            : "idm.mfa.backup.backup_verification_codes";
         if (authId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
            authName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
               .optString("AUTHENTICATOR_NAME", null);
            authName = StringEscapeUtils.escapeHtml4(authName);
         }

         authenticatorNames.add(authName);
      }

      return authenticatorNames;
   }

   public static List<String> getLocalizedAuthenticatorNames(List<Long> authList, Long policyId, ADSSPResourceBundle rb) {
      return getLocalizedAuthenticatorNames(getAuthenticatorDisplayNames(authList, policyId), rb);
   }

   public static List<String> getLocalizedAuthenticatorNames(List<String> authNames, ADSSPResourceBundle rb) {
      List<String> translatedAuthNames = new ArrayList<>();

      for (String name : authNames) {
         translatedAuthNames.add(rb.getString(name));
      }

      return translatedAuthNames;
   }

   public static String constructAuthDisplayName(List authDisplayNames) {
      return String.join(",", authDisplayNames);
   }

   public static boolean getForceEnrollStatus(Long loginId, HttpServletRequest request) {
      try {
         HttpSession session = request.getSession();
         Properties domainDetails = com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String userDN = (String)session.getAttribute("USER_DN");
         ArrayList userGroups = (ArrayList)session.getAttribute("userGroups");
         if (userDN != null && userGroups != null) {
            Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
            if ((Boolean)policyHash.get("status")) {
               Long policyId = (Long)policyHash.get("policyId");
               boolean isPSSPurchased = LicenseUtil.isPSSModulePurchased();
               JSONObject enrollmentConfig = MFAAdvancedConfigHandler.getModuleFlagValues((Long)request.getSession().getAttribute("POLICY_ID"), "ENROLLMENT");
               boolean isForceEnrollmentEnabled = enrollmentConfig.optString("FORCE_ENROLLMENT").equalsIgnoreCase("1");
               if (isEnrollmentEnabled(policyId, loginId) && isForceEnrollmentEnabled && !isEnrolled(loginId, request).equals("true") && isPSSPurchased) {
                  return true;
               }
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getForceEnrollStatus method :: " + var12.getMessage(), (Throwable)var12);
      }

      return false;
   }

   public static void updateOneAuthEnrollmentStatus(HttpServletRequest request, String uniqueToken, Long loginId, Long bitVal) {
      String oneAuthUniqueToken = uniqueToken;

      try {
         String deviceId = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
         String deviceName = request.getParameter("DEVICE_NAME");
         Criteria criteria = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0);
         criteria = criteria.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", criteria);
         Long currentTime = System.currentTimeMillis();
         if (dataObject.isEmpty()) {
            Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(deviceId);
            MobileOneAuthHandler.removeOldEnrollment(deviceId);
            MobileOneAuthHandler.removeOneAuthEnrollment(loginId, enrolledValues);
            dataObject = CommonUtil.getPersistence().constructDataObject();
            oneAuthUniqueToken = MobileOneAuthHandler.getUniqueToken();
            Row row = new Row("SSPMobileOneAuthEnrollment");
            row.set("USER_LOGIN_ID", loginId);
            row.set("UNIQUE_TOKEN", oneAuthUniqueToken);
            row.set("ENROLLED_MODES", bitVal);
            row.set("DEVICE_ID", deviceId);
            row.set("DEVICE_NAME", deviceName);
            row.set("ENROLLED_TIME", currentTime);
            dataObject.addRow(row);
            CommonUtil.getPersistence().add(dataObject);
            request.setAttribute("IS_NEW_ONE_AUTH_UNIQUE_TOKEN_GENERATED", true);
         } else {
            Iterator iterator = dataObject.getRows("SSPMobileOneAuthEnrollment");
            Long enrolledTime = 0L;
            if (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               enrolledTime = (Long)row.get("ENROLLED_TIME");
            }

            Row row = new Row("SSPMobileOneAuthEnrollment");
            row.set("USER_LOGIN_ID", loginId);
            row.set("UNIQUE_TOKEN", oneAuthUniqueToken);
            row.set("DEVICE_ID", deviceId);
            row.set("DEVICE_NAME", deviceName);
            row.set("ENROLLED_MODES", bitVal);
            row.set("ENROLLED_TIME", enrolledTime);
            row.set("MODIFIED_TIME", currentTime);
            dataObject.updateRow(row);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in updateOneAuthEnrollmentStatus method :: " + var13.getMessage(), (Throwable)var13);
      }

      request.setAttribute("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
   }

   public static Hashtable getEnrollmentMethodsStatus(Long loginId, HttpServletRequest request) {
      Hashtable hash = new Hashtable();
      String isEnrolled = "false";
      ArrayList yetToEnrollList = new ArrayList();
      ArrayList EnrolledList = new ArrayList();

      try {
         Properties domainDetails = com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler.getLoginUserDetails(loginId);
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkPermission(domainName, logonName);
            Long policyId = (Long)policyHash.get("policyId");
            Hashtable vcParams = new Hashtable();
            vcParams.put("LOGIN_ID", loginId);
            vcParams.put("POLICY_ID", policyId);
            vcParams.put("LOGON_NAME", logonName);
            vcParams.put("DOMAIN_NAME", domainName);
            verifyVCRegistration(vcParams);
            JSONObject regData = getEnrollmentData(logonName, domainName, loginId, policyId, request);
            isEnrolled = (String)regData.get("isEnrolled");
            boolean isVCReg = (Boolean)regData.get("isVCReg") && (Boolean)vcParams.get("IS_VCREGISTERED");
            boolean[] regIds = new boolean[]{
               (Boolean)regData.get("isSQAReg"),
               isVCReg,
               (Boolean)regData.get("isAuthReg"),
               (Boolean)regData.get("isDuoReg"),
               (Boolean)regData.get("isRSAReg"),
               (Boolean)regData.get("isRadiusReg"),
               (Boolean)regData.get("isPushReg"),
               (Boolean)regData.get("isFingerprintReg"),
               (Boolean)regData.get("isQRReg"),
               (Boolean)regData.get("isTotpReg"),
               (Boolean)regData.get("isSAMLIDPAuthReg"),
               (Boolean)regData.get("isADQuestionsReg")
            };
            boolean isIdentityForced = (Boolean)regData.get("isIdentityForced");
            ArrayList verifyIds = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request, false);
            Long[] allIDs = new Long[]{
               IdentityVerifyHandler.SQA_VERIFICATION_ID,
               IdentityVerifyHandler.CODE_VERIFICATION_ID,
               IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID,
               IdentityVerifyHandler.DUO_VERIFICATION_ID,
               IdentityVerifyHandler.RSA_VERIFICATION_ID,
               IdentityVerifyHandler.RADIUS_VERIFICATION_ID,
               IdentityVerifyHandler.PN_VERIFICATION_ID,
               IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID,
               IdentityVerifyHandler.QR_CODE_VERIFICATION_ID,
               IdentityVerifyHandler.TOTP_VERIFICATION_ID,
               IdentityVerifyHandler.SAML_IDP_VERIFICATION_ID,
               IdentityVerifyHandler.AD_SQA_VERIFICATION_ID
            };
            String[] enrollmentMethods = new String[]{
               "adssp.reports.enrolled_rep.sqa",
               "adssp.domainuser.selfservice.linkaccounts.verification_code",
               "adssp.domain_user.enrollment.auth.heading",
               "adssp.admin.policies.identity_verify.authenticator_duo",
               "adssp.login.tfa.rsa_heading",
               "adssp.login.tfa.radius_heading",
               "adssp.enrollment.push_notification_auth.heading",
               "adssp.enrollment.finger_print_auth.heading",
               "adssp.enrollment.qr_code_auth.heading",
               "adssp.enrollment.totp_auth.heading",
               "adssp.enrollment.saml_idp_auth.heading",
               "adssp.enrollment.AD_questions"
            };
            if (isEnrolled.equals("true") && isIdentityForced) {
               for (int i = 0; i < regIds.length; i++) {
                  if (regIds[i]) {
                     EnrolledList.add(enrollmentMethods[i]);
                  } else if (verifyIds.contains(allIDs[i])) {
                     yetToEnrollList.add(enrollmentMethods[i]);
                  }
               }
            }
         }

         hash.put("ENROLLED", EnrolledList);
         hash.put("YET_TO_ENROLL", yetToEnrollList);
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in getEnrollmentMethodsStatus method :: " + var20.getMessage(), (Throwable)var20);
      }

      return hash;
   }

   public static JSONObject getEnrollmentData(String logonName, String domainName, Long loginId, Long policyId, HttpServletRequest request) {
      ArrayList mandatoryIds = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request, false);
      boolean isIdentityForced = mandatoryIds.size() != 0;
      return getEnrollmentData(logonName, domainName, loginId, policyId, isIdentityForced, request);
   }

   public static JSONObject getEnrollmentData(
      String logonName, String domainName, Long loginId, Long policyId, boolean isIdentityForced, HttpServletRequest request
   ) {
      String isEnrolled = "";
      JSONObject regData = new JSONObject();

      try {
         JSONObject json = IdentityVerifyHandler.getMFAModuleFlagValues(policyId);
         JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
         boolean isVCReg = json.optString("VERIFICATION_CODE", null).equals("1");
         boolean isSQAReg = json.optString("SECURITY_QA_AUTH", null).equals("1") && isUserQExist(loginId);
         boolean isAuthReg = json.optString("ENABLE_MOBILE_AUTH", null).equals("1") && isMobAuthRegistered(loginId);
         boolean isYKAuthReg = json.optString("YK_AUTH", null).equals("1") && isYKAuthRegistered(loginId);
         boolean isZohoOneAuthReg = json.getString("ZOHO_ONE_AUTH").equals("1") && isZohoOneAuthRegistered(loginId, policyId, domainName, logonName);
         boolean isCustomTOTPAuthReg = json.getString("CUSTOM_TOTP_AUTH").equals("1") && isCustomTOTPRegistered(loginId, policyId, domainName, logonName);
         boolean isMSReg = json.optString("MS_AUTH", null).equals("1") && isMSAuthRegistered(loginId);
         boolean isDuoReg = json.optString("DUO_WEB", null).equals("1") && isDuoEnrollmentRegistered(loginId);
         boolean isRSAReg = json.optString("RSA", null).equals("1");
         boolean isRadiusReg = json.optString("RADIUS", null).equals("1");
         boolean isPushAuthReg = json.optString("PUSH_NOTIFICATION_AUTH", null).equals("1")
            && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true");
         boolean isFPAuthReg = json.optString("FINGER_PRINT_AUTH", null).equals("1") && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true");
         boolean isQRAuthReg = json.optString("QR_CODE_AUTH", null).equals("1") && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true");
         boolean isTotpAuthReg = json.optString("TOTP_AUTH", null).equals("1") && mobileAppAuth.optString("TOTP_AUTH", null).equals("true");
         boolean isSAMLIDPAuthReg = json.optString("SAML_IDP_AUTH", null).equals("1");
         boolean isADQuestionsReg = json.optString("AD_SECURITY_QUESTION", null).equals("1") && isADMFAAnswersExist(domainName, logonName, policyId);
         Criteria crit = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPUserPropertyMap", crit);
            Integer regStatus = (Integer)r.get("REGISTRATION_STATUS");
            if (regStatus.equals(1)) {
               isEnrolled = "true";
            }
         } else {
            isEnrolled = !isSQAReg
                  && !isAuthReg
                  && !isYKAuthReg
                  && !isZohoOneAuthReg
                  && !isCustomTOTPAuthReg
                  && !isMSReg
                  && !isVCReg
                  && !isRSAReg
                  && !isDuoReg
                  && !isRadiusReg
                  && !isPushAuthReg
                  && !isFPAuthReg
                  && !isQRAuthReg
                  && !isTotpAuthReg
                  && !isSAMLIDPAuthReg
                  && !isADQuestionsReg
               ? "false"
               : "true";
         }

         regData.put("isEnrolled", isEnrolled);
         regData.put("isVCReg", isVCReg);
         regData.put("isSQAReg", isSQAReg);
         regData.put("isAuthReg", isAuthReg);
         regData.put("isYKAuthReg", isYKAuthReg);
         regData.put("isMSReg", isMSReg);
         regData.put("isDuoReg", isDuoReg);
         regData.put("isRSAReg", isRSAReg);
         regData.put("isRadiusReg", isRadiusReg);
         regData.put("isPushReg", isPushAuthReg);
         regData.put("isCustomTOTPAuthReg", isCustomTOTPAuthReg);
         regData.put("isFingerprintReg", isFPAuthReg);
         regData.put("isQRReg", isQRAuthReg);
         regData.put("isTotpReg", isTotpAuthReg);
         regData.put("isSAMLIDPAuthReg", isSAMLIDPAuthReg);
         regData.put("isIdentityForced", isIdentityForced);
         regData.put("isADQuestionsReg", isADQuestionsReg);
         regData.put("isZohoOneAuthReg", isZohoOneAuthReg);
      } catch (Exception var30) {
         LOGGER.log(Level.SEVERE, "Exception in getEnrollmentData method :: " + var30.getMessage(), (Throwable)var30);
      }

      return regData;
   }

   public static void setAuthList(HttpSession session, Long authId) {
      List<Long> authList = (List<Long>)session.getAttribute("authList");
      if (authList == null) {
         authList = new ArrayList<>();
      }

      if (!authList.contains(authId)) {
         authList.add(authId);
      }

      session.setAttribute("authList", authList);
   }

   public static void setAuthListFailure(HttpSession session, Long authId) {
      List<Long> authListFailure = (List<Long>)session.getAttribute("authListFailure");
      if (authListFailure == null) {
         authListFailure = new ArrayList<>();
      }

      if (!authListFailure.contains(authId)) {
         authListFailure.add(authId);
      }

      session.setAttribute("authListFailure", authListFailure);
   }

   public static boolean setEnrolledforDuo(Long loginId, boolean shouldOverwriteEnrollment) {
      try {
         Long time = System.currentTimeMillis();
         Criteria c = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPDuoAuthenticator", c);
         Row row = obj.getRow("SSPDuoAuthenticator", c);
         if (row == null) {
            row = new Row("SSPDuoAuthenticator");
            row.set("ENROLLED_TIME", time);
            row.set("USER_LOGIN_ID", loginId);
            obj.addRow(row);
            CommonUtil.getPersistenceLite().update(obj);
            return true;
         }

         if (shouldOverwriteEnrollment) {
            row.set("MODIFIED_TIME", time);
            obj.updateRow(row);
            CommonUtil.getPersistenceLite().update(obj);
            return true;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in setEnrolledforDuo method :: " + var6.getMessage(), (Throwable)var6);
      }

      return false;
   }

   public static boolean isRegistered(HttpServletRequest request, Long loginId, Long identityId, Long policyId, String domainName, String logonName) {
      HttpSession session = request.getSession();
      if (identityId.equals(IdentityVerifyHandler.SQA_VERIFICATION_ID)) {
         return isUserQExist(loginId);
      } else if (identityId.equals(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
         return isVCRegistered(loginId, policyId, logonName, domainName);
      } else if (identityId.equals(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID)) {
         return isMobAuthRegistered(loginId);
      } else if (identityId.equals(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID)) {
         return isYKAuthRegistered(loginId);
      } else if (identityId.equals(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID)) {
         return isMSAuthRegistered(loginId);
      } else if (identityId.equals(IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
         return isCustomTOTPRegistered(loginId, policyId, domainName, logonName);
      } else if (identityId.equals(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
         return isZohoOneAuthRegistered(loginId, policyId, domainName, logonName);
      } else if (identityId.equals(IdentityVerifyHandler.DUO_VERIFICATION_ID)) {
         return isDuoEnrollmentRegistered(loginId);
      } else if (identityId.equals(IdentityVerifyHandler.RSA_VERIFICATION_ID)
         || identityId.equals(IdentityVerifyHandler.RADIUS_VERIFICATION_ID)
         || identityId.equals(IdentityVerifyHandler.SAML_IDP_VERIFICATION_ID)) {
         return true;
      } else {
         if (identityId.equals(IdentityVerifyHandler.PN_VERIFICATION_ID)) {
            try {
               JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
               return mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true");
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, "Exception in isRegistered method :: " + var11.getMessage(), (Throwable)var11);
            }
         } else if (identityId.equals(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)) {
            try {
               JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
               return mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true");
            } catch (Exception var10) {
               LOGGER.log(Level.SEVERE, "Exception in isRegistered method :: " + var10.getMessage(), (Throwable)var10);
            }
         } else if (identityId.equals(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)) {
            try {
               JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
               return mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true");
            } catch (Exception var9) {
               LOGGER.log(Level.SEVERE, "Exception in isRegistered method :: " + var9.getMessage(), (Throwable)var9);
            }
         } else if (identityId.equals(IdentityVerifyHandler.TOTP_VERIFICATION_ID)) {
            try {
               JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
               return mobileAppAuth.optString("TOTP_AUTH", null).equals("true");
            } catch (Exception var8) {
               LOGGER.log(Level.SEVERE, "Exception in isRegistered method :: " + var8.getMessage(), (Throwable)var8);
            }
         } else if (identityId.equals(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)) {
            return isADMFAAnswersExist(loginId, (Long)session.getAttribute("POLICY_ID"));
         }

         return false;
      }
   }

   public static boolean isMobAuthRegistered(Long loginId) {
      Criteria criteria = new Criteria(Column.getColumn("SSPMobileAuthenticator", "LOGIN_ID"), loginId, 0);
      return DBUtil.isRowExist("SSPMobileAuthenticator", criteria);
   }

   public static boolean isADMFAAnswersExist(Long loginId, Long policyId) {
      new Hashtable();
      Hashtable hash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getProps(loginId);
      String domainName = (String)hash.get("DomainName");
      String samAccountName = (String)hash.get("SamAccountName");
      return isADMFAAnswersExist(domainName, samAccountName, policyId);
   }

   public static boolean isADMFAAnswersExist(String domainName, String samAccountName, Long policyId) {
      try {
         ArrayList questionList = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getMFAADSecurityQuestions(policyId, null);
         if (questionList.size() < 1) {
            return false;
         } else {
            String randQueStr = AdvancedPolicyHandler.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings");
            int ranQue = NumberUtils.isNumber(randQueStr) ? Integer.parseInt(randQueStr) : -1;
            Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add("objectSID");
            attrList.add("samAccountName");

            for (int i = 0; i < questionList.size(); i++) {
               JSONObject jObj = (JSONObject)questionList.get(i);
               String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
               if (!attrList.contains(attrLDAPName)) {
                  attrList.add(attrLDAPName);
               }
            }

            Hashtable answersMap = new Hashtable();

            try {
               String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(samAccountName) + "))";
               ArrayList list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
               Properties p = (Properties)list.get(0);

               for (String ldapName : attrList) {
                  if (p.get(ldapName) != null) {
                     ArrayList values = (ArrayList)p.get(ldapName);
                     String answer = (String)values.get(0);
                     if (answer != null && answer != "") {
                        answersMap.put(ldapName.toLowerCase(), answer);
                     }
                  }
               }
            } catch (Exception var16) {
               LOGGER.log(Level.SEVERE, "Exception in isADMFAAnswersExist method :: " + var16.getMessage(), (Throwable)var16);
            }

            int noOfEnrolledMandQues = 0;
            int noOfEnrolledNonMandQues = 0;

            for (int ix = 0; ix < questionList.size(); ix++) {
               JSONObject jObj = (JSONObject)questionList.get(ix);
               String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
               if ((Boolean)jObj.get("IS_MANDATORY")) {
                  if (!answersMap.containsKey(attrLDAPName.toLowerCase())) {
                     return false;
                  }

                  if (ranQue == ++noOfEnrolledMandQues) {
                     return true;
                  }
               } else if (answersMap.containsKey(attrLDAPName.toLowerCase())) {
                  noOfEnrolledNonMandQues++;
               }
            }

            int noOfEnrolledQues = noOfEnrolledMandQues + noOfEnrolledNonMandQues;
            if (ranQue > 0) {
               return noOfEnrolledQues >= ranQue;
            } else {
               return noOfEnrolledMandQues > 0 ? true : noOfEnrolledQues == questionList.size() && noOfEnrolledQues > 0;
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in isADMFAAnswersExist method :: " + var17.getMessage(), (Throwable)var17);
         return false;
      }
   }

   public static boolean isVCRegistered(Long loginId, Long policyId, String logonName, String domainName) {
      Boolean isReg = false;
      Hashtable vcParams = new Hashtable();

      try {
         vcParams.put("LOGIN_ID", loginId);
         vcParams.put("POLICY_ID", policyId);
         vcParams.put("LOGON_NAME", logonName);
         vcParams.put("DOMAIN_NAME", domainName);
         verifyVCRegistration(vcParams);
         isReg = (Boolean)vcParams.get("IS_VCREGISTERED");
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in isVCRegistered method :: " + var7.getMessage(), (Throwable)var7);
      }

      return isReg;
   }

   public static void verifyVCRegistration(Hashtable vcParams) {
      try {
         Long loginId = (Long)vcParams.get("LOGIN_ID");
         Long policyId = (Long)vcParams.get("POLICY_ID");
         String domainName = (String)vcParams.get("DOMAIN_NAME");
         String logonName = (String)vcParams.get("LOGON_NAME");
         boolean isReg = false;
         new JSONObject();

         try {
            String[] notIds = new String[]{Long.toString(4L), Long.toString(5L)};
            Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
            Long isMailEnabled = (Long)((Hashtable)notify.get(4L)).get("ENABLED");
            Long isSmsEnabled = (Long)((Hashtable)notify.get(5L)).get("ENABLED");
            JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
            boolean secMailForced = isMailEnabled.equals(1L) && ((String)json.get("FORCE_SEC_MAIL")).equals("1");
            boolean secMobForced = isSmsEnabled.equals(1L) && ((String)json.get("FORCE_SEC_MOBILE")).equals("1");
            Properties properties = new Properties();
            if (isMailEnabled.equals(1L) && isSmsEnabled.equals(1L)) {
               properties = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName);
            } else if (isMailEnabled.equals(1L) || isSmsEnabled.equals(1L)) {
               String attributeType = isMailEnabled.equals(1L) ? "MAIL" : "MOBILE";
               properties = SecondaryAttributesHandler.getNotificationAttributes(logonName, domainName, attributeType);
            }

            ArrayList adMobList = new ArrayList();
            ArrayList adMailList = new ArrayList();
            if (properties.get("MOBILE_NUMBERS") != null) {
               adMobList = (ArrayList)properties.get("MOBILE_NUMBERS");
            }

            if (properties.get("MAIL_IDS") != null) {
               adMailList = (ArrayList)properties.get("MAIL_IDS");
            }

            boolean isMailReg = false;
            boolean isMobReg = false;
            String[] ele = new String[]{"EMAIL_ADDRESSES", "MOBILE_NUMBERS"};
            Hashtable secMailMob = UserUtil.getUserPersonal(loginId, ele);
            isMailReg = isMailEnabled.equals(1L)
               && (!adMailList.isEmpty() || secMailMob.get(ele[0]) != null && !secMailMob.get(ele[0]).equals(""))
               && (!secMailForced || secMailForced && secMailMob.get(ele[0]) != null && !secMailMob.get(ele[0]).equals(""));
            isMobReg = isSmsEnabled.equals(1L)
               && (!adMobList.isEmpty() || secMailMob.get(ele[1]) != null && !secMailMob.get(ele[1]).equals(""))
               && (!secMobForced || secMobForced && secMailMob.get(ele[1]) != null && !secMailMob.get(ele[1]).equals(""));
            isReg = secMailForced && secMobForced ? isMailReg && isMobReg : (secMailForced ? isMailReg : (secMobForced ? isMobReg : isMailReg || isMobReg));
            vcParams.put("IS_VCREGISTERED", isReg);
            Long enrollmentType = 0L;
            if (isReg) {
               if (isMailReg) {
                  enrollmentType = enrollmentType + 4L;
               }

               if (isMobReg) {
                  enrollmentType = enrollmentType + 8L;
               }
            }

            vcParams.put("ENROLLMENT_TYPE", enrollmentType);
         } catch (Exception var21) {
            LOGGER.log(Level.SEVERE, "Exception in verifyVCRegistration method :: " + var21.getMessage(), (Throwable)var21);
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in verifyVCRegistration method :: " + var22.getMessage(), (Throwable)var22);
      }
   }

   public static Long getEnrollmentType(Long loginId, Long policyId) {
      Long enrollmentType = 0L;
      JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(loginId);

      try {
         if (isUserQExist(loginId)) {
            enrollmentType = enrollmentType + 2L;
         }

         if (isVCSecMailRegistered(loginId)) {
            enrollmentType = enrollmentType + 4L;
         }

         if (isVCSecMobRegistered(loginId)) {
            enrollmentType = enrollmentType + 8L;
         }

         if (isMobAuthRegistered(loginId)) {
            enrollmentType = enrollmentType + 16L;
         }

         if (isYKAuthRegistered(loginId)) {
            enrollmentType = enrollmentType + 32768L;
         }

         if (isDuoEnrollmentRegistered(loginId)) {
            enrollmentType = enrollmentType + 32L;
         }

         if (mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true")) {
            enrollmentType = enrollmentType + 256L;
         }

         if (mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true")) {
            enrollmentType = enrollmentType + 512L;
         }

         if (mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true")) {
            enrollmentType = enrollmentType + 1024L;
         }

         if (mobileAppAuth.optString("TOTP_AUTH", null).equals("true")) {
            enrollmentType = enrollmentType + 2048L;
         }

         if (isADMFAAnswersExist(loginId, policyId)) {
            enrollmentType = enrollmentType + 8192L;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getEnrollmentType method :: " + var5.getMessage(), (Throwable)var5);
      }

      return enrollmentType;
   }

   public static boolean isVCSecMailRegistered(Long loginId) {
      boolean ret = false;

      try {
         Hashtable secMail = UserUtil.getUserPersonal(loginId, new String[]{"EMAIL_ADDRESSES"});
         ret = secMail.get("EMAIL_ADDRESSES") != null && !"".equals(secMail.get("EMAIL_ADDRESSES"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in isVCSecMailRegistered method :: " + var3.getMessage(), (Throwable)var3);
      }

      return ret;
   }

   public static void updateEnrollmentType(Long loginId, Long enrollmentType) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (obj.isEmpty()) {
            Row row = new Row("SSPUserPropertyMap");
            row.set("ENROLLED_TIME", System.currentTimeMillis());
            row.set("USER_LOGIN_ID", loginId);
            row.set("REGISTRATION_STATUS", new Integer(1));
            row.set("ENROLLMENT_TYPE", enrollmentType);
            obj.addRow(row);
         } else {
            Row row = obj.getFirstRow("SSPUserPropertyMap");
            row.set("ENROLLMENT_TYPE", enrollmentType);
            obj.updateRow(row);
         }

         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in updateEnrollmentType method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static boolean isDuoEnrollmentRegistered(Long loginId) {
      boolean ret = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         DataObject dobj = CommonUtil.getPersistence().get("SSPDuoAuthenticator", crit);
         if (dobj.isEmpty()) {
            return false;
         } else {
            JSONObject userDetails = ADSSPUserHandler.getLogonUserDetails(loginId);
            String logonName = userDetails.optString("LOGON_NAME", null);
            String domainName = userDetails.optString("DOMAIN_NAME", null);
            Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkPermission(domainName, logonName);
            Long policyId = (Long)policyHash.get("policyId");
            return DUOAuthenticator.isAuthAPIConfigured(policyId)
               ? DUOAuthenticator.isDuoAuthApiEnrolled(logonName, domainName, policyId, !dobj.isEmpty())
               : true;
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in isDuoEnrollmentRegistered method :: " + var9.getMessage(), (Throwable)var9);
         return ret;
      }
   }

   public static void registerMobileOneAuth(HttpServletRequest request, Long loginId) {
      try {
         JSONArray modeProps = MobileOneAuthHandler.getOneAuthProps();
         String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
         Long prevValue = getPrevEnrolledValue(oneAuthUniqueToken, loginId);
         Long bitVal = 0L;

         for (int i = 0; i < modeProps.length(); i++) {
            JSONObject mode = modeProps.getJSONObject(i);
            String modeName = mode.optString("MODE_NAME", null);
            Long modeId = mode.getLong("MODE_ID");
            Long modePos = MobileOneAuthHandler.getModePos(modeId);
            String modeVal = request.getParameter(modeName) != null
               ? (request.getParameter(modeName).equals("1") ? "1" : "0")
               : MobileOneAuthHandler.getBitValue(modePos, prevValue);
            if (modeVal.equals("1")) {
               bitVal = bitVal | 1 << (int)modePos.longValue();
            }
         }

         updateOneAuthEnrollmentStatus(request, oneAuthUniqueToken, loginId, bitVal);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   public static Long getPrevEnrolledValue(String uniqueToken, Long loginId) {
      try {
         if (uniqueToken != null && !uniqueToken.equals("")) {
            Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
            cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), uniqueToken, 0));
            DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
            if (!dataObj.isEmpty()) {
               Iterator it = dataObj.getRows("SSPMobileOneAuthEnrollment");
               if (it.hasNext()) {
                  Row row = (Row)it.next();
                  return (Long)row.get("ENROLLED_MODES");
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getPrevEnrolledValue method :: " + var6.getMessage(), (Throwable)var6);
      }

      return 0L;
   }

   public static boolean isVCSecMobRegistered(Long loginId) {
      boolean ret = false;

      try {
         Hashtable secMob = UserUtil.getUserPersonal(loginId, new String[]{"MOBILE_NUMBERS"});
         ret = secMob.get("MOBILE_NUMBERS") != null && !"".equals(secMob.get("MOBILE_NUMBERS"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in isVCSecMobRegistered method :: " + var3.getMessage(), (Throwable)var3);
      }

      return ret;
   }

   public static Boolean isUserQExist(Long loginId) {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join buildTablejoin = new Join(
            Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1
         );
         Join customTablejoin = new Join(
            Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1
         );
         sq.addSelectColumn(new Column(null, "*"));
         sq.addJoin(buildTablejoin);
         sq.addJoin(customTablejoin);
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         sq.setCriteria(c);
         DataObject dataObject = CommonUtil.getPersistence().get(sq);
         if (dataObject.size("SSPBuildInQAMap") > 0) {
            return true;
         }

         if (dataObject.size("SSPCustomQAMap") > 0) {
            return true;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in isUserQExist method :: " + var6.getMessage(), (Throwable)var6);
      }

      return false;
   }

   public static String isEnrolledForMFA(Long loginId, HttpServletRequest request) {
      String isEnrolled = "false";

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkPermission(domainName, logonName);
            Long policyId = (Long)policyHash.get("policyId");
            JSONArray enrollmentModules = new JSONArray();
            JSONArray rpMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "RESET_PASSWORD", "PRODUCT", true);
            JSONArray uaMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "UNLOCK_ACCOUNT", "PRODUCT", true);
            JSONObject noOfFactors = MFAUtil.getRequiredPCValues(
               policyId, new JSONArray().put("RP_MFA_NO_OF_FACTORS").put("UA_MFA_NO_OF_FACTORS"), "SSPSecurity"
            );
            int rpNoOfFactors = noOfFactors.optInt("RP_MFA_NO_OF_FACTORS");
            int uaNoOfFactors = noOfFactors.optInt("UA_MFA_NO_OF_FACTORS");
            enrollmentModules.put(
               new JSONObject()
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.RESET_MODULE_ID)
                  .put("NO_OF_FACTORS", rpNoOfFactors == 0 ? 1 : rpNoOfFactors)
                  .put("AUTH_DETAILS", rpMfaAuthDetails)
            );
            enrollmentModules.put(
               new JSONObject()
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID)
                  .put("NO_OF_FACTORS", uaNoOfFactors == 0 ? 1 : uaNoOfFactors)
                  .put("AUTH_DETAILS", uaMfaAuthDetails)
            );
            requestObject.put("ENROLL_MODULES", enrollmentModules);
            requestObject.put("UNSUPPORTED_ENROLL_METHODS", Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MFA_ENROLL_METHODS));
            requestObject.put("RESPONSE_API", "/ServletAPI/accounts/selfservice");
            EnrollmentToken enrollmentToken = new EnrollmentToken(loginId, policyId, requestObject);
            isEnrolled = enrollmentToken.isEnrolled() ? "true" : (enrollmentToken.isPartiallyEnrolled() ? "partial" : "false");
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return isEnrolled;
   }

   public static boolean isZohoOneAuthRegistered(Long loginId, Long policyId, String domainName, String loginName) {
      return "TRUE"
         .equalsIgnoreCase(
            new ZohoOneAuthenticator()
               .isEnrolled(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
         );
   }

   public static boolean isCustomTOTPRegistered(Long loginId, Long policyId, String domainName, String loginName) {
      return "TRUE"
         .equalsIgnoreCase(
            new CustomTOTPAuthenticator()
               .isEnrolled(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
         );
   }

   public static boolean isMSAuthRegistered(Long loginId) {
      String tableName = "SSPMicrosoftAuthenticator";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = CommonUtil.getPersistence().get(tableName, crit);
         return !dobj.isEmpty();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in isMSAuthRegistered method :: " + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }

   public static boolean isYKAuthRegistered(Long loginId) {
      String tableName = "SSPYubikeyAuthenticator";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         if (DBUtil.isRowExist(tableName, criteria)) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in isYKAuthRegistered method :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static String isEnrolled(Long loginId) {
      return isEnrolled(loginId, (HttpServletRequest)null);
   }

   public static String isEnrolled(Long loginId, HttpServletRequest request) {
      String isEnrolled = "false";

      try {
         Long policyId = null;
         Properties domainDetails = com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler.getLoginUserDetails(loginId);
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            if (request != null) {
               HttpSession session = request.getSession();
               policyId = (Long)session.getAttribute("POLICY_ID");
            }

            if (policyId == null) {
               Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkPermission(domainName, logonName);
               policyId = (Long)policyHash.get("policyId");
            }

            JSONObject requestObject = new JSONObject();
            if (request != null) {
               CommonUtil.parseRequest(request, requestObject);
               MFAUtil.parseRequestForMFA(request, requestObject);
               requestObject.put("SKIP_NATIVE_CHECK", true);
            }

            EnrollmentToken productEnrollmentToken = getProductEnrollmentToken(loginId, policyId, requestObject);
            isEnrolled = String.valueOf(productEnrollmentToken.isEnrolled());
            if (request != null && requestObject.optBoolean("IS_NATIVE_APP")) {
               isEnrolled = isEnrolledForMFANative(loginId, request);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in isEnrolled method :: " + var10.getMessage(), (Throwable)var10);
      }

      return isEnrolled;
   }

   public static String isEnrolledForMFANative(Long loginId, HttpServletRequest request) {
      String isEnrolled = "false";

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequest(request, requestObject);
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            Hashtable policyHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkPermission(domainName, logonName);
            Long policyId = (Long)policyHash.get("policyId");
            JSONArray columns = new JSONArray();
            columns.put("RP_MFA_NO_OF_FACTORS")
               .put("UA_MFA_NO_OF_FACTORS")
               .put("PRODUCT_MFA_NO_OF_FACTORS")
               .put("SSO_APPS_MFA_NO_OF_FACTORS")
               .put("SYSTEM_MFA_NO_OF_FACTORS")
               .put("VPN_MFA_NO_OF_FACTORS")
               .put("OWA_MFA_NO_OF_FACTORS");
            JSONObject authenticationFactors = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
            JSONArray enrollmentModules = new JSONArray();
            JSONArray rpMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "RESET_PASSWORD", "PRODUCT", true);
            JSONArray uaMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "UNLOCK_ACCOUNT", "PRODUCT", true);
            JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "PRODUCT", true);
            JSONArray owaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "OWA", true);
            JSONArray vpnAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "VPN", true);
            JSONArray onlineMachineMFAAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
            JSONArray offlineMachineMFAAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true);
            JSONArray cloudAppsMFAAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "SSO_APPLICATIONS", true);
            LicenseManager licenseMgr = LicenseManager.getInstance();
            boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
            boolean isSSOAppsModuleLicensed = licenseMgr.getLicenseProductVersion(null) >= 6.0
               ? isMFAModLicensed
               : licenseMgr.isModuleLicensed("CLOUD_APPS_MFA");
            enrollmentModules.put(
               new JSONObject()
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.RESET_MODULE_ID)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("RP_MFA_NO_OF_FACTORS", 1))
                  .put("AUTH_DETAILS", rpMfaAuthDetails)
            );
            enrollmentModules.put(
               new JSONObject()
                  .put("MODULE_ID", MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID)
                  .put("NO_OF_FACTORS", authenticationFactors.optInt("UA_MFA_NO_OF_FACTORS", 1))
                  .put("AUTH_DETAILS", uaMfaAuthDetails)
            );
            if (tfaAuthDetails.length() > 0) {
               enrollmentModules.put(
                  new JSONObject()
                     .put("AUTH_DETAILS", tfaAuthDetails)
                     .put("NO_OF_FACTORS", authenticationFactors.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1))
                     .put("MODULE_ID", MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID)
               );
            }

            if (cloudAppsMFAAuthDetails.length() > 0 && isSSOAppsModuleLicensed) {
               enrollmentModules.put(
                  new JSONObject()
                     .put("AUTH_DETAILS", cloudAppsMFAAuthDetails)
                     .put("NO_OF_FACTORS", authenticationFactors.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1))
                     .put("MODULE_ID", MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID)
               );
            }

            if (ADSSPPersUtil.isSSLEnabled() && isMFAModLicensed) {
               if (onlineMachineMFAAuthDetails.length() > 0
                  && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA)) {
                  enrollmentModules.put(
                     new JSONObject()
                        .put("AUTH_DETAILS", onlineMachineMFAAuthDetails)
                        .put("NO_OF_FACTORS", authenticationFactors.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1))
                        .put("MODULE_ID", MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID)
                  );
               }

               if (offlineMachineMFAAuthDetails.length() > 0
                  && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)) {
                  int offlineMFANoOfFactor = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings"));
                  enrollmentModules.put(
                     new JSONObject()
                        .put("AUTH_DETAILS", offlineMachineMFAAuthDetails)
                        .put("NO_OF_FACTORS", offlineMFANoOfFactor)
                        .put("MODULE_ID", MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID)
                  );
               }

               if (owaAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_OWA_MFA)) {
                  enrollmentModules.put(
                     new JSONObject()
                        .put("AUTH_DETAILS", owaAuthDetails)
                        .put("NO_OF_FACTORS", authenticationFactors.optInt("OWA_MFA_NO_OF_FACTORS", 1))
                        .put("MODULE_ID", MFAConstants.MFAAccessModule.OWA_LOGIN_MODULE_ID)
                  );
               }

               if (vpnAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_VPN_MFA)) {
                  enrollmentModules.put(
                     new JSONObject()
                        .put("AUTH_DETAILS", vpnAuthDetails)
                        .put("NO_OF_FACTORS", authenticationFactors.optInt("VPN_MFA_NO_OF_FACTORS", 1))
                        .put("MODULE_ID", MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID)
                  );
               }
            }

            requestObject.put("ENROLL_MODULES", enrollmentModules);
            JSONArray UNSUPPORTED_ENROLL_METHODS = new JSONArray();
            UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID);
            if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 161L, 157L)) {
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
            }

            if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 161L, 156L)) {
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
            }

            if (requestObject.optBoolean("IS_NATIVE_APP")
               && !MobileUtil.isThisFeatureSupported(requestObject, 163L, 158L)
               && TOTPUtil.isHardwareToken(policyId)) {
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
            }

            if (requestObject.optBoolean("IS_NATIVE_APP")) {
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);
            }

            if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 145L, 141L)) {
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID);
               UNSUPPORTED_ENROLL_METHODS.put(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
            }

            requestObject.put("UNSUPPORTED_ENROLL_METHODS", UNSUPPORTED_ENROLL_METHODS);
            requestObject.put("RESPONSE_API", "/ServletAPI/accounts/selfservice");
            EnrollmentToken enrollmentToken = new EnrollmentToken(loginId, policyId, requestObject);
            isEnrolled = !enrollmentToken.isEnrolled() && enrollmentToken.containsEnrollableAuths()
               ? (enrollmentToken.isPartiallyEnrolled() ? "partial" : "false")
               : "true";
            String isEnrolledForMFAPartial = isEnrolled.equalsIgnoreCase("partial") ? (!enrollmentToken.containsEnrollableAuths() ? "true" : "false") : "false";
            String isEnrolledForMFAFalse = isEnrolled.equalsIgnoreCase("false") ? (!enrollmentToken.containsEnrollableAuths() ? "true" : "false") : "false";
            request.setAttribute(
               "NATIVE_MFA_ENROLL_STATUS",
               isEnrolled.equalsIgnoreCase("true") || isEnrolledForMFAPartial.equalsIgnoreCase("true") || isEnrolledForMFAFalse.equalsIgnoreCase("true")
            );
         }
      } catch (Exception var27) {
         var27.printStackTrace();
      }

      return isEnrolled;
   }

   public static void startEnrollmentSyncThread(EnrollmentSyncUpdate enrollmentSyncUpdate) {
      try {
         if (enrollmentSyncUpdate != null) {
            Thread thread = new Thread(enrollmentSyncUpdate);
            thread.start();
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in startEnrollmentSyncThread method :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static Set<Long> getAllConfigId(String sspAuthConfigTableName) {
      Connection connection = null;
      DataSet dataSet = null;
      Set<Long> confidIdSet = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable(sspAuthConfigTableName));
         sq.addSelectColumn(Column.getColumn(sspAuthConfigTableName, "CONFIG_ID"));
         sq.addGroupByColumn(Column.getColumn(sspAuthConfigTableName, "CONFIG_ID"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         confidIdSet = new HashSet<>();

         while (dataSet.next()) {
            confidIdSet.add(dataSet.getAsLong("CONFIG_ID"));
         }
      } catch (Exception var9) {
         LOGGER.log(Level.WARNING, "Exception in getAllConfigId() ::: " + var9.getMessage(), (Throwable)var9);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return confidIdSet;
   }
}
