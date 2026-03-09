package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.selfservice.SecureLinkHandler;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.tfa.TFAHandler;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.PasswordSelfServiceImpl;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordSelfService extends Action implements PSSConstants {
   private static Logger logger = Logger.getLogger(PasswordSelfService.class.getName());

   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String forward = "EnterUserRP";

      try {
         HttpSession session = request.getSession();
         new JSONObject();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
         String DisclaimerStatus = request.getParameter("Disclaimer");
         String methodToCall = request.getParameter("methodToCall");
         String token = request.getParameter("Token");
         String operation = request.getParameter("operation");
         if ("update".equalsIgnoreCase(DisclaimerStatus)) {
            Long loginId = (Long)bean.get("LOGIN_ID");
            UserUtil.updateUserDislaimerStatus(loginId, true);
            new ArrayList();
            ArrayList policyId = (ArrayList)bean.get("FORWARDLIST");
            policyId.remove(0);
            bean.set("FORWARDLIST", policyId);
         }

         if (methodToCall != null && methodToCall.equalsIgnoreCase("checkOneAuthStatus")) {
            this.checkOneAuthStatus(request, response);
            return mapping.findForward("success");
         }

         Boolean hideMobileSite = false;
         if (ADSMPersUtil.getSyMParameter("HIDE_MOBILE_SITE") != null) {
            hideMobileSite = Boolean.valueOf(ADSMPersUtil.getSyMParameter("HIDE_MOBILE_SITE"));
         }

         Long policyId = (Long)bean.get("POLICY_ID");
         if (token != null) {
            String ua = request.getHeader("User-Agent").toLowerCase();
            if (!SecureLinkHandler.isTokenExists(token, operation)) {
               request.setAttribute("TokenExpire", "true");
               request.setAttribute("Operation", operation != null ? operation : "");
               if (MobileUtil.isUserAgentMobile(ua) && !hideMobileSite) {
                  return mapping.findForward("mSessionExpiry");
               }

               return mapping.findForward("SessionExpire");
            }

            this.setBeanFromSecureLink(bean, request);
            String requestURI = request.getRequestURI();
            if (MobileUtil.isUserAgentMobile(ua) && !hideMobileSite && !MobileUtil.isMobileSiteAccessRestricted(requestURI)) {
               return mapping.findForward("mPasswordSelfService");
            }
         }

         if (request.getParameter("SAMLMFA") != null) {
            String uax = request.getHeader("User-Agent").toLowerCase();
            String requestURI = request.getRequestURI();
            String relayState = (String)request.getSession().getAttribute("SAML_RELAY_STATE");
            if (request.getAttribute("statusMessage") != null) {
               if (MobileUtil.isUserAgentMobile(uax) && !MobileUtil.isMobileSiteAccessRestricted(requestURI) && relayState.contains("mSite")) {
                  return mapping.findForward("mPasswordSelfService");
               }

               return mapping.findForward("EnterUserRP");
            }

            if (!this.checkSAMLReqValid(bean, request)) {
               forward = MobileUtil.isUserAgentMobile(uax) && !MobileUtil.isMobileSiteAccessRestricted(requestURI) ? "mSessionExpiry" : "SessionExpire";
               return mapping.findForward(forward);
            }

            if (MobileUtil.isUserAgentMobile(uax) && !hideMobileSite && !MobileUtil.isMobileSiteAccessRestricted(requestURI) && relayState.contains("mSite")) {
               return mapping.findForward("mPasswordSelfService");
            }
         }

         boolean isGina = "yes".equalsIgnoreCase((String)bean.get("isGina"));
         String moduleName = isGina ? "WinLogonExtension" : "PasswordSelfService";
         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            return mapping.findForward("LicenseError");
         }

         PasswordSelfServiceImpl pssIpml = new PasswordSelfServiceImpl();
         JSONObject responseObj = pssIpml.excute(request);
         forward = (String)responseObj.get("FORWARD");
         if (!forward.equalsIgnoreCase("DuoWeb") && !forward.equalsIgnoreCase("RSA") && !forward.equalsIgnoreCase("RADIUS")) {
            if (forward.equalsIgnoreCase("SAML_IDP_AUTH")) {
               SAMLMFAVerification.sendSAMLRequest(request, response);
               return null;
            }
         } else {
            String providerName = forward + "Authenticator";
            String modeName = forward.toUpperCase();
            TFAHandler.setPropsinRequest(request, policyId, providerName, modeName);
         }

         request.setAttribute("LOGIN_NAME", (String)bean.get("USERNAME"));
         if (bean.get("DOMAIN_NAME") != null) {
            request.setAttribute("DOMAIN_NAME", (String)bean.get("DOMAIN_NAME"));
         }

         ADSSPAPIUtil.setResponseObjet(request, responseObj);
         logger.log(Level.INFO, "PasswordSelfService :: " + forward);
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return mapping.findForward(forward);
   }

   public void checkOneAuthStatus(HttpServletRequest request, HttpServletResponse response) {
      try {
         String requestID = request.getParameter("REQUEST_ID");
         String status = MobileOneAuthHandler.getStatusForRequest(requestID);
         if (status == null) {
            status = "";
         }

         String oneAuthStatus = "ONE_AUTH_STATUS=" + status;
         PrintWriter out = response.getWriter();
         out.print(IAMEncoder.encodeHTML(oneAuthStatus));
         out.flush();
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   private void setBeanFromSecureLink(DynaValidatorForm bean, HttpServletRequest request) {
      try {
         JSONObject params = SecureLinkHandler.getSecureLinkParams(request);
         this.setBean(bean, params);
         bean.set("FORWARD", "SecureLink");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void setBean(DynaValidatorForm bean, JSONObject params) {
      try {
         params = new JSONObject(params.get("PARAMS").toString());

         for (String key : bean.getMap().keySet()) {
            if (params.has(key)) {
               if (Integer.class.isInstance(params.get(key))) {
                  bean.set(key, (long)((Integer)params.get(key)).intValue());
               } else if (!ArrayList.class.isInstance(bean.get(key))) {
                  bean.set(key, params.get(key));
               } else {
                  JSONArray array = (JSONArray)params.get(key);
                  ArrayList list = new ArrayList();

                  for (int index = 0; index < array.length(); index++) {
                     list.add(array.get(index));
                  }

                  bean.set(key, list);
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public boolean checkSAMLReqValid(DynaValidatorForm bean, HttpServletRequest request) {
      try {
         JSONObject data = new JSONObject();
         data.put("REQUEST_ID", request.getParameter("REQUEST_ID"));
         SAMLIDPAuthHandler.getSAMLReqProps(data);
         if (!data.has("PARAMS")) {
            return false;
         }

         this.setBean(bean, data);
         if ("yes".equalsIgnoreCase((String)bean.get("isGina"))) {
            request.setAttribute("isGina", "yes");
         }

         JSONObject params = new JSONObject(data.optString("PARAMS", null));
         if (System.currentTimeMillis() > Long.parseLong(data.optString("EXPIRY_TIME", null))
            && Long.parseLong(params.optString("SESSION_EXPIRY_TIME", null)) != -1L) {
            return false;
         }

         bean.set("FORWARD", "SAML_IDP_AUTH");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return true;
   }
}
