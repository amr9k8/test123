package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class APCUtil {
   public static Hashtable getRequiredPCValues(Long policyId, ArrayList columnNames, String tableName) {
      Hashtable ret = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);

            for (int i = 0; i < columnNames.size(); i++) {
               if (r.get((String)columnNames.get(i)) != null) {
                  ret.put(columnNames.get(i), r.get((String)columnNames.get(i)).toString());
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return ret;
   }

   public static void setRequestedPCValues(Long policyId, String tableName, Hashtable kv) {
      try {
         HashMap kvM = new HashMap();
         Enumeration e = kv.keys();

         while (e.hasMoreElements()) {
            String col = (String)e.nextElement();
            kvM.put(col, kv.get(col));
         }

         setRequestedPCValues(policyId, tableName, kvM);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void setRequestedPCValues(Long policyId, String tableName, HashMap kv) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = CommonUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);

            for (String col : kv.keySet()) {
               r.set(col, kv.get(col));
            }

            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static Hashtable getPolNotVals(Long policyId, String[] notIds) {
      Hashtable ret = new Hashtable();

      try {
         Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notIds, 8));
         DataObject obj = CommonUtil.getPersistence().get("PolicyNotifications", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Hashtable kv = new Hashtable();
               kv.put("NOTIFICATION_ID", (Long)row.get("NOTIFICATION_ID"));
               kv.put("NOTIFICATION_TYPE", (String)row.get("NOTIFICATION_TYPE"));
               kv.put("SUBJECT", (String)row.get("SUBJECT"));
               kv.put("MAIL_CONTENT", (String)row.get("MAIL_CONTENT"));
               kv.put("ENABLED", (Long)row.get("ENABLED"));
               ret.put((Long)row.get("NOTIFICATION_ID"), kv);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return ret;
   }

   public static void setPolNotVals(Long policyId, Hashtable kv) {
      try {
         String[] notIds = (String[])kv.get("NOTIFICATION_IDS");
         Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notIds, 8));
         DataObject obj = CommonUtil.getPersistence().get("PolicyNotifications", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Hashtable det = (Hashtable)kv.get((Long)row.get("NOTIFICATION_ID"));
               Enumeration e = det.keys();

               while (e.hasMoreElements()) {
                  String col = (String)e.nextElement();
                  row.set(col, det.get(col));
               }

               obj.updateRow(row);
            }

            CommonUtil.getPersistenceLite().update(obj);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static String getDomainName(Long policyId) {
      Connection connection = null;
      DataSet dataSet = null;
      String domainName = "";

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addJoin(
            new Join(
               Table.getTable("PolicyConfiguration"), Table.getTable("ADSMDomainConfiguration"), new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2
            )
         );
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"));
         sq.setCriteria(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);
         if (dataSet.next()) {
            domainName = "{'DOMAIN_NAME':'"
               + (String)dataSet.getValue("DOMAIN_NAME")
               + "', 'DOMAIN_FLAT_NAME':'"
               + (String)dataSet.getValue("DOMAIN_FLAT_NAME")
               + "', 'POLICY_ID':'"
               + (Long)dataSet.getValue("POLICY_ID")
               + "', 'DOMAIN_DNS_NAME':'"
               + (String)dataSet.getValue("DOMAIN_DNS_NAME")
               + "'}";
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (SQLException var13) {
            var13.printStackTrace();
         }
      }

      return domainName;
   }

   public static Properties enrollBlocking(Long loginId, Long policyId, Boolean valAns, String type, HttpServletRequest request) {
      JSONObject requestObject = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
      Properties result = new Properties();
      JSONObject returnObject = MFAUtil.enrollBlocking(loginId, policyId, valAns, requestObject);

      for (String key : returnObject.keySet()) {
         Object value = returnObject.get(key);
         result.setProperty(key, value.toString());
      }

      return result;
   }

   public static Row getAppliedPwdPolicy(Long policyId) {
      try {
         String tableName = "SSPPasswordPolicy";
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         Criteria appliedCrit = new Criteria(Column.getColumn(tableName, "FORCE_LEVEL"), "0", 1);
         appliedCrit = appliedCrit.or(new Criteria(Column.getColumn(tableName, "LEVEL_NAME"), "Strong", 0));
         crit = crit.and(appliedCrit);
         selQuery.setCriteria(crit);
         selQuery.addSelectColumn(Column.getColumn(tableName, "*"));
         selQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, "FORCE_LEVEL"), false));
         DataObject obj = CommonUtil.getPersistence().get(selQuery);
         if (!obj.isEmpty()) {
            return obj.getFirstRow(tableName);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return null;
   }

   public static String getAlgorithm(Long policyId) {
      String tableName = "SSPQASettings";
      Criteria c = null;
      String algorithm = "";

      try {
         c = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0, false);
         DataObject dataobject = CommonUtil.getPersistence().get(tableName, c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow(tableName);
            algorithm = r.get("ALGORITHM").toString();
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return algorithm;
   }

   public static JSONArray getEncryptionAlgorithms() {
      JSONArray algorithmArray = new JSONArray();
      String tableName = "SSPEncryptionAlgorithms";
      Criteria c = null;

      try {
         DataObject dataobject = CommonUtil.getPersistence().get(tableName, c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows(tableName);

            while (it.hasNext()) {
               JSONObject algorithm = new JSONObject();
               Row r = (Row)it.next();
               algorithm.put("ALGORITHM_ID", r.get("ALGORITHM_ID"));
               algorithm.put("ALGORITHM_DISPLAY_NAME", r.get("ALGORITHM_DISPLAY_NAME"));
               algorithm.put("ALGORITHM", r.get("ALGORITHM"));
               algorithmArray.put(algorithm);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return algorithmArray;
   }

   public static ArrayList getAllDomainPolicyIds() {
      ArrayList list = new ArrayList();

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         Criteria c = null;
         if (!ADMPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            c = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         }

         DataObject dataobject = CommonUtil.getPersistence().get("PolicyConfiguration", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("PolicyConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long policyId = (Long)r.get("POLICY_ID");
               list.add(policyId);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return list;
   }
}
