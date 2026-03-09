package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Properties;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CAPTimeAnalyzer implements CAPFactorAnalyzerInterface {
   private static Logger logger = Logger.getLogger(CAPDeviceAnalyzer.class.getName());
   private Integer factorTagId;

   public CAPTimeAnalyzer(Integer factorTagId) {
      this.factorTagId = factorTagId;
   }

   private TimeZone getTimeZone() {
      return IDMAPIFactory.getInstance().getCAPDataProvider().getTimeZone(IDMThreadLocal.getCurrentRequest());
   }

   @Override
   public JSONObject getConfigurationDetails() {
      JSONObject details = new JSONObject();

      try {
         details.put(CAPTimeAnalyzer.TIME_CONSTANTS.TIME_ZONE_VALUE.toString(), this.getTimeZoneInfo());
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return details;
   }

   private Calendar getCurrentTime() {
      Calendar calendar = new GregorianCalendar();
      calendar.setTime(new Date(System.currentTimeMillis()));
      calendar.setTimeZone(this.getTimeZone());
      return calendar;
   }

   private int getBitPosition() {
      Calendar calendar = this.getCurrentTime();
      int currentDay = calendar.get(7) - 1;
      int currentDayBitStart = 24 * currentDay;
      return currentDayBitStart + calendar.get(11);
   }

   @Override
   public JSONObject getConditionDetails() {
      try {
         Criteria criteria = new Criteria(new Column("IDMFConditionalAccessFactorsConfiguration", "FACTOR_TAG_ID"), this.factorTagId, 0);
         DataObject dob = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessFactorsConfiguration", criteria);
         Row row = dob.getFirstRow("IDMFConditionalAccessFactorsConfiguration");
         if (row != null) {
            JSONObject conditionDetails = new JSONObject();
            conditionDetails.put("FACTOR_VALUES", new JSONObject((String)row.get("FACTOR_VALUES")));
            return conditionDetails;
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception", (Throwable)var5);
      }

      return null;
   }

   @Override
   public Object createCondition(DataObject dataObject, JSONObject details) throws DataAccessException {
      Row row = new Row("IDMFConditionalAccessFactorsConfiguration");
      row.set("FACTOR_VALUES", details.toString());
      dataObject.addRow(row);
      return row.get("FACTOR_TAG_ID");
   }

   @Override
   public boolean isMatches() {
      try {
         JSONObject conditionDetails = this.getConditionDetails();
         if (conditionDetails != null) {
            JSONObject timeFactors = conditionDetails.optJSONObject("FACTOR_VALUES");
            if (timeFactors != null) {
               String binaryTime = timeFactors.optString(CAPTimeAnalyzer.TIME_CONSTANTS.CHOSEN_HOURS.toString());
               return binaryTime.charAt(this.getBitPosition()) == '1';
            }
         }
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Exception", (Throwable)var4);
      }

      return false;
   }

   @Override
   public Integer getFactorTagId() {
      return this.factorTagId;
   }

   public String getTimeZoneInfo() {
      try {
         TimeZone zone = this.getTimeZone();
         long hours = TimeUnit.MILLISECONDS.toHours(zone.getRawOffset());
         long minutes = TimeUnit.MILLISECONDS.toMinutes(zone.getRawOffset()) - TimeUnit.HOURS.toMinutes(hours);
         minutes = Math.abs(minutes);
         String timeZoneValue = "";
         String tzName = zone.getDisplayName(zone.inDaylightTime(new Date()), 1);
         if (hours > 0L) {
            timeZoneValue = String.format("(GMT +%d:%02d) %s", hours, minutes, tzName + "(" + zone.getID() + ")");
         } else if (hours < 0L) {
            timeZoneValue = String.format("(GMT %d:%02d) %s", hours, minutes, tzName + "(" + zone.getID() + ")");
         } else {
            timeZoneValue = String.format("(GMT 00:00) %s", zone.getID() + "(" + zone.getID() + ")");
         }

         return timeZoneValue;
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
         return "";
      }
   }

   @Override
   public void setUsageStatisticsData(Properties usageProp) {
      usageProp.put("BUSINESS_HRS_ENABLED", true);
   }

   static enum TIME_CONSTANTS {
      CHOSEN_HOURS,
      IS_TRUSTED,
      TIME_ZONE_VALUE;
   }
}
