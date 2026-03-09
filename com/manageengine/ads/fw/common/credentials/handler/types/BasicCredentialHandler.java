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
import com.manageengine.ads.fw.common.credentials.types.BasicCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class BasicCredentialHandler extends BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(BasicCredentialHandler.class.getName());
   private static BasicCredentialHandler instance = null;

   public BasicCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new BasicCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      BasicCredentials credential = new BasicCredentials();
      credential.setUserName(this.getValue(reqJsonObject.optString("USERNAME", reqJsonObject.optString("EMAIL", null))));
      credential.setPassword(reqJsonObject.optString("PASSWORD", null));
      credential.setIsTempCred(Boolean.TRUE);
      return credential;
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSBasicAuthCredentials");
      row.set("USERNAME", ((BasicCredentials)cred).getUserName());
      row.set("PASSWORD", ((BasicCredentials)cred).getPassword());
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public void updateCredential(BaseCredential credential, JSONObject credentialObject) {
      BasicCredentials basicCredential = (BasicCredentials)credential;
      basicCredential.setUserName(credentialObject.optString("USERNAME", credentialObject.optString("EMAIL", basicCredential.getUserName())));
      basicCredential.setPassword(credentialObject.optString("PASSWORD", basicCredential.getPassword()));
   }

   @Override
   public boolean validateCredential(BaseCredential baseCredential, JSONObject additionalProps, String consumerName) throws Exception {
      try {
         CredentialConsumerInterface credentialConsumerImpl = CredentialHandler.getConsumerImpl(consumerName);
         JSONObject moduleProps = credentialConsumerImpl.getConsumerDetailsForCredential(baseCredential);
         if (moduleProps != null) {
            JSONUtil.mergeJSON(additionalProps, moduleProps, false);
         }

         Object credentialValidationObject = credentialConsumerImpl.getBasicTokenValidateRequest(moduleProps, (BasicCredentials)baseCredential);
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         HttpUtil.HttpResult httpResult = credentialExecutionInterface.validateBasicCredential(
            credentialValidationObject, (BasicCredentials)baseCredential, moduleProps
         );
         CredentialHandler.updateCredentialStatus(
            baseCredential, httpResult.isSuccess() ? CredentialConstants.CREDENTIAL_STATUS.ACTIVE : CredentialConstants.CREDENTIAL_STATUS.INACTIVE
         );
         return httpResult.isSuccess();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while validating credential :: " + var9.getMessage(), (Throwable)var9);
         CredentialHandler.updateCredentialStatus(baseCredential, CredentialConstants.CREDENTIAL_STATUS.INACTIVE);
         throw var9;
      }
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(credential, dataObject);
      Row sshRow = new Row("ADSBasicAuthCredentials");
      sshRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      sshRow.set("USERNAME", ((BasicCredentials)credential).getUserName());
      sshRow.set("PASSWORD", ((BasicCredentials)credential).getPassword());
      dataObject.addRow(sshRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         credential.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public Long createNewCredentialEntry(JSONObject credentialObject, Long authCredentialId) throws Exception {
      DataObject dataObject = new WritableDataObject();
      BaseCredential cred = this.getCustomCredential(credentialObject);
      Row baseCredRow;
      if (authCredentialId != -1L) {
         baseCredRow = this.getBaseCredentialRow(authCredentialId);
      } else {
         baseCredRow = super.addAndGetBaseCredentialRow(dataObject, credentialObject);
      }

      Row adsCredentialsRow = new Row("ADSBasicAuthCredentials");
      adsCredentialsRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      adsCredentialsRow.set("USERNAME", ((BasicCredentials)cred).getUserName());
      adsCredentialsRow.set("PASSWORD", ((BasicCredentials)cred).getPassword());
      dataObject.addRow(adsCredentialsRow);
      DBHandler.getPersistenceObject().add(dataObject);
      cred.setAuthCredentialId((Long)baseCredRow.get("AUTH_CREDENTIAL_ID"));
      return cred.getAuthCredentialId();
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      BasicCredentials credential = new BasicCredentials();
      credential.setAuthCredentialId(credentialId);
      Row baseCredRow = dataObject.getRow("ADSAuthCredentials");
      Row sshCredRow = dataObject.getRow("ADSBasicAuthCredentials");
      credential.setCredentialStatus((Long)baseCredRow.get("AUTH_CREDENTIAL_STATUS"));
      credential.setUserName((String)sshCredRow.get("USERNAME"));
      credential.setPassword((String)sshCredRow.get("PASSWORD"));
      credential.setCredentialType(this.credentialType);
      return credential;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSBasicAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSBasicAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSBasicAuthCredentials", "ADSAuthCredentials");
   }

   @Override
   public boolean isCredentialRenewable(BaseCredential credential) {
      return false;
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new BasicCredentials();
   }
}
