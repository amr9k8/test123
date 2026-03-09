package com.manageengine.adssp.server.configuration.autoenrollment.csv;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.PaginatedList;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CSVEnrollmentHandler {
   public static final String SAM_ACCOUNT_NAME = "samAccountName";
   public static final String QUESTION = "question";
   public static final String ANSWER = "answer";
   public static final String MOBILE = "mobile";
   public static final String MAIL = "mail";
   public static final String DUO = "duo";
   public static final String CUSTOM_TOTP = "customtotp secret key";
   public static final String GOOGLE_AUTH = "googleauth secret key";
   public static final String MS_AUTH = "microsoftauth secret key";
   public static final String ZOHO_ONE_AUTH = "zohooneauth secret key";
   public static final String HARDWARE_TOKEN_SERIAL_NUMBER = "customtotp hardware serial number";
   private static CSVEnrollmentThread enrollmentThread;
   public static final String IS_LOCAL_USER_ENROLLMENT = "IS_LOCAL_USER_ENROLLMENT";

   public static Hashtable<String, Object> getCSVEnrollmentProps(Long policyId, File file, List<String> importColumns, JSONObject enrollmentProps) throws Exception {
      boolean isLocalUserReq = enrollmentProps.optBoolean("IS_LOCAL_USER_ENROLLMENT");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      if (!importColumns.contains("samAccountName".toLowerCase())) {
         importColumns.add("samAccountName".toLowerCase());
      }

      Hashtable csvList = ReportUtil.getListFromCSV(file, enrollmentProps.optString("FILE_ENCODING", StandardCharsets.UTF_8.toString()), false, 0);
      Vector headerVector = (Vector)csvList.get("HeaderVector");
      List<Vector> csvBody = (List<Vector>)csvList.get("CsvList");
      int importColumnSize = importColumns.contains("duo") ? importColumns.size() - 1 : importColumns.size();
      Hashtable<String, Integer> positionHash = getHeaderPositions(headerVector, csvBody, importColumns, importColumnSize);
      Integer samAccountName_Pos = positionHash.get("samAccountName".toLowerCase() + "_pos");
      Integer question_Pos = positionHash.get("question_pos");
      Integer answer_Pos = positionHash.get("answer_pos");
      Integer mail_Pos = positionHash.get("mail_pos");
      Integer mobile_Pos = positionHash.get("mobile_pos");
      Integer google_auth_Pos = positionHash.get("googleauth secret key_pos");
      Integer ms_auth_Pos = positionHash.get("microsoftauth secret key_pos");
      Integer zoho_oneAuth_Pos = positionHash.get("zohooneauth secret key_pos");
      Integer custom_totp_Pos = positionHash.get("customtotp secret key_pos");
      Integer hardware_token_serial_number_Pos = positionHash.get("customtotp hardware serial number_pos");
      String domainName = isLocalUserReq ? "localusers.domain" : CommonUtil.getDomainName(policyId);
      Hashtable<String, ArrayList> usersToBeEnrolled = new Hashtable<>();
      Map<String, String> failureList = new HashMap<>();

      for (Vector csvBodyRow : csvBody) {
         try {
            if (csvBodyRow.size() != importColumnSize) {
               failureList.put(csvBodyRow.get(samAccountName_Pos).toString(), rb.getString("adssp.reports.enroll_rep.disenroll.conflict.reasons_data3"));
            } else {
               String name = csvBodyRow.get(samAccountName_Pos).toString().toLowerCase();
               Hashtable userEnrollmentData = new Hashtable();
               userEnrollmentData.put("NAME", name);
               userEnrollmentData.put("QUESTION", importColumns.contains("question") && question_Pos != null ? csvBodyRow.get(question_Pos) : "-");
               userEnrollmentData.put("QUESTION_ID", enrollmentProps.optLong("QUESTION_ID"));
               userEnrollmentData.put("ANSWER", importColumns.contains("answer") && answer_Pos != null ? csvBodyRow.get(answer_Pos) : "-");
               userEnrollmentData.put("MOBILE", importColumns.contains("mobile") && mobile_Pos != null ? csvBodyRow.get(mobile_Pos) : "-");
               userEnrollmentData.put("MAIL", importColumns.contains("mail") && mail_Pos != null ? csvBodyRow.get(mail_Pos) : "-");
               userEnrollmentData.put("GOOGLE_AUTH", google_auth_Pos != null ? csvBodyRow.get(google_auth_Pos) : "-");
               userEnrollmentData.put("MS_AUTH", ms_auth_Pos != null ? csvBodyRow.get(ms_auth_Pos) : "-");
               userEnrollmentData.put("ZOHO_ONEAUTH", zoho_oneAuth_Pos != null ? csvBodyRow.get(zoho_oneAuth_Pos) : "-");
               userEnrollmentData.put("CUSTOM_TOTP", custom_totp_Pos != null ? csvBodyRow.get(custom_totp_Pos) : "-");
               userEnrollmentData.put(
                  "HARDWARE_TOKEN_SERIAL_NUMBER", hardware_token_serial_number_Pos != null ? csvBodyRow.get(hardware_token_serial_number_Pos) : "-"
               );
               userEnrollmentData.put("DOMAIN_NAME", domainName);
               userEnrollmentData.put("ENROLL_DUO", importColumns.contains("duo"));
               ArrayList userEnrollmentDataList = new ArrayList();
               if (usersToBeEnrolled.containsKey(name)) {
                  userEnrollmentDataList = usersToBeEnrolled.get(name);
               }

               userEnrollmentDataList.add(userEnrollmentData);
               usersToBeEnrolled.put(name, userEnrollmentDataList);
            }
         } catch (Exception var29) {
            var29.printStackTrace();
         }
      }

      if (failureList.size() == csvBody.size()) {
         throw new Exception("adssp.admin.policies.import_ans.improper_file");
      } else {
         Hashtable<String, Object> enrollmentHash = new Hashtable<>();
         enrollmentHash.put("USERS_TO_BE_ENROLLED", usersToBeEnrolled);
         enrollmentHash.put("FAILURE_LIST", failureList);
         enrollmentHash.put("CSV_FILE_NAME", enrollmentProps.optString("CSV_FILE_NAME"));
         enrollmentHash.put("POLICY_ID", policyId);
         enrollmentHash.put("IS_OVERWRITE", enrollmentProps.optBoolean("OVERWRITE_ENROLLMENT_DATA"));
         enrollmentHash.put("UN_SELECTED_USERS", new HashSet());
         enrollmentHash.put("CSV_PAGINATED_LIST", getPaginatedList(enrollmentHash));
         enrollmentHash.put("IMPORT_COLUMNS", importColumns);
         enrollmentHash.put("IS_LOCAL_USER_ENROLLMENT", isLocalUserReq);
         importColumns.remove("samAccountName".toLowerCase());
         return enrollmentHash;
      }
   }

   public static Hashtable<String, Integer> getHeaderPositions(Vector headerVector, List<Vector> csvBody, List<String> importColumns, int importColumnSize) throws Exception {
      Hashtable<String, Integer> positionHash = new Hashtable<>();
      if (csvBody.size() == 0) {
         throw new Exception("adssp.admin.policies.import_ans.file_no_content");
      } else if (headerVector.size() == 0) {
         throw new Exception("adssp.admin.policies.import_ans.provide_header");
      } else if (importColumnSize != headerVector.size()) {
         throw new Exception("adssp.admin.policies.import_ans.mismatch_option");
      } else {
         for (int i = 0; i < headerVector.size(); i++) {
            String headerString = (String)headerVector.get(i);
            if (!importColumns.contains(headerString.toLowerCase())) {
               throw new Exception("adssp.admin.policies.import_ans.mismatch_option");
            }

            if (positionHash.containsKey(headerString.toLowerCase() + "_pos")) {
               throw new Exception("adssp.admin.policies.import_ans.provide_header");
            }

            positionHash.put(headerString.toLowerCase() + "_pos", i);
         }

         if (!positionHash.containsKey("samAccountName".toLowerCase() + "_pos")) {
            throw new Exception("adssp.admin.policies.import_ans.provide_header");
         } else {
            return positionHash;
         }
      }
   }

   public static boolean isRunning() {
      return enrollmentThread != null && enrollmentThread.isAlive();
   }

   public static void getStatus(JSONObject responseObject) {
      JSONObject status = new JSONObject();

      try {
         if (enrollmentThread != null) {
            String alertStyle = "status-alert-danger";
            String statusMsg = "";
            responseObject.put("CSV_ENROLLMENT_STATUS", status);
            if (isRunning()) {
               statusMsg = "adssp.configuration.auto_enroll.progress.running";
               status.put("IS_RUNNING", true);
               alertStyle = "status-alert-info";
            }

            int totalUsers = enrollmentThread.getTotalUsers();
            int failedUsers = enrollmentThread.getFailedUsersCount();
            Long enrolledUsers = enrollmentThread.getEnrolledUsersCount();
            if (!status.optBoolean("IS_RUNNING")) {
               String iconStyle = "icn-cross";
               if (failedUsers == 0) {
                  alertStyle = "status-alert-success";
                  statusMsg = "adssp.admin.policies.import_ans.auto_enroll_success";
                  iconStyle = "icn-success";
                  enrollmentThread.clear();
                  enrollmentThread = null;
               } else if (failedUsers == totalUsers) {
                  statusMsg = "adssp.admin.policies.import_ans.auto_enroll_failed_all_users";
               } else {
                  statusMsg = "adssp.admin.policies.import_ans.auto_enroll_failed_all_users_some_users";
               }

               status.put("ICON_STYLE", iconStyle);
            }

            status.put("TOTAL_USERS", totalUsers);
            status.put("COMPLETED_USERS", enrolledUsers + failedUsers);
            status.put("FAILED_USERS", failedUsers);
            status.put("STATUS_MESSAGE", statusMsg);
            status.put("ALERT_STYLE", alertStyle);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static PaginatedList<String> getPaginatedList(Hashtable<String, Object> enrollmentHash) {
      Hashtable<String, Hashtable> usersToBeEnrolled = (Hashtable<String, Hashtable>)enrollmentHash.get("USERS_TO_BE_ENROLLED");
      Map<String, String> failureList = (HashMap)enrollmentHash.get("FAILURE_LIST");
      List<String> users = new ArrayList<>(usersToBeEnrolled.keySet());
      List<String> failedUsers = new ArrayList<>(failureList.keySet());
      users.addAll(failedUsers);
      Collections.sort(users);
      return new PaginatedList<>(users);
   }

   public static void getSummaryView(PaginatedList<String> paginatedList, Set<String> unSelectedUsers, JSONObject requestObject, JSONObject responseObject) throws JSONException {
      String searchString = requestObject.optString("SEARCH_STRING").trim();
      JSONObject reportSettings = new JSONObject();
      if (!searchString.isEmpty()) {
         paginatedList.searchList(searchString);
         reportSettings.put("SEARCH_STRING", searchString);
      } else {
         paginatedList.clearSearch();
      }

      PaginatedList.doPaginate(paginatedList, requestObject);
      reportSettings.put("NAVIGATION_PARAMS", PaginatedList.getNavigationParams(paginatedList));
      responseObject.put("REPORT_SETTINGS", reportSettings);
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (session != null) {
         if (!requestObject.optString("USERS").isEmpty()) {
            processUsersSelection(new JSONArray(requestObject.optString("USERS")), unSelectedUsers);
         }

         JSONArray users = new JSONArray();

         for (String userName : paginatedList.getListForCurrentPage()) {
            JSONObject userObject = new JSONObject();
            userObject.put("NAME", userName);
            userObject.put("IS_SELECTED", !unSelectedUsers.contains(userName));
            users.put(userObject);
         }

         responseObject.put("USERS", users);
      }
   }

   public static void processUsersSelection(JSONArray users, Set<String> unSelectedUsers) {
      for (int i = 0; i < users.length(); i++) {
         JSONObject user = users.optJSONObject(i);
         if (user.optBoolean("IS_SELECTED")) {
            unSelectedUsers.remove(user.optString("NAME"));
         } else {
            unSelectedUsers.add(user.optString("NAME"));
         }
      }
   }

   public static void removeUnselectedUsers(Hashtable<String, Object> enrollmentHash, Set<String> unSelectedUsers) {
      Hashtable<String, Hashtable> usersToBeEnrolled = (Hashtable<String, Hashtable>)enrollmentHash.get("USERS_TO_BE_ENROLLED");
      Map<String, String> failureList = (HashMap)enrollmentHash.get("FAILURE_LIST");
      new ArrayList<>(failureList.keySet());
      if (unSelectedUsers != null && !unSelectedUsers.isEmpty()) {
         for (String user : unSelectedUsers) {
            failureList.remove(user);
            usersToBeEnrolled.remove(user);
         }
      }
   }

   public static void initiateEnrollment(Hashtable<String, Object> enrollmentHash) throws Exception {
      if (enrollmentThread != null) {
         enrollmentThread.clear();
      }

      enrollmentThread = new CSVEnrollmentThread(enrollmentHash);
      enrollmentThread.start();
   }

   public static void getFailureProps(Hashtable<String, Object> failureHash, JSONObject requestObject) {
      if (enrollmentThread != null && enrollmentThread.getFailedUsersCount() > 0) {
         failureHash.put("FAILURE_PAGINATED_LIST", new PaginatedList<>(new ArrayList<>(enrollmentThread.getFailedUsers().keySet())));
         failureHash.put("POLICY_NAME", PolicyHandler.getPolicyName(enrollmentThread.getPolicyId()));
         failureHash.put("START_TIME", TimeZoneUtil.getTimeInCustomFormat(enrollmentThread.getStartTime(), requestObject));
         failureHash.put("END_TIME", TimeZoneUtil.getTimeInCustomFormat(enrollmentThread.getEndTime(), requestObject));
         failureHash.put("CSV_FILE_NAME", enrollmentThread.getFileName());
         failureHash.put("IMPORT_COLUMNS", enrollmentThread.getImportColumns());
         failureHash.put("FAILED_USERS", enrollmentThread.getFailedUsers());
      }

      enrollmentThread = null;
   }

   public static void getFailureView(Map<String, String> failedUsers, PaginatedList<String> paginatedList, JSONObject requestObject, JSONObject responseObject) throws JSONException {
      String searchString = requestObject.optString("SEARCH_STRING").trim();
      JSONObject reportSettings = new JSONObject();
      if (!searchString.isEmpty()) {
         paginatedList.searchList(searchString);
         reportSettings.put("SEARCH_STRING", searchString);
      } else {
         paginatedList.clearSearch();
      }

      PaginatedList.doPaginate(paginatedList, requestObject);
      reportSettings.put("NAVIGATION_PARAMS", PaginatedList.getNavigationParams(paginatedList));
      responseObject.put("REPORT_SETTINGS", reportSettings);
      JSONArray users = new JSONArray();

      for (String userName : paginatedList.getListForCurrentPage()) {
         JSONObject userObject = new JSONObject();
         userObject.put("NAME", userName);
         userObject.put("FAILURE_MESSAGE", failedUsers.get(userName));
         users.put(userObject);
      }

      responseObject.put("USERS", users);
   }
}
