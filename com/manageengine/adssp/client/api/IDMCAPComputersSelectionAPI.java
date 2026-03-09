package com.manageengine.adssp.client.api;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPDevicesAPI;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMCAPComputersSelectionAPI implements CAPDevicesAPI {
   private static Logger logger = Logger.getLogger(IDMCAPComputersSelectionAPI.class.getName());
   private static final String SSP_CA_COMPUTERS = "SSPCAMappedComputers";
   private static final String OBJECT_GUID = "OBJECT_GUID";
   private static final String DOMAIN_NAME = "DOMAIN_NAME";
   private static final String CA_FACTOR_TAG = "CA_FACTOR_TAG_ID";

   public boolean isAccessRestrictionEnabled() {
      return true;
   }

   public JSONObject getSelectedDevices(Object deviceFactorTagId) {
      JSONObject domainVsDevices = new JSONObject();

      try {
         Criteria factorTagCriteria = new Criteria(Column.getColumn("SSPCAMappedComputers", "CA_FACTOR_TAG_ID"), deviceFactorTagId, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPCAMappedComputers", factorTagCriteria, new SSPPersistenceBean[0]);
         JSONArray domains = DomainHandler.getDomainListObject();

         for (int domainIndex = 0; domainIndex < domains.length(); domainIndex++) {
            JSONObject domainDetails = domains.getJSONObject(domainIndex);
            String domainName = domainDetails.optString("DOMAIN_NAME", null);
            String domainGUID = domainDetails.optString("OBJECT_GUID", null);
            JSONObject directoryDevices = new JSONObject();
            directoryDevices.put("DOMAIN_NAME", domainName);
            directoryDevices.put("OBJECT_GUID", domainGUID);
            List<String> devices = new ArrayList<>();
            Iterator rowsIterator = dataObject.getRows(
               "SSPCAMappedComputers", new Criteria(Column.getColumn("SSPCAMappedComputers", "DOMAIN_NAME"), domainName, 0)
            );

            while (rowsIterator.hasNext()) {
               devices.add(((Row)rowsIterator.next()).get("OBJECT_GUID").toString());
            }

            directoryDevices.put("SELECTED_DEVICES", devices);
            directoryDevices.put("SELECTED_DEVICES_INFO", this.getSelectedDevicesInfo(domainName, devices));
            domainVsDevices.put(domainGUID, directoryDevices);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return domainVsDevices;
   }

   private JSONObject getSelectedDevicesInfo(String domainName, List<String> selectedGUIDs) {
      JSONObject devicesInfo = new JSONObject();

      try {
         String computerTableName = DomainUtil.getDomainComputerTableName(domainName);
         Criteria devicesCriteria = new Criteria(Column.getColumn(computerTableName, "OBJECT_GUID"), selectedGUIDs.toArray(), 8);
         DataObject dataObject = DBUtil.getDataObject(computerTableName, devicesCriteria, new SSPPersistenceBean[0]);
         if (!dataObject.isEmpty()) {
            Iterator rows = dataObject.getRows(computerTableName);

            while (rows.hasNext()) {
               Row deviceRow = (Row)rows.next();
               devicesInfo.put(deviceRow.get("OBJECT_GUID").toString(), deviceRow.get("NAME"));
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return devicesInfo;
   }

   public int getSelectedDevicesCount(Object deviceFactorTagId) {
      Criteria factorTagCriteria = new Criteria(Column.getColumn("SSPCAMappedComputers", "CA_FACTOR_TAG_ID"), deviceFactorTagId, 0);
      return DBUtil.getRowsCount("SSPCAMappedComputers", factorTagCriteria, new SSPPersistenceBean[0]);
   }

   public void storeSelectedDevices(Object deviceFactorTagId, DataObject dataObject, JSONObject directoryVsSelectedDevices) throws DataAccessException {
      try {
         if (directoryVsSelectedDevices != null) {
            Iterator<String> iterator = directoryVsSelectedDevices.keys();

            while (iterator.hasNext()) {
               String domainGUID = iterator.next();
               JSONObject selectionInfo = directoryVsSelectedDevices.getJSONObject(domainGUID);
               String directoryName = selectionInfo.optString("DOMAIN_NAME", null);
               JSONArray devices = selectionInfo.getJSONArray("SELECTED_DEVICES");

               for (int deviceIndex = 0; deviceIndex < devices.length(); deviceIndex++) {
                  Row row = new Row("SSPCAMappedComputers");
                  row.set("DOMAIN_NAME", directoryName);
                  row.set("OBJECT_GUID", devices.getString(deviceIndex));
                  row.set("CA_FACTOR_TAG_ID", deviceFactorTagId);
                  dataObject.addRow(row);
               }
            }
         }
      } catch (DataAccessException var11) {
         throw var11;
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public boolean isDeviceMapped(Object deviceFactorTagId, String hostName, HttpServletRequest request) {
      try {
         List<Properties> domains = DomainHandler.getDomainList();

         for (int domainIndex = 0; domainIndex < domains.size(); domainIndex++) {
            Properties domainDetails = domains.get(domainIndex);
            String domainName = domainDetails.getProperty("DOMAIN_NAME");
            String domainTableName = DomainUtil.getDomainComputerTableName(domainName);
            Criteria criteria = new Criteria(Column.getColumn(domainTableName, "DNS_NAME"), hostName, 0, false);
            DataObject dataObject = DBUtil.getDataObject(domainTableName, criteria, new SSPPersistenceBean[]{SSPPersistenceBean.Cached});
            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow(domainTableName);
               String computerGUID = (String)row.get("OBJECT_GUID");
               Criteria computerCriteria = new Criteria(Column.getColumn("SSPCAMappedComputers", "OBJECT_GUID"), computerGUID, 0);
               computerCriteria = computerCriteria.and(new Criteria(Column.getColumn("SSPCAMappedComputers", "DOMAIN_NAME"), domainName, 0));
               computerCriteria = computerCriteria.and(new Criteria(Column.getColumn("SSPCAMappedComputers", "CA_FACTOR_TAG_ID"), deviceFactorTagId, 0));
               if (!DBUtil.getDataObject("SSPCAMappedComputers", computerCriteria, new SSPPersistenceBean[]{SSPPersistenceBean.Cached}).isEmpty()) {
                  logger.log(Level.INFO, "Device check for the host {0} is true", hostName);
                  return true;
               }
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      logger.log(Level.INFO, "Device check for the host {0} is false", hostName);
      return false;
   }

   public JSONObject getDevicesViewData() {
      JSONObject viewDetails = new JSONObject();

      try {
         viewDetails.put("SHOW_DIRECTORY_SELECTION", true);
         viewDetails.put("DIRECTORY_LIST_DISP_PROP", "DOMAIN_DISPLAY_NAME");
         viewDetails.put("DIRECTORY_LIST_VALUE_PROP", "DOMAIN_NAME");
         JSONArray domainList = DomainHandler.getDomainListObject();
         JSONArray directorList = new JSONArray();

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProp = (JSONObject)domainList.get(i);
            domainProp.put("DOMAIN_DISPLAY_NAME", StringUtil.htmlEscape(domainProp.getString("DOMAIN_DISPLAY_NAME")));
            directorList.put(domainProp);
         }

         viewDetails.put("DIRECTORY_LIST", directorList);
         viewDetails.put("SELECTED_DIRECTORY", DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId()));
         JSONArray columnDetails = new JSONArray();
         JSONObject computerNameColumn = new JSONObject();
         computerNameColumn.put("COLUMN_NAME", "NAME");
         computerNameColumn.put("COLUMN_DISP_NAME", "adssp.configuration.policies.gina_install.tablecol_computername");
         computerNameColumn.put("SEARCHABLE", true);
         computerNameColumn.put("SORTABLE", true);
         JSONObject locationColumn = new JSONObject();
         locationColumn.put("COLUMN_NAME", "LOCATION");
         locationColumn.put("COLUMN_DISP_NAME", "adssp.common.text.location");
         locationColumn.put("SEARCHABLE", false);
         columnDetails.put(computerNameColumn);
         columnDetails.put(locationColumn);
         viewDetails.put("SELECT_COLUMN", "OBJECT_GUID");
         viewDetails.put("DIRECTORY_SELECT_COLUMN", "OBJECT_GUID");
         viewDetails.put("REPORT_COLUMNS", columnDetails);
         viewDetails.put("SUMMARY_VIEW_COLUMN", "NAME");
         viewDetails.put("SUMMARY_VIEW_COLUMN_DISP_NAME", "adssp.configuration.policies.gina_install.tablecol_computername");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return viewDetails;
   }

   public JSONObject getDevicesReportData(String selectedDirectory, JSONObject reportOptions) {
      try {
         JSONObject requestObject = new JSONObject();
         if (reportOptions.has("SEARCH_DATA") && !reportOptions.optString("SEARCH_DATA").isEmpty()) {
            requestObject.put("SEARCH_STRING", reportOptions.optString("SEARCH_DATA", null));
         }

         if (reportOptions.has("SORT_DATA") && !reportOptions.optString("SORT_DATA").isEmpty()) {
            JSONObject sortData = new JSONObject(reportOptions.optString("SORT_DATA", null));
            requestObject.put("SORT_COLUMN", sortData.optString("SORT_COLUMN", "NAME"));
            requestObject.put("ASCENDING", sortData.optBoolean("IS_ASCENDING", true));
         }

         int pageSize = reportOptions.optInt("PAGE_SIZE", 25);
         int pageNumber = reportOptions.optInt("PAGE_NUMBER", 1);
         requestObject.put("PAGE_NUMBER", pageNumber);
         requestObject.put("START_COUNT", (pageNumber - 1) * pageSize + 1);
         requestObject.put("RECORDS_PER_PAGE", pageSize);
         return this.getAllComputersList(selectedDirectory, requestObject);
      } catch (Exception var6) {
         var6.printStackTrace();
         return new JSONObject();
      }
   }

   public JSONObject getAllComputersList(String domainName, JSONObject requestObject) throws JSONException {
      JSONObject reportData = new JSONObject();

      try {
         if (!"".equals(domainName)) {
            ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId());
            if (!allowedDomainList.contains(domainName)) {
               domainName = "";
            }
         }

         if ("".equals(domainName)) {
            domainName = DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId());
         }

         String computersType = "ALL";
         int totalCount = LogonAgentInstallationHandler.getComputersCount(domainName, computersType, requestObject);
         if (totalCount > 0) {
            reportData.put("data", LogonAgentInstallationHandler.getComputers(domainName, computersType, requestObject, false));
         } else {
            totalCount = 0;
         }

         JSONObject meta = new JSONObject();
         reportData.put("meta", JSONAPIUtil.getPaginationMeta(meta, requestObject.getInt("PAGE_NUMBER"), requestObject.getInt("RECORDS_PER_PAGE"), totalCount));
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while getting computers data : ", (Throwable)var7);
      }

      return reportData;
   }
}
