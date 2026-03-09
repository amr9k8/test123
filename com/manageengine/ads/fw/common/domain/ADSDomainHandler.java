package com.manageengine.ads.fw.common.domain;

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
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.TransactionManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSDomainHandler implements ADDiscoveryDBInterface {
   protected static final Logger LOGGER = Logger.getLogger(ADSDomainHandler.class.getName());
   public static String tableName = "ADSDomainConfiguration";
   public static String tableDCName = "ADSDCConfiguration";
   public static String credentialsTableName = "ADSCredentials";
   public static String tableForestName = "ADSForestConfiguration";
   public static final String ADSDOMAINS = "ADSDomains";
   public static final String ADS_AUTHENTICATION = CommonUtil.getApplicationDomainName();

   public static String getDomainName(Long domainId) throws DataAccessException {
      return (String)DBUtil.getFirstRow(tableName, new Criteria(Column.getColumn(tableName, "DOMAIN_ID"), domainId, 0)).get("DOMAIN_NAME");
   }

   @Override
   public void addDetails(Properties prop) throws Exception {
      addDomainDetails(prop, false);
   }

   @Override
   public Properties getDetails(String domainName) throws Exception {
      Properties prop = new Properties();
      Criteria crit = new Criteria(Column.getColumn("ADSDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0);
      DataObject dataObj = DBHandler.getPersistenceObject().get("ADSDomainConfiguration", crit);
      if (dataObj.isEmpty()) {
         prop.put("IS_DEFAULT_DOMAIN", "true");
      } else {
         prop.put("IS_DEFAULT_DOMAIN", "false");
      }

      prop.put("IS_DOMAIN_EXISTS", checkDomainExists(domainName));
      return prop;
   }

   public static String getDomainFlatName(String domainName) throws Exception {
      JSONObject domainDetails = getDomainDetails(domainName);
      return domainDetails.has("DOMAIN_FLAT_NAME") ? (String)domainDetails.get("DOMAIN_FLAT_NAME") : null;
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      deleteCredentials((String)prop.get("DOMAIN_NAME"));
   }

   public static void deleteCredentials(String domainName) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSCredentials", "DOMAIN_NAME"), domainName, 0);
      DBHandler.getPersistenceObject().delete(c);
   }

   @Override
   public ArrayList getModuleValuesList(String domainName) throws Exception {
      ArrayList list = new ArrayList();
      list.add(this.getModuleValuesProp(domainName));
      return list;
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      return getDomainCredentialValues(domainName);
   }

   protected static Criteria getDomainCriteria(String domainName) {
      Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainName, 0, false);
      criteria = criteria.or(Column.getColumn(tableName, "DOMAIN_FLAT_NAME"), domainName, 0, false);
      return criteria.or(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false);
   }

   protected static Criteria getGuidBasedDomainCriteria(String guid) {
      Criteria guidCriteria = new Criteria(Column.getColumn(tableName, "GUID"), guid, 0, false);
      return guidCriteria.or(Column.getColumn(tableName, "GUID"), null, 0);
   }

   private static boolean addDCList(List<String> dcList, Long domainId, boolean... flags) throws Exception {
      boolean added = false;
      long priority = 1L;
      DataObject dataObject = DBHandler.getPersistenceObject().constructDataObject();

      for (String dcName : dcList) {
         Row row = new Row(tableDCName);
         row.set("DOMAIN_CONTROLLER_NAME", dcName);
         row.set("PRIORITY_ID", priority);
         row.set("DOMAIN_ID", domainId);
         dataObject.addRow(row);
         priority++;
      }

      if (!dataObject.isEmpty()) {
         DBHandler.getPersistenceObject(flags).add(dataObject);
      }

      return true;
   }

   public static boolean addDomainDetails(Properties prop, boolean... flags) throws Exception {
      boolean added = false;
      String domainName = prop.getProperty("DOMAIN_NAME");
      String domainFlatName = prop.getProperty("DOMAIN_FLAT_NAME");
      String domainDNSName = prop.getProperty("DOMAIN_DNS_NAME");
      String authenticationRequired = prop.getProperty("IS_AUTHENTICATION_REQUIRED");
      String userName = prop.getProperty("USER_DISTINGUISHED_NAME");
      String password = prop.getProperty("PASSWORD");
      String isDefaultDomain = prop.getProperty("IS_DEFAULT_DOMAIN");
      String domainDnsZones = prop.getProperty("DOMAIN_DNS_ZONES");
      String guid = prop.getProperty("GUID");
      Long credentialId = null;
      Long forestId = null;
      DataObject dataObject = DBHandler.getPersistenceObject().constructDataObject();
      Row row = new Row(tableName);
      row.set("DOMAIN_NAME", domainName);
      row.set("DOMAIN_FLAT_NAME", domainFlatName);
      row.set("IS_DEFAULT_DOMAIN", isDefaultDomain);
      row.set("DOMAIN_DNS_NAME", domainDNSName);
      row.set("STATUS_MESSAGE", prop.getProperty("STATUS_MESSAGE"));
      if (prop.containsKey("DOMAIN_FUNCTIONAL_LEVEL")) {
         row.set("DOMAIN_FUNCTIONAL_LEVEL", prop.getProperty("DOMAIN_FUNCTIONAL_LEVEL"));
      }

      row.set("DEFAULT_NAMING_CONTEXT", prop.getProperty("DEFAULT_NAMING_CONTEXT"));
      row.set("IS_AUTHENTICATION_REQUIRED", authenticationRequired);
      if (prop.containsKey("FUNCTIONAL_LEVEL")) {
         row.set("DOMAIN_FUNCTIONAL_LEVEL", prop.getProperty("FUNCTIONAL_LEVEL"));
      }

      if (authenticationRequired != null && authenticationRequired.equalsIgnoreCase("true")) {
         credentialId = getCredentialId(userName, password, domainName);
      }

      row.set("CREDENTIAL_ID", credentialId);
      row.set("DOMAIN_DNS_ZONES", domainDnsZones);
      forestId = addForestDetails(prop, credentialId, flags);
      row.set("FOREST_ID", forestId);
      if (guid != null) {
         row.set("GUID", guid);
      }

      dataObject.addRow(row);
      DBHandler.getPersistenceObject(flags).add(dataObject);

      try {
         ArrayList dcList = (ArrayList)prop.get("DOMAIN_CONTROLLER_LIST");
         if (!(dcList.get(0) instanceof Properties)) {
            addDCList(dcList, (Long)row.get("DOMAIN_ID"), flags);
         } else {
            Properties dcDetails = (Properties)dcList.get(0);
            if (dcDetails.containsKey("PRIORITY_ID")) {
               addDCs(dcList, (Long)row.get("DOMAIN_ID"));
            } else {
               ArrayList dcNameList = new ArrayList();

               for (int i = 0; i < dcList.size(); i++) {
                  dcDetails = (Properties)dcList.get(i);
                  dcNameList.add(dcDetails.getProperty("DOMAIN_CONTROLLER_NAME"));
               }

               addDCList(dcNameList, (Long)row.get("DOMAIN_ID"), flags);
            }
         }
      } catch (Exception var20) {
         List<String> dcListx = (List<String>)prop.get("DOMAIN_CONTROLLER_LIST");
         addDCList(dcListx, (Long)row.get("DOMAIN_ID"), flags);
      }

      added = true;
      addDomains(domainName, domainFlatName, domainDNSName);
      return added;
   }

   public static void addDomains(String domainName, String domainFlatName, String domainDNSName) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSDomains", "DOMAIN_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSDomains", "DOMAIN_NAME"), domainFlatName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSDomains", "DOMAIN_NAME"), domainDNSName, 0, false);
         DataObject dataObj = DBHandler.getPersistenceObject().get("ADSDomains", criteria);
         if (dataObj.isEmpty()) {
            Row row = new Row("ADSDomains");
            row.set("DOMAIN_NAME", domainName);
            dataObj.addRow(row);
            DBHandler.getPersistenceObject().add(dataObj);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while adding domains : ", (Throwable)var6);
      }
   }

   public static void changeDomainStatus(Properties prop) throws Exception {
      String domainName = prop.getProperty("DOMAIN_NAME");
      int status = Integer.parseInt(prop.getProperty("ADMIN_STATUS"));
      Criteria crt = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
      DataObject dataObj = DBHandler.getPersistenceObject().get(tableName, crt);
      if (!dataObj.isEmpty()) {
         Row row = dataObj.getFirstRow(tableName);
         row.set("ADMIN_STATUS", status);
         dataObj.updateRow(row);
         DBHandler.getPersistenceObject().update(dataObj);
      }
   }

   public static Long getDomainUID(String domainName) {
      Long domainUID = null;

      try {
         DataObject dataObj = DBHandler.getCachedReadPersistence().get("ADSDomains", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Criteria criteria = new Criteria(Column.getColumn("ADSDomains", "DOMAIN_NAME"), domainName, 0, false);
            Row r = dataObj.getRow("ADSDomains", criteria);
            if (r != null) {
               domainUID = (Long)r.get("DOMAIN_UID");
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting domain UID : ", (Throwable)var5);
      }

      return domainUID;
   }

   public static Map<String, String> getDomainCredential(Long domainId) throws Exception {
      JSONObject domainDetails = getDomainDetailsFromID(domainId);
      String domainName = domainDetails.get("DOMAIN_FLAT_NAME").toString();
      Properties domainCredentialValues = getDomainCredentialValues(domainName);
      boolean isAuthReq = Boolean.parseBoolean(domainCredentialValues.get("IS_AUTHENTICATION_REQUIRED").toString());
      String userName = (String)(!isAuthReq ? "" : domainCredentialValues.get("USER_NAME"));
      String password = (String)(!isAuthReq ? "" : domainCredentialValues.get("PASSWORD"));
      Map<String, String> credentials = new HashMap<>();
      credentials.put("DOMAIN", domainName);
      credentials.put("USERNAME", userName);
      credentials.put("PASSWORD", password);
      return credentials;
   }

   public static Long addForestDetails(Properties prop, Long credentialId, boolean... flags) throws Exception {
      Long forestId = null;

      try {
         DataObject dataObj = null;
         Row r = new Row("ADSForestConfiguration");
         if (prop.getProperty("FOREST_DN") != null) {
            r.set("FOREST_NAME", prop.getProperty("FOREST_NAME"));
         }

         if (prop.getProperty("FOREST_DN") != null) {
            r.set("FOREST_DN", prop.getProperty("FOREST_DN"));
         }

         r.set("ROOT_DOMAIN_NAMING_CONTEXT", prop.getProperty("ROOT_DOMAIN_NAMING_CONTEXT"));
         r.set("SCHEMA_NAMING_CONTEXT", prop.getProperty("SCHEMA_NAMING_CONTEXT"));
         r.set("CONFIGURATION_NAMING_CONTEXT", prop.getProperty("CONFIGURATION_NAMING_CONTEXT"));
         r.set("FOREST_DNS_ZONES", prop.getProperty("FOREST_DNS_ZONES"));
         r.set("CREDENTIAL_ID", credentialId);
         if (prop.getProperty("FOREST_NAME") != null) {
            dataObj = DBHandler.getPersistenceObject().constructDataObject();
            if (dataObj.isEmpty()) {
               dataObj.addRow(r);
               DBHandler.getPersistenceObject(flags).add(dataObj);
               forestId = (Long)r.get("FOREST_ID");
            } else {
               Row row = dataObj.getFirstRow("ADSForestConfiguration");
               forestId = (Long)row.get("FOREST_ID");
            }
         } else if (prop.containsKey("ROOT_DOMAIN_NAMING_CONTEXT")) {
            dataObj = DBHandler.getPersistenceObject().constructDataObject();
            dataObj.addRow(r);
            DBHandler.getPersistenceObject(flags).add(dataObj);
            forestId = (Long)r.get("FOREST_ID");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while inserting in ADDFORESTCONFIGURATION  table :", (Throwable)var7);
      }

      return forestId;
   }

   public static Long getForestId(String domainName) throws Exception {
      Long forestId = null;
      Column col = Column.getColumn(tableName, "DOMAIN_NAME");
      Criteria criteria = new Criteria(col, domainName, 0);
      DataObject dataObj = DBHandler.getPersistenceObject().get(tableName, criteria);
      if (!dataObj.isEmpty()) {
         Row r = dataObj.getFirstRow(tableName);
         forestId = (Long)r.get("FOREST_ID");
      }

      return forestId;
   }

   public static boolean checkDomainExists(String domainName) throws Exception {
      return checkDomainExists(domainName, null);
   }

   public static boolean checkDomainExists(String domainName, String guid) throws Exception {
      JSONObject domainDetails = getDomainDetails(domainName, guid);
      return domainDetails.has("DOMAIN_NAME");
   }

   private static boolean deleteDCList(Long domainId) {
      boolean deleted = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableDCName, "DOMAIN_ID"), domainId, 0);
         DBHandler.getPersistenceObject().delete(criteria);
         deleted = true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting DCs List : ", (Throwable)var3);
      }

      return deleted;
   }

   public static boolean deleteDomain(String domainName, boolean... flags) throws Exception {
      boolean deleted = false;
      Persistence persistence = DBHandler.getPersistenceObject(flags);
      Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
      persistence.delete(criteria);
      return true;
   }

   public static JSONObject getCredential(Long credentialId) {
      JSONObject result = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn(credentialsTableName, "CREDENTIAL_ID"), credentialId, 0);
         DataObject dataObject = DBHandler.getPersistenceObject().get(credentialsTableName, criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(credentialsTableName);
            List<String> columns = row.getColumns();
            result = new JSONObject();

            for (String column : columns) {
               result.put(column, row.get(column));
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting credentials : ", (Throwable)var8);
      }

      return result;
   }

   public static Long getCredentialId(String username, String password, String domainName) {
      Long result = -1L;

      try {
         Criteria criteria = new Criteria(Column.getColumn(credentialsTableName, "USER_NAME"), username, 0);
         criteria = criteria.and(Column.getColumn(credentialsTableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dataObject = DBHandler.getPersistenceObject().get(credentialsTableName, criteria);
         if (dataObject.isEmpty()) {
            DataObject var9 = new WritableDataObject();
            Row row = new Row(credentialsTableName);
            row.set("USER_NAME", username);
            row.set("PASSWORD", password);
            row.set("DOMAIN_NAME", domainName);
            var9.addRow(row);
            DBHandler.getPersistenceObject().add(var9);
            result = (Long)row.get("CREDENTIAL_ID");
         } else {
            Row row = dataObject.getFirstRow(credentialsTableName);
            row.set("PASSWORD", password);
            dataObject.updateRow(row);
            DBHandler.getPersistenceObject().update(dataObject);
            result = (Long)row.get("CREDENTIAL_ID");
         }
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting credentials ID: ", (Throwable)var7);
      }

      return result;
   }

   public static List<String> getDCList(String domainName) {
      return getDCList(domainName, null);
   }

   public static List<String> getDCList(String domainName, String guid) {
      List<String> dcList = new ArrayList<>();

      try {
         JSONObject domainDetails = getDomainDetails(domainName, guid);
         if (domainDetails.has("DC_LIST")) {
            dcList = (List<String>)domainDetails.get("DC_LIST");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting DC List: ", (Throwable)var4);
      }

      return dcList;
   }

   public static List<String> getDomainConfigurationList(String domainName) {
      return getDomainConfigurationList(domainName, null);
   }

   public static List<String> getDomainConfigurationList(String domainName, String guid) {
      List<String> dcList = new ArrayList<>();

      try {
         Criteria criteria = getDomainCriteria(domainName);
         if (guid != null) {
            criteria = criteria.and(getGuidBasedDomainCriteria(guid));
         }

         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Column domainCols = Column.getColumn(tableName, "*");
         Column dcCols = Column.getColumn(tableDCName, "*");
         ArrayList colList = new ArrayList();
         colList.add(domainCols);
         colList.add(dcCols);
         sq.addSelectColumns(colList);
         sq.setCriteria(criteria);
         sq.addJoin(new Join(tableName, tableDCName, new String[]{"DOMAIN_ID"}, new String[]{"DOMAIN_ID"}, 1));
         SortColumn sortCol = new SortColumn(Column.getColumn(tableDCName, "PRIORITY_ID"), true);
         sq.addSortColumn(sortCol);
         DataObject dataObject = DBHandler.getPersistenceObject().get(sq);
         Iterator iterator = dataObject.getRows(tableDCName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            dcList.add((String)row.get("DOMAIN_CONTROLLER_NAME"));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while getting Domain Configuration List", (Throwable)var12);
      }

      return dcList;
   }

   public static List<String> getDomainConfigurationList(Long domainId) {
      List<String> dcList = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_ID"), domainId, 0);
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Column domainCols = Column.getColumn(tableName, "*");
         Column dcCols = Column.getColumn(tableDCName, "*");
         ArrayList colList = new ArrayList();
         colList.add(domainCols);
         colList.add(dcCols);
         sq.addSelectColumns(colList);
         sq.setCriteria(criteria);
         sq.addJoin(new Join(tableName, tableDCName, new String[]{"DOMAIN_ID"}, new String[]{"DOMAIN_ID"}, 1));
         SortColumn sortCol = new SortColumn(Column.getColumn(tableDCName, "PRIORITY_ID"), true);
         sq.addSortColumn(sortCol);
         DataObject dataObject = DBHandler.getPersistenceObject().get(sq);
         Iterator iterator = dataObject.getRows(tableDCName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            dcList.add((String)row.get("DOMAIN_CONTROLLER_NAME"));
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while getting domain configuration list : ", (Throwable)var11);
      }

      return dcList;
   }

   public static JSONObject getDefaultDomainDetails() {
      JSONObject domainDetails = null;

      try {
         domainDetails = getDomainDetails(true).getJSONObject(0);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting default domain details: ", (Throwable)var2);
      }

      return domainDetails;
   }

   public static String getDefaultDomainName() {
      String domainName = null;

      try {
         domainName = getDefaultDomainDetails().optString("DOMAIN_NAME", null);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting default domain name: ", (Throwable)var2);
      }

      return domainName;
   }

   public static Properties getDomainCredentialValues(String domainName) throws Exception {
      return getDomainCredentialValues(domainName, null);
   }

   public static Properties getDomainCredentialValues(String domainName, String guid) throws Exception {
      Criteria criteria = getDomainCriteria(domainName);
      if (guid != null) {
         Criteria guidCrit = getGuidBasedDomainCriteria(guid);
         criteria = criteria.and(guidCrit);
      }

      JSONObject domainData = new JSONObject();
      domainData.put("DOMAIN_NAME", domainName);
      domainData.put("CRITERIA", criteria);
      domainData.put("GUID", guid);
      return getDomainCredentialValues(domainData);
   }

   public static Properties getDomainCredentialValues(Long domainId) throws Exception {
      JSONObject domainData = new JSONObject();
      domainData.put("DOMAIN_ID", domainId);
      domainData.put("CRITERIA", new Criteria(Column.getColumn(tableName, "DOMAIN_ID"), domainId, 0));
      return getDomainCredentialValues(domainData);
   }

   private static Properties getDomainCredentialValues(JSONObject domainData) throws Exception {
      Properties p = new Properties();
      String className = CommonUtil.getProductParamValue("ADS_DOMAIN_IMPL_CLASS");
      if (className != null) {
         Class classToInvoke = Class.forName(className);
         ADSDomainInterface domainAPI = (ADSDomainInterface)classToInvoke.newInstance();
         p = domainData.has("DOMAIN_ID")
            ? domainAPI.getDomainCredentialValues(domainData.getLong("DOMAIN_ID"))
            : domainAPI.getDomainCredentialValues(domainData.getString("DOMAIN_NAME"), domainData.optString("GUID"));
      } else {
         int error_code = 0;

         try {
            Criteria criteria = (Criteria)domainData.get("CRITERIA");
            SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
            Column c1 = new Column(tableName, "*");
            Column c2 = new Column(credentialsTableName, "*");
            Column c3 = new Column(tableForestName, "*");
            ArrayList colList = new ArrayList();
            colList.add(c1);
            colList.add(c2);
            colList.add(c3);
            sq.addSelectColumns(colList);
            sq.setCriteria(criteria);
            Join join1 = new Join(tableName, tableForestName, new String[]{"FOREST_ID"}, new String[]{"FOREST_ID"}, 1);
            sq.addJoin(join1);
            Join join2 = new Join(tableName, credentialsTableName, new String[]{"CREDENTIAL_ID"}, new String[]{"CREDENTIAL_ID"}, 1);
            sq.addJoin(join2);
            DataObject dataObj = DBHandler.getPersistenceObject().get(sq);
            Row r = dataObj.getRow(tableName);
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }

            if (p.get("FOREST_ID") != null) {
               r = dataObj.getRow(tableForestName);
               columnNames = r.getColumns();

               for (int ix = 0; ix < columnNames.size(); ix++) {
                  String columnName = (String)columnNames.get(ix);
                  if (r.get(columnName) != null) {
                     p.put(columnName, r.get(columnName));
                  }
               }
            }

            if (!p.getProperty("IS_AUTHENTICATION_REQUIRED").equalsIgnoreCase("true")) {
               p.put("USER_NAME", "****");
               p.put("USER_DISTINGUISHED_NAME", "****");
               p.put("PASSWORD", "****");
            } else {
               r = dataObj.getRow(credentialsTableName);
               columnNames = r.getColumns();

               for (int ixx = 0; ixx < columnNames.size(); ixx++) {
                  String columnName = (String)columnNames.get(ixx);
                  if (r.get(columnName) != null) {
                     p.put(columnName, r.get(columnName));
                  }
               }

               String encryptedPassword = (String)p.get("PASSWORD");
               if (encryptedPassword != null) {
                  p.put("PASSWORD", encryptedPassword);
               }

               String userName = (String)p.get("USER_NAME");
               p.put("USER_DISTINGUISHED_NAME", userName);
               int backSlashindex = userName.indexOf("\\");
               int atIndex = userName.indexOf("@");
               if (backSlashindex != -1) {
                  userName = userName.substring(backSlashindex + 1);
               } else if (atIndex != -1) {
                  userName = userName.substring(0, atIndex);
               }

               p.put("USER_NAME", userName);
            }

            p.put("DOMAIN_CONTROLLER_LIST", getDCList((String)p.get("DOMAIN_NAME"), (String)p.get("GUID")));
            String userDomain = (String)p.get("DOMAIN_NAME");
            p.put("USER_DOMAIN_NAME", userDomain);
            p.put("SSL", String.valueOf(isLDAPSSLEnabled((String)p.get("DOMAIN_NAME"), (String)p.get("GUID"))));
         } catch (Exception var19) {
            LOGGER.log(Level.SEVERE, "Exception while getting domain credential values: ", (Throwable)var19);
            if (error_code == 1) {
               throw new Exception("ads.error.product_settings.general.sso.no_credentials_found");
            }

            throw var19;
         }
      }

      return p;
   }

   public static JSONArray getDomainDetails() {
      return getDomainDetails(false);
   }

   public static JSONArray getDomainDetails(boolean defaultDomain) {
      JSONArray domainList = new JSONArray();

      try {
         Criteria crit = null;
         if (defaultDomain) {
            crit = new Criteria(Column.getColumn(tableName, "IS_DEFAULT_DOMAIN"), defaultDomain, 0);
         }

         DataObject dataObject = DBHandler.getPersistenceObject().get(tableName, crit);
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row domainRow = (Row)iterator.next();
            JSONObject domainDetails = getDomainDetails((String)domainRow.get("DOMAIN_NAME"));
            domainList.put(domainDetails);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting domain details: ", (Throwable)var7);
      }

      return domainList;
   }

   public static JSONObject getDomainDetails(String domainName) {
      return getDomainDetails(domainName, null);
   }

   public static JSONObject getDomainDetails(String domainName, String guid) {
      JSONObject domainDetails = new JSONObject();

      try {
         String className = CommonUtil.getProductParamValue("ADS_DOMAIN_IMPL_CLASS");
         if (className != null) {
            Class classToInvoke = Class.forName(className);
            ADSDomainInterface domainAPI = (ADSDomainInterface)classToInvoke.newInstance();
            domainDetails = domainAPI.getDomainDetails(domainName, guid);
         } else {
            Criteria criteria = getDomainCriteria(domainName);
            if (guid != null) {
               Criteria guidCriteria = getGuidBasedDomainCriteria(guid);
               criteria = criteria.and(guidCriteria);
            }

            DataObject dataObj = DBHandler.getPersistenceObject().get(tableName, criteria);
            if (!dataObj.isEmpty()) {
               JSONUtil.getTableFirstRowInJSON(dataObj, tableName, domainDetails);
               if (domainDetails.has("CREDENTIAL_ID")) {
                  criteria = new Criteria(Column.getColumn(credentialsTableName, "CREDENTIAL_ID"), domainDetails.get("CREDENTIAL_ID"), 0);
                  dataObj = DBHandler.getPersistenceObject().get(credentialsTableName, criteria);
                  JSONUtil.getTableFirstRowInJSON(dataObj, credentialsTableName, domainDetails);
               }
            }
         }

         if (!domainDetails.has("DC_LIST")) {
            List<String> dcList = null;
            if (domainDetails.has("DOMAIN_ID")) {
               dcList = getDomainConfigurationList(Long.parseLong(domainDetails.get("DOMAIN_ID").toString()));
            } else {
               dcList = getDomainConfigurationList(domainName, guid);
            }

            domainDetails.putOpt("DC_LIST", !dcList.isEmpty() ? dcList : null);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getDomainDetails(String domainName, String guid): ", (Throwable)var6);
      }

      return domainDetails;
   }

   public static JSONArray getAllDomainDetails() {
      JSONArray domainList = new JSONArray();

      try {
         String className = CommonUtil.getProductParamValue("ADS_DOMAIN_IMPL_CLASS");
         if (className != null) {
            Class classToInvoke = Class.forName(className);
            ADSDomainInterface domainAPI = (ADSDomainInterface)classToInvoke.newInstance();
            domainList = domainAPI.getAllDomainDetails();
         } else {
            domainList = getDomainDetails(false);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting all domain details", (Throwable)var4);
      }

      return domainList;
   }

   public static JSONArray getAllDomainDetails(Long loginId) {
      JSONArray domainList = new JSONArray();

      try {
         String className = CommonUtil.getProductParamValue("ADS_DOMAIN_IMPL_CLASS");
         if (className != null) {
            Class classToInvoke = Class.forName(className);
            ADSDomainInterface domainAPI = (ADSDomainInterface)classToInvoke.newInstance();
            domainList = domainAPI.getAllDomainDetails(loginId);
         } else {
            domainList = getDomainDetails(false);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting all domain details", (Throwable)var5);
      }

      return domainList;
   }

   public static JSONObject getForestDetailsFromID(String forestID) {
      JSONObject forestDetails = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableForestName, "FOREST_ID"), forestID, 0, false);
         DataObject dataObj = DBHandler.getPersistenceObject().get(tableForestName, criteria);
         if (!dataObj.isEmpty()) {
            forestDetails = new JSONObject();
            Row row = dataObj.getFirstRow(tableForestName);

            for (String col : row.getColumns()) {
               forestDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting forest details id", (Throwable)var8);
      }

      return forestDetails;
   }

   public static JSONObject getDomainDetailsFromID(Long domainID) {
      JSONObject domainDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_ID"), domainID, 0, false);
         DataObject dataObj = DBHandler.getPersistenceObject().get(tableName, criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow(tableName);

            for (String col : row.getColumns()) {
               domainDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting domain details from ID", (Throwable)var8);
      }

      return domainDetails;
   }

   public static boolean setDefaultDomain(String domainName, boolean... flags) throws Exception {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dataObj = DBHandler.getPersistenceObject(flags).get(tableName, criteria);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow(tableName);
            r.set("IS_DEFAULT_DOMAIN", "true");
            dataObj.updateRow(r);
            DBHandler.getPersistenceObject(flags).update(dataObj);
            updateOtherDomainDefaultStatus(domainName, flags);
         }

         return true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while setting default domain: ", (Throwable)var5);
         return false;
      }
   }

   public static void updateCredentialsForForest(Long forestId, Long credentialId) {
      try {
         Criteria c = new Criteria(Column.getColumn(tableForestName, "FOREST_ID"), forestId, 0);
         DataObject dataObj = DBHandler.getPersistenceObject().get(tableForestName, c);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow(tableForestName);
            r.set("CREDENTIAL_ID", credentialId);
            dataObj.updateRow(r);
            DBHandler.getPersistenceObject().update(dataObj);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while updating credentials for forest: ", (Throwable)var5);
      }
   }

   public static void addDCs(ArrayList dcList, Long domainId) throws Exception {
      DataObject dataObject = DBHandler.getPersistenceObject().constructDataObject();

      for (int i = 0; i < dcList.size(); i++) {
         Properties p = (Properties)dcList.get(i);
         Row row = new Row(tableDCName);
         row.set("DOMAIN_CONTROLLER_NAME", (String)p.get("DOMAIN_CONTROLLER_NAME"));
         row.set("PRIORITY_ID", (Long)p.get("PRIORITY_ID"));
         if (p.get("MESSAGE") != null) {
            row.set("MESSAGE", (String)p.get("MESSAGE"));
         }

         row.set("DOMAIN_ID", domainId);
         dataObject.addRow(row);
      }

      if (!dataObject.isEmpty()) {
         DBHandler.getPersistenceObject().add(dataObject);
      }
   }

   public static boolean updateDomainDetails(Properties prop, boolean... flags) throws Exception {
      boolean updated = false;

      try {
         String domainName = prop.getProperty("DOMAIN_NAME");
         String domainFlatName = prop.getProperty("DOMAIN_FLAT_NAME");
         String domainDNSName = prop.getProperty("DOMAIN_DNS_NAME");
         String defaultNamingContext = prop.getProperty("DEFAULT_NAMING_CONTEXT");
         String authenticationRequired = prop.getProperty("IS_AUTHENTICATION_REQUIRED");
         String skipAuthenticationUpdate = prop.getProperty("SKIP_AUTHENTICATION_UPDATE");
         String userName = prop.getProperty("USER_DISTINGUISHED_NAME");
         String password = prop.getProperty("PASSWORD");
         String statusMessage = prop.getProperty("STATUS_MESSAGE");
         String guid = prop.getProperty("GUID");
         Persistence persistence = DBHandler.getPersistenceObject(flags);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         if (guid != null) {
            criteria = criteria.and(getGuidBasedDomainCriteria(guid));
         }

         DataObject dataObject = persistence.get(tableName, criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(tableName);
            Long domainId = (Long)row.get("DOMAIN_ID");
            Long forestId = (Long)row.get("FOREST_ID");
            Long credentialId = null;
            if (!"true".equalsIgnoreCase(skipAuthenticationUpdate)) {
               if (authenticationRequired.equalsIgnoreCase("true")) {
                  credentialId = getCredentialId(userName, password, domainName);
               }

               row.set("IS_AUTHENTICATION_REQUIRED", authenticationRequired);
               row.set("CREDENTIAL_ID", credentialId);
               updateCredentialsForForest(forestId, credentialId);
            }

            if (domainFlatName != null) {
               row.set("DOMAIN_FLAT_NAME", domainFlatName);
            }

            if (domainDNSName != null) {
               row.set("DOMAIN_DNS_NAME", domainDNSName);
            }

            if (defaultNamingContext != null) {
               row.set("DEFAULT_NAMING_CONTEXT", defaultNamingContext);
            }

            if (guid != null) {
               row.set("GUID", guid);
            }

            row.set("STATUS_MESSAGE", statusMessage);
            dataObject.updateRow(row);
            DBHandler.getPersistenceObject(flags).update(dataObject);
            ArrayList dcList = (ArrayList)prop.get("DOMAIN_CONTROLLER_LIST");
            if (dcList.size() > 0) {
               TransactionManager txn = DataAccess.getTransactionManager();

               try {
                  txn.begin();
                  deleteDCList(domainId);
                  addDCs(dcList, domainId);
                  txn.commit();
               } catch (Exception var23) {
                  LOGGER.log(Level.SEVERE, "Error in updating the DC List . Reason:", (Throwable)var23);
                  txn.rollback();
               }
            } else {
               LOGGER.log(Level.WARNING, "Error in updating the DC List . Reason : DC List is Empty");
            }

            updated = true;
         }
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Exception while updating domain details: ", (Throwable)var24);
      }

      return updated;
   }

   private static void updateOtherDomainDefaultStatus(String domainName, boolean... flags) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 1);
         criteria = criteria.and(Column.getColumn(tableName, "IS_DEFAULT_DOMAIN"), "true", 0);
         DataObject dataObject = DBHandler.getPersistenceObject(flags).get(tableName, criteria);
         Iterator rows = dataObject.getRows(tableName);

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            row.set("IS_DEFAULT_DOMAIN", "false");
            dataObject.updateRow(row);
         }

         DBHandler.getPersistenceObject(flags).update(dataObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while updating other domain's default status: ", (Throwable)var6);
      }
   }

   public static ArrayList getDomainIDList(ArrayList domainNameList) throws Exception {
      String tableName = "ADSDomainConfiguration";
      Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainNameList.toArray(new String[domainNameList.size()]), 8, false);
      DataObject dObj = DBHandler.getPersistenceObject().get(tableName, crit);
      ArrayList domainIDList = new ArrayList();
      if (!dObj.isEmpty()) {
         for (int i = 0; i < domainNameList.size(); i++) {
            String domainName = (String)domainNameList.get(i);
            Row r = dObj.getRow(tableName, new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false));
            if (r != null) {
               domainIDList.add(String.valueOf(r.get("DOMAIN_ID")));
            }
         }
      }

      return domainIDList;
   }

   public static ArrayList getList(String tableName, Criteria c) throws Exception {
      ArrayList resultList = new ArrayList();
      DataObject dataObj = DBHandler.getPersistenceObject().get(tableName, c);
      if (!dataObj.isEmpty()) {
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            List columnNames = r.getColumns();
            Properties p = new Properties();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }

            resultList.add(p);
         }
      }

      return resultList;
   }

   public static void updateLDAPSSL(JSONArray selectedDomains) {
      try {
         if (selectedDomains != null) {
            DataObject dataObject = DBHandler.getPersistenceObject().get(tableName, (Criteria)null);
            Iterator<?> itr = dataObject.getRows(tableName, (Criteria)null);

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String domainName = (String)row.get("DOMAIN_DNS_NAME");
               if (JSONUtil.hasObject(selectedDomains, domainName)) {
                  if (!(Boolean)row.get("IS_LDAP_SSL_ENABLED")) {
                     row.set("IS_LDAP_SSL_ENABLED", Boolean.TRUE);
                     dataObject.updateRow(row);
                  }
               } else if ((Boolean)row.get("IS_LDAP_SSL_ENABLED")) {
                  row.set("IS_LDAP_SSL_ENABLED", Boolean.FALSE);
                  dataObject.updateRow(row);
               }
            }

            DBHandler.getPersistenceObject().update(dataObject);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in setting LDAP SSL Value  ", (Throwable)var5);
      }
   }

   public static void updateLDAPSSL(String domainName, boolean value, boolean... flags) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dataObject = DBHandler.getPersistenceObject(flags).get(tableName, crit);
         Row r = dataObject.getRow(tableName);
         r.set("IS_LDAP_SSL_ENABLED", value);
         dataObject.updateRow(r);
         DBHandler.getPersistenceObject(flags).update(dataObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "error in updating LDAP SSL Value ", (Throwable)var6);
      }
   }

   public static boolean isLDAPSSLEnabled(String domainName) {
      return isLDAPSSLEnabled(domainName, null);
   }

   public static boolean isLDAPSSLEnabled(String domainName, String guid) {
      boolean isSSLEnabled = false;

      try {
         if (domainName != null) {
            Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
            if (guid != null) {
               Criteria guidCrit = getGuidBasedDomainCriteria(guid);
               crit = crit.and(guidCrit);
            }

            DataObject dataObject = DBHandler.getPersistenceObject().get(tableName, crit);
            Row row = dataObject.getFirstRow(tableName);
            isSSLEnabled = (Boolean)row.get("IS_LDAP_SSL_ENABLED");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error Getting LDAPS STATUS", (Throwable)var6);
      }

      return isSSLEnabled;
   }

   public static JSONArray getAllowedDomainsList(String domainName) {
      JSONArray domainList = new JSONArray();

      try {
         Criteria crit = null;
         if (domainName != null && !domainName.equals(ADS_AUTHENTICATION)) {
            crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         }

         DataObject dataObject = DBHandler.getPersistenceObject().get(tableName, crit);
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            JSONObject domainDetails = new JSONObject();
            Row domainRow = (Row)iterator.next();

            for (String col : domainRow.getColumns()) {
               domainDetails.put(col, domainRow.get(col));
            }

            domainList.put(domainDetails);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while getting allowed domains list", (Throwable)var10);
      }

      return domainList;
   }

   public static JSONArray getAllowedDomainsList() {
      return getAllowedDomainsList(null);
   }

   public static ArrayList<String> getAllowedDomainList(Long loginId) {
      ArrayList<String> domainList = new ArrayList<>();
      JSONArray domainDetails = getAllDomainDetails(loginId);

      for (int i = 0; i < domainDetails.length(); i++) {
         JSONObject domainDetail = domainDetails.optJSONObject(i);
         domainList.add(domainDetail.optString("DOMAIN_DNS_NAME"));
      }

      return domainList;
   }

   public static Long getDomainId(String domainName) {
      try {
         return getDomainDetails(domainName).optLong("DOMAIN_ID");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while retrieving Domain ID for Domain:" + domainName, (Throwable)var2);
         return null;
      }
   }
}
