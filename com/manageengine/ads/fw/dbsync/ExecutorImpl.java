package com.manageengine.ads.fw.dbsync;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.delegation.CentralisedTechnicianHandler;
import com.manageengine.ads.fw.onpremise.delegation.TechnicianHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.reports.favourites.MyFavRepHandler;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOSettings;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ExecutorImpl implements Executor {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   protected static Map<String, String> moduleTableMap = DBSyncModulesContainer.getModuleTableMap();
   protected static String productName = CommonUtil.getProductName();
   protected static String parentAppName = CommonUtil.getParentAppName();
   List syncAllowedADSFeatures = Arrays.asList("FW_PRODUCT_ACCESS_HOSTS_SYNC");

   @Override
   public boolean canExecute(JSONObject row) {
      return true;
   }

   @Override
   public String execute(JSONObject jsonRow) {
      String result = "Success";

      try {
         if (jsonRow != null) {
            String moduleName = jsonRow.optString("MODULE_NAME", null);
            String publisherProductName = jsonRow.optString("PUBLISHER_PRODUCT_TAG_NAME", null);
            if (this.canExecute(moduleName)) {
               if (moduleName.equalsIgnoreCase("FwProductAccessHostDetails")) {
                  int operation = jsonRow.getInt("OPERATION");
                  JSONObject details = this.getRowDetails(jsonRow);
                  String hostName = details.getString("HOST_NAME");
                  Boolean isCustomHost = details.getBoolean("IS_CUSTOM");
                  Long eventProductId = CommonUtil.getProductId(details.optString("PRODUCT_ID"));
                  Long lastUsedTime = details.getLong("LAST_USED_TIME");
                  if (operation == 1) {
                     ProductAccessHostHandler.addHost(eventProductId, hostName, lastUsedTime, isCustomHost);
                  } else if (operation == 2) {
                     ProductAccessHostHandler.updateHostUsageTime(eventProductId, hostName, lastUsedTime);
                  } else if (operation == 3) {
                     ProductAccessHostHandler.deleteHost(eventProductId, details.getString("HOST_NAME"));
                  }

                  return result;
               }

               if (moduleName.equalsIgnoreCase("ADSFeatures")) {
                  JSONObject newFeatures = this.getRowDetails(jsonRow);
                  String featureName = newFeatures.optString("FEATURE_NAME", null);
                  if (this.syncAllowedADSFeatures.contains(featureName) || productName.equalsIgnoreCase(parentAppName)) {
                     int operation = jsonRow.getInt("OPERATION");
                     if (operation == 1 || operation == 2) {
                        String name = newFeatures.optString("PRODUCT_ID", null);
                        Long productId = CommonUtil.getProductId(name);
                        Boolean isEnabled = newFeatures.has("IS_ENABLED") ? newFeatures.getBoolean("IS_ENABLED") : null;
                        String dbSyncModuleName = null;
                        if (newFeatures.has("DB_SYNC_MODULE_NAME") && !"null".equalsIgnoreCase(newFeatures.optString("DB_SYNC_MODULE_NAME", null))) {
                           dbSyncModuleName = newFeatures.optString("DB_SYNC_MODULE_NAME", null);
                        }

                        Boolean isDBSyncEnabled = newFeatures.has("IS_DB_SYNC_ENABLED") ? newFeatures.getBoolean("IS_DB_SYNC_ENABLED") : null;
                        FeatureUtil.setFeatureDetails(productId, featureName, isEnabled, dbSyncModuleName, isDBSyncEnabled, true);
                     }
                  }

                  return result;
               }

               if (moduleName.equalsIgnoreCase("ProductSync")) {
                  boolean isNewMapping = false;
                  JSONObject columnMapping = DBSyncModulesContainer.getColumnSyncDetailsForModule("ProductSync", "ProductId");
                  if (columnMapping.getJSONArray("REFERENCE_TABLES").length() > 0) {
                     isNewMapping = true;
                  }

                  JSONArray columns = jsonRow.getJSONArray("COLUMNS");

                  for (int i = 0; i < columns.length(); i++) {
                     JSONObject column = columns.getJSONObject(i);
                     if (column.optString("NAME").equalsIgnoreCase("ProductId")) {
                        try {
                           Long productId = column.getLong("VALUE");
                           if (isNewMapping) {
                              column.put("VALUE", CommonUtil.getProductName(productId.toString()));
                              column.put("ORIGINAL_VALUE", CommonUtil.getProductName(column.optString("ORIGINAL_VALUE", null)));
                           }
                        } catch (Exception var22) {
                           if (!isNewMapping) {
                              column.put("VALUE", CommonUtil.getProductId(column.optString("VALUE", null)));
                              column.put("ORIGINAL_VALUE", CommonUtil.getProductId(column.optString("ORIGINAL_VALUE", null)));
                           }
                        }
                        break;
                     }
                  }
               } else {
                  if (moduleName.equalsIgnoreCase("ADSMailSettings")) {
                     int operation = jsonRow.getInt("OPERATION");
                     if (operation == 1 || operation == 2) {
                        boolean isModernMailSettingEnabled = MailHandler.isModernMailSettingEnabled(CommonUtil.getProductId());
                        JSONObject newMailSettings = this.getRowDetails(jsonRow);
                        String newServerName = newMailSettings.optString("SERVER_NAME", newMailSettings.optString("SERVER_HOST_NAME", null));
                        newServerName = !"null".equalsIgnoreCase(newServerName) && !"".equalsIgnoreCase(newServerName) ? newServerName : null;
                        boolean isNewMailSettingIsSMTPModern = newMailSettings.has("IS_MODERN_SMTP_AUTH")
                           ? newMailSettings.getBoolean("IS_MODERN_SMTP_AUTH")
                           : false;
                        String newFromMailId = newMailSettings.has("FROM_MAIL_ID") ? this.parseMailID(newMailSettings.optString("FROM_MAIL_ID", null)) : null;
                        String newMailSettingMode = newMailSettings.has("MAIL_SETTING_TYPE") ? newMailSettings.getString("MAIL_SETTING_TYPE") : "SMTP";
                        JSONObject mailSettings = MailHandler.getMailSettings();
                        String serverName = mailSettings.optString("SERVER_NAME", null);
                        String fromMailId = mailSettings.has("FROM_MAIL_ID") ? this.parseMailID(mailSettings.optString("FROM_MAIL_ID", null)) : null;
                        String mailSettingMode = mailSettings.has("MAIL_SETTING_TYPE") ? mailSettings.getString("MAIL_SETTING_TYPE") : "SMTP";
                        boolean isMailSettingIsSMTPModern = mailSettings.has("IS_MODERN_SMTP_AUTH") ? mailSettings.getBoolean("IS_MODERN_SMTP_AUTH") : false;
                        boolean isMailConfigured = MailHandler.isMailConfigured();
                        if (!isModernMailSettingEnabled && (isNewMailSettingIsSMTPModern || newMailSettingMode.equals("API"))
                           || isMailConfigured && !mailSettingMode.equalsIgnoreCase(newMailSettingMode)
                           || isMailConfigured && isNewMailSettingIsSMTPModern != isMailSettingIsSMTPModern) {
                           return result;
                        }

                        if (isMailConfigured && (isNewMailSettingIsSMTPModern || newMailSettingMode.equals("API"))) {
                           JSONObject newCredentialObj = new JSONObject(newMailSettings.getString("CREDENTIAL")).getJSONObject("CREDENTIAL_JSON");
                           JSONObject credentialObj = mailSettings.has("CREDENTIAL")
                              ? mailSettings.getJSONObject("CREDENTIAL").getJSONObject("CREDENTIAL_JSON")
                              : null;
                           String newClientId = newCredentialObj.optString("CLIENT_ID", newCredentialObj.optString("CLIENT_KEY"));
                           String clientId = credentialObj != null ? credentialObj.optString("CLIENT_ID", credentialObj.optString("CLIENT_KEY")) : null;
                           if (clientId != null && !clientId.equalsIgnoreCase(newClientId)) {
                              return result;
                           }
                        }

                        if ((
                              newServerName != null && (serverName == null || serverName.equalsIgnoreCase(newServerName))
                                 || newMailSettings.optString("MAIL_SETTING_TYPE").equalsIgnoreCase("API")
                           )
                           && (serverName == null || fromMailId == null || fromMailId.equalsIgnoreCase(newFromMailId))) {
                           if (mailSettings.has("ADMIN_MAIL_ID")) {
                              newMailSettings.put("ADMIN_MAIL_ID", mailSettings.get("ADMIN_MAIL_ID"));
                           } else if (newMailSettings.has("ADMIN_MAIL_ID") && !"null".equalsIgnoreCase(newMailSettings.optString("ADMIN_MAIL_ID", null))) {
                              newMailSettings.put("ADMIN_MAIL_ID", this.parseMailID(newMailSettings.optString("ADMIN_MAIL_ID", null)));
                           } else {
                              newMailSettings.put("ADMIN_MAIL_ID", newFromMailId);
                           }

                           if (serverName != null && fromMailId != null) {
                              newMailSettings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID"));
                           } else {
                              newMailSettings.put("FROM_MAIL_ID", newFromMailId);
                           }

                           newMailSettings.remove("ENABLE_HTML_FORMAT");
                           if (newMailSettingMode.equalsIgnoreCase("SMTP")) {
                              JSONObject jSecurityIDs = MailHandler.getConnectionSecurity();
                              Iterator keys = jSecurityIDs.keys();
                              String connectionSecurityID = "null";

                              while (keys.hasNext()) {
                                 String key = (String)keys.next();
                                 if (jSecurityIDs.optString(key).equals(newMailSettings.optString("CONNECTION_SECURITY_ID", null))) {
                                    connectionSecurityID = key;
                                    break;
                                 }
                              }

                              newMailSettings.put("CONNECTION_SECURITY_ID", connectionSecurityID);
                           }

                           if (newMailSettings.has("SERVER_HOST_NAME")) {
                              newMailSettings.put("SERVER_NAME", newMailSettings.getString("SERVER_HOST_NAME"));
                              newMailSettings.remove("SERVER_HOST_NAME");
                           }

                           MailHandler.setMailSettings(newMailSettings, true);
                        }
                     }

                     return result;
                  }

                  if (moduleName.equalsIgnoreCase("ADSProxySettings")) {
                     JSONObject proxySettings = this.getRowDetails(jsonRow);
                     String serverNamex = proxySettings.optString("SERVER_NAME");
                     int operation = jsonRow.getInt("OPERATION");
                     if (operation == 1 || operation == 2) {
                        JSONObject proxy = ProxyHandler.getProxySettings();
                        String srvName = proxy != null ? proxy.optString("SERVER_NAME") : "";
                        if ((srvName.equalsIgnoreCase(serverNamex) || srvName.equals("")) && !serverNamex.equalsIgnoreCase("null")) {
                           ProxyHandler.setProxySettings(proxySettings, true);
                        }
                     } else if (operation == 3) {
                        JSONObject proxy = new JSONObject();
                        ProxyHandler.setProxySettings(proxy, true);
                     }

                     return result;
                  }

                  if (moduleName.equalsIgnoreCase("ADSMyFavCategory")) {
                     jsonRow = this.constructFavCategory(jsonRow);
                     if (jsonRow == null) {
                        return result;
                     }
                  } else if (FeatureUtil.isFeatureEnabled("CENTRALISED_TECHNICIAN_FEATURE")) {
                     if (moduleName.equalsIgnoreCase("TechnicianSync")) {
                        int operation = jsonRow.getInt("OPERATION");
                        JSONObject userdetails = this.getRowDetails(jsonRow);
                        String userName = userdetails.getString("NAME");
                        String domainName = userdetails.getString("DOMAINNAME");
                        boolean isproductUser = userdetails.optString("IS_PRODUCT_USER", "false").equals("true");
                        String userStatus = userdetails.optString("TECHNICIAN_STATUS", "ACTIVE");
                        String publisherProductTagName = jsonRow.getString("PUBLISHER_PRODUCT_TAG_NAME");
                        Long productIdx = CommonUtil.getProductIdByTagName(publisherProductTagName);
                        if (operation == 1 || operation == 2) {
                           JSONObject delegationDetails = null;
                           if (userdetails.has("DelegationDetails")) {
                              delegationDetails = new JSONObject(userdetails.getString("DelegationDetails"));
                           }

                           JSONArray roleDetails = null;
                           if (userdetails.has("RoleDetails")) {
                              roleDetails = new JSONArray(userdetails.optString("RoleDetails"));
                           }

                           CentralisedTechnicianHandler.addOrUpdateCentralisedTechnician(
                              operation, userName, domainName, delegationDetails, roleDetails, productIdx, isproductUser, userStatus
                           );
                        } else if (operation == 3) {
                           TechnicianHandler.deleteProductTechnician(userName, domainName, productIdx, isproductUser);
                        }

                        TechnicianUtil.clearDelegationCache();
                        return result;
                     }

                     if (moduleName.equalsIgnoreCase("TechnicianStatusSync")) {
                        JSONObject details = this.getRowDetails(jsonRow);
                        String userName = details.getString("NAME");
                        String domainName = details.getString("DOMAINNAME");
                        boolean isproductUser = details.optString("IS_PRODUCT_USER", "false").equals("true");
                        String status = details.getString("TECHNICIAN_STATUS");
                        Long productIdx = CommonUtil.getProductIdByTagName(publisherProductName);
                        TechnicianHandler.updateProductTechnicianStatus(userName, domainName, isproductUser, status, productIdx);
                        return result;
                     }

                     if (moduleName.equalsIgnoreCase("TechnicianRoleSync")) {
                        int operation = jsonRow.getInt("OPERATION");
                        JSONObject details = this.getRowDetails(jsonRow);
                        Long productIdx = CommonUtil.getProductIdByTagName(publisherProductName);
                        if (operation == 1 || operation == 2) {
                           TechnicianHandler.addorUpdateTechnicianRoles(details.getString("NAME"), details.optString("NAME_OLD", null), productIdx);
                        } else if (operation == 3) {
                           TechnicianHandler.deleteTechnicianRoles(details.getString("NAME"), productIdx);
                        }

                        return result;
                     }

                     if (TechnicianUtil.isTechnicianDelegationSyncModule(publisherProductName, moduleName)) {
                        this.handleDelegationSyncModule(moduleName, jsonRow);
                        return result;
                     }
                  }
               }

               if (moduleName.equalsIgnoreCase("ADSMyFavReportParams") && jsonRow.getInt("OPERATION") == 1) {
                  jsonRow = this.constructFavReportParams(jsonRow);
               }

               if (moduleName.equalsIgnoreCase("ADSMyFavReports")) {
                  jsonRow = this.constructFavReport(jsonRow);
               }

               if (moduleName.equalsIgnoreCase("SSOConfig")) {
                  JSONObject ssoConfig = this.getRowDetails(jsonRow);
                  boolean isDomainExists = ADSDomainHandler.checkDomainExists(ssoConfig.optString("DOMAIN_DNS_NAME", null));
                  if (isDomainExists && !CommonUtil.isFIPSModeEnabled() && NTLMSSOUtil.isNTLMJarPresent()) {
                     NTLMSSOSettings.destroyNTLMService(ssoConfig.optString("DOMAIN_DNS_NAME", null));
                     NTLMSSOUtil.setSSOConfiguration(ssoConfig, true);
                  }
               } else if (moduleName.equalsIgnoreCase("CentralizedSettings")) {
                  JSONObject centralizedSettings = this.getRowDetails(jsonRow);
                  int operation = jsonRow.getInt("OPERATION");
                  if (operation == 1 || operation == 2) {
                     if (centralizedSettings.has("NTLM_ENABLED_PRODUCTS")) {
                        JSONObject ntlmProducts = new JSONObject();
                        String enabledProducts = centralizedSettings.optString("NTLM_ENABLED_PRODUCTS", null);
                        if (!enabledProducts.equalsIgnoreCase("null")) {
                           JSONObject product = new JSONObject(enabledProducts);
                           Iterator keys = product.keys();

                           while (keys.hasNext()) {
                              String key = (String)keys.next();
                              String tagName = CommonUtil.getADSProductDetails(CommonUtil.getProductName()).optString("TAG_NAME", null);
                              if (key.equalsIgnoreCase(tagName)) {
                                 ntlmProducts.put(key, product.get(key));
                              }
                           }

                           centralizedSettings.put("NTLM_ENABLED_PRODUCTS", ntlmProducts.toString());
                        }
                     }

                     CommonUtil.setCentralizedSettings(centralizedSettings, true);
                  }
               } else if (moduleName.equalsIgnoreCase("ADSProductAPIs")) {
                  JSONObject apiDetails = convertToAPIDetails(jsonRow);
                  int operation = jsonRow.getInt("OPERATION");
                  if (operation == 1 && apiDetails.getLong("PRODUCT_ID") != CommonUtil.getProductId()) {
                     if (jsonRow.has("PUBLISHER_PRODUCT_TAG_NAME")) {
                        String publisherProductTagName = jsonRow.optString("PUBLISHER_PRODUCT_TAG_NAME", null);
                        boolean isSourceProductAPI = apiDetails.getLong("PRODUCT_ID") == CommonUtil.getProductIdByTagName(publisherProductTagName);
                        if (!CommonUtil.isParentProduct() || isSourceProductAPI) {
                           RestAPIUtil.saveProductApis(apiDetails, true);
                        }
                     } else {
                        String apiName = apiDetails.optString("API_NAME", null);
                        long productIdx = apiDetails.getLong("PRODUCT_ID");
                        DataObject apIsDO = RestAPIUtil.getProductAPIsDO(productIdx, apiName);
                        if (apIsDO == null || apIsDO.isEmpty()) {
                           RestAPIUtil.addProductApis(apiDetails, true);
                        }
                     }
                  }
               } else {
                  int operation = jsonRow.getInt("OPERATION");
                  Persistence p = (Persistence)BeanUtil.lookup("DBSyncPersistence");
                  if (operation == 3) {
                     if (moduleName.equals("ProductSync")) {
                        if (jsonRow != null) {
                           String tableName = moduleTableMap.get(moduleName);
                           JSONObject json = this.getRowDetails(jsonRow);
                           JSONObject columnMapping = DBSyncModulesContainer.getColumnSyncDetailsForModule("ProductSync", "ProductId");
                           if (columnMapping.getJSONArray("REFERENCE_TABLES").length() > 0) {
                              json.put("ProductId", CommonUtil.getProductId(json.optString("ProductId", null)));
                           }

                           Long productIdx = json.getLong("ProductId");
                           DBSyncModulesContainer.storeSubscriptionDetails(String.valueOf(productIdx), "0");
                           DBSyncModulesContainer.storeDistributionDetails(productIdx, "0");
                           Criteria criteriaWithPID = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productIdx, 0);
                           Criteria cr = criteriaWithPID.and(new Criteria(Column.getColumn(tableName, "INTEGRATED_PRODUCT_NAME"), null, 0));
                           cr = cr.or(criteriaWithPID.and(new Criteria(Column.getColumn(tableName, "INTEGRATED_PRODUCT_NAME"), "", 0)));
                           DataObject dO = p.get(tableName, cr);
                           if (dO.isEmpty()) {
                              Criteria criteria = this.constructCriteria(jsonRow);
                              if (criteria != null) {
                                 p.delete(criteria);
                              }
                           } else {
                              p.delete(criteriaWithPID);
                           }

                           ProductAccessHostHandler.deleteProductHosts(productIdx);
                        }
                     } else {
                        Criteria criteria = this.constructCriteria(jsonRow);
                        if (criteria != null) {
                           p.delete(criteria);
                        }
                     }
                  } else if (operation == 1) {
                     if (moduleName.equals("ProductSync")) {
                        Row row = this.constructRow(jsonRow);
                        if (row != null) {
                           String tableNamex = moduleTableMap.get(moduleName);
                           Criteria criteria = new Criteria(Column.getColumn(tableNamex, "PRODUCT_ID"), row.get("PRODUCT_ID"), 0);
                           Persistence persistence = CommonUtil.getPersistence(true);
                           DataObject dataObject = persistence.get(tableNamex, criteria);
                           Long productIdx = Long.parseLong(row.get("PRODUCT_ID").toString());
                           if (dataObject.isEmpty()) {
                              DataObject var103 = new WritableDataObject();
                              var103.addRow(row);
                              persistence.add(var103);
                           } else {
                              dataObject.updateRow(row);
                              persistence.update(dataObject);
                           }

                           if (!CommonUtil.isSameProduct(productIdx)) {
                              ProductAccessHostHandler.deleteProductHosts(productIdx);
                           }
                        }
                     } else if (moduleName.equals("ADSProducts")) {
                        Row row = this.constructRow(jsonRow);
                        if (row != null) {
                           Criteria criteriax = this.constructCriteria(jsonRow);
                           if (criteriax != null) {
                              DataObject dO = p.get("ADSProducts", criteriax);
                              boolean isTableRowExists = !dO.isEmpty();
                              out.log(
                                 Level.INFO, "ADSProducts data sync: Product name - " + row.get("PRODUCT_NAME") + " row already exists - " + isTableRowExists
                              );
                              if (isTableRowExists) {
                                 dO.updateRow(row);
                                 p.update(dO);
                              }
                           }
                        }
                     } else {
                        Row row = this.constructRow(jsonRow);
                        if (row != null) {
                           Criteria criteriax = this.constructCriteria(jsonRow);
                           if (criteriax != null) {
                              DataObject dO = p.get(moduleTableMap.get(moduleName), criteriax);
                              if (dO.isEmpty()) {
                                 DataObject dataObjectx = new WritableDataObject();
                                 dataObjectx.addRow(row);
                                 p.add(dataObjectx);
                              } else {
                                 dO.updateRow(row);
                                 p.update(dO);
                              }
                           }
                        }
                     }
                  } else if (operation == 2) {
                     DataObject dataObjectx = this.constructDataObject(jsonRow);
                     if (dataObjectx != null) {
                        p.update(dataObjectx);
                     }

                     if (moduleName.equals("ADSProductInfos")) {
                        CommonUtil.resetProductInfos();
                     }
                  }
               }
            }
         }
      } catch (Exception var23) {
         result = var23.getMessage() != null ? var23.getMessage() : var23.toString();
         out.log(Level.INFO, "Unale to Execute DBSYNC for the module:" + jsonRow.optString("MODULE_NAME"));
         out.log(Level.FINE, "Unable to Execute Row - Reason : " + result);
      }

      return result;
   }

   protected void handleDelegationSyncModule(String moduleName, JSONObject jsonRow) throws Exception {
      int operation = jsonRow.getInt("OPERATION");
      JSONObject details = this.getRowDetails(jsonRow);
      String publisherProductTagName = jsonRow.optString("PUBLISHER_PRODUCT_TAG_NAME", null);
      Long productId = CommonUtil.getProductIdByTagName(publisherProductTagName);
      HashMap<String, String> delegationDetails = TechnicianHandler.getDelegationSyncModuleDetails().get(productId).get(moduleName);
      if (operation == 1 || operation == 2) {
         TechnicianHandler.addorUpdateTechnicianDelegation(
            details.optString(delegationDetails.get("COLUMN_NAME")),
            details.optString(delegationDetails.get("COLUMN_NAME") + "_OLD", null),
            delegationDetails.get("DELEGATION_TYPE"),
            productId
         );
      } else if (operation == 3) {
         TechnicianHandler.deleteTechnicianDelegation(
            details.getString(delegationDetails.get("COLUMN_NAME")), delegationDetails.get("DELEGATION_TYPE"), productId
         );
      }
   }

   protected Criteria constructCriteria(JSONObject jsonRow) throws Exception {
      Criteria result = null;
      if (jsonRow != null) {
         String moduleName = jsonRow.optString("MODULE_NAME", null);
         String tableName = moduleTableMap.get(moduleName);
         JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");

         for (int i = 0; i < jsonColumns.length(); i++) {
            JSONObject jsonColumn = jsonColumns.getJSONObject(i);
            String columnName = jsonColumn.optString("NAME", null);
            String columnValue = jsonColumn.optString("VALUE", null);
            JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetailsForModule(moduleName, columnName);
            if (columnSyncDetails != null) {
               String value = DBSyncModulesContainer.getColumnValueForExecutor(
                  tableName, columnSyncDetails.optString("COLUMN_NAME", null), columnValue, columnSyncDetails
               );
               Criteria criteria = new Criteria(new Column(tableName, columnSyncDetails.optString("COLUMN_NAME", null)), value, 0);
               if (result == null) {
                  result = criteria;
               } else {
                  result = result.and(criteria);
               }
            }
         }
      }

      return result;
   }

   protected Row constructRow(JSONObject jsonRow) throws Exception {
      Row row = null;
      if (jsonRow != null) {
         String moduleName = jsonRow.optString("MODULE_NAME", null);
         String tableName = moduleTableMap.get(moduleName);
         JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");
         row = new Row(tableName);

         for (int i = 0; i < jsonColumns.length(); i++) {
            JSONObject jsonColumn = jsonColumns.getJSONObject(i);
            String columnName = jsonColumn.optString("NAME", null);
            String columnValue = jsonColumn.optString("VALUE", null);
            JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetailsForModule(moduleName, columnName);
            if (columnSyncDetails != null) {
               String value = DBSyncModulesContainer.getColumnValueForExecutor(
                  tableName, columnSyncDetails.optString("COLUMN_NAME", null), columnValue, columnSyncDetails
               );
               if (value != null && value != "") {
                  row.set(
                     columnSyncDetails.optString("COLUMN_NAME", null),
                     MetaDataUtil.convert(value, row.getColumnType(columnSyncDetails.optString("COLUMN_NAME", null)))
                  );
               }
            }
         }
      }

      return row;
   }

   protected DataObject constructDataObject(JSONObject jsonRow) {
      DataObject result = null;

      try {
         String moduleName = jsonRow.optString("MODULE_NAME", null);
         String tableName = moduleTableMap.get(moduleName);
         List<String> uniqueColumnList = DBSyncModulesContainer.getUniqueModuleColumnsForModule(moduleName);
         Map<String, String> uniqueColumnValueMap = new HashMap<>();
         Map<String, String> columnValueMap = new HashMap<>();
         Map<String, String> updatableColumnValueMap = new HashMap<>();
         JSONArray columnArray = jsonRow.getJSONArray("COLUMNS");

         for (int i = 0; i < columnArray.length(); i++) {
            JSONObject jsonColumn = columnArray.getJSONObject(i);
            String columnName = jsonColumn.optString("NAME", null);
            String columnValue = jsonColumn.optString("VALUE", null);
            String originalValue = jsonColumn.optString("ORIGINAL_VALUE", null);
            if (uniqueColumnList.contains(columnName)) {
               JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetailsForModule(moduleName, columnName);
               if (columnSyncDetails != null) {
                  String value = DBSyncModulesContainer.getColumnValueForExecutor(
                     tableName, columnSyncDetails.optString("COLUMN_NAME", null), originalValue, columnSyncDetails
                  );
                  uniqueColumnValueMap.put(columnSyncDetails.optString("COLUMN_NAME", null), value);
               }
            }

            columnValueMap.put(columnName, columnValue);
         }

         result = this.getDataObject(tableName, uniqueColumnValueMap);

         for (String columnName : columnValueMap.keySet()) {
            JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetailsForModule(moduleName, columnName);
            String value = columnValueMap.get(columnName);
            if (columnSyncDetails != null) {
               value = DBSyncModulesContainer.getColumnValueForExecutor(tableName, columnSyncDetails.optString("COLUMN_NAME", null), value, columnSyncDetails);
               updatableColumnValueMap.put(columnSyncDetails.optString("COLUMN_NAME", null), value);
            }
         }

         if (!result.isEmpty()) {
            Row row = result.getFirstRow(tableName);

            for (String columnNamex : updatableColumnValueMap.keySet()) {
               row.set(columnNamex, MetaDataUtil.convert(updatableColumnValueMap.get(columnNamex), row.getColumnType(columnNamex)));
            }

            result.updateRow(row);
         }
      } catch (Exception var17) {
         out.log(Level.INFO, " ", (Throwable)var17);
      }

      return result;
   }

   protected DataObject getDataObject(String tableName, Map<String, String> condition) throws Exception {
      DataObject result = null;
      Persistence p = (Persistence)BeanUtil.lookup("Persistence");
      Criteria criteria = null;

      for (String columnName : condition.keySet()) {
         if (criteria == null) {
            criteria = new Criteria(new Column(tableName, columnName), condition.get(columnName), 0);
         } else {
            criteria = criteria.and(new Column(tableName, columnName), condition.get(columnName), 0);
         }
      }

      return p.get(tableName, criteria);
   }

   private static JSONObject convertToAPIDetails(JSONObject jsonRow) {
      JSONObject result = new JSONObject();

      try {
         JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");

         for (int i = 0; i < jsonColumns.length(); i++) {
            JSONObject jsonColumn = jsonColumns.getJSONObject(i);
            String columnName = jsonColumn.optString("NAME", null);
            if (columnName.equalsIgnoreCase("PRODUCT_NAME")) {
               result.put("PRODUCT_ID", CommonUtil.getProductId(jsonColumn.optString("VALUE", null)));
            } else if (!columnName.equalsIgnoreCase("API_PARAMS") && !columnName.equalsIgnoreCase("HTTP_METHOD")) {
               result.put(columnName, jsonColumn.optString("VALUE", null));
            } else {
               result.put(columnName, new JSONArray(jsonColumn.optString("VALUE", new JSONArray().toString())));
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return result;
   }

   public JSONObject constructFavReportParams(JSONObject jsonRow) throws Exception {
      int index = 0;
      JSONObject json = new JSONObject();
      JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");

      for (int i = 0; i < jsonColumns.length(); i++) {
         JSONObject jsonColumn = jsonColumns.getJSONObject(i);
         json.put(jsonColumn.optString("NAME"), jsonColumn.get("VALUE"));
         if (jsonColumn.optString("NAME").equals("FAV_REP_ID")) {
            index = i;
         }
      }

      json = MyFavRepHandler.getReportId(json);
      jsonColumns.getJSONObject(index).put("VALUE", json.getLong("FAV_REP_ID"));
      jsonRow.put("COLUMNS", jsonColumns);
      return jsonRow;
   }

   public JSONObject constructFavCategory(JSONObject jsonRow) throws Exception {
      int priIndex = 0;
      int loginIndex = 0;
      JSONObject json = new JSONObject();
      JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");

      for (int i = 0; i < jsonColumns.length(); i++) {
         JSONObject jsonColumn = jsonColumns.getJSONObject(i);
         json.put(jsonColumn.optString("NAME"), jsonColumn.get("VALUE"));
         if (jsonColumn.optString("NAME").equals("PRIORITY")) {
            priIndex = i;
         }

         if (jsonColumn.optString("NAME").equals("LOGIN_ID")) {
            loginIndex = i;
         }
      }

      if (json.optString("IS_PRODUCT_USER").equals("true")) {
         String domainName = CommonUtil.getApplicationDomainName();
         if (CommonUtil.getLoginId(json.optString("USERNAME", null), domainName) == null) {
            return null;
         }

         json.put("LOGIN_ID", CommonUtil.getLoginId(json.optString("USERNAME", null), domainName));
         jsonColumns.getJSONObject(loginIndex).put("VALUE", json.getLong("LOGIN_ID"));
      } else {
         String domainDNSName = json.optString("DOMAIN_DNS_NAME", null);
         String domainFlatName = json.optString("DOMAIN_FLAT_NAME", null);
         if (CommonUtil.getLoginId(json.optString("USERNAME", null), domainDNSName, domainFlatName) == null) {
            return null;
         }

         json.put("LOGIN_ID", CommonUtil.getLoginId(json.optString("USERNAME", null), domainDNSName, domainFlatName));
         jsonColumns.getJSONObject(loginIndex).put("VALUE", json.getLong("LOGIN_ID"));
         jsonColumns.getJSONObject(loginIndex).put("ORIGINAL_VALUE", json.getLong("LOGIN_ID"));
      }

      if (jsonRow.getInt("OPERATION") == 1) {
         json = MyFavRepHandler.setCategoryDetails(json);
         jsonColumns.getJSONObject(priIndex).put("VALUE", json.getLong("PRIORITY"));
      }

      jsonRow.put("COLUMNS", jsonColumns);
      return jsonRow;
   }

   public JSONObject constructFavReport(JSONObject jsonRow) throws Exception {
      Long loginId = 0L;
      int catIndex = 0;
      String catName = null;
      String oldCatName = null;
      JSONObject json = new JSONObject();
      JSONArray jsonColumns = jsonRow.getJSONArray("COLUMNS");

      for (int i = 0; i < jsonColumns.length(); i++) {
         JSONObject jsonColumn = jsonColumns.getJSONObject(i);
         json.put(jsonColumn.optString("NAME"), jsonColumn.get("VALUE"));
         if (jsonColumn.optString("NAME").equals("CATEGORY_NAME")) {
            catName = jsonColumn.optString("VALUE", null);
            oldCatName = jsonColumn.optString("ORIGINAL_VALUE", null);
         }

         if (jsonColumn.optString("NAME").equals("CATEGORY_ID")) {
            catIndex = i;
         }
      }

      if (json.optString("IS_PRODUCT_USER").equals("true")) {
         String domainName = CommonUtil.getApplicationDomainName();
         if (CommonUtil.getLoginId(json.optString("USERNAME", null), domainName) == null) {
            return null;
         }

         loginId = CommonUtil.getLoginId(json.optString("USERNAME", null), domainName);
         json.put("CATEGORY_ID", MyFavRepHandler.getCategoryId(catName, loginId));
         jsonColumns.getJSONObject(catIndex).put("VALUE", json.getLong("CATEGORY_ID"));
         if (oldCatName != null) {
            json.put("OLD_CATEGORY_ID", MyFavRepHandler.getCategoryId(oldCatName, loginId));
            jsonColumns.getJSONObject(catIndex).put("ORIGINAL_VALUE", json.getLong("OLD_CATEGORY_ID"));
         } else {
            jsonColumns.getJSONObject(catIndex).put("ORIGINAL_VALUE", json.getLong("CATEGORY_ID"));
         }
      } else {
         String domainDNSName = json.optString("DOMAIN_DNS_NAME", null);
         String domainFlatName = json.optString("DOMAIN_FLAT_NAME", null);
         if (CommonUtil.getLoginId(json.optString("USERNAME", null), domainDNSName, domainFlatName) == null) {
            return null;
         }

         loginId = CommonUtil.getLoginId(json.optString("USERNAME", null), domainDNSName, domainFlatName);
         json.put("CATEGORY_ID", MyFavRepHandler.getCategoryId(catName, loginId));
         jsonColumns.getJSONObject(catIndex).put("VALUE", json.getLong("CATEGORY_ID"));
         if (oldCatName != null) {
            json.put("OLD_CATEGORY_ID", MyFavRepHandler.getCategoryId(oldCatName, loginId));
            jsonColumns.getJSONObject(catIndex).put("ORIGINAL_VALUE", json.getLong("OLD_CATEGORY_ID"));
         } else {
            jsonColumns.getJSONObject(catIndex).put("ORIGINAL_VALUE", json.getLong("CATEGORY_ID"));
         }
      }

      jsonRow.put("COLUMNS", jsonColumns);
      return jsonRow;
   }

   protected JSONObject getRowDetails(JSONObject row) throws Exception {
      JSONObject rowDetails = new JSONObject();
      JSONArray columns = row.getJSONArray("COLUMNS");

      for (int i = 0; i < columns.length(); i++) {
         JSONObject column = columns.getJSONObject(i);
         rowDetails.put(column.getString("NAME"), column.get("VALUE").toString());
         String originalValue = column.optString("ORIGINAL_VALUE", null);
         if (originalValue != null) {
            rowDetails.put(column.getString("NAME") + "_OLD", originalValue);
         }
      }

      return rowDetails;
   }

   private String parseMailID(String mailId) throws Exception {
      try {
         StringTokenizer st = new StringTokenizer(mailId, ",");
         String individualMailId = null;
         String finalMailId = null;

         while (st.hasMoreTokens()) {
            individualMailId = st.nextToken();
            if (individualMailId.contains("<") && individualMailId.contains(">")) {
               for (StringTokenizer stz = new StringTokenizer(individualMailId, "<>"); stz.hasMoreTokens(); individualMailId = stz.nextToken()) {
                  String key = stz.nextToken();
               }
            }

            if (finalMailId == null) {
               finalMailId = individualMailId;
            } else {
               finalMailId = finalMailId + "," + individualMailId;
            }
         }

         if (finalMailId != null) {
            return finalMailId;
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception while converting MAIL ID : " + var7.getMessage());
      }

      return mailId;
   }

   protected boolean canExecute(String moduleName) {
      boolean canExecute = true;

      try {
         JSONObject moduleDetails = FeatureUtil.getDBSyncModuleDetails(moduleName);
         if (moduleDetails.has("IS_DB_SYNC_ENABLED")) {
            canExecute = moduleDetails.getBoolean("IS_DB_SYNC_ENABLED");
         }

         if (!moduleTableMap.containsKey(moduleName)) {
            canExecute = false;
            out.log(Level.INFO, "Module {0} not available locally, so skipping execution", moduleName);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return canExecute;
   }
}
