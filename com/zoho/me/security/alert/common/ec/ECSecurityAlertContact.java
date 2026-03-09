package com.zoho.me.security.alert.common.ec;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.me.security.alert.bean.ECSecurityAlertDataHandler;
import com.zoho.me.security.alert.bean.EmailVerificationSch;
import com.zoho.me.security.alert.common.CollectBuildNumber;
import com.zoho.me.security.alert.common.Config;
import com.zoho.me.security.alert.common.Connector;
import com.zoho.me.security.alert.common.Constants;
import com.zoho.me.security.alert.common.CreateContactSchedule;
import com.zoho.me.security.alert.common.CreateNotificationSchedule;
import com.zoho.me.security.alert.common.CreateSchedule;
import com.zoho.me.security.alert.common.ProductSpecificFormData;
import com.zoho.me.security.alert.common.Util;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ECSecurityAlertContact {
   private static Logger logger = Logger.getLogger(ECSecurityAlertContact.class.getName());
   private Properties secProp = null;

   public ECSecurityAlertContact() {
      this.secProp = Config.getInstance().getConfig();
   }

   public void init(boolean enableNotificationSchedule) {
      try {
         if (Config.getInstance().createSchedules() && (this.secProp == null || this.secProp.getProperty("installation_id", null) == null)) {
            Persistence pers = (Persistence)BeanUtil.lookup("Persistence");
            Criteria cri = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), "SecurityAlertContactCollection", 0);
            DataObject dojb = pers.get("Schedule", cri);
            if (dojb == null || dojb.size("Schedule") <= 0) {
               logger.info("Going to create security alert contact schedule");
               String schClass = "com.zoho.me.security.alert.common.ec.ECContactSchedule";
               CreateContactSchedule.addScheduler(Integer.parseInt(this.secProp.getProperty("init_time", "24")), schClass);
               int days = Integer.parseInt(this.secProp.getProperty("data_collection_interval_days", "90"));
               long var7 = Util.increment_Decrement_Days(Util.currentDate(), days);
            }

            if (enableNotificationSchedule && this.secProp.getProperty("notification_handler", null) != null) {
               Criteria notCri = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), "Security Notification Scheduler", 0);
               DataObject nObj = pers.get("Schedule", notCri);
               if (dojb == null || dojb.size("Schedule") <= 0) {
                  logger.info("Going to create Security Notification Scheduler");
                  CreateNotificationSchedule.addScheduler();
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public JSONObject uploadContactInfo(AlertCommonECData acd) {
      Config config = Config.getInstance();
      JSONObject reqJson = acd.getInsertReq();
      CollectBuildNumber cbn = new CollectBuildNumber();
      if (cbn.doVersionUpdate(config.getLastUpdatedVersion())) {
         reqJson.put("version", cbn.getProductVersion());
      }

      if (cbn.getBuildNumber() != null && cbn.doBuildUpdate(config.getLastUpdateBuild())) {
         reqJson.put("build", cbn.getBuildNumber());
      }

      ProductSpecificFormData psf = acd.getProductSpecificFormData();
      JSONObject formObj = psf != null ? psf.getAllRecords() : null;
      if (formObj == null) {
         formObj = new JSONObject();
      }

      formObj.put("contact", reqJson);
      boolean isAdd = true;
      JSONObject dataObj = new JSONObject();
      dataObj.put("forms", formObj);
      if (this.secProp.getProperty("installation_id", null) != null) {
         acd.setInstalltionID(this.secProp.getProperty("installation_id"));
         dataObj.put("installationid", this.secProp.getProperty("installation_id"));
         isAdd = false;
      }

      JSONObject resp = this.addOrUpdateInstallationData(dataObj, isAdd, acd, config);
      if (resp.getString("msg").equals("success") && (isAdd || Util.isEmailVerificationRequired(resp.getJSONObject("digest")))) {
         int schHr = 24;
         if (Constants.isTestENV()) {
            schHr = Integer.parseInt(config.getConfigProp().getProperty("init_time", "24"));
         }

         this.secProp.setProperty("email_verification", "pending");
         CreateSchedule cs = new CreateSchedule();
         Long nextSchedule = new Long(System.currentTimeMillis() + 3600000 * schHr);
         if (Config.getInstance().createSchedules()) {
            cs.createDailySchedule(
               "Security Subscribe Email Verification", "com.zoho.me.security.alert.common.ec.EmailVerficationSchedule", "Hours", schHr, nextSchedule, false
            );
            cs.scheduleTask("Security Subscribe Email Verification", nextSchedule);
         } else {
            EmailVerificationSch evsh = Config.getInstance().getEmailVerfierStatusClass();
            if (isAdd) {
               evsh.createEmailVerificationSchedule(nextSchedule);
            } else {
               evsh.rescheduleEmailVerificationSchedule(nextSchedule);
            }
         }
      }

      config.storeProperties(this.secProp);
      return resp;
   }

   private JSONObject addOrUpdateInstallationData(JSONObject reqJson, boolean isAdd, AlertCommonECData acd, Config config) {
      String resp = null;

      try {
         Connector connect = new Connector();
         if (Config.getInstance().getDC() != null) {
            reqJson.getJSONObject("forms").getJSONObject("contact").put("DC", Config.getInstance().getDC());
         }

         resp = connect.secureConnect(Constants.getAppUrl() + "/v2/ecsecalt", null, "POST", reqJson, Util.getECProxy());
         JSONObject resJson = new JSONObject(resp);
         this.secProp.setProperty("update_required", Boolean.toString(!resJson.getString("msg").equals("success")));
         if (resJson.getString("msg").equals("success") || !resJson.isNull("installationid") && isAdd) {
            String time = Long.toString(System.currentTimeMillis());
            if (isAdd) {
               this.secProp.setProperty("installation_id", resJson.getString("installationid"));
               config.setAddedTime(time);
               this.secProp.setProperty("added_time", time);
               this.secProp.setProperty("next_contact_update", String.valueOf(Util.increment_Decrement_Days(Util.currettDate("yyyy-MM-dd HH:mm:ss"), 90L)));
            } else if (resJson.has("Status") && !resJson.getString("Status").equals("Patch")) {
               this.secProp.setProperty("email_verification", resJson.getString("Status"));
            }

            this.secProp.setProperty("modified_time", time);
            config.setModifiedTime(time);
            JSONObject contact = reqJson.getJSONObject("forms").getJSONObject("contact");
            contact.put("digest", resJson.getJSONObject("digest"));
            String enData = CryptoUtil.encrypt(contact.toString(), 2);
            this.secProp.setProperty("contact_info", enData);
            if (resJson.has("DC") && !resJson.getString("DC").trim().equals("")) {
               this.secProp.setProperty("DC", resJson.getString("DC"));
            }
         }

         return resJson;
      } catch (ConnectException var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
         return Constants.getErrorMessage(var11.toString(), 1000);
      } catch (SocketException var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
         return Constants.getErrorMessage(var12.toString(), 1003);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
         return Constants.getErrorMessage(var13.toString(), 1002);
      }
   }

   protected Properties getConfig() {
      return this.secProp;
   }

   public void updateBuilInfo(String build, String version) throws IOException {
      Connector connect = new Connector();
      StringBuilder body = new StringBuilder();
      body.append(Constants.getAppUrl());
      body.append("/v1/buildinfoupdate?ins=");
      body.append(Config.getInstance().getInstallationID());
      body.append("&country=");
      body.append(Config.getInstance().getCountry());
      if (build != null) {
         body.append("&build=").append(build);
      }

      if (version != null) {
         body.append("&version=").append(version);
      }

      if (Config.getInstance().getDC() != null) {
         body.append("&dc=").append(Config.getInstance().getDC());
      }

      String resp = connect.secureConnect(body.toString(), null, "POST", null, Util.getECProxy()).trim();
      JSONObject respJson = new JSONObject(resp);
      if (respJson.getString("msg").equalsIgnoreCase("ok")) {
         if (version != null) {
            this.secProp.setProperty("prd_version", version);
         }

         if (build != null) {
            this.secProp.setProperty("prd_build", build);
         }

         Config.getInstance().storeProperties(this.secProp);
      } else {
         logger.info("Error while buildinfo update " + resp);
      }
   }

   public JSONObject unSubscribe(String email, String type) {
      try {
         Connector connect = new Connector();
         ECSecurityAlertDataHandler sadh = null;

         try {
            sadh = (ECSecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var9) {
            var9.printStackTrace();
         }

         AlertCommonECData acd = sadh.getCommanData();
         StringBuilder body = new StringBuilder();
         body.append("installationid=");
         body.append(Config.getInstance().getInstallationID());
         body.append("&status=Opt-out&digest=");
         body.append(Config.getInstance().getDigest(email));
         body.append("&prds=");
         body.append(acd.getProduct());
         body.append("&type=").append(type);
         if (Config.getInstance().getDC() != null) {
            body.append("&loc=").append(Config.getInstance().getDC());
         }

         String resp = connect.secureConnect(Constants.getAppUrl() + "/v2/emailstatus", null, "POST", body.toString(), Util.getECProxy());
         JSONObject rJson = new JSONObject(resp);
         if (rJson.getInt("code") == 3000) {
            rJson.put("msg", "success");
            Config.getInstance().removeContact(email);
         } else {
            rJson.put("msg", "error");
            rJson.put("error_code", "1001");
            rJson.put("reason", "Issue in zoho creator");
            logger.info("ERR " + resp);
         }

         return rJson;
      } catch (ConnectException var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
         return Constants.getErrorMessage(var10.toString(), 1000);
      } catch (SocketException var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
         return Constants.getErrorMessage(var11.toString(), 1003);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
         return Constants.getErrorMessage(var12.toString(), 1002);
      }
   }

   public JSONObject uninstall() {
      try {
         Connector connect = new Connector();
         StringBuilder body = new StringBuilder();
         body.append(Constants.getAppUrl());
         body.append("/v1/uninstall?ins=");
         body.append(Config.getInstance().getInstallationID());
         body.append("&country=");
         body.append(Config.getInstance().getCountry());
         if (Config.getInstance().getDC() != null) {
            body.append("&dc=").append(Config.getInstance().getDC());
         }

         String resp = connect.secureConnect(body.toString(), null, "POST", null, Util.getECProxy()).trim();
         return new JSONObject(resp);
      } catch (ConnectException var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
         return Constants.getErrorMessage(var5.toString(), 1000);
      } catch (SocketException var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         return Constants.getErrorMessage(var6.toString(), 1003);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         return Constants.getErrorMessage(var7.toString(), 1002);
      }
   }
}
