package com.adventnet.sym.adsm.common.server.usermanagement;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;

public class AddUserHandler {
   private static AddUserHandler handler = null;
   protected ArrayList<Hashtable> attributeDetailsMap = null;
   protected static String ATTRIB_TABLE = "ADSMAttributeDetails";

   public static AddUserHandler getInstance() {
      if (handler == null) {
         synchronized (AddUserHandler.class) {
            handler = new AddUserHandler();
         }
      }

      return handler;
   }

   protected AddUserHandler() {
      this.attributeDetailsMap = this.getAttributeDetailsFromDB();
   }

   public ArrayList<Hashtable> getAttributeList() {
      return this.attributeDetailsMap;
   }

   public ArrayList<Hashtable> getAttributeDetailsFromDB() {
      ArrayList<Hashtable> arrayList = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(new Column(ATTRIB_TABLE, "ATTRIB_ID"), 2000, 7);
         criteria = criteria.and(new Criteria(new Column(ATTRIB_TABLE, "AU_TABLE_NAME"), null, 1));
         DataObject dataObject = CommonUtil.getPersistence().get(ATTRIB_TABLE, criteria);
         Iterator iterator = dataObject.getRows(ATTRIB_TABLE);

         while (iterator.hasNext()) {
            Hashtable attributesdetailsTable = new Hashtable();
            Row row = (Row)iterator.next();

            for (String string : UserMgmtUtil.attributeProp) {
               Object object = row.get(string);
               if (object != null) {
                  attributesdetailsTable.put(string, object);
               }
            }

            arrayList.add(attributesdetailsTable);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return arrayList;
   }

   public Hashtable getAttributeDetails(Hashtable hash) {
      return this.getAttributeDetailsFromMap(hash);
   }

   public Hashtable getAttributeDetailsFromMap(Hashtable colValHash) {
      for (Hashtable hashtable : this.attributeDetailsMap) {
         boolean isMatched = true;
         Enumeration e = colValHash.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            String val = colValHash.get(key).toString();
            if (!val.equalsIgnoreCase(hashtable.get(key).toString())) {
               isMatched = false;
               break;
            }
         }

         if (isMatched) {
            return (Hashtable)hashtable.clone();
         }
      }

      return new Hashtable();
   }

   public Hashtable getAttributeDetails(String columnName, Object value) {
      return this.getAttributeDetailsFromMap(columnName, value);
   }

   public Hashtable getAttributeDetailsFromMap(String columnName, Object value) {
      String string = value.toString();

      for (Hashtable hashtable : this.attributeDetailsMap) {
         if (string.equalsIgnoreCase((String)hashtable.get(columnName))) {
            return (Hashtable)hashtable.clone();
         }
      }

      return new Hashtable();
   }

   public void resetAttributes() {
      this.attributeDetailsMap = this.getAttributeDetailsFromDB();
   }

   public ArrayList<Hashtable> getAttributeDetailsForActionIds(ArrayList<Long> actionList) {
      ArrayList<Hashtable> attrList = new ArrayList<>();

      try {
         for (Long actionId : actionList) {
            Criteria criteria = new Criteria(new Column(ATTRIB_TABLE, "MODIFY_ID"), actionId, 0);
            DataObject dataObject = CommonUtil.getPersistence().get(ATTRIB_TABLE, criteria);
            Iterator iterator = dataObject.getRows(ATTRIB_TABLE, criteria);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Hashtable attributesdetailsTable = new Hashtable();

               for (String string : UserMgmtUtil.attributeProp) {
                  Object object = row.get(string);
                  if (object != null) {
                     attributesdetailsTable.put(string, object);
                  }
               }

               attrList.add(attributesdetailsTable);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return attrList;
   }
}
