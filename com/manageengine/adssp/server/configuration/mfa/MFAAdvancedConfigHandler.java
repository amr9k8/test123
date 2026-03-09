package com.manageengine.adssp.server.configuration.mfa;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class MFAAdvancedConfigHandler {
   public static final String SSPPCPOLICYVSMODULES = "SSPPCPOLICYVSMODULES";
   public static final String SSPPCMODULEFLAGS = "SSPPCMODULEFLAGS";
   public static final String SSPPCMODULES = "SSPPCMODULES";
   public static final String FLAG_BIT_VAL = "FLAG_BIT_VAL";
   public static final String FLAG_NAME = "FLAG_NAME";
   public static final String PC_MODULE_ID = "PC_MODULE_ID";
   public static final String PC_MODULE_NAME = "PC_MODULE_NAME";
   public static final String POLICY_ID = "POLICY_ID";
   public static final String FLAG_BIT_VALS = "FLAG_BIT_VALS";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String VERIFICATION_CODE = "VERIFICATION_CODE";
   public static final String ENROLLMENT = "ENROLLMENT";
   public static final String ID_VERIFICATIONS = "ID_VERIFICATIONS";
   public static final String MFA_VERIFICATIONS = "MFA_VERIFICATIONS";
   public static final Long SSPPC_VERFICATION_CODE_MODULE_ID = 1L;
   public static final Long SSPPC_TECHNICIAN_FLAG_BIT_VALUE = 24L;

   public static String getBitValue(long flagPos, long bitValue) {
      return (bitValue >> (int)flagPos & 1L) == 0L ? "0" : "1";
   }

   public static void setModuleValues(Long policyId, JSONObject moduleData, String moduleName) {
      try {
         Long moduleId = getModuleId(moduleName);
         long bitVal = 0L;
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);
         Long prevValue = getModuleBitValue(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            String flagName = flag.optString("FLAG_NAME", null);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            long flagPos = getFlagPos(flagBitVal);
            boolean flagStatus = moduleData.has(flagName) ? moduleData.optString(flagName, null).equals("1") : getBitValue(flagPos, prevValue).equals("1");
            if (flagStatus) {
               bitVal |= 1 << (int)flagPos;
            }
         }

         setModule(moduleId, policyId, bitVal);
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   private static boolean isPowerOfTwo(long number) {
      if (number == 0L) {
         return true;
      } else if ((number & -number) == number) {
         return true;
      } else {
         return number < 0L ? false : false;
      }
   }

   public static long getFlagPos(long flagBitVal) {
      return isPowerOfTwo(flagBitVal) ? Long.toBinaryString(flagBitVal).length() - 1 : 0L;
   }

   public static JSONArray getModuleFlagNames(Long moduleId, Long policyId) {
      JSONArray flagList = new JSONArray();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("SSPPCPOLICYVSMODULES");
         tablesList.add("SSPPCMODULES");
         tablesList.add("SSPPCMODULEFLAGS");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         new JSONObject();
         new JSONArray();
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCMODULEFLAGS");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("FLAG_BIT_VAL", r.get("FLAG_BIT_VAL"));
               flag.put("FLAG_NAME", r.get("FLAG_NAME"));
               flagList.put(flag);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return flagList;
   }

   public static long getModuleBitValue(long moduleId, Long policyId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");
            if (it.hasNext()) {
               Row r = (Row)it.next();
               return (Long)r.get("FLAG_BIT_VALS");
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return 0L;
   }

   public static Long getModuleId(String moduleName) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCMODULES", "PC_MODULE_NAME"), moduleName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCMODULES", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("SSPPCMODULES");
            return (Long)r.get("PC_MODULE_ID");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return 0L;
   }

   public static JSONObject getModuleFlagValues(Long policyId, String moduleName) {
      JSONObject moduleValues = new JSONObject();

      try {
         Long moduleId = getModuleId(moduleName);
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);
         Long bitValue = getModuleBitValue(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            String flagName = flag.optString("FLAG_NAME", null);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            Long flagPos = getFlagPos(flagBitVal);
            moduleValues.put(flagName, getBitValue(flagPos, bitValue));
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return moduleValues;
   }

   public static void setModule(Long moduleId, Long policyId, Long bitVals) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Row r = new Row("SSPPCPOLICYVSMODULES");
            r.set("POLICY_ID", policyId);
            r.set("PC_MODULE_ID", moduleId);
            r.set("FLAG_BIT_VALS", bitVals);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
         } else {
            dataobject = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("SSPPCPOLICYVSMODULES");
            r.set("POLICY_ID", policyId);
            r.set("PC_MODULE_ID", moduleId);
            r.set("FLAG_BIT_VALS", bitVals);
            dataobject.addRow(r);
            CommonUtil.getPersistence().add(dataobject);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static int getVerificationCodeLength(Long policyId) {
      String lenStr = MFAUtil.getRequiredPCValue(policyId, "VERIFICATION_CODE_LENGTH", "SSPSecurity");
      int vcLen = 8;

      try {
         if (lenStr != null && lenStr.length() > 0 && !lenStr.equals("-1")) {
            return Integer.parseInt(lenStr);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return vcLen;
   }

   public static void addRows(long policyId) {
      try {
         Criteria c = null;
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCMODULES", c);
         Iterator it = dataobject.getRows("SSPPCMODULES");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long pcModuleId = (Long)r.get("PC_MODULE_ID");
            c = new Criteria(Column.getColumn("SSPPCMODULEFLAGS", "PC_MODULE_ID"), pcModuleId, 0);
            DataObject dObject = CommonUtil.getPersistence().get("SSPPCMODULEFLAGS", c);
            Iterator it1 = dObject.getRows("SSPPCMODULEFLAGS");
            long flagBitVals = 0L;

            while (it1.hasNext()) {
               Row r1 = (Row)it1.next();
               boolean isDefault = (Boolean)r1.get("IS_ENABLED");
               if (isDefault) {
                  Long flagBitVal = (Long)r1.get("FLAG_BIT_VAL");
                  flagBitVals += flagBitVal;
               }
            }

            DataObject dObject1 = CommonUtil.getPersistence().constructDataObject();
            Row r2 = new Row("SSPPCPOLICYVSMODULES");
            r2.set("POLICY_ID", policyId);
            r2.set("PC_MODULE_ID", pcModuleId);
            r2.set("FLAG_BIT_VALS", flagBitVals);
            dObject1.addRow(r2);
            CommonUtil.getPersistence().add(dObject1);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static JSONArray getEnabledCaptchaDetails(Long currentBitValue) {
      JSONArray hideCaptchaDetails = new JSONArray();

      try {
         JSONObject defaultCaptchaBitValues = MFAUtil.getDefaultCaptchaBitValues();
         Iterator<String> keys = defaultCaptchaBitValues.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            JSONObject captchaDetails = new JSONObject();
            switch (key) {
               case "CHOOSE_VERIFICATION_PAGE":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_user_choose_recip_verifymd_pages");
                  captchaDetails.put("ORDER", 0);
                  break;
               case "VC_AUTHENTICATOR_PAGE":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_user_verify_mobauth_pages");
                  captchaDetails.put("ORDER", 1);
                  break;
               case "SQA_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_security_que_page");
                  captchaDetails.put("ORDER", 3);
                  break;
               case "RSA_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_user_on_rsa_page");
                  captchaDetails.put("ORDER", 4);
                  break;
               case "RADIUS_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_user_on_radius_page");
                  captchaDetails.put("ORDER", 5);
                  break;
               case "TOTP_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_user_on_totp_page");
                  captchaDetails.put("ORDER", 6);
                  break;
               case "ADSQA_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.configuration.policies.policy_config.apc_security_cap_ad_security_que_page");
                  captchaDetails.put("ORDER", 7);
                  break;
               case "MICROSOFT_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_microsoft_auth_pages");
                  captchaDetails.put("ORDER", 2);
                  break;
               case "YUBIKEY_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_yubikey_auth_pages");
                  captchaDetails.put("ORDER", 8);
                  break;
               case "CUSTOM_TOTP_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_custom_totp_auth_pages");
                  captchaDetails.put("ORDER", 9);
                  break;
               case "ZOHO_ONE_AUTH_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_zoho_one_auth_pages");
                  captchaDetails.put("ORDER", 11);
                  break;
               case "BACKUP_CODE_VERIFICATION_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_backup_code_auth_page");
                  captchaDetails.put("ORDER", 10);
                  break;
               case "AZURE_NPS_MFA_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_azure_nps_mfa_auth_page");
                  captchaDetails.put("ORDER", 12);
                  break;
               case "SMARTCARD_AUTHENTICATOR":
                  captchaDetails.put("DISPLAY_TEXT", "adssp.admin.policies.policy_config.apc_security_cap_smart_card_auth_page");
                  captchaDetails.put("ORDER", 13);
            }

            captchaDetails.put("HIDE_CAPTCHA_ENABLED", (defaultCaptchaBitValues.getLong(key) & currentBitValue) != 0L);
            captchaDetails.put("KEY", key);
            hideCaptchaDetails.put(captchaDetails.getInt("ORDER"), captchaDetails);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return hideCaptchaDetails;
   }

   public static Long getEnabledCaptchaBitValue(JSONArray hideCaptchaDetails) {
      Long hideCaptchaEnabledBitVal = 0L;

      try {
         JSONObject defaultCaptchaBitValues = MFAUtil.getDefaultCaptchaBitValues();

         for (int i = 0; i < hideCaptchaDetails.length(); i++) {
            JSONObject captchaDetails = hideCaptchaDetails.getJSONObject(i);
            String key = captchaDetails.optString("KEY", null);
            if (captchaDetails.getBoolean("HIDE_CAPTCHA_ENABLED")) {
               hideCaptchaEnabledBitVal = hideCaptchaEnabledBitVal | defaultCaptchaBitValues.getLong(key);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hideCaptchaEnabledBitVal;
   }

   public static boolean isBackupVerificationCodeEnabled(String domainName) {
      try {
         JSONArray policyArray = new JSONArray();
         if (CommonUtil.isADDomain(domainName)) {
            policyArray = PolicyHandler.getDomainPolicyIDs(domainName);
         }

         Criteria crit = new Criteria(Column.getColumn("SSPSecurity", "BACKUP_VERIFICATION_CODE_ENABLED"), 1, 0);
         crit = crit.and(
            new Criteria(
               Column.getColumn("SSPSecurity", "POLICY_ID"),
               CommonUtil.isADSSPDomain(domainName)
                  ? new Long[]{PolicyHandler.getTechnicianPolicyID()}
                  : (
                     CommonUtil.isLocalUserDomain(domainName)
                        ? new Long[]{PolicyHandler.getLocalUserPolicyID()}
                        : CommonUtil.getArrayFromJSONArray(policyArray)
                  ),
               8
            )
         );
         if (DBUtil.isRowExist("SSPSecurity", crit)) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }
}
