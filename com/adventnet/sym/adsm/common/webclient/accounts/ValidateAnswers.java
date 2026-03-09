package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class ValidateAnswers implements PSSConstants {
   public static void setQueList(HttpServletRequest request, DynaValidatorForm bean) {
      try {
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         ArrayList questionList = PolicyHandler.getLoginQuestions(loginId, request);
         int ranQue = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(policyId, "RANDOM_QUES", "SSPQASettings"));
         if (ranQue > 0 && ranQue < questionList.size()) {
            ArrayList MandatoryQList = new ArrayList();
            ArrayList nonMandatoryQList = new ArrayList();

            for (int i = 0; i < questionList.size(); i++) {
               JSONObject jObj = (JSONObject)questionList.get(i);
               if ((Boolean)jObj.get("IS_MANDATORY")) {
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

         bean.set("QUESTIONLIST", questionList);
         ArrayList showList = new ArrayList();
         String disAllQ = AdvancedPolicyHandler.getRequiredPCValue(policyId, "DIS_ALL_QUES", "SSPQASettings");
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

         bean.set("QUE_SHOW_LIST", showList);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void setADSecurityQueList(HttpServletRequest request, DynaValidatorForm bean) {
      try {
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String domainName = (String)bean.get("DOMAIN_NAME");
         String samAccountName = (String)bean.get("USERNAME");
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         ArrayList questionList = PolicyHandler.getMFAADSecurityQuestions(policyId, rb);
         int ranQue = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings"));
         Hashtable answersMap = getADAnswerMap(loginId, policyId, request);
         ArrayList MandatoryQList = new ArrayList();
         ArrayList nonMandatoryQList = new ArrayList();

         for (int i = 0; i < questionList.size(); i++) {
            JSONObject jObj = (JSONObject)questionList.get(i);
            String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
            if ((Boolean)jObj.get("IS_MANDATORY")) {
               if (answersMap.containsKey(attrLDAPName.toLowerCase())) {
                  MandatoryQList.add(jObj);
               }
            } else if (answersMap.containsKey(attrLDAPName.toLowerCase())) {
               nonMandatoryQList.add(jObj);
            }
         }

         if (ranQue > 0 && ranQue < questionList.size()) {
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
         } else if (ranQue <= 0) {
            questionList.clear();
            questionList.addAll(MandatoryQList);
            questionList.addAll(nonMandatoryQList);
         }

         HttpSession session = request.getSession();
         session.setAttribute("ADSQAAnswerMap", answersMap);
         bean.set("AD_SECURITY_QUE_LIST", questionList);
         ArrayList showList = new ArrayList();
         String disAllQ = AdvancedPolicyHandler.getRequiredPCValue(policyId, "DIS_ALL_QUES", "SSPQASettings");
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

         bean.set("AD_QUE_SHOW_LIST", showList);
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public static ArrayList validate(HttpServletRequest request, DynaValidatorForm bean) {
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String forward = (String)bean.get("FORWARD");
         String captchaKey = "HIDE_CAPTCHA_QA";
         String secQueAnsweredKey = "SEC_QUE_ANSWERED";
         String questionListKey = "QUESTIONLIST";
         String queShowListKey = "QUE_SHOW_LIST";
         if (forward.equalsIgnoreCase("ADSecurityQA")) {
            captchaKey = "HIDE_CAPTCHA_AD_SEC_QA";
            secQueAnsweredKey = "AD_SEC_QUE_ANSWERED";
            questionListKey = "AD_SECURITY_QUE_LIST";
            queShowListKey = "AD_QUE_SHOW_LIST";
         }

         Boolean authenticated = false;
         HttpSession session = request.getSession();
         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         ArrayList qList = (ArrayList)bean.get(questionListKey);
         Long captcha = new Long((String)bean.get(captchaKey));
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            return forwardList;
         }

         String disAllQ = AdvancedPolicyHandler.getRequiredPCValue(policyId, "DIS_ALL_QUES", "SSPQASettings");
         Hashtable status = validateAnswer(request, bean, disAllQ);
         authenticated = (Boolean)status.get("authenticated");
         String statusMsg = (String)status.get("statusMessage");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (disAllQ.equals("0") && authenticated) {
            String que = request.getParameter("Que");
            String qId = que.substring(que.indexOf("-") + 1, que.length());
            ArrayList answered = (ArrayList)bean.get(secQueAnsweredKey);
            if (answered.isEmpty() || !answered.contains(new Long(qId))) {
               answered.add(new Long(qId));
            }

            bean.set(secQueAnsweredKey, answered);

            for (int i = 0; i < qList.size(); i++) {
               String json = qList.get(i).toString();
               JSONObject prop = new JSONObject(json);
               Long queId = new Long(((Integer)prop.get("QUESTION_ID")).intValue());
               if (!answered.contains(queId)) {
                  ArrayList showList = new ArrayList();
                  showList.add(prop);
                  bean.set(queShowListKey, showList);
                  return forwardList;
               }
            }
         }

         ArrayList colNames = new ArrayList();
         colNames.add("SEND_AUTO_GEN_PWD");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         if (authenticated) {
            String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
            if (operation.equals("reset") && sendAutoGenPwd.equals("1") && forwardList.get(1).equals("ResetPassword")) {
               String autoStatus = ValidationUtil.sendAutoGenPwd(request, bean);
               MFAUtil.resetBlockCount(policyId, loginId);
               if (autoStatus.equalsIgnoreCase("success")) {
                  forwardList.remove("ResetPassword");
                  ValidationUtil.resetBean(bean, operation);
               }
            }

            bean.set("IS_ANSWERS_VERIFIED", true);
            forwardList.remove(0);
         }
      } catch (Exception var28) {
         var28.printStackTrace();
      }

      return forwardList;
   }

   public static Hashtable validateAnswer(HttpServletRequest request, DynaValidatorForm bean, String disAllQ) {
      Hashtable ret = new Hashtable();
      Boolean authenticated = false;
      String operation = "";
      String isGina = "";
      String statusMessage = "";
      String forward = "";

      try {
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         operation = (String)bean.get("OPERATION");
         isGina = (String)bean.get("isGina");
         forward = (String)bean.get("FORWARD");
         String secQueAnsweredKey = "SEC_QUE_ANSWERED";
         String auditActionKey = "audit.action.security_ques";
         String questionListKey = "QUESTIONLIST";
         if (forward.equalsIgnoreCase("ADSecurityQA")) {
            secQueAnsweredKey = "AD_SEC_QUE_ANSWERED";
            auditActionKey = "audit.action.ad_security_ques";
            questionListKey = "AD_SECURITY_QUE_LIST";
         }

         ArrayList qSize = (ArrayList)bean.get(questionListKey);
         String[] qIds = request.getParameterValues("Que");
         String[] ansAr = request.getParameterValues("Ans");
         ArrayList checkQueId = new ArrayList();
         Boolean isValidAns = true;

         for (int i = 0; i < qIds.length; i++) {
            Long qId = Long.valueOf(qIds[i].substring(qIds[i].indexOf("-") + 1, qIds[i].length()));
            boolean validQue = false;

            for (int j = 0; j < qSize.size(); j++) {
               Long questionId = Long.parseLong(((JSONObject)qSize.get(j)).optString("QUESTION_ID", null));
               if (qId.equals(questionId)) {
                  validQue = true;
                  break;
               }
            }

            if (!validQue) {
               isValidAns = false;
               break;
            }
         }

         for (int i = 0; i < qIds.length && isValidAns; i++) {
            ArrayList answered = (ArrayList)bean.get(secQueAnsweredKey);
            Long qId = Long.valueOf(qIds[i].substring(qIds[i].indexOf("-") + 1, qIds[i].length()));
            if (checkQueId.contains(qIds[i]) || answered.contains(qId)) {
               isValidAns = false;
               break;
            }

            checkQueId.add(qIds[i]);
            if (forward.equalsIgnoreCase("ADSecurityQA")) {
               isValidAns = verifyADAnswers(qIds[i], ansAr[i], loginId, policyId, request);
            } else {
               isValidAns = verifyAnswers(qIds[i], ansAr[i], loginId, policyId);
            }

            if (!isValidAns) {
               break;
            }
         }

         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isValidAns, auditActionKey, request);
         Boolean isUserAllowed = (Boolean)prop.get("STATUS");
         authenticated = isUserAllowed;
         if (!isUserAllowed) {
            statusMessage = (String)prop.get("statusMsg");
         }

         if (disAllQ.equals("1") && qIds.length != qSize.size()) {
            authenticated = false;
         }

         if (authenticated) {
            forward = "ResetPassword";
            if (operation.equals("unlock")) {
               forward = "UnlockAccount";
            }
         }
      } catch (Exception var24) {
         forward = "failure";
         authenticated = false;
         var24.printStackTrace();
      }

      if (!authenticated) {
         request.setAttribute("statusMessage", statusMessage);
      }

      ret.put("authenticated", authenticated);
      ret.put("statusMessage", statusMessage);
      ret.put("forward", forward);
      return ret;
   }

   private static Boolean verifyAnswers(String qIdStr, String ans, Long loginId, Long policyId) {
      Boolean isValidAns = false;

      try {
         String qType = qIdStr.substring(0, qIdStr.indexOf("-"));
         String tableName = "SSPBuildInQAMap";
         if (qType.equalsIgnoreCase("CustomDefined")) {
            tableName = "SSPCustomQAMap";
         }

         String qId = qIdStr.substring(qIdStr.indexOf("-") + 1, qIdStr.length());
         isValidAns = PolicyHandler.verifyAnswers(loginId, Long.parseLong(qId), ans, tableName, policyId);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return isValidAns;
   }

   private static Boolean verifyADAnswers(String qIdStr, String ans, Long loginId, Long policyId, HttpServletRequest request) {
      Boolean isValidAns = false;
      HttpSession session = request.getSession();

      try {
         String tableName = "SSPADQuestions";
         String qId = qIdStr.substring(qIdStr.indexOf("-") + 1, qIdStr.length());
         Hashtable answersMap;
         if (session.getAttribute("ADSQAAnswerMap") == null) {
            answersMap = getADAnswerMap(loginId, policyId, request);
            session.setAttribute("ADSQAAnswerMap", answersMap);
         } else {
            answersMap = (Hashtable)session.getAttribute("ADSQAAnswerMap");
         }

         isValidAns = PolicyHandler.verifyADSecurityQuestAnswers(loginId, Long.parseLong(qId), ans, tableName, policyId, answersMap);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return isValidAns;
   }

   private static Hashtable getADAnswerMap(Long loginId, Long policyId, HttpServletRequest request) {
      Hashtable answersMap = new Hashtable();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         ArrayList questionList = PolicyHandler.getMFAADSecurityQuestions(policyId, rb);
         Hashtable hash = PolicyHandler.getProps(loginId);
         String domainName = (String)hash.get("DomainName");
         String samAccountName = (String)hash.get("SamAccountName");
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
         ArrayList<String> attrList = new ArrayList<>();
         attrList.add("objectSID");
         attrList.add("samAccountName");

         for (int i = 0; i < questionList.size(); i++) {
            JSONObject jObj = (JSONObject)questionList.get(i);
            String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
            if (!attrList.contains(attrLDAPName)) {
               attrList.add(attrLDAPName);
            }
         }

         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + samAccountName + "))";
         ArrayList list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
         Properties p = (Properties)list.get(0);

         for (String ldapName : attrList) {
            if (p.get(ldapName) != null) {
               ArrayList values = (ArrayList)p.get(ldapName);
               String answer = (String)values.get(0);
               if (answer != null && answer != "") {
                  answersMap.put(ldapName.toLowerCase(), values);
               }
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return answersMap;
   }
}
