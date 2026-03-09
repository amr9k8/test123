package com.manageengine.adssp.server.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.iam.xss.XSSUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.adventnet.start.StartupUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.manageengine.ads.fw.common.security.ProcessBuilderWrapper;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.agent.AgentTaskExecutor;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.layout.PhotoUploadHandler;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class CommonUtil {
   private static Logger logger = Logger.getLogger(CommonUtil.class.getName());
   public static final String SUCCESS_RESPONSE = "sSTATUS";
   public static final String FAILURE_RESPONSE = "eSTATUS";
   public static final String[] SUPPORTED_CHARSETS = new String[]{
      "Big5", "EUC-JP", "EUC-KR", "GB2312", "ISO-2022-JP", "ISO-8859-1", "KOI8-R", "Shift_JIS", "US-ASCII", "UTF-8", "WINDOWS-1251", "X-WINDOWS-ISO2022JP"
   };
   public static final String UNIQUE_ID = "UNIQUE_ID";
   private static String sameSiteValue = null;
   public static final String SAME_SITE_NONE = "None";
   public static final String SAME_SITE_STRICT = "Strict";
   public static final String SAME_SITE_LAX = "Lax";
   public static final String CMDPROMPT = "cmd.exe";
   public static final String CMD_OPTION_EXECUTE_AND_TERMINATE = "/c";
   private static final ArrayList<String> SAMESITE_OPTIONS = new ArrayList<>(Arrays.asList("None".toUpperCase(), "Strict".toUpperCase(), "Lax".toUpperCase()));
   public static final String ADSCSRF = "adscsrf";
   public static final String ZCSRF_TMP = "_zcsr_tmp";
   private static String isDemo = null;
   private static JSONObject countiesDetails = null;
   private static JSONObject statesDetails = null;
   private static final Long FILETIME_EPOCH_DIFF = 11644473600000L;
   private static final Long FILETIME_ONE_MILLISECOND = 10000L;

   public static Logger getDefaultLogger() {
      return Logger.getLogger("SSPLogger");
   }

   @Deprecated
   public static Persistence getPersistence(boolean... flags) {
      return DBUtil.getPersistence(flags);
   }

   @Deprecated
   public static ReadOnlyPersistence getCachedPersistence() {
      return DBUtil.getCachedPersistence();
   }

   @Deprecated
   public static Persistence getPersistenceLite() {
      return DBUtil.getPersistenceLite();
   }

   public static Object convertToType(String value, int type) {
      if (type == 4 || type == -6) {
         return Integer.parseInt(value);
      } else if (type == -5) {
         return Long.parseLong(value);
      } else {
         return type == 16 ? Boolean.parseBoolean(value) : value;
      }
   }

   public static String getCookieValue(HttpServletRequest request, String cookieName) {
      Cookie[] cookie = request.getCookies();
      String value = new String();
      if (cookie != null) {
         for (int i = 0; i < cookie.length; i++) {
            String param = cookie[i].getName();
            if (param.equalsIgnoreCase(cookieName)) {
               value = cookie[i].getValue();
            }
         }
      }

      return value;
   }

   public static String executeCommand(String command) throws Exception {
      List<String> cmd = new ArrayList<>(Arrays.asList("/c", command));
      Process process = null;

      String var6;
      try {
         process = ProcessBuilderWrapper.executeCommand("cmd.exe", cmd, null, null, true, null);

         try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String result = reader.lines().collect(Collectors.joining("\n"));
            process.waitFor();
            var6 = result;
         }
      } finally {
         if (process != null) {
            process.destroy();
         }
      }

      return var6;
   }

   public static String getCurrentDateTime() {
      SimpleDateFormat dateFormat = new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss");
      dateFormat.setTimeZone(TimeZone.getDefault());
      return dateFormat.format(new Date());
   }

   public static String getLocalizedString(String value) {
      StringBuilder fmtString = new StringBuilder();
      if (!StringUtil.isEmpty(value)) {
         try {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            StringTokenizer st = new StringTokenizer(value, " ");

            while (st.hasMoreTokens()) {
               fmtString.append(rb.getString(st.nextToken()));
               fmtString.append(" ");
            }
         } catch (Exception var4) {
            logger.log(Level.SEVERE, "Exception at getLocalizedString - " + var4.getMessage(), (Throwable)var4);
         }
      }

      return fmtString.toString();
   }

   public static void parseRequest(HttpServletRequest request, JSONObject requestObject) {
      try {
         Enumeration<String> requestParameterNames = request.getParameterNames();

         while (requestParameterNames.hasMoreElements()) {
            String requestParamName = requestParameterNames.nextElement();
            if (requestParamName.equalsIgnoreCase("ONE_AUTH_UNIQUE_TOKEN")) {
               try {
                  String oneAuthUniqueToken = MobileOneAuthHandler.validateAndGetOneAuthToken(request);
                  requestObject.put("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
               } catch (Exception var5) {
                  logger.log(Level.INFO, "Exception occurred :: " + var5.getMessage(), (Throwable)var5);
               }
            } else if (requestParamName.equalsIgnoreCase("DEVICE_ID")) {
               String deviceID = MobileUtil.getDeviceID(request);
               requestObject.put(requestParamName, deviceID);
            } else {
               requestObject.put(requestParamName, request.getParameter(requestParamName));
            }
         }

         setSessionInfo(request, requestObject);
         setCookieInfo(request, requestObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception at parseRequest - " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void setSessionInfo(HttpServletRequest request, JSONObject requestObject) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (loginId != null) {
            requestObject.put("ADMP_SESSION_LOGIN_ID", loginId);
         } else {
            requestObject.remove("ADMP_SESSION_LOGIN_ID");
         }

         if (session != null) {
            requestObject.put("SESSION", session);
         }

         requestObject.put("CONTEXT_PATH", request.getContextPath());
         Locale locale = ResourceBundleMgr.getInstance().getBundle(request).getLocale();
         requestObject.put("LOCALE", locale);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception at setSessionInfo - " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void setCookieInfo(HttpServletRequest request, JSONObject requestObject) {
      try {
         Cookie[] cookies = request.getCookies();
         JSONObject cookieData = new JSONObject();
         if (cookies != null) {
            for (Cookie cookie : cookies) {
               cookieData.put(cookie.getName(), cookie.getValue());
            }

            requestObject.put("COOKIES", cookieData);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception at setCookieInfo - " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static JSONObject getHostDetails(String input) throws Exception {
      String host = input;
      String ip = input;
      JSONObject result = new JSONObject();

      try {
         InetAddress addr = InetAddress.getByName(input);
         if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
            host = addr.getCanonicalHostName();
            ip = addr.getHostAddress();
         } else {
            host = InetAddress.getLocalHost().getCanonicalHostName();
            ip = "127.0.0.1";
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception at getHostDetails - " + var8.getMessage(), (Throwable)var8);
      } finally {
         result.put("ip", ip);
         result.put("host", host);
      }

      return result;
   }

   public static JSONObject getHostDetails(JSONObject requestObject, String input) throws Exception {
      String host = input;
      String ip = input;
      JSONObject result = new JSONObject();
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (session != null) {
         String hostName = (String)session.getAttribute("HOST_NAME");
         String ipAddress = (String)session.getAttribute("IP_ADDRESS");
         if (hostName != null && !hostName.equals("") && ipAddress != null && !ipAddress.equals("")) {
            result.put("ip", ipAddress);
            result.put("host", hostName);
            return result;
         }
      }

      try {
         InetAddress addr = InetAddress.getByName(input);
         if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
            host = addr.getCanonicalHostName();
            ip = addr.getHostAddress();
         } else {
            addr = InetAddress.getLocalHost();
            host = addr.getCanonicalHostName();
            ip = "127.0.0.1";
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception at getHostDetails - " + var11.getMessage(), (Throwable)var11);
      } finally {
         result.put("ip", ip);
         result.put("host", host);
         session.setAttribute("HOST_NAME", host);
         session.setAttribute("IP_ADDRESS", ip);
      }

      return result;
   }

   public static Long getPolicyId(String domainName, String logonName) throws Exception {
      Long policyId = null;
      JSONObject policyObj = PolicyHandler.checkPermission(domainName, logonName);
      if (policyObj != null && policyObj.has("status") && policyObj.getBoolean("status")) {
         policyId = policyObj.getLong("policyId");
      } else if (policyObj != null && policyObj.has("eSTATUS")) {
         throw new ADSSPException(policyObj.optString("eSTATUS", null));
      }

      return policyId;
   }

   public static String getDomainName(Long policyId) {
      String domainName = new String();

      try {
         domainName = new JSONObject(APCUtil.getDomainName(policyId)).optString("DOMAIN_NAME", null);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at getDomainName - " + var3.getMessage(), (Throwable)var3);
      }

      return domainName;
   }

   public static List getLoggingProperties(String propertyKey) {
      List loggers = new ArrayList();
      Properties configFile = StartupUtil.getProperties(System.getProperty("java.util.logging.config.file"));

      for (Object props : configFile.keySet()) {
         if (props.toString().endsWith(propertyKey)) {
            String value = (String)configFile.get(props);
            loggers.add(removeUnderScore(value.toLowerCase()));
         }
      }

      return loggers;
   }

   public static String removeUnderScore(String string) {
      return string.endsWith("_") ? string.substring(0, string.length() - 1) : string;
   }

   public static void setResponseText(HttpServletRequest request, HttpServletResponse response, JSONObject responseObj) {
      try {
         if (MobileUtil.isMobileForward(request)) {
            MobileUtil.doMobileForward(request, response, responseObj);
         } else {
            com.manageengine.ads.fw.util.CommonUtil.setResponseText(response, responseObj.toString());
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at setResponseText - " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void setResponsePlainText(HttpServletRequest request, HttpServletResponse response, JSONObject responseObj) {
      try {
         if (MobileUtil.isMobileForward(request)) {
            MobileUtil.doMobileForward(request, response, responseObj);
         } else {
            com.manageengine.ads.fw.util.CommonUtil.setResponseText(response, "text/plain", responseObj.toString());
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at setResponsePlainText - " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void setResponseJSON(HttpServletRequest request, HttpServletResponse response, JSONObject responseObj) {
      try {
         if (MobileUtil.isMobileForward(request)) {
            MobileUtil.doMobileForward(request, response, responseObj);
         } else {
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at setResponseJSON - " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static boolean listContainsString(List listToBeChecked, String stringToBeChecked) {
      for (Object value : listToBeChecked) {
         if (value.toString().equalsIgnoreCase(stringToBeChecked)) {
            return true;
         }
      }

      return false;
   }

   public static void markHttpOnly(HttpServletResponse response, String cookieName) {
      if (!"false".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("ENABLE_HTTPONLY"))) {
         Collection<String> head = response.getHeaders("Set-Cookie");
         Object[] headers = head.toArray();

         for (int i = 0; i < headers.length; i++) {
            String cookieObject = String.valueOf(headers[i]);
            if (cookieObject.contains(cookieName)) {
               response.addHeader("Set-Cookie", cookieObject + "; HttpOnly; SameSite = Strict");
            }
         }
      }
   }

   public static void closeResources(Object... resources) {
      for (Object resource : resources) {
         try {
            if (resource != null && resource instanceof AutoCloseable) {
               ((AutoCloseable)resource).close();
            }
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Exception at closeResources - " + var6.getMessage(), (Throwable)var6);
         }
      }
   }

   public static void getRangeforNavData(JSONObject navigationDetails, int totalRecords) {
      try {
         int recPerPage = navigationDetails.getInt("RECORDS_PER_PAGE");
         int pageNav = navigationDetails.getInt("PAGE_NAVIGATION");
         int maxPageNav = totalRecords / recPerPage;
         if (pageNav == -1 || pageNav > maxPageNav) {
            pageNav = totalRecords % recPerPage == 0 ? maxPageNav : maxPageNav + 1;
         }

         int startCount = 1 + recPerPage * pageNav - recPerPage;
         if (pageNav <= 0) {
            pageNav = 1;
            startCount = 0;
         }

         navigationDetails.put("START_COUNT", startCount);
         navigationDetails.put("PAGE_NAVIGATION", pageNav);
         navigationDetails.put("TOTAL_COUNT", totalRecords);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception at getRangeforNavData - " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void setEndCntForNavData(JSONObject navigationDetails, int endCount) {
      try {
         int recPerPage = navigationDetails.getInt("RECORDS_PER_PAGE");
         int pageNav = navigationDetails.getInt("PAGE_NAVIGATION");
         navigationDetails.put("END_COUNT", recPerPage * pageNav - recPerPage + endCount);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at setEndCntForNavData - " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static String[] getArrayFromJSONArray(JSONArray jsonArray) {
      if (jsonArray == null) {
         jsonArray = new JSONArray();
      }

      String[] stringArray = new String[jsonArray.length()];

      try {
         for (int i = 0; i < jsonArray.length(); i++) {
            stringArray[i] = jsonArray.optString(i);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at getArrayFromJSONArray - " + var3.getMessage(), (Throwable)var3);
      }

      return stringArray;
   }

   public static ArrayList jsonArrayToArrayList(JSONArray jsonArray) {
      ArrayList list = new ArrayList();

      try {
         if (jsonArray != null) {
            for (int i = 0; i < jsonArray.length(); i++) {
               list.add(jsonArray.get(i));
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at jsonArrayToArrayList - " + var3.getMessage(), (Throwable)var3);
      }

      return list;
   }

   public static LinkedHashSet jsonArrayToLinkedHashSet(JSONArray jsonArray) {
      LinkedHashSet list = new LinkedHashSet();

      try {
         if (jsonArray != null) {
            for (int i = 0; i < jsonArray.length(); i++) {
               if (jsonArray.get(i) instanceof Integer) {
                  list.add(new Long(((Integer)jsonArray.get(i)).intValue()));
               } else {
                  list.add(jsonArray.get(i));
               }
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at jsonArrayToArrayList - " + var3.getMessage(), (Throwable)var3);
      }

      return list;
   }

   public static ArrayList<Long> jsonArrayToArrayListLong(JSONArray jsonArray) {
      ArrayList<Long> list = new ArrayList<>();

      try {
         if (jsonArray != null) {
            for (int i = 0; i < jsonArray.length(); i++) {
               list.add(jsonArray.getLong(i));
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception at jsonArrayToArrayListLong - " + var3.getMessage(), (Throwable)var3);
      }

      return list;
   }

   public static boolean replicateConfiguration(ArrayList configTables, String configIdCol, Long oldConfigId, Long newConfigId) {
      boolean status = false;
      String tempCritCol = configIdCol;

      for (int i = 0; i < configTables.size(); i++) {
         if (configTables.get(i).equals("SSPPolicies") || configTables.get(i).equals("SSPPolicyDetails")) {
            configIdCol = "POLICYCONFIG_ID";
         }

         ArrayList polRowVal = fetchConfigRecordValues((String)configTables.get(i), oldConfigId, configIdCol);
         status = createConfigRecord(polRowVal, (String)configTables.get(i), newConfigId, configIdCol);
         configIdCol = tempCritCol;
      }

      return status;
   }

   public static ArrayList fetchConfigRecordValues(String configTableName, Long configId, String configIdCol) {
      ArrayList al = new ArrayList();

      try {
         DataObject obj;
         if (configTableName.equals("PolicyNotificationsProps")) {
            SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyNotifications"));
            sq.addJoin(new Join("PolicyNotifications", "PolicyNotificationsProps", new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2));
            Criteria cr = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), configId, 0);
            sq.setCriteria(cr);
            sq.addSelectColumn(Column.getColumn("PolicyNotificationsProps", "*"));
            obj = DataAccess.get(sq);
         } else {
            Criteria cr = new Criteria(Column.getColumn(configTableName, configIdCol), configId, 0);
            obj = getPersistence().get(configTableName, cr);
         }

         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(configTableName);

            while (it.hasNext()) {
               Properties prop = new Properties();
               Row row = (Row)it.next();
               if (row != null) {
                  List columnList = row.getColumns();

                  for (int j = 0; j < columnList.size(); j++) {
                     String column = (String)columnList.get(j);
                     String value = String.valueOf(row.get(column));
                     if (row.get(column) != null) {
                        String columnType = row.getColumnType(column);
                        Object columnValue = MetaDataUtil.convert(value, columnType);
                        prop.put(column, columnValue);
                     }
                  }

                  al.add(prop);
               }
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception at fetchConfigRecordValues - " + var15.getMessage(), (Throwable)var15);
      }

      return al;
   }

   public static boolean createConfigRecord(ArrayList configValues, String configTableName, Long newConfigId, String configIdCol) {
      boolean status = true;

      try {
         DataObject dataObject = getPersistence().constructDataObject();

         for (int i = 0; i < configValues.size(); i++) {
            Row r = new Row(configTableName);
            Properties props = (Properties)configValues.get(i);
            Enumeration e = props.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               if ((!key.equals("CONDITION_ID") || !configTableName.equals("SSPPolicyLDAPCriteria"))
                  && (!key.equals("QUESTION_ID") && !key.equals("QUESTION_TYPE") || !configTableName.equals("SSPSecretQues"))
                  && (!key.equals("INSTANCE_ID") || !configTableName.equals("TASK_INPUT"))
                  && (!key.equals("UNIQUE_ID") || !configTableName.equals("PolicyNotifications") && !configTableName.equals("SSPRADIUSMFAResponseAttributes"))) {
                  if (key.equals("MAIL_ATT_PATH") && configTableName.equals("PolicyNotifications")) {
                     String sourceFolderPath = (String)props.get(key);
                     if (!StringUtil.isEmpty(sourceFolderPath)) {
                        String destFolderName = Long.toString(System.currentTimeMillis());
                        Thread.sleep(1L);
                        String destFolderPath = "mail_attachments\\\\notification\\\\" + destFolderName;
                        r.set(key, destFolderPath);
                        FileUtil.moveSourceToDestDirectory(sourceFolderPath, destFolderPath, FileUtil.WHITE_LISTED_FILE_PATHS.MAIL_ATTACHMENTS, false);
                     } else {
                        r.set(key, props.get(key));
                     }
                  } else if (key.equals("UNIQUE_ID") && configTableName.equals("PolicyNotificationsProps")) {
                     int nId = (Integer)AdvancedPolicyHandler.NOTIFICATION_PROPS.opt((String)props.get("PROP_NAME"));
                     Criteria cr = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), newConfigId, 0);
                     cr = cr.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), nId, 0));
                     DataObject dO = getPersistence().get("PolicyNotifications", cr);
                     if (!dO.isEmpty()) {
                        Row ro = dO.getFirstRow("PolicyNotifications");
                        r.set(key, ro.get(key));
                     }
                  } else if (key.equals(configIdCol)) {
                     r.set(key, newConfigId);
                  } else {
                     r.set(key, props.get(key));
                  }
               }
            }

            if (configTableName.equals("SSPSecretQues")) {
               r.set("POLICY_ID", newConfigId);
            }

            dataObject.addRow(r);
         }

         getPersistence().add(dataObject);
      } catch (Exception var15) {
         status = false;
         logger.log(Level.SEVERE, "Exception at createConfigRecord - " + var15.getMessage(), (Throwable)var15);
      }

      return status;
   }

   public static HashMap getAgentVersionDetails() {
      return AgentTaskExecutor.getAgentVersion();
   }

   public static boolean isDevelopmentMode() {
      return Boolean.valueOf(ADSSPPersUtil.getSyMParameter("DEVELOPMENT_MODE"));
   }

   public static Long getFileTimeFromSystemTime(String systemTime) {
      try {
         return getFileTimeFromSystemTime(Long.parseLong(systemTime));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception at getFileTimeFromSystemTime - " + var2.getMessage(), (Throwable)var2);
         return 0L;
      }
   }

   public static Long getFileTimeFromSystemTime(Long systemTime) {
      return (systemTime + FILETIME_EPOCH_DIFF) * FILETIME_ONE_MILLISECOND;
   }

   public static Long getSystemTimeFromFileTime(String fileTime) {
      try {
         return getSystemTimeFromFileTime(Long.parseLong(fileTime));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception at getSystemTimeFromFileTime - " + var2.getMessage(), (Throwable)var2);
         return 0L;
      }
   }

   public static Long getSystemTimeFromFileTime(Long fileTime) {
      return fileTime / FILETIME_ONE_MILLISECOND - FILETIME_EPOCH_DIFF;
   }

   public static JSONObject getDefaultNavigationDetails() {
      JSONObject navigationDetails = new JSONObject();

      try {
         navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception at getDefaultNavigationDetails - " + var2.getMessage(), (Throwable)var2);
      }

      return navigationDetails;
   }

   public static JSONObject getDiffOfTimeStamps(Long t1, Long t2) {
      JSONObject diff = new JSONObject();

      try {
         diff.put("DAYS", (t2 - t1) / 86400000L);
         diff.put("HOURS", (t2 - t1) / 3600000L);
         diff.put("MINUTES", (t2 - t1) / 60000L);
         diff.put("SECONDS", (t2 - t1) / 1000L);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at getDiffOfTimeStamps - " + var4.getMessage(), (Throwable)var4);
      }

      return diff;
   }

   public static String getProfilePhotoPath(HttpServletRequest request) {
      try {
         Credential userCredential = AuthUtil.getUserCredential();
         if (userCredential != null) {
            HttpSession session = request.getSession();
            if (!ADSSPRoleHandler.isADSSPUser(userCredential.getLoginId()) && session.getAttribute("photoAttrib") != null) {
               Properties userDetails = UserUtil.getUserObjectDetails(
                  userCredential.getLoginName(), userCredential.getDomainName(), new String[]{"objectGUID", "distinguishedName"}
               );
               PhotoUploadHandler.createPhoto(
                  userDetails.getProperty("objectGUID"),
                  userDetails.getProperty("distinguishedName"),
                  userCredential.getDomainName(),
                  1L,
                  (String)session.getAttribute("photoAttrib")
               );
               if (new File("../webapps/adssp/temp/profilephotos/" + userDetails.getProperty("objectGUID") + ".jpeg").exists()) {
                  return "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", request.getContextPath())
                     + userDetails.getProperty("objectGUID")
                     + ".jpeg";
               }
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception at getProfilePhotoPath - " + var4.getMessage(), (Throwable)var4);
      }

      return "";
   }

   public static String getCSRFCookieValue(HttpServletRequest request, HttpServletResponse response) {
      String csrfCookieName = SecurityUtil.getCSRFCookieName(request);
      String csrfCookieValue = "";
      if (!StringUtil.isEmpty(csrfCookieName)) {
         Collection<String> head = response.getHeaders("Set-Cookie");
         Object[] headers = head.toArray();

         for (int i = 0; i < headers.length; i++) {
            String csrfHeaderValue = String.valueOf(headers[i]);
            if (csrfHeaderValue.contains(csrfCookieName)) {
               csrfCookieValue = csrfHeaderValue.substring(
                  csrfHeaderValue.indexOf(csrfCookieName + "=") + (csrfCookieName + "=").length(), csrfHeaderValue.indexOf(";")
               );
            }
         }

         if (StringUtil.isEmpty(csrfCookieValue)) {
            Cookie[] cookie = request.getCookies();
            if (cookie != null) {
               for (int ix = 0; ix < cookie.length; ix++) {
                  String param = cookie[ix].getName();
                  if (param.equalsIgnoreCase(csrfCookieName)) {
                     csrfCookieValue = cookie[ix].getValue();
                  }
               }
            }
         }
      }

      return csrfCookieValue;
   }

   public static String getRelativeRequestURI(HttpServletRequest request) {
      String reqURI = SecurityUtil.getNormalizedURI(request.getRequestURI());
      String contextPath = request.getContextPath();
      if (!StringUtil.isEmpty(reqURI) && !StringUtil.isEmpty(contextPath) && reqURI.startsWith(contextPath)) {
         logger.log(Level.INFO, "getRelativeRequestUri :: contextPath : " + contextPath);
         reqURI = reqURI.replaceFirst(contextPath, "");
      }

      return reqURI;
   }

   public static JSONArray createEmptyJsonArray(int length) {
      JSONArray jsonArray = new JSONArray();

      try {
         for (int i = 0; i < length; i++) {
            jsonArray.put("-");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in createEmptyJsonArray " + var3.getMessage(), (Throwable)var3);
      }

      return jsonArray;
   }

   public static boolean isRegisteredUser() {
      return LicenseUtil.isValidLicenseApplied() && !isDemo();
   }

   public static String getIPAddress(HttpServletRequest request) {
      String ipAddress = request.getHeader("X-FORWARDED-FOR") != null ? request.getHeader("X-FORWARDED-FOR") : request.getRemoteAddr();

      try {
         if (ipAddress.contains(",")) {
            Pattern commaSeparatedValuesPattern = Pattern.compile("\\s*,\\s*");
            String[] remoteIpHeaderValue = commaSeparatedValuesPattern.split(ipAddress);
            ipAddress = remoteIpHeaderValue[0];
         }

         String ipv4Pattern = "((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*";
         Pattern VALID_IPV4_PATTERN = null;
         VALID_IPV4_PATTERN = Pattern.compile(ipv4Pattern, 2);
         Matcher mp = VALID_IPV4_PATTERN.matcher(ipAddress);
         if (mp.matches()) {
            ipAddress = mp.group(1);
         }

         InetAddress inetAddr = InetAddress.getByName(ipAddress);
         if (inetAddr.isLoopbackAddress()) {
            ipAddress = request.getRemoteAddr();
         }
      } catch (Exception var6) {
         ipAddress = request.getRemoteAddr();
         logger.log(Level.SEVERE, "Exception at getIPAddress - " + var6.getMessage(), (Throwable)var6);
      }

      return ipAddress;
   }

   public static String removeUnsafeScripts(String source) {
      return removeUnsafeScripts(SecurityUtil.getCurrentRequest(), source);
   }

   public static String removeUnsafeScripts(HttpServletRequest request, String source) {
      String safeString = "";

      try {
         SecurityFilterProperties securityProps = SecurityFilterProperties.getInstance(
            request != null
               ? SecurityUtil.getContextPath(request)
               : new File(System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp").getCanonicalPath()
         );
         XSSUtil xssUtil = securityProps.getXSSUtil("adsspExtendAntisamyFilter");
         safeString = xssUtil.filterXSS(source);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception in the removeUnsafeScripts::" + var5.getMessage(), (Throwable)var5);
      }

      return safeString;
   }

   public static void escapeFormulaInjectionInJson(JSONObject jsonObject, String exportType) {
      if (!StringUtil.isEmpty(exportType)
         && (
            exportType.equalsIgnoreCase("xls")
               || exportType.equalsIgnoreCase("csv")
               || exportType.equalsIgnoreCase("csvde")
               || exportType.equalsIgnoreCase("xlsx")
         )) {
         for (String key : jsonObject.keySet()) {
            jsonObject.put(key, StringUtil.escapeFormulaInjection(String.valueOf(jsonObject.opt(key))));
         }
      }
   }

   public static Object getJsonArrayObject(Object object) {
      try {
         return new JSONArray(object.toString());
      } catch (Exception var2) {
         return object;
      }
   }

   public static boolean isADSSPDomain(String domainName) {
      return "ADSelfService Plus Authentication".equalsIgnoreCase(domainName);
   }

   public static Boolean isLocalUserDomain(String domainName) {
      return "localusers.domain".equalsIgnoreCase(domainName);
   }

   public static Boolean isADDomain(String domainName) {
      return !isADSSPDomain(domainName) && !isLocalUserDomain(domainName);
   }

   public static Boolean isNonADDomain(String domainName) {
      return isADSSPDomain(domainName) || isLocalUserDomain(domainName);
   }

   public static String getValueFromRowOrPropertyFile(Row row, String columnName, String keyName, ADSSPResourceBundle rb) {
      String valueForProperty = "";

      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         if (row != null && !StringUtil.isEmpty((String)row.get(columnName))) {
            valueForProperty = (String)row.get(columnName);
         } else {
            valueForProperty = rb.getString(keyName);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getValueFromRowOrPropertyFile", (Throwable)var6);
      }

      return valueForProperty;
   }

   public static String[] removeDuplicateString(String[] baseList, String[] additionalArray) {
      HashSet<String> hashSetWithoutDuplicate = new HashSet<>(Arrays.asList(baseList));

      for (String additionalValue : additionalArray) {
         hashSetWithoutDuplicate.add(additionalValue);
      }

      String[] ArrayWithoutDuplicate = new String[hashSetWithoutDuplicate.size()];
      hashSetWithoutDuplicate.toArray(ArrayWithoutDuplicate);
      return ArrayWithoutDuplicate;
   }

   public static String adSelfServiceUserDomainNameTranslation(String domainName) {
      try {
         Credential credential = AuthUtil.getUserCredential();
         Long loginId = credential != null ? credential.getLoginId() : 1L;
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         Locale locale = ResourceBundleMgr.getInstance().getLocale(new Long(localeId));
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         if (domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            domainName = rb.getString("adssp.common.text.adssp_authentication");
         } else if (domainName.contains("(ADSelfService Plus Authentication)")) {
            domainName = domainName.replaceAll("ADSelfService Plus Authentication", rb.getString("adssp.common.text.adssp_authentication"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception in the adSelfServiceUserDomainNameTranslation method :: " + var6.getMessage(), (Throwable)var6);
      }

      return domainName;
   }

   public static boolean isNullObject(Object object) {
      if (object instanceof String) {
         return StringUtil.isEmpty((String)object);
      } else {
         return !(object instanceof ArrayList) ? object == null : object == null || ((ArrayList)object).isEmpty();
      }
   }

   public static void setNestedObjectProperty(JSONObject object, String nestedObjectName) {
      if (object.has(nestedObjectName)) {
         JSONObject nestedObject = new JSONObject(object.getString(nestedObjectName));
         object.remove(nestedObjectName);
         Iterator it = nestedObject.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            object.put(key, nestedObject.get(key));
         }
      }
   }

   public static boolean isValidDomainName(String domainName) {
      if (domainName != null && domainName.length() <= 255) {
         String DOTLESS_DOMAIN_NAME_REGEX = "^(?![0-9]+$)[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$";
         String DOMAIN_NAME_REGEX = "^([A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+(?![0-9]+$)[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$";
         Pattern dotlessDomainPattern = Pattern.compile(DOTLESS_DOMAIN_NAME_REGEX);
         Pattern domainPattern = Pattern.compile(DOMAIN_NAME_REGEX);
         return dotlessDomainPattern.matcher(domainName).matches() || domainPattern.matcher(domainName).matches();
      } else {
         return false;
      }
   }

   public static boolean isParentDomain(String currentDomainName, String newDomainName) {
      currentDomainName = currentDomainName.toLowerCase();
      newDomainName = newDomainName.toLowerCase();
      String escapedNewDomainName = newDomainName.replaceAll("[-.]", "\\\\$0");
      String parentDomainNameRegex = "^([a-zA-Z0-9-]+\\.)*" + escapedNewDomainName + "$";
      return currentDomainName.matches(parentDomainNameRegex);
   }

   public static boolean isSubDomain(String currentDomainName, String newDomainName) {
      return isParentDomain(newDomainName, currentDomainName);
   }

   public static Criteria getActionCriteria(String tableName, Long[] actionIds) {
      Criteria crit = new Criteria(Column.getColumn(tableName, "ACTION_ID"), actionIds, 8);
      return crit.or(new Criteria(Column.getColumn(tableName, "ACTION_ID"), null, 0));
   }

   public static String getSSPAccessMode(HttpServletRequest request) {
      if (MobileUtil.isNativeApp(request)) {
         return MobileUtil.getMobileProvider(request);
      } else {
         return MobileUtil.isMobile(request) ? "MApp" : "WebPage";
      }
   }

   public static String getRequestURL(HttpServletRequest request) {
      String requestURL = ProxyUtil.getRequestURL(request).toString().replaceFirst(request.getRequestURI(), "");
      if (request.getContextPath() != null) {
         requestURL = requestURL + request.getContextPath();
      }

      return requestURL;
   }

   public static String getSameSiteValue() {
      if (sameSiteValue == null) {
         sameSiteValue = ADSSPPersUtil.getSyMParameter("SAME_SITE_VALUE");
         if (StringUtil.isEmpty(sameSiteValue) || !SAMESITE_OPTIONS.contains(sameSiteValue.toUpperCase())) {
            sameSiteValue = "None";
         }
      }

      return sameSiteValue;
   }

   public static String createOAuthSessionState(JSONObject sessionProps, Long sessionExpiryTime) {
      String state = null;

      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPOAuthStateSession");
         row.set("APP_CONFIG_ID", sessionProps.optLong("APP_CONFIG_ID"));
         row.set("LOGIN_ID", sessionProps.optLong("LOGIN_ID"));
         state = UUID.randomUUID().toString();
         row.set("STATE", state);
         row.set("DATA", sessionProps.optString("DATA"));
         row.set("EXPIRY_TIME", sessionExpiryTime);
         dataObject.addRow(row);
         DBUtil.getPersistence().add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "CommonUtil:: createSessionState : Exception - ", (Throwable)var5);
      }

      return state;
   }

   public static JSONObject getOAuthSessionState(String reqSessionState) {
      JSONObject sessionDetails = new JSONObject();
      if (reqSessionState != null) {
         try {
            Criteria criteria = new Criteria(Column.getColumn("SSPOAuthStateSession", "STATE"), reqSessionState, 0);
            DataObject dataObject = DBUtil.getDataObject("SSPOAuthStateSession", criteria);
            if (!dataObject.isEmpty()) {
               Row r = dataObject.getFirstRow("SSPOAuthStateSession");

               for (String col : r.getColumns()) {
                  sessionDetails.put(col, r.get(col));
               }
            }
         } catch (Exception var8) {
            logger.log(Level.SEVERE, "CommonUtil:: getSessionState : Exception - ", (Throwable)var8);
         }
      }

      return sessionDetails;
   }

   public static void updateOAuthSessionState(String reqSessionState, String key, Object value) {
      try {
         if (reqSessionState != null && key != null && value != null) {
            UpdateQuery updateQuery = new UpdateQueryImpl("SSPOAuthStateSession");
            Criteria criteria = new Criteria(Column.getColumn("SSPOAuthStateSession", "STATE"), reqSessionState, 0);
            updateQuery.setCriteria(criteria);
            updateQuery.setUpdateColumn(key, value);
            DBUtil.getPersistence().update(updateQuery);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "CommonUtil:: updateSessionState : Exception - ", (Throwable)var5);
      }
   }

   public static void deleteOAuthSessionState(String reqSessionState) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPOAuthStateSession", "STATE"), reqSessionState, 0);
         DBUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "CommonUtil:: deleteSessionState : Exception - ", (Throwable)var2);
      }
   }

   public static void cleanOAuthSessionState() {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOAuthStateSession");
         Criteria criteria = new Criteria(new Column("SSPOAuthStateSession", "EXPIRY_TIME"), System.currentTimeMillis() - 10800000L, 7);
         deleteQuery.setCriteria(criteria);
         DBUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "CommonUtil:: cleanSessionState : Exception - ", (Throwable)var2);
      }
   }

   public static void setSamesite(HttpServletRequest request, HttpServletResponse response, String cookieName, String cookieValue) {
      String reqProtocol = request.getHeader("X-Forwarded-Proto") != null ? request.getHeader("X-Forwarded-Proto") : request.getScheme();
      if ("https".equalsIgnoreCase(reqProtocol) && AccessURLHandler.isHttpsEnabled() && response.getHeaders("Set-Cookie").size() != 0) {
         Collection<String> head = response.getHeaders("Set-Cookie");
         Object[] headers = head.toArray();
         boolean isCookieModified = false;

         for (int i = 0; i < headers.length; i++) {
            String cookieObject = String.valueOf(headers[i]);
            if (cookieObject.contains(cookieName + "=") && !cookieObject.contains("SameSite= " + cookieValue)) {
               response.setHeader("Set-Cookie", cookieObject + ";Secure;SameSite = " + cookieValue);
               isCookieModified = true;
               head.remove(cookieObject);
            }
         }

         if (isCookieModified && head.size() > 0) {
            for (Object h : head) {
               response.addHeader("Set-Cookie", String.valueOf(h));
            }
         }
      }
   }

   public static boolean isDemo() {
      if (isDemo == null) {
         try {
            String fileHome = System.getProperty("server.home") + File.separator + "conf";
            Properties installProp = new Properties();
            File installFile = new File(fileHome + File.separator + "demo.conf");
            if (installFile.exists()) {
               installProp.load(new FileInputStream(installFile));
               isDemo = installProp.getProperty("demo.isDemo");
            }
         } catch (Exception var3) {
            logger.log(Level.SEVERE, ":: Exception in isDemo::" + var3.getMessage(), (Throwable)var3);
         }
      }

      return isDemo.equals("true");
   }

   public static void deleteCookie(String cookieName, HttpServletResponse response) {
      Cookie delCookie = new Cookie(cookieName, "");
      delCookie.setMaxAge(0);
      delCookie.setPath("/");
      response.addCookie(delCookie);
   }

   public static JSONObject getCountriesList() {
      if (countiesDetails != null) {
         return countiesDetails;
      } else {
         countiesDetails = new JSONObject();
         JSONObject countryCodeVsName = new JSONObject();
         JSONObject countryNameVsCode = new JSONObject();
         JSONArray countiesList = new JSONArray();

         try {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSCountries"));
            selectQuery.addSelectColumn(new Column("ADSCountries", "COUNTRY_ID"));
            selectQuery.addSelectColumn(new Column("ADSCountries", "CO"));
            selectQuery.addSelectColumn(new Column("ADSCountries", "C"));
            selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSCountries", "CO"), true));
            DataObject dataObject = getPersistence().get(selectQuery);
            Iterator iterator = dataObject.getRows("ADSCountries");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String name = (String)row.get("CO");
               String countryCode = (String)row.get("C");
               JSONObject countryName = new JSONObject();
               countryName.put("CLIENT_VALUE", name);
               countryName.put("SERVER_VALUE", countryCode);
               countiesList.put(countryName);
               countryCodeVsName.put(countryCode, name);
               countryNameVsCode.put(name, countryCode);
            }

            countiesDetails.put("COUNTIES_LIST", countiesList);
            countiesDetails.put("COUNTRY_CODE_VS_NAME", countryCodeVsName);
            countiesDetails.put("COUNTRY_NAME_VS_CODE", countryNameVsCode);
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "::Exception in the getCountriesList method :: " + var10.getMessage(), (Throwable)var10);
         }

         return countiesDetails;
      }
   }

   public static JSONObject getStateList() {
      if (statesDetails != null) {
         return statesDetails;
      } else {
         try {
            statesDetails = new JSONObject();
            JSONArray statesList = new JSONArray();
            JSONObject stateCodeVsName = new JSONObject();
            JSONObject stateNameVsCode = new JSONObject();
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSCountryStates"));
            selectQuery.addSelectColumn(new Column("ADSCountryStates", "STATE_ID"));
            selectQuery.addSelectColumn(new Column("ADSCountryStates", "STATE_NAME"));
            selectQuery.addSelectColumn(new Column("ADSCountryStates", "STATE_CODE"));
            selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSCountryStates", "STATE_NAME"), true));
            DataObject dataObject = getPersistence().get(selectQuery);
            Iterator iterator = dataObject.getRows("ADSCountryStates");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String stateName = (String)row.get("STATE_NAME");
               String stateCode = (String)row.get("STATE_CODE");
               JSONObject stateDetails = new JSONObject();
               stateDetails.put("CLIENT_VALUE", stateName);
               stateDetails.put("SERVER_VALUE", stateCode);
               statesList.put(stateDetails);
               stateCodeVsName.put(stateCode, stateName);
               stateNameVsCode.put(stateName, stateCode);
            }

            statesDetails.put("STATES_LIST", statesList);
            statesDetails.put("STATE_CODE_VS_NAME", stateCodeVsName);
            statesDetails.put("STATE_NAME_VS_CODE", stateNameVsCode);
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "::Exception in the getCountriesList method :: " + var10.getMessage(), (Throwable)var10);
         }

         return statesDetails;
      }
   }
}
