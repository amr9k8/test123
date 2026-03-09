package com.adventnet.sym.adsm.common.webclient.api.passwordselfservice;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class PSSUtil implements PSSConstants {
   public static JSONObject getPasswordPolicy(String domainName, long loginId, String loginName, HttpServletRequest request) throws Exception {
      JSONObject requestObject = new JSONObject();
      MFAUtil.parseRequestForMFA(request, requestObject);
      requestObject.put("LOCALE", ResourceBundleMgr.getInstance().getUserLocale(request));
      return getPasswordPolicy(domainName, loginId, loginName, requestObject);
   }

   public static void excludeCaptcha(HttpServletRequest request) {
      HttpSession session = request.getSession();
      DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
      bean.set("HIDE_CAPTCHA_EUL", "1");
      bean.set("HIDE_CAPTCHA_UV", "1");
      bean.set("HIDE_CAPTCHA_QA", "1");
      bean.set("HIDE_CAPTCHA_RU", "1");
      bean.set("HIDE_CAPTCHA_CH", "1");
      bean.set("HIDE_CAPTCHA_RSA", "1");
      bean.set("HIDE_CAPTCHA_RADIUS", "1");
      bean.set("HIDE_CAPTCHA_TOTP", "1");
      bean.set("HIDE_CAPTCHA_AD_SEC_QA", "1");
   }

   public static JSONObject getPasswordPolicy(String domainName, long loginId, String loginName, JSONObject requestObject) throws Exception {
      Properties p = DomainHandler.getPolicies(domainName, loginId);
      boolean editPwdPolicy = false;
      Boolean ignoreEditPolicy = requestObject.optBoolean("IS_MOBILE_ACCESS");
      if (ignoreEditPolicy == null || !ignoreEditPolicy) {
         editPwdPolicy = Boolean.parseBoolean(ADSMPersUtil.getSyMParameter("editPwdPolicy"));
      }

      String pso = UserUtil.getReqUserAttribute(loginName, domainName, "PSO_RESULTANT");
      if (!editPwdPolicy && pso != null && !pso.equals("") && !pso.equals("-")) {
         p = DomainHandler.getPSOProp(domainName, pso);
      }

      JSONObject pwdPolicy = new JSONObject();
      String maxPwdAge = (String)p.get("maxPwdAge");
      String minPwdAge = (String)p.get("minPwdAge");
      String minPwdlength = (String)p.get("minPwdlength");
      String pwdHistoryLength = (String)p.get("pwdHistoryLength");
      String pwdProperties = (String)p.get("pwdProperties");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      String pwdComplexity = (Integer.parseInt(pwdProperties) & 1) == 0
         ? rb.getString("adssp.admin.common.text_lower.disabled")
         : rb.getString("adssp.admin.common.text_lower.enabled");
      String[] policyMsg = new String[]{
         "adssp.domain_user.change_pwd.policy_req.min_pwd_age",
         "adssp.domain_user.change_pwd.policy_req.maxi_pwd_age",
         "adssp.domain_user.change_pwd.policy_req.min_pwd_length",
         "adssp.domain_user.change_pwd.policy_req.pwd_history",
         "adssp.domain_user.change_pwd.policy_req.pwd_complex_info"
      };
      if (MobileUtil.isThisFeatureSupported(requestObject, 173L, 167L)) {
         minPwdAge = MessageFormat.format(rb.getString(policyMsg[0]), minPwdAge);
         maxPwdAge = MessageFormat.format(rb.getString(policyMsg[1]), maxPwdAge);
         minPwdlength = MessageFormat.format(rb.getString(policyMsg[2]), minPwdlength);
         pwdHistoryLength = MessageFormat.format(rb.getString(policyMsg[3]), pwdHistoryLength);
         pwdComplexity = MessageFormat.format(rb.getString(policyMsg[4]), pwdComplexity);
      }

      pwdPolicy.put("MIN_PWD_AGE", minPwdAge);
      pwdPolicy.put("MAX_PWD_AGE", maxPwdAge);
      pwdPolicy.put("MIN_PWD_LENGTH", minPwdlength);
      pwdPolicy.put("PWD_HISTORY_LENGTH", pwdHistoryLength);
      pwdPolicy.put("PWD_COMPLEXITY", pwdComplexity);
      return pwdPolicy;
   }
}
