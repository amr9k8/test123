package com.adventnet.sym.adsm.common.server.security;

import com.adventnet.iam.security.ActionRule;
import com.adventnet.iam.security.DefaultSecurityProvider;
import com.adventnet.iam.security.ParameterRule;
import com.adventnet.iam.security.RollingWindowThrottleRule;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.ThrottleRule;
import com.adventnet.iam.security.ThrottlesRule;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthRequestHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SecurityProvider extends DefaultSecurityProvider {
   private static final Logger LOGGER = Logger.getLogger(SecurityProvider.class.getName());
   private static HashMap<String, JSONObject> customThrottling = null;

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

   public void setCORSResponseHeaders(HttpServletRequest request, HttpServletResponse response, ActionRule rule) {
      try {
         JSONObject urlPaths = IDMOAuthRequestHandler.getURLPaths(request.getPathInfo());
         if (request.getRequestURI().startsWith("/sso/oauth/")
            && IDMOAuthHandler.isValidOrigin(urlPaths.optString("CONFIG_IDENTIFIER"), request.getHeader("Origin"))) {
            response.setHeader("Access-Control-Allow-Origin", request.getHeader("Origin"));
            response.setHeader("Access-Control-Allow-Headers", "Authorization");
            response.setHeader("Access-Control-Allow-Methods", rule.getMethod());
            response.setHeader("Vary", "Origin");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setCORSResponseHeaders ::" + var5.getMessage(), (Throwable)var5);
      }
   }

   public List<ThrottleRule> getDynamicThrottleRuleList(HttpServletRequest request, ActionRule actionRule, ThrottlesRule throttlesRule, String throttlesName) {
      List<ThrottleRule> throttleRules = new ArrayList<>();
      if (customThrottling == null) {
         customThrottling = SecurityHandler.getCustomThrottling();
      }

      if (customThrottling.containsKey(actionRule.getPath())) {
         JSONObject urlConfiguration = customThrottling.get(actionRule.getPath());
         throttleRules.add(
            new RollingWindowThrottleRule(
               urlConfiguration.optString("duration"), urlConfiguration.optInt("threshold"), urlConfiguration.optString("lock-period")
            )
         );
      }

      return throttleRules;
   }
}
