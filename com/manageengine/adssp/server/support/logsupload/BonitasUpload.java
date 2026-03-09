package com.manageengine.adssp.server.support.logsupload;

import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;

public class BonitasUpload {
   private static final Logger LOGGER = Logger.getLogger(BonitasUpload.class.getName());
   private static String uploadUrl = "https://bonitas.zohocorp.com/upload_file/";
   public static String readMeUrl = "https://bonitas.zohocorp.com/readme/";
   public static String uploadStatusAPI = "https://bonitas.zohocorp.com/zipUploads/";
   private static byte[] buffer = new byte[1024];

   public static synchronized String uploadFilesToBonitas(
      String fromAddress, String toAddress, String filePath, String messageContent, String tokenId, Boolean informCustomer
   ) {
      DataOutputStream out = null;
      BufferedInputStream in = null;
      ByteArrayOutputStream bos = null;
      String logsURL = null;

      String var23;
      try {
         HttpURLConnection conn = ADSURLConnection.openADSURLConnection(LogsUploadUtil.dbBonitasUrl != null ? LogsUploadUtil.dbBonitasUrl : uploadUrl);
         String boundary = "---------------------------7d226f700d0";
         conn.setRequestProperty("Content-type", "multipart/form-data; boundary=" + boundary);
         conn.setRequestProperty("Cache-Control", "no-cache");
         conn.setChunkedStreamingMode(1024);
         out = new DataOutputStream(conn.getOutputStream());
         out.writeBytes("--" + boundary + "\r\n");
         writeParam("fromAddress", fromAddress, out, boundary);
         writeParam("toAddress", toAddress, out, boundary);
         writeParam("todo", "upload", out, boundary);
         writeParam("userMessage", messageContent, out, boundary);
         writeFile("uploadfile", filePath, out, boundary);
         if (tokenId != null) {
            writeParam("ticketId", tokenId, out, boundary);
         }

         writeParam("informcustomer", informCustomer ? "yes" : "no", out, boundary);
         out.flush();
         InputStream stream = conn.getInputStream();
         in = new BufferedInputStream(stream);
         bos = new ByteArrayOutputStream();
         BufferedReader br = new BufferedReader(new InputStreamReader(in));
         String inputLine = "";

         while ((inputLine = br.readLine()) != null) {
            if (inputLine.contains("Uploaded Successfully --->>>")) {
               String[] urlSplit = inputLine.split("Uploaded Successfully --->>> ");
               return uploadStatusAPI + urlSplit[1];
            }
         }

         var23 = logsURL;
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occured in customerLogsAutoUpload " + var20.getMessage(), (Throwable)var20);
         return logsURL;
      } finally {
         IOUtils.closeQuietly(out);
         IOUtils.closeQuietly(in);
         IOUtils.closeQuietly(bos);
      }

      return var23;
   }

   private static void writeParam(String name, String value, DataOutputStream out, String boundary) {
      try {
         out.writeBytes("content-disposition: form-data; name=\"" + name + "\"\r\n\r\n");
         out.writeBytes(value);
         out.writeBytes("\r\n--" + boundary + "\r\n");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured in writeParam " + var5.getMessage(), (Throwable)var5);
      }
   }

   private static void writeFile(String name, String filePath, DataOutputStream out, String boundary) {
      FileInputStream fis = null;
      BufferedInputStream bis = null;

      try {
         out.writeBytes("content-disposition: form-data; name=\"" + name + "\"; filename=\"" + filePath + "\"\r\n");
         out.writeBytes("content-type: application/octet-stream\r\n\r\n");
         fis = new FileInputStream(filePath);
         bis = new BufferedInputStream(fis);

         while (true) {
            synchronized (buffer) {
               int amountRead = bis.read(buffer);
               if (amountRead == -1) {
                  break;
               }

               out.write(buffer, 0, amountRead);
            }
         }

         out.writeBytes("\r\n--" + boundary + "\r\n");
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred in writeFile " + var14.getMessage(), (Throwable)var14);
      } finally {
         IOUtils.closeQuietly(fis);
         IOUtils.closeQuietly(bis);
      }
   }

   public static boolean checkUploadAccess() {
      DataOutputStream out = null;

      boolean status;
      try {
         HttpURLConnection conn = ADSURLConnection.openADSURLConnection(uploadUrl);
         String boundary = "---------------------------7d226f700d0";
         conn.setRequestProperty("Content-type", "multipart/form-data; boundary=" + boundary);
         conn.setRequestProperty("Cache-Control", "no-cache");
         out = new DataOutputStream(conn.getOutputStream());
         status = out != null;
      } catch (UnknownHostException var8) {
         LOGGER.log(Level.SEVERE, "No access for uploading file" + var8.getMessage(), (Throwable)var8);
         status = false;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Unable to create connection to for uploading support file" + var9.getMessage(), (Throwable)var9);
         status = false;
      } finally {
         IOUtils.closeQuietly(out);
      }

      return status;
   }
}
