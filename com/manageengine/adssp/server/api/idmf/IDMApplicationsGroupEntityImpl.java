package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.api.json.IDMResources.ResourceType;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMDefaultApplicationEntityImpl;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMApplicationsGroupEntityImpl extends IDMDefaultApplicationEntityImpl {
   private static Logger logger = Logger.getLogger(IDMApplicationsGroupEntityImpl.class.getName());
   private static IDMApplicationsGroupEntityImpl instance = null;

   public static IDMApplicationsGroupEntityImpl getInstance() {
      if (instance == null) {
         instance = new IDMApplicationsGroupEntityImpl();
      }

      return instance;
   }

   public int getAssignedEntityCount(Long appConfigId) {
      return IDMEntityMappingDataAPI.getAssignedGroupsCount(appConfigId);
   }

   public JSONObject getAssignedEntityDetails(Long appConfigId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.getAssignedUnAssignedGroups(appConfigId, requestData, true);
   }

   public JSONObject getUnassignedEntityDetails(Long appConfigId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.getAssignedUnAssignedGroups(appConfigId, requestData, false);
   }

   public boolean assignEntityDetails(Long appConfigId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.assignGroups(appConfigId, requestData);
   }

   public boolean unassignEntityDetails(Long configId, JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.unAssignGroups(configId, requestData);
   }

   public JSONObject getAllEntityDetails(JSONObject requestData) throws Exception {
      return IDMEntityMappingDataAPI.getAssignedUnAssignedGroups(0L, requestData, false);
   }

   public boolean deleteEntityDetail(Long configId) {
      Credential cred = AuthUtil.getUserCredential();
      Long loggedOnLoginId = cred.getLoginId();

      try {
         if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = cred.getDomainName();
            Criteria criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 1, false);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), configId, 0));
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPGroupsAppAssignment", criteria);
            if (!dataObject.isEmpty()) {
               Criteria deleteCriteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), configId, 0, false);
               deleteCriteria = deleteCriteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0, false));
               CommonUtil.getPersistence(new boolean[0]).delete(deleteCriteria);
               return false;
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in deleteEntityDetail :: " + var8.getMessage());
      }

      return true;
   }

   public ArrayList getMappedAppConfigIds(Long loginId) {
      ArrayList<Long> mappedAppConfigIds = new ArrayList<>();
      RelationalAPI relationalAPI = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Hashtable userData = ADSSPUserHandler.getUser(loginId);
         String loginName = (String)userData.get("NAME");
         String domainName = (String)userData.get("DOMAIN_NAME");
         new Hashtable();
         userData = ADMPADAuthenticator.isValidDomainUser(loginName, domainName);
         ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)userData.get("userGroups"), domainName);
         Table table = new Table("SSPGroupsAppAssignment");
         SelectQuery selectQuery = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), groupGUIDList.toArray(), 8);
         criteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "DOMAIN_NAME"), domainName, 0));
         Column configIdCol = Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID").distinct();
         configIdCol.setColumnAlias("CONFIG_ID");
         selectQuery.addSelectColumn(configIdCol);
         selectQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"));
         selectQuery.setCriteria(criteria);
         relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            mappedAppConfigIds.add(dataSet.getLong("CONFIG_ID"));
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in getMappedAppConfigIds :: " + var17.getMessage());
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return mappedAppConfigIds;
   }

   public Boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      try {
         Long loginId = userObject.optLong("LOGIN_ID");
         Hashtable userData = ADSSPUserHandler.getUser(loginId);
         String loginName = (String)userData.get("NAME");
         String domainName = (String)userData.get("DOMAIN_NAME");
         new Hashtable();
         userData = ADMPADAuthenticator.isValidDomainUser(loginName, domainName);
         ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)userData.get("userGroups"), domainName);
         Criteria criteria = new Criteria(Column.getColumn("SSPGroupsAppAssignment", "OBJECT_GUID"), groupGUIDList.toArray(), 8);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"), appConfigId, 0));
         DataObject assignedGroups = CommonUtil.getPersistence(new boolean[0]).get("SSPGroupsAppAssignment", criteria);
         return !assignedGroups.isEmpty();
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in isAppAssignedForEntity :: " + var10.getMessage());
         return false;
      }
   }

   public JSONObject getSummaryViewData(JSONObject requestData) throws Exception {
      JSONObject responseData = new JSONObject();
      JSONArray data = new JSONArray();
      JSONObject meta = new JSONObject();
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSet = null;

      JSONObject selectAllDomains;
      try {
         int pageNumber = requestData.optInt("PAGE_NUMBER", 1);
         int pageSize = requestData.optInt("PAGE_SIZE", 25);
         boolean isSearch = false;
         StringBuffer searchQuery = new StringBuffer();
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         HttpSession session = request.getSession();
         IDMEntityMappingDataAPI.persistTempSelectedGroups(
            session, requestData.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS"), requestData.optJSONArray("SELECT_ALL_DOMAINS")
         );
         IDMEntityMappingDataAPI.persistTempDeSelectedGroups(session, requestData.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS"));
         JSONObject persistedGroupEntities = session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES") != null
            ? (JSONObject)session.getAttribute("TEMP_PERSISTED_GROUP_ENTITIES")
            : (
               session.getAttribute("PERSISTED_GROUP_ENTITIES") != null
                  ? new JSONObject(session.getAttribute("PERSISTED_GROUP_ENTITIES").toString())
                  : new JSONObject()
            );
         if (requestData.optBoolean("PERSIST_DATA")) {
            IDMEntityMappingDataAPI.persistDeSelectedGroups(session, persistedGroupEntities);
            return JSONAPIUtil.getResourceObject(data, meta);
         }

         if (!requestData.optBoolean("CLEAR_TEMP_DATA")) {
            JSONArray selectAllDomainsx = persistedGroupEntities.optJSONArray("SELECT_ALL_DOMAINS", new JSONArray());
            JSONObject selectedEntityIds = persistedGroupEntities.optJSONObject("SELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            JSONObject deSelectedEntityIds = persistedGroupEntities.optJSONObject("DESELECTED_DOMAIN_ENTITY_IDS", new JSONObject());
            if (!PrivilegeAuthorizer.isAuthorizedDomains(selectAllDomainsx)) {
               throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
            }

            if (selectedEntityIds.names() != null && !PrivilegeAuthorizer.isAuthorizedDomains(selectedEntityIds.names())) {
               throw new Exception("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM");
            }

            JSONObject searchCriteriaObj = requestData.optJSONObject("SEARCH_CRITERIA");
            if (searchCriteriaObj != null && searchCriteriaObj.length() != 0) {
               String[] searchColumns = new String[]{"ENTITY_NAME", "DOMAIN_NAME"};
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
               String LIKE = dbServerName.equalsIgnoreCase("postgres") ? "ILIKE" : "LIKE";

               for (String column : searchColumns) {
                  String searchData = searchCriteriaObj.optString(column, "");
                  if (searchCriteriaObj.has(column) && !StringUtil.isEmpty(searchData)) {
                     isSearch = true;
                     column = column.equalsIgnoreCase("ENTITY_NAME") ? "DISPLAY_NAME" : column;
                     if (searchQuery.length() != 0) {
                        searchQuery.append("AND ");
                     }

                     searchQuery.append(column).append(" ").append(LIKE).append(" '%").append(QueryUtil.criteriaEscape(searchData)).append("%' ");
                  }
               }
            }

            StringBuffer sqlQuery = new StringBuffer();

            for (int index = 0; index < selectAllDomainsx.length(); index++) {
               if (sqlQuery.length() > 0) {
                  sqlQuery.append(" UNION ALL ");
               }

               String domainName = selectAllDomainsx.getString(index);
               String domainGroupsTable = DomainUtil.getDomainGroupTableName(domainName);
               sqlQuery.append("SELECT DISPLAY_NAME, OBJECT_GUID, DOMAIN_NAME FROM ").append(domainGroupsTable);
               if (deSelectedEntityIds.has(domainName) && deSelectedEntityIds.getJSONArray(domainName).length() > 0) {
                  sqlQuery.append(" WHERE OBJECT_GUID NOT IN (")
                     .append(IDMEntityMappingDataAPI.getNotInFilterQuery(deSelectedEntityIds.getJSONArray(domainName)))
                     .append(")");
                  if (isSearch) {
                     sqlQuery.append(" AND ").append(searchQuery);
                  }
               } else if (isSearch) {
                  sqlQuery.append(" WHERE ").append(searchQuery);
               }
            }

            JSONArray selectedDomains = selectedEntityIds.names();
            if (selectedDomains != null && selectedDomains.length() > 0) {
               for (int index = 0; index < selectedDomains.length(); index++) {
                  if (sqlQuery.length() > 0) {
                     sqlQuery.append(" UNION ALL ");
                  }

                  String domainName = selectedDomains.getString(index);
                  String domainGroupsTable = DomainUtil.getDomainGroupTableName(domainName);
                  sqlQuery.append("SELECT DISPLAY_NAME, OBJECT_GUID, DOMAIN_NAME FROM ").append(domainGroupsTable);
                  sqlQuery.append(" WHERE OBJECT_GUID IN (")
                     .append(IDMEntityMappingDataAPI.getNotInFilterQuery(selectedEntityIds.getJSONArray(domainName)))
                     .append(")");
                  if (isSearch) {
                     sqlQuery.append(" AND ").append(searchQuery);
                  }
               }
            }

            if (sqlQuery.length() > 0) {
               sqlQuery.append(" ORDER BY DISPLAY_NAME");
            }

            if (pageSize > 0) {
               StringBuffer countQuery = new StringBuffer().append("SELECT COUNT(*) FROM (").append(sqlQuery).append(") as countQuery");
               Integer totalCount = QueryUtil.getRowsCount(countQuery.toString());
               JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
               Integer startIndex = (pageNumber - 1) * pageSize;
               sqlQuery.append(" LIMIT ").append(pageSize).append(" offset ").append(startIndex);
            }

            JSONObject tempDeselectedGroups = persistedGroupEntities.optJSONObject("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS", new JSONObject());
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            statement = connection.createStatement();
            resultSet = QueryUtil.executeQuery("Getting value from tables", statement, sqlQuery.toString(), false);
            long currentViewSelectedCount = 0L;
            boolean isSelected = false;

            while (resultSet.next()) {
               isSelected = true;
               String groupObjectGuid = resultSet.getString("OBJECT_GUID");
               String groupDomainName = resultSet.getString("DOMAIN_NAME");
               if (tempDeselectedGroups.has(groupDomainName) && tempDeselectedGroups.optJSONArray(groupDomainName).toList().contains(groupObjectGuid)) {
                  isSelected = false;
               } else {
                  currentViewSelectedCount++;
               }

               JSONObject group = new JSONObject();
               group.put("GROUP_ID", groupObjectGuid);
               group.put("DISPLAY_NAME", resultSet.getString("DISPLAY_NAME"));
               group.put("DOMAIN_NAME", groupDomainName);
               group.put("IS_SELECTED", isSelected);
               JSONObject eachGroupData = new JSONObject();
               eachGroupData.put("type", ResourceType.IDM_APP_GROUP_DETAILS.getResType());
               eachGroupData.put("id", resultSet.getString("OBJECT_GUID"));
               eachGroupData.put("attributes", group);
               data.put(eachGroupData);
            }

            IDMEntityMappingDataAPI.getSelectedGroupsCount(session, persistedGroupEntities, meta, currentViewSelectedCount, null);
            responseData = JSONAPIUtil.getResourceObject(data, meta);
            return responseData;
         }

         persistedGroupEntities.remove("SUMMARY_VIEW_TEMP_DESELECTED_GROUPS");
         selectAllDomains = JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var35) {
         if (var35.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            throw var35;
         }

         logger.log(Level.SEVERE, "::Exception in the getSummaryViewData::" + var35.getMessage());
         return responseData;
      } finally {
         DBUtil.closeQuietly(connection, resultSet, statement);
      }

      return selectAllDomains;
   }
}
