package com.adventnet.sym.common.filter;

import javax.servlet.http.HttpServletRequest;

public class AssociateCredential extends com.adventnet.authentication.filter.AssociateCredential {
   protected boolean ignoreCredentialForRequest(HttpServletRequest hreq, String reqURI) {
      return reqURI != null && reqURI.endsWith(".html") ? false : super.ignoreCredentialForRequest(hreq, reqURI);
   }
}
