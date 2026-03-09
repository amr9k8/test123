package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.util.IPV4AddressMatcher;
import java.net.InetAddress;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPGeoLocationAnalyzer implements CAPFactorAnalyzerInterface {
   private static Logger logger = Logger.getLogger(CAPGeoLocationAnalyzer.class.getName());
   private Integer factorTagId;
   private static final String IP_LOCATION_FINDER_URL = "IP_LOCATION_FINDER_URL";

   public CAPGeoLocationAnalyzer(Integer factorTagId) {
      this.factorTagId = factorTagId;
   }

   @Override
   public JSONObject getConfigurationDetails() {
      JSONObject details = new JSONObject();

      try {
         details.put(CAPGeoLocationAnalyzer.UI_CONSTANTS.COUNTRY_LIST.toString(), getCountryDetails());
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return details;
   }

   @Override
   public JSONObject getConditionDetails() {
      JSONObject details = new JSONObject();

      try {
         Row row = (Row)DBUtil.getRowFromTable("IDMFConditionalAccessFactorsConfiguration", "FACTOR_TAG_ID", this.factorTagId);
         details.put("FACTOR_VALUES", new JSONObject(row.get("FACTOR_VALUES").toString()));
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return details;
   }

   @Override
   public Object createCondition(DataObject dataObject, JSONObject details) throws DataAccessException {
      Row row = new Row("IDMFConditionalAccessFactorsConfiguration");
      Object tagId = row.get("FACTOR_TAG_ID");
      row.set("FACTOR_VALUES", details.toString());
      dataObject.addRow(row);
      return tagId;
   }

   @Override
   public boolean isMatches() {
      try {
         JSONObject factorValues = this.getConditionDetails().getJSONObject("FACTOR_VALUES");
         JSONArray selectedCountryCodes = factorValues.getJSONArray(CAPGeoLocationAnalyzer.UI_CONSTANTS.SELECTED_COUNTRY_CODES.toString());
         String[] proxyIPs = factorValues.optString("PROXY_SERVERS").split(",");
         InetAddress remoteAddress = CAPUtil.getParsedRequest().getRemoteAddress(proxyIPs);
         if (remoteAddress.isSiteLocalAddress()) {
            return false;
         }

         if (selectedCountryCodes.length() > 0) {
            String accessedCountry = getLocationDetails(remoteAddress.getHostAddress());
            if (accessedCountry != null) {
               for (int i = 0; i < selectedCountryCodes.length(); i++) {
                  if (selectedCountryCodes.getString(i).equals(accessedCountry)) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception", (Throwable)var7);
      }

      return false;
   }

   @Override
   public Integer getFactorTagId() {
      return this.factorTagId;
   }

   public static String getLocationDetails(String ipAddress) {
      Object countryCode = null;

      try {
         long ipLongAddress = IPV4AddressMatcher.ipToLong(InetAddress.getByName(ipAddress));
         Criteria crit = new Criteria(Column.getColumn("IPGeoLocationData", "IP_RANGE_START"), ipLongAddress, 6);
         crit = crit.and(new Criteria(Column.getColumn("IPGeoLocationData", "IP_RANGE_END"), ipLongAddress, 4));
         DataObject dataObject = CommonUtil.getCachedPersistence().get("IPGeoLocationData", crit);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("IPGeoLocationData");
            return (String)row.get("COUNTRY_CODE");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception", (Throwable)var7);
      }

      return (String)countryCode;
   }

   public static JSONArray getCountryDetails() {
      JSONArray countries = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistenceLite().get("ADSCountries", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows("ADSCountries");

            while (rowsIterator.hasNext()) {
               try {
                  countries.put(com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON((Row)rowsIterator.next()));
               } catch (Exception var4) {
                  logger.log(Level.SEVERE, "Exception", (Throwable)var4);
               }
            }
         }
      } catch (DataAccessException var5) {
         logger.log(Level.INFO, "Exception", (Throwable)var5);
      }

      return countries;
   }

   @Override
   public void setUsageStatisticsData(Properties usageProp) {
      usageProp.put("GEO_LOC_ENABLED", true);
   }

   public static enum UI_CONSTANTS {
      COUNTRY_LIST,
      SELECTED_COUNTRY_CODES,
      COUNTRY_NAME,
      COUNTRY_CODE,
      REGION,
      CITY;
   }
}
