package com.manageengine.adssp.client.configuration;

import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.layout.ModificationRuleHandler;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SelfUpdateConfigServlet {
   private static final Logger LOGGER = Logger.getLogger(SelfUpdateConfigServlet.class.getName());
   private static volatile SelfUpdateConfigServlet instance = null;
   private static ArrayList<String> allowedExtensions = new ArrayList<>(Arrays.asList("jpg", "jpeg", "bmp", "png", "gif", "tiff"));

   public static SelfUpdateConfigServlet getInstance() {
      if (instance == null) {
         synchronized (SelfUpdateConfigServlet.class) {
            if (instance == null) {
               instance = new SelfUpdateConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getAllLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         JSONObject layoutsGeneralDetails = SULayoutHandler.getLayoutsGeneralDetails();
         JSONArray layoutDetails = layoutsGeneralDetails.optJSONArray("ALL_LAYOUTS");

         for (int i = 0; i < layoutDetails.length(); i++) {
            JSONObject layoutDetail = layoutDetails.getJSONObject(i);
            long createdTime = layoutDetail.optLong("CREATED_TIME");
            long modifiedTime = layoutDetail.optLong("MODIFIED_TIME");
            layoutDetail.put("CREATED_TIME", createdTime == 0L ? "-" : TimeZoneUtil.getTimeInCustomFormat(createdTime, requestObject));
            layoutDetail.put("MODIFIED_TIME", modifiedTime == 0L ? "-" : TimeZoneUtil.getTimeInCustomFormat(modifiedTime, requestObject));
         }

         responseObject.put("ALL_LAYOUTS", layoutDetails);
         responseObject.put("POLICY_VS_LAYOUT", layoutsGeneralDetails.getJSONObject("POLICY_VS_LAYOUT"));
         JSONArray suPolicies = PolicyHandler.getSUPolicies();
         JSONArray generalizedSUPolicies = new JSONArray();

         for (int i = 0; i < suPolicies.length(); i++) {
            JSONObject suPolicy = suPolicies.getJSONObject(i);
            JSONObject policyDetail = new JSONObject();
            policyDetail.put("POLICY_ID", suPolicy.getLong("POLICY_ID"));
            policyDetail.put("POLICY_NAME", suPolicy.optString("POLICY_NAME", null));
            policyDetail.put("DOMAIN_NAME", suPolicy.optString("DOMAIN_NAME", null));
            generalizedSUPolicies.put(policyDetail);
         }

         responseObject.put("SU_POLICIES", generalizedSUPolicies);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in getAllLayoutDetails ::" + var13.getMessage(), (Throwable)var13);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteLayout(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long layoutId = requestObject.optLong("LAYOUT_ID");
         if (SULayoutHandler.isAbleToDelete(layoutId)) {
            LOGGER.log(Level.INFO, "Deleting Layout ::: " + layoutId);
            SULayoutHandler.deleteLayout(layoutId);
            responseObject.put("sSTATUS", "adssp.common.text.success_deleted");
         }
      } catch (ADSSPException var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in deleteLayout ::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in deleteLayout ::" + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getAdvancedLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long layoutId = requestObject.optLong("LAYOUT_ID");
         JSONObject advancedDetails = SULayoutHandler.getAdvanceLayoutDetails(layoutId);
         JSONObject nonCustomFields = advancedDetails.getJSONObject("NON_CUSTOM_FIELDS");
         JSONObject lhsSettings = new JSONObject();
         lhsSettings.put("FORCE_UPDATE", nonCustomFields.optInt(String.valueOf(1958)) == 1);
         lhsSettings.put("READ_ONLY_LAYOUT", nonCustomFields.optInt(String.valueOf(1959)) == 1);
         JSONObject rhsSettings = new JSONObject();
         rhsSettings.put("SHOW_REPORTING_TO", nonCustomFields.optInt(String.valueOf(1960)) == 1);
         rhsSettings.put("SHOW_DIRECT_REPORTS", nonCustomFields.optInt(String.valueOf(1961)) == 1);
         rhsSettings.put("ENABLE_PHOTO_UPLOAD", nonCustomFields.optInt(String.valueOf(1956)) == 1);
         rhsSettings.put("PHOTO_UPLOAD_ATTRIB", nonCustomFields.optInt(String.valueOf(1957)) == 1 ? 1957 : 1956);
         advancedDetails.getJSONObject("PHOTO_UPLOAD_CONFIG").remove("HEIGHT");
         rhsSettings.put("PHOTO_UPLOAD_CONFIG", advancedDetails.getJSONObject("PHOTO_UPLOAD_CONFIG"));
         responseObject.put("LHS_SETTINGS", lhsSettings);
         responseObject.put("RHS_SETTINGS", rhsSettings);
         responseObject.put("LAYOUT_ID", layoutId);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in getAdvancedLayoutDetails ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setAdvancedLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long layoutID = requestObject.optLong("LAYOUT_ID");
         String[] booleanNonCustomFields = new String[]{"FORCE_UPDATE", "READ_ONLY_LAYOUT", "SHOW_REPORTING_TO", "SHOW_DIRECT_REPORTS", "ENABLE_PHOTO_UPLOAD"};
         long[] equivalentFieldActions = new long[]{1958L, 1959L, 1960L, 1961L, 1956L};
         JSONArray enabledNCFields = new JSONArray();
         JSONObject photoUploadConfig = new JSONObject(requestObject.optString("PHOTO_UPLOAD_CONFIG"));
         if (!isAllowedPhotoExtensions(photoUploadConfig.optString("EXTENSIONS"))) {
            throw new ADSSPException("adssp_domain_user_my_info_photo_upload_invalid_extension");
         }

         if (requestObject.optInt("PHOTO_UPLOAD_ATTRIB") == 1957 && photoUploadConfig.optLong("SIZE", 100L) > 10240L) {
            throw new ADSSPException("adssp_admin_selfupdate_layout_advanced_jpeg_size_restriction");
         }

         if (requestObject.optInt("PHOTO_UPLOAD_ATTRIB") == 1956 && photoUploadConfig.optLong("SIZE", 100L) > 100L) {
            throw new ADSSPException("adssp_admin_selfupdate_layout_advanced_thumbnail_size_restriction");
         }

         for (int i = 0; i < booleanNonCustomFields.length && i < equivalentFieldActions.length; i++) {
            if (requestObject.optBoolean(booleanNonCustomFields[i])) {
               enabledNCFields.put(equivalentFieldActions[i]);
            }
         }

         if (requestObject.optInt("PHOTO_UPLOAD_ATTRIB") == 1957) {
            enabledNCFields.put(1957);
         }

         photoUploadConfig.put("HEIGHT", photoUploadConfig.optLong("WIDTH", 500L));
         SULayoutHandler.setAdvanceLayoutDetails(layoutID, enabledNCFields, photoUploadConfig);
         responseObject.put("sSTATUS", "adssp.configuration.self_update.advanced.save_success");
      } catch (ADSSPException var11) {
         LOGGER.log(Level.SEVERE, ":: Exception in setAdvancedLayoutDetails ::" + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", var11.getMessage());
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in setAdvancedLayoutDetails ::" + var12.getMessage(), (Throwable)var12);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private JSONObject removeUnAuthorizedPolicies(Long loginId, JSONObject policyVSLayout) {
      try {
         if (policyVSLayout != null && policyVSLayout.length() != 0 && ADSSPRoleHandler.isAdminUser(loginId)) {
            String[] policyIDs = PolicyHandler.removeUnAuthorizedPolicies(policyVSLayout.keySet().toArray(new String[policyVSLayout.length()]));
            JSONObject authorizedPolicyVSLayout = new JSONObject();

            for (int i = 0; i < policyIDs.length; i++) {
               authorizedPolicyVSLayout.put(policyIDs[i], policyVSLayout.opt(policyIDs[i]));
            }

            return authorizedPolicyVSLayout;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the removeUnAuthorizedPolicies::" + var6.getMessage());
      }

      return null;
   }

   public void assignPolicies(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         JSONObject policyVsLayout = this.removeUnAuthorizedPolicies(loginId, new JSONObject(requestObject.optString("POLICY_VS_LAYOUT")));
         if (policyVsLayout != null && policyVsLayout.length() != 0) {
            SULayoutHandler.updatePolicyVsLayout(policyVsLayout);
            responseObject.put("sSTATUS", "adssp.common.text.success_update");
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
         } else {
            requestObject.put("eSTATUS", "ads.restapi.error.user_not_authorized");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception in the assignPolicies::" + var7.getMessage());
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         ADSSPResourceBundle resourceBundle = ResourceBundleMgr.getInstance().getBundle(requestObject);
         if (!requestObject.has("LAYOUT_ID")) {
            responseObject.put("layoutName", "adssp.common.text.untitled");
            JSONObject group = new JSONObject();
            group.put("SECTION_NAME", "adssp.common.text.group1");
            group.put("SECTION_SEQ", 1);
            responseObject.put("groups", new JSONArray().put(group));
            responseObject.put("fields", new JSONArray());
            responseObject.put("rules", new JSONArray());
         } else {
            Long layoutId = requestObject.getLong("LAYOUT_ID");
            LOGGER.log(Level.INFO, "Getting layout details for editing - " + layoutId);
            JSONObject layoutProps = new JSONObject();
            layoutProps.put("LAYOUT_ID", layoutId);
            layoutProps.put("ADMIN_VIEW", true);
            layoutProps = SULayoutHandler.getLayoutDetails(layoutProps, resourceBundle);
            String[] requiredParams = new String[]{"layoutName", "seqIds", "groups", "fields", "rules"};

            for (String param : requiredParams) {
               responseObject.put(param, layoutProps.get(param));
            }

            if (requestObject.optBoolean("isCopy")) {
               responseObject.put("layoutName", SULayoutHandler.getUniqueLayoutName(layoutProps.optString("layoutNameKey", null), resourceBundle));
            } else {
               responseObject.put("LAYOUT_ID", layoutId);
            }
         }

         responseObject.put("ATTRIBUTE_DETAILS", SULayoutHandler.getSUAttributeDetails());
         responseObject.put("DEFAULT_MR_FIELDS", ModificationRuleHandler.getFields(resourceBundle));
         responseObject.put("DEFAULT_RELATIONAL_OPERATORS", ModificationRuleHandler.getMRRelationalOperators(resourceBundle));
         responseObject.put("DEFAULT_COUNTRIES_TEXT", ModificationRuleHandler.getCountriesTxt());
         responseObject.put("DEFAULT_DOMAIN_NAME", DomainHandler.getDefaultDomainName());
         responseObject.put("CUSTOM_ATTRIBUTES", ReportAttributeHandler.getInstance().getFieldList());
         responseObject.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         responseObject.put("DEFAULT_DOMAIN_GUID", DomainHandler.getDomainGUID(responseObject.optString("DEFAULT_DOMAIN_NAME", null)));
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in getLayoutDetails ::" + var13.getMessage(), (Throwable)var13);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         ADSSPResourceBundle resourceBundle = ResourceBundleMgr.getInstance().getBundle(requestObject);
         JSONObject layoutDetails = new JSONObject();
         String layoutName = requestObject.optString("LAYOUT_NAME", null);
         if (layoutName.length() > 1000) {
            throw new ADSSPException("adssp.admin.self_update.layout_name.limit_exceeded");
         }

         Long layoutId = requestObject.optLong("LAYOUT_ID");
         String statusMsg = layoutId != 0L ? "adssp.common.text.success_update" : "adssp.common.text.success_added";
         if (SULayoutHandler.isDefaultLayoutNameExist(layoutName.trim(), layoutId, resourceBundle)) {
            throw new ADSSPException("adssp_admin_self_update_layout_name_exists");
         }

         if (SULayoutHandler.getLayoutsByName(layoutName.trim(), layoutId) != null) {
            throw new ADSSPException("adssp_admin_self_update_layout_name_exists");
         }

         layoutDetails.put("LAYOUT_ID", layoutId);
         layoutDetails.put("LAYOUT_NAME", layoutName);
         layoutDetails.put("GROUP_SEQ_VS_NAME", new JSONObject(requestObject.optString("GROUPS", null)));
         layoutDetails.put("GROUP_SEQ_VS_FIELDS", new JSONObject(requestObject.optString("FIELDS", null)));
         layoutDetails.put("RULES", requestObject.has("RULES") ? new JSONArray(requestObject.optString("RULES", null)) : new JSONArray());
         layoutDetails.put("IS_COPY", requestObject.optBoolean("IS_COPY"));
         if (requestObject.optBoolean("IS_COPY")) {
            layoutDetails.put("PARENT_LAYOUT_ID", requestObject.getLong("PARENT_LAYOUT_ID"));
         }

         SULayoutHandler.saveLayout(layoutDetails, ResourceBundleMgr.getInstance().getBundle(requestObject));
         responseObject.put("sSTATUS", statusMsg);
      } catch (ADSSPException var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in setLayoutDetails ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", var10.getMessage());
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception in setLayoutDetails ::" + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private static boolean isAllowedPhotoExtensions(String extensions) {
      try {
         String[] extensionsArray = extensions.split(",");

         for (String extension : extensionsArray) {
            if (!allowedExtensions.contains(extension)) {
               return false;
            }
         }

         return true;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "::Exception in the isAllowedPhotoExtensions::" + var6.getMessage(), (Throwable)var6);
         return false;
      }
   }
}
