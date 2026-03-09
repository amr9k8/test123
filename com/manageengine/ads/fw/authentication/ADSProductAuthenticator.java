package com.manageengine.ads.fw.authentication;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.delegation.role.RoleConstants;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ADSProductAuthenticator {
   protected static Logger out = Logger.getLogger("ADSLogger");
   protected static String service = "System";

   public Boolean isProductSuperAdmin(String loginName, String password) throws Exception {
      try {
         if (this.isValidProductUser(loginName, password)) {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, CommonUtil.getApplicationDomainName());
            List<String> rolesList = AuthDBUtil.getAuthorizedRoles(accountDO);

            for (String superAdminRole : RoleConstants.SUPER_ADMIN_ROLES) {
               if (rolesList.contains(superAdminRole)) {
                  return true;
               }
            }
         }
      } catch (Exception var9) {
         throw var9;
      }

      return false;
   }

   public Boolean isValidProductUser(String loginName, String password) throws Exception {
      return this.isValidUser(loginName, password, null, false);
   }

   public Boolean isValidUser(String loginName, String password, String domainName, boolean skipPasswordCheck) throws Exception {
      try {
         String applicationDomainName = domainName != null ? domainName : CommonUtil.getApplicationDomainName();
         DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, applicationDomainName);
         if (accountDO == null) {
            throw new Exception("00001000");
         } else if (!accountDO.containsTable("AaaAccount")) {
            throw new Exception("00001000");
         } else if (!accountDO.containsTable("AaaPassword")) {
            throw new Exception("00001000");
         } else {
            Row pstatsRow = accountDO.getRow("AaaPasswordStatus");
            if (pstatsRow != null && pstatsRow.get("STATUS").equals("BADLOGIN")) {
               throw new Exception("00002000");
            } else if (ADSAuthenticatorUtil.isUserBlocked(loginName, applicationDomainName)) {
               throw new Exception("00002000");
            } else {
               try {
                  ADSAuthenticatorUtil.isUserDisabled(accountDO);
               } catch (Exception var13) {
                  if (var13.getMessage().equals("ads.login.authentication_error_user_is_disabled")) {
                     throw new Exception("00006000");
                  }

                  if (var13.getMessage().equals("ads.login.authentication_error_user_acc_is_deactivated")) {
                     throw new Exception("00007000");
                  }

                  if (var13.getMessage().equals("ads.login.authentication_error_user_acc_is_locked")) {
                     throw new Exception("00008000");
                  }
               }

               if (!skipPasswordCheck) {
                  if (applicationDomainName.equals(CommonUtil.getApplicationDomainName())) {
                     Row passwordRow = accountDO.getFirstRow("AaaPassword");
                     String passwordFromDb = (String)passwordRow.get("PASSWORD");
                     String salt = (String)passwordRow.get("SALT");
                     String algorithm = (String)passwordRow.get("ALGORITHM");
                     String encPassword = AuthUtil.getEncryptedPassword(password, salt, algorithm);
                     if (!passwordFromDb.equals(encPassword)) {
                        ADSAuthenticatorUtil.updateLoginStatusWithoutCaptcha(loginName, applicationDomainName, "failed");
                        throw new Exception("00003000");
                     }
                  } else {
                     this.authenticateADUser(loginName, password, applicationDomainName);
                  }

                  ADSAuthenticatorUtil.updateLoginStatusWithoutCaptcha(loginName, applicationDomainName, "success");
               }

               return true;
            }
         }
      } catch (Exception var14) {
         throw new Exception(ADSErrorHandler.getErrorObject(var14.getMessage()).toString());
      }
   }

   public Boolean isProductSuperAdmin(HttpServletRequest request) throws Exception {
      try {
         String domainName = "";
         if (AuthUtil.getUserCredential() != null) {
            Credential userCredential = AuthUtil.getUserCredential();
            domainName = userCredential.getDomainName();
         }

         String loginName = request.getUserPrincipal().getName();
         if (domainName.equalsIgnoreCase(CommonUtil.getApplicationDomainName())) {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, "System", CommonUtil.getApplicationDomainName());
            List<String> rolesList = AuthDBUtil.getAuthorizedRoles(accountDO);

            for (String superAdminRole : RoleConstants.SUPER_ADMIN_ROLES) {
               if (rolesList.contains(superAdminRole)) {
                  return true;
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return false;
   }

   public boolean isValidToLogin(String loginName, String domainName) throws Exception {
      return true;
   }

   public boolean authenticateADUser(String loginName, String password, String domainName) throws Exception {
      String status = null;

      try {
         Properties statusProp = ADSNativeHandler.DomainUserADAuth(null, domainName, loginName, password, null);
         status = statusProp.getProperty("Status");
      } catch (ADSADException var6) {
         status = var6.getExceptionMsg();
      }

      if ("success".equalsIgnoreCase(status)) {
         return true;
      } else if (status != null && status.equalsIgnoreCase("ads.domain_confg.native.failure.given_servers_not_opertional")) {
         throw new Exception("00005000");
      } else {
         throw new Exception("00003000");
      }
   }

   public Boolean isSuperAdmin(String loginName, String password, String domainName, boolean skipPasswordCheck) throws Exception {
      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         if (this.isValidUser(loginName, password, domainName, skipPasswordCheck)) {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, domainName);
            List<String> rolesList = AuthDBUtil.getAuthorizedRoles(accountDO);

            for (String superAdminRole : RoleConstants.SUPER_ADMIN_ROLES) {
               if (rolesList.contains(superAdminRole)) {
                  return true;
               }
            }
         }
      } catch (Exception var11) {
         throw var11;
      }

      return false;
   }
}
