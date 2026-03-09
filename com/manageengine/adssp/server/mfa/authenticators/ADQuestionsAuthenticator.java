package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.security.SecureRandom;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.math.NumberUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADQuestionsAuthenticator implements MultiFactAuthenticatorInterface {
   public static JSONArray getADQuestions() {
      JSONArray questions = new JSONArray();

      try {
         SelectQuery query = QueryConstructor.get("SSPADQuestions", (Criteria)null);
         query.addSortColumn(new SortColumn(Column.getColumn("SSPADQuestions", "QUESTION_ID"), true));
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPADQuestions");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject question = new JSONObject();

               for (String column : r.getColumns()) {
                  question.put(column, r.get(column));
               }

               questions.put(question);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return questions;
   }

   public static JSONObject updateADQuestion(String qId, String qText, String ldapName) throws Exception {
      JSONObject status = new JSONObject();

      try {
         DataObject dataObject = null;
         Boolean update = true;
         Row r = null;
         if (qId == null) {
            update = false;
            dataObject = CommonUtil.getPersistence().constructDataObject();
            r = new Row("SSPADQuestions");
         } else {
            Criteria c = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
            dataObject = CommonUtil.getPersistence().get("SSPADQuestions", c);
            r = dataObject.getFirstRow("SSPADQuestions");
         }

         if (qText != null) {
            r.set("QUESTION_TEXT", qText);
         }

         if (ldapName != null) {
            r.set("ATTRIB_LDAP_NAME", ldapName);
         }

         if (update) {
            dataObject.updateRow(r);
            CommonUtil.getPersistence().update(dataObject);
         } else {
            dataObject.addRow(r);
            CommonUtil.getPersistence().add(dataObject);
         }

         status.put("QUESTION_ID", r.get("QUESTION_ID"));
         status.put("QUESTION_TEXT", StringUtil.decodeURIComponent((String)r.get("QUESTION_TEXT")));
         status.put("ATTRIB_LDAP_NAME", StringUtil.decodeURIComponent((String)r.get("ATTRIB_LDAP_NAME")));
         return status;
      } catch (Exception var8) {
         throw new Exception("adssp.config.admin_tools.helpdesk.duplicate_attribute");
      }
   }

   public static boolean isADQuestionMappedInWF(String qId) throws Exception {
      if (WorkflowConfigHandler.isWorkflowConfigured(null, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account")) {
         Criteria crit = new Criteria(Column.getColumn("SSPWorkFlowADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPWorkFlowADQuestionsMap", "IS_SELECTED"), true, 0));
         DataObject dObj = CommonUtil.getPersistence().get("SSPWorkFlowADQuestionsMap", crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public static boolean isADQuestionMappedInOtherPolicyMFA(String qId, Long policyId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      crit = crit.and(new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "POLICY_ID"), policyId, 1));
      DataObject dObj = CommonUtil.getPersistence().get("SSPMFAADQuestionsMap", crit);
      if (dObj.isEmpty()) {
         return false;
      } else {
         Iterator it = dObj.getRows("SSPMFAADQuestionsMap");
         Set<Long> policyIdList = new HashSet<>();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            policyIdList.add((Long)r.get("POLICY_ID"));
         }

         return true;
      }
   }

   public static boolean isADQuestionMappedInMFA(String qId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      DataObject dObj = CommonUtil.getPersistence().get("SSPMFAADQuestionsMap", crit);
      if (!dObj.isEmpty()) {
         Iterator it = dObj.getRows("SSPMFAADQuestionsMap");
         List<Long> policyIdList = new ArrayList<>();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long policyId = (Long)r.get("POLICY_ID");
            if (!policyIdList.contains(policyId)) {
               policyIdList.add(policyId);
            }
         }

         if (MFAConfigurationHandler.isAuthenticatorInUse(policyIdList, MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isLDAPMapped(String ldapName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPADQuestions", "ATTRIB_LDAP_NAME"), ldapName, 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPADQuestions", crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static void deleteADQuestion(String qId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
      DataObject dataObject = CommonUtil.getPersistence().get("SSPADQuestions", criteria);
      dataObject.deleteRows("SSPADQuestions", criteria);
      CommonUtil.getPersistence().update(dataObject);
      checkAndSelectWorkFlowQuestion();
      checkAndDisableMFAConfiguration();
   }

   public static void checkAndSelectWorkFlowQuestion() {
      try {
         DataObject dObj = CommonUtil.getPersistence().get("SSPWorkFlowADQuestionsMap", (Criteria)null);
         if (dObj.isEmpty()) {
            DataObject dobj1 = CommonUtil.getPersistence().get("SSPADQuestions", (Criteria)null);
            if (!dobj1.isEmpty()) {
               Row r = dobj1.getFirstRow("SSPADQuestions");
               selectWorkFlowADQuestion(String.valueOf(r.get("QUESTION_ID")), "true");
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void checkAndDisableMFAConfiguration() {
      try {
         JSONArray policies = PolicyHandler.getAllPolicies();

         for (int i = 0; i < policies.length(); i++) {
            JSONObject policyDetail = policies.getJSONObject(i);
            Long policyId = policyDetail.optLong("POLICY_ID");
            if (getMFAADSecurityQuestions(policyId, null).size() == 0) {
               MFAConfigurationHandler.setAuthDetails(policyId, MFAConfigurationHandler.AD_SQA_VERIFICATION_ID, false, false);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void selectWorkFlowADQuestion(String qId, String status) throws Exception {
      Criteria c = new Criteria(Column.getColumn("SSPWorkFlowADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      if (Boolean.valueOf(status)) {
         Row r = new Row("SSPWorkFlowADQuestionsMap");
         r.set("QUESTION_ID", Long.parseLong(qId));
         r.set("IS_SELECTED", true);
         DataObject dObj = CommonUtil.getPersistence().constructDataObject();
         dObj.addRow(r);
         CommonUtil.getPersistence().add(dObj);
      } else {
         CommonUtil.getPersistence().delete(c);
      }
   }

   public static void changeAttribute(String qId, String ldapName) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPADQuestions", c);
         Row r = dataObject.getFirstRow("SSPADQuestions");
         r.set("ATTRIB_LDAP_NAME", ldapName);
         dataObject.updateRow(r);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var5) {
         throw new Exception("adssp.config.admin_tools.helpdesk.duplicate_attribute");
      }
   }

   public static JSONObject getADSecurityQuestionsConfigurationDetails(Long policyId) {
      JSONObject details = new JSONObject();

      try {
         Hashtable allAttributes = DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user"});
         ArrayList<JSONObject> userAttributes = (ArrayList<JSONObject>)allAttributes.get("user");
         JSONObject attributes = new JSONObject();
         ArrayList<String> attrList = new ArrayList<>();

         for (JSONObject attribute : userAttributes) {
            Integer aId = (Integer)attribute.get("ATTRIB_ID");
            String disName = (String)attribute.get("ATTRIB_DISP_NAME");
            String ldapName = (String)attribute.get("ATTRIB_LDAP_NAME");
            if (!attrList.contains(ldapName.toLowerCase())) {
               attrList.add(ldapName.toLowerCase());
               attributes.put(ldapName, new Object[]{aId, disName});
            }
         }

         details.put("ALL_USER_LDAP_ATTRIBUTES", attributes);
         details.put("ALL_QUESTIONS", getMFAADQuestions(policyId));
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return details;
   }

   public static JSONArray getMFAADQuestions(Long policyId) {
      JSONArray questions = new JSONArray();
      RelationalAPI relationalAPI = RelationalAPI.getInstance();

      try (Connection connection = relationalAPI.getConnection()) {
         SelectQuery query = QueryConstructor.get("SSPADQuestions", (Criteria)null);
         SelectQuery subQuery = QueryConstructor.get("SSPMFAADQuestionsMap", (Criteria)null);
         Criteria crit = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "POLICY_ID"), policyId, 0);
         subQuery.setCriteria(crit);
         subQuery.addSelectColumn(Column.getColumn("SSPMFAADQuestionsMap", "IS_MANDATORY", "POLICY_QUESTION_IS_MANDATORY"));
         DerivedTable policyBasedADQuestionTable = new DerivedTable("SSPMFAADQuestionsMap", subQuery);
         query.addSortColumn(new SortColumn(Column.getColumn("SSPADQuestions", "QUESTION_ID"), true));
         query.addJoin(new Join(new Table("SSPADQuestions"), policyBasedADQuestionTable, new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1));
         query.addSelectColumn(Column.getColumn("SSPMFAADQuestionsMap", "IS_MANDATORY", "POLICY_QUESTION_IS_MANDATORY"));
         query.addSelectColumn(new Column("SSPADQuestions", "QUESTION_ID"));
         query.addSelectColumn(new Column("SSPADQuestions", "QUESTION_TEXT"));
         query.addSelectColumn(new Column("SSPADQuestions", "ATTRIB_LDAP_NAME"));
         DataSet dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject question = new JSONObject();
            question.put("QUESTION_ID", dataSet.getValue("QUESTION_ID"));
            question.put("QUESTION_TEXT", StrUtil.decodeURIComponent(dataSet.getAsString("QUESTION_TEXT")));
            question.put("ATTRIB_LDAP_NAME", dataSet.getValue("ATTRIB_LDAP_NAME"));
            question.put("IS_SELECTED", dataSet.getValue("POLICY_QUESTION_IS_MANDATORY") != null);
            question.put("IS_MANDATORY", dataSet.getValue("POLICY_QUESTION_IS_MANDATORY") != null ? dataSet.getValue("POLICY_QUESTION_IS_MANDATORY") : false);
            questions.put(question);
         }

         dataSet.close();
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return questions;
   }

   public static void updateMFAADQuestion(Long policyId, String qId, boolean selectedStatus, boolean mandateStatus) throws Exception {
      Criteria c = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      c = c.and(new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "POLICY_ID"), policyId, 0));
      DataObject dataObject = CommonUtil.getPersistence().get("SSPMFAADQuestionsMap", c);
      if (!selectedStatus) {
         CommonUtil.getPersistence().delete(c);
      } else if (dataObject.isEmpty()) {
         Row r = new Row("SSPMFAADQuestionsMap");
         r.set("QUESTION_ID", Long.parseLong(qId));
         r.set("IS_MANDATORY", mandateStatus);
         r.set("POLICY_ID", policyId);
         DataObject dObj = CommonUtil.getPersistence().constructDataObject();
         dObj.addRow(r);
         CommonUtil.getPersistence().add(dObj);
      } else {
         Row r = dataObject.getFirstRow("SSPMFAADQuestionsMap");
         r.set("IS_MANDATORY", mandateStatus);
         dataObject.updateRow(r);
         CommonUtil.getPersistence().update(dataObject);
      }
   }

   public static List getAllUserAttributes() {
      List<String> attributes = new ArrayList<>();

      for (JSONObject item : (List)DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user"}).get("user")) {
         String ldapName = (String)item.get("ATTRIB_LDAP_NAME");
         if (!attributes.contains(ldapName)) {
            attributes.add(ldapName);
         }
      }

      return attributes;
   }

   public static boolean validateADSecurityQuestions(JSONArray modifiedQList, Long policyId) {
      boolean isValid = true;
      String randQueStr = "";
      if (policyId != null) {
         randQueStr = MFAUtil.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings");
      }

      int ranQue = NumberUtils.isNumber(randQueStr) ? Integer.parseInt(randQueStr) : -1;
      if (ranQue == -1) {
         ranQue = 1;
      }

      int quesCount = 0;
      List<String> userAttributes = getAllUserAttributes();

      for (int i = 0; i < modifiedQList.length(); i++) {
         JSONObject obj = modifiedQList.getJSONObject(i);
         String ldapName = (String)obj.get("ATTRIB_LDAP_NAME");
         if (!userAttributes.contains(ldapName)) {
            isValid = false;
         }

         if (obj.optBoolean("IS_ENABLED")) {
            quesCount++;
         }
      }

      if (quesCount < ranQue) {
         isValid = false;
      }

      return isValid;
   }

   public static boolean saveADSQASettings(Long policyId, JSONObject request) {
      try {
         String delQId = request.optString("DELETED_QID", null);
         String modQList = request.optString("MODIFIED_QLIST", null);
         JSONArray deletedQIds = new JSONArray(StringUtil.decodeURIComponent(delQId));
         JSONArray modifiedQList = new JSONArray(StringUtil.decodeURIComponent(modQList));
         if (!validateADSecurityQuestions(modifiedQList, policyId)) {
            return false;
         } else {
            boolean isADSSPAdmin = ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId());

            for (int i = 0; i < modifiedQList.length(); i++) {
               JSONObject obj = modifiedQList.getJSONObject(i);
               String qId = obj.optString("QID", null);
               String qText = obj.has("QTEXT") ? StrUtil.encodeURIComponent(obj.optString("QTEXT", null)) : null;
               String ldapName = obj.optString("ATTRIB_LDAP_NAME", null);
               boolean isEnabled = obj.optBoolean("IS_ENABLED");
               boolean isMandatoryEnabled = obj.optBoolean("IS_MANDATORY_ENABLED");
               if (isADSSPAdmin && (qText != null || ldapName != null)) {
                  JSONObject qDetails = updateADQuestion(qId, qText, ldapName);
                  qId = qDetails.optString("QUESTION_ID", null);
               }

               if (!isEnabled && isMandatoryEnabled) {
                  isMandatoryEnabled = false;
               }

               updateMFAADQuestion(policyId, qId, isEnabled, isMandatoryEnabled);
            }

            if (isADSSPAdmin) {
               for (int i = 0; i < deletedQIds.length(); i++) {
                  deleteADQuestion(String.valueOf(deletedQIds.get(i)));
               }
            }

            return true;
         }
      } catch (Exception var15) {
         var15.printStackTrace();
         return false;
      }
   }

   public static boolean isADMFAAnswersExist(String domainName, String samAccountName, Long policyId) {
      try {
         ArrayList questionList = getMFAADSecurityQuestions(policyId, null);
         if (questionList.size() < 1) {
            return false;
         } else {
            String randQueStr = MFAUtil.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings");
            int ranQue = NumberUtils.isNumber(randQueStr) ? Integer.parseInt(randQueStr) : -1;
            Properties domainDetails = DomainHandler.getConfiguredValues(domainName, 1L);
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

            Hashtable answersMap = new Hashtable();

            try {
               String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(samAccountName) + "))";
               ArrayList list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
               Properties p = (Properties)list.get(0);

               for (String ldapName : attrList) {
                  if (p.get(ldapName) != null) {
                     ArrayList values = (ArrayList)p.get(ldapName);
                     String answer = (String)values.get(0);
                     if (answer != null && answer != "") {
                        answersMap.put(ldapName.toLowerCase(), answer);
                     }
                  }
               }
            } catch (Exception var16) {
               var16.printStackTrace();
            }

            int noOfEnrolledMandQues = 0;
            int noOfEnrolledNonMandQues = 0;

            for (int ix = 0; ix < questionList.size(); ix++) {
               JSONObject jObj = (JSONObject)questionList.get(ix);
               String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
               if ((Boolean)jObj.get("IS_MANDATORY")) {
                  if (!answersMap.containsKey(attrLDAPName.toLowerCase())) {
                     return false;
                  }

                  if (ranQue == ++noOfEnrolledMandQues) {
                     return true;
                  }
               } else if (answersMap.containsKey(attrLDAPName.toLowerCase())) {
                  noOfEnrolledNonMandQues++;
               }
            }

            int noOfEnrolledQues = noOfEnrolledMandQues + noOfEnrolledNonMandQues;
            if (ranQue > 0) {
               return noOfEnrolledQues >= ranQue;
            } else {
               return noOfEnrolledMandQues > 0 ? true : noOfEnrolledQues == questionList.size() && noOfEnrolledQues > 0;
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
         return false;
      }
   }

   public static ArrayList getMFAADSecurityQuestions(Long policyId, ADSSPResourceBundle rb) {
      ArrayList list = new ArrayList();

      try {
         SelectQueryImpl query = new SelectQueryImpl(new Table("SSPADQuestions"));
         Criteria crit = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "POLICY_ID"), policyId, 0);
         query.addJoin(new Join(new Table("SSPADQuestions"), new Table("SSPMFAADQuestionsMap"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 2));
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn("SSPMFAADQuestionsMap", "*"));
         query.addSelectColumn(new Column("SSPADQuestions", "*"));
         DataObject obj = CommonUtil.getPersistence().get(query);
         if (!obj.isEmpty()) {
            Iterator it1 = obj.getRows("SSPADQuestions");
            Iterator it2 = obj.getRows("SSPMFAADQuestionsMap");

            while (it1.hasNext()) {
               JSONObject prop = new JSONObject();
               Row r1 = (Row)it1.next();
               Row r2 = (Row)it2.next();
               Long qId = (Long)r1.get("QUESTION_ID");
               String qText = (String)r1.get("QUESTION_TEXT");
               if (rb != null) {
                  qText = rb.getString(qText);
               }

               String attrName = (String)r1.get("ATTRIB_LDAP_NAME");
               Boolean isMandatory = (Boolean)r2.get("IS_MANDATORY");
               prop.put("QUESTION_ID", qId);
               prop.put("QUESTION_TEXT", StrUtil.decodeURIComponent(qText));
               prop.put("IS_MANDATORY", isMandatory);
               prop.put("ATTRIB_LDAP_NAME", attrName);
               prop.put("QUESTION_TYPE", "ADAttributeDefined");
               list.add(prop);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return list;
   }

   public static int getTotalMandatoryQuestions(Long policyId) throws Exception {
      List questions = getMFAADSecurityQuestions(policyId, null);
      int totalManCount = 0;

      for (Object prop : questions) {
         if (((JSONObject)prop).getBoolean("IS_MANDATORY")) {
            totalManCount++;
         }
      }

      return totalManCount;
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      try {
         return isADMFAAnswersExist(domainName, loginName, policyId) ? "TRUE" : "FALSE";
      } catch (Exception var8) {
         var8.printStackTrace();
         return "FALSE";
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   public static boolean verifyADSecurityQuestAnswers(Long loginId, Long qId, String ansText, String tableName, Long policyId, JSONObject answersMap) {
      boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "QUESTION_ID"), qId, 0);
         DataObject o = CommonUtil.getPersistence().get(tableName, crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow(tableName);
            String ldapName = (String)r.get("ATTRIB_LDAP_NAME");
            String caseSensitive = MFAUtil.getRequiredPCValue(policyId, "SQA_CASE_SENSITIVE", "SSPQASettings");
            JSONArray answerList = answersMap.getJSONArray(ldapName.toLowerCase());

            for (int i = 0; i < answerList.length(); i++) {
               String answer = answerList.getString(i);
               if (!answer.equals("")
                  && (!caseSensitive.equals("1") && answer.equalsIgnoreCase(ansText) || caseSensitive.equals("1") && answer.equals(ansText))) {
                  status = true;
                  break;
               }
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return status;
   }

   private static Boolean verifyADAnswers(String qIdStr, String ans, Long loginId, Long policyId, JSONObject adAnswerMap) {
      Boolean isValidAns = false;

      try {
         String tableName = "SSPADQuestions";
         String qId = qIdStr.substring(qIdStr.indexOf("-") + 1, qIdStr.length());
         isValidAns = verifyADSecurityQuestAnswers(loginId, Long.parseLong(qId), ans, tableName, policyId, adAnswerMap);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return isValidAns;
   }

   private static JSONObject getADAnswerMap(Long loginId, Long policyId, JSONObject request) {
      JSONObject answersMap = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         ArrayList questionList = getMFAADSecurityQuestions(policyId, rb);
         Properties hash = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = (String)hash.get("LOGIN_DOMAIN_NAME");
         String samAccountName = (String)hash.get("LOGIN_NAME");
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

         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(samAccountName) + "))";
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

   public static void setQueList(Long loginId, Long policyId, JSONObject mfaProps, JSONObject requestObject) {
      try {
         ArrayList questionList = getMFAADSecurityQuestions(policyId, ResourceBundleMgr.getInstance().getBundle(requestObject));
         int ranQue = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings"));
         JSONObject answersMap = getADAnswerMap(loginId, policyId, requestObject);
         ArrayList MandatoryQList = new ArrayList();
         ArrayList nonMandatoryQList = new ArrayList();

         for (int i = 0; i < questionList.size(); i++) {
            JSONObject jObj = (JSONObject)questionList.get(i);
            String attrLDAPName = (String)jObj.get("ATTRIB_LDAP_NAME");
            if ((Boolean)jObj.get("IS_MANDATORY")) {
               if (answersMap.has(attrLDAPName.toLowerCase())) {
                  MandatoryQList.add(jObj);
               }
            } else if (answersMap.has(attrLDAPName.toLowerCase())) {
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

         mfaProps.put("AD_QUE_ANS", answersMap);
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

         mfaProps.put("AD_QUE_SHOW_LIST", showList);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static Hashtable validateAnswer(Long loginId, Long policyId, JSONObject requestObject, String disAllQ) throws Exception {
      Hashtable ret = new Hashtable();
      Boolean authenticated = false;
      String statusMessage = "adssp.security.que.rp.ua.page.invalid.answer";

      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         JSONArray qSize = mfaProps.getJSONArray("QUESTION_LIST");
         JSONArray showList = mfaProps.getJSONArray("AD_QUE_SHOW_LIST");
         JSONArray ansAr = new JSONArray(ClientEncryptionHandler.getPlainText(requestObject.optString("Ans", null)));
         ArrayList checkQueId = new ArrayList();
         Boolean isValidAns = true;
         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;

         for (int i = 0; i < showList.length() && isValidAns; i++) {
            JSONArray secQueAnswered = mfaProps.optJSONArray("AD_SEC_QUE_ANSWERED");
            if (secQueAnswered == null) {
               secQueAnswered = new JSONArray();
            }

            ArrayList answered = CommonUtil.jsonArrayToArrayList(secQueAnswered);
            JSONObject queDetails = showList.getJSONObject(i);
            String qId = queDetails.optString("QUESTION_ID", null);
            if (checkQueId.contains(qId) || answered.contains(qId)) {
               isValidAns = false;
               break;
            }

            checkQueId.add(qId);
            isValidAns = verifyADAnswers(qId, ansAr.getString(i), loginId, policyId, mfaProps.getJSONObject("AD_QUE_ANS"));
            if (!isValidAns) {
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.AD_SQA_VERIFICATION_ID,
                  "adssp.enrollment.AD_questions",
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
      } catch (Exception var20) {
         authenticated = false;
         var20.printStackTrace();
      }

      ret.put("authenticated", authenticated);
      ret.put("statusMessage", statusMessage);
      return ret;
   }

   public static void validateADSQA(Long loginId, Long policyId, JSONObject requestObject, JSONObject result) {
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
            JSONArray secQueAnswered = mfaProps.optJSONArray("AD_SEC_QUE_ANSWERED");
            JSONArray queShowList = mfaProps.getJSONArray("AD_QUE_SHOW_LIST");
            Long qId = queShowList.getJSONObject(0).getLong("QUESTION_ID");
            if (secQueAnswered == null) {
               secQueAnswered = new JSONArray();
            }

            ArrayList answered = CommonUtil.jsonArrayToArrayList(secQueAnswered);
            if (answered.isEmpty() || !answered.contains(qId)) {
               answered.add(qId);
            }

            mfaProps.put("AD_SEC_QUE_ANSWERED", answered);

            for (int i = 0; i < qList.length(); i++) {
               String json = qList.get(i).toString();
               JSONObject prop = new JSONObject(json);
               Long queId = new Long(((Integer)prop.get("QUESTION_ID")).intValue());
               if (!answered.contains(queId)) {
                  ArrayList showList = new ArrayList();
                  showList.add(prop);
                  mfaProps.put("AD_QUE_SHOW_LIST", showList);
                  return;
               }
            }
         }

         if (authenticated) {
            mfaProps.put("IS_AD_ANSWERS_VERIFIED", true);
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForADSQA = MFAUtil.getDefaultCaptchaBitValues().getLong("ADSQA_AUTHENTICATOR");
      if (requestObject.has("Ans")) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForADSQA) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            validateADSQA(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject, result);
            if (mfaProps.optBoolean("IS_AD_ANSWERS_VERIFIED")) {
               mfaProps.put("CURRENT_STATE", "");
               responseObject.put("sSTATUS", "SUCCESS");
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.AD_SQA_VERIFICATION_ID, "adssp.enrollment.AD_questions", 1, "adssp.common.text.success"
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            if (result.optString("STATUS").equals("FAILURE")) {
               responseObject.put("eSTATUS", result.optString("MESSAGE"));
            }
         }
      } else {
         if (!mfaProps.has("AD_QUE_SHOW_LIST")) {
            setQueList(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), mfaProps, requestObject);
         }

         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      responseObject.put("HIDE_ANSWER", SQAAuthenticator.getQASettings(mfaProps.getLong("POLICY_ID")).get("HIDE_ANSWER"));
      responseObject.put("QUE_SHOW_LIST", mfaProps.optJSONArray("AD_QUE_SHOW_LIST"));
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForADSQA) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Integer ADSQArandomQuesVal = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings"));
      responseObject.put("AD_SECQA_RANDOM_QUES", ADSQArandomQuesVal);
      JSONObject adSQAConfigurationDetails = getADSecurityQuestionsConfigurationDetails(policyId);
      JSONArray allQuestions = adSQAConfigurationDetails.getJSONArray("ALL_QUESTIONS");

      for (int i = 0; i < allQuestions.length(); i++) {
         JSONObject questionDetail = allQuestions.getJSONObject(i);
         String questionId = questionDetail.optString("QUESTION_ID", null);
         questionDetail.put("IS_WORKFLOW_CONFIGURED", isADQuestionMappedInWF(questionId));
         questionDetail.put("OTHER_POLICY_MAPPED", isADQuestionMappedInOtherPolicyMFA(questionId, policyId));
      }

      responseObject.put("AD_QUESTION_CONFIG", adSQAConfigurationDetails);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      ArrayList configuredQuestions = getMFAADSecurityQuestions(enrollmentToken.getPolicyId(), ResourceBundleMgr.getInstance().getBundle(requestObject));
      responseObject.put("CONFIGURED_QUESTIONS", configuredQuestions);
      responseObject.put("TOTAL_QUESTIONS", configuredQuestions.size());
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      if (!saveADSQASettings(policyId, requestObject)) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         int ranQue = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(policyId, "AD_SECQA_RANDOM_QUES", "SSPQASettings"));
         String format = rb.getString("adssp.mfa.adsqa_failed_to_save")
            + " "
            + MessageFormat.format(rb.getString("adssp.mfa.adsqa_failed_to_save_randques"), ranQue);
         throw new Exception(format);
      } else {
         return true;
      }
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      DBUtil.delete("SSPMFAADQuestionsMap", "POLICY_ID", policyId, 0);
      MFAUtil.setRequestedPCValues(policyId, "SSPQASettings", new JSONObject().put("AD_SECQA_RANDOM_QUES", -1));
      MultiFactAuthenticatorInterface.super.removeConfiguration(policyId, authId);
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      if (operation.equals("MFA")) {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         mfaProps.remove("AD_QUE_SHOW_LIST");
         mfaProps.remove("QUESTION_LIST");
         mfaProps.remove("AD_QUE_ANS");
         mfaProps.remove("AD_SEC_QUE_ANSWERED");
      }
   }
}
