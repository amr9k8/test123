package com.manageengine.ads.fw.api;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.delegation.role.RoleHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class RestAPIAuthorizationImpl implements RestAPIAuthorization {
   private static final String API_SCOPE_READ = "READ";
   private static final String API_SCOPE_WRITE = "WRITE";
   private static final int API_SCOPE_READ_ID = 0;
   private static final int API_SCOPE_WRITE_ID = 1;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static HashMap<Long, HashMap<Long, String>> roleMap = new HashMap<>();
   private static JSONObject apiScopes = null;
   private static boolean isScopeDefined = true;

   public static void loadDelegatedRoleAPIs() throws Exception {
      DataObject roleObj = CommonUtil.getPersistence().get("ADSRoleVsAPIs", (Criteria)null);
      if (!roleObj.isEmpty()) {
         Iterator<Row> it = roleObj.getRows("ADSRoleVsAPIs");

         while (it.hasNext()) {
            Row row = it.next();
            Long roleID = (Long)row.get("ROLE_ID");
            Long apiID = (Long)row.get("API_ID");
            HashMap<Long, String> apiList = new HashMap<>();
            if (roleMap.containsKey(roleID)) {
               apiList = roleMap.get(roleID);
               apiList.put(apiID, "WRITE");
            } else {
               apiList.put(apiID, "WRITE");
               roleMap.put(roleID, apiList);
            }
         }

         logger.log(Level.FINE, "roleMap from API_ROLE_MAPPING_TABLE: " + roleMap);
      } else {
         RoleHandler.getActionAPIs(roleMap);
         logger.log(Level.FINE, "roleMap: " + roleMap);
      }
   }

   @Override
   public boolean isAuthorized(HttpServletRequest request) throws Exception {
      if (!FeatureUtil.getFeatureDetails("API_AUTHORIZATION").optBoolean("IS_ENABLED")) {
         logger.log(Level.FINE, "API_AUTHORIZATION not enabled");
         return true;
      } else {
         Long apiId = (Long)request.getAttribute("API_ID");
         Long userId = AuthUtil.getUserCredential().getUserId();
         ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONArray role = productData.getUserDelegatedRoles(request);
         Long[] roleId = new Long[role.length()];
         boolean isAuthorized = false;

         for (int i = 0; i < role.length(); i++) {
            roleId[i] = role.getLong(i);
            if (this.checkMapForAuth(roleId[i], apiId)) {
               isAuthorized = true;
               break;
            }
         }

         if (!isAuthorized) {
            throw new Exception("00000008");
         } else {
            return true;
         }
      }
   }

   @Override
   public void cleanupTask(HttpServletRequest request, HttpServletResponse response) {
   }

   private boolean checkMapForAuth(Long roleId, Long apiId) throws Exception {
      HashMap<Long, String> authorizedAPIs = roleMap.get(roleId);
      if (authorizedAPIs != null && authorizedAPIs.containsKey(apiId)) {
         if (apiScopes == null && isScopeDefined) {
            this.loadAPIScopes();
         }

         if (!isScopeDefined) {
            return true;
         }

         int definedScope = apiScopes.getJSONObject(String.valueOf(apiId)).optInt("API_SCOPE", -1);
         String delegatedScope = authorizedAPIs.get(apiId);
         if (definedScope < 0 || delegatedScope.equalsIgnoreCase("WRITE") || definedScope == 0) {
            return true;
         }
      }

      logger.log(Level.INFO, "API not authorized: " + apiId);
      return false;
   }

   private void loadAPIScopes() throws Exception {
      DataObject dO = CommonUtil.getPersistence().get("ADSProductAPIScopes", (Criteria)null);
      if (!dO.isEmpty()) {
         apiScopes = JSONUtil.getTableDataAsJSON(dO, "ADSProductAPIScopes", "API_ID");
      } else {
         isScopeDefined = false;
      }
   }

   static {
      try {
         loadDelegatedRoleAPIs();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
