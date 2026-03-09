package com.manageengine.ads.fw.common.compliance.analyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceGPOAdapter;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.CredentialException;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceGpoHandler {
   public static final int GET_ALL_LEGACY_AUDIT = 5;
   private static final Logger LOGGER = Logger.getLogger(ComplianceGpoHandler.class.getName());
   private static final ComplianceGPOAdapter COMPLIANCE_GPO_ADAPTER;
   private static final String GPO_SETTINGS_ENABLED_FLAG = "0";
   private static final String USER_SETTINGS_DISABLED_FLAG = "1";
   private static final String COMPUTER_SETTINGS_DISABLED_FLAG = "2";
   private static final String GPO_SETTINGS_DISABLED_FLAG = "3";

   public static HashMap<String, String> gpContainerVsRuleValueMapping(String ruleName, DataObject dataObject) throws DataAccessException {
      HashMap<String, String> gpGuidVsRuleValue = new HashMap<>();
      Iterator<?> iterator = dataObject.getRows("ADSGPOSettingDetails", new Criteria(Column.getColumn("ADSGPOSettingDetails", "RULE_NAME"), ruleName, 0));

      while (iterator.hasNext()) {
         Row gpoSettingRow = (Row)iterator.next();
         Row gpContainerRow = dataObject.getRow("ADSADGPODetails", gpoSettingRow);
         String uniqueId = String.valueOf(gpContainerRow.get("UNIQUE_ID"));
         String gpoFlag = (String)gpContainerRow.get("GPO_FLAGS");
         if (gpoFlag.equals("0") || gpoFlag.equals("1")) {
            gpGuidVsRuleValue.put(uniqueId, (String)gpoSettingRow.get("RULE_VALUE"));
         }
      }

      return gpGuidVsRuleValue;
   }

   public static JSONObject getGPOSettings(JSONArray domain, int type) {
      JSONArray connectionInfo = new JSONArray();
      JSONObject domainData = new JSONObject();
      JSONObject gpoInfo = new JSONObject();
      JSONObject reqJSON = new JSONObject();

      for (int i = 0; i < domain.length(); i++) {
         try {
            String domainName = domain.getString(i);
            connectionInfo.put(getDomainInfo(domain.getString(i)));
            domainData.put(domainName, getDataInfo(connectionInfo.getJSONObject(i).getJSONArray("GPO_GUIDS"), type));
         } catch (CredentialException var8) {
            LOGGER.log(Level.SEVERE, String.format("Exception in Credentials Sync in GPO Sync: %s", domain.getString(i)), (Throwable)var8);
         } catch (Exception var9) {
            LOGGER.log(
               Level.SEVERE, String.format("Exception while forming the requestJSON for GPOSettings for domain: %s", domain.getString(i)), (Throwable)var9
            );
            domain.remove(i--);
         }
      }

      gpoInfo.put("CONTEXT", new JSONObject().put("CONNECTION_INFO", connectionInfo));
      gpoInfo.put("DATA", domainData);
      reqJSON.put("GPO_INFO", gpoInfo);
      reqJSON.put("OPERATION_ID", 30);
      return COMPLIANCE_GPO_ADAPTER.execute(reqJSON);
   }

   public static JSONArray getGPODetails(List<Long> domainIDList) {
      return JSONUtil.getTableDataAsJSON(
         "ADSADGPODetails",
         new Criteria(Column.getColumn("ADSADGPODetails", "DOMAIN_ID"), domainIDList.toArray(), 8)
            .and(new Criteria(Column.getColumn("ADSADGPODetails", "IS_DELETED"), 0, 0))
      );
   }

   public static JSONObject getGPOColumns(List<Long> domainIDList, String[] columnNames) {
      JSONArray gpContainers = getGPODetails(domainIDList);
      JSONArray[] columnValues = new JSONArray[columnNames.length];
      JSONObject column = new JSONObject();

      for (int i = 0; i < columnNames.length; i++) {
         columnValues[i] = new JSONArray();
         column.put(columnNames[i], columnValues[i]);
      }

      for (int i = 0; i < gpContainers.length(); i++) {
         JSONObject gpContainer = gpContainers.getJSONObject(i);

         for (int j = 0; j < columnNames.length; j++) {
            if (columnNames[j].equals("GUID")) {
               columnValues[j].put(gpoDNToGUID((String)gpContainer.get("GPO_DN")));
            } else {
               columnValues[j].put(gpContainer.optString(columnNames[j], ""));
            }
         }
      }

      return column;
   }

   public static String gpoDNToGUID(String gpoDn) {
      String[] cn = gpoDn.substring(0, gpoDn.indexOf(",")).split("=");
      return cn[1];
   }

   public static JSONObject getDomainInfo(String domainName) throws Exception {
      JSONObject domainInfo = new JSONObject();
      JSONObject domainDetails = ADSDomainHandler.getDomainDetails(domainName);
      String userName = domainDetails.getString("USER_NAME");
      domainDetails.put("USER_NAME", userName);
      Long domainID = (Long)domainDetails.get("DOMAIN_ID");
      List<Long> domainIDList = new ArrayList<>();
      domainIDList.add(domainID);
      JSONArray gpoGuids = getGPOColumns(domainIDList, new String[]{"GUID"}).getJSONArray("GUID");
      if (domainDetails.isEmpty()) {
         throw new Exception("Empty Credentials");
      } else if (gpoGuids.isEmpty()) {
         throw new Exception("Empty Data for the given domain");
      } else {
         domainInfo.put("DOMAIN_DNS_NAME", domainDetails.get("DOMAIN_DNS_NAME"));
         domainInfo.put("DOMAIN_ID", domainID);
         domainInfo.put("DEFAULT_NAMING_CONTEXT", domainDetails.get("DEFAULT_NAMING_CONTEXT"));
         domainInfo.put("DOMAIN_NAME", domainName);
         domainInfo.put("PRIMARY_DC", ((ArrayList)domainDetails.get("DC_LIST")).get(0));
         domainInfo.put("USERNAME", domainDetails.get("USER_NAME"));
         domainInfo.put("PASSWORD", domainDetails.get("PASSWORD"));
         domainInfo.put("GPO_GUIDS", gpoGuids);
         return domainInfo;
      }
   }

   public static void setRow(JSONObject setting, Long uniqueID, DataObject dataObject) {
      try {
         if (setting.getString("CATEGORY").length() < 256) {
            Row gpoRow = new Row("ADSGPOSettingDetails");
            gpoRow.set("GP_CONTAINER_ID", uniqueID);
            gpoRow.set("RULE_NAME", setting.getString("CATEGORY"));
            gpoRow.set("RULE_VALUE", setting.getString("SETTING_VALUE").substring(setting.getString("SETTING_VALUE").indexOf(",") + 1));
            dataObject.addRow(gpoRow);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in updating a row", (Throwable)var4);
      }
   }

   public static void updateGPOSettings(String domainName, JSONObject status, DataObject dataObject) {
      try {
         JSONObject gpOutput = status.getJSONObject(domainName);
         List<Long> domainIDList = new ArrayList<>();
         domainIDList.add(ADSDomainHandler.getDomainId(domainName));
         JSONObject gpoDetails = getGPOColumns(domainIDList, new String[]{"GUID", "UNIQUE_ID"});
         JSONArray guidArray = gpoDetails.getJSONArray("GUID");
         JSONArray uniqueID = gpoDetails.getJSONArray("UNIQUE_ID");

         for (int j = 0; j < guidArray.length(); j++) {
            JSONObject gpo = gpOutput.getJSONObject((String)guidArray.get(j));
            dataObject.deleteRows("ADSGPOSettingDetails", new Criteria(new Column("ADSGPOSettingDetails", "GP_CONTAINER_ID"), uniqueID.getLong(j), 0));
            String errorCode = gpo.getString("ERROR_CODE");
            if (errorCode.equals("0")) {
               JSONArray dataGPO = gpo.getJSONArray("DATA");

               for (int k = 0; k < dataGPO.length(); k++) {
                  setRow(dataGPO.getJSONObject(k), uniqueID.getLong(j), dataObject);
               }
            }
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (DataAccessException var13) {
         LOGGER.log(Level.SEVERE, "Exception in inserting gpo settings into Database", (Throwable)var13);
      }
   }

   public static JSONObject getDataInfo(JSONArray gpoGuids, int type) {
      JSONObject domain = new JSONObject();

      for (int i = 0; i < gpoGuids.length(); i++) {
         JSONObject gpo = new JSONObject();
         gpo.put("TYPE", type);
         domain.put(gpoGuids.getString(i), gpo);
      }

      return domain;
   }

   static {
      ComplianceGPOAdapter complianceGPOAdapter = null;

      try {
         complianceGPOAdapter = (ComplianceGPOAdapter)ObjectFactory.getInstance().getImpl("COMPLIANCE_GPO_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getting compliance Adapter", (Throwable)var5);
      } finally {
         COMPLIANCE_GPO_ADAPTER = complianceGPOAdapter;
      }
   }
}
