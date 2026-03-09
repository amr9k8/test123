package com.manageengine.ads.fw.incident.imworkflow.actions.admp;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.types.IMWorkflowRESTTokenCredentials;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.incident.imworkflow.IMCacheManager;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.HttpURLConnection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IMADMPUtil {
   public static Logger logger = Logger.getLogger("ADSLogger");
   public static ADSResourceBundle rb;
   private static Long blockCategory;
   private static IMWorkflowRESTTokenCredentials credential;

   public static Boolean isProductIntegrated() {
      return (Boolean)IMCacheManager.getInstance().getBlockCategory(blockCategory).getJSONObject("INTEGRATION_DETAILS").get("IS_INTEGRATED");
   }

   public static JSONObject checkPrerequisites() {
      JSONObject prerequisiteObject = null;
      if (!isProductIntegrated()) {
         try {
            prerequisiteObject = new JSONObject();
            prerequisiteObject.put("prerequisiteText", rb.getString("ads.incident_workflow.restApiPrerequisiteText"));
            prerequisiteObject.put("helpUrl", rb.getString("ads.incident_workflow.admp_help_url"));
         } catch (Exception var2) {
            logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         }
      }

      return prerequisiteObject;
   }

   static List<HashMap<String, Object>> execute(final String action, final Properties params, Properties blockStatus) {
      List<HashMap<String, Object>> auditMessageList = new LinkedList<>();
      HashMap<String, Object> response = null;

      try {
         if (credential.getAuthToken() != null && !credential.getAuthToken().isEmpty()) {
            try {
               response = getAPIResponse(action, params);
            } catch (Exception var7) {
               logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
               String message = var7.getMessage();
               if (message == null) {
                  message = var7.toString();
               }

               response.put("responseCode", "00000500");
               response.put("responseMessage", rb.getString("ads.incident_workflow.failed") + " " + message);
            }
         }

         auditMessageList.add(handleResponse(response, blockStatus, action, params));
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.toString(), (Throwable)var8);
         auditMessageList.add(new HashMap<String, Object>() {
            {
               this.put("execution_status", 3);
               this.put("message", IMADMPUtil.getAuditMessage(action, 3, params));
            }
         });
      }

      return auditMessageList;
   }

   private static HashMap<String, Object> handleResponse(HashMap response, Properties blockStatus, String action, Properties params) {
      HashMap<String, Object> auditMessage = new HashMap<>();
      String var5 = (String)response.get("responseCode");
      switch (var5) {
         case "00000200":
            blockStatus.put("status", "true");
            auditMessage.put("execution_status", 2);
            auditMessage.put("message", getAuditMessage(action, 2, params));
            break;
         case "00001139":
            logger.log(Level.INFO, "Tight integration not enabled in Active Directory Plus");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params)
                  + " "
                  + rb.getString("REASON")
                  + ": "
                  + rb.getString("ads.incident_workflow.admp_soar_workflow_not_enabled_in_admp")
            );
            break;
         case "00001153":
            logger.log(Level.INFO, "RESTAPI access for ELA is not allowed in Active Directory Plus Limited edition");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params)
                  + " "
                  + rb.getString("REASON")
                  + ": "
                  + rb.getString("ads.incident_workflow.admp_cannot_perform_action_in_ADMP_limited_edition")
            );
            break;
         case "00001138":
            logger.log(Level.INFO, "Integration not enabled in Active Directory Plus");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message", getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_not_integrated")
            );
            break;
         case "00001115":
            logger.log(Level.INFO, "Token invalid. Try again with new access token");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_auth_token.invalid")
            );
            break;
         case "00001114":
            logger.log(Level.INFO, "Token Expired. Try again with new access token");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_auth_token.expired")
            );
            break;
         case "00000524":
         case "00000006":
         case "00000002":
            logger.log(Level.INFO, "Could n't reach ADManager Plus. Check Port, protocol, host in wf credentials");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message", getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_unreachable")
            );
            break;
         case "00000010":
            logger.log(Level.INFO, "Provided domain not found in ADMP");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_domain_not_found")
            );
            break;
         case "00000005":
            logger.log(Level.INFO, "Provided domain is accessible");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_no_domain_access")
            );
            break;
         case "00001118":
            logger.log(Level.INFO, "Requested action cannot be performed by this AuthToken");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message",
               getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString("ads.incident_workflow.admp_no_scope_for_authtoken")
            );
            break;
         default:
            blockStatus.put("status", "false");
            auditMessage.put("execution_status", 3);
            auditMessage.put(
               "message", getAuditMessage(action, 3, params) + " " + rb.getString("REASON") + ": " + rb.getString(response.get("responseMessage").toString())
            );
      }

      return auditMessage;
   }

   private static HashMap getAPIResponse(String action, Properties params) {
      HashMap response = new HashMap();
      response.put("responseCode", "00000500");
      response.put("responseMessage", "ela.report.HTTP_Internal_Server_Error");
      HttpURLConnection connection = null;

      try {
         JSONObject apiSettings = credential.credentialObject(false);
         Long apiId = RestAPIUtil.getAPIId(apiSettings.getLong("PRODUCT_ID"), action);
         JSONObject apiDetails = RestAPIUtil.getAPIDetails(apiId);
         String httpMethod = RestAPIUtil.getAPIRequestMethod(apiDetails);
         apiSettings.put("API_URL", apiDetails.getString("API_URL"));
         StringBuilder url = CommonUtil.constructURL(apiSettings);
         url.append("?PRODUCT_NAME=");
         url.append(StrUtil.encodeURIComponent(CommonUtil.getProductName()));
         Enumeration e = params.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            url.append("&" + key + "=" + params.get(key));
         }

         connection = ADSURLConnection.openADSURLConnection(url.toString(), 75000, httpMethod);
         connection.setDoOutput(true);
         connection.setRequestProperty("Authorization", credential.getAuthToken());
         Integer responseCode = IMUtil.getAPIResponseCode(connection);
         if (responseCode == 200) {
            String responseText = IMUtil.inputStreamToStr(connection.getInputStream());
            if (responseText.trim().startsWith("{")) {
               JSONObject responseJson = new JSONObject(responseText);
               if (responseJson.has("ERROR_CODE")) {
                  response.put("responseCode", responseJson.getString("ERROR_CODE"));
                  response.put("responseMessage", responseText);
               }
            } else {
               JSONArray responseJsonArr = new JSONArray(responseText);
               JSONObject inputFormats = (JSONObject)responseJsonArr.get(0);
               if (!inputFormats.has("status") || !inputFormats.getString("status").equals("1") && !inputFormats.getString("status").equals("SUCCESS")) {
                  if (inputFormats.has("statusMessage")) {
                     response.put("responseCode", String.valueOf(3));
                     response.put("responseMessage", inputFormats.getString("statusMessage"));
                  }
               } else {
                  response.put("responseCode", "00000200");
                  response.put("responseMessage", responseText);
               }
            }
         }

         if (connection != null) {
            connection.disconnect();
         }
      } catch (Exception var13) {
         logger.log(Level.WARNING, "RESTAPI failed with error ", (Throwable)var13);
         response.put("responseCode", var13.getMessage());
         response.put("responseMessage", var13.getMessage());
      }

      return response;
   }

   public static void updateIntegrationDetails(Boolean isIntegrated, IMWorkflowRESTTokenCredentials newCred) {
      try {
         IMCacheManager.getInstance().updateCategoryIntegration(blockCategory, isIntegrated);
         credential = newCred;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "getting product details failed", (Throwable)var3);
      }
   }

   public static String[] getUserDomainNames(String inputUserName, String inputDomainName, String inputDestinationDevice) {
      String[] userDomainName = new String[2];
      String domainName = new String();
      String userName = inputUserName;

      try {
         if (userName.contains("/")) {
            String[] components = userName.split("/");
            userName = components[1];
            domainName = components[0];
         } else if (userName.contains("\\")) {
            String[] components = userName.split("\\\\");
            userName = components[1];
            domainName = components[0];
         }

         if (userName == null || userName.length() == 0 || userName.equals("%USERNAME%") || userName.equals("%HOSTNAME%")) {
            userName = null;
         }

         if (domainName == null || domainName.length() == 0 || domainName.equals("%DOMAIN%")) {
            domainName = inputDomainName;
            if (inputDomainName == null || inputDomainName.length() == 0 || inputDomainName.equals("%DOMAIN%")) {
               if (inputDestinationDevice != null) {
                  Properties credentialDetails = new Properties();
                  credentialDetails.setProperty("credentialType", "windows");
                  credentialDetails.setProperty("destinationDevice", inputDestinationDevice);
                  Properties credentials = IMUtil.getCredentials(credentialDetails, false);
                  if (credentials.get("DOMAIN_NAME") != null && credentials.get("DOMAIN_NAME").toString().length() > 0) {
                     domainName = (String)credentials.get("DOMAIN_NAME");
                  } else {
                     domainName = null;
                  }
               } else {
                  domainName = null;
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Couldn't get username or domain name", (Throwable)var9);
      }

      userDomainName[0] = userName;
      userDomainName[1] = domainName;
      return userDomainName;
   }

   static String getAuditMessage(String action, int status, Properties params) {
      StringBuilder message = new StringBuilder();
      String singleSpace = " ";
      if (status == 2) {
         message.append(rb.getString("ads.incident_workflow.successfully"));
         message.append(singleSpace);
         message.append(rb.getString("ads.incident_workflow.executed"));
         message.append(singleSpace);
      } else {
         message.append(rb.getString("ads.incident_workflow.failed"));
         message.append(singleSpace);
         message.append(rb.getString("ads.incident_workflow.to"));
         message.append(singleSpace);
      }

      if (action.equals("ADD_REMOVE_GROUPS")) {
         if (params.containsKey("addGroup")) {
            action = rb.getString("ads.incident_workflow." + "ADD_USER_TO_GROUP".toLowerCase()) + " : '" + params.get("addGroup") + "'";
         } else if (Boolean.parseBoolean(params.getProperty("isRemoveFromAllGroup"))) {
            action = rb.getString("ads.incident_workflow." + "REMOVE_USER_FROM_GROUP".toLowerCase()) + " : 'All'";
         } else {
            action = rb.getString("ads.incident_workflow." + "REMOVE_USER_FROM_GROUP".toLowerCase()) + " : '" + params.get("removeGroup") + "'";
         }

         message.append(action.toLowerCase());
      } else {
         message.append(rb.getString("ads.incident_workflow." + action.toLowerCase()));
      }

      message.append(singleSpace);
      message.append(rb.getString("ads.incident_workflow.for"));
      message.append(singleSpace);
      message.append((String)params.get("inputFormat"));
      message.append(",");
      message.append(singleSpace);
      message.append(rb.getString("DOMAINNAME"));
      message.append(":");
      message.append(singleSpace);
      message.append((String)params.get("domainName"));
      return message.toString();
   }

   static {
      try {
         blockCategory = IMCacheManager.getInstance().getBlockCategoryId("ads.incident_workflow.admp");
         Long authCredentialId = IMUtil.getAuthCredentialId("ManageEngine ADManager Plus");
         credential = (IMWorkflowRESTTokenCredentials)CredentialHandler.getCredential(authCredentialId);
         rb = I18N.getInstance().getBundle();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, var1.getMessage(), (Throwable)var1);
      }
   }
}
