package com.manageengine.idmf.fw.directory.azure;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.directory.IDMAbstractDirectoryImpl;
import com.manageengine.idmf.fw.directory.IDMCloudDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.reports.IDMReportsHandler;
import com.manageengine.idmf.fw.user.IDMUserHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMBaseAzureDirectoryImpl extends IDMAbstractDirectoryImpl implements IDMCloudDirectory {
   private static Logger logger = Logger.getLogger(IDMBaseAzureDirectoryImpl.class.getName());

   @Override
   public JSONObject preAdd(JSONObject data) {
      JSONObject resp = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("AZURE_AUTH_TOKEN_ID")) {
            JSONArray errorsArr = new JSONArray();

            try {
               IDMAzureHandler.verifyTenantID(attributes.getLong("AZURE_AUTH_TOKEN_ID"));
            } catch (BaseStatusCode var8) {
               BaseStatusCode idmStatusCode = var8;

               try {
                  errorsArr.put(JSONAPIUtil.getErrorObject(I18N.getInstance().getBundle().getString(idmStatusCode.getDisplayText())));
                  logger.log(Level.INFO, idmStatusCode.toString(), (Throwable)idmStatusCode);
               } catch (Exception var7) {
                  logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
               }
            }

            if (errorsArr.length() > 0) {
               resp = new JSONObject();
               resp.put("errors", errorsArr);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var9);
      }

      return resp;
   }

   @Override
   public String getDirectoryName(JSONObject data) {
      String directoryName = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("AZURE_AUTH_TOKEN_ID")) {
            DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(String.valueOf(attributes.getLong("AZURE_AUTH_TOKEN_ID")));
            if (dataObject.containsTable("IDMFDataStore")) {
               Row row = dataObject.getRow(
                  "IDMFDataStoreParams", new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "DIRECTORY_DISPLAY_NAME", 0)
               );
               directoryName = (String)row.get("PARAM_VALUE");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var6);
      }

      return directoryName;
   }

   @Override
   public boolean isDirectoryUser(String loginName) {
      try {
         Row loginRow = (Row)DBUtil.getRowFromTable("O365Users", "USER_PRINCIPAL_NAME", loginName);
         if (loginRow != null) {
            return true;
         }
      } catch (DataAccessException var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   @Override
   public JSONObject getDirectoryUser(String loginName, Long directoryId) {
      Criteria userCrit = new Criteria(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"), loginName, 0);
      if (directoryId != null) {
         userCrit = userCrit.and(new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), directoryId, 0));
      }

      try {
         DataObject loginDO = CommonUtil.getPersistence(new boolean[0]).get("O365Users", userCrit);
         if (!loginDO.isEmpty()) {
            Row loginRow = loginDO.getFirstRow("O365Users");
            if (loginRow != null) {
               JSONObject userObject = new JSONObject();
               userObject.put("LOGIN_NAME", loginName);
               userObject.put("DISPLAY_NAME", loginRow.get("DISPLAY_NAME"));
               userObject.put("FIRST_NAME", loginRow.get("FIRST_NAME"));
               userObject.put("LAST_NAME", loginRow.get("LAST_NAME"));
               return userObject;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   @Override
   public JSONObject getDirectoryUser(Long userId) {
      try {
         Row loginRow = (Row)DBUtil.getRowFromTable("O365Users", "UNIQUE_ID", userId);
         if (loginRow != null) {
            JSONObject userObject = new JSONObject();
            userObject.put("LOGIN_NAME", loginRow.get("USER_PRINCIPAL_NAME"));
            userObject.put("DISPLAY_NAME", loginRow.get("DISPLAY_NAME"));
            return userObject;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   @Override
   public JSONObject preUpdate(JSONObject data) {
      JSONObject resp = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("AZURE_AUTH_TOKEN_ID")) {
            JSONObject oldAttributes = data.getJSONObject("oldAttributes");
            DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(String.valueOf(attributes.getLong("AZURE_AUTH_TOKEN_ID")));
            if (dataObject.containsTable("IDMFDataStore")) {
               Row row = dataObject.getRow("IDMFDataStoreParams", new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "TENANT_ID", 0));
               if (!row.get("PARAM_VALUE").equals(oldAttributes.getString("TENANT_ID"))) {
                  resp = new JSONObject();
                  JSONArray errors = new JSONArray();
                  errors.put(JSONAPIUtil.getBaseErrorObject(BaseStatusCode.getBaseStatusCode(1100010).getDisplayText()));
                  resp.put("errors", errors);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return resp;
   }

   @Override
   public JSONObject getDirectoryParams(JSONObject data, JSONObject directoryDetails) {
      JSONObject directoryParams = new JSONObject();

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         JSONObject relationships = data.getJSONObject("relationships");
         JSONObject authTokenInfo = relationships.getJSONObject("azure-auth-token").getJSONObject("data");
         Long refreshToken = authTokenInfo.getLong("id");
         attributes.put("AZURE_AUTH_TOKEN_ID", refreshToken);
         attributes.put("DIRECTORY_PROVIDER", "AzureActiveDirectory");
         attributes.remove("BASE_DOMAIN_NAME");
         JSONObject dataStoreParams = IDMDirectoryHandler.getDataStoreParams(attributes.getLong("AZURE_AUTH_TOKEN_ID"), "TENANT_ID");
         directoryParams.put("TENANT_ID", dataStoreParams.optString("TENANT_ID", "").trim());
         directoryParams.put("BASE_DOMAIN_NAME", dataStoreParams.optString("TENANT_ID", "").trim());
         Iterator<String> it = attributes.keys();

         while (it.hasNext()) {
            String key = it.next();
            directoryParams.put(key, attributes.get(key));
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var11);
      }

      return directoryParams;
   }

   @Override
   public void postAdd(JSONObject data) {
      super.postAdd(data);
   }

   @Override
   public void postUpdate(JSONObject data) {
      super.postUpdate(data);
   }

   @Override
   public void setAdditionalAttributes(Long directoryID, JSONObject attributes, JSONObject relationship, JSONArray included) {
      String TYPE = IDMResources.ResourceType.AZURE_DOMAIN.getResType();
      JSONArray domainDetails = new JSONArray();

      try {
         attributes.put(
            "NO_OF_DOMAINS", (int)DBUtilHandler.getTotalCount("O365Domains", new Criteria(Column.getColumn("O365Domains", "DIRECTORY_ID"), directoryID, 0))
         );
         attributes.put(
            "SYNCHED_OBJECTS", (int)DBUtilHandler.getTotalCount("O365Users", new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), directoryID, 0))
         );
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("O365Domains", new Criteria(Column.getColumn("O365Domains", "DIRECTORY_ID"), directoryID, 0));
         if (!dataObject.isEmpty() && dataObject.containsTable("O365Domains")) {
            Iterator<Row> it = dataObject.getRows("O365Domains");

            while (it.hasNext()) {
               Row domainRow = it.next();
               JSONObject domainRowAttr = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(domainRow);
               JSONObject domainAttributes = new JSONObject();
               domainAttributes.put("DOMAIN_NAME", domainRowAttr.getString("DOMAIN_NAME"));
               domainAttributes.put("DOMAIN_STATUS", domainRowAttr.getString("STATUS"));
               domainAttributes.put("AUTHENTICATION", domainRowAttr.getString("AUTHENTICATION"));
               JSONObject domainDetail = new JSONObject();
               domainDetail.put("id", domainRowAttr.getLong("UNIQUE_ID"));
               domainDetail.put("type", TYPE);
               domainDetail.put("attributes", domainAttributes);
               included.put(domainDetail);
               domainDetails.put(domainDetail);
            }

            relationship.put("azure-domains", JSONAPIUtil.getResourceObject(domainDetails));
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
      }
   }

   @Override
   public JSONObject unassignLicense(Long directoryID, JSONArray unassignLicenseFilter) {
      JSONObject resp = new JSONObject();
      JSONArray errors = new JSONArray();

      try {
         int range = 1000;
         int index = 1;
         int doSize = -1;
         String resourceName = IDMResources.ResourceType.AZURE_USERS.getResType();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         JSONObject requestParams = new JSONObject();
         requestParams.put("filter", unassignLicenseFilter);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));

         do {
            SelectQuery usersQuery = IDMReportsHandler.generateResourceQuery(requestParams);
            Criteria cri = usersQuery.getCriteria();
            Criteria usersCriteria = IDMAzureHandler.getActiveUsersCriteria(directoryID);
            usersCriteria = cri == null ? usersCriteria : cri.and(usersCriteria);
            usersQuery.addSelectColumn(Column.getColumn("O365Users", "*"));
            usersQuery.setCriteria(usersCriteria);
            usersQuery.setRange(new Range(index, range));
            usersQuery.addSortColumn(new SortColumn(Column.getColumn("O365Users", "UNIQUE_ID"), true));
            logger.log(Level.INFO, "range of the users selected :: " + usersQuery.getRange());
            DataObject userDataObject = persistence.get(usersQuery);
            if (!userDataObject.isEmpty()) {
               Iterator userItr = userDataObject.getRows("O365Users");

               while (userItr.hasNext()) {
                  Row userRow = (Row)userItr.next();
                  JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("USER_PRINCIPAL_NAME"));
                  if (deletedUserDetails.has("ERROR")) {
                     errors.put(JSONAPIUtil.getErrorObject(deletedUserDetails.getString("DISPLAY_NAME"), deletedUserDetails.getString("ERROR")));
                  }
               }

               if (errors.length() > 0) {
                  errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
                  resp.put("errors", errors);
               }
            }

            index += range;
            doSize = userDataObject.size("O365Users");
            logger.log(Level.INFO, "number of the users selected :: " + doSize);
         } while (doSize >= range);
      } catch (Exception var19) {
         logger.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
      }

      return resp;
   }

   @Override
   public JSONObject unassignLicenseToDirectoryUsers(Long directoryID, JSONArray userIDs) {
      JSONObject resp = new JSONObject();
      JSONArray errors = new JSONArray();

      try {
         Long[] users = new Long[userIDs.length()];

         for (int i = 0; i < userIDs.length(); i++) {
            users[i] = Long.parseLong(userIDs.getString(i));
         }

         ADSResourceBundle rb = I18N.getInstance().getBundle();
         StringBuilder remarks = new StringBuilder();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         SelectQuery usersQuery = new SelectQueryImpl(Table.getTable("O365Users"));
         usersQuery.addSelectColumn(Column.getColumn("O365Users", "*"));
         usersQuery.setCriteria(new Criteria(Column.getColumn("O365Users", "UNIQUE_ID"), users, 8));
         DataObject userDataObject = persistence.get(usersQuery);
         Iterator userItr = userDataObject.getRows("O365Users");

         while (userItr.hasNext()) {
            Row userRow = (Row)userItr.next();
            JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("USER_PRINCIPAL_NAME"));
            if (deletedUserDetails.has("ERROR")) {
               errors.put(JSONAPIUtil.getErrorObject(deletedUserDetails.getString("DISPLAY_NAME"), deletedUserDetails.getString("ERROR")));
            } else if (deletedUserDetails.has("DISPLAY_NAME")) {
               remarks.append(deletedUserDetails.getString("DISPLAY_NAME")).append(", ");
            }
         }

         if (remarks.length() > 0) {
            int lastIndex = remarks.lastIndexOf(",");
            if (lastIndex == remarks.length() - 2) {
               remarks.deleteCharAt(lastIndex);
            }

            lastIndex = remarks.lastIndexOf(",");
            if (lastIndex >= 0) {
               remarks.replace(lastIndex, lastIndex + 1, " " + rb.getString("idmf.common.conj.and"));
            }

            resp.put("remarks", remarks.toString());
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
            resp.put("errors", errors);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
      }

      return resp;
   }

   @Override
   public JSONObject unassignLicenseToCSVUsers(Long directoryID, JSONArray emailIDs) {
      JSONObject resp = new JSONObject();
      JSONArray errors = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         StringBuilder remarks = new StringBuilder();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         SelectQuery usersQuery = new SelectQueryImpl(Table.getTable("O365Users"));
         usersQuery.addSelectColumn(Column.getColumn("O365Users", "*"));
         DataObject userDataObject = persistence.get(usersQuery);

         for (int i = 0; i < emailIDs.length(); i++) {
            String emailID = emailIDs.getString(i);
            Row userRow = userDataObject.getRow("O365Users", new Criteria(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"), emailID, 0, false));
            if (userRow == null) {
               errors.put(JSONAPIUtil.getErrorObject(emailID, "idmf.admin.manage_license.assign_license.status_msg.no_such_user"));
            } else {
               JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("USER_PRINCIPAL_NAME"));
               if (deletedUserDetails.has("ERROR")) {
                  errors.put(JSONAPIUtil.getErrorObject(deletedUserDetails.getString("DISPLAY_NAME"), deletedUserDetails.getString("ERROR")));
               } else if (deletedUserDetails.has("DISPLAY_NAME")) {
                  remarks.append(deletedUserDetails.getString("DISPLAY_NAME")).append(", ");
               }
            }
         }

         if (remarks.length() > 0) {
            int lastIndex = remarks.lastIndexOf(",");
            if (lastIndex == remarks.length() - 2) {
               remarks.deleteCharAt(lastIndex);
            }

            lastIndex = remarks.lastIndexOf(",");
            if (lastIndex >= 0) {
               remarks.replace(lastIndex, lastIndex + 1, " " + rb.getString("idmf.common.conj.and"));
            }

            resp.put("remarks", remarks.toString());
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
            resp.put("errors", errors);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
      }

      return resp;
   }

   @Override
   public void unassignLicenseToDeletedUsers(Long directoryID) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         SelectQuery deletedUsersQuery = new SelectQueryImpl(Table.getTable("O365Users"));
         deletedUsersQuery.setCriteria(IDMAzureHandler.getDeletedUsersCriteria(directoryID));
         deletedUsersQuery.addSelectColumn(Column.getColumn("O365Users", "UNIQUE_ID"));
         deletedUsersQuery.addSelectColumn(Column.getColumn("O365Users", "DIRECTORY_ID"));
         deletedUsersQuery.addSelectColumn(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"));
         DataObject userDataObject = persistence.get(deletedUsersQuery);
         Iterator<Row> usersItr = userDataObject.getRows("O365Users");

         while (usersItr.hasNext()) {
            Row userRow = usersItr.next();
            IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("USER_PRINCIPAL_NAME"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   @Override
   public SelectQuery getUnmanagedUsersQuery(Long directoryID, JSONArray search) {
      String resourceName = IDMResources.ResourceType.MANAGE_AZURE_USERS.getResType();
      SelectQuery usersQuery = null;

      try {
         JSONObject requestParams = new JSONObject();
         requestParams.put("search", search);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
         usersQuery = IDMReportsHandler.generateResourceQuery(requestParams);
         Criteria cri = usersQuery.getCriteria();
         SelectQuery subQuery = new SelectQueryImpl(Table.getTable("IDMFUsers"));
         subQuery.setCriteria(new Criteria(Column.getColumn("IDMFUsers", "DIRECTORY_ID"), directoryID, 0));
         subQuery.addSelectColumn(Column.getColumn("IDMFUsers", "LOGIN_NAME"));
         DerivedColumn loginNameCol = new DerivedColumn("LOGIN_NAME", subQuery);
         Criteria criteria = new Criteria(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"), loginNameCol, 9, false);
         criteria = criteria.and(IDMAzureHandler.getActiveUsersCriteria(directoryID));
         if (cri != null) {
            criteria = criteria.and(cri);
         }

         usersQuery.setCriteria(criteria);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return usersQuery;
   }

   @Override
   public SelectQuery getManagedUnmanagedUsersQuery(Long directoryID, JSONArray filter) {
      SelectQuery usersQuery = null;

      try {
         String resourceName = IDMResources.ResourceType.AZURE_USERS.getResType();
         JSONObject requestParams = new JSONObject();
         requestParams.put("filter", filter);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
         usersQuery = IDMReportsHandler.generateResourceQuery(requestParams);
         Criteria cri = usersQuery.getCriteria();
         Criteria usersCriteria = IDMAzureHandler.getActiveUsersCriteria(directoryID);
         usersCriteria = cri == null ? usersCriteria : cri.and(usersCriteria);

         for (Column selectedColumn : usersQuery.getSelectColumns()) {
            usersQuery.removeSelectColumn(selectedColumn);
         }

         usersQuery.addSelectColumn(Column.getColumn("O365Users", "UNIQUE_ID"));
         usersQuery.addSelectColumn(Column.getColumn("O365Users", "DISPLAY_NAME"));
         usersQuery.addSelectColumn(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME", "LOGIN_NAME"));
         usersQuery.setCriteria(usersCriteria);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return usersQuery;
   }

   @Override
   public Integer getActiveUsersCount(Long directoryID) {
      return (int)DBUtilHandler.getTotalCount("O365Users", IDMAzureHandler.getActiveUsersCriteria(directoryID));
   }

   @Override
   public void handleSyncedUser(Long syncId, String email, String userName, Row userRow) {
      super.handleSyncedUser(syncId, email, userName, userRow);
   }

   @Override
   public JSONObject createToken(JSONObject data) {
      JSONObject response = new JSONObject();
      String TYPE = IDMResources.ResourceType.AZURE_AUTH_TOKEN.getResType();

      try {
         String id = IDMAzureHandler.createAuthToken(data);
         JSONObject respAttributes = new JSONObject();
         JSONObject azureAuthDetails = this.getAuthenticationProperties();
         azureAuthDetails.put("DATASTORE_ID", id);
         respAttributes.put("AUTHORIZATION_URL", this.getAuthorizationURL(azureAuthDetails));
         response.put("data", JSONAPIUtil.getResourceObject(TYPE, id, respAttributes));
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
      }

      return response;
   }

   public String getAuthorizationURL(JSONObject urlDetails) throws Exception {
      HashMap<String, String> extraParams = new HashMap<>();
      extraParams.put("prompt", "admin_consent");
      String id = urlDetails.getString("DATASTORE_ID");
      String loginURL = "https://login.microsoftonline.com/common/";
      return IDMDirectoryUtils.getAuthorizationUrl(
         loginURL, "oauth2/authorize", urlDetails.getString("CLIENT_ID"), id, null, extraParams, urlDetails.getString("REDIRECT_URI")
      );
   }

   @Override
   public void updateToken(JSONObject request) {
      new JSONObject();
      new JSONArray();
      String errorString = null;
      new JSONObject();
      new JSONObject();

      try {
         String id = request.getString("state");
         String code = request.optString("code", null);
         String error = request.optString("error", null);
         DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(id);
         if (dataObject.containsTable("IDMFDataStore")) {
            Row r = dataObject.getFirstRow("IDMFDataStore");
            String tenantId = null;
            String directoryDisplayName = null;
            JSONObject authTokenAttrs = new JSONObject();
            Iterator<Row> pit = dataObject.getRows("IDMFDataStoreParams");

            while (pit.hasNext()) {
               Row pr = pit.next();
               authTokenAttrs.put((String)pr.get("PARAM_NAME"), pr.get("PARAM_VALUE"));
            }

            if (code != null) {
               ArrayList<String> params = new ArrayList<>();
               JSONObject headers = new JSONObject();

               try {
                  JSONObject azureAuthDetails = this.getAuthenticationProperties();
                  String[] paramsArray = new String[]{
                     "code",
                     code,
                     "client_id",
                     azureAuthDetails.getString("CLIENT_ID"),
                     "client_secret",
                     azureAuthDetails.getString("CLIENT_SECRET"),
                     "redirect_uri",
                     azureAuthDetails.getString("REDIRECT_URI"),
                     "grant_type",
                     "authorization_code",
                     "resource",
                     "https://graph.microsoft.com"
                  };
                  JSONObject tokenResponse = IDMDirectoryUtils.executePost("https://login.microsoftonline.com/", "common/oauth2/token", paramsArray)
                     .getContentAsJSONObject();
                  IDMAzureHandler.scopes = tokenResponse.getString("scope");
                  String restApiURL = IDMDirectoryHandler.getRestApiURL("AZURE_ORG_DETAILS", headers, params);
                  JSONObject orgDetailsResult = IDMDirectoryUtils.executeGet(restApiURL, tokenResponse.getString("access_token"), headers, params)
                     .getContentAsJSONObject();
                  JSONObject orgDetails = orgDetailsResult.getJSONArray("value").getJSONObject(0);
                  tenantId = orgDetails.getString("id");
                  JSONArray domains = orgDetails.getJSONArray("verifiedDomains");

                  for (int i = 0; i < domains.length(); i++) {
                     JSONObject domain = domains.getJSONObject(i);
                     if (domain.getBoolean("isInitial")) {
                        directoryDisplayName = domain.getString("name");
                        break;
                     }
                  }

                  r.set("CODE", tokenResponse.getString("refresh_token"));
                  if (tenantId != null) {
                     DataObject dataStoreDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
                     Row paramsRow = new Row("IDMFDataStoreParams");
                     paramsRow.set("DATASTORE_ID", Long.parseLong(id));
                     paramsRow.set("PARAM_NAME", "TENANT_ID");
                     paramsRow.set("PARAM_VALUE", tenantId);
                     dataStoreDO.addRow(paramsRow);
                     paramsRow = new Row("IDMFDataStoreParams");
                     paramsRow.set("DATASTORE_ID", Long.parseLong(id));
                     paramsRow.set("PARAM_NAME", "DIRECTORY_DISPLAY_NAME");
                     paramsRow.set("PARAM_VALUE", directoryDisplayName);
                     dataStoreDO.addRow(paramsRow);
                     CommonUtil.getPersistence(new boolean[0]).add(dataStoreDO);
                  }
               } catch (Exception var26) {
                  logger.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
               }
            } else {
               if (error.equals("access_denied")) {
                  errorString = BaseStatusCode.getBaseStatusCode(1100030).getDisplayText();
               } else {
                  errorString = error;
               }

               r.set("STATUS", errorString);
            }

            dataObject.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var27) {
         logger.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
      }
   }

   @Override
   public JSONObject getAuthenticationProperties() throws Exception {
      throw new Exception("Authentication Properties not specified");
   }

   @Override
   public void fillSCIMUserProps(JSONObject userProps, String loginName, Long directoryId) {
      try {
         Criteria usersCriteria = new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), directoryId, 0);
         usersCriteria = usersCriteria.and(new Criteria(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"), loginName, 0, false));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("O365Users", usersCriteria);
         if (dataObject.containsTable("O365Users")) {
            Row r = dataObject.getFirstRow("O365Users");
            String displayName = (String)r.get("DISPLAY_NAME");
            String firstName = (String)r.get("FIRST_NAME");
            String lastName = (String)r.get("LAST_NAME");
            firstName = firstName != null && !"".equals(firstName) ? firstName : displayName;
            lastName = lastName != null && !"".equals(lastName) ? lastName : displayName;
            userProps.put("EMAIL", r.get("USER_PRINCIPAL_NAME"));
            userProps.put("FIRST_NAME", firstName);
            userProps.put("LAST_NAME", lastName);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }
   }

   @Override
   public JSONObject getMappedUserDetails(Long loginId, String logonName, ArrayList attributeList) {
      JSONObject userObject = new JSONObject();

      try {
         JSONObject idmUser = IDMUserHandler.getIDMUser(logonName);
         if (idmUser != null) {
            Criteria userCrit = new Criteria(Column.getColumn("O365Users", "USER_PRINCIPAL_NAME"), logonName, 0, false);
            userCrit = userCrit.and(new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), idmUser.getLong("DIRECTORY_ID"), 0));
            DataObject loginDO = CommonUtil.getPersistence(new boolean[0]).get("O365Users", userCrit);
            if (loginDO.containsTable("O365Users")) {
               Row loginRow = loginDO.getFirstRow("O365Users");

               for (Object attribute : attributeList) {
                  if (attribute != null) {
                     String attributeName = (String)attribute;
                     userObject.put(attributeName, loginRow.get(attributeName));
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return userObject;
   }

   @Override
   public String getDirectoryTableName() {
      return "O365Users";
   }
}
