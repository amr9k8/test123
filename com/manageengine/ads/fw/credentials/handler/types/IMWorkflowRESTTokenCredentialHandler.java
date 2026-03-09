package com.manageengine.ads.fw.credentials.handler.types;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.types.IMWorkflowRESTTokenCredentials;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.incident.imworkflow.actions.admp.IMADMPUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.HttpURLConnection;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class IMWorkflowRESTTokenCredentialHandler extends BaseCredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(IMWorkflowRESTTokenCredentialHandler.class.getName());
   private static IMWorkflowRESTTokenCredentialHandler instance = null;

   protected IMWorkflowRESTTokenCredentialHandler(CredentialType type) {
      super(type);
   }

   public static synchronized BaseCredentialHandler getInstance(CredentialType type) {
      if (instance == null) {
         instance = new IMWorkflowRESTTokenCredentialHandler(type);
      }

      return instance;
   }

   @Override
   public BaseCredential getCredential(JSONObject reqJsonObject) throws JSONException {
      IMWorkflowRESTTokenCredentials credential = new IMWorkflowRESTTokenCredentials();
      credential.setHost(this.getValue(reqJsonObject.optString("HOST", null)));
      credential.setProtocol(this.getValue(reqJsonObject.optString("PROTOCOL", null)));
      credential.setAuthToken(this.getValue(reqJsonObject.optString("AUTH_TOKEN", null)));
      credential.setDeviceType(this.getValue(reqJsonObject.optString("CRED_TYPE", null)));
      if (reqJsonObject.has("PORT")) {
         credential.setPort(Integer.parseInt(this.getValue(reqJsonObject.optString("PORT"))));
      }

      credential.setCredentialType(this.credentialType);
      return credential;
   }

   @Override
   public DataObject updateCredential(BaseCredential cred) throws Exception {
      IMWorkflowRESTTokenCredentials adsProductCred = (IMWorkflowRESTTokenCredentials)cred;
      SelectQuery selectQuery = this.getQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (this.checkTightIntegration(adsProductCred)) {
         Row row = dataObject.getFirstRow("ADSIMWorkflowRESTTokenCredentials");
         row.set("AUTH_TOKEN", ((IMWorkflowRESTTokenCredentials)cred).getAuthToken());
         row.set("HOST", ((IMWorkflowRESTTokenCredentials)cred).getHost());
         row.set("PROTOCOL", ((IMWorkflowRESTTokenCredentials)cred).getProtocol());
         row.set("PORT", ((IMWorkflowRESTTokenCredentials)cred).getPort());
         dataObject.updateRow(row);
         IMADMPUtil.updateIntegrationDetails(true, adsProductCred);
         return dataObject;
      } else {
         throw new Exception("00001139");
      }
   }

   @Override
   public DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      IMWorkflowRESTTokenCredentials cred = (IMWorkflowRESTTokenCredentials)credential;
      Row baseCredRow = super.addAndGetBaseCredentialRow(credential, dataObject);
      Row adsProductCred = new Row("ADSIMWorkflowRESTTokenCredentials");
      adsProductCred.set("AUTH_CREDENTIAL_ID", baseCredRow.get("AUTH_CREDENTIAL_ID"));
      adsProductCred.set("AUTH_TOKEN", cred.getAuthToken());
      dataObject.addRow(adsProductCred);
      if (persist) {
         dataObject = DBHandler.getPersistenceObject().add(dataObject);
         cred.setAuthCredentialId((Long)dataObject.getFirstRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID"));
      }

      return dataObject;
   }

   @Override
   public BaseCredential getCredential(Long credentialId, DataObject dataObject) throws Exception {
      SelectQuery selectQuery = this.getQuery();
      selectQuery.addSelectColumn(Column.getColumn("ADSIMCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIMCredentialsVsAuthCredentials", "*"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
      selectQuery.addJoin(
         new Join(
            Table.getTable("ADSAuthCredentials"),
            Table.getTable("ADSIMCredentialsVsAuthCredentials"),
            new String[]{"AUTH_CREDENTIAL_ID"},
            new String[]{"AUTH_CREDENTIAL_ID"},
            2
         )
      );
      selectQuery.addJoin(
         new Join(Table.getTable("ADSIMCredentialsVsAuthCredentials"), Table.getTable("ADSIMCredentials"), new String[]{"CRED_ID"}, new String[]{"CRED_ID"}, 2)
      );
      dataObject.append(DBHandler.getPersistenceObject().get(selectQuery));
      IMWorkflowRESTTokenCredentials credential = new IMWorkflowRESTTokenCredentials();
      credential.setAuthCredentialId(credentialId);
      credential.setCredentialType(this.credentialType);
      Row adsProductCred = dataObject.getRow("ADSIMWorkflowRESTTokenCredentials");
      Row adsImCred = dataObject.getRow("ADSIMCredentials");
      credential.setDeviceType((String)adsImCred.get("CRED_TYPE"));
      JSONObject productSettings = JumpToHandler.getProductSettings(credential.getDeviceType());
      JSONObject productDetails = productSettings.getJSONObject(String.valueOf(productSettings.keys().next()));
      credential.setHelp(new JSONObject((String)adsProductCred.get("HELP")));
      credential.setAuthToken((String)adsProductCred.get("AUTH_TOKEN"));
      if (adsProductCred.get("HOST") == null && productDetails.has("HOST")) {
         credential.setHost(productDetails.optString("HOST"));
         credential.setProtocol(productDetails.optString("PROTOCOL").toLowerCase());
         if (productDetails.has("PORT")) {
            credential.setPort(productDetails.getInt("PORT"));
         }

         return credential;
      } else {
         credential.setHost((String)adsProductCred.get("HOST"));
         credential.setProtocol((String)adsProductCred.get("PROTOCOL"));
         credential.setPort((Integer)adsProductCred.get("PORT"));
         return credential;
      }
   }

   @Override
   public SelectQuery getQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      selectQuery.addJoin(
         new Join("ADSAuthCredentials", "ADSIMWorkflowRESTTokenCredentials", new String[]{"AUTH_CREDENTIAL_ID"}, new String[]{"AUTH_CREDENTIAL_ID"}, 2)
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIMWorkflowRESTTokenCredentials", "*"));
      return selectQuery;
   }

   @Override
   public boolean deleteCredential(Long credentialId, String... tableNames) {
      return super.deleteCredential(credentialId, "ADSIMWorkflowRESTTokenCredentials", "ADSAuthCredentials");
   }

   public boolean checkTightIntegration(IMWorkflowRESTTokenCredentials credential) throws Exception {
      HttpURLConnection connection = null;
      JSONObject apiSettings = credential.credentialJson(false);
      JSONObject apiDetails = RestAPIUtil.getAPIDetails(apiSettings.getLong("PRODUCT_ID"), "IS_TRUSTED_PRODUCT");
      apiSettings.put("API_URL", apiDetails.getString("API_URL"));
      StringBuilder url = CommonUtil.constructURL(apiSettings);
      url.append("?PRODUCT_NAME=" + StrUtil.encodeURIComponent(CommonUtil.getProductName()));
      connection = ADSURLConnection.openADSURLConnection(url.toString(), 75000, "GET");
      connection.setDoOutput(true);
      connection.setRequestProperty("Authorization", apiSettings.getString("AUTH_TOKEN"));
      Integer responseCode = IMUtil.getAPIResponseCode(connection);
      JSONObject responseJSON = null;
      if (responseCode == 200) {
         responseJSON = new JSONObject(IMUtil.inputStreamToStr(connection.getInputStream()));
      } else if (responseCode == 400) {
         throw new Exception("00000004");
      }

      if (connection != null) {
         connection.disconnect();
      }

      if (responseJSON != null) {
         if (responseJSON.has("isTrustedProduct")) {
            return responseJSON.optBoolean("isTrustedProduct");
         } else {
            throw new Exception(responseJSON.getString("ERROR_CODE"));
         }
      } else {
         throw new Exception("Internal_Server_Error");
      }
   }

   @Override
   public BaseCredential getCredentialInstance() throws JSONException {
      return new IMWorkflowRESTTokenCredentials();
   }
}
