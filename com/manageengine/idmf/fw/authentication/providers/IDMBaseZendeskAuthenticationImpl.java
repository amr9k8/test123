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
import com.manageengine.idmf.fw.directory.zendesk.IDMZendeskHandler;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMBaseZendeskAuthenticationImpl extends IDMBaseAuthenticationImpl {
   private static Logger logger = Logger.getLogger(IDMBaseZendeskAuthenticationImpl.class.getName());
   public static final String TAG_NAME = "Zendesk";
   public static final String ZENDESK_USER_ENDPOINT = "/api/v2/users/me.json";

   @Override
   public String getTagName() throws Exception {
      return "Zendesk";
   }

   @Override
   public JSONObject getUserDirectories(long directoryId, String username) {
      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryTypes");
         tablesList.add("IDMFZendeskUsers");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria zendeskCriteria = username != null && username.trim().length() > 0
            ? new Criteria(Column.getColumn("IDMFZendeskUsers", "EMAIL"), username, 0, false)
            : new Criteria(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"), "Zendesk", 0);
         zendeskCriteria = zendeskCriteria.and(IDMZendeskHandler.getActiveUsersCriteria(directoryId));
         SelectQuery query = QueryConstructor.get(
            tablesList, isLeftJoins, zendeskCriteria.and(new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_ID"), directoryId, 0))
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
         JSONObject salesforceAuthDetails = this.getAuthenticationProperties();
         salesforceAuthDetails.put("DATASTORE_ID", row.get("UNIQUE_ID"));
         salesforceAuthDetails.put("LOGINNAME", authenticatorDetails.getString("loginName"));
         JSONObject datastoreParams = new JSONObject().put("USERNAME", authenticatorDetails.getString("loginName"));
         if (authenticatorDetails.has("RELAY_STATE")) {
            datastoreParams.put("RELAY_STATE", authenticatorDetails.getString("RELAY_STATE"));
         }

         if (authenticatorDetails.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
            datastoreParams.put("DIRECTORY_ID", authenticatorDetails.getLong("DIRECTORY_ID"));
            datastoreParams.put("AUTHENTICATOR_DETAILS_ID", authenticatorDetails.getLong("UNIQUE_ID"));
            JSONObject directoryDetails = authenticatorDetails.getJSONObject("directoryDetails");
            String subDomain = directoryDetails.getString("SUB_DOMAIN").trim().toLowerCase();
            if (subDomain.contains(".zendesk.com")) {
               subDomain = subDomain.substring(0, subDomain.indexOf(".zendesk.com"));
            }

            datastoreParams.put("SUB_DOMAIN", subDomain);
            salesforceAuthDetails.put("SUB_DOMAIN", subDomain);
         }

         IDMDirectoryHandler.updateDataStoreParams((Long)row.get("UNIQUE_ID"), datastoreParams);
         return this.getAuthorizationURL(salesforceAuthDetails);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
         return null;
      }
   }

   public String getAuthorizationURL(JSONObject urlDetails) throws Exception {
      String id = urlDetails.getLong("DATASTORE_ID") + "-" + urlDetails.getString("LOGINNAME");
      String subDomain = urlDetails.getString("SUB_DOMAIN");
      String loginUrl = "https://" + subDomain + ".zendesk.com";
      ArrayList<String> scope = new ArrayList<>();
      scope.add("read");
      return IDMDirectoryUtils.getAuthorizationUrl(
         loginUrl,
         "/oauth/authorizations/new",
         urlDetails.getString("CLIENT_ID"),
         URLEncoder.encode(id, "UTF-8"),
         scope,
         null,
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
      String loginUrl = null;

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
                     JSONObject zendeskAuthDetails = this.getAuthenticationProperties();
                     loginUrl = "https://" + authTokenAttrs.getString("SUB_DOMAIN") + ".zendesk.com";
                     String[] paramsArray = new String[]{
                        "code",
                        code,
                        "client_id",
                        zendeskAuthDetails.getString("CLIENT_ID"),
                        "client_secret",
                        zendeskAuthDetails.getString("CLIENT_SECRET"),
                        "redirect_uri",
                        zendeskAuthDetails.getString("REDIRECT_URI"),
                        "grant_type",
                        "authorization_code"
                     };
                     JSONObject tokenObject = IDMDirectoryUtils.executePost(loginUrl, "/oauth/tokens", paramsArray).getContentAsJSONObject();
                     accessToken = tokenObject.getString("access_token");
                  } catch (Exception var20) {
                     logger.log(Level.SEVERE, var20.getMessage(), (Throwable)var20);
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
            JSONObject providerDetails = IDMAuthenticationHandler.getAuthenticationProviderForTagName(TAG_NAME);
            IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
            if (status) {
               JSONObject extraParams = new JSONObject().put("SUB_DOMAIN", authTokenAttrs.getString("SUB_DOMAIN"));
               if (providerDetails.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
                  isUserAccMatched = this.verifyAuthenticatedDirectoryUser(
                     authTokenAttrs.getLong("DIRECTORY_ID"), authTokenAttrs.getString("USERNAME"), accessToken, extraParams
                  );
               } else {
                  isUserAccMatched = this.verifyAuthenticatedUser(authTokenAttrs.getString("USERNAME"), accessToken, extraParams);
               }

               response.put("VALID_USER", isUserAccMatched);
               if (isUserAccMatched) {
                  response.put("hasRedirection", true);
                  response.put("hasResponseRedirection", true);
                  JSONObject userDetails = new JSONObject();
                  userDetails.put("loginName", authTokenAttrs.getString("USERNAME"));
                  JSONObject authenticatorDetails = IDMAuthenticationHandler.getAuthenticatorDetails(authTokenAttrs.getLong("DIRECTORY_ID"), "Zendesk");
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
      } catch (Exception var21) {
         logger.log(Level.SEVERE, var21.getMessage(), (Throwable)var21);
      }

      return response;
   }

   @Override
   public boolean verifyAuthenticatedDirectoryUser(Long directoryId, String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFZendeskUsers", "DIRECTORY_ID"), directoryId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFZendeskUsers", criteria.and(new Criteria(Column.getColumn("IDMFZendeskUsers", "EMAIL"), username, 0, false)));
         String userID = null;
         if (dataObject.containsTable("IDMFZendeskUsers")) {
            Row r = dataObject.getFirstRow("IDMFZendeskUsers");
            userID = String.valueOf(r.get("USER_ID"));
         }

         String loginUrl = "https://" + extraParams.getString("SUB_DOMAIN") + ".zendesk.com";
         JSONObject userDetails = IDMDirectoryUtils.executeGet(loginUrl + "/api/v2/users/me.json", accessToken, null).getContentAsJSONObject();
         String zendeskUserId = String.valueOf(userDetails.getJSONObject("user").getLong("id"));
         result = userID.equals(zendeskUserId);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return result;
   }

   @Override
   public boolean verifyAuthenticatedUser(String username, String accessToken, JSONObject extraParams) {
      boolean result = false;

      try {
         String loginUrl = "https://" + extraParams.getString("SUB_DOMAIN") + ".zendesk.com";
         JSONObject userDetails = IDMDirectoryUtils.executeGet(loginUrl + "/api/v2/users/me.json", accessToken, null).getContentAsJSONObject();
         if (userDetails.has("email") && userDetails.getString("email").trim().length() > 0) {
            result = username.equals(userDetails.getString("email"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return result;
   }
}
