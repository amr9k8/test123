package com.manageengine.ads.fw.common.credentials.handler.types;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.types.GoogleCertAuthCredential;
import com.manageengine.ads.fw.common.db.DBHandler;
import org.json.JSONException;
import org.json.JSONObject;

public class GoogleCertAuthCrdentialHandler extends BaseCredentialHandler {
   private static GoogleCertAuthCrdentialHandler instance = null;

   public GoogleCertAuthCrdentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new GoogleCertAuthCrdentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      GoogleCertAuthCredential googleCredentials = new GoogleCertAuthCredential();
      googleCredentials.setClientKey(reqJsonObject.optString("CLIENT_KEY", reqJsonObject.optString("CLIENT_ID")));
      googleCredentials.setPrivateKey(reqJsonObject.getString("PRIVATE_KEY"));
      googleCredentials.setPrivateKeyId(reqJsonObject.getString("PRIVATE_KEY_ID"));
      googleCredentials.setClientEmail(reqJsonObject.getString("CLIENT_EMAIL"));
      return googleCredentials;
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSGoogleCertAuthCredentials");
      row.set("PRIVATE_KEY", ((GoogleCertAuthCredential)cred).getPrivateKey());
      row.set("PRIVATE_KEY_ID", ((GoogleCertAuthCredential)cred).getPrivateKeyId());
      row.set("CLIENT_EMAIL", ((GoogleCertAuthCredential)cred).getClientEmail());
      row.set("CLIENT_ID", ((GoogleCertAuthCredential)cred).getClientKey());
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(credential, dataObject);
      Row googleCredRow = new Row("ADSGoogleCertAuthCredentials");
      googleCredRow.set("CLIENT_ID", ((GoogleCertAuthCredential)credential).getClientKey());
      googleCredRow.set("PRIVATE_KEY", ((GoogleCertAuthCredential)credential).getPrivateKey());
      googleCredRow.set("PRIVATE_KEY_ID", ((GoogleCertAuthCredential)credential).getPrivateKeyId());
      googleCredRow.set("CLIENT_EMAIL", ((GoogleCertAuthCredential)credential).getClientEmail());
      googleCredRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      dataObject.addRow(googleCredRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         credential.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      Row googleCredRow = dataObject.getRow("ADSGoogleCertAuthCredentials");
      GoogleCertAuthCredential googleCredentials = new GoogleCertAuthCredential();
      googleCredentials.setAuthCredentialId((Long)googleCredRow.get("AUTH_CREDENTIAL_ID"));
      googleCredentials.setClientKey((String)googleCredRow.get("CLIENT_ID"));
      googleCredentials.setPrivateKey((String)googleCredRow.get("PRIVATE_KEY"));
      googleCredentials.setPrivateKeyId((String)googleCredRow.get("PRIVATE_KEY_ID"));
      googleCredentials.setClientEmail((String)googleCredRow.get("CLIENT_EMAIL"));
      googleCredentials.setCredentialType(this.credentialType);
      return googleCredentials;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(
         new Join("ADSAuthCredentials", "ADSGoogleCertAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSGoogleCertAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSGoogleCertAuthCredentials", "ADSAuthCredentials");
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new GoogleCertAuthCredential();
   }
}
