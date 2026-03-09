package com.manageengine.ads.fw.common.credentials.handler.types;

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
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialConstants;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialConsumerInterface;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialExecutionInterface;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.apache.http.client.utils.URIBuilder;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Oath2CredentialHandler extends BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(Oath2CredentialHandler.class.getName());
   private static Oath2CredentialHandler instance = null;
   protected static Long DAYS_15 = 1296000000L;
   protected static Long MILLIS = 1000L;
   protected static String ACCESS_KEY = "ACCESS_KEY";
   protected static String CLEAR_CUSTOM_CREDENTIAL = "CLEAR_CUSTOM_CREDENTIAL";
   protected static String OAUTH_APP_BLOCKED = "OAUTH_APP_BLOCKED";
   protected static String ACCESS_DENIED = "access_denied";

   public Oath2CredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new Oath2CredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      Oauth2Credentials oauth2Credentials = new Oauth2Credentials();
      oauth2Credentials.setClientKey(reqJsonObject.optString("CLIENT_KEY", reqJsonObject.optString(ACCESS_KEY, reqJsonObject.optString("CLIENT_ID"))));
      oauth2Credentials.setSecretKey(reqJsonObject.optString("SECRET_KEY", reqJsonObject.optString("CLIENT_SECRET")));
      oauth2Credentials.setAccessToken(reqJsonObject.optString("ACCESS_TOKEN"));
      oauth2Credentials.setRefreshToken(reqJsonObject.optString("REFRESH_TOKEN"));
      oauth2Credentials.setUsername(reqJsonObject.optString("USERNAME"));
      oauth2Credentials.setSubType(reqJsonObject.optString("SUBTYPE", null));
      oauth2Credentials.setIsTempCred(reqJsonObject.optBoolean("IS_TEMP", Boolean.TRUE));
      oauth2Credentials.setPassword(reqJsonObject.optString("PASSWORD"));
      oauth2Credentials.setRefreshToken(reqJsonObject.optString("REFRESH_TOKEN"));

      try {
         CredentialConstants.ADSOAuthType oauthType = CredentialConstants.ADSOAuthType.getOAuthType(reqJsonObject.optInt("OAUTH_FLOW"));
         if (!oauthType.equals(CredentialConstants.ADSOAuthType.CODE_GRANT)) {
            oauth2Credentials.setSubType(oauthType.getOauthTypeName());
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting oauth type " + var4.getMessage(), (Throwable)var4);
      }

      return oauth2Credentials;
   }

   @Override
   public void updateCredential(BaseCredential credential, JSONObject credentialObject) {
      Oauth2Credentials oauth2Credentials = (Oauth2Credentials)credential;
      oauth2Credentials.setClientKey(credentialObject.optString("CLIENT_KEY", credentialObject.optString("CLIENT_ID", oauth2Credentials.getClientKey())));
      oauth2Credentials.setSecretKey(credentialObject.optString("SECRET_KEY", credentialObject.optString("CLIENT_SECRET", oauth2Credentials.getSecretKey())));
      oauth2Credentials.setAccessToken(credentialObject.optString("ACCESS_TOKEN", oauth2Credentials.getAccessToken()));
      oauth2Credentials.setUsername(credentialObject.optString("USERNAME", oauth2Credentials.getUsername()));
      oauth2Credentials.setPassword(credentialObject.optString("PASSWORD", oauth2Credentials.getPassword()));
      oauth2Credentials.setRefreshToken(credentialObject.optString("REFRESH_TOKEN", oauth2Credentials.getRefreshToken()));
   }

   @Override
   public void updateCredentialObject(BaseCredential credential, JSONObject credentialObject) {
      Oauth2Credentials oauth2Credentials = (Oauth2Credentials)credential;
      credentialObject.put("ACCESS_TOKEN_EXPIRATION_TIME", oauth2Credentials.getAccessTokenExpirationTime());
      credentialObject.put("ACCESS_TOKEN", oauth2Credentials.getAccessToken());
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Criteria criteria = new Criteria(Column.getColumn("ADSOAuth2AuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0);
      Map<String, Object> details = new HashMap<>();
      this.updateOauthClientDetails(cred, details);
      Long updateClientId = null;
      if (details.containsKey(CLEAR_CUSTOM_CREDENTIAL)) {
         updateClientId = (Long)details.get(CLEAR_CUSTOM_CREDENTIAL);
         details.remove(CLEAR_CUSTOM_CREDENTIAL);
      }

      details.put("OAUTH_CREDENTIAL_CLIENT_ID", ((Oauth2Credentials)cred).getOauthClientDetailsId());
      details.put("ACCESS_TOKEN", ((Oauth2Credentials)cred).getAccessToken());
      details.put("REFRESH_TOKEN", ((Oauth2Credentials)cred).getRefreshToken());
      details.put("ACCESS_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)cred).getAccessTokenExpirationTime());
      details.put("REFRESH_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)cred).getRefreshTokenExpirationTime());
      details.put("USERNAME", ((Oauth2Credentials)cred).getUsername());
      details.put("PASSWORD", ((Oauth2Credentials)cred).getPassword());
      this.executeUpdateQuery("ADSOAuth2AuthCredentials", details, criteria);
      if (updateClientId != null) {
         this.clearCustomClientDetails(updateClientId);
      }

      return dataObject;
   }

   private void updateOauthClientDetails(BaseCredential cred, Map<String, Object> details) throws Exception {
      Persistence persistence = DBHandler.getPersistence();
      Criteria oauthClientDetailsCriteria = new Criteria(
         Column.getColumn("ADSCredentialsOauthClientDetails", "OAUTH_CREDENTIAL_CLIENT_ID"), ((Oauth2Credentials)cred).getOauthClientDetailsId(), 0
      );
      oauthClientDetailsCriteria = oauthClientDetailsCriteria.and(
         new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "IS_CUSTOM"), Boolean.TRUE, 0)
      );
      DataObject clientDO = persistence.get("ADSCredentialsOauthClientDetails", oauthClientDetailsCriteria);
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSOAuth2AuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSOAuth2AuthCredentials",
            "ADSCredentialsOauthClientDetails",
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            1
         )
      );
      Criteria credentialOauthClientDetailsCriteria = new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "IS_CUSTOM"), Boolean.TRUE, 0);
      credentialOauthClientDetailsCriteria = credentialOauthClientDetailsCriteria.and(
         new Criteria(Column.getColumn("ADSOAuth2AuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0)
      );
      DataObject credentialDO = persistence.get("ADSCredentialsOauthClientDetails", credentialOauthClientDetailsCriteria);
      if (credentialDO.isEmpty()) {
         Row oauth2CredClientDetailsRow = new Row("ADSCredentialsOauthClientDetails");
         oauth2CredClientDetailsRow.set("CLIENT_ID", ((Oauth2Credentials)cred).getClientKey());
         oauth2CredClientDetailsRow.set("CLIENT_SECRET", ((Oauth2Credentials)cred).getSecretKey());
         oauth2CredClientDetailsRow.set("IS_CUSTOM", Boolean.TRUE);
         clientDO.addRow(oauth2CredClientDetailsRow);
         persistence.add(clientDO);
         ((Oauth2Credentials)cred).setOauthClientDetailsId((Long)oauth2CredClientDetailsRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
      } else {
         Long customClientId = (Long)credentialDO.getRow("ADSCredentialsOauthClientDetails").get("OAUTH_CREDENTIAL_CLIENT_ID");
         if (clientDO.isEmpty()) {
            details.put(CLEAR_CUSTOM_CREDENTIAL, customClientId);
            return;
         }

         Map<String, Object> oauthClientDetails = new HashMap<>();
         oauthClientDetailsCriteria = new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "OAUTH_CREDENTIAL_CLIENT_ID"), customClientId, 0);
         oauthClientDetailsCriteria = oauthClientDetailsCriteria.and(
            new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "IS_CUSTOM"), Boolean.TRUE, 0)
         );
         oauthClientDetails.put("CLIENT_ID", ((Oauth2Credentials)cred).getClientKey());
         oauthClientDetails.put("CLIENT_SECRET", ((Oauth2Credentials)cred).getSecretKey());
         this.executeUpdateQuery("ADSCredentialsOauthClientDetails", oauthClientDetails, oauthClientDetailsCriteria);
      }
   }

   private void clearCustomClientDetails(Long oauthClientDetailsId) throws Exception {
      DBHandler.getPersistence()
         .delete(new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "OAUTH_CREDENTIAL_CLIENT_ID"), oauthClientDetailsId, 0));
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential cred, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(cred, dataObject);
      Row oauth2CredRow = new Row("ADSOAuth2AuthCredentials");
      if (((Oauth2Credentials)cred).getOauthClientDetailsId() == null) {
         Row oauth2CredClientDetailsRow = new Row("ADSCredentialsOauthClientDetails");
         oauth2CredClientDetailsRow.set("CLIENT_ID", ((Oauth2Credentials)cred).getClientKey());
         oauth2CredClientDetailsRow.set("CLIENT_SECRET", ((Oauth2Credentials)cred).getSecretKey());
         oauth2CredClientDetailsRow.set("IS_CUSTOM", Boolean.TRUE);
         oauth2CredClientDetailsRow.set("GRANT_TYPE", CredentialConstants.ADSOAuthType.getOAuthType(cred.getSubType()).getOauthType());
         oauth2CredRow.set("OAUTH_CREDENTIAL_CLIENT_ID", oauth2CredClientDetailsRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
         dataObject.addRow(oauth2CredClientDetailsRow);
      } else {
         oauth2CredRow.set("OAUTH_CREDENTIAL_CLIENT_ID", ((Oauth2Credentials)cred).getOauthClientDetailsId());
      }

      oauth2CredRow.set("ACCESS_TOKEN", ((Oauth2Credentials)cred).getAccessToken());
      oauth2CredRow.set("REFRESH_TOKEN", ((Oauth2Credentials)cred).getRefreshToken());
      oauth2CredRow.set("REFRESH_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)cred).getRefreshTokenExpirationTime());
      oauth2CredRow.set("ACCESS_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)cred).getAccessTokenExpirationTime());
      oauth2CredRow.set("USERNAME", ((Oauth2Credentials)cred).getUsername());
      oauth2CredRow.set("PASSWORD", ((Oauth2Credentials)cred).getPassword());
      oauth2CredRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      dataObject.addRow(oauth2CredRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         cred.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public Long createNewCredentialEntry(JSONObject credentialObject, Long authCredentialId) throws Exception {
      return this.createNewCredential(credentialObject, authCredentialId);
   }

   private Long createNewCredential(JSONObject credentialObject, Long authCredentialId) throws Exception {
      DataObject dataObject = new WritableDataObject();
      Row baseCredRow;
      if (authCredentialId != -1L) {
         baseCredRow = this.getBaseCredentialRow(authCredentialId);
      } else {
         baseCredRow = super.addAndGetBaseCredentialRow(dataObject, credentialObject);
      }

      Row oauth2CredRow = new Row("ADSOAuth2AuthCredentials");
      if (!credentialObject.has("OAUTH_CREDENTIAL_CLIENT_ID")) {
         Row oauth2CredClientDetailsRow = new Row("ADSCredentialsOauthClientDetails");
         oauth2CredRow.set("OAUTH_CREDENTIAL_CLIENT_ID", oauth2CredClientDetailsRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
         oauth2CredClientDetailsRow.set("CLIENT_ID", credentialObject.optString("CLIENT_KEY", credentialObject.optString("CLIENT_ID")));
         oauth2CredClientDetailsRow.set("CLIENT_SECRET", credentialObject.optString("SECRET_KEY", credentialObject.optString("CLIENT_SECRET")));
         oauth2CredClientDetailsRow.set("GRANT_TYPE", credentialObject.optInt("OAUTH_FLOW", 0));
         oauth2CredClientDetailsRow.set("IS_CUSTOM", credentialObject.optBoolean("IS_CUSTOM", Boolean.TRUE));
         dataObject.addRow(oauth2CredClientDetailsRow);
      } else {
         oauth2CredRow.set("OAUTH_CREDENTIAL_CLIENT_ID", credentialObject.get("OAUTH_CREDENTIAL_CLIENT_ID"));
      }

      oauth2CredRow.set("ACCESS_TOKEN", credentialObject.opt("ACCESS_TOKEN"));
      oauth2CredRow.set("REFRESH_TOKEN", credentialObject.opt("REFRESH_TOKEN"));
      oauth2CredRow.set("ACCESS_TOKEN_EXPIRATION_TIME", credentialObject.opt("ACCESS_TOKEN_EXPIRATION_TIME"));
      oauth2CredRow.set("REFRESH_TOKEN_EXPIRATION_TIME", credentialObject.opt("REFRESH_TOKEN_EXPIRATION_TIME"));
      oauth2CredRow.set("USERNAME", credentialObject.opt("USERNAME"));
      oauth2CredRow.set("PASSWORD", credentialObject.opt("PASSWORD"));
      oauth2CredRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      dataObject.addRow(oauth2CredRow);
      DBHandler.getPersistenceObject().add(dataObject);
      return (Long)baseCredRow.get("AUTH_CREDENTIAL_ID");
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      Row baseCredRow = dataObject.getRow("ADSAuthCredentials");
      Row oauth2CredRow = dataObject.getRow("ADSOAuth2AuthCredentials");
      Oauth2Credentials oauth2Credentials = new Oauth2Credentials();
      oauth2Credentials.setAuthCredentialId((Long)oauth2CredRow.get("AUTH_CREDENTIAL_ID"));
      oauth2Credentials.setCredentialStatus((Long)baseCredRow.get("AUTH_CREDENTIAL_STATUS"));
      oauth2Credentials.setOauthClientDetailsId((Long)oauth2CredRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
      oauth2Credentials.setAccessToken((String)oauth2CredRow.get("ACCESS_TOKEN"));
      oauth2Credentials.setRefreshToken((String)oauth2CredRow.get("REFRESH_TOKEN"));
      oauth2Credentials.setAccessTokenExpirationTime((Long)oauth2CredRow.get("ACCESS_TOKEN_EXPIRATION_TIME"));
      oauth2Credentials.setRefreshTokenExpirationTime((Long)oauth2CredRow.get("REFRESH_TOKEN_EXPIRATION_TIME"));
      oauth2Credentials.setUsername((String)oauth2CredRow.get("USERNAME"));
      oauth2Credentials.setPassword((String)oauth2CredRow.get("PASSWORD"));
      Row oauth2CredClientDetailsRow = dataObject.getRow("ADSCredentialsOauthClientDetails");
      oauth2Credentials.setClientKey((String)oauth2CredClientDetailsRow.get("CLIENT_ID"));
      oauth2Credentials.setSecretKey((String)oauth2CredClientDetailsRow.get("CLIENT_SECRET"));
      oauth2Credentials.setIsCustomCredential((Boolean)oauth2CredClientDetailsRow.get("IS_CUSTOM"));
      CredentialConstants.ADSOAuthType oauthType = CredentialConstants.ADSOAuthType.getOAuthType((Integer)oauth2CredClientDetailsRow.get("GRANT_TYPE"));
      if (!oauthType.equals(CredentialConstants.ADSOAuthType.CODE_GRANT)) {
         oauth2Credentials.setSubType(oauthType.getOauthTypeName());
      }

      oauth2Credentials.setCredentialType(this.credentialType);
      return oauth2Credentials;
   }

   @Override
   public BaseCredential getCredential(Long credentialId, String subType) throws Exception {
      BaseCredential credential = this.getCredential(credentialId);
      credential.setSubType(subType);
      return credential;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSOAuth2AuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSOAuth2AuthCredentials",
            "ADSCredentialsOauthClientDetails",
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            1
         )
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSOAuth2AuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCredentialsOauthClientDetails", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      SelectQuery oauthCredentialQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      oauthCredentialQuery.addJoin(
         new Join("ADSAuthCredentials", "ADSOAuth2AuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1)
      );
      oauthCredentialQuery.addJoin(
         new Join(
            "ADSOAuth2AuthCredentials",
            "ADSCredentialsOauthClientDetails",
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            1
         )
      );
      oauthCredentialQuery.addSelectColumn(Column.getColumn("ADSCredentialsOauthClientDetails", "*"));
      Criteria oauthClientDetailsCriteria = new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0);
      oauthClientDetailsCriteria = oauthClientDetailsCriteria.and(
         new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "IS_CUSTOM"), Boolean.TRUE, 0)
      );
      oauthCredentialQuery.setCriteria(oauthClientDetailsCriteria);

      try {
         Row oauthClientRow = DBHandler.getPersistence().get(oauthCredentialQuery).getRow("ADSCredentialsOauthClientDetails");
         Long oauthClientId = oauthClientRow != null ? (Long)oauthClientRow.get("OAUTH_CREDENTIAL_CLIENT_ID") : -1L;
         super.deleteCredential(credentialId, "ADSOAuth2AuthCredentials", "ADSAuthCredentials");
         if (oauthClientId != -1L) {
            this.clearCustomClientDetails(oauthClientId);
         }

         return true;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while deleting oauth2credentials for :: " + credentialId + " :: " + var7.getMessage(), (Throwable)var7);
         return false;
      }
   }

   @Override
   public boolean revokeCredential(Long credentialId, String consumerName, JSONObject additionalProps) throws Exception {
      try {
         Oauth2Credentials oauth2Credential = (Oauth2Credentials)this.getCredential(credentialId);
         CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
         JSONObject moduleProps = credentialConsumerImpl.getConsumerDetailsForCredential(oauth2Credential);
         if (moduleProps != null) {
            JSONUtil.mergeJSON(additionalProps, moduleProps, false);
         }

         Object authObject = credentialConsumerImpl.getOAuthTokenRevokeRequest(moduleProps, oauth2Credential);
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         HttpUtil.HttpResult httpResult = credentialExecutionInterface.revokeOAuthToken(authObject, oauth2Credential, moduleProps);
         if (httpResult.isSuccess()) {
            JSONObject updateObject = new JSONObject();
            updateObject.put("AUTH_CREDENTIAL_STATUS", CredentialConstants.CREDENTIAL_STATUS.INACTIVE.getStatusType());
            CredentialHandler.updateAuthCredentialBaseTable(oauth2Credential.getAuthCredentialId(), updateObject);
            return true;
         } else {
            return false;
         }
      } catch (Exception var11) {
         return false;
      }
   }

   @Override
   public synchronized boolean renewCredential(BaseCredential credential, String consumerName, JSONObject additionalProps) throws Exception {
      Oauth2Credentials oauth2Credential = (Oauth2Credentials)credential;
      boolean isValid = false;

      try {
         if (!oauth2Credential.isTempCred()
            && this.isTokenExpired(oauth2Credential.getRefreshTokenExpirationTime(), 0L)
            && oauth2Credential.getRefreshToken() == null
            && oauth2Credential.getSubType() == null) {
            JSONObject updateObject = new JSONObject();
            updateObject.put("AUTH_CREDENTIAL_STATUS", CredentialConstants.CREDENTIAL_STATUS.INACTIVE.getStatusType());
            CredentialHandler.updateAuthCredentialBaseTable(oauth2Credential.getAuthCredentialId(), updateObject);
            throw new Exception("INVALID_OR_EXPIRED_REFRESH_TOKEN");
         } else {
            CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
            JSONObject moduleProps = credentialConsumerImpl.getConsumerDetailsForCredential(credential);
            if (moduleProps != null) {
               JSONUtil.mergeJSON(additionalProps, moduleProps, false);
            }

            JSONObject httpResult = null;
            if (!StringUtil.isNullOrEmpty(((Oauth2Credentials)credential).getRefreshToken())) {
               Object authObject = credentialConsumerImpl.getOAuthRenewRequest(moduleProps, oauth2Credential);
               CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
                  .getImpl("CREDENTIAL_EXECUTION_IMPL");
               httpResult = credentialExecutionInterface.renewOAuthToken(authObject, oauth2Credential, moduleProps);
            } else if (!StringUtil.isNullOrEmpty(credential.getSubType())) {
               Object authObject = credentialConsumerImpl.getOAuthTokenRequest(moduleProps, (Oauth2Credentials)credential);
               CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
                  .getImpl("CREDENTIAL_EXECUTION_IMPL");
               httpResult = credentialExecutionInterface.getOAuthToken(authObject, oauth2Credential, moduleProps);
            }

            if (httpResult.has("access_token") || httpResult.has("token")) {
               this.updateToken(httpResult, oauth2Credential, moduleProps);
               isValid = true;
            }

            CredentialHandler.updateCredentialStatus(
               credential, isValid ? CredentialConstants.CREDENTIAL_STATUS.ACTIVE : CredentialConstants.CREDENTIAL_STATUS.INACTIVE
            );
            return isValid;
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while renewing credential :: " + var11.getMessage(), (Throwable)var11);
         CredentialHandler.updateCredentialStatus(credential, CredentialConstants.CREDENTIAL_STATUS.INACTIVE);
         throw var11;
      }
   }

   @Override
   public synchronized boolean renewCredential(BaseCredential credential, String consumerName) throws Exception {
      return this.renewCredential(credential, consumerName, new JSONObject());
   }

   @Override
   public boolean validateCredential(BaseCredential oauth2Credential, JSONObject additionalProps, String consumerName) throws Exception {
      try {
         if (!oauth2Credential.isTempCred()
            && this.isTokenExpired(((Oauth2Credentials)oauth2Credential).getRefreshTokenExpirationTime(), 0L)
            && ((Oauth2Credentials)oauth2Credential).getRefreshToken() == null
            && oauth2Credential.getSubType() == null) {
            return false;
         } else {
            if (StringUtil.isNullOrEmpty(((Oauth2Credentials)oauth2Credential).getAccessToken())) {
               this.renewCredential(oauth2Credential, consumerName, additionalProps);
            }

            CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
            JSONObject moduleProps = credentialConsumerImpl.getConsumerDetailsForCredential(oauth2Credential);
            if (moduleProps != null) {
               JSONUtil.mergeJSON(additionalProps, moduleProps, false);
            }

            Object credentialValidationObject = credentialConsumerImpl.getOAuthValidateRequest(moduleProps, (Oauth2Credentials)oauth2Credential);
            CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
               .getImpl("CREDENTIAL_EXECUTION_IMPL");
            HttpUtil.HttpResult httpResult = credentialExecutionInterface.validateOAuth2Credentials(
               credentialValidationObject, (Oauth2Credentials)oauth2Credential, moduleProps
            );
            if (httpResult.isSuccess()) {
               JSONObject jsonContent = httpResult.getContentAsJSONObject();
               if (jsonContent.has("access_token")) {
                  this.updateToken(jsonContent, (Oauth2Credentials)oauth2Credential, moduleProps);
               }
            }

            CredentialHandler.updateCredentialStatus(
               oauth2Credential, httpResult.isSuccess() ? CredentialConstants.CREDENTIAL_STATUS.ACTIVE : CredentialConstants.CREDENTIAL_STATUS.INACTIVE
            );
            return httpResult.isSuccess();
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while validating credential :: " + var10.getMessage(), (Throwable)var10);
         CredentialHandler.updateCredentialStatus(oauth2Credential, CredentialConstants.CREDENTIAL_STATUS.INACTIVE);
         throw var10;
      }
   }

   public JSONObject getAuthorizationInfo(JSONObject authDetails, String[] paramsArray, String consumerName, JSONObject additionalParams) throws Exception {
      Oath2CredentialHandler.OAuthAuthorizationRequest authorizationCodeUrl = new Oath2CredentialHandler.OAuthAuthorizationRequest(
         authDetails.getLong("OAUTH_CREDENTIAL_CLIENT_ID")
      );
      return this.getAuthorizationInfo(authorizationCodeUrl, authDetails, paramsArray, consumerName, additionalParams);
   }

   public JSONObject getAuthorizationInfo(JSONObject authDetails, String[] paramsArray, String consumerName, JSONArray scopesArray, JSONObject additionalParams) throws Exception {
      Oath2CredentialHandler.OAuthAuthorizationRequest authorizationCodeUrl = new Oath2CredentialHandler.OAuthAuthorizationRequest(
         additionalParams.getString("CLIENT_KEY"), scopesArray
      );
      return this.getAuthorizationInfo(authorizationCodeUrl, authDetails, paramsArray, consumerName, additionalParams);
   }

   public static Boolean deleteOAuthState(Long stateId) throws Exception {
      return DBUtil.deleteRow("ADSCredentialsOauthClientState", new Criteria(Column.getColumn("ADSCredentialsOauthClientState", "STATE_ID"), stateId, 0));
   }

   public static Boolean updateOAuthState(JSONObject oauthProps, String state, Boolean isAuthorized) {
      try {
         DataObject stateDO = getStateDO(state);
         Row stateRow = stateDO.getRow("ADSCredentialsOauthClientState");
         stateRow.set("AUTH_DETAILS", oauthProps.toString());
         stateRow.set("IS_AUTHORIZED", isAuthorized);
         stateDO.updateRow(stateRow);
         DBHandler.getPersistenceObject().update(stateDO);
         return true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred while updating state row :: " + var5.getMessage(), (Throwable)var5);
         return false;
      }
   }

   private JSONObject getAuthorizationInfo(
      Oath2CredentialHandler.OAuthAuthorizationRequest authorizationCodeUrl,
      JSONObject authDetails,
      String[] paramsArray,
      String consumerName,
      JSONObject additionalParams
   ) throws Exception {
      authorizationCodeUrl.setAuthorizationUrl(authDetails.getString("AUTHORIZATION_URL"));
      authorizationCodeUrl.setRedirectUrl(authDetails.getString("REDIRECT_URI"));
      additionalParams.put("consumerName", consumerName);
      authorizationCodeUrl.setAdditionalParams(additionalParams);
      if (paramsArray != null) {
         authorizationCodeUrl.setParamsArray(paramsArray);
      }

      JSONObject authorizationInfo = new JSONObject();
      authorizationCodeUrl.build();
      authorizationInfo.put("STATE_ID", authorizationCodeUrl.getStateId());
      authorizationInfo.put("AUTHORIZATION_URL", authorizationCodeUrl.getRequestUrl());
      return authorizationInfo;
   }

   public BaseCredential fetchAndGetCredentialObject(JSONObject request, String consumerName) throws Exception {
      String state = request.optString("state");
      String code = request.optString("code", null);
      String error = request.optString("error", null);
      JSONArray errorsArray = new JSONArray();
      JSONObject response = new JSONObject();
      if (!StringUtil.isNullOrEmpty(code) && !StringUtil.isNullOrEmpty(state)) {
         DataObject stateDO = getStateDO(state);
         Row stateRow = stateDO.getFirstRow("ADSCredentialsOauthClientState");
         JSONObject authCodeProps = new JSONObject();
         JSONObject additionalProps = new JSONObject();
         authCodeProps.put("CODE", code);
         authCodeProps.put("STATE", state);
         if (stateRow != null) {
            if (request.has("AUTH_DETAILS")) {
               additionalProps = request.getJSONObject("AUTH_DETAILS");
            } else if (!StringUtil.isNullOrEmpty((String)stateRow.get("AUTH_DETAILS"))) {
               additionalProps = new JSONObject(stateRow.get("AUTH_DETAILS").toString());
            }

            authCodeProps.put("AUTH_DETAILS", additionalProps);
            this.setClientDetails(authCodeProps, (Long)stateRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
            CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
            Object authObject = credentialConsumerImpl.getOAuthTokenRequest(authCodeProps, null);
            CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
               .getImpl("CREDENTIAL_EXECUTION_IMPL");
            JSONObject tokenObject = credentialExecutionInterface.getOAuthToken(authObject, null, authCodeProps);
            if (tokenObject != null && !tokenObject.has("error")) {
               BaseCredential tempCredential = this.getCustomCredential(authCodeProps);
               tempCredential.setIsTempCred(Boolean.TRUE);
               if (tokenObject.has("instance_url")) {
                  additionalProps.put("INSTANCE_URL", tokenObject.getString("instance_url"));
               }

               this.updateToken(tokenObject, (Oauth2Credentials)tempCredential, additionalProps);
               if (additionalProps.optBoolean("IS_PERSIST", Boolean.TRUE)) {
                  try {
                     if (!CredentialHandler.validate(tempCredential, additionalProps, consumerName)) {
                        this.updateOauthError("ads.credential.oauth.common.invalid_permissions", state);
                        return null;
                     }
                  } catch (Exception var18) {
                     this.updateOauthError(var18.getMessage(), state);
                     return null;
                  }
               }

               authCodeProps.put("SUBTYPE", request.optString("SUBTYPE", null));
               authCodeProps.put("REFRESH_TOKEN", tokenObject.optString("refresh_token"));
               authCodeProps.put("REFRESH_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)tempCredential).getRefreshTokenExpirationTime());
               authCodeProps.put("ACCESS_TOKEN", tokenObject.getString("access_token"));
               authCodeProps.put("ACCESS_TOKEN_EXPIRATION_TIME", ((Oauth2Credentials)tempCredential).getAccessTokenExpirationTime());
               authCodeProps.put("AUTH_CREDENTIAL_STATUS", CredentialConstants.CREDENTIAL_STATUS.ACTIVE.getStatusType());
               authCodeProps.put("AUTH_CREDENTIAL_NAME", additionalProps.get("AUTH_CREDENTIAL_NAME"));
               authCodeProps.put("IS_VISIBLE", additionalProps.optBoolean("IS_VISIBLE", Boolean.FALSE));
               authCodeProps.put("IS_CREDENTIAL_ROTATABLE", additionalProps.optBoolean("IS_CREDENTIAL_ROTATABLE", Boolean.FALSE));
               stateRow.set("IS_AUTHORIZED", true);
               stateRow.set("AUTH_DETAILS", new JSONObject().put("AUTH_CREDENTIAL_NAME", additionalProps.get("AUTH_CREDENTIAL_NAME")).toString());
               if (additionalProps.has("AUTH_CREDENTIAL_ID")) {
                  stateDO.updateRow(stateRow);
                  if (additionalProps.optBoolean("IS_TYPE_CHANGE", Boolean.FALSE)) {
                     BaseCredential credential = CredentialHandler.getCredential(additionalProps.getLong("AUTH_CREDENTIAL_ID"));
                     this.createNewCredential(authCodeProps, additionalProps.getLong("AUTH_CREDENTIAL_ID"));
                     CredentialHandler.clearCredentialEntry(credential, credential.getCredentialType().getConfigTableName(), "OAUTH2");
                     DBHandler.getPersistenceObject().update(stateDO);
                     return CredentialHandler.getCredential(additionalProps.getLong("AUTH_CREDENTIAL_ID"));
                  }

                  Oauth2Credentials oauth2Credentials = (Oauth2Credentials)this.getCredential(additionalProps.getLong("AUTH_CREDENTIAL_ID"));
                  oauth2Credentials.setOauthClientDetailsId(authCodeProps.optLong("OAUTH_CREDENTIAL_CLIENT_ID", oauth2Credentials.getOauthClientDetailsId()));
                  oauth2Credentials.setClientKey(authCodeProps.optString("CLIENT_KEY", oauth2Credentials.getClientKey()));
                  oauth2Credentials.setSecretKey(authCodeProps.optString("SECRET_KEY", oauth2Credentials.getSecretKey()));
                  tempCredential.setIsTempCred(Boolean.FALSE);
                  this.updateToken(tokenObject, oauth2Credentials, additionalProps);
                  CredentialHandler.updateAuthCredentialBaseTable(oauth2Credentials.getAuthCredentialId(), additionalProps);
                  CredentialHandler.updateCredentialStatus(oauth2Credentials, CredentialConstants.CREDENTIAL_STATUS.ACTIVE);
                  DBHandler.getPersistenceObject().update(stateDO);
                  return oauth2Credentials;
               }

               stateDO.updateRow(stateRow);
               if (additionalProps.optBoolean("IS_PERSIST", Boolean.TRUE)) {
                  DBHandler.getPersistenceObject().update(stateDO);
                  credentialExecutionInterface.addCredentialRotationJob();
                  Long credentialId = this.createNewCredential(authCodeProps, additionalProps.optLong("AUTH_CREDENTIAL_ID", -1L));
                  return this.getCredential(credentialId);
               }

               return tempCredential;
            }

            if (tokenObject != null) {
               if (tokenObject.get("error").equals("invalid_client")) {
                  errorsArray.put(JSONAPIUtil.getErrorObject("ads.credential.oauth.common.invalid_client"));
               } else if (tokenObject.get("error").equals("invalid_client_secret")) {
                  errorsArray.put(JSONAPIUtil.getErrorObject("ads.credential.oauth.common.invalid_client_secret"));
               } else if (tokenObject.get("error").equals("invalid_code")) {
                  errorsArray.put(JSONAPIUtil.getErrorObject("ads.credential.oauth.common.invalid_code"));
               } else {
                  errorsArray.put(JSONAPIUtil.getErrorObject(tokenObject.get("error").toString()));
               }
            } else {
               errorsArray.put(JSONAPIUtil.getErrorObject("ads.credential.oauth.common.invalid_configuration"));
            }

            response.put("errors", errorsArray);
            updateOAuthState(response, state, Boolean.FALSE);
         }
      } else if (request.has("access_token")) {
         DataObject stateDO = getStateDO(state);
         Row stateRow = stateDO.getFirstRow("ADSCredentialsOauthClientState");
         JSONObject authProps = new JSONObject();
         this.setClientDetails(authProps, (Long)stateRow.get("OAUTH_CREDENTIAL_CLIENT_ID"));
         authProps.put("ACCESS_TOKEN", request.get("access_token"));
         if (!request.optBoolean("IS_PERSIST", Boolean.TRUE)) {
            BaseCredential tempCredentialx = this.getCustomCredential(authProps);
            tempCredentialx.setIsTempCred(true);
            return tempCredentialx;
         }

         this.createNewCredentialEntry(authProps, authProps.optLong("AUTH_CREDENTIAL_ID", -1L));
      } else {
         if (error.equals(ACCESS_DENIED)) {
            error = "ads.credential.oauth.common.access_denied";
         } else if (error.equals(OAUTH_APP_BLOCKED)) {
            error = "ads.credential.oauth.common.oauth_app_blocked";
         }

         this.updateOauthError(error, state);
      }

      return null;
   }

   private void updateOauthError(String errorMessage, String state) throws Exception {
      JSONArray errorsArray = new JSONArray();
      errorsArray.put(JSONAPIUtil.getErrorObject(errorMessage));
      updateOAuthState(new JSONObject().put("errors", errorsArray), state, Boolean.FALSE);
   }

   public Long fetchAndUpdateTokenFromAuthCode(JSONObject request, String consumerName) throws Exception {
      BaseCredential credential = this.fetchAndGetCredentialObject(request, consumerName);
      return credential != null ? credential.getAuthCredentialId() : -1L;
   }

   private JSONObject getDecodedTokenPayload(String tokenPayload) {
      try {
         String token = tokenPayload.split("\\.")[1];
         String decodedString = new String(Base64.decodeBase64(token));
         return new JSONObject(decodedString);
      } catch (Exception var4) {
         return null;
      }
   }

   public boolean isTokenExpired(Long tokenElapsedTime, Long delay) {
      if (tokenElapsedTime == null) {
         return true;
      } else if (tokenElapsedTime == -1L) {
         return false;
      } else {
         Date currentDate = new Date();
         Date expiryDate = new Date(this.getTokenExpiryTime(currentDate.getTime(), tokenElapsedTime, delay));
         return !expiryDate.after(currentDate);
      }
   }

   private long getTokenExpiryTime(long currentTime, long tokenElapsedTime, long delay) {
      if (Long.toString(currentTime).length() == Long.toString(tokenElapsedTime).length()) {
         tokenElapsedTime -= delay * MILLIS;
      } else {
         tokenElapsedTime = (tokenElapsedTime - delay) * MILLIS;
      }

      return tokenElapsedTime;
   }

   private void updateToken(JSONObject tokenObject, Oauth2Credentials oauth2Credential, JSONObject moduleProps) throws Exception {
      oauth2Credential.setAccessTokenExpirationTime(null);
      String accessToken = tokenObject.optString("access_token");
      JSONObject accessTokenPayload = this.getDecodedTokenPayload(accessToken);
      if (accessTokenPayload != null) {
         Long accessTokenExpiryTime = accessTokenPayload.optLong("exp", -2L);
         oauth2Credential.setAccessTokenExpirationTime(accessTokenExpiryTime);
      }

      if (accessToken == null && tokenObject.has("token")) {
         accessToken = tokenObject.getString("token");
         Long accessTokenExpiryTime = Instant.parse(tokenObject.getString("exp")).toEpochMilli();
         oauth2Credential.setAccessTokenExpirationTime(accessTokenExpiryTime);
      }

      oauth2Credential.setAccessToken(accessToken);
      if (tokenObject.has("expires_in")) {
         Long accessTokenExpiry = tokenObject.getLong("expires_in");
         accessTokenExpiry = System.currentTimeMillis() + accessTokenExpiry * MILLIS;
         oauth2Credential.setAccessTokenExpirationTime(accessTokenExpiry);
      }

      if (tokenObject.has("refresh_token")) {
         JSONObject refreshTokenPayload = this.getDecodedTokenPayload(tokenObject.getString("refresh_token"));
         if (refreshTokenPayload != null) {
            oauth2Credential.setRefreshTokenExpirationTime(refreshTokenPayload.getLong("exp"));
         }

         oauth2Credential.setRefreshToken(tokenObject.getString("refresh_token"));
      }

      if (oauth2Credential.getAccessTokenExpirationTime() == null) {
         try {
            CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
               .getImpl("CREDENTIAL_EXECUTION_IMPL");
            JSONObject introspectResponseObject = credentialExecutionInterface.introspectOAuthToken(oauth2Credential, moduleProps);
            if (introspectResponseObject.has("exp")) {
               oauth2Credential.setAccessTokenExpirationTime(introspectResponseObject.getLong("exp"));
            }
         } catch (Exception var8) {
            LOGGER.log(Level.INFO, "Introspect Link not available " + var8.getMessage(), (Throwable)var8);
         }
      }

      if (StringUtil.isNullOrEmpty(oauth2Credential.getRefreshToken())
         && (oauth2Credential.getAccessTokenExpirationTime() == null || oauth2Credential.getAccessTokenExpirationTime() == -2L)) {
         oauth2Credential.setAccessTokenExpirationTime(-1L);
      }

      if (!StringUtil.isNullOrEmpty(oauth2Credential.getRefreshToken())
         && CredentialConstants.ADSOAuthType.REFRESH_TOKEN_GRANT.getOauthTypeName().equals(oauth2Credential.getSubType())) {
         JSONObject refreshTokenPayload = this.getDecodedTokenPayload(oauth2Credential.getRefreshToken());
         if (refreshTokenPayload != null) {
            oauth2Credential.setRefreshTokenExpirationTime(refreshTokenPayload.getLong("exp"));
         }
      }

      if (!oauth2Credential.isTempCred()) {
         this.updateRotationDetails(oauth2Credential, moduleProps);
         this.updateCredentialEntry(oauth2Credential);
      }
   }

   private void setClientDetails(JSONObject authCodeProps, Long oauthClientCredentialId) throws Exception {
      authCodeProps.put("REDIRECT_URI", authCodeProps.getJSONObject("AUTH_DETAILS").getString("REDIRECT_URI"));
      if (oauthClientCredentialId == null) {
         authCodeProps.put("CLIENT_KEY", authCodeProps.getJSONObject("AUTH_DETAILS").get("CLIENT_KEY"));
         authCodeProps.put("SECRET_KEY", authCodeProps.getJSONObject("AUTH_DETAILS").get("SECRET_KEY"));
      } else {
         Row clientDetailsRow = DBUtil.getRowFromTable(
            "ADSCredentialsOauthClientDetails",
            new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "OAUTH_CREDENTIAL_CLIENT_ID"), oauthClientCredentialId, 0)
         );
         authCodeProps.put("OAUTH_CREDENTIAL_CLIENT_ID", oauthClientCredentialId);
         authCodeProps.put("CLIENT_KEY", clientDetailsRow.get("CLIENT_ID"));
         authCodeProps.put("SECRET_KEY", clientDetailsRow.get("CLIENT_SECRET"));
         authCodeProps.put("REDIRECT_URI", authCodeProps.getJSONObject("AUTH_DETAILS").getString("REDIRECT_URI"));
      }
   }

   public static DataObject getStateDO(String state) throws DataAccessException {
      Criteria stateCriteria = new Criteria(Column.getColumn("ADSCredentialsOauthClientState", "STATE"), state, 0);
      return DBHandler.getPersistenceObject().get("ADSCredentialsOauthClientState", stateCriteria);
   }

   public static Row getStateRow(String state) throws Exception {
      DataObject stateDO = getStateDO(state);
      return stateDO.containsTable("ADSCredentialsOauthClientState") ? stateDO.getFirstRow("ADSCredentialsOauthClientState") : null;
   }

   public static Row getStateRow(Long stateId) throws Exception {
      return DBUtil.getDataObject("ADSCredentialsOauthClientState", "STATE_ID", stateId).getRow("ADSCredentialsOauthClientState");
   }

   private void updateRotationDetails(Oauth2Credentials authCredential, JSONObject moduleProps) throws Exception {
      try {
         DataObject rotationDetailsDO = DBUtil.getDataObject("ADSCredentialsRotationProps", "AUTH_CREDENTIAL_ID", authCredential.getAuthCredentialId());
         DataObject authCredentialDO = DBUtil.getDataObject("ADSAuthCredentials", "AUTH_CREDENTIAL_ID", authCredential.getAuthCredentialId());
         Persistence persistence = DBHandler.getPersistenceObject();
         if (!rotationDetailsDO.containsTable("ADSCredentialsRotationProps")) {
            rotationDetailsDO = new WritableDataObject();
            Row rotationDetailsRow = new Row("ADSCredentialsRotationProps");
            rotationDetailsRow.set("AUTH_CREDENTIAL_ID", authCredential.getAuthCredentialId());
            rotationDetailsRow.set("MODULE_PROPS", moduleProps.toString());
            rotationDetailsRow.set("FREQUENCY", moduleProps.optLong("FREQUENCY", DAYS_15));
            Row authCredentialsRow = authCredentialDO.getRow("ADSAuthCredentials");
            authCredentialsRow.set("LAST_UPDATED_TIME", System.currentTimeMillis());
            authCredentialsRow.set(
               "VALIDITY",
               authCredential.getRefreshTokenExpirationTime() != null
                  ? authCredential.getAccessTokenExpirationTime()
                  : System.currentTimeMillis() + moduleProps.optLong("FREQUENCY", DAYS_15)
            );
            authCredentialDO.updateRow(authCredentialsRow);
            rotationDetailsDO.addRow(rotationDetailsRow);
         } else {
            Row authCredentialRow = authCredentialDO.getRow("ADSAuthCredentials");
            Row rotationDetailsRow = rotationDetailsDO.getRow("ADSCredentialsRotationProps");
            authCredentialRow.set("LAST_UPDATED_TIME", System.currentTimeMillis());
            authCredentialRow.set(
               "VALIDITY",
               authCredential.getRefreshTokenExpirationTime() != null
                  ? authCredential.getAccessTokenExpirationTime()
                  : System.currentTimeMillis() + (Long)rotationDetailsRow.get("FREQUENCY")
            );
            authCredentialDO.updateRow(authCredentialRow);
         }

         persistence.update(rotationDetailsDO);
         persistence.update(authCredentialDO);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error Occurred while update RotationProps :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   @Override
   public void rotateCredential(BaseCredential credential, JSONObject moduleProps, String consumerName) throws Exception {
      this.renewCredential(credential, consumerName);
      this.revokeCredential(credential.getAuthCredentialId(), consumerName, moduleProps);
   }

   @Override
   public boolean isCredentialRenewable(BaseCredential oauth2Credential) {
      return ((Oauth2Credentials)oauth2Credential).getAccessTokenExpirationTime() != null
            && ((Oauth2Credentials)oauth2Credential).getAccessTokenExpirationTime() != -1L
         || oauth2Credential.getSubType() != null
         || ((Oauth2Credentials)oauth2Credential).getRefreshToken() != null;
   }

   @Override
   public boolean isCredentialExpired(BaseCredential credential) {
      return this.isTokenExpired(((Oauth2Credentials)credential).getAccessTokenExpirationTime(), 600L);
   }

   @Override
   public boolean isDuplicateCredential(Object key, String authType, Long authCredentialId) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentialTypes"));
      selectQuery.addJoin(new Join("ADSAuthCredentialTypes", "ADSAuthCredentials", new String[]{"AUTH_TYPE_ID"}, new String[]{"AUTH_TYPE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSOAuth2AuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2));
      selectQuery.addJoin(
         new Join(
            "ADSOAuth2AuthCredentials",
            "ADSCredentialsOauthClientDetails",
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            new String[]{"OAUTH_CREDENTIAL_CLIENT_ID"},
            2
         )
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"));
      Criteria criteria = new Criteria(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"), authType, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "CLIENT_ID"), key, 0));
      if (authCredentialId != null) {
         criteria = criteria.and(new Criteria(Column.getColumn("ADSOAuth2AuthCredentials", "AUTH_CREDENTIAL_ID"), authCredentialId, 1));
      }

      selectQuery.setCriteria(criteria);
      return !DBHandler.getPersistenceObject().get(selectQuery).isEmpty();
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new Oauth2Credentials();
   }

   public static class OAuthAuthorizationRequest {
      private static final Logger LOGGER = Logger.getLogger(Oath2CredentialHandler.OAuthAuthorizationRequest.class.getName());
      private static final String RESPONSE_TYPE = "code";
      private static final String RESPONSE_TYPE_KEY = "response_type";
      private static final String STATE_KEY = "STATE";
      private static final String STATE = "state";
      private static final String CLIENT_ID = "client_id";
      private static final String REDIRECT_URI = "redirect_uri";
      private static final String SPACE = " ";
      private static final String HYPHEN = "-";
      private static final String ADD = "+";
      private static final String URL_ENCODED_ADD = "%20";
      private static final String COLON = ":";
      private static final String URL_ENCODED_COLON = "%3A";
      private static final String FWD_SLASH = "/";
      private static final String URL_ENCODED_FWD_SLASH = "%2F";
      private static final String UUID_KEY = "UUID";
      private static final String SCOPE = "scope";
      private Long oauthClientDetailsId;
      private String requestUrl;
      private String authorizationUrl;
      private JSONArray scopes;
      private String[] paramsArray;
      private String clientId;
      private String redirectUrl;
      private String state;
      private Long stateId;
      private JSONObject additionalParams;

      public void setAuthorizationUrl(String authorizationUrl) {
         this.authorizationUrl = authorizationUrl;
      }

      public void setScopes(JSONArray scopes) {
         this.scopes = scopes;
      }

      public void setParamsArray(String[] paramsArray) {
         this.paramsArray = paramsArray;
      }

      public void setRedirectUrl(String redirectUrl) {
         this.redirectUrl = redirectUrl;
      }

      public void setClientId(String clientId) {
         this.clientId = clientId;
      }

      public void setAdditionalParams(JSONObject additionalParams) {
         this.additionalParams = additionalParams;
      }

      public String getAuthorizationUrl() {
         return this.authorizationUrl;
      }

      public JSONArray getScopes() {
         return this.scopes;
      }

      public String[] getParamsArray() {
         return this.paramsArray;
      }

      public String getRedirectUrl() {
         return this.redirectUrl;
      }

      public String getState() {
         return this.state;
      }

      public Long getStateId() {
         return this.stateId;
      }

      public String getRequestUrl() {
         return this.requestUrl;
      }

      public String getClientId() {
         return this.clientId;
      }

      public JSONObject getAdditionalParams() {
         return this.additionalParams;
      }

      public OAuthAuthorizationRequest() {
      }

      public OAuthAuthorizationRequest(Long oauthClientDetailsId) {
         try {
            this.oauthClientDetailsId = oauthClientDetailsId;
            SelectQuery oauthClientDetailsQuery = DBUtil.getJoinQuery(
               "ADSCredentialsOauthClientDetails", "ADSOAuthClientVsScopeMapping", "OAUTH_CREDENTIAL_CLIENT_ID", "OAUTH_CREDENTIAL_CLIENT_ID", 2, null
            );
            oauthClientDetailsQuery.addJoin(
               new Join("ADSOAuthClientVsScopeMapping", "ADSCredentialsOauthScopes", new String[]{"SCOPE_ID"}, new String[]{"SCOPE_ID"}, 2)
            );
            oauthClientDetailsQuery.setCriteria(
               new Criteria(Column.getColumn("ADSCredentialsOauthClientDetails", "OAUTH_CREDENTIAL_CLIENT_ID"), oauthClientDetailsId, 0)
            );
            oauthClientDetailsQuery.addSelectColumn(Column.getColumn("ADSCredentialsOauthClientDetails", "*"));
            oauthClientDetailsQuery.addSelectColumn(Column.getColumn("ADSCredentialsOauthScopes", "*"));
            DataObject oauthClientDetailsDO = DBHandler.getPersistenceObject().get(oauthClientDetailsQuery);
            if (!oauthClientDetailsDO.isEmpty()) {
               Row oauthClientDetailsRow = oauthClientDetailsDO.getFirstRow("ADSCredentialsOauthClientDetails");
               Iterator<Row> oauthScopesIterator = oauthClientDetailsDO.getRows("ADSCredentialsOauthScopes");
               JSONArray scopes = new JSONArray();

               while (oauthScopesIterator.hasNext()) {
                  Row oauthScopesRow = oauthScopesIterator.next();
                  scopes.put(oauthScopesRow.get("SCOPES"));
               }

               this.scopes = scopes;
               this.clientId = (String)oauthClientDetailsRow.get("CLIENT_ID");
            }
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting Data From DB : " + var8.getMessage(), (Throwable)var8);
         }
      }

      public OAuthAuthorizationRequest(String clientId, JSONArray scopes) {
         this.clientId = clientId;
         this.scopes = scopes;
      }

      public void build() throws Exception {
         this.state = this.additionalParams.has("STATE") ? this.additionalParams.getString("STATE") : UUID.randomUUID().toString().replace("-", "");
         URIBuilder uriBuilder = new URIBuilder(this.authorizationUrl);
         uriBuilder.setCharset(StandardCharsets.UTF_8);
         uriBuilder.addParameter("client_id", this.clientId);
         uriBuilder.addParameter("redirect_uri", this.redirectUrl);
         uriBuilder.addParameter("response_type", "code");
         this.addScopes(uriBuilder);
         uriBuilder.addParameter("state", this.state);
         this.addQueryParams(uriBuilder);
         this.requestUrl = uriBuilder.toString().replace("+", "%20");
         this.requestUrl = this.requestUrl.replace("%3A", ":");
         this.requestUrl = this.requestUrl.replace("%2F", "/");
         this.additionalParams.put("REDIRECT_URI", this.redirectUrl);
         this.stateId = createEntryForStateValue(this.additionalParams.optString("UUID", this.state), this.oauthClientDetailsId, this.additionalParams);
      }

      private void addQueryParams(URIBuilder uriBuilder) throws IOException {
         if (this.paramsArray != null) {
            for (int itr = 0; itr < this.paramsArray.length; itr += 2) {
               uriBuilder.addParameter(this.paramsArray[itr], this.paramsArray[itr + 1]);
            }
         }
      }

      private void addScopes(URIBuilder uriBuilder) throws Exception {
         StringBuilder scopeString = new StringBuilder();
         if (this.scopes != null) {
            int itr;
            for (itr = 0; itr < this.scopes.length() - 1; itr++) {
               scopeString.append(this.scopes.getString(itr)).append(" ");
            }

            scopeString.append(this.scopes.getString(itr));
            uriBuilder.addParameter("scope", scopeString.toString());
         }
      }

      private static Long createEntryForStateValue(String state, Long oauthCredentialClientId, JSONObject tokenDetails) throws DataAccessException {
         try {
            Row oauthStateRow = new Row("ADSCredentialsOauthClientState");
            oauthStateRow.set("STATE", state);
            oauthStateRow.set("TIMESTAMP", System.currentTimeMillis());
            oauthStateRow.set("OAUTH_CREDENTIAL_CLIENT_ID", oauthCredentialClientId);
            oauthStateRow.set("AUTH_DETAILS", tokenDetails.toString());
            Persistence persistence = DBHandler.getPersistenceObject();
            DataObject oauthStateDO = persistence.constructDataObject();
            oauthStateDO.addRow(oauthStateRow);
            persistence.add(oauthStateDO);
            return (Long)oauthStateRow.get("STATE_ID");
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Error occurred while adding state to DB :: " + var6.getMessage(), (Throwable)var6);
            return null;
         }
      }
   }
}
