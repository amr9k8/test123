package com.manageengine.adssp.client.common;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.security.FileUploadHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class FileAttachmentServlet {
   private static final Logger LOGGER = Logger.getLogger(FileAttachmentServlet.class.getName());
   private static volatile FileAttachmentServlet instance = null;

   public static FileAttachmentServlet getInstance() {
      if (instance == null) {
         synchronized (FileAttachmentServlet.class) {
            if (instance == null) {
               instance = new FileAttachmentServlet();
            }
         }
      }

      return instance;
   }

   public void fileAttachment(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (!ClusterUtil.isFileUpdateAllowed()) {
            responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            CommonUtil.setResponseJSON(response, responseObj.toString());
            return;
         }

         FileUploadHandler.getInstance().trackMailAttachment(request);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         File uploadedFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         String editorId = request.getParameter("EDITOR_ID");
         if (uploadedFile != null && !StringUtil.isEmpty(editorId)) {
            String folderName = "";
            String uniqueFolderID = request.getParameter(editorId + "_FOLDER_NAME");
            if (StringUtil.isEmpty(uniqueFolderID)) {
               folderName = Long.toString(System.currentTimeMillis());
               uniqueFolderID = Long.toString(FileAttachmentHandler.createMailAttachmentIdentifier(loginId, folderName));
            } else {
               folderName = FileAttachmentHandler.getBufferTableData(uniqueFolderID, loginId);
               if (StringUtil.isEmpty(folderName)) {
                  throw new Exception("Invalid folder identifier");
               }
            }

            String directory = FileAttachmentHandler.BASE_TEMP_DIRECTORY + File.separator + folderName;
            String fileName = ClientUtil.getUploadedFileName(request, "UPLOADED_FILE");
            fileName = fileName.replaceAll(" ", "_");
            FileAttachmentHandler.storeFile(uploadedFile, directory, fileName);
            responseObj.put("FOLDER_NAME", uniqueFolderID);
            responseObj.put("FILE_URL", fileName);
            responseObj.put("FILE_NAME", fileName);
            responseObj.put("sSTATUS", "adssp.common.text.success");
         }
      } catch (Exception var11) {
         this.handleException(responseObj, var11, request, response, false);
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   public void imageAttachment(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (!ClusterUtil.isFileUpdateAllowed()) {
            responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
            CommonUtil.setResponseJSON(response, responseObj.toString());
            return;
         }

         File uploadedFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         FileUploadHandler.getInstance().trackMailAttachment(request);
         if (uploadedFile != null) {
            String tmpFileName = Long.toString(System.nanoTime());
            String fileName = tmpFileName + ClientUtil.getUploadedFileName(request, "UPLOADED_FILE");
            fileName = fileName.replaceAll(" ", "_");
            FileAttachmentHandler.storeFile(uploadedFile, FileAttachmentHandler.IMAGE_LINKS, fileName);
            String fileURL = "../image_links/" + fileName;
            responseObj.put("FILE_NAME", fileName);
            responseObj.put("FILE_URL", fileURL);
            responseObj.put("sSTATUS", "adssp.common.text.success");
         }
      } catch (Exception var8) {
         this.handleException(responseObj, var8, request, response, true);
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   private void handleException(JSONObject responseObj, Exception error, HttpServletRequest request, HttpServletResponse response, boolean hasHyperlinkError) {
      try {
         if (hasHyperlinkError) {
            LOGGER.log(Level.SEVERE, "Going to logout this user in File Attachment Servlet ", (Throwable)error);
            AuthHandler.logout(request, response);
            responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("adssp.security.alert.suspiciousupload.logout.error_msg_without_hyperlink"));
         } else if (error.getMessage().equals("adssp.security.alert.suspiciousupload.logout.error_msg")) {
            LOGGER.log(Level.SEVERE, "Going to logout this user in File Attachment Servlet ", (Throwable)error);
            AuthHandler.logout(request, response);
            responseObj.put("eSTATUS", "adssp.security.alert.suspiciousupload.logout.error_msg");
         } else {
            responseObj.put("eSTATUS", "adssp.common.file.pass_exp.attach_err");
            LOGGER.log(Level.SEVERE, "Exception in imageAttachment method ", (Throwable)error);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Going to logout this user in File Attachment Servlet ", (Throwable)error);
         AuthHandler.logout(request, response);
         responseObj.put("eSTATUS", "adssp.security.alert.suspiciousupload.logout.error_msg");
      }
   }
}
