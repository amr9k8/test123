package com.adventnet.sym.adsm.common.server.workflow;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.WorkflowConfigHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderActionInterface;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderInterface;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WFRequestHandler implements WFConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void saveRequest(JSONObject request) {
      try {
         JSONObject requestDetails = request.getJSONObject("REQUEST_DETAILS");
         JSONObject inputDetails = request.has("INPUT_DETAILS") ? request.getJSONObject("INPUT_DETAILS") : null;
         Criteria criteria = requestDetails.has("UNIQUE_ID")
            ? new Criteria(Column.getColumn("SSPWFAllRequests", "UNIQUE_ID"), requestDetails.getLong("UNIQUE_ID"), 0)
            : null;
         DataObject dO = (DataObject)(criteria == null ? new WritableDataObject() : CommonUtil.getPersistence().get("SSPWFAllRequests", criteria));
         Row row = dO.isEmpty() ? new Row("SSPWFAllRequests") : dO.getFirstRow("SSPWFAllRequests");

         for (String col : row.getColumns()) {
            if (requestDetails.has(col)) {
               row.set(col, MetaDataUtil.convert(requestDetails.optString(col, null), row.getColumnType(col)));
            }
         }

         row.set("CREATED_TIME", request.has("CREATED_TIME") ? request.getLong("CREATED_TIME") : new Date().getTime());
         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         if (criteria == null) {
            Row inputRow = new Row("SSPWFAllRequestInputs");
            inputRow.set("UNIQUE_ID", row.get("UNIQUE_ID"));
            inputRow.set("INPUT_OBJECT", inputDetails.toString());
            dO.addRow(inputRow);
         }

         CommonUtil.getPersistence().update(dO);
         requestDetails.put("UNIQUE_ID", row.get("UNIQUE_ID"));
      } catch (Exception var9) {
         logger.log(Level.FINE, "", (Throwable)var9);
      }
   }

   public static void updateRequests(JSONObject requests, Long providerActionId) {
      updateRequests(requests, null, providerActionId);
   }

   public static void updateRequests(JSONObject requests, Long providerId, Long providerActionId) {
      JSONArray updatedRequests = new JSONArray();

      try {
         if (requests != null && requests.length() > 0 && requests.has("REQUEST_LIST")) {
            JSONArray requestList = requests.getJSONArray("REQUEST_LIST");
            JSONObject requestMap = new JSONObject();
            JSONObject inputDetailsMap = new JSONObject();
            String[] requestIds = new String[requestList.length()];

            for (int i = 0; i < requestList.length(); i++) {
               JSONObject request = requestList.getJSONObject(i).getJSONObject("REQUEST_DETAILS");
               requestIds[i] = request.optString("REQUEST_ID", null);
               requestMap.put(requestIds[i], request);
               inputDetailsMap.put(requestIds[i], requestList.getJSONObject(i).getJSONArray("TASK_DETAILS").getJSONObject(0).getJSONArray("INPUT_DETAILS"));
            }

            Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), requestIds, 8);
            if (providerActionId != null) {
               criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
            }

            DataObject dO = CommonUtil.getPersistence().get("SSPWFAllRequests", criteria);
            if (!dO.isEmpty()) {
               Iterator rows = dO.getRows("SSPWFAllRequests");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  Long requestId = (Long)row.get("REQUEST_ID");
                  JSONObject requestDetails = (JSONObject)requestMap.remove(requestId.toString());
                  String prevReqStatus = (String)row.get("REQUEST_STATUS");
                  String requestStatus = requestDetails.optString("REQUEST_STATUS", null);
                  requestDetails.put("WORKFLOW_STATUS_PREVIOUS", row.get("WORKFLOW_STATUS"));
                  requestDetails.put("REQUEST_STATUS_PREVIOUS", prevReqStatus);
                  requestDetails.put("LOGIN_ID", row.get("LOGIN_ID"));
                  requestDetails.put("WF_PROVIDER_ACTION_ID", row.get("WF_PROVIDER_ACTION_ID"));
                  row.set("WORKFLOW_STATUS", requestDetails.optString("WORKFLOW_STATUS", null));
                  row.set("REQUEST_STATUS", requestStatus);

                  for (String col : row.getColumns()) {
                     if (requestDetails.has(col)) {
                        row.set(col, MetaDataUtil.convert(requestDetails.optString(col, null), row.getColumnType(col)));
                     }
                  }

                  dO.updateRow(row);
                  updatedRequests.put(requestDetails);
               }

               CommonUtil.getPersistence().update(dO);
               AuditAPI.updateWorkflowAudit(updatedRequests);
               sendWFSelfUpdateNotification(updatedRequests, inputDetailsMap);
            }

            if (requestMap.length() > 0) {
               for (String key : JSONObject.getNames(requestMap)) {
                  JSONObject requestDetail = requestMap.getJSONObject(key);
                  JSONObject domainDetails = DomainHandler.getDomainDetails(requestDetail.optString("REQUESTER_DOMAIN", null));
                  Long requesterId = null;
                  if (domainDetails != null && domainDetails.length() > 0) {
                     requesterId = ADMPUserHandler.getLoginId(requestDetail.optString("REQUESTER_NAME", null), domainDetails.optString("DOMAIN_NAME", null));
                  }

                  if (requesterId != null) {
                     JSONObject newRequest = new JSONObject();
                     requestDetail.put(
                        "WF_PROVIDER_ACTION_ID",
                        providerActionId != null
                           ? providerActionId
                           : WorkflowConfigHandler.getProviderActionId(providerId, requestDetail.optString("REQUEST_ACTION_TYPE", null))
                     );
                     requestDetail.put("LOGIN_ID", requesterId);
                     newRequest.put("REQUEST_DETAILS", requestDetail);
                     newRequest.put("INPUT_DETAILS", convertInputDetails(inputDetailsMap.getJSONArray(key)));
                     saveRequest(newRequest);
                  }
               }
            }
         }
      } catch (Exception var19) {
         logger.log(Level.FINE, "", (Throwable)var19);
      }
   }

   public static void getAllRequestAndUpdate() {
      try {
         JSONObject policyConfigurations = WorkflowConfigHandler.getWorkflowConfiguration();
         if (policyConfigurations != null && policyConfigurations.length() > 0) {
            JSONArray policyIds = policyConfigurations.names();

            for (int i = 0; i < policyIds.length(); i++) {
               Long policyId = policyIds.getLong(i);
               JSONObject policyConfig = policyConfigurations.getJSONObject(policyId.toString());
               if (policyConfig.has("configurations")) {
                  JSONArray configurations = policyConfig.getJSONArray("configurations");

                  for (int j = 0; j < configurations.length(); j++) {
                     JSONObject config = configurations.getJSONObject(j);
                     WFProviderInterface provider = (WFProviderInterface)Class.forName(config.optString("providerClass", null)).newInstance();
                     JSONObject params = new JSONObject();
                     params.put("requestAction", config.optString("actionName", null));
                     params.put("userName", "admin");
                     params.put("domainName", com.manageengine.ads.fw.util.CommonUtil.getApplicationDomainName());
                     params.put("isProductUser", true);

                     try {
                        JSONObject requestDetails = provider.getAllRequests(params);
                        if (requestDetails != null && requestDetails.length() > 0 && !requestDetails.has("ERROR_CODE")) {
                           updateRequests(requestDetails, config.getLong("providerActionId"));
                           deleteUnMatchedRequests(requestDetails, config.getLong("providerActionId"), null);
                        }
                     } catch (Exception var11) {
                        logger.log(Level.FINE, "", (Throwable)var11);
                     }
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.FINE, "", (Throwable)var12);
      }
   }

   public static JSONObject getWorkflowRequest(Long uniqueId) {
      JSONObject result = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "UNIQUE_ID"), uniqueId, 0);
         List<String> tableList = new ArrayList<>();
         List<String> optionalTableList = new ArrayList<>();
         tableList.add("SSPWFAllRequests");
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("SSPWFAllRequestInputs");
         optionalTableList.add("SSPWFAllRequestInputs");
         DataObject dO = CommonUtil.getPersistence().get(tableList, optionalTableList, criteria);
         Row row = dO.getFirstRow("SSPWFAllRequests");
         JSONObject requestDetails = new JSONObject();

         for (String col : row.getColumns()) {
            requestDetails.put(col, row.get(col));
         }

         Row requestActionRow = dO.getFirstRow("SSPWFRequestActions");
         requestDetails.put("REQUEST_ACTION", requestActionRow.get("WF_ACTION_NAME"));
         result.put("REQUEST_DETAILS", requestDetails);
         if (dO.containsTable("SSPWFAllRequestInputs")) {
            Row inputRow = dO.getFirstRow("SSPWFAllRequestInputs");
            result.put("INPUT_DETAILS", new JSONObject(inputRow.get("INPUT_OBJECT").toString()));
         }
      } catch (Exception var10) {
         logger.log(Level.FINE, "", (Throwable)var10);
      }

      return result;
   }

   private static void createWorkflowRequest(Long uniqueId) {
      JSONObject wfRequest = getWorkflowRequest(uniqueId);

      try {
         JSONObject requestDetails = wfRequest.getJSONObject("REQUEST_DETAILS");
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(requestDetails.getLong("LOGIN_ID"));
         requestDetails.put("userName", domainDetails.getProperty("LOGIN_NAME"));
         requestDetails.put("domainName", domainDetails.getProperty("LOGIN_DOMAIN_NAME"));
         requestDetails.put("locale", Locale.US);
         JSONObject providerActionDetails = WorkflowConfigHandler.getProviderActionDetails(requestDetails.optString("WF_PROVIDER_ACTION_ID", null));
         if (providerActionDetails != null) {
            WFProviderActionInterface providerAction = (WFProviderActionInterface)Class.forName(
                  providerActionDetails.optString("WF_PROVIDER_ACTION_CLASS", null)
               )
               .newInstance();
            JSONObject result = providerAction.createRequest(wfRequest);
            if (result.has("REQUEST_ID")) {
               requestDetails.put("REQUEST_ID", result.optString("REQUEST_ID", null));
               saveRequest(wfRequest);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.FINE, "", (Throwable)var7);
      }
   }

   public static void createPendingRequests() {
      createPendingRequests(null);
   }

   public static void createPendingRequests(Long loginId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), null, 0);
         if (loginId != null) {
            criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
         }

         DataObject dO = CommonUtil.getPersistence().get("SSPWFAllRequests", criteria);
         Iterator rows = dO.getRows("SSPWFAllRequests");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            createWorkflowRequest((Long)row.get("UNIQUE_ID"));
         }
      } catch (Exception var5) {
         logger.log(Level.FINE, "", (Throwable)var5);
      }
   }

   public static void deleteUnMatchedRequests(JSONObject requests, Long providerActionId, Long loginId) {
      try {
         if (requests != null && requests.length() > 0 && requests.has("REQUEST_LIST")) {
            JSONArray requestList = requests.getJSONArray("REQUEST_LIST");
            String[] requestIds = new String[requestList.length()];

            for (int i = 0; i < requestList.length(); i++) {
               JSONObject request = requestList.getJSONObject(i).getJSONObject("REQUEST_DETAILS");
               requestIds[i] = request.optString("REQUEST_ID", null);
            }

            Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), requestIds, 9);
            criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), null, 1);
            if (providerActionId != null) {
               criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
            }

            if (loginId != null) {
               criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
            }

            DataObject dO = CommonUtil.getPersistence().get("SSPWFAllRequests", criteria);
            Iterator rows = dO.getRows("SSPWFAllRequests");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               row.set("REQUEST_STATUS", "adssp.workflow.request_status.deleted");
               dO.updateRow(row);
            }

            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var9) {
         logger.log(Level.FINE, "", (Throwable)var9);
      }
   }

   private static JSONObject convertInputDetails(JSONArray inputDetails) {
      JSONObject result = new JSONObject();

      try {
         for (int i = 0; i < inputDetails.length(); i++) {
            JSONObject input = inputDetails.getJSONObject(i);
            result.put(input.optString("label", null), input.optString("value", null));
         }
      } catch (Exception var4) {
         logger.log(Level.FINE, "", (Throwable)var4);
      }

      return result;
   }

   public static void sendWFSelfUpdateNotification(JSONArray updatedRequests, JSONObject inputDetailsMap) {
      try {
         if (updatedRequests != null) {
            for (int i = 0; i < updatedRequests.length(); i++) {
               JSONObject request = updatedRequests.getJSONObject(i);
               String previousRequestStatus = request.has("REQUEST_STATUS_PREVIOUS") ? request.optString("REQUEST_STATUS_PREVIOUS", null) : "";
               String workflowStatus = request.optString("WORKFLOW_STATUS", null);
               String requestStatus = request.optString("REQUEST_STATUS", null);
               if (request.optString("REQUEST_ACTION_TYPE", null).equals("adssp.config.admin_tools.helpdesk.action_self_update")
                  && !previousRequestStatus.equalsIgnoreCase(requestStatus)) {
                  Long loginId = request.getLong("LOGIN_ID");
                  Hashtable props = PolicyHandler.getProps(loginId);
                  String domainName = (String)props.get("DomainName");
                  String loginName = (String)props.get("SamAccountName");
                  props = PolicyHandler.checkPermission(domainName, loginName);
                  Long policyId = (Long)props.get("policyId");
                  String reqId = request.optString("REQUEST_ID", null);
                  JSONArray inpDet = inputDetailsMap.getJSONArray(reqId);
                  Long userId = SelfServiceHandler.getUserId(loginId);
                  JSONObject providerDetail = WorkflowConfigHandler.getProviderDetail(request.optString("WF_PROVIDER_ACTION_ID", null));
                  if (providerDetail != null && providerDetail.has("HOST")) {
                     providerDetail.optString("HOST", null);
                  } else {
                     String var10000 = "";
                  }

                  JSONArray updatedAttr = new JSONArray();

                  for (int j = 0; j < inpDet.length(); j++) {
                     JSONObject json = new JSONObject();
                     JSONObject attributeDetails = inpDet.getJSONObject(j);
                     String label = (String)attributeDetails.get("label");
                     String value = (String)attributeDetails.get("value");
                     if (!label.equalsIgnoreCase("SamAccountName") || !value.equalsIgnoreCase(loginName)) {
                        json.put("isWorkFlow", true);
                        json.put("LDAP_NAME", label);
                        json.put("VALUE", StrUtil.encodeURIComponent(value));
                        updatedAttr.put(json);
                     }
                  }

                  if (requestStatus.equals("adssp.workflow.request_status.closed")
                     && workflowStatus.equalsIgnoreCase("adssp.workflow.workflow_status.commited")) {
                     HashMap customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
                     Long updatedTime = request.getLong("UPDATED_TIME");
                     String time = TimeZoneUtil.getPresentDateTime(updatedTime, customDateFormat);
                     Hashtable keyPairValue = new Hashtable();
                     AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     keyPairValue.put("dateTime", time);
                     keyPairValue.put("ipAddress", " ");
                     keyPairValue.put("accessURL", AdminHandler.getAccessURL());
                     keyPairValue.put("hostName", " ");
                     keyPairValue.put("updatedAttributes", updatedAttr);
                     ArrayList nIds = new ArrayList();
                     nIds.add(new Long(15L));
                     nIds.add(new Long(16L));
                     PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
                     keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.self_update_admin"));
                     keyPairValue.put("action", rb.getString("adssp.admin.customize.logon.drag_drop_self_upd"));
                     PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "SELF_UPDATE", true);
                  }
               }
            }
         }
      } catch (Exception var24) {
         logger.log(Level.INFO, "", (Throwable)var24);
      }
   }
}
