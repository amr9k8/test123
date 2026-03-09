package com.manageengine.idmf.fw.sas.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.AuthDomainAPI;
import com.adventnet.iam.IAMProxy;
import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.OrgAPI;
import com.adventnet.iam.User;
import com.adventnet.iam.UserAPI;
import com.adventnet.iam.UserEmail;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.sas.util.ADSSaSThreadLocal;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationHandler;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationUtil;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import com.manageengine.idmf.fw.sas.util.IDMIAMUtil;
import com.manageengine.idmf.fw.user.IDMUserRole;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import com.zoho.accounts.AccountsProto.Account.AuthDomain.UserDomain;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class IAMAuthenticationImpl implements IDMAuthenticationAdapter {
   private static final Logger LOGGER = Logger.getLogger(IAMAuthenticationImpl.class.getName());
   private User user;

   @Override
   public IDMAuthenticationAdapter getInstance(IDMAuthenticationAdapter... instance) {
      this.user = null;
      return (IDMAuthenticationAdapter)(instance.length > 0 ? instance[0] : new IAMAuthenticationImpl());
   }

   @Override
   public boolean isUserExists(String loginName) {
      try {
         User user = this.getIAMUser(loginName);
         return user != null;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while verifying username " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   User getIAMUser(String loginName) {
      try {
         if (this.user == null) {
            if (loginName != null) {
               UserAPI userAPI = IDMIAMUtil.getInstance().getUserApi();
               this.user = userAPI.getUser(loginName);
            } else {
               this.user = IAMUtil.getCurrentUser();
            }
         }

         return this.user;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getIAMUser " + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   @Override
   public boolean verifyUser(String loginName) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      if (this.isUserExists(loginName)) {
         if (this.handlePersistence(loginName)) {
            boolean isVerifiedOrg = true;
            if (this.user.isOrgSuperAdmin()) {
               isVerifiedOrg = this.isVerifiedOrganization(loginName);
            }

            if (isVerifiedOrg) {
               boolean isValidAccount = this.isValidAccount(loginName);
               LOGGER.log(Level.INFO, "Is IDMAEnablableUser for user :: {0}", new Object[]{isValidAccount});
               if (isValidAccount) {
                  boolean isIDMAConfiguredUser = IDMIAMUtil.isIDMAConfiguredUser(loginName, this.getAuthDomainName(), this.getServiceName());
                  LOGGER.log(Level.INFO, "Is IDMAConfigured for user :: {0}", new Object[]{isIDMAConfiguredUser});
                  if (isIDMAConfiguredUser && !this.isUserVerified(loginName)) {
                     throw new Exception(rb.getString("idmf.authentication.error.account_not_verified"));
                  } else {
                     return isIDMAConfiguredUser;
                  }
               } else {
                  throw new Exception(rb.getString("idmf.authentication.error.access_denied"));
               }
            } else {
               throw new Exception(MessageFormat.format(rb.getString("idmf.authentication.error.account_not_confirmed"), this.getBaseLoginRedirectUrl(null)));
            }
         } else {
            throw new Exception(MessageFormat.format(rb.getString("idmf.authentication.error.org_not_registered"), this.getBaseLoginRedirectUrl(null)));
         }
      } else {
         throw new Exception(rb.getString("idmf.login.exception.no_such_user"));
      }
   }

   public boolean isUserVerified(String loginName) {
      return this.getIAMUser(loginName).hasVerifiedEmail();
   }

   public boolean isVerifiedOrganization(String loginName) {
      boolean isVerifiedOrg = false;
      User user = this.getIAMUser(loginName);
      if (user != null) {
         if (user.isOrgSuperAdmin()) {
            isVerifiedOrg = user.hasVerifiedEmail();
         } else {
            loginName = (String)DBUtil.getColumnValue(
               "AaaUser", "LOGIN_NAME", new Criteria(Column.getColumn("AaaUser", "ROLE"), IDMUserRole.getString(IDMUserRole.SUPER_ADMIN), 0)
            );
            if (loginName != null) {
               this.user = null;
               user = this.getIAMUser(loginName);
               if (user != null) {
                  isVerifiedOrg = user.hasVerifiedEmail();
               } else {
                  LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: isVerifiedOrganization : getIAMUser failed for `loginName` : " + loginName);
               }
            } else {
               LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: isVerifiedOrganization : No Org Super Admin present in AaaUser for org : " + user.getZoid());
            }

            this.user = null;
         }
      } else {
         LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: isVerifiedOrganization : getIAMUser failed for `loginName` : " + loginName);
      }

      if (!isVerifiedOrg) {
         LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: isVerifiedOrganization : isVerifiedOrganization returning false for `loginName` : " + loginName);
      }

      return isVerifiedOrg;
   }

   @Override
   public boolean isValidAccount(String loginName) {
      try {
         User user = this.getIAMUser(loginName);
         return this.isUserExistInProduct(user.getZUID());
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while verifying username " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public String isOrgRegisteredInProduct(long orgId) throws Exception {
      throw new Exception("isOrgRegistered must be defined in the product authentication impl class");
   }

   public boolean isUserExistInProduct(long userId) throws Exception {
      throw new Exception("isUserExistInProduct must be defined in the product authentication impl class");
   }

   @Override
   public boolean isIDMAConfigured(String loginName) {
      try {
         String authDomainName = this.getAuthDomainName();
         LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: isIDMAConfigured : Checking whether the username " + loginName + " is an IDMAconfigured user or not.");
         return IDMIAMUtil.isIDMAAuthDomainConfigured(loginName, authDomainName) && IDMAuthenticationHandler.getIDMSAMLConfiguration() != null;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while verifying isIDMAConfigured " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public String getAuthDomainName() throws Exception {
      throw new Exception("getAuthDomainName method must be defined in product authentication impl class");
   }

   @Override
   public boolean isCurrentUserInSession() {
      try {
         User user = IAMUtil.getCurrentUser();
         return user != null;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while verifying user session " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   @Override
   public boolean verifyIDMA(String emailId) throws Exception {
      throw new Exception("verifyIDMA method must be defined in product authentication impl class");
   }

   @Override
   public String getServiceUrl() throws Exception {
      throw new Exception("getServiceUrl method must be defined in product authentication impl class");
   }

   @Override
   public boolean handlePersistence(String username) {
      boolean status = false;

      try {
         User user = this.getIAMUser(username);
         String zaaid = this.isOrgRegisteredInProduct(user.getZOID());
         if (zaaid != null) {
            status = true;
            ADSSaSThreadLocal.setCurrentZaaid(zaaid);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while checking persistence  " + var5.getMessage(), (Throwable)var5);
      }

      return status;
   }

   @Override
   public String handleIDMAuthentication(boolean enableAuth, String loginUrl, String logoutUrl, String certficate, String algorithm) throws Exception {
      return this.handleIDMAuthentication(enableAuth, loginUrl, logoutUrl, certficate, algorithm, true);
   }

   @Override
   public String handleIDMAuthentication(boolean enableAuth, String loginUrl, String logoutUrl, String certficate, String algorithm, boolean syncUsers) throws Exception {
      boolean result = false;
      String acsUrl = null;
      User user = IAMUtil.getCurrentUser();
      Long zoid = null;
      String loginName = null;
      if (user != null) {
         zoid = user.getZOID();
         loginName = ((UserEmail)user.getEmails().get(0)).getEmailId();
      } else {
         loginName = IDMThreadLocal.getLoginName();
         zoid = IDMThreadLocal.getZoid();
      }

      try {
         if (this.isVerifiedOrganization(loginName)) {
            LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: handleIDMAuthentication :  Creating auth domain for org id " + zoid + " is in progress .");
            OrgAPI orgApi = IDMIAMUtil.getInstance().getOrgApi();
            String authDomain = this.getAuthDomainName();
            String serviceName = this.getServiceName();
            AuthDomainAPI authDomainAPI = IDMIAMUtil.getInstance().getAuthDomainApi();
            boolean hasIdmaDomain = IDMIAMUtil.isIDMAAuthDomainConfigured(loginName, authDomain);
            boolean status = false;
            if (hasIdmaDomain) {
               LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: handleIDMAuthentication : Org id " + zoid + " already present into auth domain");
               status = authDomainAPI.deleteAuthDomain(zoid, authDomain, serviceName);
            }

            if (enableAuth) {
               String domainName = null;
               Long[] zuids = syncUsers ? this.getUsersList() : null;
               if (zuids != null && zuids.length != 0) {
                  LOGGER.log(
                     Level.INFO,
                     "IAMAuthenticationImpl :: handleIDMAuthentication : "
                        + Arrays.toString((Object[])zuids)
                        + " these users are going to add idmpod_idma authdomain."
                  );
               }

               domainName = authDomainAPI.addAuthDomain(zoid, authDomain, serviceName, null, zuids);
               if (domainName != null) {
                  result = orgApi.updateOrgSAMLAuth(zoid, domainName, loginUrl, logoutUrl, null, certficate, algorithm, loginUrl);
               }

               if (result) {
                  StringBuilder var10000 = new StringBuilder();
                  IAMProxy.getInstance();
                  acsUrl = var10000.append(IAMProxy.getIAMServerURL()).append("/samlresponse/").append(zoid).append("/").append(authDomain).toString();
               }

               LOGGER.log(Level.INFO, "IAMAuthenticationImpl :: handleIDMAuthentication : auth domain created successfully for org id " + zoid + ".");
            }
         }

         return acsUrl;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "IAMAuthenticationImpl :: handleIDMAuthentication : Exception - " + var20);
         throw var20;
      }
   }

   @Override
   public void syncUserToIDMA(Long[] zuids, boolean isInclusion) throws Exception {
      try {
         String zaid = IDMIAMUtil.getInstance().getUserApi().getUser(zuids[0]).getZaid();
         AuthDomainAPI authDomainAPI = IDMIAMUtil.getInstance().getAuthDomainApi();
         List<UserDomain> userDomainList = new ArrayList<>();
         boolean exclusionFlag = !isInclusion;
         List<Long> listOfUserIds = new ArrayList<>();
         int BATCH_THRESHOLD = 500;

         for (int iterator = 0; iterator < zuids.length; iterator++) {
            userDomainList.add(UserDomain.newBuilder().setZuid(zuids[iterator].toString()).setZidType(1).setIsExcluded(exclusionFlag).build());
            listOfUserIds.add(zuids[iterator]);
            if (userDomainList.size() == BATCH_THRESHOLD || iterator == zuids.length - 1) {
               LOGGER.log(
                  Level.INFO,
                  "Syncing Zuids :: "
                     + userDomainList.size()
                     + " : "
                     + Arrays.toString(listOfUserIds.toArray())
                     + " to "
                     + (exclusionFlag ? "remove" : "add")
                     + " into idmpod_idma authDomain."
               );
               authDomainAPI.addOrDeleteUserDomain(zaid, this.getAuthDomainName(), userDomainList);
               userDomainList.clear();
               listOfUserIds.clear();
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, " Exception while syncing user to authDomain:: ", (Throwable)var10);
         throw var10;
      }
   }

   public Long[] getUsersList() throws Exception {
      throw new Exception("getUsersList must be defined in the product authentication impl class");
   }

   public String getServiceName() throws Exception {
      throw new Exception("getServiceName must be defined in the product authentication impl class");
   }

   @Override
   public String getRelayState() {
      String relayState = null;

      try {
         String serviceUrl = this.getServiceUrl();
         String serviceName = System.getProperty("service.name");
         relayState = serviceUrl + "__IAM__" + serviceName;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting relay state " + var4.getMessage(), (Throwable)var4);
      }

      return relayState;
   }

   @Override
   public String getBaseLoginRedirectUrl(String username) throws Exception {
      throw new Exception("getBaseLoginRedirectUrl method must be defined in product authentication impl class");
   }

   @Override
   public String getBaseLoginRedirectUrl(String username, boolean isSAMLRequest) throws Exception {
      return null;
   }

   @Override
   public boolean isAccountConfiguredForIDMAuthn(String loginName, Long directoryID) throws Exception {
      return true;
   }

   @Override
   public boolean isAccountConfiguredForIDMAuthn(String loginName) throws Exception {
      return true;
   }

   @Override
   public HttpServletRequest getHttpRequest() throws Exception {
      throw new Exception("getHttpRequest method must be defined in product authentication impl class");
   }

   @Override
   public void generateResponse(JSONObject userDetails, JSONObject response) throws Exception {
      try {
         String loginName = userDetails.getString("loginName").trim();
         JSONObject samlResponseAttrs = IDMAuthenticationUtil.getSAMLResponseAttrs(loginName);
         response.put("hasSamlFormRedirection", true);
         response.put("ACS_URL", samlResponseAttrs.get("ACS_URL"));
         response.put("SAML_RESPONSE", samlResponseAttrs.get("SAML_RESPONSE"));
         response.put("RELAY_STATE", samlResponseAttrs.get("RELAY_STATE"));
         response.put("LOGIN_NAME", loginName);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while generating response " + var5.getMessage(), (Throwable)var5);
      }
   }

   @Override
   public int getSamlSessionTimeout() throws Exception {
      return -1;
   }

   @Override
   public int getDefaultSamlCertValidity() throws Exception {
      return 1;
   }
}
