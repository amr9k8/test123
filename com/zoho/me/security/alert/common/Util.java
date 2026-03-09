package com.zoho.me.security.alert.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.taskengine.internal.SchedulerBean;
import com.zoho.me.security.alert.bean.ECSecurityAlertDataHandler;
import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class Util {
   protected static String longdateToString(long ld) {
      String dateFormat = null;

      try {
         SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
         Date theCreatedDate = new Date(ld);
         dateFormat = formatter.format(theCreatedDate);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return dateFormat;
   }

   public static long increment_Decrement_Days(String dateString, long no_of_days) {
      SimpleDateFormat f1 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      Date dte = null;

      try {
         dte = f1.parse(dateString);
      } catch (Exception var7) {
         var7.printStackTrace();
         return 0L;
      }

      long timeInMills = dte.getTime();
      return timeInMills + 86400000L * no_of_days;
   }

   protected static Date date_Increment_Decrement_Milliseconds(long milliSecond) {
      SimpleDateFormat f1 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      Date dte = null;

      try {
         dte = f1.parse(currentDate());
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }

      long timeInMills = dte.getTime();
      timeInMills += milliSecond;
      return new Date(timeInMills);
   }

   protected static String increment_Decrement_Milliseconds(long milliSecond) {
      SimpleDateFormat f1 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      return f1.format(date_Increment_Decrement_Milliseconds(milliSecond));
   }

   public static String currettDate(String format) {
      String dateFormat = null;

      try {
         SimpleDateFormat formatter = new SimpleDateFormat(format);
         Date theCreatedDate = new Date(System.currentTimeMillis());
         dateFormat = formatter.format(theCreatedDate);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return dateFormat;
   }

   public static String currentDate() {
      return currettDate("yyyy-MM-dd HH:mm:ss");
   }

   protected static void putScheduleInRetry(Long taskId, int hours) {
      try {
         UpdateQuery uq = new UpdateQueryImpl("Task_Input");
         Criteria cri = new Criteria(new Column("Task_Input", 5), taskId, 0);
         uq.setCriteria(cri);
         uq.setUpdateColumn("SCHEDULE_TIME", increment_Decrement_Milliseconds(hours * 3600000));
         SchedulerBean sb = new SchedulerBean();
         sb.updateNextScheduleTime(uq);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static boolean allowECContactUpdate(HttpServletRequest request) {
      ECSecurityAlertDataHandler sadh = null;

      try {
         sadh = (ECSecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         return sadh.allowUserToUpdate(request);
      } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static boolean allowContactUpdate(HttpServletRequest request) {
      SecurityAlertDataHandler sadh = null;

      try {
         sadh = (SecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         return sadh.allowUserToUpdate(request);
      } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var3) {
         var3.printStackTrace();
         return false;
      }
   }

   protected static boolean isValidInput(String input) {
      return input != null && !input.trim().equals("");
   }

   public static boolean isEmailVerificationRequired(boolean isAdd, String oldEmail, String newEmail, JSONObject digest) {
      return Config.getInstance().isEmailVerificationRequired(digest) || isAdd || !oldEmail.equalsIgnoreCase(newEmail);
   }

   public static boolean isEmailVerificationRequired(JSONObject digest) {
      return Config.getInstance().isEmailVerificationRequired(digest);
   }

   public static Properties getProxy() {
      SecurityAlertDataHandler sadh = null;

      try {
         sadh = (SecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         return sadh.getProxy();
      } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var2) {
         var2.printStackTrace();
         return null;
      }
   }

   public static Properties getECProxy() {
      ECSecurityAlertDataHandler sadh = null;

      try {
         sadh = (ECSecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         return sadh.getProxy();
      } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var2) {
         var2.printStackTrace();
         return null;
      }
   }
}
