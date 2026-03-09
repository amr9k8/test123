package com.adventnet.sym.adsm.common.server.DCConfiguration;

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
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DCConfigHandler {
   private static Logger logger = Logger.getLogger(DCConfigHandler.class.getName());

   public static JSONObject getDCConfigDetails(String domainGuid) {
      JSONObject domainDetails = new JSONObject();

      try {
         Hashtable domainGenDetails = DomainUtil.getDomainGenDetails("OBJECT_GUID", domainGuid, new String[]{"NAME", "DISTINGUISHED_NAME"});
         String domainName = (String)domainGenDetails.get("NAME");
         String dnName = (String)domainGenDetails.get("DISTINGUISHED_NAME");
         domainDetails.put("ALL_DCs", DCConfigUtil.getDCsOfDomain(domainName, null));
         getDCsForOUDN(domainName, dnName, domainDetails);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return domainDetails;
   }

   public static ArrayList<Hashtable> getAllDomains(Long loginId) {
      ArrayList<Hashtable> domainList = new ArrayList<>();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("ADSMDomainConfiguration"));
         Join join = new Join("ADSMDomainConfiguration", "ADSMDomainGeneralDetails", new String[]{"DOMAIN_NAME"}, new String[]{"NAME"}, 2);
         selQuery.addJoin(join);
         Criteria crit = DomainUtil.getCritForLoggedInUser(loginId);
         selQuery.setCriteria(crit);
         selQuery.addSortColumn(new SortColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), true));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DEFAULT_NAMING_CONTEXT"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selQuery, connection);

         while (dataSet.next()) {
            Hashtable domainDatas = new Hashtable();
            String objGuid = (String)dataSet.getValue("OBJECT_GUID");
            domainDatas.put("OBJECT_GUID", objGuid);
            domainDatas.put("DOMAIN_NAME", (String)dataSet.getValue("DOMAIN_NAME"));
            domainDatas.put("DEFAULT_NAMING_CONTEXT", (String)dataSet.getValue("DEFAULT_NAMING_CONTEXT"));
            domainDatas.put("IS_DEFAULT_DOMAIN", (String)dataSet.getValue("IS_DEFAULT_DOMAIN"));
            domainDatas.put("DOMAIN_DISPLAY_NAME", (String)dataSet.getValue("DOMAIN_DISPLAY_NAME"));
            domainList.add(domainDatas);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }

         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }
      }

      return domainList;
   }

   public static String getDefDomainGuidByLoginId(long loginId) {
      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMDomainConfiguration");
         tablesList.add("ADSMDomainGeneralDetails");
         Criteria crit = DomainUtil.getCritForLoggedInUser(loginId);
         DataObject dObj = CommonUtil.getPersistence().get(tablesList, crit);
         if (!dObj.isEmpty()) {
            Iterator itAdsmDC = dObj.getRows("ADSMDomainConfiguration");

            while (itAdsmDC.hasNext()) {
               Row r = (Row)itAdsmDC.next();
               String isDefDomain = (String)r.get("IS_DEFAULT_DOMAIN");
               if (isDefDomain.equals("true")) {
                  String domainName = (String)r.get("DOMAIN_NAME");
                  Iterator itAdsmDGD = dObj.getRows("ADSMDomainGeneralDetails");

                  while (itAdsmDGD.hasNext()) {
                     r = (Row)itAdsmDGD.next();
                     if (((String)r.get("NAME")).equals(domainName)) {
                        return (String)r.get("OBJECT_GUID");
                     }
                  }
               }
            }

            return (String)dObj.getFirstValue("ADSMDomainGeneralDetails", "OBJECT_GUID");
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return null;
   }

   public static String getDefDomainGuid() {
      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMDomainConfiguration");
         tablesList.add("ADSMDomainGeneralDetails");
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0, false);
         DataObject dObj = CommonUtil.getPersistence().get(tablesList, crit);
         if (!dObj.isEmpty()) {
            return (String)dObj.getFirstValue("ADSMDomainGeneralDetails", "OBJECT_GUID");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   public static void updateOUDCDetails(JSONObject ouDCDetails, String domainName) throws Exception {
      String[] objGuids = JSONObject.getNames(ouDCDetails);
      String[] modGuids = new String[objGuids.length];
      DataObject dObj = CommonUtil.getPersistence().constructDataObject();
      int x = 0;
      int y = 0;

      for (String guid : objGuids) {
         JSONObject dcDetails = new JSONObject((String)ouDCDetails.get(guid));
         if (((String)dcDetails.get("IS_MODIFIED")).equalsIgnoreCase("true")) {
            modGuids[y++] = objGuids[x];
            JSONArray dcArray = (JSONArray)dcDetails.get("SEL_DCs");
            String isInherit = (String)dcDetails.get("INHERIT");
            Row row = new Row("SSPOUConfiguration");
            row.set("OBJECT_GUID", guid);
            row.set("INHERIT_CHILD_OUS", Boolean.parseBoolean(isInherit));
            row.set("DOMAIN_NAME", domainName);
            dObj.addRow(row);

            for (int index = 0; index < dcArray.length(); index++) {
               Row ouMapRow = new Row("SSPOUDCMapping");
               ouMapRow.set("CONFIG_ID", row.get("CONFIG_ID"));
               ouMapRow.set("DC_NAME", dcArray.get(index));
               ouMapRow.set("PRIORITY_ID", index + 1);
               dObj.addRow(ouMapRow);
            }
         }

         x++;
      }

      Criteria crit = new Criteria(Column.getColumn("SSPOUConfiguration", "OBJECT_GUID"), modGuids, 8, false);
      CommonUtil.getPersistence().delete(crit);
      CommonUtil.getPersistence().add(dObj);
   }

   public static JSONObject getSelDCsForGuid(String selGuid, String domainName) {
      JSONObject selDCs = new JSONObject();
      String ouDN = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
         Join join = new Join("ADSMOUDetails", "ADSMDomainGeneralDetails", new String[]{"DOMAIN_NAME"}, new String[]{"NAME"}, 2);
         selQuery.addJoin(join);
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "DISTINGUISHED_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         Criteria crit = new Criteria(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"), selGuid, 0, false);
         crit = crit.or(new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"), selGuid, 0, false));
         selQuery.setCriteria(crit);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selQuery, connection);
         logger.log(Level.FINE, "QUERY TO GET  DN IS ::" + RelationalAPI.getInstance().getSelectSQL(selQuery));

         while (dataSet.next()) {
            ouDN = (String)dataSet.getValue(2);
            if (ouDN == null) {
               ouDN = (String)dataSet.getValue(1);
            }
         }

         getDCsForOUDN(domainName, ouDN, selDCs);
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }

         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }
      }

      return selDCs;
   }

   public static void getDCsForOUDN(String domainName, String ouDN, JSONObject dcDetails) {
      new JSONArray();
      Boolean inheritChildOUs = true;
      Long configId = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPOUConfiguration"));
         Join join = new Join("SSPOUConfiguration", "ADSMOUDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         Join domGenDetailJoin = new Join("SSPOUConfiguration", "ADSMDomainGeneralDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(domGenDetailJoin);
         Criteria crit = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0, false);
         crit = crit.or(new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0, false));
         selQuery.setCriteria(crit);
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "DISTINGUISHED_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "NAME"));
         selQuery.addSelectColumn(Column.getColumn("SSPOUConfiguration", "*"));
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selQuery, connection);
         Boolean isOUAvail = false;
         String dcDN = "";
         logger.log(Level.FINE, "QUERY TO GET THE DCS FOR DN" + ouDN + " IS ::" + RelationalAPI.getInstance().getSelectSQL(selQuery));
         ouDN = ouDN.toLowerCase();

         while (dataSet.next()) {
            String allOUs = (String)dataSet.getValue(1);
            if (allOUs == null) {
               allOUs = (String)dataSet.getValue(2);
            }

            allOUs = allOUs.toLowerCase();
            Boolean isInherit = (Boolean)dataSet.getValue("INHERIT_CHILD_OUS");
            if (ouDN.equalsIgnoreCase(allOUs)) {
               configId = (Long)dataSet.getValue("CONFIG_ID");
               isOUAvail = true;
               inheritChildOUs = isInherit;
            } else if (ouDN.endsWith(allOUs) && !isOUAvail && !dcDN.equals(allOUs) && allOUs.indexOf(dcDN) != -1) {
               inheritChildOUs = isInherit;
               if (isInherit || !dcDN.equals("")) {
                  dcDN = allOUs;
                  configId = (Long)dataSet.getValue("CONFIG_ID");
               }
            }
         }
      } catch (Exception var30) {
         var30.printStackTrace();
      } finally {
         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var28) {
               var28.printStackTrace();
            }
         }

         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var27) {
               var27.printStackTrace();
            }
         }
      }

      try {
         JSONArray dcList = configId != null ? DCConfigUtil.getDCsForID(configId) : DCConfigUtil.getDefaultDCsOfDomain(domainName);
         dcDetails.put("SEL_DCs", dcList);
         dcDetails.put("ALL_DCs", DCConfigUtil.getDCsOfDomain(domainName, null));
         dcDetails.put("INHERIT", inheritChildOUs);
      } catch (Exception var29) {
         var29.printStackTrace();
      }
   }
}
