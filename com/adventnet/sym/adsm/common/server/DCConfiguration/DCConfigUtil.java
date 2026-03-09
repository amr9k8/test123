package com.adventnet.sym.adsm.common.server.DCConfiguration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.admin.SiteBasedDCHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class DCConfigUtil {
   private static Logger logger = Logger.getLogger(DCConfigUtil.class.getName());
   public static final String DC_TABLE = "ADSMDCConfiguration";
   public static final String OU_DC_MAPPING_TABLE = "SSPOUDCMapping";
   public static final String OU_CONFIG_TABLE = "SSPOUConfiguration";
   public static final Integer DEF_DCS_COUNT = 3;

   public static ArrayList getDCNames(String domainName) {
      ArrayList dcNameList = new ArrayList();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("ADSMDCConfiguration"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDCConfiguration", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0);
         selQuery.setCriteria(criteria);
         SortColumn srtCol = new SortColumn(Column.getColumn("ADSMDCConfiguration", "PRIORITY_ID"), true);
         selQuery.addSortColumn(srtCol);
         DataObject dcDataObj = CommonUtil.getPersistence().get(selQuery);
         if (dcDataObj.isEmpty()) {
            return dcNameList;
         }

         Iterator ite = dcDataObj.getRows("ADSMDCConfiguration");

         while (ite.hasNext()) {
            Row rw = (Row)ite.next();
            dcNameList.add((String)rw.get("DOMAIN_CONTROLLER_NAME"));
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return dcNameList;
   }

   public static String getDCDetails(String domainName, ArrayList dcsList) {
      String firstDC = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("ADSMDCConfiguration"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDCConfiguration", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0);
         selQuery.setCriteria(criteria);
         SortColumn srtCol = new SortColumn(Column.getColumn("ADSMDCConfiguration", "PRIORITY_ID"), true);
         selQuery.addSortColumn(srtCol);
         DataObject dcDataObj = CommonUtil.getPersistence().get(selQuery);
         Iterator ite = dcDataObj.getRows("ADSMDCConfiguration", criteria);

         while (ite.hasNext()) {
            Row rw = (Row)ite.next();
            String dcName = (String)rw.get("DOMAIN_CONTROLLER_NAME");
            if (firstDC == null && (Long)rw.get("PRIORITY_ID") == 1L) {
               firstDC = dcName;
            }

            Properties dcProps = new Properties();
            String msg = (String)rw.get("MESSAGE");
            if (msg == null) {
               dcProps.put("MESSAGE", "null");
            } else {
               dcProps.put("MESSAGE", msg);
            }

            dcProps.put("DCS", dcName);
            dcProps.put("PRIORITY_ID", rw.get("PRIORITY_ID"));
            dcProps.put("DC_ID", rw.get("DOMAIN_CONTROLLER_ID"));
            dcsList.add(dcProps);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return firstDC;
   }

   public static void deleteDCDetails(String domainName) {
      try {
         Criteria dcCriteria = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence().delete(dcCriteria);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static JSONArray getDefaultDCsOfDomain(String domainName) {
      Range range = new Range(0, DEF_DCS_COUNT);
      return getDCsOfDomain(domainName, range);
   }

   public static String getFirstDC(String domainName) {
      String dcName = null;

      try {
         Range range = new Range(0, 1);
         JSONArray dcArray = getDCsOfDomain(domainName, range);
         dcName = (String)dcArray.get(0);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return dcName;
   }

   public static JSONArray getDCsOfDomain(String domainName, Range range) {
      JSONArray dcList = new JSONArray();

      try {
         SelectQuery dcQuery = new SelectQueryImpl(Table.getTable("ADSMDCConfiguration"));
         Criteria crit = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         dcQuery.setCriteria(crit);
         dcQuery.addSortColumn(new SortColumn(Column.getColumn("ADSMDCConfiguration", "PRIORITY_ID"), true));
         dcQuery.addSelectColumn(Column.getColumn("ADSMDCConfiguration", "*"));
         if (range != null) {
            dcQuery.setRange(range);
         }

         logger.log(Level.FINE, "SEL QUERY TO GET ALL DCS :: " + RelationalAPI.getInstance().getSelectSQL(dcQuery));
         DataObject dObj = CommonUtil.getPersistence().get(dcQuery);
         if (!dObj.isEmpty()) {
            Iterator iter = dObj.getRows("ADSMDCConfiguration");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String dcName = (String)row.get("DOMAIN_CONTROLLER_NAME");
               dcList.put(dcName);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return dcList;
   }

   public static JSONArray getDCsToBeUpdated(ArrayList dcList, Hashtable userDetails, String updateInAllDCs) {
      JSONArray dcsToBeUpdated = new JSONArray();

      try {
         Long policyId = (Long)userDetails.get("POLICY_ID");
         String domainName = (String)userDetails.get("DOMAIN_NAME");
         String userName = (String)userDetails.get("USER_NAME");
         String userDN = "";
         String userOUDN = "";
         String ouName = UserUtil.getReqUserAttribute(userName, domainName, "OU_NAME");
         if (ouName == null || ouName.equals("")) {
            Properties userProerties = UserUtil.getUserObjectDetails(userName, domainName, new String[]{"distinguishedName"}, true);
            userDN = (String)((ArrayList)userProerties.get("distinguishedName")).get(0);
            userOUDN = userDN.substring(userDN.indexOf(",") + 1, userDN.length());
            String ou = StringUtil.getOUName(userOUDN);
            ouName = ou != null && !userOUDN.equalsIgnoreCase(ou) ? domainName + "/" + ou : domainName;
         }

         String ouObjectGuid = SiteBasedDCHandler.getOuObjectGuid(domainName, ouName);
         boolean isOverwriteDcUpdater = SiteBasedDCHandler.isOverWriteEnabled(domainName);
         Long configID = null;
         if (isOverwriteDcUpdater) {
            if (ouObjectGuid != null) {
               configID = SiteBasedDCHandler.getConfigIdForOU(ouObjectGuid, domainName);
            } else if (!userOUDN.equals("")) {
               configID = SiteBasedDCHandler.getConfigIdForOUDN(userOUDN, domainName);
            }

            if (configID != null) {
               dcsToBeUpdated = getDCsForID(configID);
               if (dcsToBeUpdated != null && dcsToBeUpdated.length() != 0) {
                  return dcsToBeUpdated;
               }
            }
         }

         if (updateInAllDCs != null && updateInAllDCs.equals("1")) {
            dcsToBeUpdated = new JSONArray(dcList);
         } else {
            dcsToBeUpdated = AdvancedPolicyHandler.getDCsToBeUpdatedForRU(policyId);
            if (dcsToBeUpdated.length() == 0) {
               if (ouObjectGuid != null) {
                  configID = SiteBasedDCHandler.getConfigIdForOU(ouObjectGuid, domainName);
               } else if (!userOUDN.equals("")) {
                  configID = SiteBasedDCHandler.getConfigIdForOUDN(userOUDN, domainName);
               }

               if (configID != null) {
                  dcsToBeUpdated = getDCsForID(configID);
                  if (dcsToBeUpdated != null && dcsToBeUpdated.length() != 0) {
                     return dcsToBeUpdated;
                  }
               }

               Range range = new Range(0, 1);
               dcsToBeUpdated = getDCsOfDomain((String)userDetails.get("DOMAIN_NAME"), range);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return dcsToBeUpdated;
   }

   public static JSONArray getDCsForID(Long configId) {
      JSONArray dcsList = new JSONArray();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPOUDCMapping"));
         selQuery.addSelectColumn(Column.getColumn("SSPOUDCMapping", "*"));
         SortColumn srtCol = new SortColumn(Column.getColumn("SSPOUDCMapping", "PRIORITY_ID"), true);
         selQuery.addSortColumn(srtCol);
         Join join = new Join("SSPOUDCMapping", "ADSMDCConfiguration", new String[]{"DC_NAME"}, new String[]{"DOMAIN_CONTROLLER_NAME"}, 2);
         selQuery.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn("SSPOUDCMapping", "CONFIG_ID"), configId, 0);
         selQuery.setCriteria(crit);
         DataObject dObj = CommonUtil.getPersistence().get(selQuery);
         if (!dObj.isEmpty()) {
            Iterator iter = dObj.getRows("SSPOUDCMapping");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               dcsList.put((String)row.get("DC_NAME"));
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return dcsList;
   }

   public static boolean isDCExistInDomain(String domainName, ArrayList dcList) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_CONTROLLER_NAME"), dcList.toArray(), 8));
         return !CommonUtil.getPersistence().get("ADSMDCConfiguration", c).isEmpty();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isDCExistInDomain " + var3.getMessage());
         return false;
      }
   }
}
