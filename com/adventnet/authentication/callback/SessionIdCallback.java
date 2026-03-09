package com.adventnet.authentication.callback;

import java.io.Serializable;
import javax.security.auth.callback.Callback;

public class SessionIdCallback implements Callback, Serializable {
   private Object sessionId = null;

   public void setSessionId(Object sessionId) {
      this.sessionId = sessionId;
   }

   /** @deprecated */
   public Long getSessionId() {
      return (Long)this.sessionId;
   }

   public Object getSessionID() {
      return this.sessionId;
   }
}
