package com.manageengine.adssp.server.selfservice;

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
import com.adventnet.sym.adsm.common.server.NativeException;
import com.manageengine.adssp.server.admin.RestrictUsersHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.GroupUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.collections.IteratorUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class GroupSubscriptionHandler {
   private static final Logger LOGGER = Logger.getLogger(GroupSubscriptionHandler.class.getName());
   public static final String GRP_SUBCRIPT_TABLE = "SSPGroupSubscriptions";
   public static final String GS_GROUPS_TABLE = "SSPGSGroups";
   public static final String GS_USERS_TABLE = "SSPGSUsers";
   public static final String GS_OUS_TABLE = "SSPGSOUs";
   public static final int TRUE = 1;
   public static final int FALSE = 0;

   public static boolean isAuthorizedSubscriptionId(Long subId) {
      String domainName = getSubscriptionDetails(subId).optString("DOMAIN_NAME");
      return PrivilegeAuthorizer.isAuthorizedDomain(domainName);
   }

   public static Boolean isGroupsAvailableForUser(Long loginId) {
      Boolean ret = false;

      try {
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            return false;
         }

         JSONObject userDetails = getUserLoginDetails(loginId);
         String domainName = userDetails.optString("DOMAINNAME", null);
         String samAccName = userDetails.optString("NAME", null);
         ret = isGroupsAvailableForUser(domainName, samAccName);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in isGroupsAvailableForUser method :: " + var5.getMessage(), (Throwable)var5);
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
         LOGGER.log(Level.SEVERE, "Exception in isGroupsAvailableForUser method :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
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
         LOGGER.log(Level.SEVERE, "Exception in getUserLoginDetails method :: " + var6.getMessage(), (Throwable)var6);
      }

      return retObj;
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
            String joinTable = DomainUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
            gsQuery = new SelectQueryImpl(new Table("SSPGroupSubscriptions"));
            gsQuery.addJoin(new Join("SSPGroupSubscriptions", "SSPGSGroups", new String[]{"SUB_ID"}, new String[]{"SUB_ID"}, 2));
            gsQuery.addJoin(new Join("SSPGSGroups", joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
            gsQuery.addSelectColumn(Column.getColumn("SSPGroupSubscriptions", "*"));
            gsQuery.setCriteria(subscriptionCrit);
            gsQuery.addSortColumn(new SortColumn(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), true));
            if (unionQuery != null) {
               unionQuery = unionQuery.union(gsQuery, false);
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
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "Exception in getSubscriptions method :: " + var26.getMessage(), (Throwable)var26);
         return subIds;
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return gsQuery;
   }

   public static JSONObject getGroups(int startIndex, int numOfObjects, String searchString) throws Exception {
      return getGroups(startIndex, numOfObjects, searchString, null, null);
   }

   public static JSONObject getGroups(int startIndex, int numOfObjects, String searchString, Criteria crit, String domName) throws Exception {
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
            String userDN = userProps.getProperty("distinguishedName");
            ArrayList attrList = new ArrayList();
            attrList.add("memberOf");
            attrList.add("primaryGroupID");
            Properties userDetails = getObjectDetails(userGUID, domainName, attrList, true);
            String userGrptable = DomainUtil.getDomainGroupTableName(domainName);
            String primaryGrpId = (String)((List)userDetails.get("primaryGroupID")).get(0);
            DataObject primaryGroupObj = CommonUtil.getPersistence()
               .get(userGrptable, new Criteria(Column.getColumn(userGrptable, "SID_STRING"), "-" + primaryGrpId, 11));
            Row primaryGroupRow = primaryGroupObj.getFirstRow(userGrptable);
            ArrayList memberOf = userDetails.get("memberOf") != null ? (ArrayList)userDetails.get("memberOf") : new ArrayList();
            memberOf.add((String)primaryGroupRow.get("DN_STRING"));
            if (multipleDomains) {
               ArrayList attributeList = new ArrayList();
               attributeList.add("distinguishedName");

               for (int i = 0; i < domainList.size(); i++) {
                  String dName = (String)domainList.get(i).get("DOMAIN_NAME");
                  if (!domainName.equalsIgnoreCase(dName)) {
                     List otherDomainDets = getGroupObjectDetails(dName, attributeList, "member", userDN);
                     if (otherDomainDets != null) {
                        for (int j = 0; j < otherDomainDets.size(); j++) {
                           String grpDn = (String)((ArrayList)((Properties)otherDomainDets.get(j)).get("distinguishedName")).get(0);
                           memberOf.add(grpDn);
                        }
                     }
                  }
               }
            }

            retJson.put("MEMBER_OF", memberOf);
            c = new Criteria(Column.getColumn("SSPGSGroups", "SUB_ID"), subscriptions.toArray(new Long[subscriptions.size()]), 8);
            if (crit != null) {
               c = c.and(crit);
            }

            int count = 0;
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            Query countQuery = getGroupQuery(c, QueryUtil.mickeyCriteriaEscape(searchString), "count", domainList);
            dataSet = relationalAPI.executeQuery(countQuery, connection);

            while (dataSet.next()) {
               count++;
            }

            if (!dataSet.isClosed()) {
               dataSet.close();
               dataSet = null;
            }

            Query finalQuery = getGroupQuery(c, QueryUtil.mickeyCriteriaEscape(searchString), null, domainList);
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
      } catch (Exception var37) {
         LOGGER.log(Level.SEVERE, "Exception in getGroups method :: " + var37.getMessage(), (Throwable)var37);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return retJson;
   }

   public static Properties getObjectDetails(String objectGUID, String domainName, ArrayList attrList, boolean needDN) {
      Properties objDetails = null;

      try {
         Properties domainProps = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         objDetails = ADHandler.getObjectFromGUID(domainProps, objectGUID.substring(objectGUID.indexOf("{") + 1, objectGUID.lastIndexOf("}")), attrList, needDN);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getObjectDetails method :: " + var6.getMessage(), (Throwable)var6);
      }

      return objDetails;
   }

   public static List getGroupObjectDetails(String domainName, ArrayList attrList, String queryParam, String queryParamVal) {
      List list = null;

      try {
         Properties domainProps = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         String searchString = "(&(objectCategory=Group)(objectClass=group)(" + queryParam + "=" + StringUtil.ldapEscape(queryParamVal) + "))";
         list = ADHandler.getObjectsWithOutListener(domainProps, domainProps.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getGroupObjectDetails method :: " + var7.getMessage(), (Throwable)var7);
      }

      return list;
   }

   public static Query getGroupQuery(Criteria c, String searchString, String type, List<Properties> domainList) {
      Query finalQuery = null;

      try {
         String baseTable = "SSPGSGroups";
         String joinTable = "";
         UnionQuery unionQuery = null;
         Query prevQuery = null;

         for (Properties domainProp : domainList) {
            joinTable = DomainUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
            SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
            boolean retainDuplicateRows = false;
            Criteria crit = c;
            if (searchString != null && !searchString.equals("")) {
               searchString = QueryUtil.mickeyCriteriaEscape(searchString);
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
               sq.addSortColumn(new SortColumn(Column.getColumn(joinTable, "DISPLAY_NAME"), true));
            }

            if (unionQuery != null) {
               unionQuery = unionQuery.union(sq, retainDuplicateRows);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, sq, retainDuplicateRows);
            }

            prevQuery = sq;
         }

         finalQuery = (Query)(unionQuery != null ? unionQuery : prevQuery);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getGroupQuery method :: " + var17.getMessage(), (Throwable)var17);
      }

      return finalQuery;
   }

   public static JSONObject subscribe(String grpGUID, String sid, String grpDomainName, String operation, ADSSPResourceBundle rb) throws JSONException {
      String errVal = "-1";
      String errMsg = "adssp.common.text.success";
      String userDN = "";
      String userGUID = "";
      String domainName = "";
      JSONObject status = new JSONObject();

      try {
         Long dwControlCode = new Long(3L);
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         JSONObject userDetails = getUserLoginDetails(loginId);
         domainName = userDetails.optString("DOMAINNAME", null);
         String samAccName = userDetails.optString("NAME", null);
         Criteria c = new Criteria(Column.getColumn("SSPGSGroups", "OBJECT_GUID"), grpGUID, 0, false);
         c = c.and(new Criteria(Column.getColumn(DomainUtil.getDomainGroupTableName(grpDomainName), "SID_STRING"), sid, 0, false));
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
         ADHandler.modifyGroup(grpDomainName, adminLoginId, sid, list, new ArrayList());
      } catch (NativeException var31) {
         LOGGER.log(Level.SEVERE, "NativeException in subscribe method :: " + var31.getMessage(), (Throwable)var31);
         errMsg = var31.getExceptionMsg();
         errVal = var31.getExceptionCode();
      } catch (Exception var32) {
         LOGGER.log(Level.SEVERE, "Exception in subscribe method :: " + var32.getMessage(), (Throwable)var32);
         errVal = "error";
      } finally {
         if ("80072035".equals(errVal) && !userDN.equals("") && !grpDomainName.equals("")) {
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
                     errMsg = "adssp.login.common.error.permission_denied";
                     operation = "failed";
                  } else {
                     errMsg = "adssp.domain_user.my_group.status.already_unsubscribed";
                  }
               }
            }
         } else if ("80071392".equals(errVal)) {
            errMsg = "adssp.domain_user.my_group.status.already_subscribed";
         } else if ("80072030".equals(errVal)) {
            errMsg = "adssp.error.native.nosuch_object_on_the_server";
         } else if ("8007001f".equals(errVal)) {
            errMsg = "adssp.domain_user.my_group.status_common_error";
         } else if (errMsg.equalsIgnoreCase("adssp.error.native.no_unlock_priviledge")) {
            errMsg = "adssp.login.common.error.permission_denied";
         } else if (!"-1".equals(errVal)) {
            operation = "failed";
            if (errMsg.equals("adssp.common.text.success")) {
               errMsg = "adssp.common.error.internal_server_error_occured";
            }
         }
      }

      status.put("operation", operation);
      status.put("eSTATUS", errMsg);
      return status;
   }

   public static JSONObject getGroupMembers(String guid, String domainName) {
      return getGroupMembers(guid, domainName, false, false);
   }

   public static JSONObject getGroupMembers(String guid, String domainName, Boolean needDN, Boolean isMultipleDomains) {
      JSONObject retJson = null;
      String errMsg = "";

      try {
         retJson = new JSONObject();
         JSONObject grpJson = getGroups(0, 0, null, new Criteria(Column.getColumn("SSPGSGroups", "OBJECT_GUID"), guid, 0, false), domainName);
         if (grpJson == null || grpJson.getInt("COUNT") == 0 || !grpJson.getJSONArray("GROUPS").getJSONObject(0).getBoolean("VIEW_MEMBERS")) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            errMsg = rb.getString("adssp.error.native.access_deny");
            retJson.put("MEMBERS", new ArrayList());
            retJson.put("TITLE", errMsg);
            throw new Exception(errMsg);
         }

         ArrayList attribList = new ArrayList();
         attribList.add("distinguishedName");
         Properties domainDetails = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         Properties p = GroupUtil.getGroupPropsFromGUID(guid, domainName, new String[]{"primaryGroupToken", "DN_STRING", "DISPLAY_NAME"});
         String searchString = "((primaryGroupID=" + p.get("primaryGroupToken") + "))";
         List list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attribList, searchString);
         ArrayList<String> memberList = new ArrayList<>();

         for (int i = 0; i < list.size(); i++) {
            Properties prop = (Properties)list.get(i);
            memberList.add((String)((ArrayList)prop.get("distinguishedName")).get(0));
         }

         ArrayList attrList = new ArrayList();
         attrList.add("member");
         List memList = getGroupObjectDetails(domainName, attrList, "distinguishedName", (String)p.get("DN_STRING"));

         for (int j = 0; j < memList.size(); j++) {
            Properties prp = (Properties)memList.get(j);
            ArrayList members = prp.isEmpty() ? new ArrayList() : (ArrayList)prp.get("member");

            for (int k = 0; k < members.size(); k++) {
               Hashtable h = (Hashtable)members.get(k);
               String dn = (String)h.get("distinguishedName");
               memberList.add(dn);
            }
         }

         retJson.put("TITLE", p.get("DISPLAY_NAME"));
         String[] groupMembers = memberList.toArray(new String[memberList.size()]);
         memberList = RestrictUsersHandler.removeRestrictedUsersByDN(groupMembers, domainName);
         ArrayList newMemList = escapeMemberNames(memberList);
         retJson.put("MEMBERS", newMemList);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in getGroupMembers method :: " + var22.getMessage(), (Throwable)var22);
      }

      return retJson;
   }

   public static ArrayList escapeMemberNames(ArrayList memberList) {
      ArrayList tempList = new ArrayList();

      try {
         for (String member : memberList) {
            member = member.replaceAll("\\&", "&amp;");
            member = member.replaceAll("\\<", "&lt;");
            member = member.replaceAll("\\>", "&gt;");
            member = member.replaceAll("\\\\=", "\\=");
            member = member.replace("[\\\\]+", "\\");
            member = member.replaceAll("\\\\\"", "&quot;");
            member = member.replaceAll("\\\\+", "");
            member = member.replaceAll("\\#", "#");
            tempList.add(member);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in escapeMemberNames method :: " + var4.getMessage(), (Throwable)var4);
      }

      return tempList;
   }

   public static int totalRecords() {
      int totalRecords = 0;

      try {
         Criteria crit = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "DOMAIN_NAME"), DomainHandler.getDomainName(loginId), 0, false);
         }

         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPGroupSubscriptions"));
         sq.addSelectColumn(Column.getColumn("SSPGroupSubscriptions", "*"));
         sq.setCriteria(crit);
         totalRecords = QueryUtil.getQueryResultCount(sq);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in totalRecords method :: " + var5.getMessage(), (Throwable)var5);
      }

      return totalRecords;
   }

   public static JSONArray getSubscriptionsList() {
      return getSubscriptionsList(null, null, null, null);
   }

   public static JSONArray getSubscriptionsList(Long subscriptionId, JSONObject navigationDetails, JSONObject searchDetails, JSONObject sortDetails) {
      JSONArray retJson = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Criteria crit = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "DOMAIN_NAME"), DomainHandler.getDomainName(loginId), 0, false);
         }

         if (subscriptionId != null) {
            if (crit == null) {
               crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subscriptionId, 0);
            } else {
               crit = crit.and(new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subscriptionId, 0));
            }
         }

         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPGroupSubscriptions"));
         sq.addSelectColumn(Column.getColumn("SSPGroupSubscriptions", "*"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         sq.addJoin(new Join("SSPGroupSubscriptions", "ADSMDomainConfiguration", new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2));
         if (searchDetails != null && searchDetails.length() != 0) {
            String[] searchColumns = new String[]{"NAME", "DESCRIPTION", "DOMAIN_NAME", "DOMAIN_DISPLAY_NAME"};

            for (String column : searchColumns) {
               String searchData = searchDetails.optString(column, "");
               if (searchDetails.has(column) && !searchData.equalsIgnoreCase("")) {
                  String tableName = "SSPGroupSubscriptions";
                  if (column.equalsIgnoreCase("DOMAIN_DISPLAY_NAME")) {
                     tableName = "ADSMDomainConfiguration";
                  }

                  Criteria searchcrit = new Criteria(Column.getColumn(tableName, column), QueryUtil.mickeyCriteriaEscape(searchData), 12, false);
                  if (crit != null) {
                     crit = crit.and(searchcrit);
                  } else {
                     crit = searchcrit;
                  }
               }
            }
         }

         if (sortDetails != null && sortDetails.length() != 0) {
            String[] sortColumns = new String[]{"NAME", "DOMAIN_NAME", "DOMAIN_DISPLAY_NAME"};

            for (String columnx : sortColumns) {
               if (sortDetails.has(columnx)) {
                  String tableNamex = "SSPGroupSubscriptions";
                  if (columnx.equalsIgnoreCase("DOMAIN_DISPLAY_NAME")) {
                     tableNamex = "ADSMDomainConfiguration";
                  }

                  Boolean isAscending = sortDetails.getBoolean(columnx);
                  sq.addSortColumn(new SortColumn(Column.getColumn(tableNamex, columnx), isAscending));
               }
            }
         } else {
            sq.addSortColumn(new SortColumn(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), true));
         }

         sq.setCriteria(crit);
         if (navigationDetails != null && navigationDetails.length() != 0) {
            int totalRecords = QueryUtil.getQueryResultCount(sq);
            CommonUtil.getRangeforNavData(navigationDetails, totalRecords);
            sq.setRange(new Range(navigationDetails.getInt("START_COUNT"), navigationDetails.getInt("RECORDS_PER_PAGE")));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         int endCount = 0;

         for (JSONObject domNameVSDomDispName = DomainUtil.getDomainNameVSDomainDispNameMap(); dataSet.next(); endCount++) {
            JSONObject subJson = new JSONObject();
            Long subId = (Long)dataSet.getValue("SUB_ID");
            String domainName = dataSet.getAsString("DOMAIN_NAME");
            subJson.put("SUB_ID", subId);
            subJson.put("NAME", dataSet.getAsString("NAME"));
            subJson.put("DESCRIPTION", dataSet.getAsString("DESCRIPTION"));
            subJson.put("DOMAIN_NAME", domainName);
            subJson.put("DOMAIN_DISPLAY_NAME", domNameVSDomDispName.optString(domainName, domainName));
            subJson.put("STATUS", dataSet.getAsBoolean("STATUS"));
            subJson.put("VIEW_MEMBERS", (Integer)dataSet.getValue("VIEW_MEMBERS") == 1);
            subJson.put("DONT_INHERIT_OUS", dataSet.getAsBoolean("DONT_INHERIT_OUS"));
            JSONArray subscriptionDetGroup = getSubscriptionDetails(subId, domainName, "GROUPS", null);
            subJson.put("GROUPS", subscriptionDetGroup);
            subJson.put("GROUPS_NAME", getJSONArrayAttrString(subscriptionDetGroup, "DISPLAY_NAME"));
            subJson.put("USERS", getSubscriptionDetails(subId, domainName, "USERS", null));
            subJson.put("OUS", getSubscriptionDetails(subId, null, "OUS", null));
            retJson.put(subJson);
         }

         if (navigationDetails != null) {
            CommonUtil.setEndCntForNavData(navigationDetails, endCount);
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in getSubscriptionsList method :: " + var22.getMessage(), (Throwable)var22);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return retJson;
   }

   public static ArrayList<String> getEnabledSubscriptionDomain() {
      ArrayList<String> domainList = new ArrayList<>();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "STATUS"), true, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPGroupSubscriptions");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String domain_name = (String)r.get("DOMAIN_NAME");
               if (!domainList.contains(domain_name)) {
                  domainList.add(domain_name);
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getEnabledSubscriptionDomain method :: " + var6.getMessage(), (Throwable)var6);
      }

      return domainList;
   }

   public static String getJSONArrayAttrString(JSONArray jarr, String attrName) {
      String res = "";

      try {
         for (int i = 0; i < jarr.length(); i++) {
            JSONObject jObj = (JSONObject)jarr.get(i);
            if (jObj.has(attrName)) {
               if (res.length() > 0) {
                  res = res + ",";
               }

               res = res + jObj.optString(attrName, null);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getJSONArrayAttrString method :: " + var5.getMessage(), (Throwable)var5);
      }

      return res;
   }

   public static JSONObject getSubscriptionDetails(Long subId) {
      JSONObject retJson = null;

      try {
         retJson = new JSONObject();
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
         Row r = obj.getFirstRow("SSPGroupSubscriptions");
         String domainName = r.get("DOMAIN_NAME").toString();
         retJson.put("SUB_ID", subId);
         retJson.put("NAME", r.get("NAME").toString());
         retJson.put("DESCRIPTION", r.get("DESCRIPTION").toString());
         retJson.put("DOMAIN_NAME", domainName);
         retJson.put("STATUS", (Boolean)r.get("STATUS"));
         retJson.put("VIEW_MEMBERS", (Integer)r.get("VIEW_MEMBERS") == 1);
         retJson.put("DONT_INHERIT_OUS", (Boolean)r.get("DONT_INHERIT_OUS"));
         retJson.put("GROUPS", getSubscriptionDetails(subId, domainName, "GROUPS", null));
         retJson.put("USERS", getSubscriptionDetails(subId, domainName, "USERS", null));
         retJson.put("OUS", getSubscriptionDetails(subId, null, "OUS", null));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getSubscriptionDetails method :: " + var6.getMessage(), (Throwable)var6);
      }

      return retJson;
   }

   public static JSONArray getSubscriptionDetails(Long subId, String domainName, String retObj, JSONArray retJson) {
      try {
         if (subId == null || subId == 0L) {
            return null;
         }

         if (retJson == null) {
            retJson = new JSONArray();
         }

         if ((domainName == null || domainName != null && domainName.equals("")) && !retObj.equalsIgnoreCase("OUS")) {
            Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 0);
            DataObject obj = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
            Row r = obj.getFirstRow("SSPGroupSubscriptions");
            domainName = r.get("DOMAIN_NAME").toString();
         }

         String baseTable = "";
         String joinTable = "";
         String attrib = "";
         String objClass = "";
         List<Column> columns = null;
         String[] selCols = null;
         String[] selAtts = null;
         Query sq = null;
         Criteria criteria = null;
         if (!retObj.equalsIgnoreCase("GROUPS")) {
            if (!retObj.equalsIgnoreCase("USERS") && !retObj.equalsIgnoreCase("OUS")) {
               return retJson;
            }

            if (retObj.equalsIgnoreCase("USERS")) {
               baseTable = "SSPGSUsers";
               joinTable = DomainUtil.getDomainUserTableName(domainName);
               attrib = "SAM_ACCOUNT_NAME";
               objClass = "user";
               selCols = new String[]{"OBJECT_GUID", attrib};
               selAtts = new String[]{"OBJECT_GUID", attrib};
               columns = new ArrayList<>(Arrays.asList(Column.getColumn(baseTable, "OBJECT_GUID"), Column.getColumn(joinTable, attrib)));
            } else if (retObj.equalsIgnoreCase("OUS")) {
               baseTable = "SSPGSOUs";
               joinTable = "ADSMOUDetails";
               attrib = "NAME";
               objClass = "ou";
               selCols = new String[]{"OBJECT_GUID", attrib, "DISTINGUISHED_NAME"};
               selAtts = new String[]{"OBJECT_GUID", attrib, "DISTINGUISHED_NAME"};
               columns = new ArrayList<>(
                  Arrays.asList(
                     Column.getColumn(baseTable, "OBJECT_GUID"), Column.getColumn(joinTable, attrib), Column.getColumn(joinTable, "DISTINGUISHED_NAME")
                  )
               );
            }

            criteria = new Criteria(Column.getColumn(baseTable, "SUB_ID"), subId, 0);
            sq = getGStableQuery(baseTable, joinTable, columns, criteria, attrib);
         } else {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            List<Properties> domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
            baseTable = "SSPGSGroups";
            attrib = "DISPLAY_NAME";
            objClass = "group";
            selCols = new String[]{"OBJECT_GUID", attrib, "DOMAIN_NAME"};
            selAtts = new String[]{"OBJECT_GUID", attrib, "DOMAIN_NAME"};
            criteria = new Criteria(Column.getColumn(baseTable, "SUB_ID"), subId, 0);
            UnionQuery unionQuery = null;
            Query prevQuery = null;

            for (Properties domainProp : domainList) {
               joinTable = DomainUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
               columns = new ArrayList<>(
                  Arrays.asList(Column.getColumn(baseTable, "OBJECT_GUID"), Column.getColumn(joinTable, attrib), Column.getColumn(joinTable, "DOMAIN_NAME"))
               );
               Query curQuery = getGStableQuery(baseTable, joinTable, columns, criteria, attrib);
               if (unionQuery != null) {
                  unionQuery = unionQuery.union(curQuery, false);
               } else if (prevQuery != null) {
                  unionQuery = new UnionQueryImpl(prevQuery, curQuery, false);
               }

               prevQuery = curQuery;
            }

            sq = (Query)(unionQuery != null ? unionQuery : prevQuery);
         }

         if (sq != null) {
            retJson = getGStableData(sq, selCols, selAtts, objClass, retJson);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in getSubscriptionDetails method :: " + var20.getMessage(), (Throwable)var20);
      }

      return retJson;
   }

   public static Query getGStableQuery(String baseTable, String joinTable, List<Column> columns, Criteria criteria, String sortColumnName) {
      SelectQuery sq = new SelectQueryImpl(new Table(baseTable));

      try {
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
         sq.addSelectColumns(columns);
         SortColumn sortColumn = new SortColumn(joinTable, sortColumnName, true);
         sq.addSortColumn(sortColumn);
         sq.setCriteria(criteria);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getGStableQuery method :: " + var7.getMessage(), (Throwable)var7);
      }

      return sq;
   }

   public static JSONArray getGStableData(Query sq, String[] columns, String[] attribs, String objClass, JSONArray retJson) {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject jsonobj = new JSONObject();

            for (int i = 0; i < columns.length; i++) {
               jsonobj.put(attribs[i], (String)dataSet.getValue(columns[i]));
            }

            jsonobj.put("OBJECT_CLASS", objClass);
            retJson.put(jsonobj);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getGStableData method :: " + var13.getMessage(), (Throwable)var13);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return retJson;
   }

   public static String changeStatus(Long subId) {
      Boolean status = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
         Row r = obj.getFirstRow("SSPGroupSubscriptions");
         status = (Boolean)r.get("STATUS");
         r.set("STATUS", !status);
         obj.updateRow(r);
         CommonUtil.getPersistence().update(obj);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in changeStatus method :: " + var5.getMessage(), (Throwable)var5);
         return null;
      }

      return !status ? "enabled" : "disabled";
   }

   public static void deleteSubscription(Long subId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 0);
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            crit = crit.and(new Criteria(Column.getColumn("SSPGroupSubscriptions", "DOMAIN_NAME"), DomainHandler.getDomainName(loginId), 0, false));
         }

         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in deleteSubscription method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static Boolean isSubscriptionNameExist(Long subId, String name) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "NAME"), name, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 1));
         DataObject o = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
         if (!o.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in isSubscriptionNameExist method :: " + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   public static void addSubscription(
      String name,
      String description,
      String domain_name,
      boolean view_members,
      boolean dont_inherit_OU,
      JSONArray grpsJson,
      JSONArray usrsJson,
      JSONArray ouJson
   ) {
      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPGroupSubscriptions");
         r.set("NAME", name);
         r.set("DESCRIPTION", description);
         r.set("DOMAIN_NAME", domain_name);
         r.set("VIEW_MEMBERS", view_members ? 1 : 0);
         r.set("DONT_INHERIT_OUS", dont_inherit_OU);
         r.set("STATUS", true);
         obj.addRow(r);
         CommonUtil.getPersistence().update(obj);
         Long subId = (Long)r.get("SUB_ID");
         addSubComponents("group", grpsJson, subId);
         if (usrsJson.length() > 0) {
            addSubComponents("user", usrsJson, subId);
         }

         if (ouJson.length() > 0) {
            addSubComponents("ou", ouJson, subId);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in addSubscription method :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static void addSubComponents(String componentType, JSONArray objGUID, Long subId) {
      try {
         String table = componentType.equalsIgnoreCase("group") ? "SSPGSGroups" : (componentType.equalsIgnoreCase("user") ? "SSPGSUsers" : "SSPGSOUs");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < objGUID.length(); i++) {
            Row ouRow = new Row(table);
            ouRow.set("SUB_ID", subId);
            ouRow.set("OBJECT_GUID", objGUID.getString(i));
            obj.addRow(ouRow);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in addSubComponents method :: " + var7.getMessage(), (Throwable)var7);
      }
   }
}
