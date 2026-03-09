package com.manageengine.adssp.client.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class DashboardUpdaterServlet {
   private static final Logger LOGGER = Logger.getLogger(DashboardUpdaterServlet.class.getName());
   private static String defBackupDir = new File(System.getProperty("server.home")).getAbsolutePath();
   private static ArrayList<String> dashboardSchedulers = new ArrayList<>(
      Arrays.asList(
         "adssp.xml.schedule.name.adupdate",
         "adssp.xml.schedule.name.dashboard_lockedoutuser",
         "adssp.xml.schedule.name.dashboard_pwdexpireduser",
         "adssp.xml.schedule.name.dashboard_soontoexpireuser"
      )
   );
   private static volatile DashboardUpdaterServlet instance = null;

   public static DashboardUpdaterServlet getInstance() {
      if (instance == null) {
         synchronized (DashboardUpdaterServlet.class) {
            if (instance == null) {
               instance = new DashboardUpdaterServlet();
            }
         }
      }

      return instance;
   }

   private DashboardUpdaterServlet() {
   }

   public void getSchedulersList(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject props = new JSONObject();

      try {
         String scheduleName = request.getParameter("scheduleName");
         if (!StringUtil.isEmpty(scheduleName)) {
            if (!dashboardSchedulers.contains(scheduleName)) {
               props.put("eSTATUS", "adssp.common.error.not_authorized.title");
               throw new Exception("adssp.common.error.not_authorized.title");
            }

            Properties p = SchedulerHandler.getSchedulerProps(scheduleName);
            HashMap map = (HashMap)p.get("SCHEDULED_AT");
            props.put("SCHEDULED_AT", map);
            props.put("inputParams", p.get("inputParams"));
            props.put("SCHEDULE_NAME", scheduleName);
         } else {
            ArrayList scheduleList = SchedulerHandler.getDefaultSchedulerProps();
            props.put("scheduleList", setCustomPropsForSchList(request, scheduleList));
         }

         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
         props.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods(locale));
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in getSchedulersList ::" + var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, props.toString());
   }

   public static ArrayList setCustomPropsForSchList(HttpServletRequest request, ArrayList scheduleList) {
      ArrayList finalScheduleList = new ArrayList();

      try {
         for (int i = 0; i < scheduleList.size(); i++) {
            Properties map = (Properties)scheduleList.get(i);
            HashMap prop = (HashMap)map.get("SCHEDULED_AT");
            String scheduledAt = SchedulerHandler.getScheduledTimeFormat(request, prop);
            String scheduleType = (String)prop.get("SCHEDULE_TYPE");
            String domains = (String)map.get("DOMAIN_NAME");
            String[] domNames = domains.split(",");
            JSONArray domainNames = new JSONArray();

            for (String domainName : domNames) {
               domainNames.put(domainName);
            }

            if (domains.length() > 20) {
               domains = domains.substring(0, 20) + "...";
               map.put("DOMAIN_NAME", domains);
            }

            Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
            String nextRunTime = TimeZoneUtil.getTimeInCustomFormat((Long)map.get("SCHEDULE_TIME"), AuthUtil.getUserCredential().getLoginId(), locale);
            map.put("DOMAIN_NAMES", domainNames);
            map.put("SCHEDULED_AT_CUSTOM", scheduledAt);
            map.put("SCHEDULE_TYPE", scheduleType);
            map.put("SCHEDULE_TIME", nextRunTime);
            map.put("LAST_RUN_STATUS", getLastRunErrorList(request, (ArrayList)map.get("LAST_STATUS")));
            finalScheduleList.add(map);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, ":: Exception in setCustomPropsForSchList ::" + var15.getMessage(), (Throwable)var15);
      }

      return finalScheduleList;
   }

   public static JSONObject getLastRunErrorList(HttpServletRequest request, ArrayList statusList) {
      JSONObject err = new JSONObject();
      String lastStatus = "";
      ArrayList<String> valList = new ArrayList<>();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         boolean errorOccurance = false;

         for (int k = 0; k < statusList.size(); k++) {
            Hashtable hash = (Hashtable)statusList.get(k);
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String val = (String)hash.get(key);
               ArrayList avoidDuplicateList = new ArrayList();
               if (val.indexOf("{") != -1) {
                  JSONObject jo = new JSONObject(val);
                  String[] firstOrderKeyNames = JSONObject.getNames(jo);
                  Hashtable errorListMap = new Hashtable();

                  for (Object firstOrderName : firstOrderKeyNames) {
                     Object firstOrderValue = jo.get(firstOrderName.toString());
                     if (!avoidDuplicateList.contains(firstOrderValue)) {
                        errorListMap.put(firstOrderValue, rb.getString(firstOrderName.toString()));
                        avoidDuplicateList.add(firstOrderValue);
                     } else {
                        String keyName = (String)errorListMap.get(firstOrderValue);
                        errorListMap.put(firstOrderValue, keyName + ", " + rb.getString(firstOrderName.toString()));
                     }
                  }

                  Enumeration enumer = errorListMap.keys();

                  while (enumer.hasMoreElements()) {
                     String nextKey = (String)enumer.nextElement();
                     String keyOccurance = (String)errorListMap.get(nextKey);
                     if (nextKey.equals("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
                        nextKey = "adssp.custom.error.text.domain_admin_credentials_incorrect";
                     }

                     valList.add(
                        MessageFormat.format(
                           rb.getString("adssp.admin.schedulelist.update_ad_failed.message"), rb.getString(keyOccurance), rb.getString(nextKey), key
                        )
                     );
                  }

                  errorOccurance = true;
               } else {
                  if (StringUtil.isEmpty(val)) {
                     val = rb.getString("adssp.admin.schedulelist.column.status_msg_yet_to_run");
                  }

                  if (!"adssp.admin.schedulelist.column.status_msg_success".equalsIgnoreCase(val)) {
                     errorOccurance = true;
                  }

                  if (val.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
                     val = "adssp.custom.error.text.domain_admin_credentials_incorrect";
                  }

                  valList.add(MessageFormat.format(rb.getString("adssp.admin.schedulelist.column.status_msg_fail"), rb.getString(val), key));
               }
            }
         }

         if (valList.isEmpty()) {
            lastStatus = rb.getString("adssp.admin.schedulelist.column.status_msg_yet_to_run");
         } else if (errorOccurance) {
            lastStatus = valList.get(0);
         } else {
            lastStatus = "adssp.admin.schedulelist.column.status_msg_success";
         }

         err.put("ERROR_MSG", lastStatus);
         err.put("ERROR_LIST", valList);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, ":: Exception in getLastRunErrorList ::" + var22.getMessage(), (Throwable)var22);
      }

      return err;
   }

   public void enableDisableScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         String schId = request.getParameter("scheduleId");
         if (!dashboardSchedulers.contains(SchedulerHandler.getSchedulerProp(schId, "SCHEDULE_NAME"))) {
            statusJSON.put("eSTATUS", "adssp.common.error.not_authorized.title");
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         SchedulerHandler.changeAdminStatus(schId);
         statusJSON.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in enableDisableScheduler ::" + var5.getMessage(), (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   public void saveScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();

      try {
         JSONObject map = new JSONObject();
         Long minOfHour = 0L;
         String schType = request.getParameter("SCHEDULE_TYPE");
         String schName = request.getParameter("SCHEDULE_NAME");
         if (!dashboardSchedulers.contains(schName)) {
            json.put("eSTATUS", "adssp.common.error.not_authorized.title");
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         map.put("SCHEDULE_NAME", schName);
         map.put("SCHEDULE_TYPE", schType);
         if ("Hourly".equalsIgnoreCase(schType)) {
            map.put("TIME_OF_DAY", Long.valueOf(request.getParameter("TIME_PERIOD")));
            if ("adssp.xml.schedule.name.adupdate".equalsIgnoreCase(schName)) {
               minOfHour = Long.valueOf(request.getParameter("HOURLY_MINS_OF_HOUR"));
               map.put("P_UNIT_OF_TIME", "Minutes");
               map.put("HOURLY_MINS_OF_HOUR", minOfHour);
            }
         } else {
            map.put("DAY_OF_WEEK", Integer.valueOf(request.getParameter("DAY_OF_WEEK")));
            map.put("DATE_OF_MONTH", Integer.valueOf(request.getParameter("DATE_OF_MONTH")));
            map.put("TIME_OF_DAY", Long.valueOf(request.getParameter("TIME_OF_DAY")));
         }

         String[] inputParamsArray = request.getParameterValues("ipParams");
         Hashtable ht = new Hashtable();
         if (inputParamsArray != null) {
            for (String ip : inputParamsArray) {
               String key = ip.substring(0, ip.indexOf("||"));
               String val = ip.substring(ip.indexOf("||") + 2, ip.length());
               ht.put(key, val);
            }
         }

         map.put("inputParams", ht);
         SchedulerHandler.updateScheduler(map);
         LOGGER.log(
            Level.INFO,
            " The scheduler "
               + schName
               + " is modified by "
               + AuthUtil.getUserCredential().getLoginName()
               + " of domain "
               + AuthUtil.getUserCredential().getDomainName()
         );
         json.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, ":: Exception in saveScheduler ::" + var16.getMessage(), (Throwable)var16);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }
}
