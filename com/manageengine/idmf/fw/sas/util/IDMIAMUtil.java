package com.manageengine.idmf.fw.sas.util;

import com.adventnet.iam.AppAccountAPI;
import com.adventnet.iam.AuthAPI;
import com.adventnet.iam.AuthDomainAPI;
import com.adventnet.iam.GroupAPI;
import com.adventnet.iam.IAMProxy;
import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.Org;
import com.adventnet.iam.OrgAPI;
import com.adventnet.iam.User;
import com.adventnet.iam.UserAPI;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.sas.util.ADSSaSCommonConstants;
import com.manageengine.ads.fw.sas.util.ADSSaSThreadLocal;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.zoho.accounts.AccountsConstants.OrgType;
import com.zoho.accounts.AccountsProto.Account.AppAccount;
import com.zoho.accounts.AccountsProto.Account.AuthDomain;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IDMIAMUtil {
   private static final Logger LOGGER = Logger.getLogger(IDMIAMUtil.class.getName());
   private User user;
   private AppAccount appAccount;
   private IAMProxy iamProxy = IAMProxy.getInstance();

   protected IDMIAMUtil() throws Exception {
      this.user = this.getCurrentUser();
      this.appAccount = this.getCurrentAppAccount();
   }

   public static IDMIAMUtil getInstance() throws Exception {
      return new IDMIAMUtil();
   }

   public String getOAuthAccessToken() throws Exception {
      return IDMAPIFactory.getIDMIAMImpl().getOAuthAccessToken();
   }

   public User getCurrentUser() {
      return this.user == null ? IAMUtil.getCurrentUser() : this.user;
   }

   public Org getCurrentUserOrg() {
      Org currentOrg = null;

      try {
         currentOrg = this.getOrgApi().getOrg(IAMUtil.getCurrentUser().getZoid());
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occured while getting current user org :: ", (Throwable)var3);
      }

      return currentOrg;
   }

   public AppAccount getCurrentAppAccount() {
      try {
         if (this.appAccount == null) {
            Long zaaid = ADSSaSThreadLocal.getCurrentZaaidLong();
            AppAccountAPI appAccountAPI = IAMProxy.getInstance().getAppAccountAPI();
            if (zaaid != null) {
               this.appAccount = appAccountAPI.getAppAccount(OrgType.getAppAccountOrgType(ADSSaSCommonConstants.SERVICE_NAME).getType(), zaaid);
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while verifying username " + var3.getMessage(), (Throwable)var3);
      }

      return this.appAccount;
   }

   public UserAPI getUserApi() throws Exception {
      return IAMUtil.getCurrentUser() == null && this.getOAuthAccessToken() != null
         ? this.iamProxy.getSchedulerUserAPI(this.getOAuthAccessToken())
         : this.iamProxy.getUserAPI();
   }

   public GroupAPI getGroupApi() throws Exception {
      return IAMUtil.getCurrentUser() == null && this.getOAuthAccessToken() != null
         ? this.iamProxy.getSchedulerGroupAPI(this.getOAuthAccessToken())
         : this.iamProxy.getGroupAPI();
   }

   public AppAccountAPI getAppAccountApi() throws Exception {
      return IAMUtil.getCurrentUser() == null && this.getOAuthAccessToken() != null
         ? this.iamProxy.getSchedulerAppAccountAPI(this.getOAuthAccessToken())
         : this.iamProxy.getAppAccountAPI();
   }

   public OrgAPI getOrgApi() throws Exception {
      return IAMUtil.getCurrentUser() == null && this.getOAuthAccessToken() != null
         ? this.iamProxy.getSchedulerOrgAPI(this.getOAuthAccessToken())
         : this.iamProxy.getOrgAPI();
   }

   public AuthDomainAPI getAuthDomainApi() throws Exception {
      User user = IAMUtil.getCurrentUser();
      return user != null && user.isOrgSuperAdmin() ? this.iamProxy.getAuthDomainAPI() : this.iamProxy.getSchedulerAuthDomainAPI(this.getOAuthAccessToken());
   }

   public AuthAPI getAuthApi() throws Exception {
      return this.iamProxy.getAuthAPI();
   }

   public static boolean isIDMAAuthDomainConfigured(String loginName, String authDomain) throws Exception {
      boolean isIDMAConfigured = false;

      try {
         User user;
         if (!StringUtil.isNullOrEmpty(loginName)) {
            UserAPI userAPI = getInstance().getUserApi();
            user = userAPI.getUser(loginName);
         } else {
            user = getInstance().getCurrentUser();
         }

         LOGGER.log(Level.INFO, "IDMIAMUtil :: isIDMAAuthDomainConfigured : Checking whether auth domain for org id " + user.getZoid() + " is created or not .");
         AuthDomainAPI authDomainAPI = getInstance().getAuthDomainApi();
         List<AuthDomain> authDomains = authDomainAPI.getAllAuthDomains(user.getZoid());
         if (authDomains != null) {
            for (int i = 0; i < authDomains.size(); i++) {
               AuthDomain domain = authDomains.get(i);
               if (domain.getDomainName().equals(authDomain)) {
                  LOGGER.log(Level.INFO, "IDMIAMUtil :: isIDMAAuthDomainConfigured : org id " + user.getZoid() + " has auth domain.");
                  isIDMAConfigured = true;
                  break;
               }
            }
         } else {
            LOGGER.log(Level.INFO, "IDMIAMUtil :: isIDMAAuthDomainConfigured : org id " + user.getZoid() + " doesn't have auth domain.");
         }

         return isIDMAConfigured;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking whether authDomain configured or not - " + var8.getMessage(), (Throwable)var8);
         throw var8;
      }
   }

   public static boolean isIDMAConfiguredUser(String loginName, String authDomain, String serviceName) {
      boolean isIDMAConfiguredUser = false;

      try {
         User user;
         if (!StringUtil.isNullOrEmpty(loginName)) {
            UserAPI userAPI = getInstance().getUserApi();
            user = userAPI.getUser(loginName);
         } else {
            user = IAMUtil.getCurrentUser();
         }

         LOGGER.log(Level.INFO, "User attempting to login :: {0} , ZUID :: {1}", new Object[]{loginName, user.getZuid()});
         AuthDomainAPI authDomainAPI = getInstance().getAuthDomainApi();
         if (IDMAPIFactory.getIDMAuthenticationAdapter().getInstance().isIDMAConfigured(loginName)) {
            LOGGER.log(Level.INFO, "IDMA configured for user :: {0}, ZUID :: {1} ", new Object[]{loginName, user.getZuid()});
            List<Long> zuids = authDomainAPI.getUsers(user.getZOID(), authDomain, serviceName);
            if (zuids != null) {
               LOGGER.log(Level.INFO, "ZUIDS from authDomainApi who are configured for IDMA :: {0} ", zuids.toString());

               for (int i = 0; i < zuids.size(); i++) {
                  if (zuids.get(i) == user.getZUID()) {
                     isIDMAConfiguredUser = true;
                     break;
                  }
               }
            } else {
               LOGGER.log(Level.INFO, "There are no users in the auth domain for Ord ID " + user.getZoid());
            }
         } else {
            LOGGER.log(Level.INFO, "IDMA not configured for :: {0}, ZUID :: {1}", new Object[]{loginName, user.getZuid()});
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while verifying username " + var8.getMessage(), (Throwable)var8);
      }

      return isIDMAConfiguredUser;
   }
}
