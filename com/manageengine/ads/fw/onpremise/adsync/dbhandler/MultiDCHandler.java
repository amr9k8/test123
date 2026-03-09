package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADSyncLoadBalancer;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusObject;
import com.manageengine.ads.fw.common.adsync.dbhandler.MultiDCSyncInterface;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MultiDCHandler implements MultiDCSyncInterface {
   private static final Logger LOGGER = Logger.getLogger(MultiDCHandler.class.getName());
   protected String dcName = null;
   String baseTableName = null;
   public ADSyncStatusObject multiSyncObject;
   protected ADSyncMultiDCResultProcessor multiDCResultObject = null;
   protected Long multiDCResultId = null;

   public void isMultiDCSyncCompleted(ADSyncStatusObject multiSyncObject) {
      while (!multiSyncObject.isViewSyncCompleted) {
         try {
            Thread.sleep(1000L);
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var3);
         }
      }
   }

   @Override
   public void runMultiDCSync(String domainName, String syncObj, ArrayList<String> multiDCAttributes, Long loginId, Integer dataSyncId) throws Exception {
      ArrayList<String> syncTypes = this.getSyncTypes(syncObj);
      if (multiDCAttributes == null) {
         multiDCAttributes = new ArrayList<>();
      }

      for (int index = 0; index < syncTypes.size(); index++) {
         this.runMultiDCSync(domainName, syncObj, (ArrayList<String>)multiDCAttributes.clone(), loginId, dataSyncId, syncTypes.get(index));
      }
   }

   @Override
   public void runMultiDCSync(String domainName, String syncObj, ArrayList<String> multiDCAttributes, Long loginId, Integer dataSyncId, String syncType) throws Exception {
      ArrayList<Properties> domainListProp1 = new ArrayList<>();
      this.baseTableName = this.getBaseTable(syncObj);
      this.multiDCResultId = Math.abs(new Random().nextLong());
      this.createUvhTable();
      Hashtable otherPropertiesHash = new Hashtable();
      otherPropertiesHash.put("RESULT_REGISTER_ID", this.multiDCResultId);
      ArrayList<Properties> domainListProp = new ArrayList<>();
      ArrayList reportTypes = getReportTypes(this.baseTableName);
      if (multiDCAttributes == null) {
         multiDCAttributes = new ArrayList<>();
      }

      if (multiDCAttributes.isEmpty()) {
         multiDCAttributes = ADSyncUtil.getAttributeListFromObjectType(syncType);
         if (multiDCAttributes == null || multiDCAttributes.isEmpty()) {
            LOGGER.log(Level.SEVERE, "not able to find the respective attr list for that sync profile");
         }
      }

      try {
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         domainListProp1.add(domainProp);
         this.multiDCResultObject = new ADSyncMultiDCResultProcessor(domainListProp1, syncType, this.baseTableName);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var12);
      }

      if (multiDCAttributes.size() > 0) {
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         domainListProp.add(domainProp);
         this.multiSyncObject = ADSyncLoadBalancer.getInstance()
            .synchronizeData(multiDCAttributes, null, domainListProp, reportTypes, loginId, Boolean.TRUE, otherPropertiesHash, dataSyncId, this.multiDCResultId);
         this.waitForCompletionAndProcessMultiDCSync();
      }
   }

   public ArrayList<String> getSyncTypes(String synObj) throws DataAccessException {
      String syncObjectType = getReportTypes(this.getBaseTable(synObj)).get(0);
      SelectQuery sq = new SelectQueryImpl(new Table("ADSADSyncObjects"));
      Criteria crit = new Criteria(new Column("ADSADSyncObjects", "IS_MULTI_DC_SYNC"), true, 0);
      crit = crit.and(new Criteria(new Column("ADSADSyncObjVsReportTypes", "REPORT_TYPE"), syncObjectType, 0));
      Join join = new Join(new Table("ADSADSyncObjects"), new Table("ADSADSyncObjVsReportTypes"), new String[]{"OBJECT_ID"}, new String[]{"OBJECT_ID"}, 2);
      sq.addJoin(join);
      sq.setCriteria(crit);
      sq.addSelectColumn(Column.getColumn("ADSADSyncObjects", "OBJECT_ID"));
      sq.addSelectColumn(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"));
      sq.addSelectColumn(Column.getColumn("ADSADSyncObjVsReportTypes", "OBJECT_ID"));
      DataObject dataObject = CommonUtil.getPersistence().get(sq);
      Iterator it = dataObject.getRows("ADSADSyncObjects");
      ArrayList<String> syncType = new ArrayList<>();

      while (it.hasNext()) {
         Row row = (Row)it.next();
         syncType.add((String)row.get("OBJECT_TYPE"));
      }

      return syncType;
   }

   public String getBaseTable(String syncObj) {
      if (syncObj.equalsIgnoreCase("user")) {
         return "ADSADUserGeneralDetails";
      } else {
         return syncObj.equalsIgnoreCase("computer") ? "ADSADComputerGeneralDetails" : null;
      }
   }

   public static ArrayList<String> getReportTypes(String baseTableName) {
      ArrayList<String> reportTypes = new ArrayList<>();
      if (baseTableName.equals("ADSADUserGeneralDetails")) {
         reportTypes.add("USER_REPORTS");
      } else if (baseTableName.equals("ADSADComputerGeneralDetails")) {
         reportTypes.add("COMPUTER_REPORTS");
      }

      return reportTypes;
   }

   protected void waitForCompletionAndProcessMultiDCSync() {
      this.isMultiDCSyncCompleted(this.multiSyncObject);

      try {
         this.multiDCResultObject.processDCData(this.multiDCResultId);
         ADSyncLoadBalancer.getInstance().updateMultiDCStatus(this.multiSyncObject);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void createUvhTable() throws SQLException, DataAccessException {
      String uvhTable = "MultiDC_" + this.multiDCResultId;
      TableDefinition tempTableDef = new TableDefinition();
      tempTableDef.setTableName(uvhTable);
      PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
      pkDef.setName(uvhTable + "_pk");
      pkDef.addColumnName("UNIQUE_ID");
      pkDef.setTableName(uvhTable);
      tempTableDef.setModuleName("adsf");
      ColumnDefinition tempColDef1 = new ColumnDefinition();
      tempColDef1.setColumnName("UNIQUE_ID");
      tempColDef1.setDataType("BIGINT");
      tempTableDef.addColumnDefinition(tempColDef1);
      tempTableDef.setPrimaryKey(pkDef);
      DataAccess.createTable("adsf", tempTableDef, "TYPE=MyISAM");
   }
}
