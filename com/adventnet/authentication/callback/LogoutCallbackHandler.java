package com.adventnet.authentication.callback;

import java.io.IOException;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.UnsupportedCallbackException;

public class LogoutCallbackHandler implements CallbackHandler, Serializable {
   private static Logger logger = Logger.getLogger(LogoutCallbackHandler.class.getName());
   private Object sessionId = null;

   public LogoutCallbackHandler(Long sessionId) {
      logger.log(Level.FINEST, "LogoutCallbackHandler initialized with serviceId : {0}", new Object[]{sessionId});
      this.sessionId = sessionId;
   }

   public LogoutCallbackHandler(Object sessionId) {
      logger.log(Level.FINEST, "LogoutCallbackHandler initialized with serviceId : {0}", new Object[]{sessionId});
      this.sessionId = sessionId;
   }

   @Override
   public void handle(Callback[] callbacks) throws IOException, UnsupportedCallbackException {
      for (Callback callback : callbacks) {
         if (callback instanceof SessionIdCallback) {
            ((SessionIdCallback)callback).setSessionId(this.sessionId);
            logger.log(Level.FINEST, "sessionId set in ServiceCallback");
         } else {
            logger.log(Level.INFO, "Unknown callback handler obtained in SimpleCallbackHandler.handle : {0}", callback);
         }
      }
   }
}
