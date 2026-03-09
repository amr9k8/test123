package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import java.security.SecureRandom;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SQAAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(SQAAuthenticator.class.getName());

   public static String queAnsPolicy(JSONObject requestObject, Long policyId, String operation) {
      String message = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);

      try {
         Hashtable hash = new Hashtable();
         Integer totalQuestions = 0;
         String[] qNo = new String[]{
            "PRE_DEFINED_QUESTIONS", "USER_DEFINED_QUESTIONS", "QUES_MIN_LENGTH", "QUES_MAX_LENGTH", "ANS_MIN_LENGTH", "ANS_MAX_LENGTH"
         };
         if (requestObject.has("PRE_DEFINED_QUESTIONS")) {
            int PRE_DEFINED_QUESTIONS = requestObject.getInt("PRE_DEFINED_QUESTIONS");
            int USER_DEFINED_QUESTIONS = requestObject.getInt("USER_DEFINED_QUESTIONS");
            int QUES_MIN_LENGTH = requestObject.getInt("QUES_MIN_LENGTH");
            int QUES_MAX_LENGTH = requestObject.getInt("QUES_MAX_LENGTH");
            int ANS_MIN_LENGTH = requestObject.getInt("ANS_MIN_LENGTH");
            int ANS_MAX_LENGTH = requestObject.getInt("ANS_MAX_LENGTH");
            int questionCount = (int)getQuestionsCount(policyId);
            if (questionCount < PRE_DEFINED_QUESTIONS) {
               throw new Exception("INVALID PARAMS");
            }

            if (QUES_MIN_LENGTH <= 0
               || QUES_MAX_LENGTH <= 0
               || ANS_MIN_LENGTH <= 0
               || ANS_MAX_LENGTH <= 0
               || PRE_DEFINED_QUESTIONS < 0
               || USER_DEFINED_QUESTIONS < 0) {
               throw new Exception("adssp.common.alert.enter_positive_no");
            }

            if (PRE_DEFINED_QUESTIONS == 0 && USER_DEFINED_QUESTIONS == 0) {
               throw new Exception("adssp_admin_policies_policy_config_alert_atleast_one_que_ans");
            }

            if (QUES_MIN_LENGTH >= QUES_MAX_LENGTH) {
               throw new Exception("adssp.admin.policies.policy_config.alert_min_que_less_max_que");
            }

            if (ANS_MIN_LENGTH >= ANS_MAX_LENGTH) {
               throw new Exception("adssp.admin.policies.policy_config.alert_min_ans_less_max_ans");
            }

            for (String str : qNo) {
               Integer value = requestObject.getInt(str);
               if (str.equals("PRE_DEFINED_QUESTIONS") || str.equals("USER_DEFINED_QUESTIONS")) {
                  totalQuestions = totalQuestions + value;
               }

               hash.put(str, value);
            }
         } else {
            hash = getQASettings();
         }

         if (operation.equals("add")) {
            addQASettings(policyId, hash);
         } else {
            ArrayList preDefinedList = getQuestionDetails(policyId);
            long mandatoryCount = 0L;

            for (int i = 1; i < preDefinedList.size(); i++) {
               JSONObject prop = (JSONObject)preDefinedList.get(i);
               String mandatory = (String)prop.get("MANDATORY");
               if (mandatory.equalsIgnoreCase("yes")) {
                  mandatoryCount++;
               }
            }

            Integer randomQuesVal = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "RANDOM_QUES", "SSPQASettings"));
            if (randomQuesVal > totalQuestions) {
               throw new Exception("adssp.admin.server_settings.failed_to_save_stgs");
            }

            if (((Integer)hash.get("PRE_DEFINED_QUESTIONS")).intValue() >= mandatoryCount) {
               setQASettings(policyId, hash);
            }
         }
      } catch (Exception var20) {
         var20.printStackTrace();
         message = var20.getMessage();
      }

      return message;
   }

   private static Hashtable getQASettings() {
      Hashtable hash = new Hashtable();

      try {
         hash.put("PRE_DEFINED_QUESTIONS", 2);
         hash.put("USER_DEFINED_QUESTIONS", 0);
         hash.put("QUES_MIN_LENGTH", 5);
         hash.put("QUES_MAX_LENGTH", 255);
         hash.put("ANS_MIN_LENGTH", 5);
         hash.put("ANS_MAX_LENGTH", 255);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return hash;
   }

   public static JSONObject getQASettings(Long policyId) {
      JSONObject qaProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPQASettings", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPQASettings");
            qaProps.put("PRE_DEFINED_QUESTIONS", r.get("PRE_DEFINED_QUESTIONS"));
            qaProps.put("USER_DEFINED_QUESTIONS", r.get("USER_DEFINED_QUESTIONS"));
            qaProps.put("QUES_MIN_LENGTH", r.get("QUES_MIN_LENGTH"));
            qaProps.put("QUES_MAX_LENGTH", r.get("QUES_MAX_LENGTH"));
            qaProps.put("ANS_MIN_LENGTH", r.get("ANS_MIN_LENGTH"));
            qaProps.put("ANS_MAX_LENGTH", r.get("ANS_MAX_LENGTH"));
            qaProps.put("DENY_DUP_ANS", r.get("DENY_DUP_ANS"));
            qaProps.put("DENY_WORD_FRM_QUE", r.get("DENY_WORD_FRM_QUE"));
            qaProps.put("DENY_USER_NAME_AS_ANS", r.get("DENY_USER_NAME_AS_ANS"));
            qaProps.put("PREVENT_MUL_BYTE_CHAR", r.get("PREVENT_MUL_BYTE_CHAR"));
            qaProps.put("RANDOM_QUES", r.get("RANDOM_QUES"));
         }

         qaProps.put("HIDE_ANSWER", MFAUtil.getRequiredPCValue(policyId, "HIDE_ANSWER", "SSPSecurity"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return qaProps;
   }

   public static JSONObject getAdvancedQASettings(Long policyId) {
      JSONObject qaSettings = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPQASettings", crit);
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
         dataObject = CommonUtil.getPersistence().get("SSPSecurity", crit);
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

   public static void addQASettings(Long policyId, Hashtable hash) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPQASettings");
         r.set("POLICY_ID", policyId);
         Enumeration e = hash.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            r.set(key, hash.get(key));
         }

         obj.addRow(r);
         CommonUtil.getPersistence().add(obj);
         addQuestionDetails(policyId);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void addQuestionDetails(Long pId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), pId, 0);
         DataObject o = CommonUtil.getPersistence().get("SSPSecretQues", c);
         if (o.isEmpty()) {
            DataObject obj = CommonUtil.getPersistence().constructDataObject();
            o = CommonUtil.getPersistence().get("SSPBuildInQ", (Criteria)null);
            Iterator it = o.getRows("SSPBuildInQ");

            while (it.hasNext()) {
               Row buildInQRow = (Row)it.next();
               Row newRow = new Row("SSPSecretQues");
               newRow.set("POLICY_ID", pId);
               newRow.set("QUESTION_TEXT", (String)buildInQRow.get("QUESTION_TEXT"));
               obj.addRow(newRow);
            }

            CommonUtil.getPersistenceLite().add(obj);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void setQASettings(Long policyId, Hashtable hash) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPQASettings", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPQASettings");
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               r.set(key, hash.get(key));
            }

            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         } else {
            addQASettings(policyId, hash);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static ArrayList getQuestionDetails(Long pId) {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tN = "SSPSecretQues";
         Criteria crit = new Criteria(Column.getColumn(tN, "POLICY_ID"), pId, 0);
         if (pId == 0L) {
            crit = (Criteria)null;
            tN = "SSPBuildInQ";
         }

         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(tN));
         sq.addSelectColumn(Column.getColumn(tN, "*"));
         sq.setCriteria(crit);
         sq.addSortColumn(new SortColumn(Column.getColumn(tN, "QUESTION_ID"), true));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject prop = new JSONObject();
            prop.put("QUESTION_ID", dataSet.getLong("QUESTION_ID"));
            prop.put("QUESTION_TEXT", dataSet.getString("QUESTION_TEXT"));
            prop.put("QUESTION_TYPE", "PreDefined");
            if (pId != 0L) {
               prop.put("MANDATORY", dataSet.getString("MANDATORY"));
            } else {
               prop.put("MANDATORY", "No");
            }

            list.add(prop);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }
      }

      return list;
   }

   public static ArrayList getUsedQuestions(Long policyId) {
      ArrayList list = new ArrayList();

      try {
         DataObject o = CommonUtil.getPersistence().get("SSPBuildInQAMap", (Criteria)null);
         Criteria crit = new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSecretQues", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSecretQues");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long qId = (Long)r.get("QUESTION_ID");
               Criteria c = new Criteria(Column.getColumn("SSPBuildInQAMap", "QUESTION_ID"), qId, 0);
               Row r1 = o.getRow("SSPBuildInQAMap", c);
               if (r1 != null && !list.contains(qId)) {
                  list.add(qId);
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return list;
   }

   public static void updateQuestionDetails(JSONObject questionDetails, Long policyId) throws Exception {
      if (questionDetails != null && questionDetails.length() > 0) {
         JSONObject existingQuestionDetails = questionDetails.getJSONObject("OLD_QUESTION_DETAILS");
         JSONArray newQuestionDetails = questionDetails.getJSONArray("NEW_QUESTIONS_ARRAY");
         int mandatoryCount = 0;
         int totalCount = existingQuestionDetails.length() + newQuestionDetails.length();
         int predef = getQASettings(policyId).getInt("PRE_DEFINED_QUESTIONS");
         if (totalCount >= predef) {
            if (existingQuestionDetails.length() > 0) {
               ArrayList qIds = new ArrayList();
               Iterator iterator = existingQuestionDetails.keys();

               while (iterator.hasNext()) {
                  String key = (String)iterator.next();
                  qIds.add(Long.valueOf(key));
               }

               if (questionDetails.has("TEMP_QUES_ID")) {
                  qIds.add(questionDetails.getLong("TEMP_QUES_ID"));
               }

               Criteria crit = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_ID"), qIds.toArray(), 9);
               Criteria policyCriteria = new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0);
               CommonUtil.getPersistence().delete(crit.and(policyCriteria));
               Criteria var18 = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_ID"), qIds.toArray(), 8);
               DataObject obj = CommonUtil.getPersistence().get("SSPSecretQues", var18.and(policyCriteria));
               if (!obj.isEmpty()) {
                  Iterator rowIterator = obj.getRows("SSPSecretQues");

                  while (rowIterator.hasNext()) {
                     Row row = (Row)rowIterator.next();
                     String questionId = Long.toString((Long)row.get("QUESTION_ID"));
                     if (existingQuestionDetails.has(questionId)) {
                        JSONObject questionDetail = existingQuestionDetails.getJSONObject(questionId);
                        if (questionDetail.optBoolean("IS_MANDATORY", false)) {
                           mandatoryCount++;
                        }

                        row.set("QUESTION_TEXT", questionDetail.optString("QUESTION_TEXT", null));
                        row.set("MANDATORY", questionDetail.optBoolean("IS_MANDATORY") ? "Yes" : "No");
                     }

                     obj.updateRow(row);
                  }
               }

               CommonUtil.getPersistence().update(obj);
            }

            if (newQuestionDetails.length() > 0) {
               DataObject dataObject = CommonUtil.getPersistence().constructDataObject();

               for (int i = 0; i < newQuestionDetails.length(); i++) {
                  JSONObject questionDetail = newQuestionDetails.getJSONObject(i);
                  if (questionDetail.optBoolean("IS_MANDATORY", false)) {
                     mandatoryCount++;
                  }

                  Row questionRow = new Row("SSPSecretQues");
                  questionRow.set("POLICY_ID", policyId);
                  questionRow.set("QUESTION_TEXT", questionDetail.optString("QUESTION_TEXT", null));
                  questionRow.set("MANDATORY", questionDetail.optBoolean("IS_MANDATORY") ? "Yes" : "No");
                  dataObject.addRow(questionRow);
               }

               CommonUtil.getPersistence().add(dataObject);
            }

            int randomQue = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "RANDOM_QUES", "SSPQASETTINGS"));
            if (randomQue != -1 && randomQue < mandatoryCount) {
               MFAUtil.setRequestedPCValues(policyId, "SSPQASettings", new JSONObject().put("RANDOM_QUES", mandatoryCount));
            }
         }
      }
   }

   public static ArrayList getMandatoryCount(Long policyId) {
      ArrayList manIds = new ArrayList();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPSecretQues", "MANDATORY"), "Yes", 0, false);
         c = c.and(new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPSecretQues", c);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPSecretQues");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               manIds.add((Long)row.get("QUESTION_ID"));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return manIds;
   }

   public static boolean deleteUserQuestions(Long loginId) {
      try {
         Criteria preCrit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginId, 0, false);
         CommonUtil.getPersistence().delete(preCrit);
         Criteria userCrit = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), loginId, 0, false);
         CommonUtil.getPersistence().delete(userCrit);
         EnrollmentHandler.removeRegistered(loginId, MFAConfigurationHandler.SQA_VERIFICATION_ID);
         return true;
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static void addAnswer(Long policyId, String answer, Row row) {
      try {
         String twoWay = MFAUtil.getRequiredPCValue(policyId, "ENCRYPT_TWO_WAY", "SSPSecurity");
         if (twoWay.equals("1")) {
            row.set("ANSWER_TWO_WAY", answer);
            row.set("SALT", "");
            row.set("ANSWER_TEXT", "");
         } else {
            String salt = String.valueOf(System.currentTimeMillis());
            String algorithm = MFAUtil.getAlgorithm(policyId);
            row.set("ALGORITHM", algorithm);
            row.set("ANSWER_TEXT", AuthUtil.getEncryptedPassword(answer, salt, algorithm));
            row.set("ANSWER_TEXT_CASE_INSENSITIVE", AuthUtil.getEncryptedPassword(answer.toLowerCase(), salt, algorithm));
            row.set("SALT", salt);
            row.set("ANSWER_TWO_WAY", "");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void addBuildInQA(Long loginId, Long policyId, HashMap ansProp) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         if (obj.isEmpty()) {
            for (Long qId : ansProp.keySet()) {
               Row r = new Row("SSPBuildInQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_ID", qId);
               addAnswer(policyId, (String)ansProp.get(qId), r);
               obj.addRow(r);
            }

            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void addCustomQA(Long loginId, Long policyId, ArrayList qaList) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         if (obj.isEmpty()) {
            for (int i = 0; i < qaList.size(); i++) {
               Properties p = (Properties)qaList.get(i);
               Row r = new Row("SSPCustomQAMap");
               r.set("USER_LOGIN_ID", loginId);
               r.set("QUESTION_TEXT", p.get("Q_TEXT"));
               addAnswer(policyId, (String)p.get("A_TEXT"), r);
               obj.addRow(r);
            }

            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void register(Long loginId, Long policyId, JSONObject requestObject) throws Exception {
      JSONObject qaRegData = new JSONObject(ClientEncryptionHandler.getPlainText(requestObject.optString("QA_REG_DATA", "")));
      JSONArray mQIds = qaRegData.optJSONArray("manQuest");
      JSONArray pqIds = qaRegData.optJSONArray("preQuest");
      LinkedHashMap<Long, String> buildInQA = new LinkedHashMap<>();
      if (mQIds != null) {
         JSONArray manAnsArray = qaRegData.optJSONArray("manAns");

         for (int i = 0; i < mQIds.length(); i++) {
            buildInQA.put(mQIds.getLong(i), manAnsArray.getString(i));
         }
      }

      if (pqIds != null) {
         JSONArray preAnsArray = qaRegData.optJSONArray("preAns");

         for (int i = 0; i < pqIds.length(); i++) {
            buildInQA.put(pqIds.getLong(i), preAnsArray.getString(i));
         }
      }

      JSONArray userQuesArray = qaRegData.optJSONArray("userQues");
      ArrayList qaList = new ArrayList();
      if (userQuesArray != null) {
         JSONArray userAnsArray = qaRegData.optJSONArray("userAns");

         for (int i = 0; i < userQuesArray.length(); i++) {
            Properties p = new Properties();
            p.put("Q_TEXT", userQuesArray.getString(i));
            p.put("A_TEXT", userAnsArray.getString(i));
            qaList.add(p);
         }
      }

      if (!buildInQA.isEmpty() || !qaList.isEmpty()) {
         deleteUserQuestions(loginId);
      }

      if (!buildInQA.isEmpty()) {
         addBuildInQA(loginId, policyId, buildInQA);
      }

      if (!qaList.isEmpty()) {
         addCustomQA(loginId, policyId, qaList);
      }

      EnrollmentHandler.register(loginId, MFAConfigurationHandler.SQA_VERIFICATION_ID, System.currentTimeMillis());
   }

   public static String getQuestion(ArrayList quesList, Long qId) {
      String que = "";

      try {
         for (int i = 0; i < quesList.size(); i++) {
            JSONObject prop = (JSONObject)quesList.get(i);
            Long quesId = prop.getLong("QUESTION_ID");
            if (quesId.equals(qId)) {
               que = prop.optString("QUESTION_TEXT", null);
               break;
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return que;
   }

   public static boolean isValidMultiByteChar(String str) {
      for (int i = 0; i < str.length(); i++) {
         if (str.charAt(i) > 127) {
            return false;
         }
      }

      return true;
   }

   private static Boolean validateQA(
      JSONArray ansArray, JSONArray quesArray, Properties prop, ArrayList preDefQues, JSONObject result, ADSSPResourceBundle rb, List uniqueQuesList
   ) throws Exception {
      String errorStatus = "";
      String errorMessage = "";
      Boolean isValid = true;
      String preventMulByteChar = (String)prop.get("preventMulByteChar");
      String denyUsernameAsAns = (String)prop.get("denyUsernameAsAns");
      String userName = (String)prop.get("userName");
      int i = 0;

      while (i < quesArray.length()) {
         int preAnsLen = ansArray.getString(i).length();
         int minAnsLen = (Integer)prop.get("minAnsLen");
         int maxAnsLen = (Integer)prop.get("maxAnsLen");
         if ("1".equals(denyUsernameAsAns) && ansArray.getString(i).equalsIgnoreCase(userName)) {
            errorStatus = "error";
            errorMessage = "adssp_domain_user_reset_qa_dont_use_username_ans";
            isValid = false;
            break;
         }

         if ("1".equals(preventMulByteChar) && !isValidMultiByteChar(ansArray.getString(i))) {
            errorStatus = "error";
            errorMessage = "adssp_domain_user_reset_qa_sel_ques_alert_double_byte";
            isValid = false;
            break;
         }

         if (preDefQues == null) {
            int quesLen = quesArray.getString(i).length();
            int minQuesLen = (Integer)prop.get("minQuesLength");
            int maxQuesLen = (Integer)prop.get("maxQuesLength");
            if (quesLen < minQuesLen || quesLen > maxQuesLen) {
               errorStatus = "error";
               errorMessage = MessageFormat.format(rb.getString("adssp.enrollment.sec_qa.alert_the_ques_should_between_to_chars_long"), minQuesLen, maxQuesLen);
               isValid = false;
               break;
            }
         }

         if (preAnsLen >= minAnsLen && preAnsLen <= maxAnsLen) {
            String que = preDefQues == null ? quesArray.getString(i) : rb.getString(getQuestion(preDefQues, quesArray.getLong(i)));
            if ("1".equalsIgnoreCase(prop.getProperty("denyWords"))) {
               for (String word : que.split(" ")) {
                  if (word.equalsIgnoreCase(ansArray.getString(i))) {
                     errorStatus = "error";
                     errorMessage = "adssp.enrollment.sec_qa.alert_dont_use_qwords";
                     isValid = false;
                     break;
                  }
               }
            }

            if (!uniqueQuesList.contains(que.trim())) {
               uniqueQuesList.add(que.trim());
               i++;
               continue;
            }

            errorStatus = "error";
            errorMessage = "adssp_domain_user_reset_qa_sel_ques_alert_same_ques";
            isValid = false;
            break;
         }

         errorStatus = "error";
         errorMessage = MessageFormat.format(rb.getString("adssp.enrollment.sec_qa.alert_the_ans_should_between_to_chars_long"), minAnsLen, maxAnsLen);
         isValid = false;
         break;
      }

      result.put("STATUS", errorStatus);
      result.put("MESSAGE", errorMessage);
      return isValid;
   }

   private static Boolean isDuplicateAnsExist(String[] answers, JSONObject result) throws Exception {
      for (int i = 0; i < answers.length - 1; i++) {
         for (int j = i + 1; j < answers.length; j++) {
            if (answers[i].equals(answers[j])) {
               result.put("STATUS", "error");
               result.put("MESSAGE", "adssp.enrollment.sec_qa.use_different_ans");
               return true;
            }
         }
      }

      return false;
   }

   public static void validate(Long policyId, JSONObject requestObject, JSONObject result) throws Exception {
      String errorStatus = "success";
      String errorMessage = "adssp.common.text.success";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);

      try {
         ArrayList preDefinedList = getQuestionDetails(policyId);
         ArrayList uniqueQuesList = new ArrayList();
         JSONObject qaProps = getQASettings(policyId);
         int preQues = qaProps.getInt("PRE_DEFINED_QUESTIONS");
         int userQues = qaProps.getInt("USER_DEFINED_QUESTIONS");
         int minQuesLength = qaProps.getInt("QUES_MIN_LENGTH");
         int maxQuesLength = qaProps.getInt("QUES_MAX_LENGTH");
         int minAnsLength = qaProps.getInt("ANS_MIN_LENGTH");
         int maxAnsLength = qaProps.getInt("ANS_MAX_LENGTH");
         String dupAns = qaProps.optString("DENY_DUP_ANS", null);
         String denyWords = qaProps.optString("DENY_WORD_FRM_QUE", null);
         String preventMulByteChar = qaProps.optString("PREVENT_MUL_BYTE_CHAR", null);
         String denyUsernameAsAns = qaProps.optString("DENY_USER_NAME_AS_ANS", null);
         String userName = ((EnrollmentToken)((HttpSession)requestObject.get("SESSION")).getAttribute("ENROLLMENT_TOKEN")).getLoginName();
         JSONObject qaRegData = new JSONObject(ClientEncryptionHandler.getPlainText(requestObject.optString("QA_REG_DATA", "")));
         JSONArray mQIds = qaRegData.optJSONArray("manQuest");
         JSONArray pqIds = qaRegData.optJSONArray("preQuest");
         JSONArray userQuesArray = qaRegData.optJSONArray("userQues");
         int manQues = mQIds != null ? mQIds.length() : 0;
         int totalNoOfQuestions = (preQues > manQues ? preQues : manQues) + userQues;
         List<String> allAns = new ArrayList<>();
         Properties prop = new Properties();
         prop.put("minAnsLen", minAnsLength);
         prop.put("maxAnsLen", maxAnsLength);
         prop.put("denyWords", denyWords);
         prop.put("preventMulByteChar", preventMulByteChar);
         prop.put("denyUsernameAsAns", denyUsernameAsAns);
         prop.put("userName", userName);
         if (mQIds == null && pqIds == null && userQuesArray == null) {
            errorStatus = "failure";
            errorMessage = "adssp.common.text.failure";
         }

         if (pqIds != null && pqIds.length() > preQues) {
            throw new Exception("number of admin defined questions constraints violated");
         }

         if (pqIds != null && pqIds.length() > 0) {
            JSONArray preAnsArray = qaRegData.optJSONArray("preAns");

            for (int i = 0; i < preAnsArray.length(); i++) {
               allAns.add(preAnsArray.getString(i));
            }

            if (!validateQA(preAnsArray, pqIds, prop, preDefinedList, result, rb, uniqueQuesList)) {
               return;
            }
         }

         if (mQIds != null) {
            JSONArray manAnsArray = qaRegData.optJSONArray("manAns");

            for (int i = 0; i < manAnsArray.length(); i++) {
               allAns.add(manAnsArray.getString(i));
            }

            if (!validateQA(manAnsArray, mQIds, prop, preDefinedList, result, rb, uniqueQuesList)) {
               return;
            }
         }

         if (userQuesArray != null && userQuesArray.length() > userQues) {
            throw new Exception("number of user defined questions constraints violated");
         }

         if (userQuesArray != null && userQuesArray.length() > 0) {
            JSONArray userAnsArray = qaRegData.optJSONArray("userAns");

            for (int i = 0; i < userAnsArray.length(); i++) {
               allAns.add(userAnsArray.getString(i));
            }

            prop.put("minQuesLength", minQuesLength);
            prop.put("maxQuesLength", maxQuesLength);
            if (!validateQA(userAnsArray, userQuesArray, prop, null, result, rb, uniqueQuesList)) {
               return;
            }
         }

         if (allAns.size() != totalNoOfQuestions) {
            throw new Exception("number of total questions constraints violated");
         }

         String[] allAnsArr = allAns.toArray(new String[0]);
         if (dupAns.equals("1") && isDuplicateAnsExist(allAnsArr, result)) {
            return;
         }
      } catch (Exception var30) {
         errorStatus = "error";
         errorMessage = rb.getString("adssp.domain_user.enrollment.status_msg.failure");
         var30.printStackTrace();
      }

      result.put("STATUS", errorStatus);
      result.put("MESSAGE", errorMessage);
   }

   public static ArrayList getQuestionList(Long loginId, JSONObject requestObject) {
      ArrayList list = new ArrayList();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/ApplicationResources", (Locale)requestObject.get("LOCALE"));
         Criteria crit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("SSPBuildInQAMap", crit);
         if (!o.isEmpty()) {
            Iterator it = o.getRows("SSPBuildInQAMap");

            while (it.hasNext()) {
               JSONObject prop = new JSONObject();
               Row r = (Row)it.next();
               Long qId = (Long)r.get("QUESTION_ID");
               Criteria c = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_ID"), qId, 0);
               DataObject dObj = CommonUtil.getPersistence().get("SSPSecretQues", c);
               Row row = dObj.getFirstRow("SSPSecretQues");
               String qT = (String)row.get("QUESTION_TEXT");
               String qText = rb.getString(qT);
               prop.put("QUESTION_ID", qId);
               prop.put("QUESTION_TEXT", qText);
               prop.put("QUESTION_TYPE", "PreDefined");
               prop.put("IS_MANDATORY", ((String)row.get("MANDATORY")).equalsIgnoreCase("Yes"));
               list.add(prop);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return list;
   }

   public static ArrayList getLoginQuestions(Long loginId, JSONObject requestObject) {
      ArrayList questionList = new ArrayList();

      try {
         questionList = getQuestionList(loginId, requestObject);
         Criteria crit = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPCustomQAMap", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPCustomQAMap", crit);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject prop = new JSONObject();
               prop.put("QUESTION_ID", r.get("QUESTION_ID"));
               prop.put("QUESTION_TEXT", r.get("QUESTION_TEXT"));
               prop.put("QUESTION_TYPE", "CustomDefined");
               prop.put("IS_MANDATORY", false);
               questionList.add(prop);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return questionList;
   }

   public static Boolean isUserQuestionExist(Long loginId) {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join j = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         Join join = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addSelectColumn(new Column(null, "*"));
         sq.addJoin(j);
         sq.addJoin(join);
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         sq.setCriteria(c);
         DataObject o = CommonUtil.getPersistence().get(sq);
         if (o.size("SSPBuildInQAMap") > 0) {
            return true;
         }

         if (o.size("SSPCustomQAMap") > 0) {
            return true;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return false;
   }

   public static boolean verifyAnswers(Long loginId, Long qId, String ansText, String tableName, Long policyId) {
      boolean status = false;

      try {
         String passwordColumn = "ANSWER_TEXT";
         Criteria crit = new Criteria(Column.getColumn(tableName, "USER_LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "QUESTION_ID"), qId, 0));
         DataObject o = CommonUtil.getPersistence().get(tableName, crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow(tableName);
            String salt = (String)r.get("SALT");
            String algorithm = (String)r.get("ALGORITHM");
            String ansDBText = "";
            String caseSensitive = MFAUtil.getRequiredPCValue(policyId, "SQA_CASE_SENSITIVE", "SSPQASettings");
            if (!caseSensitive.equals("1")) {
               ansText = ansText.toLowerCase();
               passwordColumn = r.get("ANSWER_TEXT_CASE_INSENSITIVE") != null && !"".equals((String)r.get("ANSWER_TEXT_CASE_INSENSITIVE"))
                  ? passwordColumn + "_CASE_INSENSITIVE"
                  : passwordColumn;
            }

            if (!salt.equals("")) {
               ansDBText = (String)r.get(passwordColumn);
               String encAnswer = AuthUtil.getEncryptedPassword(ansText, salt, algorithm);
               if (encAnswer.equals(ansDBText)) {
                  status = true;
               }
            } else {
               ansDBText = (String)r.get("ANSWER_TWO_WAY");
               if (!caseSensitive.equals("1")) {
                  ansDBText = ansDBText.toLowerCase();
               }

               if (ansText.equals(ansDBText)) {
                  status = true;
               }
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return status;
   }

   private static Boolean verifyAnswers(Long questionId, String quesType, String ans, Long loginId, Long policyId) {
      Boolean isValidAns = false;

      try {
         String tableName = "SSPBuildInQAMap";
         if (quesType.equalsIgnoreCase("CustomDefined")) {
            tableName = "SSPCustomQAMap";
         }

         isValidAns = verifyAnswers(loginId, questionId, ans, tableName, policyId);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return isValidAns;
   }

   public static Hashtable validateAnswer(Long loginId, Long policyId, JSONObject requestObject, String disAllQ) throws Exception {
      Hashtable ret = new Hashtable();
      Boolean authenticated = false;
      String statusMessage = "adssp.security.que.rp.ua.page.invalid.answer";

      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         JSONArray qSize = mfaProps.getJSONArray("QUESTION_LIST");
         JSONArray showList = mfaProps.getJSONArray("QUE_SHOW_LIST");
         JSONArray ansAr = new JSONArray(ClientEncryptionHandler.getPlainText(requestObject.optString("Ans", null)));
         ArrayList checkQueId = new ArrayList();
         Boolean isValidAns = true;
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;

         for (int i = 0; i < showList.length() && isValidAns; i++) {
            JSONArray secQueAnswered = mfaProps.optJSONArray("SEC_QUE_ANSWERED");
            if (secQueAnswered == null) {
               secQueAnswered = new JSONArray();
            }

            ArrayList answered = CommonUtil.jsonArrayToArrayList(secQueAnswered);
            JSONObject queDetails = showList.getJSONObject(i);
            Long qId = queDetails.getLong("QUESTION_ID");
            String queType = queDetails.optString("QUESTION_TYPE", null);
            if (checkQueId.contains(qId) || answered.contains(qId)) {
               isValidAns = false;
               break;
            }

            checkQueId.add(qId);
            isValidAns = verifyAnswers(qId, queType, ansAr.optString(i), loginId, policyId);
            if (!isValidAns) {
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  "adssp.domain_user.enrollment.sec_q.heading",
                  isModuleEnabled ? 2 : 6,
                  "adssp.login.tfa.audit_invalid_security_answer"
               );
               break;
            }
         }

         if (isModuleEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, isValidAns, requestObject);
            authenticated = prop.optBoolean("STATUS");
            if (prop.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
               statusMessage = "adssp.security.que.rp.ua.page.account.blocked";
            }
         } else {
            authenticated = isValidAns;
         }

         if (disAllQ.equals("1") && ansAr.length() != qSize.length()) {
            authenticated = false;
         }
      } catch (Exception var21) {
         authenticated = false;
         var21.printStackTrace();
      }

      ret.put("authenticated", authenticated);
      ret.put("statusMessage", statusMessage);
      return ret;
   }

   public static void validateSQA(Long loginId, Long policyId, JSONObject requestObject, JSONObject result) {
      try {
         Boolean authenticated = false;
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String operation = mfaProps.optString("OPERATION", null);
         String isGina = mfaProps.optString("IS_GINA", null);
         JSONArray qList = mfaProps.getJSONArray("QUESTION_LIST");
         String isIdentityForced = "";
         String disAllQ = MFAUtil.getRequiredPCValue(policyId, "DIS_ALL_QUES", "SSPQASettings");
         Hashtable status = validateAnswer(loginId, policyId, requestObject, disAllQ);
         authenticated = (Boolean)status.get("authenticated");
         String statusMsg = (String)status.get("statusMessage");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            result.put("STATUS", "FAILURE").put("MESSAGE", "adssp.security.que.rp.ua.page.invalid.answer");
            throw new Exception(statusMsg);
         }

         if (!authenticated) {
            result.put("STATUS", "FAILURE");
            result.put("MESSAGE", "adssp.security.que.rp.ua.page.invalid.answer");
         }

         if (disAllQ.equals("0") && authenticated) {
            JSONArray secQueAnswered = mfaProps.optJSONArray("SEC_QUE_ANSWERED");
            JSONArray queShowList = mfaProps.getJSONArray("QUE_SHOW_LIST");
            Long qId = queShowList.getJSONObject(0).getLong("QUESTION_ID");
            if (secQueAnswered == null) {
               secQueAnswered = new JSONArray();
            }

            ArrayList answered = CommonUtil.jsonArrayToArrayList(secQueAnswered);
            if (answered.isEmpty() || !answered.contains(qId)) {
               answered.add(qId);
            }

            mfaProps.put("SEC_QUE_ANSWERED", answered);

            for (int i = 0; i < qList.length(); i++) {
               String json = qList.get(i).toString();
               JSONObject prop = new JSONObject(json);
               Long queId = new Long(((Integer)prop.get("QUESTION_ID")).intValue());
               if (!answered.contains(queId)) {
                  ArrayList showList = new ArrayList();
                  showList.add(prop);
                  mfaProps.put("QUE_SHOW_LIST", showList);
                  return;
               }
            }
         }

         if (authenticated) {
            mfaProps.put("IS_ANSWERS_VERIFIED", true);
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   public static Long getDefaultQuestionId(Long policyId) {
      Long resQId = 0L;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0, false);
         crit = crit.and(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), "adssp.xml.qadesign.alert_select_qn", 0, false);
         DataObject obj = CommonUtil.getPersistence().get("SSPSecretQues", crit);
         Iterator it = obj.getRows("SSPSecretQues");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            resQId = (Long)r.get("QUESTION_ID");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return resQId;
   }

   public static void setQueList(JSONObject requestObject) {
      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         Long policyId = mfaProps.getLong("POLICY_ID");
         Long loginId = mfaProps.getLong("LOGIN_ID");
         ArrayList questionList = getLoginQuestions(loginId, requestObject);
         int ranQue = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "RANDOM_QUES", "SSPQASettings"));
         if (ranQue > 0 && ranQue < questionList.size()) {
            ArrayList MandatoryQList = new ArrayList();
            ArrayList nonMandatoryQList = new ArrayList();

            for (int i = 0; i < questionList.size(); i++) {
               JSONObject jObj = (JSONObject)questionList.get(i);
               if (jObj.optBoolean("IS_MANDATORY")) {
                  MandatoryQList.add(jObj);
               } else {
                  nonMandatoryQList.add(jObj);
               }
            }

            int enrolledQues = MandatoryQList.size() + nonMandatoryQList.size();
            int remove = enrolledQues > ranQue ? enrolledQues - ranQue : 0;
            if (remove >= nonMandatoryQList.size()) {
               nonMandatoryQList.clear();
            }

            for (int ix = 0; ix < remove && nonMandatoryQList.size() > 0; ix++) {
               SecureRandom r = new SecureRandom();
               nonMandatoryQList.remove(r.nextInt(nonMandatoryQList.size()));
            }

            questionList.clear();
            questionList.addAll(MandatoryQList);
            questionList.addAll(nonMandatoryQList);
         }

         mfaProps.put("QUESTION_LIST", questionList);
         ArrayList showList = new ArrayList();
         String disAllQ = MFAUtil.getRequiredPCValue(policyId, "DIS_ALL_QUES", "SSPQASettings");
         if (disAllQ.equals("1")) {
            showList = questionList;
         } else if (questionList.size() > 0) {
            int index = 0;
            if (ranQue > 0) {
               SecureRandom r = new SecureRandom();
               index = r.nextInt(questionList.size());
            }

            showList.add(questionList.get(index));
         }

         mfaProps.put("QUE_SHOW_LIST", showList);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static void load(Long loginId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, new JSONArray().put("PREVENT_MUL_BYTE_CHAR"), "SSPQASettings");
      JSONObject qaProps = getQASettings(policyId);
      qaProps.put("isMulByteDisabled", colValues.optLong("PREVENT_MUL_BYTE_CHAR", 0L));
      ArrayList preDefinedList = getQuestionDetails(policyId);
      qaProps.put("PREDEFINED_QUESTION_LIST", preDefinedList);
      responseObject.put("QUESTIONS_LIST", getLoginQuestions(loginId, requestObject));
      responseObject.put("QA_PROPS", qaProps);
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      String isRegistered = "FALSE";

      try {
         JSONObject qaProps = getQASettings(policyId);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join j = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPBuildInQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         Join join = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPCustomQAMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addSelectColumn(new Column(null, "*"));
         sq.addJoin(j);
         sq.addJoin(join);
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         sq.setCriteria(c);
         DataObject o = CommonUtil.getPersistence().get(sq);
         ArrayList registeredPreDefinedQuestionsId = new ArrayList();
         ArrayList noOfMandatory = getMandatoryCount(policyId);
         int preQues = qaProps.getInt("PRE_DEFINED_QUESTIONS");
         int userQues = qaProps.getInt("USER_DEFINED_QUESTIONS");
         int registeredCustomQuestions = 0;
         if (o.size("SSPBuildInQAMap") > 0) {
            Iterator iterator = o.getRows("SSPBuildInQAMap");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               registeredPreDefinedQuestionsId.add(row.get("QUESTION_ID"));
            }
         }

         if (o.size("SSPCustomQAMap") > 0) {
            registeredCustomQuestions = o.size("SSPCustomQAMap");
         }

         int mandatoryCount = 0;

         for (Object id : noOfMandatory) {
            if (registeredPreDefinedQuestionsId.contains(id)) {
               mandatoryCount++;
            }
         }

         if (noOfMandatory.size() <= mandatoryCount && preQues <= registeredPreDefinedQuestionsId.size() && userQues <= registeredCustomQuestions) {
            isRegistered = "TRUE";
         } else if (mandatoryCount > 0 || registeredPreDefinedQuestionsId.size() > 0 || registeredCustomQuestions > 0) {
            isRegistered = "PARTIAL";
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return isRegistered;
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         DerivedColumn userIDColumn = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
         int queryConstant = isIN ? 8 : 9;
         Criteria criteria = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), userIDColumn, queryConstant);
         DataAccess.delete(criteria);
         Criteria cri = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), userIDColumn, queryConstant);
         DataAccess.delete(cri);
         EnrollmentHandler.removeRegistered(userIDColumn, MFAConfigurationHandler.SQA_VERIFICATION_ID, isIN);

         for (int i = 0; i < users.length; i++) {
            if ((2L & usersEnrollmentType.optLong(users[i])) == 2L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         logger.log(Level.INFO, "SQAAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var13) {
         Exception e = var13;

         for (int ix = 0; ix < users.length; ix++) {
            if ((2L & usersEnrollmentType.optLong(users[ix])) == 2L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.SQA_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         throw e;
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (deleteUserQuestions(enrollmentToken.getLoginId())) {
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.SQA_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.SQA_VERIFICATION_ID, 3, "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("QA_REG_DATA")) {
         JSONObject result = new JSONObject();
         validate(enrollmentToken.getPolicyId(), requestObject, result);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            register(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject);
            responseObject.put("sSTATUS", "SUCCESS");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.SQA_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_ENROLLMENT",
            "Enroll",
            MFAConfigurationHandler.SQA_VERIFICATION_ID,
            6,
            result.optString("MESSAGE", "adssp.common.text.failure")
         );
         responseObject.put("eSTATUS", result.optString("MESSAGE", null));
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         load(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, responseObject);
         responseObject.put("USER_NAME", enrollmentToken.getLoginName());
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForSQA = MFAUtil.getDefaultCaptchaBitValues().getLong("SQA_AUTHENTICATOR");
      if (requestObject.has("Ans")) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForSQA) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            validateSQA(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result);
            if (mfaProps.optBoolean("IS_ANSWERS_VERIFIED")) {
               mfaProps.put("CURRENT_STATE", "");
               responseObject.put("sSTATUS", "SUCCESS");
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.SQA_VERIFICATION_ID, "adssp.domain_user.enrollment.sec_q.heading", 1, "adssp.common.text.success"
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            if (result.optString("STATUS").equals("FAILURE")) {
               responseObject.put("eSTATUS", result.optString("MESSAGE"));
            }
         }
      } else {
         if (!mfaProps.has("QUE_SHOW_LIST")) {
            setQueList(requestObject);
         }

         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      responseObject.put("HIDE_ANSWER", getQASettings(mfaProps.getLong("POLICY_ID")).get("HIDE_ANSWER"));
      responseObject.put("QUE_SHOW_LIST", mfaProps.optJSONArray("QUE_SHOW_LIST"));
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForSQA) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject qaProps = getQASettings(policyId);
      ArrayList queList = getQuestionDetails(policyId);
      ArrayList usedQues = getUsedQuestions(policyId);
      Long mandatoryQuestions = 0L;

      for (int i = 0; i < queList.size(); i++) {
         JSONObject question = (JSONObject)queList.get(i);
         if (question.optString("MANDATORY", null).equalsIgnoreCase("yes")) {
            mandatoryQuestions = mandatoryQuestions + 1L;
         }
      }

      qaProps.put("MANDATORY_QUESTIONS_COUNT", mandatoryQuestions);
      responseObject.put("QA_PROPS", qaProps);
      responseObject.put("QUESTIONS", queList);
      responseObject.put("USED_QUESTIONS", usedQues);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      responseObject.put(
         "ENROLLED_TIME",
         EnrollmentHandler.getFormattedEnrolledTime(
            enrollmentToken.getLoginId(),
            (Locale)requestObject.get("LOCALE"),
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.SQA_VERIFICATION_ID)
         )
      );
      ArrayList questionsList = getLoginQuestions(enrollmentToken.getLoginId(), requestObject);

      for (JSONObject questions : questionsList) {
         questions.put("INDEX", questionsList.indexOf(questions) + 1);
      }

      responseObject.put("QUESTIONS_LIST", questionsList);
      responseObject.put("ENROLLED_COUNT", questionsList.size());
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String message = queAnsPolicy(requestObject, policyId, "update");
      if (!message.isEmpty()) {
         throw new Exception(message);
      } else {
         return true;
      }
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      throw new Exception("INVALID_AUTH_ID");
   }

   public static long getQuestionsCount(Long policyId) {
      try {
         SelectQuery countSq = new SelectQueryImpl(Table.getTable("SSPSecretQues"));
         Criteria criteria = new Criteria(Column.getColumn("SSPSecretQues", "POLICY_ID"), policyId, 0);
         countSq.setCriteria(criteria);
         countSq.addSelectColumn(Column.getColumn("SSPSecretQues", "QUESTION_ID"));
         return DBUtilHandler.getTotalCount(countSq);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage());
         return 0L;
      }
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      if (operation.equals("MFA")) {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         mfaProps.remove("QUE_SHOW_LIST");
         mfaProps.remove("QUESTION_LIST");
         mfaProps.remove("SEC_QUE_ANSWERED");
      }
   }
}
