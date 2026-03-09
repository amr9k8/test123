package com.manageengine.idmf.fw.sas.authentication.providers;

import com.adventnet.iam.AuthAPI;
import com.manageengine.idmf.fw.authentication.IDMBaseAuthenticationImpl;
import com.manageengine.idmf.fw.sas.util.IDMIAMUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IDMBaseIAMAuthenticationImpl extends IDMBaseAuthenticationImpl {
   private static Logger logger = Logger.getLogger(IDMBaseIAMAuthenticationImpl.class.getName());

   @Deprecated
   @Override
   public boolean authenticate(String loginName, String password, Long authenticatorId, String ipAddress, String userAgent) throws Exception {
      try {
         AuthAPI authAPI = IDMIAMUtil.getInstance().getAuthApi();
         authAPI.authenticateV1(loginName, password, System.getProperty("service.name"), ipAddress, userAgent, false);
         return true;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while user trying to authenticate :: " + var7.getMessage(), (Throwable)var7);
         return false;
      }
   }
}
