package com.manageengine.adssp.server.selfservice.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.UploadedFileItem;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import eu.medsea.mimeutil.MimeUtil;
import java.awt.image.BufferedImage;
import java.awt.image.RasterFormatException;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class PhotoUploadHandler {
   public static final String PHOTO_PATH = "../webapps/adssp/temp/profilephotos/";
   public static final String NATIVE_PHOTO_PATH = "..\\webapps\\adssp\\temp\\profilephotos\\";
   public static final String PHOTO_FORMAT = ".jpeg";
   public static final String DOT_JPG_FORMAT = ".jpg";
   private static final Logger LOGGER = Logger.getLogger(PhotoUploadHandler.class.getName());
   public static HashMap<String, String> photoExtensionsVsMimeType = new HashMap<>();

   public static JSONObject temporaryUpload(HttpServletRequest request, String objGuid) throws Exception {
      try {
         File path = new File("../webapps/adssp/temp/profilephotos/");
         HttpSession session = request.getSession();
         JSONObject uploadedPhotoDetails = new JSONObject();
         if (!path.exists()) {
            path.mkdirs();
         }

         if (request.getAttribute("MULTIPART_FORM_REQUEST") != null) {
            ArrayList<UploadedFileItem> filesList = (ArrayList<UploadedFileItem>)request.getAttribute("MULTIPART_FORM_REQUEST");
            UploadedFileItem uploadedFileItem = filesList.get(0);
            ArrayList<String> allowedFileExtensions = getAllowedExtensions((Long)session.getAttribute("POLICY_ID"));
            if (allowedFileExtensions == null || !isValidPhotoFormatUploaded(uploadedFileItem, allowedFileExtensions, photoExtensionsVsMimeType)) {
               throw new Exception("adssp_photo_upload_invalid_format");
            }

            File file = uploadedFileItem.getUploadedFile();
            String fileName = uploadedFileItem.getFileName();
            if (!StringUtil.isEmpty(fileName)) {
               String uploadedFileIndex = "CURRENT";
               String filePath = "../webapps/adssp/temp/profilephotos/" + objGuid + "_" + uploadedFileIndex + ".jpg";
               File reNFile = new File(filePath);
               storeTempororyFile(file, objGuid);
               uploadedPhotoDetails.put("UPLOADED_FILE_NAME", reNFile.getName());
               uploadedPhotoDetails.put("UPLOADED_FILE_INDEX", uploadedFileIndex);
            }
         }

         return uploadedPhotoDetails;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the temporaryUpload ::" + var13.getMessage(), (Throwable)var13);
         throw new Exception(var13.getMessage());
      }
   }

   public static String cropPhoto(HttpServletRequest request, String objGuid) throws Exception {
      if (request.getParameterMap().containsKey("x")
         && request.getParameterMap().containsKey("y")
         && request.getParameterMap().containsKey("w")
         && request.getParameterMap().containsKey("h")) {
         int x = (int)Math.floor(Float.parseFloat(request.getParameter("x")));
         int y = (int)Math.floor(Float.parseFloat(request.getParameter("y")));
         int w = (int)Math.floor(Float.parseFloat(request.getParameter("w")));
         int h = (int)Math.floor(Float.parseFloat(request.getParameter("h")));
         HttpSession session = request.getSession();
         Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
         JSONObject layoutDetails = (JSONObject)aaaDetails.get("LAYOUTDETAILS");
         JSONObject photoUploadConfig = layoutDetails.optJSONObject("photoUploadConfig");
         String modifiedFileIndex = "";
         int layOutWidth = Integer.parseInt(photoUploadConfig.optString("WIDTH", null));
         int layOutHeight = Integer.parseInt(photoUploadConfig.optString("HEIGHT", null));
         if (h > layOutHeight || w > layOutWidth) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            String message = MessageFormat.format(rb.getString("adssp.server.selfService.layout.height_and_width_size_exit"), layOutWidth, layOutHeight);
            throw new Exception(message);
         } else if (w != h) {
            throw new Exception("adssp.server.selfService.layout.height_and_width_should_equal");
         } else {
            String isImgPresent = request.getParameter("IsImgPresent");

            try {
               String ipath = "";
               if (isImgPresent.equals("true")) {
                  ipath = "../webapps/adssp/temp/profilephotos/" + objGuid + ".jpeg";
               } else {
                  if (StringUtil.isEmpty(request.getParameter("uploadedFileIndex"))) {
                     throw new Exception("adssp.request.invalid.param.error");
                  }

                  ipath = "../webapps/adssp/temp/profilephotos/" + objGuid + "_" + request.getParameter("uploadedFileIndex") + ".jpg";
               }

               File inFile = new File(ipath);
               if (inFile.exists()) {
                  if (!ImageUtil.isAllowedDimensionRange(inFile, null, null)) {
                     throw new Exception("adssp.request.invalid.param.error");
                  }

                  BufferedImage originalImgage = ImageUtil.getBufferedImage(inFile);
                  if (x < 0) {
                     w += x;
                     x = 0;
                  }

                  if (y < 0) {
                     h += y;
                     y = 0;
                  }

                  if (x + w > originalImgage.getWidth()) {
                     w = originalImgage.getWidth() - x;
                  }

                  if (y + h > originalImgage.getHeight()) {
                     h = originalImgage.getHeight() - y;
                  }

                  BufferedImage SubImgage = originalImgage.getSubimage(x, y, w, h);
                  modifiedFileIndex = ProductUniqueSeqGenerator.generateUniqueIdentifier();
                  File outputfile = new File("../webapps/adssp/temp/profilephotos/" + objGuid + "_cropped_" + modifiedFileIndex + ".jpg");
                  ImageIO.write(SubImgage, MimeUtil.getMimeTypes(inFile).contains("image/png") ? "png" : "jpg", outputfile);
                  if (originalImgage != null) {
                     originalImgage.flush();
                  }

                  if (SubImgage != null) {
                     SubImgage.flush();
                  }

                  if (isImgPresent.equals("false")) {
                     inFile.delete();
                  }
               }
            } catch (IOException var19) {
               LOGGER.log(Level.SEVERE, ":: Exception in  cropPhoto :: " + var19.getMessage());
            } catch (RasterFormatException var20) {
               if (var20.getMessage().contains("negative or zero")) {
                  throw new Exception("adssp.server.selfService.layout.negative_and_zero_dimension");
               }

               throw new Exception(var20.getMessage());
            }

            return modifiedFileIndex;
         }
      } else {
         throw new Exception("adssp.request.invalid.param.error");
      }
   }

   public static NativeError uploadPhoto(
      String modifiedFileIndex, HttpServletRequest request, String objGuid, String dn, String domainName, Long loginId, String photoAttrib
   ) throws Exception {
      NativeError errHdlr = new NativeError();

      try {
         File path = new File("../webapps/adssp/temp/profilephotos/");
         if (!path.exists()) {
            path.mkdirs();
         }

         File cfile = new File("../webapps/adssp/temp/profilephotos/" + objGuid + "_cropped_" + modifiedFileIndex + ".jpg");
         if (cfile.exists()) {
            String modifiedFilePath = "..\\webapps\\adssp\\temp\\profilephotos\\" + objGuid + "_cropped_" + modifiedFileIndex + ".jpg";
            errHdlr = ADHandler.uploadPhoto(dn, objGuid, photoAttrib, domainName, loginId, modifiedFilePath);
            ArrayList messageList = errHdlr.getErrorMessage(objGuid);
            if (!messageList.isEmpty()) {
               cfile.delete();
            } else {
               File reNFile = new File("../webapps/adssp/temp/profilephotos/" + objGuid + ".jpeg");
               if (reNFile.exists()) {
                  reNFile.delete();
               }

               cfile.renameTo(reNFile);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the uploadPhoto::" + var13.getMessage(), (Throwable)var13);
      }

      return errHdlr;
   }

   public static NativeError createPhoto(String objGuid, String dn, String domainName, Long loginId, String photoAttrib) throws Exception {
      NativeError errHdlr = new NativeError();

      try {
         File path = new File("../webapps/adssp/temp/profilephotos/");
         if (!path.exists()) {
            path.mkdirs();
         }

         path = new File("../webapps/adssp/temp/profilephotos/" + objGuid + ".jpeg");
         if (path.exists()) {
            path.delete();
         }

         errHdlr = ADHandler.getUserPhoto(dn, objGuid, photoAttrib, domainName, loginId);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the createPhoto::" + var7.getMessage(), (Throwable)var7);
      }

      return errHdlr;
   }

   public static String validatePhoto(String modifiedFileIndex, String guid, HttpServletRequest request, JSONObject uPCObj, String photoAttribute) {
      String statusMsg = "adssp.domain_user.my_info.update_photo_attrib.success";

      try {
         long size = Long.parseLong(uPCObj.optString("SIZE", null)) * 1024L;
         int width = Integer.parseInt(uPCObj.optString("WIDTH", null));
         File file = new File("../webapps/adssp/temp/profilephotos/" + guid + "_cropped_" + modifiedFileIndex + ".jpg");
         if (!file.exists()) {
            return "adssp.domain_user.my_info.update_photo.unable_read";
         }

         if (!ImageUtil.isAllowedDimensionRange(file, null, null)) {
            return "adssp.domain_user.my_info.update_photo.error_message";
         }

         BufferedImage bimg = ImageUtil.getBufferedImage(file);
         int imgWidth = bimg.getWidth();
         if (bimg != null) {
            bimg.flush();
         }

         long fileSize = file.length();
         if (fileSize > size || imgWidth > width) {
            statusMsg = "adssp.domain_user.my_info.update_photo.error_message";
         } else if (photoAttribute.equalsIgnoreCase("thumbnailPhoto") && fileSize > 102400L) {
            statusMsg = "adssp.domain_user.my_info.update_photo.thumbnailAttribute.error_message";
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, ":: Exception in the validatePhoto::" + var14.getMessage(), (Throwable)var14);
      }

      return statusMsg;
   }

   public static ArrayList<String> getAllowedExtensions(Long policyId) {
      try {
         Criteria layoutCriteria = new Criteria(Column.getColumn("SUPhotoUploadConfig", "LAYOUT_ID"), SULayoutHandler.getLayoutID(policyId), 0);
         Row photoUploadConfigRow = DBUtil.getFirstRow("SUPhotoUploadConfig", layoutCriteria);
         if (photoUploadConfigRow != null) {
            String allowedExtensions = (String)photoUploadConfigRow.get("EXTENSIONS");
            return new ArrayList<>(Arrays.asList(allowedExtensions.split(",")));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getAllowedExtensions::" + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public static boolean isValidPhotoFormatUploaded(
      UploadedFileItem uploadedFileItem, ArrayList<String> allowedExtensionsList, HashMap<String, String> extensionVsMimeType
   ) {
      try {
         String extension = uploadedFileItem.getExtension().toLowerCase();
         String mimeType = uploadedFileItem.getDetectedContentType();
         if (allowedExtensionsList.contains(extension) && extensionVsMimeType.get(extension).equals(mimeType)) {
            return true;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the checkValidExtension::" + var5.getMessage(), (Throwable)var5);
      }

      return false;
   }

   private static void storeTempororyFile(File uploadedFile, String userGuiId) {
      File userDirectory = new File("../webapps/adssp/temp/profilephotos/");
      if (userGuiId != null) {
         File currentFile = new File(userDirectory, userGuiId + "_CURRENT" + ".jpg");
         File oldFile = new File(userDirectory, userGuiId + "_OLD" + ".jpg");
         if ((oldFile.exists() && !oldFile.delete() || !oldFile.exists()) && currentFile.exists() && !currentFile.renameTo(oldFile)) {
            LOGGER.log(Level.WARNING, "Failed to delete current file : {0}", currentFile.getAbsolutePath());
         }

         uploadedFile.renameTo(currentFile);
      }
   }

   static {
      photoExtensionsVsMimeType.put("jpg", "image/jpeg");
      photoExtensionsVsMimeType.put("jpeg", "image/jpeg");
      photoExtensionsVsMimeType.put("bmp", "image/x-ms-bmp");
      photoExtensionsVsMimeType.put("png", "image/png");
      photoExtensionsVsMimeType.put("gif", "image/gif");
      photoExtensionsVsMimeType.put("tiff", "image/tiff");
   }
}
