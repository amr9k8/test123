package com.manageengine.idmf.fw.iamapps.server.scim;

import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.entity.ContentType;
import org.json.JSONObject;

public abstract class IDMAbstractBaseSCIMImpl implements IDMSCIMInterface {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractBaseSCIMImpl.class.getName());

   @Override
   public boolean verifySCIMApiDetails(JSONObject scimDetails) throws Exception {
      Boolean isValidSCIMApi = false;

      try {
         HttpResult httpResult = IDMSCIMUtils.processHttpRequest(scimDetails);
         isValidSCIMApi = httpResult.isSuccess() && (httpResult.isContentTypeJSON() || httpResult.getContentType().contains("application/scim+json"));
         if (!isValidSCIMApi) {
            this.getSCIMApiErrorMessage(httpResult, true);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred in verifySCIMApiDetails:: " + var4.getMessage(), (Throwable)var4);
         throw new Exception("idmf.iamapps.scim.error.text");
      }

      return isValidSCIMApi;
   }

   @Override
   public HttpResult processSCIMHttpRequest(JSONObject scimDetails, String method, JSONObject requestEntity) throws Exception {
      String apiUrl = scimDetails.optString("SCIM_API_URL", null);
      String apiKey = scimDetails.optString("SCIM_API_KEY", null);
      String requestEndPoint = scimDetails.optString("REQUEST_END_POINT", "Users");
      Long startIndexParam = scimDetails.optLong("START_INDEX_PARAM", 0L);
      String requestId = scimDetails.optString("REQUEST_ID");
      Long authMethodType = scimDetails.getLong("AUTH_METHOD_TYPE");
      apiUrl = apiUrl + requestEndPoint + (!"".equals(requestId) ? "/" + requestId : "");
      if (method == new HttpGet().getMethod()) {
         if (scimDetails.has("FILTER_USER_NAME")) {
            String userNameValue = scimDetails.getString("FILTER_USER_NAME");
            String filterQueryValue = "userName eq \"" + userNameValue + "\"";
            filterQueryValue = URLEncoder.encode(filterQueryValue, StandardCharsets.UTF_8.toString());
            apiUrl = apiUrl + (userNameValue != null ? "?filter=" + filterQueryValue : "");
         } else {
            apiUrl = apiUrl + (startIndexParam != 0L ? "?startIndex=" + startIndexParam : "");
         }
      }

      JSONObject headerProperties = new JSONObject();
      headerProperties.put("Content-Type", ContentType.APPLICATION_JSON.toString());
      headerProperties.put("Accept", ContentType.APPLICATION_JSON.toString());
      if (authMethodType == IDMSCIMConstants.BEARER_AUTH_TYPE) {
         headerProperties.put("Authorization", "Bearer " + apiKey);
      }

      return HttpUtil.processHttpRequest(apiUrl, method, headerProperties, requestEntity);
   }

   @Override
   public String getSCIMApiErrorMessage(HttpResult httpResult, boolean throwable) throws Exception {
      String scimApiErrorMsg = null;
      int statusCode = httpResult.getStatus();
      if (IDMSCIMHandler.HTTP_INVALID_HOST_STATUS_CODES.contains(statusCode) || httpResult.isSuccess() && httpResult.isContentTypeHTML()) {
         scimApiErrorMsg = "INVALID_SCIM_API_URL";
      }

      if (IDMSCIMHandler.HTTP_INVALID_AUTH_STATUS_CODES.contains(statusCode)) {
         scimApiErrorMsg = "INVALID_SCIM_API_KEY";
      }

      if (scimApiErrorMsg != null && throwable) {
         LOGGER.log(Level.SEVERE, "Error while checking SCIM API Url/Key verification status using REST Calls ");
         throw new Exception(scimApiErrorMsg);
      } else {
         return scimApiErrorMsg;
      }
   }

   @Override
   public String[] getSCIMSchemas(String scimVersion) {
      String[] schemas = null;

      try {
         String schema = "urn:ietf:params:scim:schemas:core:2.0:User";
         if ("V1".equals(scimVersion)) {
            schema = "urn:scim:schemas:core:1.0";
         } else if ("V11".equals(scimVersion)) {
            schema = "urn:scim:schemas:core:1.1";
         }

         schemas = new String[]{schema};
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting SCIM Schemas object :: " + var4.getMessage(), (Throwable)var4);
      }

      return schemas;
   }

   @Override
   public boolean isSAMLRequiredForSCIMConfig() {
      return false;
   }

   @Override
   public long getConsumedLicenseCount(Long appConfigId) {
      return -1L;
   }

   @Override
   public boolean hasMaxLicenseCountField() {
      return false;
   }
}
