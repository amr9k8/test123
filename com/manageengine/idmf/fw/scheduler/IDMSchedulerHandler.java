package com.manageengine.idmf.fw.scheduler;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMSchedulerHandler {
   private static Logger logger = Logger.getLogger(IDMSchedulerHandler.class.getName());
   public static final String CLASS_NAME = "CLASS_NAME";
   public static final String TRIGGER_TIME = "TRIGGER_TIME";
   public static final String HOURS = "HOURS";
   public static final String MINUTES = "MINUTES";
   public static final String SECONDS = "SECONDS";
   public static final String DAILY = "DAILY";
   public static final String WEEKLY = "WEEKLY";
   public static final String MONTHLY = "MONTHLY";
   private static final IDMSchedulerInterface SCHEDULER_ADAPTER;

   public static JSONObject getSchedulerConfigDetails(Long scheduleID) {
      JSONObject scheduleConfig = null;

      try {
         Row schedulerConfigRow = (Row)DBUtil.getRowFromTable("IDMFSchedulerConfig", "SCHEDULER_CONFIG_ID", scheduleID);
         if (schedulerConfigRow != null) {
            scheduleConfig = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(schedulerConfigRow);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return scheduleConfig;
   }

   public static Row addSchedulerConfigEntry(JSONObject schedulerConfig) throws DataAccessException {
      Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
      DataObject schedulerConfigDO = persistence.constructDataObject();
      Row schedulerConfigRow = JSONUtil.convertJSONToRow("IDMFSchedulerConfig", schedulerConfig);
      schedulerConfigDO.addRow(schedulerConfigRow);
      persistence.add(schedulerConfigDO);
      return schedulerConfigRow;
   }

   public static void createOneTimeScheduler(JSONObject oneTimeTaskParams) {
      SCHEDULER_ADAPTER.createOneTimeScheduler(oneTimeTaskParams);
   }

   public static void createCalendarScheduler(JSONObject schedulerValues) {
      SCHEDULER_ADAPTER.createCalendarScheduler(schedulerValues);
   }

   public static void updateScheduler(Long scheduleConfigID, JSONObject schedulerValues) {
      SCHEDULER_ADAPTER.updateScheduler(scheduleConfigID, schedulerValues);
   }

   public static boolean deleteScheduler(Long scheduleConfigID) {
      return SCHEDULER_ADAPTER.deleteScheduler(scheduleConfigID);
   }

   public static boolean enableDisableScheduler(Long scheduleConfigID, boolean status) {
      return SCHEDULER_ADAPTER.enableDisableScheduler(scheduleConfigID, status);
   }

   public static JSONObject getSchedulerConfiguration(Long scheduleID) {
      JSONObject scheduleConfig = null;

      try {
         scheduleConfig = SCHEDULER_ADAPTER.getSchedulerConfiguration(scheduleID);
         if (scheduleConfig.has("DAYS_OF_WEEK")) {
            int[] days = (int[])scheduleConfig.get("DAYS_OF_WEEK");
            if (days.length == 1) {
               scheduleConfig.put("DAY_OF_WEEK", days[0]);
            }
         }

         if (scheduleConfig.has("DATES_OF_MONTH")) {
            int[] dates = (int[])scheduleConfig.get("DATES_OF_MONTH");
            if (dates.length == 1) {
               scheduleConfig.put("DATE_OF_MONTH", dates[0]);
            }
         }

         if (scheduleConfig.has("MONTHS_OF_YEAR")) {
            int[] months = (int[])scheduleConfig.get("MONTHS_OF_YEAR");
            if (months.length == 1) {
               scheduleConfig.put("MONTH_OF_YEAR", months[0]);
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return scheduleConfig;
   }

   static {
      IDMSchedulerInterface schedulerAdapter = null;

      try {
         schedulerAdapter = IDMAPIFactory.getSchedulerImpl();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while static initialisation of SCHEDULE_ADAPTER :: ", (Throwable)var5);
      } finally {
         SCHEDULER_ADAPTER = schedulerAdapter;
      }
   }

   public static enum SCHEDULER_TYPE {
      ONE_TIME(1L, "idmf.common.schedule.interval.one_time.title"),
      DAILY(2L, "idmf.common.schedule.interval.daily.title"),
      WEEKLY(3L, "idmf.common.schedule.interval.weekly.title"),
      MONTHLY(4L, "idmf.common.schedule.interval.monthly.title"),
      YEARLY(5L, "idmf.common.schedule.interval.yearly.title"),
      CUSTOM(6L, "idmf.common.schedule.interval.custom.title");

      private Long schedulerTypeId = null;
      private String i18nKey = null;
      private static final Map<Long, IDMSchedulerHandler.SCHEDULER_TYPE> LOOKUP = new HashMap<>();

      private SCHEDULER_TYPE(Long schedulerTypeId, String i18nKey) {
         this.schedulerTypeId = schedulerTypeId;
         this.i18nKey = i18nKey;
      }

      public Long getSchedulerTypeId() {
         return this.schedulerTypeId;
      }

      public String getI18nKey() {
         return this.i18nKey;
      }

      public String getI18nValue() throws Exception {
         return I18N.getInstance().getBundle().getString(this.i18nKey);
      }

      public static IDMSchedulerHandler.SCHEDULER_TYPE getSchedulerType(Long schedulerTypeId) {
         return LOOKUP.get(schedulerTypeId);
      }

      static {
         for (IDMSchedulerHandler.SCHEDULER_TYPE scheduler_type : values()) {
            LOOKUP.put(scheduler_type.getSchedulerTypeId(), scheduler_type);
         }
      }
   }
}
