package com.manageengine.ads.fw.onpremise.alarm;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ComponentDownTimeTask implements Task {
   Logger logger = Logger.getLogger("ComponentDownTimeTask");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      String downTimeSubject = "ads.home.layout.tab.consolidated_product_downtime.subject";
      String downTimeBody = "ads.home.layout.tab.consolidated_product_downtime.body";
      String toAddress = null;
      String selfProductName = CommonUtil.getProductName();
      StringBuffer productStatus = new StringBuffer();
      String seperatorText = null;
      JSONObject connectionSettings = JumpToHandler.getProductSettingsWOPC();
      List list = new ArrayList();
      Iterator it = connectionSettings.keys();

      while (it.hasNext()) {
         list.add(Long.parseLong((String)it.next()));
      }

      Collections.sort(list);
      it = list.iterator();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (mailSettings.has("ENABLE_HTML_FORMAT") && mailSettings.getBoolean("ENABLE_HTML_FORMAT")) {
            seperatorText = "<br>";
         } else {
            seperatorText = "\n";
            downTimeBody = downTimeBody + "_plain_text";
         }

         while (it.hasNext()) {
            Long key = (Long)it.next();
            JSONObject settings = connectionSettings.getJSONObject(String.valueOf(key));
            boolean status = false;
            String productName = settings.optString("DISPLAY_NAME", null);
            String url = settings.optString("URL", null);
            if (settings.has("IS_INTEGRATED")) {
               try {
                  status = JumpToHandler.testConnection(settings, false);
               } catch (Exception var19) {
                  productStatus.append(productName + " - " + url + seperatorText);
               }

               this.logger.log(Level.INFO, "Product Name: " + productName + " Product is up/down: " + status);
            }
         }

         if (productStatus.length() > 0) {
            this.logger.log(Level.INFO, "Components DownTime Consolidated Status: " + productStatus);
            if (mailSettings.has("ADMIN_MAIL_ID")) {
               toAddress = mailSettings.optString("ADMIN_MAIL_ID", null);
            } else {
               JSONObject licenseDetails = LicenseManager.getLicenseDetails();
               toAddress = licenseDetails.optString("LICENSE_MAIL_ID", null);
            }

            this.logger.log(Level.INFO, "Inside DownTimeTask Class. toAddress: " + toAddress);
            if (toAddress != null) {
               JSONObject settings = new JSONObject();
               settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
               settings.put("TO_ADDRESSES", toAddress);
               settings.put("SUBJECT", MessageFormat.format(rb.getString(downTimeSubject), selfProductName));
               settings.put("MESSAGE", MessageFormat.format(rb.getString(downTimeBody), selfProductName, productStatus.toString()));
               MailAction.sendMail(settings);
            }
         }
      } catch (Exception var20) {
         this.logger.log(Level.INFO, " ", (Throwable)var20);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
