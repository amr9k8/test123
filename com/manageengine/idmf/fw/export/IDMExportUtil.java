package com.manageengine.idmf.fw.export;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.idmf.fw.mail.IDMMailHandler;
import com.manageengine.idmf.fw.mail.IDMMailerInfo;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMExportUtil {
   private static Logger logger = Logger.getLogger("IDMExportUtil");

   public JSONObject sendExportReport(JSONObject request) {
      JSONObject resp = new JSONObject();
      new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         Long exportID = request.getLong("EXPORT_ID");
         JSONObject mailInfo = request.getJSONObject("MAIL_INFO");
         JSONObject mailProps = new JSONObject();
         mailProps.put("SUBJECT", mailInfo.optString("MAIL_SUBJECT"));
         mailProps.put("MESSAGE", mailInfo.optString("MAIL_CONTENT"));
         mailProps.put("PRIORITY", mailInfo.optString("MAIL_PRIORITY", "Medium"));
         mailProps.put("EMAIL_IDS", mailInfo.optString("MAIL_TO_ADDRESSES"));
         JSONObject result = sendExportReport(exportID, mailProps);
         if (result.has("error")) {
            JSONArray errors = new JSONArray();
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.reports.export.send_mail.failed_msg"));
            request.put("errors", errors);
            resp = request;
         }

         if (result.has("remarks")) {
            resp.put("remarks", result.get("remarks"));
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error while sending Export Report");
      }

      return resp;
   }

   public static JSONObject sendExportReport(Long exportID, JSONObject mailProps) {
      JSONObject resp = new JSONObject();

      try {
         boolean result = false;
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         IDMMailerInfo mailInfo = new IDMMailerInfo();
         ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
         JSONObject exportInfo = exportAdapter.getHistory(exportID);
         String fromAddress = IDMMailHandler.getFromAddress();
         mailInfo.setFromAddress(fromAddress);
         List<String> toEmailAddress = new ArrayList<>(
            Arrays.asList((mailProps.optString("EMAIL_IDS").length() > 0 ? mailProps.getString("EMAIL_IDS") : IDMMailHandler.getCurrentUserEmail()).split(","))
         );
         mailInfo.setToAddresses(toEmailAddress);
         String reportDisplayName = exportInfo.getString("EXPORT_NAME");
         String subject = mailProps.optString("SUBJECT", MessageFormat.format(rb.getString("idmf.reports.export.send_mail.default_subject"), reportDisplayName));
         mailInfo.setSubject(subject);
         String messageContent = mailProps.has("MESSAGE") ? mailProps.getString("MESSAGE") : IDMMailHandler.getEmailBodyHTML();
         mailInfo.setEmailBodyHTML(messageContent);
         String priority = mailProps.optString("PRIORITY", "Medium");
         mailInfo.setMailPriority(priority);
         String fileFormat = exportInfo.optString("EXPORT_TYPE");
         String mimeType = "application/" + fileFormat;
         String uniqueFileName = exportAdapter.getFileName(exportID, false);
         String extension = uniqueFileName.substring(uniqueFileName.lastIndexOf("."));
         String readableFileName;
         if (".zip".equalsIgnoreCase(extension)) {
            readableFileName = reportDisplayName + "_" + fileFormat + extension;
         } else {
            readableFileName = reportDisplayName + "." + fileFormat;
         }

         List<String> ccEmailAddress = new ArrayList<>(Arrays.asList(mailProps.optString("CC_EMAIL_IDS").split(",")));
         mailInfo.setCcAddresses(ccEmailAddress);
         JSONArray fileList = mailProps.optJSONArray("FILE_INFO");
         fileList.put(getExportAttachmentFileInfo(uniqueFileName, readableFileName, mimeType));
         mailInfo.setAttachmentFileInfoList(fileList);
         JSONObject additionalAttrib = new JSONObject();
         additionalAttrib.put("REPORT_NAME", reportDisplayName);
         additionalAttrib.put("MAIL_MODULE", "EXPORT_REPORT");
         result = IDMMailHandler.sendMail(mailInfo, additionalAttrib);
         if (result) {
            resp.put("remarks", reportDisplayName);
         } else {
            resp.put("error", JSONAPIUtil.getErrorObject(reportDisplayName, "idmf.reports.export.send_mail.failed_msg"));
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Error occurred while sending exported report to user : " + var22.getMessage(), (Throwable)var22);
      }

      return resp;
   }

   public static List<String> getDisplayNameForEmail(List<String> emailAddresses) {
      List<String> displayNames = new ArrayList<>();

      for (String emailAddress : emailAddresses) {
         try {
            Row userDetailsRow = (Row)DBUtil.getRowFromTable("IDMFUsers", "LOGIN_NAME", emailAddress);
            if (userDetailsRow == null) {
               displayNames.add(emailAddress);
            } else {
               String userName = (String)userDetailsRow.get("DISPLAY_NAME");
               displayNames.add(userName != null && userName.length() > 0 ? userName : emailAddress);
            }
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Error occurred while getting display name from email : " + var6.getMessage(), (Throwable)var6);
         }
      }

      return displayNames;
   }

   public static String parseRemarksJSON(String value) throws Exception {
      StringBuilder sb = new StringBuilder("");
      if ("".equals(value)) {
         return "-";
      } else {
         try {
            JSONArray jsonArr = new JSONArray(value);
            sb.append(jsonArr.getJSONObject(jsonArr.length() - 1).getString("detail"));

            for (int i = 0; i < jsonArr.length() - 1; i++) {
               JSONObject remarksObj = jsonArr.getJSONObject(i);
               String attribute = "";
               if (remarksObj.has("title")) {
                  attribute = remarksObj.getString("title");
               } else {
                  attribute = remarksObj.getJSONObject("source").getString("pointer");
                  attribute = attribute.substring(attribute.lastIndexOf("/") + 1);
               }

               sb.append("$line_sep$" + (i + 1) + '.' + (attribute.length() > 0 ? attribute : "") + " : " + remarksObj.getString("detail"));
            }
         } catch (JSONException var6) {
            sb = new StringBuilder(value);
         }

         return sb.toString();
      }
   }

   public static String parseJSONFormat(String value, String type) throws Exception {
      String result = "";
      if (!"".equals(value) && !"{}".equals(value)) {
         try {
            JSONObject jsonObj = new JSONObject(value);
            Iterator<String> it = jsonObj.keys();

            while (it.hasNext()) {
               String key = it.next();
               String data = String.valueOf(jsonObj.get(key));
               result = result + key + " - " + data + "$line_sep$";
            }
         } catch (JSONException var7) {
            result = value;
         }

         return result;
      } else {
         return "-";
      }
   }

   public static String parseLastLogonTimeList(String value) throws Exception {
      String timeZone = IDMCommonUtil.getCurrentTimeZone();
      String dateTimeFormat = IDMCommonUtil.getCurrentDateTimeFormat();
      StringBuilder sb = new StringBuilder();
      JSONArray logonTimeList = new JSONArray(value);

      for (int i = 0; i < logonTimeList.length(); i++) {
         JSONObject timeObject = logonTimeList.getJSONObject(i);
         if (timeObject.has("timestamp")) {
            sb.append(TimeUtil.getMillisAsDateString(timeObject.getLong("timestamp"), dateTimeFormat, new String[]{timeZone}) + "$line_sep$");
         }
      }

      return sb.toString();
   }

   public static String parseArrayofJSONObjects(String value) throws Exception {
      StringBuilder result = new StringBuilder();
      if (!"".equals(value) && !"[]".equals(value)) {
         try {
            JSONArray jsonArray = new JSONArray(value);

            for (int i = 0; i < jsonArray.length(); i++) {
               result.append(parseJSONFormat(String.valueOf(jsonArray.get(i)), null));
               if (i != jsonArray.length() - 1) {
                  result.append("$line_sep$");
               }
            }
         } catch (JSONException var4) {
            result = new StringBuilder(value);
         }

         return result.toString();
      } else {
         return "-";
      }
   }

   public static JSONObject getExportAttachmentFileInfo(String uniqueFileName, String readableFileName, String mimeType) {
      JSONObject attachmentInfo = new JSONObject();

      try {
         attachmentInfo.put("UNIQUE_FILE_NAME", uniqueFileName);
         attachmentInfo.put("READABLE_FILE_NAME", readableFileName);
         attachmentInfo.put("MIME_TYPE", mimeType);
      } catch (JSONException var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return attachmentInfo;
   }

   public static JSONObject getExportParams(Long jobId) {
      JSONObject exportParams = new JSONObject();

      try {
         DataObject dO = DBUtil.getDataObject("ADSExportParams", "EXPORT_ID", jobId);
         Iterator it = dO.getRows("ADSExportParams");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String key = (String)row.get("KEY");
            Object value = row.get("VALUE");
            exportParams.put(key, value.toString());
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error while getting export params " + var7.getMessage(), (Throwable)var7);
      }

      return exportParams;
   }

   public static ZipParameters getZipParams(String reportName, String password, String exportType) throws Exception {
      String fileName = reportName.replaceAll("\\s+", "_")
         + "_"
         + TimeUtil.getMillisAsDateString(System.currentTimeMillis(), "yyyy-MM-dd", new String[0])
         + "."
         + exportType;
      ZipParameters zipParams = new ZipParameters();
      zipParams.setCompressionMethod(CompressionMethod.DEFLATE);
      zipParams.setCompressionLevel(CompressionLevel.NORMAL);
      zipParams.setFileNameInZip(fileName);
      if (!StringUtil.isNullOrEmpty(password)) {
         zipParams.setEncryptFiles(true);
         zipParams.setEncryptionMethod(EncryptionMethod.AES);
         zipParams.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
      }

      return zipParams;
   }
}
