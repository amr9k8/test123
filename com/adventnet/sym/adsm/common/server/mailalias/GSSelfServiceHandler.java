package com.adventnet.sym.adsm.common.server.mailalias;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import org.apache.commons.collections.IteratorUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class GSSelfServiceHandler {
   public static Boolean isGroupsAvailableForUser(Long loginId) {
      Boolean ret = false;

      try {
         if (ADMPRoleHandler.isADSSPUser(loginId)) {
            return false;
         }

         JSONObject userDetails = getUserLoginDetails(loginId);
         String domainName = userDetails.optString("DOMAINNAME", null);
         String samAccName = userDetails.optString("NAME", null);
         ret = isGroupsAvailableForUser(domainName, samAccName);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return ret;
   }

   public static Boolean isGroupsAvailableForUser(String domainName, String samAccName) {
      try {
         List subs = getSubscriptions(domainName, samAccName);
         if (!subs.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static JSONObject getGroups(int startIndex, int numOfObjects, String searchString) {
      return getGroups(startIndex, numOfObjects, searchString, null, null);
   }

   public static JSONObject getGroups(int startIndex, int numOfObjects, String searchString, Criteria crit, String domName) {
      Connection connection = null;
      DataSet dataSet = null;
      JSONObject retJson = null;

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         JSONObject userLoginDetails = getUserLoginDetails(loginId);
         String domainName = userLoginDetails.optString("DOMAINNAME", null);
         String samAccName = userLoginDetails.optString("NAME", null);
         List<Properties> domainList = new ArrayList<>();
         if (domName != null) {
            Properties domProp = new Properties();
            domProp.put("DOMAIN_NAME", domName);
            domainList.add(domProp);
         } else {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, 1L);
         }

         Boolean multipleDomains = domainList.size() > 1;
         List<Long> subscriptions = getSubscriptions(domainName, samAccName, false, domainList);
         Criteria c = null;
         if (!subscriptions.isEmpty()) {
            retJson = new JSONObject();
            retJson.put("MULTIPLE_DOMAINS", multipleDomains);
            JSONArray grpJsonArr = new JSONArray();
            Properties userProps = UserUtil.getUserData(domainName, samAccName);
            String userGUID = userProps.getProperty("objectGUID");
            ArrayList attrList = new ArrayList();
            attrList.add("memberOf");
            attrList.add("primaryGroupID");
            Properties userDetails = getObjectDetails(userGUID, domainName, attrList, true);
            String userGrptable = CommonUtil.getDomainGroupTableName(domainName);
            DataObject primaryGroupObj = CommonUtil.getPersistence()
               .get(
                  userGrptable, new Criteria(Column.getColumn(userGrptable, "SID_STRING"), "-" + (String)((List)userDetails.get("primaryGroupID")).get(0), 11)
               );
            Row primaryGroupRow = primaryGroupObj.getFirstRow(userGrptable);
            ArrayList memberOf = userDetails.get("memberOf") != null ? (ArrayList)userDetails.get("memberOf") : new ArrayList();
            memberOf.add((String)primaryGroupRow.get("DN_STRING"));
            retJson.put("MEMBER_OF", memberOf);
            c = new Criteria(Column.getColumn("SSPGSGroups", "SUB_ID"), subscriptions.toArray(new Long[subscriptions.size()]), 8);
            if (crit != null) {
               c = c.and(crit);
            }

            int count = 0;
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            Query countQuery = getGroupQuery(c, searchString, "count", domainList);
            dataSet = relationalAPI.executeQuery(countQuery, connection);

            while (dataSet.next()) {
               count++;
            }

            if (!dataSet.isClosed()) {
               dataSet.close();
               dataSet = null;
            }

            Query finalQuery = getGroupQuery(c, searchString, null, domainList);
            if (startIndex > 0 && numOfObjects > 0) {
               finalQuery.setRange(new Range(startIndex, numOfObjects));
            }

            dataSet = relationalAPI.executeQuery(finalQuery, connection);

            while (dataSet.next()) {
               JSONObject grpJson = new JSONObject();
               grpJson.put("OBJECT_GUID", (String)dataSet.getValue("OBJECT_GUID"));
               grpJson.put("DN_STRING", (String)dataSet.getValue("DN_STRING"));
               grpJson.put("DISPLAY_NAME", (String)dataSet.getValue("DISPLAY_NAME"));
               grpJson.put("VIEW_MEMBERS", (Integer)dataSet.getValue("VIEW_MEMBERS") == 1);
               grpJson.put("MAIL", (String)dataSet.getValue("E_MAIL"));
               grpJson.put("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
               grpJson.put("SID_STRING", (String)dataSet.getValue("SID_STRING"));
               grpJson.put("DOMAIN_NAME", (String)dataSet.getValue("DOMAIN_NAME"));
               grpJsonArr.put(grpJson);
            }

            retJson.put("GROUPS", grpJsonArr);
            retJson.put("COUNT", count);
         }
      } catch (Exception var39) {
         var39.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var38) {
            var38.printStackTrace();
         }
      }

      return retJson;
   }

   public static List getSubscriptions(String domainName, String samAccName) {
      return getSubscriptions(domainName, samAccName, true, new ArrayList<>());
   }

   public static List getSubscriptions(String domainName, String samAccName, Boolean checkAvailability, List<Properties> domainList) {
      Connection connection = null;
      DataSet dataSet = null;
      List<Long> subIds = new ArrayList<>();

      SelectQuery gsQuery;
      try {
         if (domainList == null || domainList != null && domainList.size() == 0) {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, 1L);
         }

         if (domainName == null) {
            return subIds;
         }

         Properties userProps = UserUtil.getUserData(domainName, samAccName);
         String userGUID = userProps.getProperty("objectGUID");
         String userDN = userProps.getProperty("distinguishedName");
         userDN = userDN.toLowerCase();
         Criteria subscriptionCrit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "DOMAIN_NAME"), domainName, 0);
         subscriptionCrit = subscriptionCrit.and(new Criteria(Column.getColumn("SSPGroupSubscriptions", "STATUS"), true, 0));
         UnionQuery unionQuery = null;
         Query prevQuery = null;

         for (Properties domainProp : domainList) {
            String joinTable = CommonUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
            gsQuery = new SelectQueryImpl(new Table("SSPGroupSubscriptions"));
            gsQuery.addJoin(new Join("SSPGroupSubscriptions", "SSPGSGroups", new String[]{"SUB_ID"}, new String[]{"SUB_ID"}, 2));
            gsQuery.addJoin(new Join("SSPGSGroups", joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
            gsQuery.addSelectColumn(Column.getColumn("SSPGroupSubscriptions", "*"));
            gsQuery.setCriteria(subscriptionCrit);
            gsQuery.addSortColumn(new SortColumn(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), true));
            if (unionQuery != null) {
               unionQuery.union(gsQuery, false);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, gsQuery, false);
            }

            prevQuery = gsQuery;
         }

         Query query = (Query)(unionQuery != null ? unionQuery : prevQuery);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);
         JSONObject gsDO = new JSONObject();

         while (dataSet.next()) {
            if (!gsDO.has(dataSet.getValue("SUB_ID").toString())) {
               gsDO.put(dataSet.getValue("SUB_ID").toString(), (Boolean)dataSet.getValue("DONT_INHERIT_OUS"));
            }
         }

         if (!dataSet.isClosed()) {
            dataSet.close();
            dataSet = null;
         }

         if (gsDO.length() != 0) {
            String baseTable = "SSPGSOUs";
            String joinTable = "ADSMOUDetails";
            SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
            sq.addJoin(new Join(baseTable, joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
            sq.addSelectColumn(Column.getColumn(baseTable, "*"));
            sq.addSelectColumn(Column.getColumn(joinTable, "DISTINGUISHED_NAME"));
            dataSet = relationalAPI.executeQuery(sq, connection);

            while (dataSet.next() && (!checkAvailability || subIds.isEmpty())) {
               Long ouSubId = (Long)dataSet.getValue("SUB_ID");
               if (!subIds.contains(ouSubId) && gsDO.length() != 0 && gsDO.has(ouSubId.toString())) {
                  Boolean dontInherit = gsDO.getBoolean(ouSubId.toString());
                  String ouDN = (String)dataSet.getValue("DISTINGUISHED_NAME");
                  ouDN = ouDN.toLowerCase();
                  if (userDN.endsWith(ouDN)) {
                     if (dontInherit) {
                        if (userDN.replace("," + ouDN, "").indexOf(",ou=") == -1) {
                           subIds.add(ouSubId);
                        }
                     } else {
                        subIds.add(ouSubId);
                     }
                  }
               }
            }

            if (checkAvailability && !subIds.isEmpty()) {
               return subIds;
            }

            Criteria userCrit = new Criteria(Column.getColumn("SSPGSUsers", "OBJECT_GUID"), userGUID, 0);
            userCrit = userCrit.and(new Criteria(Column.getColumn("SSPGSUsers", "SUB_ID"), subIds.toArray(new Long[subIds.size()]), 9));
            userCrit = userCrit.and(new Criteria(Column.getColumn("SSPGSUsers", "SUB_ID"), (String[])IteratorUtils.toArray(gsDO.keys(), String.class), 8));
            DataObject gsuserDO = CommonUtil.getPersistence().get("SSPGSUsers", userCrit);
            Iterator userIterator = gsuserDO.getRows("SSPGSUsers");

            while (userIterator.hasNext() && (!checkAvailability || subIds.isEmpty())) {
               Row ro = (Row)userIterator.next();
               subIds.add((Long)ro.get("SUB_ID"));
            }

            return subIds;
         }

         gsQuery = subIds;
      } catch (Exception var32) {
         var32.printStackTrace();
         return subIds;
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var31) {
            var31.printStackTrace();
         }
      }

      return gsQuery;
   }

   public static Properties getObjectDetails(String objectGUID, String domainName, ArrayList attrList, boolean needDN) {
      Properties objDetails = null;

      try {
         Properties domainProps = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         objDetails = ADHandler.getObjectFromGUID(domainProps, objectGUID.substring(objectGUID.indexOf("{") + 1, objectGUID.lastIndexOf("}")), attrList, needDN);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return objDetails;
   }

   public static JSONObject getUserLoginDetails(Long loginId) {
      JSONObject retObj = new JSONObject();

      try {
         String table = "AaaLogin";
         Criteria crit = new Criteria(Column.getColumn(table, "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get(table, crit);
         Row r = obj.getFirstRow(table);
         retObj.put("DOMAINNAME", r.get("DOMAINNAME").toString());
         retObj.put("NAME", r.get("NAME").toString());
         retObj.put("LOGIN_ID", (Long)r.get("LOGIN_ID"));
         retObj.put("USER_ID", (Long)r.get("USER_ID"));
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return retObj;
   }

   public static Query getGroupQuery(Criteria c, String searchString, String type, List<Properties> domainList) {
      Query finalQuery = null;

      try {
         String baseTable = "SSPGSGroups";
         String joinTable = "";
         UnionQuery unionQuery = null;
         Query prevQuery = null;
         SortColumn sortColumn = null;

         for (Properties domainProp : domainList) {
            joinTable = CommonUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
            SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
            boolean retainDuplicateRows = false;
            Criteria crit = c;
            if (searchString != null && !searchString.equals("")) {
               crit = c.and(new Criteria(Column.getColumn(joinTable, "DISPLAY_NAME"), searchString, 12, false));
            }

            sq.setCriteria(crit);
            ArrayList selectColumns = new ArrayList<>(
               Arrays.asList(
                  Column.getColumn("SSPGSGroups", "OBJECT_GUID"),
                  Column.getColumn(joinTable, "DISPLAY_NAME"),
                  Column.getColumn(joinTable, "DESCRIPTION"),
                  Column.getColumn(joinTable, "DN_STRING"),
                  Column.getColumn(joinTable, "E_MAIL"),
                  Column.getColumn(joinTable, "SID_STRING"),
                  Column.getColumn(joinTable, "DOMAIN_NAME")
               )
            );
            sq.setGroupByClause(new GroupByClause(selectColumns));
            Join join = new Join(baseTable, joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
            sq.addJoin(join);
            sq.addJoin(new Join(baseTable, "SSPGroupSubscriptions", new String[]{"SUB_ID"}, new String[]{"SUB_ID"}, 2));
            if (type != null && type.equalsIgnoreCase("count")) {
               Column countColumn = new Column(null, "*");
               sq.addSelectColumn(countColumn.count());
               retainDuplicateRows = true;
            } else {
               Column allowViewMembers = Column.getColumn("SSPGroupSubscriptions", "VIEW_MEMBERS").maximum();
               allowViewMembers.setColumnAlias("VIEW_MEMBERS");
               sq.addSelectColumn(allowViewMembers);
               sq.addSelectColumns(selectColumns);
               sortColumn = new SortColumn(Column.getColumn(joinTable, "DISPLAY_NAME"), true);
               sq.addSortColumn(sortColumn);
            }

            if (unionQuery != null) {
               unionQuery.union(sq, retainDuplicateRows);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, sq, retainDuplicateRows);
            }

            prevQuery = sq;
         }

         if (unionQuery != null && sortColumn != null) {
            unionQuery.addSortColumn(sortColumn);
         }

         finalQuery = (Query)(unionQuery != null ? unionQuery : prevQuery);
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return finalQuery;
   }

   public static JSONObject getGroupMembers(String guid, String domainName) {
      return getGroupMembers(guid, domainName, false);
   }

   public static JSONObject getGroupMembers(String guid, String domainName, Boolean needDN) {
      JSONObject retJson = null;
      String errMsg = "";

      try {
         retJson = new JSONObject();
         JSONObject grpJson = getGroups(0, 0, null, new Criteria(Column.getColumn("SSPGSGroups", "OBJECT_GUID"), guid, 0, false), domainName);
         if (grpJson == null || grpJson.getInt("COUNT") == 0 || !grpJson.getJSONArray("GROUPS").getJSONObject(0).getBoolean("VIEW_MEMBERS")) {
            AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            errMsg = rb.getString("adssp.error.native.access_deny");
            retJson.put("MEMBERS", new ArrayList());
            retJson.put("TITLE", errMsg);
            throw new Exception(errMsg);
         }

         ArrayList attribList = new ArrayList();
         attribList.add("distinguishedName");
         Properties domainDetails = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         Properties p = GroupUtil.getGroupPropsFromGUID(guid, domainName, new String[]{"primaryGroupToken", "DN_STRING", "DISPLAY_NAME"});
         String searchString = "(|(memberOf=" + p.get("DN_STRING") + ")(primaryGroupID=" + p.get("primaryGroupToken") + "))";
         List list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attribList, searchString);
         ArrayList<String> memberList = new ArrayList<>();

         for (int i = 0; i < list.size(); i++) {
            Properties prop = (Properties)list.get(i);
            memberList.add((String)((ArrayList)prop.get("distinguishedName")).get(0));
         }

         retJson.put("TITLE", p.get("DISPLAY_NAME"));
         String[] groupMembers = memberList.toArray(new String[memberList.size()]);
         memberList = UserUtil.removeRestrictedUsersByDN(groupMembers, domainName);
         retJson.put("MEMBERS", memberList);
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return retJson;
   }

   public static String subscribe(String grpGUID, String sid, String grpDomainName, String operation, AdventNetResourceBundle rb) {
      Long errVal = -1L;
      String errMsg = "adssp.common.text.success";
      String buttonText = rb.getString("adssp.domain_user.my_group_unsubscribe.text");
      String userDN = "";
      String userGUID = "";
      String domainName = "";

      try {
         Long dwControlCode = new Long(3L);
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         JSONObject userDetails = getUserLoginDetails(loginId);
         domainName = userDetails.optString("DOMAINNAME", null);
         String samAccName = userDetails.optString("NAME", null);
         Criteria c = new Criteria(Column.getColumn("SSPGSGroups", "OBJECT_GUID"), grpGUID, 0, false);
         c = c.and(new Criteria(Column.getColumn(CommonUtil.getDomainGroupTableName(grpDomainName), "SID_STRING"), sid, 0, false));
         JSONObject grpJson = getGroups(0, 0, null, c, grpDomainName);
         if (grpJson == null || grpJson.getInt("COUNT") == 0) {
            throw new NativeException("SEVERE", "-1", "adssp.login.common.error.permission_denied", grpGUID);
         }

         Properties userProps = UserUtil.getUserData(domainName, samAccName);
         userDN = userProps.getProperty("distinguishedName");
         userGUID = userProps.getProperty("objectGUID");
         if (operation.equalsIgnoreCase("UnSubscribe")) {
            dwControlCode = 4L;
         }

         ArrayList list = new ArrayList();
         Properties p = new Properties();
         p.put("ATTRIB_VALUE", userDN);
         p.put("ATTRIB_VALUE_COUNT", 1L);
         p.put("DATA_HANDLER_TYPE", 3L);
         p.put("ATTRIB_LDAP_NAME", "member");
         p.put("DW_CONTROL_CODE", dwControlCode);
         list.add(p);
         Long adminLoginId = 1L;
         errVal = ADHandler.modifyGroup(grpDomainName, adminLoginId, sid, list, new ArrayList());
      } catch (NativeException var31) {
         var31.printStackTrace();
         errMsg = var31.getExceptionMsg();
         errVal = Long.parseLong(var31.getExceptionCode());
      } catch (Exception var32) {
         var32.printStackTrace();
      } finally {
         if (errVal == 80072035L && !userDN.equals("") && !grpDomainName.equals("")) {
            ArrayList attribList = new ArrayList();
            attribList.add("primaryGroupID");
            attribList.add("distinguishedName");
            Properties userDetailsx = getObjectDetails(userGUID, domainName, attribList, false);
            String primaryGroupID = (String)((ArrayList)userDetailsx.get("primaryGroupID")).get(0);
            if (sid.endsWith("-" + primaryGroupID)) {
               errMsg = "adssp.login.common.error.permission_denied";
               operation = "failed";
            } else {
               attribList = new ArrayList();
               attribList.add("member");
               Properties grpDetails = getObjectDetails(grpGUID, grpDomainName, attribList, true);
               userDN = (String)((ArrayList)userDetailsx.get("distinguishedName")).get(0);
               ArrayList memberList = (ArrayList)grpDetails.get("member");
               if (memberList == null || memberList != null && !memberList.contains(userDN)) {
                  if (operation.equalsIgnoreCase("Subscribe")) {
                     errMsg = "adssp.domain_user.my_group.status_common_error";
                     operation = "failed";
                     buttonText = rb.getString("adssp.domain_user.my_group_subscribe.text");
                  } else {
                     errMsg = "adssp.domain_user.my_group.status.already_unsubscribed";
                  }
               }
            }
         } else if (errVal == 80071392L) {
            errMsg = "adssp.domain_user.my_group.status.already_subscribed";
         } else if (errVal != 0L) {
            operation = "failed";
            if (errVal == 80072030L) {
               errMsg = "adssp.error.native.nosuch_object_on_the_server";
            } else if (errMsg.equals("adssp.common.text.success")) {
               errMsg = "adssp.common.error.error_occured";
            }
         }

         errMsg = rb.getString(errMsg);
         errMsg = errMsg.replace("\n", "").replace("\r", "");
         if (operation.equalsIgnoreCase("UnSubscribe")) {
            buttonText = rb.getString("adssp.domain_user.my_group_subscribe.text");
         }
      }

      return "{'operation':'" + operation + "','errMsg':'" + errMsg + "','buttonText':'" + buttonText + "'}";
   }
}
