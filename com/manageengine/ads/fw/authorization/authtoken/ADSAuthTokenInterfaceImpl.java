package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSAuthTokenInterfaceImpl implements ADSAuthTokenInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public boolean isScopesRestricted() {
      return true;
   }

   @Override
   public Set<Long> getScopeIDs() {
      List roles = (List)(AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getRoles() : new ArrayList());
      return ADSAuthScopeHandler.getScopes(roles);
   }

   @Override
   public boolean canShowAllToken() {
      return true;
   }

   @Override
   public Long getAccountID() {
      return AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getAccountId() : -1L;
   }

   @Override
   public Set<Long> getRoles(Long accountId) {
      Set<Long> roles = new HashSet<>();
      String tableName = "AaaAuthorizedRole";

      try {
         Criteria criteria = new Criteria(Column.getColumn("AaaAuthorizedRole", "ACCOUNT_ID"), accountId, 0);
         DataObject table = CommonUtil.getPersistence().get("AaaAuthorizedRole", criteria);
         if (!table.isEmpty()) {
            Iterator itr = table.getRows("AaaAuthorizedRole");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               roles.add((Long)row.get(2));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return roles;
   }

   @Override
   public boolean isAccountExists(Long accountId) {
      try {
         String tableName = "AaaAccount";
         Criteria criteria = new Criteria(Column.getColumn("AaaAccount", "ACCOUNT_ID"), accountId, 0);
         DataObject table = CommonUtil.getPersistence().get("AaaAccount", criteria);
         return !table.isEmpty();
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
         return false;
      }
   }

   @Override
   public Set<String> getAccessAllowedRoles() {
      Set<String> roles = new HashSet<>();
      roles.add("Admin");
      roles.add("Administrator");
      return roles;
   }

   @Override
   public Credential constructCredential(String userName, String serviceName, String domainName) {
      domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
      return AuthDBUtil.constructCredential(userName, serviceName, domainName);
   }
}
