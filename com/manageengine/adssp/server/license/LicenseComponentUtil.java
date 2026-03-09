package com.manageengine.adssp.server.license;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollUtil;
import com.adventnet.tools.prevalent.Details;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseComponentUtil {
   private static final Logger LOGGER = Logger.getLogger(LicenseComponentUtil.class.getName());
   public static final String SSP_LICENSE_COMPONENT_TABLE = "SSPLicenseComponent";
   public static final String SSP_LICENSE_COMPONENT_VS_USER_ENTITY_TABLE = "SSPLicenseComponentVsUserEntity";
   public static final String COMPONENT_ID = "COMPONENT_ID";
   public static final String COMPONENT_NAME = "COMPONENT_NAME";
   public static final String SUMMATION_ID = "SUM";
   public static final String USER_ID = "USER_ID";
   public static final String STATUS = "STATUS";
   public static final String ENDPOINT_MFA_COMPONENT = "ENDPOINT_MFA";
   public static final String SSPR_COMPONENT = "SSPR";
   public static final Long[] PROFESSIONAL_SUPPORTED_AUTH_METHODS = new Long[]{
      MFAConfigurationHandler.DUO_VERIFICATION_ID,
      MFAConfigurationHandler.RSA_VERIFICATION_ID,
      MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
      MFAConfigurationHandler.PN_VERIFICATION_ID,
      MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
      MFAConfigurationHandler.TOTP_VERIFICATION_ID,
      MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID,
      MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID,
      MFAConfigurationHandler.RADIUS_VERIFICATION_ID,
      MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID,
      MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
   };

   public static int getComponentID(String name) {
      try {
         Criteria crit = new Criteria(new Column("SSPLicenseComponent", "COMPONENT_NAME"), name, 0);
         return ((Long)DBUtil.getColumnValue("SSPLicenseComponent", "COMPONENT_ID", crit)).intValue();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "getComponentID : Exception - ", var2.getMessage());
         return 1;
      }
   }

   public static boolean isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES feature) {
      LicenseManager licenseMgr = LicenseManager.getInstance();
      if (licenseMgr.getLicenseProductVersion(null) < 6.0) {
         if (feature.getFeatureId() == LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_SSO_MFA.getFeatureId()) {
            return licenseMgr.isModuleLicensed("CLOUD_APPS_MFA");
         } else if (feature.getFeatureId() == LicenseComponentUtil.LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA.getFeatureId()) {
            return true;
         } else if (feature.getFeatureId() == LicenseComponentUtil.LICENSE_FEATURES.AGENT_INSTALLATION.getFeatureId()) {
            return true;
         } else if (feature.getFeatureId() == LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_SSO_APPLICATION.getFeatureId()) {
            return licenseMgr.isModuleLicensed("PasswordSync");
         } else if (feature.getComponent() == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA) {
            return true;
         } else {
            return feature.getFeatureId() != LicenseComponentUtil.LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT.getFeatureId()
                  && feature.getFeatureId() != LicenseComponentUtil.LICENSE_FEATURES.SSPR_VIA_ENDPOINT_AGENT.getFeatureId()
               ? false
               : licenseMgr.isModuleLicensed("GINA_SSPR");
         }
      } else {
         long licenseType = getCurrentLicenseType(feature.getComponent());
         Boolean isLicensed = feature.isSupportedForLicense(licenseType);
         if (feature.getComponent() == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA) {
            isLicensed = isLicensed && licenseMgr.isModuleLicensed("ENDPOINT_MFA");
         }

         return isLicensed;
      }
   }

   public static boolean isAuthenticatorLicensed(Long authenticatorId, Long policyId) {
      List<Long> professionalAuth = new ArrayList<>(Arrays.asList(PROFESSIONAL_SUPPORTED_AUTH_METHODS));
      LicenseManager licenseMgr = LicenseManager.getInstance();
      return licenseMgr.getLicenseProductVersion(null) >= 6.0 && professionalAuth.contains(authenticatorId) && (licenseMgr.isFree() || licenseMgr.isStandard())
         ? MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(authenticatorId) && !TOTPUtil.isHardwareToken(policyId)
         : true;
   }

   public static boolean isProfessionalAuthenticatorEnabled() {
      String[] moduleNames = new String[]{
         "SSPEnrollmentSettings", "RESET_PASSWORD", "UNLOCK_ACCOUNT", "LOGIN", "LOGIN", "LOGON", "LOGIN", "LOGIN", "OFFLINE_LOGIN"
      };
      String[] endpointNames = new String[]{"PRODUCT", "PRODUCT", "PRODUCT", "PRODUCT", "SSO_APPLICATIONS", "MACHINE", "VPN", "OWA", "MACHINE"};

      for (int i = 0; i < moduleNames.length; i++) {
         if (isProfessionalAuthenticatorEnabled(moduleNames[i], endpointNames[i])) {
            return true;
         }
      }

      List policies = TOTPUtil.getHardwareTokenEnabledPolicies();

      for (int ix = 0; ix < moduleNames.length; ix++) {
         if (TOTPUtil.isHardwareTokenEnabled(moduleNames[ix], endpointNames[ix], policies)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isProfessionalAuthenticatorEnabled(String moduleName, String endpointName) {
      List<Long> professionalAuth = new ArrayList<>(Arrays.asList(PROFESSIONAL_SUPPORTED_AUTH_METHODS));
      professionalAuth.remove(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      Boolean isEnrollmentTable = moduleName.equalsIgnoreCase("SSPEnrollmentSettings");
      String tableName = isEnrollmentTable ? "SSPEnrollmentSettings" : "SSPMFASettings";
      Criteria authEnabledcriteria = new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), professionalAuth.toArray(), 8);
      authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), true, 0));
      if (isEnrollmentTable) {
         authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "IS_MANDATORY"), true, 0));
         authEnabledcriteria = authEnabledcriteria.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), PolicyHandler.getLocalUserPolicyID(), 1));
      } else {
         authEnabledcriteria = authEnabledcriteria.and(
            new Criteria(Column.getColumn(tableName, "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0)
         );
      }

      return DBUtil.isRowExist(tableName, authEnabledcriteria);
   }

   public static long getCurrentLicenseType(LicenseComponentUtil.LICENSE_COMPONENT component) {
      LicenseManager licenseMgr = LicenseManager.getInstance();
      if (licenseMgr.isTrial()) {
         return 32L;
      } else if (licenseMgr.isStandard()) {
         return 2L;
      } else if (licenseMgr.isProfessional() && !licenseMgr.isFree()) {
         if (component != LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA
            || licenseMgr.isModuleLicensed("ENDPOINT_MFA") && LicenseUtil.getPurchasedUserCountforEMFA() != 10) {
            return component == LicenseComponentUtil.LICENSE_COMPONENT.SSPR && LicenseUtil.getPurchasedUserCountForSSPR() == 50 ? 2L : 4L;
         } else {
            return 2L;
         }
      } else {
         return 16L;
      }
   }

   public static int getUsedLicenseCountForComponent(int componentId) {
      int usedLicenseCount = 0;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
         Criteria c = new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         sq.setCriteria(c);
         usedLicenseCount = DBUtil.getCount(sq);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "getUsedLicenseCountForComponent : Exception - ", var5.getMessage());
      }

      return usedLicenseCount;
   }

   public static int getTotalActiveUsers() {
      Connection connection = null;
      DataSet dataSet = null;
      int totalLicenseCount = 0;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
         Join join = new Join("SSPLicenseComponentVsUserEntity", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2);
         sq.addJoin(join);
         Criteria c = new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0);
         sq.setCriteria(c);
         Column loginId = new Column("AaaLogin", "LOGIN_ID").distinct().count();
         sq.addSelectColumn(loginId);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            totalLicenseCount = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "getTotalActiveUsers : Exception - ", var11.getMessage());
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return totalLicenseCount;
   }

   public static boolean isUserLicensedForComponent(Long loginId, int componentId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"), loginId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0));
         c = c.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
         return DBUtil.isRowExist("SSPLicenseComponentVsUserEntity", c);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "isLicensedUserForComponent : Exception - ", var3.getMessage());
         return false;
      }
   }

   public static Boolean assignLicenseComponentToUser(Long loginId, int componentId) throws Exception {
      Boolean isLicenseConsumed = false;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"), loginId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0));
         DataObject dataObject = DBUtil.getDataObject("SSPLicenseComponentVsUserEntity", c);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("SSPLicenseComponentVsUserEntity", c);
            row.set("STATUS", true);
            dataObject.updateRow(row);
         } else {
            Row row = new Row("SSPLicenseComponentVsUserEntity");
            row.set("USER_ID", loginId);
            row.set("COMPONENT_ID", componentId);
            dataObject.addRow(row);
         }

         DBUtil.getPersistence().update(dataObject);
         return true;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "LicenseComponentUtil :: assignLicenseComponentToUser : Exception - ", var6.getMessage());
         throw new ADSSPException(var6.getMessage());
      }
   }

   public static int getEnrolledUsersCount(int licenseComponentId) {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
         Join licenseComponentJoin = new Join(
            Table.getTable("SSPUserPropertyMap"), Table.getTable("SSPLicenseComponentVsUserEntity"), new String[]{"USER_LOGIN_ID"}, new String[]{"USER_ID"}, 2
         );
         sq.addJoin(licenseComponentJoin);
         Criteria criteria = EnrollUtil.getCriteriaForEnrolledUsers();
         criteria = criteria.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), TechnicianUtil.getDefaultAdminLoginId(), 1));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), licenseComponentId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
         sq.setCriteria(criteria);
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         Integer usedLicenseCount = DBUtil.getCount(sq);
         return usedLicenseCount != null ? usedLicenseCount : 0;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "LicenseComponentUtil :: getEnrolledUsersCount : Exception - ", var6.getMessage());
         return 0;
      }
   }

   public static DerivedColumn getEMFAEnabledUsers() throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(new Table("SSPLicenseComponentVsUserEntity"));
      Criteria emfaEnabledUser = new Criteria(
         new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(), 0
      );
      emfaEnabledUser = emfaEnabledUser.and(new Criteria(new Column("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
      selectQuery.setCriteria(emfaEnabledUser);
      selectQuery.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"));
      return new DerivedColumn("SSPLicenseComponentVsUserEntity", selectQuery);
   }

   public static Criteria getUserLicenseUpdateStatusCriteria(int purchaseCount, int licensedCount, int componentId, boolean isPurchasedCountGreater) throws Exception {
      Criteria criteria = null;

      try {
         SelectQueryImpl allUserSqQuery = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
         Criteria crit = new Criteria(new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0);
         crit = crit.and(new Criteria(new Column("SSPLicenseComponentVsUserEntity", "STATUS"), !isPurchasedCountGreater, 0));
         allUserSqQuery.setCriteria(crit);
         allUserSqQuery.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"));
         allUserSqQuery.addSortColumn(new SortColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"), isPurchasedCountGreater));
         int rangeCount = isPurchasedCountGreater ? purchaseCount - licensedCount : licensedCount - purchaseCount;
         Range range = new Range(0, rangeCount);
         allUserSqQuery.setRange(range);
         DerivedTable newDerivedTable = new DerivedTable("SubQuery", allUserSqQuery);
         SelectQuery sq = new SelectQueryImpl(newDerivedTable);
         sq.addSelectColumn(Column.getColumn("SubQuery", "USER_ID"));
         Column newDerivedCol = new DerivedColumn("UserDerCol", sq);
         criteria = new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0);
         return criteria.and(new Criteria(new Column("SSPLicenseComponentVsUserEntity", "USER_ID"), newDerivedCol, 8));
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "LicenseComponentUtil :: getAllUserUpdateStatusCriteria : Exception - ", (Throwable)var12);
         throw var12;
      }
   }

   public static void updateUserActiveStatus(Criteria criteria, boolean activeStatus) throws Exception {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPLicenseComponentVsUserEntity");
         updateQuery.setUpdateColumn("STATUS", activeStatus);
         if (criteria != null) {
            updateQuery.setCriteria(criteria);
            DBUtil.getPersistence().update(updateQuery);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "LicenseComponentUtil :: updateUserActiveStatus : Exception - ", var3.getMessage());
         throw var3;
      }
   }

   public static boolean validateLogonAgentLicense(HttpServletRequest request, String apiURI) throws Exception {
      HashMap<String, LicenseComponentUtil.LICENSE_FEATURES> allowedApiUrlsVsLicense = new HashMap<String, LicenseComponentUtil.LICENSE_FEATURES>() {
         {
            this.put("/RestAPI/logonagent/getAccessKey", LicenseComponentUtil.LICENSE_FEATURES.AGENT_INSTALLATION);
            this.put("/RestAPI/logonagent/mfa/addOfflineEnrollment", LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA);
            this.put("/RestAPI/logonagent/mfa/getOfflineEnrollment", LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA);
            this.put("/RestAPI/logonagent/mfa/loadwebclient", LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA);
            this.put("/RestAPI/logonagent/mfa/preauth", LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA);
            this.put("/RestAPI/logonagent/ppe/getDictDetails", LicenseComponentUtil.LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT);
            this.put("/RestAPI/logonagent/ppe/getPublicKey", LicenseComponentUtil.LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT);
            this.put("/RestAPI/logonagent/ppe/getPwdPolicy", LicenseComponentUtil.LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT);
            this.put("/RestAPI/logonagent/ppe/validatePPE", LicenseComponentUtil.LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT);
            this.put("/RestAPI/logonagent/updateStatus", LicenseComponentUtil.LICENSE_FEATURES.AGENT_INSTALLATION);
            this.put("/jsp/AgentPasswordSelfservice.jsp", LicenseComponentUtil.LICENSE_FEATURES.SSPR_VIA_ENDPOINT_AGENT);
         }
      };
      LicenseComponentUtil.LICENSE_FEATURES feature = allowedApiUrlsVsLicense.get(apiURI);
      if (feature.getFeatureId() == LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA.getFeatureId()) {
         String machineMFAUsageScenario = apiURI.endsWith("/RestAPI/logonagent/mfa/preauth")
            ? request.getParameter("mfaUsageScenario")
            : request.getParameter("machineMFAUsageScenario");
         Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(machineMFAUsageScenario);
         feature = LogonAgentUtils.getWindowsFeatureType(mfaUsageScenarioBitVal);
         LogonAgentAPIHandler.addFeatureIfLicensed(feature);
         LogonAgentAPIHandler.addFeatureIfLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA);
         LogonAgentAPIHandler.addFeatureIfLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA);
      }

      Boolean isLicensed = isFeatureLicensed(feature);
      if (apiURI.endsWith("/RestAPI/logonagent/mfa/preauth")
         && isLicensed
         && LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0
         && LogonAgentInstallationHandler.isWindowServer(request.getParameter("machineName"), request.getParameter("domainName"))) {
         isLicensed = isLicensed && isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_WINDOWS_SERVER_MFA);
      }

      return isLicensed;
   }

   public static int blockLicenseUpdate(String licenseType, Details details) {
      int status = 1;
      if (details.getProductLicenseType().equalsIgnoreCase("Standard")) {
         if (isProfessionalAuthenticatorEnabled()) {
            status = -5;
            LOGGER.log(
               Level.SEVERE,
               "LicenseUtil :: isValidLicense : StandardLicense not allowed since advanced authenticator is enabled, remove authenticator configured in MFA/Enrollment and try again"
            );
         } else if (MFAUtil.isSSOAppsPwdlessLoginEnabledForAnyPolicy() || MFAUtil.isProductPwdlessLoginEnabledForAnyPolicy()) {
            status = -6;
            LOGGER.log(
               Level.SEVERE, "LicenseUtil :: isValidLicense : StandardLicense not allowed since passwordless is enabled for application MFA and cloud MFA"
            );
         } else if (checkIfProfessionalEMFAFeaturedEnabled()) {
            status = -7;
            LOGGER.log(Level.SEVERE, "LicenseUtil :: isValidLicense : Professional License not allowed since OWA, VPN, Offline MFA is enabled for policy");
         }
      } else if (details.getProductLicenseType().equalsIgnoreCase("Professional") && !licenseType.equalsIgnoreCase("Free")) {
         Properties endpointProps = details.getComponentProperties("EndpointMFA");
         Boolean isEMFALicensed = Boolean.parseBoolean((String)endpointProps.get("ALL_FEATURES"));
         int EMFACount = endpointProps.get("NumberOfUsers") != null && isEMFALicensed ? Integer.parseInt((String)endpointProps.get("NumberOfUsers")) : 10;
         if (!isEMFALicensed || EMFACount == 10) {
            if (MFAUtil.isSSOAppsPwdlessLoginEnabledForAnyPolicy() || MFAUtil.isProductPwdlessLoginEnabledForAnyPolicy()) {
               status = -6;
               LOGGER.log(
                  Level.SEVERE,
                  "LicenseUtil :: isValidLicense : Professional License not allowed since passwordless is enabled for application MFA and cloud MFA"
               );
            } else if (checkIfProfessionalEMFAFeaturedEnabled()) {
               status = -7;
               LOGGER.log(Level.SEVERE, "LicenseUtil :: isValidLicense : Professional License not allowed since OWA, VPN, Offline MFA is enabled for policy");
            }
         }
      }

      return status;
   }

   public static boolean checkIfProfessionalEMFAFeaturedEnabled() {
      String[] moduleNames = new String[]{"LOGIN", "LOGIN", "OFFLINE_LOGIN"};
      String[] endpointNames = new String[]{"VPN", "OWA", "MACHINE"};

      for (int i = 0; i < moduleNames.length; i++) {
         if (MFAConfigurationHandler.isMFAEnabledForAnyPolicy(moduleNames[i], endpointNames[i], null)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isComponentRequired(JSONObject moduleDetails, Long iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT component) {
      Boolean isCompoenentRequired = false;
      if (component == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA) {
         Long eMfaModuleBit = moduleDetails.getLong("OAUTH_SSO") + moduleDetails.getLong("SAML_SSO");
         if ((eMfaModuleBit & iamModulesConfigBit) != 0L) {
            isCompoenentRequired = true;
         }
      } else if (component == LicenseComponentUtil.LICENSE_COMPONENT.SSPR
         && (moduleDetails.getLong("PASSWORD_SYNC") & iamModulesConfigBit) == moduleDetails.getLong("PASSWORD_SYNC")) {
         isCompoenentRequired = true;
      }

      return isCompoenentRequired;
   }

   public static Long removeUnLicenseModules(JSONObject moduleDetails, Long iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT component) {
      Long eMfaModuleBit = moduleDetails.getLong("OAUTH_SSO") + moduleDetails.getLong("SAML_SSO");
      Long ssprModuleBit = moduleDetails.getLong("PASSWORD_SYNC");
      if (component == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA) {
         iamModulesConfigBit = iamModulesConfigBit & ssprModuleBit;
      } else if (component == LicenseComponentUtil.LICENSE_COMPONENT.SSPR) {
         iamModulesConfigBit = iamModulesConfigBit & eMfaModuleBit;
      }

      return iamModulesConfigBit;
   }

   public static JSONArray assignLicenseRequiredForApplications(Long loginId, JSONArray mappedAccounts) {
      if (LicenseManager.getInstance().getLicenseProductVersion(null) < 6.0) {
         return mappedAccounts;
      } else {
         JSONArray licensedAccounts = new JSONArray();
         int count = 0;
         Boolean isUserLicensedForSSPR = null;
         Boolean isUserLicensedForEMFA = null;
         JSONObject moduleDetails = IDMAppHandler.getModulesBit();

         for (int i = 0; i < mappedAccounts.length(); i++) {
            JSONObject appConfigProps = mappedAccounts.getJSONObject(i);
            Long iamModulesConfigBit = appConfigProps.getLong("CONFIGURED_MODULES_BIT");
            if (isComponentRequired(moduleDetails, iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT.SSPR)) {
               if (isUserLicensedForSSPR == null) {
                  try {
                     LicenseUtil.consumeSSPRLicenseIfNot(loginId);
                     isUserLicensedForSSPR = true;
                  } catch (Exception var11) {
                     LOGGER.log(Level.SEVERE, "Error while consuming SSPR license for the user -" + var11.getMessage(), (Throwable)var11);
                     isUserLicensedForSSPR = false;
                  }
               }

               if (!isUserLicensedForSSPR) {
                  iamModulesConfigBit = removeUnLicenseModules(moduleDetails, iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT.SSPR);
               }
            }

            if (isComponentRequired(moduleDetails, iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA)) {
               if (isUserLicensedForEMFA == null) {
                  try {
                     MFAUtil.consumeEMFALicenseIfNot(loginId, null, null);
                     isUserLicensedForEMFA = true;
                  } catch (Exception var12) {
                     LOGGER.log(Level.SEVERE, "Error while consuming SSPR license for the user -" + var12.getMessage(), (Throwable)var12);
                     isUserLicensedForEMFA = false;
                  }
               }

               if (!isUserLicensedForEMFA) {
                  iamModulesConfigBit = removeUnLicenseModules(moduleDetails, iamModulesConfigBit, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA);
               }
            }

            if (iamModulesConfigBit > 0L) {
               appConfigProps.put("CONFIGURED_MODULES_BIT", iamModulesConfigBit);
               licensedAccounts.put(count++, appConfigProps);
            }
         }

         return licensedAccounts;
      }
   }

   public static JSONArray getLicensedAppList(Long loginId, JSONObject userDetails) {
      return assignLicenseRequiredForApplications(loginId, IDMEntityMappedAppsHandler.getEntityMappedAppList(loginId, userDetails));
   }

   public static enum LICENSE_COMPONENT {
      ENDPOINT_MFA(LicenseComponentUtil.getComponentID("ENDPOINT_MFA")),
      SSPR(LicenseComponentUtil.getComponentID("SSPR"));

      private final int componentId;

      private LICENSE_COMPONENT(int componentId) {
         this.componentId = componentId;
      }

      public int getComponentId() {
         return this.componentId;
      }
   }

   public static enum LICENSE_FEATURES {
      SSPR_VIA_ENDPOINT_AGENT(31, LicenseComponentUtil.LICENSE_COMPONENT.SSPR, 36L),
      PASSWORD_POLICY_ENFORCER_VIA_AGENT(32, LicenseComponentUtil.LICENSE_COMPONENT.SSPR, 36L),
      AGENT_INSTALLATION(33, LicenseComponentUtil.LICENSE_COMPONENT.SSPR, 54L),
      ENDPOINT_MACHINE_LOGON_MFA(1, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 54L),
      ENDPOINT_MACHINE_RDP_MFA(2, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_SSO_MFA(3, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 54L),
      ENDPOINT_MACHINE_DEVICE_BASED_MFA(4, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_MACHINE_UAC_MFA(5, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_MACHINE_OFFLINE_MFA(6, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_VPN_MFA(7, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_OWA_MFA(8, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      PASSWORDLESS_APPLICATION_MFA(9, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_MACHINE_WINDOWS_SERVER_MFA(10, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_MACHINE_UNLOCK_MFA(11, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 36L),
      ENDPOINT_SSO_APPLICATION(12, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA, 54L);

      private final int featureId;
      private final long licenseScope;
      private final LicenseComponentUtil.LICENSE_COMPONENT component;

      private LICENSE_FEATURES(int featureId, LicenseComponentUtil.LICENSE_COMPONENT component, long licenseScope) {
         this.featureId = featureId;
         this.licenseScope = licenseScope;
         this.component = component;
      }

      public int getFeatureId() {
         return this.featureId;
      }

      public long getLicenseScope() {
         return this.licenseScope;
      }

      public boolean isSupportedForLicense(long licenseId) {
         return (this.licenseScope & licenseId) == licenseId;
      }

      public String getFeatureName() {
         return this.name();
      }

      public LicenseComponentUtil.LICENSE_COMPONENT getComponent() {
         return this.component;
      }
   }
}
