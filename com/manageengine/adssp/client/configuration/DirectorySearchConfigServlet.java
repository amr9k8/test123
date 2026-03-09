package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.workflow.WFConstants;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class DirectorySearchConfigServlet implements WFConstants {
   private static volatile DirectorySearchConfigServlet instance = null;

   public static DirectorySearchConfigServlet getInstance() {
      if (instance == null) {
         synchronized (DirectorySearchConfigServlet.class) {
            if (instance == null) {
               instance = new DirectorySearchConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getDirectorySearchConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      session.setAttribute("IS_FROM_SEARCH", true);
      JSONObject searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(1L, request);
      String domainName = AuthUtil.getUserCredential().getDomainName();
      if (!CommonUtil.isADSSPDomain(domainName)) {
         JSONObject domainVsOusDetails = (JSONObject)searchProfile.get("DOMAIN_VS_OUS_DETAILS");
         JSONObject domainVsOus = (JSONObject)searchProfile.get("DOMAIN_VS_OUS");
         JSONObject tempDomainVsOusDetails = new JSONObject();
         JSONObject tempDomainVsOus = new JSONObject();
         if (domainVsOusDetails.has(domainName)) {
            tempDomainVsOusDetails.put(domainName, domainVsOusDetails.get(domainName));
            tempDomainVsOus.put(domainName, domainVsOus.get(domainName));
         }

         searchProfile.put("DOMAIN_VS_OUS_DETAILS", tempDomainVsOusDetails);
         searchProfile.put("DOMAIN_VS_OUS", tempDomainVsOus);
      }

      JSONArray domainList = DomainHandler.getDomainListObject();
      responseObj.put("CONFIGURED_DOMAINS", domainList);
      List unAuthDN = DirectorySearchHandler.getUnAuthDomains(1L, domainList);
      searchProfile.put("UNAUTH_ENABLED_DOMAINS", unAuthDN);
      responseObj.put("SEARCH_PROFILE", searchProfile);
      JSONArray policyDetails = PolicyHandler.getPolicyProps(rb);
      JSONArray policyDetailArray = new JSONArray();

      for (int i = 0; i < policyDetails.length(); i++) {
         JSONObject policyData = policyDetails.getJSONObject(i);
         JSONObject policyDetail = new JSONObject();
         policyDetail.put("POLICY_NAME", policyData.optString("POLICY_NAME", null));
         policyDetail.put("POLICY_ID", policyData.optString("POLICY_ID", null));
         policyDetailArray.put(policyDetail);
      }

      responseObj.put("ALL_POLICY_DETAIL", policyDetailArray);
      responseObj.put("ACCESS_URL", AccessURLHandler.getAccessURL());
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updateDirectorySearchConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      DirectorySearchHandler.getInstance().setSearchProfileDetails(request);
      JSONObject searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(1L);
      String domainName = AuthUtil.getUserCredential().getDomainName();
      if (!CommonUtil.isADSSPDomain(domainName)) {
         JSONObject domainVsOusDetails = (JSONObject)searchProfile.get("DOMAIN_VS_OUS_DETAILS");
         JSONObject domainVsOus = (JSONObject)searchProfile.get("DOMAIN_VS_OUS");
         JSONObject tempDomainVsOusDetails = new JSONObject();
         JSONObject tempDomainVsOus = new JSONObject();
         if (domainVsOusDetails.has(domainName)) {
            tempDomainVsOusDetails.put(domainName, domainVsOusDetails.get(domainName));
            tempDomainVsOus.put(domainName, domainVsOus.get(domainName));
         }

         searchProfile.put("DOMAIN_VS_OUS_DETAILS", tempDomainVsOusDetails);
         searchProfile.put("DOMAIN_VS_OUS", tempDomainVsOus);
      }

      JSONArray domainList = DomainHandler.getDomainListObject();
      List unAuthDN = DirectorySearchHandler.getUnAuthDomains(1L, domainList);
      searchProfile.put("UNAUTH_ENABLED_DOMAINS", unAuthDN);
      responseObj.put("SEARCH_PROFILE", searchProfile);
      responseObj.put("sSTATUS", "adssp.config.employee_search.saved_successfully");
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
