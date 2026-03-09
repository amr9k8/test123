package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.webclient.util.HtmlUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class QARegister {
   public static void register(HttpServletRequest request, Long loginId, Long policyId) throws Exception {
      String[] mQIds = request.getParameterValues("manQuest");
      String[] pqIds = request.getParameterValues("preQuest");
      JSONObject qaRegData = new JSONObject(ClientEncryptionHandler.getPlainText(HtmlUtil.htmlUnescape(request.getParameter("QA_REG_DATA"))));
      LinkedHashMap<Long, String> buildInQA = new LinkedHashMap<>();
      if (mQIds != null) {
         JSONArray manAnsArray = qaRegData.optJSONArray("manAns");

         for (int i = 0; i < mQIds.length; i++) {
            buildInQA.put(new Long(mQIds[i]), manAnsArray.getString(i));
         }
      }

      if (pqIds != null) {
         JSONArray preAnsArray = qaRegData.optJSONArray("preAns");

         for (int i = 0; i < pqIds.length; i++) {
            buildInQA.put(new Long(pqIds[i]), preAnsArray.getString(i));
         }
      }

      String[] userQuesArray = request.getParameterValues("userQues");
      ArrayList qaList = new ArrayList();
      if (userQuesArray != null) {
         JSONArray userAnsArray = qaRegData.optJSONArray("userAns");

         for (int i = 0; i < userQuesArray.length; i++) {
            Properties p = new Properties();
            p.put("Q_TEXT", userQuesArray[i]);
            p.put("A_TEXT", userAnsArray.getString(i));
            qaList.add(p);
         }
      }

      if (!buildInQA.isEmpty() || !qaList.isEmpty()) {
         PolicyHandler.deleteUserQuestions(loginId);
      }

      if (!buildInQA.isEmpty()) {
         PolicyHandler.addBuildInQA(loginId, policyId, buildInQA);
      }

      if (!qaList.isEmpty()) {
         PolicyHandler.addCustomQA(loginId, policyId, qaList);
      }
   }

   public static void registerMobileAppRequest(HttpServletRequest request, Long loginId, Long policyId) throws Exception {
      String[] mQIds = request.getParameterValues("manQuest");
      String[] pqIds = request.getParameterValues("preQuest");
      LinkedHashMap<Long, String> buildInQA = new LinkedHashMap<>();
      if (mQIds != null) {
         String[] manAnsArray = request.getParameterValues("manAns");

         for (int i = 0; i < mQIds.length; i++) {
            buildInQA.put(new Long(mQIds[i]), manAnsArray[i]);
         }
      }

      if (pqIds != null) {
         String[] preAnsArray = request.getParameterValues("preAns");

         for (int i = 0; i < pqIds.length; i++) {
            buildInQA.put(new Long(pqIds[i]), preAnsArray[i]);
         }
      }

      String[] userQuesArray = request.getParameterValues("userQues");
      ArrayList qaList = new ArrayList();
      if (userQuesArray != null) {
         String[] userAnsArray = request.getParameterValues("userAns");

         for (int i = 0; i < userQuesArray.length; i++) {
            Properties p = new Properties();
            p.put("Q_TEXT", userQuesArray[i]);
            p.put("A_TEXT", userAnsArray[i]);
            qaList.add(p);
         }
      }

      if (!buildInQA.isEmpty() || !qaList.isEmpty()) {
         PolicyHandler.deleteUserQuestions(loginId);
      }

      if (!buildInQA.isEmpty()) {
         PolicyHandler.addBuildInQA(loginId, policyId, buildInQA);
      }

      if (!qaList.isEmpty()) {
         PolicyHandler.addCustomQA(loginId, policyId, qaList);
      }
   }

   public static void loadRegisteredSQ(Long policyId, HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      Properties prop = (Properties)session.getAttribute("enrollmentProps");
      Hashtable hash = PolicyHandler.getQASettings(policyId);
      prop.put("policyProps", hash);
      ArrayList preDefinedList = PolicyHandler.getQuestionDetails(policyId);
      request.setAttribute("preDefinedSet", preDefinedList);
   }

   public static String getQuestion(ArrayList quesList, Long qId) {
      String que = "";

      for (int i = 0; i < quesList.size(); i++) {
         Properties prop = (Properties)quesList.get(i);
         Long quesId = (Long)prop.get("QUESTION_ID");
         if (quesId.equals(qId)) {
            que = (String)prop.get("QUESTION_TEXT");
            break;
         }
      }

      return que;
   }

   public static Hashtable validateMobileRequest(HttpServletRequest request, Long policyId) {
      Hashtable result = new Hashtable();
      String errorStatus = "success";
      String errorMessage = "adssp.common.text.success";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         ArrayList preDefinedList = PolicyHandler.getQuestionDetails(policyId);
         HttpSession session = request.getSession();
         Properties policyProp = (Properties)session.getAttribute("enrollmentProps");
         Hashtable hash = (Hashtable)policyProp.get("policyProps");
         int preQues = (Integer)hash.get("PRE_DEFINED_QUESTIONS");
         int userQues = (Integer)hash.get("USER_DEFINED_QUESTIONS");
         int minQuesLength = (Integer)hash.get("QUES_MIN_LENGTH");
         int maxQuesLength = (Integer)hash.get("QUES_MAX_LENGTH");
         int minAnsLength = (Integer)hash.get("ANS_MIN_LENGTH");
         int maxAnsLength = (Integer)hash.get("ANS_MAX_LENGTH");
         String dupAns = (String)hash.get("DENY_DUP_ANS");
         String denyWords = (String)hash.get("DENY_WORD_FRM_QUE");
         int indexToCopy = 0;
         String[] mQIds = request.getParameterValues("manQuest");
         String[] pqIds = request.getParameterValues("preQuest");
         String[] userQuesArray = request.getParameterValues("userQues");
         int manQues = mQIds != null ? mQIds.length : 0;
         String[] allAns = new String[(preQues > manQues ? preQues : manQues) + userQues];
         Properties prop = new Properties();
         prop.put("minAnsLen", minAnsLength);
         prop.put("maxAnsLen", maxAnsLength);
         prop.put("denyWords", denyWords);
         if (pqIds != null) {
            String[] preAnsArray = request.getParameterValues("preAns");
            System.arraycopy(preAnsArray, 0, allAns, 0, preAnsArray.length);
            indexToCopy += pqIds.length;
            JSONArray preAnsJSONArray = new JSONArray(Arrays.asList(preAnsArray));
            if (!validateQA(preAnsJSONArray, pqIds, prop, preDefinedList, result, rb)) {
               return result;
            }
         }

         if (mQIds != null) {
            String[] manAnsArray = request.getParameterValues("manAns");
            System.arraycopy(manAnsArray, 0, allAns, indexToCopy, manAnsArray.length);
            indexToCopy += mQIds.length;
            JSONArray manAnsJSONArray = new JSONArray(Arrays.asList(manAnsArray));
            if (!validateQA(manAnsJSONArray, mQIds, prop, preDefinedList, result, rb)) {
               return result;
            }
         }

         if (userQuesArray != null) {
            new ArrayList();
            String[] userAnsArray = request.getParameterValues("userAns");
            System.arraycopy(userAnsArray, 0, allAns, indexToCopy, userAnsArray.length);
            prop.put("minQuesLength", minQuesLength);
            prop.put("maxQuesLength", maxQuesLength);
            JSONArray userAnsJSONArray = new JSONArray(Arrays.asList(userAnsArray));
            if (!validateQA(userAnsJSONArray, userQuesArray, prop, null, result, rb)) {
               return result;
            }
         }

         if (dupAns.equals("1") && isDuplicateAnsExist(new JSONArray(Arrays.asList(allAns)), result)) {
            return result;
         }
      } catch (Exception var28) {
         errorStatus = "error";
         errorMessage = rb.getString("adssp.domain_user.enrollment.status_msg.failure");
         var28.printStackTrace();
      }

      result.put("errorStatus", errorStatus);
      result.put("errorMessage", errorMessage);
      return result;
   }

   public static Hashtable validate(HttpServletRequest request, Long policyId) {
      Hashtable result = new Hashtable();
      String errorStatus = "success";
      String errorMessage = "adssp.common.text.success";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         ArrayList preDefinedList = PolicyHandler.getQuestionDetails(policyId);
         HttpSession session = request.getSession();
         Properties policyProp = (Properties)session.getAttribute("enrollmentProps");
         Hashtable hash = (Hashtable)policyProp.get("policyProps");
         int preQues = (Integer)hash.get("PRE_DEFINED_QUESTIONS");
         int userQues = (Integer)hash.get("USER_DEFINED_QUESTIONS");
         int minQuesLength = (Integer)hash.get("QUES_MIN_LENGTH");
         int maxQuesLength = (Integer)hash.get("QUES_MAX_LENGTH");
         int minAnsLength = (Integer)hash.get("ANS_MIN_LENGTH");
         int maxAnsLength = (Integer)hash.get("ANS_MAX_LENGTH");
         String dupAns = (String)hash.get("DENY_DUP_ANS");
         String denyWords = (String)hash.get("DENY_WORD_FRM_QUE");
         JSONObject qaRegData = new JSONObject(ClientEncryptionHandler.getPlainText(HtmlUtil.htmlUnescape(request.getParameter("QA_REG_DATA"))));
         String[] mQIds = request.getParameterValues("manQuest");
         String[] pqIds = request.getParameterValues("preQuest");
         String[] userQuesArray = request.getParameterValues("userQues");
         if (mQIds != null) {
            int var10000 = mQIds.length;
         } else {
            boolean var32 = false;
         }

         JSONArray allAns = new JSONArray();
         Properties prop = new Properties();
         prop.put("minAnsLen", minAnsLength);
         prop.put("maxAnsLen", maxAnsLength);
         prop.put("denyWords", denyWords);
         if (pqIds != null) {
            JSONArray preAnsArray = qaRegData.optJSONArray("preAns");

            for (int i = 0; i < preAnsArray.length(); i++) {
               allAns.put(preAnsArray.get(i));
            }

            if (!validateQA(preAnsArray, pqIds, prop, preDefinedList, result, rb)) {
               return result;
            }
         }

         if (mQIds != null) {
            JSONArray manAnsArray = qaRegData.optJSONArray("manAns");

            for (int i = 0; i < manAnsArray.length(); i++) {
               allAns.put(manAnsArray.get(i));
            }

            if (!validateQA(manAnsArray, mQIds, prop, preDefinedList, result, rb)) {
               return result;
            }
         }

         if (userQuesArray != null) {
            JSONArray userAnsArray = qaRegData.optJSONArray("userAns");

            for (int i = 0; i < userAnsArray.length(); i++) {
               allAns.put(userAnsArray.get(i));
            }

            prop.put("minQuesLength", minQuesLength);
            prop.put("maxQuesLength", maxQuesLength);
            if (!validateQA(userAnsArray, userQuesArray, prop, null, result, rb)) {
               return result;
            }
         }

         if (dupAns.equals("1") && isDuplicateAnsExist(allAns, result)) {
            return result;
         }
      } catch (Exception var27) {
         errorStatus = "error";
         errorMessage = rb.getString("adssp.domain_user.enrollment.status_msg.failure");
         var27.printStackTrace();
      }

      result.put("errorStatus", errorStatus);
      result.put("errorMessage", errorMessage);
      return result;
   }

   private static Boolean validateQA(
      JSONArray ansArray, String[] quesArray, Properties prop, ArrayList preDefQues, Hashtable result, AdventNetResourceBundle rb
   ) {
      String errorStatus = "";
      String errorMessage = "";
      Boolean isValid = true;

      for (int i = 0; i < quesArray.length; i++) {
         int preAnsLen = ansArray.getString(i).length();
         int minAnsLen = (Integer)prop.get("minAnsLen");
         int maxAnsLen = (Integer)prop.get("maxAnsLen");
         if (preDefQues == null) {
            int quesLen = quesArray[i].length();
            int minQuesLen = (Integer)prop.get("minQuesLength");
            int maxQuesLen = (Integer)prop.get("maxQuesLength");
            if (quesLen < minQuesLen || quesLen > maxQuesLen) {
               errorStatus = "error";
               errorMessage = MessageFormat.format(rb.getString("adssp.enrollment.sec_qa.alert_the_ques_should_between_to_chars_long"), minQuesLen, maxQuesLen);
               isValid = false;
               break;
            }
         }

         if (preAnsLen < minAnsLen || preAnsLen > maxAnsLen) {
            errorStatus = "error";
            errorMessage = MessageFormat.format(rb.getString("adssp.enrollment.sec_qa.alert_the_ans_should_between_to_chars_long"), minAnsLen, maxAnsLen);
            isValid = false;
            break;
         }

         if (prop.getProperty("denyWords").equalsIgnoreCase("1")) {
            String que = preDefQues == null ? quesArray[i] : rb.getString(getQuestion(preDefQues, Long.parseLong(quesArray[i])));
            if (que.contains(ansArray.getString(i))) {
               errorStatus = "error";
               errorMessage = "adssp.enrollment.sec_qa.alert_dont_use_qwords";
               isValid = false;
               break;
            }
         }
      }

      result.put("errorStatus", errorStatus);
      result.put("errorMessage", errorMessage);
      return isValid;
   }

   private static Boolean isDuplicateAnsExist(JSONArray answers, Hashtable result) {
      for (int i = 0; i < answers.length() - 1; i++) {
         for (int j = i + 1; j < answers.length(); j++) {
            if (answers.getString(i).equals(answers.getString(j))) {
               result.put("errorStatus", "error");
               result.put("errorMessage", "adssp.enrollment.sec_qa.use_different_ans");
               return true;
            }
         }
      }

      return false;
   }
}
