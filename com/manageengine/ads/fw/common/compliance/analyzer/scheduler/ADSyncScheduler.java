package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.ADSyncHandler;
import com.manageengine.ads.fw.common.adsync.dbhandler.MultiDCSyncInterface;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSyncScheduler extends ComplianceScheduleExecutor {
   private static Constructor constructor = null;
   private static MultiDCSyncInterface multiDCHandler = null;
   private static final Logger LOGGER = Logger.getLogger(ADSyncScheduler.class.getName());

   public ADSyncScheduler(Long scheduleId) {
      super(scheduleId);
   }

   @Override
   public JSONObject execute(JSONObject scheduleData) {
      boolean throwException = false;

      try {
         List<String> objectList = new ArrayList<>();
         Map<String, String> multiDCList = new HashMap<>();
         JSONArray domainList = scheduleData.optJSONArray("SOURCE_LIST");
         LOGGER.log(Level.INFO, "ADSync Started");
         SelectQuery syncObjectsQuery = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
         syncObjectsQuery.addSelectColumn(Column.getColumn(null, "*"));
         syncObjectsQuery.setCriteria(new Criteria(Column.getColumn("ADSADSyncObjects", "IS_ENABLED"), 1, 0));
         DataObject syncDataObject = CommonUtil.getPersistence().get(syncObjectsQuery);
         Iterator syncObjects = syncDataObject.getRows("ADSADSyncObjects");

         while (syncObjects.hasNext()) {
            Row syncObjectRow = (Row)syncObjects.next();
            String objectType = (String)syncObjectRow.get("OBJECT_TYPE");
            if ((Boolean)syncObjectRow.get("IS_MULTI_DC_SYNC")) {
               multiDCList.put(objectType, (String)syncObjectRow.get("OBJECT_CLASS"));
            } else {
               objectList.add(objectType);
            }
         }

         for (int i = 0; i < domainList.length(); i++) {
            try {
               Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domainList.getString(i));
               Properties domainDetails = new ADSDomainHandler().getDetails(domainList.getString(i));
               domainDetails.putAll(domainProperties);
               domainDetails.put("DOMAIN_ID", domainDetails.get("DOMAIN_ID").toString());

               for (String object : objectList) {
                  synchronizeData(domainDetails, object);
               }

               for (String objectType : multiDCList.keySet()) {
                  synchronizeMultiDCData(domainDetails.getProperty("DOMAIN_NAME"), multiDCList.get(objectType), objectType);
               }
            } catch (NullPointerException var14) {
               LOGGER.log(Level.SEVERE, "Exception in Credential Sync in AD Sync", (Throwable)var14);
               throwException = true;
            } catch (Exception var15) {
               LOGGER.log(Level.SEVERE, "Exception in initializing AD Sync", (Throwable)var15);
               throwException = true;
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in initializing AD Sync", (Throwable)var16);
         throwException = true;
      }

      this.setComplete(throwException ? "FAILED" : "COMPLETED");
      LOGGER.log(Level.INFO, "ADSync Completed");
      JSONObject responseErrorCode = new JSONObject();
      responseErrorCode.put("ERROR", throwException);
      return responseErrorCode;
   }

   public static void synchronizeData(Properties domainDetails, String object) {
      try {
         ADSyncHandler adSyncHandler = (ADSyncHandler)constructor.newInstance(domainDetails, new String[]{object}, false, true, false, 0, null);
         adSyncHandler.synchronizeData();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, String.format("Exception in sync initialization for objectClass: %s", object), (Throwable)var3);
      }
   }

   public static void synchronizeMultiDCData(String domainName, String objectClass, String objectType) {
      try {
         multiDCHandler.runMultiDCSync(domainName, objectClass, null, 1L, 1, objectType);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, String.format("Exception in multi DC sync initialization for objectClass: %s", objectType), (Throwable)var4);
      }
   }

   @Override
   public boolean setResults(JSONObject results) {
      return true;
   }

   static {
      try {
         Class adSyncAdapter = Class.forName(ObjectFactory.getADSyncHandler());
         constructor = adSyncAdapter.getConstructor(Properties.class, String[].class, boolean.class, boolean.class, boolean.class, int.class, HashMap.class);
         Class multiDC = ObjectFactory.getClassImpl("MULTIDC_HANDLER");
         multiDCHandler = (MultiDCSyncInterface)multiDC.newInstance();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while initializing ADSyncHandler", (Throwable)var2);
      }
   }
}
