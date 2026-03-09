package com.manageengine.ads.fw.iamapps.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.license.LicenseManager;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class CountryUtil {
   private static String tableName = "ADSCountries";
   private static String stateTableName = "ADSCountryStates";
   protected static Logger out = Logger.getLogger("ADSLogger");
   public static List<String> excludedCountries = Arrays.asList(
      "Austria",
      "Belgium",
      "Bulgaria",
      "Croatia",
      "Cyprus",
      "Czech Republic",
      "Denmark",
      "Estonia",
      "Finland",
      "France",
      "Germany",
      "Greece",
      "Hungary",
      "Ireland",
      "Italy",
      "Latvia",
      "Lithuania",
      "Luxembourg",
      "Malta",
      "Netherlands",
      "Poland",
      "Portugal",
      "Romania",
      "Slovakia",
      "Slovenia",
      "Spain",
      "Sweden",
      "United Kingdom"
   );

   public static JSONObject getCountryDetails(String columnName, String columnValue) {
      JSONObject countryDetails = null;

      try {
         DataObject dataObject = DBHandler.getCachedReadPersistence().get(tableName, (Criteria)null);
         if (!dataObject.isEmpty()) {
            Criteria criteria = new Criteria(Column.getColumn(tableName, columnName), columnValue, 0, false);
            Row row = dataObject.getRow(tableName, criteria);
            if (row != null) {
               countryDetails = new JSONObject();

               for (String column : row.getColumns()) {
                  countryDetails.put(column, row.get(column).toString());
               }
            } else {
               out.log(Level.INFO, "No Entry for country: ", columnValue);
            }
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, " ", (Throwable)var9);
      }

      return countryDetails;
   }

   public static JSONObject getStateDetails(String columnName, String columnValue) {
      JSONObject stateDetails = null;

      try {
         DataObject dataObject = DBHandler.getCachedReadPersistence().get(stateTableName, (Criteria)null);
         if (!dataObject.isEmpty()) {
            Criteria criteria = new Criteria(Column.getColumn(stateTableName, columnName), columnValue, 0, false);
            Row row = dataObject.getRow(stateTableName, criteria);
            if (row != null) {
               stateDetails = new JSONObject();

               for (String column : row.getColumns()) {
                  stateDetails.put(column, row.get(column).toString());
               }
            } else {
               out.log(Level.INFO, "No Entry for state: ", columnValue);
            }
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, " ", (Throwable)var9);
      }

      return stateDetails;
   }

   public static JSONObject getLocationFrmIp() {
      JSONObject locationDetails = new JSONObject();

      try {
         Properties params = new Properties();
         params.setProperty("method", "get");
         String locationFinder = CommonUtil.getProductParamValue("IP_LOCATION_FINDER_URL");
         if (locationFinder != null) {
            String response = RestAPIUtil.getConnectionResult(locationFinder, params);
            Pattern pattern = Pattern.compile("var CountryCode=\"(.*?)\";var CountryName=\"(.*?)\"");
            Matcher matcher = pattern.matcher(response);
            if (matcher.find()) {
               String countryCode = matcher.group(1);
               locationDetails.put("countryCode", countryCode);
               String countryName = matcher.group(2);
               locationDetails.put("countryName", countryName);
            }
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Can not connect to the url to get the ip location details,  ", var8.getMessage());
      }

      return locationDetails;
   }

   public static JSONObject getLocationFrmLicense() {
      JSONObject locationDetails = new JSONObject();

      try {
         JSONObject compDetails = LicenseManager.getComponentDetails();
         if (compDetails.has("LicenseDetails")) {
            JSONObject licenseDetails = new JSONObject(compDetails.optString("LicenseDetails", new JSONObject().toString()));
            String countryName = licenseDetails.optString("country", "");
            JSONObject countryValues = getCountryDetails("CO", countryName);
            if (countryValues != null) {
               locationDetails.put("countryCode", countryValues.optString("C", null));
               locationDetails.put("countryName", countryValues.optString("CO", null));
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return locationDetails;
   }

   public static JSONObject getLocationDetails() {
      JSONObject locationDetails = new JSONObject();

      try {
         locationDetails = getLocationFrmLicense();
         if (!locationDetails.has("countryName")) {
            locationDetails = getLocationFrmIp();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return locationDetails;
   }

   public static boolean isExcludedCountry() {
      boolean status = false;

      try {
         Locale locale = new Locale("en", "US");
         Locale defaultLocale = Locale.getDefault();
         String country = defaultLocale.getDisplayCountry(locale);
         Locale productLocale = I18NUtil.getProductLocale();
         String productCountry = productLocale.getDisplayCountry(locale);
         String paramList = CommonUtil.getProductParamValue("EXCLUDED_COUNTRIES");
         List<String> countriesList = paramList != null ? Arrays.asList(paramList.split("\\s*,\\s*")) : excludedCountries;
         status = countriesList.contains(country) || countriesList.contains(productCountry);
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception while checking for Excluded country", (Throwable)var8);
      }

      return status;
   }

   public static JSONObject getCountriesListAsClientServerValues() {
      JSONObject countriesList = new JSONObject();

      try {
         DataObject dO = CommonUtil.getCachedPersistence().get("ADSCountries", (Criteria)null);
         dO.sortRows("ADSCountries", new SortColumn[]{new SortColumn(new Column("ADSCountries", "CO"), true)});
         Iterator iter = dO.getRows("ADSCountries");
         JSONArray countryNames = new JSONArray();
         JSONObject countryCodes = new JSONObject();

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String name = (String)row.get("CO");
            String countryCode = (String)row.get("C");
            JSONObject countryDetails = new JSONObject();
            countryDetails.put("CLIENT_VALUE", name);
            countryDetails.put("SERVER_VALUE", countryCode);
            countryCodes.put(((Long)row.get("COUNTRY_ID")).toString(), countryCode);
            countryNames.put(countryDetails);
         }

         dO = CommonUtil.getCachedPersistence().get("ADSCountryStates", (Criteria)null);
         iter = dO.getRows("ADSCountryStates");
         JSONArray statesNames = new JSONArray();
         JSONObject countryStates = new JSONObject();

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String name = (String)row.get("STATE_NAME");
            String stateCode = (String)row.get("STATE_CODE");
            String cCode = countryCodes.optString(((Long)row.get("COUNTRY_ID")).toString(), null);
            JSONObject stateDetails = new JSONObject();
            stateDetails.put("CLIENT_VALUE", name);
            stateDetails.put("SERVER_VALUE", stateCode);
            statesNames.put(stateDetails);
            if (countryStates.has(cCode)) {
               countryStates.getJSONArray(cCode).put(stateDetails);
            } else {
               countryStates.put(cCode, new JSONArray().put(stateDetails));
            }
         }

         countriesList.put("COUNTRIES", countryNames);
         countriesList.put("STATES", countryStates);
      } catch (Exception var12) {
         out.log(Level.SEVERE, "", (Throwable)var12);
      }

      return countriesList;
   }

   public static JSONObject getDefaultCountryDetails() {
      JSONObject countryDetails = new JSONObject();

      try {
         String countryCode = "US";
         JSONObject licenseData = getLocationFrmLicense();
         if (licenseData.isEmpty()) {
            Properties productDetails = CommonUtil.getProductDetails();
            String defaultLocale = null;
            if (productDetails.containsKey("product.default_locale")) {
               defaultLocale = productDetails.getProperty("product.default_locale");
            }

            Locale locale = defaultLocale != null ? I18NUtil.getLocale(defaultLocale) : Locale.getDefault();
            if (locale.getCountry() != null) {
               countryCode = locale.getCountry();
            }
         } else {
            countryCode = licenseData.optString("countryCode", "US");
         }

         JSONObject countryValues = getCountryDetails("C", countryCode);
         if (countryValues != null) {
            countryDetails.put("countryCode", countryValues.getString("C"));
            countryDetails.put("countryName", countryValues.getString("CO"));
            JSONObject stateDetails = getStateDetails("COUNTRY_ID", countryValues.getString("COUNTRY_ID"));
            if (stateDetails != null) {
               countryDetails.put("stateCode", stateDetails.getString("STATE_CODE"));
               countryDetails.put("stateName", stateDetails.getString("STATE_NAME"));
            }
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "", (Throwable)var6);
      }

      return countryDetails;
   }
}
