package com.manageengine.ads.fw.discovery.ad;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADDiscoveryModuleHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void updateDomainModules(Properties domainDetails) throws Exception {
      updateDomainModules(domainDetails, false);
   }

   public static void updateDomainModules(Properties domainDetails, boolean deleteAndUpdate) throws Exception {
      logger.log(Level.INFO, "Updating modules:");
      Table baseTable = new Table("ADSDomainModules");
      Table joinTable = new Table("ADSDomainSubModules");
      SelectQuery query = new SelectQueryImpl(baseTable);
      List cols = new ArrayList();
      Column col1 = Column.getColumn("ADSDomainModules", "*");
      Column col2 = Column.getColumn("ADSDomainSubModules", "*");
      cols.add(col1);
      cols.add(col2);
      query.addSelectColumns(cols);
      Criteria c = new Criteria(Column.getColumn("ADSDomainModules", "IS_ENABLED"), true, 0);
      c = c.and(new Criteria(Column.getColumn("ADSDomainSubModules", "IS_ENABLED"), true, 0));
      if (deleteAndUpdate) {
         c = c.and(new Criteria(Column.getColumn("ADSDomainSubModules", "IS_DEL_UPDATE_ENABLED"), true, 0));
      }

      SortColumn sortCol = new SortColumn(Column.getColumn("ADSDomainSubModules", "ORDER_ID"), true);
      query.addSortColumn(sortCol);
      query.setCriteria(c);
      query.addJoin(new Join(baseTable, joinTable, new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2));
      DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(query);
      if (!dataObj.isEmpty()) {
         Iterator it = dataObj.getRows("ADSDomainSubModules");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String sub_module_name = (String)r.get("SUB_MODULE_NAME");
            String dbClassName = (String)r.get("DB_IMPL_CLASS_NAME");
            String implClassName = (String)r.get("IMPL_CLASS_NAME");
            Class dbClassToInvoke = Class.forName(dbClassName.trim());
            ADDiscoveryDBInterface domainDB = (ADDiscoveryDBInterface)dbClassToInvoke.newInstance();
            Properties prop = new Properties();
            prop.putAll(domainDetails);
            prop.putAll(domainDB.getDetails(domainDetails.getProperty("DOMAIN_NAME")));
            Class implClassToInvoke = Class.forName(implClassName.trim());
            ADDiscoveryNativeInterface domainImpl = (ADDiscoveryNativeInterface)implClassToInvoke.newInstance();
            domainImpl.getDetails(prop, domainDB, deleteAndUpdate);
            logger.log(Level.INFO, sub_module_name + "\t----\t[COMPLETED]");
         }
      }
   }
}
