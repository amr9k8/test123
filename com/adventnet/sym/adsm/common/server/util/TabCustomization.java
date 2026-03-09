package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import java.sql.Connection;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class TabCustomization {
   public static final Long MYINFO_TAB_ID = 1L;
   public static final Long CHANGE_PWD_TAB_ID = 2L;
   public static final Long ENROLLMENT_TAB_ID = 3L;
   public static final Long MY_GROUP_TAB_ID = 4L;
   public static final Long LINK_ACCOUNT_TAB_ID = 5L;
   public static final Long PERSONALIZE_TAB_ID = 6L;
   public static final Long UNAVAILABLE_TAB_ID = 7L;
   public static String[] mobileMtdArray = new String[]{"enrollment", "changePwd", "esearch", "merror", "mfaRecovery"};
   public static String[] mobileTabArray = new String[]{"Enrollment", "ChangePwd", "EmployeeSearch", "Error", "MFARecovery"};
   public static String[] mobileUrlArray = new String[]{
      "mEnrollment.do?isHome=true",
      "mSelfChangePassword.do?isHome=true",
      "mSearch.do?isHome=true",
      "mErrorPage.do?isHome=true",
      "mMFARecovery.do?isHome=true&methodToCall=generateBackupCode"
   };

   public static JSONObject getTabDetails(Long policyId, HttpServletRequest request) {
      JSONObject tabDetails = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         SelectQuery query = new SelectQueryImpl(Table.getTable("SSPTabSettings"));
         Join join = new Join(Table.getTable("SSPTabSettings"), Table.getTable("SSPDomainUserTabs"), new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2);
         Criteria crit = new Criteria(new Column("SSPTabSettings", "POLICY_ID"), policyId, 0);
         query.setCriteria(crit);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn("SSPTabSettings", "TAB_ID"));
         query.addSelectColumn(Column.getColumn("SSPTabSettings", "PRIORITY"));
         query.addSelectColumn(Column.getColumn("SSPTabSettings", "IS_DEFAULT"));
         query.addSelectColumn(Column.getColumn("SSPTabSettings", "TAB_DISPLAY_NAME"));
         query.addSelectColumn(Column.getColumn("SSPDomainUserTabs", "DU_TAB_URL"));
         query.addSelectColumn(Column.getColumn("SSPDomainUserTabs", "TECHNICIAN_TAB_URL"));
         query.addSelectColumn(Column.getColumn("SSPDomainUserTabs", "TAB_NAME"));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject json = new JSONObject();
            Long tabId = (Long)dataSet.getValue("TAB_ID");
            json.put("TAB_ID", tabId);
            json.put("TAB_NAME", (String)dataSet.getValue("TAB_NAME"));
            json.put("TAB_DISPLAY_NAME", rb.getString((String)dataSet.getValue("TAB_DISPLAY_NAME")));
            json.put("DU_TAB_URL", (String)dataSet.getValue("DU_TAB_URL"));
            json.put("TECHNICIAN_TAB_URL", (String)dataSet.getValue("TECHNICIAN_TAB_URL"));
            json.put("PRIORITY", (Long)dataSet.getValue("PRIORITY"));
            json.put("IS_DEFAULT", (Boolean)dataSet.getValue("IS_DEFAULT"));
            tabDetails.put(Long.toString(tabId), json);
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var23) {
               var23.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var22) {
               var22.printStackTrace();
            }
         }
      }

      return tabDetails;
   }

   public static JSONObject getTabDetails(DataObject dataObject, HttpServletRequest request) {
      JSONObject tabDetails = new JSONObject();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Iterator iterator = dataObject.getRows("SSPTabSettings");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long tabId = (Long)row.get("TAB_ID");
            JSONObject json = new JSONObject();
            json.put("TAB_ID", tabId);
            json.put("IS_DEFAULT", (Boolean)row.get("IS_DEFAULT"));
            json.put("PRIORITY", (Long)row.get("PRIORITY"));
            json.put("TAB_DISPLAY_NAME", rb.getString((String)row.get("TAB_DISPLAY_NAME")));
            tabDetails.put(Long.toString(tabId), json);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return tabDetails;
   }

   public static String getDefaultTabId(Long policyId) {
      String tabId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPTabSettings", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPTabSettings", "IS_DEFAULT"), 1L, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPTabSettings", crit);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPTabSettings");
            if (row != null) {
               tabId = (String)row.get("TAB_ID");
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return tabId;
   }

   public static JSONObject getDUTabs() {
      JSONObject tabDetails = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence().get("SSPDomainUserTabs", (Criteria)null);
         Iterator iterator = obj.getRows("SSPDomainUserTabs");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long tabId = (Long)row.get("TAB_ID");
            Long priority = (Long)row.get("PRIORITY");
            JSONObject json = new JSONObject();
            json.put("TAB_ID", tabId);
            json.put("TAB_NAME", (String)row.get("TAB_NAME"));
            json.put("TAB_DISPLAY_NAME", (String)row.get("TAB_DISPLAY_NAME"));
            json.put("DU_TAB_URL", (String)row.get("DU_TAB_URL"));
            json.put("TECHNICIAN_TAB_URL", (String)row.get("TECHNICIAN_TAB_URL"));
            json.put("PRIORITY", priority);
            json.put("IS_DEFAULT", priority.equals(1L) ? Boolean.TRUE : Boolean.FALSE);
            tabDetails.put(Long.toString(tabId), json);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return tabDetails;
   }

   public static Object getTabPriority(JSONObject tabProp, Long tabId) {
      Object priority = null;

      try {
         priority = ((JSONObject)tabProp.get(Long.toString(tabId))).get("PRIORITY");
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return priority;
   }

   public static Properties getTabDetails(Long tabId) {
      Properties prop = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPDomainUserTabs", "TAB_ID"), tabId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPDomainUserTabs", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getRow("SSPDomainUserTabs");
            prop.put("id", r.get("TAB_ID"));
            prop.put("displayName", r.get("TAB_DISPLAY_NAME"));
            prop.put("userTabUrl", r.get("DU_TAB_URL"));
            prop.put("technicianTabUrl", r.get("TECHNICIAN_TAB_URL"));
            prop.put("name", r.get("TAB_NAME"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return prop;
   }

   public static JSONObject getPriorityList(String[] tabList, Long policyId, HttpServletRequest request) {
      JSONObject tabdetails = getTabDetails(policyId, request);
      JSONObject priorityList = new JSONObject();

      try {
         Iterator it = tabdetails.keys();

         while (it.hasNext()) {
            JSONObject tabObj = (JSONObject)tabdetails.get((String)it.next());

            for (String tabName : tabList) {
               if (tabObj.optString("TAB_NAME", null).equalsIgnoreCase(tabName)) {
                  if (tabObj.getBoolean("IS_DEFAULT")) {
                     priorityList.put(tabName, -1L);
                  } else {
                     priorityList.put(tabName, tabObj.getLong("PRIORITY"));
                  }
                  break;
               }
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return priorityList;
   }
}
