package com.manageengine.idmf.fw.directory.gsuite;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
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
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMGSuiteHandler {
   private static Logger logger = Logger.getLogger(IDMGSuiteHandler.class.getName());
   public static final String GSUITE_DIRECTORY_AUTH_URL = "https://accounts.google.com/o/oauth2/";
   public static final String GSUITE_AUTH_TOKEN_ID = "GSUITE_AUTH_TOKEN_ID";
   public static final String GSUITE_AUTH_TOKEN = "gsuite-auth-token";
   public static final String HOST_DOMAIN = "HOST_DOMAIN";
   public static final String GSUITE = "GSuite";
   public static final String DIRECTORY_NAME = "DIRECTORY_NAME";
   public static final String GSUITE_DOMAINS = "GSUITE_DOMAINS";
   public static final String GSUITE_USERS = "GSUITE_USERS";
   public static final String GSUITE_DELETED_USERS = "GSUITE_DELETED_USERS";
   public static final String GSUITE_OU = "GSUITE_OU";
   public static final String GSUITE_BASE_OU = "GSUITE_BASE_OU";
   private static IDMGSuiteHandler instance = null;

   public static synchronized IDMGSuiteHandler getInstance() {
      if (instance == null) {
         instance = new IDMGSuiteHandler();
      }

      return instance;
   }

   public static String createAuthToken(JSONObject data) {
      String id = null;

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         boolean isModify = attributes.optBoolean("IS_MODIFY");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", "GSuite");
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

   public static void verifyHostDomain(Long authTokenID) throws BaseStatusCode {
      try {
         Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), "HOST_DOMAIN", 0);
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
                  throw BaseStatusCode.getBaseStatusCode(1100120);
               }
            }
         }
      } catch (DataAccessException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAuthentication(String datastoreId) throws DataAccessException {
      DataObject dataObject = DBUtil.getDataObject("IDMFDataStore", "UNIQUE_ID", datastoreId);
      String refreshToken = null;
      JSONObject result = null;

      try {
         Row row = dataObject.getFirstRow("IDMFDataStore");
         refreshToken = row.get("CODE").toString();
         JSONObject directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetailsForTagName(row.get("DATASTORE_TYPE").toString());
         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         IDMCloudDirectory directoryImpl = (IDMCloudDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         JSONObject gsuiteAuthDetails = directoryImpl.getAuthenticationProperties();
         String[] params = new String[]{
            "refresh_token",
            refreshToken,
            "client_id",
            gsuiteAuthDetails.getString("CLIENT_ID"),
            "client_secret",
            gsuiteAuthDetails.getString("CLIENT_SECRET"),
            "grant_type",
            "refresh_token"
         };
         result = IDMDirectoryUtils.executePost("https://accounts.google.com/o/oauth2/", "token", params).getContentAsJSONObject();
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      return result;
   }

   public static void fetchAndUpdateDomains(Long directoryId, Long syncId, JSONObject authentication) {
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "GSUITE_DOMAINS");
         String restApiURL = IDMDirectoryHandler.getRestApiURL("GSUITE_DOMAINS", headers, params);
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), null);
         DataObject domainsDataObject = persistence.get(
            "IDMFGSuiteDomains", new Criteria(Column.getColumn("IDMFGSuiteDomains", "DIRECTORY_ID"), directoryId, 0)
         );
         if (httpResponse.isSuccess()) {
            JSONObject domainsResponse = httpResponse.getContentAsJSONObject();
            JSONArray domains = domainsResponse.getJSONArray("domains");

            for (int i = 0; i < domains.length(); i++) {
               JSONObject domain = domains.getJSONObject(i);
               JSONObject domainData = IDMDataHandler.objectToColumnJSONObject(domain, columnDataDetails);
               Row row = domainsDataObject.getRow(
                  "IDMFGSuiteDomains",
                  new Criteria(Column.getColumn("IDMFGSuiteDomains", "DOMAIN_NAME"), domainData.getJSONObject("DOMAIN_NAME").get("DIRECTORY_COLUMN_VALUE"), 0)
               );
               Row domainRow = row == null ? new Row("IDMFGSuiteDomains") : row;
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
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }
   }

   public static void addOrUpdateOUDetails(Long directoryId, Long syncId, JSONObject authentication) {
      try {
         ArrayList<String> params = new ArrayList<>();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         JSONObject headers = new JSONObject();
         String restApiURL = IDMDirectoryHandler.getRestApiURL("GSUITE_OU", headers, params);
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), null, params);
         if (httpResponse.isSuccess()) {
            JSONObject ouResponse = httpResponse.getContentAsJSONObject();
            JSONArray ouDetails = ouResponse.optJSONArray("organizationUnits");
            if (ouResponse.has("error")) {
               throw new Exception(ouResponse.optString("message", "General error occurred while fetching OU Details"));
            }

            DataObject ouDetailsDObj = persistence.get(
               "IDMFGSuiteOUDetails", new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "DIRECTORY_ID"), directoryId, 0)
            );
            if (ouDetails == null) {
               Criteria ouDelCrit = new Criteria(new Column("IDMFGSuiteOUDetails", "DIRECTORY_ID"), directoryId, 0);
               ouDelCrit = ouDelCrit.and(new Criteria(new Column("IDMFGSuiteOUDetails", "OU_PATH"), "/", 1));
               ouDetailsDObj.deleteRows("IDMFGSuiteOUDetails", ouDelCrit);
               populateDefaultRootOU(directoryId, syncId);
            } else {
               Set<String> ouIDs = new HashSet<>();
               String parentOUId = null;
               DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "GSUITE_OU");

               for (int i = 0; i < ouDetails.length(); i++) {
                  JSONObject respOUObj = ouDetails.getJSONObject(i);
                  JSONObject ouData = IDMDataHandler.objectToColumnJSONObject(respOUObj, columnDataDetails);
                  ouIDs.add(respOUObj.getString("orgUnitId"));
                  Row row = ouDetailsDObj.getRow(
                     "IDMFGSuiteOUDetails", new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "OU_ID"), respOUObj.get("orgUnitId"), 0)
                  );
                  Row ouObjRow = row == null ? new Row("IDMFGSuiteOUDetails") : row;
                  if (respOUObj.optString("parentOrgUnitPath").equals("/")) {
                     parentOUId = respOUObj.getString("parentOrgUnitId");
                  }

                  if (row == null || !ouObjRow.get("ETAG").toString().equals(respOUObj.getString("etag"))) {
                     ouObjRow.set("SYNC_ID", syncId);
                     IDMDirectoryHandler.objectsToRows(ouData, ouObjRow);
                     if (row == null) {
                        ouObjRow.set("DIRECTORY_ID", directoryId);
                        ouDetailsDObj.addRow(ouObjRow);
                     } else {
                        ouDetailsDObj.updateRow(ouObjRow);
                     }
                  }
               }

               fetchAndUpdateRootOUDetails(directoryId, syncId, authentication, parentOUId);
               Row updatedRootOURow = DBUtil.getRowFromTable("IDMFGSuiteOUDetails", constructRootOUCriteria(directoryId));
               ouIDs.add(updatedRootOURow.get("OU_ID").toString());
               ouDetailsDObj.deleteRows("IDMFGSuiteOUDetails", new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "OU_ID"), ouIDs.toArray(), 9));
            }

            persistence.update(ouDetailsDObj);
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Error occurred while fetching GSuite OU Details :: ", (Throwable)var19);
      }
   }

   private static void fetchAndUpdateRootOUDetails(Long directoryId, Long syncId, JSONObject authentication, String parentOUId) {
      try {
         ArrayList<String> params = new ArrayList<>();
         JSONObject headers = new JSONObject();
         String restApiURL = IDMDirectoryHandler.getRestApiURL("GSUITE_BASE_OU", headers, params);
         restApiURL = restApiURL + "/" + parentOUId;
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), null);
         if (httpResponse.isSuccess()) {
            Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
            DataObject rootOUDetailsDObj = persistence.get("IDMFGSuiteOUDetails", constructRootOUCriteria(directoryId));
            DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "GSUITE_OU");
            JSONObject respOUObj = httpResponse.getContentAsJSONObject();
            JSONObject ouData = IDMDataHandler.objectToColumnJSONObject(respOUObj, columnDataDetails);
            Row ouObjRow = !rootOUDetailsDObj.isEmpty() ? rootOUDetailsDObj.getFirstRow("IDMFGSuiteOUDetails") : new Row("IDMFGSuiteOUDetails");
            if (ouObjRow.get("ETAG") != null && ouObjRow.get("ETAG").toString().equals(respOUObj.getString("etag"))) {
               return;
            }

            ouObjRow.set("SYNC_ID", syncId);
            IDMDirectoryHandler.objectsToRows(ouData, ouObjRow);
            if (rootOUDetailsDObj.isEmpty()) {
               ouObjRow.set("DIRECTORY_ID", directoryId);
               ouObjRow.set("IS_ROOT_OU", true);
               rootOUDetailsDObj.addRow(ouObjRow);
            } else {
               rootOUDetailsDObj.updateRow(ouObjRow);
            }

            persistence.update(rootOUDetailsDObj);
         } else {
            populateDefaultRootOU(directoryId, syncId);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Error occurred while fetching GSuite base OU Details :: ", (Throwable)var14);
      }
   }

   private static void populateDefaultRootOU(Long directoryId, Long syncId) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject rootOUDetDObj = persistence.get("IDMFGSuiteOUDetails", constructRootOUCriteria(directoryId));
         Criteria primaryDomainCrit = new Criteria(Column.getColumn("IDMFGSuiteDomains", "IS_PRIMARY"), true, 0);
         primaryDomainCrit = primaryDomainCrit.and(new Criteria(Column.getColumn("IDMFGSuiteDomains", "DIRECTORY_ID"), directoryId, 0));
         Row primaryDomainRow = DBUtil.getRowFromTable("IDMFGSuiteDomains", primaryDomainCrit);
         String primaryDomain = primaryDomainRow.get("DOMAIN_NAME").toString();
         String etag = AuthUtil.getEncryptedPassword(primaryDomain, "", "MD5");
         Row ouRow = rootOUDetDObj.isEmpty() ? new Row("IDMFGSuiteOUDetails") : rootOUDetDObj.getFirstRow("IDMFGSuiteOUDetails");
         ouRow.set("SYNC_ID", syncId);
         ouRow.set("OU_NAME", primaryDomain);
         ouRow.set("ETAG", etag);
         if (rootOUDetDObj.isEmpty()) {
            ouRow.set("DIRECTORY_ID", directoryId);
            ouRow.set("OU_PATH", "/");
            ouRow.set("IS_ROOT_OU", true);
            rootOUDetDObj.addRow(ouRow);
         } else {
            ouRow.set("DESCRIPTION", null);
            ouRow.set("OU_ID", null);
            rootOUDetDObj.updateRow(ouRow);
         }

         persistence.update(rootOUDetDObj);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error occurred while default populating GSuite base OU Details :: ", (Throwable)var9);
      }
   }

   private static Criteria constructRootOUCriteria(Long directoryId) {
      Criteria rootOUCrit = new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "OU_PATH"), "/", 0);
      return rootOUCrit.and(new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "DIRECTORY_ID"), directoryId, 0));
   }

   private static void fetchAndUpdateDeletedUsers(DataObject usersDataObject, Long directoryId, Long syncId, JSONObject authentication) {
      ArrayList<String> params = new ArrayList<>();
      JSONObject headers = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         String restApiURL = IDMDirectoryHandler.getRestApiURL("GSUITE_DELETED_USERS", headers, params);
         HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), headers, params);
         if (httpResponse.isSuccess()) {
            DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "GSUITE_USERS");
            JSONObject respObj = httpResponse.getContentAsJSONObject();
            if (respObj.has("users")) {
               JSONArray users = respObj.getJSONArray("users");

               for (int i = 0; i < users.length(); i++) {
                  JSONObject user = users.getJSONObject(i);
                  JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails);
                  Row row = usersDataObject.getRow(
                     "IDMFGSuiteUsers",
                     new Criteria(new Column("IDMFGSuiteUsers", "USER_ID"), userData.getJSONObject("USER_ID").get("DIRECTORY_COLUMN_VALUE"), 0)
                  );
                  Row userRow = row == null ? new Row("IDMFGSuiteUsers") : row;
                  userRow.set("SYNC_ID", syncId);
                  userRow.set("DIRECTORY_ID", directoryId);
                  if (row == null) {
                     objectsToRows(userData, usersDataObject, userRow);
                     usersDataObject.addRow(userRow);
                  } else {
                     usersDataObject.deleteRows(
                        "IDMFGSuiteUsersMultiProps", new Criteria(new Column("IDMFGSuiteUsersMultiProps", "UNIQUE_USER_ID"), userRow.get("UNIQUE_ID"), 0)
                     );
                     persistence.update(usersDataObject);
                     objectsToRows(userData, usersDataObject, userRow);
                     usersDataObject.updateRow(userRow);
                  }
               }

               persistence.update(usersDataObject);
            }
         } else {
            logger.log(Level.SEVERE, httpResponse.toString());
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }
   }

   public static void addOrUpdateUserData(Long directoryId, Long syncId, Long scheduleId, JSONObject authentication, Boolean isDeltaSync) {
      try {
         String usersPageToken = null;
         String nextETag = null;
         ArrayList<String> params = new ArrayList<>();
         JSONObject headers = new JSONObject();
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject columnDataDetails = DBUtil.getDataObject("IDMFDirectoryColumnsDetails", "DIRECTORY_SYNC_NAME", "GSUITE_USERS");
         SelectQuery usersQuery = new SelectQueryImpl(Table.getTable("IDMFGSuiteUsers"));
         usersQuery.addJoin(new Join("IDMFGSuiteUsers", "IDMFGSuiteUsersMultiProps", new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_USER_ID"}, 1));
         usersQuery.setCriteria(new Criteria(Column.getColumn("IDMFGSuiteUsers", "DIRECTORY_ID"), directoryId, 0));
         usersQuery.addSelectColumn(Column.getColumn("IDMFGSuiteUsers", "*"));
         usersQuery.addSelectColumn(Column.getColumn("IDMFGSuiteUsersMultiProps", "*"));
         DataObject userDataObject = persistence.get(usersQuery);
         String restApiURL = IDMDirectoryHandler.getRestApiURL("GSUITE_USERS", headers, params);
         Criteria eTagCriteria = new Criteria(new Column("IDMFDirectoryDeltaTokens", "DIRECTORY_ID"), directoryId, 0);
         DataObject eTageDO = persistence.get(
            "IDMFDirectoryDeltaTokens",
            eTagCriteria.and(new Criteria(new Column("IDMFDirectoryDeltaTokens", "SYNC_REPORTS_TYPE"), IDMDirectoryHandler.SYNC_REPORTS_TYPE.GSUITE_USERS, 0))
         );
         Row eTagRow = new Row("IDMFDirectoryDeltaTokens");
         if (eTageDO.containsTable("IDMFDirectoryDeltaTokens")) {
            eTagRow = eTageDO.getFirstRow("IDMFDirectoryDeltaTokens");
            headers.put("If-None-Match", eTagRow.get("TOKEN"));
         }

         do {
            HttpResult httpResponse = IDMDirectoryUtils.executeGet(restApiURL, authentication.getString("access_token"), headers, params);
            if (httpResponse.isSuccess()) {
               JSONObject respObj = httpResponse.getContentAsJSONObject();
               if (respObj.has("etag")) {
                  nextETag = respObj.getString("etag");
               }

               if (respObj.has("pageToken")) {
                  if (params.contains("pageToken")) {
                     params.remove("pageToken");
                     params.remove(usersPageToken);
                  }

                  usersPageToken = respObj.getString("pageToken");
                  params.add("pageToken");
                  params.add(usersPageToken);
               } else {
                  usersPageToken = null;
               }

               JSONArray users = respObj.getJSONArray("users");
               WeakHashMap<String, Long> ouPathVsOuUniqueID = new WeakHashMap<>();

               for (int i = 0; i < users.length(); i++) {
                  JSONObject user = users.getJSONObject(i);

                  try {
                     JSONObject userData = IDMDataHandler.objectToColumnJSONObject(user, columnDataDetails);
                     if (user.has("orgUnitPath")) {
                        String orgPath = user.getString("orgUnitPath");
                        if (!ouPathVsOuUniqueID.containsKey(orgPath)) {
                           Criteria ouCrit = new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "OU_PATH"), orgPath, 0);
                           ouCrit = ouCrit.and(new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "DIRECTORY_ID"), directoryId, 0));
                           Row ouRow = DBUtil.getRowFromTable("IDMFGSuiteOUDetails", ouCrit);
                           ouPathVsOuUniqueID.put(orgPath, ouRow != null ? (Long)ouRow.get("ORG_UNIT_ID") : null);
                        }
                     }

                     Row userRow;
                     if (!isDeltaSync) {
                        userRow = new Row("IDMFGSuiteUsers");
                        userRow.set("SYNC_ID", syncId);
                        userRow.set("DIRECTORY_ID", directoryId);
                        userRow.set("OU_ID", ouPathVsOuUniqueID.get(user.optString("orgUnitPath")));
                        objectsToRows(userData, userDataObject, userRow);
                        userDataObject.addRow(userRow);
                     } else {
                        Row row = userDataObject.getRow(
                           "IDMFGSuiteUsers",
                           new Criteria(new Column("IDMFGSuiteUsers", "USER_ID"), userData.getJSONObject("USER_ID").get("DIRECTORY_COLUMN_VALUE"), 0)
                        );
                        if (row != null && row.get("ETAG").equals(user.getString("etag"))) {
                           continue;
                        }

                        userRow = row == null ? new Row("IDMFGSuiteUsers") : row;
                        userRow.set("SYNC_ID", syncId);
                        userRow.set("DIRECTORY_ID", directoryId);
                        userRow.set("OU_ID", ouPathVsOuUniqueID.get(user.optString("orgUnitPath")));
                        if (row == null) {
                           objectsToRows(userData, userDataObject, userRow);
                           userDataObject.addRow(userRow);
                        } else {
                           userDataObject.deleteRows(
                              "IDMFGSuiteUsersMultiProps", new Criteria(new Column("IDMFGSuiteUsersMultiProps", "UNIQUE_USER_ID"), userRow.get("UNIQUE_ID"), 0)
                           );
                           persistence.update(userDataObject);
                           userRow.set("TITLE", null);
                           userRow.set("DEPARTMENT", null);
                           objectsToRows(userData, userDataObject, userRow);
                           userRow.set("DELETION_TIME", null);
                           userDataObject.updateRow(userRow);
                        }
                     }

                     IDMDirectoryUtils.handleSyncedUser(scheduleId, (String)userRow.get("PRIMARY_EMAIL"), (String)userRow.get("FULL_NAME"), userRow);
                  } catch (Exception var28) {
                     logger.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
                  }
               }

               persistence.update(userDataObject);
            } else {
               logger.log(Level.SEVERE, httpResponse.toString());
            }
         } while (usersPageToken != null);

         if (nextETag != null) {
            eTagRow.set("SYNC_ID", syncId);
            eTagRow.set("TOKEN", nextETag);
            if (eTageDO.containsTable("IDMFDirectoryDeltaTokens")) {
               eTageDO.updateRow(eTagRow);
            } else {
               eTagRow.set("DIRECTORY_ID", directoryId);
               eTagRow.set("SYNC_REPORTS_TYPE", IDMDirectoryHandler.SYNC_REPORTS_TYPE.GSUITE_USERS);
               eTageDO.addRow(eTagRow);
            }

            persistence.update(eTageDO);
         }

         fetchAndUpdateDeletedUsers(userDataObject, directoryId, syncId, authentication);
      } catch (Exception var29) {
         logger.log(Level.SEVERE, var29.getMessage(), (Throwable)var29);
      }
   }

   public static void populateUserOUDetails(Long directoryID) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject ouDetailsDObj = DBUtil.getDataObject("IDMFGSuiteOUDetails", "DIRECTORY_ID", directoryID);
         Criteria userDetailsCrit = new Criteria(Column.getColumn("IDMFGSuiteUsers", "DIRECTORY_ID"), directoryID, 0);
         DataObject userDObj = persistence.get("IDMFGSuiteUsers", userDetailsCrit.and(new Criteria(Column.getColumn("IDMFGSuiteUsers", "OU_ID"), null, 0)));
         Iterator<Row> itr = userDObj.getRows("IDMFGSuiteUsers");

         while (itr.hasNext()) {
            Row userRow = itr.next();
            Row ouRow = ouDetailsDObj.getRow(
               "IDMFGSuiteOUDetails", new Criteria(Column.getColumn("IDMFGSuiteOUDetails", "OU_PATH"), userRow.get("ORG_UNIT_PATH"), 0)
            );
            if (ouRow != null) {
               userRow.set("OU_ID", ouRow.get("ORG_UNIT_ID"));
               userDObj.updateRow(userRow);
            }
         }

         persistence.update(userDObj);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Error occurred in populateUserOUDetails", (Throwable)var8);
      }
   }

   private static void objectsToRows(JSONObject data, DataObject userDataObject, Row objRow) throws DataAccessException {
      try {
         Iterator<String> itr = data.keys();

         while (itr.hasNext()) {
            String key = itr.next();
            JSONObject value = data.getJSONObject(key);
            if (value.get("DIRECTORY_COLUMN_VALUE") != JSONObject.NULL) {
               if (objRow.getTableName().equals(value.get("DIRECTORY_TABLE_NAME"))) {
                  objRow.set(key, value.get("DIRECTORY_COLUMN_VALUE"));
               } else {
                  JSONArray paramsArray = new JSONArray(value.getString("DIRECTORY_COLUMN_VALUE"));

                  for (int arr = 0; arr < paramsArray.length(); arr++) {
                     Row paramsRow = new Row("IDMFGSuiteUsersMultiProps");
                     paramsRow.set("UNIQUE_USER_ID", objRow.get("UNIQUE_ID"));
                     paramsRow.set("OBJECT_ARRAY_NAME", value.get("DIRECTORY_COLUMN_NAME"));
                     userDataObject.addRow(paramsRow);
                     Row objValueRow = new Row("IDMFGSuiteUsersMultiPropValues");
                     objValueRow.set("OBJECT_ID", paramsRow.get("OBJECT_ID"));
                     JSONObject objValues = paramsArray.optJSONObject(arr);
                     if (objValues != null) {
                        Iterator<String> paramsItr = objValues.keys();

                        while (paramsItr.hasNext()) {
                           String paramsKey = paramsItr.next();
                           objValueRow.set("KEY", paramsKey);
                           objValueRow.set("VALUE", objValues.get(paramsKey));
                        }
                     } else if (!paramsArray.optString(arr).equals("")) {
                        objValueRow.set("VALUE", paramsArray.getString(arr));
                     }

                     userDataObject.addRow(objValueRow);
                  }
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
      }
   }

   public static Criteria getActiveUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, false);
   }

   public static Criteria getDeletedUsersCriteria(Long directoryID) {
      return getUsersCriteria(directoryID, true);
   }

   public static Criteria getUsersCriteria(Long directoryID, Boolean isDeleted) {
      int comparator = isDeleted ? 1 : 0;
      Criteria usersCriteria = new Criteria(Column.getColumn("IDMFGSuiteUsers", "DIRECTORY_ID"), directoryID, 0);
      return usersCriteria.and(new Criteria(Column.getColumn("IDMFGSuiteUsers", "DELETION_TIME"), null, comparator));
   }

   public static void updateLicensedGSuiteUserDetails(Row userRow, JSONObject userObject) {
      convertGSuiteUserAsIDMUser(userRow, userObject);
      IDMUserHandler.updateLicensedUserDetails(userObject);
   }

   public static void convertGSuiteUserAsIDMUser(Row userRow, JSONObject userObject) {
      userObject.put("FIRST_NAME", userRow.get("GIVEN_NAME"));
      userObject.put("LAST_NAME", userRow.get("FAMILY_NAME"));
      userObject.put("DISPLAY_NAME", userRow.get("FULL_NAME"));
   }
}
