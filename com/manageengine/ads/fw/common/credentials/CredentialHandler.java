package com.manageengine.ads.fw.common.credentials;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.handler.types.Oath2CredentialHandler;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialConsumerInterface;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialExecutionInterface;
import com.manageengine.ads.fw.common.credentials.scopevalidator.BasePermissionValidator;
import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAType;
import com.manageengine.ads.fw.common.credentials.tfa.validator.ADSCredentialTFAValidatorInterface;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class CredentialHandler {
   private static final Logger LOGGER = Logger.getLogger(CredentialHandler.class.getName());
   public static volatile Hashtable<String, Hashtable<String, Object>> credentialConsumerCache = new Hashtable<>();

   private static void initializeCredentialConsumerMap() throws Exception {
      if (credentialConsumerCache.isEmpty()) {
         LOGGER.log(Level.INFO, "Initializing Credential Consumer Map");
         Persistence persistence = DBHandler.getPersistenceObject();
         DataObject consumerMapDO = persistence.get("ADSCredentialConsumers", (Criteria)null);
         Iterator<Row> consumerIterator = consumerMapDO.getRows("ADSCredentialConsumers");

         while (consumerIterator.hasNext()) {
            Row consumerRow = consumerIterator.next();
            Hashtable<String, Object> credentialDetails = new Hashtable<>();
            credentialDetails.put("CONSUMER_CREDENTIAL_IMPL", consumerRow.get("CONSUMER_CREDENTIAL_IMPL"));
            credentialConsumerCache.put((String)consumerRow.get("CONSUMER_NAME"), credentialDetails);
         }
      }
   }

   public static CredentialConsumerInterface getConsumerImpl(String consumerName) {
      try {
         JSONObject consumerDetails = new JSONObject(credentialConsumerCache.get(consumerName));
         return (CredentialConsumerInterface)new WhitelistedReflectionHandler()
            .forName(consumerDetails.getString("CONSUMER_CREDENTIAL_IMPL"), "", CredentialConsumerInterface.class.getName())
            .newInstance();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting consumer impl :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static BaseCredentialHandler getInstanceFromId(Long credentialId) {
      try {
         DataObject dataObject = DBHandler.getPersistenceObject()
            .get("ADSAuthCredentialTypes", new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), credentialId, 0));
         CredentialType type = new CredentialType(dataObject.getRow("ADSAuthCredentialTypes"));
         return (BaseCredentialHandler)new WhitelistedReflectionHandler()
            .forName(type.getHandlerClass(), BaseCredentialHandler.class.getName(), (String)null)
            .getMethod("getInstance", CredentialType.class)
            .invoke(null, type);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting credential handler instance", (Throwable)var3);
         throw new RuntimeException(var3.getMessage());
      }
   }

   public static BaseCredentialHandler getInstanceFromType(String credentialType) throws Exception {
      CredentialType type = new CredentialType(credentialType);
      return (BaseCredentialHandler)new WhitelistedReflectionHandler()
         .forName(type.getHandlerClass(), BaseCredentialHandler.class.getName(), (String)null)
         .getMethod("getInstance", CredentialType.class)
         .invoke(null, type);
   }

   public static BaseCredentialHandler getInstanceFromCredentialObj(JSONObject credentialObject) throws Exception {
      CredentialType type = new CredentialType(
         credentialObject.getString("HANDLER_CLASS"), credentialObject.getString("CONFIG_TABLE_NAME"), credentialObject.getString("AUTH_TYPE_NAME")
      );
      return (BaseCredentialHandler)new WhitelistedReflectionHandler()
         .forName(type.getHandlerClass(), BaseCredentialHandler.class.getName(), (String)null)
         .getMethod("getInstance", CredentialType.class)
         .invoke(null, type);
   }

   public static DataObject createNewCredentialEntry(BaseCredential credential, DataObject dataObject, boolean persist) throws Exception {
      return credential.getCredentialHandlerInstance().createNewCredentialEntry(credential, dataObject, persist);
   }

   public static DataObject createNewCredentialEntry(BaseCredential credential) throws Exception {
      return createNewCredentialEntry(credential, DBHandler.getPersistenceObject().constructDataObject(), true);
   }

   public static Long createNewCredentialEntry(
      String credentialType, JSONObject credentialObject, Long authCredentialId, String consumerName, Boolean isValidate
   ) throws Exception {
      boolean isCreate = true;
      BaseCredentialHandler baseCredentialHandler = getInstanceFromType(credentialType);
      if (isValidate) {
         BaseCredential credential = baseCredentialHandler.getCustomCredential(credentialObject);
         isCreate = baseCredentialHandler.validateCredential(credential, credentialObject, consumerName);
         baseCredentialHandler.updateCredentialObject(credential, credentialObject);
      }

      if (isCreate) {
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         credentialExecutionInterface.addCredentialRotationJob();
      }

      return isCreate ? baseCredentialHandler.createNewCredentialEntry(credentialObject, authCredentialId) : null;
   }

   public static Long createNewCredentialEntry(String credentialType, JSONObject credentialObject, Long authCredentialId) throws Exception {
      return getInstanceFromType(credentialType).createNewCredentialEntry(credentialObject, authCredentialId);
   }

   public static void updateCredentialEntry(BaseCredential cred) throws Exception {
      cred.getCredentialHandlerInstance().updateCredentialEntry(cred);
   }

   public static boolean updateCredentialEntry(
      Long authCredentialId, JSONObject credentialObject, Boolean isTypeChange, String consumerName, String newCredentialType, Boolean isValidate
   ) throws Exception {
      BaseCredential credential = getCredential(authCredentialId);
      return updateCredentialEntry(credential, credentialObject, isTypeChange, consumerName, newCredentialType, isValidate);
   }

   public static boolean updateCredentialEntry(
      BaseCredential credential, JSONObject credentialObject, Boolean isTypeChange, String consumerName, String newCredentialType, Boolean isValidate
   ) throws Exception {
      try {
         if (isTypeChange) {
            String oldConfigTableName = credential.getCredentialType().getConfigTableName();
            credentialObject = JSONUtil.mergeJSON(credentialObject, credential.credentialJson(Boolean.FALSE), Boolean.FALSE);
            Long authCredentialId = createNewCredentialEntry(newCredentialType, credentialObject, credential.getAuthCredentialId(), consumerName, isValidate);
            updateAuthCredentialBaseTable(credential.getAuthCredentialId(), credentialObject);
            if (authCredentialId != null) {
               clearCredentialEntry(credential, oldConfigTableName, newCredentialType);
            }
         } else {
            updateCredential(credential, credentialObject);
            if (!isValidate || validate(credential, credentialObject, consumerName)) {
               updateAuthCredentialBaseTable(credential.getAuthCredentialId(), credentialObject);
               updateCredentialEntry(credential);
            }
         }

         return true;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception Occurred whiled updating credential :: " + var8.getMessage(), (Throwable)var8);
         throw var8;
      }
   }

   public static void clearCredentialEntry(BaseCredential cred, String oldConfigTableName, String newCredentialType) throws Exception {
      DBHandler.getPersistence().delete(new Criteria(Column.getColumn(oldConfigTableName, "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0));
      Long newCredentialTypeId = (Long)DBUtil.getColumnValue(
         "ADSAuthCredentialTypes", "AUTH_TYPE_ID", new Criteria(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"), newCredentialType, 0)
      );
      Map<String, Object> authCredentialMap = new HashMap<>();
      authCredentialMap.put("AUTH_TYPE_ID", newCredentialTypeId);
      getInstanceFromId(cred.getAuthCredentialId())
         .executeUpdateQuery(
            "ADSAuthCredentials", authCredentialMap, new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), cred.getAuthCredentialId(), 0)
         );
   }

   public static void updateCredential(BaseCredential credential, JSONObject credentialObject) throws Exception {
      credential.getCredentialHandlerInstance().updateCredential(credential, credentialObject);
   }

   public static void updateAuthCredentialBaseTable(Long authCredentialId, JSONObject credentialObject) throws Exception {
      Criteria authCredentialCriteria = new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"), authCredentialId, 0);
      Map<String, Object> authCredentialMap = new HashMap<>();
      authCredentialMap.put("AUTH_CREDENTIAL_NAME", credentialObject.optString("AUTH_CREDENTIAL_NAME", null));
      authCredentialMap.put("LINK_NAME", getLinkName(credentialObject.optString("AUTH_CREDENTIAL_NAME", null)));
      authCredentialMap.put(
         "AUTH_CREDENTIAL_STATUS", !credentialObject.has("AUTH_CREDENTIAL_STATUS") ? null : credentialObject.getLong("AUTH_CREDENTIAL_STATUS")
      );
      authCredentialMap.put("IS_CREDENTIAL_ROTATABLE", credentialObject.optBoolean("IS_CREDENTIAL_ROTATABLE", Boolean.FALSE));
      authCredentialMap.put("IS_VISIBLE", credentialObject.optBoolean("IS_VISIBLE", Boolean.TRUE));
      getInstanceFromId(authCredentialId).executeUpdateQuery("ADSAuthCredentials", authCredentialMap, authCredentialCriteria);
   }

   public static String getLinkName(String credentialName) throws DataAccessException {
      String authCredentialName = credentialName;
      if (credentialName == null) {
         credentialName = "System_Gen";
      }

      String linkName = credentialName.replaceAll("[^a-zA-Z0-9 ]", " ");
      linkName = linkName.replace(" ", "_");
      return getFormattedLinkName(linkName, authCredentialName);
   }

   private static synchronized String getFormattedLinkName(String linkName, String authCredentialName) throws DataAccessException {
      SelectQuery authCredentialQuery = new SelectQueryImpl(Table.getTable("ADSAuthCredentials"));
      authCredentialQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_ID"));
      authCredentialQuery.addSelectColumn(Column.getColumn("ADSAuthCredentials", "LINK_NAME"));
      if (authCredentialName != null) {
         authCredentialQuery.setCriteria(
            new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_NAME"), linkName.replace("_", "?"), 2)
               .or(new Criteria(Column.getColumn("ADSAuthCredentials", "LINK_NAME"), linkName, 2))
         );
      } else {
         authCredentialQuery.setCriteria(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_NAME"), authCredentialName, 0));
      }

      DataObject authCredentialsDO = DBHandler.getPersistenceObject().get(authCredentialQuery);
      int count = authCredentialsDO.size("ADSAuthCredentials");
      if (count <= 0) {
         return linkName;
      } else {
         int itr = new SecureRandom().nextInt(900000) + 100000;

         while (true) {
            String newLinkName = linkName + "_" + itr;
            Row authCredRow = authCredentialsDO.getRow("ADSAuthCredentials", new Criteria(Column.getColumn("ADSAuthCredentials", "LINK_NAME"), newLinkName, 0));
            if (authCredRow == null) {
               return newLinkName;
            }

            itr = new SecureRandom().nextInt(900000) + 100000;
         }
      }
   }

   public static BaseCredential getCustomCredentialFromObject(JSONObject reqJsonObject) throws JSONException {
      try {
         if (!reqJsonObject.has("CREDENTIAL_TYPE_OBJECT")) {
            return getCustomCredential(reqJsonObject);
         } else {
            JSONObject credentialJson = reqJsonObject.optJSONObject("CREDENTIAL_JSON");
            if (credentialJson == null) {
               credentialJson = reqJsonObject;
            }

            return getInstanceFromCredentialObj(reqJsonObject.getJSONObject("CREDENTIAL_TYPE_OBJECT")).getCustomCredential(credentialJson);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting credential handler instance", (Throwable)var2);
         throw new RuntimeException(var2.getMessage());
      }
   }

   public static BaseCredential getCustomCredential(JSONObject reqJsonObject) throws JSONException {
      try {
         String type = reqJsonObject.getString("TYPE");
         JSONObject credentialJson = reqJsonObject.optJSONObject("CREDENTIAL_JSON");
         if (credentialJson == null) {
            credentialJson = reqJsonObject;
         }

         return getInstanceFromType(type).getCustomCredential(credentialJson);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting credential handler instance", (Throwable)var3);
         throw new RuntimeException(var3.getMessage());
      }
   }

   public static boolean validate(BaseCredential credential, JSONObject consumerDetails, String consumerName) throws Exception {
      return credential.getCredentialHandlerInstance().validateCredential(credential, consumerDetails, consumerName);
   }

   public static boolean revoke(Long credentialId, String consumerName, JSONObject moduleProps) throws Exception {
      return getInstanceFromId(credentialId).revokeCredential(credentialId, consumerName, moduleProps);
   }

   public static boolean renewCredential(BaseCredential credential, String consumerName) throws Exception {
      return credential.getCredentialHandlerInstance().renewCredential(credential, consumerName);
   }

   public static boolean renewCredential(BaseCredential credential, String consumerName, JSONObject additionalProps) throws Exception {
      return credential.getCredentialHandlerInstance().renewCredential(credential, consumerName, additionalProps);
   }

   public static Long getCredentialId(String linkName) {
      return (Long)DBUtil.getColumnValue(
         "ADSAuthCredentials", "AUTH_CREDENTIAL_ID", new Criteria(Column.getColumn("ADSAuthCredentials", "LINK_NAME"), linkName, 0)
      );
   }

   public static BaseCredential getCredential(String linkName) throws Exception {
      return getCredential(getCredentialId(linkName));
   }

   public static BaseCredential getCredential(String linkName, String consumerName) throws Exception {
      return getCredential(getCredentialId(linkName), consumerName);
   }

   public static BaseCredential getCredential(Long credentialId) throws Exception {
      return getInstanceFromId(credentialId).getCredential(credentialId);
   }

   public static BaseCredential getCredential(Long credentialId, String consumerName) throws Exception {
      return getCredential(credentialId, consumerName, (String)null);
   }

   public static BaseCredential getCredential(Long credentialId, String consumerName, String subType) throws Exception {
      return getCredential(credentialId, consumerName, subType, new JSONObject());
   }

   public static BaseCredential getCredential(Long credentialId, String consumerName, JSONObject additionalProps) throws Exception {
      return getCredential(credentialId, consumerName, null, additionalProps);
   }

   public static BaseCredential getCredential(Long credentialId, String consumerName, String subType, JSONObject additionalProps) throws Exception {
      BaseCredentialHandler baseCredentialHandler = getInstanceFromId(credentialId);
      BaseCredential baseCredential = StringUtil.isNullOrEmpty(subType)
         ? baseCredentialHandler.getCredential(credentialId)
         : baseCredentialHandler.getCredential(credentialId, subType);
      if (baseCredentialHandler.isCredentialExpired(baseCredential)) {
         if (additionalProps != null) {
            renewCredential(baseCredential, consumerName, additionalProps);
         } else {
            renewCredential(baseCredential, consumerName);
         }
      }

      return baseCredential;
   }

   public static Long processTFARequestForCredential(Long tfaTypeId, String clientIdentifierExpression, JSONObject request, String consumerName) throws Exception {
      ADSCredentialTFAType tfaType = new ADSCredentialTFAType(tfaTypeId, clientIdentifierExpression);
      ADSCredentialTFAValidatorInterface baseExecutorImpl = (ADSCredentialTFAValidatorInterface)new WhitelistedReflectionHandler()
         .forName(tfaType.getTFAVerifierImpl(), "", ADSCredentialTFAValidatorInterface.class.getName())
         .newInstance();
      return baseExecutorImpl.processTFARequestForCredential(tfaType, request, consumerName);
   }

   public static JSONObject validateTFAResponse(
      JSONObject request, Long tfaTypeId, Long bufferId, String credentialType, String clientIdentifierExpression, String consumerName, boolean isCreate
   ) throws Exception {
      ADSCredentialTFAType tfaType = new ADSCredentialTFAType(tfaTypeId, clientIdentifierExpression);
      ADSCredentialTFAValidatorInterface baseExecutorImpl = (ADSCredentialTFAValidatorInterface)new WhitelistedReflectionHandler()
         .forName(tfaType.getTFAVerifierImpl(), "", ADSCredentialTFAValidatorInterface.class.getName())
         .newInstance();
      return baseExecutorImpl.validateTFAResponse(tfaType, request, bufferId, clientIdentifierExpression, consumerName);
   }

   public static boolean deleteCredential(Long credentialId) {
      return getInstanceFromId(credentialId).deleteCredential(credentialId);
   }

   public static boolean destroyCredential(Long credentialId, String consumerName, JSONObject moduleProps) throws Exception {
      Boolean result = false;
      BaseCredentialHandler credentialHandler = getInstanceFromId(credentialId);
      BaseCredential credential = getCredential(credentialId);
      if (credential.hasExpiry()) {
         credentialHandler.revokeCredential(credentialId, consumerName, moduleProps);
      }

      return credentialHandler.deleteCredential(credentialId);
   }

   public static boolean isCredentialNameExist(JSONObject credentialProps) throws Exception {
      String linkName = credentialProps.getString("AUTH_CREDENTIAL_NAME");
      linkName = linkName.replaceAll("[^a-zA-Z0-9 ]", " ");
      linkName = linkName.replace(" ", "_");
      Criteria credentialNameExistCriteria = new Criteria(
         Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_NAME"), credentialProps.getString("AUTH_CREDENTIAL_NAME"), 0
      );
      Criteria credentialLinkNameExistCriteria = new Criteria(Column.getColumn("ADSAuthCredentials", "LINK_NAME"), linkName, 0);
      DataObject authCredentialObject = DBHandler.getPersistenceObject()
         .get("ADSAuthCredentials", credentialNameExistCriteria.or(credentialLinkNameExistCriteria));
      if (!authCredentialObject.isEmpty()) {
         Row credentialLinkNameRow = authCredentialObject.getRow("ADSAuthCredentials", credentialLinkNameExistCriteria);
         Row credentialNameRow = authCredentialObject.getRow("ADSAuthCredentials", credentialNameExistCriteria);
         if (credentialNameRow != null) {
            throw new Exception("ads.credential.common.error.name_exists");
         }

         if (credentialLinkNameRow != null) {
            throw new Exception("ads.credential.common.error.link_name_exists");
         }
      }

      return false;
   }

   public static CredentialConstants.CREDENTIAL_STATUS getCredentialStatus(Long credentialId) throws Exception {
      DataObject authCredentialObject = DBUtil.getDataObject("ADSAuthCredentials", "AUTH_CREDENTIAL_ID", credentialId);
      Row authCredentialRow = authCredentialObject.getRow("ADSAuthCredentials");
      return CredentialConstants.CREDENTIAL_STATUS.getCredentialStatus((Long)authCredentialRow.get("AUTH_CREDENTIAL_STATUS"));
   }

   public static void updateCredentialStatusFromResponse(BaseCredential baseCredential, int statusCode) {
      try {
         if (statusCode == 401 || statusCode == 403) {
            updateCredentialStatus(baseCredential, CredentialConstants.CREDENTIAL_STATUS.INACTIVE);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while updating Credential Status : " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void updateCredentialStatus(BaseCredential baseCredential, CredentialConstants.CREDENTIAL_STATUS credentialStatus) throws Exception {
      if (!baseCredential.isTempCred() && !baseCredential.getCredentialStatus().equals(credentialStatus.getStatusType())) {
         JSONObject updateObject = new JSONObject();
         updateObject.put("AUTH_CREDENTIAL_STATUS", credentialStatus.getStatusType());
         updateAuthCredentialBaseTable(baseCredential.getAuthCredentialId(), updateObject);
      }
   }

   public static JSONObject getOauthCredentialStatus(Long stateId) throws Exception {
      JSONObject authStatus = new JSONObject();

      try {
         Row stateRow = Oath2CredentialHandler.getStateRow(stateId);
         return JSONUtil.rowToJSON(stateRow);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting state Row :: " + var3.getMessage(), (Throwable)var3);
         return authStatus;
      }
   }

   public static Boolean isCredentialRenewable(Long credentialId) {
      try {
         BaseCredential credential = getCredential(credentialId);
         BaseCredentialHandler credentialHandler = credential.getCredentialHandlerInstance();
         return credentialHandler.isCredentialRenewable(credential);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred while checking if credential is renewable :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static Boolean verifyCredentialPermissions(BaseCredential credential, Long validatorId) {
      try {
         Criteria validatorCriteria = new Criteria(Column.getColumn("ADSCredentialValidatorRule", "CREDENTIAL_VALIDATOR_ID"), validatorId, 0);
         SelectQuery permissionQuery = DBUtil.getJoinQuery(
            "ADSCredentialValidatorRule", "ADSCredentialValidatorVSPermissionList", "CREDENTIAL_VALIDATOR_ID", "CREDENTIAL_VALIDATOR_ID", 2, validatorCriteria
         );
         permissionQuery.addJoin(
            new Join(
               "ADSCredentialValidatorVSPermissionList",
               "ADSCredentialPermissionList",
               new String[]{"PERMISSION_LIST_ID"},
               new String[]{"PERMISSION_LIST_ID"},
               2
            )
         );
         permissionQuery.addSelectColumn(Column.getColumn("ADSCredentialPermissionList", "*"));
         permissionQuery.addSelectColumn(Column.getColumn("ADSCredentialValidatorRule", "*"));
         DataObject permissionDO = DBHandler.getPersistenceObject().get(permissionQuery);
         String validatorClassName = (String)permissionDO.getRow("ADSCredentialValidatorRule", validatorCriteria).get("PERMISSION_VALIDATOR_IMPL");
         BasePermissionValidator permissionValidator = (BasePermissionValidator)new WhitelistedReflectionHandler()
            .forName(validatorClassName, "", BasePermissionValidator.class.getName())
            .newInstance();
         return permissionValidator.validateCredentialPermissions(credential, permissionDO);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred while check credential permissions :: " + var7.getMessage(), (Throwable)var7);
         return false;
      }
   }

   public static boolean isDuplicateCredential(Object key, String authType, Long authCredentialId) {
      try {
         return getInstanceFromType(authType).isDuplicateCredential(key, authType, authCredentialId);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking for duplicate key :: " + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }

   public static Long getAuthTypeId(String authTypeName) {
      try {
         Criteria authTypeCriteria = new Criteria(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"), authTypeName, 0);
         return (Long)DBUtil.getColumnValue("ADSAuthCredentialTypes", "AUTH_TYPE_ID", authTypeCriteria);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting auth type id :: " + var2.getMessage(), (Throwable)var2);
         return -1L;
      }
   }

   static {
      try {
         initializeCredentialConsumerMap();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while initializing Credential Consumer Map :: " + var1.getMessage(), (Throwable)var1);
      }
   }
}
