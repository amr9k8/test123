package com.manageengine.adssp.client.selfservice;

import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WorkFlowRequestHandler;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class GroupSubscriptionServlet {
   private static Logger logger = Logger.getLogger(ChangePasswordServlet.class.getName());
   private static volatile GroupSubscriptionServlet instance = null;

   private GroupSubscriptionServlet() {
   }

   public static GroupSubscriptionServlet getInstance() {
      if (instance == null) {
         synchronized (GroupSubscriptionServlet.class) {
            if (instance == null) {
               instance = new GroupSubscriptionServlet();
            }
         }
      }

      return instance;
   }

   public void getGroups(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJson = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate")) {
            resultJson.put("eSTATUS", "adssp.config.admin_tools.helpdesk.returned_false");
         }

         Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
         if (!isUserLicensed) {
            resultJson.put("eSTATUS", "User is not licensed for Domain user License");
         }

         if (!GroupSubscriptionHandler.isGroupsAvailableForUser(loginId)) {
            resultJson.put("eSTATUS", "adssp.domain_user.groups_subscription.no_grps_avble");
         }

         JSONObject apprPendingGrps = new JSONObject();
         boolean isWorkflowEnabled = false;
         if (WorkflowConfigHandler.isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription")) {
            isWorkflowEnabled = true;
            apprPendingGrps = WorkFlowRequestHandler.getPendingApprovalGroups(loginId, policyId);
            resultJson.put("PENDING_APPROVAL_GROUPS", apprPendingGrps);
            resultJson.put(
               "PENDING_REQUEST_COUNT",
               WorkFlowRequestHandler.getPendingRequestCount(loginId, policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription")
            );
         }

         resultJson.put("IS_WORKFLOW", isWorkflowEnabled);
         String searchString = request.getParameter("searchString") != null ? request.getParameter("searchString") : "";
         JSONObject retJson = GroupSubscriptionHandler.getGroups(0, 0, searchString);
         if (retJson != null && retJson.has("GROUPS")) {
            this.setSubscribedStatus(retJson, apprPendingGrps);
            resultJson.put("RESULT", retJson);
         } else {
            resultJson.put("eSTATUS", "adssp.domain_user.groups_subscription.error");
         }
      } catch (Exception var12) {
         resultJson.put("eSTATUS", "adssp.domain_user.groups_subscription.error");
         var12.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, resultJson.toString());
   }

   public void setSubscribedStatus(JSONObject retJson, JSONObject apprPendingGrps) {
      try {
         JSONArray subscribedGroups = retJson.getJSONArray("MEMBER_OF");
         JSONArray allGroups = retJson.getJSONArray("GROUPS");
         JSONArray finalAllGroups = new JSONArray();

         for (int i = 0; i < allGroups.length(); i++) {
            Boolean isSubscribed = false;
            JSONObject eachGrp = (JSONObject)allGroups.get(i);
            String sidString = eachGrp.optString("SID_STRING", null);
            String description = eachGrp.has("DESCRIPTION") ? eachGrp.optString("DESCRIPTION", null) : "";
            if (description.length() > 24) {
               description = description.substring(0, 24) + "...";
            }

            eachGrp.put("DESCRIPTION_TXT", description);
            String dnString = eachGrp.optString("DN_STRING", null).replace("\\", "\\\\").replaceAll("\"", "\\\\\"").replaceAll("/", "\\\\/");
            int j = 0;

            while (true) {
               if (j < subscribedGroups.length()) {
                  String memberDn = subscribedGroups.getString(j).replace("\\", "\\\\").replaceAll("\"", "\\\\\"").replaceAll("/", "\\\\/");
                  if (!memberDn.equals(dnString)) {
                     j++;
                     continue;
                  }

                  isSubscribed = true;
               }

               eachGrp.put("IS_SUBSCRIBED", isSubscribed);
               Boolean isApprPending = false;
               Iterator pendingGrps = apprPendingGrps.keys();

               while (pendingGrps.hasNext()) {
                  String group = (String)pendingGrps.next();
                  if (sidString.equalsIgnoreCase(apprPendingGrps.optString(group, null))) {
                     isApprPending = true;
                     break;
                  }
               }

               eachGrp.put("IS_PENDING_APPR", isApprPending);
               finalAllGroups.put(eachGrp);
               break;
            }
         }

         retJson.put("GROUPS", finalAllGroups);
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public void subscribe(HttpServletRequest request, HttpServletResponse response) {
      JSONObject statusJson = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         Boolean isDUAsTech = ADSSPRoleHandler.isTechnician(loginId);
         JSONObject requestObject = new JSONObject();
         requestObject.put("guid", request.getParameter("guid"));
         requestObject.put("sid", request.getParameter("sid"));
         requestObject.put("groupName", StringUtil.decodeURIComponent(request.getParameter("groupName")));
         requestObject.put("domainName", request.getParameter("domainName"));
         requestObject.put("operation", request.getParameter("operation"));
         requestObject.put("rb", rb);
         if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate")) {
            statusJson.put("eSTATUS", "Not Licensed");
         }

         Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
         if (!isUserLicensed) {
            statusJson.put("eSTATUS", "User is not licensed for Domain user License");
         }

         if (!GroupSubscriptionHandler.isGroupsAvailableForUser(loginId)) {
            statusJson.put("eSTATUS", "No groups available");
         }

         new JSONObject();
         Boolean isWorkflow = false;
         JSONObject status;
         if (!WorkflowConfigHandler.isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription")) {
            status = GroupSubscriptionHandler.subscribe(
               request.getParameter("guid"),
               request.getParameter("sid"),
               request.getParameter("domainName"),
               request.getParameter("operation"),
               ResourceBundleMgr.getInstance().getBundle(request)
            );
         } else {
            status = WorkFlowRequestHandler.createGSWorkflowRequest(loginId, policyId, requestObject);
            statusJson.put(
               "PENDING_REQUEST_COUNT",
               WorkFlowRequestHandler.getPendingRequestCount(loginId, policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription")
            );
            isWorkflow = true;
            Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
            JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
            boolean isRequestTabPresent = false;

            for (int i = 0; i < availableTabs.length(); i++) {
               JSONObject tabDetails = (JSONObject)availableTabs.get(i);
               if (tabDetails.getString("TAB_ID").equalsIgnoreCase("selfservice.my-request")) {
                  isRequestTabPresent = true;
               }
            }

            if (!isRequestTabPresent) {
               JSONObject requestTab = new JSONObject();
               requestTab.put("TAB_ID", "selfservice.my-request");
               requestTab.put("IS_DEFAULT", false);
               requestTab.put("TAB_DISPLAY_NAME", "adssp.domain_user.requests.heading");
               availableTabs.put(requestTab);
            }
         }

         statusJson.put("STATUS", status);
         statusJson.put("IS_WORKFLOW", isWorkflow);
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, statusJson.toString());
   }

   public void getGroupMembers(HttpServletRequest request, HttpServletResponse response) {
      JSONObject resultJson = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate")) {
            resultJson.put("eSTATUS", "Not Licensed");
         }

         Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
         if (!isUserLicensed) {
            resultJson.put("eSTATUS", "User is not licensed for Domain user License");
         }

         if (!GroupSubscriptionHandler.isGroupsAvailableForUser(loginId)) {
            resultJson.put("eSTATUS", "Not Licensed");
         }

         String reqNeedDN = request.getParameter("needDN");
         Boolean needDN = reqNeedDN != null && reqNeedDN.equalsIgnoreCase("true");
         Boolean isMultDomains = Boolean.parseBoolean(request.getParameter("isMultipleDomains"));
         JSONObject retJson = GroupSubscriptionHandler.getGroupMembers(request.getParameter("guid"), request.getParameter("domainName"), needDN, isMultDomains);
         if (retJson != null) {
            resultJson.put("MEMBERS", retJson);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, resultJson.toString());
   }
}
