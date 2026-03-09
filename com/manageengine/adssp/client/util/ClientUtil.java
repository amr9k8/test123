package com.manageengine.adssp.client.util;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class ClientUtil {
   private static final String CUSTOM_LAYOUT_TEXT_FILE = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator
      + "html"
      + File.separator
      + "CustomLayOut.txt";

   public static UploadedFileItem getUploadedItemFromRequest(HttpServletRequest request, String paramName) throws IAMSecurityException {
      UploadedFileItem uploadedFileItem = null;

      try {
         Properties statusProps = (Properties)request.getAttribute("statusProps");
         if (statusProps != null) {
            throw new IAMSecurityException((String)statusProps.get("STATUS_MESSAGE"));
         }

         uploadedFileItem = ((SecurityRequestWrapper)request).getMultipartParameter(paramName);
      } catch (IAMSecurityException var4) {
         throw new IAMSecurityException(var4.getMessage());
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return uploadedFileItem;
   }

   public static File getFileFromRequest(HttpServletRequest request, String paramName) throws IAMSecurityException {
      File file = null;

      try {
         UploadedFileItem item = getUploadedItemFromRequest(request, paramName);
         if (item != null) {
            file = item.getUploadedFile();
         }
      } catch (IAMSecurityException var4) {
         throw var4;
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return file;
   }

   public static String getUploadedFileName(HttpServletRequest request, String paramName) throws IAMSecurityException {
      String fileName = null;

      try {
         UploadedFileItem item = getUploadedItemFromRequest(request, paramName);
         if (item != null) {
            fileName = item.getFileName();
         }
      } catch (IAMSecurityException var4) {
         throw var4;
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return fileName;
   }

   public static String readCustomLayoutText(String layoutTagName, HttpServletRequest request) {
      String customLayoutText = "";

      try {
         customLayoutText = readMarkupContent(CUSTOM_LAYOUT_TEXT_FILE, layoutTagName, request);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return customLayoutText;
   }

   public static String readMarkupContent(String filePath, String tagName, HttpServletRequest request) {
      String content = null;

      try {
         String fileContent = FileUtil.getFileContent(filePath, tagName);
         if (fileContent != null) {
            content = HtmlUtil.replaceResourceBundle(
               fileContent, request != null ? ResourceBundleMgr.getInstance().getBundle(request) : ResourceBundleMgr.getInstance().getBundle()
            );
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return content;
   }
}
