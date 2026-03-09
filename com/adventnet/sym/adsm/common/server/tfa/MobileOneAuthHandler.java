package com.adventnet.sym.adsm.common.server.tfa;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class MobileOneAuthHandler {
   public static final String SSPPCMOBILEONEAUTH = "SSPPolicyVsOneAuthModes";
   public static final String SSPMOBILEONEAUTH = "SSPMobileOneAuthEnrollment";
   public static final String SSPMOBILEONEAUTHMODES = "SSPMobileOneAuthModes";
   public static final String SSPMOBILEONEAUTHBUFFER = "SSPMobileOneAuthBuffer";
   public static final String SUCCESS = "success";
   public static final String ERROR = "error";
   public static final String FAIL = "fail";
   public static final String DENY = "deny";
   public static final String LATER = "later";
   public static final long PUSH_NOTIFICATION_ID = 64L;
   public static final long FINGERPRINT_ID = 128L;
   public static final long QR_CODE_ID = 256L;
   public static final long TOTP_ID = 512L;
   public static final String PUSH_NOTIFICATION_AUTH = "PUSH_NOTIFICATION_AUTH";
   public static final String FINGER_PRINT_AUTH = "FINGER_PRINT_AUTH";
   public static final String QR_CODE_AUTH = "QR_CODE_AUTH";
   public static final String TOTP_AUTH = "TOTP_AUTH";
   public static final int TOTP_CODE_LENTH = 6;
   public static Long[] modeIds = new Long[]{64L, 128L, 256L, 512L};
   public static String[] modeNames = new String[]{"PUSH_NOTIFICATION_AUTH", "FINGER_PRINT_AUTH", "QR_CODE_AUTH", "TOTP_AUTH"};
   private static Logger logger = Logger.getLogger(MobileOneAuthHandler.class.getName());

   public static JSONArray getOneAuthProps() {
      JSONArray oneAuthProps = new JSONArray();

      try {
         for (int i = 0; i < modeNames.length; i++) {
            JSONObject mode = new JSONObject();
            mode.put("MODE_ID", modeIds[i]);
            mode.put("MODE_NAME", modeNames[i]);
            oneAuthProps.put(mode);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return oneAuthProps;
   }

   private static boolean isPowerOfTwo(long number) {
      return number == 0L || (number & -number) == number;
   }

   public static String getModeName(Long modeId) {
      try {
         JSONArray oneAuthProps = getOneAuthProps();

         for (int i = 0; i < oneAuthProps.length(); i++) {
            JSONObject mode = oneAuthProps.getJSONObject(i);
            Long _modeId = mode.getLong("MODE_ID");
            if (_modeId.equals(modeId)) {
               return mode.optString("MODE_NAME", null);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static Long getModeId(String modeNameVal) {
      try {
         JSONArray oneAuthProps = getOneAuthProps();

         for (int i = 0; i < oneAuthProps.length(); i++) {
            JSONObject mode = oneAuthProps.getJSONObject(i);
            String modeName = mode.optString("MODE_NAME", null);
            if (modeName.equals(modeNameVal)) {
               return mode.getLong("MODE_ID");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return 0L;
   }

   public static long getModePos(Long modeIdValue) {
      return isPowerOfTwo(modeIdValue) ? Long.toBinaryString(modeIdValue).length() - 1 : 0L;
   }

   public static String getBitValue(long flagPos, long bitValue) {
      return (bitValue >> (int)flagPos & 1L) == 0L ? "0" : "1";
   }

   public static boolean isModeBitSet(Long enrolledValue, Long modeId) {
      return (enrolledValue & 1L << (int)getModePos(modeId)) != 0L;
   }

   public static String getUniqueToken() {
      try {
         String uniqueToken = UUID.randomUUID().toString();
         return uniqueToken.replaceAll("-", "");
      } catch (Exception var1) {
         var1.printStackTrace();
         return null;
      }
   }

   public static JSONObject getMobileAppAuthRegValues(HttpServletRequest request, Long loginId, boolean checkNativeApp) {
      JSONObject mobileAppAuthReg = new JSONObject();

      try {
         Long enrolledValues = getOneAuthEnrolledModes(request, loginId, checkNativeApp);

         for (int i = 0; i < modeNames.length; i++) {
            boolean isModeEnrolled = (enrolledValues & modeIds[i]) == modeIds[i];
            mobileAppAuthReg.put(modeNames[i], String.valueOf(isModeEnrolled));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return mobileAppAuthReg;
   }

   public static JSONObject getMobileAppAuthRegValues(Long loginId) {
      return getMobileAppAuthRegValues(null, loginId, false);
   }

   public static JSONObject getMobileAppAuthRegValues(HttpServletRequest request, Long loginId) {
      return getMobileAppAuthRegValues(request, loginId, false);
   }

   public static long getOneAuthEnrolledModes(HttpServletRequest request, Long loginId) {
      return getOneAuthEnrolledModes(request, loginId, false);
   }

   public static long getOneAuthEnrolledModes(HttpServletRequest request, Long loginId, boolean checkNativeApp) {
      Long enrolledValue = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         if (checkNativeApp && MobileUtil.isNativeApp(request)) {
            String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
            cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long bitValue = (Long)r.get("ENROLLED_MODES");
               enrolledValue = enrolledValue | bitValue;
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception occurred :: " + var9.getMessage(), (Throwable)var9);
      }

      return enrolledValue;
   }

   public static boolean isFingerprintSet(Long bitValue) {
      return (bitValue & 128L) == 128L;
   }

   public static boolean isPushNotificationSet(Long bitValue) {
      return (bitValue & 64L) == 64L;
   }

   public static boolean isQRCodeSet(Long bitValue) {
      return (bitValue & 256L) == 256L;
   }

   public static boolean isTOTPSet(Long bitValue) {
      return (bitValue & 512L) == 512L;
   }

   public static ArrayList getPushEnrolledDeviceList(Long loginId) {
      ArrayList pushEnrolledDeviceList = new ArrayList();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String deviceId = (String)row.get("DEVICE_ID");
               Long enrolledValue = (Long)row.get("ENROLLED_MODES");
               if (isPushNotificationSet(enrolledValue)) {
                  pushEnrolledDeviceList.add(deviceId);
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return pushEnrolledDeviceList;
   }

   public static ArrayList getPushEnrolledDevice(String oneAuthToken) {
      ArrayList pushEnrolledDeviceList = new ArrayList();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String deviceId = (String)row.get("DEVICE_ID");
               Long enrolledValue = (Long)row.get("ENROLLED_MODES");
               if (isPushNotificationSet(enrolledValue)) {
                  pushEnrolledDeviceList.add(deviceId);
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return pushEnrolledDeviceList;
   }

   public static void handleOneAuthResult(HttpServletRequest request) {
      try {
         String requestID = request.getParameter("REQUEST_ID");
         String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
         String result = request.getParameter("RESULT");
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestID, 0);
         Criteria uniquetokenCrit = new Criteria(Column.getColumn("SSPMobileOneAuthBuffer", "UNIQUE_TOKEN"), oneAuthUniqueToken, 12);
         cri = cri.and(uniquetokenCrit);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               String status = (String)row.get("STATUS");
               String s = (String)row.get("UNIQUE_TOKEN");

               for (String token : new ArrayList<>(Arrays.asList(s.split(",")))) {
                  if (token.equals(oneAuthUniqueToken) && status == null) {
                     row.set("STATUS", result);
                     dataObject.updateRow(row);
                     CommonUtil.getPersistence().update(dataObject);
                  }
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception occurred :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static boolean verifyTotpCode(String secretKey, String code, Long time, String crypto, int noDigits) {
      long timeUnit = time / 1000L / 30L;
      secretKey = secretKey.toUpperCase();
      byte[] secretBytes = secretKey.getBytes();
      long _code = Long.parseLong(code);

      for (int i = -5; i <= 5; i++) {
         long gCode = getCode(secretBytes, timeUnit + i, crypto, noDigits);
         if (gCode == _code) {
            return true;
         }
      }

      return false;
   }

   private static long power(long a, long b) {
      if (b == 0L) {
         return 1L;
      } else if (b == 1L) {
         return a;
      } else {
         return b % 2L == 0L ? power(a * a, b / 2L) : a * power(a * a, b / 2L);
      }
   }

   private static long getCode(byte[] secret, long timeUnit, String crypto, int noDigits) {
      try {
         ByteBuffer buffer = ByteBuffer.allocate(8).putLong(timeUnit);
         byte[] timeBytes = buffer.array();
         Mac hmac = Mac.getInstance(crypto);
         SecretKeySpec macKey = new SecretKeySpec(secret, "RAW");
         hmac.init(macKey);
         byte[] hash = hmac.doFinal(timeBytes);
         int offset = hash[hash.length - 1] & 15;
         long truncatedHash = hash[offset] & 127;

         for (int i = 1; i < 4; i++) {
            truncatedHash <<= 8;
            truncatedHash |= hash[offset + i] & 255;
         }

         return truncatedHash % power(10L, noDigits);
      } catch (Exception var14) {
         var14.printStackTrace();
         return 0L;
      }
   }

   public static String getStatusForRequest(String requestId) {
      String status = null;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               status = (String)row.get("STATUS");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return status;
   }

   public static String getStatusFromBuffer(String requestId) {
      String status = null;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               status = (String)row.get("STATUS");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return status;
   }

   public static void deleteQRImage(String imageName) {
      String imageDir = System.getProperty("server.home")
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "temp"
         + File.separator
         + "mfa"
         + File.separator;
      String imageNam = imageName + ".png";
      String imagePath = imageDir + imageNam;

      try {
         File file = new File(imagePath);
         if (file.isFile() && FileUtil.isWritePermitted(file.getCanonicalPath(), WHITE_LISTED_FILE_PATHS.MOBILE_MFA)) {
            file.delete();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static int getRequestCount(String oneAuthUniqueToken, Long loginId) {
      int requestCount = 0;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String oneAuthTokens = (String)row.get("UNIQUE_TOKEN");
               String status = (String)row.get("STATUS");
               Long expiryTime = (Long)row.get("EXPIRY_TIME");
               Long modeId = (Long)row.get("MODE_ID");
               String modeName = getModeName(modeId);
               String pushStatus = (String)row.get("PUSH_STATUS");
               boolean skipCount = false;
               boolean isRequestExpired = isRequestExpired(expiryTime);
               if (modeName.equals("PUSH_NOTIFICATION_AUTH") && (pushStatus == null || pushStatus.equals("fail"))) {
                  skipCount = true;
               }

               if (!skipCount && oneAuthTokens.contains(oneAuthUniqueToken) && !isRequestExpired && status == null) {
                  requestCount++;
               }
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return requestCount;
   }

   public static void disenrollPushForUser(Long loginId) {
      try {
         boolean deleteUser = false;
         JSONObject mobileAppAuth = getMobileAppAuthRegValues(loginId);
         boolean isPushEnrolled = mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true");
         if (!isPushEnrolled) {
            Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
            DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("SSPUserPropertyMap");
               if (it.hasNext()) {
                  Row row = (Row)it.next();
                  Long enrollmentType = (Long)row.get("ENROLLMENT_TYPE");
                  enrollmentType = enrollmentType - 256L;
                  row.set("ENROLLMENT_TYPE", enrollmentType);
                  if (enrollmentType.equals(0L)) {
                     deleteUser = true;
                  }

                  obj.updateRow(row);
               }
            }

            if (deleteUser) {
               Criteria cri = new Criteria(new Column("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
               CommonUtil.getPersistence().delete(cri);
            } else {
               CommonUtil.getPersistenceLite().update(obj);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void disenrollForPushNotification(String deviceId) {
      Long loginId = null;
      Long enrolledValue = null;
      String oneAuthUniqueToken = null;
      boolean deleteEnrollment = false;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), deviceId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               loginId = (Long)row.get("USER_LOGIN_ID");
               oneAuthUniqueToken = (String)row.get("UNIQUE_TOKEN");
               enrolledValue = (Long)row.get("ENROLLED_MODES");
               enrolledValue = enrolledValue & ~(1L << (int)getModePos(64L));
               row.set("ENROLLED_MODES", enrolledValue);
               if (enrolledValue.equals(0L)) {
                  deleteEnrollment = true;
               }

               dataObject.updateRow(row);
            }
         }

         if (deleteEnrollment) {
            removeOldEnrollment(deviceId);
         } else {
            CommonUtil.getPersistence().update(dataObject);
         }

         disenrollPushForUser(loginId);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static Long getRowNumber(String requestId) {
      Long rowNumber = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               rowNumber = (Long)row.get("REQUEST_NUMBER");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return rowNumber;
   }

   public static Long getLoginIDForDeviceID(String deviceId) {
      Long loginId = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), deviceId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               loginId = (Long)row.get("USER_LOGIN_ID");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return loginId;
   }

   public static Long getEnrolledValuesForDevice(String deviceId) {
      Long enrolledValues = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), deviceId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               enrolledValues = (Long)row.get("ENROLLED_MODES");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return enrolledValues;
   }

   public static Long getLoginIDForDevice(String oneAuthUniqueToken) {
      Long loginId = 0L;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               loginId = (Long)row.get("USER_LOGIN_ID");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return loginId;
   }

   public static boolean isMobileAppAuthEnabled() {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), APCModuleHandler.getModuleId("ID_VERIFICATIONS"), 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", cri);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long enabledBitValues = (Long)r.get("FLAG_BIT_VALS");
               if (isPushNotificationSet(enabledBitValues)
                  || isFingerprintSet(enabledBitValues)
                  || isQRCodeSet(enabledBitValues)
                  || isTOTPSet(enabledBitValues)) {
                  return true;
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static boolean isMobileAuthenticatorEnabled(HttpServletRequest request, Long loginId) {
      boolean isMobileAuthEnabled = false;

      try {
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         if (!domainDetails.isEmpty()) {
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String logonName = domainDetails.getProperty("LOGIN_NAME");
            Hashtable policyHash = PolicyHandler.checkPermission(domainName, logonName);
            Long policyId = (Long)policyHash.get("policyId");
            JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "ID_VERIFICATIONS");
            long oneAuthEnrolledModes = getOneAuthEnrolledModes(request, loginId);
            JSONObject json2 = APCModuleHandler.getModuleFlagValue(oneAuthEnrolledModes, policyId, "ID_VERIFICATIONS");
            boolean isPushEnabled = json.optString("PUSH_NOTIFICATION_AUTH", null).equals("1") && json2.optString("PUSH_NOTIFICATION_AUTH", null).equals("1");
            boolean isFPEnabled = json.optString("FINGER_PRINT_AUTH", null).equals("1") && json2.optString("FINGER_PRINT_AUTH", null).equals("1");
            boolean isQREnabled = json.optString("QR_CODE_AUTH", null).equals("1") && json2.optString("QR_CODE_AUTH", null).equals("1");
            boolean isTotpEnabled = json.optString("TOTP_AUTH", null).equals("1") && json2.optString("TOTP_AUTH", null).equals("1");
            boolean isPolicyEnabled = EnrollmentHandler.isEnrollmentEnabledForMobileAuth(policyId, loginId);
            isMobileAuthEnabled = (isPushEnabled || isFPEnabled || isQREnabled || isTotpEnabled) && isPolicyEnabled;
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return isMobileAuthEnabled;
   }

   public static List<String> getUniqueTokenList(Long modeId, Long loginId) {
      List<String> uniqueList = new ArrayList<>();

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long enrolledModes = (Long)row.get("ENROLLED_MODES");
               boolean isModeSet = isModeBitSet(enrolledModes, modeId);
               if (isModeSet) {
                  uniqueList.add((String)row.get("UNIQUE_TOKEN"));
               }
            }

            return uniqueList;
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return uniqueList;
   }

   public static void updateExpiryTime(String requestID, int sessionTime) {
      try {
         Long sessionTimeinMillis = (long)(sessionTime * 60 * 1000);
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestID, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long expiryTime = System.currentTimeMillis() + sessionTimeinMillis;
               row.set("EXPIRY_TIME", expiryTime);
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static String updateBuffer(String oneAuthToken, Long modeId, Long loginId, int sessionTime) {
      String uniqueId = null;

      try {
         String uniqueTokens = null;
         uniqueId = UUID.randomUUID().toString();
         List<String> tokenList = getUniqueTokenList(modeId, loginId);
         Long maxRefNum = getMaxReferenceNumber();
         if (oneAuthToken != null && !oneAuthToken.equals("") && tokenList.contains(oneAuthToken)) {
            uniqueTokens = oneAuthToken;
         } else {
            uniqueTokens = tokenList.toString();
         }

         Long sessionTimeinMillis = (long)(sessionTime * 60 * 1000);
         Long expiryTime = System.currentTimeMillis() + sessionTimeinMillis;
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPMobileOneAuthBuffer");
         row.set("REQUEST_ID", uniqueId);
         row.set("REQUEST_NUMBER", maxRefNum + 1L);
         row.set("MODE_ID", modeId);
         row.set("UNIQUE_TOKEN", uniqueTokens);
         row.set("USER_LOGIN_ID", loginId);
         row.set("EXPIRY_TIME", expiryTime);
         row.set("PUSH_STATUS", "fail");
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return uniqueId;
   }

   public static Long getMaxReferenceNumber() {
      Long maxReferenceNum = 0L;

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long refNum = (Long)row.get("REQUEST_NUMBER");
               if (refNum > maxReferenceNum) {
                  maxReferenceNum = refNum;
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return maxReferenceNum;
   }

   public static String updateBuffer(Long modeId, Long loginId, int sessionTime) {
      String uniqueId = null;

      try {
         Long maxRefNum = getMaxReferenceNumber();
         uniqueId = UUID.randomUUID().toString();
         String uniqueTokens = getUniqueTokenList(modeId, loginId).toString();
         Long sessionTimeinMillis = (long)(sessionTime * 60 * 1000);
         Long expiryTime = System.currentTimeMillis() + sessionTimeinMillis;
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPMobileOneAuthBuffer");
         row.set("REQUEST_ID", uniqueId);
         row.set("REQUEST_NUMBER", maxRefNum + 1L);
         row.set("MODE_ID", modeId);
         row.set("UNIQUE_TOKEN", uniqueTokens);
         row.set("USER_LOGIN_ID", loginId);
         row.set("EXPIRY_TIME", expiryTime);
         row.set("PUSH_STATUS", "fail");
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return uniqueId;
   }

   public static boolean isRequestExpired(long expiryTime) {
      long currentTime = System.currentTimeMillis();
      return currentTime > expiryTime;
   }

   public static void deleteExpiredRequest(List<String> expiredReqList) {
      try {
         for (String id : expiredReqList) {
            deleteRequest(id);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static JSONObject getModeDetailsFromBuffer(String uniqueToken, Long mobileAppAuthId) {
      try {
         JSONObject response = new JSONObject();
         ArrayList<String> expiredReqIds = new ArrayList<>();
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String uniqueTokens = (String)row.get("UNIQUE_TOKEN");
               Long expiryTime = (Long)row.get("EXPIRY_TIME");
               boolean requestExpired = isRequestExpired(expiryTime);
               if (requestExpired) {
                  String requestId = (String)row.get("REQUEST_ID");
                  expiredReqIds.add(requestId);
               }

               String status = (String)row.get("STATUS");
               if (uniqueTokens.contains(uniqueToken) && !requestExpired && status == null) {
                  Long modeId = (Long)row.get("MODE_ID");
                  if (mobileAppAuthId == null || mobileAppAuthId != null && mobileAppAuthId.equals(modeId)) {
                     String requestID = (String)row.get("REQUEST_ID");
                     String modeName = getModeName(modeId);
                     String pushStatus = (String)row.get("PUSH_STATUS");
                     if (!modeName.equals("PUSH_NOTIFICATION_AUTH")
                        || modeName.equals("PUSH_NOTIFICATION_AUTH") && pushStatus != null && pushStatus.equals("success")) {
                        response.put("REQUEST_ROW_COUNT", row.get("REQUEST_NUMBER"));
                        response.put("REQUEST_ID", requestID);
                        response.put("MODE_NAME", modeName);
                        return response;
                     }
                  }
               }
            }
         }

         if (expiredReqIds.size() > 0) {
            deleteExpiredRequest(expiredReqIds);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return null;
   }

   public static String getPushStatusFromBuffer(String uniqueToken) {
      String pushStatus = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String uniqueTokens = (String)row.get("UNIQUE_TOKEN");
               Long expiryTime = (Long)row.get("EXPIRY_TIME");
               String status = (String)row.get("STATUS");
               boolean requestExpired = isRequestExpired(expiryTime);
               if (uniqueTokens.contains(uniqueToken) && !requestExpired && status == null) {
                  pushStatus = (String)row.get("PUSH_STATUS");
                  if (pushStatus.equals("success")) {
                     break;
                  }
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return pushStatus;
   }

   public static JSONObject getModeFromBuffer(String uniqueToken, String modeName) {
      return modeName != null && !modeName.equals("")
         ? getModeDetailsFromBuffer(uniqueToken, getModeId(modeName))
         : getModeDetailsFromBuffer(uniqueToken, null);
   }

   public static Long getPolicyId(String uniqueToken) {
      Long policyId = null;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), uniqueToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPMobileOneAuthEnrollment");
            Long userLoginId = (Long)row.get("USER_LOGIN_ID");
            Properties domainDetails = ADAuthHandler.getLoginUserDetails(userLoginId);
            if (!domainDetails.isEmpty()) {
               String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
               String logonName = domainDetails.getProperty("LOGIN_NAME");
               Hashtable policyHash = PolicyHandler.checkPermission(domainName, logonName);
               policyId = (Long)policyHash.get("policyId");
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return policyId;
   }

   public static Long getLoginId(String uniqueToken) {
      Long userLoginId = null;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), uniqueToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPMobileOneAuthEnrollment");
            userLoginId = (Long)row.get("USER_LOGIN_ID");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return userLoginId;
   }

   public static JSONObject getModeFromBuffer(String uniqueToken) {
      return getModeDetailsFromBuffer(uniqueToken, null);
   }

   public static void setPushNotificationStatus(String requestId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("PUSH_STATUS", "success");
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static boolean isRequestAvailable(String requestId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static void deleteStatus(String requestId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthBuffer", "REQUEST_ID"), requestId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthBuffer", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthBuffer");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("STATUS", null);
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void deleteOneAuthRecord(String tableName, String columnName, String columnValue) {
      try {
         Criteria cri = new Criteria(new Column(tableName, columnName), columnValue, 0);
         CommonUtil.getPersistence().delete(cri);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void deleteRequest(String requestId) {
      deleteOneAuthRecord("SSPMobileOneAuthBuffer", "REQUEST_ID", requestId);
      deleteQRImage(requestId);
   }

   public static void removeOldEnrollment(String deviceId) {
      deleteOneAuthRecord("SSPMobileOneAuthEnrollment", "DEVICE_ID", deviceId);
   }

   public static void checkOneAuthEnrollment(Long loginId, String devcieUniqueId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), devcieUniqueId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long _loginId = (Long)row.get("USER_LOGIN_ID");
               if (!_loginId.equals(loginId)) {
                  Long enrolledValues = (Long)row.get("ENROLLED_MODES");
                  removeOldEnrollment(devcieUniqueId);
                  removeOneAuthEnrollment(_loginId, enrolledValues);
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void disenrollMobileOneAuth(ArrayList disEnrollmentList, Long loginId) {
      boolean deleteUser = false;

      try {
         JSONObject mobileAppAuth = getMobileAppAuthRegValues(loginId);
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPUserPropertyMap");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long enrollmentType = (Long)row.get("ENROLLMENT_TYPE");
               if (disEnrollmentList.contains("PUSH_NOTIFICATION_AUTH") && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType & -257L;
               }

               if (disEnrollmentList.contains("FINGER_PRINT_AUTH") && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType & -513L;
               }

               if (disEnrollmentList.contains("QR_CODE_AUTH") && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType & -1025L;
               }

               if (disEnrollmentList.contains("TOTP_AUTH") && mobileAppAuth.optString("TOTP_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType & -2049L;
               }

               row.set("ENROLLMENT_TYPE", enrollmentType);
               if (enrollmentType.equals(0L)) {
                  deleteUser = true;
               }

               obj.updateRow(row);
            }

            if (deleteUser) {
               Criteria cri = new Criteria(new Column("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
               CommonUtil.getPersistence().delete(cri);
            } else {
               CommonUtil.getPersistenceLite().update(obj);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void removeOneAuthEnrollment(Long loginId, Long enrolledValueInDevice) {
      try {
         boolean deleteUser = false;
         JSONObject mobileAppAuth = getMobileAppAuthRegValues(loginId);
         Criteria c = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPUserPropertyMap", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPUserPropertyMap");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               Long enrollmentType = (Long)row.get("ENROLLMENT_TYPE");
               if (isPushNotificationSet(enrolledValueInDevice) && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType - 256L;
               }

               if (isFingerprintSet(enrolledValueInDevice) && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType - 512L;
               }

               if (isQRCodeSet(enrolledValueInDevice) && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType - 1024L;
               }

               if (isTOTPSet(enrolledValueInDevice) && mobileAppAuth.optString("TOTP_AUTH", null).equals("false")) {
                  enrollmentType = enrollmentType - 2048L;
               }

               row.set("ENROLLMENT_TYPE", enrollmentType);
               if (enrollmentType.equals(0L)) {
                  deleteUser = true;
               }

               obj.updateRow(row);
            }

            if (deleteUser) {
               Criteria cri = new Criteria(new Column("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
               CommonUtil.getPersistence().delete(cri);
            } else {
               CommonUtil.getPersistenceLite().update(obj);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static boolean checkOneAuthTokenExist(String oneAuthToken) {
      boolean isOneAuthTokenExist = false;

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthToken, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            isOneAuthTokenExist = true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isOneAuthTokenExist;
   }

   public static ArrayList convertList(ArrayList idList) {
      boolean isPush = idList.indexOf(IdentityVerifyHandler.PN_VERIFICATION_ID) != -1;
      boolean isFP = idList.indexOf(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID) != -1;
      boolean isQR = idList.indexOf(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID) != -1;
      boolean isTotp = idList.indexOf(IdentityVerifyHandler.TOTP_VERIFICATION_ID) != -1;
      boolean isOneAuth = isPush || isFP || isQR || isTotp;
      idList.remove(IdentityVerifyHandler.PN_VERIFICATION_ID);
      idList.remove(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID);
      idList.remove(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID);
      idList.remove(IdentityVerifyHandler.TOTP_VERIFICATION_ID);
      if (isOneAuth) {
         idList.add(IdentityVerifyHandler.PN_VERIFICATION_ID);
      }

      return idList;
   }

   public static boolean isOneAuthTokenValid(String oneAuthToken, String deviceId) {
      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthToken, 0);
         cri = cri.and(new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), deviceId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return false;
   }

   public static void convertIdentityDetails(JSONObject identityDetails, HttpServletRequest request) {
      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Long pushId = IdentityVerifyHandler.PN_VERIFICATION_ID;
         Long fpId = IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID;
         Long qrId = IdentityVerifyHandler.QR_CODE_VERIFICATION_ID;
         Long totpId = IdentityVerifyHandler.TOTP_VERIFICATION_ID;
         String mobileAppAuth = rb.getString("adssp.enrollment.mobile_one_auth.heading");
         Long priority = 11L;
         Long verifId = 7L;
         Long pushP = 0L;
         Long fpP = 0L;
         Long qrP = 0L;
         Long totpP = 0L;
         boolean isMandatory = false;
         boolean pushM = false;
         boolean fpM = false;
         boolean qrM = false;
         boolean totpM = false;
         Iterator iterator = identityDetails.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            JSONObject jsonProp = (JSONObject)identityDetails.get(key);
            Long identityID = (Long)jsonProp.get("VERIFICATION_ID");
            if (identityID.equals(pushId)) {
               if (jsonProp.has("PRIORITY")) {
                  pushP = (Long)jsonProp.get("PRIORITY");
                  priority = Math.min(priority, pushP);
               }

               pushM = jsonProp.has("IS_MANDATORY") && (Boolean)jsonProp.get("IS_MANDATORY");
            } else if (identityID.equals(fpId)) {
               if (jsonProp.has("PRIORITY")) {
                  fpP = (Long)jsonProp.get("PRIORITY");
                  priority = Math.min(priority, fpP);
               }

               fpM = jsonProp.has("IS_MANDATORY") && (Boolean)jsonProp.get("IS_MANDATORY");
            } else if (identityID.equals(qrId)) {
               if (jsonProp.has("PRIORITY")) {
                  qrP = (Long)jsonProp.get("PRIORITY");
                  priority = Math.min(priority, qrP);
               }

               qrM = jsonProp.has("IS_MANDATORY") && (Boolean)jsonProp.get("IS_MANDATORY");
            } else if (identityID.equals(totpId)) {
               if (jsonProp.has("PRIORITY")) {
                  totpP = (Long)jsonProp.get("PRIORITY");
                  priority = Math.min(priority, totpP);
               }

               totpM = jsonProp.has("IS_MANDATORY") && (Boolean)jsonProp.get("IS_MANDATORY");
            }
         }

         isMandatory = pushM || fpM || qrM || totpM;
         JSONObject oneAuth = new JSONObject();
         oneAuth.put("VERIFICATION_DISPLAY_NAME", mobileAppAuth);
         oneAuth.put("PRIORITY", priority);
         oneAuth.put("IS_MANDATORY", isMandatory);
         oneAuth.put("VERIFICATION_ID", verifId);
         if (!pushP.equals(0L)) {
            identityDetails.remove(String.valueOf(pushP));
         }

         if (!fpP.equals(0L)) {
            identityDetails.remove(String.valueOf(fpP));
         }

         if (!qrP.equals(0L)) {
            identityDetails.remove(String.valueOf(qrP));
         }

         if (!totpP.equals(0L)) {
            identityDetails.remove(String.valueOf(totpP));
         }

         identityDetails.put(Long.toString(priority), oneAuth);
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   public static ArrayList convertEnrollList(ArrayList enrollList, ArrayList mandatoryList) {
      boolean isPushE = enrollList.indexOf(IdentityVerifyHandler.PN_VERIFICATION_ID) != -1;
      boolean isFPE = enrollList.indexOf(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID) != -1;
      boolean isQRE = enrollList.indexOf(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID) != -1;
      boolean isTotpE = enrollList.indexOf(IdentityVerifyHandler.TOTP_VERIFICATION_ID) != -1;
      boolean isPushM = mandatoryList.indexOf(IdentityVerifyHandler.PN_VERIFICATION_ID) != -1;
      boolean isFPM = mandatoryList.indexOf(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID) != -1;
      boolean isQRM = mandatoryList.indexOf(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID) != -1;
      boolean isTOTPM = mandatoryList.indexOf(IdentityVerifyHandler.TOTP_VERIFICATION_ID) != -1;
      enrollList.remove(IdentityVerifyHandler.PN_VERIFICATION_ID);
      enrollList.remove(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID);
      enrollList.remove(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID);
      enrollList.remove(IdentityVerifyHandler.TOTP_VERIFICATION_ID);
      boolean isOneAuth = false;
      if (!isPushM && !isFPM && !isQRM && !isTOTPM) {
         isOneAuth = isPushE || isFPE || isQRE || isTotpE;
      } else {
         isOneAuth = (!isPushM || isPushE) && (!isFPM || isFPE) && (!isQRM || isQRE) && (!isTOTPM || isTotpE);
      }

      if (isOneAuth) {
         enrollList.add(IdentityVerifyHandler.PN_VERIFICATION_ID);
      }

      return enrollList;
   }

   public static void addPushNotificationAudit(JSONObject pushJSON) {
      try {
         if (pushJSON != null) {
            Hashtable notificationProps = new Hashtable();
            notificationProps.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.mfa_notificaiton");
            notificationProps.put("NOTIFICATION_FROM", "MFA_NOTIFICATION");
            String returnValue = pushJSON.get("STATUS") + "";
            if (returnValue.equals("success")) {
               JSONArray notifiedUserList = pushJSON.getJSONArray("DELIVERY_DETAILS");
               EnrollmentNotifyHandler.auditProcess(notifiedUserList, notificationProps);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static int getTOTPCodeLength(Long policyId) {
      int totpLength = 8;

      try {
         totpLength = IdentityVerifyHandler.getVerificationCodeLength(policyId);
         if (totpLength <= 0 || totpLength > 10) {
            totpLength = 8;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return totpLength;
   }

   public static void setMobileOneAuthDetails(HttpServletRequest request, JSONObject jObject) throws Exception {
      boolean oneAuthTokenExists = true;
      String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
      boolean isHomePropsCall = request.getAttribute("homePropsAPICall") != null && request.getAttribute("homePropsAPICall").equals("true");
      if (!checkOneAuthTokenExist(oneAuthUniqueToken) && !isHomePropsCall) {
         oneAuthTokenExists = false;
         jObject.put("ONE_AUTH_UNIQUE_TOKEN", "");
      }

      boolean isMobileAuthEnabled = false;
      int mobileAppAuthReqCount = 0;
      if (!StringUtil.isEmpty(oneAuthUniqueToken) && oneAuthTokenExists) {
         Long loginID = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         if (request.getAttribute("homePropsAPICall") != null && request.getAttribute("homePropsAPICall").equals("true")) {
            loginID = getLoginIDForDevice(oneAuthUniqueToken);
         }

         if (loginID != null) {
            isMobileAuthEnabled = isMobileAuthenticatorEnabled(request, loginID);
            mobileAppAuthReqCount = getRequestCount(oneAuthUniqueToken, loginID);
         }
      }

      jObject.put("MOBILE_APP_AUTH_REQ_COUNT", mobileAppAuthReqCount);
      jObject.put("IS_MOBILE_APP_AUTH_ENABLED", isMobileAuthEnabled);
   }

   public static String getOneAuthTokenForDevice(String deviceID) {
      String oneAuthUniqueToken = "";

      try {
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "DEVICE_ID"), deviceID, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPMobileOneAuthEnrollment", cri, new SSPPersistenceBean[0]);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPMobileOneAuthEnrollment");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               oneAuthUniqueToken = (String)row.get("UNIQUE_TOKEN");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception occurred :: " + var6.getMessage(), (Throwable)var6);
      }

      return oneAuthUniqueToken;
   }

   public static void validateAndSetOneAuthTokenDetails(HttpServletRequest request) throws Exception {
      String oneAuthUniqueToken = "";

      try {
         if (com.manageengine.adssp.server.mobile.MobileUtil.isOneAuthTokenHashSupportedNativeApp(request)) {
            String deviceID = request.getParameter("DEVICE_ID");
            String clientHash = request.getParameter("ONE_AUTH_UNIQUE_TOKEN");
            if (deviceID != null && clientHash != null) {
               oneAuthUniqueToken = validateAndGetOneAuthToken(request);
            }
         } else {
            if (!ADSSPPersUtil.getSymParamInBool("IGNORE_ONE_AUTH_TOKEN_HASHING")) {
               logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken : Please update the mobile app.");
               throw new Exception("UNAUTHORIZED_ACCESS");
            }

            oneAuthUniqueToken = request.getParameter("ONE_AUTH_UNIQUE_TOKEN");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception occurred :: " + var7.getMessage(), (Throwable)var7);
      } finally {
         request.setAttribute("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
      }
   }

   public static String validateAndGetOneAuthToken(HttpServletRequest request) throws Exception {
      String oneAuthUniqueToken;
      try {
         if (com.manageengine.adssp.server.mobile.MobileUtil.isOneAuthTokenHashSupportedNativeApp(request)) {
            String deviceID = request.getParameter("DEVICE_ID");
            String clientHash = request.getParameter("ONE_AUTH_UNIQUE_TOKEN");
            if (StringUtil.isEmpty(deviceID)) {
               throw new Exception("NULL_DEVICE_ID");
            }

            if (StringUtil.isEmpty(clientHash)) {
               throw new Exception("NULL_CLIENT_HASH");
            }

            deviceID = StringUtil.base64Decode(deviceID);
            request.setAttribute("DEVICE_ID", deviceID);
            String hashData = buildHashData(request);
            oneAuthUniqueToken = getOneAuthTokenForDevice(deviceID);
            if (!StringUtil.isEmpty(oneAuthUniqueToken)) {
               String serverHash = SecurityHandler.getHMACHash(oneAuthUniqueToken, hashData, "HmacSHA256");
               if (StringUtil.isEmpty(serverHash)) {
                  logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken : unable to construct server hash.");
                  throw new Exception("SERVER_HASH_ERROR");
               }

               if (!clientHash.equals(Base64.encodeBase64String(serverHash.getBytes()))) {
                  logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken : Client hash and Server hash mismatch.");
                  throw new Exception("HASH_MISMATCH");
               }
            }
         } else {
            if (!ADSSPPersUtil.getSymParamInBool("IGNORE_ONE_AUTH_TOKEN_HASHING")) {
               logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken : Please update the mobile app.");
               throw new Exception("UNAUTHORIZED_ACCESS");
            }

            oneAuthUniqueToken = request.getParameter("ONE_AUTH_UNIQUE_TOKEN");
         }
      } catch (Exception var6) {
         oneAuthUniqueToken = null;
         if (!var6.getMessage().equalsIgnoreCase("NULL_DEVICE_ID") && !var6.getMessage().equalsIgnoreCase("NULL_CLIENT_HASH")) {
            request.setAttribute("MAPP_ONE_AUTH_HASH_VALIDATION_RESULT", "HASH_MISMATCH");
            logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken " + var6.getMessage());
         } else {
            logger.log(Level.SEVERE, "MobileOneAuthHandler :: validateAndGetOneAuthToken " + var6.getMessage());
            oneAuthUniqueToken = "";
         }

         if (var6.getMessage().equalsIgnoreCase("UNAUTHORIZED_ACCESS")) {
            throw new Exception("UNAUTHORIZED_ACCESS");
         }
      }

      return oneAuthUniqueToken;
   }

   public static String buildHashData(HttpServletRequest request) throws Exception {
      StringBuilder apiRequestData = new StringBuilder();
      String contentType = request.getHeader("Content-Type");
      if (!StringUtil.isEmpty(contentType) && "application/x-www-form-urlencoded".equalsIgnoreCase(contentType)) {
         String date = request.getHeader("idm-date");
         if (!StringUtil.isEmpty(date)) {
            SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
            rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dateObj = rfc2822DateFormat.parse(date);
            long timeDelay = Math.abs(new Date().getTime() - dateObj.getTime());
            if (timeDelay >= 90000L) {
               logger.log(
                  Level.WARNING,
                  "MobileOneAuthHandler :: buildHashData : Time varies more than 90 seconds : Replay attack or earlier request or invalid time settings at the client"
               );
               throw new Exception("AUTH_FAILED");
            } else {
               apiRequestData.append(date);
               apiRequestData.append(request.getMethod());
               apiRequestData.append(request.getParameter("DEVICE_ID"));
               String apiURI = SecurityUtil.getNormalizedURI(request.getRequestURI());
               String parentAPIURI = (String)request.getAttribute("javax.servlet.forward.request_uri");
               String contextPath = request.getContextPath();
               if (!StringUtil.isEmpty(contextPath) && apiURI.contains(contextPath)) {
                  logger.log(Level.INFO, "MobileOneAuthHandler :: contextPath : " + contextPath);
                  apiURI = apiURI.replace(contextPath, "");
               }

               if (apiURI == null) {
                  throw new Exception("URI_NOT_ALLOWED");
               } else {
                  if (parentAPIURI != null) {
                     if (!StringUtil.isEmpty(parentAPIURI) && parentAPIURI.contains(contextPath)) {
                        logger.log(Level.INFO, "MobileOneAuthHandler :: contextPath : " + contextPath);
                        parentAPIURI = parentAPIURI.replace(contextPath, "");
                     }

                     if (!apiURI.equals(parentAPIURI)) {
                        apiRequestData.append(parentAPIURI);
                     } else {
                        apiRequestData.append(apiURI);
                     }
                  } else {
                     apiRequestData.append(apiURI);
                  }

                  return apiRequestData.toString();
               }
            }
         } else {
            logger.log(Level.WARNING, "MobileOneAuthHandler :: buildHashData : Invalid Date header");
            throw new Exception("INVALID_AUTH_REQUEST_DATA");
         }
      } else {
         logger.log(Level.WARNING, "MobileOneAuthHandler :: buildHashData : Invalid Content-Type header");
         throw new Exception("INVALID_AUTH_REQUEST_DATA");
      }
   }
}
