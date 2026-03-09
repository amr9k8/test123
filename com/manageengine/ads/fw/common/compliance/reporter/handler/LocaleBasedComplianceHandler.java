package com.manageengine.ads.fw.common.compliance.reporter.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.reporter.ComplianceManager;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LocaleBasedComplianceHandler {
   private static String countryTableName = "ADSCountries";
   private static final Logger LOGGER = Logger.getLogger(LocaleBasedComplianceHandler.class.getName());

   public static void localeBasedComplianceChanges(String customerCountry) {
      try {
         DataObject dobj = CommonUtil.getPersistence()
            .get(Arrays.asList(countryTableName, "ADSComplianceVsCountry", "CompliancePolicy", "ADSLayout"), (Criteria)null);
         Iterator iterator = dobj.getRows("ADSLayout");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long layOutId = (Long)row.get("LAYOUT_ID");
            ComplianceManager.enableOrDisableCompliance(layOutId, false);
         }

         LOGGER.log(Level.INFO, "All Region based compliance are disabled.");
         if (customerCountry != null) {
            Criteria criteria = new Criteria(Column.getColumn(countryTableName, "CO"), customerCountry, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSComplianceVsCountry", "IS_CHECKED"), false, 0));
            dobj = CommonUtil.getPersistence().get(Arrays.asList(countryTableName, "ADSComplianceVsCountry", "CompliancePolicy", "ADSLayout"), criteria);
            if (!dobj.isEmpty()) {
               iterator = dobj.getRows("ADSLayout");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  Long layOutId = (Long)row.get("LAYOUT_ID");
                  DataObject dataObject = dobj.getDataObject(dobj.getTableNames(), row);
                  row = dataObject.getFirstRow("ADSComplianceVsCountry");
                  ComplianceManager.enableOrDisableCompliance(layOutId, (Boolean)row.get("IS_ENABLED"));
                  row.set("IS_CHECKED", true);
                  dobj.updateRow(row);
               }

               LOGGER.log(Level.INFO, "Specific Region based compliance are enabled for :::" + customerCountry);
               CommonUtil.getPersistence().update(dobj);
            } else {
               LOGGER.log(Level.INFO, "No new compliance found for the country :::" + customerCountry);
            }
         }
      } catch (DataAccessException | BaseStatusCode var7) {
         LOGGER.log(Level.SEVERE, "Exception in handling locale based compliance", (Throwable)var7);
      }
   }
}
