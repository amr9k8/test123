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
import com.manageengine.ads.fw.common.credentials.types.SSHCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import org.json.JSONException;
import org.json.JSONObject;

public class SSHCredentialHandler extends BaseCredentialHandler {
   private static SSHCredentialHandler instance = null;

   public SSHCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized SSHCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new SSHCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      SSHCredentials credential = new SSHCredentials();
      credential.setUserName(this.getValue(reqJsonObject.optString("USERNAME", null)));
      credential.setAuthChallenge(reqJsonObject.optString("AUTH_CHALLENGE", null));
      credential.setPassphrase(reqJsonObject.optString("PASSPHRASE", null));
      credential.setPort(reqJsonObject.optInt("PORT"));
      credential.setCredentialType(this.credentialType);
      return credential;
   }

   protected void addAdditionalDetailsToUpdate(BaseCredential cred, Row row) {
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSSSHAuthCredentials");
      row.set("USERNAME", ((SSHCredentials)cred).getUserName());
      row.set("AUTH_CHALLENGE", ((SSHCredentials)cred).getAuthChallenge());
      row.set("PASSPHRASE", ((SSHCredentials)cred).getPassphrase());
      row.set("PORT", ((SSHCredentials)cred).getPort());
      this.addAdditionalDetailsToUpdate(cred, row);
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(credential, dataObject);
      Row sshRow = new Row("ADSSSHAuthCredentials");
      sshRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      sshRow.set("USERNAME", ((SSHCredentials)credential).getUserName());
      sshRow.set("AUTH_CHALLENGE", ((SSHCredentials)credential).getAuthChallenge());
      sshRow.set("PASSPHRASE", ((SSHCredentials)credential).getPassphrase());
      sshRow.set("PORT", ((SSHCredentials)credential).getPort());
      dataObject.addRow(sshRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         credential.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   protected void addAdditionalDetailsToCredential(BaseCredential credential, Row sshCredRow) {
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      SSHCredentials credential = new SSHCredentials();
      credential.setAuthCredentialId(credentialId);
      Row sshCredRow = dataObject.getRow("ADSSSHAuthCredentials");
      credential.setUserName((String)sshCredRow.get("USERNAME"));
      credential.setAuthChallenge((String)sshCredRow.get("AUTH_CHALLENGE"));
      credential.setPassphrase((String)sshCredRow.get("PASSPHRASE"));
      credential.setPort((Integer)sshCredRow.get("PORT"));
      credential.setCredentialType(this.credentialType);
      this.addAdditionalDetailsToCredential(credential, sshCredRow);
      return credential;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSSSHAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSSSHAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSSSHAuthCredentials", "ADSAuthCredentials");
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new SSHCredentials();
   }
}
