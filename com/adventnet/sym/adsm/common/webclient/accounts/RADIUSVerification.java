package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.customview.service.segmentation.SegmentationUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.tfa.RADIUSAuthenticator;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import java.util.Properties;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;

public class RADIUSVerification {
   public static final int SEND_FAILED = -1;
   public static final int RECEIVE_FAILED = -2;
   public static final int UNKNOWN_RADIUS_HOST = -3;
   public static final int UNKNOWN_EXCEPTION = -4;

   public static boolean radiusAuthenticate(HttpServletRequest request, DynaValidatorForm bean) throws Exception {
      HttpSession session = request.getSession();
      String errorMsg = null;
      boolean result = false;
      Long loginId = null;
      Long policyId = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_RADIUS"));
         String loginName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         loginId = ADMPUserHandler.getLoginId(loginName, domainName);
         policyId = (Long)bean.get("POLICY_ID");
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.captcha.enter_img_text");
            request.setAttribute("status", "error");
            return false;
         }

         String password = StrUtil.decodeURIComponent(request.getParameter("radiusPassword"));
         RADIUSAuthenticator rad = new RADIUSAuthenticator();
         result = rad.radiusAuthenticate(loginName, domainName, password, session);
      } catch (LoginException var14) {
         errorMsg = var14.getMessage();
         if ("adssp.login.radius.error.invalid_pwd".equals(errorMsg)) {
            Properties prop = APCUtil.enrollBlocking(loginId, policyId, false, "audit.action.rsa_authentication", request);
            String statusMsg = (String)prop.get("statusMsg");
            if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
               errorMsg = statusMsg;
               session.removeAttribute("MFA_AUTH_STATUS");
               session.removeAttribute("radiusUserName");
            }
         }

         if ("adssp.login.radius.error.access_challenged".equals(errorMsg)) {
            errorMsg = rb.getString("adssp.login.radius.error.access_challenged");
         }

         request.setAttribute("statusMessage", errorMsg);
         request.setAttribute("status", "error");
      } catch (Exception var15) {
         SegmentationUtil.logger.log(Level.INFO, "Radius failed: ", (Throwable)var15);
         var15.printStackTrace();
      }

      return result;
   }
}
