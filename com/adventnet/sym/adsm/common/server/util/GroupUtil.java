package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Logger;

public class GroupUtil {
   private static final Logger LOGGER = Logger.getLogger(GroupUtil.class.getName());

   public static String getPrimaryGroup(String domainName, String primaryGroupId) {
      LOGGER.fine("Entering method: getPrimaryGroup");
      String primaryGroup = null;

      String userGrptable;
      try {
         if (primaryGroupId != null) {
            userGrptable = CommonUtil.getDomainGroupTableName(domainName);
            DataObject primaryGroupObj = CommonUtil.getPersistence()
               .get(userGrptable, new Criteria(Column.getColumn(userGrptable, "SID_STRING"), "-" + primaryGroupId, 11));
            if (!primaryGroupObj.isEmpty()) {
               Row primaryGroupRow = primaryGroupObj.getFirstRow(userGrptable);
               primaryGroup = (String)primaryGroupRow.get("DN_STRING");
            }

            return primaryGroup;
         }

         userGrptable = null;
      } catch (Exception var9) {
         var9.printStackTrace();
         return primaryGroup;
      } finally {
         LOGGER.fine("Exiting method: getPrimaryGroup with primaryGroup: " + primaryGroup);
      }

      return userGrptable;
   }

   public static ArrayList getAllGroupsOfUser(String domainName, String objGuid, String primaryGroupId) {
      LOGGER.fine("Entering method: getAllGroupsOfUser");
      ArrayList groupsDN = new ArrayList();

      try {
         String primaryGroup = getPrimaryGroup(domainName, primaryGroupId);
         if (primaryGroup != null) {
            groupsDN.add(primaryGroup);
         }

         String groupTN = CommonUtil.getDomainGroupTableName(domainName);
         Criteria membCrit = new Criteria(Column.getColumn("ADSMGroupMembers", "GROUP_MEMBER_OBJECTGUID"), objGuid, 0);
         SelectQuery sq = new SelectQueryImpl(new Table("ADSMGroupMembers"));
         sq.addJoin(new Join("ADSMGroupMembers", groupTN, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
         sq.addSelectColumn(Column.getColumn("ADSMGroupMembers", "GROUP_MEMBER_OBJECTGUID"));
         sq.addSelectColumn(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(groupTN, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(groupTN, "DN_STRING"));
         sq.setCriteria(membCrit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(groupTN);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               groupsDN.add((String)r.get("DN_STRING"));
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         LOGGER.fine("Exiting method: getAllGroupsOfUser with groupsDN size: " + groupsDN.size());
      }

      return groupsDN;
   }

   public static boolean isMemberOfGroups(String userGuid, ArrayList groupGuids, String primaryGroupId, String domainName) {
      try {
         SelectQuery query = null;
         Criteria crit = null;
         DataObject dataObject = null;
         if (groupGuids.size() > 0) {
            SelectQuery var10 = new SelectQueryImpl(new Table("ADSMGroupMembers"));
            crit = new Criteria(Column.getColumn("ADSMGroupMembers", "GROUP_MEMBER_OBJECTGUID"), userGuid, 0, false);
            crit = crit.and(new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), groupGuids.toArray(new String[groupGuids.size()]), 8, false));
            var10.addSelectColumn(Column.getColumn("ADSMGroupMembers", "*"));
            var10.setCriteria(crit);
            dataObject = CommonUtil.getPersistence().get(var10);
            if (!dataObject.isEmpty()) {
               return true;
            }
         }

         if (primaryGroupId == null) {
            return false;
         }

         String userGrptable = CommonUtil.getDomainGroupTableName(domainName);
         dataObject = CommonUtil.getPersistence().get(userGrptable, new Criteria(Column.getColumn(userGrptable, "SID_STRING"), "-" + primaryGroupId, 11));
         if (!dataObject.isEmpty()) {
            Row primaryGroupRow = dataObject.getFirstRow(userGrptable);
            if (groupGuids.contains((String)primaryGroupRow.get("OBJECT_GUID"))) {
               return true;
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return false;
   }

   public static ArrayList<String> getMailListFromGroups(String[] groupsList, String domainName) {
      ArrayList<String> mailList = new ArrayList<>();

      try {
         String tN = CommonUtil.getDomainUserTableName(domainName);
         SelectQuery query = new SelectQueryImpl(new Table(tN));
         query.addJoin(new Join(tN, "ADSMGroupMembers", new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), groupsList, 8);
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn(tN, "*"));
         DataObject obj = CommonUtil.getPersistence().get(query);
         if (!obj.isEmpty()) {
            Iterator mailIt = obj.getRows(tN);

            while (mailIt.hasNext()) {
               mailList.add((String)((Row)mailIt.next()).get("E_MAIL"));
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return mailList;
   }

   public static Properties getGroupPropsFromDN(String groupDN, String domainName, String[] columns) {
      Properties prop = new Properties();

      try {
         String DomainGroupTable = CommonUtil.getDomainGroupTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(DomainGroupTable, "DN_STRING"), groupDN, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(DomainGroupTable, crit);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow(DomainGroupTable);

            for (String col : columns) {
               String value = null;
               if (col.equalsIgnoreCase("primaryGroupToken")) {
                  String SID = (String)r.get("SID_STRING");
                  value = SID.substring(SID.lastIndexOf(45) + 1);
               } else {
                  value = (String)r.get(col);
               }

               prop.put(col, value);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return prop;
   }

   public static ArrayList<String> getGroupsGUIDListFromDN(ArrayList groupsDN, String domainName) {
      LOGGER.fine("Entering method: getGroupsGUIDListFromDN with groupsDN size: " + groupsDN.size());
      ArrayList<String> objGUIDList = new ArrayList<>();

      try {
         String DomainGroupTable = CommonUtil.getDomainGroupTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(DomainGroupTable, "DN_STRING"), groupsDN.toArray(new String[groupsDN.size()]), 8);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(DomainGroupTable, crit);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows(DomainGroupTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               objGUIDList.add((String)r.get("OBJECT_GUID"));
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      } finally {
         LOGGER.fine("Exiting method: getGroupsGUIDListFromDN with objGUIDList size: " + objGUIDList.size());
      }

      return objGUIDList;
   }

   public static Properties getGroupPropsFromGUID(String groupGUID, String domainName, String[] columns) {
      Properties prop = new Properties();

      try {
         String DomainGroupTable = CommonUtil.getDomainGroupTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(DomainGroupTable, "OBJECT_GUID"), groupGUID, 12);
         DataObject dataObj = CommonUtil.getPersistence().get(DomainGroupTable, crit);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow(DomainGroupTable);

            for (String col : columns) {
               String value = null;
               if (col.equalsIgnoreCase("primaryGroupToken")) {
                  String SID = (String)r.get("SID_STRING");
                  value = SID.substring(SID.lastIndexOf(45) + 1);
               } else {
                  value = (String)r.get(col);
               }

               prop.put(col, value);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return prop;
   }
}
