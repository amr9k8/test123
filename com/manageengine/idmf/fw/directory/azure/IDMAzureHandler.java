package com.manageengine.idmf.fw.directory.azure;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import com.manageengine.idmf.fw.directory.IDMCloudDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.directory.db.IDMDataHandler;
import com.manageengine.idmf.fw.user.IDMUserHandler;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.joda.time.DateTime;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMAzureHandler {
   private static Logger logger = Logger.getLogger(IDMAzureHandler.class.getName());
   public static final String ACTIVE_DIRECTORY_ENDPOINT_URL = "https://login.microsoftonline.com/";
   public static final String AZURE_AUTH_TOKEN_ID = "AZURE_AUTH_TOKEN_ID";
   public static final String TENANT_ID = "TENANT_ID";
   public static final String AZURE_AUTH_TOKEN = "azure-auth-token";
   public static final String AZURE_ACTIVE_DIRECTORY = "AzureActiveDirectory";
   public static String scopes = null;
   public static final String AZURE_DOMAINS = "AZURE_DOMAINS";
   public static final String AZURE_USERS = "AZURE_USERS";
   public static final String AZURE_USERS_DELTA = "AZURE_USERS_DELTA";
   public static final String AZURE_DELETED_USERS = "AZURE_DELETED_USERS";
   public static final String AZURE_AUTHENTICATION_MANAGED = "Managed";

   public static String createAuthToken(JSONObject data) {
      String id = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         boolean isModify = attributes.optBoolean("IS_MODIFY");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", "AzureActiveDirectory");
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

   public static void verifyTenantID(Long authTokenID) throws BaseStatusCode {
      try {
         Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "TENANT_ID", 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDataStoreParams", keyCrit.and(new Criteria(Column.getColumn("IDMFDataStoreParams", "DATASTORE_ID"), authTokenID, 0)));
         if (dataObject.containsTable("IDMFDataStoreParams")) {
            Row r = dataObject.getFirstRow("IDMFDataStoreParams");
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFDirectoryParams", new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_NAME"), "TENANT_ID", 0));
            if (dataObj.containsTable("IDMFDirectoryParams")) {
               Row row = dataObj.getRow(
                  "IDMFDirectoryParams", new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_VALUE"), r.get("PARAM_VALUE").toString(), 0)
               );
               if (row != null) {
                  throw BaseStatusCode.getBaseStatusCode(1100020);
               }
            }
         }
      } catch (DataAccessException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAuthentication(String datastoreId) throws DataAccessException {
      DataObject dataObject = DBUtil.getDataObject("IDMFDataStore", "UNIQUE_ID", datastoreId);
      JSONObject tokenResponse = null;

      try {
         Row row = dataObject.getFirstRow("IDMFDataStore");
         String refreshToken = row.get("CODE").toString();
         JSONObject directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetailsForTagName(row.get("DATASTORE_TYPE").toString());
         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         IDMCloudDirectory directoryImpl = (IDMCloudDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         JSONObject azureAuthDetails = directoryImpl.getAuthenticationProperties();
         String[] params = new String[]{
            "refresh_token",
            refreshToken,
            "client_id",
            azureAuthDetails.getString("CLIENT_ID"),
            "client_secret",
            azureAuthDetails.getString("CLIENT_SECRET"),
            "scope",
            scopes,
            "grant_type",
            "refresh_token"
         };
         tokenResponse = HttpUtil.postHttpResponse("https://login.microsoftonline.com/common/oauth2/token", params).getContentAsJSONObject();
         scopes = tokenResponse.getString("scope");
         row.set("CODE", tokenResponse.getString("refresh_token"));
         dataObject.updateRow(row);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      return tokenResponse;
   }

   public static void fetchAndUpdateDomains(Long directoryId, Row syncDetailsRow, JSONObject authenticationDetails) {
      Long syncId = (Long)syncDetailsRow.get("SYNC_ID");
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "AZURE_DOMAINS");
         String restApiURL = IDMDirectoryHandler.getRestApiURL("AZURE_DOMAINS", headers, params);
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authenticationDetails.getString("access_token"), null);
         DataObject domainsDataObject = persistence.get("O365Domains", new Criteria(Column.getColumn("O365Domains", "DIRECTORY_ID"), directoryId, 0));
         if (httpResponse.isSuccess()) {
            JSONObject domainsResponse = httpResponse.getContentAsJSONObject();
            JSONArray domains = domainsResponse.getJSONArray("value");

            for (int i = 0; i < domains.length(); i++) {
               JSONObject domain = domains.getJSONObject(i);
               JSONObject domainData = IDMDataHandler.objectToColumnJSONObject(domain, columnDataDetails);
               Row row = domainsDataObject.getRow(
                  "O365Domains",
                  new Criteria(Column.getColumn("O365Domains", "DOMAIN_NAME"), domainData.getJSONObject("DOMAIN_NAME").get("DIRECTORY_COLUMN_VALUE"), 0)
               );
               Row domainRow = row == null ? new Row("O365Domains") : row;
               domainRow.set("SYNC_ID", syncId);
               IDMDirectoryHandler.objectsToRows(domainData, domainRow);
               if (row == null) {
                  domainRow.set("DIRECTORY_ID", directoryId);
                  domainsDataObject.addRow(domainRow);
               } else {
                  domainsDataObject.updateRow(domainRow);
               }
            }

            persistence.update(domainsDataObject);
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
            handleSyncFailure(syncDetailsRow, httpResponse.getContentAsJSONObject());
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      }
   }

   public static void addOrUpdateUserData(
      Long directoryId, Row syncDetailsRow, Long scheduleId, JSONObject authenticationDetails, Boolean isDeltaSync, String refreshTokenId
   ) {
      try {
         Long syncId = (Long)syncDetailsRow.get("SYNC_ID");
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria deltaCriteria = new Criteria(new Column("IDMFDirectoryDeltaTokens", "DIRECTORY_ID"), directoryId, 0);
         DataObject deltaDO = persistence.get(
            "IDMFDirectoryDeltaTokens",
            deltaCriteria.and(new Criteria(new Column("IDMFDirectoryDeltaTokens", "SYNC_REPORTS_TYPE"), IDMDirectoryHandler.SYNC_REPORTS_TYPE.AZURE_USERS, 0))
         );
         Row deltaRow = new Row("IDMFDirectoryDeltaTokens");
         if (deltaDO.containsTable("IDMFDirectoryDeltaTokens")) {
            deltaRow = deltaDO.getFirstRow("IDMFDirectoryDeltaTokens");
         }

         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "AZURE_USERS");
         String usersSkipToken = null;
         ArrayList<String> params = new ArrayList<>();
         JSONObject headers = new JSONObject();
         String restApiName = isDeltaSync ? "AZURE_USERS_DELTA" : "AZURE_USERS";
         JSONObject domains = getAADDomainObject(directoryId);
         String restApiURL = IDMDirectoryHandler.getRestApiURL(restApiName, headers, params);
         URL baseURL = new URL(restApiURL);
         if (isDeltaSync && deltaDO.containsTable("IDMFDirectoryDeltaTokens")) {
            params.add("$deltatoken");
            params.add((String)deltaRow.get("TOKEN"));
         }

         do {
            HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authenticationDetails.getString("access_token"), headers, params);
            JSONObject respObj = httpResponse.getContentAsJSONObject();
            if (httpResponse.getStatus() == 401 && respObj.has("error")) {
               JSONObject error = respObj.getJSONObject("error");
               if (error.has("message") && error.getString("message").contains("Access token has expired")) {
                  logger.log(Level.INFO, "Access Token expired :: {0}", error.getString("message"));
                  authenticationDetails = getAuthentication(refreshTokenId);
                  continue;
               }
            }

            if (!httpResponse.isSuccess()) {
               logger.log(Level.SEVERE, httpResponse.toString());
               handleSyncFailure(syncDetailsRow, respObj);
               break;
            }

            if (respObj.has("@odata.nextLink")) {
               params = new ArrayList<>();
               URL nextURL = new URL(baseURL, respObj.getString("@odata.nextLink"));
               usersSkipToken = (String)((List)HttpUtil.splitQuery(nextURL).get("$skiptoken")).get(0);

               for (Entry<String, List<String>> entry : HttpUtil.splitQuery(nextURL).entrySet()) {
                  params.add(entry.getKey());
                  params.add(entry.getValue().get(0));
               }
            } else {
               usersSkipToken = null;
            }

            if (respObj.has("@odata.deltaLink")) {
               URL deltaURL = new URL(baseURL, respObj.getString("@odata.deltaLink"));
               deltaRow.set("SYNC_ID", syncId);
               deltaRow.set("TOKEN", ((List)HttpUtil.splitQuery(deltaURL).get("$deltatoken")).get(0));
               if (deltaDO.containsTable("IDMFDirectoryDeltaTokens")) {
                  deltaDO.updateRow(deltaRow);
               } else {
                  deltaRow.set("DIRECTORY_ID", directoryId);
                  deltaRow.set("SYNC_REPORTS_TYPE", IDMDirectoryHandler.SYNC_REPORTS_TYPE.AZURE_USERS);
                  deltaDO.addRow(deltaRow);
               }

               persistence.update(deltaDO);
            }

            JSONArray users = respObj.getJSONArray("value");
            logger.log(Level.INFO, "Users in this batch :: " + users.length());
            DataObject usersDataObject = getUsersDataObject(users, directoryId);

            for (int i = 0; i < users.length(); i++) {
               JSONObject user = users.getJSONObject(i);

               try {
                  JSONObject additionalData = new JSONObject().put("DOMAINS", domains).put("ROW", user);
                  JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails, additionalData);
                  Row userRow;
                  if (!isDeltaSync) {
                     userRow = new Row("O365Users");
                     userRow.set("SYNC_ID", syncId);
                     userRow.set("DIRECTORY_ID", directoryId);
                     IDMDirectoryHandler.objectsToRows(userData, userRow);
                     usersDataObject.addRow(userRow);
                  } else {
                     Criteria crit = new Criteria(
                        Column.getColumn("O365Users", "OBJECT_ID"), userData.getJSONObject("OBJECT_ID").get("DIRECTORY_COLUMN_VALUE"), 0
                     );
                     crit = crit.and(new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), directoryId, 0));
                     Row row = usersDataObject.getRow("O365Users", crit);
                     userRow = row == null ? new Row("O365Users") : row;
                     userRow.set("SYNC_ID", syncId);
                     IDMDirectoryHandler.objectsToRows(userData, userRow);
                     if (userRow.get("USER_PRINCIPAL_NAME") == null) {
                        continue;
                     }

                     if (row == null) {
                        userRow.set("DIRECTORY_ID", directoryId);
                        usersDataObject.addRow(userRow);
                     } else {
                        usersDataObject.updateRow(userRow);
                     }
                  }

                  if (!(Boolean)userRow.get("IS_DELETED")) {
                     IDMDirectoryUtils.handleSyncedUser(scheduleId, (String)userRow.get("USER_PRINCIPAL_NAME"), (String)userRow.get("DISPLAY_NAME"), userRow);
                  }
               } catch (Exception var30) {
                  logger.log(Level.SEVERE, var30.getMessage(), (Throwable)var30);
               }
            }

            persistence.update(usersDataObject);
         } while (usersSkipToken != null);

         if (!isDeltaSync && !syncDetailsRow.get("SYNC_STATUS").equals(IDMDirectoryHandler.SYNC_STATUS.FAILURE)) {
            fetchAndUpdateDeletedUsers(directoryId, syncDetailsRow, authenticationDetails, domains);
         }
      } catch (Exception var31) {
         logger.log(Level.SEVERE, var31.getMessage(), (Throwable)var31);
      }
   }

   private static JSONObject getAADDomainObject(Long directoryId) {
      JSONObject domainNameVsAttrs = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("O365Domains", "STATUS"), "idmf.domain.column.domain_status.verified", 0);
         crit = crit.and(new Criteria(Column.getColumn("O365Domains", "DIRECTORY_ID"), directoryId, 0));
         DataObject domainsDataObject = CommonUtil.getPersistence(new boolean[0]).get("O365Domains", crit);
         if (!domainsDataObject.isEmpty()) {
            Iterator iterator = domainsDataObject.getRows("O365Domains");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               JSONObject domain = new JSONObject().put("DOMAIN_ID", row.get("UNIQUE_ID"));
               String domainName = ((String)row.get("DOMAIN_NAME")).toLowerCase();
               if (row.get("AUTHENTICATION").toString().equalsIgnoreCase("Managed")) {
                  Object validityPeriod = row.get("EXPIRE_DAYS");
                  if (validityPeriod == null) {
                     while (domainName.contains(".")) {
                        domainName = domainName.substring(domainName.indexOf(".") + 1);
                        Row domainsRow = domainsDataObject.getRow("O365Domains", new Criteria(Column.getColumn("O365Domains", "DOMAIN_NAME"), domainName, 0));
                        if (domainsRow != null && domainsRow.get("EXPIRE_DAYS") != null) {
                           domain.put("EXPIRE_DAYS", domainsRow.get("EXPIRE_DAYS"));
                           break;
                        }
                     }
                  } else {
                     domain.put("EXPIRE_DAYS", validityPeriod);
                  }
               }

               domainNameVsAttrs.put(((String)row.get("DOMAIN_NAME")).toLowerCase(), domain);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error in getting AAD Domain Object :: " + var10.getMessage(), (Throwable)var10);
      }

      return domainNameVsAttrs;
   }

   private static void fetchAndUpdateDeletedUsers(Long directoryId, Row syncDetailsRow, JSONObject authenticationDetails, JSONObject domains) {
      Long syncId = (Long)syncDetailsRow.get("SYNC_ID");
      DataObject usersDataObject = new WritableDataObject();
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();

      try {
         String restApiURL = IDMDirectoryHandler.getRestApiURL("AZURE_DELETED_USERS", headers, params);
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authenticationDetails.getString("access_token"), headers, params);
         if (httpResponse.isSuccess()) {
            DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "AZURE_USERS");
            JSONObject respObj = httpResponse.getContentAsJSONObject();
            JSONArray users = respObj.getJSONArray("value");

            for (int i = 0; i < users.length(); i++) {
               JSONObject user = users.getJSONObject(i);
               JSONObject additionalData = new JSONObject().put("DOMAINS", domains).put("ROW", user);
               JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails, additionalData);
               Row userRow = new Row("O365Users");
               userRow.set("SYNC_ID", syncId);
               userRow.set("DIRECTORY_ID", directoryId);
               userRow.set("IS_DELETED", true);
               IDMDirectoryHandler.objectsToRows(userData, userRow);
               usersDataObject.addRow(userRow);
            }

            CommonUtil.getPersistence(new boolean[0]).update(usersDataObject);
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
            handleSyncFailure(syncDetailsRow, httpResponse.getContentAsJSONObject());
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      }
   }

   public static void handleSyncFailure(Row syncDetailsRow, JSONObject respObj) throws JSONException {
      if (respObj.has("error")) {
         JSONObject error = respObj.getJSONObject("error");
         if (error.has("message")) {
            JSONArray errorArray = new JSONArray();
            errorArray.put(error.getString("message"));
            syncDetailsRow.set("SYNC_STATUS_MESSAGE", errorArray.toString());
         }
      }

      syncDetailsRow.set("SYNC_STATUS", IDMDirectoryHandler.SYNC_STATUS.FAILURE);
   }

   public static Criteria getActiveUsersCriteria(Long appConfigId) {
      return getUsersCriteria(appConfigId, false);
   }

   public static Criteria getDeletedUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, true);
   }

   public static Criteria getUsersCriteria(Long appConfigId, Boolean isDeleted) {
      Criteria usersCriteria = new Criteria(Column.getColumn("APFDiscAADUserDetails", "APP_CONFIG_ID"), appConfigId, 0);
      return usersCriteria.and(new Criteria(Column.getColumn("APFDiscAADUserDetails", "IS_DELETED"), isDeleted, 0));
   }

   public static void updateLicensedAzureUserDetails(Row userRow, JSONObject userObject) {
      convertAzureUserAsIDMUser(userRow, userObject);
      IDMUserHandler.updateLicensedUserDetails(userObject);
   }

   public static void convertAzureUserAsIDMUser(Row userRow, JSONObject userObject) {
      userObject.put("FIRST_NAME", userRow.get("FIRST_NAME"));
      userObject.put("LAST_NAME", userRow.get("LAST_NAME"));
      userObject.put("DISPLAY_NAME", userRow.get("DISPLAY_NAME"));
   }

   public static DataObject getUsersDataObject(JSONArray users, Long directoryID) throws DataAccessException {
      ArrayList<Object> objectGuidList = new ArrayList<>();

      for (int i = 0; i < users.length(); i++) {
         JSONObject userDetails = users.getJSONObject(i);
         objectGuidList.add(userDetails.get("id"));
      }

      Object[] objectIDs = objectGuidList.toArray(new String[objectGuidList.size()]);
      Criteria criteria = new Criteria(Column.getColumn("O365Users", "OBJECT_ID"), objectIDs, 8);
      criteria = criteria.and(new Criteria(Column.getColumn("O365Users", "DIRECTORY_ID"), directoryID, 0));
      DataObject usersDataObject = CommonUtil.getPersistence(new boolean[0]).get("O365Users", criteria);
      if (!usersDataObject.containsTable("O365Users")) {
         usersDataObject = new WritableDataObject();
      }

      return usersDataObject;
   }

   public static Object getAADPasswordExpiryDate(Object dataValue, JSONObject additionalData) throws Exception {
      if (dataValue != null && additionalData != null && !((String)dataValue).isEmpty()) {
         JSONObject domains = additionalData.getJSONObject("DOMAINS");
         JSONObject rowObject = additionalData.getJSONObject("ROW");
         String upn = rowObject.optString("userPrincipalName", null);
         String domain = upn.substring(upn.indexOf("@") + 1).toLowerCase();
         int pwdExpiresIn = domains.getJSONObject(domain).optInt("PWD_EXPIRE_DAYS");
         if (pwdExpiresIn != 0 && pwdExpiresIn < Integer.MAX_VALUE) {
            DateTime date = DateTime.parse((String)dataValue);
            long timeLong = date.toDate().getTime() + TimeUnit.DAYS.toMillis(pwdExpiresIn);
            if (timeLong > 0L) {
               return timeLong;
            }
         }
      }

      return JSONObject.NULL;
   }
}
