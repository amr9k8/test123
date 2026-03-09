package com.zoho.me.security.alert.common.ec;

import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.me.security.alert.common.Config;
import com.zoho.me.security.alert.common.Connector;
import com.zoho.me.security.alert.common.Constants;
import com.zoho.me.security.alert.common.Util;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import org.json.JSONObject;

public class EmailVerficationSchedule implements Task {
   private static final Logger LOGGER = Logger.getLogger(EmailVerficationSchedule.class.getName());

   public void executeTask(TaskContext context) throws TaskExecutionException {
      try {
         LOGGER.info("Schedule started --- > " + context.getScheduleID());
         Config config = Config.getInstance();
         Connector connect = new Connector();
         StringBuilder urlBuff = new StringBuilder();
         urlBuff.append(Constants.getAppUrl());
         urlBuff.append("/v2/statuscheck?ins=");
         urlBuff.append(config.getInstallationID());
         urlBuff.append("&country=");
         urlBuff.append(URLEncoder.encode(config.getCountry(), "UTF-8"));
         if (config.getDC() != null) {
            urlBuff.append("&dc=").append(config.getDC());
         }

         String resp = connect.secureConnect(urlBuff.toString(), null, "GET", null, Util.getECProxy()).trim();
         JSONObject statusJson = new JSONObject(resp);
         config.updateStatusJson(statusJson);
         boolean b = this.removeSchedule(statusJson, config);
         if (b) {
            Scheduler sch = (Scheduler)BeanUtil.lookup("Scheduler");
            sch.unscheduleTask(context.getScheduleID(), context.getTaskID());
            LOGGER.info("Schedule removed --- > " + context.getScheduleID());
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   private boolean removeSchedule(JSONObject statusJson, Config config) {
      Iterator<String> keys = statusJson.keys();

      while (keys.hasNext()) {
         JSONObject meta = statusJson.getJSONObject(keys.next());
         String status = meta.getString("Status").trim();
         if (!status.equals("Opt-in") && !status.equals("Opt-out") && this.dateDiff(config) < config.getMaxInterval()) {
            return false;
         }
      }

      return true;
   }

   private long dateDiff(Config config) {
      return TimeUnit.DAYS.convert(System.currentTimeMillis() - config.modifiedTime(), TimeUnit.MILLISECONDS);
   }

   public void stopTask() throws TaskExecutionException {
      LOGGER.info("NotificationSchedule stopped");
   }
}
