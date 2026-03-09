package com.adventnet.sym.adsm.common.webclient.accounts.implementation;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidationUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.interfaces.VerifyUser;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class VerifyUserImpl implements VerifyUser, PSSConstants {
   @Override
   public JSONObject excute(HttpServletRequest request, String operation) throws Exception {
      HttpSession session = request.getSession();
      DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
      if (operation.equalsIgnoreCase("unlock") || operation.equalsIgnoreCase("reset")) {
         ValidationUtil.resetBean(bean, operation);
      }

      String hideCap = ADSMPersUtil.getSyMParameter("SHOW_CAPTCHA_RUL_PAGE");
      bean.set("HIDE_CAPTCHA_EUL", hideCap != null && hideCap.equals("true") ? "0" : "1");
      return this.getResponseObject(request, bean);
   }

   public JSONObject getResponseObject(HttpServletRequest request, DynaValidatorForm bean) throws JSONException {
      Boolean isMobileAccess = MobileUtil.isMobileAccess(request);
      JSONObject responseObj = new JSONObject();
      responseObj.put("CAPTCHA", bean.get("HIDE_CAPTCHA_EUL"));
      responseObj.put("SHOW_DOMAIN", isMobileAccess ? String.valueOf(MobileUtil.showDomainList()) : ADSMPersUtil.getSyMParameter("showDomainBox"));
      responseObj.put("DOMAIN_LIST", DomainUtil.getDropDownDomains(isMobileAccess));
      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
      responseObj.put("DEFAULT_DOMAIN", DomainHandler.getDefaultDomain());
      responseObj.put("HIDE_CAPTCHA_EUL", bean.get("HIDE_CAPTCHA_EUL"));
      responseObj.put("ISGINA", bean.get("isGina"));
      responseObj.put("OPERATION", StrUtil.encodeURIComponent((String)bean.get("OPERATION")));
      responseObj.put(
         "STATUS",
         this.getCustomisedStatus(ADSSPAPIUtil.getStatusObject((String)request.getAttribute("statusMessage"), "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY"))
      );
      return responseObj;
   }

   public JSONArray getCustomisedStatus(JSONObject status) {
      JSONArray statusArray = new JSONArray();
      statusArray.put(status);
      return statusArray;
   }
}
