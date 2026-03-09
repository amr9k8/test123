package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ImageUtil {
   private static Logger logger = Logger.getLogger(ImageUtil.class.getName());

   public static Hashtable getPageProps(HttpServletRequest request) {
      Hashtable hash = new Hashtable();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String imageName = "images/ssp-logo-b@2x.png";
         String imageWidth = "-1";
         String imageHeight = "-1";
         String pageTitle = "adssp.common.text.product_title";
         String favIcon = "images/adssp_favicon.ico";
         DataObject dObj = CommonUtil.getCachedPersistence().get("SystemUtility", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemUtility");
            imageName = (String)r.get("LOGO_PATH");
            imageWidth = (String)r.get("LOGO_WIDTH");
            imageHeight = (String)r.get("LOGO_HEIGHT");
            pageTitle = (String)r.get("TITLE");
            favIcon = (String)r.get("FAVICON_PATH");
         }

         hash.put("LOGO_PATH", imageName);
         hash.put("LOGO_WIDTH", new Integer(imageWidth));
         hash.put("LOGO_HEIGHT", new Integer(imageHeight));
         hash.put("TITLE", rb.getString(pageTitle));
         hash.put("FAVICON_PATH", favIcon);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return hash;
   }

   public static Hashtable getMobileProps(HttpServletRequest request) {
      Hashtable hash = new Hashtable();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String imageName = "images/mobile/mapp/image-sprite.png";
         String imageWidth = "280";
         String imageHeight = "75";
         if (isDefaultLogo(request)) {
            hash.put("LOGO_PATH", imageName);
            hash.put("LOGO_WIDTH", new Integer(imageWidth));
            hash.put("LOGO_HEIGHT", new Integer(imageHeight));
         } else {
            hash = getPageProps(request);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hash;
   }

   public static boolean isDefaultLogo(HttpServletRequest request) {
      new Hashtable();

      try {
         Hashtable hash = getPageProps(request);
         String imageName = (String)hash.get("LOGO_PATH");
         return ADSSPPersUtil.isDefaultLogo(imageName);
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static byte[] getUserProfilePhoto(HttpServletRequest request) {
      byte[] imageInByte = null;

      try {
         String userObjGuid = getUserProfilePhotoFromAD(request);
         if (userObjGuid != null) {
            String path = System.getProperty("server.home")
               + File.separator
               + "webapps"
               + File.separator
               + "adssp"
               + File.separator
               + "temp"
               + File.separator
               + "profilephotos"
               + File.separator
               + userObjGuid
               + ".jpeg";
            File imageFile = new File(path);
            if (imageFile.exists()) {
               String type = path.substring(path.lastIndexOf(".") + 1);
               BufferedImage originalImage = com.manageengine.adssp.server.util.file.ImageUtil.getBufferedImage(imageFile);
               ByteArrayOutputStream baos = new ByteArrayOutputStream();
               ImageIO.write(originalImage, type, baos);
               baos.flush();
               imageInByte = baos.toByteArray();
               baos.close();
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return imageInByte;
   }

   public static String getUserProfilePhotoFromAD(HttpServletRequest request) throws Exception {
      try {
         HttpSession session = request.getSession();
         Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
         JSONObject layoutDetails = (JSONObject)aaaDetails.get("LAYOUTDETAILS");
         if (layoutDetails == null) {
            return null;
         } else {
            JSONObject jSONObj = layoutDetails.getJSONObject("nonCustomFields");
            String jpegPhotoAttrib = Integer.toString(1957);
            boolean isJPEGPhoto = jSONObj.has(jpegPhotoAttrib);
            String photoAttrib = isJPEGPhoto && jSONObj.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto";
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            Properties userProps = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = (String)userProps.get("LOGIN_DOMAIN_NAME");
            String loginName = (String)userProps.get("LOGIN_NAME");
            Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
            domainName = properties.getProperty("DOMAIN_NAME");
            ArrayList attrList = new ArrayList();
            attrList.add("objectGUID");
            attrList.add("distinguishedName");
            Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
            String userObjGuid = (String)((ArrayList)userDetails.get("objectGUID")).get(0);
            String distinguishedName = (String)((ArrayList)userDetails.get("distinguishedName")).get(0);
            PhotoUpload.createPhoto(userObjGuid, distinguishedName, domainName, 1L, photoAttrib);
            return userObjGuid;
         }
      } catch (Exception var17) {
         var17.printStackTrace();
         return null;
      }
   }

   public static byte[] getRawMobImage(HttpServletRequest request) {
      new Hashtable();
      byte[] imageInByte = null;

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Hashtable hash = getPageProps(request);
         String mobLogoPath = MobileUtil.getMobLogoPath();
         if (mobLogoPath == null || mobLogoPath.equals("")) {
            mobLogoPath = (String)hash.get("LOGO_PATH");
         }

         String path = System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp" + File.separator + mobLogoPath;
         String type = path.substring(path.lastIndexOf(".") + 1);
         File logoImgFile = new File(path);
         if (logoImgFile.exists()) {
            BufferedImage originalImage = com.manageengine.adssp.server.util.file.ImageUtil.getBufferedImage(logoImgFile);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(originalImage, type, baos);
            baos.flush();
            imageInByte = baos.toByteArray();
            baos.close();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return imageInByte;
   }
}
