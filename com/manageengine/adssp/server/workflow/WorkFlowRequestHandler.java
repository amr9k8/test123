package com.manageengine.adssp.server.workflow;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.configuration.ADQuestionsHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.api.ADSSPAPIErrorHandler;
import com.manageengine.adssp.server.api.ADSSPAPIUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderActionInterface;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderInterface;
import java.sql.Connection;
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

public class WorkFlowRequestHandler implements WFConstants {
   private static Logger logger = Logger.getLogger(WorkFlowRequestHandler.class.getName());
   public static String[] reqStatusFilters = new String[]{
      "ALL_REQUESTS", "MY_REQUESTS", "MY_AWAITING_EXECUTION", "MY_REJECTED_REQUESTS", "MY_OPEN_REQUESTS", "MY_CLOSED_REQUESTS"
   };
   public static String[] requestActions = new String[]{
      "ALL",
      "adssp.config.admin_tools.helpdesk.action_self_update",
      "adssp.config.admin_tools.helpdesk.action_grp_subscription",
      "adssp.config.admin_tools.helpdesk.action_change_pwd",
      "adssp.config.admin_tools.helpdesk.action_reset_pwd",
      "adssp.config.admin_tools.helpdesk.action_unlock_account"
   };
   public static String[] localReqStatusFilters = new String[]{
      "ALL",
      "adssp.workflow.request_status.open",
      "adssp.workflow.request_status.closed",
      "adssp.workflow.request_status.deleted",
      "adssp.workflow.request_status.cancelled"
   };
   public static final String CL_REQ_ID = "CL_REQ_ID";
   public static final String CL_SUB_ID = "CL_SUB_ID";
   public static final String CL_CREATION_TIME = "CL_CREATION_TIME";
   public static final String CL_UPDATION_TIME = "CL_UPDATION_TIME";
   public static final String CL_WF_STATUS = "CL_WF_STATUS";
   public static final String CL_REQ_STATUS = "CL_REQ_STATUS";
   public static final String CL_REQ_OWNER = "CL_REQ_OWNER";
   public static final String CL_DESC = "CL_DESC";
   public static final String CL_PRIORITY = "CL_PRIORITY";
   public static final String CL_REQ_ACTION = "CL_REQ_ACTION";
   static HashMap<String, String> dbColumnVsClientColumn = new HashMap<>();
   static HashMap<String, String> clientColumnVsDBColumn = new HashMap<>();

   public static void createPendingRequests() {
      createPendingRequests(null);
   }

   public static void createPendingRequests(Long loginId) {
      Properties domainDetails = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), null, 0);
         if (loginId != null) {
            criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
            domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         }

         DataObject dO = CommonUtil.getPersistence().get("SSPWFAllRequests", criteria);
         Iterator rows = dO.getRows("SSPWFAllRequests");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            createWorkflowRequest((Long)row.get("UNIQUE_ID"), domainDetails);
         }
      } catch (Exception var6) {
         logger.log(Level.FINE, "", (Throwable)var6);
      }
   }

   private static void createWorkflowRequest(Long uniqueId, Properties domainDetails) {
      JSONObject wfRequest = getWorkflowRequest(uniqueId);

      try {
         JSONObject requestDetails = wfRequest.getJSONObject("REQUEST_DETAILS");
         if (domainDetails == null) {
            domainDetails = ADAuthHandler.getLoginUserDetails(requestDetails.getLong("LOGIN_ID"));
         }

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

   public static JSONObject getWorkflowRequestFromReqId(Long loginId, Long requestId) {
      try {
         Criteria requestIdMatchCriteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), requestId, 0);
         requestIdMatchCriteria = requestIdMatchCriteria.and(new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0));
         Long uniqueId = (Long)DBUtil.getColumnValue("SSPWFAllRequests", "UNIQUE_ID", requestIdMatchCriteria);
         if (uniqueId != null) {
            JSONObject result = getWorkflowRequest(uniqueId);
            formatViewObjectResponse(result, loginId);
            return result;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public static JSONObject getWorkflowRequest(Long requestUniqueID) {
      JSONObject result = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "UNIQUE_ID"), requestUniqueID, 0);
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

   public static JSONObject getAllRequests(Long loginId, Long policyId, JSONObject requestParams, boolean deleteUnmatchedRequest) throws Exception {
      JSONObject result = null;
      JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId);
      Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
      String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
      String loginName = domainDetails.getProperty("LOGIN_NAME");
      if (workflowConfiguration != null) {
         String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerClass", null);
         Long providerId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerId");
         WFProviderInterface workflowProvider = (WFProviderInterface)Class.forName(providerClass).newInstance();
         requestParams.put("userName", loginName);
         requestParams.put("domainName", domainName);
         if (!requestParams.has("requestAction")) {
            requestParams.put("requestAction", "ALL");
         }

         result = workflowProvider.getAllRequests(requestParams);
         updateRequests(result, providerId, null);
         if (deleteUnmatchedRequest) {
            deleteUnMatchedRequests(result, null, loginId);
         }
      }

      return result;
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
                     requesterId = ADSSPUserHandler.getLoginId(requestDetail.optString("REQUESTER_NAME", null), domainDetails.optString("DOMAIN_NAME", null));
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
                     JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
                     Long updatedTime = request.getLong("UPDATED_TIME");
                     String time = TimeZoneUtil.getPresentDateTime(updatedTime, customDateFormat);
                     Hashtable keyPairValue = new Hashtable();
                     ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     keyPairValue.put("dateTime", time);
                     keyPairValue.put("ipAddress", " ");
                     keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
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

   public static void deleteAllRequests(String domainName) {
      try {
         List<String> tables = new ArrayList<>();
         tables.add("AaaLogin");
         tables.add("SSPWFAllRequests");
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "REQUEST_STATUS"), "adssp.workflow.request_status.deleted", 1);
         DataObject dO = CommonUtil.getPersistence().get(tables, criteria);
         Iterator rows = dO.getRows("SSPWFAllRequests");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            row.set("REQUEST_STATUS", "adssp.workflow.request_status.deleted");
            dO.updateRow(row);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var6) {
         logger.log(Level.FINE, "", (Throwable)var6);
      }
   }

   public static JSONObject getAllRequestsFromDB(Long loginId, JSONObject requestParams) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray requests = new JSONArray();
      JSONObject navigationParams = requestParams.optJSONObject("NAVIGATION_PARAMS");
      int startIndex = navigationParams.optInt("startIndex", -1);
      int range = navigationParams.optInt("range", 25);
      int resultCount = 0;
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery query = new SelectQueryImpl(new Table("SSPWFAllRequests"));
         JSONArray showColumns = requestParams.optJSONArray("SHOW_COLUMNS");
         boolean noColumnAdded = true;
         List dbColumnsList = new ArrayList();
         if (showColumns != null && showColumns.length() > 0) {
            List<Column> showColumnsList = new ArrayList<>();

            for (int i = 0; i < showColumns.length(); i++) {
               JSONObject eachColumn = showColumns.getJSONObject(i);
               String dbColumnName = eachColumn.optString("COLUMN_ID");
               if (dbColumnName != null && clientColumnVsDBColumn.containsKey(dbColumnName)) {
                  noColumnAdded = false;
                  dbColumnName = clientColumnVsDBColumn.get(dbColumnName);
                  if (dbColumnName.equals("REQUEST_ACTION")) {
                     dbColumnsList.add("WF_ACTION_NAME");
                     showColumnsList.add(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"));
                  } else {
                     dbColumnsList.add(dbColumnName);
                     showColumnsList.add(Column.getColumn("SSPWFAllRequests", dbColumnName));
                  }
               }
            }

            query.addSelectColumns(showColumnsList);
         }

         if (noColumnAdded) {
            query.addSelectColumn(Column.getColumn("SSPWFAllRequests", "*"));
         }

         query.addJoin(new Join("SSPWFAllRequests", "SSPWFProviderVsActions", new String[]{"WF_PROVIDER_ACTION_ID"}, new String[]{"WF_PROVIDER_ACTION_ID"}, 2));
         query.addJoin(new Join("SSPWFProviderVsActions", "SSPWFRequestActions", new String[]{"WF_ACTION_ID"}, new String[]{"WF_ACTION_ID"}, 2));
         query.setCriteria(constructCriteria(loginId, requestParams));
         resultCount = getTotalRequestCount(loginId, requestParams);
         query.setRange(new Range(startIndex, range));
         query.addSortColumn(new SortColumn(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), false));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         String sql = relationalAPI.getSelectSQL(query);
         JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject request = new JSONObject();

            for (String col : dbColumnsList) {
               String clientID = col;
               if (dbColumnVsClientColumn.containsKey(col)) {
                  clientID = dbColumnVsClientColumn.get(col);
               } else if ("WF_ACTION_NAME".equals(col)) {
                  clientID = "CL_REQ_ACTION";
               }

               if (!col.equals("CREATED_TIME") && !col.equals("UPDATED_TIME")) {
                  request.put(clientID, dataSet.getValue(col));
               } else {
                  Long timeValue = (Long)dataSet.getValue(col);
                  if (timeValue != null) {
                     String formattedTime = TimeZoneUtil.getTimeInCustomFormat(timeValue, customDateFormat);
                     request.put(clientID, formattedTime);
                  }
               }
            }

            requests.put(request);
         }

         result.put("REQUEST_COUNT", resultCount);
         result.put("REQUESTS", requests);
      } catch (Exception var26) {
         var26.printStackTrace();
         logger.log(Level.FINE, "", (Throwable)var26);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return result;
   }

   private static Criteria constructCriteria(Long loginId, JSONObject requestObject) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
      JSONObject searchParams = requestObject.optJSONObject("SEARCH_PARAMS");
      if (searchParams != null && searchParams.length() > 0) {
         Criteria searchCrit = null;
         Iterator searchColumns = searchParams.keys();

         while (searchColumns.hasNext()) {
            String searchColumn = (String)searchColumns.next();
            if (clientColumnVsDBColumn.containsKey(searchColumn)) {
               String dbSearchColumn = clientColumnVsDBColumn.get(searchColumn);
               if (dbSearchColumn.equals("REQUEST_ACTION")) {
                  String requestAction = searchParams.optString(searchColumn, null);
                  if (requestAction != null && !requestAction.equals("") && !requestAction.equals("ALL")) {
                     if (searchCrit == null) {
                        searchCrit = new Criteria(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"), requestAction, 0);
                     } else {
                        searchCrit = searchCrit.and(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"), requestAction, 0);
                     }
                  }
               } else {
                  Object searchValue = searchParams.opt(searchColumn);
                  if (searchValue != null && !searchValue.equals("")) {
                     if (dbSearchColumn.equals("REQUEST_ID")) {
                        if (searchCrit == null) {
                           searchCrit = new Criteria(Column.getColumn("SSPWFAllRequests", dbSearchColumn), Long.valueOf(searchValue + ""), 12);
                        } else {
                           searchCrit = searchCrit.or(Column.getColumn("SSPWFAllRequests", dbSearchColumn), Long.valueOf(searchValue + ""), 12);
                        }
                     } else if (searchCrit == null) {
                        searchCrit = new Criteria(Column.getColumn("SSPWFAllRequests", dbSearchColumn), searchValue, 12);
                     } else {
                        searchCrit = searchCrit.or(Column.getColumn("SSPWFAllRequests", dbSearchColumn), searchValue, 12);
                     }
                  }
               }
            }
         }

         if (searchCrit != null) {
            criteria = criteria.and(searchCrit);
         }

         String requestId = requestObject.has("requestId") ? requestObject.optString("requestId", null) : "";
         if (requestId != null && !requestId.equals("")) {
            Criteria requestIdCriteria = new Criteria(Column.getColumn("SSPWFAllRequests", "SUBJECT"), requestId, 12);
            if (requestId.matches("^[0-9]+$")) {
               try {
                  requestIdCriteria = requestIdCriteria.or(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), Long.valueOf(requestId), 12);
               } catch (NumberFormatException var9) {
                  logger.log(Level.FINE, "", (Throwable)var9);
               }
            }

            criteria = criteria.and(requestIdCriteria);
         }

         String requestAction = requestObject.has("requestAction") ? requestObject.optString("requestAction", null) : null;
         if (requestAction != null && !requestAction.equals("ALL")) {
            criteria = criteria.and(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"), requestAction, 0);
         }
      }

      String filterParams = localReqStatusFilters[requestObject.optInt("FILTER_PARAMS", 0)];
      if (filterParams != null && !filterParams.equals("ALL")) {
         criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "REQUEST_STATUS"), filterParams, 0);
      }

      return criteria;
   }

   public static int getTotalRequestCount(Long loginId, JSONObject requestParams) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(new Table("SSPWFAllRequests"));
      selectQuery.addJoin(
         new Join("SSPWFAllRequests", "SSPWFProviderVsActions", new String[]{"WF_PROVIDER_ACTION_ID"}, new String[]{"WF_PROVIDER_ACTION_ID"}, 2)
      );
      selectQuery.addJoin(new Join("SSPWFProviderVsActions", "SSPWFRequestActions", new String[]{"WF_ACTION_ID"}, new String[]{"WF_ACTION_ID"}, 2));
      selectQuery.setCriteria(constructCriteria(loginId, requestParams));
      return DBUtil.getCount(selectQuery);
   }

   public static int getPendingRequestCount(Long loginId) {
      return getPendingRequestCount(loginId, null);
   }

   public static int getPendingRequestCount(Long loginId, Long policyId, String actionName) {
      try {
         JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId, actionName);
         if (workflowConfiguration != null) {
            Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
            return getPendingRequestCount(loginId, providerActionId);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return 0;
   }

   public static int getPendingRequestCount(Long loginId, Long providerActionId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "REQUEST_STATUS"), "adssp.workflow.request_status.open", 0);
         if (providerActionId != null) {
            criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
         }

         DataObject dO = CommonUtil.getPersistence().get("SSPWFAllRequests", criteria);
         return dO.isEmpty() ? 0 : dO.size("SSPWFAllRequests");
      } catch (Exception var4) {
         logger.log(Level.FINE, "", (Throwable)var4);
         return 0;
      }
   }

   public static JSONObject getRequestDetails(Long loginId, Long policyId, JSONObject params) throws Exception {
      JSONObject result = null;
      JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId);
      Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
      String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
      String loginName = domainDetails.getProperty("LOGIN_NAME");
      if (workflowConfiguration != null) {
         String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerClass", null);
         Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
         WFProviderInterface workflowProvider = (WFProviderInterface)Class.forName(providerClass).newInstance();
         params.put("userName", loginName);
         params.put("domainName", domainName);
         result = workflowProvider.getRequestDetails(params);
         if (!result.has("ERROR_CODE")) {
            updateRequests(result, providerActionId);
            formatViewObjectResponse(result, loginId);
         }
      }

      return result;
   }

   private static void formatViewObjectResponse(JSONObject result, Long loginId) throws Exception {
      JSONObject requestObjectDetails = result.optJSONObject("REQUEST_DETAILS");
      if (requestObjectDetails != null) {
         Iterator keys = requestObjectDetails.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            if (key.equalsIgnoreCase("CREATED_TIME") || key.equalsIgnoreCase("UPDATED_TIME")) {
               JSONObject customDateFormat = TimeZoneUtil.getCustomDateFormat(loginId);
               Long createdTime = requestObjectDetails.optLong(key);
               if (createdTime != null) {
                  String formattedCreatedTime = TimeZoneUtil.getPresentDateTime(createdTime, customDateFormat);
                  requestObjectDetails.put(key, formattedCreatedTime);
               }
            }
         }
      }

      JSONArray formattedHistoryDetails = new JSONArray();
      JSONArray historyDetails = result.optJSONArray("HISTORY_DETAILS");
      int historyDetCount = historyDetails == null ? -1 : historyDetails.length();
      if (historyDetCount > 0) {
         for (int i = 0; i < historyDetCount; i++) {
            JSONArray eachHistoryActivities = historyDetails.getJSONArray(i);
            int eachHistoryCount = eachHistoryActivities == null ? -1 : eachHistoryActivities.length();
            if (eachHistoryCount > 0) {
               JSONObject formatedHistoryActivity = new JSONObject();

               for (int j = 0; j < eachHistoryCount; j++) {
                  JSONObject eachActivity = eachHistoryActivities.getJSONObject(j);
                  String activityName = eachActivity.optString("name", null);
                  if (activityName.equals("auditEntry")) {
                     formatedHistoryActivity.put("ACTIVITY_AUDIT", eachActivity.optString("value", null));
                  } else if (activityName.equals("comments")) {
                     formatedHistoryActivity.put("ACTIVITY_COMMENT", eachActivity.get("value"));
                  }
               }

               if (formatedHistoryActivity.length() > 0) {
                  formattedHistoryDetails.put(formatedHistoryActivity);
               }
            }
         }

         result.put("HISTORY_DETAILS", formattedHistoryDetails);
      }

      JSONArray taskDetails = result.optJSONArray("TASK_DETAILS");
      int taskDetailCount = taskDetails == null ? -1 : taskDetails.length();
      if (taskDetailCount > 0) {
         for (int ix = 0; ix < taskDetailCount; ix++) {
            JSONObject eachTaskObject = taskDetails.getJSONObject(ix);
            boolean isGroupTask = "Add To Group".equalsIgnoreCase(eachTaskObject.optString("REQUEST_ACTION"))
               | "Remove from Group".equalsIgnoreCase(eachTaskObject.optString("REQUEST_ACTION"));
            boolean isRPUATask = "adssp.config.admin_tools.helpdesk.action_reset_pwd".equalsIgnoreCase(requestObjectDetails.optString("REQUEST_ACTION_TYPE"))
               | "adssp.config.admin_tools.helpdesk.action_unlock_account".equalsIgnoreCase(requestObjectDetails.optString("REQUEST_ACTION_TYPE"));
            List<String> toBeIgnoredInputs = new ArrayList<>();
            toBeIgnoredInputs.add("isRemoveAllGroup");
            toBeIgnoredInputs.add("sAMAccountName");
            List<String> toBeIgnoredColumns = new ArrayList<>();
            toBeIgnoredColumns.add("Creation Status");
            toBeIgnoredColumns.add("sAMAccountName");
            String inputDetailsAsString = "";
            JSONObject newInputDetails = new JSONObject();
            JSONArray inputDetailsFromWFProvider = eachTaskObject.optJSONArray("INPUT_DETAILS");

            for (int index = 0; index < inputDetailsFromWFProvider.length(); index++) {
               JSONObject eachInputObject = inputDetailsFromWFProvider.getJSONObject(index);
               String ldapName = eachInputObject.optString("label", null);
               if (!toBeIgnoredInputs.contains(ldapName) || isRPUATask) {
                  if (!inputDetailsAsString.equals("")) {
                     inputDetailsAsString = inputDetailsAsString + ",";
                  }

                  inputDetailsAsString = inputDetailsAsString + ldapName;
               }

               if (isRPUATask) {
                  String dbDisplayName = getAttributeDisplayName(ldapName);
                  if (dbDisplayName != null) {
                     ldapName = dbDisplayName;
                  }

                  newInputDetails.put(ldapName, eachInputObject.optString("value", null));
               }
            }

            eachTaskObject.put("APPENDED_INPUT_DETAILS", inputDetailsAsString);
            String requestStatus = requestObjectDetails.optString("REQUEST_STATUS", null);
            JSONArray resultSet = eachTaskObject.optJSONArray("RESULT_DETAIL_LIST");
            JSONArray resultSetArray = resultSet.getJSONArray(0);

            for (int jx = 0; jx < resultSetArray.length(); jx++) {
               JSONObject eachResultObject = resultSetArray.getJSONObject(jx);
               String ldapDispName = eachResultObject.optString("DISPLAY_NAME", null);
               String ldapNamex = eachResultObject.optString("LDAP_NAME", null);
               if ("status".equalsIgnoreCase(ldapNamex) || "message".equalsIgnoreCase(ldapNamex)) {
                  eachTaskObject.put("STATUS", eachResultObject.optString("VALUE", null));
               } else if (!isRPUATask && (!toBeIgnoredColumns.contains(ldapNamex) || requestStatus.equalsIgnoreCase("adssp.workflow.request_status.closed"))) {
                  newInputDetails.put(ldapDispName, eachResultObject.get("VALUE"));
               }
            }

            if (newInputDetails.length() > 0) {
               eachTaskObject.put("INPUT_DETAILS", newInputDetails);
            }
         }
      }
   }

   public static JSONObject createPasswordResetRequest(JSONObject props, JSONObject requestObject) throws Exception {
      JSONObject requestDetails = new JSONObject();
      String actionName = "RESET_PASSWORD";
      requestDetails.put("WF_ACTION", actionName);
      requestDetails.put("SUBJECT", "Reset Password Request");
      requestDetails.put("DESCRIPTION", "Workflow API - 'Reset Password Request' action is triggered.");
      return createApprovalRequest("adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account", props, requestObject, requestDetails);
   }

   public static JSONObject createUnlockAccountRequest(JSONObject props, JSONObject requestObject) throws Exception {
      JSONObject requestDetails = new JSONObject();
      String actionName = "UNLOCK_ACCOUNT";
      requestDetails.put("WF_ACTION", actionName);
      requestDetails.put("SUBJECT", "Unlock Account Request");
      requestDetails.put("DESCRIPTION", "Workflow API - 'Unlock Account Request' action is triggered.");
      return createApprovalRequest("adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account", props, requestObject, requestDetails);
   }

   public static JSONObject createApprovalRequest(String wfActionName, JSONObject props, JSONObject requestObject, JSONObject requestDetails) throws Exception {
      JSONObject requestStatus = new JSONObject();
      JSONObject wfRequest = new JSONObject();
      new JSONObject();

      try {
         Long policyId = props.getLong("POLICY_ID");
         String userName = props.optString("DOMAIN_USER_NAME", null);
         String domainName = props.optString("DOMAIN_NAME", null);
         String actionName = requestDetails.optString("WF_ACTION", null);
         requestDetails.put("userName", userName);
         requestDetails.put("domainName", domainName);
         requestDetails.put("PRIORITY", "adssp.workflow.request_priority.normal");
         requestDetails.put("ASSIGNED_TO", "-");
         JSONObject inputDetails = getInputDetails(requestObject);
         JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId, wfActionName);
         String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerActionClass", null);
         Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
         WFProviderActionInterface resetUnlockProvider = (WFProviderActionInterface)Class.forName(providerClass).newInstance();

         try {
            wfRequest.put("REQUEST_DETAILS", requestDetails);
            wfRequest.put("INPUT_DETAILS", inputDetails);
            JSONObject result = resetUnlockProvider.createRequest(wfRequest);
            if (result != null && result.has("REQUEST_ID")) {
               requestDetails.put("REQUEST_ID", result.optString("REQUEST_ID", null));
               requestStatus.put("REQUEST_ID", result.optString("REQUEST_ID", null));
               requestStatus.put("STATUS", "SUCCESS");
            } else if (result.has("ERROR_CODE")) {
               requestStatus.put("STATUS", "ERROR");
               Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(result.optString("ERROR_CODE", null));
               String statusMsg = errorProperties.getProperty("STATUS_MESSAGE");
               String errorCode = result.optString("ERROR_CODE", null);
               if (errorCode.equalsIgnoreCase("00001005")) {
                  statusMsg = "adssp.domain_user.workflow.request." + actionName.toLowerCase() + ".request_creation_error";
               } else if (errorCode.equalsIgnoreCase("00000010")) {
                  statusMsg = "adssp.domain_user.workflow.error.domain_not_found";
               } else if (errorCode.equalsIgnoreCase("00000006")) {
                  statusMsg = "adssp.domain_user.workflow.request.api_not_found.request_creation_error";
               }

               requestStatus.put("STATUS_MESSAGE", statusMsg);
            } else if (result.length() == 0) {
               requestStatus.put("STATUS", "FAILURE");
               requestStatus.put("STATUS_MESSAGE", "adssp.domain_user.workflow.error.reset_password.input_details_not_found");
            }
         } catch (Exception var19) {
            var19.printStackTrace();
            requestStatus.put("REQUEST_ID", 0);
            requestStatus.put("STATUS", "SUCCESS");
         }

         if (requestStatus.optString("STATUS", null).equals("SUCCESS")) {
            requestDetails.put("WF_PROVIDER_ACTION_ID", providerActionId);
            Long loginId = ADSSPUserHandler.getLoginId(userName, domainName);
            if (loginId == null) {
               loginId = ADSSPUserHandler.addDomainUser(userName, domainName);
            }

            requestDetails.put("LOGIN_ID", loginId);
            requestDetails.put("WORKFLOW_STATUS", "adssp.workflow.workflow_status.created");
            requestDetails.put("REQUEST_STATUS", "adssp.workflow.request_status.open");
            requestDetails.put("UPDATED_TIME", new Date().getTime());
            saveRequest(wfRequest);
            requestStatus.put("UNIQUE_ID", requestDetails.optString("UNIQUE_ID", null));
            requestStatus.put("STATUS_MESSAGE", "adssp.domain_user.workflow.request." + actionName.toLowerCase() + ".request_creation_success");
         }
      } catch (Exception var20) {
         var20.printStackTrace();
         requestStatus.put("STATUS", "ERROR");
         requestStatus.put("STATUS_MESSAGE", var20.getMessage());
      }

      return ADSSPAPIUtil.getStatusObject(
         requestStatus.optString("STATUS_MESSAGE", null), "SEVERITY_HIGH", requestStatus.optString("STATUS", null), "ACTIVE DIRECTORY"
      );
   }

   private static JSONObject getInputDetails(JSONObject requestObject) throws Exception {
      JSONObject inputDetails = new JSONObject();

      try {
         JSONArray allQuestions = ADQuestionsHandler.getADQuestions();

         for (int i = 0; i < allQuestions.length(); i++) {
            JSONObject question = allQuestions.getJSONObject(i);
            if (ADQuestionsHandler.isADQuestionMappedInWF(question.optString("QUESTION_ID", null))) {
               String ldapName = (String)question.get("ATTRIB_LDAP_NAME");
               String ldapValue = requestObject.optString(ldapName);
               if (ldapValue == null) {
                  throw new Exception("adssp.domain_user.workflow.error.reset_password.input_details_not_found");
               }

               inputDetails.put(ldapName, ldapValue);
            }
         }

         return inputDetails;
      } catch (Exception var7) {
         throw var7;
      }
   }

   public static boolean hasRequests(Long loginId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
         return DBUtil.isRowExist("SSPWFAllRequests", criteria);
      } catch (Exception var2) {
         logger.log(Level.FINE, "", (Throwable)var2);
         return false;
      }
   }

   public static JSONObject getPendingApprovalGroups(String userName, String domainName, JSONObject requestDetails) {
      JSONObject result = new JSONObject();
      String domainDNSName = null;
      String domainFlatName = null;

      try {
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (domainDetails.length() > 0) {
            domainDNSName = domainDetails.optString("DOMAIN_DNS_NAME", null);
            domainFlatName = domainDetails.optString("DOMAIN_FLAT_NAME", null);
         }

         if (requestDetails != null && requestDetails.length() > 0) {
            JSONArray requestList = requestDetails.getJSONArray("REQUEST_LIST");

            for (int i = 0; i < requestList.length(); i++) {
               JSONObject requestDetail = requestList.getJSONObject(i).getJSONObject("REQUEST_DETAILS");
               if (requestDetail.optString("REQUEST_STATUS", null).equalsIgnoreCase("adssp.workflow.request_status.open")
                  && requestDetail.optString("REQUEST_ACTION_TYPE", null).equals("adssp.config.admin_tools.helpdesk.action_grp_subscription")) {
                  JSONArray taskList = requestList.getJSONObject(i).getJSONArray("TASK_DETAILS");

                  for (int j = 0; j < taskList.length(); j++) {
                     JSONObject task = taskList.getJSONObject(j);
                     JSONArray objectList = task.getJSONArray("OBJECT_DETAILS");

                     for (int k = 0; k < objectList.length(); k++) {
                        JSONObject objectDetail = objectList.getJSONObject(k);
                        if (objectDetail.optString("sAMAccountName", null).equalsIgnoreCase(userName)
                           && (
                              objectDetail.optString("domainName", null).equalsIgnoreCase(domainDNSName)
                                 || objectDetail.optString("domainName", null).equalsIgnoreCase(domainFlatName)
                           )) {
                           JSONArray groupList = task.getJSONArray("INPUT_DETAILS");

                           for (int l = 0; l < groupList.length(); l++) {
                              JSONObject groupDetail = groupList.getJSONObject(l);
                              if (groupDetail.has("label")) {
                                 result.put(groupDetail.optString("label", null), groupDetail.optString("value", null));
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return result;
   }

   public static JSONObject getPendingApprovalGroups(Long loginId, Long policyId) {
      JSONObject pendingGroups = new JSONObject();
      Long providerActionId = null;

      try {
         JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(
            policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription"
         );
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String loginName = domainDetails.getProperty("LOGIN_NAME");
         if (workflowConfiguration != null) {
            String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerClass", null);
            providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
            WFProviderInterface groupSubscriptionProvider = (WFProviderInterface)Class.forName(providerClass).newInstance();
            JSONObject userDetails = new JSONObject();
            userDetails.put("userName", loginName);
            userDetails.put("domainName", domainName);
            userDetails.put("requestAction", "adssp.config.admin_tools.helpdesk.action_grp_subscription");
            JSONObject groupSubscriptionRequests = groupSubscriptionProvider.getAllRequests(userDetails);
            if (!groupSubscriptionRequests.has("ERROR_CODE")) {
               updateRequests(groupSubscriptionRequests, providerActionId);
               deleteUnMatchedRequests(groupSubscriptionRequests, providerActionId, loginId);
               pendingGroups = getPendingApprovalGroups(loginName, domainName, groupSubscriptionRequests);
            } else if (groupSubscriptionRequests.optString("ERROR_CODE", null).equalsIgnoreCase("00000010")) {
               deleteAllRequests(domainName);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      try {
         JSONArray pendingRequests = getPendingRequestDetails(loginId, providerActionId);

         for (int i = 0; i < pendingRequests.length(); i++) {
            JSONObject inputDetails = pendingRequests.getJSONObject(i).getJSONObject("INPUT_DETAILS");
            JSONArray names = inputDetails.names();

            for (int j = 0; j < names.length(); j++) {
               String key = names.getString(j);
               if (!key.equalsIgnoreCase("operation")) {
                  pendingGroups.put(key, inputDetails.optString(key, null));
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return pendingGroups;
   }

   public static JSONObject createGSWorkflowRequest(Long loginId, Long policyId, JSONObject requestObj) {
      JSONObject status = new JSONObject();
      JSONObject wfrequest = new JSONObject();
      JSONObject inputDetails = new JSONObject();
      JSONObject requestDetails = new JSONObject();

      try {
         ADSSPResourceBundle rb = (ADSSPResourceBundle)requestObj.get("rb");
         String operation = requestObj.optString("operation", null);
         JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(
            policyId, "adssp.config.admin_tools.helpdesk.action_grp_subscription"
         );
         String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerActionClass", null);
         Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
         WFProviderActionInterface groupSubscriptionProvider = (WFProviderActionInterface)Class.forName(providerClass).newInstance();
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String loginName = domainDetails.getProperty("LOGIN_NAME");
         requestDetails.put("userName", loginName);
         requestDetails.put("domainName", domainName);
         if (operation.equalsIgnoreCase("subscribe")) {
            requestDetails.put("SUBJECT", "Add to Group");
            requestDetails.put("DESCRIPTION", "Workflow API - 'Add to Group' action is triggered.");
         } else {
            requestDetails.put("SUBJECT", "Remove From Group");
            requestDetails.put("DESCRIPTION", "Workflow API - 'Remove from Group' action is triggered.");
         }

         requestDetails.put("PRIORITY", "adssp.workflow.request_priority.normal");
         requestDetails.put("ASSIGNED_TO", "-");
         inputDetails.put(requestObj.optString("groupName", null), requestObj.optString("sid", null));
         inputDetails.put("operation", operation);
         wfrequest.put("REQUEST_DETAILS", requestDetails);
         wfrequest.put("INPUT_DETAILS", inputDetails);

         try {
            JSONObject requestStatus = groupSubscriptionProvider.createRequest(wfrequest);
            if (requestStatus.has("REQUEST_ID")) {
               requestDetails.put("REQUEST_ID", requestStatus.optString("REQUEST_ID", null));
               status.put("operation", operation);
               status.put("eSTATUS", rb.getString("adssp.domain_user.my_group_pendingApproval.text"));
               status.put("buttonText", rb.getString("adssp.domain_user.my_group_pendingApproval.text"));
               status.put("isWorkflowEnabled", true);
            } else if (requestStatus.has("ERROR_CODE")) {
               Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(requestStatus.optString("ERROR_CODE", null));
               String errorMsg = errorProperties.getProperty("STATUS_MESSAGE");
               String errorCode = requestStatus.optString("ERROR_CODE", null);
               if (errorCode.equalsIgnoreCase("00001005")) {
                  errorMsg = "adssp.domain_user.workflow.request.groups_subscription.request_creation_error";
               } else if (errorCode.equalsIgnoreCase("00000010")) {
                  errorMsg = "adssp.domain_user.workflow.error.domain_not_found";
               }

               status.put("operation", "failed");
               status.put("eSTATUS", rb.getString(errorMsg));
               status.put("buttonText", rb.getString(errorMsg));
               status.put("isWorkflowEnabled", true);
            } else {
               status.put("operation", "failed");
               status.put("eSTATUS", rb.getString("adssp.domain_user.workflow.request.groups_subscription.request_creation_error"));
               status.put("buttonText", rb.getString("adssp.domain_user.workflow.request.groups_subscription.request_creation_error"));
               status.put("isWorkflowEnabled", true);
            }
         } catch (Exception var20) {
            status.put("operation", operation);
            status.put("eSTATUS", rb.getString("adssp.domain_user.my_group_pendingApproval.text"));
            status.put("buttonText", rb.getString("adssp.domain_user.my_group_pendingApproval.text"));
            status.put("isWorkflowEnabled", true);
            var20.printStackTrace();
         }

         if (status.optString("eSTATUS", null).equals(rb.getString("adssp.domain_user.my_group_pendingApproval.text"))) {
            requestDetails.put("WF_PROVIDER_ACTION_ID", providerActionId);
            requestDetails.put("LOGIN_ID", loginId);
            requestDetails.put("WORKFLOW_STATUS", "adssp.workflow.workflow_status.created");
            requestDetails.put("REQUEST_STATUS", "adssp.workflow.request_status.open");
            requestDetails.put("UPDATED_TIME", new Date().getTime());
            saveRequest(wfrequest);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return status;
   }

   public static JSONArray getPendingRequestDetails(Long loginId, Long providerActionId) {
      JSONArray result = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0);
         criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
         criteria = criteria.and(Column.getColumn("SSPWFAllRequests", "REQUEST_STATUS"), "adssp.workflow.request_status.open", 0);
         List<String> tableList = new ArrayList<>();
         new ArrayList();
         tableList.add("SSPWFAllRequests");
         tableList.add("SSPWFAllRequestInputs");
         DataObject dO = CommonUtil.getPersistence().get(tableList, criteria);
         Iterator rows = dO.getRows("SSPWFAllRequests");

         while (rows.hasNext()) {
            JSONObject request = new JSONObject();
            JSONObject requestDetails = new JSONObject();
            Row requestRow = (Row)rows.next();

            for (String col : requestRow.getColumns()) {
               requestDetails.put(col, requestRow.get(col));
            }

            request.put("REQUEST_DETAILS", requestDetails);
            Row inputRow = dO.getRow(
               "SSPWFAllRequestInputs", new Criteria(Column.getColumn("SSPWFAllRequestInputs", "UNIQUE_ID"), requestDetails.getLong("UNIQUE_ID"), 0)
            );
            request.put("INPUT_DETAILS", new JSONObject(inputRow.get("INPUT_OBJECT").toString()));
            result.put(request);
         }
      } catch (Exception var13) {
         logger.log(Level.FINE, "", (Throwable)var13);
      }

      return result;
   }

   public static int getSelfUpdatePendingRequestCount(Long loginId, Long policyId) {
      Long providerActionId = null;

      try {
         JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId, "adssp.config.admin_tools.helpdesk.action_self_update");
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String loginName = domainDetails.getProperty("LOGIN_NAME");
         if (workflowConfiguration != null) {
            String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerClass", null);
            providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
            WFProviderInterface selfUpdateProvider = (WFProviderInterface)Class.forName(providerClass).newInstance();
            JSONObject userDetails = new JSONObject();
            userDetails.put("userName", loginName);
            userDetails.put("domainName", domainName);
            userDetails.put("requestAction", "adssp.config.admin_tools.helpdesk.action_self_update");
            JSONObject requestResult = selfUpdateProvider.getAllRequests(userDetails);
            if (!requestResult.has("ERROR_CODE")) {
               updateRequests(requestResult, providerActionId);
               deleteUnMatchedRequests(requestResult, providerActionId, loginId);
            } else if (requestResult.optString("ERROR_CODE", null).equalsIgnoreCase("00000010")) {
               deleteAllRequests(domainName);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage());
      }

      return getPendingRequestCount(loginId, providerActionId);
   }

   public static JSONObject createSUWorkflowRequest(Long loginId, Long policyId, ArrayList<Hashtable> modifiedAttributes, ADSSPResourceBundle rb) {
      JSONObject requestStatus = new JSONObject();
      JSONObject wfRequest = new JSONObject();
      JSONObject requestDetails = new JSONObject();
      JSONObject inputDetails = new JSONObject();

      try {
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
         String loginName = domainDetails.getProperty("LOGIN_NAME");
         if (!modifiedAttributes.isEmpty()) {
            inputDetails.put("sAMAccountName", loginName);

            for (Hashtable attribute : modifiedAttributes) {
               inputDetails.put(attribute.get("ATTRIB_LDAP_NAME").toString(), attribute.get("ATTRIB_VALUE").toString());
            }

            JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(policyId, "adssp.config.admin_tools.helpdesk.action_self_update");
            String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerActionClass", null);
            Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
            WFProviderActionInterface selfUpdateProvider = (WFProviderActionInterface)Class.forName(providerClass).newInstance();
            requestDetails.put("userName", loginName);
            requestDetails.put("domainName", domainName);
            requestDetails.put("SUBJECT", "Modify User Attributes");
            requestDetails.put("DESCRIPTION", "Workflow API - 'Modify User Attributes' action is triggered.");
            requestDetails.put("PRIORITY", "adssp.workflow.request_priority.normal");
            requestDetails.put("ASSIGNED_TO", "-");

            try {
               wfRequest.put("REQUEST_DETAILS", requestDetails);
               wfRequest.put("INPUT_DETAILS", inputDetails);
               JSONObject result = selfUpdateProvider.createRequest(wfRequest);
               if (result != null && result.has("REQUEST_ID")) {
                  requestDetails.put("REQUEST_ID", result.optString("REQUEST_ID", null));
                  requestStatus.put("REQUEST_ID", result.optString("REQUEST_ID", null));
                  requestStatus.put("STATUS", "SUCCESS");
               } else if (result.has("ERROR_CODE")) {
                  requestStatus.put("STATUS", "FAILURE");
                  Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(result.optString("ERROR_CODE", null));
                  String statusMsg = errorProperties.getProperty("STATUS_MESSAGE");
                  String errorCode = result.optString("ERROR_CODE", null);
                  if (errorCode.equalsIgnoreCase("00001005")) {
                     statusMsg = "adssp.domain_user.workflow.request.self_update.request_creation_error";
                  } else if (errorCode.equalsIgnoreCase("00000010")) {
                     statusMsg = "adssp.domain_user.workflow.error.domain_not_found";
                  }

                  requestStatus.put("STATUS_MESSAGE", statusMsg);
               } else if (result.length() == 0) {
                  requestStatus.put("STATUS", "FAILURE");
                  requestStatus.put("STATUS_MESSAGE", "adssp.domain_user.workflow.error.reset_password.input_details_not_found");
               }
            } catch (Exception var19) {
               logger.log(Level.FINE, "", (Throwable)var19);
               requestStatus.put("REQUEST_ID", 0);
               requestStatus.put("STATUS", "SUCCESS");
            }

            if (requestStatus.optString("STATUS", null).equals("SUCCESS")) {
               requestDetails.put("WF_PROVIDER_ACTION_ID", providerActionId);
               requestDetails.put("LOGIN_ID", loginId);
               requestDetails.put("WORKFLOW_STATUS", "adssp.workflow.workflow_status.created");
               requestDetails.put("REQUEST_STATUS", "adssp.workflow.request_status.open");
               requestDetails.put("UPDATED_TIME", new Date().getTime());
               saveRequest(wfRequest);
               requestStatus.put("UNIQUE_ID", requestDetails.optString("UNIQUE_ID", null));
            }
         } else {
            requestStatus.put("STATUS", "NO_UPDATE");
         }
      } catch (Exception var20) {
         logger.log(Level.FINE, "", (Throwable)var20);
      }

      return requestStatus;
   }

   public static Boolean isDeletedRequest(Long loginId, Long requestId) {
      try {
         Criteria requestIdMatchCriteria = new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_ID"), requestId, 0);
         requestIdMatchCriteria = requestIdMatchCriteria.and(new Criteria(Column.getColumn("SSPWFAllRequests", "LOGIN_ID"), loginId, 0));
         requestIdMatchCriteria = requestIdMatchCriteria.and(
            new Criteria(Column.getColumn("SSPWFAllRequests", "REQUEST_STATUS"), "adssp.workflow.request_status.deleted", 0)
         );
         return DBUtil.isRowExist("SSPWFAllRequests", requestIdMatchCriteria);
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   private static String getAttributeDisplayName(String ldapName) {
      ldapName = ldapName.toLowerCase();
      Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), new Integer(2000), 7);
      crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"), ldapName, 0));
      return (String)DBUtil.getColumnValue("ADSMAttributeDetails", "ATTRIB_DISP_NAME", crit);
   }

   static {
      dbColumnVsClientColumn.put("REQUEST_ID", "CL_REQ_ID");
      dbColumnVsClientColumn.put("SUBJECT", "CL_SUB_ID");
      dbColumnVsClientColumn.put("CREATED_TIME", "CL_CREATION_TIME");
      dbColumnVsClientColumn.put("UPDATED_TIME", "CL_UPDATION_TIME");
      dbColumnVsClientColumn.put("WORKFLOW_STATUS", "CL_WF_STATUS");
      dbColumnVsClientColumn.put("REQUEST_STATUS", "CL_REQ_STATUS");
      dbColumnVsClientColumn.put("ASSIGNED_TO", "CL_REQ_OWNER");
      dbColumnVsClientColumn.put("DESCRIPTION", "CL_DESC");
      dbColumnVsClientColumn.put("PRIORITY", "CL_PRIORITY");
      dbColumnVsClientColumn.put("REQUEST_ACTION", "CL_REQ_ACTION");
      clientColumnVsDBColumn.put("CL_REQ_ID", "REQUEST_ID");
      clientColumnVsDBColumn.put("CL_SUB_ID", "SUBJECT");
      clientColumnVsDBColumn.put("CL_CREATION_TIME", "CREATED_TIME");
      clientColumnVsDBColumn.put("CL_UPDATION_TIME", "UPDATED_TIME");
      clientColumnVsDBColumn.put("CL_WF_STATUS", "WORKFLOW_STATUS");
      clientColumnVsDBColumn.put("CL_REQ_STATUS", "REQUEST_STATUS");
      clientColumnVsDBColumn.put("CL_REQ_OWNER", "ASSIGNED_TO");
      clientColumnVsDBColumn.put("CL_DESC", "DESCRIPTION");
      clientColumnVsDBColumn.put("CL_PRIORITY", "PRIORITY");
      clientColumnVsDBColumn.put("CL_REQ_ACTION", "REQUEST_ACTION");
   }
}
