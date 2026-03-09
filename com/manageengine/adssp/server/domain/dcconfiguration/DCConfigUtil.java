package com.manageengine.adssp.server.domain.dcconfiguration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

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
         DataObject dcDataObj = CommonUtil.getPersistence(new boolean[0]).get(selQuery);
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
         DataObject dcDataObj = CommonUtil.getPersistence(new boolean[0]).get(selQuery);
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

   public static void deleteDCDetails(String domainName) {
      try {
         Criteria dcCriteria = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(dcCriteria);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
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
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(dcQuery);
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

   public static JSONObject getDefaultDCsOfDomain(String domainName) {
      JSONObject navigationAndSearchData = new JSONObject();
      navigationAndSearchData.put("isSearchMode", false);
      return getDCsOfDomain(domainName, navigationAndSearchData);
   }

   public static JSONObject getDCsOfDomain(String domainName, JSONObject navigationAndSearchData) {
      JSONObject jsonObject = new JSONObject();
      boolean isSearchMode = navigationAndSearchData.getBoolean("isSearchMode");
      String searchData = navigationAndSearchData.optString("searchData", null);
      String navigation = navigationAndSearchData.optString("navigationDetails", null);

      try {
         JSONArray dclist = new JSONArray();
         JSONObject navigationDetails = null;
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMDCConfiguration"));
         Criteria crit = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         if (isSearchMode) {
            crit = crit.and(new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_CONTROLLER_NAME"), "*" + searchData + "*", 2, false));
         }

         selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSMDCConfiguration", "PRIORITY_ID"), true));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDCConfiguration", "*"));
         selectQuery.setCriteria(crit);
         int endCount = 0;
         int totalCount = 0;
         if (navigation != null) {
            navigationDetails = new JSONObject(navigation);
         }

         if (navigationDetails != null) {
            totalCount += QueryUtil.getQueryResultCount(selectQuery);
            com.manageengine.adssp.server.util.CommonUtil.getRangeforNavData(navigationDetails, totalCount);
            selectQuery.setRange(new Range(navigationDetails.getInt("START_COUNT"), navigationDetails.getInt("RECORDS_PER_PAGE")));
         }

         DataObject dObj = com.manageengine.adssp.server.util.CommonUtil.getCachedPersistence().get(selectQuery);
         if (!dObj.isEmpty()) {
            for (Iterator iter = dObj.getRows("ADSMDCConfiguration"); iter.hasNext(); endCount++) {
               Row row = (Row)iter.next();
               String dcName = (String)row.get("DOMAIN_CONTROLLER_NAME");
               dclist.put(dcName);
            }
         }

         jsonObject.put("ALL_DCs", dclist);
         if (navigationDetails != null) {
            com.manageengine.adssp.server.util.CommonUtil.setEndCntForNavData(navigationDetails, endCount);
            jsonObject.put("NAVIGATION_DETAILS", navigationDetails);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return jsonObject;
   }
}
