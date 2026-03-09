package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.autoenrollment.csv.CSVEnrollmentHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.PaginatedList;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CSVEnrollmentServlet {
   private static final Logger LOGGER = Logger.getLogger(CSVEnrollmentServlet.class.getName());
   private static volatile CSVEnrollmentServlet instance = null;

   public static CSVEnrollmentServlet getInstance() {
      if (instance == null) {
         synchronized (CSVEnrollmentServlet.class) {
            if (instance == null) {
               instance = new CSVEnrollmentServlet();
            }
         }
      }

      return instance;
   }

   public void getCSVEnrollmentDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         JSONArray enrollmentEnabledPolicies = PolicyHandler.getAllPoliciesWithEnrollPermission(true);
         Long policyId = requestObject.optLong("POLICY_ID");
         if (policyId != 0L && !PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (policyId == 0L && enrollmentEnabledPolicies.length() > 0) {
            policyId = enrollmentEnabledPolicies.getJSONObject(0).optLong("POLICY_ID");
            Long defaultPolicyId = PolicyHandler.getDefaultDomainPolicyID();
            String defaultDomain = DomainHandler.getDefaultDomain();

            for (int i = 0; i < enrollmentEnabledPolicies.length(); i++) {
               if (enrollmentEnabledPolicies.optJSONObject(i).optString("DOMAIN_NAME").equalsIgnoreCase(defaultDomain)) {
                  policyId = enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID");
               }

               if (enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID") == defaultPolicyId) {
                  policyId = defaultPolicyId;
                  break;
               }
            }
         }

         JSONObject customTotpDetails = CSVEnrollmentSchedulerServlet.getCustomTotpConfigDetails(policyId);
         if (customTotpDetails != null && !customTotpDetails.isEmpty()) {
            responseObject.put("CUSTOM_TOTP_DETAILS", customTotpDetails);
         }

         responseObject.put("ENROLLMENT_ENABLED_POLICIES", enrollmentEnabledPolicies);
         responseObject.put("POLICY_ID", policyId);
         responseObject.put("OVERWRITE_ENROLLMENT_DATA", requestObject.optBoolean("OVERWRITE_ENROLLMENT_DATA"));
         List questions = SQAAuthenticator.getQuestionDetails(policyId);
         responseObject.put("QUESTIONS_LIST", questions);
         responseObject.put(
            "QUESTION_ID",
            requestObject.has("QUESTION_ID") ? requestObject.optString("QUESTION_ID") : SQAAuthenticator.getDefaultQuestionId(policyId).toString()
         );
         responseObject.put("IMPORT_COLUMNS", new JSONArray().put("answer"));
         responseObject.put("SUPPORTED_CHARSETS", CommonUtil.SUPPORTED_CHARSETS);
         responseObject.put("FILE_ENCODING", StandardCharsets.UTF_8.toString());
         CSVEnrollmentHandler.getStatus(responseObject);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in getCSVEnrollmentDetails ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var10.getMessage()) ? var10.getMessage() : "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void processCSV(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         if (!CSVEnrollmentHandler.isRunning()) {
            CommonUtil.parseRequest(request, requestObject);
            if (requestObject.optLong("POLICY_ID") > 0L) {
               Long policyId = requestObject.optLong("POLICY_ID");
               requestObject.put("IS_LOCAL_USER_ENROLLMENT", PolicyHandler.isLocalUserPolicyID(policyId));
               if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
                  throw new Exception("adssp.common.error.not_authorized.title");
               }

               JSONArray importColumn = new JSONArray(requestObject.optString("IMPORT_COLUMNS"));
               List<String> importColumnList = new ArrayList<>(CommonUtil.jsonArrayToArrayList(importColumn));
               UploadedFileItem uploadedFileItem = ClientUtil.getUploadedItemFromRequest(request, "enrollmentFile");
               File csvFile = uploadedFileItem.getUploadedFile();
               requestObject.put("CSV_FILE_NAME", uploadedFileItem.getFileName());
               Hashtable<String, Object> enrollmentHash = CSVEnrollmentHandler.getCSVEnrollmentProps(policyId, csvFile, importColumnList, requestObject);
               request.getSession().setAttribute("CSV_ENROLLMENT_PROPS", enrollmentHash);
               responseObject.put("SHOW_SUMMARY_VIEW", "true");
            }

            request.getSession().removeAttribute("CSV_FAILURE_HASH");
         } else {
            responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.enroll_in_process");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception in processCSV ::" + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var11.getMessage()) ? var11.getMessage() : "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponsePlainText(request, response, responseObject);
   }

   public void getSumaryView(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         requestObject.put("SESSION", request.getSession());
         Hashtable<String, Object> enrollmentHash = (Hashtable<String, Object>)request.getSession().getAttribute("CSV_ENROLLMENT_PROPS");
         if (!CSVEnrollmentHandler.isRunning()) {
            if (enrollmentHash != null) {
               PaginatedList<String> paginatedList = (PaginatedList<String>)enrollmentHash.get("CSV_PAGINATED_LIST");
               Set<String> unSelectedUsers = (Set<String>)enrollmentHash.get("UN_SELECTED_USERS");
               if (paginatedList != null && unSelectedUsers != null) {
                  CSVEnrollmentHandler.getSummaryView(paginatedList, unSelectedUsers, requestObject, responseObject);
               }

               JSONObject policyProps = PolicyHandler.getPolicyConfigProps((Long)enrollmentHash.get("POLICY_ID"));
               JSONObject headerDetails = new JSONObject();
               headerDetails.put("POLICY_NAME", policyProps.optString("POLICY_NAME"));
               headerDetails.put("CSV_FILE_NAME", enrollmentHash.get("CSV_FILE_NAME"));
               responseObject.put("HEADER_DETAILS", headerDetails);
            }
         } else {
            responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.enroll_in_process");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in getSumaryView ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var10.getMessage()) ? var10.getMessage() : "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void initiateEnrollment(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("policyId"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         Hashtable<String, Object> enrollmentHash = (Hashtable<String, Object>)request.getSession().getAttribute("CSV_ENROLLMENT_PROPS");
         Long id = AuthUtil.getUserCredential().getLoginId();
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(id);
         Locale locale = ResourceBundleMgr.getInstance().getLocale(new Long(localeId));
         enrollmentHash.put("DEFAULT_LOCALE", locale);
         enrollmentHash.put("INITIATED_BY", AuthUtil.getUserCredential().getLoginName());
         enrollmentHash.put("INITIATOR_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
         enrollmentHash.put("ENROLL_MODULE_NAME", "ADMIN_AUTO_ENROLLMENT_CSV");
         enrollmentHash.put("USER_AGENT", request.getHeader("User-Agent"));
         if (enrollmentHash != null) {
            Set<String> unSelectedUsers = (Set<String>)enrollmentHash.get("UN_SELECTED_USERS");
            Map<String, String> failureList = (Map<String, String>)enrollmentHash.get("FAILURE_LIST");
            if (unSelectedUsers != null) {
               if (!requestObject.optString("USERS").isEmpty()) {
                  CSVEnrollmentHandler.processUsersSelection(new JSONArray(requestObject.optString("USERS")), unSelectedUsers);
               }

               if (unSelectedUsers.size() - failureList.size() == ((Hashtable)enrollmentHash.get("USERS_TO_BE_ENROLLED")).size()) {
                  responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.select_atleast_oneuser");
                  com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
                  return;
               }

               CSVEnrollmentHandler.removeUnselectedUsers(enrollmentHash, unSelectedUsers);
            }

            if (!CSVEnrollmentHandler.isRunning()) {
               Hashtable<String, Hashtable> usersToBeEnrolled = (Hashtable<String, Hashtable>)enrollmentHash.get("USERS_TO_BE_ENROLLED");
               if (usersToBeEnrolled == null || usersToBeEnrolled.isEmpty() && failureList.isEmpty()) {
                  responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.select_atleast_oneuser");
               } else {
                  CSVEnrollmentHandler.initiateEnrollment(enrollmentHash);
                  CSVEnrollmentHandler.getStatus(responseObject);
                  responseObject.put("sSTATUS", "ENROLLMENT_STARTED");
                  request.getSession().removeAttribute("CSV_ENROLLMENT_PROPS");
               }
            } else {
               responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.enroll_in_process");
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in initiateEnrollment ::" + var12.getMessage(), (Throwable)var12);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getStatus(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         CSVEnrollmentHandler.getStatus(responseObject);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in getStatus ::" + var5.getMessage(), (Throwable)var5);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var5.getMessage()) ? var5.getMessage() : "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getEnrollmentResult(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         requestObject.put("SESSION", request.getSession());
         Hashtable<String, Object> csvFailureHash = (Hashtable<String, Object>)request.getSession().getAttribute("CSV_FAILURE_HASH");
         if (!CSVEnrollmentHandler.isRunning()) {
            if (csvFailureHash == null) {
               csvFailureHash = new Hashtable<>();
               CSVEnrollmentHandler.getFailureProps(csvFailureHash, requestObject);
               request.getSession().setAttribute("CSV_FAILURE_HASH", csvFailureHash);
            }

            PaginatedList<String> paginatedList = (PaginatedList<String>)csvFailureHash.get("FAILURE_PAGINATED_LIST");
            Map<String, String> failedUsers = (Map<String, String>)csvFailureHash.get("FAILED_USERS");
            if (paginatedList != null && failedUsers != null) {
               CSVEnrollmentHandler.getFailureView(failedUsers, paginatedList, requestObject, responseObject);
            }

            JSONObject headerDetails = new JSONObject();
            headerDetails.put("POLICY_NAME", csvFailureHash.get("POLICY_NAME"));
            headerDetails.put("CSV_FILE_NAME", csvFailureHash.get("CSV_FILE_NAME"));
            headerDetails.put("START_TIME", csvFailureHash.get("START_TIME"));
            headerDetails.put("END_TIME", csvFailureHash.get("END_TIME"));
            headerDetails.put("IMPORT_COLUMNS", csvFailureHash.get("IMPORT_COLUMNS"));
            responseObject.put("HEADER_DETAILS", headerDetails);
         } else {
            responseObject.put("eSTATUS", "adssp.admin.policies.import_ans.enroll_in_process");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in getEnrollmentResult ::" + var9.getMessage(), (Throwable)var9);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var9.getMessage()) ? var9.getMessage() : "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void generateSampleCSV(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      String productHomeDir = System.getProperty("server.home");
      String filePath = productHomeDir + File.separator + "webapps" + File.separator + "adssp" + File.separator + "html" + File.separator + "sample.csv";

      try (
         FileOutputStream fos = new FileOutputStream(filePath);
         OutputStreamWriter osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
         BufferedWriter out = new BufferedWriter(osr);
      ) {
         CommonUtil.parseRequest(request, requestObject);
         List<String> importColumns = CommonUtil.jsonArrayToArrayList(new JSONArray(requestObject.optString("IMPORT_COLUMNS")));
         Long policyId = requestObject.getLong("POLICY_ID");
         Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
         if (isHardwareToken && importColumns.contains("customtotp secret key")) {
            importColumns.add("customtotp hardware serial number");
         }

         ArrayList list = this.getSampleCSVText(importColumns);

         for (int i = 0; i < list.size(); i++) {
            Map csvArray = (LinkedHashMap)list.get(i);
            if (i == 0) {
               int j = csvArray.size() - 1;

               for (Object key : csvArray.keySet()) {
                  out.write(key.toString());
                  if (j != 0) {
                     out.write(",");
                     j--;
                  }
               }

               out.newLine();
            }

            int j = csvArray.size() - 1;

            for (Object keyx : csvArray.keySet()) {
               out.write(csvArray.get(keyx).toString());
               if (j != 0) {
                  out.write(",");
                  j--;
               }
            }

            out.newLine();
         }

         out.flush();
         responseObject.put("CSV_PATH", request.getContextPath() + "/html/sample.csv");
      } catch (Exception var73) {
         LOGGER.log(Level.SEVERE, ":: Exception in generateSampleCSV ::" + var73.getMessage(), (Throwable)var73);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private ArrayList getSampleCSVText(List<String> importColumns) {
      ArrayList<Map> sampleData = new ArrayList<>();
      Map<String, String> sampleDataOne = new LinkedHashMap<>();
      Map<String, String> sampleDataTwo = new LinkedHashMap<>();
      if (importColumns.size() > 0) {
         sampleDataOne.put("sAMAccountName", "John");
         sampleDataTwo.put("sAMAccountName", "Martin");
         if (importColumns.contains("question")) {
            sampleDataOne.put("question", "What is your favourite sport?");
            sampleDataTwo.put("question", "What is your favourite color?");
         }

         if (importColumns.contains("answer")) {
            sampleDataOne.put("answer", "Football");
            sampleDataTwo.put("answer", "Blue");
         }

         if (importColumns.contains("mobile")) {
            sampleDataOne.put("mobile", "9876543210");
            sampleDataTwo.put("mobile", "9812345607");
         }

         if (importColumns.contains("mail")) {
            sampleDataOne.put("mail", "john@test.com");
            sampleDataTwo.put("mail", "martin.alex@test.com");
         }

         if (importColumns.contains("customtotp secret key")) {
            sampleDataOne.put("customtotp secret key", "1MMHCSFS2C0KJ051E3A76LVFS7BHNYOY");
            sampleDataTwo.put("customtotp secret key", "4MOL7CF5FEGWM7SEHX3735TF3CUPSKPZ");
         }

         if (importColumns.contains("customtotp hardware serial number")) {
            sampleDataOne.put("customtotp hardware serial number", "GALT10949331");
            sampleDataTwo.put("customtotp hardware serial number", "GALT10949339");
         }

         if (importColumns.contains("googleauth secret key")) {
            sampleDataOne.put("googleauth secret key", "OFQRB5NRO4OJ43NRZRNDA6WCFGZHE6CL");
            sampleDataTwo.put("googleauth secret key", "3J6SYHGF4K57UV5WYPWCF6WFPEEW27AM");
         }

         if (importColumns.contains("microsoftauth secret key")) {
            sampleDataOne.put("microsoftauth secret key", "DPRQKL4K7KJMUQLEV77XGBK4NJ3NUIRX");
            sampleDataTwo.put("microsoftauth secret key", "7AEQI4QYNIBG4IOH65B5MYBNCKNYIRKF");
         }

         if (importColumns.contains("zohooneauth secret key")) {
            sampleDataOne.put("zohooneauth secret key", "GUYXPR672LSYRS3L5J632YPLNUFT3LNQ");
            sampleDataTwo.put("zohooneauth secret key", "NRNHN52QL6TIEXPCBZ7H5WSGQ2AJ2WDE");
         }

         sampleData.add(sampleDataOne);
         sampleData.add(sampleDataTwo);
      }

      return sampleData;
   }
}
