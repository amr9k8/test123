package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.ssl.SSLCertificationTool;
import com.manageengine.ads.fw.ssl.SSLConstants;
import com.manageengine.ads.fw.ssl.SSLErrorHandler;
import com.manageengine.ads.fw.ssl.SSLGenerationTool;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.security.cert.CertificateException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.x500.X500Principal;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.util.encoders.DecoderException;
import org.json.JSONArray;
import org.json.JSONObject;
import sun.security.x509.X500Name;

public class SSLToolServlet extends HttpServlet {
   private static Logger logger = Logger.getLogger(SSLToolServlet.class.getName());
   private static volatile SSLToolServlet instance = null;

   public static SSLToolServlet getInstance() {
      if (instance == null) {
         synchronized (SSLToolServlet.class) {
            if (instance == null) {
               instance = new SSLToolServlet();
            }
         }
      }

      return instance;
   }

   private SSLToolServlet() {
   }

   public void generateCSR(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String cn = request.getParameter("COMMON_NAME");
         if (StringUtil.isFilePath(cn)) {
            throw new ADSSPException("ads.admin.ssl_tool.alert_invalid_cn");
         }

         new SSLGenerationTool().createCSR(SSLHandler.getSSLSettings(request));
         String csrFileName = request.getParameter("COMMON_NAME").replace("*", "_") + ".csr";
         request.getSession().setAttribute("CSR_FILE_NAME", csrFileName);
         status.put("sSTATUS", "ads.admin.ssl_tool.csr_generation_success");
         status.put("TROUBLESHOOT_ACTION", new JSONArray(new Object[]{"openCert"}));
         status.put("TROUBLESHOOT_TEXT", new JSONArray(new Object[]{rb.getString("ads.admin.ssl_tool.download_here")}));
         status.put("TROUBLESHOOT_ACTION_PARAMS", new JSONArray(new Object[]{csrFileName}));
         status.put(
            "CSR_CONTENT",
            FileUtil.getFileContent(
               SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + csrFileName, null, System.lineSeparator()
            )
         );
         status.put("AUTO_CLOSE", false);
      } catch (ADSSPException var7) {
         status.put("eSTATUS", rb.getString(var7.getMessage()));
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
         status.put("eSTATUS", rb.getString("ads.admin.ssl_tool.csr_generation_failed"));
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void applySelfSignedCertificate(HttpServletRequest request, HttpServletResponse servletResponse) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONArray statusArr = new JSONArray();
      JSONObject response = new JSONObject();

      try {
         X500Name x500NameCA = new X500Name(CommonUtil.getProductName(), "ManageEngineCA", "ManageEngine Zoho Corporation", "Pleasanton", "CA", "US");
         XMLHandler serverXML = new XMLHandler("server.xml");
         JSONObject connectionDetails = serverXML.getConnectionDetails();
         Boolean isSSLEnabledAlready = connectionDetails.optBoolean("IS_SSL_ENABLED");
         X500Principal CAPrincipal = new X500Principal(x500NameCA.getName());
         new SSLGenerationTool().applySelfSignedCertificateWithCA(SSLHandler.getSSLSettings(request), CAPrincipal);
         JSONObject requestParams = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestParams);
         new SSLHandler().applyCertificate(requestParams, statusArr);
         String sStatus = statusArr.getJSONObject(0).optString("sSTATUS", null);
         if (sStatus.equalsIgnoreCase("ads.ssl_tool.message.applyCertificate.success")) {
            ADSSPPersUtil.updateSyMParameter("SSL", "true");
            this.updateConfidential();
         }

         response.put("sSTATUS", sStatus);
         response.put("showAccessURLLink", !isSSLEnabledAlready);
      } catch (Exception var13) {
         logger.log(Level.INFO, " ", (Throwable)var13);
         response.put("eSTATUS", rb.getString("ads.admin.ssl_tool.apply_selfsigned_certificate_falied"));
      }

      CommonUtil.setResponseJSON(servletResponse, response.toString());
   }

   public void addNewCertificate(HttpServletRequest request, HttpServletResponse servletResponse) throws Exception {
      JSONArray statusArr = new JSONArray();
      JSONObject response = new JSONObject();
      FileOutputStream fOut = null;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         JSONObject connectionDetails = serverXML.getConnectionDetails();
         Boolean isSSLEnabledAlready = connectionDetails.optBoolean("IS_SSL_ENABLED");
         SSLCertificationTool.initCertDirectory();
         File file = ClientUtil.getFileFromRequest(request, "certFile");
         String fileName = ClientUtil.getUploadedFileName(request, "certFile");
         if (FilenameUtils.getExtension(fileName).equalsIgnoreCase("zip")) {
            fOut = new FileOutputStream(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName);
            fOut.write(Files.readAllBytes(file.toPath()));
            fOut.close();
            SSLCertificationTool.HandleZIPUpload(
               new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName),
               request.getParameter("certPassword")
            );
         } else {
            File cert = new File(SSLConstants.SERVER_HOME + File.separator + SSLConstants.DEFAULT_CERTIFICATE_DIR + File.separator + fileName);
            FileUtils.copyFile(file, cert);

            try {
               SSLCertificationTool.handleCertFile(cert, new File[0], FilenameUtils.getExtension(fileName).toLowerCase(), request.getParameter("certPassword"));
            } finally {
               FileUtils.deleteQuietly(cert);
            }
         }

         JSONObject requestParams = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestParams);
         new SSLHandler().applyCertificate(requestParams, statusArr);
         String sStatus = statusArr.getJSONObject(0).optString("sSTATUS", null);
         if (sStatus.equalsIgnoreCase("ads.ssl_tool.message.applyCertificate.success")) {
            ADSSPPersUtil.updateSyMParameter("SSL", "true");
            this.updateConfidential();
         }

         response.put("sSTATUS", sStatus);
         response.put("showAccessURLLink", !isSSLEnabledAlready);
      } catch (PEMException | DecoderException | CertificateException var28) {
         logger.log(Level.INFO, " ", (Throwable)var28);
         response.put("eSTATUS", rb.getString(SSLErrorHandler.getErrorObject("00006006").optString("STATUS_MESSAGE", null)));
      } catch (IllegalArgumentException var29) {
         logger.log(Level.INFO, " ", (Throwable)var29);
         response.put("eSTATUS", rb.getString(SSLErrorHandler.getErrorObject("00006019").optString("STATUS_MESSAGE", null)));
      } catch (FileNotFoundException var30) {
         logger.log(Level.INFO, " ", (Throwable)var30);
         response.put("eSTATUS", rb.getString(SSLErrorHandler.getErrorObject("00006030").optString("STATUS_MESSAGE", null)));
      } catch (Exception var31) {
         logger.log(Level.INFO, " ", (Throwable)var31);
         response.put("eSTATUS", rb.getString(SSLErrorHandler.getErrorObject(var31.getMessage()).optString("STATUS_MESSAGE", null)));
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(new Object[]{fOut});
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, servletResponse, response);
   }

   public void restartProduct(HttpServletRequest request, HttpServletResponse response) throws Exception {
      CommonUtil.setResponseJSON(response, SSLHandler.restartProduct(null, true).toString());
   }

   public void updateConfidential() {
      try {
         XMLHandler webXML = new XMLHandler("webapps" + File.separator + "adssp" + File.separator + "WEB-INF", "web.xml");
         webXML.updateConfidential(true);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception is updateConfidential method :: " + var2.getMessage(), (Throwable)var2);
      }
   }
}
