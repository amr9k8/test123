package com.manageengine.adssp.server.configuration.mfa.endpoint;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class OfflineMFAHandler {
   private static Logger logger = Logger.getLogger(OfflineMFAHandler.class.getName());
   public static final String OFFLINE_ENROLLMENT_MAPPING_TABLE = "SSPOfflineMFAEnrollmentMapping";
   public static final String OFFLINE_MFA_SETTINGS = "SSPOfflineMFASettings";
   public static final String IS_OFFLINE_LIMIT_REACHED_PARAM = "isOfflineLimitReached";
   public static final String UNIQUE_MAPPING_ID = "UNIQUE_MAPPING_ID";
   public static final String LOGIN_ID = "LOGIN_ID";
   public static final String ENROLLED_TIME = "ENROLLED_TIME";
   public static final String LAST_SYNCED_TIME = "LAST_SYNCED_TIME";
   public static final String AGENT_UNIQUE_MAPPING_ID = "AGENT_UNIQUE_MAPPING_ID";
   public static final String ACCESS_TOKEN = "ACCESS_TOKEN";
   public static final String ACCESS_TOKEN_CREATED_TIME = "ACCESS_TOKEN_CREATED_TIME";
   public static final String LOCAL_USER_SID = "LOCAL_USER_SID";
   public static final String USER_SID = "USER_SID";
   public static final String NO_OF_FACTORS = "NO_OF_FACTORS";
   public static final String LIMIT_TYPE = "LIMIT_TYPE";
   public static final String LIMIT_VALUE = "LIMIT_VALUE";
   public static final String IS_ENROLLMENT_FORCED = "IS_ENROLLMENT_FORCED";
   public static final int ACCESS_TOKEN_EXPIRY_TIME = 60000;
   public static final Long[] OFFLINE_SUPPORTED_MFA_METHODS = new Long[]{
      MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
      MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
   };
   public static final String OFFLINE_MFA_TABLE = "SSPOfflineMFAVerificationsSettings";
   public static final HashMap<Long, String> TOTP_METHOD_IDS_VS_ENROLLMENT_TABLE = new HashMap<Long, String>() {
      {
         this.put(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, "SSPMobileAuthenticator");
         this.put(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, "SSPMicrosoftAuthenticator");
         this.put(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, "SSPZohoOneAuthenticator");
         this.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, "SSPCustomTOTPEnrollment");
      }
   };

   public static Long getAgentUniqueMappingId(String agentId) {
      return (Long)DBUtil.getColumnValue(
         "AgentComputerDetails", "UNIQUE_MAPPING_ID", new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0)
      );
   }

   public static Boolean isEnrolled(Long loginId, String agentId) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0));
         if (DBUtil.isRowExist("SSPOfflineMFAEnrollmentMapping", crit)) {
            return true;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: isEnrolled : Exception - ", (Throwable)var4);
      }

      return false;
   }

   public static void addEnrollment(Long loginId, String agentId) {
      addEnrollment(loginId, agentId, "");
   }

   public static void addEnrollment(Long loginId, String agentId, String localUserSID) {
      try {
         if (!isEnrolled(loginId, agentId)) {
            Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
            Long currentTime = System.currentTimeMillis();
            Row row = new Row("SSPOfflineMFAEnrollmentMapping");
            row.set("LOGIN_ID", loginId);
            row.set("ENROLLED_TIME", currentTime);
            row.set("AGENT_UNIQUE_MAPPING_ID", uniqueIdMapping);
            if (!StringUtil.isEmpty(localUserSID)) {
               row.set("LOCAL_USER_SID", localUserSID);
            }

            DataObject dataObject = DBUtil.getPersistence().constructDataObject();
            dataObject.addRow(row);
            DBUtil.getPersistence().update(dataObject);
         } else {
            logger.log(Level.SEVERE, "OFFLINEMFAHandler :: addEnrollment : User already enrolled for Offline in that machine");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: addEnrollment : Exception - ", (Throwable)var7);
      }
   }

   public static JSONArray getConfiguration(Long policyId, JSONObject requestObject, boolean checkNonSup, boolean getOnlyEnabled) {
      JSONArray offlineMfaDetails = new JSONArray();

      try {
         offlineMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "OFFLINE_LOGIN", "MACHINE", getOnlyEnabled);
         if (!getOnlyEnabled) {
            JSONArray authArray = new JSONArray();

            for (int i = 0; i < offlineMfaDetails.length(); i++) {
               JSONObject authDetail = offlineMfaDetails.getJSONObject(i);
               if (isSupportedAuth(authDetail.getLong("AUTHENTICATOR_ID"))) {
                  authArray.put(authDetail);
               }
            }

            return authArray;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "OfflineMFAHandler :: getConfiguration : Exception - ", (Throwable)var8);
      }

      return offlineMfaDetails;
   }

   public static void setConfiguration(Long policyId, JSONObject mfaAuthDetails) throws Exception {
      Iterator iterator = mfaAuthDetails.keys();

      while (iterator.hasNext()) {
         String identityId = (String)iterator.next();
         if (!isSupportedAuth(Long.parseLong(identityId))) {
            throw new Exception("Not a Offline supported MFA factor");
         }
      }

      MFAConfigurationHandler.setIdentityDetails(policyId, mfaAuthDetails, "OFFLINE_LOGIN", "MACHINE");
   }

   public static boolean isSupportedAuth(Long authId) throws Exception {
      return authId != null && Arrays.asList(OFFLINE_SUPPORTED_MFA_METHODS).contains(authId);
   }

   private static JSONObject getPolicySpecificAuthData(Long policyId, ADSSPResourceBundle rb) {
      JSONObject policySpecificAuthData = new JSONObject();
      String varianceStr = ADSSPPersUtil.getSyMParameter("TOTP_AUTH_VARIANCE");
      int variance = varianceStr != null ? Integer.valueOf(varianceStr) : 4;
      JSONObject authenticatorDetails = MFAConfigurationHandler.getAuthenticatorDetails();

      for (Long authId : OFFLINE_SUPPORTED_MFA_METHODS) {
         JSONObject authData = new JSONObject();
         JSONObject authDetails = authenticatorDetails.getJSONObject(Long.toString(authId));
         authData.put("AUTH_NAME", authDetails.optString("AUTHENTICATOR_NAME"));
         JSONObject configurationDetails = null;
         if (Arrays.asList(MFAConfigurationHandler.TOTP_BASED_MFA_METHODS).contains(authId)) {
            configurationDetails = TOTPUtil.getConfigurationDetails(policyId, authId);
            authData.put("EXPIRY_TIME", configurationDetails.optInt("EXPIRY_TIME"));
            authData.put("ALGORITHM_TYPE", configurationDetails.optString("ALGORITHM_TYPE"));
            authData.put("DIGITS", configurationDetails.optInt("DIGITS"));
            authData.put("AUTH_VARIANCE", variance);
         } else if (MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID.equals(authId)) {
            configurationDetails = FIDOAuthenticator.getConfigurationDetails(policyId, rb);
            authData.put("RELYING_PARTY_IDENTIFIER", configurationDetails.optString("RELYING_PARTY_IDENTIFIER"));
            authData.put(
               "USER_VERIFICATION_REQUIREMENT",
               FIDOConstants.UserVerificationRequirement.values()[configurationDetails.optInt(
                     "USER_VERIFICATION_REQUIREMENT", FIDOConstants.UserVerificationRequirement.PREFERRED.ordinal()
                  )]
                  .getStringValue()
            );
            authData.put("CONCURRENT_ALLOWED_DEVICES_COUNT", 10);
            authData.put("TIME_OUT", 40000);
         }

         String authDisplayName;
         if (authId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
            authDisplayName = rb.getString(configurationDetails.optString("AUTHENTICATOR_NAME"));
         } else if (authId == MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID) {
            authDisplayName = rb.getString("adssp.enrollment.fido_auth.user_heading");
         } else {
            authDisplayName = rb.getString(authDetails.optString("AUTHENTICATOR_DISPLAY_NAME", null));
         }

         authData.put("AUTH_DISPLAY_NAME", StrUtil.encodeURIComponent(authDisplayName));
         policySpecificAuthData.put(Long.toString(authId), authData);
      }

      return policySpecificAuthData;
   }

   private static JSONObject getUserSpecificAuthData(JSONObject offlineMfaprops, JSONObject policySpecificAuthData, Long loginId) throws Exception {
      JSONObject authObj = new JSONObject();
      JSONArray authArray = offlineMfaprops.getJSONArray("ENROLLED_AUTHS");
      String agentId = LogonAgentAPIHandler.getCurrentAgentId();

      for (int i = 0; i < authArray.length(); i++) {
         Long authId = authArray.getLong(i);
         JSONObject auth = policySpecificAuthData.getJSONObject(Long.toString(authId));
         if (Arrays.asList(MFAConfigurationHandler.TOTP_BASED_MFA_METHODS).contains(authId)) {
            String secretKey = TOTPUtil.getRegisteredKey(loginId, TOTP_METHOD_IDS_VS_ENROLLMENT_TABLE.get(authId));
            auth.put("SECRET_KEY", LogonAgentUtils.getEncryptedText(secretKey, LogonAgentUtils.getAccessKey(agentId)));
            if (authId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               String hardwareSerialNo = TOTPUtil.getHardwareTokenSerialNumber(loginId);
               if (hardwareSerialNo != null) {
                  auth.put("HARDWARE_TOKEN_SERIAL_NUMBER", StringUtil.getMaskedString(hardwareSerialNo, 2, hardwareSerialNo.length() - 2));
               }
            }
         } else if (MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID.equals(authId)) {
            FIDOAuthenticator.loadOfflineMFAUserData(auth, loginId);
         }

         authObj.put(Long.toString(authId), auth);
      }

      offlineMfaprops.remove("ENROLLED_AUTHS");
      return authObj;
   }

   public static void removeUserEnrollment(Long loginId, String agentId) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0));
         DBUtil.delete(crit);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: removeUserEnrollment : Exception - ", (Throwable)var4);
      }
   }

   public static EnrollmentToken getEnrollmentToken(Long policyId, Long userLoginId, JSONObject requestObject) throws Exception {
      JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true);
      if (tfaAuthDetails.length() > 0) {
         JSONArray enrollmentModules = new JSONArray();
         JSONObject enrollmodule = new JSONObject();
         JSONObject colValues = MFAUtil.getRequiredPCValues(
            policyId, new JSONArray().put("NO_OF_FACTORS").put("LIMIT_TYPE").put("LIMIT_VALUE"), "SSPOfflineMFASettings"
         );
         int noOfFactors = colValues.optInt("NO_OF_FACTORS", 1);
         enrollmodule.put("NO_OF_FACTORS", noOfFactors);
         enrollmodule.put("MODULE_ID", MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
         enrollmodule.put("AUTH_DETAILS", tfaAuthDetails);
         requestObject.put("MFA_NO_OF_FACTORS", noOfFactors);
         requestObject.put("IS_LIMITED", colValues.optLong("LIMIT_TYPE", 0L));
         requestObject.put("OFFLINE_MFA_LIMIT_VALUE", colValues.optLong("LIMIT_VALUE", 10L));
         enrollmentModules.put(enrollmodule);
         requestObject.put("ENROLL_MODULES", enrollmentModules);
         requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
         return new EnrollmentToken(userLoginId, policyId, requestObject);
      } else {
         return null;
      }
   }

   public static JSONObject getMFAProps(EnrollmentToken enrollmentToken, JSONObject requestObject) throws Exception {
      Long userLoginId = enrollmentToken.getLoginId();
      List<Long> userDisabledAuths = MFAConfigurationHandler.getUserDisabledAuths(userLoginId, "DISABLED_OFFLINE_MFA_ENROLLMENTS");
      List<Long> mandatoryAuths = enrollmentToken.getMandatoryEnrolledAuths();
      List<Long> optionalAuths = enrollmentToken.getOptionalEnrolledAuths();
      int noOfFactors = requestObject.optInt("MFA_NO_OF_FACTORS");
      JSONObject mfaProps = new JSONObject();
      if (userDisabledAuths.size() > 0) {
         List<Long> authList = new ArrayList<>();
         authList.addAll(mandatoryAuths);
         if (noOfFactors == mandatoryAuths.size() + optionalAuths.size()) {
            authList.addAll(optionalAuths);
         }

         if (authList.size() > 0) {
            for (int i = 0; i < userDisabledAuths.size(); i++) {
               if (authList.contains(userDisabledAuths.get(i))) {
                  userDisabledAuths.remove(i);
                  i--;
               }
            }

            JSONArray userDisabledAuthsArray = new JSONArray(userDisabledAuths);
            Long disabledTFAModes = 0L;
            if (userDisabledAuthsArray != null) {
               for (int ix = 0; ix < userDisabledAuthsArray.length(); ix++) {
                  long authId = userDisabledAuthsArray.optLong(ix);
                  if (authId > 0L && authId <= 20L) {
                     disabledTFAModes = disabledTFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
                  }
               }

               EnrollmentHandler.updateDisabledModes(enrollmentToken.getLoginId(), "DISABLED_OFFLINE_MFA_ENROLLMENTS", disabledTFAModes);
               logger.log(Level.INFO, "we are enabling authenticator because of criteria is not matching with admin configuration.");
            }
         }
      }

      if (userDisabledAuths.size() > 0) {
         optionalAuths.removeAll(userDisabledAuths);
         if (optionalAuths.isEmpty()) {
            Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();

            for (int ixx = 0; ixx < userDisabledAuths.size(); ixx++) {
               if (enrolledAuths.contains(userDisabledAuths.get(ixx))) {
                  optionalAuths.add(userDisabledAuths.get(ixx));
               }
            }
         }
      }

      mfaProps.put("IS_MFA_ENABLED", true);
      mfaProps.put("MFA_NO_OF_FACTORS", noOfFactors);
      mfaProps.put("ENABLED_AUTHS", enrollmentToken.getEnabledAuths());
      mfaProps.put("MANDATORY_AUTHS", mandatoryAuths);
      List<Long> offlineMfaDetails = new ArrayList<>();
      offlineMfaDetails.addAll(mandatoryAuths);
      offlineMfaDetails.addAll(optionalAuths);
      mfaProps.put("ENROLLED_AUTHS", offlineMfaDetails);
      return mfaProps;
   }

   public static JSONObject getEnrollmentData(JSONObject userProps, String agentId, ADSSPResourceBundle rb) throws Exception {
      JSONObject offlineMFAData = new JSONObject();
      JSONObject requestObject = new JSONObject();
      String domain = (String)userProps.get("DOMAINNAME");
      Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domain);
      Long loginId = (Long)userProps.get("LOGIN_ID");
      Long policyId = isLocalUserDomain ? PolicyHandler.getLocalUserPolicyID() : PolicyHandler.getPolicyId(loginId);
      String loginName = (String)userProps.get("NAME");
      String userSid = null;
      if (isLocalUserDomain) {
         userSid = getLocalUserSID(loginId, agentId);
      } else {
         String sidTableName = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserTableName(domain);
         userSid = (String)DBUtil.getColumnValue(sidTableName, "SID_STRING", new Criteria(Column.getColumn(sidTableName, "SAM_ACCOUNT_NAME"), loginName, 0));
      }

      if (userSid == null && !isLocalUserDomain) {
         Properties userPro = UserUtil.getUserObjectDetails(loginName, domain, new String[]{"objectSID"}, true);
         userSid = userPro.get("objectSID") != null ? (String)((ArrayList)userPro.get("objectSID")).get(0) : null;
      }

      EnrollmentToken enrollmentToken = getEnrollmentToken(policyId, loginId, requestObject);
      if (enrollmentToken != null && enrollmentToken.isEnrolled() && userSid != null) {
         JSONObject policyData = getMFAProps(enrollmentToken, requestObject);
         Long limitType = requestObject.optLong("IS_LIMITED", 0L);
         if (limitType != 1L && limitType != 2L) {
            policyData.put("OFFLINE_MFA_LIMIT_VALUE", -1L);
         } else {
            policyData.put("OFFLINE_MFA_LIMIT_VALUE", requestObject.getLong("OFFLINE_MFA_LIMIT_VALUE"));
         }

         policyData.put("OFFLINE_MFA_LIMIT_TYPE", limitType);
         policyData.put(
            "MACHINE_MFA_USAGE_SCENARIO_MASK",
            MFAUtil.getRequiredPCValues(policyId, new JSONArray().put("MACHINE_MFA_USAGE_SCENARIO_MASK"), "SSPSecurity")
               .optInt("MACHINE_MFA_USAGE_SCENARIO_MASK")
         );
         JSONObject policySpecificAuthData = getPolicySpecificAuthData(policyId, rb);
         JSONObject userAuthData = getUserSpecificAuthData(policyData, policySpecificAuthData, loginId);
         offlineMFAData.put("USER_SID", userSid);
         String offlineUserName = loginName + "@" + DomainHandler.getDomainDNSName(domain);
         offlineMFAData.put("USER_NAME", offlineUserName.toLowerCase());
         JSONObject userData = new JSONObject();
         userData.put("AUTH_ENROLLMENT", userAuthData);
         offlineMFAData.put("POLICY_DATA", policyData);
         offlineMFAData.put("USER_DATA", userData);
         return offlineMFAData;
      } else {
         removeUserEnrollment(loginId, agentId);
         return null;
      }
   }

   public static String getLocalUserSID(Long loginId, String agentId) {
      String userSID = null;

      try {
         logger.log(Level.INFO, "OfflineMFAHandler::getLocalUserSID:: Get Local User SID from table.");
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         Criteria criteria = new Criteria(new Column("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0);
         criteria = criteria.and(new Criteria(new Column("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0));
         Row row = DBUtil.getFirstRow("SSPOfflineMFAEnrollmentMapping", criteria);
         if (row != null) {
            userSID = (String)row.get("LOCAL_USER_SID");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "OfflineMFAHandler::getLocalUserSID:: error occurred while getting local user SID ", (Throwable)var6);
      }

      return userSID;
   }

   public static JSONArray getEnrolledUserList(String agentId) {
      JSONArray enrolledUsers = new JSONArray();

      try {
         SelectQuery sq = new SelectQueryImpl(new Table("SSPOfflineMFAEnrollmentMapping"));
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         sq.setCriteria(new Criteria(new Column("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0));
         sq.addJoin(new Join("SSPOfflineMFAEnrollmentMapping", "AaaLogin", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         sq.addSelectColumn(new Column(null, "*"));
         DataObject dataObj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("AaaLogin");
            Long osTypeID = (Long)DBUtil.getColumnValue(
               "AgentComputerDetails", "OS_TYPE_ID", new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0)
            );

            while (it.hasNext()) {
               Row r = (Row)it.next();
               if (!osTypeID.equals(LogonAgentConstants.WINDOWS_OS_TYPE) && !osTypeID.equals(LogonAgentConstants.WINDOWS_SERVER_OS_TYPE)) {
                  String offlineUserName = r.get("NAME") + "@" + DomainHandler.getDomainDNSName((String)r.get("DOMAINNAME"));
                  enrolledUsers.put(offlineUserName.toLowerCase());
               } else {
                  String domainName = (String)r.get("DOMAINNAME");
                  Long loginId = (Long)r.get("LOGIN_ID");
                  Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
                  String userSid = null;
                  if (isLocalUserDomain) {
                     userSid = getLocalUserSID(loginId, agentId);
                  } else {
                     String sidTableName = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserTableName(domainName);
                     userSid = (String)DBUtil.getColumnValue(
                        sidTableName, "SID_STRING", new Criteria(Column.getColumn(sidTableName, "SAM_ACCOUNT_NAME"), (String)r.get("NAME"), 0)
                     );
                  }

                  if (userSid == null && !isLocalUserDomain) {
                     Properties userPro = UserUtil.getUserObjectDetails((String)r.get("NAME"), domainName, new String[]{"objectSID"}, true);
                     userSid = userPro.get("objectSID") != null ? (String)((ArrayList)userPro.get("objectSID")).get(0) : null;
                  }

                  if (userSid != null) {
                     enrolledUsers.put(userSid);
                  }
               }
            }
         }

         return enrolledUsers;
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Error while getting offline enrolled users sid: " + var13.getMessage());
         return null;
      }
   }

   public static String generateUserEnrollmentAccessToken(Long loginId, String agentId) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0));
         DataObject dataObject = DBUtil.getDataObject("SSPOfflineMFAEnrollmentMapping", crit);
         logger.log(Level.INFO, "Generating unique offline enrollment user access token...");
         if (!dataObject.isEmpty()) {
            Long createdTime = System.currentTimeMillis();
            String token = StringUtil.getUniqueToken();
            Row row = dataObject.getRow("SSPOfflineMFAEnrollmentMapping", crit);
            row.set("ACCESS_TOKEN", token);
            row.set("ACCESS_TOKEN_CREATED_TIME", createdTime);
            dataObject.updateRow(row);
            CommonUtil.getPersistence().update(dataObject);
            return token;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Error while generate offline enrollment unique token: " + var8.getMessage());
      }

      return null;
   }

   public static Long validateDataAccessToken(String agentId, String accessToken) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         Criteria criteria = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "ACCESS_TOKEN"), accessToken, 0));
         DataObject dataObject = DBUtil.getDataObject("SSPOfflineMFAEnrollmentMapping", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("SSPOfflineMFAEnrollmentMapping", criteria);
            Long accesstokenTime = (Long)row.get("ACCESS_TOKEN_CREATED_TIME");
            if (System.currentTimeMillis() - accesstokenTime < 60000L) {
               return (Long)row.get("LOGIN_ID");
            } else {
               logger.log(Level.SEVERE, "OfflineMFAHandler :: validateDataAccessToken : user access token is expired");
               throw new Exception("DATA_ACCESS_TOKEN_EXPIRED");
            }
         } else {
            logger.log(Level.SEVERE, "OfflineMFAHandler :: validateDataAccessToken : invalid user access token");
            throw new Exception("INVALID_DATA_ACCESS_TOKEN");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "OfflineMFAHandler :: validateDataAccessToken :Error while generate offline enrollment unique token: " + var7.getMessage());
         return null;
      }
   }

   public static void disEnrollDevices(ArrayList<String> uniqueMappingIdList, String domainName) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOfflineMFAEnrollmentMapping");
         deleteQuery.addJoin(
            new Join(Table.getTable("SSPOfflineMFAEnrollmentMapping"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2)
         );
         Long loggedOnUserId = AuthUtil.getUserCredential().getLoginId();
         String[] uniqueMappingIds = uniqueMappingIdList.toArray(new String[uniqueMappingIdList.size()]);
         if (uniqueMappingIds != null && uniqueMappingIds.length != 0) {
            Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "UNIQUE_MAPPING_ID"), uniqueMappingIds, 8);
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loggedOnUserId, 1));
            deleteQuery.setCriteria(crit);
            CommonUtil.getPersistence().delete(deleteQuery);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: disEnrollDevices : Exception - ", (Throwable)var6);
      }
   }

   public static void disEnrollDevices(String[] usersToDelete, String domainName) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOfflineMFAEnrollmentMapping");
         Join join = new Join("SSPOfflineMFAEnrollmentMapping", "AaaLogin", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         deleteQuery.addJoin(join);
         Long loggedOnUserId = AuthUtil.getUserCredential().getLoginId();
         if (usersToDelete != null && usersToDelete.length != 0) {
            Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), usersToDelete, 8, false));
            crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loggedOnUserId, 1));
            deleteQuery.setCriteria(crit);
            CommonUtil.getPersistence().delete(deleteQuery);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: disEnrollDevices : Exception - ", (Throwable)var6);
      }
   }

   public static void disEnrollUserEnrollment(Long loginId, String host) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(host);
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOfflineMFAEnrollmentMapping");
         Criteria criteria = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0));
         deleteQuery.setCriteria(criteria);
         CommonUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: disEnrollUserEnrollment : Exception - ", (Throwable)var5);
      }
   }

   public static JSONArray getEnrolledDevices(Long loginId, Locale locale) {
      JSONArray devices = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery query = new SelectQueryImpl(new Table("SSPOfflineMFAEnrollmentMapping"));
         query.setCriteria(new Criteria(new Column("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0));
         query.addJoin(
            new Join("SSPOfflineMFAEnrollmentMapping", "AgentComputerDetails", new String[]{"AGENT_UNIQUE_MAPPING_ID"}, new String[]{"UNIQUE_MAPPING_ID"}, 2)
         );
         query.addSelectColumn(new Column("AgentComputerDetails", "AGENT_ID"));
         query.addSelectColumn(new Column("AgentComputerDetails", "OS_TYPE_ID"));
         query.addSelectColumn(new Column("SSPOfflineMFAEnrollmentMapping", "ENROLLED_TIME"));
         query.addSelectColumn(new Column("SSPOfflineMFAEnrollmentMapping", "LAST_SYNCED_TIME"));
         query.addSelectColumn(new Column("AgentComputerDetails", "COMPUTER_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject device = new JSONObject();
            device.put("AGENT_ID", dataSet.getValue("AGENT_ID"));
            device.put("OS_TYPE_ID", dataSet.getValue("OS_TYPE_ID"));
            device.put("COMPUTER_NAME", dataSet.getValue("COMPUTER_NAME"));
            device.put("ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat((Long)dataSet.getValue("ENROLLED_TIME"), loginId, locale));
            device.put("LAST_SYNCED_TIME", TimeZoneUtil.getTimeInCustomFormat((Long)dataSet.getValue("LAST_SYNCED_TIME"), loginId, locale));
            devices.put(device);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: getEnrolledDevices : Exception - ", (Throwable)var11);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return devices;
   }

   public static boolean isLimitReachedMFARequest(JSONObject requestObject) {
      return requestObject.optBoolean("isOfflineLimitReached", false);
   }

   public static boolean isEnrollmentForced(Long userLoginId, Long policyId, String currentAgentId) {
      boolean isUserEnrolledForOffline = isEnrolled(userLoginId, currentAgentId);
      Boolean isOfflineEnrollmentForced = (Boolean)DBUtil.getColumnValue(
         "SSPOfflineMFASettings", "IS_ENROLLMENT_FORCED", new Criteria(Column.getColumn("SSPOfflineMFASettings", "POLICY_ID"), policyId, 0)
      );
      return !isUserEnrolledForOffline && isOfflineEnrollmentForced;
   }

   public static void updateLastSyncedTime(Long loginId, String agentId) {
      try {
         Long uniqueIdMapping = getAgentUniqueMappingId(agentId);
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPOfflineMFAEnrollmentMapping");
         Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "AGENT_UNIQUE_MAPPING_ID"), uniqueIdMapping, 0));
         updateQuery.setCriteria(crit);
         Long currentTime = System.currentTimeMillis();
         updateQuery.setUpdateColumn("LAST_SYNCED_TIME", currentTime);
         DBUtil.getPersistence().update(updateQuery);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: updateLastSyncedTime : Exception - ", (Throwable)var6);
      }
   }

   public static void removeDisenrolledUserEnrollment(DerivedColumn userIDColumn) {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOfflineMFAEnrollmentMapping");
         deleteQuery.addJoin(
            new Join(
               Table.getTable("SSPOfflineMFAEnrollmentMapping"),
               Table.getTable("SSPUserPropertyMap"),
               new String[]{"LOGIN_ID"},
               new String[]{"USER_LOGIN_ID"},
               2
            )
         );
         Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LOGIN_ID"), userIDColumn, 8);
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"), 0, 0));
         deleteQuery.setCriteria(crit);
         DBUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "OFFLINEMFAHandler :: removeUsersEnrollment : Exception - ", (Throwable)var3);
      }
   }
}
