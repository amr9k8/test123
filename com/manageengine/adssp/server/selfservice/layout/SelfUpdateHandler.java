package com.manageengine.adssp.server.selfservice.layout;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.adventnet.sym.adsm.common.server.usermanagement.AddUserHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.authenticators.ADQuestionsAuthenticator;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.UserAttributeHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.usermanagement.AddUserClientUtil;
import com.manageengine.adssp.server.usermanagement.UserMgmtUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.ExchangeUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.workflow.WorkFlowRequestHandler;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.io.File;
import java.math.BigInteger;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SelfUpdateHandler {
   private static Logger logger = Logger.getLogger(SelfUpdateHandler.class.getName());

   public static void doSelfUpdate(Long policyId, HttpSession session, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      JSONObject macroLdapVsValue = new JSONObject();
      JSONObject macroIdVsLdap = new JSONObject();
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
      String[] uniqueLdap = new String[]{"objectSID", "distinguishedName", "objectGUID"};
      boolean isWorkflowEnabled = WorkflowConfigHandler.isSUWorkflowEnabled(policyId);
      String domainName = AuthUtil.getUserCredential().getDomainName();
      String loginName = AuthUtil.getUserCredential().getLoginName();
      Long userLoginId = AuthUtil.getUserCredential().getLoginId();
      Long adminLoginId = 1L;
      Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
      domainName = properties.getProperty("DOMAIN_NAME");
      String defaultNamingContext = properties.getProperty("DEFAULT_NAMING_CONTEXT");
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      Long[] ids = (Long[])aaaDetails.get("ACTION_TEXT");
      JSONObject layoutDetails = (JSONObject)aaaDetails.get("LAYOUTDETAILS");
      JSONObject nonCustomFields = layoutDetails.getJSONObject("nonCustomFields");
      Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
      boolean isReadOnlyLayout = isUserLicensed && nonCustomFields.has(String.valueOf(1959));
      ArrayList primaryGroupList = new ArrayList();
      session.setAttribute("userCreationGroupList", primaryGroupList);
      JSONObject suSessionProp = new JSONObject();
      Long layoutId = null;
      if (ids != null) {
         layoutId = SULayoutHandler.getLayoutID(policyId);
         if (requestObject.has("IS_UPDATE")) {
            if (isReadOnlyLayout) {
               responseObject.put("eSTATUS", "adssp.selfservice.selfupdate.update.no_permission");
               return;
            }

            JSONObject bmBean = (JSONObject)session.getAttribute("CLONE_BEAN");
            String updateDN = (String)session.getAttribute("updateDN");
            updateDN = StringUtil.ldapEscape(updateDN);
            JSONObject fieldDetails = new JSONObject(requestObject.optString("FIELD_DETAILS"));
            ArrayList<Hashtable> propertiesToBeUpdated = getUpdatedValues(fieldDetails, bmBean, updateDN, policyId, domainName, ids);
            if (!validateLayoutFieldsToBeUpdated(propertiesToBeUpdated, layoutDetails, responseObject)) {
               return;
            }

            Properties props = new Properties();
            props.put("domainDNS", properties.get("DOMAIN_DNS_NAME"));
            updateModificationRuleProps(propertiesToBeUpdated, bmBean, layoutDetails.optJSONArray("rules"), fieldDetails);
            setProperties(propertiesToBeUpdated, props);
            if (!propertiesToBeUpdated.isEmpty()) {
               boolean isError = false;

               for (int i = 0; i < propertiesToBeUpdated.size(); i++) {
                  Hashtable prop = propertiesToBeUpdated.get(i);
                  if (!ReportAttributeHandler.isAttributeModifiable((String)prop.get("ATTRIB_LDAP_NAME"))) {
                     isError = true;
                     responseObject.put("eSTATUS", rb.getString("adssp.config.su.custom_attrib_cant_modify"));
                     break;
                  }

                  if (prop.get("DATA_HANDLER_TYPE") == ReportAttributeHandler.BOOLEAN_DATA_HANDLER
                     && !((String)prop.get("ATTRIB_VALUE")).equalsIgnoreCase("true")
                     && !((String)prop.get("ATTRIB_VALUE")).equalsIgnoreCase("false")
                     && !prop.get("ATTRIB_VALUE").equals("")) {
                     isError = true;
                     responseObject.put("eSTATUS", rb.getString("adssp.error.native.self_update.constraint_violation"));
                     break;
                  }

                  if ("manager".equalsIgnoreCase((String)prop.get("ATTRIB_LDAP_NAME"))
                     && session.getAttribute("MANAGER_CONTAINERS") != null
                     && ((JSONObject)session.getAttribute("MANAGER_CONTAINERS")).length() > 0) {
                     boolean isManagerAllowed = false;
                     JSONArray fields = layoutDetails.getJSONArray("fields");

                     for (int fieldsIndex = 0; fieldsIndex < fields.length(); fieldsIndex++) {
                        JSONArray groups = fields.getJSONArray(fieldsIndex);

                        for (int groupsIndex = 0; groupsIndex < groups.length(); groupsIndex++) {
                           JSONArray sections = groups.getJSONArray(groupsIndex);

                           for (int sectionIndex = 0; sectionIndex < sections.length(); sectionIndex++) {
                              JSONObject fieldDetail = sections.getJSONObject(sectionIndex);
                              if ("1213".equals(fieldDetail.optString("ATTRIB_ACTION_ID", null))
                                 && (
                                    !"6".equals(fieldDetail.optString("FIELD_ID", null))
                                       || fieldDetail.has("DEFAULT_VALUE")
                                          && fieldDetail.optString("DEFAULT_VALUE", null) != null
                                          && fieldDetail.optString("DEFAULT_VALUE", null).equals(prop.get("ATTRIB_VALUE"))
                                 )) {
                                 isManagerAllowed = true;
                                 break;
                              }
                           }
                        }
                     }

                     if (!isManagerAllowed) {
                        JSONObject managerContainers = (JSONObject)session.getAttribute("MANAGER_CONTAINERS");
                        String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");

                        for (Properties domainProp : DomainHandler.getForestDomains(rootDomainNamingcontext, 1L)) {
                           String domName = domainProp.get("DOMAIN_NAME").toString();
                           ArrayList<String> ouGuidList = new ArrayList<>();
                           ArrayList<String> grpGuidList = new ArrayList<>();
                           if (managerContainers.has(domName)
                              && !managerContainers.getJSONObject(domName).has(SULayoutHandler.DOMAIN_OBJECT_TYPE_ID.toString())) {
                              ouGuidList = CommonUtil.jsonArrayToArrayList(
                                 (JSONArray)managerContainers.getJSONObject(domName).get(SULayoutHandler.OU_OBJECT_TYPE_ID.toString())
                              );
                              grpGuidList = CommonUtil.jsonArrayToArrayList(
                                 (JSONArray)managerContainers.getJSONObject(domName).get(SULayoutHandler.GROUP_OBJECT_TYPE_ID.toString())
                              );
                           }

                           Hashtable queryData = new Hashtable();
                           String[] searchColumns = new String[]{"DN_STRING"};
                           queryData.put("SEARCH_STRING", prop.get("ATTRIB_VALUE"));
                           queryData.put("DOMAIN_NAME", domName);
                           queryData.put("SEARCH_COLUMNS", searchColumns);
                           queryData.put("OU_GUID_LIST", ouGuidList);
                           queryData.put("GROUP_GUID_LIST", grpGuidList);
                           ArrayList objectList = UserUtil.getUsersList(queryData);
                           if (objectList.size() != 0) {
                              isManagerAllowed = true;
                              break;
                           }
                        }
                     }

                     if (!isManagerAllowed) {
                        logger.log(Level.WARNING, "manager[" + prop.get("ATTRIB_VALUE") + "] is not from the allowed container list");
                        propertiesToBeUpdated.remove(i);
                        i--;
                     }
                  }
               }

               String searchString = "(&(objectClass=user)(objectCategory=user)(sAMAccountName=" + StringUtil.ldapEscape(loginName) + "))";
               ArrayList emptyList = new ArrayList();
               Properties propx = new Properties();
               JSONArray updatedAttr = new JSONArray();
               if (!isError) {
                  if (DBUtil.isMSSQL() && !LicenseManager.getInstance().isModuleLicensed("MSSQL")) {
                     String license_Type = LicenseManager.getInstance().getLicenseType();
                     responseObject.put(
                        "eSTATUS",
                        license_Type.equals("F")
                           ? "adssp.layout.component.text.license_expried_contact_admin"
                           : "adssp.layout.domainuserpage.text.licence_upgrade_prof_mssql_support"
                     );
                  } else if (isEnrollmentProfileAffected(propertiesToBeUpdated, session)) {
                     logger.log(Level.INFO, "Cannot update data due to enrollment profile");
                     logger.log(Level.INFO, propertiesToBeUpdated.toString());
                     responseObject.put("eSTATUS", rb.getString("adssp.error.self_update.enrollment.configuration_violation"));
                  } else if (!isWorkflowEnabled) {
                     NativeError error = ADHandler.searchAndModifyUser(
                        domainName, 1L, defaultNamingContext, searchString, null, propertiesToBeUpdated, emptyList, emptyList, emptyList, emptyList
                     );
                     propx = SelfServiceUtil.getSingleUserErrorMessage(
                        domainName, searchString, loginName, updateDN, error, rb.getString("adssp.domain_user.my_info.update_prop.success_update")
                     );
                     logger.log(Level.INFO, "after getSingleUserErrorMessage : " + propx);
                     String errorMessage = getErrorMessage(propx, rb);
                     Integer statusCode = 1;
                     updatedAttr = getUpdatedAttributes(layoutId, domainName, propertiesToBeUpdated, requestObject);
                     if (!errorMessage.equalsIgnoreCase("adssp.common.text.success")) {
                        statusCode = 0;
                        if (errorMessage.equalsIgnoreCase("adssp.error.native.useradmin.set_attribute")) {
                           errorMessage = "adssp.error.native.set_attribute";
                        }

                        if (!propx.contains("STATUS_MESSAGE")) {
                           propx.put("STATUS_MESSAGE", errorMessage);
                        }
                     } else {
                        session.setAttribute("FORCE_UPDATE", "false");
                     }

                     if (((String)propx.get("STATUS_MESSAGE")).contains(rb.getString("adssp.error.native.self_update.constraint_violation"))) {
                        statusCode = 0;
                        errorMessage = rb.getString("adssp.error.native.self_update.constraint_violation");
                     }

                     if (!((String)propx.get("STATUS_MESSAGE")).contains(rb.getString("adssp.domain_user.my_info.update_prop.edit_before_save"))
                        && !isWorkflowEnabled) {
                        responseObject.put("UPDATED_ATTRIBUTES", updatedAttr);
                        SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.self_update", statusCode, errorMessage);
                     }

                     setStatusMessage(responseObject, propx);
                     if (propx.get("STATUS_MESSAGE").equals(rb.getString("adssp.domain_user.my_info.update_prop.success_update"))
                        && propx.get("CREATION_STATUS").equals("SUCCESS")) {
                        responseObject.put("sSTATUS", propx.get("STATUS_MESSAGE"));
                        sendSelfUpdateNotification(requestObject, domainName, loginName, policyId, updatedAttr);
                     }
                  } else {
                     JSONObject wfStatus = WorkFlowRequestHandler.createSUWorkflowRequest(loginId, policyId, propertiesToBeUpdated, rb);
                     if (!wfStatus.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
                        if (wfStatus.optString("STATUS", null).equalsIgnoreCase("NO_UPDATE")) {
                           responseObject.put("eSTATUS", rb.getString("adssp.domain_user.my_info.update_prop.edit_before_save"));
                        } else {
                           responseObject.put("eSTATUS", rb.getString(wfStatus.optString("STATUS_MESSAGE", null)));
                        }
                     } else {
                        String statusMessage = rb.getString("adssp.domain_user.my_info.update_prop.workflow_request_creation_success_details");
                        responseObject.put("sSTATUS", statusMessage);
                        JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
                        boolean isRequestTabPresent = false;

                        for (int i = 0; i < availableTabs.length(); i++) {
                           JSONObject tabDetails = (JSONObject)availableTabs.get(i);
                           if (tabDetails.getString("TAB_ID").equalsIgnoreCase("selfservice.my-request")) {
                              isRequestTabPresent = true;
                           }
                        }

                        if (!isRequestTabPresent) {
                           JSONObject requestTab = new JSONObject();
                           requestTab.put("TAB_ID", "selfservice.my-request");
                           requestTab.put("IS_DEFAULT", false);
                           requestTab.put("TAB_DISPLAY_NAME", "adssp.domain_user.requests.heading");
                           availableTabs.put(requestTab);
                        }
                     }
                  }
               }

               if (isError
                  || !rb.getString("adssp.domain_user.my_info.update_prop.success_update").equals(propx.get("STATUS_MESSAGE"))
                     && !"SUCCESS".equals(propx.get("CREATION_STATUS"))
                  || responseObject.has("eSTATUS")) {
                  sendSelfUpdateFailureNotification(requestObject, domainName, loginName, policyId, updatedAttr);
               }
            } else {
               responseObject.put("eSTATUS", rb.getString("adssp.domain_user.my_info.update_prop.edit_before_save"));
            }
         }

         initSessionProps(suSessionProp);
         ArrayList<Long> actionList = new ArrayList<>();

         for (int ix = 0; ix < ids.length; ix++) {
            actionList.add(ids[ix]);
         }

         if (actionList.contains(1201L)) {
            boolean userCannotChangePassword = ADHandler.checkCantChangePassword(
               domainName, adminLoginId, com.adventnet.sym.adsm.common.server.util.UserUtil.getSID(domainName, loginName)
            );
            if (userCannotChangePassword) {
               suSessionProp.put("USER_CANT_CHANGE_PWD", userCannotChangePassword);
               suSessionProp.put("USER_FLAGS", 64);
            }
         }

         for (Long[] unMatchColumns : UserMgmtUtil.unMatchColumn) {
            for (Long colArray : unMatchColumns) {
               if (actionList.contains(colArray)) {
                  actionList.remove(colArray);
               }
            }
         }

         ArrayList<String> macroLdapList = new ArrayList<>();
         JSONArray modificationRules = (JSONArray)layoutDetails.get("rules");

         for (int j = 0; j < modificationRules.length(); j++) {
            JSONObject ruleDetails = modificationRules.getJSONObject(j);
            if (ruleDetails.getBoolean("IS_ENABLED")) {
               JSONArray modifyList = ruleDetails.getJSONArray("MODIFY");

               for (int ix = 0; ix < modifyList.length(); ix++) {
                  JSONObject modifyDetails = modifyList.getJSONObject(ix);
                  if (!actionList.contains(modifyDetails.getLong("ATTRIB_ACTION_ID"))) {
                     actionList.add(modifyDetails.getLong("ATTRIB_ACTION_ID"));
                  }

                  String attribActionValue = modifyDetails.optString("ATTRIB_ACTION_VALUE", null);
                  if (attribActionValue != null && attribActionValue.contains("%")) {
                     for (String macro : StringUtil.getMacrosFromString(attribActionValue)) {
                        String ldap = macro.replaceAll("%", "");
                        macroLdapList.add(ldap);
                     }
                  }
               }
            }
         }

         ArrayList<String> attrList = new ArrayList<>();
         ArrayList<Hashtable> userList = UserUtil.getAttributeDetailsForActionIds(actionList);

         for (Hashtable hash : userList) {
            String ldapName = (String)hash.get("ATTRIB_LDAP_NAME");
            if (macroLdapList.contains(ldapName)) {
               macroIdVsLdap.put(hash.get("MODIFY_ID").toString(), ldapName);
            }

            attrList.add(ldapName);
         }

         for (String ldapNames : uniqueLdap) {
            if (!attrList.contains(ldapNames)) {
               attrList.add(ldapNames);
            }
         }

         attrList.removeAll(macroLdapList);
         attrList.addAll(macroLdapList);
         logger.log(Level.INFO, "To Be Queried Attr List : " + attrList + " : POLICY ID : " + policyId);
         properties.put("NEED_DN", "true");
         properties.put("REAL_TIME", true);
         Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);

         for (String ldapName : macroLdapList) {
            String ldapValue = "";
            if (userDetails.get(ldapName) != null) {
               ldapValue = (String)((ArrayList)userDetails.get(ldapName)).get(0);
            }

            macroLdapVsValue.put(ldapName, ldapValue);
         }

         suSessionProp.put("MACRO_LDAP_VS_VALUE", macroLdapVsValue);
         suSessionProp.put("MACRO_ID_VS_LDAP", macroIdVsLdap);
         if (userDetails != null && userDetails.get("distinguishedName") != null) {
            String distinguishedName = (String)((ArrayList)userDetails.get("distinguishedName")).get(0);
            ArrayList tslist = new ArrayList();
            tslist.add("TerminalService");
            String guid = (String)((ArrayList)userDetails.get("objectGUID")).get(0);
            session.setAttribute("objGuid", guid);
            guid = guid.substring(1, guid.length() - 1);
            long[] actionIds = new long[]{1911L, 1912L, 1913L, 1914L};
            boolean checkTerminal = SelfServiceUtil.checkAuthorization(ids, actionIds);
            if (checkTerminal) {
               Properties tsDetails = ADHandler.getUserTerminalObjects(domainName, adminLoginId, guid, tslist);
               if (tsDetails != null && !tsDetails.isEmpty()) {
                  userDetails.putAll((Properties)tsDetails.get("TerminalService"));
               }
            }

            session.setAttribute("updateDN", distinguishedName);
            ArrayList objectList = (ArrayList)userDetails.get("objectSid");
            if (objectList == null) {
               objectList = (ArrayList)userDetails.get("objectSID");
            }

            String objectSID = (String)objectList.get(0);
            session.setAttribute("objectSID", objectSID);
            String mailEnabled = "no";
            String mailNickName = null;
            String targetAddress = null;
            String homeMDB = null;

            for (Hashtable hash : userList) {
               String column = (String)hash.get("ATTRIB_COLUMN_NAME");
               if (!column.startsWith("TS_")) {
                  ArrayList<String> valueList = (ArrayList<String>)userDetails.get((String)hash.get("ATTRIB_LDAP_NAME"));
                  if (valueList != null && !valueList.isEmpty()) {
                     if (column.equals("MAIL_ALIAS") || column.equals("ME_MAIL_ALIAS")) {
                        mailNickName = valueList.get(0);
                     } else if (column.equals("TARGET_ADDRESS")) {
                        targetAddress = valueList.get(0);
                     } else if (column.equals("MAIL_BOX_STORE")) {
                        homeMDB = valueList.get(0);
                     }
                  }
               }
            }

            if (mailNickName != null && targetAddress != null) {
               mailEnabled = "mail";
            } else if (mailNickName != null && homeMDB != null) {
               mailEnabled = "mailBox";
            }

            suSessionProp.put("mailEnabled", mailEnabled);
            logger.log(Level.INFO, "Mail Enabled Action : " + mailEnabled);
            ArrayList customNameList = new ArrayList();
            ArrayList customValueList = new ArrayList();
            Hashtable customIDVsValue = new Hashtable();

            for (Hashtable hashx : userList) {
               String column = (String)hashx.get("ATTRIB_COLUMN_NAME");
               String displayName = (String)hashx.get("ATTRIB_DISP_NAME");
               Integer attribId = (Integer)hashx.get("ATTRIB_ID");
               Long attActionId = (Long)hashx.get("MODIFY_ID");
               String attrLDAPname = (String)hashx.get("ATTRIB_LDAP_NAME");
               if (!column.equalsIgnoreCase("DISTINGUISHED_NAME") && !column.equalsIgnoreCase("OBJECT_GUID") && !column.equals("SID_STRING")) {
                  Integer relationalType = (Integer)hashx.get("RELATIONAL_TYPE");
                  Object value = "-";
                  ArrayList<String> valueList = null;
                  if (attribId > 1500) {
                     valueList = (ArrayList<String>)userDetails.get(hashx.get("ATTRIB_LDAP_NAME"));
                     String mgmtType = "userModify";
                     boolean hideStatus = SelfServiceUtil.getModifyStatus(true, ids, UserMgmtUtil.getActionId(column, mgmtType), mgmtType);
                     if (!hideStatus) {
                        if (valueList != null && !valueList.isEmpty()) {
                           if ("DATETIME".equals(customAttribDataTypeMap.get(attrLDAPname.toLowerCase()))) {
                              value = valueList.get(0);
                              if (value == null) {
                                 value = "";
                              }
                           } else if (!"BOOLEAN".equals(customAttribDataTypeMap.get(attrLDAPname.toLowerCase()))) {
                              String tempLDAPValue = valueList.toString();
                              value = tempLDAPValue.substring(1, tempLDAPValue.length() - 1);
                           } else {
                              List<String> tmpList = new ArrayList<>();

                              for (int ix = 0; ix < valueList.size(); ix++) {
                                 String tempLDAPValue = valueList.get(ix);
                                 tmpList.add(
                                    !tempLDAPValue.equals("0") && !tempLDAPValue.equalsIgnoreCase("FALSE")
                                       ? (!tempLDAPValue.equals("1") && !tempLDAPValue.equalsIgnoreCase("TRUE") ? "" : "TRUE")
                                       : "FALSE"
                                 );
                              }

                              String tempLDAPValue = tmpList.toString();
                              value = tempLDAPValue.substring(1, tempLDAPValue.length() - 1);
                           }
                        } else {
                           value = "";
                        }

                        customNameList.add(displayName);
                        customValueList.add(value.toString());
                        customIDVsValue.put(attActionId.toString(), value.toString());
                     }
                  } else if (relationalType.equals(1)) {
                     valueList = (ArrayList<String>)userDetails.get(hashx.get("ATTRIB_LDAP_NAME"));
                     UserAttributeHandler.modifyMultipleValuedAttributes(
                        suSessionProp, domainName, adminLoginId, column, valueList, primaryGroupList, mailEnabled
                     );
                  } else if (column.startsWith("TS_")) {
                     value = userDetails.get(hashx.get("ATTRIB_LDAP_NAME"));
                     if (value != null && !value.equals("")) {
                        UserAttributeHandler.modifySingleValuedAttributes(suSessionProp, domainName, column, value, mailEnabled);
                     }
                  } else {
                     valueList = (ArrayList<String>)userDetails.get(hashx.get("ATTRIB_LDAP_NAME"));
                     if (valueList != null) {
                        value = valueList.get(0);
                        UserAttributeHandler.modifySingleValuedAttributes(suSessionProp, domainName, column, value, mailEnabled);
                     }
                  }
               }
            }

            UserAttributeHandler.modifyGeneralValuedAttributes(suSessionProp, domainName, adminLoginId, properties, primaryGroupList);
            new ArrayList();
            ArrayList var147 = ExchangeUtil.getExchangeServers(domainName);
            ArrayList mailBoxStoresList = new ArrayList();
            ArrayList mailServers = new ArrayList();
            ArrayList mailServerDNs = new ArrayList();
            new ArrayList();
            new ArrayList();
            if (!var147.isEmpty()) {
               mailServers = (ArrayList)var147.get(0);
               mailServerDNs = (ArrayList)var147.get(1);
               if (mailServerDNs.isEmpty()) {
                  mailServers = new ArrayList();
                  mailServers.add(rb.getString("adssp.domain_user.my_info.update_prop.no_mail_server"));
                  mailServerDNs = new ArrayList();
                  mailServerDNs.add("0");
               } else {
                  String MAIL_SERVER = suSessionProp.optString("MAIL_SERVER");
                  if (MAIL_SERVER.equals("0") || MAIL_SERVER.equals("")) {
                     MAIL_SERVER = (String)mailServerDNs.get(0);
                  }

                  mailBoxStoresList = ExchangeUtil.getMailBoxStores(domainName, MAIL_SERVER);
               }
            }

            ArrayList var151;
            ArrayList var152;
            if (mailBoxStoresList != null && !mailBoxStoresList.isEmpty()) {
               var151 = (ArrayList)mailBoxStoresList.get(0);
               var152 = (ArrayList)mailBoxStoresList.get(1);
            } else {
               var151 = new ArrayList();
               var151.add(rb.getString("adssp.domain_user.my_info.update_prop.no_mail_box_store"));
               var152 = new ArrayList();
               var152.add("0");
            }

            String owaccess = suSessionProp.optString("owaccess");
            String pop = suSessionProp.optString("pop");
            String imap = suSessionProp.optString("imap");
            ArrayList<String> PROTOCOL_SETTINGS = AddUserClientUtil.getProtocolSettings(owaccess, pop, imap, Arrays.asList(UserMgmtUtil.unMatchExchangeColumn));
            suSessionProp.put("PROTOCOL_SETTINGS", PROTOCOL_SETTINGS);
            suSessionProp.put("mailServers", mailServers);
            suSessionProp.put("mailServerDNs", mailServerDNs);
            suSessionProp.put("mailBoxStores", var151);
            suSessionProp.put("mailBoxStoreDNs", var152);
            String[] customLdapNameArrays = new String[customNameList.size()];
            String[] customLdapValueArrays = new String[customValueList.size()];

            for (int ix = 0; ix < customNameList.size(); ix++) {
               customLdapNameArrays[ix] = customNameList.get(ix).toString();
            }

            for (int ix = 0; ix < customValueList.size(); ix++) {
               customLdapValueArrays[ix] = customValueList.get(ix).toString();
            }

            suSessionProp.put("CUSTOM_ATTRIB_NAME", customLdapNameArrays);
            suSessionProp.put("CUSTOM_ATTRIB_VALUE", customLdapValueArrays);
            suSessionProp.put("CUSTOM_ID_VS_VALUE", customIDVsValue);
            JSONObject clonedSUProp = new JSONObject(suSessionProp.toString());
            session.setAttribute("CLONE_BEAN", clonedSUProp);
            session.setAttribute("SU_BEAN", suSessionProp);
            responseObject.put("OBJECT_GUID", guid);
            String jpegPhotoAttrib = Integer.toString(1957);
            boolean isJPEGPhoto = nonCustomFields.has(jpegPhotoAttrib);
            String photoAttrib = isJPEGPhoto && nonCustomFields.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto";
            session.setAttribute("photoAttrib", photoAttrib);
            boolean isPhotoEnabled = nonCustomFields.has(Integer.toString(1956));
            PhotoUploadHandler.createPhoto(guid, distinguishedName, domainName, 1L, photoAttrib);
            suSessionProp.put(
               "PHOTO_PATH", "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", requestObject.optString("CONTEXT_PATH")) + guid + ".jpeg"
            );
            responseObject.put("IS_PHOTO_ENABLED", isPhotoEnabled);
            responseObject.put("IS_PHOTO_EXISTS", new File("../webapps/adssp/temp/profilephotos/" + guid + ".jpeg").exists());
            suSessionProp.put(
               "PHOTO_PATH",
               !responseObject.optBoolean("IS_PHOTO_EXISTS")
                  ? requestObject.optString("CONTEXT_PATH") + "/webclient/images/default-user-photo.png"
                  : suSessionProp.optString("PHOTO_PATH") + "?cT=" + System.currentTimeMillis()
            );
            processLHSData(domainName, distinguishedName, photoAttrib, suSessionProp, nonCustomFields, requestObject, responseObject);
         } else if (!responseObject.has("eSTATUS")) {
            if (userDetails != null && userDetails.containsKey("eSTATUS")) {
               responseObject.put("eSTATUS", SelfServiceUtil.getCustomizedError(userDetails.getProperty("eSTATUS")));
            } else {
               responseObject.put("eSTATUS", "adssp.error.native.self_update.constraint_violation");
            }
         }
      }

      if (isWorkflowEnabled) {
         responseObject.put("pendingRequestCount", WorkFlowRequestHandler.getSelfUpdatePendingRequestCount(loginId, policyId));
      }

      properties = new Properties();
      properties.put("DOMAIN_NAME", domainName);
      session.setAttribute("userCreationDomain", domainName);
      processFields(session, layoutDetails, suSessionProp, requestObject);
      responseObject.put("type", "selfService");
      responseObject.put("domainProps", properties);
      responseObject.put("layoutDetails", layoutDetails);
      responseObject.put("isWorkflowEnabled", isWorkflowEnabled);
      responseObject.put("ALLOW_TO_UPDATE", "update");
      JSONObject suProps = new JSONObject();
      suProps.put("PHOTO_PATH", suSessionProp.optString("PHOTO_PATH"));
      suProps.put("MACRO_LDAP_VS_VALUE", suSessionProp.optJSONObject("MACRO_LDAP_VS_VALUE"));
      responseObject.put("SU_PROPS", suProps);
      responseObject.put("phoneValFlag", 4);
      responseObject.put("emailValFlag", 2);
      responseObject.put("numValFlag", 8);
      responseObject.put("letValFlag", 16);
      responseObject.put("IS_READ_ONLY_LAYOUT", isReadOnlyLayout);
      responseObject.put(
         "FORCE_UPDATE",
         !isReadOnlyLayout && session.getAttribute("FORCE_UPDATE") != null && ((String)session.getAttribute("FORCE_UPDATE")).equalsIgnoreCase("true")
      );
   }

   public static boolean validateLayoutFieldsToBeUpdated(ArrayList<Hashtable> propertiesToBeUpdated, JSONObject layoutDetails, JSONObject responseObject) throws Exception {
      try {
         JSONObject layoutFields = layoutDetails.getJSONObject("layoutFields");

         for (int i = 0; i < propertiesToBeUpdated.size(); i++) {
            Hashtable attributeDetails = propertiesToBeUpdated.get(i);
            String modifyId = attributeDetails.get("MODIFY_ID").toString();
            if (!layoutFields.has(modifyId)) {
               throw new ADSSPException("adssp.common.error.not_authorized.title");
            }

            JSONObject field = layoutFields.getJSONObject(modifyId);
            if (field.optBoolean("ISREADONLY")) {
               throw new ADSSPException("adssp.common.error.not_authorized.title");
            }

            Object attributeObject = attributeDetails.get("ATTRIB_VALUE");
            if (field.optBoolean("ISMANDATORY") && CommonUtil.isNullObject(attributeObject)) {
               throw new ADSSPException("adssp_domain_user_my_info_mandatory_alert");
            }

            if (field.optInt("FIELD_ID") == 1) {
               String attributeValue = (String)attributeObject;
               if (attributeValue.length() > field.optInt("MAXLEN")) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }

               if (field.optInt("VALIDATION_FLAG") == 2 && !StringUtil.isValidEmailID(attributeValue)) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }

               if (field.optInt("VALIDATION_FLAG") == 8 && !StringUtil.isValidNumber(attributeValue)) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }

               if (field.optInt("VALIDATION_FLAG") == 16 && !StringUtil.isValidAlpha(attributeValue)) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }

               if (field.optInt("VALIDATION_FLAG") == 4
                  && !"".equalsIgnoreCase(attributeValue)
                  && !StringUtil.isValidMobileFormat(attributeValue, field.optString("PHONE_FORMAT").split(","))) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }
            } else if (field.optInt("FIELD_ID") == 3 || field.optInt("FIELD_ID") == 4 || field.optInt("FIELD_ID") == 5) {
               if (attributeObject instanceof ArrayList
                  && (field.optInt("FIELD_ID") != 4 || field.optInt("ATTRIB_ACTION_ID") < 1350 || field.optInt("ATTRIB_ACTION_ID") > 1400)) {
                  throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
               }

               JSONArray optionalValues = field.optInt("FIELD_ID") == 3
                  ? field.getJSONArray("SUDropDownVals")
                  : (field.optInt("FIELD_ID") == 4 ? field.getJSONArray("SUCheckBoxVals") : field.getJSONArray("SURadioButVals"));
               isValidOptionSelected(optionalValues, attributeDetails, field.optInt("FIELD_ID"));
            }
         }

         return true;
      } catch (ADSSPException var10) {
         throw new Exception(var10.getMessage());
      } catch (Exception var11) {
         logger.log(Level.SEVERE, ":: Exception in validateLayoutFieldsToBeUpdated ::" + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", StringUtil.isEmpty(var11.getMessage()) ? "adssp.common.text.unexpected_error" : var11.getMessage());
         return false;
      }
   }

   public static JSONArray getUpdatedAttributes(Long layoutId, String domainName, ArrayList<Hashtable> propList, JSONObject requestObject) throws JSONException {
      JSONArray updatedAttr = new JSONArray();

      for (int i = 0; i < propList.size(); i++) {
         JSONObject json = new JSONObject();
         Hashtable attributeDetails = propList.get(i);
         json.put("DISP_NAME", attributeDetails.get("ATTRIB_DISP_NAME"));
         String attribLDAPName = (String)attributeDetails.get("ATTRIB_LDAP_NAME");
         String value = attributeDetails.get("ATTRIB_VALUE").toString();
         Long dataHandlerType = (Long)attributeDetails.get("DATA_HANDLER_TYPE");
         if ("manager".equalsIgnoreCase(attribLDAPName)) {
            Hashtable queryDetails = new Hashtable();
            String[] columns = new String[]{"OBJECT_GUID", "OU_NAME", "SAM_ACCOUNT_NAME", "DN_STRING", "DISPLAY_NAME", "NAME"};
            String[] searchColumns = new String[]{"DN_STRING"};
            String sortColumn = "DISPLAY_NAME";
            queryDetails.put("SEARCH_STRING", value);
            queryDetails.put("DOMAIN_NAME", domainName);
            queryDetails.put("SELECT_COLUMNS", columns);
            queryDetails.put("SEARCH_COLUMNS", searchColumns);
            queryDetails.put("SORT_COLUMN", sortColumn);
            ArrayList arr = UserUtil.getUsersList(queryDetails);
            if (!arr.isEmpty()) {
               Properties p = (Properties)arr.get(0);
               String manDispName = p.get("DISPLAY_NAME").equals("-") ? (String)p.get("SAM_ACCOUNT_NAME") : (String)p.get("DISPLAY_NAME");
               value = manDispName + " ( " + StringUtil.getCanonicalName(value) + " )";
            } else {
               value = StringUtil.getNameFromDN(value) + " ( " + StringUtil.getCanonicalName(value) + " )";
            }
         }

         json.put("LDAP_NAME", attribLDAPName);
         if (dataHandlerType == 10L && ReportAttributeHandler.isDateTimeCustomAttribute((Long)attributeDetails.get("MODIFY_ID"))) {
            json.put(
               "VALUE",
               ReportAttributeHandler.getCustomAttribDate(attribLDAPName, value, requestObject, ResourceBundleMgr.getInstance().getBundle(requestObject))
            );
         } else {
            json.put("VALUE", StringUtil.encodeURIComponent(value));
         }

         json.put("MODIFY_ID", attributeDetails.get("MODIFY_ID"));
         json.put("LAYOUT_ID", layoutId);
         updatedAttr.put(json);
      }

      return updatedAttr;
   }

   public static void processLHSData(
      String domainName,
      String distinguishedName,
      String photoAttrib,
      JSONObject suSessionProp,
      JSONObject nonCustomFields,
      JSONObject requestObject,
      JSONObject responseObject
   ) throws Exception {
      JSONObject lhsData = new JSONObject();
      lhsData.put("TITLE", suSessionProp.optString("TITLE"));
      lhsData.put("DEPARTMENT", suSessionProp.optString("DEPARTMENT"));
      lhsData.put("FULL_NAME", suSessionProp.optString("FULL_NAME"));
      String[] attrs = new String[]{"title", "department", "displayName", "company", "objectGUID", "distinguishedName", "domainName"};
      if (nonCustomFields.has(String.valueOf(1960))) {
         String managerDN = suSessionProp.optString("MANAGER");
         if (managerDN.length() > 0) {
            String managerName = StringUtil.getCNFromDN(managerDN);
            Properties managerProps = UserUtil.getUserObjectDetails(managerDN, domainName, new ArrayList<>(Arrays.asList(attrs)));
            List guidList = (ArrayList)managerProps.get("objectGUID");
            if (guidList != null && !guidList.isEmpty()) {
               String objGUID = (String)guidList.get(0);
               PhotoUploadHandler.createPhoto(objGUID, managerDN, (String)managerProps.get("domainName"), 1L, photoAttrib);
               lhsData.put("MANAGER_TITLE", managerProps.get("title"));
               lhsData.put("MANAGER_DOMAIN", managerProps.get("domainName"));
               boolean isPhotoExists = new File("../webapps/adssp/temp/profilephotos/" + objGUID + ".jpeg").exists();
               if (isPhotoExists) {
                  lhsData.put(
                     "MANAGER_PHOTO",
                     requestObject.optString("CONTEXT_PATH")
                        + "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", "")
                        + objGUID
                        + ".jpeg"
                        + "?cT="
                        + System.currentTimeMillis()
                  );
               }
            }

            if (!lhsData.has("MANAGER_PHOTO")) {
               lhsData.put(
                  "MANAGER_PHOTO", requestObject.optString("CONTEXT_PATH") + "/webclient/images/default-user-photo.png?cT=" + System.currentTimeMillis()
               );
            }

            lhsData.put("MANAGER_NAME", managerName);
            lhsData.put("MANAGER_DN", managerDN);
         }
      }

      if (nonCustomFields.has(String.valueOf(1961))) {
         ArrayList directReports = UserUtil.getDirectReports(domainName, attrs, distinguishedName, null, 0L);

         for (Object user : directReports) {
            Hashtable prop = (Hashtable)user;
            List guidListx = (ArrayList)prop.get("objectGUID");
            List dnList = (ArrayList)prop.get("distinguishedName");
            if (guidListx != null && !guidListx.isEmpty() && dnList != null && !dnList.isEmpty()) {
               String objGUID = (String)guidListx.get(0);
               String dn = (String)dnList.get(0);
               PhotoUploadHandler.createPhoto(objGUID, dn, domainName, 1L, photoAttrib);
               boolean isPhotoExists = new File("../webapps/adssp/temp/profilephotos/" + objGUID + ".jpeg").exists();
               String userPhotoURI = requestObject.optString("CONTEXT_PATH");
               if (isPhotoExists) {
                  userPhotoURI = userPhotoURI
                     + "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", "")
                     + objGUID
                     + ".jpeg"
                     + "?cT="
                     + System.currentTimeMillis();
               } else {
                  userPhotoURI = userPhotoURI + "/webclient/images/default-user-photo.png";
               }

               prop.put("PHOTO_PATH", userPhotoURI);
               prop.put("EMPLOYEE_DN", dn);
               prop.put("EMPLOYEE_DOMAIN", domainName);
            }
         }

         lhsData.put("DIRECT_REPORTS", directReports);
      }

      responseObject.put("LHS_INFO", lhsData);
   }

   public static void processFields(HttpSession session, JSONObject layoutDetails, JSONObject suSessionProp, JSONObject requestObject) throws Exception {
      JSONArray sections = layoutDetails.optJSONArray("fields");
      JSONObject CUSTOM_ID_VS_VALUE = suSessionProp.optJSONObject("CUSTOM_ID_VS_VALUE");

      for (int i = 0; i < sections.length(); i++) {
         JSONArray rows = sections.optJSONArray(i);

         for (int j = 0; j < rows.length(); j++) {
            JSONArray fields = rows.optJSONArray(j);

            for (int k = 0; k < fields.length(); k++) {
               JSONObject fieldObject = fields.optJSONObject(k);
               int fieldId = fieldObject.optInt("FIELD_ID");
               int attribActionId = fieldObject.optInt("ATTRIB_ACTION_ID");
               String attribName = fieldObject.optString("ATTRIB_ACTION_NAME");
               String beanVal = suSessionProp.optString(attribName).trim();
               if (attribName.equalsIgnoreCase("COUNTRY")) {
                  int countryCode = Integer.parseInt(suSessionProp.optString("COUNTRY_CODE"));
                  Connection connection = null;
                  DataSet dataSet = null;

                  try {
                     String countryTable = "ADSMCountriesList";
                     SelectQuery sq = new SelectQueryImpl(new Table(countryTable));
                     Criteria crit = new Criteria(new Column(countryTable, "countryCode"), countryCode, 0);
                     sq.addSelectColumn(new Column(countryTable, "co"));
                     sq.setCriteria(crit);
                     RelationalAPI rapi = RelationalAPI.getInstance();
                     String query = rapi.getSelectSQL(sq);
                     connection = rapi.getConnection();
                     dataSet = rapi.executeQuery(sq, connection);

                     while (dataSet.next()) {
                        beanVal = dataSet.getValue("co").toString();
                     }
                  } catch (Exception var29) {
                     logger.log(Level.SEVERE, ":: Exception in the processFields:: " + var29.getMessage(), (Throwable)var29);
                  } finally {
                     DBUtil.closeQuietly(connection, dataSet);
                  }
               }

               Long dataHandlerType = fieldObject.optLong("ATTRIB_DATA_HANDLER_TYPE");
               if (attribActionId == 1213 && fieldObject.has("DEFAULT_MANAGER_TEXT")) {
                  session.setAttribute("MANAGER_CONTAINERS", fieldObject.getJSONObject("MANAGER_CONTAINERS"));
               }

               if (attribActionId >= 1350 && attribActionId <= 1400) {
                  beanVal = CUSTOM_ID_VS_VALUE.optString(Integer.toString(attribActionId));
               }

               if (dataHandlerType == 10L && fieldId != 4 && ReportAttributeHandler.isDateTimeCustomAttribute((long)attribActionId)) {
                  requestObject.put("TIME_FORMAT", "dd/MM/yyyy");
                  String ldapName = fieldObject.optString("ATTRIB_LDAP_NAME") != null ? fieldObject.optString("ATTRIB_LDAP_NAME") : "";
                  if (fieldId == 1) {
                     if (beanVal.length() <= 0
                        || beanVal.equals("0")
                           && !ldapName.equalsIgnoreCase("accountExpires")
                           && !ldapName.equalsIgnoreCase("msDS-UserPasswordExpiryTimeComputed")) {
                        fieldObject.put("FIELD_DISPLAY_VALUE", beanVal);
                     } else {
                        fieldObject.put(
                           "FIELD_DISPLAY_VALUE",
                           ReportAttributeHandler.getCustomAttribDate(
                              ldapName, beanVal, requestObject, ResourceBundleMgr.getInstance().getBundle(requestObject)
                           )
                        );
                     }

                     fieldObject.put("FIELD_VALUE", fieldObject.optString("FIELD_DISPLAY_VALUE"));
                  } else if (beanVal.length() > 0
                     && (
                        !beanVal.equals("0") || ldapName.equalsIgnoreCase("accountExpires") || ldapName.equalsIgnoreCase("msDS-UserPasswordExpiryTimeComputed")
                     )) {
                     fieldObject.put(
                        "FIELD_DISPLAY_VALUE",
                        ReportAttributeHandler.getCustomAttribDate(ldapName, beanVal, requestObject, ResourceBundleMgr.getInstance().getBundle(requestObject))
                     );
                     fieldObject.put("FIELD_VALUE", beanVal.equals("0") ? System.currentTimeMillis() : CommonUtil.getSystemTimeFromFileTime(beanVal));
                  } else {
                     fieldObject.put("FIELD_DISPLAY_VALUE", "");
                     fieldObject.put("FIELD_VALUE", System.currentTimeMillis());
                  }

                  requestObject.remove("TIME_FORMAT");
               } else {
                  if (attribActionId == 1213) {
                     if (suSessionProp.has("managerText")) {
                        fieldObject.put("FIELD_DISPLAY_VALUE", suSessionProp.optString("managerText"));
                     } else {
                        fieldObject.put("FIELD_DISPLAY_VALUE", beanVal);
                     }

                     fieldObject.put("FIELD_VALUE", beanVal);
                  }

                  if (fieldId == 3) {
                     JSONArray mulValArr = fieldObject.optJSONArray("SUDropDownVals");
                     String selectedDispVal = "";
                     String defaulSelectedVal = "";
                     boolean isSelected = false;

                     for (int v = 0; v < mulValArr.length(); v++) {
                        JSONObject mulVal = new JSONObject(mulValArr.optString(v));
                        String disVal = mulVal.optString("DISPLAY_VAL", null);
                        String orgVal = mulVal.optString("ORIGINAL_VAL", null);
                        if (mulVal.optBoolean("ISSELECTED")) {
                           defaulSelectedVal = orgVal;
                        }

                        if (beanVal.length() > 0 && (attribName.equalsIgnoreCase("COUNTRY") && disVal.contains(beanVal + "(") || beanVal.equals(orgVal))) {
                           isSelected = true;
                           beanVal = orgVal;
                           selectedDispVal = disVal;
                        }
                     }

                     if (isSelected) {
                        fieldObject.put("FIELD_VALUE", beanVal);
                        fieldObject.put("FIELD_DISPLAY_VALUE", selectedDispVal);
                     } else if (beanVal.length() > 0) {
                        String cn = StringUtil.getCNFromDN(beanVal);
                        JSONObject newOption = new JSONObject();
                        newOption.put("ORIGINAL_VAL", beanVal);
                        newOption.put("DISPLAY_VAL", cn.length() == 0 ? beanVal : cn);
                        newOption.put("ISSELECTED", true);
                        mulValArr.put(newOption);
                        fieldObject.put("FIELD_VALUE", beanVal);
                        fieldObject.put("FIELD_DISPLAY_VALUE", cn.length() == 0 ? beanVal : cn);
                     } else {
                        fieldObject.put("FIELD_VALUE", defaulSelectedVal);
                        fieldObject.put("FIELD_DISPLAY_VALUE", "");
                     }
                  } else if (fieldId == 4) {
                     ArrayList<String> beanValueList = new ArrayList<>();
                     ArrayList<String> optionValues = new ArrayList<>();
                     JSONObject originalValVsDispVal = new JSONObject();
                     JSONArray mulValArr = fieldObject.optJSONArray("SUCheckBoxVals");
                     String fieldDispVal = "";

                     for (int v = 0; v < mulValArr.length(); v++) {
                        JSONObject mulValx = new JSONObject(mulValArr.optString(v));
                        String disValx = mulValx.optString("DISPLAY_VAL", null);
                        String orgValx = mulValx.optString("ORIGINAL_VAL", null);
                        Boolean isSel = mulValx.getBoolean("ISSELECTED");
                        if (isSel && beanVal.equals("")) {
                           beanValueList.add(orgValx);
                        }

                        optionValues.add(orgValx);
                        originalValVsDispVal.put(orgValx, disValx);
                     }

                     for (String val : beanVal.split(",")) {
                        val = val.trim();
                        if (val.length() > 0) {
                           beanValueList.add(val);
                           if (!optionValues.contains(val)) {
                              mulValArr.put(new JSONObject().put("DISPLAY_VAL", val).put("ORIGINAL_VAL", val).put("ISSELECTED", true));
                              originalValVsDispVal.put(val, val);
                           }
                        }
                     }

                     fieldObject.put("FIELD_VALUE", beanValueList);

                     for (int v = 0; v < beanValueList.size(); v++) {
                        fieldDispVal = fieldDispVal + (v > 0 ? ", " : "") + originalValVsDispVal.optString(beanValueList.get(v));
                     }

                     fieldObject.put("FIELD_DISPLAY_VALUE", fieldDispVal);
                  } else if (fieldId != 5) {
                     if (attribActionId != 1213) {
                        fieldObject.put("FIELD_DISPLAY_VALUE", beanVal);
                        fieldObject.put("FIELD_VALUE", beanVal.length() == 0 ? fieldObject.optString("DEFAULT_VALUE") : beanVal);
                     }
                  } else {
                     Long dataHandleType = fieldObject.optLong("ATTRIB_DATA_HANDLER_TYPE");
                     JSONArray mulValArr = fieldObject.optJSONArray("SURadioButVals");
                     JSONObject valueVsDisp = new JSONObject();
                     String defaultSelected = "";

                     for (int v = 0; v < mulValArr.length(); v++) {
                        JSONObject mulValx = new JSONObject(mulValArr.optString(v));
                        String disValx = mulValx.optString("DISPLAY_VAL", null);
                        String orgValx = mulValx.optString("ORIGINAL_VAL", null);
                        Boolean isSel = mulValx.getBoolean("ISSELECTED");
                        valueVsDisp.put(orgValx, disValx);
                        if (isSel && dataHandleType != 6L) {
                           defaultSelected = orgValx;
                        }

                        if (dataHandleType == 6L) {
                           isSel = "TRUE".equalsIgnoreCase(orgValx) && "TRUE".equalsIgnoreCase(beanVal)
                              || "FALSE".equalsIgnoreCase(orgValx) && "FALSE".equalsIgnoreCase(beanVal)
                              || ("not set".equalsIgnoreCase(orgValx) || "notset".equalsIgnoreCase(orgValx)) && "".equals(beanVal);
                           if (isSel) {
                              defaultSelected = orgValx;
                           }

                           if ("not set".equalsIgnoreCase(orgValx) || "notset".equalsIgnoreCase(orgValx)) {
                              mulValx.put("ORIGINAL_VAL", "");
                           }
                        }
                     }

                     if (beanVal.length() == 0) {
                        fieldObject.put("FIELD_VALUE", defaultSelected);
                        fieldObject.put("FIELD_DISPLAY_VALUE", "");
                     } else {
                        if (!valueVsDisp.has(beanVal)) {
                           mulValArr.put(new JSONObject().put("DISPLAY_VAL", beanVal).put("ORIGINAL_VAL", beanVal).put("ISSELECTED", true));
                           fieldObject.put("FIELD_DISPLAY_VALUE", beanVal);
                        } else {
                           fieldObject.put("FIELD_DISPLAY_VALUE", valueVsDisp.optString(beanVal));
                        }

                        fieldObject.put("FIELD_VALUE", beanVal);
                     }
                  }
               }
            }
         }
      }
   }

   private static void setStatusMessage(JSONObject responseObject, Properties errorProp) throws Exception {
      ArrayList errorList = (ArrayList)errorProp.get("CREATION_MESSAGE");
      if (errorList != null && !errorList.isEmpty()) {
         Hashtable errorHash = (Hashtable)errorList.get(0);
         String error = (String)errorHash.get("ERROR_MESSAGE");
         if (error.contains("Unable to retrieve the user using the search")) {
            error = "adssp.domain_user.selfservice.body.obj_not_found";
         }

         responseObject.put("eSTATUS", SelfServiceUtil.getCustomizedError(error));
      }
   }

   public static void updateModificationRuleProps(ArrayList<Hashtable> propList, JSONObject cloneSUProp, JSONArray rules, JSONObject idVsVal) {
      try {
         ArrayList userModifiedIds = new ArrayList();
         HashMap ldapNameVsValue = new HashMap();
         Hashtable customValues = new Hashtable();

         for (int i = 0; i < propList.size(); i++) {
            Hashtable prop = propList.get(i);
            userModifiedIds.add(prop.get("MODIFY_ID"));
            ldapNameVsValue.put(prop.get("ATTRIB_LDAP_NAME"), prop.get("ATTRIB_VALUE"));
            customValues.put(prop.get("MODIFY_ID"), prop.get("ATTRIB_VALUE"));
         }

         JSONObject macroVsValues = cloneSUProp.optJSONObject("MACRO_LDAP_VS_VALUE");
         DataObject fieldsObj = UserMgmtUtil.getAttributeDetailsDataObject();

         for (int ruleIndex = 0; ruleIndex < rules.length(); ruleIndex++) {
            JSONObject rule = rules.getJSONObject(ruleIndex);
            JSONArray conditions = rule.getJSONArray("CONDITIONS");
            Boolean cond = true;

            for (int c = 0; c < conditions.length(); c++) {
               JSONObject condition = conditions.getJSONObject(c);
               String logicalOpr = condition.optString("LOGICAL_OPERATOR", null);
               SelfUpdateHandler.RELATIONAL_OPERATORS relationalOpr = SelfUpdateHandler.RELATIONAL_OPERATORS.valueOf(
                  condition.optString("RELATIONAL_OPERATOR", null).toUpperCase()
               );
               String fieldValue = condition.optString("ATTRIB_ACTION_VALUE", null);
               Long actionId = condition.getLong("ATTRIB_ACTION_ID");
               Criteria fieldCrit = new Criteria(Column.getColumn("ADSMAttributeDetails", "MODIFY_ID"), actionId, 0);
               Row fieldRow = fieldsObj.getRow("ADSMAttributeDetails", fieldCrit);
               String fieldName = (String)fieldRow.get("ATTRIB_COLUMN_NAME");
               Boolean tempCond = false;
               Object customValue = CommonUtil.getJsonArrayObject(idVsVal.getJSONObject(actionId.toString()).opt("FIELD_VALUE"));
               if (customValues.containsKey(actionId)) {
                  customValue = customValues.get(actionId);
               }

               if (customValue instanceof JSONArray) {
                  customValue = CommonUtil.jsonArrayToArrayList((JSONArray)customValue);
               }

               if (customValue instanceof ArrayList) {
                  for (Object custVal : (ArrayList)customValue) {
                     if (!tempCond) {
                        tempCond = checkModificationRule(relationalOpr, custVal.toString(), fieldValue);
                     }
                  }
               } else {
                  tempCond = checkModificationRule(relationalOpr, customValue.toString(), fieldValue);
               }

               if ("or".equals(logicalOpr)) {
                  cond = cond || tempCond;
               } else {
                  cond = cond && tempCond;
               }
            }

            if (cond) {
               ArrayList modifyIds = new ArrayList();
               Hashtable modifyIdVsValue = new Hashtable();
               JSONArray modifyList = rule.getJSONArray("MODIFY");

               for (int m = 0; m < modifyList.length(); m++) {
                  JSONObject modifyDetails = modifyList.getJSONObject(m);
                  Long modifyId = modifyDetails.getLong("ATTRIB_ACTION_ID");
                  if (!userModifiedIds.contains(modifyId)) {
                     String modifyValue = modifyDetails.optString("ATTRIB_ACTION_VALUE", null);
                     if (modifyValue.contains("%")) {
                        ArrayList<String> macrosList = StringUtil.getMacrosFromString(modifyValue);

                        for (int i = 0; i < macrosList.size(); i++) {
                           String macro = macrosList.get(i);
                           if (ldapNameVsValue.get(macro) != null) {
                              modifyValue = modifyValue.replace("%" + macro + "%", (String)ldapNameVsValue.get(macro));
                           } else if (macroVsValues.has(macro)) {
                              modifyValue = modifyValue.replace("%" + macro + "%", (String)macroVsValues.get(macro));
                           }
                        }
                     }

                     modifyIdVsValue.put(modifyId, modifyValue);
                     modifyIds.add(modifyId);
                  }
               }

               ArrayList<Hashtable> attribList = UserUtil.getAttributeDetailsForActionIds(modifyIds);

               for (int ix = 0; ix < attribList.size(); ix++) {
                  Hashtable prop = attribList.get(ix);
                  String attrName = (String)prop.get("ATTRIB_COLUMN_NAME");
                  Integer attrId = (Integer)prop.get("ATTRIB_ID");
                  Long modifyId = (Long)prop.get("MODIFY_ID");
                  String modifyVal = (String)modifyIdVsValue.get(modifyId);
                  switch (attrId) {
                     case 1055:
                        if (modifyVal.contains(",") && modifyVal.contains("(") && modifyVal.contains(")")) {
                           modifyVal = modifyVal.substring(modifyVal.indexOf(",") + 1, modifyVal.indexOf("("));
                        }
                        break;
                     case 1071:
                        if (modifyVal.contains(",") && modifyVal.contains("(") && modifyVal.contains(")")) {
                           modifyVal = modifyVal.substring(modifyVal.indexOf("(") + 1, modifyVal.indexOf(")"));
                        }
                        break;
                     case 1072:
                        if (modifyVal.contains(",") && modifyVal.contains("(") && modifyVal.contains(")")) {
                           modifyVal = modifyVal.substring(0, modifyVal.indexOf(","));
                        }
                  }

                  prop.put("ATTRIB_VALUE", modifyVal);
                  boolean isSame = false;

                  try {
                     if (modifyId >= 1350L && customValues.get(modifyId.toString()) != null) {
                        String[] custValArr = (String[])customValues.get(modifyId.toString());
                        isSame = custValArr.length == 1 && custValArr[0].equals(modifyVal);
                     } else if (cloneSUProp.has(attrName)) {
                        isSame = cloneSUProp.optString(attrName).equals(modifyVal);
                     }
                  } catch (IllegalArgumentException var26) {
                     logger.log(Level.INFO, "Invalid bean property name: " + attrName + " Exception");
                  }

                  if (!isSame) {
                     propList.add(prop);
                  }
               }
            }
         }
      } catch (Exception var27) {
         logger.log(Level.SEVERE, ":: Exception in the updateModificationRuleProps:: " + var27.getMessage(), (Throwable)var27);
      }
   }

   public static void keyPairValueData(JSONObject request, Hashtable keyPairValue, JSONArray updatedAttr) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
      String ipAddress = request.optString("IP_ADDRESS");
      JSONObject result = CommonUtil.getHostDetails(request, ipAddress);
      keyPairValue.put("hostName", result.optString("host"));
      keyPairValue.put("ipAddress", result.optString("ip"));
      keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
      keyPairValue.put("updatedAttributes", updatedAttr);
   }

   private static void sendSelfUpdateFailureNotification(JSONObject request, String domainName, String loginName, Long policyId, JSONArray updatedAttr) throws Exception {
      Hashtable keyPairValue = new Hashtable();
      ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
      keyPairValueData(request, keyPairValue, updatedAttr);
      keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.self_update_fail_admin"));
      keyPairValue.put("action", adminRb.getString("adssp.common.text.self_update_mail"));
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
      PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "SELF_UPDATE", false);
   }

   private static void sendSelfUpdateNotification(JSONObject request, String domainName, String loginName, Long policyId, JSONArray updatedAttr) throws Exception {
      Hashtable keyPairValue = new Hashtable();
      keyPairValueData(request, keyPairValue, updatedAttr);
      ArrayList nIds = new ArrayList();
      nIds.add(15L);
      nIds.add(16L);
      PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
      ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
      keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.self_update_admin"));
      keyPairValue.put("action", adminRb.getString("adssp.common.text.self_update_mail"));
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
      PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "SELF_UPDATE", true);
   }

   private static String getErrorMessage(Properties prop, ADSSPResourceBundle rb) {
      String errorMessage = "adssp.common.text.success";

      try {
         logger.log(Level.INFO, "MESSAGE LIST PROPS ............ " + prop);
         ArrayList<Hashtable> messageList = (ArrayList<Hashtable>)prop.get("CREATION_MESSAGE");
         if (messageList != null && !messageList.isEmpty()) {
            for (int i = 0; i < messageList.size(); i++) {
               Hashtable errMsgs = messageList.get(i);
               String msg = (String)errMsgs.get("ERROR_MESSAGE");
               if (msg != null && !msg.equals("adssp.common.text.success")) {
                  return msg;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in the getErrorMessage:: " + var7.getMessage(), (Throwable)var7);
      }

      logger.log(Level.INFO, errorMessage + "ERROR MESSAGE FROM THE NATIVE TO DB ::: " + errorMessage);
      return errorMessage;
   }

   private Hashtable getAuditProps(
      String password, ArrayList propList, ArrayList modifyList, ArrayList tsList, ArrayList winNTAttributeList, ArrayList groupList
   ) {
      Hashtable hash = new Hashtable();

      for (int i = 0; i < propList.size(); i++) {
         Hashtable prop = (Hashtable)propList.get(i);
         String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
         Object ldapValue = prop.get("ATTRIB_VALUE");
         String str = "";
         if (ldapValue instanceof String) {
            str = (String)ldapValue;
         } else if (ldapValue instanceof Long) {
            str = ((Long)ldapValue).toString();
         } else {
            ArrayList list = (ArrayList)ldapValue;

            for (int j = 0; j < list.size(); j++) {
               str = str + (String)list.get(j);
            }
         }

         hash.put(ldapName, str);
      }

      return hash;
   }

   public static void initSessionProps(JSONObject suSessionProp) throws Exception {
      suSessionProp.put("attributeList", new JSONArray());
      suSessionProp.put("customAttributeList", new JSONArray());
      suSessionProp.put("resultAttributeList", new JSONArray());
      suSessionProp.put("selectedSIDs", new JSONArray());
      suSessionProp.put("deSelectedSIDs", new JSONArray());
      suSessionProp.put("homeDriveList", new JSONArray());
      suSessionProp.put("MEMBER_OF", new JSONArray());
      suSessionProp.put("mailServers", new JSONArray());
      suSessionProp.put("mailServerDNs", new JSONArray());
      suSessionProp.put("mailBoxStores", new JSONArray());
      suSessionProp.put("mailBoxStoreDNs", new JSONArray());
      suSessionProp.put("mRrecipientsDisplayList", new JSONArray());
      suSessionProp.put("mRrecipientsDNList", new JSONArray());
      suSessionProp.put("mRrecipientsDNList", new JSONArray());
      suSessionProp.put("REJECT_MESSAGES_FROM", new JSONArray());
      suSessionProp.put("ACCEPT_MESSAGES_FROM", new JSONArray());
      suSessionProp.put("sobDisplayList", new JSONArray());
      suSessionProp.put("sobDNList", new JSONArray());
      suSessionProp.put("SEND_ON_BEHALF", new JSONArray());
      suSessionProp.put("PROTOCOL_SETTINGS", new JSONArray());
      suSessionProp.put("meMRrecipientsDisplayList", new JSONArray());
      suSessionProp.put("meMRrecipientsDNList", new JSONArray());
      suSessionProp.put("msExchAdminGroupDisplayList", new JSONArray());
      suSessionProp.put("msExchAdminGroupDNList", new JSONArray());
      suSessionProp.put("proxyAddress", new JSONArray());
      suSessionProp.put("meProxyAddress", new JSONArray());
      suSessionProp.put("EMAIL_PROXY_ADDRESSES", new JSONArray());
      suSessionProp.put("tsHomeDriveList", new JSONArray());
      suSessionProp.put("disconnectionValues", new JSONArray());
      suSessionProp.put("disconnectionLabel", new JSONArray());
      suSessionProp.put("activeSessionValues", new JSONArray());
      suSessionProp.put("activeSessionLabel", new JSONArray());
      suSessionProp.put("idleSessionValues", new JSONArray());
      suSessionProp.put("idleSessionLabel", new JSONArray());
      suSessionProp.put("PRIMARY_GROUP", new JSONObject());
      suSessionProp.put("CUSTOM_ID_VS_VALUE", new JSONObject());
   }

   public static void getUsersList(JSONObject requestObject, JSONObject responseObject) throws Exception {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      int range = 100;
      int startIndex = requestObject.optInt("START_COUNT", 1);
      String domainName = requestObject.optString("domainName");
      String searchPattern = requestObject.has("SEARCH_STRING") ? requestObject.optString("SEARCH_STRING") : "";
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      String rootDomainNamingcontext = null;
      if (domainName.length() == 0) {
         Properties domainProps = DomainHandler.getSelectedDomain(loginId);
         domainName = domainProps.getProperty("DOMAIN_NAME");
         rootDomainNamingcontext = domainProps.getProperty("ROOT_DOMAIN_NAMING_CONTEXT");
      } else {
         ArrayList permitedDomainNameList = DomainHandler.getDomainNameList(true);
         if (!permitedDomainNameList.contains(domainName)) {
            domainName = (String)permitedDomainNameList.get(0);
         }

         Properties properties = DomainHandler.getConfiguredValues(domainName, loginId);
         rootDomainNamingcontext = properties.getProperty("ROOT_DOMAIN_NAMING_CONTEXT");
      }

      ArrayList domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, loginId, new String[]{"DOMAIN_DISPLAY_NAME", "DOMAIN_NAME"});
      range = requestObject.optInt("ROW_COUNT", range);
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      ArrayList ouList = (ArrayList)aaaDetails.get("OUs");
      logger.log(
         Level.INFO,
         "Search Pattern : "
            + searchPattern
            + " : domain Name : "
            + domainName
            + " : start index : "
            + startIndex
            + " : Range : "
            + range
            + " : OU LIST : "
            + ouList
      );
      ArrayList ouGuidList = new ArrayList();
      ArrayList grpGuidList = new ArrayList();
      if (session.getAttribute("MANAGER_CONTAINERS") != null) {
         JSONObject managerContainers = (JSONObject)session.getAttribute("MANAGER_CONTAINERS");
         if (managerContainers.has(domainName) && !managerContainers.getJSONObject(domainName).has(SULayoutHandler.DOMAIN_OBJECT_TYPE_ID.toString())) {
            JSONArray ouObj = (JSONArray)managerContainers.getJSONObject(domainName).get(SULayoutHandler.OU_OBJECT_TYPE_ID.toString());

            for (int i = 0; i < ouObj.length(); i++) {
               ouGuidList.add(((JSONObject)ouObj.get(i)).optString("OBJECT_GUID", null));
            }

            grpGuidList = CommonUtil.jsonArrayToArrayList(
               (JSONArray)managerContainers.getJSONObject(domainName).get(SULayoutHandler.GROUP_OBJECT_TYPE_ID.toString())
            );
         }
      }

      Hashtable queryDetails = new Hashtable();
      String[] columns = new String[]{"OBJECT_GUID", "OU_NAME", "SAM_ACCOUNT_NAME", "DN_STRING", "DISPLAY_NAME", "NAME"};
      String[] searchColumns = new String[]{"DISPLAY_NAME", "NAME", "OU_NAME"};
      String sortColumn = "DISPLAY_NAME";
      queryDetails.put("SEARCH_STRING", searchPattern);
      queryDetails.put("DOMAIN_NAME", domainName);
      queryDetails.put("START_INDEX", startIndex);
      queryDetails.put("NUM_OF_OBJECTS", range);
      queryDetails.put("OU_LIST", ouList);
      queryDetails.put("OU_GUID_LIST", ouGuidList);
      queryDetails.put("GROUP_GUID_LIST", grpGuidList);
      queryDetails.put("SELECT_COLUMNS", columns);
      queryDetails.put("SEARCH_COLUMNS", searchColumns);
      queryDetails.put("SORT_COLUMN", sortColumn);
      queryDetails.put("IS_COLUMN_SEARCH", true);
      Long polID = (Long)session.getValue("POLICY_ID");
      Long layoutID = SULayoutHandler.getLayoutID(polID);
      boolean isSearchAllowed = SULayoutHandler.isManagerSearchAllowed(layoutID);
      boolean isAdmin = ADSSPRoleHandler.isAdminUser(loginId);
      ArrayList objectList = new ArrayList();
      responseObject.put("IS_SEARCH_ALLOWED", isAdmin || isSearchAllowed);
      if (isAdmin || isSearchAllowed) {
         Long count = new Long(UserUtil.getUsersCount(new Hashtable(queryDetails)).intValue());
         if (count > 0L) {
            objectList = UserUtil.getUsersList(queryDetails);
         }

         responseObject.put("USERS_LIST", objectList);
         JSONObject navigationDetails = new JSONObject();
         navigationDetails.put("START_COUNT", objectList.size() > 0 ? startIndex : 0);
         navigationDetails.put("END_COUNT", startIndex + objectList.size() - 1);
         navigationDetails.put("ROW_COUNT", range);
         navigationDetails.put("TOTAL_COUNT", count);
         responseObject.put("NAVIGATION_DETAILS", navigationDetails);
      }

      responseObject.put("DOMAIN_DETAILS", domainList);
   }

   public static void removePhoto(JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONArray updatedAttr = new JSONArray();
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long policyId = (Long)session.getAttribute("POLICY_ID");
      String domainName = AuthUtil.getUserCredential().getDomainName();
      String loginName = AuthUtil.getUserCredential().getLoginName();
      String distinguishedName = (String)session.getAttribute("updateDN");
      String guid = (String)session.getAttribute("objGuid");
      String photoAttrib = (String)session.getAttribute("photoAttrib");
      if (distinguishedName != null && guid != null && photoAttrib != null) {
         NativeError photoErr = ADHandler.removePhoto(distinguishedName, guid, photoAttrib, domainName, 1L);
         ArrayList messageList = photoErr.getErrorMessage(guid);
         if (!messageList.isEmpty()) {
            String statusMessage = rb.getString((String)messageList.get(0));
            SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.self_update", 0, statusMessage);
            responseObject.put("eSTATUS", statusMessage);
         } else {
            SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.self_update", 1, "adssp.common.text.success");
            responseObject.put("sSTATUS", rb.getString("adssp.domain_user.my_info.remove_photo_attrib.success"));
            JSONObject json = new JSONObject();
            json.put("DISP_NAME", "adssp.domain_user.my_info.photo_text");
            json.put("LDAP_NAME", "");
            json.put("VALUE", "adssp.domain_user.my_info.remove_photo_notification.success");
            json.put("MODIFY_ID", 0L);
            json.put("LAYOUT_ID", 0L);
            updatedAttr.put(json);
            sendSelfUpdateNotification(requestObject, domainName, loginName, policyId, updatedAttr);
         }
      } else {
         responseObject.put("eSTATUS", rb.getString("adssp.error.native.self_update.constraint_violation"));
      }

      setPhotoPathInResponse(requestObject, responseObject, guid, distinguishedName, domainName, photoAttrib);
   }

   public static void setPhotoPathInResponse(
      JSONObject requestObject, JSONObject responseObject, String objectGuid, String distinguishedName, String domainName, String photoAttrib
   ) throws Exception {
      PhotoUploadHandler.createPhoto(objectGuid, distinguishedName, domainName, 1L, photoAttrib);
      String photoPath = "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", requestObject.optString("CONTEXT_PATH"))
         + objectGuid
         + ".jpeg"
         + "?cT="
         + System.currentTimeMillis();
      responseObject.put("IS_PHOTO_EXISTS", new File("../webapps/adssp/temp/profilephotos/" + objectGuid + ".jpeg").exists());
      if (!responseObject.optBoolean("IS_PHOTO_EXISTS")) {
         photoPath = requestObject.optString("CONTEXT_PATH") + "/webclient/images/default-user-photo.png";
      }

      responseObject.put("PHOTO_PATH", photoPath);
   }

   public static synchronized void uploadPhoto(String modifiedFileIndex, HttpServletRequest request, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONArray updatedAttr = new JSONArray();
      HttpSession session = request.getSession();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long policyId = (Long)session.getAttribute("POLICY_ID");
      String domainName = AuthUtil.getUserCredential().getDomainName();
      String loginName = AuthUtil.getUserCredential().getLoginName();
      String distinguishedName = (String)session.getAttribute("updateDN");
      String guid = (String)session.getAttribute("objGuid");
      String photoAttrib = (String)session.getAttribute("photoAttrib");
      Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
      JSONObject layoutDetails = (JSONObject)aaaDetails.get("LAYOUTDETAILS");
      boolean isPhotoEnabled = layoutDetails.getJSONObject("nonCustomFields").has(Integer.toString(1956));
      JSONObject pUC = layoutDetails.optJSONObject("photoUploadConfig");
      if (distinguishedName != null && guid != null && photoAttrib != null && pUC != null) {
         String message = PhotoUploadHandler.validatePhoto(modifiedFileIndex, guid, request, pUC, photoAttrib);
         if (!message.equals("adssp.domain_user.my_info.update_photo_attrib.success")) {
            responseObject.put("eSTATUS", rb.getString(message));
            session.setAttribute("cropSize", "error");
         } else {
            session.setAttribute("cropSize", "success");
         }

         if (isPhotoEnabled && message.equals("adssp.domain_user.my_info.update_photo_attrib.success")) {
            NativeError photoErr = PhotoUploadHandler.uploadPhoto(modifiedFileIndex, request, guid, distinguishedName, domainName, 1L, photoAttrib);
            ArrayList messageList = photoErr.getErrorMessage(guid);
            if (!messageList.isEmpty()) {
               String statusMessage = rb.getString((String)messageList.get(0));
               responseObject.put("eSTATUS", statusMessage);
               SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.self_update", 0, statusMessage);
            } else {
               responseObject.put("sSTATUS", rb.getString("adssp.domain_user.my_info.update_photo_attrib.success"));
               SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.self_update", 1, "adssp.common.text.success");
            }

            JSONObject json = new JSONObject();
            json.put("DISP_NAME", "adssp.domain_user.my_info.photo_text");
            json.put("LDAP_NAME", "");
            json.put("VALUE", "adssp.domain_user.my_info.photo_uploaded_text");
            json.put("MODIFY_ID", 0L);
            json.put("LAYOUT_ID", 0L);
            updatedAttr.put(json);
            sendSelfUpdateNotification(requestObject, domainName, loginName, policyId, updatedAttr);
         }
      } else {
         responseObject.put("eSTATUS", rb.getString("adssp.error.native.self_update.constraint_violation"));
      }

      setPhotoPathInResponse(requestObject, responseObject, guid, distinguishedName, domainName, photoAttrib);
   }

   public static ArrayList<Hashtable> getUpdatedValues(
      JSONObject fieldDetails, JSONObject bmBean, String distinguishedName, Long policyId, String domainName, Long[] ids
   ) throws Exception {
      ArrayList<Hashtable> propertiesList = new ArrayList<>();
      JSONObject customIdVsValue = bmBean.getJSONObject("CUSTOM_ID_VS_VALUE");
      List<Long> idList = new ArrayList<>();
      List<Long> multiValuedIdList = new ArrayList<>();
      Hashtable<Long, Object> idVsValue = new Hashtable<>();

      for (Long attribActionId : ids) {
         if (fieldDetails.has(attribActionId.toString())) {
            JSONObject fieldDetail = fieldDetails.getJSONObject(attribActionId.toString());
            Object fieldValue = CommonUtil.getJsonArrayObject(fieldDetail.get("FIELD_VALUE"));
            String attribActionName = fieldDetail.optString("ATTRIB_ACTION_NAME", null);
            String prevValue = "";
            if (attribActionId >= 1350L && attribActionId <= 1400L) {
               prevValue = customIdVsValue.optString(attribActionId.toString());
               if (fieldValue instanceof JSONArray) {
                  JSONArray tmpVal = (JSONArray)fieldValue;
                  if (tmpVal.length() == 0) {
                     if (!prevValue.equalsIgnoreCase("")) {
                        idList.add(attribActionId);
                        idVsValue.put(attribActionId, "");
                     }
                  } else if (tmpVal.length() == 1 && !prevValue.equalsIgnoreCase(tmpVal.get(0).toString())) {
                     idList.add(attribActionId);
                     idVsValue.put(attribActionId, tmpVal.get(0).toString());
                  } else {
                     List prevValArray = Arrays.asList(prevValue.toLowerCase().split(","));
                     if (prevValArray.size() != tmpVal.length()) {
                        idList.add(attribActionId);
                        multiValuedIdList.add(attribActionId);
                        idVsValue.put(attribActionId, jsonArrayToString(tmpVal, ","));
                     } else {
                        for (int i = 0; i < tmpVal.length(); i++) {
                           if (!prevValArray.contains(tmpVal.get(i).toString().toLowerCase())) {
                              idList.add(attribActionId);
                              multiValuedIdList.add(attribActionId);
                              idVsValue.put(attribActionId, jsonArrayToString(tmpVal, ","));
                              break;
                           }
                        }
                     }
                  }
               } else if (!prevValue.equalsIgnoreCase(fieldValue.toString())) {
                  idList.add(attribActionId);
                  idVsValue.put(attribActionId, fieldValue.toString());
               }
            } else {
               prevValue = bmBean.optString(attribActionName);
               if (fieldDetail.optString("ATTRIB_ACTION_NAME").equalsIgnoreCase("COUNTRY") && fieldDetail.has("COUNTRY")) {
                  for (String attrName : UserMgmtUtil.generalProp) {
                     String currVal = fieldDetail.optString(attrName);
                     String preVal = bmBean.optString(attrName);
                     if (!currVal.equalsIgnoreCase(preVal)) {
                        AddUserClientUtil.updateModifiedValues(attrName, preVal, currVal, propertiesList);
                     }
                  }
               } else {
                  AddUserClientUtil.updateModifiedValues(attribActionName, prevValue, fieldValue, propertiesList);
               }
            }
         }
      }

      Hashtable nameHash = UserMgmtUtil.getColValueForModifyId(idList.toArray(new Long[idList.size()]), "ATTRIB_COLUMN_NAME");
      Enumeration e = nameHash.keys();

      while (e.hasMoreElements()) {
         String key = (String)e.nextElement();
         String columnName = (String)nameHash.get(key);
         Hashtable colValHash = new Hashtable();
         colValHash.put("ATTRIB_COLUMN_NAME", columnName);
         colValHash.put("MODIFY_ID", key);
         Hashtable h = AddUserHandler.getInstance().getAttributeDetails(colValHash);
         if (!multiValuedIdList.contains(Long.valueOf(key))) {
            h.put("ATTRIB_VALUE", idVsValue.get(Long.valueOf(key)));
         } else {
            String valArray = (String)idVsValue.get(Long.valueOf(key));
            List valList = new ArrayList<>(Arrays.asList(valArray.split(",")));
            h.put("ATTRIB_VALUE", valList);
            h.put("ATTRIB_VALUE_COUNT", (long)valList.size());
         }

         propertiesList.add(h);
      }

      return propertiesList;
   }

   public static String jsonArrayToString(JSONArray jsonArray, String seperator) throws Exception {
      String result = "";
      if (jsonArray != null) {
         for (int i = 0; i < jsonArray.length(); i++) {
            result = result + jsonArray.get(i).toString();
            if (i + 1 != jsonArray.length()) {
               result = result + seperator;
            }
         }
      }

      return result;
   }

   public static boolean checkModificationRule(SelfUpdateHandler.RELATIONAL_OPERATORS relationalOperator, String value1, String value2) {
      switch (relationalOperator) {
         case EQUALS:
            return value1.equals(value2);
         case NOT_EQUALS:
            return !value1.equals(value2);
         case CONTAINS:
            return value1.contains(value2);
         case NOT_CONTAINS:
            return !value1.contains(value2);
         case STARTS_WITH:
            return value1.startsWith(value2);
         case ENDS_WITH:
            return value1.endsWith(value2);
         case EMPTY:
            return value1.isEmpty();
         case NOT_EMPTY:
            return !value1.isEmpty();
         default:
            return false;
      }
   }

   public static void setProperties(ArrayList<Hashtable> propertiesToBeUpdated, Properties specialProps) {
      for (Hashtable hashtable : propertiesToBeUpdated) {
         String attributeName = (String)hashtable.get("ATTRIB_LDAP_NAME");
         Integer attributeId = (Integer)hashtable.get("ATTRIB_ID");
         String attribValue = hashtable.get("ATTRIB_VALUE").toString();
         if (attribValue != null && (attributeId <= 1500 || attributeId > 2000)) {
            if (attributeName.equalsIgnoreCase("name")) {
               specialProps.put("userName", hashtable.get("ATTRIB_VALUE"));
            } else if (attributeName.equalsIgnoreCase("sAMAccountName")) {
               if (attribValue.length() > 19) {
                  attribValue = attribValue.substring(0, 19);
               }

               specialProps.put("samAccountName", attribValue);
               hashtable.put("ATTRIB_VALUE", attribValue);
            } else if ("userPrincipalName".equals(attributeName)) {
               if (!attribValue.contains("@")) {
                  attribValue = attribValue + "@" + specialProps.get("domainDNS");
               }

               hashtable.put("ATTRIB_VALUE", attribValue);
            } else if (attributeName.equalsIgnoreCase("distinguishedName")) {
               specialProps.put("distinguishedName", attribValue);
            } else if (attributeName.startsWith("ts")) {
               if (hashtable.get("DW_CONTROL_CODE") != null) {
                  hashtable.remove("DW_CONTROL_CODE");
               }
            } else if (attributeName.equalsIgnoreCase("userFlags")) {
               if (attribValue.equals("0")) {
                  hashtable.put("ATTRIB_AND_VALUE", String.valueOf(-65));
               } else {
                  hashtable.put("ATTRIB_AND_VALUE", String.valueOf(-1));
               }
            } else if (attributeName.equalsIgnoreCase("proxyAddresses")) {
               hashtable.put("DW_CONTROL_CODE", 3L);
            } else if (!attributeName.equalsIgnoreCase("description")
               && !attributeName.equalsIgnoreCase("sn")
               && !attributeName.equalsIgnoreCase("mailNickName")) {
               if (attributeName.equalsIgnoreCase("initials")) {
                  if (attribValue.length() > 0) {
                     if (attribValue.length() > 6) {
                        attribValue = attribValue.substring(0, 6);
                     }

                     hashtable.put("ATTRIB_VALUE", attribValue);
                     hashtable.put("DATA_HANDLER_TYPE", 3L);
                  } else {
                     hashtable.put("ATTRIB_VALUE", "");
                     hashtable.put("DW_CONTROL_CODE", 1L);
                  }
               } else if (!attributeName.equals("")) {
                  Long type = new Long(hashtable.get("DATA_HANDLER_TYPE").toString());
                  if (attribValue.length() > 0) {
                     if (type == 10L) {
                        if (ReportAttributeHandler.isDateTimeCustomAttribute((Long)hashtable.get("MODIFY_ID"))) {
                           hashtable.put("ATTRIB_VALUE", CommonUtil.getFileTimeFromSystemTime(attribValue));
                        } else {
                           hashtable.put("ATTRIB_VALUE", new BigInteger(attribValue).longValue());
                        }
                     } else {
                        long attribValueCount = (Long)hashtable.get("ATTRIB_VALUE_COUNT");
                        if (attribValueCount == 1L) {
                           hashtable.put("ATTRIB_VALUE", attribValue);
                        }
                     }

                     if (hashtable.get("DW_CONTROL_CODE") != null) {
                        hashtable.remove("DW_CONTROL_CODE");
                     }
                  } else {
                     hashtable.put("ATTRIB_VALUE", type == 10L ? 0L : "");
                     hashtable.put("DW_CONTROL_CODE", 1L);
                  }
               }
            } else if (attribValue.length() > 0) {
               hashtable.put("DATA_HANDLER_TYPE", 3L);
            } else {
               hashtable.put("DW_CONTROL_CODE", 1L);
            }
         } else if (!attributeName.equals("")) {
            Long type = new Long(hashtable.get("DATA_HANDLER_TYPE").toString());
            if (attribValue.length() > 0) {
               if (type == 10L) {
                  if (ReportAttributeHandler.isDateTimeCustomAttribute((Long)hashtable.get("MODIFY_ID"))) {
                     Long timeInMillis = CommonUtil.getFileTimeFromSystemTime(attribValue);
                     hashtable.put("ATTRIB_VALUE", timeInMillis);
                     if (timeInMillis == 0L) {
                        logger.log(Level.INFO, "Invalid value while setting date. So, clearing the field");
                        hashtable.put("ATTRIB_VALUE", 0L);
                        hashtable.put("DW_CONTROL_CODE", 1L);
                     }
                  } else {
                     hashtable.put("ATTRIB_VALUE", new BigInteger(attribValue).longValue());
                  }
               } else {
                  long attribValueCount = (Long)hashtable.get("ATTRIB_VALUE_COUNT");
                  if (attribValueCount == 1L) {
                     hashtable.put("ATTRIB_VALUE", attribValue);
                  } else if (type == 6L && attribValueCount > 1L) {
                     hashtable.put("ATTRIB_VALUE", ((List)hashtable.get("ATTRIB_VALUE")).get(0));
                     hashtable.put("ATTRIB_VALUE_COUNT", 1L);
                  }
               }

               if (hashtable.get("DW_CONTROL_CODE") != null) {
                  hashtable.remove("DW_CONTROL_CODE");
               }
            } else {
               hashtable.put("ATTRIB_VALUE", type == 10L ? 0L : "");
               hashtable.put("DW_CONTROL_CODE", 1L);
            }
         }
      }
   }

   public static void isValidOptionSelected(JSONArray optionalValues, Hashtable attributeDetails, int fieldId) {
      Object fieldValObject = attributeDetails.get("ATTRIB_VALUE");
      Set<String> validOptions = new HashSet<>();
      if (fieldId == 3) {
         if ((Long)attributeDetails.get("MODIFY_ID") == 1219L) {
            for (int optionalIndex = 0; optionalIndex < optionalValues.length(); optionalIndex++) {
               String displayVal = optionalValues.getJSONObject(optionalIndex).optString("DISPLAY_VAL");
               String originalVal = optionalValues.getJSONObject(optionalIndex).optString("ORIGINAL_VAL");
               if (originalVal.equals("SELECT_TEXT")) {
                  validOptions.add("");
                  validOptions.add("0");
               } else {
                  validOptions.add(displayVal.substring(0, displayVal.lastIndexOf("(")));
                  validOptions.add(displayVal.substring(displayVal.lastIndexOf("(") + 1, displayVal.lastIndexOf(")")));
                  validOptions.add(originalVal);
               }
            }
         } else {
            for (int optionalIndexx = 0; optionalIndexx < optionalValues.length(); optionalIndexx++) {
               validOptions.add(
                  optionalValues.getJSONObject(optionalIndexx).optString("ORIGINAL_VAL").equals("SELECT_TEXT")
                     ? ""
                     : optionalValues.getJSONObject(optionalIndexx).optString("ORIGINAL_VAL")
               );
            }
         }
      } else {
         for (int optionalIndexx = 0; optionalIndexx < optionalValues.length(); optionalIndexx++) {
            validOptions.add(optionalValues.getJSONObject(optionalIndexx).optString("ORIGINAL_VAL"));
         }
      }

      if (fieldValObject instanceof ArrayList) {
         for (String fieldVal : (ArrayList)fieldValObject) {
            if (!validOptions.contains(fieldVal)) {
               throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
            }
         }
      } else if (fieldValObject instanceof String && !validOptions.contains((String)fieldValObject)) {
         throw new ADSSPException("adssp_domain_user_my_info_valid_characters");
      }
   }

   public static boolean isEnrollmentProfileAffected(ArrayList<Hashtable> propertiesToBeUpdated, HttpSession session) {
      try {
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         Set<Long> authsToBeRemoved = new HashSet<>();
         if (enrollmentToken != null) {
            enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), new JSONObject());
            ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(enrollmentToken.getDomainName(), "MAIL");
            ArrayList mobileAttributes = SecondaryAttributesHandler.getAttributes(enrollmentToken.getDomainName(), "MOBILE");
            ArrayList adMFAQuestions = ADQuestionsAuthenticator.getMFAADSecurityQuestions(enrollmentToken.getPolicyId(), null);

            for (Hashtable property : propertiesToBeUpdated) {
               String attribLDAPName = (String)property.get("ATTRIB_LDAP_NAME");
               String value = property.get("ATTRIB_VALUE").toString().trim();
               if (enrollmentToken.getEnabledAuths().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)
                  && CommonUtil.listContainsString(mailAttributes, attribLDAPName)) {
                  if (value.length() == 0) {
                     mailAttributes.remove(attribLDAPName);
                     authsToBeRemoved.add(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
                  } else {
                     authsToBeRemoved.remove(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
                     mailAttributes.clear();
                  }
               } else if (enrollmentToken.getEnabledAuths().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)
                  && CommonUtil.listContainsString(mobileAttributes, attribLDAPName)) {
                  if (value.length() == 0) {
                     mobileAttributes.remove(attribLDAPName);
                     authsToBeRemoved.add(MFAConfigurationHandler.SMS_VERIFICATION_ID);
                  } else {
                     authsToBeRemoved.remove(MFAConfigurationHandler.SMS_VERIFICATION_ID);
                     mobileAttributes.clear();
                  }
               } else if (value.length() == 0) {
                  for (int i = 0; i < adMFAQuestions.size(); i++) {
                     JSONObject question = (JSONObject)adMFAQuestions.get(i);
                     if (question != null && question.optString("ATTRIB_LDAP_NAME").equalsIgnoreCase(attribLDAPName)) {
                        authsToBeRemoved.add(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID);
                     }
                  }
               }
            }

            String userDN = UserUtil.getUserDNFrmDB(enrollmentToken.getDomainName(), enrollmentToken.getLoginName());
            if (authsToBeRemoved.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
               Properties attribValues = UserUtil.getUserObjectDetails(userDN, enrollmentToken.getDomainName(), mailAttributes);

               for (int ix = 0; ix < mailAttributes.size(); ix++) {
                  if (attribValues.containsKey(mailAttributes.get(ix).toString())) {
                     List valueList = (List)attribValues.get(mailAttributes.get(ix).toString());
                     if (valueList.size() > 0) {
                        authsToBeRemoved.remove(MFAConfigurationHandler.MAIL_VERIFICATION_ID);
                        break;
                     }
                  }
               }
            }

            if (authsToBeRemoved.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               Properties attribValues = UserUtil.getUserObjectDetails(userDN, enrollmentToken.getDomainName(), mobileAttributes);

               for (int ixx = 0; ixx < mobileAttributes.size(); ixx++) {
                  if (attribValues.containsKey(mobileAttributes.get(ixx).toString())) {
                     List valueList = (List)attribValues.get(mobileAttributes.get(ixx).toString());
                     if (valueList.size() > 0) {
                        authsToBeRemoved.remove(MFAConfigurationHandler.SMS_VERIFICATION_ID);
                        break;
                     }
                  }
               }
            }

            if (authsToBeRemoved.size() > 0) {
               return !enrollmentToken.canRemoveEnrollment(new ArrayList<>(authsToBeRemoved));
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, ":: Exception in the isEnrollmentProfileAffected:: " + var13.getMessage(), (Throwable)var13);
      }

      return false;
   }

   public static enum RELATIONAL_OPERATORS {
      EQUALS,
      NOT_EQUALS,
      CONTAINS,
      NOT_CONTAINS,
      STARTS_WITH,
      ENDS_WITH,
      EMPTY,
      NOT_EMPTY;
   }
}
