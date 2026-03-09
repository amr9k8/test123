package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.idmf.fw.api.json.IDMResources.ResourceType;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMEntityMappingDataAPI extends IDMEntityMappingConstants {
   private static Logger logger = Logger.getLogger(IDMEntityMappingDataAPI.class.getName());

   public static JSONObject getAssignedPolicies(Long appConfigId, JSONObject requestData) {
      JSONObject responseData = new JSONObject();
      JSONArray data = new JSONArray();
      JSONObject meta = new JSONObject();

      try {
         int pageNumber = requestData.optInt("PAGE_NUMBER", 1);
         int pageSize = requestData.optInt("PAGE_SIZE", 25);
         JSONObject searchCritObj = requestData.optJSONObject("SEARCH_CRITERIA");
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         Join policyDataJoin = new Join("SSPPSPolicies", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1);
         sq.addJoin(policyDataJoin);
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), true));
         Criteria searchCriteria = null;
         if (searchCritObj != null && searchCritObj.length() != 0) {
            String[] searchColumns = new String[]{"POLICY_NAME", "DOMAIN_NAME"};

            for (String column : searchColumns) {
               String searchData = searchCritObj.optString(column, "");
               if (searchCritObj.has(column) && !searchData.equalsIgnoreCase("")) {
                  Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  if (searchCriteria != null) {
                     searchCriteria = searchCriteria.and(crit);
                  } else {
                     searchCriteria = crit;
                  }
               }
            }
         }

         Criteria c = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         c = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), appConfigId, 0);
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            c = c.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         c = c.and(PolicyHandler.getExcludedPoliciesCriteria());
         if (searchCriteria != null) {
            c = c.and(searchCriteria);
         }

         sq.setCriteria(c);
         if (pageSize > 0) {
            Integer totalCount = DBUtil.getUnmodifiedQueryCount(sq);
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
            Range range = DBUtil.constructRange(pageNumber, pageSize);
            sq.setRange(range);
         }

         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get(sq);
         Iterator<?> policyiterator = dataobject.getRows("PolicyConfiguration");

         while (policyiterator.hasNext()) {
            JSONObject eachPolicyData = new JSONObject();
            JSONObject policy = new JSONObject();
            Row r = (Row)policyiterator.next();
            policy.put("POLICY_ID", r.get("POLICY_ID"));
            policy.put("POLICY_NAME", r.get("POLICY_NAME"));
            policy.put("DOMAIN_NAME", r.get("DOMAIN_NAME"));
            policy.put("IS_SELECTED", false);
            eachPolicyData.put("type", ResourceType.IDM_APP_POLICY_DETAILS.getResType());
            eachPolicyData.put("id", r.get("POLICY_ID"));
            eachPolicyData.put("attributes", policy);
            data.put(eachPolicyData);
         }

         responseData = JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var19) {
         logger.log(Level.SEVERE, " :: Exception in the getAssignedPolicies :: " + var19.getMessage());
      }

      return responseData;
   }

   public static JSONObject getUnassignedPolicies(Long configId, JSONObject requestData) {
      JSONObject responseData = new JSONObject();
      JSONArray data = new JSONArray();
      JSONObject meta = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         int pageNumber = requestData.optInt("PAGE_NUMBER", 1);
         int pageSize = requestData.optInt("PAGE_SIZE", 25);
         JSONObject searchCritObj = requestData.optJSONObject("SEARCH_CRITERIA");
         boolean selectAll = requestData.optBoolean("SELECT_ALL_ENTITY");
         Criteria policyDomainCrit = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            policyDomainCrit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
         }

         Criteria searchCriteria = null;
         if (searchCritObj != null && searchCritObj.length() != 0) {
            String[] searchColumns = new String[]{"POLICY_NAME", "DOMAIN_NAME"};

            for (String column : searchColumns) {
               String searchData = searchCritObj.optString(column, "");
               if (searchCritObj.has(column) && !searchData.equalsIgnoreCase("")) {
                  Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  if (searchCriteria != null) {
                     searchCriteria = searchCriteria.and(crit);
                  } else {
                     searchCriteria = crit;
                  }
               }
            }
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         selectQuery.addSelectColumn(Column.getColumn("SSPPSPolicies", "POLICY_ID"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configId, 0));
         RelationalAPI relationalAPI = CommonUtil.getRelationalApi();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);
         ArrayList obj = new ArrayList();

         while (dataSet.next()) {
            obj.add(dataSet.getValue(1));
         }

         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), obj.toArray(), 9);
         crit = crit.and(PolicyHandler.getExcludedPoliciesCriteria());
         if (policyDomainCrit != null) {
            crit = crit.and(policyDomainCrit);
         }

         if (searchCriteria != null) {
            crit = crit.and(searchCriteria);
         }

         SelectQuery query = QueryConstructor.get("PolicyConfiguration", crit);
         query.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), true));
         int startIndex = -1;
         if (pageSize > 0) {
            Integer totalCount = DBUtil.getUnmodifiedQueryCount(query);
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
            startIndex = (pageNumber - 1) * pageSize + 1;
         }

         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get(query);
         String configuredAppName = "";
         String configuredDomainName = "";
         if (configId != null && configId > 0L) {
            configuredAppName = (String)IDMAppHandler.getAppDetails((Long)IDMAppHandler.getAppConfigProperty(configId, "APP_ID"), "APP_NAME");
            configuredDomainName = configuredAppName.equalsIgnoreCase("ad") ? IDMAppHandler.getAppConfigParams(configId, "DOMAIN_NAME") : "";
         } else {
            configuredAppName = requestData.optString("APP_NAME");
            configuredDomainName = requestData.optString("DOMAIN_NAME");
         }

         int count = 0;
         int eachPolicyCount = 0;
         Iterator<?> policyiterator = dataobject.getRows("PolicyConfiguration");

         while (policyiterator.hasNext()) {
            JSONObject eachPolicyData = new JSONObject();
            JSONObject policy = new JSONObject();
            Row r = (Row)policyiterator.next();
            if (!configuredAppName.equalsIgnoreCase("ad") || !configuredDomainName.equalsIgnoreCase((String)r.get("DOMAIN_NAME"))) {
               count++;
               if (startIndex == -1 || count >= startIndex && eachPolicyCount < pageSize) {
                  policy.put("POLICY_ID", r.get("POLICY_ID"));
                  policy.put("POLICY_NAME", r.get("POLICY_NAME"));
                  policy.put("DOMAIN_NAME", r.get("DOMAIN_NAME"));
                  policy.put("IS_SELECTED", selectAll);
                  eachPolicyData.put("type", ResourceType.IDM_APP_POLICY_DETAILS.getResType());
                  eachPolicyData.put("id", r.get("POLICY_ID"));
                  eachPolicyData.put("attributes", policy);
                  data.put(eachPolicyData);
                  eachPolicyCount++;
               }
            }
         }

         if (configuredAppName.equalsIgnoreCase("ad") && pageSize > 0) {
            meta = new JSONObject();
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, count);
         }

         responseData = JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var33) {
         logger.log(Level.SEVERE, " :: Exception in the getUnassignedPolicies :: " + var33.getMessage());
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return responseData;
   }

   public static boolean assignPolicies(Long configId, JSONArray selPolicies) throws Exception {
      try {
         String[] selPoliciesArray = JSONUtil.getStringArray(selPolicies);
         selPoliciesArray = PolicyHandler.removeUnAuthorizedPolicies(selPoliciesArray);
         if (selPoliciesArray != null && selPoliciesArray.length != 0) {
            List policiesForPermission = new ArrayList();
            DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            for (int i = 0; i < selPoliciesArray.length; i++) {
               Row r = new Row("SSPPSPolicies");
               r.set("APP_CONFIG_ID", configId);
               Long policyId = Long.valueOf(selPoliciesArray[i]);
               r.set("POLICY_ID", policyId);
               dataobject.addRow(r);
               policiesForPermission.add(policyId);
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataobject);
            PrivilegeAuthorizer.Handler.setIAMAccess();
            return true;
         } else {
            throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
         }
      } catch (Exception var8) {
         if (var8.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var8;
         } else {
            logger.log(Level.SEVERE, "::Exception in the assignPolicies::" + var8.getMessage());
            return false;
         }
      }
   }

   public static boolean unassignPolicies(Long configId, JSONArray selPolicies) throws Exception {
      try {
         String[] selPoliciesArray = JSONUtil.getStringArray(selPolicies);
         selPoliciesArray = PolicyHandler.removeUnAuthorizedPolicies(selPoliciesArray);
         if (selPoliciesArray != null && selPoliciesArray.length != 0 && selPoliciesArray.length != getAssignedPoliciesCount(configId)) {
            Criteria delCrit = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configId, 0, false);
            delCrit = delCrit.and(new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), selPoliciesArray, 8, false));
            CommonUtil.getPersistence(new boolean[0]).delete(delCrit);
            PrivilegeAuthorizer.Handler.setIAMAccess();
            return true;
         } else {
            throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
         }
      } catch (Exception var4) {
         if (var4.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var4;
         } else {
            logger.log(Level.SEVERE, "::Exception in the unassignPolicies::" + var4.getMessage());
            return false;
         }
      }
   }

   public static int getAssignedPoliciesCount(Long configId) {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         Join policyDataJoin = new Join("SSPPSPolicies", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1);
         sq.addJoin(policyDataJoin);
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "*"));
         Criteria c = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         c = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configId, 0);
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            c = c.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         sq.setCriteria(c);
         return DBUtil.getUnmodifiedQueryCount(sq);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, " :: Exception in the getAssignedPoliciesCount :: " + var7.getMessage());
         return 0;
      }
   }

   public static Criteria getAppConfigListCritForEntityMapping() {
      Criteria policyCriteria = null;
      Criteria groupCriteria = null;
      Credential cred = AuthUtil.getUserCredential();
      Long loggedOnLoginId = cred.getLoginId();
      if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
         String domainName = DomainHandler.getDomainName(loggedOnLoginId);
         ArrayList policyIds = PolicyHandler.getAllPolicyIdsForDomain(domainName);
         SelectQuery mappedPoliciesQuery = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         mappedPoliciesQuery.addSelectColumn(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"));
         mappedPoliciesQuery.setCriteria(new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyIds.toArray(new Long[policyIds.size()]), 8));
         DerivedColumn mappedPoliciesColumn = new DerivedColumn("IDMFAppConfig", mappedPoliciesQuery);
         mappedPoliciesColumn.setDataType("BIGINT");
         SelectQuery mappedGroupsQuery = new SelectQueryImpl(Table.getTable("SSPGroupsAppAssignment"));
         mappedGroupsQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"));
         mappedGroupsQuery.setCriteria(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0, false));
         DerivedColumn mappedGroupsColumn = new DerivedColumn("IDMFAppConfig", mappedGroupsQuery);
         mappedGroupsColumn.setDataType("BIGINT");
         policyCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), mappedPoliciesColumn, 8);
         groupCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), mappedGroupsColumn, 8);
         return policyCriteria.or(groupCriteria);
      } else {
         return null;
      }
   }

   public static boolean isDeleteAppConfig(Long configId) {
      Credential cred = AuthUtil.getUserCredential();
      Long loggedOnLoginId = cred.getLoginId();

      try {
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            ArrayList policyIds = PolicyHandler.getAllPolicyIdsForDomain(domainName);
            Criteria crit = new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyIds.toArray(new Long[policyIds.size()]), 9);
            crit = crit.and(new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configId, 0));
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPPSPolicies", crit);
            if (!dataObject.isEmpty()) {
               Criteria delCrit = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configId, 0, false);
               delCrit = delCrit.and(new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyIds.toArray(new Long[policyIds.size()]), 8, false));
               CommonUtil.getPersistence(new boolean[0]).delete(delCrit);
               return false;
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " :: Exception in the isDeleteAppConfig :: " + var8.getMessage());
      }

      return true;
   }

   public static int getAssignedGroupsCount(Long appConfigId) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("SSPGroupsAppAssignment"));
         selectQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "*"));
         Criteria criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0);
         Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0));
         }

         selectQuery.setCriteria(criteria);
         return DBUtil.getUnmodifiedQueryCount(selectQuery);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, " :: Exception in the getAssignedGroupsCount :: " + var5.getMessage());
         return 0;
      }
   }

   public static JSONObject getAssignedUnAssignedGroups(Long appConfigId, JSONObject requestData, boolean isDataForAssignedEntity) throws Exception {
      JSONObject responseData = new JSONObject();
      JSONArray data = new JSONArray();
      JSONObject meta = new JSONObject();

      try {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         HttpSession session = request.getSession();
         new JSONObject();
         persistTempSelectedGroups(session, requestData.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS"), requestData.optJSONArray("SELECT_ALL_DOMAINS"));
         if (requestData.optBoolean("PERSIST_DATA")) {
            session.setAttribute("PERSISTED_GROUP_ENTITIES", new JSONObject(session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES").toString()));
            session.removeAttribute("TEMP_PERSISTED_GROUP_ENTITIES");
            return JSONAPIUtil.getResourceObject(data, meta);
         }

         if (requestData.optBoolean("CLEAR_TEMP_DATA")) {
            session.removeAttribute("TEMP_PERSISTED_GROUP_ENTITIES");
            return JSONAPIUtil.getResourceObject(data, meta);
         }

         if (requestData.optBoolean("CLEAR_ALL_DATA")) {
            clearPersistedSelectedGroups(session);
            return JSONAPIUtil.getResourceObject(data, meta);
         }

         JSONObject persistedGroupEntities = session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
            ? (JSONObject)session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
            : (
               session.getAttribute("PERSISTED_GROUP_ENTITIES") != null
                  ? new JSONObject(session.getAttribute("PERSISTED_GROUP_ENTITIES").toString())
                  : new JSONObject()
            );
         Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
         String domainName = requestData.optString("SELECTED_DOMAIN", DomainHandler.getDefaultDomain(loggedOnLoginId));
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
         }

         int pageNumber = requestData.optInt("PAGE_NUMBER", 1);
         int pageSize = requestData.optInt("PAGE_SIZE", 25);
         JSONObject searchCriteriaObj = requestData.optJSONObject("SEARCH_CRITERIA");
         String domainGroupsTable = DomainUtil.getDomainGroupTableName(domainName);
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable(domainGroupsTable));
         selectQuery.addSelectColumn(Column.getColumn(domainGroupsTable, "OBJECT_GUID", "GROUP_GUID"));
         selectQuery.addSelectColumn(Column.getColumn(domainGroupsTable, "DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn(domainGroupsTable, "GROUP_TYPE"));
         selectQuery.addSelectColumn(Column.getColumn(domainGroupsTable, "OU_NAME"));
         selectQuery.addSelectColumn(Column.getColumn(domainGroupsTable, "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn(domainGroupsTable, "DISPLAY_NAME"), true));
         Criteria searchCriteria = null;
         if (searchCriteriaObj != null && searchCriteriaObj.length() != 0) {
            String[] searchColumns = new String[]{"DISPLAY_NAME", "GROUP_TYPE", "OU_NAME"};

            for (String column : searchColumns) {
               String searchData = searchCriteriaObj.optString(column, "");
               if (searchCriteriaObj.has(column) && !searchData.equalsIgnoreCase("")) {
                  Criteria criteria = null;
                  if (column.equalsIgnoreCase("GROUP_TYPE")) {
                     if (!searchData.equalsIgnoreCase("-")) {
                        criteria = new Criteria(
                           Column.getColumn(domainGroupsTable, column), new String[]{"1", "2", "4", "8", "16", "32"}, !searchData.equals("0") ? 9 : 8
                        );
                     }
                  } else {
                     criteria = new Criteria(Column.getColumn(domainGroupsTable, column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  }

                  searchCriteria = searchCriteria != null ? searchCriteria.and(criteria) : criteria;
               }
            }
         }

         Criteria criteria = null;
         if (isDataForAssignedEntity) {
            criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0);
            selectQuery.addJoin(
               new Join(new Table(domainGroupsTable), new Table("SSPGroupsAppAssignment"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2)
            );
         } else {
            selectQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"));
            Criteria unAssignedGroupsCriteria = new Criteria(
               Column.getColumn(domainGroupsTable, "OBJECT_GUID"), Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), 0
            );
            unAssignedGroupsCriteria = unAssignedGroupsCriteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0));
            selectQuery.addJoin(new Join(new Table(domainGroupsTable), new Table("SSPGroupsAppAssignment"), unAssignedGroupsCriteria, 1));
            criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), null, 0);
         }

         criteria = searchCriteria != null ? criteria.and(searchCriteria) : criteria;
         selectQuery.setCriteria(criteria);
         if (pageSize > 0) {
            Integer totalCount = DBUtil.getUnmodifiedQueryCount(selectQuery);
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
            Range range = DBUtil.constructRange(pageNumber, pageSize);
            selectQuery.setRange(range);
         }

         boolean isSelectedCheckNeeded = !persistedGroupEntities.isEmpty();
         boolean isSelected = false;
         long currentViewSelectedCount = 0L;
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         Iterator<?> groupIterator = dataobject.getRows(domainGroupsTable);

         while (groupIterator.hasNext()) {
            isSelected = false;
            Row row = (Row)groupIterator.next();
            String groupObjectGuid = (String)row.get("OBJECT_GUID");
            if (isSelectedCheckNeeded && isGroupSelected(groupObjectGuid, domainName, persistedGroupEntities)) {
               currentViewSelectedCount++;
               isSelected = true;
            }

            JSONObject group = new JSONObject();
            group.put("GROUP_ID", groupObjectGuid);
            group.put("DISPLAY_NAME", row.get("DISPLAY_NAME"));
            group.put("DOMAIN_NAME", row.get("DOMAIN_NAME"));
            group.put("OU_NAME", row.get("OU_NAME"));
            group.put(
               "GROUP_TYPE",
               (Integer.parseInt(row.get("GROUP_TYPE").toString()) & -2147483648) == Integer.MIN_VALUE
                  ? "adssp.common.text.security"
                  : "adssp.reports.adreport.status.distribution"
            );
            group.put("IS_SELECTED", isSelected);
            JSONObject eachGroupData = new JSONObject();
            eachGroupData.put("type", ResourceType.IDM_APP_GROUP_DETAILS.getResType());
            eachGroupData.put("id", row.get("OBJECT_GUID"));
            eachGroupData.put("attributes", group);
            data.put(eachGroupData);
         }

         getSelectedGroupsCount(session, persistedGroupEntities, meta, currentViewSelectedCount, domainName);
         responseData = JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var28) {
         if (var28.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var28;
         }

         logger.log(Level.SEVERE, "::Exception in the getAssignedUnAssignedGroups :: " + var28.getMessage());
      }

      return responseData;
   }

   public static ArrayList<String> getAssignedPolicyIds(Long appConfigId) {
      ArrayList<String> policyIds = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         query.addSelectColumn(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"));
         query.addSelectColumn(Column.getColumn("SSPPSPolicies", "POLICY_ID"));
         Criteria criteria = new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), appConfigId, 0);
         query.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator<Row> iterator = dataObject.getRows("SSPPSPolicies");

         while (iterator.hasNext()) {
            Row row = iterator.next();
            policyIds.add(row.get("POLICY_ID").toString());
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error occurred while getting policy id's from assignment table :: " + var7.getMessage(), (Throwable)var7);
      }

      return policyIds;
   }

   public static boolean assignGroups(Long configId, JSONObject requestData) throws Exception {
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSet = null;

      boolean session;
      try {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         HttpSession sessionx = request.getSession();
         persistTempSelectedGroups(sessionx, requestData.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS"), requestData.optJSONArray("SELECT_ALL_DOMAINS"));
         JSONObject persistedGroupEntities = sessionx.getAttribute("PERSISTED_GROUP_ENTITIES") != null
            ? (JSONObject)sessionx.getAttribute("PERSISTED_GROUP_ENTITIES")
            : (
               sessionx.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
                  ? (JSONObject)sessionx.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
                  : new JSONObject()
            );
         JSONArray selectAllDomains = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray());
         JSONObject selectedEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         JSONObject deSelectedEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         if (!PrivilegeAuthorizer.isAuthorizedDomains(selectAllDomains)) {
            throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
         }

         if (selectedEntityIds.names() != null && !PrivilegeAuthorizer.isAuthorizedDomains(selectedEntityIds.names())) {
            throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
         }

         StringBuffer sqlQuery = new StringBuffer();

         for (int index = 0; index < selectAllDomains.length(); index++) {
            if (sqlQuery.length() > 0) {
               sqlQuery.append(" UNION ALL ");
            }

            String domainName = selectAllDomains.getString(index);
            String domainGroupsTable = DomainUtil.getDomainGroupTableName(domainName);
            sqlQuery.append("SELECT DISPLAY_NAME, ")
               .append(domainGroupsTable)
               .append(".OBJECT_GUID, ")
               .append(domainGroupsTable)
               .append(".DOMAIN_NAME, ")
               .append("SSPGroupsAppAssignment.OBJECT_GUID, SSPGroupsAppAssignment.APP_CONFIG_ID FROM ")
               .append(domainGroupsTable);
            sqlQuery.append(" LEFT JOIN SSPGroupsAppAssignment ON ")
               .append(domainGroupsTable)
               .append(".OBJECT_GUID = SSPGroupsAppAssignment.OBJECT_GUID AND SSPGroupsAppAssignment.APP_CONFIG_ID = ")
               .append(configId)
               .append(" WHERE SSPGroupsAppAssignment.OBJECT_GUID IS NULL");
            if (deSelectedEntityIds.has(domainName) && deSelectedEntityIds.getJSONArray(domainName).length() > 0) {
               sqlQuery.append(" AND ")
                  .append(domainGroupsTable)
                  .append(".OBJECT_GUID NOT IN (")
                  .append(getNotInFilterQuery(deSelectedEntityIds.getJSONArray(domainName)))
                  .append(")");
            }
         }

         if (sqlQuery.length() > 0) {
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            statement = connection.createStatement();
            resultSet = QueryUtil.executeQuery("Getting value from tables", statement, sqlQuery.toString(), false);
            DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            while (resultSet.next()) {
               Row row = new Row("SSPGroupsAppAssignment");
               row.set("APP_CONFIG_ID", configId);
               row.set("OBJECT_GUID", resultSet.getString("OBJECT_GUID"));
               row.set("DOMAIN_NAME", resultSet.getString("DOMAIN_NAME"));
               dataobject.addRow(row);
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataobject);
         }

         JSONArray selectedDomains = selectedEntityIds.names();
         if (selectedDomains != null && selectedDomains.length() > 0) {
            DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            for (int index = 0; index < selectedDomains.length(); index++) {
               String domainName = selectedDomains.getString(index);
               JSONArray selectedGroupsIds = selectedEntityIds.getJSONArray(domainName);

               for (int i = 0; i < selectedGroupsIds.length(); i++) {
                  Row row = new Row("SSPGroupsAppAssignment");
                  row.set("APP_CONFIG_ID", configId);
                  row.set("OBJECT_GUID", selectedGroupsIds.getString(i));
                  row.set("DOMAIN_NAME", domainName);
                  dataobject.addRow(row);
               }
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataobject);
         }

         clearPersistedSelectedGroups(sessionx);
         return true;
      } catch (Exception var22) {
         if (var22.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var22;
         }

         logger.log(Level.SEVERE, "::Exception in the assignGroups::" + var22.getMessage());
         session = false;
      } finally {
         DBUtil.safeClose(resultSet, null, statement, null, connection);
      }

      return session;
   }

   public static boolean unAssignGroups(Long appConfigId, JSONObject requestData) throws Exception {
      try {
         JSONArray selectedGroups = requestData.optJSONArray("SELECTED_ENTITY_IDS", new JSONArray());
         if (selectedGroups.isEmpty()) {
            HttpServletRequest request = SecurityUtil.getCurrentRequest();
            HttpSession session = request.getSession();
            persistTempSelectedGroups(session, requestData.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS"), requestData.optJSONArray("SELECT_ALL_DOMAINS"));
            JSONObject persistedGroupEntities = session.getAttribute("PERSISTED_GROUP_ENTITIES") != null
               ? (JSONObject)session.getAttribute("PERSISTED_GROUP_ENTITIES")
               : (
                  session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
                     ? (JSONObject)session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
                     : new JSONObject()
               );
            JSONArray selectAllDomains = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray());
            JSONObject selectedEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            JSONObject deSelectedEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            if (!PrivilegeAuthorizer.isAuthorizedDomains(selectAllDomains)) {
               throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
            }

            if (selectedEntityIds.names() != null && !PrivilegeAuthorizer.isAuthorizedDomains(selectedEntityIds.names())) {
               throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
            }

            for (int index = 0; index < selectAllDomains.length(); index++) {
               String domainName = selectAllDomains.getString(index);
               Criteria deleteCriteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0);
               deleteCriteria = deleteCriteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0));
               if (deSelectedEntityIds.has(domainName) && deSelectedEntityIds.optJSONArray(domainName, new JSONArray()).length() > 0) {
                  deleteCriteria = deleteCriteria.and(
                     new Criteria(
                        Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), JSONUtil.getStringArray(deSelectedEntityIds.getJSONArray(domainName)), 9
                     )
                  );
               }

               CommonUtil.getPersistence(new boolean[0]).delete(deleteCriteria);
            }

            JSONArray selectedDomains = selectedEntityIds.names();
            if (selectedDomains != null && selectedDomains.length() > 0) {
               for (int index = 0; index < selectedDomains.length(); index++) {
                  String domainName = selectedDomains.getString(index);
                  Criteria deleteCriteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0);
                  deleteCriteria = deleteCriteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0));
                  if (selectedEntityIds.has(domainName) && selectedEntityIds.optJSONArray(domainName, new JSONArray()).length() > 0) {
                     deleteCriteria = deleteCriteria.and(
                        new Criteria(
                           Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), JSONUtil.getStringArray(selectedEntityIds.getJSONArray(domainName)), 8
                        )
                     );
                     CommonUtil.getPersistence(new boolean[0]).delete(deleteCriteria);
                  }
               }
            }

            clearPersistedSelectedGroups(session);
         } else {
            selectedGroups = removeUnAuthorizedGroups(selectedGroups);
            if (selectedGroups == null || selectedGroups.length() == 0) {
               throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
            }

            Criteria deleteCriteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0);
            deleteCriteria = deleteCriteria.and(
               new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), requestData.optString("DOMAIN_NAME"), 0)
            );
            deleteCriteria = deleteCriteria.and(
               new Criteria(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), JSONUtil.getStringArray(selectedGroups), 8)
            );
            CommonUtil.getPersistence(new boolean[0]).delete(deleteCriteria);
         }

         return true;
      } catch (Exception var13) {
         if (var13.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var13;
         } else {
            logger.log(Level.SEVERE, "::Exception in the unAssignGroups::" + var13.getMessage());
            return false;
         }
      }
   }

   public static JSONArray removeUnAuthorizedGroups(JSONArray selectedGroupsArray) {
      JSONArray authorizedGroups = new JSONArray();

      try {
         Credential credential = AuthUtil.getUserCredential();
         if (ADSSPRoleHandler.isADSSPUser(credential.getLoginId())) {
            return selectedGroupsArray;
         }

         if (!ADSSPRoleHandler.isAdminUser(credential.getLoginId())) {
            return null;
         }

         String domainGroupsTable = DomainUtil.getDomainGroupTableName(credential.getDomainName());
         SelectQuery query = new SelectQueryImpl(Table.getTable(domainGroupsTable));
         query.addSelectColumn(Column.getColumn(domainGroupsTable, "OBJECT_GUID"));
         query.setCriteria(new Criteria(Column.getColumn(domainGroupsTable, "OBJECT_GUID"), JSONUtil.getStringArray(selectedGroupsArray), 8));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator<Row> iterator = dataObject.getRows(domainGroupsTable);

         while (iterator.hasNext()) {
            Row row = iterator.next();
            authorizedGroups.put((String)row.get("OBJECT_GUID"));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " :: Exception in the removeUnAuthorizedGroups :: " + var8.getMessage());
      }

      return authorizedGroups;
   }

   public static String getNotInFilterQuery(JSONArray filterValues) {
      StringBuffer filterQuery = new StringBuffer();

      for (int index = 0; index < filterValues.length(); index++) {
         filterQuery.append("'").append(filterValues.get(index)).append("'");
         if (index < filterValues.length() - 1) {
            filterQuery.append(",");
         }
      }

      return filterQuery.toString();
   }

   public static void persistTempSelectedGroups(HttpSession session, JSONObject selectedEntityIds, JSONArray currentSelectAllDomains) {
      try {
         if (selectedEntityIds != null && !selectedEntityIds.isEmpty()) {
            String selectedDomain = selectedEntityIds.optString("DOMAIN_NAME");
            List currentSelectedGroups = selectedEntityIds.optJSONArray("SELECTED_ENTITY_IDS").toList();
            List currentDeSelectedGroups = selectedEntityIds.optJSONArray("DESELECTED_ENTITY_IDS").toList();
            JSONObject persistedGroupEntities = session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
               ? (JSONObject)session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
               : (
                  session.getAttribute("PERSISTED_GROUP_ENTITIES") != null
                     ? new JSONObject(session.getAttribute("PERSISTED_GROUP_ENTITIES").toString())
                     : new JSONObject()
               );
            JSONObject selectedDomainEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            JSONObject deSelectedDomainEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            currentSelectAllDomains = currentSelectAllDomains == null
               ? persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray())
               : currentSelectAllDomains;
            if (currentSelectAllDomains.toList().contains(selectedDomain)) {
               if (selectedDomainEntityIds.has(selectedDomain)) {
                  selectedDomainEntityIds.remove(selectedDomain);
               }

               if (deSelectedDomainEntityIds.has(selectedDomain)) {
                  List persistedDeSelectedGroups = deSelectedDomainEntityIds.getJSONArray(selectedDomain).toList();
                  persistedDeSelectedGroups.removeAll(currentSelectedGroups);
                  persistedDeSelectedGroups.addAll(currentDeSelectedGroups);
                  Set tempPersistedDeSelectedGroups = new HashSet(persistedDeSelectedGroups);
                  List var13 = new ArrayList(tempPersistedDeSelectedGroups);
                  deSelectedDomainEntityIds.put(selectedDomain, var13);
               } else if (currentDeSelectedGroups.size() > 0) {
                  deSelectedDomainEntityIds.put(selectedDomain, currentDeSelectedGroups);
               }
            } else {
               if (deSelectedDomainEntityIds.has(selectedDomain)) {
                  deSelectedDomainEntityIds.remove(selectedDomain);
               }

               if (selectedDomainEntityIds.has(selectedDomain)) {
                  List persistedSelectedGroups = selectedDomainEntityIds.getJSONArray(selectedDomain).toList();
                  persistedSelectedGroups.removeAll(currentDeSelectedGroups);
                  persistedSelectedGroups.addAll(currentSelectedGroups);
                  Set tempPersistedSelectedGroups = new HashSet(persistedSelectedGroups);
                  List var15 = new ArrayList(tempPersistedSelectedGroups);
                  selectedDomainEntityIds.put(selectedDomain, var15);
               } else if (currentSelectedGroups.size() > 0) {
                  selectedDomainEntityIds.put(selectedDomain, currentSelectedGroups);
               }
            }

            persistedGroupEntities.put("SELECTED_DOMAIN_ENTITY_IDS", selectedDomainEntityIds);
            persistedGroupEntities.put("DESELECTED_DOMAIN_ENTITY_IDS", deSelectedDomainEntityIds);
            persistedGroupEntities.put("SELECT_ALL_DOMAINS", currentSelectAllDomains);
            session.setAttribute("TEMP_PERSISTED_GROUP_ENTITIES", persistedGroupEntities);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, " :: Exception in the persistSelectedGroups :: " + var11.getMessage());
      }
   }

   public static void persistTempDeSelectedGroups(HttpSession session, JSONObject deSelectedEntityIds) {
      try {
         if (deSelectedEntityIds != null && !deSelectedEntityIds.isEmpty()) {
            JSONObject persistedGroupEntities = session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
               ? (JSONObject)session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
               : (
                  session.getAttribute("PERSISTED_GROUP_ENTITIES") != null
                     ? new JSONObject(session.getAttribute("PERSISTED_GROUP_ENTITIES").toString())
                     : new JSONObject()
               );
            JSONObject tempDeselectedGroups = persistedGroupEntities.optJSONObject("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS", new JSONObject());

            for (String domainName : deSelectedEntityIds.keySet()) {
               List currentDeSelectedGroups = deSelectedEntityIds.optJSONObject(domainName).optJSONArray("DESELECTED_ENTITY_IDS", new JSONArray()).toList();
               if (tempDeselectedGroups.has(domainName)) {
                  List currentSelectedGroups = deSelectedEntityIds.optJSONObject(domainName).optJSONArray("SELECTED_ENTITY_IDS", new JSONArray()).toList();
                  List persistedTempDeSelectedGroups = tempDeselectedGroups.getJSONArray(domainName).toList();
                  persistedTempDeSelectedGroups.removeAll(currentSelectedGroups);
                  persistedTempDeSelectedGroups.addAll(currentDeSelectedGroups);
                  List var10 = new ArrayList(new HashSet(persistedTempDeSelectedGroups));
                  tempDeselectedGroups.put(domainName, var10);
               } else {
                  tempDeselectedGroups.put(domainName, currentDeSelectedGroups);
               }
            }

            persistedGroupEntities.put("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS", tempDeselectedGroups);
            session.setAttribute("TEMP_PERSISTED_GROUP_ENTITIES", persistedGroupEntities);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, " :: Exception in the persistTempDeSelectedGroups :: " + var9.getMessage());
      }
   }

   public static void persistDeSelectedGroups(HttpSession session, JSONObject persistedGroupEntities) {
      try {
         JSONObject selectedDomainEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         JSONObject deSelectedDomainEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         List selectAllDomains = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray()).toList();
         JSONObject tempDeselectedGroups = persistedGroupEntities.optJSONObject("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS", new JSONObject());

         for (String domainName : tempDeselectedGroups.keySet()) {
            List currentDeSelectedGroups = tempDeselectedGroups.optJSONArray(domainName, new JSONArray()).toList();
            if (selectAllDomains.contains(domainName)) {
               if (deSelectedDomainEntityIds.has(domainName)) {
                  List persistedDeSelectedGroups = deSelectedDomainEntityIds.getJSONArray(domainName).toList();
                  persistedDeSelectedGroups.addAll(currentDeSelectedGroups);
                  deSelectedDomainEntityIds.put(domainName, persistedDeSelectedGroups);
               } else if (currentDeSelectedGroups.size() > 0) {
                  deSelectedDomainEntityIds.put(domainName, currentDeSelectedGroups);
               }
            } else {
               List persistedSelectedGroups = selectedDomainEntityIds.getJSONArray(domainName).toList();
               persistedSelectedGroups.removeAll(currentDeSelectedGroups);
               selectedDomainEntityIds.put(domainName, persistedSelectedGroups);
            }
         }

         persistedGroupEntities.put("SELECTED_DOMAIN_ENTITY_IDS", selectedDomainEntityIds);
         persistedGroupEntities.put("DESELECTED_DOMAIN_ENTITY_IDS", deSelectedDomainEntityIds);
         persistedGroupEntities.put("SELECT_ALL_DOMAINS", selectAllDomains);
         persistedGroupEntities.remove("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS");
         session.setAttribute("TEMP_PERSISTED_GROUP_ENTITIES", persistedGroupEntities);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, " :: Exception in the persistDeSelectedGroups :: " + var10.getMessage());
      }
   }

   public static boolean isGroupSelected(String groupObjectGuid, String domainName, JSONObject persistedGroupEntities) {
      try {
         List selectAllDomains = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray()).toList();
         JSONObject selectedDomainEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         JSONObject deSelectedDomainEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         if (selectAllDomains.contains(domainName)) {
            if (deSelectedDomainEntityIds.has(domainName) && deSelectedDomainEntityIds.getJSONArray(domainName).toList().contains(groupObjectGuid)) {
               return false;
            }

            return true;
         }

         if (selectedDomainEntityIds.has(domainName) && selectedDomainEntityIds.getJSONArray(domainName).toList().contains(groupObjectGuid)) {
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " :: Exception in the isGroupSelected :: " + var6.getMessage());
      }

      return false;
   }

   public static void getSelectedGroupsCount(
      HttpSession session, JSONObject persistedGroupEntities, JSONObject meta, Long currentViewSelectedCount, String currentDomainName
   ) {
      try {
         List selectAllDomains = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray()).toList();
         JSONObject selectedDomainEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         JSONObject deSelectedDomainEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
         JSONObject tempDeselectedGroups = persistedGroupEntities.optJSONObject("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS", new JSONObject());
         JSONObject domainsList = persistedGroupEntities.optJSONObject("DOMAINS_LIST", new JSONObject());
         if (currentDomainName != null) {
            domainsList.put(currentDomainName, meta.optInt("TOTAL"));
         }

         int selectedGroupsCount = 0;
         int tempDeselectedGroupsCount = 0;

         for (String domainName : domainsList.keySet()) {
            int selectedCount = 0;
            if (selectAllDomains.contains(domainName)) {
               int deSelectedCount = deSelectedDomainEntityIds.has(domainName) ? deSelectedDomainEntityIds.getJSONArray(domainName).length() : 0;
               selectedCount += domainsList.optInt(domainName) - deSelectedCount;
            } else {
               selectedCount = selectedDomainEntityIds.has(domainName) ? selectedDomainEntityIds.getJSONArray(domainName).length() : 0;
            }

            selectedGroupsCount += selectedCount;
            if (currentDomainName != null && domainName.equals(currentDomainName)) {
               meta.put("PERSISTED_CURRENT_DOMAIN_SELECTED_GROUPS_COUNT", selectedCount);
            }

            if (tempDeselectedGroups.has(domainName)) {
               tempDeselectedGroupsCount += tempDeselectedGroups.getJSONArray(domainName).length();
            }
         }

         meta.put("CURRENT_VIEW_SELECTED_COUNT", currentViewSelectedCount);
         if (currentDomainName != null) {
            meta.put("PERSISTED_GROUPS_COUNT", selectedGroupsCount);
            meta.put("SELECT_ALL_DOMAINS", selectAllDomains);
            persistedGroupEntities.put("DOMAINS_LIST", domainsList);
            session.setAttribute("TEMP_PERSISTED_GROUP_ENTITIES", persistedGroupEntities);
         } else {
            meta.put("PERSISTED_GROUPS_COUNT", selectedGroupsCount - tempDeselectedGroupsCount);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, " :: Exception in the getSelectedGroupsCount :: " + var16.getMessage());
      }
   }

   public static void clearPersistedSelectedGroups(HttpSession session) {
      session.removeAttribute("PERSISTED_GROUP_ENTITIES");
      session.removeAttribute("TEMP_PERSISTED_GROUP_ENTITIES");
   }
}
