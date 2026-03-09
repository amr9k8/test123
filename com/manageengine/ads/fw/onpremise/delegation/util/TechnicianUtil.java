package com.manageengine.ads.fw.onpremise.delegation.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.delegation.CentralisedTechnicianInterface;
import com.manageengine.ads.fw.onpremise.delegation.TechnicianHandler;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TechnicianUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static long adminUserID;
   private static Long adminUserRoleID;
   private static HashMap<Long, HashMap> productDelegationDetailsMap = null;
   private static HashSet<Long> adminUserIds = new HashSet<>();
   private static HashMap<Long, ArrayList<Long>> userDelegatedDetails = new HashMap<>();

   private static SelectQuery getTechnicianSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
      selectQuery.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      selectQuery.addJoin(new Join("AaaAccount", "AaaAccOwnerProfile", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      selectQuery.addJoin(new Join("AaaUser", "AaaUserContactInfo", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("AaaUserContactInfo", "AaaContactInfo", new String[]{"CONTACTINFO_ID"}, new String[]{"CONTACTINFO_ID"}, 1));
      return selectQuery;
   }

   public static DataObject getCentralisedTechnicianDO(String userName, String domainName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0, false);
      criteria = DBUtil.andCriteria(criteria, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
      SelectQuery selectQuery = getTechnicianSelectQuery();
      selectQuery.addJoin(new Join("AaaLogin", "ADSTechnicianVsProducts", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsComponentRoles", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsDelegations", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSTechnicianVsDelegations",
            "ADSTechnicianDelegationsVsComponentRoles",
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            1
         )
      );
      selectQuery.addJoin(
         new Join("ADSTechnicianVsComponentRoles", "ADSComponentRoles", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1)
      );
      selectQuery.addJoin(new Join("ADSTechnicianVsDelegations", "ADSTechnicianDelegations", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianDelegations", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static DataObject getTechnicianDO(String userName, String domainName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0, false);
      criteria = DBUtil.andCriteria(criteria, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
      SelectQuery selectQuery = getTechnicianSelectQuery();
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   private static void initProductDelegationDetails() throws DataAccessException {
      productDelegationDetailsMap = new HashMap<>();
      DataObject dataObject = CommonUtil.getPersistence().get("ADSProductDelegationDetails", (Criteria)null);
      Iterator iterator = dataObject.getRows("ADSProductDelegationDetails");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         Long productID = (Long)row.get("PRODUCT_ID");
         HashMap delegationDetails = new HashMap();
         delegationDetails.put("AD_AUTHENTICATION", row.get("IS_AD_AUTHENTICATION_AVAILABLE"));
         delegationDetails.put("PRODUCT_AUTHENTICATION", row.get("IS_PRODUCT_AUTHENTICATION_AVAILABLE"));
         delegationDetails.put("IS_MULTI_ROLE_SELECTION", row.get("IS_MULTI_ROLE_SELECTION"));
         delegationDetails.put("SELECT_ALL_DELEGATION_AVAILABLE", row.get("SELECT_ALL_DELEGATION_AVAILABLE"));
         String allDomainRoleName = (String)row.get("ADMIN_ROLE_FOR_ALL_DELEGATION");
         delegationDetails.put("ADMIN_ROLE_FOR_ALL_DELEGATION", allDomainRoleName == null ? "" : allDomainRoleName);
         delegationDetails.put("DELEGATION_TYPE", row.get("DELEGATION_TYPE"));
         productDelegationDetailsMap.put(productID, delegationDetails);
      }
   }

   public static JSONObject getProductDelegationDetails(Long productId) throws JSONException, DataAccessException {
      if (productDelegationDetailsMap == null || productDelegationDetailsMap.size() == 0) {
         initProductDelegationDetails();
      }

      JSONObject productDelegationDetails = new JSONObject(productDelegationDetailsMap.get(productId));
      productDelegationDetails.put("PRODUCT_ID", productId);
      return productDelegationDetails;
   }

   public static ArrayList<Long> getProductAuthenticationAvailableProducts() throws DataAccessException {
      ArrayList<Long> supportedProductsList = new ArrayList<>();
      if (productDelegationDetailsMap == null || productDelegationDetailsMap.size() == 0) {
         initProductDelegationDetails();
      }

      for (Long productId : productDelegationDetailsMap.keySet()) {
         if (new JSONObject(productDelegationDetailsMap.get(productId)).getBoolean("PRODUCT_AUTHENTICATION")) {
            supportedProductsList.add(productId);
         }
      }

      return supportedProductsList;
   }

   public static boolean isTechnicianDelegationSyncModule(String publisherProductTagName, String moduleName) {
      boolean isTechnicianDelegationSyncModule = false;

      try {
         Long productId = CommonUtil.getProductIdByTagName(publisherProductTagName);
         HashMap productSyncDetails = TechnicianHandler.getDelegationSyncModuleDetails().get(productId);
         if (productSyncDetails != null && productSyncDetails.containsKey(moduleName)) {
            isTechnicianDelegationSyncModule = true;
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in checking technician sync module");
      }

      return isTechnicianDelegationSyncModule;
   }

   public static void formatClientErrorResponse(JSONObject response) throws JSONException {
      HashMap<String, HashMap<String, String>> errorStatusMap = (HashMap<String, HashMap<String, String>>)response.get("ROWS");
      JSONArray rows = new JSONArray();
      response.put("ROWS", rows);

      for (String userName : errorStatusMap.keySet()) {
         if (userName != null) {
            HashMap<String, String> productErrorMap = errorStatusMap.get(userName);
            int count = 1;
            JSONArray firstCell = new JSONArray();

            for (String productName : productErrorMap.keySet()) {
               JSONArray cells = firstCell.length() == 0 ? firstCell : new JSONArray();
               rows.put(new JSONObject().put("CELLS", cells));
               if (count == 1) {
                  JSONObject jsonObject = new JSONObject();
                  jsonObject.put("NAME", userName == null ? "-" : userName);
                  cells.put(jsonObject);
               }

               firstCell.getJSONObject(0).put("ROW", count++);
               JSONObject jsonObject = new JSONObject();
               jsonObject.put("NAME", productName);
               cells.put(jsonObject);
               jsonObject = new JSONObject();
               jsonObject.put("NAME", productErrorMap.get(productName));
               cells.put(jsonObject);
            }
         }
      }

      if (errorStatusMap.containsKey(null)) {
         HashMap<String, String> productErrorMap = errorStatusMap.get(null);
         int count = 1;
         JSONArray firstCell = new JSONArray();

         for (String productName : productErrorMap.keySet()) {
            JSONArray cells = firstCell.length() == 0 ? firstCell : new JSONArray();
            rows.put(new JSONObject().put("CELLS", cells));
            if (count == 1) {
               JSONObject jsonObject = new JSONObject();
               jsonObject.put("NAME", "-");
               cells.put(jsonObject);
            }

            firstCell.getJSONObject(0).put("ROW", count++);
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("NAME", productName);
            cells.put(jsonObject);
            jsonObject = new JSONObject();
            jsonObject.put("NAME", productErrorMap.get(productName));
            cells.put(jsonObject);
         }
      }
   }

   public static Long getDefaultRoleId() throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.getDefaultRoleId();
   }

   public static boolean canSyncTechnician(String userName, String domainName, JSONObject delegationDetails, JSONArray roleDetails, Long productId) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.canSyncTechnician(userName, domainName, delegationDetails, roleDetails, productId);
   }

   public static int getTechnicianAddLimit() throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.getTechnicianAddLimit();
   }

   public static DataObject getTechnicianDataObject(long userid) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("AaaUser", "AaaUserContactInfo", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("AaaUserContactInfo", "AaaContactInfo", new String[]{"CONTACTINFO_ID"}, new String[]{"CONTACTINFO_ID"}, 1));
      selectQuery.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
      selectQuery.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      selectQuery.addJoin(new Join("AaaLogin", "ADSTechnicianVsProducts", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsDelegations", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSTechnicianVsDelegations",
            "ADSTechnicianDelegationsVsComponentRoles",
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            1
         )
      );
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsComponentRoles", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSTechnicianVsDelegations", "ADSTechnicianDelegationVsProducts", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      selectQuery.setCriteria(new Criteria(Column.getColumn("AaaUser", "USER_ID"), userid, 0));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static String getErrorMessage(String errorCode, String errorMessage, ADSResourceBundle rb) {
      if (errorCode.equals("HDT001")) {
         return rb.getString("ads.centralised_technician.error.duplicate_user");
      } else if (errorCode.equals("HDT005")) {
         return rb.getString("ads.centralised_technician.error.domain_unavailable");
      } else if (errorCode.equals("HDTOO2")
         || errorCode.equals("00000008")
         || errorCode.equals("00000009")
         || errorCode.equals("00000004")
         || errorCode.equals("00000013")) {
         return rb.getString("ads.centralised_technician.error.user_unauthorized");
      } else if (errorCode.equals("HDT006")) {
         return rb.getString("ads.centralised_technician.error.license_exeeded");
      } else if (errorCode.equals("HDT008")) {
         return rb.getString("ads.centralised_technician.error.user_not_discovered");
      } else if (errorCode.equals("HDT009")) {
         return rb.getString("ads.centralised_technician.error.tenant_disabled");
      } else if (errorCode.equals("HDT010")) {
         return rb.getString("ads.centralised_technician.error.role_not_available");
      } else if (errorCode.equals("HDT011")) {
         return rb.getString("ads.restapi.error.reports.no_user_found_description");
      } else {
         return errorCode.equals("HDT007") && errorMessage != null ? errorMessage : rb.getString("ads.centralised_technician.error.unknown_error");
      }
   }

   public static Long getDefaultAdminuserId() {
      return adminUserID;
   }

   public static boolean isActionAllowed(Long[] technicianIDs, JSONObject responseObj) {
      if (PersonalizeHandler.isDefaultAdmin(technicianIDs)) {
         responseObj.put("STATUS_CODE", 9001);
         return false;
      } else {
         Long currentuserId = UserHandler.getUserId();

         for (int i = 0; i < technicianIDs.length; i++) {
            if (technicianIDs[i].equals(currentuserId)) {
               responseObj.put("STATUS_CODE", 9004);
               return false;
            }
         }

         return true;
      }
   }

   public static boolean isTechnicianExists(JSONArray userDetails) throws Exception {
      Criteria criteria = null;

      for (int i = 0; i < userDetails.length(); i++) {
         JSONObject userObject = userDetails.optJSONObject(i);
         String domainName = userObject.optString("domainName");
         if (domainName.equals("PRODUCT_AUTHENTICATION")) {
            domainName = CommonUtil.getApplicationDomainName();
         }

         JSONArray userList = userObject.optJSONArray("userList");
         criteria = DBUtil.andCriteria(
            criteria,
            new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0),
            new Criteria(Column.getColumn("AaaLogin", "NAME"), JSONUtil.getStringArray(userList), 8, false)
         );
      }

      return DBUtil.getCount("AaaLogin", criteria) > 0L;
   }

   public static boolean isSelectAllDelegationTypeProduct(Long productId) throws DataAccessException {
      JSONObject productDetails = getProductDelegationDetails(productId);
      return productDetails.optBoolean("SELECT_ALL_DELEGATION_AVAILABLE", false);
   }

   public static String getAllDelegationRoleName(Long productId) throws DataAccessException {
      JSONObject productDetails = getProductDelegationDetails(productId);
      return productDetails.getString("ADMIN_ROLE_FOR_ALL_DELEGATION");
   }

   public static void updateUserDetailsObjects(String loginName, String domainName, JSONArray userDetails, JSONArray productUserDetails) {
      if (domainName.equals(CommonUtil.getApplicationDomainName())) {
         domainName = "PRODUCT_AUTHENTICATION";
      }

      JSONObject domainData = JSONUtil.getJSONObject(userDetails, "domainName", domainName);
      if (domainData != null) {
         if (!JSONUtil.hasObject(domainData.getJSONArray("userList"), loginName)) {
            domainData.getJSONArray("userList").put(loginName);
         }
      } else {
         domainData = new JSONObject();
         domainData.put("domainName", domainName);
         domainData.put("userList", new JSONArray().put(loginName));
         userDetails.put(domainData);
      }

      domainData = JSONUtil.getJSONObject(productUserDetails, "domainName", domainName);
      if (domainData != null) {
         domainData.getJSONArray("userList").put(loginName);
      } else {
         domainData = new JSONObject();
         domainData.put("domainName", domainName);
         domainData.put("userList", new JSONArray().put(loginName));
         productUserDetails.put(domainData);
      }
   }

   public static String getAdminUserName() throws Exception {
      String adminUserName = null;
      ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      JSONArray defaultAcountsArray = dataProvider.getAllDefaultAccounts();

      for (int i = 0; i < defaultAcountsArray.length(); i++) {
         JSONObject defaultAccountsObject = defaultAcountsArray.getJSONObject(i);
         if (defaultAccountsObject.optBoolean("IS_DEFAULT_ADMIN")) {
            adminUserName = defaultAccountsObject.getString("USER_NAME");
         }
      }

      return adminUserName;
   }

   public static boolean isAdmin(Long userId) throws Exception {
      if (adminUserIds.contains(userId)) {
         return true;
      } else {
         boolean isAdmin = UserHandler.isAdmin(userId);
         if (isAdmin) {
            adminUserIds.add(userId);
         }

         return isAdmin;
      }
   }

   public static void removeAdminUserIdFromList(Object... userId) {
      adminUserIds.removeAll(Arrays.asList(userId));
   }

   public static Long getAdminUserRoleId() {
      if (adminUserRoleID == null) {
         try {
            adminUserRoleID = AuthUtil.getRoleId("Admin");
         } catch (Exception var1) {
            out.log(Level.SEVERE, "Exception in setting adminUserRoleID", (Throwable)var1);
         }

         return adminUserRoleID;
      } else {
         return adminUserRoleID;
      }
   }

   public static boolean isUserActive(Long userId) throws DataAccessException {
      if (userId != null) {
         Criteria criteria = new Criteria(Column.getColumn("AaaUserStatus", "USER_ID"), userId, 0);
         criteria = criteria.and(Column.getColumn("AaaUserStatus", "STATUS"), "ACTIVE", 0);
         DataObject dataObject = CommonUtil.getPersistence().get("AaaUserStatus", criteria);
         return !dataObject.isEmpty();
      } else {
         return false;
      }
   }

   public static void inValidateAllActiveSessions(Long... userId) {
      try {
         for (Long sessionId : getActiveSessionIds(userId)) {
            try {
               PAM.logout(sessionId);
            } catch (LoginException var5) {
               out.log(Level.INFO, "Exception occurred while invalidating technician session {0} ,Exception {1}", new Object[]{sessionId, var5.getMessage()});
            }
         }
      } catch (DataAccessException var6) {
         out.log(Level.INFO, "Unable to retrieve active sessions. Exception:-", (Throwable)var6);
      }
   }

   private static List<Long> getActiveSessionIds(Long[] userId) throws DataAccessException {
      List<Long> sessionIdList = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaUser"));
      selectQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      selectQuery.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      selectQuery.addJoin(new Join("AaaAccount", "AaaAccSession", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("AaaAccSession", "*"));
      selectQuery.setCriteria(
         new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 8).and(new Criteria(Column.getColumn("AaaAccSession", "STATUS"), "ACTIVE", 0))
      );
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      Iterator rows = dataObject.getRows("AaaAccSession");

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         sessionIdList.add((Long)row.get("SESSION_ID"));
      }

      return sessionIdList;
   }

   public static Long getComponentRoleID(Long productId, String roleName) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSComponentRoles"));
      selectQuery.addJoin(new Join("ADSComponentRoles", "ADSComponentRolesVsProducts", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1));
      Criteria criteria = new Criteria(new Column("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleName, 0);
      criteria = criteria.and(new Criteria(new Column("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0));
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(new Column("ADSComponentRoles", "*"));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      Row roleRow = dataObject.getFirstRow("ADSComponentRoles");
      return (Long)roleRow.get("COMPONENT_ROLE_ID");
   }

   public static JSONArray getTechnicianIDs(JSONArray userDetails) {
      JSONArray technicianList = new JSONArray();

      for (int i = 0; i < userDetails.length(); i++) {
         JSONArray userList = userDetails.getJSONObject(i).getJSONArray("userList");
         String domainName = userDetails.getJSONObject(i).getString("domainName");
         if (domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION")) {
            domainName = CommonUtil.getApplicationDomainName();
         }

         for (int j = 0; j < userList.length(); j++) {
            try {
               technicianList.put(AuthUtil.getUserId(userList.getString(j), domainName));
            } catch (DataAccessException var7) {
               out.log(Level.INFO, "Invalid userName: " + userList.get(j));
            }
         }
      }

      return technicianList;
   }

   public static JSONArray getProductDelegationParameters(Long productId) throws DataAccessException {
      return getProductDelegationParameters(productId, null, null);
   }

   public static JSONArray getProductDelegationParameters(Long productId, String[] delegationTypeArray, String[] delegationListArray) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSProducts"));
      selectQuery.addJoin(new Join("ADSProducts", "ADSTechnicianDelegationVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSTechnicianDelegationVsProducts", "ADSTechnicianDelegations", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      selectQuery.addJoin(new Join("ADSProducts", "ADSDelegationTypeVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSDelegationTypeVsProducts", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1)
      );
      Criteria requestCriteria = new Criteria(new Column("ADSProducts", "PRODUCT_ID"), productId, 0);
      if (delegationTypeArray != null) {
         requestCriteria = requestCriteria.and(new Criteria(new Column("ADSDelegationTypes", "DELEGATION_TYPE"), delegationTypeArray, 8));
      }

      if (delegationListArray != null) {
         requestCriteria = requestCriteria.and(new Criteria(new Column("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegationListArray, 8));
      }

      selectQuery.setCriteria(requestCriteria);
      selectQuery.addSelectColumn(new Column(null, "*"));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      JSONArray delegationArray = new JSONArray();
      Row productRow = dataObject.getFirstRow("ADSProducts");
      Iterator delegationTypeIterator = dataObject.getRows("ADSDelegationTypes");

      while (delegationTypeIterator.hasNext()) {
         Row delegationTypeRow = (Row)delegationTypeIterator.next();
         Long delegationTypeId = (Long)delegationTypeRow.get("DELEGATION_TYPE_ID");
         String delegationType = (String)delegationTypeRow.get("DELEGATION_TYPE");
         JSONObject delegationTypeJSON = new JSONObject();
         delegationArray.put(delegationTypeJSON);
         delegationTypeJSON.put("key", delegationType);
         JSONArray delegationList = new JSONArray();
         delegationTypeJSON.put("value", delegationList);
         Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_TYPE_ID"), delegationTypeId, 0);
         ArrayList<String> tableNameList = new ArrayList<>(2);
         tableNameList.add("ADSTechnicianDelegations");
         tableNameList.add("ADSTechnicianDelegationVsProducts");
         DataObject dob = dataObject.getDataObject(tableNameList, productRow);
         Iterator iterator2 = dob.getRows("ADSTechnicianDelegations", criteria);

         while (iterator2.hasNext()) {
            Row delegationRow = (Row)iterator2.next();
            JSONObject delegationJSON = new JSONObject();
            String delegationId = delegationRow.get("DELEGATION_ID").toString();
            delegationJSON.put("id", delegationId);
            delegationJSON.put("name", delegationRow.get("DELEGATION_ENTRY"));
            delegationList.put(delegationJSON);
         }
      }

      return delegationArray;
   }

   public static boolean hasDefaultAdminDetails(JSONObject params) {
      try {
         JSONArray userDetails = params.getJSONArray("userDetails");

         for (int i = 0; i < userDetails.length(); i++) {
            JSONObject userDetail = userDetails.getJSONObject(i);
            String domainName = userDetail.getString("domainName");
            JSONArray userList = userDetail.getJSONArray("userList");

            for (int j = 0; j < userList.length(); j++) {
               String userName = userList.getString(j);
               if (userName.equalsIgnoreCase(getAdminUserName()) && domainName.equalsIgnoreCase("PRODUCT_AUTHENTICATION")) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception occured while checking default admin user", (Throwable)var8);
      }

      return false;
   }

   public static boolean hasDefaultAdminOrCurrentUserDetails(JSONObject params) {
      boolean result = false;

      try {
         JSONArray userDetails = params.getJSONArray("userDetails");
         Credential userCredential = AuthUtil.getUserCredential();
         String loggedInUserName = userCredential.getLoginName();
         String loggedInDomainName = userCredential.getDomainName();
         String adminUserName = getAdminUserName();
         String applicationDomainName = CommonUtil.getApplicationDomainName();

         for (int i = 0; i < userDetails.length(); i++) {
            JSONObject userDetail = userDetails.getJSONObject(i);
            String domainName = userDetail.getString("domainName");
            domainName = domainName.equals("PRODUCT_AUTHENTICATION") ? applicationDomainName : domainName;
            JSONArray userList = userDetail.getJSONArray("userList");

            for (int j = 0; j < userList.length(); j++) {
               String userName = userList.getString(j);
               if (userName.equalsIgnoreCase(adminUserName) && domainName.equals(applicationDomainName)) {
                  result = true;
                  break;
               }

               if (userName.equalsIgnoreCase(loggedInUserName) && domainName.equals(loggedInDomainName)) {
                  result = true;
                  break;
               }
            }
         }
      } catch (Exception var14) {
         out.log(Level.INFO, "Exception occurred while checking default admin/logged in user", (Throwable)var14);
         result = true;
      }

      return result;
   }

   public static ArrayList<Long> getDelegatedProducts() {
      return getDelegatedProducts(UserHandler.getUserId());
   }

   public static ArrayList<Long> getDelegatedProducts(Long userId) {
      ArrayList<Long> delegatedProductsArray = new ArrayList<>();

      try {
         if (userDelegatedDetails.containsKey(userId)) {
            return userDelegatedDetails.get(userId);
         }

         boolean isAdmin = isAdmin(userId);
         String includeSecondaryProducts = CommonUtil.getProductParamValue("INCLUDE_PRODUCTS_NOT_IN_CTM");
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSProducts"));
         query.addJoin(new Join("ADSProducts", "ADSTechnicianVsProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         if (!isAdmin) {
            Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianVsProducts", "USER_ID"), userId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSTechnicianVsProducts", "TECHNICIAN_STATUS"), "ACTIVE", 0));
            if ("true".equalsIgnoreCase(includeSecondaryProducts)) {
               List<Long> ctmEnabledProducts = new ArrayList<>(FeatureUtil.getFeatureEnabledProducts("CENTRALISED_TECHNICIAN_MANAGEMENT"));
               List<Long> ctmLimitedEnabledProducts = FeatureUtil.getFeatureEnabledProducts("CENTRALISED_TECHNICIAN_MANAGEMENT_LIMITED");
               ctmEnabledProducts.addAll(ctmLimitedEnabledProducts);
               checkProductAllowedToDisplay(ctmEnabledProducts);
               criteria = criteria.or(new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), ctmEnabledProducts.toArray(), 9));
            }

            query.setCriteria(criteria);
         }

         query.addSelectColumn(new Column(null, "*"));
         delegatedProductsArray.add(CommonUtil.getProductId());
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSProducts");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               delegatedProductsArray.add(productId);
            }
         }

         userDelegatedDetails.put(userId, delegatedProductsArray);
      } catch (Exception var9) {
         out.log(Level.INFO, "Error in getDelegatedProducts: " + var9);
      }

      return delegatedProductsArray;
   }

   public static void clearDelegationCache() {
      userDelegatedDetails.clear();
   }

   public static void clearDelegationCache(Long userId) {
      if (userDelegatedDetails.containsKey(userId)) {
         userDelegatedDetails.remove(userId);
      }
   }

   public static boolean hideUndelegatedComponents() throws Exception {
      return hideUndelegatedComponents(UserHandler.getUserId());
   }

   public static boolean hideUndelegatedComponents(Long userId) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.hideUndelegatedComponents(userId);
   }

   public static boolean isProductDelegated(Long userId, Long productId) {
      try {
         if (userId != null && hideUndelegatedComponents(userId)) {
            ArrayList<Long> delegatedProducts = getDelegatedProducts(userId);
            return delegatedProducts.contains(productId);
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "" + var3);
      }

      return true;
   }

   public static boolean isValidTechnicianPassword(String userName, String password) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.isValidTechnicianPassword(userName, password);
   }

   public static JSONObject getPasswordPolicy(ADSResourceBundle rb) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.getPasswordPolicy(rb);
   }

   public static boolean isProductSupported(Long productId) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      return centralisedTechnicianInterface.isProductSupported(productId);
   }

   private static void checkProductAllowedToDisplay(List<Long> ctmEnabledProducts) throws Exception {
      CentralisedTechnicianInterface centralisedTechnicianInterface = (CentralisedTechnicianInterface)ObjectFactory.getInstance()
         .getImpl("CENTRALISED_TECHNICIAN_IMPL");
      centralisedTechnicianInterface.checkProductAllowedToDisplay(ctmEnabledProducts);
   }

   static {
      try {
         Criteria defaultAdminCriteria = DBUtil.andCriteria(
            new Criteria(Column.getColumn("AaaLogin", "NAME"), getAdminUserName(), 0),
            new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), CommonUtil.getApplicationDomainName(), 0)
         );
         DataObject dO = CommonUtil.getPersistence().get("AaaLogin", defaultAdminCriteria);
         adminUserID = (Long)dO.getFirstRow("AaaLogin").get("USER_ID");
      } catch (Exception var2) {
         out.log(Level.SEVERE, "Exception in setting default admin id", (Throwable)var2);
      }
   }
}
