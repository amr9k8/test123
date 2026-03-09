package com.manageengine.adssp.client.popup;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class PopupServlet {
   private static volatile PopupServlet instance = null;

   public static PopupServlet getInstance() {
      if (instance == null) {
         synchronized (PopupServlet.class) {
            if (instance == null) {
               instance = new PopupServlet();
            }
         }
      }

      return instance;
   }

   private PopupServlet() {
   }

   public void getGroupAndOu(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (domainName == null || domainName.isEmpty()) {
            domainName = DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId());
         }

         JSONObject navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         String objType = request.getParameter("REQUEST_OBJ_TYPE");
         if (objType == null) {
            String tableName = String.valueOf(request.getParameter("TABLE_NAME"));
            if (tableName.equalsIgnoreCase("domainGroupsTable")) {
               objType = new String("GROUP");
            } else {
               objType = new String("OU");
            }
         }

         JSONObject domainVsOus = new JSONObject(request.getParameter("DOMAIN_VS_OUS"));
         JSONObject domainVsGroups = new JSONObject(request.getParameter("DOMAIN_VS_GROUPS"));
         JSONObject domainVsUsers = new JSONObject(request.getParameter("DOMAIN_VS_USERS"));
         JSONObject sortingDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         JSONObject searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         Boolean includeForestDomains = Boolean.parseBoolean(request.getParameter("INCLUDE_FOREST_DOMAINS"));
         ArrayList permitedDomainNameList = DomainHandler.getDomainNameList(includeForestDomains);
         if (!permitedDomainNameList.contains(domainName)) {
            domainName = (String)permitedDomainNameList.get(0);
         }

         ArrayList domainNameList = new ArrayList();
         if (includeForestDomains && Boolean.parseBoolean(request.getParameter("ALL_DOMAINS"))) {
            domainNameList = DomainHandler.getForestDomainNameList(domainName);
         } else {
            domainNameList.add(domainName);
         }

         JSONObject obj = OUUtil.getGroupAndOu(
            domainNameList, objType, navigationDetails, sortingDetails, searchDetails, domainVsOus, domainVsGroups, domainVsUsers, includeForestDomains
         );
         if (Boolean.parseBoolean(request.getParameter("SHOW_SELECT_DOMAIN"))) {
            obj.put("CONFIGURED_DOMAINS", getConfiguredDomains(domainName, includeForestDomains));
         }

         CommonUtil.setResponseJSON(response, obj.toString());
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public static JSONArray getConfiguredDomains(String domainName, Boolean isForestDomainsOnly) {
      try {
         if (!isForestDomainsOnly) {
            return DomainHandler.getDomainListObject();
         } else {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            JSONArray domainList = DomainHandler.getForestDomainListObject(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
            if (domainList.length() <= 1) {
               return domainList;
            } else {
               Properties domainProp = new Properties();
               domainProp.put("CLIENT_VALUE", "adssp.common.text.all");
               domainProp.put("SERVER_VALUE", "ALL_DOMAINS");
               JSONArray allDomainList = new JSONArray();
               allDomainList.put(domainProp);

               for (int i = 0; i < domainList.length(); i++) {
                  allDomainList.put(domainList.get(i));
               }

               return allDomainList;
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public void getTreeViewOu(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String id = request.getParameter("id");
         String domainDetails = request.getParameter("domainDetails");
         JSONObject domainDetailsObj = new JSONObject(domainDetails);
         if (domainDetailsObj.has("DOMAIN_NAME") && !domainDetailsObj.optString("DOMAIN_NAME", null).isEmpty()) {
            String domainName = domainDetailsObj.optString("DOMAIN_NAME", null);
            ArrayList permitedDomainNameList = DomainHandler.getDomainNameList(false);
            if (!permitedDomainNameList.contains(domainName)) {
               domainName = (String)permitedDomainNameList.get(0);
            }

            domainDetailsObj.put("DOMAIN_NAME", domainName);
            domainDetailsObj.put("DOMAIN_GUID", DomainHandler.getDomainGUID(domainName));
         } else {
            String domainName = DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId());
            domainDetailsObj.put("DOMAIN_NAME", domainName);
            domainDetailsObj.put("DOMAIN_GUID", DomainHandler.getDomainGUID(domainName));
         }

         boolean isSelectAllOUs = Boolean.parseBoolean(domainDetailsObj.optString("isSelectAllOUs", "true"));
         domainDetailsObj.put("isSelectAllOUs", isSelectAllOUs);
         JSONArray returnData = OUUtil.getTreeViewOuList(id, domainDetailsObj);
         CommonUtil.setResponseJSON(response, returnData.toString());
      } catch (Exception var8) {
         JSONObject returnData = new JSONObject();
         returnData.put("eSTATUS", var8 instanceof NativeException ? ((NativeException)var8).getExceptionMsg() : "adssp.common.text.unexpected_error");
         response.setStatus(500);
         CommonUtil.setResponseJSON(response, returnData.toString());
         var8.printStackTrace();
      }
   }
}
