package com.zoho.waf.api.ma.client.icap;

import com.zoho.waf.api.ma.FileInput;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.api.ma.MalwareDetails;
import com.zoho.waf.api.ma.MalwareScanFailureInfo;
import com.zoho.waf.api.ma.client.AntiMalwareClient;
import com.zoho.waf.api.ma.error.MalwareException;
import com.zoho.waf.api.ma.error.MalwareScanErrorCode;
import com.zoho.waf.util.WAFCommonUtil;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ICAPVendorAV extends AntiMalwareClient {
   private static final Logger LOGGER = Logger.getLogger(ICAPVendorAV.class.getName());
   private static final String SCAN_ENGINE_NAME = "ICAP_SERVER";
   private transient IcapClient client;
   private final String host;
   private final int port;
   private final String service;
   private int readTimeout = 60000;
   private boolean isPreviewModeSupport;
   private Integer previewSize = -1;
   private boolean isAsyncScanMode;

   public ICAPVendorAV(String host, int port, String service, String vendor) {
      super("ICAP [" + vendor + "]");
      this.host = host;
      this.port = port;
      this.service = service;
   }

   public ICAPVendorAV(String host, int port, String service) {
      this(host, port, service, IcapAvConfiguration.Vendor.UNKNOWN_VENDOR.value());
   }

   public static ICAPVendorAV newInstance(IcapAvConfiguration icapConfig) throws MalwareException {
      String customService = icapConfig.getService();
      String host = icapConfig.getHost();
      int port = icapConfig.getPort();
      if (isValidHost(host) && isValidPort(port)) {
         ICAPVendorAV icapVendor = new ICAPVendorAV(host, port, customService, icapConfig.getVendorName().value());
         if (icapConfig.isPreviewModeSupported()) {
            icapVendor.setPreviewModeSupport(icapConfig.isPreviewModeSupported());
            icapVendor.setPreviewSize(icapConfig.getPreviewSize());
         }

         icapVendor.setReadTimeout(icapConfig.getReadTimeout());
         return icapVendor;
      } else {
         LOGGER.log(Level.SEVERE, "Ivalid Host - {0} or Port - {1} has been configured", new Object[]{icapConfig.getHost(), icapConfig.getPort()});
         throw new MalwareException(MalwareScanErrorCode.INVALID_AV_CONFIGURATION);
      }
   }

   protected static ICAPVendorAV newAsyncInstance(IcapAvConfiguration icapConfig) throws MalwareException {
      ICAPVendorAV asyncVendorAV = newInstance(icapConfig);
      asyncVendorAV.isAsyncScanMode = true;
      return asyncVendorAV;
   }

   protected static FileScanResult getAsyncScanInitiatedResult(ICAPVendorAV asyncVendorAV) {
      if (asyncVendorAV == null || asyncVendorAV.client == null) {
         throw new IllegalArgumentException("Invalid argument");
      } else if (!asyncVendorAV.isAsyncScanMode) {
         throw new IllegalStateException("Async mode not enabled for given IcapVendorAV");
      } else {
         FileScanResult result;
         try {
            result = handleIcapResponse(asyncVendorAV.client.getIcapResponse());
         } catch (Exception var3) {
            result = FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var3.getMessage());
         }

         return result;
      }
   }

   public boolean isAsyncScanModeEnabled() {
      return this.isAsyncScanMode;
   }

   private FileScanResult scanStream(InputStream inputStream, long fileSize) throws IOException, InterruptedException, IcapClientException {
      if (this.isPreviewModeSupport && this.previewSize != -1) {
         this.client.setStdPreviewSize(this.previewSize);
      }

      this.client.scanFile(inputStream, (int)fileSize);
      return handleIcapResponse(this.client.getIcapResponse());
   }

   private static FileScanResult handleIcapResponse(IcapResponse response) {
      if (response.getStatus().equals(IcapResponseStatus.OK)) {
         if (response.getHeader("X-Infection-Found") != null) {
            String malwareName = response.getHeader("X-Virus-ID");
            return FileScanResult.virusDetected(new MalwareDetails("ICAP_SERVER", malwareName));
         } else {
            return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.FILE_SIZE_LIMIT_EXCEED, "Response status is: " + response.toString());
         }
      } else {
         return response.getStatus().equals(IcapResponseStatus.NO_CONTENT)
            ? FileScanResult.completed()
            : FileScanResult.failed(
               MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, "Invalid response from ICAP server. Response Status is: " + response.toString()
            );
      }
   }

   private void setPreviewSize() throws IcapClientException, InterruptedException {
      this.previewSize = this.client.getStdPreviewSize();
      if (this.previewSize != null) {
         LOGGER.log(Level.INFO, "Preview Size set by automatically");
      } else {
         LOGGER.log(Level.INFO, "Preview Size not supported");
      }
   }

   public void setPreviewSize(Integer previewSize) {
      this.previewSize = previewSize;
   }

   public void setPreviewModeSupport(boolean isPreviewModeSupported) {
      this.isPreviewModeSupport = isPreviewModeSupported;
   }

   public void setReadTimeout(int timeout) {
      this.readTimeout = timeout;
   }

   public static boolean testIcapServer(String host, int port, String service) {
      ICAPVendorAV icapVendorAV = new ICAPVendorAV(host, port, service);

      boolean var8;
      label29: {
         try {
            FileScanResult fileScanResult = icapVendorAV.init();
            if (fileScanResult.status() == FileScanResult.Status.COMPLETED) {
               var8 = true;
               break label29;
            }

            var8 = false;
         } catch (Throwable var7) {
            try {
               icapVendorAV.close();
            } catch (Throwable var6) {
               var7.addSuppressed(var6);
            }

            throw var7;
         }

         icapVendorAV.close();
         return var8;
      }

      icapVendorAV.close();
      return var8;
   }

   @Override
   protected FileScanResult scanImpl(FileInput file) {
      try {
         return this.scanStream(file.getContent(), file.getFileLength());
      } catch (IcapClientException var3) {
         if (var3.getErrorCode() == IcapClientErrorCode.MALWARE_CONNECTION_FAILED) {
            return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.CONNECTION_FAILED, var3.getMessage());
         } else if (var3.getErrorCode() == IcapClientErrorCode.MALWARE_SCAN_TIME_OUT) {
            return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_SCAN_TIME_OUT, var3.getMessage());
         } else {
            return var3.getErrorCode() == IcapClientErrorCode.DEFAULT_PREVIEW_SIZE_EXCEEDED
               ? FileScanResult.failed(MalwareScanFailureInfo.FailedCause.DEFAULT_PREVIEW_SIZE_EXCEEDED, var3.getMessage())
               : FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var3.getMessage());
         }
      } catch (InterruptedException | IOException var4) {
         return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var4.getMessage());
      }
   }

   @Override
   protected FileScanResult init() {
      try {
         this.client = new IcapClient(this.host, this.port, this.service, this.isPreviewModeSupport);
         this.client.setResponseTimeOut(this.readTimeout);
         if (this.isPreviewModeSupport && this.previewSize == null) {
            this.setPreviewSize();
         }

         return FileScanResult.completed();
      } catch (IcapClientException var2) {
         if (var2.getErrorCode() != IcapClientErrorCode.MALWARE_CONNECTION_FAILED) {
            return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.CONNECTION_FAILED, var2.getMessage());
         } else {
            return var2.getErrorCode() != IcapClientErrorCode.MALWARE_SCAN_TIME_OUT
               ? FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_SCAN_TIME_OUT, var2.getMessage())
               : FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var2.getMessage());
         }
      } catch (ConnectException | UnknownHostException var3) {
         return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.CONNECTION_FAILED, var3.getMessage());
      } catch (Exception var4) {
         return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var4.getMessage());
      }
   }

   @Override
   protected void closeImpl() {
      if (this.client != null) {
         try {
            this.client.close();
         } catch (IOException var2) {
            LOGGER.log(Level.WARNING, "Channel close failed. Exception: {0}", var2.getMessage());
         }
      }
   }

   private static boolean isValidPort(int port) {
      return port >= 0;
   }

   private static boolean isValidHost(String host) {
      return WAFCommonUtil.isValid(host);
   }

   public static Integer getPreviewSize(String host, int port, String service) {
      try {
         ICAPVendorAV icapVendorAV = new ICAPVendorAV(host, port, service);

         Integer var4;
         try {
            icapVendorAV.setPreviewModeSupport(true);
            icapVendorAV.init();
            var4 = icapVendorAV.client.getStdPreviewSize();
         } catch (Throwable var7) {
            try {
               icapVendorAV.close();
            } catch (Throwable var6) {
               var7.addSuppressed(var6);
            }

            throw var7;
         }

         icapVendorAV.close();
         return var4;
      } catch (Exception var8) {
         LOGGER.log(
            Level.SEVERE, "Exception while retrieving the previews size from Host: \"{0}\" Port: \"{1}\" Service:\"{2}\"", new Object[]{host, port, service}
         );
         return null;
      }
   }
}
