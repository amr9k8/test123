package com.manageengine.ads.fw.onpremise.passwordpolicy;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.security.auth.login.CredentialExpiredException;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class PasswordPolicyHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String dictionaryWords = null;

   public static JSONObject getPasswordPolicyCriteria() {
      JSONObject passwordPolicyCriteria = new JSONObject();

      try {
         String passwordPolicyName = ForcePasswordResetUtil.getResetPasswordParamValue("PASSWORD_POLICY_NAME", "DEFAULT_PASSWORD_POLICY");
         Criteria criteria = new Criteria(new Column("ADSPasswordPolicyConfiguration", "PASSWORD_POLICY_NAME"), passwordPolicyName, 0);
         DataObject DO = CommonUtil.getPersistence().get("ADSPasswordPolicyConfiguration", criteria);
         passwordPolicyCriteria = JSONUtil.getTableFirstRowAsJSON(DO, "ADSPasswordPolicyConfiguration");
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in PasswordPolicyHandler : ", (Throwable)var4);
      }

      return passwordPolicyCriteria;
   }

   public static JSONObject verifyWithPasswordPolicy(String loginName, String newPassword, String oldPassword) throws Exception {
      JSONObject conditionResult = new JSONObject();

      try {
         JSONObject policyReq = getPasswordPolicyCriteria();
         JSONObject charCount = getIndividualCharTypeCounts(newPassword, policyReq);
         int splCharInPassword = charCount.optInt("SPL_CHAR_COUNT");
         int invalidSplCharCount = charCount.optInt("INVALID_SPL_CHAR_COUNT");
         int lowerCaseInPassword = charCount.optInt("LOWERCASE_COUNT");
         int upperCaseInPassword = charCount.optInt("UPPERCASE_COUNT");
         int numberCaseInPassword = charCount.optInt("NUMERICAL_COUNT");
         int unicodeCharInPassword = charCount.optInt("UNICODE_CHAR");
         int minLength = policyReq.optInt("MIN_LENGTH");
         int maxLength = policyReq.optInt("MAX_LENGTH");
         int splCharCount = policyReq.optInt("SPL_CHAR_COUNT");
         int upperCaseCount = policyReq.optInt("UPPERCASE_COUNT");
         int lowerCaseCount = policyReq.optInt("LOWERCASE_COUNT");
         int numericalCount = policyReq.optInt("NUMERICAL_COUNT");
         int unicodeCharCount = policyReq.optInt("UNICODE_CHAR");
         int startWithAlpha = policyReq.optInt("START_WITH_ALPHA");
         int palindromeCheck = policyReq.optInt("PALINDROME_CHECK");
         int preventRepeatedChar = policyReq.optInt("PREVENT_REPEATED_CHAR");
         int preventCharFromName = policyReq.optInt("PREVENT_CHAR_FROM_NAME");
         String excludeWords = policyReq.optString("EXCLUDE_WORDS", null);
         int incrementalPwd = policyReq.optInt("INCREMENTAL_PWD");
         int excludeDictionaryWord = policyReq.optInt("EXCLUDE_DICTIONARY_WORDS");
         int passPhraseLength = policyReq.optInt("PASS_PHRASE_LENGTH");
         int noOfConditions = 0;
         int conditionSuccess = 0;
         if (passPhraseLength != 0) {
            noOfConditions++;
            if (newPassword.length() >= passPhraseLength) {
               conditionSuccess++;
            } else {
               conditionResult.put("PASS_PHRASE_LENGTH", 0);
            }
         }

         if (minLength != 0) {
            noOfConditions++;
            if (newPassword.length() >= minLength) {
               conditionSuccess++;
            } else {
               conditionResult.put("MIN_LENGTH", 0);
            }
         }

         if (maxLength != 0) {
            noOfConditions++;
            if (newPassword.length() <= maxLength) {
               conditionSuccess++;
            } else {
               conditionResult.put("MAX_LENGTH", 0);
            }
         }

         if (splCharCount != 0) {
            noOfConditions++;
            if (splCharInPassword >= splCharCount && invalidSplCharCount == 0) {
               conditionSuccess++;
            } else {
               conditionResult.put("SPL_CHAR_COUNT", 0);
            }
         }

         if (lowerCaseCount != 0) {
            noOfConditions++;
            if (lowerCaseInPassword >= lowerCaseCount) {
               conditionSuccess++;
            } else {
               conditionResult.put("LOWERCASE_COUNT", 0);
            }
         }

         if (upperCaseCount != 0) {
            noOfConditions++;
            if (upperCaseInPassword >= upperCaseCount) {
               conditionSuccess++;
            } else {
               conditionResult.put("UPPERCASE_COUNT", 0);
            }
         }

         if (numericalCount != 0) {
            noOfConditions++;
            if (numberCaseInPassword >= numericalCount) {
               conditionSuccess++;
            } else {
               conditionResult.put("NUMERICAL_COUNT", 0);
            }
         }

         if (unicodeCharCount != 0) {
            noOfConditions++;
            if (unicodeCharInPassword >= unicodeCharCount) {
               conditionSuccess++;
            } else {
               conditionResult.put("UNICODE_CHAR", 0);
            }
         }

         if (startWithAlpha != 0) {
            noOfConditions++;
            if (isPwdStartsWithAlpha(newPassword, startWithAlpha)) {
               conditionSuccess++;
            } else {
               conditionResult.put("START_WITH_ALPHA", 0);
            }
         }

         if (palindromeCheck != 0) {
            noOfConditions++;
            if (!isPalindrome(newPassword)) {
               conditionSuccess++;
            } else {
               conditionResult.put("PALINDROME_CHECK", 0);
            }
         }

         if (preventRepeatedChar != 0) {
            noOfConditions++;
            if (!isCharacterRepeated(newPassword, preventRepeatedChar)) {
               conditionSuccess++;
            } else {
               conditionResult.put("PREVENT_REPEATED_CHAR", 0);
            }
         }

         if (preventCharFromName != 0) {
            noOfConditions++;
            if (!isSubStringMatches(loginName, newPassword, preventCharFromName)) {
               conditionSuccess++;
            } else {
               conditionResult.put("PREVENT_CHAR_FROM_NAME", 0);
            }
         }

         if (excludeWords != null && !excludeWords.equals("")) {
            noOfConditions++;
            String[] excludeWordsArray = excludeWords.split(",");
            if (!isExcludeWordsPresent(newPassword, excludeWordsArray)) {
               conditionSuccess++;
            } else {
               conditionResult.put("EXCLUDE_WORDS", 0);
            }
         }

         if (incrementalPwd != 0 && oldPassword != null) {
            noOfConditions++;
            if (!isSubStringMatches(oldPassword, newPassword, incrementalPwd)) {
               conditionSuccess++;
            } else {
               conditionResult.put("INCREMENTAL_PWD", 0);
            }
         }

         if (excludeDictionaryWord != 0) {
            noOfConditions++;
            String result = dictionaryCheck(newPassword);
            if (result != null && !result.equals("")) {
               conditionResult.put("EXCLUDE_DICTIONARY_WORDS", result);
            } else {
               conditionSuccess++;
            }
         }

         if (noOfConditions == conditionSuccess) {
            conditionResult.put("sSTATUS", "Satisfies password policy");
         } else {
            conditionResult.put("LOGIN_NAME", loginName);
            conditionResult.put("eSTATUS", "Not satisfies password policy");
         }
      } catch (Exception var30) {
         out.log(Level.INFO, "Exception in PasswordPolicyHandler : ", (Throwable)var30);
         conditionResult.put("eSTATUS", "Unable to verify password policy");
      }

      return conditionResult;
   }

   public static JSONObject getIndividualCharTypeCounts(String password, JSONObject policyCriteria) {
      JSONObject charCount = new JSONObject();
      int lowerCase = 0;
      int upperCase = 0;
      int numberCase = 0;
      int unicodeChar = 0;
      int splChar = 0;
      int invalidSplChar = 0;

      for (int i = 0; i < password.length(); i++) {
         if (password.charAt(i) <= 'z' && password.charAt(i) >= 'a') {
            lowerCase++;
         } else if (password.charAt(i) <= 'Z' && password.charAt(i) >= 'A') {
            upperCase++;
         } else if (password.charAt(i) <= '9' && password.charAt(i) >= '0') {
            numberCase++;
         } else if (password.charAt(i) <= '/' && password.charAt(i) >= ' '
            || password.charAt(i) <= '@' && password.charAt(i) >= ':'
            || password.charAt(i) <= '`' && password.charAt(i) >= '['
            || password.charAt(i) <= '~' && password.charAt(i) >= '{') {
            if (policyCriteria.has("ALLOWED_SPL_CHARS") && !((String)policyCriteria.get("ALLOWED_SPL_CHARS")).isEmpty()) {
               String regex = "[" + (String)policyCriteria.get("ALLOWED_SPL_CHARS") + "]";
               if (Pattern.matches(regex, String.valueOf(password.charAt(i)))) {
                  splChar++;
               } else {
                  invalidSplChar++;
               }
            } else {
               splChar++;
            }
         } else if (password.charAt(i) > 127) {
            unicodeChar++;
         }
      }

      charCount.put("LOWERCASE_COUNT", lowerCase);
      charCount.put("UPPERCASE_COUNT", upperCase);
      charCount.put("NUMERICAL_COUNT", numberCase);
      charCount.put("SPL_CHAR_COUNT", splChar);
      charCount.put("INVALID_SPL_CHAR_COUNT", invalidSplChar);
      charCount.put("UNICODE_CHAR", unicodeChar);
      return charCount;
   }

   public static boolean isPwdStartsWithAlpha(String password, int startWithAlpha) {
      Character ch = password.charAt(0);
      if ((startWithAlpha & 1) != 0 && ch <= 'Z' && ch >= 'A') {
         return true;
      } else if ((startWithAlpha & 2) != 0 && ch <= 'z' && ch >= 'a') {
         return true;
      } else {
         return (startWithAlpha & 4) == 0 || (ch > '/' || ch < ' ') && (ch > '@' || ch < ':') && (ch > '`' || ch < '[') && (ch > '~' || ch < '{')
            ? (startWithAlpha & 8) != 0 && Character.isDigit(ch)
            : true;
      }
   }

   public static boolean isPalindrome(String password) {
      password = password.toLowerCase();
      int n = password.length();

      for (int i = 0; i < n / 2; i++) {
         if (password.charAt(i) != password.charAt(n - i - 1)) {
            return false;
         }
      }

      return true;
   }

   public static boolean isCharacterRepeated(String password, int preventRepeatedChar) {
      password = password.toLowerCase();
      boolean same = false;
      int repeatCharacterCount = preventRepeatedChar;
      if (password.length() < preventRepeatedChar + 1) {
         return false;
      } else {
         for (int i = 0; i < password.length() - repeatCharacterCount; i++) {
            int count = 1;

            for (int j = i; j <= i + repeatCharacterCount && j < password.length() - 1 && password.charAt(j) == password.charAt(j + 1); j++) {
               count++;
            }

            if (count > preventRepeatedChar) {
               same = true;
               break;
            }
         }

         return same;
      }
   }

   public static boolean isSubStringMatches(String givenSubString, String password, int preventCharFromName) {
      boolean isMatches = false;

      try {
         String passwordInLowerCase = password.toLowerCase();
         String givenString = givenSubString.toLowerCase();

         for (int i = 0; i < givenString.length(); i++) {
            int condition = preventCharFromName != -1 ? i + preventCharFromName : i + givenString.length();
            if (condition <= givenString.length()) {
               String check = givenString.substring(i, condition);
               if (passwordInLowerCase.contains(check)) {
                  isMatches = true;
                  break;
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return isMatches;
   }

   public static boolean isExcludeWordsPresent(String password, String[] arr) {
      for (int i = 0; i < arr.length; i++) {
         if (password.toLowerCase().indexOf(arr[i].toLowerCase()) != -1) {
            return true;
         }
      }

      return false;
   }

   public static String dictionaryCheck(String password) throws Exception {
      if (dictionaryWords == null) {
         dictionaryWords = getDictWords();
      }

      String dictWords = dictionaryWords;
      String[] arr = dictWords.split(Pattern.quote("||"));

      for (int i = 0; i < arr.length; i++) {
         if (arr[i].length() > 0 && password.toLowerCase().indexOf(arr[i].toLowerCase()) != -1) {
            return arr[i];
         }
      }

      return null;
   }

   public static String getDictWords() throws Exception {
      StringBuilder sb = new StringBuilder();
      String words = "";
      BufferedReader br = null;

      try {
         String dictionaryDirectory = ForcePasswordResetUtil.getResetPasswordParamValue("DICTIONARY_DIRECTORY");
         String dictionaryFiles = ForcePasswordResetUtil.getResetPasswordParamValue("DICTIONARY_FILES");
         String[] dictionaryFilesArray = dictionaryFiles.split(",");

         for (String eachFile : dictionaryFilesArray) {
            String path = System.getProperty("user.dir") + File.separator + ".." + dictionaryDirectory + File.separator;
            String fileName = path + eachFile;
            br = new BufferedReader(new FileReader(fileName));

            for (String line = br.readLine(); line != null; line = br.readLine()) {
               sb.append(line);
               sb.append("||");
            }

            br.close();
         }

         words = sb.toString();
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         if (br != null) {
            br.close();
         }
      }

      return words;
   }

   public static void validatePassword(String loginName, String domainName, String serviceName) throws LoginException, DataAccessException {
      out.log(Level.FINEST, "validatePassword invoked with loginName :: [{0}] and serviceName :: [{1}]", new Object[]{"*****", serviceName});

      try {
         DataObject passwordDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
         String status = (String)passwordDO.getFirstValue("AaaPasswordStatus", "STATUS");
         out.log(Level.FINEST, "isValid invoked for password with status : {0}", status);
         if (doesChangePasswordonLoginExist(passwordDO.getFirstRow("AaaPasswordStatus"))) {
            if (isChangePasswordonLogin(passwordDO.getFirstRow("AaaPasswordStatus"))) {
               if (status.equals("NEW")) {
                  throw new LoginException("CHANGE_PASSWORD_ON_FIRST_LOGIN");
               }

               throw new CredentialExpiredException("Password validity period expired");
            }
         } else if (status.equals("NEW")) {
            if ((Boolean)passwordDO.getFirstValue("AaaPasswordProfile", "CHPASSWD_ONFL")) {
               throw new LoginException("CHANGE_PASSWORD_ON_FIRST_LOGIN");
            }

            setActivePasswordStatus(loginName, serviceName, domainName);
         } else if (isPwdPolicyExpiryPwdEnabled() && status.equals("EXPIRED")) {
            Row passStatusRow = passwordDO.getFirstRow("AaaPasswordStatus");
            Row passProfileRow = passwordDO.getFirstRow("AaaPasswordProfile");
            int afterExpLogin = (Integer)passStatusRow.get("AFTEREXP_LOGIN") + 1;
            int loginAfterExp = (Integer)passProfileRow.get("LOGIN_AFTEREXP");
            out.log(
               Level.FINEST, "after expiry login count = {0}, where allowed count = {1}", new Object[]{new Integer(afterExpLogin), new Integer(loginAfterExp)}
            );
            if (loginAfterExp < afterExpLogin) {
               passStatusRow.set("AFTEREXP_LOGIN", new Integer(afterExpLogin));
               passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               passwordDO.updateRow(passStatusRow);
               CommonUtil.getPersistence().update(passwordDO);
               throw new CredentialExpiredException("Password expired");
            }

            passStatusRow.set("AFTEREXP_LOGIN", new Integer(afterExpLogin));
            passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            passwordDO.updateRow(passStatusRow);
            CommonUtil.getPersistence().update(passwordDO);
         } else {
            Long expireAt = (Long)passwordDO.getFirstValue("AaaPasswordStatus", "EXPIREAT");
            long now = System.currentTimeMillis();
            out.log(Level.FINEST, "Password expire time obtained is : {0}, tobe verified against : {1}", new Object[]{expireAt, new Long(now)});
            if (expireAt == -1L) {
               out.log(Level.FINEST, "not validating password expiry as the value is set to -1");
            } else if (expireAt < now) {
               out.log(Level.INFO, "Password validity period is lesser than current time, i.e, PasswordExpired");
               Row passStatusRow = passwordDO.getFirstRow("AaaPasswordStatus");
               passStatusRow.set("STATUS", "EXPIRED");
               if (doesChangePasswordonLoginExist(passwordDO.getFirstRow("AaaPasswordStatus"))) {
                  passStatusRow.set("CHANGE_PWD_ON_LOGIN", true);
               }

               passStatusRow.set("AFTEREXP_LOGIN", new Integer(0));
               passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               passwordDO.updateRow(passStatusRow);
               CommonUtil.getPersistence().update(passwordDO);
               throw new CredentialExpiredException("Password validity period expired");
            }
         }
      } catch (DataAccessException var9) {
         throw new PAMException("DataAccessException occured while fetching account password Dataobject", var9);
      }
   }

   public static JSONObject getPasswordExpiry(Long userId) {
      JSONObject passwordExpiryObj = new JSONObject();

      try {
         Criteria passwordExpiryCriteria = new Criteria(Column.getColumn("AaaAccount", "ACCOUNT_ID"), userId, 0);
         SelectQueryImpl passwordExpiryQuery = new SelectQueryImpl(Table.getTable("AaaAccount"));
         passwordExpiryQuery.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaAccount", "ACCOUNT_ID"),
               Column.getColumn("AaaPasswordStatus", "EXPIREAT"),
               Column.getColumn("AaaAccPassword", "ACCOUNT_ID"),
               Column.getColumn("AaaAccPassword", "PASSWORD_ID"),
               Column.getColumn("AaaPassword", "PASSWORD_ID"),
               Column.getColumn("AaaPasswordStatus", "PASSWORD_ID"),
               Column.getColumn("AaaPassword", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPasswordProfile", "EXPEW_THRES")
            )
         );
         passwordExpiryQuery.addJoin(
            new Join(Table.getTable("AaaAccount"), Table.getTable("AaaAccPassword"), new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1)
         );
         passwordExpiryQuery.addJoin(
            new Join(Table.getTable("AaaAccPassword"), Table.getTable("AaaPassword"), new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
         );
         passwordExpiryQuery.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordProfile"), new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, 1)
         );
         passwordExpiryQuery.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordStatus"), new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
         );
         passwordExpiryQuery.setCriteria(passwordExpiryCriteria);
         DataObject passwordExpiryDO = CommonUtil.getPersistence().get(passwordExpiryQuery);
         Row passwordStatusRow = passwordExpiryDO.getFirstRow("AaaPasswordStatus");
         int expiryThreshold = (Integer)passwordExpiryDO.getFirstRow("AaaPasswordProfile").get("EXPEW_THRES");
         long passwordExpiryMillis = (Long)passwordStatusRow.get("EXPIREAT");
         if (passwordExpiryMillis - System.currentTimeMillis() > 0L && passwordExpiryMillis - System.currentTimeMillis() < expiryThreshold * 86400000) {
            passwordExpiryObj.put("PASSWORD_EXPIRY_THRESHOLD_REACHED", true);
         } else {
            passwordExpiryObj.put("PASSWORD_EXPIRY_THRESHOLD_REACHED", false);
         }

         passwordExpiryObj.put("PASSWORD_EXPIRY_MILLIS", passwordExpiryMillis);
      } catch (DataAccessException var9) {
         out.log(Level.SEVERE, "Exception occurred in method getPasswordExpiry in PasswordPolicyHandler", (Throwable)var9);
      }

      return passwordExpiryObj;
   }

   public static boolean isPwdPolicyExpiryPwdEnabled() {
      boolean isPasswordExpirySet = false;
      PasswordPolicyAdapter passwordPolicyAdapter = null;

      try {
         passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
         Criteria passwordProfileCriteria = passwordPolicyAdapter.getMickeyPwdProfileCriteria();
         if (passwordProfileCriteria != null) {
            SelectQueryImpl passwordExpirySQI = new SelectQueryImpl(Table.getTable("AaaPasswordProfile"));
            passwordExpirySQI.addSelectColumns(
               Arrays.asList(
                  Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
                  Column.getColumn("AaaPasswordProfile", "NAME"),
                  Column.getColumn("AaaPasswordProfile", "EXP_AFTER")
               )
            );
            passwordExpirySQI.setCriteria(passwordProfileCriteria);
            DataObject passwordDO = CommonUtil.getPersistence().get(passwordExpirySQI);
            Row passwordProfileRow = passwordDO.getFirstRow("AaaPasswordProfile");
            if ((Integer)passwordProfileRow.get("EXP_AFTER") != -1) {
               isPasswordExpirySet = true;
            }
         } else {
            out.log(Level.SEVERE, "Unable to fetch password policy criteria");
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "Exception occurred in method isPasswordExpirySet in PasswordPolicyHandler", (Throwable)var6);
      }

      return isPasswordExpirySet;
   }

   public static int getPasswordHistory() {
      int passwordHistory = -1;
      PasswordPolicyAdapter passwordPolicyAdapter = null;

      try {
         passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
         Criteria passwordProfileCriteria = passwordPolicyAdapter.getMickeyPwdProfileCriteria();
         if (passwordProfileCriteria != null) {
            SelectQueryImpl passwordHistorySQI = new SelectQueryImpl(Table.getTable("AaaPasswordProfile"));
            passwordHistorySQI.addSelectColumns(
               Arrays.asList(
                  Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
                  Column.getColumn("AaaPasswordProfile", "NAME"),
                  Column.getColumn("AaaPasswordProfile", "NUMOF_OLDPASSWD")
               )
            );
            passwordHistorySQI.setCriteria(passwordProfileCriteria);
            DataObject passwordDO = CommonUtil.getPersistence().get(passwordHistorySQI);
            Row passwordProfileRow = passwordDO.getFirstRow("AaaPasswordProfile");
            passwordHistory = (Integer)passwordProfileRow.get("NUMOF_OLDPASSWD");
         } else {
            out.log(Level.SEVERE, "Unable to fetch password policy criteria");
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "Exception occurred in method isPasswordHistorySet in PasswordPolicyHandler", (Throwable)var6);
      }

      return passwordHistory;
   }

   public static void setActivePasswordStatus(String loginName, String serviceName, String domainName) {
      try {
         out.log(Level.FINEST, "updating password status to ACTIVE");
         DataObject passwordDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
         Row passStatusRow = passwordDO.getFirstRow("AaaPasswordStatus");
         passStatusRow.set("STATUS", "ACTIVE");
         if (doesChangePasswordonLoginExist(passwordDO.getFirstRow("AaaPasswordStatus"))) {
            passStatusRow.set("CHANGE_PWD_ON_LOGIN", false);
         }

         passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
         passwordDO.updateRow(passStatusRow);
         CommonUtil.getPersistence().update(passwordDO);
      } catch (DataAccessException var5) {
         throw new RuntimeException(var5);
      }
   }

   public static boolean doesChangePasswordonLoginExist(Row passStatusRow) throws DataAccessException {
      boolean changePasswordonLogin = false;
      if (passStatusRow != null) {
         List<String> colList = passStatusRow.getColumns();
         if (colList.contains("CHANGE_PWD_ON_LOGIN")) {
            changePasswordonLogin = true;
         }
      }

      return changePasswordonLogin;
   }

   private static boolean isChangePasswordonLogin(Row passWordStatusRow) throws DataAccessException {
      boolean changePasswordonLogin = false;
      if (passWordStatusRow != null) {
         changePasswordonLogin = (Boolean)passWordStatusRow.get("CHANGE_PWD_ON_LOGIN");
      }

      return changePasswordonLogin;
   }

   static void setPasswordPolicy(JSONObject policy, ResponseBuilder responseBuilder) throws Exception {
      PasswordPolicyAdapter passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
      Criteria passwordProfileCriteria = passwordPolicyAdapter.getMickeyPwdProfileCriteria();
      Criteria adsPwdPolicyCriteria = passwordPolicyAdapter.getPwdPolicyCriteria();
      if (passwordProfileCriteria != null && adsPwdPolicyCriteria != null) {
         DataObject adsPwdPolicyDO = CommonUtil.getPersistence().get("ADSPasswordPolicyConfiguration", adsPwdPolicyCriteria);
         SelectQueryImpl passwordSQI = new SelectQueryImpl(Table.getTable("AaaPassword"));
         passwordSQI.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaPassword", "PASSWORD_ID"),
               Column.getColumn("AaaPassword", "CREATEDTIME"),
               Column.getColumn("AaaPassword", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPassword", "PASSWDRULE_ID")
            )
         );
         passwordSQI.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPasswordProfile", "NAME"),
               Column.getColumn("AaaPasswordProfile", "EXP_AFTER"),
               Column.getColumn("AaaPasswordProfile", "CHPASSWD_ONFL"),
               Column.getColumn("AaaPasswordProfile", "NUMOF_OLDPASSWD")
            )
         );
         passwordSQI.addSelectColumn(Column.getColumn("AaaPasswordStatus", "*"));
         passwordSQI.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordProfile"), new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, 1)
         );
         passwordSQI.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordStatus"), new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
         );
         DataObject passwordDO = CommonUtil.getPersistence().get(passwordSQI);
         Row passwordProfileRow = passwordDO.getRow("AaaPasswordProfile", passwordProfileCriteria);
         Row adsPwdPolicyRow = adsPwdPolicyDO.getFirstRow("ADSPasswordPolicyConfiguration");
         if (policy.getBoolean("IS_PASSWORD_EXPIRY_SET")) {
            int policyExpPeriod = policy.getInt("PASSWORD_EXPIRY");
            int configuredExpPeriod = (Integer)passwordProfileRow.get("EXP_AFTER");
            if (configuredExpPeriod != policyExpPeriod) {
               Criteria passwordStatusCriteria = new Criteria(Column.getColumn("AaaPasswordStatus", "STATUS"), "ACTIVE", 0)
                  .or(Column.getColumn("AaaPasswordStatus", "STATUS"), "NEW", 0);
               Row passwordStatusRow = null;
               Criteria passwordCriteria = null;
               Row passwordRow = null;
               Iterator passwordStatusItr = passwordDO.getRows("AaaPasswordStatus", passwordStatusCriteria);

               while (passwordStatusItr.hasNext()) {
                  passwordStatusRow = (Row)passwordStatusItr.next();
                  passwordCriteria = new Criteria(Column.getColumn("AaaPassword", "PASSWORD_ID"), passwordStatusRow.get("PASSWORD_ID"), 0);
                  passwordRow = passwordDO.getRow("AaaPassword", passwordCriteria);
                  long expAt = -1L;
                  if (policyExpPeriod != -1) {
                     long createdTime = (Long)passwordRow.get("CREATEDTIME");
                     expAt = createdTime + policyExpPeriod * 24 * 60 * 60 * 1000L;
                  }

                  passwordStatusRow.set("EXPIREAT", new Long(expAt));
                  passwordStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
                  passwordDO.updateRow(passwordStatusRow);
               }
            }

            passwordProfileRow.set("EXP_AFTER", policy.getInt("PASSWORD_EXPIRY"));
            adsPwdPolicyRow.set("PASSWORD_EXPIRY_VALUE", policy.get("PASSWORD_EXPIRY"));
         } else {
            if ((Integer)passwordProfileRow.get("EXP_AFTER") != -1) {
               Criteria passwordStatusCriteria = new Criteria(Column.getColumn("AaaPasswordStatus", "STATUS"), "ACTIVE", 0)
                  .or(Column.getColumn("AaaPasswordStatus", "STATUS"), "NEW", 0);
               Row passwordStatusRow = null;
               Iterator passwordStatusItr = passwordDO.getRows("AaaPasswordStatus", passwordStatusCriteria);

               while (passwordStatusItr.hasNext()) {
                  passwordStatusRow = (Row)passwordStatusItr.next();
                  passwordStatusRow.set("EXPIREAT", -1);
                  passwordDO.updateRow(passwordStatusRow);
               }
            }

            passwordProfileRow.set("EXP_AFTER", -1);
         }

         if (policy.getBoolean("IS_PASSWORD_HISTORY_SET")) {
            int passwordHistory = policy.getInt("PASSWORD_HISTORY");
            int configuredPasswordHistory = (Integer)passwordProfileRow.get("NUMOF_OLDPASSWD");
            passwordProfileRow.set("NUMOF_OLDPASSWD", passwordHistory);
            adsPwdPolicyRow.set("PASSWORD_HISTORY_VALUE", policy.get("PASSWORD_HISTORY"));
            if (configuredPasswordHistory > passwordHistory) {
               SelectQueryImpl accountsSelectQuery = new SelectQueryImpl(Table.getTable("AaaAccount"));
               accountsSelectQuery.addSelectColumns(Arrays.asList(Column.getColumn("AaaAccount", "LOGIN_ID"), Column.getColumn("AaaAccount", "ACCOUNT_ID")));
               accountsSelectQuery.addJoin(
                  new Join(Table.getTable("AaaAccount"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1)
               );
               accountsSelectQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), CommonUtil.getApplicationDomainName(), 0));
               DataObject accountDo = CommonUtil.getPersistence().get(accountsSelectQuery);
               Iterator<Row> accountItr = accountDo.getRows("AaaAccount");
               List<Long> accountIdList = new ArrayList<>();

               while (accountItr.hasNext()) {
                  Row accountRow = accountItr.next();
                  accountIdList.add((Long)accountRow.get("ACCOUNT_ID"));
               }

               popOldPasswordsForAccounts(accountIdList, passwordHistory);
            }
         } else {
            passwordProfileRow.set("NUMOF_OLDPASSWD", -1);
            Criteria passwordStatusCriteria = new Criteria(Column.getColumn("AaaPasswordStatus", "STATUS"), "OLD", 0);
            DeleteQueryImpl deleteQuery = new DeleteQueryImpl("AaaPassword");
            deleteQuery.addJoin(
               new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordStatus"), new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
            );
            deleteQuery.setCriteria(passwordStatusCriteria);
            CommonUtil.getPersistence().delete(deleteQuery);
         }

         if (policy.has("PASSWORD_EXPIRY") && policy.get("PASSWORD_EXPIRY").equals("")) {
            adsPwdPolicyRow.set("PASSWORD_EXPIRY_VALUE", -1);
         }

         if (policy.has("PASSWORD_HISTORY") && policy.get("PASSWORD_HISTORY").equals("")) {
            adsPwdPolicyRow.set("PASSWORD_HISTORY_VALUE", -1);
         }

         passwordProfileRow.set("CHPASSWD_ONFL", policy.getBoolean("CHANGE_PASSWORD_ON_FIRST_LOGIN"));
         passwordDO.updateRow(passwordProfileRow);
         adsPwdPolicyRow.set("MIN_LENGTH", policy.getInt("MINIMUM_LENGTH"));
         adsPwdPolicyDO.updateRow(adsPwdPolicyRow);
         CommonUtil.getPersistence().update(passwordDO);
         CommonUtil.getPersistence().update(adsPwdPolicyDO);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         out.log(Level.INFO, "Password policy updated");
      } else {
         out.log(Level.SEVERE, "Unable to fetch password policy criteria");
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   static void getPasswordPolicy(ResponseBuilder responseBuilder) throws Exception {
      JSONObject policy = new JSONObject();
      PasswordPolicyAdapter passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
      Criteria passwordProfileCriteria = passwordPolicyAdapter.getMickeyPwdProfileCriteria();
      Criteria adsPwdPolicyCriteria = passwordPolicyAdapter.getPwdPolicyCriteria();
      if (passwordProfileCriteria != null && adsPwdPolicyCriteria != null) {
         SelectQueryImpl adsPwdPolicySQI = new SelectQueryImpl(Table.getTable("ADSPasswordPolicyConfiguration"));
         adsPwdPolicySQI.addSelectColumn(Column.getColumn("ADSPasswordPolicyConfiguration", "*"));
         adsPwdPolicySQI.setCriteria(adsPwdPolicyCriteria);
         SelectQueryImpl passwordSQI = new SelectQueryImpl(Table.getTable("AaaPassword"));
         passwordSQI.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaPassword", "PASSWORD_ID"),
               Column.getColumn("AaaPassword", "CREATEDTIME"),
               Column.getColumn("AaaPassword", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPassword", "PASSWDRULE_ID")
            )
         );
         passwordSQI.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
               Column.getColumn("AaaPasswordProfile", "NAME"),
               Column.getColumn("AaaPasswordProfile", "EXP_AFTER"),
               Column.getColumn("AaaPasswordProfile", "CHPASSWD_ONFL"),
               Column.getColumn("AaaPasswordProfile", "NUMOF_OLDPASSWD")
            )
         );
         passwordSQI.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordProfile"), new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, 1)
         );
         DataObject adsPwdPolicyDO = CommonUtil.getPersistence().get(adsPwdPolicySQI);
         DataObject passwordDO = CommonUtil.getPersistence().get(passwordSQI);
         Row passwordProfileRow = passwordDO.getRow("AaaPasswordProfile", passwordProfileCriteria);
         Row adsPwdPolicyRow = adsPwdPolicyDO.getFirstRow("ADSPasswordPolicyConfiguration");
         int passwordHistory = (Integer)passwordProfileRow.get("NUMOF_OLDPASSWD");
         int passwordExpiry = (Integer)passwordProfileRow.get("EXP_AFTER");
         if (passwordExpiry != -1) {
            policy.put("IS_PASSWORD_EXPIRY_SET", true);
            policy.put("PASSWORD_EXPIRY", passwordExpiry);
         } else {
            policy.put("IS_PASSWORD_EXPIRY_SET", false);
            int adsPasswordExpiry = (Integer)adsPwdPolicyRow.get("PASSWORD_EXPIRY_VALUE");
            if (adsPasswordExpiry == -1) {
               policy.put("PASSWORD_EXPIRY", "");
            } else {
               policy.put("PASSWORD_EXPIRY", adsPasswordExpiry);
            }
         }

         if (passwordHistory != -1) {
            policy.put("IS_PASSWORD_HISTORY_SET", true);
            policy.put("PASSWORD_HISTORY", passwordHistory);
         } else {
            policy.put("IS_PASSWORD_HISTORY_SET", false);
            int adsPasswordHistory = (Integer)adsPwdPolicyRow.get("PASSWORD_HISTORY_VALUE");
            if (adsPasswordHistory == -1) {
               policy.put("PASSWORD_HISTORY", "");
            } else {
               policy.put("PASSWORD_HISTORY", adsPasswordHistory);
            }
         }

         policy.put("CHANGE_PASSWORD_ON_FIRST_LOGIN", passwordProfileRow.get("CHPASSWD_ONFL"));
         policy.put("MINIMUM_LENGTH", (Integer)adsPwdPolicyRow.get("MIN_LENGTH"));
         policy.put("MAX_LENGTH", (Integer)adsPwdPolicyRow.get("MAX_LENGTH"));
         responseBuilder.setResponse(policy);
      } else {
         out.log(Level.SEVERE, "Unable to fetch password policy criteria");
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
      }
   }

   public static boolean isPwdPolicyChangePwdEnabled() {
      boolean changePwdOnFirstLogin = false;
      PasswordPolicyAdapter passwordPolicyAdapter = null;

      try {
         passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
         Criteria passwordProfileCriteria = passwordPolicyAdapter.getMickeyPwdProfileCriteria();
         if (passwordProfileCriteria != null) {
            SelectQueryImpl passwordExpirySQI = new SelectQueryImpl(Table.getTable("AaaPasswordProfile"));
            passwordExpirySQI.addSelectColumns(
               Arrays.asList(
                  Column.getColumn("AaaPasswordProfile", "PASSWDPROFILE_ID"),
                  Column.getColumn("AaaPasswordProfile", "NAME"),
                  Column.getColumn("AaaPasswordProfile", "CHPASSWD_ONFL")
               )
            );
            passwordExpirySQI.setCriteria(passwordProfileCriteria);
            DataObject passwordDO = CommonUtil.getPersistence().get(passwordExpirySQI);
            Row passwordProfileRow = passwordDO.getFirstRow("AaaPasswordProfile");
            changePwdOnFirstLogin = (Boolean)passwordProfileRow.get("CHPASSWD_ONFL");
         } else {
            out.log(Level.SEVERE, "Unable to fetch password policy criteria");
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "Exception occurred in method isChangePasswordonFirstLoginEnabled in PasswordPolicyHandler", (Throwable)var6);
      }

      return changePwdOnFirstLogin;
   }

   public static void popOldPasswordsForAccounts(List<Long> accountIds, int passwordHistory) throws DataAccessException {
      if (passwordHistory != -1 && !accountIds.isEmpty()) {
         SortColumn sortCol = new SortColumn("AaaPassword", "CREATEDTIME", true);
         Criteria expiredPasswordCriteria = new Criteria(Column.getColumn("AaaAccOldPassword", "ACCOUNT_ID"), accountIds.toArray(), 8);
         SelectQueryImpl expiredPasswordQuery = new SelectQueryImpl(Table.getTable("AaaAccOldPassword"));
         expiredPasswordQuery.addSelectColumns(
            Arrays.asList(
               Column.getColumn("AaaAccOldPassword", "ACCOUNT_ID"),
               Column.getColumn("AaaAccOldPassword", "OLDPASSWORD_ID"),
               Column.getColumn("AaaPassword", "PASSWORD_ID"),
               Column.getColumn("AaaPassword", "CREATEDTIME"),
               Column.getColumn("AaaPasswordStatus", "PASSWORD_ID"),
               Column.getColumn("AaaPasswordStatus", "EXPIREAT"),
               Column.getColumn("AaaAccount", "ACCOUNT_ID")
            )
         );
         expiredPasswordQuery.addJoin(
            new Join(Table.getTable("AaaAccOldPassword"), Table.getTable("AaaPassword"), new String[]{"OLDPASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
         );
         expiredPasswordQuery.addJoin(
            new Join(Table.getTable("AaaPassword"), Table.getTable("AaaPasswordStatus"), new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1)
         );
         expiredPasswordQuery.addJoin(
            new Join(Table.getTable("AaaAccOldPassword"), Table.getTable("AaaAccount"), new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1)
         );
         expiredPasswordQuery.setCriteria(expiredPasswordCriteria);
         expiredPasswordQuery.addSortColumn(sortCol);
         DataObject passwordDo = CommonUtil.getPersistence().get(expiredPasswordQuery);
         Iterator<Row> accountRows = passwordDo.getRows("AaaAccount");

         while (accountRows.hasNext()) {
            Row accountRow = accountRows.next();
            List<String> tableList = new ArrayList<>();
            tableList.add("AaaAccOldPassword");
            DataObject expiredPasswordDO = passwordDo.getDataObject(tableList, accountRow);
            int totalCount = expiredPasswordDO.size("AaaAccOldPassword");

            for (int currentCount = 0; currentCount < totalCount - passwordHistory; currentCount++) {
               passwordDo.deleteRow(expiredPasswordDO.getFirstRow("AaaAccOldPassword"));
            }
         }

         CommonUtil.getPersistence().update(passwordDo);
      }
   }
}
