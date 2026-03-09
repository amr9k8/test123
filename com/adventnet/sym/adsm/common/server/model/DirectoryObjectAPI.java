package com.adventnet.sym.adsm.common.server.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.Hashtable;
import java.util.Iterator;

public class DirectoryObjectAPI {
   private static DirectoryObjectAPI api = null;
   private Hashtable objectClasses = null;

   public static DirectoryObjectAPI getInstance() {
      if (api == null) {
         synchronized (DirectoryObjectAPI.class) {
            if (api == null) {
               api = new DirectoryObjectAPI();
            }
         }
      }

      return api;
   }

   private DirectoryObjectAPI() {
      try {
         this.objectClasses = new Hashtable();
         DataObject obj = CommonUtil.getPersistence().get("ADMPObjects", new Criteria(new Column("ADMPObjects", "OBJECT_CLASS"), "", 1));
         Iterator iterator = obj.getRows("ADMPObjects");

         while (iterator.hasNext()) {
            Row r1 = (Row)iterator.next();
            String objectClass = (String)r1.get("OBJECT_CLASS");
            this.objectClasses.put(objectClass.toLowerCase(), new ObjectClass(objectClass, obj));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public ObjectClass getObjectClass(String objClass) {
      return (ObjectClass)this.objectClasses.get(objClass.toLowerCase());
   }
}
