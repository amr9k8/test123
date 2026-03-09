package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainInterface;
import java.util.List;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSDomainImpl implements ADSDomainInterface {
   public JSONObject getDomainDetails(String domainName, String guid) throws Exception {
      return this.getDomainDetails(domainName, true);
   }

   private JSONObject getDomainDetails(String domainName, boolean includePassword) throws Exception {
      JSONObject domainDetails = new JSONObject();
      JSONObject domain = DomainHandler.getDomainDetails(domainName);
      if (domain.has("DOMAIN_NAME")) {
         domainDetails.put("DOMAIN_NAME", domain.has("DOMAIN_NAME") ? domain.optString("DOMAIN_NAME", null) : null);
         domainDetails.put("DOMAIN_DNS_NAME", domain.has("DOMAIN_DNS_NAME") ? domain.optString("DOMAIN_DNS_NAME", null) : null);
         domainDetails.put("DOMAIN_FLAT_NAME", domain.has("DOMAIN_FLAT_NAME") ? domain.optString("DOMAIN_FLAT_NAME", null) : null);
         domainDetails.put("DEFAULT_NAMING_CONTEXT", domain.has("DEFAULT_NAMING_CONTEXT") ? domain.optString("DEFAULT_NAMING_CONTEXT", null) : null);
         domainDetails.put("IS_AUTHENTICATION_REQUIRED", domain.has("IS_AUTHENTICATION_REQUIRED") ? domain.optString("IS_AUTHENTICATION_REQUIRED", null) : null);
         domainDetails.put("IS_DEFAULT_DOMAIN", domain.has("IS_DEFAULT_DOMAIN") ? domain.optString("IS_DEFAULT_DOMAIN", null) : null);
         domainDetails.put("DOMAIN_FUNCTIONAL_LEVEL", domain.has("DOMAIN_FUNCTIONAL_LEVEL") ? domain.optString("DOMAIN_FUNCTIONAL_LEVEL", null) : null);
         domainDetails.put("DOMAIN_DISPLAY_NAME", domain.has("DOMAIN_DISPLAY_NAME") ? domain.optString("DOMAIN_DISPLAY_NAME", null) : null);
         domainDetails.put("STATUS_MESSAGE", domain.has("MESSAGE") ? domain.optString("MESSAGE", null) : null);
         domainDetails.put("USER_NAME", domain.has("USER_NAME") ? domain.optString("USER_NAME", null) : null);
         if (includePassword) {
            domainDetails.put("PASSWORD", domain.has("PASSWORD") ? domain.optString("PASSWORD", null) : null);
         }

         List<String> dcList = DCConfigUtil.getDCNames(domainName);
         domainDetails.put("DC_LIST", !dcList.isEmpty() ? dcList : null);
      }

      return domainDetails;
   }

   public JSONArray getAllDomainDetails() throws Exception {
      return this.getAllDomainDetails(null, true);
   }

   public Properties getDomainCredentialValues(Long domainId) throws Exception {
      return new Properties();
   }

   public JSONArray getAllDomainDetails(Long loginId) throws Exception {
      return this.getAllDomainDetails(loginId, true);
   }

   public JSONArray getAllDomainDetails(Long loginId, boolean includePassword) throws Exception {
      JSONArray domainDetList = new JSONArray();

      for (Object domainDetails : loginId != null ? DomainHandler.getConfiguredList(loginId) : DomainHandler.getDomainList()) {
         Properties prop = (Properties)domainDetails;
         domainDetList.put(this.getDomainDetails((String)prop.get("DOMAIN_NAME"), includePassword));
      }

      return domainDetList;
   }

   public Properties getDomainCredentialValues(String domainName, String guid) throws Exception {
      return DomainHandler.getDomainCredentialValues(domainName);
   }

   public boolean checkDomainExists(String domainName) {
      return false;
   }

   public List<String> getDCList(String domainName) {
      return null;
   }
}
