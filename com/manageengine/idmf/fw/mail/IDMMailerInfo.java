package com.manageengine.idmf.fw.mail;

import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMMailerInfo {
   private static Logger logger = Logger.getLogger(IDMMailerInfo.class.getName());
   private static final String EMAIL_BODY_TEXT = "EMAIL_BODY_TEXT";
   private static final String EMAIL_BODY_HTML = "EMAIL_BODY_HTML";
   private static final String FROM_ADDRESS = "FROM_ADDRESS";
   private static final String TO_ADDRESSES = "TO_ADDRESSES";
   private static final String SUBJECT = "SUBJECT";
   private static final String ATTACHMENT_FILE_INFO = "ATTACHMENT_FILE_INFO_LIST";
   private static final String MAIL_PRIORITY = "MAIL_PRIORITY";
   private static final String HTTP_HEADER = "HTTP_HEADER";
   private static final String COMPRESS_FILE = "COMPRESS_FILE";
   private static final String CC_ADDRESS = "CC_ADDRESS";
   private String fromAddress;
   private List<String> toAddresses;
   private List<String> ccAddresses;
   private String emailBodyText;
   private String emailBodyHTML;
   private String subject;
   private HashMap<String, String> httpHeaders;
   private JSONArray attachmentFileInfoList;
   private String mailPriority;
   private String mailModule;
   private boolean compressFile;

   public void setAttachmentFileInfoList(JSONArray attachmentFileInfoList) {
      this.attachmentFileInfoList = attachmentFileInfoList;
   }

   public void setEmailBodyText(String emailBodyText) {
      this.emailBodyText = emailBodyText;
   }

   public void setEmailBodyHTML(String emailBodyHTML) {
      this.emailBodyHTML = emailBodyHTML;
   }

   public void setFromAddress(String fromAddress) {
      this.fromAddress = fromAddress;
   }

   public void setHTTPHeaders(HashMap<String, String> httpHeaders) {
      this.httpHeaders = httpHeaders;
   }

   public void setMailPriority(String mailPriority) {
      this.mailPriority = mailPriority;
   }

   public void setToAddresses(List<String> toAddresses) {
      this.toAddresses = toAddresses;
   }

   public void setCcAddresses(List<String> ccAddresses) {
      this.ccAddresses = ccAddresses;
   }

   public void setSubject(String subject) {
      this.subject = subject;
   }

   public void setCompressFileMode(boolean compressFile) {
      this.compressFile = compressFile;
   }

   public String getEmailBodyText() {
      return this.emailBodyText;
   }

   public String getEmailBodyHTML() {
      return this.emailBodyHTML;
   }

   public String getFromAddress() {
      return this.fromAddress;
   }

   public List<String> getToAddresses() {
      return this.toAddresses;
   }

   public List<String> getCcAddresses() {
      return this.ccAddresses;
   }

   public HashMap<String, String> getHttpHeaders() {
      return this.httpHeaders;
   }

   public JSONArray getAttachmentFileInfoList() {
      return this.attachmentFileInfoList;
   }

   public String getMailPriority() {
      return this.mailPriority;
   }

   public String getSubject() {
      return this.subject;
   }

   public boolean getCompressFileMode() {
      return this.compressFile;
   }

   public JSONObject getMailConfigProperties() {
      JSONObject mailConfigProperties = new JSONObject();

      try {
         mailConfigProperties.put("EMAIL_BODY_TEXT", this.emailBodyText);
         mailConfigProperties.put("EMAIL_BODY_HTML", this.emailBodyHTML);
         mailConfigProperties.put("FROM_ADDRESS", this.fromAddress);
         mailConfigProperties.put("TO_ADDRESSES", this.toAddresses);
         mailConfigProperties.put("SUBJECT", this.subject);
         mailConfigProperties.put("HTTP_HEADER", this.httpHeaders);
         mailConfigProperties.put("ATTACHMENT_FILE_INFO_LIST", this.attachmentFileInfoList);
         mailConfigProperties.put("MAIL_PRIORITY", this.mailPriority);
         mailConfigProperties.put("COMPRESS_FILE", this.compressFile);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return mailConfigProperties;
   }
}
