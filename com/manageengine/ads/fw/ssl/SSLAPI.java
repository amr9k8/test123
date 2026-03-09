package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.security.cert.CertificateException;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.util.encoders.DecoderException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SSLAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   static ThreadLocal<String> generatedP12File = new ThreadLocal<>();
   static ThreadLocal<String> generatedP12FilePassword = new ThreadLocal<>();
   static ThreadLocal<String> primaryCertCN = new ThreadLocal<>();
   static ThreadLocal<JSONArray> sanNames = new ThreadLocal<>();
   public static int portNo;
   private static volatile SSLAPI instance = null;

   public static SSLAPI getInstance() {
      if (instance == null) {
         synchronized (SSLAPI.class) {
            if (instance == null) {
               instance = new SSLAPI();
            }
         }
      }

      return instance;
   }

   public String generateCSR(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         new SSLGenerationTool().createCSR(getSSLSettings(request));
         request.getSession().setAttribute("CSR_FILE_NAME", request.getParameter("COMMON_NAME").replace("*", "_") + ".csr");
         status.put("sSTATUS", "ads.admin.ssl_tool.csr_generation_success");
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         status.put("eSTATUS", rb.getString("ads.admin.ssl_tool.csr_generation_failed"));
      }

      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   private static JSONObject getSSLSettings(HttpServletRequest request) {
      JSONObject sslSettings = new JSONObject();

      try {
         String cn = request.getParameter("COMMON_NAME");
         sslSettings.put("COMMON_NAME", cn);
         sslSettings.put("OU", request.getParameter("ORGANIZATION_UNIT"));
         sslSettings.put("ORGANIZATION", request.getParameter("ORGANIZATION"));
         sslSettings.put("LOCALITY", request.getParameter("CITY"));
         sslSettings.put("STATE", request.getParameter("STATE"));
         sslSettings.put("COUNTRY_CODE", request.getParameter("COUNTRY_CODE"));
         sslSettings.put("PASSWORD", request.getParameter("PASSWORD"));
         String pkl = request.getParameter("PUBLIC_KEY_LENGTH");
         sslSettings.put("KEY_LENGTH", pkl != null ? pkl : 2048);
         String sanNames = request.getParameter("SAN_NAMES");
         sslSettings.put("SAN_NAMES", sanNames != null && !Objects.equals(sanNames, "") ? sanNames : cn);
         String alg = request.getParameter("SIGN_ALG");
         sslSettings.put("SIGN_ALG", alg != null ? alg : "RSA");
         String validity = request.getParameter("VALIDITY");
         sslSettings.put("VALIDITY", validity != null ? validity : 90);
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return sslSettings;
   }

   public String applySelfSignedCertificate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONArray statusArr = new JSONArray();
      JSONObject responseJSON = new JSONObject();

      try {
         new SSLGenerationTool().applySelfSignedCertificate(getSSLSettings(request));
         if (request.getParameter("PRODUCTS") != null) {
            request.getParameter("PRODUCTS").split(",");
         } else {
            String[] var10000 = new String[]{CommonUtil.getProductId().toString()};
         }

         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         portNo = request.getServerPort();
         new SSLHandler().applyCertificate(requestParams, statusArr);
         responseJSON.put("CERT_APPLY_STATUS", statusArr);
         String sslPort = new XMLHandler("server.xml").getConnectionSettings().optString("HTTPS");
         responseJSON.put("SSL_PORT", sslPort);
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
         responseJSON.put("eSTATUS", rb.getString("ads.admin.ssl_tool.apply_selfsigned_certificate_falied"));
      }

      CommonUtil.setResponseText(response, responseJSON.toString());
      return null;
   }

   public String downloadCSR(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String filename = (String)request.getSession().getAttribute("CSR_FILE_NAME");
      if (filename != null) {
         response.setContentType("text/html");
         response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
         PrintWriter out = response.getWriter();

         int i;
         try (FileInputStream fileInputStream = new FileInputStream(
               SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + filename
            )) {
            while ((i = fileInputStream.read()) != -1) {
               out.write(i);
            }
         }

         out.close();
         SSLHandler.addMETrackEntry("CSR_DOWNLOAD_COUNT");
      }

      return null;
   }

   public String addNewCertificate(HttpServletRequest request, HttpServletResponse response) {
      try {
         List requestItem = null;
         JSONObject requestParams = null;
         JSONObject uploadedFiles = new JSONObject();
         requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         String type = requestParams.getJSONObject("REQUEST_PARAMS").optString("UPLOAD_TYPE");
         switch (type) {
            case "ZIP":
               JSONObject uploadedFile = requestParams.has("REQUEST_ITEMS")
                  ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "ZIP")
                  : FileUtil.getFileFromRequest(request, "ZIP");
               uploadedFiles.put("ZIP", uploadedFile);
               break;
            case "CERT_FILE":
               JSONArray ca = requestParams.has("REQUEST_ITEMS")
                  ? FileUtil.getFilesFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "CA_FILES")
                  : FileUtil.getFilesFromRequest(request, "CA_FILES");
               JSONObject certFile = requestParams.has("REQUEST_ITEMS")
                  ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "CERT_FILE")
                  : FileUtil.getFileFromRequest(request, "CERT_FILE");
               uploadedFiles.put("CA_FILES", ca);
               uploadedFiles.put("CERT_FILE", certFile);
         }

         return this.addNewCertificate(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), uploadedFiles);
      } catch (Exception var11) {
         var11.printStackTrace();
         return null;
      }
   }

   public String addNewCertificate(HttpServletRequest request, HttpServletResponse response, JSONObject requestparams, JSONObject uploadedFiles) throws IOException, JSONException {
      JSONArray statusArr = new JSONArray();
      JSONObject responseJSON = new JSONObject();
      FileOutputStream fOut = null;
      String type = null;
      boolean isMultipartServletRequest = false;
      List items = null;

      try {
         type = requestparams.optString("UPLOAD_TYPE", null);
         SSLCertificationTool.initCertDirectory();
         label201:
         switch (type) {
            case "ZIP":
               JSONObject uploadedFile = uploadedFiles.getJSONObject("ZIP");
               File zipFile = (File)uploadedFile.get("FILE");
               String fileName = uploadedFile.optString("FILE_NAME", null);
               boolean isValidfileExtension = com.manageengine.ads.fw.common.util.FileUtil.validateZipFileExtension(fileName, 1048576L);
               if (isValidfileExtension) {
                  fOut = new FileOutputStream(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName);
                  fOut.write(Files.readAllBytes(zipFile.toPath()));
                  fOut.close();
                  SSLCertificationTool.HandleZIPUpload(
                     new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName),
                     requestparams.optString("ZIP_PASSWORD", null)
                  );
               }
               break;
            case "CERT_FILE":
               boolean validfileExtensionFlag = true;
               JSONArray ca = uploadedFiles.getJSONArray("CA_FILES");
               JSONObject certFile = uploadedFiles.getJSONObject("CERT_FILE");
               File[] caFiles = new File[ca.length()];
               int i = 0;

               while (true) {
                  if (i < ca.length()) {
                     JSONObject fileObj = ca.getJSONObject(i);
                     caFiles[i] = (File)fileObj.get("FILE");
                     String fileName = fileObj.getString("FILE_NAME");
                     if (com.manageengine.ads.fw.common.util.FileUtil.validateFileExtension(
                        fileName, "CA_FILES", "caCertificate", 5000L, new String[]{"cer", "crt", "p7b", "der"}
                     )) {
                        i++;
                        continue;
                     }

                     validfileExtensionFlag = false;
                  }

                  if (!validfileExtensionFlag) {
                     throw new Exception("00006022");
                  }

                  String fileName = certFile.optString("FILE_NAME", null);
                  boolean isValidfileExtension = com.manageengine.ads.fw.common.util.FileUtil.validateFileExtension(
                     fileName, "CERT_FILE", "certificate", 5000L, SSLConstants.ALLOWED_CERTIFICATE_TYPES, null, "^[a-zA-Z0-9.\\-_ ()@]{0,255}$"
                  );
                  if (!isValidfileExtension) {
                     throw new Exception("00006022");
                  }

                  File cert = new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName);
                  FileUtils.copyFile((File)certFile.get("FILE"), cert);

                  try {
                     SSLCertificationTool.handleCertFile(
                        cert, caFiles, FilenameUtils.getExtension(fileName).toLowerCase(), requestparams.optString("CERT_PASSWORD", null)
                     );
                     break label201;
                  } finally {
                     FileUtils.deleteQuietly(cert);
                  }
               }
            case "CERT_CONTENT":
               SSLCertificationTool.handleRawCertData(request.getParameter("CERT_CONTENT"), requestparams.optString("KEY_PASS_PHRASE", null));
               break;
            default:
               throw new IllegalArgumentException();
         }

         portNo = request.getServerPort();
         new SSLHandler().applyCertificate(requestparams, statusArr);
         responseJSON.put("CERT_APPLY_STATUS", statusArr);
         String sslPort = new XMLHandler("server.xml").getConnectionSettings().optString("HTTPS");
         responseJSON.put("SSL_PORT", sslPort);
         SSLHandler.addMETrackEntry(type + "_UPLOAD_COUNT");
      } catch (PEMException | DecoderException | CertificateException var44) {
         out.log(Level.INFO, " ", (Throwable)var44);
         responseJSON.put("eSTATUS", SSLErrorHandler.getErrorObject("00006006").optString("STATUS_MESSAGE", null));
      } catch (IllegalArgumentException var45) {
         out.log(Level.INFO, " ", (Throwable)var45);
         responseJSON.put("eSTATUS", SSLErrorHandler.getErrorObject("00006019").optString("STATUS_MESSAGE", null));
      } catch (FileNotFoundException var46) {
         out.log(Level.INFO, " ", (Throwable)var46);
         responseJSON.put("eSTATUS", SSLErrorHandler.getErrorObject("00006030").optString("STATUS_MESSAGE", null));
      } catch (Exception var47) {
         out.log(Level.INFO, " ", (Throwable)var47);
         responseJSON.put("eSTATUS", SSLErrorHandler.getErrorObject(var47.getMessage()).optString("STATUS_MESSAGE", null));
      } finally {
         try {
            if (fOut != null) {
               fOut.close();
            }
         } catch (Exception var42) {
            out.log(Level.INFO, " ", (Throwable)var42);
         }
      }

      CommonUtil.setResponseText(response, responseJSON.toString());
      return null;
   }

   public String applyCertificate(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject status = new JSONObject();
      portNo = request.getServerPort();

      try {
         JSONArray sanNames = new JSONArray(new String(Base64.decodeBase64(request.getParameter("SAN_NAMES"))));
         String primaryCertCN = new String(Base64.decodeBase64(request.getParameter("PRIMARY_CN")));
         status = SSLHandler.applyCertificate(request, primaryCertCN, sanNames);
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
         status.put("eSTATUS", SSLErrorHandler.getErrorObject(var6.getMessage()).optString("STATUS_MESSAGE", null));
      }

      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   public String getSSLToolSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException, IOException {
      JSONObject settings = new JSONObject();
      settings.put("products", SSLHandler.getSSLToolSettings());
      CommonUtil.setResponseText(response, settings.toString());
      return null;
   }

   public String restartProduct(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long productId = Long.valueOf(request.getParameter("PRODUCT_ID"));
      boolean isRequestFromParentProduct = Boolean.valueOf(request.getParameter("FROM_PARENT_PRODUCT"));
      CommonUtil.setResponseText(response, SSLHandler.restartProduct(productId, isRequestFromParentProduct).toString());
      return null;
   }
}
