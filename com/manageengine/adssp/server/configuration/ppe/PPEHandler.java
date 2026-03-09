package com.manageengine.adssp.server.configuration.ppe;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.ads.fw.agent.passwordmanager.PMHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.nativeapi.SelfServiceActionExecutor;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.Collator;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class PPEHandler {
   private static Logger logger = Logger.getLogger(PPEHandler.class.getName());
   private static final String ENCRYPT_TYPE = "SHA-512";
   public static final int MAX_PASSWORDS = 24;
   public static final String HIBP = "HIBP";
   private static final String PPE_FORCED_IN_GINA_FLAG = "7";
   public static final String FORCE_LEVEL = "FORCE_LEVEL";
   public static final String ENFORCE_LOGIN_PPE = "ENFORCE_LOGIN_PPE";
   public static final String SHOW_POLICY_REQUIREMENTS = "SHOW_POLICY_REQUIREMENTS";
   public static final String PASSWORD_HISTORY = "PASSWORD_HISTORY";
   public static final String MACHINE_LOGIN_SCENARIO = "MACHINE_LOGIN";
   public static final String CHANGE_PWD_SCENARIO = "CHANGE_PWD";
   public static final String PWD_VERIFICATION_SCENARIO = "pwdVerificationScenario";
   public static final String PASSWORD_POLICY_TABLE = "SSPPasswordPolicy";
   public static final String PPE_PARAMS_TABLE = "SSPPpeParams";
   public static final String[] PPE_PARAMS_LDAP_KEYS = new String[]{"sAMAccountName", "displayName"};
   public static final String PPE_PARAMS_NAME = "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE";
   private static final String HIBP_URL = "https://api.pwnedpasswords.com/range/";
   public static String[] ruleNames = new String[]{
      "MIN_LEN",
      "MAX_LEN",
      "NO_OF_SPL_CHARS",
      "START_WITH_ALPHA",
      "UPPER_CASE",
      "LOWER_CASE",
      "NUMERAL_REQ",
      "PALINDROME_REQ",
      "PREVENT_REPEATED_CHARS",
      "PREVENT_CHARS_FRM_NAME",
      "EXCLUDED_WORDS",
      "INCREMENTAL_PWD",
      "DICTIONARY",
      "UNICODE_CHARS",
      "PASS_PHRASE_LENGTH",
      "DISALLOW_DIGIT_AS_LAST_CHAR",
      "REGEX"
   };

   public static void getPasswordPolicyDetails(Long policyId, JSONObject pwdpolicyData) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPPasswordPolicy");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               if (row != null) {
                  List columnList = row.getColumns();
                  String lN = (String)row.get("LEVEL_NAME");

                  for (int j = 0; j < columnList.size(); j++) {
                     String column = (String)columnList.get(j);
                     String value = row.get(column) != null ? row.get(column).toString() : "";
                     if (column.equalsIgnoreCase("POLICY_ID")) {
                        pwdpolicyData.put("POLICY_ID", value);
                     } else {
                        pwdpolicyData.put(column + "_" + lN, value);
                     }
                  }
               }
            }
         }

         pwdpolicyData.put("PASS_HIS_MAX", 24);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception at getPasswordPolicyDetails - " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static ArrayList getDictFiles() {
      ArrayList<String> dictFiles = new ArrayList<>();
      String dictDir = System.getProperty("user.dir")
         + File.separator
         + ".."
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "resources"
         + File.separator
         + "dictionaries"
         + File.separator;
      File folder = new File(dictDir);
      File[] listOfFiles = folder.listFiles();

      for (int i = 0; i < listOfFiles.length; i++) {
         dictFiles.add(listOfFiles[i].getName());
      }

      return dictFiles;
   }

   public static void getCustomMsgText(Long policyId, String platform, JSONObject pwdpolicyData) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      getCustomMsgText(policyId, platform, pwdpolicyData, rb);
   }

   public static void getCustomMsgText(Long policyId, String platform, JSONObject pwdpolicyData, ADSSPResourceBundle rb, JSONObject requestObject) {
      try {
         String[] newRuleNames = ruleNames;
         String appVersion = requestObject.optString("APP_VERSION");
         if (requestObject.optBoolean("IS_NATIVE_APP") && appVersion != null && !MobileUtil.isThisFeatureSupported(requestObject, 173L, 167L)) {
            newRuleNames = new String[]{
               "MIN_LEN",
               "MAX_LEN",
               "NO_OF_SPL_CHARS",
               "START_WITH_ALPHA",
               "UPPER_CASE",
               "LOWER_CASE",
               "NUMERAL_REQ",
               "PALINDROME_REQ",
               "PREVENT_REPEATED_CHARS",
               "PREVENT_CHARS_FRM_NAME",
               "EXCLUDED_WORDS",
               "INCREMENTAL_PWD",
               "DICTIONARY",
               "UNICODE_CHARS",
               "PASS_PHRASE_LENGTH",
               "DISALLOW_DIGIT_AS_LAST_CHAR"
            };
         }

         getCustomMsgText(policyId, platform, pwdpolicyData, rb, newRuleNames);
         reorderPriority(pwdpolicyData, newRuleNames);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getCustomMsgText", (Throwable)var7);
      }
   }

   private static void reorderPriority(JSONObject pwdpolicyData, String[] newRuleNames) {
      int newPriority = 0;
      JSONArray priorityArray = new JSONArray();

      for (int i = 0; i < newRuleNames.length; i++) {
         String rulePriority = pwdpolicyData.optString(ruleNames[i] + "_POS_M");
         if (!rulePriority.equals("-1")) {
            int priority = Integer.parseInt(rulePriority);
            priorityArray.put(priority, ruleNames[i] + "_POS_M");
         }
      }

      for (int ix = 0; ix < priorityArray.length(); ix++) {
         String rulePriority = priorityArray.optString(ix, null);
         if (rulePriority != null) {
            pwdpolicyData.put(rulePriority, String.valueOf(newPriority++));
         }
      }
   }

   public static void getCustomMsgText(Long policyId, String platform, JSONObject pwdpolicyData, ADSSPResourceBundle rb, String[] ruleNames) {
      try {
         String[] platforms = new String[0];
         if (platform.equals("ALL")) {
            platforms = new String[]{"WEB", "MOB", "GINA"};
         } else if (platform.equals("GINA")) {
            platforms = new String[]{"GINA"};
         } else if (platform.equals("WEB")) {
            platforms = new String[]{"WEB"};
         } else if (platform.equals("MOB")) {
            platforms = new String[]{"MOB"};
         }

         String[] ppeFailureMsgs = new String[]{
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_min_pwd_len",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_max_pwd_len",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_spl_ch",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_start_alph",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_upper_case",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_lower_case",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_use_num",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_palindrome",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_pre_same_ch",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_pre_ch_frm_name",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_exclude_words",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_inc_pwd",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_dict",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_unic_chars",
            "",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_last_digit",
            "adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_regex"
         };
         Criteria cri = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), policyId, 0);
         DataObject dataobj = CommonUtil.getPersistence().get("SSPPPECustomizedRules", cri);
         DataObject data_object = CommonUtil.getPersistence().get("SSPPPEDefaultRules", (Criteria)null);

         for (int k = 0; k < platforms.length; k++) {
            for (int l = 0; l < ruleNames.length; l++) {
               if (!dataobj.isEmpty()) {
                  Criteria criteria = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), policyId, 0);
                  criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "PLATFORM"), platforms[k], 0);
                  criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "RULE_NAME"), ruleNames[l], 0);
                  Row row = dataobj.getRow("SSPPPECustomizedRules", criteria);
                  String ruleValue;
                  String pri;
                  if (row != null && row.get("RULE_VALUE") != null) {
                     ruleValue = rb.getString((String)row.get("RULE_VALUE"));
                     pri = (String)row.get("PRIORITY");
                  } else {
                     Criteria criteria1 = new Criteria(Column.getColumn("SSPPPEDefaultRules", "PLATFORM"), platforms[k], 0);
                     criteria1 = criteria1.and(Column.getColumn("SSPPPEDefaultRules", "RULE_NAME"), ruleNames[l], 0);
                     Row row1 = data_object.getRow("SSPPPEDefaultRules", criteria1);
                     ruleValue = rb.getString((String)row1.get("RULE_VALUE"));
                     pri = "-1";
                  }

                  if ("GINA".equalsIgnoreCase(platforms[k])) {
                     String firstWord = ruleValue.length() > 29 ? ruleValue.substring(0, 29) : ruleValue;
                     boolean containsSpace = firstWord.contains(" ");
                     if (!containsSpace && firstWord.length() == 29) {
                        ruleValue = firstWord.substring(0, 28) + " " + firstWord.substring(28) + ruleValue.substring(29, ruleValue.length());
                     }
                  }

                  pwdpolicyData.put(ruleNames[l] + "_" + platforms[k], ruleValue);
                  pwdpolicyData.put(ruleNames[l] + "_POS_" + platforms[k].substring(0, 1), pri);
               } else {
                  Criteria criteriax = new Criteria(Column.getColumn("SSPPPEDefaultRules", "PLATFORM"), platforms[k], 0);
                  criteriax = criteriax.and(Column.getColumn("SSPPPEDefaultRules", "RULE_NAME"), ruleNames[l], 0);
                  Row rowx = data_object.getRow("SSPPPEDefaultRules", criteriax);
                  pwdpolicyData.put(ruleNames[l] + "_" + platforms[k], rb.getString((String)rowx.get("RULE_VALUE")));
                  pwdpolicyData.put(ruleNames[l] + "_POS_" + platforms[k].substring(0, 1), (String)rowx.get("PRIORITY"));
               }

               if (platforms[k].equalsIgnoreCase("GINA")) {
                  pwdpolicyData.put(ruleNames[l] + "_" + platforms[k] + "_FAIL_MSG", rb.getString(ppeFailureMsgs[l]));
               }
            }
         }

         if (pwdpolicyData.length() != 0 && platform.equals("GINA")) {
            pwdpolicyData.put("RESTRICTED_PATTERNS_TEXT_G", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_exclude_words_header"));
            pwdpolicyData.put("RESTRICTED_PATTERNS_PPEPOPUP_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_restricted_patterns_text"));
            pwdpolicyData.put("PPEPOPUP_TITLE_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_title"));
            pwdpolicyData.put("PPEPOPUP_BUTTON_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_button_text"));
            pwdpolicyData.put("PPE_FAILURE_HEADING_G", rb.getString("adssp.config.management.gina.ppe_failure_message_heading"));
            pwdpolicyData.put("PPE_COMMON_FAILURE_HEADING_G", rb.getString("adssp.error.native.reset.password_policy_message"));
            pwdpolicyData.put("START_WITH_ALPHA_UPPERCASE_G", rb.getString("adssp.config.pwd_policy_enforcer.an_uppercase_alphabet"));
            pwdpolicyData.put("START_WITH_ALPHA_LOWERCASE_G", rb.getString("adssp.config.pwd_policy_enforcer.a_lowercase_alphabet"));
            pwdpolicyData.put("START_WITH_ALPHA_SPL_CHAR_G", rb.getString("adssp.config.pwd_policy_enforcer.a_special_character"));
            pwdpolicyData.put("START_WITH_ALPHA_NUMBER_G", rb.getString("adssp.config.pwd_policy_enforcer.a_number"));
            pwdpolicyData.put("PPE_MESSAGE_SEPARATOR_G", rb.getString("adssp.config.management.gina.ppe.or"));
            pwdpolicyData.put("HIBP_ERR_MESSAGE_G", rb.getString("adssp.admin.integration.status_msg.hibp"));
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception at getCustomMsgText - " + var18.getMessage(), (Throwable)var18);
      }
   }

   public static void getCustomMsgText(Long policyId, String platform, JSONObject pwdpolicyData, ADSSPResourceBundle rb) {
      getCustomMsgText(policyId, platform, pwdpolicyData, rb, ruleNames);
   }

   public static JSONObject getDefaultCustomMsg(String platform) {
      JSONObject defaultCustomMsg = new JSONObject();

      try {
         DataObject data_object = CommonUtil.getPersistence().get("SSPPPEDefaultRules", (Criteria)null);

         for (int l = 0; l < ruleNames.length; l++) {
            Criteria criteria = new Criteria(Column.getColumn("SSPPPEDefaultRules", "PLATFORM"), platform, 0);
            criteria = criteria.and(Column.getColumn("SSPPPEDefaultRules", "RULE_NAME"), ruleNames[l], 0);
            Row row = data_object.getRow("SSPPPEDefaultRules", criteria);
            defaultCustomMsg.put(ruleNames[l] + "_" + platform, (String)row.get("RULE_VALUE"));
            defaultCustomMsg.put(ruleNames[l] + "_POS_" + platform.substring(0, 1), (String)row.get("PRIORITY"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception at getDefaultCustomMsg - " + var6.getMessage(), (Throwable)var6);
      }

      return defaultCustomMsg;
   }

   private static String validateExcludedWords(String excludedWords) throws ADSSPException {
      StringBuilder validatedExcludedWords = null;
      if (excludedWords == null) {
         return null;
      } else {
         String separator = ",";
         validatedExcludedWords = new StringBuilder();
         String[] excludedWordParts = excludedWords.split(",");

         for (String wordPart : excludedWordParts) {
            boolean isWordEmpty = wordPart.trim().equals("");
            if (!isWordEmpty) {
               if (wordPart.length() >= 127) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.restricted_patterns_words_length");
               }

               if (validatedExcludedWords.length() == 0) {
                  validatedExcludedWords.append(wordPart);
               } else {
                  validatedExcludedWords.append(separator).append(wordPart);
               }
            }
         }

         return validatedExcludedWords.toString();
      }
   }

   public static JSONObject savePPEValues(Long policyId, JSONObject ppeParams) {
      JSONObject resultJSON = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "0", 1));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPasswordPolicy", c);
         if (!dataobject.isEmpty() && !"SystemPolicy".equalsIgnoreCase(PolicyHandler.getPolicyName(policyId))) {
            Row row = dataobject.getFirstRow("SSPPasswordPolicy");
            row.set("FORCE_LEVEL", "0");
            dataobject.updateRow(row);
            CommonUtil.getPersistence().update(dataobject);
         }

         String pLevel = ppeParams.optString("PLEVEL", null);
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), pLevel, 0));
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
         Row r = obj.getFirstRow("SSPPasswordPolicy");
         if (pLevel.equals("Custom")) {
            r.set("MIN_LEN", ppeParams.getLong("MIN"));
            r.set("MAX_LEN", ppeParams.getLong("MAX"));
            r.set("NO_OF_SPL_CHARS", ppeParams.getLong("SPL_CHAR"));
            r.set("START_WITH_ALPHA", ppeParams.getLong("ALPHA"));
            r.set("UPPER_CASE", ppeParams.getLong("UPP_CASE"));
            r.set("LOWER_CASE", ppeParams.getLong("LOW_CASE"));
            r.set("NUMERAL_REQ", ppeParams.getLong("NUMERAL"));
            r.set("PALINDROME_REQ", ppeParams.getLong("PAL"));
            r.set("PREVENT_REPEATED_CHARS", ppeParams.getLong("REP_CHARS"));
            r.set("PREVENT_CHARS_FRM_NAME", ppeParams.getLong("CHARS_FRM_NAME"));
            r.set("EXCLUDED_WORDS", validateExcludedWords(ppeParams.optString("EXCLUDED", null)));
            r.set("REGEX", ppeParams.optString("REGEX"));
            r.set("SHOW_POLICY_REQUIREMENTS", ppeParams.getLong("SHOW_POLICY"));
            r.set("MIN_REQUIREMENTS", ppeParams.getLong("MIN_COND"));
            r.set("PASS_PHRASE_LENGTH", ppeParams.getLong("PASS_PH_MIN"));
            r.set("UNICODE_CHARS", ppeParams.getLong("UNICODE_CHARS"));
            r.set("INCREMENTAL_PWD", ppeParams.getLong("INC_PWD"));
            r.set("DICTIONARY", ppeParams.optString("DIC_VALUE", null));
            r.set("DICT_WORDS_CONTAINS", ppeParams.optString("DICT_WORDS_CONTAINS", null));
            r.set("PASSWORD_HISTORY", ppeParams.getLong("PWD_HIS"));
            r.set("DISALLOW_DIGIT_AS_LAST_CHAR", ppeParams.getLong("DIGIT_AS_LAST"));
         }

         String ginaEnforce = ppeParams.optString("GINA_ENFORCE", null);
         String webEnforce = ppeParams.optString("WEB_ENFORCE", null);
         String mobileEnforce = ppeParams.optString("MOB_ENFORCE", null);
         String s = webEnforce + ginaEnforce + mobileEnforce;
         int force = Integer.parseInt(s, 2);
         r.set("FORCE_LEVEL", Integer.toString(force));
         obj.updateRow(r);
         CommonUtil.getPersistence().update(obj);
         if (ginaEnforce.equals("1")) {
            resultJSON.put("sSTATUS", "adssp.common.text.success_update_enforced_ppe_in_gina");
         } else {
            resultJSON.put("sSTATUS", "adssp.common.text.success_update");
         }
      } catch (ADSSPException var14) {
         logger.log(Level.SEVERE, "Exception occurred in savePPEValues :: " + var14.getMessage(), (Throwable)var14);
         resultJSON.put("eSTATUS", var14.getMessage());
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception occurred in savePPEValues :: " + var15.getMessage(), (Throwable)var15);
         resultJSON.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      return resultJSON;
   }

   private static Boolean isCustomMsgModified(Long policyId, String[] platforms, String[] ruleNames, JSONObject customMsg, ADSSPResourceBundle rb) throws ADSSPException {
      try {
         Collator collator = Collator.getInstance(rb.getLocale());
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0));
         JSONObject policyDetails = DBUtil.getRowData("SSPPasswordPolicy", crit);

         for (int i = 0; i < platforms.length; i++) {
            JSONObject defaultCustomMsgDetails = getDefaultCustomMsg(platforms[i]);

            for (int j = 0; j < ruleNames.length; j++) {
               String ruleIdentification = ruleNames[j] + "_" + platforms[i];
               String ruleMsgFromClient = customMsg.optString(ruleIdentification);
               if (StringUtil.isEmpty(ruleMsgFromClient)) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.fill_all_fields");
               }

               String defaultCustomMsgKey = defaultCustomMsgDetails.optString(ruleIdentification);
               String ruleValue = String.valueOf(policyDetails.has(ruleNames[j]) ? policyDetails.opt(ruleNames[j]) : "");
               String defaultCustomMsg = rb.getString(defaultCustomMsgKey);
               String escapedRuleVal = Matcher.quoteReplacement(ruleValue);
               if (ruleValue != null) {
                  defaultCustomMsg = defaultCustomMsg.replaceAll("\\{0\\}", escapedRuleVal);
               }

               ruleMsgFromClient = ruleMsgFromClient.replaceAll("\\{0\\}", escapedRuleVal);
               customMsg.put(ruleIdentification + "_default", defaultCustomMsgKey);
               if (collator.compare(defaultCustomMsg.trim(), ruleMsgFromClient.trim()) != 0) {
                  return true;
               }
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception while saving custom message ::" + var17.getMessage(), (Throwable)var17);
         throw new ADSSPException(
            var17.getMessage().equalsIgnoreCase("adssp.config.pwd_policy_enforcer.fill_all_fields")
               ? "adssp.config.pwd_policy_enforcer.fill_all_fields"
               : "adssp.config.pwd_policy_enforcer_technician.curly_braces"
         );
      }

      return false;
   }

   public static JSONObject savePPECustomMessage(Long policyId, JSONObject customMsg, JSONObject priorityObj, ADSSPResourceBundle rb) {
      JSONObject resultJSON = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), policyId, 0);
         DataObject dataobj = CommonUtil.getPersistence().get("SSPPPECustomizedRules", cri);
         DataObject data_object = CommonUtil.getPersistence().get("SSPPPECustomizedRules", cri);
         String[] platforms = new String[]{"WEB", "MOB", "GINA"};
         Boolean isCustomMsgModified = isCustomMsgModified(policyId, platforms, ruleNames, customMsg, rb);
         int flag = 0;

         for (int i = 0; i < platforms.length; i++) {
            for (int j = 0; j < ruleNames.length; j++) {
               Criteria criteria = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), policyId, 0);
               criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "PLATFORM"), platforms[i], 0);
               criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "RULE_NAME"), ruleNames[j], 0);
               Row row = dataobj.getRow("SSPPPECustomizedRules", criteria);
               if (row == null) {
                  row = new Row("SSPPPECustomizedRules");
                  flag = 1;
               }

               row.set("PLATFORM", platforms[i]);
               row.set("RULE_NAME", ruleNames[j]);
               row.set("POLICY_ID", policyId);
               String customizedRuleMsg = customMsg.optString(ruleNames[j] + "_" + platforms[i]);
               if (customizedRuleMsg != null && "" != customizedRuleMsg) {
                  row.set("RULE_VALUE", isCustomMsgModified ? customizedRuleMsg : customMsg.get(ruleNames[j] + "_" + platforms[i] + "_default"));
               }

               row.set("PRIORITY", priorityObj.optString(ruleNames[j] + "_POS_" + platforms[i]));
               if (flag == 1) {
                  flag = 0;
                  data_object.addRow(row);
               } else {
                  data_object.updateRow(row);
               }
            }
         }

         CommonUtil.getPersistence().update(data_object);
         resultJSON.put("sSTATUS", "success");
      } catch (ADSSPException var16) {
         resultJSON.put("eSTATUS", var16.getMessage());
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception at savePPECustomMessage - " + var17.getMessage(), (Throwable)var17);
         resultJSON.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      return resultJSON;
   }

   public static void deleteDict(String dictToDelete) throws ADSSPException {
      try {
         String dictFilePath = System.getProperty("user.dir")
            + File.separator
            + ".."
            + File.separator
            + "webapps"
            + File.separator
            + "adssp"
            + File.separator
            + "resources"
            + File.separator
            + "dictionaries"
            + File.separator
            + dictToDelete;
         File file = new File(dictFilePath);
         if (!FileUtil.isWritePermitted(file.getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.PASSWORD_POLICY_ENFORCER)) {
            throw new ADSSPException("adssp.common.error.access_denied");
         }

         file.delete();
         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "DICTIONARY"), dictToDelete, 12);
         Object dict = null;
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", criteria);
         Iterator it = dObj.getRows("SSPPasswordPolicy");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            dict = (String)row.get("DICTIONARY");
            if (dict.equals(dictToDelete)) {
               row.set("DICTIONARY", "-1");
            } else if (dict.contains("," + dictToDelete + ",")) {
               row.set("DICTIONARY", dict.replaceAll("," + dictToDelete + ",", ","));
            } else if (dict.startsWith(dictToDelete + ",")) {
               row.set("DICTIONARY", dict.replaceAll(dictToDelete + ",", ""));
            } else if (dict.endsWith("," + dictToDelete)) {
               row.set("DICTIONARY", dict.substring(0, dict.length() - (dictToDelete.length() + 1)));
            }

            dObj.updateRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (ADSSPException var8) {
         logger.log(Level.SEVERE, "ADSSP exception while deleting the dictionary file ::" + var8.getMessage(), (Throwable)var8);
         throw var8;
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception at deleteDict - " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void deleteAllDictsForDomain(String domainName) {
      try {
         new ArrayList();
         ArrayList policyIds = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getAllPolicyIdsForDomain(domainName);

         for (int i = 0; i < policyIds.size(); i++) {
            deleteAllDictsForPolicy((Long)policyIds.get(i));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at deleteAllDictsForDomain - " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void deleteAllDictsForPolicy(Long policyId) {
      String dictDir = System.getProperty("user.dir")
         + File.separator
         + ".."
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "resources"
         + File.separator
         + "dictionaries"
         + File.separator;

      try {
         File folder = new File(dictDir);
         File[] listOfFiles = folder.listFiles();

         for (int i = 0; i < listOfFiles.length; i++) {
            String[] temp = listOfFiles[i].toString().split("\\\\");
            String dictFileName = temp[temp.length - 1];
            String dic = dictFileName.substring(0, dictFileName.length() - 4);
            dic = dic.substring(dic.lastIndexOf("_") + 1);
            if (dic.equals(Long.toString(policyId))) {
               listOfFiles[i].delete();
               if (ClusterUtil.isClusteringEnabled()) {
                  deleteDictInCluster(dictFileName);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception at deleteAllDictsForPolicy - " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static String getDictWords(JSONObject fields, boolean getEscapedDictWords) {
      StringBuilder sb = new StringBuilder();
      String words = "";

      try {
         String dictFiles = fields.optString("DICTIONARY_Custom", null);
         if (dictFiles.equals("-1")) {
            return "";
         }

         String[] dictFilesArray = dictFiles.split(",");

         for (String dictFile : dictFilesArray) {
            String dictDir = System.getProperty("user.dir")
               + File.separator
               + ".."
               + File.separator
               + "webapps"
               + File.separator
               + "adssp"
               + File.separator
               + "resources"
               + File.separator
               + "dictionaries"
               + File.separator;
            String fileName = dictDir + dictFile;
            BufferedReader br = new BufferedReader(new FileReader(fileName));

            for (String line = br.readLine(); line != null; line = br.readLine()) {
               sb.append(line);
               sb.append("||");
            }

            br.close();
         }

         words = sb.toString();
         if (getEscapedDictWords) {
            words = words.replaceAll("\\\\", "\\\\\\\\");
            words = words.replaceAll("\\\"", "\\\\\\\"");
            words = words.replaceAll(",$", "");
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception at getDictWords - " + var14.getMessage(), (Throwable)var14);
      }

      return words;
   }

   public static boolean isForceCpEnabledForUsageScenario(HttpServletRequest request, long policyId) {
      Integer loginScenarioBitVal = 0;
      if (com.manageengine.adssp.server.mobile.MobileUtil.isNativeApp(request)) {
         loginScenarioBitVal = PPEHandler.EnforceLoginPPEScenario.MOBILE_APP_LOGIN.getBitValue();
      } else if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileForward(request)) {
         loginScenarioBitVal = PPEHandler.EnforceLoginPPEScenario.MOBILE_SITE_LOGIN.getBitValue();
      } else {
         loginScenarioBitVal = PPEHandler.EnforceLoginPPEScenario.WEB_PORTAL_LOGIN.getBitValue();
      }

      return isForceCpEnabledForUsageScenario(loginScenarioBitVal, policyId);
   }

   public static boolean isForceCpEnabledForUsageScenario(int loginScenarioBitVal, long policyId) {
      DataSet dataSet = null;
      Connection connection = null;

      boolean var10;
      try {
         LicenseManager licenseManager = LicenseManager.getInstance();
         if (!licenseManager.isTrial() && (!licenseManager.isProfessional() || licenseManager.isFree()) && policyId != -1L) {
            return false;
         }

         SelectQuery ppeSelectQuery = new SelectQueryImpl(new Table("SSPPasswordPolicy"));
         Criteria ppeCriteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0, true);
         ppeCriteria = ppeCriteria.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "0", 1));
         if (policyId != -1L) {
            ppeCriteria = ppeCriteria.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0));
         }

         Column enforceLoginPpeColumn = Column.createFunction(
            "AND_OPERATOR", new Object[]{Column.getColumn("SSPPasswordPolicy", "ENFORCE_LOGIN_PPE"), loginScenarioBitVal}
         );
         enforceLoginPpeColumn.setType(4);
         ppeSelectQuery.addSelectColumn(enforceLoginPpeColumn);
         ppeCriteria = ppeCriteria.and(new Criteria(enforceLoginPpeColumn, 0, 1));
         ppeSelectQuery.setCriteria(ppeCriteria);
         RelationalAPI ppeRelationalAPI = RelationalAPI.getInstance();
         connection = ppeRelationalAPI.getConnection();
         dataSet = ppeRelationalAPI.executeQuery(ppeSelectQuery, connection);
         var10 = dataSet.next();
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception at  - " + var14.getMessage(), (Throwable)var14);
         return false;
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return var10;
   }

   public static JSONObject validatePasswordPolicy(String pwd, String oldPwd, long policyId, String loginName) throws Exception {
      boolean isPPESatisfied = false;
      boolean isHIBPSatified = false;
      String statusMsg = "adssp.error.reset.server_side_validation_failed";
      JSONObject result = new JSONObject();

      try {
         result = validatePasswordPolicy(policyId, pwd, oldPwd, loginName);
         isPPESatisfied = (Integer)result.get("isFailed") == 0;
         if (isPPESatisfied) {
            isHIBPSatified = !hibpCheck(pwd);
            if (!isHIBPSatified) {
               statusMsg = "adssp.admin.integration.status_msg.hibp";
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception at validatePasswordPolicy - " + var10.getMessage(), (Throwable)var10);
      }

      result.put("isHIBPSatified", isHIBPSatified);
      result.put("isPPESatisfied", isPPESatisfied);
      result.put("pwdCheckResult", isHIBPSatified && isPPESatisfied);
      result.put("statusMsg", statusMsg);
      return result;
   }

   public static JSONObject getPwdPolicyResultForAgent(String pwd, String oldPwd, long policyId, String loginName, HttpServletRequest request) throws Exception {
      JSONObject result = new JSONObject();
      String ret = "";
      Boolean isHIBPSatified = true;

      try {
         String userAgent = request.getHeader("User-Agent");
         String version = request.getParameter("Version");
         if (getPwdPolicyForAgent(policyId) != null) {
            if ((
                  !userAgent.equalsIgnoreCase("ADSSPClientSoftware")
                     || version == null
                     || !LogonAgentInstallationHandler.isAgentVersionSupported(LogonAgentInstallationHandler.parseAgentVersion(version), new int[]{5, 3, 0})
               )
               && !userAgent.equalsIgnoreCase("PwdSyncAgent")) {
               result = validatePasswordPolicy(loginName, pwd, oldPwd, policyId);
            } else {
               result = validatePasswordPolicy(pwd, oldPwd, policyId, loginName);
            }
         } else {
            isHIBPSatified = !hibpCheck(pwd);
            result.put("isHIBPSatified", isHIBPSatified);
            result.put("isPPESatisfied", true);
            result.put("pwdCheckResult", isHIBPSatified);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception at getPwdPolicyResultForAgent - " + var11.getMessage(), (Throwable)var11);
      }

      return result;
   }

   public static void enforceCPForMachine(String loginName, String domainName, String objectSID, long policyId) {
      try {
         logger.log(Level.INFO, "PPEHandler ::  enforceCPForMachine: UMCP enable start");
         String updateInAllDCs = MFAUtil.getRequiredPCValue(policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
         SelfServiceActionExecutor.changePwdAtNextLogon(domainName, 1L, loginName, objectSID, updateInAllDCs);
         logger.log(Level.INFO, "PPEHandler ::  enforceCPForMachine: UMCP enable end");
      } catch (Exception var6) {
         logger.log(Level.INFO, "PPEHandler ::  enforceCPForMachine: Exception occurred in Enable UMCP - ", (Throwable)var6);
      }
   }

   public static String getPasswordPolicy(Long policyId, JSONObject pwdPolicy) {
      String forcedLevel = "Strong";

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPPasswordPolicy");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               if (row != null) {
                  List columnList = row.getColumns();
                  String lN = (String)row.get("LEVEL_NAME");

                  for (int j = 0; j < columnList.size(); j++) {
                     String column = (String)columnList.get(j);
                     String value = row.get(column) != null ? row.get(column).toString() : "";
                     pwdPolicy.put(column + "_" + lN, value);
                     if (column.equals("FORCE_LEVEL") && !value.equals("0") && !value.equals("000")) {
                        forcedLevel = lN;
                     }
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception at getPasswordPolicy - " + var12.getMessage(), (Throwable)var12);
      }

      return forcedLevel;
   }

   public static JSONObject setCNSCount(String pwd) throws Exception {
      JSONObject charCount = new JSONObject();
      long lower = 0L;
      long upper = 0L;
      long num = 0L;
      long unic = 0L;
      long spl = 0L;

      for (int i = 0; i < pwd.length(); i++) {
         if (pwd.charAt(i) <= 'z' && pwd.charAt(i) >= 'a') {
            lower++;
         } else if (pwd.charAt(i) <= 'Z' && pwd.charAt(i) >= 'A') {
            upper++;
         } else if (pwd.charAt(i) <= '9' && pwd.charAt(i) >= '0') {
            num++;
         } else if ((pwd.charAt(i) > '/' || pwd.charAt(i) < ' ')
            && (pwd.charAt(i) > '@' || pwd.charAt(i) < ':')
            && (pwd.charAt(i) > '`' || pwd.charAt(i) < '[')
            && (pwd.charAt(i) > '~' || pwd.charAt(i) < '{')) {
            if (pwd.charAt(i) > 127) {
               unic++;
            }
         } else {
            spl++;
         }
      }

      charCount.put("lower", lower);
      charCount.put("upper", upper);
      charCount.put("numbers", num);
      charCount.put("unicode", unic);
      charCount.put("specialchars", spl);
      return charCount;
   }

   public static JSONObject validatePrivacySettingsPassword(String reportPassword) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject result = new JSONObject();
      Long minLen = 8L;
      Long maxLen = 16L;
      Long noOfSplCh = 0L;
      Long noOfUpperCase = 0L;
      Long noOfLowerCase = 0L;
      Long isNumReq = 0L;
      Long isPreRepCh = 2L;
      Long unic = 0L;
      JSONObject charCount = setCNSCount(reportPassword);
      noOfLowerCase = (Long)charCount.get("lower");
      noOfUpperCase = (Long)charCount.get("upper");
      isNumReq = (Long)charCount.get("numbers");
      noOfSplCh = (Long)charCount.get("specialchars");
      unic = (Long)charCount.get("unicode");
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_min_len"), 8), reportPassword.length() < minLen);
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_max_len"), 16), reportPassword.length() > maxLen);
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_no_of_spl_chars"), 1), noOfSplCh < 1L);
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_upper_case"), 1), noOfUpperCase < 1L);
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_lower_case"), 1), noOfLowerCase < 1L);
      result.put(MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_number"), 1), isNumReq < 1L);
      result.put(rb.getString("adssp.config.pwd_policy_enforcer.default_text_palindrome"), isPalindrome(reportPassword));
      result.put(
         MessageFormat.format(rb.getString("adssp.config.pwd_policy_enforcer.default_text_character_repetition"), 2),
         isCharsRepeated(reportPassword, isPreRepCh)
      );
      result.put(rb.getString("adssp.config.pwd_policy_enforcer.default_text_no_unicode"), unic >= 1L);
      return result;
   }

   public static JSONObject validatePasswordPolicy(Long policyId, String pwd, String oldPwd, String loginName) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject condresult = new JSONObject();

      try {
         boolean passPhMinLenFlag = false;
         boolean isForcedFlag = false;
         int rating = 1;
         String[] pPAs = new String[]{
            "MIN_LEN",
            "MAX_LEN",
            "NO_OF_SPL_CHARS",
            "EXCLUDED_WORDS",
            "START_WITH_ALPHA",
            "UPPER_CASE",
            "LOWER_CASE",
            "NUMERAL_REQ",
            "PALINDROME_REQ",
            "PREVENT_REPEATED_CHARS",
            "PREVENT_CHARS_FRM_NAME",
            "DICTIONARY",
            "UNICODE_CHARS",
            "INCREMENTAL_PWD",
            "PASSWORD_HISTORY",
            "DISALLOW_DIGIT_AS_LAST_CHAR",
            "REGEX"
         };
         JSONObject fields = new JSONObject();
         getPasswordPolicy(policyId, fields);
         Long lower = 0L;
         Long upper = 0L;
         Long num = 0L;
         Long spl = 0L;
         Long unic = 0L;
         JSONObject charCount = setCNSCount(pwd);
         lower = (Long)charCount.get("lower");
         upper = (Long)charCount.get("upper");
         num = (Long)charCount.get("numbers");
         unic = (Long)charCount.get("unicode");
         spl = (Long)charCount.get("specialchars");
         String[] levels = new String[]{"Custom", "Strong", "Good", "Weak", "Too Short"};

         for (int l = 0; l < levels.length; l++) {
            String level = levels[l];
            long isForced = Long.parseLong((String)fields.get("FORCE_LEVEL_" + level));
            if (isForced != 0L) {
               isForcedFlag = true;
               level = "_" + level;
               int ind = 0;
               long minLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long maxLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long noOfSplCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               String exWords = (String)fields.get(pPAs[ind++] + level);
               int isStWAlpha = Integer.parseInt((String)fields.get(pPAs[ind++] + level));
               long isUpperCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isLowerCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isNumReq = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPalAva = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPreRepCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPreChFName = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long passPhMinLen = Long.parseLong((String)fields.get("PASS_PHRASE_LENGTH_Custom"));
               String dict = (String)fields.get(pPAs[ind++] + level);
               long unicodeChars = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long incremental = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long pwdHistory = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long lastDigit = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               String regexPattern = (String)fields.get(pPAs[ind++] + level);
               long noOfCond = Long.parseLong((String)fields.get("MIN_REQUIREMENTS_Custom"));
               long condCount = 0L;
               long flag = 0L;
               boolean splRule = false;
               if (passPhMinLen <= pwd.length() && passPhMinLen != 0L) {
                  condresult.put("passPhMinLen", 1);
                  passPhMinLenFlag = true;
               } else {
                  condresult.put("passPhMinLen", 0);
               }

               if (minLen != 0L) {
                  if (pwd.length() >= minLen) {
                     condCount++;
                     condresult.put("minLen", 1);
                  } else {
                     flag++;
                     condresult.put("minLen", 0);
                  }
               }

               if (maxLen != -1L) {
                  if (pwd.length() <= maxLen) {
                     condCount++;
                     condresult.put("maxLen", 1);
                  } else {
                     flag++;
                     condresult.put("maxLen", 0);
                  }
               }

               if (noOfSplCh != 0L) {
                  if (spl >= noOfSplCh) {
                     condCount++;
                     condresult.put("noOfSplCh", 1);
                  } else {
                     flag++;
                     condresult.put("noOfSplCh", 0);
                  }
               }

               if (!exWords.equals("")) {
                  if (!isExWordsAva(pwd, exWords)) {
                     condresult.put("exWords", 1);
                  } else {
                     splRule = true;
                     condresult.put("exWords", 0);
                  }
               }

               if (isStWAlpha != 0) {
                  if (isPwdStWAlpha(pwd, isStWAlpha)) {
                     condCount++;
                     condresult.put("isStWAlpha", 1);
                  } else {
                     flag++;
                     condresult.put("isStWAlpha", 0);
                  }
               }

               if (isUpperCase != 0L) {
                  if (upper >= isUpperCase) {
                     condCount++;
                     condresult.put("isUpperCase", 1);
                  } else {
                     flag++;
                     condresult.put("isUpperCase", 0);
                  }
               }

               if (isLowerCase != 0L) {
                  if (lower >= isLowerCase) {
                     condCount++;
                     condresult.put("isLowerCase", 1);
                  } else {
                     flag++;
                     condresult.put("isLowerCase", 0);
                  }
               }

               if (isNumReq != 0L) {
                  if (num >= isNumReq) {
                     condCount++;
                     condresult.put("isNumReq", 1);
                  } else {
                     flag++;
                     condresult.put("isNumReq", 0);
                  }
               }

               if (isPalAva == 1L) {
                  if (!isPalindrome(pwd)) {
                     condCount++;
                     condresult.put("isPalAva", 1);
                  } else {
                     flag++;
                     condresult.put("isPalAva", 0);
                  }
               }

               if (isPreRepCh != 0L) {
                  if (!isCharsRepeated(pwd, isPreRepCh)) {
                     condCount++;
                     condresult.put("isPreRepCh", 1);
                  } else {
                     flag++;
                     condresult.put("isPreRepCh", 0);
                  }
               }

               if (isPreChFName != 0L) {
                  if (!pwdContainsName(loginName, pwd, isPreChFName, policyId)) {
                     condCount++;
                     condresult.put("isPreChFName", 1);
                  } else {
                     flag++;
                     condresult.put("isPreChFName", 0);
                  }
               }

               if (!dict.equals("-1")) {
                  if (!dictCheck(pwd, fields)) {
                     condresult.put("dict", 1);
                  } else {
                     splRule = true;
                     condresult.put("dict", 0);
                     String matchedDicWord = "";
                     if (fields.get("matchedDicWord") != null) {
                        matchedDicWord = (String)fields.get("matchedDicWord");
                     }

                     condresult.put("matchedDicWord", matchedDicWord);
                  }
               }

               if (unicodeChars != 0L) {
                  if (unic >= unicodeChars) {
                     condCount++;
                     condresult.put("unicodeChars", 1);
                  } else {
                     flag++;
                     condresult.put("unicodeChars", 0);
                  }
               }

               if (incremental != 0L) {
                  if (!isCharsAvaFrmUN(oldPwd, pwd, incremental)) {
                     condCount++;
                     condresult.put("incremental", 1);
                  } else {
                     flag++;
                     condresult.put("incremental", 0);
                  }
               }

               if (lastDigit != 0L) {
                  if (!isLastCharDigit(pwd, lastDigit)) {
                     condCount++;
                     condresult.put("isLastDigit", 1);
                  } else {
                     flag++;
                     condresult.put("isLastDigit", 0);
                  }
               }

               if (!StringUtil.isEmpty(regexPattern)) {
                  if (StringUtil.validateStringOnRegex(pwd, regexPattern)) {
                     condCount++;
                     condresult.put("isPwdSatisfyRegex", 1);
                  } else {
                     flag++;
                     condresult.put("isPwdSatisfyRegex", 0);
                  }
               }

               if (noOfCond != -1L) {
                  if (condCount >= noOfCond && !splRule) {
                     result.put("isFailed", 0);
                  } else {
                     result.put("isFailed", 1);
                  }
               } else if (!splRule && flag <= 0L) {
                  result.put("isFailed", 0);
               } else {
                  result.put("isFailed", 1);
               }
               break;
            }
         }

         if ("0".equals(result.optString("isFailed"))) {
            rating = 3;
         } else {
            fields.put("POLICY_ID", policyId);
            rating = getRating(loginName, pwd, oldPwd, fields);
         }

         if (passPhMinLenFlag) {
            result.put("isFailed", 0);
         }

         if (!isForcedFlag) {
            result.put("isFailed", 0);
         }

         result.put("condresult", condresult);
         result.put("rating", rating);
         return result;
      } catch (Exception var63) {
         logger.log(Level.SEVERE, "Exception at validatePasswordPolicy - " + var63.getMessage(), (Throwable)var63);
         result.put("isFailed", 1);
         result.put("condresult", condresult);
         result.put("rating", 1);
         return result;
      }
   }

   private static boolean pwdContainsName(String loginName, String pwd, long pwdMatchLimit, Long policyId) {
      boolean isPwdContainsName = isCharsAvaFrmUN(loginName, pwd, pwdMatchLimit);

      try {
         JSONArray ldapList = getPpeParams(policyId, loginName, "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE");

         for (int i = 0; i < ldapList.length(); i++) {
            String ldapAttrVal = (String)ldapList.get(i);
            if (isCharsAvaFrmUN(ldapAttrVal, pwd, pwdMatchLimit)) {
               isPwdContainsName = true;
               break;
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in pwdContainsName", (Throwable)var9);
      }

      return isPwdContainsName;
   }

   public static boolean isExWordsAva(String pwd, String exWords) {
      String[] arr = exWords.split(",");

      for (int i = 0; i < arr.length; i++) {
         if (pwd.toLowerCase().indexOf(arr[i].toLowerCase()) != -1) {
            return true;
         }
      }

      return false;
   }

   public static boolean isPwdStWAlpha(String pwd, int isStWAlpha) {
      Character ch = pwd.charAt(0);
      if ((isStWAlpha & 1) != 0 && ch <= 'Z' && ch >= 'A') {
         return true;
      } else if ((isStWAlpha & 2) != 0 && ch <= 'z' && ch >= 'a') {
         return true;
      } else {
         return (isStWAlpha & 4) == 0 || (ch > '/' || ch < ' ') && (ch > '@' || ch < ':') && (ch > '`' || ch < '[') && (ch > '~' || ch < '{')
            ? (isStWAlpha & 8) != 0 && Character.isDigit(ch)
            : true;
      }
   }

   public static boolean dictCheck(String pwd, JSONObject fields) throws Exception {
      String dictWords = getDictWords(fields, false);
      String[] arr = dictWords.split(Pattern.quote("||"));
      fields.put("matchedDicWord", "");
      if (((String)fields.get("DICT_WORDS_CONTAINS_Custom")).equals("true")) {
         for (int i = 0; i < arr.length; i++) {
            if (arr[i].length() > 0 && pwd.toLowerCase().indexOf(arr[i].toLowerCase()) != -1) {
               fields.put("matchedDicWord", arr[i]);
               return true;
            }
         }
      } else {
         for (int ix = 0; ix < arr.length; ix++) {
            if (arr[ix].length() > 0 && pwd.toLowerCase().equals(arr[ix].toLowerCase())) {
               fields.put("matchedDicWord", arr[ix]);
               return true;
            }
         }
      }

      return false;
   }

   public static boolean isCharsAvaFrmUN(String userName, String pwd, Long isPreChFName) {
      try {
         boolean rep = false;
         String lowerPwd = pwd.toLowerCase();
         String uName = userName.toLowerCase();

         for (int i = 0; i < uName.length(); i++) {
            int condition = isPreChFName.intValue() != -1 ? i + isPreChFName.intValue() : i + uName.length();
            if (condition <= uName.length()) {
               String check = uName.substring(i, condition);
               if (lowerPwd.contains(check)) {
                  rep = true;
                  break;
               }
            }
         }

         return rep;
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception at isCharsAvaFrmUN - " + var9.getMessage(), (Throwable)var9);
         return false;
      }
   }

   public static boolean isCharsRepeated(String pwd, Long isPreRepCh) {
      pwd = pwd.toLowerCase();
      boolean same = false;
      int repCh = isPreRepCh.intValue();
      if (pwd.length() < repCh + 1) {
         return false;
      } else {
         for (int i = 0; i < pwd.length() - repCh; i++) {
            int count = 1;

            for (int j = i; j <= i + repCh && j < pwd.length() - 1 && pwd.charAt(j) == pwd.charAt(j + 1); j++) {
               count++;
            }

            if (count > isPreRepCh) {
               same = true;
            }
         }

         return same;
      }
   }

   public static boolean isPalindrome(String pwd) {
      pwd = pwd.toLowerCase();
      int n = pwd.length();

      for (int i = 0; i < n / 2; i++) {
         if (pwd.charAt(i) != pwd.charAt(n - i - 1)) {
            return false;
         }
      }

      return true;
   }

   public static boolean isLastCharDigit(String pwd, long lastDigit) {
      return Character.isDigit(pwd.charAt(pwd.length() - 1));
   }

   public static int getRating(String userName, String pwd, String oldPwd, JSONObject fields) throws Exception {
      if (isStrongPwd(userName, pwd, oldPwd, fields)) {
         return 3;
      } else {
         return isSatisfied(userName, pwd, oldPwd, "Good", fields) ? 2 : 1;
      }
   }

   public static boolean isStrongPwd(String userName, String pwd, String oldPwd, JSONObject fields) throws Exception {
      String finalLevel = "Strong";
      String isCusSel = (String)fields.get("FORCE_LEVEL_Custom");
      if (!isCusSel.equals("0")) {
         finalLevel = "Custom";
      }

      return isSatisfied(userName, pwd, oldPwd, finalLevel, fields);
   }

   public static boolean isSatisfied(String userName, String pwd, String oldPwd, String level, JSONObject fields) throws Exception {
      String[] pPAs = new String[]{
         "MIN_LEN",
         "MAX_LEN",
         "NO_OF_SPL_CHARS",
         "EXCLUDED_WORDS",
         "START_WITH_ALPHA",
         "UPPER_CASE",
         "LOWER_CASE",
         "NUMERAL_REQ",
         "PALINDROME_REQ",
         "PREVENT_REPEATED_CHARS",
         "PREVENT_CHARS_FRM_NAME",
         "DICTIONARY",
         "UNICODE_CHARS",
         "INCREMENTAL_PWD",
         "PASSWORD_HISTORY",
         "DISALLOW_DIGIT_AS_LAST_CHAR",
         "REGEX"
      };
      long lower = 0L;
      long upper = 0L;
      long num = 0L;
      long spl = 0L;
      long unic = 0L;
      JSONObject charCount = setCNSCount(pwd);
      lower = (Long)charCount.get("lower");
      upper = (Long)charCount.get("upper");
      num = (Long)charCount.get("numbers");
      unic = (Long)charCount.get("unicode");
      spl = (Long)charCount.get("specialchars");
      level = "_" + level;
      int ind = 0;
      long minLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long maxLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long noOfSplCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      String exWords = (String)fields.get(pPAs[ind++] + level);
      int isStWAlpha = Integer.parseInt((String)fields.get(pPAs[ind++] + level));
      long noOfUpperCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long noOfLowerCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long noOfNumericChars = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPalAva = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPreRepCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPreChFName = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long passPhMinLen = Long.parseLong((String)fields.get("PASS_PHRASE_LENGTH" + level));
      String dict = (String)fields.get(pPAs[ind++] + level);
      long noOfUnicodeChars = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long incremental = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long pwdHistory = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long lastDigit = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      String regex = (String)fields.get(pPAs[ind++] + level);
      long noOfCond = Long.parseLong((String)fields.get("MIN_REQUIREMENTS_Custom"));
      Long policyId = (Long)fields.get("POLICY_ID");
      return passPhMinLen <= pwd.length() && passPhMinLen != 0L
         ? true
         : pwd.length() >= minLen
            && (maxLen == -1L || pwd.length() <= maxLen)
            && spl >= noOfSplCh
            && (exWords.equals("") || !isExWordsAva(pwd, exWords))
            && (isStWAlpha == 0 || isPwdStWAlpha(pwd, isStWAlpha))
            && (noOfUpperCase == 0L || upper >= noOfUpperCase)
            && (noOfLowerCase == 0L || lower >= noOfLowerCase)
            && (noOfNumericChars == 0L || num >= noOfNumericChars)
            && (isPalAva != 1L || !isPalindrome(pwd))
            && (isPreRepCh == 0L || !isCharsRepeated(pwd, isPreRepCh))
            && (isPreChFName == 0L || !pwdContainsName(userName, pwd, isPreChFName, policyId))
            && (noOfUnicodeChars == 0L || unic > noOfUnicodeChars)
            && (incremental == 0L || !isCharsAvaFrmUN(oldPwd, pwd, incremental))
            && (lastDigit == 0L || !isLastCharDigit(pwd, lastDigit))
            && (StringUtil.isEmpty(regex) || StringUtil.validateStringOnRegex(pwd, regex));
   }

   public static boolean isPHSatisfied(Long policyId, Long loginId, String password) {
      logger.log(Level.INFO, "Password Reset history checking for loginId-" + loginId);

      try {
         if (isPwdPolicyEnabled(policyId)) {
            Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0));
            DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
            Long isPHEnabled = 0L;
            if (!dObj.isEmpty()) {
               Row r = dObj.getFirstRow("SSPPasswordPolicy");
               isPHEnabled = (Long)r.get("PASSWORD_HISTORY");
               if (isPHEnabled > 0L) {
                  DataObject obj = getPasswordList(loginId, false);
                  if (!obj.isEmpty()) {
                     Iterator it = obj.getRows("SSPUserCredentials");

                     for (int i = 0; i < isPHEnabled && it.hasNext(); i++) {
                        Row row = (Row)it.next();
                        String encPassword = AuthUtil.getEncryptedPassword(password, String.valueOf(row.get("ADDED_TIME")), "SHA-512");
                        if (encPassword.equals((String)row.get("CRYPTED_PASSWORD"))) {
                           logger.log(Level.INFO, "Password Reset failed. Password history requirements does not match for loginId-" + loginId);
                           return false;
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception at isPHSatisfied - " + var12.getMessage(), (Throwable)var12);
      }

      return true;
   }

   public static DataObject getPasswordList(Long loginId, boolean sortOrder) {
      DataObject dObj = null;

      try {
         Criteria cri = new Criteria(Column.getColumn("SSPUserCredentials", "LOGIN_ID"), loginId, 0);
         SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPUserCredentials"));
         sq.addSelectColumn(Column.getColumn("SSPUserCredentials", "UNIQUE_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserCredentials", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserCredentials", "CRYPTED_PASSWORD"));
         sq.addSelectColumn(Column.getColumn("SSPUserCredentials", "ADDED_TIME"));
         sq.setCriteria(cri);
         sq.addSortColumn(new SortColumn("SSPUserCredentials", "ADDED_TIME", sortOrder));
         dObj = CommonUtil.getPersistence().get(sq);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception at getPasswordList - " + var5.getMessage(), (Throwable)var5);
      }

      return dObj;
   }

   public static void updatePasswordHistory(Long loginId, String password, Long policyId) {
      Connection connection = null;

      try {
         boolean isPasswordAvailable = false;
         Long addedTime = System.currentTimeMillis();
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0));
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
         Long isPHEnabled = 0L;
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("SSPPasswordPolicy");
            isPHEnabled = (Long)row.get("PASSWORD_HISTORY");
            if (isPHEnabled != 0L) {
               int rowsCount = 0;
               SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPUserCredentials"));
               crit = new Criteria(Column.getColumn("SSPUserCredentials", "LOGIN_ID"), loginId, 0);
               sq.setCriteria(crit);
               Column col = new Column("SSPUserCredentials", "UNIQUE_ID").count();
               sq.addSelectColumn(col);
               RelationalAPI relAPI = RelationalAPI.getInstance();
               connection = relAPI.getConnection();
               DataSet dataSet = relAPI.executeQuery(sq, connection);

               while (dataSet.next()) {
                  rowsCount = (Integer)dataSet.getValue(1);
               }

               dataSet.close();
               dObj = getPasswordList(loginId, false);
               if (!dObj.isEmpty()) {
                  row = dObj.getFirstRow("SSPUserCredentials");
                  String encPassword = AuthUtil.getEncryptedPassword(password, String.valueOf(row.get("ADDED_TIME")), "SHA-512");
                  if (encPassword.equals((String)row.get("CRYPTED_PASSWORD"))) {
                     isPasswordAvailable = true;
                  }
               }

               if (!isPasswordAvailable) {
                  if (rowsCount >= 24) {
                     dObj = getPasswordList(loginId, true);
                     row = dObj.getFirstRow("SSPUserCredentials");
                     Long oldValue = (Long)row.get("UNIQUE_ID");
                     crit = new Criteria(Column.getColumn("SSPUserCredentials", "UNIQUE_ID"), oldValue, 0);
                     CommonUtil.getPersistence().delete(crit);
                  }

                  row = new Row("SSPUserCredentials");
                  row.set("LOGIN_ID", loginId);
                  row.set("CRYPTED_PASSWORD", AuthUtil.getEncryptedPassword(password, String.valueOf(addedTime), "SHA-512"));
                  row.set("ADDED_TIME", addedTime);
                  dObj.addRow(row);
                  logger.log(Level.INFO, "Password updated for checking history requirements for loginId-" + loginId);
                  CommonUtil.getPersistenceLite().update(dObj);
               }
            }
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "Exception at updatePasswordHistory - " + var24.getMessage(), (Throwable)var24);
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var23) {
            logger.log(Level.SEVERE, "SQLException at updatePasswordHistory - " + var23.getMessage(), (Throwable)var23);
         }
      }
   }

   public static String getDictFilesForSyncAgent(String domainName, String dictNeeded) {
      String dictonaries = "";
      new ArrayList();
      String dictDir = System.getProperty("user.dir")
         + File.separator
         + ".."
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "resources"
         + File.separator
         + "dictionaries"
         + File.separator;
      ArrayList policyIds = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getAllPolicyIdsForDomain(domainName);

      try {
         File folder = new File(dictDir);
         File[] listOfFiles = folder.listFiles();
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < listOfFiles.length; i++) {
            String[] temp = listOfFiles[i].toString().split("\\\\");
            String dictFileName = temp[temp.length - 1];
            String dic = dictFileName.substring(0, dictFileName.length() - 4);
            dic = dic.substring(dic.lastIndexOf("_") + 1);
            if (dictNeeded.equals("-1") && (dictFileName.equals("defaultDictionary.txt") || policyIds.contains(Long.parseLong(dic)))
               || dictNeeded != "-1" && dictFileName.equals(dictNeeded)) {
               BufferedReader br = new BufferedReader(new FileReader(listOfFiles[i]));
               sb.append("***START_OF_DICTIONARY***\n");
               sb.append(dictFileName);
               sb.append("===");

               for (String line = br.readLine(); line != null; line = br.readLine()) {
                  sb.append(line);
                  sb.append("\n");
               }

               sb.append("***END_OF_DICTIONARY***\n");
               br.close();
            }
         }

         dictonaries = sb.toString();
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception at getDictFilesForSyncAgent - " + var15.getMessage(), (Throwable)var15);
      }

      return dictonaries;
   }

   public static String getPwdPolicyForAgent(Long policyId) {
      try {
         String[] forceLevel = new String[]{"2", "3", "6", "7"};
         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), forceLevel, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0));
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", criteria);
         if (obj.isEmpty()) {
            return null;
         } else if (!isRPOrCPPermitted(policyId)) {
            return null;
         } else {
            Row r = obj.getFirstRow("SSPPasswordPolicy");
            StringBuilder sb = new StringBuilder();
            List columnList = r.getColumns();

            for (int j = 0; j < columnList.size(); j++) {
               String column = (String)columnList.get(j);
               String value = r.get(column) != null ? r.get(column).toString() : "";
               sb.append(column);
               sb.append("=");
               sb.append(value);
               sb.append("||");
            }

            return addDictFileLastModified(sb);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception at getPwdPolicyForAgent - " + var10.getMessage(), (Throwable)var10);
         return null;
      }
   }

   public static boolean isRPOrCPPermitted(Long policyId) {
      try {
         JSONArray columnNames = new JSONArray();
         columnNames.put("RESET_PASSWORD");
         columnNames.put("CHANGE_PASSWORD");
         JSONObject result = MFAUtil.getRequiredPCValues(policyId, columnNames, "PolicyConfiguration");
         if (((String)result.get("RESET_PASSWORD")).equals("true") || ((String)result.get("CHANGE_PASSWORD")).equals("true")) {
            return true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at isRPOrCPPermitted - " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static int extractPwdPolicyValue(String configString, String keyName) {
      String keyIdentifier = keyName + "=";
      int index = configString.indexOf(keyIdentifier);
      if (index != -1) {
         index += keyIdentifier.length();
         int endIndex = configString.indexOf("||", index);
         if (endIndex == -1) {
            endIndex = configString.length();
         }

         String valueString = configString.substring(index, endIndex);

         try {
            return Integer.parseInt(valueString);
         } catch (NumberFormatException var7) {
            logger.log(Level.SEVERE, "Exception in extractPwdPolicyValue", (Throwable)var7);
         }
      }

      return 0;
   }

   public static String addDictFileLastModified(StringBuilder sb) {
      String str = sb.toString();
      String dictName = str.substring(str.indexOf("DICTIONARY="));
      dictName = dictName.substring(str.indexOf("=") + 2);
      dictName = dictName.substring(0, dictName.indexOf("||"));
      if (dictName.equals("-1")) {
         return str;
      } else {
         String dictDir = System.getProperty("user.dir")
            + File.separator
            + ".."
            + File.separator
            + "webapps"
            + File.separator
            + "adssp"
            + File.separator
            + "resources"
            + File.separator
            + "dictionaries"
            + File.separator;
         File file = new File(dictDir + "\\" + dictName);
         Long lastUpdatedTimeLong = file.lastModified();
         String lastUpdatedTime = Long.toString(lastUpdatedTimeLong);
         return str + "DICTIONARY_UPDATED_TIME=" + lastUpdatedTime + "||";
      }
   }

   public static boolean isPwdPolicyEnabled(Long policyId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), 0, 5));
         return !CommonUtil.getPersistence().get("SSPPasswordPolicy", crit).isEmpty();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception at isPwdPolicyEnabled - " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static boolean isPwdPolicyEnabled(String domainDnsName) {
      try {
         String domainName = DomainHandler.getDomainDetails(domainDnsName).optString("DOMAIN_NAME", null);
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         if (!dObj.isEmpty()) {
            ArrayList<Long> policyIds = new ArrayList<>();
            Iterator<Row> it = dObj.getRows("PolicyConfiguration");

            while (it.hasNext()) {
               policyIds.add((Long)it.next().get("POLICY_ID"));
            }

            Long[] arr = new Long[policyIds.size()];
            policyIds.toArray(arr);
            crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), arr, 8);
            crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), "Custom", 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "7", 0));
            dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
            if (!dObj.isEmpty()) {
               return true;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception at isPwdPolicyEnabled - " + var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static Boolean isHIBPEnabled() {
      return Boolean.valueOf(ADSSPPersUtil.getSyMParameter("HIBP"));
   }

   public static void updateHIBPStatus(Boolean isHIBPEnabled) {
      ADSSPPersUtil.updateSyMParameter("HIBP", isHIBPEnabled.toString());
   }

   public static Boolean hibpCheck(String password) {
      Boolean isPwned = false;

      try {
         if (isHIBPEnabled()) {
            String encPassword = shaHashGeneration(password);
            String sufixSubEncPass = encPassword.substring(5) + ":";
            String Url = "https://api.pwnedpasswords.com/range/" + encPassword.substring(0, 5);
            URL url = new URL(Url);
            HttpURLConnection conn = ADSURLConnection.openADSURLGetConnection(url);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("content-type", "application/json");
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));

            String output;
            while ((output = br.readLine()) != null) {
               if (output.toLowerCase().startsWith(sufixSubEncPass)) {
                  isPwned = true;
                  break;
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception at hibpCheck - " + var9.getMessage(), (Throwable)var9);
      }

      return isPwned;
   }

   public static String shaHashGeneration(String input) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-1");
      byte[] messageDigest = md.digest(input.getBytes());
      BigInteger no = new BigInteger(1, messageDigest);
      String hashtext = no.toString(16);

      while (hashtext.length() < 40) {
         hashtext = "0" + hashtext;
      }

      return hashtext;
   }

   public static String decryptSyncAgentEncryptedPassword(String encrypted_password, String machineName, String decodedDomainStr) {
      String encryptionKey = PMHandler.getEncryptionKey(decodedDomainStr, machineName);
      String[] encryptedPasswordBytes = encrypted_password.split(",");
      if (encryptionKey != null && encryptedPasswordBytes.length <= 129) {
         int[] encrypted_bytes = new int[encryptedPasswordBytes.length];
         int iterator = 0;

         for (String s : encryptedPasswordBytes) {
            encrypted_bytes[iterator++] = Integer.parseInt(s);
         }

         ADSNativeHandler nativeHandler = new ADSNativeHandler();
         return nativeHandler.getDecryptedText(encrypted_bytes, encryptionKey);
      } else {
         return null;
      }
   }

   public static int getEnforcedPolicyCount() {
      Long technicianPolicyId = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getTechnicianPolicyID();
      Criteria policyMatchedCrit = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), new String[]{"0", "1"}, 9);
      policyMatchedCrit = policyMatchedCrit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), technicianPolicyId, 1, false));
      return DBUtil.getRowsCount("SSPPasswordPolicy", policyMatchedCrit);
   }

   public static int getEnforcedInGinaPolicyCount() {
      Criteria ppeForcedForGinaCrit = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "7", 0);
      return DBUtil.getRowsCount("SSPPasswordPolicy", ppeForcedForGinaCrit);
   }

   public static int getShowPolicyEnabledCount() {
      Long technicianPolicyId = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getTechnicianPolicyID();
      Criteria showPPERulesCrit = new Criteria(Column.getColumn("SSPPasswordPolicy", "SHOW_POLICY_REQUIREMENTS"), "1", 0);
      showPPERulesCrit = showPPERulesCrit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), technicianPolicyId, 1, false));
      return DBUtil.getRowsCount("SSPPasswordPolicy", showPPERulesCrit);
   }

   public static int getPasswordHistoryEnabledCount() {
      Criteria passwordHistoryEnabledCrit = new Criteria(Column.getColumn("SSPPasswordPolicy", "PASSWORD_HISTORY"), "0", 1);
      return DBUtil.getRowsCount("SSPPasswordPolicy", passwordHistoryEnabledCrit);
   }

   public static JSONObject validatePasswordPolicy(String loginName, String pwd, String oldPwd, long policyId) throws Exception {
      boolean isPPESatisfied = false;
      boolean isHIBPSatified = false;
      String statusMsg = "adssp.error.reset.server_side_validation_failed";
      JSONObject result = new JSONObject();

      try {
         result = validatePasswordPolicy(loginName, policyId, pwd, oldPwd);
         isPPESatisfied = (Integer)result.get("isFailed") == 0;
         if (isPPESatisfied) {
            isHIBPSatified = !hibpCheck(pwd);
            if (!isHIBPSatified) {
               statusMsg = "adssp.admin.integration.status_msg.hibp";
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception at validatePasswordPolicy - " + var10.getMessage(), (Throwable)var10);
      }

      result.put("isHIBPSatified", isHIBPSatified);
      result.put("isPPESatisfied", isPPESatisfied);
      result.put("pwdCheckResult", isHIBPSatified && isPPESatisfied);
      result.put("statusMsg", statusMsg);
      return result;
   }

   public static JSONObject validatePasswordPolicy(String loginName, long policyId, String pwd, String oldPwd) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject condresult = new JSONObject();

      try {
         boolean passPhMinLenFlag = false;
         boolean isForcedFlag = false;
         int rating = 1;
         String[] pPAs = new String[]{
            "MIN_LEN",
            "MAX_LEN",
            "NO_OF_SPL_CHARS",
            "EXCLUDED_WORDS",
            "START_WITH_ALPHA",
            "MIXED_CASE",
            "NUMERAL_REQ",
            "PALINDROME_REQ",
            "PREVENT_REPEATED_CHARS",
            "PREVENT_CHARS_FRM_NAME",
            "DICTIONARY",
            "UNICODE_CHARS",
            "INCREMENTAL_PWD",
            "PASSWORD_HISTORY"
         };
         JSONObject fields = new JSONObject();
         getPasswordPolicy(policyId, fields);
         fields.put("START_WITH_ALPHA_Custom", fields.optString("START_WITH_ALPHA_Custom").equals("0") ? "-1" : "1");
         fields.put("MIXED_CASE_Custom", fields.optString("UPPER_CASE_Custom").equals("0") ? "-1" : "1");
         fields.put("PREVENT_REPEATED_CHARS_Custom", fields.optString("PREVENT_REPEATED_CHARS_Custom").equals("0") ? "-1" : "1");
         fields.put("UNICODE_CHARS_Custom", fields.optString("UNICODE_CHARS_Custom").equals("0") ? "-1" : "1");
         fields.put("INCREMENTAL_PWD_Custom", fields.optString("INCREMENTAL_PWD_Custom").equals("0") ? "-1" : "1");
         fields.put("PREVENT_CHARS_FRM_NAME_Custom", fields.optString("PREVENT_CHARS_FRM_NAME_Custom").equals("0") ? "-1" : "1");
         String[] var10000 = new String[]{
            "(minLen!=0)",
            "(maxLen !=-1)",
            "(noOfSplCh!=0)",
            "(exWords !='')",
            "(isStWAlpha == '1')",
            "(isMixedCase == '1')",
            "(isNumReq != 0)",
            "(isPalAva == '1' )",
            "(isPreRepCh == '1')",
            "(isPreChFName == '1' )",
            "(dict!='-1')",
            "(unicodeChars!='0')",
            "(incremental!='0')",
            "pwdHistory!='0'"
         };
         var10000 = new String[]{
            "(pwd.length < minLen)",
            "(maxLen !=-1 && pwd.length > maxLen)",
            "(spl < noOfSplCh)",
            "(exWords !='' && isExWordsAva(pwd, exWords))",
            "(isStWAlpha == '1' && !isPwdStWAlpha(pwd))",
            "(isMixedCase == '1' && !isConMixedCase(pwd,lower,upper))",
            "(isNumReq != 0 && num < isNumReq)",
            "(isPalAva == '1' && isPalindrome(pwd))",
            "(isPreRepCh == '1' && isCharsRepeated(pwd))",
            "(isPreChFName == '1' && isCharsAvaFrmUN(userName, pwd))",
            "(dict!='-1' && dictCheck(pwd,fields))",
            "(unicodeChars!='0' && unic<=0)",
            "(incremental != '0' && isCharsAvaFrmUN(oldPwd, pwd))",
            "false"
         };
         long lower = 0L;
         long upper = 0L;
         long num = 0L;
         long spl = 0L;
         long unic = 0L;
         JSONObject charCount = setCNSCount(pwd);
         lower = (Long)charCount.get("lower");
         upper = (Long)charCount.get("upper");
         num = (Long)charCount.get("numbers");
         unic = (Long)charCount.get("unicode");
         spl = (Long)charCount.get("specialchars");
         boolean isFailed = false;
         String[] levels = new String[]{"Custom", "Strong", "Good", "Weak", "Too Short"};

         for (int l = 0; l < levels.length; l++) {
            String level = levels[l];
            long isForced = Long.parseLong((String)fields.get("FORCE_LEVEL_" + level));
            if (isForced != 0L) {
               isForcedFlag = true;
               level = "_" + level;
               int ind = 0;
               long minLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long maxLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long noOfSplCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               String exWords = (String)fields.get(pPAs[ind++] + level);
               long isStWAlpha = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isMixedCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isNumReq = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPalAva = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPreRepCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long isPreChFName = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long passPhMinLen = Long.parseLong((String)fields.get("PASS_PHRASE_LENGTH_Custom"));
               String dict = (String)fields.get(pPAs[ind++] + level);
               long unicodeChars = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long incremental = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long pwdHistory = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long noOfCond = Long.parseLong((String)fields.get("MIN_REQUIREMENTS_Custom"));
               long condCount = 0L;
               long flag = 0L;
               long splflag = 0L;
               boolean splRule = false;
               if (passPhMinLen <= pwd.length() && passPhMinLen != 0L) {
                  condresult.put("passPhMinLen", 1);
                  passPhMinLenFlag = true;
               } else {
                  condresult.put("passPhMinLen", 0);
               }

               if (minLen != 0L) {
                  if (pwd.length() >= minLen) {
                     condCount++;
                     condresult.put("minLen", 1);
                  } else {
                     flag++;
                     condresult.put("minLen", 0);
                  }
               }

               if (maxLen != -1L) {
                  if (maxLen != -1L && pwd.length() <= maxLen) {
                     condCount++;
                     condresult.put("maxLen", 1);
                  } else {
                     flag++;
                     condresult.put("maxLen", 0);
                  }
               }

               if (noOfSplCh != 0L) {
                  if (spl >= noOfSplCh) {
                     condCount++;
                     condresult.put("noOfSplCh", 1);
                  } else {
                     flag++;
                     condresult.put("noOfSplCh", 0);
                  }
               }

               if (!exWords.equals("")) {
                  if (!exWords.equals("") && !isExWordsAva(pwd, exWords)) {
                     condresult.put("exWords", 1);
                  } else {
                     splRule = true;
                     condresult.put("exWords", 0);
                  }
               }

               if (isStWAlpha == 1L) {
                  if (isStWAlpha == 1L && isPwdStWAlpha(pwd)) {
                     condCount++;
                     condresult.put("isStWAlpha", 1);
                  } else {
                     flag++;
                     condresult.put("isStWAlpha", 0);
                  }
               }

               if (isMixedCase == 1L) {
                  if (isMixedCase == 1L && isConMixedCase(pwd, lower, upper)) {
                     condCount++;
                     condresult.put("isMixedCase", 1);
                  } else {
                     flag++;
                     condresult.put("isMixedCase", 0);
                  }
               }

               if (isNumReq != 0L) {
                  if (isNumReq != 0L && num >= isNumReq) {
                     condCount++;
                     condresult.put("isNumReq", 1);
                  } else {
                     flag++;
                     condresult.put("isNumReq", 0);
                  }
               }

               if (isPalAva == 1L) {
                  if (isPalAva == 1L && !isPalindrome(pwd)) {
                     condCount++;
                     condresult.put("isPalAva", 1);
                  } else {
                     flag++;
                     condresult.put("isPalAva", 0);
                  }
               }

               if (isPreRepCh == 1L) {
                  if (isPreRepCh == 1L && !isCharsRepeated(pwd, 2L)) {
                     condCount++;
                     condresult.put("isPreRepCh", 1);
                  } else {
                     flag++;
                     condresult.put("isPreRepCh", 0);
                  }
               }

               if (isPreChFName == 1L) {
                  if (isPreChFName == 1L && !pwdContainsName(loginName, pwd, 5L, policyId)) {
                     condCount++;
                     condresult.put("isPreChFName", 1);
                  } else {
                     flag++;
                     condresult.put("isPreChFName", 0);
                  }
               }

               if (!dict.equals("-1")) {
                  if (!dict.equals("-1") && !dictCheck(pwd, fields)) {
                     condresult.put("dict", 1);
                  } else {
                     splRule = true;
                     condresult.put("dict", 0);
                     String matchedDicWord = "";
                     if (fields.get("matchedDicWord") != null) {
                        matchedDicWord = (String)fields.get("matchedDicWord");
                     }

                     condresult.put("matchedDicWord", matchedDicWord);
                  }
               }

               if (unicodeChars == 1L) {
                  if (unicodeChars != 0L && unic > 0L) {
                     condCount++;
                     condresult.put("unicodeChars", 1);
                  } else {
                     flag++;
                     condresult.put("unicodeChars", 0);
                  }
               }

               if (incremental == 1L) {
                  if (incremental != 0L && !isCharsAvaFrmUN(oldPwd, pwd, 5L)) {
                     condCount++;
                     condresult.put("incremental", 1);
                  } else {
                     flag++;
                     condresult.put("incremental", 0);
                  }
               }

               if (noOfCond != -1L) {
                  if (condCount >= noOfCond && !splRule) {
                     result.put("isFailed", 0);
                  } else {
                     result.put("isFailed", 1);
                     isFailed = true;
                  }
               } else if (!splRule && flag <= 0L) {
                  result.put("isFailed", 0);
               } else {
                  result.put("isFailed", 1);
                  isFailed = true;
               }
               break;
            }
         }

         if ("0".equals(result.optString("isFailed"))) {
            rating = 3;
         } else {
            rating = getRating(loginName, pwd, oldPwd, fields);
         }

         if (passPhMinLenFlag) {
            result.put("isFailed", 0);
         }

         if (!isForcedFlag) {
            result.put("isFailed", 0);
         }

         result.put("condresult", condresult);
         result.put("rating", rating);
         return result;
      } catch (Exception var70) {
         logger.log(Level.SEVERE, "Exception at validatePasswordPolicy - " + var70.getMessage(), (Throwable)var70);
         result.put("isFailed", 1);
         result.put("condresult", condresult);
         result.put("rating", 1);
         return result;
      }
   }

   public static boolean isConMixedCase(String pwd, long lower, long upper) {
      return upper > 0L && lower > 0L;
   }

   public static boolean isPwdStWAlpha(String pwd) {
      return pwd.charAt(0) <= 'Z' && pwd.charAt(0) >= 'A' || pwd.charAt(0) <= 'z' && pwd.charAt(0) >= 'a';
   }

   public static void deleteDictInCluster(String dictToDelete) {
      try {
         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "DELETE_PPE_DICTIONARY");
         data.put("FILE_NAME", dictToDelete);
         ClusterManager.getInstance().sendMessage(data, (List)null, -1L);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception at deleteDictInCluster - " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static String getDomainNameForDictionaryFile(String dictToDelete) {
      String domainName = "";

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPPasswordPolicy"));
         Join join = new Join(
            Table.getTable("SSPPasswordPolicy"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2
         );
         selectQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "DICTIONARY"), dictToDelete, 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"));
         selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("PolicyConfiguration");
            domainName = (String)row.get("DOMAIN_NAME");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while fetching  domain name for policy ID ::" + var7.getMessage(), (Throwable)var7);
      }

      return domainName;
   }

   public static void isValidPPEValues(JSONObject ppeParams, Long policyID) throws ADSSPException {
      Long min = ppeParams.getLong("MIN");
      Long max = ppeParams.getLong("MAX");
      Long splChar = ppeParams.getLong("SPL_CHAR");
      Long uppCase = ppeParams.getLong("UPP_CASE");
      Long lowCase = ppeParams.getLong("LOW_CASE");
      Long numeral = ppeParams.getLong("NUMERAL");
      Long unicodeChars = ppeParams.getLong("UNICODE_CHARS");
      Long pal = ppeParams.getLong("PAL");
      Long passPhMin = ppeParams.getLong("PASS_PH_MIN");
      Long alpha = ppeParams.getLong("ALPHA");
      Long digitAsLast = ppeParams.getLong("DIGIT_AS_LAST");
      Long pwdHis = ppeParams.getLong("PWD_HIS");
      Long minCond = ppeParams.getLong("MIN_COND");
      String regex = ppeParams.optString("REGEX");
      String ginaEnforce = ppeParams.optString("GINA_ENFORCE", null);
      String enforceLoginPpe = ppeParams.optString("ENFORCE_LOGIN_PPE");
      boolean machineLogin = (ppeParams.optInt("ENFORCE_LOGIN_PPE") & PPEHandler.EnforceLoginPPEScenario.MACHINE_LOGIN.getBitValue())
         == PPEHandler.EnforceLoginPPEScenario.MACHINE_LOGIN.getBitValue();
      boolean mobileAppLogin = (ppeParams.optInt("ENFORCE_LOGIN_PPE") & PPEHandler.EnforceLoginPPEScenario.MOBILE_APP_LOGIN.getBitValue())
         == PPEHandler.EnforceLoginPPEScenario.MOBILE_APP_LOGIN.getBitValue();
      boolean mobileSiteLogin = (ppeParams.optInt("ENFORCE_LOGIN_PPE") & PPEHandler.EnforceLoginPPEScenario.MOBILE_SITE_LOGIN.getBitValue())
         == PPEHandler.EnforceLoginPPEScenario.MOBILE_SITE_LOGIN.getBitValue();
      Long dictWords = 0L;
      Long excludedWords = 0L;
      if (ppeParams.optString("DICT_WORDS_CONTAINS", null).equals("true")) {
         dictWords = 1L;
      }

      if (!validateExcludedWords(ppeParams.optString("EXCLUDED", null)).equals("")) {
         excludedWords = 1L;
      }

      Long charCount = splChar + uppCase + lowCase + numeral + unicodeChars;
      Long ruleCount = dictWords + excludedWords;
      String[] values = new String[]{
         "MIN", "SPL_CHAR", "UPP_CASE", "LOW_CASE", "NUMERAL", "UNICODE_CHARS", "PAL", "REP_CHARS", "PASS_PH_MIN", "CHARS_FRM_NAME", "INC_PWD"
      };
      String[] exceptionMsg = new String[]{
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_min",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_spl",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_upper",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_lower",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_num",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_unicode",
         "adssp.config.pwd_policy_enforcer.max_pal",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_rep_char",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_pass_phrase_len",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_rep_char_from_name",
         "adssp.config.pwd_policy_enforcer.enter_positive_number_for_char_from_old_pwd"
      };
      long[] alphaOption = new long[]{1L, 2L, 4L, 8L};
      Integer[] selVal = new Integer[4];

      try {
         for (int i = 0; i < values.length; i++) {
            Long val = ppeParams.getLong(values[i]);
            if (val != 0L && (val < 1L || val > 127L)) {
               throw new ADSSPException(exceptionMsg[i]);
            }

            if (val > 0L) {
               ruleCount = ruleCount + 1L;
            }
         }

         if (passPhMin > 0L) {
            ruleCount = ruleCount - 1L;
            if (passPhMin <= min && min > 0L) {
               throw new ADSSPException("adssp.config.pwd_policy_enforcer.enter_pass_phrase_len_greater_than_min_len");
            }
         }

         LicenseManager licenseMgr = LicenseManager.getInstance();
         if (!StringUtil.isValidRegexPattern(regex)) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.regex_pattern.invalid_status_msg");
         }

         if (!ginaEnforce.equalsIgnoreCase("0") && !licenseMgr.isTrial() && (!licenseMgr.isProfessional() || licenseMgr.isFree())) {
            throw new ADSSPException(
               com.manageengine.adssp.server.configuration.policy.PolicyHandler.getTechnicianPolicyID().equals(policyID)
                  ? "adssp.config.pwd_policy_enforcer.enforce_login_ppe_eval_profess"
                  : "adssp.config.pwd_policy_enforcer.gina_enforce_and_enforce_login_ppe_eval_profess"
            );
         }

         if (ginaEnforce.equalsIgnoreCase("0") && machineLogin) {
            ppeParams.put("ENFORCE_LOGIN_PPE", ppeParams.getInt("ENFORCE_LOGIN_PPE") - PPEHandler.EnforceLoginPPEScenario.MACHINE_LOGIN.getBitValue());
         }

         if (MobileUtil.isMobileSiteAccessRestricted("") && mobileSiteLogin) {
            ppeParams.put("ENFORCE_LOGIN_PPE", ppeParams.getInt("ENFORCE_LOGIN_PPE") - PPEHandler.EnforceLoginPPEScenario.MOBILE_SITE_LOGIN.getBitValue());
         }

         if (MobileUtil.isMobileAppAccessRestricted() && mobileAppLogin) {
            ppeParams.put("ENFORCE_LOGIN_PPE", ppeParams.getInt("ENFORCE_LOGIN_PPE") - PPEHandler.EnforceLoginPPEScenario.MOBILE_APP_LOGIN.getBitValue());
         }

         if (max > -1L && (max == 1L && pal == 1L || max < 1L || max > 127L)) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.enter_positive_number_for_max");
         }

         if (max > 0L) {
            ruleCount = ruleCount + 1L;
         }

         if (alpha > 0L) {
            ruleCount = ruleCount + 1L;
            boolean ALPHA_COUNT = false;
            int i = 0;

            for (int j = 0; i < alphaOption.length; i++) {
               if ((alphaOption[i] & alpha) != 0L) {
                  selVal[j++] = (int)alphaOption[i];
               }
            }

            boolean is_upcase_compensated = (Arrays.asList(selVal).contains(1) ? 1 : 0) - (uppCase <= 0L ? 0 : 1) <= 0;
            boolean is_lowcase_compensated = (Arrays.asList(selVal).contains(2) ? 1 : 0) - (lowCase <= 0L ? 0 : 1) <= 0;
            boolean is_sp_compensated = (Arrays.asList(selVal).contains(4) ? 1 : 0) - (splChar <= 0L ? 0 : 1) <= 0;
            boolean is_num_compensated = (Arrays.asList(selVal).contains(8) ? 1 : 0) - (numeral <= 0L ? 0 : 1) <= 0;
            if (is_upcase_compensated && is_lowcase_compensated && is_sp_compensated && is_num_compensated) {
               ALPHA_COUNT = true;
            }

            if (!ALPHA_COUNT) {
               charCount = charCount + 1L;
            }
         }

         if (digitAsLast > 0L) {
            ruleCount = ruleCount + 1L;
         }

         if (pwdHis > 0L) {
            ruleCount = ruleCount + 1L;
         }

         if (!regex.isEmpty()) {
            ruleCount = ruleCount + 1L;
         }

         if (min > 0L && min < charCount) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.min_greater_than_sum_of_spl_num");
         }

         if (min > 0L && max > -1L && min == max) {
            if (digitAsLast > 0L && min == numeral && numeral > 0L) {
               throw new ADSSPException("adssp.config.pwd_policy_enforcer.disallow_digit_restriction");
            }

            if (alpha > 0L) {
               if (min == numeral && !Arrays.asList(selVal).contains(8) && numeral > 0L) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.no_of_numeral_restriction");
               }

               if (uppCase > 0L && min == uppCase && !Arrays.asList(selVal).contains(1)) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.upp_case_restriction");
               }

               if (splChar > 0L && min == splChar && !Arrays.asList(selVal).contains(4)) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.no_of_special_char_restriction");
               }

               if (lowCase > 0L && min == lowCase && !Arrays.asList(selVal).contains(2)) {
                  throw new ADSSPException("adssp.config.pwd_policy_enforcer.low_case_restriction");
               }
            }
         }

         if (max > 0L && min <= 0L && max < charCount) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.max_greater_than_sum_of_spl_num");
         }

         String webEnforce = ppeParams.optString("WEB_ENFORCE", null);
         String mobileEnforce = ppeParams.optString("MOB_ENFORCE", null);
         String isPPEEnforced = webEnforce + ginaEnforce + mobileEnforce;
         int force = Integer.parseInt(isPPEEnforced, 2);
         if (force != 0 && ruleCount <= 0L) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.select_atleast_one_rule");
         }

         if (pwdHis > 0L) {
            ruleCount = ruleCount - 1L;
         }

         ruleCount = ruleCount - dictWords - excludedWords;
         if (minCond > 0L && (minCond < 1L || minCond > ruleCount)) {
            throw new ADSSPException("adssp.config.pwd_policy_enforcer.min_no_of_condn_positive");
         }
      } catch (ADSSPException var36) {
         throw new ADSSPException(var36.getMessage());
      } catch (Exception var37) {
         logger.log(Level.SEVERE, "Exception in isValidPPEValues::" + var37.getMessage(), (Throwable)var37);
      }
   }

   public static void addDefaultLdapPpeParams(DataObject dataObject, String[] ldapNames, String paramName, Object policyId) throws DataAccessException {
      for (String ldapName : ldapNames) {
         Row ppeParamRow = new Row("SSPPpeParams");
         ppeParamRow.set("POLICY_ID", policyId);
         ppeParamRow.set("PARAM_NAME", paramName);
         ppeParamRow.set("PARAM_VALUE", ldapName);
         dataObject.addRow(ppeParamRow);
      }
   }

   public static ArrayList getPpeParams(Long policyId, String paramName) {
      ArrayList ldapList = new ArrayList();

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPPpeParams", "PARAM_NAME"), paramName, 0, false)
            .and(new Criteria(Column.getColumn("SSPPpeParams", "POLICY_ID"), policyId, 0, false));
         DataObject paramObj = DBUtil.getPersistence().get("SSPPpeParams", criteria);
         if (paramObj != null) {
            Iterator paramsIter = paramObj.getRows("SSPPpeParams");

            while (paramsIter.hasNext()) {
               Row paramsRow = (Row)paramsIter.next();
               ldapList.add(paramsRow.get("PARAM_VALUE"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getPPEparams", (Throwable)var7);
      }

      return ldapList;
   }

   public static JSONArray getPpeParams(Long policyId, String userName, String paramName) {
      JSONArray ldapValuesArray = new JSONArray();

      try {
         ArrayList ldapList = getPpeParams(policyId, paramName);
         String[] ldapNames = ldapList.toArray(new String[0]);
         Properties userProps = UserUtil.getUserObjectDetails(userName, DomainHandler.getDomainNameFromPolicyId(policyId), ldapNames, true);

         for (int i = 0; i < ldapNames.length; i++) {
            ArrayList<String> ldapAttrValList = (ArrayList<String>)userProps.get(ldapNames[i]);
            if (ldapAttrValList != null) {
               for (String ldapAttrVal : ldapAttrValList) {
                  if (!StringUtil.isEmpty(ldapAttrVal)) {
                     ldapValuesArray.put(ldapAttrVal);
                  }
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getPPELDAPValues :: " + var11.getMessage(), (Throwable)var11);
      }

      return ldapValuesArray;
   }

   public static enum EnforceLoginPPEScenario {
      WEB_PORTAL_LOGIN(1),
      MOBILE_APP_LOGIN(2),
      MACHINE_LOGIN(4),
      MOBILE_SITE_LOGIN(8);

      private final int loginBitValue;

      private EnforceLoginPPEScenario(int loginBitValue) {
         this.loginBitValue = loginBitValue;
      }

      public int getBitValue() {
         return this.loginBitValue;
      }
   }
}
