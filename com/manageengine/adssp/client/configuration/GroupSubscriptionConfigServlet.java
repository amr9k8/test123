package com.manageengine.adssp.client.configuration;

import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class GroupSubscriptionConfigServlet {
   private static Logger logger = Logger.getLogger(GroupSubscriptionConfigServlet.class.getName());
   private static volatile GroupSubscriptionConfigServlet instance = null;

   private GroupSubscriptionConfigServlet() {
   }

   public static GroupSubscriptionConfigServlet getInstance() {
      if (instance == null) {
         synchronized (GroupSubscriptionConfigServlet.class) {
            if (instance == null) {
               instance = new GroupSubscriptionConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getAllMailGroupDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONObject navigationDetails = CommonUtil.getDefaultNavigationDetails();
      if (request.getParameter("NAVIGATION_DETAILS") != null) {
         navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
      }

      JSONObject searchDetails = new JSONObject();
      if (request.getParameter("SEARCH_DETAILS") != null) {
         searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
      }

      JSONObject sortDetails = new JSONObject();
      if (request.getParameter("SORTING_DETAILS") != null) {
         sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
      }

      JSONArray allGroupDetails = GroupSubscriptionHandler.getSubscriptionsList(null, navigationDetails, searchDetails, sortDetails);
      responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
      responseObj.put("ALL_GROUP_DETAILS", allGroupDetails);
      responseObj.put("TOTAL_RECORDS", GroupSubscriptionHandler.totalRecords());
      responseObj.put("NAVIGATION_DETAILS", navigationDetails);
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getMailGroupDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long subId = Long.parseLong(request.getParameter("subId"));
         if (!GroupSubscriptionHandler.isAuthorizedSubscriptionId(subId)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         JSONArray retJson = GroupSubscriptionHandler.getSubscriptionsList(subId, null, null, null);
         responseObj.put("SUBSCRIPTION_DETAIL", retJson.getJSONObject(0));
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, ":: Exception in getMailGroupDetails :: " + var6.getMessage(), (Throwable)var6);
         responseObj.put("eSTATUS", !StringUtil.isEmpty(var6.getMessage()) ? var6.getMessage() : "adssp.common.text.unexpected_error");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in getMailGroupDetails :: " + var7.getMessage(), (Throwable)var7);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void changeStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         Long subId = Long.parseLong(request.getParameter("subId"));
         if (!GroupSubscriptionHandler.isAuthorizedSubscriptionId(subId)) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         GroupSubscriptionHandler.changeStatus(subId);
         statusJSON.put("sSTATUS", "adssp.config.mail_group_sub.changed_sub_status");
      } catch (Exception var5) {
         statusJSON.put("eSTATUS", !StringUtil.isEmpty(var5.getMessage()) ? var5.getMessage() : "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, ":: Exception in changeStatus :: " + var5.getMessage(), (Throwable)var5);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   public void deleteSubscription(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         Long subId = Long.parseLong(request.getParameter("subId"));
         if (!GroupSubscriptionHandler.isAuthorizedSubscriptionId(subId)) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         GroupSubscriptionHandler.deleteSubscription(subId);
         statusJSON.put("TOTAL_RECORDS", GroupSubscriptionHandler.totalRecords());
         statusJSON.put("sSTATUS", "adssp.config.mail_group_sub.deleted");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in deleteSubscription :: " + var5.getMessage(), (Throwable)var5);
         statusJSON.put("eSTATUS", !StringUtil.isEmpty(var5.getMessage()) ? var5.getMessage() : "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   public void addOrUpdateSubscription(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         Long subId = null;
         Boolean addNew = true;
         String subIdStr = request.getParameter("subId");
         if (!StringUtil.isEmpty(subIdStr)) {
            subId = Long.parseLong(subIdStr);
            if (!GroupSubscriptionHandler.isAuthorizedSubscriptionId(subId)) {
               throw new ADSSPException("adssp.common.error.not_authorized.title");
            }

            addNew = false;
         }

         String subscriptionName = request.getParameter("SUBSCRIPTION_NAME").trim();
         String description = request.getParameter("DESCRIPTION");
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         boolean isSubscriptionNameExist = GroupSubscriptionHandler.isSubscriptionNameExist(subId, subscriptionName);
         if (isSubscriptionNameExist) {
            statusJSON.put("eSTATUS", "adssp.config.mail_group_sub.name_already_exist");
         } else {
            if (!addNew) {
               GroupSubscriptionHandler.deleteSubscription(subId);
            }

            JSONArray selectedGroupList = new JSONArray(request.getParameter("SELECTED_GROUP_GUID_LIST"));
            JSONArray selectedUserList = new JSONArray(request.getParameter("SELECTED_USER_GUID_LIST"));
            JSONArray selectedOuList = new JSONArray(request.getParameter("SELECTED_OU_GUID_LIST"));
            boolean dontInheritOUs = Boolean.parseBoolean(request.getParameter("DONT_INHERIT_OUS"));
            boolean viewMembers = Boolean.parseBoolean(request.getParameter("VIEW_MEMBERS"));
            GroupSubscriptionHandler.addSubscription(
               subscriptionName, description, domainName, viewMembers, dontInheritOUs, selectedGroupList, selectedUserList, selectedOuList
            );
            statusJSON.put("sSTATUS", addNew ? "adssp.config.mail_group_sub.added_sub" : "adssp.config.mail_group_sub.updated_sub");
         }
      } catch (ADSSPException var16) {
         logger.log(Level.SEVERE, ":: Exception in addOrUpdateSubscription :: " + var16.getMessage(), (Throwable)var16);
         statusJSON.put("eSTATUS", !StringUtil.isEmpty(var16.getMessage()) ? var16.getMessage() : "adssp.common.text.unexpected_error");
      } catch (Exception var17) {
         logger.log(Level.SEVERE, ":: Exception in addOrUpdateSubscription :: " + var17.getMessage(), (Throwable)var17);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusJSON.toString());
   }
}
