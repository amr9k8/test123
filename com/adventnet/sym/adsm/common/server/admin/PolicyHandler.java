package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.authentication.Credential;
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
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PolicyHandler {
   private static Logger logger = Logger.getLogger(PolicyHandler.class.getName());

   public static DataObject getDefaultQuestions() {
      try {
         return CommonUtil.getPersistence().get("SSPBuildInQ", (Criteria)null);
      } catch (Exception var1) {
         var1.printStackTrace();
         return null;
      }
   }

   public static Hashtable getPolicyInfo(Long policyConfigId, Long policyId) {
      Hashtable hash = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPolicies", "POLICYCONFIG_ID"), policyConfigId, 0);
         crit = crit.and(Column.getColumn("SSPPolicies", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPPolicies", crit);
         if (!obj.isEmpty()) {
            hash.put("policy", obj.getFirstRow("SSPPolicies"));
         }

         Criteria c = new Criteria(Column.getColumn("SSPPolicyDetails", "POLICYCONFIG_ID"), policyConfigId, 0);
         c = c.and(Column.getColumn("SSPPolicyDetails", "POLICY_ID"), policyId, 0);
         DataObject o = CommonUtil.getPersistence().get("SSPPolicyDetails", c);
         if (!o.isEmpty()) {
            Iterator it = o.getRows("SSPPolicyDetails");
            Hashtable policyProps = new Hashtable();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               policyProps.put("PWD_TYPE", r.get("PROPERTY_NAME"));
               policyProps.put("PWD_VALUE", r.get("PROPERTY_VALUE"));
            }

            hash.put("policyProps", policyProps);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return hash;
   }

   public static Hashtable getDefaultDomainPolicy(Long policyId) {
      Hashtable hash = new Hashtable();
      ArrayList OUList = new ArrayList();
      ArrayList GroupList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList selGuids = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0, false);
         DataObject obj = CommonUtil.getPersistence().get("PolicyConfiguration", crit);
         hash.put("policyConfig", obj.getFirstRow("PolicyConfiguration"));
         String domainName = (String)obj.getFirstValue("PolicyConfiguration", "DOMAIN_NAME");
         String groupTN = CommonUtil.getDomainGroupTableName(domainName);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Join ouJoin = new Join("PolicyCriteria", "ADSMOUDetails", new String[]{"DISTINGUISHED_NAME"}, new String[]{"DISTINGUISHED_NAME"}, 1);
         Join groupJoin = new Join("PolicyCriteria", groupTN, new String[]{"DISTINGUISHED_NAME"}, new String[]{"DN_STRING"}, 1);
         sq.addJoin(ouJoin);
         sq.addJoin(groupJoin);
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         sq.addSelectColumn(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMOUDetails", "NAME"));
         sq.addSelectColumn(Column.getColumn(groupTN, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(groupTN, "DN_STRING"));
         sq.addSelectColumn(Column.getColumn(groupTN, "DISPLAY_NAME"));
         crit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), policyId, 0, false);
         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject jsonobj = new JSONObject();
            if ("OU".equalsIgnoreCase((String)dataSet.getValue("OBJECT_CLASS"))) {
               OUList.add((String)dataSet.getValue(4));
               jsonobj.put("OBJECT_CLASS", "ou");
               jsonobj.put("OBJECT_GUID", (String)dataSet.getValue(1));
               String dn = (String)dataSet.getValue(4);
               if (dn.toUpperCase().startsWith("DC")) {
                  jsonobj.put("OBJECT_NAME", dn);
               } else if (dataSet.getValue("NAME") == null) {
                  jsonobj.put("OBJECT_NAME", dn);
               } else {
                  jsonobj.put("OBJECT_NAME", dataSet.getValue("NAME"));
               }
            } else {
               GroupList.add((String)dataSet.getValue(1));
               jsonobj.put("OBJECT_CLASS", "group");
               jsonobj.put("OBJECT_GUID", (String)dataSet.getValue(1));
               if (dataSet.getValue("DISPLAY_NAME") == null) {
                  jsonobj.put("OBJECT_NAME", (String)dataSet.getValue(4));
               } else {
                  jsonobj.put("OBJECT_NAME", (String)dataSet.getValue("DISPLAY_NAME"));
               }
            }

            selGuids.add(jsonobj);
         }

         hash.put("OUList", OUList);
         hash.put("GroupList", GroupList);
         hash.put("selGuids", selGuids);
      } catch (Exception var29) {
         var29.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var28) {
               var28.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var27) {
               var27.printStackTrace();
            }
         }
      }

      return hash;
   }

   public static void updateOUPolicyCriteriaDO(
      DataObject obj, String[] ouGuids, String domainName, Long policyId, Long loginId, Row domainRow, ArrayList selOUsList
   ) {
      try {
         String domainGuid = (String)domainRow.get("OBJECT_GUID");
         if (ouGuids != null && ouGuids.length > 0) {
            ArrayList selOUsGuids = new ArrayList<>(Arrays.asList(ouGuids));
            if (selOUsGuids.contains(domainGuid)) {
               Row row = new Row("PolicyCriteria");
               row.set("POLICY_ID", policyId);
               row.set("OBJECT_GUID", (String)domainRow.get("OBJECT_GUID"));
               row.set("DISTINGUISHED_NAME", (String)domainRow.get("DISTINGUISHED_NAME"));
               row.set("DOMAIN_NAME", domainName);
               row.set("OBJECT_CLASS", "OU");
               obj.addRow(row);
               if (selOUsList != null) {
                  selOUsList.add((String)domainRow.get("DISTINGUISHED_NAME"));
               }
            } else {
               for (String ouGuid : ouGuids) {
                  String dn = OUUtil.getOUProp("OBJECT_GUID", ouGuid, "DISTINGUISHED_NAME", domainName, loginId);
                  if (dn != null) {
                     Row row = new Row("PolicyCriteria");
                     row.set("POLICY_ID", policyId);
                     row.set("OBJECT_GUID", ouGuid);
                     row.set("DISTINGUISHED_NAME", dn);
                     row.set("DOMAIN_NAME", domainName);
                     row.set("OBJECT_CLASS", "OU");
                     obj.addRow(row);
                     if (selOUsList != null) {
                        selOUsList.add(dn);
                     }
                  }
               }
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public static Hashtable getPolicyCriteria(Long policyId, String domainName) {
      Hashtable policyCriteriaDet = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), policyId, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false));
         DataObject obj = CommonUtil.getPersistence().get("PolicyCriteria", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyCriteria");

            while (it.hasNext()) {
               new Properties();
               Row r = (Row)it.next();
               String objClass = (String)r.get("OBJECT_CLASS");
               String dn = (String)r.get("DISTINGUISHED_NAME");
               ArrayList list = policyCriteriaDet.get(objClass) != null ? (ArrayList)policyCriteriaDet.get(objClass) : new ArrayList();
               list.add(dn);
               policyCriteriaDet.put(objClass, list);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return policyCriteriaDet;
   }

   public static ArrayList getQuestionDetails(Long pId) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getQuestionDetails(pId);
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

   public static ArrayList getLoginQuestions(Long loginId, HttpServletRequest request) {
      ArrayList questionList = new ArrayList();

      try {
         questionList = getQuestionList(loginId, request);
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

   public static ArrayList getMFAADSecurityQuestions(Long policyId, AdventNetResourceBundle rb) {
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
               prop.put("QUESTION_TEXT", StringUtil.decodeURIComponent(qText));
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

   public static ArrayList getQuestionList(Long loginId, HttpServletRequest request) {
      ArrayList list = new ArrayList();

      try {
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
         ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/ApplicationResources", locale);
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
               Boolean isMandatory = ((String)row.get("MANDATORY")).equalsIgnoreCase("Yes");
               String qText = rb.getString(qT);
               prop.put("QUESTION_ID", qId);
               prop.put("QUESTION_TEXT", qText);
               prop.put("QUESTION_TYPE", "PreDefined");
               prop.put("IS_MANDATORY", isMandatory);
               list.add(prop);
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return list;
   }

   public static void deleteUserQuestions(Long loginId) {
      try {
         Criteria preCrit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginId, 0, false);
         CommonUtil.getPersistence().delete(preCrit);
         Criteria userCrit = new Criteria(Column.getColumn("SSPCustomQAMap", "USER_LOGIN_ID"), loginId, 0, false);
         CommonUtil.getPersistence().delete(userCrit);
      } catch (Exception var3) {
         var3.printStackTrace();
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

   public static Long buildInQID(ArrayList list, String question) {
      Long questionId = 0L;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      for (int i = 0; i < list.size(); i++) {
         Properties quesProps = (Properties)list.get(i);
         Enumeration e = quesProps.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            if (key.equals("QUESTION_TEXT")
               && (
                  rb.getString((String)quesProps.get("QUESTION_TEXT")).equalsIgnoreCase(question)
                     || ((String)quesProps.get("QUESTION_TEXT")).equalsIgnoreCase(question)
               )) {
               return (Long)quesProps.get("QUESTION_ID");
            }
         }
      }

      return questionId;
   }

   public static Hashtable getQASettings(Long policyId) {
      Hashtable hash = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPQASettings", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPQASettings");
            hash.put("PRE_DEFINED_QUESTIONS", (Integer)r.get("PRE_DEFINED_QUESTIONS"));
            hash.put("USER_DEFINED_QUESTIONS", (Integer)r.get("USER_DEFINED_QUESTIONS"));
            hash.put("QUES_MIN_LENGTH", (Integer)r.get("QUES_MIN_LENGTH"));
            hash.put("QUES_MAX_LENGTH", (Integer)r.get("QUES_MAX_LENGTH"));
            hash.put("ANS_MIN_LENGTH", (Integer)r.get("ANS_MIN_LENGTH"));
            hash.put("ANS_MAX_LENGTH", (Integer)r.get("ANS_MAX_LENGTH"));
            hash.put("DENY_DUP_ANS", (String)r.get("DENY_DUP_ANS"));
            hash.put("DENY_WORD_FRM_QUE", (String)r.get("DENY_WORD_FRM_QUE"));
            hash.put("DENY_USER_NAME_AS_ANS", (String)r.get("DENY_USER_NAME_AS_ANS"));
         }

         hash.put("HIDE_ANSWER", AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_ANSWER", "SSPSecurity"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return hash;
   }

   public static boolean verifyAnswers(Long loginId, Long qId, String ansText, String tableName, Long policyId) {
      boolean status = false;

      try {
         new Hashtable();
         String passwordColumn = "ANSWER_TEXT";
         Hashtable e = getProps(loginId);
         Criteria crit = new Criteria(Column.getColumn(tableName, "USER_LOGIN_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "QUESTION_ID"), qId, 0));
         DataObject o = CommonUtil.getPersistence().get(tableName, crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow(tableName);
            String salt = (String)r.get("SALT");
            String algorithm = (String)r.get("ALGORITHM");
            String ansDBText = "";
            String caseSensitive = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SQA_CASE_SENSITIVE", "SSPQASettings");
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
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return status;
   }

   public static boolean verifyADSecurityQuestAnswers(Long loginId, Long qId, String ansText, String tableName, Long policyId, Hashtable answersMap) {
      boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "QUESTION_ID"), qId, 0);
         DataObject o = CommonUtil.getPersistence().get(tableName, crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow(tableName);
            String ldapName = (String)r.get("ATTRIB_LDAP_NAME");
            String caseSensitive = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SQA_CASE_SENSITIVE", "SSPQASettings");
            ArrayList answerList = (ArrayList)answersMap.get(ldapName.toLowerCase());

            for (int i = 0; i < answerList.size(); i++) {
               String answer = (String)answerList.get(i);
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

   public static Hashtable checkPermission(String domainName, String samAccName) {
      logger.fine("Entering method: checkPermission(domainName, samAccName)");
      Boolean status = false;
      String errMsg = "";

      try {
         Properties userPro = UserUtil.getUserObjectDetails(
            samAccName, domainName, new String[]{"distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID"}, true
         );
         if (userPro.containsKey("ERR_MSG")) {
            errMsg = userPro.getProperty("ERR_MSG");
         }

         String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
         ArrayList userGroups = (ArrayList)userPro.get("memberOf");
         String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         return checkUserPermission(domainName, userDN, userGroups);
      } catch (NullPointerException var13) {
         var13.getMessage();
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         logger.fine("Exiting method: checkPermission(domainName, samAccName)");
      }

      Hashtable tmpHash = new Hashtable();
      if (errMsg.length() > 0) {
         tmpHash.put("eSTATUS", errMsg);
      }

      return tmpHash;
   }

   public static Hashtable checkPermission(String domainName, String samAccName, ArrayList userGroups) {
      Boolean status = false;

      try {
         String userOUDN = UserUtil.getUserDNFrmDB(domainName, samAccName);
         return checkUserPermission(domainName, userOUDN, userGroups);
      } catch (Exception var5) {
         var5.printStackTrace();
         return new Hashtable();
      }
   }

   public static Hashtable checkUserPermission(String domainName, String userOUDN, ArrayList groupsDN) {
      logger.fine("Entering method: checkUserPermission(domainName, userOUDN, groupsDN)");
      Hashtable hashOU = new Hashtable();
      Hashtable hashGroup = new Hashtable();

      Hashtable e;
      try {
         IDMCAPDataProviderImpl.setUserInfo(domainName, userOUDN, groupsDN);
         hashOU = checkDNPermission(domainName, userOUDN);
         hashGroup.put("status", false);
         if (groupsDN != null && !groupsDN.isEmpty()) {
            hashGroup = checkGroupDNPermission(domainName, groupsDN.toArray(new String[groupsDN.size()]), userOUDN);
         }

         if (!(Boolean)hashGroup.get("status")) {
            return hashOU;
         }

         if (!(Boolean)hashOU.get("status")) {
            return hashGroup;
         }

         if ((Integer)hashGroup.get("priority") >= (Integer)hashOU.get("priority")) {
            return hashOU;
         }

         e = hashGroup;
      } catch (Exception var9) {
         var9.printStackTrace();
         return hashOU;
      } finally {
         logger.fine("Exiting method: checkUserPermission(domainName, userOUDN, groupsDN)");
      }

      return e;
   }

   private static Hashtable checkGroupDNPermission(String domainName, String[] groupsDN, String userOUDN) {
      logger.fine("Entering method: checkGroupDNPermission(domainName, groupsDN, userOUDN)");
      Hashtable hash = new Hashtable();
      Boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "DISTINGUISHED_NAME"), groupsDN, 8, false));
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "GROUP", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         query.setCriteria(getCAPCriteria(crit));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyCriteria", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         query.addSelectColumn(Column.getColumn("PolicyConfiguration", "PRIORITY"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         query.addJoin(j);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            for (Iterator it = dataObject.getRows("PolicyCriteria"); it.hasNext(); status = false) {
               Row polCriRow = (Row)it.next();
               Long policyId = (Long)polCriRow.get("POLICY_ID");
               Object priority = dataObject.getValue(
                  "PolicyConfiguration", "PRIORITY", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0)
               );
               Hashtable PLDAPCriteria = checkPolicyLDAPCriteria(policyId, domainName, userOUDN);
               if (!(Boolean)PLDAPCriteria.get("PLDAPCriStatus")) {
                  status = true;
                  hash.put("policyId", policyId);
                  hash.put("priority", priority);
                  break;
               }

               if ((Boolean)PLDAPCriteria.get("status")) {
                  status = true;
                  hash.put("policyId", policyId);
                  hash.put("priority", priority);
                  break;
               }
            }
         }

         hash.put("status", status);
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         logger.fine("Exiting method: checkGroupDNPermission(domainName, groupsDN, userOUDN)");
      }

      return hash;
   }

   private static Hashtable checkDNPermission(String domainName, String userOUDN) {
      logger.fine("Entering method: checkDNPermission(domainName, userOUDN)");
      Hashtable hash = new Hashtable();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), "OU", 0, false));
         Join j = new Join(Table.getTable("PolicyCriteria"), Table.getTable("PolicyConfiguration"), new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         query.addJoin(j);
         query.setCriteria(getCAPCriteria(crit));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn("PolicyConfiguration", "PRIORITY", true));
         DataObject obj = CommonUtil.getPersistence().get(query);
         hash = checkDNPermission(obj, userOUDN, domainName);
      } catch (Exception var10) {
         var10.printStackTrace();
      } finally {
         logger.fine("Exiting method: checkDNPermission(domainName, userOUDN)");
      }

      return hash;
   }

   private static Hashtable checkDNPermission(DataObject polConDO, String userOUDN, String domainName) {
      logger.fine("Entering method: checkDNPermission(polConDO, userOUDN, domainName)");
      Hashtable hash = new Hashtable();
      Boolean status = false;

      try {
         DataObject polGenDO = CommonUtil.getPersistence().get("SSPPolicyGeneral", (Criteria)null);
         if (!polConDO.isEmpty()) {
            String domainDistName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
            Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "PARENT_OU_DN"), domainDistName, 0);
            Iterator it = polConDO.getRows("PolicyCriteria");

            while (it.hasNext()) {
               Row polCriRow = (Row)it.next();
               Long policyId = (Long)polCriRow.get("POLICY_ID");
               String ou = ((String)polCriRow.get("DISTINGUISHED_NAME")).toLowerCase();
               Criteria crit = new Criteria(Column.getColumn("SSPPolicyGeneral", "POLICY_ID"), policyId, 0);
               Row polGenRow = polGenDO.getRow("SSPPolicyGeneral", crit);
               boolean dontInherit = polGenRow.get("DONT_INHERIT_OUS").equals("1");
               Boolean isDNSatisified = false;
               if (ou.equalsIgnoreCase(domainDistName)) {
                  if (isUserDNPermitted(ou, userOUDN, !dontInherit)
                     || !dontInherit && isUserDNPermitted(OUUtil.getOUList(domainName, criteria), userOUDN, true)) {
                     isDNSatisified = true;
                  }
               } else if (isUserDNPermitted(ou, userOUDN, !dontInherit)) {
                  isDNSatisified = true;
               }

               if (isDNSatisified) {
                  Object priority = polConDO.getValue(
                     "PolicyConfiguration", "PRIORITY", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0)
                  );
                  Hashtable PLDAPCriteria = checkPolicyLDAPCriteria(policyId, domainName, userOUDN);
                  Boolean isLDAPCritSatisfied = false;
                  if ((Boolean)PLDAPCriteria.get("PLDAPCriStatus")) {
                     if ((Boolean)PLDAPCriteria.get("status")) {
                        isLDAPCritSatisfied = true;
                     }
                  } else {
                     isLDAPCritSatisfied = true;
                  }

                  if (isLDAPCritSatisfied) {
                     status = true;
                     hash.put("policyId", policyId);
                     hash.put("priority", priority);
                     break;
                  }
               }
            }
         }

         hash.put("status", status);
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         logger.fine("Exiting method: checkDNPermission(polConDO, userOUDN, domainName)");
      }

      return hash;
   }

   public static Hashtable checkPolicyLDAPCriteria(long policyID, String domainName, String userDN) {
      logger.fine("Entering method: checkPolicyLDAPCriteria(policyID, domainName, userDN)");
      Hashtable hash = new Hashtable();
      Boolean status = false;
      Boolean PLDAPCriStatus = false;

      try {
         ArrayList<String> ldapAttributes = new ArrayList<>();
         JSONArray conditions = getPolicyLDAPCriteria(policyID);

         for (int i = 0; i < conditions.length() && conditions.getJSONObject(i).has("ATTRIB_LDAP_NAME"); i++) {
            ldapAttributes.add(conditions.getJSONObject(i).optString("ATTRIB_LDAP_NAME", null));
         }

         new Properties();
         Properties var30 = UserUtil.getObjValList(
            userDN, com.adventnet.sym.adsm.common.server.DomainHandler.getConfiguredValues(domainName, new Long(1L)), ldapAttributes, "distinguishedName"
         );
         boolean isPolicyCriteriaTrue = false;
         if (conditions.length() > 0) {
            PLDAPCriStatus = true;
         }

         for (int i = 0; i < conditions.length() && conditions.getJSONObject(i).has("ATTRIB_LDAP_NAME"); i++) {
            JSONObject condition = conditions.getJSONObject(i);
            String ldapName = condition.optString("ATTRIB_LDAP_NAME", null);
            String relationalOperator = condition.optString("RELATIONAL_OPERATOR", null);
            String logicalOpr = condition.optString("LOGICAL_OPERATOR", null);
            String attributeValue = condition.optString("ATTRIB_VALUE", null);
            int policyPriority = condition.getInt("PRIORITY");
            boolean isConditionTrue = false;
            new ArrayList();
            ArrayList directoryValues = (ArrayList)var30.get(ldapName);
            String directoryValue = null;
            if (directoryValues != null && !directoryValues.isEmpty()) {
               String Value = (String)directoryValues.get(0);

               for (int j = 1; j < directoryValues.size(); j++) {
                  Value = Value + "," + (String)directoryValues.get(j);
               }

               if (Value.length() > 0) {
                  directoryValue = Value;
               }
            }

            if (directoryValue != null) {
               directoryValue = directoryValue.toLowerCase();
            }

            attributeValue = attributeValue.toLowerCase();
            switch (relationalOperator) {
               case "equals":
                  if (directoryValue != null) {
                     isConditionTrue = attributeValue.equalsIgnoreCase(directoryValue);
                     if (isConditionTrue) {
                     }
                  }
                  break;
               case "not_equals":
                  if (directoryValue != null) {
                     isConditionTrue = !attributeValue.equalsIgnoreCase(directoryValue);
                  } else {
                     isConditionTrue = true;
                  }
                  break;
               case "contains":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.contains(attributeValue);
                  }
                  break;
               case "not_contains":
                  if (directoryValue != null) {
                     isConditionTrue = !directoryValue.contains(attributeValue);
                  } else {
                     isConditionTrue = true;
                  }
                  break;
               case "starts_with":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.startsWith(attributeValue);
                  }
                  break;
               case "ends_with":
                  if (directoryValue != null) {
                     isConditionTrue = directoryValue.endsWith(attributeValue);
                  }
                  break;
               case "empty":
                  if (directoryValue == null) {
                     isConditionTrue = true;
                  }
                  break;
               case "not_empty":
                  if (directoryValue != null) {
                     isConditionTrue = true;
                  }
            }

            if (i == 0) {
               isPolicyCriteriaTrue = isConditionTrue;
            } else if ("or".equals(logicalOpr)) {
               isPolicyCriteriaTrue = isPolicyCriteriaTrue || isConditionTrue;
            } else {
               isPolicyCriteriaTrue = isPolicyCriteriaTrue && isConditionTrue;
            }

            if (i == conditions.length() - 1 && isPolicyCriteriaTrue) {
               status = true;
               hash.put("policyId", policyID);
               hash.put("priority", policyPriority);
            }
         }
      } catch (JSONException var27) {
         var27.printStackTrace();
      } catch (Exception var28) {
         var28.printStackTrace();
      } finally {
         hash.put("status", status);
         hash.put("PLDAPCriStatus", PLDAPCriStatus);
         logger.fine("Exiting method: checkPolicyLDAPCriteria(policyID, domainName, userDN)");
      }

      return hash;
   }

   public static JSONArray getPolicyLDAPCriteria(long policyID) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getPolicyLDAPCriteria(policyID);
   }

   public static boolean isUserDNPermitted(String ouDN, String userDN, Boolean inherit) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.isUserDNPermitted(ouDN, userDN, inherit);
   }

   public static boolean isUserDNPermitted(ArrayList ouList, String userOuDN, Boolean inherit) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.isUserDNPermitted(ouList, userOuDN, inherit);
   }

   public static Boolean isUserRestricted(String objGuid) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.isUserRestricted(objGuid);
   }

   public static Boolean isAccountRestricted(DataObject staleAccDO, String objectGuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), objectGuid, 0, false);
         return staleAccDO.getRow("StaleAccountUsers", crit) != null;
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static Hashtable getProps(Long loginId) {
      Hashtable hash = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("AaaLogin", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("AaaLogin", crit);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               hash.put("SamAccountName", (String)r.get("NAME"));
               hash.put("DomainName", (String)r.get("DOMAINNAME"));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hash;
   }

   public static void addAnswer(Long policyId, String answer, Row row) {
      try {
         String twoWay = AdvancedPolicyHandler.getRequiredPCValue(policyId, "ENCRYPT_TWO_WAY", "SSPSecurity");
         String caseSensitive = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SQA_CASE_SENSITIVE", "SSPQASettings");
         if (twoWay.equals("1")) {
            row.set("ANSWER_TWO_WAY", answer);
            row.set("SALT", "");
            row.set("ANSWER_TEXT", "");
         } else {
            String salt = String.valueOf(System.currentTimeMillis());
            String algorithm = APCUtil.getAlgorithm(policyId);
            row.set("ALGORITHM", algorithm);
            row.set("ANSWER_TEXT", AuthUtil.getEncryptedPassword(answer, salt, algorithm));
            row.set("ANSWER_TEXT_CASE_INSENSITIVE", AuthUtil.getEncryptedPassword(answer.toLowerCase(), salt, algorithm));
            row.set("SALT", salt);
            row.set("ANSWER_TWO_WAY", "");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static Properties getPoliciesWithEnrollPermission() {
      Properties prop = new Properties();

      try {
         SelectQuery selectQuery = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getSelectQueryForEnrollmentEnabledPolicies();
         Credential cred = AuthUtil.getUserCredential();
         if (cred != null) {
            Long loggedOnLoginId = cred.getLoginId();
            if (loggedOnLoginId != null && !ADMPRoleHandler.isADSSPUser(loggedOnLoginId)) {
               Criteria criteria = selectQuery.getCriteria();
               String domainName = com.adventnet.sym.adsm.common.server.DomainHandler.getDomainName(loggedOnLoginId);
               criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false));
               selectQuery.setCriteria(criteria);
            }
         }

         DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQuery);
         Iterator it = dataObject.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            prop.put(r.get("POLICY_ID"), r.get("POLICY_NAME"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return prop;
   }

   public static boolean isEnrollAllowed(Long policyId) {
      try {
         SelectQuery selectQuery = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getSelectQueryForEnrollmentEnabledPolicies();
         Criteria criteria = selectQuery.getCriteria();
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get(selectQuery);
         return !dataobject.isEmpty();
      } catch (Exception var4) {
         var4.printStackTrace();
         return false;
      }
   }

   public static ArrayList getAllPolicyIdsForDomain(String domainName) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getAllPolicyIdsForDomain(domainName);
   }

   public static ArrayList getPolicyIdsWithEnrollPermission(String domainName) {
      ArrayList policyIds = new ArrayList();

      try {
         SelectQuery selectQuery = com.manageengine.adssp.server.configuration.policy.PolicyHandler.getSelectQueryForEnrollmentEnabledPolicies();
         Criteria criteria = selectQuery.getCriteria();
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false));
         selectQuery.setCriteria(criteria);
         DataObject dataObj = CommonUtil.getPersistence().get(selectQuery);
         Iterator it = dataObj.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long policyId = (Long)r.get("POLICY_ID");
            policyIds.add(policyId);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return policyIds;
   }

   public static Set<String> getSUDomains() {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getSUDomains();
   }

   public static void UpdatePolicyCriteriaOUGroups(String domainName, String ouGroup) {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_CLASS"), ouGroup, 0, false));
         DataObject obj = CommonUtil.getPersistence().get("PolicyCriteria", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyCriteria");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String Object_GUID = (String)r.get("OBJECT_GUID");
               String OldGUID = (String)r.get("DISTINGUISHED_NAME");
               String BaseTable;
               String DistinguishName;
               DataObject Dataobj;
               if (ouGroup.equals("OU")) {
                  BaseTable = "ADSMOUDetails";
                  DistinguishName = "DISTINGUISHED_NAME";
                  Criteria criteria = new Criteria(Column.getColumn(BaseTable, "DOMAIN_NAME"), domainName, 0);
                  criteria = criteria.and(new Criteria(Column.getColumn(BaseTable, "OBJECT_GUID"), Object_GUID, 0, false));
                  Dataobj = CommonUtil.getPersistence().get(BaseTable, criteria);
               } else {
                  BaseTable = CommonUtil.getDomainTableName(domainName) + "_Groups";
                  DistinguishName = "DN_STRING";
                  Criteria criteria = new Criteria(Column.getColumn(BaseTable, "OBJECT_GUID"), Object_GUID, 0);
                  Dataobj = CommonUtil.getPersistence().get(BaseTable, criteria);
               }

               if (!Dataobj.isEmpty()) {
                  Iterator it1 = Dataobj.getRows(BaseTable);

                  while (it1.hasNext()) {
                     Row r1 = (Row)it1.next();
                     String NewGuid = (String)r1.get(DistinguishName);
                     if (!OldGUID.equals(NewGuid)) {
                        UpdateQuery updateQuery = new UpdateQueryImpl("PolicyCriteria");
                        Criteria criteria1 = new Criteria(Column.getColumn("PolicyCriteria", "OBJECT_GUID"), Object_GUID, 0);
                        updateQuery.setCriteria(criteria1);
                        updateQuery.setUpdateColumn("DISTINGUISHED_NAME", NewGuid);
                        CommonUtil.getPersistence().update(updateQuery);
                     }
                  }
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public static Long getPolicyId(HttpServletRequest request, Long loginId) {
      Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
      if (policyId == null) {
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String logonName = domainDetails.getProperty("LOGIN_NAME");
         if (!domainDetails.isEmpty()) {
            Hashtable policyHash = checkPermission(domainName, logonName);
            policyId = (Long)policyHash.get("policyId");
         }
      }

      return policyId;
   }

   public static String getPolicyName(Long policyId) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getPolicyName(policyId);
   }

   private static Criteria getCAPCriteria(Criteria criteria) {
      return com.manageengine.adssp.server.configuration.policy.PolicyHandler.getCAPCriteria(criteria);
   }
}
