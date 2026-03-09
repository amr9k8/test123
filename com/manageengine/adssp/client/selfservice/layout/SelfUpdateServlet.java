package com.manageengine.adssp.client.selfservice.layout;

import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.layout.PhotoUploadHandler;
import com.manageengine.adssp.server.selfservice.layout.SelfUpdateHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class SelfUpdateServlet {
   private static Logger logger = Logger.getLogger(SelfUpdateServlet.class.getName());
   private static volatile SelfUpdateServlet instance = null;

   public static SelfUpdateServlet getInstance() {
      if (instance == null) {
         synchronized (SelfUpdateServlet.class) {
            if (instance == null) {
               instance = new SelfUpdateServlet();
            }
         }
      }

      return instance;
   }

   public boolean doPreValidations(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      if (LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate") && LicenseUtil.isUserLicensedForSSPR(loginId)) {
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         JSONObject permit = PolicyHandler.getUserPermissionsfromPId(policyId, loginId);
         if (permit != null) {
            policyId = (Long)permit.get("POLICY_ID");
            Boolean selfUpdate = permit.getBoolean("SELF_UPDATE");
            if (selfUpdate && policyId != null) {
               return true;
            }

            response.sendError(404);
            return false;
         }

         response.sendError(404);
      } else {
         response.setHeader("Location", "/Unauthorized.do");
         response.sendError(401);
      }

      return false;
   }

   public void getLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject requestObject = new JSONObject();
         JSONObject responseObject = new JSONObject();

         try {
            CommonUtil.parseRequest(request, requestObject);
            MFAUtil.parseRequestForMFA(request, requestObject);
            Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
            SelfUpdateHandler.doSelfUpdate(policyId, request.getSession(), requestObject, responseObject);
         } catch (Exception var6) {
            responseObject.put("eSTATUS", var6.getMessage());
            logger.log(Level.SEVERE, var6.getMessage());
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void getUsersList(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         SelfUpdateHandler.getUsersList(requestObject, responseObject);
      } catch (Exception var6) {
         responseObject.put("eSTATUS", var6.getMessage());
         logger.log(Level.SEVERE, var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void updateLayoutDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject requestObject = new JSONObject();
         JSONObject responseObject = new JSONObject();

         try {
            CommonUtil.parseRequest(request, requestObject);
            MFAUtil.parseRequestForMFA(request, requestObject);
            Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
            SelfUpdateHandler.doSelfUpdate(policyId, request.getSession(), requestObject, responseObject);
         } catch (Exception var6) {
            responseObject.put("eSTATUS", var6.getMessage());
            logger.log(Level.SEVERE, var6.getMessage());
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void uploadPhoto(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         String guid = (String)request.getSession().getAttribute("objGuid");
         if (guid != null) {
            if (request.getParameter("IS_UPLOAD") != null) {
               File profilePhotoFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
               JSONObject imageProps = ImageUtil.getImageDimension(profilePhotoFile);
               long profileWidth = 10000L;
               long profileHeight = 10000L;
               int imageWidth = imageProps.getInt("ImageWidth");
               int imageHeight = imageProps.getInt("ImageHeight");
               double imageSize = profilePhotoFile.length() / 1024L;
               Hashtable aaaDetails = (Hashtable)request.getSession().getAttribute("ADMP_AAA_DETAILS");
               double allowedImageSize = ((JSONObject)aaaDetails.get("LAYOUTDETAILS")).optJSONObject("photoUploadConfig").optDouble("SIZE");
               if (imageHeight > profileWidth || imageWidth > profileHeight) {
                  throw new ADSSPException("adssp.client.selfService.layout.image_size_eixt");
               }

               if (imageSize > allowedImageSize) {
                  throw new ADSSPException(
                     MessageFormat.format(rb.getString("adssp.domain_user.my_info.photo_upload.note_supported_file_size"), allowedImageSize)
                  );
               }

               JSONObject uploadedPhotoDetails = PhotoUploadHandler.temporaryUpload(request, guid);
               String fileName = uploadedPhotoDetails.optString("UPLOADED_FILE_NAME");
               String uploadedFileIndex = uploadedPhotoDetails.optString("UPLOADED_FILE_INDEX");
               if (!StringUtil.isEmpty(fileName)) {
                  responseObject.put("PHOTO_URL", request.getContextPath() + "/temp/profilephotos/" + fileName);
                  responseObject.put("UPLOADED_FILE_INDEX", uploadedFileIndex);
               }
            } else if (request.getParameter("CROP_IMAGE") != null) {
               String modifiedFileIndex = PhotoUploadHandler.cropPhoto(request, guid);
               SelfUpdateHandler.uploadPhoto(modifiedFileIndex, request, requestObject, responseObject);
            }
         }
      } catch (ADSSPException var23) {
         logger.log(Level.SEVERE, ":: Exeption in the uploadPhoto::" + var23.getMessage(), (Throwable)var23);
         responseObject.put("eSTATUS", var23.getMessage());
      } catch (Exception var24) {
         logger.log(Level.SEVERE, ":: Exeption in the uploadPhoto::" + var24.getMessage(), (Throwable)var24);
         if (var24.getMessage().equals("empty String")) {
            responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
         } else {
            responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         }
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void removePhoto(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         SelfUpdateHandler.removePhoto(requestObject, responseObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage());
         responseObject.put("eSTATUS", var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
