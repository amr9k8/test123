package com.manageengine.ads.fw.common.security;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;

public class WhiteListedRequestUtil {
   public RequestDispatcher getRequestDispatcher(HttpServletRequest request, String url, String allowedContext) throws IllegalAccessException {
      String normalizedURI = SecurityUtil.getNormalizedURI(url);
      if (allowedContext == null) {
         allowedContext = CommonUtil.getADSProductDetails(CommonUtil.getProductName()).optString("CONTEXT");
      }

      if (normalizedURI.startsWith(allowedContext)) {
         return request.getRequestDispatcher(normalizedURI);
      } else {
         throw new IllegalAccessException();
      }
   }
}
