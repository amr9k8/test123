package com.manageengine.idmf.fw.directory.slack;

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
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMSlackHandler {
   private static Logger logger = Logger.getLogger(IDMSlackHandler.class.getName());
   public static final String LOGIN_URL = "https://slack.com";
   public static final String GRANT_AUTHORIZATION = "/oauth/authorize";
   public static final String GRANT_TOKEN = "/api/oauth.access";
   public static final String SLACK_AUTH_TOKEN_ID = "SLACK_AUTH_TOKEN_ID";
   public static final String TEAM_ID = "TEAM_ID";
   public static final String SLACK_AUTH_TOKEN = "slack-auth-token";
   public static final String WORKSPACE_NAME = "WORKSPACE_NAME";
   public static final String SLACK = "Slack";
   public static final String DIRECTORY_NAME = "DIRECTORY_NAME";
   public static final String SLACK_API_TEST = "SLACK_API_TEST";
   public static final String SLACK_USERS = "SLACK_USERS";

   public static String createAuthToken(JSONObject data) {
      String id = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         boolean isModify = attributes.optBoolean("IS_MODIFY");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", "Slack");
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         id = row.get("UNIQUE_ID").toString();
         JSONObject params = new JSONObject().put("IS_MODIFY", isModify);
         if (isModify) {
            params.put("EDIT_DIRECTORY_NAME", attributes.optString("DIRECTORY_DISPLAY_NAME"));
         }

         IDMDirectoryHandler.updateDataStoreParams(Long.valueOf(id), params);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return id;
   }

   public static void verifyTeamID(Long authTokenID) throws BaseStatusCode {
      try {
         Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "TEAM_ID", 0);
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
                  throw BaseStatusCode.getBaseStatusCode(1100300);
               }
            }
         }
      } catch (DataAccessException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getApiTestObject(String accessToken) {
      JSONObject apiTestObject = null;
      ArrayList<String> paramsList = new ArrayList<>();
      JSONObject headersList = new JSONObject();

      try {
         String authRestApiURL = IDMDirectoryHandler.getRestApiURL("SLACK_API_TEST", headersList, paramsList);
         apiTestObject = IDMDirectoryUtils.executeGet(authRestApiURL, accessToken, headersList, paramsList).getContentAsJSONObject();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return apiTestObject;
   }

   public static JSONObject getAuthentication(Long datastoreId) {
      JSONObject resp = new JSONObject();

      try {
         DataObject dataObject = DBUtil.getDataObject("IDMFDataStore", "UNIQUE_ID", datastoreId);
         Row r = dataObject.getFirstRow("IDMFDataStore");
         resp.put("access_token", r.get("CODE"));
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return resp;
   }

   public static void addOrUpdateUserData(Long directoryId, Long syncId, Long scheduleId, JSONObject authentication, Boolean isDeltaSync) {
      try {
         Persistence orgPersistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "SLACK_USERS");
         DataObject usersDataObject = DBUtil.getDataObject("IDMFSlackUsers", "DIRECTORY_ID", directoryId);
         String nextCursor = null;
         ArrayList<String> params = new ArrayList<>();
         JSONObject headers = new JSONObject();
         String restApiURL = IDMDirectoryHandler.getRestApiURL("SLACK_USERS", headers, params);

         do {
            HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), headers, params);
            if (httpResponse.isSuccess()) {
               JSONObject respObj = httpResponse.getContentAsJSONObject();
               String cursor = respObj.getJSONObject("response_metadata").getString("next_cursor");
               if (!cursor.equals("")) {
                  if (params.contains("cursor")) {
                     params.remove("cursor");
                     params.remove(nextCursor);
                  }

                  nextCursor = URLEncoder.encode(cursor, "UTF-8");
                  params.add("cursor");
                  params.add(cursor);
               } else {
                  nextCursor = null;
               }

               JSONArray users = respObj.getJSONArray("members");

               for (int i = 0; i < users.length(); i++) {
                  JSONObject user = users.getJSONObject(i);

                  try {
                     JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails);
                     Row userRow;
                     if (!isDeltaSync) {
                        userRow = new Row("IDMFSlackUsers");
                        userRow.set("SYNC_ID", syncId);
                        userRow.set("DIRECTORY_ID", directoryId);
                        IDMDirectoryHandler.objectsToRows(userData, userRow);
                        usersDataObject.addRow(userRow);
                     } else {
                        userRow = usersDataObject.getRow(
                           "IDMFSlackUsers",
                           new Criteria(Column.getColumn("IDMFSlackUsers", "USER_ID"), userData.getJSONObject("USER_ID").get("DIRECTORY_COLUMN_VALUE"), 0)
                        );
                        if (userRow == null) {
                           userRow = new Row("IDMFSlackUsers");
                           userRow.set("SYNC_ID", syncId);
                           userRow.set("DIRECTORY_ID", directoryId);
                           IDMDirectoryHandler.objectsToRows(userData, userRow);
                           usersDataObject.addRow(userRow);
                        } else {
                           Long lastModifiedDate = userData.getJSONObject("UPDATED_DATE").getLong("DIRECTORY_COLUMN_VALUE");
                           Long dbValue = (Long)userRow.get("UPDATED_DATE");
                           if (!dbValue.equals(lastModifiedDate)) {
                              userRow.set("SYNC_ID", syncId);
                              IDMDirectoryHandler.objectsToRows(userData, userRow);
                              usersDataObject.updateRow(userRow);
                           }
                        }
                     }

                     if (userRow.get("IS_ALWAYS_ACTIVE") == null && !(Boolean)userRow.get("IS_DELETED")) {
                        IDMDirectoryUtils.handleSyncedUser(scheduleId, (String)userRow.get("EMAIL"), (String)userRow.get("FULL_NAME"), userRow);
                     }
                  } catch (Exception var22) {
                     logger.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
                  }
               }

               orgPersistence.update(usersDataObject);
            } else {
               logger.log(Level.SEVERE, httpResponse.toString());
            }
         } while (nextCursor != null);
      } catch (Exception var23) {
         logger.log(Level.SEVERE, var23.getMessage(), (Throwable)var23);
      }
   }

   public static Criteria getActiveUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, false);
   }

   public static Criteria getDeletedUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, true);
   }

   public static Criteria getUsersCriteria(Long directoryID, Boolean isDeleted) {
      Criteria usersCriteria = new Criteria(Column.getColumn("IDMFSlackUsers", "DIRECTORY_ID"), directoryID, 0);
      if (!isDeleted) {
         usersCriteria = usersCriteria.and(new Criteria(Column.getColumn("IDMFSlackUsers", "IS_ALWAYS_ACTIVE"), null, 0));
      }

      return usersCriteria.and(new Criteria(Column.getColumn("IDMFSlackUsers", "IS_DELETED"), isDeleted, 0));
   }

   public static void updateLicensedSlackUserDetails(Row userRow, JSONObject userObject) {
      convertSlackUserAsIDMUser(userRow, userObject);
      IDMUserHandler.updateLicensedUserDetails(userObject);
   }

   public static void convertSlackUserAsIDMUser(Row userRow, JSONObject userObject) {
      userObject.put("FIRST_NAME", userRow.get("FIRST_NAME"));
      userObject.put("LAST_NAME", userRow.get("LAST_NAME"));
      userObject.put("DISPLAY_NAME", userRow.get("NORMALIZED_FULL_NAME"));
   }
}
