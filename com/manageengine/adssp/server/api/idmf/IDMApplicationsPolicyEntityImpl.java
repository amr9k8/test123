package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.api.json.IDMResources.ResourceType;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMDefaultApplicationEntityImpl;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMApplicationsPolicyEntityImpl extends IDMDefaultApplicationEntityImpl {
   private static IDMApplicationsPolicyEntityImpl instance = null;
   private static Logger logger = Logger.getLogger(IDMApplicationsPolicyEntityImpl.class.getName());

   public static IDMApplicationsPolicyEntityImpl getInstance() {
      if (instance == null) {
         instance = new IDMApplicationsPolicyEntityImpl();
      }

      return instance;
   }

   public int getAssignedEntityCount(Long configId) {
      return IDMEntityMappingDataAPI.getAssignedPoliciesCount(configId);
   }

   public JSONObject getAssignedEntityDetails(Long configId, JSONObject requestdata) throws Exception {
      return IDMEntityMappingDataAPI.getAssignedPolicies(configId, requestdata);
   }

   public JSONObject getUnassignedEntityDetails(Long configId, JSONObject requestdata) throws Exception {
      return IDMEntityMappingDataAPI.getUnassignedPolicies(configId, requestdata);
   }

   public boolean assignEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.assignPolicies(configId, this.getPolicyIdsFromRequest(requestData, configId, true));
   }

   public boolean unassignEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.unassignPolicies(configId, this.getPolicyIdsFromRequest(requestData, configId, false));
   }

   public JSONObject getAllEntityDetails(JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.getUnassignedPolicies(0L, requestData);
   }

   public boolean deleteEntityDetail(Long configId) {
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
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return true;
   }

   public ArrayList getMappedAppConfigIds(Long loginId) {
      Long policyId = this.getPolicyId(new JSONObject().put("LOGIN_ID", loginId));
      ArrayList<Long> mappedAppConfigIds = new ArrayList<>();
      ArrayList tablesList = new ArrayList();
      tablesList.add("IDMFAppConfig");
      tablesList.add("SSPPSPolicies");
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, crit);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dataObject.isEmpty() && dataObject.containsTable("SSPPSPolicies")) {
            crit = new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyId, 0, false);
            Iterator it = dataObject.getRows("SSPPSPolicies", crit);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               mappedAppConfigIds.add((Long)r.get("APP_CONFIG_ID"));
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return mappedAppConfigIds;
   }

   public Boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      try {
         Long policyId = this.getPolicyId(userObject);
         Criteria criteria = new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyId, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), appConfigId, 0, false));
         DataObject assignedPolicies = CommonUtil.getPersistence(new boolean[0]).get("SSPPSPolicies", criteria);
         return !assignedPolicies.isEmpty();
      } catch (Exception var6) {
         var6.printStackTrace();
         return false;
      }
   }

   public JSONObject getSummaryViewData(JSONObject requestData) throws Exception {
      JSONObject responseData = new JSONObject();
      JSONArray data = new JSONArray();
      JSONObject meta = new JSONObject();

      try {
         int pageNumber = requestData.optInt("PAGE_NUMBER", 1);
         int pageSize = requestData.optInt("PAGE_SIZE", 25);
         boolean selectAll = requestData.optBoolean("SELECT_ALL_ENTITY");
         JSONObject searchCriteriaObj = requestData.optJSONObject("SEARCH_CRITERIA");
         Criteria policyDomainCriteria = null;
         Credential credential = AuthUtil.getUserCredential();
         Long loggedOnLoginId = credential.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            policyDomainCriteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
         }

         Criteria searchCriteria = null;
         if (searchCriteriaObj != null && searchCriteriaObj.length() != 0) {
            String[] searchColumns = new String[]{"ENTITY_NAME", "DOMAIN_NAME"};

            for (String column : searchColumns) {
               String searchData = searchCriteriaObj.optString(column, "");
               if (searchCriteriaObj.has(column) && !StringUtil.isEmpty(searchData)) {
                  column = column.equalsIgnoreCase("ENTITY_NAME") ? "POLICY_NAME" : column;
                  Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  searchCriteria = searchCriteria != null ? searchCriteria.and(criteria) : criteria;
               }
            }
         }

         Criteria criteria = PolicyHandler.getExcludedPoliciesCriteria();
         if (selectAll) {
            if (requestData.getJSONArray("DESELECTED_ENTITY_IDS").length() > 0) {
               criteria = criteria.and(
                  new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), requestData.getJSONArray("DESELECTED_ENTITY_IDS").toList().toArray(), 9)
               );
            }
         } else {
            criteria = criteria.and(
               new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), requestData.getJSONArray("SELECTED_ENTITY_IDS").toList().toArray(), 8)
            );
         }

         if (policyDomainCriteria != null) {
            criteria = criteria.and(policyDomainCriteria);
         }

         if (searchCriteria != null) {
            criteria = criteria.and(searchCriteria);
         }

         String selectedAppName = requestData.optString("APP_NAME");
         String selectedDomainName = requestData.optString("DOMAIN_NAME");
         if (!StringUtil.isEmpty(selectedAppName) && !StringUtil.isEmpty(selectedDomainName) && selectedAppName.equalsIgnoreCase("ad")) {
            criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), selectedDomainName, 1));
         }

         SelectQuery query = QueryConstructor.get("PolicyConfiguration", criteria);
         query.addSortColumn(new SortColumn(Column.getColumn("PolicyConfiguration", "POLICY_NAME"), true));
         if (pageSize > 0) {
            Integer totalCount = DBUtil.getUnmodifiedQueryCount(query);
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
            Range range = DBUtil.constructRange(pageNumber, pageSize);
            query.setRange(range);
         }

         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator<?> policyiterator = dataobject.getRows("PolicyConfiguration");

         while (policyiterator.hasNext()) {
            JSONObject eachPolicyData = new JSONObject();
            JSONObject policy = new JSONObject();
            Row row = (Row)policyiterator.next();
            policy.put("POLICY_ID", row.get("POLICY_ID"));
            policy.put("POLICY_NAME", row.get("POLICY_NAME"));
            policy.put("DOMAIN_NAME", row.get("DOMAIN_NAME"));
            policy.put("IS_SELECTED", selectAll);
            eachPolicyData.put("type", ResourceType.IDM_APP_POLICY_DETAILS.getResType());
            eachPolicyData.put("id", row.get("POLICY_ID"));
            eachPolicyData.put("attributes", policy);
            data.put(eachPolicyData);
         }

         responseData = JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var22) {
         logger.log(Level.SEVERE, " :: Exception in the getSummaryViewData :: " + var22.getMessage());
      }

      return responseData;
   }

   public JSONArray getPolicyIdsFromRequest(JSONObject requestData, Long appConfigId, boolean isAssign) {
      try {
         boolean selectAll = requestData.optBoolean("SELECT_ALL_ENTITY");
         if (!selectAll) {
            return requestData.getJSONArray("SELECTED_ENTITY_IDS");
         } else {
            Criteria criteria = PolicyHandler.getExcludedPoliciesCriteria();
            ArrayList<String> assignedGroupsIds = IDMEntityMappingDataAPI.getAssignedPolicyIds(appConfigId);
            JSONArray deSelectedIds = requestData.optJSONArray("DESELECTED_ENTITY_IDS", new JSONArray());
            if (!isAssign) {
               assignedGroupsIds.removeAll(deSelectedIds.toList());
               return new JSONArray(assignedGroupsIds);
            } else {
               deSelectedIds.putAll(new JSONArray(assignedGroupsIds));
               if (deSelectedIds.length() > 0) {
                  criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), deSelectedIds.toList().toArray(), 9));
               }

               String selectedAppName = requestData.optString("APP_NAME");
               String selectedDomainName = requestData.optString("DOMAIN_NAME");
               if (!StringUtil.isEmpty(selectedAppName) && !StringUtil.isEmpty(selectedDomainName) && selectedAppName.equalsIgnoreCase("ad")) {
                  criteria = criteria.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), selectedDomainName, 1));
               }

               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
               selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
               selectQuery.setCriteria(criteria);
               DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
               JSONArray selectedPolicies = new JSONArray();
               Iterator iterator = dataObject.getRows("PolicyConfiguration");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  selectedPolicies.put(row.get("POLICY_ID"));
               }

               return selectedPolicies;
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, " :: Exception in the getPolicyIdsFromRequest :: " + var15.getMessage());
         return new JSONArray();
      }
   }

   public Long getPolicyId(JSONObject userObject) {
      Long policyId = null;
      if (userObject.has("POLICY_ID")) {
         policyId = userObject.optLong("POLICY_ID");
      } else if (userObject.has("LOGIN_ID")) {
         policyId = PolicyHandler.getPolicyId(userObject.optLong("LOGIN_ID"));
      } else if (userObject.has("DOMAIN_NAME") && userObject.has("LOGIN_NAME")) {
         String domainName = userObject.optString("DOMAIN_NAME");
         String logonName = userObject.optString("LOGIN_NAME");
         JSONObject policyObject = PolicyHandler.checkPermission(domainName, logonName);
         policyId = policyObject.optLong("policyId");
      }

      return policyId;
   }
}
