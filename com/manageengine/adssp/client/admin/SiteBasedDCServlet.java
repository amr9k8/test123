package com.manageengine.adssp.client.admin;

import com.manageengine.adssp.server.admin.SiteBasedDCHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SiteBasedDCServlet {
   private static volatile SiteBasedDCServlet instance = null;
   private static Logger logger = Logger.getLogger(SiteBasedDCHandler.class.getName());

   public static SiteBasedDCServlet getInstance() {
      if (instance == null) {
         synchronized (SiteBasedDCServlet.class) {
            if (instance == null) {
               instance = new SiteBasedDCServlet();
            }
         }
      }

      return instance;
   }

   public void getDomainData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         responseObject.put("DOMAIN_DETAILS", DomainHandler.getDomainListObject());
         responseObject.put("message", "adssp.common.text.success");
      } catch (Exception var5) {
         responseObject.put("message", "adssp.common.text.failure");
         logger.log(Level.SEVERE, "Exception while getting domain data:: " + var5.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void getDCsForGUID(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         String domainName = requestObject.optString("DOMAIN_NAME", null);
         boolean isRequestForValidDomain = SiteBasedDCHandler.isRequestForValidDomain(domainName);
         if (!isRequestForValidDomain) {
            responseObject.put("eSTATUS", "adssp.admin.systemutils.dc_configuration.site_based_dc.access_denied_for_domain");
            CommonUtil.setResponseJSON(request, response, responseObject);
            return;
         }

         String selectedGUID = requestObject.optString("SEL_GUID", null);
         String navigationDetails = requestObject.optString("NAVIGATION_DETAILS", null);
         String isChangeDomain = requestObject.optString("IS_CHANGE_DOMAIN", null);
         boolean isSearchMode = requestObject.optBoolean("IS_SEARCH_MODE", false);
         String searchData = requestObject.optString("SEARCH_QUERY", null);
         searchData = StringUtil.decodeURIComponent(searchData);
         if (navigationDetails != null) {
            navigationDetails = navigationDetails.replaceAll("&quot;", "\"");
         }

         JSONObject navigationAndSearchData = new JSONObject();
         navigationAndSearchData.put("navigationDetails", navigationDetails);
         navigationAndSearchData.put("isSearchMode", isSearchMode);
         navigationAndSearchData.put("searchData", searchData);
         if (isChangeDomain != null && isChangeDomain.equalsIgnoreCase("true")) {
            SiteBasedDCHandler.clearDeletedDcInDcMappingTable(domainName);
         }

         responseObject = SiteBasedDCHandler.getDCsForGUID(selectedGUID, domainName, navigationAndSearchData);
      } catch (Exception var13) {
         responseObject.put("eSTATUS", "adssp.common.text.failure");
         logger.log(Level.SEVERE, "Exception while getting DC list for the OU GUID:: " + var13.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void updateDCsForOU(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      String message = "adssp.common.text.success_update";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         String OUAndDcData = requestObject.optString("DATA_MODEL", null);
         OUAndDcData = StringUtil.decodeURIComponent(OUAndDcData);
         String domainName = requestObject.optString("DOMAIN_NAME", null);
         boolean isRequestForValidDomain = SiteBasedDCHandler.isRequestForValidDomain(domainName);
         if (!isRequestForValidDomain) {
            responseObject.put("eSTATUS", "adssp.admin.systemutils.dc_configuration.site_based_dc.access_denied_for_domain");
            CommonUtil.setResponseJSON(request, response, responseObject);
            return;
         }

         boolean overWriteDCUpdater = requestObject.optBoolean("OVER_WRITE_PB_DCS");
         responseObject.put("message", message);
         responseObject = SiteBasedDCHandler.updateDCForOU(new JSONObject(OUAndDcData), domainName, overWriteDCUpdater, rb);
         CommonUtil.setResponseJSON(request, response, responseObject);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception while updating the DC's for OUs:: " + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", "adssp.common.text.failure");
         CommonUtil.setResponseJSON(request, response, responseObject);
      }
   }
}
