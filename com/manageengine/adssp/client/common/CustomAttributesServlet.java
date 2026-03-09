package com.manageengine.adssp.client.common;

import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.usermanagement.AddUserHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.mfa.ADQuestionsHandler;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.selfservice.UserAttributeHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CustomAttributesServlet {
   private static Logger logger = Logger.getLogger(CustomAttributesServlet.class.getName());
   private static volatile CustomAttributesServlet instance = null;

   public static CustomAttributesServlet getInstance() {
      if (instance == null) {
         synchronized (CustomAttributesServlet.class) {
            if (instance == null) {
               instance = new CustomAttributesServlet();
            }
         }
      }

      return instance;
   }

   public void getCustomAttributes(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         responseObject.put("CUSTOM_ATTRIBUTES", ReportAttributeHandler.getInstance().getFieldList());
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteAttribute(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         Long fieldId = requestObject.getLong("FIELD_ID");
         Long actionId = requestObject.getLong("ACTION_ID");
         JSONObject fieldProps = ReportAttributeHandler.getInstance().getFieldRow(fieldId);
         int attribId = fieldProps.optInt("ATTRIB_ID");
         String fieldLDAPName = fieldProps.optString("LDAP_NAME", null);
         if (SULayoutHandler.isFieldPresent(actionId)) {
            throw new Exception("adssp_su_custom_field_in_layout");
         }

         if (IDMAttributeHandler.isAttributeMappedInAccountLinking("ActiveDirectory", "ad", fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_mapped_in_pswdsync");
         }

         if (SSOSAMLHandler.isAttributeMappedInSamlResponseAttrib("ActiveDirectory", fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_mapped_in_samlResp");
         }

         if (ReportAttributeHandler.isAttrInViewReports(attribId)) {
            throw new Exception("adssp_su_custom_field_mapped_in_reports");
         }

         if (ReportAttributeHandler.isAttrInEmpSearch(attribId)) {
            throw new Exception("adssp_su_custom_field_mapped_in_empsearch");
         }

         if (ReportAttributeHandler.isPolicyLDAPCriteria(fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_mapped_in_policy_filter");
         }

         if (ADQuestionsHandler.isLDAPMapped(fieldLDAPName) && !ReportAttributeHandler.isBuildinUserReportAttr(fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_cant_delete_mapped_in_ad_question");
         }

         if (DUOAuthenticator.isCustomAttrInDuoUserName(fieldLDAPName)) {
            throw new Exception("adssp_custom_field_mapped_in_duo_user_name");
         }

         if (ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equals("true") && DomainUtil.isLoginAttributePresent(fieldLDAPName, true, false)) {
            throw new Exception("adssp_su_custom_field_cant_delete_mapped_in_login_attribute");
         }

         actionId = ReportAttributeHandler.getInstance().deleteCustomFields(fieldId);
         AddUserHandler.getInstance().resetAttributes();
         ReportAttributeHandler.getInstance().resetAttributes();
         com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler.getInstance().resetAttributes();
         UserAttributeHandler.resetAttributes();
         responseObject.put("ACTION_ID", actionId);
         responseObject.put("sSTATUS", "adssp_successfully_deleted");
      } catch (Exception var10) {
         logger.log(Level.WARNING, "Exception in deleteAttribute : ", (Throwable)var10);
         responseObject.put("eSTATUS", var10.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void updateAttribute(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         String ldapName = requestObject.optString("LDAP_NAME", null);
         String dataType = requestObject.optString("DATA_TYPE", null);
         String displayName = requestObject.optString("DISPLAY_NAME", null);
         Long actionId = requestObject.getLong("ACTION_ID");
         Long fieldId = requestObject.getLong("FIELD_ID");
         JSONObject fieldProps = ReportAttributeHandler.getInstance().getFieldRow(fieldId);
         String fieldLDAPName = fieldProps.optString("LDAP_NAME", null);
         String fieldDataType = fieldProps.optString("DATA_TYPE", null);
         int attribId = fieldProps.optInt("ATTRIB_ID");
         JSONObject constrainedAttributes = ReportAttributeHandler.getConstrainedAttributes();
         JSONArray fieldList = ReportAttributeHandler.getInstance().getFieldList();

         for (int i = 0; i < fieldList.length(); i++) {
            JSONObject prop = fieldList.getJSONObject(i);
            String tempLDAP = prop.optString("LDAP_NAME", null);
            String tempDisp = prop.optString("DISPLAY_NAME", null);
            if (prop.getLong("FIELD_ID") != fieldId && (ldapName.equalsIgnoreCase(tempLDAP) || displayName.equalsIgnoreCase(tempDisp))) {
               if (ldapName.equalsIgnoreCase(tempLDAP)) {
                  throw new Exception("adssp_admin_selfupdate_layout_custom_field_ldap_name_already_exist");
               }

               throw new Exception("adssp_admin_selfupdate_layout_custom_field_disp_name_already_exist");
            }
         }

         if (SULayoutHandler.isFieldPresent(actionId)) {
            throw new Exception("adssp_su_custom_field_in_layout_unable_to_update");
         }

         if (ReportAttributeHandler.isAttrInViewReports(attribId)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_reports");
         }

         if (ReportAttributeHandler.isAttrInEmpSearch(attribId)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_empsearch");
         }

         if (ReportAttributeHandler.isPolicyLDAPCriteria(fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_policy_filter");
         }

         if (!fieldLDAPName.equalsIgnoreCase(ldapName)
            && ADQuestionsHandler.isLDAPMapped(fieldLDAPName)
            && !ReportAttributeHandler.isBuildinUserReportAttr(fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_ad_question");
         }

         if (!fieldLDAPName.equalsIgnoreCase(ldapName) && IDMAttributeHandler.isAttributeMappedInAccountLinking("ActiveDirectory", "ad", fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_pswdsync");
         }

         if (!fieldLDAPName.equalsIgnoreCase(ldapName) && SSOSAMLHandler.isAttributeMappedInSamlResponseAttrib("ActiveDirectory", fieldLDAPName)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_in_samlResp");
         }

         if ((!fieldLDAPName.equalsIgnoreCase(ldapName) || !fieldDataType.equalsIgnoreCase(dataType))
            && ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equals("true")
            && DomainUtil.isLoginAttributePresent(fieldLDAPName, true, false)) {
            throw new Exception("adssp_su_custom_field_cant_update_mapped_as_login_attribute");
         }

         if (constrainedAttributes != null && constrainedAttributes.has(ldapName.toLowerCase())) {
            boolean isAllowedDataHandler = false;
            JSONArray jsonArr = constrainedAttributes.getJSONArray(ldapName.toLowerCase());

            for (int ix = 0; ix < jsonArr.length(); ix++) {
               String str = jsonArr.getString(ix);
               if (str.equalsIgnoreCase(dataType)) {
                  isAllowedDataHandler = true;
                  break;
               }
            }

            if (!isAllowedDataHandler) {
               throw new Exception("adssp_config_su_custom_attrib_unsupported_datatype");
            }
         }

         JSONObject result = ReportAttributeHandler.getInstance().updateCustomAttributes(fieldId, ldapName, displayName, dataType);
         responseObject.put("ACTION_ID", result.getLong("ACTION_ID"));
         responseObject.put("FIELD_ID", result.getLong("FIELD_ID"));
         SULayoutHandler.updateValidationFlag(actionId, dataType);
         AddUserHandler.getInstance().resetAttributes();
         UserAttributeHandler.resetAttributes();
         responseObject.put("sSTATUS", "adssp_successfully_updated");
      } catch (Exception var20) {
         logger.log(Level.WARNING, "Exception in updateAttribute : ", (Throwable)var20);
         responseObject.put("eSTATUS", var20.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public synchronized void addAttribute(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         String ldapName = requestObject.optString("LDAP_NAME", null);
         String dataType = requestObject.optString("DATA_TYPE", null);
         String displayName = requestObject.optString("DISPLAY_NAME", null);
         JSONObject constrainedAttributes = ReportAttributeHandler.getConstrainedAttributes();
         if (constrainedAttributes != null && constrainedAttributes.has(ldapName.toLowerCase())) {
            boolean isAllowedDataType = false;
            JSONArray jsonArr = constrainedAttributes.getJSONArray(ldapName.toLowerCase());

            for (int i = 0; i < jsonArr.length(); i++) {
               String str = jsonArr.getString(i);
               if (str.equalsIgnoreCase(dataType)) {
                  isAllowedDataType = true;
                  break;
               }
            }

            if (!isAllowedDataType) {
               throw new Exception("adssp_config_su_custom_attrib_unsupported_datatype");
            }
         }

         if (displayName == null || displayName.isEmpty()) {
            displayName = ldapName;
         }

         displayName = displayName.trim();
         JSONArray fieldList = ReportAttributeHandler.getInstance().getFieldList();

         for (int ix = 0; ix < fieldList.length(); ix++) {
            JSONObject prop = fieldList.getJSONObject(ix);
            String tempLDAP = prop.optString("LDAP_NAME", null);
            String tempDisp = prop.optString("DISPLAY_NAME", null);
            if (ldapName.equalsIgnoreCase(tempLDAP) || displayName.equalsIgnoreCase(tempDisp)) {
               if (ldapName.equalsIgnoreCase(tempLDAP)) {
                  throw new Exception("adssp_admin_selfupdate_layout_custom_field_ldap_name_already_exist");
               }

               throw new Exception("adssp_admin_selfupdate_layout_custom_field_disp_name_already_exist");
            }
         }

         ReportAttributeHandler.getInstance();
         String tempColName = ReportAttributeHandler.getColumnName(displayName);
         String columnName = tempColName;

         for (int ixx = 1; !ReportAttributeHandler.isColumnExists("ADSMUserCustomDetails", columnName); ixx++) {
            if (ixx >= 100) {
               throw new Exception("adssp.admin.selfupdate.message.unexpected_error");
            }

            columnName = tempColName + "_" + ixx;
         }

         String tableName = "ADSMUserCustomDetails";
         Long reportCategoryId = 1L;
         Map hashMap = new HashMap();
         hashMap.put("ATTRIB_LDAP_NAME", ldapName);
         hashMap.put("ATTRIB_DISP_NAME", displayName);
         hashMap.put("ATTRIB_COLUMN_NAME", columnName);
         hashMap.put("TABLE_NAME", tableName);
         hashMap.put("RELATIONAL_TYPE", 0);
         hashMap.put("ATTRIB_DATA_TYPE", 1);
         hashMap.put("AJAX_SUPPORT", 0);
         hashMap.put("BULK_EDIT", 0);
         hashMap.put("ON_MOUSE_HELP", 0);
         hashMap.put("ATTRIB_VALUE_COUNT", 1L);
         hashMap.put("HELP_TEXT", null);
         hashMap.put("UT_TABLE_NAME", null);
         hashMap.put("AU_TABLE_NAME", null);
         int attribId = 0;
         ArrayList categoryList = new ArrayList();

         try {
            attribId = ReportAttributeHandler.getInstance().insertCustomValues(hashMap, tableName, dataType, columnName, reportCategoryId);
            categoryList.add(reportCategoryId);
         } catch (Exception var20) {
            var20.printStackTrace();
            responseObject.put("eSTATUS", var20.getMessage());
         }

         String fieldId = "";

         try {
            fieldId = ReportAttributeHandler.getInstance().addCustomFields(categoryList, attribId, hashMap, dataType).toString();
         } catch (Exception var19) {
            var19.printStackTrace();
            responseObject.put("eSTATUS", var19.getMessage());
         }

         if (!responseObject.has("eSTATUS")) {
            AddUserHandler.getInstance().resetAttributes();
            UserAttributeHandler.resetAttributes();
            ReportAttributeHandler.getInstance().resetAttributes();
            com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler.getInstance().resetAttributes();
            responseObject.put("sSTATUS", "adssp_successfully_added");
         }

         responseObject.put("ACTION_ID", ReportAttributeHandler.getInstance().getActionIdForCustomAttributes("ADMPActionDetails"));
         responseObject.put("FIELD_ID", fieldId);
      } catch (Exception var21) {
         if (var21.getMessage().equalsIgnoreCase("adssp.admin.selfupdate.message.unexpected_error")) {
            logger.log(Level.INFO, "Unable to create the column name as it exceeds the character limit.");
         }

         var21.printStackTrace();
         responseObject.put("eSTATUS", var21.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
