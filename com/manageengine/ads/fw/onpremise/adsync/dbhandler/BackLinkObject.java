package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

class BackLinkObject {
   private static final Logger LOGGER = Logger.getLogger(BackLinkObject.class.getName());
   String backLinkObjectGUID = null;
   Long backLinkObjectID = null;
   Integer backLinkObjectTypeID = null;

   public void setGUIDAndTypeFromDn(String domainName, String dn) {
      long startTime = System.currentTimeMillis();
      LOGGER.fine("Entered into GetGUIDFromDN with dn:" + dn);

      try {
         Properties domainProperties = ADSDomainHandler.getDomainCredentialValues(domainName);
         ArrayList<String> attributesList = new ArrayList<>();
         attributesList.add("objectGUID");
         attributesList.add("objectClass");
         attributesList.add("sAMAccountType");
         ArrayList<Properties> propList = ADSNativeHandler.getObjectsWithOutListener(domainProperties, dn, attributesList, "(objectClass=*)");
         if (propList.size() > 0) {
            Properties resultProp = propList.get(0);
            if (resultProp.containsKey("sAMAccountType")) {
               ArrayList<String> sAMAccountTypeList = (ArrayList<String>)resultProp.get("sAMAccountType");
               if (sAMAccountTypeList.size() > 0) {
                  String sAMAccountType = sAMAccountTypeList.get(0);
                  if (sAMAccountType.equalsIgnoreCase("805306370")) {
                     return;
                  }
               }
            }

            this.backLinkObjectGUID = RangedAttributeSyncUtil.getSyncProperty(resultProp, "objectGUID");
            String resultObjectType = "other";
            ArrayList<String> adsObjects = getAllObjects();
            if (resultProp.containsKey("objectClass")) {
               ArrayList<String> objClassList = (ArrayList<String>)resultProp.get("objectClass");
               objClassList.retainAll(adsObjects);
               if (!objClassList.isEmpty()) {
                  resultObjectType = objClassList.get(objClassList.size() - 1);
               }
            }

            this.backLinkObjectTypeID = (Integer)getObjId().get(resultObjectType);
            LOGGER.fine("Received the GUID as:" + this.backLinkObjectGUID + " with object type as:" + resultObjectType);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var12);
      }

      LOGGER.fine("time taken in setGUIDAndTypeFromDn():" + (System.currentTimeMillis() - startTime));
   }

   public static Hashtable getObjId() throws DataAccessException {
      Hashtable objtypeVSid = (Hashtable)CacheHandler.get("ADS_OBJECTS_CACHE");
      if (objtypeVSid == null || objtypeVSid.isEmpty()) {
         objtypeVSid = new Hashtable();
         DataObject obj = CommonUtil.getPersistence().get("ADSADObjects", (Criteria)null);
         Iterator iterator = obj.getRows("ADSADObjects");

         while (iterator.hasNext()) {
            Row r1 = (Row)iterator.next();
            String objectClass = (String)r1.get("OBJECT_CLASS");
            Integer objectId = (Integer)r1.get("OBJECT_ID");
            objtypeVSid.put(objectClass, objectId);
         }

         CacheHandler.put("ADS_OBJECTS_CACHE", objtypeVSid);
      }

      return objtypeVSid;
   }

   public static ArrayList<String> getAllObjects() throws DataAccessException {
      ArrayList<String> objtype = (ArrayList<String>)CacheHandler.get("ADS_OBJECTS_LIST");
      if (objtype == null || objtype.isEmpty()) {
         objtype = new ArrayList<>();
         DataObject obj = CommonUtil.getPersistence().get("ADSADObjects", (Criteria)null);
         Iterator iterator = obj.getRows("ADSADObjects");

         while (iterator.hasNext()) {
            Row r1 = (Row)iterator.next();
            String objectClass = (String)r1.get("OBJECT_CLASS");
            objtype.add(objectClass);
         }

         CacheHandler.put("ADS_OBJECTS_LIST", objtype);
      }

      return objtype;
   }
}
