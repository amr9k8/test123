package com.manageengine.ads.fw.common.notificationtemplates;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationTemplatesAPI {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplatesAPI.class.getName());
   private static volatile NotificationTemplatesAPI instance = null;

   public static NotificationTemplatesAPI getInstance() {
      if (instance == null) {
         synchronized (NotificationTemplatesAPI.class) {
            if (instance == null) {
               instance = new NotificationTemplatesAPI();
            }
         }
      }

      return instance;
   }

   private NotificationTemplatesAPI() {
   }

   public void getTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         status = NotificationTemplateHandler.getInstance()
            .getTemplate(Long.parseLong(request.getParameter("TEMPLATE_ID")), true, userId, Boolean.parseBoolean(request.getParameter("IS_EDIT")));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while get mail template ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, status.toString());
   }

   public void getTemplates(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONArray status = new JSONArray();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         JSONObject templateFilter = request.getParameter("FILTER_CRITERIA") == null
            ? new JSONObject()
            : new JSONObject(request.getParameter("FILTER_CRITERIA"));
         status = NotificationTemplateHandler.getInstance().getTemplates(null, templateFilter, userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while get mail template ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, status.toString());
   }

   public void saveTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         result = NotificationTemplateHandler.getInstance()
            .saveTemplate(request.getParameter("TEMPLATE") == null ? new JSONObject() : new JSONObject(request.getParameter("TEMPLATE")), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception::ADSNotificationTemplatesAction:saveTemplate()", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, result.toString());
   }

   public void updateTemplate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      this.saveTemplate(request, response);
   }

   public void deleteTemplates(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         status = NotificationTemplateHandler.getInstance()
            .deleteTemplates(request.getParameter("TEMPLATE_IDS") == null ? new JSONArray() : new JSONArray(request.getParameter("TEMPLATE_IDS")), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while deleting mail templates ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, status.toString());
   }

   public void copySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         status = NotificationTemplateHandler.getInstance()
            .copyTemplate(Long.parseLong(request.getParameter("TEMPLATE_ID")), request.getParameter("NEW_NAME"), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while copying mail template ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, status.toString());
   }

   public void attachInlineImages(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSResourceBundle rb = null;
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         rb = I18N.getInstance().getBundle(userId);
         JSONObject fileDetails = FileUtil.getFileFromRequest(request, "UPLOADED_FILE");
         if (fileDetails.has("FILE_NAME") && fileDetails.has("FILE")) {
            String fileExt = FilenameUtils.getExtension(fileDetails.optString("FILE_NAME"));
            String fileName = UUID.randomUUID().toString() + "_" + System.currentTimeMillis() + "." + fileExt;
            String filePath = NotificationTemplateHandler.getInstance().getRelativeEmberAppDirectory().concat(fileName);
            InputStream inputStream = null;
            OutputStream outputStream = null;

            try {
               File inputFile = (File)fileDetails.get("FILE");
               inputStream = new FileInputStream(inputFile);
               outputStream = ObjectFactory.getInstance().getFileAdapter().writeCommonFile(filePath);
               byte[] buffer = new byte[(int)inputFile.length()];

               int length;
               while ((length = inputStream.read(buffer)) > 0) {
                  outputStream.write(buffer, 0, length);
               }

               NotificationTemplateHandler.getInstance().uploadFileAttachment(fileName, fileDetails.optString("FILE_NAME"), userId, true);
               String fileURL = NotificationTemplateHandler.getInstance().getWebAppContext() + fileName;
               responseObj.put("FILE_NAME", fileName);
               responseObj.put("FILE_URL", fileURL);
               responseObj.put("sSTATUS", rb.getString("ads.notification_template.files_attach.success"));
            } catch (Exception var20) {
               LOGGER.log(Level.SEVERE, "Exception while file operations", (Throwable)var20);
               responseObj.put("eSTATUS", rb.getString("ads.notification_template.files_attach.error"));
            } finally {
               CommonUtil.closeSilently(inputStream, outputStream);
            }
         } else {
            responseObj.put("eSTATUS", rb.getString("ads.notification_template.files_attach.error"));
         }
      } catch (Exception var22) {
         responseObj.put("eSTATUS", rb.getString("ads.notification_template.files_attach.error"));
         LOGGER.log(Level.SEVERE, "Exception while parsing image details", (Throwable)var22);
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   public void attachFiles(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSResourceBundle rb = null;
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         rb = I18N.getInstance().getBundle(userId);
         JSONObject fileDetails = FileUtil.getFileFromRequest(request, "UPLOADED_FILE");
         if (fileDetails.has("FILE_NAME") && fileDetails.has("FILE")) {
            boolean isValidfileExtension = false;
            String notificationFileUploadExtension = CommonUtil.getProductParamValue("NOTIFICATION_FILE_UPLOAD_EXTENSION");
            if (notificationFileUploadExtension != null) {
               isValidfileExtension = FileUtil.validateFileExtension(
                  fileDetails.optString("FILE_NAME"), "UPLOADED_FILE", "file", 5000L, notificationFileUploadExtension.toLowerCase().split(",")
               );
            } else {
               isValidfileExtension = FileUtil.validateFileExtension(
                  fileDetails.optString("FILE_NAME"),
                  "UPLOADED_FILE",
                  "file",
                  5000L,
                  new String[]{
                     "7z",
                     "arj",
                     "deb",
                     "pkg",
                     "rar",
                     "rpm",
                     "targz",
                     "z",
                     "zip",
                     "aif",
                     "cda",
                     "mid",
                     "midi",
                     "mp3",
                     "mpa",
                     "ogg",
                     "wav",
                     "wma",
                     "wpl",
                     "csv",
                     "dat",
                     "db",
                     "dbf",
                     "log",
                     "mdb",
                     "sav",
                     "sql",
                     "tar",
                     "xml",
                     "email",
                     "eml",
                     "emlx",
                     "msg",
                     "oft",
                     "ost",
                     "pst",
                     "vcf",
                     "ai",
                     "bmp",
                     "gif",
                     "ico",
                     "jpeg",
                     "jpg",
                     "png",
                     "ps",
                     "psd",
                     "svg",
                     "tif",
                     "tiff",
                     "asp",
                     "aspx",
                     "cer",
                     "css",
                     "htm",
                     "html",
                     "xhtml",
                     "key",
                     "odp",
                     "pps",
                     "ppt",
                     "pptx",
                     "c",
                     "class",
                     "cpp",
                     "cs",
                     "h",
                     "java",
                     "php",
                     "ods",
                     "xls",
                     "xlsm",
                     "xlsx",
                     "bak",
                     "ico",
                     "lnk",
                     "tmp",
                     "3g2",
                     "3gp",
                     "avi",
                     "flv",
                     "h264",
                     "m4v",
                     "mkv",
                     "mov",
                     "mp4",
                     "mpg",
                     "mpeg",
                     "rm",
                     "swf",
                     "vob",
                     "wmv",
                     "doc",
                     "docm",
                     "docx",
                     "dot",
                     "dotx",
                     "odm",
                     "odt",
                     "pdf",
                     "txt",
                     "rtf",
                     "tex",
                     "wpd"
                  }
               );
            }

            if (isValidfileExtension) {
               String fileExt = FilenameUtils.getExtension(fileDetails.optString("FILE_NAME"));
               String fileName = UUID.randomUUID().toString() + "_" + System.currentTimeMillis() + "." + fileExt;
               String filePath = NotificationTemplateHandler.getInstance().getRelativeEmberAppDirectory().concat(fileName);
               InputStream is = null;
               OutputStream os = null;

               try {
                  File inputFile = (File)fileDetails.get("FILE");
                  is = new FileInputStream(inputFile);
                  os = ObjectFactory.getInstance().getFileAdapter().writeCommonFile(filePath);
                  byte[] buffer = new byte[(int)inputFile.length()];

                  int length;
                  while ((length = is.read(buffer)) > 0) {
                     os.write(buffer, 0, length);
                  }

                  NotificationTemplateHandler.getInstance().uploadFileAttachment(fileName, fileDetails.optString("FILE_NAME"), userId, false);
               } catch (Exception var21) {
                  LOGGER.log(Level.SEVERE, "Exception while file operations", (Throwable)var21);
               } finally {
                  CommonUtil.closeSilently(is, os);
               }

               responseObj.put("FILE_NAME", fileName);
               responseObj.put("sSTATUS", rb.getString("ads.notification_template.files_attach.success"));
            } else {
               responseObj.put("eSTATUS", rb.getString("ads.iam_security.error.invalid_file_exception"));
            }
         } else {
            responseObj.put("eSTATUS", rb.getString("ads.notification_template.files_attach.error"));
         }
      } catch (Exception var23) {
         responseObj.put("eSTATUS", rb.getString("ads.notification_template.files_attach.error"));
         LOGGER.log(Level.SEVERE, "Exception while parsing file details", (Throwable)var23);
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   public void getShareSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject shareSettings = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         shareSettings = NotificationTemplateHandler.getInstance().getShareSettings(Long.parseLong(request.getParameter("ID")), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while fetching share settings ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, shareSettings.toString());
   }

   public void saveShareSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         status = NotificationTemplateHandler.getInstance().saveShareSettings(new JSONObject(request.getParameter("SETTINGS")), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while saving share settings ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, status.toString());
   }

   public void getShareableUsers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject shareableUsers = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         shareableUsers = NotificationTemplateHandler.getInstance()
            .getShareableUsers(request.getParameter("NAVIGATION"), Long.parseLong(request.getParameter("ID")), userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while fetching shareable users ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, shareableUsers.toString());
   }

   public void getModuleDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject macros = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         String templateType = request.getParameter("NOTIFICATION_TEMPLATE_TYPE_NAME");
         macros = NotificationTemplateHandler.getInstance().getModuleDetails(request.getParameter("MODULE_NAME"), templateType, userId);
      } catch (NumberFormatException var6) {
         macros = NotificationTemplateHandler.getInstance().getModuleDetails(request.getParameter("MODULE_NAME"), null, userId);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while fetching macros ", (Throwable)var7);
      }

      CommonUtil.setResponseText(response, macros.toString());
   }

   public void getDefaults(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject defaults = new JSONObject();
      Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();

      try {
         defaults = NotificationTemplateHandler.getInstance().getDefaults(userId);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while fetching shareable users ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, defaults.toString());
   }

   public void addRemoveColumns(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject jsonRequest = new JSONObject(request.getParameter("params"));
         status = NotificationTemplateTableStructureHandler.addRemoveColumnsRequest(jsonRequest);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while get mail template ", (Throwable)var5);
      }

      CommonUtil.setResponseText(response, status.toString());
   }
}
