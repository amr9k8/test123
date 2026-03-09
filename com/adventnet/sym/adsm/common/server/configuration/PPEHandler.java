package com.adventnet.sym.adsm.common.server.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.agent.passwordmanager.PMHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.passwordpolicy.DictionaryWordFinder;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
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
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class PPEHandler {
   private static Logger logger = Logger.getLogger(PPEHandler.class.getName());
   private static final String ENCRYPT_TYPE = "SHA-512";
   private static final String HIBP_URL = "https://api.pwnedpasswords.com/range/";
   public static final int MAX_PASSWORDS = 24;
   public static final String HIBP = "HIBP";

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
         var10.printStackTrace();
         return null;
      }
   }

   public static JSONObject getPwdPolicy(Long policyId, String requestFrom) {
      try {
         String[] forceLevel;
         if (requestFrom.equals("GinaOrAgent")) {
            forceLevel = new String[]{"2", "3", "6", "7"};
         } else if (requestFrom.equals("Mobile")) {
            forceLevel = new String[]{"1", "3", "5", "7"};
         } else {
            forceLevel = new String[]{"4", "5", "6", "7"};
         }

         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), forceLevel, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0));
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", criteria);
         if (obj.isEmpty()) {
            return null;
         } else {
            Row r = obj.getFirstRow("SSPPasswordPolicy");
            JSONObject json = new JSONObject();
            List columnList = r.getColumns();

            for (int j = 0; j < columnList.size(); j++) {
               String column = (String)columnList.get(j);
               String value = r.get(column) != null ? r.get(column).toString() : "";
               json.put(column, value);
            }

            return json;
         }
      } catch (Exception var11) {
         var11.printStackTrace();
         return null;
      }
   }

   public static JSONObject savePPEValues(Hashtable ppeValues) {
      JSONObject resultJSON = new JSONObject();

      try {
         String min = (String)ppeValues.get("min");
         String max = (String)ppeValues.get("max");
         String spl = (String)ppeValues.get("spl");
         String alpha = (String)ppeValues.get("alpha");
         String num = (String)ppeValues.get("num");
         String pal = (String)ppeValues.get("pal");
         String rep_char = (String)ppeValues.get("rep_char");
         String char_from_name = (String)ppeValues.get("char_from_name");
         String excluded = (String)ppeValues.get("excluded");
         String ginaEnforce = (String)ppeValues.get("ginaEnforce");
         String webEnforce = (String)ppeValues.get("webEnforce");
         String mobileEnforce = (String)ppeValues.get("mobileEnforce");
         String pLevel = (String)ppeValues.get("pLevel");
         String policyId = (String)ppeValues.get("policyId");
         String showOrHide = (String)ppeValues.get("showOrHide");
         String minNoOfCond = (String)ppeValues.get("minNoOfCond");
         String passPhMin = (String)ppeValues.get("passPhMin");
         String unicodeChars = (String)ppeValues.get("unicodeChars");
         String incremental = (String)ppeValues.get("incremental");
         String dict = (String)ppeValues.get("dict");
         String dictCheckType = (String)ppeValues.get("dictCheckType");
         String pwdHistory = (String)ppeValues.get("pwdHistory");
         String lastcharDigit = (String)ppeValues.get("lastcharDigit");
         String upperCase = (String)ppeValues.get("upperCase");
         String lowerCase = (String)ppeValues.get("lowerCase");
         Criteria c = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "0", 1));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPasswordPolicy", c);
         if (!dataobject.isEmpty()) {
            Row row = dataobject.getFirstRow("SSPPasswordPolicy");
            row.set("FORCE_LEVEL", "0");
            dataobject.updateRow(row);
            CommonUtil.getPersistence().update(dataobject);
         }

         Criteria crit = new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "LEVEL_NAME"), pLevel, 0));
         DataObject obj = CommonUtil.getPersistence().get("SSPPasswordPolicy", crit);
         Row r = obj.getFirstRow("SSPPasswordPolicy");
         if (pLevel.equals("Custom")) {
            r.set("MIN_LEN", Long.parseLong(min));
            r.set("MAX_LEN", Long.parseLong(max));
            r.set("NO_OF_SPL_CHARS", Long.parseLong(spl));
            r.set("START_WITH_ALPHA", alpha);
            r.set("MIXED_CASE", 0L);
            r.set("NUMERAL_REQ", Long.parseLong(num));
            r.set("PALINDROME_REQ", pal);
            r.set("PREVENT_REPEATED_CHARS", rep_char);
            r.set("PREVENT_CHARS_FRM_NAME", char_from_name);
            r.set("EXCLUDED_WORDS", excluded);
            r.set("SHOW_POLICY_REQUIREMENTS", Long.valueOf(showOrHide));
            r.set("MIN_REQUIREMENTS", Long.valueOf(minNoOfCond));
            r.set("PASS_PHRASE_LENGTH", Long.valueOf(passPhMin));
            r.set("UNICODE_CHARS", Long.valueOf(unicodeChars));
            r.set("INCREMENTAL_PWD", Long.valueOf(incremental));
            r.set("DICTIONARY", dict);
            r.set("DICT_WORDS_CONTAINS", dictCheckType);
            r.set("PASSWORD_HISTORY", pwdHistory);
            r.set("DISALLOW_DIGIT_AS_LAST_CHAR", lastcharDigit);
            r.set("UPPER_CASE_COUNT", upperCase);
            r.set("LOWER_CASE_COUNT", lowerCase);
         }

         r.set("FORCE_LEVEL", webEnforce + ginaEnforce + mobileEnforce);
         String s = webEnforce + ginaEnforce + mobileEnforce;
         int force = Integer.parseInt(s, 2);
         r.set("FORCE_LEVEL", Integer.toString(force));
         obj.updateRow(r);
         CommonUtil.getPersistence().update(obj);
         resultJSON.put("result", "success");
         deleteUnusedDictforPolicy(policyId, dict);
      } catch (Exception var34) {
         var34.printStackTrace();
      }

      return resultJSON;
   }

   public static JSONObject savePPECustomMsg(Hashtable customMsg, JSONObject priority) {
      JSONObject resultJSON = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), Long.parseLong(priority.optString("pID", null)), 0);
         DataObject dataobj = CommonUtil.getPersistence().get("SSPPPECustomizedRules", cri);
         DataObject data_object = CommonUtil.getPersistence().get("SSPPPECustomizedRules", cri);
         String[] platforms = new String[]{"WEB", "MOB", "GINA"};
         String[] ruleNames = new String[]{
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
            "UNICODE_CHARS",
            "DICTIONARY",
            "PASS_PHRASE_LENGTH",
            "DISALLOW_DIGIT_AS_LAST_CHAR"
         };
         String[][] priorityNames = new String[][]{
            {
                  "minW",
                  "maxW",
                  "splW",
                  "startWithAlphaW",
                  "upperW",
                  "lowerW",
                  "numW",
                  "palW",
                  "repCharW",
                  "charFrmNameW",
                  "excWordsW",
                  "incW",
                  "unicW",
                  "dictW",
                  "passPhW",
                  "lastDigW"
            },
            {
                  "minM",
                  "maxM",
                  "splM",
                  "startWithAlphaM",
                  "upperM",
                  "lowerM",
                  "numM",
                  "palM",
                  "repCharM",
                  "charFrmNameM",
                  "excWordsM",
                  "incM",
                  "unicM",
                  "dictM",
                  "passPhM",
                  "lastDigM"
            },
            {
                  "minG",
                  "maxG",
                  "splG",
                  "startWithAlphaG",
                  "upperG",
                  "lowerG",
                  "numG",
                  "palG",
                  "repCharG",
                  "charFrmNameG",
                  "excWordsG",
                  "incG",
                  "unicG",
                  "dictG",
                  "passPhG",
                  "lastDigG"
            }
         };
         String[][] custMsgNames = new String[][]{
            {
                  "minWeb",
                  "maxWeb",
                  "splWeb",
                  "alphaWeb",
                  "upperWeb",
                  "lowerWeb",
                  "numWeb",
                  "palWeb",
                  "rep_charWeb",
                  "char_from_nameWeb",
                  "excludedWeb",
                  "incWeb",
                  "unicWeb",
                  "dictWeb",
                  "passPhWeb",
                  "lastDigWeb"
            },
            {
                  "minMob",
                  "maxMob",
                  "splMob",
                  "alphaMob",
                  "upperMob",
                  "lowerMob",
                  "numMob",
                  "palMob",
                  "rep_charMob",
                  "char_from_nameMob",
                  "excludedMob",
                  "incMob",
                  "unicMob",
                  "dictMob",
                  "passPhMob",
                  "lastDigMob"
            },
            {
                  "minGina",
                  "maxGina",
                  "splGina",
                  "alphaGina",
                  "upperGina",
                  "lowerGina",
                  "numGina",
                  "palGina",
                  "rep_charGina",
                  "char_from_nameGina",
                  "excludedGina",
                  "incGina",
                  "unicGina",
                  "dictGina",
                  "passPhGina",
                  "lastDigGina"
            }
         };
         int flag = 0;

         for (int i = 0; i < platforms.length; i++) {
            for (int j = 0; j < ruleNames.length; j++) {
               Criteria criteria = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), Long.parseLong(priority.optString("pID", null)), 0);
               criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "PLATFORM"), platforms[i], 0);
               criteria = criteria.and(Column.getColumn("SSPPPECustomizedRules", "RULE_NAME"), ruleNames[j], 0);
               Row row = dataobj.getRow("SSPPPECustomizedRules", criteria);
               if (row == null) {
                  row = new Row("SSPPPECustomizedRules");
                  flag = 1;
               }

               row.set("PLATFORM", platforms[i]);
               row.set("RULE_NAME", ruleNames[j]);
               row.set("POLICY_ID", Long.parseLong(priority.optString("pID", null)));
               if ("" != customMsg.get(custMsgNames[i][j]) && customMsg.get(custMsgNames[i][j]) != null) {
                  row.set("RULE_VALUE", customMsg.get(custMsgNames[i][j]));
               }

               row.set("PRIORITY", priority.optString(priorityNames[i][j], null));
               if (flag == 1) {
                  flag = 0;
                  data_object.addRow(row);
               } else {
                  data_object.updateRow(row);
               }
            }
         }

         CommonUtil.getPersistence().update(data_object);
         resultJSON.put("result", "success");
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return resultJSON;
   }

   public static int getEnforcedPolicyCount() {
      try {
         Criteria ct = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), new String[]{"0", "1"}, 9);
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", ct);
         return dObj.size("SSPPasswordPolicy");
      } catch (Exception var2) {
         var2.printStackTrace();
         return 0;
      }
   }

   public static Hashtable getPwdPolCustomText(Long policyId, String platform) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      Hashtable h = new Hashtable();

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

         String[] ruleNames = new String[]{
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
                     ruleValue = (String)row.get("RULE_VALUE");
                     pri = (String)row.get("PRIORITY");
                  } else {
                     Criteria criteria1 = new Criteria(Column.getColumn("SSPPPEDefaultRules", "PLATFORM"), platforms[k], 0);
                     criteria1 = criteria1.and(Column.getColumn("SSPPPEDefaultRules", "RULE_NAME"), ruleNames[l], 0);
                     Row row1 = data_object.getRow("SSPPPEDefaultRules", criteria1);
                     ruleValue = rb.getString((String)row1.get("RULE_VALUE"));
                     pri = "-1";
                  }

                  h.put(ruleNames[l] + "_" + platforms[k], ruleValue);
                  h.put(ruleNames[l] + "_POS_" + platforms[k].substring(0, 1), pri);
               } else {
                  Criteria criteria = new Criteria(Column.getColumn("SSPPPEDefaultRules", "PLATFORM"), platforms[k], 0);
                  criteria = criteria.and(Column.getColumn("SSPPPEDefaultRules", "RULE_NAME"), ruleNames[l], 0);
                  Row row = data_object.getRow("SSPPPEDefaultRules", criteria);
                  h.put(ruleNames[l] + "_" + platforms[k], rb.getString((String)row.get("RULE_VALUE")));
                  h.put(ruleNames[l] + "_POS_" + platforms[k].substring(0, 1), (String)row.get("PRIORITY"));
               }
            }
         }

         if (!h.isEmpty() && platform.equals("GINA")) {
            h.put("RESTRICTED_PATTERNS_TEXT_G", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_exclude_words_header"));
            h.put("RESTRICTED_PATTERNS_PPEPOPUP_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_restricted_patterns_text"));
            h.put("PPEPOPUP_TITLE_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_title"));
            h.put("PPEPOPUP_BUTTON_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_button_text"));
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return h;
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
         var7.printStackTrace();
      }

      return false;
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
      ArrayList policyIds = PolicyHandler.getAllPolicyIdsForDomain(domainName);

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
         var15.printStackTrace();
      }

      return dictonaries;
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
         var14.printStackTrace();
      }

      return words;
   }

   public static String getDictWordsFor(String dictName) {
      JSONObject dict = new JSONObject();
      String words = "";

      try {
         dict.put("DICTIONARY_Custom", dictName);
         words = getDictWords(dict, true);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return words;
   }

   public static void deleteDict(String dictToDelete) {
      try {
         com.manageengine.adssp.server.configuration.ppe.PPEHandler.deleteDict(dictToDelete);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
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
         String[] dictFiles = dictName.split(",");
         String lastUpdatedTime = "";

         for (String dictFileName : dictFiles) {
            File file = new File(dictDir + "\\" + dictFileName);
            Long lastUpdatedTimeLong = file.lastModified();
            String tempString = dictFileName + ":" + Long.toString(lastUpdatedTimeLong);
            lastUpdatedTime = "".equals(lastUpdatedTime) ? lastUpdatedTime + tempString : lastUpdatedTime + "," + tempString;
         }

         return str + "DICTIONARY_UPDATED_TIME=" + lastUpdatedTime + "||";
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
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void deleteAllDictsForDomain(String domainName) {
      try {
         new ArrayList();
         ArrayList policyIds = PolicyHandler.getAllPolicyIdsForDomain(domainName);

         for (int i = 0; i < policyIds.size(); i++) {
            deleteAllDictsForPolicy((Long)policyIds.get(i));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean isRPOrCPPermitted(Long policyId) {
      ArrayList columnNames = new ArrayList();
      columnNames.add("RESET_PASSWORD");
      columnNames.add("CHANGE_PASSWORD");
      Hashtable result = APCUtil.getRequiredPCValues(policyId, columnNames, "PolicyConfiguration");
      return ((String)result.get("RESET_PASSWORD")).equals("true") || ((String)result.get("CHANGE_PASSWORD")).equals("true");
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
         var24.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var23) {
            var23.printStackTrace();
         }
      }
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
         var5.printStackTrace();
      }

      return dObj;
   }

   public static boolean isPHSatisfied(Long policyId, Long loginId, String password) {
      logger.log(Level.INFO, "Password Reset history checking for loginId-" + loginId);

      try {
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
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return true;
   }

   public static int getEnforcedInGinaPolicyCount() {
      try {
         Criteria ct = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), "7", 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", ct);
         return dObj.size("SSPPasswordPolicy");
      } catch (Exception var2) {
         var2.printStackTrace();
         return 0;
      }
   }

   public static int getShowPolicyEnabledCount() {
      try {
         Criteria ct = new Criteria(Column.getColumn("SSPPasswordPolicy", "SHOW_POLICY_REQUIREMENTS"), "1", 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", ct);
         return dObj.size("SSPPasswordPolicy");
      } catch (Exception var2) {
         var2.printStackTrace();
         return 0;
      }
   }

   public static int getPasswordHistoryEnabledCount() {
      try {
         Criteria ct = new Criteria(Column.getColumn("SSPPasswordPolicy", "PASSWORD_HISTORY"), "0", 1);
         DataObject dObj = CommonUtil.getPersistence().get("SSPPasswordPolicy", ct);
         return dObj.size("SSPPasswordPolicy");
      } catch (Exception var2) {
         var2.printStackTrace();
         return 0;
      }
   }

   public static int getRating(String userName, String pwd, String oldPwd, JSONObject fields, String sessionId) throws Exception {
      if (isStrongPwd(userName, pwd, oldPwd, fields, sessionId)) {
         return 3;
      } else {
         return isSatisfied(userName, pwd, oldPwd, "Good", fields, sessionId) ? 2 : 1;
      }
   }

   public static boolean isStrongPwd(String userName, String pwd, String oldPwd, JSONObject fields, String sessionId) throws Exception {
      String finalLevel = "Strong";
      String isCusSel = (String)fields.get("FORCE_LEVEL_Custom");
      if (!isCusSel.equals("0")) {
         finalLevel = "Custom";
      }

      return isSatisfied(userName, pwd, oldPwd, finalLevel, fields, sessionId);
   }

   public static boolean isSatisfied(String userName, String pwd, String oldPwd, String level, JSONObject fields, String sessionId) throws Exception {
      String[] pPAs = new String[]{
         "MIN_LEN",
         "MAX_LEN",
         "NO_OF_SPL_CHARS",
         "EXCLUDED_WORDS",
         "START_WITH_ALPHA",
         "NUMERAL_REQ",
         "PALINDROME_REQ",
         "PREVENT_REPEATED_CHARS",
         "PREVENT_CHARS_FRM_NAME",
         "DICTIONARY",
         "UNICODE_CHARS",
         "INCREMENTAL_PWD",
         "PASSWORD_HISTORY",
         "UPPER_CASE_COUNT",
         "LOWER_CASE_COUNT",
         "DISALLOW_DIGIT_AS_LAST_CHAR"
      };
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
      level = "_" + level;
      int ind = 0;
      long minLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long maxLen = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long noOfSplCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      String exWords = (String)fields.get(pPAs[ind++] + level);
      long isStWAlpha = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isNumReq = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPalAva = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPreRepCh = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long isPreChFName = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long passPhMinLen = Long.parseLong((String)fields.get("PASS_PHRASE_LENGTH" + level));
      String dict = (String)fields.get(pPAs[ind++] + level);
      long unicodeChars = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long incremental = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long pwdHistory = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long noOfCond = Long.parseLong((String)fields.get("MIN_REQUIREMENTS_Custom"));
      long minUpperCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long minLowerCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      long lastDigit = Long.parseLong((String)fields.get(pPAs[ind++] + level));
      if (passPhMinLen <= pwd.length() && passPhMinLen != 0L) {
         return true;
      } else if (pwd.length() >= minLen
         && (maxLen == -1L || pwd.length() <= maxLen)
         && spl >= noOfSplCh
         && (exWords.equals("") || !isExWordsAva(pwd, exWords))
         && (isStWAlpha == 0L || isPwdStWAlpha(pwd, isStWAlpha))
         && (minUpperCase == 0L || isConMixedCase(pwd, upper, minUpperCase))
         && (minLowerCase == 0L || isConMixedCase(pwd, lower, minLowerCase))
         && (isNumReq == 0L || num >= isNumReq)
         && (isPalAva != 1L || !isPalindrome(pwd))
         && (isPreRepCh == 0L || !isCharsRepeated(pwd, isPreRepCh))
         && (isPreChFName == 0L || !isCharsAvaFrmUN(userName, pwd, isPreChFName))
         && (unicodeChars == 0L || unic > 0L)
         && (incremental == 0L || !isCharsAvaFrmUN(oldPwd, pwd, incremental))
         && (lastDigit == 0L || !isLastCharDigit(pwd, lastDigit))) {
         if (!dict.equals("-1")) {
            DictionaryWordFinder.getInstance();
            if (DictionaryWordFinder.isDictionaryWordMatched(pwd, fields, sessionId)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static JSONObject validatePasswordPolicy(long policyId, String pwd, String oldPwd, String loginName, String sessionId) throws Exception {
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
            "UPPER_CASE_COUNT",
            "LOWER_CASE_COUNT",
            "NUMERAL_REQ",
            "PALINDROME_REQ",
            "PREVENT_REPEATED_CHARS",
            "PREVENT_CHARS_FRM_NAME",
            "DICTIONARY",
            "UNICODE_CHARS",
            "INCREMENTAL_PWD",
            "PASSWORD_HISTORY",
            "UPPER_CASE_COUNT",
            "LOWER_CASE_COUNT",
            "DISALLOW_DIGIT_AS_LAST_CHAR"
         };
         JSONObject fields = new JSONObject();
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
               long minUpperCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long minLowerCase = Long.parseLong((String)fields.get(pPAs[ind++] + level));
               long lastDigit = Long.parseLong((String)fields.get(pPAs[ind++] + level));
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
                     condresult.put("minLen", 1);
                  } else {
                     splRule = true;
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

               if (isStWAlpha != 0L) {
                  if (isStWAlpha != 0L && isPwdStWAlpha(pwd, isStWAlpha)) {
                     condCount++;
                     condresult.put("isStWAlpha", 1);
                  } else {
                     flag++;
                     condresult.put("isStWAlpha", 0);
                  }
               }

               if (isUpperCase != 0L) {
                  if (isUpperCase != 0L && isConMixedCase(pwd, upper, minUpperCase)) {
                     condCount++;
                     condresult.put("isUpperCase", 1);
                  } else {
                     flag++;
                     condresult.put("isUpperCase", 0);
                  }
               }

               if (isLowerCase != 0L) {
                  if (isLowerCase != 0L && isConMixedCase(pwd, lower, minLowerCase)) {
                     condCount++;
                     condresult.put("isLowerCase", 1);
                  } else {
                     flag++;
                     condresult.put("isLowerCase", 0);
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

               if (isPreRepCh != 0L) {
                  if (isPreRepCh != 0L && !isCharsRepeated(pwd, isPreRepCh)) {
                     condCount++;
                     condresult.put("isPreRepCh", 1);
                  } else {
                     flag++;
                     condresult.put("isPreRepCh", 0);
                  }
               }

               if (isPreChFName != 0L) {
                  if (isPreChFName != 0L && !isCharsAvaFrmUN(loginName, pwd, isPreChFName)) {
                     condCount++;
                     condresult.put("isPreChFName", 1);
                  } else {
                     flag++;
                     condresult.put("isPreChFName", 0);
                  }
               }

               label155:
               if (!dict.equals("-1")) {
                  if (!dict.equals("-1")) {
                     DictionaryWordFinder.getInstance();
                     if (!DictionaryWordFinder.isDictionaryWordMatched(pwd, fields, sessionId)) {
                        condresult.put("dict", 1);
                        break label155;
                     }
                  }

                  splRule = true;
                  condresult.put("dict", 0);
                  String matchedDicWord = "";
                  if (fields.get("matchedDicWord") != null) {
                     matchedDicWord = (String)fields.get("matchedDicWord");
                  }

                  condresult.put("matchedDicWord", matchedDicWord);
               }

               if (unicodeChars != 0L) {
                  if (unicodeChars != 0L && unic >= unicodeChars) {
                     condCount++;
                     condresult.put("unicodeChars", 1);
                  } else {
                     flag++;
                     condresult.put("unicodeChars", 0);
                  }
               }

               if (incremental != 0L) {
                  if (incremental != 0L && !isCharsAvaFrmUN(oldPwd, pwd, incremental)) {
                     condCount++;
                     condresult.put("incremental", 1);
                  } else {
                     flag++;
                     condresult.put("incremental", 0);
                  }
               }

               if (lastDigit != 0L) {
                  if (lastDigit != 0L && !isLastCharDigit(pwd, lastDigit)) {
                     condCount++;
                     condresult.put("lastDigit", 1);
                  } else {
                     flag++;
                     condresult.put("lastDigit", 0);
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
            rating = getRating(loginName, pwd, oldPwd, fields, sessionId);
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
      } catch (Exception var72) {
         var72.printStackTrace();
         result.put("isFailed", 1);
         result.put("condresult", condresult);
         result.put("rating", 1);
         return result;
      }
   }

   public static JSONObject validatePasswordPolicy(HttpServletRequest request, String ssAction, long policyId, String loginName) throws Exception {
      JSONObject result = new JSONObject();

      try {
         String pwd = "";
         String oldPwd = "";
         if (ssAction.equals("resetPassword")) {
            pwd = SecurityHandler.getDecryptedPassword(Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("password"), request);
         } else if (ssAction.equals("changePassword")) {
            oldPwd = SecurityHandler.getDecryptedPassword(
               Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("oldPassword"), request
            );
            pwd = SecurityHandler.getDecryptedPassword(Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("newPassword"), request);
         }

         result = validatePasswordPolicy(pwd, oldPwd, policyId, loginName);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return result;
   }

   public static JSONObject validatePasswordPolicy(String pwd, String oldPwd, long policyId, String loginName) throws Exception {
      boolean isPPESatisfied = false;
      boolean isHIBPSatified = false;
      String statusMsg = "adssp.error.reset.server_side_validation_failed";
      JSONObject result = new JSONObject();

      try {
         result = validatePasswordPolicy(policyId, pwd, oldPwd, loginName, "");
         isPPESatisfied = (Integer)result.get("isFailed") == 0;
         if (isPPESatisfied) {
            isHIBPSatified = !hibpCheck(pwd);
            if (!isHIBPSatified) {
               statusMsg = "adssp.admin.integration.status_msg.hibp";
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      result.put("isHIBPSatified", isHIBPSatified);
      result.put("isPPESatisfied", isPPESatisfied);
      result.put("pwdCheckResult", isHIBPSatified && isPPESatisfied);
      result.put("statusMsg", statusMsg);
      return result;
   }

   public static String getPwdPolicyResultForAgent(String pwd, String oldPwd, long policyId, String loginName) throws Exception {
      JSONObject result = new JSONObject();
      String ret = "";
      Boolean isHIBPSatified = true;

      try {
         if (getPwdPolicyForAgent(policyId) != null) {
            result = validatePasswordPolicy(pwd, oldPwd, policyId, loginName);
         } else {
            isHIBPSatified = !hibpCheck(pwd);
            result.put("isHIBPSatified", isHIBPSatified);
            result.put("isPPESatisfied", true);
            result.put("pwdCheckResult", isHIBPSatified);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return "HIBPCheckResult="
         + result.optString("isHIBPSatified", null)
         + "||PPECheckResult="
         + result.optString("isPPESatisfied", null)
         + "||PWDCheckResult="
         + result.optString("pwdCheckResult", null)
         + "||";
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
         var9.printStackTrace();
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

   public static boolean isExWordsAva(String pwd, String exWords) {
      String[] arr = exWords.split(",");

      for (int i = 0; i < arr.length; i++) {
         if (pwd.toLowerCase().indexOf(arr[i].toLowerCase()) != -1) {
            return true;
         }
      }

      return false;
   }

   public static boolean isPwdStWAlpha(String pwd, long isStWAlpha) {
      if (isStWAlpha == 1L && pwd.charAt(0) <= 'z' && pwd.charAt(0) >= 'a') {
         return true;
      } else {
         return isStWAlpha == 2L && pwd.charAt(0) <= 'Z' && pwd.charAt(0) >= 'A'
            ? true
            : isStWAlpha == 3L && (pwd.charAt(0) > 'Z' || pwd.charAt(0) < 'A') && (pwd.charAt(0) > 'z' || pwd.charAt(0) < 'a');
      }
   }

   public static boolean isConMixedCase(String pwd, long val, long minVal) {
      return val >= minVal;
   }

   public static boolean isLastCharDigit(String pwd, long lastDigit) {
      return lastDigit == 1L && Character.isDigit(pwd.charAt(pwd.length() - 1))
         || lastDigit == 2L
            && (
               pwd.charAt(pwd.length() - 1) <= 'Z' && pwd.charAt(pwd.length() - 1) >= 'A'
                  || pwd.charAt(pwd.length() - 1) <= 'z' && pwd.charAt(pwd.length() - 1) >= 'a'
            );
   }

   public static void deleteUnusedDictforPolicy(String policyId, String currentDicts) {
      try {
         ArrayList dictFiles = getDictFiles();

         for (int i = 0; i < dictFiles.size(); i++) {
            String dict = (String)dictFiles.get(i);
            String temp = dict.substring(0, dict.length() - 4);
            temp = temp.indexOf(95) != -1 ? temp.substring(temp.lastIndexOf(95)) : temp;
            if (temp.equals("_" + policyId) && currentDicts.indexOf(dict) == -1) {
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
               File file = new File(dictDir + dict);
               file.delete();
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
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
         var9.printStackTrace();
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
      int block_length = Integer.parseInt(encrypted_password.substring(encrypted_password.lastIndexOf(44) + 1));
      int[] encrypted_bytes = new int[block_length + 1];
      int iterator = 0;

      for (String s : encrypted_password.split(",")) {
         encrypted_bytes[iterator++] = Integer.parseInt(s);
      }

      ADSNativeHandler nativeHandler = new ADSNativeHandler();
      return nativeHandler.getDecryptedText(encrypted_bytes, encryptionKey);
   }

   public static String resetToDefaultCustomMsg(Long policyId, String platform) {
      String result = "success";

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPPPECustomizedRules", "POLICY_ID"), policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPPECustomizedRules", "PLATFORM"), platform, 0));
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var4) {
         result = "failure";
         var4.printStackTrace();
      }

      return result;
   }
}
