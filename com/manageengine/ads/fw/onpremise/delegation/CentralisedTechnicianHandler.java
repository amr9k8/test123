package com.manageengine.ads.fw.onpremise.delegation;

import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.onpremise.delegation.util.CentralisedTechnicianUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.net.URLEncoder;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CentralisedTechnicianHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final int MAX_EXECUTORS = Runtime.getRuntime().availableProcessors();
   private static volatile CentralisedTechnicianHandler instance = null;

   public static CentralisedTechnicianHandler getInstance() {
      if (instance == null) {
         synchronized (CentralisedTechnicianHandler.class) {
            if (instance == null) {
               instance = new CentralisedTechnicianHandler();
            }
         }
      }

      return instance;
   }

   public JSONObject addTechnician(JSONObject params, ADSResourceBundle resourceBundle) throws Exception {
      ExecutorService executorService = Executors.newFixedThreadPool(MAX_EXECUTORS);
      JSONObject handlerResponse = new JSONObject();
      JSONObject responseJSON = new JSONObject();

      try {
         try {
            JSONArray userDetails = params.getJSONArray("userDetails");
            if (TechnicianUtil.isTechnicianExists(userDetails)) {
               handlerResponse.put("STATUS_CODE", 2002);
               return handlerResponse;
            }

            ArrayList failedProductsList = new ArrayList();
            JSONObject productResponseDetails = new JSONObject();
            boolean isADUser = true;
            String password = null;
            String emailId = null;
            String description = null;
            Long roleId = null;
            if (params.has("AUTH_TYPE") && params.optString("AUTH_TYPE").equals("PRODUCT_AUTHENTICATION")) {
               isADUser = false;
               if (params.has("PASSWORD")) {
                  password = params.optString("PASSWORD");
                  if (!TechnicianUtil.isValidTechnicianPassword(userDetails.optJSONObject(0).optJSONArray("userList").optString(0), password)) {
                     handlerResponse.put("STATUS_CODE", 9005);
                     return handlerResponse;
                  }
               }

               if (params.has("EMAIL_ID")) {
                  emailId = params.optString("EMAIL_ID");
               }
            }

            roleId = params.getLong("SELECTED_ROLES");
            if (params.has("DESCRIPTION")) {
               description = params.optString("DESCRIPTION");
            }

            HashMap productDelegationDetails = new HashMap();
            JSONArray productTechnicianDetails = params.getJSONArray("productDelegations");

            for (int i = 0; i < productTechnicianDetails.length(); i++) {
               JSONObject details = productTechnicianDetails.getJSONObject(i);
               Long productId = details.getLong("PRODUCT_ID");
               String productName = details.getString("PRODUCT_NAME");
               JSONObject roleDetails = details.getJSONObject("roles");
               JSONObject delegationDetails = details.getJSONObject("delegations");
               boolean isAllDelegationSelected = details.optBoolean("IS_ALL_DELEGATION_SELECTED");
               Properties apiProperties = new Properties();
               this.setApiProperties(
                  apiProperties,
                  userDetails,
                  productId,
                  roleDetails,
                  delegationDetails,
                  productDelegationDetails,
                  isAllDelegationSelected,
                  isADUser,
                  password,
                  emailId,
                  resourceBundle.getLocale()
               );
               CentralisedTechnicianUtil.handleTechnicianApi(
                  executorService, productId, productName, apiProperties, "ADD_CENTRALISED_TECHNICIAN", productResponseDetails
               );
            }

            executorService.shutdown();
            executorService.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
            this.handleAPIResponseArray(productResponseDetails, userDetails, productDelegationDetails, responseJSON, failedProductsList, resourceBundle);
            handlerResponse.put("STATUS_CODE", 0);
            addCentralisedTechniciantoParentProduct(userDetails, productDelegationDetails, roleId, password, emailId, description, handlerResponse);
            handlerResponse.put("failedProductList", failedProductsList);
            handlerResponse.put("COMPONENT_RESPONSE", productResponseDetails);
            handlerResponse.put("RESPONSE", responseJSON);
            if (responseJSON.has("ROWS")) {
               handlerResponse.put("STATUS_CODE", 7425);
               return handlerResponse;
            }
         } catch (JSONException var28) {
            logger.log(Level.SEVERE, "JSON Exception in create technician", (Throwable)var28);
            handlerResponse.put("STATUS_CODE", 9002);
         } catch (Exception var29) {
            logger.log(Level.SEVERE, "Exception in create technician", (Throwable)var29);
            handlerResponse.put("STATUS_CODE", 9002);
         }

         return handlerResponse;
      } finally {
         executorService.shutdown();
      }
   }

   public JSONObject updateTechnician(JSONObject params, ADSResourceBundle resourceBundle) throws Exception {
      JSONObject handlerResponse = new JSONObject();
      JSONObject responseJSON = new JSONObject();
      ExecutorService executorService = Executors.newFixedThreadPool(MAX_EXECUTORS);

      try {
         try {
            if (TechnicianUtil.hasDefaultAdminOrCurrentUserDetails(params)) {
               logger.log(Level.SEVERE, "Hacking Attempt , Default admin user/Currently logged in cannot be modified");
               handlerResponse.put("STATUS_CODE", 9001);
               return handlerResponse;
            }

            JSONArray userDetails = params.getJSONArray("userDetails");
            if (!TechnicianUtil.isTechnicianExists(userDetails)) {
               logger.log(Level.SEVERE, "Technician to be modified doesn't exists");
               handlerResponse.put("STATUS_CODE", 9002);
               return handlerResponse;
            }

            String password = null;
            String emailId = null;
            String description = null;
            boolean isADUser = true;
            Long roleId = null;
            if (params.has("PASSWORD")) {
               isADUser = false;
               password = params.optString("PASSWORD");
               if (!TechnicianUtil.isValidTechnicianPassword(userDetails.optJSONObject(0).optJSONArray("userList").optString(0), password)) {
                  handlerResponse.put("STATUS_CODE", 9005);
                  return handlerResponse;
               }
            }

            if (params.has("EMAIL_ID")) {
               emailId = params.optString("EMAIL_ID");
            }

            if (params.has("DESCRIPTION")) {
               description = params.optString("DESCRIPTION");
            }

            if (params.has("SELECTED_ROLES")) {
               roleId = params.getLong("SELECTED_ROLES");
            }

            HashMap productDelegationDetails = new HashMap();
            JSONArray productsArray = new JSONArray();
            ArrayList failedProductsList = new ArrayList();
            JSONArray productTechnicianDetails = params.getJSONArray("productDelegations");
            JSONObject productResponseDetails = new JSONObject();

            for (int i = 0; i < productTechnicianDetails.length(); i++) {
               JSONObject details = productTechnicianDetails.getJSONObject(i);
               Long productId = details.getLong("PRODUCT_ID");
               String productName = details.getString("PRODUCT_NAME");
               JSONObject roleDetails = details.optJSONObject("roles");
               JSONObject delegationDetails = details.optJSONObject("delegations");
               boolean isAllDelegationSelected = details.optBoolean("IS_ALL_DELEGATION_SELECTED");
               String operation = details.optString("OPERATION", "UPDATE");
               switch (operation) {
                  case "ADD": {
                     Properties apiProperties = new Properties();
                     this.setApiProperties(
                        apiProperties,
                        userDetails,
                        productId,
                        roleDetails,
                        delegationDetails,
                        productDelegationDetails,
                        isAllDelegationSelected,
                        isADUser,
                        password,
                        emailId,
                        resourceBundle.getLocale()
                     );
                     CentralisedTechnicianUtil.handleTechnicianApi(
                        executorService, productId, productName, apiProperties, "ADD_CENTRALISED_TECHNICIAN", productResponseDetails
                     );
                     break;
                  }
                  case "DELETE": {
                     Properties apiProperties = new Properties();
                     apiProperties.put("userDetails", URLEncoder.encode(userDetails.toString()));
                     productsArray.put(productId);
                     CentralisedTechnicianUtil.handleTechnicianApi(
                        executorService, productId, productName, apiProperties, "DELETE_CENTRALISED_TECHNICIAN", productResponseDetails
                     );
                     break;
                  }
                  case "UPDATE": {
                     Properties apiProperties = new Properties();
                     this.setApiProperties(
                        apiProperties,
                        userDetails,
                        productId,
                        roleDetails,
                        delegationDetails,
                        productDelegationDetails,
                        isAllDelegationSelected,
                        isADUser,
                        password,
                        emailId,
                        resourceBundle.getLocale()
                     );
                     CentralisedTechnicianUtil.handleTechnicianApi(
                        executorService, productId, productName, apiProperties, "UPDATE_CENTRALISED_TECHNICIAN", productResponseDetails
                     );
                  }
               }
            }

            executorService.shutdown();
            executorService.awaitTermination(300000L, TimeUnit.MILLISECONDS);
            this.handleAPIResponseArray(productResponseDetails, userDetails, productDelegationDetails, responseJSON, failedProductsList, resourceBundle);
            this.postAPIHandling(userDetails, productDelegationDetails, productsArray, failedProductsList, roleId, password, emailId, description);
            handlerResponse.put("STATUS_CODE", 0);
            handlerResponse.put("COMPONENT_RESPONSE", productResponseDetails);
            handlerResponse.put("RESPONSE", responseJSON);
            if (responseJSON.has("ROWS")) {
               handlerResponse.put("STATUS_CODE", 7425);
               return handlerResponse;
            }
         } catch (JSONException var34) {
            logger.log(Level.SEVERE, "JSON Exception in modify technician", (Throwable)var34);
            handlerResponse.put("STATUS_CODE", 9002);
         } catch (PasswordException var35) {
            logger.log(Level.SEVERE, "Password Exception in modify technician", (Throwable)var35);
            handlerResponse.put("STATUS_CODE", 9002);
         } catch (DataAccessException var36) {
            logger.log(Level.SEVERE, "Data access Exception in modify technician", (Throwable)var36);
            handlerResponse.put("STATUS_CODE", 9002);
         } catch (InterruptedException var37) {
            logger.log(Level.SEVERE, "Exception in modify technician", (Throwable)var37);
            handlerResponse.put("STATUS_CODE", 9002);
         }

         return handlerResponse;
      } finally {
         executorService.shutdown();
      }
   }

   public JSONObject deleteTechnicians(JSONObject params, ADSResourceBundle resourceBundle) throws Exception {
      JSONObject handlerResponse = new JSONObject();
      JSONObject responseJSON = new JSONObject();
      ExecutorService executorService = Executors.newFixedThreadPool(MAX_EXECUTORS);

      try {
         ArrayList failedProductsList = new ArrayList();
         Long[] technicianIDs = JSONUtil.toLongArray(params.getJSONArray("TECHNICIAN_IDS"));
         if (TechnicianUtil.isActionAllowed(technicianIDs, handlerResponse)) {
            Long selectedProductId = null;
            boolean deleteParentUser = true;
            JSONArray productArray = null;
            if (params.has("PRODUCT_ID")) {
               selectedProductId = params.optLong("PRODUCT_ID");
               if (!selectedProductId.equals(CommonUtil.getProductId())) {
                  deleteParentUser = false;
                  productArray = new JSONArray();
                  productArray.put(selectedProductId);
               }
            }

            HashSet<Long> technicianIDSet = new HashSet<>(Arrays.asList(technicianIDs));
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            selectQuery.addJoin(new Join("AaaLogin", "ADSTechnicianVsProducts", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
            selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
            selectQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "USER_ID"), technicianIDs, 8));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator iterator = dataObject.getRows("ADSProducts");
            JSONArray userDetails = new JSONArray();
            HashMap<String, HashSet> userNameVsProductSet = new HashMap<>();
            JSONObject productResponseDetails = new JSONObject();

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               String productName = (String)row.get("PRODUCT_NAME");
               if (selectedProductId == null || selectedProductId.equals(productId)) {
                  JSONArray productUserDetails = new JSONArray();
                  Iterator technicianIterator = dataObject.getDataObject(dataObject.getTableNames(), row).getRows("AaaLogin");

                  while (technicianIterator.hasNext()) {
                     Row technicianRow = (Row)technicianIterator.next();
                     String loginName = (String)technicianRow.get("NAME");
                     String domainName = (String)technicianRow.get("DOMAINNAME");
                     Long userId = (Long)technicianRow.get("USER_ID");
                     technicianIDSet.remove(userId);
                     if (userNameVsProductSet.containsKey(loginName)) {
                        userNameVsProductSet.get(loginName).add(productId);
                     } else {
                        HashSet productSet = new HashSet();
                        productSet.add(productId);
                        userNameVsProductSet.put(loginName, productSet);
                     }

                     TechnicianUtil.updateUserDetailsObjects(loginName, domainName, userDetails, productUserDetails);
                  }

                  Properties apiProperties = new Properties();
                  apiProperties.put("userDetails", URLEncoder.encode(productUserDetails.toString()));
                  CentralisedTechnicianUtil.handleTechnicianApi(
                     executorService, productId, productName, apiProperties, "DELETE_CENTRALISED_TECHNICIAN", productResponseDetails
                  );
               }
            }

            executorService.shutdown();
            executorService.awaitTermination(300000L, TimeUnit.MILLISECONDS);
            this.handleAPIResponseArray(productResponseDetails, userDetails, null, responseJSON, failedProductsList, resourceBundle);
            Object[] userIDList = technicianIDSet.toArray();
            if (selectedProductId != null && !selectedProductId.equals(CommonUtil.getProductId())) {
               userIDList = null;
            }

            deleteCentralisedTechnician(userDetails, userNameVsProductSet, userIDList, productArray, failedProductsList, deleteParentUser);
            handlerResponse.put("STATUS_CODE", 0);
            handlerResponse.put("COMPONENT_RESPONSE", productResponseDetails);
            handlerResponse.put("RESPONSE", responseJSON);
            if (responseJSON.has("ROWS")) {
               handlerResponse.put("STATUS_CODE", 7425);
            }
         }
      } catch (JSONException var32) {
         logger.log(Level.SEVERE, "JSON Exception in delete technician", (Throwable)var32);
         handlerResponse.put("STATUS_CODE", 9002);
      } catch (Exception var33) {
         logger.log(Level.SEVERE, "Exception in delete technician", (Throwable)var33);
         handlerResponse.put("STATUS_CODE", 9002);
      } finally {
         executorService.shutdown();
      }

      return handlerResponse;
   }

   public JSONObject enableDisableTechnicians(JSONObject params, ADSResourceBundle resourceBundle) throws Exception {
      JSONObject handlerResponse = new JSONObject();
      JSONObject responseJSON = new JSONObject();
      ExecutorService executorService = Executors.newFixedThreadPool(MAX_EXECUTORS);

      try {
         ArrayList failedProductsList = new ArrayList();
         JSONArray technicianIDs = params.getJSONArray("TECHNICIAN_IDS");
         Long[] technicianIdArray = JSONUtil.toLongArray(technicianIDs);
         if (TechnicianUtil.isActionAllowed(technicianIdArray, handlerResponse)) {
            Long selectedProductId = null;
            if (params.has("PRODUCT_ID")) {
               selectedProductId = params.optLong("PRODUCT_ID");
            }

            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSProducts"));
            selectQuery.addJoin(new Join("ADSProducts", "ADSTechnicianVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
            selectQuery.addJoin(
               new Join("ADSTechnicianVsProducts", "ADSTechnicianVsDelegations", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1)
            );
            selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
            selectQuery.setCriteria(new Criteria(Column.getColumn("ADSTechnicianVsProducts", "USER_ID"), JSONUtil.toLongArray(technicianIDs), 8));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator iterator = dataObject.getRows("ADSProducts");
            JSONArray userDetails = new JSONArray();
            JSONObject productResponseDetails = new JSONObject();
            if (!iterator.hasNext() && !params.getJSONArray("userDetails").isEmpty()) {
               userDetails = params.getJSONArray("userDetails");
            } else {
               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  Long productId = (Long)row.get("PRODUCT_ID");
                  String productName = (String)row.get("PRODUCT_NAME");
                  if (selectedProductId == null || selectedProductId.equals(productId)) {
                     JSONArray productUserDetails = new JSONArray();
                     Iterator technicianIterator = dataObject.getDataObject(dataObject.getTableNames(), row).getRows("AaaLogin");

                     while (technicianIterator.hasNext()) {
                        Row technicianRow = (Row)technicianIterator.next();
                        String loginName = (String)technicianRow.get("NAME");
                        String domainName = (String)technicianRow.get("DOMAINNAME");
                        TechnicianUtil.updateUserDetailsObjects(loginName, domainName, userDetails, productUserDetails);
                     }

                     Properties apiProperties = new Properties();
                     apiProperties.put("userDetails", URLEncoder.encode(productUserDetails.toString()));
                     if (params.has("IS_ENABLED")) {
                        apiProperties.put("action", params.getBoolean("IS_ENABLED") ? "enable" : "disable");
                     }

                     CentralisedTechnicianUtil.handleTechnicianApi(
                        executorService, productId, productName, apiProperties, "ENABLE_DISABLE_CENTRALISED_TECHNICIAN", productResponseDetails
                     );
                  }
               }
            }

            executorService.shutdown();
            executorService.awaitTermination(300000L, TimeUnit.MILLISECONDS);
            this.handleAPIResponseArray(productResponseDetails, userDetails, null, responseJSON, failedProductsList, resourceBundle);
            String action = params.getBoolean("IS_ENABLED") ? "ACTIVE" : "DISABLED";
            updateCentralisedTechnicianStatus(action, selectedProductId, technicianIdArray, responseJSON.has("ROWS"), userDetails, failedProductsList);
            handlerResponse.put("STATUS_CODE", 0);
            handlerResponse.put("COMPONENT_RESPONSE", productResponseDetails);
            handlerResponse.put("RESPONSE", responseJSON);
            if (responseJSON.has("ROWS")) {
               handlerResponse.put("STATUS_CODE", 7425);
            }
         }
      } catch (Exception var26) {
         logger.log(Level.INFO, "Exception occured while enable/disable technician", (Throwable)var26);
         handlerResponse.put("STATUS_CODE", 9002);
      } finally {
         executorService.shutdown();
      }

      return handlerResponse;
   }

   public JSONObject getTechnicianDetails(JSONObject params, ADSResourceBundle resourceBundle) throws Exception {
      JSONObject handlerResponse = new JSONObject();
      JSONObject responseKeyPair = new JSONObject();
      JSONArray productDelegations = new JSONArray();

      try {
         boolean isEditRequest = false;
         handlerResponse.put("STATUS_CODE", 0);
         DataObject dataObject = CommonUtil.getPersistence().get("AaaRole", (Criteria)null);
         Iterator iterator = dataObject.getRows("AaaRole");
         JSONArray rolesList = new JSONArray();
         responseKeyPair.put("roles", rolesList);

         while (iterator.hasNext()) {
            JSONObject roleJSON = new JSONObject();
            Row row = (Row)iterator.next();
            rolesList.put(roleJSON);
            roleJSON.put("key", row.get("ROLE_ID").toString());
            String role = (String)row.get("NAME");
            String i18role = resourceBundle.getString("ads.delegation.parent." + role);
            roleJSON.put("value", i18role.contains("ads.delegation.") ? role : i18role);
         }

         dataObject = CommonUtil.getPersistence().get(ADSDomainHandler.tableName, (Criteria)null);
         iterator = dataObject.getRows(ADSDomainHandler.tableName);
         JSONArray domainList = new JSONArray();
         responseKeyPair.put("domainList", domainList);

         while (iterator.hasNext()) {
            JSONObject domainJSON = new JSONObject();
            domainList.put(domainJSON);
            Row row = (Row)iterator.next();
            domainJSON.put("ID", row.get("DOMAIN_ID").toString());
            domainJSON.put("VALUE", row.get("DOMAIN_NAME"));
         }

         responseKeyPair.put("productDelegations", productDelegations);
         responseKeyPair.put("AD_USER_SELECTION_LIMIT", TechnicianUtil.getTechnicianAddLimit());
         responseKeyPair.put("PASSWORD_POLICY", TechnicianUtil.getPasswordPolicy(resourceBundle));
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSProducts"));
         selectQuery.addJoin(new Join("ADSProducts", "ADSProductDetails", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(new Join("ADSProducts", "ADSComponentRolesVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(new Join("ADSProducts", "ADSFeatureVersions", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(
            new Join("ADSComponentRolesVsProducts", "ADSComponentRoles", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1)
         );
         selectQuery.addJoin(new Join("ADSProducts", "ADSTechnicianDelegationVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(new Join("ADSProducts", "ADSProductVsLimitedRoleMappings", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(
            new Join("ADSTechnicianDelegationVsProducts", "ADSTechnicianDelegations", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
         );
         selectQuery.addJoin(new Join("ADSProducts", "ADSDelegationTypeVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addJoin(
            new Join("ADSDelegationTypeVsProducts", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1)
         );
         Criteria productcriteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), CommonUtil.getProductId(), 1);
         Criteria featurecriteria = new Criteria(Column.getColumn("ADSFeatureVersions", "FEATURE_NAME"), "CENTRALISED_TECHNICIAN_MANAGEMENT", 0);
         selectQuery.setCriteria(DBUtil.andCriteria(productcriteria, featurecriteria));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         dataObject = CommonUtil.getPersistence().get(selectQuery);
         DataObject technicianDataObject = null;
         if (!params.isEmpty()) {
            isEditRequest = true;
            technicianDataObject = TechnicianUtil.getTechnicianDataObject(params.optLong("TECHNICIAN_ID"));
            Row aaauserRow = technicianDataObject.getFirstRow("AaaUser");
            Row aaaLoginRow = technicianDataObject.getFirstRow("AaaLogin");
            if (technicianDataObject.containsTable("AaaContactInfo")) {
               Row aaaAcontactinfoRow = technicianDataObject.getFirstRow("AaaContactInfo");
               responseKeyPair.put("EMAIL_ID", aaaAcontactinfoRow.get("EMAILID"));
            }

            Row aaaAccountAuthorisedRow = technicianDataObject.getFirstRow("AaaAuthorizedRole");
            responseKeyPair.put("DESCRIPTION", aaauserRow.get("DESCRIPTION"));
            responseKeyPair.put("SELECTED_ROLES", aaaAccountAuthorisedRow.get("ROLE_ID").toString());
            responseKeyPair.put(
               "AUTH_TYPE", aaaLoginRow.get("DOMAINNAME").equals(CommonUtil.getApplicationDomainName()) ? "PRODUCT_AUTHENTICATION" : "AD_AUTHENTICATION"
            );
            responseKeyPair.put("USERNAME", aaaLoginRow.get("NAME"));
            if (!aaaLoginRow.get("DOMAINNAME").equals(CommonUtil.getApplicationDomainName())) {
               responseKeyPair.put("DOMAIN_NAME", aaaLoginRow.get("DOMAINNAME"));
            }

            if (FeatureUtil.isFeatureEnabled("API_EXPOSE")) {
               Long accountId = (Long)technicianDataObject.getFirstRow("AaaAccount").get("ACCOUNT_ID");
               if (ADSAuthTokenHandler.isActiveAuthTokenAvailable(accountId)) {
                  responseKeyPair.put("IS_AUTH_TOKEN_ENABLED", true);
               }
            }
         }

         iterator = dataObject.getRows("ADSProducts");

         while (iterator.hasNext()) {
            Row productRow = (Row)iterator.next();
            Long productId = (Long)productRow.get("PRODUCT_ID");
            String productName = (String)productRow.get("DISPLAY_NAME");
            Criteria productIdcriteria = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 0);
            if (dataObject.getRows("ADSProductDetails", productIdcriteria).hasNext() && TechnicianUtil.isProductSupported(productId)) {
               JSONArray rolesArray = new JSONArray();
               JSONArray selecteddelegationArray = new JSONArray();
               JSONObject productDetails = TechnicianUtil.getProductDelegationDetails(productId);
               Long allDelegationRoleId = null;
               productDetails.put("PRODUCT_NAME", productName);
               String ctmFeature = this.getCTMFeatureType(productId);
               List<String> limitedRoleNames = new ArrayList<>();
               List<String> roleIdList = new ArrayList<>();
               if (ctmFeature != null) {
                  if (ctmFeature.equals("CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED")) {
                     Criteria limitedMappingCriteria = new Criteria(Column.getColumn("ADSProductVsLimitedRoleMappings", "PRODUCT_ID"), productId, 0);
                     Iterator limitedRoleMappingIterator = dataObject.getRows("ADSProductVsLimitedRoleMappings", limitedMappingCriteria);

                     while (limitedRoleMappingIterator.hasNext()) {
                        Row row = (Row)limitedRoleMappingIterator.next();
                        limitedRoleNames.add(row.get("LIMITED_ROLE_NAME").toString());
                     }
                  }

                  Criteria criteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0);
                  Iterator iterator1 = dataObject.getRows("ADSComponentRoles", criteria);
                  productDetails.put("roles", rolesArray);
                  productDetails.put("IS_LOG360_LICENSE", ctmFeature.equals("CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED"));

                  while (iterator1.hasNext()) {
                     Row rolesrow = (Row)iterator1.next();
                     JSONObject roleJSON = new JSONObject();
                     String rolename = (String)rolesrow.get("COMPONENT_ROLE_NAME");
                     if (!ctmFeature.equals("CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED") || limitedRoleNames.contains(rolename)) {
                        String clientValue = resourceBundle.getString("ads.delegation." + rolename);
                        Long roleId = (Long)rolesrow.get("COMPONENT_ROLE_ID");
                        roleJSON.put("ID", roleId.toString());
                        roleIdList.add(roleId.toString());
                        roleJSON.put("SERVER_VALUE", rolename);
                        roleJSON.put("CLIENT_VALUE", clientValue.contains("ads.delegation.") ? rolename : clientValue);
                        if (productDetails.optString("ADMIN_ROLE_FOR_ALL_DELEGATION", "").equals(rolename)) {
                           roleJSON.put("ALL_DELEG", true);
                           allDelegationRoleId = roleId;
                        }

                        rolesArray.put(roleJSON);
                     }
                  }

                  if (!rolesArray.isEmpty()) {
                     productDelegations.put(productDetails);
                     boolean isDelegationEmpty = true;
                     JSONArray delegationIdArray = new JSONArray();
                     JSONArray delegationArray = TechnicianUtil.getProductDelegationParameters(productId);
                     JSONArray roleToMultiDelegArray = new JSONArray();

                     for (Object obj : delegationArray) {
                        JSONObject delegationDetail = (JSONObject)obj;
                        if (delegationDetail.getJSONArray("value").isEmpty() && delegationArray.length() == 1) {
                           productDetails.put(
                              "DELEGATION_INFO",
                              MessageFormat.format(
                                 resourceBundle.getString("ads.centralised_technician.delegation_not_configured"), delegationDetail.getString("key")
                              )
                           );
                        }

                        for (Object obj2 : delegationDetail.getJSONArray("value")) {
                           JSONObject valueJSON = new JSONObject(obj2.toString());
                           valueJSON.put("key", delegationDetail.getString("key"));
                           roleToMultiDelegArray.put(valueJSON);
                           delegationIdArray.put(valueJSON.getString("id"));
                           isDelegationEmpty = false;
                        }
                     }

                     productDetails.put("delegations", delegationArray);
                     if (delegationArray.length() > 1 && isDelegationEmpty) {
                        productDetails.put(
                           "DELEGATION_INFO",
                           MessageFormat.format(resourceBundle.getString("ads.centralised_technician.delegation_not_configured"), "Delegations")
                        );
                     }

                     if (delegationArray.length() > 1
                        && !isDelegationEmpty
                        && productDetails.optString("DELEGATION_TYPE").equals("ROLE_TO_MULTI_TYPE_DELEGATION")) {
                        delegationArray = new JSONArray();
                        JSONObject delegationTypeJSON = new JSONObject();
                        delegationArray.put(delegationTypeJSON);
                        delegationTypeJSON.put("key", "");
                        delegationTypeJSON.put("value", roleToMultiDelegArray);
                        productDetails.put("delegations", delegationArray);
                     }

                     if (isEditRequest) {
                        Criteria productCriteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0);
                        Row technicianVsProductRow = technicianDataObject.getRow("ADSTechnicianVsProducts", productCriteria);
                        if (technicianVsProductRow != null) {
                           productDetails.put("IS_DISABLED", !technicianVsProductRow.get("TECHNICIAN_STATUS").equals("ACTIVE"));
                        }

                        Iterator rolesIterator = technicianDataObject.getRows("ADSTechnicianVsComponentRoles", productCriteria);
                        JSONArray selectedroleArray = new JSONArray();
                        boolean isallDelegationRoleSelected = false;

                        while (rolesIterator.hasNext()) {
                           Row row = (Row)rolesIterator.next();
                           Long roleId = (Long)row.get("COMPONENT_ROLE_ID");
                           selectedroleArray.put(roleId.toString());
                           if (roleId.equals(allDelegationRoleId)) {
                              isallDelegationRoleSelected = true;
                           }
                        }

                        Iterator delegationIterator = technicianDataObject.getRows("ADSTechnicianVsDelegations", productCriteria);
                        JSONArray selecteddelegationtoRoleMapping = new JSONArray();
                        boolean skipDelegationAndRole = false;

                        while (delegationIterator.hasNext()) {
                           Row row = (Row)delegationIterator.next();
                           Long delegationId = (Long)row.get("DELEGATION_ID");
                           if (technicianDataObject.getRow(
                                 "ADSTechnicianDelegationVsProducts",
                                 new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "DELEGATION_ID"), delegationId, 0)
                              )
                              == null) {
                              skipDelegationAndRole = true;
                           } else {
                              selecteddelegationArray.put(delegationId.toString());
                              Iterator delegationsVsRolesIterator = technicianDataObject.getRows("ADSTechnicianDelegationsVsComponentRoles", row);
                              JSONArray rolesarray = new JSONArray();

                              while (delegationsVsRolesIterator.hasNext()) {
                                 Row mappingrow = (Row)delegationsVsRolesIterator.next();
                                 rolesarray.put(mappingrow.get("COMPONENT_ROLE_ID").toString());
                              }

                              JSONObject delegationmapping = new JSONObject();
                              delegationmapping.put("id", delegationId.toString());
                              delegationmapping.put("roles", rolesarray);
                              selecteddelegationtoRoleMapping.put(delegationmapping);
                           }
                        }

                        for (int index = 0; index < selectedroleArray.length() - 1; index++) {
                           if (!roleIdList.contains(selectedroleArray.getString(index))) {
                              selectedroleArray = new JSONArray();
                              productDetails.put("ROLES_NOT_AVAILABLE", true);
                              break;
                           }
                        }

                        if (selectedroleArray.length() > 0
                           && selecteddelegationtoRoleMapping.length() == 0
                           && productDetails.getString("DELEGATION_TYPE").equals("ROLE_TO_DELEGATION")) {
                           for (Object delegationId : delegationIdArray) {
                              JSONObject delegationmapping = new JSONObject();
                              delegationmapping.put("id", delegationId.toString());
                              delegationmapping.put("roles", selectedroleArray);
                              selecteddelegationtoRoleMapping.put(delegationmapping);
                           }
                        }

                        if (selectedroleArray.length() > 0 && (!skipDelegationAndRole || selecteddelegationArray.length() != 0)) {
                           productDetails.put("SELECTED_ROLES", selectedroleArray);
                           productDetails.put("SELECTED_DELEGATIONS", delegationIdArray);
                        }

                        if (selecteddelegationArray.length() > 0 && !isallDelegationRoleSelected) {
                           productDetails.put("SELECTED_DELEGATIONS", selecteddelegationArray);
                        }

                        if (selecteddelegationtoRoleMapping.length() > 0) {
                           productDetails.put("SELECTED_DELEGATION_VS_ROLES", selecteddelegationtoRoleMapping);
                        }
                     }
                  }
               }
            }
         }

         responseKeyPair.put("IS_NO_PRODUCT_SUPPORTED", productDelegations.length() == 0 && dataObject.containsTable("ADSProductDetails"));
         handlerResponse.put("RESPONSE_KEY_PAIR", responseKeyPair);
      } catch (Exception var45) {
         logger.log(Level.SEVERE, "Exception in getting technician details", (Throwable)var45);
      }

      return handlerResponse;
   }

   private String getCTMFeatureType(Long productId) {
      if (FeatureUtil.getFeatureDetails(productId, "CENTRALISED_TECHNICIAN_MANAGEMENT").optBoolean("IS_ENABLED")) {
         return "CENTRALISED_TECHNICIAN_MANAGEMENT";
      } else {
         return FeatureUtil.getFeatureDetails(productId, "CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED").optBoolean("IS_ENABLED")
            ? "CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED"
            : null;
      }
   }

   private void setApiProperties(
      Properties apiProperties,
      JSONArray userDetails,
      Long productId,
      JSONObject roleDetails,
      JSONObject delegationDetails,
      HashMap productDelegationDetails,
      boolean isAllDelegationSelected,
      boolean isADUser,
      String password,
      String emailId,
      Locale locale
   ) throws JSONException, DataAccessException {
      Iterator roleIterator = roleDetails.keys();
      HashSet<Long> roleIds = new HashSet<>();
      JSONArray roleNames = new JSONArray();
      boolean isSelectAllDelegation = TechnicianUtil.isSelectAllDelegationTypeProduct(productId) && isAllDelegationSelected;
      String allDelegationRoleName = TechnicianUtil.getAllDelegationRoleName(productId);

      while (roleIterator.hasNext()) {
         String id = (String)roleIterator.next();
         roleIds.add(Long.valueOf(id));
         String roleName = (String)roleDetails.get(id);
         if (roleName.equals(allDelegationRoleName)) {
            isSelectAllDelegation = true;
         }

         roleNames.put(roleName);
      }

      HashSet<Long> delegationIds = new HashSet<>();
      HashMap delegationroleMapping = new HashMap();
      new JSONArray();
      Iterator delegationIterator = delegationDetails.keys();

      while (delegationIterator.hasNext()) {
         String delegationType = (String)delegationIterator.next();
         JSONArray delegationEntry = delegationDetails.getJSONArray(delegationType);

         for (int i = 0; i < delegationEntry.length(); i++) {
            JSONObject delegationJSON = delegationEntry.getJSONObject(i);
            Long delegationId = delegationJSON.getLong("id");
            if (!isSelectAllDelegation) {
               delegationIds.add(delegationId);
            }

            if (delegationJSON.has("delegatedRoles")) {
               JSONArray delegatedRoles = delegationJSON.getJSONArray("delegatedRoles");
               JSONArray delegatedroleNames = new JSONArray();
               HashSet<Long> delegatedroleIds = new HashSet<>();

               for (int k = 0; k < delegatedRoles.length(); k++) {
                  Long roleId = Long.parseLong(delegatedRoles.getString(k));
                  delegatedroleNames.put(roleDetails.get(delegatedRoles.getString(k)));
                  delegatedroleIds.add(roleId);
               }

               delegationJSON.put("delegatedRoleNames", delegatedroleNames);
               delegationroleMapping.put(delegationId, delegatedroleIds);
            }
         }
      }

      apiProperties.put("delegations", URLEncoder.encode(delegationDetails.toString()));
      apiProperties.put("roles", URLEncoder.encode(roleNames.toString()));
      apiProperties.put("userDetails", URLEncoder.encode(userDetails.toString()));
      apiProperties.put("locale", locale);
      if (!isADUser) {
         apiProperties.put("PASSWORD", URLEncoder.encode(password));
         if (emailId != null) {
            apiProperties.put("emailId", URLEncoder.encode(emailId));
         }
      }

      HashMap delegationroleDetails = new HashMap();
      delegationroleDetails.put("roles", roleIds);
      delegationroleDetails.put("delegations", delegationIds);
      delegationroleDetails.put("roleVsdelegationmap", delegationroleMapping);
      productDelegationDetails.put(productId, delegationroleDetails);
   }

   public void postAPIHandling(
      JSONArray userDetails,
      HashMap productDelegationDetails,
      JSONArray productsArray,
      ArrayList failedProductsList,
      Long authorisedRoleId,
      String password,
      String emailId,
      String description
   ) throws JSONException, PasswordException, DataAccessException {
      for (int i = 0; i < userDetails.length(); i++) {
         JSONObject userObject = userDetails.optJSONObject(i);
         String domainName = userObject.optString("domainName");
         JSONArray userList = userObject.optJSONArray("userList");
         ArrayList failedProductList = (ArrayList)userObject.opt("failedProductList");

         for (int j = 0; j < userList.length(); j++) {
            String userName = userList.getString(j);
            JSONArray failedProductsArray = userObject.optJSONArray("failedUserDetails");
            JSONObject failedDetails = JSONUtil.getJSONObject(failedProductsArray, "userName", userName);
            HashSet failedProductsSet = failedDetails == null ? null : (HashSet)failedDetails.opt("failedProductList");
            addOrUpdateCentralisedTechnician(
               userName, domainName, productDelegationDetails, failedProductsSet, authorisedRoleId, password, emailId, description
            );
         }
      }

      if (productsArray.length() > 0) {
         deleteCentralisedTechnician(userDetails, null, null, productsArray, failedProductsList, Boolean.FALSE);
      }
   }

   public void handleAPIResponseArray(
      JSONObject productResponseDetails,
      JSONArray userDetails,
      HashMap productDelegationDetails,
      JSONObject responseJSON,
      ArrayList failedProductsList,
      ADSResourceBundle resourceBundle
   ) {
      Iterator<String> productIterator = productResponseDetails.keys();

      while (productIterator.hasNext()) {
         String productName = productIterator.next();
         Long productId = CommonUtil.getProductId(productName);
         JSONObject productResponse = productResponseDetails.getJSONObject(productName);
         this.handleApiResponse(
            productId, productResponse.getJSONObject("RESPONSE"), userDetails, productDelegationDetails, responseJSON, failedProductsList, resourceBundle
         );
      }
   }

   public synchronized void handleApiResponse(
      Long productId,
      JSONObject apiResponse,
      JSONArray userList,
      HashMap productDelegationDetails,
      JSONObject responseJSON,
      ArrayList failedProductsArray,
      ADSResourceBundle resourceBundle
   ) {
      try {
         if (!apiResponse.isEmpty() && (!apiResponse.has("ERROR_CODE") && apiResponse.has("MESSAGE") || apiResponse.optString("STATUS").equals("SUCCESS"))) {
            if (apiResponse.has("MESSAGE") && !apiResponse.optString("STATUS").equals("SUCCESS") && apiResponse.has("MESSAGE")) {
               JSONArray ErrorMessageArray = apiResponse.optJSONArray("MESSAGE");

               for (int k = 0; k < ErrorMessageArray.length(); k++) {
                  JSONObject errorJSON = ErrorMessageArray.getJSONObject(k);
                  String domainName = errorJSON.optString("domainName");
                  JSONArray userErrorMessageArray = errorJSON.optJSONArray("MESSAGE");
                  JSONObject userDetails = JSONUtil.getJSONObject(userList, "domainName", domainName);
                  JSONArray failedUserDetailsArray = userDetails.optJSONArray("failedUserDetails");
                  JSONArray failedproductDetailsArray = new JSONArray();
                  if (failedUserDetailsArray == null) {
                     failedUserDetailsArray = new JSONArray();
                     userDetails.put("failedUserDetails", failedUserDetailsArray);
                  }

                  for (int i = 0; i < userErrorMessageArray.length(); i++) {
                     JSONObject userJSON = userErrorMessageArray.getJSONObject(i);
                     new JSONObject();
                     String userName = userJSON.optString("userName");
                     JSONObject failedUserObject = JSONUtil.getJSONObject(failedUserDetailsArray, "userName", userName);
                     HashSet failedProductsList;
                     if (failedUserObject == null) {
                        failedUserObject = new JSONObject();
                        failedUserObject.put("userName", userName);
                        failedUserObject.put("details", failedproductDetailsArray);
                        failedProductsList = new HashSet();
                        failedUserObject.put("failedProductList", failedProductsList);
                        failedUserDetailsArray.put(failedUserObject);
                     } else {
                        failedproductDetailsArray = failedUserObject.optJSONArray("details");
                        failedProductsList = (HashSet)failedUserObject.opt("failedProductList");
                     }

                     JSONObject failureStatus = new JSONObject();
                     failureStatus.put("PRODUCT_ID", productId);
                     failureStatus.put("MESSAGE", userJSON.optString("MESSAGE"));
                     failedProductsList.add(productId);
                     String errorCode = userJSON.optString("ERROR_CODE", "HDT003");
                     String errorMessage = userJSON.optString("MESSAGE", null);
                     errorMessage = TechnicianUtil.getErrorMessage(errorCode, errorMessage, resourceBundle);
                     setErrorResponse(responseJSON, CommonUtil.getProductDisplayName(productId), userName, errorMessage);
                     failedproductDetailsArray.put(failureStatus);
                  }
               }
            }
         } else {
            failedProductsArray.add(productId);
            if (productDelegationDetails != null) {
               productDelegationDetails.remove(productId);
            }

            String errorMessage = resourceBundle.getString("ads.centralised_technician.connection_error");
            if (!apiResponse.isEmpty()) {
               String errorCode = apiResponse.optString("ERROR_CODE", "HDT003");
               errorMessage = apiResponse.optString("MESSAGE", null);
               errorMessage = TechnicianUtil.getErrorMessage(errorCode, errorMessage, resourceBundle);
            }

            String userName = resourceBundle.getString("ads.centralised_technician.error.all_technician_message");
            if (userList.length() == 1 && userList.getJSONObject(0).getJSONArray("userList").length() == 1) {
               userName = userList.getJSONObject(0).getJSONArray("userList").getString(0);
            }

            setErrorResponse(responseJSON, CommonUtil.getProductDisplayName(productId), userName, errorMessage);
         }
      } catch (Exception var25) {
         failedProductsArray.add(productId);
         if (productDelegationDetails != null) {
            productDelegationDetails.remove(productId);
         }

         setErrorResponse(
            responseJSON,
            CommonUtil.getProductDisplayName(productId),
            resourceBundle.getString("ads.centralised_technician.error.all_technician_message"),
            resourceBundle.getString("ads.centralised_technician.connection_error")
         );
      }
   }

   private static void setErrorResponse(JSONObject response, String productName, String userName, String errorMessage) {
      try {
         HashMap<String, HashMap<String, String>> errorStatusMap;
         if (response.has("ROWS")) {
            errorStatusMap = (HashMap<String, HashMap<String, String>>)response.get("ROWS");
         } else {
            errorStatusMap = new HashMap<>();
            response.put("ROWS", errorStatusMap);
         }

         if (errorStatusMap.containsKey(userName)) {
            errorStatusMap.get(userName).put(productName, errorMessage);
         } else {
            HashMap map = new HashMap();
            map.put(productName, errorMessage);
            errorStatusMap.put(userName, map);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occured while setting error message", (Throwable)var6);
      }
   }

   public static void addCentralisedTechniciantoParentProduct(
      JSONArray userDetails, HashMap productDelegationDetails, Long roleId, String password, String emailId, String description, JSONObject response
   ) throws PasswordException, DataAccessException {
      for (int i = 0; i < userDetails.length(); i++) {
         JSONObject userObject = userDetails.optJSONObject(i);
         String domainName = userObject.optString("domainName");
         JSONArray userList = userObject.optJSONArray("userList");

         for (int j = 0; j < userList.length(); j++) {
            String userName = userList.getString(j);
            JSONArray failedProductsArray = userObject.optJSONArray("failedUserDetails");
            JSONObject failedDetails = JSONUtil.getJSONObject(failedProductsArray, "userName", userName);
            HashSet failedProductsSet = null;
            if (failedDetails != null) {
               failedProductsSet = (HashSet)failedDetails.opt("failedProductList");
               response.put("STATUS_CODE", 65535);
            }

            logger.log(
               Level.SEVERE,
               " Techncian addition request  - "
                  + userName
                  + " "
                  + domainName
                  + " productdelegations "
                  + productDelegationDetails.toString()
                  + " failed products "
                  + (failedProductsSet != null ? failedProductsSet.toString() : "")
            );
            addOrUpdateCentralisedTechnician(userName, domainName, productDelegationDetails, failedProductsSet, roleId, password, emailId, description);
         }
      }
   }

   public static void addOrUpdateCentralisedTechnician(
      int operation,
      String userName,
      String domainName,
      JSONObject delegationDetails,
      JSONArray roleDetails,
      Long productId,
      boolean isproductUser,
      String userStatus
   ) throws Exception {
      boolean isUserExists = true;
      Object userId = null;
      if (isproductUser && operation != 1) {
         domainName = CommonUtil.getApplicationDomainName();
      } else {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
      }

      if (domainName == null) {
         logger.log(Level.INFO, "Domain not available so skipping technician addition for : {0} {1} ", new Object[]{userName, domainName});
      } else {
         if (TechnicianUtil.canSyncTechnician(userName, domainName, delegationDetails, roleDetails, productId)) {
            DataObject dataObject = TechnicianUtil.getCentralisedTechnicianDO(userName, domainName);
            if (dataObject.isEmpty()) {
               if (isproductUser) {
                  logger.log(Level.INFO, " Product user addition sync restricted : {0} {1} ", new Object[]{userName, domainName});
                  return;
               }

               isUserExists = false;
               dataObject = new WritableDataObject();
               userId = TechnicianHandler.adduserDetails(userName, domainName, (WritableDataObject)dataObject);
            }

            Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0);
            Row productTechnicianRow = dataObject.getRow("ADSTechnicianVsProducts", criteria);
            Object productUserId;
            if (productTechnicianRow != null) {
               productUserId = productTechnicianRow.get("TECHNICIAN_ID");
               productTechnicianRow.set("TECHNICIAN_STATUS", userStatus);
            } else {
               userId = userId == null ? (Long)dataObject.getFirstRow("AaaLogin").get("USER_ID") : userId;
               Row technicianVsProductRow = new Row("ADSTechnicianVsProducts");
               technicianVsProductRow.set("USER_ID", userId);
               technicianVsProductRow.set("PRODUCT_ID", productId);
               technicianVsProductRow.set("TECHNICIAN_STATUS", userStatus);
               dataObject.addRow(technicianVsProductRow);
               productUserId = technicianVsProductRow.get("TECHNICIAN_ID");
            }

            if (roleDetails != null && roleDetails.length() > 0) {
               TechnicianHandler.addProductTechnicianToRoleMapping(dataObject, roleDetails, productUserId, productId);
               if (delegationDetails != null && delegationDetails.length() > 0) {
                  TechnicianHandler.addProductTechnicianToDelegationMapping(dataObject, delegationDetails, productUserId, productId);
               }
            } else if (delegationDetails != null) {
               TechnicianHandler.addProductTechnicianDelagationandRolesMapping(dataObject, delegationDetails, productId, productUserId, !isUserExists);
            }

            if (!isUserExists) {
               AuthUtil.createUserAccount(dataObject);
            } else {
               CommonUtil.getPersistence().update(dataObject);
            }
         }
      }
   }

   public static void addOrUpdateCentralisedTechnician(
      String userName,
      String domainName,
      HashMap delegationDetails,
      HashSet failedProductList,
      Long autherisedRoleId,
      String password,
      String emailId,
      String description
   ) throws DataAccessException, PasswordException, JSONException {
      Long productId = null;
      boolean isNewuser = false;
      Object userId = null;
      if (domainName.equals("PRODUCT_AUTHENTICATION")) {
         domainName = CommonUtil.getApplicationDomainName();
      }

      DataObject dataObject = TechnicianUtil.getCentralisedTechnicianDO(userName, domainName);
      if (dataObject.isEmpty()) {
         isNewuser = true;
         dataObject = new WritableDataObject();
         userId = TechnicianHandler.adduserDetails(userName, domainName, (WritableDataObject)dataObject, autherisedRoleId, password, emailId, description);
      } else {
         TechnicianHandler.updateTechnicianDO(userName, domainName, autherisedRoleId, password, emailId, description, dataObject);
      }

      for (Long var31 : delegationDetails.keySet()) {
         if (failedProductList == null || !failedProductList.contains(var31)) {
            HashMap details = (HashMap)delegationDetails.get(var31);
            HashSet<Long> roleIds = new HashSet<>((HashSet)details.get("roles"));
            HashSet<Long> delegationIds = new HashSet<>((HashSet)details.get("delegations"));
            HashMap delegationRoleMap = new HashMap((HashMap)details.get("roleVsdelegationmap"));
            Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), var31, 0);
            Row productTechnicianRow = dataObject.getRow("ADSTechnicianVsProducts", criteria);
            Object productUserId;
            if (productTechnicianRow != null) {
               productUserId = productTechnicianRow.get("TECHNICIAN_ID");
            } else {
               userId = userId == null ? (Long)dataObject.getFirstRow("AaaLogin").get("USER_ID") : userId;
               Row technicianVsProductRow = new Row("ADSTechnicianVsProducts");
               technicianVsProductRow.set("USER_ID", userId);
               technicianVsProductRow.set("PRODUCT_ID", var31);
               technicianVsProductRow.set("TECHNICIAN_STATUS", "ACTIVE");
               dataObject.addRow(technicianVsProductRow);
               productUserId = technicianVsProductRow.get("TECHNICIAN_ID");
            }

            Criteria rolescriteria = new Criteria(Column.getColumn("ADSTechnicianVsComponentRoles", "TECHNICIAN_ID"), productUserId, 0);
            Criteria delegationcriteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0);
            Iterator roleIterator = dataObject.getRows("ADSTechnicianVsComponentRoles", rolescriteria);

            while (roleIterator.hasNext()) {
               Row row = (Row)roleIterator.next();
               Long roleId = (Long)row.get("COMPONENT_ROLE_ID");
               if (!roleIds.contains(row.get("COMPONENT_ROLE_ID"))) {
                  dataObject.deleteRow(row);
               } else {
                  roleIds.remove(roleId);
               }
            }

            Iterator delegationIterator = dataObject.getRows("ADSTechnicianVsDelegations", delegationcriteria);

            while (delegationIterator.hasNext()) {
               Row row = (Row)delegationIterator.next();
               Long delegationId = (Long)row.get("DELEGATION_ID");
               if (!delegationIds.contains(delegationId)) {
                  dataObject.deleteRow(row);
               } else if (delegationRoleMap.containsKey(delegationId)) {
                  HashSet roleIdSet = (HashSet)delegationRoleMap.get(delegationId);
                  Criteria delegationvsRoleCriteria = new Criteria(
                     Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "TECHNICIAN_VS_DELEGATION_ID"), row.get("TECHNICIAN_VS_DELEGATION_ID"), 0
                  );
                  Iterator delegationvsRoleIterator = dataObject.getRows("ADSTechnicianDelegationsVsComponentRoles", delegationvsRoleCriteria);

                  while (delegationvsRoleIterator.hasNext()) {
                     Row delegationVsRoleRow = (Row)delegationvsRoleIterator.next();
                     Long roleId = (Long)delegationVsRoleRow.get("COMPONENT_ROLE_ID");
                     if (!roleIdSet.contains(roleId)) {
                        dataObject.deleteRow(delegationVsRoleRow);
                     } else {
                        roleIdSet.remove(roleId);
                     }
                  }
               } else {
                  delegationIds.remove(delegationId);
               }
            }

            for (Long roleID : roleIds) {
               Row technicianVsRolestRow = new Row("ADSTechnicianVsComponentRoles");
               technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
               technicianVsRolestRow.set("COMPONENT_ROLE_ID", roleID);
               dataObject.addRow(technicianVsRolestRow);
            }

            for (Long delegationId : delegationIds) {
               Row technicianVsRolestRow = new Row("ADSTechnicianVsDelegations");
               technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
               technicianVsRolestRow.set("DELEGATION_ID", delegationId);
               criteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0);
               criteria = criteria.and(new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "DELEGATION_ID"), delegationId, 0));
               Row existingRow = dataObject.getRow("ADSTechnicianVsDelegations", criteria);
               if (existingRow == null) {
                  dataObject.addRow(technicianVsRolestRow);
               } else {
                  technicianVsRolestRow = existingRow;
               }

               if (delegationRoleMap.size() > 0) {
                  for (Long roleId : (HashSet)delegationRoleMap.get(delegationId)) {
                     Row technicianDelegationVsRolestRow = new Row("ADSTechnicianDelegationsVsComponentRoles");
                     technicianDelegationVsRolestRow.set("TECHNICIAN_VS_DELEGATION_ID", technicianVsRolestRow.get("TECHNICIAN_VS_DELEGATION_ID"));
                     technicianDelegationVsRolestRow.set("COMPONENT_ROLE_ID", roleId);
                     dataObject.addRow(technicianDelegationVsRolestRow);
                  }
               }
            }
         }
      }

      if (isNewuser) {
         AuthUtil.createUserAccount(dataObject);
      } else {
         CommonUtil.getPersistence().update(dataObject);
         TechnicianUtil.clearDelegationCache((Long)userId);
      }
   }

   public static void updateCentralisedTechnicianStatus(
      String action, Long selectedProductId, Long[] technicianIdArray, boolean iscomponentProductFailed, JSONArray userDetails, ArrayList failedProductsList
   ) throws DataAccessException {
      if (selectedProductId != null && !selectedProductId.equals(CommonUtil.getProductId()) && !iscomponentProductFailed) {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSTechnicianVsProducts");
         updateQuery.setUpdateColumn("TECHNICIAN_STATUS", action);
         Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "USER_ID"), technicianIdArray, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), selectedProductId, 0));
         updateQuery.setCriteria(criteria);
         CommonUtil.getPersistence().update(updateQuery);
      } else if (selectedProductId != null && selectedProductId.equals(CommonUtil.getProductId())) {
         TechnicianHandler.updateTechnicianStatus(action, technicianIdArray);
      } else if (selectedProductId == null) {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         selectQuery.addJoin(new Join("AaaLogin", "ADSTechnicianVsProducts", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
         selectQuery.addJoin(new Join("AaaLogin", "AaaUserStatus", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
         selectQuery.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
         selectQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "USER_ID"), technicianIdArray, 8));
         selectQuery.addSelectColumn(Column.getColumn("AaaUserStatus", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianVsProducts", "*"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);

         for (int i = 0; i < userDetails.length(); i++) {
            String domainName = userDetails.getJSONObject(i).getString("domainName");
            if (domainName.equals("PRODUCT_AUTHENTICATION")) {
               domainName = CommonUtil.getApplicationDomainName();
            }

            Iterator iterator = dataObject.getRows("ADSTechnicianVsProducts", new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));

            while (iterator.hasNext()) {
               Row adsTechnicianVsProductRow = (Row)iterator.next();
               Long productId = (Long)adsTechnicianVsProductRow.get("PRODUCT_ID");
               Row aaaLoginRow = dataObject.getRow("AaaLogin", adsTechnicianVsProductRow);
               String userName = (String)aaaLoginRow.get("NAME");
               JSONArray faileduserDetails = userDetails.optJSONObject(i).optJSONArray("failedUserDetails");
               JSONObject failedProductDetails = JSONUtil.getJSONObject(faileduserDetails, "userName", userName);
               HashSet failedProductsSet = failedProductDetails == null ? null : (HashSet)failedProductDetails.opt("failedProductList");
               if (!failedProductsList.contains(productId) && (failedProductsSet == null || !failedProductsSet.contains(productId))) {
                  adsTechnicianVsProductRow.set("TECHNICIAN_STATUS", action);
               }

               dataObject.updateRow(adsTechnicianVsProductRow);
            }

            iterator = dataObject.getRows("AaaUserStatus");

            while (iterator.hasNext()) {
               Row aaauserstatusRow = (Row)iterator.next();
               aaauserstatusRow.set("STATUS", action);
               dataObject.updateRow(aaauserstatusRow);
            }

            if (action.equals(2L) && FeatureUtil.isFeatureEnabled("API_EXPOSE")) {
               iterator = dataObject.getRows("AaaAccount");

               while (iterator.hasNext()) {
                  Row aaaAccountRow = (Row)iterator.next();
                  Long accountId = (Long)aaaAccountRow.get("ACCOUNT_ID");
                  ADSAuthTokenHandler.revokeAccountTokens(accountId);
               }
            }
         }

         CommonUtil.getPersistence().update(dataObject);
         if (action.equals(2L)) {
            TechnicianUtil.inValidateAllActiveSessions(technicianIdArray);
         }
      }
   }

   public static void deleteCentralisedTechnician(
      JSONArray userArray,
      HashMap<String, HashSet> userNameVsProductSet,
      Object[] userIDList,
      JSONArray productArray,
      ArrayList apifailedProductList,
      boolean deleteParentUser
   ) throws DataAccessException, JSONException {
      Criteria parentProductUserCriteria = null;
      if (userIDList != null && userIDList.length > 0) {
         parentProductUserCriteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userIDList, 8);
      }

      boolean isdeleteAllMapping = true;
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTechnicianVsProducts");
      deleteQuery.addJoin(new Join("ADSTechnicianVsProducts", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      deleteQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      Criteria criteria = null;
      Criteria aaauserCriteria = null;

      for (int i = 0; i < userArray.length(); i++) {
         JSONObject userObject = userArray.optJSONObject(i);
         String domainName = userObject.optString("domainName");
         if (domainName.equals("PRODUCT_AUTHENTICATION")) {
            domainName = CommonUtil.getApplicationDomainName();
         }

         JSONArray userList = userObject.optJSONArray("userList");
         JSONArray failedUserDetails = userObject.optJSONArray("failedUserDetails");
         Criteria domainCriteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         Criteria userListCriteria = null;

         for (int j = 0; j < userList.length(); j++) {
            String userName = userList.getString(j);
            JSONArray failedProductsArray = userObject.optJSONArray("failedUserDetails");
            JSONObject failedDetails = JSONUtil.getJSONObject(failedProductsArray, "userName", userName);
            HashSet failedProductArray = failedDetails == null ? new HashSet() : (HashSet)failedDetails.opt("failedProductList");
            boolean isFailed = false;

            for (int k = 0; k < apifailedProductList.size() && userNameVsProductSet != null; k++) {
               if (userNameVsProductSet.get(userName).contains(apifailedProductList.get(k))) {
                  isFailed = true;
                  break;
               }
            }

            if ((failedUserDetails == null || failedProductArray.size() <= 0) && (!isFailed || apifailedProductList.size() <= 0) && deleteParentUser) {
               if (userListCriteria == null) {
                  userListCriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
               } else {
                  userListCriteria = DBUtil.orCriteria(userListCriteria, new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0));
               }
            } else {
               isdeleteAllMapping = false;
               Criteria newcriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
               newcriteria = DBUtil.andCriteria(newcriteria, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
               if (failedUserDetails != null && failedProductArray.size() > 0) {
                  newcriteria = DBUtil.andCriteria(
                     newcriteria, new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), failedProductArray.toArray(), 9)
                  );
               }

               if (apifailedProductList.size() > 0) {
                  newcriteria = DBUtil.andCriteria(
                     newcriteria, new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), apifailedProductList.toArray(), 9)
                  );
               }

               if (productArray != null) {
                  newcriteria = DBUtil.andCriteria(
                     newcriteria, new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), JSONUtil.toLongArray(productArray), 8)
                  );
               }

               criteria = criteria == null ? newcriteria : DBUtil.orCriteria(criteria, newcriteria);
            }

            TechnicianUtil.clearDelegationCache(AuthUtil.getUserId(userName, domainName));
         }

         if (userListCriteria != null) {
            userListCriteria = DBUtil.andCriteria(userListCriteria, domainCriteria);
            if (aaauserCriteria == null) {
               aaauserCriteria = userListCriteria;
            } else {
               aaauserCriteria = DBUtil.orCriteria(aaauserCriteria, userListCriteria);
            }
         }
      }

      if (!isdeleteAllMapping) {
         deleteQuery.setCriteria(criteria);
         CommonUtil.getPersistence().delete(deleteQuery);
      }

      if (aaauserCriteria != null && deleteParentUser) {
         deleteQuery = new DeleteQueryImpl("AaaUser");
         deleteQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
         if (parentProductUserCriteria != null) {
            aaauserCriteria = DBUtil.orCriteria(aaauserCriteria, parentProductUserCriteria);
         }

         deleteQuery.setCriteria(aaauserCriteria);
         criteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userIDList, 8);
         criteria = DBUtil.orCriteria(criteria, aaauserCriteria);
         ADSTwoFactorHandler.deleteUserEnrollment(criteria);
         CommonUtil.getPersistence().delete(deleteQuery);
         TechnicianUtil.removeAdminUserIdFromList(userIDList);
      } else if (parentProductUserCriteria != null) {
         criteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userIDList, 8);
         ADSTwoFactorHandler.deleteUserEnrollment(criteria);
         CommonUtil.getPersistence().delete(parentProductUserCriteria);
         TechnicianUtil.removeAdminUserIdFromList(userIDList);
      }
   }

   public static void deleteCentralisedTechnicianDetails(Long productId) {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0));
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0));
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), productId, 0));
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTechnicianDelegations");
         deleteQuery.addJoin(
            new Join("ADSTechnicianDelegations", "ADSTechnicianDelegationVsProducts", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
         );
         Criteria productCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), null, 0);
         deleteQuery.setCriteria(productCriteria);
         CommonUtil.getPersistence().delete(deleteQuery);
         deleteQuery = new DeleteQueryImpl("ADSComponentRoles");
         deleteQuery.addJoin(
            new Join("ADSComponentRoles", "ADSComponentRolesVsProducts", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1)
         );
         productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), null, 0);
         deleteQuery.setCriteria(productCriteria);
         CommonUtil.getPersistence().delete(deleteQuery);
         TechnicianUtil.clearDelegationCache();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occured while deleting centralised technician details from db", (Throwable)var3);
      }
   }
}
