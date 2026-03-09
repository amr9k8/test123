package com.manageengine.adssp.server.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.reports.util.AuditTimeUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserAccountControlUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.CSVReader;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.input.BOMInputStream;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportUtil {
   private static Logger logger = Logger.getLogger(ReportUtil.class.getName());
   public static String[] longDataTypeColumns = new String[]{
      "WHEN_CREATED",
      "WHEN_CHANGED",
      "LAST_LOGON_TIME",
      "LAST_LOGOFF_TIME",
      "BAD_PASSWORD_TIME",
      "ACCOUNT_LOCK_ON_TIME",
      "PASSWORD_LAST_SET",
      "CREATION_TIME",
      "LAST_ACCESS_TIME",
      "LAST_WRITE_TIME",
      "MODIFIED_TIME",
      "CREATED_ON",
      "CHANGED_ON",
      "LOCK_OUT_TIME"
   };

   public static boolean isFilterEnabled(long compare, long filter) {
      try {
         if ((compare & filter) == compare) {
            return true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isFilterEnabled", (Throwable)var5);
      }

      return false;
   }

   public static String constructingCriteria(long filterAsBit, long[] filters, String[] actions, String criteria) {
      String query = "";

      for (int i = 0; i < filters.length; i++) {
         if (isFilterEnabled(filters[i], filterAsBit)) {
            if (query.equals("")) {
               query = criteria + "'" + actions[i] + "'";
            } else {
               query = query + " OR " + criteria + "'" + actions[i] + "'";
            }
         }
      }

      return query;
   }

   public static SelectQuery metaDataQuery(long fromTime, long toTime, String tableName) {
      logger.log(Level.INFO, "FromTime : " + fromTime + ". ToTime : " + toTime);
      SelectQuery stQuery = new SelectQueryImpl(new Table("SSPMETATABLE"));
      Criteria criteria1 = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), fromTime, 6);
      criteria1 = criteria1.and(new Criteria(Column.getColumn("SSPMETATABLE", "END_TIME"), fromTime, 4));
      Criteria criteria2 = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), toTime, 6);
      criteria2 = criteria2.and(new Criteria(Column.getColumn("SSPMETATABLE", "END_TIME"), toTime, 4));
      Criteria criteria3 = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), fromTime, 4);
      criteria3 = criteria3.and(new Criteria(Column.getColumn("SSPMETATABLE", "END_TIME"), toTime, 6));
      Criteria common = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), 0, 0);
      Criteria fCrit = criteria1.or(criteria2).or(criteria3).or(common);
      fCrit = fCrit.and(new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), tableName, 0, false));
      stQuery.setCriteria(fCrit);
      stQuery.addSelectColumn(Column.getColumn("SSPMETATABLE", "*"));
      return stQuery;
   }

   public static boolean isAuditTableExist(String tableName) {
      boolean exist = true;

      try {
         new Row(tableName);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in checkTable. " + tableName + " does not exist !");
         exist = false;
      }

      return exist;
   }

   public static void setReportOUMapping(JSONObject requestObject, Long loginId, String domainName) {
      setReportOUMapping(requestObject, loginId, domainName, null);
   }

   public static JSONObject getResultSet(JSONArray selectedAttributeListArray, DataSet dataSet, JSONObject reportData, ADSSPResourceBundle rb) {
      JSONObject list = new JSONObject();
      Boolean isExport = (Boolean)reportData.get("EXPORT");
      List timeFormatLdapAttrib = Arrays.asList(EnrollmentReportHandler.TIME_FORMAT_LDAP_VALUES);

      try {
         for (int i = 0; i < selectedAttributeListArray.length(); i++) {
            JSONObject columnValues = (JSONObject)selectedAttributeListArray.get(i);
            String attribColumnName = columnValues.optString("ATTRIB_COLUMN_NAME");
            String attribLdapName = columnValues.optString("ATTRIB_LDAP_NAME");
            String val = dataSet.getString(attribColumnName);
            if (val == null) {
               if (timeFormatLdapAttrib.contains(attribLdapName)) {
                  val = "0";
               } else {
                  val = "-";
               }
            }

            if ("MOBILE_NUMBER".equals(attribColumnName)) {
               list.put("MOBILE_NUMBER", val == null ? "-" : val);
               if (!"-".equals(val)) {
                  Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(val.split(",")));
                  val = String.join(",", duplicatesRemoved);
                  boolean addMoreField = duplicatesRemoved.size() > 1 && val.length() > 10;
                  list.put("MOBILE_COLUMN_VALUE", addMoreField ? val.substring(0, 10) + "..." : val);
                  list.put("IS_MORE_MOBILE", addMoreField);
               }
            } else if ("E_MAIL".equals(attribColumnName)) {
               list.put("E_MAIL", val == null ? "-" : val);
               if (!"-".equals(val)) {
                  Set<String> duplicatesRemoved = new LinkedHashSet<>(Arrays.asList(val.split(",")));
                  val = String.join(",", duplicatesRemoved);
                  boolean addMoreField = duplicatesRemoved.size() > 1 && val.length() > 10;
                  list.put("EMAIL_COLUMN_VALUE", addMoreField ? val.substring(0, 10) + "..." : val);
                  list.put("IS_MORE_EMAIL", addMoreField);
               }
            } else if (timeFormatLdapAttrib.contains(attribLdapName)) {
               val = Long.valueOf(dataSet.getLong(attribColumnName)) == 0L
                  ? "0"
                  : rb.getString(
                     TimeZoneUtil.getTimeInCustomFormat(
                        TimeZoneUtil.getDateFromFileTime(Long.parseLong(val)), (JSONObject)reportData.get("CUSTOM_DATE_FORMAT"), rb
                     )
                  );
               if (attribLdapName.equals("accountExpires") && val.equals("0")) {
                  val = rb.getString("adssp.reports.adreport.status.never_expires");
               }
            } else if (attribLdapName.equals("userAccountControl")) {
               val = UserAccountControlUtil.getAccountStatus(Integer.parseInt(val));
            } else if (attribColumnName.equals("ENROLLED_TIME") || attribColumnName.equals("MODIFIED_TIME")) {
               val = Long.valueOf(dataSet.getLong(attribColumnName)) == 0L
                  ? "adssp.reports.adreport.status.NA"
                  : TimeZoneUtil.getTimeInCustomFormat(dataSet.getLong(attribColumnName), (JSONObject)reportData.get("CUSTOM_DATE_FORMAT"), rb);
            } else if (attribLdapName.equals("manager") && val.startsWith("CN")) {
               val = val.substring(3, val.indexOf(","));
            }

            if (isExport && val.length() > 30) {
               val = val.replaceAll(",", ", ");

               for (int j = 30; j < val.length(); j += 30) {
                  val = val.substring(0, j) + val.substring(j).replaceFirst("/", "/ ");
               }
            }

            list.put(attribColumnName, val);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getResultSet Method ", (Throwable)var14);
      }

      return list;
   }

   public static JSONArray getEnrollmentReportColumnList(JSONObject reportDet, String reportId) throws Exception {
      JSONArray columnList = new JSONArray();

      try {
         ArrayList attributeList = ReportAttributeHandler.getInstance().getViewColumn(Integer.parseInt(reportId));
         Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
         String domainName = reportDet.optString("DOMAIN_NAME");
         String usersTable = DomainUtil.getDomainUserTableName(domainName);
         int customAttribCount = 0;

         for (int i = 0; i < attributeList.size(); i++) {
            JSONObject columnObj = new JSONObject();
            Properties columnValues = (Properties)attributeList.get(i);
            String attribColumnName = (String)columnValues.get("ATTRIB_COLUMN_NAME");
            String ldapName = (String)columnValues.get("ATTRIB_LDAP_NAME");
            String attribTableName = columnValues.get("TABLE_NAME").toString();
            Boolean isDateDataType = "DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase()));
            columnObj.put("ATTRIB_ID", columnValues.get("ATTRIB_ID"));
            columnObj.put("ATTRIB_DISP_NAME", (String)columnValues.get("ATTRIB_DISP_NAME"));
            columnObj.put("ATTRIB_COLUMN_NAME", attribColumnName);
            columnObj.put(
               "SHOW_SEARCH",
               !Arrays.asList(EnrollmentReportHandler.TIME_FORMAT_LDAP_VALUES).contains(columnValues.get("ATTRIB_LDAP_NAME"))
                  && columnValues.get("SHOW_SEARCH").toString().equals("true")
                  && !isDateDataType
            );
            columnObj.put("IS_FILTER_COLUMN", Arrays.asList(EnrollmentReportHandler.ENROLL_FILTER_COLUMNS).contains(attribColumnName));
            columnObj.put("IS_SORTABLE", (Boolean)columnValues.get("IS_SORTABLE"));
            columnObj.put("IS_VISIBLE", true);
            columnObj.put("IS_MANDATORY", (Boolean)columnValues.get("IS_MANDATORY"));
            if (columnValues.get("TABLE_NAME").toString().equals("ADSMUserCustomDetails")) {
               customAttribCount++;
            }

            if (attribColumnName.equals("AUTHENTICATOR_NAME")) {
               reportDet.put("TOTP_AUTH_NAME", "true");
            }

            if (ldapName.equalsIgnoreCase("primaryGroupID")) {
               reportDet.put("isPrimaryGroupIdSelected", "true");
            }

            if (attribTableName.equals("%domainName%_Users")) {
               columnValues.put("TABLE_NAME", usersTable);
            }

            if (attribColumnName.equalsIgnoreCase("USER_ACCOUNT_CONTROL")) {
               columnObj.put("IS_DROPDOWN_SEARCH", true);
               columnObj.put(
                  "SEARCH_OPTIONS",
                  new JSONArray()
                     .put(new JSONObject().put("CLIENT_VALUE", "adssp.common.text.all").put("SERVER_VALUE", "All"))
                     .put(new JSONObject().put("CLIENT_VALUE", "adssp.admin.common.text.enabled").put("SERVER_VALUE", "Enabled"))
                     .put(new JSONObject().put("CLIENT_VALUE", "adssp.admin.common.text.disabled").put("SERVER_VALUE", "Disabled"))
               );
            }

            columnList.put(columnObj);
         }

         reportDet.put("CUSTOM_ATTRIB_COUNT", customAttribCount);
         reportDet.put("ATTRIBUTE_LIST", attributeList);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getEnrollmentReportColumnList Method ", (Throwable)var15);
      }

      return columnList;
   }

   public static String getTableNameForSearchString(String searchColumnName, JSONArray selectedAttribColumnList) {
      try {
         for (int i = 0; i < selectedAttribColumnList.length(); i++) {
            JSONObject columnValue = (JSONObject)selectedAttribColumnList.get(i);
            String tableName = columnValue.optString("TABLE_NAME");
            if (searchColumnName.equalsIgnoreCase(columnValue.optString("ATTRIB_COLUMN_NAME"))) {
               return tableName;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getTableNameForSearchString Method ", (Throwable)var5);
      }

      return null;
   }

   public static void setReportOUMapping(JSONObject requestObject, Long loginId, String domainName, String domainDN) {
      try {
         int reportId = requestObject.getInt("REPORT_ID");
         if (reportId >= 300 && reportId <= 309) {
            reportId = 306;
         }

         if (domainName == null) {
            domainName = requestObject.optString("DOMAIN_NAME", null);
         }

         HashMap<String, String> techOuListMap = ReportHandler.getUserVsReportOUMapping(loginId, reportId, domainName);
         JSONObject domainOUList = requestObject.has("domainOUList") ? requestObject.getJSONObject("domainOUList") : new JSONObject();
         if (!techOuListMap.isEmpty()) {
            if (domainDN == null) {
               domainDN = DomainUtil.getDomainData(domainName, "DEFAULT_NAMING_CONTEXT");
            }

            ArrayList<String> techOuList = new ArrayList<>(techOuListMap.values());
            domainOUList.put(domainDN, techOuList);
            requestObject.put("domainOUList", domainOUList);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in setReportOUMapping", (Throwable)var8);
      }
   }

   public static void fillDomainDetails(JSONObject requestObject, JSONObject domainDetails) {
      try {
         Long loginId = requestObject.optLong("ADMP_SESSION_LOGIN_ID");
         String domainName = null;
         if (requestObject.has("DOMAIN_NAME") && !requestObject.optString("DOMAIN_NAME", null).equals("")) {
            domainName = requestObject.optString("DOMAIN_NAME", null);
         }

         JSONArray domainList = requestObject.optJSONArray("domainList");
         if (domainList == null || domainList.length() == 0) {
            requestObject.put("domains", new String[0]);
            JSONObject domains = DomainHandler.getDomainsAndOUs(loginId, true, domainName);
            requestObject.put("dnDomainNameMap", domains.get("dnDomainNameMap"));
            requestObject.put("domainList", domains.get("domainList"));
         }

         JSONArray domainArray = requestObject.optJSONArray("domains");
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            domainName = DomainHandler.getDomainName(loginId);
         }

         JSONObject domainOUList = requestObject.optJSONObject("domainOUList");
         JSONObject dnDomainNameMap = requestObject.optJSONObject("dnDomainNameMap");
         getDomain(domainName, domainArray, domainOUList, dnDomainNameMap, domainDetails);
         requestObject.put("DOMAIN_NAME", domainDetails.optString("DOMAIN_NAME", ""));
         setReportOUMapping(requestObject, loginId, domainName);
         domainOUList = requestObject.optJSONObject("domainOUList");
         String domainDN = DomainUtil.getDomainData(requestObject.optString("DOMAIN_NAME", ""), "DEFAULT_NAMING_CONTEXT");
         if (domainOUList != null && domainOUList.getJSONArray(domainDN) != null) {
            domainDetails.put("OU_LIST", domainOUList.getJSONArray(domainDN));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in fillDomainDetails", (Throwable)var9);
      }
   }

   public static void getDomain(String domainName, JSONArray domainArray, JSONObject domainOUList, JSONObject dnDomainNameMap, JSONObject domainDetails) {
      JSONArray ouList = null;

      try {
         if (domainArray != null) {
            for (int i = 0; i < domainArray.length(); i++) {
               String domain = domainArray.getString(i);
               if (domainOUList != null && domainOUList.length() > 0) {
                  ouList = (JSONArray)domainOUList.get(domain);
               }

               domainName = (String)dnDomainNameMap.get(domain);
            }
         }

         if (domainName == null) {
            JSONObject configuredDomains = DomainHandler.getConfiguredDomains();
            Iterator keys = configuredDomains.keys();

            while (keys.hasNext()) {
               String distinguishedName = (String)keys.next();
               JSONObject singleDomainDetails = configuredDomains.optJSONObject(distinguishedName);
               if (singleDomainDetails != null) {
                  String defaultDomain = (String)singleDomainDetails.get("IS_DEFAULT_DOMAIN");
                  if (defaultDomain.equalsIgnoreCase("true")) {
                     domainName = singleDomainDetails.optString("DOMAIN_NAME");
                     break;
                  }
               }
            }
         }

         if (ouList == null) {
            ouList = new JSONArray();
         }

         domainDetails.put("OU_LIST", ouList);
         domainDetails.put("DOMAIN_NAME", domainName);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getDomain", (Throwable)var11);
      }
   }

   public static StringBuffer getAuditName(String reportId) {
      StringBuffer action = new StringBuffer();

      try {
         if (reportId.equals("101")) {
            action.append("'audit.action.reset_pwd'");
         } else if (reportId.equals("102")) {
            action.append("'audit.action.unlocked'");
         } else if (reportId.equals("103")) {
            action.append("'audit.action.self_update'");
         } else if (reportId.equals(String.valueOf(403))) {
            action.append("'AGENT_RESET_PASSWORD'");
         } else if (reportId.equals(String.valueOf(404))) {
            action.append("'AGENT_UNLOCK_ACCOUNT'");
         } else if (reportId.equals("118")) {
            action.append("'MFA_VERIFICATION_FAILURE'");
         } else if (reportId.equals("106")) {
            action.append(
               "'audit.action.security_ques','audit.action.verification_code','audit.action.authenticator_code','audit.action.ms_authenticator_code','audit.action.rsa_authentication','audit.action.radius_authentication','audit.action.mobile_app_auth.push','audit.action.mobile_app_auth.finger_print','audit.action.mobile_app_auth.qr_code','audit.action.mobile_app_auth.totp','audit.action.saml_idp_authentication','audit.action.ad_security_ques','audit.action.yk_authenticator_code','audit.action.zoho_one_authenticator_code','audit.action.backup_verification_code','audit.action.custom_totp_authenticator_code','audit.action.azure_nps_mfa', 'audit.action.fido_auth'"
            );
         } else if (reportId.equals("108")) {
            action.append("'audit.action.change_pwd'");
         } else if (reportId.equals("132")) {
            action.append("'END_POINT_MFA_USAGE'");
         } else if (reportId.equals("133")) {
            action.append("'MOBILE_MFA_USAGE'");
         } else if (reportId.equals("134")) {
            action.append("'BACKUP_CODE_USAGE'");
         } else if (reportId.equals("119")) {
            action.append("'PWD_ACC_EXP_NOTIFICATION'");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getAuditName", (Throwable)var3);
      }

      return action;
   }

   public static void checkAndSetSelectedObjectGUIDs(HttpServletRequest request, JSONObject requestObj) {
      try {
         ArrayList<String> rejectedUsers = request.getSession().getAttribute("REJECTED_USERS") != null
            ? (ArrayList)request.getSession().getAttribute("REJECTED_USERS")
            : new ArrayList<>();
         ArrayList<String> selectedUsers = request.getSession().getAttribute("SELECTED_USERS") != null
            ? (ArrayList)request.getSession().getAttribute("SELECTED_USERS")
            : new ArrayList<>();
         ArrayList<String> currentlySelected = new ArrayList<>();
         JSONArray selectedUsersArray = new JSONArray(requestObj.optString("SELECTED_USERS"));
         Long technicianLoginId = request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID") != null
            ? (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID")
            : null;
         Hashtable userHash = ADMPUserHandler.getUser(technicianLoginId);
         String technicianObjectGuid = !userHash.isEmpty()
            ? UserUtil.getUserObjectGUIDFromName((String)userHash.get("NAME"), (String)userHash.get("DOMAIN_NAME"))
            : "";
         if (!selectedUsersArray.isEmpty()) {
            for (int i = 0; i < selectedUsersArray.length(); i++) {
               String objectGuid = selectedUsersArray.getString(i);
               currentlySelected.add(objectGuid);
               if (!selectedUsers.contains(objectGuid) && !objectGuid.equalsIgnoreCase(technicianObjectGuid)) {
                  selectedUsers.add(objectGuid);
               }

               int index = rejectedUsers.indexOf(objectGuid);
               if (index != -1) {
                  rejectedUsers.remove(index);
               }
            }
         }

         JSONArray rejectedUsersArray = new JSONArray(requestObj.optString("REJECTED_USERS"));
         if (!rejectedUsersArray.isEmpty()) {
            for (int i = 0; i < rejectedUsersArray.length(); i++) {
               String objectGuidx = rejectedUsersArray.getString(i);
               if (!currentlySelected.contains(objectGuidx)) {
                  if (!rejectedUsers.contains(objectGuidx)) {
                     rejectedUsers.add(objectGuidx);
                  }

                  if (selectedUsers.contains(objectGuidx)) {
                     selectedUsers.remove(objectGuidx);
                  }
               }
            }
         }

         request.getSession().setAttribute("SELECTED_USERS", selectedUsers);
         request.getSession().setAttribute("REJECTED_USERS", rejectedUsers);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in checkAndSetSelectedObjectGUIDs", (Throwable)var12);
      }
   }

   public static void updateSelectedList(HttpServletRequest request, JSONObject responseObj) {
      updateSelectedList(request, responseObj, "RESULTLIST");
   }

   public static void updateSelectedList(HttpServletRequest request, JSONObject responseObj, String propertyName) {
      String paramName = "SAM_ACCOUNT_NAME";
      if (CommonUtil.isNonADDomain(responseObj.optString("DOMAIN_NAME", null))) {
         paramName = "NAME";
      }

      if (116 == Integer.parseInt(request.getParameter("REPORT_ID"))) {
         paramName = "UNIQUE_MAPPING_ID";
      }

      updateSelectedList(request, responseObj, propertyName, paramName);
   }

   public static void updateSelectedList(HttpServletRequest request, JSONObject responseObj, String propertyName, String paramName) {
      ArrayList<String> selectedUsersList = request.getSession().getAttribute("SELECTED_USERS") != null
         ? (ArrayList)request.getSession().getAttribute("SELECTED_USERS")
         : new ArrayList<>();
      ArrayList<String> rejectedUsersList = request.getSession().getAttribute("REJECTED_USERS") != null
         ? (ArrayList)request.getSession().getAttribute("REJECTED_USERS")
         : new ArrayList<>();

      try {
         Boolean isSelectAll = responseObj.optBoolean("SELECT_ALL", false);
         JSONArray resultData = responseObj.optJSONArray(propertyName);
         JSONArray tempData = new JSONArray();
         int length = resultData.length();

         for (int i = 0; i < length; i++) {
            JSONObject result = (JSONObject)resultData.get(i);
            result.put(
               "IS_SELECTED",
               isSelectAll && rejectedUsersList.indexOf(result.optString(paramName, "")) == -1
                  || selectedUsersList.indexOf(result.optString(paramName, "")) != -1
            );
            tempData.put(result);
         }

         responseObj.put(propertyName, tempData);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in updateSelectedList", (Throwable)var12);
      }
   }

   public static void setSearchCriteriaInColumnList(String searchString, JSONArray columnList) throws JSONException {
      try {
         if (searchString != null && searchString.length() > 0) {
            String[] splittedStr = searchString.split(Pattern.quote("||"));

            for (String param : splittedStr) {
               String[] arr = param.split("=", 2);

               for (int i = 0; i < columnList.length(); i++) {
                  JSONObject column = (JSONObject)columnList.get(i);
                  if (column.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase(arr[0]) || ("SEARCH_" + column.optString("ATTRIB_ID")).equalsIgnoreCase(arr[0])) {
                     column.put("SEARCH_STRING", URLDecoder.decode(arr[1]));
                  }
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in setSearchCriteriaInColumnList", (Throwable)var10);
      }
   }

   public static int getSelectedObjCount(HttpServletRequest request, JSONObject responseObj) {
      int selectedObjCount = 0;
      HttpSession session = request.getSession();

      try {
         int totalCount = session.getAttribute("TOTAL_COUNT") != null ? (Integer)session.getAttribute("TOTAL_COUNT") : responseObj.getInt("TOTALCOUNT");
         if (session.getAttribute("SELECT_ALL") != null && (Boolean)session.getAttribute("SELECT_ALL")) {
            selectedObjCount = totalCount - (session.getAttribute("REJECTED_USERS") != null ? ((ArrayList)session.getAttribute("REJECTED_USERS")).size() : 0);
         } else {
            selectedObjCount = session.getAttribute("SELECTED_USERS") != null ? ((ArrayList)session.getAttribute("SELECTED_USERS")).size() : 0;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getSelectedObjCount", (Throwable)var5);
      }

      return selectedObjCount;
   }

   public static Criteria getSearchCriteria(String tableName, String searchString) {
      Criteria searchCrit = null;
      String[] searchCriteriaValues = searchString.split(Pattern.quote("||"));

      for (String param : searchCriteriaValues) {
         String[] searchStringProp = param.split("=", 2);
         searchStringProp[1] = URLDecoder.decode(searchStringProp[1]);
         String searchColumn = searchStringProp[0];
         Criteria crit = new Criteria(Column.getColumn(tableName, searchColumn), "*" + QueryUtil.mickeyCriteriaEscape(searchStringProp[1]) + "*", 2, false);
         if (searchCrit != null) {
            searchCrit = searchCrit.and(crit);
         } else {
            searchCrit = crit;
         }
      }

      return searchCrit;
   }

   public static void parseExportSettings(HttpServletRequest request, Integer reportId, JSONObject exportSettings) throws Exception {
      String description = request.getParameter("EXS_DESCRIPTION");
      String serverHome = System.getProperty("user.dir");
      String directory = serverHome
         + File.separator
         + ".."
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "images"
         + File.separator
         + "logos";
      String logoPath = "images/logos/";
      File formFile = FileUtil.getFileFromRequest(request, "EXS_LOGO_PATH");
      if (formFile != null && formFile.getName() != null && formFile.getName().length() > 0) {
         if (!ClusterUtil.isFileUpdateAllowed()) {
            String message = I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed");
            throw new Exception(message);
         }

         String ext = "jpg";
         String fileName = formFile.getName();
         if (!fileName.equals("") && fileName.lastIndexOf(46) > 0) {
            ext = fileName.substring(fileName.lastIndexOf(46));
         }

         SimpleDateFormat sdf = new SimpleDateFormat("yyMMddHHmmss");
         fileName = sdf.format(new Date()) + ext;
         logger.log(Level.FINE, "Random generated fileName:" + fileName);
         FileUtil.storeFile(formFile, directory, fileName, FileUtil.WHITE_LISTED_FILE_PATHS.EXPORT_REPORT);
         logoPath = logoPath + fileName;
         exportSettings.put("EXS_LOGO_PATH", logoPath);
      }

      String logoInAllHeader = request.getParameter("EXS_LOGO_IN_ALL_HEADER");
      logoInAllHeader = "on".equalsIgnoreCase(logoInAllHeader) ? "true" : "false";
      logger.log(Level.FINE, "Include logo in all pages:" + logoInAllHeader);
      exportSettings.put("REPORT_ID", reportId);
      exportSettings.put("EXS_DESCRIPTION", description);
      exportSettings.put("EXS_LOGO_IN_ALL_HEADER", logoInAllHeader);
   }

   public static List getReportList(Long... subCategoryList) {
      List reportList = new ArrayList();

      try {
         Criteria reportCriteria = new Criteria(Column.getColumn("ADSMReports", "SUB_CATEGORY_ID"), subCategoryList, 8);
         DataObject reportsObj = DBUtil.getPersistence().get("ADSMReports", reportCriteria);
         Iterator adsmreports = reportsObj.getRows("ADSMReports");

         while (adsmreports.hasNext()) {
            Row row = (Row)adsmreports.next();
            Object reportId = row.get("REPORT_ID");
            reportList.add(reportId);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::getReportList::" + var7.getMessage(), (Throwable)var7);
      }

      return reportList;
   }

   public static Criteria getFilterCriteria(JSONArray filterArray, JSONObject reportData) {
      Criteria filterCriteria = null;

      try {
         String attributeTableName = "ADSMAttributeDetails";
         int reportId = reportData.optInt("REPORT_ID");
         ArrayList<String> mfaTrustExcludeOption = new ArrayList<>(Arrays.asList(ReportHandler.MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS));
         String domainComputerTableName = DomainUtil.getDomainComputerTableName(reportData.optString("DOMAIN_NAME"));
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMAttributeDetails"));
         selectQuery.addJoin(
            new Join(Table.getTable("ADSMAttributeDetails"), Table.getTable("ADSMViewReports"), new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2)
         );
         selectQuery.setCriteria(
            new Criteria(Column.getColumn("ADSMAttributeDetails", "IS_FILTER_COLUMN"), "true", 0)
               .and(new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0))
         );
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         DataObject dataObject = DBUtil.getPersistence().get(selectQuery);
         JSONObject attributeIdsVsTableName = DBUtil.getKeyVsValueObjectFromDB("ADSMAttributeDetails", "ATTRIB_ID", "TABLE_NAME", (Criteria)null, dataObject);

         for (int i = 0; i < filterArray.length(); i++) {
            JSONObject filter = filterArray.getJSONObject(i);
            String columnName = filter.optString("COLUMN_NAME");
            String columnId = filter.optString("COLUMN_ID");
            String filterValue = filter.optString("FILTER_VALUE");
            filterValue = !mfaTrustExcludeOption.contains(filterValue) ? filterValue : "";
            int queryConstant = filter.optInt("QUERY_CONSTANT");
            if (10 == queryConstant || 11 == queryConstant || 2 == queryConstant || 3 == queryConstant || 12 == queryConstant || 13 == queryConstant) {
               filterValue = QueryUtil.criteriaEscape(filterValue);
            }

            int columnType = filter.optInt("COLUMN_TYPE");
            String attribTableName = attributeIdsVsTableName.optString(columnId);
            byte fromTime = -1;
            switch (attribTableName.hashCode()) {
               case -1193893590:
                  if (attribTableName.equals("%domainName%_Computers")) {
                     fromTime = 0;
                  }
               default:
                  switch (fromTime) {
                     case 0:
                        attribTableName = domainComputerTableName;
                        break;
                     default:
                        attribTableName = attribTableName;
                  }

                  Criteria columnCriteria = null;
                  switch (columnType) {
                     case 3:
                        Long fromTimex = AuditTimeUtil.convertUTCToLocal(String.valueOf(filter.optLong("START_DATE")));
                        Long toTime = AuditTimeUtil.convertUTCToLocal(String.valueOf(filter.optLong("END_DATE")));
                        if (queryConstant == 0 || queryConstant == 14) {
                           columnCriteria = new Criteria(new Column(attribTableName, columnName), new Long[]{fromTimex, toTime}, 14);
                        } else if (queryConstant == 1 || queryConstant == 15) {
                           columnCriteria = new Criteria(new Column(attribTableName, columnName), new Long[]{fromTimex, toTime}, 15);
                        } else if (queryConstant == 5 || queryConstant == 7) {
                           columnCriteria = new Criteria(new Column(attribTableName, columnName), fromTimex, queryConstant);
                        }
                        break;
                     default:
                        columnCriteria = reportId == 137 && "adssp.mfa.module.machine.mfa".equalsIgnoreCase(filterValue)
                           ? getMachineMFATrustCriteria(attribTableName, columnName, queryConstant)
                           : new Criteria(Column.getColumn(attribTableName, columnName), filterValue, queryConstant);
                  }

                  filterCriteria = i != 0
                     ? (filter.optInt("FILTER_CONDITION") == 0 ? filterCriteria.and(columnCriteria) : filterCriteria.or(columnCriteria))
                     : columnCriteria;
            }
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, " Exception in getFilterCriteria method ", (Throwable)var21);
      }

      return filterCriteria;
   }

   public static Criteria getMachineMFATrustCriteria(String tableName, String columnName, int queryConstant) {
      Criteria machineMFATrustEqualCriteria = null;

      for (int i = 0; i < ReportHandler.MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS.length; i++) {
         if (i == 0) {
            machineMFATrustEqualCriteria = new Criteria(
               Column.getColumn(tableName, columnName), ReportHandler.MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS[i], queryConstant
            );
         } else {
            machineMFATrustEqualCriteria = queryConstant == 0
               ? machineMFATrustEqualCriteria.or(
                  new Criteria(Column.getColumn(tableName, columnName), ReportHandler.MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS[i], queryConstant)
               )
               : machineMFATrustEqualCriteria.and(
                  new Criteria(Column.getColumn(tableName, columnName), ReportHandler.MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS[i], queryConstant)
               );
         }
      }

      return machineMFATrustEqualCriteria;
   }

   public static String getSearchStringColumnValue(String searchString, String searchColumnName) {
      String[] searchObjectArray = searchString.split(Pattern.quote("||"));

      for (String param : searchObjectArray) {
         String[] searchObject = param.split("=", 2);
         if (searchObject[0].equalsIgnoreCase(searchColumnName)) {
            return searchObject[1];
         }
      }

      return "";
   }

   public static JSONArray getReportsColumnListDetails(Integer reportId, JSONObject reportData) {
      JSONArray reportColumnDetails = new JSONArray();

      try {
         ArrayList viewColumnsArray = ReportAttributeHandler.getInstance().getViewColumn(reportId, null, reportData.optString("DOMAIN_NAME"), false);

         for (int i = 0; i < viewColumnsArray.size(); i++) {
            JSONObject columnObject = new JSONObject((Properties)viewColumnsArray.get(i));
            reportColumnDetails.put(columnObject);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception in getReportsColumnListDetails method. ", (Throwable)var6);
      }

      return reportColumnDetails;
   }

   public static List<String> getLookUpTableNames(JSONObject properties) {
      List<String> tableNameList = new ArrayList<>();

      try {
         String tableName = properties.getString("TABLE_NAME");
         Long fromTime = properties.getLong("FROM_TIME");
         Long toTime = properties.getLong("TO_TIME");
         JSONArray columns = properties.getJSONArray("COLUMNS");
         DataObject dObj = DBUtil.getPersistence().get(metaDataQuery(fromTime, toTime, tableName));
         if (!dObj.isEmpty()) {
            Iterator Itr = dObj.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               Criteria primaryCriteria = null;

               for (int i = 0; i < columns.length(); i++) {
                  JSONObject currentColumn = columns.getJSONObject(i);
                  String columnName = currentColumn.getString("COLUMN_NAME");
                  Object columnValue = currentColumn.get("COLUMN_VALUE");
                  int comparator = currentColumn.getInt("COMPARATOR");
                  if (primaryCriteria == null) {
                     primaryCriteria = new Criteria(new Column(lookUpTableName, columnName), columnValue, comparator);
                  } else {
                     primaryCriteria = primaryCriteria.and(new Criteria(new Column(lookUpTableName, columnName), columnValue, comparator));
                  }
               }

               DataObject dataObject = DBUtil.getPersistence().get(lookUpTableName, primaryCriteria);
               if (!dataObject.isEmpty()) {
                  tableNameList.add(lookUpTableName);
               }
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in getLookUpTableNames: " + var16);
      }

      return tableNameList;
   }

   public static List<String> getAllLookUpTableNames(String tableName) {
      List<String> allLookupTables = new ArrayList<>();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPMETATABLE"));
         sq.setCriteria(new Criteria(new Column("SSPMETATABLE", "TABLE_NAME"), tableName, 0));
         sq.addSelectColumn(new Column("SSPMETATABLE", "LOOKUP_TABLENAME"));
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMETATABLE");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               allLookupTables.add((String)r.get("LOOKUP_TABLENAME"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getAllLookUpTableNames: " + var6);
      }

      return allLookupTables;
   }

   public static boolean isIDVFailureReportDataAvailable(List<String> allIDVFTableNames) {
      logger.log(Level.INFO, " SSPAudit count check starts...");
      String[] identityVerificationFailuresArray = "'audit.action.security_ques','audit.action.verification_code','audit.action.authenticator_code','audit.action.ms_authenticator_code','audit.action.rsa_authentication','audit.action.radius_authentication','audit.action.mobile_app_auth.push','audit.action.mobile_app_auth.finger_print','audit.action.mobile_app_auth.qr_code','audit.action.mobile_app_auth.totp','audit.action.saml_idp_authentication','audit.action.ad_security_ques','audit.action.yk_authenticator_code','audit.action.zoho_one_authenticator_code','audit.action.backup_verification_code','audit.action.custom_totp_authenticator_code','audit.action.azure_nps_mfa', 'audit.action.fido_auth'"
         .replaceAll("'", "")
         .split(",");

      try {
         for (String tableName : allIDVFTableNames) {
            if (isAuditTableExist(tableName)) {
               logger.log(Level.INFO, "Checking IDV Count in Table Name : " + tableName);
               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
               selectQuery.setCriteria(new Criteria(Column.getColumn(tableName, "TYPE"), identityVerificationFailuresArray, 8));
               int count = DBUtil.getCount(selectQuery);
               if (count > 0) {
                  logger.log(Level.INFO, "Current processed Table count is : " + count);
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isIDVFailureReportDataAvailable method", (Throwable)var6);
      }

      return false;
   }

   public static Hashtable getListFromCSV(File file, String encoding) {
      return getListFromCSV(file, encoding, false, 0);
   }

   public static Hashtable getListFromCSV(File file, String encoding, boolean isSingleValued, int limit) {
      new Vector();
      Hashtable hashTab = new Hashtable();
      ArrayList<Vector> list = new ArrayList<>();
      ArrayList singleValuedList = new ArrayList();

      try {
         Boolean header = true;
         InputStream inputStream = new FileInputStream(file);
         BOMInputStream bOMInputStream = new BOMInputStream(inputStream);
         BufferedReader reader = new BufferedReader(new InputStreamReader(bOMInputStream, encoding));
         CSVReader csvReader = new CSVReader(reader);

         try {
            if (header) {
               Vector headerVector = csvReader.getAllFieldsInLine();
               if (isSingleValued && headerVector.size() != 1) {
                  hashTab.put("HeaderVector", null);
               }

               hashTab.put("HeaderVector", headerVector);
            }
         } catch (Exception var14) {
            logger.log(Level.SEVERE, "::Exception message::getListFromCSV::" + var14.getMessage(), (Throwable)var14);
            csvReader.close();
         }

         try {
            while (true) {
               Vector valuesVector = csvReader.getAllFieldsInLine();
               if (!valuesVector.isEmpty() && valuesVector.size() != 0) {
                  if (isSingleValued) {
                     if (valuesVector.size() > 1) {
                        singleValuedList = null;
                        break;
                     }

                     if (limit <= 0) {
                        break;
                     }

                     singleValuedList.add(valuesVector.get(0));
                     limit--;
                  } else {
                     list.add(valuesVector);
                  }
               }
            }
         } catch (EOFException var15) {
            csvReader.close();
            logger.log(Level.SEVERE, "Reached the End of File");
         } catch (Exception var16) {
            csvReader.close();
            logger.log(Level.SEVERE, "::Exception message::getListFromCSV::" + var16.getMessage(), (Throwable)var16);
         }

         if (isSingleValued) {
            hashTab.put("CsvList", singleValuedList);
         } else {
            hashTab.put("CsvList", list);
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "::Exception message::getListFromCSV::" + var17.getMessage(), (Throwable)var17);
      }

      return hashTab;
   }

   public static DataObject getReportCategories() {
      DataObject dataObj = null;

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADSMReportCategory"));
         query.addSelectColumn(new Column("ADSMReportCategory", "REPORT_CATEGORY_ID"));
         query.addSelectColumn(new Column("ADSMReportCategory", "REPORT_CATEGORY_NAME"));
         SortColumn sortColumn = new SortColumn(new Column("ADSMReportCategory", "PRIORITY"), true);
         query.addSortColumn(sortColumn);
         dataObj = CommonUtil.getPersistence().get(query);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the getReportCategories::" + var3.getMessage(), (Throwable)var3);
      }

      return dataObj;
   }

   public static DataObject getReports(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      ArrayList actionIds = (ArrayList)aaaDetails.get("ACTION_IDS_OF_USER");
      Long[] ids = actionIds.toArray(new Long[0]);
      return getReports(ids);
   }

   public static DataObject getReports(Long[] actionIds) {
      DataObject dataObj = null;

      try {
         SelectQuery query = new SelectQueryImpl(new Table("ADSMReports"));
         Column id = new Column("ADSMReports", "REPORT_ID");
         Column name = new Column("ADSMReports", "REPORT_NAME");
         Column categoryId = new Column("ADSMReports", "SUB_CATEGORY_ID");
         Column description = new Column("ADSMReports", "DESCRIPTION");
         Column priority = new Column("ADSMReports", "PRIORITY");
         Column url = new Column("ADSMReports", "URL");
         ArrayList list = new ArrayList();
         list.add(id);
         list.add(name);
         list.add(categoryId);
         list.add(description);
         list.add(priority);
         list.add(url);
         query.addSelectColumns(list);
         Column col = new Column("ADSMReports", "PRIORITY");
         SortColumn sort = new SortColumn(col, true);
         query.addSortColumn(sort);
         query.setCriteria(CommonUtil.getActionCriteria("ADSMReports", actionIds));
         ArrayList purchasedReports = LicenseUtil.getPurchasedComponentReports();
         if (purchasedReports != null && !purchasedReports.isEmpty()) {
            query.setCriteria(
               query.getCriteria()
                  .and(new Criteria(Column.getColumn("ADSMReports", "REPORT_ID"), purchasedReports.toArray(new Integer[purchasedReports.size()]), 8))
            );
         }

         dataObj = CommonUtil.getPersistence().get(query);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, ":: Exception in the getReports::" + var13.getMessage(), (Throwable)var13);
      }

      return dataObj;
   }

   public static DataObject getReports(Long categoryId) {
      DataObject obj = null;

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMReports"));
         Criteria crit = new Criteria(Column.getColumn("ADSMReports", "SUB_CATEGORY_ID"), categoryId, 0);
         Column column = Column.getColumn("ADSMReports", "PRIORITY");
         SortColumn sort = new SortColumn(column, true);
         query.addSortColumn(sort);
         query.addSelectColumn(Column.getColumn("ADSMReports", "*"));
         query.setCriteria(crit);
         ArrayList purchasedReports = LicenseUtil.getPurchasedComponentReports();
         if (purchasedReports != null && !purchasedReports.isEmpty()) {
            query.setCriteria(
               query.getCriteria()
                  .and(new Criteria(Column.getColumn("ADSMReports", "REPORT_ID"), purchasedReports.toArray(new Integer[purchasedReports.size()]), 8))
            );
         }

         obj = CommonUtil.getPersistence().get(query);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in the getReports::" + var7.getMessage(), (Throwable)var7);
      }

      return obj;
   }

   public static String getSSPAccessMode(HttpServletRequest request) {
      HttpSession session = request.getSession();
      DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
      if (MobileUtil.isNativeApp(request)) {
         return MobileUtil.getMobileProvider(request);
      } else if (MobileUtil.isMobile(request)) {
         return "MApp";
      } else if (bean != null) {
         String isGina = (String)bean.get("isGina");
         Boolean isMac = request.getHeader("User-Agent").toLowerCase().indexOf("macintosh") != -1;
         return isGina != null && isGina.equalsIgnoreCase("yes") ? (isMac ? "MAC" : "GINA") : "WebPage";
      } else {
         return "WebPage";
      }
   }
}
