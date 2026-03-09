package com.adventnet.sym.adsm.common.server.configuration;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class IdentityVerifyHandler {
   public static final Long SQA_VERIFICATION_ID = 1L;
   public static final Long CODE_VERIFICATION_ID = 2L;
   public static final Long AUTHENTICATOR_VERIFICATION_ID = 3L;
   public static final Long DUO_VERIFICATION_ID = 4L;
   public static final Long RSA_VERIFICATION_ID = 5L;
   public static final Long RADIUS_VERIFICATION_ID = 6L;
   public static final Long PN_VERIFICATION_ID = 7L;
   public static final Long FINGER_PRINT_VERIFICATION_ID = 8L;
   public static final Long QR_CODE_VERIFICATION_ID = 9L;
   public static final Long TOTP_VERIFICATION_ID = 10L;
   public static final Long SAML_IDP_VERIFICATION_ID = 11L;
   public static final Long AD_SQA_VERIFICATION_ID = 12L;
   public static final Long MS_AUTH_VERIFICATION_ID = 13L;
   public static final Long YUBIKEY_AUTH_VERIFICATION_ID = 14L;
   public static final Long ZOHO_ONE_AUTH_VERIFICATION_ID = 15L;
   public static final Long SMARTCARD_AUTH_VERIFICATION_ID = 16L;
   public static final Long CUSTOM_TOTP_AUTH_VERIFICATION_ID = 17L;
   public static final Long AZURE_NPS_MFA_VERIFICATION_ID = 18L;
   public static final Long FIDO_AUTH_VERIFICATION_ID = 19L;
   public static final Long MFA_AUTH_MODE_BIT = 2L;
   public static final int VERIFICATION_CODE_LENGTH = 8;
   public static final int ID_VERIFY_MODULE_ID = 3;
   public static final Long[] UNSUPPORTED_MFA_METHODS = new Long[]{DUO_VERIFICATION_ID, RSA_VERIFICATION_ID, RADIUS_VERIFICATION_ID};

   public static JSONObject getIdentityDetails(Long policyId, HttpServletRequest request, boolean checkNonSup) {
      JSONObject identDetails = new JSONObject();
      List<Long> processedAuths = new ArrayList<>();

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         JSONArray rpMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "RESET_PASSWORD", "PRODUCT", true);
         JSONArray uaMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "UNLOCK_ACCOUNT", "PRODUCT", true);
         JSONArray tfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "PRODUCT", true);
         JSONArray ssoMfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "SSO_APPLICATIONS", true);
         JSONArray winTFADetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "LOGON", "MACHINE", true);
         JSONArray enforcedAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "SSPEnrollmentSettings", true);
         appendIdentityDetails(identDetails, enforcedAuthDetails, processedAuths, 1L);
         appendIdentityDetails(identDetails, rpMfaDetails, processedAuths, identDetails.length() + 1L);
         appendIdentityDetails(identDetails, uaMfaDetails, processedAuths, identDetails.length() + 1L);
         appendIdentityDetails(identDetails, tfaDetails, processedAuths, identDetails.length() + 1L);
         appendIdentityDetails(identDetails, ssoMfaDetails, processedAuths, identDetails.length() + 1L);
         appendIdentityDetails(identDetails, winTFADetails, processedAuths, identDetails.length() + 1L);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return identDetails;
   }

   public static JSONObject getMFAIdentityDetails(Long policyId, HttpServletRequest request, boolean checkNonSup) {
      JSONObject identDetails = new JSONObject();
      List<Long> processedAuths = new ArrayList<>();

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         JSONArray mfaDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, checkNonSup, "SSPMFASettings", true);
         if (MobileUtil.isNativeApp(request)) {
            mfaDetails = removeUnsupportedAuths(request, mfaDetails);
         }

         appendIdentityDetails(identDetails, mfaDetails, processedAuths, 1L);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return identDetails;
   }

   public static JSONArray removeUnsupportedAuths(HttpServletRequest request, JSONArray mfaDetails) {
      JSONArray resultArray = new JSONArray();

      for (int i = 0; i < mfaDetails.length(); i++) {
         JSONObject mfaDetail = mfaDetails.optJSONObject(i);
         Long verificationId = mfaDetail.optLong("AUTHENTICATOR_ID");
         if ((!verificationId.equals(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID) || MobileUtil.isMFASupportedApp(request))
            && (!verificationId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) || MobileUtil.isThisFeatureSupported(request, 161L, 157L))
            && (!verificationId.equals(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID) || MobileUtil.isThisFeatureSupported(request, 161L, 157L))
            && (!verificationId.equals(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID) || MobileUtil.isThisFeatureSupported(request, 145L, 141L))
            && (!verificationId.equals(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID) || MobileUtil.isThisFeatureSupported(request, 145L, 141L))
            && !verificationId.equals(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID)
            && (!verificationId.equals(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID) || MobileUtil.isSAMLSupported(request))) {
            resultArray.put(mfaDetail);
         }
      }

      return resultArray;
   }

   private static void appendIdentityDetails(JSONObject identityDetails, JSONArray mfaDetails, List<Long> processedAuths, Long startingPriority) throws Exception {
      JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();
      boolean isVCMandatory = false;

      for (int i = 0; i < mfaDetails.length(); i++) {
         JSONObject mfaDetail = mfaDetails.getJSONObject(i);
         Long verificationId = mfaDetail.optLong("AUTHENTICATOR_ID");
         if (mfaDetail.optBoolean("IS_MANDATORY")
            && (verificationId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID) || verificationId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID))) {
            isVCMandatory = true;
         }
      }

      boolean isVCAdded = false;

      for (int ix = 0; ix < mfaDetails.length(); ix++) {
         JSONObject mfaDetail = mfaDetails.getJSONObject(ix);
         Long verificationId = mfaDetail.optLong("AUTHENTICATOR_ID");
         if (mfaDetail.optBoolean("IS_ENABLED")) {
            JSONObject json = new JSONObject();
            if (!verificationId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID) && !verificationId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               if (processedAuths.contains(verificationId)) {
                  continue;
               }

               processedAuths.add(verificationId);
               json.put(
                  "VERIFICATION_ID",
                  verificationId.equals(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)
                     ? MS_AUTH_VERIFICATION_ID
                     : (
                        verificationId.equals(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID)
                           ? YUBIKEY_AUTH_VERIFICATION_ID
                           : (
                              verificationId.equals(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)
                                 ? ZOHO_ONE_AUTH_VERIFICATION_ID
                                 : (
                                    verificationId.equals(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID)
                                       ? SMARTCARD_AUTH_VERIFICATION_ID
                                       : (
                                          MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(verificationId)
                                             ? CUSTOM_TOTP_AUTH_VERIFICATION_ID
                                             : (
                                                MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID.equals(verificationId)
                                                   ? AZURE_NPS_MFA_VERIFICATION_ID
                                                   : (
                                                      MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID.equals(verificationId)
                                                         ? FIDO_AUTH_VERIFICATION_ID
                                                         : verificationId
                                                   )
                                             )
                                       )
                                 )
                           )
                     )
               );
               json.put("IS_MANDATORY", mfaDetail.optBoolean("IS_MANDATORY"));
               json.put("PRIORITY", startingPriority);
            } else {
               if (isVCAdded) {
                  continue;
               }

               isVCAdded = true;
               if (processedAuths.contains(CODE_VERIFICATION_ID)) {
                  continue;
               }

               json.put("VERIFICATION_ID", CODE_VERIFICATION_ID);
               json.put("PRIORITY", startingPriority);
               json.put("IS_MANDATORY", isVCMandatory);
               processedAuths.add(CODE_VERIFICATION_ID);
            }

            json.put("VERIFICATION_DISPLAY_NAME", authDetails.getJSONObject(verificationId.toString()).optString("AUTHENTICATOR_DISPLAY_NAME"));
            identityDetails.put(startingPriority.toString(), json);
            startingPriority = startingPriority + 1L;
         }
      }
   }

   public static JSONObject getIdentityDetails(Long policyId, HttpServletRequest request) {
      return getIdentityDetails(policyId, request, true);
   }

   public static JSONObject getQASettings(Long policyId) {
      JSONObject qaSettings = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPQASettings", crit);
         Row row = dataObject.getFirstRow("SSPQASettings");
         if (row != null) {
            List columnList = row.getColumns();

            for (int j = 0; j < columnList.size(); j++) {
               String column = (String)columnList.get(j);
               qaSettings.put(column, row.get(column));
            }

            Long totalQe = new Long((Integer)row.get("PRE_DEFINED_QUESTIONS") + (Integer)row.get("USER_DEFINED_QUESTIONS"));
            qaSettings.put("NO_OF_QUES", totalQe);
         }

         crit = new Criteria(Column.getColumn("SSPSecurity", "POLICY_ID"), policyId, 0);
         dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPSecurity", crit);
         row = dataObject.getFirstRow("SSPSecurity");
         if (row != null) {
            qaSettings.put("HIDE_ANSWER", row.get("HIDE_ANSWER"));
            qaSettings.put("ENCRYPT_TWO_WAY", row.get("ENCRYPT_TWO_WAY"));
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return qaSettings;
   }

   public static void setQASettings(HttpServletRequest request) {
      try {
         Long policyId = Long.parseLong(request.getParameter("policyId"));
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPQASettings", crit);
         Row r = dataObject.getFirstRow("SSPQASettings");
         if (r != null) {
            List columnList = r.getColumns();

            for (int j = 1; j < columnList.size(); j++) {
               String column = (String)columnList.get(j);
               String value = request.getParameter(column) != null ? request.getParameter(column) : "-2";
               if (value != null && !value.equals("-2")) {
                  String columnType = r.getColumnType(column);
                  Object columnValue = MetaDataUtil.convert(value, columnType);
                  r.set(column, columnValue);
               }
            }

            r.set("POLICY_ID", policyId);
            dataObject.updateRow(r);
         }

         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().update(dataObject);
         crit = new Criteria(Column.getColumn("SSPSecurity", "POLICY_ID"), policyId, 0);
         dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPSecurity", crit);
         Row row = dataObject.getFirstRow("SSPSecurity");
         if (row != null) {
            String value = request.getParameter("HIDE_ANSWER") != null ? request.getParameter("HIDE_ANSWER") : "0";
            if (value != null) {
               String columnType = row.getColumnType("HIDE_ANSWER");
               Object columnValue = MetaDataUtil.convert(value, columnType);
               row.set("HIDE_ANSWER", columnValue);
            }

            value = request.getParameter("ENCRYPT_TWO_WAY") != null ? request.getParameter("ENCRYPT_TWO_WAY") : "0";
            if (value != null) {
               String columnType = row.getColumnType("ENCRYPT_TWO_WAY");
               Object columnValue = MetaDataUtil.convert(value, columnType);
               row.set("ENCRYPT_TWO_WAY", columnValue);
            }

            dataObject.updateRow(row);
         }

         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static ArrayList getEnrollmentMandatoryVerifyList(Long policyId) {
      ArrayList identityList = new ArrayList();

      try {
         JSONArray enforceAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, new JSONObject(), true, "SSPEnrollmentSettings", true);

         for (int i = 0; i < enforceAuthDetails.length(); i++) {
            JSONObject enforcedAuth = enforceAuthDetails.getJSONObject(i);
            Long verificationId = enforcedAuth.optLong("AUTHENTICATOR_ID");
            if (enforcedAuth.optBoolean("IS_ENABLED") && enforcedAuth.optBoolean("IS_MANDATORY")) {
               if (!verificationId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID) && !verificationId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
                  Long authId = verificationId.equals(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)
                     ? MS_AUTH_VERIFICATION_ID
                     : (
                        verificationId.equals(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)
                           ? ZOHO_ONE_AUTH_VERIFICATION_ID
                           : (
                              MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(verificationId)
                                 ? CUSTOM_TOTP_AUTH_VERIFICATION_ID
                                 : (
                                    verificationId.equals(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID)
                                       ? YUBIKEY_AUTH_VERIFICATION_ID
                                       : (
                                          MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID.equals(verificationId)
                                             ? AZURE_NPS_MFA_VERIFICATION_ID
                                             : (
                                                MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID.equals(verificationId)
                                                   ? FIDO_AUTH_VERIFICATION_ID
                                                   : verificationId
                                             )
                                       )
                                 )
                           )
                     );
                  identityList.add(authId);
               } else if (!identityList.contains(CODE_VERIFICATION_ID)) {
                  identityList.add(CODE_VERIFICATION_ID);
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return identityList;
   }

   public static ArrayList getMandatoryVerifyList(Long policyId) {
      return getMandatoryVerifyList(policyId, null);
   }

   public static ArrayList getMandatoryVerifyList(Long policyId, HttpServletRequest request) {
      return getMandatoryVerifyList(policyId, request, true);
   }

   public static ArrayList getMandatoryVerifyList(Long policyId, HttpServletRequest request, boolean checkNonSup) {
      ArrayList identityId = new ArrayList();

      try {
         JSONObject requestObject = new JSONObject();
         if (request != null) {
            CommonUtil.parseRequest(request, requestObject);
            MFAUtil.parseRequestForMFA(request, requestObject);
         }

         JSONArray mfaDetails = MFAConfigurationHandler.getRPUAIdentityDetails(policyId, requestObject, checkNonSup, true);

         for (int i = 0; i < mfaDetails.length(); i++) {
            JSONObject mfaDetail = mfaDetails.getJSONObject(i);
            Long verificationId = mfaDetail.optLong("AUTHENTICATOR_ID");
            if (mfaDetail.optBoolean("IS_ENABLED") && mfaDetail.optBoolean("IS_MANDATORY")) {
               if (!verificationId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID) && !verificationId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
                  if (verificationId.equals(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)) {
                     identityId.add(MS_AUTH_VERIFICATION_ID);
                  } else if (verificationId.equals(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID)) {
                     identityId.add(YUBIKEY_AUTH_VERIFICATION_ID);
                  } else if (verificationId.equals(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
                     identityId.add(ZOHO_ONE_AUTH_VERIFICATION_ID);
                  } else if (MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(verificationId)) {
                     identityId.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                  } else if (MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID.equals(verificationId)) {
                     identityId.add(AZURE_NPS_MFA_VERIFICATION_ID);
                  } else if (MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID.equals(verificationId)) {
                     identityId.add(FIDO_AUTH_VERIFICATION_ID);
                  } else {
                     identityId.add(verificationId);
                  }
               } else if (!identityId.contains(CODE_VERIFICATION_ID)) {
                  identityId.add(CODE_VERIFICATION_ID);
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return identityId;
   }

   public static void addIDRows(Long policyId) {
      new JSONObject();

      try {
         JSONObject identities = getDUIdentities(true, null);
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().constructDataObject();
         Long priority = 1L;

         for (int i = 1; i <= identities.length(); i++) {
            JSONObject json = (JSONObject)identities.get(Integer.toString(i));
            Row row = new Row("SSPVerificationsSettings");
            row.set("POLICY_ID", policyId);
            row.set("VERIFICATION_ID", json.get("VERIFICATION_ID"));
            row.set("PRIORITY", json.get("PRIORITY"));
            row.set("IS_MANDATORY", false);
            row.set("VERIFICATION_DISPLAY_NAME", json.get("VERIFICATION_DISPLAY_NAME"));
            dataObject.addRow(row);
         }

         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static String getIdentityName(Long identityId) {
      new JSONObject();

      try {
         DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPIDVerifications", (Criteria)null);
         Iterator iterator = obj.getRows("SSPIDVerifications");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            if (identityId.equals((Long)row.get("VERIFICATION_ID"))) {
               return (String)row.get("VERIFICATION_NAME");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static JSONObject getDUIdentities(Boolean isKeyNeeded, AdventNetResourceBundle rb) {
      JSONObject identityDetails = new JSONObject();

      try {
         DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPIDVerifications", (Criteria)null);
         Iterator iterator = obj.getRows("SSPIDVerifications");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            JSONObject json = new JSONObject();
            json.put("VERIFICATION_ID", (Long)row.get("VERIFICATION_ID"));
            json.put("VERIFICATION_DISPLAY_NAME", (String)row.get("VERIFICATION_DISPLAY_NAME"));
            if (!isKeyNeeded && rb != null) {
               json.put("VERIFICATION_DISPLAY_NAME", rb.getString((String)row.get("VERIFICATION_DISPLAY_NAME")));
            }

            Long priority = (Long)row.get("PRIORITY");
            json.put("PRIORITY", priority);
            identityDetails.put(Long.toString(priority), json);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return identityDetails;
   }

   public static void setMandatory(Long policyId, Long verifyId, boolean mandatory) {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPVerificationsSettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPVerificationsSettings", "VERIFICATION_ID"), verifyId, 0));
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPVerificationsSettings", cri);
         Iterator iterator = dataObject.getRows("SSPVerificationsSettings");
         if (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("IS_MANDATORY", mandatory);
            dataObject.updateRow(row);
         }

         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void setIdentityDetails(Long policyId, JSONObject json) {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPVerificationsSettings", "POLICY_ID"), policyId, 0);
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPVerificationsSettings", cri);
         if (dataObject.isEmpty()) {
            addIDRows(policyId);
         }

         Iterator iterator = dataObject.getRows("SSPVerificationsSettings");
         Long priority = json.length() + 1L;

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long identityId = (Long)row.get("VERIFICATION_ID");
            int i = 1;

            while (true) {
               if (i <= json.length()) {
                  JSONObject jsonObject = (JSONObject)json.get(String.valueOf(i));
                  Long identId = Long.parseLong((String)jsonObject.get("VERIFICATION_ID"));
                  if (!identityId.equals(identId)) {
                     i++;
                     continue;
                  }

                  Long isMandatory = Long.parseLong((String)jsonObject.get("IS_MANDATORY"));
                  row.set("PRIORITY", new Long(i));
                  row.set("IS_MANDATORY", isMandatory);
               }

               if (i > json.length()) {
                  row.set("PRIORITY", priority);
                  row.set("IS_MANDATORY", false);
                  priority = priority + 1L;
               }

               dataObject.updateRow(row);
               break;
            }
         }

         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static int getVerificationCodeLength(Long policyId) {
      int vcLength = 8;

      try {
         if (policyId != null) {
            String vcLengthStr = AdvancedPolicyHandler.getRequiredPCValue(policyId, "VERIFICATION_CODE_LENGTH", "SSPSecurity");
            if (vcLengthStr != null && !vcLengthStr.equals("") && !vcLengthStr.equals("-1")) {
               vcLength = Integer.parseInt(vcLengthStr);
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return vcLength;
   }

   public static String generateVerificationCode(HttpServletRequest request, Long policyId) {
      return generateVerificationCode(request, getVerificationCodeLength(policyId));
   }

   public static String generateVerificationCode(HttpServletRequest request, int verificationLength) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      return StrUtil.generateUniqueCode(verificationLength, rb.getString("adssp.common.verification.code"));
   }

   public static Boolean saveADSQASettings(HttpServletRequest request) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String delQId = StrUtil.htmlUnescape(request.getParameter("DELETED_QID"));
         String modQList = StrUtil.htmlUnescape(request.getParameter("MODIFIED_QLIST"));
         JSONArray deletedQIds = new JSONArray(delQId);
         JSONArray modifiedQList = new JSONArray(modQList);

         for (int i = 0; i < modifiedQList.length(); i++) {
            JSONObject obj = modifiedQList.getJSONObject(i);
            String qId = obj.optString("QID", null);
            String qText = obj.has("QTEXT") ? StrUtil.encodeURIComponent(obj.optString("QTEXT", null)) : null;
            String ldapName = obj.optString("ATTRIB_LDAP_NAME", null);
            String isEnabled = obj.optString("IS_ENABLED", null);
            String isMandatoryEnabled = obj.optString("IS_MANDATORY_ENABLED", null);
            if (qId.indexOf("new") != -1) {
               qId = null;
            }

            if (qText != null || ldapName != null) {
               JSONObject qDetails = ADQuestionsHandler.updateADQuestion(qId, qText, ldapName);
               qId = qDetails.optString("QUESTION_ID", null);
            }

            if (isEnabled != null) {
               ADQuestionsHandler.updateMFAADQuestion(Long.parseLong(request.getParameter("policyId")), qId, isEnabled, isMandatoryEnabled);
            }
         }

         for (int i = 0; i < deletedQIds.length(); i++) {
            ADQuestionsHandler.deleteADQuestion(deletedQIds.getString(i));
         }
      } catch (Exception var14) {
         request.setAttribute("statusMessage", rb.getString("adssp.mfa.adsqa_failed_to_save"));
         request.setAttribute("messageType", "error");
         var14.printStackTrace();
         return false;
      }

      return true;
   }

   public static Boolean saveSAMLIDPProviderSettings(HttpServletRequest request) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject samlIDPConfigDetails = new JSONObject();
         String[] samlIDPProps = new String[]{
            "ISSUER_URL",
            "LOGIN_URL",
            "LOGOUT_URL",
            "PUBLIC_KEY",
            "AUTH_MODE_NAME",
            "AUTH_CONFIG_ID",
            "URL_CONFIG_ID",
            "IDP_AUTHENTICATOR_ID",
            "IDP_PROVIDER_LOGO",
            "IDP_PROVIDER_LOGO_NAME",
            "IDP_PROVIDER_LOGO_PATH",
            "IDP_PROVIDER_NAME",
            "UPDATE_AUTH_CONFIG_ID",
            "SAML_LOGOUT_REQ_SIGNED",
            "SAML_LOGOUT_RES_SIGNED",
            "SAML_LOGOUT_REQ_SIGNED",
            "SAML_LOGOUT_RES_SIGNED"
         };
         int samlDPPropsLength = samlIDPProps.length;

         for (int i = 0; i < samlDPPropsLength; i++) {
            if (!"".equals(request.getParameter(samlIDPProps[i]))) {
               samlIDPConfigDetails.put(samlIDPProps[i], request.getParameter(samlIDPProps[i]));
            }
         }

         samlIDPConfigDetails.put("IS_RELAY_STATE_MAND", "true");
         samlIDPConfigDetails.put("SAML_AUTH_CLASS", "com.adventnet.sym.adsm.common.webclient.api.SSPSAMLApi");
         return SAMLIDPAuthHandler.saveSAMLIDPSettings(samlIDPConfigDetails);
      } catch (Exception var6) {
         request.setAttribute("statusMessage", rb.getString("adssp.mfa.saml.certificate.invalid_certificate"));
         request.setAttribute("messageType", "error");
         return false;
      }
   }

   public static void setSAMLIDPPropsinRequest(HttpServletRequest request, String accessUrl, String relayState) {
      try {
         JSONObject samlRequestProps = SAMLIDPAuthHandler.getIDPLoginUrl(MFA_AUTH_MODE_BIT, accessUrl, relayState);
         DynaValidatorForm bean = (DynaValidatorForm)request.getSession().getAttribute("LoginBean");
         Long loginId = ADMPUserHandler.getLoginId((String)bean.get("USERNAME"), (String)bean.get("DOMAIN_NAME"));
         String operation = (String)bean.get("OPERATION");
         JSONObject params = new JSONObject();

         for (String key : bean.getMap().keySet()) {
            params.put(key, bean.get(key));
         }

         params.put("LOGIN_ID", loginId);
         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("REQUEST_ID", samlRequestProps.optString("IDP_SAML_REQUEST_ID", null));
         data.put("OPERATION", operation);
         data.put("PARAMS", params);
         Long sessExpTime = params.getLong("SESSION_EXPIRY_TIME");
         data.put("EXPIRY_TIME", System.currentTimeMillis() + sessExpTime * 60L * 1000L);
         SAMLIDPAuthHandler.setSAMLReqProps(data);
         request.setAttribute("IDP_SAML_REQUEST_PROPS", samlRequestProps);
         request.getSession().setAttribute(samlRequestProps.optString("IDP_SAML_REQUEST_ID", null), samlRequestProps.optString("ISSUER_URL", null));
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static ArrayList getSAMLEnabledDomains() {
      ArrayList domainList = new ArrayList();
      Long policyId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), 3, 0);
         DataObject dO = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", crit);
         if (!dO.isEmpty()) {
            ArrayList policyList = new ArrayList();

            for (Iterator it = dO.getRows("SSPPCPOLICYVSMODULES"); it.hasNext(); policyList.add(policyId)) {
               Row row = (Row)it.next();
               long flagModuleId = (Long)row.get("FLAG_BIT_VALS");
               if ((flagModuleId & 1024L) == 1024L) {
                  policyId = (Long)row.get("POLICY_ID");
               }
            }

            for (int i = 0; i < policyList.size(); i++) {
               policyId = (Long)policyList.get(i);
               crit = new Criteria(Column.getColumn("POLICYCONFIGURATION", "POLICY_ID"), policyId, 0);
               DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("POLICYCONFIGURATION", crit);
               if (!dataObject.isEmpty()) {
                  Iterator iterator = dataObject.getRows("POLICYCONFIGURATION");

                  while (iterator.hasNext()) {
                     Row row = (Row)iterator.next();
                     domainList.add(row.get("DOMAIN_NAME"));
                  }
               }
            }

            String[] domains = domainList.toArray(new String[domainList.size()]);
            domainList = new ArrayList();
            crit = new Criteria(Column.getColumn("ADSMDOMAINCONFIGURATION", "DOMAIN_NAME"), domains, 8);
            DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence().get("ADSMDOMAINCONFIGURATION", crit);
            if (!dataObject.isEmpty()) {
               domainList = com.adventnet.sym.adsm.common.server.util.CommonUtil.getList(dataObject, new String[]{"DOMAIN_NAME"}, "ADSMDOMAINCONFIGURATION");
            }
         }

         return domainList;
      } catch (Exception var10) {
         var10.printStackTrace();
         return null;
      }
   }

   public static JSONObject getMFAModuleFlagValues(Long policyId) {
      JSONObject ids = new JSONObject();

      try {
         String[] authFlagNames = new String[]{
            "",
            "SECURITY_QA_AUTH",
            "VERIFICATION_CODE",
            "ENABLE_MOBILE_AUTH",
            "DUO_WEB",
            "RSA",
            "RADIUS",
            "PUSH_NOTIFICATION_AUTH",
            "FINGER_PRINT_AUTH",
            "QR_CODE_AUTH",
            "TOTP_AUTH",
            "SAML_IDP_AUTH",
            "AD_SECURITY_QUESTION",
            "MS_AUTH",
            "YK_AUTH",
            "ZOHO_ONE_AUTH",
            "SC_AUTH",
            "CUSTOM_TOTP_AUTH",
            "AZURE_NPS_MFA",
            "FIDO_AUTH"
         };
         JSONArray mfaDetails = MFAConfigurationHandler.getRPUAIdentityDetails(policyId, new JSONObject(), false, true);

         for (int i = 0; i < mfaDetails.length(); i++) {
            JSONObject mfaDetail = mfaDetails.getJSONObject(i);
            long verificationId = mfaDetail.optLong("AUTHENTICATOR_ID");
            if (verificationId != MFAConfigurationHandler.MAIL_VERIFICATION_ID && verificationId != MFAConfigurationHandler.SMS_VERIFICATION_ID) {
               if (verificationId > 0L && verificationId <= 20L) {
                  if (verificationId == MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID) {
                     verificationId = MS_AUTH_VERIFICATION_ID;
                  }

                  if (verificationId == MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID) {
                     verificationId = YUBIKEY_AUTH_VERIFICATION_ID;
                  }

                  if (verificationId == MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID) {
                     verificationId = ZOHO_ONE_AUTH_VERIFICATION_ID;
                  }

                  if (verificationId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
                     verificationId = CUSTOM_TOTP_AUTH_VERIFICATION_ID;
                  }

                  if (verificationId == MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID) {
                     verificationId = AZURE_NPS_MFA_VERIFICATION_ID;
                  }

                  if (verificationId == MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID) {
                     verificationId = FIDO_AUTH_VERIFICATION_ID;
                  }

                  ids.put(authFlagNames[(int)verificationId], mfaDetail.optBoolean("IS_ENABLED") ? "1" : "0");
               }
            } else {
               ids.put("VERIFICATION_CODE", mfaDetail.optBoolean("IS_ENABLED") ? "1" : ids.optString("VERIFICATION_CODE", "0"));
            }
         }

         for (String authFlag : authFlagNames) {
            if (authFlag.length() > 0 && !ids.has(authFlag)) {
               ids.put(authFlag, "0");
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return ids;
   }
}
