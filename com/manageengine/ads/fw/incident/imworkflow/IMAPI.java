package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.incident.imworkflow.actions.IMBlockAction;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class IMAPI {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static volatile IMAPI instance = null;

   public static IMAPI getInstance() {
      if (instance == null) {
         synchronized (IMAPI.class) {
            if (instance == null) {
               instance = new IMAPI();
            }
         }
      }

      return instance;
   }

   public String getIMWorkflowTemplates(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject params = new JSONObject(request.getParameter("params"));
      JSONObject resultJSON = new JSONObject();
      Long userId = AuthUtil.getUserCredential().getUserId();
      if (!IMUtil.isAuthorised("GET_TEMPLATES", userId)) {
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         if (params.optBoolean("IS_INIT", false)) {
            IMUtil.addDelegationDetails(resultJSON, userId);
            int range = resultJSON.optInt("RANGE", -1);
            if (range != -1) {
               params.put("RANGE", range);
            }
         }

         IMUtil.getTemplateTableData(userId, params, resultJSON, rb);
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String getIMWorkflowTemplatesList(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = null;
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         requestHandler = new ClientRequestHandler(request, response);
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject params = new JSONObject(requestHandler.getRequestParameter("params"));
         JSONObject resultJSON = new JSONObject();
         Boolean includeDisabled = params.optBoolean("includeDisabled", false);
         Long userId = AuthUtil.getUserCredential().getUserId();
         if (!IMUtil.isAuthorised("GET_TEMPLATES", userId)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            if (params.optBoolean("IS_INIT", false)) {
               IMUtil.addDelegationDetails(resultJSON, userId);
               int range = resultJSON.optInt("RANGE", -1);
               if (range != -1) {
                  params.put("RANGE", range);
               }
            }

            JSONArray responseJSON = IMUtil.getTemplateListJSON(userId, params, includeDisabled, rb);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            responseBuilder.setResponse(responseJSON);
         }
      } catch (BaseStatusCode var11) {
         responseBuilder.setStatus(var11);
      } catch (Exception var12) {
         LOGGER.log(Level.INFO, "Exception in IMAPI.getIMWorkflowTemplatesList : ", (Throwable)var12);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getIMBlockDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject returnJson = new JSONObject();
      JSONArray returnArr = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (!IMUtil.isAuthorised("GET_BLOCK_DETAILS", AuthUtil.getUserCredential().getUserId())) {
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         HashMap<Long, JSONObject> blockCategoryList = IMCacheManager.getInstance().getBlockCategoryList();

         for (Long blockCategoryId : blockCategoryList.keySet()) {
            JSONObject blockCategoryObj = new JSONObject(blockCategoryList.get(blockCategoryId).toString());
            blockCategoryObj.put("NAME", rb.getString(blockCategoryObj.optString("NAME", null)));
            JSONArray blockJsonArr = IMCacheManager.getInstance().getBlocksForCategory(blockCategoryId);
            JSONArray tempArr = new JSONArray();

            for (int i = 0; i < blockJsonArr.length(); i++) {
               JSONObject blockJson = new JSONObject(blockJsonArr.getJSONObject(i).toString());
               blockJson.put("NAME", rb.getString(blockJson.optString("NAME", null)));
               String blockHandler = (String)blockJson.get("BLOCK_HANDLER_CLASS");
               Class blockHandlerClass = Class.forName(blockHandler);
               IMBlockAction imBlockAction = (IMBlockAction)blockHandlerClass.newInstance();
               JSONObject prerequisitesObject = imBlockAction.checkPrerequisites(blockJson);
               if (prerequisitesObject != null) {
                  blockJson.put("Prerequisite", true);
                  blockJson.put("prerequisiteObject", prerequisitesObject);
               } else {
                  blockJson.put("Prerequisite", false);
               }

               JSONArray inputDetails = blockJson.getJSONArray("inputDetails");

               for (int j = 0; j < inputDetails.length(); j++) {
                  JSONObject inputDetail = inputDetails.getJSONObject(j);
                  inputDetail.put("VALUE", inputDetail.optString("VALUE", null));
                  inputDetail.put("LABEL", rb.getString(inputDetail.optString("LABEL", null)));
                  if (inputDetail.has("HELP_TEXT")) {
                     inputDetail.put("HELP_TEXT", rb.getString(inputDetail.optString("HELP_TEXT", null)));
                  }

                  if (inputDetail.has("PLACE_HOLDER_TEXT")) {
                     inputDetail.put("PLACE_HOLDER_TEXT", rb.getString(inputDetail.optString("PLACE_HOLDER_TEXT", null)));
                  }

                  inputDetail.put(
                     "MAX_LEN_TEXT",
                     rb.handleGetObject(
                        "ads.incident_workflow.label_max_length", new String[]{inputDetail.optString("LABEL", null), inputDetail.get("MAX_LENGTH").toString()}
                     )
                  );
                  JSONArray inputOptions = inputDetail.getJSONArray("OPTIONS");

                  for (int ind = 0; ind < inputOptions.length(); ind++) {
                     JSONObject option = inputOptions.getJSONObject(ind);
                     option.put("LABEL", rb.getString(option.optString("LABEL", null)));
                  }

                  JSONArray inputMacros = inputDetail.getJSONArray("MACROS");

                  for (int ind = 0; ind < inputMacros.length(); ind++) {
                     JSONObject macro = inputMacros.getJSONObject(ind);
                     macro.put("title", rb.getString(macro.optString("title", null)));
                  }
               }

               tempArr.put(blockJson);
            }

            blockCategoryObj.put("BLOCKS", tempArr);
            returnArr.put(blockCategoryObj);
            returnJson.put("blockCategoryList", returnArr);
            returnJson.put("allOptionsList", IMUtil.getInputOptions("ALL_FIELDS"));
         }

         CommonUtil.setResponseJSON(response, returnJson.toString());
         return null;
      }
   }

   public String saveIMDataTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      JSONObject templateData = new JSONObject(request.getParameter("templateData"));
      Long userId = AuthUtil.getUserCredential().getUserId();
      if (IMUtil.isAuthorised("SAVE_TEMPLATE", request)
         && (!templateData.optBoolean("isEdit", false) || IMUtil.isAllowedToEditTemplate(templateData.getLong("TEMPLATE_ID"), userId))) {
         if (templateData.optBoolean("isEdit", false)) {
            templateData.put("LAST_MODIFIED", System.currentTimeMillis());
            IMUtil.updateIMDataTemplate(templateData, userId, Boolean.parseBoolean(request.getParameter("isOverwrite")));
         } else {
            templateData.put("CREATED_BY", AuthUtil.getUserCredential().getUserId());
            templateData.put("CREATED_ON", System.currentTimeMillis());
            templateData.put("LAST_MODIFIED", System.currentTimeMillis());
            templateData.put("STATUS", 1);
            IMDataTemplate templateObj = new IMDataTemplate(templateData);
            IMUtil.saveIMDataTemplate(templateObj, userId);
         }

         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String checkTemplateName(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject params = new JSONObject(request.getParameter("params"));
      String templateName = params.optString("templateName", null);
      if (templateName != null) {
         templateName = templateName.trim();
      }

      JSONObject returnJson = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (!IMUtil.isAuthorised("CHECK_TEMPLATE_NAME", AuthUtil.getUserCredential().getUserId())) {
         returnJson.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, returnJson.toString());
         return null;
      } else {
         if (!params.optBoolean("skipNameCheck", false)) {
            returnJson.put("isExists", IMUtil.checkTemplateName(templateName, rb));
         } else {
            returnJson.put("isExists", false);
         }

         boolean isEdit = params.optBoolean("isEdit", false);
         boolean isConfigured = false;
         if (isEdit) {
            Long templateId = params.getLong("templateId");
            JSONObject json = IMUtil.checkTemplateStatus(templateId, I18N.getInstance().getBundle(request));
            if (json.has("message")) {
               isConfigured = true;
            }
         }

         returnJson.put("isConfigured", isConfigured);
         CommonUtil.setResponseJSON(response, returnJson.toString());
         return null;
      }
   }

   public String copyTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject resultJSON = new JSONObject();
      Boolean lengthFlag = false;
      Long userId = AuthUtil.getUserCredential().getUserId();
      Long templateId = Long.parseLong(request.getParameter("templateId"));
      if (IMUtil.isAuthorised("COPY_TEMPLATES", userId) && IMUtil.isAllowedToViewTemplate(templateId, userId)) {
         IMDataTemplate templateObj = new IMDataTemplate();
         templateObj.init(templateId, true);
         if (templateObj.getStatus() == 3) {
            resultJSON.put("eSTATUS", rb.getString("ads.incident_workflow.error_occured"));
            CommonUtil.setResponseJSON(response, resultJSON.toString());
            return null;
         } else {
            String templateName = rb.getString(templateObj.getTemplateName());
            templateName = rb.handleGetObject("ads.incident_workflow.template.copy_of_template", new String[]{templateName});
            if (templateName.length() > 250) {
               lengthFlag = true;
            }

            while (IMUtil.checkTemplateName(templateName, rb) && !lengthFlag) {
               templateName = rb.handleGetObject("ads.incident_workflow.template.copy_of_template", new String[]{templateName});
               if (templateName.length() > 250) {
                  lengthFlag = true;
               }
            }

            if (lengthFlag) {
               resultJSON.put("eSTATUS", rb.getString("ads.incident_workflow.template_name_exceed_250"));
               CommonUtil.setResponseJSON(response, resultJSON.toString());
               return null;
            } else {
               templateObj.setTemplateName(templateName);
               templateObj.setCreatedOn(System.currentTimeMillis());
               templateObj.setLastModified(System.currentTimeMillis());
               templateObj.setCreatedBy(userId);
               IMUtil.saveIMDataTemplate(templateObj, userId);
               CommonUtil.setResponseJSON(response, resultJSON.toString());
               return null;
            }
         }
      } else {
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String getBlockDataForEdit(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(AuthUtil.getUserCredential().getUserId());
      if (request.getParameterMap().containsKey("setLocaleUsingHttp")) {
         HttpSession session = request.getSession();
         Locale locale = (Locale)session.getAttribute("USER_LOCALE");
         rb = I18N.getInstance().getBundle(locale);
      }

      if (!IMUtil.isAuthorised("GET_BLOCKS_FOR_EDIT", AuthUtil.getUserCredential().getUserId())) {
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         Long templateId = Long.parseLong(request.getParameter("templateId"));
         resultJSON.put("wfBlockList", IMUtil.getBlockDataForEdit(templateId, rb));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String updateTemplateStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      JSONObject params = new JSONObject(request.getParameter("params"));
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      Long userId = AuthUtil.getUserCredential().getUserId();
      if (IMUtil.isAuthorised("UPDATE_TEMPLATE_STATUS", userId)
         && IMUtil.isAllowedToEditTemplate(params.getLong("templateId"), userId, params.optString("action", null))) {
         params.put("USER_ID", userId);
         resultJSON = IMUtil.updateTemplateStatus(params, I18N.getInstance().getBundle(request));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String checkTemplateStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      if (!IMUtil.isAuthorised("CHECK_TEMPLATE_STATUS", AuthUtil.getUserCredential().getUserId())) {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long templateId = params.getLong("templateId");
         resultJSON = IMUtil.checkTemplateStatus(templateId, I18N.getInstance().getBundle(request));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String addWFCredential(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String type = request.getParameter("type");
      JSONObject credentials = new JSONObject(request.getParameter("credentials"));
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);
      clientRequestHandler.resolveDefaultEncytdFields(
         credentials, "USERNAME", "PASSWORD", "AUTH_CHALLENGE", "AUTH_TOKEN", "USERNAME_OR_COMMUNITY", "AUTH_PHRASE", "PRIV_PHRASE"
      );
      Boolean isEdit = Boolean.parseBoolean(request.getParameter("isEdit"));
      JSONObject resultJSON = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (!IMUtil.isAuthorised("ADD_WF_CRED", AuthUtil.getUserCredential().getUserId())) {
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         HashMap addStatus = IMUtil.addWFCredential(type, credentials, isEdit);
         Long authId = 0L;
         String statusCode = "-1";
         if (addStatus.containsKey("AUTH_ID")) {
            authId = ((Number)addStatus.get("AUTH_ID")).longValue();
         }

         if (addStatus.containsKey("STATUS_CODE")) {
            statusCode = addStatus.get("STATUS_CODE").toString();
         }

         switch (statusCode) {
            case "0":
               resultJSON.put("updated", "ember_password_update_success");
               resultJSON.put("AUTH_CREDENTIAL_ID", authId);
               break;
            case "00001139":
               resultJSON.put("eSTATUS", "ember_admp_soar_workflow_not_enabled_in_admp");
               break;
            case "00001153":
               resultJSON.put("eSTATUS", "ember_admp_cannot_save_limited_edition_details");
               break;
            case "00001138":
               resultJSON.put("eSTATUS", "ember_admp_integration_not_enabled");
               break;
            case "00000524":
               resultJSON.put("eSTATUS", "ads.admin.product_settings.connection.select_protocol.https_range");
               resultJSON.put("AUTH_CREDENTIAL_ID", authId);
               break;
            case "00000004":
               resultJSON.put("eSTATUS", "ads.restapi.mailapi.error.invalid_settings");
               break;
            case "00001115":
               resultJSON.put("eSTATUS", "ads.common.error.invalid_token");
               break;
            case "00000002":
               resultJSON.put("eSTATUS", "ads.admin.product_settings.connection.access_url_alert");
               break;
            case "00000001":
               resultJSON.put("eSTATUS", "ads.admin.product_settings.connection.select_port.unable_to_reach");
               break;
            case "00000006":
               resultJSON.put("eSTATUS", "ads.admin.product_settings.connection.refused_check_protocol");
               break;
            case "00001114":
               resultJSON.put("eSTATUS", "ads.admin.apisettings.expired_authtoken");
               break;
            case "-1":
            default:
               resultJSON.put("eSTATUS", "ember_something_went_wrong_check_compatibility_error");
         }

         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String getCredentialList(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      if (!IMUtil.isAuthorised("GET_CRED", AuthUtil.getUserCredential().getUserId())) {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         resultJSON.put("credentialList", IMUtil.getCredentialList(I18N.getInstance().getBundle(request)));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String editTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long templateId = Long.parseLong(request.getParameter("templateId"));
      if (IMUtil.isAuthorised("EDIT_TEMPLATE", request) && IMUtil.isAllowedToEditTemplate(templateId, AuthUtil.getUserCredential().getUserId())) {
         IMDataTemplate templateObj = new IMDataTemplate();
         templateObj.init(templateId);
         JSONObject resultJSON = templateObj.serializeToJson();
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String getTemplateExecution(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultJSON = new JSONObject();
      Long userId = AuthUtil.getUserCredential().getUserId();
      if (IMUtil.isAuthorised("GET_TEMPLATE_EXECUTION", userId) && IMUtil.isAllowedToViewTemplate(Long.parseLong(request.getParameter("templateId")), userId)) {
         resultJSON = IMUtil.getExecutionHistory(
            Long.parseLong(request.getParameter("templateId")),
            Integer.parseInt(request.getParameter("startIndex")),
            Integer.parseInt(request.getParameter("range")),
            Long.parseLong(request.getParameter("startTime")),
            Long.parseLong(request.getParameter("endTime")),
            I18N.getInstance().getBundle(request),
            Integer.parseInt(request.getParameter("resultFilter")),
            request.getSession(),
            request.getParameter("searchText")
         );
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String getTemplateExecutionAudit(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long executionId = Long.parseLong(request.getParameter("executionId"));
      JSONObject resultJSON = new JSONObject();
      if (!IMUtil.isAuthorised("GET_TEMPLATE_EXEC_AUDIT", AuthUtil.getUserCredential().getUserId())) {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         resultJSON = IMUtil.getTemplateExecutionAudit(executionId, I18N.getInstance().getBundle(request), request.getSession());
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      }
   }

   public String uploadFile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (!IMUtil.isAuthorised("UPLOAD_FILE", AuthUtil.getUserCredential().getUserId())) {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, resultJSON.toString());
         return null;
      } else {
         String time = "" + System.currentTimeMillis();
         String scriptUploadPath = System.getProperty("server.dir")
            + File.separator
            + "data"
            + File.separator
            + "imworkflow"
            + File.separator
            + "script"
            + File.separator
            + time;
         File SCRIPT_FILE_PATH = new File(scriptUploadPath);
         if (!SCRIPT_FILE_PATH.exists()) {
            SCRIPT_FILE_PATH.mkdirs();
         }

         JSONObject scriptPath = IMUtil.getLocalFilePath(request, SCRIPT_FILE_PATH, false, time);
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, scriptPath.toString());
         return null;
      }
   }

   public String export(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String operation = request.getParameter("operation");
      JSONObject details = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (!IMUtil.isAuthorised("EXPORT", AuthUtil.getUserCredential().getUserId())) {
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         details.put("USERID", AuthUtil.getUserCredential().getUserId());
         details.put("operation", operation);
         if (operation.equals("EXPORT")) {
            details.put("templateId", Long.parseLong(request.getParameter("templateId")));
            details.put("filter", Integer.parseInt(request.getParameter("filter")));
            details.put("startDate", Long.parseLong(request.getParameter("startTime")));
            details.put("endDate", Long.parseLong(request.getParameter("endTime")));
            details.put("displayName", request.getParameter("displayName"));
            details.put("format", request.getParameter("format"));
         } else if (operation.equals("SHOW_EXPORT_STATUS")) {
            details.put("limit", Integer.parseInt(request.getParameter("limit")));
         } else if (operation.equals("CLEAR_ENTRY")) {
            Boolean clearAll = Boolean.parseBoolean(request.getParameter("clearAll"));
            details.put("clearAll", clearAll);
            if (!clearAll) {
               details.put("reportId", Long.parseLong(request.getParameter("reportId")));
            }
         }

         CommonUtil.setResponseJSON(response, IMUtil.exportAction(details));
         return null;
      }
   }

   public String downLoadFile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (!IMUtil.isAuthorised("DOWNLOAD_FILE", AuthUtil.getUserCredential().getUserId())) {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("eSTATUS", rb.getString("ads.common.error.unauthorized"));
         CommonUtil.setResponseJSON(response, resultJSON.toString());
         return null;
      } else {
         IMUtil.downloadFile(request, response);
         return null;
      }
   }

   public String executeWorkflow(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = null;
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         requestHandler = new ClientRequestHandler(request, response);
         JSONObject requestJSON = new JSONObject(requestHandler.getRequestParameter("request"));
         Long userId = AuthUtil.getUserCredential().getUserId();
         if (IMUtil.isAuthorised("", userId) && IMUtil.isAllowedToViewTemplate(requestJSON.getLong("TEMPLATE_ID"), userId)) {
            JSONObject responseJSON = IMUtil.executeWorkflow(requestJSON);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            responseBuilder.setResponse(responseJSON);
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception in IMAPI.executeWorkflow : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String updateWorkflowDetailsInProfile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = null;
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         requestHandler = new ClientRequestHandler(request, response);
         Long userId = AuthUtil.getUserCredential().getUserId();
         if (!IMUtil.isAuthorised("", userId)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            JSONObject requestJSON = new JSONObject(requestHandler.getRequestParameter("request"));
            JSONObject responseJSON = IMUtil.updateWorkflowDetailsInProfile(requestJSON, userId);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            responseBuilder.setResponse(responseJSON);
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception in IMAPI.executeWorkflow : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getConfiguredWorkFlow(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = null;
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         requestHandler = new ClientRequestHandler(request, response);
         Long userId = AuthUtil.getUserCredential().getUserId();
         if (!IMUtil.isAuthorised("", userId)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            JSONObject requestJSON = new JSONObject(requestHandler.getRequestParameter("request"));
            JSONObject responseJSON = IMUtil.getConfiguredWorkFlow(requestJSON, userId);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            responseBuilder.setResponse(responseJSON);
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception in IMAPI.getProfileDetails : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getWorkFlowExecutionStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = null;
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         requestHandler = new ClientRequestHandler(request, response);
         Long userId = AuthUtil.getUserCredential().getUserId();
         if (!IMUtil.isAuthorised("", userId)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            Long executionId = new Long(requestHandler.getRequestParameter("executionId"));
            JSONObject responseJSON = IMUtil.getExecutionStatus(executionId, I18N.getInstance().getBundle(requestHandler.getLocale()));
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            responseBuilder.setResponse(responseJSON);
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Exception in IMAPI.getProfileDetails : ", (Throwable)var9);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
