package com.manageengine.ads.fw.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.captcha.CaptchaUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSAuthenticatorUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String AUTHDO_LIST = "AUTHDO_LIST";
   public static final String IS_AUTHENTICATED = "IS_AUTHENTICATED";
   public static final String MULTI_FACTOR_SERVICE = "MULTI_FACTOR_AUTH";
   public static final Long FIRST_FACTOR_AUTH = 1L;
   public static final Long SECOND_FACTOR_AUTH = 2L;
   private static TreeMap<Long, List<ADSAuthDO>> multiFactorAuthDOs = null;
   private static String domainDetailsVsAAALoginMappingParam = null;
   private static Map<String, String> domainDetailsVsAAALoginDomainMap = null;
   public static final String ADS_AUTHENTICATION = CommonUtil.getApplicationDomainName();

   public static String getAAAMappingDomainName(String domainName) {
      String domainMapValue = null;

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         if (dataProvider.isApplicationDomain(domainName)) {
            domainMapValue = domainName;
         } else if (domainDetailsVsAAALoginDomainMap.containsKey(domainName)) {
            domainMapValue = domainDetailsVsAAALoginDomainMap.get(domainName);
         } else {
            domainMapValue = ADSDomainHandler.getDomainDetails(domainName).optString(domainDetailsVsAAALoginMappingParam, null);
            if (domainMapValue != null) {
               domainDetailsVsAAALoginDomainMap.put(domainName, domainMapValue);
            }
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
      }

      return domainMapValue;
   }

   public static TreeMap<Long, JSONObject> getMultiFactorConfig() {
      TreeMap<Long, JSONObject> multiFactorConfig = new TreeMap<>();

      try {
         TreeMap<Long, List<ADSAuthDO>> authDOs = getAuthDOList();

         for (Long execOrder : authDOs.keySet()) {
            JSONObject details = new JSONObject();
            List<ADSAuthDO> authDo = authDOs.get(execOrder);
            details.putOpt("AUTHDO_LIST", authDo);
            details.put("IS_AUTHENTICATED", Boolean.FALSE);
            multiFactorConfig.put(execOrder, details);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in getMultiFactorConfig", (Throwable)var6);
      }

      return multiFactorConfig;
   }

   public static TreeMap<Long, List<ADSAuthDO>> getAuthDOList() {
      if (multiFactorAuthDOs == null) {
         multiFactorAuthDOs = new TreeMap<>();

         try {
            Table aaaService = Table.getTable("AaaService");
            Table pamConfTable = Table.getTable("AaaPamConf");
            Table pamTable = Table.getTable("AaaPamModule");
            Table pamOptionsTable = Table.getTable("AaaPamModuleOption");
            SelectQuery pamConfQuery = new SelectQueryImpl(pamConfTable);
            pamConfQuery.addSelectColumn(Column.getColumn(null, "*"));
            pamConfQuery.addJoin(new Join(pamConfTable, aaaService, new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
            Criteria serCri = new Criteria(Column.getColumn("AaaService", "NAME"), "MULTI_FACTOR_AUTH", 0);
            pamConfQuery.setCriteria(serCri);
            pamConfQuery.addSortColumn(new SortColumn(Column.getColumn("AaaPamConf", "EXECORDER"), true));
            DataObject multiFactor = CommonUtil.getPersistence().get(pamConfQuery);
            if (!multiFactor.isEmpty()) {
               Iterator it = multiFactor.getRows("AaaPamConf");
               SelectQuery pamDetailsQuery = new SelectQueryImpl(pamConfTable);
               pamDetailsQuery.addSelectColumn(Column.getColumn(null, "*"));
               pamDetailsQuery.addJoin(new Join(pamConfTable, pamTable, new String[]{"PAMMODULE_ID"}, new String[]{"PAMMODULE_ID"}, 2));
               pamDetailsQuery.addJoin(new Join(pamConfTable, pamOptionsTable, new String[]{"PAMMODULE_ID"}, new String[]{"PAMMODULE_ID"}, 2));
               pamDetailsQuery.addJoin(new Join(pamConfTable, aaaService, new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));

               while (it.hasNext()) {
                  Row pamConfRow = (Row)it.next();
                  Long pamModuleId = (Long)pamConfRow.get("PAMMODULE_ID");
                  Long execOrder = (long)((Integer)pamConfRow.get("EXECORDER")).intValue();
                  Criteria criteria = new Criteria(Column.getColumn("AaaService", "NAME"), "MULTI_FACTOR_AUTH", 0);
                  criteria = criteria.and(new Criteria(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), pamModuleId, 0));
                  pamDetailsQuery.setCriteria(criteria);
                  DataObject pamObj = CommonUtil.getPersistence().get(pamDetailsQuery);
                  List<ADSAuthDO> authDOList = new ArrayList<>();
                  if (multiFactorAuthDOs.containsKey(execOrder)) {
                     authDOList = multiFactorAuthDOs.get(execOrder);
                  }

                  authDOList.add(new ADSAuthDO(pamObj));
                  multiFactorAuthDOs.put(execOrder, authDOList);
               }
            }
         } catch (Exception var15) {
            out.log(Level.INFO, "Exception in getAuthDOList", (Throwable)var15);
         }
      }

      return multiFactorAuthDOs;
   }

   public static Long getCurrentAuthFactor(String authFactorException) {
      try {
         String[] factor = authFactorException.split("~");
         return Long.valueOf(factor[1]);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in getCurrentAuthFactor " + var2.getMessage());
         return null;
      }
   }

   public static void setCurrentAuthFactorStatus(TreeMap<Long, JSONObject> mulitFactorStatus, Long currentFactor, Boolean status) {
      try {
         JSONObject factorDetails = mulitFactorStatus.get(currentFactor);
         factorDetails.put("IS_AUTHENTICATED", status);
         mulitFactorStatus.put(currentFactor, factorDetails);
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in setCurrentAuthFactorStatus " + var4.getMessage());
      }
   }

   public static Long getCurrentAuthFactor(TreeMap<Long, JSONObject> mulitFactorStatus) {
      try {
         for (Long factorId : mulitFactorStatus.keySet()) {
            JSONObject factorDetails = mulitFactorStatus.get(factorId);
            if (!factorDetails.getBoolean("IS_AUTHENTICATED")) {
               return factorId;
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in getCurrentAuthFactor " + var4.getMessage());
      }

      return null;
   }

   public static Long getNextFactorAuth(TreeMap<Long, JSONObject> multiFactorStatus, Long currentAuthFactor, String userName, String domainName) {
      try {
         Entry<Long, JSONObject> nextFactor = multiFactorStatus.higherEntry(currentAuthFactor);
         if (nextFactor != null) {
            JSONObject factorDetails = nextFactor.getValue();
            if (!factorDetails.getBoolean("IS_AUTHENTICATED")) {
               Long factorId = nextFactor.getKey();
               List<ADSAuthDO> authDOs = (List<ADSAuthDO>)factorDetails.get("AUTHDO_LIST");
               String className = CommonUtil.getProductParamValue("MULTI_FACTOR_AUTH_IMPL_CLASS");
               Class classToInvoke = Class.forName(className);
               ADSAuthInterface authInterface = (ADSAuthInterface)classToInvoke.newInstance();
               authDOs = authInterface.getAuthenticatorsList(factorId, authDOs, userName, domainName);
               if (authDOs.size() > 0) {
                  factorDetails.putOpt("AUTHDO_LIST", authDOs);
                  multiFactorStatus.put(factorId, factorDetails);
                  return factorId;
               }

               factorDetails.put("IS_AUTHENTICATED", true);
               factorDetails.putOpt("AUTHDO_LIST", new ArrayList());
               multiFactorStatus.put(factorId, factorDetails);
               return getNextFactorAuth(multiFactorStatus, factorId, userName, domainName);
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in getNextFactorAuth " + var11.getMessage());
      }

      return null;
   }

   public static boolean isValidAuthRule(List<ADSAuthDO> authDOs, String authRule) {
      try {
         for (int i = 0; i < authDOs.size(); i++) {
            ADSAuthDO auth = authDOs.get(i);
            if (authRule.equalsIgnoreCase(auth.getName())) {
               return true;
            }
         }

         if (isValidSecondaryAuthRule(authRule)) {
            return true;
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in isValidAuthRule", (Throwable)var4);
      }

      return false;
   }

   public static boolean isValidSecondaryAuthRule(String authRule) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSTFAProviderModes", "ENABLED"), Boolean.TRUE, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.FALSE, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), authRule, 0));
         DataObject dobj = CommonUtil.getPersistence().get("ADSTFAProviderModes", criteria);
         if (!dobj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "", (Throwable)var3);
      }

      return false;
   }

   public static void updateLoginStatusWithoutCaptcha(String loginName, String domainName, String loginStatus) {
      try {
         JSONObject userBadLoginStatus = getUserBadLoginStatus(loginName, domainName);
         DataObject dO = CommonUtil.getPersistence().get("ADSBlockUserConfig", (Criteria)null);
         JSONObject blockParams = JSONUtil.getTableFirstRowAsJSON(dO, "ADSBlockUserConfig");
         if (loginStatus.equalsIgnoreCase("success")) {
            if (userBadLoginStatus.length() != 0) {
               setUserBadLoginStatus(loginName, domainName, 0, (Timestamp)userBadLoginStatus.get("LAST_BAD_LOGIN_TIME"));
            }
         } else {
            int attempts = 1;
            Date date = new Date();
            Timestamp timeStamp = new Timestamp(date.getTime());
            if (userBadLoginStatus.length() != 0 && blockParams.optBoolean("IS_ENABLED")) {
               attempts = userBadLoginStatus.getInt("BAD_LOGIN_COUNT") + 1;
            }

            setUserBadLoginStatus(loginName, domainName, attempts, timeStamp);
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception while updating login status without captcha : " + var9);
      }
   }

   public static void updateLoginStatus(String loginName, String domainName, HttpServletRequest request, String loginStatus) {
      HttpSession session = request.getSession();
      JSONObject logonCaptchaSettings = CaptchaUtil.getLogonCaptchaSettings();
      String showCap = CaptchaUtil.getCaptchaParam("SHOW_LOGIN_CAPTCHA");
      boolean isCapEnabled = true;

      try {
         String excludeCaptcha = (String)session.getAttribute("EXCLUDE_CAPTCHA");
         boolean chkCaptcha = excludeCaptcha != null && "true".equalsIgnoreCase(excludeCaptcha);
         if (chkCaptcha) {
            return;
         }

         DataObject dO = CommonUtil.getPersistence().get("ADSBlockUserConfig", (Criteria)null);
         JSONObject blockParams = JSONUtil.getTableFirstRowAsJSON(dO, "ADSBlockUserConfig");
         if (showCap == null || showCap.equals("false") || !logonCaptchaSettings.getBoolean("IS_ENABLED")) {
            if (session.getAttribute("showCaptcha") != null) {
               session.removeAttribute("showCaptcha");
            }

            if (!blockParams.optBoolean("IS_ENABLED")) {
               return;
            }

            isCapEnabled = false;
         }

         JSONObject userBadLoginStatus = getUserBadLoginStatus(loginName, domainName);
         if (loginStatus.equalsIgnoreCase("success")) {
            if (userBadLoginStatus.length() != 0) {
               setUserBadLoginStatus(loginName, domainName, 0, (Timestamp)userBadLoginStatus.get("LAST_BAD_LOGIN_TIME"));
            }

            if (isCapEnabled) {
               session.setAttribute("showCaptcha", "false");
            }
         } else {
            int attempts = 1;
            String showCaptcha = isCapEnabled ? (String)session.getAttribute("showCaptcha") : null;
            Date date = new Date();
            Timestamp timeStamp = new Timestamp(date.getTime());
            if (userBadLoginStatus.length() != 0
                  && timeStamp.getTime()
                     < ((Timestamp)userBadLoginStatus.get("LAST_BAD_LOGIN_TIME")).getTime() + logonCaptchaSettings.getInt("TIME_TO_RESET") * 60 * 1000
               || userBadLoginStatus.length() != 0 && blockParams.optBoolean("IS_ENABLED")) {
               attempts = userBadLoginStatus.getInt("BAD_LOGIN_COUNT") + 1;
            }

            setUserBadLoginStatus(loginName, domainName, attempts, timeStamp);
            if (!isCapEnabled || attempts < logonCaptchaSettings.getInt("MAX_INVALID_LOGIN") && (showCaptcha == null || !showCaptcha.equals("true"))) {
               if (isCapEnabled) {
                  session.setAttribute("showCaptcha", "false");
               }
            } else {
               session.setAttribute("showCaptcha", "true");
            }
         }
      } catch (Exception var17) {
         out.log(Level.INFO, "Exception while updating login status:: Captcha might not be configured");
      }
   }

   public static JSONObject getUserBadLoginStatus(String loginName, String domainName) {
      JSONObject loginData = new JSONObject();
      String tableName = "ADSUsersBadLoginStatus";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject statusDO = CommonUtil.getPersistence().get(tableName, criteria);
         if (!statusDO.isEmpty()) {
            Row r = statusDO.getRow(tableName);
            loginData.put("BAD_LOGIN_COUNT", r.get("BAD_LOGIN_COUNT"));
            loginData.put("LAST_BAD_LOGIN_TIME", r.get("LAST_BAD_LOGIN_TIME"));
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception while getting user bad login status");
      }

      return loginData;
   }

   private static void setUserBadLoginStatus(String loginName, String domainName, int attempts, Timestamp time) {
      String tableName = "ADSUsersBadLoginStatus";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject statsDO = CommonUtil.getPersistence().get(tableName, criteria);
         if (statsDO.isEmpty()) {
            Row r = new Row(tableName);
            r.set("LOGIN_NAME", loginName);
            r.set("DOMAIN_NAME", domainName);
            r.set("BAD_LOGIN_COUNT", attempts);
            r.set("LAST_BAD_LOGIN_TIME", time);
            if (attempts == 1) {
               r.set("FIRST_BAD_LOGIN_TIME", time);
            }

            DataObject dO = CommonUtil.getPersistence().constructDataObject();
            dO.addRow(r);
            CommonUtil.getPersistence().add(dO);
         } else {
            Row r = statsDO.getFirstRow(tableName);
            r.set("BAD_LOGIN_COUNT", attempts);
            r.set("LAST_BAD_LOGIN_TIME", time);
            if (attempts == 1) {
               r.set("FIRST_BAD_LOGIN_TIME", time);
            }

            statsDO.updateRow(r);
            CommonUtil.getPersistence().update(statsDO);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static boolean isUserBlocked(String loginName, String domainName) {
      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSBlockUserConfig", (Criteria)null);
         JSONObject blockParams = JSONUtil.getTableFirstRowAsJSON(dO, "ADSBlockUserConfig");
         if (!blockParams.has("IS_ENABLED") || !blockParams.getBoolean("IS_ENABLED")) {
            return false;
         }

         String tableName = "ADSUsersBadLoginStatus";
         Criteria cr = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         Criteria c = cr.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject statsDO = CommonUtil.getPersistence().get(tableName, c);
         if (statsDO.isEmpty()) {
            return false;
         }

         JSONObject userStats = JSONUtil.getTableFirstRowAsJSON(statsDO, tableName);
         Long curTime = System.currentTimeMillis();
         Long blockTime = ((Timestamp)userStats.get("LAST_BAD_LOGIN_TIME")).getTime() + blockParams.getLong("BLOCKING_DURATION") * 60L * 1000L;
         Long resetTime = ((Timestamp)userStats.get("FIRST_BAD_LOGIN_TIME")).getTime() + blockParams.getLong("RESET_TIME") * 60L * 1000L;
         Long bStatus = userStats.getLong("BLOCKING_STATUS");
         Long maxAtt = blockParams.getLong("MAX_ATTEMPTS");
         int curAtt = userStats.getInt("BAD_LOGIN_COUNT");
         if (bStatus == 1L) {
            if (curTime > blockTime) {
               Row r = statsDO.getFirstRow(tableName);
               r.set("BAD_LOGIN_COUNT", 0);
               r.set("BLOCKING_STATUS", 0);
               statsDO.updateRow(r);
               CommonUtil.getPersistence().update(statsDO);
               return false;
            }

            return true;
         }

         if (curAtt >= maxAtt && curTime < blockTime) {
            Row r = statsDO.getFirstRow(tableName);
            r.set("BLOCKING_STATUS", 1);
            statsDO.updateRow(r);
            CommonUtil.getPersistence().update(statsDO);
            return true;
         }

         if (resetTime < curTime) {
            Row r = statsDO.getFirstRow(tableName);
            r.set("BAD_LOGIN_COUNT", 0);
            statsDO.updateRow(r);
            CommonUtil.getPersistence().update(statsDO);
            return false;
         }
      } catch (Exception var16) {
         out.log(Level.INFO, "Exception while checking block status: ", (Throwable)var16);
      }

      return false;
   }

   public static void unblockAdminAccount() throws Exception {
      try {
         String loginName = "admin";
         String domainName = ADS_AUTHENTICATION;
         String tableName = "ADSUsersBadLoginStatus";
         Criteria criteria = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject statsDO = CommonUtil.getPersistence().get(tableName, criteria);
         if (!statsDO.isEmpty()) {
            Row r = statsDO.getFirstRow(tableName);
            r.set("BAD_LOGIN_COUNT", 0);
            r.set("BLOCKING_STATUS", 0);
            statsDO.updateRow(r);
            CommonUtil.getPersistence().update(statsDO);
         }
      } catch (Exception var6) {
         throw new Exception(var6);
      }
   }

   public static boolean isValidAccount(DataObject accountDO) throws LoginException {
      try {
         if (accountDO == null) {
            throw new LoginException("ads.login.authentication_error_account_DO_fetched_is_null");
         }

         if (!accountDO.containsTable("AaaAccount")) {
            throw new LoginException("ads.login.authentication_error_no_such_account_configured_for_the_user");
         }

         if (!accountDO.containsTable("AaaUserStatus")) {
            throw new LoginException("ads.login.authentication_error_no_such_user_is_configured");
         }

         if (!accountDO.containsTable("AaaAccountStatus")) {
            throw new LoginException("ads.login.authentication_error_no_such_accnt_configured");
         }

         Row userStatusRow = accountDO.getRow("AaaUserStatus");
         String userStatus = (String)userStatusRow.get("STATUS");
         if ("DISABLED".equalsIgnoreCase(userStatus)) {
            throw new LoginException("ads.login.authentication_error_user_is_disabled");
         }

         Row accountStatusRow = accountDO.getFirstRow("AaaAccountStatus");
         String accountStatus = (String)accountStatusRow.get("STATUS");
         Row passwordStatusRow = accountDO.getFirstRow("AaaPasswordStatus");
         String passwordStatus = (String)passwordStatusRow.get("STATUS");
         if ("DEACTIVATED".equals(accountStatus)) {
            throw new LoginException("ads.login.authentication_error_user_acc_is_deactivated");
         }

         if ("LOCKED".equals(accountStatus)) {
            throw new LoginException("ads.login.authentication_error_user_acc_is_locked");
         }

         Row passwordRow = accountDO.getFirstRow("AaaPassword");
         String algorithm = (String)passwordRow.get("ALGORITHM");
         if (algorithm == null || !algorithm.equals("MD5") && !algorithm.equals("bcrypt") && !algorithm.equals("PBKDF2WithHmacSHA512")) {
            throw new LoginException("ads.login.authentication_error_unknown_algorithm_only_MD5_and_bcrypt_is_supported");
         }
      } catch (DataAccessException var9) {
         var9.printStackTrace();
      }

      return true;
   }

   public static boolean isUserDisabled(DataObject accountDO) throws LoginException {
      Row userStatusRow = null;

      try {
         userStatusRow = accountDO.getRow("AaaUserStatus");
         String userStatus = (String)userStatusRow.get("STATUS");
         if ("DISABLED".equalsIgnoreCase(userStatus)) {
            throw new LoginException("ads.login.authentication_error_user_is_disabled");
         }

         Row accountStatusRow = accountDO.getFirstRow("AaaAccountStatus");
         String accountStatus = (String)accountStatusRow.get("STATUS");
         if ("DEACTIVATED".equals(accountStatus)) {
            throw new LoginException("ads.login.authentication_error_user_acc_is_deactivated");
         }

         if ("LOCKED".equals(accountStatus)) {
            throw new LoginException("ads.login.authentication_error_user_acc_is_locked");
         }
      } catch (LoginException var5) {
         out.log(Level.INFO, "Error Occured in Getting UserStatus : " + var5.getMessage());
         throw new LoginException(var5.getMessage());
      } catch (Exception var6) {
         out.log(Level.INFO, "Error Occured in Getting UserStatus : " + var6.getMessage());
      }

      return false;
   }

   static {
      domainDetailsVsAAALoginDomainMap = new HashMap<>();
      if (CommonUtil.getProductParamValue("AAALOGIN_VS_DOMAINDETAILS_MAPPING_PARAM") != null) {
         domainDetailsVsAAALoginMappingParam = CommonUtil.getProductParamValue("AAALOGIN_VS_DOMAINDETAILS_MAPPING_PARAM");
      } else {
         domainDetailsVsAAALoginMappingParam = "DOMAIN_NAME";
      }
   }
}
