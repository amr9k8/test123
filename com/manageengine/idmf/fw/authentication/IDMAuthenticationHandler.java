package com.manageengine.idmf.fw.authentication;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAuthenticationHandler {
   private static Logger logger = Logger.getLogger(IDMAuthenticationHandler.class.getName());

   public static JSONObject getIDMSAMLConfiguration() {
      JSONObject idmSamlAttrs = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlConfiguration", (Criteria)null);
         if (dataObject.containsTable("IDMFSamlConfiguration")) {
            Row r = dataObject.getFirstRow("IDMFSamlConfiguration");
            idmSamlAttrs = DBUtil.getRowAsJSON(r);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception : ", (Throwable)var3);
      }

      return idmSamlAttrs;
   }

   public static boolean isIDMAConfigured() {
      boolean isIDMAConfigured = false;

      try {
         IDMAuthenticationAdapter authenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         isIDMAConfigured = authenticationAdapter.isIDMAConfigured(null);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception : ", (Throwable)var2);
      }

      return isIDMAConfigured;
   }

   public static JSONObject updateIDMAConfiguration(JSONObject data, JSONArray errorsArray) {
      try {
         JSONObject attributes = data.getJSONObject("attributes");
         attributes.put("IS_IDMA_CONFIGURED", IDMAuthenticationUtil.handleIDMAuthentication(attributes.getBoolean("IS_IDMA_CONFIGURED")));
         data.put("attributes", attributes);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return data;
   }

   public static JSONObject getAuthenticationProviderForTagName(String tagName) {
      JSONObject provider = null;

      try {
         DataObject providerTypesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAuthenticators", new Criteria(Column.getColumn("IDMFAuthenticators", "TAG_NAME"), tagName, 0, false));
         if (!providerTypesDO.isEmpty() && providerTypesDO.containsTable("IDMFAuthenticators")) {
            Row row = providerTypesDO.getFirstRow("IDMFAuthenticators");
            if ((Boolean)row.get("IS_DIRECTORY_AUTHENTICATOR")) {
               provider = DBUtil.getRowAsJSON(row);
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return provider;
   }

   public static JSONObject getAuthenticationProvider(long providerId) {
      JSONObject provider = null;

      try {
         DataObject providerTypesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAuthenticators", new Criteria(Column.getColumn("IDMFAuthenticators", "AUTHENTICATOR_ID"), providerId, 0));
         if (!providerTypesDO.isEmpty() && providerTypesDO.containsTable("IDMFAuthenticators")) {
            Row row = providerTypesDO.getFirstRow("IDMFAuthenticators");
            provider = DBUtil.getRowAsJSON(row);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return provider;
   }

   public static JSONArray getAuthenticationProviders() {
      JSONArray authenticationProviders = new JSONArray();

      try {
         SelectQuery authenticationProviderQuery = new SelectQueryImpl(Table.getTable("IDMFAuthenticators"));
         authenticationProviderQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "AUTHENTICATOR_ID"));
         authenticationProviderQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "AUTHENTICATOR_DISPLAY_NAME"));
         authenticationProviderQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "COMPONENT_PATH"));
         authenticationProviderQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "IS_ENABLED"));
         authenticationProviderQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "TAG_NAME"));
         authenticationProviderQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFAuthenticators", "PRIORITY"), true));
         DataObject authenticationProviderDO = CommonUtil.getPersistence(new boolean[0]).get(authenticationProviderQuery);
         if (authenticationProviderDO.containsTable("IDMFAuthenticators")) {
            String TYPE = IDMResources.ResourceType.IDM_AUTHENTICATOR.getResType();
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            Iterator<Row> authenticationProviderItr = authenticationProviderDO.getRows("IDMFAuthenticators");

            while (authenticationProviderItr.hasNext()) {
               Row authenticationProviderRow = authenticationProviderItr.next();
               JSONObject providerAttrs = DBUtil.getRowAsJSON(authenticationProviderRow);
               providerAttrs.put("AUTHENTICATOR_DISPLAY_NAME", rb.getString(providerAttrs.getString("AUTHENTICATOR_DISPLAY_NAME")));
               JSONObject authenticationProvider = new JSONObject();
               authenticationProvider.put("id", providerAttrs.get("AUTHENTICATOR_ID"));
               authenticationProvider.put("type", TYPE);
               authenticationProvider.put("attributes", providerAttrs);
               authenticationProviders.put(authenticationProvider);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error occurred getting authentication providers details :: " + var9.getMessage(), (Throwable)var9);
      }

      return authenticationProviders;
   }

   public static JSONObject updateAuthenticationProvider(JSONObject data) {
      try {
         JSONObject attributes = data.getJSONObject("attributes");
         updateAuthenticationProvider(data.getLong("id"), attributes.getBoolean("IS_ENABLED"));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }

      return data;
   }

   public static void updateAuthenticationProvider(long providerId, boolean status) {
      try {
         DataObject authenticationProviderDo = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAuthenticators", new Criteria(new Column("IDMFAuthenticators", "AUTHENTICATOR_ID"), providerId, 0));
         if (authenticationProviderDo.containsTable("IDMFAuthenticators")) {
            Row r = authenticationProviderDo.getFirstRow("IDMFAuthenticators");
            r.set("IS_ENABLED", status);
            authenticationProviderDo.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(authenticationProviderDo);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }
   }

   public static JSONArray getIDMAuthenticators() {
      String TYPE = IDMResources.ResourceType.IDM_AUTHENTICATOR_DETAIL.getResType();
      JSONArray idmAuthenticators = new JSONArray();
      Connection connection = null;
      DataSet authenticatorsDataSet = null;

      try {
         SelectQuery authenticatorsQuery = com.manageengine.ads.fw.common.db.DBUtil.getJoinQuery(
            "IDMFAuthenticatorDetails", "IDMFAuthenticators", "AUTHENTICATOR_ID", "AUTHENTICATOR_ID", 2, null
         );
         authenticatorsQuery.addSelectColumn(Column.getColumn("IDMFAuthenticatorDetails", "UNIQUE_ID"));
         authenticatorsQuery.addSelectColumn(Column.getColumn("IDMFAuthenticatorDetails", "IS_ENABLED"));
         authenticatorsQuery.addSelectColumn(Column.getColumn("IDMFAuthenticatorDetails", "AUTHENTICATOR_NAME"));
         authenticatorsQuery.addSelectColumn(Column.getColumn("IDMFAuthenticators", "TAG_NAME"));
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         authenticatorsDataSet = relationalAPI.executeQuery(authenticatorsQuery, connection);

         while (authenticatorsDataSet.next()) {
            JSONObject authenticatorAttrs = JSONUtil.datasetToJson(authenticatorsDataSet, new ADSResourceBundle[0]);
            JSONObject authenticator = new JSONObject();
            authenticator.put("id", authenticatorAttrs.get("UNIQUE_ID"));
            authenticator.put("type", TYPE);
            authenticator.put("attributes", authenticatorAttrs);
            idmAuthenticators.put(authenticator);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error occurred getting authenticators details :: " + var11.getMessage(), (Throwable)var11);
      } finally {
         DBUtil.safeClose(null, authenticatorsDataSet, null, null, connection);
      }

      return idmAuthenticators;
   }

   public static JSONObject updateIDMAuthenticator(JSONObject data) {
      try {
         JSONObject attributes = data.getJSONObject("attributes");
         DataObject authenticatorDo = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAuthenticatorDetails", new Criteria(new Column("IDMFAuthenticatorDetails", "UNIQUE_ID"), data.getLong("id"), 0));
         if (!authenticatorDo.isEmpty()) {
            Row r = authenticatorDo.getFirstRow("IDMFAuthenticatorDetails");
            r.set("IS_ENABLED", attributes.getBoolean("IS_ENABLED"));
            authenticatorDo.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(authenticatorDo);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return data;
   }

   public static void handleIDMAuthentication(boolean isAccountActive) {
      try {
         if (isIDMAConfigured()) {
            JSONObject authObj = getIDMSAMLConfiguration();
            IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
            IDMAuthenticationAdapter.handleIDMAuthentication(
               isAccountActive,
               authObj.getString("LOGIN_URL_PATH"),
               authObj.getString("LOGOUT_URL_PATH"),
               authObj.getString("CERTIFICATE"),
               authObj.getString("ALGORITHM")
            );
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public static JSONArray getUserAuthenticators(String loginName, boolean isIDMAEnabledUser) {
      JSONArray userAuthenticators = new JSONArray();
      ADSResourceBundle rb = null;

      try {
         rb = I18N.getInstance().getBundle();
         if (isIDMAEnabledUser) {
            Criteria providersCrit = new Criteria(new Column("IDMFAuthenticators", "IS_PRIMARY_AUTHENTICATOR"), false, 0);
            providersCrit = providersCrit.and(new Criteria(Column.getColumn("IDMFAuthenticators", "IS_DIRECTORY_AUTHENTICATOR"), true, 0));
            DataObject authenticationProviderDO = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFAuthenticators", providersCrit.and(new Criteria(new Column("IDMFAuthenticators", "IS_ENABLED"), true, 0)));
            if (authenticationProviderDO.containsTable("IDMFAuthenticators")) {
               Iterator<Row> it = authenticationProviderDO.getRows("IDMFAuthenticators");

               while (it.hasNext()) {
                  Row r = it.next();
                  JSONObject providerDetails = DBUtil.getRowAsJSON(r);
                  if ((Boolean)r.get("IS_DIRECTORY_AUTHENTICATOR")) {
                     IDMAuthentication authenticationImpl = (IDMAuthentication)Class.forName(providerDetails.getString("IMPL_CLASS")).newInstance();
                     authenticationImpl.constructDirectoryInfo(userAuthenticators, loginName);
                  } else {
                     JSONObject loginAuthenticator = new JSONObject();
                     loginAuthenticator.put("IS_DIRECTORY_AUTHENTICATOR", false);
                     loginAuthenticator.put(
                        "AUTHENTICATOR_DISPLAY_NAME",
                        rb != null
                           ? rb.getString(providerDetails.getString("AUTHENTICATOR_DISPLAY_NAME"))
                           : providerDetails.getString("AUTHENTICATOR_DISPLAY_NAME")
                     );
                     loginAuthenticator.put("TAG_NAME", providerDetails.getString("TAG_NAME"));
                     loginAuthenticator.put("LOGO_CLASS", providerDetails.getString("LOGO_CLASS"));
                     loginAuthenticator.put("GRANT_TYPE", providerDetails.getLong("GRANT_TYPE"));
                     loginAuthenticator.put("IS_PASSWORDGRANT", providerDetails.get("GRANT_TYPE").equals(IDMAuthenticationHandler.GRANT_TYPE.PASSWORD_GRANT));
                     userAuthenticators.put(loginAuthenticator);
                  }
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return userAuthenticators;
   }

   public static JSONObject getAuthenticatorDetails(Long authenticatorId) {
      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFAuthenticators");
         tablesList.add("IDMFAuthenticatorDetails");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria authenticatorCriteria = authenticatorId < 1L
            ? new Criteria(Column.getColumn("IDMFAuthenticators", "IS_PRIMARY_AUTHENTICATOR"), true, 0)
            : new Criteria(Column.getColumn("IDMFAuthenticatorDetails", "UNIQUE_ID"), authenticatorId, 0);
         authenticatorCriteria = authenticatorCriteria.and(new Criteria(Column.getColumn("IDMFAuthenticators", "IS_DIRECTORY_AUTHENTICATOR"), true, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, authenticatorCriteria);
         DataObject authenticatorsDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!authenticatorsDO.isEmpty()) {
            Row authenticatorRow = authenticatorsDO.getFirstRow("IDMFAuthenticators");
            JSONObject authenticatorDetails = DBUtil.getRowAsJSON(authenticatorRow);
            if (authenticatorsDO.containsTable("IDMFAuthenticatorDetails")) {
               Row authenticatorDetailsRow = authenticatorsDO.getFirstRow("IDMFAuthenticatorDetails");
               DBUtil.getRowAsJSON(authenticatorDetailsRow, authenticatorDetails);
               authenticatorDetails.put(
                  "IS_AUTHENTICATOR_ENABLED", (Boolean)authenticatorRow.get("IS_ENABLED") && (Boolean)authenticatorDetailsRow.get("IS_ENABLED")
               );
            }

            return authenticatorDetails;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return new JSONObject();
   }

   public static JSONObject getAuthenticatorDetails(long directoryId, String tagName) {
      try {
         JSONObject providerAttrs = getAuthenticationProviderForTagName(tagName);
         Criteria criteria = new Criteria(new Column("IDMFAuthenticatorDetails", "DIRECTORY_ID"), directoryId == 0L ? null : directoryId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get(
               "IDMFAuthenticatorDetails",
               criteria.and(new Criteria(new Column("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerAttrs.getLong("AUTHENTICATOR_ID"), 0))
            );
         if (dataObject.containsTable("IDMFAuthenticatorDetails")) {
            Row r = dataObject.getFirstRow("IDMFAuthenticatorDetails");
            return getAuthenticatorDetails((Long)r.get("UNIQUE_ID"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   public static JSONObject getDirectoryInfo(Long directoryId, String tagName) {
      JSONObject directoryDetails = new JSONObject();

      try {
         JSONObject providerDetails = getAuthenticationProviderForTagName(tagName);
         IDMAuthentication authenticationImpl = (IDMAuthentication)Class.forName(providerDetails.getString("IMPL_CLASS")).newInstance();
         directoryDetails = authenticationImpl.getDirectoryInfo(directoryId);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return directoryDetails;
   }

   public static JSONObject verifyUsername(JSONObject request) {
      String loginName = request.optString("loginName", "").trim();
      JSONObject resp = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject attributes = new JSONObject();
         if (loginName.trim().length() == 0) {
            errorsArray.put(JSONAPIUtil.getErrorObject(rb.getString("idmf.login.tooltip.enter_email")));
         } else {
            IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();

            try {
               boolean isVerifiedUser = idmAuthenticationAdapter.verifyUser(loginName);
               boolean isAccountConfiguredForIDMAuthn = idmAuthenticationAdapter.isAccountConfiguredForIDMAuthn(loginName);
               if (isVerifiedUser && isAccountConfiguredForIDMAuthn) {
                  attributes.put("isIDMAEnabled", true);
               } else {
                  String loginRedirectUrl = idmAuthenticationAdapter.getBaseLoginRedirectUrl(loginName);
                  attributes.put("hasRedirection", true).put("LOGIN_REDIRECT_URL", loginRedirectUrl);
               }
            } catch (Exception var10) {
               IDMAuthenticationUtil.auditLoginActivity(
                  null,
                  false,
                  loginName,
                  idmAuthenticationAdapter.getHttpRequest(),
                  rb.getString("idmf.login.exception.unlicensed_or_disabled_or_unverified"),
                  rb.getString("idmf.login.exception.userlogin_not_allowed")
               );
               errorsArray.put(JSONAPIUtil.getErrorObject(rb.getString(var10.getMessage())));
            }
         }

         if (errorsArray.length() > 0) {
            resp.put("errors", errorsArray);
         } else {
            JSONObject data = new JSONObject().put("attributes", attributes);
            resp.put("data", data);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return resp;
   }

   public static JSONObject getUserAuthenticators(JSONObject request) {
      JSONObject resp = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String loginName = request.getString("loginName").trim();
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         IDMAuthenticationAdapter.handlePersistence(loginName);
         JSONArray userAuthenticators = null;
         boolean isAccountConfiguredForIDMAuthn = IDMAuthenticationAdapter.isAccountConfiguredForIDMAuthn(loginName);
         userAuthenticators = getUserAuthenticators(loginName, isAccountConfiguredForIDMAuthn);
         JSONArray data = new JSONArray();

         for (int i = 0; i < userAuthenticators.length(); i++) {
            JSONObject authenticator = new JSONObject();
            authenticator.put("attributes", userAuthenticators.getJSONObject(i));
            data.put(authenticator);
         }

         if (userAuthenticators.length() > 0) {
            resp.put("data", data);
         } else {
            errorsArray.put(JSONAPIUtil.getErrorObject(rb.getString("idmf.login.exception.no_authenticator_enabled.contact_admin")));
            resp.put("errors", errorsArray);
            IDMAuthenticationAdapter idmAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
            IDMAuthenticationUtil.auditLoginActivity(
               null, false, loginName, idmAuthenticationAdapter.getHttpRequest(), rb.getString("idmf.login.exception.no_authenticator_enabled"), null
            );
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return resp;
   }

   public static JSONObject authenticateUser(JSONObject request) {
      JSONObject resp = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String loginName = request.getString("loginName").trim();
         long authenticatorId = Long.parseLong(request.get("authenticatorID").toString());
         String relayState = request.optString("relayState").equals("NO_RELAY_STATE") ? null : request.getString("relayState").trim();
         IDMAuthenticationAdapter IDMAuthenticationAdapter = IDMAPIFactory.getIDMAuthenticationAdapter().getInstance();
         IDMAuthenticationAdapter.handlePersistence(loginName);
         JSONObject authenticator = getAuthenticatorDetails(authenticatorId);
         authenticator.put("loginName", loginName);
         JSONObject attributes = new JSONObject();
         if (authenticator.getBoolean("IS_AUTHENTICATOR_ENABLED")) {
            boolean IS_PASSWORDGRANT = authenticator.get("GRANT_TYPE").equals(IDMAuthenticationHandler.GRANT_TYPE.PASSWORD_GRANT);
            if (IS_PASSWORDGRANT) {
               String password = request.getString("password");
               boolean IS_AUTHENTICATED = false;

               try {
                  IS_AUTHENTICATED = IDMAuthenticationUtil.passwordAuthenticate(
                     loginName, password, authenticatorId, authenticator.getString("TAG_NAME"), null, null
                  );
               } catch (Exception var15) {
                  errorsArray.put(JSONAPIUtil.getErrorObject(var15.getMessage()));
                  logger.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
               }

               attributes.put("IS_AUTHENTICATED", IS_AUTHENTICATED);
               if (IS_AUTHENTICATED) {
                  IDMAuthenticationUtil.auditLoginActivity(
                     authenticatorId, true, loginName, IDMAuthenticationAdapter.getHttpRequest(), null, "User attempted to login using username and password"
                  );
                  attributes.put("hasRedirection", true);
                  attributes.put("hasResponseRedirection", true);
                  IDMAuthenticationAdapter.generateResponse(request, attributes);
               } else {
                  IDMAuthenticationUtil.auditLoginActivity(
                     authenticatorId,
                     false,
                     loginName,
                     IDMAuthenticationAdapter.getHttpRequest(),
                     rb.getString("idmf.login.exception.invalid_username_password"),
                     "User attempted to login using username and password"
                  );
                  errorsArray.put(JSONAPIUtil.getErrorObject(rb.getString("idmf.login.exception.invalid_username_password")));
               }
            } else {
               if (authenticator.getBoolean("IS_DIRECTORY_AUTHENTICATOR")) {
                  JSONObject directoryDetails = getDirectoryInfo(authenticator.getLong("DIRECTORY_ID"), authenticator.getString("TAG_NAME"));
                  authenticator.put("directoryDetails", directoryDetails);
               }

               if (relayState != null && relayState.length() > 0) {
                  authenticator.put("RELAY_STATE", relayState);
               }

               String authorizationUrl = IDMAuthenticationUtil.requestAuthorization(authenticator);
               attributes.put("hasRedirection", true);
               attributes.put("hasAuthRedirection", true);
               attributes.put("AUTHORIZATION_URL", authorizationUrl);
            }
         } else {
            errorsArray.put(JSONAPIUtil.getErrorObject(rb.getString("idmf.login.exception.authenticator_not_enabled")));
         }

         if (errorsArray.length() > 0) {
            resp.put("errors", errorsArray);
         } else {
            JSONObject data = new JSONObject().put("attributes", attributes);
            resp.put("data", data);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
      }

      return resp;
   }

   public static void addDirectoryToIDMA(long directoryId, String directoryName, String tagName) {
      try {
         JSONObject providerAttrs = getAuthenticationProviderForTagName(tagName);
         if (providerAttrs != null) {
            JSONObject authenticatorDetails = getAuthenticatorDetails(directoryId, tagName);
            if (authenticatorDetails == null) {
               Criteria authCrit = new Criteria(new Column("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerAttrs.getLong("AUTHENTICATOR_ID"), 0);
               authCrit = authCrit.and(new Criteria(new Column("IDMFAuthenticatorDetails", "IS_ENABLED"), true, 0));
               DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAuthenticatorDetails", authCrit);
               if (!dataObject.containsTable("IDMFAuthenticatorDetails")) {
                  updateAuthenticationProvider(providerAttrs.getLong("AUTHENTICATOR_ID"), true);
               }

               DataObject authenticatorDO = new WritableDataObject();
               Row r = new Row("IDMFAuthenticatorDetails");
               r.set("AUTHENTICATOR_ID", providerAttrs.getLong("AUTHENTICATOR_ID"));
               r.set("DIRECTORY_ID", directoryId);
               r.set("IS_DIRECTORY", providerAttrs.getBoolean("IS_DIRECTORY_AUTHENTICATOR"));
               r.set("AUTHENTICATOR_NAME", directoryName);
               authenticatorDO.addRow(r);
               CommonUtil.getPersistence(new boolean[0]).add(authenticatorDO);
            } else {
               DataObject authenticatorDO = CommonUtil.getPersistence(new boolean[0])
                  .get(
                     "IDMFAuthenticatorDetails",
                     new Criteria(new Column("IDMFAuthenticatorDetails", "UNIQUE_ID"), authenticatorDetails.getLong("UNIQUE_ID"), 0)
                  );
               if (authenticatorDO.containsTable("IDMFAuthenticatorDetails")) {
                  Row r = authenticatorDO.getFirstRow("IDMFAuthenticatorDetails");
                  r.set("AUTHENTICATOR_NAME", directoryName);
                  authenticatorDO.updateRow(r);
                  CommonUtil.getPersistence(new boolean[0]).update(authenticatorDO);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }
   }

   public static void removeDirectoryFromIDMA(long directoryId, String tagName) {
      try {
         JSONObject providerAttrs = getAuthenticationProviderForTagName(tagName);
         if (providerAttrs != null) {
            Criteria criteria = new Criteria(new Column("IDMFAuthenticatorDetails", "DIRECTORY_ID"), directoryId, 0);
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
               .get(
                  "IDMFAuthenticatorDetails",
                  criteria.and(new Criteria(new Column("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerAttrs.getLong("AUTHENTICATOR_ID"), 0))
               );
            if (dataObject.containsTable("IDMFAuthenticatorDetails")) {
               Row r = dataObject.getFirstRow("IDMFAuthenticatorDetails");
               CommonUtil.getPersistence(new boolean[0]).delete(r);
            }

            DataObject providerDO = CommonUtil.getPersistence(new boolean[0])
               .get(
                  "IDMFAuthenticatorDetails",
                  new Criteria(new Column("IDMFAuthenticatorDetails", "AUTHENTICATOR_ID"), providerAttrs.getLong("AUTHENTICATOR_ID"), 0)
               );
            if (!providerDO.containsTable("IDMFAuthenticatorDetails")) {
               updateAuthenticationProvider(providerAttrs.getLong("AUTHENTICATOR_ID"), false);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   public static Long getBaseAuthenticatorID() {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFAuthenticators"));
         query.addSelectColumn(Column.getColumn("IDMFAuthenticators", "AUTHENTICATOR_ID"));
         query.addSelectColumn(Column.getColumn("IDMFAuthenticatorDetails", "UNIQUE_ID"));
         query.addJoin(new Join("IDMFAuthenticators", "IDMFAuthenticatorDetails", new String[]{"AUTHENTICATOR_ID"}, new String[]{"AUTHENTICATOR_ID"}, 2));
         query.setCriteria(new Criteria(Column.getColumn("IDMFAuthenticators", "IS_PRIMARY_AUTHENTICATOR"), true, 0));
         DataObject baseAuthenticatorDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (baseAuthenticatorDO.containsTable("IDMFAuthenticatorDetails")) {
            Row baseAuthenticatorRow = baseAuthenticatorDO.getFirstRow("IDMFAuthenticatorDetails");
            return (Long)baseAuthenticatorRow.get("UNIQUE_ID");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception :: " + var3.getMessage(), (Throwable)var3);
      }

      return -1L;
   }

   public static class GRANT_TYPE {
      public static final Long AUTHORIZATION_CODE_GRANT = 3000L;
      public static final Long PASSWORD_GRANT = 3001L;
   }
}
