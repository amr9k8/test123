package com.manageengine.idmf.fw.directory;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.google.api.client.auth.oauth2.AuthorizationCodeRequestUrl;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.client.methods.HttpGet;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMDirectoryUtils {
   private static Logger logger = Logger.getLogger(IDMDirectoryUtils.class.getName());
   public static final String AUTHORIZATION = "Authorization";
   public static final String ACCEPT = "Accept";
   public static final String WILDCARD = "*/*";
   public static final ArrayList<String> CODE_RESPONSE_TYPE = new ArrayList<String>() {
      {
         this.add("code");
      }
   };

   public static String getAuthorizationUrl(
      String loginUrl, String grantUrl, String clientId, String state, ArrayList<String> scope, HashMap<String, String> extraParams, String redirectURL
   ) {
      try {
         AuthorizationCodeRequestUrl authorizationUrl = new AuthorizationCodeRequestUrl(loginUrl + grantUrl, clientId)
            .setResponseTypes(CODE_RESPONSE_TYPE)
            .setRedirectUri(redirectURL)
            .setState(String.valueOf(state));
         if (scope != null) {
            authorizationUrl.setScopes(scope);
         }

         if (extraParams != null) {
            authorizationUrl.putAll(extraParams);
         }

         return authorizationUrl.build();
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage());
         return null;
      }
   }

   public static HttpResult executeGet(String restApiURL, String token, JSONObject headers, ArrayList<String> finalParams) {
      if (finalParams != null && !finalParams.isEmpty()) {
         String[] paramsArray = finalParams.toArray(new String[0]);
         return executeGet(restApiURL, token, headers, paramsArray);
      } else {
         return executeGet(restApiURL, token, headers);
      }
   }

   public static HttpResult executeGet(String restApiURL, String token, JSONObject headers, String... qParams) {
      try {
         if (qParams != null) {
            restApiURL = HttpUtil.constructUrl(restApiURL, qParams);
         }

         HttpGet httpGet = new HttpGet(restApiURL);
         httpGet.setHeader("Authorization", "Bearer " + token);
         httpGet.setHeader("Accept", "*/*");
         if (headers != null) {
            Iterator<String> itr = headers.keys();

            while (itr.hasNext()) {
               String key = itr.next();
               httpGet.setHeader(key, headers.getString(key));
            }
         }

         return HttpUtil.getHttpResponse(httpGet);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         return null;
      }
   }

   public static HttpResult executePost(String loginUrl, String apiEndPoint, String... qParams) {
      try {
         String uri = loginUrl + apiEndPoint;
         return HttpUtil.postHttpResponse(uri, qParams);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static IDMDirectory getDirectoryImplClassForDirectoryId(Long directoryId) throws JSONException, ClassNotFoundException, IllegalAccessException, InstantiationException {
      JSONObject directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeForDirectory(directoryId);
      return (IDMDirectory)Class.forName(directoryTypeInfo.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
   }

   public static IDMDirectory getDirectoryImplClassForDirectoryTypeId(Long directoryTypeId) throws ClassNotFoundException, IllegalAccessException, InstantiationException, DataAccessException {
      Row typeRow = (Row)DBUtil.getRowFromTable("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", directoryTypeId);
      return (IDMDirectory)Class.forName((String)typeRow.get("IMPL_CLASS")).newInstance();
   }

   public static JSONObject addDirectory(JSONObject data) {
      JSONObject response = null;

      try {
         JSONObject relationships = data.getJSONObject("relationships");
         JSONObject directoryTypeInfo = relationships.getJSONObject("directory-type").getJSONObject("data");
         if (!directoryTypeInfo.has("attributes")) {
            directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetails(relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
         }

         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         response = directoryImpl.addDirectory(data);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var6);
      }

      return response;
   }

   public static JSONObject createAuthToken(JSONObject data) {
      JSONObject response = null;

      try {
         JSONObject relationships = data.getJSONObject("relationships");
         JSONObject directoryTypeInfo = relationships.getJSONObject("directory-type").getJSONObject("data");
         if (!directoryTypeInfo.has("attributes")) {
            directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetails(relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
         }

         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         IDMCloudDirectory directoryImpl = (IDMCloudDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         response = directoryImpl.createToken(data);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var6);
      }

      return response;
   }

   public static JSONObject updateDirectory(JSONObject data) {
      JSONObject response = null;

      try {
         JSONObject relationships = data.getJSONObject("relationships");
         JSONObject directoryTypeInfo = relationships.getJSONObject("directory-type").getJSONObject("data");
         if (!directoryTypeInfo.has("attributes")) {
            directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetails(relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
         }

         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         JSONObject oldAttributes = IDMDirectoryHandler.getDirectoryParams(data.getLong("id"));
         data.put("oldAttributes", oldAttributes);
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
         response = directoryImpl.updateDirectory(data);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var7);
      }

      return response;
   }

   public static JSONObject deleteDirectory(JSONObject data) {
      JSONObject response = null;

      try {
         Long providerID = -1L;
         long directoryID = data.getLong("id");
         Row authnRow = (Row)DBUtil.getRowFromTable("IDMFAuthenticatorDetails", "DIRECTORY_ID", directoryID);
         if (authnRow != null) {
            providerID = (Long)authnRow.get("AUTHENTICATOR_ID");
         }

         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
         response = directoryImpl.deleteDirectory(data);
         if (!response.has("errors") && providerID >= 0L) {
            SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFAuthenticatorDetails"));
            query.addSelectColumn(Column.getColumn("IDMFAuthenticatorDetails", "UNIQUE_ID"));
            Criteria authnCrit = new Criteria(Column.getColumn("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerID, 0);
            authnCrit = authnCrit.and(new Criteria(Column.getColumn("IDMFAuthenticatorDetails", "IS_ENABLED"), true, 0));
            query.setCriteria(authnCrit);
            DataObject authObj = CommonUtil.getPersistence(new boolean[0]).get(query);
            if (authObj.size("IDMFAuthenticatorDetails") < 1) {
               IDMAuthenticationHandler.updateAuthenticationProvider(providerID, false);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return response;
   }

   public static JSONObject getDirectoriesUsers(JSONObject request) {
      JSONObject response = null;

      try {
         Row typeRow = (Row)DBUtil.getRowFromTable("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", Long.parseLong(request.getString("SELECTED_DIRECTORY_TYPE")));
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName((String)typeRow.get("IMPL_CLASS")).newInstance();
         response = directoryImpl.getAllUsers((String)typeRow.get("TYPE_DISPLAY_NAME"), request);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static JSONObject getDirectoryMappedUserDetails(Long directoryTypeId, Long loginId, String logonName, ArrayList attributeList) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryTypeId(directoryTypeId);
         response = directoryImpl.getMappedUserDetails(loginId, logonName, attributeList);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return response;
   }

   public static JSONObject updateDirectoryUser(JSONObject request) {
      JSONObject response = new JSONObject();

      try {
         response = IDMAPIFactory.getUserImpl().updateUser(request.getJSONObject("data"));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject enableDisableDirectoryUsers(JSONObject request, String value) {
      JSONObject response = new JSONObject();
      JSONArray errors = new JSONArray();
      StringBuilder remarks = new StringBuilder();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONArray users = request.getJSONArray("USERS");
         Row typeRow = (Row)DBUtil.getRowFromTable("IDMFDirectoryTypes", "TYPE_DISPLAY_NAME", request.getString("DIRECTORY_TYPE_NAME"));
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName((String)typeRow.get("IMPL_CLASS")).newInstance();

         for (int itr = 0; itr < users.length(); itr++) {
            JSONObject user = users.getJSONObject(itr);
            JSONObject data = new JSONObject();
            JSONObject attributes = new JSONObject();
            attributes.put("STATUS", value);
            attributes.put("DIRECTORY_TYPE_NAME", request.getString("DIRECTORY_TYPE_NAME"));
            if (user.has("IDM_USER_ID")) {
               attributes.put("IDM_USER_ID", user.getLong("IDM_USER_ID"));
            }

            data.put("id", user.getLong("ID"));
            data.put("attributes", attributes);
            JSONObject updateUserResponse = IDMAPIFactory.getUserImpl().updateUser(data);
            JSONObject userObj = directoryImpl.getDirectoryUser(user.getLong("ID"));
            if (updateUserResponse.has("errors")) {
               errors.put(
                  JSONAPIUtil.getErrorObject(userObj.getString("DISPLAY_NAME"), updateUserResponse.getJSONArray("errors").getJSONObject(0).getString("detail"))
               );
            } else {
               remarks.append(userObj.getString("DISPLAY_NAME")).append(", ");
            }
         }

         if (errors.length() > 0) {
            String key = value.equals("ACTIVE")
               ? "idmf.directory.users.cannot_enable_users.status_msg"
               : "idmf.directory.users.cannot_disable_users.status_msg";
            errors.put(JSONAPIUtil.getBaseErrorObject(I18N.getInstance().getBundle().getString(key)));
            response.put("errors", errors);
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

            response.put("remarks", remarks.toString());
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
      }

      return response;
   }

   public static void handleSyncedUser(Long syncId, String email, String userName, Row userRow) {
      try {
         Long directoryID = (Long)userRow.get("DIRECTORY_ID");
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            directoryImpl.handleSyncedUser(syncId, email, userName, userRow);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static void assignLicense(Long directoryID, Long scheduleID, JSONArray assignLicenseFilter) {
      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            directoryImpl.assignLicense(directoryID, scheduleID, assignLicenseFilter);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }
   }

   public static JSONObject unassignLicense(Long directoryID, JSONArray unassignLicenseFilter) {
      JSONObject response = new JSONObject();

      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            response = directoryImpl.unassignLicense(directoryID, unassignLicenseFilter);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static JSONObject unassignLicenseToDirectoryUsers(Long directoryID, JSONArray userIDs) {
      JSONObject response = new JSONObject();

      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            response = directoryImpl.unassignLicenseToDirectoryUsers(directoryID, userIDs);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static JSONObject getUnmanagedUsers(JSONObject request) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(Long.parseLong(request.getString("DIRECTORY_ID")));
         response = directoryImpl.getUnmanagedUsers(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject getManagedUnmanagedUsers(JSONObject request) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(Long.parseLong(request.getString("DIRECTORY_ID")));
         response = directoryImpl.getManagedUnmanagedUsers(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject assignLicenseToAllUsers(Long directoryID) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
         response = directoryImpl.assignLicenseToAllUsers(directoryID);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject assignLicenseToUsers(Long directoryID, JSONArray userIDs) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
         response = directoryImpl.assignLicenseToUsers(directoryID, userIDs);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static JSONObject assignLicenseToCSVUsers(Long directoryID, JSONArray emailIDs) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
         response = directoryImpl.assignLicenseToCSVUsers(directoryID, emailIDs);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static JSONObject unassignLicenseToCSVUsers(Long directoryID, JSONArray emailIDs) {
      JSONObject response = null;

      try {
         IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
         response = directoryImpl.unassignLicenseToCSVUsers(directoryID, emailIDs);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return response;
   }

   public static void unassignLicenseToDeletedUsers(Long directoryID) {
      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            directoryImpl.unassignLicenseToDeletedUsers(directoryID);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }

   public static Integer getActiveUsersCount(Long directoryID) {
      Integer activeUsersCount = null;

      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            activeUsersCount = directoryImpl.getActiveUsersCount(directoryID);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return activeUsersCount;
   }

   public static ArrayList<Long> getDirectoryIDS(long directoryTypeID) throws DataAccessException {
      ArrayList<Long> directoryIds = new ArrayList<>();
      DataObject directoriesDO = DBUtil.getDataObject("IDMFDirectories", "DIRECTORY_TYPE_ID", directoryTypeID);
      Iterator<Row> directoriesItr = directoriesDO.getRows("IDMFDirectories");

      while (directoriesItr.hasNext()) {
         Row directoryRow = directoriesItr.next();
         directoryIds.add((Long)directoryRow.get("DIRECTORY_ID"));
      }

      return directoryIds;
   }

   public static String getDirectoryTypeDisplayName(long directoryTypeID) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Row directoryTypeRow = (Row)DBUtil.getRowFromTable("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", directoryTypeID);
      return directoryTypeRow != null ? rb.getString((String)directoryTypeRow.get("TYPE_DISPLAY_NAME")) : null;
   }

   public static JSONObject getDirectoryUser(String loginName, Long directoryID) {
      try {
         if (directoryID != null) {
            IDMDirectory directoryImpl = getDirectoryImplClassForDirectoryId(directoryID);
            return directoryImpl.getDirectoryUser(loginName, directoryID);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return null;
   }
}
