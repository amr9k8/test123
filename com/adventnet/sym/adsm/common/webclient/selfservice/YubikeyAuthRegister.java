package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.manageengine.adssp.server.mfa.authenticators.YubiKeyAuthenticator;
import com.yubico.client.v2.exceptions.YubicoValidationFailure;
import com.yubico.client.v2.exceptions.YubicoVerificationException;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class YubikeyAuthRegister {
   public static Hashtable validate(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Properties prop = (Properties)session.getAttribute("enrollmentProps");
      Long policyId = (Long)prop.get("POLICY_ID");
      Hashtable hash = new Hashtable();
      String status = "error";
      String statusMsg = "adssp.domain_user.enrollment.ykauth.invalid_code";
      String strCode = request.getParameter("YK_AUTH_CODE").trim();
      int minlength = 32;
      int maxlength = 48;
      if (strCode != "" && strCode.length() >= minlength && strCode.length() <= maxlength && strCode.matches("[A-Za-z]+")) {
         try {
            new YubiKeyAuthenticator();
            String uniqueId = YubiKeyAuthenticator.validateYubikeyOTP(strCode, policyId);
            if (uniqueId != null) {
               status = "success";
               statusMsg = "adssp.common.text.success";
               hash.put("YUBIKEY_DEVICE_ID", uniqueId);
            }
         } catch (YubicoVerificationException var11) {
            var11.printStackTrace();
            statusMsg = "adssp.domain_user.enrollment.yk_auth.server_unreachable";
         } catch (YubicoValidationFailure var12) {
            var12.printStackTrace();
            statusMsg = "adssp.domain_user.enrollment.ykauth.unable_to_verify";
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      hash.put("errorStatus", status);
      hash.put("errorMessage", statusMsg);
      return hash;
   }

   public static void loadRegisteredYubikeyDeviceId(HttpServletRequest request) {
      try {
         String msg = (String)request.getAttribute("messageType");
         if (msg == null || !msg.equals("error")) {
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            new YubiKeyAuthenticator();
            String YUBIKEY_DEVICE_ID = YubiKeyAuthenticator.getYubikeyDeviceId(loginId);
            request.setAttribute("YUBIKEY_DEVICE_ID", YUBIKEY_DEVICE_ID);
            session.setAttribute("YUBIKEY_DEVICE_ID", YUBIKEY_DEVICE_ID);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }
}
