package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.iprestriction.IPRestrictionFilter;
import java.net.InetAddress;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ClusterFilter {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static boolean doAction(HttpServletRequest request, HttpServletResponse response, JSONObject filterParams) {
      Boolean FILTER_PASSED = Boolean.TRUE;
      Boolean FILTER_FAILED = Boolean.FALSE;
      if (!ClusterUtil.isClusteringEnabled()) {
         return FILTER_PASSED;
      } else {
         String reqURI = request.getRequestURI().replace("//", "/");
         if (isNodeAccessRestricted(request)) {
            return redirectToRestrictionPage(request, response, filterParams) ? FILTER_FAILED : FILTER_PASSED;
         } else if ((!ClusterUtil.isPrimaryNode() || ClusterUtil.isRequestFromLoadBalancer(request) && reqURI.matches("/servlet/UpdateProductDetails.*"))
            && ClusterUtil.isPrimaryNodeAPI(reqURI)) {
            Map<String, Object> dbSyncNodeDetails = ClusterUtil.getPrimaryNodeDetails();
            StringBuilder redirectURL = new StringBuilder();
            redirectURL.append(request.getScheme());
            redirectURL.append("://");
            redirectURL.append(dbSyncNodeDetails.get("NODE_IP"));
            redirectURL.append(":");
            redirectURL.append(dbSyncNodeDetails.get("NODE_PORT"));
            redirectURL.append(request.getRequestURI());
            redirectURL.append("?");
            String queryString = request.getQueryString();
            if (queryString != null) {
               redirectURL.append(queryString);
            }

            response.setStatus(307);
            response.setHeader("Location", redirectURL.toString());
            return FILTER_FAILED;
         } else {
            return FILTER_PASSED;
         }
      }
   }

   private static boolean redirectToRestrictionPage(HttpServletRequest request, HttpServletResponse response, JSONObject filterParams) {
      Boolean REQUEST_REDIRECTED = Boolean.TRUE;

      try {
         String requestURI = request.getRequestURI().replace(request.getContextPath(), "").replace("//", "/");
         String redirectURL = filterParams.optString("CLUSTER_NODE_RESTRICTION_REDIRECT_URL", "");
         String excludeURL = filterParams.optString("CLUSTER_NODE_RESTRICTION_EXCLUDE_URL_PATTERN", "");
         excludeURL = filterParams.has("CLUSTER_NODE_RESTRICTION_REDIRECT_URL")
            ? excludeURL + "|" + filterParams.get("CLUSTER_NODE_RESTRICTION_REDIRECT_URL")
            : excludeURL;
         if (Pattern.matches(excludeURL, requestURI)) {
            return !REQUEST_REDIRECTED;
         } else {
            request.getRequestDispatcher(redirectURL).forward(request, response);
            return REQUEST_REDIRECTED;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception ", (Throwable)var7);
         return !REQUEST_REDIRECTED;
      }
   }

   private static boolean isNodeAccessRestricted(HttpServletRequest request) {
      Boolean ACCESS_DENIED = Boolean.TRUE;
      Boolean ACCESS_ALLOWED = Boolean.FALSE;

      try {
         if (!ClusterUtil.getClusterParam("RESTRICT_SECODARY_NODE_URL", Boolean.FALSE)) {
            return ACCESS_ALLOWED;
         } else if (!ClusterUtil.isPrimaryNode() && !ClusterUtil.isRequestFromLoadBalancer(request)) {
            InetAddress reqAddr = InetAddress.getByName(request.getRemoteAddr());
            return IPRestrictionFilter.isLocalMachineAddress(reqAddr) ? ACCESS_ALLOWED : ACCESS_DENIED;
         } else {
            return ACCESS_ALLOWED;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception ", (Throwable)var4);
         return ACCESS_ALLOWED;
      }
   }
}
