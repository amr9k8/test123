package com.manageengine.idmf.fw.iamapps.server.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLConstants;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.net.URLConnection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.EnumUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMAppHandler extends IDMConstants {
   private static final Logger LOGGER = Logger.getLogger(IDMAppHandler.class.getName());
   public static final Long SAML_SSO_MODULE_FLAG = getModuleBitValue("SAML_SSO");
   public static final Long OAUTH_SSO_MODULE_FLAG = getModuleBitValue("OAUTH_SSO");
   public static final Long SCIM_MODULE_FLAG = getModuleBitValue("SCIM");
   public static final Long PWD_SYNC_MODULE_FLAG = getModuleBitValue("PASSWORD_SYNC");
   public static final Long BOOKMARK_MODULE_FLAG = getModuleBitValue("BOOKMARK");
   public static final Long ALL_MODULE_FLAG = 0L;
   public static final Long[] SAML_SSO_MODULE_SUPPORTED_BIT = new Long[]{
      SAML_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG
   };
   public static final Long[] OAUTH_SSO_MODULE_SUPPORTED_BIT = new Long[]{
      OAUTH_SSO_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG
   };
   public static final Long[] PWD_SYNC_MODULE_SUPPORTED_BIT = new Long[]{
      PWD_SYNC_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      PWD_SYNC_MODULE_FLAG + SCIM_MODULE_FLAG,
      PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      PWD_SYNC_MODULE_FLAG + SCIM_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG
   };
   public static final Long[] SCIM_MODULE_SUPPORTED_BIT = new Long[]{
      SCIM_MODULE_FLAG,
      SCIM_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + PWD_SYNC_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + SCIM_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + SCIM_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + PWD_SYNC_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + SCIM_MODULE_FLAG
   };
   public static final Long[] BOOKMARK_MODULE_SUPPORTED_BIT = new Long[]{
      BOOKMARK_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      OAUTH_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG,
      SAML_SSO_MODULE_FLAG + OAUTH_SSO_MODULE_FLAG + BOOKMARK_MODULE_FLAG
   };
   public static final JSONObject ALLOW_HOST_LIST = new JSONObject()
      .put("SAML_SSO", false)
      .put("PASSWORD_SYNC", true)
      .put("SCIM", false)
      .put("OAUTH_SSO", false);
   private static JSONObject moduleImplCache = new JSONObject() {
      public Object get(String key) throws JSONException {
         if (this.has(key)) {
            return super.get(key);
         } else {
            try {
               DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", (Criteria)null);
               if (dataObject.containsTable("IDMFModules")) {
                  Iterator<Row> it = dataObject.getRows("IDMFModules");

                  while (it.hasNext()) {
                     Row r = it.next();
                     String className = r.get("IMPL_CLASS").toString();
                     if (className != null && !"".equals(className.trim())) {
                        IDMAppHandler.moduleImplCache.put(r.get("MODULE_NAME").toString(), Class.forName(className).newInstance());
                     }
                  }
               }

               return super.get(key);
            } catch (Exception var6) {
               return null;
            }
         }
      }
   };

   public static JSONObject getModulesBit() {
      try {
         JSONObject modules = new JSONObject();
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", (Criteria)null);
         if (dataObject.containsTable("IDMFModules")) {
            Iterator<Row> it = dataObject.getRows("IDMFModules");

            while (it.hasNext()) {
               Row r = it.next();
               modules.put(r.get("MODULE_NAME").toString(), r.get("MODULE_BIT"));
            }
         }

         return modules;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
         return new JSONObject();
      }
   }

   public static IDMAppModuleInterface getIDMAppModueImpl(String key) {
      try {
         return (IDMAppModuleInterface)moduleImplCache.get(key);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var2);
         return null;
      }
   }

   public static JSONArray getApplicationModules() {
      String TYPE = IDMResources.ResourceType.IDM_APP_MODULE.getResType();
      JSONArray moduleList = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject allModuleAttributes = new JSONObject();
         allModuleAttributes.put("MODULE_NAME", "ALL");
         allModuleAttributes.put("MODULE_BIT", 0);
         allModuleAttributes.put("MODULE_DISPLAY_NAME", rb.getString("idmf.iamapps.module.all"));
         allModuleAttributes.put("MODULE_TITLE", rb.getString("idmf.iamapps.module.all.title"));
         JSONObject allModule = new JSONObject();
         allModule.put("type", TYPE);
         allModule.put("id", 0);
         allModule.put("attributes", allModuleAttributes);
         moduleList.put(allModule);
         JSONArray modulesList = getModulesList();

         for (int i = 0; i < modulesList.length(); i++) {
            JSONObject mod = modulesList.getJSONObject(i);
            JSONObject moduleAttributes = new JSONObject();
            moduleAttributes.put("MODULE_NAME", mod.optString("MODULE_NAME", null));
            moduleAttributes.put("MODULE_BIT", mod.getLong("MODULE_BIT"));
            moduleAttributes.put("MODULE_DISPLAY_NAME", rb.getString(mod.optString("MODULE_DISPLAY_NAME", null)));
            moduleAttributes.put("MODULE_TITLE", mod.optString("MODULE_DISPLAY_NAME", null) + ".title");
            JSONObject module = new JSONObject();
            module.put("type", TYPE);
            module.put("id", mod.getLong("MODULE_ID"));
            module.put("attributes", moduleAttributes);
            moduleList.put(module);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting Application modules :: " + var10.getMessage(), (Throwable)var10);
      }

      return moduleList;
   }

   public static JSONArray getApplications(String appType) {
      String TYPE = IDMResources.ResourceType.IDM_APP.getResType();
      JSONArray data = null;
      ArrayList tablesList = new ArrayList();
      tablesList.add("IDMFApplications");
      tablesList.add("IDMFApplicationProps");
      Criteria appsCrit = null;
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         appsCrit = new Criteria(Column.getColumn("IDMFApplicationProps", "IS_CUSTOM_APP"), false, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, appsCrit);
         DataObject appsDo = CommonUtil.getPersistence(new boolean[0]).get(query);
         DataObject appConfigDO = DBUtil.getDataObject("IDMFAppConfig", null, null);
         if (!appsDo.isEmpty()) {
            data = new JSONArray();
            Iterator it = appsDo.getRows("IDMFApplications");
            IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
            JSONArray allModuleList = getModulesList();

            while (it.hasNext()) {
               JSONObject appsModelData = new JSONObject();
               appsModelData.put("type", TYPE);
               Row appsRow = (Row)it.next();
               String appName = (String)appsRow.get("APP_NAME");
               Long appId = (Long)appsRow.get("APP_ID");
               appsModelData.put("id", appId);
               JSONObject appDetails = new JSONObject();
               appDetails.put("APP_NAME", appName);
               appDetails.put("ICON_STYLE", appsRow.get("ICON_STYLE"));
               appDetails.put("DISPLAY_NAME", appsRow.get("DISPLAY_NAME"));
               appDetails.put("CATEGORY_ID", appsRow.get("CATEGORY_ID"));
               Criteria appPropsCrit = new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), (Long)appsRow.get("APP_ID"), 0);
               Row appPropsRow = appsDo.getRow("IDMFApplicationProps", appPropsCrit);
               Long suppModuleBit = (Long)appPropsRow.get("SUPPORTED_MODULES_BIT");
               appDetails.put("MODULES_LIST", getSuppportedModData(suppModuleBit, allModuleList));
               JSONArray appRel = null;
               Criteria configuredAppsCrit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_ID"), appId, 0);
               Iterator<Row> configuredApps = appConfigDO.getRows("IDMFAppConfig", configuredAppsCrit);

               while (configuredApps.hasNext()) {
                  Row configRow = configuredApps.next();
                  if (appRel == null) {
                     appRel = new JSONArray();
                  }

                  appRel.put(
                     JSONAPIUtil.getResourceIdentifierObject(
                        IDMResources.ResourceType.IDM_APP_CONFIGURATION.getResType(), configRow.get("APP_CONFIG_ID").toString()
                     )
                  );
               }

               if (appRel != null) {
                  JSONObject rel = new JSONObject();
                  rel.put("configured-apps", JSONAPIUtil.getResourceObject(appRel));
                  appDetails.put("relationships", rel);
               }

               if (appName.equalsIgnoreCase("sapnetweaver") && !isSAPApiExists()) {
                  appDetails.put("error_description", "ads.iamapps.config.sapnetweaver.alert.no_sap_api_found");
               } else if (appName.equalsIgnoreCase("ad")) {
                  JSONObject domainDetails = idmApplicationsImpl.getMultiADDomainList(false);
                  JSONObject domains = domainDetails.optJSONObject("OPTIONS");
                  String errorMsg = "";
                  if (domainDetails.optBoolean("HAS_ERROR")) {
                     errorMsg = "ads.nonad.pwdsync.activedirectory.need_super_admin";
                  } else if (domains == null || domains.length() < 2) {
                     errorMsg = "ads.nonad.pwdsync.activedirectory.need_two_domain";
                  }

                  appDetails.put("error_description", errorMsg);
               }

               appsModelData.put("attributes", appDetails);
               data.put(appsModelData);
            }
         }
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var26);
      }

      return data;
   }

   public static JSONObject getFormDetails(Long appID) {
      JSONObject appDetails = new JSONObject();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFApplications"));
         query.addSelectColumn(Column.getColumn("IDMFApplications", "APP_ID"));
         query.addSelectColumn(Column.getColumn("IDMFApplications", "APP_NAME"));
         query.addSelectColumn(Column.getColumn("IDMFApplicationProps", "APP_ID"));
         query.addSelectColumn(Column.getColumn("IDMFApplicationProps", "SUPPORTED_MODULES_BIT"));
         query.addSelectColumn(Column.getColumn("IDMFApplicationProps", "FORM_FIELDS"));
         query.setCriteria(new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appID, 0));
         query.addJoin(new Join("IDMFApplications", "IDMFApplicationProps", new String[]{"APP_ID"}, new String[]{"APP_ID"}, 2));
         DataObject appsDo = CommonUtil.getPersistence(new boolean[0]).get(query);
         Row appPropsRow = appsDo.getFirstRow("IDMFApplicationProps");
         Row appRow = appsDo.getFirstRow("IDMFApplications");
         if (appPropsRow != null) {
            JSONArray allModuleList = getModulesList();
            JSONObject formFields = new JSONObject((String)appPropsRow.get("FORM_FIELDS"));
            appDetails.put(
               "FORM_SECTIONS",
               getFormFieldList(
                  formFields, appRow.get("APP_NAME").toString(), getSuppportedModData((Long)appPropsRow.get("SUPPORTED_MODULES_BIT"), allModuleList)
               )
            );
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error occurred while fetching app form section fields :: ", (Throwable)var8);
      }

      return appDetails;
   }

   public static JSONArray getIDMAppCategories() {
      JSONArray appCategories = new JSONArray();
      ArrayList<String> tablesList = new ArrayList<>();
      tablesList.add("IDMFApplicationsCategory");
      tablesList.add("IDMFApplications");

      try {
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, false);
         SelectQuery appCategoryQuery = QueryConstructor.get(tablesList, isLeftJoins, (Criteria)null);
         DataObject appCategoryDO = CommonUtil.getPersistence(new boolean[0]).get(appCategoryQuery);
         if (!appCategoryDO.isEmpty()) {
            String APP_CATEGORY_TYPE = IDMResources.ResourceType.IDM_APP_CATEGORY.getResType();
            String APP_TYPE = IDMResources.ResourceType.IDM_APP.getResType();
            Iterator<Row> itrCategory = appCategoryDO.getRows("IDMFApplicationsCategory");

            while (itrCategory.hasNext()) {
               JSONObject categoryModelData = new JSONObject();
               categoryModelData.put("type", APP_CATEGORY_TYPE);
               Row catRow = itrCategory.next();
               categoryModelData.put("id", catRow.get("CATEGORY_ID"));
               categoryModelData.put("attributes", JSONUtil.rowToJSON(catRow));
               JSONArray appRel = null;
               Iterator<Row> categoryApps = appCategoryDO.getRows(
                  "IDMFApplications", new Criteria(Column.getColumn("IDMFApplications", "CATEGORY_ID"), catRow.get("CATEGORY_ID"), 0)
               );

               while (categoryApps.hasNext()) {
                  Row appRow = categoryApps.next();
                  if (appRel == null) {
                     appRel = new JSONArray();
                  }

                  appRel.put(JSONAPIUtil.getResourceIdentifierObject(APP_TYPE, appRow.get("APP_ID").toString()));
               }

               if (appRel != null) {
                  JSONObject rel = new JSONObject();
                  rel.put("category-apps", JSONAPIUtil.getResourceObject(appRel));
                  categoryModelData.put("relationships", rel);
               }

               appCategories.put(categoryModelData);
            }
         }

         return appCategories;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting application categories :: " + var13.getMessage(), (Throwable)var13);
         return null;
      }
   }

   public static String[] getListOfApps(Criteria criteria) {
      List<String> appsList = new ArrayList<>();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("IDMFApplications");
         tableList.add("IDMFApplicationProps");
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableList, criteria);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("IDMFApplications");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               appsList.add((String)row.get("APP_NAME"));
            }

            return appsList.toArray(new String[appsList.size()]);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var6);
      }

      return null;
   }

   public static JSONObject getFormFieldList(JSONObject fieldMappingObj, String appName, JSONArray modulesList) {
      JSONObject fieldObj = new JSONObject();

      try {
         int totalFields = fieldMappingObj.length();

         for (int i = 1; i <= totalFields; i++) {
            JSONObject dispFieldObj = fieldMappingObj.getJSONObject(Integer.toString(i));
            JSONObject eachFieldProp = getFieldData(dispFieldObj, appName);
            String fieldFor = String.valueOf(eachFieldProp.getLong("FIELD_FOR"));
            if (!fieldObj.has(fieldFor)) {
               JSONObject eachFieldSection = new JSONObject();
               if (defaultFormFieldSection.has(fieldFor)) {
                  fillCommonFormSectionDetails(eachFieldSection, fieldFor);
               }

               eachFieldSection.put("FORM_FIELDS", new JSONArray());
               fieldObj.put(fieldFor, eachFieldSection);
            }

            JSONObject eachFieldSection = fieldObj.getJSONObject(fieldFor);
            JSONArray prevFieldArr = eachFieldSection.getJSONArray("FORM_FIELDS");
            prevFieldArr.put(eachFieldProp);
            eachFieldSection.put("FORM_FIELDS", prevFieldArr);
            fieldObj.put(fieldFor, eachFieldSection);
         }

         if (modulesList != null && !appName.equalsIgnoreCase("ad")) {
            for (int i = 0; i < modulesList.length(); i++) {
               JSONObject module = modulesList.getJSONObject(i);
               String sectionId = module.optString("MODULE_BIT", null);
               if (!fieldObj.has(sectionId)) {
                  JSONObject sectionObject = new JSONObject();
                  fillCommonFormSectionDetails(sectionObject, sectionId);
                  sectionObject.put("FORM_FIELDS", new JSONArray());
                  fieldObj.put(sectionId, sectionObject);
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting form fields :: " + var11.getMessage(), (Throwable)var11);
      }

      return fieldObj;
   }

   public static void fillCommonFormSectionDetails(JSONObject formSectionObject, String sectionId) {
      try {
         formSectionObject.put("TITLE", defaultFormFieldSection.getJSONObject(sectionId).optString("TITLE"));
         formSectionObject.put("DESCRIPTION", defaultFormFieldSection.getJSONObject(sectionId).optString("DESCRIPTION"));
         formSectionObject.put("IS_ENABLED", defaultFormFieldSection.getJSONObject(sectionId).optBoolean("IS_ENABLED"));
         formSectionObject.put("ENABLE_DISP_TXT", defaultFormFieldSection.getJSONObject(sectionId).optString("ENABLE_DISP_TXT"));
         formSectionObject.put("MODULE_NAME", defaultFormFieldSection.getJSONObject(sectionId).optString("MODULE_NAME"));
         formSectionObject.put("SUPPORTED_MODULES_BIT", getModuleBitValue(defaultFormFieldSection.getJSONObject(sectionId).optString("MODULE_NAME")));
         formSectionObject.put("FREEZE_CONTAINER", defaultFormFieldSection.getJSONObject(sectionId).optBoolean("IS_ENABLED") ? "" : "freeze white");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception ", (Throwable)var3);
      }
   }

   public static JSONObject getFieldData(JSONObject fieldObj, String appName) {
      try {
         Criteria fieldCrit = new Criteria(Column.getColumn("IDMFApplicationsUIFields", "FIELD_NAME"), fieldObj.optString("FIELD_NAME", null), 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplicationsUIFields", fieldCrit);
         JSONObject fieldData = JSONUtil.getTableFirstRowAsJSON(dataObj, "IDMFApplicationsUIFields");
         fieldData.put("FIELD_FOR", fieldObj.optString("FIELD_FOR", "0"));
         fieldData.put("IS_ENABLED", fieldObj.optBoolean("IS_ENABLED", true));
         fieldData.put("IS_MANDATORY", fieldObj.optBoolean("IS_MANDATORY", true));
         fieldData.put("IS_SECURED", fieldObj.optBoolean("IS_SECURED", false));
         if (fieldObj.has("FIELD_DISPLAY_NAME") || !fieldData.has("FIELD_DISPLAY_NAME")) {
            fieldData.put("FIELD_DISPLAY_NAME", fieldObj.optString("FIELD_DISPLAY_NAME", null));
         }

         fieldData.put("FIELD_TOOL_TIP", fieldObj.optString("FIELD_TOOL_TIP", ""));
         fieldData.put("FIELD_PLACE_HOLDER", fieldObj.optString("FIELD_PLACE_HOLDER", ""));
         if (fieldObj.has("FIELD_VALUE")) {
            fieldData.put("FIELD_VALUE", fieldObj.get("FIELD_VALUE").toString());
         }

         if (appName.equalsIgnoreCase("ad") && fieldData.optString("FIELD_NAME", null).equalsIgnoreCase("DOMAIN_NAME")) {
            fieldData.put("FIELD_TYPE", 2L);
            fieldData.put("FIELD_VALUE", IDMAPIFactory.getIdmApplicationsImpl().getMultiADDomainList(false).toString());
         }

         Long fieldType = fieldData.getLong("FIELD_TYPE");
         if (fieldType == 2L || fieldType == 4L || fieldType == 8L) {
            JSONObject fieldValue = new JSONObject();
            JSONObject fieldValueFormat = new JSONObject(fieldData.optString("FIELD_VALUE", null));
            if (fieldData.optString("FIELD_NAME", null).equalsIgnoreCase("NAMEID_FORMAT")) {
               JSONObject samlProps = SSOSAMLHandler.getSamlProps(getAppId(appName));
               String nameIdFormat = samlProps.optString("NAMEID_FORMAT");
               fieldValue.put("SELECTED_VALUE", !StrUtil.isEmpty(nameIdFormat) ? nameIdFormat : fieldValueFormat.optString("SELECTED_VALUE", null));
            } else {
               fieldValue.put("SELECTED_VALUE", fieldValueFormat.optString("SELECTED_VALUE", null));
            }

            if (fieldType != 2L && fieldType != 8L) {
               JSONArray optArr = new JSONArray();
               JSONArray options = new JSONArray(fieldValueFormat.optString("OPTIONS", null));

               for (int i = 0; i < options.length(); i++) {
                  optArr.put(new JSONObject(options.optString(i, null)));
               }

               fieldValue.put("OPTIONS", optArr);
            } else {
               fieldValue.put("OPTIONS", fieldValueFormat.getJSONObject("OPTIONS"));
            }

            fieldData.put("FIELD_VALUE", fieldValue);
         }

         if (fieldType == 3L) {
            fieldData.put("FIELD_VALUE", fieldData.getBoolean("FIELD_VALUE"));
         }

         if (fieldType == 5L) {
            fieldData.put("ACCEPT", fieldObj.optString("ACCEPT"));
            fieldData.put("IS_BINARY", fieldObj.optBoolean("IS_BINARY"));
         }

         if (fieldData.getBoolean("IS_SECURED")) {
            fieldData.put("FIELD_VALUE", "");
         }

         return fieldData;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting field data :: " + var11.getMessage(), (Throwable)var11);
         return null;
      }
   }

   public static ArrayList getSecuredFieldNames(JSONObject fieldData) {
      ArrayList<String> secFieldNames = new ArrayList<>();

      try {
         int totalFields = fieldData.length();

         for (int i = 1; i <= totalFields; i++) {
            JSONObject fieldObj = fieldData.getJSONObject(Integer.toString(i));
            Boolean isSecuredField = fieldObj.optBoolean("IS_SECURED", false);
            if (isSecuredField) {
               secFieldNames.add(fieldObj.optString("FIELD_NAME", null));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting secured field names :: " + var6.getMessage(), (Throwable)var6);
      }

      return secFieldNames;
   }

   public static Object getPasswordSyncProperty(Long appId, String propName) {
      try {
         Criteria pwdSyncPropsCriteria = new Criteria(Column.getColumn("IDMFPasswordSyncProps", "APP_ID"), appId, 0);
         DataObject pwdSyncPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFPasswordSyncProps", pwdSyncPropsCriteria);
         if (pwdSyncPropsDO.containsTable("IDMFPasswordSyncProps")) {
            Row row = pwdSyncPropsDO.getFirstRow("IDMFPasswordSyncProps");
            return row.get(propName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting password sync property :: " + var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public static JSONArray getModulesList() {
      JSONArray modulesList = new JSONArray();

      try {
         SelectQuery modulesQuery = new SelectQueryImpl(Table.getTable("IDMFModules"));
         modulesQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFModules", "MODULE_PRIORITY"), true));
         modulesQuery.addSelectColumn(Column.getColumn("IDMFModules", "*"));
         DataObject modulesDO = CommonUtil.getPersistence(new boolean[0]).get(modulesQuery);
         if (modulesDO.containsTable("IDMFModules")) {
            Iterator<Row> modulesRowIterator = modulesDO.getRows("IDMFModules");

            while (modulesRowIterator.hasNext()) {
               Row moduleRow = modulesRowIterator.next();
               JSONObject module = new JSONObject();
               module.put("MODULE_ID", moduleRow.get("MODULE_ID"));
               module.put("MODULE_NAME", moduleRow.get("MODULE_NAME"));
               module.put("MODULE_DISPLAY_NAME", moduleRow.get("MODULE_DISPLAY_NAME"));
               module.put("MODULE_BIT", moduleRow.get("MODULE_BIT"));
               module.put("MODULE_PRIORITY", moduleRow.get("MODULE_PRIORITY"));
               module.put("PROPS_TABLE_NAME", moduleRow.get("PROPS_TABLE_NAME"));
               module.put("MODULE_COMPONENT_PATH", moduleRow.get("MODULE_COMPONENT_PATH"));
               module.put("ENFORCE_AUTO_LINKING", moduleRow.get("ENFORCE_AUTO_LINKING"));
               modulesList.put(module);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting modules :: " + var6.getMessage(), (Throwable)var6);
      }

      return modulesList;
   }

   public static String getModulePropsTableName(Long moduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFModules", "MODULE_ID"), moduleId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", crit);
         if (dataObj.containsTable("IDMFModules")) {
            return dataObj.getFirstRow("IDMFModules").get("PROPS_TABLE_NAME").toString();
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return null;
   }

   public static Long getModuleBitValue(String moduleName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFModules", "MODULE_NAME"), moduleName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", crit);
         if (dataObj.containsTable("IDMFModules")) {
            Row row = dataObj.getFirstRow("IDMFModules");
            return (Long)row.get("MODULE_BIT");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return 0L;
   }

   public static String getModuleName(Long moduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFModules", "MODULE_ID"), moduleId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", crit);
         if (dataObj != null && !dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFModules");
            return (String)row.get("MODULE_NAME");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return null;
   }

   public static Long getModuleId(String moduleName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFModules", "MODULE_NAME"), moduleName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFModules", crit);
         if (dataObj != null && !dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFModules");
            return (Long)row.get("MODULE_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return null;
   }

   public static Long getSelModIdByPriority(Long selModuleBit) {
      try {
         JSONArray moduleList = getModulesList();

         for (int i = 0; i < moduleList.length(); i++) {
            JSONObject moduleData = moduleList.getJSONObject(i);
            Long moduleBitVal = moduleData.getLong("MODULE_BIT");
            if ((moduleBitVal & selModuleBit) == moduleBitVal) {
               return moduleData.getLong("MODULE_ID");
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return 0L;
   }

   public static JSONArray getSuppportedModData(Long suppBitModuleForApp, JSONArray allModules) {
      JSONArray moduleList = new JSONArray();

      try {
         for (int i = 0; i < allModules.length(); i++) {
            JSONObject moduleData = allModules.getJSONObject(i);
            Long moduleBit = moduleData.getLong("MODULE_BIT");
            if ((suppBitModuleForApp & moduleBit) == moduleBit) {
               JSONObject suppModData = new JSONObject();
               suppModData.put("MODULE_ID", moduleData.getLong("MODULE_ID"));
               suppModData.put("MODULE_BIT", String.valueOf(moduleData.get("MODULE_BIT")));
               suppModData.put("MODULE_DISPLAY_NAME", moduleData.optString("MODULE_DISPLAY_NAME"));
               suppModData.put("MODULE_NAME", moduleData.optString("MODULE_NAME"));
               suppModData.put("MODULE_PRIORITY", moduleData.optString("MODULE_PRIORITY"));
               suppModData.put("MODULE_COMPONENT_PATH", moduleData.optString("MODULE_COMPONENT_PATH"));
               suppModData.put("ENFORCE_AUTO_LINKING", moduleData.optBoolean("ENFORCE_AUTO_LINKING"));
               moduleList.put(suppModData);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting supported modules data :: " + var7.getMessage(), (Throwable)var7);
      }

      return moduleList;
   }

   public static Long getSupportedForModId(Long appId, Long configId, JSONObject configParams) {
      Long supportedForModId = SAML_SSO_MODULE_FLAG;

      try {
         String appName = getAppName(appId);
         if (configParams.length() == 0) {
            configParams.putOpt("IS_CUSTOM_APP", getAppConfigParams(configId, "IS_CUSTOM_APP"));
            configParams.putOpt("MODULES", getAppConfigParams(configId, "MODULES"));
         }

         if (appName != null && appName.equalsIgnoreCase("office365")) {
            boolean isSSoEnabled = configParams.has("MODULES")
               ? (SAML_SSO_MODULE_FLAG & configParams.getLong("MODULES")) == SAML_SSO_MODULE_FLAG
               : configParams.optBoolean("IS_SSO_ENABLED");
            supportedForModId = isSSoEnabled ? getModuleId("SAML_SSO") : getModuleId("PASSWORD_SYNC");
         } else if (configId != -1L) {
            supportedForModId = getSelModIdByPriority(Long.valueOf(getAppConfigParams(configId, "MODULES")));
         } else if (appId != -1L) {
            supportedForModId = getSelModIdByPriority((Long)getAppProperty(appId, "SUPPORTED_MODULES_BIT"));
         } else if (configParams.getBoolean("IS_CUSTOM_APP")) {
            supportedForModId = getSelModIdByPriority(supportedForModId);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting supported module id :: " + var6.getMessage(), (Throwable)var6);
      }

      return supportedForModId;
   }

   public static Long getAppId(String appName) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFApplications", "APP_NAME"), appName, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplications", c);
         Row r = dataObject.getFirstRow("IDMFApplications");
         return Long.valueOf(r.get("APP_ID").toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
         return null;
      }
   }

   public static String getAppName(Long appId) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplications", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("IDMFApplications");
            return r.get("APP_NAME").toString();
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return null;
   }

   public static Long getAppIdFromAppConfigId(Long appConfigId) {
      Long appId = null;

      try {
         Row appConfigRow = (Row)DBUtil.getRowFromTable("IDMFAppConfig", "APP_CONFIG_ID", appConfigId);
         appId = (Long)appConfigRow.get("APP_ID");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while getting App Id from App Config Id :: " + var3.getMessage(), (Throwable)var3);
      }

      return appId;
   }

   public static Object getAppDetails(Long appId, String columnName) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplications", attribMatchCrit);
         if (dataObj != null && !dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFApplications");
            return row.get(columnName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var5);
      }

      return null;
   }

   public static Object getAppProperty(Long appId, String propName) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplicationProps", attribMatchCrit);
         if (dataObj != null && !dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFApplicationProps");
            return row.get(propName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var5);
      }

      return null;
   }

   public static Object getAppConfigProperty(Long appConfigId, String propName) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfig", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("IDMFAppConfig");
            return r.get(propName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var5);
      }

      return null;
   }

   public static String getAppConfigParams(Long app_config_id, String paramName) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), app_config_id, 0);
         c = c.and(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), paramName, 0);
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigParams", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("IDMFAppConfigParams");
            return (String)r.get("PARAM_VALUE");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return null;
   }

   public static String getAuthMode(Long appId) {
      String authModeFieldValue = "FormVerification";

      try {
         String authClassLoc = (String)getPasswordSyncProperty(appId, "AUTHENTICATION_CLASS");
         Class<?> authClass = Class.forName(authClassLoc);
         Object authClassObj = authClass.newInstance();
         Field authModeField = authClassObj.getClass().getDeclaredField("authMode");
         authModeFieldValue = (String)authModeField.get(authClassObj.getClass());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "MappedApplications::getAuthMode No authMode found for this appId - " + var6.getMessage(), appId);
      }

      return authModeFieldValue;
   }

   public static Long getCustomAppId(String tableName, String columnName) {
      try {
         Long id = 0L;
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria appPropsCriteria = new Criteria(Column.getColumn("IDMFApplicationProps", "IS_CUSTOM_APP"), true, 0);
         DataObject dataObject = persistence.get("IDMFApplicationProps", appPropsCriteria);
         if (dataObject.containsTable("IDMFApplicationProps")) {
            SelectQuery query = QueryConstructor.get(tableName, (Criteria)null);
            query.addSortColumn(new SortColumn(Column.getColumn(tableName, columnName), false));
            dataObject = persistence.get(query);
            if (dataObject.containsTable(tableName)) {
               Row row = dataObject.getFirstRow(tableName);
               id = (Long)row.get(columnName);
            }
         } else {
            id = 10000L;
         }

         while (!isIDExists(id, tableName, columnName)) {
            id = id + 1L;
         }

         return id;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting custom application id :: " + var8.getMessage(), (Throwable)var8);
         return null;
      }
   }

   public static boolean isSAPApiExists() {
      try {
         Class.forName("com.sap.conn.jco.JCoException");
         return true;
      } catch (ClassNotFoundException var1) {
         LOGGER.log(Level.SEVERE, "Exception :: ERROR IN LOADING SAP API FILES");
         return false;
      }
   }

   public static synchronized String getUniqueCustomAppName() {
      return "custom_saml_" + ProductUniqueSeqGenerator.generateUniqueIdentifier();
   }

   public static boolean isIDExists(Long id, String tableName, String columnName) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, columnName), id, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
         if (dO.isEmpty()) {
            return true;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return false;
   }

   public static JSONObject getConfigProps(Long appConfigId) {
      JSONObject configProps = new JSONObject();

      try {
         Criteria configParamsCriteria = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject configParamsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigParams", configParamsCriteria);
         if (configParamsDO.containsTable("IDMFAppConfigParams")) {
            Iterator configParamsItr = configParamsDO.getRows("IDMFAppConfigParams");

            while (configParamsItr.hasNext()) {
               Row configParamsRow = (Row)configParamsItr.next();
               configProps.put((String)configParamsRow.get("PARAM_NAME"), configParamsRow.get("PARAM_VALUE"));
            }
         }

         String appName = getAppName(getAppIdFromAppConfigId(appConfigId));
         Long enabledModules = configProps.getLong("MODULES");
         JSONObject modules = getModulesBit();
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            Boolean isModuleEnabled = (modules.getLong(key) & enabledModules) == modules.getLong(key);
            IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
            idmAppModuleInterface.getModuleAppConfigProps(appConfigId, appName, configProps, isModuleEnabled, false);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting app configuration properties :: " + var11.getMessage(), (Throwable)var11);
      }

      return configProps;
   }

   public static Boolean addOrUpdateCustomAppData(JSONObject customAppDetails, Boolean updateCustomApp) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject iamAppDO = persistence.get("IDMFApplications", (Criteria)null);
         if (iamAppDO.containsTable("IDMFApplications")) {
            Long appId = null;
            if (updateCustomApp) {
               appId = Long.parseLong(customAppDetails.optString("APP_ID", null));
            } else {
               SortColumn sortCol = new SortColumn("IDMFApplications", "APP_ID", false);
               iamAppDO.sortRows("IDMFApplications", new SortColumn[]{sortCol});
               Row appRow = iamAppDO.getFirstRow("IDMFApplications");
               Long priorityID = Long.parseLong(String.valueOf(appRow.get("PRIORITY"))) + 1L;
               DataObject applicationDO = persistence.constructDataObject();
               Row newAppRow = new Row("IDMFApplications");
               newAppRow.set("APP_NAME", getUniqueCustomAppName());
               newAppRow.set("DISPLAY_NAME", "idm.iamapps.config.custom_app");
               newAppRow.set("PRIORITY", priorityID);
               applicationDO.addRow(newAppRow);
               persistence.update(applicationDO);
               appId = (Long)newAppRow.get("APP_ID");
               customAppDetails.put("APP_ID", appId);
               DataObject applicationPropDO = persistence.constructDataObject();
               Row newAppPropRow = new Row("IDMFApplicationProps");
               newAppPropRow.set("APP_ID", appId);
               newAppPropRow.set("IS_CUSTOM_APP", true);
               newAppPropRow.set("SUPPORTED_MODULES_BIT", 9L);
               newAppPropRow.set("DEF_APP_ATTRIB_LIST", "{'1':'username'}");
               applicationPropDO.addRow(newAppPropRow);
               persistence.update(applicationPropDO);
            }

            return true;
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Error occurred while adding/updating custom application data :: " + var12.getMessage(), (Throwable)var12);
      }

      return false;
   }

   public static boolean isApplicationNameExists(String applicationName, Long currentConfigId) throws DataAccessException {
      boolean result = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFAppConfig", "APPLICATION_NAME"), applicationName, 0, Boolean.FALSE);
         if (currentConfigId != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), currentConfigId, 1));
         }

         result = !CommonUtil.getPersistenceLite().get("IDMFAppConfig", criteria).isEmpty();
      } finally {
         LOGGER.log(Level.SEVERE, "IDM Application Name check for {0}. Exists - {1}", new Object[]{applicationName, result});
      }

      return result;
   }

   public static Long addOrUpdateConfigDetails(JSONObject configProps, JSONObject configParams, boolean updateConfig) throws Exception {
      Long configId = -1L;

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Row configRow;
         DataObject configDO;
         if (updateConfig) {
            configId = configProps.getLong("APP_CONFIG_ID");
            Criteria configCrit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configId, 0, false);
            configDO = persistence.get("IDMFAppConfig", configCrit);
            configRow = configDO.getFirstRow("IDMFAppConfig");
         } else {
            configDO = persistence.constructDataObject();
            configRow = new Row("IDMFAppConfig");
            configRow.set("CREATION_TIME", System.currentTimeMillis());
         }

         configRow.set("APP_ID", configProps.getLong("APP_ID"));
         if (configProps.has("APPLICATION_NAME")) {
            configRow.set("APPLICATION_NAME", configProps.optString("APPLICATION_NAME", null));
         }

         if (configParams.has("MODULES")) {
            configRow.set("MODULES", configParams.getLong("MODULES"));
         }

         if (configProps.has("DESCRIPTION")) {
            configRow.set("DESCRIPTION", configProps.optString("DESCRIPTION", null));
         }

         if (!configProps.optString("SP_BIG_ICON").isEmpty() && isValidImageURI(configProps.optString("SP_BIG_ICON", null), 250, 125, 40)) {
            configRow.set("SP_BIG_ICON", configProps.optString("SP_BIG_ICON", null));
         }

         if (!configProps.optString("SP_SMALL_ICON").isEmpty() && isValidImageURI(configProps.optString("SP_SMALL_ICON", null), 250, 50, 50)) {
            configRow.set("SP_SMALL_ICON", configProps.optString("SP_SMALL_ICON", null));
         }

         configRow.set("IS_ENABLED", true);
         configRow.set("MODIFIED_TIME", System.currentTimeMillis());

         try {
            if (updateConfig) {
               configDO.updateRow(configRow);
               persistence.update(configDO);
               Criteria configCrit = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), configId, 0, false);
               configCrit = configCrit.and(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), JSONUtil.getJSONKeys(configParams), 8);
               persistence.delete(configCrit);
            } else {
               configDO.addRow(configRow);
               persistence.add(configDO);
               configId = (Long)configRow.get("APP_CONFIG_ID");
               configParams.put("APP_CONFIG_ID", configId);
            }
         } catch (DataAccessException var19) {
            throw new Exception(var19.getMessage());
         }

         DataObject configParamsDO = new WritableDataObject();
         Long enabledModules = configParams.getLong("MODULES");
         JSONObject modules = getModulesBit();
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
               idmAppModuleInterface.postAdd(configParams, updateConfig, configId);
            }
         }

         Iterator<String> itrModule = modules.keys();

         while (itrModule.hasNext()) {
            String key = itrModule.next();
            if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
               idmAppModuleInterface.removeModuleConfigParams(configParams);

               for (String param : idmAppModuleInterface.getModuleConfigParams()) {
                  if (configParams.has(param)) {
                     configRow = new Row("IDMFAppConfigParams");
                     configRow.set("APP_CONFIG_ID", configId);
                     configRow.set("PARAM_NAME", param);
                     configRow.set("PARAM_VALUE", String.valueOf(configParams.get(param)));
                     configRow.set("SUPPORTED_FOR", configParams.optLong(param + "_FIELD_FOR", modules.getLong(key)));
                     configParamsDO.addRow(configRow);
                  }
               }
            }
         }

         for (String paramx : IDMConstants.APP_CONFIG_PARAMS) {
            if (configParams.has(paramx)) {
               configRow = new Row("IDMFAppConfigParams");
               configRow.set("APP_CONFIG_ID", configId);
               configRow.set("PARAM_NAME", paramx);
               configRow.set("PARAM_VALUE", String.valueOf(configParams.get(paramx)));
               configRow.set("SUPPORTED_FOR", configParams.optLong(paramx + "_FIELD_FOR", ALL_MODULE_FLAG));
               configParamsDO.addRow(configRow);
            }
         }

         persistence.add(configParamsDO);
         if (!updateConfig) {
            IDMAttributeHandler.setReqDirectoryAttributeMapping(configProps.getLong("APP_ID"), configId);
         }

         Iterator<String> itrModules = modules.keys();

         while (itrModules.hasNext()) {
            String key = itrModules.next();
            if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
               idmAppModuleInterface.handleAdvConfiguration(configProps.getLong("APP_ID"), configId);
            }
         }

         return configId;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Error occurred while adding/updating configuration details :: " + var20.getMessage(), (Throwable)var20);
         if (var20.getMessage().contains("50x50")) {
            throw new Exception(I18N.getInstance().getBundle().getString("idm.iamapps.custom.common.small_icon") + ": " + var20.getMessage());
         } else if (var20.getMessage().contains("125x40")) {
            throw new Exception(I18N.getInstance().getBundle().getString("idm.iamapps.custom.common.large_icon") + ": " + var20.getMessage());
         } else {
            throw new Exception(var20.getMessage());
         }
      }
   }

   public static boolean isValidImageURI(String base64EncodedDataURI, int imageSize, int maxWidth, int maxHeight) throws Exception {
      try {
         byte[] fileContent = getDecodedBytesFromEncodedBinaryURLString(base64EncodedDataURI);
         String contentType = URLConnection.guessContentTypeFromStream(new ByteArrayInputStream(fileContent));
         if (contentType == null || !contentType.toLowerCase().startsWith("image")) {
            throw new Exception(I18N.getInstance().getBundle().getString("idmf.applications.meta_data.status_msg.invalid_file"));
         } else if (fileContent.length / 1024.0 > imageSize) {
            throw new Exception(MessageFormat.format(I18N.getInstance().getBundle().getString("idmf.common.file_upload.attach_size_exceed"), imageSize, "KB"));
         } else {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(fileContent));
            if (image.getHeight() <= maxHeight && image.getWidth() <= maxWidth) {
               return true;
            } else {
               throw new Exception(
                  MessageFormat.format(I18N.getInstance().getBundle().getString("idmf.common.file_upload.dimensions_exceeded"), maxWidth, maxHeight)
               );
            }
         }
      } catch (Exception var7) {
         throw var7;
      }
   }

   public static byte[] getDecodedBytesFromEncodedBinaryURLString(String binaryString) {
      String encodingPrefix = "base64,";
      int contentStartIndex = binaryString.indexOf(encodingPrefix) + encodingPrefix.length();
      return Base64.decodeBase64(binaryString.substring(contentStartIndex));
   }

   public static void resetConfiguredAppsAttr(Long appId, Long enabledModules, JSONObject attributes) {
      try {
         Boolean isPasswordSyncNotEnabled = (enabledModules & PWD_SYNC_MODULE_FLAG) != PWD_SYNC_MODULE_FLAG;
         Boolean isSSONotEnabled = (enabledModules & SAML_SSO_MODULE_FLAG) != SAML_SSO_MODULE_FLAG;
         Object formFieldsData = getAppProperty(appId, "FORM_FIELDS");
         JSONObject formFields = formFieldsData != null ? new JSONObject((String)formFieldsData) : new JSONObject();
         int totalFields = formFields.length();

         for (int i = 1; i <= totalFields; i++) {
            JSONObject fieldData = formFields.getJSONObject(Integer.toString(i));
            Long fieldFor = fieldData.optLong("FIELD_FOR", 0L);
            Boolean isPwdSyncProp = isPasswordSyncNotEnabled && fieldFor == Long.valueOf("2");
            Boolean isSSOProp = isSSONotEnabled && fieldFor == Long.valueOf("1");
            if (isPwdSyncProp || isSSOProp) {
               attributes.put(fieldData.optString("FIELD_NAME", null), "");
            }
         }

         if (isSSONotEnabled) {
            String[] idpProps = SSOSAMLConstants.SAML_IDP_DETAILS_PROPS;

            for (String idpProp : idpProps) {
               attributes.put(idpProp, "");
            }
         }

         if (attributes.has("IS_AUTO_LINKING_ENABLED")) {
            attributes.put("IS_AUTO_LINKING_ENABLED", attributes.getBoolean("IS_AUTO_LINKING_ENABLED"));
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while resetting configured application attributes :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   private static Long getFileIdForIAMAppXML() {
      Long fileId = null;

      try {
         Criteria xmlFileCriteria = new Criteria(Column.getColumn("ConfFile", "URL"), "conf/idmf/idmapps/IDMApplications.xml", 11);
         DataObject dataObject = DataAccess.get("ConfFile", xmlFileCriteria);
         if (!dataObject.containsTable("ConfFile")) {
            dataObject = DataAccess.get("ConfFile", xmlFileCriteria);
         }

         Row xmlFileRow = dataObject.getFirstRow("ConfFile");
         fileId = (Long)xmlFileRow.get("FILEID");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting field id for IAM application XML :: " + var4.getMessage(), (Throwable)var4);
      }

      return fileId;
   }

   public static void setAppConfigParam(Long appConfigId, String paramName, String paramValue, Long supportedFor) {
      try {
         Row row = null;
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), paramName, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigParams", crit);
         if (!dO.isEmpty()) {
            row = dO.getFirstRow("IDMFAppConfigParams");
            row.set("PARAM_VALUE", paramValue);
            dO.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dO);
         } else {
            row = new Row("IDMFAppConfigParams");
            row.set("APP_CONFIG_ID", appConfigId);
            row.set("PARAM_NAME", paramName);
            row.set("PARAM_VALUE", paramValue);
            row.set("SUPPORTED_FOR", supportedFor);
            dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            dO.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dO);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
      }
   }

   public static String getProviderNameFromSAMLIssuer(String[] samlIssuerPartitions) {
      try {
         Criteria providerMatchCrit = new Criteria(Column.getColumn("IDMFApplications", "APP_NAME"), samlIssuerPartitions, 8);
         DataObject iamApplnsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplications", providerMatchCrit);
         if (!iamApplnsDO.isEmpty()) {
            Row appMatchedRow = iamApplnsDO.getFirstRow("IDMFApplications");
            return (String)appMatchedRow.get("APP_NAME");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var4);
      }

      return null;
   }

   public static Boolean isAppEnabledForModule(Long configId, Long moduleFlag) {
      try {
         Criteria paramsCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configId, 0);
         paramsCriteria = paramsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0));
         paramsCriteria = paramsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("IDMFAppConfig");
         tableList.add("IDMFAppConfigParams");
         DataObject paramsDO = CommonUtil.getPersistence(new boolean[0]).get(tableList, paramsCriteria);
         if (paramsDO.containsTable("IDMFAppConfigParams")) {
            Iterator<Row> paramsRowIterator = paramsDO.getRows("IDMFAppConfigParams");

            while (paramsRowIterator.hasNext()) {
               Long suppModuleBit = Long.parseLong((String)paramsRowIterator.next().get("PARAM_VALUE"));
               if ((suppModuleBit & moduleFlag) == moduleFlag) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking module is enabled or not for an application :: " + var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static JSONArray getDirectoryTypes() {
      JSONArray dirList = new JSONArray();

      try {
         DataObject dirTypesDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryTypes", (Criteria)null);
         if (dirTypesDO.containsTable("IDMFDirectoryTypes")) {
            Iterator<Row> dirTypesRowIterator = dirTypesDO.getRows("IDMFDirectoryTypes");

            while (dirTypesRowIterator.hasNext()) {
               Row dirTypeRow = dirTypesRowIterator.next();
               JSONObject directory = new JSONObject();
               directory.put("DIRECTORY_TYPE_ID", dirTypeRow.get("DIRECTORY_TYPE_ID"));
               directory.put("TYPE_DISPLAY_NAME", dirTypeRow.get("TYPE_DISPLAY_NAME").toString());
               IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
               directory.put("IS_DIRECTORY_CONFIGURED", idmApplicationsImpl.isDirectoriesConfigured((Long)dirTypeRow.get("DIRECTORY_TYPE_ID")));
               directory.put("CREATION_PATH", dirTypeRow.get("CREATION_PATH"));
               directory.put("TAG_NAME", dirTypeRow.get("TAG_NAME").toString());
               dirList.put(directory);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting directory types :: " + var6.getMessage(), (Throwable)var6);
      }

      return dirList;
   }

   public static List<Long> getAppConfigIds(String appName) {
      List<Long> appConfigIdList = new ArrayList<>();

      try {
         Long appId = getAppId(appName);
         if (appId != null) {
            Criteria c = new Criteria(Column.getColumn("IDMFAppConfig", "APP_ID"), appId, 0);
            DataObject configuredAppsDo = CommonUtil.getPersistenceLite().get("IDMFAppConfig", c);
            if (!configuredAppsDo.isEmpty()) {
               Iterator<Row> configuredApps = configuredAppsDo.getRows("IDMFAppConfig");

               while (configuredApps.hasNext()) {
                  Row configRow = configuredApps.next();
                  appConfigIdList.add((Long)configRow.get("APP_CONFIG_ID"));
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getAppConfigIds:: ", (Throwable)var7);
      }

      return appConfigIdList;
   }

   public static JSONObject getAppProps(long appId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFApplicationProps", new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), appId, 0));
         if (dataObject.containsTable("IDMFApplicationProps")) {
            return JSONUtil.getTableFirstRowAsJSON(dataObject, "IDMFApplicationProps");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occured ::", (Throwable)var3);
      }

      return null;
   }

   public static void assignEntitiesToApp(long configID, String entitySelected, JSONObject requestData, JSONArray errorsArray) throws Exception {
      entitySelected = entitySelected.toUpperCase();

      try {
         if (isAppDisabled(configID)) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idmf.common.user.unauthorized"));
            return;
         }

         Long enabledModules = Long.parseLong(getAppConfigParams(configID, "MODULES"));
         JSONObject modules = getModulesBit();
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
               idmAppModuleInterface.handleEntityAssignment(configID, entitySelected, requestData, errorsArray);
            }
         }

         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         if (!EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entitySelected)) {
            LOGGER.log(Level.SEVERE, "Unknown entity type :: {0}", entitySelected);
            throw new Exception("Unknown entity type");
         }

         IDMAppEntityInterface applicationEntityInst = idmApplicationsImpl.getInstanceForEntity(entitySelected);
         applicationEntityInst.assignEntityDetails(configID, requestData);
      } catch (Exception var10) {
         if (var10.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idmf.common.user.unauthorized"));
         }

         LOGGER.log(Level.SEVERE, "Error occurred while assigning apps to users :: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static void unassignEntitiesToApp(long configID, String entitySelected, JSONObject requestData, JSONArray errorsArray) {
      entitySelected = entitySelected.toUpperCase();

      try {
         if (isAppDisabled(configID)) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idmf.common.user.unauthorized"));
            return;
         }

         Long enabledModules = Long.parseLong(getAppConfigParams(configID, "MODULES"));
         JSONObject modules = getModulesBit();
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = getIDMAppModueImpl(key);
               idmAppModuleInterface.handleEntityUnAssignment(configID, entitySelected, requestData, errorsArray);
            }
         }

         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         if (!EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entitySelected)) {
            LOGGER.log(Level.SEVERE, "Unknown entity type :: {0}", entitySelected);
            throw new Exception("Unknown entity type");
         }

         IDMAppEntityInterface applicationEntityInst = idmApplicationsImpl.getInstanceForEntity(entitySelected);
         applicationEntityInst.unassignEntityDetails(configID, requestData);
      } catch (Exception var10) {
         if (var10.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idmf.common.user.unauthorized"));
         }

         LOGGER.log(Level.SEVERE, "Error occurred while unassigning apps to users :: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static String getDirectoryTagName(Long directoryTypeId) {
      try {
         DataObject directoryDataObject = DBUtil.getDataObject("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", directoryTypeId);
         if (!directoryDataObject.isEmpty()) {
            Row directoryRow = directoryDataObject.getFirstRow("IDMFDirectoryTypes");
            return (String)directoryRow.get("TAG_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return null;
   }

   public static Long getDirectoryTypeID(String directoryTagName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"), directoryTagName, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryTypes", criteria);
         if (!dataObject.isEmpty()) {
            Row directoryRow = dataObject.getFirstRow("IDMFDirectoryTypes");
            return (Long)directoryRow.get("DIRECTORY_TYPE_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " Exception :: ", (Throwable)var4);
      }

      return null;
   }

   public static String getCustomAppAttributeName(String columnName, String appConfigId) {
      try {
         Criteria appConfigCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), Long.parseLong(appConfigId), 0);
         DataObject appConfigDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfig", appConfigCriteria);
         if (appConfigDO.containsTable("IDMFAppConfig")) {
            JSONObject formFields = new JSONObject(getAppProperty((Long)appConfigDO.getFirstRow("IDMFAppConfig").get("APP_ID"), "FORM_FIELDS").toString());
            Iterator<String> rows = formFields.keys();

            while (rows.hasNext()) {
               String key = rows.next();
               JSONObject fieldObj = formFields.getJSONObject(key);
               if (fieldObj.has("FIELD_NAME") && fieldObj.optString("FIELD_NAME", null).equals(columnName)) {
                  return fieldObj.optString("FIELD_DISPLAY_NAME", null);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while getting getCustomAppAttributeName: " + var8.getMessage(), (Throwable)var8);
      }

      return null;
   }

   public static String parseAppModules(String moduleBit) {
      try {
         StringBuilder modules = new StringBuilder();
         JSONArray moduleList = getModulesList();
         Long enabledModules = Long.parseLong(moduleBit);
         ADSResourceBundle rb = I18N.getInstance().getBundle();

         for (int i = 0; i < moduleList.length(); i++) {
            JSONObject moduleProps = moduleList.getJSONObject(i);
            if ((enabledModules & moduleProps.getLong("MODULE_BIT")) == moduleProps.getLong("MODULE_BIT")) {
               if (modules.length() > 0) {
                  modules.append(",");
               }

               modules.append(rb.getString(moduleProps.optString("MODULE_DISPLAY_NAME", null)));
            }
         }

         return modules.toString();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error while getting parseAppModules: " + var7.getMessage(), (Throwable)var7);
         return null;
      }
   }

   public static boolean isAppDisabled(Long appConfigId) {
      return appConfigId != -1L ? !(Boolean)getAppConfigProperty(appConfigId, "IS_ENABLED") : false;
   }

   public static boolean isTechnicianAuthorizedForApp(Long configId, JSONObject request) {
      IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
      return idmApplicationsImpl.isTechnicianAuthorizedForApp(configId, request);
   }

   public static void validateCommonFormFields(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      if (!configParams.optBoolean("IS_CUSTOM_APP")) {
         JSONArray moduleFields = getModuleFields(configParams.optLong("APP_ID"), ALL_MODULE_FLAG);

         for (int index = 0; index < moduleFields.length(); index++) {
            JSONObject fieldData = moduleFields.getJSONObject(index);
            String fieldName = fieldData.optString("FIELD_NAME");
            if (fieldData.optBoolean("IS_MANDATORY", true) && isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         }
      } else if (isMandatoryFieldEmpty(configParams, "APPLICATION_NAME", isUpdateConfig)
         || !configParams.optBoolean("IS_BOOKMARK_ENABLED", false) && isMandatoryFieldEmpty(configParams, "DOMAIN_NAME", isUpdateConfig)) {
         throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
      }
   }

   public static JSONArray getModuleFields(Long appId, Long moduleBitValue) {
      JSONObject formFields = new JSONObject((String)getAppProperty(appId, "FORM_FIELDS"));
      JSONObject formDetails = getFormFieldList(formFields, getAppName(appId), getSuppportedModData(moduleBitValue, getModulesList()));
      return formDetails.has(moduleBitValue.toString()) ? formDetails.optJSONObject(moduleBitValue.toString()).optJSONArray("FORM_FIELDS") : new JSONArray();
   }

   public static boolean isMandatoryFieldEmpty(JSONObject configParams, String fieldName, boolean isUpdateConfig) throws Exception {
      return (isUpdateConfig && configParams.has(fieldName) || !isUpdateConfig) && StrUtil.isEmpty(configParams.optString(fieldName));
   }

   public static enum EntityMapping {
      USER("HAS_USER"),
      GROUP("HAS_GROUP"),
      POLICY("HAS_POLICY");

      private String modelBooleanAttribute;

      private EntityMapping(String modelBooleanAttribute) {
         this.modelBooleanAttribute = modelBooleanAttribute;
      }

      public String getDefaultBooleanAttribute() {
         return this.modelBooleanAttribute;
      }
   }

   public static enum IAM_APP_MODULES {
      SAML(IDMAppHandler.SAML_SSO_MODULE_FLAG, "SAML_SSO"),
      PASSWORD_SYNC(IDMAppHandler.PWD_SYNC_MODULE_FLAG, "PASSWORD_SYNC"),
      SCIM(IDMAppHandler.SCIM_MODULE_FLAG, "SCIM"),
      OAUTH(IDMAppHandler.OAUTH_SSO_MODULE_FLAG, "OAUTH_SSO"),
      BOOKMARK(IDMAppHandler.BOOKMARK_MODULE_FLAG, "BOOKMARK");

      private Long moduleBit;
      private String moduleName;

      private IAM_APP_MODULES(Long moduleBit, String moduleName) {
         this.moduleBit = moduleBit;
         this.moduleName = moduleName;
      }

      public Long getModuleBit() {
         return this.moduleBit;
      }

      public String getModuleName() {
         return this.moduleName;
      }
   }
}
