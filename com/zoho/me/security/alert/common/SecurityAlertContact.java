package com.zoho.me.security.alert.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.Properties;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SecurityAlertContact {
   private static Logger logger = Logger.getLogger(SecurityAlertContact.class.getName());
   private Properties secProp = null;

   public SecurityAlertContact() {
      this.secProp = Config.getInstance().getConfig();
   }

   public void init(boolean enableNotificationSchedule) {
      try {
         if (this.secProp == null || this.secProp.getProperty("installation_id", null) == null) {
            Persistence pers = (Persistence)BeanUtil.lookup("Persistence");
            Criteria cri = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), "SecurityAlertContactCollection", 0);
            DataObject dojb = pers.get("Schedule", cri);
            if (dojb == null || dojb.size("Schedule") <= 0) {
               logger.info("Going to create security alert contact schedule");
               String schClass = "com.zoho.me.security.alert.common.ContactSchedule";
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

   public JSONObject uploadContactInfo(AlertCommonData acd) {
      JSONObject reqJson = acd.getInsertReq();
      CollectBuildNumber cbn = new CollectBuildNumber();
      Config config = Config.getInstance();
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
      if (resp.getString("msg").equals("success")) {
         boolean verifiEmail = Util.isEmailVerificationRequired(isAdd, config.getPrimaryContact(), acd.getPrimaryContact(), resp.getJSONObject("digest"));
         if (verifiEmail) {
            this.secProp.setProperty("email_verification", "pending");
            CreateSchedule cs = new CreateSchedule();
            Long nextSchedule = new Long(System.currentTimeMillis() + 86400000L);
            cs.createDailySchedule(
               "Security Subscribe Email Verification", "com.zoho.me.security.alert.common.EmailVerficationSchedule", "Hours", 24, nextSchedule, false
            );
            cs.scheduleTask("Security Subscribe Email Verification", nextSchedule);
         }

         config.storeProperties(this.secProp);
      }

      return resp;
   }

   private JSONObject addOrUpdateInstallationData(JSONObject reqJson, boolean isAdd, AlertCommonData acd, Config config) {
      String resp = null;

      try {
         if (Config.getInstance().getDC() != null) {
            reqJson.getJSONObject("forms").getJSONObject("contact").put("DC", Config.getInstance().getDC());
         }

         Connector connect = new Connector();
         resp = connect.secureConnect(Constants.getAppUrl() + "/v2/secalt", null, "POST", reqJson, Util.getProxy());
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
      } catch (Exception var11) {
         var11.printStackTrace();
         return null;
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
      body.append(URLEncoder.encode(Config.getInstance().getCountry(), "UTF-8"));
      if (build != null) {
         body.append("&build=").append(build);
      }

      if (version != null) {
         body.append("&version=").append(version);
      }

      if (Config.getInstance().getDC() != null) {
         body.append("&dc=").append(Config.getInstance().getDC());
      }

      String resp = connect.secureConnect(body.toString(), null, "POST", null, Util.getProxy()).trim();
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

   public String unSubscribe(String email, String type) {
      try {
         Connector connect = new Connector();
         SecurityAlertDataHandler sadh = null;

         try {
            sadh = (SecurityAlertDataHandler)Class.forName(Config.getInstance().getDataHandler()).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var9) {
            var9.printStackTrace();
         }

         AlertCommonData acd = sadh.getCommanData();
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

         String resp = connect.secureConnect(Constants.getAppUrl() + "/v2/emailstatus", null, "POST", body.toString(), Util.getProxy());
         JSONObject rJson = new JSONObject(resp);
         if (rJson.getInt("code") == 3000) {
            Config.getInstance().removeSecondaryContact(email);
         } else {
            logger.info("ERR " + resp);
         }

         return resp;
      } catch (Exception var10) {
         var10.printStackTrace();
         return null;
      }
   }

   public String changePrimaryEmail(String newPrimary) throws Exception {
      Connector connect = new Connector();
      Config conf = Config.getInstance();
      String currentPrimary = conf.getPrimaryContact();
      StringBuilder body = new StringBuilder();
      body.append("installationid=");
      body.append(conf.getInstallationID());
      body.append("&primary=").append(newPrimary);
      body.append("&secondary=").append(currentPrimary);
      body.append("&country=").append(conf.getCountry());
      if (conf.getDC() != null) {
         body.append("&dc=").append(conf.getDC());
      }

      String resp = connect.secureConnect(Constants.getAppUrl() + "/v2/primaryupdate", null, "POST", body.toString(), Util.getProxy());
      JSONObject rJson = new JSONObject(resp);
      if (rJson.getInt("code") == 3000) {
         conf.updatePrimary(newPrimary, currentPrimary);
         return "success";
      } else {
         logger.info("ERR " + resp);
         return "error";
      }
   }
}
