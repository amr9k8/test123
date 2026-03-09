package com.manageengine.adssp.server.selfservice.enrollment;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentToken {
   private static final Logger LOGGER = Logger.getLogger(EnrollmentToken.class.getName());
   private Long loginId;
   private int totalSteps;
   private int currentStep;
   private String objectGUID;
   private String loginName;
   private Long policyId;
   private String domainName;
   private String responseAPI;
   private JSONArray enrollmentModules;
   private Set<Long> enabledAuths = new LinkedHashSet<>();
   private Set<Long> mandatoryAuths = new LinkedHashSet<>();
   private Set<Long> mandatoryAuthsToBeEnrolled = new LinkedHashSet<>();
   private List<String> optionalEnrollmentGroups = new ArrayList<>();
   private Set<Long> enrolledAuths = new LinkedHashSet<>();
   private Set<Long> partiallyEnrolledAuths = new LinkedHashSet<>();
   private Long currentAuthId;
   private boolean ableToEnroll = true;
   private Set<Long> unsupportedEnrollments = new LinkedHashSet<>();
   private boolean updateEnrollmentType = false;
   private boolean supportEnrollmentAckNotification = false;
   private boolean isEnrollAllowed = false;
   private HashMap<Long, String> checkedAuths = new HashMap<>();
   private JSONObject authGeneralDetails;
   private HashMap<String, EnrollmentToken.EnrollmentModule> moduleVsEnrollmentData = new HashMap<>();
   private boolean isProductEnrollmentToken = false;
   private Integer licenseComponent = null;
   private boolean isEnrollmentUpdateScheduler = false;
   private Long enrollmentType = 0L;

   public EnrollmentToken(Long loginId, Long policyId, JSONObject requestObject) throws Exception {
      this(loginId, policyId, ADAuthHandler.getLoginUserDetails(loginId), requestObject);
   }

   private EnrollmentToken(Long loginId, Long policyId, Properties userDetails, JSONObject requestObject) throws Exception {
      this(loginId, policyId, userDetails.getProperty("LOGIN_NAME"), userDetails.getProperty("LOGIN_DOMAIN_NAME"), requestObject);
   }

   public EnrollmentToken(Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) throws Exception {
      LOGGER.fine("Entering method: EnrollmentToken.constructor");
      this.loginId = loginId;
      this.loginName = loginName;
      this.domainName = domainName;
      if (CommonUtil.isADDomain(domainName)) {
         this.objectGUID = requestObject.has("objectGUID")
            ? requestObject.getString("objectGUID")
            : UserUtil.getUserData(domainName, loginName).getProperty("objectGUID");
      }

      if (policyId == null) {
         Hashtable policyHash = PolicyHandler.checkPermission(domainName, loginName);
         policyId = (Long)policyHash.get("policyId");
      }

      this.policyId = policyId;
      this.enrollmentModules = requestObject.optJSONArray("ENROLL_MODULES");
      this.isProductEnrollmentToken = requestObject.optBoolean("IS_PRODUCT_ENROLLMENT_TOKEN", false);
      if (this.enrollmentModules != null && this.enrollmentModules.length() != 0) {
         if (requestObject.has("RESPONSE_API")) {
            this.responseAPI = requestObject.optString("RESPONSE_API", null);
         }

         if (requestObject.has("UNSUPPORTED_ENROLL_METHODS")) {
            this.unsupportedEnrollments = CommonUtil.jsonArrayToLinkedHashSet(requestObject.optJSONArray("UNSUPPORTED_ENROLL_METHODS"));
         }

         Boolean isHardwareToken = requestObject.has("HAS_HARDWARE_TOKEN")
            ? requestObject.getBoolean("HAS_HARDWARE_TOKEN")
            : TOTPUtil.isHardwareToken(policyId);
         if (isHardwareToken) {
            this.unsupportedEnrollments.add(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         }

         if (!VCMailAuthenticator.isSecondaryMailEnrollmentAllowed(policyId)) {
            this.unsupportedEnrollments.add(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
         }

         if (!VCMobileAuthenticator.isSecondaryMobileEnrollmentAllowed(policyId)) {
            this.unsupportedEnrollments.add(MFAConfigurationHandler.SMS_VERIFICATION_ID);
         }

         if (requestObject.has("IS_ENROLLMENT_UPDATE_SCHEDULE")) {
            this.isEnrollmentUpdateScheduler = requestObject.optBoolean("IS_ENROLLMENT_UPDATE_SCHEDULE");
         }

         this.licenseComponent = requestObject.has("LICENSE_COMPONENT") ? requestObject.getInt("LICENSE_COMPONENT") : null;
         this.updateEnrollmentType = requestObject.optBoolean("UPDATE_ENROLLMENT_TYPE");
         this.authGeneralDetails = MFAConfigurationHandler.getAuthenticatorDetails();
         this.constructEnrollmentGroups(requestObject);
         LOGGER.fine("Exiting method: EnrollmentToken.constructor");
      } else {
         throw new Exception("Invalid module params");
      }
   }

   public EnrollmentToken(String enrollmentTokenString) {
      this.parse(enrollmentTokenString);
   }

   public EnrollmentToken(JSONObject enrollmentToken) {
      this.parse(enrollmentToken);
   }

   public void resetProps() {
      this.totalSteps = 0;
      this.currentStep = 1;
      this.enabledAuths = new LinkedHashSet<>();
      this.mandatoryAuths = new LinkedHashSet<>();
      this.mandatoryAuthsToBeEnrolled = new LinkedHashSet<>();
      this.optionalEnrollmentGroups = new ArrayList<>();
      this.enrolledAuths = new LinkedHashSet<>();
      this.partiallyEnrolledAuths = new LinkedHashSet<>();
      this.moduleVsEnrollmentData = new HashMap<>();
      this.checkedAuths = new HashMap<>();
   }

   public void reComputeEnrollmentToken(JSONObject requestObject) throws Exception {
      this.enrollmentModules = requestObject.optJSONArray("ENROLL_MODULES");
      this.unsupportedEnrollments.addAll(CommonUtil.jsonArrayToLinkedHashSet(requestObject.optJSONArray("UNSUPPORTED_ENROLL_METHODS")));
      this.updateEnrollmentType = requestObject.optBoolean("UPDATE_ENROLLMENT_TYPE");
      this.isProductEnrollmentToken = requestObject.optBoolean("IS_PRODUCT_ENROLLMENT_TOKEN", false);
      this.constructEnrollmentGroups(requestObject);
   }

   public void constructEnrollmentGroups(JSONObject requestObject) throws Exception {
      LOGGER.fine("Entering method: EnrollmentToken.constructEnrollmentGroups");
      this.resetProps();
      boolean nativeSupportCheck = !requestObject.optBoolean("IS_NATIVE_APP") || requestObject.optBoolean("IS_MFA_SUPPORTED");
      List<Long> unsupportedNativeEnrollMethods = Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_NATIVE_ENROLL_METHODS);

      for (int i = 0; i < this.enrollmentModules.length(); i++) {
         JSONObject moduleData = this.enrollmentModules.getJSONObject(i);
         int noOfFactorSet = moduleData.optInt("NO_OF_FACTORS", 1);
         String moduleId = moduleData.optString("MODULE_ID");
         JSONArray authDetails = moduleData.getJSONArray("AUTH_DETAILS");
         if (!this.moduleVsEnrollmentData.containsKey(moduleId)) {
            Set<Long> moduleEnabledAuths = new LinkedHashSet<>();
            Set<Long> moduleMandatoryAuths = new LinkedHashSet<>();

            for (int j = 0; j < authDetails.length(); j++) {
               JSONObject authObject = authDetails.getJSONObject(j);
               Long authId = authObject.getLong("AUTHENTICATOR_ID");
               moduleEnabledAuths.add(authId);
               boolean isMandatory = authObject.optBoolean("IS_MANDATORY");
               if (isMandatory) {
                  moduleMandatoryAuths.add(authId);
               }

               String enrollStatus;
               if (!this.checkedAuths.containsKey(authId)) {
                  JSONObject authProp = this.authGeneralDetails.getJSONObject(Long.toString(authId));
                  Class c = Class.forName(authProp.optString("AUTHENTICATOR_CLASS", null));
                  MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
                  enrollStatus = authInstance.isEnrolled(authId, this.loginId, this.policyId, this.loginName, this.domainName, requestObject);
                  this.checkedAuths.put(authId, enrollStatus);
               } else {
                  enrollStatus = this.checkedAuths.get(authId);
               }

               if (enrollStatus.equalsIgnoreCase("PARTIAL")) {
                  this.partiallyEnrolledAuths.add(authId);
               }

               if ((nativeSupportCheck || !unsupportedNativeEnrollMethods.contains(authId)) && enrollStatus.equalsIgnoreCase("TRUE")) {
                  this.enrolledAuths.add(authId);
               } else if (isMandatory) {
                  if (this.unsupportedEnrollments.contains(authId)) {
                     this.ableToEnroll = false;
                  } else {
                     this.mandatoryAuthsToBeEnrolled.add(authId);
                  }
               }
            }

            EnrollmentToken.EnrollmentModule enrollmentModule = new EnrollmentToken.EnrollmentModule(
               moduleId, moduleEnabledAuths, moduleMandatoryAuths, noOfFactorSet
            );
            this.enabledAuths.addAll(moduleEnabledAuths);
            this.mandatoryAuths.addAll(moduleMandatoryAuths);
            int noOfOptionalFactorToBeEnrolled = enrollmentModule.getNoOfOptionalAuthsToBeEnrolled();
            List<Long> optionalAuthsToBeEnrolled = enrollmentModule.getOptionalAuthsToBeEnrolled();
            if (noOfOptionalFactorToBeEnrolled > optionalAuthsToBeEnrolled.size()) {
               this.ableToEnroll = false;
               enrollmentModule.mandatoryAuths.addAll(optionalAuthsToBeEnrolled);
               this.mandatoryAuthsToBeEnrolled.addAll(optionalAuthsToBeEnrolled);
            } else if (noOfOptionalFactorToBeEnrolled == optionalAuthsToBeEnrolled.size()) {
               enrollmentModule.mandatoryAuths.addAll(optionalAuthsToBeEnrolled);
               this.mandatoryAuthsToBeEnrolled.addAll(optionalAuthsToBeEnrolled);
            }

            this.moduleVsEnrollmentData.put(moduleId, enrollmentModule);
         }
      }

      for (EnrollmentToken.EnrollmentModule module : this.moduleVsEnrollmentData.values()) {
         List<Long> optionalAuthsToBeEnrolled = module.getOptionalAuthsToBeEnrolled();
         List<Long> mandatoryAuthsToBEnrolled = new ArrayList<>(this.mandatoryAuthsToBeEnrolled);
         mandatoryAuthsToBEnrolled.retainAll(optionalAuthsToBeEnrolled);
         int noOfOptionalFactorToBeEnrolled = module.getNoOfOptionalAuthsToBeEnrolled() - mandatoryAuthsToBEnrolled.size();
         if (noOfOptionalFactorToBeEnrolled > 0 && optionalAuthsToBeEnrolled.size() > 0) {
            this.totalSteps += noOfOptionalFactorToBeEnrolled * 2;
            this.optionalEnrollmentGroups.add(module.moduleId);
         }
      }

      this.totalSteps = this.totalSteps + this.mandatoryAuthsToBeEnrolled.size();
      this.constructEnrollmentStatus();
      LOGGER.fine("Exiting method: EnrollmentToken.constructEnrollmentGroups");
   }

   public void constructEnrollmentStatus() throws Exception {
      if (this.loginId == 0L && this.isPartiallyEnrolled()) {
         this.loginId = ADSSPUserHandler.addDomainUser(this.loginName, this.domainName, this.licenseComponent);
      }

      if (this.updateEnrollmentType) {
         EnrollmentHandler.updateEnrollmentType(this, false);
      }
   }

   public void doEnrollAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");

      try {
         if (this.isEnrolled() || !this.containsEnrollableAuths()) {
            return;
         }

         if (this.currentAuthId != null && (requestObject.optBoolean("CHOOSE_ALTERNATIVE_FACTOR") || requestObject.optBoolean("REVERT_BACK"))) {
            this.handleBack(requestObject);
            if (requestObject.optBoolean("CHOOSE_ALTERNATIVE_FACTOR")) {
               throw new ADSSPException("CHOOSE_VERIFY");
            }
         }

         responseObject.put("SHOW_STEPS_REDUCED", false);
         if (this.currentAuthId == null || this.currentAuthId == 0L || this.enrolledAuths.contains(this.currentAuthId)) {
            if (this.mandatoryAuthsToBeEnrolled.size() > 0) {
               this.currentAuthId = this.mandatoryAuthsToBeEnrolled.stream().findFirst().get();
               responseObject.put("ENROLL_HEADER_TEXT", "adssp.selfservice.enrollment.mandated.authenticators");
            } else if (this.optionalEnrollmentGroups.size() > 0) {
               this.chooseVerify(requestObject, responseObject);
               if (this.currentAuthId != null) {
                  for (int i = 1; i < this.optionalEnrollmentGroups.size(); i++) {
                     EnrollmentToken.EnrollmentModule module = this.moduleVsEnrollmentData.get(this.optionalEnrollmentGroups.get(i));
                     int noOfOptionalFactorToBeEnrolled = module.getNoOfOptionalAuthsToBeEnrolled();
                     List<Long> optionalAuthsToBeEnrolled = module.getOptionalAuthsToBeEnrolled();
                     if (optionalAuthsToBeEnrolled.contains(this.currentAuthId) && noOfOptionalFactorToBeEnrolled > 0) {
                        if (noOfOptionalFactorToBeEnrolled < optionalAuthsToBeEnrolled.size()) {
                           this.totalSteps--;
                        }

                        this.totalSteps--;
                        responseObject.put("SHOW_STEPS_REDUCED", true);
                     }
                  }
               }
            }
         }

         if (this.currentAuthId != null) {
            JSONObject authProp = this.authGeneralDetails.getJSONObject(Long.toString(this.currentAuthId));
            Class c = Class.forName(authProp.optString("AUTHENTICATOR_CLASS", null));
            MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
            authInstance.doEnrollmentAction(requestObject, responseObject);
            responseObject.put("ALLOW_BACK_OPTION", this.isBackAllowedNow(requestObject, responseObject));
         }
      } catch (ADSSPException var8) {
         if (var8.getMessage().equalsIgnoreCase("REGISTRATION_SUCCESS")) {
            EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
            Long authId = enrollmentToken.getCurrentAuthId();
            EnrollmentHandler.setAuthList(session, authId);
            this.enrollAuth();
            if (this.updateEnrollmentType) {
               EnrollmentHandler.updateEnrollmentType(this, true);
            } else {
               EnrollmentHandler.updateEnrollmentType(this.getLoginId(), false, this.currentAuthId, true);
            }

            if (!new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS)).contains(this.currentAuthId)) {
               this.supportEnrollmentAckNotification = true;
            }

            this.doEnrollAction(requestObject, responseObject);
         } else {
            if (!var8.getMessage().equalsIgnoreCase("CHOOSE_VERIFY") || !this.mandatoryAuthsToBeEnrolled.isEmpty() || this.optionalEnrollmentGroups.isEmpty()) {
               throw var8;
            }

            EnrollmentToken.EnrollmentModule module = this.moduleVsEnrollmentData.get(this.optionalEnrollmentGroups.get(0));
            List<Long> optionalList = module.getOptionalAuthsToBeEnrolled();
            int noOfFactors = module.getNoOfOptionalAuthsToBeEnrolled();
            if (optionalList.size() > noOfFactors) {
               this.currentStep--;
               this.currentAuthId = null;
               requestObject.remove("CHOSEN_AUTH_ID");
               this.totalSteps = (Integer)session.getAttribute("TOTAL_STEPS");
               this.doEnrollAction(requestObject, responseObject);
            }
         }

         session.removeAttribute("CHOOSE_VERIFICATION");
         session.removeAttribute("TOTAL_STEPS");
      }

      if (responseObject.has("eSTATUS")) {
         session.removeAttribute("authListFailure");
         EnrollmentToken enrollmentTokenx = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         Long authIdx = enrollmentTokenx.getCurrentAuthId();
         EnrollmentHandler.setAuthListFailure(session, authIdx);
         if (!new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS)).contains(this.currentAuthId)) {
            this.supportEnrollmentAckNotification = true;
         }
      }
   }

   public Boolean isBackAllowedNow(JSONObject requestObject, JSONObject responseObject) throws Exception {
      Integer optionalAuthCount = 0;
      int noOfFactors = 0;
      if (this.mandatoryAuthsToBeEnrolled.size() <= 0) {
         EnrollmentToken.EnrollmentModule module = this.moduleVsEnrollmentData.get(this.optionalEnrollmentGroups.get(0));
         List<Long> optionalList = module.getOptionalAuthsToBeEnrolled();
         optionalAuthCount = optionalList.size();
         noOfFactors = module.getNoOfOptionalAuthsToBeEnrolled();
      }

      JSONObject authProp = this.authGeneralDetails.getJSONObject(Long.toString(this.currentAuthId));
      Class c = Class.forName(authProp.optString("AUTHENTICATOR_CLASS", null));
      MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
      return authInstance.isBackAllowedNow(requestObject, responseObject, optionalAuthCount, noOfFactors, "ENROLLMENT");
   }

   public void handleBack(JSONObject requestObject) throws Exception {
      JSONObject authProp = this.authGeneralDetails.getJSONObject(Long.toString(this.currentAuthId));
      Class c = Class.forName(authProp.optString("AUTHENTICATOR_CLASS", null));
      MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
      authInstance.handleBack(requestObject, "ENROLLMENT");
   }

   private void enrollAuth() throws Exception {
      this.enrolledAuths.add(this.currentAuthId);
      this.currentStep++;
      if (this.mandatoryAuthsToBeEnrolled.contains(this.currentAuthId)) {
         this.mandatoryAuthsToBeEnrolled.remove(this.currentAuthId);
      }

      for (String moduleId : this.moduleVsEnrollmentData.keySet()) {
         EnrollmentToken.EnrollmentModule module = this.moduleVsEnrollmentData.get(moduleId);
         if (module.enabledAuths.contains(this.currentAuthId)) {
            int noOfOptionalFactorToBeEnrolled = module.getNoOfOptionalAuthsToBeEnrolled();
            if (noOfOptionalFactorToBeEnrolled == 0) {
               this.optionalEnrollmentGroups.remove(moduleId);
            }
         }
      }

      this.constructEnrollmentStatus();
   }

   private void chooseVerify(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      String tableName = this.optionalEnrollmentGroups.get(0);
      EnrollmentToken.EnrollmentModule enrollmentModule = this.moduleVsEnrollmentData.get(tableName);
      Set<Long> optionalList = new LinkedHashSet<>(enrollmentModule.getOptionalAuthsToBeEnrolled());
      responseObject.put("ENROLL_HEADER_TEXT", "adssp.selfservice.enrollment.optional.authenticators");
      if (requestObject.has("CHOSEN_AUTH_ID")) {
         Long chosenAuthId = requestObject.optLong("CHOSEN_AUTH_ID");
         if (optionalList.contains(chosenAuthId)) {
            this.currentAuthId = chosenAuthId;
            this.currentStep++;
            session.setAttribute("CHOOSE_VERIFICATION", true);
            session.setAttribute("TOTAL_STEPS", this.totalSteps);
            return;
         }
      }

      this.currentAuthId = null;
      responseObject.put("LOAD", "enroll-components/choose-authenticator");
      responseObject.put("AUTH_OPTIONS", this.getAuthOptions(optionalList));
   }

   public JSONArray getAuthOptions(Set<Long> optionalList) throws JSONException {
      JSONArray jsonArray = new JSONArray();
      JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();

      for (Long authId : optionalList) {
         JSONObject authObject = new JSONObject();
         if (authId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
            authObject.put(
               "AUTH_NAME",
               TOTPUtil.getConfigurationDetails(this.policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID).optString("AUTHENTICATOR_NAME", null)
            );
         } else {
            authObject.put("AUTH_NAME", authDetails.getJSONObject(authId.toString()).get("AUTHENTICATOR_DISPLAY_NAME"));
         }

         authObject.put("AUTH_ID", authId);
         jsonArray.put(authObject);
      }

      return jsonArray;
   }

   public boolean isPartiallyEnrolled() {
      return this.isEnrolled() || this.enrolledAuths.size() > 0 || this.partiallyEnrolledAuths.size() > 0;
   }

   public boolean isPartiallyEnrolled(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).isPartiallyEnrolled();
   }

   public boolean isProductEnrollmentToken() {
      return this.isProductEnrollmentToken;
   }

   public boolean isEnrolled(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).isEnrolled();
   }

   public boolean isEnrolled() {
      Boolean isEnrolled = true;

      for (EnrollmentToken.EnrollmentModule module : this.moduleVsEnrollmentData.values()) {
         isEnrolled = isEnrolled && module.isEnrolled();
      }

      return isEnrolled;
   }

   public boolean isEnrolled(Long authId) {
      return this.enrolledAuths.contains(authId);
   }

   public int getCurrentStep() {
      return this.currentStep;
   }

   public int getTotalSteps() {
      return this.totalSteps;
   }

   public Long getLoginId() {
      return this.loginId;
   }

   public void setLoginId(Long loginId) {
      this.loginId = loginId;
   }

   public JSONArray getAuthDetails() {
      JSONArray authDetails = new JSONArray();

      for (int i = 0; i < this.enrollmentModules.length(); i++) {
         JSONObject moduleData = this.enrollmentModules.getJSONObject(i);
         authDetails = moduleData.getJSONArray("AUTH_DETAILS");
      }

      return authDetails;
   }

   public Long getPolicyId() {
      return this.policyId;
   }

   public String getDomainName() {
      return this.domainName;
   }

   public String getLoginName() {
      return this.loginName;
   }

   public String getObjectGUID() {
      return this.objectGUID;
   }

   public String getResponseAPI() {
      return this.responseAPI;
   }

   public Long getCurrentAuthId() {
      return this.currentAuthId;
   }

   public boolean isForced() {
      return this.mandatoryAuths.size() > 0;
   }

   public boolean isAbleToEnroll() {
      return this.ableToEnroll;
   }

   public boolean isAbleToEnroll(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).isAbleToEnroll();
   }

   public boolean isSupportEnrollmentAckNotification() {
      return this.supportEnrollmentAckNotification;
   }

   public void setSupportEnrollmentAckNotification(Boolean supportEnrollmentAckNotificationValue) {
      this.supportEnrollmentAckNotification = supportEnrollmentAckNotificationValue;
   }

   public Set<Long> getEnrolledAuths() {
      return this.enrolledAuths;
   }

   public List<Long> getEnrolledAuths(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).getEnrolledAuths();
   }

   public List<Long> getMandatoryAuths() {
      return new ArrayList<>(this.mandatoryAuths);
   }

   public List<Long> getMandatoryAuthsToBeEnrolled() {
      return new ArrayList<>(this.mandatoryAuthsToBeEnrolled);
   }

   public List<Long> getMandatoryEnrolledAuths() {
      List<Long> mandatoryAuths = new ArrayList<>(this.enrolledAuths);
      mandatoryAuths.retainAll(this.mandatoryAuths);
      return mandatoryAuths;
   }

   public List<Long> getMandatoryEnrolledAuths(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).getMandatoryEnrolledAuths();
   }

   public List<Long> getOptionalEnrolledAuths() {
      List<Long> optionalAuths = new ArrayList<>(this.enrolledAuths);
      optionalAuths.removeAll(this.mandatoryAuths);
      return optionalAuths;
   }

   public List<Long> getOptionalEnrolledAuths(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).getOptionalEnrolledAuths();
   }

   public List<Long> getPartiallyEnrolledAuths() {
      return new ArrayList<>(this.partiallyEnrolledAuths);
   }

   public List<Long> getPartiallyEnrolledAuths(String tableName) {
      return this.moduleVsEnrollmentData.get(tableName).getPartiallyEnrolledAuths();
   }

   public List<Long> getEnabledAuths() {
      return new ArrayList<>(this.enabledAuths);
   }

   public boolean containsEnrollableAuths() {
      return this.mandatoryAuthsToBeEnrolled.size() > 0 || this.optionalEnrollmentGroups.size() > 0;
   }

   public boolean isEnrollmentUpdateScheduler() {
      return this.isEnrollmentUpdateScheduler;
   }

   public void setEnrollmentType(Long enrollmentType) {
      this.enrollmentType = enrollmentType;
   }

   public Long getEnrollmentType() {
      return this.enrollmentType;
   }

   public void setUpdateEnrollmentType(Boolean updateEnrollmentType) {
      this.updateEnrollmentType = updateEnrollmentType;
   }

   public boolean canRemoveEnrollment(List<Long> authIdsToBeRemoved) {
      try {
         List<Long> idsToBeChecked = new ArrayList<>();

         for (Long authIdToBeRemoved : authIdsToBeRemoved) {
            if (this.enabledAuths.contains(authIdToBeRemoved) && this.enrolledAuths.contains(authIdToBeRemoved)) {
               if (this.mandatoryAuths.contains(authIdToBeRemoved)) {
                  return false;
               }

               idsToBeChecked.add(authIdToBeRemoved);
            }
         }

         for (int i = 0; i < this.enrollmentModules.length(); i++) {
            JSONObject moduleData = this.enrollmentModules.getJSONObject(i);
            int noOfFactors = moduleData.optInt("NO_OF_FACTORS", 1);
            String tableName = moduleData.optString("MODULE_ID", null);
            if (!tableName.equalsIgnoreCase("SSPEnrollmentSettings")) {
               JSONArray authDetails = moduleData.getJSONArray("AUTH_DETAILS");

               for (int j = 0; j < authDetails.length() && noOfFactors > 0; j++) {
                  JSONObject authObject = authDetails.getJSONObject(j);
                  Long authId = authObject.getLong("AUTHENTICATOR_ID");
                  if (!idsToBeChecked.contains(authId) && this.enrolledAuths.contains(authId)) {
                     noOfFactors--;
                  }
               }

               if (noOfFactors > 0) {
                  return false;
               }
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return true;
   }

   public void addEnrolledAuths(Long authId) {
      this.enrolledAuths.add(authId);
   }

   public void removeEnrolledAuths(Long authId) {
      this.enrolledAuths.remove(authId);
   }

   public void parse(JSONObject enrollmentToken) {
      try {
         this.loginId = enrollmentToken.optLong("loginId");
         this.totalSteps = enrollmentToken.optInt("totalSteps", 0);
         this.currentStep = enrollmentToken.optInt("currentStep", 1);
         this.objectGUID = enrollmentToken.optString("objectGUID");
         this.loginName = enrollmentToken.optString("loginName");
         this.policyId = enrollmentToken.optLong("policyId");
         this.domainName = enrollmentToken.optString("domainName");
         this.responseAPI = enrollmentToken.optString("responseAPI");
         this.enrollmentModules = enrollmentToken.optJSONArray("enrollmentModules");
         this.enabledAuths = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("enabledAuths"));
         this.mandatoryAuths = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("mandatoryAuths"));
         this.enrolledAuths = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("enrolledAuths"));
         this.mandatoryAuthsToBeEnrolled = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("mandatoryAuthsToBeEnrolled"));
         this.optionalEnrollmentGroups = CommonUtil.jsonArrayToArrayList(enrollmentToken.optJSONArray("optionalEnrollmentGroups"));
         this.partiallyEnrolledAuths = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("partiallyEnrolledAuths"));
         this.currentAuthId = enrollmentToken.optLong("currentAuthId");
         this.ableToEnroll = enrollmentToken.optBoolean("ableToEnroll");
         this.isEnrollAllowed = enrollmentToken.optBoolean("isEnrollAllowed");
         this.unsupportedEnrollments = CommonUtil.jsonArrayToLinkedHashSet(enrollmentToken.optJSONArray("enrollmentModules"));
         this.updateEnrollmentType = enrollmentToken.optBoolean("updateEnrollmentType");
         this.supportEnrollmentAckNotification = enrollmentToken.optBoolean("supportEnrollmentAckNotification");
         JSONObject enrollmentModule = (JSONObject)enrollmentToken.get("moduleVsEnrollmentData");

         for (String moduleId : enrollmentModule.keySet()) {
            this.moduleVsEnrollmentData.put(moduleId, new EnrollmentToken.EnrollmentModule(enrollmentModule.getJSONObject(moduleId)));
         }

         this.authGeneralDetails = MFAConfigurationHandler.getAuthenticatorDetails();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void parse(String enrollmentTokenString) {
      try {
         this.parse(new JSONObject(enrollmentTokenString));
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public boolean isEnrollAllowed() {
      return this.isEnrollAllowed;
   }

   public void setEnrollAllowed(boolean enrollAllowed) {
      this.isEnrollAllowed = enrollAllowed;
   }

   public EnrollmentToken.EnrollmentModule getEnrollmentModule(String moduleId) {
      return this.moduleVsEnrollmentData.containsKey(moduleId) ? this.moduleVsEnrollmentData.get(moduleId) : null;
   }

   public boolean hasEnrollmentModule(String moduleId) {
      return this.moduleVsEnrollmentData.containsKey(moduleId);
   }

   @Override
   public String toString() {
      try {
         JSONObject jsonObject = new JSONObject();
         jsonObject.put("loginId", this.loginId);
         jsonObject.put("totalSteps", this.totalSteps);
         jsonObject.put("currentStep", this.currentStep);
         jsonObject.put("objectGUID", this.objectGUID);
         jsonObject.put("loginName", this.loginName);
         jsonObject.put("policyId", this.policyId);
         jsonObject.put("domainName", this.domainName);
         jsonObject.put("responseAPI", this.responseAPI);
         jsonObject.put("enrollmentModules", this.enrollmentModules);
         jsonObject.put("enabledAuths", this.enabledAuths);
         jsonObject.put("mandatoryAuths", this.mandatoryAuths);
         jsonObject.put("mandatoryAuthsToBeEnrolled", this.mandatoryAuthsToBeEnrolled);
         jsonObject.put("optionalEnrollmentGroups", this.optionalEnrollmentGroups);
         jsonObject.put("enrolledAuths", this.enrolledAuths);
         jsonObject.put("partiallyEnrolledAuths", this.partiallyEnrolledAuths);
         jsonObject.put("currentAuthId", this.currentAuthId);
         jsonObject.put("ableToEnroll", this.ableToEnroll);
         jsonObject.put("isEnrollAllowed", this.isEnrollAllowed);
         jsonObject.put("unsupportedEnrollments", this.unsupportedEnrollments);
         jsonObject.put("updateEnrollmentType", this.updateEnrollmentType);
         jsonObject.put("supportEnrollmentAckNotification", this.supportEnrollmentAckNotification);
         JSONObject enrollmentModule = new JSONObject();

         for (EnrollmentToken.EnrollmentModule module : this.moduleVsEnrollmentData.values()) {
            enrollmentModule.put(module.moduleId, new JSONObject(module.toString()));
         }

         jsonObject.put("moduleVsEnrollmentData", enrollmentModule);
         return jsonObject.toString();
      } catch (Exception var5) {
         var5.printStackTrace();
         return super.toString();
      }
   }

   private class EnrollmentModule {
      public String moduleId;
      public Set<Long> enabledAuths = new LinkedHashSet<>();
      public Set<Long> mandatoryAuths = new LinkedHashSet<>();
      public int noOfFactorSet;

      public EnrollmentModule(String moduleId, Set<Long> enabledAuths, Set<Long> mandatoryAuths, int noOfFactorSet) {
         this.moduleId = moduleId;
         this.enabledAuths = enabledAuths;
         this.mandatoryAuths = mandatoryAuths;
         this.noOfFactorSet = noOfFactorSet;
      }

      public EnrollmentModule(JSONObject moduleData) {
         this.moduleId = moduleData.getString("moduleId");
         this.enabledAuths = CommonUtil.jsonArrayToLinkedHashSet(moduleData.getJSONArray("enabledAuths"));
         this.mandatoryAuths = CommonUtil.jsonArrayToLinkedHashSet(moduleData.getJSONArray("mandatoryAuths"));
         this.noOfFactorSet = moduleData.getInt("noOfFactorSet");
      }

      public Boolean isAbleToEnroll() {
         List<Long> unsupportedEnrollment = new ArrayList<>(EnrollmentToken.this.unsupportedEnrollments);
         unsupportedEnrollment.retainAll(this.getMandatoryAuthsToBeEnrolled());
         return unsupportedEnrollment.size() == 0 && this.getNoOfOptionalAuthsToBeEnrolled() <= this.getOptionalAuthsToBeEnrolled().size();
      }

      public List<Long> getEnrolledAuths() {
         List<Long> moduleEnrolledAuths = new ArrayList<>(this.enabledAuths);
         moduleEnrolledAuths.retainAll(EnrollmentToken.this.enrolledAuths);
         return moduleEnrolledAuths;
      }

      public List<Long> getMandatoryEnrolledAuths() {
         List<Long> moduleMandatoryAuths = new ArrayList<>(EnrollmentToken.this.enrolledAuths);
         moduleMandatoryAuths.retainAll(this.mandatoryAuths);
         return moduleMandatoryAuths;
      }

      public List<Long> getOptionalEnrolledAuths() {
         List<Long> optionalAuths = new ArrayList<>(EnrollmentToken.this.enrolledAuths);
         optionalAuths.retainAll(this.enabledAuths);
         optionalAuths.removeAll(this.mandatoryAuths);
         return optionalAuths;
      }

      public List<Long> getMandatoryAuthsToBeEnrolled() {
         List<Long> mandatoryAuthsToBeEnrolled = new ArrayList<>(this.mandatoryAuths);
         mandatoryAuthsToBeEnrolled.removeAll(EnrollmentToken.this.enrolledAuths);
         return mandatoryAuthsToBeEnrolled;
      }

      public List<Long> getOptionalAuthsToBeEnrolled() {
         List<Long> optionalAuthsToBeEnrolled = new ArrayList<>(this.enabledAuths);
         optionalAuthsToBeEnrolled.removeAll(EnrollmentToken.this.enrolledAuths);
         optionalAuthsToBeEnrolled.removeAll(this.mandatoryAuths);
         optionalAuthsToBeEnrolled.removeAll(EnrollmentToken.this.unsupportedEnrollments);
         return optionalAuthsToBeEnrolled;
      }

      public int getNoOfOptionalAuthsToBeEnrolled() {
         return Math.max(0, this.noOfFactorSet - this.getMandatoryAuthsToBeEnrolled().size() - this.getEnrolledAuths().size());
      }

      public List<Long> getPartiallyEnrolledAuths() {
         List<Long> modulepartiallyEnrolledAuths = new ArrayList<>(this.enabledAuths);
         modulepartiallyEnrolledAuths.retainAll(EnrollmentToken.this.partiallyEnrolledAuths);
         return modulepartiallyEnrolledAuths;
      }

      public boolean isPartiallyEnrolled() {
         List<Long> modulepartiallyEnrolledAuths = this.getPartiallyEnrolledAuths();
         List<Long> moduleEnrolledAuths = this.getEnrolledAuths();
         return moduleEnrolledAuths.size() > 0 || modulepartiallyEnrolledAuths.size() > 0;
      }

      public boolean isEnrolled() {
         return EnrollmentToken.this.enrolledAuths.containsAll(this.mandatoryAuths) && this.noOfFactorSet <= this.getEnrolledAuths().size();
      }

      @Override
      public String toString() {
         try {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("moduleId", this.moduleId);
            jsonObject.put("enabledAuths", this.enabledAuths);
            jsonObject.put("mandatoryAuths", this.mandatoryAuths);
            jsonObject.put("noOfFactorSet", this.noOfFactorSet);
            return jsonObject.toString();
         } catch (Exception var2) {
            var2.printStackTrace();
            return super.toString();
         }
      }
   }
}
