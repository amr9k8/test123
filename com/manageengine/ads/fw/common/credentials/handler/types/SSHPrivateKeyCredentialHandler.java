package com.manageengine.ads.fw.common.credentials.handler.types;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.types.SSHCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import org.json.JSONException;
import org.json.JSONObject;

public class SSHPrivateKeyCredentialHandler extends SSHCredentialHandler {
   private static SSHPrivateKeyCredentialHandler instance = null;

   public SSHPrivateKeyCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized SSHPrivateKeyCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new SSHPrivateKeyCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      BaseCredential credential = super.getCredential(reqJsonObject);
      ((SSHCredentials)credential).setPassphrase(reqJsonObject.optString("PASSPHRASE", null));
      return credential;
   }

   @Override
   protected void addAdditionalDetailsToUpdate(BaseCredential cred, Row row) {
      row.set("PASSPHRASE", ((SSHCredentials)cred).getPassphrase());
      row.set("TYPE", "PRIVATE_KEY");
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      super.createNewCredentialEntry(credential, dataObject, false);
      Row sshPrivateKeyRow = dataObject.getFirstRow("ADSSSHAuthCredentials");
      sshPrivateKeyRow.set("PASSPHRASE", ((SSHCredentials)credential).getPassphrase());
      sshPrivateKeyRow.set("TYPE", "PRIVATE_KEY");
      dataObject.updateRow(sshPrivateKeyRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         credential.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   protected void addAdditionalDetailsToCredential(BaseCredential credential, Row sshCredRow) {
      ((SSHCredentials)credential).setPassphrase((String)sshCredRow.get("PASSPHRASE"));
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new SSHCredentials();
   }
}
