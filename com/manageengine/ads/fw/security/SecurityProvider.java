package com.manageengine.ads.fw.security;

import com.adventnet.iam.security.DefaultSecurityProvider;
import com.adventnet.iam.security.ParameterRule;
import com.adventnet.iam.security.SecurityRequestWrapper;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

public class SecurityProvider extends DefaultSecurityProvider {
   public List<ParameterRule> getDynamicParameterRules(HttpServletRequest request) {
      SecurityRequestWrapper securedRequest = SecurityRequestWrapper.getInstance(request);
      List<String> dynamicParams = securedRequest.getDynamicParamNames();
      if (dynamicParams != null && dynamicParams.size() != 0) {
         List<ParameterRule> retValue = new ArrayList<>(dynamicParams.size());

         for (String dynamicParamName : dynamicParams) {
            ParameterRule pr = new ParameterRule(dynamicParamName, null, 0, 10000, 0, 50, null, "escape");
            retValue.add(pr);
         }

         return retValue;
      } else {
         return null;
      }
   }
}
