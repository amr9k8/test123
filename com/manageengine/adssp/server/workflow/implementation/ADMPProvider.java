package com.manageengine.adssp.server.workflow.implementation;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.workflow.WFConstants;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderInterface;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADMPProvider implements WFProviderInterface, WFConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String productName = "ManageEngine ADManager Plus";
   private static String[] requestStatusArray = new String[]{
      "adssp.workflow.request_status.open",
      "adssp.workflow.request_status.closed",
      "adssp.workflow.request_status.rejected",
      "adssp.workflow.request_status.cancelled"
   };
   private static String[] workflowStatusArray = new String[]{
      "adssp.workflow.workflow_status.created",
      "adssp.workflow.workflow_status.reviewed",
      "adssp.workflow.workflow_status.approved",
      "adssp.workflow.workflow_status.commited",
      "adssp.workflow.workflow_status.rejected",
      "adssp.workflow.workflow_status.closed",
      "adssp.workflow.workflow_status.cancelled",
      "adssp.workflow.workflow_status.scheduled"
   };
   private static JSONObject searchFilterMap = new JSONObject();
   private static JSONObject requestActionMap = new JSONObject();
   private static JSONObject requestActionTypeMap = new JSONObject();
   private static JSONObject requestPriorityMap = new JSONObject();
   private static JSONObject admpToSSPNames = new JSONObject();
   private static JSONObject subjectI18n = new JSONObject();
   private static JSONObject descriptionI18n = new JSONObject();
   public static final String SELF_UPDATE = "23";
   public static final String ADD_TO_GROUP = "8";
   public static final String REMOVE_FROM_GROUP = "9";
   public static final String CHANGE_PASSWORD = "6";
   public static final String RESET_PASSWORD = "4001";
   public static final String UNLOCK_ACCOUNT = "4002";
   public static final Long REQUEST_MODE = 2L;

   @Override
   public JSONObject getAllRequests(JSONObject userDetails) throws Exception {
      JSONObject result = null;
      Long productId = CommonUtil.getProductId(productName);
      JSONObject params = new JSONObject();
      if (userDetails.has("requestAction")) {
         params.put("requestActions", requestActionMap.getJSONArray(userDetails.optString("requestAction", null)));
      } else {
         params.put("requestActions", requestActionMap.getJSONArray("ALL"));
      }

      params.put("startIndex", userDetails.has("startIndex") ? userDetails.getInt("startIndex") : -1);
      params.put("toIndex", userDetails.has("toIndex") ? userDetails.getInt("toIndex") : 25);
      if (userDetails.has("searchFilter")) {
         if (searchFilterMap.has(userDetails.optString("searchFilter", null))) {
            params.put("searchFilter", searchFilterMap.optString(userDetails.optString("searchFilter", null), null));
         } else {
            params.put("searchFilter", 0);
         }
      } else {
         params.put("searchFilter", 0);
      }

      params.put("requestId", userDetails.has("requestId") ? userDetails.optString("requestId", null) : "");
      params.put("mode", REQUEST_MODE);
      Properties requestParams = new Properties();
      if (userDetails.has("userName")) {
         requestParams.put("userName", userDetails.optString("userName", null));
      }

      if (userDetails.has("domainName")) {
         requestParams.put("domainName", userDetails.optString("domainName", null));
      }

      if (userDetails.has("isProductUser")) {
         requestParams.put("isProductUser", userDetails.optString("isProductUser", null));
      }

      if (userDetails.has("locale")) {
         requestParams.put("locale", userDetails.optString("locale", null));
      }

      requestParams.put("PARAMS", params.toString());
      RestAPI api = new RestAPI();
      api.execute(productId, "GET_ALL_WF_REQUESTS", requestParams);
      JSONObject responseJSON = api.getResponseJSON();
      return responseJSON.has("ERROR_CODE") ? responseJSON : this.convertToSSPRequests(responseJSON);
   }

   @Override
   public JSONObject getRequestDetails(JSONObject details) throws Exception {
      JSONObject result = null;
      Long productId = CommonUtil.getProductId(productName);
      Properties params = new Properties();
      params.put("REQUEST_ID", details.optString("REQUEST_ID", null));
      params.put("mode", REQUEST_MODE);
      if (details.has("locale")) {
         params.put("locale", details.optString("locale", null));
      }

      RestAPI api = new RestAPI();
      api.execute(productId, "GET_WF_REQ_DETAILS", params);
      JSONObject responseJSON = api.getResponseJSON();
      return responseJSON.has("ERROR_CODE") ? responseJSON : this.convertToSSPRequest(responseJSON);
   }

   private JSONObject convertToSSPRequests(JSONObject requests) {
      JSONObject result = new JSONObject();

      try {
         if (requests != null && requests.length() > 0) {
            JSONArray requestList = requests.getJSONArray("REQUEST_LIST");
            JSONArray sspRequestList = new JSONArray();

            for (int i = 0; i < requestList.length(); i++) {
               JSONObject request = requestList.getJSONObject(i);
               sspRequestList.put(this.convertToSSPRequest(request));
            }

            result.put("REQUEST_LIST", sspRequestList);
            result.put("REQUEST_COUNT", requests.getLong("REQUEST_COUNT"));
         }
      } catch (Exception var7) {
         logger.log(Level.FINE, "", (Throwable)var7);
      }

      return result;
   }

   private JSONObject convertToSSPRequest(JSONObject request) {
      JSONObject result = new JSONObject();
      String actionId = "";

      try {
         if (request.length() > 0) {
            if (request.has("TASK_DETAILS")) {
               result.put("TASK_DETAILS", request.getJSONArray("TASK_DETAILS"));
            }

            result.put("HISTORY_DETAILS", request.has("HISTORY_DETAILS") ? request.getJSONArray("HISTORY_DETAILS") : null);
            JSONObject requestDetail = request.getJSONObject("REQUEST_DETAILS");
            JSONObject sspRequestDetail = new JSONObject();
            JSONArray names = requestDetail.names();
            if (!requestDetail.has("LOGIN_ID")) {
               sspRequestDetail.put(admpToSSPNames.optString("LOGIN_ID", null), "-");
            }

            for (int j = 0; j < names.length(); j++) {
               String name = names.getString(j);
               if (name.equalsIgnoreCase("STATUS_ID")) {
                  sspRequestDetail.put(admpToSSPNames.optString(name, null), requestStatusArray[requestDetail.getInt(name) - 1]);
               } else if (name.equalsIgnoreCase("WORKFLOW_STATUS_ID")) {
                  sspRequestDetail.put(admpToSSPNames.optString(name, null), workflowStatusArray[requestDetail.getInt(name) - 1]);
               } else if (name.equalsIgnoreCase("PRIORITY")) {
                  sspRequestDetail.put(admpToSSPNames.optString(name, null), requestPriorityMap.optString(requestDetail.optString(name, null), null));
               } else if (name.equalsIgnoreCase("REQUEST_ACTION_ID")) {
                  actionId = requestDetail.optString(name, null);
                  sspRequestDetail.put(admpToSSPNames.optString(name, null), requestActionTypeMap.optString(actionId, null));
               } else if (name.equalsIgnoreCase("MODIFIED_TIME_STAMP")) {
                  sspRequestDetail.put(
                     admpToSSPNames.optString(name, null),
                     "-".equalsIgnoreCase(requestDetail.optString("MODIFIED_TIME_STAMP", null))
                        ? requestDetail.optString("CREATION_TIME_STAMP", null)
                        : requestDetail.optString("MODIFIED_TIME_STAMP", null)
                  );
               } else if (!name.equalsIgnoreCase("LOGIN_ID")) {
                  if (admpToSSPNames.has(name)) {
                     sspRequestDetail.put(admpToSSPNames.optString(name, null), requestDetail.optString(name, null));
                  }
               } else {
                  String assignedTo = "-";
                  if (requestDetail.get(name) != JSONObject.NULL) {
                     String temp = requestDetail.optString(name, null);
                     JSONObject tempJson = new JSONObject(temp);
                     JSONArray assignedArray = new JSONArray(tempJson.optString("VALUES", null));

                     for (int i = 0; i < assignedArray.length(); i++) {
                        assignedTo = i == 0
                           ? assignedArray.getJSONObject(i).optString("fullName", null)
                           : assignedTo + ", " + assignedArray.getJSONObject(i).optString("fullName", null);
                     }
                  }

                  sspRequestDetail.put(admpToSSPNames.optString(name, null), assignedTo);
               }
            }

            sspRequestDetail.put("SUBJECT", subjectI18n.optString(actionId, null));
            sspRequestDetail.put("DESCRIPTION", descriptionI18n.optString(actionId, null));
            result.put("REQUEST_DETAILS", sspRequestDetail);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
      }

      return result;
   }

   @Override
   public JSONArray getConfiguredDomains() throws Exception {
      Long productId = CommonUtil.getProductId(productName);
      RestAPI api = new RestAPI();
      api.execute(productId, "GET_WF_CONFIGURED_DOMAINS");
      return new JSONArray(api.getResponseText());
   }

   static {
      try {
         searchFilterMap.put("ALL_REQUESTS", 0);
         searchFilterMap.put("MY_REQUESTS", 1);
         searchFilterMap.put("MY_OPEN_REQUESTS", 2);
         searchFilterMap.put("MY_CLOSED_REQUESTS", 3);
         searchFilterMap.put("MY_AWAITING_EXECUTION", 6);
         searchFilterMap.put("MY_REJECTED_REQUESTS", 7);
         requestActionMap.put("ALL", new JSONArray(new Long[]{23L, 8L, 9L, 6L, 4001L, 4002L}));
         requestActionMap.put("adssp.config.admin_tools.helpdesk.action_self_update", new JSONArray(new Long[]{23L}));
         requestActionMap.put("adssp.config.admin_tools.helpdesk.action_grp_subscription", new JSONArray(new Long[]{8L, 9L}));
         requestActionMap.put("adssp.config.admin_tools.helpdesk.action_change_pwd", new JSONArray(new Long[]{6L}));
         requestActionMap.put("adssp.config.admin_tools.helpdesk.action_reset_pwd", new JSONArray(new Long[]{4001L}));
         requestActionMap.put("adssp.config.admin_tools.helpdesk.action_unlock_account", new JSONArray(new Long[]{4002L}));
         requestActionTypeMap.put("23", "adssp.config.admin_tools.helpdesk.action_self_update");
         requestActionTypeMap.put("8", "adssp.config.admin_tools.helpdesk.action_grp_subscription");
         requestActionTypeMap.put("9", "adssp.config.admin_tools.helpdesk.action_grp_subscription");
         requestActionTypeMap.put("6", "adssp.config.admin_tools.helpdesk.action_change_pwd");
         requestActionTypeMap.put("4001", "adssp.config.admin_tools.helpdesk.action_reset_pwd");
         requestActionTypeMap.put("4002", "adssp.config.admin_tools.helpdesk.action_unlock_account");
         requestPriorityMap.put("1", "adssp.workflow.request_priority.normal");
         requestPriorityMap.put("2", "adssp.workflow.request_priority.high");
         requestPriorityMap.put("3", "adssp.workflow.request_priority.medium");
         requestPriorityMap.put("4", "adssp.workflow.request_priority.low");
         admpToSSPNames.put("REQUEST_ID", "REQUEST_ID");
         admpToSSPNames.put("SUBJECT", "SUBJECT");
         admpToSSPNames.put("WORKFLOW_STATUS_ID", "WORKFLOW_STATUS");
         admpToSSPNames.put("REQUESTER_NAME", "CREATED_BY");
         admpToSSPNames.put("LOGIN_ID", "ASSIGNED_TO");
         admpToSSPNames.put("MODIFIED_TIME", "UPDATED_TIME");
         admpToSSPNames.put("STATUS_ID", "REQUEST_STATUS");
         admpToSSPNames.put("CREATION_TIME_STAMP", "CREATED_TIME");
         admpToSSPNames.put("COMPLETED_TIME", "COMPLETED_DT");
         admpToSSPNames.put("MODIFIED_TIME_STAMP", "UPDATED_TIME");
         admpToSSPNames.put("REQUEST_ACTION", "REQUEST_ACTION");
         admpToSSPNames.put("PRIORITY", "PRIORITY");
         admpToSSPNames.put("DESCRIPTION", "DESCRIPTION");
         admpToSSPNames.put("REQUEST_ACTION_ID", "REQUEST_ACTION_TYPE");
         admpToSSPNames.put("FULL_NAME", "REQUESTER_NAME");
         admpToSSPNames.put("DOMAINNAME", "REQUESTER_DOMAIN");
         subjectI18n.put("23", "adssp.workflow.modifyUser.subject");
         subjectI18n.put("8", "adssp.workflow.addToGroup.subject");
         subjectI18n.put("9", "adssp.workflow.removeFromGroup.subject");
         subjectI18n.put("6", "adssp.config.admin_tools.helpdesk.action_change_pwd");
         subjectI18n.put("4001", "adssp.workflow.resetPassword.subject");
         subjectI18n.put("4002", "adssp.workflow.unlockAccount.subject");
         descriptionI18n.put("23", "adssp.workflow.modifyUser.description");
         descriptionI18n.put("8", "adssp.workflow.addToGroup.description");
         descriptionI18n.put("9", "adssp.workflow.removeFromGroup.description");
         descriptionI18n.put("6", "adssp.config.admin_tools.helpdesk.action_change_pwd");
         descriptionI18n.put("4001", "adssp.workflow.resetPassword.description");
         descriptionI18n.put("4002", "adssp.workflow.unlockAccount.description");
      } catch (Exception var1) {
         logger.log(Level.FINE, "", (Throwable)var1);
      }
   }
}
