package com.manageengine.ads.fw.filter;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIFilter;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.api.URIRouteFilter;
import com.manageengine.ads.fw.appspane.AppsPaneFilter;
import com.manageengine.ads.fw.iprestriction.IPRestrictionFilter;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterFilter;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.sso.CustomSSOFilter;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOFilter;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSFilter implements Filter {
   private static Logger out = Logger.getLogger("ADSLogger");
   private FilterConfig filterConfig = null;
   private JSONObject filterParams = new JSONObject();
   private String excludeURLs = null;

   public void init(FilterConfig filterConfig) throws ServletException {
      this.filterParams = getFilterParams();
      this.filterConfig = filterConfig;
      this.excludeURLs = filterConfig.getInitParameter("exclude");

      try {
         SecurityFilter.init(filterConfig, this.filterParams);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in ADSFilter: init():", (Throwable)var3);
      }
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      String reqURI = request.getRequestURI();
      String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
      reqURI = reqURI.replace(contextPath, "");
      reqURI = reqURI.replace("//", "/");
      boolean haveSetCredential = RestAPI.setUserCredentialsForRestAPI(request, this.filterParams);

      try {
         if (SecurityUtil.isMatches(this.excludeURLs, reqURI) || this.doSubFilters(servletRequest, servletResponse, filterChain, reqURI)) {
            filterChain.doFilter(request, response);
         }
      } finally {
         if (RestAPIUtil.isRestAPIRequest(request, this.filterParams)) {
            RestAPIFilter.doCleanUpTask(request, response);
         }
      }

      if (haveSetCredential) {
         AuthUtil.flushCredentials();
      }

      if (request.getAttribute("TEMP_FILES") != null) {
         try {
            FileUtil.deleteTempFiles((ArrayList)request.getAttribute("TEMP_FILES"));
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      }
   }

   private boolean doSubFilters(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain, String reqURI) {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      HttpSession session = request.getSession();
      JSONObject featureDetails = FeatureUtil.getFeatures();
      String contextPath = request.getContextPath() != null ? request.getContextPath() : "";

      try {
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && !ClusterFilter.doAction(request, response, this.filterParams)) {
            return false;
         }

         if (!IPRestrictionFilter.doAction(request, response, this.filterParams)) {
            return false;
         }

         if (session.getAttribute("ADSTFACookie") != null) {
            response.addCookie((Cookie)session.getAttribute("ADSTFACookie"));
            session.removeAttribute("ADSTFACookie");
         }

         if (URIRouteFilter.isRoutingRequired(servletRequest, servletResponse, filterChain)) {
            request.getRequestDispatcher((String)request.getAttribute("routeURL")).forward(servletRequest, servletResponse);
            return false;
         }

         String urlPattern = this.filterParams.optString("URL_PATTERN", null);
         if (urlPattern != null && Pattern.matches(urlPattern, reqURI)) {
            String excludedURLs = this.filterParams.optString("EXCLUDE_URL_PATTERN", null);
            if (excludedURLs == null || !Pattern.matches(excludedURLs, reqURI)) {
               if (session.getAttribute("IS_COOKIE_SSO_AUTHENTICATED") == null || request.getUserPrincipal() != null) {
                  JSONObject customSSO = featureDetails.has("CUSTOM_SSO") ? featureDetails.getJSONObject("CUSTOM_SSO") : new JSONObject();
                  boolean isCustomSSOFeatureEnabled = customSSO.has("IS_ENABLED") ? customSSO.getBoolean("IS_ENABLED") : false;
                  boolean isIntegrated = CommonUtil.isProductIntegrated();
                  String ssoStatus = CommonUtil.getCentralizedSettings("CUSTOM_SSO");
                  boolean isCustomSSOSettingDisabled = ssoStatus != null && ssoStatus.equalsIgnoreCase("false");
                  if (isIntegrated && isCustomSSOFeatureEnabled && !isCustomSSOSettingDisabled) {
                     CustomSSOFilter.doAction(servletRequest, servletResponse, this.filterParams);
                  }
               }

               boolean isNTLMSSOAuthenticated = session.getAttribute("IS_NTLM_SSO_AUTHENTICATED") != null
                  ? (Boolean)session.getAttribute("IS_NTLM_SSO_AUTHENTICATED")
                  : false;
               if (!isNTLMSSOAuthenticated) {
                  JSONObject ntlmSSO = featureDetails.has("CENTRALIZED_NTLM_SSO") ? featureDetails.getJSONObject("CENTRALIZED_NTLM_SSO") : new JSONObject();
                  boolean isNtlmFilterEnabled = ntlmSSO.has("IS_ENABLED") ? ntlmSSO.getBoolean("IS_ENABLED") : false;
                  boolean isAuthenticatedUsingCookie = session.getAttribute("sso_type") != null
                     ? ((String)session.getAttribute("sso_type")).equalsIgnoreCase("cookie")
                     : false;
                  if (!isAuthenticatedUsingCookie
                     && isNtlmFilterEnabled
                     && NTLMSSOUtil.isSSOEnabled()
                     && NTLMSSOUtil.isNTLMJarPresent()
                     && !NTLMSSOFilter.doAction(servletRequest, servletResponse, filterChain, this.filterParams)) {
                     return false;
                  }
               }
            }
         }

         if (!RestAPIUtil.isRestAPIRequest(request, this.filterParams)) {
            if (!RestAPIUtil.isProductAPIAllowedOnDemo(request, response)) {
               return false;
            }
         } else if (!RestAPIFilter.doAction(servletRequest, servletResponse, this.filterParams, this.filterConfig)) {
            return false;
         }

         String redirect = this.filterParams.optString("APPSPANE_REDIRECT_URL", null);
         request.setAttribute("redirect_url", contextPath + "/" + redirect);
         JSONObject singleAppsPane = featureDetails.has("SINGLE_APPSPANE") ? featureDetails.getJSONObject("SINGLE_APPSPANE") : new JSONObject();
         boolean isAppsPaneEnabled = singleAppsPane.has("IS_ENABLED") ? singleAppsPane.getBoolean("IS_ENABLED") : false;
         if (this.filterParams.has("APPSPANE_URL_PATTERN")) {
            urlPattern = this.filterParams.optString("APPSPANE_URL_PATTERN", null);
         }

         if (isAppsPaneEnabled
            && urlPattern != null
            && Pattern.matches(urlPattern, reqURI)
            && (!AppsPaneFilter.isAppsPaneExcludedUrl(this.filterParams, reqURI) || reqURI.contains("AppsHome.do"))
            && !AppsPaneFilter.doAction(servletRequest, servletResponse, this.filterParams)) {
            return false;
         }

         if (SecurityFilter.doAction(servletRequest, servletResponse, this.filterParams, featureDetails, reqURI, filterChain)) {
            return false;
         }
      } catch (Exception var17) {
         out.log(Level.INFO, "Exception in ADSFilter: doFilter():", (Throwable)var17);
      }

      return true;
   }

   public void destroy() {
   }

   private static JSONObject getFilterParams() {
      JSONObject params = new JSONObject();
      String tableName = "ADSFilterParams";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         DataObject dO = CommonUtil.getPersistence().get(tableName, c);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               params.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return params;
   }
}
