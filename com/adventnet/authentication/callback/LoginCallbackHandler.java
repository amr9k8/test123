package com.adventnet.authentication.callback;

import java.io.IOException;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.callback.UnsupportedCallbackException;
import javax.servlet.http.HttpServletRequest;

public class LoginCallbackHandler implements CallbackHandler, Serializable {
   private static Logger logger = Logger.getLogger(LoginCallbackHandler.class.getName());
   private String loginName = null;
   private String password = null;
   private String serviceName = null;
   private String domainName = null;
   private HttpServletRequest request = null;

   public LoginCallbackHandler(String loginName, String password, String serviceName, HttpServletRequest request, String domainName) {
      logger.log(
         Level.FINEST,
         "LoginCallbackHandler initialized with loginname : {0}, password, service : {1} and request : {2}",
         new Object[]{"*****", serviceName, request}
      );
      this.loginName = loginName;
      this.domainName = domainName;
      this.password = password;
      this.serviceName = serviceName;
      this.request = request;
      logger.log(Level.INFO, "domainName :: [{0}] and loginName :: [{1}]", new Object[]{domainName, "*****"});
   }

   @Override
   public void handle(Callback[] callbacks) throws IOException, UnsupportedCallbackException {
      for (Callback callback : callbacks) {
         if (callback instanceof NameCallback) {
            ((NameCallback)callback).setName(this.loginName);
            logger.log(Level.FINEST, "Loginname set in NameCallback");
         } else if (callback instanceof PasswordCallback) {
            ((PasswordCallback)callback).setPassword(this.password.toCharArray());
            logger.log(Level.FINEST, "Password set in PasswordCallback");
         } else if (callback instanceof ServiceCallback) {
            ((ServiceCallback)callback).setServiceName(this.serviceName);
            logger.log(Level.FINEST, "ServiceName set in ServiceCallback");
         } else if (callback instanceof ServletCallback) {
            ((ServletCallback)callback).setHttpServletRequest(this.request);
            logger.log(Level.FINEST, "ServletRequest set in ServletCallback");
         } else if (callback instanceof DomainCallback) {
            ((DomainCallback)callback).setDomainName(this.domainName);
            logger.log(Level.FINEST, "domainName set in DomainCallback");
         } else {
            logger.log(Level.FINEST, "Unknown callback handler obtained in LoginCallbackHandler.handle : {0}", callback);
         }
      }
   }
}
