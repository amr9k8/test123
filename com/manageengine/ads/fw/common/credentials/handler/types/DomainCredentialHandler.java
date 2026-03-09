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
import com.manageengine.ads.fw.common.credentials.types.DomainCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import org.json.JSONException;
import org.json.JSONObject;

public class DomainCredentialHandler extends BaseCredentialHandler {
   private static DomainCredentialHandler instance = null;

   public DomainCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new DomainCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      DomainCredentials instance = new DomainCredentials();
      if (!reqJsonObject.isNull("IS_AUTH_REQUIRED") && reqJsonObject.optString("IS_AUTH_REQUIRED").equalsIgnoreCase("FALSE")) {
         return instance;
      } else {
         instance.setDomain(this.getValue(reqJsonObject.optString("DOMAIN_NAME", null)));
         instance.setPassword(reqJsonObject.optString("PASSWORD", null));
         instance.setUserName(this.getValue(reqJsonObject.optString("USERNAME", null)));
         JSONObject remoteDevice = reqJsonObject.optJSONObject("REMOTE_DEVICE");
         if (remoteDevice != null && instance.getDomain() == null) {
            instance.setDomain(remoteDevice.optString("DEVICE_NAME"));
         }

         resolveDomainAndUserName(instance);
         return instance;
      }
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSCredentials");
      row.set("USER_NAME", ((DomainCredentials)cred).getUserName());
      row.set("PASSWORD", ((DomainCredentials)cred).getPassword());
      row.set("DOMAIN_NAME", ((DomainCredentials)cred).getDomain());
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential cred, DataObject dataObject, boolean persist) throws Exception {
      resolveDomainAndUserName((DomainCredentials)cred);
      Row baseCredRow = super.addAndGetBaseCredentialRow(cred, dataObject);
      Row adsCredentialsRow = new Row("ADSCredentials");
      adsCredentialsRow.set("USER_NAME", ((DomainCredentials)cred).getUserName());
      adsCredentialsRow.set("PASSWORD", ((DomainCredentials)cred).getPassword());
      adsCredentialsRow.set("DOMAIN_NAME", ((DomainCredentials)cred).getDomain());
      dataObject.addRow(adsCredentialsRow);
      Row adsCredMappingRow = new Row("ADSDomainAuthCredentials");
      adsCredMappingRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      adsCredMappingRow.set("CREDENTIAL_ID", adsCredentialsRow.get("CREDENTIAL_ID"));
      dataObject.addRow(adsCredMappingRow);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         cred.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      Row adsCredentialsRow = dataObject.getRow("ADSCredentials");
      Row baseCredentialRow = dataObject.getRow("ADSAuthCredentials");
      DomainCredentials basicCredential = new DomainCredentials();
      basicCredential.setAuthCredentialId((Long)baseCredentialRow.get("AUTH_CREDENTIAL_ID"));
      basicCredential.setDomain((String)adsCredentialsRow.get("DOMAIN_NAME"));
      basicCredential.setUserName((String)adsCredentialsRow.get("USER_NAME"));
      basicCredential.setPassword((String)adsCredentialsRow.get("PASSWORD"));
      basicCredential.setCredentialType(this.credentialType);
      resolveDomainAndUserName(basicCredential);
      return basicCredential;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSAuthCredentialTypes", new String[]{"AUTH_TYPE_ID"}, new String[]{"AUTH_TYPE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSDomainAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 1));
      selectQuery.addJoin(new Join("ADSDomainAuthCredentials", "ADSCredentials", new String[]{"CREDENTIAL_ID"}, new String[]{"CREDENTIAL_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ADSCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSDomainAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSDomainAuthCredentials", "ADSCredentials", "ADSAuthCredentials");
   }

   public static void resolveDomainAndUserName(DomainCredentials credentials) {
      if (credentials.getUserName() != null && !credentials.getUserName().isEmpty()) {
         String customDomain = null;
         if (credentials.getUserName().contains("@")) {
            customDomain = credentials.getUserName().substring(credentials.getUserName().indexOf("@") + 1, credentials.getUserName().length());
            credentials.setUserName(credentials.getUserName().substring(0, credentials.getUserName().indexOf("@")));
         } else if (credentials.getUserName().contains("\\")) {
            customDomain = credentials.getUserName().substring(0, credentials.getUserName().indexOf("\\"));
            credentials.setUserName(credentials.getUserName().substring(credentials.getUserName().indexOf("\\") + 1, credentials.getUserName().length()));
         } else if (credentials.getUserName().contains("/")) {
            customDomain = credentials.getUserName().substring(0, credentials.getUserName().indexOf("/"));
            credentials.setUserName(credentials.getUserName().substring(credentials.getUserName().indexOf("/") + 1, credentials.getUserName().length()));
         }

         if (customDomain != null) {
            credentials.setDomain(customDomain);
         }
      }
   }

   public static void reSetUserNameFormat(DomainCredentials credentials, String machineName) {
      resolveDomainAndUserName(credentials);
      if (credentials.getUserName() != null) {
         if (credentials.getDomain() != null) {
            credentials.setUserName(credentials.getDomain() + "\\" + credentials.getUserName());
         } else if (machineName != null) {
            credentials.setUserName(machineName + "\\" + credentials.getUserName());
         }
      }
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new DomainCredentials();
   }

   public static DomainCredentials getCredential(String userName, String password, String domain) {
      DomainCredentials credential = new DomainCredentials();
      credential.setUserName(userName);
      credential.setPassword(password);
      credential.setDomain(domain);
      return credential;
   }
}
