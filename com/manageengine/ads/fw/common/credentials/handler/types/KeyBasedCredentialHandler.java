package com.manageengine.ads.fw.common.credentials.handler.types;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialConstants;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialConsumerInterface;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialExecutionInterface;
import com.manageengine.ads.fw.common.credentials.types.KeyBasedCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class KeyBasedCredentialHandler extends BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(KeyBasedCredentialHandler.class.getName());
   private static KeyBasedCredentialHandler instance = null;

   public KeyBasedCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new KeyBasedCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      KeyBasedCredentials credentials = new KeyBasedCredentials();
      credentials.setAuthToken(reqJsonObject.getString("AUTH_TOKEN"));
      credentials.setIsTempCred(Boolean.TRUE);
      return credentials;
   }

   @Override
   public void updateCredential(BaseCredential credential, JSONObject credentialObject) {
      KeyBasedCredentials keyBasedCredentials = (KeyBasedCredentials)credential;
      keyBasedCredentials.setAuthToken(credentialObject.optString("AUTH_TOKEN", keyBasedCredentials.getAuthToken()));
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSKeyBasedAuthCredentials");
      row.set("AUTH_TOKEN", ((KeyBasedCredentials)cred).getAuthToken());
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential cred, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(cred, dataObject);
      Row keyBasedCredRow = new Row("ADSKeyBasedAuthCredentials");
      keyBasedCredRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      keyBasedCredRow.set("AUTH_TOKEN", ((KeyBasedCredentials)cred).getAuthToken());
      dataObject.addRow(keyBasedCredRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         cred.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public Long createNewCredentialEntry(JSONObject credential, Long authCredentialId) throws Exception {
      BaseCredential credentialObject = this.getCustomCredential(credential);
      credential.put("AUTH_CREDENTIAL_STATUS", CredentialConstants.CREDENTIAL_STATUS.ACTIVE.getStatusType());
      DataObject dataObject = new WritableDataObject();
      Row baseCredRow;
      if (authCredentialId != -1L) {
         baseCredRow = this.getBaseCredentialRow(authCredentialId);
      } else {
         baseCredRow = super.addAndGetBaseCredentialRow(dataObject, credential);
      }

      Row keyBasedCredRow = new Row("ADSKeyBasedAuthCredentials");
      keyBasedCredRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      keyBasedCredRow.set("AUTH_TOKEN", ((KeyBasedCredentials)credentialObject).getAuthToken());
      dataObject.addRow(keyBasedCredRow);
      DBHandler.getPersistenceObject().add(dataObject);
      credentialObject.setAuthCredentialId((Long)baseCredRow.get("AUTH_CREDENTIAL_ID"));
      return credentialObject.getAuthCredentialId();
   }

   @Override
   public boolean validateCredential(BaseCredential credential, JSONObject additionalProps, String consumerName) throws Exception {
      try {
         CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
         JSONObject moduleProps = credentialConsumerImpl.getConsumerDetailsForCredential(credential);
         if (moduleProps != null) {
            JSONUtil.mergeJSON(additionalProps, moduleProps, false);
         }

         Object credentialValidationObject = credentialConsumerImpl.getAPIKeyValidateRequest(moduleProps, (KeyBasedCredentials)credential);
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         HttpUtil.HttpResult httpResult = credentialExecutionInterface.validateKeyCredential(
            credentialValidationObject, (KeyBasedCredentials)credential, moduleProps
         );
         CredentialHandler.updateCredentialStatus(
            credential, httpResult.isSuccess() ? CredentialConstants.CREDENTIAL_STATUS.ACTIVE : CredentialConstants.CREDENTIAL_STATUS.INACTIVE
         );
         return httpResult.isSuccess();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while validating credential :: " + var9.getMessage(), (Throwable)var9);
         CredentialHandler.updateCredentialStatus(credential, CredentialConstants.CREDENTIAL_STATUS.INACTIVE);
         throw var9;
      }
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      Row keyBasedCredRow = dataObject.getRow("ADSKeyBasedAuthCredentials");
      Row baseCredRow = dataObject.getRow("ADSAuthCredentials");
      KeyBasedCredentials keyBasedCredentials = new KeyBasedCredentials();
      keyBasedCredentials.setAuthCredentialId((Long)keyBasedCredRow.get("AUTH_CREDENTIAL_ID"));
      keyBasedCredentials.setCredentialStatus((Long)baseCredRow.get("AUTH_CREDENTIAL_STATUS"));
      keyBasedCredentials.setAuthToken((String)keyBasedCredRow.get("AUTH_TOKEN"));
      keyBasedCredentials.setCredentialType(this.credentialType);
      return keyBasedCredentials;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(
         new Join("ADSAuthCredentials", "ADSKeyBasedAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSKeyBasedAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean isCredentialRenewable(BaseCredential credential) {
      return false;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSKeyBasedAuthCredentials", "ADSAuthCredentials");
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new KeyBasedCredentials();
   }
}
