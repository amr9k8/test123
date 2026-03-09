package com.manageengine.ads.fw.sso;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.authentication.UserUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSSAMLAuthenticator extends ADSAuthenticator {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public ADSSAMLAuthenticator() {
   }

   public ADSSAMLAuthenticator(String loginName, String domainName) {
      this.loginName = loginName;
      this.domainName = domainName;
   }

   public boolean authenticate() throws LoginException {
      boolean result = false;
      String errMsg = null;

      try {
         Long productId = CommonUtil.getProductId();
         JSONObject prodAuthApi = CommonUtil.getProductParamValue(productId);
         String productAuthClass = prodAuthApi.optString("PRODUCT_AUTHENTICATION_CLASS", null);
         if (productAuthClass != null) {
            Class classToInvoke = Class.forName(productAuthClass);
            ADSProductAuthenticator adsProductAuthenticator = (ADSProductAuthenticator)classToInvoke.newInstance();
            result = adsProductAuthenticator.isValidToLogin(this.loginName, this.domainName);
         } else {
            this.request.getSession().setAttribute("IS_LOGIN_VIA_SAML", "false");
            String domainFlatName = null;
            String samlErrorMsg = (String)this.request.getSession().getAttribute("statusMessage");
            if (samlErrorMsg != null && !"".equals(samlErrorMsg)) {
               throw new LoginException(samlErrorMsg);
            }

            this.domainName = this.request.getParameter("domainName");
            String samlusername = (String)this.session.getAttribute("SAML_USER_NAME");
            if (StrUtil.isEmpty(samlusername) || !samlusername.equals(this.loginName)) {
               throw new LoginException("ads.login.statmsg_invalid_loginname_pwd");
            }

            boolean isSamlEnabled = SAMLIDPAuthHandler.isSAMLEnabled();
            if (!isSamlEnabled) {
               throw new LoginException("ads.admin.saml.sso_is_disabled");
            }

            JSONObject userLoginDetails = StrUtil.parseUserCredential(this.domainName, this.loginName);
            this.domainName = userLoginDetails.optString("domainName", "");
            if (!ADSDomainHandler.checkDomainExists(this.domainName)) {
               this.domainName = null;
            } else {
               this.loginName = userLoginDetails.optString("loginName", null);
            }

            if (userLoginDetails.optString("domainType", "").equals("sam") && this.domainName == null) {
               throw new LoginException("ads_admin_no_domain_configured");
            }

            String ldapQuery = "";
            JSONArray domainList = new JSONArray();
            if (this.domainName != null) {
               ldapQuery = ADSNativeHandler.createUserSearchQuery(this.loginName, new ArrayList<>(Arrays.asList("samAccountName")));
               domainList.put(new JSONObject().put("DOMAIN_NAME", this.domainName));
            } else {
               if (CommonUtil.getLoginAttributes() == null) {
                  throw new LoginException("ads_admin_no_domain_configured");
               }

               ldapQuery = ADSNativeHandler.createUserSearchQuery(this.loginName, CommonUtil.getLoginAttributes());
               domainList = ADSDomainHandler.getAllDomainDetails();
            }

            boolean isUserExist = false;
            ArrayList<String> attributeList = new ArrayList<>(
               Arrays.asList(
                  "sAMAccountName", "pwdLastSet", "logonHours", "lockoutTime", "lockoutDuration", "accountExpires", "userAccountControl", "msDS-ResultantPSO"
               )
            );
            List userDetails = new ArrayList();

            for (int i = 0; i < domainList.length(); i++) {
               String domain = domainList.getJSONObject(i).optString("DOMAIN_NAME", null);
               if (domain != null) {
                  Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domain);

                  try {
                     userDetails = ADSNativeHandler.getObjectsWithOutListener(
                        domainProperties, domainProperties.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, ldapQuery
                     );
                  } catch (Exception var21) {
                     var21.printStackTrace();
                  }
               }

               if (userDetails != null && userDetails.size() != 0) {
                  if (userDetails.size() > 1) {
                     throw new LoginException("ads_admin_multiple_account_matched");
                  }

                  Properties p = (Properties)userDetails.get(0);
                  this.loginName = (String)((ArrayList)p.get("sAMAccountName")).get(0);
                  this.domainName = domain;
                  UserUtil.isValidUserAccount(p, this.domainName);
                  isUserExist = true;
                  break;
               }
            }

            if (this.domainName == null) {
               throw new LoginException("ads_admin_no_domain_configured");
            }

            if (!isUserExist) {
               throw new LoginException("ads.login.authentication_error_no_such_account_configured_for_the_user");
            }

            DataObject accountDobj = null;

            try {
               accountDobj = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, this.domainName);
            } catch (Exception var20) {
               logger.log(Level.INFO, "Error in getting Account DataObject : " + var20.getMessage());
            }

            if (accountDobj != null && !accountDobj.isEmpty()) {
               ADSAuthenticatorUtil.isUserDisabled(this.accountDO);
            }

            this.request.getSession().setAttribute("IS_LOGIN_VIA_SAML", "true");
         }

         return true;
      } catch (Exception var22) {
         errMsg = var22.getMessage() != null ? var22.getMessage() : var22.getCause().getLocalizedMessage().toString();
         errMsg = errMsg == null ? "ads.login.common.error.invalid_login" : errMsg;
         logger.log(Level.INFO, "Error Occured in Authenticating User : " + var22.getMessage());
         throw new LoginException(errMsg);
      }
   }
}
