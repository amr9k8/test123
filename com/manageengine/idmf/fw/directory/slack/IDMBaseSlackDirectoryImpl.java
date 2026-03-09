package com.manageengine.idmf.fw.directory.slack;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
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
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMBaseSlackDirectoryImpl extends IDMAbstractDirectoryImpl implements IDMCloudDirectory {
   private static Logger logger = Logger.getLogger(IDMBaseSlackDirectoryImpl.class.getName());

   @Override
   public JSONObject preAdd(JSONObject data) {
      JSONObject resp = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("SLACK_AUTH_TOKEN_ID")) {
            JSONArray errorsArr = new JSONArray();

            try {
               IDMSlackHandler.verifyTeamID(attributes.getLong("SLACK_AUTH_TOKEN_ID"));
            } catch (BaseStatusCode var8) {
               BaseStatusCode idmStatusCode = var8;

               try {
                  errorsArr.put(JSONAPIUtil.getErrorObject(I18N.getInstance().getBundle().getString(idmStatusCode.getDisplayText())));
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
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return resp;
   }

   @Override
   public boolean isDirectoryUser(String loginName) {
      try {
         Row loginRow = (Row)DBUtil.getRowFromTable("IDMFSlackUsers", "EMAIL", loginName);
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
      Criteria userCrit = new Criteria(Column.getColumn("IDMFSlackUsers", "EMAIL"), loginName, 0);
      if (directoryId != null) {
         userCrit = userCrit.and(new Criteria(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"), directoryId, 0));
      }

      try {
         DataObject loginDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSlackUsers", userCrit);
         if (!loginDO.isEmpty()) {
            Row loginRow = loginDO.getFirstRow("IDMFSlackUsers");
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
         Row loginRow = (Row)DBUtil.getRowFromTable("IDMFSlackUsers", "UNIQUE_ID", userId);
         if (loginRow != null) {
            JSONObject userObject = new JSONObject();
            userObject.put("LOGIN_NAME", loginRow.get("EMAIL"));
            userObject.put("DISPLAY_NAME", loginRow.get("FULL_NAME"));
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
         if (attributes.has("SLACK_AUTH_TOKEN_ID")) {
            JSONObject oldAttributes = data.getJSONObject("oldAttributes");
            DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(String.valueOf(attributes.getLong("SLACK_AUTH_TOKEN_ID")));
            if (dataObject.containsTable("IDMFDataStore")) {
               Row row = dataObject.getRow("IDMFDataStoreParams", new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "TEAM_ID", 0));
               if (!row.get("PARAM_VALUE").equals(oldAttributes.getString("TEAM_ID"))) {
                  resp = new JSONObject();
                  JSONArray errors = new JSONArray();
                  errors.put(JSONAPIUtil.getBaseErrorObject(BaseStatusCode.getBaseStatusCode(1100350).getDisplayText()));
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
         JSONObject authTokenInfo = relationships.getJSONObject("slack-auth-token").getJSONObject("data");
         Long refreshToken = authTokenInfo.getLong("id");
         attributes.put("SLACK_AUTH_TOKEN_ID", refreshToken);
         attributes.put("DIRECTORY_PROVIDER", "Slack");
         JSONObject dataStoreParams = IDMDirectoryHandler.getDataStoreParams(attributes.getLong("SLACK_AUTH_TOKEN_ID"));
         directoryParams.put("TEAM_ID", dataStoreParams.optString("TEAM_ID", "").trim());
         Iterator<String> it = attributes.keys();

         while (it.hasNext()) {
            String key = it.next();
            directoryParams.put(key, attributes.get(key));
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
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
   public String getDirectoryName(JSONObject data) {
      String directoryName = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("SLACK_AUTH_TOKEN_ID")) {
            DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(String.valueOf(attributes.getLong("SLACK_AUTH_TOKEN_ID")));
            if (dataObject.containsTable("IDMFDataStore")) {
               Row row = dataObject.getRow("IDMFDataStoreParams", new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "WORKSPACE_NAME", 0));
               directoryName = (String)row.get("PARAM_VALUE");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return directoryName;
   }

   @Override
   public void setAdditionalAttributes(Long directoryID, JSONObject attributes, JSONObject relationship, JSONArray included) {
      try {
         attributes.put(
            "SYNCHED_OBJECTS",
            (int)DBUtilHandler.getTotalCount("IDMFSlackUsers", new Criteria(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"), directoryID, 0))
         );
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage());
      }
   }

   @Override
   public JSONObject unassignLicense(Long directoryID, JSONArray unassignLicenseFilter) {
      JSONObject resp = new JSONObject();
      JSONArray errors = new JSONArray();

      try {
         String resourceName = IDMResources.ResourceType.SLACK_USERS.getResType();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         JSONObject requestParams = new JSONObject();
         requestParams.put("filter", unassignLicenseFilter);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
         SelectQuery usersQuery = IDMReportsHandler.generateResourceQuery(requestParams);
         Criteria cri = usersQuery.getCriteria();
         Criteria usersCriteria = IDMSlackHandler.getActiveUsersCriteria(directoryID);
         usersCriteria = cri == null ? usersCriteria : cri.and(usersCriteria);
         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "*"));
         usersQuery.setCriteria(usersCriteria);
         DataObject userDataObject = persistence.get(usersQuery);
         if (!userDataObject.isEmpty()) {
            Iterator userItr = userDataObject.getRows("IDMFSlackUsers");

            while (userItr.hasNext()) {
               Row userRow = (Row)userItr.next();
               JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("EMAIL"));
               if (deletedUserDetails.has("ERROR")) {
                  errors.put(JSONAPIUtil.getErrorObject(deletedUserDetails.getString("DISPLAY_NAME"), deletedUserDetails.getString("ERROR")));
               }
            }

            if (errors.length() > 0) {
               errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
               resp.put("errors", errors);
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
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
         SelectQuery usersQuery = new SelectQueryImpl(Table.getTable("IDMFSlackUsers"));
         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "*"));
         usersQuery.setCriteria(new Criteria(Column.getColumn("IDMFSlackUsers", "UNIQUE_ID"), users, 8));
         DataObject userDataObject = persistence.get(usersQuery);
         Iterator userItr = userDataObject.getRows("IDMFSlackUsers");

         while (userItr.hasNext()) {
            Row userRow = (Row)userItr.next();
            JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("EMAIL"));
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
         SelectQuery usersQuery = new SelectQueryImpl(Table.getTable("IDMFSlackUsers"));
         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "*"));
         DataObject userDataObject = persistence.get(usersQuery);

         for (int i = 0; i < emailIDs.length(); i++) {
            String emailID = emailIDs.getString(i);
            Row userRow = userDataObject.getRow("IDMFSlackUsers", new Criteria(Column.getColumn("IDMFSlackUsers", "EMAIL"), emailID, 0, false));
            if (userRow == null) {
               errors.put(JSONAPIUtil.getErrorObject(emailID, "idmf.admin.manage_license.assign_license.status_msg.no_such_user"));
            } else {
               JSONObject deletedUserDetails = IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("EMAIL"));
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
         SelectQuery deletedUsersQuery = new SelectQueryImpl(Table.getTable("IDMFSlackUsers"));
         deletedUsersQuery.setCriteria(IDMSlackHandler.getDeletedUsersCriteria(directoryID));
         deletedUsersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "UNIQUE_ID"));
         deletedUsersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"));
         deletedUsersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "EMAIL"));
         DataObject userDataObject = persistence.get(deletedUsersQuery);
         Iterator<Row> usersItr = userDataObject.getRows("IDMFSlackUsers");

         while (usersItr.hasNext()) {
            Row userRow = usersItr.next();
            IDMUserHandler.deleteUser(persistence, directoryID, (String)userRow.get("EMAIL"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   @Override
   public SelectQuery getUnmanagedUsersQuery(Long directoryID, JSONArray search) {
      String resourceName = IDMResources.ResourceType.MANAGE_SLACK_USERS.getResType();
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
         Criteria criteria = new Criteria(Column.getColumn("IDMFSlackUsers", "EMAIL"), loginNameCol, 9, false);
         criteria = criteria.and(IDMSlackHandler.getActiveUsersCriteria(directoryID));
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
         String resourceName = IDMResources.ResourceType.SLACK_USERS.getResType();
         JSONObject requestParams = new JSONObject();
         requestParams.put("filter", filter);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
         usersQuery = IDMReportsHandler.generateResourceQuery(requestParams);
         Criteria cri = usersQuery.getCriteria();
         Criteria usersCriteria = IDMSlackHandler.getActiveUsersCriteria(directoryID);
         usersCriteria = cri == null ? usersCriteria : cri.and(usersCriteria);

         for (Column selectedColumn : usersQuery.getSelectColumns()) {
            usersQuery.removeSelectColumn(selectedColumn);
         }

         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "UNIQUE_ID"));
         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "FULL_NAME", "DISPLAY_NAME"));
         usersQuery.addSelectColumn(Column.getColumn("IDMFSlackUsers", "EMAIL", "LOGIN_NAME"));
         usersQuery.setCriteria(usersCriteria);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return usersQuery;
   }

   @Override
   public Integer getActiveUsersCount(Long directoryID) {
      return (int)DBUtilHandler.getTotalCount("IDMFSlackUsers", IDMSlackHandler.getActiveUsersCriteria(directoryID));
   }

   @Override
   public void handleSyncedUser(Long syncId, String email, String userName, Row userRow) {
      super.handleSyncedUser(syncId, email, userName, userRow);
   }

   @Override
   public JSONObject createToken(JSONObject data) {
      JSONObject response = new JSONObject();
      String TYPE = IDMResources.ResourceType.SLACK_AUTH_TOKEN.getResType();

      try {
         String id = IDMSlackHandler.createAuthToken(data);
         JSONObject respAttributes = new JSONObject();
         JSONObject slackAuthDetails = this.getAuthenticationProperties();
         slackAuthDetails.put("DATASTORE_ID", id);
         respAttributes.put("AUTHORIZATION_URL", this.getAuthorizationURL(slackAuthDetails));
         response.put("data", JSONAPIUtil.getResourceObject(TYPE, id, respAttributes));
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
      }

      return response;
   }

   public String getAuthorizationURL(JSONObject urlDetails) throws Exception {
      String id = urlDetails.getString("DATASTORE_ID");
      ArrayList<String> scope = new ArrayList<>();
      scope.add("read");
      return IDMDirectoryUtils.getAuthorizationUrl(
         "https://slack.com", "/oauth/authorize", urlDetails.getString("CLIENT_ID"), id, scope, null, urlDetails.getString("REDIRECT_URI")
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
            String accessToken = null;
            String teamId = null;
            JSONObject authTokenAttrs = new JSONObject();
            Iterator<Row> pit = dataObject.getRows("IDMFDataStoreParams");

            while (pit.hasNext()) {
               Row pr = pit.next();
               authTokenAttrs.put((String)pr.get("PARAM_NAME"), pr.get("PARAM_VALUE"));
            }

            if (code != null) {
               ArrayList<String> paramsList = new ArrayList<>();
               JSONObject headers = new JSONObject();

               try {
                  JSONObject slackAuthDetails = this.getAuthenticationProperties();
                  String[] paramsArray = new String[]{
                     "code",
                     code,
                     "client_id",
                     slackAuthDetails.getString("CLIENT_ID"),
                     "client_secret",
                     slackAuthDetails.getString("CLIENT_SECRET"),
                     "redirect_uri",
                     slackAuthDetails.getString("REDIRECT_URI"),
                     "grant_type",
                     "authorization_code"
                  };
                  JSONObject tokenObject = IDMDirectoryUtils.executePost("https://slack.com", "/api/oauth.access", paramsArray).getContentAsJSONObject();
                  accessToken = tokenObject.getString("access_token");
                  String restApiURL = IDMDirectoryHandler.getRestApiURL("SLACK_TEAM_DETAILS", headers, paramsList);
                  JSONObject teamObject = IDMDirectoryUtils.executeGet(restApiURL, accessToken, headers, paramsList).getContentAsJSONObject();
                  JSONObject teamDetails = teamObject.getJSONObject("team");
                  String workspaceName = teamDetails.optString("name");
                  if (!teamObject.getBoolean("ok")) {
                     String errType = teamObject.getString("error");
                     r.set("STATUS", errType);
                     logger.log(Level.SEVERE, errType, (Throwable)(new Exception()));
                  } else {
                     teamId = teamObject.getJSONObject("team").getString("id");
                     r.set("CODE", accessToken);
                     JSONObject params = new JSONObject();
                     params.put("TEAM_ID", teamId).put("WORKSPACE_NAME", workspaceName);
                     IDMDirectoryHandler.updateDataStoreParams(Long.parseLong(id), params);
                  }
               } catch (Exception var25) {
                  logger.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
               }
            } else {
               if (error.equals("access_denied")) {
                  errorString = BaseStatusCode.getBaseStatusCode(1100330).getDisplayText();
               } else {
                  errorString = error;
               }

               r.set("STATUS", errorString);
            }

            dataObject.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var26) {
         logger.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
      }
   }

   @Override
   public JSONObject getAuthenticationProperties() throws Exception {
      throw new Exception("Authentication Properties not specified");
   }

   @Override
   public void fillSCIMUserProps(JSONObject userProps, String loginName, Long directoryId) {
      try {
         Criteria usersCriteria = new Criteria(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"), directoryId, 0);
         usersCriteria = usersCriteria.and(new Criteria(Column.getColumn("IDMFSlackUsers", "EMAIL"), loginName, 0, false));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSlackUsers", usersCriteria);
         if (dataObject.containsTable("IDMFSlackUsers")) {
            Row r = dataObject.getFirstRow("IDMFSlackUsers");
            userProps.put("EMAIL", r.get("EMAIL"));
            userProps.put("FIRST_NAME", r.get("FIRST_NAME") == null ? r.get("FULL_NAME") : r.get("FIRST_NAME"));
            userProps.put("LAST_NAME", r.get("LAST_NAME") == null ? r.get("FULL_NAME") : r.get("LAST_NAME"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   @Override
   public JSONObject getMappedUserDetails(Long loginId, String logonName, ArrayList attributeList) {
      JSONObject userObject = new JSONObject();

      try {
         JSONObject idmUser = IDMUserHandler.getIDMUser(logonName);
         if (idmUser != null) {
            Criteria userCrit = new Criteria(Column.getColumn("IDMFSlackUsers", "EMAIL"), logonName, 0, false);
            userCrit = userCrit.and(new Criteria(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"), idmUser.getLong("DIRECTORY_ID"), 0));
            DataObject loginDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSlackUsers", userCrit);
            if (loginDO.containsTable("IDMFSlackUsers")) {
               Row loginRow = loginDO.getFirstRow("IDMFSlackUsers");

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
      return "IDMFSlackUsers";
   }
}
