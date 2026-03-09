package com.manageengine.adssp.server.login.validators;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.util.GroupUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class ADAccountValidator extends AccountValidator {
   private String domainName;
   private boolean isDefaultLoginAttribute = true;
   private Long policyId;

   public ADAccountValidator(String loginName, String domainName) {
      super(loginName);
      this.domainName = domainName;
      this.policyId = null;
   }

   public ADAccountValidator(String loginName, String domainName, String password, boolean isDefaultLoginAttribute) {
      this(loginName, domainName);
      this.isDefaultLoginAttribute = isDefaultLoginAttribute;
   }

   @Override
   public void validate() {
      if (StringUtil.isEmpty(this.loginName)) {
         this.setErrorMessage("adssp.admin.general.server_settgs.alert_enter_username");
      }

      try {
         Hashtable names = UserUtil.getUserNameAndDomainName(
            this.loginName,
            this.domainName,
            new String[]{
               "distinguishedName",
               "objectGUID",
               "memberOf",
               "primaryGroupID",
               "objectSID",
               "pwdLastSet",
               "logonHours",
               "lockoutTime",
               "lockoutDuration",
               "accountExpires",
               "userAccountControl",
               "msDS-ResultantPSO",
               "samAccountName"
            }
         );
         this.loginName = (String)names.get("userName");
         this.domainName = (String)names.get("domainName");
         Boolean isMultipleAccountsMatched = false;
         Properties userObjDetails = (Properties)names.get("userProp");
         if (userObjDetails != null) {
            isMultipleAccountsMatched = (Boolean)userObjDetails.get("multipleAccountsMatched");
         }

         if (userObjDetails.get("ERR_MSG") != null) {
            throw new Exception(userObjDetails.getProperty("ERR_MSG"));
         }

         if (this.domainName == "" || this.domainName == null) {
            throw new Exception("adssp.login.common.error.no_such_account_for_choosen_domain");
         }

         if (isMultipleAccountsMatched) {
            throw new Exception("adssp.login.common.error.multiple_accounts_matched");
         }

         Properties userProps = new Properties();

         for (Object propName : userObjDetails.keySet()) {
            if (!"memberOf".equals(propName) && userObjDetails.get(propName) instanceof ArrayList) {
               userProps.put(propName, ((ArrayList)userObjDetails.get(propName)).get(0));
            } else {
               userProps.put(propName, userObjDetails.get(propName));
            }
         }

         JSONObject tempJson = new JSONObject();
         if (!com.manageengine.adssp.server.util.UserUtil.isUserAccountActive(new JSONObject().put("DOMAIN_NAME", this.domainName), tempJson, userProps)) {
            throw new Exception(tempJson.optString("login_status", "Your Account is not active."));
         }

         this.isAccountValid = true;
         this.isLoginAllowed = true;
         if (!com.manageengine.adssp.server.util.UserUtil.isUserPwdNeverExpire(this.domainName, this.loginName)
            && com.manageengine.adssp.server.util.UserUtil.isUserPwdExpired(this.domainName, 1L, userProps)) {
            this.isPasswordExpired = true;
         }

         String userDN = ((String)userProps.get("distinguishedName")).toLowerCase();
         ArrayList userGroups = (ArrayList)userProps.get("memberOf");
         String primaryGroup = GroupUtil.getPrimaryGroup(this.domainName, (String)userProps.get("primaryGroupID"));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         tempJson = PolicyHandler.checkUserPermission(this.domainName, userDN, userGroups);
         ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN(userGroups, this.domainName);
         boolean isTechUser = LicensedUsersHandler.isTechnicanUser(this.loginName, this.domainName, groupGUIDList) != null;
         if (!(Boolean)tempJson.get("status") && !isTechUser) {
            this.isLoginAllowed = false;
            throw new Exception("adssp.login.common.error.permission_denied");
         }

         Long userLoginId = 0L;
         DataObject accountDO = AuthDBUtil.getAccountDO(this.loginName, "System", this.domainName);
         if (accountDO != null && !accountDO.isEmpty()) {
            Row row = accountDO.getRow("AaaLogin");
            userLoginId = (Long)row.get("LOGIN_ID");
         }

         String objectGUID = (String)userProps.get("objectGUID");
         if (PolicyHandler.isUserRestricted(objectGUID)) {
            this.isLoginAllowed = false;
            throw new Exception("adssp.common.error.permission_denied_restrict");
         }

         try {
            ADSAuthenticatorUtil.isValidAccount(accountDO);
         } catch (LoginException var16) {
            if (var16.getMessage().equals("ads.login.authentication_error_user_is_disabled")) {
               this.isLoginAllowed = false;
               throw var16;
            }
         }

         this.loginId = userLoginId;
         this.policyId = tempJson.has("policyId") ? tempJson.getLong("policyId") : null;
      } catch (Exception var17) {
         this.isLoginAllowed = false;
         this.setErrorMessage(var17.getMessage());
      }
   }

   public Long getPolicyId() {
      return this.policyId;
   }

   public String getLoginName() {
      return this.loginName;
   }

   public String getDomainName() {
      return this.domainName;
   }
}
