package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.Properties;

public class ADAuthHandler {
   public static Properties getDomainDetails(String domainName, String columnName) {
      return com.manageengine.adssp.server.authentication.ADAuthHandler.getDomainDetails(domainName, columnName);
   }

   public static Properties getLoginUserDetails(Long loginID) {
      return com.manageengine.adssp.server.authentication.ADAuthHandler.getLoginUserDetails(loginID);
   }

   public static DataObject getAccountDO(String loginName, String domainName, String serviceName) throws DataAccessException {
      return com.manageengine.adssp.server.authentication.ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
   }

   public static Properties getLoginUserDetails(String upn, String preferedDomainName) {
      return com.manageengine.adssp.server.authentication.ADAuthHandler.getLoginUserDetails(upn, preferedDomainName);
   }
}
