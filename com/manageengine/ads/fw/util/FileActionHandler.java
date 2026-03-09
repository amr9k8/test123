package com.manageengine.ads.fw.util;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.List;
import javax.servlet.ServletRequest;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.FilenameUtils;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.DynaActionForm;
import org.apache.struts.upload.FormFile;
import org.apache.struts.upload.MultipartRequestWrapper;
import org.json.JSONArray;
import org.json.JSONObject;

public class FileActionHandler {
   public static JSONObject getFileFromRequest(HttpServletRequest httpServletRequest, ActionForm actionform, String paramName) {
      JSONObject json = new JSONObject();
      File file = null;
      String fileName = null;
      Long fileSize = null;
      FormFile formFile = null;

      try {
         if (actionform != null) {
            DynaActionForm form = (DynaActionForm)actionform;
            formFile = (FormFile)form.get(paramName);
         }

         if (formFile != null && formFile.getFileName() != null && !formFile.getFileName().equals("")) {
            fileName = formFile.getFileName();
            FileOutputStream fout = null;

            try {
               InputStream fileInput = formFile.getInputStream();
               byte[] fileByte = new byte[fileInput.available()];
               fileInput.read(fileByte);
               fileName = FilenameUtils.getName(fileName);
               String tempFileName = com.manageengine.ads.fw.common.util.CommonUtil.getTempFileName();
               String tempFilePath = com.manageengine.ads.fw.common.util.CommonUtil.getTempDir() + File.separator + tempFileName;
               file = new File(tempFilePath);
               fout = new FileOutputStream(file);
               fout.write(fileByte);
               com.manageengine.ads.fw.onpremise.util.FileUtil.setTempFileNameInRequest(httpServletRequest, tempFileName);
            } catch (Exception var21) {
               throw var21;
            } finally {
               try {
                  if (fout != null) {
                     fout.close();
                  }
               } catch (Exception var20) {
                  var20.printStackTrace();
               }
            }
         } else {
            if (ServletRequestHandler.isInstanceOfSecurityWrapper(httpServletRequest)) {
               return com.manageengine.ads.fw.onpremise.util.FileUtil.getFileFromRequest(httpServletRequest, paramName);
            }

            MultipartRequestWrapper multiRequest = (MultipartRequestWrapper)httpServletRequest;
            Method reqMethod = Class.forName("org.apache.struts.upload.MultipartRequestWrapper").getMethod("getRequest");
            ServletRequest secrequest = (ServletRequest)reqMethod.invoke(multiRequest);
            UploadedFileItem item = ((SecurityRequestWrapper)secrequest).getMultipartParameter(paramName);
            if (item != null) {
               file = item.getUploadedFile();
               fileName = item.getFileName();
               fileSize = item.getFileSize();
            }
         }

         json.put("FILE", file);
         json.put("FILE_NAME", fileName);
         json.put("FILE_SIZE", fileSize);
      } catch (Exception var23) {
         var23.printStackTrace();
      }

      return json;
   }

   public static JSONArray getFilesFromRequest(HttpServletRequest request, String paramName) {
      JSONArray files = new JSONArray();

      try {
         if (ServletRequestHandler.isInstanceOfSecurityWrapper(request)) {
            return com.manageengine.ads.fw.onpremise.util.FileUtil.getFilesFromRequest(request, paramName);
         }

         Method reqMethod = Class.forName("org.apache.struts.upload.MultipartRequestWrapper").getMethod("getRequest");
         ServletRequest secRequest = (ServletRequest)reqMethod.invoke((MultipartRequestWrapper)request);
         List<UploadedFileItem> item = ((SecurityRequestWrapper)secRequest).getMultipartParameters(paramName);

         for (int i = 0; i < item.size(); i++) {
            UploadedFileItem uploadedFile = item.get(i);
            if (uploadedFile != null) {
               JSONObject file = new JSONObject();
               file.put("FILE", uploadedFile.getUploadedFile());
               file.put("FILE_NAME", uploadedFile.getFileName());
               file.put("FILE_SIZE", uploadedFile.getFileSize());
               files.put(file);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return files;
   }
}
