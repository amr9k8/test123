package com.adventnet.authentication.callback;

import java.io.Serializable;
import javax.security.auth.callback.Callback;
import javax.servlet.http.HttpServletRequest;

public class ServletCallback implements Callback, Serializable {
   private HttpServletRequest request = null;

   public void setHttpServletRequest(HttpServletRequest request) {
      this.request = request;
   }

   public HttpServletRequest getHttpServletRequest() {
      return this.request;
   }
}
