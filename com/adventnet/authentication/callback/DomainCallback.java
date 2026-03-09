package com.adventnet.authentication.callback;

import java.io.Serializable;
import javax.security.auth.callback.Callback;

public class DomainCallback implements Callback, Serializable {
   private String domainName = null;

   public void setDomainName(String domainName) {
      this.domainName = domainName;
   }

   public String getDomainName() {
      return this.domainName;
   }
}
