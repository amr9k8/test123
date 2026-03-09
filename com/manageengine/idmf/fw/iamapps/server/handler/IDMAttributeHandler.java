package com.manageengine.idmf.fw.iamapps.server.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppAttributeInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAttributeHandler extends IDMConstants {
   private static final Logger LOGGER = Logger.getLogger(IDMAttributeHandler.class.getName());

   public static void setDirMappingAttribute(Long configId, Long dirTypeId, JSONArray selAttributes, Long moduleId) {
      try {
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < selAttributes.length(); i++) {
            JSONObject selAttrData = selAttributes.getJSONObject(i);
            Row attributeRow = new Row("IDMFDirectoryAttributeMapping");
            attributeRow.set("APP_CONFIG_ID", configId);
            attributeRow.set("DIRECTORY_TYPE_ID", dirTypeId);
            attributeRow.set("ATTRIBUTE_ID", getAttributeID(dirTypeId, selAttrData.optString("ATTRIBUTE_NAME", null)));
            attributeRow.set("MODULE_ID", moduleId);
            attributeRow.set("PRIORITY", selAttrData.optLong("PRIORITY", 1L));
            dataobject.addRow(attributeRow);
         }

         CommonUtil.getPersistence(new boolean[0]).add(dataobject);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while setting default source attribute details :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void setReqDirectoryAttributeMapping(Long appId, Long configId) {
      try {
         Long moduleId = IDMAppHandler.getSupportedForModId(appId, configId, new JSONObject());
         String moduleName = IDMAppHandler.getModuleName(moduleId);
         IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(moduleName);
         JSONArray dirMappingDetails = new JSONArray(idmAppModuleInterface.getDefaultAttribForModule(appId, "DEFAULT_DIR_ATTRIB_MAPPING"));
         if (dirMappingDetails.length() > 0) {
            DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            JSONArray directoryTypes = IDMAppHandler.getDirectoryTypes();

            for (int i = 0; i < directoryTypes.length(); i++) {
               JSONObject dirType = directoryTypes.getJSONObject(i);
               JSONObject accLinkingObj = new JSONObject();
               fillDefaultAccMappingData(appId, accLinkingObj, moduleId);
               Row accLinkingRow = new Row("IDMFAppConfigAccLinkSettings");
               accLinkingRow.set("APP_CONFIG_ID", configId);
               accLinkingRow.set("DIRECTORY_TYPE_ID", dirType.getLong("DIRECTORY_TYPE_ID"));
               accLinkingRow.set("MODULE_ID", moduleId);
               accLinkingRow.set("TARGET_ATTRIBUTE_NAME", accLinkingObj.get("TARGET_ATTRIBUTE_NAME"));
               accLinkingRow.set("INCLUDE_DOMAIN_NAME", accLinkingObj.get("INCLUDE_DOMAIN_NAME"));
               accLinkingRow.set("IS_AUTO_LINKING_ENABLED", accLinkingObj.get("IS_AUTO_LINKING_ENABLED"));
               dataobject.addRow(accLinkingRow);

               for (int j = 0; j < dirMappingDetails.length(); j++) {
                  JSONObject attributeDetails = dirMappingDetails.getJSONObject(j);
                  if (attributeDetails.optString("DIRECTORY_TAG_NAME", null).equals(dirType.optString("TAG_NAME", null))) {
                     Row attributeRow = new Row("IDMFDirectoryAttributeMapping");
                     attributeRow.set("APP_CONFIG_ID", configId);
                     attributeRow.set("DIRECTORY_TYPE_ID", dirType.getLong("DIRECTORY_TYPE_ID"));
                     attributeRow.set("ATTRIBUTE_ID", getAttributeID(dirType.getLong("DIRECTORY_TYPE_ID"), attributeDetails.optString("ATTRIBUTE_NAME", null)));
                     attributeRow.set("MODULE_ID", moduleId);
                     attributeRow.set("PRIORITY", attributeDetails.optLong("PRIORITY", 1L));
                     dataobject.addRow(attributeRow);
                  }
               }
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataobject);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while setting default source attribute details :: " + var15.getMessage(), (Throwable)var15);
      }
   }

   public static void setOAuthClaimAttribute(Long configId, Long dirId, JSONArray selAttributes) {
      try {
         for (int i = 0; i < selAttributes.length(); i++) {
            JSONObject selAttrData = selAttributes.getJSONObject(i);
            Row r = new Row("IDMFOAuthClaimAttributeMapping");
            r.set("APP_CONFIG_ID", configId);
            r.set("DIRECTORY_TYPE_ID", dirId);
            r.set("CLAIM_ID", IDMOAuthHandler.getClaimID(dirId, selAttrData.optString("CLAIM_NAME", null)));
            r.set("ATTRIBUTE_ID", getAttributeID(dirId, selAttrData.optString("ATTRIBUTE_NAME", null)));
            DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            dataobject.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).add(dataobject);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while setting default source attribute details :: {0} ", (Throwable)var7);
      }
   }

   public static void setAccMappingData(JSONObject accMappingProps) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria accLinkingCriteria = new Criteria(
            Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), accMappingProps.getLong("APP_CONFIG_ID"), 0
         );
         accLinkingCriteria = accLinkingCriteria.and(
            new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "DIRECTORY_TYPE_ID"), accMappingProps.getLong("DIRECTORY_TYPE_ID"), 0)
         );
         DataObject accLinkingDO = persistence.get("IDMFAppConfigAccLinkSettings", accLinkingCriteria);
         if (accLinkingDO.containsTable("IDMFAppConfigAccLinkSettings")) {
            Row accLinkingRow = accLinkingDO.getFirstRow("IDMFAppConfigAccLinkSettings");
            Iterator attributes = accMappingProps.keys();

            while (attributes.hasNext()) {
               String columnName = (String)attributes.next();
               accLinkingRow.set(columnName, accMappingProps.get(columnName));
            }

            accLinkingDO.updateRow(accLinkingRow);
            persistence.update(accLinkingDO);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while setting account mapping details :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static JSONArray getMappedAttributeForDir(Long appConfigId, Long dirTypeId, Long moduleId, Long appId) {
      JSONArray selAttribList = new JSONArray();

      try {
         selAttribList = appConfigId != null && appConfigId != -1L
            ? getDirMappedAttrForConfig(appConfigId, appId, dirTypeId, moduleId)
            : getDefaultDirMappedAttrForApp(appId, dirTypeId, moduleId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return selAttribList;
   }

   public static JSONArray getDirMappedAttrForConfig(Long appConfigId, Long appId, Long dirTypeId, Long moduleId) {
      JSONArray selAttribList = new JSONArray();

      try {
         Criteria attrMappingCriteria = new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "MODULE_ID"), moduleId, 0));
         DataObject attrMappingDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryAttributeMapping", attrMappingCriteria);
         if (attrMappingDO.containsTable("IDMFDirectoryAttributeMapping")) {
            Iterator attrMappingItr = attrMappingDO.getRows("IDMFDirectoryAttributeMapping");

            while (attrMappingItr.hasNext()) {
               Row attrMappingRow = (Row)attrMappingItr.next();
               JSONObject attributeProps = getAttributeProps((Long)attrMappingRow.get("DIRECTORY_TYPE_ID"), (Long)attrMappingRow.get("ATTRIBUTE_ID"));
               JSONObject attribData = new JSONObject();
               attribData.put("ATTRIBUTE_NAME", attributeProps.optString("ATTRIBUTE_NAME", null));
               attribData.put("IS_CUSTOM", attributeProps.getBoolean("IS_CUSTOM"));
               attribData.put("PRIORITY", attrMappingRow.get("PRIORITY"));
               selAttribList.put(attribData);
            }
         } else {
            selAttribList = getDefaultDirMappedAttrForApp(appId, dirTypeId, moduleId);
         }
      } catch (Exception var11) {
         LOGGER.log(
            Level.SEVERE, "Exception while getting directory mapped attributes for an application configuration :: " + var11.getMessage(), (Throwable)var11
         );
      }

      return selAttribList;
   }

   public static JSONArray getDefaultDirMappedAttrForApp(Long appId, Long dirTypeId, Long moduleId) {
      JSONArray selAttribList = new JSONArray();

      try {
         JSONArray defaultDirAttrProps = null;
         String moduleName = IDMAppHandler.getModuleName(moduleId);
         if (moduleName == null) {
            moduleName = "PASSWORD_SYNC";
         }

         if (!moduleName.equalsIgnoreCase("PASSWORD_SYNC")) {
            IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(moduleName);
            if (appId > 0L) {
               defaultDirAttrProps = new JSONArray(idmAppModuleInterface.getDefaultAttribForModule(appId, "DEFAULT_DIR_ATTRIB_MAPPING"));
            } else {
               String defDirAttrData = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirSrcAttributesforApp();
               defaultDirAttrProps = new JSONArray(defDirAttrData);
            }
         } else {
            defaultDirAttrProps = new JSONArray((String)IDMAppHandler.getPasswordSyncProperty(appId, "DEFAULT_DIR_ATTRIB_MAPPING"));
         }

         String directoryTagName = IDMAppHandler.getDirectoryTagName(dirTypeId);

         for (int index = 0; index < defaultDirAttrProps.length(); index++) {
            JSONObject dirAttrData = defaultDirAttrProps.getJSONObject(index);
            if (directoryTagName.equals(dirAttrData.optString("DIRECTORY_TAG_NAME", null))) {
               JSONObject attribData = new JSONObject();
               attribData.put("ATTRIBUTE_NAME", dirAttrData.optString("ATTRIBUTE_NAME", null));
               attribData.put("IS_CUSTOM", false);
               attribData.put("PRIORITY", index + 1);
               selAttribList.put(attribData);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while getting directory's default mapped attribute for an application :: " + var10.getMessage(), (Throwable)var10);
      }

      return selAttribList;
   }

   public static String getMappedAttributeforApp(Long appConfigId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigAccLinkSettings", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("IDMFAppConfigAccLinkSettings");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               return (String)row.get("TARGET_ATTRIBUTE_NAME");
            }
         }

         return null;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getAppAttribMapping ::{0} ", (Throwable)var5);
         return null;
      }
   }

   public static JSONArray getOAuthClaimAttributeForDir(Long appConfigId, Long dirId) {
      JSONArray claimAttributesList = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthClaimAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthClaimAttributeMapping", "DIRECTORY_TYPE_ID"), dirId, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthClaimAttributeMapping", crit);
         ArrayList<Long> enabledScopes = new ArrayList<>();
         if (dO.isEmpty()) {
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFOAuthScopes", new Criteria(Column.getColumn("IDMFOAuthScopes", "IS_DEFAULT"), true, 0));
            Iterator<Row> it = dataObject.getRows("IDMFOAuthScopes");

            while (it.hasNext()) {
               Row r = it.next();
               enabledScopes.add((Long)r.get("SCOPE_ID"));
            }

            SelectQuery scopeQuery = new SelectQueryImpl(Table.getTable("IDMFOAuthScopeVsClaim"));
            Join scopeJoin = new Join("IDMFOAuthScopeVsClaim", "IDMFOAuthClaims", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 1);
            scopeQuery.addJoin(scopeJoin);
            scopeQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaims", "*"));
            Criteria claimCrit = new Criteria(Column.getColumn("IDMFOAuthScopeVsClaim", "SCOPE_ID"), enabledScopes.toArray(), 8);
            claimCrit = claimCrit.and(new Criteria(Column.getColumn("IDMFOAuthClaims", "DIRECTORY_TYPE_ID"), dirId, 0));
            scopeQuery.setCriteria(claimCrit);
            DataObject scopeMappingDO = CommonUtil.getPersistence(new boolean[0]).get(scopeQuery);
            Iterator<Row> rows = scopeMappingDO.getRows("IDMFOAuthClaims");

            while (rows.hasNext()) {
               Row r = rows.next();
               boolean isEditable = (Boolean)r.get("IS_EDITABLE");
               if (isEditable) {
                  JSONObject claimData = new JSONObject();
                  claimData.put("ATTRIBUTE_NAME", getAttributeProps(dirId, (Long)r.get("ATTRIBUTE_ID")).optString("ATTRIBUTE_NAME", null));
                  claimData.put("CLAIM_NAME", r.get("CLAIM_NAME").toString());
                  claimAttributesList.put(claimData);
               }
            }
         } else {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("IDMFOAuthClaims"));
            selectQuery.setCriteria(crit);
            selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaims", "*"));
            selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaimAttributeMapping", "*"));
            selectQuery.addSelectColumn(Column.getColumn("IDMFAttributes", "*"));
            Join claimJoin = new Join("IDMFOAuthClaims", "IDMFOAuthClaimAttributeMapping", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 2);
            Join attributeJoin = new Join("IDMFOAuthClaimAttributeMapping", "IDMFAttributes", new String[]{"ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 1);
            selectQuery.addJoin(claimJoin);
            selectQuery.addJoin(attributeJoin);
            DataObject attributeMappingDo = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
            Iterator<Row> it = attributeMappingDo.getRows("IDMFOAuthClaimAttributeMapping");

            while (it.hasNext()) {
               Row attibuteMappingRow = it.next();
               Row claimRow = attributeMappingDo.getRow(
                  "IDMFOAuthClaims", new Criteria(Column.getColumn("IDMFOAuthClaims", "CLAIM_ID"), attibuteMappingRow.get("CLAIM_ID"), 0)
               );
               boolean isEditable = (Boolean)claimRow.get("IS_EDITABLE");
               if (isEditable) {
                  JSONObject claimData = new JSONObject();
                  claimData.put("CLAIM_NAME", (String)claimRow.get("CLAIM_NAME"));
                  Row attributeRow = attributeMappingDo.getRow(
                     "IDMFAttributes", new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attibuteMappingRow.get("ATTRIBUTE_ID"), 0)
                  );
                  claimData.put("ATTRIBUTE_NAME", (String)attributeRow.get("ATTRIBUTE_NAME"));
                  claimAttributesList.put(claimData);
               }
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var16);
      }

      return claimAttributesList;
   }

   public static boolean isAutoLinkingEnabledForApp(Long appConfigId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigAccLinkSettings", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("IDMFAppConfigAccLinkSettings");
            if (it.hasNext()) {
               Row row = (Row)it.next();
               return (Boolean)row.get("IS_AUTO_LINKING_ENABLED");
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while isAutoLinkingEnabledForApp check ::{0} ", (Throwable)var5);
      }

      return false;
   }

   public static JSONObject getAccountMappingData(Long configId, Long dirTypeId, Long appId, Long suppModId) {
      JSONObject eachAccMappingObj = new JSONObject();

      try {
         Criteria accLinkingCriteria = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), configId, 0);
         accLinkingCriteria = accLinkingCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         accLinkingCriteria = accLinkingCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "MODULE_ID"), suppModId, 0));
         DataObject accLinkingDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigAccLinkSettings", accLinkingCriteria);
         if (accLinkingDO.containsTable("IDMFAppConfigAccLinkSettings")) {
            Row accLinkingRow = accLinkingDO.getRow("IDMFAppConfigAccLinkSettings");
            eachAccMappingObj.put("TARGET_ATTRIBUTE_NAME", accLinkingRow.get("TARGET_ATTRIBUTE_NAME"));
            eachAccMappingObj.put("INCLUDE_DOMAIN_NAME", accLinkingRow.get("INCLUDE_DOMAIN_NAME"));
            eachAccMappingObj.put("IS_AUTO_LINKING_ENABLED", accLinkingRow.get("IS_AUTO_LINKING_ENABLED"));
         } else {
            fillDefaultAccMappingData(appId, eachAccMappingObj, suppModId);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getAppAttribMapping :: " + var8.getMessage(), (Throwable)var8);
      }

      return eachAccMappingObj;
   }

   public static Object getAccMappingProperty(Long configId, Long dirTypeId, String propName) {
      try {
         Criteria accLinkingCriteria = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), configId, 0);
         accLinkingCriteria = accLinkingCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigAccLinkSettings", accLinkingCriteria);
         if (!dataobject.isEmpty()) {
            Row accLinkingRow = dataobject.getFirstRow("IDMFAppConfigAccLinkSettings");
            return accLinkingRow.get(propName);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var6);
      }

      return null;
   }

   public static void fillDefaultAccMappingData(Long appId, JSONObject accMappingObj, Long suppModId) {
      try {
         String targetAttributeName = "username";
         Boolean includeDomainName = true;
         if (appId != null && appId > 0L) {
            String appName = IDMAppHandler.getAppName(appId);
            includeDomainName = !IDMAppHandler.getModuleName(suppModId).equalsIgnoreCase("BOOKMARK")
               ? !(Boolean)IDMAppHandler.getAppProperty(appId, "EXCLUDE_DOMAIN_NAME_BY_DEF")
               : false;
            if (appName.equalsIgnoreCase("office365") && IDMAppHandler.getModuleName(suppModId).equalsIgnoreCase("PASSWORD_SYNC")) {
               includeDomainName = true;
            }

            targetAttributeName = new JSONObject((String)IDMAppHandler.getAppProperty(appId, "DEF_APP_ATTRIB_LIST")).optString("1", null);
         }

         accMappingObj.put("TARGET_ATTRIBUTE_NAME", targetAttributeName);
         accMappingObj.put("INCLUDE_DOMAIN_NAME", includeDomainName);
         accMappingObj.put("IS_AUTO_LINKING_ENABLED", true);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getAppAttribMapping default props :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAttributeListForApplication(Long appId) {
      JSONObject appAttribList = null;

      try {
         if (appId > 0L) {
            if (IDMAppHandler.getAppDetails(appId, "APP_NAME").toString().equalsIgnoreCase("ad")) {
               appAttribList = getAttributeListForDirectory(IDMAppHandler.getDirectoryTypeID("ActiveDirectory"));
            } else {
               Criteria appPropsCriteria = new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), appId, 0);
               DataObject appPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplicationProps", appPropsCriteria);
               if (appPropsDO.containsTable("IDMFApplicationProps")) {
                  Iterator appPropsDOItr = appPropsDO.getRows("IDMFApplicationProps");

                  while (appPropsDOItr.hasNext()) {
                     Row appPropRow = (Row)appPropsDOItr.next();
                     JSONObject defAppAttr = new JSONObject((String)appPropRow.get("DEF_APP_ATTRIB_LIST"));
                     appAttribList = new JSONObject();
                     Iterator<String> keys = defAppAttr.keys();

                     while (keys.hasNext()) {
                        String attrName = defAppAttr.optString(keys.next(), null);
                        appAttribList.put(attrName, attrName);
                     }
                  }
               }
            }
         } else {
            appAttribList = new JSONObject();
            appAttribList.put("username", "username");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting attribute list for an application :: " + var9.getMessage(), (Throwable)var9);
      }

      return appAttribList;
   }

   public static String getDefaultAppAttribute(Long appId) {
      String defaultAppAttribute = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplicationProps", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("IDMFApplicationProps");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject appAttribList = new JSONObject((String)row.get("DEF_APP_ATTRIB_LIST"));
               defaultAppAttribute = appAttribList.optString("1", null);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getAppAttribList : ", (Throwable)var7);
      }

      return defaultAppAttribute;
   }

   public static JSONObject getDefaultAppAttributeList(Long appId) {
      JSONObject appAttribList = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFApplicationProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFApplicationProps", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("IDMFApplicationProps");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               appAttribList = new JSONObject((String)row.get("DEF_APP_ATTRIB_LIST"));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getAppAttribList : ", (Throwable)var6);
      }

      return appAttribList;
   }

   public static JSONObject getAttributeListForDirectory(Long dirTypeId) {
      try {
         IDMAppAttributeInterface directoryAttributeHandler = getAttributeHandlerImpl(dirTypeId);
         return directoryAttributeHandler.getAttributesList();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getAttributeListForDirectory(Long dirTypeId, String property, String value) {
      try {
         IDMAppAttributeInterface directoryAttributeHandler = getAttributeHandlerImpl(dirTypeId);
         return directoryAttributeHandler.getAttributesList(property, value);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
         return null;
      }
   }

   public static IDMAppAttributeInterface getAttributeHandlerImpl(Long dirTypeId) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID"), dirTypeId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryTypes", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("IDMFDirectoryTypes");
            String attrHandler = (String)row.get("ATTRIBUTE_HANDLER_CLASS");
            return (IDMAppAttributeInterface)Class.forName(attrHandler).newInstance();
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getDirDefaultSourceAttribute(Long dirTypeId) {
      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         JSONObject attributeProps = getAttributeProps(dirTypeId, getAttributeID(dirTypeId, idmApplicationsImpl.getDefaultDirSrcAttributeName(dirTypeId)));
         JSONObject attribData = new JSONObject();
         attribData.put("ATTRIBUTE_NAME", attributeProps.optString("ATTRIBUTE_NAME", null));
         attribData.put("DISPLAY_NAME", I18N.getInstance().getBundle().getString(attributeProps.optString("DISPLAY_NAME", null)));
         attribData.put("IS_CUSTOM", attributeProps.getBoolean("IS_CUSTOM"));
         return attribData;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting directory's default source attribute :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static JSONObject getAttributeProps(Long dirTypeId, Long attrId) {
      try {
         IDMAppAttributeInterface directoryAttributeHandler = getAttributeHandlerImpl(dirTypeId);
         return directoryAttributeHandler.getAttributeProps(attrId);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return null;
      }
   }

   public static Long getAttributeID(Long dirTypeId, String attrName) {
      try {
         IDMAppAttributeInterface directoryAttributeHandler = getAttributeHandlerImpl(dirTypeId);
         return directoryAttributeHandler.getAttributeId(attrName);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return null;
      }
   }

   public static Long getDirectoryTypeID(String dirName) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"), dirName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectoryTypes", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("IDMFDirectoryTypes");
            return (Long)row.get("DIRECTORY_TYPE_ID");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }

      return null;
   }

   public static void flushMappedDirAttribDetails(Long appConfigId, Long dirTypeId) {
      Criteria c = null;

      try {
         c = new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0);
         c = c.and(new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }
   }

   public static void flushMappedClaimAttribDetails(Long dirId, JSONArray selectAttrList, Long appConfigId) {
      try {
         ArrayList<String> claimNames = new ArrayList<>();

         for (int i = 0; i < selectAttrList.length(); i++) {
            JSONObject selAttrData = selectAttrList.getJSONObject(i);
            claimNames.add(selAttrData.optString("CLAIM_NAME", null));
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("IDMFOAuthClaimAttributeMapping");
         Criteria attrMappingCriteria = new Criteria(Column.getColumn("IDMFOAuthClaims", "CLAIM_NAME"), claimNames.toArray(), 8);
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFOAuthClaimAttributeMapping", "DIRECTORY_TYPE_ID"), dirId, 0));
         attrMappingCriteria = attrMappingCriteria.and(new Criteria(Column.getColumn("IDMFOAuthClaimAttributeMapping", "APP_CONFIG_ID"), appConfigId, 0));
         Join claimJoin = new Join("IDMFOAuthClaimAttributeMapping", "IDMFOAuthClaims", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 2);
         deleteQuery.addJoin(claimJoin);
         deleteQuery.setCriteria(attrMappingCriteria);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while flushing mappped claim attributes details :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static boolean isAttributeMappedInAccountLinking(String directoryTagName, String appName, String attributeName) {
      boolean isMapped = false;

      try {
         isMapped = isAttributeMappedForSource(directoryTagName, attributeName);
         if (!isMapped) {
            isMapped = isAttributeMappedForTarget(appName, attributeName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception in isAttributeMapped :: ", (Throwable)var5);
      }

      return isMapped;
   }

   public static boolean isAttributeMappedForSource(String dirTagName, String attributeName) {
      boolean isMapped = false;

      try {
         Long dirTypeId = getDirectoryTypeID(dirTagName);
         if (dirTypeId != null) {
            isMapped = isAttributeMappedForSource(dirTypeId, attributeName);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, "Exception in isAttributeMappedForSource :: ", (Throwable)var4);
      }

      return isMapped;
   }

   public static boolean isAttributeMappedForSource(Long dirTypeId, String attributeName) {
      boolean isMapped = false;

      try {
         Long attrId = getAttributeID(dirTypeId, attributeName);
         if (attrId != null) {
            Criteria crit = new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0);
            crit = crit.and(new Criteria(Column.getColumn("IDMFDirectoryAttributeMapping", "ATTRIBUTE_ID"), attrId, 0));
            DataObject obj = CommonUtil.getPersistenceLite().get("IDMFDirectoryAttributeMapping", crit);
            if (!obj.isEmpty()) {
               isMapped = true;
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, "Exception in isAttributeMappedForSource :: ", (Throwable)var6);
      }

      return isMapped;
   }

   public static boolean isAttributeMappedForTarget(String appName, String attributeName) {
      boolean isMapped = false;

      try {
         List<Long> appConfigIdList = IDMAppHandler.getAppConfigIds(appName);
         if (appConfigIdList != null && !appConfigIdList.isEmpty()) {
            Long[] appConfigIds = appConfigIdList.toArray(new Long[appConfigIdList.size()]);
            Criteria crit = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "APP_CONFIG_ID"), appConfigIds, 8);
            crit = crit.and(new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "TARGET_ATTRIBUTE_NAME"), attributeName, 0));
            DataObject obj = CommonUtil.getPersistenceLite().get("IDMFAppConfigAccLinkSettings", crit);
            if (!obj.isEmpty()) {
               isMapped = true;
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.WARNING, "Exception in isAttributeMappedForTarget :: ", (Throwable)var7);
      }

      return isMapped;
   }

   public static JSONObject getDirAttributeListForSAMLResp(Long dirId) {
      JSONObject attribList = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAttributes", "IS_CUSTOM"), false, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAttributes", crit.and(new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), dirId, 0)));
         if (!attributesDO.isEmpty()) {
            Iterator<Row> rowIterator = attributesDO.getRows("IDMFAttributes");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               attribList.put((String)row.get("ATTRIBUTE_NAME"), I18N.getInstance().getBundle().getString((String)row.get("DISPLAY_NAME")));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return attribList;
   }

   public static JSONObject getDirectoryAttributeList(Long dirId, Boolean excludeCustomAttr) {
      JSONObject attribList = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAttributes", "IS_CUSTOM"), !excludeCustomAttr, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAttributes", crit.and(new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), dirId, 0)));
         if (!attributesDO.isEmpty()) {
            Iterator<Row> rowIterator = attributesDO.getRows("IDMFAttributes");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               attribList.put((String)row.get("ATTRIBUTE_NAME"), I18N.getInstance().getBundle().getString((String)row.get("DISPLAY_NAME")));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
      }

      return attribList;
   }
}
