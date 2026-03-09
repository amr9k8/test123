package com.manageengine.idmf.fw.iamapps.server.scim;

import com.manageengine.ads.fw.common.util.HttpUtil.HttpResult;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMSCIMUtils {
   private static final Logger LOGGER = Logger.getLogger(IDMSCIMUtils.class.getName());

   public static IDMSCIMAppUser createUser(JSONObject scimDetails, JSONObject userProps) {
      HttpResult httpResult = null;
      IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
      IDMSCIMAppUser idmscimAppUser = IDMSCIMAppUser.getInstance();
      String userEmail = userProps.optString("EMAIL", null);

      try {
         String userId = getUserId(scimDetails, userProps);
         IDMSCIMInterface idmscimInterface = IDMAPIFactory.getIdmSCIMImpl();
         userProps = constructUserObject(scimDetails, userProps);
         scimDetails.remove("START_INDEX_PARAM");
         scimDetails.remove("FILTER_USER_NAME");
         if (scimDetails.has("REQUEST_ID")) {
            scimDetails.remove("REQUEST_ID");
         }

         if (!userProps.has("INVALID_EMAIL_ID")) {
            if (userId == null) {
               httpResult = idmscimInterface.processSCIMHttpRequest(scimDetails, new HttpPost().getMethod(), userProps);
            } else if (applicationsInterface.isUpdateUserAllowedWhileCreateUser() && userId != null) {
               scimDetails.put("REQUEST_ID", userId);
               httpResult = idmscimInterface.processSCIMHttpRequest(scimDetails, new HttpPut().getMethod(), userProps);
               if (!httpResult.isSuccess()) {
                  httpResult = idmscimInterface.processSCIMHttpRequest(scimDetails, new HttpPatch().getMethod(), userProps);
               }
            }

            if (httpResult != null) {
               LOGGER.log(
                  Level.INFO,
                  "Response status from the application while creating the user (" + userEmail + "): " + (httpResult.isSuccess() ? "SUCCESS" : "FAILURE")
               );
               if (httpResult.isSuccess()) {
                  idmscimAppUser.setProvisioningStatus(IDMSCIMConstants.ProvisioningStatus.SUCCESS);
                  idmscimAppUser.setProvisioningRemarks("idmf.common.text.success");
                  idmscimAppUser.setUserAppExternalId(httpResult.getContentAsJSONObject().get("id").toString());
               } else {
                  idmscimAppUser.setProvisioningStatus(IDMSCIMConstants.ProvisioningStatus.FAILURE);
                  idmscimAppUser.setProvisioningRemarks(constructProvisioningErrorRemark(httpResult.getStatus()));
                  idmscimAppUser.setUserAppExternalId("-1");
               }
            } else {
               idmscimAppUser.setProvisioningStatus(IDMSCIMConstants.ProvisioningStatus.USER_EXISTS);
               idmscimAppUser.setProvisioningRemarks(IDMSCIMUtils.ErrorRemarks.SCIM_USER_EXISTS.getRemarks());
               idmscimAppUser.setUserAppExternalId(userId);
            }
         } else {
            idmscimAppUser.setProvisioningStatus(IDMSCIMConstants.ProvisioningStatus.INVALID_EMAIL_ID);
            idmscimAppUser.setProvisioningRemarks(IDMSCIMUtils.ErrorRemarks.INVALID_EMAIL_ID.getRemarks());
            idmscimAppUser.setUserAppExternalId("-1");
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while adding user to application " + var8.getMessage(), (Throwable)var8);
      }

      return idmscimAppUser;
   }

   public static Boolean deleteUser(JSONObject scimDetails, JSONObject userProps) {
      try {
         String userId = getUserId(scimDetails, userProps);
         if (userId != null) {
            scimDetails.put("REQUEST_ID", userId);
            HttpResult httpResult = processHttpRequest(scimDetails, new HttpDelete().getMethod());
            return httpResult.isSuccess();
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while deleting user from the application " + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   public static String getUserId(JSONObject scimDetails, JSONObject userProps) {
      String userExternalAppId = null;

      try {
         if (scimDetails.has("REQUEST_ID")) {
            scimDetails.remove("REQUEST_ID");
         }

         scimDetails.put("FILTER_USER_NAME", userProps.getString("USER_NAME"));
         HttpResult httpResult = processHttpRequest(scimDetails);
         if (httpResult.isSuccess()) {
            JSONObject responseJSON = new JSONObject(httpResult.getContent());
            if (responseJSON.has("Resources")) {
               JSONArray resourcesArray = responseJSON.getJSONArray("Resources");
               if (resourcesArray.length() > 0) {
                  JSONObject resourcesObject = resourcesArray.getJSONObject(0);
                  userExternalAppId = resourcesObject.get("id").toString();
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "Error while getting user id: ", (Throwable)var7);
      }

      return userExternalAppId;
   }

   public static JSONObject getUserDetails(JSONObject scimDetails) {
      JSONObject userDetails = new JSONObject();

      try {
         scimDetails.put("REQUEST_END_POINT", "Users");
         HttpResult httpResult = processHttpRequest(scimDetails);
         if (httpResult.isSuccess()) {
            JSONObject responseJSON = new JSONObject(httpResult.getContent());
            userDetails.put("USER_NAME", responseJSON.optString("userName", null));
            userDetails.put("ACTIVE", responseJSON.getBoolean("active"));
            JSONObject nameJsonObj = responseJSON.getJSONObject("name");
            userDetails.put("FIRST_NAME", nameJsonObj.optString("givenName"));
            userDetails.put("FIRST_NAME", nameJsonObj.optString("familyName"));
            JSONArray emailArray = (JSONArray)responseJSON.get("emails");

            for (int j = 0; j < emailArray.length(); j++) {
               JSONObject emailObject = emailArray.getJSONObject(j);
               String email = emailObject.optString("value", null);
               Boolean isPrimaryEmail = emailObject.optBoolean("primary", false);
               if (isPrimaryEmail) {
                  userDetails.put("EMAIL", email);
               }
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Error while getting user specific details from application " + var10.getMessage(), (Throwable)var10);
      }

      return userDetails;
   }

   public static String getSCIMApiErrorMessage(HttpResult httpResult) throws Exception {
      IDMSCIMInterface idmscimInterface = IDMAPIFactory.getIdmSCIMImpl();
      return idmscimInterface.getSCIMApiErrorMessage(httpResult, false);
   }

   public static HttpResult processHttpRequest(JSONObject scimDetails) throws Exception {
      return processHttpRequest(scimDetails, new HttpGet().getMethod());
   }

   public static HttpResult processHttpRequest(JSONObject scimDetails, String method) throws Exception {
      IDMSCIMInterface idmscimInterface = IDMAPIFactory.getIdmSCIMImpl();
      return idmscimInterface.processSCIMHttpRequest(scimDetails, method, new JSONObject());
   }

   public static JSONObject constructUserObject(JSONObject scimDetails, JSONObject userProps) throws Exception {
      JSONObject userJsonObj = new JSONObject();
      JSONObject nameObj = new JSONObject();
      nameObj.put("formatted", userProps.optString("FIRST_NAME", null) + userProps.optString("LAST_NAME", null));
      nameObj.put("givenName", userProps.optString("FIRST_NAME", null));
      nameObj.put("familyName", !"".equals(userProps.optString("LAST_NAME")) ? userProps.optString("LAST_NAME", null) : userProps.optString("FIRST_NAME", null));
      JSONObject emailObj = new JSONObject();
      emailObj.put("value", getValidMailId(userProps, userJsonObj));
      emailObj.put("primary", true);
      JSONArray emailArray = new JSONArray();
      emailArray.put(emailObj);
      userJsonObj.put("emails", emailArray);
      IDMSCIMInterface idmscimInterface = IDMAPIFactory.getIdmSCIMImpl();
      String[] schemas = idmscimInterface.getSCIMSchemas(scimDetails.optString("SCIM_VERSION"));
      userJsonObj.put("schemas", schemas);
      userJsonObj.put("userName", userProps.optString("USER_NAME", null));
      userJsonObj.put("name", nameObj);
      userJsonObj.put("active", userProps.optBoolean("ACTIVE", true));
      if (userProps.has("EXTERNAL_ID")) {
         userJsonObj.put("externalId", userProps.optString("EXTERNAL_ID", null));
      }

      return userJsonObj;
   }

   public static String getValidMailId(JSONObject userProps, JSONObject userJsonObj) {
      String mailId = "";
      if (userProps.has("EMAIL") && StrUtil.isValidEmailID(userProps.optString("EMAIL"))) {
         mailId = userProps.optString("EMAIL");
      } else if (userProps.has("USER_NAME") && StrUtil.isValidEmailID(userProps.optString("USER_NAME"))) {
         mailId = userProps.optString("USER_NAME");
      } else {
         userJsonObj.put("INVALID_EMAIL_ID", true);
      }

      return mailId;
   }

   public static String constructProvisioningErrorRemark(Integer statusCode) {
      String remark = null;
      if (statusCode.intValue() >= IDMSCIMConstants.SERVER_DOWN) {
         remark = Enum.valueOf(IDMSCIMUtils.ErrorRemarks.class, "SCIM_ERROR_" + IDMSCIMConstants.SERVER_DOWN).getRemarks();
      } else if (IDMSCIMConstants.SCIM_POSSIBLE_ERRORS.contains(statusCode)) {
         remark = Enum.valueOf(IDMSCIMUtils.ErrorRemarks.class, "SCIM_ERROR_" + statusCode).getRemarks();
      } else if (!IDMSCIMHandler.isSuccess(statusCode)) {
         remark = Enum.valueOf(IDMSCIMUtils.ErrorRemarks.class, "SCIM_ERROR_DEFAULT").getRemarks();
      }

      return remark;
   }

   public static enum ErrorRemarks {
      SCIM_ERROR_400("400", "idmf.iamapps.scim.assignment.bad_request"),
      SCIM_ERROR_401("401", "idmf.iamapps.scim.assignment.license_or_token_expiration"),
      SCIM_ERROR_408("408", "idmf.iamapps.scim.assignment.request_time_out"),
      SCIM_ERROR_409("409", "idmf.iamapps.scim.assignment.conflict"),
      SCIM_ERROR_429("429", "idmf.iamapps.scim.assignment.rate_limit"),
      SCIM_ERROR_500("50X", "idmf.iamapps.scim.assignment.common_error"),
      SCIM_ERROR_DEFAULT("XXX", "idmf.iamapps.scim.assignment.common_error"),
      SCIM_USER_EXISTS("XXX", "idmf.iamapps.scim.assignment.existing_user"),
      SCIM_USER_RETRY_LIMIT_REACHED("XXX", "idmf.iamapps.scim.assignment.retry_limit_reached"),
      SCIM_MAX_LICENSE_REACHED("XXX", "idmf.iamapps.scim.assignment.max_license_reached"),
      INVALID_EMAIL_ID("XXX", "idmf.iamapps.scim.assignment.insufficient_data");

      String httpStatus;
      String remarks;

      private ErrorRemarks(String httpStatus, String remarks) {
         this.httpStatus = httpStatus;
         this.remarks = remarks;
      }

      public String getRemarks() {
         return this.remarks;
      }
   }
}
