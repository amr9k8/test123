package com.manageengine.adssp.server.directorysearch;

import com.adventnet.sym.adsm.common.server.model.DirectoryObjectAPI;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;

public class DirectorySearchDBObject {
   private ArrayList guidList = null;
   private Hashtable tableRowMap = null;
   private Hashtable relationalTableRowMap = null;
   private String objectClass = null;

   public DirectorySearchDBObject(String objClass) {
      this.objectClass = objClass;
      this.guidList = new ArrayList();
      this.tableRowMap = new Hashtable();
      this.relationalTableRowMap = new Hashtable();
   }

   public void add(String guid, Hashtable map, Hashtable relationalMap) {
      if (!this.guidList.contains(guid)) {
         this.guidList.add(guid);
      }

      this.add(map, this.tableRowMap);
      this.add(relationalMap, this.relationalTableRowMap);
   }

   private void add(Hashtable map, Hashtable tableRowMap) {
      Enumeration enumeration = map.keys();

      while (enumeration.hasMoreElements()) {
         String tableName = (String)enumeration.nextElement();
         ArrayList source = (ArrayList)map.get(tableName);
         ArrayList destination = (ArrayList)tableRowMap.get(tableName);
         if (destination == null) {
            destination = new ArrayList();
            tableRowMap.put(tableName, destination);
         }

         destination.addAll(source);
      }
   }

   public String getBaseTable() {
      ObjectClass obj = DirectoryObjectAPI.getInstance().getObjectClass(this.objectClass);
      return obj.getBaseTable();
   }

   public String getResultTable() {
      ObjectClass obj = DirectoryObjectAPI.getInstance().getObjectClass(this.objectClass);
      return obj.getResultTable();
   }

   public ArrayList getGuidList() {
      return this.guidList;
   }

   public Hashtable getTableMap() {
      return this.tableRowMap;
   }

   public Hashtable getMultipleMap() {
      return this.relationalTableRowMap;
   }
}
