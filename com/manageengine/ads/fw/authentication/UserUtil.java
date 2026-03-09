package com.manageengine.ads.fw.authentication;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import org.json.JSONArray;
import org.json.JSONObject;

public class UserUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean isValidUserAccount(String loginName, String domainName) throws Exception {
      if (isUserDisabled(loginName, domainName)) {
         throw new Exception("ads.login.common.error.acc_has_disabled");
      } else if (isUserLockedOut(loginName, domainName)) {
         throw new Exception("ads.login.common.error.acc_has_locked");
      } else if (isUserAccountExpired(loginName, domainName)) {
         throw new Exception("ads.login.common.error.acc_has_expired");
      } else if (!isUserLogonPermitted(loginName, domainName)) {
         throw new Exception("ads.login.common.error.acc_has_restricted");
      } else if (isUserPasswordExpired(loginName, domainName)) {
         throw new Exception("ads.login.common.error.pwd_expired");
      } else if (isUserMustChangePassword(loginName, domainName)) {
         throw new Exception("ads.login.common.error.user_must_change_pwd");
      } else {
         return true;
      }
   }

   public static boolean isUserDisabled(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("userAccountControl"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return isUserDisabled(userProperties);
   }

   public static boolean isUserLockedOut(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("lockoutTime", "lockoutDuration"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return isUserLockedOut(userProperties);
   }

   public static boolean isUserAccountExpired(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("accountExpires"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return isUserAccountExpired(userProperties);
   }

   public static boolean isUserLogonPermitted(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("logonHours"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return !isUserLogonPermitted(userProperties);
   }

   public static boolean isUserPasswordExpired(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("userAccountControl", "msDS-ResultantPSO", "pwdLastSet"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return isUserPasswordExpired(userProperties, domainName);
   }

   public static boolean isUserMustChangePassword(String loginName, String domainName) {
      Properties userProperties = null;

      try {
         ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("userAccountControl", "pwdLastSet"));
         userProperties = getUserProperties(loginName, domainName, attributeList);
         if (userProperties == null) {
            throw new Exception("ads.login.common.error.unable_to_fetch_user_details");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Error in getting User Status");
      }

      return isUserMustChangePassword(userProperties);
   }

   public static Properties getUserProperties(String loginName, String domainName, ArrayList attributeList) {
      Properties userProperties = null;

      try {
         Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domainName);
         String ldapQuery = ADSNativeHandler.createUserSearchQuery(loginName, CommonUtil.getLoginAttributes());
         ArrayList userDetails = ADSNativeHandler.getObjectsWithOutListener(
            domainProperties, domainProperties.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, ldapQuery
         );
         if (userDetails.size() > 0) {
            userProperties = (Properties)userDetails.get(0);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Error in getting User Attributes From AD" + var7.getMessage());
      }

      return userProperties;
   }

   public static boolean isValidUserAccount(Properties userProperties, String domainName) throws Exception {
      boolean ret = true;
      if (isUserDisabled(userProperties)) {
         throw new Exception("ads.login.common.error.acc_has_disabled");
      } else if (isUserLockedOut(userProperties)) {
         throw new Exception("ads.login.common.error.acc_has_locked");
      } else if (isUserAccountExpired(userProperties)) {
         throw new Exception("ads.login.common.error.acc_has_expired");
      } else if (!isUserLogonPermitted(userProperties)) {
         throw new Exception("ads.login.common.error.acc_has_restricted");
      } else if (isUserPasswordExpired(userProperties, domainName)) {
         throw new Exception("ads.login.common.error.pwd_expired");
      } else if (isUserMustChangePassword(userProperties)) {
         throw new Exception("ads.login.common.error.user_must_change_pwd");
      } else {
         return ret;
      }
   }

   public static boolean isUserDisabled(Properties userProperties) {
      boolean result = false;

      try {
         Long uAC = Long.parseLong((String)((ArrayList)userProperties.get("userAccountControl")).get(0)) & 2L;
         if (uAC == 2L) {
            result = true;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception Occurs on isUserDisabled Method  : " + var3.getMessage());
      }

      return result;
   }

   public static boolean isUserLockedOut(Properties userProperties) {
      boolean lockedOut = false;

      try {
         ArrayList list = (ArrayList)userProperties.get("lockoutTime");
         ArrayList durationList = (ArrayList)userProperties.get("lockoutDuration");
         long currTime = System.currentTimeMillis();
         long currentTime = TimeUtil.getFileTimeFromSystemTime(new Long(currTime));
         if (list != null && list.size() != 0) {
            long lockOutTime = Long.parseLong((String)list.get(0));
            long duration = 0L;
            out.log(Level.INFO, "Account Lock Test - lockOutTime : " + lockOutTime);
            if (lockOutTime != 0L) {
               if (durationList != null && durationList.size() != 0) {
                  duration = Long.parseLong((String)durationList.get(0));
               }

               out.log(Level.INFO, "Account Lock Test - Lock Duration : " + duration + " : current time : " + currentTime);
               if (duration == 0L || currentTime >= lockOutTime && currentTime < lockOutTime + duration) {
                  lockedOut = true;
               }
            }
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception Occured on isUserLockedOut method : " + var12.getMessage());
      }

      return lockedOut;
   }

   public static Boolean isUserAccountExpired(Properties userProperties) {
      Boolean ret = false;

      try {
         Long accExpTime = Long.parseLong((String)((ArrayList)userProperties.get("accountExpires")).get(0));
         Long curTime = TimeUtil.getFileTimeFromSystemTime(System.currentTimeMillis());
         if (accExpTime != 0L && accExpTime != Long.MAX_VALUE && accExpTime <= curTime) {
            ret = true;
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception Occurs on isUserAccountExpired method : " + var4.getMessage());
      }

      return ret;
   }

   public static Boolean isUserLogonPermitted(Properties userProperties) {
      Boolean isPermitted = false;

      try {
         Long curTime = System.currentTimeMillis();
         String dateOfWeek = new SimpleDateFormat("E").format(new Date(curTime));
         int hourInDay = Integer.parseInt(new SimpleDateFormat("k").format(new Date(curTime)));
         String logonHours = userProperties.get("logonHours") != null ? (String)((ArrayList)userProperties.get("logonHours")).get(0) : "-";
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
                     out.log(Level.INFO, days[daysCount] + " - " + hours[hoursCount] + " : " + isPermitted);
                     return isPermitted;
                  }
               }
            }
         } else {
            isPermitted = true;
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return isPermitted;
   }

   public static Boolean isUserPasswordExpired(Properties userProperties, String domainName) {
      Boolean ret = false;

      try {
         Long pwdExpireTime = 0L;
         Long pwdNeverExpire = 65536L;
         Long uACFlag = Long.parseLong((String)((ArrayList)userProperties.get("userAccountControl")).get(0));
         if ((uACFlag & pwdNeverExpire) == pwdNeverExpire) {
            return false;
         }

         String resPSO = (String)((ArrayList)userProperties.get("msDS-ResultantPSO")).get(0);
         Properties passwordPolicy = null;
         ArrayList passwordPolicies = new ArrayList();
         if (resPSO != null) {
            passwordPolicies = ADSNativeHandler.getPasswordSettingObjects(ADSDomainHandler.getDomainCredentialValues(domainName));
         } else {
            passwordPolicy = ADSNativeHandler.getPasswordPolicy(ADSDomainHandler.getDomainCredentialValues(domainName));
            passwordPolicies.add(passwordPolicy);
         }

         String pwdLSStr = (String)((ArrayList)userProperties.get("pwdLastSet")).get(0);
         Long pwdLastSet = !pwdLSStr.equals("0") ? TimeUtil.getTimeForPwdProp(Long.parseLong(pwdLSStr)) : 0L;
         long maxPwdDays = getMaximumPasswordAge(passwordPolicies, resPSO);
         if (maxPwdDays != 0L && pwdLastSet != 0L) {
            pwdExpireTime = pwdLastSet + maxPwdDays;
            Long systemtime = System.currentTimeMillis();
            out.log(Level.INFO, "pwdExpireDate " + new Date(pwdExpireTime) + " : systemDate " + new Date(systemtime));
            if (TimeUtil.dateCompare(pwdExpireTime, systemtime) < 0) {
               ret = true;
            }
         }
      } catch (Exception var14) {
         out.log(Level.INFO, "Error Occured ON getting Password Status : " + var14.getMessage());
      }

      return ret;
   }

   public static boolean isUserMustChangePassword(Properties userProperties) {
      boolean ret = false;
      Long uACFlag = Long.parseLong((String)((ArrayList)userProperties.get("userAccountControl")).get(0));
      String pwdLSStr = (String)((ArrayList)userProperties.get("pwdLastSet")).get(0);
      Long pwdLastSet = !pwdLSStr.equals("0") ? TimeUtil.getTimeForPwdProp(Long.parseLong(pwdLSStr)) : 0L;
      int ADS_UF_DONT_EXPIRE_PASSWD = 65536;
      if ((uACFlag & ADS_UF_DONT_EXPIRE_PASSWD) != ADS_UF_DONT_EXPIRE_PASSWD && pwdLastSet == 0L) {
         ret = true;
      }

      return ret;
   }

   private static long getMaximumPasswordAge(ArrayList passwordPolicies, String resPSO) {
      Long maxPwdAge = 0L;
      if (resPSO == null) {
         maxPwdAge = Long.parseLong(((Properties)passwordPolicies.get(0)).getProperty("maxPwdAge"));
         TimeUnit.DAYS.toMillis(maxPwdAge);
      } else {
         for (int i = 0; i < passwordPolicies.size(); i++) {
            Properties p = (Properties)passwordPolicies.get(i);
            if (((String)((ArrayList)p.get("distinguishedName")).get(0)).equals(resPSO)) {
               maxPwdAge = Long.parseLong((String)((ArrayList)p.get("msDS-MaximumPasswordAge")).get(0));
               maxPwdAge = -1L * maxPwdAge;
               if (maxPwdAge != Long.MIN_VALUE) {
                  maxPwdAge = maxPwdAge / 10000L;
               } else if (maxPwdAge == Long.MIN_VALUE) {
                  maxPwdAge = 0L;
               }
               break;
            }
         }
      }

      return maxPwdAge;
   }

   public static JSONObject getUserDetailsFromAD(String loginName, JSONArray domainList) throws Exception {
      ArrayList loginAttributes = CommonUtil.getLoginAttributes();
      return getUserDetailsFromAD(loginName, loginAttributes, domainList);
   }

   public static JSONObject getUserDetailsFromAD(String loginName, ArrayList loginAttributes, JSONArray domainList) throws Exception {
      ArrayList<String> attributeList = new ArrayList<>(Arrays.asList("sAMAccountName"));
      return getUserDetailsFromAD(loginName, loginAttributes, domainList, attributeList);
   }

   public static JSONObject getUserDetailsFromAD(String loginName, ArrayList loginAttributes, JSONArray domainList, ArrayList attributeList) throws Exception {
      new ArrayList();
      JSONObject userProps = new JSONObject();
      String domainName = null;

      try {
         String searchString = ADSNativeHandler.createUserSearchQuery(loginName, loginAttributes);

         for (int i = 0; i < domainList.length(); i++) {
            String domain = domainList.getJSONObject(i).optString("DOMAIN_NAME", null);
            Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domain);
            List userDetails = null;

            try {
               userDetails = ADSNativeHandler.getObjectsWithOutListener(
                  domainProperties, domainProperties.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString
               );
            } catch (Exception var12) {
               out.log(Level.INFO, "Error in fetching domain details" + var12.getMessage());
            }

            if (userDetails != null && userDetails.size() != 0) {
               if (userDetails.size() > 1) {
                  throw new LoginException("ads_admin_multiple_account_matched");
               }

               userProps.put("domainName", domain);
               userProps.putOpt("userDetails", userDetails);
               break;
            }
         }

         return userProps;
      } catch (Exception var13) {
         out.log(Level.INFO, "Error in fetching user details from AD " + var13.getMessage());
         throw new LoginException(var13.getMessage());
      }
   }
}
