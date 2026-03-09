package com.adventnet.audit;

import com.adventnet.audit.util.AuditUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Audit {
   private static String className = Audit.class.getName();
   private static Logger logger = Logger.getLogger(className);
   private String moduleName;
   private static Hashtable auditInstanceHT;
   private DataObject moduleConfigDO;
   private HashMap auditBufferMap;
   private HashMap notifyCriteriaMap;

   protected Audit(String modname) throws AuditException {
      this.moduleName = modname;
      this.moduleConfigDO = AuditUtil.getAuditConfiguration(this.moduleName);
      logger.log(Level.FINEST, "Audit moduleconfiguration obtained for modulename : {0} is {1}", new Object[]{this.moduleName, this.moduleConfigDO});
      this.auditBufferMap = this.getInitializedAuditBufferMap();
      this.notifyCriteriaMap = new HashMap();
   }

   public static Audit getInstance(String modulename) throws AuditException {
      logger.log(Level.FINEST, "Audit.getInstance called for moduleName : {0}", modulename);
      String htkey = modulename == null ? "DEFAULTCONFIG" : modulename;
      Audit al = null;
      if (auditInstanceHT == null) {
         logger.log(Level.FINEST, "AuditInstance Hashtable is null. initializing it");
         auditInstanceHT = new Hashtable();
      }

      DataObject moduleConfig = AuditUtil.getAuditConfiguration(modulename);
      if (moduleConfig.isEmpty()) {
         logger.log(Level.FINEST, "Auditconfiguration does not exist for module : {0}. Hence setting default audit configuration");
         al = (Audit)auditInstanceHT.get("DEFAULTCONFIG");
         if (al == null) {
            logger.log(Level.FINEST, "Default Configuration does not exist. Initializing a default configuration");
            al = new Audit(null);
            auditInstanceHT.put("DEFAULTCONFIG", al);
         }
      } else {
         al = (Audit)auditInstanceHT.get(htkey);
         if (al == null) {
            logger.log(Level.FINEST, "Audit instance does not exist for the key {0}, creating a new instantce", htkey);
            al = new Audit(modulename);
            auditInstanceHT.put(htkey, al);
         } else {
            logger.log(Level.FINEST, "Audit instance obtained from instance hashtable is {0}", al);
         }
      }

      return al;
   }

   public void createAuditRecord(DataObject auditRecordDO, Hashtable nonTransPropHT) throws AuditException {
      logger.log(Level.FINEST, "createAuditRecord called with dataobject : {0} and properties hashtable : {1}", new Object[]{auditRecordDO, nonTransPropHT});

      try {
         if (auditRecordDO == null || auditRecordDO.isEmpty()) {
            logger.log(Level.FINEST, "auditRecord dataobject is empty or null. Hence ignored");
         } else if (this.isAuditDisabled()) {
            logger.log(Level.FINEST, "Audit is disabled for the module. Hence ignored");
         } else {
            auditRecordDO = this.getFilteredRecordsBasedOnEnableCriteria(auditRecordDO, nonTransPropHT);
            if (auditRecordDO != null) {
               auditRecordDO = this.fillupSeverity(auditRecordDO, nonTransPropHT);
               auditRecordDO = this.getCustomizedRecord(auditRecordDO, nonTransPropHT);
               auditRecordDO = this.getFilteredRecordsBasedOnCurrentLevel(auditRecordDO);
               String recordType = (String)auditRecordDO.getFirstValue("AuditRecord", "RECORDTYPE");
               int bufferSize = this.getBufferSizeFromConfig(recordType);
               if (bufferSize > 0) {
                  this.addRecordToBuffer(auditRecordDO, recordType);
                  logger.log(Level.FINEST, "AuditRecord added to buffer");
               } else {
                  BeanHelper.getPurePersistenceBean().add(auditRecordDO);
                  logger.log(Level.FINEST, "Audit record added to the data store");
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while creating Audit record", (Throwable)var5);
         throw new AuditException(var5.getMessage(), var5);
      }
   }

   public DataObject getModuleConfiguration() throws AuditException {
      this.moduleConfigDO = AuditUtil.getAuditConfiguration(this.moduleName);
      return this.moduleConfigDO;
   }

   public boolean isAuditDisabled() {
      try {
         Row acRow = this.moduleConfigDO.getFirstRow("AuditConfig");
         Boolean disable = (Boolean)acRow.get("DISABLEALLAUDIT");
         return disable;
      } catch (DataAccessException var3) {
         logger.log(Level.SEVERE, "Exception while getting isAuditDisabled : ", (Throwable)var3);
         return false;
      }
   }

   public String getCurrentLevel() throws Exception {
      return (String)this.moduleConfigDO.getFirstValue("AuditConfig", "CURRENTLEVEL");
   }

   public void saveBuffer() {
      Iterator iterator = this.auditBufferMap.keySet().iterator();
      if (iterator == null) {
         logger.log(Level.FINEST, "Iterator obtained from hashmap is null. Returning");
      } else {
         AuditBuffer buffer = null;
         String tablename = null;

         while (iterator.hasNext()) {
            tablename = (String)iterator.next();
            logger.log(Level.FINEST, "flushing buffer for table : {0}", tablename);
            buffer = (AuditBuffer)this.auditBufferMap.get(tablename);
            if (buffer != null) {
               buffer.saveRecords();
               logger.log(Level.FINEST, "Buffer flushed");
            }
         }

         logger.exiting(className, "saveBuffer");
      }
   }

   public void close() {
      logger.entering(className, "close");
      this.saveBuffer();
      logger.exiting(className, "close");
   }

   public void modifyConfiguration(DataObject updatedDO) throws AuditException {
      try {
         logger.log(Level.FINEST, "moduleConfigurationDO before modifying : {0}", this.moduleConfigDO);
         logger.log(Level.FINEST, "module configuration DO to be updated : {0}", updatedDO);
         this.moduleConfigDO = DataAccess.update(updatedDO);
         logger.log(Level.FINEST, "moduleConfigurationDO after updating the database : {0}", this.moduleConfigDO);
         this.refreshInstance();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while updating module configuration : ", (Throwable)var3);
         throw new AuditException("Unable to update module configuration for module " + this.moduleName, var3);
      }
   }

   public void setBufferSize(String tablename, int buffersize) throws AuditException {
      try {
         DataObject dobj = this.getModuleConfiguration();
         Object id = dobj.getFirstValue("AuditConfig", "ID");
         Row oarRow = new Row("AuditTableConfig");
         oarRow.set("AUDITCONFIG_ID", id);
         oarRow.set("AUDITTABLENAME", tablename);
         Row reqRow = dobj.getFirstRow("AuditTableConfig", oarRow);
         reqRow.set("BUFFERSIZE", new Integer(buffersize));
         dobj.updateRow(reqRow);
         this.modifyConfiguration(dobj);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while setting buffer size for table : {0} : {1}", new Object[]{tablename, var7});
         throw new AuditException("Exception while setting buffer size ", var7);
      }
   }

   private DataObject getFilteredRecordsBasedOnCurrentLevel(DataObject recordDO) {
      try {
         String currentLevel = this.getCurrentLevel();
         if (currentLevel.equals("FINE_GRAINED")) {
            return recordDO;
         }

         logger.log(Level.FINEST, "current level is not FINE_GRAINED - deleting additional records before persisting to the db");
         if (recordDO.containsTable("AuditUserProperty")) {
            Criteria criteria = new Criteria(Column.getColumn("AuditUserProperty", "PROPERTYNAME"), "*", 2);
            recordDO.deleteRows("AuditUserProperty", criteria);
         }

         if (recordDO.containsTable("AuditResultProperty")) {
            Criteria criteria = new Criteria(Column.getColumn("AuditResultProperty", "PROPERTYNAME"), "*", 2);
            recordDO.deleteRows("AuditResultProperty", criteria);
         }

         if (recordDO.containsTable("AuditResourceProp")) {
            Criteria criteria = new Criteria(Column.getColumn("AuditResourceProp", "PROPERTYNAME"), "*", 2);
            recordDO.deleteRows("AuditResourceProp", criteria);
         }

         if (recordDO.containsTable("AuditOperProperty")) {
            Criteria criteria = new Criteria(Column.getColumn("AuditOperProperty", "PROPERTYNAME"), "*", 2);
            recordDO.deleteRows("AuditOperProperty", criteria);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while filtering audit records based on current level : ", (Throwable)var4);
      }

      return recordDO;
   }

   private DataObject getFilteredRecordsBasedOnEnableCriteria(DataObject auditRecord, Hashtable propertiesHT) {
      return auditRecord;
   }

   private void refreshInstance() {
      try {
         Iterator iterator = this.auditBufferMap.keySet().iterator();
         if (iterator == null) {
            logger.log(Level.FINEST, "Iterator obtained from hashmap in refresh instance is null. Returning");
            return;
         }

         AuditBuffer buffer = null;
         String tablename = null;

         while (iterator.hasNext()) {
            tablename = (String)iterator.next();
            buffer = (AuditBuffer)this.auditBufferMap.get(tablename);
            if (buffer != null) {
               buffer.setBufferSize(this.getBufferSizeFromConfig(tablename));
               logger.log(Level.FINEST, "Buffer flushed");
            }
         }
      } catch (Exception var4) {
         logger.log(Level.FINEST, "Exception while refreshing audit instance", (Throwable)var4);
      }
   }

   private DataObject fillupSeverity(DataObject dobj, Hashtable properties) {
      try {
         boolean containsOAR = dobj.containsTable("OperationAuditRecord");
         if (!containsOAR) {
            return dobj;
         }

         Iterator iterator = dobj.getRows("AuditRecord");
         if (iterator == null) {
            return dobj;
         }

         List tableList = dobj.getTableNames();
         Row auditRow = null;
         DataObject tempDO = null;
         Row oarRow = null;

         while (iterator.hasNext()) {
            auditRow = (Row)iterator.next();
            tempDO = dobj.getDataObject(tableList, auditRow);
            if (tempDO.containsTable("OperationAuditRecord")) {
               oarRow = tempDO.getFirstRow("OperationAuditRecord");
               oarRow.set("SEVERITY", this.getSeverity(tempDO, properties));
               dobj.updateRow(oarRow);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while filling severity for the record : ", (Throwable)var9);
      }

      return dobj;
   }

   private String getSeverity(DataObject recDO, Hashtable propHT) {
      String toRet;
      try {
         String severity = (String)recDO.getFirstValue("OperationAuditRecord", "SEVERITY");
         if (severity == null) {
            toRet = "Nil";
         } else {
            toRet = severity;
         }
      } catch (DataAccessException var5) {
         toRet = "Error";
         logger.log(Level.SEVERE, "DataAccessException thrown when calculating severity ", (Throwable)var5);
      }

      return toRet;
   }

   private DataObject getCustomizedRecord(DataObject orgDO, Hashtable propertiesHT) {
      DataObject customizedDO = null;

      try {
         String customizerName = (String)this.moduleConfigDO.getFirstValue("AuditConfig", "CUSTOMPROVIDER");
         if (customizerName == null || customizerName.equals("")) {
            logger.log(Level.FINEST, "Customizer does not exist for the module. Hence returing the original DO");
            return orgDO;
         }

         Iterator arItr = orgDO.getRows("AuditRecord");
         if (arItr == null) {
            logger.log(Level.FINEST, "dataobject passed for getting customized record does not contain auditrecord table. iterator obtained is null");
            return orgDO;
         }

         customizedDO = DataAccess.constructDataObject();
         logger.log(Level.FINEST, "Trying to get CustomProvider class instance : {0}", customizerName);
         CustomAuditProvider provider = (CustomAuditProvider)this.getClass().getClassLoader().loadClass(customizerName).newInstance();
         logger.log(Level.FINEST, "CustomProvider class instance obtained is : {0}", provider.toString());
         Row arRow = null;
         DataObject tempDO = null;
         DataObject temp_customizedDO = null;
         List tablenames = orgDO.getTableNames();

         while (arItr.hasNext()) {
            arRow = (Row)arItr.next();
            tempDO = orgDO.getDataObject(tablenames, arRow);
            logger.log(Level.FINEST, "AuditRecord before Customization {0}", tempDO);
            temp_customizedDO = provider.getCustomRecords(tempDO, propertiesHT);
            logger.log(Level.FINEST, "AuditRecord after Customization {0}", temp_customizedDO);
            if (!temp_customizedDO.isEmpty()) {
               customizedDO.merge(temp_customizedDO);
            }
         }
      } catch (DataAccessException var11) {
         logger.log(Level.WARNING, "Exception when trying to get Customizer name : ", (Throwable)var11);
         customizedDO = orgDO;
      } catch (ClassNotFoundException var12) {
         logger.log(Level.WARNING, "Custom provider class name given is not found in this VM.", (Throwable)var12);
         customizedDO = orgDO;
      } catch (InstantiationException var13) {
         customizedDO = orgDO;
         logger.log(Level.WARNING, "Custom provider class name given is not found in this VM.", (Throwable)var13);
      } catch (IllegalAccessException var14) {
         customizedDO = orgDO;
         logger.log(Level.WARNING, "Custom provider class name given is not found in this VM.", (Throwable)var14);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception while getting custom records. returned uncustomized do ", (Throwable)var15);
         return orgDO;
      }

      return customizedDO;
   }

   private void addRecordToBuffer(DataObject recordDO, String auditTableName) throws AuditException {
      try {
         logger.entering(className, "addRecordToBuffer");
         AuditBuffer auditBuffer = (AuditBuffer)this.auditBufferMap.get(auditTableName);
         if (auditBuffer == null) {
            logger.log(Level.SEVERE, "Audit buffer obtained for tablename : {0} is null ", auditTableName);
            throw new AuditException("AuditBuffer is null for table :" + auditTableName);
         } else {
            Iterator itr = recordDO.getRows("AuditRecord");
            if (itr == null) {
               logger.log(Level.FINEST, "iterator obtained from recordDO for auditrecord table is null. Returning");
            } else {
               Row arRow = null;
               List tablenames = recordDO.getTableNames();

               while (itr.hasNext()) {
                  arRow = (Row)itr.next();
                  auditBuffer.addRecord(recordDO.getDataObject(tablenames, arRow));
               }

               logger.log(Level.FINEST, "Added recordDO to buffer");
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while saving records to buffer ", (Throwable)var7);
         throw new AuditException("Error while saving records to buffer", var7);
      }
   }

   private int getBufferSizeFromConfig(String tablename) {
      int size = 0;

      try {
         Object auditConfigId = this.moduleConfigDO.getFirstValue("AuditConfig", "ID");
         Row row = new Row("AuditTableConfig");
         row.set("AUDITCONFIG_ID", auditConfigId);
         row.set("AUDITTABLENAME", tablename);
         Row atcRow = this.moduleConfigDO.getFirstRow("AuditTableConfig", row);
         size = (Integer)atcRow.get("BUFFERSIZE");
      } catch (Exception var6) {
         logger.log(Level.FINEST, "Exception while getting buffer size from moduleconif DO for table {0} : {1}", new Object[]{tablename, var6});
      }

      return size;
   }

   private HashMap getInitializedAuditBufferMap() throws AuditException {
      HashMap hMap = new HashMap();
      Iterator atcIterator = null;

      try {
         atcIterator = this.moduleConfigDO.getRows("AuditTableConfig");
      } catch (DataAccessException var8) {
         logger.log(Level.SEVERE, "Exception while fetching audit table configuration for module " + this.moduleName + " : ", (Throwable)var8);
         throw new AuditException("Exception while fetching audit table configuration for module", var8);
      }

      if (atcIterator == null) {
         logger.log(Level.WARNING, "Iterator obtained for table AuditTableConfig for module : {0} is null ", this.moduleName);
         return hMap;
      } else {
         Row atcRow = null;
         String auditTableName = null;
         int bufferSize = 0;
         int batchSize = 0;

         while (atcIterator.hasNext()) {
            AuditBuffer auditBuffer = null;
            atcRow = (Row)atcIterator.next();
            auditTableName = (String)atcRow.get("AUDITTABLENAME");
            bufferSize = (Integer)atcRow.get("BUFFERSIZE");
            batchSize = (Integer)atcRow.get("BATCHSIZE");
            auditBuffer = new AuditBuffer(auditTableName, bufferSize, batchSize);
            hMap.put(auditTableName, auditBuffer);
         }

         logger.log(Level.FINEST, "auditBuffer hashmap initialized for module : {0} is = {1}", new Object[]{this.moduleName, hMap});
         return hMap;
      }
   }

   protected void finazlize() throws Throwable {
      this.saveBuffer();
   }

   @Override
   public String toString() {
      return "[AuditInstance for: " + this.moduleName + "]";
   }
}
