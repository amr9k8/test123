package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import java.util.Properties;
import javax.security.auth.login.LoginException;

public class ADSSPProductAuthenticator extends ADSProductAuthenticator {
   public Boolean isProductSuperAdmin(String loginName, String password) throws Exception {
      try {
         if (this.isValidProductUser(loginName, password)) {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, CommonUtil.getApplicationDomainName());
            Long loginId = (Long)accountDO.getFirstRow("AaaLogin").get("LOGIN_ID");
            return ADMPRoleHandler.isAdminUser(loginId);
         }
      } catch (Exception var5) {
         throw var5;
      }

      return false;
   }

   public boolean isValidToLogin(String loginName, String domainName) throws Exception {
      Boolean result = false;

      try {
         result = UserUtil.isValidToLogin(loginName, domainName);
      } catch (LoginException var5) {
         var5.printStackTrace();
         throw new LoginException(var5.getMessage());
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return result;
   }

   public boolean authenticateADUser(String loginName, String password, String domainName) throws Exception {
      Properties statusProp = ADHandler.DomainUserADAuth(null, domainName, loginName, password, null);
      String auth = statusProp.getProperty("IsAuthenticated");
      Boolean isAuthenticated = auth != null && !auth.equalsIgnoreCase("false");
      if (isAuthenticated) {
         return true;
      } else {
         String status = statusProp.getProperty("Status");
         if (status == null) {
            status = statusProp.getProperty("Bind_Error");
         }

         if (status.equals("adssp.error.native.domainutil.servers_not_operational")) {
            throw new Exception("00005000");
         } else {
            throw new Exception("00003000");
         }
      }
   }

   public Boolean isSuperAdmin(String loginName, String password, String domainName, boolean skipPasswordCheck) throws Exception {
      try {
         if (!domainName.equals(CommonUtil.getApplicationDomainName())) {
            domainName = DomainHandler.getMatchingDomainName(domainName);
         }

         if (this.isValidUser(loginName, password, domainName, skipPasswordCheck)) {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, service, domainName);
            Long loginId = (Long)accountDO.getFirstRow("AaaLogin").get("LOGIN_ID");
            return ADMPRoleHandler.isAdminUser(loginId);
         }
      } catch (Exception var7) {
         throw var7;
      }

      return false;
   }
}
