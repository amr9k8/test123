package com.manageengine.idmf.fw.directory.zendesk;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.directory.db.IDMDataHandler;
import com.manageengine.idmf.fw.user.IDMUserHandler;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMZendeskHandler {
   private static Logger logger = Logger.getLogger(IDMZendeskHandler.class.getName());
   public static final String DOMAIN_SUFFIX = ".zendesk.com";
   public static final String GRANT_AUTHORIZATION = "/oauth/authorizations/new";
   public static final String GRANT_TOKEN = "/oauth/tokens";
   public static final String ZENDESK_AUTH_TOKEN_ID = "ZENDESK_AUTH_TOKEN_ID";
   public static final String ZENDESK_AUTH_TOKEN = "zendesk-auth-token";
   public static final String OWNER_ID = "OWNER_ID";
   public static final String SCOPE_READ = "read";
   public static final String SCOPE_WRITE = "write";
   public static final String SUB_DOMAIN = "SUB_DOMAIN";
   public static final String ZENDESK = "Zendesk";
   public static final String ZENDESK_ORGANIZATIONS = "ZENDESK_ORGANIZATIONS";
   public static final String ZENDESK_USERS = "ZENDESK_USERS";
   public static final String ZENDESK_DELETED_USERS = "ZENDESK_DELETED_USERS";

   public static String createAuthToken(JSONObject data) {
      String id = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         String subSomain = attributes.getString("SUB_DOMAIN").trim();
         boolean isModify = attributes.optBoolean("IS_MODIFY");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", "Zendesk");
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         id = row.get("UNIQUE_ID").toString();
         JSONObject params = new JSONObject().put("SUB_DOMAIN", subSomain).put("IS_MODIFY", isModify);
         if (isModify) {
            params.put("EDIT_DIRECTORY_NAME", attributes.optString("DIRECTORY_DISPLAY_NAME"));
         }

         IDMDirectoryHandler.updateDataStoreParams(Long.valueOf(id), params);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return id;
   }

   public static void verifyOwnerID(Long authTokenID) throws BaseStatusCode {
      try {
         Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "OWNER_ID", 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDataStoreParams", keyCrit.and(new Criteria(Column.getColumn("IDMFDataStoreParams", "DATASTORE_ID"), authTokenID, 0)));
         if (dataObject.containsTable("IDMFDataStoreParams")) {
            Row r = dataObject.getFirstRow("IDMFDataStoreParams");
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryParams", (Criteria)null);
            if (dataObj.containsTable("IDMFDirectoryParams")) {
               Row row = dataObj.getRow(
                  "IDMFDirectoryParams", new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_VALUE"), r.get("PARAM_VALUE").toString(), 0)
               );
               if (row != null) {
                  throw BaseStatusCode.getBaseStatusCode(1100430);
               }
            }
         }
      } catch (DataAccessException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAuthentication(long datastoreId) {
      JSONObject resp = new JSONObject();

      try {
         DataObject dataObject1 = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDataStore", new Criteria(Column.getColumn("IDMFDataStore", "UNIQUE_ID"), datastoreId, 0));
         if (dataObject1.containsTable("IDMFDataStore")) {
            Row r = dataObject1.getFirstRow("IDMFDataStore");
            resp.put("access_token", r.get("CODE"));
            Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "SUB_DOMAIN", 0);
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFDataStoreParams", keyCrit.and(new Criteria(Column.getColumn("IDMFDataStoreParams", "DATASTORE_ID"), datastoreId, 0)));
            Row row = dataObject.getFirstRow("IDMFDataStoreParams");
            resp.put("SUB_DOMAIN", row.get("PARAM_VALUE"));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return resp;
   }

   public static void fetchAndUpdateOrganizations(Long directoryId, Long syncId, JSONObject authentication) {
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "ZENDESK_ORGANIZATIONS");
         String restApiURL = IDMDirectoryHandler.getRestApiURL("ZENDESK_ORGANIZATIONS", headers, params);
         restApiURL = restApiURL.replace("{domain}", authentication.getString("SUB_DOMAIN"));
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), null);
         DataObject orgsDataObject = persistence.get(
            "IDMFZendeskOrganizations", new Criteria(Column.getColumn("IDMFZendeskOrganizations", "DIRECTORY_ID"), directoryId, 0)
         );
         if (httpResponse.isSuccess()) {
            JSONObject orgsResponse = httpResponse.getContentAsJSONObject();
            JSONArray orgs = orgsResponse.getJSONArray("organizations");

            for (int i = 0; i < orgs.length(); i++) {
               JSONObject org = orgs.getJSONObject(i);
               JSONObject orgData = IDMDataHandler.objectToColumnJSONObject(org, columnDataDetails);
               Row row = orgsDataObject.getRow(
                  "IDMFZendeskOrganizations",
                  new Criteria(
                     Column.getColumn("IDMFZendeskOrganizations", "ORGANIZATION_ID"), orgData.getJSONObject("ORGANIZATION_ID").get("DIRECTORY_COLUMN_VALUE"), 0
                  )
               );
               Row orgRow = row == null ? new Row("IDMFZendeskOrganizations") : row;
               orgRow.set("SYNC_ID", syncId);
               IDMDirectoryHandler.objectsToRows(orgData, orgRow);
               if (row == null) {
                  orgRow.set("DIRECTORY_ID", directoryId);
                  orgsDataObject.addRow(orgRow);
               } else {
                  orgsDataObject.updateRow(orgRow);
               }
            }

            persistence.update(orgsDataObject);
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }
   }

   public static void addOrUpdateUserData(Long directoryId, Row syncDetailsRow, Long scheduleId, JSONObject authentication, Boolean isDeltaSync) {
      try {
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "ZENDESK_USERS");
         DataObject usersDataObject = DBUtil.getDataObject("IDMFZendeskUsers", "DIRECTORY_ID", directoryId);
         fetchAndUpdateUsers(usersDataObject, columnDataDetails, syncDetailsRow, scheduleId, directoryId, authentication, isDeltaSync, "ZENDESK_USERS", "users");
         fetchAndUpdateUsers(
            usersDataObject, columnDataDetails, syncDetailsRow, scheduleId, directoryId, authentication, isDeltaSync, "ZENDESK_DELETED_USERS", "deleted_users"
         );
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   private static void fetchAndUpdateUsers(
      DataObject usersDataObject,
      DataObject columnDataDetails,
      Row syncDetailsRow,
      Long scheduleId,
      Long directoryId,
      JSONObject authentication,
      Boolean isDeltaSync,
      String restApiName,
      String usersArrayKey
   ) throws Exception {
      Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
      Long syncId = (Long)syncDetailsRow.get("SYNC_ID");
      String nextPageUrl = null;
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();
      String restApiURL = IDMDirectoryHandler.getRestApiURL(restApiName, headers, params);
      restApiURL = restApiURL.replace("{domain}", authentication.getString("SUB_DOMAIN"));

      do {
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), headers, params);
         if (httpResponse.isSuccess()) {
            JSONObject respObj = httpResponse.getContentAsJSONObject();
            if (respObj.has("error")) {
               handleSyncFailure(syncDetailsRow, respObj);
            } else {
               nextPageUrl = respObj.has("next_page") && respObj.get("next_page") != JSONObject.NULL ? respObj.getString("next_page") : nextPageUrl;
               restApiURL = nextPageUrl != null ? nextPageUrl : restApiURL;
               JSONArray users = respObj.getJSONArray(usersArrayKey);

               for (int i = 0; i < users.length(); i++) {
                  JSONObject user = users.getJSONObject(i);

                  try {
                     JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails);
                     Row userRow;
                     if (!isDeltaSync) {
                        userRow = new Row("IDMFZendeskUsers");
                        userRow.set("SYNC_ID", syncId);
                        userRow.set("DIRECTORY_ID", directoryId);
                        IDMDirectoryHandler.objectsToRows(userData, userRow);
                        usersDataObject.addRow(userRow);
                     } else {
                        userRow = usersDataObject.getRow(
                           "IDMFZendeskUsers",
                           new Criteria(Column.getColumn("IDMFZendeskUsers", "USER_ID"), userData.getJSONObject("USER_ID").get("DIRECTORY_COLUMN_VALUE"), 0)
                        );
                        if (userRow == null) {
                           userRow = new Row("IDMFZendeskUsers");
                           userRow.set("SYNC_ID", syncId);
                           userRow.set("DIRECTORY_ID", directoryId);
                           IDMDirectoryHandler.objectsToRows(userData, userRow);
                           usersDataObject.addRow(userRow);
                        } else {
                           Object lastModifiedDate = userData.getJSONObject("UPDATED_DATE").get("DIRECTORY_COLUMN_VALUE");
                           if (!userRow.get("UPDATED_DATE").equals(lastModifiedDate)) {
                              userRow.set("SYNC_ID", syncId);
                              IDMDirectoryHandler.objectsToRows(userData, userRow);
                              usersDataObject.updateRow(userRow);
                           }
                        }
                     }

                     if (restApiName.equals("ZENDESK_USERS") && (Boolean)userRow.get("IS_ACTIVE")) {
                        IDMDirectoryUtils.handleSyncedUser(scheduleId, (String)userRow.get("EMAIL"), (String)userRow.get("USER_NAME"), userRow);
                     }
                  } catch (Exception var23) {
                     logger.log(Level.SEVERE, var23.getMessage(), (Throwable)var23);
                  }
               }

               persistence.update(usersDataObject);
            }
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
            JSONObject respObj = httpResponse.getContentAsJSONObject();
            if (respObj.has("error")) {
               handleSyncFailure(syncDetailsRow, respObj);
            }
         }
      } while (nextPageUrl != null);
   }

   private static void handleSyncFailure(Row syncDetailsRow, JSONObject respObj) throws JSONException {
      try {
         JSONObject error = respObj.getJSONObject("error");
         if (error.getString("title").contains("No help desk")) {
            JSONArray errorArray = new JSONArray();
            errorArray.put(error.getString("title"));
            syncDetailsRow.set("SYNC_STATUS_MESSAGE", errorArray.toString());
         }
      } catch (JSONException var4) {
         if (respObj.getString("error").contains("invalid_token")) {
            JSONArray errorArray = new JSONArray();
            errorArray.put(respObj.getString("error_description"));
            syncDetailsRow.set("SYNC_STATUS_MESSAGE", errorArray.toString());
         }
      }

      syncDetailsRow.set("SYNC_STATUS", IDMDirectoryHandler.SYNC_STATUS.FAILURE);
   }

   public static Criteria getActiveUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, true);
   }

   public static Criteria getDeletedUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, false);
   }

   public static Criteria getUsersCriteria(Long directoryID, Boolean isActive) {
      Criteria usersCriteria = new Criteria(Column.getColumn("IDMFZendeskUsers", "DIRECTORY_ID"), directoryID, 0);
      return usersCriteria.and(new Criteria(Column.getColumn("IDMFZendeskUsers", "IS_ACTIVE"), isActive, 0));
   }

   public static void updateLicensedZendeskUserDetails(Row userRow, JSONObject userObject) {
      convertZendeskUserAsIDMUser(userRow, userObject);
      IDMUserHandler.updateLicensedUserDetails(userObject);
   }

   public static void convertZendeskUserAsIDMUser(Row userRow, JSONObject userObject) {
      userObject.put("FIRST_NAME", userRow.get("USER_NAME"));
      userObject.put("DISPLAY_NAME", userRow.get("USER_NAME"));
   }
}
