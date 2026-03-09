package com.manageengine.ads.fw.adsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;

public class ADSADSyncImpl implements ADSyncInterface {
   private Logger logger = Logger.getLogger("ADSLogger");
   private String tableName;
   private String domainName;
   private String domainDN;
   private String deletedOUDN;
   private ArrayList<String> domainNameList;
   private boolean isFullSync;
   protected Criteria specificCriteria = null;
   private String baseDN = null;
   private static List<String> photoAttribList = Arrays.asList("jpegPhoto", "thumbnailPhoto", "thumbnailLogo", "photo");

   public void addRow(Properties prop) {
      try {
         ArrayList objectGUID = (ArrayList)prop.get("objectGUID");
         String guid = "{" + (String)objectGUID.get(0) + "}";
         guid = guid.toUpperCase();
         ArrayList resultGuid = new ArrayList();
         resultGuid.add(guid);
         prop.put("objectGUID", resultGuid);
         prop.put("domainName", this.domainNameList);
         if (prop.get("name") != null && prop.get("cn") == null) {
            prop.put("cn", (ArrayList)prop.get("name"));
         }

         if (prop.get("isDeleted") == null && prop.get("distinguishedName") != null) {
            ArrayList distinguishedName = (ArrayList)prop.get("distinguishedName");
            String DN_STRING = (String)distinguishedName.get(0);
            if (DN_STRING.endsWith(this.deletedOUDN) && !DN_STRING.equals(this.deletedOUDN)) {
               ArrayList vlist = new ArrayList();
               vlist.add(ADSyncConstants.DELETED.toString());
               prop.put("isDeleted", vlist);
            } else if (this.isFullSync) {
               ArrayList vlist = new ArrayList();
               vlist.add(ADSyncConstants.NOT_DELETED.toString());
               prop.put("isDeleted", vlist);
            }
         }

         ADSyncUtil.updateRow(this.tableName, prop);
      } catch (Exception var8) {
         this.logger.log(Level.INFO, "Exception in ADSADSyncimpl:addRow()::" + prop);
      }
   }

   public void handleDeletedObjects(String stage) throws Exception {
      if (this.isFullSync) {
         if (stage.equalsIgnoreCase("initial")) {
            ADSyncUtil.updateIsDeleted(this.tableName, this.domainName, ADSyncConstants.NOT_DELETED, ADSyncConstants.UNKNOWN, this.specificCriteria);
         } else if (stage.equalsIgnoreCase("error")) {
            ADSyncUtil.updateIsDeleted(this.tableName, this.domainName, ADSyncConstants.UNKNOWN, ADSyncConstants.NOT_DELETED, this.specificCriteria);
         } else if (this.baseDN != null && !this.baseDN.equalsIgnoreCase(this.domainDN)) {
            this.updateIsDeleted();
         } else {
            ADSyncUtil.updateIsDeleted(this.tableName, this.domainName, ADSyncConstants.UNKNOWN, ADSyncConstants.DELETED, this.specificCriteria);
         }
      }
   }

   public boolean handleError(Properties arg0) {
      return false;
   }

   public void initialize(String domainName, ArrayList objects, boolean isNewlyAdded) {
      try {
         this.domainName = domainName;
         this.domainNameList = new ArrayList<>();
         this.domainNameList.add(this.domainName);
         this.domainDN = ADSDomainHandler.getDomainDetails(domainName).getString("DEFAULT_NAMING_CONTEXT");
         this.deletedOUDN = "CN=Deleted Objects," + this.domainDN;
      } catch (JSONException var5) {
         this.logger.log(Level.INFO, "Exception in ADSADSyncimpl:initialize():" + var5);
      }
   }

   public String initialize(String objectType, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      this.tableName = ADSyncUtil.getTableNameForObjectType(objectType);
      this.isFullSync = isFullSync;
      this.baseDN = baseDN;
      if (this.tableName != null && baseDN != null && !baseDN.equalsIgnoreCase(this.domainDN)) {
         this.specificCriteria = new Criteria(Column.getColumn(this.tableName, "DISTINGUISHED_NAME"), baseDN, 12);
      }

      try {
         for (String photoAttribute : photoAttribList) {
            if (objectAttrib.contains(photoAttribute)) {
               String photoPath = CommonUtil.getProductParamValue("ADSYNC_PHOTO_PATH");
               if (photoPath != null) {
                  photoPath = photoPath + photoAttribute + File.separator + this.domainName;
                  File file = new File(photoPath);
                  if (!file.exists()) {
                     file.mkdirs();
                  }
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return searchString;
   }

   public boolean isCompleted() {
      return true;
   }

   public void postNativeUpdation(Hashtable arg0) {
   }

   public void updateOtherObjects(Properties arg0) throws Exception {
   }

   public void waitForCompletion() {
   }

   public boolean waitForCompletion(String arg0) {
      return true;
   }

   private void updateIsDeleted() {
      try {
         List<String> baseDNList = ADSyncUtil.getUnknownObjectsBaseDN(this.tableName, "DISTINGUISHED_NAME", this.baseDN);
         if (!baseDNList.isEmpty()) {
            List<String> deletedObjGUIDS = ADSyncUtil.getDeletedObjectsGUIDs(this.domainName, baseDNList);
            if (deletedObjGUIDS != null && !deletedObjGUIDS.isEmpty()) {
               Criteria criteria = new Criteria(Column.getColumn(this.tableName, "OBJECT_GUID"), deletedObjGUIDS.toArray(), 8);
               ADSyncUtil.updateIsDeleted(this.tableName, this.domainName, ADSyncConstants.UNKNOWN, ADSyncConstants.DELETED, criteria);
            }
         }
      } catch (Exception var4) {
         this.logger.log(Level.INFO, "Exception in ADSADSyncimpl:updateIsDeleted:" + var4);
      }
   }

   @Override
   public String getTableName() {
      return "";
   }

   @Override
   public void setMultiDCTableName(String tableName) {
   }

   @Override
   public void setAttributeList(ArrayList attrList) {
   }

   @Override
   public void setSyncType(String syncType) {
   }

   @Override
   public String createMultiDCTable(String dcName) {
      return "";
   }

   @Override
   public void setOtherProperties(Hashtable otherPropertiesHash) {
   }

   @Override
   public boolean isSyncSuccess() {
      return false;
   }
}
