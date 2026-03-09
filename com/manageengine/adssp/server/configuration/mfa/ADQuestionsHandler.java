package com.manageengine.adssp.server.configuration.mfa;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.mfa.authenticators.ADQuestionsAuthenticator;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADQuestionsHandler {
   public static JSONArray getADQuestions() {
      JSONArray questions = new JSONArray();

      try {
         SelectQuery query = QueryConstructor.get("SSPADQuestions", (Criteria)null);
         query.addSortColumn(new SortColumn(Column.getColumn("SSPADQuestions", "QUESTION_ID"), true));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPADQuestions");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject question = new JSONObject();

               for (String column : r.getColumns()) {
                  if (column.equalsIgnoreCase("QUESTION_TEXT")) {
                     question.put(column, StringUtil.decodeURIComponent(r.get(column).toString()));
                  } else {
                     question.put(column, r.get(column));
                  }
               }

               questions.put(question);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return questions;
   }

   public static JSONArray getWorkFlowADQuestions() {
      JSONArray questions = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery query = QueryConstructor.get("SSPADQuestions", (Criteria)null);
         query.addSortColumn(new SortColumn(Column.getColumn("SSPADQuestions", "QUESTION_ID"), true));
         query.addJoin(
            new Join(new Table("SSPADQuestions"), new Table("SSPWorkFlowADQuestionsMap"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1)
         );
         query.addSelectColumn(Column.getColumn("SSPWorkFlowADQuestionsMap", "IS_SELECTED"));
         query.addSelectColumn(new Column("SSPADQuestions", "QUESTION_ID"));
         query.addSelectColumn(new Column("SSPADQuestions", "QUESTION_TEXT"));
         query.addSelectColumn(new Column("SSPADQuestions", "ATTRIB_LDAP_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject question = new JSONObject();
            question.put("QUESTION_ID", dataSet.getValue("QUESTION_ID"));
            question.put("QUESTION_TEXT", StringUtil.decodeURIComponent(dataSet.getAsString("QUESTION_TEXT")));
            question.put("ATTRIB_LDAP_NAME", dataSet.getValue("ATTRIB_LDAP_NAME"));
            question.put("IS_SELECTED", dataSet.getValue("IS_SELECTED") != null ? dataSet.getValue("IS_SELECTED") : false);
            question.put("IS_MFA_MAPPED", isADQuestionMappedInMFA(String.valueOf(dataSet.getValue("QUESTION_ID"))));
            questions.put(question);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }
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
            dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            r = new Row("SSPADQuestions");
         } else {
            Criteria c = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
            dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPADQuestions", c);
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
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         } else {
            dataObject.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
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
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPWorkFlowADQuestionsMap", crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public static boolean isADQuestionMappedInOtherPolicyMFA(String qId, Long policyId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      crit = crit.and(new Criteria(Column.getColumn("SSPMFAADQuestionsMap", "POLICY_ID"), policyId, 1));
      DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMFAADQuestionsMap", crit);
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
      DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMFAADQuestionsMap", crit);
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
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPADQuestions", crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static void deleteADQuestion(List<Object> qIds) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), qIds.toArray(), 8);
      DBUtil.getPersistence().delete(criteria);
      checkAndSelectWorkFlowQuestion();
      checkAndDisableMFAConfiguration();
   }

   public static void checkAndSelectWorkFlowQuestion() {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPWorkFlowADQuestionsMap", (Criteria)null);
         if (dObj.isEmpty()) {
            DataObject dobj1 = CommonUtil.getPersistence(new boolean[0]).get("SSPADQuestions", (Criteria)null);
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
            if (ADQuestionsAuthenticator.getMFAADSecurityQuestions(policyId, null).size() == 0) {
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
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } else {
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      }
   }

   public static void changeAttribute(String qId, String ldapName) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPADQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPADQuestions", c);
         Row r = dataObject.getFirstRow("SSPADQuestions");
         r.set("ATTRIB_LDAP_NAME", ldapName);
         dataObject.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var5) {
         throw new Exception("adssp.config.admin_tools.helpdesk.duplicate_attribute");
      }
   }

   public static JSONObject getADSecurityQuestionsConfigurationDetails(Long policyId) {
      JSONObject details = new JSONObject();

      try {
         Hashtable allAttributes = DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user"});
         ArrayList<Properties> userAttributes = (ArrayList<Properties>)allAttributes.get("user");
         JSONObject attributes = new JSONObject();
         ArrayList<String> attrList = new ArrayList<>();

         for (Properties attribute : userAttributes) {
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
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPMFAADQuestionsMap", c);
      if (!selectedStatus) {
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } else if (dataObject.isEmpty()) {
         Row r = new Row("SSPMFAADQuestionsMap");
         r.set("QUESTION_ID", Long.parseLong(qId));
         r.set("IS_MANDATORY", mandateStatus);
         r.set("POLICY_ID", policyId);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } else {
         Row r = dataObject.getFirstRow("SSPMFAADQuestionsMap");
         r.set("IS_MANDATORY", mandateStatus);
         dataObject.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      }
   }
}
