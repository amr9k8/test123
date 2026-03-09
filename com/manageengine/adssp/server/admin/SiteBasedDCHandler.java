package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.domain.dcconfiguration.DCConfigUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import java.sql.Connection;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SiteBasedDCHandler {
   private static Logger logger = Logger.getLogger(SiteBasedDCHandler.class.getName());
   public static final String OU_CONFIGURATION = "SSPOUConfiguration";
   public static final String OU_DC_MAPPING = "SSPOUDCMapping";
   public static final String ADSM_DOMAIN_DETAILS = "ADSMDomainGeneralDetails";
   public static final String ADSM_OU_DETAILS = "ADSMOUDetails";
   public static final String ADSM_DC_CONFIGURATION = "ADSMDCConfiguration";
   public static final String DOMAIN_VS_DC_UPDATER = "SSPDomainVsDCUpdater";

   public static JSONObject updateDCForOU(JSONObject ouAndDcData, String domainName, boolean overWriteDCUpdater, ADSSPResourceBundle rb) {
      JSONObject responseObject = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         String[] objectGuid = JSONObject.getNames(ouAndDcData);
         String[] moifiedGuid = new String[objectGuid.length];
         int i = 0;
         int j = 0;
         boolean isDataModified = false;

         for (String guid : objectGuid) {
            boolean isInherit = ouAndDcData.getJSONObject(guid).optBoolean("INHERIT");
            boolean isModified = ouAndDcData.getJSONObject(guid).optBoolean("IS_MODIFIED");
            JSONArray dcList = ouAndDcData.getJSONObject(guid).getJSONArray("SEL_DCs");
            if (isModified) {
               isDataModified = true;
               moifiedGuid[i++] = objectGuid[j];
               Row ouConfigurationRow = new Row("SSPOUConfiguration");
               ouConfigurationRow.set("OBJECT_GUID", guid);
               ouConfigurationRow.set("INHERIT_CHILD_OUS", isInherit);
               ouConfigurationRow.set("DOMAIN_NAME", domainName);
               dataObject.addRow(ouConfigurationRow);

               for (int priority = 0; priority < dcList.length(); priority++) {
                  Row ouDcMappingRow = new Row("SSPOUDCMapping");
                  ouDcMappingRow.set("CONFIG_ID", ouConfigurationRow.get("CONFIG_ID"));
                  ouDcMappingRow.set("DC_NAME", dcList.getString(priority));
                  ouDcMappingRow.set("PRIORITY_ID", priority + 1);
                  dataObject.addRow(ouDcMappingRow);
               }
            }

            j++;
         }

         if (isDataModified) {
            Criteria criteria = new Criteria(Column.getColumn("SSPOUConfiguration", "OBJECT_GUID"), moifiedGuid, 8, false);
            CommonUtil.getPersistence(new boolean[0]).delete(criteria);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         }

         updateOverWriteDCUpdater(domainName, overWriteDCUpdater);
         responseObject.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception while updating DC for OU:: " + var21.getMessage(), (Throwable)var21);
         responseObject.put("eSTATUS", rb.getString("adssp.common.text.failure"));
      }

      return responseObject;
   }

   public static void updateOverWriteDCUpdater(String domainName, boolean overWriteDCUpdater) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPDomainVsDCUpdater"));
         selectQuery.addSelectColumn(Column.getColumn("SSPDomainVsDCUpdater", "DOMAIN_NAME"));
         Criteria criteria = new Criteria(Column.getColumn("SSPDomainVsDCUpdater", "DOMAIN_NAME"), domainName, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row domainVsDCUpdaterRow = dataObject.getRow("SSPDomainVsDCUpdater");
            domainVsDCUpdaterRow.set("OVERRIDE_DC_UPDATER", overWriteDCUpdater);
            dataObject.updateRow(domainVsDCUpdaterRow);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         } else {
            Row domainVsDCUpdaterRow = new Row("SSPDomainVsDCUpdater");
            domainVsDCUpdaterRow.set("DOMAIN_NAME", domainName);
            domainVsDCUpdaterRow.set("OVERRIDE_DC_UPDATER", overWriteDCUpdater);
            dataObject.addRow(domainVsDCUpdaterRow);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while updating the over write DC updater:: " + var6.getMessage());
      }
   }

   public static void clearDeletedDcInDcMappingTable(String domainName) {
      try {
         JSONArray dcList = DCConfigUtil.getDefaultDCsOfDomain(domainName).getJSONArray("ALL_DCs");
         String[] list = new String[dcList.length()];

         for (int i = 0; i < dcList.length(); i++) {
            list[i] = (String)dcList.get(i);
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOUDCMapping");
         Join join = new Join("SSPOUDCMapping", "SSPOUConfiguration", new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 1);
         deleteQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("SSPOUDCMapping", "DC_NAME"), list, 9, false);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPOUConfiguration", "DOMAIN_NAME"), domainName, 0, false));
         deleteQuery.setCriteria(criteria);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteQuery);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while clearing deleted DC mapping table:: " + var6.getMessage());
      }
   }

   public static JSONObject getDCsForGUID(String selectedGuid, String domainName, JSONObject navigationAndSearchData) {
      JSONObject selectedDCsDetails = new JSONObject();
      new JSONArray();
      Long configId = null;
      boolean inheritChildOUs = true;

      try {
         boolean isOverWriteDCUpdater = isOverWriteEnabled(domainName);
         selectedDCsDetails.put("OVER_WRITE_DC", isOverWriteDCUpdater);
         configId = getConfigIdForOU(selectedGuid, domainName);
         JSONArray dcList = configId != null ? getDCsForConfigID(configId) : DCConfigUtil.getDefaultDCsOfDomain(domainName).getJSONArray("ALL_DCs");
         dcList = dcList != null && dcList.length() != 0 ? dcList : DCConfigUtil.getDefaultDCsOfDomain(domainName).getJSONArray("ALL_DCs");
         JSONObject dcData = DCConfigUtil.getDCsOfDomain(domainName, navigationAndSearchData);
         selectedDCsDetails.put("SEL_DCs", dcList);
         selectedDCsDetails.put("ALL_DCs", dcData.get("ALL_DCs"));
         inheritChildOUs = configId != null ? getIsInheritChildOUs(configId) : inheritChildOUs;
         selectedDCsDetails.put("INHERIT", inheritChildOUs);
         selectedDCsDetails.put("NAVIGATION_DETAILS", dcData.get("NAVIGATION_DETAILS"));
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while getting the DC for guid:: " + var9.getMessage());
      }

      return selectedDCsDetails;
   }

   public static boolean getIsInheritChildOUs(Long configId) {
      boolean inheritChildOUs = true;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPOUConfiguration"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUConfiguration", "CONFIG_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUConfiguration", "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUConfiguration", "INHERIT_CHILD_OUS"));
         Criteria criteria = new Criteria(Column.getColumn("SSPOUConfiguration", "CONFIG_ID"), configId, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         Row row = dataObject.getFirstRow("SSPOUConfiguration");
         inheritChildOUs = (Boolean)row.get("INHERIT_CHILD_OUS");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while checking if the OU is inherits chaild OUs:: " + var6.getMessage());
      }

      return inheritChildOUs;
   }

   public static Long getConfigIdForOU(String objectGuid, String domainName) {
      Long configId = null;
      String ouDN = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"), objectGuid, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0));
         selectQuery.setCriteria(criteria);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            ouDN = (String)dataSet.getValue(1);
         }

         if (ouDN == null) {
            ouDN = getDNofDomain(objectGuid, domainName);
         }

         configId = getConfigIdForOUDN(ouDN, domainName);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception while getting the config ID for the OU:: " + var11.getMessage());
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(connection, dataSet);
      }

      return configId;
   }

   public static String getDNofDomain(String selectedGuid, String domainName) {
      String ouDN = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMDomainGeneralDetails"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "DISTINGUISHED_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"), selectedGuid, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0));
         selectQuery.setCriteria(criteria);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            ouDN = (String)dataSet.getValue(1);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception while getting DN of the domain:: " + var10.getMessage());
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(connection, dataSet);
      }

      return ouDN;
   }

   public static Long getConfigIdForOUDN(String ouDN, String domainName) {
      Boolean inheritChildOUs = true;
      Long configId = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPOUConfiguration"));
         Join join = new Join("SSPOUConfiguration", "ADSMOUDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selectQuery.addJoin(join);
         Join domainGeneralDetailsJoin = new Join("SSPOUConfiguration", "ADSMDomainGeneralDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selectQuery.addJoin(domainGeneralDetailsJoin);
         Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0, false);
         criteria = criteria.or(new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0, false));
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "DISTINGUISHED_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUConfiguration", "*"));
         Boolean isOUAvail = false;
         String dcDN = "";
         ouDN = ouDN.toLowerCase();
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            String allOUs = (String)dataSet.getValue(1);
            if (allOUs == null) {
               allOUs = (String)dataSet.getValue(2);
            }

            allOUs = allOUs.toLowerCase();
            Boolean isInherit = (Boolean)dataSet.getValue("INHERIT_CHILD_OUS");
            if (ouDN.equalsIgnoreCase(allOUs)) {
               configId = (Long)dataSet.getValue("CONFIG_ID");
               isOUAvail = true;
            } else if (ouDN.endsWith(allOUs) && !isOUAvail && !dcDN.equals(allOUs) && allOUs.indexOf(dcDN) != -1 && isInherit) {
               dcDN = allOUs;
               configId = (Long)dataSet.getValue("CONFIG_ID");
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception while getting the config ID for the OUDN:: " + var17.getMessage());
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(connection, dataSet);
      }

      return configId;
   }

   public static boolean isOverWriteEnabled(String domainName) {
      boolean isOverWrite = false;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPDomainVsDCUpdater"));
         selectQuery.addSelectColumn(Column.getColumn("SSPDomainVsDCUpdater", "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPDomainVsDCUpdater", "OVERRIDE_DC_UPDATER"));
         Criteria criteria = new Criteria(Column.getColumn("SSPDomainVsDCUpdater", "DOMAIN_NAME"), domainName, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row domainVsDCUpdaterRow = dataObject.getFirstRow("SSPDomainVsDCUpdater");
            isOverWrite = (Boolean)domainVsDCUpdaterRow.get("OVERRIDE_DC_UPDATER");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while finding over write is enabled for the domain:: " + var6.getMessage());
      }

      return isOverWrite;
   }

   public static JSONArray getDCsForConfigID(Long configId) {
      JSONArray dclist = new JSONArray();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPOUDCMapping"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUDCMapping", "CONFIG_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPOUDCMapping", "DC_NAME"));
         SortColumn sortedColumn = new SortColumn(Column.getColumn("SSPOUDCMapping", "PRIORITY_ID"), true);
         selectQuery.addSortColumn(sortedColumn);
         Join join = new Join("SSPOUDCMapping", "ADSMDCConfiguration", new String[]{"DC_NAME"}, new String[]{"DOMAIN_CONTROLLER_NAME"}, 2);
         selectQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("SSPOUDCMapping", "CONFIG_ID"), configId, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPOUDCMapping");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               dclist.put((String)row.get("DC_NAME"));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while getting DCs for the Config ID:: " + var9.getMessage());
      }

      return dclist;
   }

   public static String getOuObjectGuid(String domainName, String ouName) {
      String objectGuid = null;

      try {
         if (domainName.equalsIgnoreCase(ouName)) {
            return DomainHandler.getDomainGUID(domainName);
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "CANONICAL_NAME"), ouName, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0));
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         Row row = dataObject.getFirstRow("ADSMOUDetails");
         if (row != null) {
            objectGuid = (String)row.get("OBJECT_GUID");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while getting GUID for the OU:: " + var7.getMessage());
      }

      return objectGuid;
   }

   public static boolean isRequestForValidDomain(String requestedDomainName) {
      boolean isValidRequestedDomain = false;

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Criteria criteria = null;
         Properties logonUserProps = null;
         if (loginId != null && !ADSSPRoleHandler.isADSSPUser(loginId)) {
            logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0);
         } else {
            criteria = DomainUtil.getCriteriaForLicensedDomains();
         }

         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         Iterator iterator = dataObj.getRows("ADSMDomainConfiguration");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String domainName = (String)row.get("DOMAIN_NAME");
            if (requestedDomainName.equals(domainName)) {
               isValidRequestedDomain = true;
               break;
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while finding if request for valid domain:: " + var9.getMessage());
      }

      return isValidRequestedDomain;
   }
}
