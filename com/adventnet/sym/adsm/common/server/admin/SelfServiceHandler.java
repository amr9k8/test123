package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainAction;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.reports.AuditQueryGenerator;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.QueryGeneratorFactory;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class SelfServiceHandler {
   private static Logger logger = Logger.getLogger(SelfServiceHandler.class.getName());
   private static String resetPassword = "ResetPassword";
   private static String changePassword = "ChangePassword";
   private static String unlockAccount = "UnlockAccount";
   private static final String PWD_SYNC_AGENT = "PwdSyncAgent";
   public static final Hashtable<Long, Object> SSPR_MFA_SUPPORTED_AUTHS_MAP = new Hashtable<>();

   public static void resetPassword(Long adminId, Hashtable userDetails, String updateInAllDCs, Long loginId) throws Exception {
      try {
         SSPSelfServiceQueueHandler.addOperationToQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), resetPassword);
         ADHandler.setPassword(adminId, userDetails, updateInAllDCs);
         Boolean resetWitTempPwd = (Boolean)userDetails.get("RESET_WITH_TEMP_PWD");
         if (resetWitTempPwd != null && resetWitTempPwd) {
            userDetails.put("RESET_WITH_TEMP_PWD", false);
         }

         if (loginId != 0L && (resetWitTempPwd == null || !resetWitTempPwd)) {
            PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("PASSWORD"), (Long)userDetails.get("POLICY_ID"));
         }
      } catch (NativeException var8) {
         throw new ADSSPException(var8.getExceptionMsg());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), resetPassword);
      }
   }

   public static void changePwdAtNextLogon(String domainName, Long loginId, String logonName, String sid, String allDC) throws Exception {
      updateCPANLogon(domainName, loginId, logonName, sid, allDC, 0);
   }

   public static void updateCPANLogon(String domainName, Long loginId, String logonName, String sid, String allDC, int pwdLastSetValue) throws Exception {
      Boolean chCantCP = ADHandler.checkCantChangePassword(domainName, loginId, sid);
      Boolean chPwdNevExp = ADHandler.checkPasswordNeverExpires(domainName, loginId, sid);
      if (!chCantCP && !chPwdNevExp) {
         ArrayList setAttributeList = new ArrayList();
         Properties p = new Properties();
         p.put("DATA_HANDLER_TYPE", new Long(10L));
         p.put("ATTRIB_VALUE_COUNT", new Long(1L));
         p.put("ATTRIB_LDAP_NAME", "pwdLastSet");
         p.put("ATTRIB_VALUE", new Long(pwdLastSetValue));
         setAttributeList.add(p);
         ADHandler.modifyUser(domainName, loginId, sid, logonName, setAttributeList, new ArrayList(), null, new ArrayList(), null, allDC);
      }
   }

   public static void changePassword(HttpServletRequest request) throws Exception {
      String domainName = (String)request.getAttribute("domainName");
      String userName = (String)request.getAttribute("loginName");
      Long policyId = (Long)request.getAttribute("policyId");

      try {
         String sid = UserUtil.getSID(domainName, userName);
         if (sid == null) {
            String errMsg = !ADHandler.CheckServerStatus(domainName, new Long(1L))
               ? "adssp.error.native.domainutil.servers_not_operational"
               : "adssp.reset_unlock.accounts.rp_ua.error_incomplete_data";
            throw new ADSSPException(errMsg);
         }

         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, changePassword);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_NAME", userName);
         String userDN = (String)session.getAttribute("USER_DN");
         if (userDN == null) {
            userDN = UserUtil.getUserDNFrmDB(domainName, userName);
         }

         String isEncrypted = request.getParameter("IS_ENCRYPTED");
         String oldPassword = request.getParameter("oldPassword");
         String newPassword = request.getParameter("newPassword");
         if (Boolean.parseBoolean(isEncrypted) && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
            oldPassword = SecurityHandler.decryptMessageUsingPrivateKey(Base64.decodeBase64(oldPassword), (String)session.getAttribute("UNIQUE_ID"));
            newPassword = SecurityHandler.decryptMessageUsingPrivateKey(Base64.decodeBase64(newPassword), (String)session.getAttribute("UNIQUE_ID"));
         } else {
            oldPassword = ClientEncryptionHandler.getPlainText(oldPassword);
            newPassword = ClientEncryptionHandler.getPlainText(newPassword);
         }

         userDetails.put("USER_DN", userDN);
         userDetails.put("USER_SID", sid);
         userDetails.put("OLD_PASSWORD", oldPassword);
         userDetails.put("NEW_PASSWORD", newPassword);
         userDetails.put("DOMAIN_NAME", domainName);
         userDetails.put("POLICY_ID", policyId);
         ArrayList colNames = new ArrayList();
         colNames.add("UPDATE_ALL_DC");
         Hashtable colValues = APCUtil.getRequiredPCValues((Long)request.getAttribute("policyId"), colNames, "SSPPolicyGeneral");
         String updateInAllDCs = (String)colValues.get("UPDATE_ALL_DC");
         ADHandler.changePassword(loginId, updateInAllDCs, userDetails);
         Hashtable<String, String> pwdDetails = new Hashtable<>();
         pwdDetails.put("TEMP_PWD", "-");
         UserUtil.setUserPersonal(loginId, pwdDetails);
         PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("NEW_PASSWORD"), (Long)request.getAttribute("policyId"));
      } catch (NativeException var20) {
         throw new ADSSPException(var20.getExceptionMsg());
      } catch (Exception var21) {
         throw new Exception(var21.getMessage());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue(userName, domainName, changePassword);
      }
   }

   public static void userMustChangePassword(HttpServletRequest request) throws Exception {
      String domainName = (String)request.getAttribute("domainName");
      String userName = (String)request.getAttribute("loginName");
      Long policyId = (Long)request.getAttribute("policyId");

      try {
         String sid = UserUtil.getSID(domainName, userName);
         if (sid == null) {
            String errMsg = !ADHandler.CheckServerStatus(domainName, new Long(1L))
               ? "adssp.error.native.domainutil.servers_not_operational"
               : "adssp.reset_unlock.accounts.rp_ua.error_incomplete_data";
            throw new ADSSPException(errMsg);
         }

         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, changePassword);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_NAME", userName);
         String userDN = (String)session.getAttribute("USER_DN");
         if (userDN == null) {
            userDN = UserUtil.getUserDNFrmDB(domainName, userName);
         }

         userDetails.put("USER_DN", userDN);
         userDetails.put("USER_SID", sid);
         userDetails.put("POLICY_ID", policyId);
         String isEncrypted = request.getParameter("IS_ENCRYPTED");
         String oldPassword = request.getParameter("oldPassword");
         String newPassword = request.getParameter("newPassword");
         if (Boolean.parseBoolean(isEncrypted) && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
            oldPassword = SecurityHandler.decryptMessageUsingPrivateKey(Base64.decodeBase64(oldPassword), (String)session.getAttribute("UNIQUE_ID"));
            newPassword = SecurityHandler.decryptMessageUsingPrivateKey(Base64.decodeBase64(newPassword), (String)session.getAttribute("UNIQUE_ID"));
         } else {
            oldPassword = ClientEncryptionHandler.getPlainText(oldPassword);
            newPassword = ClientEncryptionHandler.getPlainText(newPassword);
         }

         userDetails.put("OLD_PASSWORD", oldPassword);
         userDetails.put("NEW_PASSWORD", newPassword);
         userDetails.put("DOMAIN_NAME", domainName);
         ArrayList colNames = new ArrayList();
         colNames.add("UPDATE_ALL_DC");
         Hashtable colValues = APCUtil.getRequiredPCValues((Long)request.getAttribute("policyId"), colNames, "SSPPolicyGeneral");
         String updateInAllDCs = (String)colValues.get("UPDATE_ALL_DC");
         ADHandler.userMustChangePassword(loginId, updateInAllDCs, userDetails);
         loginId = ADMPUserHandler.getLoginId(userName, domainName);
         if (loginId != null) {
            Hashtable<String, String> pwdDetails = new Hashtable<>();
            pwdDetails.put("TEMP_PWD", "-");
            UserUtil.setUserPersonal(loginId, pwdDetails);
         }

         PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("NEW_PASSWORD"), (Long)request.getAttribute("policyId"));
      } catch (ADSSPException var21) {
         var21.printStackTrace();
         throw new ADSSPException(var21.getMessage());
      } catch (NativeException var22) {
         throw new ADSSPException(var22.getExceptionMsg());
      } catch (Exception var23) {
         throw new Exception(var23.getMessage());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue(userName, domainName, changePassword);
      }
   }

   public static void unlockUser(Long loginId, String updateInAllDCs, Hashtable userDetails) throws Exception {
      try {
         SSPSelfServiceQueueHandler.addOperationToQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), unlockAccount);
         if (!com.manageengine.adssp.server.util.UserUtil.isUserLockedOut((String)userDetails.get("DOMAIN_NAME"), loginId, (String)userDetails.get("USER_DN"))) {
            throw new ADSSPException(getS("adssp.reset_unlock.accounts.unlock_acc.error_not_locked"));
         }

         ADHandler.unlockUser(loginId, updateInAllDCs, userDetails);
      } catch (NativeException var7) {
         throw new ADSSPException(var7.getExceptionMsg());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), unlockAccount);
      }
   }

   public static Boolean isUserAccountDisabled(String loginName, String domainName) {
      Boolean ret = false;

      try {
         String[] props = new String[]{"userAccountControl"};
         Properties p = UserUtil.getUserObjectDetails(loginName, domainName, props);
         if (!p.isEmpty()) {
            Long uAC = Long.parseLong((String)p.get("userAccountControl")) & 2L;
            if (uAC == 2L) {
               ret = true;
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ret;
   }

   public static Boolean isUserAccountExpired(String loginName, String domainName) {
      Boolean ret = false;

      try {
         String[] props = new String[]{"accountExpires"};
         Properties p = UserUtil.getUserObjectDetails(loginName, domainName, props);
         if (!p.isEmpty()) {
            Long accExpTime = Long.parseLong((String)p.get("accountExpires"));
            Long curTime = CommonUtil.getFileTimeFromSystemTime(System.currentTimeMillis());
            if (accExpTime != 0L && accExpTime != Long.MAX_VALUE && accExpTime <= curTime) {
               ret = true;
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return ret;
   }

   public static Boolean isUserPasswordExpired(Properties userObjProp, String domainName, Long loginId) {
      Boolean ret = false;

      try {
         Long pwdExpireTime = 0L;
         if (!userObjProp.isEmpty()) {
            Long pwdNeverExpire = 65536L;
            Long uACFlag = Long.valueOf(userObjProp.get("userAccountControl") + "");
            if ((uACFlag & pwdNeverExpire) == pwdNeverExpire) {
               return false;
            }

            String resPSO = (String)userObjProp.get("msDS-ResultantPSO");
            ArrayList pso = null;
            if (resPSO != null) {
               pso = new ArrayList();
               pso.add(resPSO);
               DomainAction.addPwdSettingObjects(domainName, loginId);
            }

            String pwdLSStr = (String)userObjProp.get("pwdLastSet");
            Long pwdLastSet = !pwdLSStr.equals("0") ? CommonUtil.getTimeForPwdProp(Long.parseLong(pwdLSStr)) : 0L;
            long maxPwdDays = CustomPolicyUtil.getMaxPwdAge(pso, domainName);
            if (maxPwdDays != 0L && pwdLastSet != 0L) {
               pwdExpireTime = pwdLastSet + maxPwdDays;
               Long systemtime = System.currentTimeMillis();
               logger.log(Level.INFO, "pwdExpireDate " + new Date(pwdExpireTime) + " : systemDate " + new Date(systemtime));
               if (TimeZoneUtil.dateCompare(pwdExpireTime, systemtime) < 0) {
                  ret = true;
               }
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return ret;
   }

   public static Boolean isUserPasswordExpired(String loginName, String domainName) {
      Boolean ret = false;

      try {
         if (getPwdExpireDays(loginName, domainName) < 0L) {
            ret = true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return ret;
   }

   public static Boolean isUserLogonPermitted(Properties p) {
      Boolean isPermitted = false;

      try {
         Long curTime = System.currentTimeMillis();
         String dateOfWeek = new SimpleDateFormat("E").format(new Date(curTime));
         int hourInDay = Integer.parseInt(new SimpleDateFormat("k").format(new Date(curTime)));
         if (!p.isEmpty()) {
            String logonHours = (String)p.get("logonHours");
            if (!logonHours.equalsIgnoreCase("-") && !logonHours.equalsIgnoreCase("ffffffffffffffffffffffffffffffffffffffffff")) {
               String[] days = new String[]{"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
               int[] hours = new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24};
               int[] dayByte = new int[]{
                  41,
                  40,
                  1,
                  0,
                  3,
                  2,
                  5,
                  4,
                  7,
                  6,
                  9,
                  8,
                  11,
                  10,
                  13,
                  12,
                  15,
                  14,
                  17,
                  16,
                  19,
                  18,
                  21,
                  20,
                  23,
                  22,
                  25,
                  24,
                  27,
                  26,
                  29,
                  28,
                  31,
                  30,
                  33,
                  32,
                  35,
                  34,
                  37,
                  36,
                  39,
                  38,
                  41
               };
               int bytes = 0;
               int k = 3;

               for (int daysCount = 0; daysCount < days.length; daysCount++) {
                  for (int hoursCount = 0; hoursCount < hours.length; hoursCount++) {
                     if (k == 4) {
                        bytes++;
                        k = 0;
                     }

                     char c = logonHours.charAt(dayByte[bytes]);
                     int t = Character.digit(c, 16);
                     BigDecimal d = new BigDecimal(2);
                     BigDecimal d1 = d.pow(k++);
                     String day = days[daysCount];
                     int hour = hours[hoursCount];
                     if (day.equals(dateOfWeek) && hour == hourInDay) {
                        isPermitted = (t & d1.byteValue()) == d1.byteValue();
                        logger.log(Level.INFO, days[daysCount] + " - " + hours[hoursCount] + " : " + isPermitted);
                        return isPermitted;
                     }
                  }
               }
            } else {
               isPermitted = true;
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return isPermitted;
   }

   public static Long getPwdExpireDays(String loginName, String domainName) {
      Long days = 0L;

      try {
         String[] props = new String[]{"pwdLastSet", "msDS-ResultantPSO"};
         Properties p = UserUtil.getUserObjectDetails(loginName, domainName, props);
         if (!p.isEmpty()) {
            String resPSO = (String)p.get("msDS-ResultantPSO");
            ArrayList pso = null;
            if (resPSO != null) {
               pso = new ArrayList();
               pso.add(resPSO);
            }

            String pwdLSStr = (String)p.get("pwdLastSet");
            Long pwdLastSet = !pwdLSStr.equals("0") ? CommonUtil.getNoOfDays(Long.parseLong(pwdLSStr)) : 0L;
            long maxPwdDays = CustomPolicyUtil.getMaxPwdAge(pso, domainName) / 86400000L;
            if (maxPwdDays != 0L && pwdLastSet != 0L) {
               days = maxPwdDays - pwdLastSet;
            }

            logger.log(Level.INFO, "pwdLastSet = " + pwdLastSet + ". maxPwdDays = " + maxPwdDays + ". Soon-to-Expire in  = " + days);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return days;
   }

   public static Boolean isUserAccountActive(HttpServletRequest request, Properties p) {
      Boolean ret = true;

      try {
         Long systemTime = System.currentTimeMillis();
         Long previousDay = TimeZoneUtil.getDateInMillis(new Date(systemTime), -1);
         Long curTime = CommonUtil.getFileTimeFromSystemTime(previousDay);
         String lockOutTimeS = (String)p.get("lockoutTime");
         String lockOutDuration = (String)p.get("lockoutDuration");
         Long lockOutTime = lockOutTimeS != null && !lockOutTimeS.equals("") ? Long.parseLong(lockOutTimeS) : 0L;
         Long duration = lockOutDuration != null && !lockOutDuration.equals("") ? Long.parseLong(lockOutDuration) : 0L;
         Long accExpTime = Long.parseLong((String)p.get("accountExpires"));
         Long uAC = Long.parseLong((String)p.get("userAccountControl")) & 2L;
         Long pwdLastSet = Long.parseLong((String)p.get("pwdLastSet"));
         if (lockOutTime == 0L || duration != 0L && (curTime < lockOutTime || curTime >= lockOutTime + duration)) {
            if (accExpTime != 0L && accExpTime != Long.MAX_VALUE && accExpTime <= curTime) {
               logger.log(Level.INFO, "Account Expired - accExpTime : " + accExpTime + " : current time : " + curTime);
               request.setAttribute("login_status", "adssp.login.common.error.acc_has_expired");
               ret = false;
            } else if (uAC == 2L) {
               logger.log(Level.INFO, "Account Expired - uAC : " + uAC);
               request.setAttribute("login_status", "adssp.login.common.error.acc_has_disabled");
               ret = false;
            } else if (pwdLastSet != 0L && p.get("logonHours") != null && !isUserLogonPermitted(p)) {
               logger.log(Level.INFO, "The user account is restricted");
               request.setAttribute("login_status", "adssp.login.common.error.acc_has_restricted");
               ret = false;
            }
         } else {
            logger.log(Level.INFO, "Account Lock Test - Lock Duration : " + duration + " : current time : " + curTime);
            request.setAttribute("login_status", "adssp.login.common.error.acc_has_locked");
            ret = false;
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return ret;
   }

   public static Long getUserId(Long loginId) throws Exception {
      Criteria crit = new Criteria(new Column("AaaLogin", "LOGIN_ID"), loginId, 0, false);
      Long authorizedId = null;
      DataObject obj = CommonUtil.getPersistence().get("AaaLogin", crit);
      if (!obj.isEmpty()) {
         Row r = obj.getFirstRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      }

      return authorizedId;
   }

   public static Long getUserId(String samAccountName, String domainName) throws Exception {
      Long authorizedId = null;
      Criteria crit = new Criteria(new Column("AaaLogin", "NAME"), samAccountName, 0, false);
      crit = crit.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0));
      DataObject obj = CommonUtil.getPersistence().get("AaaLogin", crit);
      if (obj.isEmpty()) {
         ADMPUserHandler.addDomainUser(samAccountName, domainName);
         DataObject accountDO = ADAuthHandler.getAccountDO(samAccountName, domainName, "System");
         Row r = accountDO.getRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      } else {
         Row r = obj.getFirstRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      }

      return authorizedId;
   }

   private static String getS(String s) {
      return s;
   }

   public static boolean isPSSLimitExceeded(String samAccountName, String domain, String auditType, Long policyId) {
      long endtime = 0L;
      long startime = 0L;
      long preventRpUaLimit = 0L;
      int preventRpUaDays = 0;
      int preventRpUa = 0;
      boolean ret = false;

      try {
         Calendar cal = Calendar.getInstance();
         Criteria crit = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), policyId, 0);
         DataObject d = DataAccess.get("SSPBlocking", crit);
         if (!d.isEmpty()) {
            Row r = d.getRow("SSPBlocking");
            preventRpUa = Integer.parseInt(r.get("PREVENT_RU").toString());
            if (auditType.equals("reset") && (preventRpUa & 2) == 2) {
               preventRpUaLimit = Long.parseLong(r.get("PREVENT_RP_LIMIT").toString());
               preventRpUaDays = Integer.parseInt(r.get("PREVENT_RP_DAYS").toString());
            } else if (auditType.equals("unlock") && (preventRpUa & 4) == 4) {
               preventRpUaLimit = Long.parseLong(r.get("PREVENT_UA_LIMIT").toString());
               preventRpUaDays = Integer.parseInt(r.get("PREVENT_UA_DAYS").toString());
            }

            if (preventRpUaLimit > 0L && preventRpUaDays > 0) {
               endtime = cal.getTimeInMillis();
               cal.add(5, -preventRpUaDays + 1);
               cal.set(11, 0);
               cal.set(12, 0);
               cal.set(13, 0);
               cal.set(14, 0);
               startime = cal.getTimeInMillis();
               Long userId = getUserId(samAccountName, domain);
               Map countQueryMap = new HashMap();
               countQueryMap.put("domain", domain);
               countQueryMap.put("startTime", startime);
               countQueryMap.put("endTime", endtime);
               countQueryMap.put("userId", userId);
               new QueryGeneratorFactory();
               AuditQueryGenerator cntObj = QueryGeneratorFactory.getInstance();
               long cnt = cntObj.getResetUnlockCount(countQueryMap, auditType);
               if (cnt >= preventRpUaLimit) {
                  ret = true;
               }
            }
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      }

      return ret;
   }

   public static JSONObject preValidateAgent(HttpServletRequest request) {
      JSONObject result = new JSONObject();
      Boolean isDCAvailable = true;
      Boolean isUserRestricted = false;
      String objectGUID = null;

      try {
         String userAgent = request.getHeader("User-Agent");
         String domainName = "PwdSyncAgent".equalsIgnoreCase(userAgent)
            ? request.getParameter("domainName")
            : (!StringUtil.isEmpty(request.getParameter("domainName")) ? request.getParameter("domainName") : request.getParameter("domain"));
         String loginName = request.getParameter("loginName");
         if (userAgent.equalsIgnoreCase("ADSSPClientSoftware")) {
            domainName = domainName.replaceAll(" ", "+");
            loginName = loginName.replaceAll(" ", "+");
            byte[] decodedDomain = Base64.decodeBase64(domainName);
            domainName = new String(decodedDomain);
            byte[] decodedName = Base64.decodeBase64(loginName);
            loginName = new String(decodedName);
         }

         if ("PwdSyncAgent".equalsIgnoreCase(userAgent)) {
            long version = request.getHeader("version") != null ? Long.parseLong(request.getHeader("version").replace(".", "")) : 0L;
            if (version >= 21L) {
               loginName = loginName.replaceAll(" ", "+");
               byte[] decodedName = Base64.decodeBase64(loginName);
               loginName = new String(decodedName);
            }
         }

         result.put("DOMAIN_NAME", domainName);
         if (loginName.contains("@") || loginName.contains("\\")) {
            Hashtable h = UserUtil.getLogonNameFromUPN(loginName, domainName);
            loginName = (String)h.get("userName");
            domainName = (String)h.get("domainName");
         }

         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         domainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : "";
         if (!ADHandler.CheckServerStatus(domainName, new Long(1L))) {
            isDCAvailable = false;
         }

         if (domainName != null && domainName != "") {
            objectGUID = UserUtil.getReqUserAttribute(loginName, domainName, "OBJECT_GUID");
         }

         if (PolicyHandler.isUserRestricted(objectGUID)) {
            isUserRestricted = true;
         }

         if (isDCAvailable && !isUserRestricted) {
            Hashtable h = PolicyHandler.checkPermission(domainName, loginName);
            Long policyId = (Long)h.get("policyId");
            result.put("POLICY_ID", policyId);
         }

         result.put("LOGIN_NAME", loginName);
         result.put("DC_STATUS", isDCAvailable);
         result.put("IS_USER_RESTRICTED", isUserRestricted);
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return result;
   }

   static {
      try {
         SSPR_MFA_SUPPORTED_AUTHS_MAP.put(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, new HashMap<String, Object>() {
            {
               this.put("Windows", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "6.11");
                  }
               });
               this.put("macOS", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "false");
                  }
               });
               this.put("Linux", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "false");
                  }
               });
            }
         });
         SSPR_MFA_SUPPORTED_AUTHS_MAP.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, new HashMap<String, Object>() {
            {
               this.put("Windows", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "6.13");
                  }
               });
               this.put("macOS", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
               this.put("Linux", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
            }
         });
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "SelfServiceHandler :: SSPR_MFA_SUPPORTED_AUTHS_MAP - Exception", (Throwable)var1);
      }
   }
}
