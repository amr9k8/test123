package com.manageengine.idmf.fw.authentication.providers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationHandler;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationUtil;
import com.manageengine.idmf.fw.authentication.IDMBaseAuthenticationImpl;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.directory.gsuite.IDMGSuiteHandler;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMBaseGSuiteAuthenticationImpl extends IDMBaseAuthenticationImpl {
   private static Logger logger = Logger.getLogger(IDMBaseGSuiteAuthenticationImpl.class.getName());
   public static final String TAG_NAME = "GSuite";
   public static final String GOOGLE_USER_ENDPOINT_URL = "https://www.googleapis.com/oauth2/v1/userinfo";

   @Override
   public String getTagName() throws Exception {
      return "GSuite";
   }

   @Override
   public JSONObject getUserDirectories(long directoryId, String username) {
      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryTypes");
         tablesList.add("IDMFGSuiteUsers");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria gsuiteCriteria = username != null && username.trim().length() > 0
            ? new Criteria(Column.getColumn("IDMFGSuiteUsers", "PRIMARY_EMAIL"), username, 0, false)
            : new Criteria(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"), "GSuite", 0);
         gsuiteCriteria = gsuiteCriteria.and(IDMGSuiteHandler.getActiveUsersCriteria(directoryId));
         SelectQuery query = QueryConstructor.get(
            tablesList, isLeftJoins, gsuiteCriteria.and(new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_ID"), directoryId, 0))
         );
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (directoriesDO.containsTable("IDMFDirectories")) {
            Row row = directoriesDO.getFirstRow("IDMFDirectories");
            JSONObject directoryRow = DBUtil.getRowAsJSON(row);
            JSONObject directory = new JSONObject();
            directory.put("DIRECTORY_ID", directoryRow.getLong("DIRECTORY_ID"));
            directory.put("DIRECTORY_NAME", directoryRow.getString("DIRECTORY_NAME"));
            return directory;
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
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
         JSONObject gsuiteAuthDetails = this.getAuthenticationProperties();
         gsuiteAuthDetails.put("DATASTORE_ID", row.get("UNIQUE_ID"));
         gsuiteAuthDetails.put("LOGINNAME", authenticatorDetails.getString("loginName"));
         JSONObject datastoreParams = new JSONObject().put("USERNAME", authenticatorDetails.getString("loginName"));
         if (authenticatorDetails.has("RELAY_STATE")) {
            datastoreParams.put("RELAY_STATE", authenticatorDetails.getString("RELAY_STATE"));
         }

         if (authenticatorDetails.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
            datastoreParams.put("DIRECTORY_ID", authenticatorDetails.getLong("DIRECTORY_ID"));
            datastoreParams.put("AUTHENTICATOR_DETAILS_ID", authenticatorDetails.getLong("UNIQUE_ID"));
            JSONObject var6 = authenticatorDetails.getJSONObject("directoryDetails");
         }

         IDMDirectoryHandler.updateDataStoreParams((Long)row.get("UNIQUE_ID"), datastoreParams);
         return this.getAuthorizationURL(gsuiteAuthDetails);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
         return null;
      }
   }

   public String getAuthorizationURL(JSONObject urlDetails) throws Exception {
      HashMap<String, String> extraParams = new HashMap<>();
      extraParams.put("access_type", "offline");
      extraParams.put("approval_prompt", "force");
      extraParams.put("hd", "*");
      ArrayList<String> SCOPES = new ArrayList<>();
      SCOPES.add("openid");
      SCOPES.add("profile");
      SCOPES.add("email");
      String id = urlDetails.getLong("DATASTORE_ID") + "-" + urlDetails.getString("LOGINNAME");
      return IDMDirectoryUtils.getAuthorizationUrl(
         "https://accounts.google.com/o/oauth2/",
         "auth",
         urlDetails.getString("CLIENT_ID"),
         URLEncoder.encode(id, "UTF-8"),
         SCOPES,
         extraParams,
         urlDetails.getString("REDIRECT_URI")
      );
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
                     JSONObject gsuiteAuthDetails = this.getAuthenticationProperties();
                     String[] queryParams = new String[]{
                        "code",
                        code,
                        "client_id",
                        gsuiteAuthDetails.getString("CLIENT_ID"),
                        "client_secret",
                        gsuiteAuthDetails.getString("CLIENT_SECRET"),
                        "redirect_uri",
                        gsuiteAuthDetails.getString("REDIRECT_URI"),
                        "grant_type",
                        "authorization_code"
                     };
                     JSONObject result = IDMDirectoryUtils.executePost("https://accounts.google.com/o/oauth2/", "token", queryParams).getContentAsJSONObject();
                     accessToken = result.getString("access_token");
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
                  JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(authTokenAttrs.getLong("DIRECTORY_ID"), "GSuite");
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
   public boolean verifyAuthenticatedDirectoryUser(Long directoryId, String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFGSuiteUsers", "DIRECTORY_ID"), directoryId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFGSuiteUsers", criteria.and(new Criteria(Column.getColumn("IDMFGSuiteUsers", "PRIMARY_EMAIL"), username, 0, false)));
         String userID = null;
         if (dataObject.containsTable("IDMFGSuiteUsers")) {
            Row r = dataObject.getFirstRow("IDMFGSuiteUsers");
            userID = String.valueOf(r.get("USER_ID"));
         }

         JSONObject userDetails = IDMDirectoryUtils.executeGet("https://www.googleapis.com/oauth2/v1/userinfo", accessToken, null).getContentAsJSONObject();
         result = userID.equals(userDetails.getString("id"));
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return result;
   }

   @Override
   public boolean verifyAuthenticatedUser(String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         JSONObject userDetails = IDMDirectoryUtils.executeGet("https://www.googleapis.com/oauth2/v1/userinfo", accessToken, null).getContentAsJSONObject();
         if (userDetails.has("email") && userDetails.getString("email").trim().length() > 0) {
            result = username.equals(userDetails.getString("email"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return result;
   }
}
