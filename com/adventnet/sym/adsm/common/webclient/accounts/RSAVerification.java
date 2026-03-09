package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.rsa.authagent.authapi.AuthSession;
import com.rsa.authagent.authapi.AuthSessionFactory;
import com.rsa.authagent.authapi.PinData;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class RSAVerification {
   public static boolean authenticate(HttpServletRequest request, DynaValidatorForm bean) {
      AuthSessionFactory api = null;
      AuthSession authSession = null;
      Boolean closeSession = false;
      String messageType = "error";
      HttpSession session = request.getSession();
      JSONObject authStatus = null;
      String errMsg = "";
      String errorMessage = null;
      String authRule = null;
      Long loginId = -1L;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_RSA"));
         String loginName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         loginId = ADMPUserHandler.getLoginId(loginName, domainName);
         Long policyId = (Long)bean.get("POLICY_ID");
         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.captcha.enter_img_text");
            request.setAttribute("status", "error");
            return false;
         } else {
            authRule = "RSAAuthenticator";
            authStatus = (JSONObject)session.getAttribute("MFA_AUTH_STATUS");
            if (authStatus == null || authStatus != null && !authStatus.has(authRule)) {
               return false;
            } else {
               int status = 1;
               JSONObject tfaProviderProps = authStatus.getJSONObject(authRule);
               tfaProviderProps.put("PASS_CODE_POLICY", new JSONObject());
               authStatus.put(authRule, tfaProviderProps);
               String passCode = request.getParameter("passCode");
               if (session.getAttribute("RSA_API") == null) {
                  api = AuthSessionFactory.getInstance();
                  authSession = api.createUserSession();
                  session.setAttribute("RSA_API", api);
                  session.setAttribute("RSA_API_SESSION", authSession);
                  status = authSession.lock(loginName);
               } else {
                  api = (AuthSessionFactory)session.getAttribute("RSA_API");
                  authSession = (AuthSession)session.getAttribute("RSA_API_SESSION");
               }

               if (tfaProviderProps.has("STATUS")) {
                  status = tfaProviderProps.getInt("STATUS");
               }

               if (status == 5) {
                  status = authSession.pin(passCode);
                  closeSession = true;
                  tfaProviderProps.put("STATUS", status);
                  authStatus.put(authRule, tfaProviderProps);
                  if (status != 6) {
                     messageType = "error";
                     errorMessage = "adssp.login.tfa.rsa_new_pin_not_accepted";
                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  } else if (request.getParameter("onDemandAccess") != null) {
                     messageType = "success";
                     errorMessage = "adssp.login.tfa.rsa_new_oda_pin_accepted";
                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  } else {
                     messageType = "success";
                     errorMessage = "adssp.login.tfa.rsa_new_pin_accepted";
                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  }
               } else {
                  if (status == 2) {
                     status = authSession.next(passCode);
                     tfaProviderProps.put("STATUS", status);
                     authStatus.put(authRule, tfaProviderProps);
                     closeSession = true;
                  } else {
                     status = authSession.check(loginName, passCode);
                  }

                  if (status == 0) {
                     if (request.getParameter("onDemandAccess") == null) {
                        closeSession = true;
                        return true;
                     }

                     tfaProviderProps.put("STATUS", 2);
                     authStatus.put(authRule, tfaProviderProps);
                  } else if (status == 5) {
                     PinData pinData = authSession.getPinData();
                     int pinGenerationType = pinData.getUserSelectable();
                     if (pinGenerationType == 0) {
                        status = authSession.pin(pinData.getSystemPin());
                        closeSession = true;
                        tfaProviderProps.put("STATUS", status);
                        if (status != 6) {
                           messageType = "error";
                           errorMessage = "adssp.login.tfa.rsa_system_pin_not_accepted";
                           request.setAttribute("statusMessage", errorMessage);
                           request.setAttribute("status", messageType);
                           return false;
                        }

                        JSONObject rsaPinData = new JSONObject();
                        rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
                        tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                        authStatus.put(authRule, tfaProviderProps);
                     } else if (pinGenerationType == 1 || pinGenerationType == 2) {
                        JSONObject rsaPinData = new JSONObject();
                        rsaPinData.put("MIN_LEN", pinData.getMinPinLength());
                        rsaPinData.put("MAX_LEN", pinData.getMaxPinLength());
                        rsaPinData.put("IS_ALPHA_NUMERIC", pinData.isAlphanumeric());
                        if (pinGenerationType == 2) {
                           rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
                        }

                        tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                        tfaProviderProps.put("STATUS", 5);
                        authStatus.put(authRule, tfaProviderProps);
                        messageType = "success";
                        errorMessage = "adssp.login.tfa.rsa_new_pin_required";
                        request.setAttribute("statusMessage", errorMessage);
                        request.setAttribute("status", messageType);
                        return false;
                     }
                  } else if (status == 1 || status == 4) {
                     closeSession = true;
                     messageType = "error";
                     errorMessage = "adssp.login.tfa.rsa_invalid_passcode";
                     Properties prop = APCUtil.enrollBlocking(loginId, policyId, false, "audit.action.rsa_authentication", request);
                     String statusMsg = (String)prop.get("statusMsg");
                     if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
                        request.setAttribute("statusMessage", statusMsg);
                        request.setAttribute("status", messageType);
                        session.removeAttribute("MFA_AUTH_STATUS");
                        return false;
                     }

                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  }

                  if (status == 2) {
                     JSONObject rsaPinData = new JSONObject();
                     tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                     tfaProviderProps.put("STATUS", 2);
                     authStatus.put(authRule, tfaProviderProps);
                     messageType = "success";
                     errorMessage = "adssp.login.tfa.rsa_next_code_required";
                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  } else {
                     request.setAttribute("statusMessage", errorMessage);
                     request.setAttribute("status", messageType);
                     return false;
                  }
               }
            }
         }
      } catch (Exception var79) {
         if (authStatus != null) {
            try {
               authStatus.put("AUTH_STATE", 2);
               if (authStatus.has(authRule)) {
                  authStatus.getJSONObject(authRule).put("AUTH_STATE", 2);
               }
            } catch (Exception var78) {
               var78.printStackTrace();
            }
         }

         if (!"TWO_FACTOR".equals(var79.getMessage())) {
            errMsg = var79.getMessage();
            errMsg = errMsg.contains("sdconf.rec not found") ? rb.getString("adssp.configuration.rsa.sdconf_absent_error") : errMsg;
            request.setAttribute("statusMessage", errMsg);
            request.setAttribute("status", messageType);
            int statusx = 0;
            if ("success".equalsIgnoreCase(messageType)) {
               boolean var84 = true;
            }
         }

         if (errorMessage != null) {
            request.setAttribute("statusMessage", errorMessage);
            request.setAttribute("status", messageType);
         }

         return false;
      } finally {
         if (closeSession) {
            try {
               session.removeAttribute("RSA_API");
               session.removeAttribute("RSA_API_SESSION");
            } catch (Exception var77) {
               var77.printStackTrace();
            }

            try {
               if (authSession != null) {
                  authSession.close();
               }
            } catch (Exception var76) {
               var76.printStackTrace();
            }

            try {
               if (api != null) {
                  api.shutdown();
               }
            } catch (Exception var75) {
               var75.printStackTrace();
            }
         }
      }
   }
}
