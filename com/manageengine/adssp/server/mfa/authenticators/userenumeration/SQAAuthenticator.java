package com.manageengine.adssp.server.mfa.authenticators.userenumeration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SQAAuthenticator implements MultiFactAuthenticatorInterface {
   private static final String SQ_TABLE = "SSPUserEnumerationQuestions";
   private static final String QUESTION_ID = "QUESTION_ID";
   private static final String QUESTION_TEXT = "QUESTION_TEXT";
   private static final String QUESTION_TYPE = "QUESTION_TYPE";
   private static Logger logger = Logger.getLogger(SQAAuthenticator.class.getName());

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      return false;
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      throw new Exception("INVALID_AUTH_ID");
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return null;
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      if (requestObject.has("Ans") && SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
         int attemptCount = mfaProps.optInt("USER_ATTEMPT_COUNT", 1);
         if (attemptCount >= 5) {
            String errorMsg = ResourceBundleMgr.getInstance().getBundle().getString("adssp.security.que.rp.ua.page.account.blocked");
            MFAController.setMFAClientResponse("MFA_STATUS", "FAILURE", errorMsg, requestObject, false);
            if (requestObject.optBoolean("IS_NATIVE_APP")
               && !mfaProps.optString("OPERATION").equalsIgnoreCase("RESET")
               && !mfaProps.optString("OPERATION").equalsIgnoreCase("UNLOCK")) {
               responseObject.put(
                  "eSTATUS", MobileUtil.isThisFeatureSupported(requestObject, 173L, 167L) ? "adssp.security.que.rp.ua.page.account.blocked" : errorMsg
               );
               responseObject.put("LOAD", "N/A");
            } else {
               if (!mfaProps.optBoolean("IS_REDIRECT")) {
                  boolean isRedirectAction = mfaProps.optString("OPERATION").equalsIgnoreCase("twoFactor") && requestObject.optBoolean("IS_MOBILE");
                  throw new RedirectException(mfaProps.optString("ERROR_API", null), isRedirectAction ? true : mfaProps.optBoolean("IS_REDIRECT"));
               }

               session.setAttribute("LOGIN_STATUS_MSG", errorMsg);
               responseObject.put("REPLACE_LOCATION", mfaProps.optString("ERROR_API", null));
               responseObject.put("LOAD", "N/A");
            }
         } else {
            mfaProps.put("USER_ATTEMPT_COUNT", ++attemptCount);
            responseObject.put("eSTATUS", "adssp.security.que.rp.ua.page.invalid.answer");
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.SQA_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      }

      if (!mfaProps.has("QUE_SHOW_LIST")) {
         mfaProps.put("QUE_SHOW_LIST", getRandomQuestions(requestObject));
      }

      Long userAttemptCount = mfaProps.optLong("USER_ATTEMPT_COUNT", 1L);
      if (userAttemptCount != 1L) {
         responseObject.put("ATTEMPTS_REMAINING", 6L - userAttemptCount);
      }

      responseObject.put("HIDE_ANSWER", "1");
      responseObject.put("QUE_SHOW_LIST", mfaProps.optJSONArray("QUE_SHOW_LIST"));
      responseObject.put("CAPTCHA", true);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   public static JSONArray getConfiguredSQADetails(JSONObject requestObject, boolean needToTranslate) {
      JSONArray questions = new JSONArray();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         SelectQuery query = QueryConstructor.get("SSPUserEnumerationQuestions", (Criteria)null);
         query.addSortColumn(new SortColumn(Column.getColumn("SSPUserEnumerationQuestions", "QUESTION_ID"), true));
         DataObject dataObject = DBUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPUserEnumerationQuestions");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject question = new JSONObject();
               question.put("QUESTION_ID", r.get("QUESTION_ID"));
               question.put("QUESTION_TEXT", needToTranslate ? rb.getString((String)r.get("QUESTION_TEXT")) : r.get("QUESTION_TEXT"));
               question.put("QUESTION_TYPE", "PreDefined");
               questions.put(question);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception Occurred during getConfiguredSQADetails : " + var9.getMessage());
      }

      return questions;
   }

   public static JSONObject updateSecurityQuestion(String qId, String qText) throws Exception {
      JSONObject status = new JSONObject();

      try {
         DataObject dataObject = null;
         Boolean update = true;
         Row r = null;
         if (qId == null) {
            update = false;
            dataObject = DBUtil.getPersistence().constructDataObject();
            r = new Row("SSPUserEnumerationQuestions");
         } else {
            Criteria c = new Criteria(Column.getColumn("SSPUserEnumerationQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
            dataObject = DBUtil.getPersistence().get("SSPUserEnumerationQuestions", c);
            r = dataObject.getFirstRow("SSPUserEnumerationQuestions");
         }

         if (qText != null) {
            r.set("QUESTION_TEXT", qText);
         }

         if (update) {
            dataObject.updateRow(r);
         } else {
            dataObject.addRow(r);
         }

         DBUtil.getPersistence().update(dataObject);
         status.put("QUESTION_ID", r.get("QUESTION_ID"));
         status.put("QUESTION_TEXT", StringUtil.decodeURIComponent((String)r.get("QUESTION_TEXT")));
         return status;
      } catch (Exception var7) {
         throw new Exception("adssp.request.invalid.param.error");
      }
   }

   public static void deleteQuestion(String qId) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPUserEnumerationQuestions", "QUESTION_ID"), Long.parseLong(qId), 0);
         DBUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception Occurred during deleteSecurityQuestion : " + var2.getMessage());
      }
   }

   public static long getQuestionsCount() {
      try {
         SelectQuery countSq = new SelectQueryImpl(Table.getTable("SSPUserEnumerationQuestions"));
         countSq.addSelectColumn(Column.getColumn("SSPUserEnumerationQuestions", "QUESTION_ID"));
         return DBUtilHandler.getTotalCount(countSq);
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception Occurred during getQuestionsCount : " + var1.getMessage());
         return 0L;
      }
   }

   private static JSONArray getRandomQuestions(JSONObject requestObject) {
      JSONArray questions = getConfiguredSQADetails(requestObject, true);
      int remove = questions.length() > 2 ? questions.length() - 2 : 0;

      for (int i = 0; i < remove; i++) {
         SecureRandom r = new SecureRandom();
         questions.remove(r.nextInt(questions.length()));
      }

      return questions;
   }
}
