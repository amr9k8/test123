package com.manageengine.ads.fw.adsync;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;

public class ADSyncDefaultImpl implements ADSyncInterface {
   public void addRow(Properties prop) {
      ArrayList objectGUID = (ArrayList)prop.get("objectGUID");
      String guid = "{" + (String)objectGUID.get(0) + "}";
      ArrayList resultGuid = new ArrayList();
      resultGuid.add(guid);
      prop.put("objectGUID", resultGuid);
   }

   public boolean isCompleted() {
      return true;
   }

   public void initialize(String domainName, ArrayList objects, boolean isNewlyAddedDomain) {
   }

   public String initialize(String objectType, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      return searchString;
   }

   public void waitForCompletion() {
   }

   public boolean waitForCompletion(String type) {
      return true;
   }

   public void postNativeUpdation(Hashtable prop) {
   }

   public void handleDeletedObjects(String stage) throws Exception {
   }

   public void updateOtherObjects(Properties domainDetails) throws Exception {
   }

   public boolean handleError(Properties properties) {
      return false;
   }

   @Override
   public void setAttributeList(ArrayList attrList) {
   }

   @Override
   public String getTableName() {
      return null;
   }

   @Override
   public void setMultiDCTableName(String tableName) {
   }

   @Override
   public String createMultiDCTable(String dcName) {
      return null;
   }

   @Override
   public void setOtherProperties(Hashtable otherPropertiesHash) {
   }

   @Override
   public void setSyncType(String syncType) {
   }

   @Override
   public boolean isSyncSuccess() {
      return false;
   }
}
