package com.adventnet.sym.adsm.common.server.adsync;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainAction;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainListener;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.adsync.ADSyncHandler;
import com.manageengine.ads.fw.adsync.ADSyncInterface;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSyncImpl implements ADSyncInterface {
   private static Logger logger = Logger.getLogger(ADSyncImpl.class.getName());
   private static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");
   private Hashtable listenerProps = new Hashtable();
   private String domainName = null;
   private String key = null;
   private String type = null;
   protected DomainListener groupGenListener = null;
   protected DomainListener listener = null;
   protected String tableName = null;
   protected AbstractListener customAttrbListener = null;
   protected Properties domainDetails = null;
   protected Hashtable adsyncResults = null;
   Long loginId = 1L;
   private boolean isFullSync = false;
   private ArrayList<String> deletedUserGUIDArr = new ArrayList<>();
   private ArrayList deletedUserDetailsList = new ArrayList();
   private int deletedUserCount = 0;
   private boolean isObjectsDeleted = false;

   public String initialize(String type, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      this.isObjectsDeleted = false;
      this.type = type;
      this.isFullSync = isFullSync;
      logger.log(Level.INFO, "IS full sync for object " + type + " of domain " + this.domainName + " : " + isFullSync);
      if (this.listenerProps != null && this.listenerProps.containsKey(type)) {
         if (type.equalsIgnoreCase("group")) {
            this.groupGenListener.setProps(isFullSync);
         }

         this.listener.setProps(isFullSync);
         return searchString;
      } else {
         this.listenerProps = new Hashtable();
         if (type.equals("user")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               this.key = this.listener.addUsers();
               this.listenerProps.put(type, this.key);
               this.addSecAttrib(objectAttrib);
               JSONArray customfields = ReportAttributeHandler.getInstance().getFieldList();
               if (customfields != null && customfields.length() != 0) {
                  this.addCustomAttrib(objectAttrib, customfields);
                  this.customAttrbListener = this.listener.getCustomAttribListener();
               }
            } catch (Exception var12) {
               logger.log(Level.INFO, "Exception in  initialize  USERS Type ", (Throwable)var12);
            }
         } else if (type.equals("custom_user")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               this.key = this.listener.addCustomUsers();
               this.listenerProps.put(type, this.key);
               this.addSecAttrib(objectAttrib);
            } catch (Exception var11) {
               var11.printStackTrace();
            }
         } else if (type.equals("computer")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               this.key = this.listener.addComputers();
               this.listenerProps.put(type, this.key);
            } catch (Exception var10) {
               var10.printStackTrace();
            }
         } else if (type.equals("group")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               this.key = this.listener.addGroups();
               this.listenerProps.put(type, this.key);
               this.groupGenListener = new DomainListener(this.domainName, isFullSync);
               this.groupGenListener.addGroupGeneral();
            } catch (Exception var9) {
               var9.printStackTrace();
            }
         } else if (type.equals("organizationalUnit")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               this.key = this.listener.addOUs();
               this.listenerProps.put(type, this.key);
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         } else if (type.equals("groupMember")) {
            try {
               this.listener = new DomainListener(this.domainName, isFullSync);
               boolean isADSADSync = true;
               this.key = this.listener.addGroupMembers(isADSADSync);
               this.listenerProps.put(type, this.key);
            } catch (Exception var7) {
               var7.printStackTrace();
            }
         }

         this.adsyncResults = DomainAction.getADSyncResults(type, (String)this.domainDetails.get("DEFAULT_NAMING_CONTEXT"));
         return searchString;
      }
   }

   public void initialize(String domainName, ArrayList objectList, boolean updateBaseTable) {
      try {
         logger.log(Level.INFO, "objectList" + objectList);
         this.domainName = domainName;
         this.domainDetails = DomainHandler.getConfiguredValues(domainName, this.loginId);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void deleteObjects() {
      try {
         if (this.isFullSync) {
            if (this.type.equals("user")) {
               RelationalAPI relapi = RelationalAPI.getInstance();
               relapi.truncateTable(CommonUtil.getDomainUserTableName(this.domainName));
            } else if (this.type.equals("computer")) {
               RelationalAPI relapi = RelationalAPI.getInstance();
               relapi.truncateTable(CommonUtil.getDomainComputerTableName(this.domainName));
            } else if (this.type.equals("group")) {
               RelationalAPI relapi = RelationalAPI.getInstance();
               relapi.truncateTable(CommonUtil.getDomainGroupTableName(this.domainName));
            } else if (this.type.equalsIgnoreCase("organizationalUnit")) {
               Column column = new Column("ADSMOUDetails", "DOMAIN_NAME");
               Criteria criteria = new Criteria(column, this.domainName, 0, false);
               CommonUtil.getPersistenceLite().delete(criteria);
               DomainAction.addContainers(this.domainName, this.loginId);
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void addRow(Properties prop) {
      if (!this.isObjectsDeleted && this.isFullSync) {
         this.deleteObjects();
         this.isObjectsDeleted = true;
      }

      ArrayList isDeletedList = (ArrayList)prop.get("isDeleted");
      if (isDeletedList != null && isDeletedList.size() != 0 && ((String)isDeletedList.get(0)).equals("1") && this.type.equalsIgnoreCase("user")) {
         String GUID = (String)((ArrayList)prop.get("objectGUID")).get(0);
         String userName = (String)((ArrayList)(
               prop.get("sAMAccountName") != null ? prop.get("sAMAccountName") : (prop.get("name") != null ? prop.get("name") : prop.get("distinguishedName"))
            ))
            .get(0);
         if (GUID != null && !GUID.equals("") && !GUID.equals("null")) {
            this.deletedUserGUIDArr.add("{" + GUID + "}");
            this.deletedUserCount++;
            Hashtable deletedUserDetail = new Hashtable();
            deletedUserDetail.put("objectGUID", "{" + GUID + "}");
            deletedUserDetail.put("userName", userName);
            this.deletedUserDetailsList.add(deletedUserDetail);
            if (this.deletedUserCount >= 500) {
               this.removeDeletedUsersFromReport(this.deletedUserGUIDArr, this.deletedUserDetailsList);
               this.deletedUserCount = 0;
               this.deletedUserGUIDArr = new ArrayList<>();
               this.deletedUserDetailsList = new ArrayList();
            }
         }
      }

      if (!this.isFullSync
         || (isDeletedList == null || isDeletedList.size() == 0 || !((String)isDeletedList.get(0)).equals("1")) && !this.type.equalsIgnoreCase("custom_user")) {
         if (!this.isFullSync
            && prop.get("isDeleted") != null
            && (this.adsyncResults.get("COOKIE_VALUE") == null || this.adsyncResults.get("COOKIE_VALUE").equals(""))) {
            this.isFullSync = true;
            this.listener.setProps(this.isFullSync);
            if (this.type.equalsIgnoreCase("group")) {
               this.groupGenListener.setProps(this.isFullSync);
            }
         }

         this.listener.addRow(prop);
         if (this.type.equals("user") && this.customAttrbListener != null) {
            this.customAttrbListener.addRow(prop);
         }

         if (this.type.equals("group")) {
            if (prop.get("objectClass") == null) {
               ArrayList objClass = new ArrayList();
               objClass.add("group");
               prop.put("objectClass", objClass);
            }

            this.groupGenListener.addRow(prop);
         }
      }
   }

   public void addCustomAttrib(ArrayList objectAttrib, JSONArray customfields) {
      try {
         for (int i = 0; i < customfields.length(); i++) {
            objectAttrib.add(customfields.optJSONObject(i).optString("LDAP_NAME"));
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in  addCustomAttrib  ", (Throwable)var4);
      }
   }

   public boolean handleError(Properties properties) {
      this.shutDownAllQueues();
      return true;
   }

   private void shutDownAllQueues() {
      try {
         if (this.listener != null) {
            this.listener.waitForCompletion();
            this.listener.deRegister();
         }

         if (this.customAttrbListener != null) {
            this.customAttrbListener.shutDownQueue();
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in shutDownAllQueues : " + var2);
      }
   }

   public boolean isCompleted() {
      return false;
   }

   public boolean waitForCompletion(String type) {
      this.shutDownAllQueues();
      if (type.equalsIgnoreCase("groupMember")) {
         this.updateMembersDetails(this.domainName);
      }

      if (type.equalsIgnoreCase("group")) {
         this.groupGenListener.waitForCompletion();
         this.groupGenListener.deRegister();
      }

      if (type.equalsIgnoreCase("organizationalUnit")) {
         this.updateADObjectsDN();
      }

      if (type.equalsIgnoreCase("user") && this.deletedUserCount > 0) {
         this.removeDeletedUsersFromReport(this.deletedUserGUIDArr, this.deletedUserDetailsList);
      }

      if (type.equalsIgnoreCase("computer")) {
         LogonAgentUtils.cleanUpUnusedAgents(this.domainName);
      }

      return true;
   }

   public void waitForCompletion() {
   }

   public boolean isSyncSuccess() {
      return false;
   }

   public String getTableName() {
      return "";
   }

   public void setMultiDCTableName(String tableName) {
   }

   public void setAttributeList(ArrayList attrList) {
   }

   public void setSyncType(String syncType) {
   }

   public String createMultiDCTable(String dcName) {
      return "";
   }

   public void setOtherProperties(Hashtable otherPropertiesHash) {
   }

   public void handleDeletedObjects(String stage) throws Exception {
   }

   public void postNativeUpdation(Hashtable updateDetails) {
   }

   public void updateOtherObjects(Properties prop) throws Exception {
   }

   public void updateMembersDetails(String domainName) {
      logger.log(Level.INFO, "updateMembersDetails Started for domain : " + domainName);
      long startTime = System.currentTimeMillis();

      try {
         String userTableName = CommonUtil.getDomainUserTableName(domainName);
         String groupTableName = CommonUtil.getDomainGroupTableName(domainName);
         String groupMemberTable = "ADSMGroupMembers";
         Table baseTable = Table.getTable(groupMemberTable);

         try {
            UpdateQuery updateQuery = new UpdateQueryImpl(groupMemberTable);
            Join dnJoin = new Join(baseTable, Table.getTable(userTableName), new String[]{"DISPLAY_MEMBERS"}, new String[]{"DN_STRING"}, 2);
            updateQuery.addJoin(dnJoin);
            updateQuery.setUpdateColumn("GROUP_MEMBER_OBJECTGUID", new Column(userTableName, "OBJECT_GUID"));
            updateQuery.setUpdateColumn("DISPLAY_MEMBERS", new Column(userTableName, "NAME"));
            DBUtil.getPersistence(new boolean[0]).update(updateQuery);
            logger.log(
               Level.INFO,
               "updateMembersDetails of user objects completed for domain : " + domainName + " and estimatedTime : " + (System.currentTimeMillis() - startTime)
            );
         } catch (Exception var11) {
            logger.log(Level.SEVERE, "Exception while updating member details", (Throwable)var11);
         }

         try {
            UpdateQuery updateQuery = new UpdateQueryImpl(groupMemberTable);
            Join dnJoin = new Join(baseTable, Table.getTable(groupTableName), new String[]{"DISPLAY_MEMBERS"}, new String[]{"DN_STRING"}, 2);
            updateQuery.addJoin(dnJoin);
            updateQuery.setUpdateColumn("GROUP_MEMBER_OBJECTGUID", new Column(groupTableName, "OBJECT_GUID"));
            updateQuery.setUpdateColumn("DISPLAY_MEMBERS", new Column(groupTableName, "DISPLAY_NAME"));
            DBUtil.getPersistence(new boolean[0]).update(updateQuery);
            logger.log(
               Level.INFO,
               "updateMembersDetails of group objects completed for domain : "
                  + domainName
                  + " and estimatedTime : "
                  + (System.currentTimeMillis() - startTime)
            );
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "Exception while updating member details", (Throwable)var10);
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception while updating member details", (Throwable)var12);
      }

      logger.log(Level.INFO, "updateMembersDetails Completed for domain : " + domainName);
   }

   public void addSecAttrib(ArrayList objectAttrib) {
      try {
         ArrayList secondaryAttr = SecondaryAttributesHandler.getAttributes(this.domainName);

         for (int i = 0; i < secondaryAttr.size(); i++) {
            String attr = (String)secondaryAttr.get(i);
            if (!objectAttrib.contains(attr)) {
               objectAttrib.add(attr);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void updateADObjectsDN() {
      try {
         String[] tableNames = new String[]{
            CommonUtil.getDomainUserTableName(this.domainName),
            CommonUtil.getDomainComputerTableName(this.domainName),
            CommonUtil.getDomainGroupTableName(this.domainName),
            "ADSMOUDetails",
            "ADSMGroupGeneralDetails"
         };
         String[] objects = new String[]{"user", "computer", "group", "organizationalUnit", "group"};
         ArrayList changedOUList = this.listener.changedOUList;

         for (int i = 0; i < changedOUList.size(); i++) {
            Properties changedOUProp = (Properties)changedOUList.get(i);
            Properties previousOUProp = (Properties)changedOUProp.get("PREVIOUS_OU_PROP");
            String pdN = (String)previousOUProp.get("DISTINGUISHED_NAME");
            Row curOURow = (Row)changedOUProp.get("CURRENT_OU_ROW");

            for (int j = 0; j < tableNames.length; j++) {
               String critCol = "DN_STRING";
               String critCol1 = "OU_NAME";
               if (tableNames[j].equalsIgnoreCase("ADSMGroupGeneralDetails") || tableNames[j].equalsIgnoreCase("ADSMOUDetails")) {
                  critCol = "DISTINGUISHED_NAME";
               }

               if (tableNames[j].equalsIgnoreCase("ADSMOUDetails")) {
                  critCol1 = "CANONICAL_NAME";
               }

               Criteria crit = new Criteria(Column.getColumn(tableNames[j], critCol), pdN, 12);
               DataObject dataObj = CommonUtil.getPersistenceLite().get(tableNames[j], crit);
               if (!dataObj.isEmpty()) {
                  if (dataObj.size(tableNames[j]) > 1000) {
                     boolean isFullSync = true;
                     ADSyncHandler.synchronizeData(this.domainDetails, new String[]{objects[j]}, true, isFullSync);
                  } else {
                     Iterator itr = dataObj.getRows(tableNames[j]);

                     while (itr.hasNext()) {
                        Row r = (Row)itr.next();
                        String dN = (String)r.get(critCol);
                        String canonicalName = (String)r.get(critCol1);
                        if (dN.contains(pdN)) {
                           dN = dN.replace(pdN, (String)curOURow.get("DISTINGUISHED_NAME"));
                           canonicalName = canonicalName.replace((String)previousOUProp.get("CANONICAL_NAME"), (String)curOURow.get("CANONICAL_NAME"));
                           r.set(critCol, dN);
                           r.set(critCol1, canonicalName);
                           if (tableNames[j].endsWith("_Computers")) {
                              r.set("LOCATION", canonicalName);
                           }

                           dataObj.updateRow(r);
                        }
                     }

                     CommonUtil.getPersistenceLite().update(dataObj);
                  }
               }
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }
   }

   public void removeDeletedUsersFromReport(ArrayList<String> deletedUserGUIDArr, ArrayList deletedUserDetailsList) {
      class Action extends Thread {
         ArrayList deletedUserDetailsList;
         ArrayList<String> deletedUserGUIDArr;

         Action(ArrayList<String> deletedUserGUIDArr, ArrayList deletedUserDetailsList) {
            this.deletedUserGUIDArr = deletedUserGUIDArr;
            this.deletedUserDetailsList = deletedUserDetailsList;
         }

         @Override
         public void run() {
            try {
               Criteria deletedUsersCrit = new Criteria(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"), this.deletedUserGUIDArr.toArray(), 8, false);
               deletedUsersCrit = deletedUsersCrit.and(
                  new Criteria(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"), ADSyncImpl.this.domainName, 0, false)
               );
               CommonUtil.getPersistence().delete(deletedUsersCrit);
               if (this.deletedUserDetailsList != null) {
                  JSONObject jsonLog = AuditAPI.getInstance()
                     .setBulkAuditProps(
                        ADSyncImpl.this.domainName, this.deletedUserDetailsList.toString(), "adssp.adsync.remove.deleted_users", System.currentTimeMillis()
                     );
                  LogForwarderAPI.getInstance().sendMessage(jsonLog);
                  ADSyncImpl.adSyncLogger.log(Level.INFO, " calling LogForwarderAPI :: " + jsonLog.toString());
               }
            } catch (Exception var3) {
               var3.printStackTrace();
            }
         }
      }

      Action acn = new Action(deletedUserGUIDArr, deletedUserDetailsList);
      acn.start();
   }
}
