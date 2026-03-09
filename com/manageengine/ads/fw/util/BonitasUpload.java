package com.manageengine.ads.fw.util;

import com.me.tools.zcutil.ZCUtil;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;

public class BonitasUpload {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String url = "https://bonitas.zohocorp.com/upload_file/";
   private static byte[] buffer = new byte[1024];

   public static synchronized String uploadFilesToBonitas(String fromAddress, String toAddress, String filePath, String messageContent, Boolean informCustomer) {
      return uploadFilesToBonitas(fromAddress, toAddress, filePath, messageContent, informCustomer, null, null);
   }

   public static synchronized String uploadFilesToBonitas(
      String fromAddress, String toAddress, String filePath, String messageContent, Boolean informCustomer, String ticketId, String productName
   ) {
      DataOutputStream out = null;
      BufferedInputStream in = null;
      ByteArrayOutputStream bos = null;
      String logsURL = null;

      String servlet;
      try {
         String supportMailId = CommonUtil.getProductParamValue("CUSTOMER_SUPPORT_MAIL_ID");
         if ((toAddress == null || toAddress.equals("")) && supportMailId != null) {
            toAddress = supportMailId;
         }

         URL servletx = new URL(url);
         HttpURLConnection conn = (HttpURLConnection)servletx.openConnection();
         conn.setDoOutput(true);
         conn.setDoInput(true);
         conn.setUseCaches(false);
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
         if (ticketId != null) {
            writeParam("ticketid", ticketId, out, boundary);
         }

         if (productName != null) {
            writeParam("product", productName, out, boundary);
         }

         writeFile("uploadfile", filePath, out, boundary);
         writeParam("informcustomer", informCustomer ? "yes" : "no", out, boundary);
         out.flush();
         InputStream stream = conn.getInputStream();
         in = new BufferedInputStream(stream);
         bos = new ByteArrayOutputStream();
         BufferedReader br = new BufferedReader(new InputStreamReader(in));
         String inputLine = "";

         do {
            if ((inputLine = br.readLine()) == null) {
               return logsURL;
            }
         } while (!inputLine.contains("Uploaded Successfully --->>>"));

         String[] urlSplit = inputLine.split("Uploaded Successfully --->>> ");
         logsURL = "https://bonitas.zohocorp.com/zipUploads/" + urlSplit[1];
         return logsURL;
      } catch (Exception var22) {
         logger.log(Level.INFO, "Exception occured in customerLogsAutoUpload " + var22.getMessage());
         servlet = logsURL;
      } finally {
         IOUtils.closeQuietly(out);
         IOUtils.closeQuietly(in);
         IOUtils.closeQuietly(bos);
      }

      return servlet;
   }

   private static void writeParam(String name, String value, DataOutputStream out, String boundary) {
      try {
         out.writeBytes("content-disposition: form-data; name=\"" + name + "\"\r\n\r\n");
         out.writeBytes(value);
         out.writeBytes("\r\n--" + boundary + "\r\n");
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occured in writeParam " + var5.getMessage());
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
         logger.log(Level.INFO, "Exception occured in writeFile " + var14.getMessage());
      } finally {
         IOUtils.closeQuietly(fis);
         IOUtils.closeQuietly(bis);
      }
   }

   public static boolean checkUploadAccess() {
      boolean status = true;
      DataOutputStream out = null;

      try {
         URL servlet = new URL(url);
         URLConnection conn = servlet.openConnection();
         conn.setDoOutput(true);
         conn.setDoInput(true);
         conn.setUseCaches(false);
         String boundary = "---------------------------7d226f700d0";
         conn.setRequestProperty("Content-type", "multipart/form-data; boundary=" + boundary);
         conn.setRequestProperty("Cache-Control", "no-cache");
         out = new DataOutputStream(conn.getOutputStream());
         logger.log(Level.INFO, "The output stream is : " + out);
         if (out != null) {
            status = true;
         } else {
            status = false;
         }
      } catch (UnknownHostException var9) {
         logger.log(Level.INFO, "No access for uploading file");
         status = false;
      } catch (Exception var10) {
         logger.log(Level.INFO, "Unable to create connection to for uploading support file" + var10.getMessage());
         status = false;
      } finally {
         IOUtils.closeQuietly(out);
      }

      return status;
   }

   public static String uploadAndGetBonitasURL(String fromAddress, String toAddress, String messageContent, Boolean informCustomer, String failedBuildNo) {
      String logURL = null;

      try {
         ZCUtil zcu = new ZCUtil();
         String custId = zcu.getCreatorId();
         if (custId != null) {
            String homeDir = System.getProperty("server.dir");
            String zipDir = homeDir + File.separator + "logs" + File.separator + "roboupdate";
            String buildNo = CommonUtil.getBuildNumber();
            String customerFileName = buildNo + "_" + failedBuildNo + "_logs.zip";
            String customerLogFile = zipDir + File.separator + customerFileName;
            File file = new File(customerLogFile);
            if (!file.exists() && checkUploadAccess()) {
               String logFile = CompressLogFiles.compress(homeDir, zipDir);
               if (logFile != null) {
                  File logFilePath = new File(zipDir + File.separator + logFile);
                  boolean renamed = logFilePath.renameTo(new File(customerLogFile));
                  if (!renamed) {
                     customerLogFile = zipDir + File.separator + logFile;
                  }

                  logURL = uploadFilesToBonitas(fromAddress, toAddress, customerLogFile, messageContent, informCustomer);
                  if (logURL == null) {
                     File deleteFile = new File(customerLogFile);
                     if (deleteFile.exists()) {
                        deleteFile.delete();
                     }
                  }
               }
            }
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "Exception in customerLogFileAutoUpload" + var18.getMessage());
      }

      return logURL;
   }

   public static boolean isLogsUploaded(Long failedBuildNumber) {
      String homeDir = System.getProperty("server.dir");
      String zipDir = homeDir + File.separator + "logs" + File.separator + "roboupdate";
      String buildNo = CommonUtil.getBuildNumber();
      String customerFileName = buildNo + "_" + failedBuildNumber + "_logs.zip";
      String customerLogFile = zipDir + File.separator + customerFileName;
      File file = new File(customerLogFile);
      return file.exists();
   }
}
