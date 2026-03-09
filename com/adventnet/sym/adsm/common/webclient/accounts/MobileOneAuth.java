package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.ads.fw.mobile.pushnotification.SendPushNotification;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class MobileOneAuth implements PSSConstants {
   public static ArrayList validateFingerprint(HttpServletRequest request, DynaValidatorForm bean) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String status = null;
         String requestID = null;
         boolean isFingerprintValid = false;
         if (MobileUtil.isNativeApp(request)) {
            requestID = request.getParameter("REQUEST_ID");
            status = request.getParameter("RESULT");
         } else {
            requestID = (String)session.getAttribute("REQUEST_ID");
            status = MobileOneAuthHandler.getStatusForRequest(requestID);
         }

         isFingerprintValid = status.equalsIgnoreCase("SUCCESS");
         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isFingerprintValid, "audit.action.mobile_app_auth.finger_print", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("statusMessage", statusMsg);
            if (requestID != null) {
               MobileOneAuthHandler.deleteRequest(requestID);
               session.removeAttribute("REQUEST_ID");
            }

            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (isFingerprintValid) {
            forwardList = checkForAutoGenPwd(bean, request, forwardList);
            forwardList.remove(0);
            if (requestID != null) {
               MobileOneAuthHandler.deleteRequest(requestID);
               session.removeAttribute("REQUEST_ID");
            }
         } else {
            request.setAttribute("status", "error");
            if (status.equalsIgnoreCase("deny")) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.finger_print_deny");
               if (requestID != null) {
                  MobileOneAuthHandler.deleteRequest(requestID);
                  session.removeAttribute("REQUEST_ID");
               }

               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            if (status.equalsIgnoreCase("later")) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.mobile_one_auth.too_many_failures");
               if (requestID != null) {
                  MobileOneAuthHandler.deleteRequest(requestID);
                  session.removeAttribute("REQUEST_ID");
               }

               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            if (status.equalsIgnoreCase("disable")) {
               request.setAttribute("statusMessage", "adssp.mobile.enrollment.touch_id.not_available");
               if (requestID != null) {
                  MobileOneAuthHandler.deleteRequest(requestID);
                  session.removeAttribute("REQUEST_ID");
               }

               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.finger_print_fail");
            if (requestID != null) {
               MobileOneAuthHandler.deleteStatus(requestID);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return forwardList;
   }

   public static ArrayList validatePushNotification(HttpServletRequest request, DynaValidatorForm bean) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String status = null;
         String requestID = null;
         String pushStatus = request.getParameter("isPushSuccess");
         if (pushStatus != null && pushStatus.equals("false")) {
            session.removeAttribute("REQUEST_ID");
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.push_notification.device_fail");
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (MobileUtil.isNativeApp(request)) {
            requestID = request.getParameter("REQUEST_ID");
            status = request.getParameter("RESULT");
         } else {
            requestID = (String)session.getAttribute("REQUEST_ID");
            status = MobileOneAuthHandler.getStatusForRequest(requestID);
         }

         boolean isPushValid = status.equalsIgnoreCase("SUCCESS");
         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isPushValid, "audit.action.mobile_app_auth.push", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("statusMessage", statusMsg);
            MobileOneAuthHandler.deleteRequest(requestID);
            session.removeAttribute("REQUEST_ID");
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (isPushValid) {
            forwardList = checkForAutoGenPwd(bean, request, forwardList);
            forwardList.remove(0);
            MobileOneAuthHandler.deleteRequest(requestID);
            session.removeAttribute("REQUEST_ID");
         } else {
            request.setAttribute("status", "error");
            if (status.equals("deny")) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.push_notification_denied");
               MobileOneAuthHandler.deleteRequest(requestID);
               session.removeAttribute("REQUEST_ID");
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.push_notification_fail");
            MobileOneAuthHandler.deleteStatus(requestID);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return forwardList;
   }

   public static ArrayList validateQRCode(HttpServletRequest request, DynaValidatorForm bean) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String requestID = (String)session.getAttribute("REQUEST_ID");
         String code = (String)session.getAttribute("OneAuthCode");
         String status = MobileOneAuthHandler.getStatusForRequest(requestID);
         boolean isQRValid = status.equalsIgnoreCase(code);
         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isQRValid, "audit.action.mobile_app_auth.qr_code", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("statusMessage", statusMsg);
            MobileOneAuthHandler.deleteRequest(requestID);
            session.removeAttribute("REQUEST_ID");
            session.removeAttribute("OneAuthCode");
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (isQRValid) {
            forwardList = checkForAutoGenPwd(bean, request, forwardList);
            forwardList.remove(0);
            MobileOneAuthHandler.deleteRequest(requestID);
            session.removeAttribute("REQUEST_ID");
            session.removeAttribute("OneAuthCode");
         } else {
            request.setAttribute("status", "error");
            if (status.equals("deny")) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.qr_code_denied");
               MobileOneAuthHandler.deleteRequest(requestID);
               session.removeAttribute("REQUEST_ID");
               session.removeAttribute("OneAuthCode");
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.qr_code_fail");
            MobileOneAuthHandler.deleteStatus(requestID);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return forwardList;
   }

   public static ArrayList validateTotp(HttpServletRequest request, DynaValidatorForm bean) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         String requestID = (String)session.getAttribute("REQUEST_ID");
         String status = MobileOneAuthHandler.getStatusForRequest(requestID);
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_TOTP"));
         if (captcha != 1L && status == null && !ValidationUtil.validateCaptcha(request, session)) {
            return forwardList;
         }

         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String secretKey = "";
         String enteredCode = "";
         Long time = 0L;
         if (status == null) {
            secretKey = requestID.replaceAll("-", "");
            enteredCode = request.getParameter("CONFIRMATION_CODE");
            time = System.currentTimeMillis();
         }

         boolean isValidCode = false;
         if (status == null) {
            isValidCode = MobileOneAuthHandler.verifyTotpCode(secretKey, enteredCode, time, "HmacSHA1", MobileOneAuthHandler.getTOTPCodeLength(policyId));
         }

         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isValidCode, "audit.action.mobile_app_auth.totp", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("statusMessage", statusMsg);
            MobileOneAuthHandler.deleteRequest((String)session.getAttribute("REQUEST_ID"));
            session.removeAttribute("REQUEST_ID");
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         if (isValidCode) {
            forwardList = checkForAutoGenPwd(bean, request, forwardList);
            forwardList.remove(0);
            MobileOneAuthHandler.deleteRequest((String)session.getAttribute("REQUEST_ID"));
            session.removeAttribute("REQUEST_ID");
         } else {
            request.setAttribute("status", "error");
            if (status != null && status.equals("deny")) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.totp_denied");
               MobileOneAuthHandler.deleteRequest(requestID);
               session.removeAttribute("REQUEST_ID");
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               return ValidationUtil.getForwardPage(isGina, operation);
            }

            String statusMessage = !prop.get("STATUS") ? (String)prop.get("statusMsg") : "adssp.reset_unlock.accounts.status_msg.totp.enter_valid_ver_code";
            if (statusMessage.equals("adssp.reset_unlock.accounts.status_msg.enter_valid_ver_code")) {
               statusMessage = "adssp.reset_unlock.accounts.status_msg.totp.enter_valid_ver_code";
            }

            request.setAttribute("statusMessage", statusMessage);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return forwardList;
   }

   public static ArrayList checkForAutoGenPwd(DynaValidatorForm bean, HttpServletRequest request, ArrayList forwardList) {
      try {
         ArrayList colNames = new ArrayList();
         String operation = (String)bean.get("OPERATION");
         Long policyId = (Long)bean.get("POLICY_ID");
         long loginId = (Long)bean.get("LOGIN_ID");
         colNames.add("SEND_AUTO_GEN_PWD");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
         if (operation.equals("reset") && sendAutoGenPwd.equals("1") && forwardList.get(1).equals("ResetPassword")) {
            String status = ValidationUtil.sendAutoGenPwd(request, bean);
            MFAUtil.resetBlockCount(policyId, loginId);
            if (status.equalsIgnoreCase("success")) {
               forwardList.remove("ResetPassword");
               ValidationUtil.resetBean(bean, operation);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return forwardList;
   }

   public static JSONObject getMobileAppAuthRegValues(HttpServletRequest request, Long loginId) {
      JSONObject mobileAppAuthReg = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);

      try {
         boolean isMobileSite = MobileUtil.isMobile(request);
         boolean isNativeApp = MobileUtil.isNativeApp(request);
         if (isMobileSite || isNativeApp) {
            mobileAppAuthReg.put("QR_CODE_AUTH", "false");
            mobileAppAuthReg.put("TOTP_AUTH", "false");
            if (isMobileSite) {
               mobileAppAuthReg.put("PUSH_NOTIFICATION_AUTH", "false");
               mobileAppAuthReg.put("FINGER_PRINT_AUTH", "false");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return mobileAppAuthReg;
   }

   public static boolean sendPushNotification(HttpServletRequest request, DynaValidatorForm bean) {
      boolean isPushSuccess = false;

      try {
         HttpSession session = request.getSession();
         long loginId = (Long)bean.get("LOGIN_ID");
         String domain = (String)bean.get("DOMAIN_NAME");
         String operation = (String)bean.get("OPERATION");
         String userName = (String)bean.get("USERNAME");
         String timerStr = bean.getString("SESSION_EXPIRY_TIME");
         String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
         int timer = new Integer(timerStr);
         String uniqueId = null;
         uniqueId = MobileOneAuthHandler.updateBuffer(64L, loginId, timer);
         session.setAttribute("REQUEST_ID", uniqueId);
         List<String> tokenList = MobileOneAuthHandler.getUniqueTokenList(64L, loginId);
         new ArrayList();
         ArrayList mobUserList;
         int notificationId;
         if (!StringUtil.isEmpty(oneAuthUniqueToken) && tokenList.contains(oneAuthUniqueToken)) {
            mobUserList = MobileOneAuthHandler.getPushEnrolledDevice(oneAuthUniqueToken);
            notificationId = 512;
         } else {
            mobUserList = MobileOneAuthHandler.getPushEnrolledDeviceList(loginId);
            notificationId = 8;
         }

         JSONObject customAttribs = new JSONObject();
         customAttribs.put("NA", notificationId);
         Hashtable domainDetails = DomainHandler.getConfiguredDomains();
         String domainDisplayName = "";
         Enumeration enumer = domainDetails.keys();

         while (enumer.hasMoreElements()) {
            String distinName = (String)enumer.nextElement();
            Properties p = (Properties)domainDetails.get(distinName);
            String domainName = p.getProperty("DOMAIN_NAME");
            String domainDispName = p.getProperty("DOMAIN_DISPLAY_NAME");
            if (domainName.equals(domain)) {
               domainDisplayName = domainDispName;
            }
         }

         if (domainDisplayName == null || domainDisplayName.equals("")) {
            domainDisplayName = domain;
         }

         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String pushNotificationText = "";
         pushNotificationText = rb.getString("adssp.reset_unlock.accounts.mobile_one_auth.push_notification.reset.mssg");
         String subject = rb.getString("adssp.common.text.reset_password");
         if (operation.equalsIgnoreCase("unlock")) {
            subject = rb.getString("adssp.common.text.unlock");
            pushNotificationText = rb.getString("adssp.reset_unlock.accounts.mobile_one_auth.push_notification.unlock.mssg");
         }

         pushNotificationText = pushNotificationText.replaceAll("%sAMAccountName%", userName);
         pushNotificationText = pushNotificationText.replaceAll("%domainDisplayName%", domainDisplayName);
         pushNotificationText = pushNotificationText.replaceAll("%domainName%", domain);
         pushNotificationText = pushNotificationText.replaceAll("%dateTime%", TimeZoneUtil.getPresentDateTime(request, 1L));
         DataObject accountDO = ADAuthHandler.getAccountDO(userName, domain, "System");
         Row aaaUser = accountDO.getRow("AaaUser");
         String displayName = (String)aaaUser.get("DISPLAY_NAME");
         String fullName = (String)aaaUser.get("FULL_NAME");
         String ipAddress = CommonUtil.getIPAddress(request);
         Map hostDetails = (HashMap)CommonUtil.getHostDetails(request, ipAddress);
         String hostName = (String)hostDetails.get("host");
         ipAddress = (String)hostDetails.get("ip");
         displayName = displayName == null ? "" : displayName;
         fullName = fullName == null ? "" : fullName;
         ipAddress = ipAddress == null ? "" : ipAddress;
         hostName = hostName == null ? "" : hostName;
         pushNotificationText = pushNotificationText.replaceAll("%displayName%", displayName);
         pushNotificationText = pushNotificationText.replaceAll("%fullName%", fullName);
         pushNotificationText = pushNotificationText.replaceAll("%ipAddress%", ipAddress);
         pushNotificationText = pushNotificationText.replaceAll("%hostName%", hostName);
         new JSONObject();
         JSONObject returnValueJSON = SendPushNotification.getInstance()
            .sendBulkNotificationToDevices(subject, pushNotificationText, customAttribs, mobUserList, domain);
         String status = returnValueJSON.optString("STATUS");
         MobileOneAuthHandler.addPushNotificationAudit(returnValueJSON);
         isPushSuccess = isPushSuccess(returnValueJSON);
         if (!isPushSuccess) {
            MobileOneAuthHandler.deleteRequest(uniqueId);
            session.removeAttribute("REQUEST_ID");
         } else {
            MobileOneAuthHandler.setPushNotificationStatus(uniqueId);
         }
      } catch (Exception var31) {
         var31.printStackTrace();
      }

      return isPushSuccess;
   }

   public static void handleMobileAppAuthRequest(JSONObject responseObj, HttpServletRequest request, DynaValidatorForm bean) {
      try {
         if (MobileUtil.isNativeApp(request)) {
            HttpSession session = request.getSession();
            JSONObject mobileOneAuth = new JSONObject();
            String timerStr = responseObj.optString("SESSION_EXPIRY_TIME", null);
            int timer = new Integer(timerStr);
            if (timer == -1 || timer == 0) {
               if (session.getMaxInactiveInterval() < 0) {
                  timer = 30;
               } else {
                  timer = session.getMaxInactiveInterval() / 60;
               }
            }

            String forward = responseObj.optString("FORWARD", null);
            Long modeId = MobileOneAuthHandler.getModeId(forward);
            Long loginId = (Long)responseObj.get("LOGIN_ID");
            String result = request.getParameter("RESULT");
            String oneAuthToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
            String uniqueId = (String)session.getAttribute("REQUEST_ID");
            boolean isPushSuccess = false;
            if (!forward.equalsIgnoreCase("PUSH_NOTIFICATION_AUTH") || uniqueId != null && !uniqueId.equals("")) {
               if (uniqueId != null && (uniqueId == null || !uniqueId.equals(""))) {
                  MobileOneAuthHandler.updateExpiryTime(uniqueId, timer);
               } else {
                  uniqueId = MobileOneAuthHandler.updateBuffer(oneAuthToken, modeId, loginId, timer);
                  session.setAttribute("REQUEST_ID", uniqueId);
               }
            } else {
               isPushSuccess = sendPushNotification(request, bean);
               uniqueId = (String)session.getAttribute("REQUEST_ID");
               if (uniqueId == null) {
                  uniqueId = "";
               }

               mobileOneAuth.put("IS_PUSH_SUCCESS", isPushSuccess);
            }

            List<String> tokenList = MobileOneAuthHandler.getUniqueTokenList(modeId, loginId);
            boolean isRegisteredDevice = tokenList.contains(oneAuthToken);
            if (com.manageengine.adssp.server.mobile.MobileUtil.isOneAuthTokenHashSupportedNativeApp(request)) {
               mobileOneAuth.put("IS_ENROLLED_DEVICE", tokenList.contains(oneAuthToken));
            } else if (oneAuthToken != null) {
               mobileOneAuth.put("UNIQUE_TOKEN_LIST", isRegisteredDevice ? oneAuthToken : StringUtil.generateRandomString(10));
            }

            mobileOneAuth.put("REQUEST_ID", uniqueId);
            mobileOneAuth.put("MOBILE_ONE_AUTH_NAME", forward);
            Long requestRowNum = MobileOneAuthHandler.getRowNumber(uniqueId);
            responseObj.put("REQUEST_ROW_COUNT", requestRowNum);
            responseObj.put("MOBILE_ONE_AUTH", mobileOneAuth);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public static boolean isPushSuccess(JSONObject pushResponse) {
      try {
         JSONArray pnDetails = pushResponse.optJSONArray("DELIVERY_DETAILS");
         if (pnDetails != null) {
            for (int i = 0; i < pnDetails.length(); i++) {
               JSONObject cMobile = pnDetails.optJSONObject(i);
               if (cMobile != null) {
                  String status = cMobile.optString("STATUS");
                  if (status != null && status.equals("ads.push_notification.pn_sent_success_txt")) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }
}
