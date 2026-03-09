package com.manageengine.adssp.server.security;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class FileUploadHandler {
   private static final Logger LOGGER = Logger.getLogger(FileUploadHandler.class.getName());
   private static final int DEFAULT_MAX_MAILATTACHMENT_THRESHOLD = 100;
   private static final String MAIL_ATTACHMENT_THRESHOLD_KEY = "MAILATTACHMENT_THRESHOLD_VALUE";
   private static final String SUSPICIOUS_UPLOAD_NOTIFIED_KEY = "IS_SUSPIOUS_FILE_UPLOAD_NOTIFIED_TO_ADMIN";
   private static FileUploadHandler instance;
   private static int mailAttachmentThreshold;

   public FileUploadHandler(int mailAttachmentThreshold) {
      FileUploadHandler.mailAttachmentThreshold = mailAttachmentThreshold;
   }

   public static synchronized FileUploadHandler getInstance() {
      try {
         if (instance == null) {
            String maxFileAttachmentThreshold = ADSSPPersUtil.getSyMParameter("MAX_MAILATTACHMENT_THRESHOLD");
            instance = new FileUploadHandler(maxFileAttachmentThreshold != null ? Integer.parseInt(maxFileAttachmentThreshold) : 100);
         }
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occured while fetching the Data from System Params", (Throwable)var1);
         instance = new FileUploadHandler(100);
      }

      return instance;
   }

   public void trackMailAttachment(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Integer maxFileUploadCounter = (Integer)session.getAttribute("MAILATTACHMENT_THRESHOLD_VALUE");
      boolean isAdminNotified = session.getAttribute("IS_SUSPIOUS_FILE_UPLOAD_NOTIFIED_TO_ADMIN") != null
         && (Boolean)session.getAttribute("IS_SUSPIOUS_FILE_UPLOAD_NOTIFIED_TO_ADMIN");
      if (maxFileUploadCounter == null) {
         session.setAttribute("MAILATTACHMENT_THRESHOLD_VALUE", 1);
         session.setAttribute("IS_SUSPIOUS_FILE_UPLOAD_NOTIFIED_TO_ADMIN", false);
      } else {
         if (maxFileUploadCounter >= mailAttachmentThreshold) {
            throw new ADSSPException("adssp.security.alert.suspiciousupload.logout.error_msg");
         }

         if (maxFileUploadCounter >= mailAttachmentThreshold / 2 && !isAdminNotified) {
            try {
               LOGGER.log(
                  Level.SEVERE,
                  "Suspicious attempts of Mail Upload have been detected from the user : {0}. Please check and free the Disk Space",
                  AuthUtil.getUserCredential().getLoginName()
               );
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               String subject = rb.getString("adssp.security.alert.suspiciousupload.mail.subject");
               String content = rb.getString("adssp.security.alert.suspiciousupload.mail.content");
               Properties mailServerProp = ServerUtil.getMailServerSettings();
               String userEmails = mailServerProp.getProperty("ADMIN_MAIL_ID");
               HashMap<String, Object> map = new HashMap<>();
               map.put("MAIL_SUBJECT", subject);
               map.put("MAIL_CONTENT", content);
               map.put("MAIL_IDS", userEmails.split(","));
               String statusMessage = SendMailAPI.getInstance().sendMail(map, new Hashtable(), mailServerProp);
               session.setAttribute("IS_SUSPIOUS_FILE_UPLOAD_NOTIFIED_TO_ADMIN", statusMessage.equals("adssp.common.text.mail_sent_success"));
               LOGGER.log(Level.SEVERE, "Mail sent to Admin on Disk Space Alert on Suspicious file Upload :: {0}", statusMessage);
            } catch (Exception var12) {
               LOGGER.log(Level.SEVERE, "Unable to send mail for the Admin on Security Alert", (Throwable)var12);
            }
         }

         session.setAttribute("MAILATTACHMENT_THRESHOLD_VALUE", maxFileUploadCounter + 1);
      }
   }
}
