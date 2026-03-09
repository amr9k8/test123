package com.adventnet.sym.adsm.common.server.mailalias;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class GSConfigHandler {
   public static final String GRP_SUBCRIPT_TABLE = "SSPGroupSubscriptions";
   public static final String GS_GROUPS_TABLE = "SSPGSGroups";
   public static final String GS_USERS_TABLE = "SSPGSUsers";
   public static final String GS_OUS_TABLE = "SSPGSOUs";
   public static final int TRUE = 1;
   public static final int FALSE = 0;

   public static JSONObject getSubscriptionsList() {
      JSONObject retJson = null;

      try {
         Criteria crit = null;
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred.getLoginId();
         if (!ADMPRoleHandler.isADSSPUser(loginId)) {
            crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "DOMAIN_NAME"), DomainHandler.getDomainName(loginId), 0, false);
         }

         DataObject obj = CommonUtil.getPersistence().get("SSPGroupSubscriptions", crit);
         if (!obj.isEmpty()) {
            retJson = new JSONObject();
            int i = 0;

            for (Iterator subscriptionIterator = obj.getRows("SSPGroupSubscriptions"); subscriptionIterator.hasNext(); i++) {
               Row r = (Row)subscriptionIterator.next();
               JSONObject subJson = new JSONObject();
               Long subId = (Long)r.get("SUB_ID");
               String domainName = r.get("DOMAIN_NAME").toString();
               subJson.put("SUB_ID", subId);
               subJson.put("NAME", r.get("NAME").toString());
               subJson.put("DESCRIPTION", r.get("DESCRIPTION").toString());
               subJson.put("DOMAIN_NAME", domainName);
               subJson.put("STATUS", (Boolean)r.get("STATUS"));
               subJson.put("VIEW_MEMBERS", (Integer)r.get("VIEW_MEMBERS") == 1);
               subJson.put("DONT_INHERIT_OUS", (Boolean)r.get("DONT_INHERIT_OUS"));
               subJson.put("GROUPS", getSubscriptionDetails(subId, domainName, "GROUPS", null));
               JSONArray usrsJson = getSubscriptionDetails(subId, domainName, "USERS", null);
               subJson.put("USERS", getSubscriptionDetails(subId, null, "OUS", usrsJson));
               retJson.put(i + "", subJson);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return retJson;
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
         JSONArray usrsJson = getSubscriptionDetails(subId, domainName, "USERS", null);
         retJson.put("GROUPS", getSubscriptionDetails(subId, domainName, "GROUPS", null));
         retJson.put("USERS", getSubscriptionDetails(subId, null, "OUS", usrsJson));
      } catch (Exception var7) {
         var7.printStackTrace();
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
               joinTable = CommonUtil.getDomainUserTableName(domainName);
               attrib = "SAM_ACCOUNT_NAME";
               objClass = "user";
            } else if (retObj.equalsIgnoreCase("OUS")) {
               baseTable = "SSPGSOUs";
               joinTable = "ADSMOUDetails";
               attrib = "NAME";
               objClass = "ou";
            }

            selCols = new String[]{"OBJECT_GUID", attrib};
            selAtts = new String[]{"OBJECT_GUID", "OBJECT_NAME"};
            List<Column> var28 = new ArrayList<>(Arrays.asList(Column.getColumn(baseTable, "OBJECT_GUID"), Column.getColumn(joinTable, attrib)));
            criteria = new Criteria(Column.getColumn(baseTable, "SUB_ID"), subId, 0);
            sq = getGStableQuery(baseTable, joinTable, var28, criteria, attrib);
         } else {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            List<Properties> domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
            baseTable = "SSPGSGroups";
            attrib = "DISPLAY_NAME";
            objClass = "group";
            selCols = new String[]{"OBJECT_GUID", attrib, "DOMAIN_NAME"};
            selAtts = new String[]{"OBJECT_GUID", "OBJECT_NAME", "DOMAIN_NAME"};
            criteria = new Criteria(Column.getColumn(baseTable, "SUB_ID"), subId, 0);
            UnionQuery unionQuery = null;
            Query prevQuery = null;

            for (Properties domainProp : domainList) {
               joinTable = CommonUtil.getDomainGroupTableName(domainProp.get("DOMAIN_NAME").toString());
               List<Column> var27 = new ArrayList<>(
                  Arrays.asList(Column.getColumn(baseTable, "OBJECT_GUID"), Column.getColumn(joinTable, attrib), Column.getColumn(joinTable, "DOMAIN_NAME"))
               );
               Query curQuery = getGStableQuery(baseTable, joinTable, var27, criteria, attrib);
               if (unionQuery != null) {
                  unionQuery.union(curQuery, false);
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
         var20.printStackTrace();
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
         var7.printStackTrace();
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
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var17) {
            var17.printStackTrace();
         }
      }

      return retJson;
   }

   public static String addSubscription(HttpServletRequest request) {
      Long subId = 0L;

      try {
         String id = request.getParameter("subId");
         String name = request.getParameter("name");
         String grps = StrUtil.htmlUnescape(request.getParameter("hidden_grps"));
         String usrs = StrUtil.htmlUnescape(request.getParameter("hidden_usrs"));
         JSONObject grpsJson = new JSONObject(grps);
         JSONObject usrsJson = new JSONObject(usrs);
         Boolean hasGroup = grpsJson.has("group");
         Boolean hasUser = usrsJson.has("user");
         Boolean hasOu = usrsJson.has("ou");
         if (hasGroup
            && (!hasGroup || grpsJson.getJSONObject("group").length() != 0)
            && !((!hasUser || hasUser && usrsJson.getJSONObject("user").length() == 0) & (!hasOu || hasOu && usrsJson.getJSONObject("ou").length() == 0))) {
            if (id != null && !"".equals(id)) {
               deleteSubscription(Long.parseLong(id));
            }

            DataObject subDO = CommonUtil.getPersistence()
               .get("SSPGroupSubscriptions", new Criteria(Column.getColumn("SSPGroupSubscriptions", "NAME"), name, 0, false));
            if (!subDO.isEmpty()) {
               return "adssp.configuration.selfservice.error_subscription_name_exists";
            } else {
               DataObject obj = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("SSPGroupSubscriptions");
               r.set("NAME", name);
               r.set("DESCRIPTION", request.getParameter("desc"));
               r.set("DOMAIN_NAME", request.getParameter("domainName"));
               r.set("VIEW_MEMBERS", request.getParameter("viewMembers") != null ? 1 : 0);
               r.set("DONT_INHERIT_OUS", Boolean.valueOf(request.getParameter("dontInheritOus")));
               r.set("STATUS", true);
               obj.addRow(r);
               CommonUtil.getPersistence().update(obj);
               subId = (Long)r.get("SUB_ID");
               addSubComponents("group", grpsJson.getJSONObject("group"), subId);
               if (hasUser) {
                  addSubComponents("user", usrsJson.getJSONObject("user"), subId);
               }

               if (hasOu) {
                  addSubComponents("ou", usrsJson.getJSONObject("ou"), subId);
               }

               return "adssp.common.text.success";
            }
         } else {
            return "adssp.admin.general.adsearch.update_error";
         }
      } catch (Exception var14) {
         var14.printStackTrace();
         if (subId != 0L) {
            deleteSubscription(subId);
         }

         return "adssp.admin.general.adsearch.update_error";
      }
   }

   public static void addSubComponents(String componentType, JSONObject component, Long subId) {
      try {
         String table = componentType.equalsIgnoreCase("group") ? "SSPGSGroups" : (componentType.equalsIgnoreCase("user") ? "SSPGSUsers" : "SSPGSOUs");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Iterator objIterator = component.keys();

         while (objIterator.hasNext()) {
            Row ouRow = new Row(table);
            ouRow.set("SUB_ID", subId);
            ouRow.set("OBJECT_GUID", (String)objIterator.next());
            obj.addRow(ouRow);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void deleteSubscription(Long subId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGroupSubscriptions", "SUB_ID"), subId, 0);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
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
         var5.printStackTrace();
         return null;
      }

      return !status ? "enableIcon" : "disableIcon";
   }

   public static void deleteFromGSUsersTable(ArrayList usersList) {
      try {
         String[] users = usersList.toArray(new String[usersList.size()]);
         Criteria crit = new Criteria(Column.getColumn("SSPGSUsers", "OBJECT_GUID"), users, 8);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var3) {
         var3.printStackTrace();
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
         var4.printStackTrace();
      }

      return false;
   }
}
