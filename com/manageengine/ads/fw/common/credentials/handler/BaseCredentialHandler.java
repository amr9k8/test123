package com.manageengine.ads.fw.common.credentials.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(BaseCredentialHandler.class.getName());
   public CredentialType credentialType;
   private static final String[] ENCRYPTED_KEYS = new String[]{
      "USERNAME", "PASSWORD", "AUTH_TOKEN", "CLIENT_KEY", "SECRET_KEY", "ACCESS_TOKEN", "REFRESH_TOKEN", "USERNAME_OR_COMMUNITY", "AUTH_PHRASE", "PRIV_PHRASE"
   };

   public BaseCredentialHandler(CredentialType type) {
      this.credentialType = type;
   }

   public abstract BaseCredential getCredential(JSONObject var1) throws JSONException;

   public abstract DataObject updateCredential(BaseCredential var1) throws Exception;

   public abstract DataObject createNewCredentialEntry(BaseCredential var1, DataObject var2, boolean var3) throws Exception;

   public abstract BaseCredential getCredential(Long var1, DataObject var2) throws Exception;

   public Long createNewCredentialEntry(JSONObject credential, Long authCredentialId) throws Exception {
      BaseCredential credentialObject = this.getCustomCredential(credential);
      this.createNewCredentialEntry(credentialObject, new WritableDataObject(), true);
      return credentialObject.getAuthCredentialId();
   }

   public BaseCredential getCredential(Long credential, String subType) throws Exception {
      return null;
   }

   public abstract SelectQuery getQuery();

   public Integer verifyCredentials(BaseCredential credential, JSONObject additionalInfo) throws Exception {
      return null;
   }

   public String getCredentialTableName() {
      return this.credentialType.getConfigTableName();
   }

   public BaseCredential getCustomCredential(JSONObject reqJsonObject) throws JSONException {
      BaseCredential credential = this.getCredential(reqJsonObject);
      credential.setCredentialType(this.credentialType);
      credential.setAuthCredName(reqJsonObject.optString("AUTH_CREDENTIAL_NAME", null));
      credential.setDescription(reqJsonObject.optString("DESCRIPTION", null));
      return credential;
   }

   public BaseCredential getCredential(Long credentialId) throws Exception {
      DataObject dataObject = DBHandler.getPersistenceObject().constructDataObject();
      BaseCredential credential = this.getCredential(credentialId, dataObject);
      Row adsAuthRow = dataObject.getRow("ADSAuthCredentials");
      credential.setAuthCredName((String)adsAuthRow.get("AUTH_CREDENTIAL_NAME"));
      credential.setDescription((String)adsAuthRow.get("DESCRIPTION"));
      return credential;
   }

   public abstract BaseCredential getCredentialInstance() throws Exception;

   public void updateCredentialEntry(BaseCredential credential) throws Exception {
      DataObject dataObject = this.updateCredential(credential);
      Row row = dataObject.getFirstRow("ADSAuthCredentials");
      row.set("DESCRIPTION", credential.getDescription());
      dataObject.updateRow(row);
      DBHandler.getPersistenceObject().update(dataObject);
   }

   public boolean deleteCredential(Long credentialId, String... tableNames) {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));

      try {
         DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);

         for (String tableName : tableNames) {
            Row row = dataObject.getRow(tableName);
            dataObject.deleteRow(row);
         }

         DBHandler.getPersistenceObject().update(dataObject);
         return true;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred while deleting credentials", (Throwable)var10);
         return false;
      }
   }

   @Deprecated
   public Row addAndGetBaseCredentialRow(DataObject dataObject) throws DataAccessException {
      return this.addAndGetBaseCredentialRow(null, dataObject);
   }

   public Row addAndGetBaseCredentialRow(BaseCredential credential, DataObject dataObject) throws DataAccessException {
      DataObject authTypeDO = DBUtil.getDataObject("ADSAuthCredentialTypes", "AUTH_TYPE_NAME", this.credentialType.getType());
      Row row = new Row("ADSAuthCredentials");
      row.set("AUTH_TYPE_ID", authTypeDO.getRow("ADSAuthCredentialTypes").get("AUTH_TYPE_ID"));
      row.set("AUTH_CREDENTIAL_NAME", credential != null ? credential.getAuthCredName() : null);
      row.set("LINK_NAME", credential != null ? CredentialHandler.getLinkName(credential.getAuthCredName()) : null);
      row.set("DESCRIPTION", credential != null ? credential.getDescription() : null);
      dataObject.addRow(row);
      return row;
   }

   public Row addAndGetBaseCredentialRow(DataObject dataObject, JSONObject credentialProps) throws Exception {
      DataObject authTypeDO = DBUtil.getDataObject("ADSAuthCredentialTypes", "AUTH_TYPE_NAME", this.credentialType.getType());
      Row row = new Row("ADSAuthCredentials");
      row.set("AUTH_TYPE_ID", authTypeDO.getRow("ADSAuthCredentialTypes").get("AUTH_TYPE_ID"));
      row.set("AUTH_CREDENTIAL_NAME", credentialProps.optString("AUTH_CREDENTIAL_NAME", null));
      row.set(
         "LINK_NAME", credentialProps.has("AUTH_CREDENTIAL_NAME") ? CredentialHandler.getLinkName(credentialProps.getString("AUTH_CREDENTIAL_NAME")) : null
      );
      if (credentialProps.has("AUTH_CREDENTIAL_STATUS")) {
         row.set("AUTH_CREDENTIAL_STATUS", credentialProps.getLong("AUTH_CREDENTIAL_STATUS"));
      }

      row.set("IS_CREDENTIAL_ROTATABLE", credentialProps.optBoolean("IS_CREDENTIAL_ROTATABLE", Boolean.FALSE));
      row.set("IS_VISIBLE", credentialProps.optBoolean("IS_VISIBLE", Boolean.TRUE));
      dataObject.addRow(row);
      return row;
   }

   public Row getBaseCredentialRow(Long authCredentialId) throws Exception {
      return (Row)DBUtil.getRowFromTable("ADSAuthCredentials", "AUTH_CREDENTIAL_ID", authCredentialId);
   }

   public boolean validateCredential(BaseCredential baseCredential, JSONObject moduleProps, String consumerName) throws Exception {
      return false;
   }

   public boolean revokeCredential(Long credentialId, String consumerName, JSONObject moduleProps) throws Exception {
      return false;
   }

   public void rotateCredential(BaseCredential credential, JSONObject moduleProps, String consumerName) throws Exception {
   }

   public synchronized boolean renewCredential(BaseCredential credential, String consumerName) throws Exception {
      return false;
   }

   public synchronized boolean renewCredential(BaseCredential credential, String consumerName, JSONObject additionalProps) throws Exception {
      return false;
   }

   public void updateCredential(BaseCredential credential, JSONObject credentialObject) throws Exception {
   }

   public void updateCredentialObject(BaseCredential credential, JSONObject credentialObject) throws Exception {
   }

   public boolean isCredentialExpired(BaseCredential credential) {
      return Boolean.FALSE;
   }

   public boolean isCredentialRenewable(BaseCredential credential) {
      return Boolean.FALSE;
   }

   public boolean isDuplicateCredential(Object key, String authType, Long authCredentialId) throws Exception {
      return Boolean.FALSE;
   }

   protected String getValue(String value) {
      return value != null ? value.trim() : null;
   }

   public static String[] getEncryptedKeyNames() {
      return ENCRYPTED_KEYS;
   }

   public void executeUpdateQuery(String tableName, Map<String, Object> data, Criteria criteria, boolean... flag) throws Exception {
      JSONObject updateObject = new JSONObject();

      for (Object key : data.keySet()) {
         updateObject.put((String)key, data.get(key));
      }

      DBUtil.updateRow(tableName, criteria, updateObject);
   }
}
