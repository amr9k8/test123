package com.manageengine.ads.fw.appspane;

import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class AppsPaneFilter {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean doAction(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject config) throws IOException, ServletException {
      String redirect = null;
      String homePage = null;
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      HttpSession session = request.getSession();

      try {
         String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
         String uri = request.getRequestURI();
         String parentAppName = AppsPaneHandler.getParentApp();
         String productName = CommonUtil.getProductName();
         JSONObject featureDetails = FeatureUtil.getFeatureDetails("SINGLE_APPSPANE");
         redirect = config.optString("APPSPANE_REDIRECT_URL", null);
         homePage = config.optString("APPSPANE_HOMEPAGE_URL", null);
         session.setAttribute("homeURL", homePage);
         Boolean isSingleConsoleEnabled = AppsPaneHandler.isSingleConsoleEnabled();
         boolean isIntegrated = false;
         if (productName.equals(parentAppName)) {
            isIntegrated = true;
         } else {
            isIntegrated = CommonUtil.isProductIntegrated(parentAppName);
         }

         uri = uri.replace(contextPath, "");
         if (featureDetails.has("IS_ENABLED") && featureDetails.getBoolean("IS_ENABLED") && isIntegrated && isSingleConsoleEnabled) {
            if (isAppsPaneExcludedUrl(config, uri)) {
               return true;
            }

            if (!uri.equals("/") && config.optString("LOGOUT_URL").indexOf(uri) != -1) {
               CommonUtil.removeCookie(request, response, "APPS_PANE_LOADED");
               session.removeAttribute("IS_APPS_PANE_LOADED");
               return true;
            }

            if (uri.equals("/")
               || uri.contains(".do")
               || uri.contains("index.html")
               || config.has("HOMEPAGE_URL") && uri.contains(config.getString("HOMEPAGE_URL"))) {
               String appsPaneLoaded = "false";
               String isAppsPaneLoaded = "false";
               if (CommonUtil.getCookie(request, "APPS_PANE_LOADED") != null) {
                  appsPaneLoaded = CommonUtil.getCookie(request, "APPS_PANE_LOADED");
               }

               if ((String)session.getAttribute("IS_APPS_PANE_LOADED") != null) {
                  isAppsPaneLoaded = (String)session.getAttribute("IS_APPS_PANE_LOADED");
               } else if ("true".equalsIgnoreCase(appsPaneLoaded)) {
                  session.setAttribute("IS_APPS_PANE_LOADED", "true");
               }

               StringBuffer requestURL = ProxyUtil.getRequestURL(request);
               String queryString = request.getQueryString();
               String completeUrl;
               if (queryString == null) {
                  completeUrl = requestURL.toString();
               } else {
                  completeUrl = requestURL.append('?').append(queryString).toString();
               }

               if ("false".equals(appsPaneLoaded) && "false".equals(isAppsPaneLoaded)) {
                  session.setAttribute("IS_APPS_PANE_LOADED", "true");
                  CommonUtil.setCookie(
                     response,
                     "APPS_PANE_LOADED",
                     "true",
                     request.isSecure() && CommonUtil.isSecureCookieEnabled() && IntegrationUtil.areIntegratedProductsUsingHttps()
                  );
                  session.setAttribute("completeURL", completeUrl);
                  session.setAttribute("redirectURL", redirect);
                  response.sendRedirect(contextPath + homePage);
                  return false;
               }
            }
         } else {
            String reload = request.getParameter("RELOAD") != null ? request.getParameter("RELOAD") : "false";
            if (uri.contains("AppsHome.do") && "false".equalsIgnoreCase(reload)) {
               RequestDispatcher rqtDispatcher = request.getRequestDispatcher(redirect);
               if (response.isCommitted()) {
                  rqtDispatcher.include(request, response);
               } else {
                  rqtDispatcher.forward(request, response);
               }

               return false;
            }
         }
      } catch (Exception var20) {
         out.log(Level.INFO, "Exception in AppsPaneFilter: doAction()" + var20.getMessage());
      }

      return true;
   }

   public static boolean isAppsPaneExcludedUrl(JSONObject filterParams, String requestURI) {
      try {
         String excludedURLs = filterParams.optString("APPSPANE_EXCLUDE_URL_PATTERN", null);
         if (excludedURLs != null && Pattern.matches(excludedURLs, requestURI)) {
            return true;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in AppsPaneFilter: isAppsPaneExcludedUrl()" + var3.getMessage());
      }

      return false;
   }
}
