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
import com.manageengine.ads.fw.common.credentials.types.SNMPCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class SNMPCredentialHandler extends BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(SNMPCredentialHandler.class.getName());
   private static SNMPCredentialHandler instance = null;

   public SNMPCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized SNMPCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new SNMPCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new SNMPCredentials();
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      SNMPCredentials credential = new SNMPCredentials();
      credential.setUserName(this.getValue(reqJsonObject.optString("USERNAME_OR_COMMUNITY", null)));
      credential.setSnmpVersion(reqJsonObject.optInt("VERSION"));
      credential.setPort(reqJsonObject.optInt("PORT"));
      credential.setTransportProtocol(this.getValue(reqJsonObject.optString("TRANSPORT_PROTOCOL", null)));
      credential.setEngineID(reqJsonObject.optString("ENGINE_ID", null));
      credential.setSecLevel(reqJsonObject.optInt("SECURITY_LEVEL"));
      credential.setAuthProtocol(reqJsonObject.optString("AUTH_PROTOCOL", null));
      credential.setAuthPhrase(reqJsonObject.optString("AUTH_PHRASE", null));
      credential.setPrivProtocol(reqJsonObject.optString("PRIV_PROTOCOL", null));
      credential.setPrivPhrase(reqJsonObject.optString("PRIV_PHRASE", null));
      return credential;
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Row row = dataObject.getFirstRow("ADSSNMPAuthCredentials");
      row.set("USERNAME_OR_COMMUNITY", ((SNMPCredentials)cred).getUserName());
      row.set("VERSION", ((SNMPCredentials)cred).getSnmpVersion());
      row.set("PORT", ((SNMPCredentials)cred).getPort());
      row.set("TRANSPORT_PROTOCOL", ((SNMPCredentials)cred).getTransportProtocol());
      row.set("ENGINE_ID", ((SNMPCredentials)cred).getEngineID());
      row.set("SECURITY_LEVEL", ((SNMPCredentials)cred).getSecLevel());
      row.set("AUTH_PROTOCOL", ((SNMPCredentials)cred).getAuthProtocol());
      row.set("AUTH_PHRASE", ((SNMPCredentials)cred).getAuthPhrase());
      row.set("PRIV_PROTOCOL", ((SNMPCredentials)cred).getPrivProtocol());
      row.set("PRIV_PHRASE", ((SNMPCredentials)cred).getPrivhrase());
      dataObject.updateRow(row);
      return dataObject;
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      Row baseCredRow = super.addAndGetBaseCredentialRow(credential, dataObject);
      Row snmpRow = new Row("ADSSNMPAuthCredentials");
      snmpRow.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      snmpRow.set("USERNAME_OR_COMMUNITY", ((SNMPCredentials)credential).getUserName());
      snmpRow.set("VERSION", ((SNMPCredentials)credential).getSnmpVersion());
      snmpRow.set("PORT", ((SNMPCredentials)credential).getPort());
      snmpRow.set("TRANSPORT_PROTOCOL", ((SNMPCredentials)credential).getTransportProtocol());
      snmpRow.set("ENGINE_ID", ((SNMPCredentials)credential).getEngineID());
      snmpRow.set("SECURITY_LEVEL", ((SNMPCredentials)credential).getSecLevel());
      snmpRow.set("AUTH_PROTOCOL", ((SNMPCredentials)credential).getAuthProtocol());
      snmpRow.set("AUTH_PHRASE", ((SNMPCredentials)credential).getAuthPhrase());
      snmpRow.set("PRIV_PROTOCOL", ((SNMPCredentials)credential).getPrivProtocol());
      snmpRow.set("PRIV_PHRASE", ((SNMPCredentials)credential).getPrivhrase());
      dataObject.addRow(snmpRow);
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
      SNMPCredentials credential = new SNMPCredentials();
      credential.setAuthCredentialId(credentialId);
      Row snmpCredRow = dataObject.getRow("ADSSNMPAuthCredentials");
      credential.setPort((Integer)snmpCredRow.get("PORT"));
      credential.setTransportProtocol((String)snmpCredRow.get("TRANSPORT_PROTOCOL"));
      credential.setUserName((String)snmpCredRow.get("USERNAME_OR_COMMUNITY"));
      credential.setSnmpVersion((Integer)snmpCredRow.get("VERSION"));
      credential.setEngineID((String)snmpCredRow.get("ENGINE_ID"));
      credential.setSecLevel((Integer)snmpCredRow.get("SECURITY_LEVEL"));
      credential.setAuthProtocol((String)snmpCredRow.get("AUTH_PROTOCOL"));
      credential.setAuthPhrase((String)snmpCredRow.get("AUTH_PHRASE"));
      credential.setPrivProtocol((String)snmpCredRow.get("PRIV_PROTOCOL"));
      credential.setPrivPhrase((String)snmpCredRow.get("PRIV_PHRASE"));
      credential.setCredentialType(this.credentialType);
      return credential;
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(new Join("ADSAuthCredentials", "ADSSNMPAuthCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSSNMPAuthCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSSNMPAuthCredentials", "ADSAuthCredentials");
   }
}
