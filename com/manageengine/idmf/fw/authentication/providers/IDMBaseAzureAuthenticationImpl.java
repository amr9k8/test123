package com.manageengine.idmf.fw.authentication.providers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationHandler;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationUtil;
import com.manageengine.idmf.fw.authentication.IDMBaseAuthenticationImpl;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMBaseAzureAuthenticationImpl extends IDMBaseAuthenticationImpl {
   private static Logger logger = Logger.getLogger(IDMBaseAzureAuthenticationImpl.class.getName());
   public static final String TAG_NAME = "AzureActiveDirectory";
   public static final String AZURE_OAUTH_GRANT_URL = "common/oauth2/authorize";
   public static final String AZURE_OAUTH_TOKEN_URL = "common/oauth2/token";
   public static final String AZURE_USER_ENDPOINT_URL = "https://graph.microsoft.com/v1.0/me/";

   @Override
   public String getTagName() throws Exception {
      return "AzureActiveDirectory";
   }

   @Override
   public JSONObject getUserDirectories(long directoryId, String loginName) {
      try {
         String smtp = "[\"SMTP:" + loginName + "\"]";
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryTypes");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria azureUserCriteria = new Criteria(Column.getColumn("APFDiscAADUserDetails", "USER_PRINCIPAL_NAME"), loginName, 0, false)
            .or(new Criteria(Column.getColumn("APFDiscAADUserDetails", "PROXY_ADDRESSES"), smtp, 0, false));
         SelectQuery apfDirectoryQuery = DBUtil.getJoinQuery("APFDiscAADUserDetails", "APFAppConfig", "APP_CONFIG_ID", "APP_CONFIG_ID", 2, azureUserCriteria);
         apfDirectoryQuery.addSelectColumn(Column.getColumn("APFDiscAADUserDetails", "UNIQUE_ID"));
         apfDirectoryQuery.addSelectColumn(Column.getColumn("APFAppConfig", "APP_CONFIG_ID"));
         apfDirectoryQuery.addSelectColumn(Column.getColumn("APFAppConfig", "APP_CONFIG_NAME"));
         DataObject apfDirectoryDetailsObject = CommonUtil.getPersistence(new boolean[0]).get(apfDirectoryQuery);
         SelectQuery directoryQuery = QueryConstructor.get(
            tablesList, isLeftJoins, new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_ID"), directoryId, 0)
         );
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(directoryQuery);
         if (directoriesDO != null
            && !directoriesDO.isEmpty()
            && directoriesDO.containsTable("IDMFDirectories")
            && apfDirectoryDetailsObject != null
            && !apfDirectoryDetailsObject.isEmpty()
            && apfDirectoryDetailsObject.containsTable("APFAppConfig")) {
            JSONObject directory = null;
            Row idmfDirectoryRow = directoriesDO.getFirstRow("IDMFDirectories");
            Row apfDirectoryRow = apfDirectoryDetailsObject.getFirstRow("APFAppConfig");
            if (Objects.equals(idmfDirectoryRow.get("DIRECTORY_NAME"), apfDirectoryRow.get("APP_CONFIG_NAME"))) {
               directory = new JSONObject();
               JSONObject directoryRow = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(idmfDirectoryRow);
               directory.put("DIRECTORY_ID", directoryRow.getLong("DIRECTORY_ID"));
               directory.put("DIRECTORY_NAME", directoryRow.getString("DIRECTORY_NAME"));
            }

            return directory;
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
      }

      return null;
   }

   @Override
   public String requestAuthorization(JSONObject authenticatorDetails) {
      try {
         DataObject dataObject = new WritableDataObject();
         Row row = new Row("IDMFDataStore");
         row.set("DATASTORE_TYPE", authenticatorDetails.getString("TAG_NAME"));
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         JSONObject azureAuthDetails = this.getAuthenticationProperties();
         azureAuthDetails.put("DATASTORE_ID", row.get("UNIQUE_ID"));
         azureAuthDetails.put("LOGINNAME", authenticatorDetails.getString("loginName"));
         JSONObject datastoreParams = new JSONObject().put("USERNAME", authenticatorDetails.getString("loginName"));
         if (authenticatorDetails.has("RELAY_STATE")) {
            datastoreParams.put("RELAY_STATE", authenticatorDetails.getString("RELAY_STATE"));
         }

         if (authenticatorDetails.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
            datastoreParams.put("DIRECTORY_ID", authenticatorDetails.getLong("DIRECTORY_ID"));
            datastoreParams.put("AUTHENTICATOR_DETAILS_ID", authenticatorDetails.getLong("UNIQUE_ID"));
            JSONObject var6 = authenticatorDetails.optJSONObject("directoryDetails");
         }

         IDMDirectoryHandler.updateDataStoreParams((Long)row.get("UNIQUE_ID"), datastoreParams);
         return this.getAuthorizationURL(azureAuthDetails);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
         return null;
      }
   }

   public String getAuthorizationURL(JSONObject urlDetails) throws Exception {
      String id = urlDetails.getLong("DATASTORE_ID") + "-" + urlDetails.getString("LOGINNAME");
      String loginUrl = "https://login.microsoftonline.com/";

      try {
         return IDMDirectoryUtils.getAuthorizationUrl(
            loginUrl,
            "common/oauth2/authorize",
            urlDetails.getString("CLIENT_ID"),
            URLEncoder.encode(id, "UTF-8"),
            null,
            null,
            urlDetails.getString("REDIRECT_URI")
         );
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   @Override
   public JSONObject getAuthenticationProperties() throws Exception {
      throw new Exception("getAuthenticationPropeties method must be defined in product Impl Class");
   }

   @Override
   public JSONObject handleAuthorization(JSONObject request) {
      JSONObject response = new JSONObject();
      String errorString = null;
      String accessToken = null;

      try {
         String id = request.getString("state");
         String code = request.optString("code", null);
         String error = request.optString("error", null);
         DataObject dataObject = IDMDirectoryHandler.getDataStoreDataObject(id);
         if (dataObject.containsTable("IDMFDataStore")) {
            Row r = dataObject.getFirstRow("IDMFDataStore");
            if (r.get("CODE") == null) {
               r.set("CODE", code);
               dataObject.updateRow(r);
               CommonUtil.getPersistence(new boolean[0]).update(dataObject);
            } else {
               errorString = "code_already_used";
            }

            String TAG_NAME = r.get("DATASTORE_TYPE").toString();
            JSONObject authTokenAttrs = new JSONObject();
            if (errorString == null) {
               Iterator<Row> pit = dataObject.getRows("IDMFDataStoreParams");

               while (pit.hasNext()) {
                  Row pr = pit.next();
                  authTokenAttrs.put((String)pr.get("PARAM_NAME"), pr.get("PARAM_VALUE"));
               }

               if (code != null) {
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
                     accessToken = tokenResponse.getString("access_token");
                  } catch (Exception var18) {
                     logger.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
                  }
               } else if (error.equals("access_denied")) {
                  errorString = BaseStatusCode.getBaseStatusCode(1100030).getDisplayText();
               } else {
                  errorString = error;
               }
            }

            boolean status = errorString == null || errorString.trim().length() == 0;
            response.put("IS_AUTHENTICATED", status);
            boolean isUserAccMatched = false;
            IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
            JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(TAG_NAME);
            if (status) {
               if (providerDetails.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
                  isUserAccMatched = this.verifyAuthenticatedDirectoryUser(
                     authTokenAttrs.getLong("DIRECTORY_ID"), authTokenAttrs.getString("USERNAME"), accessToken, null
                  );
               } else {
                  isUserAccMatched = this.verifyAuthenticatedUser(authTokenAttrs.getString("USERNAME"), accessToken, null);
               }

               response.put("VALID_USER", isUserAccMatched);
               if (isUserAccMatched) {
                  response.put("hasRedirection", true);
                  response.put("hasResponseRedirection", true);
                  JSONObject userDetails = new JSONObject();
                  userDetails.put("loginName", authTokenAttrs.getString("USERNAME"));
                  JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(
                     authTokenAttrs.getLong("DIRECTORY_ID"), "AzureActiveDirectory"
                  );
                  userDetails.put("authenticatorID", authenticatorDetails.getLong("UNIQUE_ID"));
                  idmAuthenticationAdapter.generateResponse(userDetails, response);
                  if (authTokenAttrs.has("RELAY_STATE") && response.has("hasSamlFormRedirection")) {
                     response.put("RELAY_STATE", authTokenAttrs.getString("RELAY_STATE"));
                  }
               } else {
                  status = false;
                  errorString = "idmf.login.exception.user_not_match";
               }
            }

            JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(authTokenAttrs.getLong("DIRECTORY_ID"), this.getTagName());
            JSONObject auditProps = IDMAuthenticationUtil.getLoginAuditProps(
               authenticatorDetails.getLong("UNIQUE_ID"), status, authTokenAttrs.getString("USERNAME"), "idmf.login.remark.oauth_grant", errorString
            );
            response.put("LOGIN_AUDIT_PROPS", auditProps);
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
      }

      return response;
   }

   @Override
   public boolean verifyAuthenticatedDirectoryUser(Long appConfigId, String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         String smtp = "[\"SMTP:" + username + "\"]";
         Criteria userCriteria = new Criteria(Column.getColumn("APFDiscAADUserDetails", "USER_PRINCIPAL_NAME"), username, 0, false)
            .and(new Criteria(Column.getColumn("APFDiscAADUserDetails", "IS_DELETED"), false, 0))
            .or(new Criteria(Column.getColumn("APFDiscAADUserDetails", "PROXY_ADDRESSES"), smtp, 0, false));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("APFDiscAADUserDetails", userCriteria);
         String userID = null;
         if (dataObject.containsTable("APFDiscAADUserDetails")) {
            Row r = dataObject.getFirstRow("APFDiscAADUserDetails");
            userID = String.valueOf(r.get("OBJECT_ID"));
         }

         JSONObject userDetails = IDMDirectoryUtils.executeGet("https://graph.microsoft.com/v1.0/me/", accessToken, null).getContentAsJSONObject();
         String azureUserId = null;
         if (userDetails.has("id") && userDetails.optString("id").trim().length() > 0) {
            azureUserId = userDetails.getString("id");
         }

         result = userID.equals(azureUserId);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return result;
   }

   @Override
   public boolean verifyAuthenticatedUser(String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         JSONObject userDetails = IDMDirectoryUtils.executeGet("https://graph.microsoft.com/v1.0/me/", accessToken, null).getContentAsJSONObject();
         if (userDetails.has("userPrincipalName") && userDetails.getString("userPrincipalName").trim().length() > 0) {
            result = username.equals(userDetails.getString("userPrincipalName"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return result;
   }
}
