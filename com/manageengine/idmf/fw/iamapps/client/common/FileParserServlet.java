package com.manageengine.idmf.fw.iamapps.client.common;

import com.google.api.client.repackaged.org.apache.commons.codec.binary.Base64;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class FileParserServlet {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private static volatile FileParserServlet instance = null;

   public static FileParserServlet getInstance() {
      if (instance == null) {
         synchronized (FileParserServlet.class) {
            if (instance == null) {
               instance = new FileParserServlet();
            }
         }
      }

      return instance;
   }

   public void fileDownload(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         String text = request.getParameter("TEXT");
         String fileName = request.getParameter("FILE_NAME");
         byte[] byteArr = text.getBytes();
         response.setContentType("application/octet-stream");
         response.setContentLength(byteArr.length);
         response.setHeader("Content-Disposition", "attachment;filename=\"" + fileName + "\"");
         bos.write(byteArr);
         bos.flush();
         response.flushBuffer();
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var11);
      } finally {
         outStream.close();
         bos.close();
      }
   }

   public void renderFile(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObj = new JSONObject();
         String renderFileType = request.getParameter("RENDER_FILE_TYPE");
         String fileParamName = request.getParameter("RENDER_FILE_PARAM_NAME");
         JSONObject jobj = FileUtil.getFileFromRequest(request, fileParamName);
         File file = (File)jobj.get("FILE");
         if (file != null) {
            if ("IMAGE".equals(renderFileType)) {
               URLConnection connection = file.toURL().openConnection();
               String contentType = connection.getContentType();
               if (contentType != null && contentType.toLowerCase().startsWith("image")) {
                  String encodeImg = "";
                  InputStream fis = new FileInputStream(file);
                  byte[] imgByte = IOUtils.toByteArray(fis);
                  byte[] encodedImage = Base64.encodeBase64(imgByte);
                  encodeImg = new String(encodedImage);
                  encodeImg = "data:" + contentType + ";base64," + encodeImg;
                  responseObj.put("value", encodeImg);
               }
            } else if ("TEXT".equals(renderFileType)) {
               String str = FileUtil.getFileContent(file, null);
               str = str.replaceAll("<", "&lt;");
               str = str.replaceAll(">", "&gt;");
               str = str.replaceAll("\"", "&quot;");
               str = str.replaceAll("'", "&#39;");
               str = str.replaceAll("&", "&amp;");
               responseObj.put("value", str);
            }
         } else {
            responseObj.put("eSTATUS", "error");
         }

         CommonUtil.setResponseText(response, responseObj.toString());
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
      }
   }
}
