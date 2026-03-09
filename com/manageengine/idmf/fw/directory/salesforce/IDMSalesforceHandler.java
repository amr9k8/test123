package com.manageengine.idmf.fw.directory.salesforce;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import com.manageengine.idmf.fw.directory.IDMCloudDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.directory.db.IDMDataHandler;
import com.manageengine.idmf.fw.user.IDMUserHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMSalesforceHandler {
   private static Logger logger = Logger.getLogger(IDMSalesforceHandler.class.getName());
   public static final String LOGIN_URL = "https://login.salesforce.com";
   public static final String GRANT_AUTHORIZATION = "/services/oauth2/authorize";
   public static final String GRANT_TOKEN = "/services/oauth2/token";
   public static final String DOMAIN_SUFFIX = ".my.salesforce.com";
   public static final String SALESFORCE_AUTH_TOKEN_ID = "SALESFORCE_AUTH_TOKEN_ID";
   public static final String ORG_ID = "ORG_ID";
   public static final String SALESFORCE_AUTH_TOKEN = "salesforce-auth-token";
   public static final String SALESFORCE = "Salesforce";
   public static final String DIRECTORY_NAME = "DIRECTORY_NAME";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String SALESFORCE_ORGANIZATIONS = "SALESFORCE_ORGANIZATIONS";
   public static final String SALESFORCE_USERS = "SALESFORCE_USERS";

   public static String createAuthToken(JSONObject data) {
      String id = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         String directoryName = attributes.getString("DIRECTORY_NAME").trim();
         String domainName = attributes.optString("DOMAIN_NAME").trim();
         boolean isModify = attributes.optBoolean("IS_MODIFY");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", "Salesforce");
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         id = row.get("UNIQUE_ID").toString();
         JSONObject params = new JSONObject().put("DIRECTORY_NAME", directoryName);
         if (domainName != null && domainName.trim().length() > 0) {
            if (!domainName.contains(".my.salesforce.com")) {
               domainName = domainName + ".my.salesforce.com";
            }

            params.put("DOMAIN_NAME", domainName);
         }

         params.put("IS_MODIFY", isModify);
         if (isModify) {
            params.put("EDIT_DIRECTORY_NAME", attributes.optString("DIRECTORY_DISPLAY_NAME"));
         }

         IDMDirectoryHandler.updateDataStoreParams(Long.valueOf(id), params);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return id;
   }

   public static void verifyOrgID(Long authTokenID) throws BaseStatusCode {
      try {
         Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "ORG_ID", 0);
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
                  throw BaseStatusCode.getBaseStatusCode(1100260);
               }
            }
         }
      } catch (DataAccessException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAuthentication(String datastoreId) {
      JSONObject tokenResponse = null;

      try {
         Row row = (Row)DBUtil.getRowFromTable("IDMFDataStore", "UNIQUE_ID", datastoreId);
         JSONObject directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetailsForTagName(row.get("DATASTORE_TYPE").toString());
         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         IDMCloudDirectory directoryImpl = (IDMCloudDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         JSONObject salesforceAuthDetails = directoryImpl.getAuthenticationProperties();
         String[] qParams = new String[]{
            "grant_type",
            "refresh_token",
            "client_id",
            salesforceAuthDetails.getString("CLIENT_ID"),
            "client_secret",
            salesforceAuthDetails.getString("CLIENT_SECRET"),
            "refresh_token",
            row.get("CODE").toString()
         };
         tokenResponse = IDMDirectoryUtils.executePost("https://login.salesforce.com", "/services/oauth2/token", qParams).getContentAsJSONObject();
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return tokenResponse;
   }

   public static void addOrUpdateUserData(Long directoryId, Long syncId, Long scheduleId, JSONObject authentication, Boolean isDeltaSync) {
      try {
         Persistence orgPersistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "SALESFORCE_USERS");
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFSalesforceUsers");
         tablesList.add("IDMFSalesforceUserPermissions");
         tablesList.add("IDMFSalesforceUserPreferences");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         SelectQuery query = QueryConstructor.get(
            tablesList, isLeftJoins, new Criteria(Column.getColumn("IDMFSalesforceUsers", "DIRECTORY_ID"), directoryId, 0)
         );
         DataObject usersDataObject = orgPersistence.get(query);
         String nextRecordsUrl = null;
         ArrayList<String> params = new ArrayList<>();
         JSONObject headers = new JSONObject();
         String restApiURL = IDMDirectoryHandler.getRestApiURL("SALESFORCE_USERS", headers, params);
         restApiURL = restApiURL.replace("{instance_url}", authentication.getString("instance_url"));

         do {
            HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), headers, params);
            if (httpResponse.isSuccess()) {
               JSONObject respObj = httpResponse.getContentAsJSONObject();
               if (respObj.has("nextRecordsUrl")) {
                  nextRecordsUrl = respObj.getString("nextRecordsUrl");
                  restApiURL = authentication.getString("instance_url") + nextRecordsUrl;
               } else {
                  nextRecordsUrl = null;
               }

               JSONArray users = respObj.getJSONArray("records");

               for (int i = 0; i < users.length(); i++) {
                  JSONObject user = users.getJSONObject(i);

                  try {
                     JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails);
                     Row userRow;
                     if (!isDeltaSync) {
                        userRow = new Row("IDMFSalesforceUsers");
                        userRow.set("SYNC_ID", syncId);
                        userRow.set("DIRECTORY_ID", directoryId);
                        objectsToRows(userData, usersDataObject, userRow, true);
                        usersDataObject.addRow(userRow);
                     } else {
                        Row row = usersDataObject.getRow(
                           "IDMFSalesforceUsers",
                           new Criteria(Column.getColumn("IDMFSalesforceUsers", "USER_ID"), userData.getJSONObject("USER_ID").get("DIRECTORY_COLUMN_VALUE"), 0)
                        );
                        userRow = row == null ? new Row("IDMFSalesforceUsers") : row;
                        userRow.set("SYNC_ID", syncId);
                        if (row == null) {
                           objectsToRows(userData, usersDataObject, userRow, true);
                           userRow.set("DIRECTORY_ID", directoryId);
                           usersDataObject.addRow(userRow);
                        } else {
                           objectsToRows(userData, usersDataObject, userRow, false);
                           usersDataObject.updateRow(userRow);
                        }
                     }

                     IDMDirectoryUtils.handleSyncedUser(scheduleId, (String)userRow.get("USERNAME"), (String)userRow.get("FULL_NAME"), userRow);
                  } catch (Exception var23) {
                     logger.log(Level.SEVERE, var23.getMessage(), (Throwable)var23);
                  }
               }

               orgPersistence.update(usersDataObject);
            } else {
               logger.log(Level.SEVERE, httpResponse.toString());
            }
         } while (nextRecordsUrl != null);
      } catch (Exception var24) {
         logger.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
      }
   }

   private static void objectsToRows(JSONObject data, DataObject userDataObject, Row objRow, Boolean isNew) throws DataAccessException {
      try {
         Row userPermissionRow = userDataObject.getRow(
            "IDMFSalesforceUserPermissions", new Criteria(Column.getColumn("IDMFSalesforceUserPermissions", "UNIQUE_USER_ID"), objRow.get("UNIQUE_ID"), 0)
         );
         Row userPreferenceRow = userDataObject.getRow(
            "IDMFSalesforceUserPreferences", new Criteria(Column.getColumn("IDMFSalesforceUserPreferences", "UNIQUE_USER_ID"), objRow.get("UNIQUE_ID"), 0)
         );
         if (isNew) {
            userPermissionRow = new Row("IDMFSalesforceUserPermissions");
            userPermissionRow.set("UNIQUE_USER_ID", objRow.get("UNIQUE_ID"));
            userPreferenceRow = new Row("IDMFSalesforceUserPreferences");
            userPreferenceRow.set("UNIQUE_USER_ID", objRow.get("UNIQUE_ID"));
         }

         Iterator<String> itr = data.keys();

         while (itr.hasNext()) {
            String key = itr.next();
            JSONObject value = data.getJSONObject(key);
            Object dbValue = value.get("DIRECTORY_COLUMN_VALUE");
            dbValue = dbValue != JSONObject.NULL ? dbValue : null;
            if (objRow.getTableName().equals(value.get("DIRECTORY_TABLE_NAME"))) {
               objRow.set(key, dbValue);
            } else if (userPermissionRow.getTableName().equals(value.get("DIRECTORY_TABLE_NAME"))) {
               userPermissionRow.set(key, dbValue);
            } else if (userPreferenceRow.getTableName().equals(value.get("DIRECTORY_TABLE_NAME"))) {
               userPreferenceRow.set(key, dbValue);
            }
         }

         if (isNew) {
            userDataObject.addRow(userPermissionRow);
            userDataObject.addRow(userPreferenceRow);
         } else {
            userDataObject.updateRow(userPermissionRow);
            userDataObject.updateRow(userPreferenceRow);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }
   }

   public static Criteria getActiveUsersCriteria(Long appConfigId) {
      return new Criteria(Column.getColumn("APFDiscSalesforceUserDetails", "APP_CONFIG_ID"), appConfigId, 0);
   }

   public static void updateLicensedSalesforceUserDetails(Row userRow, JSONObject userObject) {
      convertSalesforceUserAsIDMUser(userRow, userObject);
      IDMUserHandler.updateLicensedUserDetails(userObject);
   }

   public static void convertSalesforceUserAsIDMUser(Row userRow, JSONObject userObject) {
      userObject.put("FIRST_NAME", userRow.get("FIRST_NAME"));
      userObject.put("LAST_NAME", userRow.get("LAST_NAME"));
      userObject.put("DISPLAY_NAME", userRow.get("FULL_NAME"));
   }
}
