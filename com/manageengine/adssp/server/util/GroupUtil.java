package com.manageengine.adssp.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.domain.DomainUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

public class GroupUtil {
   private static final Logger LOGGER = Logger.getLogger(GroupUtil.class.getName());

   public static Properties getGroupPropsFromGUID(String groupGUID, String domainName, String[] columns) {
      LOGGER.fine("Entering method: getGroupPropsFromGUID");
      Properties prop = new Properties();

      try {
         String DomainGroupTable = DomainUtil.getDomainGroupTableName(domainName);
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
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         LOGGER.fine("Exiting method: getGroupPropsFromGUID");
      }

      return prop;
   }

   public static String getPrimaryGroup(String domainName, String primaryGroupId) {
      LOGGER.fine("Entering method: getPrimaryGroup");
      String primaryGroup = null;

      String userGrptable;
      try {
         if (primaryGroupId != null) {
            userGrptable = DomainUtil.getDomainGroupTableName(domainName);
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
         LOGGER.fine("Exiting method: getPrimaryGroup");
      }

      return userGrptable;
   }

   public static ArrayList getGroupMemebers(String samAccountName, String domainName) {
      LOGGER.fine("Entering method: getGroupMemebers");
      ArrayList userGroups = new ArrayList();

      try {
         List<String> attributes = new ArrayList<>(
            Arrays.asList("samAccountName", "distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID")
         );
         Properties userPro = UserUtil.getUserObjectDetails(samAccountName, domainName, attributes.toArray(new String[attributes.size()]), true);
         userGroups = (ArrayList)userPro.get("memberOf");
         String primaryGroup = getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      } finally {
         LOGGER.fine("Exiting method: getGroupMemebers");
      }

      return userGroups;
   }

   public static ArrayList<String> getGroupsGUIDListFromDN(ArrayList groupsDN, String domainName) {
      LOGGER.fine("Entering method: getGroupsGUIDListFromDN");
      ArrayList objGUIDList = new ArrayList();

      try {
         String DomainGroupTable = DomainUtil.getDomainGroupTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(DomainGroupTable, "DN_STRING"), groupsDN.toArray(new String[groupsDN.size()]), 8);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(DomainGroupTable, crit);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows(DomainGroupTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               objGUIDList.add(r.get("OBJECT_GUID"));
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      } finally {
         LOGGER.fine("Exiting method: getGroupsGUIDListFromDN");
      }

      return objGUIDList;
   }
}
