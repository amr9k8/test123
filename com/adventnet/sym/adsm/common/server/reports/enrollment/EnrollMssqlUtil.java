package com.adventnet.sym.adsm.common.server.reports.enrollment;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import org.json.JSONArray;

public class EnrollMssqlUtil extends EnrollUtil {
   public static SelectQuery getSQForNonEnrolledUsers(String usersTableName, Hashtable reportData) {
      String domainName = (String)reportData.get("DOMAIN_NAME");
      String searchString = (String)reportData.get("SEARCH_STRING");
      ArrayList ouList = (ArrayList)reportData.get("OU_LIST");
      ArrayList groupList = (ArrayList)reportData.get("GROUP_LIST");
      boolean showNotified = (Boolean)reportData.get("SHOW_NOTIFIED");
      Object inherit = reportData.get("INHERIT_CHILD_OUS");
      boolean inheritChildOUs = inherit == null || (Boolean)inherit;
      Table usersTable = Table.getTable(usersTableName);
      SelectQuery sq = new SelectQueryImpl(usersTable);
      Join staleJoin = new Join(usersTable, Table.getTable("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
      sq.addJoin(staleJoin);
      Criteria crit = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), null, 0);
      if (showNotified) {
         Join join = new Join(usersTable, Table.getTable("SSPEnrollDeliveryStatus"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
      }

      SelectQuery subQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
      Criteria enrollCrit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
      enrollCrit = enrollCrit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), new Integer(1), 0));
      enrollCrit = enrollCrit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"), new Integer(0), 0));
      subQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
      subQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
      subQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
      subQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
      subQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2));
      subQuery.setCriteria(enrollCrit);
      DerivedTable enrolledUsersTable = new DerivedTable("AaaLogin", subQuery);
      Join enrollJoin = new Join(usersTable, enrolledUsersTable, new String[]{"SAM_ACCOUNT_NAME"}, new String[]{"NAME"}, 1);
      sq.addJoin(enrollJoin);
      crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), null, 0));
      Criteria ouGroupCriteria = null;
      if (ouList != null && !ouList.isEmpty()) {
         JSONArray ouArray = new JSONArray(ouList);
         ouGroupCriteria = OUUtil.getOUCriteria(usersTableName, ouArray, inheritChildOUs);
      }

      try {
         if (groupList != null) {
            Join enrollGroupJoin = new Join(
               usersTable, Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
            );
            sq.addJoin(enrollGroupJoin);
            Criteria groupDNcrit = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DISTINGUISHED_NAME"), groupList.toArray(), 8);
            ArrayList primaryGroupId = new ArrayList();
            ArrayList objectGUIDList = new ArrayList();
            DataObject obj = CommonUtil.getPersistence().get("ADSMGroupGeneralDetails", groupDNcrit);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("ADSMGroupGeneralDetails");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String SID = (String)r.get("SID_STRING");
                  objectGUIDList.add((String)r.get("OBJECT_GUID"));
                  String value = SID.substring(SID.lastIndexOf(45) + 1);
                  primaryGroupId.add(value);
               }
            }

            Criteria c = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), objectGUIDList.toArray(), 8);
            c = c.or(new Criteria(Column.getColumn(usersTableName, "PRIMARY_GROUP_ID"), primaryGroupId.toArray(), 8));
            if (ouGroupCriteria != null) {
               ouGroupCriteria = ouGroupCriteria.or(c);
            } else {
               ouGroupCriteria = c;
            }
         }
      } catch (Exception var27) {
         var27.printStackTrace();
      }

      if (ouGroupCriteria != null) {
         crit = crit.and(ouGroupCriteria);
      }

      if (searchString != null && !searchString.equals("")) {
         crit = crit.and(getSearchCriteria(usersTableName, searchString));
      }

      sq.setCriteria(crit);
      return sq;
   }
}
