package com.zoho.me.security.alert.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.Persistence;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.me.security.alert.bean.EmailVerificationSch;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class Config {
   private static Logger logger = Logger.getLogger(Config.class.getName());
   private String installationID = null;
   private String dataHandler = null;
   private boolean updateRequired = false;
   private Properties secProp = null;
   private static Config config = null;
   private JSONObject contact = null;

   public static Config getInstance() {
      if (config == null) {
         config = new Config();
      }

      return config;
   }

   private Config() {
      this.loadPropertiesFile();
   }

   public void storeProperties(Properties prop) {
      FileOutputStream fos = null;

      try {
         fos = new FileOutputStream(new File("../conf/secalt.properties"));
         prop.store(fos, "");
         this.setUp(prop);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         try {
            if (fos != null) {
               fos.close();
            }
         } catch (Exception var11) {
            logger.log(Level.INFO, "Exception while storeProperties: " + var11.toString());
         }
      }
   }

   public void reinit() {
      if (Constants.isTestENV()) {
         Properties reinitProp = new Properties();

         for (String key : Constants.DEFAULTKEYS) {
            if (this.secProp.getProperty(key, null) != null) {
               reinitProp.setProperty(key, this.secProp.getProperty(key));
            }
         }

         Long schID = null;
         Long emailNotSch = null;

         try {
            schID = PersistenceUtil.getIDByNameForSchedule("SecurityAlertContactCollection");
            if (schID != null) {
               Long taskID = PersistenceUtil.getIDByNameForTask("SecurityAlertContactCollection");
               logger.log(Level.INFO, "Removing SecurityAlertContactCollection ----- >{0} task ID {1}", new Object[]{schID, taskID});
               PersistenceUtil.removeSchedule(schID);
               if (taskID != null && taskID > 0L) {
                  Persistence per = (Persistence)BeanUtil.lookup("Persistence");
                  Criteria cri = new Criteria(new Column("TaskEngine_Task", "TASK_ID"), taskID, 0);
                  per.delete(cri);
               }
            }

            emailNotSch = PersistenceUtil.getIDByNameForSchedule("Security Subscribe Email Verification");
            if (emailNotSch != null) {
               Long taskID = PersistenceUtil.getIDByNameForTask("Security Subscribe Email Verification");
               logger.log(Level.INFO, "Removing Security Subscribe Email Verification ----- >{0} task ID {1}", new Object[]{emailNotSch, taskID});
               PersistenceUtil.removeSchedule(emailNotSch);
               if (taskID != null) {
                  Persistence per = (Persistence)BeanUtil.lookup("Persistence");
                  Criteria cri = new Criteria(new Column("TaskEngine_Task", "TASK_ID"), taskID, 0);
                  per.delete(cri);
               }
            }
         } catch (Exception var7) {
            logger.log(Level.INFO, "SecurityAlertContactCollection {0} Security Subscribe Email Verification {}", new Object[]{schID, emailNotSch});
         }

         this.storeProperties(reinitProp);
         config = null;
         config = getInstance();
      }
   }

   private void setUp(Properties secProp) {
      this.installationID = secProp.getProperty("installation_id", null);
      this.dataHandler = secProp.getProperty("data_handler", null);
      this.updateRequired = Boolean.valueOf(secProp.getProperty("update_required"));
      if (secProp.getProperty("contact_info", null) != null) {
         try {
            this.contact = this.lowerCase();
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }

   private JSONObject lowerCase() throws JSONException, Exception {
      JSONObject data = new JSONObject(CryptoUtil.decrypt(this.secProp.getProperty("contact_info"), 2));
      if (data != null) {
         if (data.has("contacts")) {
            data.put("contacts", data.getString("contacts").toLowerCase());
         }

         if (data.has("Primary_contact_email")) {
            data.put("Primary_contact_email", data.getString("Primary_contact_email").toLowerCase());
         }

         if (data.has("Secondary_contact_emails")) {
            data.put("Secondary_contact_emails", data.getString("Secondary_contact_emails").toLowerCase());
         }

         if (data.has("Ccs")) {
            data.put("Ccs", data.getString("Ccs").toLowerCase());
         }

         if (data.has("digest")) {
            JSONObject digestJson = data.getJSONObject("digest");
            JSONObject newDigest = new JSONObject();
            Iterator<String> keys = digestJson.keys();

            while (keys.hasNext()) {
               String key = keys.next();
               JSONObject meta = digestJson.getJSONObject(key);
               newDigest.put(key.toLowerCase(), meta);
            }

            if (digestJson.length() == newDigest.length()) {
               data.put("digest", newDigest);
            }
         }
      }

      return data;
   }

   private void loadPropertiesFile() {
      FileInputStream fis = null;

      try {
         File f = new File("../conf/secalt.properties");
         if (f.exists()) {
            fis = new FileInputStream(f);
            this.secProp = new Properties();
            this.secProp.load(fis);
            this.setUp(this.secProp);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
         logger.log(Level.INFO, "Exception while loadPropertiesFile : " + var11.toString() + " , ./conf/secalt.properties");
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var10) {
            logger.log(Level.INFO, "Exception while loadPropertiesFile finally : " + var10.toString());
         }
      }
   }

   public void setModifiedTime(String modifiedTime) {
      this.secProp.setProperty("modified_time", modifiedTime);
   }

   public void setAddedTime(String modifiedTime) {
      this.secProp.setProperty("added_time", modifiedTime);
   }

   public String getInstallationID() {
      return this.installationID;
   }

   public String getDataHandler() {
      return this.dataHandler;
   }

   public boolean isUpdateRequired() {
      return this.updateRequired;
   }

   public Properties getConfig() {
      return this.secProp;
   }

   public String getPrimaryContact() {
      return this.contact != null && this.contact.has("Primary_contact_email") ? this.contact.getString("Primary_contact_email").trim() : "";
   }

   public String getSecondaryContact() {
      return this.contact != null && this.contact.has("Secondary_contact_emails") ? this.contact.getString("Secondary_contact_emails").trim() : "";
   }

   public String getTelephone() {
      return this.contact != null && this.contact.has("Telephone_number") ? this.contact.getString("Telephone_number").trim() : "";
   }

   public String getDomainIp() {
      return this.contact != null && this.contact.has("domainip") ? this.contact.getString("domainip").trim() : "";
   }

   public String isAutoPatchYes() {
      if (this.contact != null && !this.contact.has("auto_upgrade")) {
         return "";
      } else {
         return this.contact != null && this.contact.getString("auto_upgrade").equalsIgnoreCase("Yes") ? "checked" : "";
      }
   }

   public String isAutoPatchNo() {
      return !this.isAutoPatchYes().equals("checked") ? "checked" : "";
   }

   public String isPublicHostingYes() {
      if (this.contact != null && this.contact.has("public_cloud")) {
         return this.contact.getString("public_cloud").equalsIgnoreCase("Yes") ? "checked" : "";
      } else {
         return "";
      }
   }

   public String isPublicHostingNo() {
      if (this.contact != null && this.contact.has("public_cloud")) {
         return this.contact.getString("public_cloud").equalsIgnoreCase("No") ? "checked" : "";
      } else {
         return "";
      }
   }

   public boolean isEmailVerificationRequired(JSONObject digest) {
      Iterator<String> keys = digest.keys();

      while (keys.hasNext()) {
         JSONObject meta = digest.getJSONObject(keys.next());
         if (meta.getString("Status").trim().equals("") || meta.getString("Status").equals("Pending")) {
            return true;
         }
      }

      return false;
   }

   public boolean isEmailVerificationRequired() {
      JSONObject digest = this.contact.getJSONObject("digest");
      return this.isEmailVerificationRequired(digest);
   }

   public String getCountry() {
      return this.contact != null && this.contact.has("Country") ? this.contact.getString("Country") : null;
   }

   public String getState() {
      return this.contact != null && this.contact.has("State") ? this.contact.getString("State") : null;
   }

   public JSONObject getAllDigests() {
      return this.contact.getJSONObject("digest");
   }

   public String getDigest(String email) {
      return this.contact.getJSONObject("digest").getJSONObject(email.toLowerCase()).getString("Digest");
   }

   public String getDoubleOptInExpiry(String email) {
      email = email.toLowerCase();
      if (this.contact.has("digest")) {
         JSONObject digest = this.contact.getJSONObject("digest");
         if (digest.has(email) && digest.getJSONObject(email).has("Expiry")) {
            return digest.getJSONObject(email).getString("Expiry");
         }
      }

      return null;
   }

   public Properties getConfigProp() {
      return this.secProp;
   }

   public long addedTime() {
      return Long.parseLong(this.secProp.getProperty("added_time"));
   }

   public long modifiedTime() {
      return Long.parseLong(this.secProp.getProperty("modified_time"));
   }

   public long getMaxInterval() {
      return Long.parseLong(this.secProp.getProperty("email_verification_max_period", "7"));
   }

   public String getEmailVerificationStatus(String email) {
      try {
         return this.contact.getJSONObject("digest").getJSONObject(email.toLowerCase()).getString("Status");
      } catch (Exception var3) {
         var3.printStackTrace();
         return "Invalid Input";
      }
   }

   public String getLastUpdatedVersion() {
      return this.secProp.getProperty("prd_version", "");
   }

   public String getLastUpdateBuild() {
      return this.secProp.getProperty("prd_build", "");
   }

   public void updateNextContactCollectionTime(long mills) {
      this.secProp.setProperty("next_contact_update", Long.toString(mills));
      this.storeProperties(this.secProp);
   }

   public String getCcs() {
      return this.contact != null && this.contact.has("Ccs") ? this.contact.getString("Ccs") : "";
   }

   public String getContacts() {
      return this.contact != null && this.contact.has("contacts") ? this.contact.getString("contacts") : "";
   }

   public String getOrgName() {
      return this.contact != null && this.contact.has("Organization_name") ? this.contact.getString("Organization_name") : "";
   }

   public void removeSecondaryContact(String email) throws Exception {
      email = email.toLowerCase();
      this.contact.getJSONObject("digest").remove(email);
      String[] ccs = this.getCcs().split(",");
      String updatedCc = "";

      for (int i = 0; i < ccs.length; i++) {
         if (i > 0) {
            updatedCc = updatedCc + ",";
         }

         if (!ccs[i].equalsIgnoreCase(email)) {
            updatedCc = updatedCc + ccs[i];
         }
      }

      this.contact.put("Ccs", updatedCc);
      this.secProp.setProperty("contact_info", CryptoUtil.encrypt(this.contact.toString(), 2));
      this.storeProperties(this.secProp);
   }

   public void updatePrimary(String newPrimary, String oldPrimary) throws Exception {
      newPrimary = newPrimary.toLowerCase();
      oldPrimary = oldPrimary.toLowerCase();
      this.contact.put("Primary_contact_email", newPrimary);
      String[] ccs = this.getCcs().split(",");
      String updatedCc = "";

      for (int i = 0; i < ccs.length; i++) {
         if (i > 0) {
            updatedCc = updatedCc + ",";
         }

         if (ccs[i].equalsIgnoreCase(newPrimary)) {
            updatedCc = updatedCc + oldPrimary;
         } else {
            updatedCc = updatedCc + ccs[i];
         }
      }

      this.contact.put("Ccs", updatedCc);
      this.secProp.setProperty("contact_info", CryptoUtil.encrypt(this.contact.toString(), 2));
      this.storeProperties(this.secProp);
   }

   public void updateStatusJson(JSONObject statusJson) throws Exception {
      if (statusJson != null && statusJson.length() > 0) {
         this.contact.put("digest", statusJson);
         this.secProp.setProperty("contact_info", CryptoUtil.encrypt(this.contact.toString(), 2));
         this.secProp.setProperty("last_everified_time", Long.toString(System.currentTimeMillis()));
         this.storeProperties(this.secProp);
      }
   }

   public boolean isDevMode() {
      return Boolean.parseBoolean(this.secProp.getProperty("development.mode", "false"));
   }

   public void removeContact(String email) throws Exception {
      email = email.toLowerCase();
      this.contact.getJSONObject("digest").remove(email);
      String[] contacts = this.getContacts().split(",");
      String updatedContacts = "";

      for (int i = 0; i < contacts.length; i++) {
         if (!contacts[i].equalsIgnoreCase(email)) {
            if (!updatedContacts.equals("")) {
               updatedContacts = updatedContacts + ",";
            }

            updatedContacts = updatedContacts + contacts[i];
         }
      }

      this.contact.put("contacts", updatedContacts);
      this.secProp.setProperty("contact_info", CryptoUtil.encrypt(this.contact.toString(), 2));
      this.storeProperties(this.secProp);
   }

   public long lastLiveVerificationDoneBefore() {
      if (this.secProp != null
         && this.secProp.getProperty("last_everified_time", null) != null
         && !this.secProp.getProperty("last_everified_time").trim().equals("")) {
         long lastContactedTime = Long.parseLong(this.secProp.getProperty("last_everified_time"));
         return (System.currentTimeMillis() - lastContactedTime) / 60000L;
      } else {
         return -1L;
      }
   }

   public boolean allowLiveVerification() {
      if (!this.isEmailVerificationRequired(this.contact.getJSONObject("digest"))) {
         logger.info("Email verification not required ");
         return false;
      } else if (this.secProp != null
         && this.secProp.getProperty("last_everified_time", null) != null
         && !this.secProp.getProperty("last_everified_time").trim().equals("")) {
         long lastContactedTime = Long.parseLong(this.secProp.getProperty("last_everified_time"));
         long currentTime = System.currentTimeMillis();
         long diff = (currentTime - lastContactedTime) / 60000L;
         if (diff >= 60L) {
            return true;
         } else {
            logger.info("Email version done just before " + diff + " minutes hence it is skipped");
            return false;
         }
      } else {
         return true;
      }
   }

   public JSONObject getEmailVerficationStatus() {
      try {
         if (this.allowLiveVerification()) {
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

            String resp = connect.secureConnect(urlBuff.toString(), null, "GET", null, Util.getProxy()).trim();
            JSONObject statusJson = new JSONObject(resp);
            this.updateStatusJson(statusJson);
            return statusJson;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public String getDC() {
      return this.secProp.getProperty("DC", null);
   }

   public boolean createSchedules() {
      return Boolean.parseBoolean(this.secProp.getProperty("create_scheduler", "true"));
   }

   public String getEmailVerificationSchClass() {
      return this.secProp.getProperty("email_verification_sch");
   }

   public EmailVerificationSch getEmailVerfierStatusClass() {
      EmailVerificationSch customEmailVerificationSch = null;

      try {
         customEmailVerificationSch = (EmailVerificationSch)Class.forName(getInstance().getEmailVerificationSchClass()).newInstance();
      } catch (InstantiationException var3) {
         var3.printStackTrace();
      } catch (IllegalAccessException var4) {
         var4.printStackTrace();
      } catch (ClassNotFoundException var5) {
         var5.printStackTrace();
      }

      return customEmailVerificationSch;
   }

   public String getBuildPropName(String defaultName) {
      return (String)this.secProp.getOrDefault("buidnumber_prop_name", defaultName);
   }
}
